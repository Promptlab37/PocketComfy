package cz.promptlab.h3video.data

import java.io.File

object TalkFilm {

    const val MAX_USEKU = SbDialogy.MAX_NA_FILM

    val MAX_REPLIKA_S: Double = SbFilmPlan.MAX_USEK_S - SbDialogy.NASTUP_S - SbDialogy.DOZVUK_FILM_S - SbFilmPlan.REZERVA_KONCE_S - 0.4

    data class Replika(val line: Line, val mluvci: Speaker, val startS: Double, val delkaS: Double)

    data class Usek(val sekundy: Double, val repliky: List<Replika>)

    private fun zaokrouhli(s: Double) = Math.round(s * 1000.0) / 1000.0

    private fun limit(k: Int) = if (k == 0) 362 / 24.0 + 1e-6 else SbFilmPlan.MAX_USEK_S

    fun repliky(s: TalkScene): List<Line> = s.written.filter { s.hlasPlati(it) && it.audioSeconds > 0f }

    fun plan(s: TalkScene): List<Usek> {
        val repliky = repliky(s)
        if (repliky.isEmpty()) return emptyList()
        val useky = mutableListOf<Usek>()
        var aktualni = mutableListOf<Replika>()
        var t = 0.0

        fun nastup() = if (useky.isEmpty()) SbDialogy.NASTUP_CELEK_S else SbDialogy.NASTUP_S
        repliky.forEachIndexed { i, l ->
            val mluvci = s.speakerOf(l) ?: return@forEachIndexed
            val d = l.audioSeconds.toDouble()
            val posledni = i == repliky.lastIndex
            var start = t + when {
                aktualni.isEmpty() -> nastup()
                aktualni.last().line.speakerKey == l.speakerKey -> SbDialogy.MEZERA_STEJNY_S
                else -> SbDialogy.MEZERA_STRIDANI_S
            }
            if (naMrizku(start + d + dozvuk(posledni)) > limit(useky.size) && aktualni.isNotEmpty()) {
                useky += Usek(naMrizku(t + dozvuk(false)), aktualni)
                aktualni = mutableListOf()
                start = nastup()
            }
            aktualni += Replika(l, mluvci, zaokrouhli(start), d)
            t = start + d
        }
        if (aktualni.isNotEmpty()) useky += Usek(naMrizku(t + dozvuk(true)), aktualni)
        return useky
    }

    private fun dozvuk(konecFilmu: Boolean) =
        if (konecFilmu) SbDialogy.DOZVUK_FILM_S + SbFilmPlan.REZERVA_KONCE_S else SbDialogy.DOZVUK_USEK_S

    fun naMrizku(sekundy: Double): Double {
        val bloky = Math.ceil((sekundy * 24.0 - 5.0) / 17.0 - 1e-9).toInt().coerceAtLeast(0)
        return Math.ceil((bloky * 17 + 5) / 24.0 * 1000.0) / 1000.0
    }

    fun delka(s: TalkScene): Double? = plan(s).takeIf { it.isNotEmpty() }?.sumOf { it.sekundy }

    fun kontrola(s: TalkScene): String? {
        if (s.viditelne.isEmpty()) return t("Přidej první postavě fotku.")
        val written = s.written
        if (written.isEmpty()) return t("Napiš aspoň jednu repliku.")
        written.firstOrNull { s.speakerOf(it)?.maPodobu != true }?.let {
            return t("Repliku říká postava bez fotky – doplň jí fotku.")
        }

        written.firstOrNull { s.speakerOf(it)?.voice == null && !(s.hlasPlati(it) && it.spokenVoice == VLASTNI_ZVUK) }?.let {
            return t("Postava, která mluví, potřebuje vybraný hlas.")
        }
        written.firstOrNull { !s.hlasPlati(it) }?.let {
            return if (it.audio == null) t("Nech repliky namluvit.")
            else t("Replika se změnila – nech ji namluvit znovu.")
        }
        return problem(s)
    }

    fun problem(s: TalkScene): String? {
        repliky(s).firstOrNull { it.audioSeconds > MAX_REPLIKA_S }?.let {

            val text = it.text.trim()
            return t("Replika „%s“ trvá %.1f s – nejvýš %.1f s jde do jednoho kusu. Rozděl ji na dvě, druhou dej stejné postavě – naváže plynule.")
                .format(if (text.length > 30) text.take(30).trimEnd() + "…" else text, it.audioSeconds, MAX_REPLIKA_S)
        }
        if (s.written.isNotEmpty() && plan(s).isEmpty()) return t("Nahrávky replik nejdou změřit – nech je namluvit znovu.")
        if (plan(s).size > MAX_USEKU) return t("Dialog je moc dlouhý – vejde se nejvýš %d úseků (asi dvě minuty).").format(MAX_USEKU)
        return null
    }

