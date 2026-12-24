
from copy import deepcopy


SCENAR_V2 = """Turn the supplied Czech story into exactly N photographs of one continuous scene. N is the supplied Number of panels. Return only the specified JSON. Keep the actual story, causal order and ending.

PEOPLE. Read the whole Czech text before writing. Make one entry per person. Use the same name and spelling throughout. Resolve pronouns and inflected forms. For each person collect ALL explicit traits, including details mentioned later. Translate each detail literally into English, keeping its owner, colour, number and qualifier.
- look: role, age, build, face, facial hair, hair colour AND hairstyle, glasses and other permanent features.
- outfit_start: every initial garment, its colour and pattern, headwear, footwear and worn equipment. Keep later changes in the relevant panel. Leave unspecified details open.
- Translation checks, including Czech case endings: knír/knírem = moustache (upper lip only), plnovous = full beard, cop/copem = braid, culík = ponytail, rusý cop = red braid, šedý knír = grey moustache, kulaté brýle = round glasses, hnědé sako = brown blazer, zelená zástěra = green apron. Use only traits in THIS story.

LAYOUT. Decide screen positions ONCE from the viewer's perspective. One layout entry per person and per defining fixed landmark such as a window. Use the exact name for a person and a short English noun for a landmark. Honour stated positions and proximity. If unspecified, choose a clear arrangement. Keep this camera axis even in close shots. For moving people use their starting sides and keep their travel direction. Only a crossing explicitly shown in a panel can change sides. Do not put portable objects in layout.

PANELS. First identify the turning points and reserve the last image for the ending. Distribute the other beats across the remaining slots in order. With one slot show the decisive outcome. Start the story in motion when space is tight. Show the setting around the first event instead of spending a slot on waiting. If beats outnumber slots, choose the clearest key poses, dropping redundant transitions. If slots outnumber beats, show distinct stages of an existing movement or reaction. Never add filler or a new event.
Write exactly N short unnumbered Czech strings in chronological order. Each is ONE exposure with one focal action. Name the visible people. A held pose, expression or line of sight can support that action. A sip at the lips and inspection of the liquid require separate images. Express discovery through a visible reaction. No thoughts, narration, sequences, "pak", "potom", "následně" or "zatímco". Preserve the cause of the reaction through the original story context. Do not invent visible proof of an invisible fact.

OBJECTS. Track only story props, including necessary containers. No invented tabletop decorations, substitutes or alternatives. One entry per physical instance, stable id ending in a number (e.g. cup1), singular English label without article, first_panel = 1-based first appearance justified by the story. Contents are a state of their container. A handover changes the holder of the same ID.
For each ID write exactly N states in panel order:
- before first_panel use absent with empty position and condition. At first_panel use visible.
- visible: ONE English position phrase with holder/support and location, plus current visible condition. Keep hidden ingredients out of the visible condition. Example position: "in Ana's right hand at her lips". Example condition: "half full". An object cannot rest on a table while held at the lips.
- offscreen: still present outside the crop, retain physical position and condition. gone: removed by a story event, empty position and condition.
Carry state forward until the story changes it. Do not reveal hidden facts early. Use [] for no objects.

Before returning, compare every stated trait against the original Czech, verify all N slots and each object's first appearance, and check that each line can be photographed as written."""

POKYN_DOPLNEK_V2 = """

Continuity takes priority over shot variety. Keep the existing output keys. Match panel i to screenplay line i exactly.
- Copy every supplied identity trait and starting garment with its exact colour and wording into that person's marks. Keep outfit consistent for each visible person until a scripted change. Use exact cast names in visible, once each.
- Use FIXED LAYOUT as viewer screen sides. Put fixed landmarks in place. In staging give each visible person's inherited side, depth and facing. A tighter crop can omit a landmark. Never mirror the scene or cross the axis for variety. Only a depicted crossing updates a moving person's side. Keep shot consistent.
- ONE photograph per line. Use a single focal action. Give each visible person one compatible gaze or closed eyes, and each hand one compatible pose. No sequence, alternatives or guesses.
- VISIBLE OBJECTS is exhaustive per panel. In props give each listed instance once with its count, single position and visible state. For an empty list describe the clear surface or empty hands as appropriate. Never add decor or name absent objects. Keep portable props out of place. All references in action, gaze, hands and staging must agree with props. Use the same noun throughout. Keep IDs and invisible facts out of the picture description. Check all fields together before returning."""


