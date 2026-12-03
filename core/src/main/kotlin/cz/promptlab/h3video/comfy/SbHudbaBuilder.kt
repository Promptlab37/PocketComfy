package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object SbHudbaBuilder {

    const val CKPT = "yue2_3b_int8_convrot.safetensors"

    const val LORA = "yue2\\ar_lora_inst_v3abc_comfyui.safetensors"
    const val PREFIX = "PocketSbFilmHudba"

    const val SPOJ_CLASS = SbOstreniBuilder.SPOJ_CLASS

    const val DUCK_CLASS = "DialogueDuckMix_v1"
    const val DUCK_BALIK = "ComfyUI-PocketDuckMix"
    const val CHYBI_BALIK = "Na serveru chybí balík ComfyUI-PocketDuckMix – nainstaluj ho " +
        "v ComfyUI a restartuj server."

    const val POD_RECI_VYCHOZI = 20
    const val POD_RECI_MIN = 14
    const val POD_RECI_MAX = 26

    const val FADE_IN_S = 0.5
    const val FADE_S = 2.0

    const val N_DIALOGY = "1"
    const val N_CKPT = "10"
    const val N_LORA = "11"
    const val N_ABC = "24"
    const val N_MUSIC = "25"
    const val N_LATENT = "5"
    const val N_ZERO = "18"
    const val N_SAMPLER = "8"
    const val N_DECODE = "9"
    const val N_MIX = "61"
    const val N_ULOZ = "63"
    const val STEPS = 32

    const val CIL_LUFS = -16.0

    private val NECHTENE = Regex("""(?i)\s*(?:\b(?:and|with|a)\s+)?\b(?:(?:grand|soft|gentle|light|delicate|tinkling|warm)\s+)?(?:piano|klav[íi]r\w*|keys|bells?|chimes?|celesta|glockenspiel|music\s+box|xylophone|cinkání|zvonky|zvonečky)\b""")

    fun bezKlaviru(styl: String): String = NECHTENE.replace(styl, "")
        .replace(Regex("""\s*,\s*(?:,\s*)+"""), ", ").replace(Regex("""\s{2,}"""), " ")
        .trim().trim(',', ';').trim()

    const val STYL_VYCHOZI = "warm cinematic, gentle groove"

    fun cas(s: Double): String {
        val c = Math.round(s).toInt().coerceAtLeast(0)
        return "%d:%02d".format(Locale.ROOT, c / 60, c % 60)
    }

    fun castiSkladby(delkaS: Double): String {
        val t = delkaS + 10.0
        val hranice = listOf(0.0, 0.15, 0.55, 0.85, 1.0).map { it * t }
        val jmena = listOf("intro", "verse", "chorus", "outro")
        return jmena.indices.joinToString("\n") { i -> "[${jmena[i]} ${cas(hranice[i])}-${cas(hranice[i + 1])}]" }
    }

    fun build(

        video: String,

        dialogy: String,
        styl: String,
        delkaS: Double,

        hudbaPodReciDb: Int,
        seed: Long,

        prefix: String = PREFIX,
    ): JSONObject {
        val wf = JSONObject()
        val s = bezKlaviru(styl).ifBlank { STYL_VYCHOZI }
        val l = delkaS.coerceAtLeast(FADE_S + 1.0)
        wf.put(N_DIALOGY, uzel("LoadAudio", "Dialogy", JSONObject().put("audio", dialogy)))

        wf.put(N_CKPT, uzel("CheckpointLoaderSimple", "YuE2", JSONObject().put("ckpt_name", CKPT)))
        wf.put(N_LORA, uzel("LoraLoader", "Instrumentální LoRA", JSONObject()
            .put("model", odkaz(N_CKPT, 0)).put("clip", odkaz(N_CKPT, 1))
            .put("lora_name", LORA).put("strength_model", 1.0).put("strength_clip", 1.0)))
        val casti = castiSkladby(l)
        wf.put(N_ABC, uzel("YuE2GenerateABC", "Noty", JSONObject()
            .put("clip", odkaz(N_LORA, 1)).put("style", s).put("lyrics", casti)
            .put("seed", seed and 0xFFFFFFFFL).put("mode", "full").put("max_abc_tokens", 8192)
            .put("temperature", 0.7).put("top_p", 0.9).put("top_k", 30)
            .put("repetition_penalty", 1.005).put("penalty_window", 100)))
        wf.put(N_MUSIC, uzel("YuE2GenerateMusic", "Hudba", JSONObject()
            .put("clip", odkaz(N_LORA, 1)).put("style", s).put("lyrics", casti).put("abc", odkaz(N_ABC, 0))
            .put("seed", seed and 0xFFFFFFFFL).put("mode", "full").put("max_duration", l + 20.0)
            .put("temperature", 1.0).put("top_p", 0.95).put("top_k", 100).put("repetition_penalty", 1.2)))
        wf.put(N_LATENT, uzel("EmptyYuE2LatentAudio", "Délka", JSONObject()
            .put("seconds", odkaz(N_MUSIC, 1)).put("batch_size", 1)))
        wf.put(N_ZERO, uzel("ConditioningZeroOut", "Negativ", JSONObject().put("conditioning", odkaz(N_MUSIC, 0))))
        wf.put(N_SAMPLER, uzel("KSampler", "Vzorkování", JSONObject()
            .put("model", odkaz(N_CKPT, 0)).put("positive", odkaz(N_MUSIC, 0)).put("negative", odkaz(N_ZERO, 0))
            .put("latent_image", odkaz(N_LATENT, 0)).put("seed", seed and 0xFFFFFFFFL).put("steps", STEPS)
            .put("cfg", 1.0).put("sampler_name", "dpm_2").put("scheduler", "sgm_uniform").put("denoise", 1.0)))
        wf.put(N_DECODE, uzel("VAEDecodeAudio", "Zvuk", JSONObject()
            .put("samples", odkaz(N_SAMPLER, 0)).put("vae", odkaz(N_CKPT, 2))))

        wf.put(N_MIX, uzel(DUCK_CLASS, "Dialogy + hudba pod řečí", JSONObject()
            .put("dialog", odkaz(N_DIALOGY)).put("hudba", odkaz(N_DECODE, 0))
            .put("hudba_pod_reci_db", hudbaPodReciDb.coerceIn(POD_RECI_MIN, POD_RECI_MAX))
            .put("fade_in_s", FADE_IN_S).put("fade_out_s", FADE_S).put("cil_lufs", CIL_LUFS)))
        wf.put(N_ULOZ, uzel(SPOJ_CLASS, "Obraz kopií + hudba", JSONObject()
            .put("obraz", video).put("filename_prefix", prefix).put("zvuk", odkaz(N_MIX, 0))))
        return wf
    }

    fun zVystupu(filename: String, subfolder: String): String =
        (if (subfolder.isBlank()) filename else "$subfolder/$filename") + " [output]"

    private fun uzel(cls: String, titulek: String, vstupy: JSONObject) = JSONObject()
        .put("class_type", cls).put("inputs", vstupy).put("_meta", JSONObject().put("title", titulek))

    private fun odkaz(uzel: String, slot: Int = 0) = JSONArray().put(uzel).put(slot)
}
