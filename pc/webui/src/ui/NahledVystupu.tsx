import { useState } from "react";
import { adresaObrazku } from "../api/comfy";
import { adresaNahledu, srcsetNahledu } from "../api/galerie";
import type { ObrazekVystupu } from "../api/jadro";

export const cestaVystupu = (o: ObrazekVystupu) => (o.subfolder ? `${o.subfolder}/${o.filename}` : o.filename);

export function NahledVystupu({
  vystup,
  verze,
  sirka = 512,
  sizes,
  alt = "",
  className,
  onError,
}: {
  vystup: ObrazekVystupu;
  verze?: string;
  sirka?: number;
  sizes?: string;
  alt?: string;
  className?: string;
  onError?: () => void;
}) {
  const zeServeru = (vystup.type ?? "output") === "output";
  const [zalozni, setZalozni] = useState(!zeServeru);
  const rel = cestaVystupu(vystup);
  const src = zalozni ? adresaObrazku(vystup, true) : adresaNahledu(rel, sirka, verze);
  const srcSet = !zalozni && sizes ? srcsetNahledu(rel, verze) : undefined;
  return (
    <img
      src={src}
      srcSet={srcSet}
      sizes={srcSet ? sizes : undefined}
      alt={alt}
      decoding="async"
      loading="lazy"
      className={className}
      onError={() => {
        if (!zalozni) setZalozni(true);
        else onError?.();
      }}
    />
  );
}