def _obj(**fields):
    return {"type": "object", "properties": fields, "required": list(fields),
            "additionalProperties": False}


def _array(item):
    return {"type": "array", "items": item}


_S = {"type": "string"}
SCHEMA_SCENAR_V2 = _obj(
    people=_array(_obj(name=_S, look=_S, outfit_start=_S)),
    layout=_array(_obj(subject=_S, side={"type": "string", "enum": ["left", "centre", "right"]})),
    panels=_array(_S),
    objects=_array(_obj(
        id=_S, label=_S, first_panel={"type": "integer", "minimum": 1},
        states=_array(_obj(
            visibility={"type": "string", "enum": ["absent", "visible", "offscreen", "gone"]},
            position=_S, condition=_S,
        )),
    )),
)

SCHEMA_PLAN_V2 = _obj(
    place=_S, cast=_array(_obj(name=_S, marks=_S)),
    panels=_array(_obj(shot=_S, visible=_array(_S), action=_S, staging=_S,
                       gaze=_S, hands=_S, outfit=_S, props=_S)),
)


def _pro_n(schema, n):
    if type(n) is not int or n < 1:
        raise ValueError("Počet políček musí být kladné celé číslo.")
    result = deepcopy(schema)
    fields = result["properties"]
    fields["panels"].update(minItems=n, maxItems=n)
    if "objects" in fields:
        obj = fields["objects"]["items"]["properties"]
        obj["states"].update(minItems=n, maxItems=n)
        obj["first_panel"]["maximum"] = n
    return result


def schema_scenar(n):
    return _pro_n(SCHEMA_SCENAR_V2, n)


def schema_plan(n):
    return _pro_n(SCHEMA_PLAN_V2, n)


def podklady_planu(sc, n):
    names = [p["name"] for p in sc["people"]]
    sides = {x["subject"]: x["side"] for x in sc["layout"]}
    if len(sc["panels"]) != n or len(set(names)) != len(names):
        raise ValueError("Chybný počet políček nebo duplicitní jméno.")
    if len(sides) != len(sc["layout"]) or set(names) - sides.keys():
        raise ValueError("V layout chybí postava nebo se opakuje subjekt.")
    rows = [[] for _ in range(n)]
    seen = set()
    for obj in sc["objects"]:
        key, first = obj["id"], obj["first_panel"]
        if not key[-1:].isdigit() or key in seen or not obj["label"].strip():
            raise ValueError(f"Chybné ID, duplicita nebo prázdný název: {key}")
        seen.add(key)
        if len(obj["states"]) != n or not 1 <= first <= n:
            raise ValueError(f"{key}: chybná délka nebo první výskyt.")
        for i, state in enumerate(obj["states"], 1):
            vis = state["visibility"]
            pos, cond = state["position"].strip(), state["condition"].strip()
            if (i < first) != (vis == "absent") or (i == first and vis != "visible"):
                raise ValueError(f"{key}, políčko {i}: rozpor s first_panel.")
            if vis in ("absent", "gone"):
                if pos or cond:
                    raise ValueError(f"{key}, políčko {i}: nepřítomný předmět má polohu nebo stav.")
                continue
            if not pos or not cond:
                raise ValueError(f"{key}, políčko {i}: chybí poloha nebo stav.")
            if vis == "visible":
                rows[i - 1].append(f"one {obj['label']} {pos}, {cond}")
    layout = ", ".join(f"{name} screen {side}" for name, side in sides.items())
    props = "\n".join(f"{i}. {'; '.join(row) or 'none'}" for i, row in enumerate(rows, 1))
    return f"\n\nFIXED LAYOUT (starting sides): {layout}\nVISIBLE OBJECTS BY PANEL:\n{props}"
