package cz.promptlab.h3video.data

internal val SLOVNIK_G: Map<String, String> = mapOf(

    "Rychlost pohybu" to "Motion speed",
    "Rychlost" to "Speed",
    "Změnit rychlost" to "Change speed",
    "%.1f× rychleji" to "%.1f× faster",
    "%.1f× pomaleji" to "%.1f× slower",
    "beze změny" to "unchanged",
    "Pohyb se zrychlí nebo zpomalí plynule a zvuk se přizpůsobí." to
        "Motion speeds up or slows down smoothly and the sound follows.",
    "Celé video" to "Whole video",
    "Jen část" to "Only a part",
    "%.1f s – %.1f s" to "%.1f s – %.1f s",
    "Výsledek: %.1f s" to "Result: %.1f s",
    "Začátek úseku musí být před jeho koncem." to "The start of the part must be before its end.",
    "Video je na změnu rychlosti moc dlouhé nebo velké. Zkrať ho nebo zmenši." to
        "The video is too long or too large for a speed change. Shorten it or make it smaller.",
    "Na serveru chybí balík ComfyUI-PocketPostprodukce s uzlem Rychlost pohybu – nainstaluj ho v ComfyUI a restartuj server." to
        "The server is missing the ComfyUI-PocketPostprodukce package with the Motion speed node – install it in ComfyUI and restart the server.",

    "Výsledek: %.1f s, %.0f snímků/s" to "Result: %.1f s, %.0f fps",
    "Výsledek: %.1f s bez zvuku" to "Result: %.1f s, no sound",
    "Plynulejší pohyb (stejná délka)" to "Smoother motion (same length)",
    "Zpomalený pohyb %d× (bez zvuku)" to "Slow motion %d× (no sound)",

    "Zadání se během překladu změnilo, proto jsem překlad nevložil. Spusť ho znovu." to
        "The text changed during translation, so I did not insert it. Run the translation again.",
    "Překlad je hotový, ale mezitím ses přepnul na jinou kartu. Vrať se a spusť to znovu." to
        "The translation is done, but you switched to another card in the meantime. Go back and run it again.",
    "Nepodařilo se připravit soubory pro čekající úlohu. Zkus ji zařadit znovu." to
        "Could not prepare the files for the waiting task. Try adding it again.",
    "Rozpracovanou verzi se nepodařilo stáhnout celou. Tvoje zadání zůstalo beze změny, zkus to znovu." to
        "The work in progress could not be downloaded completely. Your prompt was left unchanged, try again.",

    "Kvalitní s detaily" to "Quality with detail",
    "Rychlé s detaily" to "Fast with detail",
    "Ostřejší (dva průchody)" to "Sharper (two passes)",

    "Obvykle asi %d s" to "Usually about %d s",
    "Obvykle asi %d min" to "Usually about %d min",

    "Znovu s úpravou" to "Redo with changes",
    "Přepsat rozpracované zadání?" to "Replace the prompt in progress?",
    "V kartě máš rozepsané jiné zadání. Nahradí ho zadání tohoto výsledku." to
        "The card has a different prompt in progress. This result's prompt will replace it.",
    "Přepsat" to "Replace",
    "Zadání je zpátky v kartě. Některé soubory už nejsou k dispozici (%d) — vlož je znovu." to
        "The prompt is back in the card. Some files are no longer available (%d) — add them again.",

    "Oblíbená zadání" to "Favorite prompts",
    "Uložit jako oblíbené" to "Save as favorite",
    "Vložit oblíbené" to "Insert favorite",
    "Zatím nic uloženého." to "Nothing saved yet.",

    "Tvar i povrch skládá z jedné až čtyř fotek z různých stran: zepředu, zleva, zezadu a zprava." to
        "Builds the shape and surface from one to four photos taken from different sides: front, left, back and right.",
)
