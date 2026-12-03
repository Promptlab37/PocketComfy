package cz.promptlab.h3video.data

enum class Mode(
    private val titleCs: String,
    private val shortCs: String,
    private val detailCs: String,
) {

    PROJEKT(
        titleCs = "Projekt",
        shortCs = "Projekt",
        detailCs = "Záběry v pořadí, jejich popisy a hotové výsledky na jednom místě"
    ),

    ALLINONE(
        titleCs = "All in One",
        shortCs = "All in One",
        detailCs = "Z textu, obrázků i referencí, klíčové snímky a prodloužení"
    ),

    TALK(
        titleCs = "Dialogy",
        shortCs = "Dialogy",
        detailCs = "Postavy z fotek řeknou, co napíšeš"
    ),

    LONG(
        titleCs = "Dlouhé video",
        shortCs = "Dlouhé",
        detailCs = "Až šest navazujících úseků najednou, každý s vlastním zadáním"
    ),

    THREESTEP(
        titleCs = "Rychlé video",
        shortCs = "Rychlé video",
        detailCs = "Rychlé video z textu — tři kroky, zvětšení v latentu, dva kroky navrch"
    ),

    IMAGE(
        titleCs = "Obrázek",
        shortCs = "Obrázek",
        detailCs = "Nová fotka z textu"
    ),

    H3IMAGE(
        titleCs = "H3 Image",
        shortCs = "H3 Image",
        detailCs = "Obrázek z textu, úprava podle fotek nebo storyboard"
    ),

    SBLIST(
        titleCs = "Storyboard",

        shortCs = "Storyboard 3×3",
        detailCs = "Z děje devět záběrů jako jeden storyboard"
    ),

    EDIT(
        titleCs = "Úprava obrázku",
        shortCs = "Úprava",
        detailCs = "Změní hotovou fotku podle popisu, tvář zůstane"
    ),

    ANGLE(
        titleCs = "Úhel kamery",
        shortCs = "Úhel",
        detailCs = "Tentýž objekt z jiné strany — 96 pevných póz, bez psaní"
    ),

    RESTORE(
        titleCs = "Oprava fotky",
        shortCs = "Oprava",
        detailCs = "Stará či poškozená fotka jako nová, i barevně"
    ),

    FACESWAP(
        titleCs = "Výměna tváře",
        shortCs = "Tvář",
        detailCs = "Začmáráš obličej, vybereš novou tvář, hotovo"
    ),

    INPAINT(
        titleCs = "Domalovat",
        shortCs = "Domalovat",
        detailCs = "Začmáráš místo, napíšeš co tam má být, přepíše se jen ono"
    ),

    MODEL3D(
        titleCs = "3D model",
        shortCs = "3D",
        detailCs = "TRELLIS.2 — z fotky předmětu model se sítí a texturami"
    ),

    UPSCALE(
        titleCs = "Zvětšit fotku",
        shortCs = "Zvětšit fotku",
        detailCs = "SeedVR2 gigapixel — fotka ve velkém rozlišení"
    ),

    MUSIC(
        titleCs = "Hudba",
        shortCs = "Hudba",
        detailCs = "YuE2 — celá píseň z textu"
    ),

    LTXAUDIO(
        titleCs = "LTX 2.5",
        shortCs = "LTX",
        detailCs = "Video ze zadání, z fotky nebo na hotový zvuk — s nativním zvukem"
    ),

    DANCE(
        titleCs = "Dance",
        shortCs = "Dance",
        detailCs = "Z fotky a hudby video, kde ten člověk tančí do rytmu"
    ),

    ANIMATE(
        titleCs = "Wan Animate",
        shortCs = "Animate",
        detailCs = "Postava z fotky zopakuje pohyb z videa"
    ),

    LONGMM(
        titleCs = "Long MiniMax",
        shortCs = "Long MM",
        detailCs = "Záběr po záběru na jednu scénu, navazuje se přes latent"
    ),

    SBFILM(
        titleCs = "Film ze storyboardu",
        shortCs = "Storyboard",
        detailCs = "Ze storyboardu jedno video, délka podle panelů"
    ),

    SCENAR(
        titleCs = "Obrázkový scénář",
        shortCs = "Scénář",
        detailCs = "Scény z obrázků nebo textu za sebou, s postavami a replikami"
    ),

    PREVIS(
        titleCs = "Režie scény",
        shortCs = "Režie scény",
        detailCs = "Rozestav postavy a kameru, video se natočí podle nich"
    ),

    POHYB(
        titleCs = "Pohyb postavy",
        shortCs = "Pohyb postavy",
        detailCs = "Postava z fotky tančí do hudby nebo zopakuje pohyb z videa"
    ),

    UPRAVA_VIDEA(
        titleCs = "Upravit video",
        shortCs = "Upravit video",
        detailCs = "Změní obsah hotového videa, zbytek záběru zůstane"
    ),

    VYLEPSENI_VIDEA(
        titleCs = "Vylepšit video",
        shortCs = "Vylepšit video",
        detailCs = "Zvětší hotové video nebo ho zplynulí"
    ),

    CHAT(
        titleCs = "Chat",
        shortCs = "Chat",
        detailCs = "Rozhovor s necenzurovaným jazykovým modelem na tvém počítači"
    );

    val title: String get() = t(titleCs)
    val short: String get() = t(shortCs)
    val detail: String get() = t(detailCs)

    val usesRefModel: Boolean get() = this == TALK || this == LONG

    val skupina: Skupina? get() = Skupina.entries.firstOrNull { this in it.karty }

    val nabizena: Boolean get() = skupina != null

    val nahradniKarta: Mode
        get() = when (this) {
            LONG -> LONGMM
            DANCE, ANIMATE -> POHYB

            H3IMAGE -> IMAGE
            else -> this
        }

    val isVideo: Boolean
        get() = this == ALLINONE || this == TALK ||
            this == LONG || this == LTXAUDIO || this == DANCE || this == LONGMM || this == SBFILM || this == SCENAR ||
            this == ANIMATE || this == THREESTEP || this == POHYB || this == PREVIS ||
            this == UPRAVA_VIDEA || this == VYLEPSENI_VIDEA
}

