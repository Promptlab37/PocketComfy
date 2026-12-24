package cz.promptlab.h3video.sbmistne

import cz.promptlab.h3video.comfy.H3ImageBuilder
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.sqrt

object SbMistniZadani {

    const val LORA_SOUBOR = "PromptLab_H3Image_Storyboard_v1.safetensors"
    const val LORA_SLOZKA = "h3image"
    const val LORA_SILA = 1.0f

    const val PLOCHA_LISTU = 4.18e6
    const val NASOBEK = 32

    const val POSTAVA_W = 1536
    const val POSTAVA_H = 2720

    fun seedPostavy(k: Int): Long = 11L + k

    const val KROKY = H3ImageBuilder.STEPS
    const val PREDPONA_VYSTUPU = "H3Video_sbmistne"

    private val POCET = mapOf(1 to "one", 2 to "two", 3 to "three", 4 to "four", 6 to "six", 8 to "eight", 9 to "nine")
    private val RADOVE = listOf("first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth")

    private fun bez(s: String): String = s.trimEnd('.', ' ')

    private fun naNasobek(x: Double, nasobek: Int): Int = Math.rint(x / nasobek).toInt() * nasobek

    fun popis(x: SbMistniPolicko): String =
        "${bez(x.shot)}. ${bez(x.action)}. Staging: ${bez(x.staging)}. Eyes: ${bez(x.gaze)}. " +
            "Hands: ${bez(x.hands)}. Clothes now: ${bez(x.outfit)}. Objects: ${bez(x.props)}."

    fun ucitel(
        mrizka: SbMistniMrizka, format: SbMistniFormat, plan: SbMistniPlan, sFotkou: List<String>, bezPopisu: Set<String> = emptySet(),
    ): String {
        require(plan.panels.size == mrizka.policek) { "list má ${mrizka.policek} políček, plán ${plan.panels.size}" }
        val znaky = plan.people.associate { it.name to if (it.name in bezPopisu) "" else bez(it.marks) }
        val n = mrizka.policek
        val lide = plan.people.joinToString(" ") { q ->
            val k = sFotkou.indexOf(q.name) + 1
            if (k > 0) "${q.name} is the figure in <Picture $k>, with exactly the same face, hair and build as in <Picture $k> in every still."
            else "${q.name}: ${bez(q.look)}; wears ${bez(q.outfitStart)}; looks exactly the same in every still."
        }
        val pol = plan.panels.mapIndexed { k, x ->
            val seZnaky = x.visible.filter { !znaky[it].isNullOrEmpty() }
            "\nRow ${k / mrizka.sloupcu + 1}, still ${k % mrizka.sloupcu + 1} (the ${RADOVE[k]} still): " +
                (if (seZnaky.isNotEmpty()) "In this still: " + seZnaky.joinToString("; ") { "$it (${znaky[it]})" } + ". " else "") +
                popis(x)
        }.joinToString("")
        return "A storyboard sheet: a strictly regular grid of ${POCET.getValue(n)} ${if (format.tvar < 1) "vertical" else "horizontal"} film stills, " +
            "${POCET.getValue(mrizka.radku)} rows with ${POCET.getValue(mrizka.sloupcu)} stills in every row. " +
            "Every still has exactly the same width and the same height, " +
            "also the ones that show a landscape or a wide view; no still is larger, wider or joined with its neighbour. " +
            "Thin straight white gutters run through the whole sheet from edge to edge. The stills are " +
            "read from left to right and top to bottom. All stills are photorealistic frames from one continuous film scene, " +
            "shot on a 35 mm cinema camera.\n\nThe place: ${plan.place}\n\n$lide " +
            "Only the people named in a still appear in it, each of them once.\n$pol\n\n" +
            "Real materials, natural skin, consistent colour grading. No text, no letters, no numbers, no captions anywhere."
    }

    fun platno(mrizka: SbMistniMrizka, format: SbMistniFormat, plocha: Double = PLOCHA_LISTU): Pair<Int, Int> {
        val a = mrizka.sloupcu * format.tvar / mrizka.radku
        val h = sqrt(plocha / a)
        return naNasobek(h * a, NASOBEK) to naNasobek(h, NASOBEK)
    }

    fun promptPostavy(p: SbMistniPostava): String =
        "A photorealistic character reference photograph of ${p.name}: ${p.look}. ${p.outfitStart}. The whole figure from head to feet, standing relaxed, " +
            "three-quarter view, in front of a plain light grey studio wall, soft even light, sharp natural detail. One single figure, no text."

    fun najdiLoru(nabidka: List<String>): String? {
        val hledana = "$LORA_SLOZKA/$LORA_SOUBOR"
        return nabidka.firstOrNull { it.replace('\\', '/') == hledana }
            ?: nabidka.firstOrNull { it.replace('\\', '/').substringAfterLast('/') == LORA_SOUBOR }
    }

    private fun link(id: String, slot: Int = 0) = JSONArray().put(id).put(slot)
    private fun uzel(cls: String, titulek: String, inputs: JSONObject) =
        JSONObject().put("class_type", cls).put("_meta", JSONObject().put("title", titulek)).put("inputs", inputs)

    fun graf(
        prompt: String, w: Int, h: Int, seed: Long, fotky: List<String>,
        lora: String? = null, sila: Float = LORA_SILA,
    ): JSONObject {
        val wf = JSONObject()
        wf.put("1", uzel("UNETLoader", "MiniMax H3 Image", JSONObject().put("unet_name", H3ImageBuilder.UNET).put("weight_dtype", "default")))
        wf.put("2", uzel("CLIPLoader", "Textový enkodér", JSONObject().put("clip_name", H3ImageBuilder.CLIP).put("type", "minimax").put("device", "default")))
        wf.put("3", uzel("VAELoader", "VAE", JSONObject().put("vae_name", H3ImageBuilder.VAE)))
        val cond = JSONObject().put("clip", link("2")).put("vae", link("3")).put("prompt", prompt).put("width", w).put("height", h)
        fotky.forEachIndexed { i, jmeno ->
            val id = (21 + i).toString()
            wf.put(id, uzel("LoadImage", "Fotka ${i + 1}", JSONObject().put("image", jmeno)))
            cond.put("images.image_${i + 1}", link(id))
        }
        wf.put("5", uzel("MiniMaxH3ImageConditioning", "MiniMax H3 Image Conditioning", cond))
        wf.put("6", uzel("ConditioningZeroOut", "Prázdný negativ", JSONObject().put("conditioning", link("5"))))
        if (lora != null) wf.put("4", uzel("LoraLoaderModelOnly", "LoRA listu", JSONObject()
            .put("model", link("1")).put("lora_name", lora).put("strength_model", sila.toDouble())))
        wf.put("7", uzel("KSampler", "Vzorkování", JSONObject()
            .put("model", link(if (lora != null) "4" else "1")).put("positive", link("5")).put("negative", link("6"))
            .put("latent_image", link("5", 1))
            .put("seed", seed).put("steps", KROKY).put("cfg", 1.0).put("sampler_name", "euler").put("scheduler", "simple")
            .put("denoise", 1.0)))
        wf.put("8", uzel("VAEDecode", "Dekódovat", JSONObject().put("samples", link("7")).put("vae", link("3"))))
        wf.put("9", uzel("SaveImage", "Uložit", JSONObject().put("images", link("8")).put("filename_prefix", PREDPONA_VYSTUPU)))
        return wf
    }
}
