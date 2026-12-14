package cz.promptlab.h3video.data

import android.content.Context
import androidx.compose.runtime.Immutable
import java.io.File

class VideoKartyStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "uprava").also { it.mkdirs() }

    fun refFile(key: Int): File = File(dir(), "ref_$key.jpg")

    fun postavaFile(): File = File(dir(), "postava.png")

    fun zadaniReferenceFile(): File = File(dir(), "zadani_reference.png")

    fun hlasVzorekFile(pripona: String): File = File(dir(), "hlas_${cz.promptlab.h3video.util.jedinecnyCas()}.$pripona")

    private fun soubor(cesta: String): File? =
        cesta.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }

    fun loadUprava(): UpravaScene = runCatching {
        val j = org.json.JSONObject(sp.getString(K_UPRAVA, "{}")!!)
        val refs = j.optJSONArray("refs")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AioSlot(key = o.optInt("key", i + 1), image = soubor(o.optString("image")))
            }
        }?.takeIf { it.isNotEmpty() } ?: listOf(AioSlot(key = 1))
        UpravaScene(
            video = soubor(j.optString("video")),
            rezim = runCatching { UpravaRezim.valueOf(j.optString("rezim")) }
                .getOrDefault(UpravaRezim.PREMALOVAT),
            popis = j.optString("popis"),
            maskTarget = j.optString("maskTarget"),
            maskObjects = j.optInt("maskObjects", 1).coerceIn(1, 3),
            refs = refs,
            sekundy = j.optDouble("sekundy", 5.0).toFloat().coerceIn(2f, 15f),
            postava = soubor(j.optString("postava")),
            kohoVymenit = j.optString("kohoVymenit"),
            naVysku = j.optBoolean("naVysku", true),
            videoSekund = j.optDouble("videoSekund", 0.0).toFloat(),
            motorPostavy = runCatching { PostavaMotor.valueOf(j.optString("motorPostavy")) }
                .getOrDefault(PostavaMotor.SCAIL),
            predlohaDruh = runCatching { PredlohaDruh.valueOf(j.optString("predlohaDruh")) }
                .getOrDefault(PredlohaDruh.POZA),
            predlohaRychle = j.optBoolean("predlohaRychle", true),
            zadaniRychle = j.optBoolean("zadaniRychle", true),
            zadaniReference = soubor(j.optString("zadaniReference")),
            predlohaSekundy = j.optDouble("predlohaSekundy", 5.0).toFloat(),
            postavaOd = j.optDouble("postavaOd", 0.0).toFloat(),

            postavaDo = j.optDouble("postavaDo", 0.0).toFloat().coerceAtLeast(0f),
            videoSirka = j.optInt("videoSirka", 0),
            videoVyska = j.optInt("videoVyska", 0),
            videoSnimku = j.optInt("videoSnimku", 0),
            videoMaZvuk = j.optBoolean("videoMaZvuk", true),
            hlasId = j.optString("hlasId"),
            hlasNazev = j.optString("hlasNazev"),
            hlasVzorek = soubor(j.optString("hlasVzorek")),
            rychlost = j.optDouble("rychlost", 1.5).toFloat().takeIf { it.isFinite() }
                ?.coerceIn(UpravaScene.RYCHLOST_MIN, UpravaScene.RYCHLOST_MAX) ?: 1.5f,
            rychlostCast = j.optBoolean("rychlostCast", false),
            rychlostOd = j.optDouble("rychlostOd", 0.0).toFloat().takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f,
            rychlostDo = j.optDouble("rychlostDo", 0.0).toFloat().takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f,
            rychlostNabeh = j.optDouble("rychlostNabeh", 0.5).toFloat().takeIf { it.isFinite() }?.coerceIn(0f, 5f) ?: 0.5f,
        )
    }.getOrDefault(UpravaScene())

    fun saveUprava(s: UpravaScene) {
        val refs = org.json.JSONArray()
        s.refs.forEach {
            refs.put(org.json.JSONObject().put("key", it.key).put("image", it.image?.absolutePath ?: ""))
        }
        sp.edit().putString(
            K_UPRAVA,
            org.json.JSONObject()
                .put("video", s.video?.absolutePath ?: "")
                .put("rezim", s.rezim.name)
                .put("popis", s.popis)
                .put("maskTarget", s.maskTarget)
                .put("maskObjects", s.maskObjects)
                .put("refs", refs)
                .put("sekundy", s.sekundy.toDouble())
                .put("postava", s.postava?.absolutePath ?: "")
                .put("kohoVymenit", s.kohoVymenit)
                .put("naVysku", s.naVysku)
                .put("videoSekund", s.videoSekund.toDouble())
                .put("motorPostavy", s.motorPostavy.name)
                .put("predlohaDruh", s.predlohaDruh.name)
                .put("predlohaRychle", s.predlohaRychle)
                .put("zadaniRychle", s.zadaniRychle)
                .put("zadaniReference", s.zadaniReference?.absolutePath ?: "")
                .put("predlohaSekundy", s.predlohaSekundy.toDouble())
                .put("postavaOd", s.postavaOd.toDouble())
                .put("postavaDo", s.postavaDo.toDouble())
                .put("videoSirka", s.videoSirka)
                .put("videoVyska", s.videoVyska)
                .put("videoSnimku", s.videoSnimku)
                .put("videoMaZvuk", s.videoMaZvuk)
                .put("hlasId", s.hlasId)
                .put("hlasNazev", s.hlasNazev)
                .put("hlasVzorek", s.hlasVzorek?.absolutePath ?: "")
                .put("rychlost", s.rychlost.toDouble())
                .put("rychlostCast", s.rychlostCast)
                .put("rychlostOd", s.rychlostOd.toDouble())
                .put("rychlostDo", s.rychlostDo.toDouble())
                .put("rychlostNabeh", s.rychlostNabeh.toDouble())
                .toString()
        ).apply()
    }

    fun loadVylepseni(): VylepseniScene = runCatching {
        val j = org.json.JSONObject(sp.getString(K_VYLEPSENI, "{}")!!)
        VylepseniScene(
            video = soubor(j.optString("video")),
            rezim = runCatching { VylepseniRezim.valueOf(j.optString("rezim")) }
                .getOrDefault(VylepseniRezim.ZVETSIT),
            upscaler = runCatching { Upscaler.valueOf(j.optString("upscaler")) }
                .getOrDefault(Upscaler.SEEDVR2),
            upscaleResolution = j.optInt("upscaleResolution", 1080).coerceIn(720, 2160),
            upscaleMultiplier = j.optInt("upscaleMultiplier", 2).coerceIn(2, 4),
            nasobek = j.optInt("nasobek", 2).takeIf { it in VylepseniScene.NASOBKY } ?: 2,
            zpomalit = j.optBoolean("zpomalit", false),
            sirka = j.optInt("sirka", 0),
            vyska = j.optInt("vyska", 0),
            snimku = j.optInt("snimku", 0),
            sekund = j.optDouble("sekund", 0.0).toFloat().takeIf { it.isFinite() && it >= 0f } ?: 0f,
            maZvuk = j.optBoolean("maZvuk", true),
        ).let { s -> if (s.video == null) s.copy(sirka = 0, vyska = 0, snimku = 0, sekund = 0f) else s }
    }.getOrDefault(VylepseniScene())

    fun saveVylepseni(s: VylepseniScene) {
        sp.edit().putString(
            K_VYLEPSENI,
            org.json.JSONObject()
                .put("video", s.video?.absolutePath ?: "")
                .put("rezim", s.rezim.name)
                .put("upscaler", s.upscaler.name)
                .put("upscaleResolution", s.upscaleResolution)
                .put("upscaleMultiplier", s.upscaleMultiplier)
                .put("nasobek", s.nasobek)
                .put("zpomalit", s.zpomalit)
                .put("sirka", s.sirka)
                .put("vyska", s.vyska)
                .put("snimku", s.snimku)
                .put("sekund", s.sekund.toDouble())
                .put("maZvuk", s.maZvuk)
                .toString()
        ).apply()
    }

    fun previsDir(): File = File(ctx.filesDir, "previs").also { it.mkdirs() }

    fun previsFotka(index: Int): File = File(previsDir(), "postava_${index}_${cz.promptlab.h3video.util.jedinecnyCas()}.png")

    fun loadPrevis(): PrevisScene = runCatching {
        val j = org.json.JSONObject(sp.getString(K_PREVIS, "{}")!!)
        if (j.optInt("verze") != 2) return@runCatching PrevisSablona.vychozi()
        fun f(o: org.json.JSONObject, k: String, v: Float) = o.optDouble(k, v.toDouble()).toFloat()
        val sada = runCatching { PrevisSada.valueOf(j.optString("sada")) }.getOrDefault(PrevisSada.OBYVAK)
        val kusy = j.optJSONArray("kusy")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PrevisKus(
                    id = o.optInt("id"), nazevCs = o.optString("cs"), nazevEn = o.optString("en"),
                    tvar = runCatching { PrevisTvar.valueOf(o.optString("tvar")) }.getOrDefault(PrevisTvar.KVADR),
                    x = f(o, "x", 0f), y = f(o, "y", 0f), sx = f(o, "sx", 1f), sy = f(o, "sy", 1f), sz = f(o, "sz", 1f),
                    z = f(o, "z", 0f), rot = f(o, "rot", 0f),
                )
            }
        } ?: sada.nabytek()
        val postavy = j.optJSONArray("postavy")?.let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                PrevisPostava(
                    startX = f(o, "sx", 0f), startY = f(o, "sy", 0f), cilX = f(o, "cx", 0f), cilY = f(o, "cy", 0f),
                    akce = runCatching { PrevisAkce.valueOf(o.optString("akce")) }.getOrDefault(PrevisAkce.JDE),
                    fotka = soubor(o.optString("fotka")),
                    jmeno = o.optString("jmeno"), knihovnaId = o.optString("knihovna"), vzhledEn = o.optString("vzhled"),
                    vyska = runCatching { PrevisVyska.valueOf(o.optString("vyska")) }.getOrDefault(PrevisVyska.DOSPELY),
                    divaSe = o.optInt("divaSe", -1),
                )
            }
        }?.take(PrevisScene.MAX_POSTAV) ?: emptyList()
        val k = j.optJSONObject("kamera") ?: org.json.JSONObject()
        PrevisScene(
            sada = sada, kusy = kusy, postavy = postavy,
            kamera = PrevisKamera(
                x = f(k, "x", 0f), y = f(k, "y", -2f),
                vyska = runCatching { PrevisVyskaKamery.valueOf(k.optString("vyska")) }.getOrDefault(PrevisVyskaKamery.OCNI),
                ohnisko = k.optInt("ohnisko", 35).takeIf { it in PrevisKamera.OBJEKTIVY } ?: 35,
                zaber = runCatching { PrevisZaber.valueOf(k.optString("zaber")) }.getOrDefault(PrevisZaber.POLOCELEK),
                na = k.optInt("na", 0),
                pohyb = runCatching { PrevisPohyb.valueOf(k.optString("pohyb")) }.getOrDefault(PrevisPohyb.STATICKA),
                mira = f(k, "mira", 0.5f),
            ),
            sablona = runCatching { PrevisSablona.valueOf(j.optString("sablona")) }.getOrNull(),
            sekundy = j.optDouble("sekundy", 6.0).toFloat().coerceIn(PrevisScene.MIN_S, PrevisScene.MAX_S),
            naVysku = j.optBoolean("naVysku", false),
            popis = j.optString("popis"),
            rychle = j.optBoolean("rychle", true),
        )
    }.getOrDefault(PrevisSablona.vychozi())

    fun savePrevis(s: PrevisScene) {
        val kusy = org.json.JSONArray()
        s.kusy.forEach { k ->
            kusy.put(org.json.JSONObject().put("id", k.id).put("cs", k.nazevCs).put("en", k.nazevEn).put("tvar", k.tvar.name)
                .put("x", k.x.toDouble()).put("y", k.y.toDouble()).put("sx", k.sx.toDouble()).put("sy", k.sy.toDouble())
                .put("sz", k.sz.toDouble()).put("z", k.z.toDouble()).put("rot", k.rot.toDouble()))
        }
        val postavy = org.json.JSONArray()
        s.postavy.forEach { p ->
            postavy.put(org.json.JSONObject()
                .put("sx", p.startX.toDouble()).put("sy", p.startY.toDouble())
                .put("cx", p.cilX.toDouble()).put("cy", p.cilY.toDouble())
                .put("akce", p.akce.name).put("fotka", p.fotka?.absolutePath ?: "")
                .put("jmeno", p.jmeno).put("knihovna", p.knihovnaId).put("vzhled", p.vzhledEn)
                .put("vyska", p.vyska.name).put("divaSe", p.divaSe))
        }
        val k = s.kamera
        sp.edit().putString(
            K_PREVIS,
            org.json.JSONObject()
                .put("verze", 2)
                .put("sada", s.sada.name)
                .put("kusy", kusy)
                .put("postavy", postavy)
                .put("kamera", org.json.JSONObject().put("x", k.x.toDouble()).put("y", k.y.toDouble()).put("vyska", k.vyska.name)
                    .put("ohnisko", k.ohnisko).put("zaber", k.zaber.name).put("na", k.na).put("pohyb", k.pohyb.name)
                    .put("mira", k.mira.toDouble()))
                .put("sablona", s.sablona?.name ?: "")
                .put("sekundy", s.sekundy.toDouble())
                .put("naVysku", s.naVysku)
                .put("popis", s.popis)
                .put("rychle", s.rychle)
                .toString()
        ).apply()
    }

    fun loadPohyb(): PohybRezim =
        runCatching { PohybRezim.valueOf(sp.getString(K_POHYB, "")!!) }.getOrDefault(PohybRezim.HUDBA)

    fun savePohyb(r: PohybRezim) {
        sp.edit().putString(K_POHYB, r.name).apply()
    }

    private companion object {
        const val K_UPRAVA = "upravaVideaScene"
        const val K_VYLEPSENI = "vylepseniVideaScene"
        const val K_POHYB = "pohybRezim"
        const val K_PREVIS = "previsScene"
    }
}
