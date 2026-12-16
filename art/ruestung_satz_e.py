# -*- coding: utf-8 -*-
"""Saetze ohne Reich und das Einzelstueck der Sporen."""
from ruestung_basis import *
from ruestung_mal import rauschen

MUSCHEL = [
    "....###....",
    "..##7#7##..",
    ".#7#676#7#.",
    "#6#66766#6#",
    "#66#676#66#",
    "#56#666#65#",
    ".#56#6#65#.",
    "..#5#5#5#..",
    "...#454#...",
    "..#45454#..",
    "...#####...",
]


class Pilgerkluft(Satz):
    akzent = "#d7b980"

    def brust(self):
        K, A = self.K, self.A
        wo, le, li, fi, ru = M["wolltuch"], M["leder"], M["leinen"], M["filz"], M["rucksack"]
        platte_rundum(K, wo, offen="ou")
        # Leinenhemd im Ausschnitt, Mantel ueberschlagen
        K.form(K.poly((24, -1), (40, -1), (36, 14), (32, 20), (28, 14)), li, kante=1, offen="o")
        for y in (4, 8, 12):
            K.fein(K.linie([(30, y), (34, y + 2)], 1) | K.linie([(34, y), (30, y + 2)], 1), le, 4)
        K.sym(K.poly((16, -1), (25, -1), (29, 14), (32, 21), (32, 28), (24, 22), (16, 10)), KV, fi, kante=2, offen="o", ton=-0.06)
        K.form(K.poly((32, 20), (36, 48), (16, 48), (16, 26)), wo, kante=2, offen="u", ton=0.05)
        K.naht([(33, 22), (35.5, 46)], li, 6)
        # Pilgermuschel
        K.form(K.ellipse(40, 12, 5.6), le, kante=1)
        K.stempel(34.5 + 0.5, 7, MUSCHEL, M["muschel"])
        # Taschengurt
        riemen(K, [(47, -1), (34, 22), (16, 40)], le, 4, M["messing"], (36, 18))
        K.form(K.rechteck(17, 30, 28, 40), le, kante=2)
        K.form(K.poly((17, 30), (28, 30), (27, 35), (22.5, 37), (18, 35)), le, kante=1, ton=0.1)
        K.niete(22, 34, M["messing"])
        # Strickguertel
        K.form(K.rechteck(-1, 41, 97, 45), M["leinen"], kante=1, ton=-0.12)
        K.mal(K.rechteck(-1, 41, 97, 45) & (((K.X - K.Y) % 4) < 1.3), 0.66)
        K.form(K.ellipse(36, 43, 2.6), M["leinen"], kante=1)
        K.form(K.rechteck(35, 44, 37, 49), M["leinen"], kante=1, ton=-0.1, offen="u")
        # Ruecken: Deckenrolle und Rucksack
        K.form(K.poly((70, 8), (90, 8), (92, 14), (92, 34), (89, 38), (71, 38), (68, 34), (68, 14)), ru, kante=3, rund=1)
        K.form(K.poly((69, 9), (91, 9), (90, 20), (80, 24), (70, 20)), ru, kante=2, ton=0.08)
        for x in (75, 85):
            K.form(K.rechteck(x - 1.2, 8, x + 1.2, 34), le, kante=1)
            K.form(K.rechteck(x - 2, 24, x + 2, 28), M["messing"], kante=1, relief=1.3)
        K.form(K.rechteck(76, 28, 84, 36), ru, kante=1, ton=-0.08)
        K.form(K.rechteck(66, 2, 94, 9), M["rotseide"].als("stoff"), kante=3, rund=1.4)
        for x in (70, 90):
            K.form(K.rechteck(x - 1.2, 1, x + 1.2, 10), le, kante=1)
        K.form(K.ellipse(67.5, 5.5, 2.6, 3.4), M["leinen"], kante=1)
        K.form(K.ellipse(92.5, 5.5, 2.6, 3.4), M["leinen"], kante=1)
        self.Ko.form(self.Ko.alles(), fi, kante=2, offen="u")
        self.Ku.form(self.Ku.alles(), wo)
        aermel(A, wo)
        q = bogenband(A, AA, 20, -2, 13, 5)
        A.form(q, fi, kante=2, offen="o", rund=0.8)
        A.naht([(AA - 16, 9), (AA, 15), (AA + 16, 9)], li, 6)
        A.form(A.ellipse(AV, 28, 4, 4.6), le, kante=1)
        A.naht([(21, 25), (27, 25)], li, 6, 2); A.naht([(21, 31), (27, 31)], li, 6, 2)
        A.wicklung(A.rechteck(-1, 34, 65, 45), li, 4, 0.25, ton=-0.08)
        A.form(A.rechteck(-1, 43, 65, 49), le, kante=1, offen="u")
        self.Ao.form(self.Ao.alles(), fi, kante=2)
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        wo, le, li, ru = M["wolltuch"], M["leder"], M["leinen"], M["rucksack"]
        platte_rundum(H, wo, 26, 48, offen="u")
        guertel(H, le, M["messing"], 30, 35)
        hose(L, M["dunkelleder"])
        q = L.poly((-1, -1), (65, -1), (65, 13), (48, 16), (AV, 18), (AA, 14), (-1, 15))
        L.form(q, wo, kante=2, offen="o")
        L.form(L.ellipse(AV, 25, 5, 6), le, kante=2)
        L.naht([(AV - 4, 21), (AV + 4, 21)], li, 6, 2); L.naht([(AV - 4, 29), (AV + 4, 29)], li, 6, 2)
        L.form(L.rechteck(1, 18, 13, 30), le, kante=2)
        L.form(L.poly((1, 18), (13, 18), (12, 23), (2, 23)), le, kante=1, ton=0.1)
        L.niete(6, 22, M["messing"])
        L.wicklung(L.rechteck(-1, 33, 65, 48), li, 4, 0.25, ton=-0.1)

    def schuhe(self):
        S = self.S
        le, li = M["leder"], M["leinen"]
        stiefel(S, le, M["dunkelleder"], None, y0=30, stulpe=M["filz"], stulpe_h=5, kappe=M["dunkelleder"])
        for y in (36, 39, 42):
            S.fein(S.linie([(AV - 4, y), (AV + 4, y + 2)], 1) | S.linie([(AV + 4, y), (AV - 4, y + 2)], 1), li, 6)
        S.form(S.rechteck(-1, 37, 17, 40), M["dunkelleder"], kante=1)
        S.form(S.rechteck(AA - 2, 36, AA + 2, 41), M["messing"], kante=1, relief=1.3)
        S.mal(S.rechteck(-1, 44, 65, 46) & (rauschen(64, 48, 3, 2, 5, True) > 0), 1.25)
        sohle_flaeche(self.Su, M["dunkelleder"])

    def zier_brust(self, m):
        m.kasten((4.6, 12.2, 10.4), (11.4, 15, 13.0), M["rotseide"].als("stoff"), kante=2)
        m.kasten((4.8, 4, 10.4), (11.2, 12.2, 13.2), M["rucksack"], kante=2)
        for x in (6, 9.2):
            m.kasten((x, 3.8, 10.2), (x + 0.8, 15.2, 13.5), M["leder"])

    def helm(self, m):
        fi, le, li, ru, me = M["filz"], M["leder"], M["leinen"], M["rotseide"], M["messing"]
        f = helmstreifen(self.samen)
        # nur Hutband und Schal; Gesicht frei
        f.form(f.rechteck(-1, -1, 161, 12), fi, kante=2, offen="o")
        f.form(f.rechteck(-1, 31, 161, 41), M["rotseide"].als("stoff"), kante=2, offen="u")
        for x in range(0, 160, 9):
            l = f.linie([(x, 31), (x + 5, 41)], 1)
            f.mal(l, 0.7)
        f.loch(f.rechteck(47, 30, 73, 33))
        # Haarpartie hinten: Kapuzentuch
        f.form(f.rechteck(120, 10, 160, 33) | f.rechteck(2, 10, 24, 33) | f.rechteck(96, 10, 118, 33), M["wolltuch"], kante=2)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), fi, kante=3)
        m.schale(f, o, M["futter"])
        # Hutkrone, leicht eingedrueckt
        m.kasten((3.2, 10.4, 3.2), (12.8, 13.8, 12.8), fi, ohne="down", kante=2, rot=(-4, 0, 0))
        m.kasten((4.2, 13.6, 4.0), (11.8, 15.8, 12.0), fi, rot=(-6, 0, 0), kante=2)
        m.kasten((4.8, 15.6, 4.4), (7.4, 16.6, 11.6), fi, rot=(-6, 0, 6))
        m.kasten((8.6, 15.6, 4.4), (11.2, 16.6, 11.6), fi, rot=(-6, 0, -6))
        # Krempe: acht Teile, vorn abgesenkt
        kr = Flaeche(64, 64, samen=5)
        q = kr.ellipse(32, 32, 31.5, 31.5)
        kr.form(q, fi, kante=3, aussen=False, innen=True, verlauf=0.1)
        kr.gravur(kr.ring(32, 32, 27, 1.1), 0.75)
        kr.naht([(6, 32), (14, 14), (32, 6), (50, 14), (58, 32), (50, 50), (32, 58), (14, 50), (6, 32)], li, 5)
        m.blatt(kr, (8, 10.9, 7.8), 20, 20, rot=(-5, 0, 0), achse="y")
        ku = Flaeche(64, 64, samen=6)
        ku.form(ku.ellipse(32, 32, 29.5, 29.5), fi, kante=2, aussen=False, ton=-0.16)
        m.blatt(ku, (8, 10.55, 7.8), 19, 19, rot=(-5, 0, 0), achse="y")
        m.kasten((-1.6, 10.6, 4.5), (-0.6, 11.6, 11.5), fi, rot=(0, 0, -24), sym=True)
        # Hutband mit Muschel, Feder und Wegzeichen
        m.kasten((3.0, 10.9, 3.0), (13.0, 12.4, 13.0), le, ohne="up down", rot=(-4, 0, 0), um=(8, 12, 8))
        mu = Flaeche(13, 13)
        mu.stempel(1, 1, MUSCHEL, M["muschel"])
        m.blatt(mu, (8, 12.9, 2.2), 3.6, 3.6, rot=(-6, 0, 0))
        m.kasten((7.3, 11.6, 2.35), (8.7, 13.6, 2.9), M["muschel"])
        fe = Flaeche(10, 32, samen=3)
        fe.form(fe.poly((4, 32), (3, 24), (1, 14), (3, 4), (6, 0), (9, 6), (8, 18), (6, 26), (5, 32)), M["wolke"].als("fell"), kante=1)
        fe.fein(fe.linie([(4.5, 31), (5.5, 3)], 1), le, 2)
        m.blatt(fe, (13.4, 14.8, 9.4), 2.5, 8, rot=(-24, 70, -10), um=(13.2, 11.4, 8.6))
        for (z, ma) in ((5.2, me), (7.4, M["zinn"])):
            m.kasten((13.0, 11.2, z), (13.5, 12.3, z + 1.1), ma, rot=(45, 0, 0))
        # Schal im Nacken
        m.kasten((2.4, 2.4, 2.6), (13.6, 4.6, 13.8), M["rotseide"].als("stoff"), ohne="up down", kante=2)
        m.kasten((2.4, 4.3, 2.6), (13.6, 4.6, 13.8), M["rotseide"], nur=("up",))
        m.kasten((9.6, -1.6, 13.4), (12.0, 4.2, 14.4), M["rotseide"].als("stoff"), rot=(-8, 0, 6))


