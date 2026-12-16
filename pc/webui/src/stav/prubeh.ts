import { t } from "../i18n";

const OKNO = 8;
const SEGMENT = "MiniMaxH3EasySegmentStep_SatoDive";

export function jeVzorkovac(trida: string): boolean {
  if (trida === SEGMENT) return true;
  if (trida.includes("Select")) return false;
  return trida.startsWith("KSampler") || trida.startsWith("SamplerCustom") || trida.endsWith("Sampler");
}

export interface StavPrubehu {
  krok: number;
  celkem: number;
  podil: number | null;
  zbyvaS: number | null;
  faze: string | null;
}

export class PrubehGrafu {
  readonly vzorkovace: string[];
  private readonly maxUzlu = new Map<string, number>();
  private readonly hotovoUzlu = new Map<string, number>();
  private nejvys = 0;
  private uzelTed: string | null = null;
  private posledniKrokAt = 0;
  private posledniUzel: string | null = null;
  private readonly delky: number[] = [];

  constructor(
    private readonly tridy: Record<string, string>,
    private readonly ted: () => number = Date.now,
  ) {
    this.vzorkovace = Object.keys(tridy)
      .filter((k) => jeVzorkovac(tridy[k] ?? ""))
      .toSorted((a, b) => (Number(a) || Number.MAX_SAFE_INTEGER) - (Number(b) || Number.MAX_SAFE_INTEGER) || a.localeCompare(b));
  }

  get celkem(): number {
    const znamy = Math.max(0, ...this.maxUzlu.values());
    return this.vzorkovace.reduce((s, k) => s + (this.maxUzlu.get(k) ?? znamy), 0);
  }

  get krok(): number {
    const c = this.celkem;
    return c > 0 ? Math.min(this.nejvys, c) : this.nejvys;
  }

  uzel(id: string | null) {
    this.uzelTed = id;
  }

  krokUzlu(id: string | null, value: number, max: number) {
    const u = id ?? this.uzelTed;
    if (u) this.uzelTed = u;
    if (max <= 0 || !u || !this.vzorkovace.includes(u)) return;
    this.maxUzlu.set(u, max);
    const predchozi = this.hotovoUzlu.get(u) ?? 0;
    this.hotovoUzlu.set(u, Math.max(predchozi, value));
    let offset = 0;
    for (const k of this.vzorkovace) {
      if (k === u) break;
      offset += this.maxUzlu.get(k) ?? max;
    }
    this.tempo(u, value, predchozi);
    this.nejvys = Math.max(this.nejvys, offset + Math.min(value, max));
  }

  private tempo(u: string, value: number, predchozi: number) {
    const now = this.ted();
    if (this.posledniUzel === u && value > predchozi && predchozi >= 1 && this.posledniKrokAt > 0) {
      const s = (now - this.posledniKrokAt) / 1000 / (value - predchozi);
      if (s >= 0.005 && s <= 3600) {
        this.delky.push(s);
        while (this.delky.length > OKNO) this.delky.shift();
      }
    }
    if (value > predchozi || this.posledniUzel !== u) {
      this.posledniKrokAt = now;
      this.posledniUzel = u;
    }
  }

  get zbyvaS(): number | null {
    if (!this.delky.length || this.celkem <= 0) return null;
    const s = this.delky.reduce((a, b) => a + b, 0) / this.delky.length;
    return Math.max(0, this.celkem - this.krok) * s;
  }

  get faze(): string | null {
    const u = this.uzelTed;
    const trida = u ? this.tridy[u] : undefined;
    if (!u || !trida) return null;
    const i = this.vzorkovace.indexOf(u);
    if (i >= 0) return this.vzorkovace.length > 1 ? t("Úsek {n} z {m}", { n: i + 1, m: this.vzorkovace.length }) : t("Generuji");
    if (/Audio|TTS|Higgs|Drama|Foley|Music|Speech/.test(trida) && !trida.startsWith("Load")) return t("Zvuk");
    if (trida.includes("Decode")) return t("Dekóduji");
    if (trida.includes("Loader") || (trida.startsWith("Load") && !/Image|Audio|Video/.test(trida))) return t("Načítám model");
    if (/Encode|Writer|Prompt/.test(trida)) return t("Připravuji zadání");
    if (trida.startsWith("Save") || /Combine|CreateVideo/.test(trida)) return t("Ukládám výsledek");
    return null;
  }

  stav(): StavPrubehu {
    const c = this.celkem;
    return { krok: this.krok, celkem: c, podil: c > 0 ? Math.min(1, this.krok / c) : null, zbyvaS: this.zbyvaS, faze: this.faze };
  }
}

export function casZbyva(s: number): string {
  const sek = Math.max(1, Math.floor(s));
  if (sek < 60) return `${sek} s`;
  if (sek < 3600) return `${Math.floor((sek + 30) / 60)} min`;
  return `${Math.floor(sek / 3600)} h ${Math.floor(((sek % 3600) + 30) / 60)} min`;
}
