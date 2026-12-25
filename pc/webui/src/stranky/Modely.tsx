import { useState, type ReactNode } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router";
import { ArrowRight, Check, ChevronRight, Download, ExternalLink, HardDrive, KeyRound, ListOrdered, Pause, Play, Scale, Trash2, X } from "lucide-react";
import {
  ChybaStahovace,
  chybiVybranym,
  frontaZije,
  gb,
  gbChybiKartam,
  jeKartaWebu,
  KARTY_WEBU,
  prvniSpusteni,
  druhModelu,
  licenceKeStazeni,
  mbs,
  nactiModely,
  pokracovat,
  pozastavit,
  souhlasit,
  stahnout,
  stahnoutSluzbu,
  vybratKarty,
  vycistit,
  zbyva,
  zrusit,
  type KartaModelu,
  type PolozkaFronty,
  type PrehledModelu,
  type SluzbaModelu,
  type SouborModelu,
  type StavSouboru,
} from "../api/modely";
import { Chyba, Karta, Popisek, Tlacitko, Varovani } from "../ui/prvky";
import { t, tk, tn, tx, vetaServeru } from "../i18n";
import { nazevKarty, nazevLicence, nazevSluzbyModelu } from "../i18n/karty";
import { KARTY, NAHRADNI } from "../karty/karty";
import { nactiStavServeru, type StavServeru } from "../api/server";

const STAVY: Record<StavSouboru, string> = {
  hotovo: tk("hotovo"),
  chybi: tk("chybí"),
  ceka: tk("ve frontě"),
  bezi: tk("stahuje se"),
  pauza: tk("pozastaveno"),
  overuje: tk("ověřuje se"),
  chyba: tk("chyba"),
  soukromy: tk("dodat ručně"),
  souhlas: tk("čeká na souhlas"),
};

const BARVY: Record<StavSouboru, string> = {
  hotovo: "bg-ok",
  chybi: "bg-obrys",
  ceka: "bg-mid",
  bezi: "bg-primarni pulz",
  pauza: "bg-varovani",
  overuje: "bg-primarni pulz",
  chyba: "bg-chyba",
  soukromy: "bg-varovani",
  souhlas: "bg-varovani",
};

const AKTIVNI: StavSouboru[] = ["ceka", "bezi", "pauza", "overuje"];

function prepni(mnozina: Set<string>, id: string): Set<string> {
  const n = new Set(mnozina);
  if (n.has(id)) n.delete(id);
  else n.add(id);
  return n;
}

function procenta(stazeno: number, celkem: number | null): number {
  if (!celkem) return 0;
  return Math.min(100, Math.max(0, Math.round((stazeno / celkem) * 100)));
}

function popisStavu(m: SouborModelu): string {
  if (m.stav === "bezi" || m.stav === "pauza") return `${t(STAVY[m.stav])} ${procenta(m.stazeno, m.velikost)} %`;
  if (m.stav === "soukromy") return t("dodat ručně do složky {slozka}", { slozka: m.slozka });
  return t(STAVY[m.stav]);
}

function Zaskrtavatko({ zapnuto, onChange, popisek }: { zapnuto: boolean; onChange: () => void; popisek: string }) {
  return (
    <button
      type="button"
      role="checkbox"
      aria-checked={zapnuto}
      aria-label={popisek}
      onClick={onChange}
      className={
        "flex h-5 w-5 shrink-0 items-center justify-center rounded-md border transition-colors " +
        (zapnuto ? "vypln-cta border-transparent" : "border-obrys bg-plocha2 hover:border-primarni/60")
      }
    >
      {zapnuto ? <Check size={14} strokeWidth={3} /> : null}
    </button>
  );
}

function Stitek({ children }: { children: string }) {
  return (
    <span className="rounded-full border border-primarni/50 px-2 py-0.5 text-xs font-semibold text-akcent">
      {children}
    </span>
  );
}

const STAVOVE_STITKY = {
  ok: "bg-ok/12 text-ok",
  varovani: "bg-varovani/12 text-varovani",
  akcent: "bg-akcent/15 text-akcent",
  obrys: "text-varovani ring-1 ring-inset ring-varovani/45",
  klid: "bg-plocha3 text-mid",
} as const;

function StavStitek({ druh, children }: { druh: keyof typeof STAVOVE_STITKY; children: ReactNode }) {
  return (
    <span className={`inline-flex h-6 items-center gap-1.5 whitespace-nowrap rounded-full px-2.5 text-xs font-semibold tabular-nums ${STAVOVE_STITKY[druh]}`}>
      {children}
    </span>
  );
}

function vetaMaloMista(potreba: number, volno: number): string {
  return t("Na disku je volných jen {volno}, ke stažení je {potreba}. Uvolni místo, nebo uber karty.", { volno: gb(volno), potreba: gb(potreba) });
}

function nemaCoStahovat(k: KartaModelu): boolean {
  return k.nutne_celkem + k.volitelne_celkem === 0 && !k.sluzby.length;
}

function sjednotSluzby(p: PrehledModelu, server: StavServeru | undefined): PrehledModelu {
  if (!server?.higgs.nakonfigurovano || !p.sluzby) return p;
  const sluzby = Object.fromEntries(
    Object.entries(p.sluzby).map(([id, s]) => [id, (id === "higgs" || id === "whisper") && s.stav !== "hotovo" ? { ...s, stav: "hotovo" as const } : s]),
  );
  return { ...p, sluzby };
}

function mimoNabidku(k: KartaModelu): boolean {
  const web = KARTY.find((x) => x.id === k.id.toUpperCase());
  return !!web && !!NAHRADNI[web.id] && web.id !== "H3IMAGE";
}

