import { aktualniJazyk, t } from "../i18n";

const ZAKLAD = "/higgs/asistent";

export interface AsSoubor {
  soubor: string;
  podslozka: string;
  typ: string;
  druh: string;
  delkaS: number | null;
}

export function delka(s: AsSoubor): string {
  if (!s.delkaS || s.delkaS <= 0) return "";
  const cele = Math.max(1, Math.round(s.delkaS));
  return `${Math.floor(cele / 60)}:${String(cele % 60).padStart(2, "0")}`;
}

export interface AsKrok {
  id: string;
  typ: string;
  karta: string;
  nazev: string;
  popis: string;
  prubeh: string;
  odhadS: number | null;
  stav: string;
  postup: number | null;
  poznamka: string;
  zbyvaS: number | null;
  vysledky: AsSoubor[];
  text: string;
  chyba: string;
  zacatek: number | null;
}

export interface AsVstup {
  krok: string;
  druh: string;
  soubor: string;
  pocet: number;
  mrizka: string;
  otazka: string;
}

export interface AsPrilohaZakazky {
  soubor: string;
  druh: string;
  role: string;
}

export interface AsOtazka {
  otazka: string;
  moznosti: string[];
  doporucena: string;
}

export interface AsZaznam {
  cas: number;
  kdo: string;
  text: string;
  detail: string;
}

export interface AsZakazka {
  id: string;
  text: string;
  stav: string;
  kdo: string;
  stavText: string;
  verze: number;
  shrnuti: string;
  zvolil: { co: string; hodnota: string; proc: string }[];
  kroky: AsKrok[];
  odhadS: number | null;
  duvod: string;
  otazky: AsOtazka[];
  kPotvrzeni: number;
  zaznam: AsZaznam[];
  vysledek: AsSoubor[];
  vysledekText: string;
  kontrola: { sedi: boolean; text: string } | null;
  chyba: { text: string; kod: string; opakovat: boolean; akce: string; karta: string } | null;
  udalosti: number;
  konec: boolean;
  zalozeno: number;
  otazkyVerze: number;
  vstup: AsVstup | null;
  volani: number;
  stropVolani: number;
  vysledekKoncept: string;
  prilohy: AsPrilohaZakazky[];
}

export function krokDoKarty(z: AsZakazka): AsKrok | null {
  for (let i = z.kroky.length - 1; i >= 0; i--) {
    const k = z.kroky[i];
    if (k.karta && (k.typ === "uloha" || k.typ === "koncept")) return k;
  }
  return null;
}

export interface AsSouhrn {
  id: string;
  text: string;
  stav: string;
  shrnuti: string;
  zalozeno: number;
  vysledek: AsSoubor[];
  kroku: number;
  hotovych: number;
}

export interface AsStav {
  umi: boolean;
  claude: boolean;
  claudeHlaska: string;
  mcp: boolean;
  hrajeSe: boolean;
  limit: number | null;
  cistic: boolean;
  krokyPripojeni: string[];
  jdePripojit: boolean;
}

export const ZIVE = new Set(["ZALOZENA", "PLANUJE", "OTAZKA", "CEKA_SCHVALENI", "CEKA_NA_GRAFIKU", "BEZI", "KONTROLA", "CEKA_NA_CLAUDA", "CEKA_NA_VSTUP"]);
export const CEKA_NA_TEBE = new Set(["OTAZKA", "CEKA_SCHVALENI", "CEKA_NA_VSTUP"]);

type Udalost = Record<string, unknown> & { typ?: string; n?: number };

const text = (v: unknown): string => (typeof v === "string" ? v : "");
const cislo = (v: unknown): number | null => (typeof v === "number" && Number.isFinite(v) ? v : null);

export function veta(o: Record<string, unknown>, klic: string): string {
  const cesky = text(o[klic]);
  return aktualniJazyk() === "en" ? text(o[klic + "_en"]) || cesky : cesky;
}

