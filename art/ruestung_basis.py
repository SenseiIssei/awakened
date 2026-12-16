# -*- coding: utf-8 -*-
"""Werkstoffe, Streifenlayout, gemeinsame Bauteile und Grundklasse der Ruestungssaetze.

Streifen laufen um den Koerper: rechts, vorn, links, hinten (wie im 64x32-Layout).
Koerper 96x48 (Mitte vorn 32, hinten 80), Arm und Bein 64x48 (aussen 8, vorn 24, innen 40, hinten 56),
Helm 160x40 (vorn 60, hinten 140).
"""
import math

import numpy as np

from ruestung_mal import Flaeche, Mat, rampe, zufall
from ruestung_modell import D, Modell, gui_anzeige

# ---------------------------------------------------------------- Werkstoffe

M = {}


def mat(name, stil, *stufen, umriss=None, glut=False):
    M[name] = Mat(name, rampe(*stufen), stil, umriss, glut)
    return M[name]


# Metalle
mat("stahl", "metall", "#23262e", "#4c535f", "#8a94a1", "#c9d2da", "#f6faff")
mat("dunkelstahl", "metall", "#14161c", "#2b3039", "#4a525e", "#77818e", "#b3bfcb")
mat("eisen", "rau", "#1b1c20", "#3a3c42", "#62656c", "#92969c", "#c8cccf")
mat("schwarzeisen", "metall", "#0b0a0e", "#1b191f", "#322e37", "#544d5a", "#8f8794")
mat("silber", "blank", "#39414f", "#6f7c8e", "#aab8c6", "#dfe9f0", "#ffffff")
mat("gold", "blank", "#4a2307", "#8d5310", "#cf932a", "#f6d560", "#fffbc9")
mat("altgold", "metall", "#33200c", "#6b4a18", "#a47e33", "#d6b565", "#f7e7ac")
mat("messing", "metall", "#3a200b", "#78480f", "#b67d28", "#e6bb55", "#fff0b4")
mat("kupfer", "metall", "#361409", "#75331a", "#b9613a", "#e79a6b", "#ffd9b5")
mat("bronze", "metall", "#22180d", "#4d3717", "#82622c", "#b99750", "#ead18c")
mat("patina", "rau", "#0f2c2a", "#22534c", "#3f8577", "#78bba6", "#c5ecd6")
mat("zinn", "metall", "#26241f", "#524e45", "#857f71", "#b5ad9b", "#e2dccb")
mat("rost", "rau", "#24100a", "#50230f", "#8a4419", "#b9702f", "#dba25c")
# Wrack
mat("huelle", "metall", "#070a16", "#131c33", "#26395a", "#446186", "#86a9c9")
mat("anzug", "leder", "#080c1c", "#111b3a", "#1e2f5e", "#33498a", "#6a86c4")
mat("warn", "metall", "#3b2a05", "#83610c", "#cc9a1d", "#f3cb48", "#fff2a6")
# Meer
mat("oelzeug", "leder", "#05181b", "#0c3136", "#15545a", "#25838a", "#5cc3c2")
mat("koralle", "knochen", "#501a24", "#9a3440", "#d96661", "#f5a08a", "#ffdcc4")
mat("perlmutt", "blank", "#38506b", "#6d95a8", "#a9d3d2", "#dff2e6", "#ffffff")
mat("salz", "salz", "#4c6a7c", "#86a9b5", "#bfdbdf", "#e9f6f5", "#ffffff")
mat("muschel", "glatt", "#5c3a44", "#a5737c", "#dbb0ad", "#f4dccf", "#fffaf1")
mat("tang", "stoff", "#0a1f14", "#16402a", "#256645", "#3f9463", "#83c98f")
# Blut
mat("robe_rot", "samt", "#17030a", "#380810", "#661019", "#97202a", "#d0504a")
mat("blutstoff", "samt", "#1c0209", "#4a0711", "#871021", "#c12435", "#f06a66")
mat("samt_schwarz", "samt", "#060408", "#110c15", "#1f1826", "#35293e", "#5c4a67")
mat("rubin", "glatt", "#3c0012", "#86001f", "#d1102f", "#ff5a5a", "#ffd9cf")
mat("pergament", "stein", "#55391c", "#92703f", "#c8a76b", "#e8d3a0", "#fbf2d4")
mat("siegel", "glatt", "#2e0309", "#6d0813", "#b01622", "#dd4743", "#ff9484")
# Grab
mat("sandstein", "stein", "#3d2a17", "#735530", "#ab8854", "#d7b980", "#f5e3b5")
mat("sandtuch", "stoff", "#4a3418", "#866634", "#c19c5a", "#e5ca8c", "#fbeec4")
mat("lapis", "glatt", "#08123e", "#12297c", "#2350c2", "#5b91f1", "#bcdcff")
mat("leinen", "stoff", "#4b3d2c", "#806d50", "#b39f7c", "#d9cba9", "#f5eed6")
mat("titan", "stein", "#2b2620", "#544b3e", "#857a67", "#b4a98f", "#ddd4ba")
# Goblin
mat("schrott", "rau", "#1c1a16", "#3d382e", "#675f4e", "#948a73", "#c5bb9e")
mat("goblinleder", "leder", "#14160a", "#2c3214", "#4b5a22", "#728436", "#a8b75d")
mat("zahn", "knochen", "#4a3a22", "#8c7546", "#c7b281", "#ecdfb6", "#fffbe6")
# Spinne
mat("spinnchitin", "chitin", "#0c0614", "#211232", "#3c2256", "#62408a", "#a987d6")
mat("seide", "stoff", "#4d4760", "#857d9a", "#b8b1c9", "#e0dbea", "#ffffff")
mat("spinntuch", "samt", "#0c0712", "#1f1430", "#362350", "#543a75", "#8364a8")
# Krypta
mat("knochen", "knochen", "#3b3023", "#75644b", "#b09e7d", "#dccfae", "#faf4dd")
mat("grabeisen", "rau", "#0f1615", "#223030", "#3c4f4d", "#617873", "#98b0a7")
mat("grabtuch", "stoff", "#0d1313", "#1d2827", "#32413f", "#4f625d", "#7f948c")
# Eis
mat("eis", "kristall", "#0f3a6b", "#2776b4", "#5cb4e4", "#a8e2fa", "#f2fdff")
mat("tiefeis", "kristall", "#071c44", "#123f7c", "#2369ae", "#56a3dc", "#b4e1fb")
mat("pelz", "fell", "#6d7f95", "#a0b2c4", "#cbd8e2", "#ecf2f6", "#ffffff")
mat("frosttuch", "samt", "#0c1f46", "#193a74", "#2f5ea3", "#5b8fcb", "#a6cdef")
# Insekt
mat("kaefer", "chitin", "#0c0904", "#231a0c", "#403016", "#6b5225", "#b0904e")
mat("kaefer_hell", "chitin", "#2a1a07", "#573a10", "#8c6420", "#c19540", "#f0d487")
mat("bernstein", "glatt", "#4b1a00", "#9a4600", "#e08a0c", "#ffc24a", "#fff3b8")
# Hoelle
mat("obsidian", "obsidian", "#060409", "#13101a", "#262033", "#463a58", "#8b79a5")
mat("schlacke", "rau", "#0d0808", "#241514", "#412622", "#6a3f35", "#a06a55")
# Leere
mat("leerestoff", "samt", "#05020c", "#100722", "#1f1040", "#371f66", "#6a479f")
mat("leerestein", "obsidian", "#080312", "#170a2e", "#2e1654", "#533087", "#9b76d0")
# Ohne Reich
mat("leder", "leder", "#1f120a", "#422918", "#6d4628", "#9c6c42", "#d0a06d")
mat("dunkelleder", "leder", "#120b08", "#281a12", "#432e20", "#664a35", "#957357")
mat("filz", "stoff", "#2a1d10", "#543d24", "#86663f", "#b48f60", "#dfc196")
mat("wolltuch", "stoff", "#231a12", "#4b3b2a", "#7c6548", "#a98f6c", "#d6c19d")
mat("rucksack", "leder", "#181c10", "#343c20", "#586336", "#818d54", "#b3bd82")
mat("falter", "fell", "#17172a", "#303049", "#545473", "#8585a5", "#c3c1d6")
mat("falterhell", "fell", "#5a4b45", "#93806f", "#c7b59b", "#eadfc8", "#fffbef")
mat("falterstoff", "samt", "#12122a", "#262744", "#41425f", "#656684", "#9897b3")
mat("fechtweiss", "stoff", "#5b5f6c", "#979cab", "#c8ccd6", "#e9ecf1", "#ffffff")
mat("fechtschwarz", "leder", "#0d0e13", "#1e2028", "#343843", "#555b69", "#868d9c")
mat("rotseide", "samt", "#31050b", "#6a0d18", "#a81a28", "#dc4347", "#ff9a8c")
mat("sturmstahl", "metall", "#0a1020", "#1b2a45", "#344b70", "#5f7fa8", "#b1cee8")
mat("wolke", "stoff", "#2b3550", "#55658a", "#8a9cbd", "#c2d0e2", "#f4f9ff")
mat("mond", "blank", "#20284a", "#4a5688", "#8c99c8", "#cdd6f2", "#ffffff")
# Leuchten
mat("plasma", "glatt", "#02203f", "#0454a0", "#0fa2ec", "#63e2ff", "#eaffff", glut=True)
mat("laterne", "glatt", "#0a3f36", "#0f8f78", "#39dfae", "#a5ffd8", "#f6fff2", glut=True)
mat("ofen", "glatt", "#4a0e00", "#a83200", "#ff7a12", "#ffc14f", "#fff6c8", glut=True)
mat("rubinglut", "glatt", "#4b0010", "#9c001c", "#ea0c2c", "#ff3a3f", "#ffb4a4", glut=True)
mat("zottel", "fell", "#1a150f", "#3b3024", "#63533e", "#917c5e", "#c4ae8a")
mat("lapisglut", "glatt", "#071a66", "#1446c4", "#3a8cff", "#92d0ff", "#f0fbff", glut=True)
mat("sonnenglut", "glatt", "#5a2a00", "#b96a00", "#ffb41f", "#ffe27a", "#fffbe0", glut=True)
mat("goblinglut", "glatt", "#0d3500", "#2c8a00", "#7cf01a", "#c8ff6b", "#fbffd9", glut=True)
mat("gift", "glatt", "#163400", "#3d8d00", "#9bf01c", "#d9ff7a", "#fbffe0", glut=True)
mat("violett", "glatt", "#2a0060", "#6a12c8", "#b04bff", "#dd9bff", "#fbeaff", glut=True)
mat("geist", "glatt", "#00403f", "#009a8c", "#2cf0d0", "#a4ffec", "#f4fffb", glut=True)
mat("frostglut", "glatt", "#0a3d80", "#1c86dc", "#58ccff", "#b0f0ff", "#ffffff", glut=True)
mat("bernglut", "glatt", "#552000", "#b85c00", "#ffa41c", "#ffd76a", "#fffbe0", glut=True)
mat("lava", "glatt", "#520400", "#b81c00", "#ff5a0a", "#ffb02e", "#fff7c0", glut=True)
mat("riss", "glatt", "#24005c", "#6a0ad0", "#b83cff", "#ee9dff", "#ffffff", glut=True)
mat("blitz", "glatt", "#1b3a8a", "#3f7cf0", "#8cc8ff", "#e6f6ff", "#ffffff", glut=True)
mat("blitzgelb", "glatt", "#6a3c00", "#d08a00", "#ffd02e", "#fff08a", "#ffffff", glut=True)
mat("mondglut", "glatt", "#28348a", "#5c70d8", "#9fb4ff", "#dce6ff", "#ffffff", glut=True)
mat("dunkel", "glatt", "#030305", "#07070b", "#0c0c12", "#14141c", "#20202b")
mat("futter", "leder", "#0a0808", "#15110f", "#231d19", "#362e28", "#4e443b")


