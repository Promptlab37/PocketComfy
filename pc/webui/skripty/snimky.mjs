import { chromium } from "playwright";
import { mkdir } from "node:fs/promises";
import path from "node:path";
import { fileURLToPath } from "node:url";

const ADRESA = process.env.POCKETCOMFY_WEB ?? "http://localhost:5190";
const SLOZKA = path.join(path.dirname(fileURLToPath(import.meta.url)), "..", "snimky");
const GENEROVAT = process.argv.includes("--generovat");
const ZADANI =
  "A small wooden sailboat on a calm mountain lake at sunrise, soft golden light, thin mist over the water, pine forest on the shore, photorealistic";

await mkdir(SLOZKA, { recursive: true });

const prohlizec = await chromium.launch();
const kontext = await prohlizec.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 2, locale: "cs-CZ" });
const stranka = await kontext.newPage();
stranka.on("pageerror", (e) => console.error("chyba stránky:", e.message));
stranka.on("console", (m) => {
  if (m.type() === "error") console.error("konzole:", m.text());
});

async function snimek(nazev, { cela = true } = {}) {
  await stranka.waitForTimeout(400);
  const cesta = path.join(SLOZKA, `${nazev}.png`);
  await stranka.screenshot({ path: cesta, fullPage: cela });
  console.log("snímek:", cesta);
}

async function otevri(cesta) {
  await stranka.goto(ADRESA + cesta, { waitUntil: "networkidle" });
  await stranka.evaluate(() => document.fonts.ready);
}

await otevri("/obrazek");
await stranka.getByRole("button", { name: "FLUX 3 Klein" }).click();
await snimek("01-obrazek-flux3");
await stranka.getByRole("button", { name: "Qwen Image 2.1" }).click();
await snimek("02-obrazek-qwen21");
await stranka.getByRole("button", { name: "Pevný" }).click();
await stranka.getByRole("button", { name: "Přidat" }).click();
await snimek("03-obrazek-seed-lora");

await otevri("/prubeh");
await snimek("04-prubeh-prazdny");
await otevri("/galerie");
await snimek("05-galerie");
await otevri("/nastaveni");
await snimek("06-nastaveni");

await otevri("/sprava-modelu");
await snimek("08-modely");
const prvniKarta = stranka.getByRole("button", { expanded: false }).first();
if (await prvniKarta.count()) {
  await prvniKarta.click();
  await snimek("09-modely-rozbalena");
}

await stranka.setViewportSize({ width: 420, height: 900 });
await otevri("/obrazek");
await snimek("07-obrazek-uzke");
await stranka.setViewportSize({ width: 390, height: 844 });
await otevri("/sprava-modelu");
await snimek("09-modely-uzke");
await stranka.setViewportSize({ width: 1440, height: 900 });

if (GENEROVAT) {
  await otevri("/obrazek");
  await stranka.evaluate(() => localStorage.removeItem("pocketcomfy.obrazek"));
  await otevri("/obrazek");
  await stranka.getByRole("button", { name: "FLUX 3 Klein" }).click();
  await stranka.getByRole("button", { name: "1:1", exact: true }).click();
  await stranka.getByPlaceholder("Co má být na obrázku").fill(ZADANI);
  await snimek("10-obrazek-vyplneny");
  await stranka.getByRole("button", { name: "Vygenerovat obrázek" }).click();
  await stranka.waitForURL("**/prubeh", { timeout: 30_000 });
  console.log("odesláno, sleduji průběh…");

  const zacatek = Date.now();
  let snimkuBehu = 0;
  let hotovo = false;
  while (Date.now() - zacatek < 20 * 60_000) {
    await stranka.waitForTimeout(3_000);
    const text = (await stranka.locator("main").innerText()).toLowerCase();
    const procenta = text.match(/(\d+)%/)?.[1] ?? "?";
    const maVylepsene = text.includes("vylepšené zadání");
    const maVysledek = text.includes("výsledek");
    console.log(`  ${Math.round((Date.now() - zacatek) / 1000)} s: ${procenta}%  vylepšené=${maVylepsene}  výsledek=${maVysledek}`);
    if (snimkuBehu < 3 && Number(procenta) > 0 && Number(procenta) < 100) {
      snimkuBehu += 1;
      await snimek(`11-prubeh-bezi-${snimkuBehu}`, { cela: false });
    }
    if (maVysledek) {
      hotovo = true;
      break;
    }
    if (text.includes("chyba v uzlu") || text.includes("zrušeno")) {
      await snimek("12-prubeh-chyba");
      break;
    }
  }
  if (hotovo) {
    await snimek("12-prubeh-hotovo");
    await otevri("/galerie");
    await snimek("13-galerie-po-generovani");
    await stranka.locator("main button.karta").first().click();
    await stranka.waitForTimeout(800);
    await snimek("14-galerie-detail", { cela: false });
  } else {
    console.error("obrázek se nedokončil v limitu");
  }
}

await prohlizec.close();
