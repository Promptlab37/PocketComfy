import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router";
import { Download, PackageOpen } from "lucide-react";
import { frontaZije, gb, licenceKeStazeni, nactiModely, stahnout, stahnoutSluzbu } from "../api/modely";
import { nazevLicence } from "../i18n/karty";
import { Tlacitko } from "./prvky";
import { t } from "../i18n";

const STAHUJE = new Set(["ceka", "bezi", "pauza", "overuje"]);

export function PruhModely({ karta }: { karta: string }) {
  const klient = useQueryClient();
  const prehled = useQuery({
    queryKey: ["modely"],
    queryFn: nactiModely,
    retry: false,
    staleTime: 20_000,
    refetchInterval: (q) => (frontaZije(q.state.data) ? 3_000 : 60_000),
  });
  const stazeni = useMutation({
    mutationFn: () => stahnout({ karty: [karta.toLowerCase()] }),
    onSuccess: () => void klient.invalidateQueries({ queryKey: ["modely"] }),
  });
  const p = prehled.data;
  const k = p?.karty.find((x) => x.id === karta.toLowerCase());
  if (!p || !k) return null;
  const chybi = Object.values(p.modely).filter((m) => m.karty[k.id] === "nutny" && m.stav !== "hotovo");
  if (!chybi.length) return null;
  const stahujeSe = chybi.some((m) => STAHUJE.has(m.stav));
  const rucne = chybi.some((m) => m.soukromy || m.stav === "soukromy");
  const licence = licenceKeStazeni(p, k.id);
  const gbChybi = chybi.reduce((s, m) => s + (m.velikost ?? 0), 0);

  return (
    <div role="status" className="pruh-varovani grid max-w-[1100px] grid-cols-[auto_minmax(0,1fr)] gap-x-3 gap-y-2.5 px-4 py-3.5 text-sm leading-relaxed text-hi [&>*:not(svg)]:col-start-2">
      <PackageOpen size={16} className="col-start-1 row-start-1 mt-0.5 shrink-0 text-varovani" aria-hidden />
      <p>
        {stahujeSe
          ? t("Modely pro tuhle kartu se právě stahují ({gb}). Až to doběhne, karta půjde spustit — průběh je na stránce Modely.", { gb: gb(gbChybi) })
          : t("Tahle karta ještě potřebuje stáhnout modely ({gb}). Bez nich ji nepůjde spustit.", { gb: gb(gbChybi) })}
        {licence.length
          ? " " + t("Nejdřív je potřeba odsouhlasit licenci: {nazvy}.", { nazvy: licence.map((l) => nazevLicence(l, p.licence[l]?.nazev ?? l)).join(", ") })
          : ""}
        {rucne ? " " + t("Část modelů se nedá stáhnout automaticky — návod je na stránce Modely.") : ""}
      </p>
      <div className="flex flex-wrap items-center gap-x-4 gap-y-2">
        {!stahujeSe && !licence.length && !stazeni.isSuccess ? (
          <Tlacitko mala onClick={() => stazeni.mutate()} disabled={stazeni.isPending}>
            <Download size={14} /> {t("Stáhnout teď ({gb})", { gb: gb(gbChybi) })}
          </Tlacitko>
        ) : null}
        <Link to="/sprava-modelu" className="text-[13px] font-semibold text-akcent hover:text-hi">
          {licence.length ? t("Licence a stahování na stránce Modely") : t("Otevřít Modely")}
        </Link>
      </div>
      {stazeni.isError ? <p className="text-[13px] text-chyba">{(stazeni.error as Error).message}</p> : null}
    </div>
  );
}

