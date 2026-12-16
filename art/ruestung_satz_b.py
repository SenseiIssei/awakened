# -*- coding: utf-8 -*-
"""Saetze: Uhrwerkfestung und Blutkathedrale."""
from ruestung_basis import *


def zifferblatt(f, cx, cy, r, rand, blatt, zeiger, glut, stunden=12, winkel=(300, 60)):
    f.form(f.ellipse(cx, cy, r + 2.2), rand, kante=2, relief=1.3)
    f.form(f.ellipse(cx, cy, r), blatt, kante=1, relief=-0.6, ton=0.14)
    for i in range(stunden):
        w = math.radians(360 * i / stunden)
        a = r - (2.4 if i % 3 == 0 else 1.6)
        f.fein(f.linie([(cx + a * math.cos(w), cy + a * math.sin(w)), (cx + (r - 0.8) * math.cos(w), cy + (r - 0.8) * math.sin(w))],
                       1.3 if i % 3 == 0 else 0.9), zeiger, 1)
    for w, l, b in ((winkel[0], r * 0.55, 1.6), (winkel[1], r * 0.8, 1.1)):
        w = math.radians(w - 90)
        f.fein(f.linie([(cx, cy), (cx + l * math.cos(w), cy + l * math.sin(w))], b), zeiger, 1)
    f.glut(f.ellipse(cx, cy, 1.5), glut, 2)


def rad(f, cx, cy, r, m, zaehne=10, zahn=1.8, loch=0.45, speichen=4, start=0.0, ton=0.0):
    q = f.zahnrad(cx, cy, r, zaehne, zahn, 0, start)
    innen = f.ellipse(cx, cy, r * 0.62) & ~f.ellipse(cx, cy, r * 0.26)
    sp = f.nichts()
    for i in range(speichen):
        w = math.radians(180 * i / speichen + start * 40)
        dx, dy = math.cos(w) * r, math.sin(w) * r
        sp |= f.linie([(cx - dx, cy - dy), (cx + dx, cy + dy)], max(1.4, r * 0.2))
    q = q & ~(innen & ~sp) & ~f.ellipse(cx, cy, r * 0.12)
    f.form(q, m, kante=1, relief=1.5, ton=ton)
    return q


