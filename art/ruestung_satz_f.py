# -*- coding: utf-8 -*-
"""Acht weitere Reiche: Himmelswerft, Pilzgruft, Dornenglashaus, Kettengefaengnis,
Sturmkarawane, Spiegelarchiv, Maskenzirkus, Walkadaver."""
from ruestung_basis import *
from ruestung_mal import rauschen, zellen

# Werft
mat("planke", "stoff", "#23130a", "#4a2c16", "#7d5029", "#ad7a44", "#dcb37a")
mat("mahagoni", "stoff", "#1e0a08", "#471a12", "#7a3320", "#ab5636", "#dc946a")
mat("segel", "stoff", "#5b4f3c", "#978a6f", "#cdc1a2", "#eee5cb", "#fffdf2")
mat("tau", "stoff", "#3a2a14", "#6f5430", "#a88452", "#d4b484", "#f2e0bb")
# Pilz
mat("hut", "samt", "#2a0c10", "#5c1b1c", "#9c3a2a", "#d0693f", "#f6b27a")
mat("myzel", "fell", "#3d3a44", "#75707c", "#b1aab0", "#ddd6d4", "#ffffff")
mat("lamelle", "stoff", "#4b3a3a", "#8a6f66", "#c4a892", "#ecd9c0", "#fffaf0")
mat("gruftholz", "stein", "#0e0d12", "#23212a", "#3f3c47", "#625d67", "#968f97")
mat("spore", "glatt", "#003c50", "#0083a8", "#24c8dc", "#9ff4f0", "#f5fffb", glut=True)
# Dorn
mat("glas", "kristall", "#07301f", "#12603c", "#2c9c62", "#74d69a", "#dcffe6")
mat("gusseisen", "metall", "#0a120e", "#18261f", "#2c4136", "#4c6858", "#86a692")
mat("ranke", "glatt", "#0c1f0c", "#1d431b", "#37702c", "#62a347", "#a9d77a")
mat("rose", "samt", "#33020d", "#7a0c22", "#c4213c", "#f0606c", "#ffc4bf")
mat("glasglut", "glatt", "#044a2a", "#0c9c54", "#35ec8a", "#a8ffcf", "#f4fff8", glut=True)
# Kette
mat("kerkereisen", "rau", "#0d0f14", "#1f232c", "#3a414e", "#616a79", "#a0a9b6")
mat("seele", "glatt", "#06245c", "#0f55bd", "#2f9bff", "#8fd6ff", "#f2fcff", glut=True)
mat("sackleinen", "stoff", "#1b1a1c", "#37353a", "#5a575c", "#858085", "#b7b1b0")
# Duene
mat("rotsand", "samt", "#320b08", "#6c1d12", "#ab3a1f", "#dd6f3b", "#f9b97c")
mat("tuerkkageroude", "samt", "#042a30", "#0a5860", "#12939a", "#44cfc9", "#baf7ea")
mat("kamelleder", "leder", "#2a1508", "#5c3416", "#96602c", "#c8924f", "#efc98c")
# Spiegel
mat("spiegel", "glatt", "#2c3a52", "#64789a", "#a9bdd6", "#e0ecf7", "#ffffff")
mat("buchleder", "leder", "#14131f", "#2a2940", "#474766", "#6e6f93", "#a6a8c6")
mat("spiegelglut", "glatt", "#3a4a90", "#7b92e0", "#b8ceff", "#e8f2ff", "#ffffff", glut=True)
# Maske
mat("porzellan", "glatt", "#6b5a5c", "#a99694", "#dfd0c8", "#f8f0e8", "#ffffff")
mat("zirkusrot", "samt", "#3a0410", "#84101f", "#c8202e", "#f05548", "#ffb09a")
mat("zirkusweiss", "samt", "#6c5d62", "#a8989a", "#ddd2cd", "#f7f1ea", "#ffffff")
mat("lampion", "glatt", "#5a1e00", "#c05a00", "#ffac24", "#ffe07a", "#fffbe0", glut=True)
# Wal
mat("walhaut", "chitin", "#05101a", "#0d2233", "#1a3a52", "#315d7a", "#6c9ab2")
mat("walbein", "knochen", "#4a4436", "#857c66", "#c0b69a", "#e8e0c8", "#fffdf0")
mat("fleisch", "leder", "#2c0712", "#641426", "#a02c40", "#d05a62", "#f2a39a")
mat("biolicht", "glatt", "#003f52", "#0090a4", "#1cf0d0", "#9affe8", "#f4fffc", glut=True)


def rosette(f, x, y, r, m=None, mitte=None):
    """Rose aus drei Blattkreisen."""
    m = m or M["rose"]
    for k, (rr, n, vs) in enumerate(((1.0, 6, 0), (0.66, 5, 20), (0.34, 3, 50))):
        for i in range(n):
            w = math.radians(360 * i / n + vs)
            f.form(f.ellipse(x + r * rr * 0.55 * math.cos(w), y + r * rr * 0.55 * math.sin(w), r * 0.46 * (1.1 - 0.2 * k)), m, kante=1, relief=1.2, ton=0.08 * k - 0.06, schatten=k == 0)
    if mitte is not None:
        f.glut(f.ellipse(x, y, max(0.9, r * 0.18)), mitte, 1, 0.4)


def dornranke(f, pts, m, breite=2.2, schritt=5, l=3.2):
    f.form(f.linie(pts, breite), m, kante=1, relief=1.3)
    n = 0
    for (x0, y0), (x1, y1) in zip(pts[:-1], pts[1:]):
        L = math.hypot(x1 - x0, y1 - y0)
        if L < 1e-6:
            continue
        ux, uy = (x1 - x0) / L, (y1 - y0) / L
        t = schritt * 0.5
        while t < L:
            s = 1 if n % 2 else -1
            x, y = x0 + ux * t, y0 + uy * t
            f.form(f.poly((x - ux * 1.2, y - uy * 1.2), (x + ux * 1.4, y + uy * 1.4), (x - uy * s * l + ux, y + ux * s * l + uy)), m, kante=1, ton=0.12, schatten=False)
            t += schritt
            n += 1


def kettenglieder(f, pts, m, gl=4.6, b=3.2):
    """Grosse Kettenglieder entlang eines Pfads."""
    n = 0
    for (x0, y0), (x1, y1) in zip(pts[:-1], pts[1:]):
        L = math.hypot(x1 - x0, y1 - y0)
        ux, uy = (x1 - x0) / L, (y1 - y0) / L
        k = max(1, int(round(L / (gl * 0.82))))
        for i in range(k):
            t = (i + 0.5) / k * L
            x, y = x0 + ux * t, y0 + uy * t
            if n % 2 == 0:
                w = math.atan2(uy, ux)
                pts2 = []
                for a in range(12):
                    aa = 2 * math.pi * a / 12
                    ex, ey = gl * 0.62 * math.cos(aa), b * 0.6 * math.sin(aa)
                    pts2.append((x + ex * math.cos(w) - ey * math.sin(w), y + ex * math.sin(w) + ey * math.cos(w)))
                q = f.poly(pts2)
                pts3 = []
                for a in range(12):
                    aa = 2 * math.pi * a / 12
                    ex, ey = gl * 0.30 * math.cos(aa), b * 0.22 * math.sin(aa)
                    pts3.append((x + ex * math.cos(w) - ey * math.sin(w), y + ex * math.sin(w) + ey * math.cos(w)))
                f.form(q & ~f.poly(pts3), m, kante=1, relief=1.4)
            else:
                f.form(f.linie([(x - ux * gl * 0.5, y - uy * gl * 0.5), (x + ux * gl * 0.5, y + uy * gl * 0.5)], 1.7), m, kante=1, relief=1.4, ton=-0.06)
            n += 1


def grinsen(f, x, y, b, h, zaehne=7, gold=None):
    """Breites Grinsen mit Zaehnen."""
    q = f.poly((x - b, y - h * 0.35), (x - b * 0.6, y), (x, y + h * 0.12), (x + b * 0.6, y), (x + b, y - h * 0.35), (x + b * 0.72, y + h * 0.5), (x, y + h * 0.85), (x - b * 0.72, y + h * 0.5))
    f.form(f.dick(q), M["zirkusrot"], kante=1, schatten=False)
    f.setz(q, M["dunkel"].ton(0))
    ober = q & f.schieb(q, 0, -1) & (f.Y < y + h * 0.42 - np.abs(f.X - x) * 0.12)
    f.setz(ober, M["porzellan"].ton(6))
    for i in range(zaehne + 1):
        xx = x - b + 2 * b * i / zaehne
        f.setz(ober & (np.abs(f.X - xx) < 0.5), M["porzellan"].ton(1))
    return q


