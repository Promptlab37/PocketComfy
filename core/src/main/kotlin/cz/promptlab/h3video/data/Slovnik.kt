package cz.promptlab.h3video.data

object Slovnik {

    val EN: Map<String, String> by lazy { ZAKLAD + SLOVNIK_A + SLOVNIK_B + SLOVNIK_C + SLOVNIK_D + SLOVNIK_E + SLOVNIK_F + SLOVNIK_G + SLOVNIK_H + SLOVNIK_I + SLOVNIK_POCITAC + SLOVNIK_KONCEPTY + SLOVNIK_NASTAVENI + SLOVNIK_SB_MISTNE + SLOVNIK_ASISTENT + SLOVNIK_SERVER }

    private val ZAKLAD: Map<String, String> = mapOf(
        "Vybrat" to "Select",
        "Vybráno: %d" to "Selected: %d",
        "Zrušit výběr" to "Cancel selection",
        "Vybrat vše zobrazené" to "Select all shown",
        "Odznačit vše" to "Deselect all",
        "Smazat (%d)" to "Delete (%d)",
        "Odstraněno: %d" to "Deleted: %d",
        "Smazat vybrané položky?" to "Delete selected items?",
        "Počet položek: %d. Odstraní se kopie v aplikaci. Soubory uložené do telefonu zůstanou zachované." to
            "Items: %d. Copies in the app will be deleted. Files saved to your phone will be kept.",
        "Některé položky se nepodařilo odstranit." to "Some items could not be deleted.",
        "Některé položky se nepodařilo obnovit. Zkuste Vrátit znovu." to "Some items could not be restored. Try Undo again.",
        "Táhni kamerou kolem objektu — blíž je detail, dál celek" to
            "Drag the camera around the subject — closer is a close-up, further a wide shot",
        "Objekt je čelem dolů, k tobě. Pohled zprava je proto vlevo — je to jeho pravá strana, ne tvoje." to
            "The subject faces down, towards you. The right-side view therefore sits on the left — it is the subject's right, not yours.",
        "Jak vysoko" to
            "How high",
        "Pokračuj s videem" to "Continue with the video",
        "Zvětšit video" to "Upscale the video",

        "Úhel kamery" to "Camera angle",
        "Úhel" to "Angle",
        "Tentýž objekt z jiné strany — 96 pevných póz, bez psaní" to "The same subject from another side — 96 fixed poses, no typing",
        "Vyber fotku, ze které se má udělat jiný úhel." to "Pick the photo you want seen from another angle.",
        "zepředu" to "front",
        "zprava zepředu" to "front right",
        "zprava" to "right",
        "zprava zezadu" to "back right",
        "zezadu" to "back",
        "zleva zezadu" to "back left",
        "zleva" to "left",
        "zleva zepředu" to "front left",
        "podhled" to "low angle",
        "v úrovni očí" to "eye level",
        "mírný nadhled" to "slightly above",
        "nadhled" to "high angle",
        "detail" to "close-up",
        "polocelek" to "medium shot",
        "celek" to "wide shot",
        "Postava nebo předmět, na který se chceš podívat z jiné strany" to "The person or object you want to see from another side",
        "Fotka pro nový úhel" to "Photo for the new angle",
        "Kde má být kamera" to "Where the camera should be",
        "Osm směrů dokola, čtyři výšky, tři odstupy" to "Eight directions around, four heights, three distances",
        "Směr" to "Direction",
        "Výška" to "Height",
        "Odstup" to "Distance",
        "Síla přesunu" to "Move strength",
        "Níž než 1 posune pohled míň, ale drží líp podobu předlohy." to "Below 1 the view moves less but keeps the original likeness better.",
        "Zadání pro model" to "Prompt sent to the model",
        "Otáčím pohled" to "Turning the view",
        "Qwen Image 2.1 — nový úhel kamery" to "Qwen Image 2.1 — new camera angle",
        "Nový úhel kamery" to "New camera angle",
        "Otočit pohled" to "Turn the view",

        "Qwen Image 2.1" to "Qwen Image 2.1",
        "Nový 7B model pro přesné úpravy, text a věrnost lidí i výrobků. Umí až 10 obrázků a průhledné RGBA, ale potřebuje nejnovější ComfyUI. Výzkumná licence dovoluje bez zvláštního souhlasu jen nekomerční použití." to
            "A new 7B model for precise edits, typography, and faithful people and products. It supports up to 10 images and transparent RGBA, but needs the latest ComfyUI. Its research license permits only non-commercial use without a separate agreement.",
        "Obrázek 1 je vždy ten, který se upravuje" to "Image 1 is always the image being edited",
        "Obrázek 1 — upravovaný" to "Image 1 — edit target",
        "Další předlohy" to "Additional references",
        "Až 9 referencí navíc; v zadání je označ <image2> až <image10>" to
            "Up to 9 more references; identify them as <image2> through <image10> in the prompt",
        "Obrázek %d" to "Image %d",
        "Přidat obrázek %d" to "Add image %d",
        "První obrázek určuje velikost výsledku. Ostatní mohou mít jiný poměr stran." to
            "The first image sets the output size. Other references may use a different aspect ratio.",
        "Ponech člověka z <image1> a obleč mu bundu z <image2>" to
            "Keep the person from <image1> and dress them in the jacket from <image2>",
        "Nativní 2K, více předloh a průhledné RGBA" to
            "Native 2K, multiple references, and transparent RGBA",
        "Oficiální workflow začíná na 25. Pro maximum detailu použij 40–50." to
            "The official workflow starts at 25. Use 40–50 for maximum detail.",
        "Velikost referencí" to "Reference size",
        "Původní velikost" to "Original size",
        "1024 px — doporučeno" to "1024 px — recommended",
        "2048 px — maximum" to "2048 px — maximum",
        "1024 px je oficiální výchozí hodnota. 2K zachová víc detailu, ale spotřebuje výrazně víc paměti." to
            "1024 px is the official default. 2K preserves more detail but uses substantially more memory.",
        "Průhledné pozadí (RGBA)" to "Transparent background (RGBA)",
        "Přidá do zadání výslovný pokyn k alfa kanálu. Výsledek zůstane PNG." to
            "Adds an explicit alpha-channel instruction to the prompt. The result stays a PNG.",
        "cache %s · %s" to "cache %s · %s",
        "KV cache" to "KV cache",
        "Qwen si reference spočítá jednou a používá je ve všech krocích" to
            "Qwen computes the references once and reuses them at every step",
        "Kam uložit cache" to "Where to store the cache",
        "Přesnost cache" to "Cache precision",
        "Automaticky" to "Automatic",
        "Operační paměť" to "System memory",
        "Vypnout cache" to "Disable cache",
        "Plná přesnost" to "Full precision",
        "INT8 — poloviční cache" to "INT8 — half-size cache",
        "INT4 — čtvrtinová cache" to "INT4 — quarter-size cache",
        "Automaticky je nejbezpečnější. INT8 cache zabere polovinu, INT4 čtvrtinu, ale může lehce snížit přesnost úpravy. Vypnutí cache šetří paměť za cenu pomalejšího běhu." to
            "Automatic is safest. INT8 halves the cache and INT4 quarters it, but may slightly reduce edit accuracy. Disabling the cache saves memory at the cost of a slower run.",
        "Vylepšovač je vypnutý: u více předloh napiš do zadání <image1>, <image2>…, ať model ví, z které má co převzít." to
            "The enhancer is off: with several references, write <image1>, <image2>… in the prompt so the model knows what to take from which.",
        "Kódování referencí ve 2K bere výrazně víc paměti. Když dojde VRAM nebo RAM, vrať 1024 px a cache dej na INT8." to
            "Encoding references at 2K uses substantially more memory. If VRAM or RAM runs out, return to 1024 px and set the cache to INT8.",

        "Knihovna obsahu" to "Content library",
        "v aplikaci" to "in the app",
        "Hledat název, zadání nebo seed…" to "Search titles, prompts or seeds…",
        "Oblíbené" to "Favorites",
        "Řazení" to "Sort order",
        "Nejnovější" to "Newest first",
        "Nejstarší" to "Oldest first",
        "Podle názvu" to "By name",
        "Zobrazit seznam" to "Show list",
        "Zobrazit mřížku" to "Show grid",
        "Prostor pro vaše nápady" to "A home for your ideas",
        "Videa, obrázky, hudba i 3D modely na jednom místě. Hotové výstupy tu zůstanou dostupné i bez serveru." to
            "Videos, images, music and 3D models in one place. Finished creations stay available even when your server is offline.",
        "Vytvořit první obsah" to "Create your first content",
        "Vyberte si to nejlepší" to "Keep your best work close",
        "Žádné odpovídající výstupy" to "No matching creations",
        "Označte výstupy hvězdičkou a budete je mít vždy po ruce." to "Star your creations to find them quickly here.",
        "Zkuste jiné hledání nebo zrušte filtry." to "Try another search or clear the filters.",
        "Zobrazit vše" to "Show all",
        "Výstup odstraněn" to "Creation removed",
        "Odstranit výstup?" to "Remove this creation?",
        "Odstraní se kopie v aplikaci. Soubory uložené do telefonu zůstanou zachované." to
            "This removes the copy in the app. Files exported to your phone will be kept.",
        "Odstranit" to "Remove",
        "Odebrat z oblíbených" to "Remove from favorites",
        "Přidat do oblíbených" to "Add to favorites",
        "Akce výstupu" to "Creation actions",
        "Přejmenovat" to "Rename",
        "Kopírovat zadání" to "Copy prompt",
        "Kopírovat seed" to "Copy seed",
        "Přehrát" to "Play",
        "Uloženo v telefonu" to "Saved to your phone",
        "Pojmenovat výstup" to "Name your creation",
        "Název výstupu" to "Creation title",
        "Prázdný název použije původní zadání." to "Leave empty to use the original prompt as the title.",
        "Zadání a parametry" to "Prompt and parameters",
        "Původní zadání" to "Original prompt",
        "Bez textového zadání" to "No text prompt",
        "Ukládám…" to "Saving…",
        "LoRA pro %s" to "LoRA for %s",
        "Volba a síla se pamatují pro každý model zvlášť" to "Selection and strength are saved separately for each model",
        "Obnovit seznam LoRA" to "Refresh LoRA list",
        "Vybrat LoRA (nepovinné)" to "Choose a LoRA (optional)",
        "Bez doplňkové LoRA" to "No additional LoRA",
        "Načítám LoRA a údaje o modelech…" to "Loading LoRAs and model details…",
        "Seznam LoRA se nepodařilo načíst. Zkontrolujte server a obnovte seznam." to
            "Could not load LoRAs. Check your server and refresh the list.",
        "Žádná LoRA s rozpoznaným základním modelem. Ve výběru lze přiřadit neoznačený soubor." to
            "No LoRAs with a recognized base model. You can assign an unclassified file in the picker.",
        "Vybraná LoRA na tomto serveru chybí. Obnovte seznam nebo vyberte jinou." to
            "The selected LoRA is missing from this server. Refresh the list or choose another one.",
        "LoRA se přidá k vybranému modelu. Síla 0 ji vypne. Nabídka zahrnuje i necenzurované LoRA pro tento model." to
            "The LoRA is added to the selected model. Strength 0 turns it off. The list also includes uncensored LoRAs for this model.",
        "Hledat LoRA…" to "Search LoRAs…",
        "Neurčené" to "Unclassified",
        "Pro model" to "For this model",
        "U těchto souborů chybí označení modelu. Vyberte jen LoRA určenou pro aktuální model." to
            "These files have no recognized base model. Only choose a LoRA trained for the current model.",
        "Výběr podle základního modelu v metadatech nebo názvu souboru." to
            "Filtered by the base model in the metadata or file name.",
        "Seznam je prázdný. LoRA musí být uložená na serveru ve složce models/loras." to
            "The list is empty. LoRAs must be stored in models/loras on your server.",
        "Obnovit" to "Refresh",
        "Přiřadit LoRA k modelu?" to "Assign this LoRA to the model?",
        "U souboru %s nelze ověřit základní model. Použijte ho jen pokud je určený pro %s." to
            "The base model of %s could not be verified. Only use it if it was trained for %s.",
        "Použít pro tento model" to "Use for this model",
        "Vyberte model podle požadované úpravy" to "Choose a model for your edit",
        "Vybraná LoRA nepatří k tomuto editačnímu modelu nebo ji již používá základní workflow." to
            "The selected LoRA is incompatible with this editing model or is already used by the base workflow.",
        "Úlohu z fronty se nepodařilo spustit: %s" to "Could not start queued task: %s",

        "Dialogy" to "Dialogue",
        "Obrázek" to "Image",
        "Úprava obrázku" to "Image edit",
        "Úprava" to "Edit",
        "Oprava fotky" to "Photo restore",
        "Oprava" to "Restore",
        "Výměna tváře" to "Face swap",
        "Tvář" to "Face",
        "Zvětšit" to "Upscale",
        "Hudba" to "Music",
        "Co se dělá" to "What to do",
        "Z textu" to "From text",
        "Délka" to "Length",
        "trénovaná na Turbu" to "trained on Turbo",
        "trénovaná na Base" to "trained on Base",
        "Zvuk" to "Audio",
        "Z toho souboru nejde přečíst délka zvuku. Zkus MP3 nebo WAV." to "The length cannot be read from that file. Try MP3 or WAV.",
        "Scéna" to "Scene",
        "Z textu, obrázků i referencí, klíčové snímky a prodloužení" to
            "From text, images or references; keyframes and extension",
        "Postavy z fotek řeknou, co napíšeš" to "Characters from photos say what you type",
        "Změní hotovou fotku podle popisu, tvář zůstane" to
            "Changes a finished photo from your description, the face stays",
        "Stará či poškozená fotka jako nová, i barevně" to
            "An old or damaged photo as new, colourised too",
        "Začmáráš obličej, vybereš novou tvář, hotovo" to
            "Scribble over the face, pick a new one, done",
        "SeedVR2 gigapixel — fotka ve velkém rozlišení" to
            "SeedVR2 gigapixel — a picture at huge resolution",
        "YuE2 — celá píseň z textu" to "YuE2 — a whole song from text",
        "YuE2 nebo ACE Music — celá píseň z textu" to "YuE2 or ACE Music — a whole song from text",

        "Probouzím ComfyUI" to "Waking up ComfyUI",
        "Odesílám podklady" to "Uploading inputs",
        "Odesílám fotku" to "Uploading the photo",
        "Odesílám fotky" to "Uploading the photos",
        "Připravuji zadání" to "Preparing the job",
        "Ve frontě" to "In the queue",
        "Načítám modely" to "Loading models",
        "Načítám Krea 2" to "Loading Krea 2",
        "Načítám Qwen Edit" to "Loading Qwen Edit",
        "Načítám Flux Fill" to "Loading Flux Fill",
        "Načítám model na zvětšení" to "Loading the upscaling model",
        "Model na zvětšení + VAE" to "Upscaling model + VAE",
        "Připravuji podklady" to "Preparing the inputs",
        "Načítám fotku" to "Loading the photo",
        "Připravuji výřez tváře" to "Preparing the face crop",
        "Dělím na dlaždice" to "Splitting into tiles",
        "Spouštím DLSS 5" to "Starting DLSS 5",
        "Připravuji plátno" to "Preparing the canvas",
        "Zpracovávám prompt" to "Processing the prompt",
        "Čtu zadání skladby" to "Reading the song brief",
        "Připravuji vlepení" to "Preparing the stitch",
        "Čtu zadání" to "Reading the brief",
        "Generuji video" to "Generating video",
        "Upravuji obrázek" to "Editing the image",
        "Generuji obrázek" to "Generating the image",
        "Opravuji fotku" to "Restoring the photo",
        "Měním tvář" to "Swapping the face",
        "Zvětšuji obrázek" to "Upscaling the image",
        "Doostřuji fotku" to "Sharpening the photo",
        "Skládám hudbu" to "Composing the music",
        "Dekóduji obraz a zvuk" to "Decoding video and audio",
        "Dekóduji zvuk" to "Decoding audio",
        "Dekóduji obraz" to "Decoding video",
        "Skládám video" to "Assembling the video",
        "Ukládám skladbu" to "Saving the song",
        "Vlepuji tvář zpět" to "Stitching the face back",
        "Slepuji dlaždice" to "Merging the tiles",
        "Ukládám obrázek" to "Saving the image",
        "Přebírám video" to "Fetching the video",
        "Přebírám skladbu" to "Fetching the song",
        "Přebírám obrázek" to "Fetching the image",
        "Dokončuji" to "Finishing",
        "Zvětšování" to "Upscaling",
        "MiniMax H3 + textový enkodér" to "MiniMax H3 + text encoder",
        "Krea 2 + textový enkodér" to "Krea 2 + text encoder",
        "Qwen Image 2.1 — obnova fotografie" to "Qwen Image 2.1 — photo restoration",
        "Vlastní zadání nahradí obecnou obnovu, Qwen 2.1 k němu přidá ochranu detailů." to
            "Your instruction replaces general restoration; Qwen 2.1 adds detail-preservation guidance.",
        "Flux Fill + portrétní LoRA" to "Flux Fill + portrait LoRA",
        "Nejdelší část – obraz i zvuk najednou" to "The long part — video and audio at once",
        "Celá skladba vzniká najednou" to "The whole song is generated in one pass",
        "Zvětšuji dlaždici po dlaždici" to "Upscaling tile by tile",
        "Nejdelší část běhu" to "The longest part of the run",
        "Přenáším ji z počítače do Galerie aplikace" to
            "Transferring it from the PC to the app gallery",
        "Přenáším ho z počítače do Galerie aplikace" to
            "Transferring it from the PC to the app gallery",
        "Sestavuji graf pro ComfyUI" to "Building the ComfyUI graph",
        "Převádím latentní data na zvuk" to "Turning latents into audio",
        "Převádím latentní data na obraz" to "Turning latents into pixels",
        "Zapisuji MP3" to "Writing the MP3",
        "Prolnutí dlaždic do jedné fotky" to "Blending the tiles into one picture",
        "Zapisuji hotový obrázek" to "Writing the finished image",
        "Generování obrazu a zvuku" to "Generating video and audio",
        "Nový obrázek" to "New image",
        "Skládání hudby" to "Composing music",
        "Spojení a odeslání referencí" to "Connecting and uploading references",
        "Spojení se serverem" to "Connecting to the server",
        "Spojení a odeslání fotky" to "Connecting and uploading the photo",

        "Vítej v PocketComfy" to "Welcome to PocketComfy",
        "Appka je ovládání pro tvůj počítač — všechno se generuje na " to
            "This app is a remote control for your PC — everything is generated on ",
        "tvé grafické kartě, nikam jinam se nic neposílá." to
            "your own graphics card and nothing is sent anywhere else.",
        "1. Na počítači s grafikou NVIDIA nainstaluj PocketComfy " to
            "1. Install PocketComfy on a PC with an NVIDIA graphics card ",
        "(návod: github.com/Promptlab37/PocketComfy)." to
            "(guide: github.com/Promptlab37/PocketComfy).",
        "2. Na počítači i v telefonu zapni Tailscale přihlášený stejným " to
            "2. Turn on Tailscale on the PC and on the phone, signed in with the same ",
        "účtem — pak appka funguje doma i na cestách." to
            "account — then the app works at home and on the go.",
        "3. Sem vlož adresu pro appku. Najdeš ji na počítači ve webu " to
            "3. Paste the address for the app here. You will find it on the PC in the PocketComfy ",
        "PocketComfy (http://127.0.0.1:8197) v Nastavení; stačí i samotná IP " to
            "web (http://127.0.0.1:8197) under Settings; the bare Tailscale IP also works, ",
        "z Tailscale, port appka dohledá." to
            "the app finds the port by itself.",
        "PocketComfy na počítači odpovídá." to "PocketComfy on the PC is responding.",
        "PocketComfy na počítači odpovídá. ComfyUI se teprve zapíná " +
            "(po zapnutí počítače to trvá pár minut) – appka na něj při " +
            "první úloze počká sama." to
            "PocketComfy on the PC is responding. ComfyUI is still starting " +
            "(it takes a few minutes after the PC boots) – the app will wait for it " +
            "on the first job.",
        "Počítač neodpovídá.\n\nZkontroluj, že počítač je zapnutý a že na " +
            "něm i v telefonu běží Tailscale (přihlášený stejným účtem). " +
            "Adresu pro appku najdeš na počítači ve webu PocketComfy " +
            "(http://127.0.0.1:8197) v Nastavení. Používáš samotné ComfyUI " +
            "bez PocketComfy? Musí běžet s parametrem --listen 0.0.0.0." to
            "The PC is not responding.\n\nCheck that the PC is switched on and that Tailscale " +
            "runs on it and on the phone (signed in with the same account). " +
            "You will find the address for the app on the PC in the PocketComfy web " +
            "(http://127.0.0.1:8197) under Settings. Using plain ComfyUI " +
            "without PocketComfy? It has to run with --listen 0.0.0.0.",
        "Zkouším spojení…" to "Testing the connection…",
        "Otestovat spojení" to "Test connection",
        "  Připojuji se…" to "  Connecting…",
        "Vstoupit do appky" to "Enter the app",
        "Pokračovat bez testu" to "Continue without testing",
        " — vypíše, " to " — it lists ",
        "jestli na serveru nechybí custom nody nebo modely, které " to
            "any custom nodes or models the app's cards need but ",
        "karty appky potřebují." to "your server does not have.",

        "Obrázek je hotový" to "The image is ready",
        "Skladba je hotová" to "The song is ready",
        "Video je hotové" to "The video is ready",
        " · hotovo za " to " · done in ",
        "2 reference · " to "2 references · ",
        "Upravený obrázek – klepnutím zvětšíš" to "Edited image — tap to enlarge",
        "Klepni pro zvětšení" to "Tap to enlarge",
        "V galerii telefonu" to "In the phone gallery",
        "Uložit do galerie" to "Save to gallery",
        "Uložení se nepovedlo" to "Saving failed",
        "Uloženo do Hudba/H3 Video" to "Saved to Music/H3 Video",
        "Uloženo do Obrázky/H3 Video" to "Saved to Pictures/H3 Video",
        "Uloženo do Filmy/H3 Video" to "Saved to Movies/H3 Video",
        "Sdílet" to "Share",
        "Sdílet skladbu" to "Share the song",
        "Sdílet obrázek" to "Share the image",
        "Sdílet video" to "Share the video",
        "Pokračuj s obrázkem" to "Continue with this image",
        "Rozhýbat — video z obrázku" to "Animate — video from the image",
        "Upravit (Qwen Image 2.1 — popiš změnu)" to "Edit (Qwen Image 2.1 — describe the change)",
        "Zvětšit (SeedVR2 gigapixel)" to "Upscale (SeedVR2 gigapixel)",
        "Generovat další" to "Generate another",
        "Nepovedlo se" to "It did not work",
        "Zkusit přenos znovu" to "Try the transfer again",
        "Zpět na zadání" to "Back to the form",
        "Co k tomu řekly uzly" to "What the nodes reported",
        "Obrázek na celou obrazovku" to "Full-screen image",
        "Zavřít" to "Close",
        "Zkopírováno" to "Copied",

        "Zatím tu nic není" to "Nothing here yet",
        "Vygenerovaná videa se ukládají sem a zůstanou tu,\ni když je počítač vypnutý." to
            "Generated videos are stored here and stay\neven when the PC is switched off.",
        "Hledat v popisech…" to "Search in prompts…",
        "Vše" to "All",
        "Videa" to "Videos",
        "Obrázky" to "Images",
        "Tomuhle filtru nic neodpovídá." to "Nothing matches this filter.",
        "(bez popisu)" to "(no prompt)",
        " · za " to " · in ",
        "Smazáno" to "Deleted",
        "Vrátit" to "Undo",
        "d. M. HH:mm" to "MMM d, HH:mm",

        "Vyber fotku, ve které se má vyměnit tvář." to
            "Pick the photo whose face should be swapped.",
        "Začmárej prstem obličej, který se má vyměnit." to
            "Scribble over the face that should be swapped.",
        "Vyber fotku s novou tváří." to "Pick the photo with the new face.",
        "Nejlíp funguje ostrá tvář zepředu, bez brýlí a bez stínů." to
            "A sharp front-facing face without glasses or shadows works best.",
        "Vyber fotku, kterou chceš opravit." to "Pick the photo you want restored.",
        "Vyber fotku, kterou chceš zvětšit." to "Pick the photo you want upscaled.",

        "Tvořit" to "Create",
        "Galerie" to "Gallery",
        "Nastavení" to "Settings",
        "nastavení" to "settings",
        "galerie" to "gallery",
        "Klepni pro stažení a instalaci" to "Tap to download and install",
        "Počítač je připravený" to "The PC is ready",
        "ComfyUI je vypnuté" to "ComfyUI is switched off",
        "Zjišťuji stav počítače…" to "Checking the PC…",
        "Telefon je bez spojení s počítačem" to "No connection to the PC",
        "Grafika je volná. Až dáš Generovat, appka ho zapne sama – " to
            "The GPU is free. When you hit Generate the app starts it — ",
        "náběh trvá asi tři minuty." to "startup takes about three minutes.",
        "Generování na počítači běží dál – appka se připojí sama, " to
            "Generation keeps running on the PC — the app reconnects ",
        "jakmile bude spojení zpátky." to "as soon as the connection is back.",

        "Nový obrázek" to "New image",
        "Popiš, co má na obrázku být — jednoduše a bez záporů" to
            "Describe what should be in the picture — simply, no negatives",
        "Poměr stran" to "Aspect ratio",
        "Vygenerovat obrázek" to "Generate image",
        "Upravit obrázek" to "Edit image",
        "Zvětšit obrázek" to "Upscale image",
        "Vyměnit tvář" to "Swap the face",
        "Přidat do fronty" to "Add to queue",
        "Generování běží. Klidně uprav zadání a přidej další běh do fronty." to
            "A run is in progress. Feel free to adjust the brief and queue another.",
        "Model" to "Model",
        "Turbo (základ)" to "Turbo (stock)",
        "Photoreal (odvázaný)" to "Photoreal (uncensored)",
        "NSFW Photorealistic v6.1 — nic neodmítá, jede na 12 kroků. " to
            "NSFW Photorealistic v6.1 — refuses nothing, runs 12 steps. ",
        "LoRA níž s ním není potřeba." to "The LoRA below is not needed with it.",
        "Bez cenzury" to "Uncensored",
        "Přimíchá odvázanou LoRA — model pak nic neodmítá" to
            "Mixes in an uncensored LoRA — the model then refuses nothing",
        "Fotka má poměr %s. Ve vybraném ji model roztáhne — klepni sem a srovnej to." to
            "The photo is %s. In the selected one the model will stretch it — tap to fix.",
        "Čím počítat" to "Engine",
        "Čím upravit" to "Edit with",
        "Projekt" to "Project",
        "Základní model neumí nahotu ani podrobnou anatomii — ty z něj byly vytrénované pryč. Rozbal „Model a doladění“ a přimíchej LoRA, jinak to zadání nesplní, ať ho napíšeš jakkoli." to
            "The base model cannot do nudity or detailed anatomy — those were trained out of it. Open \"Model and tuning\" and add a LoRA, otherwise it will not follow the instruction no matter how you word it.",
        "Záběry filmu v pořadí, na jednom místě" to "Film shots in order, in one place",
        "Založit projekt" to "Create project",
        "Název nového projektu" to "Name of the new project",
        "Přidat záběr" to "Add shot",
        "Smazat záběr" to "Delete shot",
        "Smazat projekt" to "Delete project",
        "Zpět na projekty" to "Back to projects",
        "Vyrobit" to "Make",
        "Odpojit výsledek" to "Detach result",
        "Čím vyrobit" to "Make with",
        "bez karty" to "no card yet",
        "Nahoru" to "Up",
        "Dolů" to "Down",
        "Rychlost proti kvalitě" to "Speed versus quality",
        "Obojí má oficiální předloha, liší se počtem kroků" to
            "Both come from the reference workflow; they differ in step count",
        "Vlastní nastavení páček." to "Custom slider settings.",
        "Zámek totožnosti" to "Identity lock",
        "Dva editační modely, každý jinak postavený" to
            "Two editing models, built differently",
        "rozměry podle předlohy · 4 kroky" to "size from the source · 4 steps",
        "Krea 2" to "Krea 2",
        "Kromě otisku dostane i podrobnosti z celé plochy fotky a odhadnutý úhel záběru objektivu, takže ví, jak je předmět vůči kameře postavený, ne jen jak vypadá. Náročnější na paměť." to
            "Besides the fingerprint it also gets detail from the whole photo and an estimated lens field of view, so it knows how the object sits relative to the camera, not just what it looks like. Heavier on memory.",
        "TRELLIS.2" to "TRELLIS.2",
        "Fotku shrne do jediného otisku a z něj staví tvar. Rychlejší a osvědčené." to
            "Boils the photo down to a single fingerprint and builds the shape from it. Faster and proven.",
        "Hodnota z ukázkové šablony. Je to paměťový vrchol běhu — před ním appka kartu uklidí, ale nech si ji volnou." to
            "The value from the reference workflow. It is the run's memory peak — the app frees the card first, but keep it free.",
        "Která LoRA" to "Which LoRA",
        "Druhá LoRA (nepovinná)" to "Second LoRA (optional)",
        "Dvě LoRA na plné síle se často perou — druhou zkus níž." to
            "Two LoRAs at full strength often fight each other — try the second one lower.",
        "Cílená oprava" to "Targeted fix",
        "Nepovinné. Prázdné = obecná záchrana staré fotky jako dosud" to
            "Optional. Leave empty for the usual old-photo rescue.",
        "Co se má opravit — anglicky, model je na ni trénovaný" to
            "What to fix — in English, that is what the model was trained on",
        "Vlastní zadání nahradí opravovací zadání předlohy." to
            "Your own instruction replaces the template's restoration one.",
        "Cílená LoRA (nepovinná)" to "Targeted LoRA (optional)",
        "Řadí se za tři LoRA předlohy. Některé chtějí v zadání spouštěcí slovo." to
            "It chains after the template's three LoRAs. Some need a trigger word in the instruction.",
        "Síla" to "Strength",
        "1.00 = jak byla trénovaná; kolem 0.75 jemnější výsledky." to
            "1.00 = as trained; around 0.75 gives subtler results.",
        "Přidej do promptu spouštěcí slovo: l3n0v0" to
            "Add the trigger word to the prompt: l3n0v0",
        "Přidej do promptu: photorealistic, detailed skin, fine texture" to
            "Add to the prompt: photorealistic, detailed skin, fine texture",
        "Ve frontě" to "In the queue",
        "Odebrat z fronty" to "Remove from the queue",

        "Pokročilé" to "Advanced",
        "Zobrazit pokročilé volby" to "Show advanced options",
        "Změněno oproti workflow" to "Changed from the workflow",
        "Vrátit hodnoty z workflow" to "Restore the workflow values",
        "Rozlišení" to "Resolution",
        "Pět sekund v %d × %d trvalo při měření %s. " to
            "Five seconds at %d × %d took %s when measured. ",
        "Vyšší rozlišení i delší video čas úměrně násobí." to
            "Higher resolution and longer video multiply that time.",
        "22 minut" to "22 minutes",
        "kolem hodiny" to "about an hour",
        "Megapixely × poměr stran, zaokrouhleno na násobek 32" to
            "Megapixels × aspect ratio, rounded to a multiple of 32",
        "Maximální detail" to "Maximum detail",
        "Vyvážené" to "Balanced",
        "Délka" to "Length",
        "Model počítá po blocích 17 snímků, proto se délka zaokrouhlí" to
            "The model works in blocks of 17 frames, so the length is rounded",
        "trénováno na 5–15 s" to "trained on 5–15 s",
        "Počet kroků" to "Steps",
        "Workflow používá 8 s Turbo LoRA." to "The workflow uses 8 with the Turbo LoRA.",
        "Plánovač (scheduler)" to "Scheduler",
        "Sigma shift – obraz" to "Sigma shift — video",
        "Sigma shift – zvuk" to "Sigma shift — audio",
        "Hodnota z workflow je 12,19." to "The workflow value is 12.19.",
        "Náhodný seed" to "Random seed",
        "Vypni, když chceš stejné zadání zopakovat beze změny" to
            "Turn off to repeat the same brief unchanged",
        "Živý náhled" to "Live preview",
        "Rozpracované snímky během generování; vypnutí šetří grafiku" to
            "Frames in progress while generating; turning it off saves GPU",
        "Jen zrychlovací z workflow" to "Only the speed-up LoRA from the workflow",
        "Zrychlovací z workflow + %d další" to "Workflow speed-up LoRA + %d more",
        "Rychlejší pozornost; vypnuto = čistá PyTorch pozornost" to
            "Faster attention; off = plain PyTorch attention",
        "Rychlejší pozornost, ve workflow zapnutá" to
            "Faster attention, enabled in the workflow",
        "Přeskočí podobné kroky — až 3× rychlejší, drobně méně věrné" to
            "Skips similar steps — up to 3× faster, slightly less faithful",
        "Zrychluje generování, ale zvuk je jen přibližný" to
            "Speeds generation up, but the audio is only approximate",
        "Vypnuté – věrnější zvuk, o něco pomalejší" to
            "Off — more faithful audio, a bit slower",
        "Věrnost referencí" to "Reference fidelity",
        "Žádná – model jede na plno" to "None — the model runs at full strength",
        "Vypnutá – plný model, lepší hlas, ale pomalejší" to
            "Off — full model, better voice, but slower",
        "Přidat LoRA" to "Add a LoRA",
        "Vyměnit Turbo LoRA" to "Swap the Turbo LoRA",
        "Zobrazit všechny LoRA" to "Show all LoRAs",
        "Zrušit výměnu" to "Cancel the swap",
        "Zrušit" to "Cancel",
        "Opravdu zrušit?" to "Really cancel?",
        "Skrýt" to "Hide",
        "Na serveru není – nejdřív ji stáhni do models/loras" to
            "Not on the server — download it into models/loras first",
        "Načítám seznam ze serveru…" to "Loading the list from the server…",
        "Seznam se načítá ze serveru…" to "Loading the list from the server…",
        "Nic dalšího pro H3 na serveru není." to "The server has nothing else for H3.",
        "Z workflow (výchozí)" to "From the workflow (default)",
        "Tahle karta jede na referenčním modelu z workflow" to
            "This card runs the reference model from the workflow",
        "Na téhle kartě se generuje referenčními vahami z workflow. Výběr " to
            "This card generates with the reference weights from the workflow. The choice ",
        "výš se projeví na kartách Text → video, Obrázek → video a v All in One." to
            "above applies to text → video, image → video and All in One.",
        "Vlastní model se týká textu, snímků a All in One. Reference, Mluvící " to
            "A custom model applies to text, frames and All in One. References, Dialogue ",
        "scéna a Režisér s referencemi jedou dál na modelu z workflow." to
            "and reference-driven runs keep the workflow model.",
        "Nepodařilo se připravit soubor pro fotku" to "Could not prepare a file for the photo",
        "V telefonu není žádná aplikace fotoaparátu" to "There is no camera app on this phone",

        "Co se má udělat" to "What to do",
        "Šablonu si appka stáhne z ComfyUI, z balíku All in One" to
            "The app downloads the template from ComfyUI, from the All in One pack",
        "Popis scény" to "Scene description",
        "Anglicky to model chápe nejlíp, ale rozumí i česky" to
            "The model understands English best, but other languages work too",
        "Co se má dít dál" to "What happens next",
        "Popiš, co se má stát po konci původního videa" to
            "Describe what should happen after the original video ends",
        "Popis postavy (nepovinné)" to "Character description (optional)",
        "Co z fotek držet (obličej, účes, oblečení) a co vynechat" to
            "What to keep from the photos (face, hair, clothes) and what to skip",
        "✨ Vylepšit prompt" to "✨ Improve the prompt",
        "✨ Vylepšit (Qwen)" to "✨ Improve (Qwen)",
        "Qwenův přepisovač tohle zadání odmítl. " +
            "Zkus ✨ Vylepšit (odvázaně) — ten nic nepřepisuje." to
            "Qwen's rewriter refused this request. " +
            "Try ✨ Improve (unfiltered) — that one rewrites nothing.",
        "Oba se dívají na tvoje fotky. Qwen je na model vycvičený, " +
            "ale odvážnější zadání sám zjemní — odvázaný nepřepisuje nic." to
            "Both look at your photos. Qwen is trained for this model but softens " +
            "bolder requests on its own — the unfiltered one rewrites nothing.",
        "hotovo za pár sekund" to "done in seconds",
        "nic neodmítá" to "refuses nothing",
        "poslouchá líp, trvá dýl" to "follows better, takes longer",
        "drží složité zadání a text" to "holds complex prompts and text",
        "jiný rukopis" to "a different hand",
        "text v obraze a 2K" to "text in image and 2K",
        "Oficiální předloha Qwenu má 25. Víc kroků = víc detailu a času." to
            "Qwen's official template uses 25. More steps = more detail and time.",
        "Qwen 2.1 je na cfg 1 stavěný a zadání na ní drží. Zvyšovat není potřeba." to
            "Qwen 2.1 is built for cfg 1 and follows the prompt there. No need to raise it.",
        "Nad 1 se u Qwen 2.1 začne uplatňovat i negativní prompt, " +
            "ale oficiální předloha jede na 1 — vyšší hodnota může uškodit." to
            "Above 1 the negative prompt starts to apply on Qwen 2.1, " +
            "but the official template runs at 1 — a higher value can hurt.",
        "✨ Vylepšit (odvázaně)" to "✨ Improve (unfiltered)",
        "✨ Vylepšit (MiniMax)" to "✨ Improve (MiniMax)",
        "Qwen je na tenhle model vycvičený a poradí i poměr stran, " +
            "ale odvážnější zadání sám zjemní. Odvázaný nepřepisuje nic." to
            "Qwen is trained for this model and suggests an aspect ratio, " +
            "but it softens bolder requests on its own. The unfiltered one rewrites nothing.",
        "Velikost" to "Size",
        "Qwen 2.1 umí 2K nativně" to "Qwen 2.1 does 2K natively",
        "Generovat ve 2K" to "Generate at 2K",
        "Čtyřnásobek pixelů a výrazně víc paměti i času. " +
            "Vypnuto = okolo 1 megapixelu jako ostatní modely karty." to
            "Four times the pixels and far more memory and time. " +
            "Off = around 1 megapixel like the other models on this card.",
        "napsáno %d" to "written %d",
        "Vyšší zvětšení = víc dlaždic a víc času" to "Higher scale = more tiles and more time",
        "Čtu obrázek a píšu prompt pro každou dlaždici" to "Reading the image and writing a prompt for every tile",
        "Přegenerovávám dlaždice" to "Re-rendering the tiles",
        "Každá dlaždice se svým promptem, jedna po druhé" to "Each tile with its own prompt, one by one",
        "Nahota ani sex u nezletilých nejsou dovolené. Zadání se neodeslalo." to
            "Nudity or sex involving minors is not allowed. The prompt was not sent.",
        "Doostření RTX" to "RTX sharpening",
        "NVIDIA DLSS 5 jako poslední krok — nic nedokresluje, jen doostří" to
            "NVIDIA DLSS 5 as the last step — it adds nothing, only sharpens",
        "Doostřit a zvětšit 2×" to "Sharpen and upscale 2×",
        "Jen doostřit" to "Sharpen only",
        "Doostřuji fotku (RTX)" to "Sharpening the photo (RTX)",
        "Výběr fotek" to "Photo picker",
        "Ze souborů — naposledy upravené jsou nahoře" to "From files — most recently edited first",
        "Systémový výběr — řazení podle data pořízení" to "System picker — sorted by date taken",
        "Soubory" to "Files",
        "Server přepis ztratil (nejspíš se ComfyUI restartovalo). Zkus to znovu." to
            "The server lost the rewrite (ComfyUI probably restarted). Try again.",
        "Server je přes dvacet minut nedostupný. Zkontroluj počítač a Tailscale." to
            "The server has been unreachable for over twenty minutes. Check the computer and Tailscale.",
        "Zapínám ComfyUI na počítači" to "Starting ComfyUI on the computer",
        "Počítač neodpovídá. Zkontroluj, že je zapnutý a přihlášený a že máš v telefonu zapnutý Tailscale." to
            "The computer does not respond. Check that it is on and logged in and that Tailscale is on in the phone.",
        "ComfyUI se na počítači nerozjelo ani po šesti minutách." to
            "ComfyUI did not start on the computer even after six minutes.",
        "Načítám fotku…" to "Loading the photo…",
        "Fotku se nepodařilo načíst. Když je jen v cloudu, stáhni ji nejdřív do telefonu." to
            "The photo could not be loaded. If it is only in the cloud, download it to the phone first.",
        "Bez LoRA" to "No LoRA",
        "Vyber LoRA" to "Choose a LoRA",
        "neoznačený model" to "model not labelled",
        "jiný model než H3" to "not an H3 model",
        "Posílám zadání na server" to "Sending the prompt to the server",
        "Nahrávám fotku na server" to "Uploading the photo to the server",
        "Server neodpovídá — zapni v telefonu Tailscale, zkouším znovu" to "The server is not responding — turn on Tailscale on your phone, retrying",
        "Čekám ve frontě serveru — před tebou %d" to "Waiting in the server queue — %d ahead of you",
        "Načítám jazykový model" to "Loading the language model",
        "Píšu zadání" to "Writing the prompt",
        "uběhlo %s" to "elapsed %s",
        "zbývá asi %s" to "about %s left",
        "trvá déle, ještě asi %s" to "taking longer, about %s more",
        "trvá déle než minule (%s)" to "taking longer than last time (%s)",
        "Přepisovač se neozval pět minut. Mrkni, jestli ComfyUI běží." to
            "The rewriter went quiet for five minutes. Check that ComfyUI is running.",
        "Server je starší než ComfyUI 0.37 — chybí uzel na přepis zadání." to
            "The server is older than ComfyUI 0.37 — the rewriting node is missing.",
        "Přepisovač nevrátil použitelný výsledek. Zkus to znovu." to
            "The rewriter returned nothing usable. Try again.",
        "Přepisuji…" to "Rewriting…",

        "Rozšířit obrázek" to "Extend the image",
        "Začmáráš místo a model ho přemaluje podle věty" to
            "You scribble over a spot and the model repaints it from your sentence",
        "Přilepí k fotce nové místo a domaluje, co tam chybí" to
            "Adds new space next to the photo and paints in what is missing",
        "Dvě úlohy nad stejnou fotkou" to "Two jobs on the same photo",
        "Fotka, která se rozšíří" to "The photo to extend",
        "Štětec tady není potřeba — nové místo si graf označí sám" to
            "No brush needed here — the graph marks the new space itself",
        "Kam a o kolik" to "Where and how much",
        "Fotka zabere jen %d %% obrázku. Spolehlivější je rozšířit dvakrát." to
            "The photo takes up only %d %% of the picture. Extending twice is more reliable.",
        "Qwen doporučuje 30–50 % plochy navíc na jeden směr" to
            "Qwen recommends 30–50% extra space per direction",
        "Dolů" to "Down",
        "Nahoru" to "Up",
        "Vlevo" to "Left",
        "Vpravo" to "Right",
        "O kolik" to "How much",
        "Počítá se z rozměru fotky a platí pro každý zvolený směr zvlášť." to
            "Measured from the photo's size, and applied to each chosen direction separately.",
        "Co má na přilepeném místě být" to "What should be in the new space",
        "Popiš, co v záběru chybí — „celá postava, nohy v džínách, chodník“" to
            "Describe what the frame is missing — “full figure, legs in jeans, pavement”",
        "celá postava, nohy v džínách a botách, dlážděný chodník" to
            "full figure, legs in jeans and boots, paved footpath",
        "Čím se rozšiřuje" to "What does the extending",
        "Qwen Image 2.1 — rozšíření obrazu má v příručce jako vlastní úlohu" to
            "Qwen Image 2.1 — its guide lists outpainting as a task of its own",
        "Původní fotka se vlepí zpátky nezměněná, model maluje jen to nové místo." to
            "The original photo is stitched back unchanged; the model paints only the new space.",
        "Původní fotka se nepřekresluje — model maluje jen to přilepené místo." to
            "The original photo is not repainted — the model paints only the added space.",
        "Nad 60 % už model nemá z čeho vycházet a scénu si vymýšlí. " to
            "Above 60% the model has little to go on and invents the scene. ",
        "Spolehlivější je rozšířit dvakrát po menším kusu." to
            "Extending twice by a smaller amount is more reliable.",
        "Čím víc směrů naráz, tím víc si model domýšlí. " to
            "The more directions at once, the more the model makes up. ",
        "Po jednom směru to bývá přesnější." to "One direction at a time is usually more accurate.",
        "Vyber fotku, kterou chceš rozšířit." to "Pick the photo you want to extend.",
        "Vyber aspoň jeden směr, kam se má fotka rozšířit." to
            "Pick at least one direction to extend the photo into.",
        "Napiš, co má na přilepeném místě být — třeba „celá postava, nohy v džínách“." to
            "Write what should be in the new space — e.g. “full figure, legs in jeans”.",
        "Rozšířit (dokreslit, co je mimo záběr)" to "Extend (paint in what is out of frame)",
        "Rozšířit" to "Extend",

        "Long MM" to "Long MM",
        "Záběr po záběru na jednu scénu, navazuje se přes latent" to
            "One shot at a time on a single scene, chained through the latent",
        "Navázat" to "Continue",
        "Založí nový řetěz a uloží jeho latent" to "Starts a new chain and saves its latent",
        "Přidá další kus k hotovému videu" to "Adds another piece to the finished video",
        "Na co se navazuje" to "What it continues from",
        "Poslední hotový celek téhle scény" to "The latest finished whole of this scene",
        "Latent předchozího záběru" to "The previous shot's latent",
        "Odsud se pokračuje bez ztráty kvality" to "This is where it picks up with no quality loss",
        "Na serveru zatím žádný latent není. Začni prvním záběrem." to
            "There is no latent on the server yet. Start with the first shot.",
        "Nejnovější je nahoře" to "Newest first",
        "Předchozí záběry téhle karty" to "Earlier shots from this card",
        "Vybrat video z telefonu" to "Pick a video from the phone",
        "✨ Vylepšit zadání" to "✨ Improve the prompt",
        "Nejdřív napiš aspoň pár slov o tom, co se má dít." to
            "Write at least a few words about what should happen first.",
        "Načíst znovu ze serveru" to "Reload from the server",
        "Zahodit poslední záběr a zkusit ho znovu" to
            "Discard the last shot and try it again",
        "Zahozeno: %d" to "Discarded: %d",
        "Ve frontě čeká: %d" to "Waiting in queue: %d",
        "Vrátit zahozené zpět" to "Restore discarded shots",
        "Zahodit tenhle záběr a zkusit ho znovu" to
            "Discard this shot and try it again",
        "Dva průchody" to "Two passes",
        "Ostrost detailů" to "Detail sharpness",
        "vyp" to "off",
        "Seznam latentů se nepodařilo načíst — server neodpovídá." to
            "The latent list could not be loaded — the server is not responding.",
        "Podoba" to "Likeness",
        "Fotky, podle kterých model drží postavy a místo (nepovinné)" to
            "Photos the model keeps the characters and the place from (optional)",
        "Plátno" to "Canvas",
        "Pro celý řetěz se volí jen teď" to "Chosen once here, for the whole chain",
        "480p" to "480p",
        "640p" to "640p",
        "720p" to "720p",
        "768p · 1 MP" to "768p · 1 MP",
        "%s má %.2f× víc bodů než 480p a úměrně tomu déle trvá." to
            "%s has %.2f× the pixels of 480p and takes proportionally longer.",
        "Na šířku" to "Landscape",
        "Na výšku" to "Portrait",
        "Čtverec" to "Square",
        "Co se má dít" to "What should happen",
        "Popis prvního záběru" to "A description of the first shot",
        "Popis toho, co se stane dál" to "A description of what happens next",
        "Muž z <Picture 1> stojí u okna a otočí se do místnosti." to
            "The man from <Picture 1> stands at the window and turns into the room.",
        "Přejde ke stolu a posadí se." to "He walks to the table and sits down.",
        "Délka záběru" to "Shot length",
        "Týká se jen tohohle kusu, ne celku" to "Applies to this piece only, not the whole",
        "Název řetězu" to "Chain name",
        "Latenty se pod ním na serveru číslují" to "Latents are numbered under it on the server",
        "Začít nový řetěz" to "Start a new chain",
        "Na kterou scénu se navazuje" to "Which scene to continue",
        "Název scény" to "Scene name",
        "Realističtější podání" to "More realistic rendering",
        "540p · 0,5 MP" to "540p · 0.5 MP",
        "Nad 0,5 MP se dva průchody nespouští — dělaly artefakty a rozsypanou barvu. Jede se jedním." to
            "Above 0.5 MP two passes are not used — they produced artefacts and scattered colour. A single pass runs instead.",
        "Zrychlovací pozornost" to "Speed-up attention",
        "Sage" to "Sage",
        "Comfy Kitchen INT8" to "Comfy Kitchen INT8",
        "Nechat na serveru" to "Leave it to the server",
        "Turbo" to "Turbo",
        "Zapojení autora balíku, beze změny" to "The pack author's wiring, unchanged",
        "FastVideo VSA" to "FastVideo VSA",
        "Čtyřkrokový model, k němu LoRA TaoMate" to "A four-step model with the TaoMate LoRA",
        "Eros Max" to "Eros Max",
        "Eros Turbo" to "Eros Turbo",
        "Singularity" to "Singularity",
        "Detailer" to "Detailer",
        "Načítám %s" to "Loading %s",
        "Přidávám plátno" to "Adding canvas",
        "Rozšiřuji obrázek" to "Extending the image",
        "Napojuji rozšíření na fotku" to "Blending the extension into the photo",
        "Rozšíření obrázku" to "Image extension",
        "Načítám model úpravy" to "Loading the edit model",
        "Model úpravy + textový enkodér" to "Edit model + text encoder",
        "Načítám model obrázku" to "Loading the image model",
        "Model obrázku + textový enkodér" to "Image model + text encoder",
        "Video model + textový enkodér" to "Video model + text encoder",
        "Načítám Qwen Image" to "Loading Qwen Image",
        "Qwen Image — nový úhel kamery" to "Qwen Image — new camera angle",
        "LoRA Detailer" to "LoRA Detailer",
        "V2 Kvalita" to "V2 Quality",
        "Eros model i Eros LoRA" to "The Eros model and the Eros LoRA",
        "3 + 2" to "3 + 2",
        "Tři kroky dole, zvětšení latentu, dva nahoře" to
            "Three steps low, the latent upscaled, two steps high",
        "Kroky" to "Steps",
        "bez" to "none",
        "Síla LoRA" to "LoRA strength",
        "Autor ji má zapnutou, vypnutá jde model rovnou dál" to
            "The author keeps it on; switched off the model passes straight through",
        "Držet podobu z fotek" to "Hold the likeness from the photos",
        "Posílat je i do navazujících záběrů" to "Send them into continuing shots too",
        "Podle něj se pak navazuje a číslují se latenty" to
            "Continuing goes by it, and latents are numbered under it",
        "Naváže se na její poslední hotový záběr" to "It continues from its latest finished shot",
        "Na serveru zatím žádná scéna není. Začni prvním záběrem." to
            "There is no scene on the server yet. Start with the first shot.",
        "Naváže se na video z telefonu: %s" to "It will continue from a video off the phone: %s",
        "Naváže se na záběr z %s · %s" to "It will continue from the shot of %s · %s",
        "K téhle scéně nemám v galerii žádný záběr — vyber video z telefonu." to
            "There is no shot of this scene in the gallery — pick a video off the phone.",
        "Latent: %s" to "Latent: %s",
        "Vybraný latent patří k jinému řetězu než „%s“. Vyber latent, který začíná tímhle jménem, nebo řetěz přejmenuj." to
            "The chosen latent belongs to a chain other than “%s”. Pick a latent starting with that name, or rename the chain.",
        "kuchyne" to "kitchen",
        "Uloží se jako %s_00001, %s_00002 …" to "Saved as %s_00001, %s_00002 …",
        "Napiš, co se má v záběru dít." to "Write what should happen in the shot.",
        "Pojmenuj řetěz — podle toho se latenty na serveru číslují." to
            "Name the chain — latents are numbered by it on the server.",
        "Vyber latent záběru, ze kterého se pokračuje. Nabídku plní server." to
            "Pick the shot's latent to continue from. The server fills the list.",
        "Až záběr doběhne, zůstane na serveru jeho latent. Z něj se v režimu Navázat pokračuje bez ztráty kvality." to
            "Once the shot finishes, its latent stays on the server. Continue mode picks up from it with no quality loss.",
        "Na fotky se v zadání odkazuje značkami <Picture 1>, <Picture 2>… Bez zmínky si jich model nemusí všimnout." to
            "Refer to the photos in the prompt as <Picture 1>, <Picture 2>… Unmentioned, the model may ignore them.",
        "Rozlišení i poměr musí zůstat stejné jako u prvního záběru. Latent se nedá přepočítat na jiné plátno." to
            "Resolution and aspect must stay as they were in the first shot. A latent cannot be resized.",
        "Výsledkem je celé video od začátku, ne jen přidaný kus — příště navazuj na něj." to
            "The result is the whole video from the start, not just the added piece — continue from it next time.",
        "Vygenerovat první záběr" to "Generate the first shot",
        "Navázat další záběr" to "Continue with another shot",

        "Rychlé video" to "Quick video",
        "Zvětšit fotku" to "Upscale photo",
        "Pohyb postavy" to "Character motion",
        "Postava z fotky tančí do hudby nebo zopakuje pohyb z videa" to "The character from a photo dances to music or repeats motion from a video",
        "Upravit video" to "Edit video",
        "Změní obsah hotového videa, zbytek záběru zůstane" to "Changes the content of a finished video, the rest of the shot stays",
        "Vylepšit video" to "Enhance video",
        "Zvětší hotové video nebo ho zplynulí" to "Upscales a finished video or makes it smoother",
        "Video" to "Video",
        "Přemalovat" to "Repaint",
        "Zplynulit" to "Smooth",
        "Podle hudby" to "To music",
        "Podle videa" to "From video",
        "Podle čeho se hýbe" to "What drives the motion",
        "Co udělat" to "What to do",
        "Plynulost" to "Smoothness",
        "Zpomalit" to "Slow motion",
        "Vyber video, které se má upravit." to "Pick the video to edit.",
        "Vyber video, které se má vylepšit." to "Pick the video to enhance.",
        "Zplynulit video" to "Smooth video",
        "Pokračuj s hudbou" to "Continue with the music",
        "Tanec na hudbu" to "Dance to the music",
        "Doostřit fotku" to "Sharpen photo",
        "Rozhýbat" to "Animate",
        "Čím to nahradit (nepovinné)" to "What to replace it with (optional)",
        "prvních %.0f s videa" to "first %.0f s of the video",
        "Video je na zplynulení moc dlouhé nebo velké. Zkrať ho nebo zmenši." to "The video is too long or too large to smooth. Shorten or downscale it.",
        "Tenhle násobek se do paměti nevejde. Vyber menší." to "This multiplier does not fit in memory. Pick a smaller one.",
        "Nová fotka z textu" to "A new photo from text",
        "Popis" to "Description",
        "✨ Vylepšit" to "✨ Improve",
        "Server a modely" to "Server and models",
        "Kontrola serveru, model, Higgs, grafická karta" to "Server check, model, Higgs, graphics card",
        "Aplikace" to "App",
        "Jazyk, výběr fotek, ukládání, navigace" to "Language, photo picker, saving, navigation",
        "Připojení z mobilu" to "Connecting from the phone",
        "Když se appka nemůže spojit" to "When the app cannot connect",
        "Vyměnit postavu" to "Replace character",
        "Podle předlohy" to "Follow a video",
        "Podle zadání" to "By instruction",
        "Karty v aplikaci" to "Cards in the app",
        "Výběr karet je společný pro appku i web na tomto počítači." to "The card selection is shared by the app and the web on this computer.",
        "Vzhled" to "Appearance",
        "vytvořil PromptLab" to "made by PromptLab",
        "Šalvěj" to "Sage",
        "Aurora" to "Aurora",
        "Neonový kód" to "Neon Code",
        "Smaragdová" to "Emerald",
        "Klidná laboratoř" to "Calm Lab",
        "Nebula" to "Nebula",
        "Původní" to "Original",
        "Zjišťuji modely na serveru…" to "Checking models on the server…",
        "Zkontrolovat modely na serveru" to "Check models on the server",
        "Nechat jen to, co server má" to "Keep only what the server has",
        "Server neodpovídá — zkus to znovu, až poběží." to "The server is not responding — try again once it runs.",
        "na serveru" to "on the server",
        "chybí doplněk ComfyUI" to "missing a ComfyUI add-on",
        "chybí %s GB" to "missing %s GB",
        "chybí %d souborů" to "missing %d files",
        "%d z %d" to "%d of %d",
        "Sbalit" to "Collapse",
        "Zvětšit / doostřit" to "Upscale / sharpen",
        "Obličeje" to "Faces",
        "Věrně · 2048 px" to "Faithful · 2048 px",
        "Rychle · 1024 px" to "Fast · 1024 px",
        "Načítám Qwen Image 2.1" to "Loading Qwen Image 2.1",
        "Chytré zvětšení" to "Smart upscale",
        "Vidoucí model napíše prompt každé dlaždici a Qwen Image 2.1 ji přegeneruje s novým detailem. Minuty." to
            "A vision model writes a prompt for every tile and Qwen Image 2.1 re-renders it with new detail. Minutes.",
        "Zmenšuji fotky na 2 MP" to "Resizing the photos to 2 MP",
        "Čtu obě fotky" to "Reading both photos",
        "Měním hlavu" to "Swapping the head",
        "Ukládám fotku" to "Saving the photo",
        "Výměna hlavy" to "Head swap",
        "Zobrazeno %d z %d" to "Showing %d of %d",
        "Zobrazit všechny" to "Show all",
        "Video je kratší než 5 s." to "The video is shorter than 5 s.",
        "prvních %.1f s videa" to "first %.1f s of the video",
        "Píšu skladbu" to "Writing the song",
        "Skládání písně" to "Composing the song",
        "Nahrávám píseň" to "Recording the song",
        "Celá píseň do pěti minut podle popisu a textu se značkami sekcí" to "A full song up to five minutes from a description and lyrics with section tags",
        "Co změnit" to "What to change",
        "Napiš, co se má ve videu změnit." to "Describe what should change in the video.",
        "Co z videa vzít" to "What to take from the video",
        "Obrysy" to "Outlines",
        "Póza" to "Pose",
        "Rychle" to "Fast",
        "Kvalitně" to "High quality",
        "Napiš, co má ve videu být." to "Describe what the video should show.",
        "Nová postava" to "New character",
        "Upravit postavu" to "Edit character",
        "Koho ve videu vyměnit" to "Who to replace in the video",
        "Vyber fotku nové postavy." to "Pick a photo of the new character.",
        "Čím" to "Engine",
        "MiniMax H3 bere video nejvýš 15 s. Zkrať ho, nebo zvol SCAIL-2." to "MiniMax H3 takes at most 15 s of video. Shorten it or pick SCAIL-2.",

        "Wan Animate" to "Wan Animate",
        "Animate" to "Animate",
        "Postava z fotky zopakuje pohyb z videa" to "The character from the photo repeats the motion from the video",
        "Postava" to "Character",
        "Video s pohybem" to "Motion video",
        "Vzhled postavy" to "Character look",
        "Prostředí" to "Environment",
        "Pohyb" to "Motion",
        "%.1f s · %d × %d · %d úseků" to "%.1f s · %d × %d · %d segments",
        "Vyber fotku postavy." to "Pick a photo of the character.",
        "Vyber video s pohybem." to "Pick a motion video.",
        "Video se nepodařilo načíst. Zkus jiný soubor." to "The video could not be loaded. Try another file.",
        "Z toho souboru nejde přečíst video. Zkus MP4." to "No video can be read from that file. Try MP4.",

        "Dance" to "Dance",
        "Z fotky a hudby video, kde ten člověk tančí do rytmu" to
            "A photo plus music becomes a video of that person dancing to the beat",
        "Kdo bude tančit" to "Who is dancing",
        "Fotka člověka — z ní se bere podoba" to "A photo of a person — their look comes from it",
        "Fotka tanečníka" to "The dancer's photo",
        "Hudba" to "Music",
        "Na tuhle skladbu se bude tančit" to "The track to dance to",
        "Vybrat hudbu" to "Pick music",
        "Odebrat hudbu" to "Remove the music",
        "Délka skladby %.1f s" to "Track length %.1f s",
        "Hudbu se nepodařilo načíst. Zkus jiný soubor." to
            "The music could not be loaded. Try another file.",
        "Rozlišení" to "Resolution",
        "Vyšší je 2,25× víc bodů a úměrně déle trvá" to
            "The higher one is 2.25× the pixels and takes proportionally longer",
        "480 × 832 — rychlejší" to "480 × 832 — faster",
        "720 × 1280 — jako v předloze" to "720 × 1280 — as in the template",
        "Druh tance" to "Kind of dance",
        "Podle toho se řídí styl pohybu" to "This drives the style of movement",
        "Latina" to "Latin",
        "Street dance" to "Street dance",
        "K-pop" to "K-pop",
        "Klasický tanec" to "Classical dance",
        "Step" to "Tap",
        "Rozsah pohybu" to "How big the moves are",
        "Jak velká gesta má dělat" to "How large the gestures should be",
        "Drobné pohyby" to "Small moves",
        "Střední" to "Medium",
        "Výrazné" to "Bold",
        "Maximální" to "Maximum",
        "Video vzniká po pětisekundových úsecích" to "The video is made in five-second segments",
        "%d úseků · %d snímků při %d fps" to "%d segments · %d frames at %d fps",
        "Doplnění zadání (nepovinné)" to "Extra detail (optional)",
        "Prostředí nebo oblečení, když na nich záleží" to
            "The setting or the clothes, when they matter",
        "na pódiu s barevnými světly" to "on a stage with coloured lights",
        "Vyber fotku člověka, který má tančit." to "Pick a photo of the person who should dance.",
        "Vyber hudbu, na kterou se bude tančit." to "Pick the music to dance to.",
        "Hudba je kratší než zvolená délka videa. Zkrať video nebo vyber delší skladbu." to
            "The music is shorter than the chosen video length. Shorten the video or pick a longer track.",
        "Pohyb si model vymyslí sám podle rytmu. Video se vzorovým tancem se sem nedává." to
            "The model invents the movement from the beat. A reference dance video is not used here.",
        "Zvolená délka je %d úseků po %d s a každý se počítá zvlášť. " to
            "The chosen length is %d segments of %d s, each computed separately. ",
        "Napoprvé zkus jeden, ať víš, jak dlouho to u tebe trvá." to
            "Try one first, to see how long it takes on your machine.",
        "Objekt je čelem dolů, k tobě. Kam táhneš kameru, odtud se bude koukat." to
            "The subject faces down, towards you. Wherever you drag the camera is where it will look from.",
        "Táhni kamerou od podhledu po nadhled" to
            "Drag the camera from below eye level to above it",
        "Domalovat přemaluje začmárané místo, rozšíří dokreslí, co je mimo záběr." to
            "Paint repaints the spot you scribble over; extend paints in what is out of frame.",
        "Co má na přilepeném místě být (nepovinné)" to
            "What should be in the new space (optional)",
        "Můžeš nechat prázdné — model scénu dotáhne podle fotky" to
            "Can stay empty — the model works the scene out from the photo",
        "Zadání můžeš nechat prázdné — model scénu dotáhne podle fotky. " to
            "You can leave the prompt empty — the model works the scene out from the photo. ",
        "Napiš ho, jen když tam má být něco konkrétního." to
            "Write one only when something specific belongs there.",

        "Nejlíp drží podobu lidí, ale je nejpomalejší (25 kroků)" to
            "Holds people's likeness best, but is the slowest (25 steps)",
        "Tenhle model poslouchá příkazy — napiš, co se s tím místem má stát" to
            "This model follows commands — write what should happen to that spot",
        "Když se výsledek nepovede, zkus jiný model — každý kreslí jinak" to
            "If the result misses, try another model — each one paints differently",
        "Podkresová hudba" to "Background music",
        "AI k videu vymyslí i soundtrack" to "The AI also invents a soundtrack",
        "Jen zvuky scény — bez vymyšlené hudby" to "Scene sounds only — no invented music",
        "Vrátit původní" to "Restore the original",
        "Napiš klidně česky pár slov — AI na tvém počítači z nich " to
            "Write a few words in any language — an AI on your PC turns them ",
        "složí plný anglický prompt (záběry, časování, zvuk)." to
            "into a full English prompt (shots, timing, sound).",
        "Značka říká modelu, kterou fotku myslíš — klidně si ji " to
            "The tag tells the model which photo you mean — feel free to ",
        "přesuň doprostřed věty („The woman from <Picture 1>…“)." to
            "move it into the sentence („The woman from <Picture 1>…“).",
        "Délka videa" to "Video length",
        "O kolik prodloužit" to "How much to extend",
        "Model počítá po blocích 17 snímků, délka se proto zaokrouhlí" to
            "The model works in blocks of 17 frames, so the length is rounded",
        "Sekundy" to "Seconds",
        "Snímky videa" to "Video frames",
        "První snímek určuje, čím video začne; poslední, kam dojede" to
            "The first frame sets where the video starts; the last, where it ends",
        "První snímek" to "First frame",
        "Poslední snímek" to "Last frame",
        "Zadat i poslední snímek" to "Set the last frame too",
        "Video půjde od prvního snímku k poslednímu" to
            "The video will travel from the first frame to the last",
        "Video začne prvním snímkem a dál se rozvine samo" to
            "The video starts with the first frame and develops on its own",
        "Reference" to "References",
        "Podle nich model drží podobu postav, věcí i stylu" to
            "They keep the look of characters, objects and style",
        "Přidat referenci" to "Add a reference",
        "Odebrat obrázek" to "Remove the image",
        "Referenční video" to "Reference video",
        "Nepovinné – z videa se bere pohyb, podobu drží fotky" to
            "Optional — motion comes from the video, the look from the photos",
        "Použít i zvuk z videa" to "Use the audio from the video too",
        "Zvuk z videa se zahodí, model si vytvoří vlastní" to
            "The video's audio is dropped, the model makes its own",
        "Klíčové snímky" to "Keyframes",
        "Přidat klíčový snímek" to "Add a keyframe",
        "Obrázek se připne na konkrétní snímek a video jimi projde po řadě" to
            "Each image is pinned to a frame and the video passes through them in order",
        "Video, které se má prodloužit" to "The video to extend",
        "Naváže se na jeho konec – stejné rámování, žádný střih" to
            "It continues from its end — same framing, no cut",
        "Video, které se má zvětšit" to "The video to upscale",
        "Nic se negeneruje znovu, jen se dopočítají detaily" to
            "Nothing is generated again, only details are filled in",
        "Zvětšovač" to "Upscaler",
        "SeedVR2 dopočítává detaily, RTX jen rychle zvětší" to
            "SeedVR2 reconstructs detail, RTX just upscales fast",
        "Kratší hrana výsledku" to "Shorter edge of the result",
        "Kolikrát zvětšit" to "Upscale factor",
        "Jede na grafice NVIDIA přes ovladač, model se nespouští." to
            "Runs on the NVIDIA GPU through the driver, no model is loaded.",
        "Čím víc, tím déle to trvá a tím víc paměti to sní." to
            "The more, the longer it takes and the more memory it eats.",
        "Fotky postavy" to "Character photos",
        "První fotka určuje styl, další doplňují podobu" to
            "The first photo sets the style, the others fill in the look",
        "Podoba listu" to "Sheet layout",
        "Vzorkování a kameru řídí šablona balíku" to
            "Sampling and camera are driven by the pack's template",
        "Počet pohledů" to "Number of views",
        "6 – plná otočka" to "6 — full turnaround",
        "4 – rychlejší" to "4 — faster",
        "Fotorealistický styl" to "Photorealistic style",
        "Storyboard" to "Storyboard",
        "Experimentální" to "Experimental",
        "Úsek %d · %s" to "Part %d · %s",
        "Úsek videa" to "Video range",
        "do 20 s" to "up to 20 s",
        "celé video" to "whole video",
        "do 15 s" to "up to 15 s",
        "Mám storyboard" to "I have a storyboard",
        "Vytvořit z děje" to "Create from story",
        "Přidej aspoň jednu fotku postavy." to "Add at least one character photo.",
        "Nejdřív nech navrhnout záběry." to "Let the shots be planned first.",
        "Napiš, o čem má film být." to "Write what the film is about.",
        "Záběry se nepodařilo navrhnout. Zkus to znovu." to "The shots could not be planned. Try again.",
        "Navrhuji záběry…" to "Planning shots…",
        "Navrhnout záběry" to "Plan the shots",
        "Navrhnout znovu" to "Plan again",
        "Záběry" to "Shots",
        "%d úsek" to "%d part",
        "%d úseky" to "%d parts",
        "%d úseků" to "%d parts",
        "%d panel" to "%d panel",
        "%d panely" to "%d panels",
        "%d panelů" to "%d panels",
        "Film ze storyboardu" to "Film from storyboard",
        "Ze storyboardu jedno video, délka podle panelů" to "One video from a storyboard, length from its panels",
        "Vyber obrázek se storyboardem." to "Pick a storyboard image.",
        "Nejdřív storyboard přečti." to "Read the storyboard first.",
        "Nejdřív napiš scénář." to "Write the script first.",
        "Doplň scénář." to "Complete the script.",
        "Storyboard se nepodařilo přečíst. Zkus to znovu." to "The storyboard could not be read. Try again.",
        "Čtu storyboard…" to "Reading storyboard…",
        "Přečíst storyboard" to "Read storyboard",
        "Přečíst znovu" to "Read again",
        "Děj" to "Story",
        "Vězeň v železné masce je osvobozen a ukáže se, že je to král" to "A prisoner in an iron mask is freed and turns out to be the king",
        "Plán" to "Plan",
        "časy ze storyboardu" to "times from the storyboard",
        "Kratší" to "Shorter",
        "Delší" to "Longer",
        "Smazat panel" to "Delete panel",
        "Natočit film" to "Make the film",
        "Chybí storyboard." to "Storyboard is missing.",
        "Nejvýš 5 postav." to "At most 5 characters.",
        "Neretušovaná studiová fotografie, bez make-upu" to
            "Unretouched studio photography, no make-up",
        "Styl se převezme z první fotky" to "The style is taken from the first photo",

        "Z textu" to "From text",
        "Jen z popisu, nic se nepřikládá" to "From a description alone, nothing attached",
        "Z obrázku" to "From an image",
        "Rozhýbe fotku, volitelně i k poslednímu snímku" to
            "Animates a photo, optionally towards a last frame",
        "Drží podobu podle fotek a videí" to "Keeps the look from photos and videos",
        "Obrázky připnuté na konkrétní snímky" to "Images pinned to specific frames",
        "Prodloužit" to "Extend",
        "Naváže na konec hotového videa" to "Continues from the end of a finished video",
        "Zvětší hotové video, negeneruje nic nového" to
            "Upscales a finished video, generates nothing new",
        "List postavy" to "Character sheet",
        "Z fotek složí otočný list postavy" to
            "Builds a turnaround character sheet from photos",
        "Kvalitnější, ale pomalé – dopočítává detaily" to
            "Better quality but slow — it reconstructs detail",
        "Rychlé, jede na grafice NVIDIA" to "Fast, runs on the NVIDIA GPU",
        "Ostré a rychlé, drží tváře – Full HD na 4K" to "Sharp and fast, keeps faces — Full HD to 4K",
        "Full HD 2× = 4K. Video s víc záběry zvětšuj po záběrech – po střihu se obraz chvíli vlní." to
            "Full HD 2× = 4K. Upscale a video with several shots one shot at a time — after a cut the picture ripples for a moment.",
        "Napiš, co se má ve videu dít." to "Write what should happen in the video.",
        "Napiš, co se má dít v prodloužení." to "Write what should happen in the extension.",
        "Vyber snímek, ze kterého se má vyjít." to "Pick the frame to start from.",
        "Vyber poslední snímek, nebo ho vypni." to "Pick the last frame, or switch it off.",
        "Vyber video, které se má prodloužit." to "Pick the video to extend.",
        "Vyber video, které se má zvětšit." to "Pick the video to upscale.",
        "Přidej aspoň jednu referenci – obrázek nebo video." to
            "Add at least one reference — an image or a video.",
        "Přidej aspoň jeden klíčový snímek." to "Add at least one keyframe.",
        "Přidej aspoň jednu fotku postavy, ze které má list vzniknout." to
            "Add at least one photo of the character for the sheet.",
        "Klíčový snímek je za koncem videa – zkrať pozici, nebo prodluž video." to
            "A keyframe sits past the end of the video — move it or make the video longer.",

        "Server ComfyUI" to "ComfyUI server",
        "Adresa počítače, na kterém běží generování" to
            "Address of the PC that does the generating",
        "Adresu pro appku najdeš na počítači ve webu PocketComfy (http://127.0.0.1:8197) v Nastavení." to
            "You will find the address for the app on the PC in the PocketComfy web (http://127.0.0.1:8197) under Settings.",
        "Nedaří se spojit s počítačem.\n\nZkontroluj, že počítač je zapnutý a že na něm " +
            "i v telefonu běží Tailscale (přihlášený stejným účtem). Samotné ComfyUI " +
            "bez PocketComfy musí běžet s parametrem --listen 0.0.0.0." to
            "Cannot reach the PC.\n\nCheck that the PC is switched on and that Tailscale runs on it " +
            "and on the phone (signed in with the same account). Plain ComfyUI " +
            "without PocketComfy has to run with --listen 0.0.0.0.",
        "Adresa se ukládá sama při psaní – tlačítko níž ji jen otestuje." to
            "The address saves itself as you type — the button below only tests it.",
        "Rychlá volba" to "Quick pick",
        "Uložit a otestovat" to "Save and test",
        "Uložit" to "Save",
        "ComfyUI neodpovídá." to "ComfyUI is not responding.",
        "Grafická karta" to "Graphics card",
        "Co serveru chybí" to "What the server is missing",
        "Nody a modely, které karty appky potřebují" to
            "Nodes and models the app's cards need",
        "Porovná workflow appky s tím, co tvůj ComfyUI opravdu nabízí — " to
            "Compares the app's workflows with what your ComfyUI really offers — ",
        "vypíše chybějící custom nody a modely. Higgs Audio je " to
            "it lists missing custom nodes and models. Higgs Audio is ",
        "volitelný, bez něj nefunguje jen namlouvání replik." to
            "optional; without it only voicing lines stops working.",
        "Zkontrolovat server" to "Check server",
        "Porovnávám…" to "Comparing…",
        "  Čtu definice uzlů ze serveru…" to "  Reading node definitions from the server…",
        "Zkopírovat seznam" to "Copy list",
        "Pošli si seznam do počítače (e-mailem, chatem) a stahuj " to
            "Send the list to your PC (e-mail, chat) and download ",
        "podle odkazů — nemusíš nic přepisovat." to "by the links — nothing to retype.",
        "Namlouvání replik pro kartu Dialogy" to
            "Voicing lines for the Dialogue card",
        "Prázdné pole = stejný počítač jako ComfyUI, port 7860. " to
            "Empty field = the same PC as ComfyUI, port 7860. ",
        "Higgs se zapíná sám, když necháš namluvit repliku, a před " to
            "Higgs starts itself when you voice a line and shuts down before ",
        "generováním videa se zase vypne – na grafiku se oba modely nevejdou." to
            "video generation — both models do not fit on the GPU.",
        "Přístupový kód (jen když si ho Higgs vyžádá)" to
            "Access code (only if Higgs asks for one)",
        "Ukládat vše do telefonu" to "Save everything to the phone",
        "Normálně vypnuté – stahuješ si jen to, co chceš" to
            "Off by default — you download only what you want",
        "Zapnuto: každé hotové video se rovnou uloží do Filmy/H3 Video. " to
            "On: every finished video goes straight to Movies/H3 Video. ",
        "Hodí se, když chceš mít úplně všechno v telefonu." to
            "Handy when you want absolutely everything on the phone.",
        "Videa zůstanou v Galerii aplikace a do telefonu se uloží až tehdy, " to
            "Videos stay in the app gallery and reach the phone only when ",
        "Jen pozor, že odinstalace aplikace neuložená videa smaže." to
            "Note that uninstalling the app deletes videos you never saved.",
        "Doplnit chybějící videa do galerie telefonu" to
            "Copy missing videos into the phone gallery",
        "Nic nechybělo – všechna videa už v telefonu jsou." to
            "Nothing was missing — every video is already on the phone.",
        "Aktualizace" to "Updates",
        "Zkontrolovat aktualizace" to "Check for updates",
        "Máš nejnovější verzi." to "You are on the latest version.",
        "  Hledám novou verzi…" to "  Looking for a new version…",
        "Stáhnout a nainstalovat" to "Download and install",
        "Staženo. Android se teď zeptá na potvrzení instalace." to
            "Downloaded. Android will now ask you to confirm the installation.",
        "Který MiniMax H3 se použije pro video z textu" to
            "Which MiniMax H3 is used for video from text",
        "O aplikaci" to "About",
        "Appka naposledy spadla" to "The app crashed last time",
        "Tohle pošli vývojáři, je v tom příčina" to
            "Send this to the developer — it contains the cause",
        "Zahodit výpis" to "Discard the report",

        "Scéna" to "Scene",
        "Postavy" to "Characters",
        "Dialog" to "Dialogue",
        "Fotka" to "Photo",
        "Vyfotit" to "Take a photo",
        "Namluvit" to "Voice it",
        "Namluvit repliku" to "Voice this line",
        "Namluvit znovu" to "Voice it again",
        "Zastavit" to "Stop",
        "Přepis na serveru selhal (%s):" to "Rewrite failed on the server (%s):",
        "Přepis na serveru selhal — mrkni do logu ComfyUI." to "Rewrite failed on the server — check the ComfyUI log.",
        "Odebrat repliku" to "Remove the line",
        "Prompt pro model" to "Prompt for the model",
        "Postava %d" to "Character %d",
        "%d. replika" to "Line %d",
        "Namluvit všechny (%d)" to "Voice all (%d)",
        "Dialog trvá %s s – délka videa se podle něj nastavila sama." to
            "The dialogue runs %s s — the video length was set from it automatically.",
        "Přidej první postavě fotku." to "Add a photo to the first character.",
        "Napiš aspoň jednu repliku." to "Write at least one line.",
        "Repliku říká postava bez fotky – doplň jí fotku." to
            "A line is spoken by a character with no photo — add one.",
        "Postava, která mluví, potřebuje vybraný hlas." to
            "A speaking character needs a voice selected.",
        "Nech repliky namluvit." to "Have the lines voiced.",
        "Replika se změnila – nech ji namluvit znovu." to
            "The line changed — have it voiced again.",
        "Prompt je prázdný." to "The prompt is empty.",
        "Napiš, co má na obrázku být." to "Write what should be in the picture.",
        "Kde se to odehrává a jak se chová kamera – nepovinné" to
            "Where it takes place and how the camera behaves — optional",
        "Kavárna, měkké odpolední světlo, kamera pomalu najíždí…" to
            "A café, soft afternoon light, the camera slowly pushes in…",
        "Fotka drží podobu, hlas namluví repliky. Každá postava může mluvit vícekrát." to
            "The photo keeps the look, the voice reads the lines. Each character can speak several times.",
        "Přidat postavu" to "Add a character",
        "muž v obleku (nepovinné)" to "a man in a suit (optional)",
        "Repliky jdou po sobě v tomto pořadí. U každé vyber, kdo ji říká." to
            "Lines play in this order. For each one pick who says it.",
        "Přidat repliku" to "Add a line",
        "Co má říct…" to "What they should say…",
        "Ťukni pro namluvení" to "Tap to voice it",
        "Přehrát repliku" to "Play the line",
        "Text se změnil – namluv znovu" to "The text changed — voice it again",
        "Hlas je hotový (%.1f s)" to "The voice is ready (%.1f s)",
        "Postava nemá vybraný hlas" to "This character has no voice selected",
        "Zapínám Higgs Audio na počítači…" to "Starting Higgs Audio on the PC…",
        "Načítám hlasy z počítače…" to "Loading voices from the PC…",
        "Nahrát vlastní hlas mikrofonem" to "Record your own voice with the microphone",
        "Zastavit nahrávání" to "Stop recording",
        "Mluv souvisle, ideálně 5–30 sekund." to "Speak continuously, ideally 5–30 seconds.",
        "Naklonovat ze zvukového souboru" to "Clone from an audio file",
        "5–30 s čisté řeči; podle ní Higgs hlas naklonuje." to
            "5–30 s of clean speech; Higgs clones the voice from it.",
        "vlastní nahrávka" to "own recording",
        "Vložit vlastní zvuk" to "Use your own audio",
        "Vyměnit za vlastní zvuk" to "Replace with your own audio",
        "Složit prompt znovu podle dialogu" to "Rebuild the prompt from the dialogue",
        "Skládá se sám z postav a replik. Můžeš do něj sáhnout." to
            "It is built from the characters and lines. You can edit it.",
        "Doplní se, jakmile přidáš fotku a repliku" to
            "It fills in once you add a photo and a line",

        "Čtení zadání" to "Reading the brief",
        "Fronta a modely" to "Queue and models",
        "%.0f s / krok" to "%.0f s / step",
        "z %.1f MB" to "of %.1f MB",
        "Hotovo" to "Done",
        "Víc než %d repliky se do jednoho videa nevejdou – model bere jen tři zvukové reference." to
            "More than %d lines will not fit into one video — the model takes only three audio references.",
        "Načítám model" to "Loading the model",
        "Model se nahrává do grafické karty, chvíli to trvá." to
            "The model is loading into the GPU, this takes a moment.",
        "Dokončení a přenos do aplikace" to "Finishing and transfer to the app",
        "Náhled se objeví, až model začne kreslit" to
            "The preview appears once the model starts drawing",
        "Náhled se objeví, jakmile model vykreslí první snímek" to
            "The preview appears as soon as the model renders the first frame",
        "Zbývá" to "Remaining",
        "Přeneseno" to "Transferred",
        "počítám" to "estimating",
        "Telefon můžeš zamknout, generování běží na počítači dál." to
            "You can lock the phone — generation keeps running on the PC.",

        "Popiš styl skladby — žánr, nástroje, náladu." to
            "Describe the style — genre, instruments, mood.",
        "Žánr, nástroje, nálada, hlas zpěváka…" to
            "Genre, instruments, mood, the singer's voice…",
        "Text písně (nepovinný)" to "Lyrics (optional)",
        "Sloky a refrén; prázdné = instrumentálka" to
            "Verses and chorus; empty = instrumental",
        "Bez textu písně vyjde instrumentálka. Text piš po slokách, " to
            "With no lyrics you get an instrumental. Write the lyrics verse by verse, ",
        "klidně česky." to "in any language.",
        "Délka a jazyk" to "Length and language",
        "Jazyk zpěvu" to "Singing language",
        "Hudební detaily" to "Musical details",
        "Tónina" to "Key",

        "Čím skládat" to "What to compose with",
        "Dva různé modely — každý skládá jinak a bere jiné zadání" to
            "Two different models — each composes differently and takes different input",
        "Rychlý (8 kroků) a zpívá i česky — délku, tempo i tóninu určíš ty" to
            "Fast (8 steps) and sings Czech too — you set length, tempo and key",
        "Muzikálnější — nejdřív si napíše noty. Zpívá anglicky a čínsky, běh je delší" to
            "More musical — it writes a score first. Sings English and Chinese, and takes longer",
        "YuE2 3B — nejdřív noty, pak zpěv" to "YuE2 3B — score first, then singing",

        "Zpívá česky i v dalších jazycích (celkem 30), celá píseň až 10 minut" to
            "Sings Czech and other languages (30 in total), a whole song up to 10 minutes",
        "Styl a text písně mají dohromady víc než 4096 znaků — tolik ACE Music nepřijme. Zkrať je." to
            "The style and lyrics together are longer than 4096 characters — ACE Music won't accept that much. Shorten them.",
        "Bez textu písně vyjde instrumentálka. Text piš po slokách v jazyce písně, styl anglicky — a když se nezpívá anglicky, napiš do stylu, v jakém jazyce." to
            "With no lyrics you get an instrumental. Write the lyrics verse by verse in the song's language and the style in English — and if it isn't sung in English, name the language in the style.",
        "Když se nezpívá anglicky, napiš do stylu, v jakém jazyce — ACE Music podle toho zpívá." to
            "If it isn't sung in English, name the language in the style — ACE Music sings by it.",
        "Délka písně" to "Song length",
        "Píseň bude mít přesně tuhle délku — text jí má odpovídat. Tříminutová píseň ≈ dvě sloky, předrefrén, dva až tři refrény a bridge. Na krátký text model opakuje, na dlouhý ho přeskakuje." to
            "The song will be exactly this long — the lyrics should match. A three-minute song ≈ two verses, a pre-chorus, two or three choruses and a bridge. With too little text the model repeats, with too much it skips.",
        "Sloky a refrén v jazyce písně; prázdné = instrumentálka" to
            "Verses and chorus in the song's language; empty = instrumental",
        "Sloky a refrén anglicky; prázdné = instrumentálka" to
            "Verses and chorus in English; empty = instrumental",
        "anglicky." to "in English.",
        "Nejvýše" to "At most",
        "Strop délky. Kratší text = kratší píseň, model skončí sám." to
            "A length cap. Shorter lyrics = shorter song, the model stops on its own.",
        "Délka je jen strop — model skončí tam, kde má píseň konec." to
            "The length is only a cap — the model stops where the song ends.",
        "Než se rozezní první tón, model si napíše noty. " to
            "Before the first note sounds, the model writes the score. ",
        "Chvíli se nic neděje, to je v pořádku." to
            "Nothing happens for a while — that's normal.",
        "Plán skladby" to "Song plan",
        "Co si model napíše, než začne zpívat" to
            "What the model writes before it starts singing",
        "Noty drží melodii pohromadě — bez nich se píseň rozvolní" to
            "A score holds the melody together — without it the song drifts",
        "Bez plánu" to "No plan",
        "Rovnou zpívá — nejrychlejší, ale melodie bývá rozvolněná" to
            "Sings straight away — fastest, but the melody tends to drift",
        "Melodie" to "Melody",
        "Nejdřív si napíše melodii, pak podle ní zpívá" to
            "Writes the melody first, then sings along to it",
        "Melodie a akordy" to "Melody and chords",
        "Napíše si melodii i doprovod — nejmuzikálnější, ale nejdelší běh" to
            "Writes melody and backing — most musical, but the longest run",
        "Načítám YuE2" to "Loading YuE2",
        "Načítám ACE Music" to "Loading ACE Music",
        "Píšu noty a plán skladby" to "Writing the score and the song plan",
        "Tvořím hudbu podle tvého zadání" to "Making the music from your prompt",
        "Rozeznívám skladbu" to "Generating the music",
        "Tvorba skladby" to "Making the track",
        "Píšu noty skladby" to "Writing the score",

        "Fotka k úpravě" to "Photo to edit",
        "Upravovaná fotka" to "The photo being edited",
        "Z ní se bere podoba i scéna" to "The look and the scene come from it",
        "Osoba navíc (nepovinné)" to "Extra person (optional)",
        "Co se má změnit" to "What should change",
        "Napiš to jednoduše, běžnou větou" to "Write it simply, in a plain sentence",
        "Dej jí červenou bundu a přesaď je na zasněženou horskou cestu" to
            "Give her a red jacket and move them to a snowy mountain road",
        "Nastavení úpravy" to "Edit settings",
        "Kolem 1 MP je u tohohle modelu nejjistější" to
            "Around 1 MP is the safest for this model",
        "Nad 1 MP se u dvou lidí začíná rozpadat podoba." to
            "Above 1 MP the likeness starts to fall apart with two people.",
        "Vidění předlohy" to "Reference vision",
        "Víc = věrnější podoba, míň = poslušnější úprava. Na lidi dej 1024." to
            "More = closer likeness, less = more obedient edit. Use 1024 for people.",
        "Věrnost předloze" to "Fidelity to the reference",
        "Síla úpravy" to "Edit strength",
        "Kompromis mezi poslušností zadání a věrností obličeje" to
            "A trade-off between following the brief and keeping the face",
        "1,00 je vypnuto. Na věrné obličeje zkus 1,5–2." to
            "1.00 is off. For faithful faces try 1.5–2.",
        "Vyber fotku, kterou chceš upravit." to "Pick the photo you want to edit.",
        "Napiš, co se má na fotce změnit." to "Write what should change in the photo.",
        "Nad zhruba 1 MP se u tohohle modelu začíná obsah zdvojovat. " to
            "Above roughly 1 MP this model starts duplicating content. ",
        "Radši uprav v menším a zvětši potom v kartě Vylepšit fotku." to
            "Better to edit smaller and upscale afterwards in Enhance photo.",
        "U dvou lidí drž rozlišení kolem 1 MP, výš se podoba rozpadá." to
            "With two people keep the resolution around 1 MP; higher and the likeness breaks.",
        "S nízkým viděním předlohy podoba lidí ujíždí — pro věrné obličeje " to
            "With low reference vision the likeness drifts — for faithful faces ",
        "autor doporučuje 1024. Nízké hodnoty se hodí jen na tvrdohlavé změny scény." to
            "the author recommends 1024. Low values only help with stubborn scene changes.",
        "Mazání věcí z obrázku tenhle model spolehlivě neumí — je to jeho " to
            "This model cannot reliably delete things from a picture — that is its ",
        "nejslabší úloha. Zkus místo mazání popsat, co má být na tom místě místo toho." to
            "weakest task. Instead of deleting, describe what should be there instead.",
        "Obě předlohy jdou do modelu naráz: první je scéna, druhá vkládaná osoba. " to
            "Both references go into the model at once: the first is the scene, the second the person being inserted. ",

        "Fotka, kde se mění tvář" to "The photo whose face changes",
        "Vyber fotku a pak prstem začmárej obličej, který se má vyměnit" to
            "Pick a photo, then scribble over the face to be swapped",
        "Cílová fotka" to "Target photo",
        "Maska je namalovaná — klepnutím na štětec ji předěláš" to
            "The mask is painted — tap the brush to redo it",
        "Nová tvář" to "New face",
        "Nejlíp ostrá fotka zepředu" to "A sharp front-facing photo works best",
        "Vybrat tvář" to "Pick a face",
        "Začmárej obličej, který se vymění" to "Scribble over the face to be swapped",
        "Klidně s přesahem přes okraje tváře — přechod se změkčí sám. " to
            "Feel free to overlap the edges of the face — the transition softens itself. ",
        "Dvěma prsty přiblížíš na detaily." to "Pinch with two fingers to zoom in on details.",
        "Štětec" to "Brush",
        "Krok zpět" to "Undo",
        "Smazat vše" to "Clear all",
        "Nejdřív začmárej obličej" to "Scribble over the face first",
        "Hotovo — použít masku" to "Done — use this mask",
        "Zavřít bez uložení" to "Close without saving",
        "Fotka k opravě" to "Photo to restore",
        "Stará nebo poškozená fotka" to "An old or damaged photo",
        "Škrábance, prach, vybledlé barvy i trhliny — appka opraví vše naráz" to
            "Scratches, dust, faded colours and tears — the app fixes it all at once",
        "Fotka ke zvětšení" to "Photo to upscale",
        "Vezme se v plném rozlišení, bez překódování" to
            "Taken at full resolution, without re-encoding",
        "Velikost zvětšení" to "Upscale size",
        "Fotka se rozdělí na dlaždice, každá se zvětší na 3200 px a slepí se" to
            "The photo is split into tiles, each upscaled to 3200 px and merged back",
        "Víc dlaždic = větší výsledek, ale úměrně delší běh. 2×2 je vyladěné výchozí." to
            "More tiles = a bigger result but a proportionally longer run. 2×2 is the tuned default.",

        "Později" to "Later",
        "Staženo" to "Downloaded",
        "Android se teď zeptá na potvrzení instalace." to
            "Android will now ask you to confirm the installation.",
        "Android potřebuje povolit instalaci z této aplikace." to
            "Android needs permission to install from this app.",
        "Průběh generování" to "Generation progress",
        "Živý průběh běžícího generování" to "Live progress of the running job",
        "Hotová videa" to "Finished videos",
        "Upozornění, když je video hotové" to "A notification when the video is done",
        "Připravuji…" to "Preparing…",
        "Generování se nepovedlo" to "Generation failed",

        "Přesně plátno, na kterém model vznikl (%s). Odsud je výsledek nejjistější." to
            "Exactly the canvas the model was trained on (%s). Results are the safest bet here.",
        "O %d %% víc bodů než plátno modelu (%s). Jde to, ale bude to déle trvat a detaily bývají měkčí. Ostřejší HD spíš vyjde z nativu a karty All in One → Zvětšit." to
            "%d %% more pixels than the model's canvas (%s). It works, but it takes longer and details tend to be softer. Sharper HD usually comes from the native size plus All in One → Upscale.",
        "Pod plátnem modelu (%s) – rychlejší, ale měkčí obraz a méně přesné tváře." to
            "Below the model's canvas (%s) — faster, but a softer picture and less accurate faces.",
        "Prakticky plátno modelu (%s) – tenhle rozdíl na výsledku nepoznáš." to
            "Practically the model's canvas (%s) — you will not see this difference.",
        " (čeká %d)" to " (%d waiting)",
        "Vyjde %d×%d px." to "Result: %d×%d px.",
        "Uloženo %d videí do Filmy/H3 Video." to "Saved %d videos to Movies/H3 Video.",
        "Verze %s (sestavení %d)" to "Version %s (build %d)",
        "Vygenerovat video" to "Generate video",
        "Vygenerovat skladbu" to "Generate a song",
        "Opravit fotku" to "Restore the photo",

        "Domalovat" to "Inpaint",
        "Začmáráš místo, napíšeš co tam má být, přepíše se jen ono" to
            "Scribble over a spot, type what belongs there, only that gets repainted",
        "Fotka, do které se maluje" to "The photo you paint into",
        "Fotka k domalování" to "Photo to inpaint",
        "Vyber fotku a pak prstem začmárej místo, které se má přemalovat" to
            "Pick a photo, then scribble over the spot to repaint",
        "Co má na tom místě být" to "What belongs in that spot",
        "Popiš to jako výsledný obraz, ne jako příkaz" to
            "Describe the finished picture, not a command",
        "dřevěná lavička pod stromem, dopolední světlo" to
            "a wooden bench under a tree, late morning light",
        "Čím domalovat" to "What to inpaint with",
        "Když se výsledek nepovede, zkus druhý model — každý kreslí jinak" to
            "If a result disappoints, try the other model — they paint differently",
        "Začmárej místo, které se přemaluje" to "Scribble over the spot to repaint",
        "Maluj s malým přesahem — okraje se prolnou samy. " to
            "Paint slightly past the edges — the transition blends itself. ",
        "Nejdřív začmárej místo" to "Scribble over a spot first",
        "Domalovat do masky" to "Inpaint the mask",
        "Vyber fotku, do které se má domalovávat." to "Pick a photo to inpaint into.",
        "Začmárej prstem místo, které se má přemalovat." to
            "Scribble over the spot that should be repainted.",
        "Napiš, co má na zamaskovaném místě být." to "Type what should be in the masked spot.",
        "Popiš celé místo i s okolím („muž v černé bundě na lavičce“), ne jen samotnou věc — model píše obraz, ne příkaz." to
            "Describe the whole spot with its surroundings (\"a man in a black jacket on a bench\"), not just the object — the model paints a picture, it does not follow orders.",
        "Načítám model na domalování" to "Loading the inpainting model",
        "Model na domalování + textový enkodér" to "Inpainting model + text encoder",
        "Vyřezávám okolí masky" to "Cropping around the mask",
        "Domalovávám do masky" to "Inpainting the mask",
        "Vlepuji domalovaný kus zpět" to "Stitching the repainted piece back",
        "Domalování do masky" to "Inpainting",
        "Odebrat" to "Remove",
        "Vybrat fotku" to "Pick a photo",
        "Malovat masku" to "Paint the mask",
        "Nejdřív napiš aspoň pár slov o tom, co chceš." to
            "Type at least a few words about what you want first.",
        "🌐 Přeložit do angličtiny" to "🌐 Translate to English",
        "🌐 Přeložit" to "🌐 Translate",
        "Překládám…" to "Translating…",
        "Překlad se nepovedl." to "The translation failed.",
        "Nejdřív něco napiš, ať je co překládat." to
            "Type something first, so there is text to translate.",
        "Napiš zadání česky a nech ho přeložit — obsah zůstane, jen bude anglicky." to
            "Write the prompt in your own language and have it translated — same content, just in English.",
        "Domaluje do masky to, co popíšeš — na tohle je trénovaný" to
            "Paints into the mask whatever you describe — that is what it was trained for",
        "posaď ho na dřevěnou lavičku pod stromem" to "sit him on a wooden bench under a tree",
        "Schovat navigační tlačítka" to "Hide the navigation buttons",
        "Víc místa na obrazovce; vytáhneš je přejetím zespodu" to
            "More room on screen; swipe up from the bottom to get them back",
        "Lišta s tlačítky je pryč, dokud ji nepotřebuješ — přejeď prstem od spodního okraje a na chvíli se ukáže." to
            "The button bar stays hidden until you need it — swipe up from the bottom edge and it appears for a moment.",
        "Lišta s tlačítky zůstává vidět pořád." to "The button bar stays visible all the time.",
        "Model a doladění" to "Model and tuning",
        "Doplňková LoRA" to "Extra LoRA",
        "Pomůže tam, kde model sám tápe — třeba na anatomii" to
            "Helps where the model is vague on its own — anatomy, for instance",
        "Na serveru není žádná LoRA pro tenhle model" to "The server has no LoRA for this model",
        "Žádná" to "None",
        "Síla LoRA" to "LoRA strength",
        "Kolem 0,8–1,0 bývá nejjistější; víc už deformuje okolí." to
            "Around 0.8–1.0 is the safe range; more starts deforming the surroundings.",
        "Síla přemalování" to "Repaint strength",
        "Kolik z původního místa se smí zahodit" to
            "How much of the original spot may be discarded",
        "1,00 = pod maskou vzniká všechno znovu. Na dokreslení detailu (ne výměnu obsahu) zkus 0,50–0,70 — tvar a póza zůstanou." to
            "1.00 = everything under the mask is generated from scratch. To add detail rather than replace content, try 0.50–0.70 — shape and pose stay.",
        "Paměť grafiky" to "GPU memory",
        "Když je plná, generování se táhne" to "When it is full, generating drags on",
        "Zjisti, kolik je na grafice volno, a případně uvolni, co si drží ComfyUI." to
            "Check how much room the GPU has and, if needed, release what ComfyUI is holding.",
        "Zjistit stav" to "Check",
        "Zjišťuji…" to "Checking…",
        "Uvolnit paměť" to "Free memory",
        "Uvolní se jen modely, které drží ComfyUI. Cizí programy appka nevypíná." to
            "Only models held by ComfyUI are released. The app never shuts down other programs.",
        "Volných %.1f z %.1f GB." to "%.1f of %.1f GB free.",
        "Grafika je volná, generování poběží naplno." to
            "The GPU is free, generating will run at full speed.",
        "Na obrázky to stačí; u videa se může model dohrávat z RAM." to
            "Enough for images; for video the model may have to stream from RAM.",
        "Málo místa — něco jiného na počítači grafiku drží. Zavři hru nebo prohlížeč a zkus uvolnit znovu." to
            "Not much room — something else on the PC is holding the GPU. Close a game or browser and try releasing again.",
        "Server o paměti grafiky nic neřekl." to "The server reported nothing about GPU memory.",
        "Nepodařilo se zeptat serveru na paměť grafiky." to
            "Could not ask the server about GPU memory.",
        "Jazyk" to "Language",
        "Podle telefonu" to "System",
        "Čeština" to "Czech",
        "Angličtina" to "English",
        "Jazyk rozhraní; nepřeložené části zůstanou česky." to
            "Interface language; untranslated parts stay in Czech.",

        "Čím zvětšit" to "How to upscale",
        "Dvě různé cesty — jedna dokresluje, druhá rekonstruuje" to
            "Two different routes — one invents detail, the other reconstructs it",
        "SeedVR2 (gigapixel)" to "SeedVR2 (gigapixel)",
        "DLSS 5 (rychlé)" to "DLSS 5 (fast)",
        "Difuzní model dokreslí detaily, které v předloze nejsou. Minuty až desítky minut." to
            "A diffusion model invents detail the source never had. Minutes to tens of minutes.",
        "NVIDIA Neural Rendering rekonstruuje, co ve fotce je. Sekundy, ale nic si nevymýšlí." to
            "NVIDIA Neural Rendering reconstructs what the photo holds. Seconds, but it invents nothing.",
        "Nastavení DLSS 5" to "DLSS 5 settings",
        "Neural Rendering na grafické kartě, výsledek za pár sekund" to
            "Neural Rendering on the graphics card, done in seconds",
        "Zvětšení" to "Upscaling",
        "1× jen doostřit" to "1× sharpen only",
        "Styl" to "Style",
        "Výchozí" to "Default",
        "Přirozený" to "Natural",
        "Filmový" to "Cinematic",
        "Nad 1.00 už runtime nic nepřidá; níž se výsledek přimíchává zpátky k předloze." to
            "Above 1.00 the runtime adds nothing more; below it the result blends back to the source.",
        "Rekonstruovat pleť" to "Reconstruct skin",
        "Model si sám najde kůži a dopočítá póry. Na fotky bez lidí to vypni." to
            "The model finds skin on its own and rebuilds pores. Turn it off for photos without people.",
        "Zvětšení 3× je „Ultra Performance\" — DLSS má na rekonstrukci nejmíň podkladu a výsledek bývá měkčí než při 2×." to
            "3× is \"Ultra Performance\" — DLSS has the least to reconstruct from and the result tends to be softer than 2×.",
        "Doostření DLSS 5" to "DLSS 5 sharpening",
        "NVIDIA Neural Rendering, žádný difuzní model" to
            "NVIDIA Neural Rendering, no diffusion model",
        "Rekonstrukce na grafické kartě, jde to rychle" to
            "Reconstruction on the graphics card, it goes fast",

        "Nejrychlejší. Fotorealismus za pár sekund, na text v obraze slabší." to
            "The fastest. Photorealism in seconds, weaker at text inside the image.",
        "NSFW Photorealistic v6.1 — nic neodmítá. LoRA s ním není potřeba." to
            "NSFW Photorealistic v6.1 — refuses nothing. No LoRA needed with it.",
        "Nedestilovaný základ. Poslouchá zadání líp než Turbo, ale trvá to násobně dýl." to
            "The undistilled base. Follows the brief better than Turbo, but takes several times longer.",
        "%d kroků" to "%d steps",

        "Odkud vzít melodii" to "Where the melody comes from",
        "Buď si ji model vymyslí, nebo ji vezme z nahrávky, kterou mu dáš" to
            "Either the model invents one, or it takes one from a recording you give it",
        "Nová skladba" to "New song",
        "Model si napíše noty i zpěv sám podle stylu a textu" to
            "The model writes both the score and the vocals itself, from style and lyrics",
        "Předělat nahrávku" to "Rework a recording",
        "Přepíše melodii z tvé nahrávky do not a zahraje ji v jiném stylu" to
            "Transcribes the melody from your recording into a score and plays it in another style",
        "Nahrávka" to "Recording",
        "Zatím žádná — vyber skladbu z telefonu" to "None yet — pick a track from your phone",
        "Vybrat nahrávku" to "Pick a recording",
        "Vybrat jinou" to "Pick a different one",
        "Odebrat nahrávku" to "Remove the recording",
        "Nahrávku se nepodařilo načíst. Zkus jinou." to
            "The recording could not be read. Try another one.",
        "Z nahrávky se vezme jen melodie. Zpěv i doprovod vzniknou znovu " to
            "Only the melody is taken from the recording. Vocals and backing are created anew ",
        "podle stylu a textu výš — z původního zvuku nezůstane nic." to
            "from the style and lyrics above — none of the original audio remains.",
        "Převzít i akordy" to "Take the chords too",
        "Drží i harmonii předlohy. Nový styl se pak prosadí míň." to
            "Keeps the source harmony as well. The new style then comes through less.",
        "Vyber nahrávku, ze které se má vzít melodie." to
            "Pick the recording the melody should come from.",
        "Z nahrávky se bere jen melodie — žádný zvuk z ní ve výsledku nezůstane." to
            "Only the melody is taken from the recording — none of its audio ends up in the result.",
        "Styl piš tak, jak má znít nová verze, ne jak zní původní nahrávka." to
            "Write the style for how the new version should sound, not how the original does.",
        "Text se lépe zpívá, když má podobný počet slabik jako původní." to
            "Lyrics sing better when the syllable count is close to the original.",
        "Odesílám nahrávku" to "Uploading the recording",
        "Načítám YuE2 a přepisovač" to "Loading YuE2 and the transcriber",
        "Přepisuji nahrávku do not" to "Transcribing the recording into a score",
        "Hraji ji v novém stylu" to "Playing it in the new style",
        "Tvořím hudbu podle melodie přepsané z nahrávky" to
            "Making the music from the melody transcribed from the recording",
        "Předělání nahrávky" to "Reworking a recording",
        "Spojení a odeslání nahrávky" to "Connecting and uploading the recording",
        "Nahrávka musí být na serveru, než se z ní vezme melodie" to
            "The recording has to reach the server before its melody can be taken",

        "Vlastní model" to "Custom model",
        "Vybrat model ze serveru" to "Pick a model from the server",
        "Soubor modelu" to "Model file",
        "Vedení promptem (cfg)" to "Prompt guidance (cfg)",
        "Víc kroků = víc detailu a času." to "More steps = more detail and more time.",
        "Na 1 si model zadání vykládá po svém. Kolem 2 začne poslouchat pózu a kompozici." to
            "At 1 the model reads the brief its own way. Around 2 it starts following pose and composition.",
        "Na cfg 1 nemá prompt žádnou váhu — destilované Turbo jede bez vedení. " to
            "At cfg 1 the prompt carries no weight — distilled Turbo runs without guidance. ",
        "Když model neposlouchá pózu, zvedni cfg na 2." to
            "When the model ignores the pose, raise cfg to 2.",
        "Vyber jiný soubor a karta přepne na „Vlastní model“." to
            "Pick a different file and the card switches to “Custom model”.",
        "Zobrazit i ostatní modely" to "Show the other models too",
        "Turbo a jeho finetuny jedou na 8–12 krocích, nedestilovaný základ na 25 a víc." to
            "Turbo and its finetunes run on 8–12 steps, the undistilled base on 25 and up.",
        "Destilovaný model chce 1. Vyšší hodnota má smysl jen u nedestilovaného, kolem 4." to
            "A distilled model wants 1. A higher value only makes sense on an undistilled one, around 4.",
        "Model v GGUF načte uzel z balíku ComfyUI-GGUF — bez něj běh skončí chybou." to
            "A GGUF model is loaded by a node from the ComfyUI-GGUF pack — without it the run fails.",
        "Seznam modelů se nepodařilo načíst — server neodpovídá." to
            "The model list could not be loaded — the server is not responding.",

        "Dlouhé video" to "Long video",
        "Dlouhé" to "Long",
        "Až šest navazujících úseků najednou, každý s vlastním zadáním" to
            "Up to six chained sections in one run, each with its own brief",
        "Odkud začít" to "Where to start",
        "Buď se naváže na hotové video, nebo se první záběr vyrobí" to
            "Either continue a finished video, or generate the first shot",
        "Navázat na video" to "Continue a video",
        "Začít od nuly" to "Start from scratch",
        "Vezme hotové video a plynule na jeho konec naváže další úseky" to
            "Takes a finished video and seamlessly chains more sections onto its end",
        "První záběr vznikne z popisu a další úseky na něj navážou" to
            "The first shot comes from your brief and the rest chain onto it",
        "Video, na které se navazuje" to "Video being continued",
        "Jeho konec se použije jako kontext prvního úseku" to
            "Its ending becomes the context for section one",
        "První záběr" to "First shot",
        "Vznikne z popisu a všechny úseky pak navazují na něj" to
            "Generated from the brief; every section chains onto it",
        "Rychlý první záběr" to "Fast first shot",
        "Úseky" to "Sections",
        "Každý je vlastní záběr — navazují na sebe v tomhle pořadí" to
            "Each is its own shot — they chain in this order",
        "Úsek %d" to "Section %d",
        "Odebrat úsek" to "Remove section",
        "Přidat úsek (max %d)" to "Add a section (max %d)",
        "Nepovinné — drží podobu postav a věcí ve všech úsecích" to
            "Optional — keeps people and things looking the same across sections",
        "Vybrat video z galerie" to "Pick a video from the gallery",
        "Vyber video, na které se má navázat." to "Pick the video to continue.",
        "Napiš, co má být v prvním záběru." to "Describe the first shot.",
        "Vyplň zadání aspoň u jednoho úseku." to "Fill in at least one section.",
        "Úseky bez zadání se přeskočí — do videa se nedostanou." to
            "Sections with no brief are skipped — they never reach the video.",
        "Generuji úseky" to "Generating sections",
        "Slepuji úseky do videa" to "Joining the sections into one video",
        "Generování úseků" to "Generating sections",
        "Načítám MiniMax H3" to "Loading MiniMax H3",
        "Připravuji navázání" to "Preparing the continuation",
        "MiniMax H3 (referenční váhy) + enkodér" to "MiniMax H3 (reference weights) + encoder",
        "Každý úsek je vlastní vzorkování, jede se popořadě" to
            "Each section is its own sampling pass, run in order",

        "Přemalovat ve videu" to "Repaint in video",
        "Vymění sledovaný kus záběru, zbytek nechá" to
            "Replaces the tracked part of the shot and leaves the rest",
        "Video, ve kterém se má přemalovávat" to "Video to repaint in",
        "Zpracuje se úsek od začátku, zbytek záběru i zvuk zůstanou" to
            "A stretch from the start is processed; the rest of the shot and the audio stay",
        "Co ve videu sledovat" to "What to track in the video",
        "Kolik objektů" to "How many objects",
        "Čím to nahradit" to "What to replace it with",
        "Fotky toho, co se má na sledovaném místě objevit" to
            "Photos of what should appear in the tracked spot",
        "Vyber video, ve kterém se má přemalovávat." to "Pick the video to repaint in.",
        "Přidej aspoň jednu fotku toho, čím se to má nahradit." to
            "Add at least one photo of the replacement.",

        "3D model" to "3D model",
        "3D" to "3D",
        "TRELLIS.2 — z fotky p\u0159edm\u011btu model se s\u00edt\u00ed a texturami" to
            "TRELLIS.2 — a textured mesh from a photo of an object",
        "Fotka p\u0159edm\u011btu" to "Photo of the object",
        "Pozad\u00ed odstran\u00ed server s\u00e1m — sta\u010d\u00ed b\u011b\u017en\u00e1 fotka z telefonu" to
            "The server removes the background — an ordinary phone photo is enough",
        "Co m\u00e1 z modelu vyl\u00e9zt" to "What you get out",
        "Rozd\u00edl nen\u00ed v tvaru, ale v tom, co se s modelem d\u00e1 d\u011blat d\u00e1l" to
            "The difference is not the shape, but what you can do with it afterwards",
        "Rychl\u00e1" to "Fast",
        "Pln\u00e9 textury (PBR)" to "Full textures (PBR)",
        "Detail" to "Detail",
        "Jemnost s\u00edt\u011b a velikost textury" to "Mesh detail and texture size",
        "Jemnost tvaru" to "Shape detail",
        "Textura" to "Texture",
        "3D model je hotov\u00fd" to "The 3D model is ready",
        "Na\u010d\u00edt\u00e1m TRELLIS.2" to "Loading TRELLIS.2",
        "Odstra\u0148uji pozad\u00ed" to "Removing the background",
        "Stav\u00edm tvar modelu" to "Building the shape",
        "Pe\u010du textury a rozbaluji UV" to "Baking textures and unwrapping UVs",
        "P\u0159eb\u00edr\u00e1m model" to "Fetching the model",
        "Stavba 3D modelu" to "Building the 3D model",
        "\u010cty\u0159i pr\u016fchody: struktura, tvar, zjemn\u011bn\u00ed, textura" to
            "Four passes: structure, shape, refinement, texture",
        "Vyber fotku p\u0159edm\u011btu, ze kter\u00e9 se m\u00e1 model ud\u011blat." to
            "Pick a photo of the object to build the model from.",

        "Kolik videa zpracovat" to "How much of the video to process",
        "Bere se \u00fasek od za\u010d\u00e1tku. Del\u0161\u00ed \u00fasek = v\u00edc sn\u00edmk\u016f k p\u0159egenerov\u00e1n\u00ed." to
            "A stretch from the start is taken. Longer stretch = more frames to regenerate.",
        "\u010c\u00edm to nahradit (nepovinn\u00e9)" to "What to replace it with (optional)",
        "Bez fotek se p\u0159emaluje jen podle popisu; s fotkou dr\u017e\u00ed podobu" to
            "Without photos it repaints from the description alone; a photo keeps the likeness",
        "Veřejné aktualizace fungují bez tokenu." to "Public updates work without a token.",
        "Token je potřeba jen pro soukromá vydání. Zůstane v telefonu." to
            "A token is only needed for private releases. It stays on your phone.",
        "Uložit a zkontrolovat" to "Save and check",
        "Přejít na veřejná vydání" to "Switch to public releases",
        "Soukromá vydání" to "Private releases",

        "Z telefonu" to "From phone",
        "Hledat na internetu" to "Search the internet",
        "Hledat obrázky na internetu" to "Search images on the internet",
        "Přepisovač LoRA" to "LoRA prompt writer",
        "Hledám a stahuji obrázky" to "Searching and downloading images",
        "Přenáším do telefonu %d / %d" to "Transferring to phone %d / %d",
        "Nejdřív v Nastavení vyplň adresu serveru." to "Enter the server address in Settings first.",
        "Nic se nenašlo." to "Nothing found.",
        "Server neodpovídá. Zkontroluj, že je počítač zapnutý a v telefonu běží Tailscale." to "The server is not responding. Check that the computer is on and Tailscale is running on the phone.",
        "Obrázek se nepodařilo přenést. Zkus hledat znovu." to "The image could not be transferred. Try searching again.",
        "Co hledáš" to "What are you looking for",
        "Hledat" to "Search",
        "Použít (%d)" to "Use (%d)",
        "Použít" to "Use",
        "Uběhlo %s · zbývá asi %s" to "%s elapsed · about %s left",
        "Uběhlo %s" to "%s elapsed",
        "Na serveru chybí balík ComfyUI-BingImageSelector, nebo ComfyUI od jeho instalace neproběhl restart." to "The ComfyUI-BingImageSelector package is missing on the server, or ComfyUI has not been restarted since it was installed.",
    )

