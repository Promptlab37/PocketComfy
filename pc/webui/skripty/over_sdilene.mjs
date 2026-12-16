import assert from "node:assert/strict";
import { casZmeny, cizi, kOdeslani, MAX_VOLEB, platnaVolba, platneId, prevezmi, rozeber, sluc, teloZapisu } from "../src/karty/skryteSync.ts";
import { MAX_NAZEV, MAX_OBLIBENYCH, MAX_TEXT, navrhNazvu, novaPolozka, procisti, rozeberOblibena, slucOblibena, stejnaOblibena, vlozDoTextu } from "../src/stav/oblibenaSync.ts";

const NABIZENE = ["PROJEKT", "ALLINONE", "MUSIC", "CHAT"];
const mistni = (skryte, zmeneno = 0, ceka = false) => ({ skryte, zmeneno, ceka });
const server = (skryte, zmeneno) => ({ skryte, zmeneno });
let pocet = 0;
function test(nazev, f) {
  f();
  pocet++;
  console.log("OK  ", nazev);
}

test("stejný výběr nic nedělá", () => {
  assert.deepEqual(sluc(mistni(["MUSIC", "CHAT"], 5, true), server(["CHAT", "MUSIC"], 9), 100), { druh: "nic" });
  assert.deepEqual(sluc(mistni([]), server([], 0), 100), { druh: "nic" });
});

test("web nezapisuje nic, co na něm uživatel sám nezměnil", () => {
  assert.deepEqual(sluc(mistni([]), server([], 0), 100), { druh: "nic" });
  assert.deepEqual(sluc(mistni(["MUSIC"]), server([], 0), 100), { druh: "nic" });
  assert.deepEqual(sluc(mistni(["MUSIC"], 40, false), server([], 0), 100), { druh: "nic" });
  for (const m of [mistni([]), mistni(["MUSIC"], 999, false)]) {
    const krok = sluc(m, server(["CHAT", "PROJEKT"], 50), 1000);
    assert.deepEqual(krok, { druh: "prevzit", skryte: ["CHAT", "PROJEKT"], zmeneno: 50 });
  }
  for (const skryte of [[], ["MUSIC"], ["MUSIC", "CHAT"]])
    for (const zmeneno of [0, 40, 999])
      for (const s of [server([], 0), server([], 50), server(["CHAT"], 50), server(["MUSIC"], 2000)])
        assert.notEqual(sluc(mistni(skryte, zmeneno, false), s, 1000).druh, "zapsat");
});

test("prázdný server naplní web až po ručním přepnutí karty", () => {
  assert.deepEqual(sluc(mistni(["MUSIC"], 40, true), server([], 0), 100), { druh: "zapsat", skryte: ["MUSIC"], zmeneno: 40 });
  assert.deepEqual(teloZapisu(["MUSIC"], 40), { skryte_karty: ["MUSIC"], zmeneno: 40, zdroj: "uzivatel" });
});

test("novější místní změna se zapíše", () => {
  assert.deepEqual(sluc(mistni(["CHAT"], 50, true), server(["MUSIC"], 40), 100), { druh: "zapsat", skryte: ["CHAT"], zmeneno: 50 });
  assert.deepEqual(sluc(mistni([], 50, true), server(["MUSIC"], 40), 100), { druh: "zapsat", skryte: [], zmeneno: 50 });
});

test("novější stav serveru se převezme", () => {
  assert.deepEqual(sluc(mistni(["CHAT"], 50, true), server(["MUSIC"], 60), 100), { druh: "prevzit", skryte: ["MUSIC"], zmeneno: 60 });
  assert.deepEqual(sluc(mistni(["CHAT"], 50, true), server(["MUSIC"], 50), 100), { druh: "prevzit", skryte: ["MUSIC"], zmeneno: 50 });
  assert.deepEqual(sluc(mistni(["CHAT"], 50, false), server([], 10), 100), { druh: "prevzit", skryte: [], zmeneno: 10 });
});

test("čas změny je vždy novější než známý stav serveru", () => {
  assert.equal(casZmeny(1000, 400), 1000);
  assert.equal(casZmeny(1000, 1500), 1501);
});

test("převzetí: jen karty z nabídky a aspoň jedna zůstane", () => {
  assert.deepEqual(prevezmi(["CHAT", "MUSIC", "NOVA_KARTA_9"], NABIZENE), ["MUSIC", "CHAT"]);
  assert.deepEqual(prevezmi([...NABIZENE], NABIZENE), NABIZENE.slice(1));
  assert.deepEqual(prevezmi([], NABIZENE), []);
});

