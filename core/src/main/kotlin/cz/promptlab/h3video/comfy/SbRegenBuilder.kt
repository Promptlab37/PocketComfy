package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

object SbRegenBuilder {

    const val LORA = "h3\\open_h3_regenerate_2k_comfyui_bf16_v1.safetensors"

    fun loraVNabidce(nabidka: Collection<String>): Boolean =
        nabidka.any { it.replace('/', '\\').equals(LORA, ignoreCase = true) }

    const val SIGMY = "0.7, 0.494118, 0.0"
    const val SEED = 1766580932L
    const val PROMPT = "A cinematic, photorealistic video with natural lighting and fine detail."
    const val ZVETSOVAC_CLASS = "MinimaxH3LatentUpscaler3D"
    const val ZAMEK_CLASS = "MiniMaxH3NativeAudioLock"
    const val MATH_CLASS = "SimpleMath+"

    const val KONCEPT_DELSI = 1344
    const val KONCEPT_KRATSI = 768

    const val CIL_DELSI = 1920
    const val CIL_KRATSI = 1080
    const val CIL_KRATSI_MRIZKA = 1088

    const val OKNO_MAX = 124

    const val PREKRYV = 14
    const val FPS = 24.0

    data class Replika(val od: Double, val doS: Double, val kdo: String, val text: String)

    fun vystup(sirka: Int, vyska: Int): Pair<Int, Int> =
        if (sirka > vyska) CIL_DELSI to CIL_KRATSI else CIL_KRATSI to CIL_DELSI

    fun jde(sirka: Int, vyska: Int): Boolean = minOf(sirka, vyska) in 1 until CIL_KRATSI

    fun casti(sekundy: Double, zmereno: Boolean): List<SbOstreniBuilder.Cast> {
        val m = rezerva(zmereno)
        val t = ceil(sekundy.coerceAtLeast(0.1) * FPS - 1e-6).toInt()
        val odhad = t + m
        val okno = delkaOkna(zmereno)
        val krok = okno - PREKRYV
        val pocet = ceil((t - DOLU - PREKRYV).toDouble() / krok).toInt().coerceAtLeast(1)
        if (pocet == 1) return listOf(SbOstreniBuilder.Cast(0.0, 0.0, odhad))
        return (0 until pocet).map { i ->
            val od = i * krok
            val start = if (i == 0) 0.0 else (od - 0.5) / FPS
            if (i == pocet - 1) SbOstreniBuilder.Cast(r(start), 0.0, odhad - od)
            else SbOstreniBuilder.Cast(r(start), r((od + okno - 0.5) / FPS - start), okno)
        }
    }

    fun rezerva(zmereno: Boolean): Int = if (zmereno) 12 else 48

    const val DOLU = 6
    fun delkaOkna(zmereno: Boolean): Int = OKNO_MAX - rezerva(zmereno) - DOLU

    fun promptOkna(c: SbOstreniBuilder.Cast?, repliky: List<Replika>, promptFilmu: String): String {
        val od = if (c == null) 0.0 else c.start
        val doS = if (c == null || c.delka <= 0.0) Double.MAX_VALUE else c.start + c.delka
        val v = repliky.filter { it.text.isNotBlank() && it.od < doS && it.doS > od }
        if (v.isEmpty()) return PROMPT
        val jazyk = Regex("""<d>\[([^\]]+)]""").find(promptFilmu)?.groupValues?.get(1)
        val vety = v.joinToString(" ") { rp ->
            val kdo = rp.kdo.ifBlank { "A person" }
            if (jazyk != null) "$kdo says <d>[$jazyk] ${rp.text.trim()}</d>" else "$kdo says \"${rp.text.trim()}\""
        }
        return "$PROMPT $vety Lips move clearly with every spoken word."
    }

