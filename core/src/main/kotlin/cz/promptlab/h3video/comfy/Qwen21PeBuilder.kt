package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject

object Qwen21PeBuilder {

    const val N_CLIP = "1"
    const val N_GEN = "10"
    const val N_PREVIEW = "20"

    const val N_OBRAZEK_PRVNI = 100

    const val N_ZMENSENI_PRVNI = 150

    const val N_DAVKA_PRVNI = 200

    const val PREDLOHA_MAX_PX = 1024

    const val NODE_CLASS = "TextGenerate"
    const val LOADER_CLASS = "CLIPLoader"

    const val MODEL_I2I = "qwen3.5_9b_qwen_image_2.1_pe_i2i.int8_convrot.safetensors"
    const val MODEL_T2I = "qwen3.5_9b_qwen_image_2.1_pe_t2i.int8_convrot.safetensors"

    const val MAX_TOKENU_I2I = 24000

    const val MAX_TOKENU_T2I = 16256

    const val MAX_TOKENU_RYCHLE = 640

    private const val VISION = "<|vision_start|><|image_pad|><|vision_end|>"

    val ROZMERY: Map<String, Pair<Int, Int>> = mapOf(
        "1:1" to (2048 to 2048),
        "4:3" to (2400 to 1792),
        "3:4" to (1792 to 2400),
        "3:2" to (2528 to 1696),
        "2:3" to (1696 to 2528),
        "16:9" to (2752 to 1536),
        "9:16" to (1536 to 2752),
    )

    fun chatText(
        system: String,
        zadani: String,
        pocetObrazku: Int,
        uvazovani: Boolean = false,
    ): String = buildString {
        append("<|im_start|>system\n").append(system.trim()).append("<|im_end|>\n")
        append("<|im_start|>user\n")
        repeat(pocetObrazku) { append(VISION) }
        append(zadani.trim()).append("<|im_end|>\n")
        append("<|im_start|>assistant\n")

        if (!uvazovani) append("<think>\n</think>\n")
    }

    fun build(
        system: String,
        zadani: String,
        model: String,
        obrazky: List<String>,
        maxTokenu: Int,
        seed: Long,
        uvazovani: Boolean = false,
    ): JSONObject {
        val wf = JSONObject()
        wf.put(
            N_CLIP,
            uzel(
                LOADER_CLASS, "Přepisovač promptu",
                JSONObject()
                    .put("clip_name", model)

                    .put("type", "qwen_image")
                    .put("device", "default"),
            ),
        )

        val vstupy = JSONObject()
            .put("clip", odkaz(N_CLIP))
            .put("prompt", chatText(system, zadani, obrazky.size, uvazovani))
            .put("max_length", maxTokenu)
            .put("sampling_mode", "on")
            .put("sampling_mode.temperature", 1.0)
            .put("sampling_mode.top_k", 20)
            .put("sampling_mode.top_p", 0.95)
            .put("sampling_mode.min_p", 0.0)
            .put("sampling_mode.repetition_penalty", 1.0)
            .put("sampling_mode.seed", seed)

            .put("thinking", uvazovani)

        obrazkyDoGrafu(wf, obrazky)?.let { vstupy.put("image", it) }

        wf.put(N_GEN, uzel(NODE_CLASS, "Vylepšení zadání", vstupy))
        wf.put(
            N_PREVIEW,
            uzel("PreviewAny", "Výsledek", JSONObject().put("source", odkaz(N_GEN))),
        )
        return wf
    }

    private fun obrazkyDoGrafu(wf: JSONObject, obrazky: List<String>): JSONArray? {
        if (obrazky.isEmpty()) return null
        obrazky.forEachIndexed { i, jmeno ->
            wf.put(
                (N_OBRAZEK_PRVNI + i).toString(),
                uzel(
                    "LoadImage", "Předloha ${i + 1}",
                    JSONObject().put("image", jmeno),
                ),
            )
            wf.put(
                (N_ZMENSENI_PRVNI + i).toString(),
                uzel(
                    "ImageScaleToMaxDimension", "Zmenšení předlohy ${i + 1}",
                    JSONObject()
                        .put("image", odkaz((N_OBRAZEK_PRVNI + i).toString()))
                        .put("upscale_method", "area")
                        .put("largest_size", PREDLOHA_MAX_PX),
                ),
            )
        }
        var posledni = odkaz((N_ZMENSENI_PRVNI).toString())
        for (i in 1 until obrazky.size) {
            val id = (N_DAVKA_PRVNI + i - 1).toString()
            wf.put(
                id,
                uzel(
                    "ImageBatch", "Dávka ${i + 1}",
                    JSONObject()
                        .put("image1", posledni)
                        .put("image2", odkaz((N_ZMENSENI_PRVNI + i).toString())),
                ),
            )
            posledni = odkaz(id)
        }
        return posledni
    }

    fun jeOdmitnuti(odpoved: String): Boolean {
        val zaUvahou = odpoved.substringAfter("</think>", odpoved).trim()
        return zaUvahou.isNotEmpty() && !zaUvahou.contains('{')
    }

    data class Vysledek(

        val prompt: String,

        val pomer: String = "",

        val pomerZObrazku: String = "",
    ) {

        val rozmer: Pair<Int, Int>? get() = ROZMERY[pomer]
    }

    fun parse(odpoved: String): Vysledek? {
        val zaUvahou = odpoved.substringAfter("</think>", odpoved).trim()
        val json = vyrizniJson(zaUvahou) ?: return null
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val prompt = o.optString("rewritten_prompt").trim()
        if (prompt.isEmpty()) return null
        return Vysledek(
            prompt = prompt,
            pomer = o.optString("wh_ratio").trim(),
            pomerZObrazku = o.optString("ratio_follow").trim(),
        )
    }

    private fun vyrizniJson(text: String): String? {
        val start = text.indexOf('{')
        if (start < 0) return null
        var hloubka = 0
        var vRetezci = false
        var escape = false
        for (i in start until text.length) {
            val c = text[i]
            when {
                escape -> escape = false
                c == '\\' && vRetezci -> escape = true
                c == '"' -> vRetezci = !vRetezci
                vRetezci -> Unit
                c == '{' -> hloubka++
                c == '}' -> {
                    hloubka--
                    if (hloubka == 0) return text.substring(start, i + 1)
                }
            }
        }
        return null
    }

    private fun uzel(cls: String, titulek: String, vstupy: JSONObject) = JSONObject()
        .put("class_type", cls)
        .put("inputs", vstupy)
        .put("_meta", JSONObject().put("title", titulek))

    private fun odkaz(uzel: String, slot: Int = 0) = JSONArray().put(uzel).put(slot)
}
