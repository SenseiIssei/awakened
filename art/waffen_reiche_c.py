"""Formensprache der Reiche, Teil 3: Himmelswerft, Pilzgruft, Dornenglashaus, Kettengefaengnis, Sturmkarawane, Spiegelarchiv, Maskenzirkus, Walkadaver."""
from waffen_stil import *  # noqa: F401,F403
from waffen_stil import Stil, stationen, geschwungen, kreis, punkte_bogen, bezier, spiegeln
from waffen_kern import Form, prof_flach, prof_klinge
import math


# ================================================================ Himmelswerft

class Werft(Stil):
    name = "WERFT"
    klinge_m, kern_m, metall_m, akzent = M["stahl"], M["holz"], M["kupfer"], M["messing"]
    griff_m, schaft_m, juwel = M["leder"], M["holz"], M["g_blitz"]
    glut, hell, riss, rune, flamme, stoff = M["g_blitz"], M["g_blitz_hell"], M["r_plasma"], M["z_plasma"], M["f_plasma"], M["segel"]

    def segel(self, p, t=0.3, z=0.0):
        return Form().platte(p, t, M["segel"], rand=0.6, schneide=0.8, z=z, profil=prof_flach(0.6, 0.16))

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        # Kielklinge: Rumpf aus Planken, Schneide aus Stahl, Segel am Ruecken
        mitte = lambda y: 0.9 * math.sin(y / L * 2.6)
        p = geschwungen(mitte, lambda t: b * (1 - 0.35 * t), 0, L, 7)
        f.platte(p, 0.8, M["stahl"], rand=b * 0.5, profil=prof_klinge(b * 0.5))
        q = [(mitte(L * t) + dx * b * (1 - 0.35 * t), L * t) for t, dx in ((0.02, 0.5), (0.3, 0.46), (0.6, 0.3), (0.78, 0.0), (0.6, -0.5), (0.3, -0.62), (0.02, -0.6))]
        f.platte(q, 1.2, M["holz"].mit(farbe=[randfarbe(KUPFER, 0.5, 0.05)]), rand=0.7, profil=prof_flach(0.6, 0.16))
        f.add(self.segel([(-b * 0.9, L * 0.2), (-b * 1.0 + 0.9, L * 0.62), (-b * 1.9, L * 0.46), (-b * 2.1, L * 0.26)]))
        f.balken((-b * 0.7, L * 0.16, 0), (-b * 0.72, L * 0.66, 0), 0.5, 0.6, M["kupfer"])
        for i in range(3):
            y = L * (0.14 + 0.2 * i)
            f.quader(mitte(y) - 0.1, y, 0, 0.75, 0.75, 1.6, M["messing"], rz=45)
        pts = [(mitte(L * t) + (0.35 if i % 2 else -0.35), L * t, 0) for i, t in enumerate((0.08, 0.2, 0.3, 0.42, 0.52, 0.64))]
        f.zug(pts, 0.36, 1.36, self.hell, ueber=0.1)
        f.kasten(-b * 0.75, -0.6, -0.85, b * 0.75, 0.9, 0.85, M["kupfer"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.26, -b * 0.8, b * 0.8), (L * 0.4, -b * 0.5, b * 0.5), (L, 0, 0))
        f.platte(p, 0.9, M["stahl"], rand=b * 0.5, profil=prof_klinge(b * 0.5))
        f.add(self.segel([(0.6, -1.2), (b * 1.5, -0.2), (b * 1.2, 2.6), (0.5, 3.0)]))
        f.zug([(0.2, 0.4, 0), (-0.3, L * 0.2, 0), (0.3, L * 0.4, 0), (-0.1, L * 0.62, 0)], 0.36, 1.1, self.hell)
        f.kasten(-0.85, -1.6, -0.85, 0.85, 0.4, 0.85, M["kupfer"])
        return f

    def steuerrad(self, r, t, a=3):
        f = Form()
        f.ring(0, 0, 0, r * 0.72, r * 0.2, t, M["holz"], n=8)
        for i in range(4):
            f.quader(0, 0, 0, r * 2.1, r * 0.16, t * (0.7 - 0.05 * i), M["holz_dunkel"], rz=45 * i)
        f.quader(0, 0, 0, r * 0.5, r * 0.5, t * 1.4, M["messing"])
        f.quader(0, 0, 0, r * 0.5, r * 0.5, t * 1.34, M["messing"], rz=45)
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.balken((s * 0.8, 0, 0), (s * B * 0.42, 0.4, 0), 1.2, 1.3, M["holz"])
            f.zug([(s * B * 0.4, 0.4, 0), (s * B * 0.52, 0.8, 0), (s * B * 0.54, 2.0, 0)], lambda t: 1.2 - 0.4 * t, 1.1, M["kupfer"])
            f.kasten(s * B * 0.24 - 0.3, -0.5, -0.8, s * B * 0.24 + 0.3, 0.9, 0.8, M["kupfer"])
        f.add(self.steuerrad(2.0, 1.9), (0, 0, 0))
        f.quader(0, 0, 0, 0.6, 0.6, 3.0, self.hell, rz=45)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.7, 0.2, 1.8, M["kupfer"])
        f.achtkant(-2.4, -0.6, 1.5, self.glut)
        f.achtkant(-3.0, -2.3, 1.9, M["kupfer"])
        for i in range(2):
            f.quader(0, -1.5, 0, 1.9, 1.9, 0.3, M["messing"], ry=90 * i)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.2), (W * 0.5, -H * 0.24), (W * 0.9, -H * 0.5), (W * 1.08, -H * 0.2), (W * 1.04, H * 0.2), (W * 0.8, H * 0.5), (W * 0.4, H * 0.22), (-0.3, H * 0.2)]
        f.platte(p, 0.9, M["stahl"], rand=1.3, profil=prof_klinge(1.2))
        q = [(-0.2, -H * 0.18), (W * 0.48, -H * 0.2), (W * 0.76, -H * 0.22), (W * 0.8, 0.0), (W * 0.7, H * 0.24), (W * 0.4, H * 0.18), (-0.2, H * 0.17)]
        f.platte(q, 1.3, M["holz"].mit(farbe=[randfarbe(KUPFER, 0.5, 0.05)]), rand=0.8, profil=prof_flach(0.7, 0.16))
        f.add(self.steuerrad(1.6, 1.8), (W * 0.46, 0, 0))
        f.kasten(-1.0, -H * 0.2, -0.9, 1.0, H * 0.22, 0.9, M["kupfer"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.add(self.segel([(-0.6, -H * 0.2), (-4.4, 0.4), (-3.2, H * 0.26), (-0.6, H * 0.24)]))
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.add(Form().achtkant(-B * 0.5, B * 0.5, H, M["holz"]), (0, 0, 0), (0, 0, 90))
        for x in (-0.36, 0, 0.36):
            f.add(Form().achtkant(-0.5, 0.5, H * 1.08, M["kupfer"]), (x * B, 0, 0), (0, 0, 90))
        for s in (-1, 1):
            f.add(self.steuerrad(H * 0.4, 1.0), (s * B * 0.52, 0, 0), (0, 90, 0))
        f.zug([(-B * 0.3, 0.4, 0), (-B * 0.1, -0.5, 0), (B * 0.06, 0.6, 0), (B * 0.3, -0.4, 0)], 0.5, T * 1.06, self.hell)
        f.achtkant(H * 0.4, H * 0.5 + 2.4, 0.8, M["kupfer"])
        f.quader(0, H * 0.5 + 2.8, 0, 1.0, 1.0, 1.0, self.hell, 35, 0, 45)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.kasten(-0.5, 0, -0.5, 0.5, 8.6, 0.5, M["holz"])
        f.kasten(-3.4, 1.4, -0.3, 3.4, 1.9, 0.3, M["holz_dunkel"])
        f.kasten(-2.4, 6.6, -0.3, 2.4, 7.1, 0.3, M["holz_dunkel"])
        f.add(self.segel([(-3.2, 2.0), (3.2, 2.0), (2.8, 4.4), (2.3, 6.6), (-2.3, 6.6), (-2.8, 4.4)], 0.4, 0.7))
        f.quader(0, 4.2, 1.0, 1.4, 1.4, 0.4, self.hell, rz=45)
        f.quader(0, 8.9, 0, 1.1, 1.1, 1.1, self.hell, 35, 0, 45)
        for s in (-1, 1):
            f.quader(s * 3.0, 0.2, 0, 1.8, 0.9, 1.4, M["wolke"])
            f.quader(s * 2.2, 0.6, 0.3, 1.4, 1.0, 1.1, M["wolke"])
        f.achtkant(-1.6, 0.4, 1.9, M["kupfer"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 5)
        f.zug(pts, lambda t: 1.9 - 0.9 * t, lambda t: 1.4 - 0.5 * t, M["holz"])
        for i in (1, 2, 3, 4):
            f.quader(pts[i][0], pts[i][1], 0, 1.8 - 0.22 * i, 0.6, 1.7 - 0.2 * i, M["kupfer"], rz=10 * i - 20)
        f.add(self.segel([(pts[1][0] - 0.6, pts[1][1]), (pts[3][0] - 0.4, pts[3][1]), (pts[2][0] - 3.0, pts[2][1] + 0.6)], 0.25))
        f.quader(pts[-1][0], pts[-1][1], 0, 1.1, 1.1, 1.1, self.hell, rz=45)
        return f

    def schildform(self, a, v):
        return [(-6, 8), (-3, 10), (3, 10), (6, 8), (6.8, 0), (5, -6), (0, -11), (-5, -6), (-6.8, 0)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.1, M["holz"].mit(farbe=[streifen(HOLZ_DUNKEL, 3.0, 0.12, 0)]), rand=1.3, schneide=1.4, z=1.5, profil=prof_flach(1.0, 0.18), randmat=M["kupfer"])
        f.add(self.steuerrad(4.6, 1.2), (0, 0.8, 2.3))
        f.quader(0, 0.8, 2.8, 1.3, 1.3, 1.2, self.hell, rz=45)
        for x, y in ((-4.8, 7.4), (4.8, 7.4), (0, -8.6)):
            f.quader(x, y, 2.2, 1.2, 1.2, 0.8, M["messing"], rz=45)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(2 + (a - 5)):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.15 + 0.3 * i)
            f.quader(s * (B * 0.7 + 1.2), y, 0.4 * s, 2.2, 0.8, 1.0, M["wolke"])
            f.quader(s * (B * 0.7 + 1.0), y + 0.4, 0.4 * s, 1.2, 1.0, 0.8, M["wolke"])
            f.zug([(s * (B * 0.7 + 1.1), y - 0.4, 0.4 * s), (s * (B * 0.7 + 0.8), y - 1.3, 0.4 * s), (s * (B * 0.7 + 1.3), y - 2.0, 0.4 * s)], 0.3, 0.3, self.hell)
        return f


# ================================================================ Pilzgruft

class Pilz(Stil):
    name = "PILZ"
    klinge_m, kern_m, metall_m, akzent = M["pilzstiel"], M["myzel"], M["myzel"], M["pilzhut_glatt"]
    griff_m, schaft_m, juwel = M["leder_dunkel"], M["pilzstiel"], M["g_spore"]
    glut, hell, riss, rune, flamme, stoff = M["g_spore"], M["g_spore_hell"], M["r_spore"], M["z_geist"], M["f_spore"], M["stoff_lila"]

    def pilz(self, r, h, leuchtet=True):
        """Kleiner Pilz, Fuss bei 0, Hut nach +Y."""
        f = Form()
        f.achtkant(0, h, r * 0.62, M["pilzstiel"])
        f.quader(0, h + r * 0.08, 0, r * 1.5, r * 0.22, r * 1.5, self.glut if leuchtet else M["pilzstiel"])
        f.quader(0, h + r * 0.4, 0, r * 2.0, r * 0.5, r * 1.5, M["pilzhut"])
        f.quader(0, h + r * 0.4, 0, r * 1.5, r * 0.48, r * 2.0, M["pilzhut"])
        f.quader(0, h + r * 0.8, 0, r * 1.2, r * 0.5, r * 1.2, M["pilzhut"])
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        mitte = lambda y: -0.7 * math.sin(y / L * 3.0)
        p = geschwungen(mitte, lambda t: b * (1.05 - 0.4 * t), 0, L, 7)
        m = M["pilzstiel"].mit(farbe=[mischung(PILZHUT, L * 0.35, L * 0.95), randfarbe(SPORE, 0.45, 0.22)], muster=[rippen(1.1, 0.08)])
        f.platte(p, 1.0, m, rand=b * 0.5, profil=prof_klinge(b * 0.5, schneide=0.0))
        f.zug([(mitte(L * t), L * t, 0) for t in (0.06, 0.2, 0.34, 0.48, 0.62)], lambda t: 0.5 - 0.2 * t, 1.16, self.glut)
        for i, (t, s, r) in enumerate(((0.16, -1, 1.3), (0.34, 1, 1.1), (0.52, -1, 0.9), (0.28, -1, 0.7))):
            f.add(self.pilz(r, 0.7), (mitte(L * t) + s * b * 0.8, L * t, 0.1 * i), (0, 0, -s * 74))
        f.kasten(-b * 0.8, -0.6, -0.85, b * 0.8, 1.0, 0.85, M["myzel"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.3, -b * 0.8, b * 0.8), (L * 0.6, -b * 0.55, b * 0.55), (L, 0, 0))
        f.platte(p, 0.9, M["pilzstiel"].mit(farbe=[mischung(PILZHUT, L * 0.4, L), randfarbe(SPORE, 0.45, 0.2)]), rand=b * 0.5, profil=prof_klinge(b * 0.5, schneide=0.0))
        f.kasten(-0.2, L * 0.1, -0.56, 0.2, L * 0.7, 0.56, self.hell)
        f.add(self.pilz(1.1, 0.8), (0.5, 0, 0), (0, 0, -60))
        f.add(self.pilz(0.9, 0.8), (-0.5, -0.6, 0), (0, 0, 64))
        f.kasten(-0.85, -1.6, -0.85, 0.85, 0.3, 0.85, M["myzel"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.zug([(s * 0.8, 0, 0), (s * B * 0.22, -0.4, 0), (s * B * 0.36, 0.2, 0)], lambda t: 1.4 - 0.2 * t, 1.2, M["myzel"])
            f.add(self.pilz(1.5 if a >= 3 else 1.2, 1.0), (s * B * 0.36, -0.2, 0), (0, 0, -s * 24))
            if a >= 3:
                f.add(self.pilz(0.8, 0.6), (s * B * 0.2, 0.3, 0.5), (0, 0, -s * 10))
        f.kugel(0, 0, 0, 1.3, M["myzel"], False)
        f.quader(0, 0, 0, 1.1, 1.1, 3.0, self.glut, rz=45)
        return f

    def knauf(self, a, v):
        return Form().add(self.pilz(1.5, 1.0), (0, 0.2, 0), (0, 0, 180))

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.12), (W * 0.4, -H * 0.16), (W * 0.7, -H * 0.46), (W * 0.95, -H * 0.4), (W * 1.06, 0), (W * 0.95, H * 0.4), (W * 0.7, H * 0.46), (W * 0.4, H * 0.16), (-0.3, H * 0.12)]
        f.platte(p, 1.1, M["pilzhut_glatt"].mit(farbe=[randfarbe(SPORE, 0.45, 0.2), punkte("#fbeee0", 1.9, 0.28)]), rand=1.2, profil=prof_klinge(1.2, schneide=0.0))
        f.add(self.pilz(1.6, 1.4), (W * 0.2, H * 0.14, 0))
        f.add(self.pilz(1.0, 1.0), (W * 0.45, H * 0.2, 0.3), (0, 0, -14))
        f.kasten(-1.0, -H * 0.2, -0.95, 1.0, H * 0.2, 0.95, M["myzel"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.add(self.pilz(1.4, 1.2), (-0.4, 0.6, 0), (0, 0, 70))
        f.add(self.pilz(0.9, 1.0), (-0.4, -1.4, 0), (0, 0, 100))
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.26, -H * 0.56, -B * 0.26, B * 0.26, -H * 0.36, B * 0.26, self.glut)
        f.quader(0, -0.1, 0, B * 1.0, H * 0.56, B * 0.76, M["pilzhut"])
        f.quader(0, -0.1, 0, B * 0.76, H * 0.54, B * 1.0, M["pilzhut"])
        f.quader(0, H * 0.36, 0, B * 0.64, H * 0.4, B * 0.64, M["pilzhut"])
        f.quader(0, -H * 0.34, 0, B * 0.7, H * 0.1, B * 0.7, M["pilzstiel"])
        f.add(self.pilz(1.2, 1.0), (B * 0.36, H * 0.2, 1.4), (0, 0, -40))
        f.add(self.pilz(0.9, 0.9), (-B * 0.38, H * 0.2, -1.0), (0, 0, 46))
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.add(self.pilz(3.2, 2.6), (0, 0, 0))
        f.add(self.pilz(1.4, 1.8), (1.2, -0.6, 0.6), (0, 0, -42))
        f.add(self.pilz(1.1, 1.4), (-1.0, -0.8, 0.3), (0, 0, 48))
        for i in range(4):
            w = 1.57 * i + 0.6
            f.quader(2.2 * math.cos(w), 1.2, 2.2 * math.sin(w), 0.2, 1.8, 0.2, self.hell)
        f.kasten(-1.0, -1.6, -1.0, 1.0, 0.4, 1.0, M["myzel"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 5)
        f.zug(pts, lambda t: 1.7 - 0.8 * t, lambda t: 1.4 - 0.5 * t, M["pilzstiel"])
        f.add(self.pilz(1.2, 0.7), (pts[1][0] - 0.5, pts[1][1], 0), (0, 0, 70))
        f.add(self.pilz(0.9, 0.6), (pts[3][0] - 0.4, pts[3][1], 0), (0, 0, 50))
        f.add(self.pilz(0.8, 0.4), (pts[-1][0], pts[-1][1], 0), (0, 0, -20))
        f.quader(pts[2][0], pts[2][1], 0, 0.6, 1.0, 1.7, self.glut, rz=20)
        return f

    def schildform(self, a, v):
        return kreis(0, 0, 8.4, 12)

    def schild(self, a, v):
        f = Form()
        f.platte(kreis(0, 0, 8.6, 12), 1.0, M["pilzhut"], rand=1.7, schneide=0.9, z=1.3, profil=prof_flach(1.4, 0.16))
        f.platte(kreis(0, 0, 5.6, 10), 1.2, M["pilzhut"], rand=1.4, schneide=0.8, z=2.1, profil=prof_flach(1.0, 0.16))
        f.quader(0, 0, 2.8, 4.4, 4.4, 1.0, M["pilzhut"])
        for x, y, r in ((3.2, 5.6, 1.2), (-5.4, 3.6, 1.0), (5.8, -2.8, 0.9), (-3.0, -5.8, 1.2), (1.2, 1.0, 1.3), (-1.4, -1.0, 0.8)):
            f.quader(x, y, 2.4 if abs(x) + abs(y) > 4 else 3.3, r, r, 0.7, self.hell, rz=20 * x)
        f.add(self.pilz(1.4, 1.6), (6.0, -5.6, 1.6), (0, 0, -120))
        f.add(self.pilz(1.1, 1.4), (-6.4, -5.0, 1.6), (0, 0, 118))
        f.quader(0, 0, 0.6, 12, 12, 0.5, self.glut)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(5 + (a - 5) * 3):
            w = i * 2.4
            r = 0.3 + 0.35 * v.random()
            f.quader(math.cos(w) * (B * 0.9), y0 + (y1 - y0) * v.random(), math.sin(w) * 1.4, r, r, r, self.hell, 45, 0, 45)
        return f


# ================================================================ Dornenglashaus

class DornReich(Stil):
    name = "DORN"
    klinge_m, kern_m, metall_m, akzent = M["gruenglas"], M["gruenglas"], M["ranke"], M["rose"]
    griff_m, schaft_m, juwel = M["leder_rot"], M["dorn"], M["g_rose"]
    glut, hell, riss, rune, flamme, stoff = M["g_rose"], M["g_rose_hell"], M["r_gift"], M["z_gift"], M["f_rubin"], M["blatt"]

    def rose(self, r):
        """Rose mit Blick nach +Z und -Z."""
        f = Form()
        f.quader(0, 0, 0, r * 2.0, r * 2.0, r * 0.9, M["rose"])
        f.quader(0, 0, 0, r * 2.0, r * 2.0, r * 0.84, M["rose"], rz=45)
        f.quader(0, 0, 0, r * 1.35, r * 1.35, r * 1.3, M["rose"], rz=22)
        f.quader(0, 0, 0, r * 0.8, r * 0.8, r * 1.6, M["rose"].mit(basis=0.66), rz=50)
        f.quader(0, 0, 0, r * 0.35, r * 0.35, r * 1.75, self.hell, rz=20)
        return f

    def blatt(self, f, x, y, w, l=2.0, z=0.0):
        c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
        f.quader(x + c * l * 0.5, y + s * l * 0.5, z, l, l * 0.5, 0.24, M["blatt"], rz=w)
        f.quader(x + c * l * 0.5, y + s * l * 0.5, z, l * 0.55, l * 0.55, 0.2, M["blatt"], rz=w + 45)
        return f

    def ranke(self, f, pts, b=0.7, dornen=True, z=0.0):
        f.zug([(p[0], p[1], p[2] if len(p) > 2 else z) for p in pts], lambda t: b * (1 - 0.35 * t), lambda t: b * (1 - 0.35 * t), M["ranke"])
        if dornen:
            for i in range(1, len(pts) - 1):
                s = 1 if i % 2 else -1
                p = pts[i]
                f.dorn((p[0], p[1], p[2] if len(p) > 2 else z), (p[0] + s * 1.3, p[1] + 0.7, p[2] if len(p) > 2 else z), b * 0.8, b * 0.6, M["dorn"], n=2)
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        st = [(0, -b * 0.8, b * 0.8), (L * 0.2, -b * 1.05, b * 1.05), (L * 0.7, -b * 0.85, b * 0.85), (L, 0, 0)]
        m = M["gruenglas"].mit(farbe=[randfarbe(RANKE, 0.5, 0.1), saum(GRUENGLAS, 0.5, 0.5, 0.25)])
        f.platte(stationen(*st), 0.9, m, rand=b * 0.5, profil=prof_klinge(b * 0.5, schneide=0.0))
        f.kasten(-0.22, 0.5, -0.56, 0.22, L * 0.86, 0.56, M["ranke"])
        for t in (0.22, 0.44, 0.66):
            f.kasten(-b * 0.9, L * t - 0.2, -0.54, b * 0.9, L * t + 0.2, 0.54, M["ranke"])
        pts = [(b * 0.9 * math.sin(i * 1.5 + 0.4), L * (0.02 + 0.12 * i), 0.75 * math.cos(i * 1.5 + 0.4)) for i in range(7)]
        self.ranke(f, pts, 0.7)
        f.add(self.rose(0.95), (b * 0.75, L * 0.42, 0.1))
        self.blatt(f, b * 0.8, L * 0.34, -20, 1.8)
        self.blatt(f, -b * 0.7, L * 0.2, 160, 1.8)
        f.kasten(-b * 0.75, -0.6, -0.8, b * 0.75, 0.8, 0.8, M["dorn"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.3, -b, b), (L * 0.5, -b * 0.7, b * 0.7), (L, 0, 0))
        f.platte(p, 0.9, M["gruenglas"].mit(farbe=[randfarbe(RANKE, 0.5, 0.1)]), rand=b * 0.5, profil=prof_klinge(b * 0.5, schneide=0))
        f.kasten(-0.2, 0.2, -0.56, 0.2, L * 0.8, 0.56, M["ranke"])
        for s in (-1, 1):
            f.dorn((s * 0.4, -0.4, 0), (s * (b + 1.2), 1.8, 0), 1.0, 0.8, M["dorn"])
        f.add(self.rose(0.8), (0, 0.4, 0))
        f.kasten(-0.8, -1.6, -0.8, 0.8, 0.0, 0.8, M["dorn"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            self.ranke(f, [(s * 0.6, -0.2), (s * B * 0.2, 0.6), (s * B * 0.36, -0.3), (s * B * 0.48, 0.8), (s * B * 0.44, 2.2)], 1.1)
            self.blatt(f, s * B * 0.22, 0.6, 90 - s * 50, 2.0)
            if a >= 4:
                f.add(self.rose(0.7), (s * B * 0.46, 1.6, 0))
        f.add(self.rose(1.4), (0, 0, 0))
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.7, 0.2, 1.6, M["dorn"])
        f.add(self.rose(1.0), (0, -1.7, 0))
        for s in (-1, 1):
            self.blatt(f, s * 0.4, -0.8, -90 + s * 60, 1.5)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.14), (W * 0.4, -H * 0.2), (W * 0.75, -H * 0.52), (W, -H * 0.3), (W * 1.06, 0), (W, H * 0.3), (W * 0.75, H * 0.52), (W * 0.4, H * 0.2), (-0.3, H * 0.14)]
        f.platte(p, 1.0, M["gruenglas"].mit(farbe=[randfarbe(RANKE, 0.5, 0.1), saum(RANKE, 1.5, 0.4, 0.05)]), rand=1.2, profil=prof_klinge(1.2, schneide=0))
        for w in (-22, 0, 22):
            f.balken((W * 0.3, 0, 0), (W * 0.98 * math.cos(math.radians(w)), W * 0.98 * math.sin(math.radians(w)), 0), 0.35, 1.12, M["ranke"])
        f.add(self.rose(1.3), (W * 0.3, 0, 0))
        f.kasten(-0.95, -H * 0.2, -0.9, 0.95, H * 0.2, 0.9, M["dorn"])
        self.ranke(f, [(0.2, -H * 0.3), (W * 0.3, -H * 0.34), (W * 0.5, -H * 0.44)], 0.7)
        return f

    def ruecken(self, H, a, v):
        f = Form()
        for y in (-1.4, 0.2, 1.8):
            f.dorn((-0.5, y * 0.8, 0), (-3.4, y + 0.6, 0), 1.2, 0.9, M["dorn"])
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.42, -H * 0.42, -T * 0.42, B * 0.42, H * 0.42, T * 0.42, M["gruenglas"])
        for x in (-1, 1):
            f.kasten(x * B * 0.44 - 0.5, -H * 0.5, -T * 0.5, x * B * 0.44 + 0.5, H * 0.5, T * 0.5, M["dorn"])
            for y in (-1, 1):
                f.kasten(-B * 0.42, y * H * 0.44 - 0.4, x * T * 0.44 - 0.4, B * 0.42, y * H * 0.44 + 0.4, x * T * 0.44 + 0.4, M["ranke"])
            for y, z in ((0.25, 0.2), (-0.25, -0.2), (0.3, -0.25)):
                f.dorn((x * B * 0.46, y * H, z * T), (x * (B * 0.5 + 1.8), y * H * 1.1, z * T * 1.1), 1.2, 1.2, M["dorn"], n=2)
            f.add(self.rose(1.3), (0, 0, x * T * 0.46))
        self.ranke(f, [(-B * 0.4, H * 0.4, 0.5), (-B * 0.1, H * 0.56, 0), (B * 0.2, H * 0.48, -0.4), (B * 0.4, H * 0.62, 0)], 0.8)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.add(self.rose(1.8), (0, 4.2, 0))
        f.kasten(-0.35, 0, -0.35, 0.35, 3.6, 0.35, M["ranke"])
        for s in (-1, 1):
            f.zug([(s * 0.6, -0.4, 0), (s * 3.0, 1.2, 0), (s * 3.3, 4.4, 0), (s * 2.0, 6.9, 0), (0, 8.0, 0)], 0.6, 0.7, M["ranke"])
            f.dorn((s * 3.1, 2.8, 0), (s * 4.8, 3.8, 0), 0.9, 0.7, M["dorn"], n=2)
            self.blatt(f, s * 0.3, 1.6, 90 - s * 48, 2.0)
        f.zug([(0, -0.4, 0.6), (0, 1.2, 2.6), (0, 4.4, 2.9), (0, 6.9, 1.8)], 0.5, 0.5, M["ranke"])
        f.zug([(0, -0.4, -0.6), (0, 1.2, -2.6), (0, 4.4, -2.9), (0, 6.9, -1.8)], 0.5, 0.5, M["ranke"])
        f.quader(0, 8.4, 0, 1.0, 1.0, 1.0, self.hell, 35, 0, 45)
        f.kasten(-0.95, -1.6, -0.95, 0.95, 0.2, 0.95, M["dorn"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 6)
        f.zug(pts, lambda t: 1.5 - 0.7 * t, lambda t: 1.3 - 0.5 * t, M["dorn"])
        for i in (1, 3):
            f.dorn((pts[i][0] - 0.3, pts[i][1], 0), (pts[i][0] - 2.0, pts[i][1] + 1.2, 0), 0.9, 0.7, M["dorn"], n=2)
        f.add(self.rose(0.9), (pts[2][0] - 0.4, pts[2][1], 0))
        self.blatt(f, pts[3][0], pts[3][1], 30, 1.6)
        self.ranke(f, [(pts[0][0] + 0.8, pts[0][1], 0.3), (pts[1][0] - 0.7, pts[1][1], 0.5), (pts[2][0] + 0.7, pts[2][1], 0.3), (pts[3][0] - 0.4, pts[3][1], -0.4)], 0.5, False)
        return f

    def schildform(self, a, v):
        return [(-5.8, -10), (5.8, -10), (5.8, 4), (4.2, 8), (0, 11), (-4.2, 8), (-5.8, 4)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 0.9, M["gruenglas"], rand=1.2, schneide=1.6, z=1.4, profil=prof_flach(0.9, 0.18), randmat=M["dorn"])
        for x in (-2.0, 2.0):
            f.kasten(x - 0.25, -9.4, 1.6, x + 0.25, 8.6, 2.2, M["ranke"])
        for y in (-6, -2, 2, 6):
            f.kasten(-5.2, y - 0.25, 1.6, 5.2, y + 0.25, 2.16, M["ranke"])
        f.add(self.rose(2.0), (0, 2.0, 2.5))
        self.ranke(f, [(-5.0, -9.0, 2.4), (-2.6, -6.0, 2.7), (-3.6, -2.6, 2.6), (-1.6, 0.6, 2.7)], 0.9)
        self.ranke(f, [(5.0, -8.6, 2.4), (3.0, -5.0, 2.7), (3.8, -1.2, 2.6), (1.6, 1.6, 2.7)], 0.8)
        f.add(self.rose(1.0), (-4.2, -6.4, 2.4))
        f.add(self.rose(0.9), (4.2, -4.4, 2.4))
        self.blatt(f, -1.8, 2.8, 150, 2.2, 2.5)
        self.blatt(f, 1.8, 2.8, 30, 2.2, 2.5)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(4 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            f.quader(s * (B * 0.7 + 0.8 + v.random()), y0 + (y1 - y0) * v.random(), 1.6 * (v.random() - 0.5), 0.9, 0.7, 0.2, M["rose"] if i % 3 else self.hell, 60 * v.random(), 60 * v.random(), 90 * v.random())
        return f


# ================================================================ Kettengefaengnis

class Kette(Stil):
    name = "KETTE"
    klinge_m, kern_m, metall_m, akzent = M["kettenstahl"], M["kettenstahl"], M["kettenstahl"], M["eisen"]
    griff_m, schaft_m, juwel = M["leder_dunkel"], M["kettenstahl"], M["g_seele"]
    glut, hell, riss, rune, flamme, stoff = M["g_seele"], M["g_seele_hell"], M["r_seele"], M["z_seele"], M["f_seele"], M["stoff_lila"]

    def kette(self, f, p0, p1, n=4, b=0.9, durch=0.0):
        """Kettenglieder abwechselnd flach und hochkant, mit leichtem Durchhang."""
        for i in range(n):
            t0, t1 = i / n, (i + 1) / n
            q = []
            for t in (t0, t1):
                q.append(tuple(p0[k] + (p1[k] - p0[k]) * t - (durch * 4 * t * (1 - t) if k == 1 else 0) for k in range(3)))
            f.balken(q[0], q[1], b if i % 2 else b * 0.4, b * 0.4 if i % 2 else b, M["eisen"], ueber=0.18)
        return f

    def schloss(self, g=1.0):
        f = Form()
        f.quader(0, -0.6 * g, 0, 2.4 * g, 2.2 * g, 1.2 * g, M["messing"])
        f.quader(0, -0.6 * g, 0, 2.0 * g, 2.6 * g, 1.1 * g, M["messing"])
        for s in (-1, 1):
            f.quader(s * 0.75 * g, 0.9 * g, 0, 0.4 * g, 1.6 * g, 0.5 * g, M["eisen"])
        f.quader(0, 1.6 * g, 0, 1.7 * g, 0.4 * g, 0.48 * g, M["eisen"])
        f.quader(0, -0.5 * g, 0, 0.6 * g, 0.6 * g, 1.4 * g, self.hell, rz=45)
        f.quader(0, -1.0 * g, 0, 0.3 * g, 0.9 * g, 1.36 * g, self.hell)
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        # Richtschwert mit Gitterfenster, innen Seelenlicht
        m = M["kettenstahl"].mit(farbe=[randfarbe(STAHL, 0.5, 0.15)])
        o = [(-b, L * 0.64), (b, L * 0.64), (b, L * 0.86), (b * 0.72, L * 0.98), (b * 0.2, L), (-b * 0.2, L * 0.92), (-b * 0.6, L), (-b, L * 0.9)]
        f.platte(o, 1.0, m, rand=b * 0.5, profil=prof_klinge(b * 0.5))
        f.platte([(-b, 0), (-b * 0.4, 0.4), (-b * 0.42, L * 0.65), (-b, L * 0.66)], 1.0, m, rand=b * 0.3, profil=prof_klinge(0.6))
        f.platte([(b * 0.4, 0.4), (b, 0), (b, L * 0.66), (b * 0.42, L * 0.65)], 1.0, m, rand=b * 0.3, profil=prof_klinge(0.6))
        f.kasten(-b * 0.5, 0.2, -0.16, b * 0.5, L * 0.66, 0.16, self.glut)
        n = 4 if L > 16 else 3
        for i in range(n):
            y = L * (0.1 + 0.5 * i / (n - 1))
            f.kasten(-b * 0.6, y - 0.3, -0.62, b * 0.6, y + 0.3, 0.62, M["eisen"])
        f.kasten(-0.2, 0.2, -0.5, 0.2, L * 0.65, 0.5, M["eisen"])
        self.kette(f, (-b * 1.1, L * 0.02, 0.6), (b * 1.0, L * 0.34, 0.9), 5, 0.9, 0.4)
        self.kette(f, (b * 1.1, L * 0.02, -0.6), (-b * 1.0, L * 0.34, -0.9), 5, 0.9, 0.4)
        f.kasten(-b * 0.95, -0.7, -0.9, b * 0.95, 0.9, 0.9, M["kettenstahl"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        for s in (-1, 1):
            f.platte([(s * 0.3, 0.6), (s * b, L * 0.2), (s * b * 0.8, L * 0.5), (s * 0.05, L), (s * 0.35, L * 0.5)], 0.9, M["kettenstahl"].mit(farbe=[randfarbe(STAHL, 0.45, 0.15)]), rand=b * 0.35, profil=prof_klinge(0.6))
        f.kasten(-0.5, 0.4, -0.18, 0.5, L * 0.7, 0.18, self.glut)
        for y in (0.2, 0.4):
            f.kasten(-b * 0.6, L * y, -0.55, b * 0.6, L * y + 0.5, 0.55, M["eisen"])
        self.kette(f, (0.9, -0.6, 0.4), (2.2, -4.2, 0.2), 4, 0.8)
        f.kasten(-0.95, -1.6, -0.95, 0.95, 0.6, 0.95, M["kettenstahl"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.balken((s * 0.8, 0, 0), (s * B * 0.34, 0.1, 0), 1.4, 1.4, M["kettenstahl"])
            f.ring(s * B * 0.44, 0.1, 0, 1.2, 0.5, 1.1, M["eisen"], n=8)
            if a >= 3:
                self.kette(f, (s * B * 0.48, -1.0, 0), (s * B * 0.52, -5.0, 0), 4, 0.8)
        f.add(self.schloss(1.0), (0, 0.2, 0))
        return f

    def knauf(self, a, v):
        f = Form()
        f.kasten(-0.75, -0.8, -0.75, 0.75, 0.2, 0.75, M["kettenstahl"])
        self.kette(f, (0, -0.8, 0), (0, -2.6, 0), 2, 0.8)
        f.kugel(0, -3.8, 0, 1.2, M["kettenstahl"], a >= 3)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        m = M["kettenstahl"].mit(farbe=[randfarbe(STAHL, 0.5, 0.15)])
        p = [(W * 0.3, -H * 0.2), (W * 0.5, -H * 0.5), (W * 0.9, -H * 0.56), (W * 1.06, -H * 0.2), (W * 1.06, H * 0.2), (W * 0.9, H * 0.56), (W * 0.5, H * 0.5), (W * 0.3, H * 0.2), (W * 0.62, H * 0.2), (W * 0.62, -H * 0.2)]
        f.platte(p, 1.1, m, rand=1.2, profil=prof_klinge(1.0))
        f.kasten(W * 0.26, -H * 0.2, -0.16, W * 0.64, H * 0.2, 0.16, self.glut)
        for x in (0.14, 0.34, 0.5):
            f.kasten(W * x - 0.25, -H * 0.24, -0.6, W * x + 0.25, H * 0.24, 0.6, M["eisen"])
        for y in (-1, 1):
            f.kasten(0.2, y * H * 0.22 - 0.4, -0.64, W * 0.66, y * H * 0.22 + 0.4, 0.64, M["kettenstahl"])
        f.kasten(-1.0, -H * 0.26, -0.95, 1.0, H * 0.26, 0.95, M["kettenstahl"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.add(self.schloss(1.0), (-2.2, -1.4, 0))
        f.kasten(-2.8, 0.2, -0.4, -0.6, 0.8, 0.4, M["eisen"])
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        # Kaefig um eine Seelenkugel
        f.kugel(0, 0, 0, H * 0.34, self.glut)
        for y in (-1, 1):
            f.kasten(-B * 0.42, y * H * 0.5 - 0.6, -T * 0.5, B * 0.42, y * H * 0.5 + 0.6, T * 0.5, M["kettenstahl"])
        for x in (-1, -0.33, 0.33, 1):
            for z in (-1, 1):
                f.kasten(x * B * 0.36 - 0.35, -H * 0.46, z * T * 0.42 - 0.35, x * B * 0.36 + 0.35, H * 0.46, z * T * 0.42 + 0.35, M["eisen"])
        for x in (-1, 1):
            f.kasten(x * B * 0.46 - 0.9, -H * 0.36, -T * 0.36, x * B * 0.46 + 0.9, H * 0.36, T * 0.36, M["kettenstahl"])
            f.dorn((x * B * 0.5, 0, 0), (x * (B * 0.5 + 2.4), 0, 0), 2.0, 2.0, M["eisen"])
        f.add(self.schloss(1.0), (0, 0, T * 0.52))
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.achtkant(0.2, 1.2, 4.2, M["kettenstahl"])
        f.achtkant(6.4, 7.2, 4.2, M["kettenstahl"])
        f.achtkant(7.1, 8.2, 2.2, M["kettenstahl"])
        for i in range(6):
            w = math.radians(60 * i + 30)
            f.quader(1.8 * math.cos(w), 3.8, 1.8 * math.sin(w), 0.4, 5.4, 0.4, M["eisen"], ry=-60 * i)
        f.flamme(0, 1.1, 0, 2.8, 4.6, self.flamme)
        f.quader(0, 2.2, 0, 1.1, 1.1, 1.1, self.hell, 35, 0, 45)
        for s in (-1, 1):
            self.kette(f, (s * 2.0, 0.8, 0), (s * 2.6, -3.4, 0.2), 4, 0.8)
        f.quader(0, 8.8, 0, 1.2, 1.2, 0.5, M["eisen"], rz=45)
        f.kasten(-0.95, -1.4, -0.95, 0.95, 0.4, 0.95, M["kettenstahl"])
        return f

    def armlinie(self, H, biege, n=3):
        return [(0, 2.0, 0), (-1.3, H * 0.2, 0), (-0.2 + biege * 0.15, H * 0.37 - biege * 0.1, 0), (2.6 + biege * 0.55, H * 0.5 - biege * 0.42, 0)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 1.7 - 0.7 * t, lambda t: 1.4 - 0.4 * t, M["kettenstahl"])
        f.ring(pts[1][0], pts[1][1], 0, 1.1, 0.4, 1.5, M["eisen"], n=6)
        f.quader(pts[1][0], pts[1][1], 0, 1.0, 1.0, 1.7, self.hell, rz=45)
        self.kette(f, (pts[0][0] - 1.2, pts[0][1], 0), (pts[2][0] - 0.9, pts[2][1], 0), 5, 0.75)
        f.quader(pts[-1][0], pts[-1][1], 0, 1.3, 1.0, 1.4, M["eisen"], rz=-20)
        return f

    def schildform(self, a, v):
        return [(-6, -10), (6, -10), (6, 8), (4.6, 10.4), (-4.6, 10.4), (-6, 8)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.0, M["kettenstahl"].mit(muster=[nieten(3)]), rand=1.4, schneide=1.5, z=1.4, profil=prof_flach(1.0, 0.2), randmat=M["kettenstahl"])
        f.kasten(-3.8, 2.6, 1.2, 3.8, 8.2, 2.05, self.glut)
        for x in (-2.7, -0.9, 0.9, 2.7):
            f.kasten(x - 0.3, 2.2, 1.6, x + 0.3, 8.6, 2.6, M["eisen"])
        for y in (2.2, 8.4):
            f.kasten(-4.4, y - 0.5, 1.4, 4.4, y + 0.5, 2.5, M["kettenstahl"])
        for s in (-1, 1):
            self.kette(f, (s * 5.6, 1.4, 2.4), (0, -3.6, 2.8), 6, 1.1, 0.3)
            self.kette(f, (s * 5.6, -9.0, 2.4), (0, -3.6, 2.7), 6, 1.1, -0.3)
        f.add(self.schloss(1.5), (0, -3.6, 3.0))
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(2 + (a - 5)):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.1 + 0.28 * i)
            f.flamme(s * (B * 0.7 + 1.0), y, 0, 1.6, 2.6, self.flamme, ry=30 * i)
            f.quader(s * (B * 0.7 + 1.0), y + 0.5, 0, 0.5, 0.5, 0.5, self.hell, 35, 0, 45)
        return f


# ================================================================ Sturmkarawane

class Duene(Stil):
    name = "DUENE"
    klinge_m, kern_m, metall_m, akzent = M["stahl"], M["rotsand"], M["messing"], M["rotsand"]
    griff_m, schaft_m, juwel = M["seidentuch_rot"].mit(muster=[wickel(1.8, 0.16)]), M["holz_dunkel"], M["lapis"]
    glut, hell, riss, rune, flamme, stoff = M["g_sonne"], M["g_sonne_hell"], M["r_bernstein"], M["z_sonne"], M["f_sonne"], M["seidentuch"]

    def tuch(self, f, x, y, l, w, mat=None, z=0.0):
        """Wehendes Seidenband aus zwei Stuecken."""
        c, s = math.sin(math.radians(w)), -math.cos(math.radians(w))
        m = mat or M["seidentuch"]
        f.balken((x, y, z), (x + c * l * 0.55, y + s * l * 0.55, z + 0.15), 1.1, 0.16, m, roll=10)
        c2, s2 = math.sin(math.radians(w + 28)), -math.cos(math.radians(w + 28))
        f.balken((x + c * l * 0.5, y + s * l * 0.5, z + 0.12), (x + c * l * 0.5 + c2 * l * 0.5, y + s * l * 0.5 + s2 * l * 0.5, z - 0.2), 1.2, 0.14, m, roll=-14)
        return f

    def saebel(self, L, B):
        b = B / 2
        mitte = lambda y: -2.6 * (y / L) ** 2 + 0.9 * math.sin(y / L * 2.4)
        return geschwungen(mitte, lambda t: b * (0.72 + 0.5 * math.sin(t * 2.2)) if t < 0.99 else 0, 0, L, 8), mitte

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        p, mitte = self.saebel(L, B)
        m = M["stahl"].mit(farbe=[mischung(ROTSAND, L * 0.5, -L * 0.1), saum(MESSING, 1.0, 0.45)])
        f.platte(p, 0.95, m, rand=b * 0.5, profil=prof_klinge(b * 0.55))
        for i in range(4):
            t = 0.12 + 0.15 * i
            f.quader(mitte(L * t), L * t, 0, 1.1 - 0.12 * i, 1.1 - 0.12 * i, 1.2, M["messing"], rz=45)
            f.quader(mitte(L * t), L * t, 0, 0.5, 0.5, 1.34, self.hell if a >= 4 else M["lapis"], rz=45)
        f.dorn((mitte(L * 0.72) + b * 0.8, L * 0.72, 0), (mitte(L * 0.72) + b + 1.6, L * 0.8, 0), 1.1, 0.7, M["messing"], n=2)
        f.kasten(-b * 0.8, -0.6, -0.8, b * 0.8, 1.0, 0.8, M["messing"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.2, -b * 0.6, b * 0.6), (L * 0.42, -b, b), (L * 0.7, -b * 0.55, b * 0.55), (L, 0, 0))
        f.platte(p, 0.9, M["stahl"].mit(farbe=[saum(MESSING, 0.9, 0.4)]), rand=b * 0.5, profil=prof_klinge(b * 0.5))
        for s in (-1, 1):
            f.zug([(s * 0.5, -0.4, 0), (s * 2.2, 0.2, 0), (s * 2.8, 1.8, 0), (s * 2.0, 3.0, 0)], lambda t: 0.9 - 0.5 * t, 0.8, M["messing"])
        self.tuch(f, 0.6, -1.2, 5.0, 18)
        self.tuch(f, -0.6, -1.2, 4.2, -30, M["seidentuch_rot"])
        f.achtkant(-1.6, 0.2, 1.8, M["messing"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.zug([(s * 0.8, 0.2, 0), (s * B * 0.26, 0.6, 0), (s * B * 0.42, -0.2, 0), (s * B * 0.48, -1.6, 0)] if s > 0 else [(s * 0.8, 0.2, 0), (s * B * 0.26, -0.2, 0), (s * B * 0.42, 0.8, 0), (s * B * 0.46, 2.4, 0)], lambda t: 1.4 - 0.4 * t, 1.2, M["messing"])
            f.quader(s * (B * 0.47 + 0.2), -1.9 if s > 0 else 2.6, 0, 1.2, 1.2, 1.2, M["messing"], 35, 0, 45)
        f.quader(0, 0, 0, 2.6, 2.6, 1.8, M["messing"], rz=45)
        f.quader(0, 0, 0, 1.6, 1.6, 2.2, M["lapis"], rz=45)
        f.quader(0, 0, 0, 0.7, 0.7, 2.5, self.hell, rz=45)
        self.tuch(f, B * 0.2, -0.4, 4.6, 24, None, 0.4)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.9, 0.2, 1.8, M["messing"])
        f.achtkant(-2.0, -0.8, 2.4, M["messing"])
        f.achtkant(-2.9, -1.9, 1.4, M["messing"])
        f.kasten(-0.6, -1.7, -1.3, 0.6, -1.1, 1.3, M["lapis"])
        self.tuch(f, 0.2, -2.6, 3.8, 14, M["seidentuch_rot"])
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.1), (W * 0.4, -H * 0.12), (W * 0.62, -H * 0.4), (W * 0.5, -H * 0.62), (W * 0.9, -H * 0.5), (W * 1.08, -H * 0.1), (W * 1.04, H * 0.24), (W * 0.8, H * 0.56), (W * 0.46, H * 0.62), (W * 0.64, H * 0.4), (W * 0.4, H * 0.12), (-0.3, H * 0.1)]
        f.platte(p, 1.0, M["stahl"].mit(farbe=[mischung(ROTSAND, W * 0.9, -1, 0.2, 0), saum(MESSING, 1.1, 0.45)]), rand=1.1, profil=prof_klinge(1.1))
        f.quader(W * 0.66, 0, 0, 1.8, 1.8, 1.4, M["messing"], rz=45)
        f.quader(W * 0.66, 0, 0, 1.0, 1.0, 1.6, M["lapis"], rz=45)
        f.achtkant(-H * 0.2, H * 0.2, 2.0, M["messing"])
        self.tuch(f, 0.8, -H * 0.2, 4.4, 16)
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.zug([(-0.6, 0, 0), (-2.4, 0.4, 0), (-3.6, -0.8, 0)], lambda t: 1.4 - 0.8 * t, 1.0, M["messing"])
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.add(Form().achtkant(-B * 0.42, B * 0.42, H * 1.0, M["rotsand"]), (0, 0, 0), (0, 0, 90))
        for s in (-1, 1):
            f.add(Form().achtkant(-0.8, 0.8, H * 1.1, M["messing"]), (s * B * 0.42, 0, 0), (0, 0, 90))
            f.add(Form().achtkant(-0.5, 0.5, H * 0.6, M["messing"]), (s * B * 0.52, 0, 0), (0, 0, 90))
        f.add(Form().achtkant(-0.6, 0.6, H * 1.08, M["messing"]), (0, 0, 0), (0, 0, 90))
        for z in (-1, 1):
            f.quader(0, 0, z * H * 0.5, 2.2, 2.2, 0.9, M["lapis"], rz=45)
            f.quader(0, 0, z * H * 0.52, 1.0, 1.0, 1.1, self.hell, rz=45)
        self.tuch(f, B * 0.3, -H * 0.4, 5.0, 14)
        self.tuch(f, -B * 0.3, -H * 0.4, 4.4, -16, M["seidentuch_rot"])
        return f

    def stabkopf(self, a, v):
        f = Form()
        # Karawanenlampe im Halbmond
        f.ring(0, 4.0, 0, 3.6, 0.8, 0.9, M["messing"], n=10, von=-230, bis=50)
        f.achtkant(2.4, 5.4, 2.4, self.glut)
        f.achtkant(1.8, 2.5, 2.9, M["messing"])
        f.achtkant(5.3, 6.0, 2.9, M["messing"])
        f.dorn((0, 5.9, 0), (0, 8.2, 0), 1.6, 1.6, M["messing"])
        for i in range(4):
            w = math.radians(90 * i + 45)
            f.quader(1.2 * math.cos(w), 3.9, 1.2 * math.sin(w), 0.35, 3.2, 0.35, M["messing"])
        self.tuch(f, 2.8, 1.6, 5.4, 14)
        self.tuch(f, -2.8, 1.6, 4.8, -16, M["seidentuch_rot"])
        f.achtkant(-1.6, 1.0, 1.8, M["messing"])
        return f

    def armlinie(self, H, biege, n=6):
        return [(x, y, 0) for x, y in bezier((0, 2.0), (-3.4, H * 0.3), (2.2 + biege * 0.55, H * 0.46 - biege * 0.42), n - 1)] + [(2.6 + biege * 0.5, H * 0.5 - biege * 0.4, 0)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 1.8 - 0.9 * t, lambda t: 1.3 - 0.4 * t, M["holz_dunkel"].mit(farbe=[streifen(ROTSAND, 2.0, 0.4, 1, 0.0)]))
        for i in (1, 3, 5):
            f.quader(pts[i][0], pts[i][1], 0, 1.9 - 0.2 * i, 0.7, 1.7 - 0.15 * i, M["messing"], rz=20)
        f.zug([pts[-1], (pts[-1][0] - 0.6, pts[-1][1] + 1.2, 0), (pts[-1][0] - 1.8, pts[-1][1] + 1.6, 0)], lambda t: 0.9 - 0.4 * t, 0.8, M["messing"])
        self.tuch(f, pts[1][0] - 0.6, pts[1][1], 3.2, -30)
        return f

    def schildform(self, a, v):
        return kreis(0, 0, 8.6, 12)

    def schild(self, a, v):
        f = Form()
        f.platte(kreis(0, 0, 8.4, 12), 1.0, M["rotsand"].mit(muster=[faecher(0, 0, 18, 0.1, 360)]), rand=1.5, schneide=1.4, z=1.4, profil=prof_flach(1.1, 0.2), randmat=M["messing"])
        for i in range(8):
            w = math.radians(45 * i)
            f.dorn((1.6 * math.cos(w), 1.6 * math.sin(w), 2.1), (6.4 * math.cos(w), 6.4 * math.sin(w), 2.1), 1.7, 0.7, M["messing"], n=2)
        f.quader(0, 0, 2.4, 3.2, 3.2, 1.1, M["messing"])
        f.quader(0, 0, 2.4, 3.2, 3.2, 1.06, M["messing"], rz=45)
        f.quader(0, 0, 2.6, 1.9, 1.9, 1.5, M["lapis"], rz=45)
        f.quader(0, 0, 2.8, 0.9, 0.9, 1.6, self.hell, rz=45)
        self.tuch(f, 4.6, -6.6, 6.0, 12, None, 1.8)
        self.tuch(f, -4.6, -6.6, 5.2, -14, M["seidentuch_rot"], 1.8)
        return f

    def aura(self, f, y0, y1, B, a, v):
        n = 8 + (a - 5) * 3
        for i in range(n):
            t = i / n
            w = t * 9
            r = B * 0.8 + 0.6
            f.quader(math.cos(w) * r, y0 + (y1 - y0) * t, math.sin(w) * r * 0.6, 0.9, 0.35, 0.35, M["rotsand"] if i % 3 else self.hell, 0, -math.degrees(w) + 90, 20)
        return f


# ================================================================ Spiegelarchiv

class Spiegel(Stil):
    name = "SPIEGEL"
    klinge_m, kern_m, metall_m, akzent = M["spiegelglas"], M["spiegelglas"], M["silber"], M["papier"]
    griff_m, schaft_m, juwel = M["leder_blau"], M["silber"], M["g_spiegel"]
    glut, hell, riss, rune, flamme, stoff = M["g_spiegel"], M["g_spiegel_hell"], M["r_eis"], M["z_eis"], M["f_plasma"], M["papier"]

    def _m(self, w=0.5):
        return M["spiegelglas"].mit(farbe=[randfarbe(SILBER, w, 0.0), saum(STAHL, w, 0.3, -0.35)])

    def seite(self, f, x, y, z, b, h, rx=0, ry=0, rz=0):
        f.quader(x, y, z, b, h, 0.16, M["papier"].mit(farbe=[zeilen()]), rx, ry, rz)
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        # Spiegelbahn, in der Mitte gesprungen und versetzt
        u = [(-b * 0.85, 0), (b * 0.85, 0), (b, L * 0.2), (b * 0.95, L * 0.5), (-b * 0.5, L * 0.4), (-b, L * 0.34)]
        o = [(-b * 0.9, L * 0.4), (b * 0.9, L * 0.56), (b * 0.75, L * 0.82), (0, L), (-b * 0.8, L * 0.8)]
        f.platte(u, 0.9, self._m(0.6), rand=b * 0.5, profil=prof_klinge(0.7, 0.14))
        f.add(Form().platte(o, 0.86, self._m(0.6), rand=b * 0.5, profil=prof_klinge(0.7, 0.14)), (0.35, 0.2, 0.15))
        f.kasten(-b * 0.5, L * 0.36, -0.14, b * 0.6, L * 0.54, 0.14, self.hell)
        for i in range(3):
            f.quader((-1) ** i * (b * 1.05 + 0.4), L * (0.4 + 0.07 * i), 0.3, 0.6, 1.1, 0.3, M["spiegelglas"], 20, 30, 30 * i)
        self.seite(f, -b * 0.9, L * 0.14, 0.5, 2.0, 2.8, 0, 14, 16)
        self.seite(f, b * 0.95, L * 0.2, -0.5, 1.8, 2.4, 0, -18, -20)
        f.kasten(-b * 0.75, -0.6, -0.8, b * 0.75, 0.8, 0.8, M["silber"])
        f.quader(0, 1.0, 0, 1.3, 1.3, 1.3, M["silber"], rz=45)
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.3, -b, b), (L * 0.62, -b * 0.6, b * 0.6), (L, 0, 0))
        f.platte(p, 0.85, self._m(), rand=b * 0.5, profil=prof_klinge(0.6, 0.14, grat=0.3))
        for s in (-1, 1):
            f.zug([(s * 0.5, -0.4, 0), (s * 2.0, 0.6, 0), (s * 1.4, 2.0, 0)], lambda t: 0.8 - 0.4 * t, 0.7, M["silber"])
        self.seite(f, 1.0, -2.4, 0.3, 1.6, 3.0, 0, 10, 12)
        f.achtkant(-1.6, 0.2, 1.7, M["silber"])
        return f

    def feder(self, p0, p1, b=1.4):
        f = Form()
        f.balken(p0, p1, 0.3, 0.3, M["knochen"])
        p0, p1 = np.array(p0, float), np.array(p1, float)
        f.balken(p0 + (p1 - p0) * 0.3, p0 + (p1 - p0) * 0.92, b, 0.14, M["seide"].mit(muster=[rippen(0.8, 0.14)]))
        f.balken(p0 + (p1 - p0) * 0.45, p1, b * 0.6, 0.12, M["seide"])
        return f

    def parier(self, B, a, v):
        f = Form()
        # aufgeschlagenes Buch als Parierstange
        for s in (-1, 1):
            f.balken((s * 0.4, -0.5, 0), (s * B * 0.46, 0.3, 0), 1.0, 2.0, M["leder_blau"])
            f.balken((s * 0.5, 0.2, 0), (s * B * 0.43, 0.95, 0), 0.8, 1.7, M["papier"].mit(muster=[rippen(0.35, 0.14)]))
            f.quader(s * B * 0.46, 0.4, 0, 1.1, 1.5, 2.3, M["silber"], rz=s * 10)
            if a >= 3:
                f.add(self.feder((s * B * 0.3, 0.8, 0.4 * s), (s * B * 0.46, 4.4, 0.6 * s)))
        f.ring(0, 0.2, 0, 1.4, 0.5, 2.4, M["silber"], n=8)
        f.quader(0, 0.2, 0, 1.7, 1.7, 2.2, self.glut, rz=45)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.8, 0.2, 1.7, M["silber"])
        f.ring(0, -2.0, 0, 1.4, 0.45, 0.9, M["silber"], n=8)
        f.quader(0, -2.0, 0, 1.7, 1.7, 0.6, self.glut, rz=45)
        f.quader(0, -3.7, 0, 0.7, 0.7, 0.7, M["silber"], 35, 0, 45)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.14), (W * 0.36, -H * 0.18), (W * 0.7, -H * 0.54), (W * 0.98, -H * 0.3), (W * 1.06, 0.1), (W * 0.94, H * 0.34), (W * 0.66, H * 0.54), (W * 0.36, H * 0.18), (-0.3, H * 0.14)]
        f.platte(p, 1.0, self._m(0.6), rand=1.2, profil=prof_klinge(1.0, 0.16))
        f.balken((W * 0.5, -H * 0.3, 0), (W * 0.92, H * 0.28, 0), 0.22, 1.1, self.hell)
        f.ring(W * 0.34, 0, 0, 1.4, 0.5, 1.6, M["silber"], n=8)
        f.quader(W * 0.34, 0, 0, 1.5, 1.5, 1.3, self.glut, rz=45)
        f.kasten(-0.95, -H * 0.2, -0.9, 0.95, H * 0.2, 0.9, M["silber"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.add(self.feder((-0.5, 0.2, 0), (-5.0, 2.2, 0), 1.8))
        f.add(self.feder((-0.5, -0.8, 0.2), (-4.4, -0.4, 0.2), 1.6))
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        # schwerer Foliant
        f.kasten(-B * 0.46, -H * 0.5, -T * 0.4, B * 0.46, -H * 0.36, T * 0.46, M["leder_blau"])
        f.kasten(-B * 0.46, H * 0.36, -T * 0.4, B * 0.46, H * 0.5, T * 0.46, M["leder_blau"])
        f.kasten(-B * 0.46, -H * 0.5, -T * 0.5, B * 0.46, H * 0.5, -T * 0.36, M["leder_blau"])
        f.kasten(-B * 0.43, -H * 0.37, -T * 0.4, B * 0.43, H * 0.37, T * 0.42, M["papier"].mit(muster=[rippen(0.4, 0.14)]))
        for x in (-1, 1):
            f.kasten(x * B * 0.42 - 0.8, -H * 0.55, -T * 0.55, x * B * 0.42 + 0.8, H * 0.55, T * 0.5, M["silber"])
            f.ring(x * B * 0.54, 0, 0, H * 0.28, 0.6, 0.8, M["silber"], n=8, achse="x")
            f.quader(x * B * 0.53, 0, 0, 0.5, H * 0.34, H * 0.34, self.glut, rx=45)
        f.kasten(-0.8, -H * 0.56, -T * 0.56, 0.8, H * 0.56, T * 0.56, M["silber"])
        f.quader(0, 0, T * 0.56, 1.8, 1.8, 0.8, self.glut, rz=45)
        return f

    def stabkopf(self, a, v):
        f = Form()
        # Handspiegel mit Federn
        f.platte(kreis(0, 4.6, 3.0, 10, rx=0.82), 0.7, M["spiegelglas"], rand=1.0, profil=prof_flach(0.8, 0.14))
        f.ring(0, 4.6, 0, 3.0, 0.7, 1.1, M["silber"], n=10)
        f.balken((-1.2, 3.0, 0), (1.6, 6.4, 0), 0.24, 0.86, self.hell)
        f.quader(0, 8.2, 0, 1.3, 1.3, 1.3, M["silber"], 35, 0, 45)
        f.quader(0, 8.2, 0, 0.8, 0.8, 1.8, self.hell, rz=45)
        for s in (-1, 1):
            f.add(self.feder((s * 1.0, 0.8, 0), (s * 4.8, 3.0, 0.3 * s), 1.6))
            f.zug([(s * 0.5, -0.8, 0), (s * 1.8, 0.2, 0), (s * 1.6, 1.6, 0)], 0.6, 0.8, M["silber"])
        f.achtkant(-1.6, 1.2, 1.6, M["silber"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 5)
        f.zug(pts, lambda t: 1.3 - 0.6 * t, lambda t: 1.1 - 0.3 * t, M["silber"])
        for i in (1, 2, 3):
            p, q = pts[i], pts[i + 1]
            f.balken((p[0] - 0.5, p[1], 0), (q[0] - 0.5, q[1] - 0.3, 0), 0.9, 0.7, M["spiegelglas"])
        f.add(self.feder((pts[1][0] - 0.4, pts[1][1], 0), (pts[2][0] - 2.8, pts[2][1] + 1.6, 0), 1.3))
        f.quader(pts[-1][0], pts[-1][1], 0, 1.2, 1.2, 1.2, self.hell, rz=45)
        return f

    def schildform(self, a, v):
        return kreis(0, 0, 10.4, 12, rx=0.7)

    def schild(self, a, v):
        f = Form()
        f.platte(kreis(0, 0, 10.4, 12, rx=0.7), 0.9, M["spiegelglas"], rand=1.4, schneide=1.8, z=1.4, profil=prof_flach(1.0, 0.16), randmat=M["silber"])
        f.balken((-3.6, -6.4, 1.9), (4.0, 6.6, 1.9), 0.3, 0.3, self.hell)
        f.balken((-1.6, -2.8, 1.9), (3.6, -5.2, 1.9), 0.24, 0.28, self.hell)
        f.balken((1.6, 2.4, 1.9), (-3.6, 4.8, 1.9), 0.24, 0.26, self.hell)
        for w in (45, 135, 225, 315):
            c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
            f.quader(6.0 * c, 8.2 * s, 2.0, 2.2, 2.2, 1.0, M["silber"], rz=w)
            f.quader(6.0 * c, 8.2 * s, 2.2, 1.0, 1.0, 1.2, M["lapis"], rz=w)
        for s in (-1, 1):
            f.add(self.feder((s * 3.0, 9.2, 1.4), (s * 6.6, 12.6, 1.6), 1.8))
        f.quader(0, 10.4, 1.8, 2.4, 2.4, 1.6, M["silber"], rz=45)
        f.quader(0, 10.4, 2.0, 1.2, 1.2, 1.8, self.hell, rz=45)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(4 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.1 + 0.8 * v.random())
            if i % 2:
                f.quader(s * (B * 0.8 + 1.0), y, 0.4, 1.1, 1.5, 0.14, M["papier"].mit(farbe=[zeilen()]), 30 * v.random(), 50 * v.random(), 40 * v.random())
            else:
                f.quader(s * (B * 0.8 + 0.8), y, -0.3, 0.7, 1.2, 0.3, M["spiegelglas"], 40 * v.random(), 40 * v.random(), 60 * v.random())
        return f


def zeilen():
    """Schriftzeilen auf Papier."""
    def f(u, rgb, t):
        if u.nw < 4 or u.nh < 4:
            return rgb
        n = streu(u.j // 1, u.i // 2, 0, 5)
        m = (u.j % 2 == 1) & (u.i > 0) & (u.i < u.nw - 1) & (n > 0.25) & (u.j > 0) & (u.j < u.nh - 1)
        rgb[m] = rgb[m] * 0.55
        return rgb
    return f


def gesicht():
    """Gemaltes Grinsen fuer kleine Masken."""
    dunkel, rot = hexfarbe("#2a161c"), hexfarbe("#c81e2a")

    def f(u, rgb, t):
        if u.achse != 2:
            return rgb
        x, y = np.abs(u.Q[:, 0]), u.Q[:, 1]
        m = (np.abs(x - 1.3) < 0.95) & (np.abs(y - 0.95 - (x - 1.3) * 0.28) < 0.55)
        rgb[m] = dunkel
        m = (np.abs(x - 2.05) + np.abs(y + 0.4)) < 0.55
        rgb[m] = rot
        k = y + 2.1 - 0.36 * x * x
        m = (np.abs(k) < 0.45) & (x < 2.0)
        rgb[m] = dunkel
        return rgb
    return f


# ================================================================ Maskenzirkus

class Maske(Stil):
    name = "MASKE"
    klinge_m, kern_m, metall_m, akzent = M["porzellan"], M["rotweiss"], M["gold"], M["rotlack"]
    griff_m, schaft_m, juwel = M["leder_rot"], M["rotweiss"], M["g_rubin"]
    glut, hell, riss, rune, flamme, stoff = M["g_rubin"], M["g_rubin_hell"], M["r_rubin"], M["z_rubin"], M["f_rubin"], M["stoff_rot"]

    def maske(self, g=1.0, auge=None):
        """Grinsende Porzellanmaske, Gesicht nach +Z, Hoehe rund 7*g."""
        f = Form()
        p = [(-2.6, 2.6), (2.6, 2.6), (3.0, 0.6), (2.4, -1.8), (1.0, -3.6), (-1.0, -3.6), (-2.4, -1.8), (-3.0, 0.6)]
        if g < 1.0:
            # kleine Maske: Gesicht gemalt statt gebaut
            m = M["porzellan"].mit(farbe=[gesicht()])
            f.platte(p, 1.3, m, rand=0.9, schneide=0.75, profil=prof_flach(0.9, 0.12), max_kern=4)
            for s in (-1, 1):
                f.quader(s * 1.3, 0.95, 0.66, 0.9, 0.5, 0.2, auge or self.hell, rz=s * 16)
            f.quader(0, -0.1, 0.8, 0.6, 1.1, 0.5, M["porzellan"])
            return Form().add(f, skala=g)
        f.platte(p, 1.3, M["porzellan"], rand=0.9, schneide=0.75, profil=prof_flach(1.0, 0.16))
        dunkel = M["leder_dunkel"]
        for s in (-1, 1):
            f.quader(s * 1.3, 0.9, 0.6, 1.4, 0.7, 0.3, dunkel, rz=s * 16)
            f.quader(s * 1.25, 0.9, 0.7, 0.6, 0.4, 0.3, auge or self.hell, rz=s * 16)
            f.quader(s * 1.35, 1.7, 0.6, 1.6, 0.3, 0.3, M["rotlack"], rz=s * 22)
            f.quader(s * 2.0, -0.5, 0.58, 0.8, 0.8, 0.3, M["rotlack"], rz=45)
            f.quader(s * 1.55, -1.2, 0.6, 1.0, 0.5, 0.36, dunkel, rz=s * 42)
        f.quader(0, -1.75, 0.6, 2.2, 0.6, 0.4, dunkel)
        for i in range(-1, 2):
            f.quader(i * 0.7, -1.68, 0.68, 0.5, 0.42, 0.4, M["porzellan"])
        f.quader(0, 0.0, 0.8, 0.6, 1.2, 0.5, M["porzellan"])
        t = Form()
        return t.add(f, skala=g)

    def schelle(self, f, x, y, z, r=0.9):
        f.quader(x, y, z, r * 1.5, r * 1.1, r * 1.1, M["gold"])
        f.quader(x, y, z, r * 1.1, r * 1.5, r * 1.1, M["gold"])
        f.quader(x, y, z, r * 1.1, r * 1.1, r * 1.5, M["gold"])
        f.quader(x, y - r * 0.5, z, r * 0.3, r * 0.6, r * 1.56, M["leder_dunkel"])
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        st = [(0, -b * 0.7, b * 0.7), (L * 0.1, -b * 0.95, b * 0.95)]
        for i in range(5):
            st.append((L * (0.18 + 0.13 * i), -b * (0.75 if i % 2 else 1.0) * (1 - 0.1 * i), b * (1.0 if i % 2 else 0.75) * (1 - 0.1 * i)))
        st += [(L * 0.86, -b * 0.4, b * 0.4), (L, 0, 0)]
        m = M["porzellan"].mit(farbe=[streifen(ROTWEISS, 4.0, 0.5, 1, 1.1, -0.12), randfarbe(GOLD, 0.5, 0.08)])
        f.platte(stationen(*st), 1.0, m, rand=b * 0.5, profil=prof_klinge(b * 0.5, 0.14, 0.0))
        f.quader(0, 2.6, 0, 1.6, 1.6, 1.5, M["gold"], rz=45)
        f.quader(0, 2.6, 0, 0.9, 0.9, 1.8, self.glut, rz=45)
        f.kasten(-b * 0.75, -0.6, -0.85, b * 0.75, 0.9, 0.85, M["gold"])
        f.quader(0, L * 0.6, 0, 1.0, 1.0, 1.3, self.glut, rz=45)
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.34, -b, b), (L * 0.5, -b * 0.6, b * 0.6), (L, 0, 0))
        f.platte(p, 0.9, M["porzellan"].mit(farbe=[streifen(ROTWEISS, 3.2, 0.5, 1, 1.0, -0.12), randfarbe(GOLD, 0.45, 0.06)]), rand=b * 0.5, profil=prof_klinge(b * 0.5, 0.14, 0))
        for s in (-1, 1):
            f.zug([(s * 0.5, -0.8, 0), (s * 2.2, 0.0, 0), (s * 2.6, -1.8, 0)], lambda t: 1.0 - 0.3 * t, 0.9, M["rotlack"] if s > 0 else M["porzellan"])
            self.schelle(f, s * 2.6, -2.3, 0, 0.6)
        f.achtkant(-1.6, 0.3, 1.8, M["gold"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            m = M["rotlack"] if s > 0 else M["porzellan"]
            f.zug([(s * 0.8, 0.6, 0), (s * B * 0.22, 1.4, 0), (s * B * 0.4, 0.9, 0), (s * B * 0.5, -0.9, 0)], lambda t: 2.0 - 1.0 * t, lambda t: 1.6 - 0.6 * t, m)
            self.schelle(f, s * B * 0.5, -1.6, 0, 0.8)
        f.add(self.maske(0.62), (0, 0.2, 0.6))
        f.add(self.maske(0.62), (0, 0.2, -0.6), (0, 180, 0))
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.8, 0.2, 1.7, M["gold"])
        self.schelle(f, 0, -2.0, 0, 1.3)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.14), (W * 0.4, -H * 0.16), (W * 0.66, -H * 0.4), (W * 0.56, -H * 0.62), (W * 0.94, -H * 0.4), (W * 1.06, 0), (W * 0.94, H * 0.4), (W * 0.56, H * 0.62), (W * 0.66, H * 0.4), (W * 0.4, H * 0.16), (-0.3, H * 0.14)]
        f.platte(p, 1.0, M["porzellan"].mit(farbe=[streifen(ROTWEISS, 3.6, 0.5, 1, 0.8, -0.12), randfarbe(GOLD, 0.5, 0.08)]), rand=1.1, profil=prof_klinge(1.1, 0.14, 0))
        for z in (0, 180):
            f.add(self.maske(0.7), (W * 0.36, 0, 0.6 if z == 0 else -0.6), (0, z, 0))
        f.kasten(-0.95, -H * 0.2, -0.9, 0.95, H * 0.2, 0.9, M["gold"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.zug([(-0.6, 0.4, 0), (-2.6, 1.6, 0), (-4.0, 0.4, 0)], lambda t: 1.6 - 0.8 * t, 1.2, M["rotlack"])
        self.schelle(f, -4.2, -0.4, 0, 0.8)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.add(Form().achtkant(-B * 0.4, B * 0.4, H, M["rotweiss"]), (0, 0, 0), (0, 0, 90))
        for s in (-1, 1):
            f.add(Form().achtkant(-0.6, 0.6, H * 1.1, M["gold"]), (s * B * 0.38, 0, 0), (0, 0, 90))
            f.add(Form().achtkant(-0.5, 0.5, H * 0.9, M["rotlack"]), (s * B * 0.46, 0, 0), (0, 0, 90))
        for z in (0, 180):
            f.add(self.maske(0.99), (0, 0.2, H * 0.42 if z == 0 else -H * 0.42), (0, z, 0))
        for x in (-0.3, 0, 0.3):
            self.schelle(f, x * B, -H * 0.62, 0, 0.6)
        return f

    def stabkopf(self, a, v):
        f = Form()
        for z in (0, 180):
            f.add(self.maske(1.1), (0, 3.6, 0.5 if z == 0 else -0.5), (0, z, 0))
        for i, s in enumerate((-1, 0, 1)):
            m = (M["rotlack"], M["porzellan"], M["rotlack"])[i]
            e = (s * 4.6, 7.4 if s else 10.0)
            f.zug([(s * 1.4, 6.0, 0), (s * 3.2, 8.2 if s else 8.0, 0), (e[0], e[1], 0)], lambda t: 2.0 - 1.1 * t, lambda t: 1.6 - 0.8 * t, m)
            self.schelle(f, e[0], e[1] - (0.6 if s else -0.6), 0, 0.8)
        f.achtkant(-1.6, 0.6, 1.9, M["gold"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 6)
        for i in range(6):
            f.balken(pts[i], pts[i + 1], 1.8 - 0.16 * i, 1.4 - 0.1 * i, M["rotlack"] if i % 2 else M["porzellan"], ueber=0.12)
        f.quader(pts[2][0], pts[2][1], 0, 1.0, 1.0, 1.7, M["gold"], rz=45)
        self.schelle(f, pts[-1][0] - 0.4, pts[-1][1] + 0.9, 0, 0.6)
        return f

    def schildform(self, a, v):
        return [(-5.6, 8.4), (0, 9.6), (5.6, 8.4), (7, 3), (6, -4), (2.6, -10), (-2.6, -10), (-6, -4), (-7, 3)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.1, M["rotweiss"], rand=1.3, schneide=1.4, z=1.4, profil=prof_flach(1.0, 0.18), randmat=M["gold"])
        f.add(self.maske(1.75), (0, 0.6, 2.4))
        for s in (-1, 1):
            f.zug([(s * 3.0, 7.0, 1.8), (s * 5.6, 10.6, 2.0), (s * 8.2, 8.6, 2.0)], lambda t: 2.6 - 1.4 * t, lambda t: 1.6 - 0.6 * t, M["rotlack"] if s > 0 else M["porzellan"])
            self.schelle(f, s * 8.4, 7.6, 2.0, 1.0)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(5 + (a - 5) * 3):
            s = -1 if i % 2 else 1
            m = (M["rotlack"], M["gold"], M["porzellan"], self.hell)[i % 4]
            f.quader(s * (B * 0.7 + 0.8 + v.random()), y0 + (y1 - y0) * v.random(), 1.8 * (v.random() - 0.5), 0.7, 0.45, 0.14, m, 70 * v.random(), 70 * v.random(), 90 * v.random())
        return f


# ================================================================ Walkadaver

class Wal(Stil):
    name = "WAL"
    klinge_m, kern_m, metall_m, akzent = M["walknochen"], M["walhaut"], M["walknochen"], M["walfleisch"]
    griff_m, schaft_m, juwel = M["walhaut"], M["walknochen"], M["g_biolum"]
    glut, hell, riss, rune, flamme, stoff = M["g_biolum"], M["g_biolum_hell"], M["r_biolum"], M["z_eis"], M["f_plasma"], M["walfleisch"]

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        # Rippe mit Bartenfransen, Fleisch am Fuss, Leuchtflecken
        mitte = lambda y: 2.6 * math.sin(y / L * 2.5) - 1.0 * (y / L)
        p = geschwungen(mitte, lambda t: b * (0.9 - 0.45 * t), 0, L, 8)
        f.platte(p, 1.2, M["walknochen"], rand=b * 0.5, profil=prof_klinge(b * 0.5, 0.16, 0.1))
        for i in range(7):
            t = 0.2 + 0.09 * i
            x = mitte(L * t) - b * (0.9 - 0.45 * t)
            f.balken((x + 0.4, L * t, 0), (x - 1.7 + 0.16 * i, L * t - 0.7, 0), 0.6, 0.3, M["walhaut"])
        f.platte([(-b * 1.1, -0.4), (b * 1.1, -0.4), (b * 1.2, L * 0.08), (b * 0.8, L * 0.2), (b * 0.3, L * 0.1), (-0.1, L * 0.24), (-b * 0.5, L * 0.1), (-b * 1.2, L * 0.14)], 1.7, M["walfleisch"], rand=0.8, schneide=0.8, profil=prof_flach(0.7, 0.18))
        for i, t in enumerate((0.3, 0.42, 0.54, 0.65, 0.75)):
            f.quader(mitte(L * t) + 0.1 * (-1) ** i, L * t, 0, 0.9 - 0.1 * i, 0.9 - 0.1 * i, 1.5, self.glut, rz=20 * i)
        f.kasten(-b * 0.8, -0.8, -0.9, b * 0.8, 0.2, 0.9, M["walknochen"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = [(-0.6, 0), (0.6, 0), (b * 0.8, L * 0.3), (b * 0.6, L * 0.6), (0.4, L), (-b * 0.5, L * 0.62), (-b * 0.8, L * 0.26)]
        f.platte(p, 1.0, M["walknochen"], rand=b * 0.5, profil=prof_klinge(b * 0.5))
        for i in range(3):
            f.quader(0.1, L * (0.24 + 0.17 * i), 0, 0.8 - 0.14 * i, 0.8 - 0.14 * i, 1.3, self.glut, rz=30 * i)
        for s in (-1, 1):
            f.dorn((s * 0.4, -0.2, 0), (s * (b + 1.0), -1.8, 0), 1.0, 0.8, M["walknochen"], n=2)
        f.quader(0, -0.4, 0, 2.0, 1.6, 1.8, M["walfleisch"], rz=8)
        f.kasten(-0.85, -2.2, -0.85, 0.85, -0.6, 0.85, M["walhaut"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.zug([(s * 0.8, -0.2, 0), (s * B * 0.26, 0.4, 0), (s * B * 0.44, 1.6, 0), (s * B * 0.46, 3.4, 0)], lambda t: 1.6 - 0.8 * t, 1.2, M["walknochen"])
            for i in range(3):
                f.dorn((s * B * (0.2 + 0.1 * i), 0.4 + 0.4 * i, 0), (s * B * (0.17 + 0.1 * i), 1.9 + 0.5 * i, 0), 0.7, 0.6, M["walknochen"], n=2)
            f.quader(s * B * 0.3, 0.5, 0, 0.6, 0.6, 1.5, self.hell, rz=45)
        f.kugel(0, 0, 0, 1.4, M["walfleisch"], False)
        f.quader(0, 0, 0, 1.6, 1.2, 3.0, M["walhaut"], rz=10)
        f.quader(0, 0, 0, 0.9, 0.9, 3.3, self.hell, rz=45)
        return f

    def knauf(self, a, v):
        f = Form()
        f.quader(0, -0.6, 0, 2.0, 1.2, 1.8, M["walknochen"])
        f.quader(0, -1.6, 0, 1.5, 1.2, 1.4, M["walknochen"])
        for s in (-1, 1):
            f.dorn((s * 0.5, -0.8, 0), (s * 2.4, -1.4, 0), 0.9, 0.7, M["walknochen"], n=2)
        f.quader(0, -2.6, 0, 1.1, 1.1, 1.1, self.glut, 35, 0, 45)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.2), (W * 0.4, -H * 0.2), (W * 0.8, -H * 0.5), (W * 1.06, -H * 0.16), (W * 0.98, 0), (W * 1.08, H * 0.2), (W * 0.8, H * 0.5), (W * 0.3, H * 0.34), (-0.3, H * 0.24)]
        f.platte(p, 1.2, M["walknochen"], rand=1.3, profil=prof_klinge(1.2))
        f.quader(W * 0.2, 0, 0, W * 0.5, H * 0.46, 1.7, M["walfleisch"], rz=8)
        for x, y, r in ((0.5, 0.18, 1.1), (0.66, -0.14, 0.9), (0.78, 0.14, 0.7), (0.5, -0.2, 0.7)):
            f.quader(W * x, H * y, 0, r, r, 1.5, self.glut, rz=40 * x)
        f.kasten(-1.0, -H * 0.24, -0.95, 1.0, H * 0.26, 0.95, M["walhaut"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        for y in (1.6, 0.2, -1.2):
            f.balken((-0.5, y, 0), (-3.4, y - 1.0, 0), 0.8, 0.5, M["walhaut"])
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.4, -H * 0.4, -T * 0.4, B * 0.4, H * 0.4, T * 0.4, M["walknochen"])
        for s in (-1, 1):
            f.add(Form().achtkant(-0.9, 0.9, H * 1.06, M["walknochen"]), (s * B * 0.42, 0, 0), (0, 0, 90))
            f.dorn((0, 0, s * T * 0.36), (0.6, 1.6, s * (T * 0.5 + 2.6)), 2.0, 1.4, M["walknochen"])
        f.kasten(-B * 0.24, -H * 0.5, -T * 0.46, B * 0.24, H * 0.3, T * 0.46, M["walfleisch"])
        f.dorn((0, H * 0.36, 0), (-0.8, H * 0.5 + 3.2, 0), 2.4, 1.8, M["walknochen"])
        for x, y in ((-0.3, 0.2), (0.3, -0.2), (0.12, 0.24), (-0.1, -0.3)):
            f.quader(B * x, H * y, 0, 1.0, 1.0, T * 1.06, self.glut, rz=30)
        return f

    def stabkopf(self, a, v):
        f = Form()
        # Laternenfisch: Angel mit Leuchtkugel ueber offenem Kiefer
        for s in (-1, 1):
            f.zug([(s * 0.6, -0.6, 0), (s * 2.8, 0.4, 0), (s * 3.4, 2.6, 0), (s * 2.6, 4.2, 0)], lambda t: 1.5 - 0.8 * t, 1.2, M["walknochen"])
            for i in range(3):
                f.dorn((s * (2.6 + 0.3 * i), 0.8 + 1.2 * i, 0), (s * (1.2 + 0.2 * i), 1.5 + 1.2 * i, 0), 0.7, 0.6, M["walknochen"], n=2)
        f.zug([(0, 0, -0.4), (-0.6, 3.0, -0.8), (-0.2, 5.8, -0.4), (0.8, 7.4, 0.2), (1.6, 6.8, 0.6)], lambda t: 0.8 - 0.3 * t, 0.6, M["walhaut"])
        f.kugel(1.6, 5.4, 0.6, 1.3, self.glut)
        f.quader(0, -0.2, 0, 2.2, 1.8, 2.0, M["walfleisch"], rz=6)
        f.kasten(-0.95, -2.0, -0.95, 0.95, -0.6, 0.95, M["walhaut"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 5)
        f.zug(pts, lambda t: 1.8 - 0.9 * t, lambda t: 1.4 - 0.5 * t, M["walknochen"])
        for i in (1, 2, 3):
            f.balken((pts[i][0] - 0.4, pts[i][1], 0), (pts[i][0] - 2.0, pts[i][1] - 0.6, 0), 0.6, 0.3, M["walhaut"])
            f.quader(pts[i][0], pts[i][1] + 0.8, 0, 0.7, 0.7, 1.7 - 0.2 * i, self.glut, rz=30 * i)
        f.quader(pts[0][0], pts[0][1] + 0.6, 0, 1.9, 1.8, 1.7, M["walfleisch"], rz=8)
        return f

    def schildform(self, a, v):
        return [(-2.6, 9.6), (3.4, 10.4), (6.4, 7.4), (6.8, 2), (4.6, -3.6), (2.2, -10.4), (-1.2, -10.8), (-4.6, -4.2), (-7, 1.6), (-6.2, 6.6)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.2, M["walknochen"], rand=1.6, schneide=1.2, z=1.4, profil=prof_flach(1.3, 0.2))
        f.platte([(-4.6, 4.4), (-1.0, 6.8), (3.6, 5.8), (4.8, 1.4), (1.8, -2.6), (0.6, -7.0), (-1.4, -4.6), (-4.0, -0.4)], 0.8, M["walfleisch"], rand=1.0, schneide=0.8, z=2.1, profil=prof_flach(0.8, 0.2))
        f.kugel(0.2, 2.0, 2.4, 1.8, M["walhaut"])
        f.quader(0.2, 2.0, 3.6, 1.8, 1.2, 1.2, self.glut)
        f.quader(0.2, 2.0, 3.8, 0.4, 1.3, 1.2, M["tinte"])
        for x, y, r in ((-4.8, 6.0, 1.0), (4.6, 7.2, 0.8), (5.2, -0.6, 1.0), (-2.6, -6.2, 0.9), (1.2, -8.6, 0.7), (-5.6, 1.0, 0.8)):
            f.quader(x, y, 2.0, r, r, 0.9, self.hell, rz=30 * x)
        for i in range(5):
            f.balken((-3.2 + 1.6 * i, -2.4 - 0.4 * i, 1.0), (-3.4 + 1.7 * i, -6.0 - 0.6 * i, 0.6), 0.6, 0.3, M["walhaut"])
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(5 + (a - 5) * 3):
            w = i * 2.4
            r = 0.35 + 0.4 * v.random()
            f.quader(math.cos(w) * B * 0.9, y0 + (y1 - y0) * v.random(), math.sin(w) * 1.6, r, r * 1.5, r, self.hell, 20, 40, 45)
        return f


Dorn = DornReich
