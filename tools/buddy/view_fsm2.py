# Blender: FSM2-Datei (Stufe 0) mit Textur laden und von vorn rendern, ohne Minecraft.
# blender -b --factory-startup -P view_fsm2.py -- <fsm> <png> <out.png> [face 0..3] [zoom_z]
import bpy, sys, struct, math

a = sys.argv[sys.argv.index('--') + 1:]
fsm, png, out = a[0], a[1], a[2]
face = int(a[3]) if len(a) > 3 else 0
zoom = float(a[4]) if len(a) > 4 else 0.0
d = open(fsm, 'rb').read()
o = 0


def rd(fmt):
    global o
    v = struct.unpack_from(fmt, d, o)
    o += struct.calcsize(fmt)
    return v


magic, ver, height, nb, nl = rd('<iifii')
o += nb * (8 + 24)
nv, nq = rd('<ii')
pos = rd(f'<{nv * 3}f')
o += nv * 12
uv = rd(f'<{nv * 2}f')
o += nv * 8
quads = rd(f'<{nq * 4}i')
verts = [(pos[i * 3], -pos[i * 3 + 2], pos[i * 3 + 1]) for i in range(nv)]   # MC -> Blender
faces = []
for t in range(nq):
    q = quads[t * 4:t * 4 + 4]
    faces.append(q[:3] if q[2] == q[3] else q)
bpy.ops.wm.read_factory_settings(use_empty=True)
me = bpy.data.meshes.new('m')
me.from_pydata(verts, [], faces)
me.update()
ul = me.uv_layers.new()
for p in me.polygons:
    for li in p.loop_indices:
        vi = me.loops[li].vertex_index
        u, v = uv[vi * 2], uv[vi * 2 + 1]
        if face and u < 0.25 and v > 0.8001:
            u += face * 0.25
        ul.data[li].uv = (u, 1 - v)
ob = bpy.data.objects.new('m', me)
sc = bpy.context.scene
sc.collection.objects.link(ob)
mat = bpy.data.materials.new('t')
mat.use_nodes = True
img = bpy.data.images.load(png)
tn = mat.node_tree.nodes.new('ShaderNodeTexImage')
tn.image = img
tn.interpolation = 'Closest'
bs = mat.node_tree.nodes['Principled BSDF']
mat.node_tree.links.new(tn.outputs['Color'], bs.inputs['Base Color'])
me.materials.append(mat)
sc.render.engine = 'BLENDER_WORKBENCH'
sc.display.shading.light = 'FLAT'
sc.display.shading.color_type = 'TEXTURE'
sc.render.resolution_x = sc.render.resolution_y = 800
cam = bpy.data.objects.new('c', bpy.data.cameras.new('c'))
sc.collection.objects.link(cam)
cam.data.type = 'ORTHO'
cam.data.ortho_scale = height * (0.22 if zoom else 1.05)
cam.location = (0, -10, zoom * height if zoom else height / 2)
cam.rotation_euler = (math.radians(90), 0, 0)
sc.camera = cam
sc.render.filepath = out
bpy.ops.render.render(write_still=True)
