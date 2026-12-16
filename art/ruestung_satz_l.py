# -*- coding: utf-8 -*-
"""Wabenwacht: die Ruestung aus dem Wabenreich (Stufe EPISCH).

Eine Waechterin der Waben: honiggoldene Platten aus sechseckigen Zellen, dazwischen dunkles Wachsbraun,
an den Kanten Harzorange. Auf der Brust eine grosse Zelle mit leuchtendem Honigkern, ueber den Bauch
gestaffelte Ringe wie bei einem Bienenleib (Gold und Dunkelbraun im Wechsel). Schultern als gewoelbte
Wabenkappen, an den Unterarmen Stachelspitzen. Der Helm ist eine glatte Wabenhaube mit zwei grossen
Facettenaugen aus Bernstein und zwei feinen Fuehlern, die nach vorn ueberschwingen.

Im Ressourcenpaket ueber ruestung_auto.py (seit 04.12.).
"""
import math

from ruestung_basis import *

mat("wb_gold", "metall", "#3a2204", "#7a4a08", "#c08414", "#eab53a", "#ffe9a0")
mat("wb_hell", "metall", "#6a4208", "#b07a14", "#e8ae30", "#ffd664", "#fff6cc")
mat("wb_wachs", "leder", "#140a03", "#2a1606", "#44260c", "#623a16", "#8a5628")
mat("wb_harz", "blank", "#3a1402", "#7a2c06", "#bc520e", "#ee8424", "#ffc078")
mat("wb_stachel", "knochen", "#14100a", "#2a2218", "#4a4030", "#766a52", "#b0a486")
mat("wb_honig", "glatt", "#4a2400", "#a05a00", "#f0a010", "#ffd050", "#fff6c4", glut=True)
mat("wb_auge", "glatt", "#3a1400", "#8a3a00", "#e07a10", "#ffbc4a", "#fff0c0", glut=True)


def sechseck(cx, cy, r, dreh=0.0):
    """Punkte einer Wabe (spitz nach oben)."""
    return [(cx + r * math.cos(math.radians(60 * i + 30 + dreh)), cy + r * math.sin(math.radians(60 * i + 30 + dreh))) for i in range(6)]


def waben(f, x0, y0, x1, y1, r, m, rand=None, ton=0.0):
    """Wabenmuster: dunkle Fugen (rand, sonst bleibt der Grund) unter goldenen Zellen."""
    if rand is not None:
        f.form(f.rechteck(x0, y0, x1, y1), rand, kante=1)
    dx, dy = r * math.sqrt(3), r * 1.5
    zeile = 0
    y = y0
    while y < y1 + r:
        x = x0 + (dx / 2 if zeile % 2 else 0)
        while x < x1 + r:
            f.form(f.poly(*sechseck(x, y, r - 0.7)), m, kante=1, relief=1.2, ton=ton + (0.04 if (zeile + int(x)) % 3 == 0 else 0))
            x += dx
        y += dy
        zeile += 1