const vNabidce = (k: KartaModelu) => (!k.skryta || k.id.toUpperCase() === "H3IMAGE") && !mimoNabidku(k);

const chybiNeco = (k: KartaModelu) => k.gb_chybi_nutne > 0 || k.nutne_hotovo < k.nutne_celkem;

export function Modely() {
  const klient = useQueryClient();
  const prehled = useQuery({
    queryKey: ["modely"],
    queryFn: nactiModely,
    retry: (pocet, e) => !(e instanceof ChybaStahovace && e.kod === 503) && pocet < 1,
    refetchInterval: (q) => (frontaZije(q.state.data) ? 2_000 : 10_000),
  });
  const server = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const [chybaAkce, setChybaAkce] = useState<string | null>(null);
  const [zprava, setZprava] = useState<string | null>(null);
  const [rozbalene, setRozbalene] = useState<Set<string>>(() => new Set());
  const [sVolbami, setSVolbami] = useState<Set<string>>(() => new Set());
  const [potvrzuje, setPotvrzuje] = useState<string | null>(null);
  const [prvniVyber, setPrvniVyber] = useState<Set<string>>(() => new Set(Object.values(KARTY_WEBU)));

  const mutace = useMutation<unknown, Error, () => Promise<unknown>>({
    mutationFn: (f) => f(),
    onError: (e) => setChybaAkce(e.message),
    onSuccess: () => setChybaAkce(null),
    onSettled: () => void klient.invalidateQueries({ queryKey: ["modely"] }),
  });
  const spust = (f: () => Promise<unknown>) => mutace.mutate(f);
  const ukazPreskocene = (v: { pridano: string[]; preskoceno: Record<string, string> }) => {
    const duvody = Object.entries(v.preskoceno);
    setZprava(v.pridano.length === 0 && duvody.length ? duvody.map(([s, proc]) => `${s}: ${proc}`).join("\n") : null);
  };
  const stahni = (p: { karty?: string[]; modely?: string[]; volitelne?: boolean }) => spust(async () => ukazPreskocene(await stahnout(p)));
  const stahniSluzbu = (id: string) => spust(async () => ukazPreskocene(await stahnoutSluzbu(id)));
  if (prehled.isError) {
    const e = prehled.error as Error;
    const vypnuto = e instanceof ChybaStahovace && e.kod === 503;
    return (
      <div className="grid gap-5">
        <h1 className="nadpis-stranky">{t("Modely")}</h1>
        <Karta>
          <div className="text-sm leading-relaxed text-mid">
            {vypnuto ? t("Stahování modelů je na tomhle serveru vypnuté. Modely je potřeba nakopírovat do složky ComfyUI ručně.") : e.message}
          </div>
        </Karta>
      </div>
    );
  }
  const p = prehled.data ? sjednotSluzby(prehled.data, server.data) : undefined;
  if (!p) {
    return (
      <div className="grid gap-5">
        <h1 className="nadpis-stranky">{t("Modely")}</h1>
        <Karta>
          <div className="text-sm text-low pulz">{t("Načítá se…")}</div>
        </Karta>
      </div>
    );
  }

  const viditelne = p.karty.filter((k) => vNabidce(k) && !nemaCoStahovat(k));
  const ostatni = p.karty.filter((k) => !vNabidce(k) && !nemaCoStahovat(k));
  const stahujeSe = frontaZije(p);
  const prvni = prvniSpusteni(p);
  const kartyWebu = p.karty.filter((k) => jeKartaWebu(k.id));
  const prvniKarty = kartyWebu.filter((k) => prvniVyber.has(k.id));
  const prvniGb = gbChybiKartam(p, prvniKarty.map((k) => k.id));
  const prvniLicence = prvniKarty.some((k) => k.licence.some((l) => !p.souhlasy.includes(l)));
  const prvniNevejdeSe = p.volno != null && prvniGb * 1e9 > p.volno;
  const sluzby = Object.values(p.sluzby ?? {});
  const vybrano = chybiVybranym(p);
  const nevejdeSe = p.volno != null && vybrano.gb * 1e9 > p.volno;
  const bezici = p.fronta.find((f) => f.stav === "bezi" || f.stav === "overuje");
  const ceka = p.fronta.filter((f) => f.stav === "ceka" || f.stav === "pauza").length;
  const rychlost = bezici ? p.modely[bezici.soubor]?.rychlost : null;
  const odhad = bezici && rychlost && bezici.celkem ? zbyva((bezici.celkem - bezici.stazeno) / rychlost) : "";
  const kVycisteni = p.fronta.some((f) => f.stav === "hotovo" || f.stav === "chyba");

  const radek = (k: KartaModelu) => (
    <RadekKarty
      key={k.id}
      stara={!vNabidce(k)}
      k={k}
      p={p}
      rozbalena={rozbalene.has(k.id)}
      naRozbalit={() => setRozbalene((s) => prepni(s, k.id))}
      volby={sVolbami.has(k.id)}
      naVolby={() => setSVolbami((s) => prepni(s, k.id))}
      potvrzuje={potvrzuje === k.id}
      naPotvrzovani={(ano) => setPotvrzuje(ano ? k.id : null)}
      probiha={mutace.isPending}
      volno={p.volno}
      nevejdeSeVybrane={nevejdeSe}
      naVybrat={() =>
        spust(async () => {
          await vybratKarty({ vybrat: [k.id] });
          ukazPreskocene(await stahnout({ karty: [k.id] }));
        })
      }
      naOdebrat={() => {
        setPotvrzuje(null);
        spust(() => vybratKarty({ odebrat: [k.id] }));
      }}
      naStahnout={(volitelne) => stahni({ karty: [k.id], volitelne })}
      naStahnoutSoubor={(soubor) => stahni({ modely: [soubor] })}
    />
  );

  return (
    <div className="mx-auto grid w-full max-w-[1500px] gap-5">
      <h1 className="nadpis-stranky">{t("Modely")}</h1>

      {prvni && kartyWebu.length ? (
        <Karta className="grid gap-4 border-primarni/40">
          <div>
            <div className="text-[15px] font-semibold text-hi">{t("Doporučený začátek")}</div>
            <div className="mt-1 text-sm leading-relaxed text-mid">
              {t("Doporučujeme začít těmihle kartami — jsou nejmenší a nejpoužívanější. Ostatní karty níže si stáhneš kdykoli později.")}
            </div>
          </div>
          <div className="grid gap-2">
            {kartyWebu.map((k) => (
              <div key={k.id} className="flex items-center gap-3">
                <Zaskrtavatko
                  zapnuto={prvniVyber.has(k.id)}
                  popisek={t("Stáhnout {nazev}", { nazev: nazevKarty(k.id, k.nazev) })}
                  onChange={() => setPrvniVyber((s) => prepni(s, k.id))}
                />
                <span className="text-sm font-semibold text-hi">{nazevKarty(k.id, k.nazev)}</span>
                <span className="text-xs tabular-nums text-low">{gb(k.gb_chybi_nutne * 1e9)}</span>
              </div>
            ))}
          </div>
          {prvniNevejdeSe && p.volno != null ? <div className="text-sm font-semibold text-chyba">{vetaMaloMista(prvniGb * 1e9, p.volno)}</div> : null}
          {prvniLicence ? <div className="text-sm text-varovani">{t("Nejdřív níže potvrď licence, které tyhle modely vyžadují.")}</div> : null}
          <div className="flex flex-wrap items-center gap-3">
            <Tlacitko
              disabled={mutace.isPending || !prvniKarty.length || prvniNevejdeSe || prvniLicence}
              onClick={() => stahni({ karty: prvniKarty.map((k) => k.id) })}
            >
              <Download size={16} /> {t("Stáhnout vybrané ({gb})", { gb: gb(prvniGb * 1e9) })}
            </Tlacitko>
            <span className="text-[13px] text-low">{t("Sdílené soubory se počítají jen jednou.")}</span>
          </div>
        </Karta>
      ) : null}

      {                                                                                               }
      <Karta className="grid gap-x-8 gap-y-5 md:grid-cols-[minmax(0,1.3fr)_minmax(0,1.3fr)_minmax(0,1fr)] md:[&>.bunka+.bunka]:border-l md:[&>.bunka+.bunka]:border-linka md:[&>.bunka+.bunka]:pl-8">
        <div className="bunka min-w-0">
          <Popisek className="mb-1.5 flex items-center gap-2">
            <HardDrive size={14} className="text-low" aria-hidden /> {t("Disk")}
          </Popisek>
          <div className="text-[15px] font-semibold tabular-nums text-hi">{t("volno {gb}", { gb: gb(p.volno) })}</div>
          <div className={"mt-0.5 text-[13px] leading-relaxed tabular-nums " + (nevejdeSe ? "font-bold text-chyba" : "text-mid")}>
            {t("stažené a stahované karty ještě potřebují {gb}", { gb: gb(vybrano.gb * 1e9) })}
          </div>
        </div>
        <div className="bunka min-w-0">
          <Popisek className="mb-1.5 flex items-center gap-2">
            <ListOrdered size={14} className="text-low" aria-hidden /> {t("Fronta")}
          </Popisek>
          <div className="text-[13px] leading-relaxed text-mid">
            {bezici ? (
              <>
                <span className="text-hi">
                  {bezici.stav === "overuje"
                    ? tx("ověřuje {soubor}", { soubor: <span className="break-all">{bezici.soubor}</span> })
                    : tx("stahuje {soubor}", { soubor: <span className="break-all">{bezici.soubor}</span> })}
                </span>
                {rychlost ? <span> · {mbs(rychlost)}</span> : null}
                {odhad ? <span> · {t("zbývá {cas}", { cas: odhad })}</span> : null}
              </>
            ) : p.pozastaveno ? (
              <span className="text-varovani">{t("pozastaveno")}</span>
            ) : (
              <span className="text-[15px] font-semibold text-hi">{t("nic se nestahuje")}</span>
            )}
            {ceka > 0 ? <span className="text-low"> · {t("čeká {pocet}", { pocet: ceka })}</span> : null}
          </div>
        </div>
        <div className="bunka min-w-0">
          <Popisek className="mb-1.5 flex items-center gap-2">
            <KeyRound size={14} className="text-low" aria-hidden /> {t("Tokeny Hugging Face a Civitai")}
          </Popisek>
          <Link to="/nastaveni/modely#tokeny" className="dotyk group/odkaz inline-flex items-center gap-1 text-sm font-semibold text-akcent hover:text-hi">
            {t("Zadat v Nastavení")}
            <ArrowRight size={14} className="transition-transform group-hover/odkaz:translate-x-0.5" aria-hidden />
          </Link>
        </div>
        {                                                                                 }
        {p.pozastaveno || stahujeSe ? (
          <div className="flex gap-2 md:col-span-3">
            {p.pozastaveno ? (
              <Tlacitko mala onClick={() => spust(pokracovat)} disabled={mutace.isPending}>
                <Play size={14} /> {t("Pokračovat")}
              </Tlacitko>
            ) : (
              <Tlacitko mala druh="vedlejsi" onClick={() => spust(pozastavit)} disabled={mutace.isPending}>
                <Pause size={14} /> {t("Pozastavit")}
              </Tlacitko>
            )}
          </div>
        ) : null}
        {nevejdeSe && p.volno != null ? (
          <div role="alert" className="rounded-vyber border border-chyba/40 bg-chyba/10 px-4 py-3 text-sm font-semibold text-hi md:col-span-3">
            {vetaMaloMista(vybrano.gb * 1e9, p.volno)}
          </div>
        ) : null}
      </Karta>

      <Chyba text={chybaAkce} />
      <Varovani text={zprava} />
      <LicenceKeSchvaleni p={p} probiha={mutace.isPending} naSouhlas={(lic) => spust(() => souhlasit(lic))} />

      {                                                                                              }
      <div className={`grid gap-5 ${p.fronta.length ? "lg:grid-cols-[minmax(0,1fr)_380px] 2xl:grid-cols-[minmax(0,1fr)_460px]" : ""}`}>
        <div className="grid content-start gap-5">
          <Karta>
            <div className="mb-3 grid gap-1.5 border-b border-linka pb-4">
              <h2 className="text-[17px] font-semibold text-hi">{t("Karty ({pocet})", { pocet: viditelne.length })}</h2>
              <p className="max-w-[90ch] text-[13px] leading-relaxed text-low">
                {t("„Stáhnout“ stáhne modely karty, „Smazat soubory“ je smaže z disku (vždy se nejdřív zeptá). Rozbalením uvidíš jednotlivé soubory. „Základní“ = karty, které instalace nabízí jako první.")}
              </p>
            </div>
            <div>{viditelne.map(radek)}</div>
          </Karta>
          {ostatni.length ? (
            <Karta>
              <div className="mb-3 grid gap-1.5 border-b border-linka pb-4">
                <h2 className="text-[17px] font-semibold text-hi">{t("Ostatní ({pocet})", { pocet: ostatni.length })}</h2>
                <p className="max-w-[90ch] text-[13px] leading-relaxed text-low">{t("Staré karty, místo kterých jsou teď novější — nestahuj je. Pokud máš některou staženou, uvolníš místo tlačítkem Smazat soubory.")}</p>
              </div>
              <div>{ostatni.map(radek)}</div>
            </Karta>
          ) : null}
          {sluzby.length ? (
            <Karta>
              <h2 className="mb-3 border-b border-linka pb-4 text-[17px] font-semibold text-hi">{t("Služby ({pocet})", { pocet: sluzby.length })}</h2>
              <div>
                {sluzby.map((s) => (
                  <RadekSluzby key={s.id} s={s} p={p} probiha={mutace.isPending} naStahnout={() => stahniSluzbu(s.id)} />
                ))}
              </div>
            </Karta>
          ) : null}
        </div>

        <Karta className={`order-first content-start lg:order-none lg:sticky lg:top-20 lg:self-start ${p.fronta.length ? "" : "hidden"}`}>
          <div className="mb-3 flex items-center justify-between gap-3">
            <Popisek>{t("Fronta ({pocet})", { pocet: p.fronta.length })}</Popisek>
            <Tlacitko mala druh="vedlejsi" onClick={() => spust(vycistit)} disabled={mutace.isPending || !kVycisteni}>
              {t("Vyčistit hotové")}
            </Tlacitko>
          </div>
          {p.fronta.length === 0 ? (
            <div className="text-sm text-low">{t("Nic se nestahuje.")}</div>
          ) : (
            <ul className="grid" aria-label={t("Fronta stahování")}>
              {p.fronta.map((f) => (
                <PolozkaFrontyRadek key={f.soubor} f={f} rychlost={p.modely[f.soubor]?.rychlost ?? null} probiha={mutace.isPending} naZrusit={() => spust(() => zrusit(f.soubor))} />
              ))}
            </ul>
          )}
        </Karta>
      </div>
    </div>
  );
}

