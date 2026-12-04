import bpy, json, math, os, sys, time

VERSION = "akcni3d_v1"
T_START = time.time()
argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []


def arg(name, default=None):
    return argv[argv.index(name) + 1] if name in argv else default


SPEC = json.load(open(arg("--spec"), encoding="utf-8-sig"))
OUT = os.path.abspath(arg("--out"))
SAMPLES = int(arg("--samples", 16))
V = SPEC["video"]
W, H, FPS = int(V["w"]), int(V["h"]), float(V["fps"])
NFRAMES = int(V["frames"]) if V.get("frames") else int(math.floor(float(V["duration"]) * FPS + 1e-6))
S = SPEC["style"]
PORTRAIT = H > W
ZONA = S.get("safe_portrait" if PORTRAIT else "safe_landscape") or {"left": 0.1, "right": 0.1, "top": 0.1, "bottom": 0.12}
KOTVA = S.get("anchor_portrait" if PORTRAIT else "anchor_landscape") or {"y": 0.6}
UPPER = S.get("case") == "upper"
MAX_SLOV = int(S.get("chunk", {}).get("max_words", 3))
HOLD = float(S.get("hold", 0.5))
MIN_DUR = float(S.get("min_dur", 0.3))
NASTUP = int(S.get("in", {}).get("frames", 3))
OD_VEL = float(S.get("in", {}).get("from", 0.9))
MIN_LEN = int(S.get("word", {}).get("min_len", 6))
MEZERA_EM = float(S.get("space", 0.42))


def F(t):
    return int(round(t * FPS)) + 1


def hex_lin(h):
    h = h.lstrip("#")
    c = [int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)]
    return tuple(x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c)



for o in list(bpy.data.objects):
    bpy.data.objects.remove(o, do_unlink=True)
sc = bpy.context.scene
sc.render.resolution_x, sc.render.resolution_y, sc.render.resolution_percentage = W, H, 100
sc.render.fps = int(round(FPS))
sc.render.fps_base = sc.render.fps / FPS
sc.frame_start, sc.frame_end = 1, NFRAMES
for eng in ("BLENDER_EEVEE", "BLENDER_EEVEE_NEXT"):
    try:
        sc.render.engine = eng
        break
    except Exception:
        pass
sc.render.film_transparent = True
try:
    sc.eevee.taa_render_samples = SAMPLES
except Exception:
    pass
try:
    sc.render.use_motion_blur = False
except Exception:
    pass
sc.render.image_settings.file_format = "PNG"
sc.render.image_settings.color_mode = "RGBA"
sc.view_settings.view_transform = "Standard"


U = 100.0
cam_d = bpy.data.cameras.new("cam"); cam_d.type = "ORTHO"; cam_d.ortho_scale = max(W, H) / U
cam = bpy.data.objects.new("cam", cam_d); sc.collection.objects.link(cam); sc.camera = cam
cam.location = (0, 0, 50)


def mat(nazev, hexc):
    m = bpy.data.materials.new(nazev); m.use_nodes = True
    nt = m.node_tree; nt.nodes.clear()
    e = nt.nodes.new("ShaderNodeEmission"); e.inputs["Color"].default_value = (*hex_lin(hexc), 1)
    e.inputs["Strength"].default_value = 1.0
    o = nt.nodes.new("ShaderNodeOutputMaterial"); nt.links.new(e.outputs[0], o.inputs[0])
    return m


M_BILA = mat("bila", S.get("color", "#FFFFFF"))
M_AKC = mat("akcent", S.get("accent", "#FFA228"))
M_STIN = mat("stin", S.get("shadow_color", "#000000"))
M_HRANA = mat("hrana", "#0D0D12")
FONT = bpy.data.fonts.load(S["font"])
SIZE_PX = float(S["size"]) * H


def text_obj(txt, m1, m2, vel):
    cu = bpy.data.curves.new("t", "FONT"); cu.body = txt; cu.font = FONT
    cu.size = vel; cu.extrude = 0.05 * vel; cu.bevel_depth = 0.010 * vel; cu.bevel_resolution = 2
    cu.space_character = 1.07
    cu.align_x = "CENTER"; cu.align_y = "CENTER"
    o = bpy.data.objects.new("t", cu); sc.collection.objects.link(o)
    o.data.materials.append(m1); o.data.materials.append(m2)
    return o



VEL = SIZE_PX / U
MAX_W = W * (1 - ZONA["left"] - ZONA["right"]) / U * 0.98
MEZERA = MEZERA_EM * VEL

slova = []
for li, L in enumerate(SPEC["lines"]):
    for w in L["words"]:
        slova.append((li, w, w["text"].upper() if UPPER else w["text"]))


mer = {}
for _, _, t in slova:
    if t not in mer:
        o = text_obj(t, M_BILA, M_HRANA, VEL)
        mer[t] = o
bpy.context.view_layer.update()
sirka = {t: o.dimensions.x for t, o in mer.items()}
for o in mer.values():
    bpy.data.objects.remove(o, do_unlink=True)

nej = max(sirka.values()) if sirka else 1.0
FIT = min(1.0, MAX_W / max(nej, 1e-6))
if FIT < 1.0:
    VEL *= FIT; MEZERA *= FIT
    sirka = {t: s * FIT for t, s in sirka.items()}


def predlozka(t):
    c = t.strip(".,!?…:;\"„“”")
    return len(c) == 1 and t[-1] not in ".,!?…"