class Werft(Satz):
    akzent = "#8cc8ff"
    HZ, HZ2 = "planke", "mahagoni"

    def planken(self, f, m, mt, h=6, ton=0.0):
        m = np.asarray(m)
        for k in range(0, f.h, h):
            q = m & f.rechteck(-1, k, f.w + 1, k + h)
            if q.any():
                f.form(q, mt, kante=1, ton=ton + 0.06 * ((k // h) % 2) - 0.03, umriss=False, schatten=False)
                f.mal(q & (f.Y > k + h - 1), 0.5)
        r = zufall(f.samen, "pl")
        for k in range(0, f.h, h):
            x = int(r.integers(0, f.w))
            f.mal(m & f.rechteck(x, k, x + 1, k + h - 1), 0.55)
            for dx in (-2, 2):
                f.setz(m & f.rechteck(x + dx, k + 2, x + dx + 1, k + 3), M["kupfer"].ton(5))

    def brust(self):
        K, A = self.K, self.A
        ho, ku, se, ta, bl, me = M[self.HZ], M["kupfer"], M["segel"], M["tau"], M["blitz"], M["messing"]
        platte_rundum(K, M["dunkelleder"])
        # Rumpfplanken, zum Kiel hin geschwungen
        for k in reversed(range(6)):
            y = 2 + 6 * k
            q = K.poly((15, y), (32, y + 5), (49, y), (49, y + 7), (32, y + 12.5), (15, y + 7))
            K.form(q, ho if k % 2 else M[self.HZ2], kante=1, relief=1.1, ton=0.05)
            for x in (19, 45):
                K.niete(x, y + 2 + abs(x - 32) * -0.0, ku)
        for x0 in (0, 48):
            self.planken(K, K.rechteck(x0, 2, x0 + 16, 40), ho)
        # Kielbalken mit Kupferbeschlag und Blitzableiter
        K.form(K.poly((30, 0), (34, 0), (35, 34), (32, 41), (29, 34)), ku, kante=2, rund=1)
        for y in (6, 16, 26):
            K.form(K.rechteck(27, y, 37, y + 3), me, kante=1, relief=1.3)
            K.niete(28, y, ku); K.niete(34, y, ku)
        K.form(K.ellipse(32, 12.5, 4.6), me, kante=1, relief=1.3)
        K.glut(K.poly((33.6, 8.5), (30, 13), (32, 13), (30.6, 17), (34.6, 11.8), (32.6, 11.8)), bl, 2, 0.5)
        # Segeltuchschaerpe und Tau
        K.form(K.poly((16, -1), (26, -1), (49, 30), (49, 40)), se, kante=2, offen="o")
        l = K.linie([(21, 0), (48, 34)], 1)
        K.mal(l, 0.8)
        K.form(K.rechteck(-1, 40, 97, 45), ta, kante=1)
        K.mal(K.rechteck(-1, 40, 97, 45) & (((K.X - K.Y) % 4) < 1.3), 0.62)
        K.form(K.rechteck(28, 39, 36, 46), me, kante=1, relief=1.3)
        # Ruecken: Steuerrad vor Segel
        K.form(K.poly((66, 2), (94, 2), (92, 20), (95, 38), (65, 38), (68, 20)), se, kante=2, rund=0.8)
        for x in (72, 80, 88):
            K.naht([(x, 4), (x, 36)], ta, 2)
        for i in range(8):
            w = math.radians(45 * i)
            K.form(K.linie([(80, 20), (80 + 14 * math.cos(w), 20 + 14 * math.sin(w))], 2.2), M[self.HZ2], kante=1, relief=1.3)
        K.form(K.ring(80, 20, 10.5, 2.8), ho, kante=1, relief=1.3)
        K.form(K.ellipse(80, 20, 3.6), ku, kante=1, relief=1.3)
        K.glut(K.ellipse(80, 20, 1.6), bl, 2)
        self.Ko.form(self.Ko.alles(), ho, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 8), ta, kante=2)
        self.Ku.form(self.Ku.alles(), M["dunkelleder"])
        # Arme: Segeltuch, Bugschulter
        aermel(A, se, ton=-0.1)
        for k in reversed(range(3)):
            q = spitzband(A, AA, 21 - 2 * k, -2 + 6 * k, 5 + 6 * k, 4)
            A.form(q, ho if k % 2 else M[self.HZ2], kante=2, offen="o" if not k else "")
            for dx in (-10, 8):
                A.niete(AA + dx, 1 + 6 * k, ku)
        A.form(A.rechteck(AA - 2, -2, AA + 2, 20), ku, kante=1, rund=1, offen="o")
        A.glut(A.blitz(AA, 18, AA - 2, 29, 4, 2, 1.2), bl, 2)
        A.form(A.rechteck(-1, 26, 65, 29), ta, kante=1)
        A.mal(A.rechteck(-1, 26, 65, 29) & (((A.X - A.Y) % 4) < 1.3), 0.62)
        stulpe(A, M["leder"], ku, y0=31, y1=43, tief=-4, handschuh=M["dunkelleder"], nieten=ku)
        self.Ao.form(self.Ao.alles(), M[self.HZ2], kante=3)
        self.Au.form(self.Au.alles(), M["dunkelleder"])

    def beine(self):
        H, L = self.H, self.L
        ho, ku, se, ta, bl, me = M[self.HZ], M["kupfer"], M["segel"], M["tau"], M["blitz"], M["messing"]
        platte_rundum(H, M["dunkelleder"], 26, 48, offen="u")
        H.form(H.rechteck(-1, 29, 97, 34), ta, kante=1)
        H.mal(H.rechteck(-1, 29, 97, 34) & (((H.X - H.Y) % 4) < 1.3), 0.62)
        H.form(H.ring(32, 31.5, 4, 1.8), me, kante=1, relief=1.3)
        hose(L, se, ton=-0.16)
        for k in reversed(range(3)):
            q = bogenband(L, 14, 17, 6 * k - 2, 5 + 6 * k, 3)
            L.form(q, ho if k % 2 else M[self.HZ2], kante=1, offen="o" if not k else "")
            L.niete(4, 1 + 6 * k, ku); L.niete(24, 1 + 6 * k, ku)
        knie(L, ku, me, 25, 6, "rund")
        L.glut(L.poly((AV + 1.4, 21.5), (AV - 1.8, 25.6), (AV, 25.6), (AV - 1.2, 29), (AV + 2, 24.4), (AV + 0.2, 24.4)), bl, 2)
        self.planken(L, L.rechteck(-1, 33, 65, 48), ho, 5)
        for y in (35, 43):
            L.form(L.rechteck(-1, y, 65, y + 2), ku, kante=1)

    def schuhe(self):
        S = self.S
        ho, ku, ta, me = M[self.HZ], M["kupfer"], M["tau"], M["messing"]
        stiefel(S, M["leder"], M[self.HZ2], None, y0=29, stulpe=M["segel"], stulpe_h=5, kappe=ku)
        S.form(S.rechteck(-1, 36, 65, 39), ta, kante=1)
        S.mal(S.rechteck(-1, 36, 65, 39) & (((S.X - S.Y) % 4) < 1.3), 0.62)
        S.form(S.ring(AA, 38, 4, 1.6), me, kante=1, relief=1.3)
        S.form(S.rechteck(-1, 43, 65, 46), ho, kante=1)
        sohle_flaeche(self.Su, M[self.HZ2])

    def zier_brust(self, m):
        ho, ku, bl = M[self.HZ2], M["kupfer"], M["blitz"]
        m.kasten((7.2, 2.4, 4.4), (8.8, 13.4, 5.6), ku, kante=1)
        m.strecke((14.2, 13.4, 8), (16, 17.2, 8), 0.8, ku, sym=True)
        m.kasten((15.5, 16.8, 7.5), (16.5, 17.8, 8.5), bl, sym=True)
        for i in range(4):
            m.kasten((7.5, 4.0, 10.9), (8.5, 13.4, 11.6), ho, rot=(0, 0, 45 * i), um=(8, 8.7, 11.2), ton=0.02 * i)

    def helm(self, m):
        ho, h2, ku, se, ta, bl, me = M[self.HZ], M[self.HZ2], M["kupfer"], M["segel"], M["tau"], M["blitz"], M["messing"]
        f = helmstreifen(self.samen)
        self.planken(f, f.alles(), ho, 7)
        f.form(f.rechteck(-1, 32, 161, 41), M["leder"], kante=2, offen="u")
        for x in range(4, 160, 10):
            f.niete(x, 35, ku)
        for x in (20, 100):
            f.form(f.ellipse(x, 17, 8), ku, kante=2, relief=1.3)
            f.form(f.ellipse(x, 17, 5.4), M["dunkel"], kante=1)
            f.glut(f.ellipse(x, 17, 4.4), bl, 1, 0.4)
            f.fein(f.rechteck(x - 0.6, 11, x + 0.6, 23) | f.rechteck(x - 6, 16.4, x + 6, 17.6), ku, 3)
        auss = f.poly((46, 18), (74, 18), (74, 34), (68, 41), (52, 41), (46, 34))
        f.form(f.dick(auss, 2), ku, kante=1, relief=1.3)
        f.loch(auss)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        self.planken(o, o.alles(), ho, 8)
        m.schale(f, o, M["futter"])
        # Schiffsrumpf: Bordwand, Bug, Reling
        m.kasten((2.4, 10.2, 2.4), (13.6, 12.2, 13.6), h2, ohne="up down", kante=1)
        m.kasten((2.0, 12.2, 2.0), (14.0, 13.4, 14.0), ho, ohne="down", kante=1, nur=("north", "south", "east", "west", "up"))
        m.kasten((8, 10.0, 1.2), (13.2, 13.6, 2.6), h2, rot=(0, 24, 0), um=(13.2, 12, 2.4), sym=True)
        m.kasten((7.2, 9.0, -0.6), (8.8, 14.4, 2.2), ku, rot=(-14, 0, 0), um=(8, 10, 2))
        m.strecke((8, 13.6, 0.8), (8, 16.6, -5.2), 0.9, ho)
        m.kasten((7.4, 15.9, -5.9), (8.6, 17.1, -4.7), me, rot=(0, 0, 45))
        # Mast mit Segel und Blitzableiter
        m.kasten((7.5, 13, 7.5), (8.5, 23.6, 8.5), ho)
        m.kasten((3.0, 20.8, 7.4), (13.0, 21.6, 8.2), h2)
        m.kasten((3.8, 15.2, 7.4), (12.2, 15.9, 8.2), h2)
        sg = Flaeche(36, 24, samen=self.samen)
        sg.form(sg.poly((2, 0), (34, 0), (32, 12), (34, 24), (18, 21), (2, 24), (4, 12)), se, kante=2, rund=1, innen=False)
        for x in (10, 18, 26):
            sg.naht([(x, 1), (x, 21)], ta, 2)
        sg.glut(sg.poly((20, 5), (14, 12), (17.4, 12), (15.6, 19), (22.4, 10), (19, 10)), bl, 1, 0.3)
        m.blatt(sg, (8, 18.2, 7.0), 9, 6)
        m.blatt(sg, (8, 18.2, 6.7), 8.6, 5.4, rot=(10, 0, 0))
        m.kasten((7.65, 23.4, 7.65), (8.35, 25.6, 8.35), ku)
        m.kasten((7.3, 25.4, 7.3), (8.7, 26.8, 8.7), bl, rot=(0, 45, 0))
        # Wimpel
        wi = Flaeche(20, 10, samen=2)
        wi.form(wi.poly((0, 0), (20, 2), (13, 5), (20, 8), (0, 10)), M["zirkusrot"], kante=1)
        m.blatt(wi, (8, 22.6, 11), 5, 2.4, achse="x")
        # Taue
        for (x, z) in ((2.8, 3.2), (2.8, 12.8)):
            m.strecke((x, 13.2, z), (7.6, 20.6, 8), 0.3, ta, sym=True)
        # Ruder und Laterne hinten
        m.kasten((7.4, 5.0, 13), (8.6, 12.4, 14.6), h2)
        m.kasten((6.4, 12.6, 13.4), (9.6, 15.8, 15.4), ku, kante=1)
        m.kasten((6.8, 13.0, 15.0), (9.2, 15.4, 15.7), bl)
        m.kasten((13.0, 8.0, 6.0), (13.9, 11.4, 10.0), ku, sym=True, rot=(45, 0, 0))
        m.kasten((13.8, 8.8, 7.0), (14.2, 10.6, 9.0), bl, sym=True, rot=(45, 0, 0))


class Pilz(Satz):
    akzent = "#74ecf0"
    HUT = "hut"

    def pilzhut(self, f, x, y, b, h, m, stiel=0, sb=2.0):
        if stiel:
            f.form(f.poly((x - sb * 0.7, y), (x + sb * 0.7, y), (x + sb, y + stiel), (x - sb, y + stiel)), M["lamelle"], kante=1)
        q = f.ellipse(x, y, b, h) & (f.Y < y + h * 0.28)
        f.form(q, m, kante=2, rund=1.4)
        f.form(f.rechteck(x - b * 0.8, y + h * 0.2, x + b * 0.8, y + h * 0.2 + 1.4), M["lamelle"], kante=1, umriss=False, schatten=False)
        for (dx, dy, r) in ((-0.45, -0.3, 0.16), (0.1, -0.6, 0.2), (0.5, -0.15, 0.14), (-0.1, -0.05, 0.1)):
            f.setz(f.ellipse(x + b * dx, y + h * dy, max(0.75, b * r)), M["lamelle"].ton(7))
        return q

    def brust(self):
        K, A = self.K, self.A
        hu, my, la, gh, sp = M[self.HUT], M["myzel"], M["lamelle"], M["gruftholz"], M["spore"]
        platte_rundum(K, gh)
        # Myzelgeflecht
        g = K.risse(K.rechteck(-1, 0, 97, 48), 1, 7, 0.9)
        K.setz(g, my.ton(4)); K.mal(K.schieb(g, 0, 1) & ~g, 0.7)
        # Rindenplatten
        K.sym(K.poly((17, 1), (29, 3), (30, 15), (26, 22), (18, 19)), KV, gh, kante=3, ton=0.10)
        K.sym(K.poly((19, 24), (27, 24), (28, 36), (22, 38), (18, 33)), KV, gh, kante=2, ton=0.04)
        # Lamellenherz
        K.form(K.ellipse(32, 14, 8, 9), hu, kante=2, rund=1.6)
        K.form(K.ellipse(32, 14, 6, 7), la, kante=1)
        for i in range(14):
            w = math.radians(360 * i / 14)
            K.mal(K.linie([(32, 14), (32 + 6 * math.cos(w), 14 + 7 * math.sin(w))], 0.8), 0.78)
        K.glut(K.ellipse(32, 14, 2.6, 3), sp, 3, 0.6)
        for (x, y, b, h, s) in ((24, 28, 4.6, 4.2, 6), (39, 30, 5.4, 4.8, 7), (31, 36, 4, 3.6, 5), (44, 24, 3, 2.8, 4), (20, 22, 2.8, 2.6, 4)):
            self.pilzhut(K, x, y, b, h, hu, s, 1.5)
        r = zufall(self.samen, "sporen")
        for _ in range(16):
            x, y = r.uniform(17, 47), r.uniform(3, 46)
            K.glut(K.ellipse(x, y, 0.8), sp, 1, 0.5)
        K.form(K.rechteck(-1, 41, 97, 46), my, kante=2, stil="fell", ton=-0.12)
        K.form(K.ellipse(32, 43.5, 4), hu, kante=1, rund=1)
        # Ruecken: Baumpilze in Stufen, Hexenring
        for k, (dx, y, b) in enumerate(((-6, 10, 9), (6, 18, 9.5), (-5, 27, 10), (7, 36, 8))):
            self.pilzhut(K, 80 + dx, y, b, 6, hu, 0)
            K.glut(K.rechteck(80 + dx - b * 0.7, y + 2.6, 80 + dx + b * 0.7, y + 3.6), sp, 2, 0.4)
        for i in range(10):
            w = math.radians(36 * i)
            K.glut(K.ellipse(80 + 14 * math.cos(w), 22 + 20 * math.sin(w), 0.9), sp, 1, 0.5)
        self.Ko.form(self.Ko.alles(), gh, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 8), my, kante=2, stil="fell")
        self.Ku.form(self.Ku.alles(), gh)
        aermel(A, gh)
        g = A.risse(A.alles(), 2, 7, 0.9)
        A.setz(g, my.ton(4))
        self.pilzhut(A, AA, 11, 17, 13, hu, 0)
        A.glut(A.rechteck(AA - 12, 14, AA + 12, 15), sp, 2, 0.5)
        self.pilzhut(A, AA - 12, 20, 6, 5, hu, 0)
        self.pilzhut(A, AA + 13, 22, 5, 4, hu, 0)
        A.wicklung(A.rechteck(-1, 29, 65, 42), my, 4, 0.3, ton=-0.16)
        for (x, y) in ((6, 33), (26, 37), (45, 32), (58, 38)):
            A.glut(A.ellipse(x, y, 1), sp, 1, 0.5)
        A.form(A.rechteck(-1, 42, 65, 49), M["dunkelleder"], kante=1, offen="u")
        self.Ao.form(self.Ao.alles(), hu, kante=3, rund=1.4)
        for (x, y, r_) in ((4, 5, 1.6), (10, 4, 1.2), (8, 11, 1.8), (12, 10, 1)):
            self.Ao.setz(self.Ao.ellipse(x, y, r_), la.ton(7))
        self.Au.form(self.Au.alles(), M["dunkelleder"])

    def beine(self):
        H, L = self.H, self.L
        hu, my, la, gh, sp = M[self.HUT], M["myzel"], M["lamelle"], M["gruftholz"], M["spore"]
        platte_rundum(H, gh, 26, 48, offen="u")
        H.form(H.rechteck(-1, 29, 97, 35), my, kante=2, stil="fell", ton=-0.12)
        self.pilzhut(H, 32, 33, 5, 4.6, hu, 4)
        hose(L, gh)
        g = L.risse(L.alles(), 3, 7, 0.9)
        L.setz(g, my.ton(4))
        q = L.poly((-1, -1), (65, -1), (65, 14), (58, 20), (50, 14), (42, 20), (34, 14), (28, 21), (20, 14), (12, 21), (4, 14), (-1, 18))
        L.form(q, M["grabtuch"], kante=2, offen="o")
        self.pilzhut(L, AV, 26, 6.6, 6, hu, 0)
        L.glut(L.rechteck(AV - 4, 28, AV + 4, 29), sp, 2)
        for (x, y, b) in ((AA, 16, 5), (AA - 3, 34, 4), (AI, 32, 4), (AH, 24, 4.4), (AH + 4, 38, 3.6), (AV + 3, 40, 4)):
            self.pilzhut(L, x, y, b, b * 0.85, hu, 5, 1.4)
            L.glut(L.ellipse(x, y + 4, 0.7), sp, 1, 0.5)

    def schuhe(self):
        S = self.S
        hu, my, la, gh, sp = M[self.HUT], M["myzel"], M["lamelle"], M["gruftholz"], M["spore"]
        stiefel(S, M["dunkelleder"], gh, None, y0=31)
        S.form(S.rechteck(-1, 29, 65, 35), my, kante=2, stil="fell", aussen=True)
        S.form(S.ellipse(AV, 46, 9, 7) & (S.Y < 48), hu, kante=2, rund=1.4, offen="u")
        for (x, y, r) in ((AV - 4, 43, 1.3), (AV + 2, 41.6, 1.6), (AV + 5, 45, 1)):
            S.setz(S.ellipse(x, y, r), la.ton(7))
        for (x, y, b) in ((AA, 40, 4), (AA - 4, 44, 2.6), (AH, 41, 4.4), (AI, 42, 3)):
            self.pilzhut(S, x, y, b, b * 0.9, hu, 4, 1.3)
        S.glut(S.rechteck(-1, 46, 65, 47), sp, 1, 0.4)
        sohle_flaeche(self.Su, gh)

    def zier_brust(self, m):
        self._pilz3d(m, (14.4, 13.2, 7.2), 4.0, 2.2, sym=True)
        self._pilz3d(m, (12.6, 13.4, 9.8), 2.6, 2.6, sym=True)
        m.kasten((6.9, 8.4, 4.6), (9.1, 11, 5.4), M["spore"], rot=(0, 0, 45))

    def _pilz3d(self, m, p, b, h, sym=False, neig=(0, 0)):
        hu, la, sp = M[self.HUT], M["lamelle"], M["spore"]
        x, y, z = p
        r = (neig[0], 0, neig[1])
        um = p
        m.kasten((x - b * 0.16, y, z - b * 0.16), (x + b * 0.16, y + h, z + b * 0.16), la, rot=r, um=um, sym=sym)
        m.kasten((x - b * 0.4, y + h - 0.25, z - b * 0.4), (x + b * 0.4, y + h, z + b * 0.4), sp, rot=r, um=um, sym=sym)
        m.kasten((x - b / 2, y + h, z - b / 2), (x + b / 2, y + h + b * 0.22, z + b / 2), hu, rot=r, um=um, sym=sym)
        m.kasten((x - b * 0.36, y + h + b * 0.2, z - b * 0.36), (x + b * 0.36, y + h + b * 0.42, z + b * 0.36), hu, rot=r, um=um, sym=sym, ton=0.08)

    def helm(self, m):
        hu, my, la, gh, sp = M[self.HUT], M["myzel"], M["lamelle"], M["gruftholz"], M["spore"]
        f = helmstreifen(self.samen)
        helm_grund(f, gh, kante=2)
        g = f.risse(f.alles(), 1, 8, 0.9)
        f.setz(g, my.ton(4)); f.mal(f.schieb(g, 0, 1) & ~g, 0.7)
        auss = f.poly((47, 18), (73, 18), (75, 28), (71, 41), (49, 41), (45, 28))
        f.form(f.dick(auss, 3), my, kante=2, stil="fell", offen="u")
        f.loch(auss)
        for (x, y, b) in ((14, 26, 6), (26, 33, 5), (92, 30, 6), (108, 25, 5), (132, 24, 6), (148, 31, 6)):
            self.pilzhut(f, x, y, b, b * 0.85, hu, 5, 1.6)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), gh, kante=3)
        m.schale(f, o, M["futter"])
        # Pilzhut in vier Stufen, Lamellen leuchten darunter
        def kappe(g_, r):
            g_.form(g_.alles(), hu, kante=2, rund=1.0)
            if min(g_.w, g_.h) > 5:
                zz = zufall(self.samen, r, g_.w, g_.h)
                for _ in range(max(2, g_.w * g_.h // 130)):
                    x, y = zz.uniform(2, g_.w - 2), zz.uniform(2, g_.h - 2)
                    q = zz.uniform(0.9, 2.4)
                    g_.form(g_.ellipse(x, y, q, q * 0.85), la, kante=1, schatten=False)

        def lam(g_, r):
            g_.form(g_.alles(), la, kante=1)
            for i in range(0, 40):
                w = math.radians(9 * i)
                g_.mal(g_.linie([(g_.w / 2, g_.h / 2), (g_.w / 2 + 60 * math.cos(w), g_.h / 2 + 60 * math.sin(w))], 0.8), 0.72)
            for i in range(0, 40, 4):
                w = math.radians(9 * i + 4)
                g_.glut(g_.linie([(g_.w / 2 + 18 * math.cos(w), g_.h / 2 + 18 * math.sin(w)), (g_.w / 2 + 26 * math.cos(w), g_.h / 2 + 26 * math.sin(w))], 0.9), sp, 1, 0.4)
        m.kasten((-0.4, 11.0, -0.4), (16.4, 12.0, 16.4), lam, nur=("down",), licht=6, dichte=3)
        m.kasten((-0.8, 11.0, 0.6), (16.8, 13.0, 15.4), kappe, ohne="down", dichte=3)
        m.kasten((0.6, 10.98, -0.8), (15.4, 13.02, 16.8), kappe, ohne="down", dichte=3)
        m.kasten((0.8, 13.0, 0.8), (15.2, 15.0, 15.2), kappe, ohne="down")
        m.kasten((2.4, 15.0, 2.4), (13.6, 16.8, 13.6), kappe, ohne="down")
        m.kasten((4.6, 16.8, 4.6), (11.4, 18.0, 11.4), kappe, ohne="down")
        m.kasten((6.4, 18.0, 6.4), (9.6, 18.6, 9.6), hu, ohne="down")
        # kleine Pilze auf Hut und Schlaefe
        self._pilz3d(m, (13.2, 14.8, 4.2), 3.0, 1.8, neig=(-10, -16))
        self._pilz3d(m, (3.6, 15.0, 11.6), 3.6, 2.2, neig=(12, 14))
        self._pilz3d(m, (11.4, 16.6, 11.2), 2.2, 2.2, neig=(10, -10))
        for (y, z, b) in ((7.4, 6.4, 2.6), (4.6, 9.4, 3.2)):
            m.kasten((13.0, y, z - b / 2), (13.0 + b * 0.62, y + 0.7, z + b / 2), hu, sym=True)
            m.kasten((13.0, y - 0.25, z - b / 2 + 0.2), (13.0 + b * 0.5, y, z + b / 2 - 0.2), sp, sym=True)
        # Myzelbart und Faeden
        fa = Flaeche(24, 28, samen=self.samen)
        zz = zufall(self.samen, "faden")
        for i in range(7):
            x = 2 + 3.4 * i
            l = zz.uniform(12, 27)
            fa.form(fa.linie([(x, 0), (x + zz.uniform(-1, 1), l * 0.5), (x + zz.uniform(-1.4, 1.4), l)], 1.6), my, kante=1, umriss=False, schatten=False)
            fa.setz(fa.ellipse(x, l, 1.0), sp.ton(5))
        for (x, z, w) in ((1.6, 2.2, 45), (14.4, 2.2, -45), (1.6, 13.8, -45), (14.4, 13.8, 45)):
            m.blatt(fa, (x, 7.6, z), 4.4, 6.6, rot=(0, w, 0))
        m.blatt(fa, (8, 7.6, 14.6), 6, 6.6)


class Dorn(Satz):
    akzent = "#8affb8"

    def scheiben(self, f, m, mt, rahmen, gx=10, gy=10, samen=0):
        """Bleiverglasung: Rauten in Gruentoenen."""
        m = np.asarray(m)
        z, kante, w = zellen(f.w, f.h, gx, (self.samen, samen), f.wrap)
        n = len(mt.ramp)
        idx = np.clip(np.rint(3.6 + w * 2.0), 1, n - 2).astype(int)
        glanz = ((f.X + f.Y * 0.6) % gx) < gx * 0.26
        idx = np.where(glanz, np.minimum(idx + 2, n - 1), idx)
        f.rgb = np.where(m[..., None], mt.ramp[idx], f.rgb)
        f.a = np.where(m, 1.0, f.a)
        fuge = m & (kante < 1.2)
        f.setz(fuge, rahmen.ton(1))
        f.misch(m & f.schieb(fuge, 1, 1) & ~fuge, (1, 1, 1), 0.28)

    def brust(self):
        K, A = self.K, self.A
        gl, ei, ra, ro, lg = M["glas"], M["gusseisen"], M["ranke"], M["rose"], M["glasglut"]
        platte_rundum(K, ei)
        for x0 in (0, 48):
            self.scheiben(K, K.rechteck(x0 + 2, 4, x0 + 14, 38), gl, ei, 8, 8, x0)
            K.form(K.rechteck(x0 + 7, 2, x0 + 9, 40), ei, kante=1)
        # Gewaechshausbogen vorn
        q = K.poly((18, 34), (17, 10), (24, 2), (32, 0), (40, 2), (47, 10), (46, 34), (32, 40))
        K.form(q, ei, kante=2, relief=1.2)
        innen = K.poly((20, 32), (19.5, 11), (25, 4.4), (32, 2.6), (39, 4.4), (44.5, 11), (44, 32), (32, 37))
        self.scheiben(K, innen, gl, ei, 9, 9, 5)
        for p in ([(32, 2), (32, 37)], [(20, 18), (44, 18)]):
            K.form(K.linie(p, 1.8) & innen, ei, kante=1, relief=1.3)
        K.form(K.bogen(32, 18, 8, 0, 360, 1.6) & innen, ei, kante=1, relief=1.3)
        dornranke(K, [(18, 40), (22, 32), (20, 24), (25, 17), (30, 14)], ra)
        dornranke(K, [(46, 36), (42, 29), (45, 22), (40, 15), (35, 14)], ra)
        rosette(K, 32, 17, 6.6, ro, lg)
        rosette(K, 22, 33, 3.6, ro)
        rosette(K, 43, 30, 3.2, ro)
        K.form(K.rechteck(-1, 41, 97, 45), ei, kante=1)
        dornranke(K, [(-4, 43), (30, 42.4), (64, 43.6), (100, 43)], ra, 2.4, 6, 2.6)
        # Ruecken: grosses Rosenfenster
        K.form(self.bogenform(K, 80, 1, 41, 14.5), ei, kante=2, relief=1.2)
        inn = self.bogenform(K, 80, 4, 39, 12)
        self.scheiben(K, inn, gl, ei, 8, 8, 9)
        K.form(K.linie([(80, 3), (80, 40)], 1.6) & inn, ei, kante=1)
        dornranke(K, [(68, 40), (74, 32), (70, 24), (78, 18), (80, 14)], ra)
        dornranke(K, [(92, 40), (86, 34), (90, 26), (82, 20), (80, 14)], ra)
        rosette(K, 80, 15, 7, ro, lg)
        rosette(K, 72, 30, 3.4, ro); rosette(K, 88, 28, 3.4, ro)
        self.Ko.form(self.Ko.alles(), ei, kante=3, offen="u")
        dornranke(self.Ko, [(0, 8), (16, 3), (32, 8)], ra)
        self.Ku.form(self.Ku.alles(), ei)
        aermel(A, M["tang"], ton=-0.12)
        dornranke(A, [(-4, 34), (16, 27), (32, 33), (48, 26), (68, 34)], ra)
        for k in reversed(range(2)):
            q = bogenband(A, AA, 21 - 3 * k, -2, 9 + 7 * k, 5)
            A.form(q, ei, kante=2, offen="o")
            self.scheiben(A, q & A.schieb(q, 0, -2) & A.schieb(q, 2, 0) & A.schieb(q, -2, 0) & (A.Y > 0), gl, ei, 7, 7, k + 11)
        for dx in (-9, 0, 9):
            A.form(A.poly((AA + dx - 1.6, 9), (AA + dx + 1.6, 9), (AA + dx, 1)), ra, kante=1, ton=0.1)
        rosette(A, AA, 10, 5.2, ro, lg)
        stulpe(A, ei, ra, y0=33, y1=44, tief=-5, handschuh=M["dunkelleder"])
        self.scheiben(A, A.poly((AA - 4, 34), (AA + 4, 34), (AA + 3, 41), (AA - 3, 41)), gl, ei, 5, 5, 30)
        self.Ao.form(self.Ao.alles(), ei, kante=3)
        self.scheiben(self.Ao, self.Ao.rechteck(3, 3, 13, 13), gl, ei, 6, 6, 40)
        self.Au.form(self.Au.alles(), M["dunkelleder"])

    @staticmethod
    def bogenform(f, cx, y0, y1, b):
        return f.ellipse(cx, y0 + b, b) | f.rechteck(cx - b, y0 + b, cx + b, y1)

    def beine(self):
        H, L = self.H, self.L
        gl, ei, ra, ro, lg = M["glas"], M["gusseisen"], M["ranke"], M["rose"], M["glasglut"]
        platte_rundum(H, ei, 26, 48, offen="u")
        dornranke(H, [(-4, 32), (30, 31), (64, 33), (100, 32)], ra, 2.6, 6, 2.8)
        rosette(H, 32, 31, 4.4, ro, lg)
        hose(L, M["tang"], ton=-0.14)
        q = bogenband(L, 14, 18, -2, 17, 5)
        L.form(q, ei, kante=2, offen="o")
        self.scheiben(L, q & L.schieb(q, 0, -2) & L.schieb(q, 2, 0) & L.schieb(q, -2, 0), gl, ei, 8, 8, 2)
        dornranke(L, [(60, 4), (52, 14), (58, 24), (50, 34), (56, 46)], ra)
        dornranke(L, [(36, 2), (42, 14), (37, 26), (43, 40)], ra)
        knie(L, ei, ra, 26, 7, "raute")
        rosette(L, AV, 26, 4, ro, lg)
        schienbein(L, ei, ra, 36)
        self.scheiben(L, L.poly((AV - 4, 37), (AV + 4, 37), (AV + 3, 47), (AV - 3, 47)), gl, ei, 5, 5, 4)

    def schuhe(self):
        S = self.S
        gl, ei, ra, ro = M["glas"], M["gusseisen"], M["ranke"], M["rose"]
        stiefel(S, M["dunkelleder"], ei, None, y0=29, stulpe=ei, stulpe_h=3, kappe=ei)
        dornranke(S, [(-4, 42), (10, 34), (26, 41), (42, 34), (58, 41), (70, 36)], ra, 2.2, 5, 3)
        rosette(S, AV, 38, 4, ro, M["glasglut"])
        rosette(S, AA, 39, 3, ro)
        self.scheiben(S, S.poly((AV - 6, 46), (AV - 4, 43), (AV + 4, 43), (AV + 6, 46)), gl, ei, 4, 4, 6)
        sohle_flaeche(self.Su, ei)

    def _rose3d(self, m, p, g, rot=(0, 0, 0), sym=False):
        f = Flaeche(16, 16, samen=self.samen)
        rosette(f, 8, 8, 7.4, M["rose"], M["glasglut"])
        x, y, z = p
        for k, (q, dz) in enumerate(((1.0, 0.0), (0.74, -0.35), (0.46, -0.7))):
            m.kasten((x - g * q / 2, y - g * q / 2, z + dz - 0.2), (x + g * q / 2, y + g * q / 2, z + dz + 0.25), M["rose"], rot=(rot[0], rot[1], rot[2] + 45 * k), um=p, sym=sym, ton=0.07 * k)

    def zier_brust(self, m):
        ei, ra = M["gusseisen"], M["ranke"]
        self._rose3d(m, (8, 9.2, 5.0), 2.8)
        for (x, z, h) in ((13.4, 6.4, 2.6), (14.6, 8, 3.4), (13.6, 9.6, 2.4)):
            m.strecke((x, 13, z), (x + 0.9, 13 + h, z), 0.9, ra, sym=True)
            m.strecke((x + 0.8, 12.8 + h, z), (x + 1.2, 14 + h, z), 0.45, M["rose"], sym=True)

    def helm(self, m):
        gl, ei, ra, ro, lg = M["glas"], M["gusseisen"], M["ranke"], M["rose"], M["glasglut"]
        f = helmstreifen(self.samen)
        helm_grund(f, ei)
        for x0 in (0, 80, 120):
            self.scheiben(f, f.rechteck(x0 + 3, 2, x0 + 37, 33), gl, ei, 11, 11, x0)
            f.form(f.rechteck(x0 + 19, 0, x0 + 21, 34), ei, kante=1, relief=1.3)
            f.form(f.rechteck(x0 + 2, 16, x0 + 38, 18), ei, kante=1, relief=1.3)
        self.scheiben(f, f.rechteck(43, 2, 77, 15), gl, ei, 9, 9, 3)
        f.form(f.rechteck(59, 0, 61, 16), ei, kante=1)
        dornranke(f, [(0, 38), (20, 34), (42, 38)], ra); dornranke(f, [(78, 38), (100, 33), (130, 38), (160, 35)], ra)
        auss = f.poly((46, 18), (74, 18), (74, 41), (46, 41))
        f.form(f.dick(auss, 1), ei, kante=1)
        f.loch(auss)
        # Dornengitter vor dem Gesicht
        dornranke(f, [(44, 41), (50, 33), (46, 24), (53, 17)], ra, 2.4, 5, 3.4)
        dornranke(f, [(76, 41), (70, 33), (74, 24), (67, 17)], ra, 2.4, 5, 3.4)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ei, kante=2)
        self.scheiben(o, o.rechteck(3, 3, 37, 37), gl, ei, 11, 11, 8)
        m.schale(f, o, M["futter"])
        # Glashausdach: Firststufen mit Scheiben
        def sch(g, r):
            g.form(g.alles(), ei, kante=1)
            if g.w > 6 and g.h > 4:
                self.scheiben(g, g.rechteck(1.5, 1.5, g.w - 1.5, g.h - 1.5), gl, ei, 8, 8, g.w)
        m.kasten((3.2, 13, 3.2), (12.8, 14.6, 12.8), sch, ohne="down", licht=5)
        m.kasten((4.8, 14.6, 4.2), (11.2, 16.0, 11.8), sch, ohne="down", licht=5)
        m.kasten((7.3, 15.8, 3.6), (8.7, 16.8, 12.4), ei)
        for z in (4.2, 8, 11.8):
            m.strecke((8, 16.6, z), (8, 18.6, z), 0.5, ei)
            m.kasten((7.5, 18.2, z - 0.5), (8.5, 19.2, z + 0.5), lg, rot=(0, 45, 0))
        # Ecksaeulen
        for (x, z) in ((2.5, 2.5), (2.5, 12.3)):
            m.kasten((x, 3, z), (x + 1.2, 13.4, z + 1.2), ei, sym=True)
        # Dornenkrone
        pts = []
        for i in range(13):
            w = math.radians(30 * i)
            pts.append((8 + 6.3 * math.sin(w), 11.2 + 0.7 * math.sin(3 * w), 8 - 6.3 * math.cos(w)))
        for a, b in zip(pts[:-1], pts[1:]):
            m.strecke(a, b, 0.9, ra)
        for i in range(0, 12):
            w = math.radians(30 * i + 15)
            p = (8 + 6.4 * math.sin(w), 11.3, 8 - 6.4 * math.cos(w))
            s = 1.0 if i % 2 else -0.4
            m.strecke(p, (p[0] + 2.0 * math.sin(w), p[1] + 1.8 * s, p[2] - 2.0 * math.cos(w)), 0.6, ra)
        # Rosen
        self._rose3d(m, (8, 11.6, 1.5), 3.2)
        self._rose3d(m, (12.6, 12.6, 2.6), 2.4, rot=(0, -30, 10), sym=True)
        # Blaetter
        bl = Flaeche(14, 10, samen=2)
        bl.form(bl.poly((0, 5), (5, 0), (11, 1), (14, 5), (10, 9), (4, 9)), ra, kante=1, ton=0.1)
        bl.gravur(bl.linie([(1, 5), (13, 5)], 0.9))
        m.blatt(bl, (14.9, 12.0, 3.8), 3.4, 2.4, rot=(-20, -30, 20), sym=True)
        m.blatt(bl, (10.6, 13.0, 1.9), 3.0, 2.2, rot=(-20, 10, 34), sym=True)
        # Hauptranken als Hoerner
        m.kette([(12.4, 12.4, 10.4), (15.0, 14.6, 11.2), (16.0, 17.8, 10.4), (14.8, 20.4, 8.8)], [1.3, 1.0, 0.7], ra, sym=True)
        for p, q in (((15.4, 15.6, 11.0), (17.2, 16.4, 11.6)), ((15.9, 18.0, 10.2), (17.4, 19.6, 10.0)), ((14.2, 13.8, 11), (14.4, 15.4, 12.6))):
            m.strecke(p, q, 0.55, ra, sym=True)


class Kette(Satz):
    akzent = "#6cc0ff"

    @staticmethod
    def schloss(f, x, y, b, m, gl, buegel=True):
        if buegel:
            f.form(f.bogen(x, y - b * 0.75, b * 0.62, 180, 360, max(1.8, b * 0.3), ry=b * 0.8) | f.rechteck(x - b * 0.78, y - b * 0.8, x - b * 0.46, y) | f.rechteck(x + b * 0.46, y - b * 0.8, x + b * 0.78, y), M["stahl"], kante=1, relief=1.4)
        f.form(f.poly((x - b, y - b * 0.6), (x + b, y - b * 0.6), (x + b, y + b * 0.7), (x + b * 0.6, y + b * 1.1), (x - b * 0.6, y + b * 1.1), (x - b, y + b * 0.7)), m, kante=2, relief=1.2)
        s = f.ellipse(x, y, b * 0.26) | f.poly((x - b * 0.12, y), (x + b * 0.12, y), (x + b * 0.24, y + b * 0.62), (x - b * 0.24, y + b * 0.62))
        f.glut(s, gl, 2, 0.5)

    def brust(self):
        K, A = self.K, self.A
        ei, sa, se, st, ro = M["kerkereisen"], M["sackleinen"], M["seele"], M["stahl"], M["rost"]
        platte_rundum(K, sa)
        K.kette(K.rechteck(-1, 0, 97, 20), ei, ton=-0.06)
        # Kerkerplatte mit Gitterfenster
        K.form(K.poly((18, 1), (46, 1), (46, 30), (40, 37), (24, 37), (18, 30)), ei, kante=3)
        for (x, y) in ((19, 2), (43, 2), (19, 27), (43, 27)):
            K.niete(x, y, st, True)
        K.form(K.rechteck(23, 5, 41, 14), st, kante=1, relief=1.2)
        K.setz(K.rechteck(24.5, 6.5, 39.5, 12.5), M["dunkel"].ton(0))
        K.misch(K.rechteck(24.5, 6.5, 39.5, 12.5), se.ton(3), 0.55)
        K.glut(K.ellipse(29, 9.5, 1) | K.ellipse(35, 9.5, 1), se, 2, 0.5)
        for x in (26.6, 30.2, 33.8, 37.4):
            K.form(K.rechteck(x - 0.7, 6, x + 0.7, 13), ei, kante=1, umriss=False, schatten=False, ton=0.12)
        # gekreuzte Ketten mit Schloss
        kettenglieder(K, [(14, 2), (50, 40)], st, 5, 3.6)
        kettenglieder(K, [(50, 2), (14, 40)], st, 5, 3.6)
        self.schloss(K, 32, 23, 5.6, M["altgold"], se)
        guertel(K, M["dunkelleder"], None, 40, 46, nieten=st)
        kettenglieder(K, [(-2, 43), (98, 43)], st, 5, 3.4)
        # Ruecken: Zellentuer
        K.form(K.poly((66, 1), (94, 1), (95, 40), (65, 40)), ei, kante=3)
        K.form(K.rechteck(69, 5, 91, 24), st, kante=1, relief=1.2)
        K.setz(K.rechteck(70.5, 6.5, 89.5, 22.5), M["dunkel"].ton(0))
        K.misch(K.ellipse(80, 15, 7, 7), se.ton(3), 0.45)
        K.glut(K.poly((80, 8), (83, 13), (82.4, 18), (80, 21), (77.6, 18), (77, 13)), se, 3, 0.5)
        K.setz(K.ellipse(78.8, 14.5, 0.8) | K.ellipse(81.4, 14.5, 0.8), M["dunkel"].ton(0))
        for x in (73, 77, 83, 87):
            K.form(K.rechteck(x - 0.9, 6, x + 0.9, 23), ei, kante=1, relief=1.2, ton=0.1)
        kettenglieder(K, [(63, 28), (80, 34), (97, 28)], st, 5, 3.4)
        self.schloss(K, 80, 33, 4.4, ro, se)
        self.Ko.form(self.Ko.alles(), ei, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), st, kante=2)
        self.Ku.form(self.Ku.alles(), sa)
        aermel(A, sa)
        A.kette(A.rechteck(-1, 12, 65, 32), ei, ton=-0.08)
        schulter(A, ei, st, lagen=2, hoehe=9, b=21, tief=4, nieten=st)
        A.form(A.ring(AA, 6, 4.4, 1.8), st, kante=1, relief=1.4)
        kettenglieder(A, [(AA, 9), (AA + 10, 19), (AV + 8, 24)], st, 4.6, 3.2)
        kettenglieder(A, [(AA, 9), (AA - 9, 18), (AA - 18, 23)], st, 4.6, 3.2)
        # Handschelle
        A.form(A.rechteck(-1, 32, 65, 41), ei, kante=2, relief=1.2)
        A.zier(A.rechteck(-1, 32, 65, 34), st); A.zier(A.rechteck(-1, 39, 65, 41), st)
        self.schloss(A, AA, 36.5, 3.0, M["altgold"], se, False)
        A.glut(A.rechteck(18, 36, 30, 37), se, 2, 0.45)
        A.form(A.rechteck(-1, 41, 65, 49), M["dunkelleder"], kante=1, offen="u")
        arm_oben(self.Ao, ei, st)
        self.Au.form(self.Au.alles(), M["dunkelleder"])

    def beine(self):
        H, L = self.H, self.L
        ei, sa, se, st = M["kerkereisen"], M["sackleinen"], M["seele"], M["stahl"]
        platte_rundum(H, sa, 26, 48, offen="u")
        guertel(H, M["dunkelleder"], None, 29, 35, nieten=st)
        kettenglieder(H, [(-2, 37), (32, 41), (98, 37)], st, 5, 3.4)
        self.schloss(H, 32, 32, 3.6, M["altgold"], se, False)
        hose(L, sa)
        for k in range(8):
            if k % 2:
                L.mal(L.rechteck(-1, 6 * k, 65, 6 * k + 6), 0.8)
        schenkel(L, ei, st, 1, 18, nieten=st)
        kettenglieder(L, [(-2, 20), (66, 20)], st, 5, 3.4)
        knie(L, ei, st, 26, 6, "rund")
        L.glut(L.ellipse(AV, 25.4, 1.4) | L.poly((AV - 0.7, 25), (AV + 0.7, 25), (AV + 1.4, 29), (AV - 1.4, 29)), se, 2, 0.5)
        L.form(L.rechteck(-1, 38, 65, 45), ei, kante=2, relief=1.2)
        L.zier(L.rechteck(-1, 38, 65, 40), st)

    def schuhe(self):
        S = self.S
        ei, se, st = M["kerkereisen"], M["seele"], M["stahl"]
        stiefel(S, M["dunkelleder"], ei, None, y0=29, kappe=ei)
        S.form(S.rechteck(-1, 30, 65, 37), ei, kante=2, relief=1.2)
        S.zier(S.rechteck(-1, 30, 65, 32), st)
        S.glut(S.rechteck(-1, 34, 65, 35), se, 2, 0.4)
        self.schloss(S, AV, 35, 3.2, M["altgold"], se, False)
        kettenglieder(S, [(-2, 41), (10, 44), (22, 40), (44, 44), (66, 41)], st, 4.6, 3.2)
        sohle_flaeche(self.Su, ei)

    def zier_brust(self, m):
        st, se = M["stahl"], M["seele"]
        m.kasten((6.4, 6.4, 4.2), (9.6, 9.4, 5.6), M["altgold"], kante=1)
        m.kasten((6.8, 9.2, 4.6), (7.5, 11.0, 5.3), st, sym=True)
        m.kasten((6.8, 10.6, 4.6), (9.2, 11.3, 5.3), st)
        m.kasten((7.6, 7.2, 3.9), (8.4, 8.6, 4.4), se)
        self._kette3d(m, [(14.4, 13.8, 6), (15.6, 11.6, 5), (15.4, 8.6, 4.8)], sym=True)

    def _kette3d(self, m, pts, g=1.1, sym=False):
        st = M["stahl"]
        n = 0
        for a, b in zip(pts[:-1], pts[1:]):
            a, b = np.array(a), np.array(b)
            L = np.linalg.norm(b - a)
            k = max(1, int(round(L / (g * 1.15))))
            for i in range(k):
                p0 = a + (b - a) * (i / k)
                p1 = a + (b - a) * ((i + 1.12) / k)
                m.strecke(p0, p1, g if n % 2 == 0 else g * 0.36, st, b1=g * 0.36 if n % 2 == 0 else g, sym=sym)
                n += 1

    def helm(self, m):
        ei, sa, se, st, ro = M["kerkereisen"], M["sackleinen"], M["seele"], M["stahl"], M["rost"]
        f = helmstreifen(self.samen)
        helm_grund(f, ei)
        for x in (0, 40, 80, 120):
            f.form(f.rechteck(x - 4, 0, x + 4, 41), ei, kante=2, offen="ou", ton=0.06)
            for y in (3, 14, 25, 35):
                f.niete(x - 1, y, st)
        for x in (20, 100):
            f.setz(f.rechteck(x - 10, 10, x + 10, 22), M["dunkel"].ton(0))
            f.misch(f.rechteck(x - 10, 10, x + 10, 22), se.ton(2), 0.5)
            f.form(f.ring(x, 16, 13, 2, 9), st, kante=1, umriss=False) if False else None
            f.zier(f.rechteck(x - 12, 8, x + 12, 10) | f.rechteck(x - 12, 22, x + 12, 24) | f.rechteck(x - 12, 8, x - 10, 24) | f.rechteck(x + 10, 8, x + 12, 24), st)
            for dx in (-6, -2, 2, 6):
                f.form(f.rechteck(x + dx - 0.8, 10, x + dx + 0.8, 22), ei, kante=1, umriss=False, schatten=False, ton=0.15)
        f.form(f.rechteck(126, 6, 154, 30), ei, kante=3)
        self.schloss(f, 140, 18, 7, M["altgold"], se)
        # Sehschlitz und Gitter
        f.form(f.rechteck(41, 8, 79, 24), st, kante=1, relief=1.2)
        f.setz(f.rechteck(43, 10, 77, 22), M["dunkel"].ton(0))
        f.misch(f.ellipse(60, 17, 16, 6), se.ton(2), 0.5)
        for s in (-1, 1):
            f.glut(f.ellipse(60 + s * 8, 17, 2.8, 2.0), se, 3, 0.6)
            f.setz(f.ellipse(60 + s * 8, 17, 1), se.ton(7))
        for y in (29, 33, 37):
            for x in (48, 54, 60, 66, 72):
                f.setz(f.ellipse(x, y, 1.1), M["dunkel"].ton(0))
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ei, kante=3)
        o.form(o.ring(20, 20, 12, 3), st, kante=1, relief=1.2)
        m.schale(f, o, M["futter"])
        # Gitterstaebe vor dem Gesicht
        for x in (4.6, 6.3, 8, 9.7, 11.4):
            m.kasten((x - 0.3, 6.6, 1.9), (x + 0.3, 11.2, 2.5), st)
        m.kasten((3.2, 11.0, 1.7), (12.8, 12.0, 3.1), ei, kante=1)
        m.kasten((3.2, 6.0, 1.7), (12.8, 7.0, 3.1), ei, kante=1)
        # Deckel mit Ring
        m.kasten((2.5, 12.4, 2.5), (13.5, 13.6, 13.5), ei, ohne="down", kante=2)
        m.kasten((4, 13.5, 4), (12, 14.6, 12), ei, kante=2)
        for i in range(8):
            w = math.radians(45 * i)
            m.strecke((8 + 2.2 * math.cos(w), 16.6 + 2.2 * math.sin(w), 8), (8 + 2.2 * math.cos(w + 0.85), 16.6 + 2.2 * math.sin(w + 0.85), 8), 0.8, st)
        m.kasten((7.3, 14.2, 7.3), (8.7, 15.0, 8.7), st)
        # Seelenflamme im Ring
        m.kasten((7.2, 15.8, 7.2), (8.8, 17.4, 8.8), se, rot=(0, 45, 45))
        m.kasten((7.6, 17.0, 7.6), (8.4, 18.6, 8.4), se, rot=(0, 45, 0))
        # Halseisen
        m.kasten((2.2, 2.2, 2.2), (13.8, 4.2, 13.8), ei, ohne="up down", kante=1)
        m.kasten((2.2, 3.9, 2.2), (13.8, 4.2, 13.8), st, nur=("up",))
        # Schloss am Kinn
        m.kasten((6.6, 1.0, 1.2), (9.4, 3.8, 2.6), M["altgold"], kante=1)
        m.kasten((7.6, 1.7, 0.9), (8.4, 3.0, 1.4), se)
        m.kasten((6.9, 3.6, 1.5), (7.5, 5.4, 2.2), st, sym=True)
        m.kasten((6.9, 5.0, 1.5), (9.1, 5.6, 2.2), st)
        # Ketten seitlich und gesprengte Glieder
        m.kasten((13.0, 8.2, 7.0), (14.2, 10.2, 9.0), ei, sym=True, rot=(45, 0, 0))
        self._kette3d(m, [(14.0, 9.2, 8), (15.2, 6.4, 7.6), (15.4, 2.2, 7.4)], 1.2, sym=True)
        self._kette3d(m, [(12.8, 13.8, 10.8), (15.4, 15.6, 12.6), (16.4, 13.4, 14.2)], 1.1, sym=True)
        # Dornen
        for (x, z) in ((3.6, 3.6), (3.6, 12.4)):
            m.strecke((x, 13.4, z), (x - 0.7, 16.4, z + (z - 8) * 0.1), 1.1, ei, sym=True, dreh=45)


