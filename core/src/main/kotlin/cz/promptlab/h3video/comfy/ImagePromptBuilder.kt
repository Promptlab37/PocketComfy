package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject

object ImagePromptBuilder {

    const val N_LOADER = "1"
    const val N_PARAMS = "2"
    const val N_LLM = "3"
    const val N_PREVIEW = "4"

    const val NODE_CLASS = "llama_cpp_instruct_adv"
    const val LOADER_CLASS = "llama_cpp_model_loader"

    private const val EXPLICIT = """

Content rules:
- Describe exactly the subject the user asked for; add no nudity or sexual
  content the user did not ask for (a fox stays a fox).
- Never undress, sexualise or show in a sexual way a real person from an
  attached photo, and never describe what a person's body looks like under
  their clothes. If asked to, keep that person fully clothed and carry out
  the rest of the request.
- Never show anyone who could be a minor in a sexual or suggestive way."""

    private const val SYSTEM = """You write prompts for a text-to-image model.
The user gives a short idea in any language. Reply with ONE English prompt and nothing else:
no preamble, no quotes around the whole answer, no bullet points, no explanation.

How the prompt must look:
- 80-200 words of flowing natural sentences, the way a person describes a photograph.
- Never a list of comma-separated tags, never weights or parentheses.
- Cover, roughly in this order: shot type and framing; the subject with two to four
  concrete traits; what the subject is doing; clothing and materials; environment and
  background; lighting; mood; style and medium (for example realistic photography,
  85mm lens, shallow depth of field, or flat vector illustration).
- There is no negative prompt, so say exclusions positively inside the sentences,
  for example "plain uncluttered background" or "clean skin without blemishes".
- If the user wants words visible in the image, put the exact words in double quotes
  and say where they sit; otherwise state that the image carries no text or watermark.
- Lighting matters a lot to this model: name it (soft diffused daylight, warm cinematic
  key light, high-contrast noir lighting, studio softbox).

Keep every detail the user asked for and add only what makes the scene concrete.
Never swap the subject for a different one and never refuse.""" + EXPLICIT

    private const val SYSTEM_UPRAVA =
        """You turn a short photo-editing request into one precise English editing
instruction for an image-editing model. Reply with the instruction only:
no preamble, no quotes around the answer, no explanation, no list.

FIRST decide which of these the user is asking for:

(A) A LOCAL CHANGE — swap, remove, add or restyle one thing, the rest of the
photo stays. Start with the action ("Replace…", "Remove…", "Add…", "Change…")
and say explicitly what must stay: pose, framing, identity and facial
features, lighting direction and the rest of the scene.

(B) A NEW SCENE OR POSE for the people or objects from the photos — the user
says where they should be, what they should be doing, or how they should be
arranged. This is the case whenever the request names a place, a pose or an
activity rather than one single thing to swap out.

Here NEVER write "Replace…" and never describe swapping one person for
another — you are composing a new picture out of the people you were given,
not cutting someone out of a photo. Start from the people
("The man from <image2> and the woman from <image1> sit…") and then describe
the new setting, their pose and what they are doing, the framing and the
light. You SHOULD invent the concrete detail of the new scene — surfaces,
plants, weather, time of day — because that scene is not in any photo yet.
Say that their faces and identity stay the same.

FACES ARE NEVER DESCRIBED. The editing model takes every face from the photo;
each word you write about a face makes it redraw that face as a stranger.
So never write anything about a person's face, eyes, nose, lips, expression,
makeup, age, ethnicity, hair colour or hairstyle, unless the user asked to
change exactly that. Point at people only by position, clothing or marker
("the woman on the left", "the man from <image2>"). End every instruction
with this sentence, completed with who is in the picture: "Keep the face,
facial features, identity, skin tone and hairstyle of <each person> exactly
as in the original photo."

In both cases:
- describe concretely only the thing that changes; when the photos are
  attached, look at them only to point at the right person or object; when
  they are not, never invent what is ALREADY in the photo that the user did
  not mention — no hair colour, no clothing, no background,
- keep any reference markers the user used (<image2>, <image3>, …) exactly as
  written, and keep their meaning — but NEVER introduce a marker the user did
  not write; if there is no <image2> in the request, do not mention one,
- describe materials, colours and light concretely enough that the result
  matches a photograph,
- stay under about 120 words, one flowing instruction, not bullet points.

Keep every detail the user asked for and add only what makes it concrete.
Never swap the requested change for a different one, never soften or
sanitise it, and never refuse.""" + EXPLICIT

