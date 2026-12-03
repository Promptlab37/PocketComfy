
import json
import math
import os
import sys
import time

import bpy
from mathutils import Vector

T0 = time.time()
argv = sys.argv[sys.argv.index('--') + 1:]
SC_JSON, OUT = argv[0], argv[1]
os.makedirs(OUT, exist_ok=True)
S = json.load(open(SC_JSON, encoding='utf-8'))

bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene
N = int(S['snimku'])
FPS = int(S.get('fps', 24))


def _f(d, k, v):
    try:
        return float(d.get(k, v))
    except (TypeError, ValueError):
        return v



def objekt(o):
    tvar = o.get('tvar', 'kvadr')
    x, y, z = _f(o, 'x', 0), _f(o, 'y', 0), _f(o, 'z', 0)
    if tvar == 'kvadr':
        sx, sy, sz = _f(o, 'sx', 1), _f(o, 'sy', 1), _f(o, 'sz', 1)
        bpy.ops.mesh.primitive_cube_add(location=(x, y, z + sz / 2))
        ob = bpy.context.object
        ob.scale = (sx / 2, sy / 2, sz / 2)
    elif tvar == 'valec':
        r, sz = _f(o, 'r', 0.3), _f(o, 'sz', 1)
        bpy.ops.mesh.primitive_cylinder_add(radius=r, depth=sz, location=(x, y, z + sz / 2), vertices=20)
        ob = bpy.context.object
    elif tvar == 'kuzel':
        r, sz = _f(o, 'r', 0.5), _f(o, 'sz', 1)
        bpy.ops.mesh.primitive_cone_add(radius1=r, radius2=0, depth=sz, location=(x, y, z + sz / 2), vertices=16)
        ob = bpy.context.object
    else:
        r = _f(o, 'r', 0.5)
        bpy.ops.mesh.primitive_uv_sphere_add(radius=r, location=(x, y, z + r), segments=20, ring_count=12)
        ob = bpy.context.object
    ob.rotation_euler = (0, 0, math.radians(_f(o, 'rot', 0)))
    return ob


for o in S.get('objekty', []):
    objekt(o)



def figurina(i, vyska):
    k = vyska / 1.75
    root = bpy.data.objects.new(f'postava{i}', None)
    sc.collection.objects.link(root)

    def dil(kind, loc, dims, parent, name):
        if kind == 'cyl':
            bpy.ops.mesh.primitive_cylinder_add(radius=dims[0] * k, depth=dims[1] * k,
                                                location=tuple(c * k for c in loc), vertices=16)
        else:
            bpy.ops.mesh.primitive_uv_sphere_add(radius=dims[0] * k, location=tuple(c * k for c in loc),
                                                 segments=16, ring_count=10)
        o = bpy.context.object
        o.name = f'{name}{i}'
        o.parent = parent
        return o

    def kloub(name, loc, parent):
        e = bpy.data.objects.new(f'{name}{i}', None)
        sc.collection.objects.link(e)
        e.parent = parent
        e.location = tuple(c * k for c in loc)
        return e

    trup = kloub('trupk', (0, 0, 0.93), root)
    dil('cyl', (0, 0, 0.32), (0.21, 0.6), trup, 'trup')
    dil('cyl', (0, 0, 0.0), (0.19, 0.16), trup, 'panev')
    dil('cyl', (0, 0, 0.67), (0.05, 0.12), trup, 'krk')
    dil('sph', (0, 0, 0.80), (0.12,), trup, 'hlava')
    kycle, kolena, ramena, lokty = [], [], [], []
    for s in (-1, 1):
        kc = kloub(f'kycel{s}', (0.1 * s, 0, 0.88), root)
        dil('cyl', (0, 0, -0.22), (0.1, 0.44), kc, f'stehno{s}')
        kl = kloub(f'koleno{s}', (0, 0, -0.44), kc)
        dil('cyl', (0, 0, -0.21), (0.085, 0.42), kl, f'lytko{s}')
        kycle.append(kc)
        kolena.append(kl)
    for s in (-1, 1):
        rm = kloub(f'rameno{s}', (0.28 * s, 0, 0.57), trup)
        dil('cyl', (0, 0, -0.16), (0.06, 0.32), rm, f'paze{s}')
        lk = kloub(f'loket{s}', (0, 0, -0.32), rm)
        dil('cyl', (0, 0, -0.16), (0.05, 0.32), lk, f'predlokti{s}')
        ramena.append(rm)
        lokty.append(lk)
    return root, trup, kycle, kolena, ramena, lokty


