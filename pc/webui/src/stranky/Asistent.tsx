import { useEffect, useRef, useState, type ReactNode } from "react";
import { useNavigate } from "react-router";
import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ChevronDown, ChevronLeft, ChevronRight, ChevronUp, Film, ImagePlus, Loader2, Mic, Monitor, Music, RefreshCw, SlidersHorizontal, Square, Volume2, VolumeX, Wand2, X } from "lucide-react";
import { adresaObrazku, JE_VIDEO, nahrajObrazek } from "../api/comfy";
import type { ObrazekVystupu } from "../api/jadro";
import { t, tk, useJazyk } from "../i18n";
import { KARTY } from "../karty/karty";
import {
  CEKA_NA_TEBE, ctiZakazku, dejVstup, delka, doba, doKarty, krokDoKarty, nactiSeznam, nactiStav, nahledPrilohy, nahledVstupu, odpovez, Odmitnuto, postup,
  pripojClauda, procNejde, schval, skryj, vetaOHlasu, vycisti, zaloz, zastav, ZIVE, zmenPlan, zopakuj,
  type AsKrok, type AsOtazka, type AsSoubor, type AsSouhrn, type AsStav, type AsVstup, type AsZakazka,
} from "../stav/asistent";
import { chciPokracovat } from "../stav/konceptySync";
import { EditorMasky } from "../ui/EditorMasky";
import { Lightbox } from "../ui/Lightbox";
import { NahledVystupu } from "../ui/NahledVystupu";
import { Chyba, Napoveda, Prepinac, Tlacitko, Varovani } from "../ui/prvky";
import { VyberHlasu } from "../ui/repliky";

const KLIC = "pocketcomfy.asistent.";
const MAX_PRILOH = 12;

function cti(klic: string, vychozi: string): string {
  try {
    return localStorage.getItem(KLIC + klic) ?? vychozi;
  } catch {
    return vychozi;
  }
}

function uloz(klic: string, hodnota: string | null) {
  try {
    if (hodnota === null) localStorage.removeItem(KLIC + klic);
    else localStorage.setItem(KLIC + klic, hodnota);
  } catch {
  }
}

interface Priloha {
  klic: string;
  jmeno: string;
  naPocitaci: string | null;
  chyba: string | null;
  soubor?: File;
  druh: string;
  role: string;
}

const druhSouboru = (typ: string, jmeno: string): string =>
  typ.startsWith("video/") || JE_VIDEO.test(jmeno) ? "video" : typ.startsWith("audio/") || /\.(mp3|wav|m4a|aac|ogg|opus|flac)$/i.test(jmeno) ? "audio" : "image";

const ROLE: Record<string, string[]> = {
  image: [tk("Postava"), tk("Pozadí"), tk("Předloha"), tk("Styl"), tk("První snímek"), tk("Poslední snímek")],
  video: [tk("Předloha pohybu"), tk("Video k úpravě"), tk("Pozadí")],
  audio: [tk("Hlas"), tk("Hudba"), tk("Zvuk k videu")],
};

function otisk(s: string): string {
  let h = 5381;
  for (let i = 0; i < s.length; i++) h = ((h << 5) + h + s.charCodeAt(i)) | 0;
  return String(h >>> 0) + ":" + s.length;
}

const vystup = (s: AsSoubor): ObrazekVystupu => ({ filename: s.soubor, subfolder: s.podslozka, type: s.typ || "output" });
const jeZvuk = (s: AsSoubor) => s.druh === "zvuk" || s.druh === "audio";
const jeObraz = (s: AsSoubor) => s.druh === "obrazek" || s.druh === "image" || s.druh === "video";

const PRIKLADY = [tk("Obrázek lišky ve sněhu, na výšku"), tk("Krátké video východu slunce nad horami"), tk("Veselá písnička o pondělí")];

const CO_UMIM: [string, string][] = [
  [tk("Obrázek"), tk("Plakát kavárny s nápisem Dnes otevřeno, na výšku")],
  [tk("Úprava fotky"), tk("Na přiložené fotce změň denní světlo na západ slunce")],
  [tk("Retuš"), tk("Z přiložené fotky odstraň věc, kterou označím")],
  [tk("Video"), tk("Z přiložené fotky udělej pětivteřinové video, jak se postava usměje a zamává")],
  [tk("Video podle předlohy"), tk("Postavu z fotky rozpohybuj podle přiloženého videa")],
  [tk("Mluvící postava"), tk("Postava z fotky řekne: Dobrý den, vítejte u nás")],
  [tk("Hlas a dialog"), tk("Namluv krátký rozhovor dvou lidí o počasí")],
  [tk("Hudba"), tk("Veselá písnička o pondělí, minutu dlouhá")],
  [tk("Storyboard a film"), tk("Nakresli storyboard o psovi, který hledá míček, a udělej z něj krátký film s hudbou a titulky")],
  [tk("Zvětšení a vylepšení"), tk("Přiloženou fotku zvětši na dvojnásobek a zaostři")],
  [tk("Jiný úhel kamery"), tk("Ukaž přiloženou fotku z pohledu zleva")],
  [tk("3D model"), tk("Z přiložené fotky udělej 3D model")],
  [tk("Z galerie"), tk("Vezmi poslední video z galerie a zvětši ho")],
  [tk("Víc kroků najednou"), tk("Vytvoř obrázek robota na pláži, udělej z něj krátké video a přidej k němu hudbu")],
];

interface Rozpoznavani {
  lang: string;
  continuous: boolean;
  interimResults: boolean;
  onresult: ((e: { resultIndex: number; results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal: boolean }> }) => void) | null;
  onerror: ((e: { error: string }) => void) | null;
  onend: (() => void) | null;
  start(): void;
  stop(): void;
}

function tovarnaRozpoznavani(): (new () => Rozpoznavani) | null {
  const w = window as unknown as { SpeechRecognition?: new () => Rozpoznavani; webkitSpeechRecognition?: new () => Rozpoznavani };
  return w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null;
}

function spoj(a: string, b: string): string {
  const x = a.replace(/ +$/, "");
  const y = b.trim();
  if (!x) return y;
  if (!y) return x;
  return x.endsWith("\n") ? x + y : `${x} ${y}`;
}

function useDiktovani(jazyk: string) {
  const [bezi, setBezi] = useState(false);
  const [hlaska, setHlaska] = useState<string | null>(null);
  const ref = useRef<Rozpoznavani | null>(null);
  const s = useRef({
    zaklad: "", naZmenu: (() => undefined) as (text: string) => void, zahodit: false, neco: false, jednou: false, restart: 0,
    poKonci: [] as ((text: string) => void)[], naKonec: null as ((text: string) => void) | null,
  });
  const umi = typeof window !== "undefined" && tovarnaRozpoznavani() !== null;
  useEffect(
    () => () => {
      window.clearTimeout(s.current.restart);
      const r = ref.current;
      ref.current = null;
      r?.stop();
    },
    [],
  );

  const dokonci = () => {
    const st = s.current;
    st.naZmenu(st.zaklad);
    setBezi(false);
    const cekaji = st.poKonci;
    const naKonec = st.naKonec;
    st.poKonci = [];
    st.naKonec = null;
    naKonec?.(st.zaklad);
    cekaji.forEach((f) => f(st.zaklad));
  };

  const spust = () => {
    const Trida = tovarnaRozpoznavani();
    const st = s.current;
    if (!Trida) {
      setHlaska(t("Tenhle prohlížeč diktování neumí. Zkus Chrome nebo Edge, nebo zadání napiš."));
      dokonci();
      return;
    }
    const r = new Trida();
    r.lang = jazyk === "en" ? "en-US" : "cs-CZ";
    r.continuous = !st.jednou;
    r.interimResults = true;
    r.onresult = (e) => {
      if (ref.current !== r || st.zahodit) return;
      let prubezny = "";
      for (let i = e.resultIndex; i < e.results.length; i++) {
        const kus = e.results[i][0]?.transcript ?? "";
        if (e.results[i].isFinal) {
          st.zaklad = spoj(st.zaklad, kus);
          st.neco = true;
        } else prubezny += kus;
      }
      st.naZmenu(spoj(st.zaklad, prubezny));
    };
    r.onerror = (e) => {
      if (ref.current !== r) return;
      if (e.error === "not-allowed" || e.error === "service-not-allowed") setHlaska(t("Prohlížeč nemá povolený mikrofon. Povol ho pro tuhle stránku, nebo zadání napiš."));
      else if (e.error === "network") setHlaska(t("Rozpoznávání řeči se nepřipojilo. Zkontroluj internet."));
      else if (e.error !== "no-speech" && e.error !== "aborted") setHlaska(t("Rozpoznávání řeči skončilo chybou ({chyba}).", { chyba: e.error }));
    };
    r.onend = () => {
      if (ref.current !== r) return;
      ref.current = null;
      if (!st.neco && !st.jednou) setHlaska((h) => h ?? t("Nic nebylo slyšet. Klikni na mikrofon a zkus to znovu."));
      dokonci();
    };
    ref.current = r;
    try {
      r.start();
      setBezi(true);
    } catch {
      ref.current = null;
      setHlaska(t("Rozpoznávání řeči se nepodařilo spustit."));
      dokonci();
    }
  };

  const zacni = (vychozi: string, naZmenu: (text: string) => void, jednou = false, naKonec: ((text: string) => void) | null = null) => {
    window.clearTimeout(s.current.restart);
    s.current = { zaklad: vychozi, naZmenu, zahodit: false, neco: false, jednou, restart: 0, poKonci: [], naKonec };
    setHlaska(null);
    spust();
  };
  const zavri = (pak?: (text: string) => void) => {
    const st = s.current;
    if (!ref.current && !st.restart) {
      pak?.(st.zaklad);
      return;
    }
    if (pak) st.poKonci.push(pak);
    if (st.restart) {
      window.clearTimeout(st.restart);
      st.restart = 0;
      st.zahodit = false;
      dokonci();
      return;
    }
    ref.current?.stop();
  };
  const prepni = (vychozi: string, naZmenu: (text: string) => void) => {
    if (bezi) zavri();
    else zacni(vychozi, naZmenu);
  };
  const rucne = (text: string) => {
    const st = s.current;
    if (!bezi || st.jednou) return;
    st.zaklad = text;
    st.zahodit = true;
    const r = ref.current;
    ref.current = null;
    r?.stop();
    window.clearTimeout(st.restart);
    st.restart = window.setTimeout(() => {
      st.restart = 0;
      st.zahodit = false;
      spust();
    }, 900);
  };
  return { bezi, hlaska, umi, prepni, zacni, zavri, rucne, smazHlasku: () => setHlaska(null) };
}

const holy = (text: string) =>
  text.toLowerCase().normalize("NFD").replace(/\p{M}/gu, "").replace(/[^a-z0-9 ]/g, " ").replace(/ +/g, " ").trim();
