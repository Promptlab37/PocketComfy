import { useRef, useState, type KeyboardEvent, type ReactNode } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router";
import { ArrowRight, Check, Cpu, Loader2, RefreshCw, Sparkles } from "lucide-react";
import { nactiStatus } from "../api/jadro";
import {
  nactiPisare, nactiPisareBezPrepsani, nastavClaudePokyny, nastavPisare, PisarNeznamy, POKYNY_MAX, prelozDuvod, useClaudePokyny,
  type KdoPise, type StavPisare,
} from "../stav/claude";
import { Chyba, Tlacitko, Varovani } from "./prvky";
import { Sekce, StavRadek, type Ton } from "./nastaveniRozvrzeni";
import { t, tk } from "../i18n";

export const KLIC_PISARE = ["pisar"] as const;

export function useStavPisare() {
  const klient = useQueryClient();
  return useQuery({
    queryKey: KLIC_PISARE,
    queryFn: () => nactiPisareBezPrepsani(klient.getQueryData<StavPisare>(KLIC_PISARE)),
    refetchInterval: 15_000,
    retry: (n, e) => !(e instanceof PisarNeznamy) && n < 1,
  });
}

function claudePripraveny(s: StavPisare): boolean | null {
  return s.claude ? s.claude.nainstalovany && s.claude.prihlaseny : null;
}

const TED: Record<KdoPise, string> = {
  claude: tk("Teď píše: Claude"),
  mistni: tk("Teď píše: místní model"),
  nikdo: tk("Teď píše: nikdo z nich, prompty napíše jednodušší záložní model v ComfyUI."),
};
const SOUHRN: Record<KdoPise, string> = {
  claude: tk("Píše Claude"),
  mistni: tk("Píše místní model"),
  nikdo: tk("Píše záložní model"),
};

function procNikdo(s: StavPisare): string {
  if (s.volba === "claude") return t("Claude Code na počítači není připravený.");
  if (s.volba === "mistni") return s.mistni_duvod ? prelozDuvod(s.mistni_duvod) : t("Místní model teď nejde použít.");
  return t("Není stažený místní model ani připravený Claude Code.");
}

export function shrnutiPisare(s: StavPisare | undefined, chyba: unknown): { ton: Ton; text: string } {
  if (chyba instanceof PisarNeznamy) return { ton: "neutralni", text: t("Volba na počítači: starší server") };
  if (chyba) return { ton: "chyba", text: t("Server neodpovídá") };
  if (!s) return { ton: "nacita", text: t("Zjišťuji…") };
  return { ton: s.pise === "nikdo" ? "pozor" : "ok", text: t(SOUHRN[s.pise]) };
}

