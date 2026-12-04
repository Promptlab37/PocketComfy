import { readFileSync, readdirSync, statSync } from "node:fs";
import { dirname, join, relative, sep } from "node:path";
import { fileURLToPath } from "node:url";

const KOREN = join(dirname(fileURLToPath(import.meta.url)), "..");
const SRC = join(KOREN, "src");
const SLOVNIK = join(SRC, "i18n", "en.ts");
const SLOVNIK_APPKY = join(SRC, "i18n", "slovnikAppky.gen.json");

const VYJIMKY = [];

const DIAKRITIKA = /[áčďéěíňóřšťúůýžÁČĎÉĚÍŇÓŘŠŤÚŮÝŽ]/;
const FUNKCE = new Set(["t", "tk", "tx", "tn"]);
const PRED_REGEXEM = new Set(["(", ",", "=", ":", "[", "!", "&", "|", "?", "{", ";", "+", "-", "*", "%", "~", "^"]);
const SLOVA_PRED_REGEXEM = /(?:^|[^\w$])(?:return|typeof|case|void|delete|in|of)$/;

function soubory(slozka) {
  const vysledek = [];
  for (const jmeno of readdirSync(slozka)) {
    const cesta = join(slozka, jmeno);
    if (statSync(cesta).isDirectory()) vysledek.push(...soubory(cesta));
    else if (/\.tsx?$/.test(jmeno)) vysledek.push(cesta);
  }
  return vysledek;
}

function rozeber(zdroj) {
  const retezce = [];
  const kod = [];
  let radek = 1;
  let radekKodu = "";
  let predchozi = "";
  let konecKodu = "";
  const zasobnik = [];

  const pridejKod = (znak) => {
    if (znak === "\n") {
      kod.push({ radek, text: radekKodu });
      radekKodu = "";
      radek++;
      konecKodu += " ";
      return;
    }
    radekKodu += znak;
    konecKodu = (konecKodu + znak).slice(-80);
    if (!/\s/.test(znak)) predchozi = znak;
  };
  const preskoc = (text) => {
    for (const z of text) if (z === "\n") pridejKod("\n");
  };

  const prectiRetezec = (i, uvozovka) => {
    let j = i + 1;
    let hodnota = "";
    while (j < zdroj.length && zdroj[j] !== uvozovka) {
      if (zdroj[j] === "\\") {
        const dalsi = zdroj[j + 1];
        hodnota += dalsi === "n" ? "\n" : dalsi === "t" ? "\t" : dalsi;
        j += 2;
      } else {
        hodnota += zdroj[j];
        j++;
      }
    }
    return { hodnota, konec: j + 1 };
  };

  const zaznamenej = (hodnota, sablona) => {
    const vrch = zasobnik[zasobnik.length - 1];
    const veVolani = zasobnik.findLast((z) => z.fn && z.znak === "(");
    retezce.push({
      hodnota,
      radek,
      sablona,
      fn: vrch?.znak === "(" ? vrch.fn : null,
      arg: vrch?.arg ?? 0,
      celyArgument: predchozi === "(" || predchozi === ",",
      konzole: zasobnik.some((z) => z.fn?.startsWith("console.")),
      vnejsiFn: veVolani?.fn ?? null,
    });
  };

  const projdi = (od, doIndexu) => {
    let i = od;
    while (i < doIndexu) {
      const z = zdroj[i];
      const dalsi = zdroj[i + 1];
      if (z === "/" && dalsi === "/") {
        const konec = zdroj.indexOf("\n", i);
        i = konec === -1 ? doIndexu : konec;
        continue;
      }
      if (z === "/" && dalsi === "*") {
        const konec = zdroj.indexOf("*/", i + 2);
        const k = konec === -1 ? doIndexu : konec + 2;
        preskoc(zdroj.slice(i, k));
        i = k;
        continue;
      }
      if (z === "/" && (PRED_REGEXEM.has(predchozi) || predchozi === "" || SLOVA_PRED_REGEXEM.test(konecKodu.trimEnd()))) {
        let j = i + 1;
        let veTride = false;
        while (j < doIndexu && (zdroj[j] !== "/" || veTride) && zdroj[j] !== "\n") {
          if (zdroj[j] === "\\") j++;
          else if (zdroj[j] === "[") veTride = true;
          else if (zdroj[j] === "]") veTride = false;
          j++;
        }
        j++;
        while (j < doIndexu && /[a-z]/i.test(zdroj[j])) j++;
        pridejKod("0");
        i = j;
        continue;
      }
      if (z === '"' || z === "'") {
        const { hodnota, konec } = prectiRetezec(i, z);
        zaznamenej(hodnota, false);
        pridejKod("0");
        i = konec;
        continue;
      }
      if (z === "`") {
        let j = i + 1;
        let text = "";
        const vyrazy = [];
        while (j < doIndexu && zdroj[j] !== "`") {
          if (zdroj[j] === "\\") {
            text += zdroj[j + 1];
            j += 2;
          } else if (zdroj[j] === "$" && zdroj[j + 1] === "{") {
            let hloubka = 1;
            let k = j + 2;
            while (k < doIndexu && hloubka > 0) {
              if (zdroj[k] === "{") hloubka++;
              else if (zdroj[k] === "}") hloubka--;
              else if (zdroj[k] === "`") {
                k++;
                while (k < doIndexu && zdroj[k] !== "`") k += zdroj[k] === "\\" ? 2 : 1;
              }
              k++;
            }
            vyrazy.push([j + 2, k - 1]);
            text += "\u0000";
            j = k;
          } else {
            text += zdroj[j];
            j++;
          }
        }
        zaznamenej(text, true);
        const ulozeny = predchozi;
        for (const [a, b] of vyrazy) {
          zasobnik.push({ znak: "$", fn: null, arg: 0 });
          predchozi = "{";
          projdi(a, b);
          zasobnik.pop();
        }
        predchozi = ulozeny;
        preskoc(text);
        pridejKod("0");
        i = j + 1;
        continue;
      }
      if (z === "(" || z === "[" || z === "{") {
        const jmeno = z === "(" ? (/([\w$.]+)\s*$/.exec(konecKodu)?.[1] ?? null) : null;
        zasobnik.push({ znak: z, fn: jmeno, arg: 0 });
      } else if (z === ")" || z === "]" || z === "}") {
        zasobnik.pop();
      } else if (z === "," && zasobnik.length) {
        zasobnik[zasobnik.length - 1].arg++;
      }
      pridejKod(z);
      i++;
    }
  };

  projdi(0, zdroj.length);
  kod.push({ radek, text: radekKodu });
  return { retezce, kod };
}

