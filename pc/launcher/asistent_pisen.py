import re
from difflib import SequenceMatcher


POKYNY = """
## Songs (card MUSIC)
- Sung song: motor "ACE_FLASH" (the newest model, sings clearly in about 30 languages) unless the user names another one.
  Use "YUE2" only when ACE_FLASH is not installed or the user asks for it; melody from a recording (rezim PREDELAT) is YUE2.
- You write the lyrics when the user gives none. If they gave lyrics, keep them word for word, in the same order.
- Lyrics: ONLY in the language the user asked for, with correct grammar and diacritics of that language (Slovak is not Czech with
  changed letters). Every fact and every name from the request appears, names exactly as
  given, relatives called the way the user calls them. Invent no facts, dates or people.
- Rhymes must really rhyme when spoken; lines of one section have a similar number of syllables; natural word order, no filler
  words added only for the rhyme. Read each line once more as a native speaker before you return the plan.
- Structure: [Intro - …], [Verse 1 - …], [Chorus - …], [Verse 2 - …], [Chorus - …], [Bridge - …] or [Verse 3 - …],
  [Final Chorus - …], [Outro - …]. After the dash give a short arrangement note in English ("Soft Female Vocal, Acoustic Guitar").
  Write the chorus out every time it returns. One phrase per line, no numbers, emoji or stage directions between lines.
- styl in English, one or two sentences: genre, voice, 3 to 4 leading instruments, mood, tempo in BPM, and "sung in <language>".
  No contradictions, no artist names. For a tender or children's song say what keeps it small: "intimate, gentle, simple
  arrangement, steady dynamics to the end".
- aceSeconds is the EXACT length and must fit the lyrics: count the sung lines, about 4.5 s per line in a slow song, 3.5 s in a
  medium one, 2.5 s in a fast one, plus 20 s for intro and a calm ending. Too short = lines are skipped and the music stops abruptly, too long = lines repeat.
- Words must be easy to SING: avoid clusters that blur together (three or more consonants in a row, two words sharing the same sound); put each
  person's name after a clear short word ("mum Anna", "grandpa Karel") and never next to a word that swallows it.
- Always set "kontrola": true on the song step.
"""

KONTROLA = ("The result is a finished SONG ({delka} s). You cannot hear it; you get the lyrics it was made from and an automatic "
            "transcript of the singing.\nSTYLE: {styl}\nLYRICS:\n{text}\nTRANSCRIPT (one of {cteni} readings): «{prepis}»\n"
            "LINES NOT HEARD in any reading: {chybi}\n"
            "The transcript is only a rough aid: with singing it often mishears words, mixes related languages (Slovak and Czech), "
            "drops a line under loud music or in the intro and does not show repeats exactly. Never complain about spelling or single "
            "words. Missing lines are ONLY those listed as NOT HEARD; a line absent from the transcript but not on that list was sung. "
            "Set sedi=false only for a serious fault: three or more lines not heard, or all lines of one section not heard, it is "
            "clearly another language or gibberish, or the LYRICS themselves miss a fact or a "
            "name from the request, are in a wrong language or have a real grammar mistake. In poznamka say exactly which lines. "
            "When the singing is cut or lines are missing, advise a repeat with about 8 s more in aceSeconds; otherwise a plain repeat. ")


def verse(text):
    return list(dict.fromkeys(r.strip() for r in (text or "").splitlines() if r.strip() and not r.strip().startswith(("[", "("))))


def neslysene(radky, prepis):
    slova = re.findall(r"\w+", (prepis or "").lower())
    out = []
    for r in radky:
        w = re.findall(r"\w+", r.lower())
        cil = " ".join(w)
        if w and not any(SequenceMatcher(None, cil, " ".join(slova[i:i + len(w)])).ratio() >= 0.6
                         for i in range(max(1, len(slova) - len(w) + 1))):
            out.append(r)
    return out


def text_pisne(krok):
    if not isinstance(krok, dict) or krok.get("karta") != "MUSIC":
        return "", ""
    sc = (krok.get("task") or {}).get("musicScene") or {}
    text = str(sc.get("text") or "").strip()
    zpiva = bool(verse(text))
    return (text if zpiva else ""), str(sc.get("styl") or "").strip()


def zadani_kontroly(text, styl, prepis, delka, chybi=(), cteni=1):
    return KONTROLA.format(cteni=cteni, chybi=" | ".join(chybi) or "none", delka=int(delka or 0) or "?", styl=styl[:600], text=text[:4000], prepis=(prepis or "").strip()[:4000])
