# -*- coding: utf-8 -*-
"""Goetterwacht: das Set der Goetterhalle, Seltenheit GOETTLICH. Gewoben aus dem Licht der fuenf Reiche.

Weisse Platten mit Goldkanten ueber einem nachtblauen Unterkleid, himmelblaues Tuch. Auf der Brust eine
leuchtende Sonne, darum fuenf Steine in den Farben der fuenf Reiche (Asche, Leere, Blutmond, Spiegel, Kaiser).
Der Helm ist ein geschlossenes Goldgesicht mit Strahlenkrone, Schwingen und einem schwebenden Heiligenschein.
Dazu echte Fluegel ueber die Elytra-Ebene: weisse Federn mit goldener Vorderkante.
"""
import math

import numpy as np
from PIL import Image, ImageDraw

from ruestung_basis import *

mat("gw_weiss", "blank", "#565c76", "#979fbb", "#cfd5e6", "#eef1f9", "#ffffff")
mat("gw_gold", "blank", "#4e2804", "#9c620c", "#dca42a", "#fbd65a", "#fffad2")
mat("gw_himmel", "samt", "#03071a", "#091538", "#132962", "#21458c", "#4874bc")
mat("gw_tuch", "samt", "#1f4e6c", "#3f87aa", "#7fc4dc", "#c2ebf4", "#f4feff")
mat("gw_licht", "glatt", "#7a5410", "#d4a238", "#ffe7a0", "#fffbe8", "#ffffff", glut=True)
mat("gw_himmelglut", "glatt", "#14507e", "#2e98d0", "#86dcff", "#d6f6ff", "#ffffff", glut=True)

# Die fuenf Reiche der Goetterhalle: Aschethron, Leere, Blutmondhallen, Spiegelreich, Kaisergrab
REICHE = ("lava", "riss", "rubinglut", "spiegelglut", "sonnenglut")