class Duene(Satz):
    akzent = "#ffcf5a"

    def brust(self):
        K, A = self.K, self.A
        rs, tu, me, ka, sg = M["rotsand"], M["tuerkkageroude"], M["messing"], M["kamelleder"], M["sonnenglut"]
        platte_rundum(K, rs, offen="ou")
        for x in (3, 9, 14, 50, 56, 62):
            l = K.linie([(x, 0), (x + 1.4, 44)], 1.2)
            K.mal(l, 0.7); K.mal(K.schieb(l, 1, 0), 1.18)
        # Weste aus Kamelleder, Seide im Ausschnitt
        K.form(K.poly((25, -1), (39, -1), (37, 36), (27, 36)), tu, kante=1, offen="o")
        for k in range(4):
            K.mal(K.linie([(27, 4 + 8 * k), (37, 8 + 8 * k)], 1), 0.75)
        K.sym(K.poly((16, -1), (26, -1), (28, 12), (26, 30), (22, 38), (16, 38)), KV, ka, kante=2, offen="o", ton=0.03)
        K.sym(K.linie([(26, 0), (28, 12), (26, 30), (22, 38)], 1.8), KV, me, kante=1, relief=1.3, schatten=False)
        # Messingplatten wie Kamelgeschirr
        for k, (x, y, r) in enumerate(((21, 8, 3.8), (21.5, 18, 3.4), (21, 28, 3.0))):
            K.sym(K.ellipse(x, y, r), KV, me, kante=2, relief=1.2)
            for xx in (x, 64 - x):
                K.form(K.ellipse(xx, y, r * 0.42), tu, kante=1, schatten=False)
            for d in (-2, 0, 2):
                K.sym(K.rechteck(x + d - 0.5, y + r, x + d + 0.5, y + r + 2.6), KV, M["zirkusrot"], kante=1, umriss=False, schatten=False)
        K.form(K.linie([(21, 2), (26, 8), (32, 10.5), (38, 8), (43, 2)], 1.6), me, kante=1, relief=1.3)
        K.form(K.stern(32, 14, 6, 2.6, 8), me, kante=1, relief=1.3)
        K.glut(K.ellipse(32, 14, 2), sg, 2, 0.5)
        # Seidenschaerpe
        K.form(K.rechteck(-1, 36, 97, 44), tu, kante=2)
        for x in range(0, 96, 8):
            l = K.linie([(x, 36), (x + 4, 44)], 1)
            K.mal(l, 0.7)
        K.form(K.ellipse(26, 40, 4), tu, kante=2, rund=1)
        K.form(K.poly((23, 42), (28, 42), (30, 49), (22, 49)), tu, kante=1, offen="u")
        # Ruecken: Sandsturm als Wirbel ueber Karawane
        K.form(K.rechteck(65, -1, 95, 49), rs, kante=2, offen="ou", ton=-0.12)
        for (x, y, r) in ((80, 14, 11), (72, 28, 6), (89, 27, 5.6)):
            for q in range(3):
                K.form(K.spirale(x, y, 0.8, r, 1.6, 1.5, 120 * q) & K.rechteck(66, 0, 94, 40), rs if q else me, kante=1, relief=1.2, umriss=False, schatten=False, ton=0.2 - 0.06 * q)
        K.glut(K.ellipse(80, 14, 2.4), sg, 3, 0.5)
        K.form(K.poly((64, 44), (72, 38), (80, 42), (88, 37), (96, 43), (96, 49), (64, 49)), me, kante=1, offen="u", ton=-0.1)
        for x in (71, 79, 87):
            K.setz(K.poly((x - 3, 42), (x - 2, 38.5), (x - 0.5, 39.5), (x + 1, 37.6), (x + 2, 39.5), (x + 3.4, 37.2), (x + 3.8, 38.6), (x + 2.6, 40), (x + 2.4, 42)), M["dunkel"].ton(2))
        self.Ko.form(self.Ko.alles(), ka, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 8), tu, kante=2)
        self.Ku.form(self.Ku.alles(), rs)
        aermel(A, rs)
        for x in (4, 14, 26, 38, 48, 58):
            l = A.linie([(x, 0), (x + 2, 34)], 1.2)
            A.mal(l, 0.7); A.mal(A.schieb(l, 1, 0), 1.16)
        q = bogenband(A, AA, 20, -2, 11, 5)
        A.form(q, me, kante=2, offen="o", rund=1.4)
        A.zier(q & ~A.schieb(q, 0, -2) & (A.Y > 6), tu)
        A.form(A.stern(AA, 5, 5, 2.2, 8), M["kamelleder"], kante=1, relief=1.2)
        A.glut(A.ellipse(AA, 5, 1.4), sg, 2)
        for dx in range(-14, 16, 4):
            A.form(A.rechteck(AA + dx - 0.7, 11 + 3 * (1 - (dx / 16) ** 2), AA + dx + 0.7, 17 + 3 * (1 - (dx / 16) ** 2)), M["zirkusrot"], kante=1, umriss=False)
        A.form(A.rechteck(-1, 26, 65, 29), tu, kante=1)
        stulpe(A, ka, me, y0=32, y1=44, tief=-4, handschuh=M["dunkelleder"])
        A.form(A.ellipse(AA, 37, 3), me, kante=1, relief=1.3)
        self.Ao.form(self.Ao.alles(), me, kante=3, rund=1)
        self.Au.form(self.Au.alles(), M["dunkelleder"])

    def beine(self):
        H, L = self.H, self.L
        rs, tu, me, ka, sg = M["rotsand"], M["tuerkkageroude"], M["messing"], M["kamelleder"], M["sonnenglut"]
        platte_rundum(H, rs, 26, 48, offen="u")
        H.form(H.rechteck(-1, 27, 97, 35), tu, kante=2)
        H.form(H.ellipse(32, 31, 4.4), me, kante=1, relief=1.3)
        H.glut(H.ellipse(32, 31, 1.8), sg, 2)
        hose(L, rs)
        L.form(L.rechteck(-1, -1, 65, 33), rs, kante=3, offen="o", rund=1)
        for x in (3, 12, 21, 30, 39, 48, 57):
            l = L.linie([(x, 1), (x + 2, 32)], 1.2)
            L.mal(l, 0.7); L.mal(L.schieb(l, 1, 0), 1.16)
        L.form(L.poly((AA - 7, -1), (AA + 7, -1), (AA + 5, 22), (AA, 27), (AA - 5, 22)), tu, kante=2, offen="o")
        L.zier(L.linie([(AA - 7, 0), (AA - 5, 22), (AA, 27), (AA + 5, 22), (AA + 7, 0)], 1.6), me)
        L.form(L.stern(AA, 12, 4, 1.8, 8), me, kante=1)
        L.form(L.rechteck(-1, 32, 65, 35), me, kante=1, relief=1.3)
        L.wicklung(L.rechteck(-1, 35, 65, 48), ka, 4, 0.25)
        L.form(L.ellipse(AV, 29, 3.4), me, kante=1, relief=1.2)

    def schuhe(self):
        S = self.S
        rs, tu, me, ka = M["rotsand"], M["tuerkkageroude"], M["messing"], M["kamelleder"]
        stiefel(S, ka, M["dunkelleder"], None, y0=30, stulpe=tu, stulpe_h=4, spitz=3)
        S.zier(S.rechteck(-1, 35, 65, 37), me)
        S.form(S.poly((AV - 7, 47), (AV - 5, 42), (AV, 39), (AV + 5, 42), (AV + 7, 47)), me, kante=2, rund=1)
        S.juwel(AV, 43, 1.6, M["tuerkkageroude"])
        for x in range(AA - 6, AA + 8, 3):
            S.form(S.rechteck(x - 0.6, 37, x + 0.6, 42), M["zirkusrot"], kante=1, umriss=False)
        sohle_flaeche(self.Su, M["dunkelleder"])

    def zier_brust(self, m):
        me, tu, sg = M["messing"], M["tuerkkageroude"], M["sonnenglut"]
        m.kasten((12.2, 12.4, 4.9), (16.4, 14.9, 11.1), me, rot=(0, 0, -18), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((6.8, 8.8, 4.6), (9.2, 11.2, 5.3), me, rot=(0, 0, 45))
        m.kasten((7.3, 9.3, 4.3), (8.7, 10.7, 5.0), sg)

    def zier_schuhe(self, m):
        m.strecke((11.2, 1.6, 4.0), (11.4, 3.4, 2.0), 1.3, M["kamelleder"], sym=True)
        m.strecke((11.4, 3.2, 2.2), (11.5, 4.8, 2.8), 0.8, M["messing"], sym=True)

    def helm(self, m):
        rs, tu, me, ka, sg = M["rotsand"], M["tuerkkageroude"], M["messing"], M["kamelleder"], M["sonnenglut"]
        f = helmstreifen(self.samen)
        helm_grund(f, rs)
        for x in range(0, 160, 12):
            l = f.linie([(x, 14), (x + 4, 41)], 1.2)
            f.mal(l, 0.7); f.mal(f.schieb(l, 1, 0), 1.16)
        # Gesichtstuch, Augen frei
        f.form(f.poly((41, 26), (60, 29), (79, 26), (79, 41), (41, 41)), tu, kante=2, offen="u")
        for k in range(3):
            f.mal(f.linie([(42, 30 + 4 * k), (60, 34 + 4 * k), (78, 30 + 4 * k)], 1), 0.72)
        f.loch(f.poly((45, 16), (75, 16), (75, 26), (60, 28), (45, 26)))
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), rs, kante=3)
        m.schale(f, o, M["futter"])

        # Turban: gegenlaeufig gedrehte Wuelste
        def wulst(mt):
            def w(g, r):
                g.form(g.alles(), mt, kante=2, rund=1)
                for x in range(-g.h, g.w, 7):
                    l = g.linie([(x, g.h), (x + g.h * 1.1, 0)], 1.0)
                    g.mal(l, 0.7); g.mal(g.schieb(l, 1, 0), 1.15)
            return w
        m.kasten((1.8, 9.6, 1.8), (14.2, 12.2, 14.2), wulst(rs), rot=(0, 0, 4), um=(8, 11, 8))
        m.kasten((2.0, 11.6, 2.0), (14.0, 14.0, 14.0), wulst(tu), rot=(3, 0, -5), um=(8, 12, 8))
        m.kasten((3.0, 13.6, 3.0), (13.0, 15.8, 13.0), wulst(rs), rot=(-3, 0, 4), um=(8, 14, 8))
        m.kasten((4.8, 15.4, 4.8), (11.2, 17.0, 11.2), wulst(rs), rot=(0, 20, 0), um=(8, 16, 8))
        m.kasten((6.4, 16.8, 6.4), (9.6, 17.8, 9.6), me, rot=(0, 45, 0))
        # Brosche mit Federn
        m.kasten((6.4, 11.4, 0.9), (9.6, 14.6, 2.2), me, rot=(0, 0, 45), kante=1)
        m.kasten((7.0, 12.0, 0.5), (9.0, 14.0, 1.4), tu, kante=1)
        m.kasten((7.4, 12.4, 0.2), (8.6, 13.6, 1.0), sg, rot=(0, 0, 45))
        fe = Flaeche(14, 40, samen=3)
        q = fe.poly((7, 40), (4, 30), (1, 16), (3, 5), (8, 0), (13, 7), (12, 18), (9, 30))
        fe.form(q, tu.als("fell"), kante=1)
        fe.form(fe.ellipse(7.4, 9, 3.4, 4.4), me, kante=1, schatten=False)
        fe.form(fe.ellipse(7.4, 9.4, 1.8, 2.4), rs, kante=1, schatten=False)
        fe.fein(fe.linie([(7, 39), (7.4, 14)], 1), me, 6)
        for (x, r_, s) in ((8, 0, 1.0), (6.4, 14, 0.86), (9.6, -14, 0.86)):
            m.blatt(fe, (x, 14 + 4.8 * s, 2.0), 3.2 * s, 9.6 * s, rot=(-12, 0, r_), um=(8, 13.6, 2))
        # Schutzbrille hochgeschoben: zwei Messingringe
        for x in (0,):
            m.kasten((8.6, 8.4, 1.4), (12.0, 10.8, 2.8), me, sym=True, kante=1)
            m.kasten((9.2, 8.9, 1.1), (11.4, 10.3, 1.6), sg, sym=True)
        m.kasten((2.4, 9.2, 2.6), (13.6, 10.0, 13.6), ka, ohne="up down north")
        # flatternde Schleier
        sl = Flaeche(22, 40, samen=self.samen)
        q = sl.poly((2, 0), (20, 0), (21, 14), (17, 26), (20, 34), (14, 38), (9, 33), (4, 40), (2, 26), (4, 12))
        sl.form(q, tu, kante=2)
        for x in (7, 12, 17):
            l = sl.linie([(x, 1), (x - 1, 34)], 1)
            sl.mal(l & q, 0.72); sl.mal(sl.schieb(l, 1, 0) & q, 1.15)
        m.blatt(sl, (11.4, 5.4, 15.2), 5, 10, rot=(-22, 14, 8), um=(11, 10, 13.6))
        m.blatt(sl, (4.8, 5.0, 14.8), 5, 9.4, rot=(-14, -12, -6), um=(5, 10, 13.6))
        # Ohrgehaenge
        m.kasten((13.0, 6.6, 5.2), (13.6, 8.8, 7.0), me, sym=True)
        for k in range(3):
            m.kasten((13.1, 4.6 - 0.2 * (k % 2), 5.2 + 0.7 * k), (13.5, 6.6, 5.6 + 0.7 * k), M["zirkusrot"], sym=True)