class Kesselflicker(Satz):
    akzent = "#e79a6b"

    @staticmethod
    def flick(f, x0, y0, x1, y1, m, n):
        f.form(f.poly((x0, y0), (x1, y0 + 1), (x1 - 1, y1), (x0 + 1, y1 - 1)), m, kante=1)
        for (x, y) in ((x0 + 1, y0 + 1), (x1 - 3, y0 + 2), (x0 + 2, y1 - 4), (x1 - 4, y1 - 4)):
            f.niete(x, y, n)

    def brust(self):
        K, A = self.K, self.A
        ku, zi, le, ro, st, pa = M["kupfer"], M["zinn"], M["leder"], M["rost"], M["eisen"], M["patina"]
        platte_rundum(K, le)
        # Kessel als Brustpanzer
        q = K.poly((20, 1), (44, 1), (47, 12), (47, 26), (42, 36), (22, 36), (17, 26), (17, 12))
        K.form(q, ku, kante=3, rund=2.4)
        K.form(K.rechteck(19, 0, 45, 4), zi, kante=1, relief=1.3)
        for x in range(21, 44, 5):
            K.niete(x, 1, st)
        K.zier(K.bogen(32, 24, 15, 20, 160, 1.6, ry=6), M["bronze"])
        K.misch(K.poly((21, 8), (25, 6), (24, 24), (21, 22)), (1, 1, 1), 0.22)
        self.flick(K, 34, 8, 44, 18, zi, st)
        self.flick(K, 22, 22, 31, 31, ro, st)
        K.form(K.ellipse(28, 14, 4), ku, kante=2, relief=-1, ton=-0.1, umriss=False, schatten=False)
        # Auslauf
        K.form(K.ellipse(39, 26, 3.8), M["messing"], kante=1, relief=1.3)
        K.setz(K.ellipse(39, 26, 1.6), M["dunkel"].ton(1))
        K.setz(K.rechteck(38.4, 29, 39.6, 35), M["perlmutt"].ton(4))
        # Werkzeuggurt
        guertel(K, le, M["messing"], 38, 44, nieten=st)
        for (x, kopf) in ((20, "h"), (26, "l"), (40, "z")):
            K.form(K.rechteck(x - 1, 41, x + 1, 49), M["filz"], kante=1, offen="u")
            if kopf == "h":
                K.form(K.rechteck(x - 4, 36, x + 4, 40), st, kante=1, relief=1.3)
            elif kopf == "l":
                K.form(K.ellipse(x, 38, 2.6, 3.4), zi, kante=1, relief=1.3)
            else:
                K.form(K.poly((x - 3, 34), (x - 1, 40), (x - 2, 36)) | K.poly((x + 3, 34), (x + 1, 40), (x + 2, 36)) | K.ellipse(x, 40, 2), st, kante=1)
        for x0 in (0, 48):
            self.flick(K, x0 + 2, 6, x0 + 14, 18, zi if x0 else ku, st)
            self.flick(K, x0 + 3, 22, x0 + 13, 34, ro if x0 else pa, st)
        # Ruecken: Pfanne und Deckel
        K.form(K.ellipse(80, 15, 11.5, 12), M["schwarzeisen"], kante=2, relief=1.2)
        K.form(K.ellipse(80, 15, 9, 9.4), M["schwarzeisen"], kante=2, relief=-1.0, ton=-0.06)
        K.misch(K.bogen(80, 15, 6.5, 190, 260, 1.4), (1, 1, 1), 0.3)
        K.form(K.rechteck(78, 26, 82, 46), M["filz"], kante=1, rund=1)
        K.form(K.rechteck(77, 26, 83, 29), st, kante=1)
        K.form(K.ellipse(80, 44, 1), M["dunkel"], kante=1)
        K.form(K.linie([(68, 2), (68, 40)], 1.6), st, kante=1)
        K.form(K.ellipse(68, 36, 3, 4.4), zi, kante=1, relief=1.2)
        K.form(K.rechteck(91, 8, 93, 40), M["filz"], kante=1)
        K.form(K.poly((89, 6), (90, 0), (91, 5), (92, 0), (93, 5), (94, 0), (95, 6), (93, 9), (91, 9)), zi, kante=1, relief=1.3)
        self.Ko.form(self.Ko.alles(), ku, kante=3, offen="u")
        self.Ku.form(self.Ku.alles(), le)
        aermel(A, le)
        # Topfschulter
        q = A.ellipse(AA, -1, 18, 15) & (A.Y > -1)
        A.form(q, ku, kante=3, offen="o", rund=1.8)
        A.zier(q & ~A.schieb(q, 0, -3) & (A.Y > 4), zi)
        self.flick(A, AA - 4, 2, AA + 6, 10, zi, st)
        A.form(A.linie([(AA - 18, 3), (AA - 21, 7), (AA - 17, 10)], 2), st, kante=1)
        A.naht([(AV - 4, 18), (AV + 4, 18)], M["leinen"], 6)
        A.form(A.ellipse(AV, 26, 4.4), M["filz"], kante=1)
        A.naht([(AV - 3, 24), (AV + 3, 24)], M["leinen"], 6, 2)
        stulpe(A, zi, ku, y0=31, y1=43, tief=0, handschuh=le, spitz=False, nieten=st)
        self.flick(A, AA - 5, 33, AA + 4, 41, ku, st)
        self.Ao.form(self.Ao.alles(), ku, kante=3, rund=1)
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        ku, zi, le, ro, st, pa = M["kupfer"], M["zinn"], M["leder"], M["rost"], M["eisen"], M["patina"]
        platte_rundum(H, le, 26, 48, offen="u")
        guertel(H, M["dunkelleder"], M["messing"], 29, 35, nieten=st)
        hose(L, le)
        q = bogenband(L, 14, 17, -1, 16, 3)
        L.form(q, ku, kante=2, offen="o", rund=1)
        self.flick(L, 2, 3, 12, 12, zi, st)
        self.flick(L, 17, 2, 28, 12, ro, st)
        L.naht([(48, 4), (62, 4)], M["leinen"], 5); L.form(L.rechteck(51, 8, 61, 20), M["filz"], kante=1)
        # Topfdeckel am Knie
        L.form(L.ellipse(AV, 25, 7.4, 6.6), zi, kante=2, relief=1.2)
        L.form(L.ring(AV, 25, 5, 1.1, 4.4), zi, kante=1, ton=-0.15)
        L.form(L.ellipse(AV, 25, 1.8), M["filz"], kante=1)
        schienbein(L, ku, zi, 35)
        for y in (38, 42):
            L.niete(AV - 4, y, st); L.niete(AV + 2, y, st)

    def schuhe(self):
        S = self.S
        ku, zi, le, st = M["kupfer"], M["zinn"], M["leder"], M["eisen"]
        stiefel(S, le, M["schwarzeisen"], None, y0=29, stulpe=ku, stulpe_h=4, kappe=zi)
        self.flick(S, 17, 34, 31, 40, ku, st)
        self.flick(S, 2, 35, 13, 43, zi, st)
        S.form(S.rechteck(-1, 43, 65, 46), ku, kante=1, relief=1.2)
        for x in range(2, 64, 7):
            S.niete(x, 43, st)
        sohle_flaeche(self.Su, M["schwarzeisen"])

    def zier_brust(self, m):
        ku, zi, st = M["kupfer"], M["zinn"], M["eisen"]
        def kessel(g, r):
            g.form(g.alles(), ku, kante=3, rund=1.6)
            if r == "north":
                g.misch(g.poly((3, 3), (6, 2), (5, g.h - 6), (3, g.h - 8)), (1, 1, 1), 0.22)
                self.flick(g, 13, 5, 24, 16, zi, st)
                self.flick(g, 4, 19, 13, 28, M["rost"], st)
        m.kasten((4.6, 4.4, 4.2), (11.4, 12.6, 5.6), kessel)
        m.kasten((4.2, 12.2, 4.0), (11.8, 13.6, 5.8), zi)
        m.kasten((9.0, 6.4, 2.6), (10.4, 7.8, 4.4), M["messing"])
        m.kasten((5.2, 4.6, 10.5), (10.8, 10.2, 11.4), M["schwarzeisen"], kante=2, rot=(0, 0, 10))
        m.kasten((7.4, 9.6, 10.6), (8.6, 16, 11.3), M["filz"], rot=(0, 0, 10), um=(8, 7.4, 11))

    def helm(self, m):
        ku, zi, le, ro, st, me, fi = M["kupfer"], M["zinn"], M["leder"], M["rost"], M["eisen"], M["messing"], M["filz"]
        f = helmstreifen(self.samen)
        # Kessel umgestuelpt: bis zu den Augen, Lederlappen an den Seiten
        f.form(f.rechteck(-1, -1, 161, 20), ku, kante=3, offen="o", rund=0.8)
        for x in (6, 46, 86, 126):
            f.misch(f.poly((x, 2), (x + 4, 2), (x + 3, 16), (x, 14)), (1, 1, 1), 0.22)
        self.flick(f, 14, 4, 26, 15, zi, st)
        self.flick(f, 62, 4, 72, 13, ro, st)
        self.flick(f, 98, 5, 112, 15, zi, st)
        self.flick(f, 132, 3, 146, 14, M["patina"], st)
        f.form(f.ellipse(52, 10, 4, 3), ku, kante=2, relief=-1, ton=-0.12, umriss=False, schatten=False)
        f.form(f.rechteck(6, 20, 34, 37) | f.rechteck(86, 20, 114, 37), le, kante=2)
        f.form(f.rechteck(120, 20, 160, 36), le, kante=2)
        for x in (20, 100):
            f.naht([(x - 12, 34), (x + 12, 34)], M["leinen"], 6)
        f.form(f.rechteck(-1, 17, 161, 21), zi, kante=1, relief=1.3)
        for x in range(3, 160, 8):
            f.niete(x, 18, st)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ku, kante=3, rund=1.5)
        o.form(o.ring(20, 20, 15, 2), ku, kante=1, ton=-0.1)
        m.schale(f, o, M["futter"])
        # Bauch und Boden
        m.kasten((2.3, 8.0, 2.3), (13.7, 12.6, 13.7), ku, ohne="up down", kante=3, zier=lambda g, r: (self.flick(g, 8, 4, 20, 14, zi, st) if r in ("east", "north") else self.flick(g, 24, 3, 36, 13, ro, st)) if g.w > 30 else None)
        m.kasten((2.3, 12.2, 2.3), (13.7, 12.6, 13.7), ku, nur=("up",))
        m.kasten((2.1, 7.4, 2.1), (13.9, 8.4, 13.9), zi, ohne="up")
        m.kasten((3.6, 12.6, 3.6), (12.4, 13.8, 12.4), ku, kante=2)
        m.kasten((5.4, 13.8, 5.4), (10.6, 14.6, 10.6), zi)
        m.kasten((7.2, 14.4, 7.2), (8.8, 15.4, 8.8), fi)
        m.kasten((6.8, 15.2, 6.8), (9.2, 16.8, 9.2), fi, rot=(0, 45, 0))
        # Tuelle rechts, gebogen
        m.kette([(13.4, 9, 8), (15.4, 9.6, 8), (16.6, 11.8, 8), (17.8, 13.2, 8)], [1.8, 1.5, 1.2], ku)
        m.kasten((17.0, 12.6, 7.1), (18.8, 13.6, 8.9), zi, rot=(0, 0, -30))
        # Henkel links
        m.kette([(2.6, 11.6, 8), (0.4, 11.8, 8), (-0.8, 10, 8), (-0.2, 8.4, 8), (2.4, 8, 8)], [0.9, 0.9, 0.9, 0.9], st)
        m.kasten((-1.4, 9.0, 7.2), (-0.2, 11.4, 8.8), fi)
        # Kochloeffel und Dampf
        m.strecke((11.4, 12.6, 12.4), (14.8, 18.4, 13.8), 0.7, fi)
        m.kasten((14.0, 17.8, 12.8), (16.2, 20.4, 14.4), zi, rot=(12, 10, -28))
        # Nieten vorn als Niete-Augen, Visierklappe
        m.kasten((4.4, 7.0, 1.6), (11.6, 8.6, 2.3), zi, rot=(-14, 0, 0), um=(8, 8.4, 2))
        for x in (4.8, 10.4):
            m.kasten((x, 8.6, 1.9), (x + 0.8, 9.4, 2.4), st)
        # Ohrenklappenschnalle
        m.kasten((13.0, 4.6, 7.4), (13.5, 5.8, 8.6), me, sym=True)


