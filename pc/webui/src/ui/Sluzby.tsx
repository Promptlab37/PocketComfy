import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { ChevronRight, Loader2, Play, RefreshCw, RotateCcw, Square } from "lucide-react";
import { akceSluzby, ChybaSluzeb, nactiLogSluzby, nactiStavServeru, type AkceSluzby, type StavPodprocesu, type StavServeru } from "../api/server";
import { Tlacitko } from "./prvky";
import { t, tk } from "../i18n";

const SLUZBY: Record<string, { nazev: string; popis: string }> = {
  comfyui: { nazev: "ComfyUI", popis: tk("Generuje obrázky a videa.") },
  core: { nazev: tk("Příprava úloh"), popis: tk("Nutná pro všechny karty: z tvého zadání sestaví úlohu pro ComfyUI.") },
  higgs: { nazev: tk("Hlasy (Higgs)"), popis: tk("Namlouvá dialogy. Spouští se sám, až je potřeba.") },
};

const TEXT_BEZI = tk("běží");
const TEXT_STARTUJE = tk("spouští se…");
const TEXT_VYPNUTO = tk("vypnuto");
const TEXT_NEDOSTUPNE = tk("neběží");
const TEXT_FRONTA_BEZI = tk("ComfyUI právě něco generuje. Zastavením se rozdělaná práce ztratí.");

function stavSlovy(p: StavPodprocesu): { text: string; barva: string } {
  if (p.zije) return { text: TEXT_BEZI, barva: "bg-ok" };
  if (p.bezi) return { text: TEXT_STARTUJE, barva: "bg-primarni pulz" };
  if (!p.chteno) return { text: TEXT_VYPNUTO, barva: "bg-low" };
  return { text: TEXT_NEDOSTUPNE, barva: "bg-varovani" };
}

function useAkceSluzby() {
  const klient = useQueryClient();
  return useMutation({
    mutationFn: (p: { nazev: string; akce: AkceSluzby; vynutit?: boolean }) => akceSluzby(p.nazev, p.akce, p.vynutit),
    onSettled: () => {
      void klient.invalidateQueries({ queryKey: ["stav-serveru"] });
      void klient.invalidateQueries({ queryKey: ["log-sluzby"] });
    },
  });
}

function LogSluzby({ nazev }: { nazev: string }) {
  const [otevreno, setOtevreno] = useState(false);
  const log = useQuery({
    queryKey: ["log-sluzby", nazev],
    queryFn: () => nactiLogSluzby(nazev, 200),
    enabled: otevreno,
    refetchInterval: otevreno ? 5_000 : false,
    retry: false,
  });
  const radky = Array.isArray(log.data?.radky) ? log.data.radky : typeof log.data?.radky === "string" ? log.data.radky.split("\n") : [];
  return (
    <details className="group/log" onToggle={(e) => setOtevreno(e.currentTarget.open)}>
      <summary className="flex cursor-pointer list-none items-center gap-1.5 text-[13px] font-semibold text-mid hover:text-hi [&::-webkit-details-marker]:hidden">
        <ChevronRight size={14} className="text-low transition-transform group-open/log:rotate-90" />
        {t("Poslední řádky logu")}
      </summary>
      {otevreno ? (
        <div className="mt-2 grid gap-2">
          {log.isError ? <div className="text-[13px] text-chyba">{(log.error as Error).message}</div> : null}
          {log.isPending ? <div className="pulz text-[13px] text-low">{t("Načítám log…")}</div> : null}
          {log.data ? (
            radky.length ? (
              <pre
                tabIndex={0}
                aria-label={t("Log služby {nazev}", { nazev: SLUZBY[nazev] ? t(SLUZBY[nazev].nazev) : nazev })}
                className="max-h-80 overflow-auto rounded-xl border border-obrys bg-pozadi/60 p-3 font-kod text-xs leading-relaxed whitespace-pre-wrap break-all text-mid"
              >
                {radky.join("\n")}
              </pre>
            ) : (
              <div className="text-[13px] text-low">{t("Log je zatím prázdný.")}</div>
            )
          ) : null}
          <button
            type="button"
            onClick={() => void log.refetch()}
            className="inline-flex items-center gap-1.5 justify-self-start text-[13px] font-semibold text-akcent hover:text-hi"
          >
            <RefreshCw size={13} className={log.isFetching ? "animate-spin" : ""} /> {t("Načíst znovu")}
          </button>
        </div>
      ) : null}
    </details>
  );
}