function soubory(v: unknown): AsSoubor[] {
  if (!Array.isArray(v)) return [];
  return v
    .filter((s): s is Record<string, unknown> => !!s && typeof s === "object")
    .map((s) => ({ soubor: text(s.soubor), podslozka: text(s.podslozka), typ: text(s.typ) || "output", druh: text(s.druh), delkaS: cislo(s.delka_s) }))
    .filter((s) => s.soubor !== "");
}

export function prazdna(id: string, zadani = ""): AsZakazka {
  return {
    id, text: zadani, stav: "PLANUJE", kdo: "claude", stavText: "", verze: 0, shrnuti: "", zvolil: [], kroky: [], odhadS: null, duvod: "",
    otazky: [], kPotvrzeni: 0, zaznam: [], vysledek: [], vysledekText: "", kontrola: null, chyba: null, udalosti: 0, konec: false, zalozeno: 0,
    otazkyVerze: 0, vstup: null, volani: 0, stropVolani: 0, vysledekKoncept: "", prilohy: [],
  };
}

export function prijmi(z: AsZakazka, u: Udalost): AsZakazka {
  if (u.typ === "znovu") return { ...prazdna(z.id, z.text), zalozeno: z.zalozeno, prilohy: z.prilohy };
  const n = cislo(u.n) ?? z.udalosti;
  if (n < z.udalosti) return z;
  const dal: AsZakazka = { ...z, udalosti: n + 1 };
  switch (u.typ) {
    case "stav": {
      const stav = text(u.stav) || z.stav;
      return {
        ...dal, stav, kdo: text(u.kdo) || z.kdo, stavText: veta(u, "text"), konec: false,
        chyba: ZIVE.has(stav) ? null : z.chyba,
        kPotvrzeni: stav === "CEKA_SCHVALENI" ? z.kPotvrzeni : 0,
        otazky: stav === "OTAZKA" ? z.otazky : [],
        vstup: stav === "CEKA_NA_VSTUP" ? z.vstup : null,
      };
    }
    case "vstup":
      return { ...dal, vstup: { krok: text(u.krok), druh: text(u.druh), soubor: text(u.soubor), pocet: cislo(u.pocet) ?? 1, mrizka: text(u.mrizka), otazka: text(u.otazka) } };
    case "spotreba":
      return { ...dal, volani: cislo(u.volani) ?? z.volani, stropVolani: cislo(u.strop) ?? z.stropVolani };
    case "plan": {
      const kroky = (Array.isArray(u.kroky) ? (u.kroky as Record<string, unknown>[]) : []).map(
        (k): AsKrok => ({
          id: text(k.id), typ: text(k.typ) || "uloha", karta: text(k.karta), nazev: text(k.nazev), popis: text(k.popis), prubeh: text(k.prubeh),
          odhadS: cislo(k.odhad_s), stav: "ceka", postup: null, poznamka: "", zbyvaS: null, vysledky: [], text: "", chyba: "", zacatek: null,
        }),
      );
      const zvolil = (Array.isArray(u.zvolil) ? (u.zvolil as Record<string, unknown>[]) : []).map((v) => ({ co: text(v.co), hodnota: text(v.hodnota), proc: text(v.proc) }));
      return { ...dal, verze: cislo(u.verze) ?? z.verze, shrnuti: text(u.shrnuti), duvod: veta(u, "duvod"), odhadS: cislo(u.odhad_s), zvolil, kroky };
    }
    case "otazky": {
      const otazky = (Array.isArray(u.otazky) ? (u.otazky as Record<string, unknown>[]) : []).map((o) => ({
        otazka: text(o.otazka), doporucena: text(o.doporucena),
        moznosti: Array.isArray(o.moznosti) ? o.moznosti.filter((m): m is string => typeof m === "string" && m !== "") : [],
      }));
      return { ...dal, otazky, otazkyVerze: cislo(u.verze) ?? 0 };
    }
    case "schvaleni":
      return { ...dal, kPotvrzeni: cislo(u.verze) ?? 0, odhadS: u.odhad_s === null || u.odhad_s === undefined ? z.odhadS : cislo(u.odhad_s) };
    case "krok":
      return {
        ...dal,
        kroky: z.kroky.map((k) =>
          k.id !== u.id
            ? k
            : {
                ...k, stav: text(u.stav) || k.stav, postup: cislo(u.postup), poznamka: veta(u, "poznamka"), chyba: veta(u, "chyba"), text: text(u.text),
                zbyvaS: cislo(u.zbyva_s), vysledky: u.vysledky === null || u.vysledky === undefined ? k.vysledky : soubory(u.vysledky),
                zacatek: cislo(u.zacatek) ?? k.zacatek,
              },
        ),
      };
    case "zaznam":
      return { ...dal, zaznam: [...z.zaznam, { cas: cislo(u.cas) ?? 0, kdo: text(u.kdo), text: veta(u, "text"), detail: text(u.detail) }] };
    case "vysledek":
      return { ...dal, vysledek: soubory(u.soubory), vysledekText: text(u.text), vysledekKoncept: text(u.koncept) };
    case "kontrola":
      return { ...dal, kontrola: { sedi: u.sedi === true, text: text(u.text) } };
    case "chyba":
      return { ...dal, chyba: { text: veta(u, "text"), kod: text(u.kod), opakovat: u.opakovat === true, akce: text(u.akce), karta: text(u.karta) } };
    case "konec":
      return { ...dal, konec: true };
    default:
      return dal;
  }
}

