package cz.promptlab.h3video.data

internal val SLOVNIK_SERVER: Map<String, String> = mapOf(

    "Připojuji se k serveru" to "Connecting to the server",
    "Vyznačuji předmět" to "Marking the object",
    "Čistím bubliny na listu" to "Clearing the speech bubbles on the sheet",
    "Ve frontě před tebou: %d" to "Ahead of you in the queue: %d",
    "Namlouvám repliku %d ze %d" to "Voicing line %d of %d",
    "Tahle karta nic negeneruje." to "This card does not generate anything.",
    "Replika %d v panelu %d neexistuje." to "Line %d in panel %d does not exist.",
    "Skládám film z replik" to "Putting the film together from the lines",
    "Úsek %d ze %d" to "Part %d of %d",
    "Claude prochází celý film" to "Claude is going through the whole film",
    "Claude čte list" to "Claude is reading the sheet",
    "Počítám plán úseků" to "Working out the plan of the parts",
    "Načítám knihovnu hlasů" to "Loading the voice library",
    "Upravuji nahrávku %d z %d" to "Adjusting recording %d of %d",
    "Spouštím Higgs" to "Starting Higgs",
    "Higgs namlouvá" to "Higgs is recording",
    "Píšu" to "Writing",
    "Píšu – krok %d" to "Writing – step %d",
    "Čtu – krok %d" to "Reading – step %d",
    "Stahuji ukázku hlasu" to "Downloading the voice sample",
    "Měřím video" to "Measuring the video",

    "Generování na serveru selhalo." to "Generating on the server failed.",
    "Server ComfyUI se mezitím restartoval a rozdělaná úloha se ztratila." to
        "The ComfyUI server restarted in the meantime and the running job was lost.",
    "Server úlohu dokončil, ale nevrátil žádný výsledek." to "The server finished the job but returned no result.",
    "Úlohu už počítač nepamatuje." to "The computer no longer remembers this job.",
    "ComfyUI na počítači neběží. Spusť ho a zkus to znovu." to "ComfyUI is not running on the computer. Start it and try again.",
    "ComfyUI neodpovídá — návrh záběrů teď nejde připravit." to "ComfyUI is not responding, so the shot plan cannot be prepared now.",
    "Návrh záběrů se nepodařilo připravit." to "The shot plan could not be prepared.",
    "Chybí šablona balíku All in One." to "A template of the All in One pack is missing.",

    "List postavy je obrázek — navázat na něj nejde." to "A character sheet is an image, it cannot be continued.",
    "Tahle karta na předchozí úsek navázat neumí. Použij kartu Video: Všechny možnosti › Prodloužit, nebo Navazující záběry." to
        "This card cannot continue the previous part. Use the Video card: All options › Extend, or Continuous shots.",
    "Na předchozí záběr scény „%s“ nejde navázat, chybí jeho uložená data. Vygeneruj ho znovu." to
        "The previous shot of the scene “%s” cannot be continued, its saved data is missing. Generate it again.",
    "Úsek %d nevrátil video — další úsek nemá na co navázat." to "Part %d returned no video, the next part has nothing to continue.",

    "Replika „%s“: reference nemá vybraný hlas." to "Line “%s”: the reference has no voice selected.",
    "Nahrávka repliky „%s“ na počítači není. Namluv ji znovu." to "The recording of the line “%s” is not on the computer. Record it again.",
    "Higgs se na počítači nepodařilo spustit. Zkus to znovu, případně PocketComfy na počítači restartuj." to
        "Higgs did not start on the computer. Try again, or restart PocketComfy on the computer.",
    "Knihovna hlasů na počítači neodpovídá. Zkus to za chvíli znovu." to "The voice library on the computer is not responding. Try again in a while.",
    "Knihovna hlasů neodpovídá — hlasy se ověří až při namlouvání." to
        "The voice library is not responding. The voices will be checked when the lines are recorded.",
    "Drama umí jen hlasy z knihovny. Vyber hlas." to "Drama can only use voices from the library. Choose a voice.",
    "Vyber hlas z knihovny, nebo přidej vlastní vzorek." to "Choose a voice from the library, or add your own sample.",
    "Ukázku hlasu se nepodařilo stáhnout. Hlas nejspíš nemá nahrávku, vyber jiný." to
        "The voice sample could not be downloaded. The voice probably has no recording, choose another one.",

    "Ukázka hlasu na počítači není." to
        "There is no sample of this voice on the computer.",
    "Tenhle hlas v knihovně hlasů není. Vyber jiný." to
        "This voice is not in the voice library. Choose another one.",
    "Higgs už běží." to
        "Higgs is already running.",
    "Higgs se právě spouští." to
        "Higgs is starting.",
    "Higgs na tomhle počítači není nainstalovaný." to
        "Higgs is not installed on this computer.",
    "Higgs nespustil PocketComfy, proto ho odsud nejde vypnout." to
        "PocketComfy did not start Higgs, so it cannot be stopped from here.",
    "Higgs je vypnutý, grafika je volná." to
        "Higgs is off, the graphics card is free.",
    "Drama 3 potřebuje ComfyUI na stejném počítači jako server PocketComfy." to
        "Drama 3 needs ComfyUI on the same computer as the PocketComfy server.",
    "Hlas nemá přepis své nahrávky a Drama 3 ho potřebuje. Vyber jiný hlas, nebo repliku namluv Higgsem." to
        "The voice has no transcript of its recording and Drama 3 needs one. Choose another voice, or voice the line with Higgs.",
    "Na počítači je volných jen %s GB paměti, Drama 3 potřebuje aspoň %s GB. Zavři na něm velké programy a zkus to znovu." to
        "The computer has only %s GB of free memory, Drama 3 needs at least %s GB. Close large programs on it and try again.",
    "Replika je prázdná. Napiš, co má postava říct." to
        "The line is empty. Write what the character should say.",
    "Namlouvání je zastavené." to
        "Voicing was stopped.",
    "Drama 3 repliku nenamluvila. Zkus to znovu." to
        "Drama 3 did not voice the line. Try again.",
    "Na počítači chybí program ffmpeg, bez něj nahrávku nejde dokončit. Nainstaluj ho a PocketComfy restartuj." to
        "The ffmpeg program is missing on the computer; the recording cannot be finished without it. Install it and restart PocketComfy.",
    "Drama 3 repliku nestihla namluvit do 15 minut. Zkus kratší text." to
        "Drama 3 did not voice the line within 15 minutes. Try a shorter text.",
    "Tohle namlouvání už počítač nezná. Namluv repliku znovu." to
        "The computer no longer knows this voicing job. Voice the line again.",
    "Nahrávka ještě není hotová." to
        "The recording is not ready yet.",

    "Claude není zapnutý" to "Claude is not turned on",

    "Claude nestihl odpovědět do %d s" to "Claude did not answer within %d s",
    "Claude teď píše jiné zadání, zkus to za chvíli" to "Claude is writing another request, try again in a while",
    "Claude Code na tomto počítači není nainstalovaný" to "Claude Code is not installed on this computer",
    "Claude Code nejde spustit" to "Claude Code cannot be started",
    "Claude neodpověděl" to "Claude did not answer",
    "Claude vrátil nečekanou odpověď" to "Claude returned an unexpected answer",
    "chyba na počítači" to "an error on the computer",
    "obrázek %d nejde přečíst" to "picture %d cannot be read",
    "obrázek %d je příliš velký" to "picture %d is too large",
    "obrázek %s na počítači není" to "picture %s is not on the computer",
    "místní model na počítači není" to "the local model is not on the computer",
    "místní model neodpověděl" to "the local model did not answer",
    "místní model nestihl odpovědět včas" to "the local model did not answer in time",
    "místní model zadání odmítl" to "the local model rejected the request",
    "místní model odpověď nedopsal" to "the local model did not finish the answer",
    "místní model se nepodařilo načíst" to "the local model could not be loaded",
    "místní model nenaběhl včas" to "the local model did not start in time",
    "grafika teď generuje v ComfyUI" to "the graphics card is generating in ComfyUI right now",
    "na počítači běží hra, místní model se teď nespustí (grafiku má hra)" to
        "a game is running on the computer, the local model will not start now (the game uses the graphics card)",
    "na grafice je volných jen %s GB, model potřebuje %s GB" to "only %s GB is free on the graphics card, the model needs %s GB",
    "Claude list nepřečetl, četl ho místní model. Důvod: %s" to "Claude did not read the sheet, the local model did. Reason: %s",

    "Storyboard se nepodařilo otevřít (obrázek nejde přečíst)." to "The storyboard could not be opened (the image is unreadable).",
    "Video „%s“ na počítači není." to "The video “%s” is not on the computer.",
    "Video se nepodařilo změřit. Soubor nejspíš není video, nebo na počítači chybí program ffmpeg." to
        "The video could not be measured. The file is probably not a video, or the ffmpeg program is missing on the computer.",
    "Fotku se nepodařilo najít. Přilož ji znovu." to "The photo could not be found. Attach it again.",
    "Fotku nebo označené místo se nepodařilo přečíst. Přilož fotku znovu." to
        "The photo or the marked area could not be read. Attach the photo again.",

    "Claude na počítači není nainstalovaný, proto teď psát nemůže. Připoj ho, nebo přepni psaní na místní model." to "Claude is not installed on the computer, so it cannot write now. Connect it, or switch the writing to the local model.",
    "Claude na počítači není přihlášený, proto teď psát nemůže. Přihlas ho, nebo přepni psaní na místní model." to "Claude is not signed in on the computer, so it cannot write now. Sign it in, or switch the writing to the local model.",
    "Claude má vyčerpaný limit. Zkus to později, nebo přepni psaní na místní model." to "Claude's usage limit is used up. Try again later, or switch the writing to the local model.",
    "Claude má vyčerpaný limit, obnoví se %s. Zkus to potom, nebo přepni psaní na místní model." to "Claude's usage limit is used up, it resets %s. Try again then, or switch the writing to the local model.",
    "Claude nestihl odpovědět do %s minut. Zkus to znovu, nebo přepni psaní na místní model." to "Claude did not answer within %s minutes. Try again, or switch the writing to the local model.",
    "Claude teď neodpověděl. Zkus to znovu, nebo přepni psaní na místní model." to "Claude did not answer now. Try again, or switch the writing to the local model.",
    "Claude nenapsal úplný plán. Zkus to znovu, příběh zjednoduš, nebo přepni psaní na místní model." to "Claude did not write a complete plan. Try again, make the story simpler, or switch the writing to the local model.",
    "Claude větu opravy nepřeložil. Zkus ji napsat jinak." to "Claude did not translate the correction. Try wording it differently.",
    "Neznámá volba, kdo má plán napsat. Vyber Clauda, nebo místní model." to "Unknown choice of who writes the plan. Choose Claude or the local model.",
    "Plán pojmenoval postavy jinak, fotku nemá komu dát: %s. Napiš jejich jména do příběhu a zkus to znovu." to
        "The plan named the characters differently, there is no one to give the photo to: %s. Write their names in the story and try again.",
    "Chybí plán storyboardu. Nejdřív ho nech navrhnout." to "The storyboard plan is missing. Have it drafted first.",
    "Zadání storyboardu smí mít nejvýš %s znaků." to "The storyboard brief can have at most %s characters.",

    "Postav může být nejvýš %s. Některou uber, nebo ji nech jen v příběhu bez vlastní fotky." to
        "There can be at most %s characters. Remove one, or leave them only in the story without their own photo.",
    "Příběh má víc než %s postav a tolik se jich na list nevejde. Zjednoduš zadání." to
        "The story has more than %s characters and they do not fit on the sheet. Make the brief simpler.",
    "Scénář se nepodařilo napsat souvisle. Zkus to znovu, nebo zadání zjednoduš." to
        "The script did not come out consistent. Try again, or make the brief simpler.",
    "Plán políček se nepodařilo napsat celý. Zkus to znovu." to
        "The panel plan was not written completely. Try again.",
    "Větu opravy se nepodařilo přeložit. Zkus ji napsat jinak." to
        "The correction could not be translated. Try wording it differently.",
    "Počítači to trvá moc dlouho (přes %s minut), krok jsem ukončila. Zkus to znovu, případně s kratším zadáním." to
        "The computer is taking too long (over %s minutes), the step was stopped. Try again, perhaps with a shorter brief.",
    "Místní model na počítači neodpověděl správně. Zkus to znovu; důvod je v logu serveru na počítači." to
        "The local model on the computer did not answer properly. Try again; the reason is in the server log on the computer.",
    "Místní model napsal políčka anglicky i na druhý pokus. Zkus to znovu." to
        "The local model wrote the panels in English even on the second attempt. Try again.",
    "Chybí zadání storyboardu." to
        "The storyboard brief is missing.",
    "Zadání je moc dlouhé (%s znaků). Nejvýš jich smí být %s, zkrať ho prosím." to
        "The brief is too long (%s characters). At most %s are allowed, please shorten it.",
    "Počet políček musí být 4, 6 nebo 9." to
        "The number of panels must be 4, 6 or 9.",
    "Scénář storyboardu není úplný. Nech storyboard navrhnout znovu." to
        "The storyboard script is not complete. Have the storyboard drafted again.",
    "Plán storyboardu není úplný. Nech ho navrhnout znovu." to
        "The storyboard plan is not complete. Have it drafted again.",
    "Napiš, co se má v políčku změnit." to
        "Write what should change in the panel.",
    "Rozdělaný krok už na počítači není (server na počítači se mezitím restartoval, nebo výsledek vypršel). Spusť ho znovu." to
        "The step in progress is no longer on the computer (the server restarted in the meantime, or the result expired). Start it again.",
    "Tenhle krok storyboardu počítač nezná. Aktualizuj na něm PocketComfy." to
        "The computer does not know this storyboard step. Update PocketComfy on it.",
    "Na počítači čeká moc rozdělaných kroků storyboardu. Zkus to za chvíli." to
        "Too many storyboard steps are waiting on the computer. Try again in a while.",
    "Na počítači se krok nepovedl. Důvod je v logu serveru na počítači." to
        "The step failed on the computer. The reason is in the server log on the computer.",
    "Zrušeno." to
        "Cancelled.",

    "Napiš děj, ze kterého má storyboard vzniknout." to "Write the story the storyboard should be made from.",
    "Napiš nejdřív aspoň pár slov zadání." to "Write at least a few words of the prompt first.",
)
