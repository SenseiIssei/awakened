# -*- coding: utf-8 -*-
"""Saetze: Sternenwrack und Ertrunkene Stadt."""
from ruestung_basis import *


class Sternentreiber(Satz):
    akzent = "#63e2ff"

    def brust(self):
        K, A = self.K, self.A
        an, hu, pl, si = M["anzug"], M["huelle"], M["plasma"], M["stahl"]
        platte_rundum(K, an)
        K.steppung(K.rechteck(0, 4, 16, 40) | K.rechteck(48, 4, 64, 40), an, 6, ton=-0.04)
        # vorn: Druckweste
        K.sym(K.poly((17, 2), (27, 2), (29, 8), (29, 27), (19, 25), (17, 18)), KV, hu, kante=2, rund=1.2)
        K.sym(K.rechteck(19, 20, 27, 22), KV, hu, kante=1, ton=-0.15)
        bauchschienen(K, hu, None, y0=27, n=3, hoehe=5, b=12, tief=2)
        for y in (30, 35):
            K.glut(K.rechteck(30, y, 34, y + 1), pl, 2, 0.5)
        # Gurte
        for x in (22,):
            q = K.linie([(x, -1), (x + 2, 10), (32, 17)], 4)
            K.sym(q, KV, M["dunkelleder"], kante=1)
            K.sym(K.rechteck(x - 2, 5, x + 4, 9), KV, si, kante=1, relief=1.4)
        # Reaktor
        K.form(K.ellipse(32, 15.5, 8.2), si, kante=2, relief=1.2)
        K.form(K.ellipse(32, 15.5, 6.2), hu, kante=1, ton=-0.2, schatten=False)
        K.glut(K.ring(32, 15.5, 5.2, 1.4), pl, 2)
        K.glut(K.ellipse(32, 15.5, 2.2), pl, 2)
        for a in range(6):
            w = math.radians(a * 60 + 30)
            K.niete(31.5 + 7 * math.cos(w), 15 + 7 * math.sin(w), si)
        guertel(K, M["dunkelleder"], si, 41, 46, nieten=si)
        # Ruecken: zwei Triebwerke
        K.form(K.poly((76, 0), (84, 0), (83, 38), (77, 38)), hu, kante=2, offen="o")
        for y in range(4, 36, 6):
            K.form(K.rechteck(77.5, y, 82.5, y + 3), si, kante=1, relief=1.0)
        for s in (-1, 1):
            cx = 80 + s * 8.5
            K.form(K.poly((cx - 5, 6), (cx - 3, 2), (cx + 3, 2), (cx + 5, 6), (cx + 5, 26), (cx - 5, 26)), si, kante=3, rund=1.4)
            K.form(K.rechteck(cx - 5.4, 9, cx + 5.4, 12), hu, kante=1)
            K.glut(K.rechteck(cx - 3, 10, cx + 3, 11), pl, 1, 0.4)
            K.form(K.rechteck(cx - 5.4, 19, cx + 5.4, 22), M["warn"], kante=1)
            K.form(K.poly((cx - 4, 26), (cx + 4, 26), (cx + 6.4, 33), (cx - 6.4, 33)), hu, kante=2)
            K.glut(K.poly((cx - 4.6, 34), (cx + 4.6, 34), (cx + 2.2, 41), (cx, 47), (cx - 2.2, 41)), pl, 2, 0.5)
        self.Ko.form(self.Ko.alles(), an, kante=2, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), M["stahl"], kante=2)
        self.Ku.form(self.Ku.alles(), an)
        # Arme
        aermel(A, an)
        for y in (22, 25):
            A.gravur(A.rechteck(-1, y, 65, y + 1))
        A.glut(A.rechteck(AA - 1, 18, AA + 1, 30), pl, 2, 0.5)
        schulter(A, hu, si, lagen=2, hoehe=9, b=20, tief=4)
        A.glut(A.stern(AA, 8.5, 5.2, 1.7, 4), pl, 2, 0.5)
        stulpe(A, hu, si, y0=30, y1=43, tief=-5, handschuh=M["dunkelleder"])
        A.glut(A.rechteck(AA - 3, 33, AA + 3, 34) | A.rechteck(AA - 2, 36, AA + 2, 37) | A.rechteck(AA - 1, 39, AA + 1, 40), pl, 1, 0.5)
        A.form(A.rechteck(20, 33, 28, 40), M["dunkelstahl"], kante=1)
        A.glut(A.rechteck(21, 34, 27, 36), pl, 1, 0.3)
        arm_oben(self.Ao, hu, si)
        self.Au.form(self.Au.alles(), M["dunkelleder"])

    def beine(self):
        H, L = self.H, self.L
        an, hu, pl, si = M["anzug"], M["huelle"], M["plasma"], M["stahl"]
        platte_rundum(H, an, 26, 48, offen="u")
        guertel(H, M["dunkelleder"], si, 30, 36, nieten=si)
        H.sym(H.rechteck(18, 35, 25, 44), KV, hu, kante=2)
        hose(L, an)
        L.steppung(L.rechteck(32, 2, 48, 20), an, 6, ton=-0.04)
        L.glut(L.rechteck(AA - 0.6, 3, AA + 0.6, 44), pl, 2, 0.5)
        schenkel(L, hu, None, 4, 17)
        riemen(L, [(-2, 19), (66, 19)], M["dunkelleder"], 3)
        knie(L, hu, si, 25, 6, "rund")
        L.glut(L.rechteck(AV - 2, 24, AV + 2, 25) | L.rechteck(AV - 2, 26, AV + 2, 27), pl, 2)
        schienbein(L, hu, si, 34)
        # Schwebedruesen an der Wade
        L.form(L.rechteck(AH - 5, 18, AH + 5, 30), si, kante=2, rund=1)
        L.form(L.poly((AH - 5, 30), (AH + 5, 30), (AH + 6, 34), (AH - 6, 34)), hu)
        L.glut(L.poly((AH - 4, 35), (AH + 4, 35), (AH, 43)), pl, 2)

    def schuhe(self):
        S = self.S
        hu, pl, si = M["huelle"], M["plasma"], M["stahl"]
        stiefel(S, M["anzug"], M["dunkelstahl"], None, y0=29, stulpe=hu, kappe=si, stulpe_h=4, spitz=3)
        S.form(S.rechteck(AV - 4, 31, AV + 4, 39), hu, kante=2)
        for y in (33, 36):
            S.glut(S.rechteck(AV - 2, y, AV + 2, y + 1), pl, 1, 0.4)
        S.form(S.rechteck(AH - 6, 31, AH + 6, 38), si, kante=2, rund=1)
        S.form(S.poly((AH - 5, 38), (AH + 5, 38), (AH + 6.5, 42), (AH - 6.5, 42)), hu)
        S.glut(S.poly((AH - 4, 43), (AH + 4, 43), (AH, 48)), pl, 2)
        S.glut(S.rechteck(-1, 45, 65, 46), pl, 1, 0.4)
        S.form(S.ellipse(AA, 36, 4.6), si, kante=1, relief=1.3)
        S.glut(S.ellipse(AA, 36, 2.6), pl, 1)
        sohle_flaeche(self.Su, M["dunkelstahl"])
        self.Su.glut(self.Su.ellipse(8, 8, 4), pl, 2)

    def zier_brust(self, m):
        for s in (5.6, 10.4):
            m.kasten((s - 1.5, 5.5, 10.4), (s + 1.5, 13, 12.6), M["stahl"], kante=2)
            m.kasten((s - 1.8, 10.5, 10.3), (s + 1.8, 11.4, 12.9), M["huelle"])
            m.kasten((s - 1.8, 4.2, 10.2), (s + 1.8, 5.5, 12.9), M["huelle"])
            m.kasten((s - 1.2, 2.2, 10.9), (s + 1.2, 4.2, 12.2), M["plasma"])
        m.kasten((6.4, 8.2, 4.8), (9.6, 11.4, 5.4), M["stahl"], rot=(0, 0, 45))
        m.kasten((7, 8.8, 4.6), (9, 10.8, 5.2), M["plasma"])

    def zier_schuhe(self, m):
        m.kasten((9.8, 0.6, 11.2), (12.2, 2.8, 12.4), M["huelle"], sym=True, rot=(0, -8, 0), um=(11, 4, 8))
        m.kasten((10.2, 0.2, 12.2), (11.8, 2.2, 13.0), M["plasma"], sym=True, rot=(0, -8, 0), um=(11, 4, 8))

    def helm(self, m):
        hu, si, pl, an = M["huelle"], M["stahl"], M["plasma"], M["anzug"]
        f = helmstreifen(self.samen)
        helm_grund(f, hu)
        # Panelfugen
        for x in (20, 100):
            f.gravur(f.rechteck(x, 0, x + 1, 40))
        f.gravur(f.rechteck(0, 30, 160, 31))
        f.form(f.rechteck(-1, 33, 161, 41), an, kante=2, offen="u")
        for s in (40, 80):
            f.form(f.rechteck(s - 5, 8, s + 5, 30), si, kante=2)
        # Visierrahmen
        f.form(f.poly((42, 11), (48, 7), (72, 7), (78, 11), (78, 27), (70, 32), (50, 32), (42, 27)), si, kante=2, relief=1.2)
        f.form(f.rechteck(128, 8, 152, 28), si, kante=2)
        f.form(f.rechteck(131, 11, 149, 25), an, kante=1, ton=-0.1)
        for y in (13, 17, 21):
            f.fein(f.rechteck(133, y, 147, y + 1), hu, 1)
        for x in (22, 98):
            f.form(f.ellipse(x, 18, 7), si)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), hu, kante=3, rund=1)
        o.form(o.rechteck(15, 0, 25, 40), si, kante=2, offen="ou")
        o.glut(o.rechteck(19, 6, 21, 34), pl, 2)
        m.schale(f, o, M["futter"])
        # gewoelbtes Visierglas
        def glas(g, r):
            g.form(g.alles(), pl, kante=1, ton=-0.22, verlauf=-0.3, stil="glatt")
            w, h = g.w, g.h
            if r == "north":
                g.misch(g.poly((3, 0), (9, 0), (3, h), (-3, h)), (1, 1, 1), 0.55)
                g.misch(g.poly((11, 0), (13, 0), (7, h), (5, h)), (1, 1, 1), 0.4)
        m.kasten((4.2, 6, 2.3), (11.8, 10.6, 3.0), M["dunkelstahl"], bilder={}, zier=None)
        m.kasten((4.6, 6.3, 2.0), (11.4, 10.3, 2.4), glas, licht=13)
        m.kasten((5.4, 5.2, 2.2), (10.6, 6.0, 3.0), si)
        m.kasten((4.4, 10.5, 2.2), (11.6, 11.3, 3.0), si)
        # Kuppel
        m.kasten((3.8, 13, 3.8), (12.2, 13.7, 12.2), hu, kante=2)
        m.kasten((6.8, 13.2, 2.6), (9.2, 14.5, 12.6), si, kante=2)
        m.kasten((7.5, 14.3, 4), (8.5, 14.8, 11.4), pl)
        # Ohrkapseln
        m.kasten((13, 5.8, 5.8), (14.3, 10.2, 10.2), si, sym=True, kante=2)
        m.kasten((13, 6.4, 6.4), (14.6, 9.6, 9.6), hu, rot=(45, 0, 0), sym=True)
        m.kasten((14.2, 7.1, 7.1), (14.9, 8.9, 8.9), pl, sym=True)
        # Leitfluegel
        def flosse(g, r):
            g.form(g.alles(), hu, kante=1)
            if g.w > 10 and g.h > 6:
                g.form(g.rechteck(0, g.h - 4, g.w, g.h), M["warn"], kante=1, schatten=False)
        m.kasten((14.0, 8.4, 9.4), (14.5, 12.6, 16.6), flosse, rot=(24, -14, 0), um=(14.2, 9, 9.5), sym=True)
        m.kasten((14.0, 6.2, 9.6), (14.5, 8.2, 14.0), si, rot=(8, -12, 0), um=(14.2, 7, 9.6), sym=True)
        # Antenne und Heckduese
        m.strecke((14.2, 10, 7.6), (15.2, 17.5, 8.6), 0.4, si)
        m.kasten((14.85, 17.2, 8.2), (15.65, 18.0, 9.0), pl)
        m.kasten((5.8, 5.6, 13), (10.2, 10.4, 14.4), si, kante=2)
        m.kasten((6.6, 6.4, 14.4), (9.4, 9.6, 15.4), hu)
        m.kasten((7.1, 6.9, 15.2), (8.9, 9.1, 16), pl)