function RadekSluzby({ nazev, p }: { nazev: string; p: StavPodprocesu }) {
  const akce = useAkceSluzby();
  const [potvrzuje, setPotvrzuje] = useState<null | { akce: AkceSluzby; vynutit: boolean }>(null);
  const info = SLUZBY[nazev] ? { nazev: t(SLUZBY[nazev].nazev), popis: t(SLUZBY[nazev].popis) } : { nazev, popis: "" };
  const stav = stavSlovy(p);
  const bezi = p.bezi || p.zije;
  const chyba = akce.error as ChybaSluzeb | null;

  const proved = (a: AkceSluzby, vynutit = false) => {
    setPotvrzuje(null);
    akce.mutate(
      { nazev, akce: a, vynutit },
      {
        onError: (e) => {
          if (e instanceof ChybaSluzeb && e.kod === 409) setPotvrzuje({ akce: a, vynutit: true });
        },
      },
    );
  };

  return (
    <li className="grid gap-2.5 rounded-xl border border-obrys px-4 py-3.5">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
        <div className="min-w-0 flex-1 basis-44">
          <div className="flex items-center gap-2 text-sm font-semibold text-hi">
            <span className={`inline-block h-2 w-2 shrink-0 rounded-full ${stav.barva}`} aria-hidden />
            {info.nazev}
            <span className="font-normal text-mid">{t(stav.text)}</span>
          </div>
          {info.popis ? <div className="mt-0.5 text-[13px] leading-relaxed text-low">{info.popis}</div> : null}
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {akce.isPending ? <Loader2 size={14} className="animate-spin text-primarni" aria-label={t("Pracuji")} /> : null}
          {bezi ? (
            <>
              <Tlacitko mala druh="vedlejsi" disabled={akce.isPending} onClick={() => setPotvrzuje({ akce: "restart", vynutit: false })}>
                <RotateCcw size={13} /> {t("Restartovat")}
              </Tlacitko>
              <Tlacitko mala druh="varovne" disabled={akce.isPending} onClick={() => setPotvrzuje({ akce: "stop", vynutit: false })}>
                <Square size={12} /> {t("Zastavit")}
              </Tlacitko>
            </>
          ) : (
            <Tlacitko mala disabled={akce.isPending} onClick={() => proved("start")}>
              <Play size={13} /> {t("Spustit")}
            </Tlacitko>
          )}
        </div>
      </div>

      {potvrzuje ? (
        <div className="flex flex-wrap items-center gap-x-4 gap-y-2 rounded-xl border border-chyba/40 bg-chyba/10 px-3 py-2 text-sm">
          <span className="min-w-0 flex-1 text-hi">
            {potvrzuje.vynutit
              ? t(TEXT_FRONTA_BEZI)
              : potvrzuje.akce === "restart"
                ? t("Restart na chvíli přeruší všechno, co služba {nazev} právě dělá. Restartovat?", { nazev: info.nazev })
                : nazev === "core"
                  ? t("Bez přípravy úloh nebude fungovat žádná karta, dokud ji znovu nespustíš. Opravdu zastavit?")
                  : t("Opravdu zastavit službu {nazev}?", { nazev: info.nazev })}
          </span>
          <div className="flex flex-wrap gap-2">
            <Tlacitko mala druh="varovne" disabled={akce.isPending} onClick={() => proved(potvrzuje.akce, potvrzuje.vynutit)}>
              {potvrzuje.vynutit
                ? potvrzuje.akce === "restart"
                  ? t("Přesto restartovat")
                  : t("Přesto zastavit")
                : potvrzuje.akce === "restart"
                  ? t("Restartovat")
                  : t("Zastavit")}
            </Tlacitko>
            <Tlacitko mala druh="vedlejsi" onClick={() => setPotvrzuje(null)}>
              {t("Zpět")}
            </Tlacitko>
          </div>
        </div>
      ) : null}

      {chyba && !(chyba.kod === 409 && potvrzuje) ? (
        <div role="alert" className="text-[13px] text-chyba">
          {chyba.message}
        </div>
      ) : null}
      {!bezi && p.posledni_chyba ? <div className="text-[13px] text-varovani">{t("Naposledy skončila chybou: {chyba}", { chyba: p.posledni_chyba })}</div> : null}

      <LogSluzby nazev={nazev} />
    </li>
  );
}

