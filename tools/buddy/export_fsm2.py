# Blender (headless): GLB einer Begleiterin -> Skelett (19 Grundknochen + Federketten) -> .fsm (FSM2) + Textur + Bilder.
#   blender -b -P export_fsm2.py -- <in.glb> <id> <ausgabe-ordner> [einstellungen.json]
# Ausgabe: <id>.fsm (nah + fern), <id>.png (Textur), <id>_vorschau.png, <id>_gelenke.png, <id>_pose.png, <id>_gewichte.png
#
# Einstellungen (alles optional, Punkte als Bruchteile der Hoehe in Blender-Achsen):
#   yaw, faces (nah, 40000), far (fern, 7000), height (1.85), tex (2048), joints {name: [x,y,z]},
#   chains [{"name": "zopf", "type": "hair|skirt|tail|cloth", "parent": "head|chest|hips", "points": [[x,y,z], ...]}],
#   skirt [z_oben, z_saum] oder false (vier Rockklappen), back_hair true/false (Strang am Hinterkopf),
#   limb_arm, limb_leg (Gliedradius fuer die Ersatzgewichte)
# Achsen: Blender Z oben, Figur blickt nach -Y, linke Seite bei +X. Minecraft: (x, z, -y).
#
# Gewichte: Waerme-Gewichte scheitern an den offenen TRELLIS-Netzen. Darum eine geschlossene
# Voxel-Kopie gewichten und die Gewichte auf das echte Netz uebertragen (glatt, ohne Risse).
import bpy, bmesh, sys, os, json, math, struct
from mathutils import Vector, Matrix, Euler
from mathutils.kdtree import KDTree

args = sys.argv[sys.argv.index('--') + 1:]
glb, bid, outdir = args[:3]
glb, outdir = os.path.abspath(glb), os.path.abspath(outdir).replace(os.sep, '/')
cfg = json.load(open(args[3], encoding='utf-8')) if len(args) > 3 and os.path.exists(args[3]) else {}
FACES = int(cfg.get('faces', 60000))
LODS = [int(x) for x in cfg.get('lods', [20000, 6000])]  # mittlere und ferne Stufe
HEIGHT = float(cfg.get('height', 1.85))
TEX = int(cfg.get('tex', 2048))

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
body.rotation_mode = 'XYZ'
if cfg.get('yaw'):
    body.rotation_euler = (0, 0, math.radians(cfg['yaw']))
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)

# Groesse: Fuesse auf 0, mittig, Hoehe HEIGHT.
vs = [v.co for v in body.data.vertices]
zmin = min(v.z for v in vs); zmax = max(v.z for v in vs)
k = HEIGHT / (zmax - zmin)
low = [v for v in vs if v.z < zmin + 0.1 * (zmax - zmin)]
cx = sum(v.x for v in low) / len(low); cy = sum(v.y for v in low) / len(low)
body.data.transform(Matrix.Scale(k, 4) @ Matrix.Translation((-cx, -cy, -zmin)))
body.data.update()
H = HEIGHT


def decimate(obj, target):
    nf = sum(len(p.vertices) - 2 for p in obj.data.polygons)
    print('Ausduennen:', nf, '->', target, 'Dreiecke')
    # Bei starkem Faktor bleibt der Kollaps manchmal frueh stehen: dann noch einmal ansetzen.
    for _ in range(4):
        if nf <= target * 1.15:
            break
        mod = obj.modifiers.new('dec', 'DECIMATE')
        mod.ratio = target / nf
        mod.use_collapse_triangulate = True
        bpy.context.view_layer.objects.active = obj
        bpy.ops.object.modifier_apply(modifier='dec')
        n2 = sum(len(p.vertices) - 2 for p in obj.data.polygons)
        if n2 >= nf * 0.97:
            break
        nf = n2
    bm = bmesh.new()
    bm.from_mesh(obj.data)
    bmesh.ops.triangulate(bm, faces=bm.faces[:])
    bmesh.ops.remove_doubles(bm, verts=bm.verts[:], dist=1e-6)
    # Dreiecke zu Vierecken (die Entity-Pipeline zeichnet Vierecke: halb so viele Ecken je Bild).
    # Ausgeduennte Dreiecke sind unregelmaessig: Formschwelle grosszuegig, Knick klein (bleibt flach).
    bmesh.ops.join_triangles(bm, faces=bm.faces[:], angle_face_threshold=math.radians(25),
                             angle_shape_threshold=math.radians(179), cmp_uvs=True, cmp_seam=True, cmp_sharp=False)
    print('  danach', len(bm.faces), 'Flaechen,', sum(1 for f in bm.faces if len(f.verts) == 4), 'Vierecke')
    bm.to_mesh(obj.data)
    bm.free()
    for p in obj.data.polygons:
        p.use_smooth = True


# Hochaufloesende Kopie fuer die ferne Stufe erst nach dem Gewichten ableiten.
decimate(body, FACES)
V = [v.co.copy() for v in body.data.vertices]

# Grundfarben-Textur frueh holen (Farben je Ecke fuer die Haarerkennung, spaeter das Gesicht).
import numpy as np
BASE_IMG = None
for _m in body.data.materials:
    if _m and _m.use_nodes:
        for _n in _m.node_tree.nodes:
            if _n.type == 'TEX_IMAGE' and _n.image:
                for _l in _n.outputs['Color'].links:
                    if _l.to_node.type == 'BSDF_PRINCIPLED' and _l.to_socket.name == 'Base Color':
                        BASE_IMG = _n.image
if BASE_IMG is None:
    raise SystemExit('keine Grundfarben-Textur im GLB')


def img_array(img, size=None):
    """Bild als Feld [zeile von oben, spalte, rgba] in 0..1."""
    im = img.copy() if size else img
    if size and tuple(im.size) != (size, size):
        im.scale(size, size)
    w, h = im.size
    a = np.empty(w * h * 4, np.float32)
    im.pixels.foreach_get(a)
    if size:
        bpy.data.images.remove(im)
    return a.reshape(h, w, 4)[::-1]


TEXS = img_array(BASE_IMG, 1024)  # klein, nur fuer Farben je Ecke
_uv = body.data.uv_layers.active.data
VUV = [None] * len(V)
for _li, _lp in enumerate(body.data.loops):
    if VUV[_lp.vertex_index] is None:
        VUV[_lp.vertex_index] = tuple(_uv[_li].uv)


def tex_at(t, u, v):
    h, w = t.shape[:2]
    return t[min(h - 1, max(0, int((1 - v) * h))), min(w - 1, max(0, int(u * w)))][:3]


VCOL = np.array([tex_at(TEXS, *(VUV[i] or (0, 0))) for i in range(len(V))], np.float32)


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


# ── Gelenke schaetzen (A-Haltung) ───────────────────────────────────
# Hut oder Heiligenschein machen die Figur hoeher als den Koerper: top = Scheitel, crotch = Schritt
# (Bruchteile der Gesamthoehe). Die festen Anteile unten gelten fuer top 1.0 und crotch 0.44.
TOP, CROTCH = float(cfg.get('top', 1.0)), float(cfg.get('crotch', 0.44))


def zf(f):
    if f >= 0.44:
        return CROTCH + (f - 0.44) / 0.56 * (TOP - CROTCH)
    return f * CROTCH / 0.44


J = {}
for name, z, depth in (('hips', 0.50, 0.06), ('spine', 0.58, 0.055), ('chest', 0.68, 0.055), ('neck', 0.81, 0.04), ('head', 0.85, 0.07)):
    z = zf(z)
    fy, _ = front(z - 0.02, z + 0.02)
    J[name] = Vector((0, (fy if fy is not None else 0) + depth * H, z * H))