def gluttextur(m):
    """16x128, acht Bilder: wandernde Waerme."""
    n = 8
    out = np.zeros((16 * n, 16, 4), np.uint8)
    r = zufall("gluttex", m.name)
    punkte = [(r.uniform(0, 16), r.uniform(0, 16), r.uniform(0, 1), r.uniform(3, 6)) for _ in range(9)]
    X, Y = np.meshgrid(np.arange(16) + 0.5, np.arange(16) + 0.5)
    for k in range(n):
        v = np.full((16, 16), 0.0)
        for px, py, ph, ra in punkte:
            dx = np.abs(X - px); dx = np.minimum(dx, 16 - dx)
            yy = (py - k * 2) % 16
            dy = np.abs(Y - yy); dy = np.minimum(dy, 16 - dy)
            v += np.exp(-(dx * dx + dy * dy) / (ra * ra)) * (0.75 + 0.25 * math.sin(2 * math.pi * (k / n + ph)))
        v = np.clip(v * 0.34 + 0.36, 0, 1)
        i = np.clip(np.rint(v * 7), 3, 6).astype(int)
        out[k * 16:(k + 1) * 16, :, :3] = np.rint(m.ramp[i] * 255)
        out[k * 16:(k + 1) * 16, :, 3] = 255
    return out


