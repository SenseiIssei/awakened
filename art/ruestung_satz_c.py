# -*- coding: utf-8 -*-
"""Saetze: Titanengrab, Goblinhoehle, Spinnenhoehle, Krypta."""
from ruestung_basis import *

SCHAEDEL = [
    "...#######...",
    "..#5677765#..",
    ".#567777766#.",
    "#56777777765#",
    "#56677777655#",
    "#5###667###4#",
    "#4#0##6#0##4#",
    "#4##0#6#0#43#",
    ".#4##5#5##4#.",
    "..#4556554#..",
    "..##5#5#5##..",
    "...#4#4#4#...",
    "....#####....",
]
SCHAEDEL_KLEIN = [
    "..#####..",
    ".#56765#.",
    "#5677765#",
    "#4##6##4#",
    "#3##5##3#",
    ".#44#43#.",
    "..#4#4#..",
    "..#####..",
]
SPINNE = [
    "#.....#.....#",
    ".#...###...#.",
    "..#.#676#.#..",
    ".#.##565##.#.",
    "#.#.#454#.#.#",
    "...##565##...",
    ".##.#676#.##.",
    "#..#67776#..#",
    "..##57775##..",
    ".#.#46664#.#.",
    "#...#454#...#",
    ".....###.....",
]
SKARABAEUS = [
    "#...#...#...#",
    ".#.##6##.#.#.",
    "..##575##....",
    ".#.#676#.#...",
    "#.#56#65#.#..",
    ".#567#765#...",
    "#.56.#.65.#..",
    "..#56#65#....",
    ".#.#5#5#.#...",
    "#...###...#..",
]


