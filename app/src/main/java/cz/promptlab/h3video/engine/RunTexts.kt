package cz.promptlab.h3video.engine

import cz.promptlab.h3video.data.t

import cz.promptlab.h3video.comfy.Stage

enum class RunKind {
    VIDEO, LONG, EDIT, T2I, RESTORE, ANGLE, SWAP, INPAINT, UPSCALE, DLSS,

    CHYTRE,

    MUSIC_YUE2,

    MUSIC_ACE,

    MUSIC_COVER,
    MODEL3D,

    OUTPAINT,

    SWAP_QWEN,

    OSTRENI,

    AKCE,

    TITULKY,
}

val GenState.Running.kind: RunKind
    get() = when {
        isMusic -> when {
            isMusicCover -> RunKind.MUSIC_COVER
            isMusicAce -> RunKind.MUSIC_ACE
            else -> RunKind.MUSIC_YUE2
        }
        isModel3d -> RunKind.MODEL3D
        isOstreni -> RunKind.OSTRENI
        isAkce -> RunKind.AKCE
        isTitulky -> RunKind.TITULKY
        isLong -> RunKind.LONG

        isDlss -> RunKind.DLSS
        isChytre -> RunKind.CHYTRE
        isUpscale -> RunKind.UPSCALE
        isRestore -> RunKind.RESTORE
        isAngle -> RunKind.ANGLE
        isSwap && isSwapQwen -> RunKind.SWAP_QWEN
        isSwap -> RunKind.SWAP
        isInpaint && isOutpaint -> RunKind.OUTPAINT
        isInpaint -> RunKind.INPAINT
        isT2i -> RunKind.T2I
        isImage -> RunKind.EDIT
        else -> RunKind.VIDEO
    }

fun stageText(stage: Stage, kind: RunKind, model: String): String =
    if (stage == Stage.MODELS && model.isNotBlank()) t("Načítám %s").format(model)
    else stageText(stage, kind)

fun stageDetailText(stage: Stage, kind: RunKind, soubor: String): String =
    if (stage == Stage.MODELS && soubor.isNotBlank()) soubor
    else stageDetailText(stage, kind)