function RadekKarty({
  stara,
  k,
  p,
  rozbalena,
  naRozbalit,
  volby,
  naVolby,
  potvrzuje,
  naPotvrzovani,
  probiha,
  volno,
  nevejdeSeVybrane,
  naVybrat,
  naOdebrat,
  naStahnout,
  naStahnoutSoubor,
}: {
  stara: boolean;
  volno: number | null;
  nevejdeSeVybrane: boolean;
  k: KartaModelu;
  p: PrehledModelu;
  rozbalena: boolean;
  naRozbalit: () => void;
  volby: boolean;
  naVolby: () => void;
  potvrzuje: boolean;
  naPotvrzovani: (ano: boolean) => void;
  probiha: boolean;
  naVybrat: () => void;
  naOdebrat: () => void;
  naStahnout: (volitelne: boolean) => void;
  naStahnoutSoubor: (soubor: string) => void;
}) {
  const soubory = Object.values(p.modely)
    .filter((m) => m.karty[k.id])
    .toSorted((a, b) => (a.karty[k.id] === b.karty[k.id] ? a.soubor.localeCompare(b.soubor) : a.karty[k.id] === "nutny" ? -1 : 1));
  const bezSouhlasu = licenceKeStazeni(p, k.id, volby);
  const keStazeni = soubory.filter(
    (m) => (m.karty[k.id] === "nutny" || volby) && (m.stav === "chybi" || m.stav === "chyba" || m.stav === "souhlas"),
  );
  const chybiGb = volby ? k.gb_chybi_vse : k.gb_chybi_nutne;
  const maloMista = volno != null && chybiGb > 0 && (chybiGb * 1e9 > volno || (nevejdeSeVybrane && k.vybrana));
  const nazev = nazevKarty(k.id, k.nazev);
  const maVolitelne = k.volitelne_celkem > 0;
  const nabidka = new Set(p.karty.filter(vNabidce).map((x) => x.id));
  const velikost = (seznam: typeof keStazeni) => seznam.reduce((soucet, m) => soucet + (m.velikost ?? 0), 0) / 1e9;
  const potrebuji = (m: (typeof keStazeni)[number]) => Object.keys(m.karty).filter((id) => id !== k.id && nabidka.has(id) && m.karty[id] === "nutny");
  const sdileneGb = velikost(keStazeni.filter((m) => potrebuji(m).length > 0));
  const vlastniGb = Math.max(0, velikost(keStazeni) - sdileneGb);
  const skupiny = new Map<string, { karty: string[]; b: number }>();
  for (const m of keStazeni) {
    const karty = potrebuji(m).toSorted();
    if (!karty.length) continue;
    const klic = karty.join(",");
    const sk = skupiny.get(klic) ?? { karty, b: 0 };
    sk.b += m.velikost ?? 0;
    skupiny.set(klic, sk);
  }
  const sdilene = [...skupiny.values()].toSorted((a, b) => b.b - a.b);
  const stazena = k.nutne_celkem > 0 && k.nutne_hotovo >= k.nutne_celkem;
  const zaskrtnuta = k.vybrana || stazena;
  const drziJine = new Set(
    p.karty.filter((x) => x.id !== k.id && (x.vybrana || (x.nutne_celkem > 0 && x.nutne_hotovo >= x.nutne_celkem))).map((x) => x.id),
  );
  const keSmazani = soubory.filter((m) => m.stav === "hotovo" && !m.soukromy && !Object.keys(m.karty).some((id) => drziJine.has(id)));
  const stahujeSe = soubory.some((m) => m.karty[k.id] === "nutny" && (m.stav === "ceka" || m.stav === "bezi" || m.stav === "overuje" || m.stav === "pauza"));
  const lzeStahnout = !stara && keStazeni.length > 0;

  const jenNepovinne = k.nutne_celkem === 0 && maVolitelne;
  return (
    <div className="border-t border-linka first:border-t-0">
      {                                                                                                 }
      <div className="flex flex-wrap items-center gap-x-3 gap-y-2 py-3">
        <button type="button" onClick={naRozbalit} aria-expanded={rozbalena} className="dotyk group/radek flex min-w-0 flex-auto flex-wrap items-center gap-x-2.5 gap-y-1.5 rounded-lg text-left">
          <ChevronRight size={16} className={"shrink-0 text-low transition-transform duration-200 group-hover/radek:text-hi " + (rozbalena ? "rotate-90" : "")} aria-hidden />
          <span className="text-[15px] font-semibold text-hi">{nazev}</span>
          {k.vychozi ? (
            <span title={t("Patří do základní sady, kterou instalace nabízí jako první.")}>
              <Stitek>{t("základní")}</Stitek>
            </span>
          ) : null}
          {stahujeSe ? (
            <StavStitek druh="akcent">
              <span className="pulz h-1.5 w-1.5 rounded-full bg-current" aria-hidden /> {t("Stahuje se")}
            </StavStitek>
          ) : stazena ? (
            <StavStitek druh="ok">
              <Check size={13} strokeWidth={2.5} aria-hidden /> {t("Stažená")}
            </StavStitek>
          ) : k.nutne_celkem === 0 ? (
            <StavStitek druh="klid">{maVolitelne ? t("Jen nepovinné modely") : t("Bez vlastních modelů")}</StavStitek>
          ) : (
            <StavStitek druh="varovani">{t("Chybí {gb}", { gb: gb(k.gb_chybi_nutne * 1e9) })}</StavStitek>
          )}
          {bezSouhlasu.length && !stazena ? (
            <StavStitek druh="obrys">
              <Scale size={12} aria-hidden /> {t("Čeká na licenci")}
            </StavStitek>
          ) : null}
        </button>
        <div className="flex flex-wrap items-center gap-2">
          {maVolitelne && !stara ? (
            <button
              type="button"
              aria-pressed={volby}
              onClick={naVolby}
              title={t("Ukáže i soubory, bez kterých karta funguje (další modely nebo doplňky na výběr).")}
              className={
                "dotyk inline-flex h-8 items-center whitespace-nowrap rounded-full border px-3.5 text-xs font-semibold transition-colors " +
                (volby ? "pilulka-vybrana" : "border-obrys text-mid hover:border-obrys-silny hover:bg-plocha3/50 hover:text-hi")
              }
            >
              {t("+ nepovinné soubory")}
            </button>
          ) : null}
          {                                                                                                  }
          {lzeStahnout && !stahujeSe ? (
            <Tlacitko
              mala
              disabled={probiha || bezSouhlasu.length > 0 || maloMista}
              title={maloMista ? t("Na disku není dost místa") : bezSouhlasu.length ? t("Nejdřív nahoře odsouhlas licenci.") : undefined}
              onClick={() => (zaskrtnuta || volby ? naStahnout(volby) : naVybrat())}
            >
              <Download size={14} />{" "}
              {volby
                ? t("Stáhnout i nepovinné ({gb})", { gb: gb(chybiGb * 1e9) })
                : zaskrtnuta
                  ? t("Stáhnout chybějící ({gb})", { gb: gb(chybiGb * 1e9) })
                  : t("Stáhnout ({gb})", { gb: gb(chybiGb * 1e9) })}
            </Tlacitko>
          ) : null}
          {zaskrtnuta ? (
            <Tlacitko mala druh="vedlejsi" className="border-transparent! font-semibold! text-mid! hover:border-obrys-silny! hover:text-hi!" disabled={probiha} onClick={() => naPotvrzovani(!potvrzuje)} title={t("Smaže soubory karty z disku; nejdřív se zeptá.")}>
              <Trash2 size={14} /> {t("Smazat soubory")}
            </Tlacitko>
          ) : null}
        </div>
      </div>

      {                                                                                                      }
      {POZNAMKA_KARTY[k.id] || jenNepovinne || (maloMista && volno != null) ? (
        <div className="-mt-1.5 grid gap-1 pb-3 pl-[26px] text-xs leading-relaxed">
          {POZNAMKA_KARTY[k.id] ? <div className="text-low">{t(POZNAMKA_KARTY[k.id])}</div> : null}
          {jenNepovinne ? (
            <div className="max-w-[70ch] text-low">{t("Každá metoda má vlastní model. Zapni „+ nepovinné soubory“, rozbal řádek a stáhni jen ten, který chceš používat.")}</div>
          ) : null}
          {maloMista && volno != null ? (
            <div className="font-semibold text-chyba">
              {t("Nevejde se: chybí {chybi}, na disku je volných {volno}.", { chybi: gb(chybiGb * 1e9), volno: gb(volno) })}
            </div>
          ) : null}
        </div>
      ) : null}

      {potvrzuje ? (
        <div className="mb-3 flex flex-wrap items-center gap-x-4 gap-y-2 rounded-vyber border border-chyba/40 bg-chyba/10 px-3.5 py-2.5 text-sm leading-relaxed">
          <span className="text-hi">
            {keSmazani.length
              ? tn(
                  keSmazani.length,
                  "Odebrat kartu a smazat z disku 1 soubor ({gb})? Soubory, které potřebují jiné stažené karty, zůstanou. Smazání nejde vrátit — modely by se musely stáhnout znovu.",
                  "Odebrat kartu a smazat z disku {n} soubory ({gb})? Soubory, které potřebují jiné stažené karty, zůstanou. Smazání nejde vrátit — modely by se musely stáhnout znovu.",
                  "Odebrat kartu a smazat z disku {n} souborů ({gb})? Soubory, které potřebují jiné stažené karty, zůstanou. Smazání nejde vrátit — modely by se musely stáhnout znovu.",
                  { gb: gb(keSmazani.reduce((s, m) => s + (m.velikost ?? 0), 0)) },
                )
              : t("Odebrat kartu? Z disku se nic nesmaže — všechny její soubory potřebují jiné stažené karty.")}
          </span>
          <div className="ml-auto flex gap-2">
            <Tlacitko mala druh="varovne" disabled={probiha} onClick={naOdebrat}>
              {keSmazani.length ? t("Smazat soubory") : t("Odebrat")}
            </Tlacitko>
            <Tlacitko mala druh="vedlejsi" onClick={() => naPotvrzovani(false)}>
              {t("Zpět")}
            </Tlacitko>
          </div>
        </div>
      ) : null}

      {rozbalena ? (
        <div className="vynor mb-3 grid gap-3 rounded-vyber border border-linka bg-plocha2/60 p-3.5 sm:ml-[26px] sm:p-4">
          {                                                                                      }
          <div className="grid gap-1 text-xs leading-relaxed text-mid">
            {k.nutne_celkem > 0 ? (
              <div className="tabular-nums">
                {k.nutne_hotovo >= k.nutne_celkem
                  ? t("staženo vše · {gb}", { gb: gb(k.gb_nutne * 1e9) })
                  : t("staženo {hotovo} z {celkem} souborů", { hotovo: k.nutne_hotovo, celkem: k.nutne_celkem })}
                {chybiGb > 0 ? <span className="text-varovani"> · {t("zbývá stáhnout {gb}", { gb: gb(chybiGb * 1e9) })}</span> : null}
              </div>
            ) : null}
            {sdileneGb > 0.05 && !stara ? (
              <div className="text-low">
                {t("Z toho: {casti}. Společné soubory se stáhnou jen jednou.", {
                  casti: [
                    ...sdilene.map((s) => t("{gb} společné {s}", { gb: gb(s.b), s: sKartami(s.karty) })),
                    ...(vlastniGb > 0.05 ? [t("{gb} jen pro tuhle kartu", { gb: gb(vlastniGb * 1e9) })] : []),
                  ].join("; "),
                })}
              </div>
            ) : null}
            {                                                                                                 }
            {bezSouhlasu.length ? (
              <div className="text-low">
                {t("Čeká na souhlas s licencí {licence}", { licence: bezSouhlasu.map((lic) => nazevLicence(lic, p.licence[lic]?.nazev ?? lic)).join(", ") })}
              </div>
            ) : null}
          </div>
          <ul className="grid border-t border-linka" aria-label={t("Soubory {nazev}", { nazev })}>
            {soubory.map((m) => (
              <li key={m.soubor} className="flex flex-wrap items-center gap-x-3 gap-y-1 border-b border-linka py-2 text-xs last:border-b-0 last:pb-0">
                <span className="flex min-w-0 basis-full items-center gap-2.5 sm:flex-1 sm:basis-auto">
                  <span className={`h-2 w-2 shrink-0 rounded-full ${BARVY[m.stav]}`} aria-hidden />
                  <span className="min-w-0 break-all font-kod text-hi">{m.soubor}</span>
                </span>
                {m.karty[k.id] === "volitelny" ? <span className="text-low">{t("volitelný")}</span> : null}
                <span className="tabular-nums text-low">{gb(m.velikost, 2)}</span>
                <span className={m.stav === "chyba" ? "text-chyba" : m.stav === "hotovo" ? "text-ok" : "text-mid"}>{popisStavu(m)}</span>
                {m.stav === "chybi" || m.stav === "chyba" ? (
                  <Tlacitko mala druh="vedlejsi" disabled={probiha} onClick={() => naStahnoutSoubor(m.soubor)} title={t("Stáhnout {nazev}", { nazev: m.soubor })}>
                    <Download size={12} /> {t("Stáhnout")}
                  </Tlacitko>
                ) : null}
              </li>
            ))}
          </ul>
        </div>
      ) : null}
    </div>
  );
}

