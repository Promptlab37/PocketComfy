package cz.promptlab.h3video.data

import android.content.Context
import androidx.compose.runtime.Immutable
import org.json.JSONObject

class LtxStore(ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun load(): LtxScene = runCatching {
        val j = JSONObject(sp.getString(KEY, "{}")!!)
        LtxScene(
            rezim = runCatching { LtxRezim.valueOf(j.optString("rezim")) }
                .getOrDefault(LtxRezim.OBRAZEK),

            obrazek = j.optString("obrazek").takeIf { it.isNotBlank() }
                ?.let { java.io.File(it) }?.takeIf { it.exists() },
            zvuk = j.optString("zvuk").takeIf { it.isNotBlank() }
                ?.let { java.io.File(it) }?.takeIf { it.exists() },
            zvukSekund = j.optDouble("zvukSekund", 0.0).toFloat(),
            popis = j.optString("popis"),
            pomer = runCatching { LtxPomer.valueOf(j.optString("pomer")) }
                .getOrDefault(LtxPomer.NA_VYSKU),
            sekundy = j.optDouble("sekundy", 5.0).toFloat()
                .coerceIn(LtxScene.MIN_SEKUND, LtxScene.MAX_SEKUND),
            lora = EditLora(
                name = j.optString("lora"),
                strength = j.optDouble("loraSila", 0.8).toFloat().coerceIn(0f, 2f),
            ),
            dalsiLory = j.optJSONArray("dalsiLory")?.let { a ->
                (0 until a.length()).mapNotNull { i -> a.optJSONObject(i) }.map { o ->
                    EditLora(name = o.optString("name"), strength = o.optDouble("sila", 0.8).toFloat().coerceIn(0f, 2f))
                }.filter { it.name.isNotBlank() }
            }.orEmpty(),
        )
    }.getOrDefault(LtxScene())

    fun save(s: LtxScene) {
        sp.edit().putString(
            KEY,
            JSONObject()
                .put("rezim", s.rezim.name)
                .put("sekundy", s.sekundy.toDouble())
                .put("obrazek", s.obrazek?.absolutePath ?: "")
                .put("zvuk", s.zvuk?.absolutePath ?: "")
                .put("zvukSekund", s.zvukSekund.toDouble())
                .put("popis", s.popis)
                .put("pomer", s.pomer.name)
                .put("lora", s.lora.name)
                .put("loraSila", s.lora.strength.toDouble())
                .put("dalsiLory", org.json.JSONArray().apply {
                    s.dalsiLory.forEach { put(JSONObject().put("name", it.name).put("sila", it.strength.toDouble())) }
                })
                .toString()
        ).apply()
    }

    private companion object { const val KEY = "ltxScene" }
}
