import { useEffect, useRef, useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Copy, History, MessageSquare, Plus, Trash2, Volume2, VolumeX } from "lucide-react";
import { Chyba, Pilulka, Posuvnik, Tlacitko } from "../ui/prvky";
import { PoleZadani, Sekce, VyberModelu, type CastiFormulare } from "../ui/formular";
import { useFormular } from "../stav/formular";
import { t, tk, vetaServeru } from "../i18n";

const KLIC = "pocketcomfy.chat";
const ZAKLAD = "/higgs/chat";
const MODELY = [{ id: "gemma", nazev: "Gemma", popis: tk("Rychlý model, který běží přímo na tvém počítači a dobře umí česky i anglicky.") }];

interface ZpravaUi {
  role: "user" | "assistant";
  obsah: string;
  mysleni?: string;
  model?: string;
  tokS?: number;
  web?: string[];
}

interface Konverzace {
  id: string;
  nazev: string;
  zpravy: ZpravaUi[];
  upraveno: number;
}

interface Stav {
  model: string;
  premyslet: boolean;
  web: boolean;
  system: string;
  tempo: number;
  konverzace: Konverzace[];
  aktivni: string | null;
  beh: { uloha: string; konverzace: string; od: number } | null;
  rozepsane: Record<string, string>;
}

const VYCHOZI: Stav = { model: "gemma", premyslet: false, web: true, system: "", tempo: 1, konverzace: [], aktivni: null, beh: null, rozepsane: {} };
const POKUSU_NAPOJENI = 3;
const VRATIT_MS = 8000;
const pockej = (ms: number) => new Promise((r) => setTimeout(r, ms));

interface StavServeru {
  modely?: { id: string }[];
  bezi?: string | null;
  pocitac_generuje?: boolean;
}

type Radek = { t?: string; r?: string; nastroj?: string; popis?: string; konec?: boolean; tok_s?: number; model?: string; chyba?: string; stav?: string; s?: number; uloha?: string; ping?: boolean };

function nazevZ(text: string): string {
  const prvni = text.trim().split("\n")[0] ?? "";
  return prvni.length > 40 ? `${prvni.slice(0, 40)}…` : prvni;
}

function noveId(): string {
  return typeof crypto !== "undefined" && "randomUUID" in crypto ? crypto.randomUUID() : `k${Date.now()}`;
}

async function ctiProud(odpoved: Response, naRadek: (r: Radek) => void): Promise<void> {
  if (!odpoved.ok || !odpoved.body) throw new Error(t("Počítač teď neodpovídá — odpověď dočtu, jakmile se ozve."));
  const ctecka = odpoved.body.getReader();
  const dekoder = new TextDecoder();
  let zbytek = "";
  for (;;) {
    const { value, done } = await ctecka.read();
    if (done) break;
    zbytek += dekoder.decode(value, { stream: true });
    const radky = zbytek.split("\n");
    zbytek = radky.pop() ?? "";
    for (const r of radky) if (r.trim()) naRadek(JSON.parse(r) as Radek);
  }
  if (zbytek.trim()) naRadek(JSON.parse(zbytek) as Radek);
}

