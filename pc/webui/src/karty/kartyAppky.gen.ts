export const MODY = [
  {
    "id": "PROJEKT",
    "title": "Projekt",
    "short": "Projekt",
    "detail": "Záběry v pořadí, jejich popisy a hotové výsledky na jednom místě"
  },
  {
    "id": "ALLINONE",
    "title": "All in One",
    "short": "All in One",
    "detail": "Z textu, obrázků i referencí, klíčové snímky a prodloužení"
  },
  {
    "id": "TALK",
    "title": "Dialogy",
    "short": "Dialogy",
    "detail": "Postavy z fotek řeknou, co napíšeš"
  },
  {
    "id": "LONG",
    "title": "Dlouhé video",
    "short": "Dlouhé",
    "detail": "Až šest navazujících úseků najednou, každý s vlastním zadáním"
  },
  {
    "id": "THREESTEP",
    "title": "Rychlé video",
    "short": "Rychlé video",
    "detail": "Rychlé video z textu — tři kroky, zvětšení v latentu, dva kroky navrch"
  },
  {
    "id": "IMAGE",
    "title": "Obrázek",
    "short": "Obrázek",
    "detail": "Nová fotka z textu"
  },
  {
    "id": "H3IMAGE",
    "title": "H3 Image",
    "short": "H3 Image",
    "detail": "Obrázek z textu, úprava podle fotek nebo storyboard"
  },
  {
    "id": "SBLIST",
    "title": "Storyboard",
    "short": "Storyboard 3×3",
    "detail": "Z děje devět záběrů jako jeden storyboard"
  },
  {
    "id": "EDIT",
    "title": "Úprava obrázku",
    "short": "Úprava",
    "detail": "Změní hotovou fotku podle popisu, tvář zůstane"
  },
  {
    "id": "ANGLE",
    "title": "Úhel kamery",
    "short": "Úhel",
    "detail": "Tentýž objekt z jiné strany — 96 pevných póz, bez psaní"
  },
  {
    "id": "RESTORE",
    "title": "Oprava fotky",
    "short": "Oprava",
    "detail": "Stará či poškozená fotka jako nová, i barevně"
  },
  {
    "id": "FACESWAP",
    "title": "Výměna tváře",
    "short": "Tvář",
    "detail": "Začmáráš obličej, vybereš novou tvář, hotovo"
  },
  {
    "id": "INPAINT",
    "title": "Domalovat",
    "short": "Domalovat",
    "detail": "Začmáráš místo, napíšeš co tam má být, přepíše se jen ono"
  },
  {
    "id": "MODEL3D",
    "title": "3D model",
    "short": "3D",
    "detail": "TRELLIS.2 — z fotky předmětu model se sítí a texturami"
  },
  {
    "id": "UPSCALE",
    "title": "Zvětšit fotku",
    "short": "Zvětšit fotku",
    "detail": "SeedVR2 gigapixel — fotka ve velkém rozlišení"
  },
  {
    "id": "MUSIC",
    "title": "Hudba",
    "short": "Hudba",
    "detail": "YuE2 nebo ACE Music — celá píseň z textu"
  },
  {
    "id": "DANCE",
    "title": "Dance",
    "short": "Dance",
    "detail": "Z fotky a hudby video, kde ten člověk tančí do rytmu"
  },
  {
    "id": "ANIMATE",
    "title": "Wan Animate",
    "short": "Animate",
    "detail": "Postava z fotky zopakuje pohyb z videa"
  },
  {
    "id": "LONGMM",
    "title": "Long MiniMax",
    "short": "Long MM",
    "detail": "Záběr po záběru na jednu scénu, navazuje se přes latent"
  },
  {
    "id": "SBFILM",
    "title": "Film ze storyboardu",
    "short": "Storyboard",
    "detail": "Ze storyboardu jedno video, délka podle panelů"
  },
  {
    "id": "SCENAR",
    "title": "Obrázkový scénář",
    "short": "Scénář",
    "detail": "Scény z obrázků nebo textu za sebou, s postavami a replikami"
  },
  {
    "id": "PREVIS",
    "title": "Režie scény",
    "short": "Režie scény",
    "detail": "Rozestav postavy a kameru, video se natočí podle nich"
  },
  {
    "id": "POHYB",
    "title": "Pohyb postavy",
    "short": "Pohyb postavy",
    "detail": "Postava z fotky tančí do hudby nebo zopakuje pohyb z videa"
  },
  {
    "id": "UPRAVA_VIDEA",
    "title": "Upravit video",
    "short": "Upravit video",
    "detail": "Změní obsah hotového videa, zbytek záběru zůstane"
  },
  {
    "id": "VYLEPSENI_VIDEA",
    "title": "Vylepšit video",
    "short": "Vylepšit video",
    "detail": "Zvětší hotové video nebo ho zplynulí"
  },
  {
    "id": "CHAT",
    "title": "Chat",
    "short": "Chat",
    "detail": "Rozhovor s necenzurovaným jazykovým modelem na tvém počítači"
  }
] as const;

