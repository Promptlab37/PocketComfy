import type { ComponentType, ReactNode } from "react";
import type { CastiFormulare } from "../ui/formular";
import { FormularObrazek } from "../stranky/Obrazek";
import { FormularVideo } from "../stranky/Video";
import { FormularUprava } from "../stranky/Uprava";
import { FormularZvetsit } from "../stranky/Zvetsit";
import { FormularStoryboard } from "../stranky/Storyboard";
import { FormularUhelKamery } from "../stranky/UhelKamery";
import { FormularOpravaFotky } from "../stranky/OpravaFotky";
import { FormularVymenaTvare } from "../stranky/VymenaTvare";
import { FormularDomalovat } from "../stranky/Domalovat";
import { FormularModel3d } from "../stranky/Model3d";
import { FormularHudba } from "../stranky/Hudba";
import { FormularAllInOne } from "../stranky/AllInOne";
import { FormularLongMiniMax } from "../stranky/LongMiniMax";
import { FormularPohyb } from "../stranky/Pohyb";
import { FormularUpravitVideo } from "../stranky/UpravitVideo";
import { FormularVylepsitVideo } from "../stranky/VylepsitVideo";
import { FormularChat } from "../stranky/Chat";
import { FormularProjekt } from "../stranky/Projekt";
import { FormularDialogy } from "../stranky/Dialogy";
import { FormularFilmStoryboard } from "../stranky/FilmStoryboard";
import { FormularObrazkovyScenar } from "../stranky/ObrazkovyScenar";
import { FormularRezieSceny } from "../stranky/RezieSceny";
import type { IdKarty } from "./karty";

export interface VlastnostiFormulare {
  ramec: (c: CastiFormulare) => ReactNode;
  podPolem?: ReactNode;
}

export const FORMULARE: Partial<Record<IdKarty, ComponentType<VlastnostiFormulare>>> = {
  IMAGE: FormularObrazek,
  EDIT: FormularUprava,
  UPSCALE: FormularZvetsit,
  SBLIST: FormularStoryboard,
  THREESTEP: FormularVideo,
  ANGLE: FormularUhelKamery,
  RESTORE: FormularOpravaFotky,
  FACESWAP: FormularVymenaTvare,
  INPAINT: FormularDomalovat,
  MODEL3D: FormularModel3d,
  MUSIC: FormularHudba,
  ALLINONE: FormularAllInOne,
  LONGMM: FormularLongMiniMax,
  POHYB: FormularPohyb,
  UPRAVA_VIDEA: FormularUpravitVideo,
  VYLEPSENI_VIDEA: FormularVylepsitVideo,
  CHAT: FormularChat,
  PROJEKT: FormularProjekt,
  TALK: FormularDialogy,
  SBFILM: FormularFilmStoryboard,
  SCENAR: FormularObrazkovyScenar,
  PREVIS: FormularRezieSceny,
};
