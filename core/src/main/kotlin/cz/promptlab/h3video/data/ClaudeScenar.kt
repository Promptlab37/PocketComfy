package cz.promptlab.h3video.data

import org.json.JSONArray
import org.json.JSONObject

object ClaudeScenar {

    const val PRAVIDLO_NAVAZANI = """- "continues_previous": true when the window is NOT a cut but the previous shot going on as a director would film it:
  the camera move of the previous window continues (pull-back, push-in, pan) and reveals more of the same place, or the
  same person in the same place changes in front of the camera (something grows, transforms or appears on them or around
  them, a gag builds up). false for the first window, for a cut the screenplay states (Střih na…, cut to), a new place or
  time, a different person, or a close-up/reverse angle of someone who speaks. Judge it from the story and the storyboard
  even when the screenplay does not say "one shot"."""

    const val SYSTEM = """You turn a film screenplay (written in any language and any layout) and its picture storyboard into
structured data for a video app. Picture 1 is the storyboard sheet: its panels are the windows of the film in reading order.

Answer with ONE JSON object and nothing else:
{
  "title": "film title or empty",
  "format": "9:16" | "16:9" | "1:1" | "",
  "total_seconds": number or null,
  "continuity": "rules that hold for the whole film, copied from the screenplay",
  "characters": [{"name": "...", "description": "age, looks, hair, clothes from the screenplay", "woman": true | false | null, "age": the person's age in years as a number however the screenplay writes it (osmiletá = 8, kolem 28 let = 28), null when not stated or for an animal}],
  "props": ["objects or products described in the cast list that never speak"],
  "windows": [{
    "number": 1, "from": 0.0, "to": 3.0, "continues_previous": false,
    "shot_type": "shot size only if the screenplay states it, else empty",
    "picture": "what we see", "action": "what happens", "emotion": "feelings and mood", "camera": "camera or cut",
    "sound": "sound effects",
    "dialogue": [{"speaker": "...", "delivery": "how it is said, as written; keep a note like hlas z telefonu, z reproduktoru or mimo obraz written with the speaker", "text": "the spoken words"}],
    "onscreen": ["text shown on screen or added in the edit"], "cta": "closing call to action or empty",
    "notes": ["anything else in this window, for example notes for the editor"]
  }]
}

Rules:
- Keep the screenplay's language. Copy every text exactly as written: never translate, shorten, fix or reword.
- "text" of a line is ONLY the spoken words, character for character, without the speaker name and without quotes.
- One window per numbered window/shot/panel of the screenplay, in order; "from"/"to" in seconds as printed (0:23,5 = 23.5), null when not printed.
- Character names: one name per person, exactly as the screenplay names the speaker (write it with normal capitalisation,
  PRODAVAČ -> Prodavač). Every speaker of a line is in "characters". Words of a description (hair, colours, clothes) are never names.
- The same person shown at clearly different ages (a child and later an adult, young and old) is TWO characters: each age
  has its own entry with its own age and looks in "description", and each line goes to the age shown in that window. Use the
  screenplay's names (ELIŠKA as a girl, DOSPĚLÁ ELIŠKA -> Eliška and Dospělá Eliška); never merge the ages into one.
- A narrator or voice-over is a character too (name it as the screenplay does, for example Vypravěč).
- Every person the storyboard shows clearly (a face you can recognise in the front or middle of a panel) is in
  "characters" too, even when they never speak and the screenplay names only their group ("skupina", "kolegové",
  "ostatní"): the user attaches a photo to each of them. Use the screenplay's name when it gives one; otherwise a short
  role name in the screenplay's language from how they look (for example Zrzavá žena, Muž s dredy, Žena s brýlemi), the
  same in every window, and their looks from the storyboard in "description". One entry per person, never one for a
  whole group. A blurred crowd far in the background is not a character.
- Every sentence of the screenplay goes into exactly one field; nothing is invented and nothing is left out.
- Use the storyboard picture only to understand the windows; the screenplay decides the texts.
$PRAVIDLO_NAVAZANI"""

    val SYSTEM_LIST: String = SYSTEM.substringBefore("Rules:") + """Rules:
- There is no separate screenplay: the screenplay is the text printed on the storyboard sheet (Picture 1) — in caption
  strips under the panels, in speech bubbles, in headers and footers. Open the picture and read it carefully, zoomed in.
- One window per panel, in reading order (left to right, top to bottom); "number" = the panel number.
- Copy every printed text exactly, in the sheet's language: never translate, shorten, fix or reword. A speech bubble or a
  printed line of dialogue is "dialogue"; the speaker is the person the bubble's tail points to, or the printed name.
- A panel without printed action: describe what we see in one short sentence in "picture", in the sheet's language.
- Character names exactly as printed; when no names are printed, give each person a short role name in the sheet's
  language (for example Muž, Žena, Dívka) and use it the same way in every panel. A person who appears in several
  panels is one character — but the same person drawn at clearly different ages (a child and later an adult) is two
  characters, each with its own age and looks (for example Eliška and Dospělá Eliška). Description = how they look (age,
  hair, face, clothes with colours, footwear).
- "continuity" = the printed continuity note (Kontinuita: …), copied; "total_seconds" and panel times only when printed.
- Signs, logos and labels drawn inside the picture are not dialogue and not onscreen text.
- When the user adds an instruction, apply it to the action and the dialogue of the right panels and say nothing else.
$PRAVIDLO_NAVAZANI"""