# ---------------------------------------------------------------- Streifen

KV, KH = 32, 80         # Koerper Mitte vorn und hinten
AA, AV, AI, AH = 8, 24, 40, 56   # Arm/Bein Mitte aussen, vorn, innen, hinten
HV, HH = 60, 140        # Helm


def kanten(f, grenzen, hell=1.12, dunkel=0.86):
    """Kanten der Koerperwuerfel leicht betonen."""
    for g in grenzen:
        m = f.nichts()
        m[:, g % f.w] = True
        f.mal(m & (f.a > 0), hell)
        m = f.nichts()
        m[:, (g - 1) % f.w] = True
        f.mal(m & (f.a > 0), dunkel)


def bogenband(f, cx, b, y0, y1, tief, n=12):
    """Polygon: Band der halben Breite b um cx, Unterkante in der Mitte um tief tiefer."""
    unten = []
    for i in range(n + 1):
        t = -1 + 2 * i / n
        unten.append((cx + b * t, y1 + tief * (1 - t * t)))
    return f.poly([(cx - b, y0), (cx + b, y0)] + unten[::-1])


def spitzband(f, cx, b, y0, y1, tief):
    return f.poly((cx - b, y0), (cx + b, y0), (cx + b, y1), (cx, y1 + tief), (cx - b, y1))


