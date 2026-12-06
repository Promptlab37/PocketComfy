import { useState, type ReactNode } from "react";
import { useNavigate } from "react-router";
import { ArrowDown, ArrowLeft, ArrowUp, ChevronDown, ChevronRight, FolderPlus, Plus, Trash2, X } from "lucide-react";
import { Pilulka, Tlacitko } from "../ui/prvky";
import { Sekce, type CastiFormulare } from "../ui/formular";
import { KARTY, SKUPINY, karta, type IdKarty } from "../karty/karty";
import { adresaObrazku } from "../api/comfy";
import { upravProjekty, upravZaber, useProjekty, vlozPopisDoKarty, type Projekt, type Zaber } from "../stav/projekty";
import { t } from "../i18n";
import { NahledVystupu } from "../ui/NahledVystupu";

const PRO_ZABER = SKUPINY.map((s) => ({ ...s, karty: s.karty.filter((k) => k !== "PROJEKT" && k !== "CHAT") })).filter((s) => s.karty.length);

function jeVideo(nazev: string): boolean {
  return /\.(mp4|webm|mov|mkv)$/i.test(nazev);
}

function RadekZaberu({ p, z, poradi, pocet, ceka }: { p: Projekt; z: Zaber; poradi: number; pocet: number; ceka: boolean }) {
  const [rozbaleny, setRozbaleny] = useState(!z.nazev);
  const [mazat, setMazat] = useState(false);
  const navigace = useNavigate();
  const nazev = z.nazev.trim() || t("Záběr {n}", { n: poradi + 1 });
  const stav = z.vysledek
    ? t("hotovo · {karta}", { karta: z.karta ? t(karta(z.karta).title) : "" })
    : z.karta
      ? t("čeká na výrobu · {karta}", { karta: t(karta(z.karta).title) })
      : t("bez karty");
  const presun = (o: number) =>
    upravProjekty((s) => ({
      projekty: s.projekty.map((x) => {
        if (x.id !== p.id) return x;
        const z2 = [...x.zabery];
        const [vyjmuty] = z2.splice(poradi, 1);
        z2.splice(poradi + o, 0, vyjmuty);
        return { ...x, zabery: z2 };
      }),
    }));
  const vyrob = () => {
    if (!z.karta) return;
    vlozPopisDoKarty(z.karta, z.popis);
    upravProjekty(() => ({ ceka: { projekt: p.id, zaber: z.id, od: Date.now() } }));
    navigace(karta(z.karta).cesta);
  };

  return (
    <div className={`grid gap-2 rounded-xl border p-3 ${ceka ? "border-primarni/60" : "border-obrys"}`}>
      <div className="flex items-center gap-2">
        <button type="button" onClick={() => setRozbaleny(!rozbaleny)} className="flex min-w-0 flex-1 items-center gap-2 text-left" aria-expanded={rozbaleny}>
          {rozbaleny ? <ChevronDown size={16} className="shrink-0 text-low" /> : <ChevronRight size={16} className="shrink-0 text-low" />}
          <span className="min-w-0">
            <span className="block truncate text-sm font-semibold text-hi">{nazev}</span>
            <span className="block truncate text-xs text-low">{stav}</span>
          </span>
        </button>
        <button type="button" title={t("Nahoru")} aria-label={t("Nahoru")} disabled={poradi === 0} onClick={() => presun(-1)} className="p-1.5 text-mid hover:text-hi disabled:opacity-30">
          <ArrowUp size={16} />
        </button>
        <button type="button" title={t("Dolů")} aria-label={t("Dolů")} disabled={poradi === pocet - 1} onClick={() => presun(1)} className="p-1.5 text-mid hover:text-hi disabled:opacity-30">
          <ArrowDown size={16} />
        </button>
      </div>
      {z.vysledek ? (
        jeVideo(z.vysledek.filename) ? (
          <video src={adresaObrazku(z.vysledek)} className="max-h-48 rounded-lg" muted controls preload="metadata" />
        ) : (
          <NahledVystupu vystup={z.vysledek} sirka={512} alt={nazev} className="max-h-48 justify-self-start rounded-lg" />
        )
      ) : null}
      {rozbaleny ? (
        <div className="grid gap-3">
          <input
            value={z.nazev}
            onChange={(e) => upravZaber(p.id, z.id, { nazev: e.target.value })}
            placeholder={t("Označení, třeba „1A — …“")}
            className="rounded-xl border border-obrys bg-pole px-3 py-2 text-sm text-hi outline-none focus:border-primarni/60"
          />
          <textarea
            value={z.popis}
            onChange={(e) => upravZaber(p.id, z.id, { popis: e.target.value })}
            placeholder={t("Co se v záběru děje")}
            rows={3}
            className="rounded-xl border border-obrys bg-pole px-3 py-2 text-sm text-hi outline-none focus:border-primarni/60"
          />
          <Sekce nazev={t("Čím vyrobit")}>
            {PRO_ZABER.map((s) => (
              <div key={s.id} className="flex flex-wrap gap-1.5">
                {s.karty.map((k: IdKarty) => (
                  <Pilulka key={k} aktivni={z.karta === k} onClick={() => upravZaber(p.id, z.id, { karta: k })}>
                    {t(KARTY.find((x) => x.id === k)?.short ?? k)}
                  </Pilulka>
                ))}
              </div>
            ))}
          </Sekce>
        </div>
      ) : null}
      <div className="flex flex-wrap gap-2">
        {z.karta ? (
          <Tlacitko mala onClick={vyrob}>
            {t("Vyrobit")}
          </Tlacitko>
        ) : null}
        {z.vysledek ? (
          <Tlacitko mala druh="vedlejsi" onClick={() => upravZaber(p.id, z.id, { vysledek: null })}>
            {t("Odpojit výsledek")}
          </Tlacitko>
        ) : null}
        {rozbaleny ? (
          mazat ? (
            <>
              <Tlacitko mala druh="varovne" onClick={() => upravProjekty((s) => ({ projekty: s.projekty.map((x) => (x.id === p.id ? { ...x, zabery: x.zabery.filter((y) => y.id !== z.id) } : x)) }))}>
                {t("Smazat")}
              </Tlacitko>
              <Tlacitko mala druh="vedlejsi" onClick={() => setMazat(false)}>
                {t("Zrušit")}
              </Tlacitko>
            </>
          ) : (
            <Tlacitko mala druh="vedlejsi" onClick={() => setMazat(true)}>
              <Trash2 size={14} /> {t("Smazat záběr")}
            </Tlacitko>
          )
        ) : null}
      </div>
    </div>
  );
}