const PORADI = [
  ["prvni", "prvou", "jedna", "jednicka", "jednicku", "first", "one"],
  ["druha", "druhou", "druhy", "druhe", "dve", "dvojka", "dvojku", "second", "two"],
  ["treti", "tri", "trojka", "trojku", "third", "three"],
  ["ctvrta", "ctvrtou", "ctvrty", "ctvrte", "ctyri", "ctyrka", "ctyrku", "fourth", "four"],
];
const JEDNO = ["je mi to jedno", "to je jedno", "jedno", "nevim", "rozhodni sam", "rozhodni", "vyber sam", "doporucenou", "doporucena", "doporucene", "you decide", "decide yourself", "i do not care", "i don t care", "recommended", "whatever"];

function odpovedZReci(o: AsOtazka, receno: string): string {
  const r = holy(receno);
  if (!r) return "";
  if (JEDNO.some((j) => r === j || r.startsWith(j + " ") || r.endsWith(" " + j))) return o.doporucena || o.moznosti[0] || "";
  const cela = [...o.moznosti].sort((a, b) => b.length - a.length).find((m) => {
    const h = holy(m);
    return h !== "" && (r === h || ` ${r} `.includes(` ${h} `));
  });
  if (cela) return cela;
  const slova = r.split(" ");
  if (slova.length <= 3) {
    for (let i = 0; i < PORADI.length && i < o.moznosti.length; i++) if (slova.some((w) => PORADI[i].includes(w))) return o.moznosti[i];
  }
  const podleSlova = o.moznosti.find((m) => holy(m).split(" ").some((w) => w.length >= 4 && slova.includes(w)));
  return podleSlova ?? receno.trim();
}

export function Asistent() {
  const jazyk = useJazyk();
  const klient = useQueryClient();
  const [aktivni, setAktivni] = useState<string | null>(() => cti("aktivni", "") || null);
  const [zakazka, setZakazka] = useState<AsZakazka | null>(null);
  const [pripojeno, setPripojeno] = useState(true);
  const [chybaCteni, setChybaCteni] = useState<string | null>(null);
  const [navazuje, setNavazuje] = useState<string | null>(() => cti("navazuje", "") || null);
  const [znovu, setZnovu] = useState(0);
  useEffect(() => uloz("navazuje", navazuje), [navazuje]);

  useEffect(() => {
    uloz("aktivni", aktivni);
    if (!aktivni) return;
    const rizeni = new AbortController();
    ctiZakazku(aktivni, rizeni.signal, setZakazka, setPripojeno)
      .catch((e: unknown) => {
        if (rizeni.signal.aborted) return;
        if (e instanceof Odmitnuto) {
          setAktivni(null);
          setZakazka(null);
        }
        setChybaCteni(e instanceof Error ? e.message : t("Server neodpovídá."));
      })
      .finally(() => void klient.invalidateQueries({ queryKey: ["asistent-zakazky"] }));
    return () => rizeni.abort();
  }, [aktivni, znovu, klient]);

  const stavOtevrene = zakazka?.id === aktivni ? zakazka?.stav : undefined;
  useEffect(() => {
    if (!aktivni || (stavOtevrene !== "CHYBA" && stavOtevrene !== "ZRUSENO")) return;
    const casovac = window.setInterval(() => {
      void nactiSeznam()
        .then((vse) => {
          if (ZIVE.has(vse.find((s) => s.id === aktivni)?.stav ?? "")) setZnovu((n) => n + 1);
        })
        .catch(() => undefined);
    }, 10_000);
    return () => window.clearInterval(casovac);
  }, [aktivni, stavOtevrene]);

  const zpet = () => {
    setAktivni(null);
    setZakazka(null);
    setNavazuje(null);
    window.speechSynthesis?.cancel();
    void klient.invalidateQueries({ queryKey: ["asistent-zakazky"] });
  };

  return (
    <div className="mx-auto grid w-full max-w-[860px] gap-4">
      <h1 className="nadpis-stranky flex items-center gap-2">
        <Wand2 size={22} className="text-primarni" aria-hidden /> {t("Asistent")}
      </h1>
      {aktivni && zakazka && zakazka.id === aktivni ? (
        <Zakazka
          key={zakazka.id}
          z={zakazka}
          pripojeno={pripojeno}
          jazyk={jazyk}
          onZpet={zpet}
          onUprav={() => {
            setNavazuje(zakazka.id);
            setAktivni(null);
            setZakazka(null);
          }}
          onZnovuCist={() => setZnovu((n) => n + 1)}
        />
      ) : aktivni ? (
        <div className="flex items-center gap-2 text-sm text-mid">
          <Loader2 size={16} className="animate-spin" /> {t("Načítám zakázku…")}
          <button type="button" className="ml-2 text-sm font-semibold text-akcent hover:text-hi" onClick={zpet}>
            {t("Zpět na zadání")}
          </button>
        </div>
      ) : (
        <Zadani
          jazyk={jazyk}
          navazuje={navazuje}
          onZrusNavazani={() => setNavazuje(null)}
          onOtevri={(id) => {
            setChybaCteni(null);
            setAktivni(id);
          }}
          chyba={chybaCteni}
        />
      )}
    </div>
  );
}