export function PruhSluzby({ sluzba, co }: { sluzba: string; co: string }) {
  const klient = useQueryClient();
  const prehled = useQuery({
    queryKey: ["modely"],
    queryFn: nactiModely,
    retry: false,
    staleTime: 20_000,
    refetchInterval: (q) => (frontaZije(q.state.data) ? 3_000 : 60_000),
  });
  const stazeni = useMutation({
    mutationFn: () => stahnoutSluzbu(sluzba),
    onSuccess: () => void klient.invalidateQueries({ queryKey: ["modely"] }),
  });
  const s = prehled.data?.sluzby?.[sluzba];
  if (!s || s.stav === "hotovo") return null;
  const stahujeSe = s.stav === "stahuje";
  return (
    <div role="status" className="pruh-varovani grid grid-cols-[auto_minmax(0,1fr)] gap-x-3 gap-y-2.5 px-4 py-3.5 text-sm leading-relaxed text-hi [&>*:not(svg)]:col-start-2">
      <PackageOpen size={16} className="col-start-1 row-start-1 mt-0.5 shrink-0 text-varovani" aria-hidden />
      <p>
        {stahujeSe
          ? t("Modely pro volbu „{co}“ se právě stahují ({gb}).", { co, gb: gb(s.velikost) })
          : t("Volba „{co}“ potřebuje stáhnout modely ({gb}).", { co, gb: gb(s.velikost) })}
      </p>
      {!stahujeSe && !stazeni.isSuccess && !s.rucne ? (
        <div>
          <Tlacitko mala onClick={() => stazeni.mutate()} disabled={stazeni.isPending}>
            <Download size={14} /> {t("Stáhnout teď ({gb})", { gb: gb(s.velikost) })}
          </Tlacitko>
        </div>
      ) : s.rucne ? (
        <Link to="/sprava-modelu" className="text-[13px] font-semibold text-akcent hover:text-hi">
          {t("Otevřít Modely")}
        </Link>
      ) : null}
      {stazeni.isError ? <p className="text-[13px] text-chyba">{(stazeni.error as Error).message}</p> : null}
    </div>
  );
}

export function PruhSouboru({ soubory, co }: { soubory: string[]; co: string }) {
  const klient = useQueryClient();
  const prehled = useQuery({
    queryKey: ["modely"],
    queryFn: nactiModely,
    retry: false,
    staleTime: 20_000,
    refetchInterval: (q) => (frontaZije(q.state.data) ? 3_000 : 60_000),
  });
  const stazeni = useMutation({
    mutationFn: (modely: string[]) => stahnout({ modely }),
    onSuccess: () => void klient.invalidateQueries({ queryKey: ["modely"] }),
  });
  const p = prehled.data;
  if (!p) return null;
  const chybi = soubory.map((s) => p.modely[s]).filter((m) => m && m.stav !== "hotovo");
  if (!chybi.length) return null;
  const stahujeSe = chybi.some((m) => STAHUJE.has(m.stav));
  const gbChybi = chybi.reduce((s, m) => s + (m.velikost ?? 0), 0);
  const licence = [...new Set(chybi.map((m) => m.licence).filter((l): l is string => !!l && !!p.licence[l]?.souhlas && !p.souhlasy.includes(l)))];
  return (
    <div role="status" className="pruh-varovani grid gap-2 px-3.5 py-3 text-[13px] leading-relaxed text-hi">
      <p>
        {stahujeSe
          ? t("Modely pro volbu „{co}“ se právě stahují ({gb}).", { co, gb: gb(gbChybi) })
          : t("Volba „{co}“ potřebuje stáhnout modely ({gb}).", { co, gb: gb(gbChybi) })}
        {licence.length ? " " + t("Nejdřív je potřeba odsouhlasit licenci: {nazvy}.", { nazvy: licence.map((l) => nazevLicence(l, p.licence[l]?.nazev ?? l)).join(", ") }) : ""}
      </p>
      {!stahujeSe && !licence.length && !stazeni.isSuccess ? (
        <div>
          <Tlacitko mala onClick={() => stazeni.mutate(chybi.map((m) => m.soubor))} disabled={stazeni.isPending}>
            <Download size={14} /> {t("Stáhnout teď ({gb})", { gb: gb(gbChybi) })}
          </Tlacitko>
        </div>
      ) : licence.length ? (
        <Link to="/sprava-modelu" className="text-[13px] font-semibold text-akcent hover:text-hi">
          {t("Licence a stahování na stránce Modely")}
        </Link>
      ) : null}
      {stazeni.isError ? <p className="text-chyba">{(stazeni.error as Error).message}</p> : null}
    </div>
  );
}