class Taktgeber(Satz):
    akzent = "#ff9a3c"

    def brust(self):
        K, A = self.K, self.A
        ku, me, gl, dl, pe = M["kupfer"], M["messing"], M["ofen"], M["dunkelleder"], M["muschel"]
        platte_rundum(K, dl)
        for x0 in (0, 48):
            K.form(K.rechteck(x0 + 2, 3, x0 + 14, 38), ku, kante=2)
            for y in (8, 16, 24, 32):
                K.gravur(K.rechteck(x0 + 3, y, x0 + 13, y + 1))
            for y in (5, 20, 35):
                K.niete(x0 + 4, y, me); K.niete(x0 + 10, y, me)
        kuerass(K, ku, None, y0=0, y1=34, b=15, ausschnitt=3)
        # Zifferblatt
        zifferblatt(K, 32, 15, 9, me, M["pergament"], M["schwarzeisen"], gl)
        # Pendelkasten
        K.form(K.poly((27, 26), (37, 26), (38, 41), (26, 41)), me, kante=2)
        K.form(K.poly((29, 28), (35, 28), (36, 40), (28, 40)), M["dunkel"], kante=1, schatten=False)
        K.form(K.linie([(32, 28), (33.6, 35)], 1.2), me, kante=1, schatten=False)
        K.glut(K.ellipse(34, 36.5, 2.2), gl, 2)
        rad(K, 22, 28, 5, me, 8)
        rad(K, 43, 30, 5.4, M["bronze"], 9, start=0.3)
        rad(K, 22, 37, 3.6, M["bronze"], 8, zahn=1.3)
        guertel(K, dl, me, 42, 47, nieten=me)
        # Ruecken: grosses Werk
        K.form(K.rechteck(65, 2, 95, 41), ku, kante=3)
        K.form(K.ellipse(80, 20, 14.5, 16), M["dunkel"], kante=2, ton=0.05)
        rad(K, 80, 21, 12, me, 14, zahn=2.2, speichen=4)
        rad(K, 71, 10, 5.4, M["bronze"], 9)
        rad(K, 89, 31, 5.8, M["kupfer"], 9, start=0.2)
        K.form(K.ellipse(80, 21, 3.4), ku, kante=1)
        K.glut(K.ellipse(80, 21, 1.7), gl, 3)
        for (x, y) in ((67, 4), (91, 4), (67, 37), (91, 37)):
            K.niete(x, y, me, True)
        self.Ko.form(self.Ko.alles(), ku, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), me, kante=2)
        self.Ku.form(self.Ku.alles(), dl)
        # Arme: Kolben
        aermel(A, dl)
        A.form(A.rechteck(20, 14, 28, 32), me, kante=2, rund=1)
        A.form(A.rechteck(22.4, 14, 25.6, 32), M["stahl"], kante=1, schatten=False)
        A.form(A.rechteck(52, 14, 60, 32), ku, kante=2, rund=1)
        schulter(A, ku, me, lagen=2, hoehe=9, b=20, tief=4)
        rad(A, AA, 7, 7, me, 10, zahn=1.6)
        A.glut(A.ellipse(AA, 7, 1.6), gl, 2)
        stulpe(A, ku, me, y0=29, y1=43, tief=-4, handschuh=dl, nieten=me)
        zifferblatt(A, AA, 35, 3.8, me, M["pergament"], M["schwarzeisen"], gl, 4, (0, 120))
        arm_oben(self.Ao, ku, me)
        self.Au.form(self.Au.alles(), dl)

    def beine(self):
        H, L = self.H, self.L
        ku, me, gl, dl = M["kupfer"], M["messing"], M["ofen"], M["dunkelleder"]
        platte_rundum(H, dl, 26, 48, offen="u")
        guertel(H, M["leder"], me, 29, 35, nieten=me)
        H.form(H.poly((24, 35), (40, 35), (37, 45), (27, 45)), ku, kante=2)
        hose(L, dl)
        schenkel(L, ku, me, 2, 19, nieten=me)
        rad(L, AA, 10, 5, me, 9, zahn=1.5)
        # Kniegelenk als Zahnrad
        rad(L, AV, 25, 7.6, me, 10, zahn=1.8, speichen=3)
        L.form(L.ellipse(AV, 25, 3), ku, kante=1)
        L.glut(L.ellipse(AV, 25, 1.4), gl, 2)
        schienbein(L, ku, me, 35)
        L.form(L.rechteck(AH - 2, 14, AH + 2, 40), M["stahl"], kante=1, rund=1)
        L.form(L.rechteck(AH - 4, 18, AH + 4, 28), me, kante=2, rund=1)

    def schuhe(self):
        S = self.S
        ku, me, gl, dl = M["kupfer"], M["messing"], M["ofen"], M["dunkelleder"]
        stiefel(S, dl, M["bronze"], None, y0=29, stulpe=me, kappe=ku, stulpe_h=3)
        S.form(S.rechteck(AV - 5, 32, AV + 5, 40), ku, kante=2)
        for x in (AV - 4, AV + 2):
            S.niete(x, 33, me); S.niete(x, 37, me)
        rad(S, AA, 38, 6, me, 10, zahn=1.6)
        S.glut(S.ellipse(AA, 38, 1.5), gl, 2)
        rad(S, AH, 38, 4.5, M["bronze"], 8, zahn=1.4)
        S.form(S.rechteck(-1, 44, 65, 46), me, kante=1, relief=1.3)
        sohle_flaeche(self.Su, M["bronze"])

    def zier_brust(self, m):
        me, ku, gl = M["messing"], M["kupfer"], M["ofen"]
        m.zahnrad((8, 7.6, 11.3), 3.4, 0.9, me, 10, "z", nabe=ku)
        m.zahnrad((14.6, 12.6, 4.6), 2.0, 0.7, me, 8, "z", nabe=gl, sym=False)
        m.zahnrad((1.4, 12.6, 4.6), 2.0, 0.7, me, 8, "z", nabe=gl, sym=False)

    def helm(self, m):
        ku, me, gl, dl, pe = M["kupfer"], M["messing"], M["ofen"], M["dunkelleder"], M["pergament"]
        f = helmstreifen(self.samen)
        helm_grund(f, ku)
        f.form(f.rechteck(-1, 32, 161, 41), me, kante=2, offen="u")
        for x in range(4, 160, 10):
            f.niete(x, 35, ku)
        for x in (20, 100):
            f.form(f.rechteck(x - 12, 6, x + 12, 28), dl, kante=2)
            rad(f, x - 4, 15, 7, me, 10)
            rad(f, x + 6, 22, 5, M["bronze"], 8, start=0.4)
            rad(f, x + 8, 11, 3.4, ku, 8, zahn=1.2)
        f.form(f.ellipse(140, 16, 14, 13), me, kante=2)
        f.form(f.ellipse(140, 16, 11.5, 10.5), M["dunkel"], kante=1, ton=0.05)
        rad(f, 140, 16, 9, me, 12, speichen=3)
        f.glut(f.ellipse(140, 16, 2), gl, 3)
        # Zifferblattgesicht
        zifferblatt(f, 60, 18, 16, me, pe, M["schwarzeisen"], gl, 12, (305, 62))
        # Augen als rotgluehende Schlitze unter dem Glas
        for x in (53, 67):
            f.glut(f.ellipse(x, 19, 3.2, 1.8), gl, 2, 0.7)
        f.form(f.rechteck(53, 28, 67, 31), me, kante=1)
        for x in range(55, 66, 3):
            f.fein(f.rechteck(x, 28.6, x + 1, 30.6), M["dunkel"], 1)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ku, kante=3, rund=1)
        o.form(o.ring(20, 20, 16, 3), me, kante=1)
        m.schale(f, o, M["futter"])
        # Ring um das Zifferblatt
        for i in range(8):
            m.kasten((6.1, 12.0, 2.3), (9.9, 13.2, 3.2), me, rot=(0, 0, 45 * i), um=(8, 8.5, 2.8), ton=0.02 * (i % 2))
        # Zeiger
        m.strecke((8, 8.5, 2.2), (10.4, 10.2, 2.2), 0.6, M["schwarzeisen"], b1=0.3)
        m.strecke((8, 8.5, 2.35), (6.1, 10.4, 2.35), 0.45, M["schwarzeisen"], b1=0.3)
        m.kasten((7.4, 7.9, 2.0), (8.6, 9.1, 2.6), gl, rot=(0, 0, 45))
        for x in (5.4, 9.4):
            m.kasten((x, 7.9, 2.6), (x + 1.2, 8.6, 3.0), gl)
        # Glocken oben (Wecker)
        for s in (0, 1):
            sx = 1
            break
        a = len(m.el)
        m.kasten((10.2, 13.4, 5.6), (14.6, 15.0, 10.4), me, rot=(0, 0, -28), um=(12.2, 13.6, 8), kante=2)
        m.kasten((10.9, 14.9, 6.3), (13.9, 16.0, 9.7), me, rot=(0, 0, -28), um=(12.2, 13.6, 8), kante=2, ton=0.05)
        m.kasten((11.8, 15.9, 7.2), (13.0, 16.8, 8.8), ku, rot=(0, 0, -28), um=(12.2, 13.6, 8))
        m.kasten((11.9, 12.2, 7.6), (12.5, 13.8, 8.4), M["stahl"], rot=(0, 0, -28), um=(12.2, 13.6, 8))
        m.spiegle_ab(a)
        # Hammer zwischen den Glocken
        m.kasten((7.6, 13, 7.6), (8.4, 16.4, 8.4), M["stahl"])
        m.kasten((6.8, 16.2, 7.2), (9.2, 17.6, 8.8), ku)
        m.kasten((7.3, 16.5, 6.9), (8.7, 17.3, 7.3), gl)
        m.kasten((4, 13, 4), (12, 13.6, 12), ku, kante=2)
        # Fuesse des Weckers und Aufzug hinten
        m.kasten((11.6, 1.4, 2.6), (13.2, 3.6, 4.2), me, rot=(0, 0, 18), sym=True)
        m.zahnrad((13.6, 8.4, 8), 3.6, 0.9, me, 10, "x", nabe=ku, sym=True)
        m.kasten((7.3, 7.6, 13), (8.7, 9, 15.4), me)
        m.kasten((5.2, 7.4, 15), (10.8, 9.2, 15.9), me, kante=1)
        m.kasten((4.4, 6.8, 14.9), (6.2, 9.8, 16.0), ku, sym=True)


