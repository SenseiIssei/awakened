# -*- coding: utf-8 -*-
"""Drachenkaiser: Admin-Set nach der roten Drachen-Schuppenruestung
aus dem Anime. Schlank und kantig in Karminrot, dunkle Gelenke, rote Stacheln,
gruen leuchtende Juwelen an Brust, Schultern, Handruecken, Knien und Fuessen,
Helm mit Stachelkamm und gruenen Augen. Dazu echte Fluegel (Elytra-Ebene):
roter Rahmen, helle Haut, goldene Krallen an den Spitzen."""
import numpy as np
from PIL import Image, ImageDraw

from ruestung_basis import *

mat("drachenrot", "metall", "#260306", "#560910", "#9a111b", "#d4242a", "#ff6a55")
mat("drachenhell", "metall", "#5a0a10", "#a3151d", "#e2302e", "#ff6d5a", "#ffb4a0")
mat("drachenschwarz", "leder", "#060203", "#120508", "#22090e", "#371016", "#521a20")
mat("drachenjuwel", "glatt", "#003d14", "#008a2c", "#22e05a", "#9effa8", "#f4fff4", glut=True)
mat("drachenauge", "glatt", "#06401a", "#11a03c", "#4cff7c", "#c4ffcc", "#ffffff", glut=True)


