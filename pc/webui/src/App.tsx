import { Link, Navigate, Route, Routes, useLocation } from "react-router";
import { Hlavicka } from "./ui/Hlavicka";
import { Studio } from "./stranky/Studio";
import { Galerie } from "./stranky/Galerie";
import { Asistent } from "./stranky/Asistent";
import { Nastaveni } from "./stranky/Nastaveni";
import { Modely } from "./stranky/Modely";
import { t, useJazyk } from "./i18n";
import { useVzhled } from "./vzhled";
import { karta, KARTY, kartaPodleCesty, NAHRADNI } from "./karty/karty";
import { kartaKOtevreni, usePosledniKarty, useSkryteKarty } from "./karty/skryte";

function NaKartu() {
  const skryte = useSkryteKarty();
  const posledni = usePosledniKarty();
  return <Navigate to={karta(kartaKOtevreni(skryte, posledni)).cesta} replace />;
}

function Nenalezeno() {
  const skryte = useSkryteKarty();
  const posledni = usePosledniKarty();
  return (
    <div className="mx-auto grid max-w-[640px] gap-3 pt-10 text-center">
      <h1 className="nadpis-stranky">{t("Tahle stránka neexistuje")}</h1>
      <p className="text-sm text-mid">{t("Odkaz je možná starý nebo v něm je překlep.")}</p>
      <Link to={karta(kartaKOtevreni(skryte, posledni)).cesta} className="justify-self-center text-sm font-semibold text-akcent hover:text-hi">
        {t("Pokračovat do Tvořit")}
      </Link>
    </div>
  );
}

export function App() {
  useJazyk();
  useVzhled();
  const studio = kartaPodleCesty(useLocation().pathname) !== null;
  return (
    <div className="min-h-screen text-hi">
      <Hlavicka />
      {                                                                }
      <main className={studio ? "w-full" : "w-full px-4 pb-28 pt-6 sm:px-6 md:pb-10 lg:px-8 2xl:px-12"}>
        <Routes>
          <Route path="/" element={<NaKartu />} />
          {KARTY.map((k) => {
            const nahradni = NAHRADNI[k.id];
            return (
              <Route
                key={k.id}
                path={k.cesta}
                element={nahradni ? <Navigate to={karta(nahradni).cesta} replace /> : <Studio key={k.id} karta={k.id} />}
              />
            );
          })}
          {                                                                       }
          <Route path="/prubeh" element={<NaKartu />} />
          <Route path="/galerie" element={<Galerie />} />
          {                                                                                                 }
          <Route path="/asistent" element={<Asistent />} />
          {                                                                     }
          <Route path="/sprava-modelu" element={<Modely />} />
          <Route path="/nastaveni" element={<Nastaveni />} />
          <Route path="/nastaveni/:oblast" element={<Nastaveni />} />
          <Route path="*" element={<Nenalezeno />} />
        </Routes>
      </main>
    </div>
  );
}