class Federwerk(Satz):
    akzent = "#ffb04a"

    @staticmethod
    def spirale_band(f, cx, y0, y1, b, m, schritt=3):
        """Schraubenfeder."""
        y = y0
        while y < y1:
            q = f.poly((cx - b, y + 1.2), (cx - b + 1, y), (cx + b, y - 0.8), (cx + b, y + 0.8), (cx - b + 1, y + 2))
            f.form(q, m, kante=1, relief=1.5, verlauf=0.0)
            y += schritt

    def brust(self):
        K, A = self.K, self.A
        go, me, gl, le, bl = M["altgold"], M["kupfer"], M["ofen"], M["dunkelleder"], M["bronze"]
        platte_rundum(K, le)
        for x0 in (0, 48):
            riemen(K, [(x0 - 1, 12), (x0 + 17, 12)], M["dunkelleder"], 4)
            riemen(K, [(x0 - 1, 26), (x0 + 17, 26)], M["dunkelleder"], 4)
            for y in (12, 26):
                K.form(K.rechteck(x0 + 5, y - 3, x0 + 11, y + 3), me, kante=1, relief=1.4)
                K.form(K.rechteck(x0 + 7, y - 1.2, x0 + 9, y + 1.2), M["dunkelleder"], kante=1, schatten=False)
        # Kuerass mit Fluegelzungen
        kuerass(K, go, None, y0=1, y1=33, b=15, ausschnitt=5)
        for k in range(3):
            q = K.poly((17, 24 - 7 * k), (25, 20 - 7 * k), (27, 22 - 7 * k), (20, 30 - 7 * k), (17, 30 - 7 * k))
            K.sym(q, KV, me, kante=1, relief=1.3)
        # Triebfeder in der Mitte
        K.form(K.ellipse(32, 17, 8.4), me, kante=2, relief=1.3)
        K.form(K.ellipse(32, 17, 6.6), M["dunkel"], kante=1, ton=0.03)
        K.glut(K.spirale(32, 17, 0.8, 5.8, 2.6, 1.1, 40), gl, 2, 0.4)
        for a in range(6):
            w = math.radians(a * 60)
            K.niete(31 + 7.6 * math.cos(w), 16 + 7.6 * math.sin(w), go)
        bauchschienen(K, go, None, y0=32, n=2, hoehe=5, b=12, tief=2)
        guertel(K, M["dunkelleder"], go, 41, 46, nieten=me)
        # Ruecken: Aufziehschluessel
        K.form(K.rechteck(66, 3, 94, 39), go, kante=3)
        for s in (-1, 1):
            K.form(K.ellipse(80 + s * 10, 34, 2.2), me, kante=1)
            K.form(K.ellipse(80 + s * 10, 8, 2.2), me, kante=1)
        K.form(K.ellipse(80, 25, 7), bl, kante=2, relief=1.2)
        K.form(K.ellipse(80, 25, 4.6), M["dunkel"], kante=1)
        K.form(K.rechteck(78.4, 10, 81.6, 26), me, kante=1, rund=1)
        sch = (K.ellipse(74.5, 11, 5) & ~K.ellipse(74.5, 11, 2)) | (K.ellipse(85.5, 11, 5) & ~K.ellipse(85.5, 11, 2))
        K.form(sch, me, kante=1, relief=1.5)
        K.glut(K.ring(80, 25, 3.4, 1.2), gl, 2)
        self.Ko.form(self.Ko.alles(), go, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), me, kante=2)
        self.Ku.form(self.Ku.alles(), le)
        # Arme: Federn um dunkle Achse
        aermel(A, M["dunkelleder"])
        for cx in (AA, AV, AI, AH):
            self.spirale_band(A, cx, 15, 29, 6.5, me, 3.2)
        schulter(A, go, me, lagen=1, hoehe=12, b=20, tief=5)
        for k in range(4):
            x = AA - 9 + 6 * k
            q = A.poly((x - 2.6, 0), (x + 2.6, 0), (x + 2.2, 8 + (2 if k in (1, 2) else 0)), (x, 12 + (2 if k in (1, 2) else 0)), (x - 2.2, 8 + (2 if k in (1, 2) else 0)))
            A.form(q, me, kante=1, relief=1.3, offen="o")
        stulpe(A, go, me, y0=30, y1=43, tief=-5, handschuh=le)
        A.form(A.zahnrad(AA, 36, 4.2, 8, 1.3), me, kante=1, relief=1.4)
        A.glut(A.ellipse(AA, 36, 1.7), gl, 2, 0.5)
        arm_oben(self.Ao, go, me)
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        go, me, gl, le = M["altgold"], M["kupfer"], M["ofen"], M["dunkelleder"]
        platte_rundum(H, le, 26, 48, offen="u")
        guertel(H, M["dunkelleder"], go, 29, 35, nieten=me)
        hose(L, le)
        schenkel(L, go, me, 1, 17)
        L.form(L.rechteck(-1, 18, 65, 31), M["dunkelleder"], kante=1)
        for cx in (AA, AV, AI, AH):
            self.spirale_band(L, cx, 20, 30, 6.5, me, 3.2)
        L.form(L.ellipse(AV, 25, 5), go, kante=2, rund=1)
        L.glut(L.ellipse(AV, 25, 1.8), gl, 2)
        schienbein(L, go, me, 35)

    def schuhe(self):
        S = self.S
        go, me, gl, le = M["altgold"], M["kupfer"], M["ofen"], M["dunkelleder"]
        stiefel(S, le, M["bronze"], None, y0=28, stulpe=go, kappe=go, stulpe_h=4, spitz=3)
        for cx in (AH,):
            self.spirale_band(S, cx, 32, 45, 6, me, 3)
        # Fluegel an den Knoecheln
        for k in range(3):
            q = S.poly((AA + 5, 42 - 3 * k), (AA - 6 + k, 36 - 4 * k), (AA - 7 + k, 39 - 4 * k), (AA - 2, 44 - 3 * k))
            S.form(q, me if k % 2 else go, kante=1, relief=1.3)
        S.form(S.ellipse(AA + 4, 42, 2.6), go, kante=1)
        S.glut(S.ellipse(AA + 4, 42, 1), gl, 1)
        S.form(S.rechteck(-1, 45, 65, 47), me, kante=1)
        sohle_flaeche(self.Su, M["bronze"])
        self.Su.form(self.Su.spirale(8, 8, 1, 6, 2.2, 1.3), me, kante=1)

    def zier_brust(self, m):
        me, go, gl = M["kupfer"], M["altgold"], M["ofen"]
        m.kasten((7.3, 6.6, 10.6), (8.7, 8, 14), me)
        m.kasten((5.0, 6.4, 13.4), (11.0, 8.2, 14.3), go)
        m.kasten((3.4, 5.4, 13.3), (5.4, 9.2, 14.4), me, sym=True)
        m.kasten((6.4, 7.8, 4.7), (9.6, 11, 5.4), me, rot=(0, 0, 45))
        m.kasten((7.2, 8.6, 4.5), (8.8, 10.2, 5.2), gl)

    def zier_schuhe(self, m):
        go, me = M["altgold"], M["kupfer"]
        for k in range(3):
            m.strecke((13.2, 3 + k * 0.6, 8.4), (13.9 + 0.2 * k, 5.4 + k * 1.4, 12.0 - k * 0.6), 1.2 - 0.15 * k, go if k != 1 else me, b1=0.4, sym=True)

    def helm(self, m):
        go, me, gl, le, st = M["altgold"], M["kupfer"], M["ofen"], M["dunkelleder"], M["stahl"]
        f = helmstreifen(self.samen)
        helm_grund(f, go)
        for x in (20, 100):
            f.form(f.ellipse(x, 18, 12, 13), me, kante=2)
            f.form(f.ellipse(x, 18, 9, 10), M["dunkel"], kante=1, ton=0.02)
            f.glut(f.spirale(x, 18, 1, 7.5, 2.4, 1.4), gl, 2, 0.4)
        f.form(f.rechteck(-1, 32, 161, 41), le, kante=2, offen="u")
        for x in range(3, 160, 9):
            f.niete(x, 35, me)
        f.form(f.rechteck(126, 4, 154, 30), me, kante=2)
        for k in range(5):
            f.form(f.poly((128 + 5 * k, 6), (133 + 5 * k, 6), (132 + 5 * k, 24), (130.5 + 5 * k, 28), (129 + 5 * k, 24)), go, kante=1, relief=1.4)
        # Gesicht offen mit Wangenplatten
        auss = f.poly((46, 16), (57, 14), (60, 19), (63, 14), (74, 16), (74, 25), (68, 30), (68, 41), (52, 41), (52, 30), (46, 25))
        f.form(f.dick(auss, 2), me, kante=1, relief=1.4)
        f.loch(auss)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), go, kante=3, rund=1)
        for k in range(4):
            o.gravur(o.poly((8 + 6 * k, 4), (10 + 6 * k, 4), (10 + 6 * k, 36), (8 + 6 * k, 36)))
        m.schale(f, o, M["futter"])
        m.kasten((3.9, 13, 3.9), (12.1, 13.8, 12.1), go, kante=2)
        # Schraubenfedern an den Schlaefen (schraege Ringe)
        a = len(m.el)
        for k in range(5):
            y = 5.6 + 1.5 * k
            m.kasten((13.1, y, 6.4), (15.3, y + 0.7, 9.6), me, rot=(10, 0, 12), ton=0.05 * (k % 2))
        m.kasten((13.6, 5.2, 7.4), (14.8, 13, 8.6), M["dunkelstahl"])
        m.kasten((13.0, 12.6, 6.2), (15.5, 13.4, 9.8), go)
        m.kasten((13.0, 4.5, 6.2), (15.5, 5.3, 9.8), go)
        m.kasten((13.7, 13.3, 7.5), (14.7, 13.9, 8.5), gl)
        m.spiegle_ab(a)
        # Kamm aus Metallfedern
        for k in range(6):
            z = 4.2 + 1.6 * k
            h = (2.6, 3.8, 4.6, 4.8, 4.2, 3.2)[k]
            def feder(g, r):
                g.form(g.alles(), me, kante=1, relief=1.3)
                if r in ("east", "west") and g.w > 4:
                    g.mal(g.rechteck(g.w / 2 - 0.5, 0, g.w / 2 + 0.5, g.h), 0.65)
            m.kasten((7.5, 13.6, z), (8.5, 13.6 + h, z + 1.9), feder if k % 2 else go, rot=(28 + 5 * k, 0, 0), um=(8, 13.6, z + 0.9))
        m.kasten((7.0, 13.2, 3.0), (9.0, 14.2, 13.4), me)
        # Stirnband mit Linse
        m.kasten((2.6, 9.6, 2.6), (13.4, 10.8, 13.4), me, ohne="up down")
        m.kasten((9.0, 6.2, 2.0), (12.0, 9.2, 2.8), me, rot=(0, 0, 45))
        m.kasten((9.5, 6.7, 1.6), (11.5, 8.7, 2.1), go, rot=(0, 0, 45))
        m.kasten((9.8, 7.0, 1.35), (11.2, 8.4, 1.7), gl)
        m.kasten((7.2, 9.4, 2.0), (8.8, 11.6, 2.7), go, rot=(0, 0, 45))
        # Schluessel hinten
        m.kasten((7.4, 7.4, 13), (8.6, 8.6, 16), me)
        m.kasten((5.6, 7.2, 15.6), (10.4, 8.8, 16.4), go)
        m.kasten((4.0, 6.2, 15.5), (6.2, 9.8, 16.5), me, sym=True)


