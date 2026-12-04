import bpy, bmesh, json, math, os, shutil, sys, time

VERSION = "cpu_v1"
T_START = time.time()
argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []


def arg(name, default=None, flag=False):
    if name in argv:
        return True if flag else argv[argv.index(name) + 1]
    return default


SPEC = json.load(open(arg("--spec"), encoding="utf-8-sig"))
OUT = os.path.abspath(arg("--out"))
STILL = arg("--still")
V = SPEC["video"]
W, H, FPS = int(V["w"]), int(V["h"]), float(V["fps"])
NFRAMES = int(V["frames"]) if V.get("frames") else int(math.floor(float(V["duration"]) * FPS + 1e-6))
S = SPEC["style"]
PORTRAIT = H > W
SPK = {"S1": "#FFD23F", "S2": "#5CE1FF", "S3": "#FF7AB6", "S4": "#9BE564"}
SPK.update(S.get("speaker_colors", {}))
SPK.update(SPEC.get("speaker_colors", {}))


def F(t):
    return int(round(t * FPS)) + 1


def lin(hexstr):
    h = hexstr.lstrip("#")
    c = [int(h[i:i + 2], 16) / 255.0 for i in (0, 2, 4)]
    return tuple(x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c) + (1.0,)



bpy.ops.wm.read_factory_settings(use_empty=True)
scn = bpy.context.scene
scn.render.engine = "CYCLES"
scn.cycles.device = "CPU"
scn.cycles.samples = int(arg("--samples", S.get("samples", 16)))
scn.cycles.use_adaptive_sampling = False
scn.cycles.use_denoising = False
scn.cycles.max_bounces = 0
scn.cycles.transparent_max_bounces = 16
scn.cycles.use_auto_tile = False
scn.render.use_persistent_data = True
if hasattr(scn.render, "compositor_device"):
    scn.render.compositor_device = "CPU"
_thr = int(arg("--threads", 0) or 0)
if _thr > 0:
    scn.render.threads_mode = "FIXED"
    scn.render.threads = _thr
scn.render.fps = max(1, int(round(FPS)))
scn.render.fps_base = scn.render.fps / FPS
scn.render.resolution_x, scn.render.resolution_y, scn.render.resolution_percentage = W, H, 100
scn.render.film_transparent = True
scn.view_settings.view_transform = "Standard"
scn.view_settings.look = "None"
scn.render.image_settings.media_type = "IMAGE"
scn.render.image_settings.file_format = "PNG"
scn.render.image_settings.color_mode = "RGBA"
scn.render.image_settings.compression = 15
world = bpy.data.worlds.new("W"); scn.world = world

cam_d = bpy.data.cameras.new("Cam"); cam_d.type = "ORTHO"; cam_d.ortho_scale = max(W, H)
cam_d.clip_start, cam_d.clip_end = 1, 2000
cam = bpy.data.objects.new("Cam", cam_d); cam.location = (W / 2, H / 2, 1000)
scn.collection.objects.link(cam); scn.camera = cam

FONTS = {}


def font(path):
    if path not in FONTS:
        FONTS[path] = bpy.data.fonts.load(path)
    return FONTS[path]


def link(ob):
    scn.collection.objects.link(ob)
    return ob



MATS = []


def mat(name, color, alpha=1.0, wipe_color=None, page=None):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    m.surface_render_method = "BLENDED"
    nt = m.node_tree; n = nt.nodes
    for x in list(n):
        n.remove(x)
    out = n.new("ShaderNodeOutputMaterial")
    rgb = n.new("ShaderNodeRGB"); rgb.outputs[0].default_value = lin(color)
    col_out = rgb.outputs[0]
    d = {"color": rgb.outputs[0]}
    if wipe_color:
        rgb2 = n.new("ShaderNodeRGB"); rgb2.outputs[0].default_value = lin(wipe_color)
        tc = n.new("ShaderNodeTexCoord"); sep = n.new("ShaderNodeSeparateXYZ")
        rev = n.new("ShaderNodeValue"); rev.outputs[0].default_value = -1e4
        lt = n.new("ShaderNodeMath"); lt.operation = "LESS_THAN"
        mix = n.new("ShaderNodeMix"); mix.data_type = "RGBA"
        nt.links.new(tc.outputs["Object"], sep.inputs[0])
        nt.links.new(sep.outputs["X"], lt.inputs[0]); nt.links.new(rev.outputs[0], lt.inputs[1])
        sock = lambda coll, nm: next(s for s in coll if s.name == nm and s.type == "RGBA")
        fac = next(s for s in mix.inputs if s.name == "Factor" and s.type == "VALUE")
        nt.links.new(lt.outputs[0], fac)
        nt.links.new(rgb.outputs[0], sock(mix.inputs, "A")); nt.links.new(rgb2.outputs[0], sock(mix.inputs, "B"))
        col_out = sock(mix.outputs, "Result")
        d["reveal"] = rev.outputs[0]
    em = n.new("ShaderNodeEmission"); em.inputs["Strength"].default_value = 1.0
    nt.links.new(col_out, em.inputs["Color"])
    tr = n.new("ShaderNodeBsdfTransparent")
    al = n.new("ShaderNodeValue"); al.outputs[0].default_value = alpha
    mx = n.new("ShaderNodeMixShader")
    nt.links.new(al.outputs[0], mx.inputs["Fac"])
    nt.links.new(tr.outputs[0], mx.inputs[1]); nt.links.new(em.outputs[0], mx.inputs[2])
    nt.links.new(mx.outputs[0], out.inputs["Surface"])
    d["alpha"] = al.outputs[0]
    MATS.append((al.outputs[0], alpha, page))
    return m, d


