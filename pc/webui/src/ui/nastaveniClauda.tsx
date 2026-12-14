import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { nactiStatus } from "../api/jadro";
import { nactiStavClauda, nastavClaude, nastavClaudePokyny, POKYNY_MAX, useClaudePokyny, useClaudeVolba } from "../stav/claude";
import { Prepinac } from "./prvky";
import { t } from "../i18n";

export function NastaveniClauda() {
  const status = useQuery({ queryKey: ["status"], queryFn: nactiStatus, refetchInterval: 10_000, retry: 1 });
  const ulozena = useClaudeVolba();
  const pokyny = useClaudePokyny();
  const [overuje, setOveruje] = useState(false);
  const [hlaska, setHlaska] = useState<string | null>(null);
  const claude = status.data?.claude;
  const zapnuto = ulozena ?? claude?.vychozi ?? false;
  const stavClauda = useQuery({ queryKey: ["stav-clauda"], queryFn: nactiStavClauda, staleTime: 60_000, retry: false });
  const pripraveny = stavClauda.data ? stavClauda.data.nainstalovany && stavClauda.data.prihlaseny : null;

  async function prepni(v: boolean) {
    setHlaska(null);
    if (!v) {
      nastavClaude(false);
      return;
    }
    if (overuje) return;
    setOveruje(true);
    try {
      const stav = await nactiStavClauda();
      if (stav === null) {
        nastavClaude(true);
        setHlaska(t("Zapnuto. Claude Code na počítači nešlo ověřit — když při běhu neodpoví, píše místní model."));
      } else if (stav.nainstalovany && stav.prihlaseny) nastavClaude(true);
      else setHlaska(t("Na počítači není Claude Code nainstalovaný nebo přihlášený. Návod je v INSTALACE.md. Prompty zatím píše místní model."));
    } finally {
      setOveruje(false);
    }
  }

  return (
    <section className="grid gap-2 border-t border-obrys pt-6">
      {claude?.povolen === false ? (
        <>
          <h2 className="text-[15px] font-semibold text-hi">{t("Storyboard a prompty píše Claude")}</h2>
          <p className="text-sm text-mid">{t("Služba jádra běží bez Clauda (přepínač --claude ne).")}</p>
        </>
      ) : (
        <>
          <div className={overuje ? "pointer-events-none opacity-60" : undefined} aria-busy={overuje}>
            {stavClauda.data?.mistni ? (
              <h2 className="text-[15px] font-semibold text-hi">{t("Storyboard a prompty píše místní model")}</h2>
            ) : (
              <Prepinac zapnuto={zapnuto} onChange={(v) => void prepni(v)} popisek={t("Storyboard a prompty píše Claude")} />
            )}
          </div>
          <p className="text-sm text-mid">
            {overuje
              ? t("Ověřuji Claude Code na počítači…")
              : stavClauda.data?.mistni ? t("Teď píše místní model na počítači.")
              : t("Claude je placená umělá inteligence od firmy Anthropic: čerpá limit tvého předplatného Claude (nebo kredit API). Vypnuto = píše místní model na tomhle počítači, zdarma. Nejlepší z nich stáhneš na stránce Modely jako „Pisatel filmu“ (grafika s 24 GB).")}
          </p>
          {pripraveny === null || stavClauda.data?.mistni ? null : (
            <p className={`text-sm ${pripraveny ? "text-mid" : "text-varovani"}`}>
              {pripraveny
                ? t("Claude Code je na počítači nainstalovaný a přihlášený.")
                : zapnuto
                  ? t("Claude Code na počítači není nainstalovaný nebo přihlášený — prompty proto píše místní model. Návod je v INSTALACE.md.")
                  : t("Claude Code na počítači není nainstalovaný nebo přihlášený — nevadí, píše místní model.")}
            </p>
          )}
          {hlaska ? (
            <p className="text-sm text-varovani" role="status">
              {hlaska}
            </p>
          ) : null}
          <label className="mt-2 grid gap-1.5">
            <span className="text-[15px] font-semibold text-hi">{t("Vlastní pokyny pro Clauda")}</span>
            <span className="text-sm text-mid">{t("Připojí se ke každému zadání pro Clauda.")}</span>
            <textarea
              value={pokyny}
              onChange={(e) => nastavClaudePokyny(e.target.value)}
              maxLength={POKYNY_MAX}
              rows={4}
              placeholder={t("Vlastní pokyny pro Clauda")}
              className="w-full resize-y rounded-xl border border-obrys bg-pozadi px-3 py-2.5 text-sm text-hi placeholder:text-low focus:border-primarni focus:outline-none"
            />
          </label>
        </>
      )}
    </section>
  );
}
