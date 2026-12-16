package cz.promptlab.h3video.data

import cz.promptlab.h3video.util.Immutable
import cz.promptlab.h3video.util.Nahled
import java.io.File

enum class AioMode(
    val kod: String,
    private val nazevCs: String,
    private val popisCs: String,
    val sablona: String,
) {
    TEXT("t2v", "Z textu", "Jen z popisu, nic se nepřikládá", "t2v.json"),
    IMAGE("i2v", "Z obrázku", "Rozhýbe fotku, volitelně i k poslednímu snímku", "i2v.json"),
    REFERENCE("r2v", "Reference", "Drží podobu podle fotek a videí", "r2v.json"),
    KEYFRAMES("keyframes", "Klíčové snímky", "Obrázky připnuté na konkrétní snímky", "keyframes.json"),
    EXTEND("extend", "Prodloužit", "Naváže na konec hotového videa", "video_extend.json"),
    UPSCALE("upscale", "Zvětšit", "Zvětší hotové video, negeneruje nic nového", "upscale.json"),

    CHARSHEET("charsheet", "List postavy", "Z fotek složí otočný list postavy", "charsheet.json"),

    MASK("mask", "Přemalovat ve videu", "Vymění sledovaný kus záběru, zbytek nechá", "mask.json");

    val nazev: String get() = t(nazevCs)
    val popis: String get() = t(popisCs)

    val needsPrompt: Boolean get() = this != UPSCALE && this != CHARSHEET

    val usesRefWeights: Boolean get() = this == REFERENCE || this == CHARSHEET

    val fixedSize: Boolean get() = this == MASK

    companion object {

        val VKARTE: List<AioMode> = listOf(TEXT, IMAGE, REFERENCE, KEYFRAMES, EXTEND, CHARSHEET)
    }
}

enum class RoleReference(private val titleCs: String, val otazka: String?, val veta: String?) {

    POSTAVA("Postava", BezPredmetuZFotky.OTAZKA_VZHLED, null),
    TVAR("Jen tvář", cz.promptlab.h3video.comfy.H3RefWriteBuilder.OTAZKA_TVAR,
        "gives only the face of a person: keep that face, take hair, body and clothing from the description."),
    REKVIZITA("Rekvizita",
        "Describe only the main object in the photo so it can be recognised again: what it is, its shape, material, " +
            "colours, size and distinctive details. Leave out people and the background. Answer in two sentences.",
        "shows an object (prop) that appears in the video; keep its look exactly."),
    PROSTREDI("Prostředí",
        "Describe only the place in the photo: the type of location, its layout, main objects, materials, colours " +
            "and lighting. Leave out any people. Answer in two or three sentences.",
        "is the location of the video; the scene takes place there. It is not a person.");

    val title: String get() = t(titleCs)
}

fun aioOdeberReferenci(s: AioScene, key: Int): AioScene {
    val poradi = s.refsWithImage.indexOfFirst { it.key == key }
    val prompt = if (poradi < 0) s.prompt else Regex("""\s?<Picture\s*(\d+)>""").replace(s.prompt) { m ->
        val n = m.groupValues[1].toInt()
        val mezera = if (m.value.startsWith("<")) "" else m.value.takeWhile { it.isWhitespace() }
        when {
            n == poradi + 1 -> ""
            n > poradi + 1 -> "$mezera<Picture ${n - 1}>"
            else -> m.value
        }
    }
    val left = s.refs.filterNot { it.key == key }
    return s.copy(
        refs = left.ifEmpty { listOf(AioSlot(key = 1)) },
        prompt = prompt,
        roleRef = s.roleRef - key,
        hlasyRef = s.hlasyRef - key,
    )
}

fun aioRolePodlePoradi(s: AioScene): List<RoleReference> =
    s.refsWithImage.map { s.roleRef[it.key] ?: RoleReference.POSTAVA }

