import { chromium } from "playwright";
import { mkdir } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ADRESA = process.env.POCKETCOMFY_WEB ?? "http://127.0.0.1:8197";
const PREDPONA = process.argv[2] ?? "pred";
const SLOZKA = path.join(path.dirname(fileURLToPath(import.meta.url)), "..", "snimky", PREDPONA);
await mkdir(SLOZKA, { recursive: true });

const STRANKY = ["/obrazek", "/video", "/galerie", "/sprava-modelu", "/nastaveni"];
const SIRKY = [
  { jmeno: "desktop", viewport: { width: 1440, height: 900 } },
  { jmeno: "notebook", viewport: { width: 1280, height: 760 } },
  { jmeno: "mobil", viewport: { width: 390, height: 844 }, isMobile: true, hasTouch: true },
];

const prohlizec = await chromium.launch();
for (const s of SIRKY) {
  const kontext = await prohlizec.newContext({
    viewport: s.viewport,
    deviceScaleFactor: s.jmeno === "mobil" ? 2 : 1,
    isMobile: s.isMobile ?? false,
    hasTouch: s.hasTouch ?? false,
    locale: "cs-CZ",
  });
  const SEDA = Buffer.from(
    '<svg xmlns="http://www.w3.org/2000/svg" width="640" height="640"><rect width="640" height="640" fill="#3a443f"/></svg>',
  );
  await kontext.route(/\/comfy\/view\?/, (r) =>
    /\.(mp4|webm|mov|mkv)/i.test(r.request().url()) ? r.abort() : r.fulfill({ status: 200, contentType: "image/svg+xml", body: SEDA }),
  );
  const stranka = await kontext.newPage();
  stranka.on("pageerror", (e) => console.error("chyba stránky:", e.message));
  for (const cesta of STRANKY) {
    await stranka.goto(ADRESA + cesta, { waitUntil: "networkidle" });
    await stranka.evaluate(() => document.fonts.ready);
    await stranka.waitForTimeout(600);
    const soubor = path.join(SLOZKA, `${s.jmeno}${cesta.replaceAll("/", "_")}.png`);
    await stranka.screenshot({ path: soubor, fullPage: true });
    const useknute = await stranka.evaluate(() => {
      const vysledek = [];
      for (const el of document.querySelectorAll("body *")) {
        const st = getComputedStyle(el);
        if (st.display === "none" || st.visibility === "hidden") continue;
        const text = (el.childNodes.length && [...el.childNodes].some((n) => n.nodeType === 3 && n.textContent.trim()))
          ? el.textContent.trim().slice(0, 60)
          : "";
        if (!text) continue;
        const r = el.getBoundingClientRect();
        if (r.width === 0) continue;
        const preteka = el.scrollWidth > el.clientWidth + 1 || el.scrollHeight > el.clientHeight + 2;
        const orez = st.overflow !== "visible" || st.overflowX !== "visible" || st.overflowY !== "visible";
        if (preteka && orez && st.textOverflow !== "ellipsis" && !/-webkit-box/.test(st.display)) {
          vysledek.push(`přetéká v ${el.tagName.toLowerCase()} (${Math.round(r.width)}×${Math.round(r.height)}): „${text}“`);
        }
        if (r.right > window.innerWidth + 1) vysledek.push(`za okrajem okna: „${text}“`);
      }
      if (document.documentElement.scrollWidth > window.innerWidth) vysledek.push(`vodorovný posuv stránky ${document.documentElement.scrollWidth}px`);
      return vysledek;
    });
    console.log(`${s.jmeno} ${cesta}: ${useknute.length ? "\n  " + useknute.join("\n  ") : "ok"}`);
  }
  await kontext.close();
}
await prohlizec.close();
console.log("snímky:", SLOZKA);
