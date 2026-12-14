package cz.promptlab.h3video.comfy

import cz.promptlab.h3video.data.t
import cz.promptlab.h3video.data.SbFilmPlan
import cz.promptlab.h3video.data.SbFilmScene
import cz.promptlab.h3video.data.SbModel
import cz.promptlab.h3video.data.LongMmPomer
import cz.promptlab.h3video.data.SbPlatno
import cz.promptlab.h3video.data.SbUsek
import org.json.JSONArray
import org.json.JSONObject

object SbFilmBuilder {

    const val N_CTENI_OBRAZEK = "1"
    const val N_CTENI = "2"
    const val N_CTENI_VYSTUP = "3"
    const val N_CTENI_MOZNOSTI = "4"

    const val OCR_CLASS = "H3TesseractOCR_v1"
    const val N_OCR_VYSTUP = "3"

    const val OCR_ZVETSENI = 2

    const val OCR_ZVETSENI_POTVRZENI = 3

    fun buildOcr(obrazek: String, oblastiJson: String, zvetseni: Int = OCR_ZVETSENI): JSONObject = JSONObject()
        .put("1", uzel("LoadImage", "Storyboard", JSONObject().put("image", obrazek)))
        .put("2", uzel(OCR_CLASS, "OCR popisků", JSONObject()
            .put("image", odkaz("1")).put("jazyk", "ces").put("zvetseni", zvetseni).put("psm", 6)
            .put("oblasti", oblastiJson).put("timeout_s", 120)))
        .put(N_OCR_VYSTUP, uzel("PreviewAny", "OCR", JSONObject().put("source", odkaz("2", 1))))

    fun textyOcr(json: String): List<String> {
        val strany = org.json.JSONArray(json)
        if (strany.length() == 0) return emptyList()
        val obl = strany.getJSONObject(0).getJSONArray("oblasti")
        return (0 until obl.length()).map { i ->
            val r = obl.getJSONObject(i).getJSONArray("radky")
            (0 until r.length()).joinToString(" ") { r.getString(it) }
        }
    }

    fun oblastiJson(oblasti: List<cz.promptlab.h3video.data.SbPanelyObrazu.Obdelnik>): String =
        JSONArray().also { a -> oblasti.forEach { o -> a.put(JSONArray().put(o.x0).put(o.y0).put(o.sirka).put(o.vyska)) } }.toString()

    const val CTENI_MAX_TOKENU = 8192
    const val CTENI_CLASS = "MiniMaxH3ReferenceCaption"

    fun buildCteni(
        obrazek: String, model: String, seed: Long,
        otazka: String = SbFilmPlan.OTAZKA_CTENI,
        ctecka: String = SbReader.MODEL,
    ): JSONObject = JSONObject()
        .put(N_CTENI_OBRAZEK, uzel("LoadImage", "Storyboard", JSONObject().put("image", obrazek)))
        .put(
            N_CTENI, uzel(
                CTENI_CLASS, "Čtení storyboardu", JSONObject()
                    .put("role", "Picture")
                    .put("model", SbReader.modelPro(otazka, model, ctecka))

                    .put("length", "detailed")
                    .put("seed", seed)
                    .put("image", odkaz(N_CTENI_OBRAZEK))
                    .put("instruction", otazka)
                    .put("options", odkaz(N_CTENI_MOZNOSTI)),
            ),
        )

        .put(N_CTENI_MOZNOSTI, moznostiCteni())

        .put(N_CTENI_VYSTUP, uzel("PreviewAny", "Panely", JSONObject().put("source", odkaz(N_CTENI, 1))))

    const val CTENI_VIC_CLASS = "MiniMaxH3MultiReferenceCaption"

    const val CTENI_VIC_SKUPINA = 8
    const val CTENI_VIC_MAX = 2 * CTENI_VIC_SKUPINA
    const val N_CTENI_VIC = "2"
    const val N_CTENI_VIC_VYSTUP = "3"
    const val N_CTENI_VIC_MOZNOSTI = "4"
    private const val N_CTENI_VIC_OBRAZEK_OD = 100

    fun slotCteniVic(i: Int): Pair<String, String> =
        if (i < CTENI_VIC_SKUPINA) "subjects" to "subject_$i" else "pictures" to "picture_${i - CTENI_VIC_SKUPINA}"

    fun buildCteniVic(
        dotazy: List<Pair<String, String>>, model: String, seed: Long,
        ctecka: String = SbReader.MODEL,
    ): JSONObject {
        require(dotazy.size in 1..CTENI_VIC_MAX) { "čtení v jednom běhu: ${dotazy.size} obrázků" }

        val modely = dotazy.map { SbReader.modelPro(it.second, model, ctecka) }.distinct()
        require(modely.size == 1) { "čtení v jednom běhu míchá modely: $modely" }
        val wf = JSONObject()
        val vstupy = JSONObject()
            .put("model", modely.single())
            .put("length", "detailed")
            .put("seed", seed)
            .put("enabled_mask", "{}")
            .put("options", odkaz(N_CTENI_VIC_MOZNOSTI))
        val otazky = JSONObject()
        dotazy.forEachIndexed { i, (obrazek, otazka) ->
            val id = (N_CTENI_VIC_OBRAZEK_OD + i).toString()
            wf.put(id, uzel("LoadImage", "Výřez ${i + 1}", JSONObject().put("image", obrazek)))
            val (skupina, slot) = slotCteniVic(i)
            vstupy.put("$skupina.$slot", odkaz(id))
            otazky.put(slot, JSONObject().put("text", otazka).put("add", false))
        }
        vstupy.put("reference_instructions", otazky.toString())
        return wf
            .put(N_CTENI_VIC, uzel(CTENI_VIC_CLASS, "Čtení storyboardu (víc výřezů)", vstupy))
            .put(N_CTENI_VIC_MOZNOSTI, moznostiCteni())
            .put(N_CTENI_VIC_VYSTUP, uzel("PreviewAny", "Panely", JSONObject().put("source", odkaz(N_CTENI_VIC, 1))))
    }

