import { chromium } from "playwright";
import { readFileSync } from "node:fs";
import { mkdir, writeFile } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const SRC = path.join(path.dirname(fileURLToPath(import.meta.url)), "..", "src");
const cti = (soubor) => readFileSync(path.join(SRC, soubor), "utf8");
const MOTIVY = [...cti("vzhled/motivy.gen.ts").matchAll(/"id": "(\w+)"/g)].map((m) => ({ id: m[1] }));
const nabizene = JSON.parse(/export const SKUPINY[^=]*= (\[[\s\S]*?\]);/.exec(cti("karty/kartyAppky.gen.ts"))[1]).flatMap((s) => s.karty);
const cestaKarty = Object.fromEntries([...cti("karty/karty.ts").matchAll(/^  (\w+): "(\/[^"]*)",$/gm)].map((m) => [m[1], m[2]]));
const KARTY_CESTY = nabizene.map((id) => cestaKarty[id]);

const ADRESA = process.env.POCKETCOMFY_WEB ?? "http://127.0.0.1:5190";
const SLOZKA = path.join(path.dirname(fileURLToPath(import.meta.url)), "..", "snimky", "vzhledy");
const arg = (jmeno) => {
  const i = process.argv.indexOf(jmeno);
  return i >= 0 ? process.argv[i + 1].split(",") : null;
};
const VZHLEDY = arg("--jen") ?? MOTIVY.map((m) => m.id);
const STRANKY = arg("--stranky") ?? [...KARTY_CESTY, "/galerie", "/sprava-modelu", "/nastaveni"];
const BEZ_SNIMKU = process.argv.includes("--bez-snimku");
const JAZYKY = ["cs", "en"];
const SIRKY = [
  { jmeno: "desktop", viewport: { width: 1440, height: 900 }, mobil: false },
  { jmeno: "mobil", viewport: { width: 390, height: 844 }, mobil: true },
];

await mkdir(SLOZKA, { recursive: true });
const SEDA = Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="640" height="640"><rect width="640" height="640" fill="#3a443f"/></svg>');

function kontrolaStranky() {
  const parse = (c) => {
    const m = /rgba?\(([^)]+)\)/.exec(c);
    if (!m) return null;
    const p = m[1].split(/[ ,/]+/).filter(Boolean).map(Number);
    return { r: p[0], g: p[1], b: p[2], a: p.length > 3 ? p[3] : 1 };
  };
  const lin = (c) => {
    c /= 255;
    return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  };
  const jas = (c) => 0.2126 * lin(c.r) + 0.7152 * lin(c.g) + 0.0722 * lin(c.b);
  const smichej = (horni, dolni) => ({
    r: horni.r * horni.a + dolni.r * (1 - horni.a),
    g: horni.g * horni.a + dolni.g * (1 - horni.a),
    b: horni.b * horni.a + dolni.b * (1 - horni.a),
    a: 1,
  });
  const pozadiStranky = parse(getComputedStyle(document.body).backgroundColor);
  const pozadi = (el) => {
    const vrstvy = [];
    for (let e = el; e; e = e.parentElement) {
      const st = getComputedStyle(e);
      if (st.backgroundImage.includes("gradient") && e.classList.contains("vypln-cta")) return "cta";
      const c = parse(st.backgroundColor);
      if (c && c.a > 0) {
        vrstvy.push(c);
        if (c.a >= 0.999) break;
      }
    }
    let vysledek = pozadiStranky;
    for (let i = vrstvy.length - 1; i >= 0; i--) vysledek = smichej(vrstvy[i], vysledek);
    return vysledek;
  };
  const nalezy = [];
  for (const el of document.querySelectorAll("body *")) {
    const st = getComputedStyle(el);
    if (st.display === "none" || st.visibility === "hidden" || Number(st.opacity) === 0) continue;
    const vlastniText = [...el.childNodes].some((n) => n.nodeType === 3 && n.textContent.trim());
    if (!vlastniText) continue;
    const r = el.getBoundingClientRect();
    if (r.width === 0 || r.height === 0) continue;
    const text = el.textContent.trim().slice(0, 50);
    const preteka = el.scrollWidth > el.clientWidth + 1 || el.scrollHeight > el.clientHeight + 2;
    const orez = st.overflow !== "visible" || st.overflowX !== "visible" || st.overflowY !== "visible";
    const posuvne = /auto|scroll/.test(st.overflowX + st.overflowY);
    if (preteka && orez && !posuvne && st.textOverflow !== "ellipsis" && !/-webkit-box/.test(st.display)) nalezy.push(`USEKNUTÉ „${text}“`);
    if (r.right > window.innerWidth + 1 && !el.closest("[class*=overflow-x-auto]")) nalezy.push(`ZA OKRAJEM „${text}“`);
    if (el.closest(":disabled,[aria-disabled=true]")) continue;
    let pruhlednost = 1;
    for (let e = el; e; e = e.parentElement) if (!e.getAnimations().length) pruhlednost *= Number(getComputedStyle(e).opacity);
    const p = pozadi(el);
    if (p === "cta") continue;
    const c = parse(st.color);
    if (!c) continue;
    const pismo = smichej({ ...c, a: c.a * pruhlednost }, p);
    const k = (Math.max(jas(pismo), jas(p)) + 0.05) / (Math.min(jas(pismo), jas(p)) + 0.05);
    const velke = parseFloat(st.fontSize) >= 24 || (parseFloat(st.fontSize) >= 18.66 && Number(st.fontWeight) >= 700);
    if (k < (velke ? 3 : 4.5)) nalezy.push(`KONTRAST ${k.toFixed(2)} „${text}“ (${st.color} na ${JSON.stringify(p)})`);
  }
  if (document.documentElement.scrollWidth > window.innerWidth + 1) nalezy.push(`VODOROVNÝ POSUV ${document.documentElement.scrollWidth}px`);
  return nalezy;
}