class Nachtfalter(Satz):
    akzent = "#cdb8ff"

    @staticmethod
    def auge(f, x, y, r, m=None):
        f.form(f.ellipse(x, y, r, r * 1.1), M["falterhell"], kante=1, stil="glatt")
        f.form(f.ellipse(x, y, r * 0.74, r * 0.82), M["falterstoff"], kante=1, umriss=False, schatten=False, ton=-0.25)
        f.glut(f.ellipse(x, y, r * 0.45, r * 0.5), M["mondglut"], 1, 0.4)
        f.setz(f.ellipse(x, y, r * 0.2, r * 0.22), M["dunkel"].ton(0))
        f.setz(f.ellipse(x - r * 0.3, y - r * 0.35, max(0.6, r * 0.14)), (1, 1, 1))

    def brust(self):
        K, A = self.K, self.A
        fa, fh, st, gl, le = M["falter"], M["falterhell"], M["falterstoff"], M["mondglut"], M["dunkelleder"]
        platte_rundum(K, st, offen="ou")
        K.form(K.poly((24, -1), (40, -1), (38, 30), (32, 40), (26, 30)), fa, kante=2, offen="o")
        for k in range(5):
            K.form(K.poly((26 + k * 0.6, 12 + 5 * k), (38 - k * 0.6, 12 + 5 * k), (32, 17.4 + 5 * k)), fa, kante=1, ton=0.10 if k % 2 else -0.05)
        # Fluegel wie ein Mantel nach vorn gelegt
        K.sym(K.poly((16, -1), (26, -1), (27, 14), (24, 28), (18, 34), (16, 34)), KV, st, kante=2, offen="o", ton=0.06)
        K.sym(K.poly((16, 34), (22, 33), (26, 40), (23, 48), (16, 48)), KV, st, kante=2, offen="u", ton=-0.02)
        for (a, b) in (((17, 4), (25, 16)), ((17, 12), (22, 28)), ((18, 4), (26, 8))):
            l = K.linie([a, b], 0.9)
            K.gravur(l); K.gravur(K.spiegel(l, KV))
        # Pelzkragen
        K.form(K.ellipse(32, -2, 18, 12) & (K.Y > -1), fh, kante=3, offen="o", stil="fell")
        for i in range(9):
            x = 18 + 3.5 * i
            K.form(K.poly((x - 2, 5 + 3 * (1 - abs(i - 4) / 4)), (x + 2, 5 + 3 * (1 - abs(i - 4) / 4)), (x, 11 + 3 * (1 - abs(i - 4) / 4))), fh, kante=1, schatten=False, stil="fell")
        K.form(K.ellipse(32, 14, 3.4), M["mond"], kante=1, relief=1.3)
        mo = K.ellipse(32, 14, 2.3) & ~K.ellipse(33.2, 13.4, 1.9)
        K.glut(mo, gl, 2, 0.5)
        K.form(K.rechteck(-1, 38, 97, 42), le, kante=1)
        K.form(K.ellipse(32, 40, 2.8), M["mond"], kante=1)
        # Ruecken: gefaltete Fluegel mit Augenflecken
        q = K.poly((80, 4), (88, 1), (95, 6), (95, 26), (90, 34), (94, 47), (86, 48), (81, 38))
        K.sym(q, KH, fa, kante=2, offen="u", ton=0.02)
        K.sym(K.poly((82, 8), (93, 8), (93, 11), (82, 13)), KH, fh, kante=1, schatten=False, stil="fell")
        K.sym(K.poly((82, 30), (91, 31), (91, 33.5), (82, 34)), KH, fh, kante=1, schatten=False, stil="fell")
        for s in (-1, 1):
            self.auge(K, 80 + s * 8.4, 21, 5.0)
            self.auge(K, 80 + s * 8, 41, 2.8)
        K.form(K.poly((78, 2), (82, 2), (82.6, 20), (80, 36), (77.4, 20)), fh, kante=2, stil="fell")
        for y in range(8, 34, 5):
            K.mal(K.rechteck(77, y, 83, y + 1.5), 0.72)
        self.Ko.form(self.Ko.alles(), fh, kante=3, offen="u", stil="fell")
        self.Ku.form(self.Ku.alles(), st)
        aermel(A, st)
        q = A.poly((AA - 22, -2), (AA + 22, -2), (AA + 18, 14), (AA + 10, 20), (AA + 6, 28), (AA, 33), (AA - 6, 28), (AA - 10, 20), (AA - 18, 14))
        A.form(q, fa, kante=2, offen="o")
        A.zier(q & ~A.schieb(q, 0, -3) & (A.Y > 10), fh.als("fell"))
        for dx in (-12, -5, 5, 12):
            A.gravur(A.linie([(AA + dx * 0.4, 0), (AA + dx, 18)], 0.9) & q)
        self.auge(A, AA, 13, 4.6)
        A.form(A.rechteck(-1, 36, 65, 42), fa, kante=1, ton=-0.05)
        A.form(A.rechteck(-1, 41, 65, 49), le, kante=1, offen="u")
        for x in range(2, 64, 5):
            A.form(A.poly((x - 2, 34), (x + 2, 34), (x, 39)), fh, kante=1, schatten=False, stil="fell")
        self.Ao.form(self.Ao.alles(), fh, kante=3, stil="fell")
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        fa, fh, st, gl, le = M["falter"], M["falterhell"], M["falterstoff"], M["mondglut"], M["dunkelleder"]
        platte_rundum(H, st, 26, 48, offen="u")
        guertel(H, le, None, 29, 34)
        H.form(H.ellipse(32, 31.5, 3.4), M["mond"], kante=1)
        H.glut(H.ellipse(32, 31.5, 2) & ~H.ellipse(33, 31, 1.6), gl, 1)
        hose(L, st)
        q = L.poly((-1, -1), (65, -1), (65, 16), (56, 22), (46, 15), (36, 22), (AV + 6, 16), (AV, 24), (AA + 8, 17), (AA, 25), (-1, 18))
        L.form(q, fa, kante=2, offen="o")
        L.zier(q & ~L.schieb(q, 0, -2) & (L.Y > 12), fh.als("fell"))
        self.auge(L, AA, 10, 4.2)
        self.auge(L, AV, 11, 3.2)
        for k in range(4):
            L.form(L.poly((AV - 6 + k, 28 + 5 * k), (AV + 6 - k, 28 + 5 * k), (AV, 33 + 5 * k)), fa, kante=1, ton=0.08 if k % 2 else -0.04)

    def schuhe(self):
        S = self.S
        fa, fh, st, gl, le = M["falter"], M["falterhell"], M["falterstoff"], M["mondglut"], M["dunkelleder"]
        stiefel(S, st, le, None, y0=31, kappe=le)
        S.form(S.rechteck(-1, 28, 65, 34), fh, kante=2, stil="fell", aussen=True)
        for x in range(2, 64, 5):
            S.form(S.poly((x - 2.4, 33), (x + 2.4, 33), (x, 38)), fh, kante=1, schatten=False, stil="fell")
        self.auge(S, AA, 41, 3.2)
        S.glut(S.ellipse(AV, 40, 1.4) & ~S.ellipse(AV + 0.8, 39.6, 1.1), gl, 1)
        S.form(S.poly((AA + 6, 40), (AA + 14, 34), (AA + 12, 43)), fa, kante=1)
        sohle_flaeche(self.Su, le)

    def fluegelbild(self, gross=True):
        w, h = (44, 48)
        f = Flaeche(w, h, samen=self.samen)
        fa, fh, st = M["falter"], M["falterhell"], M["falterstoff"]
        q = f.poly((0, 20), (4, 8), (18, 1), (42, 0), (38, 12), (40, 20), (30, 27), (34, 36), (26, 46), (14, 42), (4, 32))
        f.form(q, fa, kante=2, innen=True)
        f.form(f.poly((6, 10), (20, 4), (38, 3), (34, 8), (18, 9)), fh, kante=1, schatten=False, stil="fell")
        f.form(f.poly((8, 34), (28, 30), (30, 34), (18, 38)), fh, kante=1, schatten=False, stil="fell")
        for p in ((38, 4), (36, 18), (28, 26), (30, 36), (24, 44)):
            f.gravur(f.linie([(1, 22), p], 0.9) & q)
        self.auge(f, 24, 16, 6)
        self.auge(f, 20, 38, 3)
        return f

    def zier_brust(self, m):
        w = self.fluegelbild()
        m.blatt(w, (14.6, 7.6, 11.6), 9, 11, rot=(0, 24, 0), um=(10, 7.6, 11), sym=True)
        m.kasten((4.2, 12.4, 4.6), (11.8, 14.8, 11.4), M["falterhell"], ohne="down", kante=2)

    def helm(self, m):
        fa, fh, st, gl, le = M["falter"], M["falterhell"], M["falterstoff"], M["mondglut"], M["dunkelleder"]
        f = helmstreifen(self.samen)
        helm_grund(f, st)
        for x in (10, 22, 98, 110, 130, 150):
            l = f.linie([(x, 3), (x + 1, 40)], 1.1)
            f.mal(l, 0.7); f.mal(f.schieb(l, 1, 0), 1.18)
        for x in (18, 102):
            f.form(f.poly((x - 12, 8), (x + 12, 6), (x + 10, 24), (x, 32), (x - 10, 24)), fa, kante=2)
            self.auge(f, x, 16, 6.5)
        q = f.poly((140, 4), (156, 8), (154, 26), (146, 38), (140, 30))
        f.sym(q, 140, fa, kante=2)
        for s in (-1, 1):
            self.auge(f, 140 + s * 7.5, 18, 5)
        f.form(f.rechteck(138.4, 6, 141.6, 34), fh, kante=1, stil="fell")
        g = f.poly((46, 14), (54, 9), (66, 9), (74, 14), (75, 41), (45, 41))
        f.form(f.dick(g, 3), fh, kante=2, stil="fell", offen="u")
        f.loch(g)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), fa, kante=3, rund=1.2)
        o.form(o.rechteck(17, 0, 23, 40), fh, kante=2, stil="fell", offen="ou")
        m.schale(f, o, M["futter"])
        # Kapuze mit Spitze und Pelzrand
        m.kasten((2.4, 11.6, 1.8), (13.6, 13.4, 4.2), fh, kante=2)
        m.kasten((12.2, 3.0, 1.9), (13.9, 12.0, 4.2), fh, sym=True, kante=2)
        m.kasten((3.6, 12.9, 4), (12.4, 14.0, 12.6), st, kante=2)
        m.strecke((8, 13.2, 10.2), (8, 15.4, 14.6), 3.2, st)
        m.strecke((8, 15.0, 14.0), (8, 13.6, 17.2), 1.8, fa)
        # grosse Facettenaugen auf der Kapuze
        def faug(g, r):
            g.form(g.alles(), M["mond"], kante=1, ton=-0.28)
            for yy in range(0, g.h, 2):
                for xx in range((yy // 2) % 2, g.w, 2):
                    g.mal(g.rechteck(xx, yy, xx + 1, yy + 1), 0.8)
            g.setz(g.ellipse(g.w * 0.3, g.h * 0.28, max(1.1, g.w * 0.15)), (1, 1, 1))
        m.kasten((9.8, 12.6, 1.4), (13.0, 15.6, 4.2), faug, rot=(-14, -10, -16), sym=True, licht=7)
        # gefiederte Fuehler
        fu = Flaeche(20, 44, samen=2)
        ax = [(4, 44), (5, 30), (8, 16), (14, 4), (18, 1)]
        for i in range(12):
            t = i / 11
            k = min(3, int(t * 4))
            x = ax[k][0] + (ax[k + 1][0] - ax[k][0]) * (t * 4 - k)
            y = ax[k][1] + (ax[k + 1][1] - ax[k][1]) * (t * 4 - k)
            l = 3.5 + 3.0 * math.sin(t * math.pi)
            fu.form(fu.linie([(x - l, y - l * 0.75), (x, y), (x + l * 0.8, y - l * 0.9)], 1.2), fh, kante=1, umriss=False, schatten=False, stil="fell")
        fu.form(fu.linie(ax, 1.8), M["falter"], kante=1, schatten=False)
        m.blatt(fu, (12.0, 19.0, 3.4), 5, 11, rot=(-14, -22, -22), um=(10.6, 13.8, 3.4), sym=True)
        m.strecke((10.4, 13.2, 3.4), (11.2, 15.4, 3.2), 0.9, fa, sym=True)
        # Falterfluegel als Ohren nach hinten
        w = self.fluegelbild()
        m.blatt(w, (17.6, 9.4, 10.6), 8.5, 9.5, rot=(0, 30, 10), um=(13, 9, 9.6), sym=True)
        # Mondjuwel
        m.kasten((7.1, 10.8, 1.3), (8.9, 12.6, 2.2), M["mond"], rot=(0, 0, 45), kante=1)
        m.kasten((7.5, 11.2, 1.0), (8.5, 12.2, 1.6), gl, rot=(0, 0, 45))


class Fechterzunft(Satz):
    akzent = "#e9ecf1"

    def brust(self):
        K, A = self.K, self.A
        we, sw, ro, st, go = M["fechtweiss"], M["fechtschwarz"], M["rotseide"], M["stahl"], M["altgold"]
        platte_rundum(K, we, stil="glatt")
        K.steppung(K.rechteck(-1, 0, 97, 48), we, 7, ton=0.06)
        # Weste: linke Haelfte schwarz, schraeger Verschluss
        K.form(K.poly((32, -1), (48, -1), (48, 48), (26, 48), (30, 30), (38, 14)), sw, kante=2, offen="ou")
        K.steppung(K.poly((40, 2), (47, 2), (47, 46), (31, 46), (34, 32), (41, 16)), sw, 7, ton=0.02)
        K.zier(K.linie([(33, -1), (38.5, 14), (30.5, 30), (27, 48)], 1.8), go)
        for (x, y) in ((35, 5), (36.5, 13), (33.6, 20), (30.6, 27), (28.6, 35)):
            K.form(K.ellipse(x - 2.6, y, 1.6), go, kante=1, relief=1.4)
        # hoher Kragen
        K.form(K.poly((22, -1), (42, -1), (40, 4), (32, 6), (24, 4)), sw, kante=1, offen="o")
        # Zunftzeichen: gekreuzte Klingen
        for a, b in (((19, 8), (29, 20)), ((29, 8), (19, 20))):
            K.form(K.linie([a, b], 1.4), st, kante=1, relief=1.3)
            K.form(K.linie([(b[0] - 2, b[1] + (-2 if b[0] > 24 else -1)), (b[0] + 1.5, b[1] - 1)], 1.2), go, kante=1)
        K.form(K.ellipse(24, 14, 2.2), ro, kante=1)
        # rote Schaerpe
        K.form(K.poly((-1, 37), (97, 37), (97, 43), (-1, 43)), ro, kante=2)
        for x in range(0, 96, 7):
            K.mal(K.linie([(x, 37), (x + 5, 43)], 0.9), 0.72)
        K.form(K.ellipse(21, 40, 3.6), ro, kante=2, rund=1)
        K.form(K.poly((19, 42), (23, 42), (24, 49), (17, 49)), ro, kante=1, offen="u")
        # Ruecken: Schnuerung und Cape ueber einer Schulter
        K.form(K.poly((64, -1), (94, -1), (88, 20), (72, 38), (64, 40)), ro, kante=2, offen="o")
        for p in ((68, 34), (74, 30), (80, 22), (86, 14)):
            l = K.linie([(72, 0), p], 1)
            K.mal(l, 0.72); K.mal(K.schieb(l, 1, 0), 1.12)
        K.zier(K.linie([(94, 0), (88, 20), (72, 38), (64, 40)], 1.8), go)
        st_ = K.stern(76, 13, 6, 2.4, 8)
        K.form(st_, go, kante=1, relief=1.3)
        K.form(K.ellipse(76, 13, 2), sw, kante=1)
        for k in range(4):
            K.fein(K.linie([(84, 26 + 4 * k), (90, 28 + 4 * k)], 1) | K.linie([(90, 26 + 4 * k), (84, 28 + 4 * k)], 1), sw, 2)
        self.Ko.form(self.Ko.alles(), we, kante=2, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 11, 4, 8), sw, kante=2)
        self.Ku.form(self.Ku.alles(), sw)
        aermel(A, we, stil="glatt")
        A.steppung(A.rechteck(-1, 10, 65, 34), we, 7, ton=0.05)
        # Puffaermel mit Schlitzen
        q = A.rechteck(-1, -2, 65, 15)
        A.form(q, we, kante=3, offen="o", rund=1, stil="glatt")
        for x in (0, 8, 16, 24, 32, 40, 48, 56):
            A.form(A.poly((x + 2, 1), (x + 6, 1), (x + 5, 13), (x + 3, 13)), ro, kante=1, schatten=False)
        A.form(A.rechteck(-1, 14, 65, 17), go, kante=1, relief=1.3)
        A.form(bogenband(A, AA, 12, -2, 6, 4), st, kante=2, offen="o", rund=1)
        A.form(A.ellipse(AA, 5, 2), go, kante=1)
        A.form(A.poly((-1, 32), (AA, 28), (17, 32), (33, 32), (49, 32), (65, 32), (65, 49), (-1, 49)), sw, kante=2, offen="u")
        A.form(A.rechteck(-1, 32, 65, 35), sw, kante=1, ton=0.12)
        A.zier(A.linie([(-1, 32), (AA, 28), (17, 32), (65, 32)], 1.6), go)
        A.form(A.poly((AA - 5, 34), (AA + 5, 34), (AA + 3, 43), (AA - 3, 43)), st, kante=2)
        self.Ao.form(self.Ao.alles(), we, kante=3, stil="glatt")
        self.Au.form(self.Au.alles(), sw)

    def beine(self):
        H, L = self.H, self.L
        we, sw, ro, st, go = M["fechtweiss"], M["fechtschwarz"], M["rotseide"], M["stahl"], M["altgold"]
        platte_rundum(H, sw, 26, 48, offen="u")
        H.form(H.rechteck(-1, 28, 97, 34), ro, kante=2)
        H.form(H.ellipse(32, 31, 3), go, kante=1, relief=1.3)
        hose(L, sw)
        L.form(L.rechteck(-1, -1, 65, 24), sw, kante=3, offen="o", rund=1)
        for x in (4, 20, 36, 52):
            L.form(L.poly((x + 2, 1), (x + 6, 1), (x + 5, 21), (x + 3, 21)), ro, kante=1, schatten=False)
        L.form(L.rechteck(-1, 23, 65, 26), go, kante=1, relief=1.3)
        # Gamaschen
        L.form(L.rechteck(-1, 27, 65, 49), we, kante=2, offen="u", stil="leder", ton=-0.03)
        for y in range(29, 47, 4):
            L.form(L.ellipse(AA + 3, y + 1, 1.3), go, kante=1, schatten=False)
        L.gravur(L.linie([(AA + 5, 27), (AA + 5, 48)], 1))
        L.form(L.poly((AV - 6, 22), (AV + 6, 22), (AV + 5, 30), (AV, 33), (AV - 5, 30)), st, kante=2, rund=1)
        L.form(L.ellipse(AV, 26, 1.8), go, kante=1)

    def schuhe(self):
        S = self.S
        we, sw, ro, st, go = M["fechtweiss"], M["fechtschwarz"], M["rotseide"], M["stahl"], M["altgold"]
        stiefel(S, sw, M["dunkelleder"], None, y0=30, stulpe=sw, stulpe_h=6, spitz=4)
        S.zier(S.linie([(-1, 30.5), (16, 30.5), (AV, 26.5), (32, 30.5), (65, 30.5)], 1.8), go)
        S.form(S.poly((AV - 6, 41), (AV, 38), (AV + 6, 41), (AV + 7, 47), (AV - 7, 47)), sw, kante=2, ton=0.08)
        S.form(S.rechteck(AV - 4, 38, AV + 4, 42), go, kante=1, relief=1.4)
        S.form(S.rechteck(AV - 1.6, 39.4, AV + 1.6, 40.6), sw, kante=1, schatten=False)
        S.form(S.rechteck(-1, 36, 65, 38), ro, kante=1)
        S.form(S.ellipse(AA, 37, 2.6), ro, kante=1, rund=1)
        S.form(S.poly((AA - 1, 38), (AA + 1.4, 38), (AA + 3, 44), (AA - 2, 44)), ro, kante=1)
        sohle_flaeche(self.Su, M["dunkelleder"])

    def zier_brust(self, m):
        st, go, ro = M["stahl"], M["altgold"], M["rotseide"]
        m.kasten((12.2, 13.0, 5.4), (15.6, 14.9, 10.6), st, rot=(0, 0, -20), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((9.4, 1.6, 10.4), (14.6, 13.6, 11.2), ro, rot=(0, 0, 10), kante=2)
        m.kasten((4.4, 1.4, 4.4), (6.4, 4.6, 5.4), ro, rot=(0, 0, 10))

    def helm(self, m):
        we, sw, ro, st, go = M["fechtweiss"], M["fechtschwarz"], M["rotseide"], M["stahl"], M["altgold"]
        f = helmstreifen(self.samen)
        helm_grund(f, sw)
        f.steppung(f.rechteck(0, 2, 40, 30) | f.rechteck(80, 2, 160, 30), sw, 7, ton=0.02)
        # Maskengitter vorn
        g = f.poly((42, 3), (78, 3), (79, 24), (72, 34), (48, 34), (41, 24))
        f.form(f.dick(g, 2), st, kante=2, relief=1.3)
        f.setz(g, M["dunkel"].ton(1))
        gx, gy = np.floor(f.X).astype(int), np.floor(f.Y).astype(int)
        mesh = g & ((gx % 3 == 0) | (gy % 3 == 0))
        f.setz(mesh, st.ton(3))
        f.setz(g & (gx % 3 == 0) & (gy % 3 == 0), st.ton(6))
        # Mittelsteg
        f.form(f.rechteck(58.4, 3, 61.6, 34), st, kante=1, relief=1.2)
        # Latz
        f.form(f.poly((-1, 30), (40, 30), (44, 34), (76, 34), (80, 30), (161, 30), (161, 41), (-1, 41)), we, kante=2, offen="u", stil="glatt")
        f.steppung(f.rechteck(-1, 35, 161, 41), we, 6, ton=0.05)
        f.zier(f.linie([(-1, 31), (40, 31), (44, 34.5), (76, 34.5), (80, 31), (161, 31)], 1.8), ro)
        for x in (20, 100):
            f.form(f.ellipse(x, 14, 7), st, kante=2, relief=1.2)
            f.form(f.stern(x, 14, 5.4, 2.2, 8), go, kante=1, relief=1.3)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), sw, kante=3, rund=1.2)
        o.steppung(o.alles(), sw, 7, ton=0.02)
        o.form(o.rechteck(17, 0, 23, 40), st, kante=1, offen="ou")
        m.schale(f, o, M["futter"])
        # gewoelbtes Gitter: Rippen
        for x in (4.6, 6.3, 9.7, 11.4):
            m.kasten((x - 0.2, 4.8, 2.3), (x + 0.2, 12.4, 2.9), st)
        m.kasten((7.5, 4.4, 1.7), (8.5, 12.8, 2.9), st, rot=(0, 45, 0))
        for y in (5.6, 8.2, 10.8):
            m.kasten((3.8, y - 0.2, 2.15), (12.2, y + 0.2, 2.75), st)
        m.kasten((3.2, 12.2, 1.9), (12.8, 13.4, 3.4), st, kante=1)
        m.kasten((12.4, 4.2, 2.2), (13.5, 12.6, 4.0), st, sym=True, kante=1)
        # Kuppel und Kammleiste
        m.kasten((3.7, 12.9, 3.6), (12.3, 13.9, 12.4), sw, kante=2)
        m.kasten((7.2, 13.6, 3.0), (8.8, 14.8, 13.0), st, kante=1)
        m.kasten((7.0, 14.2, 11.2), (9.0, 16.2, 13.2), go, kante=1)
        # grosser Federbusch nach hinten
        pl = Flaeche(48, 44, samen=self.samen)
        q = pl.poly((4, 40), (2, 28), (6, 14), (16, 4), (28, 1), (40, 6), (46, 16), (47, 28), (42, 36), (44, 24), (38, 18), (28, 16), (18, 22), (12, 32), (9, 42))
        pl.form(q, ro.als("fell"), kante=2, innen=True)
        for p in ((10, 16), (20, 6), (32, 5), (42, 14), (45, 26)):
            l = pl.linie([(6, 38), (p[0], p[1])], 1) & q
            pl.mal(l, 0.7); pl.mal(pl.schieb(l, 1, 0) & q, 1.15)
        m.blatt(pl, (8, 17.6, 16.6), 12, 11, achse="x")
        m.blatt(pl, (8.9, 17.2, 16.4), 11, 10, achse="x", rot=(6, 8, 8), um=(8, 14, 12))
        m.blatt(pl, (7.1, 17.2, 16.4), 11, 10, achse="x", rot=(6, -8, -8), um=(8, 14, 12))
        # Schnallen und Rosette
        m.kasten((13.0, 8.6, 6.4), (13.8, 11.8, 9.6), st, rot=(45, 0, 0), sym=True, kante=1)
        m.kasten((13.6, 9.4, 7.2), (14.2, 11.0, 8.8), go, rot=(45, 0, 0), sym=True)
        m.kasten((13.0, 5.4, 10.8), (13.5, 8.6, 11.8), ro, sym=True)
        m.kasten((5.6, 2.0, 13.0), (10.4, 5.0, 13.8), ro, kante=1)


