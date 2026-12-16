package cz.promptlab.h3video.data

internal val SLOVNIK_H: Map<String, String> = mapOf(

    "Řeč asi %.1f s" to "Speech about %.1f s",
    "Řeč %.1f s (namluveno)" to "Speech %.1f s (recorded)",
    "Replika „%s“ má asi %.1f s řeči, do jednoho úseku se vejde nejvýš %.1f s. Zkrať ji, nebo ji rozděl na dvě." to
        "Line „%s“ has about %.1f s of speech, one part holds at most %.1f s. Shorten it or split it in two.",
    "Řeč panelu má asi %.1f s a do jednoho úseku se nevejde. Rozděl repliky do dvou panelů." to
        "The panel has about %.1f s of speech and does not fit into one part. Split the lines into two panels.",
    "Řeč zabere asi %.1f s, panel má jen %.1f s. Prodluž panel, nebo repliky zkrať." to
        "The speech takes about %.1f s, the panel has only %.1f s. Make the panel longer or shorten the lines.",

    "Jak to vzniklo" to "How it was made",
    "Zadání: %s" to "Prompt: %s",
    "Reference: %s" to "References: %s",
    "Výsledné zadání (po vylepšovači)" to "Final prompt (after the prompt enhancer)",
    "Zadání, se kterým se generovalo" to "Prompt used for generation",
    "Znovu se stejným seedem" to "Again with the same seed",
    "Zadání v kartě se od té doby změnilo. Tlačítko pustí původní zadání tohoto výsledku." to
        "The prompt in the card has changed since then. The button runs the original prompt of this result.",
    "Podrobnosti už počítač nepamatuje (po restartu ComfyUI). Ukazuji, co si pamatuje appka." to
        "The computer no longer remembers the details (ComfyUI was restarted). Showing what the app remembers.",

    "Úloha na počítač nedorazila, zkouším to znovu za %d s…" to "The task did not reach the computer, trying again in %d s…",
    "Pomůže i menší rozlišení nebo kratší délka." to "A lower resolution or a shorter length also helps.",
    "Na počítači chybí model nebo soubor, který karta potřebuje. Stáhni ho na obrazovce Modely, nebo v kartě vyber jiný. Opakování nepomůže." to
        "The computer is missing a model or file the card needs. Download it on the Models screen, or pick another one in the card. Trying again will not help.",
    "Počítač zadání nepřijal: některá hodnota v kartě chybí nebo je mimo povolený rozsah. Zkontroluj nastavení karty. Opakování nepomůže." to
        "The computer did not accept the prompt: a value in the card is missing or out of the allowed range. Check the card settings. Trying again will not help.",
    "Na počítači chybí doplněk ComfyUI (uzel), který karta potřebuje. Doinstaluj ho a restartuj ComfyUI. Opakování nepomůže." to
        "The computer is missing a ComfyUI extension (node) the card needs. Install it and restart ComfyUI. Trying again will not help.",
    "Spojení s počítačem se přerušilo nebo počítač chvíli neodpovídal. Zkontroluj, že běží, a zkus to znovu." to
        "The connection to the computer dropped or the computer did not respond for a while. Check that it is running and try again.",

    "Úsek %d z %d" to "Part %d of %d",
    "Dekóduji" to "Decoding",
    "Ukládám výsledek" to "Saving the result",

    "Spojení se přerušilo, ověřuji, jestli úloha dorazila…" to "The connection dropped, checking whether the task arrived…",
    "Spojení se přerušilo, ale úloha na počítač dorazila a už běží. Není třeba ji spouštět znovu." to
        "The connection dropped, but the task reached the computer and is already running. No need to start it again.",
    "Úloha na počítač nedorazila (spojení se přerušilo). Spusť ji znovu." to
        "The task did not reach the computer (the connection dropped). Start it again.",
    "Spojení s počítačem se přerušilo a nejde ověřit, jestli úlohu přijal. Nejdřív se podívej do fronty na počítači, ať ji nespustíš dvakrát." to
        "The connection to the computer dropped and it is not possible to check whether it accepted the task. Look at the queue on the computer first so you do not start it twice.",

    "Kontrola: měřím…" to "Check: measuring…",
    "Kontrola: nejde změřit" to "Check: cannot measure",
    "Kontrola: chyba" to "Check: error",
    "Kontrola: v pořádku" to "Check: OK",
    "Kontrolu se nepodařilo dokončit." to "The check could not be finished.",
    "Změřit znovu" to "Measure again",
    "Video měří počítač na procesoru, generování to nebrzdí." to "The computer measures the video on the CPU, it does not slow down generating.",
    "Nic podezřelého." to "Nothing suspicious.",
    "Klepnutím na čas video přeskočí na to místo." to "Tap a time to jump there in the video.",
)
