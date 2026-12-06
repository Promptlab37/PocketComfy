import { useRef } from "react";
import { Box, Download, X } from "lucide-react";
import { adresaObrazku, JE_VIDEO } from "../api/comfy";
import type { ObrazekVystupu } from "../api/jadro";
import { useDialog } from "./dialog";
import { t } from "../i18n";
import { Prohlizec3d, UMI_NAHLED_3D } from "./NahledModelu3d";

export function Lightbox({ soubor, popis, onClose }: { soubor: ObrazekVystupu; popis?: string; onClose: () => void }) {
  const kontejner = useRef<HTMLDivElement>(null);
  useDialog(kontejner, onClose);
  const video = JE_VIDEO.test(soubor.filename);
  const model = UMI_NAHLED_3D.test(soubor.filename);
  return (
    <div
      ref={kontejner}
      tabIndex={-1}
      className="fixed inset-0 z-50 flex flex-col bg-pozadi/95 outline-none backdrop-blur"
      role="dialog"
      aria-modal="true"
      aria-label={t("Náhled {soubor}", { soubor: soubor.filename })}
      onClick={onClose}
    >
      <div className="flex items-center justify-between gap-4 px-5 py-3" onClick={(e) => e.stopPropagation()}>
        <div className="min-w-0">
          <div className="truncate font-kod text-xs text-low">{soubor.filename}</div>
          {popis ? <div className="mt-1 line-clamp-2 text-sm text-mid">{popis}</div> : null}
        </div>
        <div className="flex shrink-0 items-center gap-2">
          <a
            href={adresaObrazku(soubor)}
            download={soubor.filename}
            className="inline-flex items-center gap-1.5 vypln-cta rounded-tlacitko px-4 py-2 text-sm font-bold"
          >
            <Download size={16} /> {t("Stáhnout")}
          </a>
          <button type="button" onClick={onClose} className="rounded-full border border-obrys p-2 text-mid hover:text-hi" title={t("Zavřít (Esc)")} aria-label={t("Zavřít náhled")}>
            <X size={18} />
          </button>
        </div>
      </div>
      <div className="flex min-h-0 flex-1 items-center justify-center px-4 pb-5" onClick={(e) => e.stopPropagation()}>
        {model ? (
          <Prohlizec3d
            src={adresaObrazku(soubor)}
            popis={popis || soubor.filename}
            className="block h-full w-full max-w-5xl"
            fallback={<Box size={48} className="text-low" />}
          />
        ) : video ? (
          <video src={adresaObrazku(soubor)} controls autoPlay playsInline className="max-h-full max-w-full rounded-xl border border-obrys bg-zavoj" />
        ) : (
          <img src={adresaObrazku(soubor)} alt={popis || soubor.filename} className="max-h-full max-w-full rounded-xl border border-obrys object-contain" />
        )}
      </div>
    </div>
  );
}
