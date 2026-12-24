
from copy import deepcopy


SCENAR_V2 = """Turn the supplied Czech story into exactly N photographs of one continuous scene. N is the supplied Number of panels. Return only the specified JSON. Keep the actual story, causal order and ending.

PEOPLE. Read the whole Czech text before writing. Make one entry per person. Use the same name and spelling throughout. Resolve pronouns and inflected forms. For each person collect ALL explicit traits, including details mentioned later. Translate each detail literally into English, keeping its owner, colour, number and qualifier.
- look: role, age, build, face, facial hair, hair colour AND hairstyle, glasses and other permanent features. Distinguish the exact extent of facial hair and the way hair is styled.
- outfit_start: every initial garment, its colour and pattern, headwear, footwear and worn equipment. Keep later changes in the relevant panel. Leave unspecified details open.

LAYOUT. Decide screen positions ONCE from the viewer's perspective. One layout entry per person and per defining fixed landmark. Use the exact name for a person and a short English noun for a landmark. Honour stated positions and proximity. If unspecified, choose a clear arrangement. Keep this camera axis even in close shots. For moving people use their starting sides and keep their travel direction. Only a crossing explicitly shown in a panel can change sides. Do not put portable objects in layout.

PANELS. Každý řádek políčka piš ČESKY.
Before assigning slots, silently pair each decisive Czech verb with its actor, affected object or target and visible result. Include the starting state and what changes. Map each change to a panel in story order. Reserve the ending. With one slot show the decisive outcome.
Show the setting around the first event. Show those already present in the opening view. Exclude later arrivals from the opening view. Show them first at their scripted approach or entry.
When short of slots, combine a reaction with its still-visible cause in one exposure first. Drop redundant poses before sacrificing any necessary change of state. With spare slots show distinct stages of an existing movement or reaction. Never add filler or new events.
Write exactly N short unnumbered strings in chronological order. Each is ONE exposure with one focal action. Name visible people and keep the original Czech terms for props. Choose the instant when contact, direction or a newly visible result proves the verb. Keep the prior state intact until that instant. Separate actions that cannot coexist. Show discovery through a visible reaction directed at its cause. Never invent evidence of hidden facts. No thoughts, narration or sequences.
Všech N řádků v poli panels musí být výhradně ČESKY.

OBJECTS. Track only story props, including necessary containers. No decorations, substitutes or alternatives. Resolve each Czech noun in context by function and physical form. Use its precise singular English equivalent without an article as label. If ambiguous, add a short distinguishing shape description to the label. Keep one stable id ending in a digit per physical instance. Set first_panel to its first story-justified appearance, counting from 1. Contents belong to the container's state. A handover changes the holder of the same ID.
For each ID write exactly N states in panel order:
- Before first_panel use absent with empty position and condition. At first_panel use visible.
- visible: ONE English position phrase with holder or support and location, plus current visible condition in English. Include the actual contents and physical form where visible. Keep hidden facts out.
- offscreen: still present outside the crop, retain physical position and condition. gone: removed by a story event, empty position and condition.
Carry count, position, holder, shape and contents forward until a depicted event changes them. Keep held objects accounted for during reactions. Use [] for no objects.

Before returning, check every trait and first appearance against the Czech story. Match each decisive verb back to a line with the right actor, object and visible result. Compare successive lines and object states. Repair any missing, premature or unexplained change. Verify all N lines are Czech and each can be photographed as written."""

POKYN_DOPLNEK_V2 = """

Continuity comes before shot variety. Keep existing keys. Match panel i to screenplay line i exactly.
- Copy all identity traits and starting garments with exact colours and wording into each person's marks. Keep outfit consistent until a scripted change. Use smooth fabrics without lettering. Preserve specified patterns. Use exact cast names in visible, once each.
- Follow FIXED LAYOUT from the viewer's side. In staging keep landmarks fixed and give each visible person's side, depth and facing. Never mirror or cross the axis. Only a depicted crossing changes sides.
- One exposure, one focal action. Choose shot and crop to show the physical evidence of the verb. Include the relevant contact, support, direction or result. Anchor seated hips to the supporting surface with legs clear of it. Keep the driver, seat and controls inside the cabin. Keep machine parts in their actual positions across views. If cause and effect cannot share a view, frame the visible effect without relocating parts.
- In action and hands specify whose hand touches which part and how. Trace each visible hand along one continuous arm to its owner's shoulder. Give each hand one compatible pose and each carried item a grip or support. At handover the giver still supports one part while the receiver grips another part of the same single object. Show its source if essential.
- In gaze aim each person's eyes at a precise point consistent with head angle, or specify closed eyes. Show expressions through facial features.
- VISIBLE OBJECTS is exhaustive. In props list each instance once with count, position and visible state. Keep tables clear except for listed items. For empty lists describe clear surfaces or empty hands as appropriate. Exclude portable props from the place field. Omit IDs, absent objects and hidden facts. Use consistent nouns. Check action, staging, gaze and hands against props and the scripted change before returning."""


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