const STAVY_SLUZEB: Record<SluzbaModelu["stav"], string> = { chybi: tk("chybí"), stahuje: tk("stahuje se"), castecne: tk("částečně"), hotovo: tk("nainstalováno") };

function RadekSluzby({
  s,
  p,
  probiha,
  naStahnout,
}: {
  s: SluzbaModelu;
  p: PrehledModelu;
  probiha: boolean;
  naStahnout: () => void;
}) {
  const lic = s.stav !== "hotovo" && s.licence && p.licence[s.licence]?.souhlas && !p.souhlasy.includes(s.licence) ? s.licence : null;
  const l = lic ? p.licence[lic] : null;
  const stitek = s.stav === "hotovo" ? "ok" : s.stav === "stahuje" ? "akcent" : s.stav === "castecne" ? "varovani" : "klid";
  return (
    <div className="border-t border-linka py-3 first:border-t-0">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
        <span className="flex min-w-0 flex-auto flex-wrap items-center gap-x-2.5 gap-y-1.5">
          <span className="text-[15px] font-semibold text-hi">{nazevSluzbyModelu(s.id, s.nazev)}</span>
          <StavStitek druh={stitek}>{t(STAVY_SLUZEB[s.stav])}</StavStitek>
        </span>
        <div className="text-xs tabular-nums text-mid">
          {s.znamo_souboru ? `${s.hotovo}/${s.znamo_souboru} · ` : ""}
          {gb(s.velikost)}
        </div>
        {s.rucne ? (
          s.stav === "hotovo" ? null : (
            <a href={s.rucne} target="_blank" rel="noreferrer" className="text-[13px] font-semibold text-akcent hover:text-hi">
              {t("Stáhnout ručně")}
            </a>
          )
        ) : (
          <Tlacitko mala disabled={probiha || !!lic || s.stav === "hotovo" || s.stav === "stahuje"} onClick={naStahnout} title={t("Stáhnout do {slozka}", { slozka: s.cil })}>
            <Download size={14} /> {t("Stáhnout")}
          </Tlacitko>
        )}
      </div>
      {s.rucne && s.stav !== "hotovo" ? (
        <div className="mt-1 text-[13px] leading-relaxed text-low">
          {tx("Tohle server zatím sám stáhnout neumí. Stáhni zip pro Windows x64 a rozbal ho do {slozka}.", {
            slozka: <span className="break-all font-kod text-mid">{s.cil}</span>,
          })}
        </div>
      ) : null}
      {lic ? <div className="mt-1 text-xs text-low">{t("Čeká na souhlas s licencí {licence}", { licence: nazevLicence(lic, l?.nazev ?? lic) })}</div> : null}
    </div>
  );
}

