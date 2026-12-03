package cz.promptlab.h3video.data

import android.content.Context
import cz.promptlab.h3video.util.ImageUtils
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class AioStore(private val ctx: Context) {

    private val sp = ctx.getSharedPreferences("h3video", Context.MODE_PRIVATE)

    fun dir(): File = File(ctx.filesDir, "aio").apply { mkdirs() }

    fun imageFile(druh: String, key: Int) = File(dir(), "${druh}_$key.jpg")

    fun save(s: AioScene) {
        fun slots(list: List<AioSlot>) = JSONArray().also { arr ->
            list.forEach {
                arr.put(
                    JSONObject()
                        .put("key", it.key)
                        .put("image", it.image?.name ?: "")
                        .put("position", it.position)
                )
            }
        }
        sp.edit().putString(
            "aioScene",
            JSONObject()
                .put("mode", s.mode.name)
                .put("prompt", s.prompt)
                .put("seconds", s.seconds.toDouble())
                .put("first", slots(listOf(s.first)))
                .put("last", slots(listOf(s.last)))
                .put("useLastFrame", s.useLastFrame)
                .put("refs", slots(s.refs))
                .put("keys", slots(s.keys))

                .put("refVideo", s.refVideo?.absolutePath ?: "")
                .put("refVideoAudio", s.refVideoAudio)
                .put("sourceVideo", s.sourceVideo?.absolutePath ?: "")
                .put("upscaler", s.upscaler.name)
                .put("upscaleResolution", s.upscaleResolution)
                .put("upscaleMultiplier", s.upscaleMultiplier)
                .put("sheetPanels", s.sheetPanels)
                .put("sheetPhotoreal", s.sheetPhotoreal)
                .put("maskTarget", s.maskTarget)
                .put("maskObjects", s.maskObjects)

                .put("dialogHiggs", s.dialogHiggs)
                .put("zacitFotkou", s.zacitFotkou)
                .put("roleRef", JSONObject().also { o -> s.roleRef.forEach { (k, r) -> o.put(k.toString(), r.name) } })
                .put("hlasyRef", JSONObject().also { o ->
                    s.hlasyRef.forEach { (k, v) ->
                        when (v) {
                            is VoiceSource.Library -> o.put(k.toString(), JSONObject().put("id", v.voiceId).put("name", v.voiceName))

                            is VoiceSource.Sample -> o.put(k.toString(), JSONObject().put("sample", v.file.name).put("name", v.label))
                        }
                    }
                })
                .put("repliky", JSONArray().also { arr ->
                    s.repliky.forEach { l ->
                        arr.put(JSONObject()
                            .put("key", l.key).put("speaker", l.speakerKey).put("text", l.text)
                            .put("spoken", l.spokenText).put("spokenVoice", l.spokenVoice).put("pokus", l.pokus)
                            .put("audio", l.audio?.name ?: "").put("seconds", l.audioSeconds.toDouble()))
                    }
                })
                .toString()
        ).apply()
    }

    fun load(): AioScene {
        val raw = sp.getString("aioScene", "") ?: ""
        if (raw.isBlank()) return AioScene()
        return runCatching {
            val root = JSONObject(raw)
            fun slots(key: String, vychozi: List<AioSlot>): List<AioSlot> {
                val arr = root.optJSONArray(key) ?: return vychozi
                val out = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)

                    val image = o.optString("image").takeIf { it.isNotBlank() }
                        ?.let { File(dir(), it) }?.takeIf { it.exists() }
                    AioSlot(
                        key = o.optInt("key", i + 1),
                        image = image,
                        thumb = image?.let { ImageUtils.loadFileThumb(it) },
                        position = o.optInt("position", 1),
                    )
                }
                return out.ifEmpty { vychozi }
            }
            fun video(key: String): File? = root.optString(key).takeIf { it.isNotBlank() }
                ?.let { File(it) }?.takeIf { it.exists() }

            AioScene(
                mode = runCatching { AioMode.valueOf(root.optString("mode")) }
                    .getOrDefault(AioMode.TEXT),
                prompt = root.optString("prompt"),
                seconds = root.optDouble("seconds", 5.0).toFloat(),
                first = slots("first", listOf(AioSlot(key = 1))).first(),
                last = slots("last", listOf(AioSlot(key = 2))).first(),
                useLastFrame = root.optBoolean("useLastFrame", false),
                refs = slots("refs", listOf(AioSlot(key = 1))),
                keys = slots("keys", listOf(AioSlot(key = 1))),
                refVideo = video("refVideo"),
                refVideoAudio = root.optBoolean("refVideoAudio", false),
                sourceVideo = video("sourceVideo"),
                upscaler = runCatching { Upscaler.valueOf(root.optString("upscaler")) }
                    .getOrDefault(Upscaler.SEEDVR2),
                upscaleResolution = root.optInt("upscaleResolution", 1080),
                upscaleMultiplier = root.optInt("upscaleMultiplier", 2),
                sheetPanels = root.optInt("sheetPanels", 6),
                sheetPhotoreal = root.optBoolean("sheetPhotoreal", false),
                maskTarget = root.optString("maskTarget"),
                maskObjects = root.optInt("maskObjects", 1).coerceIn(1, 8),
                dialogHiggs = root.optBoolean("dialogHiggs", false),
                zacitFotkou = root.optBoolean("zacitFotkou", false),
                roleRef = root.optJSONObject("roleRef")?.let { o ->
                    o.keys().asSequence().mapNotNull { k ->
                        val r = runCatching { RoleReference.valueOf(o.optString(k)) }.getOrNull() ?: return@mapNotNull null
                        k.toIntOrNull()?.let { it to r }
                    }.toMap()
                }.orEmpty(),
                hlasyRef = root.optJSONObject("hlasyRef")?.let { o ->
                    o.keys().asSequence().mapNotNull { k ->
                        val v = o.optJSONObject(k) ?: return@mapNotNull null
                        val vzorek = v.optString("sample").takeIf { it.isNotBlank() }?.let { File(dir(), it) }?.takeIf { it.exists() }
                        val hlas: VoiceSource = when {
                            vzorek != null -> VoiceSource.Sample(vzorek, v.optString("name", vzorek.name))
                            v.optString("id").isNotBlank() -> VoiceSource.Library(v.optString("id"), v.optString("name", v.optString("id")))
                            else -> return@mapNotNull null
                        }
                        k.toIntOrNull()?.let { it to hlas }
                    }.toMap()
                }.orEmpty(),
                repliky = root.optJSONArray("repliky")?.let { arr ->
                    (0 until arr.length()).map { i ->
                        val o = arr.getJSONObject(i)
                        val audio = o.optString("audio").takeIf { it.isNotBlank() }
                            ?.let { File(dir(), it) }?.takeIf { it.exists() }
                        Line(
                            key = o.optInt("key", i + 1), speakerKey = o.optInt("speaker", 1), text = o.optString("text"),
                            audio = audio, status = if (audio != null) VoiceStatus.READY else VoiceStatus.NONE,
                            spokenText = o.optString("spoken"), spokenVoice = o.optString("spokenVoice"),
                            pokus = o.optInt("pokus", 0), audioSeconds = o.optDouble("seconds", 0.0).toFloat(),
                        )
                    }
                }?.ifEmpty { null } ?: listOf(Line(key = 1, speakerKey = 1)),
            )
        }.getOrDefault(AioScene())
    }
}
