import assert from "node:assert/strict";
import { casZapisu, naposledy, popis, prazdne, rozeber, rozeberSeznam, rozhodni, sluc, stejne, KARTY_KONCEPTU } from "../src/stav/koncepty.ts";
import { ADAPTERY, ADAPTER_PODLE_KARTY, aspektZeStitku, stitekAspektu } from "../src/stav/konceptyKaret.ts";
import { bezSouboru, prepiseRozpracovane, souboryFormulare } from "../src/stav/znovu.ts";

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
  ALLINONE: {
    aioScene: {
      mode: "KEYFRAMES", prompt: "Vítr", seconds: 7, first: { key: 1, image: "pocketcomfy_koncepty/f.png" }, last: { key: 2, image: null }, refs: [],
      useLastFrame: false, refVideo: "pocketcomfy_koncepty/r.mp4", refVideoAudio: true, sourceVideo: "pocketcomfy_koncepty/s.mp4",
      keys: [{ key: 1, image: "pocketcomfy_koncepty/k1.png", position: 1 }, { key: 2, image: null, position: 40 }],
    },
  },
  UPSCALE: { upscaleScene: { source: "pocketcomfy_koncepty/z.png", metoda: "DLSS5", grid: "3x3", dlssSila: 1.5, novePole: true } },
  INPAINT: { inpaintScene: { source: "pocketcomfy_koncepty/i.png", mask: "pocketcomfy_koncepty/m.png", prompt: "Kočka", model: "FILL", lora: "", loraSila: 0.9, sila: 1, rezim: "MASKA", smery: ["NAHORU"] } },
  SBFILM: { sbFilmScene: { zdroj: "DEJ", storyboard: null, dej: "Muž jde lesem", scenar: "", nazev: "Les", postavy: [{ soubor: "pocketcomfy_koncepty/o.png" }] } },
  TALK: {
    talkScene: {
      sceneNote: "Kavárna",
      kamera: "NAJETI",
      prostredi: null,
      speakers: [{ key: 2, image: "pocketcomfy_koncepty/t.png", look: "modrá bunda", voice: { "@typ": "cz.promptlab.h3video.data.VoiceSource$Library", voiceId: "v1", voiceName: "Hlas 1" } }],
      lines: [
        { key: 5, speakerKey: 2, text: "Dobrý den", podani: "klidně", audio: "pocketcomfy_koncepty/d.wav", spokenText: "Dobrý den", spokenVoice: "lib:v1", spokenPodani: "klidně", audioSeconds: 2.5, pokus: 1 },
        { key: 6, speakerKey: 2, text: "Na shledanou", podani: "", audio: "pocketcomfy_koncepty/n.wav", spokenText: "Na shledanou", spokenVoice: "vlastni", spokenPodani: "", audioSeconds: 1.5, pokus: 0 },
        { key: 7, speakerKey: 2, text: "Ještě něco", podani: "", audio: null, spokenText: "", spokenVoice: "", spokenPodani: "", audioSeconds: 0, pokus: 0 },
      ],
    },
  },
  MUSIC: { musicScene: { styl: "pop", text: "la la", maxSeconds: 120, plan: "MELODY", rezim: "NOVA", predloha: null, predlohaAkordy: true } },
  UPRAVA_VIDEA: {
    scailScene: {
      video: "pocketcomfy_koncepty/v.mp4", rezim: "RYCHLOST", popis: "Déšť", rychlost: 1.6, rychlostCast: true, rychlostOd: 1.5, rychlostDo: 4, rychlostNabeh: 0.5,
      maskTarget: "head", maskObjects: 2, refs: [{ key: 1, image: "pocketcomfy_koncepty/n.png" }], sekundy: 8,
      postava: "pocketcomfy_koncepty/p.png", kohoVymenit: "human", motorPostavy: "H3", postavaOd: 2, postavaDo: 9,
      predlohaDruh: "OBRYSY", predlohaRychle: false, predlohaSekundy: 7, zadaniRychle: false,
      zadaniReference: "pocketcomfy_koncepty/z.png", hlasId: "v1", hlasNazev: "Hlas 1",
    },
  },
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
  const mistniNahravka = { jmeno: "pocketcomfy_koncepty/d.wav", x: 1 };
  const t = ADAPTER_PODLE_KARTY.TALK.doFormulare(ZAPPKY.TALK, { repliky: [{ key: 5, postava: 2, text: "Dobrý den", podani: "klidně", model: "higgs", nahravka: mistniNahravka }] });
  assert.deepEqual(t.repliky[0].nahravka, mistniNahravka, "stejná nahrávka ke stejnému textu zůstane");
  assert.equal(t.postavy[0].hlas, "v1");
  const z = ADAPTER_PODLE_KARTY.UPSCALE.doFormulare({ upscaleScene: { source: null, metoda: 5 } }, { fotka: "a.png", metoda: "SEEDVR2" });
  assert.equal(z.metoda, "SEEDVR2", "hodnota jiného typu se nepřevezme");
  assert.equal(z.fotka, "");
});