export function postup(z: AsZakazka): number {
  if (z.kroky.length === 0) return 0;
  const zname = z.kroky.map((k) => k.odhadS).filter((s): s is number => s !== null && s > 0);
  const prumer = zname.length ? zname.reduce((a, b) => a + b, 0) / zname.length : 1;
  let hotovo = 0;
  let celkem = 0;
  for (const k of z.kroky) {
    const vaha = k.odhadS !== null && k.odhadS > 0 ? k.odhadS : prumer;
    celkem += vaha;
    if (k.stav === "hotovo") hotovo += vaha;
    else if (k.stav === "bezi") hotovo += vaha * Math.min(1, Math.max(0, k.postup ?? 0));
  }
  return celkem > 0 ? Math.min(1, hotovo / celkem) : 0;
}

export function doba(s: number): string {
  if (s < 90) return t("asi {n} s", { n: Math.max(10, Math.round(s / 10) * 10) });
  if (s < 3600) return t("asi {n} min", { n: Math.round(s / 60) });
  return t("asi {h} h {m} min", { h: Math.floor(s / 3600), m: Math.floor((s % 3600) / 60) });
}

export class Odmitnuto extends Error {
  kod: string;
  constructor(zprava: string, kod = "") {
    super(zprava);
    this.kod = kod;
  }
}

async function posli(cesta: string, telo: unknown): Promise<Record<string, unknown>> {
  let r: Response;
  try {
    r = await fetch(ZAKLAD + cesta, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(telo) });
  } catch {
    throw new Error(t("Server neodpovídá."));
  }
  const j = ((await r.json().catch(() => ({}))) ?? {}) as Record<string, unknown>;
  if (!r.ok) throw new Odmitnuto(veta(j, "chyba") || text(j.error) || t("Server odpověděl chybou {kod}.", { kod: r.status }), text(j.kod));
  return j;
}

export async function nactiStav(): Promise<AsStav> {
  let r: Response;
  try {
    r = await fetch(ZAKLAD + "/stav", { cache: "no-store" });
  } catch {
    throw new Error(t("Server neodpovídá."));
  }
  if (r.status === 404) return { umi: false, claude: false, claudeHlaska: "", mcp: false, hrajeSe: false, limit: null, cistic: false, krokyPripojeni: [], jdePripojit: false };
  if (!r.ok) throw new Error(t("Server odpověděl chybou {kod}.", { kod: r.status }));
  const j = (await r.json()) as Record<string, unknown>;
  const c = (j.claude ?? {}) as Record<string, unknown>;
  const l = (j.limit ?? null) as Record<string, unknown> | null;
  const kroky = aktualniJazyk() === "en" && Array.isArray(c.kroky_en) ? c.kroky_en : c.kroky;
  return {
    umi: true, claude: c.ok === true, claudeHlaska: veta(c, "hlaska"), mcp: j.mcp !== false, hrajeSe: j.hraje_se === true, limit: l ? cislo(l.vyuziti) : null,
    cistic: j.cistic === true, krokyPripojeni: Array.isArray(kroky) ? kroky.filter((k): k is string => typeof k === "string" && k !== "") : [],
    jdePripojit: c.jde_pripojit === true,
  };
}

