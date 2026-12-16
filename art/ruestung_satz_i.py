# -*- coding: utf-8 -*-
"""Drei Saetze fuer die Spitze: Schattenschwur (Leere), Hoellenfuerst (Daemonenschloss) und Kaiserbezwinger.

Schattenschwur und Hoellenfuerst sind ein Paar auf gleicher Stufe: beide schwarz, beide fuer Jaeger,
die Gefallene rufen, aber kalt gegen heiss. Schattenschwur ist schlank und glatt, schwarzviolette Platten
mit leuchtenden Naehten und Runen, ein zerrissener Rauchmantel ueber die Elytra-Ebene, am Helm lange,
nach hinten gestrichene Hoerner und ziehender Rauch. Hoellenfuerst ist schwer und kantig, Obsidian mit
glimmenden Rissen, ein brennender Kern hinter Rippen aus Bronze, Stachelschultern, Krallen, Hufe,
gewaltige Hoerner an der Krone und kleine Daemonenschwingen.

Kaiserbezwinger ist die Beute fuer den Sieg ueber den weissen Drachenkaiser: Perlweiss und Silber,
blasses Gold, Drachenschuppen, ein blassblaues Drachenherz auf der Brust, eine Krone mit Drachenhoernern
und ein weisser Kaisermantel.
"""
import math

import numpy as np
from PIL import Image

from ruestung_basis import *

# ---------------------------------------------------------------- Werkstoffe

# Schattenschwur
mat("ss_platte", "chitin", "#050309", "#0d0816", "#1a1128", "#2e1f45", "#5a4280")
mat("ss_violett", "blank", "#160828", "#33125e", "#5f2aa6", "#9562dc", "#d6bcff")
mat("ss_tuch", "samt", "#030206", "#08060e", "#110c1c", "#1d1530", "#33264f")
mat("ss_leder", "leder", "#050307", "#0e0a12", "#1a1420", "#2a2232", "#43384f")
mat("ss_glut", "glatt", "#280a62", "#6420dc", "#a45cff", "#dcb2ff", "#fbf3ff", glut=True)
mat("ss_rauch", "glatt", "#06040b", "#110b1d", "#21173a", "#3a2c5c", "#62508a", glut=True)
# Hoellenfuerst
mat("hf_obsidian", "obsidian", "#040203", "#0c0507", "#1a0b0e", "#2e1519", "#55272b")
mat("hf_horn", "knochen", "#0e0807", "#221512", "#3e2a22", "#6a4c3c", "#a88466")
mat("hf_bronze", "metall", "#1a0604", "#42140a", "#762a12", "#ac4c22", "#e28e52")
mat("hf_haut", "leder", "#080203", "#160507", "#2a0a0d", "#431217", "#6c2228")
mat("hf_lava", "glatt", "#2a0000", "#760600", "#d41a0a", "#ff4e1e", "#ffb878", glut=True)
mat("hf_kern", "glatt", "#4a0800", "#b02000", "#ff5a10", "#ffb040", "#fff4c8", glut=True)
# Kaiserbezwinger
mat("kb_weiss", "blank", "#55566a", "#9597ac", "#cfd1e0", "#eff0f7", "#ffffff")
mat("kb_perl", "blank", "#5e5a7e", "#9d98c0", "#d4d2ec", "#f2efff", "#ffffff")
mat("kb_silber", "blank", "#3a4252", "#6e7a90", "#a9b6c8", "#dde6f0", "#ffffff")
mat("kb_gold", "blank", "#4a3818", "#927640", "#d2b97c", "#f3e3b2", "#fffcec")
mat("kb_schuppe", "blank", "#3e4a62", "#7888a4", "#b8c6da", "#e4ecf6", "#ffffff")
mat("kb_bein", "knochen", "#5a5446", "#968e7a", "#cdc6b2", "#ece7da", "#fffdf6")
mat("kb_futter", "samt", "#070c22", "#0f1c44", "#1d3170", "#344f9c", "#6a8ad0")
mat("kb_mantel", "samt", "#606276", "#9c9eb4", "#d2d4e2", "#eeeff6", "#ffffff")
mat("kb_kern", "glatt", "#164a84", "#3a8ad2", "#86cdf6", "#d4f2ff", "#ffffff", glut=True)

F = 4  # Elytra-Ebene in vierfacher Aufloesung


def elytra(hinten, vorn=None):
    """Elytra-Ebene (64x32, vierfach) aus der Rueckseite einer Schwinge (40x80, aussen links, Rueckgrat rechts).

    Die Vorderseite ist ohne eigenes Bild die gespiegelte Rueckseite, Seiten und Deckel nehmen die Randspalten."""
    hi = Image.fromarray(hinten.u8() if isinstance(hinten, Flaeche) else hinten, "RGBA")
    vo = hi.transpose(Image.FLIP_LEFT_RIGHT) if vorn is None else Image.fromarray(vorn.u8() if isinstance(vorn, Flaeche) else vorn, "RGBA")
    bild = Image.new("RGBA", (64 * F, 32 * F), (0, 0, 0, 0))
    bild.paste(vo, (24 * F, 2 * F), vo)
    bild.paste(hi, (36 * F, 2 * F), hi)
    a = np.array(bild)
    v = np.array(vo)
    def seite(spalte):
        s = np.repeat(spalte, 2 * F, 1).astype(float)
        s[..., :3] *= 0.72
        return s.astype(np.uint8)
    a[2 * F:22 * F, 22 * F:24 * F] = seite(v[:, 9:10])
    a[2 * F:22 * F, 34 * F:36 * F] = seite(v[:, -10:-9])
    a[0:2 * F, 24 * F:34 * F] = np.repeat(v[:1], 2 * F, 0)
    return a


def flachkette(m, punkte, breiten, mat, spitze=None, **k):
    """Wie Modell.kette, aber mit flachem Querschnitt (Breite, Tiefe) je Glied."""
    n = len(punkte) - 1
    for i in range(n):
        b0, b1 = breiten[i]
        m.strecke(punkte[i], punkte[i + 1], b0, spitze if (spitze is not None and i == n - 1) else mat, b1=b1, **k)


def schuppen_gravur(f, m, sx=8, sy=6, tiefe=0.78, licht=0.28):
    """Grosse Drachenschuppen als feine Gravur: Bogenreihen, jede zweite Reihe versetzt."""
    for r in range(-1, int(f.h / sy) + 2):
        off = (sx / 2) if r % 2 else 0.0
        x = -sx + off
        while x < f.w + sx:
            f.gravur(f.bogen(x, r * sy, sx / 2, 10, 170, 0.8, ry=sy * 0.85) & m, tiefe, licht)
            x += sx


def ausfransen(f, m, y0, samen, tief=1.0):
    """Unterer Teil einer Maske loest sich in Fetzen und Rauch auf: Loecher nach Rauschen, nach unten mehr."""
    from ruestung_mal import rauschen
    z = rauschen(f.w, f.h, 6, 9, ("fransen", samen))
    t = np.clip((f.Y - y0) / max(1, f.h - y0), 0, 1)
    weg = m & (f.Y > y0) & (z < (t * 1.6 - 0.75) * tief)
    rest = m & ~weg
    f.loch(weg | ~f.dick(rest, 1))
    return rest


def zacken_saum(f, x0, x1, y0, y1, n, samen, tief=6.0):
    """Polygon: Bahn von y0 bis y1 mit gezacktem, ungleich langem Unterrand."""
    r = zufall("saum", samen)
    pts = [(x0, y0), (x1, y0)]
    for i in range(n + 1):
        x = x1 - (x1 - x0) * i / n
        y = y1 - (r.uniform(0.0, 1.0) * tief if i % 2 else r.uniform(0.55, 1.0) * tief * 0.25)
        pts.append((x, y))
    return f.poly(pts)


# ================================================================ Schattenschwur