J['head_top'] = Vector((0, J['head'].y, TOP * H))
cfront = J['chest'].y - 0.055 * H
ARM_X = float(cfg.get('arm_xmax', 9))
for s, S in ((1, 'l'), (-1, 'r')):
    J[f'{S}_clav'] = Vector((s * 0.02 * H, J['chest'].y - 0.01 * H, zf(0.775) * H))
    J[f'{S}_shoulder'] = Vector((s * 0.085 * H, J['chest'].y, zf(0.79) * H))
    arm = [v for v in V if zf(0.30) * H <= v.z <= zf(0.80) * H and ARM_X * H > v.x * s > 0.13 * H and v.y < cfront + 0.13 * H]
    if arm:
        far = pct([v.x * s for v in arm], 0.97)
        tip = [v for v in arm if v.x * s >= far - 0.02 * H]
        hand = Vector((s * (far - 0.03 * H), sum(v.y for v in tip) / len(tip), sum(v.z for v in tip) / len(tip)))
    else:
        hand = Vector((s * 0.2 * H, J['chest'].y, zf(0.45) * H))
    J[f'{S}_elbow'] = (J[f'{S}_shoulder'] + hand) / 2 + Vector((0, 0.01 * H, 0))
    d = (hand - J[f'{S}_shoulder']).normalized()
    J[f'{S}_wrist'] = hand - d * 0.035 * H
    J[f'{S}_hand_tip'] = J[f'{S}_wrist'] + d * 0.085 * H
    for nm, z, xm in (('hip', 0.47, 0.11), ('knee', 0.27, 0.15), ('ankle', 0.055, 0.22)):
        z = zf(z) if nm != 'ankle' else z
        fy, cxx = front(z - 0.03, z + 0.03, s, 0.005, xm)
        J[f'{S}_{nm}'] = Vector((cxx if cxx is not None else s * 0.06 * H, (fy if fy is not None else 0) + 0.035 * H, z * H))
    J[f'{S}_hip'].x = s * max(abs(J[f'{S}_hip'].x), 0.05 * H)
    toe = [v for v in V if v.z < 0.04 * H and abs(v.x - J[f'{S}_ankle'].x) < 0.05 * H]
    ty = pct([v.y for v in toe], 0.02) if toe else J[f'{S}_ankle'].y - 0.07 * H
    J[f'{S}_toe'] = Vector((J[f'{S}_ankle'].x, ty + 0.015 * H, 0.015 * H))
for name, f in cfg.get('joints', {}).items():
    J[name] = Vector(f) * H

# ── Skelett: feste Reihenfolge der Grundknochen (wie BuddyModel.java) ─
TYPES = {'core': 0, 'hair': 1, 'skirt': 2, 'tail': 3, 'cloth': 4}
BONES = [  # name, kopf, ende, eltern, typ
    ('hips', J['hips'], J['spine'], -1, 0), ('spine', J['spine'], J['chest'], 0, 0), ('chest', J['chest'], J['neck'], 1, 0),
    ('neck', J['neck'], J['head'], 2, 0), ('head', J['head'], J['head_top'], 3, 0),
    ('clav.L', J['l_clav'], J['l_shoulder'], 2, 0), ('arm.L', J['l_shoulder'], J['l_elbow'], 5, 0),
    ('fore.L', J['l_elbow'], J['l_wrist'], 6, 0), ('hand.L', J['l_wrist'], J['l_hand_tip'], 7, 0),
    ('clav.R', J['r_clav'], J['r_shoulder'], 2, 0), ('arm.R', J['r_shoulder'], J['r_elbow'], 9, 0),
    ('fore.R', J['r_elbow'], J['r_wrist'], 10, 0), ('hand.R', J['r_wrist'], J['r_hand_tip'], 11, 0),
    ('leg.L', J['l_hip'], J['l_knee'], 0, 0), ('shin.L', J['l_knee'], J['l_ankle'], 13, 0), ('foot.L', J['l_ankle'], J['l_toe'], 14, 0),
    ('leg.R', J['r_hip'], J['r_knee'], 0, 0), ('shin.R', J['r_knee'], J['r_ankle'], 16, 0), ('foot.R', J['r_ankle'], J['r_toe'], 17, 0),
]
CORE = len(BONES)
idx_of = {b[0]: i for i, b in enumerate(BONES)}
LIMBS = {idx_of[n] for n in ('arm.L', 'fore.L', 'hand.L', 'arm.R', 'fore.R', 'hand.R')}
LEGS = {idx_of[n] for n in ('leg.L', 'shin.L', 'foot.L', 'leg.R', 'shin.R', 'foot.R')}


def add_chain(name, typ, parent, pts):
    par = idx_of[parent]
    for i in range(len(pts) - 1):
        nm = f'{name}.{i}'
        BONES.append((nm, pts[i], pts[i + 1], par, TYPES[typ]))
        idx_of[nm] = len(BONES) - 1
        par = len(BONES) - 1


chains = cfg.get('chains')
if chains is None and cfg.get('back_hair', True):
    chains = [{'name': 'haar', 'type': 'hair', 'parent': 'head', 'points': [[0, 0.07, 0.84], [0, 0.10, 0.74], [0, 0.11, 0.64]]}]
CHR0 = {}
for c in chains or []:
    _n0 = len(BONES)
    add_chain(c['name'], c['type'], c.get('parent', 'head'), [Vector(p) * H for p in c['points']])
    if c.get('radius'):
        for _b in range(_n0, len(BONES)):
            CHR0[_b] = float(c['radius'])

# Schweife automatisch: Ecken seitlich neben und hinter der Huefte, nach Winkel um die Wurzel
# (Blick von hinten) in Faecher geteilt; je Fach eine Kette von der Wurzel bis zur Spitze.
AT = cfg.get('auto_tails')
if AT:
    n_side = int(AT.get('n', 6)) // 2
    segs = int(AT.get('segs', 3))
    root = Vector(AT.get('root', [0, 0.08, 0.5])) * H
    arms = [(J[f'{S}_{a}'], J[f'{S}_{b}']) for S in 'lr' for a, b in (('shoulder', 'elbow'), ('elbow', 'wrist'), ('wrist', 'hand_tip'))]

    def sd(p, a, b):
        ab = b - a
        t = max(0.0, min(1.0, (p - a).dot(ab) / max(ab.length_squared, 1e-9)))
        return (a + ab * t - p).length

    xmin = float(AT.get('xmin', 0.13)) * H
    cand = [v for v in V if abs(v.x) > xmin and v.y > root.y - 0.02 * H and zf(0.22) * H < v.z < zf(0.97) * H
            and min(sd(v, a, b) for a, b in arms) > 0.07 * H]
    for side, S in ((1, 'L'), (-1, 'R')):
        pts = [v for v in cand if v.x * side > 0]
        if len(pts) < 50:
            continue
        ang = lambda v: math.atan2(v.z - root.z, abs(v.x))  # -pi/2 (unten) .. pi/2 (oben)
        pts.sort(key=ang)
        cent = [ang(pts[int((k + 0.5) / n_side * len(pts))]) for k in range(n_side)]
        for _ in range(12):  # k-means auf dem Winkel
            groups = [[] for _ in cent]
            for v in pts:
                a = ang(v)
                groups[min(range(len(cent)), key=lambda k: abs(cent[k] - a))].append(v)
            cent = [sum(ang(v) for v in g) / len(g) if g else c for g, c in zip(groups, cent)]
        for k, g in enumerate(groups):
            if len(g) < 30:
                continue
            base = root + Vector((side * 0.03 * H, 0, 0))
            ds = sorted((v - base).length for v in g)
            dmax = ds[int(0.95 * (len(ds) - 1))]
            chain = [base]
            for j in range(1, segs + 1):
                q = dmax * j / segs
                ring = [v for v in g if abs((v - base).length - q) < 0.06 * dmax] or g
                chain.append(sum(ring, Vector()) / len(ring))
            add_chain(f'schweif.{S}{k}', 'tail', 'hips', chain)
            print(f'Schweif {S}{k}: {len(g)} Ecken, Spitze {tuple(round(c / H, 2) for c in chain[-1])}')

# Haare automatisch: Haarfarbe hinten am Kopf messen, Haar-Ecken danach erkennen und in Straehnen
# teilen (Hinterhaar nach x, Seitenstraehnen vorn links/rechts, Pony ueber der Stirn).
AH = cfg.get('auto_hair')
HAIRONLY = set()   # Federknochen, die nur Haar-Ecken bewegen duerfen
HAIRMASK = None
HAIR_NOFACE = None  # Ecken mit Haarfarbe, die nie das Gesichtsbild bekommen
CHR = dict(CHR0)   # eigene Reichweite je Kettenknochen (Bruchteil von H)


