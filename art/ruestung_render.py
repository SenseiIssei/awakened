# -*- coding: utf-8 -*-
"""Kleiner Software-Renderer: Modelle im Inventar, am Kopf und die Spielerpuppe in Ruestung."""
import json
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from ruestung_modell import rot_matrix

_cache = {}


def lade(p):
    if p not in _cache:
        _cache[p] = np.asarray(Image.open(p).convert("RGBA")).astype(float) / 255
    return _cache[p]


def leeren():
    _cache.clear()


class Quad:
    __slots__ = ("p", "uv", "tex", "licht", "kull")

    def __init__(self, p, uv, tex, licht=0, kull=True):
        self.p, self.uv, self.tex, self.licht, self.kull = p, uv, tex, licht, kull


ECK = {
    "down": [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)],
    "up": [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)],
    "north": [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)],
    "south": [(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)],
    "west": [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)],
    "east": [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)],
}


def modell_quads(wurzel, datei):
    """Liest das fertige Modell von der Platte. Koordinaten in Modelleinheiten, Mitte bei 8."""
    doc = json.load(open(os.path.join(wurzel, "models", "gear", datei + ".json"), encoding="utf8"))
    tex = {}
    for k, v in doc["textures"].items():
        a = lade(os.path.join(wurzel, "textures", v.split(":")[1] + ".png"))
        if a.shape[0] > a.shape[1]:
            a = a[:a.shape[1]]
        tex["#" + k] = a
    out = []
    for e in doc["elements"]:
        v, b = np.array(e["from"], float), np.array(e["to"], float)
        R, um = None, None
        if "rotation" in e:
            r = e["rotation"]
            um = np.array(r["origin"], float)
            w = {"x": 0, "y": 0, "z": 0}
            if "axis" in r:
                w[r["axis"]] = r["angle"]
            else:
                w.update({k: r[k] for k in "xyz"})
            R = rot_matrix(w["x"], w["y"], w["z"])
        for ri, f in e["faces"].items():
            p = np.array([[b[i] if c[i] else v[i] for i in range(3)] for c in ECK[ri]])
            if R is not None:
                p = (p - um) @ R.T + um
            u0, v0, u1, v1 = f["uv"]
            uv = np.array([(u0, v0), (u0, v1), (u1, v1), (u1, v0)]) / 16.0
            out.append(Quad(p - 8, uv, tex[f["texture"]], e.get("light_emission", 0)))
    return out, doc


LICHT = [np.array((-0.45, 0.80, 0.55)), np.array((0.55, 0.35, 0.65))]
LICHT = [l / np.linalg.norm(l) for l in LICHT]


def zeichne(quads, w, h, hintergrund=None):
    """Quads in Bildkoordinaten (x rechts, y oben, z zum Betrachter; Mitte = Bildmitte)."""
    col = np.zeros((h, w, 4))
    if hintergrund is not None:
        col[...] = hintergrund
    zb = np.full((h, w), -1e9)
    for q in quads:
        p = q.p
        n = np.cross(p[1] - p[0], p[3] - p[0])
        L = np.linalg.norm(n)
        if L < 1e-9:
            continue
        n = n / L
        if q.kull and n[2] <= 1e-6:
            continue
        if n[2] < 0:
            n = -n
        sx = p[:, 0] + w / 2
        sy = h / 2 - p[:, 1]
        x0, x1 = max(0, int(math.floor(sx.min()))), min(w, int(math.ceil(sx.max())) + 1)
        y0, y1 = max(0, int(math.floor(sy.min()))), min(h, int(math.ceil(sy.max())) + 1)
        if x0 >= x1 or y0 >= y1:
            continue
        ax, ay = sx[3] - sx[0], sy[3] - sy[0]
        bx, by = sx[1] - sx[0], sy[1] - sy[0]
        det = ax * by - bx * ay
        if abs(det) < 1e-9:
            continue
        X, Y = np.meshgrid(np.arange(x0, x1) + 0.5 - sx[0], np.arange(y0, y1) + 0.5 - sy[0])
        s = (X * by - bx * Y) / det
        t = (ax * Y - X * ay) / det
        ok = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1)
        if not ok.any():
            continue
        z = p[0][2] + s * (p[3][2] - p[0][2]) + t * (p[1][2] - p[0][2])
        ok &= z >= zb[y0:y1, x0:x1] - 1e-6
        u = q.uv[0][0] + s * (q.uv[3][0] - q.uv[0][0])
        v = q.uv[0][1] + t * (q.uv[1][1] - q.uv[0][1])
        th, tw = q.tex.shape[:2]
        c = q.tex[np.clip((v * th).astype(int), 0, th - 1), np.clip((u * tw).astype(int), 0, tw - 1)]
        ok &= c[..., 3] > 0.1
        if not ok.any():
            continue
        lum = min(1.0, 0.42 + 0.62 * sum(max(0.0, float(n @ l)) for l in LICHT))
        if q.licht:
            lum = 1.0
        zb[y0:y1, x0:x1][ok] = z[ok]
        ziel = col[y0:y1, x0:x1]
        ziel[ok, :3] = c[ok, :3] * lum
        ziel[ok, 3] = 1.0
    return col


