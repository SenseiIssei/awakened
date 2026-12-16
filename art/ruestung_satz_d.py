# -*- coding: utf-8 -*-
"""Saetze: Eispalast, Ameisennest, Daemonenschloss, Die Leere."""
from ruestung_basis import *


def flocke(f, cx, cy, r, b=1.2):
    m = f.nichts()
    for i in range(6):
        w = math.radians(60 * i + 30)
        x, y = cx + r * math.cos(w), cy + r * math.sin(w)
        m |= f.linie([(cx, cy), (x, y)], b)
        for t in (0.5, 0.75):
            px, py = cx + r * t * math.cos(w), cy + r * t * math.sin(w)
            for s in (-1, 1):
                q = w + s * math.radians(55)
                l = r * 0.32 * (1.2 - t * 0.6)
                m |= f.linie([(px, py), (px + l * math.cos(q), py + l * math.sin(q))], b * 0.85)
    return m


class Frostkrone(Satz):
    akzent = "#a8e2fa"

    def brust(self):
        K, A = self.K, self.A
        ei, te, si, pe, gl, tu = M["eis"], M["tiefeis"], M["silber"], M["pelz"], M["frostglut"], M["frosttuch"]
        platte_rundum(K, tu)
        for x0 in (0, 48):
            for k in range(3):
                K.form(K.poly((x0 + 2, 6 + 12 * k), (x0 + 8, 2 + 12 * k), (x0 + 14, 6 + 12 * k), (x0 + 14, 13 + 12 * k), (x0 + 8, 17 + 12 * k), (x0 + 2, 13 + 12 * k)), te, kante=2)
        # Brustpanzer aus Facetten
        K.sym(K.poly((32, 8), (24, 4), (17, 7), (17, 18), (24, 24), (32, 20)), KV, ei, kante=2, relief=0.8)
        K.sym(K.poly((32, 8), (24, 4), (26, 13), (32, 20)), KV, ei, kante=1, ton=0.14, schatten=False)
        K.sym(K.poly((24, 4), (17, 7), (17, 18), (26, 13)), KV, ei, kante=1, ton=-0.1, schatten=False)
        for k in range(3):
            y = 22 + 6 * k
            K.form(K.poly((32, y - 2), (40 - k, y), (38 - k, y + 6), (32, y + 9), (26 + k, y + 6), (24 + k, y)), te, kante=2, ton=0.06)
            K.zier(K.linie([(24 + k, y), (32, y - 2), (40 - k, y)], 1.4), si)
        K.form(K.poly((32, 5), (37, 12), (32, 21), (27, 12)), si, kante=2, relief=1.3)
        K.glut(K.poly((32, 8), (34.8, 12.4), (32, 18), (29.2, 12.4)), gl, 3, 0.5)
        guertel(K, si, None, 41, 46)
        for x in range(4, 96, 8):
            K.form(K.poly((x - 2, 46), (x + 2, 46), (x, 41)), ei, kante=1, schatten=False)
        K.juwel(32, 43.5, 3, M["eis"], si, raute=True)
        # Ruecken: Mantel mit Schneeflocke
        u = umhang(K, tu, si, zipfel=0, falten=4)
        K.form(K.rechteck(64, -1, 96, 7), pe, kante=2, offen="o")
        K.glut(flocke(K, 80, 24, 13.5, 1.3) & K.rechteck(66, 8, 94, 46), gl, 1, 0.35)
        K.form(K.poly((80, 20), (83, 24), (80, 28), (77, 24)), si, kante=1)
        self.Ko.form(self.Ko.alles(), pe, kante=3, offen="u")
        self.Ku.form(self.Ku.alles(), tu)
        # Arme
        aermel(A, tu)
        A.form(bogenband(A, AA, 22, -2, 9, 3), pe, kante=2, offen="o")
        for (dx, h, b) in ((-9, 13, 3.4), (9, 13, 3.4), (-4.5, 18, 3.6), (4.5, 18, 3.6), (0, 23, 4.2)):
            A.form(A.poly((AA + dx - b, 3), (AA + dx, 0), (AA + dx + b, 3), (AA + dx + b * 0.9, h * 0.6), (AA + dx, h), (AA + dx - b * 0.9, h * 0.6)), ei, kante=1, relief=1.2, ton=0.02)
            A.misch(A.poly((AA + dx - b, 3), (AA + dx, 0), (AA + dx, h), (AA + dx - b * 0.9, h * 0.6)), (1, 1, 1), 0.22)
        A.juwel(AA, 6, 2.2, te, si, raute=True)
        stulpe(A, te, si, y0=30, y1=43, tief=-6, handschuh=tu)
        A.glut(flocke(A, AA, 36, 4, 1.0), gl, 1, 0.4)
        self.Ao.form(self.Ao.alles(), pe, kante=2)
        self.Au.form(self.Au.alles(), tu)

    def beine(self):
        H, L = self.H, self.L
        ei, te, si, pe, gl, tu = M["eis"], M["tiefeis"], M["silber"], M["pelz"], M["frostglut"], M["frosttuch"]
        platte_rundum(H, tu, 26, 48, offen="u")
        guertel(H, si, None, 29, 34)
        H.form(H.rechteck(-1, 34, 97, 38), pe, kante=1)
        H.juwel(32, 31.5, 3, ei, si, raute=True)
        hose(L, tu)
        for (x, h) in ((3, 20), (10, 23), (17, 19), (25, 22), (32, 16), (55, 18), (62, 21)):
            L.form(L.poly((x - 4, -1), (x + 4, -1), (x + 3, h * 0.7), (x, h), (x - 3, h * 0.7)), te, kante=2, offen="o", relief=1.1)
            L.misch(L.poly((x - 4, -1), (x, -1), (x, h), (x - 3, h * 0.7)), (1, 1, 1), 0.16)
        knie(L, ei, si, 26, 7, "raute")
        L.glut(L.poly((AV, 23.5), (AV + 1.6, 26), (AV, 28.5), (AV - 1.6, 26)), gl, 2)
        schienbein(L, te, si, 35)

    def schuhe(self):
        S = self.S
        ei, te, si, pe, gl, tu = M["eis"], M["tiefeis"], M["silber"], M["pelz"], M["frostglut"], M["frosttuch"]
        stiefel(S, tu, si, None, y0=29)
        S.form(S.rechteck(-1, 27, 65, 33), pe, kante=2)
        for (x, y0) in ((AV, 34), (AV - 6, 38), (AV + 6, 38)):
            S.form(S.poly((x, y0), (x + 4, y0 + 5), (x + 3, 47), (x - 3, 47), (x - 4, y0 + 5)), ei, kante=1, relief=1.2)
            S.misch(S.poly((x, y0), (x, 47), (x - 3, 47), (x - 4, y0 + 5)), (1, 1, 1), 0.2)
        S.form(S.poly((AA - 6, 47), (AA - 3, 38), (AA, 43), (AA + 3, 36), (AA + 6, 47)), te, kante=2)
        S.form(S.poly((AH - 5, 47), (AH, 37), (AH + 5, 47)), te, kante=2)
        S.zier(S.rechteck(-1, 45, 65, 47), si)
        sohle_flaeche(self.Su, te)
        self.Su.glut(flocke(self.Su, 8, 8, 5.5, 1), gl, 1, 0.3)

    def zier_brust(self, m):
        ei = M["eis"]
        for (x, z, h) in ((12.8, 8, 4.6), (14.4, 7, 3.6), (14.2, 9.4, 3.8), (15.6, 8.2, 2.8)):
            m.kristall((x, 13, z), (x + h * 0.3, 13 + h, z), 1.5, ei, sym=True)
        m.kasten((6.9, 8.4, 4.6), (9.1, 10.6, 5.4), M["frostglut"], rot=(0, 0, 45))

    def zier_schuhe(self, m):
        m.kristall((11, 2.2, 5.0), (11.1, 4.8, 3.6), 1.2, M["eis"], sym=True)

    def helm(self, m):
        ei, te, si, pe, gl, tu = M["eis"], M["tiefeis"], M["silber"], M["pelz"], M["frostglut"], M["frosttuch"]
        f = helmstreifen(self.samen)
        # nur Krone, Nacken und Wangen: Gesicht frei
        f.form(f.rechteck(-1, -1, 161, 18), te, kante=2, offen="o")
        f.form(f.rechteck(2, 14, 40, 41) & (f.X < 34) | f.rechteck(80, 14, 118, 41) & (f.X > 86) | f.rechteck(120, 14, 160, 41), tu, kante=2, offen="u")
        for k in range(8):
            x = 2 + 20 * k
            f.form(f.poly((x, 0), (x + 10, -1), (x + 18, 0), (x + 10, 12)), ei, kante=1, offen="o", ton=0.05)
        for x in (20, 100):
            f.form(f.poly((x, 14), (x + 7, 24), (x, 38), (x - 7, 24)), te, kante=2)
            f.misch(f.poly((x, 14), (x, 38), (x - 7, 24)), (1, 1, 1), 0.18)
        f.form(f.rechteck(120, 30, 160, 41) | f.rechteck(2, 33, 34, 41) | f.rechteck(86, 33, 118, 41), pe, kante=2, offen="u")
        f.form(f.poly((40, 12), (80, 12), (80, 17), (66, 18), (60, 23), (54, 18), (40, 17)), si, kante=1, relief=1.3)
        f.glut(flocke(f, 140, 21, 8.5, 1.1), gl, 1, 0.35)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), te, kante=3)
        o.form(o.poly((20, 6), (34, 20), (20, 34), (6, 20)), ei, kante=2)
        m.schale(f, o, M["futter"])
        # Silberreif
        m.kasten((2.4, 9.4, 2.4), (13.6, 10.8, 13.6), si, ohne="up down", kante=1)
        m.kasten((2.4, 10.5, 2.4), (13.6, 10.8, 13.6), si, nur=("up",))
        m.kasten((6.8, 8.8, 1.6), (9.2, 11.2, 2.6), si, rot=(0, 0, 45), kante=1)
        m.kasten((7.2, 9.2, 1.3), (8.8, 10.8, 2.0), gl, rot=(0, 0, 45))
        # Eiszacken: vorn hoch, seitlich gestaffelt, nach aussen geneigt
        for (x, z, h, b) in ((8, 2.7, 10.4, 2.0), (5.6, 2.8, 7.0, 1.6), (3.6, 3.2, 5.0, 1.5), (2.8, 5.6, 7.4, 1.8), (2.8, 8.2, 5.0, 1.5), (2.9, 10.8, 6.6, 1.7)):
            for sp in (False, True) if abs(x - 8) > 0.1 else (False,):
                xx = 16 - x if sp else x
                nx = (xx - 8) * 0.032 * h
                nz = (z - 8) * 0.022 * h
                m.kristall((xx, 9.8, z), (xx + nx, 10.2 + h, z + nz), b, ei)
        for x, h in ((5.6, 5.0), (8, 7.4), (10.4, 5.0)):
            m.kristall((x, 9.8, 13.3), (x + (x - 8) * 0.25, 10 + h, 14.6), 1.6, te)
        for x in (5.6, 10.4):
            m.kasten((x - 0.3, 10.4, 2.1), (x + 0.3, 12.4, 2.5), gl)
        # Eiszapfen an den Schlaefen
        for (y, z, l) in ((9.4, 5.2, 3.2), (9.4, 6.8, 4.6), (9.4, 8.4, 3.0)):
            m.strecke((13.5, y, z), (13.5, y - l * 0.6, z), 0.8, ei, sym=True, dreh=45)
            m.strecke((13.5, y - l * 0.6, z), (13.5, y - l, z), 0.4, ei, sym=True, ton=0.1)
        # Pelzkragen
        m.kasten((2.2, 2.4, 11.4), (13.8, 4.8, 14.2), pe, kante=2)
        m.kasten((12.4, 2.6, 6.4), (14.0, 4.6, 11.6), pe, sym=True, kante=2)