class Schattenschwur(Satz):
    akzent = "#a45cff"
    helm_gui = (14, 210, 0)

    def brust(self):
        K, A = self.K, self.A
        sw, vi, tu, le, gl = M["ss_platte"], M["ss_violett"], M["ss_tuch"], M["ss_leder"], M["ss_glut"]
        K.form(K.alles(), tu, kante=1)
        platte_rundum(K, sw, 0, 25, ton=-0.04)
        kuerass(K, sw, vi, y0=1, y1=23, b=15, ausschnitt=6)
        # Leuchtende Naehte: ein V vom Kragen zum Brustbein, darunter zwei Bogen
        for s in (-1, 1):
            K.glut(K.linie([(32 + s * 13, 3.5), (32 + s * 6, 11), (32 + s * 2.2, 17)], 0.9), gl, 2, 0.42)
            K.glut(K.linie([(32 + s * 14.5, 19), (32 + s * 8, 24.5)], 0.9), gl, 2, 0.38)
        # Siegel des Schwurs: ein schwarzer Splitter, in dem Licht steht
        K.form(K.poly((32, 6), (36, 14), (32, 24), (28, 14)), vi, kante=1, relief=1.5)
        K.form(K.poly((32, 8), (34.6, 14), (32, 21.5), (29.4, 14)), sw, kante=1, schatten=False)
        K.glut(K.poly((32, 10), (33.4, 14), (32, 19), (30.6, 14)), gl, 3, 0.6)
        # Bauch: schmale Schienen, dazwischen Licht
        bauchschienen(K, sw, None, y0=25, n=3, hoehe=5, b=12, tief=2)
        for y in (28.6, 33.1):
            K.glut(K.bogen(32, y - 9, 11.5, 50, 130, 0.7, ry=10.5) & (K.Y > y - 2), gl, 1, 0.3)
        guertel(K, le, vi, 38, 42)
        K.juwel(32, 40, 1.4, gl, raute=True)
        # Mantelschoss mit Schlitz vorn, Runen im Saum
        K.form(K.rechteck(-1, 42, 97, 49), tu, kante=1, offen="u", ton=0.04)
        K.form(K.poly((30.5, 42), (33.5, 42), (32.6, 49), (31.4, 49)), M["dunkel"], kante=1, umriss=False, schatten=False)
        for i, x in enumerate(range(3, 96, 9)):
            if abs(x - 32) > 5:
                K.rune(x, 43.5, i, gl, klein=True, hof=1, kraft=0.35)
        # Seiten: Riemen, Ruecken: Grat mit Lichtnaht (unter dem Mantel)
        for x0 in (0, 48):
            K.form(K.rechteck(x0 + 6, 0, x0 + 10, 25), le, kante=1)
            K.niete(x0 + 7, 12, vi)
        K.form(K.poly((68, 1), (92, 1), (90, 24), (80, 27), (70, 24)), sw, kante=2, relief=1.2)
        wirbel(K, sw, y0=3, n=4, schritt=5.5, b=2.6, dorn=1.6)
        K.glut(K.linie([(80, 3), (80, 25)], 0.7), gl, 1, 0.35)
        self.Ko.form(self.Ko.alles(), sw, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.0, 6), vi, kante=1)
        self.Ku.form(self.Ku.alles(), tu)
        # Arme: spitze Schulter in drei Lagen, Armschiene mit Runen, dunkler Handschuh
        aermel(A, tu, ton=-0.02)
        schulter(A, sw, vi, lagen=3, hoehe=8, b=24, tief=6, spitz=True, ton=0.02)
        A.glut(A.poly((AA, 3), (AA + 2.4, 8), (AA, 13), (AA - 2.4, 8)), gl, 2, 0.5)
        for x in (AA - 9, AA + 9):
            A.glut(A.linie([(x, 5), (x + (2 if x > AA else -2), 11)], 0.8), gl, 1, 0.35)
        stulpe(A, sw, vi, y0=28, y1=44, tief=-6, handschuh=le)
        for i, x in enumerate((AA - 3, AV - 3, AH - 3)):
            A.rune(x, 33, i + 2, gl, klein=True, hof=1, kraft=0.4)
        A.glut(A.linie([(AA - 9, 41.5), (AA + 9, 41.5)], 0.7), gl, 1, 0.3)
        arm_oben(self.Ao, sw, vi)
        self.Ao.glut(self.Ao.poly((8, 4), (10.4, 8), (8, 12), (5.6, 8)), gl, 2, 0.5)
        self.Au.form(self.Au.alles(), le)

    def beine(self):
        H, L = self.H, self.L
        sw, vi, tu, le, gl = M["ss_platte"], M["ss_violett"], M["ss_tuch"], M["ss_leder"], M["ss_glut"]
        H.form(H.alles(), tu, kante=1)
        platte_rundum(H, le, 26, 31, offen="u", kante=1)
        H.juwel(KV, 28.5, 1.5, gl, raute=True)
        # Schoesse: vorn zwei Plattenlaschen, hinten der zerrissene Rock
        for s in (-1, 1):
            H.form(H.poly((KV + s * 1.5, 31), (KV + s * 13, 31), (KV + s * 12, 44), (KV + s * 4, 47)), sw, kante=2, relief=1.3)
            H.glut(H.linie([(KV + s * 3.5, 33), (KV + s * 11, 33)], 0.7), gl, 1, 0.3)
        q = zacken_saum(H, KH - 16, KH + 16, 31, 49, 8, "hrock", 9)
        H.form(q, tu, kante=1, ton=0.04)
        # Beine: enge Hose, Schenkelplatte, hinten Mantelschoesse bis unters Knie
        L.form(L.alles(), tu, kante=1)
        schenkel(L, sw, vi, 1, 18, lagen=2)
        L.glut(L.linie([(AV - 9, 9), (AV, 13), (AV + 9, 9)], 0.7), gl, 1, 0.3)
        q = zacken_saum(L, AI + 2, 66, 0, 34, 6, "lschoss", 10)
        L.form(q | zacken_saum(L, -2, AA - 2, 0, 34, 2, "lschoss2", 10), tu, kante=1, ton=0.06)
        L.zier(L.rechteck(AI + 2, 0, AI + 3.5, 26), vi)
        knie(L, sw, vi, 23, 5, "spitz")
        L.glut(L.poly((AV, 20.5), (AV + 1.6, 23), (AV, 26), (AV - 1.6, 23)), gl, 2, 0.5)
        schienbein(L, sw, vi, 32)
        L.glut(L.linie([(AV, 33), (AV, 45)], 0.8), gl, 1, 0.35)

    def schuhe(self):
        S = self.S
        sw, vi, le, gl, ra = M["ss_platte"], M["ss_violett"], M["ss_leder"], M["ss_glut"], M["ss_rauch"]
        stiefel(S, sw, le, vi, y0=27, stulpe=vi, stulpe_h=2, kappe=sw, spitz=6)
        S.glut(S.linie([(AV - 6, 34), (AV, 38), (AV + 6, 34)], 0.8), gl, 2, 0.4)
        S.juwel(AV, 31.5, 1.3, gl, raute=True)
        # Rauch kriecht um die Knoechel
        for x0, sp in ((AA, 1), (AI, -1), (AH, 1)):
            for k in range(2):
                S.misch(S.bogen(x0 + sp * (k * 3 - 2), 41 - k * 3, 4 - k, 200, 340, 1.0) & (S.a > 0), ra.ton(6), 0.75)
        sohle_flaeche(self.Su, le)
        self.Su.glut(self.Su.poly((8, 3), (10, 8), (8, 13), (6, 8)), gl, 1)

    # ------------------------------------------------------------ Rauchmantel

    def fluegel_bild(self):
        """Zerrissener Mantel aus Schatten: oben Platte mit Spange, unten loest er sich in Rauch auf."""
        sw, vi, tu, gl, ra = M["ss_platte"], M["ss_violett"], M["ss_tuch"], M["ss_glut"], M["ss_rauch"]
        f = Flaeche(40, 80, samen=self.samen + 40)
        q = zacken_saum(f, -1, 41, 0, 80, 9, "mantel", 24)
        f.form(q, tu, kante=1, verlauf=0.3, ton=0.04, aussen=True)
        for i, x in enumerate((7, 15, 23, 31)):
            l = f.linie([(x, 8), (x + (1.5 if i % 2 else -1.5), 78)], 1.0) & q
            f.mal(l, 0.62)
            f.mal(f.schieb(l, 1, 0) & q & ~l, 1.22)
        # Kante aussen mit violettem Saum und Runen
        f.zier(f.rechteck(0, 0, 2, 66) & q, vi)
        for i, y in enumerate((14, 26, 38, 50)):
            f.rune(3, y, i, gl, klein=True, hof=1, kraft=0.4)
        # Rauch: unten loechrig, Reste violettgrau
        rest = ausfransen(f, q, 46, "mantel", 1.0)
        from ruestung_mal import rauschen
        z = rauschen(40, 80, 3, 6, ("mrauch", self.samen))
        f.misch(rest & (f.Y > 50) & (z > 0.1), ra.ton(5), 0.55)
        f.misch(rest & (f.Y > 62) & (z > -0.2), ra.ton(6), 0.5)
        f.glut(rest & ~f.schieb(rest, 0, -1) & (f.Y > 40) & (z > 0.35), gl, 1, 0.25)
        # Kragenplatte mit Spange
        f.form(f.rechteck(-1, 0, 41, 6), sw, kante=1, relief=1.3)
        f.zier(f.rechteck(-1, 5, 41, 7), vi)
        f.juwel(36, 3, 1.6, gl, fassung=vi)
        return elytra(f)

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        sw, vi, gl = M["ss_platte"], M["ss_violett"], M["ss_glut"]
        for k in range(3):
            m.kasten((11.6 + 0.3 * k, 12.6 - 1.3 * k, 4.8 - 0.2 * k), (16.4 - 0.2 * k, 13.4 - 1.3 * k, 11.2 + 0.2 * k),
                     sw if k != 1 else vi, rot=(0, 0, -22 - 4 * k), um=(12.2, 14, 8), sym=True, kante=2)
        m.kette([(15.2, 13.2, 8.0), (16.4, 15.4, 8.6), (17.0, 17.2, 9.8)], [0.9, 0.6], sw, spitze=gl, sym=True)
        m.kasten((7.4, 7.2, 4.6), (8.6, 10.4, 5.0), gl, rot=(0, 0, 45), um=(8, 8.8, 4.8))

    def zier_beine(self, m):
        gl = M["ss_glut"]
        m.kasten((10.0, 5.6, 5.5), (11.0, 7.2, 5.9), gl, rot=(0, 0, 45), sym=True)

    def zier_schuhe(self, m):
        sw, ra = M["ss_platte"], M["ss_rauch"]
        m.strecke((13.0, 1.0, 9.0), (14.4, 4.6, 11.6), 1.0, ra, sym=True)
        m.strecke((12.4, 2.4, 5.0), (13.6, 5.4, 3.8), 0.8, ra, sym=True)
        m.kette([(11.0, 4.6, 11.0), (11.4, 6.8, 12.6)], [0.9], sw, sym=True)

    # ------------------------------------------------------------ Helm

    def helm(self, m):
        sw, vi, tu, gl, ra = M["ss_platte"], M["ss_violett"], M["ss_tuch"], M["ss_glut"], M["ss_rauch"]
        f = helmstreifen(self.samen)
        helm_grund(f, sw)
        # Schlaefen: zurueckgestrichene Wangenplatten mit Lichtnaht
        for x, sp in ((20, 1), (100, -1)):
            for k in range(3):
                q = f.poly((x + sp * 18, 14 + k * 7), (x - sp * 16, 10 + k * 8), (x - sp * 18, 15 + k * 8), (x + sp * 18, 20 + k * 7))
                f.form(q, sw, kante=1, relief=1.4, ton=0.06 - 0.03 * k)
            f.glut(f.linie([(x + sp * 17, 17), (x - sp * 12, 12.5)], 0.8), gl, 1, 0.35)
        # Nacken: gestaffelte Schuppen
        for k in range(4):
            q = bogenband(f, 140, 20, 18 + k * 5, 22 + k * 5, 2)
            f.form(q, sw, kante=1, ton=0.04 - 0.03 * k)
        f.glut(f.linie([(140, 2), (140, 18)], 0.8), gl, 1, 0.35)
        # Gesicht: tiefer V-Kamm ueber dem Visier, schmale schraege Augen, Kiefer mit Schlitzen
        f.form(f.poly((40, 0), (80, 0), (80, 41), (40, 41)), sw, kante=2, offen="u", ton=0.0)
        f.form(f.poly((42, 13), (78, 13), (76, 27), (60, 33), (44, 27)), M["dunkel"], kante=1, relief=-0.6, schatten=False)
        f.form(f.poly((40, 7), (80, 7), (80, 12), (60, 21), (40, 12)), sw, kante=2, relief=1.6, ton=0.1, rund=1.0)
        f.zier(f.linie([(41, 12.2), (60, 20.6), (79, 12.2)], 1.0), vi)
        for s in (-1, 1):
            f.glut(f.poly((60 + s * 3.2, 22.6), (60 + s * 14, 17.2), (60 + s * 13.2, 19.8), (60 + s * 4.4, 24.6)), gl, 2, 0.8)
        f.form(f.poly((46, 27.5), (74, 27.5), (70, 38), (60, 41), (50, 38)), sw, kante=2, relief=1.4, ton=0.05)
        for x in (53.5, 56.5, 63.5, 66.5):
            f.gravur(f.linie([(x, 30), (x, 37)], 0.9))
        f.glut(f.linie([(60, 29), (60, 40)], 0.8), gl, 1, 0.4)
        f.glut(f.linie([(60, 1), (60, 7)], 0.8), gl, 1, 0.4)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), sw, kante=3, rund=1.2)
        o.form(o.rechteck(18, 0, 22, 40), sw, kante=1, relief=1.5, ton=0.12, offen="ou")
        o.glut(o.linie([(20, 2), (20, 38)], 0.8), gl, 1, 0.35)
        m.schale(f, o, M["futter"])

        # Augen aus Licht, dahinter ziehende Lichtspuren an den Schlaefen
        m.kasten((9.0, 7.6, 2.85), (11.8, 8.2, 3.1), gl, rot=(0, 0, 16), sym=True)
        m.strecke((12.9, 8.6, 3.6), (13.2, 9.6, 8.2), 0.3, gl, sym=True)
        # Kinnspitze und Stirnklinge
        m.kasten((7.2, 1.6, 2.4), (8.8, 3.6, 3.4), sw, rot=(-28, 0, 0), um=(8, 3.6, 3.4), kante=2)
        flachkette(m, [(8, 12.4, 3.2), (8, 14.2, 3.6), (8, 15.6, 4.8)], [(0.7, 1.4), (0.5, 1.0)], sw, spitze=vi)
        # Hoerner: lang und nach hinten gestrichen, mit Licht in der Spitze
        m.kette([(3.6, 11.8, 6.2), (2.5, 13.6, 7.6), (1.8, 15.4, 9.8), (1.9, 16.6, 12.4), (2.6, 17.2, 14.8)],
                [1.5, 1.25, 0.95, 0.7], sw, spitze=gl, sym=True)
        m.kette([(3.2, 9.6, 8.2), (1.9, 10.6, 10.2), (1.3, 11.2, 12.8)], [1.0, 0.7], sw, spitze=vi, sym=True)
        # Wangenflossen
        m.kasten((2.5, 4.6, 5.0), (3.0, 9.0, 11.4), sw, rot=(18, 0, 0), um=(2.8, 6.8, 8), sym=True, kante=2)
        # Rauch steigt aus dem Nacken auf: Ballen, die nach oben kleiner werden und nach hinten treiben
        for k, (x, z, sp) in enumerate(((6.2, 11.0, -1), (9.8, 11.6, 1), (8.0, 12.8, 0))):
            for i in range(4):
                g = 1.5 - 0.3 * i
                cx = x + sp * (0.5 * i + 0.25 * i * i)
                cy, cz = 13.0 + 1.25 * i + 0.3 * k, z + 0.9 * i
                m.kasten((cx - g / 2, cy - g / 2, cz - g / 2), (cx + g / 2, cy + g / 2, cz + g / 2), ra, rot=(20 * i + 10 * k, 30 + 25 * i, 15 * k))