const prohlizec = await chromium.launch({ channel: "chrome" });
const souhrn = [];
let chyb = 0;
for (const s of SIRKY) {
  for (const jazyk of JAZYKY) {
    for (const vzhled of VZHLEDY) {
      const kontext = await prohlizec.newContext({
        viewport: s.viewport,
        deviceScaleFactor: s.mobil ? 2 : 1,
        isMobile: s.mobil,
        hasTouch: s.mobil,
        locale: jazyk === "cs" ? "cs-CZ" : "en-US",
      });
      await kontext.addInitScript(
        ([v, j]) => {
          localStorage.setItem("pocketcomfy.vzhled", v);
          localStorage.setItem("pocketcomfy.jazyk", j);
        },
        [vzhled, jazyk],
      );
      await kontext.route(/\/comfy\/view\?/, (r) =>
        /\.(mp4|webm|mov|mkv)/i.test(r.request().url()) ? r.abort() : r.fulfill({ status: 200, contentType: "image/svg+xml", body: SEDA }),
      );
      const stranka = await kontext.newPage();
      const chybyStranky = [];
      stranka.on("pageerror", (e) => chybyStranky.push(e.message));
      for (const cesta of STRANKY) {
        await stranka.goto(ADRESA + cesta, { waitUntil: "load" });
        await stranka.evaluate(() => document.fonts.ready);
        await stranka.waitForTimeout(jazyk === "en" ? 900 : 600);
        const nazev = `${s.jmeno}-${jazyk}-${vzhled}${cesta.replaceAll("/", "_")}`;
        if (!BEZ_SNIMKU) await stranka.screenshot({ path: path.join(SLOZKA, `${nazev}.png`), fullPage: !s.mobil });
        const nalezy = [...(await stranka.evaluate(kontrolaStranky)), ...chybyStranky.splice(0).map((m) => `CHYBA STRÁNKY ${m}`)];
        if (nalezy.length) {
          chyb += nalezy.length;
          souhrn.push(`${nazev}:\n  ${[...new Set(nalezy)].join("\n  ")}`);
        }
      }
      await kontext.close();
      console.log(`${s.jmeno} ${jazyk} ${vzhled}: hotovo`);
    }
  }
}
await prohlizec.close();
await writeFile(path.join(SLOZKA, "nalezy.txt"), souhrn.join("\n") + "\n", "utf8");
console.log(souhrn.length ? souhrn.join("\n") : "bez nálezů");
console.log(`nálezů ${chyb}; snímky: ${SLOZKA}`);
process.exit(chyb ? 1 : 0);