    fun buildSpojeni(film: String, casti: List<String>, prefix: String): JSONObject {
        val wf = SbOstreniBuilder.buildSpojeni(film, casti, prefix)
        if (casti.size > 1) wf.getJSONObject(SbOstreniBuilder.N_SPOJ).getJSONObject("inputs").put("prekryv", PREKRYV)
        return wf
    }

    private fun r(s: Double) = Math.round(s * 1_000_000.0) / 1_000_000.0

    const val N_VIDEO = "1"
    const val N_VYREZ = "2"
    const val N_CASTI = "3"
    const val N_KONCEPT = "4"
    const val N_POCET = "5"
    const val N_DELKA = "6"
    const val N_POSLEDNI_I = "7"
    const val N_DOPLNEK = "8"
    const val N_POSLEDNI = "9"
    const val N_OPAKUJ = "10"
    const val N_SPOJ_SNIMKY = "11"
    const val N_MRIZKA = "12"
    const val N_VAE = "13"
    const val N_VAE_ZVUK = "14"
    const val N_KODUJ = "15"
    const val N_ZVETSI = "16"
    const val N_CLIP = "17"
    const val N_PODMINKA = "18"
    const val N_ROZDEL = "19"
    const val N_SLOZ = "20"
    const val N_UNET = "21"
    const val N_LORA = "22"
    const val N_ZAMEK = "23"
    const val N_GUIDER = "24"
    const val N_SAMPLER = "25"
    const val N_SIGMY = "26"
    const val N_SUM = "27"
    const val N_VZORKUJ = "28"
    const val N_ROZDEL_2 = "29"
    const val N_DEKODUJ = "30"
    const val N_USTRIHNI = "31"
    const val N_OREZ = "32"

    const val N_ULOZ = "33"

