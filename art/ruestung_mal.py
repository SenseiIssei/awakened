# -*- coding: utf-8 -*-
"""Malwerkzeug fuer den Ruestungsteil.

Gemalt wird auf Flaechen (RGBA, float). Jede Form bekommt eine Fase, Licht von oben links,
einen dunklen Umriss und wird auf eine Farbrampe gerundet, damit es nach Pixelkunst aussieht.
"""
import math
import zlib

import numpy as np


def zufall(*schluessel):
    return np.random.default_rng(zlib.crc32(repr(schluessel).encode("utf8")))


# ---------------------------------------------------------------- Farben

def hexa(s):
    s = s.lstrip("#")
    return np.array([int(s[i:i + 2], 16) / 255.0 for i in (0, 2, 4)])


def _lin(c):
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)


def _gam(c):
    c = np.clip(c, 0, None)
    return np.where(c <= 0.0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - 0.055)


_M1 = np.array([[0.4122214708, 0.5363325363, 0.0514459929],
                [0.2119034982, 0.6806995451, 0.1073969566],
                [0.0883024619, 0.2817188376, 0.6299787005]])
_M2 = np.array([[0.2104542553, 0.7936177850, -0.0040720468],
                [1.9779984951, -2.4285922050, 0.4505937099],
                [0.0259040371, 0.7827717662, -0.8086757660]])
_M1I = np.linalg.inv(_M1)
_M2I = np.linalg.inv(_M2)


def zu_lab(rgb):
    return _M2 @ np.cbrt(_M1 @ _lin(rgb))


def von_lab(lab):
    return np.clip(_gam(_M1I @ ((_M2I @ lab) ** 3)), 0, 1)


def rampe(*stufen, n=8):
    """Farbrampe von dunkel nach hell durch die genannten Stufen."""
    labs = [zu_lab(hexa(s)) for s in stufen]
    out = []
    for i in range(n):
        t = i / (n - 1) * (len(labs) - 1)
        k = min(int(t), len(labs) - 2)
        f = t - k
        out.append(von_lab(labs[k] * (1 - f) + labs[k + 1] * f))
    return np.array(out)


class Mat:
    """Werkstoff: Farbrampe und Oberflaeche."""

    def __init__(self, name, ramp, stil="metall", umriss=None, glut=False):
        self.name = name
        self.ramp = ramp
        self.stil = stil
        self.glut = glut
        self.umriss = ramp[0] * 0.6 if umriss is None else hexa(umriss)

    def als(self, stil):
        return Mat(self.name + "_" + stil, self.ramp, stil, glut=self.glut)

    def ton(self, i):
        return self.ramp[max(0, min(len(self.ramp) - 1, i))]


# ---------------------------------------------------------------- Rauschen

def rauschen(w, h, sx, sy, samen, wrap=False):
    """Weiches Rauschen -1 bis 1."""
    r = zufall("rauschen", samen, sx, sy)
    gw = max(1, int(math.ceil(w / sx)))
    gh = int(math.ceil(h / sy)) + 2
    g = r.uniform(-1, 1, (gh, gw + (0 if wrap else 2)))
    X, Y = np.meshgrid((np.arange(w) + 0.5) / (w / gw if wrap else sx), (np.arange(h) + 0.5) / sy)
    x0 = np.floor(X).astype(int)
    y0 = np.floor(Y).astype(int)
    fx = X - x0
    fy = Y - y0
    fx = fx * fx * (3 - 2 * fx)
    fy = fy * fy * (3 - 2 * fy)
    n = g.shape[1]
    a = g[y0, x0 % n]
    b = g[y0, (x0 + 1) % n]
    c = g[y0 + 1, x0 % n]
    d = g[y0 + 1, (x0 + 1) % n]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def zellen(w, h, groesse, samen, wrap=False):
    """Zellmuster: je Pixel die Nummer der Zelle und der Abstand zur Zellgrenze."""
    r = zufall("zellen", samen, groesse)
    n = max(2, int(w * h / (groesse * groesse)))
    px = r.uniform(0, w, n)
    py = r.uniform(0, h, n)
    X, Y = np.meshgrid(np.arange(w) + 0.5, np.arange(h) + 0.5)
    dx = np.abs(X[..., None] - px)
    if wrap:
        dx = np.minimum(dx, w - dx)
    d = np.hypot(dx, Y[..., None] - py)
    o = np.argsort(d, axis=2)
    e = np.take_along_axis(d, o[..., :2], axis=2)
    return o[..., 0], e[..., 1] - e[..., 0], r.uniform(-1, 1, n)[o[..., 0]]