POSTAVY = []
for i, p in enumerate(S.get('postavy', [])[:3]):
    vyska = _f(p, 'vyska', 1.75)
    start = Vector((float(p['start'][0]), float(p['start'][1]), 0))
    cil = Vector((float(p.get('cil', p['start'])[0]), float(p.get('cil', p['start'])[1]), 0))
    akce = p.get('akce', 'chuze')
    if (cil - start).length < 0.05:
        akce = 'stoji'
    root, trup, kycle, kolena, ramena, lokty = figurina(i, vyska)
    smer = cil - start
    if akce == 'stoji':

        heading = -math.pi + math.radians(_f(p, 'natoceni', 0))
    else:
        heading = math.atan2(smer.y, smer.x) - math.pi / 2
    krok = 1.25 if akce == 'beh' else 0.72
    for f in range(1, N + 1):
        t = (f - 1) / max(1, N - 1)
        poz = start.lerp(cil, t) if akce != 'stoji' else start
        root.location = poz
        root.rotation_euler = (0, 0, heading)
        root.keyframe_insert('location', frame=f)
        root.keyframe_insert('rotation_euler', frame=f)
        if akce == 'stoji':
            uhel_n, uhel_r, kol, lok, predklon = 0.0, 0.0, 0.0, 0.0, 0.0
            faze = 0.0
        else:
            ujito = smer.length * t
            faze = math.pi * ujito / krok
            uhel_n, uhel_r = (0.75, 0.9) if akce == 'beh' else (0.42, 0.35)
            kol, lok, predklon = (1.2, 1.4, 0.22) if akce == 'beh' else (0.55, 0.25, 0.04)
        trup.rotation_euler = (-predklon, 0, 0)
        trup.keyframe_insert('rotation_euler', frame=f)
        for j in range(2):
            fz = faze + j * math.pi
            kycle[j].rotation_euler = (uhel_n * math.sin(fz), 0, 0)
            kolena[j].rotation_euler = (-kol * max(0.0, math.sin(fz + math.pi / 2)) if akce != 'stoji' else 0, 0, 0)
            ramena[j].rotation_euler = (-uhel_r * math.sin(fz), 0, 0)
            lokty[j].rotation_euler = (lok, 0, 0)
            for o in (kycle[j], kolena[j], ramena[j], lokty[j]):
                o.keyframe_insert('rotation_euler', frame=f)
    POSTAVY.append((root, vyska))


def poloha_postavy(idx, f):
    root, vyska = POSTAVY[idx]
    sc.frame_set(f)
    return Vector((root.matrix_world.translation.x, root.matrix_world.translation.y, vyska * 0.75))



K = S.get('kamera', {})
kam0 = Vector((_f(K, 'x', 0), _f(K, 'y', -7), _f(K, 'vyska', 1.55)))
c = K.get('cil') or [0, 0, 1.2]
cil0 = Vector((float(c[0]), float(c[1]), float(c[2]) if len(c) > 2 else 1.2))
pohyb = K.get('pohyb', 'staticka')
rozsah = _f(K, 'rozsah', 0)
bpy.ops.object.camera_add(location=kam0)
cam = bpy.context.object
sc.camera = cam
cam.data.lens = _f(K, 'ohnisko', 35)
cam.data.clip_start = 0.05
cam.data.clip_end = 200
smer0 = (cil0 - kam0)
vod = Vector((smer0.x, smer0.y, 0)).normalized() if smer0.xy.length > 1e-3 else Vector((0, 1, 0))
bok = Vector((vod.y, -vod.x, 0))
start_postavy = poloha_postavy(0, 1) if POSTAVY else None


def kamera_v_case(f):
    t = (f - 1) / max(1, N - 1)
    e = t * t * (3 - 2 * t)
    poz, cil = kam0.copy(), cil0.copy()
    if pohyb == 'najezd':
        poz = kam0 + vod * (rozsah or 0.35 * smer0.xy.length) * e
    elif pohyb == 'odjezd':
        poz = kam0 - vod * (rozsah or 0.35 * smer0.xy.length) * e
    elif pohyb in ('vlevo', 'vpravo'):
        d = (rozsah or 2.0) * (1 if pohyb == 'vpravo' else -1)
        poz = kam0 + bok * d * e
        cil = cil0 + bok * d * e
    elif pohyb == 'sleduje' and POSTAVY:
        cil = poloha_postavy(0, f)
    elif pohyb == 'doprovod' and POSTAVY:
        p = poloha_postavy(0, f)
        poz = kam0 + (p - start_postavy) * Vector((1, 1, 0))
        cil = cil0 + (p - start_postavy) * Vector((1, 1, 0))
    elif pohyb == 'oblet':
        u = math.radians(rozsah or 40) * (e - 0.5)
        r = kam0 - cil0
        poz = cil0 + Vector((r.x * math.cos(u) - r.y * math.sin(u), r.x * math.sin(u) + r.y * math.cos(u), r.z))
    return poz, cil


