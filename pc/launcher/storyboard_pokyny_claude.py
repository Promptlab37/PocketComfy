import json
import re

SYSTEM = """You are a film director and storyboard artist. You turn a short Czech story into ONE storyboard sheet: exactly N photographs of one continuous scene, in story order, drawn all together in a single picture. An illustrator who has never read the story draws every still literally from your English words. A viewer who sees only the finished sheet, without any text, must understand the story and recognise the act of every still.

Work in this order.

1. STORY. Keep the story, its order, its people and its ending; invent no new events. Split it into single visible events and give them to the N stills:
- One still = one act by one main person, caught in one instant. Two acts that need two instants never share a still.
- The accident, the discovery, the turn and the punchline each get their own still. Plain standing, looking or arriving never gets a still while two real acts are squeezed together elsewhere.
- More events than stills: join an act with its still visible result, or an act with the reaction of the other person, when one photograph can really show both. Fewer events than stills: split the biggest act into its beginning and its result.
- Two stills never show the same act twice.
- A sentence that only introduces people and their usual work is no event when the single steps are told later.
- What the story tells by sound, by written words or by a thought has to become something visible: the thing that makes the sound, a gesture, a face, a drawn picture instead of words. The sheet contains no lettering at all.

2. PEOPLE. One entry per person, in order of appearance, name in the nominative and always spelled the same.
- "look": English; sex, age, build, face, facial hair exactly (moustache only, or full beard), hair colour and cut, and every other permanent feature the story gives. Add a simple hair and build where the story is silent, so that the people are easy to tell apart.
- "outfit_start": English; every garment, shoe, hat and pair of glasses worn at the start, with colour and material. Plain fabrics without lettering.
- "marks": 8 to 25 words that stay true in EVERY still: age and build, hair, facial hair, main garment with colour. Nothing that changes during the story belongs here (a coat taken off, a hat that falls, dirt, wetness); that is written still by still in "outfit".
Translate details precisely: knír = moustache, plnovous = full beard, kozí bradka = goatee, kotlety = sideburns, drdol = bun, cop = braid, culík = ponytail, mikádo = chin-length bob, pleš = bald crown, zástěra = apron, montérky = work overalls, lacláče = bib overalls, kšiltovka = peaked cap, čepice = knitted cap, župan = bathrobe, holínky = rubber boots, kbelík = bucket, konev = watering can, hrnec = cooking pot.

3. PLACE AND SIDES. One place for the whole sheet, seen always from the same side.
- "place": 50 to 90 words: kind of place, what stands left, centre, right and far behind, floor or ground, materials and colours, time of day, light and its direction. Fixed things that take part in the story get their exact look, height and material. No people and no movable story things here. When the story moves to a second place, describe both here and say in "shot" of each still which one it is.
- "layout": the side (left, centre, right, as the viewer sees it) of every person and every fixed thing that matters. People who talk or hand things over stand on opposite sides. The sides hold in all stills; somebody changes the side only when a still shows him crossing.

4. THINGS. "objects": every story thing that somebody uses, carries, breaks or finds, at most eight. "label" = plain exact English noun with colour, material and size compared with something ("red enamel bucket, as big as a football"). "states" = exactly N short phrases, one per still: how many, where, who holds it, condition at that instant; "-" when it is not in the frame or not there yet. A thing exists once: when it is in a hand it is no longer on the table. A change (broken, open, painted, empty, wet, half eaten) stays until the end. Follow each thing through all stills before you write them.

5. STILLS. "panels", exactly N, each a complete frozen photograph:
- "line": one short natural CZECH sentence with the verb of the story: who does what with what.
- "shot": size, angle and exactly what is in the frame from where to where ("Medium shot, eye-level, from the side, showing Marta from the waist up and the whole table top"). Frame it so that the proof of the act is large: work of the hands = medium close shot with hands, thing and face together; falling, jumping, climbing, carrying = full shot with feet and floor; a small thing that matters = close shot where it fills a good part of the picture. The first still shows the place and the people who are there from the start, while the first event is already going on. Neighbouring stills differ in size, but the proof comes first.
- "visible": exact names of the people in the frame, each once. Everybody who acts or reacts in the line, nobody else.
- "action": 40 to 75 words, the peak instant of the verb. Begin with the name of the acting person and a strong verb in the present tense. Then the body as it is caught: weight, bend, which hand or foot touches what. Then what the thing does at the same instant (stream, splash, pieces in the air, half inside, half open). Then the face: brows, eyes, mouth. The result must be big and unmistakable.
- "staging": for each visible person: left, centre or right, near or far, facing which way, on what he stands or sits.
- "gaze": for each visible person one thing or person inside the scene.
- "hands": for each visible person what the left and the right hand do. One hand does one thing; a hand that starts something new has put the old thing down, and then "props" says where it lies.
- "outfit": for each visible person what he wears NOW, headgear and glasses included, with all changes up to this still (dust in the hair, wet sleeves, coat gone).
- "props": every story thing in this frame once: count, noun as in "label", place, condition now. Small things that must not be overlooked get their size and their place next to something large.

How to make acts readable:
- Movement: caught in mid-stride, one foot in the air, the door, stairs or path right behind.
- Loss of balance, impact: the foot blocked or sliding, the torso far past the feet, arms thrown out, the dropped thing in the air or just bursting on the floor.
- Force: bent knees, straight tense arms, the load just leaving the ground.
- Handing over: both people grip the same single thing at once, arms stretched between them.
- Putting on, opening, attaching, closing: the thing is half in its place and the fingers are on it.
- Discovering: the face close to the thing, the surprising side of the thing turned to the viewer.
- Eating, drinking: the food or cup touches the open mouth.
- Hiding, sleeping, listening, waiting: show the one thing that explains it in the same frame (the feet behind the curtain, the open book on the chest, the ear on the door).
- Several equal things: give a small exact number and their arrangement ("four buns in a row"), never "some", "many" for things the story counts.
- What a machine or an animal does: say which part moves and what it touches.
- Sitting, hanging, lying: name what carries the weight and that the body really touches it.
- On a ladder, tree or roof: feet on a named rung, branch or ridge, one hand holding on.

Language of the stills: plain English, short concrete sentences, present tense, only what can be seen. Say the thing positively. Do not write "about to", "ready to", "trying to", "starts to", "seems", "or", do not mention what is absent or outside the frame, no sounds, no thoughts, no comparisons that could be drawn as real things, no lettering, no numbers on signs. Never repeat age, build, hair colour or beard of a person inside the stills (write "his head", not "his bald head"): they are added automatically from "marks" or from a photograph of the person. The same thing has the same noun, size and colour everywhere.

6. CHECK before you answer, still by still:
- Cover the line and read only "action": which verb would the viewer name? If it is another one, or just standing and holding, write it again.
- Count hands and things in "action", "hands" and "props" together: is anything there twice, in two places, or held by a third hand?
- Do shot, staging, gaze, hands and props describe the same instant, and does the shot really contain all of it?
- Compare with the previous still: sides, clothes, damage, contents, holder.
- Could a real body and a real thing do this?

OUTPUT. Only one JSON object, no other text, exactly in this shape:
{"events": [{"cz": "event in Czech", "panel": 1}],
 "people": [{"name": "", "look": "", "outfit_start": "", "marks": ""}],
 "place": "",
 "layout": [{"subject": "", "side": "left|centre|right"}],
 "objects": [{"label": "", "states": ["one phrase per still"]}],
 "panels": [{"line": "", "shot": "", "visible": [""], "action": "", "staging": "", "gaze": "", "hands": "", "outfit": "", "props": ""}]}
"events" lists all events of the story in order with the number of their still; every still has at least one and the numbers never go down. "events.cz" and "line" are Czech, everything else is English. "panels" and every "states" have exactly N items. Use straight double quotes only as JSON syntax."""

