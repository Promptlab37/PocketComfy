import { Navigate, Route, Routes, useLocation } from "react-router";
import { Hlavicka } from "./ui/Hlavicka";
import { Studio } from "./stranky/Studio";
import { Galerie } from "./stranky/Galerie";
import { Nastaveni } from "./stranky/Nastaveni";
import { Modely } from "./stranky/Modely";
import { useJazyk } from "./i18n";
import { useVzhled } from "./vzhled";
import { karta, KARTY, kartaPodleCesty, NAHRADNI } from "./karty/karty";
import { kartaKOtevreni, usePosledniKarty, useSkryteKarty } from "./karty/skryte";

function NaKartu() {
  const skryte = useSkryteKarty();
  const posledni = usePosledniKarty();
  return <Navigate to={karta(kartaKOtevreni(skryte, posledni)).cesta} replace />;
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
          {                                                                     }
          <Route path="/sprava-modelu" element={<Modely />} />
          <Route path="/nastaveni" element={<Nastaveni />} />
          <Route path="*" element={<NaKartu />} />
        </Routes>
      </main>
    </div>
  );
}