function Zadani({
  jazyk, navazuje, onZrusNavazani, onOtevri, chyba,
}: {
  jazyk: string;
  navazuje: string | null;
  onZrusNavazani: () => void;
  onOtevri: (id: string) => void;
  chyba: string | null;
}) {
  const klient = useQueryClient();
  const stav = useQuery({ queryKey: ["asistent-stav"], queryFn: nactiStav, refetchInterval: (q) => (q.state.data ? 60_000 : 5_000), retry: 0 });
  const seznam = useQuery({ queryKey: ["asistent-zakazky"], queryFn: nactiSeznam, refetchInterval: 15_000, retry: 0 });
  const [text, setText] = useState(() => cti("text", ""));
  const [prilohy, setPrilohy] = useState<Priloha[]>(() => {
    try {
      return (JSON.parse(cti("prilohy", "[]")) as { klic: string; jmeno: string; pc: string; druh?: string; role?: string }[]).map((p) => ({
        klic: p.klic, jmeno: p.jmeno, naPocitaci: p.pc, chyba: null, druh: p.druh || druhSouboru("", p.jmeno), role: p.role ?? "",
      }));
    } catch {
      return [];
    }
  });
  const [pripojuji, setPripojuji] = useState(false);
  const [coUmim, setCoUmim] = useState(false);
  const [potvrzovat, setPotvrzovat] = useState(() => cti("potvrzovat", "dlouhe"));
  const [cistit, setCistit] = useState(() => cti("cistit", "0") === "1");
  const [odesilam, setOdesilam] = useState(false);
  const [hlaska, setHlaska] = useState<string | null>(null);
  const [volby, setVolby] = useState(false);
  const diktat = useDiktovani(jazyk);
  const vstup = useRef<HTMLInputElement>(null);

  useEffect(() => uloz("text", text || null), [text]);
  useEffect(() => {
    uloz("prilohy", JSON.stringify(prilohy.filter((p) => p.naPocitaci).map((p) => ({ klic: p.klic, jmeno: p.jmeno, pc: p.naPocitaci, druh: p.druh, role: p.role }))));
  }, [prilohy]);

  const [dotazOkno, setDotazOkno] = useState<string | null>(null);
  const [oknoOtevrene, setOknoOtevrene] = useState(false);
  const pripoj = async (potvrzeno = false) => {
    setPripojuji(true);
    setOknoOtevrene(false);
    setDotazOkno(null);
    setHlaska(null);
    try {
      if (!(await pripojClauda(potvrzeno))) {
        setOknoOtevrene(true);
        for (let i = 0; i < 24; i++) {
          await new Promise((hotovo) => setTimeout(hotovo, 5000));
          if ((await stav.refetch()).data?.claude) break;
        }
      } else await stav.refetch();
    } catch (e) {
      if (e instanceof Odmitnuto && e.kod === "okno") setDotazOkno(e.message);
      else setHlaska(e instanceof Odmitnuto ? e.message : t("Počítač neodpovídá. Zkus to znovu."));
    } finally {
      setPripojuji(false);
      setOknoOtevrene(false);
    }
  };
  const posun = (klic: string, o: number) =>
    setPrilohy((vse) => {
      const i = vse.findIndex((p) => p.klic === klic);
      const j = i + o;
      if (i < 0 || j < 0 || j >= vse.length) return vse;
      const nove = [...vse];
      nove.splice(j, 0, ...nove.splice(i, 1));
      return nove;
    });

  const nahraj = async (p: Priloha) => {
    if (!p.soubor) return;
    try {
      const jmeno = await nahrajObrazek(p.soubor);
      setPrilohy((vse) => vse.map((x) => (x.klic === p.klic ? { ...x, naPocitaci: jmeno, chyba: null } : x)));
    } catch (e) {
      setPrilohy((vse) => vse.map((x) => (x.klic === p.klic ? { ...x, chyba: e instanceof Error ? e.message : t("Přílohu se nepodařilo nahrát na počítač.") } : x)));
    }
  };

  const pridej = (soubory: FileList | null) => {
    if (!soubory) return;
    diktat.smazHlasku();
    const volno = MAX_PRILOH - prilohy.length;
    const nove = Array.from(soubory)
      .filter((s) => s.type.startsWith("image/") || s.type.startsWith("video/") || s.type.startsWith("audio/"))
      .slice(0, Math.max(0, volno))
      .map((s): Priloha => ({ klic: `${s.name}-${s.size}-${s.lastModified}`, jmeno: s.name, naPocitaci: null, chyba: null, soubor: s, druh: druhSouboru(s.type, s.name), role: "" }))
      .filter((n) => !prilohy.some((p) => p.klic === n.klic));
    if (soubory.length > volno) setHlaska(t("K zadání jde přiložit nejvýš {n} příloh.", { n: MAX_PRILOH }));
    setPrilohy((vse) => [...vse, ...nove]);
    nove.forEach((p) => void nahraj(p));
  };

  const nejdePocitac = procNejde(stav.data, stav.isError);
  const chybiClaude = !stav.isError && stav.data?.umi === true && !stav.data.claude;
  const nahravaSe = prilohy.some((p) => !p.naPocitaci && !p.chyba);
  const procNe = odesilam
    ? t("Odesílám zadání na počítač…")
    : !text.trim()
      ? t("Napiš nebo nadiktuj, co chceš vytvořit.")
      : nahravaSe
        ? t("Počkej, až se přílohy nahrají na počítač.")
        : prilohy.some((p) => p.chyba)
          ? t("Některou přílohu se nepodařilo nahrát. Zkus ji nahrát znovu, nebo ji odeber.")
          : nejdePocitac;

  const odesli = () => {
    if (odesilam) return;
    if (diktat.bezi) {
      setOdesilam(true);
      diktat.zavri((cely) => void posli(cely));
    } else void posli(text);
  };

  const posli = async (cely: string) => {
    const hotove = prilohy.filter((p) => p.naPocitaci);
    if (!cely.trim() || nahravaSe || prilohy.some((p) => p.chyba) || nejdePocitac) {
      setOdesilam(false);
      return;
    }
    setOdesilam(true);
    setHlaska(null);
    const otiskZadani = otisk([cely.trim(), hotove.map((p) => `${p.naPocitaci}:${p.role}`).join(","), navazuje ?? "", potvrzovat].join("|"));
    const klientId = cti("klientOtisk", "") === otiskZadani && cti("klientId", "") ? cti("klientId", "") : crypto.randomUUID();
    uloz("klientId", klientId);
    uloz("klientOtisk", otiskZadani);
    try {
      const zadani = cistit && stav.data?.cistic ? await vycisti(cely.trim()) : cely.trim();
      const id = await zaloz(klientId, zadani, hotove.map((p) => ({ soubor: p.naPocitaci ?? "", role: p.role })), navazuje, potvrzovat, jazyk);
      uloz("klientId", null);
      uloz("klientOtisk", null);
      setText("");
      setPrilohy([]);
      onZrusNavazani();
      onOtevri(id);
    } catch (e) {
      setHlaska(e instanceof Odmitnuto ? e.message : t("Zadání se nepodařilo odeslat. Počítač neodpovídá. Zadání zůstalo tady, zkus to znovu."));
      if (e instanceof Odmitnuto && e.kod === "priloha") {
        const znovu = prilohy.filter((p) => p.soubor);
        setPrilohy((vse) => vse.map((p) => ({ ...p, naPocitaci: null, chyba: p.soubor ? null : t("Příloha na počítači není. Přilož ji znovu.") })));
        znovu.forEach((p) => void nahraj(p));
      }
      void klient.invalidateQueries({ queryKey: ["asistent-stav"] });
    } finally {
      setOdesilam(false);
    }
  };

  const puvodni = navazuje ? seznam.data?.find((s) => s.id === navazuje) : undefined;
  return (
    <>
      {chybiClaude && stav.data ? (
        <PripojeniClauda stav={stav.data} pripojuji={pripojuji} okno={oknoOtevrene} dotaz={dotazOkno} onPotvrdit={() => void pripoj(true)} onZrusit={() => setDotazOkno(null)} onPripojit={() => void pripoj()} onZkontrolovat={() => void stav.refetch()} />
      ) : nejdePocitac ? (
        <div className="grid gap-2">
          <Varovani text={nejdePocitac} />
          <div>
            <Tlacitko druh="vedlejsi" mala onClick={() => void stav.refetch()}>
              <RefreshCw size={14} /> {t("Zkusit znovu")}
            </Tlacitko>
          </div>
        </div>
      ) : stav.data?.hrajeSe ? (
        <Varovani text={t("Na počítači se právě hraje. Plán vznikne hned, práce na grafice počká, až hra skončí.")} />
      ) : null}
      <Chyba text={chyba} />

      <section className="karta grid gap-4 p-5 sm:p-6">
        <div>
          <h2 className="text-xl font-semibold text-hi">{navazuje ? t("Co mám na výsledku změnit?") : t("Co mám vytvořit?")}</h2>
          {navazuje ? (
            <div className="mt-2 flex items-center gap-2 rounded-vyber bg-plocha3/60 px-3 py-2 text-sm text-mid">
              <span className="min-w-0 flex-1 truncate">{t("Upravuji: {co}", { co: puvodni?.shrnuti || puvodni?.text || t("předchozí výsledek") })}</span>
              <button type="button" onClick={onZrusNavazani} className="rounded-full p-1 text-mid hover:text-hi" aria-label={t("Zrušit navázání, začít nové zadání")}>
                <X size={16} />
              </button>
            </div>
          ) : (
            <p className="mt-1 text-sm leading-relaxed text-mid">
              {t("Napiš nebo nadiktuj to vlastními slovy. Můžeš přiložit fotky, video nebo zvuk. Claude na počítači sestaví plán a počítač ho provede.")}
            </p>
          )}
        </div>

        <textarea
          value={text}
          onChange={(e) => {
            setText(e.target.value);
            setHlaska(null);
            diktat.rucne(e.target.value);
          }}
          onKeyDown={(e) => {
            if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) odesli();
          }}
          rows={5}
          aria-label={t("Zadání")}
          placeholder={diktat.bezi ? t("Poslouchám…") : t("Například: z téhle fotky udělej krátké video, jak se otočí a zamává")}
          className="w-full resize-y rounded-vyber border border-obrys bg-plocha2 px-4 py-3 text-[15px] leading-relaxed text-hi placeholder:text-low focus:border-primarni focus:outline-none"
        />

        {prilohy.length > 0 ? (
          <div className="flex flex-wrap gap-2">
            {prilohy.map((p, i) => (
              <div key={p.klic} className="grid w-28 gap-1">
                <div className="relative h-24 w-28 overflow-hidden rounded-vyber border border-obrys bg-plocha3" title={p.jmeno}>
                  {p.naPocitaci && p.druh !== "audio" ? (
                    <img
                      src={nahledPrilohy(p.naPocitaci)}
                      alt={p.druh === "video" ? t("Přiložené video {n}", { n: i + 1 }) : t("Přiložená fotka {n}", { n: i + 1 })}
                      className="h-full w-full object-cover"
                    />
                  ) : p.naPocitaci ? (
                    <div className="flex h-full w-full flex-col items-center justify-center gap-1 px-1 text-akcent" role="img" aria-label={t("Přiložený zvuk {n}", { n: i + 1 })}>
                      <Music size={22} />
                      <span className="line-clamp-2 break-all text-center text-[11px] text-mid">{p.jmeno}</span>
                    </div>
                  ) : p.chyba ? (
                    <button type="button" onClick={() => void nahraj({ ...p, chyba: null })} className="flex h-full w-full items-center justify-center text-chyba" aria-label={t("Nahrát přílohu znovu")} title={p.chyba}>
                      <RefreshCw size={18} />
                    </button>
                  ) : (
                    <div className="flex h-full w-full items-center justify-center text-mid">
                      <Loader2 size={18} className="animate-spin" />
                    </div>
                  )}
                  {p.druh === "video" && p.naPocitaci ? <Film size={16} className="absolute bottom-1 right-1 text-white drop-shadow" aria-hidden /> : null}
                  <span className="absolute bottom-1 left-1 rounded bg-black/70 px-1.5 text-xs text-white">{i + 1}</span>
                  <button
                    type="button"
                    onClick={() => setPrilohy((vse) => vse.filter((x) => x.klic !== p.klic))}
                    className="absolute right-1 top-1 rounded-full bg-black/70 p-1 text-white hover:bg-black"
                    aria-label={t("Odebrat přílohu {n}", { n: i + 1 })}
                  >
                    <X size={12} />
                  </button>
                </div>
                {                                                                                          }
                <select
                  value={p.role}
                  onChange={(e) => setPrilohy((vse) => vse.map((x) => (x.klic === p.klic ? { ...x, role: e.target.value } : x)))}
                  aria-label={t("K čemu je příloha {n}", { n: i + 1 })}
                  className="w-full rounded-[8px] border border-obrys bg-plocha2 px-1.5 py-1 text-xs text-hi"
                >
                  <option value="">{t("Bez role")}</option>
                  {(ROLE[p.druh] ?? ROLE.image).map((r) => (
                    <option key={r} value={r}>{t(r)}</option>
                  ))}
                </select>
                {prilohy.length > 1 ? (
                  <div className="flex justify-between">
                    <button type="button" disabled={i === 0} onClick={() => posun(p.klic, -1)} className="rounded p-1 text-mid hover:text-hi disabled:opacity-30" aria-label={t("Posunout přílohu {n} dopředu", { n: i + 1 })}>
                      <ChevronLeft size={16} />
                    </button>
                    <button type="button" disabled={i === prilohy.length - 1} onClick={() => posun(p.klic, 1)} className="rounded p-1 text-mid hover:text-hi disabled:opacity-30" aria-label={t("Posunout přílohu {n} dozadu", { n: i + 1 })}>
                      <ChevronRight size={16} />
                    </button>
                  </div>
                ) : null}
              </div>
            ))}
          </div>
        ) : null}
        {prilohy.find((p) => p.chyba) ? <Chyba text={prilohy.find((p) => p.chyba)?.chyba} /> : null}

        <div className="flex flex-wrap items-center gap-3">
          <button
            type="button"
            onClick={() => diktat.prepni(text, setText)}
            aria-label={diktat.bezi ? t("Ukončit diktování") : t("Diktovat zadání")}
            aria-pressed={diktat.bezi}
            className={`dotyk inline-flex h-12 w-12 items-center justify-center rounded-full ${diktat.bezi ? "animate-pulse bg-akcent text-pozadi" : "vypln-cta"}`}
          >
            {diktat.bezi ? <Square size={18} /> : <Mic size={20} />}
          </button>
          <span className={`text-sm ${diktat.bezi ? "text-akcent" : "text-mid"}`}>{diktat.bezi ? t("Poslouchám. Klikni znovu, až domluvíš.") : t("Klikni a mluv")}</span>
          <input ref={vstup} type="file" accept="image/*,video/*,audio/*" multiple className="hidden" onChange={(e) => { pridej(e.target.files); e.target.value = ""; }} />
          <Tlacitko druh="vedlejsi" className="ml-auto" onClick={() => vstup.current?.click()}>
            <ImagePlus size={16} /> {t("Fotky, video, zvuk")}
          </Tlacitko>
        </div>
        {diktat.hlaska ? <Varovani text={diktat.hlaska} /> : null}

        {!text.trim() && !navazuje && !diktat.bezi ? (
          <>
            <div className="flex flex-wrap gap-2">
              {PRIKLADY.map((p) => (
                <button key={p} type="button" onClick={() => setText(t(p))} className="rounded-full border border-obrys px-3.5 py-2 text-[13px] text-mid hover:border-obrys-silny hover:text-hi">
                  {t(p)}
                </button>
              ))}
            </div>
            <div className="rounded-vyber bg-plocha3/50">
              <button type="button" onClick={() => setCoUmim((v) => !v)} aria-expanded={coUmim} className="flex w-full items-center gap-2 px-3.5 py-2.5 text-left text-sm font-semibold text-hi">
                <span className="flex-1">{t("Co všechno umím")}</span>
                {coUmim ? <ChevronUp size={16} /> : <ChevronDown size={16} />}
              </button>
              {coUmim ? (
                <div className="grid gap-1 px-3.5 pb-3">
                  <Napoveda>{t("Ovládám všechny karty. Klikni na příklad a uprav si ho.")}</Napoveda>
                  {CO_UMIM.map(([oblast, priklad]) => (
                    <button key={oblast} type="button" onClick={() => setText(t(priklad))} className="rounded-[8px] px-1 py-1.5 text-left hover:bg-plocha3">
                      <span className="block text-xs font-semibold text-akcent">{t(oblast)}</span>
                      <span className="block text-sm text-hi">{t(priklad)}</span>
                    </button>
                  ))}
                </div>
              ) : null}
            </div>
          </>
        ) : null}

        <Chyba text={hlaska} />
        <div className="grid gap-2">
          <Tlacitko onClick={odesli} disabled={!!procNe} className="w-full">
            <Wand2 size={16} /> {odesilam ? t("Odesílám…") : navazuje ? t("Upravit výsledek") : t("Vytvořit")}
          </Tlacitko>
          {procNe && procNe !== nejdePocitac ? <Napoveda>{procNe}</Napoveda> : null}
          <Napoveda>{t("Zadání, přiložené fotky a jména z tvé knihovny jdou ke Claudovi do cloudu. Obrázky, videa a zvuk vznikají na tvém počítači.")}</Napoveda>
        </div>

        <div>
          <button type="button" onClick={() => setVolby((v) => !v)} aria-expanded={volby} className="inline-flex items-center gap-1 text-sm font-semibold text-mid hover:text-hi">
            {volby ? <ChevronUp size={16} /> : <ChevronDown size={16} />} {t("Nastavení Asistenta")}
          </button>
          {volby ? (
            <div className="mt-3 grid gap-3">
              <fieldset className="grid gap-1.5">
                <legend className="mb-1 text-sm font-semibold text-hi">{t("Ptát se před spuštěním")}</legend>
                {[
                  ["dlouhe", tk("Jen u delší práce (nad 3 minuty)")],
                  ["vzdy", tk("Vždy ukázat plán a počkat")],
                  ["nikdy", tk("Nikdy, rovnou spustit")],
                ].map(([hodnota, nazev]) => (
                  <label key={hodnota} className="flex items-center gap-2 text-sm text-hi">
                    <input type="radio" name="potvrzovat" checked={potvrzovat === hodnota} onChange={() => { setPotvrzovat(hodnota); uloz("potvrzovat", hodnota); }} />
                    {t(nazev)}
                  </label>
                ))}
              </fieldset>
              {stav.data?.cistic ? (
                <div>
                  <Prepinac zapnuto={cistit} onChange={(v) => { setCistit(v); uloz("cistit", v ? "1" : "0"); }} popisek={t("Opravit přeřeknutí po diktování")} />
                  <Napoveda className="mt-1">{t("Před odesláním text projde modelem na počítači. Význam nemění, trvá pár sekund.")}</Napoveda>
                </div>
              ) : null}
              {typeof stav.data?.limit === "number" ? <Napoveda>{t("Limit Clauda využitý z {n} %.", { n: Math.round(stav.data.limit * 100) })}</Napoveda> : null}
            </div>
          ) : null}
        </div>
      </section>

      {seznam.data && seznam.data.length > 0 ? (
        <section className="grid gap-2">
          <h2 className="text-base font-semibold text-hi">{t("Zakázky")}</h2>
          {                                                                                   }
          {[...seznam.data]
            .sort((a, b) => (CEKA_NA_TEBE.has(a.stav) ? 0 : ZIVE.has(a.stav) ? 1 : 2) - (CEKA_NA_TEBE.has(b.stav) ? 0 : ZIVE.has(b.stav) ? 1 : 2) || b.zalozeno - a.zalozeno)
            .slice(0, 30)
            .map((s) => (
            <RadekZakazky key={s.id} s={s} onOtevri={() => onOtevri(s.id)} onSkryj={() => void skryj(s.id).finally(() => void klient.invalidateQueries({ queryKey: ["asistent-zakazky"] }))} />
          ))}
        </section>
      ) : null}
    </>
  );
}