    fun skupinyCteni(dotazy: List<Pair<String, String>>, ctecka: (String) -> Boolean = SbReader::cte): List<List<Int>> {
        val skupiny = mutableListOf<MutableList<Int>>()
        var minule: Boolean? = null
        dotazy.forEachIndexed { i, (_, otazka) ->
            val c = ctecka(otazka)
            if (c != minule || skupiny.last().size >= CTENI_VIC_MAX) skupiny += mutableListOf<Int>()
            skupiny.last() += i
            minule = c
        }
        return skupiny
    }

    fun textyCteniVic(text: String, pocet: Int): List<String>? =
        text.replace("\r\n", "\n").split("\n").takeIf { it.size == pocet }

    private fun moznostiCteni(): JSONObject = uzel("MiniMaxH3RewriterOptions", "Nastavení čtení", JSONObject()
        .put("max_new_tokens", CTENI_MAX_TOKENU).put("temperature", 0.0).put("top_p", 0.9).put("top_k", 40)
        .put("repetition_penalty", 1.05).put("attn_implementation", "sdpa")
        .put("auto_download", true).put("use_lora", false))

    const val N_UNET = "190"
    const val N_CLIP = "191"
    const val N_VAE = "192"
    const val N_VAE_ZVUK = "193"
    const val N_SAGE = "18"
    const val N_POZORNOST = "400"
    const val N_LORA = "271"

    const val N_REALISMUS = "281"

    const val N_LORA_UZIVATEL_PRVNI = 282

    const val N_DETAILY = "285"
    const val N_SHIFT = "204"

    const val N_ADALN = "291"
    const val ADALN_CLASS = "MiniMaxH3AdalnZRef2va"
    const val ADALN_REF2VA = "minimax_h3_ref2va_pruned_int8_convrot.safetensors"
    const val ADALN_BLOKY = "15-24"

    fun drziHlasMoznost(scene: SbFilmScene): Boolean =
        scene.model == SbModel.SINGULARITY && scene.dialogyHiggs && !scene.zamcenaStopa
    const val N_ADAPTER = "269"
    const val N_MEDIA = "280"

    const val N_REFMODY = "990"
    const val N_KONTEXT = "328"
    const val N_KROKY = "5"
    const val N_SAMPLER = "7"
    const val N_SETUP = "500"

    const val N_USEK_PRVNI = 501
    const val N_OBRAZEK_PRVNI = 214
    const val N_COLLECT = "600"

    const val SINGULARITY_SIGMY_1 = "1.0, 0.9975, 0.9917, 0.9825, 0.9694, 0.9504, 0.9234, 0.883, 0.8206, 0.0"
    const val SINGULARITY_SIGMY_2 = "0.8206, 0.7207, 0.5487, 0.2707, 0.0"
    const val SINGULARITY_ZVETSENI = 1.5
    const val SINGULARITY_PRVNI_PRUCHOD = "360P"

    const val REFINE_CLASS = "MiniMaxH3EasySegmentRefine_SatoDive"
    const val CHYBI_DVA_PRUCHODY = "Singularity potřebuje na serveru uzel Segment Refine (balík Minimax-H3-Latent-Continuation) " +
        "a zvětšovač latentu minimax_h3_latent_upscaler_3d_fp16.safetensors v models/latent_upscale_models. Doinstaluj je a restartuj ComfyUI."

    const val SINGULARITY_PRVNI_PRUCHOD_HD = "480P"
    const val ZVETSOVAC_LATENTU = "minimax_h3_latent_upscaler_3d_fp16.safetensors"
    const val N_SIGMY_2 = "611"
    const val N_DOLADENI = "610"
    const val N_DECODE = "601"
    const val N_ULOZ = "602"

    const val N_SLOZKY = "603"
    const val N_TICHO = "604"
    const val N_HLASITOST = "605"
    const val N_SLOZIT = "606"

    const val UNET = "minimax_h3_fl2va_pruned_int8_convrot.safetensors"

    const val UNET_SINGULARITY = "Minimax-h3_Singularity_ref2va_v2_pruned_int8.safetensors"
    const val LORA_SINGULARITY = "minimax_h3_ref2v_turbo_4step_v0.1_comfyui_bf16.safetensors"
    const val CLIP = "qwen3vl_32b_minimax_h3_nvfp4_awq.safetensors"
    const val VAE = "minimax_h3_video_vae_fp16.safetensors"
    const val VAE_ZVUK = "minimax_h3_audio_vae_fp32.safetensors"
    const val LORA = "minimax_h3_ref2v_turbo_8step_v1.0_768p_comfyui_bf16.safetensors"
    const val LORA_SILA = 1.0

    const val SHIFT_VIDEO_TURBO = 12.0
    const val KROKU = SbFilmScene.TURBO_KROKY
    const val SHIFT_VIDEO = 12.191111
    const val SHIFT_AUDIO = 3.0

    const val SHIFT_VIDEO_32 = 12.0
    const val LORA_32 = "h3\\TaoMate-H3-3step-ComfyUI.safetensors"
    const val KONTEXT_SNIMKU = 22
    const val ROZLISENI = "480P"
    const val CONTINUITY = "latent_guide"

    const val FPS = 24.0

    fun skrytaPredponaS(usek: Int): Double =
        if (usek <= 0 || CONTINUITY == "native_guide") 0.0 else KONTEXT_SNIMKU / FPS

    fun sekundyProUzel(sekundy: Double): String = "%.3f".format(java.util.Locale.ROOT, sekundy)

    fun snimkyUseku(sekundy: Double): Int {
        val cil = maxOf(5.0, sekundyProUzel(sekundy).toDouble() * FPS)
        val bloky = maxOf(0.0, Math.rint((cil - 5) / 17)).toInt()
        return bloky * 17 + 5
    }

    fun zacatekUsekuS(sekundy: List<Double>, k: Int): Double = sekundy.take(k).sumOf { snimkyUseku(it) } / FPS

