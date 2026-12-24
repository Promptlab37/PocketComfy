import { useState } from "react";
import { useNavigate } from "react-router";
import { Box, Clapperboard, Globe, ImageIcon, Loader2, Maximize2, Monitor, Music, Smartphone, Trash2, UserPlus, Wand2, X } from "lucide-react";
import { adresaObrazku, JE_VIDEO, nahrajObrazek } from "../api/comfy";
import type { ObrazekVystupu } from "../api/jadro";
import { doVideaJakoPostava, zapis } from "../api/odeslat";
import { doKarty } from "../api/odeslatKarty";
import { karta as kartaPodleId, nazevVNabidce } from "../karty/karty";
import { JE_MODEL_3D, JE_ZVUK, skryjUlohy } from "../stav/ulohy";
import type { CiziUloha, OdkudUlohy } from "../stav/ciziUlohy";
import { Lightbox } from "./Lightbox";
import { NahledModelu3d } from "./NahledModelu3d";
import { t, tk } from "../i18n";
import { NahledVystupu } from "./NahledVystupu";

const ODKUD: Record<OdkudUlohy, { text: string; ikona: typeof Smartphone }> = {
  appka: { text: tk("Z mobilu"), ikona: Smartphone },
  web: { text: tk("Z jiného prohlížeče"), ikona: Globe },
  jine: { text: tk("Z jiného zařízení"), ikona: Monitor },
  asistent: { text: tk("Od Asistenta"), ikona: Wand2 },
};

export function IkonaOdkud({ odkud, size = 14 }: { odkud: OdkudUlohy; size?: number }) {
  const I = ODKUD[odkud].ikona;
  return <I size={size} aria-hidden />;
}

export function textOdkud(odkud: OdkudUlohy): string {
  return t(ODKUD[odkud].text);
}

export function nazevCiziUlohy(u: CiziUloha): string {
  const n = nazevVNabidce(u.karta, u.mod);
  if (!n && !u.karta) return t("Úloha");
  return n ? [t(n.nastroj), n.volba ? t(n.volba) : null].filter(Boolean).join(" · ") : t(u.karta);
}

export function textStavu(u: CiziUloha): string {
  switch (u.faze) {
    case "bezi":
      return t("Běží");
    case "ceka":
      return u.poradi ? t("Ve frontě ({poradi}.)", { poradi: u.poradi }) : t("Ve frontě");
    case "hotovo":
      return t("Hotovo");
    case "chyba":
      return t("Chyba");
    default:
      return t("Zrušeno");
  }
}

export function textCasu(od: number | null, ted = Date.now()): string | null {
  if (od === null) return null;
  const min = Math.max(0, Math.round((ted - od) / 60_000));
  if (min < 1) return t("právě teď");
  if (min < 60) return t("před {n} min", { n: min });
  return t("před {n} h", { n: Math.round(min / 60) });
}

const barvaStavu = (u: CiziUloha) =>
  u.faze === "chyba" ? "text-chyba" : u.faze === "hotovo" ? "text-ok" : u.faze === "zruseno" ? "text-low" : "text-akcent";

const JE_OBRAZEK = /\.(png|jpe?g|webp)$/i;

async function doUpravyVidea(o: ObrazekVystupu): Promise<void> {
  const odpoved = await fetch(adresaObrazku(o));
  if (!odpoved.ok) throw new Error(t("Video se nepodařilo načíst."));
  const blob = await odpoved.blob();
  const jmeno = await nahrajObrazek(new File([blob], o.filename, { type: blob.type || "video/mp4" }));
  zapis("pocketcomfy.beh.upravit", { video: { jmeno, nazev: o.filename, meta: null } });
}