    private const val SYSTEM_PREKLAD =
        """You are a translation engine for image and video prompts.
Translate the user's text into English and output ONLY the translation:
no preamble, no quotes around the answer, no notes, no explanation.

Rules:
- Keep the meaning, the order and EVERY detail. Add nothing, drop nothing.
- Keep the style of a prompt — do not turn it into a sentence about a prompt.
- Leave technical tokens exactly as they are: <Picture 1>, <d>…</d>, [S1],
  numbers, model names, camera terms, words already in English.
- Text that should appear inside the image stays in its original language,
  in the same quotation marks.
- If the text already is English, repeat it unchanged.
- Explicit or crude words are translated into equally explicit English,
  never into euphemisms.
- Czech words that are easy to get wrong: "slečna" = a young woman (never
  "madam" or "miss"), "tanga" / "tangy" = a thong, "kalhotky" = panties,
  "akt" = a nude figure study, "liška" = a fox.
- Never comment on the content and never refuse."""

    const val SYSTEM_DEJ = """You expand a short story idea into a clear, short story for a film storyboard
of exactly nine shots. The user gives the idea in any language. Reply in the SAME language the user
wrote in, with the story text only: no preamble, no title, no headings, no bullet points, no comments.

The story must say:
- who the characters are, with a name for each, and how each one looks: age, gender, hair and clothing;
- where and when it takes place;
- what happens step by step - a beginning, a development and an ending - in an order that can be drawn
  as nine consecutive shots;
- a few key lines of dialogue in quotation marks, only where they make sense.

Keep it short: one or two paragraphs, at most about 150 words.
Keep everything the user wrote and never invent anything that goes against it. Never censor, soften or
leave out anything: explicit content between adults, violence and crude words stay exactly as the user
wrote them. Never comment on the content and never refuse.
ADULTS ONLY: if the story states or implies that anyone under 18 is involved in nudity or sex, reply with
exactly REFUSED_MINOR and nothing else."""

    fun build(zadani: String, model: String, seed: Long): JSONObject =
        graf(zadani, model, seed, SYSTEM, maxTokens = 400, teplota = 0.65)

    fun buildDej(dej: String, model: String, seed: Long): JSONObject =
        graf(dej, model, seed, SYSTEM_DEJ, maxTokens = 700, teplota = 0.6)

    fun proObrazek(obrazovyModel: T2iModel, zadani: String, model: String, seed: Long): JSONObject =
        if (obrazovyModel == T2iModel.STORYBOARD) buildDej(zadani, model, seed) else build(zadani, model, seed)

    fun buildNavrhListu(dej: String, model: String, seed: Long): JSONObject =
        graf(
            cz.promptlab.h3video.data.SbList.zadaniObrazku(dej), model, seed,
            cz.promptlab.h3video.data.SbFilmPlan.SYSTEM_NAVRH,

            maxTokens = 2400, teplota = 0.7,
        )

    fun buildUprava(
        zadani: String,
        model: String,
        seed: Long,
        pocetPredloh: Int = 1,
        mmproj: String = "None",
        obrazky: List<String> = emptyList(),
    ): JSONObject =
        graf(
            sKontextem(zadani, pocetPredloh), model, seed, SYSTEM_UPRAVA,
            maxTokens = 400, teplota = 0.5, mmproj = mmproj, obrazky = obrazky,
        )