    const val BEZ_STRIHU = "Bez střihu, kamera pokračuje:"

    fun zadani(scenar: String): String = "The screenplay:\n" + scenar.trim()

    fun zadaniListu(pokyn: String?): String =
        "Transcribe the storyboard sheet in Picture 1." + (pokyn?.takeIf { it.isNotBlank() }?.let { "\n\nThe user's instruction:\n$it" } ?: "")

    private fun norm(t: String) = t.lowercase()
        .replace(Regex("""[„“”"«»‚‘’']"""), "")
        .replace(Regex("""\s+"""), " ").trim()

    private fun JSONObject.text(k: String) = optString(k, "").takeUnless { it == "null" }.orEmpty().trim()

    private fun JSONObject.cislo(k: String): Double? = if (isNull(k) || !has(k)) null else optDouble(k).takeIf { !it.isNaN() }

    private fun JSONArray?.texty(): List<String> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it).trim().takeIf { s -> s.isNotEmpty() && s != "null" } }

    private fun json(odpoved: String): JSONObject? {
        val a = odpoved.indexOf('{')
        val b = odpoved.lastIndexOf('}')
        if (a < 0 || b <= a) return null
        return runCatching { JSONObject(odpoved.substring(a, b + 1)) }.getOrNull()
    }

    data class Vysledek(val cteni: SbScenarCteni?, val chyba: String?)

    fun zOdpovedi(odpoved: String, scenar: String): Vysledek {
        val o = json(odpoved) ?: return Vysledek(null, "odpověď není JSON")
        val okna = o.optJSONArray("windows") ?: return Vysledek(null, "chybí okna")
        val celyScenar = norm(scenar)
        val postavy = linkedMapOf<String, String>()
        val zeny = mutableMapOf<String, Boolean>()
        o.optJSONArray("characters")?.let { a ->
            for (i in 0 until a.length()) {
                val p = a.optJSONObject(i) ?: continue
                val jm = SbScenar.jmeno(p.text("name")).takeIf { it.length >= 2 } ?: continue

                val popis = SbScenarModel.castSeJmenem(p.text("name"), p.text("description"))?.popis ?: p.text("description")

                val vek = p.cislo("age")?.toInt()?.takeIf { it in 1..110 }
                postavy[jm] = if (vek != null && SbScenar.vek(popis) == null) "$vek let, $popis" else popis
                if (p.has("woman") && !p.isNull("woman")) zeny[jm] = p.optBoolean("woman")
                else SbScenar.zena(jm, p.text("description"))?.let { zeny[jm] = it }
            }
        }
        val vysledna = mutableListOf<SbOkno>()
        for (i in 0 until okna.length()) {
            val w = okna.optJSONObject(i) ?: continue
            val repliky = mutableListOf<SbReplika>()
            w.optJSONArray("dialogue")?.let { d ->
                for (k in 0 until d.length()) {
                    val r = d.optJSONObject(k) ?: continue
                    val text = r.text("text").trim().trim('„', '“', '”', '"').trim()
                    val kdo = SbScenar.jmeno(r.text("speaker"))
                    if (text.isEmpty() || kdo.isEmpty()) continue

                    if (celyScenar.isNotEmpty() && !celyScenar.contains(norm(text)))
                        return Vysledek(null, "replika „${text.take(40)}“ není ve scénáři doslova")
                    if (kdo !in postavy) postavy[kdo] = ""
                    repliky += SbReplika(kdo, r.text("delivery"), text)
                }
            }
            vysledna += SbOkno(
                cislo = w.optInt("number", i + 1).takeIf { it > 0 } ?: (i + 1),
                od = w.cislo("from"), doS = w.cislo("to"),
                typ = w.text("shot_type"), obraz = w.text("picture"), akce = w.text("action"),
                emoce = w.text("emotion"),

                kamera = if (i > 0 && w.optBoolean("continues_previous", false)) "$BEZ_STRIHU ${w.text("camera")}".trim()
                else w.text("camera"),
                repliky = repliky,
                zvuk = w.text("sound"), texty = w.optJSONArray("onscreen").texty(), vyzva = w.text("cta"),
                poznamky = w.optJSONArray("notes").texty(),
            )
        }
        if (vysledna.isEmpty()) return Vysledek(null, "žádné okno")
        val format = o.text("format")
        return Vysledek(
            SbScenarCteni(
                nazev = o.text("title"),
                pomer = LongMmPomer.entries.firstOrNull { it.kod == format } ?: SbScenar.pomerZ(format),
                celkem = o.cislo("total_seconds"),
                postavy = postavy, zeny = zeny,
                kontinuita = o.text("continuity"),
                okna = vysledna,
                rekvizity = o.optJSONArray("props").texty().toSet(),
            ),
            null,
        )
    }
}