class Winterthron(Satz):
    """Mantel des Winterthrons: nur die Brust."""
    akzent = "#dff6ff"

    def brust(self):
        K, A = self.K, self.A
        ei, te, si, pe, gl, tu, go = M["eis"], M["tiefeis"], M["silber"], M["pelz"], M["frostglut"], M["frosttuch"], M["altgold"]
        platte_rundum(K, tu, offen="ou")
        # offener Koenigsmantel vorn
        K.form(K.rechteck(24, -1, 40, 49), te, kante=2, offen="ou", ton=-0.06)
        for k in range(4):
            y = 14 + 8 * k
            K.form(K.poly((32, y), (38, y + 4), (32, y + 9), (26, y + 4)), ei, kante=1, relief=1.1)
            K.misch(K.poly((32, y), (32, y + 9), (26, y + 4)), (1, 1, 1), 0.2)
        K.sym(K.rechteck(16, -1, 26, 49), KV, tu, kante=2, offen="ou", ton=0.05)
        K.sym(K.rechteck(24, -1, 28, 49), KV, pe, kante=1, offen="ou")
        for y in (10, 22, 34):
            K.sym(K.ellipse(26, y, 1) , KV, M["dunkel"], kante=1, umriss=False, schatten=False)
        # Silberstickerei
        for k in range(3):
            K.setz(flocke(K, 20, 18 + 12 * k, 3.6, 1.0) | flocke(K, 44, 18 + 12 * k, 3.6, 1.0), si.ton(6))
        # Hermelinkragen mit Amulett
        K.form(K.ellipse(32, -2, 20, 14) & (K.Y > -1), pe, kante=3, offen="o", rund=1)
        for (x, y) in ((20, 4), (25, 8), (39, 8), (44, 4), (32, 2)):
            K.setz(K.rechteck(x, y, x + 1, y + 2), M["dunkel"].ton(5))
        K.form(K.linie([(22, 8), (28, 13), (32, 15), (36, 13), (42, 8)], 1.8), si, kante=1, relief=1.3)
        K.form(K.poly((32, 11), (38, 18), (32, 27), (26, 18)), si, kante=2, relief=1.4)
        K.glut(K.poly((32, 14), (35.6, 18.2), (32, 24), (28.4, 18.2)), gl, 3, 0.6)
        K.form(K.rechteck(-1, 43, 97, 49), pe, kante=2, offen="u")
        for x in range(3, 96, 9):
            K.setz(K.rechteck(x, 45, x + 1, 47), M["dunkel"].ton(5))
        # Ruecken: Thronlehne aus Eis mit Frostrose
        for i, (dx, h, b) in enumerate(((-12, 20, 3.4), (12, 20, 3.4), (-7, 28, 3.6), (7, 28, 3.6), (0, 36, 4.4))):
            y1 = 42
            q = K.poly((80 + dx - b, y1), (80 + dx - b, y1 - h * 0.78), (80 + dx, y1 - h), (80 + dx + b, y1 - h * 0.78), (80 + dx + b, y1))
            K.form(q, te if i < 2 else ei, kante=2, relief=1.1)
            K.misch(K.poly((80 + dx - b, y1), (80 + dx - b, y1 - h * 0.78), (80 + dx, y1 - h), (80 + dx, y1)), (1, 1, 1), 0.18)
        K.form(K.ellipse(80, 25, 8.4), si, kante=2, relief=1.3)
        K.form(K.ellipse(80, 25, 6.6), tu, kante=1, ton=-0.2, schatten=False)
        K.glut(flocke(K, 80, 25, 6, 1.1), gl, 1, 0.5)
        K.form(K.rechteck(64, -1, 96, 6), pe, kante=2, offen="o")
        self.Ko.form(self.Ko.alles(), pe, kante=3, offen="u")
        self.Ku.form(self.Ku.alles(), tu)
        # Arme: weite Aermel mit Pelz und Eis
        aermel(A, tu)
        for x in (8, 24, 40, 56):
            A.setz(flocke(A, x, 25, 6, 1.0), si.ton(6))
        q = bogenband(A, AA, 22, -2, 12, 4)
        A.form(q, pe, kante=3, offen="o", rund=0.8)
        for (x, y) in ((AA - 12, 4), (AA - 4, 8), (AA + 5, 5), (AA + 13, 8)):
            A.setz(A.rechteck(x, y, x + 1, y + 2), M["dunkel"].ton(5))
        for (dx, h, b) in ((-6, 9, 2.6), (6, 9, 2.6), (0, 14, 3.2)):
            A.form(A.poly((AA + dx - b, -1), (AA + dx + b, -1), (AA + dx + b, h * 0.6), (AA + dx, h), (AA + dx - b, h * 0.6)), ei, kante=1, offen="o", relief=1.2)
            A.misch(A.poly((AA + dx - b, -1), (AA + dx, -1), (AA + dx, h), (AA + dx - b, h * 0.6)), (1, 1, 1), 0.22)
        A.form(A.rechteck(-1, 36, 65, 43), pe, kante=2)
        A.zier(A.rechteck(-1, 34, 65, 36), si)
        A.form(A.rechteck(-1, 43, 65, 49), te, kante=1, offen="u")
        A.juwel(AA, 30, 2.2, ei, si, raute=True)
        self.Ao.form(self.Ao.alles(), pe, kante=3)
        self.Au.form(self.Au.alles(), te)

    def zier_brust(self, m):
        ei, te, pe, gl, si = M["eis"], M["tiefeis"], M["pelz"], M["frostglut"], M["silber"]
        for (x, h, b) in ((8, 7.0, 1.9), (10.2, 5.2, 1.6), (12.2, 3.2, 1.4)):
            for s in ((1,) if x == 8 else (1, -1)):
                xx = x if s > 0 else 16 - x
                m.kristall((xx, 9.4, 11.4), (xx + (xx - 8) * 0.4, 12.2 + h, 12.0), b, ei)
        m.kasten((3.2, 12.4, 4.8), (12.8, 14.6, 11.2), pe, ohne="down", kante=2)
        m.kasten((11.4, 11.8, 4.5), (16.4, 14.9, 11.5), pe, rot=(0, 0, -16), um=(12.2, 14, 8), sym=True, kante=2)
        for (x, z, h) in ((14.2, 7, 3.0), (15.4, 8.8, 2.4)):
            m.kristall((x, 13.6, z), (x + 1.2, 13.6 + h, z), 1.2, ei, sym=True)
        m.kasten((6.8, 8.0, 4.4), (9.2, 10.4, 5.3), si, rot=(0, 0, 45))
        m.kasten((7.3, 8.5, 4.1), (8.7, 9.9, 5.0), gl, rot=(0, 0, 45))


