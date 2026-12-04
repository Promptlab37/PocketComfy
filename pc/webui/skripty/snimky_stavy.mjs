import { chromium } from "playwright";
import { mkdir } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ADRESA = process.env.POCKETCOMFY_WEB ?? "http://localhost:5190";
const SLOZKA = path.join(path.dirname(fileURLToPath(import.meta.url)), "..", "snimky", process.argv[2] ?? "stavy");
await mkdir(SLOZKA, { recursive: true });
const SEDA = Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="640" height="640"><rect width="640" height="640" fill="#3a443f"/></svg>');

const prohlizec = await chromium.launch();
async function kontext(viewport, mobil) {
  const k = await prohlizec.newContext({ viewport, deviceScaleFactor: mobil ? 2 : 1, isMobile: mobil, hasTouch: mobil, locale: "cs-CZ" });
  await k.route(/\/comfy\/view\?/, (r) => r.fulfill({ status: 200, contentType: "image/svg+xml", body: SEDA }));
  await k.addInitScript(() => localStorage.clear());
  return k;
}

const d = await kontext({ width: 1440, height: 900 }, false);
const s = await d.newPage();
s.on("pageerror", (e) => console.error("chyba stránky:", e.message));
await s.goto(ADRESA + "/obrazek", { waitUntil: "networkidle" });
await s.getByRole("button", { name: "Vygenerovat" }).click();
console.log("fokus po kliku na prázdné:", await s.evaluate(() => document.activeElement?.getAttribute("aria-label")));
const panel = s.getByRole("complementary", { name: "Nastavení" });
await panel.locator("summary").click();
await panel.getByRole("button", { name: "Pevný" }).click();
await panel.getByRole("button", { name: "Přidat" }).click();
await s.getByRole("textbox", { name: "Zadání" }).fill("Portrét staré rybářky v pláštěnce, déšť, měkké světlo z okna, " .repeat(4));
await panel.evaluate((e) => e.scrollTo(0, e.scrollHeight));
await s.waitForTimeout(300);
await s.screenshot({ path: path.join(SLOZKA, "desktop_pokrocile.png") });
await d.close();

const m = await kontext({ width: 390, height: 844 }, true);
const t = await m.newPage();
await t.goto(ADRESA + "/video", { waitUntil: "networkidle" });
await t.locator("details summary", { hasText: "Nastavení" }).click();
await t.waitForTimeout(300);
await t.screenshot({ path: path.join(SLOZKA, "mobil_video_nastaveni.png"), fullPage: true });
await m.close();
await prohlizec.close();
console.log("snímky:", SLOZKA);