# ---- Arme

def aermel(f, m, y0=0, y1=48, stil=None, ton=0.0):
    f.form(f.rechteck(-1, y0, 65, y1), m, kante=1, offen="ou" if y1 >= 48 else "o", stil=stil, verlauf=0.2, ton=ton)


def schulter(f, m, zier=None, lagen=3, y0=0, hoehe=7, b=21, tief=4, nieten=None, spitz=False, ton=0.0, verjuengung=2.5):
    """Geschichtete Schulterlappen, aussen am tiefsten."""
    fn = spitzband if spitz else bogenband
    for k in reversed(range(lagen)):
        ya = y0 + k * (hoehe - 1)
        bb = b - k * verjuengung
        q = fn(f, AA, bb, ya - 2, ya + hoehe - tief * 0.4, tief)
        f.form(q, m, kante=2, offen="o" if k == 0 else "", ton=ton + 0.06 - 0.05 * k)
        if zier is not None:
            innen = f.schieb(q, 0, -2)
            saum = q & ~innen & (f.Y > ya + hoehe - tief - 2)
            f.zier(saum, zier)
        if nieten is not None:
            for dx in (-bb + 5, -bb + 12, bb - 13, bb - 6):
                f.niete(AA + dx, ya + hoehe - tief - 1, nieten)


def stulpe(f, m, zier=None, y0=27, y1=43, tief=-4, handschuh=None, nieten=None, spitz=True):
    """Armschiene mit ausgestellter Oberkante (aussen hoeher) und Handschuh."""
    if handschuh is not None:
        f.form(f.rechteck(-1, y1 - 2, 65, 49), handschuh, kante=1, offen="u", stil="leder")
        for x in (19, 23, 27):
            f.mal(f.rechteck(x, 44, x + 1, 49), 0.65)
    pts = [(AA - 32, y0), (AA - 10, y0)] + ([(AA, y0 + tief)] if spitz else [(AA - 4, y0 + tief), (AA + 4, y0 + tief)]) + \
          [(AA + 10, y0), (AA + 32, y0), (AA + 32, y1), (AA - 32, y1)]
    q = f.poly(pts)
    f.form(q, m, kante=2, verlauf=0.22)
    if zier is not None:
        f.zier(q & ~f.schieb(q, 0, 2) & (f.Y < y0 + 3), zier)
        f.zier(f.rechteck(-1, y1 - 2, 65, y1), zier)
    if nieten is not None:
        for x in (2, 13, 20, 27, 36, 43, 50, 60):
            f.niete(x, y1 - 6, nieten)
    return q


def arm_oben(f, m, zier=None):
    f.form(f.alles(), m, kante=2, offen="lu", verlauf=0.0, ton=0.08)
    if zier is not None:
        f.zier(f.rechteck(0, 7, 16, 9), zier)


# ---- Koerper

def platte_rundum(f, m, y0=0, y1=48, ton=0.0, stil=None, offen="o", kante=2):
    f.form(f.rechteck(-1, y0, f.w + 1, y1), m, kante=kante, offen=offen, stil=stil, verlauf=0.18, ton=ton)


def kuerass(f, m, zier=None, mitte=True, y0=4, y1=30, achse=KV, b=15, ausschnitt=4):
    """Brustplatte in zwei Haelften mit Mittelgrat."""
    q = f.poly((achse - b, y0), (achse - 6, y0), (achse, y0 + ausschnitt), (achse, y1 + 3), (achse - 5, y1 + 1),
               (achse - b + 1, y1 - 4))
    f.sym(q, achse, m, kante=3, relief=1.0, verlauf=0.20, rund=1.0)
    if zier is not None:
        k = f.linie([(achse - b, y0 + 0.5), (achse - 6, y0 + 0.5), (achse, y0 + ausschnitt + 0.5), (achse + 6, y0 + 0.5),
                     (achse + b, y0 + 0.5)], 2.0)
        f.zier(k, zier)


def bauchschienen(f, m, zier=None, y0=28, n=4, hoehe=5, achse=KV, b=13, tief=3):
    for k in reversed(range(n)):
        ya = y0 + k * (hoehe - 0.5)
        q = bogenband(f, achse, b - abs(k - n / 2) * 0.5, ya - 2, ya + hoehe - 1, tief)
        f.form(q, m, kante=2, ton=0.04 - 0.03 * k)
        if zier is not None and k == n - 1:
            f.zier(q & ~f.schieb(q, 0, -2) & (f.Y > ya + 1), zier)


