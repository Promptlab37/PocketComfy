package cz.promptlab.h3video.data

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import java.io.File

class LongMmStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "longmm").also { it.mkdirs() }

    fun zahozene(): Set<String> =
        sp.getStringSet(KEY_ZAHOZENE, emptySet())?.toSet() ?: emptySet()

    fun zahod(klice: Collection<String>) {
        if (klice.isEmpty()) return
        sp.edit().putStringSet(KEY_ZAHOZENE, zahozene() + klice).apply()
    }

    fun vratZahozene(klice: Collection<String>) {
        sp.edit().putStringSet(KEY_ZAHOZENE, zahozene() - klice.toSet()).apply()
    }

    fun refFile(i: Int): File = File(dir(), "ref$i.png")

    fun load(): LongMmScene = runCatching {
        val j = org.json.JSONObject(sp.getString(KEY, "{}")!!)
        val refy = j.optJSONArray("reference")
        LongMmScene(
            rezim = runCatching { LongMmRezim.valueOf(j.optString("rezim")) }
                .getOrDefault(LongMmRezim.PRVNI),
            prompt = j.optString("prompt"),
            sekundy = j.optInt("sekundy", 5),
            rozliseni = runCatching { LongMmRozliseni.valueOf(j.optString("rozliseni")) }
                .getOrDefault(LongMmRozliseni.R480),
            pomer = runCatching { LongMmPomer.valueOf(j.optString("pomer")) }
                .getOrDefault(LongMmPomer.NASIRKU),

            reference = (0 until (refy?.length() ?: 0))
                .mapNotNull { refy!!.optString(it).takeIf { p -> p.isNotBlank() } }
                .map { File(it) }.filter { it.exists() }.map { LongMmRef(it) },
            zdroj = j.optString("zdroj").takeIf { it.isNotBlank() }
                ?.let { File(it) }?.takeIf { it.exists() },
            latent = j.optString("latent"),
            model = runCatching { LongMmModel.valueOf(j.optString("model")) }
                .getOrDefault(LongMmModel.TURBO),
            kroky = j.optInt("kroky", LongMmModel.TURBO.kroky)
                .coerceIn(LongMmScene.MIN_KROKU, LongMmScene.MAX_KROKU),
            loraSila = j.optDouble("loraSila", -1.0).toFloat(),
            krokyNahore = j.optInt("krokyNahore", -1),
            dvaPruchodyVolba = j.optInt("dvaPruchodyVolba", -1),

            pozornost = j.optString("pozornost").takeIf { it.isNotBlank() }
                ?.let { runCatching { LongMmPozornost.valueOf(it) }.getOrNull() }
                ?: if (j.optBoolean("sage", true)) LongMmPozornost.SAGE
                else LongMmPozornost.SERVER,
            referenceVNavazani = j.optBoolean("referenceVNavazani"),
            ostrost = j.optDouble("ostrost", 0.0).toFloat().coerceIn(-1f, 1f),
            realismus = j.optBoolean("realismus"),
            realismusSila = j.optDouble("realismusSila", 0.7).toFloat().coerceIn(0f, 1.5f),
            detaily = j.optBoolean("detaily"),
            detailySila = j.optDouble("detailySila", cz.promptlab.h3video.comfy.DetailyLora.VYCHOZI.toDouble()).toFloat()
                .takeIf { it.isFinite() }?.coerceIn(cz.promptlab.h3video.comfy.DetailyLora.MIN, cz.promptlab.h3video.comfy.DetailyLora.MAX)
                ?: cz.promptlab.h3video.comfy.DetailyLora.VYCHOZI,
            hudba = j.optBoolean("hudba", true),
            nazev = j.optString("nazev").ifBlank { "zaber" },
        )
    }.getOrDefault(LongMmScene())

    fun save(s: LongMmScene) {
        val refy = org.json.JSONArray()
        s.reference.forEach { refy.put(it.soubor.absolutePath) }
        sp.edit().putString(
            KEY,
            org.json.JSONObject()
                .put("rezim", s.rezim.name)
                .put("prompt", s.prompt)
                .put("sekundy", s.sekundy)
                .put("rozliseni", s.rozliseni.name)
                .put("pomer", s.pomer.name)
                .put("reference", refy)
                .put("zdroj", s.zdroj?.absolutePath ?: "")
                .put("latent", s.latent)
                .put("model", s.model.name)
                .put("kroky", s.kroky)
                .put("loraSila", s.loraSila.toDouble())
                .put("krokyNahore", s.krokyNahore)
                .put("dvaPruchodyVolba", s.dvaPruchodyVolba)
                .put("pozornost", s.pozornost.name)
                .put("referenceVNavazani", s.referenceVNavazani)
                .put("ostrost", s.ostrost.toDouble())
                .put("realismus", s.realismus)
                .put("realismusSila", s.realismusSila.toDouble())
                .put("detaily", s.detaily)
                .put("detailySila", s.detailySila.toDouble())
                .put("hudba", s.hudba)
                .put("nazev", s.nazev)
                .toString()
        ).apply()
    }

    private companion object {
        const val KEY = "longMmScene"
        const val KEY_ZAHOZENE = "longMmZahozene"
    }
}