class Drachenkaiser(Satz):
    akzent = "#22e05a"

    @staticmethod
    def zacken(f, pts, m, kante=1):
        """Roter Stachel als Dreieck (Spitze zuletzt)."""
        f.form(f.poly(*pts), m, kante=kante, relief=1.4)

    def brust(self):
        K, A = self.K, self.A
        rt, hl, sw, jw = M["drachenrot"], M["drachenhell"], M["drachenschwarz"], M["drachenjuwel"]
        # Grund: dunkler Anzug, darauf kantige Platten
        K.form(K.alles(), sw, kante=1)
        platte_rundum(K, rt, 0, 30, ton=-0.06)
        # Brust: zwei kantige Platten, die zum grossen Juwel zulaufen
        for s in (-1, 1):
            K.form(K.poly((32 + s * 2, 4), (32 + s * 16, 0), (32 + s * 16, 16), (32 + s * 9, 24), (32 + s * 3, 20)), rt, kante=2, relief=1.5, ton=0.06)
            K.zier(K.linie([(32 + s * 4, 6), (32 + s * 14, 3)], 1.0), hl)
            K.form(K.poly((32 + s * 15, 2), (32 + s * 18, 8), (32 + s * 15, 12)), hl, kante=1)
        K.form(K.poly((26, 8), (38, 8), (40, 15), (32, 24), (24, 15)), sw, kante=1, umriss=False)
        K.juwel(32, 14, 5.4, jw, fassung=sw)
        K.glut(K.ellipse(32, 14, 5.4), jw, 4, 0.6)
        # Bauch: gestaffelte Schienen auf schwarzem Grund
        for i, y in enumerate((26, 31, 36)):
            for s in (-1, 1):
                K.form(K.poly((32 + s * 1.2, y), (32 + s * (11 - i), y - 1), (32 + s * (10 - i), y + 3.6), (32 + s * 1.2, y + 4)), rt, kante=1, relief=1.3)
        K.form(K.rechteck(0, 40, 96, 48), rt, kante=2, ton=-0.04)
        K.form(K.poly((26, 40), (38, 40), (32, 47)), sw, kante=1)
        K.juwel(32, 42.6, 1.8, jw, raute=True)
        # Seiten und Ruecken: Platten mit Stachelreihe am Rueckgrat
        for x0 in (0, 48):
            K.form(K.poly((x0 + 2, 2), (x0 + 14, 2), (x0 + 12, 26), (x0 + 4, 26)), rt, kante=2, relief=1.3)
        for s in (-1, 1):
            K.form(K.poly((KH + s * 2, 2), (KH + s * 15, 0), (KH + s * 14, 20), (KH + s * 4, 26)), rt, kante=2, relief=1.4, ton=0.04)
        for i, y in enumerate((4, 11, 18, 25, 32)):
            self.zacken(K, [(KH - 2.4, y + 4), (KH, y - 1.5), (KH + 2.4, y + 4)], hl)
        self.Ko.form(self.Ko.alles(), rt, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 11, 2, 6), sw, kante=1)
        self.Ku.form(self.Ku.alles(), sw)
        # Arme: wuchtige Schulter mit Juwel und Stacheln, Unterarm als Drachenhandschuh
        A.form(A.alles(), sw, kante=1)
        schulter(A, rt, hl, lagen=3, hoehe=9, b=24, tief=6, spitz=True)
        for x in (AA - 7, AA, AA + 7):
            self.zacken(A, [(x - 2.4, 9), (x, 1.5), (x + 2.4, 9)], hl)
        A.juwel(AA, 13, 2.8, jw, fassung=sw)
        A.glut(A.ellipse(AA, 13, 2.8), jw, 2, 0.45)
        A.form(A.rechteck(-1, 26, 65, 46), rt, kante=2, relief=1.2)
        for x in (AA, AV, AH):
            self.zacken(A, [(x - 2.2, 28), (x + 3.4, 20), (x + 2.2, 28)], rt)
        A.form(A.rechteck(-1, 43, 65, 48), sw, kante=1)
        A.juwel(AA, 36, 3.2, jw, fassung=sw)
        A.glut(A.ellipse(AA, 36, 3.2), jw, 2, 0.5)
        A.juwel(AV, 37, 1.8, jw, raute=True)
        self.Ao.form(self.Ao.alles(), rt, kante=2)
        self.Ao.juwel(8, 8, 2.6, jw, fassung=sw)
        self.Au.form(self.Au.alles(), sw)

    def beine(self):
        H, L = self.H, self.L
        rt, hl, sw, jw = M["drachenrot"], M["drachenhell"], M["drachenschwarz"], M["drachenjuwel"]
        H.form(H.alles(), sw, kante=1)
        platte_rundum(H, rt, 26, 34, offen="u")
        H.juwel(KV, 30, 2.0, jw, raute=True)
        for s in (-1, 1):
            H.form(H.poly((KV + s * 3, 34), (KV + s * 15, 33), (KV + s * 12, 47), (KV + s * 5, 44)), rt, kante=2, relief=1.4)
        L.form(L.alles(), sw, kante=1)
        L.form(L.poly((-1, 0), (65, 0), (65, 18), (AV + 6, 20), (AV, 17), (AV - 6, 20), (-1, 18)), rt, kante=2, relief=1.3)
        for x in (AA, AH):
            L.zier(L.linie([(x - 5, 3), (x, 14), (x + 5, 3)], 1.0), hl)
        # Knie: kantiges Schild mit grossem Juwel
        L.form(L.poly((AV - 7, 20), (AV + 7, 20), (AV + 6, 29), (AV, 33), (AV - 6, 29)), rt, kante=2, relief=1.6, ton=0.08)
        L.juwel(AV, 25, 3.2, jw, fassung=sw)
        L.glut(L.ellipse(AV, 25, 3.2), jw, 3, 0.55)
        # Schienbein mit Stachel nach vorn
        L.form(L.rechteck(-1, 33, 65, 48), rt, kante=2, relief=1.2, ton=-0.03)
        L.form(L.poly((AV - 4, 34), (AV, 46), (AV + 4, 34)), hl, kante=1, relief=1.3)
        for x in (AA, AH):
            self.zacken(L, [(x - 2, 36), (x, 30), (x + 2, 36)], rt)

    def schuhe(self):
        S = self.S
        rt, hl, sw, jw = M["drachenrot"], M["drachenhell"], M["drachenschwarz"], M["drachenjuwel"]
        stiefel(S, rt, sw, None, y0=28, stulpe=hl, stulpe_h=2, kappe=rt, spitz=6)
        S.juwel(AV, 35, 2.4, jw, fassung=sw)
        S.glut(S.ellipse(AV, 35, 2.4), jw, 2, 0.45)
        for dx in (-4.5, 0, 4.5):
            S.form(S.poly((AV + dx - 1.6, 42), (AV + dx, 47.8), (AV + dx + 1.6, 42)), sw, kante=1, relief=1.4)
        self.zacken(S, [(AH - 3, 40), (AH, 29), (AH + 3, 40)], hl)
        sohle_flaeche(self.Su, sw)

    # ------------------------------------------------------------ Fluegel

    def fluegel_bild(self):
        """Elytra-Ebene (64x32, hier vierfach): Fledermausfluegel mit rotem Rahmen,
        heller Haut und goldenen Krallen. Vorder- und Rueckseite gleich bemalt."""
        F = 4
        bild = Image.new("RGBA", (64 * F, 32 * F), (0, 0, 0, 0))
        rahmen, rahmen_d, haut, haut_d, kralle = (196, 22, 30, 255), (110, 10, 16, 255), (232, 228, 236, 255), (196, 190, 204, 255), (240, 196, 70, 255)
        w, h = 10 * F, 20 * F

        def fluegel(spiegeln):
            f = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            d = ImageDraw.Draw(f)
            # Haut zwischen den Fingern, unten gewellt
            spitzen = [(w - 2, 2), (w - 4, h * 0.55), (w * 0.62, h * 0.86), (w * 0.28, h - 2), (2, h * 0.78)]
            haut_pts = [(2, 4)] + [(w - 3, 4)] + spitzen[1:] + [(2, h * 0.3)]
            d.polygon(haut_pts, fill=haut)
            for i, (x, y) in enumerate(spitzen[1:]):
                d.polygon([(4, 6), (x, y), ((4 + x) / 2 + 2, (6 + y) / 2)], fill=haut_d if i % 2 else haut)
            # Bogen zwischen zwei Fingerspitzen ausschneiden: alles unter der Bucht wird durchsichtig
            for (x0, y0), (x1, y1) in zip(spitzen[1:], spitzen[2:]):
                pts = []
                for k in range(9):
                    t = k / 8
                    pts.append((x0 + (x1 - x0) * t, y0 + (y1 - y0) * t - 9 * (1 - (2 * t - 1) ** 2)))
                d.polygon(pts + [(x1, h + 4), (x0, h + 4)] if y1 >= y0 else pts + [(x1, h + 4), (x0, h + 4)], fill=(0, 0, 0, 0))
            d.polygon([(0, h * 0.3 + 2), spitzen[-1], (0, h + 4)], fill=(0, 0, 0, 0))
            # Knochen: Oberarm entlang der Kante, Finger strahlen aus
            d.line([(2, 4), (w - 2, 3)], fill=rahmen, width=5)
            d.line([(2, 6), (w - 2, 5)], fill=rahmen_d, width=1)
            for x, y in spitzen[1:]:
                d.line([(w - 5, 5), (x, y)], fill=rahmen, width=3)
                d.line([(w - 5, 6), (x, y)], fill=rahmen_d, width=1)
            d.ellipse([w - 9, 0, w - 1, 9], fill=rahmen, outline=rahmen_d)
            # goldene Kralle oben aussen
            d.polygon([(w - 6, 1), (w - 1, -6 + 8), (w - 1, 6)], fill=kralle)
            d.polygon([(w - 3, 0), (w, 0), (w - 1, 5)], fill=kralle)
            return f.transpose(Image.FLIP_LEFT_RIGHT) if spiegeln else f

        vorn = fluegel(False)
        hinten = fluegel(True)
        bild.paste(vorn, (24 * F, 2 * F), vorn)
        bild.paste(hinten, (36 * F, 2 * F), hinten)
        d = ImageDraw.Draw(bild)
        for x0 in (22, 34):
            d.rectangle([x0 * F, 2 * F, (x0 + 2) * F - 1, 6 * F], fill=rahmen)
        # nur die Oberseite (Schulter) einfaerben, die Unterseite bleibt durchsichtig
        d.rectangle([24 * F, 0, 34 * F - 1, 2 * F - 1], fill=rahmen)
        return np.array(bild)

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        rt, hl, jw = M["drachenrot"], M["drachenhell"], M["drachenjuwel"]
        for k in range(3):
            m.strecke((12.4 + k * 0.6, 12.8, 6.6 + k * 1.2), (14.8 + k * 0.4, 16.0 - k * 0.6, 7.4 + k * 1.2), 1.0 - 0.2 * k, hl, sym=True)
        m.kasten((7.0, 7.4, 4.3), (9.0, 9.4, 4.9), jw, licht=15)

    def zier_schuhe(self, m):
        sw = M["drachenschwarz"]
        for k in range(3):
            m.strecke((11.2 + k * 1.0, 0.4, 3.2), (11.4 + k * 1.0, 0.8, 1.2), 0.7, sw, sym=True)

    def helm(self, m):
        rt, hl, sw, jw, au = M["drachenrot"], M["drachenhell"], M["drachenschwarz"], M["drachenjuwel"], M["drachenauge"]
        f = helmstreifen(self.samen)
        helm_grund(f, rt)
        for x in (20, 100):
            sp = 1 if x == 20 else -1
            f.form(f.poly((x - 16, 4), (x + 16, 4), (x + 12, 30), (x - 12, 30)), rt, kante=2, relief=1.3, ton=0.05)
            f.zier(f.linie([(x + sp * 14, 8), (x - sp * 10, 16)], 1.2), hl)
            f.form(f.rechteck(x - 18, 30, x + 18, 41), sw, kante=1)
        f.form(f.poly((120, 0), (160, 0), (160, 41), (120, 41)), rt, kante=2, ton=-0.04)
        for y in (6, 16, 26):
            self.zacken(f, [(136, y + 8), (140, y), (144, y + 8)], hl)
        # Gesicht: schwarze Maske, schraege gruene Augen, kantiger Kiefer
        f.form(f.poly((41, 0), (79, 0), (79, 41), (41, 41)), rt, kante=3, offen="u", ton=0.05)
        f.form(f.poly((44, 14), (76, 14), (74, 30), (60, 38), (46, 30)), sw, kante=1, umriss=False)
        for s in (-1, 1):
            f.glut(f.poly((60 + s * 3, 22), (60 + s * 15, 16), (60 + s * 15, 19.5), (60 + s * 5, 25)), au, 4, 0.7)
            f.form(f.poly((60 + s * 2, 30), (60 + s * 16, 26), (60 + s * 17, 36), (60 + s * 4, 41)), rt, kante=2, relief=1.4)
        f.form(f.poly((60, 0), (64, 3), (62.6, 14), (60, 18), (57.4, 14), (56, 3)), hl, kante=2, relief=1.4)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), rt, kante=3, rund=1.4)
        o.form(o.rechteck(17, 0, 23, 40), hl, kante=2, offen="ou")
        m.schale(f, o, M["futter"])
        m.kasten((9.0, 8.0, 2.8), (12.4, 8.7, 3.1), au, rot=(0, 0, 16), sym=True, licht=15)
        # Kinnspitze
        m.kasten((7.0, 2.2, 2.2), (9.0, 4.2, 3.2), rt, rot=(-20, 0, 0), um=(8, 4.2, 3.2), kante=2)
        # Stachelkamm: grosse rote Zacken nach hinten oben
        for k, (z, h) in enumerate(((3.8, 3.0), (6.4, 4.6), (9.0, 5.4), (11.6, 4.8), (14.0, 3.4))):
            m.kasten((7.3, 13.6, z - 0.9), (8.7, 13.6 + h, z + 0.9), hl if k % 2 == 0 else rt, rot=(34 + 5 * k, 0, 0), um=(8, 13.6, z), kante=1)
        # seitliche Hoerner, zwei je Seite, nach hinten gezogen
        m.kette([(3.6, 12.4, 5.4), (1.8, 14.2, 8.2), (1.2, 15.4, 11.6), (1.8, 16.0, 14.6)], [1.6, 1.2, 0.8], rt, spitze=hl, sym=True)
        m.kette([(3.2, 9.4, 5.0), (0.8, 10.0, 7.8), (-0.4, 10.8, 10.8)], [1.1, 0.8], rt, spitze=hl, sym=True)
        # Wangenzacken
        for k in range(2):
            m.strecke((13.0, 5.6 + k * 2.4, 4.6), (15.8, 6.8 + k * 2.8, 8.4), 1.0 - 0.25 * k, rt if k else hl, sym=True)


SAETZE = {"drachenkaiser": Drachenkaiser}