function sKartami(karty: string[]): string {
  const prvni = nazevKarty(karty[0], karty[0]);
  return karty.length > 1 ? tn(karty.length - 1, "s kartou {prvni} a 1 další", "s kartou {prvni} a {n} dalšími", "s kartou {prvni} a {n} dalšími", { prvni }) : t("s kartou {prvni}", { prvni });
}

const POZNAMKA_KARTY: Record<string, string> = {
  h3image: tk("Další model pro kartu Obrázek."),
  pisatel: tk("Místní model, který v kartě Film čte scénář a storyboard a píše prompty. Po stažení se zapne sám. Potřebuje grafiku s 24 GB."),
};

const ODKAZY_LICENCI: Record<string, string> = { "cc-by-nc": "https://creativecommons.org/licenses/by-nc/4.0/deed.cs" };

function LicenceKeSchvaleni({ p, probiha, naSouhlas }: { p: PrehledModelu; probiha: boolean; naSouhlas: (licence: string) => void }) {
  const kdo = new Map<string, string[]>();
  const pridej = (lic: string, nazev: string) => kdo.set(lic, [...(kdo.get(lic) ?? []), nazev]);
  for (const k of p.karty) {
    if (!vNabidce(k) || !chybiNeco(k)) continue;
    for (const lic of licenceKeStazeni(p, k.id)) pridej(lic, nazevKarty(k.id, k.nazev));
  }
  for (const s of Object.values(p.sluzby ?? {})) {
    if (s.stav !== "hotovo" && s.licence && p.licence[s.licence]?.souhlas && !p.souhlasy.includes(s.licence)) pridej(s.licence, nazevSluzbyModelu(s.id, s.nazev));
  }
  if (!kdo.size) return null;
  return (
    <Karta className="grid gap-4 border-varovani/35">
      <div className="flex items-start gap-3.5">
        <span className="grid h-10 w-10 shrink-0 place-items-center rounded-full bg-varovani/12 text-varovani" aria-hidden>
          <Scale size={18} />
        </span>
        <div className="min-w-0">
          <h2 className="text-[17px] font-semibold text-hi">{t("Licence ke schválení")}</h2>
          <p className="mt-0.5 text-sm leading-relaxed text-mid">{t("Bez souhlasu s licencí nejde stáhnout modely, které ji vyžadují.")}</p>
        </div>
      </div>
      <ul className="grid gap-3">
        {[...kdo].map(([lic, nazvy]) => {
          const l = p.licence[lic];
          const druhy = new Map<string, number>();
          for (const m of Object.values(p.modely)) {
            if (m.licence !== lic || m.stav === "hotovo") continue;
            if (!Object.entries(m.karty).some(([id, role]) => role === "nutny" && p.karty.some((x) => x.id === id && vNabidce(x)))) continue;
            const d = druhModelu(m);
            druhy.set(d, (druhy.get(d) ?? 0) + 1);
          }
          const modely = [...druhy].map(([d, n]) => (n > 1 ? tn(n, "{druh} (1 soubor)", "{druh} ({n} soubory)", "{druh} ({n} souborů)", { druh: t(d) }) : t(d)));
          const odkaz = l?.odkaz ?? ODKAZY_LICENCI[lic];
          return (
            <li key={lic} className="grid gap-3 rounded-vyber border border-linka bg-plocha2/60 p-4 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-start sm:gap-x-6">
              <div className="grid min-w-0 gap-2.5">
                <div className="text-[15px] font-semibold text-hi">{nazevLicence(lic, l?.nazev ?? lic)}</div>
                {                                                                   }
                <div className="flex flex-wrap items-center gap-1.5 text-xs text-low">
                  {tx("Potřebuje: {nazvy}", {
                    nazvy: (
                      <>
                        {nazvy.map((nazev) => (
                          <span key={nazev} className="inline-flex h-6 items-center rounded-full bg-plocha3 px-2.5 font-semibold text-mid">
                            {nazev}
                          </span>
                        ))}
                      </>
                    ),
                  })}
                </div>
                {modely.length ? <div className="text-xs leading-relaxed text-low">{t("Týká se: {modely}", { modely: modely.join(", ") })}</div> : null}
                {l?.mimo_uzemi?.length ? (
                  <p className="max-w-[80ch] border-l-2 border-varovani/50 pl-3 text-[13px] leading-relaxed text-mid">
                    {t("Máš od autora modelu licenci pro použití v Česku a EU (u MiniMax H3 od firmy MiniMax), nebo jsi mimo území {uzemi}? Pak klikni „Souhlasím“. Bez takové licence veřejná licence použití v Česku nedovoluje.", { uzemi: l.mimo_uzemi.join(", ") })}
                  </p>
                ) : null}
              </div>
              <div className="flex flex-wrap items-center gap-x-4 gap-y-2 sm:flex-col sm:items-end">
                <Tlacitko disabled={probiha} onClick={() => naSouhlas(lic)}>
                  <Check size={16} strokeWidth={2.5} /> {t("Souhlasím")}
                </Tlacitko>
                {odkaz ? (
                  <a href={odkaz} target="_blank" rel="noreferrer" className="dotyk inline-flex items-center gap-1 text-[13px] font-semibold text-akcent hover:text-hi">
                    {t("Text licence")} <ExternalLink size={12} />
                  </a>
                ) : null}
              </div>
            </li>
          );
        })}
      </ul>
    </Karta>
  );
}

