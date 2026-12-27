import { useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Box, Check, ChevronLeft, ChevronRight, Download, ImageIcon, Layers, ListChecks, Music, Play, RefreshCw, ServerOff, Trash2, Undo2, X } from "lucide-react";
import { adresaObrazku, nactiHistorii, nactiVystupy } from "../api/comfy";
import {
  MAX_VYPISU,
  adresaNahledu,
  hledejVGalerii,
  nactiSouboryGalerie,
  nactiZadaniGalerie,
  obnovitDoGalerie,
  smazatZGalerie,
  srcsetNahledu,
  verzeSouboru,
  type SouborGalerie,
} from "../api/galerie";
import type { ObrazekVystupu } from "../api/jadro";
import { nactiStavServeru } from "../api/server";
import { Chyba, Karta, Tlacitko } from "../ui/prvky";
import { useDialog } from "../ui/dialog";
import { DoKaret } from "../ui/DoKaret";
import { SpustitComfy } from "../ui/Sluzby";
import { t, tk, tn } from "../i18n";
import { JE_MODEL_3D, useUlohy } from "../stav/ulohy";
import { NahledModelu3d, Prohlizec3d } from "../ui/NahledModelu3d";
import { KartaCiziUlohy } from "../ui/CiziUlohy";
import { JakToVzniklo } from "../ui/JakToVzniklo";
import { cestaKontroly, KontrolaVidea } from "../ui/KontrolaVidea";
import { useLocation } from "react-router";
import { SkrytaPlocha } from "../ui/SkryteVysledky";
import { useSkryto } from "../stav/soukromi";

const TEXT_MAZANI = tk("Smaže se z počítače, z webu i z appky. Kopie uložené do Fotek v telefonu zůstanou.");
const CIZICH_NAHORE = 4;

function CiziNahore() {
  const { ciziUlohy } = useUlohy();
  const [vse, setVse] = useState(false);
  const kotva = useLocation().hash;
  const ref = useRef<HTMLElement>(null);
  const ma = ciziUlohy.length > 0;
  useEffect(() => {
    if (kotva === "#cizi" && ma) ref.current?.scrollIntoView({ block: "start" });
  }, [kotva, ma]);
  if (!ma) return null;
  const aktivni = ciziUlohy.filter((u) => u.faze === "bezi" || u.faze === "ceka").length;
  const ukazat = vse ? ciziUlohy : ciziUlohy.slice(0, CIZICH_NAHORE);
  return (
    <section id="cizi" ref={ref} aria-label={t("Z mobilu a jiných zařízení")} className="grid scroll-mt-24 gap-3">
      <div className="flex flex-wrap items-baseline gap-x-4 gap-y-1">
        <h2 className="text-[15px] font-semibold text-hi">
          {aktivni ? t("Právě se generuje na jiných zařízeních") : t("Nedávno z mobilu a jiných zařízení")}
          <span className="ml-2 font-normal text-low">{ciziUlohy.length}</span>
        </h2>
        {ciziUlohy.length > CIZICH_NAHORE ? (
          <button type="button" onClick={() => setVse((v) => !v)} className="text-[13px] font-semibold text-akcent hover:text-hi">
            {vse ? t("Zobrazit méně") : t("Zobrazit všechny ({n})", { n: ciziUlohy.length })}
          </button>
        ) : null}
      </div>
      <div className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,260px),1fr))] items-start gap-4">
        {ukazat.map((u) => (
          <KartaCiziUlohy key={u.promptId} uloha={u} />
        ))}
      </div>
    </section>
  );
}

const OBRAZEK = /\.(png|jpe?g|webp)$/i;
const VIDEO = /\.(mp4|webm|mov|mkv)$/i;
const ZVUK = /\.(mp3|wav|flac|ogg|m4a|opus)$/i;
const PO_STRANCE = 60;

type Filtr = "vse" | "obrazky" | "videa" | "zvuky" | "modely";
type Druh = "obrazek" | "video" | "zvuk" | "3d";
const DRUH_FILTRU: Record<Exclude<Filtr, "vse">, Druh> = { obrazky: "obrazek", videa: "video", zvuky: "zvuk", modely: "3d" };
type Doba = "kdykoli" | "dnes" | "tyden" | "mesic";
const DOBY: [Doba, string][] = [
  ["kdykoli", tk("Kdykoli")],
  ["dnes", tk("Dnes")],
  ["tyden", tk("Posledních 7 dní")],
  ["mesic", tk("Posledních 30 dní")],
];

function odKdy(doba: Doba): number | null {
  if (doba === "kdykoli") return null;
  const ted = new Date();
  if (doba === "dnes") return new Date(ted.getFullYear(), ted.getMonth(), ted.getDate()).getTime() / 1000;
  return ted.getTime() / 1000 - (doba === "tyden" ? 7 : 30) * 86_400;
}

interface Polozka {
  soubor: ObrazekVystupu;
  video: boolean;
  druh: Druh;
  zadani: string | null;
  cas: number | null;
  velikost?: number;
  skupina?: string;
}