class Titanenhaut(Satz):
    akzent = "#5b91f1"

    def brust(self):
        K, A = self.K, self.A
        ti, go, gl, sa = M["titan"], M["gold"], M["lapisglut"], M["sandstein"]
        platte_rundum(K, ti, ton=-0.12)
        # Muskelpanzer aus Stein
        K.sym(K.poly((17, 2), (29, 1), (31.4, 6), (31.4, 17), (25, 21), (17, 17)), KV, ti, kante=3, rund=1.8, ton=0.04)
        for k, y in enumerate((20, 27, 34)):
            K.sym(K.poly((22 + k * 0.8, y), (31.3, y - 1), (31.3, y + 6), (23.5 + k * 0.5, y + 6)), KV, ti, kante=2, rund=1.4, ton=0.0 - 0.03 * k)
        for k, y in enumerate((20, 27, 33)):
            K.sym(K.poly((16, y - 1), (21, y), (22, y + 6), (16, y + 5)), KV, ti, kante=2, ton=-0.06)
        # Steinbloecke an den Seiten
        for x0 in (0, 48):
            for k, y in enumerate((1, 12, 23, 34)):
                K.form(K.rechteck(x0 + 1, y, x0 + 15, y + 10), ti, kante=2, ton=-0.05 + 0.03 * (k % 2))
            K.rune(x0 + 5, 14, x0 // 16 + 1, gl)
            K.rune(x0 + 5, 25, x0 // 16 + 4, gl)
        # Goldadern und Kern
        K.glut(K.linie([(32, 22), (30, 27), (33, 32), (31, 38)], 1.1) | K.linie([(20, 4), (24, 9), (22, 14)], 1.0) |
               K.linie([(44, 5), (41, 11), (43, 17), (39, 21)], 1.0), gl, 2, 0.5)
        K.form(K.poly((32, 4), (38, 11), (32, 19), (26, 11)), go, kante=2, relief=1.3)
        K.form(K.poly((32, 6.5), (36, 11), (32, 16.5), (28, 11)), M["lapis"], kante=1)
        K.rune(29.5, 8, 4, gl)
        K.form(K.rechteck(-1, 40, 97, 47), go, kante=2)
        for x in range(0, 96, 12):
            K.form(K.rechteck(x + 2, 41.5, x + 10, 45.5), M["lapis"], kante=1, schatten=False)
            K.fein(K.rechteck(x + 4, 43, x + 8, 44), go, 6)
        K.form(K.rechteck(26, 38, 38, 48), ti, kante=2, ton=0.1)
        K.rune(29.5, 39.6, 6, gl)
        # Ruecken: Stele mit Runensaeule
        K.form(K.poly((70, 2), (90, 2), (93, 8), (93, 38), (67, 38), (67, 8)), sa, kante=3)
        K.form(K.poly((73, 5), (87, 5), (89, 10), (89, 36), (71, 36), (71, 10)), sa, kante=2, ton=-0.1, relief=-0.6)
        for k in range(3):
            K.rune(77.5, 7 + 10 * k, k * 2 + 1, gl)
        for s in (-1, 1):
            for k in range(3):
                K.rune(80 + s * 7 - 1.5, 10 + 9 * k, k + (3 if s > 0 else 0), gl, klein=True, hof=1, kraft=0.3)
        K.glut(K.linie([(67, 12), (70, 18), (68, 24), (72, 31)], 1.0), gl, 1, 0.4)
        self.Ko.form(self.Ko.alles(), ti, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), go, kante=2)
        self.Ku.form(self.Ku.alles(), ti)
        # Arme: Felsschultern, Steinfaeuste
        A.form(A.alles(), ti, kante=1, offen="ou", ton=-0.12)
        for (x0, y0, x1, y1) in ((14, 14, 30, 25), (31, 13, 47, 25), (48, 14, 63, 25), (15, 25, 31, 33), (33, 25, 47, 33), (49, 25, 63, 33), (0, 22, 13, 32)):
            A.form(A.rechteck(x0, y0, x1, y1), ti, kante=2, ton=-0.04)
        q = A.poly((AA - 22, -2), (AA + 22, -2), (AA + 19, 9), (AA + 10, 13), (AA + 8, 18), (AA - 7, 19), (AA - 11, 13), (AA - 19, 10))
        A.form(q, ti, kante=3, offen="o", rund=1.6, ton=0.06)
        A.gravur(A.linie([(AA - 18, 4), (AA - 10, 6), (AA - 8, 11), (AA - 2, 14)], 1.0) & q)
        A.rune(AA - 2.5, 3, 2, gl)
        A.form(A.rechteck(-1, 31, 65, 35), go, kante=1, relief=1.3)
        for x in range(4, 64, 8):
            A.juwel(x, 33, 1.2, M["lapis"])
        A.form(A.rechteck(-1, 36, 65, 49), ti, kante=2, offen="u", ton=0.05)
        for x in (19, 23, 27):
            A.gravur(A.rechteck(x, 42, x + 1, 49))
        A.glut(A.linie([(4, 36), (7, 40), (6, 44), (9, 47)], 1.0), gl, 2, 0.5)
        self.Ao.form(self.Ao.alles(), ti, kante=3, ton=0.1)
        self.Au.form(self.Au.alles(), ti)

    def beine(self):
        H, L = self.H, self.L
        ti, go, gl = M["titan"], M["gold"], M["lapisglut"]
        platte_rundum(H, ti, 26, 48, offen="u", ton=-0.1)
        H.form(H.rechteck(-1, 29, 97, 36), go, kante=2)
        for x in range(0, 96, 12):
            H.form(H.rechteck(x + 2, 30.5, x + 10, 34.5), M["lapis"], kante=1, schatten=False)
        H.form(H.rechteck(26, 27, 38, 38), ti, kante=2, ton=0.1)
        H.rune(29.5, 29, 6, gl)
        L.form(L.alles(), ti, kante=1, offen="ou", ton=-0.12)
        for (x0, y0, x1, y1) in ((-6, 1, 14, 18), (16, 1, 31, 18), (33, 1, 47, 11), (33, 12, 47, 22), (49, 1, 62, 16), (49, 17, 62, 30),
                                 (-6, 30, 14, 40), (-6, 41, 14, 48), (34, 24, 47, 36), (49, 32, 62, 44)):
            L.form(L.rechteck(x0, y0, x1, y1), ti, kante=3, ton=0.0, rund=1.0)
        L.rune(AA - 2.5, 6, 5, gl)
        L.glut(L.linie([(19, 2), (22, 7), (20, 11), (25, 17)], 1.0), gl, 2, 0.5)
        knie(L, ti, go, 25, 7, "raute")
        L.juwel(AV, 25, 2.2, M["lapis"])
        schienbein(L, ti, None, 34)
        L.rune(AV - 2.5, 37, 7, gl)

    def schuhe(self):
        S = self.S
        ti, go, gl = M["titan"], M["gold"], M["lapisglut"]
        stiefel(S, ti, ti, None, y0=28)
        S.form(S.rechteck(-1, 28, 65, 33), go, kante=1, relief=1.3)
        for x in range(4, 64, 8):
            S.juwel(x, 30.5, 1.2, M["lapis"])
        for (x0, x1) in ((-7, 7), (8, 15), (33, 40), (41, 47), (49, 56), (57, 64)):
            S.form(S.rechteck(x0, 35, x1, 45), ti, kante=2, ton=0.02, rund=1)
        # drei Steinzehen
        for x in (17, 22, 27):
            S.form(S.poly((x - 0.6, 48), (x - 0.6, 40), (x + 1, 38), (x + 3.6, 38), (x + 5, 40), (x + 5, 48)), ti, kante=2, offen="u", rund=1.2, ton=0.1)
        S.rune(AA - 2.5, 36, 3, gl)
        S.glut(S.linie([(50, 34), (53, 38), (51, 42), (55, 46)], 1.0), gl, 2, 0.4)
        sohle_flaeche(self.Su, ti)

    def zier_brust(self, m):
        ti, go, gl = M["titan"], M["gold"], M["lapisglut"]
        m.kasten((12.0, 11.0, 4.2), (16.6, 15.4, 11.8), ti, rot=(0, 0, -16), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((13.2, 14.6, 6), (16.2, 16.6, 10), ti, rot=(8, 10, -16), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((7, 9.6, 4.6), (9, 11.6, 5.4), M["lapis"], rot=(0, 0, 45))
        m.kasten((7.5, 10.1, 4.4), (8.5, 11.1, 5.2), gl, rot=(0, 0, 45))

    def helm(self, m):
        ti, go, gl, sa = M["titan"], M["gold"], M["lapisglut"], M["sandstein"]
        f = helmstreifen(self.samen)
        helm_grund(f, ti)
        for x0 in (0, 80):
            f.form(f.poly((x0 + 2, 2), (x0 + 22, 2), (x0 + 24, 14), (x0 + 2, 16)), ti, kante=3, ton=0.05)
            f.form(f.poly((x0 + 24, 2), (x0 + 38, 2), (x0 + 38, 20), (x0 + 26, 15)), ti, kante=3, ton=-0.02)
            f.form(f.poly((x0 + 2, 18), (x0 + 24, 16), (x0 + 20, 38), (x0 + 2, 38)), ti, kante=3, ton=-0.05)
            f.rune(x0 + 9, 22, x0 // 40 + 1, gl)
            f.glut(f.linie([(x0 + 25, 17), (x0 + 29, 24), (x0 + 27, 30), (x0 + 32, 38)], 1.2), gl, 2, 0.5)
        f.form(f.rechteck(124, 2, 156, 38), ti, kante=3, ton=0.02)
        f.form(f.rechteck(130, 6, 150, 34), sa, kante=2)
        for k in range(2):
            for j in range(2):
                f.rune(133 + 9 * j, 9 + 12 * k, k * 2 + j + 2, gl)
        # Schaedelgesicht
        f.form(f.poly((42, 4), (78, 4), (78, 24), (72, 34), (72, 41), (48, 41), (48, 34), (42, 24)), ti, kante=3, rund=1, ton=0.05)
        for s in (-1, 1):
            f.setz(f.poly((60 + s * 4, 15), (60 + s * 15, 13), (60 + s * 16, 21), (60 + s * 11, 24), (60 + s * 5, 21)), M["dunkel"].ton(1))
        f.setz(f.poly((60, 21), (63, 28), (57, 28)), M["dunkel"].ton(1))
        for k in range(7):
            x = 48 + 3.6 * k
            f.form(f.rechteck(x, 32, x + 2.8, 40), sa, kante=1, offen="u", ton=0.1)
        f.glut(f.linie([(64, 4), (67, 9), (65, 13)], 1.2) | f.linie([(46, 24), (49, 29), (47, 33)], 1.0), gl, 2, 0.5)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ti, kante=3, rund=1)
        o.glut(o.risse(o.alles(), 1, 15, 0.7), gl, 1, 0.3)
        m.schale(f, o, M["futter"])
        # Augen
        m.kasten((9.5, 7.8, 2.9), (11.2, 8.8, 3.15), gl, sym=True)
        # schwere Braue, Jochbeine, Kiefer
        m.kasten((2.2, 9.4, 1.6), (7.8, 11.6, 3.6), ti, rot=(0, 0, -9), um=(8, 10, 2.6), sym=True, kante=2)
        m.kasten((11.4, 5.6, 2.1), (13.6, 8.2, 5), ti, sym=True, kante=2)
        m.kasten((7.0, 6.0, 2.2), (9.0, 9.8, 3.2), ti, kante=1)
        m.kasten((4.4, 2.2, 2.0), (11.6, 3.6, 4.0), ti, kante=2)
        m.kasten((12.0, 2.2, 3.2), (14.0, 6.0, 8), ti, sym=True, kante=2)
        # gebrochene Krone aus Gold mit Lapis
        def reif(g, r):
            g.form(g.alles(), go, kante=1, relief=1.3)
            if g.w > 30:
                for x in range(5, g.w - 4, 8):
                    g.form(g.rechteck(x, 2, x + 5, g.h - 2), M["lapis"], kante=1, schatten=False)
        m.kasten((2.3, 11.4, 2.3), (13.7, 13.4, 13.7), reif, ohne="up down")
        m.kasten((2.3, 13.0, 2.3), (13.7, 13.4, 13.7), go, nur=("up",))
        m.kasten((6.2, 11.0, 1.4), (9.8, 15.4, 2.6), go, kante=1)
        m.kasten((6.9, 12.0, 1.1), (9.1, 14.2, 1.7), M["lapis"], rot=(0, 0, 45))
        m.kasten((7.4, 12.5, 0.9), (8.6, 13.7, 1.4), gl, rot=(0, 0, 45))
        # Felszacken (wie ein Gebirge)
        for (x, z, h, b, nx, nz) in ((3.8, 5, 4.2, 2.4, -0.15, 0), (12.2, 5, 4.2, 2.4, 0.15, 0), (3.9, 9, 5.6, 2.8, -0.2, 0.05), (12.1, 9, 5.6, 2.8, 0.2, 0.05),
                                     (5.6, 12.4, 4.4, 2.6, -0.05, 0.15), (10.4, 12.4, 4.4, 2.6, 0.05, 0.15), (8, 8.6, 3.6, 4.2, 0.02, 0.0)):
            m.strecke((x, 12.6, z), (x + nx * h, 12.6 + h * 0.75, z + nz * h), b, ti, dreh=20, kante=2)
            m.strecke((x + nx * h * 0.7, 12.6 + h * 0.6, z + nz * h * 0.7), (x + nx * h, 12.6 + h * 1.1, z + nz * h), b * 0.6, ti, dreh=-10, ton=0.06)
        # Hauer / Steinhoerner zur Seite
        m.kette([(13.2, 9, 7), (15.6, 9.6, 6.6), (17.4, 12, 6), (17.6, 15, 5.4)], [2.6, 2.2, 1.5], ti, sym=True, spitze=sa)
        m.kasten((14.2, 8.2, 5.5), (15.2, 11.0, 8.1), go, rot=(0, 0, 14), sym=True)


class Duenenruf(Satz):
    akzent = "#ffd45a"

    def brust(self):
        K, A = self.K, self.A
        st, li, go, la, gl = M["sandtuch"], M["leinen"], M["gold"], M["lapis"], M["sonnenglut"]
        platte_rundum(K, li, offen="ou")
        K.wicklung(K.rechteck(-1, 22, 97, 42), li, 5, 0.18)
        # Tuch von der Schulter
        K.form(K.poly((16, -1), (28, -1), (46, 30), (48, 38), (48, 48), (40, 48), (30, 30), (16, 12)), st, kante=2, offen="ou")
        for k in range(3):
            K.gravur(K.linie([(17 + 3 * k, 4), (30 + 3 * k, 24), (40 + 2 * k, 46)], 0.9), 0.7)
        # Schmuckkragen
        for k, (r, m_) in enumerate(((15, la), (12.5, go), (10, la), (7.6, go), (5.4, M["koralle"]))):
            K.form(K.ellipse(32, -1, r, r * 0.95) & (K.Y > 0), m_, kante=1, relief=1.2, offen="o")
        for i in range(9):
            w = math.radians(20 + 17.5 * i)
            K.fein(K.ellipse(32 + 13.6 * math.cos(w), -1 + 13 * math.sin(w), 0.9), go, 7)
        # Skarabaeus
        K.form(K.ellipse(32, 16, 6, 6.4), go, kante=1)
        K.stempel(26, 11, SKARABAEUS, {"#": (la, 0), "5": (la, 3), "6": (la, 5), "7": (la, 7)})
        K.glut(K.ellipse(32.2, 12.5, 1.2), gl, 2)
        for s in (-1, 1):
            for k in range(3):
                K.form(K.poly((32 + s * 5, 14 + 2.4 * k), (32 + s * (12 - k), 11 + 2.6 * k), (32 + s * (12 - k), 13.6 + 2.6 * k), (32 + s * 5, 16 + 2.2 * k)), go if k != 1 else la, kante=1, relief=1.3)
        # Schaerpe
        K.form(K.rechteck(-1, 38, 97, 44), M["frosttuch"].als("stoff"), kante=1)
        K.zier(K.rechteck(-1, 37, 97, 39), go); K.zier(K.rechteck(-1, 43, 97, 45), go)
        K.form(K.ellipse(32, 41, 4.6), go, kante=2, relief=1.3)
        K.juwel(32, 41, 2.4, la)
        # Ruecken: Umhang mit Sonne ueber Duenen
        u = umhang(K, st, go, falten=0)
        K.glut(K.ellipse(80, 17, 6), gl, 3, 0.5)
        for i in range(12):
            w = math.radians(30 * i)
            K.form(K.linie([(80 + 8 * math.cos(w), 17 + 8 * math.sin(w)), (80 + (12 if i % 2 else 10) * math.cos(w), 17 + (12 if i % 2 else 10) * math.sin(w))], 1.4) & u, go, kante=1, schatten=False)
        for k in range(4):
            y = 30 + 4.5 * k
            pts = [(66, 48)]
            for i in range(15):
                x = 66 + 2 * i
                pts.append((x, y + 2.4 * math.sin(i * 0.7 + k * 1.9)))
            pts.append((94, 48))
            K.form(K.poly(pts) & u, st, kante=1, ton=-0.14 + 0.10 * (k % 2) + 0.04 * k, schatten=False, offen="u")
        K.zier(K.rechteck(65, 45, 95, 48), go)
        self.Ko.form(self.Ko.alles(), st, kante=2, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 14, 3, 9), la, kante=1)
        self.Ko.form(self.Ko.ring(16, 8, 11, 3, 7), go, kante=1)
        self.Ku.form(self.Ku.alles(), li)
        # Arme
        aermel(A, li)
        A.wicklung(A.rechteck(-1, 24, 65, 48), li, 5, 0.2)
        q = bogenband(A, AA, 21, -2, 15, 7)
        A.form(q, st, kante=2, offen="o", rund=0.6)
        for dx in (-9, -3, 4, 10):
            l = A.linie([(AA + dx * 0.6, -1), (AA + dx, 20)], 1.1) & q
            A.mal(l, 0.74); A.mal(A.schieb(l, 1, 0) & q, 1.12)
        A.zier(q & ~A.schieb(q, 0, -2) & (A.Y > 8), go)
        A.form(A.poly((AA, 1), (AA + 5, 6), (AA, 11), (AA - 5, 6)), go, kante=1, relief=1.3)
        A.juwel(AA, 6, 2, la)
        for y in (29, 40):
            A.form(A.rechteck(-1, y, 65, y + 4), go, kante=1, relief=1.4)
            A.fein(A.rechteck(-1, y + 1.5, 65, y + 2.5) & ((A.X % 4) < 2), la, 4)
        A.form(A.rechteck(-1, 45, 65, 49), M["leder"], kante=1, offen="u")
        self.Ao.form(self.Ao.alles(), st, kante=2, ton=0.08)
        self.Au.form(self.Au.alles(), M["leder"])

    def beine(self):
        H, L = self.H, self.L
        st, li, go, la = M["sandtuch"], M["leinen"], M["gold"], M["lapis"]
        platte_rundum(H, li, 26, 48, offen="u")
        H.form(H.rechteck(-1, 28, 97, 34), M["frosttuch"].als("stoff"), kante=1)
        H.zier(H.rechteck(-1, 33, 97, 35), go)
        H.form(H.poly((27, 34), (37, 34), (38, 48), (26, 48)), la, kante=1, offen="u")
        H.form(H.ellipse(32, 31, 4), go, kante=1)
        H.juwel(32, 31, 2, M["koralle"])
        hose(L, li)
        L.wicklung(L.rechteck(-1, 26, 65, 48), li, 5, 0.2, ton=-0.04)
        # Pluderhose mit Tuchbahn
        q = L.poly((-1, -1), (65, -1), (65, 24), (48, 28), (AV, 30), (AA, 26), (-1, 24))
        L.form(q, st, kante=3, offen="o", rund=0.8)
        for x in (4, 12, 20, 29, 38, 46, 54, 61):
            l = L.linie([(x, 2), (x + 1.5, 26)], 1.1) & q
            L.mal(l, 0.72); L.mal(L.schieb(l, 1, 0) & q, 1.13)
        L.form(L.poly((AV + 1, -1), (AV + 9, -1), (AV + 8, 22), (AV + 1, 24)), la, kante=1, offen="o")
        for y in (4, 10, 16):
            L.fein(L.rechteck(AV + 2, y, AV + 8, y + 2), go, 5)
        L.form(L.rechteck(-1, 26, 65, 30), go, kante=1, relief=1.3)
        for y in (36, 42):
            L.form(L.rechteck(-1, y, 65, y + 2), go, kante=1)

    def schuhe(self):
        S = self.S
        st, li, go, la = M["sandtuch"], M["leinen"], M["gold"], M["lapis"]
        S.wicklung(S.rechteck(-1, 30, 65, 48), li, 4, 0.3)
        S.form(S.rechteck(-1, 29, 65, 33), go, kante=1, relief=1.4)
        S.juwel(AV, 31, 1.8, la, go)
        # Sandale
        S.form(S.rechteck(-1, 45, 65, 49), M["leder"], kante=1, offen="u")
        S.form(S.linie([(16, 46), (24, 39), (32, 46)], 2.4), M["leder"], kante=1)
        S.form(S.linie([(0, 37), (16, 41), (32, 37), (48, 41), (64, 37)], 2.4), M["leder"], kante=1)
        S.form(S.ellipse(AV, 40, 2.6), go, kante=1)
        S.juwel(AV, 40, 1.4, la)
        S.form(S.poly((AV - 8, 48), (AV - 7, 44.5), (AV + 7, 44.5), (AV + 8, 48)), go, kante=1, offen="u")
        sohle_flaeche(self.Su, M["leder"])

    def zier_brust(self, m):
        m.kasten((6.6, 9.2, 4.7), (9.4, 11.4, 5.4), M["gold"])
        m.kasten((7.1, 9.5, 4.4), (8.9, 11.1, 5.0), M["lapis"], rot=(0, 0, 45))

    def helm(self, m):
        st, li, go, la, gl = M["sandtuch"], M["leinen"], M["gold"], M["lapis"], M["sonnenglut"]
        f = helmstreifen(self.samen)
        # gestreiftes Kopftuch
        helm_grund(f, st)
        for k in range(0, 41, 8):
            f.form(f.rechteck(-1, k, 161, k + 4), la, kante=1, umriss=False, schatten=False, stil="stoff")
            f.mal(f.rechteck(-1, k + 3.4, 161, k + 4), 0.7)
        f.form(f.rechteck(41, -1, 79, 41), st, kante=1, offen="ou", ton=-0.1)
        # Augenschlitz, Schleier
        f.form(f.poly((43, 25), (77, 25), (76, 41), (44, 41)), li, kante=2, offen="u")
        for x in (48, 54, 60, 66, 72):
            l = f.linie([(60 + (x - 60) * 0.7, 28), (x, 41)], 1.0)
            f.mal(l, 0.76); f.mal(f.schieb(l, 1, 0), 1.08)
        f.zier(f.linie([(43, 27), (60, 28.5), (77, 27)], 2.0), go)
        for i in range(7):
            x = 46 + i * 4.7
            f.form(f.ellipse(x, 30.5 + 1.5 * (1 - abs(i - 3) / 3), 1.4), go, kante=1, schatten=False)
        f.loch(f.poly((45, 16), (75, 16), (75, 25.5), (60, 27.5), (45, 25.5)))
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), st, kante=3, rund=1)
        for k in range(0, 41, 8):
            o.form(o.rechteck(-1, k, 41, k + 4), la, kante=1, umriss=False, schatten=False, stil="stoff")
        m.schale(f, o, M["futter"])
        def tuch(g, r):
            g.form(g.alles(), st, kante=1)
            for k in range(2, g.h, 8):
                g.form(g.rechteck(0, k, g.w, k + 4), la, kante=1, umriss=False, schatten=False, stil="stoff")
        # Tuchfluegel an den Seiten
        m.kasten((12.8, 1.6, 4.6), (14.6, 11.6, 11.6), tuch, rot=(0, 0, 7), um=(13, 11, 8), sym=True)
        m.kasten((12.4, 11.0, 4.2), (14.0, 13.2, 12), tuch, rot=(0, 0, 24), um=(13, 12, 8), sym=True)
        m.kasten((3.6, 13, 3.6), (12.4, 14.0, 12.6), tuch)
        m.kasten((4.8, 13.8, 5), (11.2, 14.8, 12), tuch)
        m.kasten((4, 4, 13), (12, 12.6, 14.2), tuch)
        m.kasten((5.8, -0.6, 13.2), (10.2, 4.4, 14.4), tuch)
        m.kasten((5.4, 3.6, 13.1), (10.6, 4.6, 14.7), go)
        # Goldreif mit Sonnenscheibe
        m.kasten((2.5, 10.0, 2.5), (13.5, 11.6, 13.5), go, ohne="up down", kante=1)
        m.kasten((6.2, 11.0, 1.3), (9.8, 14.6, 2.5), go, rot=(0, 0, 45), kante=1)
        m.kasten((6.4, 11.2, 1.1), (9.6, 14.4, 2.3), go, kante=1)
        m.kasten((7.0, 11.8, 0.8), (9.0, 13.8, 1.4), gl)
        # Hoerner der Sonnenbarke
        m.kette([(9.8, 11.2, 1.9), (12.0, 12.4, 1.9), (12.6, 15.0, 1.9), (11.4, 17.2, 1.9)], [0.9, 0.8, 0.6], go, sym=True)
        m.kasten((7.3, 15.6, 1.3), (8.7, 17.0, 2.1), gl, rot=(0, 0, 45))
        m.kasten((7.7, 14.6, 1.5), (8.3, 16, 2.0), go)
        # Gehaenge
        for s in (0,):
            m.kasten((12.2, 7.2, 2.2), (13.2, 9.8, 3.0), go, sym=True)
            m.kasten((12.3, 5.6, 2.1), (13.1, 6.8, 2.9), la, rot=(0, 0, 45), sym=True)
            m.kasten((12.45, 4.4, 2.2), (12.95, 5.4, 2.8), go, sym=True)


