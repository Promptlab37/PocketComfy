package cz.promptlab.h3video.comfy

import org.json.JSONArray
import org.json.JSONObject

object H3RefWriteBuilder {

    const val N_OPTIONS = "1"
    const val N_WRITER = "10"
    const val N_PREVIEW = "20"

    const val N_OBRAZEK_PRVNI = 100

    const val NODE_CLASS = "MiniMaxH3UniversalWriter"
    const val OPTIONS_CLASS = "MiniMaxH3RewriterOptions"

    const val TASK = "Ref2VA"

    const val CAPTIONER_ODVAZANY =
        "on disk: Huihui-Qwen3-VL-8B-Instruct-abliterated-Q6_K.gguf [+mmproj, vision, 7.3 GB]"
    const val WRITER_ODVAZANY =
        "on disk: Huihui-Qwen3-VL-8B-Instruct-abliterated-Q6_K.gguf [qwen3vl, 6.3 GB]"

    fun vyberOdblokovany(nabidka: List<String>, presny: String): String? =
        nabidka.firstOrNull { it == presny }
            ?: nabidka.firstOrNull {
                it.startsWith("on disk") &&
                    (it.contains("abliterated", true) || it.contains("huihui", true))
            }
            ?: nabidka.firstOrNull { it.startsWith("on disk") }

    fun layout(pocet: Int, storyboard: Boolean = false): String {
        val poradi = JSONArray()
        val role = JSONObject()
        for (i in 0 until pocet) {
            poradi.put("ref_$i")
            role.put("ref_$i", if (storyboard) ROLE_PICTURE else ROLE_SUBJECT)
        }
        return JSONObject()
            .put("order", poradi)
            .put("off", JSONArray())
            .put("roles", role)
            .toString()
    }

    const val ROLE_PICTURE = "Picture"
    const val ROLE_SUBJECT = "Subject"

    fun otazky(pocet: Int, storyboard: Boolean, jenTvar: Set<Int> = emptySet(), roleOtazky: Map<Int, String> = emptyMap()): String {
        val o = JSONObject()

        if (!storyboard) {
            roleOtazky.filterKeys { it in 0 until pocet }.forEach { (i, text) ->
                o.put("ref_$i", JSONObject().put("text", text).put("add", false))
            }

            jenTvar.filter { it in 0 until pocet && it !in roleOtazky }.forEach { i ->
                o.put("ref_$i", JSONObject().put("text", OTAZKA_TVAR).put("add", false))
            }
            return o.toString()
        }
        if (pocet == 0) return o.toString()
        o.put("ref_0", JSONObject().put("text", OTAZKA_STORYBOARD).put("add", false))
        for (i in 1 until pocet) {
            o.put("ref_$i", JSONObject().put("text", if (i in jenTvar) OTAZKA_TVAR else OTAZKA_POSTAVA).put("add", false))
        }
        return o.toString()
    }

    const val OTAZKA_STORYBOARD =
        "This image is a storyboard: a grid of numbered panels, each panel one planned shot. " +
            "Go through the panels in reading order (left to right, top to bottom) and write " +
            "one line per panel as 'Panel K: shot size, camera angle, where the subjects are " +
            "in the frame, what they do, the setting, and what the caption printed with that " +
            "panel says'. Copy a printed caption or spoken line word for word. Keep the panel " +
            "order. Ignore only borders, panel numbers and timecodes."

    const val OTAZKA_TVAR =
        "Describe only the face of the person so it can be recognised again: face shape, eyes, nose, " +
            "lip shape, eyebrows, skin tone of the face and approximate age. Describe the features, not the " +
            "expression: do not call the mouth closed, pressed, smiling or downturned. Leave out hair, body and " +
            "clothing. Answer in two sentences."

    const val OTAZKA_POSTAVA =
        "Describe only the person so they can be recognised again in another shot: gender, " +
            "age and build, face, hair, and the clothing they wear with its colours. Describe " +
            "the person alone, as if cut out of the photo. Answer in two or three sentences."