test("neznámá id se drží stranou a posílají zpět", () => {
  const zeServeru = ["MUSIC", "NOVA_KARTA_9", "spatne id"];
  assert.deepEqual(cizi(zeServeru, NABIZENE), ["NOVA_KARTA_9"]);
  assert.deepEqual(kOdeslani(prevezmi(zeServeru, NABIZENE), cizi(zeServeru, NABIZENE), NABIZENE), ["MUSIC", "NOVA_KARTA_9"]);
  assert.deepEqual(kOdeslani(["MUSIC", "NENI_V_NABIDCE"], [], NABIZENE), ["MUSIC"]);
});

test("tvar id a rozbor odpovědi serveru", () => {
  for (const id of NABIZENE) assert.ok(platneId(id));
  for (const id of ["", "music", "A B", "A-B", "../X", "A".repeat(65), 5, null]) assert.ok(!platneId(id), String(id));
  assert.deepEqual(rozeber({ skryte_karty: ["MUSIC", "x y", 5, "CHAT", "MUSIC"], zmeneno: 77, ulozeno: true }), { skryte: ["MUSIC", "CHAT"], zmeneno: 77 });
  assert.deepEqual(rozeber({ skryte_karty: [] }), { skryte: [], zmeneno: 0 });
  for (const cizi of [null, "<!doctype html>", [], { server: "jiny" }, { skryte_karty: "MUSIC" }]) assert.equal(rozeber(cizi), null);
});

const sVolbami = (skryte, volby, zmeneno) => ({ skryte, volby, zmeneno });

test("volby: starší server je nedostane a web si nechá své", () => {
  const m = { skryte: ["MUSIC"], volby: ["EDIT.FLUX3"], zmeneno: 80, ceka: true };
  assert.deepEqual(sluc(m, server([], 10), 100), { druh: "zapsat", skryte: ["MUSIC"], zmeneno: 80 });
  assert.deepEqual(sluc({ ...m, skryte: [] }, server([], 10), 100), { druh: "nic" });
  assert.deepEqual(teloZapisu(["MUSIC"], 80), { skryte_karty: ["MUSIC"], zmeneno: 80, zdroj: "uzivatel" });
  assert.deepEqual(sluc({ ...m, ceka: false }, server(["CHAT"], 90), 100), { druh: "prevzit", skryte: ["CHAT"], zmeneno: 90 });
});

test("volby: se serverem, který je umí, jdou stejnou cestou jako karty", () => {
  const m = { skryte: ["MUSIC"], volby: ["EDIT.FLUX3", "MUSIC.ACE_FLASH"], cekaVolby: true, zmeneno: 80, ceka: true };
  assert.deepEqual(sluc(m, sVolbami(["MUSIC"], [], 10), 100), { druh: "zapsat", skryte: ["MUSIC"], volby: ["EDIT.FLUX3", "MUSIC.ACE_FLASH"], zmeneno: 80 });
  assert.deepEqual(sluc({ ...m, skryte: ["CHAT"], cekaVolby: false }, sVolbami(["MUSIC"], ["EDIT.FLUX3"], 10), 100), { druh: "zapsat", skryte: ["CHAT"], zmeneno: 80 });
  assert.deepEqual(sluc(mistni(["CHAT"], 80, true), sVolbami(["MUSIC"], ["EDIT.FLUX3"], 10), 100), { druh: "zapsat", skryte: ["CHAT"], zmeneno: 80 });
  assert.deepEqual(teloZapisu(["MUSIC"], 80, ["EDIT.FLUX3"]), { skryte_karty: ["MUSIC"], skryte_volby: ["EDIT.FLUX3"], zmeneno: 80, zdroj: "uzivatel" });
  assert.deepEqual(sluc(m, sVolbami(["MUSIC"], ["MUSIC.ACE_FLASH", "EDIT.FLUX3"], 90), 100), { druh: "nic" });
  const krok = sluc({ ...m, ceka: false }, sVolbami(["MUSIC"], ["NOVA_KARTA_9.Volba_1"], 90), 100);
  assert.deepEqual(krok, { druh: "prevzit", skryte: ["MUSIC"], volby: ["NOVA_KARTA_9.Volba_1"], zmeneno: 90 });
  assert.deepEqual(sluc({ ...m, volby: [] }, sVolbami(["MUSIC"], ["EDIT.FLUX3"], 10), 100), { druh: "zapsat", skryte: ["MUSIC"], volby: [], zmeneno: 80 });
  assert.deepEqual(sluc({ ...m, ceka: false }, sVolbami([], [], 0), 100), { druh: "nic" });
});