# ================================================================ Hoellenfuerst

class Hoellenfuerst(Satz):
    akzent = "#ff3a1a"
    helm_gui = (14, 205, 0)

    @staticmethod
    def risse(f, m, la, samen, groesse=9, breite=0.75, kraft=0.35):
        """Glimmende Risse in einer Maske: nur ein Teil der Zellgrenzen glueht, der Rest ist dunkle Fuge."""
        from ruestung_mal import rauschen
        r = f.risse(m, samen, groesse * 1.6, breite * 0.8)
        z = rauschen(f.w, f.h, 5, 5, ("glimm", samen), f.wrap)
        f.mal(r & (z <= 0.15), 0.55)
        f.glut(r & (z > 0.15), la, 1, kraft)

    @staticmethod
    def zacke(f, pts, m):
        f.form(f.poly(*pts), m, kante=1, relief=1.5)

    def brust(self):
        K, A = self.K, self.A
        ob, br, hk, la, ke, hh = M["hf_obsidian"], M["hf_bronze"], M["hf_horn"], M["hf_lava"], M["hf_kern"], M["hf_haut"]
        K.form(K.alles(), hh, kante=1)
        platte_rundum(K, ob, 0, 40, ton=0.0)
        self.risse(K, K.rechteck(0, 0, 96, 40) & ~K.rechteck(14, 2, 50, 30), la, "kr", 11)
        # Brust: brennender Kern hinter Rippen aus Bronze
        K.form(K.ellipse(32, 14, 7.5, 7), M["dunkel"], kante=1, umriss=False, schatten=False)
        K.glut(K.ellipse(32, 14, 5.2, 4.8), ke, 3, 0.65)
        for w in range(0, 360, 45):
            r = math.radians(w)
            K.glut(K.linie([(32 + 5 * math.cos(r), 14 + 4.6 * math.sin(r)), (32 + 9.5 * math.cos(r), 14 + 8.6 * math.sin(r))], 0.8), la, 1, 0.4)
        for s in (-1, 1):
            for k in range(4):
                y = 5 + k * 5.2
                K.form(K.linie([(32 + s * 2.5, y + 2), (32 + s * 8, y - 0.5), (32 + s * 13, y + 1.2), (32 + s * 15.5, y + 4)], 1.9), br, kante=1, relief=1.5)
            K.form(K.poly((32 + s * 13, 0), (32 + s * 16, 0), (32 + s * 16, 10), (32 + s * 13.5, 6)), br, kante=1, relief=1.4)
        K.form(K.rechteck(31, 2, 33, 27), br, kante=1, relief=1.5)
        K.juwel(32, 14, 2.6, ke)
        # Bauch: Obsidianschienen, Kettenguertel mit gehoernter Schnalle
        bauchschienen(K, ob, br, y0=28, n=3, hoehe=4.5, b=13, tief=2)
        K.form(K.rechteck(-1, 40, 97, 44), M["schwarzeisen"], kante=1)
        K.kette(K.rechteck(-1, 40.5, 97, 43.5), M["schwarzeisen"], ton=0.05)
        K.form(K.poly((27, 38), (37, 38), (36, 45), (32, 47), (28, 45)), br, kante=2, relief=1.5)
        for s in (-1, 1):
            K.form(K.poly((32 + s * 4, 39), (32 + s * 8.5, 35), (32 + s * 6, 40)), hk, kante=1, relief=1.4)
        K.juwel(32, 42, 1.8, la, raute=True)
        K.form(K.rechteck(-1, 44, 97, 49), hh, kante=1, offen="u")
        for x in range(2, 96, 6):
            self.zacke(K, [(x - 2.2, 44), (x, 48.5), (x + 2.2, 44)], ob)
        # Ruecken: Rueckgrat mit Stacheln, Glut dazwischen
        for s in (-1, 1):
            K.form(K.poly((KH + s * 2, 1), (KH + s * 15, 0), (KH + s * 14, 26), (KH + s * 3, 32)), ob, kante=2, relief=1.3)
        K.glut(K.linie([(KH, 1), (KH, 36)], 1.0), la, 2, 0.4)
        for y in (3, 10, 17, 24, 31):
            self.zacke(K, [(KH - 2.4, y + 4.5), (KH, y - 1), (KH + 2.4, y + 4.5)], hk)
        self.Ko.form(self.Ko.alles(), ob, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.0, 6), br, kante=1)
        self.Ku.form(self.Ku.alles(), hh)
        # Arme: Stachelschulter, Krallenhandschuh
        A.form(A.alles(), hh, kante=1)
        schulter(A, ob, br, lagen=3, hoehe=9, b=24, tief=6, spitz=True)
        for x in (AA - 8, AA, AA + 8):
            self.zacke(A, [(x - 2.6, 10), (x, 0.5), (x + 2.6, 10)], hk)
        self.risse(A, A.rechteck(0, 12, 64, 26), la, "ar", 8)
        A.form(A.rechteck(-1, 26, 65, 44), ob, kante=2, relief=1.2)
        self.risse(A, A.rechteck(0, 27, 64, 43), la, "au", 7)
        for x in (AA, AV, AH):
            self.zacke(A, [(x - 2.2, 29), (x + 3.6, 21), (x + 2.2, 29)], hk)
        A.form(A.rechteck(-1, 43, 65, 49), M["schwarzeisen"], kante=1, offen="u")
        for x in (AV - 5, AV - 1.7, AV + 1.7, AV + 5):
            A.form(A.poly((x - 1.2, 43), (x + 1.2, 43), (x, 48.6)), br, kante=1, relief=1.5)
        A.juwel(AA, 36, 2.2, ke, fassung=br)
        self.Ao.form(self.Ao.alles(), ob, kante=2)
        self.Ao.juwel(8, 8, 2.4, ke, fassung=br)
        self.Au.form(self.Au.alles(), M["schwarzeisen"])

    def beine(self):
        H, L = self.H, self.L
        ob, br, hk, la, ke, hh = M["hf_obsidian"], M["hf_bronze"], M["hf_horn"], M["hf_lava"], M["hf_kern"], M["hf_haut"]
        H.form(H.alles(), hh, kante=1)
        platte_rundum(H, M["schwarzeisen"], 26, 31, offen="u", kante=1)
        H.kette(H.rechteck(-1, 27, 97, 30), M["schwarzeisen"])
        # Tassetten vorn und hinten, Daemonenzeichen vorn
        for c in (KV, KH):
            for s in (-1, 1):
                q = H.poly((c + s * 1, 31), (c + s * 14, 31), (c + s * 12, 46), (c + s * 3, 48))
                H.form(q, ob, kante=2, relief=1.3)
                self.risse(H, q, la, "ht%d%d" % (c, s), 7)
        H.form(H.poly((KV - 3, 33), (KV + 3, 33), (KV, 40)), br, kante=1, relief=1.4)
        H.glut(H.ellipse(KV, 35, 1.2), ke, 2, 0.5)
        L.form(L.alles(), hh, kante=1)
        schenkel(L, ob, br, 0, 20, lagen=2)
        self.risse(L, L.rechteck(0, 0, 64, 20), la, "ls", 8)
        # Knie: Platte mit Stachel nach vorn
        L.form(L.poly((AV - 7, 20), (AV + 7, 20), (AV + 6, 29), (AV, 33), (AV - 6, 29)), ob, kante=2, relief=1.6, ton=0.06)
        self.zacke(L, [(AV - 2.5, 28), (AV, 19), (AV + 2.5, 28)], hk)
        L.glut(L.ellipse(AV, 29, 1.3), la, 2, 0.5)
        schienbein(L, ob, br, 33)
        self.risse(L, L.rechteck(0, 33, 64, 48), la, "lb", 7)
        for x in (AA, AH):
            self.zacke(L, [(x - 2, 37), (x, 30), (x + 2, 37)], hk)

    def schuhe(self):
        S = self.S
        ob, br, hk, la = M["hf_obsidian"], M["hf_bronze"], M["hf_horn"], M["hf_lava"]
        stiefel(S, ob, hk, None, y0=28, stulpe=br, stulpe_h=2, kappe=None, spitz=5)
        self.risse(S, S.rechteck(0, 30, 64, 40), la, "sr", 7)
        # Hufe: dunkles Horn, vorn gespalten
        S.form(S.rechteck(-1, 39, 65, 49), hk, kante=2, offen="u", relief=1.3, ton=-0.04)
        for y in (41.5, 44.5):
            S.mal(S.rechteck(-1, y, 65, y + 0.8), 0.72)
        S.form(S.poly((AV - 0.9, 39.5), (AV + 0.9, 39.5), (AV + 0.6, 49), (AV - 0.6, 49)), M["dunkel"], kante=1, umriss=False, schatten=False)
        S.form(S.rechteck(-1, 36.5, 65, 39.5), br, kante=1, relief=1.3)
        for x in (AA, AI, AH):
            self.zacke(S, [(x - 2.2, 37), (x, 29.5), (x + 2.2, 37)], hk)
        sohle_flaeche(self.Su, hk)
        self.Su.form(self.Su.rechteck(7.2, 0, 8.8, 16), M["dunkel"], kante=1)

    # ------------------------------------------------------------ Daemonenschwingen

    def fluegel_bild(self):
        """Gefaltete Daemonenschwinge: Knochen aus Horn, schwarze Haut mit gluehenden Adern, zerrissen."""
        hk, la, hh, br = M["hf_horn"], M["hf_lava"], M["hf_haut"], M["hf_bronze"]
        f = Flaeche(40, 80, samen=self.samen + 41)
        # Handgelenk aussen oben, Finger laufen nach unten zum Rueckgrat hin auseinander
        hand = (3, 6)
        finger = [(2, 70), (13, 76), (25, 70), (36, 60)]
        haut = f.poly([(39, 2), hand] + [p for i, p in enumerate(finger)] + [(39, 52)])
        # Bogen zwischen den Fingern schneiden die Haut ein
        for (ax, ay), (bx, by) in zip(finger[:-1], finger[1:]):
            mx, my = (ax + bx) / 2, (ay + by) / 2 - 9
            haut &= ~f.ellipse(mx, my + 12, abs(bx - ax) * 0.5, 7)
        f.form(haut, hh, kante=1, verlauf=0.3, aussen=True)
        # Adern
        for (fx, fy) in finger:
            for t in (0.35, 0.6):
                x = hand[0] + (fx - hand[0]) * t
                y = hand[1] + (fy - hand[1]) * t
                f.glut(f.linie([(x, y), (x + 4, y + 6), (x + 3, y + 11)], 0.7) & haut, la, 1, 0.35)
        rest = ausfransen(f, haut, 50, "dschwinge", 0.5)
        f.glut(rest & ~f.schieb(rest, 0, -1) & (f.Y > 30), la, 0, 0.0)
        # Knochen
        f.form(f.linie([(39, 2.5), hand], 2.6), hk, kante=1, relief=1.5, aussen=True)
        for (fx, fy) in finger:
            f.form(f.linie([hand, (fx, fy)], 1.6), hk, kante=1, relief=1.4, aussen=True)
            f.form(f.poly((fx - 1.4, fy - 1), (fx + 1.4, fy - 1), (fx, fy + 4)), br, kante=1, aussen=True)
        f.form(f.poly((hand[0] - 3, hand[1] + 1), (hand[0] + 2, hand[1] - 2), (hand[0] - 2, hand[1] - 7)), br, kante=1, relief=1.5, aussen=True)
        f.juwel(hand[0] + 1, hand[1] + 1, 1.2, la)
        return elytra(f)

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        ob, br, hk, ke = M["hf_obsidian"], M["hf_bronze"], M["hf_horn"], M["hf_kern"]
        for k in range(2):
            m.kasten((11.6 + 0.3 * k, 12.2 - 1.6 * k, 4.6), (16.6 - 0.2 * k, 13.4 - 1.6 * k, 11.4), ob if k == 0 else br,
                     rot=(0, 0, -20 - 5 * k), um=(12.2, 14, 8), sym=True, kante=2)
        for z in (5.6, 8.0, 10.4):
            m.kette([(15.0, 13.6, z), (16.6, 15.8, z), (17.4, 17.6, z + 0.2)], [1.0, 0.6], hk, spitze=br, sym=True)
        m.kasten((7.0, 8.4, 4.5), (9.0, 10.4, 5.0), ke, rot=(0, 0, 45), um=(8, 9.4, 4.8))

    def zier_beine(self, m):
        hk = M["hf_horn"]
        m.kette([(10.6, 5.2, 5.8), (10.8, 6.8, 4.6)], [0.8], hk, sym=True)

    def zier_schuhe(self, m):
        hk, la = M["hf_horn"], M["hf_lava"]
        m.kette([(11.2, 4.2, 11.2), (11.6, 6.6, 12.8), (11.4, 8.0, 13.2)], [0.9, 0.5], hk, sym=True)
        m.kasten((10.6, 2.6, 5.4), (11.2, 3.2, 6.6), la, sym=True)

    # ------------------------------------------------------------ Helm

    def helm(self, m):
        ob, br, hk, la, ke = M["hf_obsidian"], M["hf_bronze"], M["hf_horn"], M["hf_lava"], M["hf_kern"]
        f = helmstreifen(self.samen)
        helm_grund(f, ob)
        self.risse(f, f.alles() & ~f.rechteck(40, 0, 80, 41), la, "hr", 10, 0.7, 0.3)
        # Kronreif mit Zacken ringsum
        f.form(f.rechteck(-1, 8, 161, 12), br, kante=1, relief=1.4)
        for x in range(4, 160, 8):
            if not 42 < x < 78:
                self.zacke(f, [(x - 2.4, 8.4), (x, 1.5), (x + 2.4, 8.4)], ob)
        # Seiten: Wangenplatten mit Stacheln nach hinten
        for x, sp in ((20, 1), (100, -1)):
            for k in range(2):
                q = f.poly((x + sp * 18, 16 + k * 9), (x - sp * 14, 13 + k * 9), (x - sp * 19, 18 + k * 9), (x + sp * 18, 23 + k * 9))
                f.form(q, ob, kante=2, relief=1.4, ton=0.06 - 0.04 * k)
            f.zier(f.linie([(x + sp * 18, 16.5), (x - sp * 14, 13.5)], 1.0), br)
        # Gesicht: zorniger Stirnkamm, gluehende Augen, Kiefer mit Zaehnen
        f.form(f.rechteck(40, 0, 80, 41), ob, kante=2, offen="u")
        f.form(f.poly((42, 14), (78, 14), (77, 26), (60, 30), (43, 26)), M["dunkel"], kante=1, relief=-0.6, schatten=False)
        for s in (-1, 1):
            f.form(f.poly((60 + s * 1, 8), (60 + s * 20, 7), (60 + s * 20, 13), (60 + s * 4, 20.5)), ob, kante=2, relief=1.7, ton=0.1, rund=1.0)
            f.zier(f.linie([(60 + s * 19.5, 12.6), (60 + s * 4, 20)], 1.0), br)
            f.glut(f.poly((60 + s * 4, 21.5), (60 + s * 13.5, 17.6), (60 + s * 12.5, 21.4), (60 + s * 5, 23.6)), la, 2, 0.85)
        f.form(f.poly((58.4, 18), (61.6, 18), (61, 29), (60, 31), (59, 29)), ob, kante=1, relief=1.5, ton=0.12)
        f.form(f.poly((44, 28), (76, 28), (72, 38), (60, 41), (48, 38)), ob, kante=2, relief=1.4, ton=0.04)
        f.form(f.rechteck(48, 31, 72, 34.5), M["dunkel"], kante=1, umriss=False, schatten=False)
        f.glut(f.rechteck(50, 32.2, 70, 33.4), la, 1, 0.5)
        for x in range(49, 72, 3):
            f.form(f.poly((x, 30.6), (x + 2, 30.6), (x + 1, 33.4)), hk, kante=1, umriss=False, schatten=False)
            f.form(f.poly((x + 1, 35), (x + 2.6, 35), (x + 1.8, 32.6)), hk, kante=1, umriss=False, schatten=False)
        for s in (-1, 1):
            self.risse(f, f.poly((60 + s * 6, 34), (60 + s * 17, 28), (60 + s * 14, 38), (60 + s * 7, 40)), la, "kf%d" % s, 6, 0.75, 0.3)
        f.form(f.poly((60, 1), (63.4, 4.6), (60, 8.6), (56.6, 4.6)), br, kante=1, relief=1.5)
        f.glut(f.poly((60, 2.6), (61.8, 4.6), (60, 6.8), (58.2, 4.6)), ke, 2, 0.55)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), ob, kante=3, rund=1.2)
        self.risse(o, o.alles(), la, "ho", 9, 0.7, 0.3)
        o.form(o.ring(20, 20, 17, 2.2), br, kante=1)
        m.schale(f, o, M["futter"])

        # Augen, Zaehne, Kinnstachel
        m.kasten((8.8, 7.6, 2.85), (11.8, 8.3, 3.1), la, rot=(0, 0, -18), sym=True)
        for x in (5.6, 7.0, 9.0, 10.4):
            m.kasten((x - 0.3, 4.2, 2.55), (x + 0.3, 5.0, 2.95), hk, rot=(0, 0, 45), um=(x, 4.6, 2.75))
        flachkette(m, [(8, 3.0, 2.8), (8, 1.6, 2.0), (8, 0.4, 2.2)], [(1.4, 1.0), (0.9, 0.7)], hk, spitze=br)
        # Grosse Hoerner: erst zur Seite, dann aufwaerts und mit der Spitze nach vorn
        m.kette([(3.2, 11.0, 7.0), (1.0, 12.0, 7.4), (-1.2, 13.8, 7.6), (-2.0, 16.4, 7.0), (-1.4, 18.8, 5.6), (0.0, 20.0, 4.2)],
                [2.4, 2.0, 1.6, 1.2, 0.8], hk, spitze=br, sym=True)
        m.kasten((-1.9, 14.6, 6.9), (-1.3, 15.4, 7.6), la, rot=(0, 0, 20), sym=True)
        # Zweites Paar kleiner, nach hinten
        m.kette([(3.4, 9.4, 10.6), (1.8, 10.0, 12.6), (1.4, 11.4, 14.6)], [1.3, 0.9], hk, spitze=br, sym=True)
        # Kronenzacken aus Obsidian mit Glut, dazwischen Flammen
        for k, (x, h) in enumerate(((4.6, 2.6), (6.3, 3.4), (8.0, 4.4), (9.7, 3.4), (11.4, 2.6))):
            m.kette([(x, 12.6, 3.6), (x, 12.6 + h * 0.6, 3.5 - 0.2 * h), (x, 12.6 + h, 3.4 - 0.4 * h)], [1.1, 0.7], ob, spitze=la if k == 2 else br)
        for x, h in ((5.4, 2.2), (7.1, 2.8), (8.9, 2.8), (10.6, 2.2)):
            m.kasten((x - 0.4, 12.9, 3.9), (x + 0.4, 12.9 + h, 4.7), la, rot=(0, 45, 0), um=(x, 13, 4.3))
        # Glimmende Risse, die aus dem Helm treten
        for (A, B) in (((3.0, 6.0, 4.0), (2.95, 8.0, 6.4)), ((13.0, 6.4, 4.8), (13.05, 8.4, 7.0)), ((5.0, 13.05, 9.0), (7.4, 13.05, 11.2))):
            m.strecke(A, B, 0.3, la)


