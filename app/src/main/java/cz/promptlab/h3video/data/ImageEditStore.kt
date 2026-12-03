package cz.promptlab.h3video.data

import android.content.Context
import cz.promptlab.h3video.util.ImageUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ImageEditStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "edit").apply { mkdirs() }

    fun imageFile(druh: String) = File(dir(), "$druh.png")

    fun newReferenceFile() = File(dir(), "reference_${UUID.randomUUID()}.png")

    fun save(s: ImageEditScene) {
        sp.edit().putString(
            "editScene",
            JSONObject()
                .put("source", s.source?.name ?: "")
                .put("person", s.person?.name ?: "")
                .put("moreReferences", JSONArray().apply {
                    s.moreReferences.forEach { put(it.file.name) }
                })
                .put("prompt", s.prompt)
                .put("qwen21Steps", s.qwen21Steps)
                .put("qwen21Resolution", s.qwen21Resolution.name)
                .put("qwen21CacheDevice", s.qwen21CacheDevice.name)
                .put("qwen21CachePrecision", s.qwen21CachePrecision.name)
                .put("qwen21Transparent", s.qwen21Transparent)
                .put("qwen21Detailer", s.qwen21Detailer)
                .put("flux3Pup", s.flux3Pup)
                .put("flux3PupOdvazany", s.flux3PupOdvazany)
                .put("qwen21Vylepsit", s.qwen21Vylepsit)
                .put("sensenovaTurbo", s.sensenovaTurbo)
                .put("sensenovaVylepsit", s.sensenovaVylepsit)
                .put("sensenovaSamooprava", s.sensenovaSamooprava)
                .put("vylepsit", s.vylepsit)
                .put("modelLoras", EditLoras.encode(s.modelLoras))
                .put("megapixels", s.megapixels.toDouble())
                .put("aspect", s.aspect.name)
                .put("motor", s.motor.name)
                .put("h3Velikost", s.h3Velikost.name)
                .toString()
        ).apply()
    }

    fun load(): ImageEditScene {
        val raw = sp.getString("editScene", "") ?: ""
        return runCatching {
            val root = JSONObject(raw)

            fun obrazek(klic: String): File? = root.optString(klic).takeIf { it.isNotBlank() }
                ?.let { File(dir(), it) }?.takeIf { it.exists() }

            val src = obrazek("source")
            val osoba = obrazek("person")
            val dalsi = root.optJSONArray("moreReferences")?.let { arr ->
                (0 until arr.length()).mapNotNull { index ->
                    arr.optString(index).takeIf { it.isNotBlank() }
                        ?.let { File(dir(), it) }?.takeIf { it.exists() }
                        ?.let { EditReference(it, ImageUtils.loadFileThumb(it)) }
                }
            }.orEmpty().take(ImageEditScene.MAX_QWEN21_REFERENCES - if (osoba != null) 1 else 0)
            ImageEditScene(
                source = src,
                thumb = src?.let { ImageUtils.loadFileThumb(it) },
                person = osoba,
                personThumb = osoba?.let { ImageUtils.loadFileThumb(it) },
                moreReferences = dalsi,
                prompt = root.optString("prompt"),
                qwen21Steps = root.optInt("qwen21Steps", 25).coerceIn(10, 50),
                qwen21Resolution = enumOrDefault(
                    root.optString("qwen21Resolution"), Qwen21Resolution.STANDARD,
                ),
                qwen21CacheDevice = enumOrDefault(
                    root.optString("qwen21CacheDevice"), Qwen21CacheDevice.AUTO,
                ),
                qwen21CachePrecision = enumOrDefault(
                    root.optString("qwen21CachePrecision"), Qwen21CachePrecision.DEFAULT,
                ),
                qwen21Transparent = root.optBoolean("qwen21Transparent", false),
                qwen21Detailer = root.optBoolean("qwen21Detailer", false),
                flux3Pup = root.optBoolean("flux3Pup", true),
                flux3PupOdvazany = root.optBoolean("flux3PupOdvazany", true),
                qwen21Vylepsit = root.optBoolean("qwen21Vylepsit", true),
                sensenovaTurbo = root.optBoolean("sensenovaTurbo", false),
                sensenovaVylepsit = root.optBoolean("sensenovaVylepsit", true),
                sensenovaSamooprava = root.optBoolean("sensenovaSamooprava", true),
                vylepsit = root.optBoolean("vylepsit", true),
                modelLoras = EditLoras.decode(root.optJSONObject("modelLoras")),

                motor = if (root.optString("motor") == "QWEN") EditMotor.QWEN21 else
                    EditMotor.entries.firstOrNull { it.name == root.optString("motor") }

                        ?: EditMotor.QWEN21,
                megapixels = root.optDouble("megapixels", 1.0).toFloat(),
                aspect = runCatching { Aspect.valueOf(root.optString("aspect")) }
                    .getOrDefault(Aspect.SQUARE_1_1),
                h3Velikost = runCatching { cz.promptlab.h3video.data.H3ImageVelikost.valueOf(root.optString("h3Velikost")) }
                    .getOrDefault(cz.promptlab.h3video.data.H3ImageVelikost.MP4),
            )
        }.getOrDefault(ImageEditScene())
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(raw: String, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == raw } ?: fallback
}