function stavSeznamu(s: AsSouhrn): string {
  switch (s.stav) {
    case "HOTOVO": return t("hotovo");
    case "CHYBA": return t("nepovedlo se");
    case "ZRUSENO": return t("zastaveno");
    case "OTAZKA": return t("čeká na tvou odpověď");
    case "CEKA_SCHVALENI": return t("čeká na potvrzení");
    case "CEKA_NA_VSTUP": return t("čeká na tvůj vstup");
    case "CEKA_NA_CLAUDA": return t("čeká na Clauda");
    case "BEZI": case "KONTROLA": case "CEKA_NA_GRAFIKU":
      return s.kroku > 0 ? t("běží, krok {n} z {celkem}", { n: Math.min(s.hotovych + 1, s.kroku), celkem: s.kroku }) : t("běží");
    default: return t("plánuje se");
  }
}

const barvaStavu = (stav: string) =>
  stav === "HOTOVO" ? "text-ok" : stav === "CHYBA" ? "text-chyba" : stav === "ZRUSENO" ? "text-low" : CEKA_NA_TEBE.has(stav) ? "text-varovani" : "text-akcent";

function RadekZakazky({ s, onOtevri, onSkryj }: { s: AsSouhrn; onOtevri: () => void; onSkryj: () => void }) {
  const prvni = s.vysledek.find(jeObraz);
  return (
    <div className="karta flex items-center gap-3 p-2.5">
      <button type="button" onClick={onOtevri} className="flex min-w-0 flex-1 items-center gap-3 text-left">
        <span className="flex h-14 w-14 shrink-0 items-center justify-center overflow-hidden rounded-vyber bg-plocha3 text-low">
          {prvni ? <NahledVystupu vystup={vystup(prvni)} sirka={256} className="nahled-vysledku h-full w-full object-cover" /> : ZIVE.has(s.stav) ? <Loader2 size={18} className="animate-spin text-akcent" /> : <Wand2 size={18} />}
        </span>
        <span className="min-w-0">
          <span className="line-clamp-2 text-[15px] text-hi">{s.shrnuti || s.text}</span>
          <span className={`text-xs ${barvaStavu(s.stav)}`}>
            {stavSeznamu(s)}
            {s.zalozeno ? ` · ${new Date(s.zalozeno * 1000).toLocaleString(undefined, { day: "numeric", month: "numeric", hour: "numeric", minute: "2-digit" })}` : ""}
          </span>
        </span>
      </button>
      {!ZIVE.has(s.stav) ? (
        <button type="button" onClick={onSkryj} className="rounded-full p-2 text-low hover:text-hi" aria-label={t("Odebrat zakázku ze seznamu")}>
          <X size={16} />
        </button>
      ) : null}
    </div>
  );
}

function kdoPracuje(z: AsZakazka): string {
  switch (z.stav) {
    case "PLANUJE": return t("Claude sestavuje plán");
    case "OTAZKA": return t("Claude se potřebuje zeptat");
    case "CEKA_SCHVALENI": return t("Plán čeká na tvé potvrzení");
    case "CEKA_NA_GRAFIKU": return t("Čeká na grafiku, na počítači se hraje");
    case "CEKA_NA_CLAUDA": return t("Čeká, až Claude dokončí jinou zakázku");
    case "CEKA_NA_VSTUP":
      return z.vstup?.druh === "maska" ? t("Čeká na tebe: označ místo na fotce") : z.vstup?.druh === "policko" ? t("Čeká na tebe: vyber políčko")
        : z.vstup?.druh === "snimek" ? t("Čeká na tebe: vyber snímek videa") : z.vstup?.druh === "fotka" ? t("Čeká na tebe: přidej fotku") : t("Čeká na tvůj vstup");
    case "BEZI": return t("Počítač pracuje");
    case "KONTROLA": return t("Claude kontroluje výsledek");
    case "HOTOVO": return t("Hotovo");
    case "ZRUSENO": return t("Zastaveno");
    case "CHYBA": return t("Nepovedlo se");
    default: return "";
  }
}