class Rottenkoenig(Satz):
    akzent = "#9cf03a"

    @staticmethod
    def flicken(f, x0, y0, x1, y1, m, naht):
        f.form(f.poly((x0, y0 + 1), (x1 - 1, y0), (x1, y1 - 1), (x0 + 1, y1)), m, kante=1)
        f.naht([(x0 + 1, y0 + 1.5), (x1 - 1, y0 + 1)], naht, 6, 2)
        f.naht([(x0 + 1, y1 - 1), (x1 - 1, y1 - 2)], naht, 6, 2)

    @staticmethod
    def zahnkette(f, cx, y, b, tief, m, n=7, gross=4):
        pts = [(cx - b + 2 * b * i / 12, y + tief * (1 - (-1 + i / 6) ** 2)) for i in range(13)]
        f.form(f.linie(pts, 1.4), M["dunkelleder"], kante=1)
        for i in range(n):
            t = -1 + 2 * (i + 0.5) / n
            x, yy = cx + b * t, y + tief * (1 - t * t)
            h = gross + (1 if i % 2 else 0)
            f.form(f.poly((x - 1.5, yy), (x + 1.5, yy), (x + 0.2, yy + h)), m, kante=1, relief=1.3)

    def brust(self):
        K, A = self.K, self.A
        gl_, sc, za, ro, le, wo = M["goblinleder"], M["schrott"], M["zahn"], M["rost"], M["dunkelleder"], M["wolltuch"]
        g = M["goblinglut"]
        platte_rundum(K, gl_)
        self.flicken(K, 2, 6, 13, 18, le, za)
        self.flicken(K, 50, 22, 62, 34, wo, za)
        self.flicken(K, 35, 26, 45, 36, M["leder"], za)
        # Schrottplatten
        K.form(K.poly((17, 2), (29, 4), (30, 19), (26, 22), (16, 18)), sc, kante=2)
        K.form(K.poly((35, 1), (46, 3), (47, 15), (36, 17)), ro, kante=2)
        for (x, y) in ((18, 4), (26, 6), (18, 14), (26, 16), (37, 3), (43, 5), (38, 12), (44, 12)):
            K.niete(x, y, M["eisen"])
        K.gravur(K.linie([(19, 9), (24, 12), (22, 16)], 1.0))
        K.mal(K.poly((40, 6), (44, 9), (41, 11)), 0.6)
        # Riemen quer mit Zahnkette
        riemen(K, [(48, -1), (30, 22), (16, 34)], le, 5, M["bronze"], (33, 18))
        self.zahnkette(K, 32, 1, 11, 7, za, 7, 4)
        # Topfdeckel als Bauchschild
        K.form(K.ellipse(30, 31, 8.4), M["kupfer"], kante=2, relief=1.2)
        K.form(K.ring(30, 31, 6, 1.2), M["kupfer"], kante=1, ton=-0.15)
        K.form(K.ellipse(30, 31, 2.2), sc, kante=1)
        K.glut(K.ellipse(30, 31, 1), g, 2)
        guertel(K, le, None, 41, 46)
        K.form(K.ellipse(32, 43.5, 4), M["bronze"], kante=1, relief=1.4)
        K.stempel(28, 40, SCHAEDEL_KLEIN, za)
        # Ruecken: Banner mit gemaltem Grinsegesicht
        q = K.poly((67, 4), (93, 3), (94, 34), (90, 40), (87, 35), (83, 41), (79, 35), (75, 40), (72, 35), (68, 39))
        K.form(q, M["wolltuch"], kante=2)
        K.form(K.linie([(66, 4), (94, 3)], 3), M["filz"], kante=1)
        farbe = M["goblinglut"]
        for s in (-1, 1):
            K.setz(K.poly((80 + s * 3, 13), (80 + s * 10, 10), (80 + s * 9, 16), (80 + s * 5, 17)), farbe.ton(3))
            K.setz(K.ellipse(80 + s * 6, 14, 1), farbe.ton(6))
        K.setz(K.poly((70, 20), (80, 23), (90, 20), (87, 28), (80, 31), (73, 28)), farbe.ton(2))
        for x in (73, 77, 81, 85):
            K.setz(K.poly((x, 21.5), (x + 3.4, 21.8), (x + 1.8, 26)), za.ton(6))
        K.setz(K.linie([(76, 28), (76, 34)], 1) | K.linie([(85, 28), (85, 33)], 1), farbe.ton(2))
        self.Ko.form(self.Ko.alles(), gl_, kante=2, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 9), M["zottel"], kante=2)
        self.Ku.form(self.Ku.alles(), le)
        # Arme, rechts und links gleich: Reifenschulter
        aermel(A, gl_)
        self.flicken(A, 18, 18, 29, 28, wo, za)
        q = bogenband(A, AA, 20, -2, 11, 5)
        A.form(q, sc, kante=2, offen="o")
        for k in range(5):
            x = AA - 12 + 6 * k
            A.form(A.poly((x - 2, 7 + 3 * (1 - abs(k - 2) / 2)), (x + 2, 7 + 3 * (1 - abs(k - 2) / 2)), (x, 15 + 3 * (1 - abs(k - 2) / 2))), za, kante=1, relief=1.3)
        for x in (AA - 13, AA - 5, AA + 4, AA + 12):
            A.niete(x, 3, M["eisen"])
        A.form(A.poly((AA - 4, -1), (AA + 4, -1), (AA, 6)), ro, kante=1, offen="o")
        A.wicklung(A.rechteck(-1, 30, 65, 44), M["leinen"], 4, 0.3, ton=-0.2)
        riemen(A, [(-2, 33), (66, 33)], le, 3)
        A.form(A.rechteck(-1, 43, 65, 49), le, kante=1, offen="u")
        A.glut(A.ellipse(AA, 38, 1.6), g, 2)
        self.Ao.form(self.Ao.alles(), sc, kante=2, ton=0.05)
        self.Ao.niete(4, 5, M["eisen"]); self.Ao.niete(10, 9, M["eisen"])
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        gl_, sc, za, ro, le, wo = M["goblinleder"], M["schrott"], M["zahn"], M["rost"], M["dunkelleder"], M["wolltuch"]
        platte_rundum(H, gl_, 26, 48, offen="u")
        guertel(H, le, None, 29, 35)
        H.stempel(28, 28, SCHAEDEL_KLEIN, za)
        for (x, h) in ((18, 11), (23, 9), (41, 10), (46, 12), (4, 9), (54, 10), (70, 10), (88, 9)):
            H.form(H.poly((x - 2.4, 35), (x + 2.4, 35), (x + 1.6, 35 + h), (x - 1, 34 + h)), wo, kante=1)
        hose(L, gl_)
        self.flicken(L, 17, 4, 28, 16, M["leder"], za)
        self.flicken(L, 50, 24, 61, 36, wo, za)
        self.flicken(L, 2, 22, 12, 33, le, za)
        L.form(L.poly((-4, -1), (14, -1), (12, 13), (4, 16), (-4, 12)), sc, kante=2, offen="o")
        L.niete(0, 3, M["eisen"]); L.niete(9, 3, M["eisen"])
        # Knieschutz aus Blech
        L.form(L.ellipse(AV, 25, 7, 6), ro, kante=2, rund=1)
        L.form(L.poly((AV - 2, 23), (AV + 2, 23), (AV, 29)), za, kante=1)
        L.naht([(AV - 7, 30), (AV - 2, 32), (AV + 7, 30)], za, 5, 2)

    def schuhe(self):
        S = self.S
        gl_, sc, za, ro, le = M["goblinleder"], M["schrott"], M["zahn"], M["rost"], M["dunkelleder"]
        stiefel(S, le, le, None, y0=31)
        S.form(S.rechteck(-1, 30, 65, 35), M["zottel"], kante=1)
        S.wicklung(S.rechteck(-1, 36, 65, 41), M["leinen"], 3, 0.3, ton=-0.2)
        S.form(S.poly((AV - 8, 48), (AV - 8, 42), (AV + 8, 42), (AV + 8, 48)), sc, kante=2, offen="u")
        for x in (18, 22, 26, 30):
            S.form(S.poly((x - 1.8, 42), (x + 1.8, 42), (x, 47)), za, kante=1, relief=1.3)
        S.niete(AA - 1, 38, M["eisen"], True)
        S.glut(S.ellipse(AA, 44, 1.2), M["goblinglut"], 2)
        sohle_flaeche(self.Su, le)

    def zier_brust(self, m):
        za, sc = M["zahn"], M["schrott"]
        for (x, z, h) in ((13.2, 6.4, 2.6), (14.2, 8, 3.4), (13.4, 9.6, 2.4)):
            m.strecke((x, 13.6, z), (x + 1.0, 13.8 + h, z), 1.1, za, sym=False)
        m.kasten((0.6, 12.4, 5.2), (3.8, 15.2, 10.8), M["rost"], rot=(0, 0, 24), kante=1)
        m.kasten((6.2, 5.6, 4.6), (9.4, 8.8, 5.5), M["kupfer"], rot=(0, 0, 45))

    def helm(self, m):
        gl_, sc, za, ro, le, g = M["goblinleder"], M["schrott"], M["zahn"], M["rost"], M["dunkelleder"], M["goblinglut"]
        f = helmstreifen(self.samen)
        helm_grund(f, gl_)
        self.flicken(f, 4, 4, 18, 17, M["leder"], za)
        self.flicken(f, 20, 14, 36, 30, M["wolltuch"], za)
        self.flicken(f, 100, 3, 116, 16, le, za)
        self.flicken(f, 124, 10, 142, 27, M["wolltuch"], za)
        self.flicken(f, 144, 4, 156, 15, M["leder"], za)
        for x in (40, 80, 120, 160):
            f.naht([(x, 1), (x, 40)], za, 6, 4)
        # Gesicht offen, Krempe mit Zaehnen
        f.form(f.rechteck(-1, 30, 45, 41) | f.rechteck(75, 30, 161, 41), M["zottel"], kante=2, offen="u")
        auss = f.poly((46, 16), (74, 16), (75, 41), (45, 41))
        f.form(f.dick(auss, 2), le, kante=1)
        f.loch(auss)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), gl_, kante=3, rund=1)
        self.flicken(o, 8, 8, 24, 22, M["leder"], za)
        o.naht([(20, 0), (20, 40)], za, 6, 4)
        m.schale(f, o, M["futter"])
        # Blechrand mit Zaehnen
        m.kasten((2.2, 9.4, 2.0), (13.8, 11.4, 3.6), sc, kante=1, rot=(0, 0, 2))
        for x, h in ((3.4, 1.8), (5, 1.3), (6.6, 1.6), (9.2, 1.5), (10.9, 1.2), (12.4, 2.0)):
            m.kasten((x - 0.55, 9.6 - h, 2.0), (x + 0.55, 9.6, 2.7), za)
        for x in (3.2, 12.2):
            m.kasten((x, 10.0, 1.8), (x + 0.7, 10.7, 2.2), M["bronze"])
        # Goblinohren
        oh = Flaeche(36, 24, samen=8)
        q = oh.poly((0, 8), (6, 4), (18, 5), (35, 0), (26, 10), (18, 17), (8, 22), (0, 20))
        oh.form(q, gl_, kante=2, aussen=False, ton=0.1, stil="glatt")
        oh.form(oh.poly((2, 11), (10, 8), (24, 6), (16, 13), (8, 18), (2, 18)), M["koralle"], kante=1, ton=-0.25, stil="glatt")
        oh.form(oh.ring(22, 12, 3, 1.2), M["gold"], kante=1, aussen=True)
        m.blatt(oh, (16.2, 8.6, 8.6), 7.5, 5, rot=(0, -24, 10), um=(13, 8.4, 8.2), sym=True)
        m.kasten((12.8, 6.4, 7.2), (14.2, 10.4, 9.4), gl_, sym=True)
        # schiefe Krone aus Blech und Gabeln
        a = len(m.el)
        m.kasten((4.2, 12.6, 4.2), (11.8, 14.6, 11.8), ro, ohne="down", kante=1, rot=(4, 0, -6), um=(8, 13, 8))
        for (x, z, h, w) in ((4.6, 4.4, 3.0, 5), (7.2, 4.2, 4.6, -2), (10.2, 4.4, 3.4, -6), (11.6, 7.4, 4.0, -8), (4.4, 8.2, 3.6, 6), (5.4, 11.6, 3.2, 3), (9.6, 11.6, 4.2, -4)):
            m.kasten((x - 0.8, 13.6, z - 0.4), (x + 0.8, 13.6 + h * 0.6, z + 0.4), sc, rot=(4, 0, w - 6), um=(x, 13, z))
            m.kasten((x - 0.4, 13.6 + h * 0.5, z - 0.35), (x + 0.4, 13.6 + h, z + 0.35), sc, rot=(4, 0, w - 6), um=(x, 13, z), ton=0.08)
        m.kasten((7.2, 12.4, 3.4), (8.8, 14.0, 4.4), g, rot=(0, 0, 45))
        # Feder und Loeffel
        fe = Flaeche(12, 40, samen=3)
        q = fe.poly((5, 40), (4, 30), (1, 20), (2, 8), (7, 0), (10, 8), (10, 20), (8, 30), (7, 40))
        fe.form(q, M["rotseide"].als("fell"), kante=1, aussen=False)
        fe.fein(fe.linie([(6, 38), (6.5, 4)], 1), za, 6)
        for y in (14, 22, 28):
            fe.loch(fe.poly((0, y), (4, y + 1.5), (0, y + 3)))
        m.blatt(fe, (12.6, 18.2, 10.6), 3, 10, rot=(-16, 30, -18), um=(12, 13.4, 10.6))
        m.kasten((3.2, 12.6, 9.6), (4.0, 18.2, 10.4), M["zinn"], rot=(-10, 0, 16), um=(3.6, 13, 10))
        m.kasten((2.8, 17.8, 9.3), (4.4, 20.0, 10.7), M["zinn"], rot=(-10, 0, 16), um=(3.6, 13, 10))


