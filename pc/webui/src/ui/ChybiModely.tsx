import { useMutation, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router";
import { Download } from "lucide-react";
import { gb, stahnout, type KontrolaGrafu } from "../api/modely";
import { Tlacitko } from "./prvky";
import { t, tn } from "../i18n";

export function ChybiModely({ kontrola }: { kontrola: KontrolaGrafu }) {
  const klient = useQueryClient();
  const keStazeni = kontrola.chybi.filter((m) => m.stav === "chybi" || m.stav === "chyba");
  const souhlas = kontrola.chybi.some((m) => m.stav === "souhlas");
  const stahuje = kontrola.chybi.filter((m) => ["ceka", "bezi", "pauza", "overuje"].includes(m.stav));
  const gbKeStazeni = keStazeni.reduce((s, m) => s + (m.velikost ?? 0), 0);
  const stazeni = useMutation({
    mutationFn: () => stahnout({ modely: keStazeni.map((m) => m.soubor) }),
    onSuccess: () => void klient.invalidateQueries({ queryKey: ["modely"] }),
  });

  return (
    <div className="grid gap-3 rounded-xl border border-varovani/40 bg-varovani/5 px-4 py-3.5 text-sm">
      <div>
        <div className="font-semibold text-hi">
          {tn(kontrola.chybi.length, "Pro tuto kartu chybí model ({gb})", "Pro tuto kartu chybí modely ({gb})", "Pro tuto kartu chybí modely ({gb})", {
            gb: gb(kontrola.gb_chybi * 1e9),
          })}
        </div>
        <ul className="mt-1.5 grid gap-1 text-[13px] leading-relaxed text-mid">
          {kontrola.chybi.map((m) => (
            <li key={m.soubor} className="flex flex-wrap gap-x-2">
              <span className="break-all font-kod text-hi">{m.soubor}</span>
              <span className="text-low">{gb(m.velikost)}</span>
              <span className="text-low">
                {m.stav === "souhlas"
                  ? t("· čeká na souhlas s licencí")
                  : m.soukromy || m.stav === "soukromy"
                    ? t("· není ke stažení, dodej ho ručně do models/{slozka}", { slozka: m.slozka })
                    : ["ceka", "bezi", "pauza", "overuje"].includes(m.stav)
                      ? t("· už se stahuje")
                      : ""}
              </span>
            </li>
          ))}
        </ul>
      </div>
      <div className="flex flex-wrap items-center gap-3">
        {keStazeni.length && !stazeni.isSuccess ? (
          <Tlacitko mala onClick={() => stazeni.mutate()} disabled={stazeni.isPending}>
            <Download size={14} /> {t("Stáhnout ({gb})", { gb: gb(gbKeStazeni) })}
          </Tlacitko>
        ) : null}
        <Link to="/sprava-modelu" className="text-[13px] font-semibold text-akcent hover:text-hi">
          {souhlas ? t("Souhlasit s licencí na stránce Modely") : t("Otevřít Modely")}
        </Link>
      </div>
      {stazeni.isSuccess || stahuje.length ? (
        <p className="text-[13px] text-mid">{t("Stahuje se, průběh je na stránce Modely. Až bude hotovo, zkus to znovu.")}</p>
      ) : null}
      {stazeni.isError ? <p className="text-[13px] text-chyba">{(stazeni.error as Error).message}</p> : null}
    </div>
  );
}
