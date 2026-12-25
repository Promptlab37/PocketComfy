package cz.promptlab.h3video.server

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import cz.promptlab.h3video.comfy.ComfyException
import cz.promptlab.h3video.data.Mode
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.util.concurrent.Executors

class HttpSluzba(
    val port: Int,
    val zdroje: ZdrojeSoubory,
    val komfy: KomfyMost?,
    val verze: String,

    val higgsUrl: String = PredkrokySluzba.HIGGS,

    val claude: Boolean = true,

    val data: File? = null,

    val modelyUrl: String? = null,
) {

    val nastaveni = Nastaveni(data?.let { File(it, "nastaveni.json") })

    private val uzly get() = komfy?.uzly
    private var server: HttpServer? = null

    var behy: BehSluzba = BehSluzba(komfy, claude = if (claude) ClaudeVolba.pisatel(higgsUrl) else null, higgsUrl = higgsUrl, nastaveni = nastaveni, modelyUrl = modelyUrl)

    var predkroky: PredkrokySluzba = PredkrokySluzba(komfy, higgsUrl, if (claude) ClaudeVolba.pisatel(higgsUrl) else null, data)

    private val kartyPopis: JSONObject by lazy { cz.promptlab.h3video.beh.KartyBehu.popis() }

    val skutecnyPort: Int get() = server?.address?.port ?: port

    fun start() {
        val s = HttpServer.create(InetSocketAddress("127.0.0.1", port), 0)
        s.executor = Executors.newFixedThreadPool(4)
        s.createContext("/") { obsluz(it) }
        s.start()
        server = s
    }

    fun stop() {
        server?.stop(0)
        (server?.executor as? java.util.concurrent.ExecutorService)?.shutdownNow()
        server = null
    }

    private fun obsluz(ex: HttpExchange) {
        val cesta = ex.requestURI.path.trimEnd('/').ifEmpty { "/" }
        val metoda = ex.requestMethod.uppercase()
        try {
            when {
                metoda == "GET" && cesta == "/status" -> odpovez(ex, 200, status())
                metoda == "GET" && cesta == "/karty/obrazek/modely" -> odpovez(ex, 200, ObrazekKarta.nabidka())
                metoda == "POST" && cesta == "/karty/obrazek/graf" ->
                    odpovez(ex, 200, ObrazekKarta.graf(ObrazekKarta.Pozadavek.z(telo(ex)), uzly).json())
                metoda == "GET" && cesta == "/karty/video/nabidka" -> odpovez(ex, 200, VideoKarta.nabidka())
                metoda == "POST" && cesta == "/karty/video/graf" ->
                    odpovez(ex, 200, VideoKarta.graf(VideoKarta.Pozadavek.z(telo(ex)), uzly).json())
                metoda == "GET" && cesta == "/karty/zvetsit/nabidka" -> odpovez(ex, 200, ZvetsitKarta.nabidka())
                metoda == "POST" && cesta == "/karty/zvetsit/graf" ->
                    odpovez(ex, 200, ZvetsitKarta.graf(ZvetsitKarta.Pozadavek.z(telo(ex)), uzly).json())
                metoda == "GET" && cesta == "/karty/uprava/nabidka" -> odpovez(ex, 200, UpravaKarta.nabidka())
                metoda == "POST" && cesta == "/karty/uprava/graf" ->
                    odpovez(ex, 200, UpravaKarta.graf(UpravaKarta.Pozadavek.z(telo(ex)), uzly).json())
                metoda == "GET" && cesta == "/karty/storyboard/nabidka" -> odpovez(ex, 200, StoryboardKarta.nabidka())
                metoda == "POST" && cesta == "/karty/storyboard/navrh" ->
                    odpovez(ex, 200, StoryboardKarta.navrh(StoryboardKarta.PozadavekNavrhu.z(telo(ex)), uzly))
                metoda == "POST" && cesta == "/karty/storyboard/graf" ->
                    odpovez(ex, 200, StoryboardKarta.graf(StoryboardKarta.Pozadavek.z(telo(ex)), uzly).json())
                metoda == "GET" && cesta == "/karty" -> odpovez(ex, 200, kartyPopis)
                metoda == "GET" && cesta == "/karty/lory" -> odpovez(ex, 200, lory(dotaz(ex)))
                metoda == "POST" && cesta == "/karty/rozmer" -> odpovez(ex, 200, rozmer(telo(ex)))
                metoda == "GET" && cesta == "/nastaveni" -> odpovez(ex, 200, JSONObject().put("params", nastaveni.params()))
                metoda == "POST" && cesta == "/nastaveni" -> {
                    val t = telo(ex)
                    val zmena = t.optJSONObject("params") ?: throw ChybaZadani("Chybí „params“ (pole GenParams k uložení).", "nastaveni")
                    odpovez(ex, 200, JSONObject().put("params", nastaveni.uloz(zmena)))
                }
                metoda == "POST" && cesta == "/beh" -> odpovez(ex, 202, behy.spust(teloSKlientem(ex)).json())
                metoda == "POST" && cesta == "/beh/overit" -> odpovez(ex, 200, overBeh(telo(ex)))
                metoda == "POST" && cesta == "/beh/nahled" -> odpovez(ex, 202, predkroky.spust("nahled", teloSKlientem(ex)).json())
                metoda == "GET" && cesta == "/predkroky" -> odpovez(ex, 200, predkroky.popis())
                metoda == "GET" && cesta == "/predkroky/hlasy" -> odpovez(ex, 200, predkroky.hlasy())

                metoda == "POST" && cesta == "/predkroky/repliky" -> odpovez(ex, 200, predkroky.repliky(telo(ex)))
                metoda == "POST" && cesta == "/predkroky/previs" -> odpovez(ex, 200, predkroky.previs(telo(ex)))
                metoda == "GET" && cesta.startsWith("/predkroky/ulohy/") && !cesta.endsWith("/zrusit") -> {
                    val u = predkroky.uloha(cesta.removePrefix("/predkroky/ulohy/")) ?: return chyba(ex, 404, "Úlohu už počítač nepamatuje.", "neni_uloha")
                    odpovez(ex, 200, u.json())
                }
                metoda == "POST" && cesta.startsWith("/predkroky/ulohy/") && cesta.endsWith("/zrusit") -> {
                    val u = predkroky.zrus(cesta.removePrefix("/predkroky/ulohy/").removeSuffix("/zrusit"))
                        ?: return chyba(ex, 404, "Úlohu už počítač nepamatuje.", "neni_uloha")
                    odpovez(ex, 200, u.json())
                }
                metoda == "POST" && cesta.startsWith("/predkroky/") && cesta.count { it == '/' } == 2 ->
                    odpovez(ex, 202, predkroky.spust(cesta.removePrefix("/predkroky/"), teloSKlientem(ex)).json())
                metoda == "GET" && cesta == "/beh" ->
                    odpovez(ex, 200, JSONObject().put("behy", JSONArray(behy.seznam().map { it.json() })))

                metoda == "GET" && cesta.startsWith("/beh/klient/") -> {
                    val b = behy.behKlienta(cesta.removePrefix("/beh/klient/")) ?: return chyba(ex, 404, "Úlohu už počítač nepamatuje.", "neni_beh")
                    odpovez(ex, 200, b.json())
                }
                metoda == "GET" && cesta.startsWith("/beh/") && !cesta.endsWith("/zrusit") -> {
                    val b = behy.beh(cesta.removePrefix("/beh/")) ?: return chyba(ex, 404, "Úlohu už počítač nepamatuje.", "neni_beh")
                    odpovez(ex, 200, b.json())
                }
                metoda == "POST" && cesta.startsWith("/beh/") && cesta.endsWith("/zrusit") -> {
                    val b = behy.zrus(cesta.removePrefix("/beh/").removeSuffix("/zrusit"))
                        ?: return chyba(ex, 404, "Úlohu už počítač nepamatuje.", "neni_beh")
                    odpovez(ex, 200, b.json())
                }
                metoda == "POST" && cesta == "/komfy/odeslat" -> odpovez(ex, 200, odeslat(telo(ex), klientZHlavicky(ex)))
                metoda == "GET" && cesta == "/komfy/fronta" -> pruchozi(ex, "/queue")
                metoda == "GET" && cesta.startsWith("/komfy/historie/") -> {
                    val id = cesta.removePrefix("/komfy/historie/")
                    if (id.isBlank() || id.contains('/')) throw ChybaZadani("Chybí id úlohy.")
                    pruchozi(ex, "/history/" + java.net.URLEncoder.encode(id, "UTF-8"))
                }

                metoda == "GET" && cesta.startsWith("/komfy/puvod/") -> {
                    val id = cesta.removePrefix("/komfy/puvod/")
                    if (id.isBlank() || id.contains('/')) throw ChybaZadani("Chybí id úlohy.")
                    val p = puvod(id) ?: return chyba(ex, 404, "Úlohu už počítač nepamatuje.", "neni_uloha")
                    odpovez(ex, 200, cz.promptlab.h3video.data.PuvodVysledku.json(p))
                }
                metoda == "GET" && cesta == "/" -> odpovez(ex, 200, status())
                else -> chyba(ex, 404, "Neznámá cesta $metoda $cesta.")
            }
        } catch (e: ChybaZadani) {
            chyba(ex, 400, e.message ?: "Špatné zadání.", e.kod)
        } catch (e: JSONException) {
            chyba(ex, 400, "Tělo není platný JSON: ${e.message}")
        } catch (e: ComfyException) {
            chyba(ex, 500, e.userMessage)
        } catch (e: Exception) {
            chyba(ex, 500, (e.message ?: e.toString()))
        }
    }

    internal fun puvod(promptId: String): cz.promptlab.h3video.data.PuvodVysledku.Puvod? {
        val most = komfy ?: throw ChybaZadani("ComfyUI na počítači neběží. Spusť ho a zkus to znovu.", "bez_comfy")
        val h = most.klient.history(promptId) ?: return null
        val vylepsene = behy.seznam().firstOrNull { it.promptId == promptId }?.vysledek?.vylepseneZadani
        return cz.promptlab.h3video.data.PuvodVysledku.zHistorie(h, vylepsene)
    }

    private fun overBeh(telo: JSONObject): JSONObject {
        val v = behy.over(telo)
        val hlasy = mutableSetOf<String>()
        fun projdi(x: Any?) {
            when (x) {
                is JSONObject -> x.keys().forEach { k -> if (k == "voiceId") x.optString(k).takeIf { it.isNotBlank() }?.let { hlasy += it } else projdi(x.opt(k)) }
                is JSONArray -> for (i in 0 until x.length()) projdi(x.opt(i))
            }
        }
        projdi(telo.optJSONObject("zadani"))
        if (hlasy.isEmpty()) return v
        val znam = hlasyKnihovny() ?: run {
            v.getJSONArray("varovani").put("Knihovna hlasů neodpovídá — hlasy se ověří až při namlouvání.")
            return v
        }
        (hlasy - znam).forEach { v.getJSONArray("chyby").put("Hlas „$it“ v knihovně hlasů není (seznam: list_options voices).") }
        return v.put("ok", v.getJSONArray("chyby").length() == 0)
    }

    var hlasyKnihovny: () -> Set<String>? = {
        runCatching {
            val a = predkroky.hlasy().getJSONArray("hlasy")
            (0 until a.length()).map { a.getJSONObject(it).optString("id") }.filter { it.isNotBlank() }.toSet()
        }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    private fun status(): JSONObject = JSONObject()
        .put("server", "pocketcomfy-core")
        .put("verze", verze)
        .put("karty", JSONArray(Mode.entries.map { JSONObject().put("id", it.name).put("title", it.title) }))

        .put("api", JSONArray(listOf("/karty/obrazek/modely", "/karty/obrazek/graf", "/karty/video/nabidka", "/karty/video/graf",
            "/karty/zvetsit/nabidka", "/karty/zvetsit/graf", "/karty/uprava/nabidka", "/karty/uprava/graf",
            "/karty/storyboard/nabidka", "/karty/storyboard/navrh", "/karty/storyboard/graf",
            "/komfy/odeslat", "/komfy/fronta", "/komfy/historie/<id>", "/komfy/puvod/<id>",
            "/karty", "/karty/lory", "/karty/rozmer", "/nastaveni", "/beh", "/beh/<id>", "/beh/<id>/zrusit", "/beh/nahled", "/beh/overit", "/beh/klient/<id>",
            "/predkroky", "/predkroky/<nazev>", "/predkroky/ulohy/<id>", "/predkroky/hlasy",
            "/predkroky/repliky", "/predkroky/previs")))
        .put("zdroje", zdroje.slozka.absolutePath)
        .put("sablony", JSONArray(zdroje.sablony()))
        .put("comfy", komfy?.adresa ?: JSONObject.NULL)
        .put("comfyZije", komfy?.zije() ?: false)

        .put("claude", JSONObject().put("povolen", claude).put("vychozi", ClaudeVolba.vychozi))

    private fun odeslat(telo: JSONObject, klient: String? = null): JSONObject {
        val most = komfy ?: throw ChybaZadani("ComfyUI na počítači neběží. Spusť ho a zkus to znovu.")
        val graf = telo.optJSONObject("graf") ?: throw ChybaZadani("Chybí „graf“ (objekt uzlů pro ComfyUI).")
        if (graf.isEmpty) throw ChybaZadani("Graf je prázdný.")

        val clientId = telo.optString("client_id").ifBlank { UlohaPocketcomfy.clientIdWebu() }
        val extra = UlohaPocketcomfy.doplnOdeslani(telo.optJSONObject("extra_data"), klient ?: UlohaPocketcomfy.klient(clientId))

        val id = most.odeslat(graf, clientId, extra, telo.optString("prompt_id").takeIf { it.isNotBlank() })
        return JSONObject().put("prompt_id", id)
    }

    private fun pruchozi(ex: HttpExchange, cesta: String) {
        val most = komfy ?: throw ChybaZadani("ComfyUI na počítači neběží. Spusť ho a zkus to znovu.")
        val (kod, text) = try {
            most.get(cesta)
        } catch (e: java.io.IOException) {
            throw ComfyException("ComfyUI neodpovídá: ${e.message}", "ComfyUI na počítači neběží. Spusť ho a zkus to znovu.")
        }
        posli(ex, kod, text)
    }

    private fun dotaz(ex: HttpExchange): Map<String, String> = ex.requestURI.rawQuery.orEmpty().split('&')
        .filter { it.isNotBlank() }.associate { p ->
            val k = p.substringBefore('=')
            java.net.URLDecoder.decode(k, "UTF-8") to java.net.URLDecoder.decode(p.substringAfter('=', ""), "UTF-8")
        }

    private fun lory(q: Map<String, String>): JSONObject {
        val druh = q["druh"].orEmpty()
        if (druh !in cz.promptlab.h3video.beh.LoryKaret.DRUHY)
            throw ChybaZadani("Neznámý „druh“ „$druh“ (umím ${cz.promptlab.h3video.beh.LoryKaret.DRUHY.joinToString()}).", "druh")
        val model = q["model"]?.takeIf { it.isNotBlank() }
        if (druh == "uprava" && cz.promptlab.h3video.data.EditMotor.entries.none { it.name == model })
            throw ChybaZadani("U „uprava“ chybí „model“ (EditMotor: ${cz.promptlab.h3video.data.EditMotor.entries.joinToString { it.name }}).", "model")
        val most = komfy ?: throw ChybaZadani("ComfyUI na počítači neběží. Spusť ho a zkus to znovu.", "bez_comfy")
        val jmena = most.klient.loraNames()
        val seznam = cz.promptlab.h3video.beh.LoryKaret.nabidka(druh, model, jmena) { most.klient.loraMetadata(it) }
        return JSONObject().put("druh", druh).put("model", model ?: JSONObject.NULL).put("lory", JSONArray(seznam.map {
            JSONObject().put("soubor", it.soubor).put("shoda", it.shoda.name)
                .put("spoustec", it.spoustec ?: JSONObject.NULL).put("popis", it.popis ?: JSONObject.NULL)
        }))
    }

    private fun rozmer(telo: JSONObject): JSONObject {
        val pj = telo.optJSONObject("params") ?: throw ChybaZadani("Chybí „params“ (GenParams karty).", "params")
        if (!pj.has("mode")) pj.put("mode", Mode.IMAGE.name)
        nastaveni.doplnParams(pj)
        val p = try {
            cz.promptlab.h3video.beh.JsonKodek.zJson(pj, cz.promptlab.h3video.data.GenParams::class.java)
        } catch (e: cz.promptlab.h3video.beh.JsonKodek.KodekChyba) {
            throw ChybaZadani("Params: ${e.message}", "params")
        }
        val r = cz.promptlab.h3video.beh.KartyBehu.rozmerObrazku(p)
        return JSONObject().put("sirka", r?.first ?: JSONObject.NULL).put("vyska", r?.second ?: JSONObject.NULL)
    }

    private fun klientZHlavicky(ex: HttpExchange): String? =
        UlohaPocketcomfy.klient(ex.requestHeaders.getFirst(UlohaPocketcomfy.HLAVICKA_KLIENTA))

    private fun teloSKlientem(ex: HttpExchange): JSONObject {
        val klient = klientZHlavicky(ex)
        val t = telo(ex)
        t.remove(UlohaPocketcomfy.KLIC_KLIENTA)
        if (klient != null) t.put(UlohaPocketcomfy.KLIC_KLIENTA, klient)
        return t
    }

    private fun telo(ex: HttpExchange): JSONObject {
        val text = ex.requestBody.bufferedReader(Charsets.UTF_8).use { it.readText() }
        if (text.isBlank()) throw ChybaZadani("Chybí tělo požadavku (JSON).")
        return JSONObject(text)
    }

    private fun odpovez(ex: HttpExchange, kod: Int, j: JSONObject) = posli(ex, kod, j.toString())

    private fun chyba(ex: HttpExchange, kod: Int, zprava: String, duvod: String? = null) =
        posli(ex, kod, JSONObject().put("chyba", zprava).put("chyba_en", cz.promptlab.h3video.data.Jazyk.anglickaVerze(zprava) ?: JSONObject.NULL).apply { if (duvod != null) put("kod", duvod) }.toString())

    private fun posli(ex: HttpExchange, kod: Int, text: String) {
        val bajty = text.toByteArray(Charsets.UTF_8)
        ex.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        ex.responseHeaders.add("Cache-Control", "no-store")
        ex.sendResponseHeaders(kod, bajty.size.toLong())
        ex.responseBody.use { it.write(bajty) }
    }
}