export function NastaveniClauda() {
  const klient = useQueryClient();
  const status = useQuery({ queryKey: ["status"], queryFn: nactiStatus, refetchInterval: 10_000, retry: 1 });
  const pisar = useStavPisare();
  const [hlasky, setHlasky] = useState<string[]>([]);
  const [overuje, setOveruje] = useState(false);
  const zmena = useMutation({
    mutationFn: nastavPisare,
    onMutate: async () => {
      setHlasky([]);
      await klient.cancelQueries({ queryKey: KLIC_PISARE });
    },
    onSuccess: (s, volba) => {
      klient.setQueryData(KLIC_PISARE, s);
      const nove: string[] = [];
      if (s.pise !== volba) nove.push(s.pise === "nikdo" ? `${t("Uloženo.")} ${t(TED.nikdo)} ${procNikdo(s)}` : `${t("Uloženo.")} ${t(TED[s.pise])}`);
      if (s.ulozeno === false) nove.push(t("Volba platí jen do restartu serveru — do nastavení na počítači se ji nepodařilo zapsat."));
      setHlasky(nove);
    },
  });
  const pokyny = useClaudePokyny();
  const s = pisar.data;

  if (status.data?.claude?.povolen === false) {
    return (
      <Sekce nadpis={t("Kdo píše storyboard a prompty")}>
        <Varovani text={t("Služba jádra běží bez Clauda (přepínač --claude ne).")} />
      </Sekce>
    );
  }

  const vybrana: KdoPise | null = s ? (s.volba === "auto" ? (s.pise === "nikdo" ? null : s.pise) : s.volba) : null;
  const claudeOk = s ? claudePripraveny(s) : null;

  async function vyber(v: "claude" | "mistni") {
    setHlasky([]);
    if (v === "claude" && claudeOk === false) {
      setOveruje(true);
      try {
        const cerstvy = await nactiPisare(true);
        klient.setQueryData(KLIC_PISARE, cerstvy);
        if (!claudePripraveny(cerstvy)) {
          setHlasky([t("Claude Code na počítači pořád není připravený.")]);
          return;
        }
      } catch (e) {
        setHlasky([(e as Error).message]);
        return;
      } finally {
        setOveruje(false);
      }
    }
    zmena.mutate(v);
  }

  return (
    <>
      <Sekce
        nadpis={t("Kdo píše storyboard a prompty")}
        popis={t("Čte scénář a storyboard a píše prompty pro karty Film a Storyboard. Volba platí na počítači — pro web i appku v telefonu.")}
      >
        {pisar.isPending ? (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2" aria-busy="true" aria-label={t("Zjišťuji…")}>
            <div className="pulz h-36 rounded-vyber border border-obrys bg-plocha3/40" />
            <div className="pulz h-36 rounded-vyber border border-obrys bg-plocha3/40" />
          </div>
        ) : pisar.error instanceof PisarNeznamy ? (
          <Varovani text={pisar.error.message} />
        ) : pisar.isError && !s ? (
          <div className="flex flex-wrap items-center gap-3">
            <div className="min-w-0 flex-1">
              <Chyba text={t("Volbu se nepodařilo načíst z počítače: {chyba}", { chyba: (pisar.error as Error).message })} />
            </div>
            <Tlacitko mala druh="vedlejsi" onClick={() => void pisar.refetch()}>
              <RefreshCw size={14} aria-hidden /> {t("Zkusit znovu")}
            </Tlacitko>
          </div>
        ) : s ? (
          <>
            <VyberPisare
              vybrana={vybrana}
              automaticky={s.volba === "auto"}
              ukladase={overuje ? "claude" : zmena.isPending ? (zmena.variables ?? null) : null}
              onVyber={(v) => void vyber(v)}
              moznosti={[
                {
                  id: "claude",
                  ikona: <Sparkles size={20} aria-hidden />,
                  nazev: t("Claude"),
                  popis: t("Placený — čerpá limit tvého předplatného Claude. Nejlepší výsledek."),
                  dostupna: claudeOk !== false,
                  klikaci: true,
                  stav:
                    claudeOk === null
                      ? { ton: "neutralni", text: t("Claude Code na počítači nejde ověřit") }
                      : claudeOk
                        ? { ton: "ok", text: s.claude?.verze ? t("Připravený · {verze}", { verze: s.claude.verze }) : t("Připravený na počítači") }
                        : {
                            ton: "pozor",
                            text: s.claude?.nainstalovany
                              ? t("Claude Code není přihlášený. Na počítači spusť „claude“ a přihlas se.")
                              : t("Claude Code na počítači není. Návod je v INSTALACE.md."),
                          },
                  akce: claudeOk === false ? <span className="text-sm text-mid">{t("Až bude připravený, klikni na kartu — ověří se znovu.")}</span> : null,
                },
                {
                  id: "mistni",
                  ikona: <Cpu size={20} aria-hidden />,
                  nazev: t("Místní model"),
                  popis: t("Zdarma — běží na tomhle počítači. Potřebuje grafiku s 24 GB."),
                  dostupna: s.mistni_k_dispozici,
                  klikaci: s.mistni_k_dispozici,
                  stav: s.mistni_k_dispozici
                    ? { ton: "ok", text: t("Stažený a připravený") }
                    : { ton: "pozor", text: s.mistni_duvod ? prelozDuvod(s.mistni_duvod) : t("Místní model teď nejde použít.") },
                  akce: s.mistni_k_dispozici || s.mistni_stazeny ? null : (
                    <Link to="/sprava-modelu" className="dotyk group/odkaz inline-flex items-center gap-1 text-sm font-semibold text-akcent hover:text-hi">
                      {t("Stáhnout v Modely")}
                      <ArrowRight size={14} className="transition-transform group-hover/odkaz:translate-x-0.5" aria-hidden />
                    </Link>
                  ),
                },
              ]}
            />
            <div className="flex flex-wrap items-center gap-x-3 gap-y-1 border-t border-linka pt-4" role="status" aria-live="polite">
              <StavRadek ton={s.pise === "nikdo" ? "pozor" : "ok"} className="font-semibold">
                {t(TED[s.pise])}
              </StavRadek>
              <span className="text-sm text-mid">
                {s.pise === "nikdo"
                  ? procNikdo(s)
                  : s.volba === "auto"
                    ? t("Vybráno automaticky podle staženého modelu a grafiky. Klikni na kartu, ať volba platí natrvalo.")
                    : null}
              </span>
            </div>
            {hlasky.map((h) => (
              <p key={h} className="text-sm text-varovani">
                {h}
              </p>
            ))}
            {zmena.isError ? <Chyba text={(zmena.error as Error).message} /> : null}
          </>
        ) : null}
      </Sekce>

      {vybrana === "claude" || pisar.error instanceof PisarNeznamy ? (
        <Sekce nadpis={t("Vlastní pokyny pro Clauda")} popis={t("Připojí se ke každému zadání pro Clauda. Uložené v tomhle prohlížeči.")}>
          <textarea
            value={pokyny}
            onChange={(e) => nastavClaudePokyny(e.target.value)}
            maxLength={POKYNY_MAX}
            rows={4}
            aria-label={t("Vlastní pokyny pro Clauda")}
            placeholder={t("Třeba: piš stručně, postavy oslovuj křestním jménem.")}
            className="w-full resize-y rounded-xl border border-obrys-silny bg-pozadi px-3 py-2.5 text-sm text-hi placeholder:text-low focus:border-primarni focus:outline-none"
          />
          <div className="text-right text-xs tabular-nums text-low">
            {pokyny.length} / {POKYNY_MAX}
          </div>
        </Sekce>
      ) : null}
    </>
  );
}