function Zakazka({
  z, pripojeno, jazyk, onZpet, onUprav, onZnovuCist,
}: {
  z: AsZakazka;
  pripojeno: boolean;
  jazyk: string;
  onZpet: () => void;
  onUprav: () => void;
  onZnovuCist: () => void;
}) {
  const [podrobne, setPodrobne] = useState(false);
  const [nahled, setNahled] = useState<ObrazekVystupu | null>(null);
  const [hlaska, setHlaska] = useState<string | null>(null);
  const [pracuji, setPracuji] = useState(false);
  const [jakVzniklo, setJakVzniklo] = useState(false);
  const [zmena, setZmena] = useState<string | null>(null);
  const navigace = useNavigate();
  const zivy = ZIVE.has(z.stav);
  const aktualni = z.kroky.find((k) => k.stav === "bezi") ?? z.kroky.find((k) => k.stav === "ceka");
  const bezici = z.kroky.find((k) => k.stav === "bezi");
  const [ted, setTed] = useState(() => Date.now());
  useEffect(() => {
    if (z.stav !== "BEZI") return;
    const casovac = window.setInterval(() => setTed(Date.now()), 1000);
    return () => window.clearInterval(casovac);
  }, [z.stav]);
  const beziS = bezici?.zacatek ? Math.max(0, Math.floor(ted / 1000 - bezici.zacatek)) : null;
  const radekBehu = z.stav === "BEZI" && bezici
    ? [
        beziS !== null ? t("běží {cas}", { cas: `${Math.floor(beziS / 60)}:${String(beziS % 60).padStart(2, "0")}` }) : null,
        bezici.poznamka || null,
      ].filter(Boolean).join(" · ")
    : "";

  const akce = async (co: () => Promise<unknown>, znovuCist = false) => {
    if (pracuji) return;
    setHlaska(null);
    setPracuji(true);
    try {
      await co();
      if (znovuCist) onZnovuCist();
    } catch (e) {
      setHlaska(e instanceof Odmitnuto ? e.message : t("Počítač neodpovídá. Zkus to znovu."));
      if (e instanceof Odmitnuto && ["odpovezeno", "verze", "vstup"].includes(e.kod)) onZnovuCist();
    } finally {
      setPracuji(false);
    }
  };

  const [dotazPrepsat, setDotazPrepsat] = useState<string | null>(null);
  const otevriVKarte = (prepsat = false) =>
    void akce(async () => {
      setDotazPrepsat(null);
      let v: { karta: string; prepsano: boolean };
      try {
        v = await doKarty(z.id, prepsat);
      } catch (e) {
        if (e instanceof Odmitnuto && e.kod === "prepsat") {
          setDotazPrepsat(e.message);
          return;
        }
        throw e;
      }
      const cil = KARTY.find((k) => k.id === v.karta);
      if (!cil) throw new Odmitnuto(t("Tenhle krok nejde otevřít v kartě."));
      if (v.prepsano) chciPokracovat(v.karta);
      void navigace(cil.cesta);
    });
  const doKartyKrok = krokDoKarty(z);
  const tlacitkoDoKarty = doKartyKrok ? (
    <Tlacitko druh="vedlejsi" disabled={pracuji} onClick={() => otevriVKarte()}>
      <SlidersHorizontal size={14} /> {doKartyKrok.nazev ? t("Otevřít v kartě {karta}", { karta: t(doKartyKrok.nazev) }) : t("Otevřít v kartě")}
    </Tlacitko>
  ) : null;

  const podtitul =
    z.stav === "BEZI" && aktualni
      ? t("Krok {n} z {celkem}: {co}", { n: z.kroky.indexOf(aktualni) + 1, celkem: z.kroky.length, co: aktualni.prubeh })
      : z.stav === "PLANUJE" || z.stav === "KONTROLA"
        ? (z.zaznam.findLast((r) => r.kdo === "claude")?.text ?? z.stavText)
        : z.stav === "HOTOVO"
          ? z.shrnuti
          : z.stav === "CEKA_NA_GRAFIKU" || z.stav === "CEKA_NA_CLAUDA"
            ? z.stavText
            : "";

  return (
    <>
      <div>
        <button type="button" onClick={onZpet} className="text-sm font-semibold text-akcent hover:text-hi">
          ← {t("Zpět na zadání")}
        </button>
      </div>
      {                                                                    }
      <section className="karta sticky top-2 z-10 grid gap-3 p-4" aria-live="polite">
        <div className="flex items-center gap-3">
          {zivy && z.kdo === "claude" ? (
            <span className="h-3 w-3 shrink-0 animate-pulse rounded-full bg-primarni" aria-hidden />
          ) : zivy && z.kdo === "pocitac" ? (
            <Monitor size={18} className="shrink-0 text-akcent" aria-hidden />
          ) : (
            <span className={`h-3 w-3 shrink-0 rounded-full ${z.stav === "HOTOVO" ? "bg-ok" : z.stav === "CHYBA" ? "bg-chyba" : z.stav === "ZRUSENO" ? "bg-low" : "bg-varovani"}`} aria-hidden />
          )}
          <div className="min-w-0">
            <div className="text-base font-semibold text-hi">{kdoPracuje(z)}</div>
            {podtitul ? <div className="line-clamp-3 text-sm text-mid">{podtitul}</div> : null}
            {radekBehu ? <div className="text-xs text-akcent">{radekBehu}</div> : null}
          </div>
        </div>
        {z.stav === "BEZI" && z.kroky.length > 0 ? (
          <div className="h-1.5 overflow-hidden rounded-full bg-plocha3" role="progressbar" aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(postup(z) * 100)}>
            <div className="h-full rounded-full bg-akcent transition-[width] duration-500" style={{ width: `${Math.round(postup(z) * 100)}%` }} />
          </div>
        ) : null}
      </section>

      {!pripojeno && zivy ? <Varovani text={t("Navazuji spojení s počítačem. Práce na počítači běží dál.")} /> : null}
      <Chyba text={hlaska} />
      {dotazPrepsat ? (
        <section className="karta grid gap-3 border border-varovani p-4" role="alertdialog" aria-label={t("Přepsat rozdělanou kartu?")}>
          <div className="text-sm font-semibold text-hi">{t("Přepsat rozdělanou kartu?")}</div>
          <div className="text-sm text-mid">{dotazPrepsat}</div>
          <div className="flex flex-wrap gap-2">
            <Tlacitko druh="vedlejsi" disabled={pracuji} onClick={() => setDotazPrepsat(null)}>{t("Zrušit")}</Tlacitko>
            <Tlacitko disabled={pracuji} onClick={() => otevriVKarte(true)}>{t("Přepsat")}</Tlacitko>
          </div>
        </section>
      ) : null}

      {                                                                                                        }
      {z.stav === "HOTOVO" ? (
        <Vysledek z={z} onNahled={setNahled} onUprav={onUprav} onNove={onZpet} vKarte={tlacitkoDoKarty} />
      ) : z.stav === "CHYBA" || z.stav === "ZRUSENO" ? (
        <section className="grid gap-3">
          {z.stav === "CHYBA" ? <Chyba text={z.chyba?.text} /> : <p className="text-sm text-mid">{t("Zakázka je zastavená. Hotové kroky zůstaly.")}</p>}
          {                                                                                                              }
          {z.stav === "CHYBA" && z.chyba?.akce === "modely" ? (
            <div className="grid gap-1">
              <Tlacitko className="w-fit" onClick={() => void navigace("/sprava-modelu")}>{t("Otevřít chybějící model")}</Tlacitko>
              <Napoveda>{t("Až se model stáhne, vrať se do Asistenta a pokračuj od místa, kde to skončilo.")}</Napoveda>
            </div>
          ) : null}
          {                                                                                   }
          {z.stav === "CHYBA" && z.chyba?.akce === "hlas" ? (
            <div className="grid max-w-md gap-1">
              <VyberHlasu
                povinny
                popisek={t("Vybrat hlas z knihovny")}
                hlas=""
                onChange={(id, nazev) => {
                  if (id && !pracuji) void akce(() => zopakuj(z.id, vetaOHlasu(id, nazev)), true);
                }}
              />
              <Napoveda>{t("Vyber hlas a Asistent s ním bude pokračovat.")}</Napoveda>
            </div>
          ) : null}
          <div className="flex flex-wrap gap-2 [&>button]:h-auto [&>button]:min-h-11 [&>button]:max-w-full [&>button]:whitespace-normal [&>button]:py-2">
            <Tlacitko druh="vedlejsi" onClick={onZpet}>{t("Zadat něco nového")}</Tlacitko>
            {z.stav === "ZRUSENO" || z.chyba?.opakovat !== false ? (
              <Tlacitko className="flex-1" disabled={pracuji} onClick={() => void akce(() => zopakuj(z.id), true)}>
                {z.kroky.some((k) => k.stav === "hotovo") ? t("Pokračovat od místa, kde to skončilo") : t("Zkusit znovu")}
              </Tlacitko>
            ) : null}
            {z.kroky.length > 0 ? tlacitkoDoKarty : null}
          </div>
        </section>
      ) : z.stav === "OTAZKA" && z.otazky.length > 0 ? (
        <Otazky key={`${z.verze}:${z.otazkyVerze}`} z={z} jazyk={jazyk} pracuji={pracuji} onOdpoved={(o) => void akce(() => odpovez(z.id, o, z.otazkyVerze))} />
      ) : z.stav === "CEKA_NA_VSTUP" && z.vstup ? (
        <Vstup key={z.vstup.krok} z={z} v={z.vstup} jazyk={jazyk} pracuji={pracuji} onVstup={(vstup) => void akce(() => dejVstup(z.id, z.vstup?.krok ?? "", vstup))} />
      ) : z.stav === "CEKA_SCHVALENI" && z.zvolil.length > 0 ? (
        <section className="grid gap-2 rounded-karta border border-varovani/60 bg-plocha1 p-4">
          <div className="text-sm font-semibold text-varovani">{t("Co Claude zvolil za tebe")}</div>
          <dl className="grid gap-2">
            {z.zvolil.map((v) => (
              <div key={v.co + v.hodnota}>
                <dt className="text-sm font-semibold text-hi">{v.co}: {v.hodnota}</dt>
                {v.proc ? <dd className="text-xs text-mid">{v.proc}</dd> : null}
              </div>
            ))}
          </dl>
          <Napoveda>{t("Nesedí něco? Dej Změnit plán a napiš, co má být jinak.")}</Napoveda>
        </section>
      ) : null}

      {z.text ? <p className="text-sm leading-relaxed text-mid">„{z.text}“</p> : null}
      {z.stav === "HOTOVO" && (z.kroky.length > 0 || z.zaznam.length > 0) ? (
        <button type="button" onClick={() => setJakVzniklo((v) => !v)} aria-expanded={jakVzniklo} className="karta flex items-center gap-2 px-4 py-3 text-left text-sm font-semibold text-hi">
          <span className="flex-1">{t("Jak to vzniklo")}</span>
          {jakVzniklo ? <ChevronUp size={16} /> : <ChevronDown size={16} />}
        </button>
      ) : null}

      {(z.stav !== "HOTOVO" || jakVzniklo) && (z.kroky.length > 0 || z.zaznam.length > 0) ? (
        <div className="grid grid-cols-2 gap-1 rounded-vyber bg-plocha3/70 p-1" role="tablist">
          {[
            [false, tk("Plán")],
            [true, tk("Podrobně")],
          ].map(([hodnota, nazev]) => (
            <button
              key={String(hodnota)}
              type="button"
              role="tab"
              aria-selected={podrobne === hodnota}
              onClick={() => setPodrobne(hodnota as boolean)}
              className={`rounded-[10px] py-2 text-sm ${podrobne === hodnota ? "bg-plocha1 font-semibold text-hi" : "text-mid hover:text-hi"}`}
            >
              {t(nazev as string)}
            </button>
          ))}
        </div>
      ) : null}
      {z.stav === "HOTOVO" && !jakVzniklo ? null : podrobne ? <Podrobne z={z} /> : <Plan z={z} onNahled={setNahled} />}

      {z.stav === "CEKA_SCHVALENI" ? (
        <section className="karta sticky bottom-[calc(4.75rem+env(safe-area-inset-bottom))] z-10 grid gap-3 p-4 md:bottom-4">
          {zmena !== null ? (
            <>
              <label className="grid gap-1.5 text-[15px] text-hi">
                {t("Co mám na plánu změnit?")}
                <textarea
                  value={zmena}
                  onChange={(e) => setZmena(e.target.value)}
                  rows={2}
                  placeholder={t("Například: kratší video, na šířku, jiný model")}
                  className="w-full resize-y rounded-vyber border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi placeholder:text-low focus:border-primarni focus:outline-none"
                />
              </label>
              <div className="flex flex-wrap gap-2 [&>button]:h-auto [&>button]:min-h-11 [&>button]:max-w-full [&>button]:whitespace-normal [&>button]:py-2">
                <Tlacitko druh="vedlejsi" disabled={pracuji} onClick={() => setZmena(null)}>{t("Zpět")}</Tlacitko>
                <Tlacitko className="flex-1" disabled={pracuji || !zmena.trim()} onClick={() => void akce(() => zmenPlan(z.id, zmena.trim(), z.kPotvrzeni)).then(() => setZmena(null))}>
                  {t("Upravit plán")}
                </Tlacitko>
              </div>
            </>
          ) : (
            <>
              <div className="text-[15px] text-hi">{z.odhadS !== null ? t("Zabere to {doba}. Spustit?", { doba: doba(z.odhadS) }) : t("Dobu předem odhadnout nejde. Spustit?")}</div>
              <div className="flex flex-wrap gap-2 [&>button]:h-auto [&>button]:min-h-11 [&>button]:max-w-full [&>button]:whitespace-normal [&>button]:py-2">
                <Tlacitko druh="vedlejsi" disabled={pracuji} onClick={() => void akce(() => zastav(z.id))}>{t("Zrušit")}</Tlacitko>
                <Tlacitko druh="vedlejsi" disabled={pracuji} onClick={() => setZmena("")}>{t("Změnit plán")}</Tlacitko>
                <Tlacitko className="flex-1" disabled={pracuji} onClick={() => void akce(() => schval(z.id, z.kPotvrzeni))}>{t("Spustit")}</Tlacitko>
              </div>
            </>
          )}
        </section>
      ) : zivy ? (
        <div className="flex flex-wrap items-center gap-3">
          <Napoveda className="min-w-0 flex-1">{CEKA_NA_TEBE.has(z.stav) ? t("Zakázka počká, až se vrátíš.") : t("Stránku můžeš zavřít, na počítači to poběží dál.")}</Napoveda>
          <Tlacitko
            druh="varovne"
            disabled={pracuji}
            onClick={() => {
              if (window.confirm(t("Zastavit zakázku? Rozdělaný krok se zahodí, hotové kroky zůstanou."))) void akce(() => zastav(z.id));
            }}
          >
            <Square size={14} /> {t("Zastavit")}
          </Tlacitko>
        </div>
      ) : null}

      {nahled ? <Lightbox soubor={nahled} popis={z.shrnuti} onClose={() => setNahled(null)} /> : null}
    </>
  );
}

