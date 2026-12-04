
export interface Obdelnik {
  x0: number;
  y0: number;
  x1: number;
  y1: number;
}

export const BARVA_RAMECKU = "rgb(237, 27, 36)";
const MRIZKA = 256;

export function tloustka(w: number, h: number): number {
  return Math.max(3, Math.round(Math.max(w, h) * 0.008));
}

const rozsir = (r: Obdelnik, o: number, w: number, h: number): Obdelnik => ({
  x0: Math.max(0, r.x0 - o),
  y0: Math.max(0, r.y0 - o),
  x1: Math.min(w, r.x1 + o),
  y1: Math.min(h, r.y1 + o),
});
const prekryva = (a: Obdelnik, b: Obdelnik) => a.x0 < b.x1 && b.x0 < a.x1 && a.y0 < b.y1 && b.y0 < a.y1;
const spoj = (a: Obdelnik, b: Obdelnik): Obdelnik => ({
  x0: Math.min(a.x0, b.x0),
  y0: Math.min(a.y0, b.y0),
  x1: Math.max(a.x1, b.x1),
  y1: Math.max(a.y1, b.y1),
});

export function obdelniky(maska: Uint8Array, w: number, h: number): Obdelnik[] {
  if (w <= 0 || h <= 0) return [];
  const bunka = Math.max(1, Math.floor((Math.max(w, h) + MRIZKA - 1) / MRIZKA));
  const gw = Math.floor((w + bunka - 1) / bunka);
  const gh = Math.floor((h + bunka - 1) / bunka);
  const zapnuto = new Uint8Array(gw * gh);
  for (let y = 0; y < h; y++) {
    const gy = Math.floor(y / bunka);
    const radek = y * w;
    for (let x = 0; x < w; x++) if (maska[radek + x]) zapnuto[gy * gw + Math.floor(x / bunka)] = 1;
  }
  const navstiveno = new Uint8Array(gw * gh);
  const vysledek: Obdelnik[] = [];
  const fronta = new Int32Array(gw * gh);
  for (let start = 0; start < zapnuto.length; start++) {
    if (!zapnuto[start] || navstiveno[start]) continue;
    let hlava = 0;
    let konec = 0;
    fronta[konec++] = start;
    navstiveno[start] = 1;
    let minX = gw;
    let minY = gh;
    let maxX = -1;
    let maxY = -1;
    while (hlava < konec) {
      const c = fronta[hlava++];
      const cx = c % gw;
      const cy = Math.floor(c / gw);
      minX = Math.min(minX, cx);
      maxX = Math.max(maxX, cx);
      minY = Math.min(minY, cy);
      maxY = Math.max(maxY, cy);
      for (let dy = -2; dy <= 2; dy++)
        for (let dx = -2; dx <= 2; dx++) {
          const nx = cx + dx;
          const ny = cy + dy;
          if (nx < 0 || ny < 0 || nx >= gw || ny >= gh) continue;
          const n = ny * gw + nx;
          if (zapnuto[n] && !navstiveno[n]) {
            navstiveno[n] = 1;
            fronta[konec++] = n;
          }
        }
    }
    vysledek.push({ x0: minX * bunka, y0: minY * bunka, x1: Math.min(w, (maxX + 1) * bunka), y1: Math.min(h, (maxY + 1) * bunka) });
  }
  const t = tloustka(w, h);
  const seznam = vysledek.map((r) => rozsir(r, t, w, h));
  let zmena = true;
  while (zmena) {
    zmena = false;
    hledej: for (let i = 0; i < seznam.length; i++)
      for (let j = i + 1; j < seznam.length; j++) {
        if (prekryva(rozsir(seznam[i], t, w, h), rozsir(seznam[j], t, w, h))) {
          seznam[i] = spoj(seznam[i], seznam[j]);
          seznam.splice(j, 1);
          zmena = true;
          break hledej;
        }
      }
  }
  return seznam.toSorted((a, b) => a.y0 - b.y0 || a.x0 - b.x0);
}

async function nactiObrazek(adresa: string): Promise<HTMLImageElement> {
  const img = new Image();
  img.crossOrigin = "anonymous";
  img.src = adresa;
  await img.decode();
  return img;
}

function platno(w: number, h: number) {
  const c = document.createElement("canvas");
  c.width = w;
  c.height = h;
  const g = c.getContext("2d", { willReadFrequently: true });
  if (!g) throw new Error("canvas");
  return { c, g };
}

export async function rameckyMasky(adresaMasky: string): Promise<{ w: number; h: number; ramecky: Obdelnik[]; tloustka: number }> {
  const stetec = await nactiObrazek(adresaMasky);
  const w = stetec.naturalWidth;
  const h = stetec.naturalHeight;
  const m = platno(w, h);
  m.g.drawImage(stetec, 0, 0);
  const mp = m.g.getImageData(0, 0, w, h).data;
  const zacmarano = new Uint8Array(w * h);
  for (let i = 0; i < w * h; i++) zacmarano[i] = mp[i * 4] > 127 ? 1 : 0;
  return { w, h, ramecky: obdelniky(zacmarano, w, h), tloustka: tloustka(w, h) };
}