function AkceCiziUlohy({ vystup }: { vystup: ObrazekVystupu }) {
  const navigace = useNavigate();
  const [prace, setPrace] = useState<string | null>(null);
  const [chyba, setChyba] = useState<string | null>(null);
  const obrazek = JE_OBRAZEK.test(vystup.filename);
  const video = JE_VIDEO.test(vystup.filename);
  if (!obrazek && !video) return null;
  const akce = async (id: string, ukol: () => Promise<void>, cesta: string) => {
    setPrace(id);
    setChyba(null);
    try {
      await ukol();
      navigace(cesta);
    } catch (e) {
      setChyba((e as Error).message);
      setPrace(null);
    }
  };
  const tl = "inline-flex items-center gap-1.5 rounded-full border border-obrys px-3 py-1.5 text-xs font-semibold text-hi hover:border-primarni/60 disabled:opacity-50";
  return (
    <div className="flex flex-wrap items-center gap-2 px-4 pb-3" data-akce-cizi>
      {obrazek ? (
        <>
          <button type="button" className={tl} disabled={!!prace} title={t("Upravit v kartě Obrázek")} onClick={() => void akce("uprava", () => doKarty(vystup, "uprava"), kartaPodleId("EDIT").cesta)}>
            <Wand2 size={14} /> {prace === "uprava" ? t("Nahrávám…") : t("Upravit")}
          </button>
          <button type="button" className={tl} disabled={!!prace} title={t("Zvětšit v kartě Vylepšit fotku")} onClick={() => void akce("zvetsit", () => doKarty(vystup, "zvetsit"), kartaPodleId("UPSCALE").cesta)}>
            <Maximize2 size={14} /> {prace === "zvetsit" ? t("Nahrávám…") : t("Zvětšit")}
          </button>
          <button type="button" className={tl} disabled={!!prace} title={t("Nahrát obrázek jako fotku postavy do karty Video")} onClick={() => void akce("video", () => doVideaJakoPostava(vystup), kartaPodleId("THREESTEP").cesta)}>
            <UserPlus size={14} /> {prace === "video" ? t("Nahrávám…") : t("Do Videa")}
          </button>
        </>
      ) : (
        <button type="button" className={tl} disabled={!!prace} title={t("Poslat video do karty Upravit video")} onClick={() => void akce("upravit", () => doUpravyVidea(vystup), kartaPodleId("UPRAVA_VIDEA").cesta)}>
          <Clapperboard size={14} /> {prace === "upravit" ? t("Nahrávám…") : t("Upravit video")}
        </button>
      )}
      {chyba ? (
        <span role="alert" className="w-full text-xs text-chyba">
          {chyba}
        </span>
      ) : null}
    </div>
  );
}

export function KartaCiziUlohy({ uloha: u }: { uloha: CiziUloha }) {
  const [velky, setVelky] = useState(false);
  const [smazano, setSmazano] = useState(false);
  const vystup = u.vystupy[0];
  const nazev = nazevCiziUlohy(u);
  const cas = textCasu(u.od);

  let nahled;
  if (u.faze === "hotovo" && vystup && smazano) {
    nahled = (
      <div className="absolute inset-0 flex flex-col items-center justify-center gap-2 text-low">
        <Trash2 size={24} />
        <span className="text-xs">{t("Výsledek byl smazán")}</span>
      </div>
    );
  } else if (u.faze === "hotovo" && vystup) {
    if (JE_ZVUK.test(vystup.filename)) {
      nahled = (
        <div className="absolute inset-0 flex flex-col items-center justify-center gap-3 px-4">
          <Music size={26} className="text-low" />
          <audio src={adresaObrazku(vystup)} controls preload="metadata" className="w-full" onError={() => setSmazano(true)} />
        </div>
      );
    } else if (JE_MODEL_3D.test(vystup.filename)) {
      nahled = (
        <button type="button" className="absolute inset-0" onClick={() => setVelky(true)} title={t("Zvětšit náhled")}>
          <NahledModelu3d
            src={adresaObrazku(vystup)}
            klic={`${vystup.subfolder}/${vystup.filename}:${u.promptId}`}
            className="h-full w-full"
            fallback={
              <div className="flex h-full w-full flex-col items-center justify-center gap-2 px-4 text-center">
                <Box size={26} className="text-low" />
                <span className="font-kod text-xs text-mid">{vystup.filename}</span>
              </div>
            }
          />
        </button>
      );
    } else if (JE_VIDEO.test(vystup.filename)) {
      nahled = (
        <button type="button" className="absolute inset-0" onClick={() => setVelky(true)} title={t("Zvětšit náhled")}>
          <video
            src={adresaObrazku(vystup)}
            muted
            loop
            autoPlay
            playsInline
            preload="metadata"
            onError={() => setSmazano(true)}
            className="h-full w-full bg-zavoj object-contain"
          />
        </button>
      );
    } else {
      nahled = (
        <button type="button" className="absolute inset-0" onClick={() => setVelky(true)} title={t("Zvětšit náhled")}>
          <NahledVystupu
            vystup={vystup}
            verze={u.promptId}
            sirka={768}
            alt={u.zadani || vystup.filename}
            onError={() => setSmazano(true)}
            className="h-full w-full object-contain"
          />
        </button>
      );
    }
  } else {
    nahled = (
      <div className={`absolute inset-0 flex items-center justify-center text-low ${u.faze === "bezi" ? "pulz" : ""}`}>
        {u.faze === "bezi" ? <Loader2 size={26} className="animate-spin text-primarni" /> : <ImageIcon size={26} />}
      </div>
    );
  }

  return (
    <article className="karta overflow-hidden rounded-2xl p-0" data-cizi-uloha={u.promptId}>
      <div className="relative aspect-[4/3] w-full bg-zavoj/40">
        {nahled}
        <span className="absolute left-2 top-2 inline-flex items-center gap-1 rounded-full bg-zavoj/65 px-2 py-0.5 text-xs font-semibold text-na-zavoji">
          <IkonaOdkud odkud={u.odkud} size={12} />
          {textOdkud(u.odkud)}
        </span>
        {u.faze !== "bezi" && u.faze !== "ceka" ? (
          <button
            type="button"
            onClick={() => skryjUlohy([u.promptId])}
            title={t("Zavřít (výsledek zůstává v Galerii)")}
            aria-label={t("Zavřít kartu")}
            className="absolute right-2 top-2 rounded-full bg-zavoj/65 p-1 text-na-zavoji/90 hover:bg-zavoj hover:text-na-zavoji"
          >
            <X size={14} />
          </button>
        ) : null}
        {u.vystupy.length > 1 && !smazano ? (
          <span className="absolute bottom-2 right-2 rounded bg-zavoj/70 px-1.5 py-0.5 font-kod text-xs text-na-zavoji">
            {t("{n} výstupy", { n: u.vystupy.length })}
          </span>
        ) : null}
      </div>
      {u.faze === "bezi" || u.faze === "ceka" ? (
        <div className="h-1 bg-obrys">
          <div className={`h-full w-full bg-primarni ${u.faze === "ceka" ? "opacity-30" : "opacity-70"} pulz`} />
        </div>
      ) : null}
      <div className="grid gap-1.5 px-4 py-3">
        <div className="flex items-baseline justify-between gap-3">
          <span className="truncate text-sm font-semibold text-hi">{nazev}</span>
          <span className={`shrink-0 text-xs font-semibold ${barvaStavu(u)}`}>{textStavu(u)}</span>
        </div>
        {u.zadani ? (
          <p className="line-clamp-3 text-[13px] leading-snug text-mid" title={u.zadani}>
            {u.zadani}
          </p>
        ) : null}
        {cas ? <span className="text-xs text-low">{cas}</span> : null}
      </div>
      {u.faze === "hotovo" && vystup && !smazano ? <AkceCiziUlohy vystup={vystup} /> : null}
      {velky && vystup ? <Lightbox soubor={vystup} popis={u.zadani} onClose={() => setVelky(false)} /> : null}
    </article>
  );
}