    private val CAS = Regex("""(?<![\d:.])(\d{1,3}):(\d{2})(\.\d{1,3})?(?![\d:])""")
    private val PRED_CASEM = Regex("""(?i)\bat\s*$""")
    private val D_BLOK = Regex("""<d>.*?</d>""", RegexOption.DOT_MATCHES_ALL)
    private val ZABER1_BEZ_CASU = Regex("""(?m)^([ \t]*\[Shot 1])[ \t]*(?!:?\s*At\s+\d)(?:(A|An|The)\b)?""")
    private val ZABER2_BEZ_CASU = Regex("""(?m)^([ \t]*\[Shot 2])[ \t]*(?!:?\s*At\s+\d)(?:(A|An|The)\b)?""")
    private val ZNACKA_ZABERU = Regex("""\[Shot\s*(\d+)]""")
    private val ZABER1_S_CASEM = Regex("""(?m)^([ \t]*\[Shot 1])[ \t]*:?[ \t]*At\s+\d{1,3}:\d{2}(?:\.\d{1,3})?,?[ \t]*""")

    private val PREDPONA_NE = Regex("""(?i)<(?:Picture|Audio|Video)\b|\d{1,3}:\d{2}|\b(?:says|speaks|speaking|talks|talking|asks|answers|replies|shouts|whispers|sings)\b""")
    private val ZNACKA_POSTAVY = Regex("""<Subject\s*(\d+)>""")
    private val DEF_POSTAVY = Regex("""<Subject\s*(\d+)>\s+is\s+([^,.;\n]+)""")

    const val PREDPONA_OBECNE = "The framing that ends the previous moment holds briefly, and nobody speaks."

    private val UVOD_STRIHU = Regex(
        """^(?:(?:then|now|finally)\s*,?\s*)?(?:(?:a\s+)?(?:hard\s+)?cut\s+(?:opens\s+on|to)|the\s+(?:shot|film|camera|scene)\s+(?:then\s+)?(?:opens\s+with\s+a\s+(?:hard\s+)?cut\s+to|(?:hard\s+)?cuts\s+(?:back\s+)?to|switches\s+to|opens\s+on))\s*(?:a\s+new\s+(?:camera\s+setup|place|angle)\s*:\s*)?""",
        RegexOption.IGNORE_CASE,
    )
    private val SLOVO_STRIH = Regex("""(?i)\bcuts?\b""")

    private fun postavyPromptu(t: String): Map<Int, String> {
        val od = t.indexOf("subject_definitions:").takeIf { it >= 0 } ?: return emptyMap()
        val po = t.indexOf("summary:", od).takeIf { it > od } ?: t.length
        return DEF_POSTAVY.findAll(t.substring(od, po)).associate { it.groupValues[1].toInt() to it.groupValues[2].trim() }
    }

    fun zaberPredpony(predchozi: String?, text: String): String {
        if (predchozi == null) return PREDPONA_OBECNE
        val iDd = predchozi.indexOf("detailed_description:").takeIf { it >= 0 } ?: return PREDPONA_OBECNE
        val konec = listOf("overall_soundscape:", "non_diegetic_music:").map { predchozi.indexOf(it, iDd) }
            .filter { it > iDd }.minOrNull() ?: predchozi.length
        val dd = predchozi.substring(iDd, konec)
        val posledni = ZNACKA_ZABERU.findAll(dd).lastOrNull() ?: return PREDPONA_OBECNE
        val blok = dd.substring(posledni.range.last + 1).trim()
            .replace(Regex("""^At\s+\d{1,3}:\d{2}(?:\.\d{1,3})?,?\s*"""), "")

        val veta = UVOD_STRIHU.replace(blok.substringBefore(". ").substringBefore("\n").trim().trimEnd('.'), "").trim()
        if (veta.length < 15 || "<d>" in veta || "</d>" in veta || PREDPONA_NE.containsMatchIn(veta)) return PREDPONA_OBECNE
        if (SLOVO_STRIH.containsMatchIn(veta) || ("<Subject" !in veta && veta.length < 30)) return PREDPONA_OBECNE
        val stare = postavyPromptu(predchozi)
        val nove = postavyPromptu(text)
        var jiste = true
        val prem = ZNACKA_POSTAVY.replace(veta) { m ->
            val jm = stare[m.groupValues[1].toInt()]
            val k = jm?.let { j -> nove.entries.firstOrNull { it.value.equals(j, ignoreCase = true) }?.key }
            if (k == null) { jiste = false; m.value } else "<Subject $k>"
        }
        if (!jiste) return PREDPONA_OBECNE
        val cista = prem.replace(Regex("""\s*\(S\d+\)"""), "").trim()
        return cista.replaceFirstChar { it.uppercase() } + ", held for a moment while nobody speaks."
    }

    fun casyVeVzorku(
        text: String, posunS: Double,

        navazujeBezStrihu: Boolean = false,

        zaberPredpony: String? = null,
    ): String {
        if (posunS <= 0.0) return text
        fun posun(kus: String) = CAS.replace(kus) { m ->
            val predtim = kus.substring(0, m.range.first)
            if (m.groups[3] == null && !PRED_CASEM.containsMatchIn(predtim)) return@replace m.value
            val s = m.groupValues[1].toInt() * 60 + (m.groupValues[2] + m.groupValues[3]).toDouble()
            SbFilmPlan.casH3(s + posunS)
        }
        val sb = StringBuilder()
        var od = 0
        D_BLOK.findAll(text).forEach { m ->
            sb.append(posun(text.substring(od, m.range.first))).append(m.value)
            od = m.range.last + 1
        }
        sb.append(posun(text.substring(od)))
        if (navazujeBezStrihu) return sb.toString()
        if (zaberPredpony != null) {

            val bezCasu1 = ZABER1_S_CASEM.replace(sb.toString()) { m -> m.groupValues[1] + " " }
            val precislovany = ZNACKA_ZABERU.replace(bezCasu1) { m -> "[Shot ${m.groupValues[1].toInt() + 1}]" }
            val m2 = ZABER2_BEZ_CASU.find(precislovany)
            if (m2 != null && precislovany.contains("[Shot 1]").not()) {
                val radek = precislovany.lastIndexOf('\n', m2.range.first).let { if (it < 0) 0 else it + 1 }
                val odsazeni = m2.groupValues[1].substringBefore("[Shot 2]")
                val sCasem = precislovany.replaceRange(m2.range,
                    "${m2.groupValues[1]} At ${SbFilmPlan.casH3(posunS)}, " + m2.groupValues[2].lowercase())
                return sCasem.substring(0, radek) + "$odsazeni[Shot 1] $zaberPredpony\n" + sCasem.substring(radek)
            }
        }
        return ZABER1_BEZ_CASU.replace(sb.toString()) { m ->

            "${m.groupValues[1]} At ${SbFilmPlan.casH3(posunS)}, " + m.groupValues[2].lowercase()
        }
    }