def chain_through(pts, segs, z_top, name, parent='head', typ='hair', radius=None):
    """Kette von oben nach unten durch die Schwerpunkte waagrechter Scheiben einer Punktwolke."""
    zs = sorted(v.z for v in pts)
    z_bot = zs[int(0.04 * (len(zs) - 1))]
    if z_top - z_bot < 0.03 * H:
        return 0
    step = (z_top - z_bot) / segs
    out = []
    for k in range(segs + 1):
        zk = z_top - k * step
        sl = [v for v in pts if abs(v.z - zk) < 0.6 * step] or ([out[-1]] if out else pts)
        c = sum(sl, Vector()) / len(sl)
        out.append(Vector((c.x, c.y, zk)))
    first = len(BONES)
    add_chain(name, typ, parent, out)
    for b in range(first, len(BONES)):
        HAIRONLY.add(b)
        if radius:
            CHR[b] = radius
    return len(BONES) - first


def kmeans_x(pts, k):
    pts = sorted(pts, key=lambda v: v.x)
    cent = [pts[int((i + 0.5) / k * len(pts))].x for i in range(k)]
    for _ in range(15):
        groups = [[] for _ in cent]
        for v in pts:
            groups[min(range(k), key=lambda i: abs(cent[i] - v.x))].append(v)
        cent = [sum(v.x for v in g) / len(g) if g else c for g, c in zip(groups, cent)]
    return groups


if AH is not None or cfg.get('hair_rgb'):
    AH = AH or {}
    hd = J['head']
    F = TOP * H - hd.z
    zmid = hd.z + 0.5 * F
    probe = [i for i, v in enumerate(V) if abs(v.z - zmid) < 0.03 * H and v.y > hd.y + 0.03 * H and abs(v.x) < 0.05 * H]
    hc = np.array(cfg['hair_rgb'], np.float32) if cfg.get('hair_rgb') else (np.median(VCOL[probe], axis=0) if probe else None)
    if hc is not None:
        HAIRMASK = np.linalg.norm(VCOL - hc, axis=1) < float(AH.get('tol', 0.17))
        HV = [V[i] for i in np.nonzero(HAIRMASK)[0]]
        print('Haarfarbe', [round(float(c), 2) for c in hc], 'Haar-Ecken', len(HV))
        nb0 = len(BONES)
        # Hinterhaar
        nb_back = int(AH.get('back', 3))
        if nb_back:
            zmin = float(AH.get('back_zmin', 0.3)) * H
            xmax = float(AH.get('back_xmax', 0.14)) * H
            back = [v for v in HV if v.y > hd.y + 0.02 * H and zmin < v.z < hd.z + 0.02 * H and abs(v.x) < xmax]
            if len(back) > 60:
                for gi, g in enumerate(kmeans_x(back, nb_back)):
                    if len(g) > 25:
                        chain_through(g, int(AH.get('back_segs', 4)), hd.z + 0.04 * H, f"hinterhaar{gi}")
        # Seitenstraehnen vor den Schultern
        if AH.get('side', True):
            for s, S in ((1, 'L'), (-1, 'R')):
                side = [v for v in HV if v.y < hd.y - 0.01 * H and v.z < hd.z - 0.01 * H and v.x * s > 0.025 * H
                        and v.z > float(AH.get('side_zmin', 0.3)) * H]
                if len(side) > 40:
                    chain_through(side, int(AH.get('side_segs', 3)), hd.z + 0.02 * H, f'strähne.{S}')
        # Pony: kurze Glieder, nur Haar, kleine Reichweite (die Stirn darunter bleibt still)
        nbang = int(AH.get('bangs', 3))
        if nbang:
            bang = [v for v in HV if v.y < hd.y - 0.035 * H and hd.z + 0.35 * F < v.z < hd.z + 0.8 * F and abs(v.x) < 0.08 * H]
            if len(bang) > 30:
                for gi, g in enumerate(kmeans_x(bang, nbang)):
                    if len(g) > 10:
                        chain_through(g, int(AH.get("bang_segs", 2)), hd.z + 0.85 * F, f"pony{gi}", radius=0.035)
        # Von Hand gesetzte Haarketten (z.B. Zwillingszoepfe) bewegen ebenfalls nur Haar.
        for b in range(CORE, nb0):
            if BONES[b][4] == TYPES['hair']:
                HAIRONLY.add(b)
        print('Haarknochen:', len(BONES) - nb0, 'neu,', len(HAIRONLY), 'nur fuer Haar')

SKIRT = cfg.get('skirt', [0.50, 0.38])
skirt_dirs = []
if SKIRT:
    zt, zh = SKIRT
    ring = [v for v in V if abs(v.z - zh * H) < 0.015 * H]
    for nm, ang in (('rock.v', -90), ('rock.l', 0), ('rock.h', 90), ('rock.r', 180)):
        d = Vector((math.cos(math.radians(ang)), math.sin(math.radians(ang)), 0))
        reach = pct([v.xy.dot(d.xy) for v in ring], 0.9) if ring else 0.12 * H
        base = Vector((J['hips'].x, J['hips'].y, zt * H)) + d * 0.05 * H
        hem = Vector((J['hips'].x, J['hips'].y, zh * H)) + d * max(reach - J['hips'].xy.dot(d.xy), 0.07 * H)
        BONES.append((nm, base, hem, 0, TYPES['skirt']))
        idx_of[nm] = len(BONES) - 1
        skirt_dirs.append((len(BONES) - 1, d))
NB = len(BONES)
assert NB <= 128, NB

arm_data = bpy.data.armatures.new('Rig')
rig = bpy.data.objects.new('Rig', arm_data)
bpy.context.scene.collection.objects.link(rig)
bpy.context.view_layer.objects.active = rig
bpy.ops.object.mode_set(mode='EDIT')
eb = arm_data.edit_bones
for name, a, b, par, typ in BONES:
    e = eb.new(name)
    e.head, e.tail = a, b
    if (e.tail - e.head).length < 1e-3:
        e.tail = e.head + Vector((0, 0, 0.05))
    if par >= 0:
        e.parent = eb[BONES[par][0]]
bpy.ops.object.mode_set(mode='OBJECT')
print('Knochen:', NB, '(Grund', CORE, ')')

# ── Gewichte: geschlossene Voxel-Kopie, Waerme, Uebertrag ───────────
proxy = body.copy()
proxy.data = body.data.copy()
bpy.context.scene.collection.objects.link(proxy)
rm = proxy.modifiers.new('vox', 'REMESH')
rm.mode = 'VOXEL'
rm.voxel_size = float(cfg.get('voxel', 0.007)) * H
rm.adaptivity = 0
bpy.context.view_layer.objects.active = proxy
bpy.ops.object.modifier_apply(modifier='vox')
print('Voxel-Kopie:', len(proxy.data.vertices), 'Ecken')
# Lose Teile (Stab, Hutkrempe, Zoepfe) einzeln waermen: ein Teil ohne passenden Knochen laesst
# sonst die Loesung fuer das ganze Netz scheitern.
bpy.ops.object.select_all(action='DESELECT')
proxy.select_set(True)
bpy.context.view_layer.objects.active = proxy
bpy.ops.object.mode_set(mode='EDIT')
bpy.ops.mesh.select_all(action='SELECT')
bpy.ops.mesh.separate(type='LOOSE')
bpy.ops.object.mode_set(mode='OBJECT')
pieces = [o for o in bpy.context.selected_objects if o.type == 'MESH']
names = [b[0] for b in BONES]
PCO, PW = [], []
ok_parts = 0
# Die Waerme-Loesung scheitert bei kleinen Massstaeben (feste Toleranzen): zehnfach groesser rechnen.
SC = 10.0


def scale_rig(f):
    bpy.ops.object.select_all(action='DESELECT')
    rig.select_set(True)
    bpy.context.view_layer.objects.active = rig
    rig.scale = (f, f, f)
    bpy.ops.object.transform_apply(location=False, rotation=False, scale=True)


scale_rig(SC)
for o in pieces:
    o.data.transform(Matrix.Scale(SC, 4))
for o in pieces:
    if len(o.data.vertices) >= 30:
        bpy.ops.object.select_all(action='DESELECT')
        o.select_set(True)
        rig.select_set(True)
        bpy.context.view_layer.objects.active = rig
        try:
            bpy.ops.object.parent_set(type='ARMATURE_AUTO')
        except Exception as e:
            print('Waerme fehlgeschlagen:', e)
    pg = {g.index: names.index(g.name) for g in o.vertex_groups if g.name in names}
    got = 0
    for v in o.data.vertices:
        w = {pg[g.group]: g.weight for g in v.groups if g.group in pg and g.weight > 0.005}
        got += bool(w)
        PCO.append(v.co / SC)
        PW.append(w)
    ok_parts += got > 0