test("koncept z appky k jiné práci nenechá místní vstupy, které nepřenáší", () => {
  const postava = { jmeno: "p.png", nazev: "p.png", meta: null };
  const mistni = { video: { jmeno: "stare.mp4", nazev: "stare.mp4", meta: null }, popis: "", postava, hlas: { id: "h", nazev: "H" }, refs: [postava], reference: postava, scena: { rezim: "POSTAVA", maskTarget: "head", postavaOd: 3, postavaDo: 9, motorPostavy: "H3" } };
  const u = ADAPTER_PODLE_KARTY.UPRAVA_VIDEA;
  const jine = u.doFormulare({ scailScene: { video: "pocketcomfy_koncepty/v.mp4", rezim: "POSTAVA", popis: "Déšť" } }, mistni, true);
  assert.equal(jine.postava, null, "fotka postavy patřila k jinému videu");
  assert.equal(jine.hlas, null);
  assert.deepEqual(jine.refs, []);
  assert.deepEqual(jine.scena, { rezim: "POSTAVA", motorPostavy: "H3" }, "cíl masky a úsek pryč, motor zůstane");
  const stejne = u.doFormulare({ scailScene: { video: "stare.mp4", rezim: "POSTAVA", popis: "Déšť" } }, mistni, true);
  assert.deepEqual(stejne.postava, postava, "stejné video a režim: vstupy zůstanou");
  assert.equal(stejne.scena.postavaOd, 3);
  assert.deepEqual(u.doFormulare({ scailScene: { video: "pocketcomfy_koncepty/v.mp4", rezim: "POSTAVA", popis: "" } }, mistni).postava, postava, "koncept z jiného prohlížeče nese celý formulář");
  const rychlost = u.doFormulare({ scailScene: { video: "pocketcomfy_koncepty/v.mp4", rezim: "RYCHLOST", popis: "" } }, { ...mistni, scena: { rezim: "RYCHLOST", rychlost: 2, rychlostCast: true, rychlostOd: 3, rychlostDo: 9 } }, true);
  assert.deepEqual(rychlost.scena, { rezim: "RYCHLOST", rychlost: 2 }, "úsek rychlosti patřil k jinému videu");

  const a = ADAPTER_PODLE_KARTY.ALLINONE;
  const video = { jmeno: "ref.mp4", nazev: "ref.mp4", meta: null };
  const aio = { scena: { mode: "EXTEND", useLastFrame: false }, prompt: "", prvni: null, posledni: null, refs: [], refVideo: video, zdroj: video, klice: [{ soubor: postava, pozice: 9 }] };
  const prevzate = a.doFormulare({ aioScene: { mode: "IMAGE", prompt: "Vítr", seconds: 7, first: { key: 1, image: "f.png" }, last: { key: 2, image: "l.png" }, refs: [] } }, aio, true);
  assert.equal(prevzate.zdroj, null, "video k prodloužení z minulé práce se nepoužije");
  assert.equal(prevzate.refVideo, null);
  assert.deepEqual(prevzate.klice, [{ soubor: null, pozice: 1 }]);
  assert.equal(prevzate.scena.useLastFrame, true, "poslední snímek z konceptu se zapne");
  const beze = a.doFormulare({ aioScene: { mode: "IMAGE", prompt: "Vítr", seconds: 7, first: { key: 1, image: "f.png" }, last: { key: 2, image: null }, refs: [] } }, { ...aio, scena: { mode: "IMAGE", useLastFrame: true } }, true);
  assert.equal(beze.scena.useLastFrame, false, "bez posledního snímku v konceptu se vypne");
  const prodlouzeni = a.doFormulare({ aioScene: { mode: "EXTEND", prompt: "Dál", seconds: 5, first: { key: 1, image: null }, last: { key: 2, image: null }, refs: [] } }, aio, true);
  assert.deepEqual(prodlouzeni.zdroj, video, "stejný režim a stejné fotky: rozdělaná práce zůstane");
});

