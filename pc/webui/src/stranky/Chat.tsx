import { useEffect, useRef, useState, type ReactNode } from "react";
import { useQuery } from "@tanstack/react-query";
import { Copy, History, MessageSquare, Plus, Trash2, Volume2, VolumeX } from "lucide-react";
import { Chyba, Pilulka, Posuvnik, Tlacitko } from "../ui/prvky";
import { PoleZadani, Sekce, type CastiFormulare } from "../ui/formular";
import { useFormular } from "../stav/formular";
import { t, tk } from "../i18n";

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
  zprava: string;
}

const VYCHOZI: Stav = { model: "gemma", premyslet: false, web: true, system: "", tempo: 1, konverzace: [], aktivni: null, beh: null, zprava: "" };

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
      setChyba(t("Chat selhal: {chyba}", { chyba: r.chyba }));
    } else if (r.konec) {
      upravOdpoved(id, (m) => ({ ...m, model: r.model, tokS: r.tok_s }));
    }
  };

  const dokonci = () => {
    setPise(false);
    setHlaska(null);
    uprav({ beh: null });
  };

  const obnoveno = useRef(false);
  useEffect(() => {
    if (obnoveno.current || !s.beh) return;
    obnoveno.current = true;
    const { uloha, konverzace, od } = s.beh;
    setPise(true);
    void fetch(`${ZAKLAD}/uloha/${encodeURIComponent(uloha)}?od=${od}`)
      .then((o) => ctiProud(o, (r) => zpracuj(konverzace, r)))
      .catch((e: Error) => setChyba(e.message))
      .finally(dokonci);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    konecSeznamu.current?.scrollIntoView({ block: "end" });
  }, [rozhovor?.zpravy.length]);

  const posli = async () => {
    const text = s.zprava.trim();
    if (!text || pise) return;
    setChyba(null);
    const id = rozhovor?.id ?? noveId();
    const dosud = rozhovor?.zpravy ?? [];
    const zpravy: ZpravaUi[] = [...dosud, { role: "user", obsah: text }];
    uprav((st) => {
      const k: Konverzace = { id, nazev: rozhovor?.nazev || nazevZ(text), zpravy: [...zpravy, { role: "assistant", obsah: "", web: [] }], upraveno: Date.now() };
      return { konverzace: [k, ...st.konverzace.filter((x) => x.id !== id)], aktivni: id, zprava: "" };
    });
    setPise(true);
    try {
      const odpoved = await fetch(`${ZAKLAD}/zprava`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ model: s.model, system: s.system, premyslet: s.premyslet, web: s.web, zpravy: zpravy.map((z) => ({ role: z.role, obsah: z.obsah })) }),
      });
      await ctiProud(odpoved, (r) => {
        if (r.uloha) uprav({ beh: { uloha: r.uloha, konverzace: id, od: 0 } });
        zpracuj(id, r);
      });
    } catch (e) {
      setChyba((e as Error).message);
    } finally {
      dokonci();
    }
  };

  const zastav = () => {
    if (s.beh) void fetch(`${ZAKLAD}/uloha/${encodeURIComponent(s.beh.uloha)}/zrusit`, { method: "POST" });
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
            {s.konverzace.map((k) => (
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
                  title={t("Smazat")}
                  aria-label={t("Smazat")}
                  disabled={pise}
                  onClick={() => uprav((st) => ({ konverzace: st.konverzace.filter((x) => x.id !== k.id), aktivni: st.aktivni === k.id ? null : st.aktivni }))}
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
        <PoleZadani
          hodnota={s.zprava}
          onChange={(v) => uprav({ zprava: v })}
          onOdeslat={() => (pise ? zastav() : void posli())}
          placeholder={t("Napiš zprávu…")}
          popisek={pise ? t("Zastavit") : t("Odeslat")}
          ikona={<MessageSquare size={18} />}
          duvod={pise ? null : !s.zprava.trim() ? t("Napiš zprávu…") : null}
          tichyDuvod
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
            <div className="flex flex-wrap gap-1.5">
              {MODELY.map((m) => (
                <Pilulka key={m.id} aktivni={m.id === s.model} onClick={() => !pise && vyberModel(m.id)}>
                  {m.nazev}
                </Pilulka>
              ))}
            </div>
          ) : (
            <div className="text-sm font-semibold text-hi">{model.nazev}</div>
          )}
          <div className="text-xs text-low">
            {t(model.popis)}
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
