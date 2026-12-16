"""Formensprache der Reiche, Teil 1: Blutkathedrale, Sternenwrack, Ertrunkene Stadt, Uhrwerkfestung, Titanengrab, Goblinhoehle."""
from waffen_stil import *  # noqa: F401,F403
from waffen_stil import Stil, stationen, geschwungen, kreis, punkte_bogen, bezier, spiegeln
from waffen_kern import Form, prof_flach, prof_klinge
import math


# ================================================================ Blutkathedrale

class Blood(Stil):
    name = "BLOOD"
    klinge_m, kern_m, metall_m, akzent = M["dunkelstahl"], M["schwarzeisen"], M["schwarzeisen"], M["gold"]
    griff_m, schaft_m, juwel = M["leder_rot"], M["schwarzeisen"], M["rubin"]
    glut, hell, riss, rune, flamme, stoff = M["g_rubin"], M["g_rubin_hell"], M["r_rubin"], M["z_rubin"], M["f_rubin"], M["stoff_rot"]

    def _m(self):
        return M["schwarzeisen"].mit(farbe=[randfarbe(STAHL, 0.55, 0.2)], basis=0.48)

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        st = [(0, -b * 0.9, b * 0.9)]
        n = 6 if L > 16 else 4
        for i in range(1, n + 1):
            y = L * 0.78 * i / n
            w = b * (1.0 if i % 2 else 0.74) * (1 - 0.18 * i / n)
            st.append((y, -w, w))
        st += [(L * 0.9, -b * 0.5, b * 0.5), (L, 0, 0)]
        f.platte(stationen(*st), 1.05, self._m(), rand=b * 0.5, profil=prof_klinge(b * 0.5, kehle=b * 0.3, kehle_bis=L * 0.75))
        f.kasten(-0.42, 0.5, -0.62, 0.42, L * 0.72, 0.62, self.glut)
        f.kasten(-0.16, 0.5, -0.7, 0.16, L * 0.66, 0.7, self.hell)
        f.quader(0, L * 0.74, 0, 1.15, 1.15, 1.22, self.glut, rz=45)
        for s in (-1, 1):
            f.dorn((s * b * 0.6, 0.8, 0), (s * (b + 2.2), 3.8, 0), 1.5, 0.8, self.metall_m)
            if a >= 4:
                f.dorn((s * b * 0.7, 3.2, 0), (s * (b + 1.4), 5.6, 0), 1.0, 0.7, self.metall_m, n=2)
        f.kasten(-b * 0.62, -0.5, -0.8, b * 0.62, 1.4, 0.8, self.metall_m)
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.16, -b * 0.4, b * 0.4), (L * 0.3, -b, b), (L * 0.4, -b * 0.62, b * 0.62), (L * 0.62, -b * 0.66, b * 0.66), (L, 0, 0))
        f.platte(p, 0.9, self._m(), rand=b * 0.5, profil=prof_klinge(b * 0.5))
        f.kasten(-0.22, L * 0.2, -0.56, 0.22, L * 0.72, 0.56, self.glut)
        for s in (-1, 1):
            f.dorn((s * 0.4, 0.3, 0), (s * (b + 1.6), L * 0.2 + 2.6, 0), 1.1, 0.7, self.metall_m)
        f.kasten(-0.75, -0.6, -0.75, 0.75, L * 0.22, 0.75, self.akzent)
        return f

    def parier(self, B, a, v):
        f = Form()
        f.quader(0, 0, 0, 3.0, 2.2, 2.0, self.metall_m)
        for s in (-1, 1):
            f.zug([(s * 1.0, 0.2, 0), (s * B * 0.26, 0.9, 0), (s * B * 0.42, 0.5, 0), (s * B * 0.52, -0.9, 0)], lambda t: 1.5 - 0.4 * t, 1.3, self.metall_m)
            f.dorn((s * B * 0.51, -0.6, 0), (s * B * 0.54, -3.0, 0), 1.1, 1.0, self.akzent, n=2)
            f.dorn((s * B * 0.27, 0.8, 0), (s * B * 0.32, 3.4, 0), 1.2, 0.8, self.metall_m)
            if a >= 4:
                f.dorn((s * B * 0.44, 0.5, 0), (s * B * 0.56, 2.4, 0), 1.0, 0.7, self.metall_m, n=2)
        f.stein(0, 0.1, 0, 1.25, self.juwel if a < 5 else self.glut, fassung=self.akzent)
        return f

    def knauf(self, a, v):
        f = Form()
        f.quader(0, -0.2, 0, 1.7, 0.9, 1.7, self.akzent)
        f.quader(0, -1.5, 0, 1.9, 1.9, 1.3, self.metall_m, rz=45)
        f.quader(0, -1.5, 0, 1.2, 1.2, 1.7, self.juwel, rz=45)
        f.dorn((0, -2.3, 0), (0, -4.3, 0), 1.0, 1.0, self.metall_m, n=2)
        for s in (-1, 1):
            f.dorn((s * 0.9, -1.5, 0), (s * 2.6, -1.5, 0), 0.9, 0.9, self.metall_m, n=2)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.12), (W * 0.35, -H * 0.16), (W * 0.62, -H * 0.36), (W * 0.7, -H * 0.62), (W * 0.98, -H * 0.34), (W * 1.04, -0.6), (W * 1.22, 0), (W * 1.04, 0.6),
             (W * 0.98, H * 0.36), (W * 0.72, H * 0.66), (W * 0.62, H * 0.36), (W * 0.35, H * 0.16), (-0.3, H * 0.12)]
        f.platte(p, 1.1, self._m(), rand=1.3, profil=prof_klinge(1.2, schneide=0.08))
        f.ring(W * 0.62, 0, 0, 1.7, 0.5, 1.5, self.akzent, n=8)
        f.quader(W * 0.62, 0, 0, 1.7, 1.7, 1.2, self.glut, rz=45)
        f.quader(W * 0.62, 0, 0, 0.25, 3.2, 1.35, self.akzent)
        f.quader(W * 0.62, 0, 0, 3.2, 0.25, 1.33, self.akzent)
        f.kasten(-1.0, -H * 0.2, -0.85, 1.0, H * 0.2, 0.85, self.metall_m)
        return f

    def ruecken(self, H, a, v):
        f = Form()
        for y, l in ((1.2, 3.2), (-1.2, 3.2), (0, 4.2)):
            f.dorn((-0.6, y * 0.6, 0), (-l, y * 1.5, 0), 1.2, 0.9, self.metall_m, n=2)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.36, -H / 2, -T * 0.42, B * 0.36, H / 2, T * 0.42, self.metall_m)
        for s in (-1, 1):
            f.kasten(s * B * 0.42 - 0.9, -H * 0.56, -T * 0.56, s * B * 0.42 + 0.9, H * 0.56, T * 0.56, M["dunkelstahl"])
            f.kasten(s * B * 0.42 - 0.4, -H * 0.62, -T * 0.6, s * B * 0.42 + 0.4, H * 0.62, T * 0.6, self.akzent)
            for y in (-1, 1):
                for z in (-1, 1):
                    f.dorn((s * B * 0.46, y * H * 0.3, z * T * 0.28), (s * (B * 0.5 + 2.0), y * H * 0.34, z * T * 0.32), 1.3, 1.3, self.metall_m, n=2)
        for z in (-1, 1):
            f.quader(0, 0, z * T * 0.42, B * 0.4, B * 0.4, 0.5, self.akzent, rz=45)
            f.quader(0, 0, z * T * 0.44, B * 0.3, B * 0.3, 0.6, self.glut, rz=45)
        f.dorn((0, H * 0.45, 0), (0, H * 0.5 + 3.4, 0), 1.8, 1.8, self.metall_m)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.ring(0, 4.2, 0, 3.2, 0.9, 1.1, self.metall_m, n=12)
        for i in range(4):
            w = math.radians(90 * i + 45)
            f.quader(1.5 * math.cos(w), 4.2 + 1.5 * math.sin(w), 0, 2.6, 0.5, 0.8, self.akzent, rz=90 * i + 45)
            w = math.radians(90 * i)
            f.dorn((3.3 * math.cos(w), 4.2 + 3.3 * math.sin(w), 0), ((5.2 + 1.4 * (i == 1)) * math.cos(w), 4.2 + (5.2 + 1.4 * (i == 1)) * math.sin(w), 0), 1.4, 1.0, self.metall_m)
        f.stein(0, 4.2, 0, 1.6, self.glut, fassung=self.akzent)
        f.kasten(-0.9, -1.4, -0.9, 0.9, 1.0, 0.9, self.akzent)
        return f

    def armlinie(self, H, biege, n=6):
        return [(x, y, 0) for x, y in bezier((0, 2.0), (-2.6, H * 0.3), (2.6 + biege * 0.55, H * 0.5 - biege * 0.42), n)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 1.7 - 0.8 * t, lambda t: 1.3 - 0.4 * t, self.schaft_m)
        for i, l in ((1, 2.6), (2, 2.4), (4, 2.0)):
            p = pts[i]
            f.dorn((p[0] - 0.3, p[1], 0), (p[0] - l, p[1] + 1.4, 0), 1.0, 0.8, self.metall_m, n=2)
        f.quader(pts[3][0], pts[3][1], 0, 1.3, 1.3, 1.5, self.juwel, rz=45)
        f.dorn(pts[-1], (pts[-1][0] - 0.6, pts[-1][1] + 2.2, 0), 0.9, 0.9, self.akzent, n=2)
        return f

    def schildform(self, a, v):
        return [(-5.6, 7.5), (-3.2, 8.2), (0, 11.5), (3.2, 8.2), (5.6, 7.5), (6.6, 2), (5.6, -4), (2.6, -9), (0, -12), (-2.6, -9), (-5.6, -4), (-6.6, 2)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.1, M["schwarzeisen"], rand=1.5, schneide=1.5, z=1.5, profil=prof_flach(1.3, 0.22),
                 randmat=M["dunkelstahl"].mit(farbe=[saum(GOLD, 0.4, 0.4)]))
        f.ring(0, 2.2, 2.3, 3.2, 0.8, 1.2, self.akzent, n=12)
        for i in range(4):
            w = 45 * i
            f.quader(0, 2.2, 2.3, 5.8, 0.45, 0.8 + 0.06 * i, self.metall_m, rz=w)
        f.quader(0, 2.2, 2.2, 3.6, 3.6, 0.6, self.glut, rz=45)
        f.stein(0, 2.2, 2.6, 1.0, self.juwel, fassung=self.akzent)
        for y in (-3.2, -5.6):
            f.dorn((0, y + 1.5, 2.2), (0, y - 1.0, 2.6), 1.5, 0.9, self.akzent, n=2)
        for s in (-1, 1):
            f.dorn((s * 5.4, 7.0, 1.5), (s * 7.2, 11.0, 1.8), 1.6, 1.2, self.metall_m)
            f.dorn((s * 5.2, -4.4, 1.5), (s * 7.4, -6.2, 1.8), 1.4, 1.1, self.metall_m)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(3 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.15 + 0.7 * v.random())
            f.quader(s * (B * 0.75 + v.random() * 1.6), y, (v.random() - 0.5) * 2, 0.55, 1.0, 0.55, self.glut, rz=45 + 20 * v.random(), ry=30)
        return f


