package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.VylepseniScene
import org.json.JSONArray
import org.json.JSONObject

object ObnovaDetailuBuilder {

    const val UNET = "minimax_h3_ref2va_pruned_int8_convrot.safetensors"
    const val TURBO_LORA = "minimax_h3_turbo_v4_step600_pruned_comfyui.safetensors"
    const val CLIP = "qwen3vl_32b_minimax_h3_int8_convrot.safetensors"
    const val VAE_VIDEO = "minimax_h3_video_vae_int8_convrot.safetensors"
    const val VAE_AUDIO = "minimax_h3_audio_vae_fp32.safetensors"
    const val KROKY = 8
    const val SAMPLER = "dpmpp_sde_gpu"
    const val SCHEDULER = "beta"

    const val PROMPT = "Restore this video to high visual quality by recovering fine detail and reducing pixelation, " +
        "block artifacts, and compression noise while preserving the original scene, natural colors, and motion."

    const val MALE_VIDEO_PX = 640
    const val MAX_SEKUND = 15

    const val VZOREC_DELKY = "max(5, round(a * 24)) + (5 - (max(5, round(a * 24)) % 17)) % 17"

    fun nasobek(s: VylepseniScene): Int =
        if (s.sirka > 0 && s.vyska > 0 && maxOf(s.sirka, s.vyska) <= MALE_VIDEO_PX) 2 else 1

    fun sekundy(s: VylepseniScene): Double =
        (if (s.sekund > 0f) s.sekund.toDouble() else 3.0).coerceAtMost(MAX_SEKUND.toDouble())

    private fun link(id: String, slot: Int = 0) = JSONArray().put(id).put(slot)
    private fun uzel(cls: String, titulek: String, inputs: JSONObject) =
        JSONObject().put("class_type", cls).put("_meta", JSONObject().put("title", titulek)).put("inputs", inputs)

    fun build(s: VylepseniScene, video: String, seed: Long): JSONObject {
        val wf = JSONObject()
        wf.put("127", uzel("UNETLoader", "Model", JSONObject().put("unet_name", UNET).put("weight_dtype", "default")))
        wf.put("145", uzel("LoraLoaderModelOnly", "Turbo v4", JSONObject()
            .put("model", link("127")).put("lora_name", TURBO_LORA).put("strength_model", 1.0)))
        wf.put("153", uzel("LoraLoaderModelOnly", "Restore Enhance Improve", JSONObject()
            .put("model", link("145")).put("lora_name", DetailyLora.SOUBOR).put("strength_model", 1.0)))
        wf.put("128", uzel("CLIPLoader", "Textový enkodér", JSONObject()
            .put("clip_name", CLIP).put("type", "minimax").put("device", "default")))
        wf.put("119", uzel("VAELoader", "VAE obrazu", JSONObject().put("vae_name", VAE_VIDEO)))
        wf.put("120", uzel("VAELoader", "VAE zvuku", JSONObject().put("vae_name", VAE_AUDIO)))
        wf.put("148", uzel("VHS_LoadVideo", "Video", JSONObject()
            .put("video", video).put("force_rate", 0).put("custom_width", 0).put("custom_height", 0)
            .put("frame_load_cap", 0).put("skip_first_frames", 0).put("select_every_nth", 1).put("format", "AnimateDiff")))
        wf.put("160", uzel("GetImageSize", "Rozměry videa", JSONObject().put("image", link("148"))))
        val n = nasobek(s).toDouble()
        wf.put("150", uzel("ComfyMathExpression", "Šířka × násobek", JSONObject()
            .put("expression", "a * b").put("values.a", link("160", 0)).put("values.b", n)))
        wf.put("152", uzel("ComfyMathExpression", "Výška × násobek", JSONObject()
            .put("expression", "a * b").put("values.a", link("160", 1)).put("values.b", n)))
        wf.put("157", uzel("ImageResizeKJv2", "Plátno", JSONObject()
            .put("image", link("148")).put("width", link("150", 1)).put("height", link("152", 1))
            .put("upscale_method", "nearest-exact").put("keep_proportion", "stretch").put("pad_color", "0, 0, 0")
            .put("crop_position", "center").put("divisible_by", 2).put("device", "cpu")))
        wf.put("159", uzel("MiniMaxH3CropTo32", "Zarovnat na 32", JSONObject().put("images", link("157"))))
        wf.put("131", uzel("ComfyMathExpression", "Délka", JSONObject()
            .put("expression", VZOREC_DELKY).put("values.a", sekundy(s))))
        wf.put("136", uzel("MiniMaxH3ReferenceToVideo", "Podmínka", JSONObject()
            .put("clip", link("128")).put("vae", link("119")).put("audio_vae", link("120"))
            .put("ref_videos.ref_video_0", link("148"))
            .put("prompt", PROMPT)
            .put("width", link("159", 1)).put("height", link("159", 2)).put("length", link("131", 1))
            .put("ref_image_size", "match")))
        wf.put("126", uzel("BasicGuider", "Vedení", JSONObject().put("model", link("153")).put("conditioning", link("136", 0))))
        wf.put("124", uzel("BasicScheduler", "Kroky", JSONObject()
            .put("model", link("153")).put("scheduler", SCHEDULER).put("steps", KROKY).put("denoise", 1.0)))
        wf.put("123", uzel("KSamplerSelect", "Sampler", JSONObject().put("sampler_name", SAMPLER)))
        wf.put("129", uzel("RandomNoise", "Šum", JSONObject().put("noise_seed", seed)))
        wf.put("125", uzel("SamplerCustomAdvanced", "Obnova", JSONObject()
            .put("noise", link("129")).put("guider", link("126")).put("sampler", link("123"))
            .put("sigmas", link("124")).put("latent_image", link("136", 1))))
        wf.put("122", uzel("VAEDecode", "Dekódovat obraz", JSONObject().put("samples", link("125", 0)).put("vae", link("119"))))

        val zvuk = if (s.maZvuk) link("148", 2) else {
            wf.put("121", uzel("VAEDecodeAudio", "Dekódovat zvuk", JSONObject().put("samples", link("125", 0)).put("vae", link("120"))))
            link("121")
        }
        wf.put("130", uzel("CreateVideo", "Video", JSONObject()
            .put("images", link("122")).put("audio", zvuk).put("fps", 24.0).put("bit_depth", 8)
            .put("color_space", "sRGB").put("codec", "none")))
        wf.put("92", uzel("SaveVideo", "Uložit", JSONObject()
            .put("video", link("130")).put("filename_prefix", "h3app/obnova").put("format", "auto").put("codec", "auto")))
        return wf
    }

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "LoraLoaderModelOnly", "CLIPLoader", "VAELoader" -> Stage.MODELS
        "VHS_LoadVideo", "GetImageSize", "ImageResizeKJv2", "MiniMaxH3CropTo32", "MiniMaxH3ReferenceToVideo" -> Stage.REFERENCES
        "SamplerCustomAdvanced" -> Stage.SAMPLING
        else -> Stage.MUXING
    }

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()
}
