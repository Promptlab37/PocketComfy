import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Check, ChevronLeft, ChevronRight, Download, ImageIcon, ListChecks, Play, RefreshCw, ServerOff, Trash2, Undo2, X } from "lucide-react";
import { adresaObrazku, nactiHistorii, nactiVystupy } from "../api/comfy";
import { nactiSouboryGalerie, obnovitDoGalerie, smazatZGalerie } from "../api/galerie";
import type { ObrazekVystupu } from "../api/jadro";
import { nactiStavServeru } from "../api/server";
import { Chyba, Karta, Tlacitko } from "../ui/prvky";
import { useDialog } from "../ui/dialog";
import { DoKaret } from "../ui/DoKaret";
import { SpustitComfy } from "../ui/Sluzby";
import { t, tn } from "../i18n";

const OBRAZEK = /\.(png|jpe?g|webp)$/i;
const VIDEO = /\.(mp4|webm|mov|mkv)$/i;
const PO_STRANCE = 60;

type Filtr = "vse" | "obrazky" | "videa";

interface Polozka {
  soubor: ObrazekVystupu;
  video: boolean;
  zadani: string | null;
}

const POLE_ZADANI = ["text", "prompt", "prompt_override", "custom_prompt"];

function zadaniZGrafu(graf: Record<string, { class_type: string; inputs: Record<string, unknown>; _meta?: { title?: string } }>): string | null {
  let nej: string | null = null;
  for (const uzel of Object.values(graf)) {
    if (!uzel || typeof uzel.inputs !== "object" || uzel.inputs === null) continue;
    if (/negativ/i.test(`${uzel["_meta"]?.title ?? ""} ${uzel.class_type ?? ""}`)) continue;
    for (const pole of POLE_ZADANI) {
      const hodnota = uzel.inputs[pole];
      if (typeof hodnota !== "string") continue;
      const text = hodnota.trim();
      if (text.length < 4 || !/\p{L}{2}/u.test(text)) continue;
      if (!nej || text.length > nej.length) nej = text;
    }
  }
  return nej;
}

const klicSouboru = (o: ObrazekVystupu) => `${o.subfolder ?? ""}/${o.filename}`;
const cestaSouboru = (o: ObrazekVystupu) => (o.subfolder ? `${o.subfolder}/${o.filename}` : o.filename);

function adresaSouboru(o: ObrazekVystupu, video: boolean, nahled: boolean): string {
  return adresaObrazku(o, nahled && !video);
}

const SOUBEZNE = 3;
let bezi = 0;
const fronta: (() => void)[] = [];
function vratSlot() {
  bezi = Math.max(0, bezi - 1);
  for (let volno = SOUBEZNE - bezi; volno > 0 && fronta.length; volno = SOUBEZNE - bezi) fronta.shift()?.();
}

function Nahled({ src, video, alt, onError }: { src: string; video: boolean; alt: string; onError: () => void }) {
  const [prvek, setPrvek] = useState<HTMLElement | null>(null);
  const [adresa, setAdresa] = useState<string | null>(null);
  const drzim = useRef(false);

  const pust = useCallback(() => {
    if (drzim.current) {
      drzim.current = false;
      vratSlot();
    }
  }, []);

  useEffect(() => {
    if (!prvek || adresa) return;
    let zruseno = false;
    const dostal = () => {
      if (zruseno) return;
      bezi++;
      drzim.current = true;
      setAdresa(src);
    };
    const pozorovatel = new IntersectionObserver(
      (zaznamy) => {
        if (!zaznamy.some((z) => z.isIntersecting)) return;
        pozorovatel.disconnect();
        if (bezi < SOUBEZNE) dostal();
        else fronta.push(dostal);
      },
      { rootMargin: "200px" },
    );
    pozorovatel.observe(prvek);
    return () => {
      zruseno = true;
      pozorovatel.disconnect();
    };
  }, [prvek, adresa, src]);

  useEffect(() => pust, [pust]);

  useEffect(() => {
    if (!video || !adresa || !(prvek instanceof HTMLVideoElement)) return;
    const dlazdice = prvek.closest("button") ?? prvek;
    const hraj = () => void prvek.play().catch(() => undefined);
    const stuj = () => prvek.pause();
    dlazdice.addEventListener("pointerenter", hraj);
    dlazdice.addEventListener("pointerleave", stuj);
    dlazdice.addEventListener("pointercancel", stuj);
    dlazdice.addEventListener("focus", hraj);
    dlazdice.addEventListener("blur", stuj);
    return () => {
      dlazdice.removeEventListener("pointerenter", hraj);
      dlazdice.removeEventListener("pointerleave", stuj);
      dlazdice.removeEventListener("pointercancel", stuj);
      dlazdice.removeEventListener("focus", hraj);
      dlazdice.removeEventListener("blur", stuj);
    };
  }, [video, adresa, prvek]);

  if (video) {
    return (
      <video
        ref={setPrvek}
        src={adresa ?? undefined}
        muted
        loop
        playsInline
        preload="metadata"
        onLoadedMetadata={pust}
        onLoadedData={pust}
        onError={() => {
          pust();
          if (adresa) onError();
        }}
        className="aspect-square w-full bg-plocha1 object-cover"
      />
    );
  }
  return (
    <img
      ref={setPrvek}
      src={adresa ?? undefined}
      alt={adresa ? alt : ""}
      onLoad={pust}
      onError={() => {
        pust();
        if (adresa) onError();
      }}
      className="aspect-square w-full bg-plocha1 object-cover transition-transform duration-300 group-hover:scale-[1.03] [&:not([src])]:opacity-0"
    />
  );
}