def key(sock, frame, value, interp="LINEAR"):
    sock.default_value = value
    sock.keyframe_insert("default_value", frame=frame)
    _set_interp(sock.id_data, frame, interp)


def _fcurves(action):
    if hasattr(action, "fcurves") and len(getattr(action, "fcurves", [])) > 0:
        return list(action.fcurves)
    out = []
    for layer in getattr(action, "layers", []):
        for strip in layer.strips:
            for cb in getattr(strip, "channelbags", []):
                out.extend(cb.fcurves)
    return out


def _set_interp(idb, frame, interp):
    ad = idb.animation_data
    if ad and ad.action:
        for fc in _fcurves(ad.action):
            for kp in fc.keyframe_points:
                if abs(kp.co.x - frame) < 0.01:
                    kp.interpolation = interp


def key_ob(ob, path, frame, value, interp="BEZIER"):
    setattr(ob, path, value)
    ob.keyframe_insert(path, frame=frame)
    _set_interp(ob, frame, interp)



def text_ob(body, fnt, size, m, bevel=0.0, name="T"):
    cu = bpy.data.curves.new(name, "FONT")
    cu.body = body; cu.font = fnt; cu.size = size; cu.align_x = "LEFT"
    if bevel > 0:
        cu.bevel_depth = bevel; cu.bevel_resolution = 2
    ob = bpy.data.objects.new(name, cu)
    ob.data.materials.append(m)
    return link(ob)


def poly_ob(pts, m, bevel=0.0, name="Shape"):
    cu = bpy.data.curves.new(name, "CURVE")
    cu.dimensions = "2D"; cu.fill_mode = "BOTH"
    if bevel > 0:
        cu.bevel_depth = bevel; cu.bevel_resolution = 2
    sp = cu.splines.new("POLY")
    sp.points.add(len(pts) - 1)
    for p, q in zip(sp.points, pts):
        p.co = (q[0], q[1], 0.0, 1.0)
    sp.use_cyclic_u = True
    ob = bpy.data.objects.new(name, cu)
    ob.data.materials.append(m)
    return link(ob)


def empty(name, parent=None, loc=(0, 0, 0)):
    e = bpy.data.objects.new(name, None)
    link(e)
    if parent:
        e.parent = parent
    e.location = loc
    return e


def rounded_rect(w, h, r, seg=8):
    r = min(r, w / 2, h / 2)
    pts = []
    for cx, cy, a0 in ((w / 2 - r, h / 2 - r, 0), (-w / 2 + r, h / 2 - r, 90), (-w / 2 + r, -h / 2 + r, 180),
                       (w / 2 - r, -h / 2 + r, 270)):
        for k in range(seg + 1):
            a = math.radians(a0 + 90 * k / seg)
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return pts


def ellipse(a, b, seg=72):
    return [(a * math.cos(2 * math.pi * k / seg), b * math.sin(2 * math.pi * k / seg)) for k in range(seg)]


def splice_tail(pts, tip, base):
    ang = math.atan2(tip[1], tip[0])
    k = min(range(len(pts)), key=lambda i: abs(math.remainder(math.atan2(pts[i][1], pts[i][0]) - ang, math.tau)))
    n = len(pts)

    def walk(step):
        d, i = 0.0, k
        while d < base / 2:
            j = (i + step) % n
            d += math.dist(pts[i], pts[j]); i = j
        return i
    a, b = walk(-1), walk(1)
    out = []
    i = b
    while True:
        out.append(pts[i])
        if i == a:
            break
        i = (i + 1) % n
    out.append(tip)
    return out



ONE_LETTER = {"a", "i", "k", "o", "s", "u", "v", "z"}


def case(t):
    return t.upper() if S.get("case") == "upper" else t


def words_of(line):
    ws = []
    for w in line["words"]:
        ws.append(dict(w, disp=case(w["text"])))
    return ws


