# Blender (headless): GLB einer Begleiterin -> Skelett + Gewichte -> .fsm + Textur + Vorschau.
#   blender -b -P export_fsm.py -- <in.glb> <id> <ausgabe-ordner> [einstellungen.json]
# Ausgabe: <ordner>/<id>.fsm, <ordner>/<id>.png (Textur, 1024), <ordner>/<id>_vorschau.png
# einstellungen.json (optional): {"yaw": Grad um Z, "faces": Ziel-Dreiecke, "height": Bloecke,
#   "joints": {"hips":[x,y,z] ...} (Bruchteile der Hoehe, Blender-Achsen), "hair": [x,y,z], "hair_tail": [x,y,z]}
# Achsen: Blender Z oben, Figur blickt nach -Y, linke Seite bei +X.
# Minecraft-Modellraum: (x, z, -y) -> Y oben, Blick +Z, links +X, Fuesse bei y=0.
import bpy, bmesh, sys, os, json, math, struct
from mathutils import Vector, Matrix

args = sys.argv[sys.argv.index('--') + 1:]
glb, bid, outdir = args[:3]
glb, outdir = os.path.abspath(glb), os.path.abspath(outdir).replace(os.sep, '/')
cfg = json.load(open(args[3], encoding='utf-8')) if len(args) > 3 else {}
FACES = int(cfg.get('faces', 16000))
HEIGHT = float(cfg.get('height', 1.85))
TEX = int(cfg.get('tex', 1024))

bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=glb)
meshes = [o for o in bpy.context.scene.objects if o.type == 'MESH']
bpy.ops.object.select_all(action='DESELECT')
for o in meshes:
    o.select_set(True)
bpy.context.view_layer.objects.active = meshes[0]
if len(meshes) > 1:
    bpy.ops.object.join()
body = bpy.context.view_layer.objects.active
bpy.ops.object.parent_clear(type='CLEAR_KEEP_TRANSFORM')
for o in list(bpy.context.scene.objects):
    if o is not body:
        bpy.data.objects.remove(o, do_unlink=True)
if cfg.get('yaw'):
    body.rotation_euler = (0, 0, math.radians(cfg['yaw']))
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)

# Ausduennen auf das Ziel (Rechenzeit im Spiel), Normalen glatt.
nf = len(body.data.polygons)
if nf > FACES:
    mod = body.modifiers.new('dec', 'DECIMATE')
    mod.ratio = FACES / nf
    bpy.ops.object.modifier_apply(modifier='dec')
bm = bmesh.new()
bm.from_mesh(body.data)
bmesh.ops.triangulate(bm, faces=bm.faces[:])
bmesh.ops.remove_doubles(bm, verts=bm.verts[:], dist=1e-6)
bm.to_mesh(body.data)
bm.free()
for p in body.data.polygons:
    p.use_smooth = True

# Groesse: Fuesse auf 0, mittig, Hoehe HEIGHT.
vs = [v.co.copy() for v in body.data.vertices]
zmin = min(v.z for v in vs); zmax = max(v.z for v in vs)
k = HEIGHT / (zmax - zmin)
low = [v for v in vs if v.z < zmin + 0.1 * (zmax - zmin)]
cx = sum(v.x for v in low) / len(low); cy = sum(v.y for v in low) / len(low)
body.data.transform(Matrix.Scale(k, 4) @ Matrix.Translation((-cx, -cy, -zmin)))
body.data.update()
H = HEIGHT
V = [v.co.copy() for v in body.data.vertices]


def pct(vals, q):
    vals = sorted(vals)
    return vals[min(len(vals) - 1, max(0, int(q * len(vals))))]


def front(z0, z1, side=0, xmin=0.0, xmax=0.09):
    """Vorderseite (kleinstes y) einer Scheibe, ohne Schweife/Haare hinten."""
    pts = [v for v in V if z0 * H <= v.z <= z1 * H and xmin * H <= (v.x * side if side else abs(v.x)) <= xmax * H]
    if not pts:
        return None, None
    fy = pct([v.y for v in pts], 0.03)
    near = [v for v in pts if v.y < fy + 0.10 * H]
    return fy, pct([v.x for v in near], 0.5)


