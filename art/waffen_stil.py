"""Formensprache je Reich: Klingen, Parierstangen, Knaeufe, Koepfe, Boegen, Schilde.

Jede Methode liefert eine Form im eigenen Bauraum. `a` ist der Aufwand (1 schlicht bis 6 Prunk),
`v` ein Zufallsgenerator aus der Id.
"""
import math

import numpy as np

from waffen_kern import Form, prof_flach, prof_klinge
from waffen_material import *  # noqa: F401,F403
from waffen_material import M, Mat, metall, matt


def stationen(*st):
    """Umriss aus Stationen (y, x links, x rechts)."""
    r = [(x1, y) for y, x0, x1 in st]
    l = [(x0, y) for y, x0, x1 in reversed(st)]
    p = []
    for q in r + l:
        if not p or abs(p[-1][0] - q[0]) + abs(p[-1][1] - q[1]) > 0.02:
            p.append(q)
    if abs(p[0][0] - p[-1][0]) + abs(p[0][1] - p[-1][1]) < 0.02:
        p.pop()
    return p


def geschwungen(mitte, breite, y0, y1, n=8, spitze=True):
    """Umriss um eine Mittellinie mitte(y) mit halber Breite breite(t)."""
    st = []
    for i in range(n + 1):
        t = i / n
        y = y0 + (y1 - y0) * t
        b = breite(t)
        st.append((y, mitte(y) - b, mitte(y) + b))
    if spitze:
        y, a, b = st[-1]
        st[-1] = (y, (a + b) / 2, (a + b) / 2)
    return stationen(*st)


def kreis(x, y, r, n=12, von=0, bis=360, rx=1.0):
    voll = abs(bis - von) >= 359.9
    m = n if voll else n + 1
    return [(x + r * rx * math.cos(math.radians(von + (bis - von) * i / n)), y + r * math.sin(math.radians(von + (bis - von) * i / n))) for i in range(m)]


def punkte_bogen(x, y, r, von, bis, n, z=0.0):
    return [(x + r * math.cos(math.radians(von + (bis - von) * i / n)), y + r * math.sin(math.radians(von + (bis - von) * i / n)), z) for i in range(n + 1)]


def bezier(p0, p1, p2, n):
    p0, p1, p2 = (np.array(p, dtype=float) for p in (p0, p1, p2))
    return [tuple((1 - t) ** 2 * p0 + 2 * t * (1 - t) * p1 + t * t * p2) for t in (i / n for i in range(n + 1))]


def spiegeln(p):
    return [(-x, y) for x, y in p]


# ================================================================ Grundstil