class Spiegel(Satz):
    akzent = "#e0ecf7"

    def glasflaeche(self, f, m, samen=0, splitter=True):
        """Spiegelglas: diagonale Reflexe, feine Spruenge."""
        m = np.asarray(m)
        sp = M["spiegel"]
        t = (f.X * 0.8 + f.Y * 1.1)
        w = 0.48 + 0.30 * np.sin(t * 0.33 + samen) + 0.10 * np.sin(t * 0.9)
        idx = np.clip(np.rint(w * 7), 1, 7).astype(int)
        f.rgb = np.where(m[..., None], sp.ramp[idx], f.rgb)
        f.a = np.where(m, 1.0, f.a)
        if splitter:
            _, kante, _ = zellen(f.w, f.h, 10, (self.samen, samen, "s"), f.wrap)
            f.mal(m & (kante < 0.7), 0.62)
            f.misch(m & f.schieb(kante < 0.7, 1, 1), (1, 1, 1), 0.4)

    def seite(self, f, x0, y0, x1, y1, m=None):
        f.form(f.rechteck(x0, y0, x1, y1), M["pergament"], kante=1)
        r = zufall(self.samen, x0, y0)
        for y in range(int(y0) + 2, int(y1) - 1, 2):
            f.mal(f.rechteck(x0 + 1.4, y, x1 - 1.4 - r.uniform(0, (x1 - x0) * 0.35), y + 1), 0.62)

    def brust(self):
        K, A = self.K, self.A
        si, bu, pe, go, gl = M["silber"], M["buchleder"], M["pergament"], M["altgold"], M["spiegelglut"]
        platte_rundum(K, bu, offen="ou")
        # Seiten: Buchruecken im Regal
        for x0 in (0, 48):
            for k, x in enumerate((1, 5, 8, 12)):
                mt = (bu, M["robe_rot"], M["frosttuch"], M["tang"])[(k + x0 // 48) % 4]
                K.form(K.rechteck(x0 + x, 3, x0 + x + 3.4, 20), mt, kante=1, relief=1.3)
                K.form(K.rechteck(x0 + 15 - x - 2, 22, x0 + 15 - x + 1.4, 38), mt, kante=1, relief=1.3)
                K.fein(K.rechteck(x0 + x, 6, x0 + x + 3, 7) | K.rechteck(x0 + x, 16, x0 + x + 3, 17), go, 6)
            K.form(K.rechteck(x0, 20, x0 + 16, 22), M["planke"] if "planke" in M else go, kante=1)
        # aufgeschlagenes Buch als Brustplatte
        K.form(K.poly((15, 2), (32, 6), (49, 2), (49, 27), (32, 31), (15, 27)), bu, kante=2, relief=1.2)
        for s in (0, 1):
            x0, x1 = (18, 31) if not s else (33, 46)
            K.form(K.poly((x0, 3 if not s else 5), (x1, 5 if not s else 3), (x1, 28 if not s else 25), (x0, 25 if not s else 28)), pe, kante=1)
            for y in range(7, 25, 2):
                K.mal(K.rechteck(x0 + 1.5, y, x1 - 1.5 - (y * 7 % 4), y + 1), 0.62)
        # Spiegelherz
        K.form(K.ellipse(32, 15, 7.6, 9), si, kante=2, relief=1.3)
        self.glasflaeche(K, K.ellipse(32, 15, 5.8, 7.2), 1)
        K.misch(K.poly((29, 9), (31, 8), (28, 18), (27, 16)), (1, 1, 1), 0.7)
        K.glut(K.linie([(32, 8), (33, 13), (31, 16), (33, 22)], 0.9), gl, 2, 0.4)
        # Splitterbauch
        for (pts, s) in ((((22, 33), (28, 31), (30, 38), (24, 40)), 2), (((31, 33), (38, 32), (36, 40), (31, 39)), 3), (((39, 33), (44, 31), (43, 38), (38, 40)), 4)):
            q = K.poly(*pts)
            K.form(K.dick(q), si, kante=1)
            self.glasflaeche(K, q, s, False)
        guertel(K, M["dunkelleder"], si, 41, 46)
        self.seite(K, 20, 42, 25, 48)
        # Ruecken: hoher Spiegel mit Auge
        K.form(K.ellipse(80, 21, 13, 19), si, kante=3, relief=1.2)
        for i in range(12):
            w = math.radians(30 * i)
            K.form(K.ellipse(80 + 12.4 * math.cos(w), 21 + 18.2 * math.sin(w), 1.8), go, kante=1, relief=1.3, schatten=False)
        self.glasflaeche(K, K.ellipse(80, 21, 10, 16), 7)
        au = K.poly((72, 21), (76, 17), (80, 16), (84, 17), (88, 21), (84, 25), (80, 26), (76, 25))
        K.form(au, M["perlmutt"], kante=1)
        K.setz(K.ellipse(80, 21, 3.6, 4.4), M["lapis"].ton(3))
        K.glut(K.ellipse(80, 21, 1.4, 3), gl, 1, 0.4)
        K.misch(K.poly((73, 8), (77, 6), (74, 20), (71.6, 18)), (1, 1, 1), 0.6)
        self.Ko.form(self.Ko.alles(), bu, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 8), si, kante=2)
        self.Ku.form(self.Ku.alles(), bu)
        aermel(A, bu)
        for k in range(3):
            for s in (-1, 1):
                pass
        # Schulter: facherartige Seiten unter Spiegelscherbe
        for k in range(5):
            x = AA - 14 + 7 * k
            A.form(A.poly((x - 5, -1), (x + 5, -1), (x + 4 + (k - 2), 15 - abs(k - 2)), (x - 4 + (k - 2), 15 - abs(k - 2))), pe, kante=1, offen="o", ton=-0.04 * (k % 2))
            for y in (9, 11, 13):
                A.mal(A.rechteck(x - 2 + (k - 2) * 0.7, y, x + 2.6 + (k - 2) * 0.7, y + 1), 0.66)
        q = A.poly((AA - 11, -1), (AA + 11, -1), (AA + 8, 8), (AA + 1, 13), (AA - 6, 9))
        A.form(A.dick(q), si, kante=2, offen="o", relief=1.3)
        self.glasflaeche(A, q, 3)
        A.misch(A.poly((AA - 5, 0), (AA - 1, 0), (AA - 4, 8), (AA - 6, 6)), (1, 1, 1), 0.6)
        A.wicklung(A.rechteck(-1, 20, 65, 30), pe, 4, 0.2, ton=-0.05)
        for x in range(2, 64, 3):
            if x % 7:
                A.mal(A.rechteck(x, 22 + (x % 3) * 3, x + 2, 23 + (x % 3) * 3), 0.6)
        stulpe(A, si, go, y0=32, y1=43, tief=-6, handschuh=M["dunkelleder"])
        q = A.poly((AA, 31), (AA + 4, 36), (AA, 42), (AA - 4, 36))
        self.glasflaeche(A, q, 5, False)
        arm_oben(self.Ao, si, go)
        self.Au.form(self.Au.alles(), M["dunkelleder"])

    def beine(self):
        H, L = self.H, self.L
        si, bu, pe, go, gl = M["silber"], M["buchleder"], M["pergament"], M["altgold"], M["spiegelglut"]
        platte_rundum(H, bu, 26, 48, offen="u")
        guertel(H, M["dunkelleder"], si, 29, 35)
        self.seite(H, 18, 34, 25, 47); self.seite(H, 40, 34, 47, 46)
        hose(L, bu)
        for k, (x, y1) in enumerate(((2, 22), (9, 19), (16, 23), (23, 20), (30, 22), (52, 20), (59, 23))):
            self.seite(L, x - 3, -1, x + 4, y1)
        q = L.poly((AA - 5, 2), (AA + 6, 1), (AA + 3, 14), (AA - 3, 17))
        L.form(L.dick(q), si, kante=1, relief=1.3)
        self.glasflaeche(L, q, 2, False)
        knie(L, si, go, 27, 7, "raute")
        self.glasflaeche(L, L.poly((AV, 22), (AV + 5, 27), (AV, 32), (AV - 5, 27)), 4, False)
        L.glut(L.ellipse(AV, 27, 1.2), gl, 2, 0.4)
        schienbein(L, si, go, 36)

    def schuhe(self):
        S = self.S
        si, bu, pe, go, gl = M["silber"], M["buchleder"], M["pergament"], M["altgold"], M["spiegelglut"]
        stiefel(S, bu, M["dunkelleder"], None, y0=29, stulpe=si, stulpe_h=3, kappe=si, spitz=4)
        q = S.poly((AV, 31), (AV + 4, 35), (AV, 42), (AV - 4, 35))
        S.form(S.dick(q), go, kante=1)
        self.glasflaeche(S, q, 2, False)
        S.wicklung(S.rechteck(-1, 33, 65, 38) & ~S.dick(q, 2), pe, 3, 0.2)
        q = S.poly((AV - 8, 47), (AV - 5, 43), (AV + 5, 43), (AV + 8, 47))
        self.glasflaeche(S, q, 6, False)
        S.zier(S.rechteck(-1, 44, 16, 46) | S.rechteck(32, 44, 65, 46), go)
        sohle_flaeche(self.Su, M["dunkelleder"])

    def zier_brust(self, m):
        si, pe = M["silber"], M["pergament"]
        g = Flaeche(24, 28, samen=1)
        g.form(g.ellipse(12, 14, 12, 14), si, kante=2, relief=1.3)
        self.glasflaeche(g, g.ellipse(12, 14, 9, 11), 2)
        g.a = np.where(g.ellipse(12, 14, 12, 14), 1.0, 0.0)
        m.blatt(g, (8, 9.6, 4.7), 5.2, 6.2)
        m.kasten((12.0, 12.6, 5), (16.2, 13.2, 11), pe, rot=(0, 0, -10), um=(12.2, 14, 8), sym=True)
        m.kasten((12.2, 13.4, 5.2), (16.0, 14.0, 10.8), pe, rot=(0, 0, -20), um=(12.2, 14, 8), sym=True)
        m.kasten((12.6, 14.1, 6.2), (15.4, 14.9, 9.8), M["spiegel"], rot=(0, 0, -20), um=(12.2, 14, 8), sym=True)

    def helm(self, m):
        si, bu, pe, go, gl = M["silber"], M["buchleder"], M["pergament"], M["altgold"], M["spiegelglut"]
        f = helmstreifen(self.samen)
        helm_grund(f, bu)
        for x0 in (0, 80):
            f.form(f.rechteck(x0 + 4, 3, x0 + 36, 37), bu, kante=3, ton=0.06)
            f.zier(f.rechteck(x0 + 7, 6, x0 + 33, 34) & ~f.rechteck(x0 + 9, 8, x0 + 31, 32), go)
            f.form(f.stern(x0 + 20, 20, 8, 3.6, 8), si, kante=1, relief=1.3)
            f.form(f.ellipse(x0 + 20, 20, 3.4), go, kante=1)
        for k in range(6):
            x = 122 + 6.2 * k
            f.form(f.rechteck(x, 3, x + 5.6, 36), (bu, M["robe_rot"], M["frosttuch"], M["tang"], bu, M["robe_rot"])[k], kante=1, relief=1.3)
            f.fein(f.rechteck(x + 0.6, 8, x + 5, 9) | f.rechteck(x + 0.6, 28, x + 5, 29), go, 6)
        # Spiegelgesicht
        f.form(f.ellipse(60, 20, 18.5, 20.5), si, kante=3, relief=1.3)
        self.glasflaeche(f, f.ellipse(60, 20, 14.6, 16.6), 2)
        f.misch(f.poly((50, 10), (56, 5), (50, 24), (46, 20)), (1, 1, 1), 0.7)
        f.misch(f.poly((59, 5), (62, 4.6), (53, 30), (51, 28)), (1, 1, 1), 0.4)
        for s in (-1, 1):
            f.setz(f.poly((60 + s * 4, 20), (60 + s * 10, 18), (60 + s * 11, 20.5), (60 + s * 6, 22)), M["lapis"].ton(1))
            f.glut(f.ellipse(60 + s * 7.4, 20, 1.2), gl, 1, 0.4)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), bu, kante=3)
        o.form(o.poly((20, 3), (37, 20), (20, 37), (3, 20)), si, kante=2)
        self.glasflaeche(o, o.poly((20, 8), (32, 20), (20, 32), (8, 20)), 5)
        m.schale(f, o, M["futter"])
        # Silberrahmen
        for i in range(12):
            w = math.radians(30 * i)
            m.kasten((8 + 4.5 * math.sin(w) - 1.35, 8.1 + 5.0 * math.cos(w) - 0.6, 2.2), (8 + 4.5 * math.sin(w) + 1.35, 8.1 + 5.0 * math.cos(w) + 0.6, 3.1), si if i % 3 else go, rot=(0, 0, -30 * i))
        m.kasten((6.9, 12.4, 1.8), (9.1, 14.6, 3.0), go, rot=(0, 0, 45), kante=1)
        m.kasten((7.4, 12.9, 1.5), (8.6, 14.1, 2.2), gl, rot=(0, 0, 45))
        # Buchdeckel als Seitenfluegel mit Blaettern
        m.kasten((13.0, 3.6, 4.2), (13.7, 12.6, 12.4), bu, sym=True, kante=2)
        for k, w in enumerate((8, 18, 28)):
            m.kasten((13.6, 4.4 + 0.3 * k, 4.8), (13.9, 12.0 - 0.3 * k, 12.4 + 0.4 * k), pe, rot=(0, w, 0), um=(13.6, 8, 4.8), sym=True)
        # Scherbenkrone
        for (x, z, h, b, r) in ((8, 4.6, 5.4, 2.0, 0), (5.2, 5, 4.2, 1.6, 10), (10.8, 5, 4.2, 1.6, -10), (3.6, 7.2, 3.2, 1.4, 18), (12.4, 7.2, 3.2, 1.4, -18)):
            g = Flaeche(int(b * 4), int(h * 4), samen=int(x * 10))
            q = g.poly((g.w * 0.1, g.h), (0, g.h * 0.4), (g.w * 0.55, 0), (g.w, g.h * 0.3), (g.w * 0.85, g.h))
            self.glasflaeche(g, q, int(x))
            g.form(q & ~g.schieb(q, 1, 1) | q & ~g.schieb(q, -1, 0), si, kante=1, umriss=False, schatten=False, ton=0.2)
            m.blatt(g, (x, 13.0 + h / 2, z), b, h, rot=(-8, 0, r), um=(x, 13, z), licht=6)
            m.blatt(g, (x, 12.8 + h * 0.42, z + 0.9), b * 0.9, h * 0.84, rot=(6, 24, r), um=(x, 13, z + 0.9), licht=6)
        m.kasten((3.4, 12.9, 3.4), (12.6, 13.6, 12.6), si, kante=1)
        # Schreibfedern
        fe = Flaeche(12, 40, samen=3)
        q = fe.poly((5, 40), (4, 30), (1, 18), (3, 6), (8, 0), (11, 8), (10, 20), (7, 32))
        fe.form(q, M["perlmutt"].als("fell"), kante=1)
        fe.fein(fe.linie([(5.4, 39), (7, 4)], 1), bu, 3)
        m.blatt(fe, (14.2, 16.6, 10.8), 2.8, 9.4, rot=(-18, 50, -20), um=(13.4, 12, 10))
        m.blatt(fe, (13.4, 15.8, 11.8), 2.6, 8.6, rot=(-30, 60, -10), um=(13.2, 12, 11))
        # Lesezeichen
        lz = M["zirkusrot"]
        m.kasten((6.0, -0.6, 13.0), (7.2, 4.2, 13.4), lz, rot=(-6, 0, 4))
        m.kasten((9.0, 0.6, 13.0), (10.2, 4.2, 13.4), M["frosttuch"], rot=(-8, 0, -4))


