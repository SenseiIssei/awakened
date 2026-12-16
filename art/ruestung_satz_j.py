# -*- coding: utf-8 -*-
"""Lichtschwinge: Engelsruestung, Seltenheit GOETTLICH. Wer sie traegt, wirft keinen Schatten.

Warmes Elfenbein und helles Gold, weiche Lichtkanten, himmelblaue Steine. Ueberall Federn: Federschultern
in Lagen, Federschoesse an der Huefte, kleine Schwingen an den Stiefeln. Auf der Brust eine strahlende Sonne.
Der Helm ist ein schlankes Visier mit goldener Schwingenstirn, blass leuchtenden Augen und Federn an den
Schlaefen, hoch darueber schwebt ein schraeger Heiligenschein aus Licht. Auf der Elytra-Ebene grosse weisse
Schwingen: Deckfedern, Armschwingen und lange Handschwingen mit goldenen Spitzen, auch von vorn zu sehen.

Bewusst anders als Goetterwacht (kaltes Weiss ueber Nachtblau, geschlossene Goldmaske, Strahlenkrone,
Reichssteine) und Kaiserbezwinger (Perle und Silber, Drachen, blauer Mantel).
"""
import math

from ruestung_basis import *
from ruestung_satz_i import elytra

mat("ls_weiss", "blank", "#6e5e4c", "#ab9b88", "#ded3c2", "#f7f0e4", "#fffdf7")
mat("ls_gold", "blank", "#5a3404", "#a86e0c", "#e8b236", "#ffe07a", "#fffbe2")
mat("ls_tuch", "samt", "#5c4730", "#917756", "#c6ad86", "#e7d7b8", "#fcf4e3")
mat("ls_feder", "fell", "#8c8174", "#c2b8aa", "#e6dfd3", "#f8f4ec", "#ffffff")
mat("ls_licht", "glatt", "#8a5a10", "#e0a83a", "#ffe9a8", "#fffbea", "#ffffff", glut=True)
mat("ls_himmel", "glatt", "#1a5a90", "#3c9ade", "#8ad4ff", "#d8f4ff", "#ffffff", glut=True)


def feder(f, x, y0, y1, b, mat, gold=None, spitze=6.0, neig=0.0, ton=0.0):
    """Einzelne Feder von y0 bis zur Spitze bei y1, Breite b, Kiel als feine Gravur, Spitze in Gold."""
    q = f.poly((x - b / 2, y0), (x + b / 2, y0), (x + b / 2 + neig * 0.5, y1 - spitze), (x + neig, y1), (x - b / 2 + neig * 0.3, y1 - spitze * 0.7))
    f.form(q, mat, kante=1, relief=1.3, ton=ton, aussen=True)
    if gold is not None:
        f.form(q & (f.Y > y1 - spitze - 1.5), gold, kante=1, relief=1.4, schatten=False, aussen=True)
    f.gravur(f.linie([(x, y0 + 1), (x + neig * 0.8, y1 - 1.5)], 0.7) & q, 0.82, 0.18)
    return q


def federreihe(f, x0, x1, y0, y1, n, mat, gold=None, spitze=5.0, ton=0.0):
    """Reihe ueberlappender, nach unten haengender Federn."""
    b = (x1 - x0) / n * 1.35
    for i in range(n):
        x = x0 + (i + 0.5) * (x1 - x0) / n
        feder(f, x, y0, y1 - (1.5 if i % 2 else 0), b, mat, gold, spitze, ton=ton + (0.04 if i % 2 else 0))


