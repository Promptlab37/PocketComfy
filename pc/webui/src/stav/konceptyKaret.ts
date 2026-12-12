import type { Pole } from "./koncepty";

type Formular = Record<string, unknown>;

export interface AdapterKarty {
  karta: string;
  klic: string;
  naPole: (f: Formular) => Pole;
  doFormulare: (pole: Pole, f: Formular) => Formular;
}

const obj = (h: unknown): Record<string, unknown> => (h && typeof h === "object" && !Array.isArray(h) ? (h as Record<string, unknown>) : {});
const text = (h: unknown): string | undefined => (typeof h === "string" ? h : undefined);
const cislo = (h: unknown): number | undefined => (typeof h === "number" && Number.isFinite(h) ? h : undefined);
const jmeno = (h: unknown): string | null => (typeof h === "string" && h.trim() ? h : null);

export function souborZJmena(j: string): { jmeno: string; nazev: string; meta: null } {
  return { jmeno: j, nazev: j.split("/").pop() ?? j, meta: null };
}
const jmenoSouboru = (s: unknown): string | null => jmeno(obj(s).jmeno);
const soubor = (j: unknown) => (jmeno(j) ? souborZJmena(j as string) : null);

export const ASPEKTY = ["LANDSCAPE_16_9", "PORTRAIT_9_16", "SQUARE_1_1", "LANDSCAPE_4_3", "PORTRAIT_3_4", "LANDSCAPE_3_2", "PORTRAIT_2_3", "ULTRAWIDE_21_9"];

export function aspektZeStitku(stitek: unknown): string | undefined {
  const m = typeof stitek === "string" ? /^(\d+):(\d+)$/.exec(stitek.trim()) : null;
  return m ? ASPEKTY.find((a) => a.endsWith(`_${m[1]}_${m[2]}`)) : undefined;
}

export function stitekAspektu(a: unknown): string | undefined {
  const m = typeof a === "string" && ASPEKTY.includes(a) ? /_(\d+)_(\d+)$/.exec(a) : null;
  return m ? `${m[1]}:${m[2]}` : undefined;
}

const vycet = (h: unknown, znam: readonly string[], puvodni: unknown) => (typeof h === "string" && znam.includes(h) ? h : puvodni);

function bezPrazdnych(o: Record<string, unknown>): Record<string, unknown> {
  return Object.fromEntries(Object.entries(o).filter(([, v]) => v !== undefined));
}

const UPSCALE_POLE = ["metoda", "grid", "dlssNasobek", "dlssStyl", "dlssSila", "dlssPlet", "chytreNasobek", "realSila", "kandinskyNasobek", "kandinskyKreativita"];
const INPAINT_POLE = ["prompt", "model", "lora", "loraSila", "sila", "rezim"];
const HUDBA_POLE = ["motor", "styl", "text", "maxSeconds", "aceSeconds", "plan", "rezim", "predlohaAkordy"];