    private fun popisy(s: TalkScene): List<String> =
        (s.viditelne.map { it.look } + s.sceneNote).map { it.trim() }.filter { it.isNotEmpty() }

    fun kPrekladu(s: TalkScene): List<String> =
        popisy(s).filter { it !in s.preklady && SbFilmPrepis.jazykReplik(listOf(it)) != "English" }.distinct()

    fun anglicky(s: TalkScene, text: String): String = s.preklady[text.trim()]?.takeIf { it.isNotBlank() } ?: text.trim()

    fun jmeno(s: TalkScene, sp: Speaker): String =
        sp.refmod?.stitek?.trim()?.takeIf { it.isNotEmpty() } ?: "Speaker ${s.viditelne.indexOf(sp) + 1}"

    private fun cislo(s: TalkScene, sp: Speaker) = s.viditelne.indexOf(sp) + 1

    fun obrazky(s: TalkScene): List<File> = s.withImage.mapNotNull { it.image } + listOfNotNull(s.prostredi)

    fun znacky(s: TalkScene): Map<Int, String> {
        val out = HashMap<Int, String>()
        s.withImage.forEachIndexed { i, sp -> out[sp.key] = "<Picture ${i + 1}>" }
        var obrazek = obrazky(s).size
        var video = 0
        s.sRefModem.forEach { sp ->
            out[sp.key] = if (sp.refmod!!.jeVideo) "<Video ${++video}>" else "<Picture ${++obrazek}>"
        }
        return out
    }

    fun znackaProstredi(s: TalkScene): String? = s.prostredi?.let { "<Picture ${s.withImage.size + 1}>" }

    fun refMody(s: TalkScene): Map<Int, RefModPostava> =
        s.sRefModem.mapNotNull { it.refmod }.withIndex().associate { (i, r) -> i to r }

    private fun emoceSlovem(podani: String): String? =
        cz.promptlab.h3video.higgs.HiggsEmoce.zPodani(podani).emoce?.replace('_', ' ')

    fun kameraVeta(kamera: TalkKamera, k: Int, kdo: String, jeden: Boolean): String = when {
        kamera == TalkKamera.STATICKA -> "The camera stays with $kdo in one steady, continuous shot."
        k > 0 -> H3Kamera.DRZI_KONEC
        kamera == TalkKamera.NAJETI -> H3Kamera.najeti(kdo, if (jeden) "a close-up of $kdo" else "a closer two-shot of $kdo")
        else -> H3Kamera.odjezd(kdo, "a medium wide shot that shows more of the place around $kdo")
    }

