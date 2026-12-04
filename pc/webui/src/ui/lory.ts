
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
  const hodnoceni = vse.map((j) => ({ j, h: hodiSe(motor, j) })).filter((x) => x.h !== false);
  return hodnoceni.toSorted((a, b) => Number(b.h === true) - Number(a.h === true) || a.j.localeCompare(b.j)).map((x) => x.j);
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
