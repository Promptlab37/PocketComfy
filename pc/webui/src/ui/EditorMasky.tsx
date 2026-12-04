import { useEffect, useRef, useState, type PointerEvent as UdalostUkazatele, type WheelEvent as UdalostKolecka } from "react";
import { Eraser, Undo2, X } from "lucide-react";
import { Posuvnik } from "./prvky";
import { t } from "../i18n";

interface Tah {
  sirka: number;
  body: [number, number][];
}

const STETEC_MIN = 16;
const STETEC_MAX = 90;
const STETEC_VYCHOZI = 42;
const PRIBLIZENI_MAX = 6;

function nakresli(g: CanvasRenderingContext2D, tahy: Tah[], barva: string) {
  g.strokeStyle = barva;
  g.fillStyle = barva;
  g.lineCap = "round";
  g.lineJoin = "round";
  for (const tah of tahy) {
    if (tah.body.length === 1) {
      const [x, y] = tah.body[0];
      g.beginPath();
      g.arc(x, y, tah.sirka / 2, 0, Math.PI * 2);
      g.fill();
      continue;
    }
    g.lineWidth = tah.sirka;
    g.beginPath();
    tah.body.forEach(([x, y], i) => (i ? g.lineTo(x, y) : g.moveTo(x, y)));
    g.stroke();
  }
}

