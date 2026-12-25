package cz.promptlab.h3video.beh

import cz.promptlab.h3video.data.Mode
import cz.promptlab.h3video.data.VLASTNI_ZVUK
import org.json.JSONArray
import org.json.JSONObject

object ReceptyKaret {

    enum class Druh(val id: String, val pripony: Set<String>) {
        OBRAZEK("image", setOf("png", "jpg", "jpeg", "webp", "bmp")),
        VIDEO("video", setOf("mp4", "mov", "webm", "mkv", "avi", "m4v")),
        ZVUK("audio", setOf("wav", "mp3", "flac", "ogg", "m4a", "opus", "aac")),
        MODEL("model", setOf("glb", "gltf", "obj")),
    }

    data class Vstup(val pole: String, val druh: Druh, val min: Int, val popis: String)

    data class Recept(

        val mode: Mode,

        val kartaAppky: String,

        val co: String,

        val sceny: List<String>,

        val zadani: String?,
        val vstupy: List<Vstup>,

        val vyrabi: String,

        val ruka: String? = null,

        val predkroky: List<String> = emptyList(),
        val poznamka: String = "",
    )

    private fun obr(min: Int, popis: String) = Vstup("obrazky", Druh.OBRAZEK, min, popis)

    val recepty: List<Recept> = listOf(
        Recept(Mode.IMAGE, "Obrázek", "Image from text.", emptyList(), "params.prompt", emptyList(), "image"),
        Recept(Mode.EDIT, "Obrázek", "Edit a photo or combine several photos by an instruction.", listOf("editScene", "h3ImageScene"),
            "editScene.prompt", listOf(obr(1, "edited photo first, then reference photos")), "image"),
        Recept(Mode.INPAINT, "Retuš", "Repaint, remove or extend a part of a photo.", listOf("inpaintScene"), "inpaintScene.prompt",
            listOf(obr(1, "photo first, then the mask (white = repaint); ROZSIRIT needs only the photo")), "image", ruka = "maska",
            poznamka = "inpaintScene.rezim MASKA and ODSTRANIT need [photo, mask]; MASKA also needs a prompt."),
        Recept(Mode.FACESWAP, "Retuš", "Put the face or head from one photo onto a person in another.", listOf("swapScene"), null,
            listOf(obr(2, "target photo first, then the photo with the face")), "image"),
        Recept(Mode.ANGLE, "Úhel", "The same scene from another camera angle.", listOf("angleScene"), null, listOf(obr(1, "the photo")), "image"),
        Recept(Mode.UPSCALE, "Vylepšit fotku", "Enlarge and sharpen a photo.", listOf("upscaleScene"), null, listOf(obr(1, "the photo")), "image"),
        Recept(Mode.RESTORE, "Vylepšit fotku", "Restore an old or damaged photo.", listOf("restoreScene"), "restoreScene.pokyn",
            listOf(obr(1, "the photo")), "image"),
        Recept(Mode.ALLINONE, "Video", "Video with MiniMax H3: from text, from a photo, with references, keyframes, extend, upscale.",
            listOf("aioScene"), "aioScene.prompt", emptyList(), "video",
            poznamka = "aioScene.mode TEXT needs a prompt; IMAGE and KEYFRAMES need inputs.obrazky; EXTEND and UPSCALE need inputs.video."),
        Recept(Mode.THREESTEP, "Video", "Quick video from text, optionally with a reference photo.", emptyList(), "params.prompt",
            listOf(obr(0, "optional reference photo")), "video"),
        Recept(Mode.LONGMM, "Video", "Long video shot by shot (each next shot continues the previous one).", listOf("longMmScene"),
            "longMmScene.prompt", listOf(obr(0, "optional reference photos")), "video",
            poznamka = "longMmScene.rezim NAVAZANI needs inputs.video (the previous shot)."),
        Recept(Mode.TALK, "Dialogy", "Talking characters: recorded lines + photos → video.", listOf("talkScene", "talkFilm"), null,
            listOf(obr(0, "photos of the speakers, in the order of talkScene.speakers")), "video", predkroky = listOf("namluvit"),
            poznamka = "Every line of talkScene.lines with a text needs its recording (line.audio) before the run. " +
                "The user's own recording (an attached audio file) is used directly: line.audio = that file, " +
                "line.spokenText = line.text, line.spokenVoice = \"vlastni\" — then the speaker needs no voice and nothing is recorded."),
        Recept(Mode.SBFILM, "Film", "Film from a storyboard sheet, a story or a screenplay; also finishing of a film (music, sound, sharpening, subtitles).",
            listOf("sbFilmScene", "sbHudba", "sbOstreni", "sbPost"), null, listOf(obr(0, "storyboard sheet first, then photos of the characters")),
            "video", predkroky = listOf("cteni | navrh-zaberu", "obsadit-hlasy", "namluvit", "napsat-prompty"),
            poznamka = "sbHudba / sbOstreni / sbPost work on a finished video in the OUTPUT folder (soubor + slozka)."),
        Recept(Mode.SCENAR, "Film", "Picture screenplay: scenes with pictures and lines → film.", listOf("obrazkovyScenar", "talkFilm"), null,
            listOf(obr(0, "pictures of the scenes and photos of the characters")), "video", predkroky = listOf("namluvit")),
        Recept(Mode.SBLIST, "Film", "One storyboard sheet 3×3 from a story.", emptyList(), "params.prompt", emptyList(), "image",
            poznamka = "params.zimageModel must be \"storyboard\"; params.aspect only LANDSCAPE_16_9, PORTRAIT_9_16 or SQUARE_1_1. " +
                "Another way without this card: the pre-step `storyboard` (experimental) plans a story and draws the whole sheet of 4, 6 or 9 " +
                "panels on the PC; its `pise` says who writes the plan: \"claude\" or \"mistni\" (the local model, default)."),
        Recept(Mode.PREVIS, "Režie", "Scene direction: characters and camera placed in a room → video.", listOf("previsScene"), "previsScene.popis",
            listOf(obr(0, "photos of the characters")), "video", predkroky = listOf("previs")),
        Recept(Mode.POHYB, "Pohyb", "Move a character from a photo: dance to music (danceScene) or copy the motion of a video (animateScene).",
            listOf("danceScene", "animateScene"), null, listOf(obr(1, "photo of the character")), "video",
            poznamka = "danceScene needs inputs.danceHudba (audio); animateScene needs inputs.animateVideo (video)."),
        Recept(Mode.UPRAVA_VIDEA, "Upravit video", "Change an existing video: repaint, replace a character, by a template, by an instruction, change the voice, change the speed.",
            listOf("scailScene", "cnScene", "berniniScene", "hlasScene", "rychlostScene"), null, emptyList(), "video",
            poznamka = "The video goes into the input field of the scene: scailVideo (or video) / cnVideo / berniniVideo / hlasVideo (+ hlasUkazka) / rychlostVideo."),
        Recept(Mode.VYLEPSENI_VIDEA, "Upravit video", "Improve an existing video: enlarge, smooth (more frames), restore details.",
            listOf("interpScene"), null, emptyList(), "video",
            poznamka = "The video goes into inputs.interpVideo (interpScene.rezim ZVETSIT: inputs.video)."),
        Recept(Mode.MUSIC, "Hudba", "Song or instrumental from a style and lyrics; or remake a recording.", listOf("musicScene"), "musicScene.styl",
            emptyList(), "audio", poznamka = "musicScene.rezim PREDELAT needs inputs.hudbaPredloha (audio)."),
        Recept(Mode.MODEL3D, "3D", "3D model from a photo of an object.", listOf("model3dScene"), null, listOf(obr(1, "photo of the object")), "model"),
        Recept(Mode.CHAT, "Chat", "Question for the local language model on the PC (no generation; Assistant step type `chat`).",
            emptyList(), null, emptyList(), "text"),
    )