fun stageText(stage: Stage, kind: RunKind): String = when (stage) {
    Stage.STARTING -> t("Probouzím ComfyUI")
    Stage.UPLOADING -> when (kind) {
        RunKind.VIDEO, RunKind.LONG -> t("Odesílám podklady")
        RunKind.EDIT, RunKind.RESTORE, RunKind.ANGLE, RunKind.UPSCALE, RunKind.DLSS,
        RunKind.CHYTRE, RunKind.MODEL3D -> t("Odesílám fotku")
        RunKind.SWAP, RunKind.SWAP_QWEN, RunKind.INPAINT -> t("Odesílám fotky")
        RunKind.OUTPAINT -> t("Odesílám fotku")
        RunKind.MUSIC_COVER -> t("Odesílám nahrávku")
        RunKind.T2I, RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE -> t("Připravuji zadání")
        RunKind.OSTRENI, RunKind.AKCE, RunKind.TITULKY -> t("Připravuji film")
    }
    Stage.QUEUED -> t("Ve frontě")
    Stage.MODELS -> when (kind) {
        RunKind.VIDEO -> t("Načítám modely")
        RunKind.LONG -> t("Načítám MiniMax H3")
        RunKind.EDIT -> t("Načítám model úpravy")
        RunKind.T2I -> t("Načítám model obrázku")
        RunKind.RESTORE -> t("Načítám Qwen Image")
        RunKind.ANGLE -> t("Načítám Qwen Image")
        RunKind.SWAP -> t("Načítám Flux Fill")
        RunKind.SWAP_QWEN -> t("Načítám Qwen Image 2.1")
        RunKind.INPAINT, RunKind.OUTPAINT -> t("Načítám model na domalování")
        RunKind.UPSCALE -> t("Načítám SeedVR2")
        RunKind.DLSS -> t("Spouštím DLSS 5")
        RunKind.CHYTRE -> t("Načítám Qwen Image 2.1")
        RunKind.MUSIC_YUE2 -> t("Načítám YuE2")
        RunKind.MUSIC_ACE -> t("Načítám ACE Music")
        RunKind.MUSIC_COVER -> t("Načítám YuE2 a přepisovač")
        RunKind.MODEL3D -> t("Načítám TRELLIS.2")
        RunKind.OSTRENI -> t("Spouštím RTX Video Super Resolution")
        RunKind.AKCE -> t("Hledám střihy a tváře")
        RunKind.TITULKY -> t("Časuji slova")
    }
    Stage.REFERENCES -> when (kind) {
        RunKind.VIDEO -> t("Připravuji podklady")
        RunKind.LONG -> t("Připravuji navázání")
        RunKind.EDIT, RunKind.RESTORE, RunKind.ANGLE -> t("Načítám fotku")
        RunKind.SWAP -> t("Připravuji výřez tváře")
        RunKind.SWAP_QWEN -> t("Zmenšuji fotky na 2 MP")
        RunKind.INPAINT -> t("Vyřezávám okolí masky")
        RunKind.OUTPAINT -> t("Přidávám plátno")
        RunKind.UPSCALE -> t("Dělím na dlaždice")
        RunKind.DLSS -> t("Načítám fotku")
        RunKind.CHYTRE -> t("Dělím na dlaždice")
        RunKind.T2I -> t("Připravuji plátno")
        RunKind.MODEL3D -> t("Odstraňuji pozadí")
        RunKind.MUSIC_YUE2 -> t("Píšu noty skladby")
        RunKind.MUSIC_ACE -> t("Píšu noty a plán skladby")
        RunKind.MUSIC_COVER -> t("Přepisuji nahrávku do not")
        RunKind.OSTRENI, RunKind.AKCE, RunKind.TITULKY -> t("Načítám film")
    }
    Stage.ENCODING -> when (kind) {
        RunKind.VIDEO -> t("Zpracovávám prompt")
        RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE, RunKind.MUSIC_COVER -> t("Čtu zadání skladby")
        RunKind.SWAP -> t("Připravuji vlepení")
        RunKind.SWAP_QWEN -> t("Čtu obě fotky")
        RunKind.CHYTRE -> t("Čtu obrázek a píšu prompt pro každou dlaždici")
        else -> t("Čtu zadání")
    }
    Stage.SAMPLING -> when (kind) {
        RunKind.VIDEO -> t("Generuji video")
        RunKind.LONG -> t("Generuji úseky")
        RunKind.EDIT -> t("Upravuji obrázek")
        RunKind.T2I -> t("Generuji obrázek")
        RunKind.RESTORE -> t("Opravuji fotku")
        RunKind.ANGLE -> t("Otáčím pohled")
        RunKind.SWAP -> t("Měním tvář")
        RunKind.SWAP_QWEN -> t("Měním hlavu")
        RunKind.INPAINT -> t("Domalovávám do masky")
        RunKind.OUTPAINT -> t("Rozšiřuji obrázek")
        RunKind.UPSCALE -> t("Zvětšuji obrázek")
        RunKind.DLSS -> t("Doostřuji fotku")
        RunKind.CHYTRE -> t("Přegenerovávám dlaždice")
        RunKind.MUSIC_YUE2 -> t("Rozeznívám skladbu")
        RunKind.MUSIC_ACE -> t("Nahrávám píseň")
        RunKind.MUSIC_COVER -> t("Hraji ji v novém stylu")
        RunKind.MODEL3D -> t("Stavím tvar modelu")
        RunKind.OSTRENI -> t("Doostřuji video")
        RunKind.AKCE -> t("Stříhám")
        RunKind.TITULKY -> t("Kreslím titulky")
    }
    Stage.DECODING -> when (kind) {
        RunKind.VIDEO -> t("Dekóduji obraz a zvuk")
        RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE, RunKind.MUSIC_COVER -> t("Dekóduji zvuk")
        else -> t("Dekóduji obraz")
    }
    Stage.MUXING -> when (kind) {
        RunKind.VIDEO, RunKind.OSTRENI -> t("Skládám video")
        RunKind.AKCE -> t("Kontroluji")
        RunKind.TITULKY -> t("Vypaluji do videa")
        RunKind.LONG -> t("Slepuji úseky do videa")
        RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE, RunKind.MUSIC_COVER -> t("Ukládám skladbu")
        RunKind.SWAP -> t("Vlepuji tvář zpět")
        RunKind.SWAP_QWEN -> t("Ukládám fotku")
        RunKind.INPAINT -> t("Vlepuji domalovaný kus zpět")
        RunKind.OUTPAINT -> t("Napojuji rozšíření na fotku")
        RunKind.UPSCALE, RunKind.CHYTRE -> t("Slepuji dlaždice")
        RunKind.MODEL3D -> t("Peču textury a rozbaluji UV")

        RunKind.RESTORE -> t("Doostřuji fotku (RTX)")
        else -> t("Ukládám obrázek")
    }
    Stage.DOWNLOADING -> when (kind) {
        RunKind.VIDEO, RunKind.LONG, RunKind.OSTRENI, RunKind.AKCE, RunKind.TITULKY -> t("Přebírám video")
        RunKind.MODEL3D -> t("Přebírám model")
        RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE, RunKind.MUSIC_COVER -> t("Přebírám skladbu")
        else -> t("Přebírám obrázek")
    }
    Stage.FINISHING -> t("Dokončuji")
}