# ---------------------------------------------------------------- Flaeche

RUNEN = [
    ["..#..", ".#.#.", "#...#", ".#.#.", "..#..", "..#..", "#####"],
    ["..#..", ".###.", "#.#.#", "..#..", "..#..", ".#.#.", "#...#"],
    ["#...#", ".#.#.", "..#..", "..#..", ".#.#.", "#...#", "..#.."],
    ["#####", "..#..", ".#.#.", "#...#", "..#..", "..#..", ".###."],
    [".###.", "#...#", "#.#.#", "#...#", ".###.", "..#..", ".###."],
    ["#.#.#", "#.#.#", ".###.", "..#..", "..#..", ".#.#.", "#...#"],
    ["..#..", ".#.#.", "#...#", "#.#.#", "..#..", "..#..", "####."],
    ["#...#", "##.##", "#.#.#", "#...#", "..#..", ".###.", "..#.."],
]
RUNEN_KLEIN = [
    [".#.", "#.#", ".#.", ".#.", "###"],
    [".#.", "###", ".#.", "#.#", "#.#"],
    ["###", ".#.", "#.#", ".#.", ".#."],
    ["#.#", ".#.", "###", ".#.", "#.#"],
    ["#.#", "#.#", ".#.", ".#.", "###"],
    [".#.", "#.#", "#.#", ".#.", ".#."],
]


