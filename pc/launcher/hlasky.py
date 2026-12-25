

class Txt(str):

    def __new__(cls, cs, en=None):
        o = super().__new__(cls, cs)
        o.en = str(cs) if en is None else str(en)
        return o

    def zkrat(self, n):
        return Txt(self[:n], self.en[:n])


def en(x):
    return getattr(x, "en", None) or str(x)


HLASKY = {
    "velky": ("Zadání nebo soubor je prázdný, nebo moc velký. Zkus kratší nebo menší.",
              "The request or file is empty or too large. Try a shorter or smaller one."),
    "json": ("Počítač požadavku nerozuměl. Zkus to znovu, případně aktualizuj appku.",
             "The computer did not understand the request. Try again, or update the app."),
    "neznama_cesta": ("Tohle počítač ještě neumí. Aktualizuj na něm PocketComfy.",
                      "The computer cannot do this yet. Update PocketComfy on it."),
    "comfy_neodpovida": ("ComfyUI neodpovídá. Zkontroluj, že na počítači běží.",
                         "ComfyUI is not responding. Check that it is running on the computer."),
    "sluzba_neodpovida": ("Část programu na počítači teď neodpovídá. Zkus to za chvíli znovu, případně PocketComfy na počítači restartuj.",
                          "A part of the program on the computer is not responding right now. Try again in a while, or restart PocketComfy on the computer."),
    "server_startuje": ("Počítač se teprve spouští. Zkus to za chvíli znovu.", "The computer is still starting. Try again in a while."),
    "vystupy_neznam": ("ComfyUI na počítači neběží, proto teď nejde najít hotové soubory. Spusť ho a zkus to znovu.",
                       "ComfyUI is not running on the computer, so finished files cannot be found now. Start it and try again."),
    "vstupy_neznam": ("Počítač nepoznal, kam ComfyUI ukládá vstupní soubory. Spusť ComfyUI s celou cestou ke vstupní složce.",
                      "The computer could not tell where ComfyUI keeps its input files. Start ComfyUI with the full path to the input folder."),
    "jen_na_pc": ("Tohle jde udělat jen přímo na počítači, v prohlížeči na adrese http://127.0.0.1:{port}.",
                  "This can only be done directly on the computer, in a browser at http://127.0.0.1:{port}."),
    "token_tvar": ("Token {sluzba} nevypadá správně. Zkopíruj ho celý, bez mezer.",
                   "The {sluzba} token does not look right. Copy it whole, without spaces."),
    "token_hf": ("Hugging Face token nepřijal. Zkontroluj, že je celý a platný.",
                 "Hugging Face rejected the token. Check that it is complete and valid."),
    "soubor_neni": ("Tenhle soubor už na počítači není.", "This file is no longer on the computer."),
    "nahled_nejde": ("Náhled souboru nejde vytvořit.", "The preview of this file cannot be created."),
    "chat_prazdny": ("Napiš nejdřív zprávu.", "Write a message first."),
    "chat_ceka": ("Počítač právě generuje obrázek nebo video. Chat počká, až doběhne.",
                  "The computer is generating an image or a video. The chat waits until it finishes."),
    "chat_neznamy_model": ("Tenhle model chatu počítač nezná. Vyber jiný.", "The computer does not know this chat model. Choose another one."),
    "chat_bez_llama": ("Na počítači chybí program pro chat. Stáhni ho na stránce Modely u karty Chat.",
                       "The chat program is missing on the computer. Download it on the Models page, at the Chat card."),
    "chat_bez_modelu": ("Model {nazev} na počítači není. Stáhni ho na stránce Modely u karty Chat.",
                        "The model {nazev} is not on the computer. Download it on the Models page, at the Chat card."),
    "chat_nespusten": ("Model chatu se na počítači nespustil, nejspíš nemá dost volné paměti. Zavři velké programy a zkus to znovu.",
                       "The chat model did not start on the computer, it probably lacks free memory. Close large programs and try again."),
    "chat_pomaly": ("Model chatu se nenačetl včas. Zkus to za chvíli znovu.",
                    "The chat model did not load in time. Try again in a while."),
    "chat_selhal": ("Počítač odpověď nedokončil. Zkus to znovu.", "The computer did not finish the answer. Try again."),
    "chat_ztracena": ("Odpověď už na počítači není. Pošli zprávu znovu.", "The answer is no longer on the computer. Send the message again."),
    "hlas_ukazka": ("Ukázka hlasu na počítači není.", "There is no sample of this voice on the computer."),
    "hlas_neni": ("Tenhle hlas v knihovně hlasů není. Vyber jiný.", "This voice is not in the voice library. Choose another one."),
    "higgs_bezi": ("Higgs už běží.", "Higgs is already running."),
    "higgs_startuje": ("Higgs se právě spouští.", "Higgs is starting."),
    "higgs_neni": ("Higgs na tomhle počítači není nainstalovaný.", "Higgs is not installed on this computer."),
    "higgs_nejde": ("Higgs se na počítači nepodařilo spustit. Zkus to znovu, případně PocketComfy na počítači restartuj.",
                    "Higgs did not start on the computer. Try again, or restart PocketComfy on the computer."),
    "higgs_cizi": ("Higgs nespustil PocketComfy, proto ho odsud nejde vypnout.",
                   "PocketComfy did not start Higgs, so it cannot be stopped from here."),
    "higgs_vypnut": ("Higgs je vypnutý, grafika je volná.", "Higgs is off, the graphics card is free."),
    "drama_comfy": ("Drama 3 potřebuje ComfyUI na stejném počítači jako server PocketComfy.",
                    "Drama 3 needs ComfyUI on the same computer as the PocketComfy server."),
    "drama_prepis": ("Hlas nemá přepis své nahrávky a Drama 3 ho potřebuje. Vyber jiný hlas, nebo repliku namluv Higgsem.",
                     "The voice has no transcript of its recording and Drama 3 needs one. Choose another voice, or voice the line with Higgs."),
    "drama_ram": ("Na počítači je volných jen {ma} GB paměti, Drama 3 potřebuje aspoň {chce} GB. Zavři na něm velké programy a zkus to znovu.",
                  "The computer has only {ma} GB of free memory, Drama 3 needs at least {chce} GB. Close large programs on it and try again."),
    "drama_prazdna": ("Replika je prázdná. Napiš, co má postava říct.", "The line is empty. Write what the character should say."),
    "drama_zruseno": ("Namlouvání je zastavené.", "Voicing was stopped."),
    "drama_selhala": ("Drama 3 repliku nenamluvila. Zkus to znovu.", "Drama 3 did not voice the line. Try again."),
    "drama_ffmpeg": ("Na počítači chybí program ffmpeg, bez něj nahrávku nejde dokončit. Nainstaluj ho a PocketComfy restartuj.",
                     "The ffmpeg program is missing on the computer; the recording cannot be finished without it. Install it and restart PocketComfy."),
    "drama_pomala": ("Drama 3 repliku nestihla namluvit do 15 minut. Zkus kratší text.",
                     "Drama 3 did not voice the line within 15 minutes. Try a shorter text."),
    "drama_uloha": ("Tohle namlouvání už počítač nezná. Namluv repliku znovu.", "The computer no longer knows this voicing job. Voice the line again."),
    "drama_ceka": ("Nahrávka ještě není hotová.", "The recording is not ready yet."),
    "diktat_ffmpeg": ("Na počítači chybí program ffmpeg, bez něj diktování přepsat nejde. Nainstaluj ho a PocketComfy restartuj.",
                      "The ffmpeg program is missing on the computer; dictation cannot be transcribed without it. Install it and restart PocketComfy."),
    "diktat_prepis": ("Přepis diktování se na počítači nepovedl. Zkus to znovu.", "Transcribing the dictation failed on the computer. Try again."),
    "diktat_oprava": ("Oprava textu se na počítači nepovedla. Text zůstal, jak byl.", "Correcting the text failed on the computer. The text stayed as it was."),
    "text_prazdny": ("Text je prázdný.", "The text is empty."),
    "stah_selhalo": ("Stahování selhalo. Zkus to znovu.", "The download failed. Try again."),
    "stah_pokusy": ("Soubor se nepodařilo stáhnout ani na {n}. pokus. Zkontroluj internet v počítači a zkus to znovu.",
                    "The file could not be downloaded after {n} attempts. Check the computer's internet connection and try again."),
    "stah_misto": ("Na disku je málo místa: volných je {volno} GB, potřeba je {chce} GB. Uvolni místo a zkus to znovu.",
                   "There is not enough disk space: {volno} GB free, {chce} GB needed. Free some space and try again."),
    "stah_pristup": ("Zdroj stažení odmítl. Na stránce modelu nejspíš musíš potvrdit licenci a do Nastavení vložit svůj token.",
                     "The source refused the download. You probably have to accept the license on the model page and enter your token in Settings."),
    "stah_neni": ("Soubor už na zdroji není. Aktualizuj PocketComfy na počítači.",
                  "The file is no longer at the source. Update PocketComfy on the computer."),
    "stah_jiny": ("Stažený soubor je poškozený nebo jiný, než má být, proto je smazaný. Zkus to znovu, případně aktualizuj PocketComfy.",
                  "The downloaded file is damaged or different from what it should be, so it was deleted. Try again, or update PocketComfy."),
    "sb_claude_neni": ("Claude na počítači není nainstalovaný, proto teď psát nemůže. Připoj ho, nebo přepni psaní na místní model.",
                       "Claude is not installed on the computer, so it cannot write now. Connect it, or switch the writing to the local model."),
    "sb_claude_prihlasit": ("Claude na počítači není přihlášený, proto teď psát nemůže. Přihlas ho, nebo přepni psaní na místní model.",
                            "Claude is not signed in on the computer, so it cannot write now. Sign it in, or switch the writing to the local model."),
    "sb_claude_limit": ("Claude má vyčerpaný limit. Zkus to později, nebo přepni psaní na místní model.",
                        "Claude's usage limit is used up. Try again later, or switch the writing to the local model."),
    "sb_claude_limit_obnova": ("Claude má vyčerpaný limit, obnoví se {obnova}. Zkus to potom, nebo přepni psaní na místní model.",
                               "Claude's usage limit is used up, it resets {obnova}. Try again then, or switch the writing to the local model."),
    "sb_claude_cas": ("Claude nestihl odpovědět do {n} minut. Zkus to znovu, nebo přepni psaní na místní model.",
                      "Claude did not answer within {n} minutes. Try again, or switch the writing to the local model."),
    "sb_claude_chyba": ("Claude teď neodpověděl. Zkus to znovu, nebo přepni psaní na místní model.",
                        "Claude did not answer now. Try again, or switch the writing to the local model."),
    "sb_claude_plan": ("Claude nenapsal úplný plán. Zkus to znovu, příběh zjednoduš, nebo přepni psaní na místní model.",
                       "Claude did not write a complete plan. Try again, make the story simpler, or switch the writing to the local model."),
    "sb_claude_preklad": ("Claude větu opravy nepřeložil. Zkus ji napsat jinak.", "Claude did not translate the correction. Try wording it differently."),
    "sb_postav": ("Postav může být nejvýš {n}. Některou uber, nebo ji nech jen v příběhu bez vlastní fotky.",
     "There can be at most {n} characters. Remove one, or leave them only in the story without their own photo."),
    "sb_postav_pribeh": ("Příběh má víc než {n} postav a tolik se jich na list nevejde. Zjednoduš zadání.",
     "The story has more than {n} characters and they do not fit on the sheet. Make the brief simpler."),
    "sb_scenar": ("Scénář se nepodařilo napsat souvisle. Zkus to znovu, nebo zadání zjednoduš.",
     "The script did not come out consistent. Try again, or make the brief simpler."),
    "sb_plan": ("Plán políček se nepodařilo napsat celý. Zkus to znovu.",
     "The panel plan was not written completely. Try again."),
    "sb_preklad": ("Větu opravy se nepodařilo přeložit. Zkus ji napsat jinak.",
     "The correction could not be translated. Try wording it differently."),
    "sb_cas": ("Počítači to trvá moc dlouho (přes {n} minut), krok jsem ukončila. Zkus to znovu, případně s kratším zadáním.",
     "The computer is taking too long (over {n} minutes), the step was stopped. Try again, perhaps with a shorter brief."),
    "sb_model": ("Místní model na počítači neodpověděl správně. Zkus to znovu; důvod je v logu serveru na počítači.",
     "The local model on the computer did not answer properly. Try again; the reason is in the server log on the computer."),
    "sb_anglicky": ("Místní model napsal políčka anglicky i na druhý pokus. Zkus to znovu.",
     "The local model wrote the panels in English even on the second attempt. Try again."),
    "sb_bez_zadani": ("Chybí zadání storyboardu.",
     "The storyboard brief is missing."),
    "sb_dlouhe": ("Zadání je moc dlouhé ({n} znaků). Nejvýš jich smí být {nejvys}, zkrať ho prosím.",
     "The brief is too long ({n} characters). At most {nejvys} are allowed, please shorten it."),
    "sb_pocet": ("Počet políček musí být 4, 6 nebo 9.",
     "The number of panels must be 4, 6 or 9."),
    "sb_scenar_neuplny": ("Scénář storyboardu není úplný. Nech storyboard navrhnout znovu.",
     "The storyboard script is not complete. Have the storyboard drafted again."),
    "sb_plan_neuplny": ("Plán storyboardu není úplný. Nech ho navrhnout znovu.",
     "The storyboard plan is not complete. Have it drafted again."),
    "sb_bez_vety": ("Napiš, co se má v políčku změnit.",
     "Write what should change in the panel."),
    "sb_krok_neni": ("Rozdělaný krok už na počítači není (server na počítači se mezitím restartoval, nebo výsledek vypršel). Spusť ho znovu.",
     "The step in progress is no longer on the computer (the server restarted in the meantime, or the result expired). Start it again."),
    "sb_krok_neznamy": ("Tenhle krok storyboardu počítač nezná. Aktualizuj na něm PocketComfy.",
     "The computer does not know this storyboard step. Update PocketComfy on it."),
    "sb_moc_kroku": ("Na počítači čeká moc rozdělaných kroků storyboardu. Zkus to za chvíli.",
     "Too many storyboard steps are waiting on the computer. Try again in a while."),
    "sb_spadl": ("Na počítači se krok nepovedl. Důvod je v logu serveru na počítači.",
     "The step failed on the computer. The reason is in the server log on the computer."),
    "sb_zruseno": ("Zrušeno.",
     "Cancelled."),
    "sb_pisatel": ("Neznámá volba, kdo má plán napsat. Vyber Clauda, nebo místní model.",
                   "Unknown choice of who writes the plan. Choose Claude or the local model."),
    "pisar_volba": ("Neznámá volba pisatele. Vyber Clauda, nebo místní model.", "Unknown writer choice. Choose Claude or the local model."),
}


class Chyba(ValueError):

    def __init__(self, klic, **hodnoty):
        self.klic = klic
        self.text = hl(klic, **hodnoty)
        super().__init__(str(self.text))


def hl(klic, **hodnoty):
    cs, e = HLASKY[klic]
    return Txt(cs.format(**hodnoty), e.format(**{k: en(v) for k, v in hodnoty.items()}))


def obe(klic, text):
    e = getattr(text, "en", None)
    return {klic: str(text), klic + "_en": e}