test("volby: tvar klíče a rozbor odpovědi serveru", () => {
  for (const k of ["MUSIC.ACE_FLASH", "EDIT.FLUX3", "UPRAVA_VIDEA.POSTAVA_H3", "A1.b_2"]) assert.ok(platnaVolba(k), k);
  for (const k of ["", "MUSIC", "music.ACE", "MUSIC.", ".ACE", "MUSIC.A B", "MUSIC.A.B", "MUSIC.A-B", 5, null]) assert.ok(!platnaVolba(k), String(k));
  assert.deepEqual(rozeber({ skryte_karty: ["MUSIC"], skryte_volby: ["EDIT.FLUX3", "x y", 5, "EDIT.FLUX3"], zmeneno: 7 }), { skryte: ["MUSIC"], volby: ["EDIT.FLUX3"], zmeneno: 7 });
  assert.deepEqual(rozeber({ skryte_karty: [], skryte_volby: [] }), { skryte: [], volby: [], zmeneno: 0 });
  assert.equal("volby" in rozeber({ skryte_karty: [], skryte_volby: "EDIT.FLUX3" }), false);
  assert.equal(teloZapisu([], 1, Array.from({ length: MAX_VOLEB + 5 }, (_, i) => `A.b${i}`)).skryte_volby.length, MAX_VOLEB);
});

const a = { id: "a1", nazev: "Večerní světlo", text: "teplé večerní světlo" };
const b = { id: "b2", nazev: "Kamera", text: "pomalý nájezd kamery" };
const c = { id: "c3", nazev: "", text: "mlha nad loukou" };

test("oblíbená: rozbor odpovědi serveru", () => {
  for (const d of [null, "x", {}, { skryte_karty: [] }, { oblibena: "x" }]) assert.equal(rozeberOblibena(d), null);
  assert.deepEqual(rozeberOblibena({ oblibena: [] }), []);
  const spatne = [5, null, {}, { id: "x y", nazev: "", text: "t" }, { id: "x", nazev: "n".repeat(MAX_NAZEV + 1), text: "t" }, { id: "x", nazev: "", text: " " }, { id: "x", nazev: "", text: "t".repeat(MAX_TEXT + 1) }, { ...a, text: "jiný" }];
  assert.deepEqual(rozeberOblibena({ oblibena: [{ ...a, navic: 1 }, ...spatne, c] }), [a, c]);
  assert.equal(procisti(Array.from({ length: MAX_OBLIBENYCH + 5 }, (_, i) => ({ id: `k${i}`, nazev: "", text: "t" }))).length, MAX_OBLIBENYCH);
});

test("oblíbená: název a nová položka", () => {
  assert.equal(navrhNazvu("  teplé   večerní světlo, dlouhé stíny a mlha "), "teplé večerní světlo, dlouhé");
  assert.equal(navrhNazvu("x".repeat(200)).length, MAX_NAZEV);
  assert.deepEqual(novaPolozka("i1", "  Večer ", "  text  "), { id: "i1", nazev: "Večer", text: "text" });
  assert.deepEqual(novaPolozka("i1", " ", "jedna dvě tři čtyři pět"), { id: "i1", nazev: "jedna dvě tři čtyři", text: "jedna dvě tři čtyři pět" });
  assert.equal(novaPolozka("i1", "N", "   "), null);
  const dlouhe = novaPolozka("i1", "n".repeat(100), "t".repeat(5000));
  assert.equal(dlouhe.nazev.length, MAX_NAZEV);
  assert.equal(dlouhe.text.length, MAX_TEXT);
});

test("oblíbená: do seznamu serveru jdou jen místní změny", () => {
  assert.deepEqual(slucOblibena([a, b], [c], [], []), [a, b]);
  assert.deepEqual(slucOblibena([a, b], [c, a], ["c3"], []), [c, a, b]);
  assert.deepEqual(slucOblibena([a, b], [a, c], ["c3"], []), [a, c, b]);
  assert.deepEqual(slucOblibena([a, b, c], [b], [], ["a1"]), [b, c]);
  assert.deepEqual(slucOblibena([a], [b], ["b2"], ["a1"]), [b]);
  assert.deepEqual(slucOblibena([a, b], [b, a], ["b2"], []), [a, b]);
  assert.ok(stejnaOblibena([a, b], [{ ...a }, { ...b }]));
  assert.ok(!stejnaOblibena([a, b], [b, a]));
  assert.ok(!stejnaOblibena([a], [{ ...a, nazev: "Jinak" }]));
});

test("oblíbená: vložení na místo kurzoru", () => {
  assert.deepEqual(vlozDoTextu("", "mlha", 0, 0), { text: "mlha", kurzor: 4 });
  assert.deepEqual(vlozDoTextu("les", "mlha", 3, 3), { text: "les mlha", kurzor: 8 });
  assert.deepEqual(vlozDoTextu("les ", "mlha", 4, 4), { text: "les mlha", kurzor: 8 });
  assert.deepEqual(vlozDoTextu("les a pole", "mlha", 4, 4), { text: "les mlha a pole", kurzor: 9 });
  assert.deepEqual(vlozDoTextu("les a pole", "mlha", 4, 5), { text: "les mlha pole", kurzor: 8 });
  assert.deepEqual(vlozDoTextu("les", "mlha", 99, 99), { text: "les mlha", kurzor: 8 });
});

console.log(`testů: ${pocet}, prošlo: ${pocet}`);