DRAHA = []
for f in range(1, N + 1):
    poz, cil = kamera_v_case(f)
    DRAHA.append((poz, cil))
for f, (poz, cil) in enumerate(DRAHA, start=1):
    cam.location = poz
    cam.rotation_euler = (cil - poz).to_track_quat('-Z', 'Y').to_euler()
    cam.keyframe_insert('location', frame=f)
    cam.keyframe_insert('rotation_euler', frame=f)

sc.render.resolution_x, sc.render.resolution_y = int(S['sirka']), int(S['vyska'])
sc.render.resolution_percentage = 100
sc.render.fps = FPS
sc.frame_start, sc.frame_end = 1, N


hloubky = []
for f in sorted({1, N, *[1 + (N - 1) * i // 5 for i in range(6)]}):
    sc.frame_set(f)
    dg = bpy.context.evaluated_depsgraph_get()
    mw = cam.matrix_world
    vpred = (mw.to_quaternion() @ Vector((0, 0, -1))).normalized()
    ramec = [mw @ v for v in cam.data.view_frame(scene=sc)]
    for iy in range(15):
        for ix in range(25):
            u, v = (ix + 0.5) / 25, (iy + 0.5) / 15
            horni = ramec[3].lerp(ramec[0], u)
            dolni = ramec[2].lerp(ramec[1], u)
            bod = horni.lerp(dolni, v)
            smer = (bod - mw.translation).normalized()
            hit, loc, *_ = sc.ray_cast(dg, mw.translation, smer, distance=200)
            if hit:
                hloubky.append((loc - mw.translation).dot(vpred))
hloubky.sort()
if hloubky:
    NEAR = max(0.1, hloubky[int(0.02 * (len(hloubky) - 1))] * 0.9)
    FAR = min(120.0, hloubky[int(0.98 * (len(hloubky) - 1))] * 1.05)
else:
    NEAR, FAR = 0.5, 20.0
if FAR - NEAR < 1.0:
    FAR = NEAR + 1.0


m = bpy.data.materials.new('Hloubka')
m.use_nodes = True
nt = m.node_tree
nt.nodes.clear()
cd = nt.nodes.new('ShaderNodeCameraData')
mr = nt.nodes.new('ShaderNodeMapRange')
em = nt.nodes.new('ShaderNodeEmission')
vystup = nt.nodes.new('ShaderNodeOutputMaterial')
mr.clamp = True
mr.inputs[1].default_value = NEAR
mr.inputs[2].default_value = FAR
mr.inputs[3].default_value = 1.0
mr.inputs[4].default_value = 0.0
nt.links.new(cd.outputs['View Z Depth'], mr.inputs[0])
nt.links.new(mr.outputs[0], em.inputs['Color'])
nt.links.new(em.outputs[0], vystup.inputs['Surface'])
for ob in sc.objects:
    if ob.type == 'MESH':
        ob.data.materials.clear()
        ob.data.materials.append(m)
w = bpy.data.worlds.new('W')
w.use_nodes = True
bg = next(n for n in w.node_tree.nodes if n.type == 'BACKGROUND')
bg.inputs[0].default_value = (0, 0, 0, 1)
sc.world = w

eng = [i.identifier for i in bpy.types.RenderSettings.bl_rna.properties['engine'].enum_items]
sc.render.engine = next(e for e in eng if 'EEVEE' in e)
views = [i.identifier for i in bpy.types.ColorManagedViewSettings.bl_rna.properties['view_transform'].enum_items]
sc.view_settings.view_transform = 'Raw' if 'Raw' in views else 'Standard'
sc.render.image_settings.file_format = 'PNG'
sc.render.image_settings.color_mode = 'RGB'
sc.render.filepath = os.path.join(OUT, 'd_')
bpy.ops.render.render(animation=True)

info = {'near': round(NEAR, 3), 'far': round(FAR, 3), 'engine': sc.render.engine, 'snimku': N,
        'paprsku': len(hloubky), 'cas_s': round(time.time() - T0, 1), 'blender': bpy.app.version_string}
json.dump(info, open(os.path.join(OUT, 'info.json'), 'w', encoding='utf-8'))
print('[previs] HOTOVO', json.dumps(info), flush=True)