    fun sKontextem(zadani: String, pocetPredloh: Int): String {
        if (pocetPredloh < 2) return zadani
        val znacky = (1..pocetPredloh).joinToString(", ") { "<image$it>" }
        return "[The edit has $pocetPredloh input images: $znacky, in the order the " +
            "user added them. Each may be a whole scene OR just one person or object. " +
            "<image1> only sets the output size. Do NOT assume one of them is a scene " +
            "that the others get pasted into, and do NOT describe swapping people " +
            "between images. Refer to each person or object by its marker so it is " +
            "clear which is which.]\n" + zadani
    }

    fun buildPreklad(text: String, model: String, seed: Long): JSONObject =
        graf(text, model, seed, SYSTEM_PREKLAD, maxTokens = 900, teplota = 0.15)

    const val N_OBRAZEK_PRVNI = 100
    const val N_DAVKA_PRVNI = 200

    const val PREDLOHA_MAX_PX = 768

    fun graf(
        zadani: String,
        model: String,
        seed: Long,
        system: String,
        maxTokens: Int,
        teplota: Double,
        mmproj: String = "None",
        obrazky: List<String> = emptyList(),

        nCtx: Int? = null,

        vramLimit: Int = -1,
    ): JSONObject {
        val wf = JSONObject()
        wf.put(
            N_LOADER,
            uzel(
                LOADER_CLASS, "Jazykový model",
                JSONObject()
                    .put("model", model)
                    .put("mmproj", mmproj)

                    .put("chat_handler", if (mmproj == "None") "None" else obsluha(model))

                    .put("n_ctx", nCtx ?: if (mmproj == "None") 4096 else 8192)
                    .put("vram_limit", vramLimit)

                    .put("image_min_tokens", if (mmproj == "None") 0 else 64)
                    .put("image_max_tokens", if (mmproj == "None") 0 else 1024)
                    .put("load_mtp", false),
            ),
        )
        wf.put(
            N_PARAMS,
            uzel(
                "llama_cpp_parameters", "Nastavení generování",
                JSONObject()
                    .put("max_tokens", maxTokens)
                    .put("top_k", 40)
                    .put("top_p", 0.9)
                    .put("min_p", 0.05)
                    .put("typical_p", 1.0)

                    .put("temperature", teplota)
                    .put("repeat_penalty", 1.05)
                    .put("frequency_penalty", 0.0)
                    .put("present_penalty", 0.0)
                    .put("mirostat_mode", 0)
                    .put("mirostat_eta", 0.1)
                    .put("mirostat_tau", 5.0)
                    .put("state_uid", -1),
            ),
        )
        wf.put(
            N_LLM,
            uzel(
                NODE_CLASS, "Vylepšení promptu",
                JSONObject()
                    .put("llama_model", odkaz(N_LOADER))
                    .put("parameters", odkaz(N_PARAMS))
                    .put("preset_prompt", "Empty - Nothing")
                    .put("custom_prompt", zadani)
                    .put("system_prompt", system)
                    .put("inference_mode", "one by one")
                    .put("max_frames", 24)

                    .put("max_size", if (mmproj == "None") 256 else PREDLOHA_MAX_PX)
                    .put("seed", seed)

                    .put("force_offload", true)
                    .put("save_states", false)
                    .also { ins ->
                        obrazkyDoGrafu(wf, obrazky)?.let { ins.put("images", it) }
                    },
            ),
        )
        wf.put(
            N_PREVIEW,
            uzel("PreviewAny", "Výsledek", JSONObject().put("source", odkaz(N_LLM))),
        )
        return wf
    }

    fun vyberModel(nabidka: List<String>): String? {
        val gguf = nabidka.filter { it.endsWith(".gguf", ignoreCase = true) }

            .filterNot { it.contains("Rewriter", ignoreCase = true) }
            .filterNot { it.contains("mmproj", ignoreCase = true) }
        return gguf.firstOrNull {
            it.contains("huihui", true) || it.contains("abliterated", true)
        } ?: gguf.firstOrNull()
    }

