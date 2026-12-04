import { chromium } from "playwright";

const SERVER = process.env.SERVER ?? "http://127.0.0.1:8198";
const SOUBOR = process.env.SOUBOR;
if (!SOUBOR) throw new Error("Zadej SOUBOR (zkušební výstup ke smazání a vrácení).");
const jmeno = SOUBOR.split("/").pop();

const prohlizec = await chromium.launch({ channel: "chrome" });
const stranka = await prohlizec.newPage({ viewport: { width: 1920, height: 1080 } });
const chyby = [];
stranka.on("pageerror", (e) => chyby.push(e.message));

await stranka.goto(SERVER + "/video");
await stranka.getByText("Vygenerovat video").waitFor({ timeout: 15_000 });
await stranka.getByRole("button", { name: "9:16" }).waitFor();
const sirka = await stranka.locator("main").evaluate((m) => m.getBoundingClientRect().width);
console.log("video: karta načtená, šířka obsahu", Math.round(sirka), "px");
if (process.env.SNIMEK) await stranka.screenshot({ path: process.env.SNIMEK });
const odkazVideo = await stranka.getByRole("link", { name: "Video" }).count();
console.log("video: odkaz v navigaci", odkazVideo > 0);

await stranka.goto(SERVER + "/galerie");
const dlazdice = stranka.locator(`button[title], button`).filter({ hasText: jmeno }).first();
await dlazdice.waitFor({ timeout: 20_000 });
console.log("galerie: zkušební soubor v Galerii (podsložka)", jmeno);
await dlazdice.click();
await stranka.getByRole("button", { name: "Smazat" }).click();
await stranka.getByText("Vrátit").waitFor({ timeout: 10_000 });
await stranka.keyboard.press("Escape");
const poSmazani = await stranka.locator("button").filter({ hasText: jmeno }).count();
console.log("galerie: po smazání dlaždic se jménem", poSmazani);
const naServeruPo = await (await fetch(SERVER + "/galerie/soubory?max=50")).json();
console.log("galerie: na serveru po smazání", naServeruPo.soubory.some((s) => s.soubor === SOUBOR));
await stranka.getByText("Vrátit").click();
await stranka.locator("button").filter({ hasText: jmeno }).first().waitFor({ timeout: 20_000 });
const naServeruVraceno = await (await fetch(SERVER + "/galerie/soubory?max=50")).json();
console.log("galerie: po Vrátit zpátky na serveru", naServeruVraceno.soubory.some((s) => s.soubor === SOUBOR));

await stranka.getByRole("button", { name: "Vybrat" }).click();
await stranka.locator("button").filter({ hasText: jmeno }).first().click();
console.log("galerie: výběr", await stranka.getByText(/Vybráno \d+/).textContent());
await stranka.getByRole("button", { name: "Hotovo" }).click();

console.log("chyby stránky:", chyby.length ? chyby : "žádné");
await prohlizec.close();
