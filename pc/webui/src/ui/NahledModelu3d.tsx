import { createElement, useEffect, useRef, useState, type ReactNode } from "react";

export const UMI_NAHLED_3D = /\.(glb|gltf)$/i;

let knihovna: Promise<unknown> | null = null;
function nactiKnihovnu() {
  knihovna ??= import("@google/model-viewer");
  return knihovna;
}

interface ModelViewerPrvek extends HTMLElement {
  toBlob(o?: { mimeType?: string; qualityArgument?: number; idealAspect?: boolean }): Promise<Blob>;
}

const DB = "pocketcomfy-nahledy-3d";
const STORE = "png";

function otevriDb(): Promise<IDBDatabase> {
  return new Promise((hotovo, chyba) => {
    const r = indexedDB.open(DB, 1);
    r.addEventListener("upgradeneeded", () => r.result.createObjectStore(STORE));
    r.addEventListener("success", () => hotovo(r.result));
    r.addEventListener("error", () => chyba(r.error));
  });
}

async function zMezipameti(klic: string): Promise<Blob | null> {
  try {
    const db = await otevriDb();
    return await new Promise((hotovo) => {
      const r = db.transaction(STORE).objectStore(STORE).get(klic);
      r.addEventListener("success", () => hotovo(r.result instanceof Blob ? r.result : null));
      r.addEventListener("error", () => hotovo(null));
    });
  } catch {
    return null;
  }
}

async function doMezipameti(klic: string, blob: Blob) {
  try {
    const db = await otevriDb();
    db.transaction(STORE, "readwrite").objectStore(STORE).put(blob, klic);
  } catch {
  }
}

const VELIKOST = 384;
const LIMIT_MS = 25_000;
let fronta: Promise<unknown> = Promise.resolve();

function vykresli(src: string): Promise<Blob> {
  const uloha = fronta.then(() => vykresliHned(src));
  fronta = uloha.catch(() => undefined);
  return uloha;
}

async function vykresliHned(src: string): Promise<Blob> {
  await nactiKnihovnu();
  const mv = document.createElement("model-viewer") as ModelViewerPrvek;
  mv.style.cssText = `position:fixed;left:0;top:0;width:${VELIKOST}px;height:${VELIKOST}px;opacity:0;z-index:-1;pointer-events:none;`;
  mv.setAttribute("loading", "eager");
  mv.setAttribute("environment-image", "neutral");
  mv.setAttribute("shadow-intensity", "1");
  mv.setAttribute("camera-orbit", "35deg 70deg auto");
  mv.setAttribute("interaction-prompt", "none");
  mv.setAttribute("aria-hidden", "true");
  document.body.appendChild(mv);
  try {
    await new Promise<void>((hotovo, chyba) => {
      const limit = window.setTimeout(() => chyba(new Error("timeout")), LIMIT_MS);
      mv.addEventListener("load", () => (window.clearTimeout(limit), hotovo()), { once: true });
      mv.addEventListener("error", () => (window.clearTimeout(limit), chyba(new Error("model"))), { once: true });
      mv.setAttribute("src", src);
    });
    await new Promise((h) => requestAnimationFrame(() => requestAnimationFrame(h)));
    return await mv.toBlob({ mimeType: "image/png", idealAspect: false });
  } finally {
    mv.remove();
  }
}

export function NahledModelu3d({ src, klic, fallback, className = "" }: { src: string; klic: string; fallback: ReactNode; className?: string }) {
  const ref = useRef<HTMLDivElement>(null);
  const [adresa, setAdresa] = useState<string | null>(null);
  const [videt, setVidet] = useState(false);
  const umi = UMI_NAHLED_3D.test(src.split("?")[0]) || /filename=[^&]*\.(glb|gltf)(&|$)/i.test(src);

  useEffect(() => {
    const el = ref.current;
    if (!el || !umi) return;
    const o = new IntersectionObserver((z) => {
      if (z.some((x) => x.isIntersecting)) {
        setVidet(true);
        o.disconnect();
      }
    }, { rootMargin: "200px" });
    o.observe(el);
    return () => o.disconnect();
  }, [umi]);

  useEffect(() => {
    if (!videt) return;
    let zruseno = false;
    let url: string | null = null;
    void (async () => {
      let blob = await zMezipameti(klic);
      if (!blob) {
        try {
          blob = await vykresli(src);
          void doMezipameti(klic, blob);
        } catch {
          return;
        }
      }
      if (zruseno) return;
      url = URL.createObjectURL(blob);
      setAdresa(url);
    })();
    return () => {
      zruseno = true;
      if (url) URL.revokeObjectURL(url);
    };
  }, [videt, src, klic]);

  return (
    <div ref={ref} className={`relative ${className}`} data-nahled-3d={adresa ? "hotovo" : "ceka"}>
      {adresa ? <img src={adresa} alt="" className="h-full w-full object-contain" /> : fallback}
    </div>
  );
}

export function Prohlizec3d({ src, popis, className = "", fallback }: { src: string; popis: string; className?: string; fallback?: ReactNode }) {
  const [pripraveno, setPripraveno] = useState(false);
  const [chyba, setChyba] = useState(false);
  const [prvek, setPrvek] = useState<HTMLElement | null>(null);
  useEffect(() => {
    let zivy = true;
    nactiKnihovnu().then(
      () => zivy && setPripraveno(true),
      () => zivy && setChyba(true),
    );
    return () => {
      zivy = false;
    };
  }, []);
  useEffect(() => {
    if (!prvek) return;
    const naChybu = () => setChyba(true);
    prvek.addEventListener("error", naChybu);
    return () => prvek.removeEventListener("error", naChybu);
  }, [prvek]);
  if (chyba) return <>{fallback ?? null}</>;
  if (!pripraveno) return <div className={className} aria-busy="true" />;
  return createElement("model-viewer", {
    ref: setPrvek,
    src,
    alt: popis,
    "camera-controls": "",
    "auto-rotate": "",
    "shadow-intensity": "1",
    "environment-image": "neutral",
    "interaction-prompt": "none",
    "touch-action": "pan-y",
    className,
    style: { backgroundColor: "transparent" },
  });
}