export function OvladaniSluzeb({ stav }: { stav: StavServeru | undefined }) {
  const sluzby = Object.entries(stav?.sluzby ?? {});
  if (!stav) return null;
  if (!sluzby.length) return <p className="text-sm text-low">{t("Tenhle server služby sám nespouští, běží zvlášť.")}</p>;
  return (
    <ul className="grid gap-3">
      {                                                                                                       }
      {stav.sluzby.comfyui ? null : (
        <li className="grid gap-1 rounded-xl border border-obrys px-4 py-3.5">
          <div className="flex items-center gap-2 text-sm font-semibold text-hi">
            <span className={`inline-block h-2 w-2 shrink-0 rounded-full ${stav.comfyZije ? "bg-ok" : "bg-varovani"}`} aria-hidden />
            ComfyUI
            <span className="font-normal text-mid">{stav.comfyZije ? t(TEXT_BEZI) : t(TEXT_NEDOSTUPNE)}</span>
          </div>
          <div className="text-[13px] leading-relaxed text-low">
            {stav.comfyZije
              ? t(SLUZBY.comfyui.popis)
              : t("Generuje obrázky a videa. Tenhle server ho sám nespouští — spusť ComfyUI na počítači a stav se tu za pár sekund změní.")}
          </div>
        </li>
      )}
      {sluzby.map(([nazev, p]) => (
        <RadekSluzby key={nazev} nazev={nazev} p={p} />
      ))}
    </ul>
  );
}

export function SpustitComfy({ mala = true, bublina = false }: { mala?: boolean;                                                     bublina?: boolean }) {
  const stav = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const akce = useAkceSluzby();
  const p = stav.data?.sluzby.comfyui;
  if (!stav.data || !p || stav.data.comfyZije) return null;
  const startuje = p.bezi || akce.isPending;
  return (
    <span className="relative inline-flex flex-wrap items-center gap-x-3 gap-y-1">
      <Tlacitko mala={mala} disabled={startuje} className="whitespace-nowrap" onClick={() => akce.mutate({ nazev: "comfyui", akce: "start" })}>
        {startuje ? <Loader2 size={14} className="animate-spin" /> : <Play size={14} />}
        {bublina ? (
          <>
            <span className="sm:hidden">{startuje ? t("Spouští se…") : t("Spustit")}</span>
            <span className="hidden sm:inline">{startuje ? t("ComfyUI se spouští…") : t("Spustit ComfyUI")}</span>
          </>
        ) : startuje ? (
          t("ComfyUI se spouští…")
        ) : (
          t("Spustit ComfyUI")
        )}
      </Tlacitko>
      {akce.isError ? (
        <span
          role="alert"
          className={
            bublina
              ? "absolute right-0 top-full z-30 mt-2 w-64 rounded-xl border border-chyba/40 bg-plocha1 px-3 py-2 text-[13px] leading-relaxed text-hi shadow-lg"
              : "text-[13px] text-chyba"
          }
        >
          {(akce.error as Error).message}
        </span>
      ) : null}
    </span>
  );
}