function PolozkaFrontyRadek({
  f,
  rychlost,
  probiha,
  naZrusit,
}: {
  f: PolozkaFronty;
  rychlost: number | null;
  probiha: boolean;
  naZrusit: () => void;
}) {
  const pct = f.stav === "hotovo" ? 100 : procenta(f.stazeno, f.celkem);
  const aktivni = AKTIVNI.includes(f.stav);
  return (
    <li className="grid gap-1.5 border-t border-linka py-2.5 first:border-t-0">
      <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
        <span className="min-w-0 basis-full break-all font-kod text-xs text-hi sm:flex-1 sm:basis-auto">{f.soubor.replace(/^sluzba:[^:]+:/, "")}</span>
        <span className={f.stav === "chyba" ? "text-chyba" : f.stav === "hotovo" ? "text-ok" : "text-mid"}>
          {t(STAVY[f.stav])}
          {aktivni && f.stav !== "ceka" ? ` ${pct} %` : ""}
        </span>
        {f.stav === "ceka" || f.stav === "bezi" || f.stav === "pauza" ? (
          <Tlacitko mala druh="varovne" disabled={probiha} onClick={naZrusit} title={t("Zrušit {nazev}", { nazev: f.soubor })}>
            <X size={12} /> {t("Zrušit")}
          </Tlacitko>
        ) : null}
      </div>
      <div className="h-1.5 w-full overflow-hidden rounded-full bg-obrys">
        <div
          className={`h-full rounded-full transition-[width] duration-500 ${f.stav === "chyba" ? "bg-chyba" : f.stav === "pauza" ? "bg-varovani" : "bg-primarni"}`}
          style={{ width: `${pct}%` }}
        />
      </div>
      <div className="text-xs tabular-nums text-low">
        {gb(f.stazeno, 2)} / {gb(f.celkem, 2)}
        {f.stav === "bezi" && rychlost ? ` · ${mbs(rychlost)}` : ""}
      </div>
      {f.chyba ? <div className="text-xs text-chyba whitespace-pre-wrap">{vetaServeru(f)}</div> : null}
    </li>
  );
}