fun aioRoleOtazky(s: AioScene): Map<Int, String> =
    aioRolePodlePoradi(s).withIndex().mapNotNull { (i, r) -> r.otazka?.let { i to it } }.toMap()

fun aioRoleVety(s: AioScene): String =
    aioRolePodlePoradi(s).withIndex().mapNotNull { (i, r) -> r.veta?.let { "<Picture ${i + 1}> $it" } }.joinToString(" ")

enum class Upscaler(
    val kod: String,
    private val nazevCs: String,
    private val popisCs: String,
    val sablona: String,
) {
    SEEDVR2("seedvr2", "SeedVR2", "Kvalitnější, ale pomalé – dopočítává detaily", "upscale.json"),
    RTX("rtx", "RTX Video SR", "Rychlé, jede na grafice NVIDIA", "upscale_rtx.json"),

    RECAVSR("recavsr", "ReCaVSR", "Ostré a rychlé, drží tváře – Full HD na 4K", "");

    val vlastniGraf: Boolean get() = sablona.isEmpty()

    val nazev: String get() = t(nazevCs)
    val popis: String get() = t(popisCs)
}

@Immutable
data class AioSlot(
    val key: Int,
    val image: File? = null,
    val thumb: Nahled? = null,

    val position: Int = 1,
)

@Immutable
data class AioScene(
    val mode: AioMode = AioMode.TEXT,
    val prompt: String = "",
    val seconds: Float = 5f,

    val first: AioSlot = AioSlot(key = 1),
    val last: AioSlot = AioSlot(key = 2),
    val useLastFrame: Boolean = false,

    val refs: List<AioSlot> = listOf(AioSlot(key = 1)),

    val refVideo: File? = null,
    val refVideoAudio: Boolean = false,

    val zvukZeZdroje: Boolean = false,

    val platno: Pair<Int, Int>? = null,

    val refVideoOd: Float = 0f,
    val refVideoSekund: Float = 0f,

    val keys: List<AioSlot> = listOf(AioSlot(key = 1, position = 1)),

    val sourceVideo: File? = null,
    val upscaler: Upscaler = Upscaler.SEEDVR2,

    val upscaleResolution: Int = 1080,

    val upscaleMultiplier: Int = 2,

    val sheetPanels: Int = 6,

    val sheetPhotoreal: Boolean = false,

    val maskTarget: String = "",

    val maskObjects: Int = 1,

    val kotva: Boolean = true,

    val zacitFotkou: Boolean = false,

    val roleRef: Map<Int, RoleReference> = emptyMap(),

    val dialogHiggs: Boolean = false,

    val hlasyRef: Map<Int, VoiceSource> = emptyMap(),

    val repliky: List<Line> = listOf(Line(key = 1, speakerKey = 1)),
) {

    val dialog: TalkScene
        get() = TalkScene(
            speakers = refsWithImage.map { Speaker(key = it.key, image = it.image, voice = hlasyRef[it.key]) },
            lines = repliky,
        )

    val sDialogem: Boolean get() = mode == AioMode.REFERENCE && dialogHiggs && refsWithImage.isNotEmpty()

    val uploadAudios: List<File>
        get() = if (sDialogem) dialog.voiced.mapNotNull { it.audio } else emptyList()

    val canAddReplika: Boolean get() = repliky.size < MAX_LINES

    val kotvaUcinna: Boolean get() = kotva && (refVideo != null || zacitFotkou)

    val sablona: String
        get() = when {
            mode == AioMode.UPSCALE -> upscaler.sablona
            mode == AioMode.CHARSHEET && sheetPanels == 4 -> "charsheet4.json"
            else -> mode.sablona
        }

    val refsWithImage: List<AioSlot> get() = refs.filter { it.image != null }
    val keysWithImage: List<AioSlot> get() = keys.filter { it.image != null }

    val canAddRef: Boolean get() = refs.size < MAX_REFS
    val canAddKey: Boolean get() = keys.size < MAX_KEYS

    val frames: Int get() = framesForSeconds(seconds)

    val uploadImages: List<File>
        get() = when (mode) {
            AioMode.TEXT, AioMode.EXTEND, AioMode.UPSCALE -> emptyList()
            AioMode.IMAGE -> listOfNotNull(first.image, last.image.takeIf { useLastFrame })
            AioMode.REFERENCE, AioMode.CHARSHEET, AioMode.MASK ->
                refsWithImage.mapNotNull { it.image }
            AioMode.KEYFRAMES -> keysWithImage.mapNotNull { it.image }
        }

    val uploadVideo: File?
        get() = when (mode) {
            AioMode.REFERENCE -> refVideo
            AioMode.EXTEND, AioMode.UPSCALE, AioMode.MASK -> sourceVideo
            else -> null
        }

    companion object {
        const val MAX_REFS = 6
        const val MAX_KEYS = 6

        const val MAX_EXTEND_SECONDS = 28f
    }
}