# ================================================================ Sternenwrack

class Wrack(Stil):
    name = "WRACK"
    klinge_m, kern_m, metall_m, akzent = M["huelle_hell"], M["huelle"], M["huelle_glatt"], M["huelle_hell"]
    griff_m, schaft_m, juwel = M["leder_blau"], M["huelle_glatt"], M["g_plasma"]
    glut, hell, riss, rune, flamme, stoff = M["g_plasma"], M["g_plasma_hell"], M["r_plasma"], M["z_plasma"], M["f_plasma"], M["stoff_lila"]
    sehne = M["g_plasma_hell"]

    def _m(self):
        return M["huelle"].mit(farbe=[randfarbe(HUELLE_HELL, 0.6, 0.2)])

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        m = self._m()
        r = [(0.5, 0.2), (b, 0.6), (b * 1.14, L * 0.26), (b * 0.82, L * 0.34), (b * 0.96, L * 0.7), (0.5, L)]
        l = [(-0.5, 0.2), (-0.5, L * 0.86), (-b * 0.86, L * 0.66), (-b * 0.8, L * 0.5), (-b * 1.02, L * 0.45), (-b * 1.16, L * 0.1), (-b, 0.6)]
        f.platte(r, 1.0, m, rand=b * 0.42, profil=prof_klinge(b * 0.4))
        f.platte(l, 1.0, m, rand=b * 0.42, profil=prof_klinge(b * 0.4))
        f.kasten(-0.6, 0.3, -0.3, 0.6, L * 0.84, 0.3, self.glut)
        f.kasten(-0.2, 0.3, -0.4, 0.2, L * 0.82, 0.4, self.hell)
        for t in (0.3, 0.58):
            f.kasten(-0.95, L * t, -0.62, 0.95, L * t + 0.8, 0.62, self.metall_m)
        f.kasten(-b * 0.85, -0.7, -0.9, b * 0.85, 0.9, 0.9, self.metall_m)
        f.kasten(-b * 0.5, 0.0, -1.0, b * 0.5, 0.35, 1.0, self.hell)
        if a >= 4:
            f.platte([(-b * 1.05, L * 0.14), (-b * 1.0, L * 0.4), (-b * 1.75, L * 0.22)], 0.6, self.metall_m, rand=0.6)
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        m = self._m()
        f.platte([(0.35, 0), (b * 0.7, 0.6), (b, L * 0.36), (0.35, L)], 0.9, m, rand=b * 0.45, profil=prof_klinge(b * 0.45))
        f.platte([(-0.35, 0), (-0.35, L * 0.86), (-b, L * 0.3), (-b * 0.7, 0.4)], 0.9, m, rand=b * 0.45, profil=prof_klinge(b * 0.45))
        f.kasten(-0.42, 0.2, -0.28, 0.42, L * 0.84, 0.28, self.glut)
        f.kasten(-0.9, -1.2, -0.9, 0.9, 0.5, 0.9, self.metall_m)
        f.kasten(-1.0, -0.6, -1.0, 1.0, -0.3, 1.0, self.hell)
        for s in (-1, 1):
            f.platte([(s * 0.8, -1.0), (s * 2.6, -2.6), (s * 2.2, 0.2), (s * 0.8, 1.0)], 0.6, self.metall_m, rand=0.5)
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.platte([(s * 0.8, -1.0), (s * B * 0.36, -1.5), (s * B * 0.52, -0.2), (s * B * 0.5, 1.2), (s * B * 0.3, 0.7), (s * 0.8, 1.0)], 1.2, self._m(), rand=0.8, profil=prof_flach(0.8, 0.22))
            f.quader(s * B * 0.43, -1.0, 0, 1.4, 1.8, 1.7, self.metall_m, rz=s * 12)
            f.quader(s * B * 0.42, -1.95, 0, 0.9, 0.4, 1.1, self.hell, rz=s * 12)
            if a >= 3:
                f.kasten(s * 1.6, 0.0, -0.68, s * B * 0.34, 0.3, 0.68, self.glut)
        f.quader(0, 0, 0, 2.2, 2.4, 2.2, self.metall_m)
        f.quader(0, 0, 0, 1.2, 1.2, 2.6, self.glut, rz=45)
        f.quader(0, 0, 0, 1.8, 1.8, 2.4, self.akzent, rz=45)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-1.0, 0.2, 2.0, self.metall_m)
        f.achtkant(-1.7, -0.9, 1.5, self.glut)
        f.achtkant(-2.6, -1.6, 1.9, self.metall_m)
        f.kasten(-0.5, -2.9, -0.5, 0.5, -2.5, 0.5, self.hell)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.16), (W * 0.4, -H * 0.22), (W * 0.5, -H * 0.5), (W * 0.95, -H * 0.56), (W * 1.05, -H * 0.1), (W * 0.94, H * 0.02), (W * 1.02, H * 0.2), (W * 0.86, H * 0.44), (W * 0.4, H * 0.5), (W * 0.3, H * 0.2), (-0.3, H * 0.2)]
        f.platte(p, 1.1, self._m(), rand=1.2, profil=prof_klinge(1.0))
        f.kasten(W * 0.42, -H * 0.44, -0.62, W * 0.52, H * 0.4, 0.62, self.glut)
        f.kasten(W * 0.08, -0.25, -0.63, W * 0.44, 0.25, 0.63, self.glut)
        f.quader(W * 0.47, 0, 0, 1.4, 1.4, 1.5, self.akzent, rz=45)
        f.kasten(-1.0, -H * 0.24, -0.95, 1.0, H * 0.24, 0.95, self.metall_m)
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.quader(-1.8, 0, 0, 2.0, 2.4, 1.8, self.metall_m)
        f.quader(-3.0, 0, 0, 0.8, 1.6, 1.2, self.hell)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.3, -H * 0.5, -T * 0.5, B * 0.36, H * 0.5, T * 0.5, M["huelle"])
        f.platte([(B * 0.3, -H * 0.6), (B * 0.62, -H * 0.36), (B * 0.62, H * 0.36), (B * 0.3, H * 0.6)], T * 1.1, self._m(), rand=1.0, schneide=0.85)
        f.kasten(-B * 0.16, -H * 0.54, -T * 0.54, B * 0.02, H * 0.54, T * 0.54, self.glut)
        f.kasten(-B * 0.26, -H * 0.42, -T * 0.58, B * 0.2, H * 0.1, T * 0.58, self.akzent)
        for y in (-1, 1):
            f.quader(-B * 0.42, y * H * 0.25, 0, B * 0.3, H * 0.36, T * 0.55, self.metall_m)
            f.quader(-B * 0.6, y * H * 0.25, 0, B * 0.1, H * 0.26, T * 0.4, self.hell)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.kugel(0, 4.6, 0, 1.7, self.glut)
        f.ring(0, 0, 0, 3.4, 0.5, 0.7, self.akzent, n=12)
        f.k[-12:] = Form().add(_teil(f, 12), (0, 4.6, 0), (70, 0, 22)).k
        g = Form().ring(0, 0, 0, 4.2, 0.4, 0.5, self.metall_m, n=12)
        f.add(g, (0, 4.6, 0), (35, 40, -30))
        f.quader(3.3, 5.8, 0.6, 0.9, 0.9, 0.9, self.hell, 30, 20, 45)
        f.quader(-3.6, 3.0, 1.4, 0.7, 0.7, 0.7, self.hell, 30, 20, 45)
        for s in (-1, 1):
            f.platte([(s * 0.5, -1.4), (s * 2.2, 0.4), (s * 2.0, 2.6), (s * 1.2, 0.8), (s * 0.5, 0.6)], 0.8, self.metall_m, rand=0.6)
        f.achtkant(-1.4, 1.0, 1.8, self.metall_m)
        return f

    def armlinie(self, H, biege, n=4):
        e = (2.6 + biege * 0.55, H * 0.5 - biege * 0.42)
        return [(0, 2.0, 0), (-1.0, 4.6, 0), (-1.0 + biege * 0.05, H * 0.26, 0), (0.9 + biege * 0.25, H * 0.4 - biege * 0.16, 0), (e[0], e[1], 0)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 2.2 - 1.1 * t, lambda t: 1.4 - 0.4 * t, M["huelle"])
        for i in (1, 2):
            p, q = pts[i], pts[i + 1]
            f.balken((p[0] - 0.75, p[1] + 0.4, 0), (q[0] - 0.7, q[1] - 0.4, 0), 0.5, 1.1, self.glut)
        p = pts[2]
        f.platte([(p[0] - 0.4, p[1] - 1.8), (p[0] - 0.4, p[1] + 1.4), (p[0] - 2.6, p[1] + 2.6)], 0.6, self.akzent, rand=0.5)
        f.quader(pts[-1][0], pts[-1][1], 0, 1.4, 1.0, 1.4, self.akzent, rz=-20)
        return f

    def schildform(self, a, v):
        return [(-6.4, 6), (-4.4, 9.8), (2.2, 10.4), (6.2, 8), (6.8, 1), (5.4, -0.4), (5.8, -6), (2.6, -10), (-2.0, -9.4), (-6.0, -6.4)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.1, M["huelle"], rand=1.3, schneide=1.4, z=1.5, profil=prof_flach(1.2, 0.22), randmat=M["huelle_hell"])
        f.quader(0.2, 1.0, 2.2, 6.2, 8.0, 0.9, self.metall_m, rz=-6)
        f.quader(0.2, 1.0, 2.5, 4.6, 6.2, 0.9, M["huelle"], rz=-6)
        f.kasten(-3.6, -4.6, 1.2, 3.4, -4.0, 2.35, self.glut)
        f.quader(0.2, 1.0, 2.6, 1.6, 1.6, 1.2, self.glut, rz=39)
        for x, y in ((-4.6, 7.4), (4.8, 6.4), (4.2, -6.6), (-4.2, -6.2)):
            f.quader(x, y, 2.3, 1.2, 1.2, 0.8, self.akzent)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(4 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.1 + 0.8 * v.random())
            f.quader(s * (B * 0.7 + 0.6 + v.random() * 1.4), y, (v.random() - 0.5) * 2.4, 0.7, 1.4, 0.5, self.akzent if i % 3 else self.hell, 60 * v.random(), 60 * v.random(), 90 * v.random())
        return f