class Lichtschwinge(Satz):
    akzent = "#ffe07a"
    helm_gui = (16, 205, 0)

    @staticmethod
    def sonne(f, cx, cy, r, strahlen=12, lang=2.3):
        """Strahlende Sonne: lange und kurze Strahlen im Wechsel, Licht im Kern, himmelblauer Stein."""
        go, li = M["ls_gold"], M["ls_licht"]
        f.form(f.ellipse(cx, cy, r * lang + 0.6), M["ls_tuch"], kante=1, ton=-0.3, relief=-0.5, schatten=False)
        for i in range(strahlen):
            w = math.radians(-90 + 360 * i / strahlen)
            l = r * (lang if i % 2 == 0 else lang * 0.7)
            q = f.poly((cx + r * 0.85 * math.cos(w - 0.22), cy + r * 0.85 * math.sin(w - 0.22)), (cx + l * math.cos(w), cy + l * math.sin(w)),
                       (cx + r * 0.85 * math.cos(w + 0.22), cy + r * 0.85 * math.sin(w + 0.22)))
            f.form(q, go, kante=1, relief=1.5, schatten=False)
            if i % 2 == 0:
                f.glut(q & ~f.dick(~q, 1), li, 0, 0.0)
        f.form(f.ellipse(cx, cy, r + 0.8), go, kante=1, relief=1.5)
        f.glut(f.ellipse(cx, cy, r - 0.2), li, 3, 0.55)
        f.juwel(cx, cy, r * 0.42, M["ls_himmel"])

    # ------------------------------------------------------------ Koerper

    def brust(self):
        K, A = self.K, self.A
        we, go, tu, fe, li, hi = M["ls_weiss"], M["ls_gold"], M["ls_tuch"], M["ls_feder"], M["ls_licht"], M["ls_himmel"]
        K.form(K.alles(), tu, kante=1)
        platte_rundum(K, we, 0, 27, ton=0.02)
        kuerass(K, we, go, y0=1, y1=25, b=15, ausschnitt=5)
        # Lichtkanten am Brustpanzer
        for s in (-1, 1):
            K.glut(K.linie([(32 + s * 14.5, 2), (32 + s * 14.5, 20)], 0.7), li, 1, 0.3)
        self.sonne(K, 32, 15.5, 5.0, lang=2.0)
        # Bauch: geschwungene Schienen mit Goldkante
        bauchschienen(K, we, go, y0=27, n=3, hoehe=4.5, b=13, tief=3)
        guertel(K, go, None, 39, 43)
        K.form(K.poly((27, 38), (37, 38), (36, 44), (32, 46), (28, 44)), go, kante=2, relief=1.5)
        K.juwel(32, 41.5, 2.0, hi, raute=True)
        # Federsaum rundum
        federreihe(K, -2, 98, 43, 49, 20, fe, go, 2.4)
        # Seiten: goldene Flanke mit Lichtstein
        for x0 in (0, 48):
            K.zier(K.rechteck(x0 + 7, 2, x0 + 9, 26), go)
            K.juwel(x0 + 8, 30, 1.3, hi, raute=True)
        # Ruecken: Platte mit gemalten Federn (unter den Schwingen)
        K.form(K.poly((67, 1), (93, 1), (91, 27), (80, 31), (69, 27)), we, kante=2, relief=1.2)
        for s in (-1, 1):
            for k in range(3):
                feder(K, 80 + s * (3 + k * 3.5), 4 + k * 2, 22 - k * 3, 3.6, fe, go, 3.0, neig=s * 1.5)
        self.Ko.form(self.Ko.alles(), we, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.2, 6), go, kante=1)
        self.Ku.form(self.Ku.alles(), tu)
        # Arme: Federschulter in drei Lagen, weisse Schiene, goldener Handschuh
        aermel(A, tu, ton=0.02)
        for lage in range(3):
            y0 = lage * 5
            y1 = y0 + 13 - lage * 1.5
            n = 9 - lage
            for i in range(n):
                x = AA - 22 + lage * 2 + (i + 0.5) * (44 - lage * 4) / n
                feder(A, x, y0, y1 - abs(x - AA) * 0.12, 6.2, fe if lage != 1 else we, go if lage == 2 else None, 3.4,
                      neig=(x - AA) * 0.06, ton=0.04 * lage)
        A.form(A.rechteck(-1, -1, 65, 3), go, kante=1, relief=1.4, offen="o")
        A.juwel(AA, 1.5, 1.2, hi, raute=True)
        stulpe(A, we, go, y0=29, y1=44, tief=-5, handschuh=go)
        A.glut(A.linie([(AA - 6, 35), (AA, 38), (AA + 6, 35)], 1.0), li, 2, 0.45)
        A.juwel(AA, 40.5, 1.5, hi, fassung=go)
        arm_oben(self.Ao, we, go)
        self.Ao.juwel(8, 8, 2.0, hi, fassung=go)
        self.Au.form(self.Au.alles(), go)

    def beine(self):
        H, L = self.H, self.L
        we, go, tu, fe, li, hi = M["ls_weiss"], M["ls_gold"], M["ls_tuch"], M["ls_feder"], M["ls_licht"], M["ls_himmel"]
        H.form(H.alles(), tu, kante=1)
        platte_rundum(H, go, 26, 31, offen="u", kante=1)
        H.juwel(KV, 28.5, 1.6, hi, raute=True)
        H.juwel(KH, 28.5, 1.6, hi, raute=True)
        # Federschoesse: zwei Lagen rundum
        federreihe(H, -2, 98, 31, 44, 16, we, None, 3.0)
        federreihe(H, 1, 99, 33, 49, 16, fe, go, 3.4)
        L.form(L.alles(), tu, kante=1)
        # Schenkel: Federn haengen von der Huefte herab
        federreihe(L, -2, 66, 0, 12, 10, we, None, 2.6)
        federreihe(L, 1, 67, 3, 19, 10, fe, go, 3.0)
        # Knie: kleine Sonne
        L.form(L.rechteck(AV - 8, 21, AV + 8, 26), we, kante=1, ton=-0.06)
        self.sonne(L, AV, 23.5, 2.4, strahlen=8, lang=2.0)
        schienbein(L, we, go, 31)
        L.glut(L.linie([(AV, 32), (AV, 45)], 0.8), li, 1, 0.35)
        for s in (-1, 1):
            feder(L, AV + s * 9, 31, 42, 3.4, we, go, 3.0, neig=s * 2.0)

    def schuhe(self):
        S = self.S
        we, go, fe, li, hi = M["ls_weiss"], M["ls_gold"], M["ls_feder"], M["ls_licht"], M["ls_himmel"]
        stiefel(S, we, go, go, y0=28, stulpe=go, stulpe_h=2, kappe=we, spitz=5)
        S.juwel(AV, 35, 1.8, hi, fassung=go)
        S.glut(S.linie([(AV - 6, 39.5), (AV, 41.5), (AV + 6, 39.5)], 0.8), li, 1, 0.35)
        # Fersenschwingen aussen und innen: drei Federn nach hinten
        for x0, sp in ((AA, -1), (AI, 1)):
            for k in range(3):
                q = S.poly((x0 + sp * 1, 32 + k * 2.2), (x0 - sp * (7 + 2.2 * k), 29 + k * 2.6), (x0 - sp * (8 + 2.2 * k), 31.5 + k * 2.8), (x0 + sp * 1, 35 + k * 2.4))
                S.form(q, fe if k != 1 else go, kante=1, relief=1.3, schatten=False)
        sohle_flaeche(self.Su, go)
        self.Su.glut(self.Su.stern(8, 8, 4.6, 1.8, 6), li, 1)

    # ------------------------------------------------------------ Schwingen

    def fluegel_bild(self):
        """Grosse Engelsschwinge (40x80, aussen links, Rueckgrat rechts): oben Deckfedern, darunter Armschwingen,
        dann lange Handschwingen mit Goldspitzen, aussen am laengsten. Vorderseite gleich, damit sie von vorn zu sehen ist."""
        fe, we, go, li = M["ls_feder"], M["ls_weiss"], M["ls_gold"], M["ls_licht"]
        f = Flaeche(40, 80, samen=self.samen + 44)
        # Handschwingen: von innen nach aussen, aussen liegen oben auf
        n = 7
        for i in reversed(range(n)):
            t = i / (n - 1)          # 0 aussen, 1 Rueckgrat
            x = 3.5 + t * 33
            spitze = 80 - 15 * t ** 1.2
            feder(f, x, 26, spitze, 8.2, fe, go, 8.0, neig=-1.6 * (1 - t), ton=0.02 * i)
        # Armschwingen
        for i in reversed(range(6)):
            t = i / 5
            x = 4 + t * 32
            feder(f, x, 14, 50 - 6 * t, 8.4, we, None, 5.0, neig=-1.0 * (1 - t), ton=0.06)
        # Deckfedern als Schuppen, oben eine Lichtkante
        federreihe(f, -2, 42, 9, 26, 7, fe, None, 4.0, ton=0.08)
        federreihe(f, 0, 44, 2, 16, 8, we, None, 3.6, ton=0.1)
        f.form(f.rechteck(-1, 0, 41, 3), go, kante=1, relief=1.4, schatten=False)
        f.glut(f.rechteck(-1, 0, 41, 1), li, 0, 0.0)
        for x in (8, 20, 32):
            f.juwel(x, 1.6, 0.9, M["ls_himmel"], raute=True)
        # aussen eine goldene Kante wie ein Fluegelbug
        f.form(f.poly((0, 0), (3, 0), (4, 20), (1.5, 28), (0, 26)), go, kante=1, relief=1.4, aussen=True)
        return elytra(f)

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        we, go, li, fe = M["ls_weiss"], M["ls_gold"], M["ls_licht"], M["ls_feder"]
        # Federschultern: drei Federblaetter je Seite, gefaechert
        for k, w in enumerate((-12, -30, -48)):
            m.kasten((12.0, 12.6, 5.2 + 1.9 * k), (17.4 - k * 0.6, 13.3, 6.8 + 1.9 * k), fe if k != 1 else go,
                     rot=(0, 0, w), um=(12.4, 13.2, 6 + 1.9 * k), sym=True, kante=1)
        m.kasten((11.8, 12.8, 4.8), (16.2, 13.6, 11.2), we, rot=(0, 0, -20), um=(12.2, 14, 8), sym=True, kante=2)
        # Sonnenstrahlen vor der Brust
        for i in range(8):
            w = math.radians(45 * i)
            x, y = 8 + 2.7 * math.cos(w), 9.4 + 2.7 * math.sin(w)
            m.kasten((x - 0.3, y - 0.3, 4.6), (x + 0.3, y + 0.3, 4.95), li if i % 2 == 0 else go, rot=(0, 0, 45 * i + 45))
        m.kasten((7.2, 8.6, 4.5), (8.8, 10.2, 5.0), li, rot=(0, 0, 45))

    def zier_beine(self, m):
        li = M["ls_licht"]
        m.kasten((10.0, 5.6, 5.5), (11.4, 7.0, 5.9), li, rot=(0, 0, 45), sym=True)

    def zier_schuhe(self, m):
        fe, go = M["ls_feder"], M["ls_gold"]
        for k in range(3):
            m.strecke((13.0, 2.6 + k * 0.6, 9.4), (14.2 + 0.3 * k, 4.6 + k * 1.3, 12.8 - k * 0.6), 1.1 - 0.15 * k, fe if k != 1 else go, b1=0.35, sym=True)

    # ------------------------------------------------------------ Helm

    def helm(self, m):
        we, go, tu, fe, li, hi = M["ls_weiss"], M["ls_gold"], M["ls_tuch"], M["ls_feder"], M["ls_licht"], M["ls_himmel"]
        f = helmstreifen(self.samen)
        helm_grund(f, we)
        # Seiten: gemalte Federn nach hinten gestrichen, Nacken mit Federschuppen
        for x, sp in ((20, 1), (100, -1)):
            for k in range(4):
                q = f.poly((x + sp * 16, 12 + k * 4), (x - sp * (8 + 3 * k), 9 + k * 4.4), (x - sp * (10 + 3 * k), 12.5 + k * 4.6), (x + sp * 16, 16 + k * 4))
                f.form(q, fe if k % 2 == 0 else we, kante=1, relief=1.3, ton=0.04)
            f.form(f.rechteck(x - 17, 32, x + 17, 41), we, kante=2, offen="u", ton=-0.03)
            f.zier(f.rechteck(x - 17, 32, x + 17, 33.4), go)
        for k, y in enumerate((8, 16, 24)):
            federreihe(f, 121 + (k % 2) * 2, 160 + (k % 2) * 2, y, y + 12, 6, fe if k % 2 else we, None, 3.4, ton=0.06)
        f.form(f.rechteck(138, 0, 142, 41), go, kante=1, offen="u", relief=1.3)
        # Gesicht: Schwingenstirn in Gold ueber einem schmalen Visier, darunter glatte Wangen
        f.form(f.rechteck(40, 0, 80, 41), we, kante=2, offen="u", ton=0.04)
        f.form(f.poly((45, 17), (75, 17), (74, 21.5), (60, 23), (46, 21.5)), M["dunkel"], kante=1, relief=-0.6, schatten=False)
        for s in (-1, 1):
            for k in range(3):
                q = f.poly((60 + s * 2, 8 + k * 1.6), (60 + s * (14 + k * 3), 5 + k * 3.4), (60 + s * (20 - k), 7 + k * 3.6), (60 + s * 4, 14 + k * 1.2))
                f.form(q, go if k != 1 else we, kante=1, relief=1.5, ton=0.04 * k)
            f.glut(f.poly((60 + s * 4, 19.4), (60 + s * 12, 18.4), (60 + s * 11.6, 19.8), (60 + s * 4.6, 20.6)), li, 2, 0.85)
            f.gravur(f.linie([(60 + s * 10, 27), (60 + s * 12, 36)], 0.9))
        f.form(f.poly((60, 2), (63.6, 7.4), (60, 15), (56.4, 7.4)), go, kante=1, relief=1.6)
        f.juwel(60, 8, 2.0, hi, raute=True)
        f.glut(f.linie([(60, 26), (60, 39)], 0.8), li, 1, 0.35)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), we, kante=3, rund=1.4)
        federreihe(o, -1, 41, 26, 40, 6, fe, None, 3.4, ton=0.08)
        o.form(o.rechteck(18, 0, 22, 40), go, kante=2, offen="ou")
        m.schale(f, o, M["futter"])

        # Augen aus Licht, Kinnspitze
        m.kasten((9.0, 7.9, 2.85), (11.2, 8.3, 3.1), li, rot=(0, 0, 6), sym=True)
        m.kasten((7.2, 1.8, 2.4), (8.8, 3.6, 3.4), go, rot=(-24, 0, 0), um=(8, 3.6, 3.4), kante=2)
        # Goldene Stirnfluegel, die ueber den Helm hinaus stehen
        for k in range(3):
            m.strecke((6.6 - k * 0.2, 11.8 + k * 0.5, 2.8), (2.2 - k * 0.6, 12.6 + k * 1.3, 3.6 + k * 0.9), 0.9 - 0.15 * k, go if k != 1 else we, b1=0.35, sym=True)
        # Federschwingen an den Schlaefen
        sw = self.schwinge()
        m.blatt(sw, (17.2, 11.6, 9.2), 9.6, 8.0, rot=(0, 30, 16), um=(13, 9.6, 8), sym=True)
        m.blatt(sw, (16.8, 10.4, 9.8), 8.0, 6.6, rot=(0, 42, 2), um=(13, 9.6, 8.4), sym=True)
        m.kasten((12.9, 8.0, 5.8), (14.2, 11.2, 9.4), go, rot=(45, 0, 0), sym=True, kante=2)
        m.kasten((14.0, 9.0, 7.0), (14.6, 10.2, 8.2), hi, rot=(45, 0, 0), sym=True)
        # Heiligenschein: deutlich ueber dem Kopf, schraeg nach hinten gekippt, aus Licht, mit goldenem Innenreif
        n, R, cy, cz, kipp = 16, 5.0, 20.2, 9.0, math.radians(16)

        def punkt(w, r):
            x, z = 8 + r * math.cos(w), r * math.sin(w)
            return (x, cy + z * math.sin(kipp), cz + z * math.cos(kipp))

        pts = [punkt(2 * math.pi * i / n, R) for i in range(n + 1)]
        for a, b in zip(pts[:-1], pts[1:]):
            m.strecke(a, b, 0.7, li, b1=0.55)
        pts = [punkt(2 * math.pi * (i + 0.5) / 12, R - 1.0) for i in range(13)]
        for a, b in zip(pts[:-1], pts[1:]):
            m.strecke(a, b, 0.32, go, b1=0.3)
        for i in range(4):
            x, y, z = punkt(2 * math.pi * (i / 4 + 0.125), R + 1.0)
            m.kasten((x - 0.35, y - 0.35, z - 0.35), (x + 0.35, y + 0.35, z + 0.35), hi, rot=(30, 45, 0))

    def schwinge(self, w=48, h=40, n=5):
        f = Flaeche(w, h, samen=self.samen)
        fe, go = M["ls_feder"], M["ls_gold"]
        for k in range(n):
            t = k / (n - 1)
            lx = 20 + 26 * t
            ly = 34 - 32 * t
            q = f.poly((2, 22 + 8 * (1 - t)), (6, 14 + 10 * (1 - t)), (lx * 0.75, ly + 2), (lx, ly), (lx - 1, ly + 5), (lx * 0.7, ly + 9), (6, 27 + 6 * (1 - t)))
            f.form(q, fe, kante=2, aussen=True, ton=0.06 * k - 0.1)
            f.form(q & ~f.schieb(q, -3, 2) & (f.X > lx - 7), go, kante=1, aussen=True, schatten=False)
            f.mal(f.linie([(5, 21 + 9 * (1 - t)), (lx - 2, ly + 3)], 0.9) & q, 0.84)
        f.form(f.poly((0, 18), (6, 10), (14, 8), (11, 18), (6, 28), (0, 34)), go, kante=2, aussen=True)
        return f


SAETZE = {"lichtschwinge": Lichtschwinge}