class Kesselkrone(Satz):
    """Krone aus Kesselblech: Einzelstueck."""
    akzent = "#9cf03a"

    def helm(self, m):
        sc, ro, ku, za, g, go, le = M["schrott"], M["rost"], M["kupfer"], M["zahn"], M["goblinglut"], M["gold"], M["dunkelleder"]
        f = helmstreifen(self.samen)
        # Lederband unten, oben offen: nur Stirn und Nacken
        f.form(f.rechteck(-1, -1, 161, 22), ku, kante=2, offen="o")
        for x in range(0, 160, 20):
            f.form(f.rechteck(x + 1, 1, x + 19, 19), ku if (x // 20) % 3 else ro, kante=2, ton=0.05 - 0.06 * ((x // 20) % 2))
            f.niete(x + 3, 3, sc); f.niete(x + 14, 3, sc); f.niete(x + 3, 14, sc); f.niete(x + 14, 14, sc)
        for (x, y) in ((28, 10), (72, 8), (110, 11), (146, 9)):
            f.form(f.ellipse(x, y, 4, 3), ku, kante=2, relief=-1.0, ton=-0.12, umriss=False, schatten=False)
        f.form(f.poly((90, 4), (104, 5), (103, 15), (91, 14)), sc, kante=1)
        f.naht([(92, 6), (102, 6)], za, 5, 2)
        f.form(f.rechteck(-1, 18, 161, 24), le, kante=1)
        f.naht([(0, 21), (160, 21)], za, 6, 3)
        f.form(f.rechteck(2, 24, 38, 38) & (np.abs(f.X - 22) < 9), le, kante=1)
        f.form(f.rechteck(82, 24, 118, 38) & (np.abs(f.X - 98) < 9), le, kante=1)
        f.form(f.rechteck(122, 24, 158, 34), M["zottel"], kante=2)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), le, kante=3)
        o.naht([(0, 20), (40, 20)], za, 5); o.naht([(20, 0), (20, 40)], za, 5)
        m.schale(f, o, M["futter"])
        # gezackter Blechkranz: ungleich geschnittene Zacken, nach aussen gebogen
        r = zufall(self.samen, "zacken")
        rand = []
        for i in range(4):
            rand += [(3.9 + 2.75 * i, 2.7, 0), (13.3, 3.9 + 2.75 * i, 1), (12.1 - 2.75 * i, 13.3, 2), (2.7, 12.1 - 2.75 * i, 3)]
        for k, (x, z, s) in enumerate(rand):
            h = 3.0 + 3.0 * r.random() + (1.4 if s == 0 and abs(x - 8) < 3 else 0)
            w = [(-9, 0, 0), (0, 0, -9), (9, 0, 0), (0, 0, 9)][s]
            kipp = r.uniform(-5, 5)
            w = (w[0], w[1], w[2] + (kipp if s in (0, 2) else 0))
            ma = [ku, ro, sc, ku][int(r.integers(4))]
            b = 1.25
            for (t, hh0, hh1) in ((1.0, 0, 0.55), (0.62, 0.5, 0.82), (0.3, 0.78, 1.0)):
                y0, y1 = 12.4 + h * hh0, 12.4 + h * hh1
                if s in (0, 2):
                    m.kasten((x - b * t, y0, z - 0.3), (x + b * t, y1, z + 0.3), ma, rot=w, um=(x, 12.4, z), ton=0.1 * hh0)
                else:
                    m.kasten((x - 0.3, y0, z - b * t), (x + 0.3, y1, z + b * t), ma, rot=w, um=(x, 12.4, z), ton=0.1 * hh0)
        # Reifen und Kesselnieten
        m.kasten((2.3, 11.2, 2.3), (13.7, 12.6, 13.7), sc, ohne="up down", kante=1)
        m.kasten((2.4, 8.2, 2.4), (13.6, 9.0, 13.6), sc, ohne="up down")
        for x in (4, 6.6, 9.4, 12):
            m.kasten((x - 0.4, 11.5, 1.9), (x + 0.4, 12.3, 2.4), go)
        # Ventilrad als Stirnjuwel
        m.zahnrad((8, 10.6, 1.9), 2.2, 0.6, ro, 8, "z", nabe=g)
        # Manometer rechts, Ventilrohr links
        m.kasten((13.4, 8.4, 5.4), (14.6, 11.6, 8.6), go, rot=(45, 0, 0), kante=1)
        m.kasten((14.4, 9.0, 6.0), (14.9, 11.0, 8.0), M["pergament"], rot=(45, 0, 0))
        m.kasten((14.7, 9.85, 6.8), (15.1, 10.9, 7.15), M["blutstoff"], rot=(35, 0, 0), um=(14.9, 10, 7))
        m.kette([(2.6, 10, 8), (0.8, 10, 8), (0.8, 14, 8), (0.8, 15.6, 8.6)], [1.4, 1.4, 1.6], ku)
        m.kasten((-0.3, 15.2, 7.3), (1.9, 16.2, 9.5), sc)
        m.kasten((0.2, 16.0, 7.8), (1.4, 16.8, 9.0), g)
        # Zaehne am Schlaefenband
        for (y, z) in ((6.6, 5.2), (5.8, 6.2)):
            m.strecke((13.2, y, z), (13.9, y - 1.6, z - 0.2), 0.7, za, sym=True)