def _teil(f, n):
    t = Form()
    t.k = f.k[-n:]
    return t


# ================================================================ Ertrunkene Stadt

class Tide(Stil):
    name = "TIDE"
    klinge_m, kern_m, metall_m, akzent = M["tuerkis"], M["tuerkis"], M["tuerkis"], M["muschel"]
    griff_m, schaft_m, juwel = M["leder_blau"], M["holz_bleich"], M["perle"]
    glut, hell, riss, rune, flamme, stoff = M["g_perle"], M["g_perle_hell"], M["r_eis"], M["z_eis"], M["f_plasma"], M["stoff_gruen"]

    def _koralle(self, f, p, h, w, b=0.8, z=0.0, tief=2):
        """Kleiner Korallenast ab p."""
        e = (p[0] + h * math.sin(math.radians(w)), p[1] + h * math.cos(math.radians(w)), z)
        f.balken((p[0], p[1], z), e, b, b, M["koralle"])
        f.quader(e[0], e[1], z, b * 1.25, b * 1.25, b * 1.25, M["koralle"], rz=w + 30)
        if tief > 0:
            for d in (-38, 34):
                m = (p[0] + (e[0] - p[0]) * 0.6, p[1] + (e[1] - p[1]) * 0.6)
                q = (m[0] + h * 0.55 * math.sin(math.radians(w + d)), m[1] + h * 0.55 * math.cos(math.radians(w + d)), z)
                f.balken((m[0], m[1], z), q, b * 0.75, b * 0.7, M["koralle"])
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        mitte = lambda y: 0.9 * math.sin(y / L * 5.2) * (0.4 + y / L)
        m = M["tuerkis"].mit(farbe=[mischung(PERLE, L * 0.5, L * 1.02), randfarbe(PERLE, 0.5, 0.12), saum(TUERKIS, 1.1, 0.5, -0.25)])
        p = geschwungen(mitte, lambda t: b * (1.0 - 0.45 * t) * (1 + 0.12 * math.sin(t * 9)), 0, L, 8)
        f.platte(p, 1.0, m, rand=b * 0.55, profil=prof_klinge(b * 0.55))
        # Rueckenflossen
        for i, t in enumerate((0.22, 0.42, 0.6)):
            y = L * t
            x = mitte(y) - b * (1 - 0.45 * t)
            f.platte([(x + 0.6, y - 1.6), (x + 0.6, y + 1.5), (x - 1.9 + 0.3 * i, y + 2.6)], 0.5, M["muschel"], rand=0.5)
        for i, t in enumerate((0.1, 0.24, 0.38)):
            f.quader(mitte(L * t), L * t + 0.6, 0, 0.95 - 0.12 * i, 0.95 - 0.12 * i, 1.35, M["perle"] if a < 4 else self.glut, rz=45)
        self._koralle(f, (b * 0.5, 0.2), 3.0, 48, 0.85)
        if a >= 3:
            self._koralle(f, (-b * 0.5, 0.2), 2.4, -52, 0.8)
        f.kasten(-b * 0.7, -0.6, -0.75, b * 0.7, 0.9, 0.75, M["muschel"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        m = M["tuerkis"].mit(farbe=[mischung(PERLE, L * 0.5, L), randfarbe(PERLE, 0.5, 0.1)])
        p = stationen((0, -0.4, 0.4), (L * 0.2, -b * 0.6, b * 0.8), (L * 0.34, -b, b * 0.9), (L * 0.5, -b * 0.7, b * 0.75), (L * 0.66, -b * 0.75, b * 0.5), (L, 0.2, 0.2))
        f.platte(p, 0.9, m, rand=b * 0.5, profil=prof_klinge(b * 0.5, grat=0.3))
        for s in (-1, 1):
            f.dorn((s * 0.3, 0.2, 0), (s * (b + 1.2), L * 0.34, 0), 1.0, 0.8, M["muschel"])
        self._koralle(f, (0.4, -0.6), 2.6, 60, 0.7, 0.3, 1)
        f.quader(0, 0.6, 0, 1.2, 1.2, 1.5, M["perle"], rz=45)
        f.kasten(-0.8, -1.0, -0.8, 0.8, 0.3, 0.8, M["muschel"])
        return f

    def _muschel(self, x, y, r, t, z=0.0, mat=None):
        f = Form()
        p = [(x - r * 0.28, y - r * 0.5), (x + r * 0.28, y - r * 0.5)] + [(x + r * math.sin(math.radians(w)), y + r * 0.95 * math.cos(math.radians(w))) for w in (98, 70, 42, 14, -14, -42, -70, -98)]
        m = (mat or M["muschel"]).mit(muster=[faecher(x, y - r * 0.5, 8, 0.2, 150)])
        f.platte(p, t, m, rand=r * 0.35, schneide=0.7, z=z, profil=prof_flach(0.6, 0.14))
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            pts = [(s * 0.8, -0.4, 0), (s * B * 0.24, -0.8, 0), (s * B * 0.42, -0.1, 0), (s * B * 0.5, 1.4, 0), (s * B * 0.42, 2.5, 0), (s * B * 0.32, 2.0, 0)]
            f.zug(pts, lambda t: 1.6 - 0.8 * t, 1.2, self.metall_m)
            f.quader(s * B * 0.335, 1.5, 0, 1.0, 1.0, 1.0, M["perle"], rz=45)
        f.add(self._muschel(0, 0.4, 2.3, 1.7))
        f.quader(0, 0.0, 0, 1.3, 1.3, 2.4, M["perle"] if a < 4 else self.glut, rz=45)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.6, 0.2, 1.9, M["muschel"])
        f.kugel(0, -1.8, 0, 1.2, M["perle"] if a < 5 else self.glut, a >= 3)
        for i in range(4):
            w = math.radians(90 * i + 45)
            f.balken((0.8 * math.cos(w), -0.3, 0.8 * math.sin(w)), (1.1 * math.cos(w), -2.0, 1.1 * math.sin(w)), 0.5, 0.5, self.metall_m)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.14), (W * 0.3, -H * 0.1), (W * 0.5, -H * 0.3), (W * 0.42, -H * 0.56), (W * 0.82, -H * 0.5), (W * 1.04, -H * 0.2), (W * 1.06, H * 0.12), (W * 0.9, H * 0.4),
             (W * 0.56, H * 0.6), (W * 0.2, H * 0.56), (W * 0.5, H * 0.44), (W * 0.58, H * 0.26), (W * 0.3, H * 0.14), (-0.3, H * 0.14)]
        m = M["tuerkis"].mit(farbe=[randfarbe(PERLE, 0.5, 0.1), saum(MUSCHEL, 1.4, 0.4)])
        f.platte(p, 1.0, m, rand=1.2, profil=prof_klinge(1.1, schneide=0.1))
        f.quader(W * 0.66, 0, 0, 1.6, 1.6, 1.6, M["perle"], rz=45)
        self._koralle(f, (W * 0.1, H * 0.16), 3.2, 30, 0.8, 0.2)
        f.kasten(-1.0, -H * 0.2, -0.9, 1.0, H * 0.2, 0.9, M["muschel"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        self._koralle(f, (-0.6, 0), 3.4, -80, 1.0)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.4, -H * 0.42, -T * 0.42, B * 0.4, H * 0.42, T * 0.42, M["tuerkis"])
        for s in (-1, 1):
            f.add(self._muschel(0, 0, H * 0.6, 1.4), (s * B * 0.46, 0, 0), (0, 90, 0))
        f.kasten(-B * 0.1, -H * 0.5, -T * 0.5, B * 0.1, H * 0.5, T * 0.5, M["muschel"])
        self._koralle(f, (B * 0.12, H * 0.4), 3.6, 28, 1.0, 0.4)
        self._koralle(f, (-B * 0.18, H * 0.4), 2.8, -32, 0.9, -0.4)
        for z in (-1, 1):
            f.quader(0, 0, z * T * 0.5, 1.8, 1.8, 0.9, M["perle"], rz=45)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.add(self._muschel(0, 2.6, 3.8, 1.2, -0.9))
        f.kugel(0, 3.2, 0.6, 1.5, self.glut)
        for s in (-1, 1):
            f.zug([(s * 0.5, -0.8, 0), (s * 2.6, 0.0, 0), (s * 4.0, 2.0, 0), (s * 3.9, 4.4, 0), (s * 3.0, 5.6, 0)], lambda t: 1.1 - 0.5 * t, 0.9, self.metall_m)
        self._koralle(f, (0.4, -0.8), 2.4, 70, 0.6, 0.6, 1)
        f.kasten(-0.9, -1.6, -0.9, 0.9, 0.2, 0.9, M["muschel"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 6)
        f.zug(pts, lambda t: 1.8 - 0.9 * t, lambda t: 1.3 - 0.4 * t, M["tuerkis"])
        p = pts[2]
        f.platte([(p[0] - 0.4, p[1] - 2.2), (p[0] - 0.2, p[1] + 2.0), (p[0] - 2.4, p[1] + 2.8)], 0.5, M["muschel"], rand=0.5)
        for i in (1, 3, 5):
            f.quader(pts[i][0], pts[i][1], 0, 1.0, 1.0, 1.6, M["perle"], rz=45)
        e = pts[-1]
        f.zug([e, (e[0] + 0.6, e[1] + 1.2, 0), (e[0] + 0.1, e[1] + 2.2, 0), (e[0] - 0.9, e[1] + 2.0, 0)], lambda t: 0.8 - 0.3 * t, 0.8, M["muschel"])
        return f

    def schildform(self, a, v):
        return [(-1.6, -8.4), (1.6, -8.4)] + [(8.2 * math.sin(math.radians(w)), 0.4 + 9.2 * math.cos(math.radians(w))) for w in (112, 90, 66, 42, 20, 0, -20, -42, -66, -90, -112)]

    def schild(self, a, v):
        f = Form()
        m = M["muschel"].mit(muster=[faecher(0, -8.4, 11, 0.2, 150), bogenringe(0, -8.4, 2.6, 0.07)])
        f.platte(self.schildform(a, v), 1.1, m, rand=1.6, schneide=1.3, z=1.5, profil=prof_flach(1.1, 0.16), randmat=m)
        for w, e in ((-40, 12.4), (-20, 15.4), (0, 16.6), (20, 15.4), (40, 12.4)):
            s, c = math.sin(math.radians(w)), math.cos(math.radians(w))
            f.balken((4.0 * s, -8.4 + 4.4 * c, 2.2), (e * s, -8.4 + e * c, 2.1), 0.7, 0.6, M["perle"])
        f.kugel(0, -4.6, 2.4, 1.6, self.glut if a >= 4 else M["perle"])
        f.kasten(-2.2, -9.2, 0.9, 2.2, -7.6, 2.6, M["tuerkis"])
        self._koralle(f, (-3.4, -7.4), 4.0, -46, 1.0, 2.2)
        self._koralle(f, (3.4, -7.4), 3.4, 50, 0.9, 2.2)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(4 + (a - 5) * 3):
            y = y0 + (y1 - y0) * (i + 0.5) / (4 + (a - 5) * 3)
            w = i * 2.1
            r = 0.45 + 0.3 * v.random()
            f.quader(math.cos(w) * (B * 0.85), y, math.sin(w) * B * 0.5, r, r, r, self.hell, 45, 0, 45)
        return f


# ================================================================ Uhrwerkfestung

class Cog(Stil):
    name = "COG"
    klinge_m, kern_m, metall_m, akzent = M["stahl"], M["messing"], M["messing"], M["kupfer"]
    griff_m, schaft_m, juwel = M["leder"], M["kupfer"], M["g_glut"]
    glut, hell, riss, rune, flamme, stoff = M["g_glut"], M["g_glut_hell"], M["r_lava"], M["z_sonne"], M["f_lava"], M["stoff_rot"]

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        st = [(0.4, -b * 0.8, b * 0.8), (L * 0.16, -b * 0.8, b * 0.8), (L * 0.18, -b, b), (L * 0.64, -b * 0.92, b * 0.92), (L * 0.7, -b * 0.5, b * 0.5), (L * 0.75, -b * 0.5, b * 0.5), (L * 0.8, -b * 0.85, b * 0.85), (L, 0, 0)]
        m = M["stahl"].mit(farbe=[saum(MESSING, 0.9, 0.45)])
        f.platte(stationen(*st), 0.95, m, rand=b * 0.5, profil=prof_klinge(b * 0.45, kehle=b * 0.3, kehle_von=L * 0.2, kehle_bis=L * 0.62))
        f.kasten(-0.45, L * 0.2, -0.58, 0.45, L * 0.62, 0.58, M["messing"])
        for i in range(5):
            y = L * (0.26 + 0.08 * i)
            f.kasten(-0.75, y, -0.66, 0.75, y + 0.35, 0.66, M["kupfer"])
        f.zahnrad(0, 2.2, 0, b * 0.95, 1.5, M["messing"], 8, M["kupfer"], 3, n=8)
        f.quader(0, 2.2, 0, 0.8, 0.8, 2.3, self.glut, rz=45)
        f.quader(0, L * 0.725, 0, 1.2, 1.2, 1.1, M["kupfer"], rz=45)
        f.kasten(-b * 0.7, -0.6, -0.8, b * 0.7, 0.9, 0.8, M["messing"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.26, -b * 0.45, b * 0.45), (L * 0.34, -b, b), (L * 0.5, -b * 0.8, b * 0.8), (L, 0, 0))
        f.platte(p, 0.9, M["stahl"].mit(farbe=[saum(MESSING, 0.9, 0.4)]), rand=b * 0.5, profil=prof_klinge(b * 0.5))
        f.zahnrad(0, 1.0, 0, 1.9, 1.2, M["messing"], 8, M["kupfer"], 0, n=8)
        f.quader(0, 1.0, 0, 0.7, 0.7, 1.9, self.glut, rz=45)
        f.kasten(-0.8, -1.4, -0.8, 0.8, 0.2, 0.8, M["kupfer"])
        return f

    def parier(self, B, a, v):
        f = Form()
        f.quader(0, 0, 0, 3.4, 2.2, 2.2, M["messing"])
        f.quader(0, 0, 0, 1.5, 1.1, 2.5, self.glut)
        f.quader(0, 0, 0, 2.2, 1.7, 2.4, M["kupfer"])
        for s in (-1, 1):
            g = Form().achtkant(0, B * 0.3, 1.3, M["kupfer"])
            f.add(g, (s * 1.5, 0, 0), (0, 0, -90 * s))
            g = Form().achtkant(0, 1.0, 1.9, M["messing"])
            f.add(g, (s * B * 0.3, 0, 0), (0, 0, -90 * s))
            f.zahnrad(s * B * 0.5, 0, 0, 1.6, 0.9, M["messing"], 6, M["kupfer"], 0, n=6)
            if a >= 3:
                f.zug([(s * 2.2, 0.4, 0.8), (s * 2.8, 1.7, 0.8), (s * B * 0.36, 1.7, 0.8), (s * B * 0.4, 0.3, 0.8)], 0.5, 0.5, M["kupfer"])
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.9, 0.2, 1.8, M["kupfer"])
        f.zahnrad(0, -2.0, 0, 1.6, 1.0, M["messing"], 8, M["kupfer"], 0, n=8)
        f.quader(0, -2.0, 0, 0.9, 0.9, 1.7, self.glut, rz=45)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(W * 0.2, -H * 0.2), (W * 0.62, -H * 0.5), (W * 0.82, -H * 0.5), (W * 1.04, -H * 0.2), (W * 1.04, H * 0.2), (W * 0.82, H * 0.5), (W * 0.62, H * 0.5), (W * 0.2, H * 0.2)]
        f.platte(p, 1.0, M["stahl"].mit(farbe=[saum(MESSING, 1.0, 0.45)]), rand=1.2, profil=prof_klinge(1.1))
        f.zahnrad(W * 0.36, 0, 0, H * 0.34, 1.5, M["messing"], 10, M["kupfer"], 4, n=10)
        f.quader(W * 0.36, 0, 0, 1.1, 1.1, 2.4, self.glut, rz=45)
        f.kasten(-1.0, -H * 0.22, -0.95, 1.0, H * 0.22, 0.95, M["kupfer"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.add(Form().achtkant(0, 2.6, 1.8, M["messing"]), (-0.8, 0, 0), (0, 0, 90))
        f.add(Form().achtkant(0, 0.8, 1.2, self.glut), (-3.2, 0, 0), (0, 0, 90))
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.22, -H * 0.5, -T * 0.5, B * 0.22, H * 0.5, T * 0.5, M["messing"])
        for s in (-1, 1):
            f.add(Form().achtkant(0, B * 0.2, H * 0.6, M["kupfer"]), (s * B * 0.2, 0, 0), (0, 0, -90 * s))
            f.add(Form().achtkant(0, B * 0.16, H * 1.0, M["stahl"]), (s * B * 0.38, 0, 0), (0, 0, -90 * s))
            f.add(Form().achtkant(0, B * 0.05, H * 1.12, M["messing"]), (s * B * 0.42, 0, 0), (0, 0, -90 * s))
        for z in (-1, 1):
            f.zahnrad(0, 0, z * T * 0.52, H * 0.42, 0.7, M["kupfer"], 8, M["messing"], 4, n=8)
            f.quader(0, 0, z * T * 0.5, H * 0.3, H * 0.3, 1.2, self.glut, rz=45)
        f.add(Form().achtkant(0, 2.4, 1.0, M["kupfer"]), (B * 0.1, H * 0.45, 0))
        f.add(Form().achtkant(0, 0.6, 1.5, M["messing"]), (B * 0.1, H * 0.45 + 2.0, 0))
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.zahnrad(0, 4.2, 0, 3.6, 1.1, M["messing"], 12, False, 0, n=12)
        f.kugel(0, 4.2, 0, 1.5, self.glut)
        f.ring(0, 4.2, 0, 2.2, 0.4, 1.5, M["kupfer"], n=8)
        for w in (0, 120, 240):
            r = math.radians(w + 90)
            f.balken((0.8 * math.cos(r), 4.2 + 0.8 * math.sin(r), 0), (3.0 * math.cos(r), 4.2 + 3.0 * math.sin(r), 0), 0.5, 0.9, M["kupfer"])
        f.achtkant(-1.6, 1.0, 1.9, M["kupfer"])
        f.achtkant(-0.6, 0.0, 2.4, M["messing"])
        return f

    def armlinie(self, H, biege, n=3):
        return [(0, 2.0, 0), (-0.9, H * 0.2, 0), (0.1 + biege * 0.12, H * 0.36 - biege * 0.08, 0), (2.6 + biege * 0.55, H * 0.5 - biege * 0.42, 0)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 1.9 - 0.8 * t, 1.1, M["stahl"], ueber=0.1)
        f.zug([(p[0] - 0.6, p[1], 0) for p in pts], 0.7, 1.4, M["messing"], ueber=0.2)
        for i, r in ((1, 1.7), (2, 1.3)):
            f.zahnrad(pts[i][0], pts[i][1], 0, r, 1.7, M["messing"], 8, M["kupfer"], 0, n=6)
        f.quader(pts[-1][0], pts[-1][1], 0, 1.3, 1.0, 1.4, M["kupfer"], rz=-20)
        return f

    def schildform(self, a, v):
        return kreis(0, 0, 8.6, 12)

    def schild(self, a, v):
        f = Form()
        f.platte(kreis(0, 0, 7.9, 12), 1.0, M["messing"].mit(farbe=[saum(KUPFER, 1.6, 0.6)]), rand=1.6, z=1.4, schneide=1.2, profil=prof_flach(1.1, 0.2))
        for i in range(12):
            w = 30 * i + 15
            f.quader(8.2 * math.cos(math.radians(w)), 8.2 * math.sin(math.radians(w)), 1.4, 1.8, 2.0, 1.1, M["messing"], rz=w)
        f.zahnrad(0, 0, 2.3, 4.6, 0.9, M["kupfer"], 12, False, 4, n=10)
        f.quader(0, 0, 2.2, 2.6, 2.6, 1.4, self.glut, rz=45)
        f.zahnrad(3.6, -4.2, 2.6, 2.0, 0.7, M["stahl"], 8, M["messing"], 0, n=6)
        f.balken((0, 0, 3.2), (0, 5.6, 3.2), 0.6, 0.3, M["dunkelstahl"])
        f.balken((0, 0, 3.4), (-2.6, 2.4, 3.4), 0.7, 0.3, M["dunkelstahl"])
        f.quader(0, 0, 3.3, 1.1, 1.1, 0.8, M["gold"], rz=45)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(2 + (a - 5)):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.2 + 0.25 * i)
            f.zahnrad(s * (B * 0.8 + 0.8), y, 0.4 * s, 1.2, 0.5, M["messing"] if i % 2 else M["kupfer"], 6, False, 0, n=6)
        return f