def dreh(quads, rx, ry, rz=0, masstab=1.0, versatz=(0, 0, 0)):
    R = rot_matrix(rx, 0, 0) @ rot_matrix(0, ry, 0) @ rot_matrix(0, 0, rz)
    S = np.diag(masstab) if np.ndim(masstab) else np.eye(3) * masstab
    M = R @ S
    v = np.array(versatz)
    return [Quad(q.p @ M.T + v, q.uv, q.tex, q.licht, q.kull) for q in quads]


def wende_anzeige(quads, a):
    return dreh(quads, *a.get("rotation", [0, 0, 0]), masstab=a.get("scale", [1, 1, 1]), versatz=a.get("translation", [0, 0, 0]))


def bild(col):
    return Image.fromarray(np.clip(np.rint(col * 255), 0, 255).astype(np.uint8), "RGBA")


def inventar(wurzel, datei, px=96, ss=1):
    qs, doc = modell_quads(wurzel, datei)
    f = px * ss / 16.0
    qs = wende_anzeige(qs, doc["display"]["gui"])
    qs = [Quad(q.p * f, q.uv, q.tex, q.licht, q.kull) for q in qs]
    im = bild(zeichne(qs, px * ss, px * ss))
    return im.resize((px, px), Image.BOX) if ss > 1 else im


# ---------------------------------------------------------------- Puppe

def kasten_quads(tex, tu, tv, x, y, z, w, h, d, gr=0.0, spiegeln=False, pose=(0, 0, 0), rot=(0, 0, 0), tw=64.0, th=32.0):
    """Wie ModelPart.Cube (y nach unten), danach in Weltkoordinaten (x rechts der Figur, y oben)."""
    x0, y0, z0 = x - gr, y - gr, z - gr
    x1, y1, z1 = x + w + gr, y + h + gr, z + d + gr
    if spiegeln:
        x0, x1 = x1, x0
    v7, v0 = (x0, y0, z0), (x1, y0, z0)
    v1, v2 = (x1, y1, z0), (x0, y1, z0)
    v3, v4 = (x0, y0, z1), (x1, y0, z1)
    v5, v6 = (x1, y1, z1), (x0, y1, z1)
    f4, f5, f6, f7, f8, f9 = tu, tu + d, tu + d + w, tu + d + w + w, tu + d + w + d, tu + d + w + d + w
    f10, f11, f12 = tv, tv + d, tv + d + h
    polys = [((v4, v3, v7, v0), f5, f10, f6, f11), ((v1, v2, v6, v5), f6, f11, f7, f10),
             ((v7, v3, v6, v2), f4, f11, f5, f12), ((v0, v7, v2, v1), f5, f11, f6, f12),
             ((v4, v0, v1, v5), f6, f11, f8, f12), ((v3, v4, v5, v6), f8, f11, f9, f12)]
    R = rot_matrix(*rot)
    out = []
    for vs, u1, va, u2, vb in polys:
        # Reihenfolge: (u2,v1) (u1,v1) (u1,v2) (u2,v2)
        p = np.array([vs[1], vs[2], vs[3], vs[0]], float)
        uv = np.array([(u1, va), (u1, vb), (u2, vb), (u2, va)]) / np.array((tw, th))
        p = p @ R.T + np.array(pose)
        p = p * np.array((-1, -1, 1))
        out.append(Quad(p, uv, tex, 0, False))
    return out


def _haut():
    """Schlichte Puppe in 64x32, einfarbig mit etwas Gesicht."""
    a = np.zeros((32, 64, 4))
    a[..., 3] = 1
    a[:, :, :3] = (0.62, 0.47, 0.38)
    a[0:8, 8:16, :3] = (0.25, 0.17, 0.12)
    a[8:11, 0:32, :3] = (0.25, 0.17, 0.12)
    a[8:16, 24:32, :3] = (0.25, 0.17, 0.12)
    a[8:13, 0:4, :3] = (0.25, 0.17, 0.12)
    a[8:13, 20:24, :3] = (0.25, 0.17, 0.12)
    a[8:16, 8:16, :3] = (0.70, 0.53, 0.43)
    a[8:10, 8:16, :3] = (0.25, 0.17, 0.12)
    a[12, 9:11, :3] = (0.95, 0.95, 0.95)
    a[12, 13:15, :3] = (0.95, 0.95, 0.95)
    a[12, 10, :3] = (0.2, 0.3, 0.6)
    a[12, 13, :3] = (0.2, 0.3, 0.6)
    a[14, 11:13, :3] = (0.5, 0.33, 0.28)
    a[16:32, 16:40, :3] = (0.36, 0.40, 0.46)
    a[16:32, 40:56, :3] = (0.62, 0.47, 0.38)
    a[16:32, 0:16, :3] = (0.24, 0.26, 0.34)
    return a