class Netzweber(Satz):
    akzent = "#b6ff4a"

    def brust(self):
        K, A = self.K, self.A
        ch, se, gi, tu = M["spinnchitin"], M["seide"], M["gift"], M["spinntuch"]
        platte_rundum(K, tu, offen="ou")
        # Chitinbrust mit Beinpaaren, die sich nach vorn legen
        for k in range(4):
            y = 4 + 7.5 * k
            q = K.poly((14, y + 4), (20, y), (27 + 0.6 * k, y + 3), (30, y + 9), (28, y + 9), (25.5, y + 5), (20, y + 3.4), (14, y + 8))
            K.sym(q, KV, ch, kante=1, relief=1.3, ton=0.05)
        K.form(K.poly((32, 1), (38, 8), (38.5, 20), (35, 31), (32, 36), (29, 31), (25.5, 20), (26, 8)), ch, kante=3, rund=1.8)
        # Zeichnung: gespanntes Netz und Stundenglas
        K.form(K.poly((28.6, 10), (35.4, 10), (32.8, 16), (35.4, 22), (28.6, 22), (31.2, 16)), M["gift"], kante=1, schatten=False)
        K.glut(K.poly((28.6, 10), (35.4, 10), (32.8, 16), (35.4, 22), (28.6, 22), (31.2, 16)), gi, 2, 0.5)
        K.fein(K.netz(17, 3, 14, 8, 3), se, 5)
        K.fein(K.netz(47, 3, 14, 8, 3), se, 5)
        K.glut(K.ellipse(29.5, 5.5, 1.1) | K.ellipse(34.5, 5.5, 1.1), gi, 1, 0.5)
        # Seidenschaerpe
        K.wicklung(K.rechteck(-1, 37, 97, 46), se, 3, 0.2, ton=-0.12)
        K.form(K.poly((36, 39), (44, 37), (45, 48), (38, 48)), se, kante=1, offen="u", ton=-0.05)
        # Ruecken: Netz mit Spinne
        K.form(K.ellipse(80, 20, 16, 21), tu, kante=2, ton=-0.06, umriss=False, schatten=False)
        K.fein(K.netz(80, 20, 22, 12, 6) & K.rechteck(65, 0, 95, 46), se, 6)
        K.mal(K.netz(80, 20, 22, 12, 6) & K.rechteck(65, 0, 95, 46) & (K.ellipse(80, 20, 15) == False), 0.7)
        for s in (-1, 1):
            for k, (x1, y1, x2, y2) in enumerate(((9, 8, 11, 1), (11, 14, 13, 8), (11, 25, 13, 33), (8, 30, 9, 41))):
                K.form(K.linie([(80, 18 + 2 * k), (80 + s * x1, y1), (80 + s * x2, y2)], 1.8), ch, kante=1, relief=1.4)
        K.form(K.ellipse(80, 28, 6, 8.4), ch, kante=3, rund=1.8)
        K.form(K.ellipse(80, 17, 4.2, 4), ch, kante=2, rund=1)
        K.glut(K.poly((77.4, 24), (82.6, 24), (80.6, 28), (82.6, 33), (77.4, 33), (79.4, 28)), gi, 2, 0.5)
        K.glut(K.ellipse(78.6, 14.6, 0.9) | K.ellipse(81.6, 14.6, 0.9), gi, 1)
        self.Ko.form(self.Ko.alles(), tu, kante=2, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 9), se, kante=2)
        self.Ku.form(self.Ku.alles(), tu)
        # Arme
        aermel(A, tu)
        A.fein(A.netz(AV, 21, 13, 8, 3) & (A.X > 16) & (A.X < 32) & (A.Y < 27), se, 3)
        schulter(A, ch, None, lagen=3, hoehe=6, b=20, tief=5)
        # Augen auf der Schulter
        for (dx, y, r) in ((0, 5, 1.8), (-5, 4, 1.2), (5, 4, 1.2), (-2.8, 9, 1.1), (2.8, 9, 1.1)):
            A.glut(A.ellipse(AA + dx, y, r), gi, 1, 0.45)
        for dx in (-12, 12):
            A.form(A.poly((AA + dx - 2, 3), (AA + dx + 2, 3), (AA + dx * 1.25, 18)), ch, kante=1, relief=1.4)
        A.wicklung(A.rechteck(-1, 26, 65, 33), se, 3, 0.3, ton=-0.1)
        stulpe(A, ch, None, y0=33, y1=45, tief=-6, handschuh=tu)
        A.form(A.poly((AA - 1.6, 30), (AA + 1.6, 30), (AA, 43)), gi, kante=1, schatten=False)
        self.Ao.form(self.Ao.alles(), ch, kante=3, rund=1)
        self.Au.form(self.Au.alles(), tu)

    def beine(self):
        H, L = self.H, self.L
        ch, se, gi, tu = M["spinnchitin"], M["seide"], M["gift"], M["spinntuch"]
        platte_rundum(H, tu, 26, 48, offen="u")
        H.wicklung(H.rechteck(-1, 28, 97, 35), se, 3, 0.2, ton=-0.12)
        H.form(H.ellipse(32, 31.5, 4), ch, kante=2)
        H.glut(H.ellipse(32, 31.5, 1.6), gi, 2)
        hose(L, tu)
        q = L.poly((-1, -1), (AV + 8, -1), (AV + 6, 16), (AV, 21), (AV - 5, 17), (AA, 22), (-1, 18))
        L.form(q, tu, kante=2, offen="o", ton=0.08)
        L.fein(L.netz(AA + 2, -2, 22, 10, 3) & q, se, 4)
        L.zier(q & ~L.schieb(q, 0, -1) & (L.Y > 12), se)
        for k in range(3):
            L.form(L.poly((AV - 7 + k, 24 + 8 * k), (AV, 21 + 8 * k), (AV + 7 - k, 24 + 8 * k), (AV + 5 - k, 31 + 8 * k), (AV - 5 + k, 31 + 8 * k)), ch, kante=2, rund=1.2)
        L.glut(L.ellipse(AV - 2, 26, 1) | L.ellipse(AV + 2, 26, 1), gi, 1, 0.5)
        for y in (30, 38):
            L.form(L.poly((AH - 6, y), (AH + 6, y), (AH, y + 7)), ch, kante=2)

    def schuhe(self):
        S = self.S
        ch, se, gi, tu = M["spinnchitin"], M["seide"], M["gift"], M["spinntuch"]
        S.form(S.rechteck(-1, 32, 65, 49), tu, kante=2, offen="u")
        S.wicklung(S.rechteck(-1, 30, 65, 36), se, 3, 0.3, ton=-0.1)
        # Klauenspitzen
        for x in (18, 24, 30):
            S.form(S.poly((x - 2.6, 38), (x + 2.6, 38), (x + 1.6, 44), (x, 49), (x - 1.6, 44)), ch, kante=2, offen="u", relief=1.3)
        S.form(S.poly((AV - 8, 37), (AV, 33), (AV + 8, 37), (AV + 6, 41), (AV - 6, 41)), ch, kante=2, rund=1)
        S.glut(S.ellipse(AV - 2.4, 37, 1) | S.ellipse(AV + 2.4, 37, 1), gi, 1, 0.5)
        for x in (AA, AI):
            S.form(S.poly((x - 7, 37), (x + 7, 37), (x + 4, 46), (x - 4, 46)), ch, kante=2)
        S.form(S.poly((AH - 2.4, 34), (AH + 2.4, 34), (AH, 49)), ch, kante=1, offen="u")
        S.fein(S.netz(AA, 37, 8, 8, 3) & (S.Y > 37) & (np.abs(S.X - AA) < 6), se, 4)
        sohle_flaeche(self.Su, ch)

    def zier_brust(self, m):
        ch, gi = M["spinnchitin"], M["gift"]
        for k, (y, z) in enumerate(((12.6, 11), (9.4, 11.2))):
            m.kette([(9.4, y, 10.6), (13.0, y + 2.2, 12.6), (15.6, y + 0.4 + k * -2, 12.4), (16.2, y - 3 - k * 1.5, 11.8)], [0.9, 0.75, 0.55], ch, sym=True)
        m.kasten((7.3, 8, 4.7), (8.7, 11, 5.4), gi, rot=(0, 0, 0))

    def helm(self, m):
        ch, se, gi, tu = M["spinnchitin"], M["seide"], M["gift"], M["spinntuch"]
        f = helmstreifen(self.samen)
        helm_grund(f, tu)
        for x in (22, 98):
            f.fein(f.netz(x, 14, 24, 10, 4) & ((f.X < 40) | ((f.X > 80) & (f.X < 120))), se, 4)
        f.fein(f.netz(140, 14, 26, 10, 4) & (f.X > 120), se, 4)
        f.form(f.ellipse(140, 14, 6, 8), ch, kante=2, rund=1.5)
        f.glut(f.poly((138, 10), (142, 10), (140.5, 14), (142, 18), (138, 18), (139.5, 14)), gi, 2, 0.5)
        # Kopfplatte und Kieferklauen, Mund frei
        f.form(f.poly((42, -1), (78, -1), (79, 18), (72, 24), (60, 21), (48, 24), (41, 18)), ch, kante=3, offen="o", rund=1.2)
        auss = f.poly((47, 25), (60, 22), (73, 25), (74, 41), (46, 41))
        f.loch(auss)
        f.zier((f.dick(auss, 2) & ~auss), se)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ch, kante=3, rund=1.5)
        for k in range(3):
            o.form(o.poly((8 + 3 * k, 6 + 11 * k), (32 - 3 * k, 6 + 11 * k), (20, 16 + 11 * k)), ch, kante=2, rund=1, ton=0.05)
        m.schale(f, o, M["futter"])
        # acht Augen
        for (x, y, r, z) in ((9.2, 8.6, 1.5, 2.6), (11.3, 9.4, 1.1, 2.65), (9.0, 10.9, 0.9, 2.6), (11.0, 11.4, 0.7, 2.65)):
            m.kasten((x - r / 2 - 0.2, y - r / 2 - 0.2, z), (x + r / 2 + 0.2, y + r / 2 + 0.2, z + 0.5), M["dunkel"], rot=(0, 0, 45), sym=True)
            m.kasten((x - r / 2, y - r / 2, z - 0.3), (x + r / 2, y + r / 2, z + 0.3), gi, rot=(0, 0, 45), sym=True)
        # Cheliceren
        m.kette([(9.6, 7.4, 2.4), (10.2, 4.8, 1.2), (9.4, 2.4, 1.2), (8.6, 1.0, 1.8)], [1.9, 1.5, 0.9], ch, sym=True, spitze=gi)
        # gewoelbter Panzer
        m.kasten((3.6, 12.9, 3.2), (12.4, 14.0, 12), ch, kante=2)
        m.kasten((4.8, 13.8, 5), (11.2, 15, 11.6), ch, kante=2, ton=0.04)
        m.kasten((7.4, 13.6, 2.4), (8.6, 14.8, 5.2), ch)
        # acht Beine: von hinten ueber den Kopf gewoelbt
        for k, (z, a1, a2, a3) in enumerate(((5.0, (15.8, 13.4, 3.8), (17.8, 10.6, 1.6), (17.6, 6.8, 0.2)),
                                             (7.0, (16.6, 15.0, 6.4), (19.6, 11.6, 5.4), (20.2, 6.6, 4.6)),
                                             (9.4, (16.6, 15.0, 10.2), (19.6, 11.8, 11.6), (20.2, 7.0, 12.4)),
                                             (11.2, (15.6, 13.6, 13.4), (17.6, 11.0, 16.2), (17.6, 6.8, 18)))):
            m.kette([(12.4, 11.6, z), a1, a2, a3], [1.2, 1.0, 0.7], ch, sym=True, spitze=ch)
            m.kasten((a1[0] - 0.75, a1[1] - 0.75, a1[2] - 0.75), (a1[0] + 0.75, a1[1] + 0.75, a1[2] + 0.75), ch, rot=(20, 30, 45), sym=True, ton=0.12)
        # Seidenschleier hinten
        ne = Flaeche(40, 36, samen=4)
        mk = ne.netz(20, 0, 40, 14, 4) & ne.poly((2, 0), (38, 0), (34, 28), (26, 33), (20, 36), (14, 32), (6, 28))
        ne.setz(mk, se.ton(6))
        m.blatt(ne, (8, 6.6, 13.5), 10, 9, rot=(-8, 0, 0))


