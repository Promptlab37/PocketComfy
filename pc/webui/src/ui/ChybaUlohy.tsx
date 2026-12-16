import { KOD_ULOHA_NEZNAMA, KOD_ULOHA_SELHALA } from "../stav/ulohy";
import { t, tk } from "../i18n";

export interface LidskaChyba {
  veta: string;
  rada: string | null;
  podrobnosti: string | null;
}

const VZORY: { vzor: RegExp; veta: string; rada: string }[] = [
  {
    vzor: /out of memory|OutOfMemory|CUDA error: out of memory|not enough memory|Allocation on device|failed to allocate/i,
    veta: tk("Grafické kartě došla paměť."),
    rada: tk("Zkus menší rozlišení nebo kratší video, zavři hry a jiné programy, které grafiku používají, a pusť to znovu."),
  },
  {
    vzor: /not in list|Value not in list|No such file or directory|FileNotFoundError|does not exist|cannot find .*\.(safetensors|gguf|ckpt|pt|pth|bin)/i,
    veta: tk("Chybí soubor modelu."),
    rada: tk("Otevři stránku Modely a stáhni, co téhle kartě chybí. U LoRA zkontroluj název souboru."),
  },
  {
    vzor: /node type .* (not found|does not exist)|Cannot execute because node|missing_node_type|class_type .* not found/i,
    veta: tk("Na serveru chybí rozšíření, které tahle karta potřebuje."),
    rada: tk("Aktualizuj instalaci PocketComfy na počítači (instalátor doplní chybějící rozšíření) a restartuj ComfyUI."),
  },
  {
    vzor: /ComfyUI neodpov|ComfyUI is not responding|služba na .* neodpovídá|Failed to fetch|NetworkError|ECONNREFUSED|Connection refused|Cannot connect to host/i,
    veta: tk("ComfyUI neodpovídá."),
    rada: tk("Nejspíš neběží nebo se teprve spouští. V Nastavení ho spusť a zkus to za chvíli znovu."),
  },
  {
    vzor: /interrupt|přerušen|cancelled|canceled/i,
    veta: tk("Generování bylo přerušeno."),
    rada: tk("Někdo úlohu zastavil (ty, nebo jiné zařízení). Pusť ji znovu tlačítkem Znovu."),
  },
  {
    vzor: /prompt_outputs_failed_validation|Required input is missing|failed validation|Value smaller than min|Value bigger than max|Return type mismatch|Exception when validating|invalid prompt|Prompt has no outputs/i,
    veta: tk("Počítač zadání nepřijal."),
    rada: tk("Některá hodnota v kartě chybí nebo je mimo povolený rozsah. Zkontroluj nastavení karty. Opakování nepomůže."),
  },
  {
    vzor: /timed out|timeout|Connection reset|Broken pipe|Bad Gateway|Service Unavailable|HTTP 50[234]/i,
    veta: tk("Spojení s počítačem se přerušilo."),
    rada: tk("Počítač chvíli neodpovídal. Zkontroluj, že běží, a zkus to znovu."),
  },
];

const CHYBI_UZEL = /node .*does not exist|missing_node_type|node type/i;
const CHYBA_UZLU = /^(Chyba v uzlu|Error in node) /i;

export function lidskaChyba(text: string): LidskaChyba {
  const cisty = text.trim();
  if (cisty === KOD_ULOHA_NEZNAMA) {
    return { veta: t("Server o téhle úloze neví."), rada: t("ComfyUI se nejspíš mezitím restartovalo. Pusť úlohu znovu."), podrobnosti: null };
  }
  if (cisty === KOD_ULOHA_SELHALA) return { veta: t("Úloha skončila chybou."), rada: null, podrobnosti: null };
  const poradi = CHYBI_UZEL.test(cisty) ? [VZORY[2], ...VZORY] : VZORY;
  for (const v of poradi) {
    if (v.vzor.test(cisty)) return { veta: t(v.veta), rada: t(v.rada), podrobnosti: cisty };
  }
  if (CHYBA_UZLU.test(cisty) || /Traceback|Error:|Exception/.test(cisty)) {
    return { veta: t("Generování skončilo chybou."), rada: t("Zkus to znovu. Když se chyba opakuje, podívej se do podrobností."), podrobnosti: cisty };
  }
  return { veta: cisty, rada: null, podrobnosti: null };
}

export function ChybaUlohy({ text, mala = false }: { text: string | null | undefined; mala?: boolean }) {
  if (!text) return null;
  const ch = lidskaChyba(text);
  return (
    <div role="alert" className={`grid gap-1 rounded-xl border border-chyba/40 bg-chyba/10 text-hi ${mala ? "px-2.5 py-2 text-xs" : "px-4 py-3 text-sm"}`}>
      <div className="font-semibold">{ch.veta}</div>
      {ch.rada ? <div className="leading-relaxed text-mid">{ch.rada}</div> : null}
      {ch.podrobnosti ? (
        <details className="text-xs">
          <summary className="cursor-pointer text-low hover:text-hi">{t("Podrobnosti")}</summary>
          <pre className="mt-1.5 max-h-40 overflow-auto font-kod text-xs leading-relaxed whitespace-pre-wrap break-words text-mid">{ch.podrobnosti}</pre>
        </details>
      ) : null}
    </div>
  );
}