export function FormularProjekt({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const s = useProjekty();
  const [novy, setNovy] = useState("");
  const [mazat, setMazat] = useState<number | null>(null);
  const p = s.projekty.find((x) => x.id === s.otevreny) ?? null;
  const cekajici = p && s.ceka?.projekt === p.id ? p.zabery.find((z) => z.id === s.ceka?.zaber) : null;

  const zaloz = () => {
    const id = Date.now();
    upravProjekty((st) => ({ projekty: [...st.projekty, { id, nazev: novy.trim() || t("Nový projekt"), zabery: [] }], otevreny: id }));
    setNovy("");
  };

  const seznam = (
    <div className="grid gap-3">
      {s.projekty.length === 0 ? <div className="text-sm text-low">{t("Zatím nemáš žádný projekt. Napiš název, založ ho a přidávej do něj záběry.")}</div> : null}
      {s.projekty.map((x) => (
        <div key={x.id} className="flex items-center gap-2 rounded-xl border border-obrys p-3">
          <button type="button" onClick={() => upravProjekty(() => ({ otevreny: x.id }))} className="min-w-0 flex-1 text-left">
            <span className="block truncate text-sm font-semibold text-hi">{x.nazev}</span>
            <span className="block text-xs text-low">{t("{n} záběrů · {h} hotových", { n: x.zabery.length, h: x.zabery.filter((z) => z.vysledek).length })}</span>
          </button>
          {mazat === x.id ? (
            <>
              <span className="text-xs text-mid">{t("Smazat {nazev}?", { nazev: x.nazev })}</span>
              <Tlacitko mala druh="varovne" onClick={() => upravProjekty((st) => ({ projekty: st.projekty.filter((y) => y.id !== x.id), ceka: st.ceka?.projekt === x.id ? null : st.ceka }))}>
                {t("Smazat")}
              </Tlacitko>
              <Tlacitko mala druh="vedlejsi" onClick={() => setMazat(null)}>
                {t("Zrušit")}
              </Tlacitko>
            </>
          ) : (
            <button type="button" title={t("Smazat projekt")} aria-label={t("Smazat projekt")} onClick={() => setMazat(x.id)} className="p-1.5 text-low hover:text-varovani">
              <X size={16} />
            </button>
          )}
        </div>
      ))}
      <div className="flex flex-wrap gap-2">
        <input
          value={novy}
          onChange={(e) => setNovy(e.target.value)}
          onKeyDown={(e) => e.key === "Enter" && zaloz()}
          placeholder={t("Název nového projektu")}
          className="min-w-0 flex-1 rounded-xl border border-obrys bg-pole px-3 py-2 text-sm text-hi outline-none focus:border-primarni/60"
        />
        <Tlacitko onClick={zaloz}>
          <FolderPlus size={16} /> {t("Založit projekt")}
        </Tlacitko>
      </div>
    </div>
  );

  const detail = p ? (
    <div className="grid gap-3">
      <button type="button" onClick={() => upravProjekty(() => ({ otevreny: null }))} className="inline-flex items-center gap-1 justify-self-start text-xs font-semibold text-akcent hover:text-hi">
        <ArrowLeft size={14} /> {t("Zpět na projekty")}
      </button>
      <div className="text-base font-bold text-hi">{p.nazev}</div>
      {cekajici ? (
        <div className="flex flex-wrap items-center gap-2 rounded-xl border border-primarni/60 p-2.5 text-sm text-mid">
          <span className="min-w-0 flex-1">{t("Další hotový výsledek se připojí k záběru „{nazev}“.", { nazev: cekajici.nazev.trim() || t("Záběr {n}", { n: p.zabery.indexOf(cekajici) + 1 }) })}</span>
          <button type="button" onClick={() => upravProjekty(() => ({ ceka: null }))} className="text-xs font-semibold text-akcent hover:text-hi">
            {t("Zrušit")}
          </button>
        </div>
      ) : null}
      {p.zabery.map((z, i) => (
        <RadekZaberu key={z.id} p={p} z={z} poradi={i} pocet={p.zabery.length} ceka={s.ceka?.zaber === z.id} />
      ))}
      <Tlacitko
        druh="vedlejsi"
        onClick={() =>
          upravProjekty((st) => ({
            projekty: st.projekty.map((x) => (x.id === p.id ? { ...x, zabery: [...x.zabery, { id: Date.now(), nazev: "", popis: "", karta: null, vysledek: null, poznamka: "" }] } : x)),
          }))
        }
      >
        <Plus size={16} /> {t("Přidat záběr")}
      </Tlacitko>
    </div>
  ) : null;

  return ramec({
    souhrn: p ? [p.nazev, t("{n} záběrů · {h} hotových", { n: p.zabery.length, h: p.zabery.filter((z) => z.vysledek).length })].join(" · ") : t("Projekt"),
    pole: (
      <div className="grid gap-3">
        {detail ?? seznam}
        {podPolem}
      </div>
    ),
    nastaveni: <div className="text-sm text-low">{t("Jak na to: založ projekt, přidej záběry a u každého napiš, co se v něm děje. Tlačítko Vyrobit otevře vhodnou kartu s předvyplněným popisem a hotový výsledek se k záběru připojí sám.")}</div>,
  });
}