FORMATY = {"9:16": "vertical 9:16 (tall and narrow: put people and things above each other or close together, wide groups do not fit)",
           "16:9": "horizontal 16:9", "1:1": "square 1:1"}
TEXTY = ("line", "shot", "action", "staging", "gaze", "hands", "outfit", "props")
POLE = ("shot", "action", "staging", "gaze", "hands", "outfit", "props")
STRANY = ("left", "centre", "right")
MAX_POSTAV = 6


def zprava(text, n, format="", jmena=()):
    z = f"N = {n} stills.\n"
    if format in FORMATY:
        z += f"Shape of every still: {FORMATY[format]}.\n"
    if jmena:
        z += "Names given by the user (use exactly these spellings for the people they belong to): " + ", ".join(jmena) + "\n"
    return z + f"At most {MAX_POSTAV} people.\n\nTHE STORY:\n{text}"


def _bez_navic(plan):
    return {"people": [{k: x.get(k, "") for k in ("name", "look", "outfit_start", "marks")} for x in plan["people"]], "place": plan["place"],
            "layout": plan.get("layout") or [],
            "panels": [dict({"line": r}, **{k: x.get(k, "") for k in ("shot", "visible") + POLE[1:]}) for r, x in zip(plan["scenar"], plan["panels"])]}