stranky = []
for li in range(len(SPEC["lines"])):
    ws = [(w, t) for l2, w, t in slova if l2 == li]
    cur = []
    for k, (w, t) in enumerate(ws):
        sir = sum(sirka[x[1]] for x in cur) + MEZERA * len(cur) + sirka[t]
        if cur and (sir > MAX_W or len(cur) >= MAX_SLOV) and not predlozka(cur[-1][1]):
            stranky.append({"line": li, "words": cur}); cur = []
        cur.append((w, t))
        if t[-1] in ".!?…" and k + 1 < len(ws):
            stranky.append({"line": li, "words": cur}); cur = []
    if cur:
        stranky.append({"line": li, "words": cur})

oprav = []
for p in stranky:
    sir = sum(sirka[t] for _, t in p["words"]) + MEZERA * (len(p["words"]) - 1)
    if sir > MAX_W and len(p["words"]) > 1:
        oprav.append({"line": p["line"], "words": p["words"][:-2]} if len(p["words"]) > 2 else {"line": p["line"], "words": p["words"][:1]})
        oprav.append({"line": p["line"], "words": p["words"][-2:] if len(p["words"]) > 2 else p["words"][1:]})
    else:
        oprav.append(p)
stranky = [p for p in oprav if p["words"]]

for i, p in enumerate(stranky):
    t0 = p["words"][0][0]["t0"]
    t1 = p["words"][-1][0]["t1"]
    dalsi = stranky[i + 1]["words"][0][0]["t0"] if i + 1 < len(stranky) else NFRAMES / FPS
    konec = min(max(t1 + HOLD, t0 + MIN_DUR), dalsi)


    MIN_NA_OBRAZE = 0.6 + 2.5 / FPS
    sama = (i == 0 or stranky[i - 1]["line"] != p["line"]) and \
        (i + 1 >= len(stranky) or stranky[i + 1]["line"] != p["line"])
    if sama and konec - t0 < MIN_NA_OBRAZE:
        chci = max(konec - MIN_NA_OBRAZE, t0 - 0.3, 0.0)
        volno = 0.0
        if i > 0:
            q = stranky[i - 1]
            if q["t1"] + 2.0 / FPS > chci:
                mez = max(q["words"][-1][0]["t1"], q["t0"] + MIN_NA_OBRAZE)
                q["t1"] = max(mez, chci - 2.0 / FPS)
                q["f1"] = min(NFRAMES, max(q["f0"], F(q["t1"]) - 1))
            volno = q["t1"] + 2.0 / FPS
        t0 = max(volno, chci)
    p["t0"], p["t1"] = t0, konec
    p["f0"] = max(1, F(t0))
    p["f1"] = min(NFRAMES, max(p["f0"], F(konec) - 1))
    if i > 0 and p["f0"] <= stranky[i - 1]["f1"]:
        stranky[i - 1]["f1"] = p["f0"] - 1


Y = (0.5 - float(KOTVA.get("y", 0.6))) * H / U


def klice(o, body):
    for f, m, _ in body:
        o.scale = (m, m, m); o.keyframe_insert("scale", frame=f)
    ad = o.animation_data
    try:
        krivky = list(ad.action.fcurves)
    except AttributeError:
        krivky = [fc for lay in ad.action.layers for st in lay.strips for cb in st.channelbags for fc in cb.fcurves]
    mapa = {f: i for f, _, i in body}
    for fc in krivky:
        for kp in fc.keyframe_points:
            kp.interpolation = mapa.get(int(round(kp.co[0])), "CONSTANT")
            if kp.interpolation == "BEZIER":
                kp.easing = "EASE_OUT"


pages_meta = []
for pi, p in enumerate(stranky):
    holy = [t.strip(".,!?…:;\"„“”") for _, t in p["words"]]
    kand = [i for i, h in enumerate(holy) if len(h) >= MIN_LEN]
    akc = max(kand, key=lambda i: len(holy[i])) if kand else -1
    sir = [sirka[t] for _, t in p["words"]]
    celkem = sum(sir) + MEZERA * (len(sir) - 1)
    x = -celkem / 2
    for wi, ((w, t), s) in enumerate(zip(p["words"], sir)):
        cx = x + s / 2; x += s + MEZERA
        o = text_obj(t, M_AKC if wi == akc else M_BILA, M_HRANA, VEL)
        o.location = (cx, Y, 0)
        fw = max(p["f0"], min(p["f1"], F(w["t0"])))
        body = [(1, 0.0, "CONSTANT"), (fw, OD_VEL, "BEZIER"), (fw + NASTUP, 1.0, "CONSTANT"), (p["f1"] + 1, 0.0, "CONSTANT")]
        if fw <= 1:
            body = body[1:]
        klice(o, body)
        st = o.copy(); st.data = o.data.copy(); st.data.materials.clear()
        st.data.materials.append(M_STIN); st.data.materials.append(M_STIN)
        sc.collection.objects.link(st)
        if o.animation_data and o.animation_data.action:
            st.animation_data_create(); st.animation_data.action = o.animation_data.action.copy()
        st.delta_location = (0.06 * VEL, -0.08 * VEL, -0.5)
    pages_meta.append({"stranka": pi, "replika": p["line"], "text": " ".join(w["text"] for w, _ in p["words"]),
                       "radky": [" ".join(t for _, t in p["words"])],
                       "t0": round(p["t0"], 3), "t1": round(p["t1"], 3), "f0": p["f0"], "f1": p["f1"],
                       "fit": round(FIT, 4), "cps_poznamka": None})

os.makedirs(os.path.join(OUT, "frames"), exist_ok=True)
with open(os.path.join(OUT, "pages.json"), "w", encoding="utf-8") as f:
    json.dump(pages_meta, f, ensure_ascii=False, indent=1)
sc.render.filepath = os.path.join(OUT, "frames", "f_")
bpy.ops.render.render(animation=True)
print(f"[titulky v{VERSION}] style={S.get('name')} pages={len(stranky)} frames={NFRAMES} fit={FIT:.3f} build={time.time() - T_START:.1f}s")