scale_rig(1 / SC)
print(f'Waerme: {len(pieces)} Teile, {ok_parts} gewichtet, Voxel-Ecken mit Gewicht {sum(1 for w in PW if w)}/{len(PW)}')
proxy = pieces

# Uebertrag: fuer jede echte Ecke die naechsten Voxel-Ecken mischen (KD-Baum, schneller und
# sicherer als der Modifikator ohne passende Gruppen).
kd = KDTree(len(PCO))
for i, co in enumerate(PCO):
    kd.insert(co, i)
kd.balance()


def seg_dist(p, a, b):
    ab = b - a
    t = max(0.0, min(1.0, (p - a).dot(ab) / max(ab.length_squared, 1e-9)))
    return (a + ab * t - p).length


LIMB_ARM = float(cfg.get('limb_arm', 0.06))
LIMB_LEG = float(cfg.get('limb_leg', 0.07))
CHAIN_R = float(cfg.get('chain_r', 0.09))   # Federketten: Reichweite um den Knochen
LIMB_FAR = float(cfg.get('limb_far', 0.11))  # Arme: Reichweite (weite Aermel)
SEGS = [(b[1], b[2]) for b in BONES]


def is_hair(vi):
    return HAIRMASK is not None and vi is not None and bool(HAIRMASK[vi])


def fallback(p, vi=None):
    cand = []
    hair = is_hair(vi)
    for i in range(NB):
        if i in HAIRONLY and not hair:
            continue
        d = seg_dist(p, *SEGS[i])
        if i in LIMBS and d > LIMB_ARM * H:
            continue
        if i in LEGS and d > LIMB_LEG * H:
            continue
        cand.append((d, i))
    cand.sort()
    out = {}
    for d, i in cand[:2]:
        out[i] = 1 / max(d, 1e-4) ** 2
    return out


def weights_for(p, vi=None):
    acc = {}
    tot = 0
    for co, i, d in kd.find_n(p, 6):
        f = 1 / max(d, 0.002) ** 2
        for b, w in PW[i].items():
            acc[b] = acc.get(b, 0) + w * f
        tot += f
    # Waerme kriecht ueber enge Spalten (Zopf neben dem Aermel): Federketten und Arme nur nahe
    # ihrem Knochen gelten lassen, sonst reisst die Huelle bei grossen Ausschlaegen.
    hair = is_hair(vi)
    for b in list(acc):
        if b in HAIRONLY and not hair:
            del acc[b]
        elif b >= CORE and BONES[b][4] != TYPES['skirt'] and seg_dist(p, *SEGS[b]) > CHR.get(b, CHAIN_R) * H:
            del acc[b]
        elif b in LIMBS and seg_dist(p, *SEGS[b]) > LIMB_FAR * H:
            del acc[b]
    if not acc:
        return fallback(p, vi), True
    return {b: w / tot for b, w in acc.items()}, False


def skirt_mix(p, ws):
    """Rock: Klappen nach Richtung um die Huefte, dazu etwas Bein, damit nichts durchstoesst."""
    if not SKIRT:
        return ws
    zt, zh = SKIRT
    if not (zh * H - 0.03 * H <= p.z <= zt * H):
        return ws
    dl = min(seg_dist(p, J['l_hip'], J['l_knee']), seg_dist(p, J['r_hip'], J['r_knee']))
    if dl < LIMB_LEG * H * 0.9:
        return ws
    rel = (p - J['hips']).xy
    if rel.length < 1e-4:
        return ws
    rel.normalize()
    sk = {}
    for b, d in skirt_dirs:
        c = max(0.0, rel.dot(d.xy))
        if c > 0:
            sk[b] = c * c
    s = sum(sk.values()) or 1
    t = max(0.0, min(1.0, (zt * H - p.z) / max((zt - zh) * H, 1e-4)))  # oben fest, unten frei
    legw = {b: w for b, w in ws.items() if b in LEGS}
    lsum = sum(legw.values())
    out = {0: (1 - t) * 0.7 + 0.1}
    for b, w in sk.items():
        out[b] = out.get(b, 0) + t * 0.65 * w / s
    if lsum > 0:
        for b, w in legw.items():
            out[b] = out.get(b, 0) + (0.2 + 0.15 * (1 - t)) * w / lsum
    return out


def pack(ws):
    ws = sorted(((b, w) for b, w in ws.items() if w > 0), key=lambda t: -t[1])[:4]
    s = sum(w for _, w in ws) or 1
    q = [(b, int(round(w / s * 255))) for b, w in ws]
    q[0] = (q[0][0], q[0][1] + 255 - sum(w for _, w in q))
    while len(q) < 4:
        q.append((0, 0))
    return q


# Starre Teile (Stab, Schwert): alles in der Kiste haengt ganz an einem Knochen.
RIGID = [(Vector(r['min']) * H, Vector(r['max']) * H, idx_of[r['bone']]) for r in cfg.get('rigid', [])]
W = []
fb = 0
nrig = 0
for v in body.data.vertices:
    rb = next((b for lo, hi, b in RIGID if all(lo[k] <= v.co[k] <= hi[k] for k in range(3))), None)
    if rb is not None:
        W.append({rb: 1.0})
        nrig += 1
        continue
    ws, f = weights_for(v.co, v.index)
    fb += f
    W.append(skirt_mix(v.co, ws))
print(f'Gewichte: {len(W)} Ecken, Ersatz bei {fb}, starr {nrig}')

# Glaetten ueber die Kanten des echten Netzes: TRELLIS verschmilzt Teile (Zopf am Rock, Hand an
# der Huefte); harte Grenzen reissen dort lange Dreiecke auf, weiche Uebergaenge biegen nur.
_nb = [[] for _ in W]
for e in body.data.edges:
    a, c = e.vertices
    _nb[a].append(c)
    _nb[c].append(a)
_fixed = {i for i, v in enumerate(body.data.vertices)
          if any(all(lo[k] <= v.co[k] <= hi[k] for k in range(3)) for lo, hi, _ in RIGID)}
for _ in range(int(cfg.get('smooth', 3))):
    W2 = []
    for i, ws in enumerate(W):
        if i in _fixed or not _nb[i]:
            W2.append(ws)
            continue
        acc = {b: 0.5 * w / (sum(ws.values()) or 1) for b, w in ws.items()}
        f = 0.5 / len(_nb[i])
        for j in _nb[i]:
            sj = sum(W[j].values()) or 1
            for b, w in W[j].items():
                acc[b] = acc.get(b, 0) + f * w / sj
        W2.append(acc)
    W = W2

# Gruppen auf das echte Netz schreiben (fuer Probehaltung und ferne Stufe).
for nm in names:
    body.vertex_groups.new(name=nm)
for i, ws in enumerate(W):
    for b, w in pack(ws):
        if w > 0:
            body.vertex_groups[b].add([i], w / 255, 'REPLACE')
for o in proxy:
    bpy.data.objects.remove(o, do_unlink=True)

# ── Textur: Grundfarbe oben, darunter vier Gesichtsfelder ───────────
# Das Gesicht der TRELLIS-Textur ist verwaschen. Die Vorlage (die Zeichnung, aus der das Modell
# entstand) hat ein scharfes Gesicht: von vorn auf das Gesicht projizieren, zum Rand hin weich in
# die alte Textur uebergehen. Vier Felder: normal, Blinzeln, Sprechen, Laecheln (der Client
# verschiebt die Gesichts-UVs um ein Feld).
print('Textur:', BASE_IMG.name, BASE_IMG.size[:])
TEXM = img_array(BASE_IMG, TEX)
TILE = TEX // 4
atlas = np.zeros((TEX + TILE, TEX, 4), np.float32)
atlas[:TEX] = TEXM
atlas[:, :, 3] = 1

