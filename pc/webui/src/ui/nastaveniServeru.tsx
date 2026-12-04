import { useEffect, useRef, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Check, Copy } from "lucide-react";
import { nactiNastaveni, ulozTokeny, type Nastaveni } from "../api/server";
import { Chyba, Tlacitko } from "./prvky";
import { TEXT_NEZKOPIROVANO, TEXT_ZKOPIROVANO, useKopirovani } from "./kopirovani";
import { t, tk, tx } from "../i18n";

export function PripojeniAppky() {
  const n = useQuery({ queryKey: ["nastaveni-serveru"], queryFn: nactiNastaveni, staleTime: 60_000, retry: 1 });
  const { vysledek, zkopiruj } = useKopirovani();
  const d = n.data;
  const dosazitelne = d?.adresy.filter((a) => a.dosazitelna) ?? [];

  return (
    <section className="grid gap-3 border-t border-obrys pt-6">
      <h2 className="text-[15px] font-semibold text-hi">{t("Připojení appky v telefonu")}</h2>
      <p className="text-sm leading-relaxed text-mid">
        {t(
          "V appce PocketComfy otevři Nastavení → „Server ComfyUI“, vlož adresu a klepni na „Uložit a otestovat“. Mimo domov funguje jen adresa přes Tailscale — telefon i tento počítač musí mít Tailscale zapnutý a být přihlášené stejným účtem.",
        )}
      </p>
      {n.isError ? <Chyba text={(n.error as Error).message} /> : null}
      {n.isPending ? <div className="pulz text-sm text-low">{t("Zjišťuji adresy…")}</div> : null}
      {d && d.adresy.length ? (
        <ul className="grid gap-2">
          {d.adresy.map((a) => (
            <li key={a.adresa} className="flex flex-wrap items-center gap-x-3 gap-y-1 rounded-xl border border-obrys px-3.5 py-2.5">
              <span className="min-w-0 flex-1 break-all font-kod text-sm text-hi">{a.adresa}</span>
              <span className="text-[13px] text-low">{a.druh === "tailnet" ? t("Tailscale, odkudkoli") : t("domácí síť")}</span>
              {a.dosazitelna ? (
                <button
                  type="button"
                  onClick={() => void zkopiruj(a.adresa, a.adresa)}
                  className="inline-flex items-center gap-1.5 text-[13px] font-semibold text-akcent hover:text-hi"
                >
                  {vysledek?.klic === a.adresa && vysledek.ok ? <Check size={14} /> : <Copy size={14} />}
                  <span aria-live="polite">{vysledek?.klic === a.adresa && vysledek.ok ? t(TEXT_ZKOPIROVANO) : t("Kopírovat")}</span>
                </button>
              ) : (
                <span className="basis-full text-[13px] text-varovani">{t("Tahle adresa teď nefunguje. Nevadí, pokud se připojuješ jinou (třeba přes Tailscale) — jinak zkontroluj, že je počítač ve stejné síti.")}</span>
              )}
              {vysledek?.klic === a.adresa && !vysledek.ok ? (
                <span role="alert" className="basis-full text-[13px] text-chyba">
                  {t(TEXT_NEZKOPIROVANO)}
                </span>
              ) : null}
            </li>
          ))}
        </ul>
      ) : null}
      {d && !dosazitelne.length ? <NavodNaZpristupneni d={d} /> : null}
    </section>
  );
}

function NavodNaZpristupneni({ d }: { d: Nastaveni }) {
  const prikaz = <code className="break-all font-kod text-[13px] text-hi">powershell -File install/autostart.ps1 -Tailscale</code>;
  return (
    <div className="grid gap-2 rounded-xl border border-varovani/40 px-4 py-3 text-sm leading-relaxed text-mid">
      <div className="font-semibold text-hi">{t("Telefon se k serveru zatím nedostane")}</div>
      {d.tailscale.nainstalovany ? (
        <p>
          {tx(
            "Server poslouchá jen na tomto počítači ({adresa}). Zpřístupni ho do Tailscale: ve složce s instalací spusť v PowerShellu {prikaz} (stačí jednou).",
            { adresa: d.listen, prikaz },
          )}
        </p>
      ) : (
        <p>
          {tx(
            "Nainstaluj Tailscale na tento počítač i na telefon ({odkaz}), přihlas se na obou stejným účtem a pak ve složce s instalací spusť {prikaz}.",
            {
              odkaz: (
                <a href="https://tailscale.com/download" target="_blank" rel="noreferrer" className="text-akcent hover:text-hi">
                  tailscale.com/download
                </a>
              ),
              prikaz,
            },
          )}
        </p>
      )}
    </div>
  );
}

const TOKENY = [
  {
    id: "hf" as const,
    nazev: "Hugging Face",
    proc: tk("Bez něj nejdou stáhnout modely, u kterých autor chce souhlas (třeba FLUX 3), a stahování má nižší limity."),
    odkaz: "https://huggingface.co/settings/tokens",
    odkazText: tk("Vytvořit token (stačí čtení)"),
  },
  {
    id: "civitai" as const,
    nazev: "Civitai",
    proc: tk("Potřeba jen pro modely a LoRA z Civitai."),
    odkaz: "https://civitai.com/user/account",
    odkazText: tk("API klíč v nastavení účtu"),
  },
];