    fun recept(mode: Mode): Recept? = recepty.firstOrNull { it.mode == mode }

    fun json(): JSONArray = JSONArray(recepty.map { r ->
        JSONObject().put("id", r.mode.name).put("kartaAppky", r.kartaAppky).put("co", r.co).put("sceny", JSONArray(r.sceny))
            .put("zadani", r.zadani ?: JSONObject.NULL)
            .put("vstupy", JSONArray(r.vstupy.map { JSONObject().put("pole", it.pole).put("druh", it.druh.id).put("min", it.min).put("popis", it.popis) }))
            .put("vyrabi", r.vyrabi).put("ruka", r.ruka ?: JSONObject.NULL).put("predkroky", JSONArray(r.predkroky))
            .put("poznamka", r.poznamka)
    })

    fun druh(jmeno: String): Druh? = jmeno.substringAfterLast('.', "").lowercase().let { p -> Druh.entries.firstOrNull { p in it.pripony } }

    private fun text(o: JSONObject?, klic: String): String = o?.optString(klic, "").orEmpty().trim()

    fun chyby(mode: Mode, zadani: JSONObject, n: NahraneSoubory): List<String> {
        val ch = mutableListOf<String>()

        val r = recept(mode) ?: return emptyList()
        if (mode == Mode.CHAT) return listOf("Karta CHAT nic negeneruje — v plánu Asistenta použij krok typu chat.")
        val params = zadani.optJSONObject("params")
        fun scena(jmeno: String): JSONObject? = zadani.optJSONObject(jmeno)
        fun obrazku(min: Int, proc: String) {
            if (n.obrazky.size < min) ch += "inputs.obrazky: potřebuji aspoň $min (${proc}), mám ${n.obrazky.size}."
        }
        fun soubor(pole: String, hodnota: String?, druh: Druh, proc: String) {
            val h = hodnota.orEmpty().trim()
            if (h.isEmpty()) ch += "inputs.$pole: chybí ${druh.id} ($proc)."
            else if (druh(h) != druh) ch += "inputs.$pole: „$h“ není ${druh.id} ($proc)."
        }
        n.obrazky.forEachIndexed { i, j -> if (druh(j) != Druh.OBRAZEK) ch += "inputs.obrazky[$i]: „$j“ není obrázek (videa a zvuk mají vlastní pole vstupů)." }
        if (r.sceny.isNotEmpty() && r.sceny.none { zadani.has(it) && !zadani.isNull(it) } && mode !in setOf(Mode.TALK, Mode.THREESTEP))
            ch += "Chybí scéna karty ${mode.name} (jedna z ${r.sceny.joinToString()})."
        when (mode) {
            Mode.IMAGE, Mode.THREESTEP -> if (text(params, "prompt").isEmpty()) ch += "params.prompt: chybí zadání."
            Mode.SBLIST -> {
                if (text(params, "prompt").isEmpty()) ch += "params.prompt: chybí děj storyboardu."
                if (text(params, "zimageModel") != "storyboard") ch += "params.zimageModel musí být „storyboard“ (jinak vznikne obyčejný obrázek)."
                val pomer = text(params, "aspect")
                if (pomer.isNotEmpty() && pomer !in setOf("LANDSCAPE_16_9", "PORTRAIT_9_16", "SQUARE_1_1"))
                    ch += "params.aspect: list storyboardu umí jen LANDSCAPE_16_9, PORTRAIT_9_16 a SQUARE_1_1."
            }
            Mode.EDIT -> {
                obrazku(1, "upravovaná fotka")
                val s = scena("editScene") ?: scena("h3ImageScene")
                if (s != null && text(s, "prompt").isEmpty() && text(s, "dej").isEmpty()) ch += "${if (zadani.has("editScene")) "editScene" else "h3ImageScene"}.prompt: chybí pokyn, co se má změnit."
            }
            Mode.INPAINT -> scena("inpaintScene")?.let { s ->
                when (s.optString("rezim", "MASKA")) {
                    "ROZSIRIT" -> obrazku(1, "fotka k rozšíření")
                    "ODSTRANIT" -> obrazku(2, "fotka a maska předmětu, který má zmizet — maska je krok vstup s druhem maska")
                    else -> {
                        obrazku(2, "fotka a maska místa k přemalování — maska je krok vstup s druhem maska")
                        if (text(s, "prompt").isEmpty()) ch += "inpaintScene.prompt: chybí, co má na zamaskovaném místě být."
                    }
                }
            }
            Mode.FACESWAP -> obrazku(2, "cílová fotka a fotka s tváří")
            Mode.ANGLE, Mode.UPSCALE, Mode.RESTORE -> obrazku(1, "fotka")
            Mode.MODEL3D -> obrazku(1, "fotka předmětu")
            Mode.ALLINONE -> scena("aioScene")?.let { s ->
                when (s.optString("mode", "TEXT")) {
                    "TEXT" -> if (text(s, "prompt").isEmpty() && text(params, "prompt").isEmpty()) ch += "aioScene.prompt: chybí zadání videa."
                    "IMAGE" -> obrazku(1, "fotka = první snímek videa")
                    "KEYFRAMES" -> obrazku(1, "klíčové snímky")
                    "EXTEND" -> soubor("video", n.video, Druh.VIDEO, "video, na které se navazuje")
                    "UPSCALE" -> soubor("video", n.video, Druh.VIDEO, "video ke zvětšení")
                    else -> {}
                }
            }
            Mode.LONGMM -> scena("longMmScene")?.let { s ->
                if (text(s, "prompt").isEmpty() && text(params, "prompt").isEmpty()) ch += "longMmScene.prompt: chybí popis záběru."
                if (s.optString("rezim") == "NAVAZANI") soubor("video", n.video, Druh.VIDEO, "předchozí záběr")
            }
            Mode.TALK -> {
                val s = scena("talkScene")
                if (s == null && !zadani.has("talkFilm") && text(params, "prompt").isEmpty()) ch += "Chybí scéna dialogu (talkScene) nebo params.prompt."
                val repliky = s?.optJSONArray("lines")
                if (s != null && (repliky == null || repliky.length() == 0)) ch += "talkScene.lines: dialog nemá žádnou repliku."
                if (repliky != null) for (i in 0 until repliky.length()) {
                    val l = repliky.optJSONObject(i) ?: continue
                    if (text(l, "text").isNotEmpty() && text(l, "audio").isEmpty())
                        ch += "talkScene.lines[$i]: replika není namluvená (předkrok namluvit → audio)."

                    if (text(l, "text").isNotEmpty() && text(l, "audio").isNotEmpty() && l.optString("spokenVoice") != VLASTNI_ZVUK) {
                        val mluvci = s?.optJSONArray("speakers")?.let { a ->
                            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.firstOrNull { it.optInt("key") == l.optInt("speakerKey") }
                        }
                        if (mluvci != null && (mluvci.isNull("voice") || !mluvci.has("voice")))
                            ch += "talkScene.lines[$i]: postava nemá hlas. U vlastní nahrávky uživatele nastav spokenVoice na \"$VLASTNI_ZVUK\" " +
                                "(a spokenText stejný jako text); jinak dej postavě voice z knihovny hlasů."
                    }
                }
            }
            Mode.SBFILM -> for (jmeno in listOf("sbHudba", "sbOstreni", "sbPost")) scena(jmeno)?.let { s ->
                val f = text(s, "soubor")
                if (f.isEmpty()) ch += "$jmeno.soubor: chybí hotové video ve výstupní složce."
                else if (druh(f) != Druh.VIDEO) ch += "$jmeno.soubor: „$f“ není video."
                if (jmeno == "sbPost" && s.optString("druh") in setOf("titulky", "akce") && text(s, "plan").isEmpty())
                    ch += "sbPost.plan: titulky a akční střih potřebují plán dialogů filmu."
            }
            Mode.SCENAR -> scena("obrazkovyScenar")?.let { s ->
                if ((s.optJSONArray("sceny")?.length() ?: 0) == 0) ch += "obrazkovyScenar.sceny: scénář nemá žádnou scénu."
            }
            Mode.POHYB -> {
                obrazku(1, "fotka postavy")
                if (zadani.has("danceScene")) soubor("danceHudba", n.danceHudba, Druh.ZVUK, "hudba, na kterou se tančí")
                if (zadani.has("animateScene")) soubor("animateVideo", n.animateVideo, Druh.VIDEO, "video s pohybem")
            }
            Mode.UPRAVA_VIDEA -> when {
                zadani.has("scailScene") -> if (n.scailVideo.isBlank()) soubor("video", n.video, Druh.VIDEO, "upravované video (scailVideo nebo video)")
                    else soubor("scailVideo", n.scailVideo, Druh.VIDEO, "upravované video")
                zadani.has("cnScene") -> soubor("cnVideo", n.cnVideo, Druh.VIDEO, "video s předlohou")
                zadani.has("berniniScene") -> soubor("berniniVideo", n.berniniVideo, Druh.VIDEO, "upravované video")
                zadani.has("hlasScene") -> soubor("hlasVideo", n.hlasVideo, Druh.VIDEO, "video, kterému se mění hlas")
                zadani.has("rychlostScene") -> soubor("rychlostVideo", n.rychlostVideo, Druh.VIDEO, "video, kterému se mění rychlost")
            }
            Mode.VYLEPSENI_VIDEA -> scena("interpScene")?.let { s ->
                if (s.optString("rezim") == "ZVETSIT" && n.interpVideo.isBlank()) soubor("video", n.video, Druh.VIDEO, "video ke zvětšení")
                else soubor("interpVideo", n.interpVideo, Druh.VIDEO, "vylepšované video")
            }
            Mode.MUSIC -> scena("musicScene")?.let { s ->
                if (text(s, "styl").isEmpty() && text(s, "text").isEmpty()) ch += "musicScene.styl: chybí styl skladby (nebo text písně)."
                if (s.optString("rezim") == "PREDELAT") soubor("hudbaPredloha", n.hudbaPredloha, Druh.ZVUK, "nahrávka k předělání")
            }
            else -> {}
        }
        return ch
    }
}