    fun buildFilm(
        scene: SbFilmScene,
        useky: List<SbUsek>,
        zadani: List<String>,
        obrazky: List<String>,
        pomer: String,
        seed: Long,

        pozornost: cz.promptlab.h3video.data.Pozornost = cz.promptlab.h3video.data.Pozornost.KITCHEN,
        shiftZvuk: Double = SHIFT_AUDIO,

        vyrovnatZvuk: Boolean = false,

        adalnRef2va: Boolean = false,

        dvaPruchodyNaServeru: Boolean = true,

        stopy: List<cz.promptlab.h3video.data.SbDialogy.Stopa>? = null,

        rozmazatTvareNaServeru: Boolean = false,

        hlavy: List<cz.promptlab.h3video.data.SbTvareListu.Hlava> = emptyList(),
    ): JSONObject {
        require(useky.isNotEmpty() && useky.size == zadani.size) { t("úseky a zadání nesedí") }

        val bezListu = cz.promptlab.h3video.data.SbBezListu.plati(scene) && obrazky.size > 1
        val obrazkyVidea = if (bezListu) obrazky.drop(1) else obrazky

        val souboryVidea = scene.uploadImages.let { if (bezListu) it.drop(1) else it }
        val refMapa = if (souboryVidea.size == obrazkyVidea.size) cz.promptlab.h3video.data.SbRefModFilm.mapa(scene, souboryVidea) else emptyMap()
        val pocetFotekVidea = obrazkyVidea.size - refMapa.size
        val wf = JSONObject()
        wf.put(N_UNET, uzel("UNETLoader", "Model", JSONObject()
            .put("unet_name", if (scene.model == SbModel.SINGULARITY) UNET_SINGULARITY else UNET).put("weight_dtype", "default")))
        wf.put(N_CLIP, uzel("CLIPLoader", "Textový enkodér", JSONObject()
            .put("clip_name", CLIP).put("type", "minimax").put("device", "default")))
        wf.put(N_VAE, uzel("VAELoader", "VAE obrazu", JSONObject().put("vae_name", VAE)))

        val holy = if (adalnRef2va && drziHlasMoznost(scene) && scene.drziHlas) {
            wf.put(N_ADALN, uzel(ADALN_CLASS, "Singularity drží hlas", JSONObject()
                .put("model", odkaz(N_UNET)).put("ref2va", ADALN_REF2VA).put("bloky", ADALN_BLOKY).put("final_layer", true)))
            N_ADALN
        } else N_UNET
        wf.put(N_VAE_ZVUK, uzel("VAELoader", "VAE zvuku", JSONObject().put("vae_name", VAE_ZVUK)))

        if (pozornost == cz.promptlab.h3video.data.Pozornost.SAGE) {

            wf.put(N_SAGE, uzel("MiniMaxH3MemoryEfficientSageAttentionPatch", "Sage", JSONObject().put("model", odkaz(holy))))
            wf.put(N_POZORNOST, uzel("ModelAttentionBackend", "Pozornost", JSONObject()
                .put("model", odkaz(N_SAGE)).put("attention", "pytorch attention")))
        } else {
            wf.put(N_POZORNOST, uzel("ModelAttentionBackend", "Attention", JSONObject()
                .put("model", odkaz(holy)).put("attention", pozornost.backend)))
        }

        fun predShiftem(zdroj: String): String {
            var model = zdroj
            if (scene.realismus) {
                wf.put(N_REALISMUS, uzel(RealismusLora.TRIDA, "Realismus", JSONObject()
                    .put("model", odkaz(model)).put("lora_name", RealismusLora.SOUBOR)
                    .put("strength", realismusSila(scene)).put("low_vram", false)))
                model = N_REALISMUS
            }
            if (scene.detaily) {
                wf.put(N_DETAILY, uzel(DetailyLora.TRIDA, "Detaily", JSONObject()
                    .put("model", odkaz(model)).put("lora_name", DetailyLora.SOUBOR)
                    .put("strength", detailySila(scene)).put("low_vram", false)))
                model = N_DETAILY
            }
            cz.promptlab.h3video.data.SbLory.doGrafu(scene.lory).forEachIndexed { i, l ->
                val id = (N_LORA_UZIVATEL_PRVNI + i).toString()
                wf.put(id, uzel(RealismusLora.TRIDA, "LoRA ${i + 1}", JSONObject()
                    .put("model", odkaz(model)).put("lora_name", l.soubor)
                    .put("strength", cz.promptlab.h3video.data.SbLory.sila(l)).put("low_vram", false)))
                model = id
            }
            return model
        }

        val (model, rozvrh) = when (scene.model) {

            SbModel.SINGULARITY -> {
                wf.put(N_LORA, uzel("MiniMaxH3TurboLoRA", "Singularity LoRA", JSONObject()
                    .put("model", odkaz(N_POZORNOST)).put("lora_name", LORA_SINGULARITY)
                    .put("strength", 1.0).put("low_vram", false)))
                val zdroj = predShiftem(N_LORA)
                wf.put(N_SHIFT, uzel("MiniMaxH3SigmaShift", "Shift", JSONObject()
                    .put("model", odkaz(zdroj))
                    .put("shift_video", SHIFT_VIDEO_TURBO).put("shift_audio", shiftZvuk)))
                N_SHIFT to N_SHIFT
            }
            SbModel.TURBO -> {
                wf.put(N_LORA, uzel("MiniMaxH3TurboLoRA", "Turbo LoRA", JSONObject()
                    .put("model", odkaz(N_POZORNOST)).put("lora_name", LORA)
                    .put("strength", LORA_SILA).put("low_vram", false)))
                val zdroj = predShiftem(N_LORA)
                wf.put(N_SHIFT, uzel("MiniMaxH3SigmaShift", "Shift", JSONObject()
                    .put("model", odkaz(zdroj))
                    .put("shift_video", SHIFT_VIDEO_TURBO).put("shift_audio", shiftZvuk)))
                N_SHIFT to N_SHIFT
            }
            SbModel.KVALITA -> {
                val zdroj = predShiftem(N_POZORNOST)
                wf.put(N_SHIFT, uzel("MiniMaxH3SigmaShift", "Shift", JSONObject()
                    .put("model", odkaz(zdroj))
                    .put("shift_video", SHIFT_VIDEO).put("shift_audio", shiftZvuk)))
                N_SHIFT to N_SHIFT
            }
            SbModel.TRIPLUSDVA -> {
                wf.put(N_LORA, uzel("MiniMaxH3TurboLoRA", "TaoMate LoRA", JSONObject()
                    .put("model", odkaz(N_POZORNOST)).put("lora_name", LORA_32)
                    .put("strength", 1.0).put("low_vram", false)))
                val zdroj = predShiftem(N_LORA)
                wf.put(N_SHIFT, uzel("MiniMaxH3SigmaShift", "Shift", JSONObject()
                    .put("model", odkaz(zdroj))
                    .put("shift_video", SHIFT_VIDEO_32).put("shift_audio", shiftZvuk)))

                N_SHIFT to N_UNET
            }
        }
        wf.put(N_ADAPTER, uzel("MiniMaxH3EasyModelAdapter_SatoDive", "Balík H3", JSONObject()
            .put("text_encoder", odkaz(N_CLIP)).put("video_vae", odkaz(N_VAE))
            .put("audio_vae", odkaz(N_VAE_ZVUK)).put("ref2va_model", odkaz(N_UNET))))

        val media = JSONObject().put("image_count", pocetFotekVidea).put("video_count", 0).put("audio_count", 0)
        var poradi = 0
        obrazkyVidea.forEachIndexed { i, jmeno ->
            if (i in refMapa) return@forEachIndexed
            val n = poradi++
            val id = (N_OBRAZEK_PRVNI + n).toString()
            val fotekPostav = cz.promptlab.h3video.data.SbKnihovnaFilm.fotky(scene).size
            val popisek = when {

                !scene.seStoryboardem && i >= fotekPostav && i - fotekPostav < cz.promptlab.h3video.data.SbMistoDeje.obrazky(scene).size ->
                    if (scene.prostrediDeje != null && i == fotekPostav) "Prostředí"
                    else "Rekvizita ${i - fotekPostav + (if (scene.prostrediDeje != null) 0 else 1)}"
                !scene.seStoryboardem -> "Postava ${i + 1}"
                bezListu -> cz.promptlab.h3video.data.SbKnihovnaFilm.fotky(scene).getOrNull(i)?.jmeno ?: "Postava ${i + 1}"
                i == 0 -> "Storyboard"

                else -> cz.promptlab.h3video.data.SbKnihovnaFilm.fotky(scene).getOrNull(i - 1)?.jmeno ?: "Postava $i"
            }
            wf.put(id, uzel("LoadImage", popisek, JSONObject().put("image", jmeno)))

            val listSTvarem = i == 0 && scene.seStoryboardem && !bezListu && cz.promptlab.h3video.data.SbTvareListu.plati(scene)
            val zdroj = when {
                listSTvarem && hlavy.isNotEmpty() -> rozmazHlavy(wf, id, hlavy)
                listSTvarem && rozmazatTvareNaServeru -> rozmazTvare(wf, id)
                else -> id
            }
            media.put("image_${n + 1}", odkaz(zdroj))
        }
        wf.put(N_MEDIA, uzel("MiniMaxH3EasyMediaBridge_SatoDive", "Reference", media))

        val znacky = (1..pocetFotekVidea).joinToString(" ") { "<Picture $it>" }
        val celkem = useky.sumOf { it.sekundy }
        wf.put(N_KONTEXT, uzel("MiniMaxH3EasyContextSegments_SatoDive", "Plán úseků", JSONObject()
            .put("h3_bundle", odkaz(N_ADAPTER))
            .put("mode", "context_segments").put("audio_mode", "generated")
            .put("prompt", SbFilmPlan.planovaciText(useky, znacky))
            .also { u ->

                val orientace = LongMmPomer.entries.firstOrNull { it.kod == pomer } ?: scene.pomer
                val platno = SbPlatno.platno(orientace, scene.megapixely)
                val stitek = SbPlatno.stitek(orientace, platno)

                val presny = scene.presnyPomer
                if (presny != null && !(scene.model == SbModel.SINGULARITY && dvaPruchodyNaServeru)) {

                    val (w, h) = cz.promptlab.h3video.data.presnePlatno(presny.first, presny.second, platno.width.toLong() * platno.height)
                    u.put("resolution", SbPlatno.stitekNejblizsi(platno)).put("aspect_ratio", "Custom")
                        .put("custom_ratio", pomer).put("width", w).put("height", h)
                } else if (scene.model == SbModel.SINGULARITY && dvaPruchodyNaServeru) {
                    u.put("resolution", scene.singularityVystup.prvni).put("aspect_ratio", pomer).put("custom_ratio", pomer)
                        .put("width", 1344).put("height", 768)
                } else if (stitek != null) {
                    u.put("resolution", stitek).put("aspect_ratio", pomer).put("custom_ratio", pomer)
                        .put("width", 1344).put("height", 768)
                } else {
                    u.put("resolution", SbPlatno.stitekNejblizsi(platno)).put("aspect_ratio", "Custom")
                        .put("custom_ratio", pomer).put("width", platno.width).put("height", platno.height)
                }
            }
            .put("seconds", celkem)
            .put("segment_seconds", useky.joinToString(",") { sekundyProUzel(it.sekundy) })

            .put("context_length", KONTEXT_SNIMKU).put("continuity_mode", CONTINUITY)
            .put("transition_seconds", 0.0).put("advanced", false).put("fps", 24.0)
            .put("keyframe_role", "first").put("ref_image_size", refImageSize(scene.vernostReferenci))
            .put("reference_mention_mode", "index")
            .put("prompt_optimizer_settings", false).put("prompt_optimizer_scene_guide", "none")
            .put("context_prompt_optimizer_mode", "whole_sequence").put("context_prompt_optimizer_concurrency", 3)
            .put("enable_detail_daemon", false).put("detail_strength", 0.0)
            .put("ref_image_strength", 1.0).put("ref_video_strength", 1.0)
            .put("ref_video1_strength", 1.0).put("ref_video2_strength", 1.0).put("ref_video3_strength", 1.0)
            .put("ref_video1_range", "").put("ref_video2_range", "").put("ref_video3_range", "")
            .put("seed_video_strength", 1.0).put("seed_video_reserved_seconds", 0.0)
            .put("media", odkaz(N_MEDIA))
            .also { u ->
                if (refMapa.isNotEmpty()) {
                    wf.put(N_REFMODY, uzel("MiniMaxH3RefModStack", "Postavy z počítače", JSONObject()
                        .put("stack_state", cz.promptlab.h3video.data.SbRefModFilm.stackState(refMapa))))
                    u.put("refmods", odkaz(N_REFMODY))
                }
            }))

        val dvaPruchody = scene.model == SbModel.SINGULARITY && dvaPruchodyNaServeru
        if (dvaPruchody) wf.put(N_KROKY, uzel("ManualSigmas", "Kroky – 1. průchod", JSONObject().put("sigmas", SINGULARITY_SIGMY_1)))
        else wf.put(N_KROKY, uzel("BasicScheduler", "Kroky", JSONObject()
            .put("model", odkaz(rozvrh))
            .put("scheduler", if (scene.model == SbModel.KVALITA) "beta" else "simple")
            .put("steps", scene.kroky).put("denoise", 1.0)))
        wf.put(N_SAMPLER, uzel("KSamplerSelect", "Sampler", JSONObject().put("sampler_name",
            if (scene.model == SbModel.TRIPLUSDVA) "res_multistep" else "euler")))
        wf.put(N_SETUP, uzel("MiniMaxH3EasySegmentSampleSetup_SatoDive", "Nastavení úseků", JSONObject()
            .put("h3_context", odkaz(N_KONTEXT, 1)).put("model", odkaz(model))
            .put("sampler", odkaz(N_SAMPLER)).put("sigmas", odkaz(N_KROKY))))

        val stopyFilmu = stopy ?: runCatching { cz.promptlab.h3video.data.SbDialogy.planuj(scene, useky) }.getOrDefault(emptyList())
        var predchozi: String? = null

        val zadaniUseku = if (scene.zdroj == cz.promptlab.h3video.data.SbZdroj.DEJ && !scene.seStoryboardem)
            cz.promptlab.h3video.data.SbDejPravidla.stejnyStyl(zadani) else zadani
        zadaniUseku.forEachIndexed { i, text ->
            val id = (N_USEK_PRVNI + i).toString()

            val navazuje = i > 0 && useky[i].panely.isNotEmpty() && useky[i - 1].panely.isNotEmpty() &&
                cz.promptlab.h3video.data.SbNavaznost.jePokracovani(
                    useky[i].panely.first(), useky[i - 1].panely.last(), cz.promptlab.h3video.data.SbStrihUseku.jedenZaber(scene))
            val vstupy = JSONObject()
                .put("seed", (seed + i) and 0xFFFFFFFFL)

                .put("prompt_override", zadaniProServer(scene, casyVeVzorku(
                    cz.promptlab.h3video.data.SbZadaniH3.uprav(

                        cz.promptlab.h3video.data.SbHudbaVeVideu.bezHudbyVeViceUsecich(
                            cz.promptlab.h3video.data.SbHudbaVeVideu.bezKlaviru(
                                cz.promptlab.h3video.data.SbStrihyPodleReci.oprav(text, stopyFilmu.filter { it.usek == i }.singleOrNull())),
                            zadaniUseku.size),
                        useky[i], cz.promptlab.h3video.data.SbStrihUseku.jedenZaber(scene))

                        .let { if (scene.model == SbModel.SINGULARITY) cz.promptlab.h3video.data.SbZadaniSingularity.uprav(
                            it, useky[i], scene.jedenZaber) else it }
                        .let { if (bezListu) cz.promptlab.h3video.data.SbBezListu.uprav(it) else it }
                        .let { cz.promptlab.h3video.data.SbRefModFilm.uprav(it, obrazkyVidea.size, refMapa) },
                    skrytaPredponaS(i),

                    navazujeBezStrihu = navazuje,

                    zaberPredpony = if (i > 0 && !navazuje) zaberPredpony(zadani[i - 1], text) else null,
                )))
            if (predchozi == null) vstupy.put("sample_setup", odkaz(N_SETUP))
            else vstupy.put("previous_segment", odkaz(predchozi!!))
            wf.put(id, uzel("MiniMaxH3EasySegmentStep_SatoDive", "Úsek ${i + 1}", vstupy))
            predchozi = id
        }
        wf.put(N_COLLECT, uzel("MiniMaxH3EasySegmentCollect_SatoDive", "Sběr úseků",
            JSONObject().put("final_segment", odkaz(predchozi!!))))
        if (dvaPruchody) {
            wf.put(N_SIGMY_2, uzel("ManualSigmas", "Kroky – 2. průchod", JSONObject().put("sigmas", SINGULARITY_SIGMY_2)))
            wf.put(N_DOLADENI, uzel(REFINE_CLASS, "Doladění ve vyšším rozlišení", JSONObject()
                .put("refine_mode", "latent_upscale").put("h3_context", odkaz(N_KONTEXT, 1)).put("segments", odkaz(N_COLLECT))
                .put("model", odkaz(model)).put("sampler", odkaz(N_SAMPLER)).put("sigmas", odkaz(N_SIGMY_2))
                .put("seed", seed and 0xFFFFFFFFL).put("refine_execution", "whole_segment")
                .put("target_width", 0).put("target_height", 0)
                .put("latent_upscale_model", ZVETSOVAC_LATENTU)
                .put("latent_upscale_scale", SINGULARITY_ZVETSENI)
                .put("latent_upscale_device", "cuda").put("latent_upscale_precision", "fp16")
                .put("tile_width", 512).put("tile_height", 512)
                .put("tile_overlap", 128).put("tile_fade", 32)
                .put("segment_seeds", "default")))
        }
        wf.put(N_DECODE, uzel("MiniMaxH3EasySegmentDecode_SatoDive", "Dekódování",
            JSONObject().put("segments", odkaz(if (dvaPruchody) N_DOLADENI else N_COLLECT))))

        val video = if (vyrovnatZvuk) {
            wf.put(N_SLOZKY, uzel("GetVideoComponents", "Složky filmu", JSONObject().put("video", odkaz(N_DECODE))))
            wf.put(N_TICHO, uzel("EmptyAudio", "Bez hudby", JSONObject()
                .put("duration", 1.0).put("sample_rate", 44100).put("channels", 2)))
            wf.put(N_HLASITOST, uzel(SbHudbaBuilder.DUCK_CLASS, "Hlasitost filmu", JSONObject()
                .put("dialog", odkaz(N_SLOZKY, 1)).put("hudba", odkaz(N_TICHO))
                .put("hudba_pod_reci_db", SbHudbaBuilder.POD_RECI_VYCHOZI)
                .put("fade_in_s", 0.0).put("fade_out_s", 0.0).put("cil_lufs", SbHudbaBuilder.CIL_LUFS)))
            wf.put(N_SLOZIT, uzel("CreateVideo", "Film se zvukem", JSONObject()
                .put("images", odkaz(N_SLOZKY, 0)).put("fps", odkaz(N_SLOZKY, 2)).put("audio", odkaz(N_HLASITOST, 0))))
            N_SLOZIT
        } else N_DECODE
        wf.put(N_ULOZ, uzel("SaveVideo", "Uložit", JSONObject()
            .put("video", odkaz(video)).put("filename_prefix", "PocketSbFilm")
            .put("format", "auto").put("codec", "auto")))
        return wf
    }