export function Tokeny() {
  const klient = useQueryClient();
  const n = useQuery({ queryKey: ["nastaveni-serveru"], queryFn: nactiNastaveni, staleTime: 60_000, retry: 1 });
  const [hodnoty, setHodnoty] = useState<Record<string, string>>({});
  const [hlaseni, setHlaseni] = useState<string | null>(null);
  const ulozeni = useMutation({
    mutationFn: (tokeny: { hf?: string; civitai?: string }) => ulozTokeny(tokeny),
    onSuccess: (v, tokeny) => {
      setHodnoty({});
      const smazano = Object.values(tokeny).some((x) => x === "");
      setHlaseni(smazano ? tk("Token smazán.") : v.overeno.hf === false ? tk("Uloženo, ale Hugging Face token neověřil.") : tk("Uloženo."));
      void klient.invalidateQueries({ queryKey: ["nastaveni-serveru"] });
      void klient.invalidateQueries({ queryKey: ["modely"] });
    },
    onError: () => setHlaseni(null),
  });
  const d = n.data;
  const sekce = useRef<HTMLElement>(null);
  useEffect(() => {
    if (window.location.hash === "#tokeny") sekce.current?.scrollIntoView({ block: "start" });
  }, []);

  return (
    <section id="tokeny" ref={sekce} className="grid scroll-mt-24 gap-4 border-t border-obrys pt-6">
      <div>
        <h2 className="text-[15px] font-semibold text-hi">{t("Tokeny pro stahování modelů")}</h2>
        <p className="mt-1 text-sm leading-relaxed text-mid">
          {t("Uloží se do nastavení serveru na tomto počítači. Zpátky je server nikdy neukáže, jen řekne, jestli je token nastavený.")}
        </p>
      </div>
      {d && !d.zapis ? (
        <p className="break-words text-sm text-low">
          {t("Tokeny jde měnit jen přímo na počítači se serverem (otevři tam {adresa}).", { adresa: `http://127.0.0.1:${d.port}/nastaveni` })}
        </p>
      ) : null}
      {ulozeni.isError ? <Chyba text={(ulozeni.error as Error).message} /> : null}
      {hlaseni && !ulozeni.isError ? <p className="text-sm text-ok">{t(hlaseni)}</p> : null}
      <div className="grid gap-3">
        {TOKENY.map((tok) => {
          const nastaven = d?.tokeny[tok.id] ?? false;
          const zCli = tok.id === "hf" && !!d?.tokeny.hf_odkud && d.tokeny.hf_odkud !== "config";
          const hodnota = hodnoty[tok.id] ?? "";
          return (
            <div key={tok.id} className="grid gap-2.5 rounded-xl border border-obrys px-4 py-3.5">
              <div className="flex flex-wrap items-baseline gap-x-3 gap-y-1">
                <span className="text-sm font-semibold text-hi">{tok.nazev}</span>
                <span className={`text-[13px] ${nastaven ? "text-ok" : "text-low"}`}>
                  {!d ? "–" : nastaven ? (zCli ? t("nastaven (z přihlášení k Hugging Face na tomto počítači)") : t("nastaven")) : t("nenastaven")}
                </span>
                <a href={tok.odkaz} target="_blank" rel="noreferrer" className="ml-auto text-[13px] font-semibold text-akcent hover:text-hi">
                  {t(tok.odkazText)}
                </a>
              </div>
              <p className="text-[13px] leading-relaxed text-low">{t(tok.proc)}</p>
              {d?.zapis ? (
                <form
                  className="flex flex-wrap gap-2"
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (hodnota.trim()) ulozeni.mutate({ [tok.id]: hodnota.trim() });
                  }}
                >
                  <input
                    type="password"
                    autoComplete="off"
                    spellCheck={false}
                    value={hodnota}
                    onChange={(e) => setHodnoty({ ...hodnoty, [tok.id]: e.target.value })}
                    placeholder={nastaven ? t("Vložit nový token") : t("Vložit token")}
                    aria-label={t("Token {nazev}", { nazev: tok.nazev })}
                    className="min-w-0 flex-1 basis-56 rounded-lg border border-obrys bg-pozadi/60 px-3 py-2 font-kod text-sm text-hi outline-none focus:border-primarni"
                  />
                  <Tlacitko mala type="submit" disabled={!hodnota.trim() || ulozeni.isPending}>
                    {t("Uložit")}
                  </Tlacitko>
                  {nastaven && !zCli ? (
                    <Tlacitko mala druh="vedlejsi" disabled={ulozeni.isPending} onClick={() => ulozeni.mutate({ [tok.id]: "" })}>
                      {t("Smazat")}
                    </Tlacitko>
                  ) : null}
                </form>
              ) : null}
            </div>
          );
        })}
      </div>
    </section>
  );
}
