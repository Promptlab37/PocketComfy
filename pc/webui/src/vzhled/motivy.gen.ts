export interface MotivAppky {
  id: string;
  nazev: string;
  bg: string;
  surface1: string;
  surface2: string;
  outline: string;
  primary: string;
  accent: string;
  textHi: string;
  textMid: string;
  textLow: string;
  cta: string[];
  naAkcentu: string;
  zare: { x: number; y: number; barva: string }[];
  popiskyMono: boolean;
  popisekBarva: string;
  pismaPromptLab: boolean;
}

export const MOTIVY: MotivAppky[] = [
  {
    "id": "SALVEJ",
    "nazev": "Šalvěj",
    "bg": "#121614",
    "surface1": "#1a201d",
    "surface2": "#151a17",
    "outline": "#2b332f",
    "primary": "#9bd1b0",
    "accent": "#b7e3c8",
    "textHi": "#ecf1ee",
    "textMid": "#b1bdb6",
    "textLow": "#8a968f",
    "cta": [
      "#9bd1b0",
      "#9bd1b0"
    ],
    "naAkcentu": "#0f1d15",
    "zare": [],
    "popiskyMono": false,
    "popisekBarva": "#ecf1ee",
    "pismaPromptLab": true
  },
  {
    "id": "AURORA",
    "nazev": "Aurora",
    "bg": "#070814",
    "surface1": "#13142a",
    "surface2": "#0e0f20",
    "outline": "#2a2b45",
    "primary": "#fd79a8",
    "accent": "#7ef4f0",
    "textHi": "#f4f2ff",
    "textMid": "#c4c0dd",
    "textLow": "#9a97b8",
    "cta": [
      "#6c5ce7",
      "#d13f77",
      "#0b8783"
    ],
    "naAkcentu": "#ffffff",
    "zare": [
      {
        "x": 0.5,
        "y": -0.12,
        "barva": "rgb(108 92 231 / 0.549)"
      },
      {
        "x": 1.1,
        "y": 0.4,
        "barva": "rgb(253 121 168 / 0.22)"
      },
      {
        "x": -0.2,
        "y": 0.9,
        "barva": "rgb(0 206 201 / 0.278)"
      }
    ],
    "popiskyMono": true,
    "popisekBarva": "#7ef4f0",
    "pismaPromptLab": true
  },
  {
    "id": "NEON",
    "nazev": "Neonový kód",
    "bg": "#09090b",
    "surface1": "#111113",
    "surface2": "#0d0d0f",
    "outline": "#232326",
    "primary": "#a3e635",
    "accent": "#a3e635",
    "textHi": "#f4f5f2",
    "textMid": "#b9bcb3",
    "textLow": "#8c9086",
    "cta": [
      "#a3e635",
      "#a3e635"
    ],
    "naAkcentu": "#0b1204",
    "zare": [
      {
        "x": 1,
        "y": 0,
        "barva": "rgb(163 230 53 / 0.122)"
      }
    ],
    "popiskyMono": true,
    "popisekBarva": "#a3e635",
    "pismaPromptLab": true
  },
  {
    "id": "SMARAGD",
    "nazev": "Smaragdová",
    "bg": "#0a110e",
    "surface1": "#111c17",
    "surface2": "#0c1511",
    "outline": "#1e3329",
    "primary": "#10b981",
    "accent": "#6ee7b7",
    "textHi": "#eef6f1",
    "textMid": "#b3c7bc",
    "textLow": "#87a194",
    "cta": [
      "#34d399",
      "#2dd4bf"
    ],
    "naAkcentu": "#04130d",
    "zare": [
      {
        "x": 0.85,
        "y": -0.1,
        "barva": "rgb(16 185 129 / 0.259)"
      },
      {
        "x": -0.1,
        "y": 1.05,
        "barva": "rgb(0 206 201 / 0.141)"
      }
    ],
    "popiskyMono": true,
    "popisekBarva": "#6ee7b7",
    "pismaPromptLab": true
  },
  {
    "id": "KLIDNA",
    "nazev": "Klidná laboratoř",
    "bg": "#121218",
    "surface1": "#1a1a22",
    "surface2": "#15151c",
    "outline": "#2c2b38",
    "primary": "#a29bfe",
    "accent": "#c9c2ff",
    "textHi": "#edecf3",
    "textMid": "#b3b1c4",
    "textLow": "#8f8da3",
    "cta": [
      "#a29bfe",
      "#a29bfe"
    ],
    "naAkcentu": "#16132e",
    "zare": [],
    "popiskyMono": false,
    "popisekBarva": "#edecf3",
    "pismaPromptLab": true
  },
  {
    "id": "NEBULA",
    "nazev": "Nebula",
    "bg": "#0b0b14",
    "surface1": "#15152a",
    "surface2": "#10101f",
    "outline": "#2b2a4a",
    "primary": "#6c5ce7",
    "accent": "#00cec9",
    "textHi": "#f2f1f8",
    "textMid": "#b8b6cb",
    "textLow": "#8e8ca6",
    "cta": [
      "#6c5ce7",
      "#5b6cf0",
      "#0b8783"
    ],
    "naAkcentu": "#ffffff",
    "zare": [
      {
        "x": 0.85,
        "y": -0.1,
        "barva": "rgb(108 92 231 / 0.278)"
      },
      {
        "x": -0.1,
        "y": 1.05,
        "barva": "rgb(0 206 201 / 0.122)"
      }
    ],
    "popiskyMono": true,
    "popisekBarva": "#a29bfe",
    "pismaPromptLab": true
  },
  {
    "id": "PUVODNI",
    "nazev": "Původní",
    "bg": "#07070c",
    "surface1": "#12121b",
    "surface2": "#1b1b27",
    "outline": "#2a2a3a",
    "primary": "#7c5cff",
    "accent": "#22d3ee",
    "textHi": "#ececf5",
    "textMid": "#9e9eb4",
    "textLow": "#8b8ba3",
    "cta": [
      "#7c5cff",
      "#22d3ee"
    ],
    "naAkcentu": "#ffffff",
    "zare": [],
    "popiskyMono": false,
    "popisekBarva": "#ececf5",
    "pismaPromptLab": false
  }
];

export const VYCHOZI_MOTIV = "SALVEJ";