class Huellenbrecher(Satz):
    akzent = "#4fb8ff"

    def brust(self):
        K, A = self.K, self.A
        hu, st, pl, wa, ds = M["huelle"], M["stahl"], M["plasma"], M["warn"], M["dunkelstahl"]
        platte_rundum(K, ds)
        # Seiten: Schottplatten
        for x0 in (0, 48):
            for y in (2, 14, 26):
                K.form(K.rechteck(x0 + 1, y, x0 + 15, y + 11), hu, kante=2)
                for dx in (2, 12):
                    K.niete(x0 + dx, y + 1, st); K.niete(x0 + dx, y + 7, st)
        # vorn: ungleich aufgesetzte Rumpfplatten
        K.form(K.poly((17, 1), (31, 3), (31, 21), (24, 24), (17, 20)), hu, kante=3)
        K.form(K.poly((33, 3), (47, 1), (47, 20), (40, 24), (33, 21)), hu, kante=3)
        K.form(K.poly((22, 0), (30, 0), (30, 12), (25, 17), (21, 10)), st, kante=2)
        K.form(K.poly((34, 0), (42, 0), (43, 10), (39, 17), (34, 12)), st, kante=2)
        for (x, y) in ((23, 2), (27, 2), (23, 9), (36, 2), (40, 2), (40, 9)):
            K.niete(x, y, st)
        # Keil in der Mitte (Rammbug)
        K.form(K.poly((32, 1), (36, 6), (35.4, 25), (32, 32), (28.6, 25), (28, 6)), st, kante=3, rund=1.3, ton=0.05)
        K.gravur(K.rechteck(31.5, 6, 32.5, 28))
        K.glut(K.poly((32, 12), (34, 15), (32, 18), (30, 15)), pl, 3)
        # Bauch
        bauchschienen(K, hu, None, y0=27, n=3, hoehe=5, b=13, tief=3)
        K.form(K.poly((32, 25), (35, 28), (32, 36), (29, 28)), st, kante=2)
        # Riss mit Plasma
        r = K.linie([(18, 10), (21, 14), (19.5, 18), (23, 23), (22, 28), (25, 34)], 1.2)
        K.glut(r, pl, 2, 0.6)
        r = K.linie([(45, 24), (42, 28), (43, 32), (40, 37)], 1.0)
        K.glut(r, pl, 2, 0.5)
        # Warnstreifen als Guertel
        K.form(K.rechteck(-1, 41, 97, 46), wa, kante=1)
        st_m = K.rechteck(-1, 42, 97, 45) & (((K.X + K.Y) % 8) < 4)
        K.setz(st_m, M["dunkelstahl"].ton(2))
        K.form(K.rechteck(26, 39, 38, 47), st, kante=2)
        K.form(K.rechteck(29, 41, 35, 45), hu, kante=1, ton=-0.1, schatten=False)
        K.glut(K.rechteck(30, 42, 34, 44), pl, 1, 0.4)
        # Ruecken: Schottluke mit Handrad
        K.form(K.poly((67, 3), (93, 3), (95, 8), (95, 36), (92, 40), (68, 40), (65, 36), (65, 8)), hu, kante=3)
        K.form(K.ellipse(80, 21, 13, 14), st, kante=2)
        K.form(K.ellipse(80, 21, 11, 12), ds, kante=2, ton=0.02)
        for a in range(8):
            w = math.radians(a * 45 + 22)
            K.niete(79 + 12 * math.cos(w), 20 + 13 * math.sin(w), st)
        K.form(K.ring(80, 21, 7.2, 2.2), M["rost"], kante=1, relief=1.5)
        K.form(K.linie([(74, 17), (86, 25)], 1.8) | K.linie([(86, 17), (74, 25)], 1.8) | K.linie([(80, 14), (80, 28)], 1.8), M["rost"], kante=1)
        K.form(K.ellipse(80, 21, 2.6), st, kante=1)
        K.glut(K.ellipse(80, 21, 1.1), pl, 2)
        self.Ko.form(self.Ko.alles(), hu, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 13, 4, 9), st, kante=2)
        self.Ku.form(self.Ku.alles(), ds)
        # Arme: schwere Stufenplatten
        aermel(A, ds)
        A.kette(A.rechteck(-1, 14, 65, 30), M["eisen"], ton=-0.15)
        schulter(A, hu, st, lagen=2, hoehe=11, b=24, tief=3, spitz=True, nieten=st)
        A.form(A.poly((AA - 8, -2), (AA + 8, -2), (AA + 5, 10), (AA, 14), (AA - 5, 10)), st, kante=3, offen="o", rund=1)
        A.glut(A.rechteck(AA - 0.6, 2, AA + 0.6, 10), pl, 2)
        stulpe(A, hu, st, y0=28, y1=45, tief=-4, handschuh=ds, nieten=st)
        A.form(A.poly((AA - 6, 28), (AA + 6, 28), (AA + 4, 42), (AA - 4, 42)), st, kante=2)
        wm = A.rechteck(AA - 4, 30, AA + 4, 34) & (((A.X + A.Y) % 6) < 3)
        A.setz(A.rechteck(AA - 4, 30, AA + 4, 34), wa.ton(5)); A.setz(wm, ds.ton(1))
        arm_oben(self.Ao, hu, st)
        self.Au.form(self.Au.alles(), ds)

    def beine(self):
        H, L = self.H, self.L
        hu, st, pl, wa, ds = M["huelle"], M["stahl"], M["plasma"], M["warn"], M["dunkelstahl"]
        platte_rundum(H, ds, 26, 48, offen="u")
        H.form(H.rechteck(-1, 30, 97, 36), wa, kante=1)
        H.setz(H.rechteck(-1, 31, 97, 35) & (((H.X + H.Y) % 8) < 4), ds.ton(2))
        H.form(H.rechteck(26, 28, 38, 38), st, kante=2)
        H.glut(H.rechteck(30, 31, 34, 35), pl, 2)
        hose(L, ds)
        L.kette(L.rechteck(-1, 0, 65, 48), M["eisen"], ton=-0.18)
        schenkel(L, hu, st, 1, 20, nieten=st, lagen=2)
        L.form(L.poly((AH - 8, 2), (AH + 8, 2), (AH + 6, 18), (AH - 6, 18)), hu, kante=2)
        knie(L, st, hu, 24, 7, "schild")
        L.glut(L.rechteck(AV - 0.7, 21, AV + 0.7, 27), pl, 2)
        schienbein(L, hu, st, 33)
        L.glut(L.linie([(3, 22), (6, 27), (5, 32), (9, 38)], 1.1), pl, 2)

    def schuhe(self):
        S = self.S
        hu, st, pl, wa, ds = M["huelle"], M["stahl"], M["plasma"], M["warn"], M["dunkelstahl"]
        stiefel(S, hu, ds, None, y0=28, stulpe=st, kappe=st, stulpe_h=4, spitz=4)
        S.form(S.poly((AV, 27), (AV + 4, 32), (AV + 2.5, 42), (AV, 45), (AV - 2.5, 42), (AV - 4, 32)), st, kante=2, rund=1)
        S.setz(S.rechteck(-1, 43, 65, 46), wa.ton(5))
        S.setz(S.rechteck(-1, 43, 65, 46) & (((S.X + S.Y) % 8) < 4), ds.ton(1))
        S.form(S.poly((AV - 9, 48), (AV - 8, 42), (AV, 38), (AV + 8, 42), (AV + 9, 48)), st, kante=2, offen="u", rund=1)
        S.form(S.rechteck(AA - 5, 33, AA + 5, 41), hu, kante=2)
        for x in (AA - 4, AA + 2):
            S.niete(x, 34, st); S.niete(x, 38, st)
        S.glut(S.linie([(44, 31), (42, 35), (46, 39), (44, 43)], 1.1), pl, 2)
        sohle_flaeche(self.Su, ds)

    def zier_brust(self, m):
        hu, st, pl = M["huelle"], M["stahl"], M["plasma"]
        m.strecke((8, 1.8, 5.2), (8, 13.2, 4.6), 2.0, st, dreh=45)
        m.kasten((7.3, 8.4, 3.5), (8.7, 10.2, 4.6), pl, rot=(0, 0, 45))
        m.kasten((12.2, 11.2, 4.6), (16.2, 14.9, 11.4), hu, rot=(0, 0, -20), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((12.6, 13.6, 7.3), (16.6, 15.6, 8.7), st, rot=(0, 0, -20), um=(12.2, 14, 8), sym=True)

    def helm(self, m):
        hu, st, pl, wa, ds = M["huelle"], M["stahl"], M["plasma"], M["warn"], M["dunkelstahl"]
        f = helmstreifen(self.samen)
        helm_grund(f, hu)
        for x0 in (2, 82):
            f.form(f.rechteck(x0, 3, x0 + 17, 18), hu, kante=2, ton=0.05)
            f.form(f.rechteck(x0 + 19, 3, x0 + 36, 18), hu, kante=2, ton=-0.02)
            f.form(f.rechteck(x0, 20, x0 + 36, 38), hu, kante=2, ton=-0.04)
            for dx in (2, 12, 21, 32):
                f.niete(x0 + dx, 5, st); f.niete(x0 + dx, 13, st)
            f.glut(f.linie([(x0 + 4, 22), (x0 + 9, 26), (x0 + 8, 30), (x0 + 14, 34), (x0 + 13, 38)], 1.1), pl, 2)
        f.form(f.rechteck(123, 4, 157, 36), hu, kante=3)
        f.form(f.rechteck(127, 8, 153, 14), wa, kante=1)
        f.setz(f.rechteck(128, 9, 152, 13) & (((f.X + f.Y) % 8) < 4), ds.ton(1))
        for x in (126, 151):
            f.niete(x, 18, st, True); f.niete(x, 30, st, True)
        # Front
        f.form(f.poly((41, 2), (79, 2), (79, 14), (41, 14)), st, kante=2)
        f.form(f.poly((41, 22), (58, 24), (58, 39), (44, 39), (41, 34)), st, kante=2)
        f.form(f.poly((79, 22), (62, 24), (62, 39), (76, 39), (79, 34)), st, kante=2)
        f.setz(f.poly((42, 15), (78, 15), (78, 21), (62, 23), (58, 23), (42, 21)), M["dunkel"].ton(1))
        for y in (28, 32, 36):
            for s in (46, 50, 69, 73):
                f.fein(f.rechteck(s, y, s + 2, y + 1), M["dunkel"], 1)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), hu, kante=3)
        for x, y in ((3, 3), (34, 3), (3, 34), (34, 34), (3, 18), (34, 18)):
            o.niete(x, y, st, True)
        m.schale(f, o, M["futter"])
        # Sehschlitz
        m.kasten((4.2, 7.75, 2.75), (11.8, 8.55, 3.0), pl)
        # Braue und Rammkeil
        m.kasten((2.5, 9.2, 2.2), (13.5, 11.6, 3.4), st, kante=2)
        m.kasten((2.7, 11.6, 2.5), (13.3, 13.4, 3.4), hu)
        m.kasten((7.1, 2.8, 1.4), (8.9, 9.4, 3.2), st, kante=2, rot=(0, 45, 0), um=(8, 6, 2.8))
        m.kasten((6.9, 8.6, 0.6), (9.1, 15.2, 2.8), st, rot=(0, 45, 0), um=(8, 11, 2.4), kante=2)
        m.kasten((7.2, 12.6, 1.6), (8.8, 15.4, 13.4), st, kante=2)
        m.kasten((7.45, 14.9, 3), (8.55, 15.9, 12.6), hu)
        m.kasten((7.55, 10.2, 0.35), (8.45, 11.6, 0.8), pl, rot=(0, 0, 45))
        # Wangenplatten als Pflugschar
        m.kasten((8.6, 2.6, 1.9), (12.9, 6.6, 2.9), hu, rot=(0, -16, 0), um=(8.6, 5, 2.4), sym=True, kante=2)
        m.kasten((10.2, 1.6, 2.4), (13.4, 4.0, 5.0), st, rot=(0, 0, 8), sym=True)
        # Seitenplatten mit Bolzen
        m.kasten((12.9, 4.4, 4.4), (14.0, 10.6, 11.4), hu, sym=True, kante=2)
        m.kasten((13.8, 5.6, 5.4), (14.6, 9.4, 8.6), st, sym=True, kante=2, rot=(45, 0, 0))
        m.kasten((14.2, 6.9, 6.4), (15.2, 8.1, 7.6), M["rost"], sym=True)
        for (y, z) in ((9.4, 9.8), (4.8, 9.8)):
            m.kasten((13.8, y, z), (14.4, y + 0.9, z + 0.9), st, sym=True)
        # Schultergrate hinten
        m.kasten((4, 3, 12.8), (12, 11, 13.8), hu, kante=2)
        m.kasten((5.4, 12.8, 5), (6.4, 14.2, 12.4), hu, sym=True, rot=(0, 0, 10))
        m.kasten((11.2, 10.4, 12.6), (12.2, 14.2, 14.0), M["rost"], rot=(-20, 0, 0), sym=True)
        m.kasten((11.45, 13.6, 13.3), (11.95, 14.6, 13.8), pl, rot=(-20, 0, 0), um=(11.7, 12.3, 13.3), sym=True)


