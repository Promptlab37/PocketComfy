package cz.promptlab.h3video.data

internal val SLOVNIK_F: Map<String, String> = mapOf(

    "Vylepšuji…" to "Enhancing…",
    "Vylepšuji zadání" to "Enhancing the prompt",
    "Přeloží zadání do angličtiny a doplní podrobnosti." to "Translates your prompt into English and adds detail.",
    "Automaticky vylepšit zadání" to "Auto-enhance prompt",
    "Při generování přeloží zadání do angličtiny a doplní podrobnosti." to
        "When generating, translates your prompt into English and adds detail.",
    "Rozvede děj a doplní podrobnosti." to "Expands the story and adds detail.",
    "Jen přeložit" to "Translate only",
    "Přeložit do angličtiny" to "Translate into English",
    "Přeložit vše do angličtiny" to "Translate all into English",
    "Použité zadání" to "Prompt used",
    "Vylepšené" to "Enhanced",
    "Vylepšení zadání přeskočeno – na serveru chybí model pro vylepšení (models/LLM)." to
        "Prompt enhancement skipped – the server is missing the enhancement model (models/LLM).",
    "Vylepšení zadání přeskočeno – na serveru chybí uzly llama.cpp." to
        "Prompt enhancement skipped – the server is missing the llama.cpp nodes.",

    "Co se má ve videu dít" to "What should happen in the video",
    "Co je v záběru a co se děje" to "What is in the shot and what happens",
    "Co je vidět a co je slyšet" to "What you see and what you hear",
    "Obličej a účes z <Picture 1>, oblečení z <Picture 2>" to "Face and hairstyle from <Picture 1>, outfit from <Picture 2>",
    "Žena jde ulicí plnou neonů, kamera stojí" to "A woman walks through a neon-lit street, static camera",
    "Moderátorka v tmavě modrém studiu mluví do kamery…" to "A news anchor in a dark blue studio speaks to the camera…",
    "Deštivá noční ulice, neony, vzdálený provoz a déšť bubnuje na plech…" to
        "A rainy night street, neon signs, distant traffic and rain on metal…",
    "odstraň škrábance, obnov barvy" to "remove scratches, restore colors",
    "mladá žena s krátkými zrzavými vlasy, černá kožená bunda" to "young woman with short red hair, black leather jacket",
    "noční ulice ve městě s neonovými nápisy" to "night city street with neon signs",
    "člověk tančí" to "a person dancing",
    "Večer, teplé světlo lampy, déšť na oknech" to "Evening, warm lamp light, rain on the windows",
    "Rytíř ve stříbrné zbroji tančí v mlhavém lese" to "A knight in silver armor dances in a misty forest",
    "Vyměň pozadí za rušnou ulici v noci" to "Replace the background with a busy city street at night",
    "Žena v červených šatech tančí na slunné terase" to "A woman in a red dress dancing on a sunny terrace",
    "Muž v lesklé stříbrné astronautské helmě" to "A man wearing a shiny silver astronaut helmet",
    "hlava" to "head",
    "Krátce, třeba „hlava“ nebo „červené auto“. SAM 3 to najde na každém snímku" to
        "Keep it short, e.g. “head” or “the red car”. SAM 3 finds it in every frame",
    "Muž vejde do prázdného skladu, filmově, kamera stojí" to "A man walks into an empty warehouse, cinematic, static camera",
    "Scéna pokračuje — otočí se ke kameře" to "The scene continues — he turns towards the camera",
    "Scéna plynule pokračuje" to "The scene continues seamlessly",

    "8 kroků místo 50 — asi dvakrát rychlejší, méně detailu." to "8 steps instead of 50 — about twice as fast, less detail.",
    "<Picture 1> je vždy ta, která se upravuje" to "<Picture 1> is always the one being edited",
    "Až 3 předlohy navíc (osoba, oblečení, předmět); v zadání je popiš slovy" to
        "Up to 3 extra references (person, outfit, object); describe them in words in the prompt",
    "Až 5 předloh navíc; v zadání je označ <Picture 2> až <Picture 6>" to
        "Up to 5 extra references; refer to them as <Picture 2> to <Picture 6> in the prompt",
    "Bere se úsek od začátku. Delší úsek = víc snímků k přegenerování." to
        "The clip is taken from the start. A longer clip means more frames to regenerate.",
    "Bez fotek se přemaluje jen podle popisu; s fotkou drží podobu" to
        "Without photos it repaints from the description only; with a photo it keeps the likeness",
    "Claude list nepřečetl (%s) — četla ho appka." to "Claude did not read the sheet (%s) — the app read it.",
    "Claude na počítači neodpověděl" to "Claude on the computer did not respond",
    "Claude nepsal (%s) — psal místní model." to "Claude did not write (%s) — the local model wrote it.",
    "Claude scénář nepřečetl (%s) — četla ho appka." to "Claude did not read the script (%s) — the app read it.",
    "Claude to odmítl napsat" to "Claude declined to write it",
    "neodpověděl" to "did not respond",
    "LoRA" to "LoRA",
    "Turbo LoRA" to "Turbo LoRA",
    "MiniMax H3 fl2va — pro video z obrázku vždy" to "MiniMax H3 fl2va — always for video from an image",
    "Na serveru chybí balík ComfyUI-llama-cpp_vlm — bez něj překladač nepojede." to
        "The server is missing the ComfyUI-llama-cpp_vlm package — the translator cannot run without it.",
    "Server nemá uzly llama.cpp — bez nich vylepšovač prodloužení nejede." to
        "The server has no llama.cpp nodes — the extension enhancer cannot run without them.",
    "Tahle karta už v aplikaci není." to "This card is no longer in the app.",
    "podle fotky · 4 Mpx" to "from the photo · 4 MP",
)
