import { useQuery } from "@tanstack/react-query";
import { Loader2, X } from "lucide-react";
import { nactiFrontu } from "../api/comfy";
import { Varovani } from "./prvky";
import { t } from "../i18n";

export function StavPredkroku({
  pracuje,
  poznamka,
  claudeZprava,
  onZrusit,
}: {
  pracuje: boolean;
  poznamka: string | null | undefined;
  claudeZprava?: string | null;
  onZrusit?: () => void;
}) {
  const fronta = useQuery({
    queryKey: ["comfy", "fronta-predkroku"],
    queryFn: nactiFrontu,
    enabled: pracuje,
    refetchInterval: 2_000,
    retry: false,
  });
  const ceka = fronta.data ? fronta.data.queue_pending.length + fronta.data.queue_running.length : 0;
  if (!pracuje) return claudeZprava ? <Varovani text={claudeZprava} /> : null;
  return (
    <div className="grid gap-2">
      <div role="status" className="flex items-center gap-3 rounded-xl border border-primarni/50 bg-primarni/10 px-3 py-2.5">
        <Loader2 size={18} className="shrink-0 animate-spin text-primarni" />
        <span className="min-w-0 flex-1">
          <span className="block text-sm font-semibold text-hi">{poznamka || t("Čekám na počítač…")}</span>
          {ceka > 1 ? (
            <span className="block text-xs text-mid">{t("Na počítači je ve frontě {n} úloh.", { n: ceka })}</span>
          ) : null}
        </span>
        {onZrusit ? (
          <button
            type="button"
            onClick={onZrusit}
            className="inline-flex shrink-0 items-center gap-1 rounded-full border border-chyba/60 px-3 py-1.5 text-xs font-semibold text-hi hover:bg-chyba/10"
          >
            <X size={14} /> {t("Zrušit")}
          </button>
        ) : null}
      </div>
      {claudeZprava ? <Varovani text={claudeZprava} /> : null}
    </div>
  );
}