    fun realismusSila(scene: SbFilmScene): Double =
        Math.round(scene.realismusSila.coerceIn(SbFilmScene.REALISMUS_MIN, SbFilmScene.REALISMUS_MAX) * 100.0) / 100.0

    fun detailySila(scene: SbFilmScene): Double = DetailyLora.sila(scene.detailySila)

    fun zadaniProServer(scene: SbFilmScene, text: String): String =
        cz.promptlab.h3video.data.H3LoraNapovedy.sNapovedami(
            cz.promptlab.h3video.data.SbLory.sTriggery(
                if (scene.realismus) RealismusLora.sTriggerem(text) else text, scene.lory,
            ),
            scene.lory,
        )

    const val REF_UZEL_MAX = "original"
    const val REF_UZEL_VYVAZENE = "1k"

    fun refImageSize(vernost: String): String =
        if (vernost == SbFilmScene.REF_VYVAZENE) REF_UZEL_VYVAZENE else REF_UZEL_MAX

    fun nodeClasses(wf: JSONObject): Map<String, String> =
        wf.keys().asSequence().mapNotNull { id ->
            wf.optJSONObject(id)?.optString("class_type")?.takeIf { it.isNotEmpty() }?.let { id to it }
        }.toMap()

    fun stageForClass(cls: String?): Stage = when (cls) {
        "UNETLoader", "CLIPLoader", "VAELoader", "MiniMaxH3TurboLoRA", "MiniMaxH3SigmaShift",
        "MiniMaxH3EasyModelAdapter_SatoDive", "MiniMaxH3MemoryEfficientSageAttentionPatch",
        "ModelAttentionBackend", ADALN_CLASS -> Stage.MODELS

        "LoadAudio", "EmptyAudio", "AudioConcat", "AudioMerge", "TrimAudioDuration",
        "LoadImage", "MiniMaxH3EasyMediaBridge_SatoDive" -> Stage.REFERENCES
        "MiniMaxH3EasyContextSegments_SatoDive", "BasicScheduler", "ManualSigmas", "KSamplerSelect",
        "MiniMaxH3EasySegmentSampleSetup_SatoDive" -> Stage.ENCODING
        "MiniMaxH3EasySegmentStep_SatoDive", REFINE_CLASS -> Stage.SAMPLING
        "MiniMaxH3EasySegmentCollect_SatoDive", "MiniMaxH3EasySegmentDecode_SatoDive" -> Stage.DECODING
        else -> Stage.MUXING
    }