class Sturmrufer(Satz):
    akzent = "#ffe27a"

    @staticmethod
    def wolke(f, x, y, s, m, sp=1):
        """Wolkenwirbel: Spirale mit Schweif."""
        q = f.bogen(x, y, 3.0 * s, 40, 400, 1.6 * s) | f.bogen(x + sp * 1.0 * s, y, 1.2 * s, 0, 260, 1.2 * s) | f.linie([(x + sp * 2.4 * s, y + 2.0 * s), (x + sp * 8 * s, y + 3.2 * s)], 1.6 * s)
        f.form(q, m, kante=1, relief=1.4, schatten=False)

    def brust(self):
        K, A = self.K, self.A
        ss, go, wo, bl, bg = M["sturmstahl"], M["gold"], M["wolke"], M["blitz"], M["blitzgelb"]
        platte_rundum(K, ss, ton=-0.14)
        for x0 in (0, 48):
            K.schuppen(K.rechteck(x0, 4, x0 + 16, 42), ss, 8, 6, spitz=True, ton=-0.02)
        # Kuerass mit Wolkenband
        kuerass(K, ss, None, y0=0, y1=30, b=16, ausschnitt=4)
        K.zier(K.linie([(16, 0.5), (26, 0.5), (32, 4.5), (38, 0.5), (48, 0.5)], 2), go)
        for s in (-1, 1):
            self.wolke(K, 32 + s * 11, 8, 0.8, wo, -s)
            self.wolke(K, 32 + s * 9, 21, 0.9, wo, -s)
        bauchschienen(K, ss, go, y0=27, n=3, hoehe=5, b=12, tief=3)
        # Blitz ueber die Brust
        bz = K.poly((35, 3), (28, 15), (31.4, 15), (27, 27), (37, 12.5), (33.2, 12.5), (38, 3))
        K.form(K.dick(bz, 1), go, kante=1, relief=1.3)
        K.glut(bz, bg, 3, 0.55)
        guertel(K, go, None, 40, 45)
        for x in range(0, 96, 12):
            K.form(K.rechteck(x + 2, 41.4, x + 10, 43.8), ss, kante=1, schatten=False)
        K.form(K.ellipse(32, 42.5, 5), go, kante=2, relief=1.3)
        K.glut(K.stern(32, 42.5, 3.4, 1.4, 4), bg, 1)
        K.form(K.rechteck(-1, 45, 97, 49), M["frosttuch"], kante=1, offen="u")
        # Ruecken: Trommelkreis (Ringe) mit Sturmspirale
        K.form(K.ellipse(80, 20, 15, 17), ss, kante=2, relief=1.2)
        K.form(K.ring(80, 20, 15, 1.8, 17), go, kante=1, relief=1.3)
        for k in range(3):
            K.glut(K.spirale(80, 20, 1.4, 11.4, 1.0, 1.4, 120 * k), bl, 2, 0.4)
        for i in range(8):
            w = math.radians(45 * i + 22)
            K.form(K.ellipse(80 + 13 * math.cos(w), 20 + 14.8 * math.sin(w), 2.6), go, kante=1, relief=1.2)
            K.glut(K.ellipse(80 + 13 * math.cos(w), 20 + 14.8 * math.sin(w), 1.1), bg, 1, 0.5)
        K.form(K.ellipse(80, 20, 2.6), go, kante=1)
        K.glut(K.ellipse(80, 20, 1.3), bg, 2)
        K.glut(K.blitz(70, 37, 66, 46, 4, 1.6, 1.2) | K.blitz(90, 37, 94, 46, 4, 1.6, 1.2), bg, 2)
        self.Ko.form(self.Ko.alles(), ss, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 8), go, kante=2)
        self.Ku.form(self.Ku.alles(), ss)
        # Arme
        aermel(A, ss, ton=-0.14)
        A.schuppen(A.rechteck(-1, 14, 65, 32), ss, 8, 6, spitz=True, ton=-0.04)
        schulter(A, ss, go, lagen=3, hoehe=7, b=22, tief=5)
        self.wolke(A, AA - 3, 5, 1.0, wo, 1)
        self.wolke(A, AA + 7, 11, 0.7, wo, -1)
        A.glut(A.blitz(AA + 2, 10, AA - 2, 24, 4, 2.4, 1.2, 3), bg, 2, 0.5)
        stulpe(A, ss, go, y0=30, y1=43, tief=-6, handschuh=M["dunkelleder"])
        A.glut(A.poly((AA + 2, 28), (AA - 2.4, 35), (AA, 35), (AA - 2, 42), (AA + 3, 34), (AA + 0.6, 34)), bg, 2, 0.5)
        arm_oben(self.Ao, ss, go)
        self.Au.form(self.Au.alles(), M["dunkelleder"])

    def beine(self):
        H, L = self.H, self.L
        ss, go, wo, bl, bg = M["sturmstahl"], M["gold"], M["wolke"], M["blitz"], M["blitzgelb"]
        platte_rundum(H, ss, 26, 48, offen="u")
        guertel(H, go, None, 29, 34)
        H.form(H.ellipse(32, 31.5, 4.6), go, kante=2, relief=1.3)
        H.glut(H.stern(32, 31.5, 3, 1.2, 4), bg, 1)
        hose(L, M["frosttuch"], ton=-0.15)
        schenkel(L, ss, go, 0, 20, lagen=3)
        self.wolke(L, AA - 2, 8, 0.8, wo, 1)
        L.schuppen(L.rechteck(33, 0, 63, 22), ss, 8, 6, spitz=True, ton=-0.04)
        knie(L, ss, go, 25, 7, "schild")
        L.glut(L.poly((AV + 1.6, 21), (AV - 2, 26), (AV, 26), (AV - 1.4, 30.5), (AV + 2.4, 25), (AV + 0.4, 25)), bg, 2, 0.5)
        schienbein(L, ss, go, 35)
        L.glut(L.blitz(AH - 3, 26, AH + 2, 46, 5, 2.4, 1.2, 8), bl, 2, 0.4)

    def schuhe(self):
        S = self.S
        ss, go, wo, bl, bg = M["sturmstahl"], M["gold"], M["wolke"], M["blitz"], M["blitzgelb"]
        stiefel(S, ss, M["schwarzeisen"], None, y0=28, stulpe=go, stulpe_h=3, kappe=ss, spitz=5)
        S.form(S.poly((AV, 27), (AV + 4, 31), (AV + 3, 41), (AV, 44), (AV - 3, 41), (AV - 4, 31)), ss, kante=2, rund=1, ton=0.08)
        S.glut(S.poly((AV + 1.6, 29), (AV - 2, 35), (AV, 35), (AV - 1.4, 41), (AV + 2.4, 34), (AV + 0.4, 34)), bg, 2, 0.5)
        for k in range(3):
            S.form(S.poly((AA + 6, 43 - 2.6 * k), (AA - 6 + k, 34 - 3.2 * k + 2), (AA - 8 + k, 38 - 3 * k + 2), (AA - 1, 44 - 2.2 * k)), wo if k != 1 else go, kante=1, relief=1.3)
        S.zier(S.rechteck(-1, 44, 65, 46), go)
        S.form(S.poly((AH - 5, 45), (AH, 34), (AH + 5, 45)), ss, kante=2)
        sohle_flaeche(self.Su, M["schwarzeisen"])
        self.Su.glut(self.Su.stern(8, 8, 5, 2, 4), bg, 2)

    def schwinge(self, w=48, h=40, n=5):
        f = Flaeche(w, h, samen=self.samen)
        ss, go, wo = M["sturmstahl"], M["gold"], M["wolke"]
        for k in range(n):
            t = k / (n - 1)
            y0 = 30 - 18 * t * 0.6
            x1, y1 = w - 4 - 9 * k * 0.9, 36 - k * 1.0
            # Federn von unten nach oben laenger
            lx = 20 + 26 * t
            ly = 34 - 32 * t
            q = f.poly((2, 22 + 8 * (1 - t)), (6, 14 + 10 * (1 - t)), (lx * 0.75, ly + 2), (lx, ly), (lx - 1, ly + 5), (lx * 0.7, ly + 9), (6, 27 + 6 * (1 - t)))
            f.form(q, ss if k % 2 else wo, kante=2, aussen=True, ton=0.05 * k - 0.1)
            f.mal(f.linie([(5, 21 + 9 * (1 - t)), (lx - 2, ly + 3)], 0.9) & q, 0.7)
        f.form(f.poly((0, 18), (6, 10), (16, 8), (12, 18), (6, 28), (0, 34)), go, kante=2, aussen=True)
        return f

    def zier_brust(self, m):
        ss, go, bg = M["sturmstahl"], M["gold"], M["blitzgelb"]
        m.kasten((12.2, 11.4, 4.6), (16.4, 15.0, 11.4), ss, rot=(0, 0, -18), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((12.0, 11.0, 4.4), (16.6, 11.9, 11.6), go, rot=(0, 0, -18), um=(12.2, 14, 8), sym=True)
        for i in range(8):
            a = math.radians(45 * i)
            m.kasten((8 + 5.4 * math.cos(a) - 0.9, 8.6 + 5.4 * math.sin(a) - 0.9, 11.2), (8 + 5.4 * math.cos(a) + 0.9, 8.6 + 5.4 * math.sin(a) + 0.9, 12.4), go, rot=(0, 0, 45 * i))
        b = Flaeche(20, 32, samen=self.samen)
        q = b.poly((13, 1), (3, 17), (9, 17), (4, 31), (18, 13), (11.4, 13), (17, 1))
        b.form(b.dick(q, 1), go, kante=1, relief=1.3)
        b.glut(q, bg, 1, 0.3)
        m.blatt(b, (8, 8.8, 4.9), 5, 8, licht=15)

    def zier_schuhe(self, m):
        ss, go, wo = M["sturmstahl"], M["gold"], M["wolke"]
        for k in range(3):
            m.strecke((13.2, 2.8 + k * 0.6, 8.8), (14.2 + 0.2 * k, 4.6 + k * 1.6, 12.6 - k * 0.8), 1.3 - 0.15 * k, wo if k != 1 else go, b1=0.4, sym=True)

    def helm(self, m):
        ss, go, wo, bl, bg = M["sturmstahl"], M["gold"], M["wolke"], M["blitz"], M["blitzgelb"]
        f = helmstreifen(self.samen)
        helm_grund(f, ss)
        for x in (20, 100):
            sp = 1 if x == 20 else -1
            self.wolke(f, x - sp * 4, 10, 1.3, wo, sp)
            self.wolke(f, x + sp * 2, 22, 1.0, wo, -sp)
            f.glut(f.blitz(x + sp * 10, 4, x + sp * 8, 34, 6, 3, 1.3, x), bg, 2, 0.4)
        f.schuppen(f.rechteck(120, 18, 160, 41), ss, 8, 6, spitz=True)
        f.form(f.ellipse(140, 12, 9), go, kante=2, relief=1.2)
        f.form(f.ellipse(140, 12, 7), ss, kante=1, ton=-0.1)
        f.glut(f.spirale(140, 12, 0.8, 6, 2, 1.2), bl, 2, 0.4)
        # Front: Y-Visier
        vis = f.poly((44, 17), (57, 20), (60, 23), (63, 20), (76, 17), (76, 22), (66, 26), (64, 41), (56, 41), (54, 26), (44, 22))
        f.form(f.poly((41, 0), (79, 0), (79, 41), (41, 41)), ss, kante=3, offen="u", ton=0.03)
        f.form(f.dick(vis, 2), go, kante=1, relief=1.4, offen="u")
        f.setz(vis, M["dunkel"].ton(1))
        for s in (-1, 1):
            f.glut(f.poly((60 + s * 5, 20.6), (60 + s * 14, 18.6), (60 + s * 14, 21), (60 + s * 6, 23.4)), bl, 2, 0.5)
        f.form(f.poly((60, 0), (64, 4), (62.6, 17), (60, 20), (57.4, 17), (56, 4)), go, kante=2, relief=1.2)
        for y in (30, 34):
            f.sym(f.rechteck(46, y, 52, y + 1.4), 60, M["dunkel"], kante=1, umriss=False, schatten=False)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ss, kante=3, rund=1.4)
        o.form(o.rechteck(16, 0, 24, 40), go, kante=2, offen="ou")
        o.glut(o.poly((21, 6), (17.5, 20), (19.6, 20), (18, 34), (22.6, 18), (20.4, 18)), bg, 2)
        m.schale(f, o, M["futter"])
        # Augen
        m.kasten((8.8, 8.0, 2.85), (11.4, 8.5, 3.1), bl, rot=(0, 0, 12), sym=True)
        # Brauenbogen und Wangen
        m.strecke((8.2, 9.2, 2.2), (13.2, 10.6, 2.4), 1.3, go, sym=True)
        m.kasten((7.1, 8.6, 1.5), (8.9, 13.6, 3.0), go, kante=1)
        m.kasten((8.9, 2.4, 2.3), (12.9, 7.2, 3.1), ss, rot=(0, -8, 0), um=(12.9, 5, 2.7), sym=True, kante=2)
        m.kasten((12.4, 2.4, 2.4), (13.6, 8.0, 6.4), ss, sym=True, kante=2)
        m.kasten((12.3, 2.0, 2.3), (13.8, 3.0, 6.6), go, sym=True)
        # Kuppel
        m.kasten((3.6, 12.9, 3.6), (12.4, 14, 12.4), ss, kante=2)
        m.kasten((5, 13.8, 4.6), (11, 14.8, 11.8), ss, kante=2, ton=0.04)
        # Kamm: Blitzgrat
        for k, (z, h) in enumerate(((3.6, 2.6), (5.8, 4.0), (8.0, 5.0), (10.2, 4.4), (12.2, 3.0))):
            m.kasten((7.4, 13.6, z - 0.9), (8.6, 13.6 + h, z + 0.9), go if k % 2 == 0 else ss, rot=(26 + 4 * k, 0, 0), um=(8, 13.6, z), kante=1)
        m.kasten((7.75, 14.4, 4), (8.25, 17.0, 12.6), bg, rot=(-4, 0, 0))
        # Schwingen
        sw = self.schwinge()
        m.blatt(sw, (17.6, 13.0, 9.6), 10, 8.6, rot=(0, 26, 12), um=(13, 10, 8), sym=True)
        m.blatt(sw, (17.2, 12.0, 10.0), 8.6, 7.4, rot=(0, 38, 2), um=(13, 10, 8.4), sym=True)
        m.kasten((13.0, 8.2, 6.0), (14.4, 12.0, 10.0), go, rot=(45, 0, 0), sym=True, kante=2)
        m.kasten((14.2, 9.2, 7.0), (14.9, 11.0, 9.0), bg, rot=(45, 0, 0), sym=True)
        # Blitze ueber dem Haupt
        for pts in ([(10.6, 14.6, 7), (12.0, 16.8, 6.8), (11.0, 18.0, 7), (12.6, 21.0, 6.8)],):
            for a, b in zip(pts[:-1], pts[1:]):
                m.strecke(a, b, 0.45, bg, sym=True)


