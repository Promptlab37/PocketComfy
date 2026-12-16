import { RefreshCw } from "lucide-react";
import { casKontroly, serazeneNalezy, textNalezu, urovenKontroly, useKontrola, useZmeritZnovu, type StavKontroly } from "../api/kontrola";
import { t, tn, useJazyk } from "../i18n";

const TECKA: Record<string, string> = { chyba: "bg-chyba", upozorneni: "bg-varovani", ok: "bg-ok", info: "bg-low" };

function stitek(s: StavKontroly | undefined): { text: string; barva: string } {
  if (!s || s.stav === "meri") return { text: t("Kontrola: měřím…"), barva: "bg-low" };
  if (s.stav === "chyba") return { text: t("Kontrola: nejde změřit"), barva: "bg-chyba" };
  if (s.stav === "neumi") return { text: "", barva: "" };
  const u = urovenKontroly(s.vysledek);
  if (u === "chyba") return { text: t("Kontrola: chyba"), barva: TECKA.chyba };
  if (u === "upozorneni") {
    const n = s.vysledek.souhrn?.upozorneni || s.vysledek.nalezy.filter((x) => x.uroven === "upozorneni").length;
    return { text: tn(n, "Kontrola: 1 upozornění", "Kontrola: {n} upozornění", "Kontrola: {n} upozornění"), barva: TECKA.upozorneni };
  }
  return { text: t("Kontrola: v pořádku"), barva: TECKA.ok };
}

export function KontrolaVidea({
  soubor,
  onSkok,
}: {
  soubor: string;
  onSkok?: (s: number) => void;
}) {
  useJazyk();
  const kontrola = useKontrola(soubor);
  const znovu = useZmeritZnovu(soubor);
  const s = kontrola.data;
  if (s?.stav === "neumi" || kontrola.isError) return null;
  const { text, barva } = stitek(znovu.isPending ? { stav: "meri" } : s);
  const meri = !s || s.stav === "meri" || znovu.isPending;
  return (
    <details className="text-xs">
      <summary className="cursor-pointer text-low hover:text-hi">
        <span className="inline-flex items-center gap-1.5">
          <span className={`inline-block h-2 w-2 rounded-full ${barva}`} aria-hidden />
          <span aria-live="polite">{text}</span>
        </span>
      </summary>
      <div className="mt-1.5 flex flex-col gap-1">
        {s?.stav === "chyba" ? <div className="text-mid">{s.chyba}</div> : null}
        {s?.stav === "hotovo" && !meri ? (
          <>
            {serazeneNalezy(s.vysledek).every((n) => n.uroven === "info" || n.uroven === "ok") ? (
              <div className="text-mid">{t("Nic podezřelého.")}</div>
            ) : null}
            <ul className="flex flex-col gap-1">
              {serazeneNalezy(s.vysledek).map((n, i) => (
                <li key={`${n.klic}-${i}`} className="flex items-start gap-2">
                  <span className={`mt-1 inline-block h-1.5 w-1.5 shrink-0 rounded-full ${TECKA[n.uroven] ?? "bg-low"}`} aria-hidden />
                  <span className="flex-1 leading-relaxed text-mid">{textNalezu(n)}</span>
                  {n.cas !== null && onSkok ? (
                    <button
                      type="button"
                      className="shrink-0 rounded-md px-1.5 py-0.5 font-semibold text-akcent hover:bg-plocha3"
                      onClick={() => onSkok(n.cas ?? 0)}
                      title={t("Klepnutím na čas video přeskočí na to místo.")}
                    >
                      {casKontroly(n.cas)}
                    </button>
                  ) : null}
                </li>
              ))}
            </ul>
          </>
        ) : null}
        <div className="text-low">{t("Video měří počítač na procesoru, generování to nebrzdí.")}</div>
        <div>
          <button
            type="button"
            disabled={meri}
            onClick={() => znovu.mutate()}
            className="inline-flex items-center gap-1.5 rounded-lg px-2 py-1.5 font-semibold text-mid transition-colors hover:bg-plocha3 hover:text-hi disabled:opacity-40"
          >
            <RefreshCw size={14} /> {t("Změřit znovu")}
          </button>
        </div>
      </div>
    </details>
  );
}

export function cestaKontroly(o: { filename: string; subfolder?: string; type?: string }): string {
  if (o.type && o.type !== "output") return "";
  return o.subfolder ? `${o.subfolder}/${o.filename}` : o.filename;
}