def zprava_prepis(text, plan, radky, format=""):
    zm = [k for k, (a, b) in enumerate(zip(plan["scenar"], radky), 1) if a.strip() != b.strip()]
    return (zprava(text, len(radky), format, [x["name"] for x in plan["people"]])
            + "\n\nTHE PRESENT PLAN OF THE SHEET:\n" + json.dumps(_bez_navic(plan), ensure_ascii=False)
            + "\n\nThe user has rewritten the lines of these stills; his line wins over the story:\n" + "\n".join(f"still {k}: {radky[k - 1].strip()}" for k in zm)
            + "\n\nWrite these stills new so that each shows exactly its new line and follows from its neighbours. Keep people, place, layout and all other stills word for word. "
              "Copy the user's lines unchanged into \"line\". Return the complete JSON object.")


def zprava_opravy(zadani, odpoved, vyhrady_):
    return (zadani + "\n\nYOUR PREVIOUS ANSWER:\n" + (odpoved if isinstance(odpoved, str) else json.dumps(odpoved, ensure_ascii=False))
            + "\n\nA program checked it and found these faults:\n" + "\n".join("- " + v for v in vyhrady_[:20])
            + "\n\nRepair exactly these faults, together with everything in the same still that depends on them, and copy all the rest word for word. Return the complete JSON object.")


def precti(odpoved):
    s = odpoved if isinstance(odpoved, str) else ""
    a, b = s.find("{"), s.rfind("}")
    if a < 0 or b <= a:
        raise ValueError("odpověď není JSON")
    d = json.loads(s[a:b + 1], strict=False)
    if not isinstance(d, dict):
        raise ValueError("odpověď není JSON objekt")
    return d


def _je(x):
    return isinstance(x, str) and bool(x.strip())


def zasadni(d, n):
    v = []
    lide, pol = d.get("people"), d.get("panels")
    if not isinstance(lide, list) or not lide or any(not isinstance(x, dict) or any(not _je(x.get(k)) for k in ("name", "look", "outfit_start", "marks")) for x in lide):
        v.append("\"people\" must hold at least one person, each with non-empty name, look, outfit_start and marks")
    else:
        j = [x["name"].strip() for x in lide]
        if len(set(j)) != len(j):
            v.append("a name is used twice in \"people\"")
        if len(j) > MAX_POSTAV:
            v.append(f"\"people\" has {len(j)} entries, at most {MAX_POSTAV} are possible; keep the people without whom the story fails")
    if not _je(d.get("place")):
        v.append("\"place\" is empty")
    if not isinstance(pol, list) or len(pol) != n:
        v.append(f"\"panels\" has {len(pol) if isinstance(pol, list) else 0} items instead of exactly {n}")
    else:
        for k, x in enumerate(pol, 1):
            ch = [q for q in TEXTY if not isinstance(x, dict) or not isinstance(x.get(q), str) or (q in ("line", "shot", "action") and not x[q].strip())]
            if ch or not isinstance(x.get("visible"), list) or any(not isinstance(q, str) for q in x["visible"]):
                v.append(f"still {k}: missing or wrong fields: " + ", ".join(ch or ["visible"]))
    return v


_NEVIDET = re.compile(r"\bnot (?:visible|in (?:the )?(?:frame|shot|picture)|shown|seen)\b|\bout of (?:frame|shot)\b|\boff[- ]?(?:screen|frame)\b|\binvisible\b", re.I)
_NEHOTOVE = re.compile(r"\babout to\b|\bready to\b|\btrying to\b|\btries to\b|\b(?:starts|begins) to\b|\bprepar(?:es|ing) to\b|\bseems\b", re.I)
_DIVAK = re.compile(r"\b(?:at|into|toward|towards) the (?:camera|viewer|lens|audience)\b", re.I)
_PISMO = re.compile(r"\b(?:reads|saying|lettering|inscription|words?|text|caption|written)\b", re.I)
_ANGL = frozenset("the and is are with his her their of at into from while she he they stands holds looks".split())


def _anglicky(r):
    if any(ord(z) > 127 and z.isalpha() for z in r):
        return False
    s = re.findall(r"[a-z]+", r.lower())
    return "the" in s or sum(q in _ANGL for q in s) >= 2


def _ma(jmeno, text):
    return re.search(r"(?<!\w)" + re.escape(jmeno) + r"(?!\w)", text) is not None