class Goetterwacht(Satz):
    akzent = "#fbd65a"
    helm_gui = (18, 205, 0)

    @staticmethod
    def fuenf(f, cx, cy, r, w0=-162, w1=-18, gross=1.6, fassung=None):
        """Fuenf Steine der Reiche auf einem Bogen (Winkel im Bild, -90 ist oben)."""
        for i, n in enumerate(REICHE):
            w = math.radians(w0 + (w1 - w0) * i / 4)
            x, y = cx + r * math.cos(w), cy + r * math.sin(w)
            f.juwel(x, y, gross, M[n], fassung=fassung or M["gw_gold"])
            f.glut(f.ellipse(x, y, gross), M[n], 2, 0.4)

    @staticmethod
    def sonne(f, cx, cy, r, strahlen=8, licht=None, gold=None):
        """Leuchtende Sonne mit Goldreif und Strahlen."""
        go = gold or M["gw_gold"]
        for i in range(strahlen):
            w = math.radians(-90 + 360 * i / strahlen)
            l = r * (2.0 if i % 2 == 0 else 1.6)
            q = f.poly((cx + r * 0.8 * math.cos(w - 0.28), cy + r * 0.8 * math.sin(w - 0.28)), (cx + l * math.cos(w), cy + l * math.sin(w)),
                       (cx + r * 0.8 * math.cos(w + 0.28), cy + r * 0.8 * math.sin(w + 0.28)))
            f.form(q, go, kante=1, relief=1.4, schatten=False)
        f.form(f.ellipse(cx, cy, r + 0.9), go, kante=1, relief=1.4)
        f.glut(f.ellipse(cx, cy, r - 0.3), licht or M["gw_licht"], 2, 0.5)
        f.setz(f.stern(cx, cy, r * 0.75, r * 0.3, 4, -90), (licht or M["gw_licht"]).ton(6))

    @staticmethod
    def schwinge_flach(f, x, y, s, m, gold, sp=1):
        """Kleine gemalte Schwinge: drei Federn, die nach aussen laenger werden."""
        for k in range(3):
            q = f.poly((x, y + k * 1.6 * s), (x + sp * (5 + 2.6 * k) * s, y - (1.6 - k * 0.6) * s), (x + sp * (6 + 2.6 * k) * s, y + (0.8 + k * 1.2) * s),
                       (x + sp * 1.2 * s, y + (1.6 + k * 1.6) * s))
            f.form(q, m if k != 1 else gold, kante=1, relief=1.3, schatten=False)

    # ------------------------------------------------------------ Koerper

    def brust(self):
        K, A = self.K, self.A
        we, go, hi, tu, li, hg = M["gw_weiss"], M["gw_gold"], M["gw_himmel"], M["gw_tuch"], M["gw_licht"], M["gw_himmelglut"]
        K.form(K.alles(), hi, kante=1)
        for x in range(2, 96, 7):
            K.fein(K.rechteck(x, (x * 7) % 40 + 3, x + 1, (x * 7) % 40 + 4), hi, 6)
        platte_rundum(K, we, 0, 28, ton=-0.04)
        kuerass(K, we, go, y0=1, y1=27, b=15, ausschnitt=4)
        # Sonne der Halle und die fuenf Reiche im Bogen darueber
        self.sonne(K, 32, 19, 4.0)
        self.fuenf(K, 32, 19, 10.0, w0=-168, w1=-12, gross=1.6)
        for s in (-1, 1):
            K.zier(K.linie([(32 + s * 5.6, 24.5), (32 + s * 11, 27)], 1.2), go)
        # Bauchschienen, Guertel mit Lichtschnalle
        bauchschienen(K, we, go, y0=28, n=3, hoehe=5, b=13, tief=3)
        guertel(K, go, None, 40, 45)
        K.form(K.poly((26, 39), (38, 39), (36, 46), (32, 48), (28, 46)), go, kante=2, relief=1.4)
        K.juwel(32, 42.6, 2.4, li, raute=True)
        K.glut(K.poly((32, 40), (34.4, 42.6), (32, 45.2), (29.6, 42.6)), li, 2, 0.5)
        K.form(K.rechteck(-1, 45, 97, 49), tu, kante=1, offen="u")
        # Seiten
        for x0 in (0, 48):
            K.zier(K.rechteck(x0 + 7, 2, x0 + 9, 26), go)
            K.juwel(x0 + 8, 34, 1.3, hg, raute=True)
        # Ruecken: Platte mit gemalten Schwingen und einem Stein aus Goetterlicht
        K.form(K.poly((66, 1), (94, 1), (92, 26), (80, 30), (68, 26)), we, kante=2, relief=1.2, ton=0.02)
        K.zier(K.linie([(66, 1.5), (94, 1.5)], 1.6), go)
        for s in (-1, 1):
            for k in range(4):
                q = K.poly((80 + s * 2, 8 + k * 3), (80 + s * (7 + 2 * k), 4 + k * 2.2), (80 + s * (8 + 2.2 * k), 7 + k * 2.6), (80 + s * 2.4, 11 + k * 3.2))
                K.form(q, go if k % 2 == 0 else we, kante=1, relief=1.3, schatten=False)
        K.juwel(80, 14, 2.4, li, fassung=go)
        K.glut(K.ellipse(80, 14, 2.4), li, 2, 0.5)
        K.zier(K.linie([(80, 18), (80, 28)], 1.4), go)
        self.Ko.form(self.Ko.alles(), we, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.2, 6), go, kante=1)
        self.Ku.form(self.Ku.alles(), hi)
        # Arme: grosse Schulterplatte mit Sonne, goldener Handschuh, Lichtlinie auf der Schiene
        aermel(A, hi, ton=-0.06)
        A.form(A.rechteck(-1, 12, 65, 27), we, kante=2, ton=-0.06)
        schulter(A, we, go, lagen=2, hoehe=10, b=24, tief=5, ton=0.02)
        self.sonne(A, AA, 9, 2.4, strahlen=8)
        stulpe(A, we, None, y0=29, y1=44, tief=-5, handschuh=go)
        A.glut(A.linie([(AA - 5, 34), (AA, 37), (AA + 5, 34)], 1.2), hg, 2, 0.45)
        A.juwel(AA, 39.5, 1.5, li, fassung=go)
        arm_oben(self.Ao, we, go)
        self.Ao.juwel(8, 8, 2.0, li, fassung=go)
        self.Au.form(self.Au.alles(), go)

    def beine(self):
        H, L = self.H, self.L
        we, go, hi, tu, li, hg = M["gw_weiss"], M["gw_gold"], M["gw_himmel"], M["gw_tuch"], M["gw_licht"], M["gw_himmelglut"]
        H.form(H.alles(), hi, kante=1)
        platte_rundum(H, go, 26, 32, offen="u", kante=1)
        H.juwel(KV, 29, 1.8, li, raute=True)
        H.juwel(KH, 29, 1.8, li, raute=True)
        # Wappenrock vorn und hinten
        for c in (KV, KH):
            q = H.poly((c - 9, 32), (c + 9, 32), (c + 8, 48), (c, 49), (c - 8, 48))
            H.form(q, tu, kante=2, relief=1.1)
            H.zier(H.linie([(c - 8.6, 32.5), (c - 7.6, 48)], 1.2) | H.linie([(c + 8.6, 32.5), (c + 7.6, 48)], 1.2), go)
            H.form(H.stern(c, 39, 3.2, 1.3, 5), go, kante=1, relief=1.3)
        L.form(L.alles(), hi, kante=1)
        schenkel(L, we, go, 0, 20, lagen=2)
        q = bogenband(L, AH, 9, -1, 18, 2.5)
        L.form(q, we, kante=2, ton=-0.04)
        L.zier(q & ~L.schieb(q, 0, -2) & (L.Y > 14), go)
        # Tuchbahn vorn ueber dem Oberschenkel
        q = L.poly((AV - 6, 0), (AV + 6, 0), (AV + 5, 15), (AV, 18), (AV - 5, 15))
        L.form(q, tu, kante=2)
        L.zier(L.linie([(AV - 5.6, 0), (AV - 4.8, 15)], 1.1) | L.linie([(AV + 5.6, 0), (AV + 4.8, 15)], 1.1), go)
        L.form(L.stern(AV, 8, 2.4, 1.0, 5), go, kante=1)
        # Knie: Goldschild mit Lichtstein, Schwinge aussen
        knie(L, we, go, 24, 5, "raute")
        L.juwel(AV, 24, 1.3, hg, raute=True)
        self.schwinge_flach(L, AA - 3, 22, 0.8, we, go, 1)
        schienbein(L, we, go, 33)
        L.glut(L.linie([(AV, 34), (AV, 46)], 1.0), hg, 2, 0.4)

    def schuhe(self):
        S = self.S
        we, go, hi, li, hg = M["gw_weiss"], M["gw_gold"], M["gw_himmel"], M["gw_licht"], M["gw_himmelglut"]
        stiefel(S, we, go, None, y0=28, stulpe=go, stulpe_h=3, kappe=go, spitz=5)
        S.form(S.poly((AV, 27), (AV + 4, 31), (AV + 3, 40), (AV, 43), (AV - 3, 40), (AV - 4, 31)), we, kante=2, rund=1, ton=0.08)
        S.juwel(AV, 35, 1.9, li, fassung=go)
        S.glut(S.ellipse(AV, 35, 1.9), li, 2, 0.45)
        # Fersenschwingen aussen und innen
        self.schwinge_flach(S, AA - 4, 33, 0.85, we, go, 1)
        self.schwinge_flach(S, 40 + 4, 33, 0.85, we, go, -1)
        S.glut(S.linie([(AH - 5, 41), (AH, 44), (AH + 5, 41)], 1.0), hg, 2, 0.4)
        S.zier(S.rechteck(-1, 44, 65, 46), go)
        sohle_flaeche(self.Su, go)
        self.Su.glut(self.Su.stern(8, 8, 4.6, 1.8, 5), li, 1)

    # ------------------------------------------------------------ Fluegel

    def fluegel_bild(self):
        """Elytra-Ebene (64x32, vierfach): weisse Federschwinge mit goldener Vorderkante.

        Gezeichnet mit aussen links und Rueckgrat rechts (so liegt die Rueckseite der Schwinge im Bild).
        Wie bei der Elytra laeuft die Unterkante von aussen oben schraeg zum Rueckgrat hinab."""
        F = 4
        bild = Image.new("RGBA", (64 * F, 32 * F), (0, 0, 0, 0))
        gold, gold_d, gold_h = (236, 182, 52, 255), (150, 96, 14, 255), (255, 236, 150, 255)
        weiss, weiss_d, schaft, himmel, himmel_d = (246, 248, 253, 255), (204, 211, 230, 255), (160, 170, 200, 255), (168, 226, 248, 255), (96, 176, 222, 255)
        w, h = 10 * F, 20 * F

        def fluegel():
            f = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            d = ImageDraw.Draw(f)
            # Schwungfedern: aussen kurz, zum Rueckgrat hin lang; jede Feder spitz und leicht zur Mitte geneigt
            n = 7
            for i in range(n):
                t = i / (n - 1)
                x0 = -1 + t * (w - 5)
                bw = 7.5
                spitze = 26 + 52 * t ** 0.85
                neig = 2.5 * t
                farbe = weiss if i % 2 == 0 else weiss_d
                pts = [(x0, 6), (x0 + bw, 6), (x0 + bw + neig * 0.5, spitze - 6), (x0 + bw * 0.55 + neig, spitze), (x0 + neig * 0.2, spitze - 4)]
                d.polygon(pts, fill=farbe)
                d.line([(x0 + bw * 0.5, 8), (x0 + bw * 0.55 + neig * 0.9, spitze - 3)], fill=schaft, width=1)
                if i >= n - 3:
                    d.polygon([(x0 + 1, spitze - 9), (x0 + bw + neig * 0.4 - 1, spitze - 8), (x0 + bw * 0.55 + neig, spitze - 1)], fill=himmel if i % 2 else himmel_d)
            # Deckfedern als Schuppenreihe unter der Kante
            for i in range(6):
                x = 1 + i * 6.6
                d.polygon([(x, 6), (x + 7, 6), (x + 6, 13), (x + 3.5, 16), (x + 1, 13)], fill=weiss_d)
                d.line([(x + 3.5, 7), (x + 3.5, 14)], fill=schaft, width=1)
            # goldene Vorderkante mit Rauten, aussen nach unten gezogen wie ein Handgelenk
            d.rectangle([0, 0, w - 1, 5], fill=gold)
            d.polygon([(0, 0), (5, 0), (6, 18), (2, 24), (0, 22)], fill=gold)
            d.line([(0, 5), (w - 1, 5)], fill=gold_d, width=1)
            d.line([(5, 6), (6, 18)], fill=gold_d, width=1)
            d.line([(0, 1), (w - 1, 1)], fill=gold_h, width=1)
            for x in range(8, w, 8):
                d.polygon([(x, 3), (x + 2, 1), (x + 4, 3), (x + 2, 5)], fill=gold_h)
            return f

        hinten = fluegel()
        vorn = hinten.transpose(Image.FLIP_LEFT_RIGHT)
        bild.paste(vorn, (24 * F, 2 * F), vorn)
        bild.paste(hinten, (36 * F, 2 * F), hinten)
        d = ImageDraw.Draw(bild)
        for x0 in (22, 34):
            d.rectangle([x0 * F, 2 * F, (x0 + 2) * F - 1, 6 * F], fill=gold)
        d.rectangle([24 * F, 0, 34 * F - 1, 2 * F - 1], fill=gold)
        return np.array(bild)

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        we, go, li = M["gw_weiss"], M["gw_gold"], M["gw_licht"]
        # Schulterplatten in drei Lagen
        for k in range(3):
            m.kasten((11.6 + 0.3 * k, 12.4 - 1.3 * k, 4.7 - 0.2 * k), (16.6 - 0.2 * k, 13.4 - 1.3 * k, 11.3 + 0.2 * k),
                     we if k != 1 else go, rot=(0, 0, -20 - 4 * k), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((14.6, 12.6, 7.2), (15.6, 13.6, 8.8), li, rot=(0, 0, -20), um=(12.2, 14, 8), sym=True)
        # Strahlen der Sonne vor der Brust
        for i in range(8):
            w = math.radians(45 * i + 22.5)
            m.kasten((8 + 2.6 * math.cos(w) - 0.35, 10.2 + 2.6 * math.sin(w) - 0.35, 4.6), (8 + 2.6 * math.cos(w) + 0.35, 10.2 + 2.6 * math.sin(w) + 0.35, 4.95),
                     go, rot=(0, 0, 45 * i + 22.5))
        m.kasten((7.2, 9.4, 4.5), (8.8, 11.0, 5.0), li, rot=(0, 0, 45), licht=15)

    def zier_beine(self, m):
        go, li = M["gw_gold"], M["gw_licht"]
        m.kasten((10.0, 6.0, 5.4), (11.6, 7.6, 5.9), li, rot=(0, 0, 45), sym=True, licht=15)
        m.kasten((7.0, 13.6, 5.2), (9.0, 15.6, 5.8), go, rot=(0, 0, 45))

    def zier_schuhe(self, m):
        we, go = M["gw_weiss"], M["gw_gold"]
        for k in range(3):
            m.strecke((13.0, 3.4 + k * 0.5, 9.2), (14.0 + 0.3 * k, 5.6 + k * 1.4, 12.8 - k * 0.7), 1.2 - 0.15 * k, we if k != 1 else go, b1=0.4, sym=True)

    # ------------------------------------------------------------ Helm

    def helm(self, m):
        we, go, hi, li, hg = M["gw_weiss"], M["gw_gold"], M["gw_himmel"], M["gw_licht"], M["gw_himmelglut"]
        f = helmstreifen(self.samen)
        helm_grund(f, we)
        # Stirnband ringsum
        f.form(f.rechteck(-1, 9, 161, 13), go, kante=1, relief=1.3)
        for x in range(4, 160, 10):
            if not 44 < x < 76:
                f.juwel(x, 11, 0.9, hg, raute=True)
        # Seiten: Federschwingen, darunter Wangenplatte
        for x in (20, 100):
            sp = 1 if x == 20 else -1
            for k in range(4):
                q = f.poly((x + sp * 10, 16 + k * 3.4), (x - sp * (6 + 2.4 * k), 14 + k * 2.6), (x - sp * (8 + 2.6 * k), 18 + k * 3.0), (x + sp * 9, 20 + k * 3.6))
                f.form(q, go if k % 2 == 0 else we, kante=1, relief=1.3, ton=0.03)
            f.form(f.rechteck(x - 17, 32, x + 17, 41), we, kante=2, offen="u", ton=-0.04)
            f.zier(f.rechteck(x - 17, 32, x + 17, 34), go)
        # Ruecken: Goldkamm, Strahlen
        f.form(f.rechteck(136, 0, 144, 41), go, kante=2, offen="u", relief=1.2)
        for s in (-1, 1):
            for k in range(3):
                f.zier(f.linie([(140 + s * 6, 16 + k * 7), (140 + s * 14, 13 + k * 7)], 1.2), go)
        # Gesicht: geschlossene Goldmaske ohne Zuege, nur Augenschlitze aus Licht
        f.form(f.poly((41, 0), (79, 0), (79, 41), (41, 41)), we, kante=3, offen="u", ton=0.04)
        maske = f.poly((45, 13), (75, 13), (75, 28), (68, 37), (60, 41), (52, 37), (45, 28))
        f.form(maske, go, kante=2, relief=1.4, rund=1.2)
        f.form(f.poly((46, 17.5), (74, 17.5), (74, 23), (62, 26), (58, 26), (46, 23)), hi, kante=1, relief=-0.6, umriss=False, schatten=False)
        for s in (-1, 1):
            f.glut(f.poly((60 + s * 3, 21.0), (60 + s * 13, 19), (60 + s * 13, 21.2), (60 + s * 4, 23.4)), li, 2, 0.75)
            f.gravur(f.linie([(60 + s * 4, 27), (60 + s * 9, 33)], 0.9))
        f.gravur(f.linie([(60, 25), (60, 38)], 1.0))
        f.form(f.poly((60, 0), (64.5, 4.5), (60, 11), (55.5, 4.5)), go, kante=1, relief=1.4)
        f.juwel(60, 5, 2.2, li, raute=True)
        f.glut(f.poly((60, 2.6), (62.4, 5), (60, 7.4), (57.6, 5)), li, 2, 0.5)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), we, kante=3, rund=1.4)
        o.form(o.rechteck(17, 0, 23, 40), go, kante=2, offen="ou")
        o.form(o.rechteck(0, 17, 40, 23), go, kante=2, offen="lr")
        o.juwel(20, 20, 3.0, li, fassung=go)
        m.schale(f, o, M["futter"])

        # Augen aus Licht ein wenig vor der Maske
        m.kasten((8.8, 8.0, 2.85), (11.6, 8.5, 3.1), li, rot=(0, 0, 12), sym=True, licht=15)
        # Kinnspitze und Wangenkanten
        m.kasten((7.1, 2.1, 2.3), (8.9, 3.9, 3.3), go, rot=(-24, 0, 0), um=(8, 3.9, 3.3), kante=2)
        m.kasten((12.4, 2.4, 2.6), (13.5, 8.2, 7.0), we, sym=True, kante=2)
        m.kasten((12.3, 2.0, 2.5), (13.7, 2.9, 7.2), go, sym=True)
        # Strahlenkrone: sieben goldene Strahlen ueber der Stirn, der mittlere aus Licht
        for k, w in enumerate((-66, -44, -22, 0, 22, 44, 66)):
            r = math.radians(w)
            l = 5.2 if w == 0 else 4.4 - 0.012 * abs(w)
            A = (8 + 4.0 * math.sin(r), 12.6, 4.0 + 1.0 * (1 - math.cos(r)))
            B = (8 + (4.0 + l * 0.75) * math.sin(r), 12.6 + l * math.cos(r) * 0.95, 3.0 + 1.8 * (1 - math.cos(r)))
            m.strecke(A, B, 0.9 if w == 0 else 0.75, li if w == 0 else go, b1=0.5)
            if w != 0:
                m.kasten((B[0] - 0.35, B[1] - 0.35, B[2] - 0.35), (B[0] + 0.35, B[1] + 0.35, B[2] + 0.35), li if k % 2 else go, rot=(0, 0, 45))
        # Heiligenschein: schwebender Goldreif, darin die fuenf Steine der Reiche
        n, R, cy, cz = 14, 5.2, 18.4, 9.2
        pts = [(8 + R * math.cos(2 * math.pi * i / n), cy, cz + R * 0.92 * math.sin(2 * math.pi * i / n)) for i in range(n + 1)]
        for a, b in zip(pts[:-1], pts[1:]):
            m.strecke(a, b, 0.62, go, b1=0.5)
        for i, nme in enumerate(REICHE):
            w = 2 * math.pi * (0.75 + (i - 2) * 0.2)
            x, z = 8 + R * math.cos(w), cz + R * 0.92 * math.sin(w)
            m.kasten((x - 0.55, cy - 0.55, z - 0.55), (x + 0.55, cy + 0.55, z + 0.55), M[nme], rot=(0, 45, 0), licht=15)
        # Schwingen an den Schlaefen
        sw = self.schwinge()
        m.blatt(sw, (17.4, 12.4, 9.4), 10, 8.6, rot=(0, 28, 14), um=(13, 10, 8), sym=True)
        m.blatt(sw, (17.0, 11.2, 9.8), 8.4, 7.2, rot=(0, 40, 2), um=(13, 10, 8.4), sym=True)
        m.kasten((12.9, 8.2, 6.0), (14.4, 12.0, 10.0), go, rot=(45, 0, 0), sym=True, kante=2)
        m.kasten((14.2, 9.3, 7.2), (14.9, 10.9, 8.8), li, rot=(45, 0, 0), sym=True, licht=15)
        # Kamm auf dem Scheitel
        for k, (z, h) in enumerate(((5.6, 1.6), (7.6, 2.4), (9.6, 2.8), (11.6, 2.2))):
            m.kasten((7.45, 13.4, z - 0.8), (8.55, 13.4 + h, z + 0.8), go if k % 2 == 0 else we, rot=(24 + 5 * k, 0, 0), um=(8, 13.4, z), kante=1)

    def schwinge(self, w=48, h=40, n=5):
        f = Flaeche(w, h, samen=self.samen)
        we, go = M["gw_weiss"], M["gw_gold"]
        for k in range(n):
            t = k / (n - 1)
            lx = 20 + 26 * t
            ly = 34 - 32 * t
            q = f.poly((2, 22 + 8 * (1 - t)), (6, 14 + 10 * (1 - t)), (lx * 0.75, ly + 2), (lx, ly), (lx - 1, ly + 5), (lx * 0.7, ly + 9), (6, 27 + 6 * (1 - t)))
            f.form(q, we, kante=2, aussen=True, ton=0.06 * k - 0.12)
            f.mal(f.linie([(5, 21 + 9 * (1 - t)), (lx - 2, ly + 3)], 0.9) & q, 0.8)
        f.form(f.poly((0, 18), (6, 10), (16, 8), (12, 18), (6, 28), (0, 34)), go, kante=2, aussen=True)
        return f


SAETZE = {"goetterwacht": Goetterwacht}