fun vstupUrcujePomer(druh: String, scene: AioScene): Boolean {

    if (!ovladaProKartu(Mode.ALLINONE, scene.mode).rozliseni) return false
    return when (druh) {
        "first", "key" -> true
        "refvideo" -> true
        "source" -> scene.mode == AioMode.EXTEND

        "ref" -> scene.refVideo == null && scene.kotvaUcinna &&
            scene.refs.count { it.image != null } == 1
        else -> false
    }
}

fun aioPromptSDialogem(s: AioScene): String {

    val vlastni = s.prompt.trim()
    val vety = if (s.mode == AioMode.REFERENCE) aioRoleVety(s) else ""
    val prompt = if (vety.isEmpty() || vlastni.contains("subject_definitions:")) vlastni else "$vlastni\n\n$vety"
    if (!s.sDialogem) return prompt
    val d = s.dialog
    val voiced = d.voiced
    if (voiced.isEmpty()) return prompt
    val obrazek = s.refsWithImage.withIndex().associate { (i, r) -> r.key to i + 1 }
    val audio = voiced.withIndex().associate { (i, l) -> l.key to i + 1 }
    val jazyk = SbFilmPrepis.jazykReplik(voiced.map { it.text }) ?: "Czech"

    if (prompt.contains("detailed_description:")) return aioDialogDoPoli(prompt, voiced, obrazek, audio, jazyk)
    return buildString {
        append(prompt).append("\n\n")
        voiced.map { it.speakerKey }.distinct().forEach { k ->
            val n = obrazek[k] ?: return@forEach
            val zvuky = voiced.filter { it.speakerKey == k }.joinToString(", ") { "<Audio ${audio.getValue(it.key)}>" }
            append("The person from <Picture $n> speaks in the voice timbre of $zvuky.\n")
        }
        append("Dialogue, in this order:\n")
        var at = 0f
        voiced.forEach { l ->
            val n = obrazek[l.speakerKey] ?: return@forEach
            append("At ${aioCas(at)}, the person from <Picture $n> says, heard in <Audio ${audio.getValue(l.key)}>: ")
            append("<d>[$jazyk] ${l.text.trim()}</d>\n")
            at += l.audioSeconds + 0.6f
        }
        append("Nobody speaks except these lines: no additional, improvised or background dialogue. ")
        append("After the last line the characters stop talking until the end of the video.")
    }
}

private val D_REPLIKA = Regex("""<d>\s*(?:\[[^\]]*]\s*)?(.*?)</d>""", RegexOption.DOT_MATCHES_ALL)

private fun normRepliky(t: String) = t.lowercase().replace(Regex("""[^\p{L}\p{N}]"""), "")

