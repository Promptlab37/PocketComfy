import { existsSync, readFileSync, readdirSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const WEB = join(dirname(fileURLToPath(import.meta.url)), "..");
const REPO = join(WEB, "..", "..");
const KONTROLA = process.argv.includes("--kontrola");
const THEME = join(REPO, "app/src/main/java/cz/promptlab/h3video/ui/theme/Theme.kt");
const DATA = join(REPO, "core/src/main/kotlin/cz/promptlab/h3video/data");

if (!existsSync(THEME) || !existsSync(join(DATA, "Modes.kt"))) {
  console.error("Zdrojáky appky nejsou vedle webu (pc/webui musí ležet v repu appky). Nic se nemění.");
  process.exit(KONTROLA ? 0 : 1);
}

function tokeny(zdroj) {
  const out = [];
  let i = 0;
  while (i < zdroj.length) {
    const z = zdroj[i];
    if (z === "/" && zdroj[i + 1] === "/") {
      while (i < zdroj.length && zdroj[i] !== "\n") i++;
    } else if (z === "/" && zdroj[i + 1] === "*") {
      const konec = zdroj.indexOf("*/", i + 2);
      i = konec < 0 ? zdroj.length : konec + 2;
    } else if (z === '"' && zdroj.startsWith('"""', i)) {
      const konec = zdroj.indexOf('"""', i + 3);
      out.push({ s: zdroj.slice(i + 3, konec) });
      i = konec + 3;
    } else if (z === '"') {
      let j = i + 1;
      let s = "";
      while (zdroj[j] !== '"') {
        if (zdroj[j] === "\\") {
          const d = zdroj[j + 1];
          if (d === "u") {
            s += String.fromCharCode(parseInt(zdroj.slice(j + 2, j + 6), 16));
            j += 6;
            continue;
          }
          s += d === "n" ? "\n" : d === "t" ? "\t" : d === "r" ? "\r" : d;
          j += 2;
        } else {
          s += zdroj[j];
          j++;
        }
      }
      out.push({ s });
      i = j + 1;
    } else if (/[0-9]/.test(z)) {
      let j = i;
      while (j < zdroj.length && /[\w.]/.test(zdroj[j])) j++;
      out.push(zdroj.slice(i, j));
      i = j;
    } else if (/[A-Za-z_]/.test(z)) {
      let j = i;
      while (j < zdroj.length && /[\w.]/.test(zdroj[j])) j++;
      out.push(zdroj.slice(i, j));
      i = j;
    } else if (/\s/.test(z)) {
      i++;
    } else {
      out.push(z);
      i++;
    }
  }
  return out;
}

function retezec(tk, i) {
  if (typeof tk[i] !== "object") return null;
  let s = tk[i].s;
  i++;
  while (tk[i] === "+" && typeof tk[i + 1] === "object") {
    s += tk[i + 1].s;
    i += 2;
  }
  return [s, i];
}

function slovnik() {
  const vysledek = {};
  const soubory = readdirSync(DATA).filter((f) => /^Slovnik[A-Z]?\.kt$/.test(f)).sort();
  for (const f of soubory) {
    const tk = tokeny(readFileSync(join(DATA, f), "utf8"));
    for (let i = 0; i < tk.length; i++) {
      const cs = retezec(tk, i);
      if (!cs || tk[cs[1]] !== "to") continue;
      const en = retezec(tk, cs[1] + 1);
      if (!en) continue;
      vysledek[cs[0]] = en[0];
      i = en[1] - 1;
    }
  }
  return vysledek;
}

function karty() {
  const zdroj = readFileSync(join(DATA, "Modes.kt"), "utf8");
  const tk = tokeny(zdroj);
  const mody = [];
  let i = tk.indexOf("Mode", tk.findIndex((x, k) => x === "class" && tk[k + 1] === "Mode"));
  i = tk.indexOf("{", i) + 1;
  while (i < tk.length && tk[i] !== ";") {
    if (/^[A-Z][A-Z0-9_]*$/.test(tk[i]) && tk[i + 1] === "(") {
      const id = tk[i];
      const pole = {};
      let j = i + 2;
      while (tk[j] !== ")") {
        if (/^\w+Cs$/.test(tk[j]) && tk[j + 1] === "=") {
          const r = retezec(tk, j + 2);
          pole[tk[j]] = r[0];
          j = r[1];
        } else j++;
      }
      mody.push({ id, title: pole.titleCs, short: pole.shortCs, detail: pole.detailCs });
      i = j + 1;
    } else i++;
  }
  const popisky = {};
  for (let n = tk.indexOf("Mode.volba"); n < tk.length && tk[n] !== "else"; n++) {
    if (typeof tk[n] === "string" && tk[n].startsWith("Mode.") && tk[n + 1] === "-" && tk[n + 5]?.s) popisky[tk[n].slice(5)] = tk[n + 5].s;
  }
  const nastroje = {};
  let q = tk.findIndex((x, n) => x === "class" && tk[n + 1] === "Nastroj");
  q = tk.indexOf("{", q) + 1;
  for (; q < tk.length && tk[q] !== ";"; q++) {
    if (!/^[A-Z][A-Z0-9_]*$/.test(tk[q]) || tk[q + 1] !== "(") continue;
    const id = tk[q];
    const seznam = [];
    let j = q + 3;
    for (; tk[j] !== ")"; j++) if (typeof tk[j] === "string" && tk[j].startsWith("Mode.")) seznam.push(tk[j].slice(5));
    nastroje[id] = { id, title: tk[q + 2].s, karty: seznam, volby: seznam.map((m) => popisky[m] ?? mody.find((x) => x.id === m).title) };
    q = j + 1;
  }
  const skupiny = [];
  let k = tk.findIndex((x, n) => x === "class" && tk[n + 1] === "Skupina");
  k = tk.indexOf("{", k) + 1;
  while (k < tk.length && tk[k] !== ";") {
    if (/^[A-Z][A-Z0-9_]*$/.test(tk[k]) && tk[k + 1] === "(") {
      const id = tk[k];
      const [title, dal] = retezec(tk, k + 2);
      let j = dal;
      const seznam = [];
      let hloubka = 0;
      for (; j < tk.length; j++) {
        if (tk[j] === "(") hloubka++;
        if (tk[j] === ")") {
          if (hloubka === 0) break;
          hloubka--;
        }
        if (typeof tk[j] === "string" && tk[j].startsWith("Nastroj.")) seznam.push(nastroje[tk[j].slice(8)]);
      }
      skupiny.push({ id, title, karty: seznam.flatMap((n) => n.karty), nastroje: seznam });
      k = j + 1;
    } else k++;
  }
  if (mody.length < 20 || skupiny.length < 5) throw new Error(`Modes.kt se nepodařilo přečíst (${mody.length} karet, ${skupiny.length} skupin)`);
  return { mody, skupiny };
}

const barva = (hex) => {
  const n = BigInt(hex);
  const a = Number((n >> 24n) & 255n);
  const r = Number((n >> 16n) & 255n);
  const g = Number((n >> 8n) & 255n);
  const b = Number(n & 255n);
  const h = (x) => x.toString(16).padStart(2, "0");
  return a === 255 ? `#${h(r)}${h(g)}${h(b)}` : `rgb(${r} ${g} ${b} / ${(a / 255).toFixed(3).replace(/0+$/, "")})`;
};

function motivy() {
  const tk = tokeny(readFileSync(THEME, "utf8"));
  const start = tk.findIndex((x, n) => x === "class" && tk[n + 1] === "Motiv");
  let i = tk.indexOf("{", start) + 1;
  const out = [];
  const hodnota = (j) => {
    const x = tk[j];
    if (x === "Color" && tk[j + 1] === "(") return [barva(tk[j + 2]), j + 4];
    if (x === "Color.White") return ["#ffffff", j + 1];
    if (x === "Color.Black") return ["#000000", j + 1];
    if (x === "Color.Transparent") return ["transparent", j + 1];
    if (x === "true" || x === "false") return [x === "true", j + 1];
    if (x === "listOf" || x === "Triple") {
      const seznam = [];
      let k = j + 2;
      while (tk[k] !== ")") {
        if (tk[k] === ",") {
          k++;
          continue;
        }
        const [v, d] = hodnota(k);
        seznam.push(v);
        k = d;
      }
      return [seznam, k + 1];
    }
    let k = j;
    let text = "";
    while (tk[k] !== "," && tk[k] !== ")") {
      text += tk[k];
      k++;
    }
    return [parseFloat(text.replace(/f$/, "")), k];
  };
  while (tk[i] !== ";") {
    if (/^[A-Z][A-Z0-9_]*$/.test(tk[i]) && tk[i + 1] === "(") {
      const id = tk[i];
      const m = { id, nazev: tk[i + 2].s };
      let j = i + 3;
      while (tk[j] !== ")") {
        if (typeof tk[j] === "string" && /^\w+$/.test(tk[j]) && tk[j + 1] === "=") {
          const [v, d] = hodnota(j + 2);
          m[tk[j]] = v;
          j = d;
        } else j++;
      }
      out.push(m);
      i = j + 1;
    } else i++;
  }
  const vychozi = /VYCHOZI\s*=\s*(\w+)/.exec(readFileSync(THEME, "utf8"))?.[1];
  for (const m of out) {
    m.zare = (m.zare ?? []).map(([x, y, b]) => ({ x, y, barva: b }));
    m.popiskyMono ??= false;
    m.popisekBarva ??= m.textHi;
    m.pismaPromptLab ??= true;
  }
  if (out.length !== 7) throw new Error(`Theme.kt: čekal jsem 7 motivů, je jich ${out.length}`);
  return { motivy: out, vychozi };
}

const rgb = (hex) => {
  const n = parseInt(hex.slice(1), 16);
  return [n >> 16, (n >> 8) & 255, n & 255];
};
const lin = (c) => {
  c /= 255;
  return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
};
const jas = ([r, g, b]) => 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b);
const kontrast = (a, b) => {
  const x = jas(a);
  const y = jas(b);
  return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
};