class Tiefengaenger(Satz):
    akzent = "#5fffd0"

    def brust(self):
        K, A = self.K, self.A
        oe, pa, ko, la, pm, ta = M["oelzeug"], M["patina"], M["koralle"], M["laterne"], M["perlmutt"], M["tang"]
        platte_rundum(K, oe)
        for x in (4, 12, 52, 60):
            l = K.linie([(x, 4), (x + 1, 48)], 1.0)
            K.gravur(l, 0.7, 0.12)
        # Oelrock, vorn ueberlappend
        q = K.poly((16, 0), (36, 0), (38, 20), (37, 48), (16, 48))
        K.form(q, oe, kante=2, offen="ou", ton=0.04)
        K.naht([(35, 3), (36.5, 20), (35.5, 47)], pa, 6)
        for y in (20, 28, 36):
            K.form(K.ellipse(33, y, 2.4), pm, kante=1, relief=1.2)
            K.fein(K.rechteck(32.5, y - 1.5, 33.5, y + 1.5), M["muschel"], 3)
        # Schulterkragen aus Patina
        K.form(K.poly((15, -1), (49, -1), (49, 7), (41, 12), (23, 12), (15, 7)), pa, kante=3, offen="o", rund=1)
        for x in (19, 25, 37, 43):
            K.niete(x, 4, M["messing"], True)
        K.zier(K.linie([(15, 7), (23, 12), (41, 12), (49, 7)], 1.6), M["messing"])
        # Laterne auf der Brust
        K.form(K.ellipse(32, 11, 5.4), M["messing"], kante=2, relief=1.2)
        K.glut(K.ellipse(32, 11, 3.6), la, 4, 0.6)
        K.fein(K.rechteck(31.5, 7, 32.5, 15) | K.rechteck(28, 10.5, 36, 11.5), M["messing"], 3)
        # Seil und Tang
        K.form(K.linie([(17, 34), (26, 39), (36, 38), (47, 33)], 3), M["filz"], kante=1)
        K.mal(K.linie([(17, 34), (26, 39), (36, 38), (47, 33)], 3) & (((K.X - K.Y) % 4) < 1.3), 0.65)
        for (x, y, l) in ((20, 36, 11), (24, 38, 9), (43, 36, 10), (40, 38, 8)):
            K.form(K.poly((x - 1.6, y), (x + 1.6, y), (x + 2, y + l * 0.6), (x, y + l), (x - 2, y + l * 0.6)), ta, kante=1, relief=1.3)
        # Korallenbewuchs rechts unten
        for pts in ([(45, 47), (43, 42), (45, 38)], [(43, 42), (40, 39)], [(47, 45), (48, 40)]):
            K.form(K.linie(pts, 2), ko, kante=1, relief=1.3)
        # Ruecken: Luftflaschen und Anker
        for s in (-1, 1):
            cx = 80 + s * 8
            K.form(K.poly((cx - 5, 7), (cx - 3, 3), (cx + 3, 3), (cx + 5, 7), (cx + 5, 33), (cx + 3, 36), (cx - 3, 36), (cx - 5, 33)), pa, kante=3, rund=1.5)
            K.form(K.rechteck(cx - 5.4, 10, cx + 5.4, 13), M["messing"], kante=1)
            K.form(K.rechteck(cx - 5.4, 27, cx + 5.4, 30), M["messing"], kante=1)
            K.form(K.rechteck(cx - 2, 0, cx + 2, 4), M["messing"], kante=1)
            K.fein(K.ellipse(cx - 1, 20, 1.6), M["koralle"], 5)
        K.form(K.linie([(75, 1), (80, 6), (85, 1)], 2.4), oe, kante=1, ton=-0.1)
        K.form(K.ring(80, 13, 3.2, 1.6) | K.rechteck(79, 15, 81, 40) | K.rechteck(75.5, 18, 84.5, 20) |
               K.bogen(80, 31, 9, 10, 170, 2.6) | K.poly((69, 30), (74, 32), (70, 36)) | K.poly((91, 30), (86, 32), (90, 36)), M["eisen"], kante=1, relief=1.4)
        self.Ko.form(self.Ko.alles(), pa, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 3.5, 8), M["messing"], kante=2)
        self.Ku.form(self.Ku.alles(), oe)
        # Arme
        aermel(A, oe)
        for y in (18, 21, 24, 27):
            A.gravur(A.rechteck(-1, y, 65, y + 1), 0.62, 0.16)
        schulter(A, pa, M["messing"], lagen=2, hoehe=8, b=19, tief=4)
        # Muschel auf der Schulter
        s = A.poly((AA - 6, 4), (AA - 4, 0), (AA, -1), (AA + 4, 0), (AA + 6, 4), (AA + 1.5, 12), (AA - 1.5, 12))
        A.form(s, M["muschel"], kante=2, rund=1)
        for dx in (-3.4, 0, 3.4):
            A.mal(A.linie([(AA, 12), (AA + dx, 1)], 1.0) & s, 0.72)
        stulpe(A, pa, M["messing"], y0=31, y1=42, tief=0, handschuh=M["oelzeug"], spitz=False)
        A.form(A.ellipse(AA, 36, 2.6), pm, kante=1)
        arm_oben(self.Ao, pa, M["messing"])
        self.Au.form(self.Au.alles(), oe)

    def beine(self):
        H, L = self.H, self.L
        oe, pa, ta, me = M["oelzeug"], M["patina"], M["tang"], M["messing"]
        platte_rundum(H, oe, 26, 48, offen="u")
        H.form(H.rechteck(-1, 30, 97, 35), M["filz"], kante=1)
        H.mal(H.rechteck(-1, 30, 97, 35) & (((H.X - H.Y) % 5) < 1.4), 0.65)
        H.form(H.ellipse(32, 32.5, 4), me, kante=1, relief=1.3)
        H.glut(H.ellipse(32, 32.5, 1.6), M["laterne"], 2)
        hose(L, oe)
        # Rockschoss
        L.form(L.poly((-1, -1), (AV + 7, -1), (AV + 5, 17), (AA, 20), (-1, 18)) | L.poly((42, -1), (65, -1), (65, 18), (AH, 20), (44, 17)), oe, kante=2, offen="o", ton=0.06)
        L.naht([(AV + 5, 1), (AV + 3.5, 16)], pa, 6)
        for (x, l) in ((2, 9), (7, 12), (12, 8), (58, 10)):
            L.form(L.poly((x - 1.5, 12), (x + 1.5, 12), (x + 2, 12 + l * 0.6), (x, 12 + l), (x - 2, 12 + l * 0.6)), ta, kante=1, relief=1.3)
        for y in (32, 36, 40):
            L.gravur(L.rechteck(-1, y, 65, y + 1), 0.65, 0.14)
        knie(L, pa, me, 25, 6, "rund")
        L.form(L.ellipse(AV, 25, 2.2), M["perlmutt"], kante=1)

    def schuhe(self):
        S = self.S
        oe, pa, me = M["oelzeug"], M["patina"], M["messing"]
        stiefel(S, oe, M["eisen"], None, y0=26, stulpe=M["oelzeug"], kappe=pa, stulpe_h=6)
        S.form(S.rechteck(-1, 26, 65, 31), oe, kante=2, ton=0.14)
        S.form(S.rechteck(-1, 42, 65, 48), M["eisen"], kante=2, offen="u", ton=-0.05)
        S.form(S.poly((AV - 9, 47), (AV - 8, 41), (AV - 4, 38), (AV + 4, 38), (AV + 8, 41), (AV + 9, 47)), pa, kante=2, rund=1)
        for x in (AV - 6, AV - 1, AV + 4):
            S.niete(x, 43, me)
        for y in (34, 38):
            riemen(S, [(-2, y), (66, y)], M["dunkelleder"], 2.4)
            S.form(S.rechteck(AA - 2, y - 2, AA + 2, y + 2), me, kante=1, relief=1.3)
        S.form(S.linie([(46, 47), (44, 42), (46, 39)], 2) | S.linie([(44, 43), (41, 40)], 2), M["koralle"], kante=1)
        sohle_flaeche(self.Su, M["eisen"])

    def zier_brust(self, m):
        pa, me, la = M["patina"], M["messing"], M["laterne"]
        for s in (5.6, 10.4):
            m.kasten((s - 1.6, 4, 10.4), (s + 1.6, 12.4, 12.8), pa, kante=2)
            m.kasten((s - 1.8, 10, 10.3), (s + 1.8, 10.8, 13.1), me)
            m.kasten((s - 0.6, 12.4, 11.1), (s + 0.6, 13.6, 12.2), me)
        m.kasten((6.6, 9.4, 4.4), (9.4, 12.2, 5.4), me, kante=1)
        m.kasten((7.1, 9.9, 4.1), (8.9, 11.7, 4.6), la)
        m.kasten((12.4, 13.2, 6), (16, 14.9, 10), M["muschel"], rot=(0, 0, -20), um=(12.2, 14, 8), sym=True, kante=1)

    def helm(self, m):
        oe, pa, me, la, ko, ta = M["oelzeug"], M["patina"], M["messing"], M["laterne"], M["koralle"], M["tang"]
        f = helmstreifen(self.samen)
        helm_grund(f, pa)
        f.form(f.rechteck(-1, 34, 161, 41), me, kante=2, offen="u")
        for x in range(4, 160, 12):
            f.niete(x, 36, me, False)
        for x in (0, 40, 80, 120):
            f.form(f.rechteck(x - 3, 0, x + 3, 34), pa, kante=1, ton=0.08)
        # Bullauge vorn: Rahmen und offenes Gesicht
        f.form(f.ellipse(60, 20, 17, 16), me, kante=3, relief=1.2)
        for a in range(10):
            w = math.radians(a * 36)
            f.niete(59 + 15 * math.cos(w), 19 + 14 * math.sin(w), me)
        f.loch(f.ellipse(60, 20, 12.5, 11.5))
        # Seitenaugen
        for x in (20, 100):
            f.form(f.ellipse(x, 18, 11), me, kante=2)
            f.form(f.ellipse(x, 18, 8), M["dunkel"], kante=1, ton=0.1)
            f.glut(f.ellipse(x, 18, 6.6), la, 1, 0.3)
            f.misch(f.poly((x - 5, 22), (x - 1, 14), (x + 1, 14), (x - 3, 22)), (1, 1, 1), 0.5)
            f.fein(f.rechteck(x - 0.6, 10, x + 0.6, 26) | f.rechteck(x - 8, 17.4, x + 8, 18.6), me, 3)
        # Rost und Seepocken hinten
        f.form(f.ellipse(140, 16, 9), me, kante=2)
        f.form(f.ellipse(140, 16, 6.5), pa, kante=2, ton=-0.1)
        for (x, y, r) in ((128, 28, 2.6), (132, 30, 2), (150, 27, 2.4), (30, 30, 2.4), (90, 31, 2.2)):
            f.form(f.ellipse(x, y, r), M["muschel"], kante=1)
            f.fein(f.ellipse(x, y, r * 0.4), M["muschel"], 0)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), pa, kante=3, rund=1)
        o.form(o.ring(20, 20, 13, 3), me, kante=1)
        m.schale(f, o, M["futter"])
        # runde Kuppel
        m.kasten((3.8, 13, 3.8), (12.2, 13.9, 12.2), pa, kante=2)
        m.kasten((5, 13.8, 5), (11, 14.6, 11), pa, kante=2, ton=0.05)
        m.kasten((7, 14.4, 7), (9, 16, 9), me)
        m.kasten((6.2, 15.8, 7.6), (9.8, 16.6, 8.4), me)
        # Bullaugenring vorn (acht Segmente)
        for i in range(8):
            w = 45 * i
            m.kasten((6.45, 10.4, 2.2), (9.55, 11.7, 3.2), me, rot=(0, 0, w), um=(8, 8, 2.7))
        # Gitterstab vor dem Glas
        m.kasten((7.75, 5.2, 2.45), (8.25, 10.8, 2.75), me)
        # Seitenfenster vorstehend
        for i in range(2):
            m.kasten((13, 6.2, 5.8), (14, 11, 10.2), me, rot=(45 * i, 0, 0), um=(13.5, 8.6, 8), sym=True, kante=1)
        m.kasten((13.9, 7.1, 6.5), (14.3, 10.1, 9.5), la, sym=True)
        m.kasten((14.2, 6.6, 7.8), (14.5, 10.6, 8.2), me, sym=True)
        # Halsring
        m.kasten((2.4, 2.4, 2.4), (13.6, 4, 13.6), me, ohne="up down", kante=1)
        m.kasten((2.4, 3.6, 2.4), (13.6, 4.0, 13.6), me, nur=("up",))
        # Leuchte auf der Stirn
        m.kasten((6.8, 12.2, 1.6), (9.2, 14.2, 3.4), me, kante=1)
        m.kasten((7.1, 12.5, 1.2), (8.9, 13.9, 1.7), la)
        # Schlauch nach hinten
        m.kette([(5, 6, 13), (4.4, 6.4, 15), (4.2, 4.5, 16), (4.6, 2, 15.2)], [1.3, 1.3, 1.2], oe)
        m.kasten((4, 5, 12.8), (6.2, 7.4, 13.8), me)
        # Korallen auf dem Kopf
        m.kette([(11.2, 13.6, 9.5), (12.4, 15.8, 9.9), (12.0, 18.2, 10.4)], [1.0, 0.7], ko)
        m.kette([(12.4, 15.6, 9.9), (14.2, 17.0, 9.4)], [0.65], ko)
        m.kette([(11.4, 13.6, 11), (10.8, 16.2, 12)], [0.8], ko)
        m.kette([(12.4, 13.2, 6.6), (14, 14.6, 6.2), (14.6, 16.2, 6.4)], [0.8, 0.55], ko)
        # Tang haengt herab
        t = Flaeche(8, 20, samen=3)
        t.form(t.poly((3, 0), (5, 0), (7, 8), (5, 14), (4, 20), (2, 13), (1, 6)), ta, kante=1, aussen=False)
        m.blatt(t, (3.0, 11, 13.2), 2, 5, rot=(0, 30, 0))
        m.blatt(t, (2.7, 10.6, 10.6), 2, 5, rot=(0, 80, 0))