test("nová pole konceptů: web je čte i zapisuje prázdná", () => {
  const a = ADAPTER_PODLE_KARTY.ALLINONE;
  const fa = a.doFormulare(ZAPPKY.ALLINONE, {}, true);
  assert.equal(fa.refVideo.jmeno, "pocketcomfy_koncepty/r.mp4");
  assert.equal(fa.zdroj.jmeno, "pocketcomfy_koncepty/s.mp4");
  assert.deepEqual(fa.klice.map((k) => [k.soubor?.jmeno ?? null, k.pozice]), [["pocketcomfy_koncepty/k1.png", 1], [null, 40]]);
  assert.equal(fa.scena.refVideoAudio, true);
  const prazdne = a.naPole({}).aioScene;
  assert.deepEqual(
    [prazdne.useLastFrame, prazdne.refVideo, prazdne.refVideoAudio, prazdne.sourceVideo, prazdne.keys],
    [false, null, false, null, [{ key: 1, image: null, position: 1 }]],
    "prázdné hodnoty se zapisují (přepíšou starou hodnotu z appky)",
  );
  const video = { jmeno: "ref.mp4", nazev: "ref.mp4", meta: null };
  const vycistene = a.doFormulare({ aioScene: { mode: "REFERENCE", refVideo: null, sourceVideo: null, keys: [] } }, { scena: { mode: "REFERENCE" }, refVideo: video, zdroj: video, klice: [{ soubor: video, pozice: 9 }] });
  assert.equal(vycistene.refVideo, null, "null v konceptu místní video vyprázdní");
  assert.equal(vycistene.zdroj, null);
  assert.deepEqual(vycistene.klice, [{ soubor: null, pozice: 1 }]);

  const u = ADAPTER_PODLE_KARTY.UPRAVA_VIDEA;
  const fu = u.doFormulare(ZAPPKY.UPRAVA_VIDEA, {}, true);
  assert.equal(fu.postava.jmeno, "pocketcomfy_koncepty/p.png");
  assert.equal(fu.reference.jmeno, "pocketcomfy_koncepty/z.png");
  assert.deepEqual(fu.refs.map((r) => r.jmeno), ["pocketcomfy_koncepty/n.png"]);
  assert.deepEqual(fu.hlas, { id: "v1", nazev: "Hlas 1" });
  assert.equal(fu.scena.maskTarget, "head");
  assert.equal(fu.scena.motorPostavy, "H3");
  assert.equal(fu.scena.postavaDo, 9);
  const pu = u.naPole({}).scailScene;
  assert.deepEqual(
    [pu.postava, pu.zadaniReference, pu.hlasId, pu.hlasNazev, pu.maskTarget, pu.kohoVymenit, pu.postavaOd, pu.postavaDo, pu.refs],
    [null, null, "", "", "", "", 0, 0, [{ key: 1, image: null }]],
  );
  const postava = { jmeno: "p.png", nazev: "p.png", meta: null };
  const bezHlasu = u.doFormulare({ scailScene: { video: "v.mp4", rezim: "HLAS", popis: "", hlasId: "", postava: null, refs: [{ key: 1, image: null }] } }, { video: { jmeno: "v.mp4" }, scena: { rezim: "HLAS" }, hlas: { id: "h", nazev: "H" }, postava, refs: [postava] });
  assert.equal(bezHlasu.hlas, null, "prázdný hlas v konceptu místní hlas vyprázdní");
  assert.equal(bezHlasu.postava, null);
  assert.deepEqual(bezHlasu.refs, []);

  const d = ADAPTER_PODLE_KARTY.TALK;
  const fd = d.doFormulare(ZAPPKY.TALK, {});
  assert.deepEqual(fd.repliky[0].nahravka, { jmeno: "pocketcomfy_koncepty/d.wav", sekundy: 2.5, model: "higgs", text: "Dobrý den", hlas: "v1", podani: "klidně", pokus: 1 });
  assert.equal(fd.repliky[0].podani, "klidně");
  assert.equal(fd.repliky[1].nahravka.hlas, "vlastni", "vlastní zvuk repliky");
  assert.equal(fd.repliky[2].nahravka, null);
  const jina = d.doFormulare(ZAPPKY.TALK, { repliky: [{ key: 5, postava: 2, text: "Dobrý den", podani: "", model: "drama", nahravka: { jmeno: "stara.wav", pokus: 0 } }] });
  assert.equal(jina.repliky[0].nahravka.jmeno, "pocketcomfy_koncepty/d.wav", "jiná nahrávka z konceptu se převezme");
  assert.equal(jina.repliky[0].model, "drama", "model repliky zůstane místní");
  const bezNahravky = d.naPole({ repliky: [{ key: 1, postava: 2, text: "Ahoj", podani: "tiše", model: "higgs", nahravka: null }] }).talkScene.lines[0];
  assert.deepEqual(bezNahravky, { key: 1, speakerKey: 2, text: "Ahoj", podani: "tiše", audio: null, spokenText: "", spokenVoice: "", spokenPodani: "", audioSeconds: 0, pokus: 0 });
  const stary = d.doFormulare({ talkScene: { lines: [{ key: 1, speakerKey: 2, text: "Ahoj" }] } }, { repliky: [{ key: 1, postava: 2, text: "Ahoj", podani: "tiše", model: "higgs", nahravka: { jmeno: "a.wav" } }] });
  assert.deepEqual(stary.repliky[0], { key: 1, postava: 2, text: "Ahoj", podani: "tiše", model: "higgs", nahravka: { jmeno: "a.wav" } }, "starší koncept bez nových polí nic nemění");
});