# Gelenke schaetzen (A-Haltung), Einstellungen ueberschreiben. Tiefe = Vorderseite + halbe Koerpertiefe.
J = {}
for name, z, depth in (('hips', 0.50, 0.06), ('spine', 0.58, 0.055), ('chest', 0.68, 0.055), ('neck', 0.81, 0.04), ('head', 0.85, 0.07)):
    fy, _ = front(z - 0.02, z + 0.02)
    J[name] = Vector((0, (fy if fy is not None else 0) + depth * H, z * H))
J['head_top'] = Vector((0, J['head'].y, H))
cfront = J['chest'].y - 0.055 * H
for s, S in ((1, 'l'), (-1, 'r')):
    J[f'{S}_shoulder'] = Vector((s * 0.085 * H, J['chest'].y, 0.79 * H))
    arm = [v for v in V if 0.30 * H <= v.z <= 0.80 * H and v.x * s > 0.13 * H and v.y < cfront + 0.13 * H]
    if arm:
        far = pct([v.x * s for v in arm], 0.97)
        tip = [v for v in arm if v.x * s >= far - 0.02 * H]
        hand = Vector((s * (far - 0.03 * H), sum(v.y for v in tip) / len(tip), sum(v.z for v in tip) / len(tip)))
    else:
        hand = Vector((s * 0.2 * H, J['chest'].y, 0.45 * H))
    J[f'{S}_wrist'] = hand
    J[f'{S}_elbow'] = (J[f'{S}_shoulder'] + hand) / 2 + Vector((0, 0.01 * H, 0))
    for nm, z, xm in (('hip', 0.47, 0.11), ('knee', 0.27, 0.15), ('ankle', 0.05, 0.22)):
        fy, cx = front(z - 0.03, z + 0.03, s, 0.005, xm)
        J[f'{S}_{nm}'] = Vector((cx if cx is not None else s * 0.06 * H, (fy if fy is not None else 0) + 0.035 * H, z * H))
    J[f'{S}_hip'].x = s * max(abs(J[f'{S}_hip'].x), 0.05 * H)
for name, f in cfg.get('joints', {}).items():
    J[name] = Vector(f) * H
hair = Vector(cfg.get('hair', (0, 0.06, 0.86))) * H
hair_tail = Vector(cfg.get('hair_tail', (0, 0.10, 0.62))) * H

# Skelett in fester Reihenfolge (wie BuddyModel.java).
BONES = [  # name, kopf, ende, eltern
    ('hips', 'hips', 'spine', -1), ('spine', 'spine', 'chest', 0), ('chest', 'chest', 'neck', 1),
    ('neck', 'neck', 'head', 2), ('head', 'head', 'head_top', 3),
    ('arm.L', 'l_shoulder', 'l_elbow', 2), ('fore.L', 'l_elbow', 'l_wrist', 5),
    ('arm.R', 'r_shoulder', 'r_elbow', 2), ('fore.R', 'r_elbow', 'r_wrist', 7),
    ('leg.L', 'l_hip', 'l_knee', 0), ('shin.L', 'l_knee', 'l_ankle', 9),
    ('leg.R', 'r_hip', 'r_knee', 0), ('shin.R', 'r_knee', 'r_ankle', 11),
    ('hair', None, None, 4),
]
arm_data = bpy.data.armatures.new('Rig')
arm = bpy.data.objects.new('Rig', arm_data)
bpy.context.scene.collection.objects.link(arm)
bpy.context.view_layer.objects.active = arm
bpy.ops.object.mode_set(mode='EDIT')
eb = arm_data.edit_bones
heads = []
for name, a, b, par in BONES:
    e = eb.new(name)
    if a is None:
        e.head, e.tail = hair, hair_tail
    else:
        e.head, e.tail = J[a], J[b]
    if (e.tail - e.head).length < 1e-3:
        e.tail = e.head + Vector((0, 0, 0.05))
    if par >= 0:
        e.parent = eb[BONES[par][0]]
    heads.append(e.head.copy())