fun stageDetailText(stage: Stage, kind: RunKind): String = when {
    stage == Stage.MODELS -> when (kind) {
        RunKind.VIDEO -> t("Video model + textový enkodér")
        RunKind.LONG -> t("MiniMax H3 (referenční váhy) + enkodér")
        RunKind.EDIT -> t("Model úpravy + textový enkodér")
        RunKind.T2I -> t("Model obrázku + textový enkodér")
        RunKind.RESTORE -> t("Qwen Image 2.1 — obnova fotografie")
        RunKind.ANGLE -> t("Qwen Image — nový úhel kamery")
        RunKind.SWAP -> t("Flux Fill + portrétní LoRA")
        RunKind.SWAP_QWEN -> "Qwen Image 2.1 + BFS Head"
        RunKind.INPAINT, RunKind.OUTPAINT -> t("Model na domalování + textový enkodér")
        RunKind.UPSCALE -> "SeedVR2 + VAE"
        RunKind.DLSS -> t("NVIDIA Neural Rendering, žádný difuzní model")
        RunKind.CHYTRE -> "Qwen Image 2.1 + Qwen3-VL"
        RunKind.MUSIC_YUE2 -> "YuE2 3B"
        RunKind.MUSIC_ACE -> "ACE Music v1 Flash"
        RunKind.MUSIC_COVER -> "YuE2 3B + SheetSage2"
        RunKind.MODEL3D -> t("TRELLIS.2 + DINOv3")
        RunKind.OSTRENI -> "RTX Video Super Resolution"
        RunKind.AKCE -> "PocketAkcniStrih_v1"
        RunKind.TITULKY -> "PocketTitulky_v1"
    }
    stage == Stage.SAMPLING -> when (kind) {
        RunKind.VIDEO -> t("Nejdelší část – obraz i zvuk najednou")
        RunKind.LONG -> t("Každý úsek je vlastní vzorkování, jede se popořadě")
        RunKind.MUSIC_YUE2 -> t("Zpívá podle not, které si sám napsal")
        RunKind.MUSIC_ACE -> t("Zpívá podle stylu a textu písně")
        RunKind.MUSIC_COVER -> t("Zpívá podle melodie přepisané z nahrávky")
        RunKind.UPSCALE -> t("Dlaždice po dlaždici na 3200 px")
        RunKind.DLSS -> t("Rekonstrukce na grafické kartě, jde to rychle")
        RunKind.CHYTRE -> t("Každá dlaždice se svým promptem, jedna po druhé")
        RunKind.MODEL3D -> t("Čtyři průchody: struktura, tvar, zjemnění, textura")
        RunKind.OSTRENI -> "RTX Video Super Resolution"
        RunKind.AKCE -> "PocketAkcniStrih_v1"
        RunKind.TITULKY -> "PocketTitulky_v1"
        else -> t("Nejdelší část běhu")
    }
    stage == Stage.DOWNLOADING -> when (kind) {
        RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE, RunKind.MUSIC_COVER ->
            t("Přenáším ji z počítače do Galerie aplikace")
        else -> t("Přenáším ho z počítače do Galerie aplikace")
    }
    stage == Stage.UPLOADING && kind == RunKind.MUSIC_COVER ->
        t("Nahrávka musí být na serveru, než se z ní vezme melodie")
    stage == Stage.UPLOADING &&
        (kind == RunKind.T2I || kind == RunKind.MUSIC_YUE2 || kind == RunKind.MUSIC_ACE) ->
        t("Sestavuji graf pro ComfyUI")
    stage == Stage.DECODING && kind != RunKind.VIDEO -> when (kind) {
        RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE, RunKind.MUSIC_COVER ->
            t("Převádím latentní data na zvuk")
        else -> t("Převádím latentní data na obraz")
    }
    stage == Stage.MUXING && kind != RunKind.VIDEO -> when (kind) {
        RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE, RunKind.MUSIC_COVER -> t("Zapisuji MP3")
        RunKind.UPSCALE -> t("Prolnutí dlaždic do jedné fotky")
        RunKind.OSTRENI, RunKind.AKCE, RunKind.TITULKY -> t("Zapisuji hotové video")
        else -> t("Zapisuji hotový obrázek")
    }
    else -> t(stage.detail)
}