# ================================================================ Titanengrab

class Tomb(Stil):
    name = "TOMB"
    klinge_m, kern_m, metall_m, akzent = M["sandstein"], M["sandstein"], M["gold"], M["lapis"]
    griff_m, schaft_m, juwel = M["leder"], M["gold"], M["lapis"]
    glut, hell, riss, rune, flamme, stoff = M["g_sonne"], M["g_sonne_hell"], M["r_bernstein"], M["z_sonne"], M["f_sonne"], M["stoff_rot"]

    def _m(self, weit=0.9):
        return M["sandstein"].mit(farbe=[randfarbe(GOLD, weit, 0.05), saum(LAPIS, weit, 0.45, 0.0)])

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        st = [(0, -b * 0.62, b * 0.62), (L * 0.1, -b * 0.5, b * 0.5), (L * 0.22, -b * 0.6, b * 0.6), (L * 0.66, -b * 1.12, b * 1.12), (L * 0.72, -b * 1.3, b * 1.3), (L * 0.76, -b * 1.0, b * 1.0), (L * 0.88, -b * 0.6, b * 0.6), (L, 0, 0)]
        f.platte(stationen(*st), 1.05, self._m(), rand=b * 0.5, profil=prof_klinge(0.8, schneide=0.12))
        if a >= 3:
            f.auflage(-1.0 if b > 2 else -0.8, L * 0.2, 1.0 if b > 2 else 0.8, L * 0.62, 1.2, self.rune if a >= 4 else M["lapis"]) if a >= 4 else f.kasten(-0.4, L * 0.16, -0.6, 0.4, L * 0.64, 0.6, M["lapis"])
        for y in (L * 0.08, L * 0.17):
            f.kasten(-b * 0.66, y, -0.68, b * 0.66, y + 0.55, 0.68, M["gold"])
        f.quader(0, L * 0.72, 0, 1.6, 1.6, 1.24, M["lapis"], rz=45)
        f.quader(0, L * 0.72, 0, 0.8, 0.8, 1.4, self.glut, rz=45)
        f.kasten(-b * 0.75, -0.6, -0.85, b * 0.75, 0.8, 0.85, M["gold"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.18, -b * 0.5, b * 0.5), (L * 0.4, -b, b), (L * 0.46, -b * 0.9, b * 0.9), (L, 0, 0))
        f.platte(p, 1.0, self._m(0.8), rand=b * 0.5, profil=prof_klinge(0.8, schneide=0.1))
        f.quader(0, L * 0.4, 0, 1.2, 1.2, 1.2, M["lapis"], rz=45)
        for s in (-1, 1):
            f.platte([(s * 0.5, -0.6), (s * 2.4, 0.4), (s * 3.0, 2.2), (s * 1.4, 1.4), (s * 0.5, 1.4)], 0.7, M["gold"], rand=0.6)
        f.kasten(-0.8, -1.4, -0.8, 0.8, 1.2, 0.8, M["gold"])
        f.kasten(-0.9, -0.5, -0.9, 0.9, 0.1, 0.9, M["lapis"])
        return f

    def fluegel(self, W, H, s, t=0.8):
        """Goldener Fluegel mit Lapisfedern, Ansatz bei 0/0."""
        f = Form()
        p = [(0, -0.8), (W * 0.5, -H * 0.1), (W, H * 0.42), (W * 1.02, H * 0.75), (W * 0.74, H * 0.6), (W * 0.4, H * 0.42), (0, 1.0)]
        m = M["gold"].mit(farbe=[streifen(LAPIS, 1.5, 0.42, achse=0, schief=0.0)])
        f.platte([(s * x, y) for x, y in p], t, m, rand=0.7, randmat=M["gold"], profil=prof_flach(0.7, 0.2))
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.add(self.fluegel(B * 0.52, 4.2, s), (s * 0.9, 0.2, 0))
        # Skarabaeus
        f.quader(0, 0.2, 0, 2.2, 2.8, 2.0, M["lapis"])
        f.quader(0, 0.2, 0, 2.6, 2.0, 1.7, M["lapis"])
        f.quader(0, 1.8, 0, 1.3, 0.9, 1.5, M["gold"])
        f.kasten(-0.12, -1.2, -1.06, 0.12, 1.4, 1.06, M["gold"])
        f.quader(0, 0.9, 0, 2.3, 0.25, 2.1, M["gold"])
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.9, 0.2, 2.0, M["gold"])
        f.quader(0, -1.6, 0, 1.6, 1.6, 1.6, M["lapis"], rx=35, rz=45)
        f.quader(0, -2.6, 0, 0.8, 0.8, 0.8, M["gold"], rx=35, rz=45)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(0, -H * 0.5), (W * 0.35, -H * 0.36), (W * 0.62, -H * 0.5), (W * 0.9, -H * 0.4), (W * 1.04, 0), (W * 0.9, H * 0.4), (W * 0.62, H * 0.5), (W * 0.35, H * 0.36), (0, H * 0.5), (0, H * 0.2), (W * 0.3, H * 0.14), (W * 0.3, -H * 0.14), (0, -H * 0.2)]
        f.platte(p, 1.1, self._m(1.1), rand=1.2, profil=prof_klinge(1.0, schneide=0.1))
        f.quader(W * 0.62, 0, 0, 2.0, 2.0, 1.35, M["lapis"], rz=45)
        f.quader(W * 0.62, 0, 0, 1.0, 1.0, 1.5, self.glut, rz=45)
        for y in (-H * 0.46, -H * 0.2, H * 0.2, H * 0.46):
            f.kasten(-0.95, y - 0.4, -0.95, 0.95, y + 0.4, 0.95, M["gold"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.quader(-1.6, 0, 0, 1.6, 2.4, 1.6, M["gold"])
        f.quader(-2.6, 0, 0, 1.7, 1.7, 1.2, M["lapis"], rz=45)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B / 2, -H / 2, -T / 2, B / 2, H / 2, T / 2, M["sandstein"])
        for x in (-B * 0.42, B * 0.42):
            f.kasten(x - 0.8, -H * 0.54, -T * 0.54, x + 0.8, H * 0.54, T * 0.54, M["gold"])
        f.kasten(-0.9, -H * 0.56, -T * 0.56, 0.9, H * 0.56, T * 0.56, M["lapis"])
        for z in (-1, 1):
            f.quader(0, 0, z * T * 0.5, 2.4, 2.4, 1.0, M["gold"], rz=45)
            f.quader(0, 0, z * T * 0.52, 1.3, 1.3, 1.2, self.glut, rz=45)
        for s in (-1, 1):
            f.auflage(s * B * 0.22 - 1.0, -H * 0.4, s * B * 0.22 + 1.0, H * 0.4, T + 0.1, self.rune)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.kugel(0, 4.6, 0, 1.9, self.glut)
        f.ring(0, 4.6, 0, 2.7, 0.7, 1.0, M["gold"], n=12)
        for s in (-1, 1):
            f.add(self.fluegel(4.4, 4.4, s, 0.7), (s * 0.8, 1.0, 0))
        f.kasten(-1.0, -1.6, -1.0, 1.0, 1.2, 1.0, M["gold"])
        f.kasten(-1.1, -0.6, -1.1, 1.1, 0.2, 1.1, M["lapis"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 6)
        f.zug(pts, lambda t: 1.8 - 0.8 * t, lambda t: 1.3 - 0.3 * t, M["gold"])
        for i in (1, 2, 3, 4):
            p, q = pts[i], pts[i + 1]
            f.balken((p[0], p[1] + 0.2, 0), (q[0], q[1] - 0.8, 0), 1.0 - 0.1 * i, 1.6 - 0.1 * i, M["lapis"])
        e = pts[-1]
        f.quader(e[0], e[1] + 0.3, 0, 1.4, 1.4, 1.2, M["gold"], rz=45)
        f.platte([(pts[1][0] - 0.4, pts[1][1] - 1.2), (pts[2][0] - 0.2, pts[2][1] + 1.2), (pts[2][0] - 2.6, pts[2][1] + 2.4)], 0.6, M["gold"], rand=0.5)
        return f

    def schildform(self, a, v):
        return [(-6.2, -10), (6.2, -10), (6.8, 3), (5.6, 7.4), (3.2, 10), (0, 10.8), (-3.2, 10), (-5.6, 7.4), (-6.8, 3)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.1, M["sandstein"], rand=1.4, schneide=1.45, z=1.5, profil=prof_flach(1.2, 0.2), randmat=M["gold"])
        f.kugel(0, 5.4, 2.0, 1.7, self.glut)
        f.ring(0, 5.4, 2.1, 2.5, 0.6, 0.9, M["gold"], n=10)
        for s in (-1, 1):
            f.add(self.fluegel(4.4, 4.0, s, 0.7), (s * 0.8, 2.0, 2.4))
        for y in (-1.4, -4.2, -7.0):
            f.kasten(-4.6, y - 0.4, 1.2, 4.6, y + 0.4, 2.35, M["lapis"])
            f.quader(0, y, 2.2, 1.3, 1.3, 0.9, M["gold"], rz=45)
        return f

    def aura(self, f, y0, y1, B, a, v):
        n = 4 + (a - 5) * 2
        for i in range(n):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (i + 0.5) / n
            f.quader(s * (B * 0.75 + 0.9), y, 0.2 * s, 1.1, 1.5, 0.35, M["gold"] if i % 3 else M["lapis"], 0, 30 * s, 12 * s)
            f.quader(s * (B * 0.75 + 0.9), y, 0.2 * s, 0.4, 0.8, 0.5, self.glut, 0, 30 * s, 12 * s)
        return f


# ================================================================ Goblinhoehle

class Goblin(Stil):
    name = "GOBLIN"
    klinge_m, kern_m, metall_m, akzent = M["schrott"], M["schrott"], M["rost"], M["knochen"]
    griff_m, schaft_m, juwel = M["leder"], M["holz_dunkel"], M["g_gruen"]
    glut, hell, riss, rune, flamme, stoff = M["g_gruen"], M["g_gruen_hell"], M["r_gift"], M["z_gift"], M["f_gift"], M["stoff_gruen"]

    def _m(self):
        return M["schrott"].mit(farbe=[randfarbe(EISEN, 0.5, 0.18)])

    def _schraube(self, f, x, y, z, r=0.7, t=0.5):
        f.quader(x, y, z, r, r, t, M["eisen"], rz=20)
        f.quader(x, y, z, r, r, t * 0.92, M["eisen"], rz=65)
        return f

    def _zahn(self, f, p0, p1, b=1.0):
        f.dorn(p0, p1, b, b * 0.8, M["knochen"])
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = [(-b * 0.5, 0), (b * 0.7, 0), (b * 1.0, L * 0.2), (b * 0.85, L * 0.34), (b * 1.25, L * 0.4), (b * 1.35, L * 0.66), (b * 1.0, L * 0.72), (b * 1.25, L * 0.8), (b * 0.7, L), (-b * 0.2, L * 0.9), (-b * 0.75, L * 0.88), (-b * 0.8, L * 0.5), (-b * 0.55, L * 0.45), (-b * 0.7, L * 0.16)]
        f.platte(p, 1.0, self._m(), rand=b * 0.5, profil=prof_klinge(b * 0.55))
        # Flicken mit Schrauben
        f.quader(b * 0.25, L * 0.58, 0, b * 1.5, L * 0.16, 1.4, M["rost"].mit(muster=[nieten(2.0)]), rz=-9)
        f.quader(-b * 0.05, L * 0.24, 0, b * 1.1, L * 0.12, 1.36, M["eisen"], rz=7)
        for x, y in ((b * 0.75, L * 0.6), (-b * 0.25, L * 0.55), (b * 0.2, L * 0.25)):
            self._schraube(f, x, y, 0, 0.75, 1.75)
        # Saegezaehne am Ruecken
        for i in range(4):
            y = L * (0.5 + 0.1 * i)
            self._zahn(f, (-b * 0.6, y, 0), (-b * 1.35, y + 1.1, 0), 1.2)
        f.kasten(-b * 0.75, -0.5, -0.75, b * 0.85, 1.6, 0.75, M["leder"])
        if a >= 3:
            f.quader(b * 0.6, L * 0.82, 0, 0.7, 2.6, 1.2, self.glut, rz=14)
            f.quader(b * 0.6, L * 0.4, 0, 0.5, 1.8, 1.16, self.glut, rz=-30)
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = [(-0.6, 0), (0.5, 0), (b * 0.8, L * 0.3), (b * 0.5, L * 0.36), (b, L * 0.5), (0.2, L), (-b * 0.5, L * 0.62), (-b * 0.9, L * 0.3)]
        f.platte(p, 0.9, self._m(), rand=b * 0.5, profil=prof_klinge(b * 0.5))
        self._schraube(f, 0, L * 0.34, 0, 0.8, 1.5)
        for s in (-1, 1):
            self._zahn(f, (s * 0.5, -0.6, 0), (s * 2.6, 1.6, 0), 1.0)
        f.kasten(-0.85, -2.0, -0.85, 0.85, 0.6, 0.85, M["leder"])
        return f

    def parier(self, B, a, v):
        f = Form()
        f.balken((-B * 0.46, 0.8, 0), (B * 0.44, -0.6, 0), 1.3, 1.3, M["rost"])
        f.quader(0, 0.1, 0, 2.6, 2.0, 1.9, M["schrott"].mit(muster=[nieten(1.6)]), rz=-6)
        self._zahn(f, (-B * 0.42, 0.8, 0), (-B * 0.5, 3.2, 0), 1.1)
        self._zahn(f, (B * 0.4, -0.4, 0), (B * 0.52, 2.0, 0), 1.1)
        self._zahn(f, (B * 0.24, -0.6, 0), (B * 0.3, -2.4, 0), 0.9)
        self._schraube(f, 0, 0.1, 0, 1.1, 2.4)
        if a >= 3:
            f.quader(0, 0.1, 0, 0.7, 0.7, 2.7, self.glut, rz=40)
        return f

    def knauf(self, a, v):
        f = Form()
        f.kasten(-0.9, -0.8, -0.9, 0.9, 0.2, 0.9, M["rost"])
        self._zahn(f, (0, -0.6, 0), (0.5, -3.4, 0), 1.5)
        f.quader(-0.6, -1.0, 0.3, 0.5, 2.0, 0.3, M["leder_glatt"], rz=-18)
        return f

    def griff(self, y0, y1, a=1, b=1.5):
        f = Form()
        f.achtkant(y0, y1, b, M["holz_dunkel"])
        f.kasten(-b * 0.6, y0 + 1.0, -b * 0.6, b * 0.6, y1 - 1.2, b * 0.6, M["leder"])
        return f

    def schaft(self, y0, y1, a, v, b=1.2, griff=(-3, 3)):
        f = Form()
        m = (y0 + y1) / 2
        f.balken((0.15, y0, 0), (-0.15, m + 0.4, 0), b, b, M["holz_dunkel"])
        f.balken((-0.15, m, 0), (0, y1, 0), b * 0.94, b * 0.94, M["holz_dunkel"])
        f.kasten(-b * 0.62, griff[0], -b * 0.62, b * 0.62, griff[1], b * 0.62, M["leder"])
        f.kasten(-b * 0.7, y1 - 4.4, -b * 0.7, b * 0.7, y1 - 3.0, b * 0.7, M["leder"])
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.6, -H * 0.2), (W * 0.4, -H * 0.3), (W * 0.6, -H * 0.56), (W * 0.9, -H * 0.4), (W * 0.82, -H * 0.28), (W * 1.06, -H * 0.16), (W * 0.94, 0), (W * 1.1, H * 0.16), (W * 0.9, H * 0.3), (W * 0.96, H * 0.46), (W * 0.5, H * 0.4), (W * 0.3, H * 0.24), (-0.6, H * 0.2)]
        f.platte(p, 1.1, self._m(), rand=1.2, profil=prof_klinge(1.0))
        f.quader(W * 0.45, 0, 0, W * 0.36, H * 0.34, 1.5, M["rost"].mit(muster=[nieten(2)]), rz=12)
        self._schraube(f, W * 0.32, -0.6, 0, 0.8, 1.9)
        self._schraube(f, W * 0.56, 0.8, 0, 0.8, 1.9)
        f.kasten(-1.0, -H * 0.24, -0.95, 0.9, H * 0.24, 0.95, M["leder"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        for y in (-1.2, 0.4, 1.8):
            self._zahn(f, (-0.6, y, 0), (-3.0, y + 0.5, 0), 1.2)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.42, -H * 0.46, -T * 0.46, B * 0.42, H * 0.46, T * 0.46, M["holz_dunkel"])
        f.quader(0, 0.3, 0, B * 0.7, H * 0.5, T * 1.04, M["schrott"].mit(muster=[nieten(2)]), rz=4)
        f.kasten(-B * 0.5, -H * 0.36, -T * 0.36, B * 0.5, H * 0.36, T * 0.36, M["rost"])
        for i, (x, y) in enumerate(((-1, 0.5), (-1, -0.3), (1, 0.3), (1, -0.5))):
            self._zahn(f, (x * B * 0.4, y * H * 0.5, 0), (x * (B * 0.5 + 2.2), y * H * 0.6 + 0.4, 0.4), 1.4)
        for z in (-1, 1):
            self._zahn(f, (0.8 * z, -0.4, z * T * 0.44), (1.0 * z, -0.2, z * (T * 0.5 + 1.9)), 1.2)
        self._zahn(f, (-1.0, H * 0.4, 0), (-1.4, H * 0.5 + 2.4, 0), 1.3)
        self._zahn(f, (1.2, H * 0.4, 0), (2.0, H * 0.5 + 1.8, 0), 1.2)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.schaedel(0, 3.2, 0.2, 1.7, M["knochen"], self.glut, M["holz_dunkel"])
        for s in (-1, 1):
            f.zug([(s * 1.4, 4.2, 0), (s * 3.2, 4.8, 0), (s * 4.0, 6.4, 0)], lambda t: 1.1 - 0.6 * t, 0.9, M["knochen"])
            f.quader(s * 1.6, 0.4, 0.4, 0.5, 2.4, 0.3, M["leder_glatt"], rz=s * 16)
        f.flamme(0, 5.4, 0, 2.6, 3.4, self.flamme)
        f.kasten(-1.1, -1.4, -1.1, 1.1, 1.0, 1.1, M["leder"])
        return f

    def armlinie(self, H, biege, n=4):
        return [(0, 2.0, 0), (-1.2, 4.4, 0), (0.1, H * 0.24, 0), (0.2 + biege * 0.2, H * 0.38 - biege * 0.12, 0), (2.6 + biege * 0.55, H * 0.5 - biege * 0.42, 0)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 1.6 - 0.6 * t, 1.2, M["holz_dunkel"])
        f.quader(pts[2][0], pts[2][1], 0, 1.8, 2.0, 1.6, M["leder"], rz=8)
        self._zahn(f, (pts[1][0] - 0.3, pts[1][1], 0), (pts[1][0] - 2.4, pts[1][1] + 1.2, 0), 1.0)
        self._zahn(f, (pts[3][0] - 0.3, pts[3][1], 0), (pts[3][0] - 1.8, pts[3][1] + 1.4, 0), 0.9)
        f.quader(pts[-1][0], pts[-1][1], 0, 1.1, 0.9, 1.2, M["rost"], rz=30)
        return f

    def schildform(self, a, v):
        return [(-6.6, 7), (-5, 9.4), (-1.6, 8.4), (1, 10), (5.4, 8.2), (6.4, 4), (5.6, 0), (6.8, -4.4), (3.4, -9.6), (-0.6, -8.4), (-4.4, -9.8), (-6.4, -5), (-5.8, 0)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.0, M["holz_dunkel"], rand=1.3, schneide=1.4, z=1.5, profil=prof_flach(1.0, 0.2), randmat=M["schrott"])
        f.quader(-2.4, 3.4, 2.2, 6.0, 5.6, 0.9, M["schrott"].mit(muster=[nieten(2.2)]), rz=12)
        f.quader(2.0, -3.4, 2.3, 5.4, 6.4, 0.9, M["rost"].mit(muster=[nieten(2.2)]), rz=-8)
        f.quader(2.6, 4.2, 2.1, 3.4, 4.0, 0.8, M["eisen"], rz=-14)
        self._zahn(f, (0, 0.4, 2.4), (0.4, 1.0, 5.2), 2.0)
        for x, y in ((-5, 8), (5, 7), (5.4, -5), (-4.6, -8.6)):
            self._zahn(f, (x, y, 1.6), (x * 1.5, y * 1.28, 2.2), 1.3)
        f.quader(-1.6, -4.6, 2.2, 1.6, 1.6, 1.0, self.glut, rz=20)
        f.quader(-1.6, -4.6, 2.2, 2.4, 2.4, 0.7, M["eisen"], rz=20)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(3 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.1 + 0.8 * v.random())
            f.quader(s * (B * 0.8 + v.random()), y, 0.4 * s, 0.6, 0.6, 0.6, self.hell, 45, 0, 45 * v.random())
        f.flamme(0.2, y1 - 1.5, 0, 3.0, 4.0, self.flamme)
        return f
