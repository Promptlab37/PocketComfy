import { chromium } from "playwright";
import { mkdir } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ADRESA = process.env.POCKETCOMFY_WEB ?? "http://127.0.0.1:8207";
const SLOZKA = path.join(path.dirname(fileURLToPath(import.meta.url)), "..", "snimky", process.argv[2] ?? "server");
await mkdir(SLOZKA, { recursive: true });
const SEDA = Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="640" height="640"><rect width="640" height="640" fill="#3a443f"/></svg>');
const VELIKOSTI = [
  { jm: "1440", viewport: { width: 1440, height: 900 }, mobil: false },
  { jm: "390", viewport: { width: 390, height: 844 }, mobil: true },
];

const prohlizec = await chromium.launch();
async function kontext(v) {
  const k = await prohlizec.newContext({ viewport: v.viewport, deviceScaleFactor: 2, isMobile: v.mobil, hasTouch: v.mobil, locale: "cs-CZ" });
  await k.route(/\/comfy\/view\?/, (r) => r.fulfill({ status: 200, contentType: "image/svg+xml", body: SEDA }));
  await k.addInitScript(() => localStorage.clear());
  return k;
}
async function api(cesta, telo) {
  const r = await fetch(ADRESA + cesta, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(telo) });
  return r.json();
}
async function pretece(s) {
  return s.evaluate(() => document.documentElement.scrollWidth > window.innerWidth);
}

async function snimek(s, jmeno, cela = true) {
  await s.waitForTimeout(400);
  await s.screenshot({ path: path.join(SLOZKA, jmeno + ".png"), fullPage: cela });
  console.log(jmeno, (await pretece(s)) ? "PŘETÉKÁ" : "ok");
}

await api("/modely/karty", { odebrat: ["image"] });
for (const v of VELIKOSTI) {
  const k = await kontext(v);
  const s = await k.newPage();
  s.on("pageerror", (e) => console.error("chyba stránky:", e.message));
  await s.goto(ADRESA + "/obrazek", { waitUntil: "networkidle" });
  console.log("první spuštění, tlačítko:", await s.getByRole("link", { name: "Vybrat modely" }).count());
  await snimek(s, `01-prvni-spusteni-${v.jm}`, false);
  await s.goto(ADRESA + "/nastaveni", { waitUntil: "networkidle" });
  await snimek(s, `02-nastaveni-${v.jm}`);
  await s.goto(ADRESA + "/sprava-modelu", { waitUntil: "networkidle" });
  await s.getByText("Služby (").scrollIntoViewIfNeeded();
  await snimek(s, `03-modely-sluzby-${v.jm}`, false);
  await k.close();
}

await api("/modely/karty", { vybrat: ["image"] });
for (const v of VELIKOSTI) {
  const k = await kontext(v);
  const s = await k.newPage();
  s.on("pageerror", (e) => console.error("chyba stránky:", e.message));
  await s.goto(ADRESA + "/obrazek", { waitUntil: "networkidle" });
  await s.getByRole("textbox", { name: "Zadání" }).fill("Liška ve sněhu za soumraku");
  await s.getByRole("button", { name: "Vygenerovat" }).click();
  await s.getByText("Pro tuto kartu chybí").waitFor({ timeout: 30_000 });
  await snimek(s, `04-chybi-modely-${v.jm}`, false);
  if (!v.mobil) {
    const panel = s.getByRole("complementary", { name: "Nastavení" });
    await panel.locator("summary", { hasText: "Pokročilé" }).click();
    await panel.getByRole("button", { name: "Přidat" }).click();
    const pole = panel.getByPlaceholder(/LoRA/);
    console.log("LoRA pole:", await pole.getAttribute("placeholder"), "| datalist:", await s.locator("datalist option").count());
    await panel.evaluate((e) => e.scrollTo(0, e.scrollHeight));
    await snimek(s, `05-lora-${v.jm}`, false);
    console.log("hlavička:", (await s.locator("header a[href='/nastaveni'][title]").getAttribute("title"))?.replaceAll("\n", " | "));
  }
  await k.close();
}
await api("/modely/karty", { odebrat: ["image"] });
await prohlizec.close();