class Blutpakt(Satz):
    akzent = "#ff5a5a"

    @staticmethod
    def siegel(f, x, y, r=3.4):
        f.form(f.ellipse(x, y, r) | f.ellipse(x + r * 0.6, y + r * 0.7, r * 0.45) | f.ellipse(x - r * 0.8, y + r * 0.3, r * 0.4), M["siegel"], kante=1, relief=1.4)
        f.gravur(f.ring(x, y, r * 0.6, 0.9))

    def urkunde(self, f, x, y0, y1, b=3.5):
        q = f.poly((x - b, y0), (x + b, y0), (x + b, y1 - 2), (x + b * 0.4, y1), (x - b * 0.3, y1 - 1.5), (x - b, y1))
        f.form(q, M["pergament"], kante=1)
        for k, y in enumerate(range(int(y0) + 3, int(y1) - 3, 2)):
            f.mal(f.rechteck(x - b + 1.2, y, x + b - 1.2 - (k * 1.3) % 2.5, y + 1), 0.62)
        f.fein(f.linie([(x - b + 1.5, y1 - 3.5), (x, y1 - 4.5), (x + 1.5, y1 - 3)], 0.9), M["rubin"], 3)

    def brust(self):
        K, A = self.K, self.A
        ro, bs, go, ru, sw = M["robe_rot"], M["blutstoff"], M["altgold"], M["rubin"], M["samt_schwarz"]
        platte_rundum(K, ro, offen="ou")
        # Gewand, ueberschlagen (links liegt oben)
        K.form(K.poly((16, 0), (26, 0), (36, 18), (34, 48), (16, 48)), ro, kante=2, offen="ou", ton=0.03)
        K.form(K.poly((48, 0), (38, 0), (27, 20), (30, 48), (48, 48)), bs, kante=2, offen="ou", ton=-0.04)
        K.zier(K.linie([(38.5, -1), (27.5, 20), (30.5, 48)], 2.2), go)
        K.form(K.poly((26, -1), (38, -1), (32.4, 10)), sw, kante=1, offen="o")
        # Blutstropfenkette
        K.form(K.linie([(22, 2), (28, 13), (32, 16), (36, 13), (42, 2)], 1.4), go, kante=1)
        K.juwel(32, 19, 3, ru, go, ry=4)
        # Siegel und Urkunden
        self.urkunde(K, 22, 24, 40)
        self.siegel(K, 22, 24)
        self.urkunde(K, 41, 29, 41, 3)
        self.siegel(K, 41, 29, 2.8)
        guertel(K, sw, go, 39, 45)
        K.juwel(32, 42, 2, ru)
        # Ruecken: Handabdruck im Kreis
        K.zier(K.ring(80, 21, 14.5, 1.6, 17), go)
        for i in range(10):
            w = math.radians(36 * i)
            K.rune(78.5 + 11.6 * math.cos(w), 18.6 + 14 * math.sin(w), i, M["rubinglut"], klein=True, hof=1, kraft=0.3)
        hand = K.ellipse(80.5, 25, 4.8, 5.2)
        for (x, y, dx, dy) in ((76.5, 21, -2.0, -8), (79, 19.5, -0.8, -9.5), (82, 19.5, 0.8, -9), (84.6, 21.5, 2.2, -7)):
            hand |= K.linie([(x, y), (x + dx, y + dy)], 2.4)
        hand |= K.linie([(76, 27), (71.6, 22.5)], 2.4)
        K.form(hand, M["siegel"], kante=1, relief=0.8, verlauf=0.1)
        K.glut(hand & ~K.dick(~hand, 1), M["rubinglut"], 1, 0.25)
        for (x, l) in ((79, 8), (82, 12), (84, 6)):
            K.form(K.rechteck(x - 0.6, 29, x + 0.6, 29 + l), M["siegel"], kante=1, umriss=False)
        self.Ko.form(self.Ko.alles(), ro, kante=2, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), bs, kante=2)
        self.Ku.form(self.Ku.alles(), sw)
        # Arme: weite Aermel
        aermel(A, ro)
        q = bogenband(A, AA, 19, -2, 13, 6)
        A.form(q, bs, kante=2, offen="o", rund=0.8)
        A.zier(q & ~A.schieb(q, 0, -2) & (A.Y > 6), go)
        self.siegel(A, AA, 8, 4.4)
        A.form(A.rechteck(-1, 30, 65, 41), bs, kante=2)
        A.zier(A.rechteck(-1, 38, 65, 41), go)
        for x in (8, 24, 40, 56):
            A.form(A.poly((x - 4, 30), (x + 4, 30), (x, 37)), sw, kante=1)
        A.form(A.rechteck(-1, 41, 65, 49), sw, kante=1, offen="u")
        A.form(A.rechteck(18, 42, 30, 49), M["dunkelleder"], kante=1, offen="u")
        arm_oben(self.Ao, bs, go)
        self.Au.form(self.Au.alles(), sw)

    def beine(self):
        H, L = self.H, self.L
        ro, bs, go, ru, sw = M["robe_rot"], M["blutstoff"], M["altgold"], M["rubin"], M["samt_schwarz"]
        platte_rundum(H, ro, 26, 48, offen="u")
        guertel(H, sw, go, 29, 34)
        H.juwel(32, 31.5, 2.2, ru)
        hose(L, sw)
        # Robenbahnen
        q = L.poly((-1, -1), (AV + 9, -1), (AV + 7, 34), (AV - 1, 37), (AV - 2, 33), (-1, 33)) | L.poly((46, -1), (65, -1), (65, 33), (AH + 1, 36), (AH, 33), (47, 35))
        L.form(q, ro, kante=2, offen="o", verlauf=0.25)
        L.zier(q & ~L.schieb(q, 0, -2) & (L.Y > 28), go)
        L.form(L.poly((AV + 2, -1), (AV + 9, -1), (AV + 7, 34), (AV + 2, 36)), bs, kante=2, offen="o")
        self.urkunde(L, AA + 1, 6, 24, 3.6)
        self.siegel(L, AA + 1, 6, 3.4)
        L.form(L.poly((AV - 4, 16), (AV - 2, 20), (AV - 4, 22.5), (AV - 6, 20)), M["rubin"], kante=1)

    def schuhe(self):
        S = self.S
        ro, bs, go, ru, sw = M["robe_rot"], M["blutstoff"], M["altgold"], M["rubin"], M["samt_schwarz"]
        stiefel(S, M["dunkelleder"], M["schwarzeisen"], None, y0=31, stulpe=bs, stulpe_h=5, kappe=sw)
        S.zier(S.rechteck(-1, 35, 65, 37), go)
        S.form(S.poly((AV - 4, 47), (AV - 3, 41), (AV, 36), (AV + 3, 41), (AV + 4, 47)), bs, kante=2)
        S.juwel(AV, 40, 1.8, ru, go)
        for y in (39, 42):
            S.naht([(34, y), (46, y)], go, 5)
        S.form(S.ellipse(AA, 41, 2.6), M["siegel"], kante=1)
        S.zier(S.rechteck(-1, 45, 65, 47), go)
        sohle_flaeche(self.Su, M["schwarzeisen"])

    def zier_brust(self, m):
        m.kasten((7.2, 7.2, 4.6), (8.8, 9.6, 5.5), M["rubinglut"], rot=(0, 0, 45))
        p = Flaeche(12, 24, samen=4)
        self.urkunde(p, 6, 0, 24, 5)
        m.blatt(p, (5.2, 4.2, 5.0), 2.4, 5, rot=(0, 0, 4))
        m.kasten((4.4, 6, 4.5), (6, 7.6, 5.2), M["siegel"], rot=(0, 0, 30))

    def helm(self, m):
        ro, bs, go, ru, sw = M["robe_rot"], M["blutstoff"], M["altgold"], M["rubin"], M["samt_schwarz"]
        f = helmstreifen(self.samen)
        helm_grund(f, ro)
        for x in (12, 26, 94, 108, 130, 140, 150):
            l = f.linie([(x, 4), (x + 2, 40)], 1.2)
            f.mal(l, 0.68); f.mal(f.schieb(l, 1, 0), 1.15)
        f.form(f.poly((42, 4), (60, -2), (78, 4), (80, 41), (40, 41)), bs, kante=2, offen="u")
        f.setz(f.poly((46, 10), (60, 4), (74, 10), (75, 41), (45, 41)), M["dunkel"].ton(1))
        # Siegelkreis hinten
        f.zier(f.ring(140, 20, 11, 1.6), go)
        f.form(f.ellipse(140, 20, 6), M["siegel"], kante=2)
        f.gravur(f.poly((140, 15), (144, 22), (136, 22)) & ~f.poly((140, 17.5), (142, 21), (138, 21)))
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ro, kante=3, rund=1)
        o.mal(o.rechteck(19.5, 0, 20.5, 40), 0.65)
        m.schale(f, o, M["futter"])
        # Maske: helles Porzellan mit Riss und Bluttraenen
        por = M["muschel"]
        ms = Flaeche(34, 38, samen=self.samen)
        q = ms.poly((3, 4), (10, 0), (24, 0), (31, 4), (32, 16), (28, 28), (20, 37), (14, 37), (6, 28), (2, 16))
        ms.form(q, por, kante=3, rund=1.2, aussen=False)
        for s in (0, 1):
            ax = 17
            e = ms.poly((5, 14), (9, 11.5), (14, 14.5), (13, 18), (7, 17.5))
            e = ms.spiegel(e, ax) if s else e
            ms.form(e, M["dunkel"], kante=1, schatten=False)
        ms.glut(ms.rechteck(8, 14, 11, 16) | ms.rechteck(23, 14, 26, 16), M["rubinglut"], 1, 0.5)
        # Brauen und Nase
        ms.gravur(ms.linie([(4, 11), (10, 8.5), (15, 12)], 1.2) | ms.linie([(30, 11), (24, 8.5), (19, 12)], 1.2), 0.6)
        ms.form(ms.poly((17, 11), (19.5, 22), (14.5, 22)), por, kante=1, relief=1.2, umriss=False, ton=0.05)
        ms.form(ms.poly((11, 28), (17, 26.5), (23, 28), (17, 30.5)), M["siegel"], kante=1, schatten=False)
        # Bluttraene und Riss
        ms.form(ms.rechteck(9, 18, 10.6, 30) | ms.ellipse(9.8, 30, 1.5), M["siegel"], kante=1, umriss=False)
        ms.form(ms.rechteck(23.6, 18, 25, 25) | ms.ellipse(24.3, 25, 1.4), M["siegel"], kante=1, umriss=False)
        ms.mal(ms.linie([(25, 0), (22, 5), (25, 8), (23, 12)], 0.9), 0.4)
        ms.zier(ms.ring(17, 6, 3, 1.3), go)
        ms.juwel(17, 6, 1.4, ru)
        m.kasten((3.75, 2.6, 2.0), (12.25, 12.1, 2.9), por, bilder={"north": ms, "south": ms.dreh(kx=True)}, nur=("north", "south"))
        # gluehende Augen dahinter vorgesetzt
        for x in (5.5, 9.5):
            m.kasten((x - 0.1, 7.9, 1.85), (x + 0.9, 8.5, 2.1), M["rubinglut"])
        # Kapuze: Krempe, Spitze, Wulst
        m.kasten((2.4, 3.2, 1.6), (4.0, 12.6, 4.6), bs, sym=True, kante=1, rot=(0, 10, 0), um=(3, 8, 3))
        m.kasten((2.6, 11.8, 1.4), (13.4, 13.4, 4.4), bs, kante=1)
        m.kasten((4.4, 13.2, 2.2), (11.6, 14.4, 8), ro, kante=1)
        m.kasten((3.6, 13, 4.6), (12.4, 13.8, 12.6), ro, kante=2)
        m.strecke((8, 13.2, 10.2), (8, 16.2, 14.6), 3.4, ro)
        m.strecke((8, 15.4, 13.6), (8, 15.6, 17.4), 2.0, ro)
        m.strecke((8, 15.6, 17.0), (8, 13.6, 18.4), 1.1, bs)
        m.kasten((7.3, 11.8, 17.7), (8.7, 13.6, 19.1), go)
        # Hoerner aus schwarzem Eisen
        m.kette([(11.0, 13.4, 4.6), (12.8, 15.6, 3.6), (13.4, 18.2, 4.0), (12.6, 20.0, 5.2)], [1.4, 1.1, 0.7], M["schwarzeisen"], sym=True, spitze=ru)
        # Urkunden an den Seiten
        p = Flaeche(12, 26, samen=5)
        self.urkunde(p, 6, 0, 26, 5)
        m.blatt(p, (13.5, 5.4, 6.2), 2.6, 5.6, rot=(4, 0, 6), sym=True, achse="x")
        m.kasten((13.1, 7.6, 5.4), (13.9, 9.2, 7.0), M["siegel"], rot=(30, 0, 0), sym=True)


