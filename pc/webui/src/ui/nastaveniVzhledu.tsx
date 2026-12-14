import { Check } from "lucide-react";
import { MOTIVY, nastavVzhled, useVzhled, type MotivAppky } from "../vzhled";
import { NASTROJE, SKUPINY, type IdKarty } from "../karty/karty";
import {
  lzeSkryt, lzeSkrytNastroj, lzeSkrytVolbu, nastavViditelnost, nastavViditelnostNastroje, nastavViditelnostVolby, useSkryteKarty, useSkryteVolby,
  viditelneVolby, zobrazitVsechny,
} from "../karty/skryte";
import { klicVolby, VOLBY_KARET } from "../karty/volbyKaret";
import { t } from "../i18n";

const prechod = (m: MotivAppky) => (m.cta.length > 1 ? `linear-gradient(to bottom right, ${m.cta.join(", ")})` : m.cta[0]);

export function VolbaVzhledu() {
  const ted = useVzhled();
  const zvoleny = MOTIVY.find((m) => m.id === ted) ?? MOTIVY[0];
  return (
    <section className="grid gap-3 border-t border-obrys pt-6">
      <div className="flex items-baseline gap-3">
        <h2 className="text-[15px] font-semibold text-hi">{t("Vzhled")}</h2>
        <span className="text-sm text-mid">{t(zvoleny.nazev)}</span>
      </div>
      <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4 lg:grid-cols-7" role="radiogroup" aria-label={t("Vzhled")}>
        {MOTIVY.map((m) => {
          const vybrany = m.id === ted;
          return (
            <button
              key={m.id}
              type="button"
              role="radio"
              aria-checked={vybrany}
              onClick={() => nastavVzhled(m.id)}
              className={
                "grid gap-1.5 rounded-vyber border p-1.5 text-center transition-colors " +
                (vybrany ? "border-2 border-primarni p-[5px]" : "border-obrys hover:border-mid/50")
              }
            >
              {                                                                                                }
              <span className="relative block h-14 overflow-hidden rounded-[10px] p-1.5" style={{ background: m.bg }} aria-hidden>
                <span className="block h-[18px] rounded-[5px] border" style={{ background: m.surface1, borderColor: m.outline }} />
                <span className="absolute inset-x-1.5 bottom-1.5 block h-3.5 rounded-[7px]" style={{ background: prechod(m) }} />
              </span>
              <span className={`text-xs font-semibold ${vybrany ? "text-hi" : "text-mid"}`}>{t(m.nazev)}</span>
            </button>
          );
        })}
      </div>
    </section>
  );
}

export function KartyVAplikaci() {
  const skryte = useSkryteKarty();
  const zobrazeno = NASTROJE.filter((n) => viditelneVolby(n, skryte).length).length;
  return (
    <section className="grid gap-4 border-t border-obrys pt-6">
      <div className="flex flex-wrap items-baseline gap-x-3 gap-y-1">
        <h2 className="text-[15px] font-semibold text-hi">{t("Karty v aplikaci")}</h2>
        <span className="text-sm text-mid">{t("Zobrazeno {n} z {celkem}", { n: zobrazeno, celkem: NASTROJE.length })}</span>
        {skryte.size ? (
          <button type="button" onClick={zobrazitVsechny} className="ml-auto text-[13px] font-semibold text-akcent hover:text-hi">
            {t("Zobrazit všechny")}
          </button>
        ) : null}
        <p className="basis-full text-xs text-low">{t("Zaškrtnuté karty se ukazují v nabídce Tvořit. Odškrtnutí kartu jen schová — modely zůstanou na disku (stahují a mažou se na stránce Modely).")}</p>
        <p className="basis-full text-xs text-low">{t("Výběr karet je společný pro appku i web na tomto počítači.")}</p>
      </div>
      <div className="grid items-start gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {SKUPINY.map((s) => (
          <div key={s.id} className="karta grid content-start gap-1 px-3.5 py-3">
            <div className="nadpis-sekce px-1 pb-1">{t(s.title)}</div>
            {s.nastroje.map((n) => {
              const skryta = !viditelneVolby(n, skryte).length;
              return (
                <div key={n.id}>
                  <RadekKarty nazev={t(n.title)} skryta={skryta} jdeZmenit={skryta || lzeSkrytNastroj(n, skryte)} onZmena={() => nastavViditelnostNastroje(n, skryta)} />
                  {n.karty.length === 1 && !skryta ? <VolbyKarty karta={n.karty[0]} /> : null}
                  {                                                                         }
                  {n.karty.length > 1 && !skryta ? (
                    <div className="pl-8">
                      {n.karty.map((id, i) => (
                        <div key={id}>
                          <RadekKarty
                            mensi
                            nazev={t(n.volby[i])}
                            skryta={skryte.has(id)}
                            jdeZmenit={skryte.has(id) || lzeSkryt(id, skryte)}
                            onZmena={() => nastavViditelnost(id, skryte.has(id))}
                          />
                          {skryte.has(id) ? null : <VolbyKarty karta={id} />}
                        </div>
                      ))}
                    </div>
                  ) : null}
                </div>
              );
            })}
          </div>
        ))}
      </div>
    </section>
  );
}

function VolbyKarty({ karta }: { karta: IdKarty }) {
  const skryte = useSkryteVolby();
  const volby = VOLBY_KARET[karta];
  if (!volby) return null;
  const klice = volby.map((v) => klicVolby(karta, v.jmeno));
  const videt = klice.filter((k) => !skryte.has(k)).length;
  return (
    <details className="pl-8">
      <summary className="cursor-pointer px-1 py-1 text-xs text-low hover:text-mid">
        {t("Volby")} · {t("Zobrazeno {n} z {celkem}", { n: videt, celkem: volby.length })}
      </summary>
      {volby.map((v, i) => {
        const skryta = skryte.has(klice[i]);
        return (
          <RadekKarty
            key={v.jmeno}
            mensi
            nazev={[t(v.nazev), v.dovetek].filter(Boolean).join(" · ")}
            skryta={skryta}
            jdeZmenit={skryta || lzeSkrytVolbu(karta, klice[i], skryte)}
            duvod={t("Poslední volbu karty skrýt nejde")}
            onZmena={() => nastavViditelnostVolby(karta, klice[i], skryta)}
          />
        );
      })}
    </details>
  );
}

function RadekKarty({ nazev, skryta, jdeZmenit, onZmena, mensi, duvod }: { nazev: string; skryta: boolean; jdeZmenit: boolean; onZmena: () => void; mensi?: boolean; duvod?: string }) {
  return (
    <button
      type="button"
      role="checkbox"
      aria-checked={!skryta}
      aria-label={t("Zobrazit v nabídce: {nazev}", { nazev })}
      disabled={!jdeZmenit}
      title={jdeZmenit ? undefined : (duvod ?? t("Poslední kartu skrýt nejde"))}
      onClick={onZmena}
      className="flex items-center gap-3 rounded-[10px] px-1 py-1.5 text-left transition-colors hover:bg-plocha3/60 disabled:cursor-not-allowed"
    >
      <span
        className={
          "grid h-5 w-5 shrink-0 place-items-center rounded-[5px] border-2 " +
          (skryta ? "border-low" : "vypln-cta border-transparent") +
          (jdeZmenit ? "" : " opacity-50")
        }
        aria-hidden
      >
        {skryta ? null : <Check size={14} strokeWidth={3} />}
      </span>
      <span className={`${mensi ? "text-[13px]" : "text-[15px]"} ${skryta ? "text-mid" : "text-hi"}`}>{nazev}</span>
    </button>
  );
}