export async function pripojClauda(potvrzeno = false): Promise<boolean> {
  return (await posli("/claude/pripojit", { potvrzeno })).pripojeno === true;
}

export function procNejde(s: AsStav | undefined, chyba: boolean): string | null {
  if (chyba) return t("Server neodpovídá.");
  if (!s) return null;
  if (!s.umi) return t("Server Asistenta ještě neumí. Aktualizuj PocketComfy na počítači.");
  if (!s.claude) return s.claudeHlaska || t("Asistent potřebuje Claude Code na počítači.");
  if (!s.mcp) return t("Na počítači neběží propojení pro Asistenta (MCP). Restartuj PocketComfy na počítači.");
  return null;
}

export async function nactiSeznam(): Promise<AsSouhrn[]> {
  const r = await fetch(ZAKLAD + "/zakazky", { cache: "no-store" });
  if (!r.ok) throw new Error(t("Server odpověděl chybou {kod}.", { kod: r.status }));
  const j = (await r.json()) as { zakazky?: Record<string, unknown>[] };
  return (j.zakazky ?? []).map((s) => ({
    id: text(s.id), text: text(s.text), stav: text(s.stav), shrnuti: text(s.shrnuti), zalozeno: cislo(s.zalozeno) ?? 0,
    vysledek: soubory((s.vysledek as Record<string, unknown> | null)?.soubory), kroku: cislo(s.kroku) ?? 0, hotovych: cislo(s.hotovych) ?? 0,
  }));
}

export async function zaloz(
  klientId: string, zadani: string, prilohy: { soubor: string; role?: string }[], navazujeNa: string | null, potvrzovat: string, jazyk: string,
): Promise<string> {
  const j = await posli("/zakazka", {
    klient_id: klientId, text: zadani, zdroj: "web", potvrzovat, jazyk,
    prilohy: prilohy.map((p) => (p.role ? { soubor: p.soubor, role: p.role } : { soubor: p.soubor })),
    ...(navazujeNa ? { navazuje_na: navazujeNa } : {}),
  });
  const id = text(j.id);
  if (!id) throw new Error(t("Počítač zakázku nepřijal."));
  return id;
}

export const schval = (id: string, verze: number) => posli(`/zakazka/${id}/schvalit`, { verze });
export const odpovez = (id: string, odpovedi: string[] | null, verze = 0) =>
  posli(`/zakazka/${id}/odpoved`, { ...(odpovedi === null ? { rozhodni_sam: true } : { odpovedi }), ...(verze > 0 ? { verze } : {}) });
export const zmenPlan = (id: string, zmena: string, verze: number) => posli(`/zakazka/${id}/zmenit`, { text: zmena, ...(verze > 0 ? { verze } : {}) });
export const dejVstup = (id: string, krok: string, vstup: { soubor?: string; hodnota?: string }) => posli(`/zakazka/${id}/vstup`, { krok, ...vstup });
export async function doKarty(id: string, prepsat = false): Promise<{ karta: string; prepsano: boolean }> {
  const j = await posli(`/zakazka/${id}/do-karty`, prepsat ? { prepsat: true } : {});
  return { karta: text(j.karta), prepsano: j.prepsano === true };
}
export const zastav = (id: string) => posli(`/zakazka/${id}/zastavit`, {});
export const zopakuj = (id: string, zmena?: string) => posli(`/zakazka/${id}/zopakovat`, zmena ? { zmena } : {});