def guertel(f, m, schnalle=None, y0=41, y1=46, achse=KV, nieten=None):
    f.form(f.rechteck(-1, y0, f.w + 1, y1), m, kante=1, verlauf=0.1)
    if nieten is not None:
        for x in range(3, f.w, 8):
            if abs(x - achse) > 6:
                f.niete(x, (y0 + y1) // 2 - 1, nieten)
    if schnalle is not None:
        f.form(f.rechteck(achse - 5, y0 - 1, achse + 5, y1 + 1), schnalle, kante=1, relief=1.4)
        f.form(f.rechteck(achse - 2.6, y0 + 1, achse + 2.6, y1 - 1), m, kante=1, ton=-0.25, schatten=False)
        f.fein(f.rechteck(achse - 1, y0 + 1, achse + 1, y1 - 1), schnalle, 6)


def riemen(f, pts, m, breite=4, schnalle=None, bei=None, nieten=None):
    f.form(f.linie(pts, breite), m, kante=1, verlauf=0.1)
    if schnalle is not None and bei is not None:
        x, y = bei
        f.form(f.rechteck(x - 3, y - 3, x + 3, y + 3), schnalle, kante=1, relief=1.4)
        f.form(f.rechteck(x - 1.2, y - 1.2, x + 1.2, y + 1.2), m, kante=1, ton=-0.3, schatten=False)


def wirbel(f, m, achse=KH, y0=3, n=7, schritt=6, b=3.2, dorn=2.0):
    for i in range(n):
        y = y0 + i * schritt
        q = f.poly((achse - b, y), (achse + b, y), (achse + b + dorn, y + 1.5), (achse + b, y + 3.6), (achse, y + 4.8),
                   (achse - b, y + 3.6), (achse - b - dorn, y + 1.5))
        f.form(q, m, kante=1, relief=1.2, verlauf=0.05)
        f.mal(f.rechteck(achse - 0.5, y + 1, achse + 0.5, y + 3), 0.8)


def umhang(f, m, saum=None, achse=KH, y0=0, y1=48, b=15.5, zipfel=0, falten=5):
    """Stoffbahn auf dem Ruecken mit Falten."""
    q = f.rechteck(achse - b, y0, achse + b, y1) if not zipfel else f.poly(
        [(achse - b, y0), (achse + b, y0)] +
        [(achse + b - 2 * b * i / (2 * zipfel), y1 - (0 if i % 2 else 5)) for i in range(2 * zipfel + 1)])
    f.form(q, m, kante=2, offen="ou" if not zipfel else "o", verlauf=0.25)
    for i in range(falten):
        x = achse - b + (i + 0.5) * 2 * b / falten
        l = f.linie([(x, y0 + 4), (x + (1 if i % 2 else -1) * 1.2, y1)], 1.0) & q
        f.mal(l, 0.72)
        f.mal(f.schieb(l, 1, 0) & q & ~l, 1.16)
    if saum is not None:
        f.zier((q & ~f.schieb(q, 0, -2)) if not zipfel else (q & ~f.schieb(q, 0, -2) & (f.Y > y1 - 10)), saum)
        f.zier(f.rechteck(achse - b, y0, achse - b + 2, y1) & q, saum)
        f.zier(f.rechteck(achse + b - 2, y0, achse + b, y1) & q, saum)
    return q


# ---- Beine

def hose(f, m, y0=0, y1=48, stil=None, ton=0.0):
    f.form(f.rechteck(-1, y0, 65, y1), m, kante=1, offen="ou", stil=stil, verlauf=0.2, ton=ton)


def schenkel(f, m, zier=None, y0=2, y1=20, nieten=None, aussen=True, lagen=1):
    """Oberschenkelplatte ueber vorn und aussen."""
    for k in reversed(range(lagen)):
        h = (y1 - y0) / lagen
        ya = y0 + k * h
        q = bogenband(f, 16, 15, ya - (1 if k else 0), ya + h - 1.5, 2.5)
        f.form(q, m, kante=2, ton=0.03 - 0.04 * k)
        if zier is not None:
            f.zier(q & ~f.schieb(q, 0, -2) & (f.Y > ya + h - 4), zier)
        if nieten is not None:
            f.niete(4, ya + 2, nieten); f.niete(26, ya + 2, nieten)


def knie(f, m, zier=None, y=23, r=6, form="raute", glut=None):
    if form == "raute":
        q = f.poly((AV, y - r), (AV + r, y), (AV, y + r), (AV - r, y))
        f.form(f.rechteck(AV - 8, y - 2.5, AV + 8, y + 2.5), m, kante=1, ton=-0.12)
    elif form == "rund":
        q = f.ellipse(AV, y, r, r * 0.9)
        f.form(f.rechteck(AV - 8, y - 2, AV + 8, y + 2), m, kante=1, ton=-0.12)
    else:
        q = f.poly((AV - r, y - r * 0.8), (AV + r, y - r * 0.8), (AV + r, y + r * 0.2), (AV, y + r * 1.1), (AV - r, y + r * 0.2))
    if zier is not None:
        f.form(f.dick(q, 1), zier, kante=1, relief=1.4)
    f.form(q, m, kante=2, relief=1.0, rund=0.9, ton=0.0)
    if glut is not None:
        f.glut(f.ellipse(AV, y, 1.8, 1.8), glut, 3)


def schienbein(f, m, zier=None, y0=30, y1=48):
    q = f.poly((AV - 7, y0), (AV, y0 - 3), (AV + 7, y0), (AV + 6, y1), (AV - 6, y1))
    f.form(q, m, kante=2, offen="u", rund=1.0)
    f.form(f.rechteck(AV - 0.9, y0, AV + 0.9, y1), m, kante=1, offen="u", ton=0.15, umriss=False, schatten=False)
    if zier is not None:
        f.zier(f.linie([(AV - 7, y0 + 0.5), (AV, y0 - 2.5), (AV + 7, y0 + 0.5)], 2), zier)


def schurz(f, m, saum=None, y1=20, breiten=True):
    """Stoffbahn vorn auf dem Bein."""
    q = f.rechteck(AV - 8, 0, AV + 8, y1)
    f.form(q, m, kante=1, offen="o", verlauf=0.25)
    if saum is not None:
        f.zier(f.rechteck(AV - 8, y1 - 3, AV + 8, y1), saum)


# ---- Stiefel (aeussere Beinebene, Reihen 26 bis 48)

def stiefel(f, m, sohle, zier=None, y0=30, stulpe=None, kappe=None, stulpe_h=4, spitz=0, nieten=None, absatz=True):
    pts = [(-32, y0), (AV - 8, y0), (AV, y0 - spitz), (AV + 8, y0), (96, y0), (96, 49), (-32, 49)]
    q = f.poly(pts) if spitz else f.rechteck(-1, y0, 65, 49)
    f.form(q, m, kante=2, offen="u", verlauf=0.2)
    if stulpe is not None:
        s = q & (f.Y < y0 + stulpe_h) if not spitz else q & ~f.schieb(q, 0, stulpe_h)
        f.form(s, stulpe, kante=1, relief=1.3)
    if kappe is not None:
        k = f.poly((AV - 9, 48), (AV - 9, 43), (AV - 6, 40), (AV + 6, 40), (AV + 9, 43), (AV + 9, 48))
        f.form(k, kappe, kante=2, offen="u", rund=0.8)
        f.form(f.poly((AH - 7, 48), (AH - 6, 42), (AH + 6, 42), (AH + 7, 48)), kappe, kante=2, offen="u", ton=-0.05)
    f.form(f.rechteck(-1, 46, 65, 49), sohle, kante=1, offen="u", umriss=True, schatten=False)
    if zier is not None:
        f.zier(f.rechteck(-1, 44, 65, 46), zier)
    return q


def sohle_flaeche(f, m):
    f.form(f.alles(), m, kante=2)
    for y in (4, 8, 12):
        f.mal(f.rechteck(2, y, 14, y + 1), 0.6)


# ---- Helm

def helmstreifen(samen, bx=40, bz=40, h=40):
    return Flaeche(2 * bx + 2 * bz, h, wrap=True, samen=samen)


def helm_grund(f, m, ton=0.0, stil=None, kante=2):
    f.form(f.alles(), m, kante=kante, offen="o", ton=ton, verlauf=0.2, stil=stil)


def helm_kanten(f, bx=40, bz=40):
    kanten(f, (0, bz, bz + bx, 2 * bz + bx))


class Satz:
    """Grundklasse. Unterklassen malen die Streifen und bauen den Helm."""
    akzent = "#8890a0"
    helm_gui = (18, 205, 0)
    kragen = None        # Werkstoff der Deckflaeche

    def __init__(self, sid, teile, prunk=False):
        self.id = sid
        self.teile = teile
        self.prunk = prunk
        self.samen = int(zufall("satz", sid).integers(1 << 30))
        n = ["GEWOEHNLICH", "UNGEWOEHNLICH", "SELTEN", "EPISCH", "LEGENDAER", "MYTHISCH", "GOETTLICH", "URZEITLICH"]
        self.rang = max([n.index(t["min"]) if t.get("min") in n else 2 for t in teile] or [2])

    def flaechen(self):
        s = self.samen
        self.K = Flaeche(96, 48, True, s + 1)
        self.Ko = Flaeche(32, 16, False, s + 2)
        self.Ku = Flaeche(32, 16, False, s + 3)
        self.A = Flaeche(64, 48, True, s + 4)
        self.Ao = Flaeche(16, 16, False, s + 5)
        self.Au = Flaeche(16, 16, False, s + 6)
        self.H = Flaeche(96, 48, True, s + 7)     # Huefte (innere Koerperebene)
        self.L = Flaeche(64, 48, True, s + 8)     # Bein (innere Ebene)
        self.S = Flaeche(64, 48, True, s + 9)     # Stiefel (aeussere Beinebene)
        self.Su = Flaeche(16, 16, False, s + 10)

    # Unterklassen ueberschreiben diese
    def brust(self):
        pass

    def beine(self):
        pass

    def schuhe(self):
        pass

    def helm(self, m):
        pass

    def zier_brust(self, m):
        pass

    def zier_beine(self, m):
        pass

    def zier_schuhe(self, m):
        pass

    def male(self):
        self.flaechen()
        self.brust()
        self.beine()
        self.schuhe()
        kanten(self.K, (0, 16, 48, 64))
        kanten(self.A, (0, 16, 32, 48))
        kanten(self.H, (0, 16, 48, 64))
        kanten(self.L, (0, 16, 32, 48))
        kanten(self.S, (0, 16, 32, 48))

    # ---- Texturen
    def ebene_aussen(self):
        t = Flaeche(256, 128)
        t.leg(self.S, 0, 80)
        t.leg(self.Su, 32, 64)
        t.leg(self.Ko, 80, 64)
        t.leg(self.Ku, 112, 64)
        t.leg(self.K, 64, 80)
        t.leg(self.Ao, 176, 64)
        t.leg(self.Au, 192, 64)
        t.leg(self.A, 160, 80)
        return t.u8()

    def ebene_beine(self):
        t = Flaeche(256, 128)
        t.leg(self.L, 0, 80)
        t.leg(self.H, 64, 80)
        return t.u8()

    def ebene_kind(self):
        """Kinderwuchs (64x64-Layout, vierfach): Flaechen verkleinert uebernommen."""
        t = np.zeros((256, 256, 4), np.uint8)

        def hol(f, y0, y1, flach):
            return f.u8()[int(y0):int(y1)]

        def klein(a, w, h):
            ys = (np.arange(h) + 0.5) / h * a.shape[0]
            xs = (np.arange(w) + 0.5) / w * a.shape[1]
            return a[ys.astype(int)][:, xs.astype(int)]

        def box(tu, tv, w, h, d, f, y0, y1, oben=None, unten=None, spiegeln=False):
            a = f.u8()[y0:y1]
            n = a.shape[1]
            fb = n // 2 // 4 if n == 64 else 16
            # Breiten im Quellstreifen: rechts, vorn, links, hinten
            q = (16, 16, 16, 16) if n == 64 else (16, 32, 16, 32)
            x = 0
            teile = []
            for b in q:
                teile.append(a[:, x:x + b])
                x += b
            if spiegeln:
                teile = [teile[2][:, ::-1], teile[1][:, ::-1], teile[0][:, ::-1], teile[3][:, ::-1]]
            zx = tu * 4
            for tl, b in zip(teile, (d, w, d, w)):
                t[(tv + d) * 4:(tv + d + h) * 4, zx:zx + b * 4] = klein(tl, b * 4, h * 4)
                zx += b * 4
            if oben is not None:
                t[tv * 4:(tv + d) * 4, (tu + d) * 4:(tu + d + w) * 4] = klein(oben.u8(), w * 4, d * 4)
            if unten is not None:
                t[tv * 4:(tv + d) * 4, (tu + d + w) * 4:(tu + d + 2 * w) * 4] = klein(unten.u8(), w * 4, d * 4)
        box(0, 17, 6, 5, 3, self.K, 0, 48, self.Ko)
        box(0, 36, 6, 2, 3, self.H, 28, 48)
        box(30, 25, 2, 5, 3, self.A, 0, 48, self.Ao, self.Au)
        box(30, 17, 2, 5, 3, self.A, 0, 48, self.Ao, self.Au, spiegeln=True)
        box(18, 17, 3, 4, 3, self.L, 4, 40)
        box(18, 24, 3, 4, 3, self.L, 4, 40, spiegeln=True)
        box(0, 25, 3, 1, 3, self.S, 38, 48, None, self.Su)
        box(0, 29, 3, 1, 3, self.S, 38, 48, None, self.Su, spiegeln=True)
        return t

    # ---- Inventarmodelle
    def _box_aus_streifen(self, m, f, von, bis, y0, y1, oben=None, unten=None, rot=None, um=None, sym=False, ohne=""):
        n = f.w
        b = (16, 16, 16, 16) if n == 64 else (16, 32, 16, 32)
        x = 0
        t = []
        for q in b:
            t.append(f.teil(x, y0, x + q, y1))
            x += q
        bilder = {"east": t[0], "north": t[1], "west": t[2], "south": t[3]}
        if oben is not None:
            bilder["up"] = oben.dreh(kx=True, ky=True)
        if unten is not None:
            bilder["down"] = unten.dreh(kx=True)
        nur = [r for r in bilder if bilder[r].a.any() and r not in ohne.split()]
        return m.kasten(von, bis, M["futter"], nur=nur, bilder=bilder, rot=rot, um=um, sym=sym)

    def modell_brust(self, m):
        oben = Flaeche(32, 16, samen=self.samen)
        oben.leg(self.Ko, 0, 0)
        oben.setz(oben.ellipse(16, 8, 9, 5.5), M["dunkel"].ton(0))
        oben.a[:] = np.where(oben.ellipse(16, 8, 9, 5.5), 1, oben.a)
        self._box_aus_streifen(m, self.K, (3.6, 1, 5.4), (12.4, 14, 10.6), 0, 48, oben=oben, unten=self._dunkel(32, 16))
        # Aermel nur bis zum Ellbogen
        self._box_aus_streifen(m, self.A, (11.4, 6.6, 5.1), (16.0, 14.4, 10.9), 0, 26, oben=self.Ao,
                               unten=self._dunkel(16, 16), rot=(0, 0, -14), um=(12.2, 14, 8), sym=True)
        self.zier_brust(m)

    def modell_beine(self, m):
        self._box_aus_streifen(m, self.H, (3.5, 11, 5.6), (12.5, 16, 10.4), 28, 48, oben=self._dunkel(32, 16))
        self._box_aus_streifen(m, self.L, (8.35, 0.6, 5.8), (12.75, 12.2, 10.2), 0, 44, unten=self._dunkel(16, 16),
                               rot=(0, 0, 5), um=(10.4, 12, 8), sym=True)
        self.zier_beine(m)

    def modell_schuhe(self, m):
        f = self.S
        y0 = 24
        zeilen = np.where(f.a.mean(axis=1) >= 0.6)[0]
        if len(zeilen):
            y0 = int(zeilen[0])
        h = (48 - y0) / 4.0
        r = dict(rot=(0, -8, 0), um=(11, 4, 8))
        # Schaft mit umlaufendem Rand und dunkler Oeffnung
        rand = Flaeche(16, 16, samen=9)
        rr_ = np.repeat(np.repeat(f.rgb[min(47, y0 + 1):min(47, y0 + 1) + 1, 16:32].mean(axis=1, keepdims=True), 16, 0), 16, 1)
        rand.rgb[:], rand.a[:] = rr_, 1
        rand.mal(rand.rechteck(0, 0, 16, 1) | rand.rechteck(0, 0, 1, 16), 1.25)
        rand.mal(rand.rechteck(0, 15, 16, 16) | rand.rechteck(15, 0, 16, 16), 0.7)
        loch = rand.rechteck(2, 2, 14, 14)
        rand.setz(loch, M["dunkel"].ton(1))
        rand.setz(rand.rechteck(2, 2, 14, 4), M["dunkel"].ton(4))
        self._box_aus_streifen(m, f, (8.7, 0, 6.6), (13.3, h * 1.15, 11.2), y0, 48, oben=rand, unten=self.Su, sym=True, **r)
        # Vorderfuss: Zehenkappe aus den unteren Reihen
        v = f.teil(16, 36, 32, 48)
        se = f.teil(4, 36, 16, 48)
        si = f.teil(32, 36, 44, 48)
        ob = f.teil(16, 34, 32, 42)
        m.kasten((8.66, 0, 3.6), (13.34, 3.0, 6.62), M["futter"], nur=("north", "east", "west", "up", "down"),
                 bilder={"north": v, "east": se, "west": si, "up": ob, "down": self.Su.teil(0, 0, 16, 8)}, sym=True, **r)
        self.zier_schuhe(m)

    @staticmethod
    def _dunkel(w, h):
        f = Flaeche(w, h)
        f.setz(f.alles(), M["dunkel"].ton(1))
        f.setz(f.rechteck(0, 0, w, 2), M["dunkel"].ton(3))
        return f


ANZEIGE_HELM = {
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.6, 1.6, 1.6]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "on_shelf": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [60, 180, 0], "translation": [0, 2.5, 1.5], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_lefthand": {"rotation": [60, 180, 0], "translation": [0, 2.5, 1.5], "scale": [0.5, 0.5, 0.5]},
    "firstperson_righthand": {"rotation": [0, 160, 0], "translation": [1, 3, 0], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 200, 0], "translation": [1, 3, 0], "scale": [0.5, 0.5, 0.5]},
}
ANZEIGE_TEIL = {
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "on_shelf": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [70, 180, 0], "translation": [0, 3, 1], "scale": [0.45, 0.45, 0.45]},
    "thirdperson_lefthand": {"rotation": [70, 180, 0], "translation": [0, 3, 1], "scale": [0.45, 0.45, 0.45]},
    "firstperson_righthand": {"rotation": [0, 160, 0], "translation": [1, 3, 0], "scale": [0.45, 0.45, 0.45]},
    "firstperson_lefthand": {"rotation": [0, 200, 0], "translation": [1, 3, 0], "scale": [0.45, 0.45, 0.45]},
}


def anzeige(m, art, rot):
    a = {k: dict(v) for k, v in (ANZEIGE_HELM if art == "HELM" else ANZEIGE_TEIL).items()}
    a["gui"] = gui_anzeige(m, rot)
    return a
