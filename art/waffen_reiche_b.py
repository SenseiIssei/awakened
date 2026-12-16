"""Formensprache der Reiche, Teil 2: Spinnenhoehle, Krypta, Eispalast, Ameisennest, Daemonenschloss, Leere und reichlose Stuecke."""
from waffen_stil import *  # noqa: F401,F403
from waffen_stil import Stil, stationen, geschwungen, kreis, punkte_bogen, bezier, spiegeln
from waffen_kern import Form, prof_flach, prof_klinge
import math

import numpy as np


# ================================================================ Spinnenhoehle

class Spider(Stil):
    name = "SPIDER"
    klinge_m, kern_m, metall_m, akzent = M["chitin_sp"], M["chitin_sp"], M["chitin_sp"], M["seide"]
    griff_m, schaft_m, juwel = M["seide"].mit(muster=[wickel(1.6, 0.2, True)]), M["chitin_sp"], M["g_gift"]
    glut, hell, riss, rune, flamme, stoff = M["g_gift"], M["g_gift_hell"], M["r_gift"], M["z_gift"], M["f_gift"], M["stoff_lila"]

    def _m(self):
        return M["chitin_sp"].mit(farbe=[randfarbe(CHITIN_SP, 0.5, 0.42)], basis=0.4)

    def _fang(self, L, B, biege, dreh=1):
        b = B / 2
        mitte = lambda y: dreh * biege * (math.sin(y / L * math.pi * 0.9) * 0.8 - (y / L) ** 2 * 0.2)
        return geschwungen(mitte, lambda t: b * (1 - 0.75 * t ** 1.3), 0, L, 7), mitte

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        p, mitte = self._fang(L, B, 1.9)
        f.platte(p, 1.1, self._m(), rand=b * 0.55, profil=prof_klinge(b * 0.55))
        n = 5
        for i in range(n):
            t0, t1 = 0.1 + 0.66 * i / n, 0.1 + 0.66 * (i + 0.86) / n
            f.balken((mitte(L * t0), L * t0, 0), (mitte(L * t1), L * t1, 0), 0.62 - 0.08 * i, 1.3, self.glut)
        # Nebenfang
        q, m2 = self._fang(L * 0.5, B * 0.5, 1.2, -1)
        f.add(Form().platte(q, 0.8, self._m(), rand=b * 0.4, profil=prof_klinge(b * 0.35)), (-b * 0.85, 0.2, 0), (0, 0, 12))
        for i in range(3):
            y = L * (0.16 + 0.14 * i)
            x = mitte(y) + b * (1 - 0.75 * (y / L) ** 1.3)
            f.dorn((x - 0.5, y, 0), (x + 1.3, y + 1.4, 0), 0.8, 0.6, self.metall_m, n=2)
        f.kasten(-b * 0.85, -0.6, -0.85, b * 0.85, 1.3, 0.85, M["seide"].mit(muster=[wickel(1.1, 0.16)]))
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        for s in (-1, 1):
            q, m2 = self._fang(L * (1.0 if s > 0 else 0.8), B * 0.62, 1.1, s)
            f.add(Form().platte(q, 0.8, self._m(), rand=b * 0.4, profil=prof_klinge(b * 0.35)), (s * b * 0.34, 0, 0), (0, 0, -s * 4))
            f.bein((s * 0.5, -0.4), (s * 2.6, 1.6), (s * 3.4, -2.0), 0.6, self.metall_m, 0.4)
        f.quader(0, 1.4, 0, 1.2, 2.6, 1.2, self.glut, rz=45)
        f.kasten(-0.9, -1.6, -0.9, 0.9, 0.6, 0.9, M["seide"].mit(muster=[wickel(1.0, 0.16)]))
        return f

    def parier(self, B, a, v):
        f = Form()
        f.kugel(0, 0, 0, 1.4, self.metall_m, a >= 3)
        n = 3 if a >= 3 else 2
        for s in (-1, 1):
            for i in range(n):
                w = 52 - 44 * i if n == 3 else 34 - 52 * i
                c, si = math.cos(math.radians(w)), math.sin(math.radians(w))
                r1, r2 = B * 0.27, B * 0.5
                f.bein((s * 0.8, 0.2 * i - 0.2), (s * r1 * c, r1 * si + 1.0), (s * r2 * math.cos(math.radians(w * 0.6 - 20)), r2 * math.sin(math.radians(w * 0.6 - 20))), 0.8, self.metall_m, 0.5 * (1 - i))
        for x, y in ((-0.5, 0.35), (0.5, 0.35), (-0.25, -0.35), (0.25, -0.35)):
            f.quader(x, y, 0, 0.5, 0.5, 3.0, self.hell, rz=45)
        return f

    def knauf(self, a, v):
        f = Form()
        f.kasten(-0.8, -0.7, -0.8, 0.8, 0.2, 0.8, self.metall_m)
        f.kugel(0, -2.2, 0, 1.5, self.metall_m, a >= 2)
        f.quader(0, -1.8, 0, 0.7, 0.7, 3.2, self.glut, rz=45)
        f.quader(0, -2.6, 0, 0.7, 0.7, 3.16, self.glut, rz=45)
        f.dorn((0, -3.4, 0), (0, -4.8, 0), 0.7, 0.7, self.metall_m, n=2)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        o = [(-0.3, -0.4), (W * 0.4, H * 0.12), (W * 0.9, H * 0.02), (W * 1.12, -H * 0.5), (W * 1.16, H * 0.12), (W * 0.96, H * 0.4), (W * 0.5, H * 0.46), (-0.3, H * 0.24)]
        f.platte(o, 1.1, self._m(), rand=1.2, profil=prof_klinge(1.0))
        u = [(-0.3, -H * 0.24), (W * 0.36, -H * 0.2), (W * 0.62, -H * 0.1), (W * 0.82, -H * 0.5), (W * 0.5, -H * 0.4), (-0.3, -H * 0.42)]
        f.platte(u, 0.9, self._m(), rand=1.0, profil=prof_klinge(0.9))
        f.balken((W * 0.2, H * 0.22, 0), (W * 0.86, H * 0.24, 0), 0.7, 1.34, self.glut)
        f.balken((W * 0.86, H * 0.26, 0), (W * 1.06, H * 0.02, 0), 0.5, 1.3, self.glut)
        f.kasten(-1.0, -H * 0.44, -0.95, 1.0, H * 0.3, 0.95, M["seide"].mit(muster=[wickel(1.2, 0.16)]))
        return f

    def ruecken(self, H, a, v):
        f = Form()
        for i, y in enumerate((1.6, 0, -1.6)):
            f.bein((-0.6, y * 0.6), (-2.6, y + 1.2), (-4.0, y - 1.6 + 0.6 * i), 0.8, self.metall_m, 0.4 * (1 - i))
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kugel(0, 0, 0, H * 0.52, self.metall_m)
        f.kugel(0, H * 0.5, 0.3, H * 0.28, self.metall_m, False)
        f.quader(0, 0.7, 0, 1.6, 1.6, H * 1.1, self.glut, rz=45)
        f.quader(0, -0.9, 0, 1.6, 1.6, H * 1.08, self.glut, rz=45)
        for s in (-1, 1):
            for i in range(4):
                w = 60 - 34 * i
                c, si = math.cos(math.radians(w)), math.sin(math.radians(w))
                f.bein((s * H * 0.36 * c, H * 0.36 * si), (s * B * 0.56 * c + s * 0.6, B * 0.5 * si + 1.2), (s * B * 0.66, B * 0.5 * si - 2.2), 0.9, self.metall_m, 1.2 - 0.8 * i)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.ring(0, 4.2, 0, 3.4, 0.7, 0.9, self.metall_m, n=8)
        for i in range(4):
            f.quader(0, 4.2, 0, 0.18, 6.4, 0.2 + 0.03 * i, M["seide"], rz=45 * i + 22)
        for r in (1.2, 2.2):
            f.ring(0, 4.2, 0, r, 0.18, 0.3, M["seide"], n=8, versatz=0)
        f.kugel(0, 4.2, 0, 1.0, self.glut, False)
        for s in (-1, 1):
            f.bein((s * 0.5, -0.8), (s * 3.4, 1.2), (s * 4.6, -2.0), 0.8, self.metall_m, 0.6)
            f.bein((s * 2.6, 6.2), (s * 4.6, 7.6), (s * 5.6, 5.0), 0.7, self.metall_m, -0.4)
        f.kasten(-1.0, -1.6, -1.0, 1.0, 1.2, 1.0, M["seide"].mit(muster=[wickel(1.1, 0.16)]))
        return f

    def armlinie(self, H, biege, n=3):
        return [(0, 2.0, 0), (-2.2, H * 0.22, 0), (-0.4 + biege * 0.15, H * 0.4 - biege * 0.12, 0), (2.6 + biege * 0.55, H * 0.5 - biege * 0.42, 0)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 1.6 - 0.9 * t, lambda t: 1.4 - 0.6 * t, self.metall_m)
        for i in (1, 2):
            f.quader(pts[i][0], pts[i][1], 0, 1.7 - 0.3 * i, 1.7 - 0.3 * i, 1.5 - 0.2 * i, self.metall_m, rz=45)
            f.quader(pts[i][0] - 0.1, pts[i][1], 0, 0.6, 0.6, 1.8 - 0.2 * i, self.glut, rz=45)
            f.dorn((pts[i][0] - 0.4, pts[i][1], 0), (pts[i][0] - 2.0, pts[i][1] + 1.0, 0), 0.9, 0.7, self.metall_m, n=2)
        f.bein((-0.4, 2.6), (-2.8, 3.6), (-3.8, 1.2), 0.6, self.metall_m, 0.5)
        return f

    def schildform(self, a, v):
        return [(-4.4, 8.8), (0, 10.6), (4.4, 8.8), (7.0, 4), (6.6, -2), (3.6, -7.4), (0, -11.4), (-3.6, -7.4), (-6.6, -2), (-7.0, 4)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.2, self._m(), rand=1.6, schneide=1.3, z=1.5, profil=prof_flach(1.2, 0.2))
        for i in range(4):
            f.quader(0, 0.6, 2.1, 0.3, 15 - 1.5 * abs(i - 2), 0.5 + 0.04 * i, M["seide"], rz=45 * i + 10)
        for r in (2.6, 4.6):
            f.ring(0, 0.6, 2.1, r, 0.28, 0.5, M["seide"], n=8, versatz=10)
        f.kugel(0, 0.6, 2.4, 1.7, self.metall_m)
        f.quader(0, 0.6, 3.2, 1.2, 1.2, 2.4, self.glut, rz=45)
        for s in (-1, 1):
            for i in range(3):
                f.bein((s * 5.4, 5.2 - 4 * i), (s * 7.6, 7.2 - 4 * i), (s * 8.8, 3.6 - 4 * i), 0.9, self.metall_m, 1.8)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(3 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.2 + 0.6 * v.random())
            f.balken((s * B * 0.5, y, 0), (s * (B * 0.62 + 0.4), y - 1.8, 0.2), 0.2, 0.2, M["seide"])
            f.quader(s * (B * 0.62 + 0.4), y - 2.2, 0.2, 0.6, 0.9, 0.6, self.hell, rz=45)
        return f


