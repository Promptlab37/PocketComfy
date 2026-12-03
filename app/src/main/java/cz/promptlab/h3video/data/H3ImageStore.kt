package cz.promptlab.h3video.data

import android.content.Context
import cz.promptlab.h3video.util.ImageUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class H3ImageStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "h3image").apply { mkdirs() }

    fun novyNazev(): File = File(dir(), "fotka_${UUID.randomUUID()}.jpg")

    fun save(s: H3ImageScene) {
        sp.edit().putString(
            KEY,
            JSONObject()
                .put("fotky", JSONArray().apply { s.fotky.forEach { put(it.file.name) } })
                .put("prompt", s.prompt)
                .put("dej", s.dej)
                .put("aspect", s.aspect.name)
                .put("velikost", s.velikost.name)
                .put("rezim", s.rezim.name)
                .put("panely", s.panely.name)
                .put("tvarPanelu", s.tvarPanelu.name)
                .put("nahodnySeed", s.nahodnySeed)
                .put("seed", s.seed)
                .put("loras", H3ImageLoras.encode(s.loras))
                .toString(),
        ).apply()
    }

    fun load(): H3ImageScene {
        val raw = sp.getString(KEY, "") ?: ""
        if (raw.isBlank()) return H3ImageScene()
        return runCatching {
            val j = JSONObject(raw)

            val fotky = j.optJSONArray("fotky")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    a.optString(i).takeIf { it.isNotBlank() }?.let { File(dir(), it) }
                        ?.takeIf { it.exists() && it.length() > 0 }
                        ?.let { H3ImageFotka(it, ImageUtils.loadFileThumb(it)) }
                }
            }.orEmpty().take(H3ImageScene.MAX_FOTEK)
            H3ImageScene(
                fotky = fotky,
                prompt = j.optString("prompt"),
                dej = j.optString("dej"),
                aspect = Aspect.entries.firstOrNull { it.name == j.optString("aspect") }
                    ?.takeIf { it in H3ImageScene.POMERY } ?: Aspect.SQUARE_1_1,
                velikost = H3ImageVelikost.entries.firstOrNull { it.name == j.optString("velikost") }
                    ?: H3ImageVelikost.MP4,
                rezim = H3ImageRezim.entries.firstOrNull { it.name == j.optString("rezim") } ?: H3ImageRezim.OBRAZEK,
                panely = H3ImagePanely.entries.firstOrNull { it.name == j.optString("panely") } ?: H3ImagePanely.P9,
                tvarPanelu = H3ImageTvar.entries.firstOrNull { it.name == j.optString("tvarPanelu") } ?: H3ImageTvar.NASIRKU,
                nahodnySeed = j.optBoolean("nahodnySeed", true),
                seed = j.optLong("seed", 42L),
                loras = H3ImageLoras.decode(j.optJSONArray("loras")),
            )
        }.getOrDefault(H3ImageScene())
    }

    private companion object {
        const val KEY = "h3imageScene"
    }
}
