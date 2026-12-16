# -*- coding: utf-8 -*-
"""Vier Saetze der Stufe URZEITLICH: Bannteufel, Schattenkaiser, Fluchtraeger und Glutatem.

Bannteufel ist ein Daemon, der Magie bricht: zerrissene schwarze Platten mit Rauchgrau, schwarze Risse ueber
allem, in einigen davon glimmt tiefes Karmin. Auf dem Ruecken liegt ein einzelner zerfetzter Teufelsfluegel
ueber der rechten Schulter (die Elytra-Ebene zeichnet beide Seiten gleich, darum ist er aufgemalt und sitzt
im Inventarbild als echtes Blatt). Der Helm traegt eine Krone aus schwarzen Hoernern, eines davon abgebrochen,
darunter schmale rote Augenschlitze.

Schattenkaiser herrscht ueber eine Armee aus Schatten: ein langer schwarzer Kaisermantel mit hohem Kragen und
blauvioletten Leuchtnaehten, Mitternachtsblau und dunkles Silber. Anders als Schattenschwur keine Hoerner und
keine Platten: eine schmale Schattenkrone mit schwebenden Splittern, darunter nur Rauch und zwei Augen.

Fluchtraeger ist ein Fluchbannkaempfer von heute: hochgeschlossener dunkelblauer Rock mit grossem Stehkragen und
Silberknoepfen, ueber Brust und Arme ziehen sich schwarze Fluchmale mit tiefroter Glut. Der Helm ist kein Helm:
weisses Haar, eine weisse Augenbinde mit wehenden Enden und darueber schwebende Fluchzeichen.

Glutatem ist ein Schwertkaempfer mit Feueratem: dunkle Kampfkleidung, Stoffbinden, darueber ein weiter Mantel
in Karmin, dessen Saum von Rot nach Gold in Flammen auslaeuft. Am Kopf ein Haarband mit Glutflammen,
eine halbe Daemonenmaske seitlich getragen und Ohrringe.
"""
import math

import numpy as np

from ruestung_basis import *
from ruestung_mal import rauschen
from ruestung_satz_i import elytra, flachkette, ausfransen, zacken_saum

# ---------------------------------------------------------------- Werkstoffe

# Bannteufel
mat("bt_platte", "obsidian", "#040304", "#0b090b", "#171417", "#2a2629", "#4f494e")
mat("bt_rauch", "metall", "#111013", "#242226", "#3d3a40", "#615d65", "#96929a")
mat("bt_tuch", "samt", "#030203", "#090708", "#120e10", "#1f191c", "#352b30")
mat("bt_leder", "leder", "#060405", "#100b0d", "#1c1417", "#2c2024", "#45343a")
mat("bt_horn", "knochen", "#050404", "#0f0c0c", "#1d1918", "#332d2b", "#5a514d")
mat("bt_karmin", "blank", "#1a0207", "#420611", "#760c1c", "#a81828", "#d8464a")
mat("bt_haut", "leder", "#080203", "#16060a", "#260b11", "#3a121a", "#5a1e26")
mat("bt_riss", "glatt", "#1c0003", "#540008", "#960c16", "#cc2630", "#f26a66", glut=True)
# Schattenkaiser
mat("sk_mantel", "samt", "#020207", "#05060f", "#0b0d1b", "#151a2f", "#252d4c")
mat("sk_blau", "blank", "#04081c", "#0a1438", "#152562", "#263f8e", "#5370c2")
mat("sk_silber", "blank", "#141824", "#2c3246", "#4f5872", "#848fae", "#c9d2ec")
mat("sk_leder", "leder", "#030308", "#080912", "#10121f", "#1b1e30", "#2e3248")
mat("sk_rauch", "glatt", "#030409", "#080b17", "#11162b", "#1e2647", "#343f6e")
mat("sk_glut", "glatt", "#160a52", "#3426b4", "#6656ff", "#a7a0ff", "#efeaff", glut=True)
# Fluchtraeger
mat("ft_rock", "samt", "#02040b", "#060b19", "#0c152d", "#162346", "#29396a")
mat("ft_silber", "blank", "#2a303c", "#566070", "#8e99aa", "#c8d2de", "#ffffff")
mat("ft_weiss", "stoff", "#6e7484", "#a9afbe", "#d6dae4", "#eff1f6", "#ffffff")
mat("ft_haar", "fell", "#585e72", "#959cb2", "#c9cfdd", "#eceff6", "#ffffff")
mat("ft_schwarz", "glatt", "#000000", "#030203", "#070507", "#0e0a0d", "#1a1418")
mat("ft_leder", "leder", "#040407", "#0a0a10", "#14141c", "#22222e", "#383848")
mat("ft_glut", "glatt", "#240003", "#62000a", "#a8081a", "#e0283a", "#ff8c86", glut=True)
# Glutatem
mat("ga_karmin", "samt", "#1c0306", "#41070d", "#710f16", "#a41d20", "#d8473a")
mat("ga_schwarz", "stoff", "#050405", "#0d0b0c", "#181415", "#272122", "#3d3434")
mat("ga_gold", "blank", "#4a2604", "#8c560c", "#cf901e", "#f4c84e", "#fff2b4")
mat("ga_binde", "stoff", "#4a4236", "#7e7462", "#b0a68f", "#d8d0bb", "#f4efe2")
mat("ga_maske", "glatt", "#5e5854", "#9e9690", "#d6d0c8", "#f1ede6", "#ffffff")
mat("ga_holz", "leder", "#1a0f08", "#352012", "#573620", "#7e5534", "#a97c52")
mat("ga_glut", "glatt", "#4a0800", "#a82200", "#ff5c10", "#ffb040", "#fff2c0", glut=True)
mat("ga_flamme", "glatt", "#3c0400", "#901400", "#e8400c", "#ffa22e", "#ffe9a0", glut=True)


def risse_glimm(f, m, la, samen, groesse=9, breite=0.75, kraft=0.25, anteil=0.2):
    """Schwarze Risse, in einem kleinen Teil davon glimmt es."""
    r = f.risse(m, samen, groesse * 1.6, breite * 0.8)
    z = rauschen(f.w, f.h, 5, 5, ("glimm", samen), f.wrap)
    schwelle = 0.95 - anteil * 2.0
    f.mal(r & (z <= schwelle), 0.42)
    f.glut(r & (z > schwelle), la, 1, kraft)


def flammensaum(f, x0, x1, y0, y1, n, samen, rot, gold, schwarz=None):
    """Bahn von y0 nach unten: oben dunkel, dann Flammenzungen von Rot nach Gold, die nach oben lecken."""
    r = zufall("flammen", samen)
    q = f.rechteck(x0, y0, x1, y1)
    zungen = f.nichts()
    breite = (x1 - x0) / n
    for i in range(n + 1):
        x = x0 + i * breite + r.uniform(-1.0, 1.0)
        h = (y1 - y0) * (r.uniform(0.55, 0.95) if i % 2 else r.uniform(0.35, 0.6))
        b = breite * r.uniform(0.6, 0.85)
        k = r.uniform(-1.6, 1.6)
        zungen |= f.poly((x - b, y1 + 1), (x + b, y1 + 1), (x + b * 0.4 + k * 0.5, y1 - h * 0.55), (x + k, y1 - h), (x - b * 0.5 + k * 0.4, y1 - h * 0.5))
    zungen &= q
    t = np.clip((f.Y - y0) / max(1, y1 - y0), 0, 1)
    f.form(zungen, rot, kante=1, relief=0.8, verlauf=-0.3, umriss=False, schatten=False)
    # innen goldener: je tiefer, desto heller
    innen = zungen & ~f.dick(~zungen, 1) & (t > 0.45)
    f.misch(innen, gold.ton(5), 0.6)
    f.misch(zungen & (t > 0.86), gold.ton(6), 0.45)
    rand = f.dick(zungen, 1) & ~zungen & q
    f.mal(rand, 0.55)
    return zungen


# ================================================================ Bannteufel