export const vetaOHlasu = (id: string, nazev: string) =>
  `Use the voice lib:${id} from the voice library${nazev ? ` (its name: ${nazev.slice(0, 80)})` : ""} for every spoken line that has no voice yet. Change nothing else.`;
export const skryj = (id: string) => posli(`/zakazka/${id}/skryt`, {});

export async function vycisti(zadani: string): Promise<string> {
  try {
    const r = await fetch("/higgs/diktat/vycistit", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ text: zadani }) });
    if (!r.ok) return zadani;
    return text(((await r.json()) as Record<string, unknown>).text) || zadani;
  } catch {
    return zadani;
  }
}

export const nahledPrilohy = (soubor: string) => `${ZAKLAD}/nahled?${new URLSearchParams({ soubor, typ: "input", w: "256" }).toString()}`;

export const nahledVstupu = (soubor: string, sirka: number, cast?: number) =>
  `${ZAKLAD}/nahled?${new URLSearchParams({ soubor, typ: "input", w: String(sirka), ...(cast === undefined ? {} : { cast: cast.toFixed(4) }) }).toString()}`;

export async function ctiZakazku(id: string, signal: AbortSignal, naZmenu: (z: AsZakazka) => void, naSpojeni: (ok: boolean) => void): Promise<void> {
  let z = prazdna(id);
  let prvni = true;
  let pokus = 0;
  while (!signal.aborted) {
    try {
      if (prvni) {
        const r = await fetch(`${ZAKLAD}/zakazka/${id}`, { cache: "no-store", signal });
        if (r.status === 404) throw new Odmitnuto(t("Zakázka už na počítači není."));
        if (!r.ok) throw new Error(String(r.status));
        const j = (await r.json()) as Record<string, unknown>;
        const prilohy = (Array.isArray(j.prilohy_seznam) ? (j.prilohy_seznam as Record<string, unknown>[]) : []).map((p) => ({
          soubor: text(p.soubor), druh: text(p.druh), role: text(p.role),
        }));
        z = { ...prazdna(id, text(j.text)), zalozeno: cislo(j.zalozeno) ?? 0, prilohy };
        for (const u of (j.udalosti_seznam as Udalost[]) ?? []) z = prijmi(z, u);
        if (!ZIVE.has(z.stav) && !z.konec) z = { ...z, konec: true };
        prvni = false;
        naZmenu(z);
      }
      naSpojeni(true);
      if (z.konec) return;
      const r = await fetch(`${ZAKLAD}/zakazka/${id}/udalosti?od=${z.udalosti}`, { cache: "no-store", signal });
      if (r.status === 404) throw new Odmitnuto(t("Zakázka už na počítači není."));
      if (!r.ok || !r.body) throw new Error(String(r.status));
      const ctecka = r.body.getReader();
      const dekoder = new TextDecoder();
      let zbytek = "";
      for (;;) {
        const { value, done } = await ctecka.read();
        if (done) break;
        zbytek += dekoder.decode(value, { stream: true });
        const radky = zbytek.split("\n");
        zbytek = radky.pop() ?? "";
        let zmena = false;
        for (const radek of radky) {
          if (!radek.trim()) continue;
          let u: Udalost;
          try {
            u = JSON.parse(radek) as Udalost;
          } catch {
            continue;
          }
          if ("ping" in u) continue;
          z = prijmi(z, u);
          zmena = true;
          pokus = 0;
        }
        if (zmena) naZmenu(z);
      }
      if (z.konec) return;
      if (!ZIVE.has(z.stav)) {
        naZmenu({ ...z, konec: true });
        return;
      }
      pokus++;
      await new Promise((hotovo) => setTimeout(hotovo, pokus < 10 ? 1500 : 8000));
    } catch (e) {
      if (signal.aborted) return;
      if (e instanceof Odmitnuto) throw e;
      naSpojeni(false);
      pokus++;
      await new Promise((hotovo) => setTimeout(hotovo, pokus < 10 ? 2000 : 8000));
    }
  }
}