# ================================================================ Vergessene Krypta

class Crypt(Stil):
    name = "CRYPT"
    klinge_m, kern_m, metall_m, akzent = M["grabeisen"], M["grabeisen"], M["grabeisen"], M["knochen"]
    griff_m, schaft_m, juwel = M["leder_dunkel"], M["holz_dunkel"], M["g_geist"]
    glut, hell, riss, rune, flamme, stoff = M["g_geist"], M["g_geist_hell"], M["r_geist"], M["z_geist"], M["f_geist"], M["stoff_lila"]

    def _m(self):
        return M["grabeisen"].mit(farbe=[randfarbe(GRABEISEN, 0.55, 0.3), flecken(TANG, 0.8, 2.4)])

    def _wirbel(self, f, x, y, g=1.0, z=0.0):
        f.quader(x, y, z, 1.3 * g, 1.1 * g, 1.5 * g, M["knochen"])
        f.quader(x, y, z, 0.8 * g, 1.3 * g, 1.2 * g, M["knochen"], rz=45)
        for s in (-1, 1):
            f.dorn((x + s * 0.4 * g, y, z), (x + s * 1.7 * g, y + 0.5 * g, z), 0.7 * g, 0.6 * g, M["knochen"], n=2)
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = [(-b * 0.8, 0), (b * 0.8, 0), (b, L * 0.1), (b * 0.86, L * 0.3), (b * 0.98, L * 0.36), (b * 0.7, L * 0.42), (b * 0.92, L * 0.5), (b * 0.84, L * 0.74), (b * 0.3, L * 0.88), (0, L), (-b * 0.5, L * 0.9), (-b * 0.8, L * 0.7), (-b * 0.62, L * 0.62), (-b * 0.9, L * 0.56), (-b * 0.86, L * 0.24), (-b, L * 0.12)]
        f.platte(p, 1.0, self._m(), rand=b * 0.5, profil=prof_klinge(b * 0.5))
        f.kasten(-0.3, 0.6, -0.62, 0.3, L * 0.76, 0.62, self.glut)
        n = 5 if L > 16 else 3
        for i in range(n):
            self._wirbel(f, 0, 1.8 + (L * 0.62) * i / (n - 1), 1.05 - 0.4 * i / n)
        f.kasten(-b * 0.75, -0.6, -0.85, b * 0.75, 0.9, 0.85, M["knochen"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = stationen((0, -0.5, 0.5), (L * 0.22, -b, b), (L * 0.36, -b * 0.6, b * 0.7), (L * 0.6, -b * 0.6, b * 0.5), (L, 0, 0))
        f.platte(p, 0.9, self._m(), rand=b * 0.5, profil=prof_klinge(b * 0.5))
        self._wirbel(f, 0, 0.6, 1.0)
        self._wirbel(f, 0, 2.4, 0.8)
        f.kasten(-0.9, -1.4, -0.9, 0.9, 0.0, 0.9, M["knochen"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.zug([(s * 0.8, 0, 0), (s * B * 0.3, -0.5, 0), (s * B * 0.46, 0.5, 0), (s * B * 0.5, 2.4, 0)], lambda t: 1.4 - 0.6 * t, 1.2, M["knochen"])
            f.zug([(s * 0.8, 0.9, 0), (s * B * 0.22, 0.9, 0), (s * B * 0.32, 2.0, 0), (s * B * 0.32, 3.2, 0)], lambda t: 1.0 - 0.4 * t, 0.9, M["knochen"])
            if a >= 4:
                f.dorn((s * B * 0.34, -0.5, 0), (s * B * 0.42, -2.4, 0), 0.9, 0.8, self.metall_m, n=2)
        f.schaedel(0, 0.1, 0.35, 1.35, M["knochen"], self.hell, M["holz_dunkel"])
        return f

    def knauf(self, a, v):
        f = Form()
        f.kasten(-0.75, -0.8, -0.75, 0.75, 0.2, 0.75, self.metall_m)
        for s in (-1, 1):
            f.quader(s * 0.55, -1.5, 0, 1.2, 1.3, 1.3, M["knochen"], rz=s * 20)
        f.quader(0, -1.2, 0, 1.0, 1.0, 1.7, M["knochen"])
        if a >= 3:
            f.quader(0, -2.6, 0, 0.8, 0.8, 0.8, self.hell, 35, 0, 45)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.14), (W * 0.4, -H * 0.2), (W * 0.64, -H * 0.5), (W * 0.9, -H * 0.5), (W * 0.84, -H * 0.36), (W * 1.04, -H * 0.2), (W * 1.04, H * 0.1), (W * 0.92, H * 0.16), (W * 1.0, H * 0.4), (W * 0.7, H * 0.52), (W * 0.4, H * 0.2), (-0.3, H * 0.14)]
        f.platte(p, 1.1, self._m(), rand=1.2, profil=prof_klinge(1.0))
        for i in range(3):
            self._wirbel(f, 0.6 + W * 0.2 * i, 0, 1.0 - 0.1 * i)
        f.schaedel(0, 0, 0.6, 1.3, M["knochen"], self.hell, M["holz_dunkel"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        for y in (0.9, -0.9):
            f.zug([(-0.5, y, 0), (-2.2, y * 1.4, 0), (-3.2, y * 0.6 - 1.0, 0)], lambda t: 0.9 - 0.4 * t, 0.8, M["knochen"])
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.46, -H * 0.36, -T * 0.4, B * 0.46, H * 0.36, T * 0.4, M["stein"])
        for s in (-1, 1):
            f.kasten(s * B * 0.5 - 0.8, -H * 0.5, -T * 0.5, s * B * 0.5 + 0.8, H * 0.5, T * 0.5, self.metall_m)
            f.quader(s * B * 0.26, 0, 0, 0.8, H * 0.82, T * 0.9, M["knochen"])
        for z in (-1, 1):
            f.add(Form().schaedel(0, 0, 0, 1.6, M["knochen"], self.hell, M["holz_dunkel"]), (0, 0.2, z * T * 0.42), (0, 0 if z > 0 else 180, 0))
        f.flamme(0, H * 0.34, 0, 3.0, 3.6, self.flamme)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.schaedel(0, 2.2, 0.2, 1.6, M["knochen"], self.hell, M["holz_dunkel"])
        for s in (-1, 1):
            for z in (-0.9, 0.9):
                f.zug([(s * 0.6, -0.4, z * 0.5), (s * 2.8, 1.4, z), (s * 3.0, 3.8, z), (s * 1.4, 6.0, z * 0.6)], lambda t: 0.9 - 0.3 * t, 0.8, M["knochen"])
        f.flamme(0, 3.4, 0, 3.0, 4.4, self.flamme)
        self._wirbel(f, 0, -0.6, 1.0)
        f.kasten(-0.9, -2.2, -0.9, 0.9, -1.0, 0.9, self.metall_m)
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 4)
        f.zug(pts, lambda t: 1.5 - 0.7 * t, lambda t: 1.3 - 0.5 * t, M["knochen"])
        for i in (1, 2, 3):
            f.quader(pts[i][0], pts[i][1], 0, 1.7 - 0.25 * i, 1.4, 1.6 - 0.25 * i, M["knochen"], rz=30)
        f.dorn((pts[1][0], pts[1][1], 0), (pts[1][0] - 2.2, pts[1][1] + 1.0, 0), 0.9, 0.8, M["knochen"], n=2)
        f.quader(pts[2][0], pts[2][1], 0, 0.6, 0.6, 1.9, self.hell, rz=45)
        return f

    def schildform(self, a, v):
        return [(-5.2, 5.6), (-2.6, 10), (2.6, 10), (5.2, 5.6), (6.4, 4.0), (3.4, -10.6), (-3.4, -10.6), (-6.4, 4.0)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.1, M["holz_dunkel"], rand=1.3, schneide=1.4, z=1.5, profil=prof_flach(1.0, 0.2), randmat=self.metall_m)
        f.add(Form().schaedel(0, 0, 0, 2.5, M["knochen"], self.hell, M["holz_dunkel"]), (0, 3.2, 2.0))
        for i in range(3):
            y = -1.6 - 2.4 * i
            for s in (-1, 1):
                f.zug([(s * 0.4, y + 0.6, 2.6), (s * 2.6, y + 0.9, 2.6), (s * 3.6 - s * 0.5 * i, y - 0.6, 2.3)], lambda t: 0.9 - 0.3 * t, 0.7, M["knochen"])
        f.kasten(-0.5, -8.4, 1.8, 0.5, 0.2, 2.9, M["knochen"])
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(2 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.1 + 0.7 * v.random())
            f.flamme(s * (B * 0.7 + 0.8), y, 0, 1.5, 2.2, self.flamme, ry=40 * i)
        return f


# ================================================================ Eispalast

class Ice(Stil):
    name = "ICE"
    klinge_m, kern_m, metall_m, akzent = M["eis"], M["eis"], M["silber"], M["silber"]
    griff_m, schaft_m, juwel = M["leder_blau"], M["silber"], M["g_eis"]
    glut, hell, riss, rune, flamme, stoff = M["g_eis"], M["g_eis_hell"], M["r_eis"], M["z_eis"], M["f_plasma"], M["stoff_lila"]
    sehne = M["g_eis_hell"]

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = [(-b * 0.7, 0), (b * 0.7, 0), (b * 1.1, L * 0.18), (b * 0.8, L * 0.3), (b * 1.0, L * 0.6), (b * 0.5, L * 0.82), (0.15, L), (-b * 0.62, L * 0.74), (-b * 0.95, L * 0.5), (-b * 0.72, L * 0.4), (-b * 1.05, L * 0.14)]
        f.platte(p, 1.1, M["eis"], rand=b * 0.6, profil=prof_klinge(b * 0.7, schneide=0.14, grat=0.35, kehle=0))
        f.kasten(-0.2, 1.0, -0.66, 0.2, L * 0.78, 0.66, self.hell)
        f.kristall((b * 0.5, 0.2, 0.2), (b * 1.9, L * 0.34, 0.6), 0.85, M["eis"])
        f.kristall((-b * 0.5, 0.2, -0.1), (-b * 1.7, L * 0.26, -0.5), 0.75, M["eis"])
        if a >= 4:
            f.kristall((b * 0.3, 0.2, -0.4), (b * 1.0, L * 0.22, -1.6), 0.6, M["eis"])
            f.kristall((-b * 0.3, 0.2, 0.4), (-b * 0.8, L * 0.2, 1.6), 0.6, M["eis"])
        f.kasten(-b * 0.75, -0.6, -0.9, b * 0.75, 0.8, 0.9, M["silber"])
        f.quader(0, 0.8, 0, 1.4, 1.4, 1.6, M["silber"], rz=45)
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = [(-0.5, 0), (0.5, 0), (b, L * 0.3), (b * 0.5, L * 0.56), (0, L), (-b * 0.6, L * 0.5), (-b, L * 0.24)]
        f.platte(p, 1.0, M["eis"], rand=b * 0.6, profil=prof_klinge(b * 0.6, grat=0.3))
        f.kristall((0.3, 0, 0), (2.2, L * 0.3, 0.6), 0.6, M["eis"])
        f.kristall((-0.3, 0, 0), (-2.0, L * 0.26, -0.5), 0.6, M["eis"])
        f.kasten(-0.85, -1.4, -0.85, 0.85, 0.5, 0.85, M["silber"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.balken((s * 0.8, 0, 0), (s * B * 0.34, 0.3, 0), 1.1, 1.1, M["silber"])
            f.kristall((s * B * 0.28, 0.3, 0), (s * B * 0.56, 0.9, 0), 0.75, M["eis"])
            f.balken((s * 1.6, 0.4, 0), (s * B * 0.24, 2.0, 0), 0.6, 0.7, M["silber"])
            f.balken((s * 1.6, -0.2, 0), (s * B * 0.24, -1.7, 0), 0.6, 0.7, M["silber"])
        f.quader(0, 0, 0, 2.4, 2.4, 1.8, M["silber"], rz=45)
        f.quader(0, 0, 0, 1.4, 1.4, 2.3, self.glut, rz=45)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.8, 0.2, 1.8, M["silber"])
        f.kristall((0, -0.6, 0), (0, -3.6, 0), 0.9, M["eis"])
        for i in range(4):
            w = math.radians(90 * i + 45)
            f.balken((0.75 * math.cos(w), -0.5, 0.75 * math.sin(w)), (0.9 * math.cos(w), -1.8, 0.9 * math.sin(w)), 0.45, 0.45, M["silber"])
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.3, -H * 0.16), (W * 0.36, -H * 0.2), (W * 0.6, -H * 0.56), (W * 0.84, -H * 0.4), (W * 1.1, -H * 0.1), (W * 0.96, H * 0.06), (W * 1.06, H * 0.3), (W * 0.6, H * 0.6), (W * 0.36, H * 0.2), (-0.3, H * 0.16)]
        f.platte(p, 1.2, M["eis"], rand=1.4, profil=prof_klinge(1.3, schneide=0.12))
        f.kristall((W * 0.3, H * 0.2, 0.2), (W * 0.42, H * 0.7, 0.4), 0.8, M["eis"])
        f.kristall((W * 0.3, -H * 0.2, -0.1), (W * 0.34, -H * 0.62, -0.4), 0.7, M["eis"])
        f.balken((0.6, 0, 0), (W * 0.8, 0, 0), 0.6, 1.5, M["silber"])
        f.kasten(-1.0, -H * 0.22, -0.95, 1.0, H * 0.22, 0.95, M["silber"])
        f.quader(0, 0, 0, 1.3, 1.3, 2.3, self.glut, rz=45)
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.kristall((-0.6, 0, 0), (-4.4, 0.6, 0), 1.0, M["eis"])
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.quader(0, 0, 0, B * 0.8, H * 0.9, T * 0.9, M["eis"])
        f.quader(0, 0, 0, B * 0.62, H * 1.06, T * 0.7, M["eis"])
        for s in (-1, 1):
            f.kristall((s * B * 0.3, 0.2, 0.3), (s * B * 0.72, 0.8, 0.6), 1.6, M["eis"])
            f.kristall((s * B * 0.3, 1.0, -0.6), (s * B * 0.58, H * 0.62, -1.0), 1.0, M["eis"])
            f.kristall((s * B * 0.3, -0.8, 0.4), (s * B * 0.6, -H * 0.5, 0.8), 1.0, M["eis"])
        f.kasten(-0.9, -H * 0.58, -T * 0.52, 0.9, H * 0.58, T * 0.52, M["silber"])
        for z in (-1, 1):
            f.quader(0, 0, z * T * 0.5, 1.8, 1.8, 0.9, self.glut, rz=45)
        return f

    def stabkopf(self, a, v):
        f = Form()
        for i in range(6):
            w = math.radians(60 * i + 90)
            e = (4.4 * math.cos(w), 4.4 + 4.4 * math.sin(w), 0)
            f.kristall((0.8 * math.cos(w), 4.4 + 0.8 * math.sin(w), 0), e, 0.62, M["eis"])
            for d in (-40, 40):
                w2 = math.radians(60 * i + 90 + d)
                m = (2.4 * math.cos(w), 4.4 + 2.4 * math.sin(w))
                f.balken((m[0], m[1], 0), (m[0] + 1.4 * math.cos(w2), m[1] + 1.4 * math.sin(w2), 0), 0.5, 0.5, M["silber"])
        f.quader(0, 4.4, 0, 1.9, 1.9, 1.5, self.hell, rz=45)
        f.quader(0, 4.4, 0, 1.9, 1.9, 1.4, self.hell)
        f.kasten(-0.9, -1.6, -0.9, 0.9, 0.4, 0.9, M["silber"])
        f.quader(0, -0.4, 0, 1.4, 1.4, 2.0, M["eis"], rz=45)
        return f

    def armlinie(self, H, biege, n=3):
        return [(0, 2.0, 0), (-1.6, H * 0.2, 0), (-0.2 + biege * 0.15, H * 0.36 - biege * 0.1, 0), (2.6 + biege * 0.55, H * 0.5 - biege * 0.42, 0)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 1.2 - 0.5 * t, lambda t: 1.1 - 0.3 * t, M["silber"])
        f.kristall((pts[0][0] - 0.3, pts[0][1], 0), (pts[1][0] - 1.6, pts[1][1] + 2.2, 0), 0.9, M["eis"])
        f.kristall((pts[1][0] - 0.2, pts[1][1], 0), (pts[2][0] - 1.4, pts[2][1] + 1.6, 0), 0.75, M["eis"])
        f.kristall((pts[2][0], pts[2][1], 0), (pts[3][0] - 0.2, pts[3][1] + 1.6, 0), 0.6, M["eis"])
        f.quader(pts[1][0], pts[1][1], 0, 1.0, 1.0, 1.6, self.glut, rz=45)
        return f

    def schildform(self, a, v):
        return [(-5, 6), (-2.6, 8.6), (0, 11.8), (2.6, 8.6), (5, 6), (7.2, 1.4), (5.2, -3.6), (2.2, -8), (0, -11.8), (-2.2, -8), (-5.2, -3.6), (-7.2, 1.4)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.2, M["eis"], rand=1.6, schneide=1.2, z=1.5, profil=prof_klinge(1.6, schneide=0.12))
        for i in range(3):
            f.quader(0, 0, 2.3, 0.7, 11, 0.8 + 0.06 * i, M["silber"], rz=60 * i)
        for i in range(6):
            w = math.radians(60 * i + 90)
            f.kristall((3.4 * math.cos(w), 3.4 * math.sin(w), 2.2), (6.6 * math.cos(w), 6.6 * math.sin(w), 2.6), 0.7, M["eis"])
        f.quader(0, 0, 2.5, 2.6, 2.6, 1.4, M["silber"], rz=45)
        f.quader(0, 0, 2.7, 1.7, 1.7, 1.6, self.hell, rz=45)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(4 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.15 + 0.7 * v.random())
            r = 0.5 + 0.4 * v.random()
            f.quader(s * (B * 0.8 + 0.8 * v.random()), y, 1.2 * (v.random() - 0.5), r, r * 2, r, M["eis"] if i % 2 else self.hell, 20, 40 * v.random(), 45)
        return f


# ================================================================ Ameisennest

class Insect(Stil):
    name = "INSECT"
    klinge_m, kern_m, metall_m, akzent = M["chitin_in"], M["chitin_in"], M["chitin_in"], M["bernstein"]
    griff_m, schaft_m, juwel = M["leder"], M["chitin_in"], M["g_bernstein"]
    glut, hell, riss, rune, flamme, stoff = M["g_bernstein"], M["g_bernstein_hell"], M["r_bernstein"], M["z_sonne"], M["f_sonne"], M["stoff_gruen"]

    def _m(self):
        return M["chitin_in"].mit(farbe=[randfarbe(BERNSTEIN, 0.5, 0.0)], muster=[rippen(2.4, 0.08)])

    def mandibel(self, L, B, s=1, zaehne=4):
        """Gezahnte Zange, Fuss bei 0, biegt sich nach s."""
        b = B / 2
        r, l = [], []
        n = zaehne
        mitte = lambda t: s * (2.2 * math.sin(t * math.pi * 0.62) - 3.0 * t * t * 0.9) * (L / 18)
        for i in range(n + 1):
            t = 0.12 + 0.66 * i / n
            w = b * (1 - 0.55 * t)
            r.append((mitte(t) - s * w * 0.55, L * (t - 0.03)))
            r.append((mitte(t) - s * w * 1.35, L * (t + 0.05)))
        for i in range(6):
            t = i / 6
            l.append((mitte(t) + s * b * (1 - 0.62 * t), L * t))
        p = [(-s * b * 0.8, 0)] + r + [(mitte(1.0), L)] + l[::-1]
        return p, mitte

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        p, mitte = self.mandibel(L, B, -1, 4 if L > 16 else 3)
        f.platte(p, 1.1, self._m(), rand=b * 0.45, profil=prof_klinge(b * 0.5, schneide=0.14), fein=0.4)
        n = 4
        for i in range(n):
            t = 0.1 + 0.15 * i
            f.quader(mitte(t) - 0.2, L * t + 0.5, 0, 1.3 - 0.16 * i, 2.0 - 0.2 * i, 1.4, self.glut if a >= 4 else M["bernstein"], rz=45 + 12)
        f.kasten(-b * 0.9, -0.7, -0.9, b * 0.9, 0.9, 0.9, self.metall_m)
        f.kasten(-b * 0.7, -0.2, -1.0, b * 0.7, 0.3, 1.0, M["bernstein"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        for s in (-1, 1):
            p, mitte = self.mandibel(L, B * 0.6, s, 2)
            f.add(Form().platte(p, 0.8, self._m(), rand=b * 0.3, profil=prof_klinge(b * 0.3), fein=0.4), (s * b * 0.36, 0, 0))
        f.kugel(0, 0.4, 0, 1.1, M["bernstein"], False)
        f.kasten(-0.9, -1.8, -0.9, 0.9, -0.2, 0.9, self.metall_m)
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.zug([(s * 0.8, -0.2, 0), (s * B * 0.28, -0.8, 0), (s * B * 0.46, 0.4, 0), (s * B * 0.46, 2.4, 0), (s * B * 0.34, 3.6, 0)], lambda t: 1.6 - 0.9 * t, 1.1, self.metall_m)
            f.dorn((s * B * 0.43, 0.8, 0), (s * B * 0.28, 1.6, 0), 0.8, 0.7, self.metall_m, n=2)
            f.dorn((s * B * 0.36, -0.6, 0), (s * B * 0.48, -2.0, 0), 0.8, 0.7, self.metall_m, n=2)
        f.kugel(0, 0, 0, 1.4, M["bernstein"], a >= 3)
        f.quader(0, 0, 0, 2.2, 0.5, 2.4, self.metall_m)
        return f

    def knauf(self, a, v):
        f = Form()
        for i, (y, r) in enumerate(((-0.4, 1.9), (-1.3, 1.6), (-2.1, 1.2))):
            f.achtkant(y - 0.5, y + 0.5, r, self.metall_m)
        f.kasten(-0.55, -1.9, -0.85, 0.55, -0.9, 0.85, M["bernstein"])
        f.dorn((0, -2.4, 0), (0.3, -4.6, 0), 0.9, 0.9, self.metall_m, n=2)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.4, H * 0.2), (-0.4, -H * 0.2), (W * 0.36, -H * 0.1), (W * 0.5, -H * 0.2), (W * 0.6, -H * 0.02), (W * 0.72, -H * 0.16), (W * 0.8, 0.0), (W * 0.9, -H * 0.2), (W * 0.82, -H * 0.56), (W * 1.12, -H * 0.2), (W * 1.14, H * 0.16), (W * 0.94, H * 0.42), (W * 0.5, H * 0.5), (W * 0.2, H * 0.36)]
        f.platte(p, 1.2, self._m(), rand=1.0, profil=prof_klinge(1.0, schneide=0.12), fein=0.4)
        for x, y, r in ((0.3, 0.16, 1.5), (0.56, 0.2, 1.3), (0.8, 0.14, 1.1)):
            f.quader(W * x, H * y, 0, r, r * 1.3, 1.5, self.glut if a >= 4 else M["bernstein"], rz=30)
        f.kasten(-1.0, -H * 0.24, -0.95, 1.0, H * 0.24, 0.95, self.metall_m)
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.zug([(-0.5, 0, 0), (-2.4, 0.4, 0), (-3.6, -0.6, 0), (-4.0, -2.0, 0)], lambda t: 1.4 - 0.9 * t, 1.0, self.metall_m)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        for s in (-1, 1):
            for i, r in enumerate((0.5, 0.46, 0.36)):
                f.kasten(s * B * (0.02 + 0.2 * i), -H * r, -T * r, s * B * (0.2 + 0.2 * i), H * r, T * r, self.metall_m)
            f.kasten(s * B * 0.2 - 0.25, -H * 0.42, -T * 0.42, s * B * 0.2 + 0.25, H * 0.42, T * 0.42, M["bernstein"])
            f.dorn((s * B * 0.56, 0, 0), (s * (B * 0.56 + 2.4), 0.4, 0), 2.0, 1.8, self.metall_m)
        for z in (-1, 1):
            for x, y in ((0, 0.5), (-1.6, -0.8), (1.6, -0.8)):
                f.quader(x, y, z * T * 0.48, 1.5, 1.5, 0.8, self.glut, rz=30)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.kugel(0, 3.2, 0, 1.9, M["bernstein"])
        f.quader(0, 3.2, 0, 1.2, 1.2, 4.1, self.hell, rz=45)
        for s in (-1, 1):
            f.zug([(s * 0.8, -0.6, 0), (s * 2.8, 0.8, 0), (s * 3.2, 3.4, 0), (s * 1.8, 5.6, 0)], lambda t: 1.3 - 0.7 * t, 1.0, self.metall_m)
            f.zug([(s * 0.5, 4.6, 0), (s * 1.4, 7.2, 0.3), (s * 3.4, 8.6, 0.6)], lambda t: 0.5 - 0.1 * t, 0.5, self.metall_m)
            f.quader(s * 3.5, 8.7, 0.6, 0.8, 0.8, 0.8, self.hell, 30, 30, 45)
        f.kasten(-1.0, -1.6, -1.0, 1.0, 1.4, 1.0, self.metall_m)
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 5)
        f.zug(pts, lambda t: 1.9 - 1.1 * t, lambda t: 1.3 - 0.5 * t, self.metall_m, ueber=0.35)
        for i in (1, 2, 3):
            f.dorn((pts[i][0] - 0.5, pts[i][1], 0), (pts[i][0] - 2.0 + 0.2 * i, pts[i][1] + 1.2, 0), 0.9, 0.7, self.metall_m, n=2)
            f.quader(pts[i][0], pts[i][1] + 0.6, 0, 0.8, 1.2, 1.6 - 0.15 * i, M["bernstein"], rz=20)
        return f

    def schildform(self, a, v):
        return [(-4, 9.4), (0, 10.4), (4, 9.4), (7, 5), (7.4, -1), (5.4, -6.6), (2, -10.6), (-2, -10.6), (-5.4, -6.6), (-7.4, -1), (-7, 5)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.1, self._m(), rand=1.5, schneide=1.25, z=1.4, profil=prof_flach(1.2, 0.22))
        for i in range(4):
            y = 6.6 - 4.2 * i
            w = (9.6, 11.4, 10.4, 6.4)[i]
            f.quader(0, y, 2.2, w, 3.4, 0.9 + 0.05 * i, self.metall_m, rx=-10)
            f.quader(0, y - 1.7, 2.1, w * 0.86, 0.5, 1.0, M["bernstein"])
        f.kasten(-0.5, -8, 1.5, 0.5, 8.6, 2.95, self.metall_m)
        for s in (-1, 1):
            for y in (6, 1, -4):
                f.dorn((s * 6.4, y, 1.5), (s * 9.0, y + 1.0, 2.0), 1.3, 1.0, self.metall_m, n=2)
        return f

    def aura(self, f, y0, y1, B, a, v):
        n = 2 + (a - 5)
        for i in range(n):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.2 + 0.6 * v.random())
            x = s * (B * 0.8 + 0.9)
            f.quader(x, y, 0, 0.7, 1.1, 0.7, self.metall_m, rz=20 * s)
            f.quader(x, y - 0.6, 0, 0.6, 0.6, 0.6, self.hell, rz=45)
            for q in (-1, 1):
                f.quader(x + q * 0.8, y + 0.2, 0.2, 1.3, 0.7, 0.06, M["seide"], rz=q * 30)
        return f