bpy.ops.object.mode_set(mode='OBJECT')

# Automatische Gewichte (Waerme), sonst Abstand zum Knochen.
bpy.ops.object.select_all(action='DESELECT')
body.select_set(True)
arm.select_set(True)
bpy.context.view_layer.objects.active = arm
ok = True
try:
    bpy.ops.object.parent_set(type='ARMATURE_AUTO')
except Exception as e:
    print('Waerme-Gewichte fehlgeschlagen:', e)
    ok = False
names = [b[0] for b in BONES]
groups = {g.index: names.index(g.name) for g in body.vertex_groups if g.name in names}


def seg_dist(p, a, b):
    ab = b - a
    t = max(0.0, min(1.0, (p - a).dot(ab) / max(ab.length_squared, 1e-9)))
    return (a + ab * t - p).length


LIMB_ARM = float(cfg.get('limb_arm', 0.06))
LIMB_LEG = float(cfg.get('limb_leg', 0.07))
print('Gelenke:', {k: tuple(round(x / H, 3) for x in v) for k, v in J.items()})
segs = []
for i, (name, a, b, par) in enumerate(BONES):
    segs.append((hair, hair_tail) if a is None else (J[a], J[b]))

W = []
empty = 0
for v in body.data.vertices:
    ws = [(groups[g.group], g.weight) for g in v.groups if g.group in groups and g.weight > 0.01]
    if not ws:
        empty += 1
        # Arme und Beine nur fuer Ecken nah am Glied, sonst Rumpf/Kopf/Haar (Schweife, Haare, Rock).
        cand = []
        for i in range(len(BONES)):
            d = seg_dist(v.co, *segs[i])
            if 5 <= i <= 8 and d > LIMB_ARM * H:
                continue
            if 9 <= i <= 12 and d > LIMB_LEG * H:
                continue
            cand.append((d, i))
        d = sorted(cand)[:2]
        a, b = d[0], d[1]
        fa = 1 / max(a[0], 1e-4) ** 2; fb = 1 / max(b[0], 1e-4) ** 2
        ws = [(a[1], fa), (b[1], fb)]
    ws = sorted(ws, key=lambda t: -t[1])[:4]
    s = sum(w for _, w in ws)
    q = [(i, int(round(w / s * 255))) for i, w in ws]
    q[0] = (q[0][0], q[0][1] + 255 - sum(w for _, w in q))
    while len(q) < 4:
        q.append((0, 0))
    W.append(q)
print(f'Gewichte: Waerme={ok}, ohne Gruppe={empty}/{len(W)}')

# Textur aus dem Material holen: nur das Bild, das direkt in "Base Color" geht (nicht ORM/Normal).
img = None
for m in body.data.materials:
    if m and m.use_nodes:
        for n in m.node_tree.nodes:
            if n.type == 'TEX_IMAGE' and n.image:
                for l in n.outputs['Color'].links:
                    if l.to_node.type == 'BSDF_PRINCIPLED' and l.to_socket.name == 'Base Color':
                        img = n.image
if img is None:
    raise SystemExit('keine Grundfarben-Textur im GLB')
print('Textur:', img.name, img.size[:])
src = img.copy()
src.scale(TEX, TEX)
tex = bpy.data.images.new(f'{bid}_tex', TEX, TEX, alpha=True)
tex.pixels.foreach_set(list(src.pixels))
tex.filepath_raw = f'{outdir}/{bid}.png'
tex.file_format = 'PNG'
tex.save()

# Ecken nach (Ecke, UV) aufteilen, Dreiecke sammeln.
me = body.data
uvl = me.uv_layers.active.data
key = {}
P = []; N = []; UV = []; BI = []; BW = []; IDX = []


def mc(v):  # Blender -> Minecraft
    return (v.x, v.z, -v.y)