class Schattenchor(Satz):
    akzent = "#c05cff"

    @staticmethod
    def spitzbogen(f, cx, y0, y1, b):
        """Gotischer Spitzbogen als Maske."""
        h = min(b * 1.9, (y1 - y0) * 0.6)
        pts = [(cx - b, y1), (cx - b, y0 + h)]
        for i in range(1, 7):
            t = i / 6
            pts.append((cx - b * (1 - t ** 1.6), y0 + h * (1 - math.sin(t * math.pi / 2))))
        for i in range(5, -1, -1):
            t = i / 6
            pts.append((cx + b * (1 - t ** 1.6), y0 + h * (1 - math.sin(t * math.pi / 2))))
        pts.append((cx + b, y1))
        return f.poly(pts)

    def fenster(self, f, cx, y0, y1, b, rahmen, samen=0):
        f.form(self.spitzbogen(f, cx, y0 - 1.6, y1 + 1, b + 1.6), rahmen, kante=1, relief=1.4)
        q = self.spitzbogen(f, cx, y0, y1, b)
        from ruestung_mal import zellen
        z, kante, w = zellen(f.w, f.h, 4.2, (self.samen, samen), f.wrap)
        farben = [M["rubinglut"], M["violett"], M["rubinglut"], M["blutstoff"], M["violett"]]
        for i, m in enumerate(farben):
            f.setz(q & (z % len(farben) == i), m.ton(4 if i != 3 else 5))
        f.mal(q & (w > 0.4), 1.2)
        f.setz(q & (kante < 0.8), M["schwarzeisen"].ton(0))
        f.setz(q & (np.abs(f.X - cx) < 0.6), M["schwarzeisen"].ton(1))
        hell = q & f.schieb(~q, 1, 1)
        f.misch(hell, (1, 1, 1), 0.25)
        return q

    def brust(self):
        K, A = self.K, self.A
        se, sa, ru, vi, si = M["schwarzeisen"], M["samt_schwarz"], M["rubin"], M["violett"], M["altgold"]
        platte_rundum(K, sa, offen="ou")
        for x0 in (0, 48):
            for k in range(2):
                K.form(self.spitzbogen(K, x0 + 4.5 + 7 * k, 6, 38, 2.6), se, kante=1, relief=1.2)
        # Brust: Altarplatte mit drei Fenstern
        K.form(K.poly((18, 0), (46, 0), (47, 26), (40, 34), (32, 38), (24, 34), (17, 26)), se, kante=3)
        self.fenster(K, 32, 6, 27, 4.6, M["altgold"], 1)
        self.fenster(K, 22.6, 11, 24, 2.4, M["schwarzeisen"], 2)
        self.fenster(K, 41.4, 11, 24, 2.4, M["schwarzeisen"], 3)
        # Spitzen
        for x in (27, 37):
            K.form(K.poly((x - 1.4, 8), (x, 0), (x + 1.4, 8), (x + 1.4, 30), (x - 1.4, 30)), si, kante=1, relief=1.3)
        K.juwel(32, 32, 2.2, ru, si)
        K.form(K.poly((24, 35), (32, 39), (40, 35), (39, 48), (25, 48)), sa, kante=2, offen="u", ton=0.1)
        K.form(K.linie([(32, 38), (32, 47)], 1.6) | K.linie([(29.4, 41.4), (34.6, 41.4)], 1.4), si, kante=1)
        guertel(K, se, None, 41, 44)
        # Ruecken: Rosettenfenster
        K.form(K.ellipse(80, 20, 15, 17), se, kante=3, relief=1.2)
        for i in range(8):
            w = math.radians(45 * i + 22.5)
            c = K.ellipse(80 + 9.4 * math.cos(w), 20 + 10.6 * math.sin(w), 3.4, 3.6)
            K.form(K.dick(c), M["altgold"], kante=1, schatten=False)
            K.glut(c, M["rubinglut"] if i % 2 else M["violett"], 1, 0.3)
            K.setz(c & (np.abs((K.X - 80) * math.sin(w) - (K.Y - 20) * math.cos(w)) < 0.5), se.ton(0))
        K.form(K.ellipse(80, 20, 5.6, 6), M["altgold"], kante=1)
        K.glut(K.ellipse(80, 20, 4, 4.4), M["rubinglut"], 2)
        K.setz(K.linie([(76, 20), (84, 20)], 1) | K.linie([(80, 15.6), (80, 24.4)], 1), se.ton(0))
        for x in (70, 76, 84, 90):
            K.form(K.poly((x - 1.6, 48), (x - 1.6, 40), (x, 34 if 74 < x < 88 else 37), (x + 1.6, 40), (x + 1.6, 48)), se, kante=1, offen="u", relief=1.3)
        self.Ko.form(self.Ko.alles(), se, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), M["altgold"], kante=1)
        self.Ku.form(self.Ku.alles(), sa)
        # Arme
        aermel(A, sa)
        for x in (4, 12, 20, 28, 36, 44, 52, 60):
            A.form(self.spitzbogen(A, x, 16, 30, 2.4), M["samt_schwarz"], kante=1, ton=0.10, schatten=False)
        schulter(A, se, M["altgold"], lagen=3, hoehe=6, b=21, tief=4, spitz=True)
        for dx in (-8, 0, 8):
            A.form(A.poly((AA + dx - 2, 8), (AA + dx, -2 if dx else -6), (AA + dx + 2, 8), (AA + dx, 11)), se, kante=1, relief=1.5, offen="o", ton=0.12)
        A.juwel(AA, 6, 1.8, ru)
        stulpe(A, se, M["altgold"], y0=30, y1=44, tief=-7, handschuh=sa)
        self.fenster(A, AA, 32, 41, 2.2, se, 5)
        arm_oben(self.Ao, se, M["altgold"])
        self.Au.form(self.Au.alles(), sa)

    def beine(self):
        H, L = self.H, self.L
        se, sa, ru, si = M["schwarzeisen"], M["samt_schwarz"], M["rubin"], M["altgold"]
        platte_rundum(H, sa, 26, 48, offen="u")
        guertel(H, se, None, 29, 34)
        for x in range(4, 96, 8):
            H.form(H.poly((x - 2, 34), (x + 2, 34), (x, 40)), se, kante=1)
        H.juwel(32, 31.5, 2.4, ru, si)
        hose(L, sa)
        q = L.poly((-1, -1), (AV + 9, -1), (AV + 8, 30), (AV + 2, 36), (AV - 4, 30), (AV - 9, 36), (AA - 2, 30), (-1, 34))
        L.form(q, sa, kante=2, offen="o", ton=0.07)
        L.zier(q & ~L.schieb(q, 0, -1) & (L.Y > 24), si)
        for x in (AV - 3, AV + 4):
            L.form(self.spitzbogen(L, x, 5, 24, 2.6), se, kante=1, relief=1.3)
        L.form(self.spitzbogen(L, AA - 1, 3, 26, 4), se, kante=2, relief=1.2)
        self.fenster(L, AA - 1, 7, 22, 2.4, se, 8)
        knie(L, se, si, 34, 5, "schild")

    def schuhe(self):
        S = self.S
        se, sa, ru, si = M["schwarzeisen"], M["samt_schwarz"], M["rubin"], M["altgold"]
        stiefel(S, se, se, None, y0=30, stulpe=None, kappe=None, spitz=6)
        S.zier(S.linie([(AV - 8, 30.5), (AV, 24.5), (AV + 8, 30.5)], 2), si)
        for k in range(3):
            y = 46 - 4 * k
            S.form(S.poly((AV - 8 + k, y + 2), (AV - 7 + k, y - 3), (AV, y - 6), (AV + 7 - k, y - 3), (AV + 8 - k, y + 2)), se, kante=1, relief=1.3, ton=0.05 * k)
        for x in (AA, AI, AH):
            S.form(self.spitzbogen(S, x, 32, 44, 3), sa, kante=1, ton=0.1)
        S.juwel(AV, 32, 1.8, ru, si)
        S.form(S.rechteck(-1, 45, 65, 49), M["schwarzeisen"], kante=1, offen="u")
        S.zier(S.rechteck(-1, 44, 65, 46), si)
        sohle_flaeche(self.Su, se)

    def zier_brust(self, m):
        se, ru = M["schwarzeisen"], M["rubinglut"]
        for dx, h in ((12.6, 3.6), (14.0, 5.2), (15.4, 3.2)):
            m.strecke((dx, 12.8, 8), (dx + h * 0.28, 13 + h, 8), 1.1, se, sym=True)
            m.strecke((dx + h * 0.28, 13 + h, 8), (dx + h * 0.36, 14.4 + h, 8), 0.5, M["altgold"], sym=True)
        for i in range(4):
            m.kasten((6.8, 11.6, 10.7), (9.2, 12.4, 11.3), M["altgold"], rot=(0, 0, 45 * i), um=(8, 9, 11))
        m.kasten((7.1, 8.1, 10.8), (8.9, 9.9, 11.5), ru, rot=(0, 0, 45))

    def helm(self, m):
        se, sa, ru, vi, si = M["schwarzeisen"], M["samt_schwarz"], M["rubin"], M["violett"], M["altgold"]
        f = helmstreifen(self.samen)
        helm_grund(f, sa)
        for x in (8, 18, 28, 92, 102, 112, 126, 134, 146, 154):
            l = f.linie([(x, 3), (x + 1, 41)], 1.2)
            f.mal(l, 0.62); f.mal(f.schieb(l, 1, 0), 1.2)
        # Spitzbogen als Gesichtsrahmen, darin Schwaerze
        f.form(self.spitzbogen(f, 60, 1, 42, 18), se, kante=3, offen="u", relief=1.2)
        f.zier(self.spitzbogen(f, 60, 4, 42, 15.4) & ~self.spitzbogen(f, 60, 6, 42, 13.6), si)
        f.setz(self.spitzbogen(f, 60, 6, 42, 13.6), M["dunkel"].ton(0))
        g = self.spitzbogen(f, 60, 9, 42, 10)
        f.setz(g, M["dunkel"].ton(1))
        # Mund: drei kleine Rufbuchstaben als Chorstimmen
        for x in (53, 59, 65):
            f.glut(f.ellipse(x + 1, 31, 1.4, 2.4), vi, 2, 0.35)
        for x in (20, 100):
            self.fenster(f, x, 8, 30, 5, se, x)
        self.fenster(f, 140, 6, 32, 6, M["altgold"], 9)
        f.form(f.rechteck(-1, 36, 41, 41) | f.rechteck(80, 36, 161, 41), se, kante=1, offen="u")
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), se, kante=3)
        o.form(o.linie([(20, 2), (20, 38)], 4), si, kante=1)
        m.schale(f, o, M["futter"])
        # Augen
        for x in (5.7, 9.0):
            m.kasten((x, 7.6, 2.8), (x + 1.3, 8.4, 3.0), M["rubinglut"], rot=(0, 0, -14 if x < 8 else 14))
        # Bogenrahmen plastisch
        m.kasten((12.2, 2.4, 2.2), (13.2, 8.4, 3.2), se, sym=True)
        m.strecke((12.7, 8.2, 2.7), (11.4, 11.4, 2.7), 1.0, se, sym=True)
        m.strecke((11.5, 11.2, 2.7), (8, 14.8, 2.5), 1.0, se, sym=True)
        m.kasten((7.2, 14.0, 1.9), (8.8, 15.6, 3.1), si, rot=(0, 0, 45))
        m.kasten((7.5, 14.3, 1.6), (8.5, 15.3, 2.0), M["rubinglut"], rot=(0, 0, 45))
        # Dachreiter (Firste) und Tuerme
        for k, (z, h) in enumerate(((4.2, 3.0), (6.6, 3.8), (9, 4.2), (11.4, 3.6))):
            m.kasten((3.6 + 0.0, 12.9, z - 1), (12.4, 13.7, z + 1), se, kante=1)
            m.kasten((7.5, 13.6, z - 0.4), (8.5, 13.6 + h * 0.5, z + 0.4), se)
        m.kasten((7.2, 13.4, 3), (8.8, 14.6, 13), se, kante=1)
        for (x, z) in ((12.6, 3.6), (12.6, 12.4)):
            m.kasten((x - 0.9, 10.6, z - 0.9), (x + 0.9, 15.0, z + 0.9), se, sym=True, kante=1)
            m.strecke((x, 14.8, z), (x, 18.2, z), 1.2, se, sym=True, dreh=45)
            m.strecke((x, 18.0, z), (x, 20.2, z), 0.6, si, sym=True)
        # Strahlenkranz hinter dem Kopf
        for i in range(9):
            a = math.radians(10 + 20 * i)
            r1 = 11.4 if i % 2 == 0 else 9.8
            P = lambda r, z: (8 + r * math.cos(a), 8.6 + r * math.sin(a), z)
            m.strecke(P(3.8, 13.3), P(r1, 13.8), 1.0 if i % 2 == 0 else 0.7, si if i % 2 == 0 else se, b1=0.5)
            if i % 2 == 0:
                m.strecke(P(r1 - 0.2, 13.8), P(r1 + 1.9, 13.9), 0.6, M["rubinglut"], b1=0.4)
        for r, b in ((7.6, 0.7),):
            for i in range(9):
                w0, w1 = math.radians(0 + 20 * i), math.radians(20 + 20 * i)
                m.strecke((8 + r * math.cos(w0), 8.6 + r * math.sin(w0), 13.7), (8 + r * math.cos(w1), 8.6 + r * math.sin(w1), 13.7), b, se, b1=0.9)