function clona(m) {
  const pismo = rgb(m.naAkcentu);
  const stopy = m.cta.map(rgb);
  const vzorky = [];
  for (let s = 0; s < stopy.length - 1 || s === 0; s++) {
    const a = stopy[s];
    const b = stopy[Math.min(s + 1, stopy.length - 1)];
    for (let t = 0; t <= 1.0001; t += 0.05) vzorky.push(a.map((v, k) => v + (b[k] - v) * t));
  }
  const tmava = jas(pismo) > 0.5;
  for (let alfa = 0; alfa <= 0.8; alfa += 0.01) {
    const ok = vzorky.every((v) => kontrast(pismo, v.map((c) => (tmava ? c * (1 - alfa) : c + (255 - c) * alfa))) >= 4.5);
    if (ok) return { alfa: Math.round(alfa * 100) / 100, tmava };
  }
  return { alfa: 0.8, tmava };
}

const hlavicka = "// VYGENEROVÁNO skriptem skripty/z_appky.mjs z kódu mobilní appky — needitovat ručně, změnit v appce a přegenerovat.\n";

function souborMotivu({ motivy: m, vychozi }) {
  const ts =
    hlavicka +
    `export interface MotivAppky {\n  id: string;\n  nazev: string;\n  bg: string;\n  surface1: string;\n  surface2: string;\n  outline: string;\n  primary: string;\n  accent: string;\n  textHi: string;\n  textMid: string;\n  textLow: string;\n  cta: string[];\n  naAkcentu: string;\n  zare: { x: number; y: number; barva: string }[];\n  popiskyMono: boolean;\n  popisekBarva: string;\n  pismaPromptLab: boolean;\n}\n\n` +
    `export const MOTIVY: MotivAppky[] = ${JSON.stringify(
      m.map(({ id, nazev, bg, surface1, surface2, outline, primary, accent, textHi, textMid, textLow, cta, naAkcentu, zare, popiskyMono, popisekBarva, pismaPromptLab }) => ({
        id, nazev, bg, surface1, surface2, outline, primary, accent, textHi, textMid, textLow, cta, naAkcentu, zare, popiskyMono, popisekBarva, pismaPromptLab,
      })),
      null,
      2,
    )};\n\nexport const VYCHOZI_MOTIV = ${JSON.stringify(vychozi)};\n`;

  const css = [
    "/* VYGENEROVÁNO skriptem skripty/z_appky.mjs z app/…/ui/theme/Theme.kt — needitovat ručně. */",
    "/* Každý vzhled appky = jedna sada proměnných na <html data-vzhled=\"…\">; výchozí platí i bez atributu. */",
  ];
  for (const x of m) {
    const c = clona(x);
    const sel = x.id === vychozi ? `:root,\n:root[data-vzhled="${x.id}"]` : `:root[data-vzhled="${x.id}"]`;
    const zare = x.zare.length
      ? x.zare.map((z) => `radial-gradient(110vw circle at ${Math.round(z.x * 1000) / 10}% ${Math.round(z.y * 1000) / 10}%, ${z.barva}, transparent)`).join(", ")
      : "none";
    const cta = x.cta.length > 1 ? `linear-gradient(to bottom right, ${x.cta.join(", ")})` : `linear-gradient(${x.cta[0]}, ${x.cta[0]})`;
    css.push(
      `${sel} {`,
      `  --barva-pozadi: ${x.bg};`,
      `  --barva-plocha1: ${x.surface1};`,
      `  --barva-plocha2: ${x.surface2};`,
      `  --barva-obrys: ${x.outline};`,
      `  --barva-primarni: ${x.primary};`,
      `  --barva-akcent: ${x.accent};`,
      `  --barva-text-hi: ${x.textHi};`,
      `  --barva-text-mid: ${x.textMid};`,
      `  --barva-text-low: ${x.textLow};`,
      `  --barva-na-akcentu: ${x.naAkcentu};`,
      `  --barva-popisek: ${x.popisekBarva};`,
      `  --prechod-cta: ${cta};`,
      `  /* Kontrast písma na přechodu ≥ 4,5 : 1 (nejslabší clona, ${c.alfa ? `alfa ${c.alfa}` : "není potřeba"}). */`,
      `  --cta-clona: ${c.alfa ? `linear-gradient(rgb(${c.tmava ? "0 0 0" : "255 255 255"} / ${c.alfa}), rgb(${c.tmava ? "0 0 0" : "255 255 255"} / ${c.alfa}))` : "linear-gradient(transparent, transparent)"};`,
      `  --zare: ${zare};`,
      `  --pismo-nadpis: ${x.pismaPromptLab ? '"Unbounded", "Manrope", sans-serif' : "system-ui, sans-serif"};`,
      `  --pismo-text: ${x.pismaPromptLab ? '"Manrope", system-ui, sans-serif' : "system-ui, sans-serif"};`,
      `  --nadpis-sekce-pismo: ${x.popiskyMono ? '"JetBrains Mono", ui-monospace, monospace' : "var(--pismo-text)"};`,
      `  --nadpis-sekce-velikost: ${x.popiskyMono ? "12px" : "13.5px"};`,
      `  --nadpis-sekce-tloustka: ${x.popiskyMono ? 500 : 600};`,
      `  --nadpis-sekce-rozestup: ${x.popiskyMono ? "0.16em" : "0.01em"};`,
      `  --nadpis-sekce-verzalky: ${x.popiskyMono ? "uppercase" : "none"};`,
      `}`,
    );
  }
  return { ts, css: css.join("\n") + "\n" };
}