export const ADAPTERY: AdapterKarty[] = [
  {
    karta: "IMAGE",
    klic: "pocketcomfy.obrazek",
    naPole: (f) => ({ params: bezPrazdnych({ prompt: text(f.zadani) ?? "", zimageModel: text(f.model) ?? "", aspect: aspektZeStitku(f.pomer) }) }),
    doFormulare: (pole, f) => {
      const p = obj(pole.params);
      return { ...f, zadani: text(p.prompt) ?? f.zadani, model: text(p.zimageModel) || f.model, pomer: stitekAspektu(p.aspect) ?? f.pomer };
    },
  },
  {
    karta: "SBLIST",
    klic: "pocketcomfy.storyboard",
    naPole: (f) => ({ params: bezPrazdnych({ prompt: text(f.dej) ?? "", sbListModel: text(f.model) ?? "qwen21", aspect: aspektZeStitku(f.pomer) }) }),
    doFormulare: (pole, f) => {
      const p = obj(pole.params);
      return { ...f, dej: text(p.prompt) ?? f.dej, model: vycet(p.sbListModel, ["qwen21", "h3image"], f.model), pomer: stitekAspektu(p.aspect) ?? f.pomer };
    },
  },
  {
    karta: "THREESTEP",
    klic: "pocketcomfy.beh.threestep",
    naPole: (f) => {
      const p = obj(f.params);
      return {
        params: { prompt: text(f.zadani) ?? "", seconds: cislo(p.seconds) ?? 8, aspect: text(p.aspect) ?? "LANDSCAPE_16_9" },
        vstupy: { obrazky: (Array.isArray(f.fotky) ? f.fotky : []).map(jmenoSouboru).filter(Boolean) },
      };
    },
    doFormulare: (pole, f) => {
      const p = obj(pole.params);
      const o = obj(pole.vstupy).obrazky;
      return {
        ...f,
        zadani: text(p.prompt) ?? f.zadani,
        params: bezPrazdnych({ ...obj(f.params), seconds: cislo(p.seconds), aspect: ASPEKTY.includes(text(p.aspect) ?? "") ? p.aspect : undefined }),
        fotky: Array.isArray(o) ? o.map(soubor).filter(Boolean) : f.fotky,
      };
    },
  },
  {
    karta: "EDIT",
    klic: "pocketcomfy.uprava",
    naPole: (f) => {
      const fotky = (Array.isArray(f.fotky) ? f.fotky : []).filter((x): x is string => typeof x === "string" && !!x);
      return {
        editScene: {
          prompt: text(f.zadani) ?? "",
          motor: text(f.motor) ?? "QWEN21",
          source: fotky[0] ?? null,
          person: fotky[1] ?? null,
          moreReferences: fotky.slice(2).map((file) => ({ file })),
        },
      };
    },
    doFormulare: (pole, f) => {
      const e = obj(pole.editScene);
      const refs = Array.isArray(e.moreReferences) ? e.moreReferences.map((r) => jmeno(obj(r).file)) : [];
      return {
        ...f,
        zadani: text(e.prompt) ?? f.zadani,
        motor: text(e.motor) || f.motor,
        fotky: [jmeno(e.source), jmeno(e.person), ...refs].filter((x): x is string => !!x),
      };
    },
  },
  {
    karta: "ALLINONE",
    klic: "pocketcomfy.beh.allinone",
    naPole: (f) => {
      const s = obj(f.scena);
      const refs = Array.isArray(f.refs) ? f.refs : [];
      return {
        aioScene: {
          mode: text(s.mode) ?? "TEXT",
          prompt: text(f.prompt) ?? "",
          seconds: cislo(s.seconds) ?? 5,
          first: { key: 1, image: jmenoSouboru(f.prvni) },
          last: { key: 2, image: jmenoSouboru(f.posledni) },
          refs: refs.map((r, i) => ({ key: i + 1, image: jmenoSouboru(r) })),
        },
      };
    },
    doFormulare: (pole, f) => {
      const a = obj(pole.aioScene);
      const refs = Array.isArray(a.refs) ? a.refs.map((r) => soubor(obj(r).image)).filter(Boolean) : f.refs;
      return {
        ...f,
        scena: bezPrazdnych({ ...obj(f.scena), mode: text(a.mode), seconds: cislo(a.seconds) }),
        prompt: text(a.prompt) ?? f.prompt,
        prvni: soubor(obj(a.first).image),
        posledni: soubor(obj(a.last).image),
        refs,
      };
    },
  },
  {
    karta: "UPSCALE",
    klic: "pocketcomfy.zvetsit",
    naPole: (f) => ({ upscaleScene: { source: jmeno(f.fotka), ...Object.fromEntries(UPSCALE_POLE.map((k) => [k, f[k]]).filter(([, v]) => v !== undefined)) } }),
    doFormulare: (pole, f) => {
      const u = obj(pole.upscaleScene);
      const v: Formular = { ...f, fotka: jmeno(u.source) ?? "" };
      for (const k of UPSCALE_POLE) if (u[k] !== undefined && u[k] !== null && (f[k] === undefined || typeof u[k] === typeof f[k])) v[k] = u[k];
      return v;
    },
  },
  {
    karta: "INPAINT",
    klic: "pocketcomfy.domalovat",
    naPole: (f) => ({
      inpaintScene: {
        source: jmeno(f.fotka),
        mask: jmeno(f.maska),
        ...Object.fromEntries(INPAINT_POLE.map((k) => [k, f[k]]).filter(([, v]) => v !== undefined)),
        smery: (Array.isArray(f.smery) ? f.smery : []).toSorted(),
      },
    }),
    doFormulare: (pole, f) => {
      const i = obj(pole.inpaintScene);
      const v: Formular = { ...f, fotka: jmeno(i.source) ?? "", maska: jmeno(i.mask) ?? "" };
      for (const k of INPAINT_POLE) if (i[k] !== undefined && i[k] !== null && (f[k] === undefined || typeof i[k] === typeof f[k])) v[k] = i[k];
      if (Array.isArray(i.smery) && i.smery.length) v.smery = i.smery.filter((s) => typeof s === "string");
      return v;
    },
  },
  {
    karta: "SBFILM",
    klic: "pocketcomfy.beh.sbfilm",
    naPole: (f) => ({
      sbFilmScene: {
        zdroj: text(f.zdroj) ?? "STORYBOARD",
        storyboard: jmenoSouboru(f.list),
        dej: text(f.dej) ?? "",
        scenar: text(f.scenar) ?? "",
        nazev: text(f.nazev) ?? "",
        postavy: (Array.isArray(f.postavy) ? f.postavy : []).map(jmenoSouboru).filter(Boolean).map((j) => ({ soubor: j })),
      },
    }),
    doFormulare: (pole, f) => {
      const s = obj(pole.sbFilmScene);
      return {
        ...f,
        zdroj: vycet(s.zdroj, ["STORYBOARD", "DEJ", "SCENAR"], f.zdroj),
        list: soubor(s.storyboard),
        dej: text(s.dej) ?? f.dej,
        scenar: text(s.scenar) ?? f.scenar,
        nazev: text(s.nazev) ?? f.nazev,
        postavy: Array.isArray(s.postavy) ? s.postavy.map((p) => soubor(obj(p).soubor)).filter(Boolean) : f.postavy,
        cteni: null,
      };
    },
  },
  {
    karta: "TALK",
    klic: "pocketcomfy.beh.dialogy",
    naPole: (f) => ({
      talkScene: {
        sceneNote: text(f.poznamka) ?? "",
        kamera: text(f.kamera) ?? "STATICKA",
        prostredi: jmenoSouboru(f.prostredi),
        speakers: (Array.isArray(f.postavy) ? f.postavy : []).map(obj).map((p) => ({
          key: cislo(p.key) ?? 0,
          image: jmenoSouboru(p.fotka),
          look: text(p.vzhled) ?? "",
          voice: jmeno(p.hlas) ? { "@typ": "cz.promptlab.h3video.data.VoiceSource$Library", voiceId: p.hlas, voiceName: text(p.hlasNazev) || p.hlas } : null,
        })),
        lines: (Array.isArray(f.repliky) ? f.repliky : []).map(obj).map((r) => ({ key: cislo(r.key) ?? 0, speakerKey: cislo(r.postava) ?? 0, text: text(r.text) ?? "" })),
      },
    }),
    doFormulare: (pole, f) => {
      const t = obj(pole.talkScene);
      const stare = (Array.isArray(f.repliky) ? f.repliky : []).map(obj);
      const postavy = Array.isArray(t.speakers)
        ? t.speakers.map(obj).filter((p) => cislo(p.key) !== undefined).map((p) => {
            const hlas = obj(p.voice);
            return { key: p.key, fotka: soubor(p.image), vzhled: text(p.look) ?? "", hlas: text(hlas.voiceId) ?? "", hlasNazev: text(hlas.voiceName) ?? "" };
          })
        : f.postavy;
      const repliky = Array.isArray(t.lines)
        ? t.lines.map(obj).filter((r) => cislo(r.key) !== undefined).map((r) => {
            const s = stare.find((x) => x.key === r.key);
            const textR = text(r.text) ?? "";
            return s && s.text === textR
              ? { ...s, postava: cislo(r.speakerKey) ?? s.postava }
              : { key: r.key, postava: cislo(r.speakerKey) ?? 0, text: textR, podani: text(s?.podani) ?? "", model: text(s?.model) ?? "higgs", nahravka: null };
          })
        : f.repliky;
      return { ...f, poznamka: text(t.sceneNote) ?? f.poznamka, kamera: text(t.kamera) ?? f.kamera, prostredi: soubor(t.prostredi), postavy, repliky };
    },
  },
  {
    karta: "MUSIC",
    klic: "pocketcomfy.hudba",
    naPole: (f) => ({ musicScene: { ...Object.fromEntries(HUDBA_POLE.map((k) => [k, f[k]]).filter(([, v]) => v !== undefined)), predloha: jmeno(f.predloha) } }),
    doFormulare: (pole, f) => {
      const h = obj(pole.musicScene);
      const v: Formular = { ...f, predloha: jmeno(h.predloha) ?? "" };
      for (const k of HUDBA_POLE) if (h[k] !== undefined && h[k] !== null && (f[k] === undefined || typeof h[k] === typeof f[k])) v[k] = h[k];
      return v;
    },
  },
  {
    karta: "UPRAVA_VIDEA",
    klic: "pocketcomfy.beh.upravit",
    naPole: (f) => ({ scailScene: { video: jmenoSouboru(f.video), rezim: text(obj(f.scena).rezim) ?? "PREMALOVAT", popis: text(f.popis) ?? "" } }),
    doFormulare: (pole, f) => {
      const u = obj(pole.scailScene);
      return {
        ...f,
        video: soubor(u.video),
        popis: text(u.popis) ?? f.popis,
        scena: bezPrazdnych({ ...obj(f.scena), rezim: vycet(u.rezim, ["PREMALOVAT", "POSTAVA", "PREDLOHA", "ZADANI", "HLAS"], obj(f.scena).rezim) }),
      };
    },
  },
];

export const ADAPTER_PODLE_KLICE: Record<string, AdapterKarty> = Object.fromEntries(ADAPTERY.map((a) => [a.klic, a]));
export const ADAPTER_PODLE_KARTY: Record<string, AdapterKarty> = Object.fromEntries(ADAPTERY.map((a) => [a.karta, a]));