for poly in me.polygons:
    for li in poly.loop_indices:
        vi = me.loops[li].vertex_index
        u, w = uvl[li].uv
        kk = (vi, round(u, 5), round(w, 5))
        j = key.get(kk)
        if j is None:
            j = len(P)
            key[kk] = j
            P.append(mc(me.vertices[vi].co))
            N.append(mc(me.vertices[vi].normal))
            UV.append((u, 1 - w))
            BI.append([b for b, _ in W[vi]])
            BW.append([x for _, x in W[vi]])
        IDX.append(j)

with open(f'{outdir}/{bid}.fsm', 'wb') as f:
    f.write(struct.pack('<iif', 0x314D5346, 1, HEIGHT))
    f.write(struct.pack('<iii', len(BONES), len(P), len(IDX)))
    for i, (name, a, b, par) in enumerate(BONES):
        f.write(struct.pack('<i', par))
        f.write(struct.pack('<3f', *mc(heads[i])))
    for p in P:
        f.write(struct.pack('<3f', *p))
    for n in N:
        f.write(struct.pack('<3f', *n))
    for t in UV:
        f.write(struct.pack('<2f', *t))
    for b in BI:
        f.write(bytes(b))
    for b in BW:
        f.write(bytes(b))
    f.write(struct.pack(f'<{len(IDX)}i', *IDX))
print(f'{bid}: {len(P)} Ecken, {len(IDX) // 3} Dreiecke')

# Vorschau: vorne, Seite, hinten, mit Textur (Workbench, schnell).
sc = bpy.context.scene
sc.render.engine = 'BLENDER_WORKBENCH'
sc.display.shading.light = 'FLAT'
sc.display.shading.color_type = 'TEXTURE'
sc.render.resolution_x, sc.render.resolution_y = 1200, 800
sc.render.film_transparent = True
arm.hide_render = True
body.parent = None
body.modifiers.clear()
cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
sc.collection.objects.link(cam)
cam.data.type = 'ORTHO'
cam.data.ortho_scale = H * 1.6
sc.camera = cam
# Drei Kopien nebeneinander statt drei Bilder.
for i, yaw in enumerate((0, 90, 180)):
    if i == 0:
        o = body
    else:
        o = body.copy(); o.data = body.data; sc.collection.objects.link(o)
        o.modifiers.clear()
    o.rotation_mode = 'XYZ'
    o.rotation_euler = (0, 0, math.radians(yaw))
    o.location = ((i - 1) * H * 0.55, 0, 0)
body.modifiers.clear()
cam.location = (0, -10, H / 2)
cam.rotation_euler = (math.radians(90), 0, 0)
sc.render.filepath = f'{outdir}/{bid}_vorschau.png'
bpy.ops.render.render(write_still=True)

# Gelenkbild: nur vorne und Seite, rote Kugeln an den Gelenken (zum Einstellen in <id>.json).
red = bpy.data.materials.new('rot'); red.diffuse_color = (1, 0, 0, 1)
for o in list(sc.collection.objects):
    if o.type == 'MESH' and o is not body:
        bpy.data.objects.remove(o, do_unlink=True)
body.location = (-H * 0.3, 0, 0); body.rotation_euler = (0, 0, 0)
side = body.copy(); sc.collection.objects.link(side)
side.location = (H * 0.3, 0, 0); side.rotation_euler = (0, 0, math.radians(90))
pts = dict(J); pts['hair'] = hair; pts['hair_tail'] = hair_tail
for nm, p in pts.items():
    for base, yaw in ((body, 0), (side, 90)):
        q = Matrix.Rotation(math.radians(yaw), 4, 'Z') @ p
        bpy.ops.mesh.primitive_uv_sphere_add(radius=0.012 * H, location=(base.location.x + q.x, q.y - 1.0, q.z))
        bpy.context.active_object.data.materials.append(red)
sc.display.shading.color_type = 'MATERIAL'
sc.render.filepath = f'{outdir}/{bid}_gelenke.png'
bpy.ops.render.render(write_still=True)