    fun rangeForNode(id: String?, cls: String?, nodeClasses: Map<String, String>): Pair<Float, Float> =
        when (stageForClass(cls)) {
            Stage.MODELS -> 0.00f to 0.10f
            Stage.REFERENCES -> 0.10f to 0.14f
            Stage.ENCODING -> 0.14f to 0.22f
            Stage.SAMPLING -> {

                val doladeni = REFINE_CLASS in nodeClasses.values
                val konec = if (doladeni) 0.70f else 0.90f
                val useky = nodeClasses.filterValues { it == "MiniMaxH3EasySegmentStep_SatoDive" }
                    .keys.mapNotNull { it.toIntOrNull() }.sorted()
                val poradi = id?.toIntOrNull()?.let { useky.indexOf(it) } ?: -1
                if (cls == REFINE_CLASS) 0.70f to 0.90f
                else if (useky.isEmpty() || poradi < 0) 0.22f to konec
                else {
                    val krok = (konec - 0.22f) / useky.size
                    (0.22f + krok * poradi) to (0.22f + krok * (poradi + 1))
                }
            }
            Stage.DECODING -> 0.90f to 0.98f
            else -> 0.98f to 1.00f
        }

    fun reportsSteps(cls: String?): Boolean = cls == "MiniMaxH3EasySegmentStep_SatoDive"