class Bannteufel(Satz):
    akzent = "#cc2630"
    helm_gui = (12, 212, 0)

    def schwinge_ruecken(self, K):
        """Ein zerfetzter, angelegter Teufelsfluegel ueber der rechten Schulter, Spitze bis an die Huefte."""
        bh, ho, ri, ra, ka = M["bt_haut"], M["bt_rauch"], M["bt_riss"], M["bt_rauch"], M["bt_karmin"]
        wurzel = (93, 2)
        gelenk = (88, 9)
        finger = [(66, 26), (69, 38), (76, 47), (86, 46), (95, 38), (100, 24)]
        haut = K.poly([wurzel, (84, 0)] + finger + [(101, 6)])
        for (ax, ay), (bx, by) in zip(finger[:-1], finger[1:]):
            haut &= ~K.ellipse((ax + bx) / 2 + 1.0, (ay + by) / 2 + 2.6, abs(bx - ax) * 0.38 + 1.6, 3.6)
        z = rauschen(K.w, K.h, 3, 3, ("bt_loch", self.samen), True)
        haut &= ~((z > 1.05) & (K.Y > 16))
        K.form(haut, bh, kante=2, verlauf=0.3, ton=0.12, relief=1.2)
        K.setz(K.dick(haut, 1) & ~haut & (K.a > 0), (0, 0, 0))
        # Adern im Fluegel: dunkles Karmin, einzelne glimmen
        for i, (fx, fy) in enumerate(finger[:-1]):
            nx, ny = finger[i + 1]
            mx, my = (fx + nx) / 2, (fy + ny) / 2
            K.misch(K.linie([((gelenk[0] + mx) / 2, (gelenk[1] + my) / 2), (mx + 1, my - 2)], 0.9) & haut, ka.ton(3), 0.85)
        K.glut(K.linie([(gelenk[0] - 2, gelenk[1] + 4), (79, 27)], 0.7) & haut, ri, 1, 0.2)
        # Knochen in Rauchgrau
        K.form(K.linie([wurzel, gelenk], 3.0), ho, kante=1, relief=1.6, ton=0.1)
        for (fx, fy) in finger:
            K.form(K.linie([gelenk, (fx, fy)], 1.7), ra, kante=1, relief=1.5, ton=0.06)
            K.form(K.poly((fx - 1.3, fy - 1), (fx + 1.3, fy - 1), (fx, fy + 3.2)), ra, kante=1, ton=0.15)
        K.form(K.poly((gelenk[0] - 4, gelenk[1] + 1), (gelenk[0] + 2, gelenk[1] - 2), (gelenk[0] - 2, gelenk[1] - 7)), ra, kante=1, relief=1.6, ton=0.18)
        K.glut(K.ellipse(gelenk[0], gelenk[1], 1.2), ri, 1, 0.4)

    def brust(self):
        K, A = self.K, self.A
        pl, ra, tu, le, ho, ka, ri = (M[n] for n in ("bt_platte", "bt_rauch", "bt_tuch", "bt_leder", "bt_horn", "bt_karmin", "bt_riss"))
        K.form(K.alles(), tu, kante=1)
        # Platten mit zerrissenem Unterrand
        q = zacken_saum(K, -1, 97, 0, 26, 16, "bt_platte", 5)
        K.form(q, pl, kante=2, verlauf=0.18)
        kuerass(K, pl, ra, y0=1, y1=21, b=15, ausschnitt=5)
        risse_glimm(K, q, ri, "bt_k", 10, 0.8, 0.22, 0.22)
        # Bannzeichen: zerbrochener Ring mit Schraegstrich, in Karmin
        ring = K.ring(32, 12, 5.6, 1.3) & ~K.poly((35, 4), (39, 4), (39, 9), (35, 7))
        K.form(ring, ka, kante=1, relief=1.4)
        K.form(K.linie([(28.2, 16.2), (35.8, 7.8)], 1.5), ka, kante=1, relief=1.4)
        K.glut(K.linie([(28.6, 15.8), (35.4, 8.2)], 0.6), ri, 1, 0.3)
        # Bauch: Schienen, Guertel, zerrissener Schoss
        bauchschienen(K, pl, None, y0=27, n=2, hoehe=5, b=12, tief=2)
        guertel(K, le, ra, 36, 40)
        K.juwel(32, 38, 1.3, ri, raute=True)
        s = zacken_saum(K, -1, 97, 40, 49, 18, "bt_schoss", 7)
        K.form(s, tu, kante=1, ton=0.03)
        for x in (8, 26, 44, 61, 77):
            K.gravur(K.linie([(x, 41), (x + 1, 48)], 0.9) & s)
        # Ruecken: Schulterblatt-Platte, darueber der eine Fluegel
        K.form(K.poly((66, 1), (82, 1), (80, 22), (68, 25)), pl, kante=2, relief=1.2)
        risse_glimm(K, K.rechteck(64, 0, 84, 26), ri, "bt_kr", 8, 0.8, 0.2, 0.2)
        self.schwinge_ruecken(K)
        self.Ko.form(self.Ko.alles(), pl, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.0, 6), ra, kante=1)
        self.Ku.form(self.Ku.alles(), tu)
        # Arme: Stachelschulter, Armschiene mit Krallen, zerrissener Aermel
        aermel(A, tu, ton=-0.02)
        schulter(A, pl, ra, lagen=3, hoehe=8, b=24, tief=6, spitz=True)
        for x in (AA - 8, AA, AA + 8):
            A.form(A.poly((x - 2.4, 10), (x + 0.6, -0.5), (x + 2.4, 10)), ho, kante=1, relief=1.5)
        risse_glimm(A, A.rechteck(-1, 0, 65, 22), ri, "bt_a", 8, 0.8, 0.2, 0.18)
        q = zacken_saum(A, -1, 65, 22, 30, 12, "bt_arm", 5)
        A.form(q & (A.Y > 21), tu, kante=1, ton=0.04)
        stulpe(A, pl, ra, y0=29, y1=44, tief=-5, handschuh=le)
        risse_glimm(A, A.rechteck(-1, 29, 65, 42), ri, "bt_au", 7, 0.8, 0.22, 0.25)
        for x in (AV - 5, AV - 1.7, AV + 1.7, AV + 5):
            A.form(A.poly((x - 1.1, 44), (x + 1.1, 44), (x, 48.8)), ho, kante=1, relief=1.5)
        arm_oben(self.Ao, pl, ra)
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        pl, ra, tu, le, ho, ka, ri = (M[n] for n in ("bt_platte", "bt_rauch", "bt_tuch", "bt_leder", "bt_horn", "bt_karmin", "bt_riss"))
        H.form(H.alles(), tu, kante=1)
        platte_rundum(H, le, 26, 31, offen="u", kante=1)
        H.juwel(KV, 28.5, 1.4, ri, raute=True)
        for c in (KV, KH):
            for s in (-1, 1):
                q = H.poly((c + s * 1.5, 31), (c + s * 14, 31), (c + s * 12, 45), (c + s * 8, 43), (c + s * 5, 48), (c + s * 2, 44))
                H.form(q, pl, kante=2, relief=1.3)
                risse_glimm(H, q, ri, "bt_h%d%d" % (c, s), 7, 0.8, 0.2, 0.2)
        L.form(L.alles(), tu, kante=1)
        schenkel(L, pl, ra, 1, 19, lagen=2)
        risse_glimm(L, L.rechteck(-1, 0, 65, 20), ri, "bt_l", 8, 0.8, 0.22, 0.2)
        # zerrissene Hose zwischen den Platten
        for x in (AA - 3, AI + 2, AH + 4):
            L.gravur(L.linie([(x, 20), (x + 2, 26), (x, 31)], 0.9))
        knie(L, pl, ra, 24, 5.5, "spitz")
        L.form(L.poly((AV - 2.2, 27), (AV, 18.5), (AV + 2.2, 27)), ho, kante=1, relief=1.5)
        schienbein(L, pl, ra, 33)
        risse_glimm(L, L.rechteck(-1, 31, 65, 48), ri, "bt_lb", 7, 0.8, 0.2, 0.2)

    def schuhe(self):
        S = self.S
        pl, ra, le, ho, ri = M["bt_platte"], M["bt_rauch"], M["bt_leder"], M["bt_horn"], M["bt_riss"]
        stiefel(S, pl, le, None, y0=28, stulpe=ra, stulpe_h=2, kappe=pl, spitz=5)
        risse_glimm(S, S.rechteck(-1, 30, 65, 46), ri, "bt_s", 7, 0.8, 0.22, 0.22)
        for dx in (-4.5, 0, 4.5):
            S.form(S.poly((AV + dx - 1.4, 43), (AV + dx + 1.4, 43), (AV + dx, 48.6)), ho, kante=1, relief=1.5)
        for x in (AA, AH):
            S.form(S.poly((x - 2, 36), (x, 28.5), (x + 2, 36)), ho, kante=1, relief=1.5)
        sohle_flaeche(self.Su, le)

    # ------------------------------------------------------------ Inventarbilder

    def fluegel_blatt(self, w=40, h=44):
        bh, ho, ri = M["bt_haut"], M["bt_rauch"], M["bt_riss"]
        f = Flaeche(w, h, samen=self.samen + 7)
        wurzel = (3, 4)
        finger = [(38, 6), (37, 20), (30, 32), (20, 41), (9, 43)]
        haut = f.poly([wurzel] + finger + [(2, 30)])
        for (ax, ay), (bx, by) in zip(finger[:-1], finger[1:]):
            haut &= ~f.ellipse((ax + bx) / 2 - 2, (ay + by) / 2 - 1, 3.6, 3.6)
        z = rauschen(w, h, 3, 3, ("bt_blatt", self.samen))
        haut &= ~(z > 1.2)
        f.form(haut, bh, kante=1, aussen=True, verlauf=0.2, ton=0.12)
        for (fx, fy) in finger:
            f.glut(f.linie([((wurzel[0] + fx) / 2, (wurzel[1] + fy) / 2), ((wurzel[0] + fx) / 2 + 3, (wurzel[1] + fy) / 2 + 4)], 0.7) & haut, ri, 1, 0.2)
            f.form(f.linie([wurzel, (fx, fy)], 1.6), ho, kante=1, relief=1.4, aussen=True)
        f.form(f.ellipse(wurzel[0] + 1, wurzel[1] + 1, 2.4), ho, kante=1, relief=1.5, aussen=True)
        return f

    def zier_brust(self, m):
        pl, ra, ho, ri = M["bt_platte"], M["bt_rauch"], M["bt_horn"], M["bt_riss"]
        for k in range(2):
            m.kasten((11.6 + 0.3 * k, 12.6 - 1.5 * k, 4.8), (16.4 - 0.2 * k, 13.4 - 1.5 * k, 11.2), pl if k == 0 else ra,
                     rot=(0, 0, -22 - 4 * k), um=(12.2, 14, 8), sym=True, kante=2)
        for z in (6.0, 9.6):
            m.kette([(15.2, 13.4, z), (16.4, 15.4, z + 0.4), (16.8, 17.0, z + 1.2)], [0.9, 0.5], ho, sym=True)
        m.kasten((7.3, 8.3, 4.5), (8.7, 9.7, 5.0), ri, rot=(0, 0, 45), um=(8, 9, 4.8))
        # der eine Fluegel, rechts hinten
        m.blatt(self.fluegel_blatt(), (14.6, 9.2, 11.6), 10.0, 11.0, rot=(0, -24, 0), um=(11, 9.2, 11.0))

    def zier_beine(self, m):
        m.kasten((10.1, 5.6, 5.5), (10.9, 6.6, 5.9), M["bt_riss"], rot=(0, 0, 45), sym=True)

    def zier_schuhe(self, m):
        ho = M["bt_horn"]
        m.kette([(11.2, 4.0, 11.0), (11.6, 6.4, 12.4), (11.4, 7.8, 12.8)], [0.9, 0.5], ho, sym=True)

    # ------------------------------------------------------------ Helm

    def helm(self, m):
        pl, ra, ho, ka, ri = M["bt_platte"], M["bt_rauch"], M["bt_horn"], M["bt_karmin"], M["bt_riss"]
        f = helmstreifen(self.samen)
        helm_grund(f, pl)
        risse_glimm(f, f.alles() & ~f.rechteck(40, 0, 80, 41), ri, "bt_hs", 9, 0.8, 0.22, 0.2)
        # Kronreif aus Rauchgrau
        f.form(f.rechteck(-1, 7, 161, 11), ra, kante=1, relief=1.4)
        # Wangen und Nacken in Lagen
        for x, sp in ((20, 1), (100, -1)):
            for k in range(2):
                q = f.poly((x + sp * 18, 15 + k * 9), (x - sp * 15, 12 + k * 9), (x - sp * 19, 17 + k * 9), (x + sp * 18, 22 + k * 9))
                f.form(q, pl, kante=2, relief=1.4, ton=0.05 - 0.04 * k)
        for k in range(3):
            f.form(bogenband(f, 140, 19, 16 + k * 7, 21 + k * 7, 2), pl, kante=1, ton=0.04 - 0.03 * k)
        # Gesicht: schwere Stirn, schmale rote Schlitze, Kiefer mit Rissen
        f.form(f.rechteck(40, 0, 80, 41), pl, kante=2, offen="u")
        f.form(f.poly((42, 15), (78, 15), (76, 26), (60, 30), (44, 26)), M["dunkel"], kante=1, relief=-0.6, schatten=False)
        for s in (-1, 1):
            f.form(f.poly((60 + s * 0.5, 9), (60 + s * 20, 7), (60 + s * 20, 13), (60 + s * 4, 20)), pl, kante=2, relief=1.7, ton=0.1, rund=1.0)
            f.glut(f.poly((60 + s * 4, 21.2), (60 + s * 14, 18.4), (60 + s * 13.4, 20.2), (60 + s * 4.6, 22.6)), ri, 2, 0.55)
        f.form(f.poly((58.6, 17), (61.4, 17), (61, 28), (60, 30), (59, 28)), pl, kante=1, relief=1.5, ton=0.12)
        f.form(f.poly((44, 28), (76, 28), (72, 38), (60, 41), (48, 38)), pl, kante=2, relief=1.4, ton=0.04)
        for x in (52, 56, 64, 68):
            f.gravur(f.linie([(x, 31), (x + (1 if x > 60 else -1), 38)], 0.9))
        risse_glimm(f, f.poly((44, 28), (76, 28), (72, 38), (60, 41), (48, 38)) | f.rechteck(40, 0, 80, 10), ri, "bt_hg", 6, 0.8, 0.25, 0.25)
        # Bannzeichen auf der Stirn
        f.form(f.ring(60, 4.6, 3.2, 1.0) & ~f.rechteck(61.5, 0, 64, 3.5), ka, kante=1, relief=1.4)
        f.glut(f.linie([(58, 6.8), (62.2, 2.4)], 0.8), ri, 1, 0.35)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), pl, kante=3, rund=1.2)
        risse_glimm(o, o.alles(), ri, "bt_ho", 9, 0.8, 0.22, 0.2)
        o.form(o.ring(20, 20, 17, 2.2), ra, kante=1)
        m.schale(f, o, M["futter"])

        # Augen: schmale Schlitze
        m.kasten((9.0, 7.75, 2.85), (12.0, 8.2, 3.1), ri, rot=(0, 0, 14), sym=True)
        # Krone aus Hoernern: grosses Paar an den Schlaefen, rechts ganz, links abgebrochen
        m.kette([(12.6, 11.0, 7.0), (14.6, 12.4, 7.4), (15.8, 14.6, 7.8), (16.0, 17.2, 8.4), (15.2, 19.6, 9.0)],
                [2.2, 1.8, 1.4, 1.0], ho, spitze=M["bt_rauch"])
        m.kette([(3.4, 11.0, 7.0), (1.4, 12.4, 7.4), (0.4, 14.2, 7.8)], [2.2, 1.8], ho)
        # Bruchstelle: kantige Splitter, innen glimmt es
        m.kasten((-0.5, 14.6, 7.0), (1.3, 15.4, 8.8), ho, rot=(10, 0, 28), um=(0.4, 15, 7.9))
        m.kasten((-0.1, 15.1, 7.5), (0.9, 15.6, 8.3), ri, rot=(10, 0, 28), um=(0.4, 15.3, 7.9))
        m.kasten((1.0, 15.0, 7.4), (1.6, 16.2, 8.0), ho, rot=(0, 0, -18), um=(1.3, 15.4, 7.7))
        # kleinere Hoerner im Kreis ueber dem Kronreif
        for k, (x, z, h, w) in enumerate(((5.0, 3.6, 2.6, -12), (8.0, 3.2, 3.6, 0), (11.0, 3.6, 2.6, 12), (4.0, 7.6, 2.2, -20), (12.0, 7.6, 2.2, 20),
                                         (5.6, 11.6, 2.0, -14), (10.4, 11.6, 2.0, 14))):
            a = (x, 12.6, z)
            b = (x + math.sin(math.radians(w)) * h * 0.6, 12.6 + h, z - (0.8 if z < 6 else -0.6))
            m.kette([a, ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2), b], [0.9, 0.55], ho,
                    spitze=M["bt_rauch"] if k == 1 else ho)
        # Kinnspitze
        m.kasten((7.2, 1.8, 2.5), (8.8, 3.6, 3.4), pl, rot=(-26, 0, 0), um=(8, 3.6, 3.4), kante=2)