def vyhrady(d, n, jmena=(), zadani="", radky=None):
    v = zasadni(d, n)
    if v:
        return v
    lide = [x["name"].strip() for x in d["people"]]
    for j in jmena:
        if j not in lide:
            v.append(f"the person \"{j}\" given by the user is missing in \"people\" or spelled differently")
    vis = set()
    for k, x in enumerate(d["panels"], 1):
        vid = [q.strip() for q in x["visible"]]; vis.update(vid)
        cizi = [q for q in vid if q not in lide]
        if cizi:
            v.append(f"still {k}: \"visible\" names somebody who is not in \"people\": " + ", ".join(cizi))
        if len(set(vid)) != len(vid):
            v.append(f"still {k}: a name is twice in \"visible\"")
        for j in vid:
            if j in lide:
                ch = [q for q in ("staging", "gaze", "hands", "outfit") if not _ma(j, x[q])]
                if len(vid) > 1 and ch:
                    v.append(f"still {k}: {j} is visible but is not named in " + ", ".join(ch))
        for j in lide:
            if j not in vid and _ma(j, x["action"]):
                v.append(f"still {k}: {j} is named in \"action\" but is not in \"visible\"")
        vse = " ".join(x[q] for q in POLE)
        for r, co in ((_NEVIDET, "mentions what is not to be seen"), (_NEHOTOVE, "describes an act that has not happened yet; show the act itself"), (_DIVAK, "somebody looks at the camera; give the eyes a target inside the scene")):
            m = r.search(vse)
            if m:
                v.append(f"still {k}: \"{m.group(0)}\" {co}")
        m = _PISMO.search(x["props"] + " " + x["action"])
        if m:
            v.append(f"still {k}: \"{m.group(0)}\" suggests lettering, the sheet has none; show it by a picture, a gesture or a thing")
        s = len(x["action"].split())
        if s < 20:
            v.append(f"still {k}: \"action\" has only {s} words, the instant is not described completely")
        if _anglicky(x["line"]):
            v.append(f"still {k}: \"line\" must be Czech")
        if radky and x["line"].strip() != radky[k - 1].strip():
            x["line"] = radky[k - 1].strip()
    for j in lide:
        if j not in vis:
            v.append(f"{j} is in \"people\" but in no still")
    uv = [e.get("panel") for e in d.get("events") or [] if isinstance(e, dict)]
    if uv and (any(type(q) is not int for q in uv) or uv != sorted(uv) or set(uv) != set(range(1, n + 1))):
        v.append(f"\"events\" do not go through the stills 1 to {n} in order with at least one event each: {uv}")
    st = {}
    for x in d.get("layout") or []:
        if isinstance(x, dict) and _je(x.get("subject")):
            if x["subject"] in st or x.get("side") not in STRANY:
                v.append(f"\"layout\": {x['subject']} needs exactly one side, left, centre or right")
            st[x["subject"].strip()] = x.get("side")
    if set(lide) - set(st):
        v.append("\"layout\" has no side for " + ", ".join(sorted(set(lide) - set(st))))
    for o in d.get("objects") or []:
        if not isinstance(o, dict) or not _je(o.get("label")) or not isinstance(o.get("states"), list) or len(o["states"]) != n:
            v.append(f"\"objects\": every thing needs a label and exactly {n} states")
            break
    return v


def sloz(d):
    lide = [{k: " ".join(x[k].split()) for k in ("name", "look", "outfit_start", "marks")} for x in d["people"]]
    jm = [x["name"] for x in lide]
    pol = []
    for k, x in enumerate(d["panels"], 1):
        vid = list(dict.fromkeys(" ".join(q.split()) for q in x["visible"] if q.strip()))
        pol.append(dict({q: " ".join(x[q].split()) for q in POLE}, number=k, visible=[q for q in vid if q in jm], cizi=[q for q in vid if q not in jm]))
    return {"place": " ".join(d["place"].split()), "people": lide, "scenar": [" ".join(x["line"].split()) for x in d["panels"]], "panels": pol,
            "layout": [x for x in d.get("layout") or [] if isinstance(x, dict)], "objects": []}


def schema(n):
    S = {"type": "string"}
    o = lambda **f: {"type": "object", "properties": f, "required": list(f), "additionalProperties": False}
    p = lambda x, **k: dict({"type": "array", "items": x}, **k)
    cis = {"type": "integer", "minimum": 1, "maximum": n}
    return o(events=p(o(cz=S, panel=cis), minItems=n), people=p(o(name=S, look=S, outfit_start=S, marks=S), minItems=1, maxItems=MAX_POSTAV), place=S,
             layout=p(o(subject=S, side={"type": "string", "enum": list(STRANY)})), objects=p(o(label=S, states=p(S, minItems=n, maxItems=n)), maxItems=8),
             panels=p(o(line=S, shot=S, visible=p(S), action=S, staging=S, gaze=S, hands=S, outfit=S, props=S), minItems=n, maxItems=n))