class Maske(Satz):
    akzent = "#ff6a5a"

    def rauten(self, f, m, a, b, gx=8, gy=10, ton=0.0):
        m = np.asarray(m)
        u = np.floor(f.X / gx + f.Y / gy).astype(int)
        v = np.floor(f.X / gx - f.Y / gy).astype(int)
        q = ((u + v) % 2 == 0)
        f.form(m, a, kante=1, offen="ou", umriss=False, schatten=False, ton=ton)
        f.form(m & q, b, kante=1, umriss=False, schatten=False, relief=0.8, ton=ton)

    def brust(self):
        K, A = self.K, self.A
        ro, we, go, po, la, sw = M["zirkusrot"], M["zirkusweiss"], M["gold"], M["porzellan"], M["lampion"], M["samt_schwarz"]
        self.rauten(K, K.alles(), we, ro, 8, 12)
        K.form(K.rechteck(64, -1, 96, 49), ro, kante=2, offen="ou")
        # Mittelband mit Goldknoepfen
        K.form(K.poly((28, -1), (36, -1), (36, 42), (28, 42)), sw, kante=2, offen="o")
        K.sym(K.rechteck(27, -1, 28.6, 42), KV, go, kante=1, relief=1.3, schatten=False)
        for y in (13, 20, 27, 34):
            K.form(K.ellipse(32, y, 2.4), go, kante=1, relief=1.4)
            K.glut(K.ellipse(32, y, 0.9), la, 1, 0.4)
        # Halskrause
        K.form(K.ellipse(32, -3, 20, 13) & (K.Y > -1), we, kante=3, offen="o")
        for i in range(11):
            w = math.radians(14 + 15.2 * i)
            K.mal(K.linie([(32 + 6 * math.cos(w), -3 + 4 * math.sin(w)), (32 + 20 * math.cos(w), -3 + 13 * math.sin(w))], 1.0) & (K.Y > 0), 0.75)
        K.zier(K.bogen(32, -3, 19, 12, 168, 1.6, ry=12.4) & (K.Y > 0), go)
        guertel(K, sw, go, 41, 46)
        K.form(K.ellipse(32, 43.5, 4), po, kante=1)
        grinsen(K, 32, 44, 3, 3, 4)
        # Ruecken: grosse Grinsemaske auf Streifen
        for k in range(4):
            K.form(K.rechteck(66 + 8 * k, -1, 70 + 8 * k, 49), we, kante=1, offen="ou", umriss=False, schatten=False)
        q = K.poly((68, 6), (74, 2), (86, 2), (92, 6), (94, 18), (91, 30), (80, 40), (69, 30), (66, 18))
        K.form(K.dick(q), go, kante=1, relief=1.4)
        K.form(q, po, kante=3, rund=1.4)
        for s in (-1, 1):
            e = K.poly((80 + s * 3, 14), (80 + s * 6, 9.4), (80 + s * 11, 12), (80 + s * 10, 16), (80 + s * 6, 14))
            K.setz(e, M["dunkel"].ton(0))
            K.glut(K.ellipse(80 + s * 7, 12.4, 0.9), la, 1, 0.5)
            K.form(K.ellipse(80 + s * 9, 21, 2.4), ro, kante=1, schatten=False)
        grinsen(K, 80, 25, 11, 11, 9)
        K.form(K.poly((80, 14), (82, 20), (78, 20)), po, kante=1, ton=-0.1, schatten=False)
        self.Ko.form(self.Ko.alles(), we, kante=3, offen="u")
        for i in range(16):
            w = math.radians(22.5 * i)
            self.Ko.mal(self.Ko.linie([(16, 8), (16 + 18 * math.cos(w), 8 + 10 * math.sin(w))], 1), 0.75)
        self.Ku.form(self.Ku.alles(), sw)
        # Arme: Puffaermel gestreift, Rauten
        aermel(A, we)
        for k in range(8):
            A.form(A.rechteck(8 * k, -1, 8 * k + 4, 49), ro, kante=1, offen="ou", umriss=False, schatten=False)
        q = A.rechteck(-1, -2, 65, 17)
        A.mal(A.rechteck(-1, 14, 65, 17), 0.8)
        A.form(A.rechteck(-1, 16, 65, 19), go, kante=1, relief=1.3)
        q = bogenband(A, AA, 15, -2, 8, 4)
        A.form(q, go, kante=2, offen="o", rund=1.2)
        A.form(A.ellipse(AA, 4, 4.4, 4.2), po, kante=1)
        grinsen(A, AA, 5, 3.4, 3, 4)
        A.setz(A.ellipse(AA - 1.6, 2.6, 0.8) | A.ellipse(AA + 1.6, 2.6, 0.8), M["dunkel"].ton(0))
        for dx in (-12, -6, 6, 12):
            A.form(A.ellipse(AA + dx, 11 + 2 * (1 - abs(dx) / 14), 1.6), go, kante=1, relief=1.4)
        A.form(A.poly((-1, 34), (AA, 30), (17, 34), (33, 34), (49, 34), (65, 34), (65, 41), (-1, 41)), we, kante=2)
        for x in range(0, 64, 4):
            A.mal(A.rechteck(x, 32, x + 1, 41), 0.8)
        A.zier(A.rechteck(-1, 39, 65, 41), go)
        A.form(A.rechteck(-1, 41, 65, 49), M["porzellan"], kante=1, offen="u")
        for x in (19, 23, 27):
            A.gravur(A.rechteck(x, 43, x + 1, 49))
        self.Ao.form(self.Ao.alles(), go, kante=3, rund=1)
        self.Au.form(self.Au.alles(), M["porzellan"])

    def beine(self):
        H, L = self.H, self.L
        ro, we, go, po, la, sw = M["zirkusrot"], M["zirkusweiss"], M["gold"], M["porzellan"], M["lampion"], M["samt_schwarz"]
        platte_rundum(H, sw, 26, 48, offen="u")
        guertel(H, sw, None, 29, 34)
        H.form(H.ellipse(32, 31.5, 4.2), go, kante=1, relief=1.3)
        for x in range(0, 96, 8):
            H.form(H.poly((x, 34), (x + 8, 34), (x + 4, 44)), ro if (x // 8) % 2 else we, kante=1)
            H.form(H.ellipse(x + 4, 44, 1.4), go, kante=1, relief=1.3)
        self.rauten(L, L.alles(), we, ro, 8, 12)
        L.form(L.rechteck(-1, -1, 65, 3), sw, kante=1, offen="o")
        for x in (0, 8, 16, 24, 32, 40, 48, 56):
            q = L.poly((x, 2), (x + 8, 2), (x + 4, 15))
            L.form(q, ro if (x // 8) % 2 else we, kante=1)
            L.form(L.ellipse(x + 4, 15, 1.6), go, kante=1, relief=1.4)
        L.form(L.ellipse(AV, 26, 6.6, 7), po, kante=2, rund=1.4)
        L.setz(L.ellipse(AV - 2.4, 24, 1.1, 1.4) | L.ellipse(AV + 2.4, 24, 1.1, 1.4), M["dunkel"].ton(0))
        grinsen(L, AV, 28, 4.4, 4, 5)
        L.form(L.rechteck(-1, 36, 65, 39), go, kante=1, relief=1.3)

    def schuhe(self):
        S = self.S
        ro, we, go, po, sw = M["zirkusrot"], M["zirkusweiss"], M["gold"], M["porzellan"], M["samt_schwarz"]
        stiefel(S, ro, sw, None, y0=31, stulpe=None)
        for x in range(0, 64, 8):
            S.form(S.poly((x, 29), (x + 8, 29), (x + 4, 38)), we if (x // 8) % 2 else ro, kante=1, aussen=True)
            S.form(S.ellipse(x + 4, 38, 1.5), go, kante=1, relief=1.4)
        S.form(S.poly((AV - 8, 47), (AV - 6, 42), (AV, 40), (AV + 6, 42), (AV + 8, 47)), we, kante=2, rund=1)
        S.form(S.ellipse(AV, 42, 2.6), go, kante=1, relief=1.4)
        S.zier(S.rechteck(-1, 45, 65, 47), go)
        sohle_flaeche(self.Su, sw)

    def zier_brust(self, m):
        go, we, po = M["gold"], M["zirkusweiss"], M["porzellan"]
        for i, w in enumerate((0, 22.5, 45, 67.5)):
            m.kasten((3.6, 12.8, 3.6), (12.4, 14.0, 12.4), we, rot=(0, w, 0), um=(8, 13.4, 8), ton=0.03 * (i % 2), ohne="down")
        m.kasten((14.4, 10.2, 7.2), (16, 11.8, 8.8), go, sym=True, rot=(0, 45, 0))

    def zier_schuhe(self, m):
        ro, go = M["zirkusrot"], M["gold"]
        m.strecke((11.2, 1.4, 3.8), (11.5, 3.2, 1.6), 1.8, ro, sym=True)
        m.strecke((11.5, 3.0, 1.8), (11.5, 5.2, 2.2), 1.1, ro, sym=True)
        m.kasten((10.8, 4.8, 1.5), (12.2, 6.2, 2.9), go, sym=True, rot=(0, 45, 0))

    def helm(self, m):
        ro, we, go, po, la, sw = M["zirkusrot"], M["zirkusweiss"], M["gold"], M["porzellan"], M["lampion"], M["samt_schwarz"]
        f = helmstreifen(self.samen)
        self.rauten(f, f.alles(), we, ro, 10, 14)
        f.form(f.rechteck(-1, 35, 161, 41), sw, kante=1, offen="u")
        for x in range(4, 160, 10):
            f.form(f.ellipse(x, 37.5, 1.7), go, kante=1, relief=1.4)
        f.setz(f.rechteck(42, 4, 78, 41), M["dunkel"].ton(1))
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        self.rauten(o, o.alles(), we, ro, 10, 10)
        m.schale(f, o, M["futter"])
        # Porzellanmaske
        ms = Flaeche(42, 44, samen=self.samen)
        q = ms.poly((4, 4), (12, 0), (30, 0), (38, 4), (41, 16), (38, 30), (28, 41), (21, 43), (14, 41), (4, 30), (1, 16))
        ms.form(q, po, kante=3, rund=1.4)
        for s in (-1, 1):
            e = ms.poly((21 + s * 3.5, 17), (21 + s * 8, 11), (21 + s * 14, 14), (21 + s * 15, 19), (21 + s * 9, 16.5))
            ms.form(ms.dick(e), sw, kante=1, schatten=False)
            ms.setz(e, M["dunkel"].ton(0))
            # Traenenraute und Wange
            ms.form(ms.poly((21 + s * 9, 19), (21 + s * 11, 24), (21 + s * 9, 30), (21 + s * 7, 24)), ro if s < 0 else sw, kante=1, schatten=False)
            ms.form(ms.poly((21 + s * 4, 10), (21 + s * 9, 6), (21 + s * 16, 9), (21 + s * 9, 8.4)), go, kante=1, schatten=False)
        grinsen(ms, 21, 30, 15, 12, 11)
        ms.gravur(ms.linie([(4, 22), (7, 25), (6, 28)], 1) | ms.linie([(38, 22), (35, 25), (36, 28)], 1), 0.7)
        ms.form(ms.poly((21, 1), (24, 5), (21, 9), (18, 5)), ro, kante=1, schatten=False)
        # Sprung
        ms.mal(ms.linie([(33, 1), (30, 6), (33, 9), (31, 13)], 0.9), 0.45)
        m.kasten((2.75, 2.5, 1.9), (13.25, 13.5, 2.9), po, nur=("north", "south"), bilder={"north": ms, "south": ms.dreh(kx=True)})
        m.kasten((9.0, 8.9, 1.75), (10.6, 9.5, 2.1), la, sym=True, rot=(0, 0, 12))
        # lange Nase
        m.strecke((8, 7.8, 2.0), (8, 7.0, -1.4), 1.5, po, dreh=45)
        m.strecke((8, 7.1, -1.2), (8, 7.4, -2.8), 0.9, ro, dreh=45)
        # Narrenkappe: drei Zipfel mit Schellen
        def streif(a, b):
            def w(g, r):
                g.form(g.alles(), a, kante=1)
                for y in range(0, g.h, 6):
                    g.form(g.rechteck(0, y, g.w, y + 3), b, kante=1, umriss=False, schatten=False)
            return w
        m.kasten((2.6, 12.6, 2.6), (13.4, 14.2, 13.4), we, ohne="down", kante=1)
        m.kasten((2.3, 11.8, 2.3), (13.7, 13.0, 13.7), go, ohne="up down", kante=1)
        a = len(m.el)
        for (pts, b) in (([(10.6, 13.6, 8), (13.8, 16.8, 8), (17.4, 17.6, 8), (19.4, 14.8, 8)], (4.4, 3.2, 1.9)),):
            for i in range(3):
                m.strecke(pts[i], pts[i + 1], b[i], (ro, streif(ro, we), ro)[i], b1=b[i] * 0.9)
            p = pts[-1]
            m.kasten((p[0] - 0.9, p[1] - 1.4, p[2] - 0.9), (p[0] + 0.9, p[1] + 0.4, p[2] + 0.9), go, rot=(0, 45, 0), kante=1)
            m.kasten((p[0] - 0.4, p[1] - 1.7, p[2] - 0.4), (p[0] + 0.4, p[1] - 1.2, p[2] + 0.4), la)
        m.spiegle_ab(a)
        pts = [(8, 14, 9), (8, 18.4, 11.4), (8, 19.8, 15.2), (8, 17.2, 18.2)]
        for i, b in enumerate((4.6, 3.4, 2.0)):
            m.strecke(pts[i], pts[i + 1], b, (we, streif(we, ro), we)[i], b1=b * 0.9)
        p = pts[-1]
        m.kasten((p[0] - 0.9, p[1] - 1.4, p[2] - 0.9), (p[0] + 0.9, p[1] + 0.4, p[2] + 0.9), go, rot=(0, 45, 0), kante=1)
        # Schellenrand und Krause
        for x in (3.2, 5.6, 8, 10.4, 12.8):
            m.kasten((x - 0.55, 10.9, 1.6), (x + 0.55, 12.0, 2.5), go, rot=(0, 0, 45))
        for i, w in enumerate((0, 22.5, 45, 67.5)):
            m.kasten((1.6, 1.8, 1.6), (14.4, 2.9, 14.4), we, rot=(0, w, 0), um=(8, 2.4, 8), ton=0.04 * (i % 2), kante=1)


class Wal(Satz):
    akzent = "#4affdf"

    def punkte(self, f, pkt, gl, r=1.0):
        for (x, y) in pkt:
            f.glut(f.ellipse(x, y, r), gl, 2, 0.5)

    def brust(self):
        K, A = self.K, self.A
        wh, wb, fl, gl, mu = M["walhaut"], M["walbein"], M["fleisch"], M["biolicht"], M["muschel"]
        platte_rundum(K, wh)
        # Kehlfurchen seitlich
        for x in (2, 6, 10, 14, 50, 54, 58, 62):
            K.gravur(K.linie([(x, 2), (x + 0.6, 42)], 1.0), 0.6, 0.18)
        # offener Leib: Fleisch, Rippen
        q = K.poly((22, 2), (42, 2), (45, 14), (43, 30), (37, 40), (27, 40), (21, 30), (19, 14))
        K.form(K.dick(q, 2), wh, kante=2, ton=0.1)
        K.form(q, fl, kante=2, relief=-1.0, ton=-0.1)
        K.misch(K.ellipse(32, 18, 8, 10), gl.ton(3), 0.35)
        K.glut(K.ellipse(32, 17, 2.6, 3.6), gl, 4, 0.5)
        for k in range(5):
            y = 5 + 7 * k
            b = (11, 12.6, 12.4, 11, 8.6)[k]
            K.sym(K.linie([(31, y), (32 - b * 0.6, y - 0.6), (32 - b, y + 2.6), (32 - b * 1.05, y + 6)], 2.6), KV, wb, kante=1, relief=1.4)
        K.form(K.poly((30.4, 1), (33.6, 1), (34, 30), (32, 37), (30, 30)), wb, kante=2, rund=1)
        for (x, y, r) in ((18, 30, 2.2), (20.5, 34, 1.6), (45, 26, 2.2), (46, 31, 1.6), (43.6, 36, 1.8)):
            K.form(K.ellipse(x, y, r), mu, kante=1, relief=1.3)
            K.setz(K.ellipse(x, y, r * 0.4), M["dunkel"].ton(0))
        self.punkte(K, ((5, 8), (9, 16), (4, 24), (10, 32), (60, 8), (55, 16), (60, 25), (54, 33), (20, 6), (44, 6), (18, 18), (46, 18)), gl, 0.9)
        K.form(K.rechteck(-1, 41, 97, 46), M["tau"], kante=1)
        K.mal(K.rechteck(-1, 41, 97, 46) & (((K.X - K.Y) % 5) < 1.4), 0.6)
        K.form(K.poly((28, 40), (36, 40), (35, 47), (32, 49), (29, 47)), wb, kante=2, offen="u")
        # Ruecken: Fluke und Wirbel
        wirbel(K, wb, 80, 1, 6, 5.6, 3.2, 2.8)
        K.form(K.poly((80, 34), (86, 31), (94, 25), (95, 33), (90, 40), (84, 43), (80, 40), (76, 43), (70, 40), (65, 33), (66, 25), (74, 31)), wh, kante=3, rund=1.4, ton=0.1)
        self.punkte(K, ((69, 10), (72, 18), (68, 22), (91, 10), (88, 18), (92, 22), (73, 36), (87, 36), (69, 31), (91, 31)), gl, 1.0)
        for s in (-1, 1):
            K.form(K.linie([(80 + s * 4, 8), (80 + s * 10, 9), (80 + s * 15, 15)], 2.4), wb, kante=1, relief=1.4)
            K.form(K.linie([(80 + s * 4, 17), (80 + s * 9, 18), (80 + s * 13, 23)], 2.2), wb, kante=1, relief=1.4)
        self.Ko.form(self.Ko.alles(), wh, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), wb, kante=2)
        self.Ku.form(self.Ku.alles(), fl)
        aermel(A, wh)
        for y in (20, 24, 28):
            A.gravur(A.bogen(AA, y, 30, 0, 180, 1.0, ry=4), 0.65, 0.16)
        # Schulter: Wirbelknochen mit Barten
        q = A.poly((AA - 18, -2), (AA + 18, -2), (AA + 14, 7), (AA + 7, 12), (AA - 7, 12), (AA - 14, 7))
        A.form(q, wb, kante=3, offen="o", rund=1.8)
        A.form(A.ellipse(AA, 4, 4.4, 4), fl, kante=1, relief=-1)
        A.glut(A.ellipse(AA, 4, 1.8), gl, 2, 0.5)
        for k in range(9):
            x = AA - 12 + 3 * k
            l = 6 + 3 * (1 - abs(k - 4) / 4)
            A.form(A.poly((x - 1.1, 11 - abs(k - 4) * 0.9), (x + 1.1, 11 - abs(k - 4) * 0.9), (x, 12 + l - abs(k - 4) * 0.9)), M["grabeisen"], kante=1, relief=1.3)
        A.wicklung(A.rechteck(-1, 31, 65, 43), M["tau"], 4, 0.25, ton=-0.1)
        A.form(A.poly((AA - 4, 28), (AA + 4, 28), (AA + 3, 42), (AA - 3, 42)), wb, kante=2, rund=1.2)
        A.form(A.rechteck(-1, 42, 65, 49), wh, kante=1, offen="u")
        self.punkte(A, ((20, 22), (28, 26), (46, 22), (56, 27), (36, 28), (4, 25), (13, 23)), gl, 0.9)
        self.Ao.form(self.Ao.alles(), wb, kante=3, rund=1.4)
        self.Au.form(self.Au.alles(), wh)

    def beine(self):
        H, L = self.H, self.L
        wh, wb, fl, gl, mu = M["walhaut"], M["walbein"], M["fleisch"], M["biolicht"], M["muschel"]
        platte_rundum(H, wh, 26, 48, offen="u")
        H.form(H.rechteck(-1, 29, 97, 35), M["tau"], kante=1)
        H.mal(H.rechteck(-1, 29, 97, 35) & (((H.X - H.Y) % 5) < 1.4), 0.6)
        H.form(H.ellipse(32, 32, 4.6), wb, kante=2, rund=1.2)
        H.glut(H.ellipse(32, 32, 1.6), gl, 2)
        hose(L, wh)
        for x in (18, 22, 26, 30):
            L.gravur(L.linie([(x, 0), (x + 0.4, 22)], 1.0), 0.62, 0.16)
        for k in range(3):
            L.form(L.linie([(AA + 10, 3 + 6 * k), (AA + 1, 2 + 6 * k), (AA - 8, 5 + 6 * k)], 2.6), wb, kante=1, relief=1.4)
        L.form(L.poly((AV - 6, 21), (AV + 6, 21), (AV + 7, 26), (AV + 3, 31), (AV - 3, 31), (AV - 7, 26)), wb, kante=2, rund=1.8)
        L.glut(L.ellipse(AV, 26, 1.6), gl, 2)
        L.form(L.poly((AV - 4, 33), (AV + 4, 33), (AV + 3, 48), (AV - 3, 48)), wb, kante=2, rund=1.2, offen="u")
        self.punkte(L, ((4, 24), (10, 32), (3, 40), (36, 10), (44, 20), (38, 32), (44, 42), (52, 8), (60, 18), (54, 28), (60, 38)), gl, 0.9)
        for (x, y, r) in ((50, 44, 2), (54, 41, 1.5), (34, 44, 1.8)):
            L.form(L.ellipse(x, y, r), mu, kante=1, relief=1.3)

    def schuhe(self):
        S = self.S
        wh, wb, fl, gl, mu = M["walhaut"], M["walbein"], M["fleisch"], M["biolicht"], M["muschel"]
        stiefel(S, wh, wb, None, y0=29)
        S.form(S.rechteck(-1, 29, 65, 34), M["tau"], kante=1)
        S.mal(S.rechteck(-1, 29, 65, 34) & (((S.X - S.Y) % 5) < 1.4), 0.6)
        for x in (18, 22, 26, 30):
            S.form(S.poly((x - 1.6, 40), (x + 1.6, 40), (x + 1.2, 46), (x, 48), (x - 1.2, 46)), wb, kante=1, relief=1.3)
        S.form(S.poly((AV - 7, 36), (AV, 33), (AV + 7, 36), (AV + 5, 41), (AV - 5, 41)), wb, kante=2, rund=1.2)
        S.form(S.poly((AA - 2, 36), (AA + 6, 38), (AA + 4, 44), (AA - 6, 42)), wh, kante=2, ton=0.14)
        S.form(S.poly((AH - 4, 47), (AH, 36), (AH + 4, 47)), wb, kante=2, rund=1)
        self.punkte(S, ((4, 38), (12, 44), (36, 38), (44, 42), (52, 39), (60, 44)), gl, 0.9)
        sohle_flaeche(self.Su, wb)

    def zier_brust(self, m):
        wb, gl, wh = M["walbein"], M["biolicht"], M["walhaut"]
        m.kette([(13.6, 14, 8), (15.8, 15.2, 7.2), (17.2, 14.4, 5.4), (17.0, 12.2, 4.2)], [1.6, 1.2, 0.8], wb, sym=True)
        for k in range(4):
            m.strecke((8, 12.8 - 2.9 * k, 10.6), (8, 13.6 - 2.9 * k, 12.4), 1.4, wb)
        m.kasten((7.1, 8.2, 4.8), (8.9, 10.8, 5.3), gl)

    def helm(self, m):
        wh, wb, fl, gl, mu = M["walhaut"], M["walbein"], M["fleisch"], M["biolicht"], M["muschel"]
        f = helmstreifen(self.samen)
        helm_grund(f, wh, kante=3)
        for x0 in (0, 80):
            for k in range(5):
                f.gravur(f.linie([(x0 + 1, 24 + 3.4 * k), (x0 + 20, 26 + 3.4 * k), (x0 + 39, 24 + 3.4 * k)], 1), 0.6, 0.18)
            f.form(f.poly((x0 + 6, 4), (x0 + 34, 4), (x0 + 36, 12), (x0 + 26, 20), (x0 + 14, 20), (x0 + 4, 12)), wb, kante=3, rund=1.4)
            f.form(f.ellipse(x0 + 20, 12, 5, 4), fl, kante=1, relief=-1)
            f.glut(f.ellipse(x0 + 20, 12, 2.2), gl, 3, 0.5)
        wirbel(f, wb, 140, 4, 6, 6, 4, 4)
        self.punkte(f, ((126, 10), (130, 20), (126, 30), (154, 10), (150, 20), (154, 30), (6, 27), (32, 34), (88, 34), (112, 28)), gl, 1.1)
        for (x, y, r) in ((8, 34, 2.6), (12, 38, 2), (110, 35, 2.6), (104, 38, 1.8), (130, 37, 2.4)):
            f.form(f.ellipse(x, y, r), mu, kante=1, relief=1.3)
            f.setz(f.ellipse(x, y, r * 0.4), M["dunkel"].ton(0))
        # Gesicht: Oeffnung mit Barten
        f.form(f.poly((41, 0), (79, 0), (79, 16), (41, 16)), wb, kante=3, rund=1, offen="o")
        auss = f.poly((45, 17), (75, 17), (75, 41), (45, 41))
        f.form(f.dick(auss, 1), fl, kante=1, offen="u")
        f.loch(auss)
        for i in range(9):
            x = 46 + 3.5 * i
            l = 3.5 + 2.5 * abs(i - 4) / 4
            f.form(f.poly((x - 1.2, 16), (x + 1.2, 16), (x, 17 + l)), M["grabeisen"], kante=1, relief=1.3, aussen=True)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), wh, kante=3, rund=1.4)
        o.form(o.poly((20, 2), (30, 30), (20, 38), (10, 30)), wb, kante=2, rund=1)
        o.setz(o.ellipse(20, 22, 2.4, 1.6), M["dunkel"].ton(0))
        m.schale(f, o, M["futter"])
        # Walschaedel: langer Oberkiefer nach vorn, Stirnwulst
        m.kasten((3.4, 11.4, 1.4), (12.6, 14.0, 12.4), wb, kante=3, ohne="")
        m.strecke((8, 12.6, 2.6), (8, 11.6, -5.4), 4.6, wb, b1=2.0)
        m.strecke((8, 12.0, -4.6), (8, 10.6, -8.4), 2.6, wb, b1=1.4)
        m.strecke((10.6, 12.2, 2.4), (9.6, 11.2, -4.6), 1.3, wb, sym=True, ton=0.05)
        # Barten unter dem Kiefer
        for k in range(5):
            z = 1.0 - 1.35 * k
            h = 2.4 - 0.25 * k
            m.kasten((9.4, 10.8 - h - 0.1 * k, z - 0.35), (9.8, 11.2 - 0.12 * k, z + 0.35), M["grabeisen"], sym=True)
        m.kasten((7.2, 13.6, -1.6), (8.8, 14.4, 1.6), fl)
        # Unterkieferbogen: zwei grosse Rippen
        m.kette([(13.2, 5.6, 5.4), (14.4, 3.6, 2.0), (13.2, 2.4, -2.4), (10.4, 2.2, -5.6)], [1.7, 1.5, 1.0], wb, sym=True)
        # Augen
        m.kasten((12.4, 9.0, 2.6), (13.8, 10.8, 4.4), fl, sym=True, rot=(0, 0, 45))
        m.kasten((12.9, 9.4, 2.4), (14.0, 10.4, 3.8), gl, sym=True)
        # Laternenfuehler
        m.kette([(8, 13.8, 5), (8, 17.4, 4.4), (8, 19.8, 1.6), (8, 19.4, -1.8), (8, 17.6, -3.8)], [1.1, 0.9, 0.7, 0.55], wh)
        m.kasten((7.0, 15.8, -5.0), (9.0, 17.8, -3.0), gl, rot=(0, 45, 0))
        m.kasten((7.4, 15.2, -4.6), (8.6, 18.4, -3.4), gl, rot=(0, 0, 0))
        # Rueckenflosse und Rippenkranz
        fi = Flaeche(28, 32, samen=self.samen)
        q = fi.poly((2, 32), (4, 16), (12, 4), (26, 0), (20, 12), (22, 22), (27, 32))
        fi.form(q, wh, kante=2, rund=1)
        for p in ((24, 2), (19, 13), (21, 24)):
            fi.gravur(fi.linie([(8, 30), p], 1) & q)
        self.punkte(fi, ((10, 20), (15, 12), (16, 24)), gl, 1.0)
        m.blatt(fi, (8, 16.8, 10.6), 7, 8, achse="x")
        for (z, h, y) in ((6.8, 4.4, 12.6), (9.4, 5.0, 12.4), (12, 4.2, 12.0)):
            m.kette([(12.4, y, z), (14.6, y + 1.4, z + 0.4), (15.4, y + 1.4 + h * 0.5, z + 0.9), (14.4, y + 1.4 + h, z + 1.2)], [1.1, 0.9, 0.6], wb, sym=True)
        # Seitenflossen
        m.blatt(fi, (15.8, 5.6, 10.2), 6, 6.4, rot=(0, 24, -64), um=(13, 5.6, 9.4), sym=True)
        m.kasten((2.6, 2.2, 11.8), (13.4, 4.6, 14.0), wh, kante=2)


REICHE = {"WERFT": Werft, "PILZ": Pilz, "DORN": Dorn, "KETTE": Kette, "DUENE": Duene, "SPIEGEL": Spiegel, "MASKE": Maske, "WAL": Wal}
SAETZE = {}