class Stil:
    name = ""
    klinge_m = M["stahl"]
    kern_m = M["dunkelstahl"]
    metall_m = M["eisen"]
    akzent = M["stahl"]
    griff_m = M["leder"]
    schaft_m = M["holz"]
    juwel = M["rubin"]
    glut = M["g_sonne"]
    riss = M["r_plasma"]
    rune = M["z_sonne"]
    flamme = M["f_sonne"]
    sehne = M["seide"]
    stoff = M["stoff_rot"]

    # ---- Klinge: Fuss bei y = 0, Spitze bei y = L
    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -b, b), (L * 0.55, -b * 0.92, b * 0.92), (L * 0.84, -b * 0.78, b * 0.78), (L, 0, 0))
        f.platte(p, 1.0, self.klinge_m, rand=b * 0.55, profil=prof_klinge(b * 0.55, kehle=b * 0.24, kehle_bis=L * 0.7), kern=self.klinge_m)
        f.kasten(-b * 0.6, -0.6, -0.65, b * 0.6, 1.1, 0.65, self.metall_m)
        if a >= 3:
            f.auflage(-0.5, 2, 0.5, L * 0.6, 1.14, self.akzent)
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -b * 0.35, b * 0.35), (L * 0.28, -b, b), (L * 0.6, -b * 0.6, b * 0.6), (L, 0, 0))
        f.platte(p, 0.9, self.klinge_m, rand=b * 0.55, profil=prof_klinge(b * 0.6, grat=0.3))
        f.kasten(-0.65, -0.4, -0.65, 0.65, L * 0.45, 0.65, self.metall_m)
        return f

    def parier(self, B, a, v):
        f = Form()
        f.kasten(-1.4, -0.75, -1.1, 1.4, 0.75, 1.1, self.metall_m)
        for s in (-1, 1):
            f.balken((s * 1.0, 0, 0), (s * B * 0.5, 0.5, 0), 1.1, 1.2, self.metall_m)
            f.quader(s * B * 0.5, 0.6, 0, 1.5, 1.6, 1.5, self.akzent, rz=45)
        if a >= 2:
            f.stein(0, 0, 0, 0.9, self.juwel, fassung=self.akzent) if a >= 3 else f.quader(0, 0, 0, 1.2, 1.2, 2.5, self.akzent, rz=45)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-1.6, 0.2, 2.0, self.metall_m)
        f.quader(0, -0.75, 0, 1.2, 1.2, 2.3, self.akzent, rz=45)
        if a >= 3:
            f.quader(0, -0.75, 0, 0.9, 0.9, 2.6, self.juwel, rz=45)
        return f

    def griff(self, y0, y1, a=1, b=1.5):
        f = Form()
        f.achtkant(y0, y1, b, self.griff_m)
        f.kasten(-b * 0.6, y1 - 0.5, -b * 0.6, b * 0.6, y1 + 0.2, b * 0.6, self.metall_m)
        f.kasten(-b * 0.6, y0 - 0.2, -b * 0.6, b * 0.6, y0 + 0.5, b * 0.6, self.metall_m)
        return f

    # ---- Schaft fuer Stangenwaffen
    def schaft(self, y0, y1, a, v, b=1.2, griff=(-3, 3)):
        f = Form()
        g0, g1 = griff
        f.kasten(-b / 2, y0, -b / 2, b / 2, g0 + 0.1, b / 2, self.schaft_m)
        f.kasten(-b / 2, g1 - 0.1, -b / 2, b / 2, y1, b / 2, self.schaft_m)
        f.achtkant(g0, g1, b * 1.2, self.griff_m)
        for y in (g0, g1):
            f.kasten(-b * 0.72, y - 0.3, -b * 0.72, b * 0.72, y + 0.3, b * 0.72, self.metall_m)
        return f

    def schuh(self, a, v):
        """Unteres Schaftende, oben bei y = 0."""
        f = Form()
        f.kasten(-0.75, -1.2, -0.75, 0.75, 0.2, 0.75, self.metall_m)
        f.dorn((0, -1.0, 0), (0, -2.8, 0), 1.1, 1.1, self.metall_m, n=2)
        return f

    def axtblatt(self, H, W, a, v):
        """Axtblatt nach +X, Mitte bei y = 0, Schaftachse bei x = 0."""
        f = Form()
        p = [(-0.4, -H * 0.16), (W * 0.35, -H * 0.2), (W * 0.8, -H * 0.5), (W, -H * 0.3), (W * 1.06, 0), (W, H * 0.34), (W * 0.82, H * 0.5), (W * 0.35, H * 0.2), (-0.4, H * 0.16)]
        f.platte(p, 1.1, self.klinge_m, rand=1.3, profil=prof_klinge(1.2, schneide=0.1), kern=self.kern_m)
        f.kasten(-1.0, -H * 0.2, -0.85, 1.0, H * 0.2, 0.85, self.metall_m)
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.dorn((-0.8, 0, 0), (-3.4, -0.4, 0), 1.6, 1.2, self.metall_m, n=3)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B / 2, -H / 2, -T / 2, B / 2, H / 2, T / 2, self.kern_m)
        for s in (-1, 1):
            f.kasten(s * B * 0.5 - 0.9, -H / 2 - 0.35, -T / 2 - 0.35, s * B * 0.5 + 0.5, H / 2 + 0.35, T / 2 + 0.35, self.metall_m)
        f.kasten(-0.9, -H / 2 - 0.5, -T / 2 - 0.5, 0.9, H / 2 + 0.6, T / 2 + 0.5, self.akzent)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.kugel(0, 2.6, 0, 1.6, self.glut)
        for s in (-1, 1):
            f.zug(bezier((s * 0.6, -0.6, 0), (s * 3.4, 1.6, 0), (s * 1.6, 5.2, 0), 4), lambda t: 1.1 - 0.5 * t, 0.9, self.metall_m)
        f.kasten(-0.9, -1.2, -0.9, 0.9, 0.2, 0.9, self.akzent)
        return f

    # ---- Bogen: Griff bei x = 0, Wurfarme nach +X gebogen, Sehne bei +X. zug = Auszug
    def wurfarm(self, H, a, v, biege):
        """Oberer Wurfarm ab (0, 2, 0)."""
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 1.5 - 0.7 * t, lambda t: 1.35 - 0.5 * t, self.schaft_m, ueber=0.2)
        e = pts[-1]
        f.quader(e[0], e[1], 0, 1.0, 0.8, 1.1, self.akzent, rz=20)
        return f

    def armlinie(self, H, biege, n=5):
        return [(x, y, 0) for x, y in bezier((0, 2.0), (-1.2 + biege * 0.2, H * 0.36), (2.6 + biege * 0.55, H * 0.5 - biege * 0.42), n)]

    def bogengriff(self, a, v):
        f = Form()
        f.achtkant(-2.2, 2.2, 1.7, self.griff_m)
        for s in (-1, 1):
            f.kasten(-0.95, s * 2.3 - 0.4, -0.95, 0.95, s * 2.3 + 0.4, 0.95, self.metall_m)
        return f

    def pfeil(self):
        f = Form()
        f.kasten(-9, -0.25, -0.25, 3.5, 0.25, 0.25, M["holz_bleich"])
        f.quader(-9.4, 0, 0, 1.5, 1.5, 0.6, self.klinge_m, rz=45)
        f.quader(3.0, 0, 0, 1.8, 1.4, 0.16, self.stoff)
        f.quader(3.0, 0, 0, 1.8, 0.14, 1.4, self.stoff)
        return f

    # ---- Schild: Mitte bei (0, 0), Flaeche nach +Z bei z = 1..2, Griff nach -Z
    def schildform(self, a, v):
        return [(-6, 9), (0, 10.2), (6, 9), (6, -2), (4.4, -7), (0, -10.5), (-4.4, -7), (-6, -2)]

    def schild(self, a, v):
        f = Form()
        p = self.schildform(a, v)
        f.platte(p, 1.2, self.kern_m, rand=1.3, schneide=1.35, z=1.5, profil=prof_flach(1.2, 0.2), randmat=self.metall_m)
        f.quader(0, 0.5, 2.2, 3.2, 3.2, 1.4, self.akzent)
        f.quader(0, 0.5, 2.4, 2.2, 2.2, 2.2, self.juwel if a >= 3 else self.metall_m, rz=45)
        return f

    def schildgriff(self):
        f = Form()
        f.kasten(-1, -3, -5, 1, 3, -3.9, self.griff_m)
        f.kasten(-0.9, 2.0, -4.2, 0.9, 3.0, 1.2, self.metall_m)
        f.kasten(-0.9, -3.0, -4.2, 0.9, -2.0, 1.2, self.metall_m)
        return f

    def schmuck(self, f, y0, y1, a, v):
        """Zusaetzlicher Schmuck entlang einer Klinge oder eines Schafts."""
        return f