class Schwarmpanzer(Satz):
    akzent = "#ffb33a"

    def brust(self):
        K, A = self.K, self.A
        kf, kh, be, gl, le = M["kaefer"], M["kaefer_hell"], M["bernstein"], M["bernglut"], M["dunkelleder"]
        platte_rundum(K, kf, ton=-0.08)
        # Segmente an den Seiten
        for x0 in (0, 48):
            for k in reversed(range(6)):
                K.form(bogenband(K, x0 + 8, 9, 2 + 7 * k - 2, 8 + 7 * k, 2), kf, kante=2, rund=0.8, ton=0.02)
        # Brust: zwei Fluegeldecken, V-foermig, hell gerandet
        for k in reversed(range(4)):
            y = 1 + 7 * k
            b = 15 - 1.4 * k
            q = K.poly((32 - b, y), (32, y + 5), (32 + b, y), (32 + b - 0.6, y + 8), (32, y + 15), (32 - b + 0.6, y + 8))
            K.form(q, kf, kante=2, rund=1.2, ton=0.06 - 0.02 * k)
            K.zier(q & ~K.schieb(q, 0, -2) & (K.Y > y + 6), kh)
        K.form(K.poly((32, 0), (36, 6), (35, 16), (32, 20), (29, 16), (28, 6)), kh, kante=2, rund=1.4)
        K.form(K.ellipse(32, 9, 4, 5), M["messing"], kante=1)
        K.glut(K.ellipse(32, 9, 2.9, 3.9), gl, 3, 0.5)
        K.setz(K.ellipse(31, 7.4, 0.9), M["bernglut"].ton(7))
        # Bernsteinwaben
        for (x, y) in ((24, 25), (27, 29), (40, 25), (37, 29), (32, 33), (24, 33), (40, 33)):
            K.form(K.poly((x, y - 2.8), (x + 2.5, y - 1.4), (x + 2.5, y + 1.4), (x, y + 2.8), (x - 2.5, y + 1.4), (x - 2.5, y - 1.4)), be, kante=1, relief=1.2, schatten=False)
        guertel(K, kh, None, 41, 46)
        K.form(K.poly((32, 38), (37, 42), (35, 48), (29, 48), (27, 42)), kf, kante=2, rund=1)
        K.sym(K.poly((30, 40), (26, 37), (24, 41), (27, 45), (26, 41)), KV, kh, kante=1, relief=1.3)
        # Ruecken: Deckfluegel mit Naht und geaderten Hautfluegeln darunter
        hf = K.poly((80, 22), (92, 30), (94, 48), (84, 48)) | K.poly((80, 22), (68, 30), (66, 48), (76, 48))
        K.form(hf, M["bernstein"], kante=1, ton=0.12, offen="u")
        for s in (-1, 1):
            for (x, y) in ((12, 34), (13, 42), (9, 46), (5, 47)):
                K.mal(K.linie([(80, 23), (80 + s * x, y)], 0.9) & hf, 0.6)
        K.sym(K.poly((80, 1), (92, 2), (95, 12), (93, 28), (86, 40), (82, 34), (80, 24)), KH, kf, kante=3, rund=2, ton=0.06)
        for (x, y, r) in ((87, 10, 3.0), (90, 20, 2.4), (85, 26, 2.2)):
            K.sym(K.ellipse(x, y, r), KH, be, kante=1, relief=1.2)
        for x in (84, 88):
            g = K.linie([(x, 4), (x + 1.5, 18), (x - 1, 34)], 1)
            K.gravur(g); K.gravur(K.spiegel(g, KH))
        K.form(K.poly((76, -1), (84, -1), (82.6, 7), (80, 10), (77.4, 7)), kh, kante=2, offen="o", rund=1)
        self.Ko.form(self.Ko.alles(), kf, kante=3, offen="u", rund=1)
        self.Ko.form(self.Ko.ring(16, 8, 12, 4, 8), kh, kante=2)
        self.Ku.form(self.Ku.alles(), kf)
        # Arme: ueberlappende Chitinringe mit Dornen
        aermel(A, kf, ton=-0.1)
        for k in reversed(range(4)):
            A.form(A.rechteck(-1, 16 + 5 * k - 2, 65, 21 + 5 * k), kf, kante=2, rund=0.6)
        schulter(A, kf, kh, lagen=2, hoehe=8, b=21, tief=6)
        for (dx, y) in ((-10, 8), (0, 10), (10, 8)):
            A.form(A.poly((AA + dx - 2.4, y - 6), (AA + dx + 2.4, y - 6), (AA + dx, y + 3)), kh, kante=1, relief=1.4)
        A.glut(A.ellipse(AA, 1.6, 2.4), gl, 2, 0.5)
        stulpe(A, kf, kh, y0=31, y1=44, tief=-6, handschuh=le)
        for x in (AA - 5, AA + 5):
            A.form(A.poly((x - 1.4, 34), (x + 1.4, 34), (x, 41)), kh, kante=1, relief=1.3)
        self.Ao.form(self.Ao.alles(), kf, kante=3, rund=1.4)
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        kf, kh, be, gl, le = M["kaefer"], M["kaefer_hell"], M["bernstein"], M["bernglut"], M["dunkelleder"]
        platte_rundum(H, kf, 26, 48, offen="u")
        guertel(H, kh, None, 29, 34)
        H.juwel(32, 31.5, 3, be, M["messing"])
        L.form(L.alles(), kf, kante=1, offen="ou", ton=-0.1)
        for k in reversed(range(4)):
            q = bogenband(L, 16, 24, 5 * k - 2, 5 + 5 * k, 3)
            L.form(q, kf, kante=2, offen="o" if not k else "", rund=0.6, ton=0.03)
            L.zier(q & ~L.schieb(q, 0, -1) & (L.Y > 2 + 5 * k), kh)
        L.form(L.poly((AV - 7, 22), (AV, 19), (AV + 7, 22), (AV + 4, 30), (AV, 33), (AV - 4, 30)), kh, kante=2, rund=1.6)
        L.glut(L.ellipse(AV, 25.5, 2.2, 2.8), gl, 2)
        for k in reversed(range(3)):
            L.form(bogenband(L, AV, 9, 33 + 5 * k - 1, 38 + 5 * k, 2), kf, kante=2, rund=0.8, offen="u" if k == 2 else "")
        for y in (36, 41):
            L.form(L.poly((AA - 1, y), (AA + 3, y + 1), (AA - 4, y + 5)), kh, kante=1, relief=1.3)

    def schuhe(self):
        S = self.S
        kf, kh, be, gl, le = M["kaefer"], M["kaefer_hell"], M["bernstein"], M["bernglut"], M["dunkelleder"]
        S.form(S.rechteck(-1, 30, 65, 49), kf, kante=2, offen="u")
        for k in reversed(range(3)):
            q = S.rechteck(-1, 30 + 5 * k - 1, 65, 35 + 5 * k)
            S.form(q, kf, kante=2, ton=0.05 - 0.03 * k, rund=0.6)
            S.zier(S.rechteck(-1, 34 + 5 * k, 65, 35 + 5 * k), kh)
        for s in (-1, 1):
            S.form(S.poly((AV + s * 1, 40), (AV + s * 8, 40), (AV + s * 7, 46), (AV + s * 2, 49), (AV + s * 4, 44)), kh, kante=1, offen="u", relief=1.3)
        S.glut(S.ellipse(AV, 37, 1.6), gl, 2, 0.5)
        S.form(S.poly((AA - 3, 30), (AA + 3, 30), (AA, 24)), kh, kante=1, relief=1.4, aussen=True)
        S.form(S.poly((AH - 3, 30), (AH + 3, 30), (AH, 24)), kh, kante=1, relief=1.4, aussen=True)
        S.form(S.rechteck(-1, 46, 65, 49), le, kante=1, offen="u")
        sohle_flaeche(self.Su, le)

    def zier_brust(self, m):
        kf, kh, gl = M["kaefer"], M["kaefer_hell"], M["bernglut"]
        m.kette([(13.4, 14.4, 8), (14.8, 16.4, 7.4), (16.4, 17.0, 6.4)], [1.5, 0.9], kh, sym=True)
        m.kasten((12.4, 11.6, 4.7), (16.5, 14.9, 11.3), kf, rot=(0, 0, -18), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((8.2, 3.4, 10.5), (12.6, 13.6, 12.0), kf, rot=(6, -8, 4), sym=True, kante=2)
        m.kasten((7.1, 9.4, 4.8), (8.9, 12.2, 5.4), gl)

    def helm(self, m):
        kf, kh, be, gl, le = M["kaefer"], M["kaefer_hell"], M["bernstein"], M["bernglut"], M["dunkelleder"]
        f = helmstreifen(self.samen)
        helm_grund(f, kf, kante=3)
        for x0 in (0, 80):
            for k in range(3):
                f.form(bogenband(f, x0 + 20, 21, 12 * k - 2, 10 + 12 * k, 4), kf, kante=3, rund=1.2, offen="o" if not k else "", ton=0.04 - 0.03 * k)
                f.zier(f.bogen(x0 + 20, 8 + 12 * k, 21, 20, 160, 1.2, ry=7) & f.rechteck(x0, 0, x0 + 40, 40), kh)
        for k in range(4):
            f.form(f.poly((124 + 2 * k, 10 * k - 1), (156 - 2 * k, 10 * k - 1), (152 - 2 * k, 8 + 10 * k), (140, 12 + 10 * k), (128 + 2 * k, 8 + 10 * k)), kf, kante=2, rund=1.2, ton=0.04)
        # Gesicht: Stirnplatte, Wangen; Mitte offen
        f.form(f.poly((42, 0), (78, 0), (79, 12), (60, 19), (41, 12)), kf, kante=3, rund=1.2, offen="o", ton=0.04)
        f.zier(f.linie([(41, 12), (60, 19), (79, 12)], 2), kh)
        auss = f.poly((48, 18), (60, 21), (72, 18), (72, 30), (66, 41), (54, 41), (48, 30))
        f.loch(auss)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), kf, kante=3, rund=1.6)
        o.gravur(o.rechteck(19.5, 0, 20.5, 40))
        for (x, y, r) in ((11, 14, 4), (12, 28, 3)):
            o.sym(o.ellipse(x, y, r), 20, be, kante=1, relief=1.2)
        m.schale(f, o, M["futter"])
        # Kuppel
        m.kasten((3.6, 12.9, 3.4), (12.4, 14.0, 12.4), kf, kante=2)
        m.kasten((4.8, 13.8, 4.8), (11.2, 15.0, 11.4), kf, kante=2, ton=0.05)
        # Facettenaugen
        def auge(g, r):
            g.form(g.alles(), be, kante=1, relief=1.0, ton=0.05)
            for yy in range(0, g.h, 3):
                for xx in range((yy // 3 % 2) * 2, g.w, 4):
                    g.mal(g.rechteck(xx, yy, xx + 1, yy + 1), 0.55)
            g.setz(g.ellipse(g.w * 0.3, g.h * 0.25, max(1, g.w * 0.12)), M["bernglut"].ton(7))
        m.kasten((11.0, 6.6, 1.8), (14.4, 11.4, 5.8), auge, rot=(0, -24, 10), sym=True, licht=9)
        m.kasten((11.4, 6.0, 2.4), (14.0, 12.0, 5.4), kh, rot=(0, -24, 10), um=(12.7, 9, 3.8), sym=True)
        # Mandibeln
        m.kette([(11.6, 4.8, 2.6), (12.6, 3.6, 0.2), (11.4, 2.8, -1.8), (9.0, 2.6, -2.2)], [1.9, 1.6, 1.0], kh, sym=True, spitze=kf)
        m.kasten((10.2, 3.2, -0.6), (10.9, 3.9, 0.4), kf, sym=True, rot=(0, 30, 0))
        m.kasten((5.2, 2.2, 2.2), (10.8, 3.4, 3.2), kf, kante=1)
        # Fuehler
        m.kette([(9.6, 13.4, 3.4), (10.8, 16.8, 2.0), (13.0, 18.6, 0.4), (15.2, 18.2, -1.4)], [0.8, 0.65, 0.55], kh, sym=True)
        m.kasten((14.8, 17.6, -2.2), (16.0, 18.8, -1.0), gl, sym=True, rot=(20, 20, 20))
        m.kasten((10.4, 16.4, 1.6), (11.2, 17.2, 2.4), kf, sym=True)
        # Dornen am Hinterkopf
        for (y, z, l) in ((13.6, 10.6, 3.0), (11.4, 12.9, 3.2), (8, 13, 2.4)):
            m.strecke((8, y, z), (8, y + l * 0.5, z + l), 1.3, kh)
        for (y, z) in ((11.6, 10.6), (9.0, 11.4)):
            m.strecke((12.9, y, z), (14.9, y + 0.8, z + 1.8), 1.1, kh, sym=True)
        m.kasten((7.2, 10.6, 2.2), (8.8, 12.6, 3.0), be, rot=(0, 0, 45), kante=1)
        m.kasten((7.5, 10.9, 1.9), (8.5, 12.3, 2.4), gl, rot=(0, 0, 45))


class Glutherz(Satz):
    akzent = "#ff6a1a"

    def brust(self):
        K, A = self.K, self.A
        ob, sl, la, go = M["obsidian"], M["schlacke"], M["lava"], M["bronze"]
        platte_rundum(K, sl)
        r = K.risse(K.rechteck(-1, 0, 97, 48), 1, 9, 0.9)
        K.glut(r, la, 1, 0.45)
        # Platten mit gluehenden Fugen
        for x0 in (0, 48):
            for k in range(3):
                K.form(K.poly((x0 + 1, 3 + 13 * k), (x0 + 14, 1 + 13 * k), (x0 + 15, 10 + 13 * k), (x0 + 8, 14 + 13 * k), (x0 + 2, 11 + 13 * k)), ob, kante=2)
        K.sym(K.poly((17, 1), (28, 2), (30, 8), (27, 17), (22, 22), (16, 18)), KV, ob, kante=3, ton=0.04)
        K.sym(K.poly((17, 22), (22, 24), (27, 20), (28, 28), (22, 32), (17, 30)), KV, ob, kante=2)
        for k in range(2):
            K.sym(K.poly((31.4, 30 + 6 * k), (24 + k, 33 + 5.4 * k), (25 + k, 38 + 5 * k), (31.4, 36 + 6 * k)), KV, ob, kante=2, ton=-0.02)
        # brennendes Herz
        K.form(K.poly((32, 5), (38, 8), (40, 14), (37, 21), (32, 27), (27, 21), (24, 14), (26, 8)), ob, kante=2, ton=-0.12)
        herz = K.ellipse(29.6, 13, 3.4, 3.6) | K.ellipse(34.4, 13, 3.4, 3.6) | K.poly((26.5, 14.5), (37.5, 14.5), (32, 23))
        K.glut(herz, la, 4, 0.65)
        K.setz(K.linie([(32, 11), (31, 15), (33, 18), (32, 22)], 1.1), la.ton(7))
        for (dx, dy) in ((-6, -3), (6, -3), (-7, 6), (7, 6)):
            K.glut(K.linie([(32 + dx * 0.6, 14 + dy * 0.6), (32 + dx * 1.2, 14 + dy * 1.4), (32 + dx * 1.7, 14 + dy * 1.6)], 1.0), la, 2, 0.5)
        # Kettenguertel
        guertel(K, go, None, 41, 46)
        K.form(K.poly((32, 38), (38, 42), (36, 48), (28, 48), (26, 42)), ob, kante=2)
        K.sym(K.poly((28, 41), (31, 43.5), (28.5, 44.5)), KV, la, kante=1, schatten=False)
        # Ruecken: flammende Wirbelsaeule
        K.form(K.rechteck(65, 1, 95, 41), ob, kante=3, ton=-0.04)
        for s in (-1, 1):
            for k in range(4):
                y = 34 - 9 * k
                K.form(K.poly((80 + s * 3, y), (80 + s * 8, y - 5), (80 + s * 14, y - 12), (80 + s * 12, y - 2), (80 + s * 6, y + 4)), ob, kante=2, relief=1.2, ton=0.06)
                K.glut(K.linie([(80 + s * 4, y + 1), (80 + s * 8, y - 2), (80 + s * 12, y - 8)], 1.0), la, 2, 0.45)
        K.glut(K.poly((80, 1), (82.4, 8), (81.6, 14), (83, 22), (81.4, 30), (82, 40), (80, 46), (78, 40), (78.6, 30), (77, 22), (78.4, 14), (77.6, 8)), la, 3, 0.55)
        for k in range(6):
            K.form(K.poly((77.4, 4 + 6.6 * k), (82.6, 4 + 6.6 * k), (80, 9 + 6.6 * k)), ob, kante=1, relief=1.4)
        self.Ko.form(self.Ko.alles(), ob, kante=3, offen="u")
        self.Ko.glut(self.Ko.risse(self.Ko.alles(), 2, 8, 0.8), la, 1, 0.4)
        self.Ku.form(self.Ku.alles(), sl)
        # Arme
        aermel(A, sl)
        A.glut(A.risse(A.alles(), 3, 8, 0.9), la, 1, 0.45)
        schulter(A, ob, None, lagen=2, hoehe=10, b=21, tief=5, spitz=True)
        for (dx, h) in ((-9, 8), (9, 8), (0, 12)):
            A.form(A.poly((AA + dx - 3, h + 2), (AA + dx - 1.5, 1), (AA + dx + 1.5, 1), (AA + dx + 3, h + 2), (AA + dx, h + 5)), ob, kante=1, relief=1.4, ton=0.1)
        A.glut(A.linie([(AA - 14, 9), (AA - 5, 13), (AA, 17), (AA + 5, 13), (AA + 14, 9)], 1.2), la, 2, 0.5)
        stulpe(A, ob, None, y0=30, y1=45, tief=-7, handschuh=sl)
        A.glut(A.linie([(AA, 28), (AA - 1, 33), (AA + 2, 37), (AA, 43)], 1.1) | A.linie([(AV, 32), (AV + 2, 37), (AV - 1, 43)], 1.0), la, 2, 0.5)
        for x in (19, 24, 29):
            A.form(A.poly((x - 2, 44), (x + 2, 44), (x, 49)), ob, kante=1, offen="u")
        self.Ao.form(self.Ao.alles(), ob, kante=3)
        self.Ao.glut(self.Ao.risse(self.Ao.alles(), 4, 8, 0.8), la, 1, 0.4)
        self.Au.form(self.Au.alles(), sl)

    def beine(self):
        H, L = self.H, self.L
        ob, sl, la, go = M["obsidian"], M["schlacke"], M["lava"], M["bronze"]
        platte_rundum(H, sl, 26, 48, offen="u")
        guertel(H, go, None, 29, 35)
        H.form(H.poly((32, 27), (38, 31), (36, 40), (32, 44), (28, 40), (26, 31)), ob, kante=2)
        H.glut(H.poly((29, 32), (31.4, 34), (29.4, 35)) | H.poly((35, 32), (32.6, 34), (34.6, 35)) | H.linie([(29.5, 38), (32, 39.5), (34.5, 38)], 1.2), la, 2)
        hose(L, sl)
        L.glut(L.risse(L.alles(), 5, 8, 0.9), la, 1, 0.45)
        schenkel(L, ob, None, 1, 20, lagen=2)
        L.form(L.poly((AH - 8, 2), (AH + 8, 2), (AH + 5, 18), (AH - 5, 18)), ob, kante=2)
        knie(L, ob, None, 25, 8, "raute")
        L.glut(L.poly((AV - 4, 24), (AV - 1, 25.5), (AV - 3.6, 26.5)) | L.poly((AV + 4, 24), (AV + 1, 25.5), (AV + 3.6, 26.5)), la, 2)
        L.form(L.poly((AV - 2, 20), (AV, 13), (AV + 2, 20)), ob, kante=1, relief=1.4, ton=0.1)
        schienbein(L, ob, None, 35)

    def schuhe(self):
        S = self.S
        ob, sl, la, go = M["obsidian"], M["schlacke"], M["lava"], M["bronze"]
        stiefel(S, sl, ob, None, y0=29)
        S.glut(S.risse(S.rechteck(-1, 30, 65, 46), 6, 7, 0.9), la, 1, 0.45)
        S.form(S.poly((AV - 8, 37), (AV - 6, 28), (AV, 23), (AV + 6, 28), (AV + 8, 37), (AV, 42)), ob, kante=2, relief=1.1, aussen=True)
        S.glut(S.linie([(AV, 27), (AV - 1.5, 32), (AV + 1, 36), (AV, 40)], 1.1), la, 2)
        for x in (18.6, 24, 29.4):
            S.form(S.poly((x - 2.6, 41), (x + 2.6, 41), (x + 1.4, 46), (x, 49), (x - 1.4, 46)), ob, kante=1, offen="u", relief=1.3, ton=0.06)
        for x in (AA, AI):
            S.form(S.poly((x - 7, 30), (x + 7, 30), (x + 5, 42), (x, 45), (x - 5, 42)), ob, kante=2)
        S.form(S.poly((AH - 6, 30), (AH + 6, 30), (AH + 3, 40), (AH, 44), (AH - 3, 40)), ob, kante=2)
        S.glut(S.rechteck(-1, 45, 65, 46), la, 1, 0.4)
        sohle_flaeche(self.Su, sl)
        self.Su.glut(self.Su.risse(self.Su.alles(), 7, 6, 0.9), la, 1)

    def zier_brust(self, m):
        ob, la = M["obsidian"], M["lava"]
        for (x, z, h) in ((13.2, 6.6, 3.4), (14.6, 8, 4.8), (13.6, 9.6, 3.2)):
            m.kette([(x, 13, z), (x + 0.6, 13 + h * 0.6, z), (x + 1.6, 13 + h, z)], [1.5, 0.9], ob, sym=True)
        m.kasten((7, 8.6, 4.6), (9, 10.6, 5.4), la, rot=(0, 0, 45))
        for k in range(4):
            m.strecke((8, 12 - 2.8 * k, 10.6), (8, 13.6 - 2.8 * k, 12.8), 1.1, ob)

    def helm(self, m):
        ob, sl, la, go = M["obsidian"], M["schlacke"], M["lava"], M["bronze"]
        f = helmstreifen(self.samen)
        helm_grund(f, sl)
        f.glut(f.risse(f.alles(), 8, 12, 0.9), la, 1, 0.45)
        for x0, sp in ((0, False), (80, True)):
            v = (lambda x: x0 + (40 - x if sp else x))
            f.form(f.poly((v(2), 1), (v(22), 2), (v(20), 16), (v(3), 18)), ob, kante=3, ton=0.02)
            f.form(f.poly((v(25), 1), (v(39), 1), (v(39), 14), (v(24), 18)), ob, kante=3, ton=0.05)
            f.form(f.poly((v(3), 21), (v(22), 19), (v(27), 30), (v(20), 40), (v(3), 40)), ob, kante=3, offen="u")
            f.form(f.poly((v(26), 20), (v(39), 18), (v(39), 34), (v(30), 30)), ob, kante=2, ton=-0.04)
        f.form(f.poly((122, 2), (138, 2), (138, 38), (126, 34)), ob, kante=3)
        f.form(f.poly((158, 2), (142, 2), (142, 38), (154, 34)), ob, kante=3)
        # Front: Daemonenfratze
        f.setz(f.rechteck(41, 6, 79, 40), M["dunkel"].ton(1))
        f.form(f.poly((41, -1), (79, -1), (79, 12), (66, 17), (60, 22), (54, 17), (41, 12)), ob, kante=3, offen="o", ton=0.05)
        for s in (-1, 1):
            e = f.poly((60 + s * 4, 19.5), (60 + s * 16, 14), (60 + s * 17, 19), (60 + s * 10, 23))
            f.glut(e, la, 3, 0.6)
            f.setz(f.ellipse(60 + s * 10, 18.6, 1.1, 2.2), M["dunkel"].ton(0))
            f.form(f.poly((60 + s * 20, 22), (60 + s * 11, 25), (60 + s * 3, 24), (60 + s * 2, 29), (60 + s * 14, 29), (60 + s * 20, 27)), ob, kante=2, ton=0.04)
        # Maul
        f.glut(f.poly((45, 30), (60, 32), (75, 30), (72, 37), (60, 40), (48, 37)), la, 2, 0.5)
        for i in range(7):
            x = 46.5 + 4.5 * i
            f.form(f.poly((x - 2.2, 29), (x + 2.2, 29), (x, 35)), ob, kante=1, relief=1.3, ton=0.1)
            if i < 6:
                f.form(f.poly((x + 0.2, 41), (x + 4.2, 41), (x + 2.2, 35.5)), ob, kante=1, relief=1.3, ton=0.1)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), sl, kante=2)
        o.glut(o.risse(o.alles(), 9, 13, 1.0), la, 1, 0.5)
        for (a_, b_) in ((3, 18), (22, 37)):
            o.form(o.poly((a_, 3), (b_, 3), (b_ - 1, 20), (a_ + 2, 18)), ob, kante=3)
            o.form(o.poly((a_ + 2, 21), (b_ - 1, 23), (b_, 37), (a_, 37)), ob, kante=3)
        m.schale(f, o, M["futter"])
        # Augen und Maul plastisch
        m.kasten((9.0, 8.2, 2.75), (12.0, 8.9, 3.1), la, rot=(0, 0, 16), sym=True)
        m.strecke((8.2, 8.8, 2.4), (13.2, 10.8, 2.2), 1.5, ob, sym=True)
        m.kasten((7.2, 5.8, 1.9), (8.8, 9.4, 3.2), ob, rot=(0, 45, 0), um=(8, 7, 2.8))
        m.kasten((11.2, 4.6, 2.2), (13.6, 8.0, 5.4), ob, sym=True, rot=(0, 12, 0), kante=2)
        m.kasten((4.6, 1.8, 1.8), (11.4, 3.4, 3.6), ob, kante=2)
        m.kette([(10.6, 2.6, 2.2), (11.4, 4.2, 1.2), (11.0, 6.0, 1.0)], [1.1, 0.7], ob, sym=True)
        # grosse geschwungene Hoerner mit gluehenden Ringen
        m.kette([(11.8, 11.6, 6.4), (15.2, 12.8, 5.8), (17.4, 15.8, 5.0), (17.0, 19.6, 4.4), (14.8, 22.4, 4.2)], [2.8, 2.4, 1.9, 1.2], ob, sym=True, dreh=20)
        m.strecke((15.0, 12.6, 5.85), (15.6, 13.3, 5.7), 2.75, la, sym=True, dreh=20)
        m.strecke((17.35, 15.6, 5.05), (17.35, 16.2, 4.95), 2.2, la, sym=True, dreh=20)
        # Kamm aus Lavasplittern
        for (z, h, b) in ((4.6, 2.8, 1.3), (6.8, 4.0, 1.5), (9, 3.6, 1.4), (11.2, 2.6, 1.2)):
            m.strecke((8, 12.8, z), (8, 12.8 + h, z + 1.0), b, ob, dreh=45)
            m.strecke((8, 12.8 + h * 0.2, z + 0.1), (8, 12.8 + h * 0.75, z + 0.8), b * 1.12, la, dreh=20)
        for (x, z, h) in ((5.4, 6.4, 2.0), (5.2, 9.6, 1.8)):
            m.strecke((x, 12.8, z), (x - 0.4, 12.8 + h, z + 0.6), 1.1, ob, sym=True, dreh=30)
        # Kinnkette / Ohrplatten
        m.kasten((12.9, 3.2, 6.4), (14.0, 7.4, 10.8), ob, sym=True, kante=2)
        m.kasten((13.6, 4.4, 7.6), (14.3, 6.0, 9.4), la, sym=True, rot=(45, 0, 0))


