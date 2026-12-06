
export interface InfoLory {
  nazev: string | null;
  verze?: string;
  zaklad?: string;
  rodina: string | null;
  slova?: string[];
  zdroj?: string | null;
}

let infoLor: Record<string, InfoLory> = {};
export function nastavInfoLor(info: Record<string, InfoLory>) {
  infoLor = info;
}

const RODINA_MOTOR: Record<string, MotorObrazku> = { QWEN21: "QWEN21", KLEIN9B: "KLEIN", FLUX3: "FLUX3", H3IMAGE: "H3IMAGE", ERNIE: "ERNIE" };

const normalizuj = (jmeno: string) => jmeno.toLowerCase().replace(/[^a-z0-9]/g, "");

const jeQwen21 = (n: string) => /qwenimage2(?![02-9])|qwen21(?![0-9])/.test(n);

const jeVestavena = (n: string) =>
  jeQwen21(n) && ["detailer", "outpaint", "objectremover", "bodyswap"].some((z) => n.includes(z));

export const loraQwen21 = (jmeno: string) => {
  const n = normalizuj(jmeno);
  return jeQwen21(n) && !jeVestavena(n);
};

export type MotorObrazku = "QWEN21" | "KLEIN" | "FLUX3" | "H3IMAGE" | "SENSENOVA" | "MING" | "ERNIE";

const slovaJmena = (s: string) => s.toLowerCase().split(/[^a-z0-9]+/).filter(Boolean);

function hodiSeH3Image(jmeno: string): boolean | null {
  const lomitko = jmeno.search(/[/\\]/);
  const slozka = lomitko < 0 ? "" : jmeno.slice(0, lomitko).toLowerCase();
  if (slozka === "h3image") return true;
  if (slozka === "h3") return false;
  const n = normalizuj(jmeno);
  if (n.includes("h3image") || slovaJmena(jmeno).some((s) => s === "h3i" || s === "mmh3i")) return true;
  const ciziRodina = ["minimax", "qwen", "krea", "flux", "klein", "ernie", "zimage", "wan2", "ltx", "sdxl", "sd15", "sd3", "hunyuan"];
  return slovaJmena(jmeno).includes("h3") || ciziRodina.some((z) => n.includes(z)) ? false : null;
}

function hodiSe(motor: MotorObrazku, jmeno: string): boolean | null {
  const zRodina = infoLor[jmeno]?.rodina;
  if (zRodina && !(jeQwen21(normalizuj(jmeno)) && jeVestavena(normalizuj(jmeno)))) return RODINA_MOTOR[zRodina] === motor;
  if (motor === "H3IMAGE") return hodiSeH3Image(jmeno);
  if (motor === "SENSENOVA" || motor === "MING") return false;
  const n = normalizuj(jmeno);
  if (n.includes("krea2identityedit") || (jeQwen21(n) && ["detailer", "outpaint", "objectremover", "bodyswap"].some((z) => n.includes(z)))) return false;
  let rodina: MotorObrazku;
  if (n.includes("krea2")) return false;
  else if (n.includes("flux3")) rodina = "FLUX3";
  else if (jeQwen21(n)) rodina = "QWEN21";
  else if (n.includes("klein") && n.includes("4b")) return false;
  else if (n.includes("klein") && n.includes("9b")) rodina = "KLEIN";
  else if (n.includes("qwen")) return false;
  else if (n.includes("klein") || n.includes("flux2")) return null;
  else if (["flux1", "fluxdev", "fluxfill", "fluxkontext", "sdxl", "sd15", "sd3", "zimage", "minimax", "wan2"].some((z) => n.includes(z))) return false;
  else return null;
  return rodina === motor;
}

export function loryProMotor(motor: MotorObrazku, vse: string[]): string[] {
  return vse.filter((j) => hodiSe(motor, j) === true).toSorted((a, b) => a.localeCompare(b));
}

export function loryProVideoH3(vse: string[]): string[] {
  return vse
    .filter((j) => {
      const rodina = infoLor[j]?.rodina;
      if (rodina) return rodina === "H3";
      if (hodiSeH3Image(j) === true) return false;
      const lomitko = j.search(/[/\\]/);
      const slozka = lomitko < 0 ? "" : j.slice(0, lomitko).toLowerCase();
      const slova = slovaJmena(j);
      return slozka === "h3" || slova.includes("h3") || normalizuj(j).includes("minimax");
    })
    .toSorted((a, b) => a.localeCompare(b));
}

const TECHNICKE =
  /^(v\d+(\.\d+)*[a-z]?|r\d+|rank\d+|e\d+|ep\d+|epoch\d+|step\d+|\d+steps?|\d{3,}|bf16|fp16|fp8|fp32|int8|int4|nf4|q\d|pruned|lora|loras|final|test\d*|beta\d*|alpha\d*|hybrid|w\d+a\d+)$/i;

export function citelnyNazevLory(soubor: string): string {
  const zjisteny = infoLor[soubor]?.nazev?.trim();
  if (zjisteny) return zjisteny.length > 60 ? zjisteny.slice(0, 57).trimEnd() + "…" : zjisteny;
  const jmeno = soubor.slice(soubor.search(/[^/\\]*$/)).replace(/\.[a-z0-9]+$/i, "");
  const nazev = jmeno
    .replace(/(^|[\s_-])v?\d+(\.\d+)+(?=$|[\s_-])/gi, " ")
    .replace(/([a-z])([A-Z])/g, "$1 $2")
    .split(/[\s_\-.]+/)
    .filter((s) => s && !TECHNICKE.test(s) && !RODINY.has(s.toLowerCase()) && !/^\d{1,2}$/.test(s))
    .join(" ")
    .trim();
  return nazev ? nazev.charAt(0).toUpperCase() + nazev.slice(1) : jmeno;
}

const RODINY = new Set(["qwen", "image", "qwenimage", "flux", "flux2", "flux3", "klein", "h3", "h3i", "mmh3i", "minimax", "ernie", "sensenova", "ming", "zimage", "wan", "wan2", "ltx", "9b", "4b", "sdxl"]);

export function citelneNazvyLor(nabidka: string[]): Map<string, string> {
  const mapa = new Map<string, string>();
  const pocty = new Map<string, number>();
  for (const soubor of nabidka) {
    const zaklad = citelnyNazevLory(soubor);
    const n = (pocty.get(zaklad) ?? 0) + 1;
    pocty.set(zaklad, n);
    mapa.set(soubor, n > 1 ? `${zaklad} (${n})` : zaklad);
  }
  return mapa;
}

export type ModelDomalovani = "FILL" | "KLEIN" | "QWEN21";

const obsahuje = (jmeno: string, co: string) => jmeno.toLowerCase().includes(co);

export function loryProModel(model: ModelDomalovani, vse: string[]): string[] {
  const flux2 = ["klein", "flux2", "flux.2", "f2k"];
  const vybrane =
    model === "KLEIN"
      ? vse.filter((j) => flux2.some((z) => obsahuje(j, z)))
      : model === "FILL"
        ? vse.filter((j) => (obsahuje(j, "flux") || obsahuje(j, "-f1")) && !flux2.some((z) => obsahuje(j, z)))
        : vse.filter(loraQwen21);
  return vybrane.toSorted();
}
