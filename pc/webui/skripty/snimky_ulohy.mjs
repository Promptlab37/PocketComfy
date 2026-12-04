import { chromium } from "playwright";
import { mkdir } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ADRESA = process.env.POCKETCOMFY_WEB ?? "http://localhost:5190";
const SLOZKA = path.join(path.dirname(fileURLToPath(import.meta.url)), "..", "snimky", process.argv[2] ?? "ulohy");
await mkdir(SLOZKA, { recursive: true });

const historie = await (await fetch("http://127.0.0.1:8188/history?max_items=6")).json();
const ulohy = Object.entries(historie)
  .filter(([, h]) => h.status?.completed)
  .slice(0, 4)
  .map(([id], i) => ({
    promptId: id,
    druh: "obrazek",
    tridyUzlu: {},
    odeslano: Date.now() - (i + 1) * 60_000,
    zadani: "A small wooden sailboat on a calm mountain lake at sunrise, soft golden light, thin mist over the water",
    modelTitle: "Qwen Image 2.1",
    pomer: i % 2 ? "768×1344" : "1344×768",
    kroky: 25,
    seed: 1,
    poznamky: [],
    pozadavek: {},
  }));

const SEDA = Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="640" height="640"><rect width="640" height="640" fill="#3a443f"/></svg>');
const prohlizec = await chromium.launch();
for (const [jmeno, viewport, mobil] of [
  ["desktop", { width: 1440, height: 900 }, false],
  ["mobil", { width: 390, height: 844 }, true],
]) {
  const kontext = await prohlizec.newContext({ viewport, deviceScaleFactor: mobil ? 2 : 1, isMobile: mobil, hasTouch: mobil, locale: "cs-CZ" });
  await kontext.route(/\/comfy\/view\?/, (r) => r.fulfill({ status: 200, contentType: "image/svg+xml", body: SEDA }));
  await kontext.addInitScript((u) => localStorage.setItem("pocketcomfy.ulohy", u), JSON.stringify(ulohy));
  const stranka = await kontext.newPage();
  await stranka.goto(ADRESA + "/obrazek", { waitUntil: "networkidle" });
  await stranka.waitForTimeout(1500);
  await stranka.screenshot({ path: path.join(SLOZKA, `${jmeno}_ulohy.png`), fullPage: true });
  await kontext.close();
}
await prohlizec.close();
console.log("úloh:", ulohy.length, "snímky:", SLOZKA);