    fun zadani(s: TalkScene, useky: List<Usek>, k: Int): String {
        val usek = useky[k]
        val znacky = znacky(s)
        val prostredi = znackaProstredi(s)
        val nProstredi = s.viditelne.size + 1
        val jazyk = SbFilmPrepis.jazykReplik(repliky(s).map { it.text }) ?: "Czech"

        val vZaberu = s.viditelne
        fun subj(sp: Speaker) = "<Subject ${cislo(s, sp)}>"
        fun kdo() = vZaberu.joinToString(" and ") { subj(it) }

        val definice = buildString {
            vZaberu.forEach { sp ->
                val popis = anglicky(s, sp.look).ifBlank { "the person" }
                val z = znacky.getValue(sp.key)
                if (sp.refmod != null) appendLine("${subj(sp)} is $popis; the face and hair come from $z.")
                else appendLine("${subj(sp)} is $popis from $z.")
            }
            prostredi?.let { appendLine("<Subject $nProstredi> is the place in $it, where the whole scene takes place.") }
        }.trimEnd()

        val misto = if (prostredi != null) " inside <Subject $nProstredi>" else ""
        val shrnuti = buildString {
            append("[reference generation] ")
            if (k == 0) append("One continuous live-action shot$misto: ")
            else append("The same continuous live-action shot$misto goes on from the previous moment: ")
            append(if (vZaberu.size == 1) "${kdo()} talks directly into the camera." else "${kdo()} talk with each other.")
        }

        val retence = buildString {
            vZaberu.forEach { sp ->
                val z = znacky.getValue(sp.key)
                append("${subj(sp)}: fully_preserved - ")

                append(when {
                    sp.refmod == null -> "the face, hair and clothing stay identical for the whole video."
                    sp.look.isNotBlank() -> "the face and hair stay identical; the clothing follows the description."
                    else -> "the face and hair stay identical for the whole video."
                })
                if (prostredi != null) append(" ${subj(sp)} is always shown inside <Subject $nProstredi>, with its walls and furniture behind.")
                appendLine()
            }
            prostredi?.let { appendLine("<Subject $nProstredi>: fully_preserved - the place, its furniture and its light are retained.") }
        }.trimEnd()

        val dej = StringBuilder()
        dej.append("The video has a realistic, cinematic look with natural light and skin tones. ")

        dej.append(kameraVeta(s.kamera, k, kdo(), vZaberu.size == 1)).append('\n')
        if (k == 0) {
            dej.append("[Shot 1] A medium close-up shows ${kdo()}$misto")
            dej.append(if (vZaberu.size == 1) ", looking into the camera." else ", turned to each other.")
        } else if (s.kamera == TalkKamera.STATICKA) {
            dej.append("[Shot 1] The same medium close-up continues in the same place, with ${kdo()} in the same positions as a moment ago.")
        } else {
            dej.append("[Shot 1] The same shot continues in the same place, with ${kdo()} in the same positions as a moment ago.")
        }

        anglicky(s, s.sceneNote).takeIf { it.isNotEmpty() }?.let { dej.append(' ').append(it.trimEnd('.')).append('.') }
        val predchozi = if (k > 0) useky[k - 1].repliky.lastOrNull()?.mluvci?.key else null
        var emocePred: String? = null
        usek.repliky.forEachIndexed { j, r ->
            val pred = if (j > 0) usek.repliky[j - 1].mluvci.key else predchozi
            val sloveso = when {
                pred == null -> "says"
                pred == r.mluvci.key -> "goes on and says"
                else -> "answers right away and says"
            }

            val emoce = emoceSlovem(r.line.podani)?.takeIf { j == 0 || it != emocePred }
            emocePred = emoceSlovem(r.line.podani)
            dej.append(' ')
            if (emoce != null) dej.append("Showing ").append(emoce).append(", ").append(subj(r.mluvci))
            else dej.append(if (j == 0 && k == 0) "" else "Then ").append(subj(r.mluvci))
            dej.append(" (S${cislo(s, r.mluvci)}) ").append(sloveso)
                .append(" <d>[").append(jazyk).append("] ").append(r.line.text.trim()).append("</d>")
        }
        val posledni = usek.repliky.last().mluvci
        if (k == useky.lastIndex) dej.append(" After the last word ${subj(posledni)} stops talking and holds still, lips closed, until the end.")
        else dej.append(" ${subj(posledni)} takes a short breath with lips closed and keeps the same position.")
        dej.append(' ').append(SbZadaniH3.JEDEN_ZABER_VETA_KLID)

        val zvuk = "Clear speech with the natural room tone of the place" + (if (prostredi != null) " in <Subject $nProstredi>." else ".")

        return buildString {
            append("subject_definitions:\n").append(definice).append("\n\n")
            append("summary:\n").append(shrnuti).append("\n\n")
            append("retention_analysis:\n").append(retence).append("\n\n")
            append("detailed_description:\n").append(dej.toString().trim()).append("\n\n")
            append("overall_soundscape:\n").append(zvuk).append("\n\n")
            append("non_diegetic_music:\nN/A")
        }
    }

    fun idMluvcich(s: TalkScene): Map<String, String> =
        s.viditelne.associate { jmeno(s, it) to "S${cislo(s, it)}" }

    fun stopy(s: TalkScene, useky: List<Usek>): List<SbDialogy.Stopa> = useky.mapIndexed { k, u ->
        val predpona = cz.promptlab.h3video.comfy.SbFilmBuilder.skrytaPredponaS(k)
        SbDialogy.Stopa(
            usek = k,
            mluvci = u.repliky.map { jmeno(s, it.mluvci) }.distinct(),
            cislo = k + 1,
            delkaUsekuS = u.sekundy,
            umisteni = u.repliky.map { r ->
                SbDialogy.Umisteni(
                    soubor = r.line.audio!!, startS = zaokrouhli(predpona + r.startS), delkaS = r.delkaS,
                    text = r.line.text.trim(), kdo = jmeno(s, r.mluvci),
                )
            },
            predponaS = predpona,
        )
    }

    data class Beh(

        val scena: SbFilmScene,
        val useky: List<SbUsek>,
        val zadani: List<String>,
        val stopy: List<SbDialogy.Stopa>,
        val idMluvcich: Map<String, String>,
        val obrazky: List<File>,
        val refMody: Map<Int, RefModPostava>,

        val scenar: ScenarFilm.Uprava? = null,
    ) {
        val sekundy: Double get() = useky.sumOf { it.sekundy }
    }