private fun aioDialogDoPoli(
    prompt: String, voiced: List<Line>, obrazek: Map<Int, Int>, audio: Map<Int, Int>, jazyk: String,
): String {
    var text = prompt
    val chybi = mutableListOf<Line>()
    voiced.forEach { l ->
        val a = audio.getValue(l.key)
        val zacatek = text.indexOf("detailed_description:").coerceAtLeast(0)
        val m = D_REPLIKA.findAll(text).firstOrNull { d ->
            d.range.first >= zacatek && normRepliky(d.groupValues[1]) == normRepliky(l.text) &&

                !text.substring(0, d.range.first).endsWith(", ") || !text.substring(0, d.range.first).trimEnd(' ', ',').endsWith(">")
        }
        if (m == null) { chybi += l; return@forEach }
        val pred = text.substring(0, m.range.first).trimEnd()
        val oddelovac = if (pred.endsWith(":") || pred.isEmpty()) " " else ", "
        text = pred + oddelovac + aioHlasZ(a) + text.substring(m.range.first)
    }

    if (chybi.isNotEmpty()) text = vlozPredPole(text, "overall_soundscape:", chybi.joinToString("\n") { l ->
        "The person from <Picture ${obrazek[l.speakerKey]}> says, ${aioHlasZ(audio.getValue(l.key))}<d>[$jazyk] ${l.text.trim()}</d>"
    })
    val definice = voiced.joinToString("\n") { l ->
        "<Audio ${audio.getValue(l.key)}> is the voice-timbre reference for the person from <Picture ${obrazek[l.speakerKey]}>."
    }
    text = vlozPredPole(text, "summary:", definice)
    text = text.replaceFirst("[reference generation]", "[reference generation + audio reference]")
    val retence = voiced.joinToString("\n") { l ->
        "<Audio ${audio.getValue(l.key)}>: reference - guides the voice timbre and delivery of the person from " +
            "<Picture ${obrazek[l.speakerKey]}> without copying the original recording."
    }
    return vlozPredPole(text, "detailed_description:", retence)
}

private fun vlozPredPole(text: String, pole: String, radky: String): String {
    val i = Regex("""(?m)^\s*${Regex.escape(pole)}""").find(text)?.range?.first
        ?: return text.trimEnd() + "\n" + radky + "\n"
    return text.substring(0, i).trimEnd() + "\n" + radky + "\n\n" + text.substring(i).trimStart('\n')
}

fun aioDialogDoZadani(s: AioScene): String {
    if (!s.sDialogem) return ""
    val obrazek = s.refsWithImage.withIndex().associate { (i, r) -> r.key to i + 1 }
    val psane = s.repliky.filter { it.text.isNotBlank() && obrazek.containsKey(it.speakerKey) }
    if (psane.isEmpty()) return ""
    val kdo = psane.map { it.speakerKey }.distinct().joinToString(" ") { k -> "Person ${obrazek[k]} is the person from <Picture ${obrazek[k]}>." }
    return "\n\n$kdo\n" + psane.joinToString("\n") { "Person ${obrazek[it.speakerKey]}: ${it.text.trim()}" }
}

private fun aioHlasZ(a: Int) = "in the voice timbre of <Audio $a>, "

private fun aioCas(s: Float): String {
    val c = s.coerceAtLeast(0f)
    return "%02d:%06.3f".format(java.util.Locale.US, (c / 60).toInt(), c - (c / 60).toInt() * 60)
}

fun aioDialogProblem(s: AioScene): String? {
    if (!s.sDialogem) return null
    val d = s.dialog
    val psane = d.written
    if (psane.isEmpty()) return t("Napiš aspoň jednu repliku, nebo přepni zvuk na MiniMax.")
    psane.firstOrNull { d.speakerOf(it) == null }?.let { return t("Vyber, která reference repliku říká.") }
    psane.firstOrNull { d.speakerOf(it)?.voice == null }?.let { l ->
        val n = s.refsWithImage.indexOfFirst { it.key == l.speakerKey } + 1
        return t("Vyber hlas pro referenci %d.").format(n)
    }
    if (psane.any { !d.hlasPlati(it) }) return t("Namluv repliky.")
    return null
}