SPOJKY = {"a", "ale", "že", "protože", "když", "ani", "nebo", "aby", "než", "jestli", "který", "která",
          "které", "kde", "ať", "tak", "pak", "jako", "až", "i"}
JEDNOTKY = {"%", "kč", "km", "m", "cm", "mm", "kg", "g", "l", "s", "min", "h", "let", "roků", "lidí", "korun",
            "procent", "eur", "dolarů", "°c", "°"}


def _holy(t):
    return t.lower().strip(",.?!;:…\"„“”'()")


def glue_ok(ws, i):
    if i + 1 >= len(ws):
        return True
    a, b = ws[i]["text"], ws[i + 1]["text"]
    if _holy(a) in ONE_LETTER:
        return False
    if any(c.isdigit() for c in a) and (_holy(b) in JEDNOTKY or any(c.isdigit() for c in b)):
        return False
    if (a[:1].isupper() and b[:1].isupper() and not a.endswith((",", ".", "?", "!", ";", ":", "…"))
            and i > 0 and not ws[i - 1]["text"].endswith((".", "?", "!", "…"))):
        return False
    if ws[i + 1].get("br_pred"):
        return True
    return True


def priorita_zlomu(ws, i):
    t = ws[i]["text"].rstrip("\"“”»)")
    b = 0.0
    if t.endswith((".", "?", "!", "…")):
        b += 30
    elif t.endswith((",", ";", ":", "–")):
        b += 15
    elif i + 1 < len(ws) and _holy(ws[i + 1]["text"]) in SPOJKY:
        b += 8
    if i + 1 < len(ws):
        b += min(10.0, 20.0 * max(0.0, ws[i + 1]["t0"] - ws[i]["t1"]))
    return b


def split_pages(ws):
    ch = S.get("chunk", {})
    if ch.get("mode", "line") == "line":
        maxc = int(ch.get("max_chars", 64 if PORTRAIT else 84))
        total = len(" ".join(w["disp"] for w in ws))
        trvani = ws[-1]["t1"] - ws[0]["t0"]
        if (total <= maxc and trvani <= 7.0 - float(S.get("hold", 0.5))) or len(ws) < 2:
            return [ws]
        best, bi = 1e9, len(ws) // 2
        for i in range(len(ws) - 1):
            if not glue_ok(ws, i):
                continue
            left = len(" ".join(w["disp"] for w in ws[:i + 1]))
            score = abs(left - total / 2) - priorita_zlomu(ws, i)
            if score < best:
                best, bi = score, i + 1
        return split_pages(ws[:bi]) + split_pages(ws[bi:])
    mw, mc = int(ch.get("max_words", 3)), int(ch.get("max_chars", 16))
    pages, cur = [], []
    for i, w in enumerate(ws):
        if cur and w.get("pg"):
            pages.append(cur); cur = []
        cand = cur + [w]
        if cur and (len(cand) > mw or len(" ".join(x["disp"] for x in cand)) > mc) and glue_ok(ws, i - 1):
            pages.append(cur); cur = [w]
        else:
            cur = cand
        if i < len(ws) - 1 and ((w["text"][-1] in ",;:" and len(cur) >= 2) or w["text"][-1] in ".?!"):
            pages.append(cur); cur = []
    if cur:
        pages.append(cur)
    return pages


def break_lines(ws, cpl, max_lines):
    txt = lambda a: len(" ".join(w["disp"] for w in a))
    vynucene = [i for i in range(1, len(ws)) if ws[i].get("br_pred")]
    if vynucene:
        i = vynucene[0]
        return break_lines(ws[:i], cpl, 1) + break_lines(ws[i:], cpl, max(1, max_lines - 1))
    if txt(ws) <= cpl or len(ws) == 1 or max_lines < 2:
        return [ws]
    best, bi = None, None
    for i in range(1, len(ws)):
        if not glue_ok(ws, i - 1):
            continue
        a, b = txt(ws[:i]), txt(ws[i:])

        score = max(a, b) * 2 + (0 if b >= a else 3) - priorita_zlomu(ws, i - 1) + 40 * (max(a, b) > cpl)
        if best is None or score < best:
            best, bi = score, i
    if bi is None:
        return [ws]
    lines = [ws[:bi], ws[bi:]]
    if max_lines > 2 and txt(lines[1]) > cpl:
        lines = [lines[0]] + break_lines(lines[1], cpl, max_lines - 1)
    return lines



FNT = font(S["font"])
SIZE = float(S["size"]) * H
probe = text_ob("H", FNT, SIZE, mat("probe", "#FFFFFF")[0], name="probe")
bpy.context.view_layer.update()
CAP_H = probe.bound_box[1][1] if probe.bound_box[1][1] > 0 else 0.7 * SIZE
CAP_H = max(v[1] for v in probe.bound_box)
SPACE = float(S.get("space", 0.26)) * SIZE
bpy.data.objects.remove(probe)