enum class Skupina(private val titleCs: String, val karty: List<Mode>) {
    PROJEKT("Projekt", listOf(Mode.PROJEKT)),
    VIDEO(
        "Video",
        listOf(
            Mode.ALLINONE, Mode.TALK, Mode.LONGMM, Mode.SBFILM, Mode.SCENAR, Mode.PREVIS,
            Mode.THREESTEP, Mode.LTXAUDIO, Mode.POHYB,
            Mode.UPRAVA_VIDEA, Mode.VYLEPSENI_VIDEA,
        ),
    ),
    OBRAZEK(
        "Obrázek",
        listOf(

            Mode.IMAGE, Mode.SBLIST, Mode.EDIT, Mode.INPAINT, Mode.ANGLE,
            Mode.RESTORE, Mode.FACESWAP, Mode.UPSCALE,
        ),
    ),
    ZVUK("Zvuk", listOf(Mode.MUSIC)),
    TRID("3D", listOf(Mode.MODEL3D)),
    CHAT("Chat", listOf(Mode.CHAT));

    val title: String get() = t(titleCs)
}

val NABIZENE_KARTY: List<Mode> get() = Skupina.entries.flatMap { it.karty }

fun Skupina.viditelne(skryte: Set<Mode>, otevrena: Mode? = null): List<Mode> =
    karty.filter { it !in skryte || it == otevrena }

fun viditelneSkupiny(skryte: Set<Mode>, otevrena: Mode? = null): List<Skupina> =
    Skupina.entries.filter { it.viditelne(skryte, otevrena).isNotEmpty() }

fun prvniViditelna(skryte: Set<Mode>): Mode =
    NABIZENE_KARTY.firstOrNull { it !in skryte } ?: NABIZENE_KARTY.first()