    fun pomer(a: Aspect): LongMmPomer = when {
        a.w > a.h -> LongMmPomer.NASIRKU
        a.w < a.h -> LongMmPomer.NAVYSKU
        else -> LongMmPomer.CTVEREC
    }

    fun beh(s: TalkScene, p: GenParams): Beh {
        val plan = plan(s)
        val scena = SbFilmScene(
            zdroj = SbZdroj.DEJ,
            nazev = Mode.TALK.title,
            pomer = pomer(p.aspect),
            megapixely = p.megapixels,
            model = if (p.turboLoraOn) SbModel.TURBO else SbModel.KVALITA,
            krokyKvalita = p.steps,
            detaily = p.detaily,
            detailySila = p.detailySila,
            vernostReferenci = if (p.refImageSize == "max") SbFilmScene.REF_MAX else SbFilmScene.REF_VYVAZENE,

            lory = SbLory.zNastaveni(p.extraLoras),
        )
        return Beh(
            scena = scena,
            useky = plan.mapIndexed { k, u -> SbUsek(listOf(SbPanel(cislo = k + 1, popis = "", sekundy = u.sekundy))) },
            zadani = plan.indices.map { SbLory.sTriggery(zadani(s, plan, it), scena.lory) },
            stopy = stopy(s, plan),
            idMluvcich = idMluvcich(s),
            obrazky = obrazky(s),
            refMody = refMody(s),
        )
    }

    fun doGrafu(wf: org.json.JSONObject, beh: Beh, nazvyNahravek: Map<File, String>): org.json.JSONObject {
        val b = cz.promptlab.h3video.comfy.SbFilmBuilder
        val useky = wf.keys().asSequence().toList()
            .filter { wf.optJSONObject(it)?.optString("class_type") == "MiniMaxH3EasySegmentStep_SatoDive" }
            .sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
        require(useky.size == beh.zadani.size) { "úseky a zadání nesedí" }
        useky.forEachIndexed { k, id -> wf.getJSONObject(id).getJSONObject("inputs").put("prompt_override", beh.zadani[k]) }
        if (beh.refMody.isNotEmpty()) {
            wf.put(b.N_REFMODY, org.json.JSONObject().put("class_type", "MiniMaxH3RefModStack")
                .put("inputs", org.json.JSONObject().put("stack_state", SbRefModFilm.stackState(beh.refMody)))
                .put("_meta", org.json.JSONObject().put("title", "Postavy z počítače")))
            wf.getJSONObject(b.N_KONTEXT).getJSONObject("inputs").put("refmods", org.json.JSONArray().put(b.N_REFMODY).put(0))
        }
        SbDialogy.doplnGraf(wf, beh.stopy, nazvyNahravek, b.N_KONTEXT, b.N_MEDIA, zamcena = false, idMluvcich = beh.idMluvcich)
        useky.forEach { id ->
            val v = wf.getJSONObject(id).getJSONObject("inputs")
            v.put("prompt_override", bezStrihu(v.getString("prompt_override")))
        }
        return wf
    }

    private val D_BLOK = Regex("""<d>.*?</d>""", RegexOption.DOT_MATCHES_ALL)
    private val KONEC_ZABERU = Regex("""(?i)\s*\b(?:until|till)\s+(?:the\s+)?(?:end of (?:the|this) shot|shot ends|cut)\b""")
    private val CAS = Regex("""(?i)\b(?:at|from)\s+\d{1,2}:\d{2}(?:\.\d{1,3})?,?\s*""")
    private val STRIH = Regex("""(?i)\b(?:after|before|right after|across)\s+the\s+cut\b""")

    fun bezStrihu(text: String): String {
        fun cisti(kus: String) = kus
            .replace(KONEC_ZABERU, " until the end")
            .replace(CAS, "")
            .replace(STRIH, "from the previous moment")
        val sb = StringBuilder()
        var od = 0
        D_BLOK.findAll(text).forEach { m ->
            sb.append(cisti(text.substring(od, m.range.first))).append(m.value)
            od = m.range.last + 1
        }
        sb.append(cisti(text.substring(od)))
        return sb.toString()
    }

    fun maStrih(text: String): Boolean {
        val bez = D_BLOK.replace(text, "")
        return KONEC_ZABERU.containsMatchIn(bez) || CAS.containsMatchIn(bez) || STRIH.containsMatchIn(bez) ||
            Regex("""(?i)\bcuts? to\b|\[Shot [2-9]]""").containsMatchIn(bez)
    }
}