interface Dlazdice {
  klic: string;
  polozky: Polozka[];
}

const KLIC_SESKUPENI = "pocketcomfy.galerie.seskupit";
function nactiSeskupeni(): boolean {
  try {
    return localStorage.getItem(KLIC_SESKUPENI) !== "0";
  } catch {
    return true;
  }
}

const pulnoc = (x: Date) => new Date(x.getFullYear(), x.getMonth(), x.getDate()).getTime();

function nazevDne(cas: number | null): string {
  if (cas === null) return "";
  const d = new Date(cas * 1000);
  const ted = new Date();
  const rozdil = Math.round((pulnoc(ted) - pulnoc(d)) / 86_400_000);
  if (rozdil === 0) return t("Dnes");
  if (rozdil === 1) return t("Včera");
  return d.toLocaleDateString(undefined, {
    weekday: "long",
    day: "numeric",
    month: "long",
    ...(d.getFullYear() !== ted.getFullYear() ? { year: "numeric" } : {}),
  });
}

function klicDne(cas: number | null): string {
  if (cas === null) return "";
  const d = new Date(cas * 1000);
  return `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
}

function popisDlazdice(p: Polozka): string {
  if (p.zadani) return p.zadani;
  if (p.cas) return new Date(p.cas * 1000).toLocaleString(undefined, { day: "numeric", month: "numeric", hour: "2-digit", minute: "2-digit" });
  return p.soubor.filename;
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

function druhSouboru(nazev: string): Druh | null {
  if (VIDEO.test(nazev)) return "video";
  if (OBRAZEK.test(nazev)) return "obrazek";
  if (ZVUK.test(nazev)) return "zvuk";
  if (JE_MODEL_3D.test(nazev)) return "3d";
  return null;
}

function polozkyServeru(soubory: SouborGalerie[], zadani: Map<string, string>, chybejici: Set<string>): Polozka[] {
  const vysledek: Polozka[] = [];
  for (const s of soubory) {
    const lomitko = s.soubor.lastIndexOf("/");
    const soubor: ObrazekVystupu = { filename: s.soubor.slice(lomitko + 1), subfolder: lomitko >= 0 ? s.soubor.slice(0, lomitko) : "", type: "output" };
    const druh = druhSouboru(soubor.filename);
    const klic = klicSouboru(soubor);
    if (!druh || chybejici.has(klic)) continue;
    vysledek.push({ soubor, video: druh === "video", druh, zadani: s.zadani ?? zadani.get(klic) ?? null, cas: s.cas, velikost: s.velikost, skupina: s.skupina });
  }
  return vysledek;
}
const cestaSouboru = (o: ObrazekVystupu) => (o.subfolder ? `${o.subfolder}/${o.filename}` : o.filename);

function adresaSouboru(o: ObrazekVystupu, video: boolean, nahled: boolean): string {
  return adresaObrazku(o, nahled && !video);
}

const SOUBEZNE = 8;
let bezi = 0;
const fronta: (() => void)[] = [];
function vratSlot() {
  bezi = Math.max(0, bezi - 1);
  for (let volno = SOUBEZNE - bezi; volno > 0 && fronta.length; volno = SOUBEZNE - bezi) fronta.shift()?.();
}

const SIZES_DLAZDICE = "(min-width: 640px) 240px, 50vw";
const SIZES_MALE = "(min-width: 640px) 120px, 25vw";

function Nahled({ p, zeServeru, onError, sizes = SIZES_DLAZDICE }: { p: Polozka; zeServeru: boolean; onError: () => void; sizes?: string }) {
  const [prvek, setPrvek] = useState<HTMLElement | null>(null);
  const [smi, setSmi] = useState(false);
  const [zalozni, setZalozni] = useState(!zeServeru);
  const [hraje, setHraje] = useState(false);
  const drzim = useRef(false);
  const rel = cestaSouboru(p.soubor);

  const pust = useCallback(() => {
    if (drzim.current) {
      drzim.current = false;
      vratSlot();
    }
  }, []);

  useEffect(() => {
    if (!prvek || smi) return;
    let zruseno = false;
    const dostal = () => {
      if (zruseno) return;
      bezi++;
      drzim.current = true;
      setSmi(true);
    };
    const pozorovatel = new IntersectionObserver(
      (zaznamy) => {
        if (!zaznamy.some((z) => z.isIntersecting)) return;
        pozorovatel.disconnect();
        if (bezi < SOUBEZNE) dostal();
        else fronta.push(dostal);
      },
      { rootMargin: "300px" },
    );
    pozorovatel.observe(prvek);
    return () => {
      zruseno = true;
      pozorovatel.disconnect();
    };
  }, [prvek, smi]);

  useEffect(() => pust, [pust]);

  useEffect(() => {
    if (!p.video || !prvek) return;
    const dlazdice = prvek.closest("button") ?? prvek;
    const hraj = () => setHraje(true);
    const stuj = () => setHraje(false);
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
  }, [p.video, prvek]);

  useEffect(() => {
    if (!(prvek instanceof HTMLVideoElement)) return;
    if (hraje) void prvek.play().catch(() => undefined);
    else prvek.pause();
  }, [hraje, prvek]);

  const chyba = () => {
    pust();
    if (!smi) return;
    if (!zalozni) setZalozni(true);
    else onError();
  };

  if (p.video && zalozni) {
    return (
      <video
        ref={setPrvek}
        src={smi ? `${adresaSouboru(p.soubor, true, true)}#t=0.5` : undefined}
        muted
        loop
        playsInline
        preload="metadata"
        onLoadedMetadata={pust}
        onLoadedData={pust}
        onError={chyba}
        className="aspect-square w-full bg-plocha1 object-cover"
      />
    );
  }
  return (
    <span ref={setPrvek} className="relative block aspect-square w-full bg-plocha1">
      <img
        src={!smi ? undefined : zalozni ? adresaSouboru(p.soubor, false, true) : adresaNahledu(rel, 384, verzeSouboru(p.cas, p.velikost))}
        srcSet={smi && !zalozni ? srcsetNahledu(rel, verzeSouboru(p.cas, p.velikost)) : undefined}
        sizes={smi && !zalozni ? sizes : undefined}
        alt={smi ? p.soubor.filename : ""}
        decoding="async"
        onLoad={pust}
        onError={chyba}
        className="absolute inset-0 h-full w-full object-cover transition-transform duration-300 group-hover:scale-[1.03] [&:not([src])]:opacity-0"
      />
      {p.video && hraje ? (
        <video
          src={adresaSouboru(p.soubor, true, false)}
          muted
          loop
          playsInline
          autoPlay
          preload="auto"
          className="absolute inset-0 h-full w-full object-cover"
        />
      ) : null}
    </span>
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
  if (!useSkryto()) return <ObsahGalerie />;
  return (
    <div className="grid gap-5">
      <h1 className="nadpis-stranky">{t("Galerie")}</h1>
      <SkrytaPlocha />
    </div>
  );
}

