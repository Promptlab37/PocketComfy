import assert from "node:assert/strict";
import { casZmeny, cizi, kOdeslani, platneId, prevezmi, rozeber, sluc, teloZapisu } from "../src/karty/skryteSync.ts";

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

console.log(`testů: ${pocet}, prošlo: ${pocet}`);