# ================================================================ Kaiserbezwinger

class Kaiserbezwinger(Satz):
    akzent = "#86cdf6"
    helm_gui = (14, 205, 0)

    @staticmethod
    def klaue(f, cx, cy, r, m, n=4):
        """Goldene Klauen, die einen Stein umfassen."""
        for i in range(n):
            w = math.radians(45 + 90 * i)
            c, s = math.cos(w), math.sin(w)
            f.form(f.poly((cx + c * (r + 2.6) - s * 0.9, cy + s * (r + 2.6) + c * 0.9), (cx + c * (r + 2.6) + s * 0.9, cy + s * (r + 2.6) - c * 0.9),
                          (cx + c * (r - 0.6), cy + s * (r - 0.6))), m, kante=1, relief=1.5)

    def brust(self):
        K, A = self.K, self.A
        we, pe, si, go, sc, ke, fu = M["kb_weiss"], M["kb_perl"], M["kb_silber"], M["kb_gold"], M["kb_schuppe"], M["kb_kern"], M["kb_futter"]
        K.form(K.alles(), si, kante=1, ton=-0.06)
        platte_rundum(K, we, 0, 26, ton=-0.04)
        kuerass(K, we, go, y0=1, y1=25, b=15, ausschnitt=4)
        # Schuppenfeld als V auf der Brust, darin das Drachenherz in goldenen Klauen
        v = K.poly((20, 3), (44, 3), (32, 27))
        K.schuppen(v, sc, sx=4, sy=3, spitz=True, kontrast=0.7, ton=0.04)
        K.zier(K.dick(v, 1) & ~v, go)
        K.form(K.ellipse(32, 14, 5.6), go, kante=1, relief=1.5)
        K.glut(K.ellipse(32, 14, 4.2), ke, 3, 0.65)
        self.klaue(K, 32, 14, 4.2, go)
        for s in (-1, 1):
            K.zier(K.linie([(32 + s * 7, 21), (32 + s * 14, 18), (32 + s * 15, 13)], 1.0), go)
        # Bauch: Schuppenschienen, Guertel mit Stein
        bauchschienen(K, we, go, y0=27, n=3, hoehe=5, b=13, tief=3)
        guertel(K, go, None, 39, 43)
        K.juwel(32, 41, 1.7, ke, fassung=go)
        # Wappenrock vorn: weiss mit Goldborte und Drachenschuppe
        q = K.poly((25, 43), (39, 43), (38, 49), (26, 49))
        K.form(K.rechteck(-1, 43, 97, 49), fu, kante=1, offen="u")
        K.form(q, pe, kante=1, offen="u")
        K.zier(K.rechteck(25, 43, 26.5, 49) | K.rechteck(37.5, 43, 39, 49), go)
        # Seiten und Ruecken
        for x0 in (0, 48):
            schuppen_gravur(K, K.rechteck(x0 + 3, 2, x0 + 13, 25))
            K.zier(K.rechteck(x0 + 2, 1, x0 + 3, 25) | K.rechteck(x0 + 13, 1, x0 + 14, 25), go)
        K.form(K.poly((67, 1), (93, 1), (91, 25), (80, 29), (69, 25)), we, kante=2, relief=1.2, ton=0.02)
        wirbel(K, go, y0=3, n=5, schritt=5, b=2.4, dorn=1.4)
        self.Ko.form(self.Ko.alles(), we, kante=3, offen="u")
        self.Ko.form(self.Ko.ring(16, 8, 12, 2.2, 6), go, kante=1)
        self.Ku.form(self.Ku.alles(), si)
        # Arme: Schulter in Lagen mit Schuppen, Armschiene, goldene Krallenfinger
        aermel(A, si, ton=-0.04)
        for k in reversed(range(3)):
            ya = k * 7
            q = bogenband(A, AA, 24 - k * 2.5, ya - 2, ya + 7, 5)
            A.form(q, we, kante=2, offen="o" if k == 0 else "", ton=0.04 - 0.04 * k)
            schuppen_gravur(A, q & (A.Y > ya + 1) & (np.abs(((A.X - AA + 32) % 64) - 32) < 16), 7, 5)
            A.zier(q & ~A.schieb(q, 0, -2) & (A.Y > ya + 2), go)
        A.juwel(AA, 4, 1.8, ke, fassung=go)
        stulpe(A, we, go, y0=29, y1=44, tief=-5, handschuh=si)
        schuppen_gravur(A, A.rechteck(-1, 31, 65, 40), 7, 5)
        A.zier(A.rechteck(-1, 40, 65, 41), go)
        for x in (AV - 5, AV - 1.7, AV + 1.7, AV + 5):
            A.form(A.poly((x - 1.1, 44), (x + 1.1, 44), (x, 48.6)), go, kante=1, relief=1.5)
        arm_oben(self.Ao, we, go)
        self.Ao.juwel(8, 8, 2.0, ke, fassung=go)
        self.Au.form(self.Au.alles(), si)

    def beine(self):
        H, L = self.H, self.L
        we, pe, si, go, sc, ke, fu = M["kb_weiss"], M["kb_perl"], M["kb_silber"], M["kb_gold"], M["kb_schuppe"], M["kb_kern"], M["kb_futter"]
        H.form(H.alles(), si, kante=1, ton=-0.06)
        platte_rundum(H, go, 26, 31, offen="u", kante=1)
        H.juwel(KV, 28.5, 1.6, ke, raute=True)
        H.juwel(KH, 28.5, 1.6, ke, raute=True)
        for c in (KV, KH):
            q = H.poly((c - 8, 31), (c + 8, 31), (c + 7, 47), (c, 49), (c - 7, 47))
            H.form(q, pe, kante=2, relief=1.1)
            schuppen_gravur(H, q & ~H.schieb(q, 0, -3) & (H.Y > 36), 6, 5)
            H.zier(H.dick(q, 1) & ~q, go)
        L.form(L.alles(), si, kante=1, ton=-0.06)
        schenkel(L, we, go, 0, 19, lagen=2)
        q = L.poly((AV - 6, 1), (AV + 6, 1), (AV + 5, 15), (AV, 17), (AV - 5, 15))
        schuppen_gravur(L, q, 6, 5)
        L.zier(L.dick(q, 1) & ~q, go)
        L.zier(L.rechteck(-1, 18, 65, 19.5), go)
        knie(L, we, go, 24, 5.5, "raute")
        L.juwel(AV, 24, 1.6, ke, fassung=None, raute=True)
        L.glut(L.poly((AV, 22.4), (AV + 1.6, 24), (AV, 25.6), (AV - 1.6, 24)), ke, 2, 0.45)
        schienbein(L, we, go, 31)
        schuppen_gravur(L, L.rechteck(-1, 32, 65, 48) & ~L.rechteck(AV - 7, 28, AV + 7, 48), 7, 5)

    def schuhe(self):
        S = self.S
        we, si, go, sc, ke = M["kb_weiss"], M["kb_silber"], M["kb_gold"], M["kb_schuppe"], M["kb_kern"]
        stiefel(S, we, go, go, y0=27, stulpe=go, stulpe_h=2, kappe=we, spitz=6)
        schuppen_gravur(S, S.rechteck(-1, 30, 65, 40) & ~S.ellipse(AV, 33, 4.2), 7, 5)
        S.juwel(AV, 33, 1.8, ke, fassung=go)
        for dx in (-4.5, 0, 4.5):
            S.form(S.poly((AV + dx - 1.5, 42.5), (AV + dx + 1.5, 42.5), (AV + dx, 47.8)), go, kante=1, relief=1.5)
        sohle_flaeche(self.Su, go)
        self.Su.glut(self.Su.poly((8, 3), (10.4, 8), (8, 13), (5.6, 8)), ke, 1)

    # ------------------------------------------------------------ Kaisermantel

    def fluegel_bild(self):
        """Weisser Kaisermantel: Goldborte, Schuppenstickerei, innen kaiserblau. Unten in Spitzen mit Goldtroddeln."""
        mt, go, fu, sc, ke = M["kb_mantel"], M["kb_gold"], M["kb_futter"], M["kb_schuppe"], M["kb_kern"]

        def bahn(innen):
            f = Flaeche(40, 80, samen=self.samen + (43 if innen else 42))
            pts = [(-1, 0), (41, 0), (41, 76)]
            for i in range(5):
                x = 41 - (i + 0.5) * 8.4
                pts += [(x + 2.2, 76), (x, 80), (x - 2.2, 76)]
            pts += [(-1, 76)]
            q = f.poly(pts)
            f.form(q, fu if innen else mt, kante=1, verlauf=0.25, aussen=True)
            for i, x in enumerate((8, 17, 26, 34)):
                l = f.linie([(x, 8), (x + (1 if i % 2 else -1), 76)], 1.0) & q
                f.mal(l, 0.84 if not innen else 0.7)
                f.mal(f.schieb(l, 1, 0) & q & ~l, 1.08)
            if innen:
                for x, y in ((8, 20), (24, 34), (14, 52), (30, 62), (6, 66)):
                    f.setz(f.rechteck(x, y, x + 1, y + 1), M["kb_silber"].ton(6))
            else:
                # Stickerei: Schuppenband und ein Drachenzeichen
                f.zier(f.rechteck(-1, 66, 41, 67.4) & q, go)
                for x in range(4, 40, 7):
                    f.form(f.poly((x, 69), (x + 2, 71), (x, 73), (x - 2, 71)), go, kante=1, relief=1.4)
                # Goldene Drachenschwinge: zusammen ergeben beide Haelften ein Wappen um das Rueckgrat
                ax, ay = 33, 12
                spitzen = [(5, 9), (6, 22), (11, 33), (19, 40)]
                haut = f.poly([(ax, ay), (ax - 6, ay - 4)] + spitzen + [(ax - 2, ay + 18)])
                for (p0, p1) in zip(spitzen[:-1], spitzen[1:]):
                    haut &= ~f.ellipse((p0[0] + p1[0]) / 2 + 2.5, (p0[1] + p1[1]) / 2 + 2.5, 3.6, 4.2)
                f.form(haut, mt, kante=1, ton=-0.12, schatten=False)
                f.zier(f.dick(haut, 1) & ~haut, go)
                f.form(f.linie([(ax, ay), (ax - 6, ay - 4), (5, 9)], 1.6), go, kante=1, relief=1.5)
                for (x, y) in spitzen[1:]:
                    f.form(f.linie([(ax - 6, ay - 4), (x, y)], 1.1), go, kante=1, relief=1.4)
                f.juwel(ax - 6, ay - 4, 1.2, ke)
            # Borte unten und an der Aussenkante
            saum = q & ~f.schieb(q, 0, -2)
            f.zier(saum | (f.rechteck(0, 0, 2.2, 80) & q), go)
            for i in range(5):
                x = 41 - (i + 0.5) * 8.4
                f.form(f.rechteck(x - 0.6, 78, x + 0.6, 80), go, kante=1, schatten=False)
            # Kragen aus Gold mit Stein
            f.form(f.rechteck(-1, 0, 41, 5), go, kante=1, relief=1.4)
            if not innen:
                f.juwel(37.5, 4, 2.0, ke, fassung=go)
            return f

        hinten = bahn(False)
        vorn = bahn(True).dreh(kx=True)
        return elytra(hinten, vorn)

    # ------------------------------------------------------------ Inventarbilder

    def zier_brust(self, m):
        we, go, ke = M["kb_weiss"], M["kb_gold"], M["kb_kern"]
        for k in range(3):
            m.kasten((11.6 + 0.3 * k, 12.6 - 1.4 * k, 4.7 - 0.2 * k), (16.6 - 0.2 * k, 13.4 - 1.4 * k, 11.3 + 0.2 * k),
                     we if k != 1 else go, rot=(0, 0, -20 - 4 * k), um=(12.2, 14, 8), sym=True, kante=2)
        for z in (6.0, 9.4):
            m.kette([(15.4, 13.2, z), (16.6, 14.8, z + 0.4), (17.0, 16.2, z + 1.2)], [0.7, 0.45], M["kb_bein"], spitze=go, sym=True)
        m.kasten((7.2, 9.0, 4.5), (8.8, 10.6, 5.0), ke, rot=(0, 0, 45), um=(8, 9.8, 4.8))

    def zier_beine(self, m):
        ke = M["kb_kern"]
        m.kasten((10.0, 5.6, 5.5), (11.0, 6.6, 5.9), ke, rot=(0, 0, 45), sym=True)

    def zier_schuhe(self, m):
        we, go = M["kb_weiss"], M["kb_gold"]
        for k in range(2):
            m.strecke((13.0, 3.4 + k * 0.6, 9.4), (14.0 + 0.3 * k, 5.4 + k * 1.2, 12.6 - k * 0.7), 1.0 - 0.2 * k, we if k == 0 else go, b1=0.4, sym=True)

    # ------------------------------------------------------------ Helm

    def helm(self, m):
        we, pe, si, go, sc, ke, bn = M["kb_weiss"], M["kb_perl"], M["kb_silber"], M["kb_gold"], M["kb_schuppe"], M["kb_kern"], M["kb_bein"]
        f = helmstreifen(self.samen)
        helm_grund(f, we)
        schuppen_gravur(f, f.rechteck(-1, 13, 161, 30) & ~f.rechteck(40, 0, 80, 41), 8, 6)
        # Kronreif in Gold, mit Steinen
        f.form(f.rechteck(-1, 8, 161, 13), go, kante=1, relief=1.4)
        for x in range(6, 160, 12):
            if not 42 < x < 78:
                f.juwel(x, 10.5, 0.9, ke, raute=True)
        # Wangen: Platten mit Goldkante
        for x in (20, 100):
            f.form(f.rechteck(x - 17, 30, x + 17, 41), we, kante=2, offen="u", ton=-0.02)
            f.zier(f.rechteck(x - 17, 30, x + 17, 31.6), go)
        # Nacken: Goldgrat
        f.form(f.rechteck(137, 0, 143, 41), go, kante=1, offen="u", relief=1.3)
        # Gesicht: Drachenstirn in Gold ueber dem Visier, blassblaue Augen, Maulschutz mit Goldranke
        f.form(f.rechteck(40, 0, 80, 41), pe, kante=2, offen="u", ton=0.04)
        f.form(f.poly((44, 16.5), (76, 16.5), (75, 22), (60, 24.5), (45, 22)), M["dunkel"], kante=1, relief=-0.6, schatten=False)
        for s in (-1, 1):
            f.form(f.poly((60 + s * 1.5, 9), (60 + s * 20, 8), (60 + s * 20, 13), (60 + s * 5, 18.5)), go, kante=2, relief=1.6, rund=1.0)
            f.glut(f.poly((60 + s * 3.6, 19.6), (60 + s * 12.5, 17.6), (60 + s * 12, 19.8), (60 + s * 4.6, 21.4)), ke, 2, 0.8)
            f.zier(f.linie([(60 + s * 4.5, 28), (60 + s * 4.5, 38.5)], 1.0), go)
            f.gravur(f.linie([(60 + s * 8, 28.5), (60 + s * 8, 36)], 0.9))
            f.zier(f.linie([(60 + s * 15.5, 26), (60 + s * 11, 31), (60 + s * 11, 38)], 1.0), go)
        f.form(f.poly((58.6, 15), (61.4, 15), (61, 28), (60, 30), (59, 28)), we, kante=1, relief=1.5, ton=0.1)
        f.form(f.poly((60, 0), (64.5, 4.4), (60, 10), (55.5, 4.4)), go, kante=1, relief=1.5)
        f.juwel(60, 4.6, 2.2, ke, raute=True)
        f.glut(f.poly((60, 2.4), (62.2, 4.6), (60, 7.0), (57.8, 4.6)), ke, 2, 0.5)
        helm_kanten(f)
        o = Flaeche(40, 40, samen=self.samen)
        o.form(o.alles(), we, kante=3, rund=1.4)
        schuppen_gravur(o, o.rechteck(0, 0, 40, 40) & ~o.rechteck(17, 0, 23, 40), 8, 6)
        o.form(o.rechteck(17, 0, 23, 40), go, kante=2, offen="ou")
        m.schale(f, o, M["futter"])

        # Augen und Kinn
        m.kasten((8.9, 7.8, 2.85), (11.6, 8.4, 3.1), ke, rot=(0, 0, 10), sym=True)
        m.kasten((7.1, 2.0, 2.3), (8.9, 3.8, 3.3), go, rot=(-24, 0, 0), um=(8, 3.8, 3.3), kante=2)
        # Krone: sieben Zacken in blassem Gold, die mittlere mit Drachenherz
        for k, w in enumerate((-60, -40, -20, 0, 20, 40, 60)):
            r = math.radians(w)
            h = 3.8 if w == 0 else (3.0 if k % 2 == 0 else 2.0)
            x, z = 8 + 5.0 * math.sin(r), 3.0 + 5.0 * (1 - math.cos(r))
            flachkette(m, [(x, 12.6, z), (x, 12.6 + h * 0.6, z - 0.1), (x, 12.6 + h, z + 0.1)], [(1.2, 0.5), (0.7, 0.4)], go, dreh=-w)
            if k % 2 == 0:
                m.kasten((x - 0.4, 12.6 + h - 0.2, z - 0.4), (x + 0.4, 12.6 + h + 0.6, z + 0.4), ke if w == 0 else M["kb_perl"], rot=(0, 45, 0))
        # Drachenhoerner aus weissem Bein: zwei Paare nach hinten
        m.kette([(3.6, 11.4, 7.6), (2.4, 12.8, 9.4), (1.8, 14.0, 11.8), (2.0, 14.6, 14.2), (2.6, 14.6, 16.0)], [1.4, 1.15, 0.9, 0.6], bn, spitze=go, sym=True)
        m.kette([(3.4, 9.0, 9.6), (1.8, 9.6, 11.6), (1.2, 10.2, 14.0)], [1.0, 0.7], bn, spitze=go, sym=True)
        # Ohrfaecher: Drachenflosse aus Perlhaut mit goldenen Strahlen
        fl = self.flosse()
        m.blatt(fl, (1.4, 8.4, 9.0), 7.0, 6.0, rot=(0, 90, 12), um=(2.8, 8.4, 8.0), sym=True, achse="z")
        # Kamm: Rueckenschuppen in Silber
        for k, (z, h) in enumerate(((5.4, 1.2), (7.4, 1.8), (9.4, 2.2), (11.4, 1.6))):
            m.kasten((7.5, 13.2, z - 0.8), (8.5, 13.2 + h, z + 0.8), si if k % 2 else go, rot=(28, 0, 0), um=(8, 13.2, z), kante=1)

    def flosse(self, w=28, h=24):
        f = Flaeche(w, h, samen=self.samen)
        pe, go = M["kb_perl"], M["kb_gold"]
        q = f.poly((0, 12), (6, 2), (14, 0), (22, 1), (28, 3), (24, 9), (27, 14), (22, 18), (24, 23), (14, 20), (6, 22))
        f.form(q, pe, kante=1, aussen=True, ton=0.04)
        for (x, y) in ((14, 0.5), (22, 1.5), (27, 13.5), (23.5, 22.5)):
            f.form(f.linie([(2, 12), (x, y)], 1.2) & f.dick(q, 1), go, kante=1, relief=1.5, aussen=True)
        return f


SAETZE = {"schattenschwur": Schattenschwur, "hoellenfuerst": Hoellenfuerst, "kaiserbezwinger": Kaiserbezwinger}