class StilleSporen(Satz):
    """Sporen des stillen Kapitaens: nur die Stiefel."""
    akzent = "#63e2ff"

    def schuhe(self):
        S = self.S
        le, si, pl, hu = M["fechtschwarz"], M["silber"], M["plasma"], M["huelle"]
        stiefel(S, le, M["dunkelstahl"], None, y0=20)
        # breite Stulpe, nachtblau gefuettert
        S.form(S.poly((-32, 22), (AA, 17), (17, 22), (AV, 18), (32, 22), (AI, 24), (AH, 22), (65, 20), (96, 22), (96, 30), (AH, 31), (AI, 32), (AV, 31), (AA, 33), (-32, 30)), M["anzug"], kante=2, aussen=True, rund=0.8)
        S.zier(S.linie([(-32, 30), (AA, 33), (16, 30.5), (AV, 31), (AI, 32), (AH, 31), (96, 30)], 1.8), si)
        S.glut(S.linie([(-32, 26), (AA, 28.5), (16, 26.5), (AV, 26.5), (AI, 28), (AH, 26.5), (96, 26)], 0.9), pl, 1, 0.4)
        # Schaftstreifen und Schnallen
        S.form(S.poly((AV - 3, 33), (AV + 3, 33), (AV + 2, 42), (AV - 2, 42)), hu, kante=2)
        S.glut(S.rechteck(AV - 0.6, 34, AV + 0.6, 41), pl, 2, 0.5)
        for y in (36, 41):
            riemen(S, [(-2, y), (66, y)], M["dunkelleder"], 2.4)
        S.form(S.rechteck(AA - 3, 34, AA + 3, 38), si, kante=1, relief=1.4)
        S.form(S.rechteck(AA - 1.2, 35, AA + 1.2, 37), le, kante=1, schatten=False)
        # Kappe, Absatz
        S.form(S.poly((AV - 9, 47), (AV - 7, 42), (AV, 39.5), (AV + 7, 42), (AV + 9, 47)), si, kante=2, rund=1)
        S.form(S.rechteck(AH - 6, 43, AH + 6, 47), si, kante=1)
        # Sporenrad an der Ferse
        S.form(S.rechteck(AH - 1.2, 37, AH + 1.2, 43), si, kante=1)
        S.form(S.stern(AH, 37, 5.4, 2.4, 8), si, kante=1, relief=1.4)
        S.glut(S.ellipse(AH, 37, 1.6), pl, 2)
        S.form(S.poly((AA - 0.6, 24), (AA + 2.6, 21), (AA, 19), (AA - 2.6, 21)), si, kante=1)
        sohle_flaeche(self.Su, M["dunkelstahl"])

    def zier_schuhe(self, m):
        si, pl, le = M["silber"], M["plasma"], M["anzug"]
        r = dict(rot=(0, -8, 0), um=(11, 4, 8))
        m.kasten((8.4, 5.4, 6.2), (13.6, 7.6, 11.6), le, sym=True, ohne="up down", kante=2, **r)
        m.kasten((8.4, 5.2, 6.2), (13.6, 5.6, 11.6), si, sym=True, **r)
        m.kasten((10.6, 2.0, 11.2), (11.4, 2.8, 13.6), si, sym=True, **r)
        for i in range(4):
            m.kasten((10.8, 0.6, 14.0), (11.2, 4.2, 14.8), si, sym=True, rot=(45 * i, -8, 0), um=(11, 2.4, 14.4))
        m.kasten((10.6, 1.9, 13.9), (11.4, 2.9, 14.9), pl, sym=True, rot=(45, 0, 0))


SAETZE = {"pilgerkluft": Pilgerkluft, "kesselflicker": Kesselflicker, "nachtfalter": Nachtfalter, "fechterzunft": Fechterzunft,
          "sturmrufer": Sturmrufer, "stille_sporen_schuhe": StilleSporen}