class Wabenwacht(Satz):
    akzent = "#eab53a"

    def brust(self):
        K, A = self.K, self.A
        gd, hl, wx, hz, hn, st = M["wb_gold"], M["wb_hell"], M["wb_wachs"], M["wb_harz"], M["wb_honig"], M["wb_stachel"]
        K.form(K.alles(), wx, kante=1)
        # Brust: Wabenplatten links und rechts, in der Mitte die grosse Honigzelle
        waben(K, 18, 3, 46, 22, 4.2, gd)
        K.form(K.poly(*sechseck(32, 13, 8.5)), hz, kante=2, relief=1.5)
        K.form(K.poly(*sechseck(32, 13, 6.2)), wx, kante=1, umriss=False)
        K.juwel(32, 13, 4.6, hn, fassung=wx)
        K.glut(K.ellipse(32, 13, 4.6), hn, 4, 0.6)
        # Bauch: Ringe wie ein Bienenleib
        for i, y in enumerate((24, 29, 34, 39)):
            K.form(K.rechteck(16, y, 48, y + 4), gd if i % 2 == 0 else wx, kante=1, relief=1.3, ton=-0.02 * i)
        K.form(K.rechteck(0, 43, 96, 48), hz, kante=1)
        # Seiten und Ruecken: Waben ueber alles, am Rueckgrat ein Harzgrat
        waben(K, 0, 3, 16, 42, 3.6, gd, wx, ton=-0.05)
        waben(K, 48, 3, 96, 42, 3.6, gd, wx, ton=-0.04)
        K.form(K.rechteck(KH - 2, 0, KH + 2, 43), hz, kante=1, relief=1.4)
        self.Ko.form(self.Ko.alles(), gd, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 11, 2, 6), wx, kante=1)
        self.Ku.form(self.Ku.alles(), wx)
        # Arme: gewoelbte Wabenkappe, Unterarm mit Stachelspitzen
        A.form(A.alles(), wx, kante=1)
        schulter(A, gd, hl, lagen=3, hoehe=8, b=22, tief=5)
        A.juwel(AA, 12, 2.4, hn, fassung=wx)
        A.glut(A.ellipse(AA, 12, 2.4), hn, 2, 0.4)
        waben(A, 0, 26, 64, 44, 3.2, gd, wx)
        for x in (AA, AV, AH):
            A.form(A.poly((x - 2, 30), (x, 22), (x + 2, 30)), st, kante=1, relief=1.4)
        A.form(A.rechteck(-1, 44, 65, 48), hz, kante=1)
        self.Ao.form(self.Ao.alles(), gd, kante=2)
        self.Ao.form(self.Ao.poly(*sechseck(8, 8, 4)), hz, kante=1)
        self.Au.form(self.Au.alles(), wx)

    def beine(self):
        H, L = self.H, self.L
        gd, hl, wx, hz = M["wb_gold"], M["wb_hell"], M["wb_wachs"], M["wb_harz"]
        H.form(H.alles(), wx, kante=1)
        platte_rundum(H, gd, 26, 34, offen="u")
        for s in (-1, 1):
            H.form(H.poly(*sechseck(KV + s * 8, 40, 5.5)), gd, kante=2, relief=1.3)
        L.form(L.alles(), wx, kante=1)
        waben(L, 0, 2, 64, 18, 3.4, gd, wx)
        # Knie: grosse Harzzelle
        L.form(L.poly(*sechseck(AV, 25, 6.5)), hz, kante=2, relief=1.6)
        L.form(L.poly(*sechseck(AV, 25, 3.6)), hl, kante=1)
        for i, y in enumerate((33, 38, 43)):
            L.form(L.rechteck(-1, y, 65, y + 4), gd if i % 2 == 0 else wx, kante=1, relief=1.2)

    def schuhe(self):
        S = self.S
        gd, hl, wx, hz, st = M["wb_gold"], M["wb_hell"], M["wb_wachs"], M["wb_harz"], M["wb_stachel"]
        stiefel(S, gd, wx, None, y0=28, stulpe=hz, stulpe_h=2, kappe=gd, spitz=4)
        S.form(S.poly(*sechseck(AV, 36, 3.2)), hz, kante=1, relief=1.3)
        S.form(S.poly((AH - 2.5, 40), (AH, 31), (AH + 2.5, 40)), st, kante=1, relief=1.4)
        sohle_flaeche(self.Su, wx)

    def zier_brust(self, m):
        hz, hn = M["wb_harz"], M["wb_honig"]
        # Honigtropfen unter der grossen Zelle
        m.kasten((7.4, 6.6, 4.3), (8.6, 7.6, 4.9), hn, licht=12)
        for k in range(2):
            m.strecke((12.6 + k * 0.6, 12.6, 6.4 + k * 1.4), (14.4 + k * 0.4, 15.0, 7.2 + k * 1.4), 0.9 - 0.2 * k, hz, sym=True)

    def zier_schuhe(self, m):
        st = M["wb_stachel"]
        m.strecke((11.6, 0.6, 3.0), (12.0, 1.0, 1.0), 0.7, st, sym=True)

    def helm(self, m):
        gd, hl, wx, hz, au = M["wb_gold"], M["wb_hell"], M["wb_wachs"], M["wb_harz"], M["wb_auge"]
        f = helmstreifen(self.samen)
        helm_grund(f, gd)
        # Seiten und Hinterkopf: Waben, unten ein Wachsrand
        waben(f, 0, 2, 40, 30, 4.0, gd, wx)
        waben(f, 80, 2, 160, 30, 4.0, gd, wx, ton=-0.03)
        f.form(f.rechteck(0, 32, 160, 41), wx, kante=1)
        f.form(f.rechteck(0, 30, 160, 32), hz, kante=1)
        # Gesicht: glatte Haube, zwei grosse Facettenaugen, Kinnschutz
        f.form(f.poly((41, 0), (79, 0), (79, 41), (41, 41)), gd, kante=3, offen="u", ton=0.05)
        for s in (-1, 1):
            f.form(f.ellipse(60 + s * 9, 20, 7.5), wx, kante=1, umriss=False)
            f.glut(f.ellipse(60 + s * 9, 20, 6.2), au, 4, 0.7)
            for k in range(3):
                f.zier(f.linie([(60 + s * (4 + k * 3), 15), (60 + s * (5 + k * 3), 25)], 0.6), wx)
        f.form(f.poly((50, 30), (70, 30), (66, 41), (54, 41)), hz, kante=2, relief=1.3)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), gd, kante=3, rund=1.4)
        waben(o, 2, 2, 38, 38, 4.0, gd, wx)
        m.schale(f, o, M["futter"])
        m.kasten((9.6, 8.6, 2.8), (12.4, 11.2, 3.1), au, sym=True, licht=13)
        # Fuehler: von der Stirn nach oben und vorn
        m.kette([(6.2, 15.6, 4.6), (5.0, 18.0, 3.6), (4.2, 19.6, 1.6), (4.0, 19.8, 0.2)], [0.7, 0.6, 0.5], wx, spitze=hz, sym=True)


SAETZE = {"wabenwacht": Wabenwacht}