fun aioProblem(s: AioScene): String? {
    if (s.mode.needsPrompt && s.prompt.isBlank()) {
        return if (s.mode == AioMode.EXTEND) t("Napiš, co se má dít v prodloužení.")
        else t("Napiš, co se má ve videu dít.")
    }
    return when (s.mode) {
        AioMode.TEXT -> null
        AioMode.IMAGE -> when {
            s.first.image == null && !(s.useLastFrame && s.last.image != null) ->
                t("Vyber snímek, ze kterého se má vyjít.")
            s.useLastFrame && s.last.image == null ->
                t("Vyber poslední snímek, nebo ho vypni.")
            else -> null
        }
        AioMode.REFERENCE -> when {
            s.refsWithImage.isEmpty() && s.refVideo == null ->
                t("Přidej aspoň jednu referenci – obrázek nebo video.")
            else -> aioDialogProblem(s)
        }
        AioMode.KEYFRAMES -> when {
            s.keysWithImage.isEmpty() -> t("Přidej aspoň jeden klíčový snímek.")
            s.keysWithImage.any { it.position > s.frames } ->
                t("Klíčový snímek je za koncem videa – zkrať pozici, nebo prodluž video.")
            else -> null
        }
        AioMode.EXTEND ->
            if (s.sourceVideo == null) t("Vyber video, které se má prodloužit.") else null
        AioMode.UPSCALE ->
            if (s.sourceVideo == null) t("Vyber video, které se má zvětšit.") else null
        AioMode.CHARSHEET ->
            if (s.refsWithImage.isEmpty())
                t("Přidej aspoň jednu fotku postavy, ze které má list vzniknout.") else null

        AioMode.MASK -> when {
            s.sourceVideo == null -> t("Vyber video, ve kterém se má přemalovávat.")
            s.maskTarget.isBlank() -> t("Napiš, co se má ve videu sledovat — třeba „head\".")
            else -> null
        }
    }
}

fun aioHints(s: AioScene, p: GenParams): List<String> {
    val out = mutableListOf<String>()
    if (s.mode == AioMode.MASK) {
        if (s.refsWithImage.isEmpty()) {
        }
    }
    if (s.mode == AioMode.UPSCALE) {
        if (s.upscaler == Upscaler.SEEDVR2) {
        }
    }
    if (s.mode == AioMode.EXTEND) {
        val (_, cil, nove) = planExtend(s.seconds)
        out += t(
            "Vygeneruje se %d snímků, z toho %d navazuje na konec zdrojového " +
                "videa a nových je %d (%.1f s)."
        ).format(cil, cil - nove, nove, nove / 24f)
        if (s.seconds > AioScene.MAX_EXTEND_SECONDS) {
            out += t("Delší prodloužení než %d s uzel neumí – zbytek se ustřihne.")
                .format(AioScene.MAX_EXTEND_SECONDS.toInt())
        }
    }

    if (s.mode == AioMode.REFERENCE && p.turboLoraOn) {
    }
    if (!s.mode.usesRefWeights && p.profile.bezReferenci) {
    }
    if (s.mode == AioMode.REFERENCE && p.refImageSize != "max") {
    }
    if (s.mode == AioMode.REFERENCE && s.refsWithImage.isNotEmpty() && s.refVideo != null) {
    }
    if (s.mode == AioMode.KEYFRAMES) {
        val mimo = s.keysWithImage.filter { it.position !in 1..s.frames }
        if (mimo.isEmpty() && s.keysWithImage.size == 1) {
        }
    }
    if (s.mode == AioMode.CHARSHEET) {
    }
    return out
}

fun planExtend(seconds: Number, fps: Int = 24): Triple<Int, Int, Int> {
    val wantNew = maxOf(1, Math.round(seconds.toDouble() * fps).toInt())
    val maxTarget = 736
    val maxBlocks = maxOf(1, (maxTarget - 39) / 17)
    val blocks = maxOf(1, minOf(Math.round(wantNew / 17.0).toInt(), maxBlocks))
    val newFrames = blocks * 17
    return Triple(39, 39 + newFrames, newFrames)
}