    fun buildCast(film: String, cast: SbOstreniBuilder.Cast?, sirka: Int, vyska: Int, prompt: String = PROMPT): JSONObject {
        val naSirku = sirka > vyska
        val kw = if (naSirku) KONCEPT_DELSI else KONCEPT_KRATSI
        val kh = if (naSirku) KONCEPT_KRATSI else KONCEPT_DELSI
        val (cw, ch) = vystup(sirka, vyska)
        val mw = if (naSirku) CIL_DELSI else CIL_KRATSI_MRIZKA
        val mh = if (naSirku) CIL_KRATSI_MRIZKA else CIL_DELSI
        val wf = JSONObject()
        wf.put(N_VIDEO, uzel("LoadVideo", "Film", JSONObject().put("file", film)))
        val zdroj = if (cast != null) {
            wf.put(N_VYREZ, uzel(SbOstreniBuilder.SLICE_CLASS, "Část filmu", JSONObject()
                .put("video", odkaz(N_VIDEO)).put("start_time", cast.start).put("duration", cast.delka)
                .put("strict_duration", false)))
            N_VYREZ
        } else N_VIDEO
        wf.put(N_CASTI, uzel("GetVideoComponents", "Snímky a zvuk", JSONObject().put("video", odkaz(zdroj))))
        wf.put(N_KONCEPT, uzel("ImageScale", "Koncept 768P", JSONObject()
            .put("image", odkaz(N_CASTI)).put("upscale_method", "bilinear")
            .put("width", kw).put("height", kh).put("crop", "center")))
        wf.put(N_POCET, uzel("GetImageSize", "Počet snímků", JSONObject().put("image", odkaz(N_KONCEPT))))
        wf.put(N_DELKA, math("Délka na mřížce 17k+5", "a + (5 - a % 17) % 17", odkaz(N_POCET, 2)))
        wf.put(N_POSLEDNI_I, math("Index posledního snímku", "a - 1", odkaz(N_POCET, 2)))
        wf.put(N_DOPLNEK, math("Kopie posledního snímku", "(5 - a % 17) % 17 + 1", odkaz(N_POCET, 2)))
        wf.put(N_POSLEDNI, uzel("ImageFromBatch", "Poslední snímek", JSONObject()
            .put("image", odkaz(N_KONCEPT)).put("batch_index", odkaz(N_POSLEDNI_I)).put("length", 1)))
        wf.put(N_OPAKUJ, uzel("RepeatImageBatch", "Kopie posledního", JSONObject()
            .put("image", odkaz(N_POSLEDNI)).put("amount", odkaz(N_DOPLNEK))))
        wf.put(N_SPOJ_SNIMKY, uzel("ImageBatch", "Koncept + kopie", JSONObject()
            .put("image1", odkaz(N_KONCEPT)).put("image2", odkaz(N_OPAKUJ))))
        wf.put(N_MRIZKA, uzel("ImageFromBatch", "Koncept na mřížce", JSONObject()
            .put("image", odkaz(N_SPOJ_SNIMKY)).put("batch_index", 0).put("length", odkaz(N_DELKA))))
        wf.put(N_VAE, uzel("VAELoader", "VAE videa", JSONObject().put("vae_name", AioBuilder.VAE_VIDEO)))
        wf.put(N_VAE_ZVUK, uzel("VAELoader", "VAE zvuku", JSONObject().put("vae_name", "minimax_h3_audio_vae_fp32.safetensors")))
        wf.put(N_KODUJ, uzel("VAEEncode", "Koncept do latentu", JSONObject().put("pixels", odkaz(N_MRIZKA)).put("vae", odkaz(N_VAE))))
        wf.put(N_ZVETSI, uzel(ZVETSOVAC_CLASS, "Zvětšovač latentu", JSONObject()
            .put("latent", odkaz(N_KODUJ)).put("model_name", AioBuilder.SINGULARITY_ZVETSOVAC)
            .put("mode", "target dimensions").put("mode.width", mw).put("mode.height", mh).put("align", 32)

            .put("enable_temporal_chunking", false).put("force_unload", true).put("device", "cuda").put("precision", "bf16")))
        wf.put(N_CLIP, uzel("CLIPLoader", "Enkodér", JSONObject()
            .put("clip_name", "qwen3vl_32b_minimax_h3_int8_convrot.safetensors").put("type", "minimax").put("device", "default")))
        wf.put(N_PODMINKA, uzel("MiniMaxH3ImageToVideo", "Zadání", JSONObject()
            .put("clip", odkaz(N_CLIP)).put("vae", odkaz(N_VAE)).put("prompt", prompt.ifBlank { PROMPT })
            .put("width", mw).put("height", mh).put("length", odkaz(N_DELKA))))
        wf.put(N_ROZDEL, uzel("LTXVSeparateAVLatent", "Šablona zvuku", JSONObject().put("av_latent", odkaz(N_PODMINKA, 1))))
        wf.put(N_SLOZ, uzel("LTXVConcatAVLatent", "Obraz + zvuk", JSONObject()
            .put("video_latent", odkaz(N_ZVETSI)).put("audio_latent", odkaz(N_ROZDEL, 1))))
        wf.put(N_UNET, uzel("UNETLoader", "MiniMax H3", JSONObject().put("unet_name", AioBuilder.UNET_FL2VA).put("weight_dtype", "default")))
        wf.put(N_LORA, uzel("LoraLoaderModelOnly", "Open-H3-Regenerate-2K", JSONObject()
            .put("model", odkaz(N_UNET)).put("lora_name", LORA).put("strength_model", 1.0)))
        wf.put(N_ZAMEK, uzel(ZAMEK_CLASS, "Zamčený zvuk", JSONObject()
            .put("model", odkaz(N_LORA)).put("av_latent", odkaz(N_SLOZ)).put("audio_vae", odkaz(N_VAE_ZVUK))
            .put("audio", odkaz(N_CASTI, 1))))
        wf.put(N_GUIDER, uzel("BasicGuider", "CFG 1", JSONObject().put("model", odkaz(N_ZAMEK)).put("conditioning", odkaz(N_PODMINKA))))
        wf.put(N_SAMPLER, uzel("KSamplerSelect", "Euler", JSONObject().put("sampler_name", "euler")))
        wf.put(N_SIGMY, uzel("ManualSigmas", "2 kroky od 0,7", JSONObject().put("sigmas", SIGMY)))
        wf.put(N_SUM, uzel("RandomNoise", "Šum", JSONObject().put("noise_seed", SEED)))
        wf.put(N_VZORKUJ, uzel("SamplerCustomAdvanced", "Regenerace", JSONObject()
            .put("noise", odkaz(N_SUM)).put("guider", odkaz(N_GUIDER)).put("sampler", odkaz(N_SAMPLER))
            .put("sigmas", odkaz(N_SIGMY)).put("latent_image", odkaz(N_ZAMEK, 1))))
        wf.put(N_ROZDEL_2, uzel("LTXVSeparateAVLatent", "Obraz", JSONObject().put("av_latent", odkaz(N_VZORKUJ))))
        wf.put(N_DEKODUJ, uzel("VAEDecode", "Dekódování", JSONObject().put("samples", odkaz(N_ROZDEL_2)).put("vae", odkaz(N_VAE))))
        wf.put(N_USTRIHNI, uzel("ImageFromBatch", "Bez doplněných snímků", JSONObject()
            .put("image", odkaz(N_DEKODUJ)).put("batch_index", 0).put("length", odkaz(N_POCET, 2))))
        wf.put(N_OREZ, uzel("ImageCrop", "Ořez na 1080", JSONObject()
            .put("image", odkaz(N_USTRIHNI)).put("width", cw).put("height", ch)
            .put("x", (mw - cw) / 2).put("y", (mh - ch) / 2)))
        wf.put(N_ULOZ, uzel(SbOstreniBuilder.ULOZ_CLASS, "Uložit obraz", JSONObject()
            .put("images", odkaz(N_OREZ)).put("fps", odkaz(N_CASTI, 2))
            .put("filename_prefix", SbOstreniBuilder.PREFIX_CASTI).put("crf", SbOstreniBuilder.CRF)
            .put("preset", SbOstreniBuilder.PRESET)))
        return wf
    }

