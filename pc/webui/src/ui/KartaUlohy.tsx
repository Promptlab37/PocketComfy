import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router";
import { Box, Check, Clapperboard, Copy, Download, ImageIcon, Loader2, Maximize2, Music, RotateCcw, Settings2, UserPlus, Wand2, X, XCircle } from "lucide-react";
import { adresaObrazku, JE_VIDEO } from "../api/comfy";
import { doVideaJakoPostava } from "../api/odeslat";
import { doKarty, odesliStejnymSeedem, odesliZnovu, zadaniKartyZmeneno, znovuSUpravou } from "../api/odeslatKarty";
import { JakToVzniklo } from "./JakToVzniklo";
import { cestaKontroly, KontrolaVidea } from "./KontrolaVidea";
import { casZbyva } from "../stav/prubeh";
import { CESTA_DRUHU, cestaUlohy, JE_MODEL_3D, JE_ZVUK, odeberUlohu, zrusMojiUlohu, type DruhUlohy, type Uloha, type ZivyStav } from "../stav/ulohy";
import { Lightbox } from "./Lightbox";
import { Prohlizec3d } from "./NahledModelu3d";
import { LicenceModelu } from "./LicenceModelu";
import { gb } from "../api/modely";
import { ChybaUlohy } from "./ChybaUlohy";
import { TEXT_NEZKOPIROVANO, TEXT_ZKOPIROVANO, useKopirovani } from "./kopirovani";
import { t, tk, tn } from "../i18n";
import { NahledVystupu } from "./NahledVystupu";

const NAZEV_DRUHU: Record<DruhUlohy, string> = {
  obrazek: tk("Obrázek"),
  video: tk("Video"),
  uprava: tk("Úprava"),
  zvetsit: tk("Zvětšení"),
  storyboard: tk("Storyboard"),
  beh: tk("Obrázek"),
};

export function formatCas(ms: number): string {
  const s = Math.max(0, Math.floor(ms / 1000));
  const m = Math.floor(s / 60);
  const z = s % 60;
  return m > 0 ? `${m}:${z.toString().padStart(2, "0")}` : `${z} s`;
}

export function useTed(aktivni: boolean): number {
  const [ted, setTed] = useState(() => Date.now());
  useEffect(() => {
    if (!aktivni) return;
    const tik = setInterval(() => setTed(Date.now()), 1000);
    return () => clearInterval(tik);
  }, [aktivni]);
  return ted;
}

export function popisStavu(u: Uloha, s: ZivyStav, ted: number): string {
  switch (s.faze) {
    case "ceka":
      if (s.stahovaniModelu)
        return t("Stahuji modely pro kartu… {stazeno} / {celkem}", { stazeno: gb(s.stahovaniModelu.stazeno), celkem: gb(s.stahovaniModelu.celkem) });
      if (s.licence.length) return t("Čekám na souhlas s licencí modelu");
      return s.poradi ? t("Ve frontě · {poradi}. na řadě", { poradi: s.poradi }) : (s.poznamka ?? t("Připravuje se"));
    case "bezi":
      return [
        t("Generuje {procenta} %", { procenta: s.procenta }),
        s.celkem ? s.fazeText : null,
        s.krokFaze ? t("fáze {faze}", { faze: s.krokFaze }) : null,
        s.celkem ? t("krok {krok}/{celkem}", { krok: s.krok, celkem: s.celkem }) : (s.poznamka ?? s.fazeText),
        s.zbyvaS !== null ? t("zbývá asi {cas}", { cas: casZbyva(s.zbyvaS) }) : formatCas(ted - u.odeslano),
      ]
        .filter(Boolean)
        .join(" · ");
    case "hotovo":
      return t("Hotovo za {cas}", { cas: formatCas((s.konec ?? ted) - u.odeslano) });
    case "zruseno":
      return t("Zrušeno");
    default:
      return t("Chyba");
  }
}