class Wasserspeier(Satz):
    """Fratze des Portals: nur der Helm."""
    akzent = "#ff5a5a"
    helm_gui = (16, 206, 0)

    def helm(self, m):
        st = M["wasserstein"]
        gl, za = M["rubinglut"], M["knochen"]
        f = helmstreifen(self.samen)
        helm_grund(f, st)
        # gemeisselte Furchen
        for x in (20, 100):
            f.form(f.ellipse(x - (6 if x < 50 else -6), 16, 11, 12), st, kante=3, rund=1.5, ton=0.04)
            for k in range(4):
                f.gravur(f.bogen(x, 20, 8 + 3 * k, 100, 260 if x < 50 else 80, 1.1), 0.6)
        for k in range(5):
            f.form(f.poly((140 - 12 + k, 4 + 7 * k), (152 - k, 4 + 7 * k), (140, 13 + 7 * k)), st, kante=2, ton=0.05 - 0.03 * k)
        # Front: Rachen als Gesichtsoeffnung
        maul = f.poly((47, 24), (54, 20), (66, 20), (73, 24), (74, 33), (70, 41), (50, 41), (46, 33))
        f.form(f.dick(maul, 4), st, kante=3, relief=1.2)
        f.form(f.dick(maul, 2), M["blutstoff"], kante=1)
        f.loch(maul)
        for s in (-1, 1):
            f.form(f.poly((60 + s * 4, 18), (60 + s * 8, 10), (60 + s * 18, 8), (60 + s * 17, 18)), st, kante=2, rund=1)
            f.setz(f.poly((60 + s * 5, 18), (60 + s * 8, 13.4), (60 + s * 15, 12.4), (60 + s * 14, 18)), M["dunkel"].ton(1))
            f.glut(f.ellipse(60 + s * 10, 15.6, 2.6, 1.9), gl, 2, 0.6)
        f.glut(f.risse(f.rechteck(0, 0, 44, 40), 3, 13, 0.55) & (f.Y > 24), gl, 1, 0.25)
        # Moos
        mo = M["tang"]
        for (x, y, r) in ((6, 36, 5), (14, 39, 4), (118, 37, 5), (128, 33, 4), (152, 38, 5)):
            f.form(f.ellipse(x, y, r, r * 0.6), mo, kante=1, stil="fell")
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), st, kante=3, rund=1)
        for k in range(3):
            o.form(o.poly((14, 6 + 11 * k), (26, 6 + 11 * k), (20, 16 + 11 * k)), st, kante=2, ton=0.06)
        m.schale(f, o, M["futter"])
        # Brauen, Schnauze, Kiefer
        m.strecke((8.4, 9.6, 2.2), (13.0, 12.2, 2.6), 1.8, st, sym=True)
        m.kasten((6.6, 8.2, 0.6), (9.4, 10.6, 3.2), st, kante=2, rot=(-12, 0, 0))
        m.kasten((6.9, 7.9, 0.2), (7.7, 8.7, 1.2), M["dunkel"])
        m.kasten((8.3, 7.9, 0.2), (9.1, 8.7, 1.2), M["dunkel"])
        m.kasten((4.6, 8.0, 1.6), (11.4, 9.2, 3.4), st, kante=1)
        m.kasten((4.4, 1.6, 1.2), (11.6, 3.4, 4.4), st, kante=2)
        m.kasten((11.2, 2.0, 2.0), (13.2, 8.6, 4.6), st, sym=True, kante=2)
        # Zaehne
        for x, h, b in ((5.2, 2.6, 1.0), (6.6, 1.5, 0.8), (7.6, 1.1, 0.8), (8.6, 1.5, 0.8), (10.0, 2.6, 1.0)):
            m.kasten((x - b / 2 + 0.2, 8.1 - h, 1.8), (x + b / 2 + 0.2, 8.2, 2.5), za)
        for x, h in ((4.9, 3.2), (6.4, 1.4), (8.0, 1.2), (9.6, 1.4), (11.1, 3.2)):
            m.kasten((x - 0.5, 3.2, 1.5), (x + 0.5, 3.2 + h, 2.3), za)
        # Augen
        m.kasten((9.6, 8.7, 2.55), (11.4, 9.6, 2.9), gl, sym=True, rot=(0, 0, 16))
        # Hoerner, Ohren, Fluegelstummel
        m.kette([(10.6, 12.8, 5), (12.6, 15.6, 5.2), (14.8, 17.4, 7.4), (15.4, 17.6, 10.4), (14.4, 16.2, 12.6)], [2.2, 1.9, 1.5, 1.0], st, sym=True)
        oh = Flaeche(24, 20, samen=8)
        q = oh.poly((0, 8), (8, 2), (23, 0), (18, 8), (16, 13), (8, 16), (0, 18))
        oh.form(q, st, kante=2, aussen=False)
        oh.form(oh.poly((2, 10), (8, 6), (17, 3), (12, 9), (6, 13), (2, 14)), M["blutstoff"], kante=1)
        m.blatt(oh, (15.6, 8.6, 8.2), 6, 5, rot=(0, -28, 14), um=(13, 8.6, 8), sym=True)
        m.kasten((12.9, 6.4, 7), (13.8, 10.2, 9.6), st, sym=True, kante=1)
        fl = Flaeche(30, 32, samen=9)
        q = fl.poly((0, 30), (2, 14), (10, 4), (28, 0), (24, 8), (25, 13), (18, 14), (18, 20), (11, 20), (9, 27))
        fl.form(q, st, kante=2, aussen=False, ton=-0.05)
        for p in ((27, 1), (24, 12), (17, 19)):
            fl.gravur(fl.linie([(2, 27), p], 1.2), 0.6)
        m.blatt(fl, (14.6, 12.8, 13.2), 7.5, 8, rot=(0, 34, 0), um=(11, 11, 13), sym=True)
        # Rueckenkamm
        for k, (y, z, h) in enumerate(((13.0, 5.2, 2.2), (13.2, 8, 2.8), (12.8, 11, 2.4))):
            m.strecke((8, y, z), (8, y + h, z + 1.4), 1.8, st, b1=1.2, dreh=0)
            m.strecke((8, y + h * 0.8, z + 1.1), (8, y + h * 1.4, z + 2.2), 0.9, st)
        m.strecke((8, 10, 12.8), (8, 11.4, 15.2), 1.6, st)
        m.strecke((8, 6.4, 12.8), (8, 7.4, 14.8), 1.4, st)


mat("wasserstein", "stein", "#15161b", "#2f3138", "#55585f", "#82858a", "#b6b8b6")

SAETZE = {"taktgeber": Taktgeber, "federwerk": Federwerk, "blutpakt": Blutpakt, "schattenchor": Schattenchor,
          "wasserspeier_helm": Wasserspeier}