hd = J['head']
FH = TOP * H - hd.z                      # Kopfhoehe ueber dem Kinngelenk
EZ = hd.z + 0.45 * FH                     # Mitte der Gesichtsellipse
_eye = [v for v in V if abs(v.z - (hd.z + 0.5 * FH)) < 0.02 * H and v.y < hd.y and abs(v.x) < 0.12 * H]
HW = (pct([abs(v.x) for v in _eye], 0.9) if _eye else 0.065 * H) * float(cfg.get('face_w', 0.9))
HH = 0.62 * FH * float(cfg.get('face_h', 1.0))
SIDE = max(2 * HW * 1.15, 2 * HH * 1.1)
FCX = 0.0
FX0, FZ1 = -SIDE / 2, EZ + SIDE / 2       # linke obere Ecke der Gesichtsflaeche (Blender x, z)
FACE_ON = bool(cfg.get('face', True))


def face_r(x, z):
    return np.sqrt(((x - FCX) / HW) ** 2 + ((z - EZ) / HH) ** 2)


FRONT = None        # Tiefenkarte von vorn (kleinstes y je Zelle) ueber dem Gesicht
FRONT_CELL = 1.0


def build_front(verts):
    """Vorderste Tiefe je Zelle aus allen Ecken im Gesichtsbereich."""
    global FRONT, FRONT_CELL
    FRONT_CELL = 0.004 * H
    n = int(2.6 * max(HW, HH) / FRONT_CELL) + 1
    FRONT = np.full((n, n), np.inf, np.float32)
    for co in verts:
        ix, iz = front_cell(co.x, co.z, n)
        if ix is not None:
            FRONT[iz, ix] = min(FRONT[iz, ix], co.y)
    # Luecken zwischen den Ecken schliessen: Minimum ueber die Nachbarn
    F = FRONT.copy()
    for dz in (-1, 0, 1):
        for dx in (-1, 0, 1):
            F = np.minimum(F, np.roll(np.roll(FRONT, dz, 0), dx, 1))
    FRONT = F


def front_cell(x, z, n=None):
    n = n or FRONT.shape[0]
    ix = int((x - FCX) / FRONT_CELL + n / 2)
    iz = int((z - EZ) / FRONT_CELL + n / 2)
    return (ix, iz) if 0 <= ix < n and 0 <= iz < n else (None, None)


def is_face_poly(c, n):
    # Innen auch schraeg stehende Flaechen (Augenhoehlen, Nasenfluegel): die alte Textur zeigte dort
    # Irisfarbe an falscher Stelle.
    if not FACE_ON or c.y > hd.y + 0.09 * H:
        return False
    r = face_r(c.x, c.z)
    # Vorn im Gesicht zaehlt, was von vorn sichtbar ist, nicht die Normale: TRELLIS wickelt dort
    # einzelne Flaechen falsch herum, und manche Iris liegt vertieft hinter dem Kopfgelenk.
    # In den Augen alles vor der Kopfmitte: die Iris sitzt bei TRELLIS oft als Mulde mit
    # verdrehten Flaechen hinter der Lidkante.
    # Manchmal ist das Auge ein tiefer Tunnel, dessen Boden nach vorn zeigt: auch der zaehlt.
    if (c.y < hd.y + 0.03 * H or (n.y < -0.3 and c.y < hd.y + 0.09 * H)) and any(
            ((c.x - feats[s_][0]) / feats[s_][2]) ** 2 + ((c.z - feats[s_][1]) / feats[s_][3]) ** 2 < 1.6 for s_ in 'LR'):
        return True
    if c.y > hd.y + 0.04 * H:
        return False
    if FRONT is not None and r < 0.85:
        ix, iz = front_cell(c.x, c.z)
        if ix is not None and c.y <= FRONT[iz, ix] + 0.025 * H:
            return True
    if c.y > hd.y:
        return False
    return (n.y < -0.15 and r < 1.0) or (n.y < 0.25 and r < 0.8)


def smoothstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def sample(img, px, py):
    """Bikubisch (Catmull-Rom) an Pixelstellen, img [zeile, spalte, kanal]."""
    h, w = img.shape[:2]
    x0, y0 = np.floor(px).astype(int), np.floor(py).astype(int)
    fx, fy = px - x0, py - y0

    def wts(t):
        return [((-t + 2) * t - 1) * t / 2, (((3 * t - 5) * t) * t + 2) / 2, ((-3 * t + 4) * t + 1) * t / 2, ((t - 1) * t * t) / 2]
    wx, wy = wts(fx), wts(fy)
    out = 0
    for j in range(4):
        yy = np.clip(y0 + j - 1, 0, h - 1)
        row = 0
        for i in range(4):
            xx = np.clip(x0 + i - 1, 0, w - 1)
            row = row + img[yy, xx] * wx[i][..., None]
        out = out + row * wy[j][..., None]
    return np.clip(out, 0, 1)