HAUT = _haut()
ARM = 6.0


def puppe(eq=None, eql=None, brust=True, beine=True, schuhe=True, schuh_tex=None, brust_tex=None, schritt=0.0):
    q = []
    ra, la = (schritt, 0, ARM), (-schritt, 0, -ARM)
    rl, ll = (-schritt, 0, 0), (schritt, 0, 0)
    H = HAUT
    q += kasten_quads(H, 0, 0, -4, -8, -4, 8, 8, 8)
    q += kasten_quads(H, 16, 16, -4, 0, -2, 8, 12, 4)
    q += kasten_quads(H, 40, 16, -3, -2, -2, 4, 12, 4, pose=(-5, 2, 0), rot=ra)
    q += kasten_quads(H, 40, 16, -1, -2, -2, 4, 12, 4, spiegeln=True, pose=(5, 2, 0), rot=la)
    q += kasten_quads(H, 0, 16, -2, 0, -2, 4, 12, 4, pose=(-1.9, 12, 0), rot=rl)
    q += kasten_quads(H, 0, 16, -2, 0, -2, 4, 12, 4, spiegeln=True, pose=(1.9, 12, 0), rot=ll)
    if eql is not None and beine:
        q += kasten_quads(eql, 16, 16, -4, 0, -2, 8, 12, 4, gr=0.5)
        q += kasten_quads(eql, 0, 16, -2, 0, -2, 4, 12, 4, gr=0.4, pose=(-1.9, 12, 0), rot=rl)
        q += kasten_quads(eql, 0, 16, -2, 0, -2, 4, 12, 4, gr=0.4, spiegeln=True, pose=(1.9, 12, 0), rot=ll)
    st = schuh_tex if schuh_tex is not None else eq
    if st is not None and schuhe:
        q += kasten_quads(st, 0, 16, -2, 0, -2, 4, 12, 4, gr=0.9, pose=(-1.9, 12, 0), rot=rl)
        q += kasten_quads(st, 0, 16, -2, 0, -2, 4, 12, 4, gr=0.9, spiegeln=True, pose=(1.9, 12, 0), rot=ll)
    bt = brust_tex if brust_tex is not None else eq
    if bt is not None and brust:
        q += kasten_quads(bt, 16, 16, -4, 0, -2, 8, 12, 4, gr=1.0)
        q += kasten_quads(bt, 40, 16, -3, -2, -2, 4, 12, 4, gr=1.0, pose=(-5, 2, 0), rot=ra)
        q += kasten_quads(bt, 40, 16, -1, -2, -2, 4, 12, 4, gr=1.0, spiegeln=True, pose=(5, 2, 0), rot=la)
    return q


def helm_quads(wurzel, datei):
    """Genau wie CustomHeadLayer: Kopfmitte bei y=-4, Faktor 0.625, Anzeige head."""
    qs, doc = modell_quads(wurzel, datei)
    qs = wende_anzeige(qs, doc["display"].get("head", {}))
    # Modellachsen sind hier schon Weltachsen der Puppe (x rechts der Figur, y oben, vorn -z)
    return [Quad(q.p * 0.625 + np.array((0, 4.0, 0)), q.uv, q.tex, q.licht, q.kull) for q in qs]


def szene(quads, w, h, rx, ry, masstab, mitte=(0, -8, 0), ss=2):
    qs = [Quad(q.p - np.array(mitte), q.uv, q.tex, q.licht, q.kull) for q in quads]
    qs = dreh(qs, rx, ry, 0, masstab * ss)
    im = bild(zeichne(qs, w * ss, h * ss))
    return im.resize((w, h), Image.BOX)


def schrift(g=13):
    for n in ("segoeui.ttf", "arial.ttf"):
        try:
            return ImageFont.truetype(n, g)
        except OSError:
            pass
    return ImageFont.load_default()


def unterlage(w, h, oben=(58, 62, 72), unten=(30, 32, 38)):
    t = np.linspace(0, 1, h)[:, None, None]
    a = np.array(oben) * (1 - t) + np.array(unten) * t
    a = np.broadcast_to(a, (h, w, 3)).astype(np.uint8)
    return Image.fromarray(a.copy(), "RGB").convert("RGBA")