function ObsahGalerie() {
  const serverGalerie = useQuery({ queryKey: ["galerie-server"], queryFn: nactiSouboryGalerie, refetchInterval: 15_000 });
  const lzeMazat = !!serverGalerie.data;
  const vystupy = useQuery({
    queryKey: ["galerie-vystupy"],
    queryFn: nactiVystupy,
    refetchInterval: 15_000,
    enabled: serverGalerie.isFetched && !serverGalerie.data,
  });
  const historie = useQuery({ queryKey: ["galerie"], queryFn: () => nactiHistorii(200), refetchInterval: 15_000 });
  const zadaniPng = useQuery({
    queryKey: ["galerie-zadani"],
    queryFn: nactiZadaniGalerie,
    retry: false,
    refetchInterval: (q) => (q.state.data && !q.state.data.hotovo ? 4_000 : 60_000),
  });
  const stavServeru = useQuery({ queryKey: ["stav-serveru"], queryFn: nactiStavServeru, refetchInterval: 10_000, retry: 1 });
  const comfyDole = stavServeru.data ? !stavServeru.data.comfyZije : false;
  const [detail, setDetail] = useState<{ seznam: Polozka[]; index: number; sada: boolean } | null>(null);
  const [seskupit, setSeskupit] = useState(nactiSeskupeni);
  const prepniSeskupeni = (ano: boolean) => {
    setSeskupit(ano);
    setPocet(PO_STRANCE);
    try {
      localStorage.setItem(KLIC_SESKUPENI, ano ? "1" : "0");
    } catch {
    }
  };
  const [filtr, setFiltr] = useState<Filtr>("vse");
  const [doba, setDoba] = useState<Doba>("kdykoli");
  const [hledat, setHledat] = useState("");
  const [pocet, setPocet] = useState(PO_STRANCE);
  const [hledatOdlozene, setHledatOdlozene] = useState("");
  useEffect(() => {
    const c = window.setTimeout(() => setHledatOdlozene(hledat.trim()), 350);
    return () => window.clearTimeout(c);
  }, [hledat]);
  const od = odKdy(doba);
  const filtrAktivni = !!hledatOdlozene || od !== null;
  const hledani = useQuery({
    queryKey: ["galerie-hledani", hledatOdlozene, doba],
    queryFn: () => hledejVGalerii(hledatOdlozene, od),
    enabled: filtrAktivni && !!serverGalerie.data,
    retry: false,
    refetchInterval: (q) => (q.state.data && !q.state.data.zadaniHotovo ? 5_000 : 30_000),
  });

  const [chybejici, setChybejici] = useState<Set<string>>(() => new Set());
  const [vyber, setVyber] = useState(false);
  const [oznacene, setOznacene] = useState<Set<string>>(() => new Set());
  const [smazano, setSmazano] = useState<{ davka: string; klice: string[] } | null>(null);
  const [chybaMazani, setChybaMazani] = useState<string | null>(null);
  const casovac = useRef<number | undefined>(undefined);
  const videoDetailu = useRef<HTMLVideoElement>(null);

  const { zadaniPodleSouboru, zHistorie, ulohaPodleSouboru } = useMemo(() => {
    const mapa = new Map<string, string>();
    const ulohy = new Map<string, string>();
    const soubory: ObrazekVystupu[] = [];
    for (const [promptId, z] of Object.entries(historie.data ?? {}).toReversed()) {
      const zadani = z.prompt?.[2] ? zadaniZGrafu(z.prompt[2]) : null;
      for (const vystup of Object.values(z.outputs ?? {})) {
        for (const [klic, hodnota] of Object.entries(vystup)) {
          if (klic === "text" || !Array.isArray(hodnota)) continue;
          for (const o of hodnota as ObrazekVystupu[]) {
            if (!o || typeof o.filename !== "string" || o.type !== "output") continue;
            soubory.push(o);
            if (zadani) mapa.set(`${o.subfolder ?? ""}/${o.filename}`, zadani);
            ulohy.set(`${o.subfolder ?? ""}/${o.filename}`, promptId);
          }
        }
      }
    }
    for (const [cesta, zadani] of Object.entries(zadaniPng.data?.zadani ?? {})) {
      const klic = cesta.includes("/") ? cesta : `/${cesta}`;
      if (!mapa.has(klic)) mapa.set(klic, zadani);
    }
    return { zadaniPodleSouboru: mapa, zHistorie: soubory, ulohaPodleSouboru: ulohy };
  }, [historie.data, zadaniPng.data]);

  const vsechny: Polozka[] = useMemo(() => {
    if (serverGalerie.data) return polozkyServeru(serverGalerie.data.soubory, zadaniPodleSouboru, chybejici);
    const zdroj: ObrazekVystupu[] = vystupy.data ? vystupy.data.map((nazev) => ({ filename: nazev, subfolder: "", type: "output" })) : zHistorie;
    const videno = new Set<string>();
    const vysledek: Polozka[] = [];
    for (const soubor of zdroj) {
      const druh = druhSouboru(soubor.filename);
      if (!druh) continue;
      const klic = klicSouboru(soubor);
      if (videno.has(klic) || chybejici.has(klic)) continue;
      videno.add(klic);
      vysledek.push({ soubor, video: druh === "video", druh, zadani: zadaniPodleSouboru.get(klic) ?? null, cas: null });
    }
    return vysledek;
  }, [serverGalerie.data, vystupy.data, zHistorie, zadaniPodleSouboru, chybejici]);

  const zuzene = useMemo(() => {
    if (!filtrAktivni) return null;
    if (hledani.data) return polozkyServeru(hledani.data.soubory, zadaniPodleSouboru, chybejici);
    if (hledani.isPending && serverGalerie.data) return null;
    const slova = hledatOdlozene.toLowerCase();
    return vsechny.filter(
      (p) =>
        (od === null || (p.cas !== null && p.cas >= od)) &&
        (!slova || `${p.zadani ?? ""} ${p.soubor.subfolder ?? ""}/${p.soubor.filename}`.toLowerCase().includes(slova)),
    );
  }, [filtrAktivni, hledani.data, hledani.isPending, serverGalerie.data, zadaniPodleSouboru, chybejici, vsechny, od, hledatOdlozene]);
  const hledaSe = filtrAktivni && hledani.isFetching && !hledani.data;
  const filtrovane = useMemo(
    () => (hledaSe ? [] : (zuzene ?? vsechny)).filter((p) => filtr === "vse" || p.druh === DRUH_FILTRU[filtr]),
    [hledaSe, zuzene, vsechny, filtr],
  );
  const dlazdice: Dlazdice[] = useMemo(() => {
    const vysledek: Dlazdice[] = [];
    const sady = new Map<string, Dlazdice>();
    for (const p of filtrovane) {
      const k = klicSouboru(p.soubor);
      if (seskupit && p.skupina) {
        const sada = sady.get(p.skupina);
        if (sada) {
          sada.polozky.push(p);
          continue;
        }
        const nova = { klic: `sada:${p.skupina}`, polozky: [p] };
        sady.set(p.skupina, nova);
        vysledek.push(nova);
      } else vysledek.push({ klic: k, polozky: [p] });
    }
    return vysledek;
  }, [filtrovane, seskupit]);
  const zobrazene = dlazdice.slice(0, pocet);
  const polozky = useMemo(() => zobrazene.flatMap((d) => d.polozky), [zobrazene]);
  const dny = useMemo(() => {
    const vysledek: { klic: string; nazev: string; dlazdice: Dlazdice[] }[] = [];
    for (const d of zobrazene) {
      const k = klicDne(d.polozky[0].cas);
      const posledni = vysledek.at(-1);
      if (posledni && posledni.klic === k) posledni.dlazdice.push(d);
      else vysledek.push({ klic: k, nazev: nazevDne(d.polozky[0].cas), dlazdice: [d] });
    }
    return vysledek;
  }, [zobrazene]);
  const zeServeru = !!serverGalerie.data;

  const posun = (o: number) => setDetail((d) => (d ? { ...d, index: Math.max(0, Math.min(d.seznam.length - 1, d.index + o)) } : d));

  useEffect(() => {
    if (detail === null) return;
    const klavesa = (e: KeyboardEvent) => {
      if (e.target instanceof HTMLVideoElement && (e.key === "ArrowRight" || e.key === "ArrowLeft")) return;
      if (e.key === "ArrowRight") posun(1);
      if (e.key === "ArrowLeft") posun(-1);
      if (e.key === "Delete" && lzeMazat) smazAktualni();
    };
    window.addEventListener("keydown", klavesa);
    return () => window.removeEventListener("keydown", klavesa);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [detail, lzeMazat]);

  const aktualni = detail ? (detail.seznam[detail.index] ?? null) : null;
  const poctyServeru = filtrAktivni ? (hledani.data?.pocty ?? null) : (serverGalerie.data?.pocty ?? null);
  const spocitej = (druh: Druh) => (poctyServeru ? (poctyServeru[druh] ?? 0) : (zuzene ?? vsechny).filter((p) => p.druh === druh).length);
  const pocetObrazku = spocitej("obrazek");
  const pocetVidei = spocitej("video");
  const pocetZvuku = spocitej("zvuk");
  const pocetModelu = spocitej("3d");
  const naStropu = !filtrAktivni && !poctyServeru && (serverGalerie.data?.soubory.length ?? 0) >= MAX_VYPISU;
  const pocetText = (n: number) => (naStropu ? `${n}+` : String(n));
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
    setDetail((d) => {
      if (!d) return d;
      const seznam = d.seznam.filter((_, i) => i !== d.index);
      return seznam.length ? { ...d, seznam, index: Math.min(d.index, seznam.length - 1) } : null;
    });
  };

  const smazSadu = () => {
    if (!detail?.sada) return;
    void smaz(detail.seznam);
    setDetail(null);
  };

  const otevri = (d: Dlazdice) => {
    if (d.polozky.length > 1) setDetail({ seznam: d.polozky, index: 0, sada: true });
    else setDetail({ seznam: polozky, index: Math.max(0, polozky.indexOf(d.polozky[0])), sada: false });
  };

  const prepniDlazdici = (d: Dlazdice) =>
    setOznacene((s) => {
      const n = new Set(s);
      const klice = d.polozky.map((p) => klicSouboru(p.soubor));
      const vse = klice.every((k) => n.has(k));
      klice.forEach((k) => (vse ? n.delete(k) : n.add(k)));
      return n;
    });

  useEffect(() => () => window.clearTimeout(casovac.current), []);

  return (
    <div className="grid gap-5">
      <div>
        <h1 className="nadpis-stranky">{t("Galerie")}</h1>
        <p className="mt-1 text-sm leading-relaxed text-mid">{t("Všechny obrázky, videa a zvuky, které jsi vytvořil. Klikni na náhled — zvětší se a půjde stáhnout.")}</p>
      </div>
      <CiziNahore />
      <div className="flex flex-wrap items-center justify-between gap-3">
        {                                                                                         }
        <div className="flex w-full items-center gap-0.5 rounded-full border border-obrys bg-plocha2 p-1 sm:inline-flex sm:w-auto" role="tablist" aria-label={t("Druh")}>
          {(
            [
              ["vse", vsechny.length ? t("Vše ({pocet})", { pocet: pocetText(pocetObrazku + pocetVidei + pocetZvuku + pocetModelu) }) : t("Vše"), t("Vše")],
              ["obrazky", vsechny.length ? t("Obrázky ({pocet})", { pocet: pocetText(pocetObrazku) }) : t("Obrázky"), t("Obrázky")],
              ["videa", vsechny.length ? t("Videa ({pocet})", { pocet: pocetText(pocetVidei) }) : t("Videa"), t("Videa")],
              ["zvuky", vsechny.length ? t("Zvuky ({pocet})", { pocet: pocetText(pocetZvuku) }) : t("Zvuky"), t("Zvuky")],
              ...(pocetModelu || filtr === "modely" ? [["modely", t("3D ({pocet})", { pocet: pocetText(pocetModelu) }), t("3D")]] : []),
            ] as [Filtr, string, string][]
          ).map(([hodnota, popis, kratky]) => (
            <button
              key={hodnota}
              type="button"
              onClick={() => {
                setFiltr(hodnota);
                setPocet(PO_STRANCE);
                setDetail(null);
              }}
              role="tab"
              aria-selected={filtr === hodnota}
              className={`flex-1 whitespace-nowrap rounded-full px-3 py-1.5 text-[13px] font-semibold tabular-nums transition-colors sm:flex-none sm:px-3.5 ${
                filtr === hodnota ? "bg-plocha3 text-hi" : "text-mid hover:text-hi"
              }`}
            >
              <span className="sm:hidden">{kratky}</span>
              <span className="hidden sm:inline">{popis}</span>
            </button>
          ))}
        </div>
        <div className="flex w-full flex-wrap items-center gap-2 sm:w-auto">
          <input
            type="search"
            value={hledat}
            onChange={(e) => {
              setHledat(e.target.value);
              setPocet(PO_STRANCE);
            }}
            placeholder={t("Hledat v zadání nebo názvu…")}
            aria-label={t("Hledat v zadání nebo názvu souboru")}
            className="w-full rounded-full border border-obrys bg-plocha2 px-3 py-1.5 sm:w-60 text-[13px] text-hi outline-none placeholder:text-low focus:border-primarni"
          />
          <select
            value={doba}
            onChange={(e) => {
              setDoba(e.target.value as Doba);
              setPocet(PO_STRANCE);
            }}
            aria-label={t("Kdy vzniklo")}
            className="rounded-full border border-obrys bg-plocha2 px-3 py-1.5 text-[13px] text-hi outline-none focus:border-primarni"
          >
            {DOBY.map(([id, nazev]) => (
              <option key={id} value={id}>
                {t(nazev)}
              </option>
            ))}
          </select>
          <div className="inline-flex items-center gap-0.5 rounded-full border border-obrys bg-plocha2 p-0.5" role="radiogroup" aria-label={t("Zobrazení")}>
            {(
              [
                [true, t("Seskupit")],
                [false, t("Vše jednotlivě")],
              ] as [boolean, string][]
            ).map(([hodnota, popis]) => (
              <button
                key={popis}
                type="button"
                role="radio"
                aria-checked={seskupit === hodnota}
                onClick={() => prepniSeskupeni(hodnota)}
                title={hodnota ? t("Výstupy jedné úlohy a stejného zadání vytvořené krátce po sobě drží pohromadě") : undefined}
                className={`whitespace-nowrap rounded-full px-3 py-1 text-xs font-semibold transition-colors ${seskupit === hodnota ? "bg-plocha3 text-hi" : "text-mid hover:text-hi"}`}
              >
                {popis}
              </button>
            ))}
          </div>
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
                title={t(TEXT_MAZANI)}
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
      {hledat.trim() ? (
        <p className="-mt-2 text-xs text-low">
          {hledaSe
            ? t("Hledám v celé galerii…")
            : hledani.data
              ? t("Hledá v celé galerii: v názvech souborů a v zadání. Zadání je uložené jen u {n} z {celkem} položek (u videí, zvuků a starších obrázků chybí) — ty najdeš podle názvu.", {
                  n: hledani.data.zadaniZnamo,
                  celkem: hledani.data.celkem,
                })
              : t("Hledá jen v nejnovějších {n} položkách, které jsou načtené.", { n: vsechny.length })}
          {hledani.data && !hledani.data.zadaniHotovo ? ` ${t("Zadání z obrázků se ještě načítají…")}` : ""}
        </p>
      ) : null}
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
      {maVypis && filtrovane.length === 0 && !hledaSe ? (
        <Karta className="text-center">
          <ImageIcon className="mx-auto mb-3 text-low" size={36} />
          <div className="text-mid">
            {hledat.trim() || doba !== "kdykoli"
              ? t("Tomuhle hledání nic neodpovídá.")
              : filtr === "videa"
                ? t("Zatím tu nejsou žádná videa.")
                : filtr === "obrazky"
                  ? t("Zatím tu nejsou žádné obrázky.")
                  : filtr === "zvuky"
                    ? t("Zatím tu nejsou žádné zvuky.")
                    : filtr === "modely"
                      ? t("Zatím tu nejsou žádné 3D modely.")
                    : t("Zatím tu nic není. Co vygeneruješ, objeví se tady.")}
          </div>
        </Karta>
      ) : null}
      {
                                                                                                  }
      {dny.map((den) => (
        <section key={den.klic || "bez-data"} className="grid gap-2" aria-label={den.nazev || undefined}>
          {den.nazev ? <h2 className="pt-1 text-[13px] font-semibold uppercase tracking-wide text-mid first-letter:uppercase">{den.nazev}</h2> : null}
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-[repeat(auto-fill,minmax(190px,1fr))]">
            {den.dlazdice.map((d) => {
              const p = d.polozky[0];
              const sada = d.polozky.length > 1;
              const oznaceno = d.polozky.every((x) => oznacene.has(klicSouboru(x.soubor)));
              return (
                <div key={`${d.klic}:${comfyDole ? "dole" : "bezi"}`} className="group/dl relative">
                <button
                  type="button"
                  aria-label={
                    sada
                      ? tn(d.polozky.length, "Sada: {n} výstup", "Sada: {n} výstupy", "Sada: {n} výstupů") + (p.zadani ? ` — ${p.zadani}` : "")
                      : p.druh === "zvuk"
                        ? t("Zvuk {soubor}", { soubor: p.soubor.filename })
                        : p.druh === "3d"
                          ? t("3D model {soubor}", { soubor: p.soubor.filename })
                          : p.video
                            ? t("Video {soubor}", { soubor: p.soubor.filename })
                            : t("Obrázek {soubor}", { soubor: p.soubor.filename })
                  }
                  onClick={() => (vyber ? prepniDlazdici(d) : otevri(d))}
                  className={`group relative block w-full overflow-hidden rounded-xl bg-plocha1 text-left ${vyber && oznaceno ? "ring-2 ring-primarni ring-offset-2 ring-offset-pozadi" : ""}`}
                  title={p.zadani ?? p.soubor.filename}
                >
                  {vyber ? (
                    <span
                      className={`absolute right-2 top-2 z-10 flex h-6 w-6 items-center justify-center rounded-full border-2 ${
                        oznaceno ? "vypln-cta border-transparent" : "border-na-zavoji/80 bg-zavoj/50"
                      }`}
                    >
                      {oznaceno ? <Check size={14} /> : null}
                    </span>
                  ) : null}
                  {sada ? (
                    <span className={`grid aspect-square w-full grid-cols-2 gap-0.5 bg-pozadi ${d.polozky.length === 2 ? "grid-rows-1" : "grid-rows-2"}`}>
                      {d.polozky.slice(0, 4).map((x, i) => (
                        <span key={klicSouboru(x.soubor)} className={`relative overflow-hidden bg-plocha1 [&>span]:h-full [&>span]:aspect-auto ${d.polozky.length === 3 && i === 0 ? "row-span-2" : ""}`}>
                          <Nahled p={x} zeServeru={zeServeru} onError={schovej(x)} sizes={SIZES_MALE} />
                        </span>
                      ))}
                    </span>
                  ) : p.druh === "3d" ? (
                    <NahledModelu3d
                      src={adresaSouboru(p.soubor, true, false)}
                      klic={`${klicSouboru(p.soubor)}:${p.velikost ?? ""}:${p.cas ?? ""}`}
                      className="aspect-square w-full bg-plocha1"
                      fallback={
                        <div className="grid h-full w-full place-items-center p-3 text-center">
                          <Box className="text-akcent" size={34} />
                          <span className="line-clamp-2 break-all text-xs text-mid">{p.soubor.filename}</span>
                        </div>
                      }
                    />
                  ) : p.druh === "zvuk" ? (
                    <div className="grid aspect-square w-full place-items-center bg-plocha1 p-3 text-center">
                      <Music className="text-akcent" size={34} />
                      <span className="line-clamp-2 break-all text-xs text-mid">{p.soubor.filename}</span>
                    </div>
                  ) : (
                    <Nahled p={p} zeServeru={zeServeru} onError={schovej(p)} />
                  )}
                  {sada ? (
                    <span className="absolute left-2 top-2 inline-flex items-center gap-1 rounded-full bg-zavoj/70 px-2 py-0.5 text-[11px] font-bold tabular-nums text-na-zavoji" aria-hidden>
                      <Layers size={12} /> ×{d.polozky.length}
                    </span>
                  ) : p.video ? (
                    <span className="absolute left-2 top-2 grid h-6 w-6 place-items-center rounded-full bg-zavoj/60 text-na-zavoji" aria-hidden>
                      <Play size={12} fill="currentColor" />
                    </span>
                  ) : null}
                  <div className="pointer-events-none absolute inset-x-0 bottom-0 truncate bg-gradient-to-t from-zavoj/80 to-transparent px-2.5 pb-2 pt-6 text-xs font-medium text-na-zavoji opacity-0 transition-opacity group-hover:opacity-100 group-focus-visible:opacity-100">
                    {popisDlazdice(p)}
                  </div>
                </button>
                {                                                                                                  }
                {lzeMazat && !vyber ? (
                  <button
                    type="button"
                    onClick={() => void smaz(d.polozky)}
                    title={`${sada ? t("Smazat celou sadu ({n})", { n: d.polozky.length }) : t("Smazat")}
${t(TEXT_MAZANI)}`}
                    aria-label={sada ? t("Smazat celou sadu ({n})", { n: d.polozky.length }) : t("Smazat")}
                    className="absolute right-2 top-2 z-10 grid h-8 w-8 place-items-center rounded-full bg-zavoj/70 text-na-zavoji opacity-0 transition-opacity hover:bg-chyba hover:text-white focus-visible:opacity-100 group-hover/dl:opacity-100 [@media(hover:none)]:opacity-100"
                  >
                    <Trash2 size={15} />
                  </button>
                ) : null}
                </div>
              );
            })}
          </div>
        </section>
      ))}
      {dlazdice.length > zobrazene.length ? (
        <button
          type="button"
          onClick={() => setPocet((n) => n + PO_STRANCE)}
          className="mx-auto rounded-full border border-obrys px-5 py-2 text-sm font-semibold text-mid hover:text-hi"
        >
          {t("Načíst další ({pocet})", { pocet: dlazdice.length - zobrazene.length })}
        </button>
      ) : null}

      {aktualni ? (
        <RamDetailu popis={t("Náhled {soubor}", { soubor: aktualni.soubor.filename })} onClose={() => setDetail(null)}>
          <div className="flex items-center justify-between gap-4 px-5 py-3">
            <div className="min-w-0">
              <div className="truncate font-kod text-xs text-low">
                {detail?.sada ? (
                  <span className="mr-2 inline-flex items-center gap-1 rounded-full bg-plocha2 px-2 py-0.5 font-sans font-semibold text-mid">
                    <Layers size={12} /> {t("Sada {i} z {n}", { i: (detail?.index ?? 0) + 1, n: detail?.seznam.length ?? 0 })}
                  </span>
                ) : null}
                {aktualni.soubor.filename}
              </div>
              {aktualni.zadani ? (
                <div className="mt-1 line-clamp-2 text-sm text-mid" title={aktualni.zadani}>
                  {aktualni.zadani}
                </div>
              ) : null}
              {ulohaPodleSouboru.get(`${aktualni.soubor.subfolder ?? ""}/${aktualni.soubor.filename}`) ? (
                <div className="mt-1 max-h-60 overflow-y-auto">
                  <JakToVzniklo
                    key={klicSouboru(aktualni.soubor)}
                    promptId={ulohaPodleSouboru.get(`${aktualni.soubor.subfolder ?? ""}/${aktualni.soubor.filename}`)!}
                    zaloha={{ zadani: aktualni.zadani }}
                  />
                </div>
              ) : null}
              {aktualni.video && aktualni.druh !== "zvuk" && aktualni.druh !== "3d" && cestaKontroly(aktualni.soubor) ? (
                <div className="mt-1">
                  <KontrolaVidea
                    key={klicSouboru(aktualni.soubor)}
                    soubor={cestaKontroly(aktualni.soubor)}
                    onSkok={(s) => {
                      const v = videoDetailu.current;
                      if (!v) return;
                      v.currentTime = s;
                      v.pause();
                    }}
                  />
                </div>
              ) : null}
            </div>
            <div className="flex shrink-0 items-center gap-2">
              {aktualni.druh === "obrazek" ? <DoKaret key={klicSouboru(aktualni.soubor)} soubor={aktualni.soubor} /> : null}
              <a
                href={adresaSouboru(aktualni.soubor, aktualni.druh !== "obrazek", false)}
                download={aktualni.soubor.filename}
                className="inline-flex items-center gap-1.5 vypln-cta rounded-tlacitko px-4 py-2 text-sm font-bold"
              >
                <Download size={16} /> {t("Stáhnout")}
              </a>
              {lzeMazat && detail?.sada ? (
                <button
                  type="button"
                  onClick={smazSadu}
                  className="inline-flex items-center gap-1.5 rounded-full border border-chyba/60 px-4 py-2 text-sm font-bold text-chyba hover:bg-chyba/10"
                  title={t(TEXT_MAZANI)}
                >
                  <Trash2 size={16} /> {t("Smazat celou sadu ({n})", { n: detail.seznam.length })}
                </button>
              ) : null}
              {lzeMazat ? (
                <button
                  type="button"
                  onClick={smazAktualni}
                  className="inline-flex items-center gap-1.5 rounded-full border border-chyba/60 px-4 py-2 text-sm font-bold text-chyba hover:bg-chyba/10"
                  title={`${t("Smazat (Delete)")}\n${t(TEXT_MAZANI)}`}
                >
                  <Trash2 size={16} /> {t("Smazat")}
                </button>
              ) : null}
              <button
                type="button"
                onClick={() => setDetail(null)}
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
              disabled={detail?.index === 0}
              onClick={() => posun(-1)}
              className="absolute left-3 rounded-full border border-obrys p-2 text-mid hover:text-hi disabled:opacity-20"
              title={t("Předchozí (šipka vlevo)")}
              aria-label={t("Předchozí")}
            >
              <ChevronLeft size={22} />
            </button>
            {aktualni.druh === "3d" ? (
              <Prohlizec3d
                key={aktualni.soubor.filename}
                src={adresaSouboru(aktualni.soubor, true, false)}
                popis={aktualni.zadani ?? aktualni.soubor.filename}
                className="block h-full w-full max-w-5xl rounded-xl border border-obrys bg-plocha1"
                fallback={<Box className="text-akcent" size={48} />}
              />
            ) : aktualni.druh === "zvuk" ? (
              <div className="grid w-full max-w-xl justify-items-center gap-4 rounded-xl border border-obrys bg-plocha1 p-8">
                <Music className="text-akcent" size={48} />
                <audio key={aktualni.soubor.filename} src={adresaSouboru(aktualni.soubor, true, false)} controls autoPlay className="w-full" />
              </div>
            ) : aktualni.video ? (
              <video
                key={aktualni.soubor.filename}
                ref={videoDetailu}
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
              disabled={!detail || detail.index >= detail.seznam.length - 1}
              onClick={() => posun(1)}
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
          <span className="grid text-sm text-hi">
            {tn(smazano.klice.length, "Smazána {n} položka", "Smazány {n} položky", "Smazáno {n} položek")}
            <span className="text-xs text-mid">{t(TEXT_MAZANI)}</span>
          </span>
          <button type="button" onClick={() => void vrat()} className="inline-flex items-center gap-1.5 whitespace-nowrap text-sm font-bold text-akcent hover:text-hi">
            <Undo2 size={16} /> {t("Vrátit")}
          </button>
        </div>
      ) : null}
    </div>
  );
}