fun lzeSkryt(skryte: Set<Mode>, karta: Mode): Boolean =
    NABIZENE_KARTY.any { it != karta && it !in skryte }

data class Ovlada(

    val rozliseni: Boolean = true,

    val kroky: Boolean = true,

    val lora: Boolean = true,

    val model: Boolean = true,

    val shift: Boolean = true,

    val profil: Boolean = true,

    val pomer: Boolean = true,
) {

    val neco: Boolean get() = rozliseni || kroky || lora || model || shift || profil

    companion object {
        val NIC = Ovlada(false, false, false, false, false, false)
    }
}

fun singularityJde(mode: Mode, aioRezim: AioMode): Boolean =
    mode == Mode.TALK || (mode == Mode.ALLINONE && aioRezim == AioMode.REFERENCE)

fun jeReferencniCesta(mode: Mode, aioRef: Boolean, upravaRezim: UpravaRezim, postavaMotor: PostavaMotor): Boolean =
    mode == Mode.TALK || mode == Mode.LONG || (mode == Mode.ALLINONE && aioRef) ||
        (mode == Mode.UPRAVA_VIDEA && upravaRezim == UpravaRezim.POSTAVA && postavaMotor == PostavaMotor.H3)

fun ovladaProKartu(
    mode: Mode,
    aioRezim: AioMode = AioMode.TEXT,
    dlouheNavazuje: Boolean = false,
    upravaRezim: UpravaRezim = UpravaRezim.PREMALOVAT,
    postavaMotor: PostavaMotor = PostavaMotor.SCAIL,
): Ovlada = when (mode) {

    Mode.UPRAVA_VIDEA -> when (upravaRezim) {
        UpravaRezim.PREMALOVAT -> Ovlada(rozliseni = false)

        UpravaRezim.POSTAVA -> when (postavaMotor) {
            PostavaMotor.SCAIL -> Ovlada.NIC

            PostavaMotor.H3 -> Ovlada(pomer = false, model = false)
        }

        UpravaRezim.PREDLOHA -> Ovlada.NIC

        UpravaRezim.ZADANI -> Ovlada.NIC

        UpravaRezim.HLAS -> Ovlada.NIC
    }

    Mode.VYLEPSENI_VIDEA -> Ovlada.NIC
    Mode.POHYB -> Ovlada.NIC

    Mode.PREVIS -> Ovlada.NIC
    Mode.ALLINONE -> when (aioRezim) {

        AioMode.UPSCALE -> Ovlada.NIC

        AioMode.CHARSHEET -> Ovlada(
            rozliseni = false, kroky = false, lora = false, model = false, shift = false,
        )

        AioMode.MASK -> Ovlada(rozliseni = false)
        else -> Ovlada()
    }

    Mode.PROJEKT -> Ovlada.NIC
    Mode.CHAT -> Ovlada.NIC

    Mode.H3IMAGE -> Ovlada.NIC

    Mode.LTXAUDIO -> Ovlada.NIC
    Mode.DANCE -> Ovlada.NIC

    Mode.ANIMATE -> Ovlada.NIC

    Mode.LONGMM -> Ovlada.NIC

    Mode.SBFILM -> Ovlada.NIC
    Mode.LONG -> Ovlada(rozliseni = !dlouheNavazuje)

    Mode.TALK -> Ovlada(model = false, shift = false, profil = false)

    Mode.SCENAR -> Ovlada(model = false, shift = false, profil = false)

    Mode.THREESTEP -> Ovlada(
        rozliseni = false, kroky = false, model = false, shift = false, profil = false,
    )
    else -> Ovlada()
}

val MEGAPIXEL_STEPS = listOf(0.2f, 0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 0.98f, 1.0f, 1.2f, 1.5f, 1.8f, 2.0f)

const val NATIVE_SHORT_EDGE = 768
const val NATIVE_LONG_EDGE = 1344