test("rozšíření fotky: prázdné směry a procenta stran", () => {
  const i = ADAPTER_PODLE_KARTY.INPAINT;
  const f = { smery: ["DOLU"], procenta: { DOLU: 25 } };
  assert.deepEqual(i.doFormulare({ inpaintScene: { source: null, mask: null, smery: [] } }, f).smery, [], "prázdný seznam je záměrně žádný směr");
  assert.deepEqual(i.doFormulare({ inpaintScene: { source: null, mask: null } }, f).smery, ["DOLU"], "chybějící klíč směry nemění");
  assert.deepEqual(i.doFormulare({ inpaintScene: { source: null, mask: null, procenta: { VLEVO: 60, VPRAVO: "x" } } }, f).procenta, { DOLU: 25, VLEVO: 60 });
  assert.deepEqual(i.naPole(f).inpaintScene.procenta, { DOLU: 25 });
  assert.equal(i.naPole({ smery: [] }).inpaintScene.procenta, undefined);
});

test("prázdný výchozí formulář je prázdná karta", () => {
  for (const a of ADAPTERY) assert.ok(prazdne(a.naPole({})), a.karta);
});

const soubor = (jmeno) => ({ jmeno, nazev: jmeno, meta: null });

test("znovu s úpravou: soubory formuláře", () => {
  const f = {
    zadani: "les.png v mlze", fotky: ["a.png", "sada/b.jpg"], fotka: "c.webp", maska: "", tvar: "KVADR", pohledy: { zleva: "d.png" },
    video: soubor("e.mp4"), postavy: [{ key: 1, jmeno: "Postava", fotka: soubor("f.png"), popis: "g.png" }], klice: [{ soubor: null, pozice: 1 }, { soubor: soubor("h.png"), pozice: 2 }],
    predloha: "i.mp3", lory: [{ name: "x.safetensors" }], h3: { fotky: ["a.png"] },
  };
  assert.deepEqual(souboryFormulare(f).toSorted(), ["a.png", "c.webp", "d.png", "e.mp4", "f.png", "h.png", "i.mp3", "sada/b.jpg"]);
  assert.deepEqual(souboryFormulare({ zadani: "x", seed: 5 }), []);
});

test("znovu s úpravou: chybějící soubory se vynechají, zbytek zůstane", () => {
  const f = {
    zadani: "a.png", fotky: ["a.png", "b.png"], fotka: "a.png", pohledy: { zleva: "a.png", zprava: "b.png" }, video: soubor("a.png"),
    refs: [soubor("a.png"), soubor("b.png")], klice: [{ soubor: soubor("a.png"), pozice: 1 }], seed: 7,
  };
  assert.equal(bezSouboru(f, []), f);
  assert.deepEqual(bezSouboru(f, ["a.png"]), {
    zadani: "a.png", fotky: ["b.png"], fotka: "", pohledy: { zleva: "", zprava: "b.png" }, video: null,
    refs: [soubor("b.png")], klice: [{ soubor: null, pozice: 1 }], seed: 7,
  });
});

test("znovu s úpravou: ptát se jen na rozpracované jiné zadání", () => {
  const uloha = { zadani: "les v mlze", fotky: [soubor("a.png")], seedNahodny: false, seed: 7 };
  assert.equal(prepiseRozpracovane({}, uloha), false);
  assert.equal(prepiseRozpracovane({ zadani: "  ", fotky: [], seedNahodny: true }, uloha), false);
  assert.equal(prepiseRozpracovane({ zadani: "les v mlze ", fotky: [soubor("a.png")], seedNahodny: true, kroky: 9 }, uloha), false);
  assert.equal(prepiseRozpracovane({ zadani: "louka", fotky: [soubor("a.png")] }, uloha), true);
  assert.equal(prepiseRozpracovane({ zadani: "les v mlze", fotky: [] }, uloha), true);
  assert.equal(prepiseRozpracovane({ fotka: "b.png" }, { fotka: "a.png" }), true);
  assert.equal(prepiseRozpracovane({ repliky: [{ key: 1, text: "Ahoj" }] }, { repliky: [] }), true);
});

console.log(`testů: ${pocet}, prošlo: ${pocet}`);
