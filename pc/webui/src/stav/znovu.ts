
type Objekt = Record<string, unknown>;

const jeObjekt = (h: unknown): h is Objekt => !!h && typeof h === "object" && !Array.isArray(h);
const jeSoubor = (h: unknown): h is Objekt & { jmeno: string } => jeObjekt(h) && typeof h.jmeno === "string" && h.jmeno !== "" && "nazev" in h && "meta" in h;

const POLE_SOUBORU = new Set(["fotka", "fotky", "maska", "tvar", "predloha", "pohledy"]);
const PRIPONA = /\.(png|jpe?g|webp|gif|bmp|avif|heic|tiff?|mp4|webm|mov|mkv|avi|mp3|wav|flac|ogg|m4a|opus|aac)$/i;
const jeJmeno = (h: unknown): h is string => typeof h === "string" && PRIPONA.test(h);
const POLE_TEXTU = new Set(["zadani", "prompt", "popis", "dej", "scenar", "text", "styl", "pokyn", "poznamka"]);

function projdi(h: unknown, soubory: Set<string>, texty: string[], vPoliSouboru: boolean) {
  if (typeof h === "string") {
    if (vPoliSouboru && jeJmeno(h)) soubory.add(h);
  } else if (Array.isArray(h)) {
    for (const x of h) projdi(x, soubory, texty, vPoliSouboru);
  } else if (jeSoubor(h)) {
    soubory.add(h.jmeno);
  } else if (jeObjekt(h)) {
    for (const k of Object.keys(h).toSorted()) {
      const v = h[k];
      if (POLE_TEXTU.has(k) && typeof v === "string") {
        if (v.trim()) texty.push(v.trim());
      } else projdi(v, soubory, texty, vPoliSouboru || POLE_SOUBORU.has(k));
    }
  }
}

export function souboryFormulare(formular: unknown): string[] {
  const soubory = new Set<string>();
  projdi(formular, soubory, [], false);
  return [...soubory];
}

function bez(h: unknown, chybi: ReadonlySet<string>, vPoliSouboru: boolean): unknown {
  if (Array.isArray(h)) {
    return h.filter((x) => !(jeSoubor(x) ? chybi.has(x.jmeno) : vPoliSouboru && typeof x === "string" && chybi.has(x))).map((x) => bez(x, chybi, vPoliSouboru));
  }
  if (jeSoubor(h)) return chybi.has(h.jmeno) ? null : h;
  if (jeObjekt(h)) {
    return Object.fromEntries(
      Object.entries(h).map(([k, v]) => {
        const soubor = vPoliSouboru || POLE_SOUBORU.has(k);
        return [k, soubor && typeof v === "string" && chybi.has(v) ? "" : bez(v, chybi, soubor)];
      }),
    );
  }
  return h;
}

export function bezSouboru<T>(formular: T, chybi: readonly string[]): T {
  return chybi.length ? (bez(formular, new Set(chybi), false) as T) : formular;
}

function obsah(formular: unknown): string {
  const soubory = new Set<string>();
  const texty: string[] = [];
  projdi(formular, soubory, texty, false);
  return texty.length || soubory.size ? JSON.stringify([texty, [...soubory].toSorted()]) : "";
}

export function prepiseRozpracovane(soucasny: unknown, vraceny: unknown): boolean {
  const o = obsah(soucasny);
  return o !== "" && o !== obsah(vraceny);
}