fun mainPhaseTitle(kind: RunKind): String = when (kind) {
    RunKind.VIDEO -> t("Generování obrazu a zvuku")
    RunKind.LONG -> t("Generování úseků")
    RunKind.EDIT -> t("Úprava obrázku")
    RunKind.T2I -> t("Nový obrázek")
    RunKind.RESTORE -> t("Oprava fotky")
    RunKind.ANGLE -> t("Nový úhel kamery")
    RunKind.SWAP -> t("Výměna tváře")
    RunKind.SWAP_QWEN -> t("Výměna hlavy")
    RunKind.INPAINT -> t("Domalování do masky")
    RunKind.OUTPAINT -> t("Rozšíření obrázku")
    RunKind.UPSCALE -> t("Zvětšování")
    RunKind.DLSS -> t("Doostření DLSS 5")
    RunKind.CHYTRE -> t("Chytré zvětšení")
    RunKind.MUSIC_YUE2 -> t("Zpěv podle not")
    RunKind.MUSIC_ACE -> t("Skládání písně")
    RunKind.MUSIC_COVER -> t("Předělání nahrávky")
    RunKind.MODEL3D -> t("Stavba 3D modelu")
    RunKind.OSTRENI -> t("Doostření videa")
    RunKind.AKCE -> t("Akční střih")
    RunKind.TITULKY -> t("Titulky")
}

fun firstPhaseTitle(kind: RunKind): String = when (kind) {
    RunKind.VIDEO, RunKind.LONG -> t("Spojení a odeslání referencí")
    RunKind.T2I, RunKind.MUSIC_YUE2, RunKind.MUSIC_ACE, RunKind.OSTRENI, RunKind.AKCE,
    RunKind.TITULKY -> t("Spojení se serverem")

    RunKind.MUSIC_COVER -> t("Spojení a odeslání nahrávky")
    else -> t("Spojení a odeslání fotky")
}

fun notificationTitle(kind: RunKind): String = stageText(Stage.SAMPLING, kind)