SAFE = S.get("safe_portrait" if PORTRAIT else "safe_landscape",
             {"top": 0.15, "bottom": 0.35, "left": 0.178, "right": 0.178} if PORTRAIT else
             {"top": 0.10, "bottom": 0.12, "left": 0.10, "right": 0.10})
SAFE_W = W * (1 - SAFE["left"] - SAFE["right"])





_SIRKY = {}
_PROBE_M = mat("probe_sirka", "#FFFFFF")[0]


def sirka_slova(disp):
    if disp not in _SIRKY:
        ob = text_ob(disp, FNT, SIZE, _PROBE_M, name="sirka")
        bpy.context.view_layer.update()
        xs = [v[0] for v in ob.bound_box]


        _SIRKY[disp] = max(xs)
        cu = ob.data
        bpy.data.objects.remove(ob)
        bpy.data.curves.remove(cu)
    return _SIRKY[disp]


def sirka_bloku(lines):
    return max(sum(sirka_slova(w["disp"]) for w in row) + SPACE * max(0, len(row) - 1) for row in lines)


def zlom_do_zony(words, cpl, max_lines, okraj):
    misto = SAFE_W - okraj
    for c in range(cpl, 3, -1):
        for ml in (max_lines, max_lines + 1, max_lines + 2):
            lines = break_lines(words, c, ml)
            if sirka_bloku(lines) <= misto:
                return lines


    lines, cur = [], []
    for i, w in enumerate(words):
        if cur and sirka_bloku([cur + [w]]) > misto and glue_ok(words, i - 1):
            lines.append(cur); cur = []
        cur.append(w)
    if cur:
        lines.append(cur)
    if sirka_bloku(lines) <= misto and len(lines) <= max_lines + 2:
        return lines
    return break_lines(words, cpl, max_lines)


ANCH =S.get("anchor_portrait" if PORTRAIT else "anchor_landscape", {"y": 0.6, "valign": "center"})

pages_meta = []
visible_ranges = []
all_pages = []
for li, line in enumerate(SPEC["lines"]):
    ws = words_of(line)
    for pg in split_pages(ws):
        all_pages.append({"line": li, "words": pg, "speaker": line.get("speaker", "S1"), "bubble": line.get("bubble"),
                          "anchor_y": line.get("anchor_y"), "anchor_x": line.get("anchor_x")})



_okraj_k = 2 * float(S.get("outline", 0.0))
if S.get("box"):
    _okraj_k = max(_okraj_k, 2 * S["box"].get("pad_x", 0.5) + S["box"].get("stripe", 0) * 2)
_wmax = max((sirka_slova(w["disp"]) for p in all_pages for w in p["words"]), default=0.0)
if _wmax > 0 and _wmax + _okraj_k * SIZE > SAFE_W:
    _k = SAFE_W / (_wmax + _okraj_k * SIZE) * 0.99
    print(f"[titulky] nejdelsi slovo sirsi nez zona: pismo celeho filmu x{_k:.3f}")
    SIZE *= _k; CAP_H *= _k; SPACE *= _k
    _SIRKY.clear()

hold = float(S.get("hold", 0.5)); lead = float(S.get("lead", 0.0)); min_dur = float(S.get("min_dur", 0.84))
CPS = float(S.get("cps", 0) or 0)
KONEC_FILMU = (NFRAMES - 2) / FPS
for i, p in enumerate(all_pages):
    t0 = max(0.0, p["words"][0]["t0"] - lead)
    t1 = max(p["words"][-1]["t1"] + hold, t0 + min_dur)
    strop = KONEC_FILMU
    if i + 1 < len(all_pages):
        nxt = all_pages[i + 1]
        n0 = max(0.0, nxt["words"][0]["t0"] - lead)
        if nxt["line"] == p["line"]:
            t1 = n0
            strop = min(strop, n0)
        else:
            strop = min(strop, n0 - 2.0 / FPS)
    p["cps_poznamka"] = None
    znaku = len(" ".join(w["text"] for w in p["words"] if w["text"] not in ("–", "-")))
    if CPS > 0 and znaku / max(t1 - t0, 1e-3) > CPS:

        t1 = min(max(t1, t0 + znaku / CPS), p["words"][-1]["t1"] + hold + 1.0)
    t1 = min(t1, strop, t0 + 7.0)



    for c in SPEC.get("cuts", []):
        if t0 < c < t1 and p["words"][-1]["t1"] <= c:
            konec = max(p["words"][-1]["t1"], c - 2.0 / FPS)
            if konec - t0 >= 0.6 + 1.5 / FPS:
                t1 = konec
            break




    MIN_NA_OBRAZE = 0.6 + 1.5 / FPS
    sama = (i == 0 or all_pages[i - 1]["line"] != p["line"]) and \
        (i + 1 >= len(all_pages) or all_pages[i + 1]["line"] != p["line"])
    if sama and t1 - t0 < MIN_NA_OBRAZE:
        chci = max(t1 - MIN_NA_OBRAZE, t0 - 0.3, 0.0)
        volno = 0.0
        if i > 0:
            q = all_pages[i - 1]
            if q["t1"] + 2.0 / FPS > chci:
                mez = max(q["words"][-1]["t1"], q["t0"] + MIN_NA_OBRAZE)
                q["t1"] = max(mez, chci - 2.0 / FPS)
                q["f1"] = min(NFRAMES - 2, max(q["f0"], F(q["t1"]) - 1))
            volno = q["t1"] + 2.0 / FPS
        t0 = max(volno, chci)
    if CPS > 0 and znaku / max(t1 - t0, 1e-3) > CPS + 1e-6:
        p["cps_poznamka"] = f"{znaku / (t1 - t0):.1f} znaku/s > {CPS:.0f}"
    p["t0"], p["t1"] = t0, max(t1, t0 + 1.0 / FPS)
    p["f0"] = F(p["t0"])
    p["f1"] = min(NFRAMES - 2, max(p["f0"], F(p["t1"]) - 1))

