package cz.promptlab.h3video.data

internal val SLOVNIK_NASTAVENI: Map<String, String> = mapOf(

    "Připojení" to "Connection",
    "Psaní a AI" to "Writing and AI",
    "Modely a server" to "Models and server",
    "Počítač" to "Computer",
    "Kvalita videa" to "Video quality",
    "Data a ukládání" to "Data and saving",
    "Zpět na Nastavení" to "Back to Settings",
    "Jazyk podle telefonu" to "Language as on phone",

    "Adresa počítače chybí" to "Computer address is missing",
    "Připojeno · %s" to "Connected · %s",
    "Neodpovídá · %s" to "Not responding · %s",
    "Velké i přes data" to "Large files on mobile data too",
    "Velké jen na Wi-Fi" to "Large files on Wi-Fi only",
    "ukládá vše" to "saves everything",
    "ukládáš ručně" to "you save manually",
    "Appka spadla · výpis pro vývojáře" to "The app crashed · report for the developer",
    "Stahuji novou verzi…" to "Downloading the new version…",
    "Nová verze %s" to "New version %s",
    "Verze %s · aktuální" to "Version %s · up to date",
    "Verze %s" to "Version %s",
    "Serveru něco chybí" to "The server is missing something",
    "Server má vše" to "The server has everything",
    "Model z workflow" to "Model from the workflow",
    "Grafika a její paměť" to "Graphics card and its memory",
    "Píše Claude" to "Claude writes",
    "Píše místní model" to "Local model writes",
    "Píše záložní model" to "Backup model writes",

    "Kdo píše storyboard a prompty" to "Who writes the storyboard and prompts",
    "Nejlepší výsledek. Čerpá tvé předplatné Claude." to "Best results. Uses your Claude subscription.",
    "Místní model" to "Local model",
    "Zdarma, běží na tvém počítači." to "Free, runs on your computer.",
    "Placený" to "Paid",
    "Zdarma" to "Free",
    "Stáhnout v Modely" to "Download in Models",
    "Claude Code na počítači není. Návod je v INSTALACE.md." to "Claude Code is not on the computer. See INSTALACE.md.",
    "Claude Code není přihlášený. Na počítači spusť „claude“ a přihlas se." to
        "Claude Code is not signed in. Run “claude” on the computer and sign in.",
    "Místní model teď nejde použít." to "The local model can't be used right now.",
    "Počítač neodpovídá." to "The computer is not responding.",
    "Zjišťuji na počítači…" to "Checking the computer…",
    "Na počítači je starší PocketComfy. Aktualizuj ho, pak půjde vybrat." to
        "The computer has an older PocketComfy. Update it to make this choice available.",
    "Teď píše: Claude" to "Now writing: Claude",
    "Teď píše: místní model" to "Now writing: local model",
    "Teď píše: nikdo z nich, prompty napíše jednodušší záložní model v ComfyUI." to
        "Now writing: neither, a simpler backup model in ComfyUI writes the prompts.",
    "Počítač neodpovídá, kdo píše, se ukáže po připojení." to "The computer is not responding; who writes shows up once it connects.",
    "Volbu se nepodařilo uložit na počítači. Zkus to znovu." to "The choice could not be saved on the computer. Try again.",
    "Prompty píše: záložní model v ComfyUI" to "Prompts by: backup model in ComfyUI",

    "Místní model není stažený. Stáhni ho na stránce Modely (Pisatel filmu)." to
        "The local model is not downloaded. Download it on the Models page (Film writer).",
    "Chybí program llama-server. Stáhni Pisatele filmu znovu na stránce Modely." to
        "The llama-server program is missing. Download the Film writer again on the Models page.",
    "Místní model tahle verze serveru neumí." to "This server version can't run the local model.",
    "Grafická karta má málo paměti (%d GB, model potřebuje asi %d GB)." to
        "The graphics card has too little memory (%d GB, the model needs about %d GB).",
    "Paměť grafické karty nejde zjistit (chybí nvidia-smi), místní model se nezapne." to
        "The graphics card memory can't be read (nvidia-smi is missing), so the local model won't start.",
    "Vybráno automaticky podle počítače. Ťuknutím na kartu volbu uložíš." to
        "Chosen automatically by the computer. Tap a card to save your choice.",
    "Volba platí jen do restartu serveru, na počítači se nepodařilo zapsat nastavení." to
        "The choice only lasts until the server restarts; the settings could not be written on the computer.",
    "V Nastavení je vybraný místní model, ale teď nejde použít (stáhni ho na stránce Modely, nebo vyber Clauda). Claude se nevolá." to
        "The local model is selected in Settings but can't be used right now (download it on the Models page, or choose Claude). Claude is not used.",
)