const slovnik = new Map();
{
  const { retezce } = rozeber(readFileSync(SLOVNIK, "utf8"));
  for (let i = 0; i + 1 < retezce.length; i += 2) slovnik.set(retezce[i].hodnota, retezce[i + 1].hodnota);
}
const slovnikAppky = new Map(Object.entries(JSON.parse(readFileSync(SLOVNIK_APPKY, "utf8"))));

const pouzite = new Map();
const nalezy = { a: [], b: [], c: [], d: [] };
const jeVyjimka = (soubor, text) => VYJIMKY.some((v) => v.soubor === soubor && text.includes(v.text));

for (const cesta of soubory(SRC)) {
  const soubor = relative(SRC, cesta).split(sep).join("/");
  if (soubor.startsWith("i18n/") || /\.gen\.ts$/.test(soubor)) continue;
  const { retezce, kod } = rozeber(readFileSync(cesta, "utf8"));
  for (const r of retezce) {
    const misto = `${soubor}:${r.radek}`;
    const jePreklad = FUNKCE.has(r.fn ?? "");
    if (jePreklad && !r.sablona) {
      const klic = r.fn === "tn" ? r.arg === 1 || r.arg === 3 : r.arg === 0;
      const tvarProDva = r.fn === "tn" && r.arg === 2;
      if ((klic || tvarProDva) && r.celyArgument) {
        if (klic && !pouzite.has(r.hodnota)) pouzite.set(r.hodnota, misto);
        continue;
      }
      if (klic || tvarProDva) {
        nalezy.d.push(`${misto}  ${r.fn}() má literál uvnitř výrazu — klíč musí být celý argument: ${JSON.stringify(r.hodnota)}`);
        continue;
      }
    }
    if (jePreklad && r.sablona && r.arg === 0) {
      nalezy.d.push(`${misto}  ${r.fn}() se šablonou \`…\` — klíč musí být obyčejný řetězec (proměnné přes {jmeno})`);
      continue;
    }
    if (!DIAKRITIKA.test(r.hodnota) || r.konzole || jeVyjimka(soubor, r.hodnota)) continue;
    nalezy.c.push(`${misto}  ${JSON.stringify(r.hodnota.replaceAll("\u0000", "${…}"))}`);
  }
  for (const k of kod) {
    if (DIAKRITIKA.test(k.text) && !jeVyjimka(soubor, k.text)) nalezy.c.push(`${soubor}:${k.radek}  text v JSX: ${k.text.trim()}`);
  }
}

const symboly = (text) => [...text.matchAll(/\{(\w+)\}/g)].map((m) => m[1]).toSorted().join(",");
for (const [klic, misto] of pouzite) {
  const preklad = slovnik.get(klic) ?? slovnikAppky.get(klic);
  if (preklad === undefined) nalezy.a.push(`${misto}  ${JSON.stringify(klic)}`);
  else if (symboly(klic) !== symboly(preklad)) {
    nalezy.d.push(`${misto}  jiné zástupné symboly: ${JSON.stringify(klic)} → ${JSON.stringify(preklad)}`);
  }
}
for (const klic of slovnik.keys()) if (!pouzite.has(klic)) nalezy.b.push(JSON.stringify(klic));

const NADPISY = {
  a: "(a) klíče bez anglického překladu",
  b: "(b) nepoužité položky slovníku",
  c: "(c) české texty mimo t()",
  d: "(d) chybné použití / zástupné symboly",
};
let celkem = 0;
for (const [druh, seznam] of Object.entries(nalezy)) {
  celkem += seznam.length;
  console.log(`${NADPISY[druh]}: ${seznam.length}`);
  for (const radek of seznam) console.log(`    ${radek}`);
}
console.log(`\nKlíčů ve zdrojácích: ${pouzite.size}, položek slovníku: ${slovnik.size}, výjimek: ${VYJIMKY.length}.`);
if (celkem) {
  console.log(`Nálezů celkem: ${celkem}.`);
  process.exit(1);
}
console.log("Překlady jsou úplné.");