anim_in = S.get("in", {"type": "fade", "ms": 120})
anim_out = S.get("out", {"type": "fade", "ms": 120})
word_anim = S.get("word", {"type": "none"})
outline = float(S.get("outline", 0.0)) * SIZE
shadow = S.get("shadow")
fill_hex = S.get("color", "#FFFFFF")
fr = lambda ms: max(1, int(round(ms / 1000 * FPS)))
OPACITY_KEYS = []

for pi, p in enumerate(all_pages):

    spk_col = p["speaker"] if str(p["speaker"]).startswith("#") and len(str(p["speaker"])) == 7 else SPK.get(p["speaker"], "#FFD23F")
    tint = S.get("speaker_tint", {}).get(p["speaker"])
    base_fill = tint or fill_hex
    cpl = int(S.get("cpl_portrait" if PORTRAIT else "cpl_landscape", 26 if PORTRAIT else 42))
    okraj = 2 * outline
    if S.get("box"):
        okraj = max(okraj, 2 * S["box"].get("pad_x", 0.5) * SIZE + S["box"].get("stripe", 0) * SIZE * 2)
    lines = zlom_do_zony(p["words"], cpl, int(S.get("max_lines", 2)), okraj)
    page = empty(f"P{pi}")
    objs = []

    LH = float(S.get("line_height", 1.2)) * SIZE
    row_meta = []
    for ri, row in enumerate(lines):
        x = 0.0; items = []
        for w in row:
            wm, wd = mat(f"F{pi}_{w['text']}", base_fill if word_anim.get("type") != "dim_to_bright" else S.get("dim", "#8A8A8A"),
                         1.0, wipe_color=spk_col if word_anim.get("type") == "wipe" else None, page=pi)
            fob = text_ob(w["disp"], FNT, SIZE, wm, name=f"F{pi}_{w['text']}")
            bpy.context.view_layer.update()
            bb = fob.bound_box
            x0, x1 = min(v[0] for v in bb), max(v[0] for v in bb)
            items.append({"w": w, "fob": fob, "fd": wd, "x": x, "x0": x0, "x1": x1})
            x += x1 + SPACE
        row_w = x - SPACE
        row_meta.append((items, row_w))
    block_w = max(rw for _, rw in row_meta)
    block_h = (len(lines) - 1) * LH + CAP_H
    fit = min(1.0, SAFE_W / (block_w + 2 * outline + 1e-6))
    if S.get("box"):
        bx = S["box"]
        fit = min(fit, SAFE_W / (block_w + 2 * bx.get("pad_x", 0.5) * SIZE + bx.get("stripe", 0) * SIZE * 2))

    if p["bubble"] and S.get("bubble"):
        cx, cy = p["bubble"]["center"][0] * W, H * (1 - p["bubble"]["center"][1])
    else:
        cx = W * (SAFE["left"] + (1 - SAFE["left"] - SAFE["right"]) / 2)
        if p.get("anchor_x") is not None:
            half = (block_w * fit / 2) * float(word_anim.get("scale", 1.0)) + outline
            cx = min(max(p["anchor_x"] * W, W * SAFE["left"] + half), W * (1 - SAFE["right"]) - half)
        ay = p["anchor_y"] if p.get("anchor_y") is not None else ANCH["y"]
        if ANCH.get("valign") == "bottom":
            cy = H * (1 - ay) + block_h * fit / 2 + float(S.get("box", {}).get("pad_y", 0)) * SIZE


            lift = 0.0 if S.get("box") else 0.28 * SIZE * fit + outline
            if shadow and shadow.get("type") == "comp" and not S.get("box"):
                lift += max(0.0, shadow.get("dy", 0)) * SIZE + shadow.get("blur", 0) * SIZE * 0.5
            if anim_in.get("type") == "fade_up":
                lift += anim_in.get("dy", 0.35) * SIZE
            cy += lift
        else:
            cy = H * (1 - ay)
    page.location = (cx, cy, 0)

    word_pivots = []
    for ri, (items, row_w) in enumerate(row_meta):
        base_y = block_h / 2 - CAP_H - ri * LH
        for it in items:
            w = it["w"]
            left = -row_w / 2 + it["x"]
            wcx = left + (it["x0"] + it["x1"]) / 2
            piv = empty(f"WP{pi}_{w['text']}", page, (wcx, base_y + CAP_H / 2, 0))
            fob = it["fob"]; fob.parent = piv
            fob.location = (left - wcx, -CAP_H / 2, 30)
            objs.append(fob)


            if shadow and shadow.get("type") == "copy":
                sh_col = spk_col if shadow.get("color") == "speaker" else shadow.get("color", "#000000")
                sm_, sd = mat(f"S{pi}_{w['text']}", sh_col, shadow.get("alpha", 1.0), page=pi)
                so = text_ob(w["disp"], FNT, SIZE, sm_, name=f"S{pi}_{w['text']}")
                so.parent = piv
                so.location = (left - wcx + shadow["dx"] * SIZE, -CAP_H / 2 - shadow["dy"] * SIZE, 10)
                objs.append(so)
            it["piv"] = piv
            word_pivots.append(it)

    shape_objs = []
    if S.get("box"):
        bx = S["box"]
        bw = block_w + 2 * bx.get("pad_x", 0.5) * SIZE
        bh = block_h + 2 * bx.get("pad_y", 0.3) * SIZE
        bm_, bd = mat(f"Box{pi}", bx.get("color", "#101010"), bx.get("alpha", 0.8), page=pi)
        bo = poly_ob(rounded_rect(bw, bh, bx.get("radius", 0.3) * SIZE), bm_, name=f"Box{pi}")
        bo.parent = page; bo.location = (0, 0, 0); shape_objs.append(bo)
        if bx.get("stripe"):
            sw = bx["stripe"] * SIZE
            stm, _ = mat(f"Stripe{pi}", spk_col, 1.0, page=pi)
            st = poly_ob(rounded_rect(sw, bh, sw / 2), stm, name=f"Stripe{pi}")
            st.parent = page; st.location = (-bw / 2 - sw * 0.2 - sw / 2, 0, 1); shape_objs.append(st)
    if S.get("bubble") and p["bubble"]:
        bb = S["bubble"]
        a = block_w / 2 * 1.18 + bb.get("pad", 0.55) * SIZE
        b = block_h / 2 * 1.35 + bb.get("pad", 0.55) * SIZE
        fit = min(fit, SAFE_W / (2 * a))


        ma, mb = a * fit * 1.08 + outline + 1, b * fit * 1.08 + outline + 1
        cx = min(max(cx, W * SAFE["left"] + ma), W * (1 - SAFE["right"]) - ma)
        cy = min(max(cy, H * SAFE["bottom"] + mb), H * (1 - SAFE["top"]) - mb)
        page.location = (cx, cy, 0)
        if p["bubble"].get("tail") is None:
            pts = ellipse(a, b)
        else:
            tx, ty = p["bubble"]["tail"][0] * W, H * (1 - p["bubble"]["tail"][1])
            tip = ((tx - cx) / fit, (ty - cy) / fit)

            dist = math.hypot(*tip); edge = (a * b) / math.hypot(b * math.cos(math.atan2(tip[1], tip[0])),
                                                                 a * math.sin(math.atan2(tip[1], tip[0])))
            lim = edge + bb.get("tail_max", 1.2) * SIZE
            if dist > lim:
                tip = (tip[0] / dist * lim, tip[1] / dist * lim)
            pts = splice_tail(ellipse(a, b), tip, bb.get("tail_base", 0.9) * SIZE)
        fillc = S.get("bubble_tint", {}).get(p["speaker"], bb.get("color", "#FFFFFF"))
        bm_, _ = mat(f"Bub{pi}", fillc, 1.0, page=pi)
        bo = poly_ob(pts, bm_, name=f"Bub{pi}")
        bo.parent = page; bo.location = (0, 0, 2); shape_objs.append(bo)

    objs += shape_objs
    pages_meta.append({"stranka": pi, "replika": p["line"], "text": " ".join(w["text"] for w in p["words"]),
                       "radky": [" ".join(it["w"]["disp"] for it in items) for items, _ in row_meta],
                       "t0": round(p["t0"], 3), "t1": round(p["t1"], 3), "f0": p["f0"], "f1": p["f1"],
                       "fit": round(fit, 4), "cps_poznamka": p.get("cps_poznamka"),
                       "stred_px": [round(cx, 1), round(H - cy, 1)]})

    f0, f1 = p["f0"], p["f1"]
    for o in objs:
        key_ob(o, "hide_render", 1, True, "CONSTANT")
        key_ob(o, "hide_render", f0, False, "CONSTANT")
        key_ob(o, "hide_render", f1 + 1, True, "CONSTANT")
    visible_ranges.append((f0, f1))

    sc = lambda v: (v * fit, v * fit, 1.0)
    key_ob(page, "scale", f0, sc(1.0))
    it_, ot_ = anim_in.get("type"), anim_out.get("type")
    n_in, n_out = fr(anim_in.get("ms", 120)), fr(anim_out.get("ms", 120))
    if it_ == "pop":
        key_ob(page, "scale", f0, sc(anim_in.get("from", 0.85)))
        key_ob(page, "scale", f0 + max(1, n_in // 2), sc(anim_in.get("over", 1.04)))
        key_ob(page, "scale", f0 + n_in, sc(1.0))
    elif it_ == "bubble":
        key_ob(page, "scale", f0, sc(0.25))
        key_ob(page, "scale", f0 + max(1, n_in * 2 // 3), sc(1.08))
        key_ob(page, "scale", f0 + n_in, sc(1.0))
    elif it_ == "fade_up":
        dy = anim_in.get("dy", 0.35) * SIZE
        key_ob(page, "location", f0, (cx, cy - dy, 0))
        key_ob(page, "location", f0 + n_in, (cx, cy, 0))
    if ot_ == "shrink":
        key_ob(page, "scale", max(f0 + n_in + 1, f1 - n_out), sc(1.0))
        key_ob(page, "scale", f1, sc(0.2))

    if it_ in ("fade", "fade_up"):
        OPACITY_KEYS += [(f0, 0.0), (f0 + n_in, 1.0)]
    else:
        OPACITY_KEYS += [(f0, 1.0)]
    if ot_ == "fade" and f1 - n_out > f0 + n_in:
        OPACITY_KEYS += [(f1 - n_out, 1.0), (f1, 0.0)]

    wt = word_anim.get("type", "none")
    for k, it in enumerate(word_pivots):
        w = it["w"]; piv = it["piv"]; fd = it["fd"]
        wf0 = max(f0, F(w["t0"]))
        wf1 = max(wf0 + 1, F(w["t1"]))
        nxt = F(word_pivots[k + 1]["w"]["t0"]) if k + 1 < len(word_pivots) else f1
        if wt == "highlight_pop":
            key(fd["color"], f0, lin(base_fill), "CONSTANT")
            key(fd["color"], wf0, lin(spk_col), "CONSTANT")
            if k + 1 < len(word_pivots):
                key(fd["color"], nxt, lin(base_fill), "CONSTANT")
            s_hi = word_anim.get("scale", 1.12)
            key_ob(piv, "scale", f0, (1, 1, 1)); key_ob(piv, "scale", wf0, (1, 1, 1))
            key_ob(piv, "scale", wf0 + 2, (s_hi, s_hi, 1)); key_ob(piv, "scale", wf0 + 4, (s_hi * 0.96, s_hi * 0.96, 1))
            if k + 1 < len(word_pivots):
                key_ob(piv, "scale", nxt, (s_hi * 0.96, s_hi * 0.96, 1)); key_ob(piv, "scale", nxt + 2, (1, 1, 1))
        elif wt == "wipe":
            x0, x1 = it["x0"], it["x1"]
            key(fd["reveal"], 1, x0 - 1, "CONSTANT")
            key(fd["reveal"], wf0, x0 - 1, "LINEAR")
            key(fd["reveal"], wf1, x1 + 1, "CONSTANT")
        elif wt == "pop_in":
            key_ob(piv, "scale", 1, (0, 0, 1), "CONSTANT")
            if wf0 - 1 > 1:
                key_ob(piv, "scale", wf0 - 1, (0, 0, 1), "CONSTANT")
            key_ob(piv, "scale", wf0, (0.4, 0.4, 1))
            key_ob(piv, "scale", wf0 + 2, (1.15, 1.15, 1))
            key_ob(piv, "scale", wf0 + 4, (1.0, 1.0, 1))
        elif wt == "dim_to_bright":
            key(fd["color"], f0, lin(S.get("dim", "#8A8A8A")))
            key(fd["color"], wf0, lin(S.get("dim", "#8A8A8A")))
            key(fd["color"], wf0 + 3, lin(base_fill))


tree = bpy.data.node_groups.new("Titulky", "CompositorNodeTree")
tree.interface.new_socket("Image", in_out="OUTPUT", socket_type="NodeSocketColor")
scn.compositing_node_group = tree
N, L = tree.nodes, tree.links.new
rl = N.new("CompositorNodeRLayers")
go = N.new("NodeGroupOutput")
cur, mask = rl.outputs["Image"], rl.outputs["Alpha"]


def rgb_node(hexcol, a=1.0):
    n = N.new("CompositorNodeRGB")
    c = lin(hexcol); n.outputs[0].default_value = (c[0], c[1], c[2], a)
    return n.outputs[0]


def blur(src, px):
    b = N.new("CompositorNodeBlur"); b.inputs["Type"].default_value = "Gaussian"
    b.inputs["Size"].default_value = (px, px)
    L(src, b.inputs["Image"])
    return b.outputs["Image"]


def over(bg, fg, fac=None):
    ao = N.new("CompositorNodeAlphaOver")
    L(bg, ao.inputs["Background"]); L(fg, ao.inputs["Foreground"])
    if fac is not None:
        L(fac, ao.inputs["Factor"])
    return ao.outputs["Image"]


def layer(hexcol, m, opacity=1.0):
    sa = N.new("CompositorNodeSetAlpha"); sa.inputs["Type"].default_value = "Apply Mask"
    L(rgb_node(hexcol), sa.inputs["Image"])
    if opacity < 1.0:
        mm = N.new("ShaderNodeMath"); mm.operation = "MULTIPLY"; mm.inputs[1].default_value = opacity
        L(m, mm.inputs[0]); m = mm.outputs[0]
    L(m, sa.inputs["Alpha"])
    return sa.outputs["Image"]


OUT_PX = int(round(outline))
if OUT_PX > 0:
    de = N.new("CompositorNodeDilateErode"); de.inputs["Type"].default_value = "Distance"
    de.inputs["Size"].default_value = OUT_PX
    L(mask, de.inputs["Mask"])
    mask = blur(de.outputs["Mask"], 1.0)
    cur = over(layer(S.get("outline_color", "#000000"), mask), cur)
if shadow and shadow.get("type") == "comp":
    m = mask
    if shadow.get("blur", 0) > 0:
        m = blur(m, shadow["blur"] * SIZE)
    tr = N.new("CompositorNodeTranslate")
    tr.inputs["X"].default_value = shadow.get("dx", 0) * SIZE
    tr.inputs["Y"].default_value = -shadow.get("dy", 0.05) * SIZE
    L(m, tr.inputs["Image"])
    cur = over(layer(shadow.get("color", "#000000"), tr.outputs["Image"], shadow.get("alpha", 0.5)), cur)
op = N.new("ShaderNodeValue"); op.outputs[0].default_value = 1.0
for f, v in sorted(OPACITY_KEYS):
    key(op.outputs[0], f, v, "LINEAR")
cur = over(rgb_node("#000000", 0.0), cur, op.outputs[0])
L(cur, go.inputs[0])


os.makedirs(OUT, exist_ok=True)
with open(os.path.join(OUT, "pages.json"), "w", encoding="utf-8") as _f:
    json.dump(pages_meta, _f, ensure_ascii=False, indent=1)
scn.frame_start, scn.frame_end = 1, NFRAMES
print(f"[titulky v{VERSION}] style={S.get('name')} pages={len(all_pages)} frames={NFRAMES} build={time.time() - T_START:.1f}s")
if STILL is not None:
    f = F(float(STILL))
    scn.frame_set(f)
    scn.render.filepath = os.path.join(OUT, f"still_{f:04d}.png")
    bpy.ops.render.render(write_still=True)
    print("still ->", scn.render.filepath)
else:
    fdir = os.path.join(OUT, "frames"); os.makedirs(fdir, exist_ok=True)

    rng = sorted(visible_ranges); merged = []
    for a, b in rng:
        if merged and a <= merged[-1][1] + 1:
            merged[-1][1] = max(merged[-1][1], b)
        else:
            merged.append([a, b])
    for a, b in merged:
        scn.frame_start, scn.frame_end = a, min(b, NFRAMES)
        scn.render.filepath = os.path.join(fdir, "f_")
        bpy.ops.render.render(animation=True)
    blank = bpy.data.images.new("blank", W, H, alpha=True)
    blank.pixels = [0.0] * (W * H * 4)
    blank.filepath_raw = os.path.join(OUT, "blank.png"); blank.file_format = "PNG"; blank.save()
    vis = set(f for a, b in merged for f in range(a, min(b, NFRAMES) + 1))
    for f in range(1, NFRAMES + 1):
        if f not in vis:
            shutil.copyfile(blank.filepath_raw, os.path.join(fdir, f"f_{f:04d}.png"))
    print(f"rendered {len(vis)} of {NFRAMES} frames")
print(f"[titulky] total {time.time() - T_START:.1f}s")