src_path = cfg.get('face_src') or os.path.join(os.path.dirname(glb), '..', 'vorlagen', f'{bid}_0.png')
if FACE_ON and os.path.exists(src_path):
    VOR = img_array(bpy.data.images.load(src_path))[:, :, :3]
    vh, vw = VOR.shape[:2]
    bgv = np.median(np.concatenate([VOR[:8, :8].reshape(-1, 3), VOR[:8, -8:].reshape(-1, 3)]), axis=0)
    mask = np.abs(VOR - bgv).max(axis=2) > 0.12
    rows = np.nonzero(mask.sum(axis=1) > 3)[0]
    top, bot = rows[0], rows[-1]

    # Modell von vorn rendern (flach, Textur) und als ganze Figur mit der Vorlage abgleichen:
    # TRELLIS baut die Ansicht der Vorlage nach, Umriss und Farben passen gut zusammen.
    sc0 = bpy.context.scene
    sc0.render.engine = 'BLENDER_WORKBENCH'
    sc0.display.shading.light = 'FLAT'
    sc0.display.shading.color_type = 'TEXTURE'
    sc0.render.film_transparent = True
    RX, RY = 600, 900
    sc0.render.resolution_x, sc0.render.resolution_y = RX, RY
    sc0.render.resolution_percentage = 100
    OS = H * 1.05
    fcam = bpy.data.objects.new('fcam', bpy.data.cameras.new('fcam'))
    sc0.collection.objects.link(fcam)
    fcam.data.type = 'ORTHO'
    fcam.data.ortho_scale = OS
    fcam.location = (0, -10, H / 2)
    fcam.rotation_euler = (math.radians(90), 0, 0)
    sc0.camera = fcam
    sc0.render.filepath = f'{outdir}/{bid}_front_tmp.png'
    bpy.ops.render.render(write_still=True)
    _ri = bpy.data.images.load(sc0.render.filepath)
    REN = img_array(_ri)
    bpy.data.images.remove(_ri)
    os.remove(sc0.render.filepath)
    bpy.data.objects.remove(fcam, do_unlink=True)
    PPU = RY / OS   # Renderpixel je Einheit
    ren = REN[:, :, :3] * REN[:, :, 3:4] + bgv * (1 - REN[:, :, 3:4])

    def grad(img):
        g = img.mean(axis=2)
        gx = np.zeros_like(g)
        gy = np.zeros_like(g)
        gx[:, 1:-1] = g[:, 2:] - g[:, :-2]
        gy[1:-1] = g[2:] - g[:-2]
        return np.sqrt(gx * gx + gy * gy)

    def resize(img, k):   # naechster Nachbar, Faktor k
        h, w = img.shape[:2]
        nh, nw = max(1, int(h * k)), max(1, int(w * k))
        yi = np.minimum((np.arange(nh) / k).astype(int), h - 1)
        xi = np.minimum((np.arange(nw) / k).astype(int), w - 1)
        return img[yi][:, xi]

    def register(A, B, ks):
        """Bestes k und Lage (sy, sx), so dass resize(B, k) dort in A liegt (Kreuzkorrelation per FFT)."""
        fa = A - A.mean()
        FA = np.fft.rfft2(fa)
        na = np.linalg.norm(fa)
        best = (-1e9, 1.0, 0, 0)
        for k in ks:
            b = resize(B, k)
            if b.shape[0] > A.shape[0] or b.shape[1] > A.shape[1]:
                continue
            pad = np.zeros_like(A)
            pad[:b.shape[0], :b.shape[1]] = b - b.mean()
            cc = np.fft.irfft2(FA * np.conj(np.fft.rfft2(pad)), s=A.shape)
            sy, sx = np.unravel_index(int(np.argmax(cc)), cc.shape)
            v = cc[sy, sx] / (np.linalg.norm(pad) * na + 1e-9)
            if sy > A.shape[0] // 2:   # Kreisfaltung: grosse Verschiebung = negative
                sy -= A.shape[0]
            if sx > A.shape[1] // 2:
                sx -= A.shape[1]
            if v > best[0]:
                best = (float(v), float(k), int(sy), int(sx))
        return best

    GA, GB = grad(VOR), grad(ren)
    rrows = np.nonzero(REN[:, :, 3].max(axis=1) > 0.5)[0]
    k0 = (bot - top + 1) / max(1, rrows[-1] - rrows[0] + 1)
    c1 = register(GA[::2, ::2], GB[::2, ::2], k0 * np.arange(0.9, 1.101, 0.01))
    KG, OY, OX = c1[1], 2 * c1[2], 2 * c1[3]
    print(f'Vorlage {vw}x{vh}: Ganzfigur r={c1[0]:.2f} k={KG:.3f} Lage {OX},{OY}')

    def r2v(rx, ry):      # Renderpixel -> Vorlagepixel (ganze Figur)
        return OX + rx * KG, OY + ry * KG

    def m2r(x, z):
        return RX / 2 + x * PPU, RY / 2 - (z - H / 2) * PPU

    # Kopf genauer: Ausschnitt um das Gesicht im Render gegen einen groesseren in der Vorlage.
    FP = cfg.get('face_px')
    hx, hy = (np.mean([FP['L'][0], FP['R'][0]]), np.mean([FP['L'][1], FP['R'][1]])) if FP else r2v(*m2r(0, EZ))
    de_px = math.hypot(FP['L'][0] - FP['R'][0], FP['L'][1] - FP['R'][1]) if FP else 0.035 * H * PPU * KG
    rcx, rcy = (hx - OX) / KG, (hy - OY) / KG
    rb = int(1.6 * de_px / KG)
    ry0, ry1, rx0, rx1 = int(rcy - rb), int(rcy + rb), int(rcx - rb), int(rcx + rb)
    ab = int(2.3 * de_px)
    ay0, ay1, ax0, ax1 = max(0, int(hy - ab)), min(vh, int(hy + ab)), max(0, int(hx - ab)), min(vw, int(hx + ab))
    c2 = register(GA[ay0:ay1, ax0:ax1], GB[ry0:ry1, rx0:rx1], KG * np.arange(0.95, 1.051, 0.005))
    if c2[0] > 0.1:
        KH, SY, SX = c2[1], c2[2], c2[3]
    else:   # Kopfabgleich unsicher: ganze Figur nehmen
        KH, SY, SX = KG, r2v(rx0, ry0)[1] - ay0, r2v(rx0, ry0)[0] - ax0
    print(f'Kopf: r={c2[0]:.2f} k={KH:.3f}')

    def to_img(x, z):
        rx, ry = m2r(x, z)
        return ax0 + SX + (rx - rx0) * KH, ay0 + SY + (ry - ry0) * KH

    def to_model(px, py):
        rx = rx0 + (px - ax0 - SX) / KH
        ry = ry0 + (py - ay0 - SY) / KH
        return (rx - RX / 2) / PPU, H / 2 + (RY / 2 - ry) / PPU

    # Gesichtsflaeche aus den Augen (Vorlage, von Hand gemessen) oder aus dem Kopfgelenk.
    if FP:
        Lx, Lz = to_model(*FP['L'])
        Rx, Rz = to_model(*FP['R'])
        Mx, Mz = to_model(*FP['M'])
        DE = math.hypot(Lx - Rx, Lz - Rz)
        EYEZ = (Lz + Rz) / 2
        FCX = (Lx + Rx) / 2
        EZ = EYEZ - 0.05 * DE
        HW = 1.0 * DE * float(cfg.get('face_w', 1.0))
        HH = 1.05 * DE * float(cfg.get('face_h', 1.0))
        ew, eh = float(cfg.get('eye_w', 0.25)), float(cfg.get('eye_h', 0.22))
        feats = {'L': (Lx, Lz, ew * DE, eh * DE), 'R': (Rx, Rz, ew * DE, eh * DE), 'M': (Mx, Mz, 0.12 * DE, 0.05 * DE)}
    else:
        DE = 0.6 * HW
        EYEZ = hd.z + 0.47 * FH
        feats = {'L': (0.42 * HW, EYEZ, 0.26 * HW, 0.12 * FH), 'R': (-0.42 * HW, EYEZ, 0.26 * HW, 0.12 * FH),
                 'M': (0, hd.z + 0.17 * FH, 0.12 * HW, 0.03 * FH)}
    SIDE = max(2 * HW * 1.15, 2 * HH * 1.1)
    FX0, FZ1 = FCX - SIDE / 2, EZ + SIDE / 2
    print('Gesicht: Augenabstand', round(DE / H, 4), 'Merkmale', {k: tuple(round(x / H, 3) for x in v) for k, v in feats.items()})
    build_front(V)

    # Ebene der Gesichtsfelder
    jj, ii = np.meshgrid(np.arange(TILE), np.arange(TILE))
    PX = FX0 + (jj + 0.5) / TILE * SIDE
    PZ = FZ1 - (ii + 0.5) / TILE * SIDE
    ipx, ipy = to_img(PX, PZ)
    P0 = sample(VOR, ipx, ipy)

    # Alte Textur an derselben Stelle (fuer den weichen Rand): UV der naechsten Gesichtsecken mischen.
    fr = [i for i, v in enumerate(body.data.vertices) if v.co.y < hd.y and v.normal.y < -0.1 and face_r(v.co.x, v.co.z) < 1.15]
    kd2 = KDTree(len(fr))
    for n_, i in enumerate(fr):
        kd2.insert((V[i].x, V[i].z, 0), n_)
    kd2.balance()
    TR = np.zeros((TILE, TILE, 3), np.float32)
    NY = np.zeros((TILE, TILE), np.float32)
    for a in range(0, TILE, 2):        # jede zweite Zeile/Spalte, danach auffuellen (schneller)
        for b in range(0, TILE, 2):
            acc_c = np.zeros(3); acc_n = 0; tw = 0
            for co, n_, d in kd2.find_n((PX[a, b], PZ[a, b], 0), 4):
                i = fr[n_]
                w = 1 / max(d, 1e-4)
                u_, v_ = VUV[i] or (0, 0)
                acc_c += w * tex_at(TEXM, u_, v_)
                acc_n += w * body.data.vertices[i].normal.y
                tw += w
            TR[a:a + 2, b:b + 2] = acc_c / tw
            NY[a:a + 2, b:b + 2] = acc_n / tw
    R = face_r(PX, PZ)
    # Innen immer die Vorlage (die TRELLIS-Normalen um Nase und Wangen sind unruhig), aussen weich
    # in die alte Textur, wo die Flaeche zur Seite kippt.
    ALPHA = np.maximum((1 - smoothstep(0.86, 1.0, R)) * smoothstep(0.05, 0.35, -NY),
                       1 - smoothstep(0.7, 0.9, R))[..., None]

    def plane_px(x, z):
        return int(np.clip((z - FZ1) / -SIDE * TILE, 0, TILE - 1)), int(np.clip((x - FX0) / SIDE * TILE, 0, TILE - 1))

    skin = np.median(np.array([P0[plane_px(FCX + sx * 0.5 * DE, EYEZ - 0.42 * DE)] for sx in (-1, 1)]
                              + [P0[plane_px(FCX, EYEZ - 0.62 * DE)]]), axis=0)

    def ell(cx, cz, rx, rz):
        return np.sqrt(((PX - cx) / max(rx, 1e-6)) ** 2 + ((PZ - cz) / max(rz, 1e-6)) ** 2)

    def paint(img, m, col):
        m = m[..., None]
        return img * (1 - m) + np.array(col, np.float32) * m

    def arc(img, cx, cz, rx, rz, bend, col, thick, flick=0.0):
        """Bogen von links nach rechts: bend > 0 Mitte hoeher (^), < 0 Mitte tiefer (u).
        Die Linie wird zu den Enden duenner; flick zieht das aeussere Ende als Wimper nach oben."""
        t = np.clip((PX - cx) / rx, -1, 1)
        zc = cz + bend * rz * (1 - t * t)
        if flick:
            outer = np.clip(t * np.sign(flick), 0, 1)
            zc = zc + abs(flick) * rz * smoothstep(0.55, 1.0, outer) * 0.9
        th = thick * (1 - 0.55 * t * t)
        d = np.abs(PZ - zc) / th
        inside = 1 - smoothstep(0.96, 1.04, np.abs(PX - cx) / rx)
        return paint(img, inside * (1 - smoothstep(0.55, 1.0, d)), col)

    eye_reg = [ell(*feats[s_]) for s_ in 'LR']
    # Wimpernfarbe: die dunkelsten Pixel um die Augen (Linie oben), nicht die Iris.
    _ep = P0[(eye_reg[0] < 1.1) | (eye_reg[1] < 1.1)]
    _lum = _ep.mean(axis=1)
    dark = _ep[_lum <= np.percentile(_lum, 1.5)].mean(axis=0) * 0.85

    def lid_skin(cx, cz, rx, rz):
        """Hautton fuer das geschlossene Lid: Hautpixel im Ring um das Auge (ohne Haar, Wimpern,
        Wangenroete), davon die hellere Haelfte."""
        e = ell(cx, cz, rx, rz)
        pix = P0[(e > 1.25) & (e < 2.0)]
        r, g, b = pix[:, 0], pix[:, 1], pix[:, 2]
        ok = (r > 0.8) & (g > 0.62) & (r >= g) & (g >= b - 0.02) & (r - b > 0.05)
        if ok.sum() < 30:
            return skin
        pix = pix[ok]
        lum = pix.mean(axis=1)
        return np.median(pix[lum >= np.median(lum)], axis=0)

    def closed(img, bend):
        for s_, out_sign in (('L', 1), ('R', -1)):
            cx, cz, rx, rz = feats[s_]
            img = paint(img, 1 - smoothstep(0.8, 1.1, ell(cx, cz + 0.15 * rz, rx * 1.2, rz * 1.35)), lid_skin(cx, cz, rx, rz))
            z0 = cz - (0.3 if bend < 0 else 0.05) * rz
            img = arc(img, cx, z0, rx * 1.02, rz, bend, dark, 0.085 * rz + 0.0016 * H,
                      flick=(0.35 * out_sign if bend < 0 else 0.0))
        return img

    def mouth_open(img, wide):
        cx, cz, rx, rz = feats['M']
        mx = max(min(rx, 0.16 * HW), 0.08 * HW) * (1.25 if wide else 0.85)
        mz = mx * (0.75 if wide else 0.62)
        cz2 = cz - (0.2 * mz if wide else 0.1 * mz)
        e = ell(cx, cz2, mx, mz)
        if wide:  # oben gerade (D-Form)
            e = np.where(PZ > cz2, np.abs(PX - cx) / mx + np.maximum(0, (PZ - cz2) / (0.25 * mz)), e)
        img = paint(img, 1 - smoothstep(0.85, 1.0, e), (0.33, 0.07, 0.11))
        img = paint(img, (1 - smoothstep(0.8, 1.0, ell(cx, cz2 - 0.45 * mz, mx * 0.6, mz * 0.45))) * (e < 1), (0.86, 0.42, 0.46))
        return img

    tiles = [P0, closed(P0, -0.35), mouth_open(P0, False), mouth_open(closed(P0, 0.6), True)]
    for k, T in enumerate(tiles):
        mix = T * ALPHA + TR * (1 - ALPHA)
        atlas[TEX:, k * TILE:(k + 1) * TILE, :3] = mix
    print('Gesichtsfelder geschrieben')
    # Haarstraehnen vor dem Gesicht behalten ihre Haarfarbe: sie liegen weiter vorn als die Haut,
    # das projizierte Augenbild verrutschte auf ihnen schon bei leichtem Blickwinkel.
    if HAIRMASK is not None and hc is not None:
        HAIR_NOFACE = (np.linalg.norm(VCOL - hc, axis=1) < 0.12) & (np.linalg.norm(VCOL - skin, axis=1) > 0.15)
        KD_ALL = KDTree(len(V))
        for i, co in enumerate(V):
            KD_ALL.insert(co, i)
        KD_ALL.balance()
        print('Haar vor dem Gesicht ausgenommen:', int(HAIR_NOFACE.sum()), 'Ecken mit Haarfarbe')