export type IdKarty = (typeof MODY)[number]["id"];

export const SKUPINY: { id: string; title: string; karty: IdKarty[]; nastroje: { id: string; title: string; karty: IdKarty[]; volby: string[] }[] }[] = [
  {
    "id": "VIDEO",
    "title": "Video",
    "karty": [
      "ALLINONE",
      "THREESTEP",
      "LONGMM",
      "TALK",
      "SBFILM",
      "SCENAR",
      "SBLIST",
      "PREVIS",
      "POHYB",
      "UPRAVA_VIDEA",
      "VYLEPSENI_VIDEA"
    ],
    "nastroje": [
      {
        "id": "VIDEO",
        "title": "Video",
        "karty": [
          "ALLINONE",
          "THREESTEP",
          "LONGMM"
        ],
        "volby": [
          "Všechny možnosti",
          "Rychlý návrh",
          "Navazující záběry"
        ]
      },
      {
        "id": "DIALOGY",
        "title": "Dialogy",
        "karty": [
          "TALK"
        ],
        "volby": [
          "Dialogy"
        ]
      },
      {
        "id": "FILM",
        "title": "Film",
        "karty": [
          "SBFILM",
          "SCENAR",
          "SBLIST"
        ],
        "volby": [
          "Ze storyboardu",
          "Ze scén",
          "Nakreslit storyboard"
        ]
      },
      {
        "id": "REZIE",
        "title": "Režie scény",
        "karty": [
          "PREVIS"
        ],
        "volby": [
          "Režie scény"
        ]
      },
      {
        "id": "POHYB",
        "title": "Pohyb postavy",
        "karty": [
          "POHYB"
        ],
        "volby": [
          "Pohyb postavy"
        ]
      },
      {
        "id": "UPRAVIT_VIDEO",
        "title": "Upravit video",
        "karty": [
          "UPRAVA_VIDEA",
          "VYLEPSENI_VIDEA"
        ],
        "volby": [
          "Změnit obsah",
          "Zlepšit kvalitu"
        ]
      }
    ]
  },
  {
    "id": "OBRAZEK",
    "title": "Obrázek",
    "karty": [
      "IMAGE",
      "EDIT",
      "INPAINT",
      "FACESWAP",
      "ANGLE",
      "UPSCALE",
      "RESTORE"
    ],
    "nastroje": [
      {
        "id": "OBRAZEK",
        "title": "Obrázek",
        "karty": [
          "IMAGE",
          "EDIT"
        ],
        "volby": [
          "Z textu",
          "S fotkou"
        ]
      },
      {
        "id": "RETUS",
        "title": "Retuš",
        "karty": [
          "INPAINT",
          "FACESWAP"
        ],
        "volby": [
          "Domalovat a rozšířit",
          "Vyměnit tvář"
        ]
      },
      {
        "id": "UHEL",
        "title": "Úhel kamery",
        "karty": [
          "ANGLE"
        ],
        "volby": [
          "Úhel kamery"
        ]
      },
      {
        "id": "VYLEPSIT_FOTKU",
        "title": "Vylepšit fotku",
        "karty": [
          "UPSCALE",
          "RESTORE"
        ],
        "volby": [
          "Zvětšit",
          "Opravit starou fotku"
        ]
      }
    ]
  },
  {
    "id": "ZVUK",
    "title": "Zvuk",
    "karty": [
      "MUSIC"
    ],
    "nastroje": [
      {
        "id": "HUDBA",
        "title": "Hudba",
        "karty": [
          "MUSIC"
        ],
        "volby": [
          "Hudba"
        ]
      }
    ]
  },
  {
    "id": "TRID",
    "title": "3D",
    "karty": [
      "MODEL3D"
    ],
    "nastroje": [
      {
        "id": "MODEL3D",
        "title": "3D model",
        "karty": [
          "MODEL3D"
        ],
        "volby": [
          "3D model"
        ]
      }
    ]
  },
  {
    "id": "CHAT",
    "title": "Chat",
    "karty": [
      "CHAT"
    ],
    "nastroje": [
      {
        "id": "CHAT",
        "title": "Chat",
        "karty": [
          "CHAT"
        ],
        "volby": [
          "Chat"
        ]
      }
    ]
  }
];