function Uzel({ stav, postupKroku, cil }: { stav: string; postupKroku: number | null; cil?: boolean }) {
  const r = 10;
  const obvod = 2 * Math.PI * r;
  return (
    <svg width="28" height="28" viewBox="0 0 28 28" className="shrink-0" aria-hidden>
      {stav === "hotovo" ? (
        <>
          <circle cx="14" cy="14" r={r} className="fill-ok" />
          {cil ? <circle cx="14" cy="14" r="3.5" fill="#fff" /> : <path d="M9.5 14.2l3 3 6-6.4" fill="none" stroke="#fff" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />}
        </>
      ) : stav === "chyba" ? (
        <>
          <circle cx="14" cy="14" r={r} className="fill-chyba" />
          <path d="M10.5 10.5l7 7M17.5 10.5l-7 7" stroke="#fff" strokeWidth="2.2" strokeLinecap="round" />
        </>
      ) : stav === "bezi" ? (
        <>
          <circle cx="14" cy="14" r={r} className="fill-akcent/15 stroke-obrys" strokeWidth="2" />
          {postupKroku !== null && postupKroku > 0 ? (
            <circle cx="14" cy="14" r={r} fill="none" className="stroke-akcent" strokeWidth="3" strokeLinecap="round" strokeDasharray={`${obvod * Math.min(1, postupKroku)} ${obvod}`} transform="rotate(-90 14 14)" />
          ) : (
            <circle cx="14" cy="14" r={r} fill="none" className="origin-center animate-spin stroke-akcent" strokeWidth="3" strokeLinecap="round" strokeDasharray={`${obvod / 4} ${obvod}`} style={{ transformBox: "fill-box" }} />
          )}
          <circle cx="14" cy="14" r="3" className="fill-akcent" />
        </>
      ) : (
        <circle cx="14" cy="14" r={r} fill="none" className="stroke-obrys-silny" strokeWidth="2" />
      )}
    </svg>
  );
}

function RadekOsy({ stav, postupKroku, cil, posledni, hotovoPod, children }: { stav: string; postupKroku: number | null; cil?: boolean; posledni?: boolean; hotovoPod: boolean; children: ReactNode }) {
  return (
    <div className="flex gap-3">
      <div className="flex flex-col items-center">
        <Uzel stav={stav} postupKroku={postupKroku} cil={cil} />
        {posledni ? null : <div className={`w-0 flex-1 border-l-2 ${hotovoPod ? "border-ok" : "border-dashed border-obrys-silny"}`} />}
      </div>
      <div className="min-w-0 flex-1 pb-4 pt-0.5">{children}</div>
    </div>
  );
}

function stavKroku(k: AsKrok): string {
  switch (k.stav) {
    case "bezi": return t("běží");
    case "hotovo": return t("hotovo");
    case "chyba": return t("chyba");
    case "zruseno": return t("zastaveno");
    default: return t("čeká");
  }
}

function Plan({ z, onNahled }: { z: AsZakazka; onNahled: (v: ObrazekVystupu) => void }) {
  const [volby, setVolby] = useState(false);
  if (z.kroky.length === 0) return z.stav === "PLANUJE" ? <p className="text-sm text-mid">{t("Plán se připravuje. Obvykle to trvá do půl minuty.")}</p> : null;
  const hotova = z.stav === "HOTOVO";
  return (
    <section>
      {z.duvod ? <p className="mb-2 text-xs text-varovani">{t("Plán, verze {n}: {duvod}", { n: z.verze, duvod: z.duvod })}</p> : null}
      <RadekOsy stav="hotovo" postupKroku={null} hotovoPod>
        <div className="text-xs font-semibold uppercase tracking-wide text-mid">{t("Tvoje zadání")}</div>
        {z.shrnuti ? <div className="text-[15px] font-semibold text-hi">{z.shrnuti}</div> : null}
      </RadekOsy>
      {z.kroky.map((k, i) => {
        const bezi = k.stav === "bezi";
        const stitky = [
          t("krok {n}", { n: i + 1 }),
          k.nazev ? t(k.nazev) : null,
          k.stav === "ceka" ? (k.odhadS !== null && k.odhadS >= 10 ? doba(k.odhadS) : null) : stavKroku(k),
        ].filter(Boolean);
        const detail = [k.poznamka].filter(Boolean);
        return (
          <RadekOsy key={k.id} stav={k.stav} postupKroku={k.postup} hotovoPod={k.stav === "hotovo"}>
            <div className={`grid gap-1.5 rounded-vyber border p-3 ${bezi ? "border-akcent/60 bg-plocha3/60" : k.stav === "chyba" ? "border-chyba/60 bg-plocha1" : "border-transparent bg-plocha1"}`}>
              <div className="text-[15px] font-semibold text-hi">{bezi ? k.prubeh || k.popis : k.popis}</div>
              <div className={`text-xs ${k.stav === "chyba" ? "text-chyba" : bezi ? "text-akcent" : "text-low"}`}>{stitky.join(" · ")}</div>
              {bezi && detail.length > 0 ? <div className="text-xs text-mid">{detail.join(" · ")}</div> : null}
              {k.chyba ? <div className="text-xs text-chyba">{k.chyba}</div> : null}
              {k.vysledky.length > 0 ? (
                <div className="flex flex-wrap gap-2">
                  {k.vysledky.slice(0, 6).map((s) =>
                    jeObraz(s) ? (
                      <button key={s.soubor} type="button" onClick={() => onNahled(vystup(s))} className="h-[72px] w-[72px] overflow-hidden rounded-[10px] bg-plocha3" aria-label={t("Otevřít výsledek kroku {n}", { n: i + 1 })}>
                        <NahledVystupu vystup={vystup(s)} sirka={256} className="h-full w-full object-cover" />
                      </button>
                    ) : (
                      <a key={s.soubor} href={adresaObrazku(vystup(s))} target="_blank" rel="noreferrer" className="text-xs font-semibold text-akcent hover:text-hi">
                        {s.soubor}
                      </a>
                    ),
                  )}
                </div>
              ) : null}
            </div>
          </RadekOsy>
        );
      })}
      <RadekOsy stav={hotova ? "hotovo" : "ceka"} postupKroku={null} cil posledni hotovoPod={false}>
        <div className={`text-xs font-semibold uppercase tracking-wide ${hotova ? "text-ok" : "text-mid"}`}>{t("Výsledek")}</div>
        {!hotova ? <div className="text-xs text-low">{z.odhadS !== null ? t("Celkem {doba}", { doba: doba(z.odhadS) }) : t("Dobu předem odhadnout nejde.")}</div> : null}
      </RadekOsy>
      {                                                                                   }
      {z.zvolil.length > 0 && z.stav !== "CEKA_SCHVALENI" ? (
        <div>
          <button type="button" onClick={() => setVolby((v) => !v)} aria-expanded={volby} className="inline-flex items-center gap-1 text-sm font-semibold text-mid hover:text-hi">
            {volby ? <ChevronUp size={16} /> : <ChevronDown size={16} />} {t("Co Claude zvolil za tebe ({n})", { n: z.zvolil.length })}
          </button>
          {volby ? (
            <dl className="mt-2 grid gap-2">
              {z.zvolil.map((v) => (
                <div key={v.co + v.hodnota}>
                  <dt className="text-sm text-hi">{v.co}: {v.hodnota}</dt>
                  {v.proc ? <dd className="text-xs text-low">{v.proc}</dd> : null}
                </div>
              ))}
            </dl>
          ) : null}
        </div>
      ) : null}
    </section>
  );
}

function Podrobne({ z }: { z: AsZakazka }) {
  const [rozbalene, setRozbalene] = useState<ReadonlySet<number>>(new Set());
  if (z.zaznam.length === 0) return <p className="text-sm text-mid">{t("Zatím žádný záznam.")}</p>;
  return (
    <section className="grid gap-1.5">
      {                                                                                                                     }
      {z.duvod || z.zvolil.length > 0 ? (
        <div className="grid gap-1 rounded-[10px] bg-plocha3/60 px-3 py-2.5">
          <div className="text-sm font-semibold text-hi">{t("Důležitá rozhodnutí")}</div>
          {z.duvod ? <div className="text-xs text-varovani">{t("Plán, verze {n}: {duvod}", { n: z.verze, duvod: z.duvod })}</div> : null}
          {z.zvolil.map((v) => (
            <div key={v.co + v.hodnota} className="text-xs text-mid">
              {v.co}: {v.hodnota}{v.proc ? ` (${v.proc})` : ""}
            </div>
          ))}
          {z.volani > 0 && z.stropVolani > 0 ? <div className="text-xs text-low">{t("Claude volán {n}× z nejvýš {strop}.", { n: z.volani, strop: z.stropVolani })}</div> : null}
        </div>
      ) : null}
      {z.zaznam.map((r, i) => {
        const otevreno = rozbalene.has(i);
        return (
          <div key={i} className="rounded-[10px] bg-plocha1 px-3 py-2">
            <button
              type="button"
              disabled={!r.detail}
              aria-expanded={r.detail ? otevreno : undefined}
              onClick={() => setRozbalene((s) => { const n = new Set(s); if (n.has(i)) n.delete(i); else n.add(i); return n; })}
              className="flex w-full items-start gap-2 text-left text-[13px]"
            >
              <span className="shrink-0 font-kod text-xs text-low">{new Date(r.cas * 1000).toLocaleTimeString()}</span>
              <span className={`shrink-0 font-semibold ${r.kdo === "claude" ? "text-primarni" : r.kdo === "ty" ? "text-varovani" : "text-akcent"}`}>
                {r.kdo === "claude" ? "Claude" : r.kdo === "ty" ? t("Ty") : t("Počítač")}
              </span>
              <span className="min-w-0 flex-1 text-hi">{r.text}</span>
              {r.detail ? otevreno ? <ChevronUp size={14} className="shrink-0 text-low" /> : <ChevronDown size={14} className="shrink-0 text-low" /> : null}
            </button>
            {r.detail && otevreno ? <pre className="mt-2 max-h-80 overflow-auto whitespace-pre-wrap break-words font-kod text-xs text-mid">{r.detail}</pre> : null}
          </div>
        );
      })}
    </section>
  );
}

