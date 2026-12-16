import { t, tk } from "../i18n";

export const TEXT_UZ_BEZI = tk("Spojení se přerušilo, ale úloha na počítač dorazila a už běží. Není třeba ji spouštět znovu.");
export const TEXT_NEDORAZILA = tk("Úloha na počítač nedorazila (spojení se přerušilo). Spusť ji znovu.");
export const TEXT_NEJDE_OVERIT = tk("Spojení s počítačem se přerušilo a nejde ověřit, jestli úlohu přijal. Nejdřív se podívej do fronty na počítači, ať ji nespustíš dvakrát.");

export type Dohledani<T> = T | "nezna" | null;

export const noveId = (): string => crypto.randomUUID().toLowerCase();

export function nejistaChyba(e: unknown): boolean {
  if (e instanceof Error && "kod" in e && typeof e.kod === "number") return e.kod === 0 || e.kod === 502 || e.kod === 503 || e.kod === 504;
  return e instanceof TypeError;
}

const pockej = (ms: number) => new Promise((r) => setTimeout(r, ms));

export async function odesliBezpecne<T>(
  posli: () => Promise<T>,
  dohledej: () => Promise<Dohledani<T>>,
  cekej: (ms: number) => Promise<unknown> = pockej,
  pokusu = POKUSU,
): Promise<{ vysledek: T; poVypadku: boolean }> {
  for (let pokus = 1; ; pokus++) {
    try {
      return { vysledek: await posli(), poVypadku: false };
    } catch (e) {
      if (!nejistaChyba(e)) throw e;
    }
    const d = await dohledejPoVypadku(dohledej, cekej);
    if (d !== "nezna") return { vysledek: d, poVypadku: true };
    if (pokus >= pokusu) throw new Error(t(TEXT_NEDORAZILA));
    await cekej(2000 * 2 ** (pokus - 1));
  }
}

export const POKUSU = 3;

async function dohledejPoVypadku<T>(dohledej: () => Promise<Dohledani<T>>, cekej: (ms: number) => Promise<unknown>): Promise<T | "nezna"> {
  let nezna = 0;
  const OVERENI = 3;
  for (let n = 0; n < OVERENI; n++) {
    let d: Dohledani<T> = null;
    try {
      d = await dohledej();
    } catch {
      d = null;
    }
    if (d === "nezna") nezna++;
    else if (d !== null) return d;
    if (n < OVERENI - 1) await cekej(1500 * (n + 1));
  }
  if (nezna === OVERENI) return "nezna";
  throw new Error(t(TEXT_NEJDE_OVERIT));
}