# ================================================================ Daemonenschloss

class Inferno(Stil):
    name = "INFERNO"
    klinge_m, kern_m, metall_m, akzent = M["obsidian_lava"], M["obsidian"], M["obsidian"], M["kupfer"]
    griff_m, schaft_m, juwel = M["leder_dunkel"], M["obsidian"], M["g_lava"]
    glut, hell, riss, rune, flamme, stoff = M["g_lava"], M["g_lava_hell"], M["r_lava"], M["z_lava"], M["f_lava"], M["stoff_rot"]
    sehne = M["g_lava_hell"]

    def _m(self):
        return M["obsidian_lava"].mit(farbe=[randfarbe(LAVA, 0.42, 0.12)])

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = [(-b * 0.8, 0), (b * 0.8, 0), (b * 1.3, L * 0.14), (b * 0.8, L * 0.24), (b * 1.25, L * 0.44), (b * 0.8, L * 0.5), (b * 1.1, L * 0.72), (b * 0.55, L * 0.8), (0.2, L), (-b * 0.5, L * 0.84), (-b * 1.0, L * 0.8), (-b * 0.75, L * 0.58), (-b * 1.25, L * 0.52), (-b * 0.8, L * 0.3), (-b * 1.3, L * 0.22), (-b * 0.9, L * 0.08)]
        f.platte(p, 1.1, self._m(), rand=b * 0.5, profil=prof_klinge(b * 0.6, schneide=0.05))
        f.kasten(-0.32, 0.4, -0.66, 0.32, L * 0.74, 0.66, self.glut)
        f.kasten(-0.12, 0.4, -0.72, 0.12, L * 0.66, 0.72, self.hell)
        f.kasten(-b * 0.8, -0.6, -0.9, b * 0.8, 0.9, 0.9, M["obsidian"])
        if a >= 4:
            for s in (-1, 1):
                f.flamme(s * (b + 0.4), 0.6, 0, 2.2, 4.0, self.flamme, ry=30)
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        b = B / 2
        p = [(-0.6, 0), (0.6, 0), (b, L * 0.3), (b * 0.6, L * 0.38), (b * 0.8, L * 0.56), (0, L), (-b * 0.8, L * 0.56), (-b * 0.6, L * 0.38), (-b, L * 0.3)]
        f.platte(p, 1.0, self._m(), rand=b * 0.5, profil=prof_klinge(b * 0.5, schneide=0.05))
        f.kasten(-0.22, L * 0.1, -0.6, 0.22, L * 0.74, 0.6, self.glut)
        for s in (-1, 1):
            f.zug([(s * 0.5, -0.6, 0), (s * 2.0, -0.2, 0), (s * 2.8, 1.4, 0), (s * 2.4, 3.0, 0)], lambda t: 1.1 - 0.7 * t, 0.9, M["obsidian"])
        f.kasten(-0.85, -1.4, -0.85, 0.85, 0.5, 0.85, M["kupfer"])
        return f

    def horn(self, f, s, W, H, b=1.8, z=0.0):
        f.zug([(s * 0.8, 0, z), (s * W * 0.5, -H * 0.1, z), (s * W * 0.86, H * 0.2, z), (s * W, H * 0.6, z), (s * W * 0.92, H, z)], lambda t: b * (1 - 0.72 * t), lambda t: b * 0.85 * (1 - 0.6 * t), M["obsidian"].mit(muster=[ringe(1.3, 0.14)]))
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            self.horn(f, s, B * 0.52, 4.0, 1.7)
            f.quader(s * B * 0.48, 4.2, 0, 0.5, 1.0, 0.5, self.hell, rz=s * 14)
            if a >= 3:
                f.dorn((s * 2.2, -0.4, 0), (s * 3.4, -2.6, 0), 1.1, 0.9, M["obsidian"], n=2)
        f.quader(0, 0, 0, 3.0, 2.6, 2.1, M["obsidian_lava"])
        f.quader(0, 0.1, 0, 1.9, 1.0, 2.5, self.glut, rz=0)
        f.quader(0, 0.1, 0, 0.36, 1.3, 2.7, M["obsidian"], rz=0)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.7, 0.2, 1.8, M["kupfer"])
        f.kugel(0, -1.9, 0, 1.1, self.glut, False)
        for i in range(4):
            w = math.radians(90 * i + 45)
            f.zug([(0.7 * math.cos(w), -0.4, 0.7 * math.sin(w)), (1.5 * math.cos(w), -1.7, 1.5 * math.sin(w)), (0.6 * math.cos(w), -3.2, 0.6 * math.sin(w))], 0.6, 0.6, M["obsidian"])
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        p = [(-0.4, -H * 0.16), (W * 0.36, -H * 0.2), (W * 0.46, -H * 0.5), (W * 0.62, -H * 0.36), (W * 0.8, -H * 0.62), (W * 0.9, -H * 0.3), (W * 1.14, -H * 0.2), (W * 1.0, H * 0.1), (W * 1.12, H * 0.34), (W * 0.84, H * 0.4), (W * 0.74, H * 0.64), (W * 0.5, H * 0.4), (W * 0.34, H * 0.2), (-0.4, H * 0.16)]
        f.platte(p, 1.2, self._m(), rand=1.2, profil=prof_klinge(1.1, schneide=0.05))
        f.quader(W * 0.3, 0, 0, 1.5, 1.5, 1.7, self.glut, rz=45)
        f.kasten(-1.0, -H * 0.22, -0.95, 1.0, H * 0.22, 0.95, M["kupfer"])
        return f

    def ruecken(self, H, a, v):
        f = Form()
        self.horn(f, -1, 4.4, 2.6, 1.6)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kasten(-B * 0.5, -H * 0.5, -T * 0.5, B * 0.5, H * 0.5, T * 0.5, M["obsidian_lava"])
        f.quader(0, 0, 0, B * 0.8, H * 0.8, T * 1.1, M["obsidian_lava"], rz=8)
        f.kasten(-B * 0.54, -H * 0.18, -T * 0.54, B * 0.54, H * 0.1, T * 0.54, self.glut)
        for s in (-1, 1):
            f.quader(s * B * 0.5, 0, 0, 1.6, H * 0.84, T * 0.84, M["obsidian"], rz=s * 4)
            self.horn(f, s, B * 0.56, H * 0.9, 1.6)
            for z in (-1, 1):
                f.dorn((s * B * 0.4, H * 0.3, z * T * 0.46), (s * B * 0.5, H * 0.6 + 1.2, z * (T * 0.5 + 0.8)), 1.3, 1.1, M["obsidian"], n=2)
        f.flamme(0, H * 0.4, 0, 4.0, 4.6, self.flamme)
        return f

    def stabkopf(self, a, v):
        f = Form()
        for s in (-1, 1):
            f.zug([(s * 0.6, -0.8, 0), (s * 3.0, 0.6, 0), (s * 3.6, 3.2, 0), (s * 2.2, 5.6, 0), (s * 2.6, 7.2, 0)], lambda t: 1.5 - 1.0 * t, lambda t: 1.2 - 0.6 * t, M["obsidian"])
        for z in (-1, 1):
            f.zug([(0, -0.6, z * 0.6), (0, 0.8, z * 2.4), (0, 2.8, z * 2.6)], lambda t: 1.1 - 0.6 * t, 1.0, M["obsidian"])
        f.kugel(0, 2.8, 0, 1.6, self.glut)
        f.flamme(0, 2.6, 0, 3.6, 5.4, self.flamme)
        f.kasten(-1.0, -1.8, -1.0, 1.0, 0.4, 1.0, M["obsidian_lava"])
        return f

    def armlinie(self, H, biege, n=4):
        return [(0, 2.0, 0), (-2.2, H * 0.17, 0), (-1.6 + biege * 0.1, H * 0.3, 0), (0.4 + biege * 0.25, H * 0.42 - biege * 0.2, 0), (2.6 + biege * 0.55, H * 0.5 - biege * 0.42, 0)]

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege)
        f.zug(pts, lambda t: 2.0 - 1.2 * t, lambda t: 1.5 - 0.7 * t, M["obsidian_lava"])
        for i in (1, 2):
            f.dorn((pts[i][0] - 0.5, pts[i][1], 0), (pts[i][0] - 2.8, pts[i][1] + 1.8, 0), 1.3, 0.9, M["obsidian"], n=3)
        f.balken((pts[1][0] + 0.2, pts[1][1], 0), (pts[2][0] + 0.2, pts[2][1], 0), 0.5, 1.6, self.glut)
        f.flamme(pts[2][0] - 0.8, pts[2][1] + 0.8, 0, 1.8, 3.0, self.flamme)
        return f

    def schildform(self, a, v):
        return [(-6.4, 8.8), (-4.2, 6.8), (-1.6, 7.4), (0, 6.2), (1.6, 7.4), (4.2, 6.8), (6.4, 8.8), (6.8, 2), (5.2, -5), (2.2, -8.4), (0, -11.6), (-2.2, -8.4), (-5.2, -5), (-6.8, 2)]

    def schild(self, a, v):
        f = Form()
        f.platte(self.schildform(a, v), 1.2, M["obsidian_lava"], rand=1.5, schneide=1.3, z=1.5, profil=prof_flach(1.2, 0.22), randmat=M["obsidian"])
        for s in (-1, 1):
            f.zug([(s * 2.2, 4.0, 2.2), (s * 4.6, 5.2, 2.6), (s * 6.4, 8.4, 2.6), (s * 6.0, 11.6, 2.4)], lambda t: 2.0 - 1.3 * t, lambda t: 1.4 - 0.7 * t, M["obsidian"].mit(muster=[ringe(1.2, 0.14)]))
            f.quader(s * 2.0, 1.8, 2.3, 2.6, 1.3, 1.2, self.hell, rz=s * 18)
            f.quader(s * 2.0, 2.7, 2.4, 3.0, 0.8, 1.5, M["obsidian"], rz=s * 18)
            f.dorn((s * 1.6, -2.8, 2.4), (s * 1.3, -5.4, 2.8), 1.1, 0.9, M["knochen"], n=2)
            f.dorn((s * 5.4, -4.6, 1.5), (s * 7.6, -6.4, 1.8), 1.4, 1.1, M["obsidian"], n=2)
        f.quader(0, -2.0, 2.2, 5.2, 1.2, 1.0, M["obsidian"])
        f.quader(0, -3.2, 2.0, 4.4, 1.4, 0.7, self.glut)
        f.quader(0, 0.4, 2.4, 1.3, 2.6, 1.4, M["obsidian"])
        return f

    def aura(self, f, y0, y1, B, a, v):
        n = 3 + (a - 5)
        for i in range(n):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.1 + 0.8 * i / n)
            f.flamme(s * B * 0.55, y, 0, 2.0, 3.6, self.flamme, ry=25 * i)
            f.quader(s * (B * 0.9 + 0.6 * v.random()), y + 2.4, 0.3, 0.45, 0.45, 0.45, self.hell, 30, 30, 45)
        return f