else:
    FACE_ON = False
    print('Gesicht: keine Vorlage, alte Textur')

_h = TEX + TILE
tex = bpy.data.images.new(f'{bid}_tex', TEX, _h, alpha=True)
tex.pixels.foreach_set(np.ascontiguousarray(atlas[::-1]).ravel())
tex.filepath_raw = f'{outdir}/{bid}.png'
tex.file_format = 'PNG'
tex.save()
VSCALE = TEX / _h   # Hauptflaeche: v (oben = 0) in 0..VSCALE


def mc(v):  # Blender -> Minecraft
    return (v.x, v.z, -v.y)


_FWD = Vector((0, -1, 0.12)).normalized()


def shade_normal(co, n):
    """Anime-Gesicht: Normalen vorn am Kopf weich zur Blickrichtung ziehen. Das ausgeduennte Netz
    zeigt sonst jede Flaeche als Kante im Licht; zum Rand hin gleitet es auf die echte Normale."""
    if not FACE_ON or co.y > hd.y + 0.04 * H:
        return n
    a = float(1 - smoothstep(0.6, 1.1, face_r(co.x, co.z)))
    if a <= 0:
        return n
    ix, iz = front_cell(co.x, co.z) if FRONT is not None else (None, None)
    front = ix is not None and co.y <= FRONT[iz, ix] + 0.025 * H
    if not front and co.y > hd.y:
        return n
    if n.y > 0.3:
        if not front:
            return n
        n = -n   # von vorn sichtbar, aber falsch herum gewickelt (TRELLIS): umdrehen
    m = n.lerp(_FWD, 0.85 * a)
    return m.normalized() if m.length > 1e-6 else n


def collect(obj, wfun):
    """Ecken nach (Ecke, UV) aufteilen, Vierecke sammeln (Dreiecke mit doppelter letzter Ecke)."""
    me = obj.data
    uvl = me.uv_layers.active.data
    key = {}
    P, N, UV, BI, BW, Q = [], [], [], [], [], []
    nface = 0
    eye_stat = [0, 0]
    eye_ny = []
    for poly in me.polygons:
        ids = []
        face = is_face_poly(poly.center, poly.normal)
        # Augen bleiben immer Gesicht (eine Iris kann Haarfarbe haben)
        in_eye = face and any(((poly.center.x - feats[s_][0]) / feats[s_][2]) ** 2
                              + ((poly.center.z - feats[s_][1]) / feats[s_][3]) ** 2 < 2.2 for s_ in 'LR')
        if face and not in_eye and HAIR_NOFACE is not None:
            hair = sum(bool(HAIR_NOFACE[KD_ALL.find(obj.matrix_world @ me.vertices[vi].co)[1]]) for vi in poly.vertices)
            face = hair * 2 < len(poly.vertices)
        nface += face
        if FACE_ON and poly.center.y < hd.y and any(((poly.center.x - feats[s_][0]) / feats[s_][2]) ** 2
                                                    + ((poly.center.z - feats[s_][1]) / feats[s_][3]) ** 2 < 1 for s_ in 'LR'):
            eye_stat[bool(face)] += 1
            if not face:
                eye_ny.append(round(poly.normal.y, 2))
        for li in poly.loop_indices:
            vi = me.loops[li].vertex_index
            if face:  # Gesichtsfeld 0: Ebene von vorn
                co = me.vertices[vi].co
                # Ins Feld klemmen: der Client verschiebt nur Ecken mit u < 0.25 und v > 0.8001
                # (sonst spannt eine Flaeche beim Ausdruckswechsel ueber zwei Felder).
                u = min(max((co.x - FX0) / SIDE, 0.002), 0.998) * 0.25
                v = (TEX + min(max((FZ1 - co.z) / SIDE, 0.002), 0.998) * TILE) / (TEX + TILE)
            else:
                u, w = uvl[li].uv
                v = (1 - w) * VSCALE
            kk = (vi, round(u, 5), round(v, 5))
            j = key.get(kk)
            if j is None:
                j = len(P)
                key[kk] = j
                P.append(mc(me.vertices[vi].co))
                N.append(mc(shade_normal(me.vertices[vi].co, me.vertices[vi].normal)))
                UV.append((u, v))
                q = wfun(vi)
                BI.append([b for b, _ in q])
                BW.append([x for _, x in q])
            ids.append(j)
        if len(ids) == 3:
            ids.append(ids[2])
        if len(ids) == 4:
            Q.append(ids)
        else:  # selten: Vieleck in Faecher zerlegen
            for t in range(1, len(ids) - 1):
                Q.append([ids[0], ids[t], ids[t + 1], ids[t + 1]])
    print('  Gesichtsflaechen:', nface, '| an den Augen: Gesicht', eye_stat[1], 'alt', eye_stat[0],
          'Normalen y der alten:', sorted(eye_ny)[:12])
    return P, N, UV, BI, BW, Q