class Salzkoenig(Satz):
    akzent = "#dff7ff"

    def brust(self):
        K, A = self.K, self.A
        sa, pm, go, ko, ti = M["salz"], M["perlmutt"], M["gold"], M["koralle"], M["oelzeug"]
        platte_rundum(K, ti)
        K.schuppen(K.rechteck(-1, 0, 97, 42), pm, 8, 5, ton=-0.04)
        # Brustplatte aus Salzstein mit Goldrand
        q = K.poly((20, 3), (32, 7), (44, 3), (45, 16), (40, 24), (32, 29), (24, 24), (19, 16))
        K.form(K.dick(q, 2), go, kante=2, relief=1.3)
        K.form(q, sa, kante=2, rund=1)
        # Dreizack
        tz = K.rechteck(31, 12, 33, 27) | K.linie([(27, 10), (27, 15), (32, 18), (37, 15), (37, 10)], 1.8) | K.rechteck(31, 7.5, 33, 14)
        K.form(tz | K.poly((32, 5), (34, 9), (30, 9)) | K.poly((27, 7), (29, 11), (25, 11)) | K.poly((37, 7), (39, 11), (35, 11)), go, kante=1, relief=1.4)
        K.juwel(32, 20, 2.4, pm, go)
        # Perlenketten
        for (dy, n) in ((31, 9), (36, 11)):
            for i in range(n):
                t = -1 + 2 * i / (n - 1)
                x, y = 32 + t * (10 + (dy - 31)), dy + 3 * (1 - t * t)
                K.form(K.ellipse(x, y, 1.5), pm, kante=1, relief=1.3, schatten=False)
        # Schulterkragen: Faecher aus Muschel
        for x0 in (16, 48):
            K.form(K.rechteck(x0 - 4, -1, x0 + 4, 8), M["muschel"], kante=2, offen="o")
        guertel(K, M["gold"], None, 41, 46)
        for x in range(4, 96, 8):
            K.form(K.ellipse(x, 43.5, 1.7), pm if x % 16 else ko, kante=1, schatten=False)
        # Salzkristalle unten rechts
        for (x, y, h, n) in ((45, 41, 12, 3), (42, 41, 8, 2.4), (48, 41, 9, 2.6), (19, 41, 8, 2.4), (16, 41, 11, 3)):
            K.form(K.poly((x - n, y), (x - n, y - h * 0.7), (x, y - h), (x + n, y - h * 0.7), (x + n, y)), sa, kante=2, stil="kristall")
        # Ruecken: Koenigsmantel mit Muschelfaecher
        u = umhang(K, M["oelzeug"].als("samt"), go, b=15.5)
        c = (80, 34)
        for i in range(7):
            a0 = math.radians(-160 + i * 20)
            a1 = math.radians(-140 + i * 20)
            q = K.poly(c, (c[0] + 21 * math.cos(a0), c[1] + 25 * math.sin(a0)), (c[0] + 23 * math.cos((a0 + a1) / 2), c[1] + 27 * math.sin((a0 + a1) / 2)),
                       (c[0] + 21 * math.cos(a1), c[1] + 25 * math.sin(a1))) & K.rechteck(66, 4, 94, 40)
            K.form(q, M["muschel"] if i % 2 else pm, kante=2, rund=0.6)
        K.form(K.ellipse(80, 35, 5), go, kante=2, relief=1.2)
        K.juwel(80, 35, 2.8, pm)
        self.Ko.form(self.Ko.alles(), M["muschel"], kante=2, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), go, kante=2)
        self.Ku.form(self.Ku.alles(), ti)
        # Arme
        A.schuppen(A.rechteck(-1, 0, 65, 48), pm, 8, 5, ton=-0.06)
        # Muschelschulter
        for k in range(3):
            q = bogenband(A, AA, 20 - 2.5 * k, -2, 13 - 4 * k, 5)
            A.form(q, M["muschel"] if k != 1 else pm, kante=2, offen="o", rund=0.6)
            for dx in (-12, -7, -2.5, 2.5, 7, 12):
                A.mal(A.linie([(AA + dx * 0.5, -4), (AA + dx, 18 - 4 * k)], 1.0) & q & (A.Y > 7 - 4 * k), 0.78)
        for dx in (-7, 0, 7):
            h = 9 if dx == 0 else 6
            A.form(A.poly((AA + dx - 2.4, 0), (AA + dx + 2.4, 0), (AA + dx + 2, h * 0.6), (AA + dx, h), (AA + dx - 2, h * 0.6)), sa, kante=2, offen="o", stil="kristall")
        stulpe(A, sa, go, y0=29, y1=43, tief=-5, handschuh=M["oelzeug"])
        A.juwel(AA, 34, 2.4, ko, go)
        arm_oben(self.Ao, M["muschel"], go)
        self.Au.form(self.Au.alles(), ti)

    def beine(self):
        H, L = self.H, self.L
        sa, pm, go, ko, ti = M["salz"], M["perlmutt"], M["gold"], M["koralle"], M["oelzeug"]
        platte_rundum(H, ti, 26, 48, offen="u")
        H.schuppen(H.rechteck(-1, 36, 97, 48), pm, 8, 5)
        guertel(H, go, None, 30, 36)
        for x in range(4, 96, 8):
            H.form(H.ellipse(x, 33, 1.7), pm, kante=1, schatten=False)
        H.juwel(32, 33, 3.2, ko, go)
        L.schuppen(L.rechteck(-1, 0, 65, 48), pm, 8, 5, ton=-0.05)
        L.form(L.poly((AV - 8, -1), (AV + 8, -1), (AV + 7, 18), (AV, 22), (AV - 7, 18)), ti, kante=2, offen="o", stil="samt")
        L.zier(L.linie([(AV - 7, 17.5), (AV, 21.5), (AV + 7, 17.5)], 2), go)
        L.form(L.poly((AV, 4), (AV + 4, 10), (AV, 16), (AV - 4, 10)), go, kante=1)
        L.juwel(AV, 10, 2, pm)
        schenkel_q = bogenband(L, AA, 8, -1, 12, 4)
        L.form(schenkel_q, M["muschel"], kante=2, offen="o", rund=1)
        for dx in (-4, 0, 4):
            L.mal(L.linie([(AA + dx * 0.4, -2), (AA + dx, 14)], 1) & schenkel_q, 0.78)
        knie(L, sa, go, 26, 6, "raute")
        L.juwel(AV, 26, 1.8, ko)
        schienbein(L, sa, go, 34)

    def schuhe(self):
        S = self.S
        sa, pm, go, ko, ti = M["salz"], M["perlmutt"], M["gold"], M["koralle"], M["oelzeug"]
        stiefel(S, ti, M["gold"], None, y0=28, stulpe=go, kappe=sa, stulpe_h=3, spitz=5)
        S.schuppen(S.rechteck(-1, 34, 65, 44) & (S.a > 0), pm, 8, 5)
        S.form(S.poly((AV - 9, 47), (AV - 8, 42), (AV, 37), (AV + 8, 42), (AV + 9, 47)), sa, kante=2)
        S.juwel(AV, 33, 2.6, ko, go)
        for (x, h) in ((AA - 4, 8), (AA, 12), (AA + 4, 8)):
            S.form(S.poly((x - 2.4, 46), (x - 2.4, 46 - h * 0.7), (x, 46 - h), (x + 2.4, 46 - h * 0.7), (x + 2.4, 46)), sa, kante=2, stil="kristall")
        sohle_flaeche(self.Su, go)

    def zier_brust(self, m):
        sa, pm, go = M["salz"], M["perlmutt"], M["gold"]
        K = M["salz"].als("kristall")
        for (dx, z, h) in ((14.0, 6.6, 3.2), (14.8, 8.4, 4.0), (13.6, 9.8, 2.6)):
            m.kristall((dx, 13.0, z), (dx + 1.6, 13.0 + h, z), 1.3, K, sym=True)
        m.kasten((7, 5.4, 4.7), (9, 7.4, 5.4), pm, rot=(0, 0, 45))

    def helm(self, m):
        sa, pm, go, ko = M["salz"].als("kristall"), M["perlmutt"], M["gold"], M["koralle"]
        f = helmstreifen(self.samen)
        # Kettenhaube aus Schuppen
        f.schuppen(f.alles(), pm, 8, 5, ton=-0.05)
        f.loch(f.poly((47, 14), (73, 14), (74, 30), (70, 41), (50, 41), (46, 30)))
        f.zier(f.poly((45, 12), (75, 12), (76, 30), (72, 41), (48, 41), (44, 30)) & ~f.poly((47, 14), (73, 14), (74, 30), (70, 41), (50, 41), (46, 30)), go)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), M["oelzeug"].als("samt"), kante=3, rund=1)
        for i in range(8):
            w = math.radians(i * 45)
            o.mal(o.linie([(20, 20), (20 + 20 * math.cos(w), 20 + 20 * math.sin(w))], 1), 0.75)
        m.schale(f, o, M["futter"])
        # Kronreif
        def reif(g, r):
            g.form(g.alles(), go, kante=1, relief=1.3)
            g.zier(g.rechteck(0, g.h / 2 - 1, g.w, g.h / 2 + 1), go)
            if g.w > 30:
                for x in range(6, g.w - 3, 8):
                    g.form(g.ellipse(x, g.h / 2, 1.8), pm, kante=1, schatten=False)
        m.kasten((2.4, 10, 2.4), (13.6, 12.2, 13.6), reif, ohne="up down")
        m.kasten((2.4, 11.9, 2.4), (13.6, 12.2, 13.6), go, nur=("up",))
        # Salzkristallkranz
        zack = [((8, 2.6), 8.4, 1.9, (0, -0.12)), ((5.3, 2.7), 5.6, 1.5, (-0.1, -0.12)), ((10.7, 2.7), 5.6, 1.5, (0.1, -0.12)),
                ((3, 3.2), 6.8, 1.7, (-0.22, -0.2)), ((13, 3.2), 6.8, 1.7, (0.22, -0.2)),
                ((2.7, 6.4), 4.6, 1.4, (-0.22, 0)), ((13.3, 6.4), 4.6, 1.4, (0.22, 0)),
                ((2.8, 10), 6.0, 1.6, (-0.25, 0.1)), ((13.2, 10), 6.0, 1.6, (0.25, 0.1)),
                ((5, 13.2), 4.6, 1.4, (-0.08, 0.22)), ((11, 13.2), 4.6, 1.4, (0.08, 0.22)), ((8, 13.3), 7.0, 1.7, (0, 0.2))]
        for (x, z), h, b, (nx, nz) in zack:
            m.kristall((x, 11.4, z), (x + nx * h, 11.6 + h, z + nz * h), b, sa)
        # Perle auf der Stirn, Korallenzweige an den Schlaefen
        m.kasten((7.1, 10.0, 1.6), (8.9, 11.8, 2.5), pm, rot=(0, 0, 45), kante=1)
        m.kasten((6.8, 9.8, 2.0), (9.2, 12, 2.5), go)
        m.kette([(13.4, 9.6, 5), (15, 10.6, 4.4), (15.6, 12.8, 4.2), (15.2, 14.6, 4.4)], [0.9, 0.75, 0.55], ko, sym=True)
        m.kette([(15.0, 10.8, 4.4), (16.6, 11.4, 3.6)], [0.6], ko, sym=True)
        m.kette([(15.6, 12.6, 4.2), (16.8, 14.0, 4.8)], [0.5], ko, sym=True)
        # Perlenbehang
        for (y, z) in ((8.9, 4.2), (7.9, 4.0), (6.9, 3.9)):
            m.kasten((13.0, y, z), (13.8, y + 0.8, z + 0.8), pm, sym=True)
        m.kasten((13.0, 5.6, 3.7), (13.9, 6.8, 4.7), ko, sym=True, rot=(45, 0, 0))


SAETZE = {"sternentreiber": Sternentreiber, "huellenbrecher": Huellenbrecher, "tiefengaenger": Tiefengaenger,
          "salzkoenig": Salzkoenig}