function Akce({ onClick, title, children, disabled }: { onClick: () => void; title: string; children: React.ReactNode; disabled?: boolean }) {
  return (
    <button
      type="button"
      onClick={onClick}
      title={title}
      disabled={disabled}
      className="inline-flex items-center gap-1.5 rounded-lg px-2 py-1.5 text-xs font-semibold text-mid transition-colors hover:bg-plocha3 hover:text-hi disabled:opacity-40"
    >
      {children}
    </button>
  );
}

export function KartaUlohy({ uloha: u, stav: s }: { uloha: Uloha; stav: ZivyStav }) {
  const navigace = useNavigate();
  const bezi = s.faze === "ceka" || s.faze === "bezi";
  const ted = useTed(bezi);
  const [velky, setVelky] = useState<number | null>(null);
  const [prace, setPrace] = useState<string | null>(null);
  const [chybaAkce, setChybaAkce] = useState<string | null>(null);
  const [bezSouboru, setBezSouboru] = useState(0);
  const { vysledek: zkopirovano, zkopiruj } = useKopirovani();
  const vystup = s.vystupy[0];
  const video = useRef<HTMLVideoElement>(null);

  const akce = async (nazev: string, fn: () => Promise<unknown>) => {
    setPrace(nazev);
    setChybaAkce(null);
    try {
      await fn();
    } catch (e) {
      setChybaAkce((e as Error).message);
    } finally {
      setPrace(null);
    }
  };

  const znovu = () => akce("znovu", () => odesliZnovu(u));
  const stejnySeed = () => void akce("stejnySeed", () => odesliStejnymSeedem(u));
  const znovuUpravit = () =>
    void akce("upravit", async () => {
      setBezSouboru(0);
      const v = await znovuSUpravou(u, () => window.confirm(t("Přepsat rozpracované zadání?")));
      if (!v.prevzato) return;
      setBezSouboru(v.chybi);
      navigace(cestaUlohy(u));
    });
  const obrazek = u.druh !== "video" && vystup && !JE_VIDEO.test(vystup.filename) && !JE_ZVUK.test(vystup.filename) && !JE_MODEL_3D.test(vystup.filename) ? vystup : null;
  const doDalsi = (kam: "uprava" | "zvetsit") =>
    void akce(kam, async () => {
      await doKarty(obrazek!, kam);
      navigace(CESTA_DRUHU[kam]);
    });

  return (
    <article className="karta overflow-hidden rounded-2xl p-0">
      {                                                                                                          }
      <div className="relative aspect-[4/3] w-full bg-zavoj/40">
        {s.faze === "hotovo" && vystup ? (
          JE_ZVUK.test(vystup.filename) ? (
            <div className="absolute inset-0 flex flex-col items-center justify-center gap-4 px-4">
              <Music size={30} className="text-low" />
              <audio src={adresaObrazku(vystup)} controls preload="metadata" className="w-full" />
            </div>
          ) : JE_MODEL_3D.test(vystup.filename) ? (
            <Prohlizec3d
              src={adresaObrazku(vystup)}
              popis={u.zadani || vystup.filename}
              className="absolute inset-0 block h-full w-full"
              fallback={
                <div className="absolute inset-0 flex flex-col items-center justify-center gap-2 px-4 text-center">
                  <Box size={30} className="text-low" />
                  <span className="font-kod text-xs text-mid">{vystup.filename}</span>
                </div>
              }
            />
          ) : JE_VIDEO.test(vystup.filename) ? (
            <video
              ref={video}
              src={adresaObrazku(vystup)}
              muted
              loop
              autoPlay
              playsInline
              controls
              className="absolute inset-0 h-full w-full bg-zavoj object-contain"
            />
          ) : (
            <button type="button" className="absolute inset-0" onClick={() => setVelky(0)} title={t("Zvětšit náhled")}>
              {                                                                                       }
              <NahledVystupu vystup={vystup} verze={u.promptId} sirka={768} alt={vystup.filename} className="h-full w-full object-contain" />
            </button>
          )
        ) : s.nahled ? (
          <img src={s.nahled} alt={t("Náhled")} className="absolute inset-0 h-full w-full object-contain" />
        ) : (
          <div className={`absolute inset-0 flex items-center justify-center text-low ${bezi ? "pulz" : ""}`}>
            {u.druh === "video" ? <Clapperboard size={30} /> : <ImageIcon size={30} />}
          </div>
        )}
        {s.vystupy.length > 1 ? (
          <div className="absolute bottom-2 right-2 flex gap-1">
            {s.vystupy.map((o, i) => (
              <button
                key={o.filename}
                type="button"
                onClick={() => setVelky(i)}
                aria-label={t("Zvětšit výstup {cislo}", { cislo: i + 1 })}
                className="rounded bg-zavoj/70 px-1.5 py-0.5 font-kod text-xs text-na-zavoji hover:bg-zavoj"
              >
                {i + 1}
              </button>
            ))}
          </div>
        ) : null}
        <span className="absolute left-2 top-2 rounded-full bg-zavoj/65 px-2 py-0.5 text-xs font-semibold text-na-zavoji">
          {u.druh === "video" && u.sekundy ? `${t(NAZEV_DRUHU.video)} · ${u.sekundy} s` : t(u.stitek ?? NAZEV_DRUHU[u.druh] ?? NAZEV_DRUHU.obrazek)}
        </span>
        {                                                                        }
        {!bezi ? (
          <button
            type="button"
            onClick={() => odeberUlohu(u.promptId)}
            title={t("Zavřít (výsledek zůstává v Galerii)")}
            aria-label={t("Zavřít kartu")}
            className="absolute right-2 top-2 rounded-full bg-zavoj/65 p-1 text-na-zavoji/90 hover:bg-zavoj hover:text-na-zavoji"
          >
            <X size={14} />
          </button>
        ) : null}
      </div>

      {bezi ? (
        <div className="h-1 bg-obrys">
          {s.stahovaniModelu ? (
            <div
              className="h-full bg-primarni transition-[width] duration-300"
              style={{ width: `${s.stahovaniModelu.celkem > 0 ? Math.min(100, (s.stahovaniModelu.stazeno / s.stahovaniModelu.celkem) * 100) : 0}%` }}
            />
          ) : (
            <div className={`h-full bg-primarni transition-[width] duration-300 ${s.faze === "ceka" ? "pulz w-full opacity-30" : ""}`} style={s.faze === "bezi" ? { width: `${s.procenta}%` } : undefined} />
          )}
        </div>
      ) : null}
      {bezi && s.licence.length ? <LicenceModelu uloha={u} licence={s.licence} /> : null}

      <div className="grid gap-2 p-3.5">
        <div className="flex items-center gap-2 text-xs">
          {bezi ? <Loader2 size={14} className="animate-spin text-primarni" /> : null}
          <span className={s.faze === "chyba" ? "font-semibold text-chyba" : s.faze === "zruseno" ? "text-varovani" : s.faze === "hotovo" ? "text-ok" : "text-hi"}>
            {popisStavu(u, s, ted)}
          </span>
          <span className="ml-auto truncate text-xs text-low">
            {u.modelTitle} · {u.pomer}
          </span>
        </div>
        <div className="line-clamp-2 text-sm text-mid" title={u.zadani}>
          {u.zadani}
        </div>
        {s.vylepseneZadani && bezi ? (
          <details className="text-xs">
            <summary className="cursor-pointer text-low hover:text-hi">{t("Vylepšené zadání")}</summary>
            <div className="mt-1.5 whitespace-pre-wrap leading-relaxed text-mid">{s.vylepseneZadani}</div>
          </details>
        ) : null}
        {s.faze === "hotovo" ? (
          <JakToVzniklo
            promptId={u.comfyId ?? u.promptId}
            zaloha={{ model: u.modelTitle, seed: u.seed, zadani: u.zadani, vylepsene: s.vylepseneZadani ?? null }}
            zadaniZmeneno={zadaniKartyZmeneno(u)}
            onStejnySeed={stejnySeed}
            disabled={!!prace}
          />
        ) : null}
        {s.faze === "hotovo" && vystup && JE_VIDEO.test(vystup.filename) && cestaKontroly(vystup) ? (
          <KontrolaVidea
            soubor={cestaKontroly(vystup)}
            onSkok={(cas) => {
              if (!video.current) return;
              video.current.currentTime = cas;
              video.current.pause();
            }}
          />
        ) : null}
        {u.poznamky.length ? <div className="text-xs text-varovani">{u.poznamky.join(" ")}</div> : null}
        <ChybaUlohy text={s.chyba} mala />
        <ChybaUlohy text={chybaAkce} mala />
        {bezSouboru ? (
          <div role="status" className="text-xs text-varovani">
            {tn(
              bezSouboru,
              "{n} soubor už na počítači není, zadání se vrátilo bez něj.",
              "{n} soubory už na počítači nejsou, zadání se vrátilo bez nich.",
              "{n} souborů už na počítači není, zadání se vrátilo bez nich.",
            )}
          </div>
        ) : null}
        {zkopirovano && !zkopirovano.ok ? (
          <div role="alert" className="text-xs text-chyba">
            {t(TEXT_NEZKOPIROVANO)}
          </div>
        ) : null}

        <div className="-mx-1 flex flex-wrap items-center gap-0.5 border-t border-obrys pt-2">
          {bezi ? (
            <Akce onClick={() => void akce("zrusit", () => zrusMojiUlohu(u.promptId))} title={t("Zrušit tuhle úlohu (cizí úlohy ve frontě zůstanou)")} disabled={!!prace}>
              <XCircle size={14} /> {t("Zrušit")}
            </Akce>
          ) : (
            <>
              {vystup ? (
                <a
                  href={adresaObrazku(vystup)}
                  download={vystup.filename}
                  title={t("Stáhnout")}
                  aria-label={t("Stáhnout")}
                  className="order-last ml-auto inline-flex items-center rounded-lg p-1.5 text-mid transition-colors hover:bg-plocha3 hover:text-hi"
                >
                  <Download size={16} />
                </a>
              ) : null}
              <Akce onClick={znovu} title={t("Stejné nastavení, nový seed")} disabled={!!prace}>
                <RotateCcw size={14} /> {t("Znovu")}
              </Akce>
              <Akce onClick={znovuUpravit} title={t("Vrátit zadání a nastavení do formuláře (i seed — stejný výsledek)")} disabled={!!prace}>
                <Settings2 size={14} /> {t("Znovu s úpravou")}
              </Akce>
              {s.vylepseneZadani ? (
                <Akce onClick={() => void zkopiruj(s.vylepseneZadani!)} title={t("Zkopírovat vylepšené zadání")}>
                  {zkopirovano?.ok ? <Check size={14} className="text-ok" /> : <Copy size={14} />}
                  <span aria-live="polite">{zkopirovano?.ok ? t(TEXT_ZKOPIROVANO) : <span className="sr-only">{t("Zkopírovat vylepšené zadání")}</span>}</span>
                </Akce>
              ) : null}
              {obrazek ? (
                <Akce onClick={() => doDalsi("uprava")} title={t("Upravit v kartě Obrázek")} disabled={!!prace}>
                  <Wand2 size={14} /> {prace === "uprava" ? t("Nahrávám…") : t("Upravit")}
                </Akce>
              ) : null}
              {obrazek && u.druh !== "zvetsit" ? (
                <Akce onClick={() => doDalsi("zvetsit")} title={t("Zvětšit v kartě Vylepšit fotku")} disabled={!!prace}>
                  <Maximize2 size={14} /> {prace === "zvetsit" ? t("Nahrávám…") : t("Zvětšit")}
                </Akce>
              ) : null}
              {obrazek && u.druh !== "storyboard" ? (
                <Akce
                  onClick={() =>
                    void akce("video", async () => {
                      await doVideaJakoPostava(obrazek);
                      navigace("/video");
                    })
                  }
                  title={t("Nahrát obrázek jako fotku postavy do karty Video")}
                  disabled={!!prace}
                >
                  <UserPlus size={14} /> {prace === "video" ? t("Nahrávám…") : t("Do Videa")}
                </Akce>
              ) : null}
            </>
          )}
        </div>
      </div>
      {velky !== null && s.vystupy[velky] ? <Lightbox soubor={s.vystupy[velky]} popis={u.zadani} onClose={() => setVelky(null)} /> : null}
    </article>
  );
}