    fun globalniKrok(
        id: String?, nodeClasses: Map<String, String>, value: Int, max: Int,
    ): Pair<Int, Int> {
        val useky = nodeClasses.filterValues { it == "MiniMaxH3EasySegmentStep_SatoDive" }
            .keys.mapNotNull { it.toIntOrNull() }.sorted()
        val poradi = id?.toIntOrNull()?.let { useky.indexOf(it) } ?: -1
        if (poradi < 0 || max <= 0) return value to max
        return (poradi * max + value) to (useky.size * max)
    }

    private fun uzel(cls: String, titulek: String, vstupy: JSONObject) = JSONObject()
        .put("class_type", cls)
        .put("inputs", vstupy)
        .put("_meta", JSONObject().put("title", titulek))

    private fun odkaz(uzel: String, slot: Int = 0) = JSONArray().put(uzel).put(slot)

    const val N_TVARE_MASKA = "230"
    const val N_TVARE_PRAH = "231"
    const val N_TVARE_ROZSIR = "232"
    const val N_TVARE_ROZMAZ = "233"
    const val N_TVARE_LIST = "234"

    private fun rozmazTvare(wf: JSONObject, list: String): String {
        val tl = cz.promptlab.h3video.data.SbTvareListu
        wf.put(N_TVARE_MASKA, uzel(tl.CLIPSEG, "Hlavy na listu", JSONObject()
            .put("image", odkaz(list)).put("text", tl.HLEDEJ)))
        wf.put(N_TVARE_PRAH, uzel(tl.PRAH_UZEL, "Hlavy – práh", JSONObject()
            .put("mask", odkaz(N_TVARE_MASKA)).put("value", tl.PRAH)))
        wf.put(N_TVARE_ROZSIR, uzel(tl.ROZSIRENI_UZEL, "Hlavy – rozšíření", JSONObject()
            .put("mask", odkaz(N_TVARE_PRAH)).put("expand", tl.ROZSIRENI_PX).put("incremental_expandrate", 0.0)
            .put("tapered_corners", true).put("flip_input", false).put("blur_radius", tl.ROZOSTRENI_MASKY)
            .put("lerp_alpha", 1.0).put("decay_factor", 1.0).put("fill_holes", true)))
        wf.put(N_TVARE_ROZMAZ, uzel("ImageBlur", "Rozmazaný list", JSONObject()
            .put("image", odkaz(list)).put("blur_radius", tl.ROZMAZANI).put("sigma", tl.ROZMAZANI_SIGMA)))
        wf.put(N_TVARE_LIST, uzel("ImageCompositeMasked", "List bez tváří", JSONObject()
            .put("destination", odkaz(list)).put("source", odkaz(N_TVARE_ROZMAZ)).put("x", 0).put("y", 0)
            .put("resize_source", false).put("mask", odkaz(N_TVARE_ROZSIR))))
        return N_TVARE_LIST
    }

