package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object SbDialogy {

    const val NASTUP_S = 0.25
    const val NASTUP_RYCHLE_S = 0.15
    const val NASTUP_USEK_S = 0.40
    const val NASTUP_CELEK_S = 0.75
    const val NASTUP_VAHAVE_NAVIC_S = 0.3
    const val NASTUP_MAX_S = 1.0

    const val MEZERA_STRIDANI_S = 0.25
    const val MEZERA_STEJNY_S = 0.40
    const val MEZERA_SOUVETI_S = 0.25
    const val MEZERA_VAHANI_S = 0.8

    const val DOZVUK_NA_RECI_S = 0.25
    const val DOZVUK_NA_TICHO_S = 0.5
    const val DOZVUK_POINTA_S = 1.0

    const val DOZVUK_USEK_S = 1.5

    const val MIN_VOLNO_ZA_POSLEDNI_S = 1.5

    const val DOZVUK_USEK_ZAMCENA_S = 0.5
    const val MIN_VOLNO_ZAMCENA_S = 0.75
    const val DOZVUK_FILM_S = 1.5
    const val MIN_ZABER_S = 1.5

    const val TOLERANCE_ZKRACENI_S = 0.4
    const val SNIMEK_S = 1.0 / 24
    const val VZORKOVANI = 44100

    const val MAX_NA_FILM = 9

    const val ZAMCENY_ZVUK = "digital_human"

    const val GENEROVANY_ZVUK = "generated"

    fun hlasZ(cislo: Int) = "in exactly the voice, pitch, timing and intonation of <Audio $cislo>, "

    fun hlasZpevZ(cislo: Int) = "in the voice and timbre of <Audio $cislo>, with the words kept, "

    private fun hlasoveVarianty(cislo: Int) = listOf(
        hlasZ(cislo), hlasZpevZ(cislo),
        "in exactly the voice, melody and timing of <Audio $cislo>, ", "using the voice timbre referenced from <Audio $cislo>, ",
        "in the voice and timbre of <Audio $cislo>, ",
    )

    const val KONEC_STOPY_S = 1.0

    fun zakoduj(v: VoiceSource, auto: Boolean = false, knihovna: String? = null): String = when (v) {
        is VoiceSource.Library -> JSONObject().put("typ", "lib").put("id", v.voiceId).put("nazev", v.voiceName)
        is VoiceSource.Sample -> JSONObject().put("typ", "vzorek").put("soubor", v.file.absolutePath).put("nazev", v.label)
    }.also { if (auto) it.put("auto", true); if (knihovna != null) it.put("knihovna", knihovna) }.toString()

    fun knihovnaHlasu(kod: String?): String? =
        kod?.let { runCatching { JSONObject(it).optString("knihovna").takeIf { k -> k.isNotBlank() } }.getOrNull() }

    fun jeAutoKod(kod: String?): Boolean =
        kod?.let { runCatching { JSONObject(it).optBoolean("auto", false) }.getOrDefault(false) } ?: false

    fun jeAuto(s: SbFilmScene, kdo: String): Boolean =
        s.hlasyMluvcich.entries.firstOrNull { it.key.equals(kdo.trim(), ignoreCase = true) }?.value
            ?.let { runCatching { JSONObject(it).optBoolean("auto", false) }.getOrDefault(false) } ?: false

    fun mluvci(s: SbFilmScene): List<Pair<String, Int>> {
        val pocty = linkedMapOf<String, Pair<String, Int>>()
        s.panely.forEach { p ->
            SbFilmPrepis.repliky(p.repliky).forEach { (kdo, _) ->
                val k = kdo.trim().lowercase()
                val (jm, n) = pocty[k] ?: (kdo.trim() to 0)
                pocty[k] = jm to n + 1
            }
        }
        return pocty.values.toList()
    }

    fun vstupObsazeni(s: SbFilmScene, hlasy: List<cz.promptlab.h3video.higgs.Voice>, pamet: Map<String, ObsazeniHlasu.Pamet>): ObsazeniHlasu.Vstup {

        fun z(m: Map<String, String>, jm: String) = (m.entries.firstOrNull { it.key.equals(jm, ignoreCase = true) }
            ?: m.entries.firstOrNull { SbFilmPrepis.jeVypravec(jm) && SbFilmPrepis.jeVypravec(it.key) })?.value.orEmpty()

        fun vekZeScenare(jm: String): String =
            Regex("""(?iu)(?<![\p{L}])${Regex.escape(jm)}\s*\((\d{1,2})(?:\s*let)?\)""").find(s.scenar)?.groupValues?.get(1)?.let { "$it let" }.orEmpty()
        val postavy = mluvci(s).map { (jm, n) ->
            val vzhled = z(s.vzhled, jm)
            val vek = if (SbScenar.vek(vzhled) == null) vekZeScenare(jm) else ""
            ObsazeniHlasu.Postava(jm, z(s.hlasy, jm), listOf(vzhled, vek).filter { it.isNotBlank() }.joinToString(", "), n)
        }
        val pevne = linkedMapOf<String, String>()
        val ponechat = linkedMapOf<String, String>()
        s.hlasyMluvcich.forEach { (jm, kod) ->
            val v = dekoduj(kod) ?: return@forEach
            val id = (v as? VoiceSource.Library)?.voiceId.orEmpty()
            if (jeAuto(s, jm) && id.isNotEmpty()) ponechat[jm] = id else pevne[jm] = id
        }
        val skupiny = runCatching { s.useky.map { u -> u.panely.flatMap { p -> SbFilmPrepis.repliky(p.repliky).map { it.first.trim() } } } }
            .getOrDefault(emptyList())
        return ObsazeniHlasu.Vstup(
            postavy = postavy,
            hlasy = hlasy,
            jazyk = ObsazeniHlasu.kodJazyka(SbFilmPrepis.jazykFilmu(s)),

            kontext = (listOf(s.nazev, s.dej, s.scenar, s.hudbaStyl, s.kontinuita) + s.panely.map { it.popis }).joinToString(" | "),
            pevne = pevne,
            ponechat = ponechat,
            pamet = pamet,
            spolu = ObsazeniHlasu.dvojice(skupiny),
        )
    }

    fun stitkyObsazeni(s: SbFilmScene): Map<String, List<String>> =
        ObsazeniHlasu.stitky(vstupObsazeni(s, emptyList(), emptyMap()))

    fun sObsazenim(s: SbFilmScene, hlasy: List<cz.promptlab.h3video.higgs.Voice>, pamet: Map<String, ObsazeniHlasu.Pamet>): SbFilmScene {
        if (hlasy.isEmpty()) return s
        val vstup = vstupObsazeni(s, hlasy, pamet)
        val auto = ObsazeniHlasu.obsad(vstup)
        val podleId = hlasy.associateBy { it.id }
        val nove = s.hlasyMluvcich.filterKeys { jm -> vstup.pevne.containsKey(jm) }.toMutableMap()
        auto.forEach { (jm, id) ->
            val v = podleId[id] ?: return@forEach
            nove[jm] = zakoduj(VoiceSource.Library(v.id, v.name), auto = true)
        }

        return if (nove == s.hlasyMluvcich) s else s.copy(hlasyMluvcich = nove)
    }

    fun dekoduj(s: String?): VoiceSource? = runCatching {
        val j = JSONObject(s ?: return null)
        when (j.optString("typ")) {
            "lib" -> VoiceSource.Library(j.getString("id"), j.optString("nazev", j.getString("id")))
            "vzorek" -> VoiceSource.Sample(File(j.getString("soubor")), j.optString("nazev"))
            else -> null
        }
    }.getOrNull()

    data class Nahravka(
        val soubor: File, val text: String, val hlas: String, val delkaS: Double, val odS: Double = 0.0, val pokus: Int = 0,

        val zpev: Boolean = false,

        val melodie: Boolean? = null,

        val teplota: Double = cz.promptlab.h3video.higgs.HiggsEmoce.TEPLOTA,

        val tagy: String = "",

        val model: String = HlasovyModel.HIGGS.klic,
    )

    fun modelRepliky(s: SbFilmScene, panel: Int, index: Int): HlasovyModel =
        HlasovyModel.z(s.modelReplik[klic(panel, index)] ?: s.hlasovyModel)

    fun pouzivaDramu(s: SbFilmScene): Boolean = s.hlasovyModel == HlasovyModel.DRAMA.klic ||
        s.modelReplik.values.any { it == HlasovyModel.DRAMA.klic }

    @Volatile var emoceVHlasu: Boolean = false

    fun ocekavaneTagy(s: SbFilmScene, p: SbPanel, index: Int, kdo: String, text: String): String {
        val r = Replika(p.cislo, index, kdo.trim(), text)

        return if (modelRepliky(s, p.cislo, index) == HlasovyModel.DRAMA) otiskDramy(dramaSmer(s, r))
        else podaniKNamluveni(s, r).otisk()
    }

    fun otiskDramy(smer: String): String = "drama|$smer"

    fun podaniKNamluveni(s: SbFilmScene, r: Replika): cz.promptlab.h3video.higgs.HiggsEmoce.Podani =
        if (emoceVHlasu) podaniRepliky(s, r)
        else cz.promptlab.h3video.higgs.HiggsEmoce.jenVolbaRychlosti(podaniTextu(s, r.panel, r.index))

    fun dramaSmer(s: SbFilmScene, r: Replika): String =
        DramaPodani.smer(if (emoceVHlasu) podaniTextu(s, r.panel, r.index) else null, podaniKNamluveni(s, r))

    private fun podaniTextu(s: SbFilmScene, panel: Int, index: Int): String? =
        s.panely.firstOrNull { it.cislo == panel }?.podani?.takeIf { it.isNotBlank() }?.split(";")?.getOrNull(index)?.trim()

    fun sRychlosti(s: SbFilmScene, r: Replika, rychlost: cz.promptlab.h3video.higgs.HiggsEmoce.Rychlost): String {
        val p = s.panely.firstOrNull { it.cislo == r.panel }
        val jediny = p != null && SbFilmPrepis.repliky(p.repliky).map { it.first.trim().lowercase() }.distinct().size == 1
        val nalada = if (emoceVHlasu && jediny) cz.promptlab.h3video.higgs.HiggsEmoce.naladaZPopisu(p!!.popis) else null
        return cz.promptlab.h3video.higgs.HiggsEmoce.sRychlosti(podaniTextu(s, r.panel, r.index).orEmpty(), rychlost, nalada)
    }

    fun klic(cislo: Int, index: Int) = "$cislo:$index"

    fun nahravkaZ(s: String?): Nahravka? = runCatching {
        val j = JSONObject(s ?: return null)
        Nahravka(
            File(j.getString("soubor")), j.getString("text"), j.getString("hlas"), j.getDouble("delka"), j.optDouble("od", 0.0),
            j.optInt("pokus", 0), j.optBoolean("zpev", false), if (j.has("melodie")) j.getBoolean("melodie") else null,
            j.optDouble("teplota", 0.8), j.optString("tagy", ""), j.optString("model", HlasovyModel.HIGGS.klic),
        )
    }.getOrNull()

    fun zakoduj(n: Nahravka): String = JSONObject().put("soubor", n.soubor.absolutePath)
        .put("text", n.text).put("hlas", n.hlas).put("delka", n.delkaS).put("od", n.odS).put("pokus", n.pokus)
        .put("teplota", n.teplota)
        .apply { if (n.tagy.isNotEmpty()) put("tagy", n.tagy) }
        .apply { if (n.model != HlasovyModel.HIGGS.klic) put("model", n.model) }
        .apply { if (n.zpev) put("zpev", true); n.melodie?.let { put("melodie", it) } }.toString()

    private fun norm(s: String) = s.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")

    fun hlasMluvciho(s: SbFilmScene, kdo: String): VoiceSource? =
        s.hlasyMluvcich.entries.firstOrNull { it.key.equals(kdo.trim(), ignoreCase = true) }?.value?.let(::dekoduj)

    fun platna(s: SbFilmScene, p: SbPanel, index: Int, kdo: String, text: String, existuje: (File) -> Boolean = { it.exists() }): Nahravka? {
        val n = nahravkaZ(s.nahravky[klic(p.cislo, index)]) ?: return null
        if (norm(n.text) != norm(text) || !existuje(n.soubor)) return null

        if (n.hlas == VLASTNI_ZVUK) return n

        if (n.zpev) return null

        if (n.model != modelRepliky(s, p.cislo, index).klic) return null

        if (n.model == HlasovyModel.HIGGS.klic && n.teplota != cz.promptlab.h3video.higgs.HiggsEmoce.TEPLOTA) return null

        if (n.tagy != ocekavaneTagy(s, p, index, kdo, text)) return null
        return n.takeIf { it.hlas == hlasMluvciho(s, kdo)?.klic }
    }

    fun chybejici(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): List<Replika> =
        s.panely.flatMap { p ->
            SbFilmPrepis.repliky(p.repliky).mapIndexedNotNull { i, (kdo, text) ->
                if (platna(s, p, i, kdo, text, existuje) == null) Replika(p.cislo, i, kdo.trim(), text) else null
            }
        }

    data class Replika(val panel: Int, val index: Int, val kdo: String, val text: String)

    fun podaniRepliky(s: SbFilmScene, r: Replika): cz.promptlab.h3video.higgs.HiggsEmoce.Podani {
        val p = s.panely.firstOrNull { it.cislo == r.panel } ?: return cz.promptlab.h3video.higgs.HiggsEmoce.Podani()
        val podani = if (p.podani.isBlank()) null else p.podani.split(";").getOrNull(r.index)?.trim()
        val mluvci = SbFilmPrepis.repliky(p.repliky).map { it.first.trim().lowercase() }.distinct()
        return cz.promptlab.h3video.higgs.HiggsEmoce.proRepliku(
            podani, cz.promptlab.h3video.higgs.HiggsEmoce.naladaZPopisu(p.popis), mluvci.size == 1, r.text,
        )
    }

    fun zpivana(s: SbFilmScene, panel: Int, index: Int, text: String): Boolean {
        val p = s.panely.firstOrNull { it.cislo == panel } ?: return SbZpev.jeZpev(null, text)
        val podani = if (p.podani.isBlank()) null else p.podani.split(";").getOrNull(index)?.trim()
        return SbZpev.jeZpev(podani, text)
    }

    fun pokusRepliky(s: SbFilmScene, r: Replika, hlas: String): Int {
        val n = nahravkaZ(s.nahravky[klic(r.panel, r.index)]) ?: return 0
        return if (n.hlas == hlas && norm(n.text) == norm(r.text)) n.pokus + 1 else 0
    }

    fun bezHlasu(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): List<String> =
        chybejici(s, existuje).map { it.kdo }.distinctBy { it.lowercase() }.filter { !maHlas(s, it, existuje) }

    fun maHlas(s: SbFilmScene, kdo: String, existuje: (File) -> Boolean = { it.exists() }): Boolean =
        when (val h = hlasMluvciho(s, kdo)) {
            null -> false
            is VoiceSource.Sample -> existuje(h.file)
            is VoiceSource.Library -> true
        }

    fun hlasZKnihovnyPostav(s: SbFilmScene, kdo: String): Boolean =
        knihovnaHlasu(s.hlasyMluvcich.entries.firstOrNull { it.key.equals(kdo.trim(), ignoreCase = true) }?.value) != null

    fun obsahuje(p: SbPanel, vzor: Regex) = vzor.containsMatchIn((p.popis + " " + p.podani).lowercase())
    private val RYCHLE = Regex("""rychl|naštvan|křič|zařv|skočí do řeči|angry|shout|fast|snap""")
    private val VAHAVE = Regex("""váhav|smut|zaražen|nejist|hesitant|sad|unsure""")
    private val CELEK = Regex("""wide|establish|long shot|celek|úvodní""")

    val POINTA = Regex("""(?<![\p{L}])(pointa|pointou|pointě|vtip|reakce|reakcí|punchline|reaction)(?![\p{L}])""")
    private val DRZ_DELKU = Regex("""(?<![\p{L}])(pauz\p{L}*|ticho|mlčí|mlčky|zírá|reakce|reakcí|pointa|pointou|dlouze|váhá|silence|silent|stares?|staring|reaction|pause|punchline)(?![\p{L}])""")

    fun puvodniDelka(s: SbFilmScene, p: SbPanel): Double = s.delkyStoryboardu[p.cislo] ?: p.sekundy

    private data class Pozice(val prvniVeFilmu: Boolean, val prvniVUseku: Boolean, val posledniVUseku: Boolean, val posledniVeFilmu: Boolean)

    private fun pozice(panely: List<SbPanel>, hranice: List<List<Int>> = emptyList()): Map<Int, Pozice> {
        val useky = SbFilmPlan.rozdel(panely, hranice)
        val prvni = useky.mapNotNull { it.panely.firstOrNull()?.cislo }.toSet()
        val posledni = useky.mapNotNull { it.panely.lastOrNull()?.cislo }.toSet()
        return panely.mapIndexed { i, p ->
            p.cislo to Pozice(i == 0, p.cislo in prvni, p.cislo in posledni, i == panely.lastIndex)
        }.toMap()
    }

    private fun nastup(p: SbPanel, poz: Pozice): Double = when {
        poz.prvniVeFilmu || obsahuje(p, CELEK) || CELEK.containsMatchIn(p.typ.lowercase()) -> NASTUP_CELEK_S
        poz.prvniVUseku -> NASTUP_USEK_S
        obsahuje(p, RYCHLE) -> NASTUP_RYCHLE_S
        else -> NASTUP_S
    } + if (obsahuje(p, VAHAVE)) NASTUP_VAHAVE_NAVIC_S else 0.0

    private fun mezera(a: Pair<String, String>, b: Pair<String, String>, p: SbPanel): Double = when {
        obsahuje(p, VAHAVE) || a.second.trimEnd().endsWith("…") || a.second.trimEnd().endsWith("...") -> MEZERA_VAHANI_S
        !a.first.trim().equals(b.first.trim(), ignoreCase = true) -> MEZERA_STRIDANI_S
        a.second.trimEnd().endsWith(",") -> MEZERA_SOUVETI_S
        else -> MEZERA_STEJNY_S
    }

    private fun dozvuk(p: SbPanel, dalsi: SbPanel?, poz: Pozice, zamcena: Boolean = false): Double = when {
        poz.posledniVeFilmu -> DOZVUK_FILM_S
        poz.posledniVUseku -> if (zamcena) DOZVUK_USEK_ZAMCENA_S else DOZVUK_USEK_S
        obsahuje(p, POINTA) -> DOZVUK_POINTA_S
        dalsi != null && SbFilmPrepis.repliky(dalsi.repliky).isNotEmpty() -> DOZVUK_NA_RECI_S
        else -> DOZVUK_NA_TICHO_S
    }

    private fun snap(t: Double) = Math.ceil(t / SNIMEK_S - 1e-6) * SNIMEK_S

    private fun recPanelu(s: SbFilmScene, p: SbPanel, existuje: (File) -> Boolean): Double? {
        val repl = SbFilmPrepis.repliky(p.repliky)
        if (repl.isEmpty()) return null
        val n = repl.mapIndexed { i, (kdo, text) -> platna(s, p, i + p.prvniReplika, kdo, text, existuje) ?: return null }
        return n.sumOf { it.delkaS } + repl.zipWithNext { a, b -> mezera(a, b, p) }.sum()
    }

    fun kusyPanelu(s: SbFilmScene): List<SbPanel> {
        if (s.panely.none { it.sekundy > SbFilmPlan.MAX_USEK_S }) return s.panely
        return s.panely.flatMap { p -> if (p.sekundy > SbFilmPlan.MAX_USEK_S) kusy(s, p) else listOf(p) }
    }

    private fun nastupKusu(rec: Double, konec: Double) = maxOf(NASTUP_RYCHLE_S, minOf(NASTUP_USEK_S, SbFilmPlan.MAX_USEK_S - konec - rec))

    private fun kusy(s: SbFilmScene, p: SbPanel): List<SbPanel> {
        val repl = SbFilmPrepis.repliky(p.repliky)
        if (repl.size < 2 || !s.dialogyHiggs) return listOf(p)
        val delky = repl.mapIndexed { i, (_, text) ->
            nahravkaZ(s.nahravky[klic(p.cislo, i)])?.takeIf { norm(it.text) == norm(text) }?.delkaS ?: return listOf(p)
        }
        val konec = if (s.zamcenaStopa) DOZVUK_USEK_ZAMCENA_S else DOZVUK_USEK_S
        val podani = if (p.podani.isBlank()) emptyList() else p.podani.split(";").map { it.trim() }
        val skupiny = mutableListOf<MutableList<Int>>()
        var rec = 0.0
        repl.indices.forEach { i ->
            val pridat = if (skupiny.isEmpty() || skupiny.last().isEmpty()) delky[i] else mezera(repl[i - 1], repl[i], p) + delky[i]
            if (skupiny.isEmpty() || NASTUP_RYCHLE_S + rec + pridat + konec > SbFilmPlan.MAX_USEK_S + 1e-9) {
                skupiny += mutableListOf(i)
                rec = delky[i]
            } else {
                skupiny.last() += i
                rec += pridat
            }
        }
        if (skupiny.size < 2) return listOf(p)
        return skupiny.map { g ->
            val rc = g.sumOf { delky[it] } + g.zipWithNext { a, b -> mezera(repl[a], repl[b], p) }.sum()
            p.copy(
                sekundy = minOf(SbFilmPlan.MAX_USEK_S, snap(nastupKusu(rc, konec) + rc + konec)),
                repliky = g.joinToString("; ") { "${repl[it].first}: „${repl[it].second}“" },
                podani = if (podani.isEmpty()) "" else g.joinToString("; ") { podani.getOrNull(it).orEmpty() },
                jeKus = true, prvniReplika = g.first(),
            )
        }
    }

    fun upravPanely(s: SbFilmScene, existuje: (File) -> Boolean = { it.exists() }): List<SbPanel> {
        val tempo = SbTempo.tichePresuny(s.panely) { puvodniDelka(s, it) }
        var panely = s.panely.map { it.copy(sekundy = tempo[it.cislo]?.let(::snap) ?: puvodniDelka(s, it)) }

        val konciUsek = mutableSetOf<Int>()
        var minule: List<SbPanel>? = null
        var pruchod = 0
        while (panely != minule && pruchod++ < 8) {
            minule = panely
            val poz = pozice(panely, s.hraniceUseku)
            konciUsek += poz.filterValues { it.posledniVUseku }.keys
            panely = panely.mapIndexed { i, p ->
                val sb = tempo[p.cislo]?.let { snap(it) } ?: puvodniDelka(s, p)
                val rec = recPanelu(s, p, existuje) ?: return@mapIndexed p.copy(sekundy = sb)
                val po = poz.getValue(p.cislo).let { if (p.cislo in konciUsek) it.copy(posledniVUseku = true) else it }
                val dz = dozvuk(p, panely.getOrNull(i + 1), po, s.zamcenaStopa)

                if (po.posledniVeFilmu && !obsahuje(p, DRZ_DELKU) && sb > nastup(p, po) + rec + SbTempo.MAX_DOZNENI_KONCE_S)
                    return@mapIndexed p.copy(sekundy = snap(nastup(p, po) + rec + SbTempo.MAX_DOZNENI_KONCE_S))
                var potreba = maxOf(MIN_ZABER_S, nastup(p, po) + rec + dz)

                if (potreba > SbFilmPlan.MAX_USEK_S && NASTUP_RYCHLE_S + rec + dz <= SbFilmPlan.MAX_USEK_S)
                    potreba = SbFilmPlan.MAX_USEK_S
                val nova = when {
                    potreba > sb -> snap(potreba)
                    obsahuje(p, DRZ_DELKU) || sb - potreba <= TOLERANCE_ZKRACENI_S -> sb
                    else -> snap(potreba)
                }
                p.copy(sekundy = nova)
            }
        }
        return panely
    }

    data class Umisteni(
        val soubor: File, val startS: Double, val delkaS: Double, val text: String, val kdo: String = "",

        val odS: Double = 0.0,

        val panel: Int = 0,

        val zpev: Boolean = false,

        val melodie: Boolean? = null,

        val telefon: Boolean = false,
    )

    data class Stopa(
        val usek: Int, val mluvci: List<String>, val cislo: Int, val delkaUsekuS: Double,
        val umisteni: List<Umisteni>, val predponaS: Double = 0.0,
    ) {
        val delkaStopyS: Double get() = predponaS + delkaUsekuS
    }

    fun planuj(
        s: SbFilmScene, useky: List<SbUsek> = s.useky,
        predpona: (Int) -> Double = cz.promptlab.h3video.comfy.SbFilmBuilder::skrytaPredponaS,
        existuje: (File) -> Boolean = { it.exists() },
    ): List<Stopa> {
        if (!s.dialogyHiggs) return emptyList()
        val poz = pozice(s.panely, s.hraniceUseku)
        val stopy = mutableListOf<Stopa>()
        var cislo = 0
        useky.forEachIndexed { k, u ->
            val umisteni = mutableListOf<Umisteni>()
            val posun = predpona(k)
            var zacatekPanelu = posun
            u.panely.forEach { p ->
                val celyPanel = s.panely.firstOrNull { it.cislo == p.cislo } ?: p
                val vScene = if (p.jeKus) p else celyPanel
                val i = s.panely.indexOf(celyPanel)
                val po = poz[p.cislo] ?: Pozice(i == 0, true, true, i == s.panely.lastIndex)
                val repl = SbFilmPrepis.repliky(p.repliky)
                val rec = recPanelu(s, p, existuje)
                val zaklad = nastup(p, po)
                val navic = if (rec == null) 0.0
                else vScene.sekundy - (zaklad + rec + dozvuk(p, s.panely.getOrNull(i + 1), po, s.zamcenaStopa))

                val nast = if (navic < 0 && vScene.sekundy - navic > SbFilmPlan.MAX_USEK_S) maxOf(NASTUP_RYCHLE_S, zaklad + navic)
                else zaklad + maxOf(0.0, navic) * 0.5

                val nastupNyni = if (p.jeKus && rec != null)
                    nastupKusu(rec, if (s.zamcenaStopa) DOZVUK_USEK_ZAMCENA_S else DOZVUK_USEK_S)
                else minOf(NASTUP_MAX_S, nast)
                var t = zacatekPanelu + nastupNyni
                repl.forEachIndexed { r, (kdo, text) ->
                    val n = platna(s, p, r + p.prvniReplika, kdo, text, existuje) ?: return@forEachIndexed
                    if (r > 0) t += mezera(repl[r - 1], repl[r], p)
                    umisteni += Umisteni(
                        n.soubor, maxOf(0.0, t - n.odS), n.delkaS + n.odS, text, kdo.trim(), n.odS, p.cislo,
                        zpev = zpivana(s, p.cislo, r + p.prvniReplika, text),
                        telefon = SbTelefon.jeTelefon(p.podani.split(";").getOrNull(r)),
                    )
                    t += n.delkaS
                }
                zacatekPanelu += p.sekundy
            }
            if (umisteni.isNotEmpty()) stopy += Stopa(
                k, umisteni.map { it.kdo }.distinctBy { it.lowercase() }, ++cislo, u.sekundy, umisteni, posun,
            )
        }
        return stopy
    }

    fun problemy(stopy: List<Stopa>, zamcena: Boolean = false): List<String> {
        val p = mutableListOf<String>()
        if (!zamcena && stopy.size > MAX_NA_FILM)
            p += t("Film má %d zvukových stop, H3 unese nejvýš %d.").format(stopy.size, MAX_NA_FILM)
        stopy.forEach { s ->
            val maxRec = SbFilmPlan.MAX_USEK_S - NASTUP_RYCHLE_S - (if (zamcena) DOZVUK_USEK_ZAMCENA_S else DOZVUK_USEK_S)
            s.umisteni.filter { it.startS + it.delkaS > s.delkaStopyS + 0.01 }.forEach {

                val rec = it.delkaS - it.odS
                p += if (rec > maxRec + 0.01)
                    t("Replika „%s“ má %.1f s řeči, do jednoho úseku se vejde nejvýš %.1f s. Zkrať ji, nebo zvol Rychle.").format(it.text.take(30), rec, maxRec)
                else t("Úsek %d: replika „%s“ přesahuje konec úseku.").format(s.usek + 1, it.text.take(30))
            }
            val posledni = s.umisteni.maxByOrNull { it.startS + it.delkaS } ?: return@forEach
            val volno = s.delkaStopyS - (posledni.startS + posledni.delkaS)
            if (volno >= -0.01 && volno < (if (zamcena) MIN_VOLNO_ZAMCENA_S else MIN_VOLNO_ZA_POSLEDNI_S) - 0.01)
                p += t("Úsek %d: za replikou „%s“ zbývá jen %.1f s, H3 ji může uříznout.").format(s.usek + 1, posledni.text.take(30), volno)
        }
        return p
    }

    private val D_BLOK = Regex("""<d>\s*\[[^\]]*]\s*(.*?)</d>""", RegexOption.DOT_MATCHES_ALL)

    private val POPIS_HLASU = Regex(
        """,?\s*\b(?:in|with)\s+(?:a|an|the\s+same|his|her|their)\b[^<.;:]{0,80}?\bvoice\b(?:\s*,)?""",
        RegexOption.IGNORE_CASE,
    )

    private val BARVA_HLASU = setOf(
        "deep", "low", "low-pitched", "high", "high-pitched", "husky", "raspy", "gravelly", "hoarse", "nasal", "booming",
        "resonant", "baritone", "bass", "tenor", "soprano", "alto", "male", "female", "masculine", "feminine", "young",
        "youthful", "old", "older", "elderly", "aged", "childlike", "mature", "thin", "thick", "breathy", "smoky", "rich",
        "full", "same", "own", "usual", "natural", "normal", "clear", "his", "her", "their", "a", "an", "the", "and",

        "warm", "medium", "medium-pitched", "mid-pitched", "pitched",
    )

    private val HLAS_V_POHYBU = Regex("""^\s*\p{L}+ing\b""")
    private val SLOVA_POPISU = Regex("""(?i)\b(?:in|with)\s+(?:a|an|the\s+same|his|her|their)\b(.*?)\bvoice\b""")
    private val JAKO_KDO = Regex("""\b[Ss]peaking as (?:a|an|the) [^<.,]{0,60}?(?=,|\s+with\b|\s+in\s+(?:a|an)\b|$)\s*,?\s*""")

    fun prednesMistoHlasu(pred: String): String {
        var t = JAKO_KDO.replace(pred, "")
        t = POPIS_HLASU.replace(t) { m ->
            if (!m.value.trimEnd().endsWith(",") && HLAS_V_POHYBU.containsMatchIn(t.substring(m.range.last + 1))) return@replace m.value
            val slova = SLOVA_POPISU.find(m.value)?.groupValues?.get(1).orEmpty()
                .split(Regex("""[\s,]+""")).map { it.trim() }.filter { it.isNotBlank() && it.lowercase() !in BARVA_HLASU }
            if (slova.isEmpty()) " " else ", with ${slova.joinToString(", ")} delivery, "
        }
        t = t.replace(Regex(""" {2,}"""), " ").replace(" ,", ",").replace(Regex(""",\s*,"""), ",")

        val mezera = pred.takeWhile { it.isWhitespace() }
        t = t.trimStart().removePrefix(",").trimStart()
        if (pred.trimStart().firstOrNull()?.isUpperCase() == true && t.firstOrNull()?.isLowerCase() == true)
            t = t.replaceFirstChar { it.uppercaseChar() }
        return if (t.isEmpty()) mezera else mezera + t
    }

    private val STARY_HLAS = Regex(""",?\s*(?:(?:in exactly the voice, pitch, timing and intonation of|in exactly the voice, melody and timing of|using the voice timbre referenced from) <Audio \d+>|in the voice and timbre of <Audio \d+>(?:, with the words kept)?),?\s*""")
    private val STARA_DEFINICE = Regex("""(?m)^[ \t]*<Audio \d+> is (?:the recorded (?:voice|dialogue track)|the voice-timbre reference|a reference audio clip)\b[^\n]*\n?""")
    private val STARA_RETENCE = Regex("""(?m)^[ \t]*<Audio \d+>: (?:partially_copy|reference)\b[^\n]*\n?""")

    fun bezPrevzatehoHlasu(prompt: String): String {
        if (!prompt.contains("<Audio") && !prompt.contains("audio reuse]")) return prompt
        var text = STARA_DEFINICE.replace(prompt, "")
        text = STARA_RETENCE.replace(text, "")
        text = text.replace("[reference generation + audio reuse]", "[reference generation]")
        text = STARY_HLAS.replace(text) { m ->

            val pred = text.substring(0, m.range.first).trimEnd()
            if (pred.isEmpty() || pred.endsWith(".") || pred.endsWith(":") || pred.endsWith("\n")) " " else ", "
        }
        return text.replace(Regex("""\n{3,}"""), "\n\n")
    }

    fun doplnPrompt(prompt: String, stopyUseku: List<Stopa>, @Suppress("UNUSED_PARAMETER") idMluvcich: Map<String, String>): String {
        if (stopyUseku.isEmpty()) return prompt
        var text = bezPrevzatehoHlasu(prompt)
        val nahrane = stopyUseku.flatMap { s -> s.umisteni.map { norm(it.text) } }.toSet()
        val zacatekPopisu = text.indexOf("detailed_description:").coerceAtLeast(0)

        D_BLOK.findAll(text).filter { it.range.first >= zacatekPopisu && norm(it.groupValues[1]) in nahrane }
            .toList().asReversed().forEach { m ->
                val zacatekVety = maxOf(
                    text.lastIndexOf('.', m.range.first - 1), text.lastIndexOf('\n', m.range.first - 1),
                    text.lastIndexOf("</d>", m.range.first - 1).let { if (it < 0) -1 else it + 3 },
                ) + 1
                val pred = text.substring(zacatekVety, m.range.first)
                val bez = prednesMistoHlasu(pred)
                if (bez != pred) {

                    var cisty = bez.trimEnd()
                    val prvni = cisty.indexOfFirst { !it.isWhitespace() }
                    if (prvni >= 0 && pred.trimStart().firstOrNull()?.isUpperCase() == true && cisty[prvni].isLowerCase())
                        cisty = cisty.substring(0, prvni) + cisty[prvni].uppercaseChar() + cisty.substring(prvni + 1)
                    val oddelovac = if (cisty.isEmpty() || cisty.endsWith(",") || cisty.endsWith(":")) " " else ", "
                    text = text.substring(0, zacatekVety) + cisty + oddelovac + text.substring(m.range.first)
                }
            }
        return text
    }

    fun zpevSHlasem(prompt: String, stopyUseku: List<Stopa>): String {
        val zpivane = stopyUseku.flatMap { s -> s.umisteni.filter { it.zpev }.map { s.cislo to it.text } }
        if (zpivane.isEmpty()) return prompt
        var text = SbZpev.uprav(prompt, zpivane.map { it.second })
        zpivane.forEach { (cislo, replika) ->
            val zacatekPopisu = text.indexOf("detailed_description:").coerceAtLeast(0)
            val m = D_BLOK.findAll(text).firstOrNull { d ->
                d.range.first >= zacatekPopisu && norm(d.groupValues[1]) == norm(replika) &&
                    hlasoveVarianty(cislo).none { text.substring(0, d.range.first).endsWith(it) }
            } ?: return@forEach
            val pred = text.substring(0, m.range.first).trimEnd()
            val oddelovac = if (pred.endsWith(",") || pred.endsWith(":") || pred.isEmpty()) " " else ", "
            text = pred + oddelovac + hlasZpevZ(cislo) + text.substring(m.range.first)
        }
        return text
    }

    fun sPrevzatymHlasem(prompt: String, stopyUseku: List<Stopa>, idMluvcich: Map<String, String>): String {
        if (stopyUseku.none { it.umisteni.isNotEmpty() }) return prompt
        var text = bezPrevzatehoHlasu(prompt)
        stopyUseku.forEach { s ->
            s.umisteni.forEach { u ->
                val zacatekPopisu = text.indexOf("detailed_description:").coerceAtLeast(0)

                val m = D_BLOK.findAll(text).firstOrNull { d ->
                    d.range.first >= zacatekPopisu && norm(d.groupValues[1]) == norm(u.text) &&
                        hlasoveVarianty(s.cislo).none { text.substring(0, d.range.first).endsWith(it) }
                } ?: return@forEach
                val zacatekVety = maxOf(
                    text.lastIndexOf('.', m.range.first - 1), text.lastIndexOf('\n', m.range.first - 1),
                    text.lastIndexOf("</d>", m.range.first - 1).let { if (it < 0) -1 else it + 3 },
                ) + 1

                val vetaPred = text.substring(zacatekVety, m.range.first)
                val predtim = (if (u.zpev) POPIS_HLASU.replace(SbZpev.bezPopisuMluvy(vetaPred), " ") else prednesMistoHlasu(vetaPred))
                    .replace(Regex(""" {2,}"""), " ").replace(" ,", ",").trimEnd()
                val oddelovac = if (predtim.endsWith(",") || predtim.endsWith(":") || predtim.isEmpty()) " " else ", "
                val pokyn = if (u.zpev) hlasZpevZ(s.cislo) else hlasZ(s.cislo)
                text = text.substring(0, zacatekVety) + predtim + oddelovac + pokyn + text.substring(m.range.first)
            }
        }
        fun sId(kdo: String) = kdo + (idMluvcich.entries.firstOrNull { it.key.equals(kdo, ignoreCase = true) }?.value?.let { " ($it)" } ?: "")
        val sReplikami = stopyUseku.filter { it.umisteni.isNotEmpty() }
        val definice = sReplikami.joinToString("\n") { s ->

            if (s.mluvci.size <= 1) "<Audio ${s.cislo}> is the recorded voice of the speaker ${sId(s.mluvci.firstOrNull().orEmpty())}."
            else "<Audio ${s.cislo}> is the recorded dialogue track of this part, with the voices of " +
                vycet(s.mluvci.map(::sId)) + "; each line is spoken by the subject named in its shot."
        }

        text = bezPopisuHlasu(text)
        text = vlozPred(text, "summary:", definice)
        text = text.replaceFirst("[reference generation]", "[reference generation + audio reuse]")
        text = bezRozporuOZvuku(text)
        text = souhrnZvuku(text)
        text = doplnMluvciho(text, sReplikami, idMluvcich)
        val retence = sReplikami.joinToString("\n") { st ->
            val zpivane = st.umisteni.filter { it.zpev }
            when {

                zpivane.isEmpty() -> "<Audio ${st.cislo}>: partially_copy - the spoken voice layer is copied exactly, with its own timing; " +
                    "all other sounds are generated around it."

                else -> "<Audio ${st.cislo}>: reference - the voice and timbre of <Audio ${st.cislo}> with its words, sung as a light melodic hum; " +
                    "all other sounds are generated around it."
            }
        }
        return vlozPred(text, "detailed_description:", retence)
    }

    fun bezPopisuHlasu(text: String): String {
        val i = text.indexOf("detailed_description:").takeIf { it >= 0 } ?: return bezCasuKonceRepliky(text)
        val konec = Regex("""(?m)^[ \t]*(overall_soundscape|non_diegetic_music):""").find(text, i)?.range?.first ?: text.length
        val blok = text.substring(i, konec)
            .replace(Regex("""(?i)\s*\b(His|Her|Its|Their|The man's|The woman's)\s+voice\s+is\b[^.<]*\."""), "")
            .replace(Regex("""(?i)\bSpeaking as an? [^<.]{0,80}?\b(pace|voice|tone)\b,\s*"""), "Speaking ")
            .replace(Regex("""(?i)\bSpeaking as an? (man|woman|boy|girl|male|female)\b\s*"""), "Speaking ")
            .replace(Regex("""(?i)\bSpeaking\s+(<Subject)"""), "$1")
            .replace(Regex("""((?:[.!?]|</d>)\s+)(\p{Ll})(?=[^.<]{0,100},\s*<Subject \d+>)""")) {
                it.groupValues[1] + it.groupValues[2].uppercase()
            }
        return bezCasuKonceRepliky(souhrnBezRepliky(text.substring(0, i)) + blok + text.substring(konec))
    }

    private fun souhrnBezRepliky(predDetaily: String): String {
        val s = Regex("""(?m)^[ \t]*summary:[ \t]*\n""").find(predDetaily) ?: return predDetaily
        val konec = Regex("""(?m)^[ \t]*[a-z_]+:[ \t]*$""").find(predDetaily, s.range.last + 1)?.range?.first ?: predDetaily.length
        val blok = predDetaily.substring(s.range.last + 1, konec)
        val vety = Regex("""[^.!?\n]*(?:[.!?]+|\n|$)""").findAll(blok).map { it.value }.filter { it.isNotEmpty() }.toList()
        val spatna = Regex("""(?i)\bSpeaking as an?\b|\bsays the line\b""")
        if (vety.none { spatna.containsMatchIn(it) }) return predDetaily
        val novy = vety.filterNot { spatna.containsMatchIn(it) }.joinToString("")
            .replace(Regex(""" {2,}"""), " ").replace(Regex("""(?m) +$"""), "")
        return predDetaily.substring(0, s.range.last + 1) + novy + predDetaily.substring(konec)
    }

    private fun bezCasuKonceRepliky(text: String): String =
        text.replace(Regex("""\s*\bThe (?:line|dialogue|speech) ends at \d+(?:[.,]\d+)? ?(?:seconds|s)\b[^.]*\."""), "")

    private val ROZPOR_ZVUK = Regex(
        """(?i)\b(no (reused|recorded|reference) audio|without (any )?(reused|recorded) audio|only audio is generated|""" +
            """all (the )?(spoken lines|dialogue|audio)\b[^.]{0,80}\bgenerated)""",
    )

    fun bezRozporuOZvuku(text: String): String {
        val zacatek = Regex("""(?m)^[ \t]*summary:""").find(text)?.range?.last ?: return text
        val konec = Regex("""(?m)^[ \t]*(retention_analysis|detailed_description):""").find(text, zacatek)?.range?.first ?: text.length
        val shrnuti = text.substring(zacatek + 1, konec)
        if (!ROZPOR_ZVUK.containsMatchIn(shrnuti)) return text
        val ciste = shrnuti.split('\n').joinToString("\n") { radek ->
            Regex("""[^.!?]*[.!?]+[ \t]*|[^.!?]+""").findAll(radek).map { it.value }
                .filterNot { ROZPOR_ZVUK.containsMatchIn(it) }.joinToString("").trimEnd()
        }
        return text.substring(0, zacatek + 1) + ciste + text.substring(konec)
    }

    private val SEKCE_SHRNUTI = Regex("""(?m)^[ \t]*summary:[ \t]*$""")
    private val DALSI_SEKCE_P = Regex("""(?m)^[ \t]*(summary|retention_analysis|detailed_description|overall_soundscape|non_diegetic_music):""")
    private val VETA_P = Regex("""[^.!?]*[.!?]+\s*|[^.!?]+$""")

    fun souhrnZvuku(text: String): String {
        val audio = Regex("""<Audio (\d+)>""").find(text.substringBefore("summary:"))?.value ?: return text
        val s = SEKCE_SHRNUTI.find(text) ?: return text
        val konec = DALSI_SEKCE_P.find(text, s.range.last)?.let { if (it.groupValues[1] == "summary") null else it }
            ?.range?.first ?: return text
        val blok = text.substring(s.range.last + 1, konec)
        val vety = VETA_P.findAll(blok).map { it.value }.toList()
        val spatna = Regex("""(?i)\b(voices?|dialogue|lines?|speech)\b.*\bgenerated\b|\bgenerated\b.*\b(voices?|dialogue)\b|\b(voices?|lines?|dialogue)\b[^.]*\b(separately|supplied)\b""")
        if (vety.none { spatna.containsMatchIn(it) }) return text
        var nahrazeno = false
        val novy = vety.joinToString("") { v ->
            if (!spatna.containsMatchIn(v)) v
            else if (nahrazeno) ""
            else { nahrazeno = true; "The spoken voices are copied from $audio; all other sounds are generated around them." + Regex("""\s*$""").find(v)!!.value }
        }
        return text.substring(0, s.range.last + 1) + novy + text.substring(konec)
    }

    fun doplnMluvciho(text: String, stopyUseku: List<Stopa>, idMluvcich: Map<String, String>): String {
        val re = Regex("""\b(says|replies|answers|asks|adds|whispers|speaks)\b([^<.]{0,60}?,?\s*""" +
            Regex.escape(hlasZ(0).substringBefore("<Audio")) + """<Audio (\d+)>,?\s*<d>(?:\[[^\]]*\]\s*)?([^<]*)</d>)""")
        return re.replace(text) { m ->
            val zacatekVety = maxOf(
                text.lastIndexOf('.', m.range.first - 1), text.lastIndexOf('\n', m.range.first - 1),
                text.lastIndexOf("</d>", m.range.first - 1).let { if (it < 0) -1 else it + 3 },
            ) + 1
            if (Regex("""\(S\d+\)""").containsMatchIn(text.substring(zacatekVety, m.range.first))) return@replace m.value
            val s = stopyUseku.firstOrNull { it.cislo.toString() == m.groupValues[3] } ?: return@replace m.value
            val kdo = s.umisteni.firstOrNull { norm(it.text) == norm(m.groupValues[4]) }?.kdo?.takeIf { it.isNotBlank() }
                ?: s.mluvci.singleOrNull() ?: return@replace m.value
            val id = idMluvcich.entries.firstOrNull { it.key.equals(kdo, ignoreCase = true) }?.value
            kdo + (id?.let { " ($it)" } ?: "") + " " + m.groupValues[1] + m.groupValues[2]
        }
    }

    private fun vycet(x: List<String>) = if (x.size <= 1) x.joinToString() else x.dropLast(1).joinToString(", ") + " and " + x.last()

    private fun vlozPred(text: String, pole: String, radky: String): String {
        val i = Regex("""(?m)^\s*${Regex.escape(pole)}""").find(text)?.range?.first
            ?: return text.trimEnd() + "\n" + radky + "\n"
        val pred = text.substring(0, i).trimEnd()
        return pred + "\n" + radky + "\n\n" + text.substring(i).trimStart('\n')
    }

    fun stopaFilmu(stopy: List<Stopa>, sekundyUseku: List<Double>): List<Umisteni> =
        stopy.sortedBy { it.usek }.flatMap { s ->
            val zacatek = cz.promptlab.h3video.comfy.SbFilmBuilder.zacatekUsekuS(sekundyUseku, s.usek)
            s.umisteni.map { it.copy(startS = zacatek + it.startS - s.predponaS) }
        }

    fun delkaStopyFilmuS(sekundyUseku: List<Double>): Double =
        cz.promptlab.h3video.comfy.SbFilmBuilder.zacatekUsekuS(sekundyUseku, sekundyUseku.size) + KONEC_STOPY_S

    fun doplnGraf(
        wf: JSONObject, stopy: List<Stopa>, nazvy: Map<File, String>, nKontext: String, nMedia: String,
        zamcena: Boolean = false, idMluvcich: Map<String, String> = emptyMap(),
    ): JSONObject {
        if (stopy.none { it.umisteni.isNotEmpty() }) return wf
        val kontext = wf.getJSONObject(nKontext).getJSONObject("inputs")
        val bridge = wf.getJSONObject(nMedia).getJSONObject("inputs")
        val sekundy = kontext.getString("segment_seconds").split(",").map { it.trim().toDouble() }
        kontext.remove("media")
        var idx = 1
        for (i in 1..bridge.optInt("image_count")) {
            kontext.put("media_$idx", bridge.get("image_$i"))
            kontext.put("media_type_$idx", "image")
            idx++
        }
        wf.remove(nMedia)

        kontext.put("audio_mode", if (zamcena) ZAMCENY_ZVUK else GENEROVANY_ZVUK)

        val useky = wf.keys().asSequence().toList()
            .filter { wf.optJSONObject(it)?.optString("class_type") == "MiniMaxH3EasySegmentStep_SatoDive" }
            .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
        useky.forEachIndexed { k, id ->
            val vstupy = wf.getJSONObject(id).getJSONObject("inputs")
            val p = vstupy.opt("prompt_override") as? String ?: return@forEachIndexed
            vstupy.put(
                "prompt_override",
                if (zamcena) bezPrevzatehoHlasu(p) else sPrevzatymHlasem(p, stopy.filter { it.usek == k }, idMluvcich),
            )
        }

        var id = 700
        fun uzel(trida: String, nazev: String, vstupy: JSONObject): String {
            val k = (id++).toString()
            wf.put(k, JSONObject().put("class_type", trida).put("inputs", vstupy)
                .put("_meta", JSONObject().put("title", nazev)))
            return k
        }
        fun odkaz(k: String) = JSONArray().put(k).put(0)
        fun ticho(s: Double) = JSONObject().put("duration", s).put("sample_rate", VZORKOVANI).put("channels", 2)

        val nacteno = HashMap<File, String>()
        fun doStopy(stopa: String, u: Umisteni): String {
            val nahravka = nacteno.getOrPut(u.soubor) {
                uzel("LoadAudio", "Replika", JSONObject().put("audio", nazvy.getValue(u.soubor)))
            }
            val predsazka = uzel("EmptyAudio", "Ticho před replikou", ticho(u.startS))
            val posunuta = uzel("AudioConcat", "Replika v čase", JSONObject()
                .put("audio1", odkaz(predsazka)).put("audio2", odkaz(nahravka)).put("direction", "after"))
            return uzel("AudioMerge", "Do stopy", JSONObject()
                .put("audio1", odkaz(stopa)).put("audio2", odkaz(posunuta)).put("merge_method", "add"))
        }

        if (zamcena) {
            var stopa = uzel("EmptyAudio", "Stopa filmu", ticho(delkaStopyFilmuS(sekundy)))
            stopaFilmu(stopy, sekundy).forEach { u -> stopa = doStopy(stopa, u) }
            kontext.put("media_$idx", odkaz(stopa))
            kontext.put("media_type_$idx", "audio")
            return wf
        }
        stopy.filter { it.umisteni.isNotEmpty() }.sortedBy { it.cislo }.forEach { s ->
            var stopa = uzel("EmptyAudio", "Stopa ${s.cislo} – úsek ${s.usek + 1}", ticho(s.delkaStopyS))
            s.umisteni.forEach { u -> stopa = doStopy(stopa, u) }
            kontext.put("media_$idx", odkaz(stopa))
            kontext.put("media_type_$idx", "audio")
            idx++
        }
        return wf
    }
}