    private val SLOVNIK_SB_MISTNE: Map<String, String> = mapOf(
        "Na počítači chybí modely pro kreslení storyboardu." to "The PC is missing the models for drawing the storyboard.",
        "Na počítači chybí model MiniMax H3 Image." to "The PC is missing the MiniMax H3 Image model.",
        "Na počítači chybí model Qwen Image 2.1, proto tu políčka nejde opravovat. Stáhneš ho na stránce Modely." to "The PC is missing the Qwen Image 2.1 model, so panels cannot be fixed here. Download it on the Models page.",
        "Telefonu došla paměť při práci s obrázkem. Zavři jiné aplikace a zkus to znovu." to "The phone ran out of memory while working with the image. Close other apps and try again.",
        "Nepovedlo se to: %s" to "It did not work: %s",
        "Scénář pojmenoval postavy jinak než ty. Vyber v plánu, komu patří fotka, a pak dej Nakreslit storyboard." to "The script named the characters differently than you did. Choose in the plan who the photo belongs to, then tap Draw storyboard.",
        "Chybí plán storyboardu. Nejdřív ho nech navrhnout." to "The storyboard plan is missing. Have it drafted first.",
        "Na počítači chybí LoRA storyboardu (%s). Bez ní místní storyboard nakreslit nejde." to "The PC is missing the storyboard LoRA (%s). The storyboard cannot be drawn on the PC without it.",
        "políčko %d: %s" to "panel %d: %s",
        "Přepsaný řádek mluví o postavě, kterou plán nezná (%s). Na listu by chyběla — plán počítá jen s postavami: %s. Novou postavu doplň v zadání a nech storyboard navrhnout znovu, nebo řádek přepiš bez ní. Když ti to nevadí, dej Nakreslit storyboard ještě jednou." to "The rewritten line mentions a character the plan does not know (%s). It would be missing on the sheet — the plan only works with these characters: %s. Add the new character to the brief and have the storyboard drafted again, or rewrite the line without it. If you do not mind, tap Draw storyboard once more.",
        "Není co opravovat — list ještě není nakreslený." to "Nothing to fix — the sheet has not been drawn yet.",
        "Zapínám ComfyUI na počítači…" to "Starting ComfyUI on the PC…",
        "Počítač neodpověděl (%s). Zkontroluj spojení a zkus to znovu." to "The PC did not respond (%s). Check the connection and try again.",
        "ComfyUI ohlásilo chybu při kreslení." to "ComfyUI reported an error while drawing.",
        "Kreslení na počítači doběhlo, ale žádný obrázek neuložilo. Zkus to znovu." to "Drawing on the PC finished but saved no image. Try again.",
        "Ve frontě na počítači, před tebou %d" to "In the queue on the PC, %d ahead of you",
        "ComfyUI se na počítači mezitím restartovalo a rozdělaná úloha se ztratila. Spusť to znovu." to "ComfyUI on the PC restarted in the meantime and the job in progress was lost. Start it again.",
        "Obrázek z počítače se nepodařilo přečíst." to "The image from the PC could not be read.",
        "Claude" to "Claude",
        "Plán psal Claude i místní model." to "Both Claude and the local model wrote the plan.",
        "Plán napsal Claude." to "Claude wrote the plan.",
        "Plán napsal místní model." to "The local model wrote the plan.",
        "Tvou větu přeložil Claude, políčko nakreslil počítač." to "Claude translated your sentence, the PC drew the panel.",
        "Tvou větu přeložil místní model, políčko nakreslil počítač." to "The local model translated your sentence, the PC drew the panel.",
        "Claude píše scénář a plán" to "Claude is writing the script and the plan",
        "Claude přepisuje plán" to "Claude is rewriting the plan",
        "Claude překládá opravu" to "Claude is translating the fix",
        "Místní model píše scénář" to "The local model is writing the script",
        "Místní model píše plán políček" to "The local model is writing the panel plan",
        "Místní model překládá opravu" to "The local model is translating the fix",
        "Počítač neodpověděl. Zkontroluj, že běží a je připojený." to "The PC did not answer. Check that it is running and connected.",
        "Počítač ještě neumí nechat plán psát Clauda. Aktualizuj na něm PocketComfy, nebo přepni psaní na místní model." to "The PC cannot let Claude write the plan yet. Update PocketComfy on it, or switch the writing to the local model.",
        "Počítač ještě neumí nechat plán psát Clauda. Aktualizuj na něm PocketComfy." to "The PC cannot let Claude write the plan yet. Update PocketComfy on it.",
        "Počítač nepotvrdil, že plán napsal Claude. Aktualizuj na něm PocketComfy." to "The PC did not confirm that Claude wrote the plan. Update PocketComfy on it.",
        "Teď psát nemůže." to "It cannot write right now.",
        "Teď píše místní model. Spusť to znovu." to "The local model writes now. Start it again.",
        "Obvykle do dvou minut. Claude píše přes internet, počítač zatím nekreslí." to "Usually within two minutes. Claude writes over the internet, the PC is not drawing yet.",
        "Přepnout na místní model" to "Switch to the local model",
        "Přepnout na Clauda" to "Switch to Claude",
        "Stáhnout místní model" to "Download the local model",
        "Kdo napíše plán?" to "Who writes the plan?",
        "Kdo napíše přepsaná políčka?" to "Who writes the changed panels?",
        "Kdo přeloží větu opravy?" to "Who translates the fix?",
        "Scénář, plán políček a opravy napíše Claude přes internet. Čerpá limit tvého předplatného Claude. List vždy kreslí počítač." to "Claude writes the script, the panel plan and the fixes over the internet. It uses the limit of your Claude plan. The PC always draws the sheet.",
        "Scénář, plán políček a opravy napíše model na tvém počítači, bez internetu. List vždy kreslí počítač." to "A model on your PC writes the script, the panel plan and the fixes, without the internet. The PC always draws the sheet.",
        "Píšu scénář" to "Writing the script",
        "Obvykle do minuty; poprvé se k tomu čtvrt minuty načítá model." to "Usually within a minute; the first time the model also loads for a quarter of a minute.",
        "Píšu plán políček" to "Writing the panel plan",
        "Obvykle minutu až minutu a půl." to "Usually a minute to a minute and a half.",
        "Kreslím postavy" to "Drawing characters",
        "První postava asi minutu a půl, každá další čtvrt minuty." to "The first character takes about a minute and a half, each further one a quarter of a minute.",
        "experimentální" to "experimental",

        "Storyboard na počítači (experimentální)" to "Storyboard on the PC (experimental)",
        "Kreslím list" to "Drawing the sheet",
        "Obvykle minutu a čtvrt." to "Usually a minute and a quarter.",
        "Kreslím opravu" to "Drawing the fix",
        "Fotku se nepodařilo načíst. Zkus jinou, nebo ji nejdřív stáhni do telefonu." to "The photo could not be loaded. Try another one, or download it to the phone first.",
        "Fotku jsem nepřidala — storyboard se zrovna dělá. Přidej ji, až doběhne." to "The photo was not added — the storyboard is being made right now. Add it once it finishes.",
        "Uloženo do galerie." to "Saved to the gallery.",
        "List se nepodařilo uložit do galerie." to "The sheet could not be saved to the gallery.",
        "List se nepodařilo připravit pro film." to "The sheet could not be prepared for the film.",
        "List se do Filmu ze storyboardu nepodařilo vložit. Zkus to znovu." to "The sheet could not be inserted into Film from storyboard. Try again.",
        "Počítač už pět minut neodpovídá. Zkontroluj, že běží a je připojený; rozdělané kreslení na něm mohlo doběhnout — zkus to znovu." to "The PC has not responded for five minutes. Check that it is running and connected; the drawing in progress may have finished on it — try again.",
        "Kreslení trvá přes čtvrt hodiny, což není normální, proto jsem ho ukončila. Zkus to znovu." to "Drawing has taken over a quarter of an hour, which is not normal, so it was stopped. Try again.",
        "Počítač neodpovídá, zkouším to dál…" to "The PC is not responding, still trying…",
        "Napiš, co se má ve storyboardu stát." to "Write what should happen in the storyboard.",
        "Zadání je o %d znaků delší, než počítač zvládne (nejvýš %d). Zkrať ho." to "The brief is %d characters longer than the PC can handle (at most %d). Shorten it.",
        "Doplň jméno postavy, nebo ji odeber." to "Fill in the character's name, or remove the character.",
        "Dvě postavy mají stejné jméno." to "Two characters have the same name.",
        "Vyber v plánu, komu patří fotka postavy %s — scénář ji pojmenoval jinak." to "Choose in the plan who the photo of %s belongs to — the script named the character differently.",
        "Načítám…" to "Loading…",
        "Kreslí MiniMax H3 Image" to "Drawn by MiniMax H3 Image",
        "Zkušební funkce: některá políčka můžou vyjít s chybou, jdou opravit jednotlivě." to "Trial feature: some panels may come out with a mistake; they can be fixed one by one.",
        "Storyboard se právě dělá — zadání teď nejde měnit. Zrušit ho můžeš dole." to "The storyboard is being made — the brief cannot be changed now. You can cancel it below.",
        "Co se má stát?" to "What should happen?",
        "Popiš česky příběh nebo vlož hotový scénář…" to "Describe the story or paste a finished script…",
        "%d z %d znaků" to "%d of %d characters",
        "Kolik políček?" to "How many panels?",
        "%d políček" to "%d panels",
        "%d políčka" to "%d panels",
        "Formát filmu" to "Film format",
        "List bude %d × %d bodů." to "The sheet will be %d × %d pixels.",
        "Postup" to "Steps",
        "Nejdřív mi ukázat plán" to "Show me the plan first",
        "Před kreslením uvidíš políčka a můžeš je přepsat." to "Before drawing you will see the panels and can rewrite them.",
        "náhodný seed" to "random seed",
        "seed %d" to "seed %d",
        "LoRA %.2f" to "LoRA %.2f",
        "Každé kreslení dá jiný list." to "Every drawing gives a different sheet.",
        "Seed" to "Seed",
        "Nepovinné" to "Optional",
        "Jméno postavy" to "Character name",
        "Odebrat postavu" to "Remove character",
        "Bez fotky: vzhled vymyslí appka podle příběhu." to "No photo: the app makes up the look from the story.",
        "Knihovna postav" to "Character library",
        "Odebrat fotku" to "Remove photo",
        "Nejvýš %d postavy s vlastní fotkou." to "At most %d characters with their own photo.",
        "Bez postav tady: jména i vzhled vezme appka z příběhu." to "No characters here: the app takes names and looks from the story.",
        "Postava v knihovně nemá fotku — jméno jsem doplnila, vzhled vymyslí appka." to "The library character has no photo — the name was filled in, the app will make up the look.",
        "Plán storyboardu" to "Storyboard plan",
        "%d políček · %s" to "%d panels · %s",
        "%d políčka · %s" to "%d panels · %s",
        "Klepnutím na políčko jeho řádek přepíšeš." to "Tap a panel to rewrite its line.",
        "Přepsáno — plán políčka se napíše znovu při kreslení." to "Rewritten — the panel plan will be written again when drawing.",
        "Upravit zadání" to "Edit brief",
        "Políčko %d" to "Panel %d",
        "Co je v políčku vidět" to "What the panel shows",
        "Plán počítá jen s postavami: %s. Novou postavu takhle nepřidáš — doplň ji v zadání a nech storyboard navrhnout znovu." to "The plan only works with these characters: %s. You cannot add a new character this way — add it to the brief and have the storyboard drafted again.",
        "Napiš text políčka" to "Write the panel text",
        "Zpět k zadání?" to "Back to the brief?",
        "Plán i přepsané řádky se zahodí. Zadání, postavy a volby zůstanou." to "The plan and rewritten lines will be discarded. The brief, characters and options stay.",
        "Zpět k zadání" to "Back to the brief",
        "Komu patří fotka?" to "Who does the photo belong to?",
        "Postavu „%s“ scénář pojmenoval jinak. Vyber, komu v plánu tahle fotka patří." to "The script named the character „%s“ differently. Choose who in the plan this photo belongs to.",
        "Fotku nepoužít" to "Do not use the photo",
        "Fotka postavy „%s“ se nepoužije." to "The photo of „%s“ will not be used.",
        "Fotka postavy „%s“ patří postavě %s." to "The photo of „%s“ belongs to %s.",
        "Změnit" to "Change",
        "Načítám list…" to "Loading the sheet…",
        "Hotový storyboard" to "Finished storyboard",
        "Klepnutím na políčko ho opravíš." to "Tap a panel to fix it.",
        "Přiblížit" to "Zoom in",
        "Oprava políčka %d" to "Fix of panel %d",
        "Nové" to "New",
        "Dole vyber Použít, nebo Vrátit." to "Choose Use or Undo below.",
        "Zavřít políčko" to "Close panel",
        "Co chceš v políčku %d změnit?" to "What do you want to change in panel %d?",
        "Napiš, co se má v políčku změnit." to "Write what should change in the panel.",
        "Opravit políčko %d" to "Fix panel %d",
        "Nakreslit znovu" to "Draw again",
        "Nakreslit znovu: stejný plán, nový seed. Seed tohoto listu: %d" to "Draw again: same plan, new seed. Seed of this sheet: %d",
        "Zpět k plánu" to "Back to the plan",
        "Nový storyboard" to "New storyboard",
        "Nakreslit celý list znovu?" to "Draw the whole sheet again?",
        "Tenhle list má opravená políčka. Nové kreslení udělá celý list znovu a opravy zmizí. Chceš-li list mít, nejdřív ho ulož." to "This sheet has fixed panels. Drawing again redoes the whole sheet and the fixes disappear. If you want to keep the sheet, save it first.",
        "Zpět k plánu?" to "Back to the plan?",
        "Tenhle list zmizí; plán zůstane a můžeš ho přepsat a nakreslit znovu. Chceš-li list mít, nejdřív ho ulož." to "This sheet will disappear; the plan stays and you can rewrite it and draw again. If you want to keep the sheet, save it first.",
        "Začít nový storyboard?" to "Start a new storyboard?",
        "Tenhle list i plán zmizí; zadání, postavy a volby zůstanou a můžeš je upravit. Chceš-li list mít, nejdřív ho ulož." to "This sheet and plan will disappear; the brief, characters and options stay and you can edit them. If you want to keep the sheet, save it first.",
        "Začít nový" to "Start new",
        "Navrhnout storyboard" to "Draft storyboard",
        "Nakreslit storyboard" to "Draw storyboard",
        "Použít ve filmu" to "Use in film",
        "Nahradit rozdělaný film?" to "Replace the film in progress?",
        "Ve Filmu ze storyboardu už máš rozdělaný storyboard nebo scénář. Vložením tohoto listu se nahradí." to "Film from storyboard already has a storyboard or script in progress. Inserting this sheet replaces it.",
        "Vložit do filmu" to "Insert into film",
        "Storyboard z příběhu na počítači" to "Storyboard from a story, drawn on the PC",
        "Napíšeš příběh a počítač z něj sám nakreslí celý storyboard. Zkušební funkce: některá políčka můžou vyjít s chybou, jdou opravit jednotlivě." to "You write a story and the PC draws the whole storyboard from it. Trial feature: some panels may come out with a mistake; they can be fixed one by one.",
        "Stáhnout, co chybí" to "Download what is missing",
        "Způsob kreslení" to "How to draw it",
        "Dosavadní způsob" to "The usual way",
        "Místně na počítači" to "Locally on the PC",
        "Napíšeš příběh a počítač sám navrhne políčka i postavy a nakreslí celý list." to "You write a story and the PC plans the panels and characters and draws the whole sheet by itself.",
        "Popíšeš děj nebo políčka a list nakreslí model, který si vybereš." to "You describe the plot or the panels and the sheet is drawn by the model you choose.",
        "PocketComfy na počítači tuhle funkci ještě neumí. Aktualizuj ho na počítači a zkus to znovu." to "PocketComfy on the PC does not have this feature yet. Update it on the PC and try again.",
        "Počítač teď neodpovídá, takže nejde zjistit, jestli má všechno potřebné." to "The PC is not responding right now, so it cannot be checked whether it has everything needed.",
        "Zjišťuji, jestli má počítač všechno potřebné…" to "Checking whether the PC has everything needed…",
        "Kreslím postavy %d/%d" to "Drawing characters %d/%d",
        "Překládám opravu" to "Translating the fix",
        "Kreslím opravu políčka %d" to "Drawing the fix of panel %d",
        "Zadání je moc dlouhé (%d znaků). Nejvýš jich smí být %d, zkrať ho prosím." to "The brief is too long (%d characters). At most %d are allowed, please shorten it.",
        "Scénář má %d políček místo %d. Zkus to znovu." to "The script has %d panels instead of %d. Try again.",
        "Ve scénáři není žádná postava. Napiš, kdo v příběhu je." to "There is no character in the script. Write who is in the story.",
        "Plán má %d políček místo %d. Zkus to znovu." to "The plan has %d panels instead of %d. Try again.",
        "Počítač nevrátil scénář s %d políčky. Zkus to znovu." to "The PC did not return a script with %d panels. Try again.",
        "Počítač nevrátil plán s %d políčky. Zkus to znovu." to "The PC did not return a plan with %d panels. Try again.",
        "Počítač větu opravy nepřeložil. Zkus to znovu." to "The PC did not translate the fix sentence. Try again.",
        "Počítač krok nezaložil. Zkus to znovu." to "The PC did not start the step. Try again.",
        "Počítač přestal odpovídat (%s). Zkontroluj, že běží a je připojený, a zkus to znovu." to "The PC stopped responding (%s). Check that it is running and connected, and try again.",
        "Počítač místní storyboard neumí (starší spouštěč)." to "The PC cannot draw the storyboard (older launcher).",
        "Počítač dopisuje jinou práci, storyboard je na řadě hned po ní." to "The PC is finishing other writing; the storyboard is next in line.",
        "Počítači to trvá moc dlouho, krok jsem ukončila. Zkus to znovu." to "It is taking the PC too long, so the step was stopped. Try again.",
        "Počítač neodpověděl (%s). Zkontroluj, že běží a je připojený." to "The PC did not respond (%s). Check that it is running and connected.",
        "Zadání je moc dlouhé, počítač ho nepřijal. Zkrať ho prosím." to "The brief is too long and the PC did not accept it. Please shorten it.",
        "Počítač to nezvládl: %s" to "The PC could not do it: %s",
    )
}