interface Moznost {
  id: "claude" | "mistni";
  ikona: ReactNode;
  nazev: string;
  popis: string;
  dostupna: boolean;
  klikaci: boolean;
  stav: { ton: Ton; text: string };
  akce: ReactNode;
}

function VyberPisare({
  moznosti,
  vybrana,
  automaticky,
  ukladase,
  onVyber,
}: {
  moznosti: Moznost[];
  vybrana: KdoPise | null;
  automaticky: boolean;
  ukladase: "claude" | "mistni" | null;
  onVyber: (v: "claude" | "mistni") => void;
}) {
  const tlacitka = useRef<(HTMLButtonElement | null)[]>([]);
  const vstup = Math.max(0, moznosti.findIndex((m) => m.id === vybrana));

  function klavesa(e: KeyboardEvent, i: number) {
    if (!["ArrowRight", "ArrowDown", "ArrowLeft", "ArrowUp"].includes(e.key)) return;
    e.preventDefault();
    const krok = e.key === "ArrowRight" || e.key === "ArrowDown" ? 1 : -1;
    for (let k = 1; k < moznosti.length; k++) {
      const j = (i + krok * k + moznosti.length) % moznosti.length;
      if (!moznosti[j].klikaci) continue;
      tlacitka.current[j]?.focus();
      if (moznosti[j].id !== vybrana && !ukladase) onVyber(moznosti[j].id);
      return;
    }
  }

  return (
    <div role="radiogroup" aria-label={t("Kdo píše storyboard a prompty")} className="grid grid-cols-1 gap-3 sm:grid-cols-2">
      {moznosti.map((m, i) => {
        const zvolena = m.id === vybrana;
        const uklada = ukladase === m.id;
        const zablokovana = !m.klikaci && !zvolena;
        return (
          <div
            key={m.id}
            className={
              "grid content-start gap-3 rounded-vyber border p-4 transition-colors " +
              (zvolena
                ? "border-primarni bg-[color-mix(in_srgb,var(--barva-primarni)_10%,transparent)] shadow-[inset_0_0_0_1px_var(--barva-primarni)]"
                : m.dostupna
                  ? "border-obrys-silny hover:border-low"
                  : "border-obrys bg-plocha3/25" + (m.klikaci ? " hover:border-obrys-silny" : ""))
            }
          >
            <button
              ref={(el) => {
                tlacitka.current[i] = el;
              }}
              type="button"
              role="radio"
              aria-checked={zvolena}
              aria-disabled={zablokovana}
              aria-busy={uklada}
              aria-describedby={`pisar-${m.id}-stav`}
              tabIndex={i === vstup ? 0 : -1}
              onKeyDown={(e) => klavesa(e, i)}
              onClick={() => {
                if (ukladase || zablokovana || (zvolena && !automaticky)) return;
                onVyber(m.id);
              }}
              className={"dotyk flex w-full items-start gap-3 rounded-[10px] text-left " + (zablokovana ? "cursor-not-allowed" : "")}
            >
              <span
                className={
                  "hidden h-10 w-10 shrink-0 place-items-center rounded-xl border min-[22rem]:grid " +
                  (zvolena ? "border-primarni/60 text-akcent" : m.dostupna ? "border-obrys-silny text-hi" : "border-obrys text-low")
                }
              >
                {m.ikona}
              </span>
              <span className="grid min-w-0 flex-1 gap-1">
                <span className="flex flex-wrap items-center gap-x-2 gap-y-1">
                  <span className={`text-base font-semibold ${m.dostupna || zvolena ? "text-hi" : "text-mid"}`}>{m.nazev}</span>
                  {zvolena && automaticky ? (
                    <span className="rounded-full border border-obrys-silny px-2 py-0.5 text-xs font-semibold text-mid">{t("Automaticky")}</span>
                  ) : null}
                </span>
                <span className={`text-sm leading-relaxed ${m.dostupna || zvolena ? "text-mid" : "text-low"}`}>{m.popis}</span>
              </span>
              <span
                className={
                  "mt-0.5 grid h-6 w-6 shrink-0 place-items-center rounded-full border-2 " +
                  (zvolena ? "vypln-cta border-transparent" : "border-obrys-silny")
                }
                aria-hidden
              >
                {uklada ? <Loader2 size={14} className="animate-spin text-mid" /> : zvolena ? <Check size={14} strokeWidth={3} /> : null}
              </span>
            </button>
            <div id={`pisar-${m.id}-stav`} className="grid gap-1.5 border-t border-linka pt-3 min-[22rem]:pl-[3.25rem]">
              <StavRadek ton={m.stav.ton}>{m.stav.text}</StavRadek>
              {m.akce}
            </div>
          </div>
        );
      })}
    </div>
  );
}
