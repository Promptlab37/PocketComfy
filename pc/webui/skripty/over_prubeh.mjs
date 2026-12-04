import { chromium } from "playwright";

const SERVER = process.env.SERVER ?? "http://127.0.0.1:8197";
const prohlizec = await chromium.launch({ channel: "chrome" });
const s = await (await prohlizec.newContext({ viewport: { width: 1600, height: 1000 } })).newPage();
await s.addInitScript(() => {
  if (!sessionStorage.getItem("init")) {
    sessionStorage.setItem("init", "1");
    localStorage.removeItem("pocketcomfy.ulohy");
    localStorage.setItem("pocketcomfy.obrazek", JSON.stringify({ model: "klein", pomer: "1:1", zadani: "A small cactus in a terracotta pot, white background" }));
  }
});
await s.goto(SERVER + "/obrazek", { waitUntil: "networkidle" });
await s.getByRole("button", { name: /Vygenerovat obrázek/ }).click();
const videno = [];
const konec = Date.now() + 300_000;
while (Date.now() < konec) {
  const t = (await s.locator("article span").filter({ hasText: /Ve frontě|Připravuje|Generuje|Hotovo|Chyba|Zrušeno/ }).first().textContent().catch(() => "")) ?? "";
  const nahled = await s.locator("article img").count();
  const zaznam = `${t.replace(/ · \d+(:\d+)? ?s?$/, "")}${nahled ? " [obraz]" : ""}`;
  if (videno[videno.length - 1] !== zaznam) videno.push(zaznam);
  if (/Hotovo|Chyba|Zrušeno/.test(t)) break;
  await s.waitForTimeout(500);
}
console.log(videno.join("\n"));
await prohlizec.close();
