package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject

object PuvodVysledku {

    data class Puvod(

        val modely: List<String>,

        val lory: List<String>,
        val seed: Long?,

        val zadani: List<String>,

        val vylepsene: String?,

        val reference: List<String>,
    ) {
        val prazdny: Boolean get() = modely.isEmpty() && lory.isEmpty() && seed == null && zadani.isEmpty() && vylepsene == null && reference.isEmpty()

        val vysledneZadani: String? get() = vylepsene?.takeIf { it.isNotBlank() } ?: zadani.firstOrNull()
    }

    private val PRIPONA_MODELU = Regex("""\.(safetensors|gguf|ckpt|pt|pth|bin|sft)$""", RegexOption.IGNORE_CASE)
    private val PRIPONA_MEDIA = Regex(
        """\.(png|jpe?g|webp|gif|bmp|tiff?|mp4|webm|mov|mkv|avi|mp3|wav|flac|ogg|m4a|opus|aac)$""", RegexOption.IGNORE_CASE,
    )

    private val KLICE_MODELU = listOf("unet_name", "ckpt_name", "model_name", "gguf_name", "model_path", "diffusion_model")
    private val KLICE_TEXTU = listOf("text", "prompt", "positive_prompt", "text_g", "detailed_description", "zadani")
    private val KLICE_SEEDU = listOf("seed", "noise_seed")
    private val KLICE_REFERENCI = listOf("image", "video", "audio", "file", "upload")

    private fun uzly(graf: JSONObject): List<Pair<String, JSONObject>> =
        graf.keySet().mapNotNull { k -> graf.optJSONObject(k)?.let { k to it } }
            .sortedWith(compareBy({ it.first.toIntOrNull() ?: Int.MAX_VALUE }, { it.first }))

    private fun zaporne(graf: JSONObject): Set<String> {
        fun zdroje(klic: String): Set<String> = uzly(graf).mapNotNullTo(HashSet()) { (_, u) ->
            (u.optJSONObject("inputs")?.opt(klic) as? JSONArray)?.optString(0)?.takeIf { it.isNotEmpty() }
        }
        return zdroje("negative") - zdroje("positive")
    }

    internal fun sila(n: Number): String =
        java.math.BigDecimal(n.toDouble()).setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    fun zGrafu(graf: JSONObject, vylepsene: String? = null): Puvod {
        val modely = LinkedHashSet<String>()
        val lory = LinkedHashSet<String>()
        val zadani = LinkedHashSet<String>()
        val reference = LinkedHashSet<String>()
        var seed: Long? = null
        val neg = zaporne(graf)
        for ((id, u) in uzly(graf)) {
            val trida = u.optString("class_type")
            val vstupy = u.optJSONObject("inputs") ?: continue
            for (k in KLICE_MODELU) {
                val v = vstupy.opt(k) as? String ?: continue
                if (PRIPONA_MODELU.containsMatchIn(v)) modely += v
            }
            (vstupy.opt("lora_name") as? String)?.takeIf { it.isNotBlank() && it != "None" }?.let { l ->
                val s = (vstupy.opt("strength_model") ?: vstupy.opt("strength")) as? Number
                lory += if (s != null) "$l · ${sila(s)}" else l
            }
            if (seed == null) for (k in KLICE_SEEDU) {
                val v = vstupy.opt(k) as? Number ?: continue
                seed = v.toLong()
                break
            }
            val textovy = "Encode" in trida || "Prompt" in trida || "Text" in trida || "Writer" in trida
            if (textovy && id !in neg) for (k in KLICE_TEXTU) {
                val v = (vstupy.opt(k) as? String)?.trim() ?: continue
                if (v.isNotEmpty()) zadani += v
            }
            if (trida.startsWith("Load") || "Load" in trida) for (k in KLICE_REFERENCI) {
                val v = vstupy.opt(k) as? String ?: continue
                if (PRIPONA_MEDIA.containsMatchIn(v.trim())) reference += v.trim().substringBefore(" [")
            }
        }
        return Puvod(modely.toList(), lory.toList(), seed, zadani.toList(), vylepsene?.trim()?.takeIf { it.isNotEmpty() }, reference.toList())
    }

    fun zHistorie(h: JSONObject, vylepsene: String? = null): Puvod? {
        val graf = h.optJSONArray("prompt")?.optJSONObject(2) ?: return null
        val p = zGrafu(graf, vylepsene)
        if (p.vylepsene != null) return p
        val texty = h.optJSONObject("outputs")?.let { o ->
            o.keySet().flatMap { k -> o.optJSONObject(k)?.optJSONArray("text")?.let { a -> (0 until a.length()).mapNotNull { a.opt(it) as? String } }.orEmpty() }
        }.orEmpty().map { it.trim() }.filter { it.isNotEmpty() && it !in p.zadani }
        return if (texty.isEmpty()) p else p.copy(vylepsene = texty.maxByOrNull { it.length })
    }

    fun text(p: Puvod): String = buildList {
        if (p.modely.isNotEmpty()) add(t("Model: %s").format(p.modely.joinToString(", ")))
        if (p.lory.isNotEmpty()) add(t("LoRA: %s").format(p.lory.joinToString(", ")))
        p.seed?.let { add("Seed: $it") }
        p.vysledneZadani?.let { add(t("Zadání: %s").format(it)) }
        if (p.reference.isNotEmpty()) add(t("Reference: %s").format(p.reference.joinToString(", ")))
    }.joinToString("\n")

    fun json(p: Puvod): JSONObject = JSONObject()
        .put("modely", JSONArray(p.modely)).put("lory", JSONArray(p.lory))
        .put("seed", p.seed ?: JSONObject.NULL)
        .put("zadani", JSONArray(p.zadani))
        .put("vylepsene", p.vylepsene ?: JSONObject.NULL)
        .put("vysledne_zadani", p.vysledneZadani ?: JSONObject.NULL)
        .put("reference", JSONArray(p.reference))
        .put("text", text(p))

    fun zadaniZmeneno(puvodni: String, ted: String): Boolean {
        fun n(s: String) = s.trim().replace(Regex("""\s+"""), " ").lowercase()
        return n(ted).isNotEmpty() && n(ted) != n(puvodni)
    }
}
