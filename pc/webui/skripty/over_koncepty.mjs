import assert from "node:assert/strict";
import { casZapisu, naposledy, popis, prazdne, rozeber, rozeberSeznam, rozhodni, sluc, stejne, KARTY_KONCEPTU } from "../src/stav/koncepty.ts";
import { ADAPTERY, ADAPTER_PODLE_KARTY, aspektZeStitku, stitekAspektu } from "../src/stav/konceptyKaret.ts";

let pocet = 0;
function test(nazev, f) {
  f();
  pocet++;
  console.log("OK  ", nazev);
}
const koncept = (zmeneno, zarizeni = "appka-a", pole = {}) => ({ karta: "IMAGE", verze: 1, zmeneno, zdroj: "appka", zarizeni, popis: "", pole });
const m = (znamy, ceka = false) => ({ znamy, ceka });

test("bez konceptu nebo s vlastním nic", () => {
  assert.deepEqual(rozhodni(null, "web-b", m(0), true), { druh: "nic" });
  assert.deepEqual(rozhodni(koncept(50, "web-b"), "web-b", m(0), true), { druh: "nic" });
});

test("známé nebo zahozené se znovu nenabízí", () => {
  assert.deepEqual(rozhodni(koncept(50), "web-b", m(50), false), { druh: "nic" });
  assert.deepEqual(rozhodni(koncept(50), "web-b", m(80, true), true), { druh: "nic" });
});

test("do prázdné karty převzít, do vyplněné nabídnout", () => {
  const c = koncept(50);
  assert.deepEqual(rozhodni(c, "web-b", m(10), true), { druh: "prevzit", k: c });
  assert.deepEqual(rozhodni(c, "web-b", m(10), false), { druh: "nabidnout", k: c });
  assert.deepEqual(rozhodni(c, "web-b", m(10, true), true), { druh: "nabidnout", k: c });
});

test("čas zápisu je novější než známé", () => {
  assert.equal(casZapisu(100, 50), 100);
  assert.equal(casZapisu(100, 200), 201);
});

test("sloučení zachová neznámé klíče druhé strany", () => {
  const v = sluc({ params: { prompt: "a", novePole: 7 }, budouci: { x: 1 }, web: { zadani: "a" } }, { params: { prompt: "b", aspect: "SQUARE_1_1" } });
  assert.ok(stejne(v, { params: { prompt: "b", novePole: 7, aspect: "SQUARE_1_1" }, budouci: { x: 1 }, web: { zadani: "a" } }));
  assert.ok(stejne(sluc({ a: { s: [1, 2], f: "x.png" } }, { a: { s: [3], f: null } }), { a: { s: [3], f: null } }));
  assert.ok(stejne({ a: null }, {}));
  assert.ok(!stejne({ a: [1] }, { a: [1, 2] }));
});

test("prázdná karta a popis", () => {
  assert.ok(prazdne({ params: { prompt: "  ", aspect: "LANDSCAPE_16_9", zimageModel: "qwen21" } }));
  assert.ok(prazdne({ upscaleScene: { source: null, metoda: "SEEDVR2" }, vstupy: { obrazky: [] } }));
  assert.ok(!prazdne({ upscaleScene: { source: "pocketcomfy_koncepty/a.png" } }));
  assert.ok(!prazdne({ vstupy: { obrazky: ["a.png"] } }));
  assert.ok(!prazdne({ talkScene: { lines: [{ key: 1, text: "Ahoj" }] } }));
  assert.equal(popis({ aioScene: { mode: "TEXT", prompt: "  Lesní   cesta\n v mlze " } }), "Lesní cesta v mlze");
  assert.equal(popis({ talkScene: { sceneNote: "", lines: [{ key: 1, text: "Ahoj" }] } }), "Ahoj");
  assert.equal(popis({ params: { aspect: "SQUARE_1_1" } }), "");
});

test("rozbor odpovědí serveru", () => {
  assert.equal(rozeber({ karta: "image", pole: {} }), null);
  assert.equal(rozeber({ karta: "IMAGE" }), null);
  assert.equal(rozeber("<!doctype html>"), null);
  assert.equal(rozeber({ karta: "IMAGE", zmeneno: 5, pole: { a: 1 } }).zmeneno, 5);
  const s = rozeberSeznam({ koncepty: [{ karta: "A", zmeneno: 1 }, { karta: "B", zmeneno: 9 }, { x: 1 }] });
  assert.deepEqual(s.map((x) => x.karta), ["B", "A"]);
  assert.deepEqual(rozeberSeznam(null), []);
});

test("naposledy jen z jiných zařízení", () => {
  const s = [
    { karta: "IMAGE", zmeneno: 900, zdroj: "appka", zarizeni: "appka-a", popis: "a" },
    { karta: "EDIT", zmeneno: 950, zdroj: "web", zarizeni: "web-ja", popis: "b" },
    { karta: "MUSIC", zmeneno: 100, zdroj: "appka", zarizeni: "appka-a", popis: "staré" },
    { karta: "CHAT", zmeneno: 990, zdroj: "appka", zarizeni: "appka-a", popis: "neumí" },
  ];
  assert.deepEqual(naposledy(s, "web-ja", ["IMAGE", "EDIT", "MUSIC"], 1000, 4, 500).map((x) => x.karta), ["IMAGE"]);
});