function RamDetailu({ popis, onClose, children }: { popis: string; onClose: () => void; children: ReactNode }) {
  const kontejner = useRef<HTMLDivElement>(null);
  useDialog(kontejner, onClose);
  return (
    <div ref={kontejner} tabIndex={-1} className="fixed inset-0 z-40 flex flex-col bg-pozadi/95 outline-none backdrop-blur" role="dialog" aria-modal="true" aria-label={popis}>
      {children}
    </div>
  );
}

export function Galerie() {
  const serverGalerie = useQuery({ queryKey: ["galerie-server"], queryFn: nactiSouboryGalerie, refetchInterval: 15_000 });
  const lzeMazat = !!serverGalerie.data;
  const vystupy = useQuery({
    queryKey: ["galerie-vystupy"],
    queryFn: nactiVystupy,
    refetchInterval: 15_000,
    enabled: serverGalerie.isFetched && !serverGalerie.data,
  });
  const historie = useQuery({ queryKey: ["galerie"], queryFn: () => nactiHistorii(200), refetchInterval: 15_000 });
  const stavServeru = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const comfyDole = stavServeru.data ? !stavServeru.data.comfyZije : false;
  const [vybrano, setVybrano] = useState<number | null>(null);
  const [filtr, setFiltr] = useState<Filtr>("vse");
  const [pocet, setPocet] = useState(PO_STRANCE);

  const [chybejici, setChybejici] = useState<Set<string>>(() => new Set());
  const [vyber, setVyber] = useState(false);
  const [oznacene, setOznacene] = useState<Set<string>>(() => new Set());
  const [smazano, setSmazano] = useState<{ davka: string; klice: string[] } | null>(null);
  const [chybaMazani, setChybaMazani] = useState<string | null>(null);
  const casovac = useRef<number | undefined>(undefined);

  const { zadaniPodleSouboru, zHistorie } = useMemo(() => {
    const mapa = new Map<string, string>();
    const soubory: ObrazekVystupu[] = [];
    for (const z of Object.values(historie.data ?? {}).toReversed()) {
      const zadani = z.prompt?.[2] ? zadaniZGrafu(z.prompt[2]) : null;
      for (const vystup of Object.values(z.outputs ?? {})) {
        for (const [klic, hodnota] of Object.entries(vystup)) {
          if (klic === "text" || !Array.isArray(hodnota)) continue;
          for (const o of hodnota as ObrazekVystupu[]) {
            if (!o || typeof o.filename !== "string" || o.type !== "output") continue;
            soubory.push(o);
            if (zadani) mapa.set(`${o.subfolder ?? ""}/${o.filename}`, zadani);
          }
        }
      }
    }
    return { zadaniPodleSouboru: mapa, zHistorie: soubory };
  }, [historie.data]);

  const vsechny: Polozka[] = useMemo(() => {
    const zdroj: ObrazekVystupu[] = serverGalerie.data
      ? serverGalerie.data.map((s) => {
          const lomitko = s.soubor.lastIndexOf("/");
          return { filename: s.soubor.slice(lomitko + 1), subfolder: lomitko >= 0 ? s.soubor.slice(0, lomitko) : "", type: "output" };
        })
      : vystupy.data
        ? vystupy.data.map((nazev) => ({ filename: nazev, subfolder: "", type: "output" }))
        : zHistorie;
    const videno = new Set<string>();
    const vysledek: Polozka[] = [];
    for (const soubor of zdroj) {
      const video = VIDEO.test(soubor.filename);
      if (!video && !OBRAZEK.test(soubor.filename)) continue;
      const klic = klicSouboru(soubor);
      if (videno.has(klic) || chybejici.has(klic)) continue;
      videno.add(klic);
      vysledek.push({ soubor, video, zadani: zadaniPodleSouboru.get(klic) ?? null });
    }
    return vysledek;
  }, [serverGalerie.data, vystupy.data, zHistorie, zadaniPodleSouboru, chybejici]);

  const filtrovane = useMemo(
    () => vsechny.filter((p) => filtr === "vse" || (filtr === "videa" ? p.video : !p.video)),
    [vsechny, filtr],
  );
  const polozky = filtrovane.slice(0, pocet);

  useEffect(() => {
    if (vybrano === null) return;
    const klavesa = (e: KeyboardEvent) => {
      if (e.target instanceof HTMLVideoElement && (e.key === "ArrowRight" || e.key === "ArrowLeft")) return;
      if (e.key === "ArrowRight") setVybrano((v) => (v === null ? v : Math.min(polozky.length - 1, v + 1)));
      if (e.key === "ArrowLeft") setVybrano((v) => (v === null ? v : Math.max(0, v - 1)));
      if (e.key === "Delete" && lzeMazat) smazAktualni();
    };
    window.addEventListener("keydown", klavesa);
    return () => window.removeEventListener("keydown", klavesa);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [vybrano, polozky.length, lzeMazat]);

  const aktualni = vybrano !== null ? polozky[vybrano] : null;
  const pocetVidei = vsechny.filter((p) => p.video).length;
  const nacitani = serverGalerie.isFetching || vystupy.isFetching || historie.isFetching;
  const maVypis = serverGalerie.data != null || vystupy.data != null || historie.isSuccess;
  const nacitaSe = !maVypis && (serverGalerie.isPending || vystupy.fetchStatus === "fetching" || historie.isPending);
  const nedostupne = !maVypis && !nacitaSe;
  const schovej = (p: Polozka) => () => {
    if (!comfyDole) setChybejici((s) => new Set(s).add(klicSouboru(p.soubor)));
  };

  const obnovVypis = () => {
    void serverGalerie.refetch();
    void vystupy.refetch();
    void historie.refetch();
  };

  const smaz = async (cile: Polozka[]) => {
    if (!cile.length) return;
    setChybaMazani(null);
    try {
      const v = await smazatZGalerie(cile.map((p) => cestaSouboru(p.soubor)));
      const presunuto = new Set(v.presunuto);
      const klice = cile.filter((p) => presunuto.has(cestaSouboru(p.soubor))).map((p) => klicSouboru(p.soubor));
      setChybejici((s) => {
        const n = new Set(s);
        klice.forEach((k) => n.add(k));
        return n;
      });
      setOznacene(new Set());
      if (v.chyby.length) {
        setChybaMazani(
          tn(v.chyby.length, "Nepodařilo se odstranit {n} položku: {chyba}", "Nepodařilo se odstranit {n} položky: {chyba}", "Nepodařilo se odstranit {n} položek: {chyba}", {
            chyba: v.chyby[0].chyba,
          }),
        );
      }
      window.clearTimeout(casovac.current);
      setSmazano(v.davka ? { davka: v.davka, klice } : null);
      if (v.davka) casovac.current = window.setTimeout(() => setSmazano(null), 6000);
      void serverGalerie.refetch();
    } catch (e) {
      setChybaMazani((e as Error).message);
    }
  };

  const vrat = async () => {
    if (!smazano) return;
    window.clearTimeout(casovac.current);
    const { davka, klice } = smazano;
    setSmazano(null);
    try {
      const v = await obnovitDoGalerie(davka);
      setChybejici((s) => {
        const n = new Set(s);
        klice.forEach((k) => n.delete(k));
        return n;
      });
      if (v.chyby.length) setChybaMazani(t("Některé položky se nepodařilo vrátit: {chyba}", { chyba: v.chyby[0].chyba }));
      obnovVypis();
    } catch (e) {
      setChybaMazani((e as Error).message);
    }
  };

  const smazAktualni = () => {
    if (!aktualni) return;
    void smaz([aktualni]);
    setVybrano((v) => (v === null ? v : polozky.length <= 1 ? null : Math.min(v, polozky.length - 2)));
  };

  const prepniOznaceni = (p: Polozka) =>
    setOznacene((s) => {
      const n = new Set(s);
      const k = klicSouboru(p.soubor);
      if (n.has(k)) n.delete(k);
      else n.add(k);
      return n;
    });

  useEffect(() => () => window.clearTimeout(casovac.current), []);

  return (
    <div className="grid gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        {                                                                                         }
        <div className="inline-flex items-center gap-0.5 rounded-full border border-obrys bg-plocha2 p-1" role="tablist" aria-label={t("Druh")}>
          {(
            [
              ["vse", vsechny.length ? t("Vše ({pocet})", { pocet: vsechny.length }) : t("Vše")],
              ["obrazky", vsechny.length ? t("Obrázky ({pocet})", { pocet: vsechny.length - pocetVidei }) : t("Obrázky")],
              ["videa", vsechny.length ? t("Videa ({pocet})", { pocet: pocetVidei }) : t("Videa")],
            ] as [Filtr, string][]
          ).map(([hodnota, popis]) => (
            <button
              key={hodnota}
              type="button"
              onClick={() => {
                setFiltr(hodnota);
                setPocet(PO_STRANCE);
                setVybrano(null);
              }}
              role="tab"
              aria-selected={filtr === hodnota}
              className={`rounded-full px-3.5 py-1.5 text-[13px] font-semibold tabular-nums transition-colors ${
                filtr === hodnota ? "bg-plocha3 text-hi" : "text-mid hover:text-hi"
              }`}
            >
              {popis}
            </button>
          ))}
        </div>
        <div className="flex flex-wrap items-center gap-2">
          {vyber ? (
            <>
              <span className="text-xs text-mid">{t("Vybráno {pocet}", { pocet: oznacene.size })}</span>
              <button
                type="button"
                onClick={() => setOznacene(new Set(polozky.map((p) => klicSouboru(p.soubor))))}
                className="rounded-full border border-obrys px-3 py-1.5 text-xs font-semibold text-mid hover:text-hi"
              >
                {t("Vybrat zobrazené")}
              </button>
              <button
                type="button"
                disabled={oznacene.size === 0}
                onClick={() => void smaz(vsechny.filter((p) => oznacene.has(klicSouboru(p.soubor))))}
                className="inline-flex items-center gap-1.5 rounded-full border border-chyba/60 px-3 py-1.5 text-xs font-semibold text-chyba hover:bg-chyba/10 disabled:opacity-40"
              >
                <Trash2 size={14} /> {t("Smazat")}
              </button>
              <button
                type="button"
                onClick={() => {
                  setVyber(false);
                  setOznacene(new Set());
                }}
                className="rounded-full border border-obrys px-3 py-1.5 text-xs font-semibold text-mid hover:text-hi"
              >
                {t("Hotovo")}
              </button>
            </>
          ) : lzeMazat ? (
            <button
              type="button"
              onClick={() => setVyber(true)}
              className="inline-flex items-center gap-1.5 rounded-full border border-obrys px-3 py-1.5 text-xs font-semibold text-mid hover:text-hi"
            >
              <ListChecks size={14} /> {t("Vybrat")}
            </button>
          ) : null}
          <button
            type="button"
            onClick={obnovVypis}
            className="inline-flex items-center gap-1.5 rounded-full border border-obrys px-3 py-1.5 text-xs font-semibold text-mid hover:text-hi"
          >
            <RefreshCw size={14} className={nacitani ? "animate-spin" : ""} /> {t("Obnovit")}
          </button>
        </div>
      </div>
      <Chyba text={chybaMazani} />
      {nacitaSe ? (
        <div className="grid grid-cols-2 gap-2 sm:grid-cols-[repeat(auto-fill,minmax(190px,1fr))]" role="status" aria-label={t("Načítám galerii")}>
          {Array.from({ length: 12 }, (_, i) => (
            <div key={i} className="pulz aspect-square rounded-xl bg-plocha1" />
          ))}
        </div>
      ) : null}
      {nedostupne ? (
        <Karta className="grid justify-items-center gap-3 text-center">
          <ServerOff className="text-varovani" size={32} />
          <div className="text-[15px] font-semibold text-hi">{t("Galerii se nepodařilo načíst")}</div>
          <div className="max-w-md text-sm leading-relaxed text-mid">{t("Server ani ComfyUI teď neodpovídají. Tvoje obrázky a videa zůstávají na disku počítače.")}</div>
          <div className="flex flex-wrap items-center justify-center gap-3">
            <SpustitComfy />
            <Tlacitko mala druh="vedlejsi" onClick={obnovVypis}>
              <RefreshCw size={14} className={nacitani ? "animate-spin" : ""} /> {t("Zkusit znovu")}
            </Tlacitko>
          </div>
        </Karta>
      ) : null}
      {maVypis && comfyDole ? (
        <div className="flex flex-wrap items-center gap-x-4 gap-y-2 rounded-xl border border-varovani/40 bg-varovani/10 px-4 py-3 text-sm text-hi">
          <span className="min-w-0 flex-1">{t("ComfyUI neběží, proto se náhledy nenačtou a soubory nejdou otevřít.")}</span>
          <SpustitComfy />
        </div>
      ) : null}
      {maVypis && filtrovane.length === 0 ? (
        <Karta className="text-center">
          <ImageIcon className="mx-auto mb-3 text-low" size={36} />
          <div className="text-mid">
            {filtr === "videa" ? t("Zatím tu nejsou žádná videa.") : filtr === "obrazky" ? t("Zatím tu nejsou žádné obrázky.") : t("Zatím tu nic není. Co vygeneruješ, objeví se tady.")}
          </div>
        </Karta>
      ) : null}
      {                                                                                                           }
      <div className="grid grid-cols-2 gap-2 sm:grid-cols-[repeat(auto-fill,minmax(190px,1fr))]">
        {polozky.map((p, i) => (
          <button
            key={`${p.soubor.subfolder}/${p.soubor.filename}:${comfyDole ? "dole" : "bezi"}`}
            type="button"
            aria-label={p.video ? t("Video {soubor}", { soubor: p.soubor.filename }) : t("Obrázek {soubor}", { soubor: p.soubor.filename })}
            onClick={() => (vyber ? prepniOznaceni(p) : setVybrano(i))}
            className={`group relative overflow-hidden rounded-xl bg-plocha1 text-left ${
              vyber && oznacene.has(klicSouboru(p.soubor)) ? "ring-2 ring-primarni ring-offset-2 ring-offset-pozadi" : ""
            }`}
            title={p.zadani ?? p.soubor.filename}
          >
            {vyber ? (
              <span
                className={`absolute right-2 top-2 z-10 flex h-6 w-6 items-center justify-center rounded-full border-2 ${
                  oznacene.has(klicSouboru(p.soubor)) ? "vypln-cta border-transparent" : "border-na-zavoji/80 bg-zavoj/50"
                }`}
              >
                {oznacene.has(klicSouboru(p.soubor)) ? <Check size={14} /> : null}
              </span>
            ) : null}
            <Nahled
              src={p.video ? `${adresaSouboru(p.soubor, true, true)}#t=0.5` : adresaSouboru(p.soubor, false, true)}
              video={p.video}
              alt={p.soubor.filename}
              onError={schovej(p)}
            />
            {p.video ? (
              <span className="absolute left-2 top-2 grid h-6 w-6 place-items-center rounded-full bg-zavoj/60 text-na-zavoji" aria-hidden>
                <Play size={12} fill="currentColor" />
              </span>
            ) : null}
            <div className="pointer-events-none absolute inset-x-0 bottom-0 truncate bg-gradient-to-t from-zavoj/80 to-transparent px-2.5 pb-2 pt-6 text-xs font-medium text-na-zavoji opacity-0 transition-opacity group-hover:opacity-100 group-focus-visible:opacity-100">
              {p.soubor.filename}
            </div>
          </button>
        ))}
      </div>
      {filtrovane.length > polozky.length ? (
        <button
          type="button"
          onClick={() => setPocet((n) => n + PO_STRANCE)}
          className="mx-auto rounded-full border border-obrys px-5 py-2 text-sm font-semibold text-mid hover:text-hi"
        >
          {t("Načíst další ({pocet})", { pocet: filtrovane.length - polozky.length })}
        </button>
      ) : null}

      {aktualni ? (
        <RamDetailu popis={t("Náhled {soubor}", { soubor: aktualni.soubor.filename })} onClose={() => setVybrano(null)}>
          <div className="flex items-center justify-between gap-4 px-5 py-3">
            <div className="min-w-0">
              <div className="truncate font-kod text-xs text-low">{aktualni.soubor.filename}</div>
              {aktualni.zadani ? (
                <div className="mt-1 line-clamp-2 text-sm text-mid" title={aktualni.zadani}>
                  {aktualni.zadani}
                </div>
              ) : null}
            </div>
            <div className="flex shrink-0 items-center gap-2">
              {aktualni.video ? null : <DoKaret key={klicSouboru(aktualni.soubor)} soubor={aktualni.soubor} />}
              <a
                href={adresaSouboru(aktualni.soubor, aktualni.video, false)}
                download={aktualni.soubor.filename}
                className="inline-flex items-center gap-1.5 vypln-cta rounded-tlacitko px-4 py-2 text-sm font-bold"
              >
                <Download size={16} /> {t("Stáhnout")}
              </a>
              {lzeMazat ? (
                <button
                  type="button"
                  onClick={smazAktualni}
                  className="inline-flex items-center gap-1.5 rounded-full border border-chyba/60 px-4 py-2 text-sm font-bold text-chyba hover:bg-chyba/10"
                  title={t("Smazat (Delete)")}
                >
                  <Trash2 size={16} /> {t("Smazat")}
                </button>
              ) : null}
              <button
                type="button"
                onClick={() => setVybrano(null)}
                className="rounded-full border border-obrys p-2 text-mid hover:text-hi"
                title={t("Zavřít (Esc)")}
                aria-label={t("Zavřít náhled")}
              >
                <X size={18} />
              </button>
            </div>
          </div>
          <div className="relative flex min-h-0 flex-1 items-center justify-center px-14 pb-5">
            <button
              type="button"
              disabled={vybrano === 0}
              onClick={() => setVybrano((v) => (v === null ? v : v - 1))}
              className="absolute left-3 rounded-full border border-obrys p-2 text-mid hover:text-hi disabled:opacity-20"
              title={t("Předchozí (šipka vlevo)")}
              aria-label={t("Předchozí")}
            >
              <ChevronLeft size={22} />
            </button>
            {aktualni.video ? (
              <video
                key={aktualni.soubor.filename}
                src={adresaSouboru(aktualni.soubor, true, false)}
                controls
                autoPlay
                playsInline
                className="max-h-full max-w-full rounded-xl border border-obrys bg-zavoj"
              />
            ) : (
              <img
                src={adresaSouboru(aktualni.soubor, false, false)}
                alt={aktualni.soubor.filename}
                className="max-h-full max-w-full rounded-xl border border-obrys object-contain"
              />
            )}
            <button
              type="button"
              disabled={vybrano === polozky.length - 1}
              onClick={() => setVybrano((v) => (v === null ? v : v + 1))}
              className="absolute right-3 rounded-full border border-obrys p-2 text-mid hover:text-hi disabled:opacity-20"
              title={t("Další (šipka vpravo)")}
              aria-label={t("Další")}
            >
              <ChevronRight size={22} />
            </button>
          </div>
        </RamDetailu>
      ) : null}

      {smazano ? (
        <div className="fixed bottom-24 left-1/2 z-40 flex -translate-x-1/2 md:bottom-5 items-center gap-4 rounded-full border border-obrys bg-plocha1 px-5 py-2.5 shadow-lg">
          <span className="text-sm text-hi">
            {tn(smazano.klice.length, "Smazána {n} položka", "Smazány {n} položky", "Smazáno {n} položek")}
          </span>
          <button type="button" onClick={() => void vrat()} className="inline-flex items-center gap-1.5 whitespace-nowrap text-sm font-bold text-akcent hover:text-hi">
            <Undo2 size={16} /> {t("Vrátit")}
          </button>
        </div>
      ) : null}
    </div>
  );
}