# ================================================================ Die Leere

class Void(Stil):
    name = "VOID"
    klinge_m, kern_m, metall_m, akzent = M["leere"], M["leere"], M["leere"], M["silber"]
    griff_m, schaft_m, juwel = M["leder_dunkel"], M["leere"], M["g_leere"]
    glut, hell, riss, rune, flamme, stoff = M["g_leere"], M["g_leere_hell"], M["r_leere"], M["z_leere"], M["f_leere"], M["stoff_lila"]
    sehne = M["g_leere_hell"]

    def _m(self):
        return M["leere"].mit(farbe=[randfarbe(RISS, 0.5, 0.06)])

    def scherben(self, L, B, zahl, v, spitz=True):
        """Zerbrochene Klinge aus schwebenden Scherben."""
        f = Form()
        b = B / 2
        y = 0.0
        for i in range(zahl):
            t = i / zahl
            h = L / zahl * (0.97 + 0.08 * ((i * 7) % 3 - 1))
            w = b * (1.4 - 0.6 * t) * (1.0 if i % 2 == 0 else 0.9)
            x = (0.45 if i % 2 else -0.35) * (1 - 0.3 * t)
            if i == zahl - 1 and spitz:
                p = [(-w, 0.2), (w * 0.9, -0.3), (w * 0.7, h * 0.4), (0.1, h * 1.15)]
            else:
                q = 0.5 + 0.2 * ((i * 5) % 3)
                p = [(-w, q * 0.8), (w * 0.3, -0.3), (w, 0.3), (w * 1.05, h * 0.7), (w * 0.5, h * 0.92), (-w * 0.3, h * 0.74), (-w * 0.95, h * 0.95)]
            g = Form().platte(p, 1.0 - 0.08 * (i % 2), self._m(), rand=b * 0.42, profil=prof_klinge(b * 0.45))
            f.add(g, (x, y, 0.25 if i % 2 else -0.2), (0, (8 if i % 2 else -8), (5 if i % 2 else -4)))
            y += L / zahl
        return f

    def klinge(self, L, B, a, v):
        f = Form()
        b = B / 2
        f.add(self.scherben(L, B, 4 if L > 16 else 3, v))
        f.kasten(-0.22, -0.4, -0.22, 0.22, L * 0.9, 0.22, self.hell)
        f.kasten(-0.5, 0.2, -0.16, 0.5, L * 0.84, 0.16, self.glut)
        for i in range(3 + a // 2):
            s = -1 if i % 2 else 1
            y = L * (0.08 + 0.86 * (i + 0.5) / (3 + a // 2))
            r = 0.6 + 0.5 * v.random()
            f.quader(s * (b * 1.3 + 0.7 * v.random()), y, 1.2 * (v.random() - 0.5), r, r * 1.5, r * 0.7, self.metall_m if i % 3 else self.glut, 60 * v.random(), 60 * v.random(), 60 * v.random())
        f.kasten(-b * 0.62, -0.8, -0.8, b * 0.62, 0.3, 0.8, M["leere"])
        return f

    def spitze(self, L, B, a, v):
        f = Form()
        f.add(self.scherben(L, B, 3, v))
        f.kasten(-0.22, -0.6, -0.22, 0.22, L * 0.9, 0.22, self.hell)
        for s in (-1, 1):
            f.platte([(s * 0.9, -1.6), (s * 2.0, 0.6), (s * 1.4, 2.6)], 0.6, self._m(), rand=0.5)
        f.kasten(-0.8, -1.8, -0.8, 0.8, -0.2, 0.8, M["silber"])
        return f

    def parier(self, B, a, v):
        f = Form()
        for s in (-1, 1):
            f.platte([(s * 1.4, -0.7), (s * B * 0.3, -1.2), (s * B * 0.36, 0.5), (s * 1.6, 0.9)], 1.0, self._m(), rand=0.7)
            f.platte([(s * B * 0.38, -1.0), (s * B * 0.5, -0.2), (s * B * 0.54, 2.6), (s * B * 0.42, 0.8)], 0.8, self._m(), rand=0.6)
            f.balken((s * 0.8, 0, 0), (s * B * 0.46, 0.1, 0), 0.3, 0.3, self.hell)
        f.ring(0, 0, 0, 1.7, 0.5, 1.2, M["silber"], n=8)
        f.kugel(0, 0, 0, 1.0, self.glut, False)
        return f

    def knauf(self, a, v):
        f = Form()
        f.achtkant(-0.6, 0.2, 1.7, M["silber"])
        f.quader(0, -1.9, 0, 1.3, 1.3, 1.3, self.glut, 35, 0, 45)
        f.ring(0, -1.9, 0, 1.6, 0.35, 0.4, self.metall_m, n=6, achse="y")
        f.quader(0, -3.4, 0, 0.6, 0.9, 0.6, self.metall_m, 20, 30, 45)
        return f

    def axtblatt(self, H, W, a, v):
        f = Form()
        m = self._m()
        f.platte([(0.9, -H * 0.14), (W * 0.46, -H * 0.22), (W * 0.5, H * 0.2), (0.9, H * 0.14)], 1.0, m, rand=1.0)
        f.platte([(W * 0.56, -H * 0.24), (W * 0.84, -H * 0.56), (W * 1.02, -H * 0.2), (W * 0.9, -H * 0.02), (W * 0.58, 0)], 1.0, m, rand=1.0, profil=prof_klinge(1.0))
        f.add(Form().platte([(W * 0.56, H * 0.06), (W * 0.94, H * 0.04), (W * 1.08, H * 0.3), (W * 0.86, H * 0.62), (W * 0.6, H * 0.3)], 0.9, m, rand=1.0, profil=prof_klinge(1.0)), (0, 0, 0.3), (0, 6, 0))
        f.kasten(0.4, -0.25, -0.25, W * 0.9, 0.25, 0.25, self.hell)
        f.kasten(W * 0.5, -H * 0.36, -0.2, W * 0.58, H * 0.4, 0.2, self.glut)
        f.kasten(-1.0, -H * 0.2, -0.9, 1.0, H * 0.2, 0.9, M["silber"])
        f.quader(0, 0, 0, 1.2, 1.2, 2.2, self.glut, rz=45)
        return f

    def ruecken(self, H, a, v):
        f = Form()
        f.quader(-2.2, 0.4, 0, 1.4, 2.0, 0.9, self.metall_m, 10, 20, 30)
        f.quader(-3.6, -0.4, 0.3, 0.9, 1.2, 0.7, self.metall_m, 30, 10, -20)
        return f

    def hammer(self, B, H, T, a, v):
        f = Form()
        f.kugel(0, 0, 0, H * 0.28, self.glut)
        for x in (-1, 1):
            for y in (-1, 1):
                for z in (-1, 1):
                    q = 0.9 + 0.2 * v.random()
                    f.quader(x * B * 0.28, y * H * 0.28, z * T * 0.28, B * 0.4 * q, H * 0.42 * q, T * 0.42 * q, self.metall_m, 8 * v.random(), 8 * v.random() - 4, x * y * 5)
        for s in (-1, 1):
            f.quader(s * B * 0.62, 0.3 * s, 0, 1.4, H * 0.5, T * 0.5, self.metall_m, 0, 10, 8 * s)
        f.kasten(-B * 0.6, -0.2, -0.2, B * 0.6, 0.2, 0.2, self.hell)
        return f

    def stabkopf(self, a, v):
        f = Form()
        f.kugel(0, 4.6, 0, 1.5, Mat(LEERE, 0.06, kante=0.08))
        f.add(Form().ring(0, 0, 0, 2.0, 0.5, 0.2, M["g_sonne_hell"], n=10), (0, 4.6, 0), (40, 0, 22))
        f.add(Form().ring(0, 0, 0, 2.75, 0.9, 0.3, self.hell, n=12), (0, 4.6, 0), (40, 0, 22))
        f.add(Form().ring(0, 0, 0, 3.6, 0.7, 0.22, self.glut, n=12), (0, 4.6, 0), (40, 0, 22))
        for s in (-1, 1):
            f.platte([(s * 0.8, -1.0), (s * 3.2, 0.6), (s * 4.2, 3.4), (s * 2.8, 2.0), (s * 0.8, 0.6)], 0.8, self._m(), rand=0.7)
            f.platte([(s * 3.6, 4.2), (s * 4.6, 4.8), (s * 3.8, 7.8), (s * 3.0, 6.2)], 0.7, self._m(), rand=0.5)
        f.kasten(-0.9, -1.8, -0.9, 0.9, 0.2, 0.9, M["silber"])
        return f

    def wurfarm(self, H, a, v, biege):
        f = Form()
        pts = self.armlinie(H, biege, 4)
        for i in range(4):
            p, q = pts[i], pts[i + 1]
            d = 0.35
            f.balken((p[0] - 0.4 * (i % 2), p[1] + d, 0), (q[0] - 0.4 * (i % 2), q[1] - d, 0), 2.1 - 0.4 * i, 1.3 - 0.15 * i, self.metall_m, roll=6 * (i % 2))
        f.zug(pts, 0.4, 0.4, self.hell)
        f.platte([(pts[1][0] - 1.6, pts[1][1] - 1), (pts[2][0] - 1.4, pts[2][1] - 0.4), (pts[2][0] - 3.2, pts[2][1] + 1.8)], 0.6, self._m(), rand=0.5)
        f.quader(pts[2][0] - 2.0, pts[2][1] + 3.0, 0.4, 0.8, 1.2, 0.6, self.metall_m, 30, 20, 30)
        return f

    def schildform(self, a, v):
        return [(-6, 7), (0, 10.6), (6, 7), (6.6, -2), (0, -11), (-6.6, -2)]

    def schild(self, a, v):
        f = Form()
        m = self._m()
        for p, z, r in (([(-6.4, 7.4), (-0.8, 10.8), (-0.6, 3.6), (-5.0, 1.2)], 1.5, 3), ([(0.4, 10.4), (6.2, 7.0), (5.6, 0.6), (2.6, 3.2), (0.6, 2.6)], 1.8, -3), ([(-6.8, 0.4), (-4.2, -0.4), (-1.0, -4.0), (-0.6, -11.0), (-4.6, -6.0)], 1.7, -2), ([(5.4, -0.8), (6.8, -1.6), (4.6, -6.8), (0.6, -10.4), (0.8, -3.6), (2.2, -2.2)], 1.4, 2)):
            f.add(Form().platte(p, 1.1, m, rand=1.2, profil=prof_flach(1.0, 0.2)), (0, 0, z), (0, r, 0))
        f.kugel(0, 0, 1.8, 1.9, self.glut)
        f.quader(0, 0, 1.0, 1.0, 17, 0.3, self.hell, rz=8)
        f.quader(0, 0, 1.0, 11, 0.8, 0.28, self.hell, rz=-12)
        f.kasten(-1.6, -2.4, 0.2, 1.6, 2.4, 1.1, M["silber"])
        for i in range(5):
            w = 72 * i + 20
            f.quader(8.6 * math.cos(math.radians(w)) * 0.86, 8.6 * math.sin(math.radians(w)), 2.0, 0.9, 1.3, 0.7, self.metall_m, w, w * 2, w)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(4 + (a - 5) * 3):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * v.random()
            r = 0.4 + 0.5 * v.random()
            f.quader(s * (B * 0.9 + 1.4 * v.random()), y, 2.4 * (v.random() - 0.5), r, r * 1.6, r, self.hell if i % 3 == 0 else self.metall_m, 70 * v.random(), 70 * v.random(), 70 * v.random())
        return f


# ================================================================ ohne Reich

class Schlicht(Stil):
    """Stahl und Leder. Mit steigender Seltenheit Silber, Gold und Edelsteine."""
    def __init__(self, a=1, farbe=0):
        if a >= 4:
            self.metall_m, self.akzent = M["silber"], M["gold"]
            self.griff_m = M["leder_blau"] if farbe % 2 else M["leder_rot"]
            self.juwel = M["lapis"] if farbe % 2 else M["rubin"]
        elif a >= 3:
            self.metall_m, self.akzent = M["dunkelstahl"], M["silber"]
        elif a == 2:
            self.metall_m, self.akzent = M["eisen"], M["messing"]
        self.glut, self.hell = M["g_sonne"], M["g_sonne_hell"]
        self.sehne = M["seide"]

    def schild(self, a, v):
        f = Form()
        p = self.schildform(a, v)
        f.platte(p, 1.1, M["holz"], rand=1.3, schneide=1.4, z=1.5, profil=prof_flach(1.0, 0.16), randmat=self.metall_m)
        f.kasten(-0.7, -9.0, 1.4, 0.7, 9.2, 2.5, self.metall_m)
        f.kasten(-5.4, 1.4, 1.4, 5.4, 2.8, 2.46, self.metall_m)
        f.quader(0, 2.1, 2.4, 3.4, 3.4, 1.0, self.metall_m)
        f.quader(0, 2.1, 2.6, 2.2, 2.2, 1.6, self.akzent, rz=45)
        for x, y in ((-4.6, 7.6), (4.6, 7.6), (-4.4, -3.4), (4.4, -3.4)):
            f.quader(x, y, 2.1, 1.0, 1.0, 0.9, self.akzent)
        return f

    def aura(self, f, y0, y1, B, a, v):
        for i in range(3 + (a - 5) * 2):
            s = -1 if i % 2 else 1
            y = y0 + (y1 - y0) * (0.1 + 0.8 * v.random())
            f.quader(s * (B * 0.7 + 0.8), y, 0.3 * s, 0.5, 0.9, 0.5, self.hell, rz=45)
        return f


class Mondstil(Schlicht):
    def __init__(self, a=3, farbe=0):
        super().__init__(max(a, 3), farbe)
        self.klinge_m, self.metall_m, self.akzent, self.griff_m = M["mond"].mit(licht=0), M["silber"], M["mond"], M["leder_blau"]
        self.glut, self.hell, self.juwel, self.rune, self.riss = M["g_mond"], M["g_mond_hell"], M["g_mond"], M["z_eis"], M["r_eis"]


class Sturmstil(Schlicht):
    def __init__(self, a=3, farbe=0):
        super().__init__(max(a, 3), farbe)
        self.klinge_m, self.metall_m, self.akzent, self.griff_m = M["sturm"], M["dunkelstahl"], M["kupfer"], M["leder_blau"]
        self.glut, self.hell, self.juwel, self.rune, self.riss = M["g_blitz"], M["g_blitz_hell"], M["g_blitz"], M["z_plasma"], M["r_plasma"]
        self.sehne = M["g_blitz"]