test("každá karta konceptu má adaptér", () => {
  assert.deepEqual(ADAPTERY.map((a) => a.karta).toSorted(), [...KARTY_KONCEPTU].toSorted());
});

test("poměr stran: štítek webu ↔ výčet jádra", () => {
  assert.equal(aspektZeStitku("16:9"), "LANDSCAPE_16_9");
  assert.equal(aspektZeStitku("9:16"), "PORTRAIT_9_16");
  assert.equal(aspektZeStitku("7:5"), undefined);
  assert.equal(stitekAspektu("ULTRAWIDE_21_9"), "21:9");
  assert.equal(stitekAspektu("NIC"), undefined);
});

const ZAPPKY = {
  IMAGE: { params: { prompt: "Maják na útesu", zimageModel: "flux3", aspect: "PORTRAIT_9_16" } },
  SBLIST: { params: { prompt: "Tři panely v lese", sbListModel: "h3image", aspect: "SQUARE_1_1" } },
  THREESTEP: { params: { prompt: "Rychlé video", seconds: 5, aspect: "SQUARE_1_1" }, vstupy: { obrazky: ["pocketcomfy_koncepty/a.png"] } },
  EDIT: { editScene: { prompt: "Přidej klobouk", motor: "QWEN21", source: "pocketcomfy_koncepty/s.png", person: "pocketcomfy_koncepty/p.png", moreReferences: [{ file: "pocketcomfy_koncepty/r.png" }] } },
  ALLINONE: { aioScene: { mode: "IMAGE", prompt: "Vítr", seconds: 7, first: { key: 1, image: "pocketcomfy_koncepty/f.png" }, last: { key: 2, image: null }, refs: [] } },
  UPSCALE: { upscaleScene: { source: "pocketcomfy_koncepty/z.png", metoda: "DLSS5", grid: "3x3", dlssSila: 1.5, novePole: true } },
  INPAINT: { inpaintScene: { source: "pocketcomfy_koncepty/i.png", mask: "pocketcomfy_koncepty/m.png", prompt: "Kočka", model: "FILL", lora: "", loraSila: 0.9, sila: 1, rezim: "MASKA", smery: ["NAHORU"] } },
  SBFILM: { sbFilmScene: { zdroj: "DEJ", storyboard: null, dej: "Muž jde lesem", scenar: "", nazev: "Les", postavy: [{ soubor: "pocketcomfy_koncepty/o.png" }] } },
  TALK: {
    talkScene: {
      sceneNote: "Kavárna",
      kamera: "NAJETI",
      prostredi: null,
      speakers: [{ key: 2, image: "pocketcomfy_koncepty/t.png", look: "modrá bunda", voice: { "@typ": "cz.promptlab.h3video.data.VoiceSource$Library", voiceId: "v1", voiceName: "Hlas 1" } }],
      lines: [{ key: 5, speakerKey: 2, text: "Dobrý den" }],
    },
  },
  MUSIC: { musicScene: { styl: "pop", text: "la la", maxSeconds: 120, plan: "MELODY", rezim: "NOVA", predloha: null, predlohaAkordy: true } },
  UPRAVA_VIDEA: { scailScene: { video: "pocketcomfy_koncepty/v.mp4", rezim: "ZADANI", popis: "Déšť" } },
};

test("koncept z appky do formuláře webu a zpět beze ztráty", () => {
  for (const [karta, pole] of Object.entries(ZAPPKY)) {
    const a = ADAPTER_PODLE_KARTY[karta];
    const formular = a.doFormulare(pole, {});
    const zpet = a.naPole(formular);
    assert.ok(stejne(sluc(pole, zpet), pole), `${karta}: ${JSON.stringify(zpet)}`);
    assert.ok(!prazdne(zpet), `${karta} po převzetí prázdná`);
  }
  const f = ADAPTER_PODLE_KARTY.IMAGE.doFormulare(ZAPPKY.IMAGE, { zadani: "", model: "qwen21", pomer: "16:9", seed: 3 });
  assert.equal(f.zadani, "Maják na útesu");
  assert.equal(f.pomer, "9:16");
  assert.equal(f.seed, 3);
  const t = ADAPTER_PODLE_KARTY.TALK.doFormulare(ZAPPKY.TALK, { repliky: [{ key: 5, postava: 2, text: "Dobrý den", podani: "klidně", model: "higgs", nahravka: { x: 1 } }] });
  assert.deepEqual(t.repliky[0].nahravka, { x: 1 }, "nahrávka ke stejnému textu zůstane");
  assert.equal(t.postavy[0].hlas, "v1");
  const z = ADAPTER_PODLE_KARTY.UPSCALE.doFormulare({ upscaleScene: { source: null, metoda: 5 } }, { fotka: "a.png", metoda: "SEEDVR2" });
  assert.equal(z.metoda, "SEEDVR2", "hodnota jiného typu se nepřevezme");
  assert.equal(z.fotka, "");
});

test("prázdný výchozí formulář je prázdná karta", () => {
  for (const a of ADAPTERY) assert.ok(prazdne(a.naPole({})), a.karta);
});

console.log(`testů: ${pocet}, prošlo: ${pocet}`);