export function EditorMasky({
  adresaFotky,
  titulek,
  podtitulek,
  vyzva,
  onHotovo,
  onZavrit,
}: {
  adresaFotky: string;
  titulek: string;
  podtitulek: string;
  vyzva: string;
  onHotovo: (maska: File) => void;
  onZavrit: () => void;
}) {
  const kresba = useRef<HTMLCanvasElement>(null);
  const [rozmer, setRozmer] = useState<{ w: number; h: number } | null>(null);
  const [tahy, setTahy] = useState<Tah[]>([]);
  const [stetec, setStetec] = useState(STETEC_VYCHOZI);
  const [pohled, setPohled] = useState({ zoom: 1, x: 0, y: 0 });
  const aktivni = useRef<Tah | null>(null);
  const prsty = useRef(new Map<number, { x: number; y: number }>());
  const gesto = useRef<{ vzdalenost: number; stred: { x: number; y: number }; pohled: typeof pohled } | null>(null);
  const [uklada, setUklada] = useState(false);

  const prekresli = () => {
    const c = kresba.current;
    const g = c?.getContext("2d");
    if (!c || !g) return;
    g.clearRect(0, 0, c.width, c.height);
    nakresli(g, aktivni.current ? [...tahy, aktivni.current] : tahy, getComputedStyle(c).color);
  };

  useEffect(prekresli, [tahy, rozmer]);

  useEffect(() => {
    const klavesa = (e: KeyboardEvent) => {
      if (e.key === "Escape") onZavrit();
    };
    window.addEventListener("keydown", klavesa);
    return () => window.removeEventListener("keydown", klavesa);
  }, [onZavrit]);

  const bod = (e: { clientX: number; clientY: number }, c: HTMLCanvasElement): [number, number] => {
    const r = c.getBoundingClientRect();
    return [((e.clientX - r.left) / r.width) * (rozmer?.w ?? 1), ((e.clientY - r.top) / r.height) * (rozmer?.h ?? 1)];
  };

  const dvaPrsty = () => {
    const [a, b] = [...prsty.current.values()];
    return { vzdalenost: Math.hypot(a.x - b.x, a.y - b.y), stred: { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 } };
  };

  const dolu = (e: UdalostUkazatele<HTMLCanvasElement>) => {
    prsty.current.set(e.pointerId, { x: e.clientX, y: e.clientY });
    e.currentTarget.setPointerCapture(e.pointerId);
    if (prsty.current.size >= 2) {
      aktivni.current = null;
      prekresli();
      gesto.current = { ...dvaPrsty(), pohled };
      return;
    }
    const r = e.currentTarget.getBoundingClientRect();
    aktivni.current = { sirka: (stetec * (rozmer?.w ?? r.width)) / r.width, body: [bod(e, e.currentTarget)] };
    prekresli();
  };
  const pohyb = (e: UdalostUkazatele<HTMLCanvasElement>) => {
    if (!prsty.current.has(e.pointerId)) return;
    prsty.current.set(e.pointerId, { x: e.clientX, y: e.clientY });
    const g = gesto.current;
    if (g && prsty.current.size >= 2) {
      const ted = dvaPrsty();
      const zoom = Math.min(PRIBLIZENI_MAX, Math.max(1, g.pohled.zoom * (ted.vzdalenost / Math.max(1, g.vzdalenost))));
      setPohled({ zoom, x: g.pohled.x + ted.stred.x - g.stred.x, y: g.pohled.y + ted.stred.y - g.stred.y });
      return;
    }
    if (!aktivni.current) return;
    aktivni.current.body.push(bod(e, e.currentTarget));
    prekresli();
  };
  const nahoru = (e: UdalostUkazatele<HTMLCanvasElement>) => {
    prsty.current.delete(e.pointerId);
    if (prsty.current.size < 2) gesto.current = null;
    const tah = aktivni.current;
    aktivni.current = null;
    if (tah) setTahy((s) => [...s, tah]);
  };
  const kolecko = (e: UdalostKolecka<HTMLDivElement>) => {
    const zoom = Math.min(PRIBLIZENI_MAX, Math.max(1, pohled.zoom * (e.deltaY < 0 ? 1.15 : 1 / 1.15)));
    setPohled(zoom === 1 ? { zoom: 1, x: 0, y: 0 } : { ...pohled, zoom });
  };

  const hotovo = async () => {
    if (!rozmer || !tahy.length) return;
    setUklada(true);
    try {
      const c = document.createElement("canvas");
      c.width = rozmer.w;
      c.height = rozmer.h;
      const g = c.getContext("2d");
      if (!g) return;
      g.fillStyle = "rgb(0,0,0)";
      g.fillRect(0, 0, rozmer.w, rozmer.h);
      nakresli(g, tahy, "rgb(255,255,255)");
      const blob = await new Promise<Blob | null>((ok) => c.toBlob(ok, "image/png"));
      if (blob) onHotovo(new File([blob], "maska.png", { type: "image/png" }));
    } finally {
      setUklada(false);
    }
  };

  return (
    <div role="dialog" aria-modal="true" aria-label={titulek} className="fixed inset-0 z-50 grid grid-rows-[auto_minmax(0,1fr)_auto] bg-zavoj text-na-zavoji">
      <div className="px-4 pt-3 pb-2">
        <div className="text-base font-bold">{titulek}</div>
        <div className="text-xs opacity-75">{podtitulek}</div>
      </div>
      <div className="flex min-h-0 items-center justify-center overflow-hidden p-3" onWheel={kolecko}>
        <div
          className="relative inline-block max-h-full max-w-full"
          style={{ transform: `translate(${pohled.x}px, ${pohled.y}px) scale(${pohled.zoom})` }}
        >
          <img
            src={adresaFotky}
            alt=""
            onLoad={(e) => setRozmer({ w: e.currentTarget.naturalWidth, h: e.currentTarget.naturalHeight })}
            className="block max-h-[calc(100dvh-13rem)] max-w-full select-none object-contain"
            draggable={false}
          />
          {rozmer ? (
            <canvas
              ref={kresba}
              width={rozmer.w}
              height={rozmer.h}
              onPointerDown={dolu}
              onPointerMove={pohyb}
              onPointerUp={nahoru}
              onPointerCancel={nahoru}
              aria-label={titulek}
              className="absolute inset-0 h-full w-full cursor-crosshair touch-none text-akcent opacity-55"
            />
          ) : null}
        </div>
      </div>
      <div className="mx-auto grid w-full max-w-xl gap-3 px-4 py-3">
        <Posuvnik popisek={t("Štětec")} hodnota={stetec} min={STETEC_MIN} max={STETEC_MAX} krok={1} onChange={setStetec} />
        <div className="grid grid-cols-2 gap-2.5">
          <button
            type="button"
            onClick={() => setTahy((s) => s.slice(0, -1))}
            disabled={!tahy.length}
            className="inline-flex items-center justify-center gap-1.5 rounded-full border border-na-zavoji/40 px-3.5 py-2 text-sm font-semibold hover:bg-na-zavoji/10 disabled:opacity-40"
          >
            <Undo2 size={16} /> {t("Krok zpět")}
          </button>
          <button
            type="button"
            onClick={() => setTahy([])}
            disabled={!tahy.length}
            className="inline-flex items-center justify-center gap-1.5 rounded-full border border-na-zavoji/40 px-3.5 py-2 text-sm font-semibold hover:bg-na-zavoji/10 disabled:opacity-40"
          >
            <Eraser size={16} /> {t("Smazat vše")}
          </button>
        </div>
        <button
          type="button"
          onClick={() => void hotovo()}
          disabled={!tahy.length || uklada}
          className="vypln-cta rounded-tlacitko px-5 py-2.5 text-sm font-bold disabled:cursor-not-allowed disabled:bg-none disabled:bg-obrys disabled:text-low"
        >
          {tahy.length ? t("Hotovo — použít masku") : vyzva}
        </button>
        <button
          type="button"
          onClick={onZavrit}
          className="inline-flex items-center justify-center gap-1.5 rounded-full border border-na-zavoji/40 px-3.5 py-2 text-sm font-semibold hover:bg-na-zavoji/10"
        >
          <X size={16} /> {t("Zavřít bez uložení")}
        </button>
      </div>
    </div>
  );
}