class Beinhaus(Satz):
    akzent = "#4affe0"

    def rippen(self, f, achse, y0, n, b, m, schritt=6, dick=2.6):
        for k in range(n):
            y = y0 + k * schritt
            q = f.bogen(achse - b * 0.45, y + 1, b * 0.62, 180, 340, dick, ry=4.6) | f.linie([(achse - b * 1.06, y + 1), (achse - b, y + 4.4), (achse - b * 0.75, y + 5.4)], dick * 0.85)
            f.sym(q, achse, m, kante=1, relief=1.4)

    def brust(self):
        K, A = self.K, self.A
        kn, gr, gt, gl, le = M["knochen"], M["grabeisen"], M["grabtuch"], M["geist"], M["dunkelleder"]
        platte_rundum(K, gt)
        K.kette(K.rechteck(-1, 0, 97, 42), gr, ton=-0.12)
        # Geisterlicht im Brustkorb
        for r, a in ((10, 0.28), (7, 0.4), (4, 0.6)):
            K.misch(K.ellipse(32, 18, r, r * 1.2), gl.ton(4), a)
        K.glut(K.poly((32, 12), (35, 17), (34, 22), (32, 25), (30, 22), (29, 17)), gl, 3, 0.4)
        # Schluesselbeine, Brustbein, Rippen
        K.sym(K.linie([(31, 5), (24, 3), (16, 5)], 3), KV, kn, kante=1, relief=1.4)
        for k, (y, b) in enumerate(((7, 14), (13, 14.5), (19, 14), (25, 12.5))):
            q = K.linie([(30, y), (24, y - 0.5), (18, y + 1.5), (32 - b - 1.5, y + 5)], 2.6) | K.linie([(30, y), (27, y + 0.4)], 3.0)
            K.sym(q, KV, kn, kante=1, relief=1.4, ton=0.02)
        for k in range(4):
            K.form(K.poly((30, 5 + 6.4 * k), (34, 5 + 6.4 * k), (34.6, 9 + 6.4 * k), (33, 11 + 6.4 * k), (31, 11 + 6.4 * k), (29.4, 9 + 6.4 * k)), kn, kante=1, relief=1.3, ton=0.08)
        # Schaedelguertel
        guertel(K, le, None, 39, 45)
        K.stempel(26, 33, SCHAEDEL, kn)
        K.glut(K.rechteck(28.5, 39, 30.5, 41) | K.rechteck(34, 39, 36, 41), gl, 2, 0.5)
        for x in (19, 45, 8, 56, 72, 88):
            K.stempel(x - 4, 38, SCHAEDEL_KLEIN, kn)
        # Seiten: Rippenenden
        for x0 in (0, 48):
            for k in range(4):
                K.form(K.linie([(x0 - 1, 10 + 6 * k), (x0 + 8, 12 + 6 * k), (x0 + 17, 10 + 6 * k)], 2.4), kn, kante=1, relief=1.3, ton=-0.06)
        # Ruecken: Wirbelsaeule, Schulterblaetter
        for s in (-1, 1):
            K.form(K.poly((80 + s * 5, 5), (80 + s * 14, 4), (80 + s * 13, 12), (80 + s * 7, 19)), kn, kante=2, rund=1.2)
            K.form(K.linie([(80 + s * 6, 7), (80 + s * 13, 6)], 1.4), kn, kante=1, ton=0.12, schatten=False)
            for k in range(3):
                K.form(K.linie([(80 + s * 3, 18 + 6 * k), (80 + s * 9, 18.5 + 6 * k), (80 + s * 15, 22 + 6 * k)], 2.4), kn, kante=1, relief=1.4)
        wirbel(K, kn, 80, 2, 7, 5.4, 2.6, 2.2)
        for k in range(7):
            K.glut(K.rechteck(79.4, 6.6 + 5.4 * k, 80.6, 7.6 + 5.4 * k), gl, 1, 0.5)
        self.Ko.form(self.Ko.alles(), gt, kante=2, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 9), M["zottel"], kante=2)
        self.Ku.form(self.Ku.alles(), gt)
        # Arme
        aermel(A, gt)
        A.kette(A.rechteck(-1, 10, 65, 30), gr, ton=-0.12)
        # Schaedelschulter
        q = A.ellipse(AA, 3, 17, 10) & (A.Y > -1)
        A.form(q, kn, kante=3, rund=1.8, offen="o")
        for s in (-1, 1):
            A.form(A.ellipse(AA + s * 5, 4.6, 3.2, 2.9), M["dunkel"], kante=1, schatten=False)
            A.glut(A.ellipse(AA + s * 5, 4.8, 1.3), gl, 2, 0.5)
        A.setz(A.poly((AA, 6.4), (AA + 1.6, 10), (AA - 1.6, 10)), M["dunkel"].ton(1))
        for k in range(5):
            x = AA - 7.4 + 3 * k
            A.form(A.poly((x, 11), (x + 2.6, 11), (x + 2.2, 16.5), (x + 0.4, 16.5)), kn, kante=1, relief=1.2)
        A.gravur(A.linie([(AA + 3, -1), (AA + 5, 1), (AA + 4, 2)], 1))
        # Elle und Speiche
        A.form(A.rechteck(-1, 30, 65, 45), gr, kante=2)
        for cx in (AA, AV, AI, AH):
            for dx in (-3, 3):
                A.form(A.linie([(cx + dx, 31), (cx + dx * 0.8, 42)], 2.4), kn, kante=1, relief=1.4)
        A.form(A.rechteck(-1, 42, 65, 49), le, kante=1, offen="u")
        for x in (17, 21, 25, 29):
            A.form(A.rechteck(x - 1, 43, x + 1.4, 49), kn, kante=1, offen="u", relief=1.3)
        self.Ao.form(self.Ao.alles(), kn, kante=3, rund=1.4, ton=0.06)
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        kn, gr, gt, gl, le = M["knochen"], M["grabeisen"], M["grabtuch"], M["geist"], M["dunkelleder"]
        platte_rundum(H, gt, 26, 48, offen="u")
        # Beckenknochen
        H.sym(H.poly((31, 34), (24, 30), (17, 32), (18, 39), (25, 44), (30, 41)), KV, kn, kante=2, rund=1.4)
        H.stempel(27.5, 29, SCHAEDEL_KLEIN, kn)
        H.form(H.rechteck(48, 30, 113, 35), le, kante=1)
        hose(L, gt)
        L.kette(L.rechteck(-1, 0, 65, 20), gr, ton=-0.12)
        # Knochenrock: haengende Knochen
        for (x, l) in ((2, 16), (8, 20), (14, 15), (20, 19), (27, 16), (34, 18), (41, 14), (48, 18), (55, 16), (61, 19)):
            L.form(L.rechteck(x - 1.2, 1, x + 1.2, l) | L.ellipse(x - 1, l, 1.7) | L.ellipse(x + 1, l, 1.7) | L.ellipse(x, 1, 2), kn, kante=1, relief=1.4)
        L.form(L.ellipse(AV, 25, 6, 5), kn, kante=2, rund=1.8)
        L.glut(L.ellipse(AV, 25, 1.3), gl, 2, 0.5)
        for cx in (AA, AV, AI, AH):
            L.form(L.linie([(cx - 2.6, 31), (cx - 2, 46)], 2.8) | L.linie([(cx + 2.8, 31), (cx + 2.2, 46)], 2), kn, kante=1, relief=1.4)

    def schuhe(self):
        S = self.S
        kn, gr, gt, gl, le = M["knochen"], M["grabeisen"], M["grabtuch"], M["geist"], M["dunkelleder"]
        stiefel(S, gt, le, None, y0=29, stulpe=le)
        S.kette(S.rechteck(-1, 33, 65, 45), gr, ton=-0.1)
        for k, x in enumerate((17, 20.6, 24, 27.6, 31)):
            S.form(S.linie([(AV + (x - AV) * 0.5, 35), (x, 42)], 1.8) | S.linie([(x, 42.5), (x, 47.5)], 2.6), kn, kante=1, relief=1.4)
        S.stempel(AV - 4, 27, SCHAEDEL_KLEIN, kn)
        S.glut(S.rechteck(AV - 2, 30, AV, 32) | S.rechteck(AV + 1.6, 30, AV + 3, 32), gl, 1, 0.4)
        S.form(S.poly((AH - 5, 47), (AH - 4, 39), (AH + 4, 39), (AH + 5, 47)), kn, kante=2, rund=1.4)
        S.form(S.linie([(AA - 4, 46), (AA - 3, 34)], 2) | S.linie([(AA + 4, 46), (AA + 3, 34)], 2), kn, kante=1, relief=1.4)
        S.form(S.rechteck(-1, 46, 65, 49), le, kante=1, offen="u")
        sohle_flaeche(self.Su, le)

    def zier_brust(self, m):
        kn, gl = M["knochen"], M["geist"]
        for s in (0,):
            m.kasten((12.4, 12.0, 4.4), (16.6, 15.6, 11.0), kn, rot=(0, 0, -16), um=(12.2, 14, 8), sym=True, kante=2)
            m.kasten((13.0, 12.8, 4.0), (14.4, 14.2, 4.6), M["dunkel"], rot=(0, 0, -16), um=(12.2, 14, 8), sym=True)
            m.kasten((14.9, 12.8, 4.0), (16.2, 14.2, 4.6), M["dunkel"], rot=(0, 0, -16), um=(12.2, 14, 8), sym=True)
            m.kasten((13.4, 13.2, 3.8), (14.0, 13.8, 4.2), gl, rot=(0, 0, -16), um=(12.2, 14, 8), sym=True)
            m.kasten((15.2, 13.2, 3.8), (15.8, 13.8, 4.2), gl, rot=(0, 0, -16), um=(12.2, 14, 8), sym=True)
        for k in range(4):
            m.strecke((8, 12.6 - 2.6 * k, 10.6), (8, 13.4 - 2.6 * k, 12.6), 1.0, kn)

    def helm(self, m):
        kn, gr, gt, gl, le = M["knochen"], M["grabeisen"], M["grabtuch"], M["geist"], M["dunkelleder"]
        f = helmstreifen(self.samen)
        helm_grund(f, kn, kante=3)
        # Schaedelseiten: Schlaefe, Naht, Jochbogen
        for x0, sp in ((0, False), (80, True)):
            v = (lambda x: x0 + (40 - x if sp else x))
            f.form(f.poly((v(4), 2), (v(38), 2), (v(38), 16), (v(26), 22), (v(6), 20)), kn, kante=3, rund=1.4, ton=0.04)
            f.form(f.ellipse(v(22), 21, 8, 5), kn, kante=2, relief=-1.0, ton=-0.22, umriss=False, schatten=False)
            f.form(f.linie([(v(40), 25), (v(26), 27), (v(16), 24)], 3.4), kn, kante=1, relief=1.4)
            f.gravur(f.linie([(v(6), 8), (v(12), 5), (v(16), 9), (v(22), 6), (v(28), 10)], 1.0))
            f.kette(f.rechteck(min(v(2), v(26)), 30, max(v(2), v(26)), 41), gr, ton=-0.1)
        f.kette(f.rechteck(120, 26, 160, 41), gr, ton=-0.1)
        f.gravur(f.linie([(124, 14), (130, 11), (134, 15), (140, 11), (146, 15), (152, 12), (157, 15)], 1.0))
        wirbel(f, kn, 140, 22, 4, 5, 3, 2)
        # Gesicht: Augenhoehlen, Nase, Oberkiefer; darunter offen
        f.form(f.poly((42, 3), (78, 3), (79, 16), (76, 26), (70, 31), (50, 31), (44, 26), (41, 16)), kn, kante=3, rund=1.2, ton=0.05)
        for s in (-1, 1):
            e = f.poly((60 + s * 3.5, 17), (60 + s * 7, 13.5), (60 + s * 14, 14.5), (60 + s * 14.5, 20), (60 + s * 9, 24), (60 + s * 4.5, 21.5))
            f.form(f.dick(e), kn, kante=1, relief=-1, ton=-0.25, umriss=False, schatten=False)
            f.setz(e, M["dunkel"].ton(0))
        f.setz(f.poly((60, 22), (62.4, 28), (60, 27), (57.6, 28)), M["dunkel"].ton(0))
        f.gravur(f.linie([(64, 3), (66, 7), (64, 10), (67, 13)], 1.0))
        f.loch(f.rechteck(48, 34, 72, 41))
        for k in range(7):
            x = 48 + 3.5 * k
            f.form(f.poly((x, 30), (x + 3, 30), (x + 2.6, 36), (x + 0.4, 36)), kn, kante=1, relief=1.2, ton=0.08)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), kn, kante=3, rund=1.6)
        o.gravur(o.linie([(20, 0), (18, 8), (22, 14), (19, 22), (22, 30), (20, 40)], 1.0))
        o.gravur(o.linie([(0, 16), (8, 14), (14, 18), (22, 14)], 1.0))
        m.schale(f, o, M["futter"])
        # Augenlicht
        m.kasten((9.6, 7.8, 2.85), (10.8, 8.8, 3.1), gl, sym=True)
        # Wuelste
        m.kasten((8.4, 9.2, 2.2), (12.9, 10.6, 3.4), kn, rot=(0, 0, 8), sym=True, kante=1)
        m.kasten((11.6, 5.8, 2.3), (13.5, 7.4, 6.4), kn, sym=True, kante=1)
        m.kasten((7.4, 7.0, 2.4), (8.6, 9.4, 3.2), kn)
        # Unterkiefer haengt seitlich herab
        m.kasten((12.4, 2.4, 3.4), (13.8, 7, 6.4), kn, sym=True, kante=1, rot=(-12, 0, 0))
        m.kasten((11.2, 1.2, 1.8), (13.4, 2.8, 5.4), kn, sym=True, kante=1)
        m.kasten((5.0, 1.0, 1.5), (11.0, 2.2, 2.9), kn, kante=1)
        for x in (5.4, 7.0, 9.0, 10.6):
            m.kasten((x - 0.45, 2.1, 1.6), (x + 0.45, 3.2, 2.3), kn, ton=0.1)
        # Kuppel
        m.kasten((3.7, 12.9, 3.6), (12.3, 13.9, 12.2), kn, kante=2)
        m.kasten((5, 13.7, 5), (11, 14.6, 11), kn, kante=2, ton=0.05)
        # Fingerkrone: knoecherne Haende greifen nach oben
        for i, (x, z, h) in enumerate(((3.4, 3.2, 3.8), (5.8, 2.8, 5.2), (8, 2.7, 6.4), (10.2, 2.8, 5.2), (12.6, 3.2, 3.8), (13.2, 6.4, 4.6), (13.2, 9.8, 5.4), (2.8, 6.4, 4.6), (2.8, 9.8, 5.4), (5, 13.2, 4.4), (11, 13.2, 4.4))):
            nx, nz = (x - 8) * 0.05, (z - 8) * 0.05
            p0 = (x, 11.6, z)
            p1 = (x + nx * 3, 11.6 + h * 0.55, z + nz * 3)
            p2 = (x + nx * 2, 11.6 + h, z + nz * 2)
            m.strecke(p0, p1, 1.0, kn)
            m.strecke(p1, p2, 0.75, kn, ton=0.08)
            m.kasten((p1[0] - 0.65, p1[1] - 0.45, p1[2] - 0.65), (p1[0] + 0.65, p1[1] + 0.45, p1[2] + 0.65), kn, ton=0.05)
        m.kasten((2.4, 10.8, 2.4), (13.6, 12.0, 13.6), gr, ohne="up down", kante=1)
        m.kasten((7.2, 10.6, 1.8), (8.8, 12.2, 2.6), gl, rot=(0, 0, 45))


SAETZE = {"titanenhaut": Titanenhaut, "duenenruf": Duenenruf, "rottenkoenig": Rottenkoenig, "kesselkrone_helm": Kesselkrone,
          "netzweber": Netzweber, "beinhaus": Beinhaus}