# ================================================================ Schattenkaiser

class Schattenkaiser(Satz):
    akzent = "#6656ff"
    helm_gui = (12, 205, 0)

    def brust(self):
        K, A = self.K, self.A
        mt, bl, si, le, gl = M["sk_mantel"], M["sk_blau"], M["sk_silber"], M["sk_leder"], M["sk_glut"]
        K.form(K.alles(), mt, kante=1, verlauf=0.2)
        # Weste in Mitternachtsblau, vorn sichtbar, Silberknoepfe
        weste = K.poly((25, 4), (39, 4), (36, 38), (28, 38))
        K.form(weste, bl, kante=1, relief=1.0, ton=-0.06)
        for y in (10, 16, 22, 28, 34):
            K.juwel(32, y, 1.1, si)
        # Revers: zwei Mantelhaelften mit leuchtender Kante
        for s in (-1, 1):
            q = K.poly((32 + s * 7.5, 0), (32 + s * 16, 0), (32 + s * 16, 49), (32 + s * 4.2, 49), (32 + s * 4.8, 36), (32 + s * 7, 18))
            K.form(q, mt, kante=2, relief=1.1, ton=0.04)
            K.glut(K.linie([(32 + s * 7.6, 1), (32 + s * 7.0, 18), (32 + s * 4.9, 36), (32 + s * 4.3, 48)], 0.8), gl, 2, 0.45)
            # Brustnaht: ein geschwungener Bogen
            K.glut(K.linie([(32 + s * 15.5, 8), (32 + s * 11, 12), (32 + s * 9, 20)], 0.7), gl, 1, 0.3)
        # hoher Kragen rundum, vorn offen
        kr = K.rechteck(-1, 0, 97, 6) & ~K.poly((26, -1), (38, -1), (32, 7))
        K.form(kr, mt, kante=1, relief=1.4, ton=0.1)
        K.zier(K.rechteck(-1, 5, 97, 6.6) & ~K.rechteck(24, 0, 40, 9), bl)
        K.glut(K.rechteck(-1, 0, 97, 1.0) & ~K.rechteck(24, 0, 40, 9), gl, 1, 0.3)
        # Guertel
        K.form(K.rechteck(-1, 38, 97, 41.5), le, kante=1)
        K.form(K.rechteck(29, 37.2, 35, 42.3), si, kante=1, relief=1.4)
        K.glut(K.rechteck(31, 38.6, 33, 40.9), gl, 1, 0.4)
        # Seiten- und Rueckennaht mit Licht, Wappen auf dem Ruecken
        for x in (8, 56):
            K.glut(K.linie([(x, 7), (x, 48)], 0.7), gl, 1, 0.3)
        K.glut(K.linie([(80, 7), (80, 38)], 0.7), gl, 1, 0.3)
        kro = K.poly((72, 18), (74, 12), (76.5, 16), (80, 9), (83.5, 16), (86, 12), (88, 18), (88, 21), (72, 21))
        K.form(kro, bl, kante=1, relief=1.4)
        K.glut(K.linie([(73, 19.5), (87, 19.5)], 0.7), gl, 1, 0.4)
        # Schulterstuecke
        self.Ko.form(self.Ko.alles(), mt, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.0, 6), bl, kante=1)
        self.Ko.glut(self.Ko.ring(16, 8, 9.6, 0.8, 4.2), gl, 1, 0.3)
        self.Ku.form(self.Ku.alles(), mt)
        # Arme: Mantelaermel, Epaulette mit Fransen aus Licht, Stulpe in Blau, schwarzer Handschuh
        aermel(A, mt, ton=0.0)
        q = bogenband(A, AA, 22, -2, 5, 4)
        A.form(q, bl, kante=2, offen="o", relief=1.3)
        A.zier(q & ~A.schieb(q, 0, -2) & (A.Y > 3), si)
        for x in range(int(AA - 20), int(AA + 21), 3):
            A.glut(A.linie([(x, 7.5), (x, 7.5 + 3.0 - abs(x - AA) * 0.1)], 0.8), gl, 1, 0.25)
        for x in (AA - 6, AA + 6):
            A.juwel(x, 2.6, 1.0, si)
        A.glut(A.linie([(AA, 12), (AA, 33)], 0.7), gl, 1, 0.3)
        A.form(A.rechteck(-1, 33, 65, 41), bl, kante=2, relief=1.2)
        A.zier(A.rechteck(-1, 33, 65, 34.6), si)
        A.glut(A.rechteck(-1, 39, 65, 39.9), gl, 1, 0.35)
        for x in (AV - 3, AV + 3):
            A.juwel(x, 36.6, 0.9, si)
        A.form(A.rechteck(-1, 41, 65, 49), le, kante=1, offen="u", stil="leder")
        arm_oben(self.Ao, bl, si)
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        mt, bl, si, le, gl = M["sk_mantel"], M["sk_blau"], M["sk_silber"], M["sk_leder"], M["sk_glut"]
        H.form(H.alles(), mt, kante=1)
        platte_rundum(H, le, 26, 30, offen="u", kante=1)
        H.form(H.rechteck(KV - 3, 25.4, KV + 3, 30.6), si, kante=1, relief=1.4)
        # Mantelschoesse: vorn geteilt, Kante aus Licht
        for s in (-1, 1):
            q = H.poly((KV + s * 4.5, 30), (KV + s * 16, 30), (KV + s * 16, 49), (KV + s * 3.8, 49))
            H.form(q, mt, kante=2, relief=1.1, ton=0.04)
            H.glut(H.linie([(KV + s * 4.4, 30), (KV + s * 3.9, 48)], 0.8), gl, 2, 0.4)
        H.glut(H.linie([(KH, 30), (KH, 48)], 0.7), gl, 1, 0.3)
        # Beine: dunkelblaue Hose mit Lichtstreifen aussen, darueber der lange Mantel an Seite und Ruecken
        L.form(L.alles(), bl, kante=1, ton=-0.2)
        q = L.poly((AA - 16 + 64, 0), (64, 0), (64, 30), (AA - 16 + 64, 33)) | L.poly((0, 0), (AA + 13, 0), (AA + 12, 31), (0, 33))
        L.form(q, mt, kante=2, relief=1.1, ton=0.03)
        L.glut(L.linie([(AA + 12.6, 0), (AA + 11.6, 31)], 0.8), gl, 2, 0.4)
        L.glut(L.linie([(AH - 8, 31.5), (64, 32.5)], 0.7) | L.linie([(0, 32.5), (AA + 11.6, 31)], 0.7), gl, 1, 0.35)
        L.glut(L.linie([(AV + 6.5, 4), (AV + 6.5, 47)], 0.6), gl, 1, 0.22)
        L.gravur(L.linie([(AV - 2, 2), (AV - 2, 47)], 0.9))

    def schuhe(self):
        S = self.S
        mt, bl, si, le, gl = M["sk_mantel"], M["sk_blau"], M["sk_silber"], M["sk_leder"], M["sk_glut"]
        stiefel(S, le, mt, None, y0=26, stulpe=bl, stulpe_h=3, kappe=None, spitz=4)
        S.form(S.rechteck(-1, 36, 65, 38), si, kante=1, relief=1.3)
        S.form(S.rechteck(AA - 2, 35.4, AA + 2, 38.6), si, kante=1, relief=1.5)
        S.glut(S.linie([(AV, 26), (AV, 35)], 0.7), gl, 1, 0.35)
        S.glut(S.rechteck(-1, 45.2, 65, 46), gl, 1, 0.25)
        sohle_flaeche(self.Su, le)

    # ------------------------------------------------------------ Mantel

    def fluegel_bild(self):
        """Langer Kaisermantel: schwarz, innen Mitternachtsblau, Saum in Spitzen mit Licht, Kronwappen."""
        mt, bl, si, gl = M["sk_mantel"], M["sk_blau"], M["sk_silber"], M["sk_glut"]

        def bahn(innen):
            f = Flaeche(40, 80, samen=self.samen + (31 if innen else 30))
            pts = [(-1, 0), (41, 0), (41, 70), (30, 79), (20, 72), (10, 79), (-1, 70)]
            q = f.poly(pts)
            f.form(q, bl if innen else mt, kante=1, verlauf=0.3, aussen=True, ton=-0.1 if innen else 0.02)
            for i, x in enumerate((8, 16, 24, 32)):
                l = f.linie([(x, 8), (x + (1.2 if i % 2 else -1.2), 72)], 1.0) & q
                f.mal(l, 0.62)
                f.mal(f.schieb(l, 1, 0) & q & ~l, 1.25)
            saum = q & ~f.schieb(q, 0, -2)
            f.glut(saum, gl, 2, 0.45)
            f.glut(f.rechteck(0, 0, 1.6, 70) & q, gl, 1, 0.35)
            if not innen:
                f.zier(f.linie([(-1, 64), (41, 64)], 1.4) & q, si)
                for x in (5, 15, 25, 35):
                    f.juwel(x, 67.5, 0.9, si)
                # halbe Krone an der Rueckennaht: zusammen ein Wappen
                kro = f.poly((41, 22), (41, 10), (36, 16), (33, 9), (30, 16), (28, 13), (27, 22))
                f.form(kro, bl, kante=1, relief=1.4)
                f.glut(f.linie([(28, 20), (41, 20)], 0.8), gl, 1, 0.4)
                f.glut(f.ellipse(36, 14, 1.0), gl, 1, 0.4)
            f.form(f.rechteck(-1, 0, 41, 5), mt, kante=1, relief=1.4, ton=0.12)
            f.zier(f.rechteck(-1, 4, 41, 5.6), bl)
            return f

        return elytra(bahn(False), bahn(True).dreh(kx=True))

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        mt, bl, si, gl = M["sk_mantel"], M["sk_blau"], M["sk_silber"], M["sk_glut"]
        m.kasten((11.6, 12.6, 4.8), (16.2, 13.6, 11.2), bl, rot=(0, 0, -20), um=(12.2, 14, 8), sym=True, kante=2)
        for x in range(4):
            m.kasten((15.4 - 0.1 * x, 10.6, 5.4 + x * 1.6), (15.8 - 0.1 * x, 12.4, 5.9 + x * 1.6), gl, rot=(0, 0, -20), um=(12.2, 14, 8), sym=True)
        # hoher Kragen
        m.kasten((4.0, 13.6, 9.6), (12.0, 17.0, 10.4), mt, rot=(-14, 0, 0), um=(8, 14, 10), kante=2)
        m.kasten((3.4, 13.6, 5.4), (4.2, 16.6, 10.2), mt, rot=(0, 0, 10), um=(3.8, 14, 8), kante=2, sym=True)
        m.kasten((3.9, 16.6, 9.3), (12.1, 17.2, 10.1), gl, rot=(-14, 0, 0), um=(8, 14, 10))

    def zier_beine(self, m):
        m.kasten((10.1, 5.6, 5.5), (10.9, 6.6, 5.9), M["sk_glut"], rot=(0, 0, 45), sym=True)

    def zier_schuhe(self, m):
        m.kasten((12.9, 3.0, 7.0), (13.5, 3.6, 8.2), M["sk_silber"], sym=True)

    # ------------------------------------------------------------ Helm

    def helm(self, m):
        mt, bl, si, gl, ra = M["sk_mantel"], M["sk_blau"], M["sk_silber"], M["sk_glut"], M["sk_rauch"]
        f = helmstreifen(self.samen)
        # Kapuze aus Schatten: weicher Stoff, unten in Rauch aufgeloest
        f.form(f.alles(), mt, kante=1, verlauf=0.3, offen="o", stil="samt")
        z = rauschen(160, 40, 4, 3, ("sk_kap", self.samen), True)
        f.misch(z > 0.6, ra.ton(4), 0.4)
        # Gesicht: nur Finsternis, darin zwei Augen und Rauchfaeden
        gesicht = f.poly((44, 8), (76, 8), (77, 30), (68, 40), (52, 40), (43, 30))
        f.form(gesicht, M["dunkel"], kante=1, relief=-0.4, schatten=False)
        for k, (x, y) in enumerate(((49, 30), (70, 28), (56, 36), (64, 35))):
            f.misch(f.linie([(x, y), (x + (2 if k % 2 else -2), y - 6), (x, y - 10)], 1.0) & gesicht, ra.ton(5), 0.6)
        for s in (-1, 1):
            auge = f.poly((60 + s * 3.5, 19.5), (60 + s * 12.5, 17.4), (60 + s * 11.6, 21.2), (60 + s * 5, 22.2))
            f.glut(auge, gl, 3, 0.6)
        # Kapuzenrand und Kronreif
        f.zier(f.dick(gesicht, 1) & ~gesicht, bl)
        f.form(f.rechteck(-1, 2, 161, 5.5), si, kante=1, relief=1.4)
        f.glut(f.rechteck(-1, 3.4, 161, 4.2), gl, 1, 0.3)
        f.glut(f.linie([(140, 6), (140, 38)], 0.7), gl, 1, 0.3)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), mt, kante=3, rund=1.2, stil="samt")
        o.form(o.ring(20, 20, 18.6, 1.6), si, kante=1)
        m.schale(f, o, M["futter"])

        # Augen und Rauch davor
        m.kasten((9.2, 7.7, 2.8), (11.9, 8.4, 3.05), gl, rot=(0, 0, 9), sym=True)
        # Schmale Krone: duenner Reif knapp ueber der Stirn, fuenf schlanke Zacken, die mittlere am hoechsten
        P = lambda w, r=5.35: (8 + r * math.sin(math.radians(w)), 2.75 + r * (1 - math.cos(math.radians(w))))
        for w0, w1 in ((-75, -45), (-45, -15), (-15, 15), (15, 45), (45, 75)):
            (x0, z0), (x1, z1) = P(w0), P(w1)
            m.strecke((x0, 12.9, z0), (x1, 12.9, z1), 0.55, si, b1=0.35)
        for w, h in ((-60, 2.0), (-30, 3.0), (0, 4.6), (30, 3.0), (60, 2.0)):
            x, z = P(w)
            flachkette(m, [(x, 12.6, z), (x, 12.6 + h * 0.62, z - 0.1), (x, 12.6 + h, z)], [(0.8, 0.35), (0.4, 0.3)], si, dreh=-w)
        m.kasten((7.55, 16.0, 2.35), (8.45, 17.0, 2.95), gl, rot=(0, 0, 45), um=(8, 16.5, 2.65))
        # Vier Splitter schweben als Ring hinter der Krone, schwarz mit Lichtkern
        for i, w in enumerate((-115, -45, 45, 115)):
            r = math.radians(w)
            x, z = 8 + 7.6 * math.sin(r), 8.4 - 7.0 * math.cos(r)
            y = 16.2 + (0.8 if i in (1, 2) else 0.0)
            h = 1.9 if i in (1, 2) else 1.4
            rot = (0, -w, 18 if x > 8 else -18)
            m.kasten((x - 0.5, y - h, z - 0.3), (x + 0.5, y + h, z + 0.3), mt, rot=rot, um=(x, y, z))
            m.kasten((x - 0.22, y - h * 0.6, z - 0.4), (x + 0.22, y + h * 0.6, z + 0.4), gl, rot=rot, um=(x, y, z))
        # Rauch zieht an den Schlaefen nach hinten
        for sp in (-1, 1):
            for i in range(3):
                g = 1.5 - 0.3 * i
                cx = 8 + sp * (5.6 + 0.5 * i)
                cy, cz = 8.6 + 0.9 * i, 9.0 + 1.6 * i
                m.kasten((cx - g / 2, cy - g / 2, cz - g / 2), (cx + g / 2, cy + g / 2, cz + g / 2), ra, rot=(20 * i, 30 + 25 * i, 10))
        # Hoher Kragen am Hals: hinten und an den Seiten, nach aussen geneigt
        m.kasten((3.0, 1.0, 12.9), (13.0, 5.4, 13.6), mt, rot=(-16, 0, 0), um=(8, 3.0, 13.2), kante=2)
        m.kasten((3.2, 5.0, 13.6), (12.8, 5.5, 14.3), gl, rot=(-16, 0, 0), um=(8, 3.0, 13.2))
        m.kasten((2.4, 1.0, 5.4), (3.1, 5.0, 12.6), mt, rot=(0, 0, -14), um=(3.0, 3.0, 9), sym=True, kante=2)
        m.kasten((1.8, 4.7, 5.6), (2.4, 5.2, 12.4), gl, rot=(0, 0, -14), um=(3.0, 3.0, 9), sym=True)