function souborKaret({ mody, skupiny }) {
  return (
    hlavicka +
    `/** Karty appky (enum Mode) s českými názvy; překlad dělá t() ze slovníku appky. */\n` +
    `export const MODY = ${JSON.stringify(mody, null, 2)} as const;\n\n` +
    `export type IdKarty = (typeof MODY)[number]["id"];\n\n` +
    `/** Skupiny v nabídce v pořadí appky (enum Skupina). Karty mimo skupiny se nenabízejí. */\n` +
    `export const SKUPINY: { id: string; title: string; karty: IdKarty[]; nastroje: { id: string; title: string; karty: IdKarty[]; volby: string[] }[] }[] = ${JSON.stringify(skupiny, null, 2)};\n`
  );
}

const vystupy = [];
const mot = motivy();
const { ts, css } = souborMotivu(mot);
vystupy.push([join(WEB, "src/vzhled/motivy.gen.ts"), ts]);
vystupy.push([join(WEB, "src/vzhled/motivy.gen.css"), css]);
vystupy.push([join(WEB, "src/karty/kartyAppky.gen.ts"), souborKaret(karty())]);
const sl = slovnik();
vystupy.push([join(WEB, "src/i18n/slovnikAppky.gen.json"), JSON.stringify(sl, null, 0) + "\n"]);

let rozdil = 0;
for (const [cesta, obsah] of vystupy) {
  const stary = existsSync(cesta) ? readFileSync(cesta, "utf8") : null;
  if (stary === obsah) continue;
  rozdil++;
  if (KONTROLA) console.error(`ZASTARALÉ: ${cesta} (spusť npm run z-appky)`);
  else writeFileSync(cesta, obsah, { encoding: "utf8" });
}
console.log(`motivů ${mot.motivy.length} (výchozí ${mot.vychozi}), položek slovníku ${Object.keys(sl).length}${KONTROLA ? "" : `, zapsáno ${rozdil} souborů`}`);
for (const m of mot.motivy) {
  const c = clona(m);
  if (c.alfa) console.log(`  ${m.id}: clona hlavního tlačítka ${c.alfa}`);
}
if (KONTROLA && rozdil) process.exit(1);