    fun build(
        zadani: String,
        obrazky: List<String>,
        sekundy: Double,
        pomer: String,
        captioner: String,
        writer: String,
        seed: Long,
        maxTokenu: Int = MAX_TOKENU,
        storyboard: Boolean = false,

        hlidka: String? = null,

        jenTvar: Set<Int> = emptySet(),

        systemPrompt: String? = null,

        roleOtazky: Map<Int, String> = emptyMap(),
    ): JSONObject {
        val wf = JSONObject()

        wf.put(
            N_OPTIONS,
            uzel(
                OPTIONS_CLASS, "Nastavení přepisovače",
                JSONObject()
                    .put("max_new_tokens", maxTokenu)

                    .put("temperature", 0.7)
                    .put("top_p", 0.9)
                    .put("top_k", 40)
                    .put("repetition_penalty", 1.05)
                    .put("attn_implementation", "sdpa")

                    .put("auto_download", true)
                    .put("use_lora", false),
            ),
        )

        val vstupy = JSONObject()
            .put("reference_layout", layout(obrazky.size, storyboard))
            .put("reference_instructions", otazky(obrazky.size, storyboard, jenTvar, roleOtazky))
            .put("task", TASK)
            .put("resolution", pomer)
            .put("duration", sekundy)
            .put("prompt", zadani + (hlidka ?: hlidkaStitku(obrazky.size, storyboard)))
            .put("caption_model", captioner)
            .put("caption_length", "standard")
            .put("writer_model", writer)

            .put("greedy", true)
            .put("seed", seed)
            .put("keep_model_loaded", false)
            .put("options", odkaz(N_OPTIONS))
        if (systemPrompt != null) vstupy.put("system_prompt", systemPrompt)

        obrazky.forEachIndexed { i, jmeno ->
            val id = (N_OBRAZEK_PRVNI + i).toString()
            wf.put(id, uzel("LoadImage", "Reference ${i + 1}", JSONObject().put("image", jmeno)))
            vstupy.put("references.ref_$i", odkaz(id))
        }

        wf.put(N_WRITER, uzel(NODE_CLASS, "Vylepšení zadání (reference)", vstupy))
        wf.put(
            N_PREVIEW,
            uzel("PreviewAny", "Výsledek", JSONObject().put("source", odkaz(N_WRITER))),
        )
        return wf
    }

    fun hlidkaStitku(pocet: Int, storyboard: Boolean = false): String {
        if (storyboard) return hlidkaStoryboardu(pocet)
        val stitky = (1..pocet).joinToString(", ") { "<Subject $it>" }
        return "\n\n[There are exactly $pocet reference images and nothing else: " +
            "$stitky. Do not introduce <Video> or <Audio> labels, and do not refer " +
            "to any reference that was not provided.]"
    }

    fun hlidkaStoryboardu(pocet: Int): String {
        val postavy = if (pocet > 1) {
            val obr = (2..pocet).joinToString(", ") { "<Picture $it>" }
            " $obr show the characters: define each one in subject_definitions as a " +
                "<Subject K> taken from its picture (for example, <Subject 1> is the man in " +
                "<Picture 2>) and keep every character identical in all shots."
        } else ""
        return "\n\n[There are exactly $pocet reference images and nothing else: " +
            (1..pocet).joinToString(", ") { "<Picture $it>" } + ". " +
            "<Picture 1> is a storyboard reference for every shot, defining their viewpoint, " +
            "subject placement, and shot order. It is not a frame of the video. Its description " +
            "lists the panels as Panel 1, Panel 2 and so on: count them and write exactly " +
            "that many timed shots, [Shot K] following Panel K, without skipping or merging " +
            "panels; the last panel is the last shot. Split the duration evenly between " +
            "them." + postavy +
            " Do not introduce <Video> or <Audio> labels, and " +
            "do not refer to any reference that was not provided.]"
    }

    const val MAX_TOKENU = 2048

    const val MAX_TOKENU_STORYBOARD = 8192

    private fun uzel(cls: String, titulek: String, vstupy: JSONObject) = JSONObject()
        .put("class_type", cls)
        .put("inputs", vstupy)
        .put("_meta", JSONObject().put("title", titulek))

    private fun odkaz(uzel: String, slot: Int = 0) = JSONArray().put(uzel).put(slot)
}