function Otazky({ z, jazyk, pracuji, onOdpoved }: { z: AsZakazka; jazyk: string; pracuji: boolean; onOdpoved: (odpovedi: string[] | null) => void }) {
  const klicOdpovedi = `${z.id}:${z.otazkyVerze}:${z.otazky.length}`;
  const ulozene = (() => {
    try {
      const j = JSON.parse(cti("odpovedi", "{}")) as { klic?: string; vybrane?: string[]; vlastni?: string[]; otazka?: number };
      return j.klic === klicOdpovedi ? j : null;
    } catch {
      return null;
    }
  })();
  const [vybrane, setVybrane] = useState<string[]>(() => z.otazky.map((o, i) => ulozene?.vybrane?.[i] || o.doporucena));
  const [vlastni, setVlastni] = useState<string[]>(() => z.otazky.map((_, i) => ulozene?.vlastni?.[i] ?? ""));
  const [akt, setAkt] = useState(() => Math.min(Math.max(0, ulozene?.otazka ?? 0), z.otazky.length - 1));
  const [mluvi, setMluvi] = useState(false);
  const [diktuji, setDiktuji] = useState(-1);
  const [slysim, setSlysim] = useState("");
  const diktat = useDiktovani(jazyk);
  const umiMluvit = typeof window !== "undefined" && "speechSynthesis" in window;
  const posledni = akt >= z.otazky.length - 1;

  useEffect(() => uloz("odpovedi", JSON.stringify({ klic: klicOdpovedi, vybrane, vlastni, otazka: akt })), [klicOdpovedi, vybrane, vlastni, akt]);

  const umlkni = () => {
    window.speechSynthesis?.cancel();
    setMluvi(false);
  };
  const poslechni = (j: number) => {
    if (!diktat.umi) return;
    setDiktuji(j);
    setSlysim("");
    diktat.zacni("", setSlysim, true, (receno) => {
      setSlysim("");
      const o = z.otazky[j];
      const odpoved = o ? odpovedZReci(o, receno) : "";
      if (!o || !odpoved) return;
      if (o.moznosti.includes(odpoved)) {
        setVybrane((v) => v.map((x, k) => (k === j ? odpoved : x)));
        setVlastni((v) => v.map((x, k) => (k === j ? "" : x)));
      } else setVlastni((v) => v.map((x, k) => (k === j ? odpoved : x)));
      if (j < z.otazky.length - 1) {
        setAkt(j + 1);
        if (cti("ctiOtazky", "1") === "1") precti(j + 1);
      }
    });
  };
  const precti = (j: number) => {
    const o = z.otazky[j];
    if (!umiMluvit || !o) return;
    window.speechSynthesis.cancel();
    diktat.zavri();
    const uvod = z.otazky.length > 1 ? `${t("Otázka {n} z {celkem}.", { n: j + 1, celkem: z.otazky.length })} ` : "";
    const u = new SpeechSynthesisUtterance(uvod + o.otazka + (o.moznosti.length ? ` ${t("Možnosti:")} ${o.moznosti.join(", ")}.` : ""));
    u.lang = jazyk === "en" ? "en-US" : "cs-CZ";
    u.onend = () => {
      setMluvi(false);
      poslechni(j);
    };
    u.onerror = () => setMluvi(false);
    setMluvi(true);
    window.speechSynthesis.speak(u);
  };
  useEffect(() => {
    if (cti("ctiOtazky", "1") === "1") precti(akt);
    return () => window.speechSynthesis?.cancel();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [z.id, z.verze]);

  return (
    <section className="grid gap-4 rounded-karta border border-varovani/60 bg-plocha1 p-4">
      <div className="flex items-center gap-2">
        <span className="flex-1 text-sm font-semibold text-varovani">
          {z.otazky.length === 1 ? t("Claude se ptá") : t("Claude se ptá: otázka {n} z {celkem}", { n: akt + 1, celkem: z.otazky.length })}
        </span>
        {umiMluvit ? (
          <button
            type="button"
            onClick={() => {
              if (mluvi) {
                umlkni();
                diktat.zavri();
                uloz("ctiOtazky", "0");
              } else {
                uloz("ctiOtazky", "1");
                precti(akt);
              }
            }}
            className="rounded-full p-2 text-mid hover:text-hi"
            aria-label={mluvi ? t("Ukončit hlasový rozhovor") : t("Přečíst otázku nahlas a poslouchat odpověď")}
          >
            {mluvi ? <VolumeX size={18} /> : <Volume2 size={18} />}
          </button>
        ) : null}
      </div>
      {z.otazky.map((o, i) =>
        i < akt ? (
          <button
            key={o.otazka}
            type="button"
            onClick={() => {
              umlkni();
              diktat.zavri();
              setAkt(i);
            }}
            className="grid gap-0.5 rounded-[10px] bg-plocha3/60 px-3 py-2 text-left"
            aria-label={t("Změnit odpověď na otázku {n}", { n: i + 1 })}
          >
            <span className="line-clamp-2 text-xs text-mid">{o.otazka}</span>
            <span className="text-sm font-semibold text-hi">{vlastni[i]?.trim() || vybrane[i] || o.doporucena}</span>
          </button>
        ) : i > akt ? null : (
        <div key={o.otazka} className="grid gap-2">
          <div className="text-base font-semibold text-hi">{o.otazka}</div>
          <div className="flex flex-wrap gap-2">
            {o.moznosti.map((m) => {
              const vybrano = !vlastni[i]?.trim() && vybrane[i] === m;
              return (
                <button
                  key={m}
                  type="button"
                  aria-pressed={vybrano}
                  onClick={() => {
                    umlkni();
                    setVybrane((v) => v.map((x, j) => (j === i ? m : x)));
                    setVlastni((v) => v.map((x, j) => (j === i ? "" : x)));
                  }}
                  className={`rounded-full border px-3.5 py-2 text-sm text-hi ${vybrano ? "border-primarni bg-primarni/25" : "border-obrys hover:border-obrys-silny"}`}
                >
                  {m === o.doporucena ? t("{moznost} (doporučeno)", { moznost: m }) : m}
                </button>
              );
            })}
          </div>
          <div className="flex items-center gap-2">
            <input
              value={vlastni[i] ?? ""}
              onChange={(e) => {
                setVlastni((v) => v.map((x, j) => (j === i ? e.target.value : x)));
                diktat.rucne(e.target.value);
              }}
              placeholder={diktat.bezi && diktuji === i ? slysim || t("Poslouchám…") : t("Nebo odpověz vlastními slovy")}
              aria-label={t("Vlastní odpověď na otázku {n}", { n: i + 1 })}
              className="min-w-0 flex-1 rounded-vyber border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi placeholder:text-low focus:border-primarni focus:outline-none"
            />
            {diktat.umi ? (
              <button
                type="button"
                onClick={() => {
                  umlkni();
                  setDiktuji(i);
                  diktat.prepni(vlastni[i] ?? "", (text) => setVlastni((v) => v.map((x, j) => (j === i ? text : x))));
                }}
                className={`rounded-full p-2 ${diktat.bezi && diktuji === i ? "text-akcent" : "text-mid hover:text-hi"}`}
                aria-label={diktat.bezi && diktuji === i ? t("Ukončit diktování") : t("Odpovědět hlasem")}
              >
                {diktat.bezi && diktuji === i ? <Square size={18} /> : <Mic size={18} />}
              </button>
            ) : null}
          </div>
        </div>
        ),
      )}
      {mluvi ? <Napoveda>{t("Čtu otázku. Až dočtu, poslouchám odpověď.")}</Napoveda> : null}
      {diktat.hlaska ? <Varovani text={diktat.hlaska} /> : null}
      {!posledni ? <Napoveda className="truncate">{t("Další: {otazka}", { otazka: z.otazky[akt + 1]?.otazka ?? "" })}</Napoveda> : null}
      <div className="flex flex-wrap gap-2 [&>button]:h-auto [&>button]:min-h-11 [&>button]:max-w-full [&>button]:whitespace-normal [&>button]:py-2">
        <Tlacitko druh="vedlejsi" disabled={pracuji} onClick={() => { umlkni(); diktat.zavri(); onOdpoved(null); }}>{t("Rozhodni sám")}</Tlacitko>
        {posledni ? (
          <Tlacitko
            className="flex-1"
            disabled={pracuji}
            onClick={() => {
              umlkni();
              const hotove = (posledniText?: string) =>
                onOdpoved(z.otazky.map((o, i) => (i === diktuji && posledniText !== undefined && diktat.bezi ? posledniText.trim() : vlastni[i]?.trim()) || vybrane[i] || o.doporucena));
              if (diktat.bezi) diktat.zavri((text) => hotove(text));
              else hotove();
            }}
          >
            {t("Odpovědět")}
          </Tlacitko>
        ) : (
          <Tlacitko
            className="flex-1"
            onClick={() => {
              umlkni();
              diktat.zavri();
              setAkt(akt + 1);
              if (cti("ctiOtazky", "1") === "1") precti(akt + 1);
            }}
          >
            {t("Další otázka")}
          </Tlacitko>
        )}
      </div>
    </section>
  );
}

function PripojeniClauda({ stav, pripojuji, okno, dotaz, onPotvrdit, onZrusit, onPripojit, onZkontrolovat }: {
  stav: AsStav; pripojuji: boolean; okno: boolean; dotaz: string | null;
  onPotvrdit: () => void; onZrusit: () => void; onPripojit: () => void; onZkontrolovat: () => void;
}) {
  return (
    <section className="grid gap-3 rounded-karta border border-varovani/60 bg-plocha1 p-4">
      <h2 className="text-base font-semibold text-hi">{t("Připoj Clauda")}</h2>
      <p className="text-sm text-mid">{stav.claudeHlaska || t("Asistent potřebuje Claude Code na počítači.")}</p>
      {stav.krokyPripojeni.length > 0 ? (
        <ol className="grid gap-2">
          {stav.krokyPripojeni.map((k, i) => (
            <li key={k} className="flex gap-2.5 text-sm text-hi">
              <span className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full bg-plocha3 text-xs">{i + 1}</span>
              <span className="min-w-0">{k}</span>
            </li>
          ))}
        </ol>
      ) : null}
      {pripojuji ? (
        <p className="flex items-center gap-2 text-sm text-mid">
          <Loader2 size={16} className="animate-spin text-akcent" /> {okno ? t("Na počítači je otevřené okno s přihlášením. Čekám, až se přihlásíš.") : t("Ověřuji připojení Clauda")}
        </p>
      ) : null}
      {dotaz ? (
        <div role="alert" className="grid gap-2 rounded-karta bg-plocha2 p-3">
          <p className="text-sm font-semibold text-hi">{t("Otevřít okno na počítači?")}</p>
          <p className="text-sm text-mid">{dotaz}</p>
          <div className="flex flex-wrap gap-2">
            <Tlacitko onClick={onPotvrdit}>{t("Otevřít")}</Tlacitko>
            <Tlacitko druh="vedlejsi" onClick={onZrusit}>{t("Zrušit")}</Tlacitko>
          </div>
        </div>
      ) : null}
      <div className="flex flex-wrap gap-2 [&>button]:h-auto [&>button]:min-h-11 [&>button]:max-w-full [&>button]:whitespace-normal [&>button]:py-2">
        {stav.jdePripojit && !pripojuji && !dotaz ? <Tlacitko onClick={onPripojit}>{t("Připojit Clauda")}</Tlacitko> : null}
        <Tlacitko druh="vedlejsi" onClick={onZkontrolovat}>
          <RefreshCw size={14} /> {t("Zkontrolovat připojení")}
        </Tlacitko>
      </div>
    </section>
  );
}

function Vstup({ z, v, jazyk, pracuji, onVstup }: { z: AsZakazka; v: AsVstup; jazyk: string; pracuji: boolean; onVstup: (vstup: { soubor?: string; hodnota?: string }) => void }) {
  const [maluje, setMaluje] = useState(false);
  const [nahrava, setNahrava] = useState(false);
  const vyberFotky = useRef<HTMLInputElement>(null);
  const [vybrano, setVybrano] = useState(0);
  const [slovy, setSlovy] = useState("");
  const [chyba, setChyba] = useState<string | null>(null);
  const diktat = useDiktovani(jazyk);
  const mrizka = /^(\d+)x(\d+)$/.exec(v.mrizka);
  const sloupcu = Math.min(6, Math.max(1, Number(mrizka?.[1] ?? 3)));
  const radku = Math.min(6, Math.max(1, Number(mrizka?.[2] ?? 3)));
  const pocet = Math.min(24, Math.max(1, v.pocet));
  const volba = vybrano > 0 ? String(vybrano) : slovy.trim();
  return (
    <section className="grid gap-3 rounded-karta border border-varovani/60 bg-plocha1 p-4">
      <div className="text-sm font-semibold text-varovani">{t("Potřebuji tvůj vstup")}</div>
      <div className="text-base font-semibold text-hi">{v.otazka || kdoPracuje(z)}</div>
      <Chyba text={chyba} />
      {v.druh === "maska" ? (
        <>
          <img src={nahledVstupu(v.soubor, 720)} alt={t("Fotka, na které označíš místo")} className="mx-auto max-h-64 w-auto max-w-full rounded-vyber" />
          <Napoveda>{t("Otevře se fotka. Začmárej místo, které se má změnit, a potvrď.")}</Napoveda>
          <Tlacitko disabled={pracuji} onClick={() => setMaluje(true)}>{pracuji ? t("Posílám…") : t("Označit místo na fotce")}</Tlacitko>
          {maluje ? (
            <EditorMasky
              adresaFotky={nahledVstupu(v.soubor, 1536)}
              titulek={v.otazka || t("Začmárej místo, které se má změnit")}
              podtitulek=""
              vyzva={t("Nejdřív začmárej místo na fotce")}
              onHotovo={(maska) => {
                setMaluje(false);
                setChyba(null);
                nahrajObrazek(new File([maska], `asistent_maska_${z.id.slice(0, 12)}_${v.krok}.png`, { type: "image/png" }))
                  .then((soubor) => onVstup({ soubor }))
                  .catch((e: unknown) => setChyba(e instanceof Error ? e.message : t("Masku se nepodařilo nahrát na počítač. Zkus to znovu.")));
              }}
              onZavrit={() => setMaluje(false)}
            />
          ) : null}
        </>
      ) : v.druh === "fotka" ? (
        <>
          <Napoveda>{t("Vyber fotku, zakázka pak bude pokračovat sama.")}</Napoveda>
          <input
            ref={vyberFotky}
            type="file"
            accept="image/*"
            className="hidden"
            aria-label={t("Přidat fotku")}
            onChange={(e) => {
              const fotka = e.target.files?.[0];
              e.target.value = "";
              if (!fotka) return;
              setChyba(null);
              setNahrava(true);
              const pripona = /[.](png|webp|jpe?g)$/i.exec(fotka.name)?.[1] ?? "jpg";
              nahrajObrazek(new File([fotka], `asistent_fotka_${z.id}_${v.krok}.${pripona}`, { type: fotka.type || "image/jpeg" }))
                .then((soubor) => onVstup({ soubor }))
                .catch(() => setChyba(t("Fotku se nepodařilo nahrát na počítač. Zkus to znovu.")))
                .finally(() => setNahrava(false));
            }}
          />
          <Tlacitko disabled={pracuji || nahrava} onClick={() => vyberFotky.current?.click()}>{pracuji || nahrava ? t("Posílám…") : t("Přidat fotku")}</Tlacitko>
        </>
      ) : (
        <>
          {v.druh === "policko" ? (
            <div className="relative mx-auto w-full max-w-[640px] overflow-hidden rounded-vyber bg-plocha3">
              <img src={nahledVstupu(v.soubor, 1280)} alt={t("List s políčky")} className="block w-full" />
              <div className="absolute inset-0 grid" style={{ gridTemplateColumns: `repeat(${sloupcu}, 1fr)`, gridTemplateRows: `repeat(${radku}, 1fr)` }}>
                {Array.from({ length: sloupcu * radku }, (_, i) => i + 1).map((n) => (
                  <button
                    key={n}
                    type="button"
                    aria-pressed={vybrano === n}
                    aria-label={t("Políčko {n}", { n })}
                    onClick={() => { setVybrano(n); setSlovy(""); }}
                    className={`flex items-start justify-start border p-1 ${vybrano === n ? "border-[3px] border-akcent bg-akcent/20" : "border-white/35 hover:bg-white/10"}`}
                  >
                    <span className="rounded bg-black/70 px-1.5 text-xs font-semibold text-white">{n}</span>
                  </button>
                ))}
              </div>
            </div>
          ) : (
            <div className="flex gap-2 overflow-x-auto pb-1">
              {Array.from({ length: pocet }, (_, i) => i + 1).map((n) => (
                <button
                  key={n}
                  type="button"
                  aria-pressed={vybrano === n}
                  aria-label={t("Snímek {n}", { n })}
                  onClick={() => { setVybrano(n); setSlovy(""); }}
                  className={`relative h-28 w-40 shrink-0 overflow-hidden rounded-[10px] border bg-plocha3 ${vybrano === n ? "border-[3px] border-akcent" : "border-obrys"}`}
                >
                  <img src={nahledVstupu(v.soubor, 320, (n - 1) / Math.max(1, pocet - 1))} alt="" loading="lazy" className="h-full w-full object-cover" />
                  <span className="absolute left-1 top-1 rounded bg-black/70 px-1.5 text-xs font-semibold text-white">{n}</span>
                </button>
              ))}
            </div>
          )}
          <div className="flex items-center gap-2">
            <input
              value={slovy}
              onChange={(e) => { setSlovy(e.target.value); if (e.target.value.trim()) setVybrano(0); diktat.rucne(e.target.value); }}
              placeholder={diktat.bezi ? t("Poslouchám…") : t("Nebo to řekni slovy: třetí, poslední…")}
              aria-label={t("Výběr slovy")}
              className="min-w-0 flex-1 rounded-vyber border border-obrys bg-plocha2 px-3 py-2 text-sm text-hi placeholder:text-low focus:border-primarni focus:outline-none"
            />
            {diktat.umi ? (
              <button type="button" onClick={() => diktat.prepni(slovy, (text) => { setSlovy(text); if (text.trim()) setVybrano(0); })} className={`rounded-full p-2 ${diktat.bezi ? "text-akcent" : "text-mid hover:text-hi"}`} aria-label={diktat.bezi ? t("Ukončit diktování") : t("Říct to hlasem")}>
                {diktat.bezi ? <Square size={18} /> : <Mic size={18} />}
              </button>
            ) : null}
          </div>
          {diktat.hlaska ? <Varovani text={diktat.hlaska} /> : null}
          <Tlacitko
            disabled={pracuji || (!volba && !diktat.bezi)}
            onClick={() => {
              if (vybrano > 0) onVstup({ hodnota: String(vybrano) });
              else diktat.zavri((text) => { if ((text || slovy).trim()) onVstup({ hodnota: (text || slovy).trim() }); });
            }}
          >
            {pracuji ? t("Posílám…") : vybrano > 0 ? (v.druh === "policko" ? t("Vybrat políčko {n}", { n: vybrano }) : t("Vybrat snímek {n}", { n: vybrano })) : t("Potvrdit výběr")}
          </Tlacitko>
          {!volba ? <Napoveda>{v.druh === "policko" ? t("Klikni na políčko, nebo ho řekni slovy.") : t("Klikni na snímek, nebo ho řekni slovy.")}</Napoveda> : null}
        </>
      )}
    </section>
  );
}

function Vysledek({ z, onNahled, onUprav, onNove, vKarte }: { z: AsZakazka; onNahled: (v: ObrazekVystupu) => void; onUprav: () => void; onNove: () => void; vKarte: ReactNode }) {
  const hlavni = z.vysledek[0];
  return (
    <section className="grid gap-3">
      {hlavni && jeZvuk(hlavni) ? (
        <div className="grid gap-2 rounded-karta bg-plocha3/60 p-3">
          {                                                                                    }
          <p className="flex items-baseline justify-between gap-3 text-sm">
            <span className="min-w-0 break-all font-semibold text-hi">{hlavni.soubor}</span>
            {delka(hlavni) ? <span className="shrink-0 tabular-nums text-mid">{delka(hlavni)}</span> : null}
          </p>
          <audio controls src={adresaObrazku(vystup(hlavni))} className="w-full" />
        </div>
      ) : hlavni && JE_VIDEO.test(hlavni.soubor) ? (
        <video controls playsInline src={adresaObrazku(vystup(hlavni))} className="max-h-[70vh] w-full rounded-karta bg-black" />
      ) : hlavni && jeObraz(hlavni) ? (
        <button type="button" onClick={() => onNahled(vystup(hlavni))} className="overflow-hidden rounded-karta bg-plocha3" aria-label={t("Otevřít výsledek v plné velikosti")}>
          <img src={adresaObrazku(vystup(hlavni))} alt={z.shrnuti} className="mx-auto max-h-[70vh] w-auto max-w-full" />
        </button>
      ) : hlavni ? (
        <a href={adresaObrazku(vystup(hlavni))} target="_blank" rel="noreferrer" className="text-sm font-semibold text-akcent hover:text-hi">{hlavni.soubor}</a>
      ) : null}
      {z.vysledek.length > 1 ? (
        <div className="flex flex-wrap gap-2">
          {z.vysledek.slice(1, 9).filter(jeObraz).map((s) => (
            <button key={s.soubor} type="button" onClick={() => onNahled(vystup(s))} className="h-20 w-20 overflow-hidden rounded-[10px] bg-plocha3" aria-label={t("Otevřít další výsledek")}>
              <NahledVystupu vystup={vystup(s)} sirka={256} className="h-full w-full object-cover" />
            </button>
          ))}
        </div>
      ) : null}
      {z.vysledekText && z.vysledek.length === 0 ? <div className="karta whitespace-pre-wrap p-4 text-sm leading-relaxed text-hi">{z.vysledekText}</div> : null}
      {                                                                                  }
      {z.vysledek.length === 0 && !z.vysledekText ? (
        <div className="karta p-4 text-sm leading-relaxed text-hi">
          {z.vysledekKoncept ? t("Karta je připravená. Otevři ji a pokračuj v ní.") : t("Hotovo. Tahle zakázka nevytvořila žádný soubor.")}
        </div>
      ) : null}
      {z.kontrola ? (
        z.kontrola.sedi ? (
          <div className="rounded-vyber border border-ok/50 bg-ok/10 px-4 py-3 text-sm leading-relaxed text-hi">{t("Claude výsledek zkontroloval: ") + z.kontrola.text}</div>
        ) : (
          <Varovani text={t("Claude si při kontrole všiml: ") + z.kontrola.text} />
        )
      ) : null}
      {z.vysledek.length > 0 ? <Napoveda>{t("Výsledek najdeš i v Galerii.")}</Napoveda> : null}
      <div className="flex flex-wrap gap-2 [&>button]:h-auto [&>button]:min-h-11 [&>button]:max-w-full [&>button]:whitespace-normal [&>button]:py-2">
        <Tlacitko druh="vedlejsi" onClick={onNove}>{t("Zadat něco nového")}</Tlacitko>
        <Tlacitko className="flex-1" onClick={onUprav}>{t("Uprav to")}</Tlacitko>
        {vKarte}
      </div>
    </section>
  );
}