class Flaeche:
    def __init__(self, w, h, wrap=False, samen=0):
        self.w, self.h, self.wrap, self.samen = int(w), int(h), wrap, samen
        self.rgb = np.zeros((self.h, self.w, 3))
        self.a = np.zeros((self.h, self.w))
        self.X, self.Y = np.meshgrid(np.arange(self.w) + 0.5, np.arange(self.h) + 0.5)
        self._n = 0

    # ---- Masken
    def _verschoben(self, fn):
        m = fn(self.X)
        if self.wrap:
            m = m | fn(self.X - self.w) | fn(self.X + self.w)
        return m

    def alles(self):
        return np.ones((self.h, self.w), bool)

    def nichts(self):
        return np.zeros((self.h, self.w), bool)

    def rechteck(self, x0, y0, x1, y1):
        Y = self.Y
        return self._verschoben(lambda X: (X > x0) & (X < x1) & (Y > y0) & (Y < y1))

    def ellipse(self, cx, cy, rx, ry=None):
        ry = rx if ry is None else ry
        Y = self.Y
        return self._verschoben(lambda X: ((X - cx) / rx) ** 2 + ((Y - cy) / ry) ** 2 <= 1.0)

    def poly(self, *pts):
        if len(pts) == 1:
            pts = pts[0]

        def f(X):
            m = np.zeros(X.shape, bool)
            n = len(pts)
            for i in range(n):
                x0, y0 = pts[i]
                x1, y1 = pts[(i + 1) % n]
                if y0 == y1:
                    continue
                c = (y0 > self.Y) != (y1 > self.Y)
                xs = (x1 - x0) * (self.Y - y0) / (y1 - y0) + x0
                m ^= c & (X < xs)
            return m
        return self._verschoben(f)

    def linie(self, pts, breite=1.0):
        def f(X):
            d = np.full(X.shape, 1e9)
            for (x0, y0), (x1, y1) in zip(pts[:-1], pts[1:]):
                dx, dy = x1 - x0, y1 - y0
                L = dx * dx + dy * dy
                t = np.clip(((X - x0) * dx + (self.Y - y0) * dy) / L, 0, 1) if L else 0
                d = np.minimum(d, np.hypot(X - x0 - t * dx, self.Y - y0 - t * dy))
            return d <= breite / 2 + 1e-6
        return self._verschoben(f)

    def bogen(self, cx, cy, r, a0, a1, breite=1.0, ry=None, schritte=24):
        ry = r if ry is None else ry
        pts = [(cx + r * math.cos(math.radians(a0 + (a1 - a0) * i / schritte)),
                cy + ry * math.sin(math.radians(a0 + (a1 - a0) * i / schritte))) for i in range(schritte + 1)]
        return self.linie(pts, breite)

    def ring(self, cx, cy, r, breite, ry=None):
        ry = r if ry is None else ry
        return self.ellipse(cx, cy, r, ry) & ~self.ellipse(cx, cy, r - breite, ry - breite)

    def spirale(self, cx, cy, r0, r1, umdrehungen, breite=1.0, start=0):
        n = int(26 * umdrehungen)
        pts = []
        for i in range(n + 1):
            t = i / n
            a = math.radians(start + 360 * umdrehungen * t)
            r = r0 + (r1 - r0) * t
            pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
        return self.linie(pts, breite)

    def stern(self, cx, cy, r, ri, zacken, start=-90):
        pts = []
        for i in range(zacken * 2):
            a = math.radians(start + 180 * i / zacken)
            q = r if i % 2 == 0 else ri
            pts.append((cx + q * math.cos(a), cy + q * math.sin(a)))
        return self.poly(pts)

    def zahnrad(self, cx, cy, r, zaehne=8, zahn=2.0, loch=0.0, start=0.0):
        def f(X):
            dx, dy = X - cx, self.Y - cy
            d = np.hypot(dx, dy)
            w = (np.arctan2(dy, dx) / (2 * math.pi) * zaehne + start) % 1.0
            rr = np.where(w < 0.5, r, r - zahn)
            return (d <= rr) & (d >= loch)
        return self._verschoben(f)

    def spiegel(self, m, achse):
        """Maske an der senkrechten Achse x=achse gespiegelt."""
        idx = (2 * achse - 1 - np.arange(self.w)).astype(int)
        if self.wrap:
            return m[:, idx % self.w]
        ok = (idx >= 0) & (idx < self.w)
        return m[:, np.clip(idx, 0, self.w - 1)] & ok[None, :]

    def schieb(self, m, dx, dy):
        out = np.zeros_like(m)
        h, w = m.shape
        if self.wrap:
            m2 = np.roll(m, dx, axis=1)
        else:
            m2 = np.zeros_like(m)
            if dx >= 0:
                m2[:, dx:] = m[:, :w - dx] if dx else m
            else:
                m2[:, :dx] = m[:, -dx:]
        if dy >= 0:
            out[dy:] = m2[:h - dy] if dy else m2
        else:
            out[:dy] = m2[-dy:]
        return out

    def dick(self, m, n=1):
        for i in range(n):
            e = m | self.schieb(m, 1, 0) | self.schieb(m, -1, 0) | self.schieb(m, 0, 1) | self.schieb(m, 0, -1)
            if i % 2 == 1:
                e = e | self.schieb(m, 1, 1) | self.schieb(m, -1, 1) | self.schieb(m, 1, -1) | self.schieb(m, -1, -1)
            m = e
        return m

    def _pad(self, f, offen, wert):
        p = np.pad(f, 1, mode="edge")
        if self.wrap:
            p[:, 0] = p[:, -2]
            p[:, -1] = p[:, 1]
        else:
            if "l" not in offen:
                p[:, 0] = wert
            if "r" not in offen:
                p[:, -1] = wert
        if "o" not in offen:
            p[0] = wert
        if "u" not in offen:
            p[-1] = wert
        return p

    def abstand(self, m, n=6, offen=""):
        d = np.zeros(m.shape)
        cur = m.copy()
        for i in range(n):
            d += cur
            p = self._pad(cur, offen, False)
            c = p[1:-1, 1:-1] & p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]
            if i % 2 == 1:
                c &= p[:-2, :-2] & p[2:, 2:] & p[:-2, 2:] & p[2:, :-2]
            cur = c
            if not cur.any():
                break
        return d

    # ---- Malen
    def setz(self, m, farbe, deck=1.0):
        m = np.asarray(m)
        k = m.astype(float) * deck
        ka = k[..., None]
        self.rgb = self.rgb * (1 - ka) + np.asarray(farbe) * ka
        self.a = np.maximum(self.a, (k > 0.02) * 1.0 * (self.a >= 0) * np.where(k > 0.02, 1.0, 0))

    def misch(self, m, farbe, deck=0.5):
        """Nur auf schon Bemaltem mischen."""
        k = (np.asarray(m).astype(float) * deck * (self.a > 0))[..., None]
        self.rgb = self.rgb * (1 - k) + np.asarray(farbe) * k

    def mal(self, m, faktor):
        """Helligkeit auf schon Bemaltem aendern."""
        k = np.asarray(m)[..., None]
        self.rgb = np.where(k, np.clip(self.rgb * faktor, 0, 1), self.rgb)

    def loch(self, m):
        self.a = np.where(m, 0.0, self.a)

    def _stil(self, stil, m, d, licht):
        w, h = self.w, self.h
        self._n += 1
        s = (self.samen, self._n)
        W = self.wrap
        if stil == "metall":
            return 0.045 * rauschen(w, h, 7, 2, s, W) + 0.03 * rauschen(w, h, 3, 5, (s, 1), W)
        if stil == "blank":
            z = rauschen(w, h, 9, 9, s, W)
            return 0.07 * z + 0.16 * ((d >= 2) & (d <= 3) & (licht > 0.35))
        if stil == "rau":
            return 0.09 * rauschen(w, h, 3, 3, s, W) + 0.07 * rauschen(w, h, 1, 1, (s, 1), W)
        if stil == "leder":
            z = rauschen(w, h, 4, 4, s, W)
            p = rauschen(w, h, 1, 1, (s, 1), W)
            return 0.09 * z - 0.10 * (p > 0.82) + 0.06 * (p < -0.85)
        if stil == "stoff":
            z = rauschen(w, h, 5, 14, s, W)
            g = ((np.arange(h)[:, None] + np.arange(w)[None, :]) % 2) * 0.03
            return 0.16 * np.sin(z * 4.5) + g
        if stil == "samt":
            z = rauschen(w, h, 6, 10, s, W)
            return 0.13 * np.sin(z * 4.0)
        if stil == "knochen":
            z = rauschen(w, h, 5, 4, s, W)
            p = rauschen(w, h, 1, 1, (s, 1), W)
            return 0.08 * z - 0.16 * (p > 0.86)
        if stil == "stein":
            z = rauschen(w, h, 5, 4, s, W)
            p = rauschen(w, h, 1, 1, (s, 1), W)
            return 0.11 * z + 0.05 * p - 0.14 * (p > 0.88)
        if stil == "chitin":
            z = rauschen(w, h, 8, 3, s, W)
            return 0.05 * z + 0.30 * ((d >= 2) & (d <= 3) & (licht > 0.3)) - 0.06 * (d >= 4)
        if stil == "kristall":
            _, kante, z = zellen(w, h, 6, s, W)
            return 0.17 * z + 0.10 * (kante < 0.8)
        if stil == "obsidian":
            _, kante, z = zellen(w, h, 7, s, W)
            return 0.13 * z + 0.17 * ((kante < 0.7) & (z > 0))
        if stil == "fell":
            z = rauschen(w, h, 2, 5, s, W)
            q = rauschen(w, h, 1, 3, (s, 2), W)
            return 0.16 * z + 0.13 * q
        if stil == "salz":
            _, kante, z = zellen(w, h, 4, s, W)
            p = rauschen(w, h, 1, 1, (s, 1), W)
            return 0.13 * z + 0.10 * (p > 0.8)
        return np.zeros((h, w))

    def form(self, m, mat, kante=2, relief=1.0, verlauf=0.15, ton=0.0, umriss=True, schatten=True,
             aussen=False, offen="", stil=None, innen=False, rund=0.0):
        """Eine Platte mit Fase, Licht von oben links, dunklem Umriss."""
        m = np.asarray(m)
        if not m.any():
            return m
        d = self.abstand(m, max(kante + 3, 6), offen)
        hh = np.minimum(d, kante)
        p = self._pad(hh, offen, 0.0)
        gx = p[1:-1, 2:] - p[1:-1, :-2]
        gy = p[2:, 1:-1] - p[:-2, 1:-1]
        licht = (gx * 0.75 + gy * 1.05)
        ys = np.where(m.any(axis=1))[0]
        y0, y1 = ys[0], ys[-1] + 1
        t = (self.Y - y0) / max(1, y1 - y0)
        lum = 0.52 + ton + verlauf * (0.5 - t) * 2 * 0.8 + 0.115 * relief * licht
        if rund:
            # sanfte Woelbung ueber die ganze Form
            q = np.minimum(d, 6.0)
            for _ in range(2):
                pq = self._pad(q, offen, 0.0)
                q = (pq[1:-1, 1:-1] * 2 + pq[:-2, 1:-1] + pq[2:, 1:-1] + pq[1:-1, :-2] + pq[1:-1, 2:]) / 6
            pq = self._pad(q, offen, 0.0)
            lum += rund * 0.075 * ((pq[1:-1, 2:] - pq[1:-1, :-2]) * 0.75 + (pq[2:, 1:-1] - pq[:-2, 1:-1]) * 1.05)
        lum += self._stil(stil or mat.stil, m, d, licht)
        n = len(mat.ramp)
        idx = np.clip(np.rint(lum * (n - 1)), 1, n - 1).astype(int)
        if innen:
            idx = np.where(d <= 1, 0, idx)
        farbe = mat.ramp[idx]
        if umriss:
            um = self.dick(m) & ~m
            if not aussen:
                um &= self.a > 0
            self.setz(um, mat.umriss)
        if schatten:
            s = (self.schieb(m, 1, 2) | self.schieb(m, 0, 2) | self.schieb(m, 1, 1)) & ~m & (self.a > 0)
            self.mal(s & ~self.dick(m), 0.70)
        self.rgb = np.where(m[..., None], farbe, self.rgb)
        self.a = np.where(m, 1.0, self.a)
        return m

    def sym(self, m, achse, *a, **k):
        """Form und Spiegelbild getrennt malen."""
        self.form(m, *a, **k)
        self.form(self.spiegel(m, achse), *a, **k)
        return m

    def gravur(self, m, tiefe=0.55, licht=0.22):
        """Eingravierte Linie: dunkle Rille, heller Rand darunter."""
        m = np.asarray(m)
        hell = (self.schieb(m, 1, 1) | self.schieb(m, 0, 1)) & ~m
        self.misch(hell, (1, 1, 1), licht)
        self.mal(m, tiefe)

    def fein(self, m, mat, i):
        """Linie in einem festen Rampenton."""
        self.setz(m, mat.ton(i))

    def zier(self, m, mat, verlauf=0.2):
        """Schmale Zierkante: hell oben links, dunkel unten rechts, mit Umriss."""
        self.form(m, mat, kante=1, relief=1.5, verlauf=verlauf, schatten=False)

    def niete(self, x, y, mat, gross=False):
        x, y = int(x), int(y)
        n = len(mat.ramp) - 1
        def p(px, py, f):
            if self.wrap:
                px %= self.w
            if 0 <= px < self.w and 0 <= py < self.h:
                self.rgb[py, px] = f
                self.a[py, px] = 1
        if gross:
            for ix in range(-1, 4):
                for iy in range(-1, 4):
                    if (ix in (-1, 3)) and (iy in (-1, 3)):
                        continue
                    if ix in (-1, 3) or iy in (-1, 3):
                        p(x + ix, y + iy, mat.umriss)
            for ix in range(3):
                for iy in range(3):
                    p(x + ix, y + iy, mat.ton(n - 1 - ix - iy))
            p(x, y, mat.ton(n))
        else:
            p(x, y + 2, mat.umriss); p(x + 1, y + 2, mat.umriss); p(x + 2, y + 1, mat.umriss)
            p(x, y, mat.ton(n)); p(x + 1, y, mat.ton(n - 3)); p(x, y + 1, mat.ton(n - 3)); p(x + 1, y + 1, mat.ton(1))

    def naht(self, pts, mat, ton=6, schritt=3):
        """Gestrichelte Naht entlang eines Pfads."""
        m = self.linie(pts, 1.0)
        muster = ((np.floor(self.X) + np.floor(self.Y)) % schritt) < schritt - 1
        self.setz(m & muster, mat.ton(ton))
        self.mal(self.schieb(m & muster, 0, 1) & ~m, 0.8)

    def glut(self, m, mat, hof=3, kraft=0.55):
        """Leuchtende Form mit Hof."""
        m = np.asarray(m)
        cur = m
        for i in range(1, hof + 1):
            n = self.dick(cur, 1)
            self.misch(n & ~cur, mat.ton(4), kraft / i)
            cur = n
        d = self.abstand(m, 4)
        n = len(mat.ramp)
        i = np.clip(n - 4 + d.astype(int), 0, n - 1)
        self.rgb = np.where(m[..., None], mat.ramp[i], self.rgb)
        self.a = np.where(m, 1.0, self.a)

    def juwel(self, cx, cy, r, mat, fassung=None, ry=None, raute=False):
        ry = r if ry is None else ry
        def mk(a, b):
            if raute:
                return self.poly((cx, cy - b), (cx + a, cy), (cx, cy + b), (cx - a, cy))
            return self.ellipse(cx, cy, a, b)
        if fassung is not None:
            self.form(mk(r + 1.7, ry + 1.7), fassung, kante=1, relief=1.4)
        m = mk(r, ry)
        self.form(m, mat, kante=1, relief=-0.5, verlauf=-0.28, stil="glatt", schatten=False, umriss=fassung is not None)
        n = len(mat.ramp)
        self.setz(m & (np.hypot(self.X - cx + r * 0.35, self.Y - cy + ry * 0.4) < max(0.75, r * 0.32)), mat.ton(n - 1))
        self.setz(m & (np.hypot(self.X - cx - r * 0.35, self.Y - cy - ry * 0.5) < max(0.6, r * 0.25)), mat.ton(n - 2))

    def rune(self, x, y, i, mat, gluehend=True, klein=False, hof=2, kraft=0.5):
        z = (RUNEN_KLEIN if klein else RUNEN)
        z = z[i % len(z)]
        m = self.nichts()
        for r, zeile in enumerate(z):
            for s, c in enumerate(zeile):
                if c == "#":
                    px, py = int(x) + s, int(y) + r
                    if self.wrap:
                        px %= self.w
                    if 0 <= px < self.w and 0 <= py < self.h:
                        m[py, px] = True
        if gluehend:
            self.glut(m, mat, hof, kraft)
            self.setz(m, mat.ton(len(mat.ramp) - 2))
        else:
            self.gravur(m)
        return m

    def stempel(self, x, y, zeilen, mats, spiegeln=False):
        """Handgezeichnetes Pixelbild. mats: {zeichen: (mat, ton)} oder Mat fuer Ziffern als Ton."""
        for r, zeile in enumerate(zeilen):
            if spiegeln:
                zeile = zeile[::-1]
            for s, c in enumerate(zeile):
                if c in ". ":
                    continue
                px, py = int(x) + s, int(y) + r
                if self.wrap:
                    px %= self.w
                if not (0 <= px < self.w and 0 <= py < self.h):
                    continue
                if isinstance(mats, Mat):
                    f = mats.umriss if c == "#" else mats.ton(int(c))
                else:
                    e = mats[c]
                    f = e[0].ton(e[1]) if isinstance(e, tuple) else e
                self.rgb[py, px] = f
                self.a[py, px] = 1

    # ---- Fuellmuster
    def schuppen(self, m, mat, sx=8, sy=5, ton=0.0, spitz=False, kontrast=1.0, verlauf=0.12):
        m = np.asarray(m)
        Y, X = self.Y, self.X
        lum = np.zeros(m.shape)
        best = np.full(m.shape, False)
        kant = np.zeros(m.shape, bool)
        r0 = np.floor(Y / sy).astype(int)
        # Oben liegende Reihen ueberdecken die unteren
        for off in (1, 0):
            r = r0 - off
            xo = np.where(r % 2 == 0, 0.0, sx / 2)
            u = (((X + xo) % sx) / sx - 0.5) * 2
            v = (Y - r * sy) / (sy * 1.75)
            if spitz:
                rand = 1.0 - np.abs(u) * 0.75
            else:
                rand = 0.35 + 0.65 * np.sqrt(np.clip(1 - u * u, 0, 1))
            drin = (v <= rand) & ~best
            e = (rand - v) * sy * 1.75
            l = 0.50 + 0.20 * (0.5 - v) * -1.0 * kontrast - u * 0.10 * kontrast
            l = np.where(e < 2.0, l + 0.22 * kontrast - 0.10 * u, l)
            k = e < 0.95
            lum = np.where(drin, l, lum)
            kant = np.where(drin, k, kant)
            best = best | drin
        ys = np.where(m.any(axis=1))[0]
        if not len(ys):
            return m
        t = (Y - ys[0]) / max(1, ys[-1] + 1 - ys[0])
        lum = lum + ton + verlauf * (0.5 - t) + 0.04 * rauschen(self.w, self.h, 3, 3, (self.samen, "sch", sx), self.wrap)
        n = len(mat.ramp)
        idx = np.clip(np.rint(lum * (n - 1)), 1, n - 1).astype(int)
        f = np.where(kant[..., None], mat.ramp[0], mat.ramp[idx])
        self.rgb = np.where(m[..., None], f, self.rgb)
        self.a = np.where(m, 1.0, self.a)
        return m

    def kette(self, m, mat, ton=0.0, verlauf=0.15):
        muster = np.array([[0.25, 0.78, 0.62, 0.25],
                           [0.72, 0.16, 0.16, 0.50],
                           [0.58, 0.16, 0.16, 0.40],
                           [0.25, 0.50, 0.42, 0.25]])
        xi = np.floor(self.X).astype(int)
        yi = np.floor(self.Y).astype(int)
        r = yi // 3
        v = muster[yi % 3, (xi + (r % 2) * 2) % 4]
        t = self.Y / self.h
        lum = v + ton + verlauf * (0.5 - t)
        n = len(mat.ramp)
        idx = np.clip(np.rint(lum * (n - 1)), 0, n - 1).astype(int)
        self.rgb = np.where(m[..., None], mat.ramp[idx], self.rgb)
        self.a = np.where(m, 1.0, self.a)
        return m

    def steppung(self, m, mat, groesse=6, ton=0.0):
        """Rautensteppung mit Knoepfen."""
        u = (self.X + self.Y) % groesse
        v = (self.X - self.Y) % groesse
        fu = np.minimum(u, groesse - u)
        fv = np.minimum(v, groesse - v)
        naht = (fu < 0.8) | (fv < 0.8)
        lum = 0.50 + ton + 0.10 * (np.minimum(fu, fv) > 1.6) + 0.12 * ((u < groesse * 0.45) & (v > groesse * 0.45)) \
            - 0.10 * ((u > groesse * 0.6) & (v < groesse * 0.4)) + 0.10 * (0.5 - self.Y / self.h)
        lum = np.where(naht, 0.22 + ton, lum)
        n = len(mat.ramp)
        idx = np.clip(np.rint(lum * (n - 1)), 0, n - 1).astype(int)
        self.rgb = np.where(m[..., None], mat.ramp[idx], self.rgb)
        self.a = np.where(m, 1.0, self.a)
        return m

    def wicklung(self, m, mat, hoehe=4, neigung=0.25, ton=0.0):
        """Bandagen: schraege, ueberlappende Streifen."""
        t = (self.Y + self.X * neigung)
        v = (t % hoehe) / hoehe
        k = np.floor(t / hoehe).astype(int)
        r = zufall("wick", self.samen).uniform(-0.09, 0.09, 256)[k % 256]
        lum = 0.62 + ton - 0.34 * v + r + 0.05 * rauschen(self.w, self.h, 3, 2, (self.samen, "wi"), self.wrap)
        lum = np.where(v > 1 - 1.0 / hoehe, 0.14, lum)
        n = len(mat.ramp)
        idx = np.clip(np.rint(lum * (n - 1)), 0, n - 1).astype(int)
        self.rgb = np.where(m[..., None], mat.ramp[idx], self.rgb)
        self.a = np.where(m, 1.0, self.a)
        return m

    def federn(self, m, mat, sx=6, sy=9, ton=0.0):
        self.schuppen(m, mat, sx, sy, ton, spitz=False, kontrast=1.1)
        r = np.floor(self.Y / sy).astype(int)
        for off in (0,):
            xo = np.where(r % 2 == 0, 0.0, sx / 2)
            u = np.floor((self.X + xo) % sx)
            self.mal(m & (u == sx // 2), 0.72)
        return m

    def netz(self, cx, cy, r, speichen=8, ringe=4, start=0.0, bauch=0.82):
        """Spinnennetz als Maske."""
        cx, cy = math.floor(cx) + 0.5, math.floor(cy) + 0.5
        m = self.nichts()
        pkt = []
        for i in range(speichen):
            a = math.radians(start + 360 * i / speichen)
            pkt.append((math.cos(a), math.sin(a)))
            m |= self.linie([(cx, cy), (cx + r * pkt[-1][0], cy + r * pkt[-1][1])], 0.96)
        for k in range(1, ringe + 1):
            q = r * k / (ringe + 0.4)
            for i in range(speichen):
                a, b = pkt[i], pkt[(i + 1) % speichen]
                mx, my = (a[0] + b[0]) / 2 * bauch, (a[1] + b[1]) / 2 * bauch
                m |= self.linie([(cx + q * a[0], cy + q * a[1]), (cx + q * mx, cy + q * my),
                                 (cx + q * b[0], cy + q * b[1])], 0.96)
        return m

    def blitz(self, x0, y0, x1, y1, n=5, aus=3.0, breite=1.2, samen=0):
        r = zufall("blitz", samen, x0, y0)
        pts = [(x0, y0)]
        L = math.hypot(x1 - x0, y1 - y0) or 1
        nx, ny = -(y1 - y0) / L, (x1 - x0) / L
        for i in range(1, n):
            t = i / n
            o = aus * (1 if i % 2 else -1) * r.uniform(0.5, 1.0)
            pts.append((x0 + (x1 - x0) * t + nx * o, y0 + (y1 - y0) * t + ny * o))
        pts.append((x1, y1))
        return self.linie(pts, breite)

    def risse(self, m, samen, groesse=9, breite=0.9):
        """Rissnetz innerhalb einer Maske (Zellgrenzen)."""
        _, kante, _ = zellen(self.w, self.h, groesse, (self.samen, samen), self.wrap)
        return m & (kante < breite)

    # ---- Ausgabe
    def teil(self, x0, y0, x1, y1):
        f = Flaeche(x1 - x0, y1 - y0)
        xs = np.arange(x0, x1) % self.w if self.wrap else np.arange(x0, x1)
        f.rgb = self.rgb[y0:y1][:, xs].copy()
        f.a = self.a[y0:y1][:, xs].copy()
        return f

    def dreh(self, kx=False, ky=False):
        f = Flaeche(self.w, self.h)
        f.rgb, f.a = self.rgb.copy(), self.a.copy()
        if kx:
            f.rgb, f.a = f.rgb[:, ::-1], f.a[:, ::-1]
        if ky:
            f.rgb, f.a = f.rgb[::-1], f.a[::-1]
        return f

    def leg(self, f, x, y):
        self.rgb[y:y + f.h, x:x + f.w] = f.rgb
        self.a[y:y + f.h, x:x + f.w] = f.a

    def u8(self):
        out = np.zeros((self.h, self.w, 4), np.uint8)
        a = self.a > 0.5
        out[..., :3] = np.clip(np.rint(self.rgb * 255), 0, 255)
        out[..., 3] = a * 255
        out[~a] = 0
        return out