# ================================================================ Fluchtraeger

class Fluchtraeger(Satz):
    akzent = "#e0283a"
    helm_gui = (10, 212, 0)

    @staticmethod
    def fluchmal(f, pfade, sw, gl, breite=1.4):
        """Schwarze, geschwungene Male mit duennem roten Glutrand."""
        m = f.nichts()
        for p in pfade:
            n = len(p)
            for i in range(n - 1):
                # Male laufen spitz aus
                b = breite * (1.0 - 0.6 * i / max(1, n - 2))
                m |= f.linie([p[i], p[i + 1]], b)
        hof = f.dick(m, 1) & ~m & (f.a > 0)
        f.setz(hof, gl.ton(2), 0.8)
        f.setz(m, sw.ton(1))
        f.setz(m & ~f.schieb(m, 0, 1), sw.ton(5))
        return m

    @staticmethod
    def ranke(x0, y0, laenge, winkel, kurve, n=8):
        pts = []
        x, y, w = x0, y0, math.radians(winkel)
        for i in range(n + 1):
            pts.append((x, y))
            x += math.cos(w) * laenge / n
            y += math.sin(w) * laenge / n
            w += math.radians(kurve) / n * (1 + 0.6 * i / n)
        return pts

    def brust(self):
        K, A = self.K, self.A
        rk, si, ws, sw, le, gl = M["ft_rock"], M["ft_silber"], M["ft_weiss"], M["ft_schwarz"], M["ft_leder"], M["ft_glut"]
        K.form(K.alles(), rk, kante=1, verlauf=0.15)
        # Knopfleiste mit Silberknoepfen
        K.form(K.rechteck(30.6, 9, 33.4, 49), rk, kante=1, relief=1.2, ton=0.06)
        for y in (12, 18.5, 25, 31.5):
            K.niete(31, y, si, gross=True)
        # Nahtlinien und Taschenpatten
        for s in (-1, 1):
            K.gravur(K.linie([(32 + s * 11, 9), (32 + s * 9, 22), (32 + s * 10, 37)], 0.9))
            K.form(K.rechteck(32 + (s - 1) * 6 + (s + 1) * 0.5, 30, 32 + (s + 1) * 6 + (s - 1) * 0.5, 32.4), rk, kante=1, relief=1.3, ton=0.08)
        # Guertel
        K.form(K.rechteck(-1, 38, 97, 41.5), le, kante=1)
        K.form(K.rechteck(29.4, 37.4, 34.6, 42.1), si, kante=1, relief=1.4)
        K.form(K.rechteck(30.8, 38.6, 33.2, 40.9), le, kante=1, ton=-0.2, schatten=False)
        # grosser Stehkragen: rundum hoch, vorn geschlossen, Kante silbern, innen weiss
        kr = K.rechteck(-1, 0, 97, 9)
        K.form(kr, rk, kante=2, relief=1.5, ton=0.12)
        K.zier(K.rechteck(-1, 8, 97, 9.6), si)
        K.form(K.rechteck(-1, 0, 97, 1.4), ws, kante=1, relief=0.8, umriss=False)
        K.gravur(K.linie([(32, 0), (32, 9)], 0.9))
        K.niete(31, 4, si, gross=True)
        # Fluchmale: ueber die linke Brust, um die Seite, auf den Ruecken
        pf = [self.ranke(47, 10, 16, 150, -150, 10), self.ranke(47, 10, 14, 95, 120, 10), self.ranke(36.5, 20, 8, -60, 160, 6),
              self.ranke(64, 12, 14, 30, 130, 10), self.ranke(64, 12, 10, -40, -120, 8)]
        self.fluchmal(K, pf, sw, gl, 2.2)
        for (x, y) in ((47, 10), (64, 12)):
            K.setz(K.ellipse(x, y, 1.6), sw.ton(1))
            K.setz(K.ellipse(x, y, 0.7), gl.ton(4))
        self.Ko.form(self.Ko.alles(), rk, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.0, 6), ws, kante=1)
        self.Ku.form(self.Ku.alles(), rk)
        # Arme: schlichte Aermel, um den Arm laufen die Male, weisse Manschette, schwarzer Handschuh
        aermel(A, rk)
        A.gravur(A.linie([(AH, 0), (AH, 40)], 0.9))
        pf = [[(x, 6 + x * 0.42 + 2.5 * math.sin(x / 9.0)) for x in range(-2, 67, 3)],
              self.ranke(AV - 2, 20, 12, 70, 140, 8), self.ranke(AA + 2, 12, 10, 120, -140, 8)]
        self.fluchmal(A, pf, sw, gl, 2.0)
        A.form(A.rechteck(-1, 38, 65, 42), ws, kante=1, relief=1.2)
        A.niete(AV - 1, 39, si)
        A.form(A.rechteck(-1, 42, 65, 49), sw, kante=1, offen="u", stil="leder")
        arm_oben(self.Ao, rk)
        self.Au.form(self.Au.alles(), sw)

    def beine(self):
        H, L = self.H, self.L
        rk, si, sw, le, gl = M["ft_rock"], M["ft_silber"], M["ft_schwarz"], M["ft_leder"], M["ft_glut"]
        H.form(H.alles(), rk, kante=1)
        platte_rundum(H, le, 26, 30, offen="u", kante=1)
        H.form(H.rechteck(KV - 2.6, 25.6, KV + 2.6, 30.4), si, kante=1, relief=1.4)
        H.form(H.rechteck(KV - 6, 30, KV + 6, 49), rk, kante=1, relief=1.0, ton=0.04)
        H.gravur(H.linie([(KV, 30), (KV, 48)], 0.9))
        L.form(L.alles(), rk, kante=1, verlauf=0.15)
        L.gravur(L.linie([(AV, 0), (AV, 48)], 0.9))
        L.gravur(L.linie([(AA, 0), (AA, 48)], 0.9))
        pf = [self.ranke(AA - 2, 47, 16, -80, 70, 8), self.ranke(AH + 2, 47, 12, -100, -90, 8)]
        self.fluchmal(L, pf, M["ft_schwarz"], gl, 1.8)

    def schuhe(self):
        S = self.S
        sw, le, si = M["ft_schwarz"], M["ft_leder"], M["ft_silber"]
        stiefel(S, le, sw, None, y0=34, stulpe=None, kappe=le, spitz=0)
        S.form(S.rechteck(-1, 34, 65, 36), sw, kante=1)
        for y in (37.5, 40.5):
            S.form(S.linie([(AV - 4, y), (AV + 4, y)], 0.9), M["ft_weiss"], kante=1, umriss=False, schatten=False)
        sohle_flaeche(self.Su, sw)

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        rk, si, gl = M["ft_rock"], M["ft_silber"], M["ft_glut"]
        m.kasten((4.0, 13.4, 4.6), (12.0, 16.4, 5.4), rk, kante=2)
        m.kasten((4.0, 13.4, 10.6), (12.0, 16.6, 11.4), rk, kante=2)
        m.kasten((3.2, 13.4, 5.0), (4.0, 16.4, 11.0), rk, sym=True, kante=2)
        m.kasten((7.4, 14.2, 4.3), (8.6, 15.4, 4.6), si)
        m.kasten((7.3, 9.6, 4.9), (8.7, 10.6, 5.25), gl, rot=(0, 0, 45), um=(8, 10.1, 5.1))

    def zier_beine(self, m):
        m.kasten((10.1, 5.6, 5.5), (10.9, 6.6, 5.9), M["ft_glut"], rot=(0, 0, 45), sym=True)

    def zier_schuhe(self, m):
        pass

    # ------------------------------------------------------------ Helm

    def helm(self, m):
        hr, ws, gl, sw = M["ft_haar"], M["ft_weiss"], M["ft_glut"], M["ft_schwarz"]
        f = helmstreifen(self.samen)
        # Haar: oben und hinten voll, vorn nur Pony, Gesicht bleibt frei
        haar = f.alles() & ~f.poly((41, 40), (41, 9), (50, 13), (55, 8), (60, 14), (65, 8), (70, 13), (79, 9), (79, 40))
        haar &= ~f.poly((-1, 41), (-1, 30), (8, 28), (24, 30), (34, 34), (40, 41))
        haar &= ~f.poly((161, 41), (161, 30), (152, 28), (136, 30), (126, 34), (120, 41))
        haar &= ~f.poly((81, 41), (86, 30), (100, 27), (112, 30), (119, 41))
        # gezackter Unterrand hinten
        for x in range(122, 160, 6):
            haar &= ~f.poly((x, 41), (x + 3, 33 + (x % 4)), (x + 6, 41))
        f.form(haar, hr, kante=1, verlauf=0.35, aussen=True, stil="fell", ton=0.04)
        r = zufall("ft_haar", self.samen)
        for x in range(1, 160, 4):
            l = f.linie([(x, 0), (x + r.uniform(-2, 2), r.uniform(8, 16))], 1.0) & haar
            f.mal(l, 0.72)
            f.mal(f.schieb(l, 1, 0) & haar & ~l, 1.1)
        # Augenbinde rundum auf Augenhoehe, hinten geknotet
        binde = f.rechteck(-1, 14, 161, 24)
        f.form(binde, ws, kante=1, relief=1.3, ton=0.02)
        for y in (16.5, 21.5):
            f.mal(f.linie([(-1, y), (161, y)], 0.8), 0.86)
        f.form(f.ellipse(140, 19, 4.2, 5.6), ws, kante=1, relief=1.5, ton=0.06)
        # Fluchzeichen auf der Binde ueber den Augen
        for s in (-1, 1):
            f.glut(f.linie([(60 + s * 9, 16.5), (60 + s * 6, 19), (60 + s * 10, 21.4)], 0.9), gl, 1, 0.35)
        f.glut(f.linie([(60, 15.5), (60, 22.5)], 0.9), gl, 1, 0.35)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), hr, kante=2, stil="fell")
        for k in range(8):
            w = math.radians(45 * k)
            o.mal(o.linie([(20, 20), (20 + 19 * math.cos(w), 20 + 19 * math.sin(w))], 1.0), 0.86)
        m.schale(f, o, M["futter"])

        # Strubbelige Straehnen: wenige, flach, nach oben und hinten gestrichen
        for (x, z, dx, dy, dz, w) in ((5.0, 4.0, -1.6, 1.8, 2.6, 24), (11.0, 4.0, 1.6, 1.8, 2.6, -24), (8.0, 4.6, 0.0, 2.4, 3.2, 0),
                                      (6.2, 9.6, -1.0, 1.2, 3.2, 14), (9.8, 9.6, 1.0, 1.2, 3.2, -14)):
            a = (x, 12.4, z)
            b = (x + dx, 12.4 + dy, z + dz)
            mi = (x + dx * 0.4, 12.4 + dy * 0.75, z + dz * 0.35)
            flachkette(m, [a, mi, b], [(2.6, 0.8), (1.4, 0.6)], hr, dreh=w)
        # Augenbinde als eigener Ring, ein Hauch vor dem Haar
        m.kasten((2.7, 7.0, 2.7), (13.3, 9.5, 2.95), ws, kante=1)
        m.kasten((2.7, 7.0, 2.95), (2.95, 9.5, 13.3), ws, kante=1, sym=True)
        # wehende Enden am Knoten
        band = Flaeche(10, 36, samen=self.samen + 3)
        q = band.poly((2, 0), (8, 0), (9, 27), (5, 35), (1, 28))
        band.form(q, ws, kante=1, aussen=True, verlauf=0.3)
        band.mal(band.linie([(6, 2), (6, 36)], 0.8) & q, 0.86)
        for s, wy in ((-1, 30), (1, 40)):
            m.blatt(band, (8 + s * 1.2, 4.5, 13.9), 2.5, 9.0, rot=(-wy, 0, s * 26), um=(8 + s * 0.6, 8.2, 13.6))
        # Fluchzeichen schweben ueber dem Kopf
        z = Flaeche(20, 20, samen=self.samen + 5)
        auge = z.ellipse(10, 10, 5.2, 8.6) & ~z.ellipse(10, 10, 3.8, 7.2)
        z.glut(auge | z.linie([(10, 5), (10, 15)], 1.6) | z.linie([(1, 10), (4.6, 10)], 1.2) | z.linie([(15.4, 10), (19, 10)], 1.2), gl, 1, 0.5)
        y = Flaeche(12, 12, samen=self.samen + 6)
        y.glut(y.linie([(2, 10), (6, 2), (10, 10)], 1.3) | y.linie([(6, 6), (6, 11)], 1.2), gl, 1, 0.5)
        m.blatt(z, (8.0, 16.4, 5.0), 3.0, 3.0, licht=15)
        for x, zz, w in ((3.4, 8.0, 60), (12.6, 8.0, -60)):
            m.blatt(y, (x, 15.2, zz), 1.8, 1.8, rot=(0, w, 0), um=(x, 15.2, zz), licht=15)