    fun ulozenaCast(historie: JSONObject?): String? {
        val o = historie?.optJSONObject("outputs")?.optJSONObject(N_ULOZ) ?: return null
        for (klic in listOf("images", "videos", "gifs")) {
            val f = o.optJSONArray(klic)?.optJSONObject(0) ?: continue
            val jmeno = f.optString("filename").takeIf { it.isNotBlank() } ?: continue
            if (f.optString("type", "output") != "output") continue
            return SbOstreniBuilder.zVystupu(jmeno, f.optString("subfolder"))
        }
        return null
    }

    fun stageForClass(cls: String?): Stage = when (cls) {
        "LoadVideo", SbOstreniBuilder.SLICE_CLASS, "GetVideoComponents", "ImageScale", "GetImageSize", MATH_CLASS,
        "ImageFromBatch", "RepeatImageBatch", "ImageBatch", "VAELoader", "CLIPLoader", "UNETLoader",
        "LoraLoaderModelOnly" -> Stage.REFERENCES
        "VAEEncode", ZVETSOVAC_CLASS, "MiniMaxH3ImageToVideo", "LTXVConcatAVLatent", ZAMEK_CLASS -> Stage.ENCODING
        "SamplerCustomAdvanced" -> Stage.SAMPLING
        "VAEDecode", "LTXVSeparateAVLatent", "ImageCrop" -> Stage.DECODING
        else -> Stage.MUXING
    }

    private fun math(titulek: String, vyraz: String, a: JSONArray) =
        uzel(MATH_CLASS, titulek, JSONObject().put("value", vyraz).put("a", a))

    private fun uzel(cls: String, titulek: String, vstupy: JSONObject) = JSONObject()
        .put("class_type", cls).put("inputs", vstupy).put("_meta", JSONObject().put("title", titulek))

    private fun odkaz(uzel: String, slot: Int = 0) = JSONArray().put(uzel).put(slot)
}