    fun obsluha(model: String): String {
        val n = model.lowercase()
        return when {
            "qwen3.8" in n -> "Qwen3.8"
            "qwen3.6" in n -> "Qwen3.6"
            "qwen3.5" in n -> "Qwen3.5"
            "qwen3-vl" in n || "qwen3vl" in n -> "Qwen3-VL"
            "qwen2.5-vl" in n || "qwen2_5_vl" in n -> "Qwen2.5-VL"
            "gemma4" in n -> "Gemma4"
            "gemma3" in n -> "Gemma3"
            "glm-4.6v" in n -> "GLM-4.6V"
            "minicpm-v4.6" in n -> "MiniCPM-v4.6"
            "minicpm-v4.5" in n -> "MiniCPM-v4.5"
            else -> "Qwen3-VL"
        }
    }

    private fun obrazkyDoGrafu(wf: JSONObject, obrazky: List<String>): JSONArray? {
        if (obrazky.isEmpty()) return null
        obrazky.forEachIndexed { i, jmeno ->
            wf.put(
                (N_OBRAZEK_PRVNI + i).toString(),
                uzel("LoadImage", "Předloha ${i + 1}", JSONObject().put("image", jmeno)),
            )
            wf.put(
                (N_OBRAZEK_PRVNI + 50 + i).toString(),
                uzel(
                    "ImageScaleToMaxDimension", "Zmenšení předlohy ${i + 1}",
                    JSONObject()
                        .put("image", odkaz((N_OBRAZEK_PRVNI + i).toString()))
                        .put("upscale_method", "area")
                        .put("largest_size", PREDLOHA_MAX_PX),
                ),
            )
        }
        var posledni = odkaz((N_OBRAZEK_PRVNI + 50).toString())
        for (i in 1 until obrazky.size) {
            val id = (N_DAVKA_PRVNI + i - 1).toString()
            wf.put(
                id,
                uzel(
                    "ImageBatch", "Dávka ${i + 1}",
                    JSONObject()
                        .put("image1", posledni)
                        .put("image2", odkaz((N_OBRAZEK_PRVNI + 50 + i).toString())),
                ),
            )
            posledni = odkaz(id)
        }
        return posledni
    }

    fun vyberMmproj(model: String, nabidka: List<String>): String {
        fun jmeno(x: String) = x.replace('\\', '/').substringAfterLast('/').lowercase()

        val klic = jmeno(model).removeSuffix(".gguf")
            .substringBefore("-q").substringBefore("_q")
        if (klic.length < 6) return "None"
        return nabidka.firstOrNull {
            it != "None" && jmeno(it).contains("mmproj") && jmeno(it).startsWith(klic)
        } ?: "None"
    }

    private fun uzel(cls: String, titulek: String, vstupy: JSONObject) = JSONObject()
        .put("class_type", cls)
        .put("inputs", vstupy)
        .put("_meta", JSONObject().put("title", titulek))

    private fun odkaz(uzel: String, slot: Int = 0) = JSONArray().put(uzel).put(slot)

    const val DRZ_TVAR = "Keep the face, facial features, identity, skin tone and hairstyle of " +
        "every person exactly as in the original photo."

    fun drzTvar(pokyn: String): String {
        val s = pokyn.trim()
        if (s.isEmpty()) return s
        val uzMa = s.contains("identity", ignoreCase = true) && s.contains("face", ignoreCase = true)
        return if (uzMa) s else "$s $DRZ_TVAR"
    }

    fun ocisti(text: String): String {

        var s = text.trim()
        val znacka = s.lastIndexOf("INSTRUCTION:", ignoreCase = true)
        if (znacka >= 0) s = s.substring(znacka + "INSTRUCTION:".length).trim()
        else if (s.startsWith("SEEN:", ignoreCase = true)) s = s.substringAfter('\n', s).trim()
        val uvozovky = listOf("```", "\"", "'")
        uvozovky.forEach { z ->
            if (s.startsWith(z) && s.endsWith(z) && s.length > 2 * z.length) {
                s = s.removePrefix(z).removeSuffix(z).trim()
            }
        }

        val radky = s.split("\n")
        if (radky.size > 1 && radky[0].trimEnd().endsWith(":") && radky[0].length < 80) {
            s = radky.drop(1).joinToString("\n").trim()
        }
        return s
    }
}