export function FormularChat({ ramec, podPolem }: { ramec: (c: CastiFormulare) => ReactNode; podPolem?: ReactNode }) {
  const [s, uprav] = useFormular<Stav>(KLIC, VYCHOZI);
  const [hlaska, setHlaska] = useState<string | null>(null);
  const [chyba, setChyba] = useState<string | null>(null);
  const [pise, setPise] = useState(false);
  const [cte, setCte] = useState<number | null>(null);
  const [panel, setPanel] = useState<"rozhovory" | null>(null);
  const [system, setSystem] = useState(s.system);
  const [zastavuje, setZastavuje] = useState(false);
  const [smazany, setSmazany] = useState<{ id: string; nazev: string; bylAktivni: boolean } | null>(null);
  const casSmazani = useRef<ReturnType<typeof setTimeout> | null>(null);
  const ulohaBehu = useRef<string | null>(null);
  const precteno = useRef(0);
  const chceZastavit = useRef(false);
  const konecSeznamu = useRef<HTMLDivElement>(null);
  const stavServeru = useQuery({
    queryKey: ["chat", "stav"],
    queryFn: async () => {
      const r = await fetch(`${ZAKLAD}/stav`);
      if (!r.ok) throw new Error(t("Počítač teď neodpovídá — odpověď dočtu, jakmile se ozve."));
      return (await r.json()) as StavServeru;
    },
    refetchInterval: 10_000,
    retry: false,
  });
  const rozhovor = s.konverzace.find((k) => k.id === s.aktivni) ?? null;
  const klicZpravy = s.aktivni ?? "";
  const zprava = s.rozepsane[klicZpravy] ?? "";
  const model = MODELY.find((m) => m.id === s.model) ?? MODELY[0];

  const upravOdpoved = (id: string, z: (m: ZpravaUi) => ZpravaUi) =>
    uprav((st) => ({
      konverzace: st.konverzace.map((k) => {
        if (k.id !== id || !k.zpravy.length) return k;
        const posledni = k.zpravy[k.zpravy.length - 1];
        return posledni.role === "assistant" ? { ...k, zpravy: [...k.zpravy.slice(0, -1), z(posledni)], upraveno: Date.now() } : k;
      }),
    }));

  const zpracuj = (id: string, r: Radek) => {
    if (r.ping || r.uloha) return;
    precteno.current += 1;
    uprav((st) => (st.beh ? { beh: { ...st.beh, od: st.beh.od + 1 } } : {}));
    if (r.stav === "spoustim") setHlaska(t("Spouštím model na počítači… {s} s", { s: r.s ?? 0 }));
    else if (r.nastroj === "hledat") {
      setHlaska(t("Hledám na internetu…"));
      upravOdpoved(id, (m) => ({ ...m, web: [...(m.web ?? []), t("Hledal: {co}", { co: r.popis ?? "" })] }));
    } else if (r.nastroj === "cist") {
      setHlaska(t("Čtu stránku…"));
      upravOdpoved(id, (m) => ({ ...m, web: [...(m.web ?? []), t("Četl: {co}", { co: r.popis ?? "" })] }));
    } else if (r.r) {
      setHlaska(null);
      upravOdpoved(id, (m) => ({ ...m, mysleni: (m.mysleni ?? "") + r.r }));
    } else if (r.t) {
      setHlaska(null);
      upravOdpoved(id, (m) => ({ ...m, obsah: m.obsah + r.t }));
    } else if (r.chyba) {
      setChyba(t("Chat selhal: {chyba}", { chyba: vetaServeru(r) ?? r.chyba }));
    } else if (r.konec) {
      upravOdpoved(id, (m) => ({ ...m, model: r.model, tokS: r.tok_s }));
    }
  };

  const posliZastaveni = async (uloha: string) => {
    try {
      const o = await fetch(`${ZAKLAD}/uloha/${encodeURIComponent(uloha)}/zrusit`, { method: "POST" });
      if (!o.ok) throw new Error();
    } catch {
      chceZastavit.current = false;
      setZastavuje(false);
      setChyba(t("Zastavit se nepovedlo. Zkus to znovu."));
    }
  };

  const ctiDoKonce = async (konverzace: string, prvni?: Response) => {
    let odpoved = prvni;
    let pokusu = 0;
    let hotovo = false;
    while (!hotovo) {
      let radku = 0;
      let konec = false;
      try {
        const o = odpoved ?? (await fetch(`${ZAKLAD}/uloha/${encodeURIComponent(ulohaBehu.current ?? "")}?od=${precteno.current}`));
        odpoved = undefined;
        if (o.status === 404) break;
        await ctiProud(o, (r) => {
          if (r.uloha) {
            ulohaBehu.current = r.uloha;
            uprav({ beh: { uloha: r.uloha, konverzace, od: 0 } });
            if (chceZastavit.current) void posliZastaveni(r.uloha);
          }
          if (!r.ping && !r.uloha) radku += 1;
          if (r.konec || r.chyba) konec = true;
          zpracuj(konverzace, r);
        });
        pokusu = 0;
        hotovo = konec || chceZastavit.current || radku === 0 || !ulohaBehu.current;
      } catch (e) {
        odpoved = undefined;
        pokusu += 1;
        if (!ulohaBehu.current || pokusu > POKUSU_NAPOJENI) {
          setPise(false);
          setHlaska(null);
          setZastavuje(false);
          chceZastavit.current = false;
          if (!ulohaBehu.current) uprav({ beh: null });
          setChyba(ulohaBehu.current ? t("Spojení s počítačem vypadlo. Odpověď na něm běží dál — dočti ji, až se ozve.") : (e as Error).message);
          return;
        }
        setHlaska(t("Spojení vypadlo, zkouším se napojit znovu…"));
        await pockej(2000 * pokusu);
      }
    }
    ulohaBehu.current = null;
    chceZastavit.current = false;
    setPise(false);
    setHlaska(null);
    setZastavuje(false);
    uprav({ beh: null });
  };

  const docti = () => {
    if (!s.beh || pise) return;
    ulohaBehu.current = s.beh.uloha;
    precteno.current = s.beh.od;
    setChyba(null);
    setPise(true);
    void ctiDoKonce(s.beh.konverzace);
  };

  const obnoveno = useRef(false);
  useEffect(() => {
    if (obnoveno.current || !s.beh) return;
    obnoveno.current = true;
    docti();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const smazDoopravdy = (id: string) =>
    uprav((st) => {
      const { [id]: _zprava, ...rozepsane } = st.rozepsane;
      return { konverzace: st.konverzace.filter((x) => x.id !== id), rozepsane };
    });
  const smazRozhovor = (k: Konverzace) => {
    if (casSmazani.current) clearTimeout(casSmazani.current);
    if (smazany) smazDoopravdy(smazany.id);
    setSmazany({ id: k.id, nazev: k.nazev || t("Bez názvu"), bylAktivni: s.aktivni === k.id });
    if (s.aktivni === k.id) uprav({ aktivni: null });
    casSmazani.current = setTimeout(() => {
      casSmazani.current = null;
      setSmazany(null);
      smazDoopravdy(k.id);
    }, VRATIT_MS);
  };
  const vratRozhovor = () => {
    if (!smazany) return;
    if (casSmazani.current) clearTimeout(casSmazani.current);
    casSmazani.current = null;
    if (smazany.bylAktivni) uprav((st) => (st.aktivni === null ? { aktivni: smazany.id } : {}));
    setSmazany(null);
  };
  useEffect(() => () => {
    if (casSmazani.current) clearTimeout(casSmazani.current);
  }, []);

  useEffect(() => {
    konecSeznamu.current?.scrollIntoView({ block: "end" });
  }, [rozhovor?.zpravy.length]);

  const posli = async () => {
    const text = zprava.trim();
    if (!text || pise || s.beh) return;
    setChyba(null);
    const id = rozhovor?.id ?? noveId();
    const dosud = rozhovor?.zpravy ?? [];
    const zpravy: ZpravaUi[] = [...dosud, { role: "user", obsah: text }];
    uprav((st) => {
      const k: Konverzace = { id, nazev: rozhovor?.nazev || nazevZ(text), zpravy: [...zpravy, { role: "assistant", obsah: "", web: [] }], upraveno: Date.now() };
      const { [klicZpravy]: _odeslana, [id]: _stara, ...rozepsane } = st.rozepsane;
      return { konverzace: [k, ...st.konverzace.filter((x) => x.id !== id)], aktivni: id, rozepsane };
    });
    setPise(true);
    ulohaBehu.current = null;
    precteno.current = 0;
    chceZastavit.current = false;
    let odpoved: Response;
    try {
      odpoved = await fetch(`${ZAKLAD}/zprava`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ model: s.model, system: s.system, premyslet: s.premyslet, web: s.web, zpravy: zpravy.map((z) => ({ role: z.role, obsah: z.obsah })) }),
      });
    } catch {
      setPise(false);
      setZastavuje(false);
      setChyba(t("Počítač teď neodpovídá. Zkus to za chvíli znovu."));
      return;
    }
    await ctiDoKonce(id, odpoved);
  };

  const zastav = () => {
    if (zastavuje) return;
    chceZastavit.current = true;
    setZastavuje(true);
    if (ulohaBehu.current) void posliZastaveni(ulohaBehu.current);
  };

  const precti = (i: number, text: string) => {
    if (typeof speechSynthesis === "undefined") return;
    speechSynthesis.cancel();
    if (cte === i) {
      setCte(null);
      return;
    }
    const u = new SpeechSynthesisUtterance(text);
    u.rate = s.tempo;
    u.addEventListener("end", () => setCte(null));
    setCte(i);
    speechSynthesis.speak(u);
  };

  const vyberModel = (id: string) => {
    uprav({ model: id });
    void fetch(`${ZAKLAD}/priprav`, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ model: id }) });
  };

  const bezi = stavServeru.data?.bezi === model.id;
  const zpravy = rozhovor?.zpravy ?? [];

  return ramec({
    souhrn: [model.nazev, s.premyslet ? t("Přemýšlet") : null, s.web ? t("Internet") : null].filter(Boolean).join(" · "),
    pole: (
      <div className="grid gap-3">
        <div className="flex items-center justify-between gap-2">
          <div className="min-w-0 truncate text-sm font-semibold text-hi">{rozhovor?.nazev || t("Rozhovor zatím bez názvu")}</div>
          <div className="flex shrink-0 gap-1">
            <button type="button" title={t("Rozhovory")} aria-label={t("Rozhovory")} onClick={() => setPanel(panel === "rozhovory" ? null : "rozhovory")} className="inline-flex items-center gap-1.5 rounded-full px-2.5 py-2 text-xs font-semibold text-mid hover:text-hi">
              <History size={18} /> <span className="hidden sm:inline">{t("Rozhovory")}</span>
            </button>
            <button type="button" title={t("Nový rozhovor")} aria-label={t("Nový rozhovor")} disabled={pise} onClick={() => uprav({ aktivni: null })} className="inline-flex items-center gap-1.5 rounded-full px-2.5 py-2 text-xs font-semibold text-mid hover:text-hi disabled:opacity-40">
              <Plus size={18} /> <span className="hidden sm:inline">{t("Nový rozhovor")}</span>
            </button>
          </div>
        </div>

        {panel === "rozhovory" ? (
          <div className="grid gap-1 rounded-xl border border-obrys p-2">
            {s.konverzace.length === 0 ? <div className="p-2 text-sm text-low">{t("Zatím žádný rozhovor.")}</div> : null}
            {smazany ? (
              <div role="status" className="flex items-center justify-between gap-2 rounded-lg bg-plocha2 px-2 py-1.5 text-sm text-mid">
                <span className="min-w-0 truncate">{t("Rozhovor „{nazev}“ smazán.", { nazev: smazany.nazev })}</span>
                <Tlacitko mala druh="vedlejsi" onClick={vratRozhovor}>
                  {t("Vrátit")}
                </Tlacitko>
              </div>
            ) : null}
            {s.konverzace.filter((k) => k.id !== smazany?.id).map((k) => (
              <div key={k.id} className="flex items-center gap-2">
                <button
                  type="button"
                  disabled={pise}
                  onClick={() => {
                    uprav({ aktivni: k.id });
                    setPanel(null);
                  }}
                  className={`min-w-0 flex-1 truncate rounded-lg px-2 py-1.5 text-left text-sm ${k.id === s.aktivni ? "bg-primarni/15 text-hi" : "text-mid hover:text-hi"}`}
                >
                  {k.nazev || t("Bez názvu")}
                </button>
                <button
                  type="button"
                  title={t("Smazat rozhovor „{nazev}“", { nazev: k.nazev || t("Bez názvu") })}
                  aria-label={t("Smazat rozhovor „{nazev}“", { nazev: k.nazev || t("Bez názvu") })}
                  disabled={pise || s.beh?.konverzace === k.id}
                  onClick={() => smazRozhovor(k)}
                  className="p-1.5 text-low hover:text-varovani"
                >
                  <Trash2 size={15} />
                </button>
              </div>
            ))}
          </div>
        ) : null}

        {                                                                                                        }
        <div className={zpravy.length ? "grid max-h-[60vh] min-h-40 gap-3 overflow-y-auto rounded-xl border border-obrys p-3" : "grid"}>
          {zpravy.length === 0 ? (
            <div className="flex items-center gap-2 px-1 text-sm text-low">
              <MessageSquare size={16} /> {t("Tady se objeví rozhovor s modelem.")}
            </div>
          ) : null}
          {zpravy.map((z, i) =>
            z.role === "user" ? (
              <div key={i} className="justify-self-end whitespace-pre-wrap rounded-2xl bg-primarni/15 px-3 py-2 text-sm text-hi">
                {z.obsah}
              </div>
            ) : (
              <div key={i} className="grid gap-1.5 text-sm text-hi">
                {z.web?.map((w, j) => (
                  <div key={j} className="text-xs text-low">
                    {w}
                  </div>
                ))}
                {z.mysleni ? (
                  <details className="text-xs text-mid">
                    <summary className="cursor-pointer">{pise && i === zpravy.length - 1 && !z.obsah ? t("Přemýšlí…") : t("Myšlení")}</summary>
                    <div className="whitespace-pre-wrap pt-1">{z.mysleni}</div>
                  </details>
                ) : null}
                <div className="whitespace-pre-wrap">{z.obsah}</div>
                {z.obsah && !(pise && i === zpravy.length - 1) ? (
                  <div className="flex items-center gap-2 text-low">
                    <button type="button" title={cte === i ? t("Zastavit čtení") : t("Přečíst nahlas")} aria-label={cte === i ? t("Zastavit čtení") : t("Přečíst nahlas")} onClick={() => precti(i, z.obsah)} className="p-1 hover:text-hi">
                      {cte === i ? <VolumeX size={14} /> : <Volume2 size={14} />}
                    </button>
                    <button type="button" title={t("Kopírovat")} aria-label={t("Kopírovat")} onClick={() => void navigator.clipboard?.writeText(z.obsah)} className="p-1 hover:text-hi">
                      <Copy size={14} />
                    </button>
                    {z.tokS ? <span className="text-xs">{`${z.tokS.toFixed(1)} tok/s`}</span> : null}
                  </div>
                ) : null}
              </div>
            ),
          )}
          <div ref={konecSeznamu} />
        </div>

        {hlaska ? <div className="text-xs text-mid">{hlaska}</div> : null}
        {                                                                                          }
        {s.beh && !pise ? (
          <div className="flex flex-wrap items-center gap-2 text-sm text-mid">
            <span>{t("Odpověď není dočtená.")}</span>
            <Tlacitko mala onClick={docti}>
              {t("Dočíst odpověď")}
            </Tlacitko>
          </div>
        ) : null}
        <PoleZadani
          hodnota={zprava}
          onChange={(v) => uprav((st) => ({ rozepsane: { ...st.rozepsane, [st.aktivni ?? ""]: v } }))}
          onOdeslat={() => (pise ? zastav() : void posli())}
          placeholder={t("Napiš zprávu…")}
          popisek={zastavuje ? t("Zastavuji…") : pise ? t("Zastavit") : t("Odeslat")}
          ikona={<MessageSquare size={18} />}
          duvod={zastavuje ? t("Zastavuji…") : pise ? null : s.beh ? t("Nejdřív dočti rozepsanou odpověď.") : !zprava.trim() ? t("Napiš zprávu…") : null}
          tichyDuvod
          bezOblibenych
          volitelne={pise}
          chyba={chyba}
          odesila={false}
          pod={podPolem}
        />
      </div>
    ),
    nastaveni: (
      <>
        {stavServeru.isError ? <Chyba text={(stavServeru.error as Error).message} /> : null}
        <Sekce nazev={t("Model")}>
          {                                                                  }
          {MODELY.length > 1 ? (
            <VyberModelu disabled={pise} modely={MODELY.map((m) => ({ id: m.id, title: m.nazev, popis: t(m.popis) }))} zvoleny={s.model} onChange={vyberModel} />
          ) : (
            <div className="text-sm font-semibold text-hi">{model.nazev}</div>
          )}
          <div className="text-xs text-low">
            {MODELY.length === 1 ? t(model.popis) : null}
            {bezi ? ` · ${t("běží")}` : ""}
          </div>
          {stavServeru.data?.pocitac_generuje ? <div className="text-xs text-varovani">{t("Počítač právě generuje obrázek nebo video. Chat počká, až doběhne.")}</div> : null}
        </Sekce>
        <Sekce nazev={t("Volby")}>
          <div className="flex flex-wrap gap-1.5">
            <Pilulka aktivni={s.premyslet} onClick={() => !pise && uprav({ premyslet: !s.premyslet })}>
              {t("Přemýšlet")}
            </Pilulka>
            <Pilulka aktivni={s.web} onClick={() => uprav({ web: !s.web })}>
              {t("Internet")}
            </Pilulka>
          </div>
          <p className="text-xs leading-relaxed text-low">
            {t("Přemýšlet: odpověď si model nejdřív promyslí, je přesnější, ale pomalejší. Internet: k odpovědi dohledá aktuální informace na webu.")}
          </p>
        </Sekce>
        <Sekce nazev={t("Pokyny a předčítání")}>
          <div className="grid gap-3">
            <label className="grid gap-1 text-sm">
              <span className="font-semibold text-hi">{t("Systémové pokyny")}</span>
              <textarea
                value={system}
                onChange={(e) => setSystem(e.target.value)}
                rows={3}
                placeholder={t("Např. Odpovídej stručně a s humorem.")}
                className="rounded-xl border border-obrys bg-pole px-3 py-2 text-hi outline-none focus:border-primarni/60"
              />
              <span className="text-xs text-low">{t("Platí pro každý rozhovor. Model je dostane před tvou první zprávou.")}</span>
            </label>
            <div className="flex flex-wrap gap-2">
              <Tlacitko mala onClick={() => uprav({ system: system.trim() })}>
                {t("Uložit")}
              </Tlacitko>
              <Tlacitko mala druh="vedlejsi" onClick={() => void fetch(`${ZAKLAD}/stop`, { method: "POST" }).then(() => stavServeru.refetch())}>
                {t("Vypnout model na počítači")}
              </Tlacitko>
            </div>
            <span className="text-xs text-low">{t("Vypnutí uvolní paměť grafiky pro obrázky a videa. Při další zprávě se model zase sám zapne.")}</span>
            <Posuvnik popisek={t("Rychlost předčítání")} hodnota={s.tempo} min={0.5} max={2.5} krok={0.25} onChange={(v) => uprav({ tempo: v })} format={(v) => `${v.toFixed(2)}×`} />
          </div>
        </Sekce>
      </>
    ),
  });
}
