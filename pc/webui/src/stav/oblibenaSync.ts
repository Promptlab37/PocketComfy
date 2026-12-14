
export interface Oblibene {
  id: string;
  nazev: string;
  text: string;
}

export const MAX_OBLIBENYCH = 200;
export const MAX_NAZEV = 60;
export const MAX_TEXT = 4000;
function platneId(id: string): boolean {
  return /^\S{1,64}$/.test(id) && ![...id].some((z) => z.charCodeAt(0) < 32 || z.charCodeAt(0) === 127);
}

function platne(o: unknown): o is Oblibene {
  if (!o || typeof o !== "object") return false;
  const p = o as Partial<Oblibene>;
  return (
    typeof p.id === "string" && platneId(p.id) && typeof p.nazev === "string" && p.nazev.length <= MAX_NAZEV &&
    typeof p.text === "string" && p.text.trim() !== "" && p.text.length <= MAX_TEXT
  );
}

export function procisti(seznam: unknown): Oblibene[] {
  if (!Array.isArray(seznam)) return [];
  const videna = new Set<string>();
  const vysledek: Oblibene[] = [];
  for (const o of seznam) {
    if (!platne(o) || videna.has(o.id)) continue;
    videna.add(o.id);
    vysledek.push({ id: o.id, nazev: o.nazev, text: o.text });
  }
  return vysledek.slice(0, MAX_OBLIBENYCH);
}

export function rozeberOblibena(data: unknown): Oblibene[] | null {
  if (!data || typeof data !== "object") return null;
  const seznam = (data as { oblibena?: unknown }).oblibena;
  return Array.isArray(seznam) ? procisti(seznam) : null;
}

export function stejnaOblibena(a: readonly Oblibene[], b: readonly Oblibene[]): boolean {
  return a.length === b.length && a.every((x, i) => x.id === b[i].id && x.nazev === b[i].nazev && x.text === b[i].text);
}

export function navrhNazvu(text: string, slov = 4): string {
  return text.split(/\s+/).filter(Boolean).slice(0, slov).join(" ").slice(0, MAX_NAZEV).trim();
}

export function novaPolozka(id: string, nazev: string, text: string): Oblibene | null {
  const t = text.trim().slice(0, MAX_TEXT).trim();
  if (!t) return null;
  return { id, nazev: (nazev.trim() || navrhNazvu(t)).slice(0, MAX_NAZEV).trim(), text: t };
}

export function slucOblibena(server: readonly Oblibene[], mistni: readonly Oblibene[], pridana: readonly string[], smazana: readonly string[]): Oblibene[] {
  const vysledek = server.filter((o) => !smazana.includes(o.id));
  mistni.forEach((o, i) => {
    if (pridana.includes(o.id) && !vysledek.some((x) => x.id === o.id)) vysledek.splice(Math.min(i, vysledek.length), 0, o);
  });
  return vysledek.slice(0, MAX_OBLIBENYCH);
}

export function vlozDoTextu(text: string, vkladany: string, od: number, konec: number): { text: string; kurzor: number } {
  const a = Math.max(0, Math.min(od, konec, text.length));
  const b = Math.max(a, Math.min(Math.max(od, konec), text.length));
  const pred = text.slice(0, a);
  const za = text.slice(b);
  const vlozeny = (pred && !/\s$/.test(pred) ? " " : "") + vkladany.trim() + (za && !/^\s/.test(za) ? " " : "");
  return { text: pred + vlozeny + za, kurzor: pred.length + vlozeny.length };
}