export function RadekCiziUlohy({ uloha: u, onOtevri }: { uloha: CiziUloha; onOtevri: () => void }) {
  const [smazano, setSmazano] = useState(false);
  const vystup = u.vystupy[0];
  const obrazek = u.faze === "hotovo" && vystup && !smazano && !JE_VIDEO.test(vystup.filename) && !JE_ZVUK.test(vystup.filename) && !JE_MODEL_3D.test(vystup.filename);
  const cas = textCasu(u.od);
  return (
    <li>
      <button type="button" onClick={onOtevri} className="flex w-full items-center gap-3 rounded-xl px-2 py-2 text-left hover:bg-plocha2">
        <span className="relative flex h-11 w-11 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-zavoj/40 text-low">
          {obrazek ? (
            <NahledVystupu vystup={vystup} verze={u.promptId} sirka={256} onError={() => setSmazano(true)} className="h-full w-full object-cover" />
          ) : u.faze === "bezi" ? (
            <Loader2 size={16} className="animate-spin text-primarni" />
          ) : smazano ? (
            <Trash2 size={16} />
          ) : (
            <IkonaOdkud odkud={u.odkud} size={16} />
          )}
        </span>
        <span className="grid min-w-0 flex-1 gap-0.5">
          <span className="flex items-baseline justify-between gap-2">
            <span className="truncate text-[13px] font-semibold text-hi">{nazevCiziUlohy(u)}</span>
            <span className={`shrink-0 text-xs font-semibold ${barvaStavu(u)}`}>{textStavu(u)}</span>
          </span>
          <span className="truncate text-xs text-mid">{u.zadani || "—"}</span>
          <span className="flex items-center gap-1 text-[11px] text-low">
            <IkonaOdkud odkud={u.odkud} size={11} />
            {[textOdkud(u.odkud), smazano ? t("Výsledek byl smazán") : null, cas].filter(Boolean).join(" · ")}
          </span>
        </span>
      </button>
    </li>
  );
}