class Leerengang(Satz):
    akzent = "#c76bff"

    @staticmethod
    def sterne(f, m, n, samen, hell=True):
        """Sternenhimmel: dunkler Verlauf mit Nebel und Sternen."""
        ri = M["riss"]
        z = rauschen_(f, 9, 7, (f.samen, samen)) * 0.6 + rauschen_(f, 4, 4, (f.samen, samen, 2)) * 0.4
        f.setz(m, hexa_("#070214"))
        f.misch(m & (z > 0.0), hexa_("#180a3c"), 0.8)
        f.misch(m & (z > 0.25), hexa_("#34127a"), 0.8)
        f.misch(m & (z > 0.45), hexa_("#6a22b8"), 0.75)
        f.misch(m & (z > 0.62), hexa_("#b04be8"), 0.7)
        r = zufall(f.samen, samen, "st")
        for _ in range(n):
            x, y = int(r.integers(f.w)), int(r.integers(f.h))
            if m[y, x]:
                h = r.random()
                f.rgb[y, x] = (1, 1, 1) if h > 0.6 else hexa_("#c9a4ff")
                if h > 0.88 and 1 < x < f.w - 2 and 1 < y < f.h - 2:
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        if m[y + dy, x + dx]:
                            f.rgb[y + dy, x + dx] = hexa_("#8f5be0")

    def brust(self):
        K, A = self.K, self.A
        st, sn, ri, si = M["leerestoff"], M["leerestein"], M["riss"], M["mond"]
        platte_rundum(K, st, offen="ou")
        self.sterne(K, K.rechteck(0, 20, 96, 48), 60, 1)
        # Stoff loest sich unten in Splitter auf
        rand = K.nichts()
        r = zufall(self.samen, "saum")
        for i in range(24):
            x = i * 4
            rand |= K.rechteck(x, -1, x + 4, 22 + r.integers(0, 14))
        K.form(rand, st, kante=1, offen="o", verlauf=0.1)
        for i in range(26):
            x, y = r.uniform(0, 96), r.uniform(28, 46)
            q = r.uniform(1.2, 2.6)
            K.form(K.poly((x, y - q), (x + q, y), (x, y + q), (x - q, y)), sn, kante=1, relief=1.3, schatten=False)
        # Bruchplatten auf der Brust
        K.sym(K.poly((17, 0), (27, 2), (29, 9), (26, 17), (19, 15), (16, 8)), KV, sn, kante=2, ton=0.05)
        K.sym(K.poly((18, 18), (25, 20), (26, 27), (20, 30), (17, 25)), KV, sn, kante=2)
        K.sym(K.poly((22, 33), (28, 31), (28, 39), (24, 41)), KV, sn, kante=2, ton=-0.03)
        # der Riss
        riss = K.poly((32, 0), (33.6, 7), (36.5, 12), (33.8, 18), (35.4, 25), (32.6, 31), (33.4, 38), (32, 46), (31, 38), (29.4, 32), (30.6, 25), (28, 18), (30.4, 11), (30.8, 6))
        K.glut(riss, ri, 4, 0.65)
        self.sterne(K, riss & ~K.dick(~riss, 1), 10, 4)
        K.setz(K.linie([(32, 4), (33, 12), (31, 20), (32.6, 30), (32, 42)], 0.9), M["riss"].ton(7))
        # Ruecken: Auge der Leere im Sternenkreis
        self.sterne(K, K.ellipse(80, 20, 15, 18), 30, 7)
        for rr_, b in ((14.4, 1.6), (9.6, 1.0)):
            K.form(K.ring(80, 20, rr_, b, rr_ * 1.15), si, kante=1, relief=1.2, schatten=False)
        for i in range(8):
            w = math.radians(45 * i)
            x, y = 80 + 12 * math.cos(w), 20 + 13.8 * math.sin(w)
            K.form(K.poly((x, y - 2.4), (x + 1.6, y), (x, y + 2.4), (x - 1.6, y)), sn if i % 2 else si, kante=1, schatten=False)
        au = K.poly((71, 20), (75, 15.5), (80, 14), (85, 15.5), (89, 20), (85, 24.5), (80, 26), (75, 24.5))
        K.glut(au, ri, 3, 0.5)
        K.setz(K.ellipse(80, 20, 4.4, 5), hexa_("#0a0318"))
        K.setz(K.ellipse(80, 20, 1.5, 4.4), M["riss"].ton(6))
        K.setz(K.ellipse(76.2, 17.4, 0.8), (1, 1, 1))
        self.Ko.form(self.Ko.alles(), sn, kante=3, offen="u")
        self.Ku.form(self.Ku.alles(), st)
        # Arme
        aermel(A, st)
        self.sterne(A, A.rechteck(0, 26, 64, 48), 40, 2)
        rand = A.nichts()
        for i in range(16):
            rand |= A.rechteck(4 * i, -1, 4 * i + 4, 24 + r.integers(0, 10))
        A.form(rand, st, kante=1, offen="o", verlauf=0.1)
        for (pts, t) in ((((AA - 18, -2), (AA - 2, -2), (AA - 3, 8), (AA - 9, 13), (AA - 17, 8)), 0.06), (((AA, -2), (AA + 18, -2), (AA + 16, 9), (AA + 6, 14), (AA - 1, 8)), 0.1),
                         (((AA - 10, 15), (AA - 1, 11), (AA + 5, 16), (AA - 1, 23), (AA - 8, 21)), 0.0), (((AA + 8, 16), (AA + 15, 12), (AA + 17, 18), (AA + 10, 22)), -0.02)):
            A.form(A.poly(*pts), sn, kante=2, offen="o", ton=t)
        A.glut(A.linie([(AA - 1, -1), (AA - 1.6, 8), (AA - 4, 13), (AA + 6, 15), (AA + 7, 22)], 1.0), ri, 2, 0.5)
        A.glut(A.linie([(AV - 2, 28), (AV + 1, 33), (AV - 1, 38), (AV + 2, 47)], 1.0) | A.linie([(AA + 1, 26), (AA - 2, 32), (AA + 1, 38), (AA - 1, 47)], 1.1), ri, 2, 0.5)
        for (x, y, q) in ((4, 30, 2.4), (12, 34, 2.8), (6, 40, 2.2), (20, 36, 2.4), (28, 31, 2.6), (30, 42, 2), (52, 34, 2.6), (60, 40, 2.4)):
            A.form(A.poly((x, y - q), (x + q, y), (x, y + q * 1.3), (x - q, y)), sn, kante=1, relief=1.3, schatten=False)
        self.Ao.form(self.Ao.alles(), sn, kante=3)
        self.Au.form(self.Au.alles(), st)
        self.sterne(self.Au, self.Au.alles(), 8, 3)

    def beine(self):
        H, L = self.H, self.L
        st, sn, ri, si = M["leerestoff"], M["leerestein"], M["riss"], M["mond"]
        platte_rundum(H, st, 26, 48, offen="u")
        H.form(H.rechteck(-1, 29, 97, 34), si, kante=1, relief=1.3)
        H.juwel(32, 31.5, 3, ri, sn, raute=True)
        hose(L, st)
        self.sterne(L, L.rechteck(0, 22, 64, 48), 46, 3)
        r = zufall(self.samen, "bein")
        rand = L.nichts()
        for i in range(16):
            rand |= L.rechteck(4 * i, -1, 4 * i + 4, 20 + r.integers(0, 14))
        L.form(rand, st, kante=1, offen="o", verlauf=0.1)
        L.form(L.poly((AA - 6, 1), (AA + 6, 1), (AA + 4, 12), (AA - 1, 17), (AA - 6, 11)), sn, kante=2, ton=0.05)
        L.form(L.poly((AV - 6, 3), (AV + 6, 1), (AV + 5, 13), (AV - 2, 17)), sn, kante=2, ton=0.02)
        L.glut(L.linie([(16, 0), (15, 8), (17, 14), (15, 22), (18, 30), (16, 40)], 1.2), ri, 2, 0.55)
        knie(L, sn, si, 27, 6, "raute")
        L.glut(L.ellipse(AV, 27, 1.6, 2.4), ri, 2)
        for (x, y, q) in ((4, 34, 2.6), (12, 40, 2.2), (28, 36, 2.6), (21, 42, 2.8), (54, 30, 2.4), (60, 38, 2.6), (40, 36, 2.4)):
            L.form(L.poly((x, y - q), (x + q, y), (x, y + q * 1.3), (x - q, y)), sn, kante=1, relief=1.3, schatten=False)

    def schuhe(self):
        S = self.S
        st, sn, ri, si = M["leerestoff"], M["leerestein"], M["riss"], M["mond"]
        S.form(S.rechteck(-1, 30, 65, 49), st, kante=2, offen="u")
        self.sterne(S, S.rechteck(0, 38, 64, 48), 34, 4)
        S.form(S.poly((AV - 8, 38), (AV - 5, 28), (AV, 24), (AV + 5, 28), (AV + 8, 38), (AV, 43)), sn, kante=2, aussen=True, ton=0.05)
        S.glut(S.linie([(AV, 27), (AV + 1.5, 32), (AV - 1.5, 36), (AV, 42)], 1.2), ri, 3, 0.5)
        S.form(S.rechteck(-1, 30, 65, 33) & ~S.poly((AV - 8, 38), (AV - 5, 28), (AV, 24), (AV + 5, 28), (AV + 8, 38), (AV, 43)), si, kante=1, relief=1.3)
        for (x, y, q) in ((4, 38, 3), (11, 42, 2.4), (40, 40, 3), (46, 37, 2.2), (54, 41, 2.6), (60, 37, 2.6)):
            S.form(S.poly((x, y - q), (x + q, y), (x, y + q * 1.3), (x - q, y)), sn, kante=1, relief=1.3, schatten=False)
        S.form(S.poly((AV - 8, 49), (AV - 6, 43), (AV, 45), (AV + 6, 43), (AV + 8, 49)), sn, kante=2, offen="u")
        S.glut(S.rechteck(-1, 47, 65, 49), ri, 2, 0.45)
        self.Su.form(self.Su.alles(), sn)
        self.Su.glut(self.Su.risse(self.Su.alles(), 1, 6, 1), ri, 2)

    def zier_brust(self, m):
        sn, ri = M["leerestein"], M["riss"]
        m.kasten((7.6, 2.4, 4.9), (8.4, 12.4, 5.5), ri, rot=(0, 0, 4))
        for (x, y, z, q) in ((15.8, 15, 7, 1.5), (14.4, 16.4, 9.2, 1.1), (17, 12.6, 9, 1.0), (13.4, 0.6, 6.4, 1.0), (11.6, -0.6, 9.4, 0.8)):
            m.kasten((x - q, y - q, z - q), (x + q, y + q, z + q), sn, rot=(35, 45, 20), sym=True)

    def zier_schuhe(self, m):
        m.kasten((13.4, 4.4, 6), (14.4, 5.4, 7), M["leerestein"], rot=(35, 45, 20), sym=True)

    def helm(self, m):
        st, sn, ri, si = M["leerestoff"], M["leerestein"], M["riss"], M["mond"]
        f = helmstreifen(self.samen)
        helm_grund(f, st)
        for x in (10, 24, 96, 110, 128, 140, 152):
            l = f.linie([(x, 4), (x + 2, 40)], 1.2)
            f.mal(l, 0.65); f.mal(f.schieb(l, 1, 0), 1.25)
        # Sternenraum im Gesicht
        g = f.poly((45, 12), (52, 6), (68, 6), (75, 12), (76, 41), (44, 41))
        f.form(f.dick(g, 3), st, kante=2, offen="u", ton=0.1)
        self.sterne(f, g, 40, 1)
        f.glut(f.dick(g, 1) & ~g, ri, 2, 0.45)
        # Das Auge
        au = f.poly((47, 22), (53, 17.5), (60, 16), (67, 17.5), (73, 22), (67, 26.5), (60, 28), (53, 26.5))
        f.glut(au, ri, 4, 0.6)
        f.setz(f.ellipse(60, 22, 5, 5.4), hexa_("#08021a"))
        f.glut(f.ellipse(60, 22, 1.6, 5), ri, 1, 0.3)
        f.setz(f.ellipse(57.6, 19.4, 1.1), (1, 1, 1))
        for x0 in (0, 80):
            self.sterne(f, f.poly((x0 + 6, 28), (x0 + 16, 22), (x0 + 34, 26), (x0 + 36, 41), (x0 + 4, 41)), 16, x0)
        f.form(f.ring(140, 18, 10, 1.6), si, kante=1)
        self.sterne(f, f.ellipse(140, 18, 8), 14, 9)
        f.glut(f.poly((140, 12), (142, 18), (140, 24), (138, 18)), ri, 2)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), st, kante=3, rund=1)
        self.sterne(o, o.poly((20, 4), (34, 20), (20, 36), (6, 20)), 20, 2)
        o.glut(o.linie([(20, 4), (34, 20), (20, 36), (6, 20), (20, 4)], 1.2), ri, 1)
        m.schale(f, o, M["futter"])
        # Kapuzenrand und -kappe aus Bruchplatten
        m.kasten((2.4, 12.0, 1.8), (13.6, 13.6, 4.2), sn, kante=1)
        m.kasten((12.4, 2.8, 1.8), (13.9, 12.2, 4.4), st, sym=True, kante=1)
        m.kasten((12.7, 8.6, 1.5), (14.2, 12.4, 4.0), sn, sym=True, rot=(0, 0, 4), kante=1)
        m.kasten((12.6, 3.0, 1.5), (14.1, 6.4, 3.6), sn, sym=True, rot=(0, 0, -5), kante=1)
        m.kasten((3.6, 12.9, 4), (12.4, 14, 12.6), st, kante=2)
        m.strecke((8, 13.2, 10.4), (8, 15.4, 14.8), 3.0, st)
        m.strecke((8, 15.0, 14.2), (8, 14.2, 17.4), 1.8, sn)
        # Pupille vorgesetzt
        m.kasten((7.75, 6.4, 2.6), (8.25, 8.8, 3.0), ri)
        # schwebender Splitterkranz
        for i in range(10):
            w = math.radians(36 * i + 18)
            r = 8.6 + (0.6 if i % 2 else 0)
            x, z = 8 + r * math.sin(w), 8 - r * math.cos(w)
            y = 14.4 + 1.6 * math.cos(2 * w)
            h = 1.5 if i % 2 else 2.3
            ma = sn
            m.kasten((x - 0.7, y - h, z - 0.35), (x + 0.7, y + h, z + 0.35), ma, rot=(0, -math.degrees(w), 45 if i % 2 else 0), um=(x, y, z))
            if i % 2 == 0:
                m.kasten((x - 0.35, y - h * 0.55, z - 0.45), (x + 0.35, y + h * 0.55, z + 0.45), ri, rot=(0, -math.degrees(w), 0), um=(x, y, z))
        # hochragende Splitterkrone, vom Kopf geloest
        for (x, z, h, b) in ((8, 6.4, 6.0, 1.5), (5.2, 7.4, 4.4, 1.2), (10.8, 7.4, 4.4, 1.2), (6.6, 10.6, 3.4, 1.0), (9.4, 10.6, 3.4, 1.0)):
            m.strecke((x, 15.2, z), (x + (x - 8) * 0.15, 15.2 + h, z + 0.4), b, sn, dreh=45)
            m.strecke((x, 16.0, z), (x + (x - 8) * 0.12, 15.0 + h * 0.8, z + 0.3), b * 0.5, ri, dreh=0, b1=b * 1.5)
        # Splitter an den Schultern
        for (x, y, z, q) in ((16.2, 5.6, 6.2, 0.9), (17.0, 9.0, 9.6, 1.1), (15.8, 2.4, 10.4, 0.7)):
            m.kasten((x - q, y - q, z - q), (x + q, y + q, z + q), sn, rot=(35, 45, 20), sym=True)


def rauschen_(f, sx, sy, samen):
    from ruestung_mal import rauschen
    return rauschen(f.w, f.h, sx, sy, samen, f.wrap)


def hexa_(s):
    from ruestung_mal import hexa
    return hexa(s)


SAETZE = {"frostkrone": Frostkrone, "winterthron_brust": Winterthron, "schwarmpanzer": Schwarmpanzer, "glutherz": Glutherz,
          "leerengang": Leerengang}
