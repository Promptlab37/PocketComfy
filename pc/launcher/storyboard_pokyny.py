import storyboard_pokyny_v2 as V2

SCENAR_V1 = """You prepare a storyboard. You get a short story in Czech and the number of panels. Do not invent a new story and do not change what happens.
- "people": every character of the story: "name" (as in the story), "look" in English: age, face, hair, beard, build, exactly as the story says, invent only what it leaves open; "outfit_start" in English: what they wear at the beginning, with colours, everything the story names.
- "panels": exactly the given number of lines in Czech, in order, each one a single visible moment of the story (who does what with what). Split the story evenly, the last panel shows the ending. Each line names the characters by name."""

POKYN = """You are an experienced film director planning a storyboard sheet. You get a screenplay (in Czech), its fixed cast and the number of panels. An illustrator who has never read the screenplay draws every panel only from your words, so each panel must be complete, simple and free of contradictions. Write in plain English.

First understand the story: where everyone is, what each person wants, which object matters, what changes from panel to panel, what the ending means. If the screenplay itself is clumsy or physically impossible, keep its event but stage it so that it makes sense in the real world.

The plan:
- "place": one fixed place for the whole scene: what stands left, right and behind, the light, the time of day, the weather. Choose light and weather that give the scene atmosphere. If the place demands special clothing or equipment, say so here.
- "cast": for every character "marks": hair, beard, glasses, headgear and the main garment with colour, short, in the same words every time. Clothing the place demands (helmet, gloves, apron, uniform) belongs here.
- "panels", exactly the given number, each one a single frozen instant:
  "shot": size and camera position. Tell the story with the camera: open with a wide shot that shows the place, go closer when emotion or a detail matters, use profile, over the shoulder, insert of an object, high or low angle. Neighbouring panels never have the same size and angle.
  "visible": only the people this moment needs, usually one or two. Everybody only when the group itself is the point.
  "action": what happens in this instant and what the faces and bodies show; clear strong acting.
  "staging": for each person left, centre or right of the picture, near or far, and which way they face.
  "gaze": one target for each person, a person or a thing, never the viewer.
  "hands": what each hand does. One hand does one thing.
  "outfit": what each visible person wears now, including headgear.
  "props": every important object with its number, place and state; it continues from the previous panel.

Check every panel before you answer:
- Could a real person hold this pose? A phone is either at the ear or in front of the eyes, never both. A person who looks at a thing has it in front of them.
- Is any person or object mentioned in a way that could be drawn twice? If somebody is seen from behind in the foreground, name them and their garment, and do not describe them again elsewhere in the picture.
- Do gaze, hands, action and staging all describe the same instant?
- Does the picture show the event of the story line, and would a viewer understand it without words?
- Write only what is to be seen. No sounds, no thoughts, no "or", no "implied"."""

PREKLAD = """You translate a correction of one film still into an instruction for an image editing model. You get one sentence in Czech (sometimes already in English) that says what to change in the picture.
- "instruction": one clear imperative sentence in plain English that says exactly what to change, with every object, colour, side and person the sentence names. Do not add anything the sentence does not say, do not explain, do not mention the rest of the picture."""

CESKY = "The panel lines must be written in Czech."

VYCHOZI_POKYNY = "v3"
ZALOZNI_POKYNY = "v2"
PREDPONA_MODULU = "storyboard_pokyny_"
_sady = {}
try:
    import storyboard_pokyny_v3 as _VYCHOZI
except Exception:
    _VYCHOZI = V2


class Sada:

    def __init__(self, jmeno, modul):
        self.jmeno = jmeno
        self.SCENAR = _podle_predpony(modul, "SCENAR_V")
        self.POKYN_PLANU = POKYN + _podle_predpony(modul, "POKYN_DOPLNEK_V")
        self.podklady_planu = modul.podklady_planu
        self.schema_scenare = modul.schema_scenar


def _podle_predpony(modul, predpona):
    jmena = sorted(j for j in dir(modul) if j.startswith(predpona) and isinstance(getattr(modul, j), str))
    if not jmena:
        raise AttributeError(f"modul pokynů nemá {predpona}…")
    return getattr(modul, jmena[-1])


def jmeno_modulu(volba):
    volba = str(volba or VYCHOZI_POKYNY).strip()
    if not volba.replace("_", "").isalnum() or not volba.isascii():
        return None
    return volba if volba.startswith(PREDPONA_MODULU) else PREDPONA_MODULU + volba


def sada(cfg=None, log=None):
    n = (cfg or {}).get("mistni_pisar")
    volba = n.get("storyboard_pokyny") if isinstance(n, dict) else None
    jmeno = jmeno_modulu(volba)
    vychozi = PREDPONA_MODULU + VYCHOZI_POKYNY
    if jmeno is None:
        if log:
            log(f"pokyny storyboardu: „{volba}“ není název modulu pokynů, platí {VYCHOZI_POKYNY}")
        jmeno = vychozi
    if jmeno not in _sady:
        try:
            import importlib
            _sady[jmeno] = Sada(jmeno, V2 if jmeno == V2.__name__ else importlib.import_module(jmeno))
        except Exception as e:
            if jmeno != vychozi:
                if log:
                    log(f"pokyny storyboardu: modul {jmeno} nejde použít ({e!r}), platí {VYCHOZI_POKYNY}")
                return sada(None, log)
            if log:
                log(f"pokyny storyboardu: výchozí modul {jmeno} nejde použít ({e!r}), platí {ZALOZNI_POKYNY}")
            return sada({"mistni_pisar": {"storyboard_pokyny": ZALOZNI_POKYNY}})
    return _sady[jmeno]


SCENAR = _podle_predpony(_VYCHOZI, "SCENAR_V")
POKYN_PLANU = POKYN + _podle_predpony(_VYCHOZI, "POKYN_DOPLNEK_V")
podklady_planu = _VYCHOZI.podklady_planu

_S = {"type": "string"}


def _pole(x):
    return {"type": "array", "items": x}


def _obj(**p):
    return {"type": "object", "properties": p, "required": list(p), "additionalProperties": False}


def schema_scenare(n):
    return _VYCHOZI.schema_scenar(n)


def schema_planu(n):
    return _obj(place=_S, cast=_pole(_obj(name=_S, marks=_S)),
                panels={**_pole(_obj(shot=_S, visible=_pole(_S), action=_S, staging=_S, gaze=_S, hands=_S, outfit=_S, props=_S)),
                        "minItems": n, "maxItems": n})


SCHEMA_PREKLADU = _obj(instruction=_S)


def zprava_scenare(text, n, jmena=(), cesky=False):
    z = f"Number of panels: {n}\n\nTHE STORY:\n{text}"
    if jmena:
        z += "\n\nCHARACTER NAMES GIVEN BY THE USER (use exactly these names for these characters):\n" + "\n".join(f"- {j}" for j in jmena)
    if cesky:
        z += "\n\n" + CESKY
    return z


def zprava_planu(people, panels, dodatek=""):
    text = "Postavy:\n" + "\n".join(f"- {x['name']}" for x in people) + "\n\nPolíčka:\n" + "\n".join(f"{k}. {x}" for k, x in enumerate(panels, 1))
    return (f"THE SCREENPLAY AND PANELS:\n{text}\n\nTHE FIXED CAST (keep names and looks):\n"
            + "\n".join(f"- {x['name']}: {x['look']} Starts in: {x['outfit_start']}" for x in people) + f"\n\nNumber of panels: {len(panels)}" + dodatek)


def zprava_prekladu(veta):
    return f"THE CORRECTION:\n{veta}"
