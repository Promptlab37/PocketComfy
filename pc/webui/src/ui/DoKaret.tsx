import { useState } from "react";
import { useNavigate } from "react-router";
import { Maximize2, Wand2 } from "lucide-react";
import type { ObrazekVystupu } from "../api/jadro";
import { doKarty } from "../api/odeslatKarty";
import { CESTA_DRUHU } from "../stav/ulohy";
import { t, tk } from "../i18n";

const KARTY = [
  { kam: "uprava", nazev: tk("Upravit"), ikona: Wand2 },
  { kam: "zvetsit", nazev: tk("Zvětšit"), ikona: Maximize2 },
] as const;

export function DoKaret({ soubor }: { soubor: ObrazekVystupu }) {
  const navigace = useNavigate();
  const [prace, setPrace] = useState<string | null>(null);
  const [chyba, setChyba] = useState<string | null>(null);

  const posli = async (kam: "uprava" | "zvetsit") => {
    setPrace(kam);
    setChyba(null);
    try {
      await doKarty(soubor, kam);
      navigace(CESTA_DRUHU[kam]);
    } catch (e) {
      setChyba((e as Error).message);
      setPrace(null);
    }
  };

  return (
    <>
      {chyba ? (
        <span role="alert" className="max-w-[14rem] text-xs text-chyba">
          {chyba}
        </span>
      ) : null}
      {KARTY.map((k) => (
        <button
          key={k.kam}
          type="button"
          onClick={() => void posli(k.kam)}
          disabled={!!prace}
          className="hidden items-center gap-1.5 rounded-full border border-obrys px-4 py-2 text-sm font-bold text-hi hover:border-primarni/60 disabled:opacity-50 sm:inline-flex"
        >
          <k.ikona size={16} />
          {prace === k.kam ? t("Nahrávám…") : t(k.nazev)}
        </button>
      ))}
    </>
  );
}