    const val N_HLAVY_PRVNI = 2400
    const val N_HLAVY_PLATNO = "235"
    const val N_HLAVY_OBRAZ = "236"
    const val N_HLAVY_MEKKA = "237"
    const val N_HLAVY_MASKA = "238"
    const val N_HLAVY_ROZMAZ2 = "239"

    private fun rozmazHlavy(wf: JSONObject, list: String, hlavy: List<cz.promptlab.h3video.data.SbTvareListu.Hlava>): String {
        val tl = cz.promptlab.h3video.data.SbTvareListu
        val c = tl.PLATNO
        wf.put(N_HLAVY_PLATNO, uzel("SolidMask", "Hlavy – plátno", JSONObject().put("value", 0.0).put("width", c).put("height", c)))
        var pred = N_HLAVY_PLATNO
        hlavy.forEachIndexed { n, h ->
            val rx = tl.REZERVA_X * h.w
            val ry = tl.REZERVA_Y * h.h
            val x0 = (h.x - rx).coerceIn(0.0, 1.0)
            val y0 = (h.y - ry).coerceIn(0.0, 1.0)
            val x1 = (h.x + h.w + rx).coerceIn(0.0, 1.0)
            val y1 = (h.y + h.h + ry).coerceIn(0.0, 1.0)
            val obdelnik = (N_HLAVY_PRVNI + 2 * n).toString()
            val slozeni = (N_HLAVY_PRVNI + 2 * n + 1).toString()
            wf.put(obdelnik, uzel("SolidMask", "Hlava ${h.jmeno}", JSONObject().put("value", 1.0)
                .put("width", Math.round((x1 - x0) * c).toInt().coerceAtLeast(1))
                .put("height", Math.round((y1 - y0) * c).toInt().coerceAtLeast(1))))
            wf.put(slozeni, uzel("MaskComposite", "Hlavy – složení", JSONObject()
                .put("destination", odkaz(pred)).put("source", odkaz(obdelnik))
                .put("x", Math.round(x0 * c).toInt()).put("y", Math.round(y0 * c).toInt()).put("operation", "add")))
            pred = slozeni
        }
        wf.put(N_HLAVY_OBRAZ, uzel("MaskToImage", "Hlavy – maska", JSONObject().put("mask", odkaz(pred))))
        wf.put(N_HLAVY_MEKKA, uzel("ImageBlur", "Hlavy – měkký okraj", JSONObject()
            .put("image", odkaz(N_HLAVY_OBRAZ)).put("blur_radius", 8).put("sigma", 4.0)))
        wf.put(N_HLAVY_MASKA, uzel("ImageToMask", "Hlavy – maska", JSONObject().put("image", odkaz(N_HLAVY_MEKKA)).put("channel", "red")))
        wf.put(N_TVARE_ROZMAZ, uzel("ImageBlur", "Rozmazaný list", JSONObject()
            .put("image", odkaz(list)).put("blur_radius", tl.ROZMAZANI).put("sigma", tl.ROZMAZANI_SIGMA)))
        wf.put(N_HLAVY_ROZMAZ2, uzel("ImageBlur", "Rozmazaný list 2", JSONObject()
            .put("image", odkaz(N_TVARE_ROZMAZ)).put("blur_radius", tl.ROZMAZANI).put("sigma", tl.ROZMAZANI_SIGMA)))
        wf.put(N_TVARE_LIST, uzel("ImageCompositeMasked", "List bez tváří postav s fotkou", JSONObject()
            .put("destination", odkaz(list)).put("source", odkaz(N_HLAVY_ROZMAZ2)).put("x", 0).put("y", 0)
            .put("resize_source", false).put("mask", odkaz(N_HLAVY_MASKA))))
        return N_TVARE_LIST
    }
}