# ================================================================ Glutatem

class Glutatem(Satz):
    akzent = "#ff5c10"
    helm_gui = (10, 250, 0)

    def brust(self):
        K, A = self.K, self.A
        ka, sw, go, bi, gl = M["ga_karmin"], M["ga_schwarz"], M["ga_gold"], M["ga_binde"], M["ga_glut"]
        # Kampfkleidung: schwarzer Rock mit gekreuztem Kragen
        K.form(K.alles(), sw, kante=1, verlauf=0.15)
        K.form(K.linie([(25, 0), (32.5, 15)], 2.6), bi, kante=1, relief=1.2)
        K.form(K.linie([(39, 0), (31.6, 15.6)], 2.6), bi, kante=1, relief=1.3, ton=0.06)
        # Mantel darueber: Schultern, Seiten, Ruecken, vorn offen
        for s in (-1, 1):
            q = K.poly((32 + s * 7.5, 0), (32 + s * 17, 0), (32 + s * 17, 49), (32 + s * 9.5, 49), (32 + s * 9.5, 18))
            K.form(q, ka, kante=2, relief=1.0, verlauf=0.2)
            K.zier(K.linie([(32 + s * 7.8, 0), (32 + s * 9.6, 18), (32 + s * 9.6, 48)], 1.2), go)
        K.form(K.rechteck(48, -1, 97, 49) | K.rechteck(-1, -1, 16, 49), ka, kante=2, relief=1.0, verlauf=0.2)
        flammensaum(K, -1, 15.5, 34, 49, 2, "ga_ks1", M["ga_flamme"], go)
        flammensaum(K, 48.5, 97, 34, 49, 6, "ga_ks2", M["ga_flamme"], go)
        for s in (-1, 1):
            x0, x1 = sorted((32 + s * 9.5, 32 + s * 16.5))
            flammensaum(K, x0, x1, 36, 49, 2, "ga_kv%d" % s, M["ga_flamme"], go)
        # Sonnenzeichen auf dem Ruecken
        K.form(K.ring(80, 15, 6.5, 1.5), go, kante=1, relief=1.4)
        for i in range(8):
            w = math.radians(45 * i + 22.5)
            K.form(K.linie([(80 + 8 * math.cos(w), 15 + 8 * math.sin(w)), (80 + 10.4 * math.cos(w), 15 + 10.4 * math.sin(w))], 1.4), go, kante=1, relief=1.3)
        K.glut(K.ellipse(80, 15, 2.6), gl, 2, 0.5)
        # Guertelband in Schwarz und Gold
        K.form(K.rechteck(-1, 30, 97, 35), sw, kante=1, ton=0.08)
        K.zier(K.rechteck(-1, 32, 97, 33.2), go)
        K.form(K.poly((28, 29), (36, 29), (34, 36), (30, 36)), go, kante=1, relief=1.4)
        K.glut(K.ellipse(32, 32.5, 1.2), gl, 1, 0.4)
        self.Ko.form(self.Ko.alles(), ka, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.0, 6), go, kante=1)
        self.Ku.form(self.Ku.alles(), sw)
        # Arme: weiter Mantelaermel bis zum Ellbogen mit Flammensaum, darunter Binden, Handschuh ohne Finger
        aermel(A, sw)
        A.form(A.rechteck(-1, -1, 65, 26), ka, kante=2, offen="o", verlauf=0.2)
        flammensaum(A, -1, 65, 13, 26, 5, "ga_ar", M["ga_flamme"], go)
        A.zier(A.rechteck(-1, 25, 65, 26.6), go)
        A.wicklung(A.rechteck(-1, 27, 65, 41), bi, hoehe=4, neigung=0.3)
        A.form(A.rechteck(-1, 41, 65, 49), sw, kante=1, offen="u", stil="leder")
        A.zier(A.rechteck(-1, 41, 65, 42.2), go)
        arm_oben(self.Ao, ka, go)
        self.Au.form(self.Au.alles(), sw)

    def beine(self):
        H, L = self.H, self.L
        ka, sw, go, bi, gl = M["ga_karmin"], M["ga_schwarz"], M["ga_gold"], M["ga_binde"], M["ga_glut"]
        H.form(H.alles(), sw, kante=1)
        platte_rundum(H, sw, 26, 31, offen="u", kante=1, ton=0.08)
        H.zier(H.rechteck(-1, 28, 97, 29.2), go)
        # Mantelschoesse hinten und an den Seiten
        q = H.rechteck(48.5, 31, 97, 49) | H.rechteck(-1, 31, 15.5, 49)
        H.form(q, ka, kante=2, relief=1.0)
        flammensaum(H, 48.5, 97, 36, 49, 6, "ga_h1", M["ga_flamme"], go)
        flammensaum(H, -1, 15.5, 36, 49, 3, "ga_h2", M["ga_flamme"], go)
        # weite dunkle Hose mit Falten, Schienbeinbinden
        L.form(L.alles(), sw, kante=1, verlauf=0.15)
        for x in (AV - 5, AV + 3, AA, AH - 3, AH + 5):
            L.mal(L.linie([(x, 2), (x + 1, 28)], 0.9), 0.7)
        L.wicklung(L.rechteck(-1, 29, 65, 45), bi, hoehe=4, neigung=-0.3)
        L.zier(L.rechteck(-1, 28, 65, 29.4), go)

    def schuhe(self):
        S, Su = self.S, self.Su
        sw, go, bi, ho, ka = M["ga_schwarz"], M["ga_gold"], M["ga_binde"], M["ga_holz"], M["ga_karmin"]
        # Fusssocken in hellem Stoff, Sohle aus Holz, rote Riemen
        S.form(S.rechteck(-1, 34, 65, 49), bi, kante=1, offen="u", verlauf=0.2)
        S.wicklung(S.rechteck(-1, 30, 65, 35), bi, hoehe=3, neigung=0.25)
        S.form(S.rechteck(-1, 45, 65, 49), ho, kante=1, offen="u", relief=1.2)
        S.form(S.linie([(AV - 8, 45), (AV, 39.5), (AV + 8, 45)], 1.8), ka, kante=1, relief=1.4)
        S.form(S.linie([(AA - 6, 45), (AA, 42), (AA + 6, 45)], 1.6), ka, kante=1, relief=1.3)
        S.form(S.linie([(AI - 6, 45), (AI, 42), (AI + 6, 45)], 1.6), ka, kante=1, relief=1.3)
        S.juwel(AV, 39.8, 0.9, go)
        sohle_flaeche(Su, ho)

    # ------------------------------------------------------------ Mantelschoesse

    def fluegel_bild(self):
        """Weiter Mantel: Karmin, Goldkante, unten Flammen von Rot nach Gold, innen schwarz."""
        ka, sw, go, fl = M["ga_karmin"], M["ga_schwarz"], M["ga_gold"], M["ga_flamme"]

        def bahn(innen):
            f = Flaeche(40, 80, samen=self.samen + (21 if innen else 20))
            q = f.rechteck(-1, -1, 41, 76)
            f.form(q, sw if innen else ka, kante=1, verlauf=0.3, aussen=True, ton=-0.05 if innen else 0.0)
            for i, x in enumerate((7, 15, 23, 31)):
                l = f.linie([(x, 8), (x + (1 if i % 2 else -1), 62)], 1.0) & q
                f.mal(l, 0.66)
                f.mal(f.schieb(l, 1, 0) & q & ~l, 1.2)
            z = flammensaum(f, -1, 41, 44, 80, 5, "ga_fl%d" % innen, fl, go)
            f.loch(f.rechteck(-1, 76, 41, 81) & ~z)
            f.zier(f.rechteck(-1, 0, 1.6, 50), go)
            if not innen:
                # halbe Sonne an der Rueckennaht
                f.form(f.ring(41, 18, 6.5, 1.5), go, kante=1, relief=1.4)
                for w in (100, 140, 180, 220, 260):
                    r = math.radians(w)
                    f.form(f.linie([(41 + 8 * math.cos(r), 18 + 8 * math.sin(r)), (41 + 10.4 * math.cos(r), 18 + 10.4 * math.sin(r))], 1.4), go, kante=1)
                f.glut(f.ellipse(41, 18, 2.6), M["ga_glut"], 2, 0.5)
            f.form(f.rechteck(-1, 0, 41, 4), ka, kante=1, relief=1.4, ton=0.1)
            f.zier(f.rechteck(-1, 3, 41, 4.4), go)
            return f

        return elytra(bahn(False), bahn(True).dreh(kx=True))

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        ka, go, gl = M["ga_karmin"], M["ga_gold"], M["ga_glut"]
        m.kasten((11.4, 9.0, 4.8), (16.4, 14.0, 11.2), ka, rot=(0, 0, -18), um=(12.2, 14, 8), sym=True, kante=2)
        m.kasten((14.2, 8.6, 4.7), (16.8, 9.6, 11.3), M["ga_flamme"], rot=(0, 0, -18), um=(12.2, 14, 8), sym=True)
        m.kasten((7.4, 9.3, 10.6), (8.6, 10.5, 11.0), gl, rot=(0, 0, 45), um=(8, 9.9, 10.8))

    def zier_beine(self, m):
        m.kasten((10.1, 5.6, 5.5), (10.9, 6.6, 5.9), M["ga_glut"], rot=(0, 0, 45), sym=True)

    def zier_schuhe(self, m):
        pass

    # ------------------------------------------------------------ Helm

    def maske(self):
        """Halbe Daemonenmaske: weiss lackiert, rote Zeichnung, ein Horn, goldene Zaehne."""
        ma, ka, go, gl = M["ga_maske"], M["ga_karmin"], M["ga_gold"], M["ga_glut"]
        f = Flaeche(36, 40, samen=self.samen + 9)
        q = f.poly((4, 6), (14, 1), (24, 1), (32, 6), (34, 18), (31, 30), (24, 38), (12, 38), (5, 30), (2, 18))
        f.form(q, ma, kante=2, relief=1.2, aussen=True, rund=1.0)
        # zornige Brauen und Augen, rote Wangenzeichen
        for s in (-1, 1):
            f.form(f.poly((18 + s * 2, 13), (18 + s * 13, 8), (18 + s * 13, 11), (18 + s * 4, 16)), ka, kante=1, relief=1.4)
            f.form(f.poly((18 + s * 4, 17), (18 + s * 11, 15), (18 + s * 10, 19), (18 + s * 5, 20)), M["dunkel"], kante=1, schatten=False)
            f.glut(f.ellipse(18 + s * 7.6, 17.6, 1.1), gl, 1, 0.5)
            f.form(f.linie([(18 + s * 9, 23), (18 + s * 12, 28)], 1.3), ka, kante=1, umriss=False)
        f.form(f.poly((10, 28), (26, 28), (24, 34), (12, 34)), M["dunkel"], kante=1, schatten=False)
        for x in range(11, 26, 3):
            f.form(f.poly((x, 28), (x + 2, 28), (x + 1, 31)), go, kante=1, umriss=False, schatten=False)
        f.form(f.poly((14, 1), (17, -1), (18, 5)), ka, kante=1)
        return f

    def helm(self, m):
        ka, go, gl, fl, sw = M["ga_karmin"], M["ga_gold"], M["ga_glut"], M["ga_flamme"], M["ga_schwarz"]
        # Haarband rund um den Kopf ueber der Stirn
        m.kasten((3.7, 10.0, 3.7), (12.3, 11.2, 3.95), ka, kante=1)
        m.kasten((3.7, 10.0, 12.05), (12.3, 11.2, 12.3), ka, kante=1)
        m.kasten((3.7, 10.0, 3.95), (3.95, 11.2, 12.05), ka, kante=1, sym=True)
        m.kasten((7.2, 10.1, 3.55), (8.8, 11.1, 3.7), go)
        m.kasten((7.5, 10.3, 3.45), (8.5, 10.9, 3.55), gl)
        # Knoten hinten, die Enden lodern als Glutflammen
        m.kasten((7.0, 9.8, 12.3), (9.0, 11.4, 12.9), ka, rot=(0, 0, 45), um=(8, 10.6, 12.6))
        band = Flaeche(12, 40, samen=self.samen + 4)
        q = band.poly((2, 0), (10, 0), (11, 20), (9, 29), (11, 36), (6, 40), (3, 32), (1, 22))
        band.form(q, ka, kante=1, aussen=True, verlauf=0.2)
        flammensaum(band, -1, 13, 16, 41, 2, "ga_band", fl, go)
        band.loch(~q)
        for s, (wx, wz) in ((-1, (22, -14)), (1, (34, 16))):
            m.blatt(band, (8 + s * 1.2, 5.8, 13.6), 3.0, 10.0, rot=(-wx, 0, wz), um=(8 + s * 0.6, 10.6, 13.0), licht=8)
        # Maske seitlich am Kopf, leicht schraeg nach hinten
        mk = self.maske()
        m.blatt(mk, (13.4, 9.0, 9.4), 9.0, 10.0, rot=(0, 90 - 18, -8), um=(13.4, 9.0, 9.4), achse="z")
        m.kasten((12.3, 9.8, 8.0), (13.2, 10.6, 9.4), sw)
        # Ohrringe: goldene Scheibe mit Glutstein
        for s in (-1, 1):
            x = 8 + s * 4.25
            m.kasten((x - 0.15, 4.2, 8.0), (x + 0.15, 5.2, 8.3), go)
            m.kasten((x - 0.2, 2.6, 7.5), (x + 0.2, 4.2, 8.8), go, rot=(45, 0, 0), um=(x, 3.4, 8.15))
            m.kasten((x - 0.25, 3.0, 7.9), (x + 0.25, 3.8, 8.4), gl, rot=(45, 0, 0), um=(x, 3.4, 8.15))


SAETZE = {"bannteufel": Bannteufel, "schattenkaiser": Schattenkaiser, "fluchtraeger": Fluchtraeger, "glutatem": Glutatem}
