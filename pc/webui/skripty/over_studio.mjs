import { chromium } from "playwright";

const SERVER = process.env.SERVER ?? "http://127.0.0.1:8197";
const CIL = process.env.CIL ?? ".";
const prohlizec = await chromium.launch({ channel: "chrome" });
const chyby = [];

async function stranka(w, h) {
  const k = await prohlizec.newContext({ viewport: { width: w, height: h }, locale: "cs-CZ" });
  const s = await k.newPage();
  s.on("pageerror", (e) => chyby.push(`${w}: ${e.message}`));
  return s;
}

for (const [nazev, w, h] of [["desktop", 1920, 1080], ["notebook", 1366, 768], ["mobil", 390, 844]]) {
  const s = await stranka(w, h);
  await s.addInitScript(() => localStorage.removeItem("pocketcomfy.ulohy"));
  for (const cesta of ["/obrazek", "/video"]) {
    await s.goto(SERVER + cesta, { waitUntil: "networkidle" });
    await s.waitForTimeout(600);
    await s.screenshot({ path: `${CIL}/studio_${nazev}${cesta.replace("/", "_")}.png` });
  }
  const tl = await s.getByRole("button", { name: /Vygenerovat/ }).boundingBox();
  console.log(`${nazev}: tlačítko Vygenerovat y=${Math.round(tl?.y ?? -1)} (okno ${h})`);
  await s.context().close();
}

if (process.env.BEZ_GENEROVANI) {
  console.log("chyby stránky:", chyby.length ? chyby : "žádné");
  await prohlizec.close();
  process.exit(0);
}

const s = await stranka(1920, 1080);
await s.addInitScript(() => {
  if (!sessionStorage.getItem("test-init")) {
    sessionStorage.setItem("test-init", "1");
    localStorage.removeItem("pocketcomfy.ulohy");
    localStorage.setItem("pocketcomfy.obrazek", JSON.stringify({ model: "klein", pomer: "1:1", zadani: "" }));
  }
});
await s.goto(SERVER + "/obrazek", { waitUntil: "networkidle" });
const pole = s.getByPlaceholder("Co má být na obrázku");
const odesli = async (text) => {
  await pole.fill(text);
  await pole.press("Control+Enter");
  await s.waitForTimeout(1500);
};
await odesli("A ceramic teapot on a wooden table, soft daylight, product photo");
await odesli("A red bicycle leaning against a white wall, sunny street, photo");
await odesli("A green apple on a plate, studio light");
console.log("karet úloh:", await s.locator("article").count());
console.log("řádek cizích úloh:", (await s.getByText(/cizí úlo/).count()) > 0);
const tretí = s.locator("article").first();
console.log("třetí před zrušením:", (await tretí.locator("span").filter({ hasText: /Ve frontě|Připravuje|Generuje/ }).first().textContent()) ?? "?");
await tretí.getByRole("button", { name: "Zrušit" }).click();
await s.waitForTimeout(5000);
await s.screenshot({ path: `${CIL}/studio_fronta.png` });
const konec = Date.now() + 600_000;
while (Date.now() < konec) {
  const hotovo = await s.getByText(/Hotovo za/).count();
  const chyba = await s.getByText(/^Chyba$/).count();
  if (hotovo + chyba >= 2) break;
  await s.waitForTimeout(5000);
}
const stavy = await s.locator("article").evaluateAll((a) =>
  a.map((x) => (x.querySelector("span.text-ok, span.text-chyba, span.text-varovani, span.text-hi")?.textContent ?? "?") + " | " + (x.querySelector(".line-clamp-2")?.textContent ?? "")),
);
console.log("stavy karet:\n " + stavy.join("\n "));
await s.screenshot({ path: `${CIL}/studio_hotovo.png` });
console.log("chyby stránky:", chyby.length ? chyby : "žádné");
await prohlizec.close();