PACKED = [pack(ws) for ws in W]
near = collect(body, lambda vi: PACKED[vi])

# Mittlere und ferne Stufe: Kopien mit Gruppen ausduennen.
levels = [near]
for target in LODS:
    lo = body.copy()
    lo.data = body.data.copy()
    bpy.context.scene.collection.objects.link(lo)
    decimate(lo, target)
    gi = {g.index: names.index(g.name) for g in lo.vertex_groups}

    def lo_w(vi, lo=lo, gi=gi):
        ws = {gi[g.group]: g.weight for g in lo.data.vertices[vi].groups if g.weight > 0.003}
        return pack(ws) if ws else [(0, 255), (0, 0), (0, 0), (0, 0)]

    levels.append(collect(lo, lo_w))
    bpy.data.objects.remove(lo, do_unlink=True)

with open(f'{outdir}/{bid}.fsm', 'wb') as f:
    f.write(struct.pack('<iifii', 0x324D5346, 2, HEIGHT, NB, len(levels)))
    for name, a, b, par, typ in BONES:
        f.write(struct.pack('<ii', par, typ))
        f.write(struct.pack('<3f', *mc(a)))
        f.write(struct.pack('<3f', *mc(b)))
    for P, N, UV, BI, BW, Q in levels:
        f.write(struct.pack('<ii', len(P), len(Q)))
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
        f.write(struct.pack(f'<{len(Q) * 4}i', *[x for q in Q for x in q]))
print(f'{bid}: Stufen ' + ', '.join(f'{len(l[0])} Ecken / {len(l[5])} Vierecke' for l in levels) + f', Knochen {NB}')

# ── Bilder ──────────────────────────────────────────────────────────
sc = bpy.context.scene
sc.render.engine = 'BLENDER_WORKBENCH'
sc.display.shading.light = 'STUDIO'
sc.display.shading.color_type = 'TEXTURE'
sc.display.shading.show_cavity = False
sc.render.resolution_x, sc.render.resolution_y = 1500, 900
sc.render.film_transparent = True
rig.hide_render = True
mod = body.modifiers.new('rig', 'ARMATURE')
mod.object = rig
cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
sc.collection.objects.link(cam)
cam.data.type = 'ORTHO'
cam.data.ortho_scale = H * 1.75
sc.camera = cam
cam.location = (0, -10, H / 2)
cam.rotation_euler = (math.radians(90), 0, 0)


def baked():
    """Verformtes Netz als eigenes Objekt (Kopien weit weg vom Skelett wuerden sonst falsch verformt)."""
    dg = bpy.context.evaluated_depsgraph_get()
    me = bpy.data.meshes.new_from_object(body.evaluated_get(dg), depsgraph=dg)
    o = bpy.data.objects.new('gebacken', me)
    sc.collection.objects.link(o)
    return o


def shot(path, yaws, color='TEXTURE'):
    base = baked()
    body.hide_render = True
    objs = [base]
    for i in range(1, len(yaws)):
        o = base.copy(); o.data = base.data; sc.collection.objects.link(o)
        objs.append(o)
    for i, (o, yaw) in enumerate(zip(objs, yaws)):
        o.rotation_mode = 'XYZ'
        o.rotation_euler = (0, 0, math.radians(yaw))
        o.location = ((i - (len(yaws) - 1) / 2) * H * 0.55, 0, 0)
    sc.display.shading.color_type = color
    sc.render.filepath = path
    bpy.ops.render.render(write_still=True)
    for o in objs:
        bpy.data.objects.remove(o, do_unlink=True)
    body.hide_render = False


rig.location = (0, 0, 0)
shot(f'{outdir}/{bid}_vorschau.png', (0, 90, 180))

# Probehaltung: Arme runter, Schritt, Ellbogen, Kopf, Federn ausgelenkt (prueft die Gewichte).
pb = rig.pose.bones
for b in pb:
    b.rotation_mode = 'XYZ'


def rot(n, x=0, y=0, z=0):
    if n in pb:
        pb[n].rotation_euler = Euler((math.radians(x), math.radians(y), math.radians(z)), 'XYZ')


# Knochenachsen in Blender: y entlang des Knochens; x/z quer. Grob genuegt fuer das Bild.
rot('arm.L', 0, 0, -45); rot('arm.R', 0, 0, 45)
rot('fore.L', 50, 0, 0); rot('fore.R', 30, 0, 0)
rot('leg.L', 35, 0, 0); rot('leg.R', -25, 0, 0); rot('shin.R', -40, 0, 0)
rot('head', 0, 0, 20); rot('spine', 8, 0, 0)
for n, _, _, _, typ in BONES:
    if typ in (1, 3):
        rot(n, 12, 0, 0)  # etwa so weit wie im Spiel beim Rennen
    if typ == 2:
        rot(n, -15, 0, 0)
bpy.context.view_layer.update()
# Pruefung: Kanten, die sich in der Probehaltung stark dehnen, und die Knochen ihrer Ecken.
_b = baked()
_rest = body.data.vertices
_pv = _b.data.vertices
_stretch = {}
_bad = 0
for e in body.data.edges:
    a, c = e.vertices
    l0 = (_rest[a].co - _rest[c].co).length
    l1 = (_pv[a].co - _pv[c].co).length
    if l0 > 1e-6 and l1 / l0 > 3 and l1 > 0.03 * H:
        _bad += 1
        ka = max(W[a], key=W[a].get) if W[a] else -1
        kc = max(W[c], key=W[c].get) if W[c] else -1
        key = tuple(sorted((names[ka] if ka >= 0 else '?', names[kc] if kc >= 0 else '?')))
        _stretch[key] = _stretch.get(key, 0) + 1
print('Gedehnte Kanten:', _bad, sorted(_stretch.items(), key=lambda t: -t[1])[:8])
bpy.data.objects.remove(_b, do_unlink=True)
shot(f'{outdir}/{bid}_pose.png', (0, 90, 180))
for b in pb:
    b.rotation_euler = (0, 0, 0)

# Gewichtsbild: jede Ecke in der Farbe ihres staerksten Knochens.
import colorsys
ca = body.data.color_attributes.new('knochen', 'BYTE_COLOR', 'POINT')
for i, q in enumerate(PACKED):
    b = q[0][0]
    r, g, bl = colorsys.hsv_to_rgb((b * 0.381966) % 1, 0.75, 1.0)
    ca.data[i].color = (r, g, bl, 1)
body.data.color_attributes.active_color = ca
shot(f'{outdir}/{bid}_gewichte.png', (0, 90, 180), 'VERTEX')

# Gelenkbild: rote Kugeln an Gelenken, gruen fuer Federketten.
body.modifiers.clear()
red = bpy.data.materials.new('rot'); red.diffuse_color = (1, 0, 0, 1)
grn = bpy.data.materials.new('gruen'); grn.diffuse_color = (0, 1, 0.3, 1)
body.location = (-H * 0.3, 0, 0)
side = body.copy(); sc.collection.objects.link(side)
side.location = (H * 0.3, 0, 0); side.rotation_euler = (0, 0, math.radians(90))
for name, a, b, par, typ in BONES:
    for p in (a, b):
        for base, yaw in ((body, 0), (side, 90)):
            q = Matrix.Rotation(math.radians(yaw), 4, 'Z') @ p
            bpy.ops.mesh.primitive_uv_sphere_add(radius=0.01 * H, location=(base.location.x + q.x, q.y - 1.0, q.z))
            bpy.context.active_object.data.materials.append(red if typ == 0 else grn)
sc.display.shading.color_type = 'MATERIAL'
sc.render.filepath = f'{outdir}/{bid}_gelenke.png'
bpy.ops.render.render(write_still=True)
