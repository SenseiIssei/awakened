# -*- coding: utf-8 -*-
"""Set-HUD-Rahmen fuer die Client-Mod Awakened Client: je Set eine Tafel 160x56 und eine Leuchtebene.

Feste Aufteilung (der Java-Code zeichnet Text und Fuellung selbst hinein):
  Wappen im Kreis, Mitte (28, 28), Radius 22 (Pixelindex, also Spalten und Zeilen 6 bis 50)
  Titelfeld x 58..154, y 5..16 dunkel und frei (Rand bei x 57/155, y 4/17)
  drei Balkenrinnen x 60..152, y 22..27 / 32..37 / 42..47 mit 1 px Rand, innen frei und dunkel
Grund halbtransparent dunkel (Alpha 170), Rahmen deckend, alles pixelgenau ohne Weichzeichnen.
<set>_glow.png enthaelt nur die leuchtenden Stellen, der Code laesst sie pulsieren.

Aufruf: python -I art/sethud.py          Texturen schreiben
        python -I art/sethud.py --bilder Kontaktbogen art/vorschau/sethud-kontaktbogen.png
"""
import math
import os
import site
import sys

try:
    import numpy as np
except ImportError:
    # Mit python -I fehlt der Benutzerordner, dort liegen numpy und PIL
    sys.path.append(site.getusersitepackages())
    import numpy as np
from PIL import Image, ImageDraw

HIER = os.path.dirname(os.path.abspath(__file__))
ZIEL = os.path.join(os.path.dirname(HIER), "clientmod", "src", "main", "resources", "assets", "awakened_client", "textures", "gui", "sethud")
W, H = 160, 56
CX, CY = 28, 28
YY, XX = np.mgrid[0:H, 0:W]
DX, DY = XX - CX, YY - CY
RAD = np.hypot(DX, DY)
WINKEL = np.degrees(np.arctan2(DY, DX))   # 0 = rechts, 90 = unten

TITEL = (58, 5, 154, 16)
RINNEN = ((60, 22, 152, 27), (60, 32, 152, 37), (60, 42, 152, 47))
BANNER = (44, 1, 158, 52)


def farbe(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float)


def stufe(pal, t):
    p = np.array([farbe(h) for h in pal])
    t = np.clip(np.asarray(t, float), 0, 1) * (len(p) - 1)
    i = np.clip(np.floor(t).astype(int), 0, len(p) - 2)
    f = (t - i)[..., None]
    return p[i] * (1 - f) + p[i + 1] * f


# ---------------------------------------------------------------- Masken

def leer():
    return np.zeros((H, W), bool)


def zeichne(fn):
    """Maske mit PIL zeichnen (ohne Kantenglaettung)."""
    im = Image.new("L", (W, H), 0)
    fn(ImageDraw.Draw(im))
    return np.asarray(im) > 0


def poly(pts):
    return zeichne(lambda d: d.polygon([tuple(p) for p in pts], fill=255))


def sym(halb):
    """Spiegelt eine rechte Haelfte (von oben nach unten) an x = CX zu einem Vieleck."""
    links = [(2 * CX - x, y) for x, y in reversed(halb)]
    return list(halb) + links


def linie(pts, breite=1):
    return zeichne(lambda d: d.line([tuple(p) for p in pts], fill=255, width=breite))


def ellipse(x0, y0, x1, y1):
    return zeichne(lambda d: d.ellipse((x0, y0, x1, y1), fill=255))


def rechteck(x0, y0, x1, y1):
    m = leer()
    m[max(0, y0):y1 + 1, max(0, x0):x1 + 1] = True
    return m


def raute(cx, cy, r):
    return (np.abs(XX - cx) + np.abs(YY - cy)) <= r


def strich(pts, r0, r1, n=40):
    """Kurve (Bezier durch die Punkte) mit Dicke von r0 nach r1."""
    p = np.asarray(pts, float)
    m = leer()
    for i in range(n + 1):
        t = i / n
        q = p.copy()
        while len(q) > 1:
            q = q[:-1] * (1 - t) + q[1:] * t
        r = r0 + (r1 - r0) * t
        m |= (XX - q[0, 0]) ** 2 + (YY - q[0, 1]) ** 2 <= r * r
    return m


def schieben(m, dx, dy):
    out = leer()
    ys, xs = np.where(m)
    xs, ys = xs + dx, ys + dy
    ok = (xs >= 0) & (xs < W) & (ys >= 0) & (ys < H)
    out[ys[ok], xs[ok]] = True
    return out


def weiten(m, n=1, acht=True):
    for _ in range(n):
        o = m.copy()
        o[1:] |= m[:-1]
        o[:-1] |= m[1:]
        o[:, 1:] |= m[:, :-1]
        o[:, :-1] |= m[:, 1:]
        if acht:
            o[1:, 1:] |= m[:-1, :-1]
            o[1:, :-1] |= m[:-1, 1:]
            o[:-1, 1:] |= m[1:, :-1]
            o[:-1, :-1] |= m[1:, 1:]
        m = o
    return m


def tiefe(m, bis=8):
    """Abstand zum Rand der Maske in Pixeln (1 = aeusserster Ring)."""
    t = np.zeros((H, W), int)
    rest = m.copy()
    for k in range(1, bis + 1):
        aussen = weiten(~rest) & rest
        t[aussen] = k
        rest &= ~aussen
    t[rest] = bis + 1
    return t


# ---------------------------------------------------------------- Malgrund

class Tafel:
    def __init__(self):
        self.rgb = np.zeros((H, W, 3))
        self.a = np.zeros((H, W))
        self.g_rgb = np.zeros((H, W, 3))
        self.g_a = np.zeros((H, W))

    def setze(self, m, c, a=255):
        c = np.asarray(c, float)
        if c.ndim == 1:
            self.rgb[m] = c
        else:
            self.rgb[m] = c[m]
        self.a[m] = a

    def glut(self, m, hell, dunkel=None):
        """Leuchtende Stelle: in der Tafel gedaempft, in der Leuchtebene hell."""
        hell = np.asarray(hell, float)
        self.setze(m, dunkel if dunkel is not None else hell * 0.78)
        if hell.ndim == 1:
            self.g_rgb[m] = hell
        else:
            self.g_rgb[m] = hell[m]
        self.g_a[m] = 255

    def form(self, m, pal, umriss=True, glanz=True, schatten=True, u=None):
        """Pixelkunst-Schattierung: dunkler Umriss aussen, Licht von oben links, Schatten unten rechts."""
        if umriss:
            u_m = weiten(m) & ~m
            self.setze(u_m, farbe(u or pal[0]))
        self.setze(m, farbe(pal[2]))
        if schatten:
            unten = m & ~schieben(m, 0, -1) | m & ~schieben(m, -1, 0)
            self.setze(unten, farbe(pal[1]))
        if glanz:
            oben = m & ~schieben(m, 0, 1) | m & ~schieben(m, 1, 0)
            self.setze(oben, farbe(pal[3]))

    def bilder(self):
        a = np.dstack((self.rgb, self.a))
        g = np.dstack((self.g_rgb, self.g_a))
        g[self.g_a == 0] = 0
        return (Image.fromarray(np.clip(np.rint(a), 0, 255).astype(np.uint8), "RGBA"),
                Image.fromarray(np.clip(np.rint(g), 0, 255).astype(np.uint8), "RGBA"))


# ---------------------------------------------------------------- Grundaufbau

def grundform():
    x0, y0, x1, y1 = BANNER
    b = rechteck(x0, y0, x1, y1)
    ecke = leer()    # rechte Ecken abschraegen
    for k in range(4):
        ecke[y0 + k, x1 - (3 - k) + 1: x1 + 1] = True
        ecke[y1 - k, x1 - (3 - k) + 1: x1 + 1] = True
    b &= ~ecke
    scheibe = RAD <= 26.5
    return b | scheibe


class Stil:
    """Farben und Muster je Set."""
    name = ""
    band = ("#000000",) * 5    # Rahmenband
    zier = ("#000000",) * 5    # Zierleisten, Ring
    grund = (0, 0, 0)          # halbtransparenter Grund
    rinne = (6, 5, 8)
    glut = ("#000000",) * 5    # Leuchtfarbe
    umriss = "#000000"

    def bandmuster(self, t, m):
        """Grundfarbe des Bandes in Stufe 3 (Feld); t = Tiefe."""
        return stufe(self.band, 0.55 + 0.0 * XX)

    def wappen(self, T):
        pass

    def zierde(self, T, platte):
        pass


def aufbauen(st):
    T = Tafel()
    platte = grundform()
    t = tiefe(platte)
    # Grund
    T.setze(platte, st.grund, 170)
    # Rahmenband 3 px, dann Zierleiste
    lichtseite = (schieben(~platte, 0, 1) | schieben(~platte, 1, 0) | schieben(~platte, 1, 1))
    aussen1 = platte & (t == 1)
    aussen2 = platte & (t == 2)
    feld = platte & (t == 3)
    leiste = platte & (t == 4)
    T.setze(feld, st.bandmuster(t, feld))
    hell = weiten(lichtseite & aussen1) & aussen2
    T.setze(aussen2, stufe(st.band, 0.3))
    T.setze(hell, stufe(st.band, 0.88))
    T.setze(aussen1, farbe(st.umriss))
    T.setze(leiste, stufe(st.zier, 0.62))
    # Wappenring: Zierring r 19..22 mit Licht oben links, dunkle Fugen
    lichtw = np.cos(np.radians(WINKEL + 135))      # 1 oben links
    ring = (RAD >= 19.5) & (RAD < 21.5)
    T.setze((RAD >= 18.5) & (RAD < 19.5), farbe(st.umriss))
    T.setze(ring, stufe(st.zier, 0.5 + 0.32 * lichtw))
    T.setze(ring & (RAD < 20.5) & (lichtw > 0.2), stufe(st.zier, 0.92))
    T.setze((RAD >= 21.5) & (RAD < 22.5), farbe(st.umriss))
    # Wappengrund: deckend, nach innen etwas heller
    innen = RAD < 18.5
    T.setze(innen, stufe(st.wgrund, 0.18 + 0.35 * np.clip(1 - RAD / 18.5, 0, 1)))
    st.wappen(T)
    spangen(T, st)
    st.zierde(T, platte)
    # Titelfeld und Rinnen zuletzt, damit nichts hineinragt
    x0, y0, x1, y1 = TITEL
    T.setze(rechteck(x0 - 1, y0 - 1, x1 + 1, y1 + 1) & ~rechteck(x0, y0, x1, y1), stufe(st.zier, 0.62))
    T.setze(rechteck(x0, y0, x1, y1), st.titelgrund, 225)
    # Spitze links vor dem Titel
    spitze = poly([(57, 6), (54, 10), (54, 11), (57, 15)]) & ~rechteck(x0, y0, x1, y1)
    T.form(spitze, st.zier, umriss=False)
    for (a0, b0, a1, b1), gy in zip(RINNEN, (24, 34, 44)):
        T.setze(rechteck(a0, b0, a1, b1), stufe(st.band, 0.12))
        T.setze(rechteck(a0, b0, a1, b0), stufe(st.band, 0.05))
        T.setze(rechteck(a0, b1, a1, b1), stufe(st.zier, 0.3))
        T.setze(rechteck(a0 + 1, b0 + 1, a1 - 1, b1 - 1), st.rinne, 235)
        T.g_a[b0:b1 + 1, a0:a1 + 1] = 0
        # Edelstein vor jeder Rinne
        g = (raute(57, gy, 1) | raute(57, gy + 1, 1))
        T.setze(weiten(g, acht=False) & ~g, farbe(st.umriss))
        T.glut(g, stufe(st.glut, 0.75))
        T.glut(g & (YY == gy) & (XX == 57), stufe(st.glut, 1.0))
    T.g_a[y0:y1 + 1, x0:x1 + 1] = 0
    return T


# ---------------------------------------------------------------- Bausteine fuer die Zierde

def stud(T, st, cx, cy, r=1, glut=True):
    g = raute(cx, cy, r)
    T.setze(weiten(g, acht=False) & ~g, farbe(st.umriss))
    if glut:
        T.glut(g, stufe(st.glut, 0.72))
        T.glut(g & (XX == cx) & (YY == cy - (1 if r > 1 else 0)), stufe(st.glut, 1.0))
    else:
        T.form(g, st.zier, umriss=False)


def ringsteine(T, st, winkel=(-90, 0, 90, 180), r=1):
    for w in winkel:
        x = int(round(CX + 20.5 * math.cos(math.radians(w))))
        y = int(round(CY + 20.5 * math.sin(math.radians(w))))
        stud(T, st, x, y, r)


def ecken(T, st, form="kralle"):
    """Eckstuecke oben und unten rechts am Banner: Winkel aus Zierleiste mit Stein und Spitzen."""
    for oben in (True, False):
        sy = 1 if oben else -1
        y0 = 1 if oben else 52

        def Y(k):
            return y0 + sy * k
        arm1 = poly([(143, Y(0)), (155, Y(0)), (158, Y(3)), (158, Y(13)), (156, Y(15)), (155, Y(13)), (155, Y(4)), (154, Y(3)), (145, Y(3))])
        T.setze(weiten(arm1) & ~arm1 & grundform(), farbe(st.umriss))
        T.form(arm1, st.zier, umriss=False)
        T.setze(arm1 & (np.abs(YY - Y(1)) < 0.5) & (XX > 146) & (XX < 154), stufe(st.zier, 0.35))
        stud(T, st, 155, Y(3), 1)
        T.setze((XX == 141) & (YY == Y(1)), stufe(st.zier, 0.6))
        T.setze((XX == 142) & (YY == Y(1)), stufe(st.zier, 0.8))


def spangen(T, st):
    """Spangen zwischen Wappen und Banner, Kronstein oben und unten am Wappen."""
    for y0, sy in ((1, 1), (52, -1)):
        sp = poly([(44, y0), (53, y0), (53, y0 + sy * 3), (44, y0 + sy * 3)]) & ~(RAD < 22.5)
        T.setze(weiten(sp) & ~sp & ~(RAD < 22.5), farbe(st.umriss))
        T.form(sp, st.zier, umriss=False)
        T.setze(sp & (XX % 3 == 0) & (YY == y0 + sy), stufe(st.zier, 0.25))
    for y in (3, 53):
        g = raute(CX, y, 2)
        T.setze(weiten(g) & ~g, farbe(st.umriss))
        T.form(g, st.zier, umriss=False)
        stud(T, st, CX, y, 0)


def unterkante(T, st, motiv, x0=62, x1=150, schritt=8):
    """Reihe kleiner Formen, die unten aus der Tafel ragen (y 50..55)."""
    for i, x in enumerate(range(x0, x1 + 1, schritt)):
        motiv(T, st, x, i)


# ---------------------------------------------------------------- Sets

DR = ("#260306", "#560910", "#9a111b", "#d4242a", "#ff6a55")
GO = ("#4a2c06", "#8f5e10", "#d39a1c", "#ffd24a", "#fff3b0")
JW = ("#003d14", "#008a2c", "#22e05a", "#9effa8", "#f4fff4")


class Drache(Stil):
    name = "drachenkaiser"
    band = DR
    zier = GO
    glut = JW
    umriss = "#140103"
    grund = (24, 3, 6)
    titelgrund = (14, 2, 4)
    wgrund = ("#0a0102", "#1c0306", "#3a060c", "#5a0a12", "#7a1018")

    def bandmuster(self, t, m):
        # Schuppen: versetzte Reihen, oben hell, unten dunkel
        row = (YY // 2)
        fx = (XX + (row % 2) * 2) % 4
        return stufe(self.band, np.where(fx == 0, 0.38, 0.62 + 0.12 * ((YY + row) % 2)))

    def wappen(self, T):
        # Hoerner (gold), hinter dem Kopf
        for s in (1, -1):
            h = strich([(CX + s * 5, 18), (CX + s * 9, 12), (CX + s * 12, 7)], 2.2, 0.6)
            T.form(h, GO)
            h2 = strich([(CX + s * 8, 23), (CX + s * 13, 21), (CX + s * 17, 17)], 1.6, 0.5)
            T.form(h2, GO)
        kopf = poly(sym([(28, 13), (31, 14), (34, 17), (35, 21), (39, 23), (36, 25), (35, 29), (33, 33), (32, 38), (30, 42), (28, 43)]))
        T.form(kopf, DR)
        # Stirnplatte und Nasenruecken heller
        T.setze(poly(sym([(28, 15), (30, 17), (30, 21), (28, 24)])) , stufe(DR, 0.78))
        T.setze(poly(sym([(28, 30), (29, 31), (29, 40), (28, 41)])), stufe(DR, 0.72))
        # Schuppenkerben
        for y in (27, 33):
            T.setze(linie([(24, y), (28, y + 2), (32, y)]), stufe(DR, 0.2))
        # Augen und Stirnjuwel
        for s in (1, -1):
            auge = poly([(CX + s * 2, 26), (CX + s * 6, 23), (CX + s * 6, 25), (CX + s * 3, 27)])
            T.setze(weiten(auge, acht=False) & ~auge & kopf, farbe("#120000"))
            T.glut(auge, stufe(JW, 0.8))
            T.glut(auge & (XX == CX + s * 5) & (YY == 24), stufe(JW, 1.0))
            T.setze((XX == CX + s * 2) & (YY == 40), farbe("#1a0000"))
        jw = raute(28, 19, 2)
        T.setze(weiten(jw, acht=False) & ~jw, farbe(GO[1]))
        T.glut(jw, stufe(JW, 0.75))
        T.glut(raute(28, 18, 0), stufe(JW, 1.0))

    def zierde(self, T, platte):
        ringsteine(T, self, (-90, 0, 90, 180))
        ringsteine(T, self, (-45, 45, 135, 225), r=0)
        ecken(T, self)
        # Mitte rechts: Juwel auf dem Band
        stud(T, self, 157, 28, 1)

        def stachel(T, st, x, i):
            m = poly([(x - 2, 52), (x + 2, 52), (x + 1, 54), (x, 55)]) if i % 2 == 0 else poly([(x - 1, 52), (x + 1, 52), (x, 54)])
            T.form(m, DR, umriss=False)
            T.setze(m & (YY == 52), stufe(GO, 0.6))
        unterkante(T, self, stachel)


WS = ("#6a6050", "#b8ac94", "#e6dfcf", "#f8f4ea", "#ffffff")
LG = ("#5a3806", "#a87212", "#e0ae28", "#ffe07a", "#fff8d6")
LB = ("#0a3a6a", "#2a7ac8", "#6ac6ff", "#c8f0ff", "#ffffff")


class Licht(Stil):
    name = "lichtschwinge"
    band = WS
    zier = LG
    glut = LG
    umriss = "#3a2a10"
    grund = (22, 18, 12)
    titelgrund = (14, 11, 7)
    wgrund = ("#0c0a06", "#1e1a10", "#3a3222", "#5a4e36", "#7a6c4c")

    def bandmuster(self, t, m):
        return stufe(self.band, 0.62 + 0.14 * ((XX // 3 + YY) % 2))

    def wappen(self, T):
        # Strahlen hinter allem
        for w in range(0, 360, 30):
            a = math.radians(w)
            r0, r1 = 6, 17 if w % 60 == 0 else 13
            l = linie([(CX + r0 * math.cos(a), CY + 2 + r0 * math.sin(a)), (CX + r1 * math.cos(a), CY + 2 + r1 * math.sin(a))])
            T.glut(l & (RAD < 18.5), stufe(LG, 0.7), stufe(LG, 0.45))
        # Fluegel: je fuenf Federn, die nach aussen oben faechern
        for s in (1, -1):
            for k, (ex, ey, r) in enumerate(((16, -11, 1.9), (17, -6, 1.9), (17, -1, 1.8), (15, 4, 1.7), (12, 8, 1.5))):
                f = strich([(CX + s * 3, CY + 1), (CX + s * (ex * 0.55), CY + ey * 0.4 - 2), (CX + s * ex, CY + ey)], 2.4, r * 0.55)
                T.form(f, WS, u=LG[1])
            T.setze(strich([(CX + s * 3, CY), (CX + s * 9, CY - 6), (CX + s * 15, CY - 11)], 0.6, 0.4), stufe(LG, 0.7))
        # Heiligenschein oben
        halo = ellipse(19, 9, 37, 15) & ~ellipse(21, 11, 35, 13)
        T.setze(weiten(halo) & ~halo & ~ellipse(21, 11, 35, 13), farbe(LG[0]))
        T.glut(halo, stufe(LG, 0.85))
        T.glut(halo & (YY <= 10), stufe(LG, 1.0))
        # Juwel in der Mitte
        jw = raute(CX, CY + 1, 3)
        T.setze(weiten(jw) & ~jw, farbe(LG[1]))
        T.glut(jw, stufe(LB, 0.6))
        T.glut(raute(CX - 1, CY, 1), stufe(LB, 0.95))

    def zierde(self, T, platte):
        ringsteine(T, self, (-90, 0, 90, 180))
        # kleine Strahlen am Ring (leuchten)
        for w in (-45, 45, 135, 225):
            x = CX + 20.5 * math.cos(math.radians(w))
            y = CY + 20.5 * math.sin(math.radians(w))
            T.glut(raute(int(round(x)), int(round(y)), 0), stufe(LG, 1.0))
        ecken(T, self)
        stud(T, self, 157, 28, 1)

        def feder(T, st, x, i):
            m = strich([(x - 3, 51), (x, 53), (x + 2, 55)], 1.4, 0.5)
            m &= ~rechteck(0, 0, W, 50)
            T.form(m, WS, umriss=False)
            T.setze(m & (YY == 55), stufe(LG, 0.7))
        unterkante(T, self, feder, schritt=6)


MA = ("#55555e", "#9c9ca8", "#d4d4dc", "#eeeef3", "#ffffff")


class Goetter(Stil):
    name = "goetterwacht"
    band = MA
    zier = LG
    glut = ("#0a4a6a", "#2a9ad0", "#6ae0ff", "#c8f6ff", "#ffffff")
    umriss = "#2a1e08"
    grund = (12, 14, 30)
    titelgrund = (8, 9, 20)
    wgrund = ("#05060f", "#0c1028", "#1a2248", "#2a3468", "#3a4888")

    def bandmuster(self, t, m):
        # Marmor: feine graue Adern
        v = np.sin(XX * 0.35 + YY * 1.7 + np.sin(XX * 0.11) * 3.0)
        return stufe(self.band, np.where(np.abs(v) < 0.18, 0.35, 0.7 + 0.08 * ((XX * 7 + YY * 3) % 5 == 0)))

    def wappen(self, T):
        # Sterne im Hintergrund
        for x, y in ((16, 16), (40, 15), (13, 30), (43, 31), (20, 41), (37, 41)):
            T.glut((XX == x) & (YY == y), stufe(self.glut, 0.9))
        # Krone
        zacken = [(17, 33), (17, 22), (21, 27), (23, 18), (26, 24), (28, 12), (30, 24), (33, 18), (35, 27), (39, 22), (39, 33)]
        krone = poly(zacken)
        T.form(krone, LG)
        band = rechteck(17, 33, 39, 37)
        T.form(band, LG)
        T.setze(rechteck(18, 35, 38, 35), stufe(LG, 0.35))
        # Kugeln auf den Zacken
        for x, y in ((17, 21), (23, 17), (28, 11), (33, 17), (39, 21)):
            k = raute(x, y, 1)
            T.setze(weiten(k, acht=False) & ~k, farbe(LG[0]))
            T.glut(k, stufe(LG, 1.0), stufe(LG, 0.85))
        # Steine im Reif und in der Krone
        for x, c in ((22, ("#4a0a2a", "#a0205a", "#ff4a9a", "#ffb0d8", "#fff0f8")), (28, None), (34, ("#4a0a2a", "#a0205a", "#ff4a9a", "#ffb0d8", "#fff0f8"))):
            g = raute(x, 35, 1)
            T.setze(weiten(g, acht=False) & ~g, farbe(LG[0]))
            T.glut(g, stufe(c or self.glut, 0.8))
        g = raute(28, 27, 2)
        T.setze(weiten(g, acht=False) & ~g, farbe(LG[0]))
        T.glut(g, stufe(self.glut, 0.7))
        T.glut(raute(27, 26, 0), stufe(self.glut, 1.0))
        # Lorbeer unter der Krone
        for s in (1, -1):
            for k in range(4):
                x = CX + s * (4 + k * 3)
                b = raute(x, 40 - (k * k) // 3, 1) & ~raute(x + s, 40 - (k * k) // 3 + 1, 0)
                T.form(b, ("#2a1e08",) + LG[1:], umriss=False)

    def zierde(self, T, platte):
        ringsteine(T, self, (-90, 0, 90, 180))
        for w in (-45, 45, 135, 225):
            x = int(round(CX + 20.5 * math.cos(math.radians(w))))
            y = int(round(CY + 20.5 * math.sin(math.radians(w))))
            stud(T, self, x, y, 0, glut=False)
        ecken(T, self)
        stud(T, self, 157, 28, 1)

        def tropfen(T, st, x, i):
            m = poly([(x - 2, 52), (x + 2, 52), (x, 55)]) if i % 2 == 0 else rechteck(x, 52, x, 53)
            T.form(m, LG, umriss=False)
        unterkante(T, self, tropfen)


SI = ("#2e3644", "#717c90", "#b4bdcc", "#e2e8f0", "#ffffff")
BL = ("#0a1e52", "#1a46a8", "#3a82ea", "#8ec6ff", "#e4f4ff")
EIS = ("#0a4a80", "#2a90e0", "#7ad4ff", "#cdf2ff", "#ffffff")


class Bezwinger(Stil):
    name = "kaiserbezwinger"
    band = SI
    zier = BL
    glut = EIS
    umriss = "#0c111c"
    grund = (10, 14, 26)
    titelgrund = (6, 9, 18)
    wgrund = ("#04060c", "#0a1020", "#16223c", "#22345a", "#304878")

    def bandmuster(self, t, m):
        return stufe(self.band, 0.64 + 0.16 * (((XX + YY) % 6) < 1))

    def wappen(self, T):
        # weisser Drachenkopf im Profil, nach links, Maul offen, zwei Hoerner nach hinten
        kopf = poly([(11, 27), (13, 25), (20, 24), (25, 21), (28, 19), (30, 18), (43, 10), (35, 20), (37, 22), (45, 19),
                     (38, 26), (42, 33), (40, 37), (35, 37), (31, 33), (27, 30), (13, 29)])
        kiefer = poly([(27, 30), (31, 33), (29, 36), (24, 35), (15, 33), (13, 32)])
        # Schnitt durch Hals und Hinterkopf, die Teile ein Pixel versetzt
        schnitt = linie([(45, 12), (23, 46)], 3)
        seite = (DX * 34 + DY * 22) > 210
        teile = []
        for m in (kopf, kiefer):
            teile.append(m & ~seite & ~schnitt)
            teile.append(schieben(m & seite & ~schnitt, 1, 1))
        alles = leer()
        for m in teile:
            alles |= m
        T.form(alles, SI, u="#05080e")
        # Schuppen am Hals, Zaehne, Brauen, Nuestern
        for y in (27, 30, 33):
            T.setze(alles & (YY == y) & (XX > 33) & ((XX + y) % 3 == 0), stufe(SI, 0.4))
        for x in (16, 19, 22, 25):
            T.setze((XX == x) & (YY == 30), farbe("#ffffff"))
            T.setze((XX == x - 1) & (YY == 31), stufe(SI, 0.75))
        T.setze(linie([(22, 22), (27, 21)]), stufe(SI, 0.3))
        T.setze((XX == 13) & (YY == 26), stufe(SI, 0.2))
        auge = rechteck(23, 24, 25, 24) | rechteck(24, 25, 25, 25)
        T.setze(weiten(auge, acht=False) & ~auge & alles, farbe("#0a1a3a"))
        T.glut(auge, stufe(EIS, 0.9))
        T.glut((XX == 23) & (YY == 24), stufe(EIS, 1.0))
        T.setze(weiten(schnitt) & ~schnitt & (RAD < 18.5) & ~alles, stufe(BL, 0.4))
        T.glut(schnitt & (RAD < 18.5), stufe(EIS, 0.8))
        T.glut(linie([(44, 13), (24, 45)], 1) & (RAD < 18.5), stufe(EIS, 1.0))

    def zierde(self, T, platte):
        ringsteine(T, self, (-90, 0, 90, 180))
        ringsteine(T, self, (-45, 45, 135, 225), r=0)
        ecken(T, self)
        stud(T, self, 157, 28, 1)

        def klinge(T, st, x, i):
            m = poly([(x - 1, 52), (x + 1, 52), (x + 1, 53), (x - 1, 55)]) if i % 2 == 0 else poly([(x, 52), (x + 1, 52), (x, 54)])
            T.form(m, SI, umriss=False)
        unterkante(T, self, klinge)


SW = ("#030206", "#0c0814", "#1a1030", "#2e1c52", "#4a2e7a")
VI = ("#2a0c4c", "#5a20a8", "#9a54f4", "#caa0ff", "#f2e6ff")


class Schatten(Stil):
    name = "schattenschwur"
    band = SW
    zier = VI
    glut = VI
    umriss = "#000000"
    grund = (10, 6, 18)
    titelgrund = (6, 3, 12)
    wgrund = ("#020104", "#08050f", "#120a24", "#1e1238", "#2c1a50")

    def bandmuster(self, t, m):
        return stufe(self.band, 0.5 + 0.2 * (((XX // 2) + (YY // 2)) % 3 == 0))

    def wappen(self, T):
        # Rauch zu beiden Seiten
        for s in (1, -1):
            for k, (a, b, c) in enumerate((((CX + s * 4, 44), (CX + s * 14, 34), (CX + s * 8, 22)),
                                          ((CX + s * 8, 22), (CX + s * 3, 14), (CX + s * 11, 10)))):
                r = strich([a, b, c], 1.8 - k * 0.6, 0.8 - k * 0.3)
                T.setze(r & (RAD < 18.5), farbe("#3a2462"))
                T.setze(r & (RAD < 18.5) & ~schieben(r, s, 0), farbe("#5a3a8e"))
            T.glut(raute(CX + s * 11, 10, 0) & (RAD < 18.5), stufe(VI, 0.9))
        # Klinge: Spitze oben, schwarz mit violetter Schneide
        klinge = poly([(28, 9), (31, 14), (31, 33), (25, 33), (25, 14)])
        T.form(klinge, ("#000000", "#1a1028", "#2a1c40", "#4a3670", "#6a5096"), u="#000000")
        schneide = klinge & ~schieben(klinge, 1, 0) | klinge & ~schieben(klinge, -1, 0)
        T.glut(schneide, stufe(VI, 0.8))
        T.glut(rechteck(28, 13, 28, 31), stufe(VI, 0.55), stufe(VI, 0.35))
        # Parier mit Stein, Griff, Knauf
        par = poly([(18, 33), (38, 33), (36, 36), (20, 36)])
        T.form(par, VI, u="#000000")
        T.setze(par & (YY == 36), stufe(SW, 0.7))
        g = raute(28, 34, 1)
        T.setze(weiten(g, acht=False) & ~g, farbe("#000000"))
        T.glut(g, stufe(VI, 1.0))
        griff = rechteck(27, 37, 29, 42)
        T.form(griff, SW, u="#000000")
        T.setze(griff & (YY % 2 == 0), stufe(VI, 0.3))
        kn = raute(28, 44, 1)
        T.setze(weiten(kn, acht=False) & ~kn, farbe("#000000"))
        T.glut(kn, stufe(VI, 0.85))

    def zierde(self, T, platte):
        ringsteine(T, self, (-90, 0, 90, 180))
        # Runenpunkte auf dem Ring
        for w in range(-67, 290, 45):
            x = int(round(CX + 20.5 * math.cos(math.radians(w))))
            y = int(round(CY + 20.5 * math.sin(math.radians(w))))
            T.glut((XX == x) & (YY == y), stufe(VI, 0.9))
        ecken(T, self)
        stud(T, self, 157, 28, 1)

        def rauch(T, st, x, i):
            m = strich([(x - 3, 51), (x - 1, 54), (x + 2, 53), (x + 3, 55)], 1.1, 0.5)
            m &= ~rechteck(0, 0, W, 50)
            T.setze(m, stufe(SW, 0.8))
            T.setze(m & ~schieben(m, 0, -1), stufe(SW, 1.0))
            if i % 3 == 1:
                T.glut((XX == x + 3) & (YY == 55), stufe(VI, 0.9))
        unterkante(T, self, rauch, schritt=7)


OB = ("#040202", "#120806", "#22100c", "#381a12", "#52261a")
HO = ("#1e120a", "#46301e", "#6e4a30", "#98704c", "#c49a72")
HB = ("#140a06", "#5a3c26", "#94704c", "#c8a47a", "#ecd2a8")
LA = ("#5a1000", "#b02a00", "#ff5a10", "#ffa040", "#ffe2a0")


class Hoelle(Stil):
    name = "hoellenfuerst"
    band = OB
    zier = HO
    glut = LA
    umriss = "#000000"
    grund = (18, 6, 4)
    titelgrund = (10, 3, 2)
    wgrund = ("#030101", "#0e0403", "#200805", "#360e08", "#4e160a")

    def bandmuster(self, t, m):
        return stufe(self.band, 0.55 + 0.15 * (((XX * 3 + YY * 5) % 7) < 2))

    def wappen(self, T):
        # Glut unten im Wappen
        for x, y in ((20, 43), (25, 45), (33, 44), (37, 41), (16, 38), (40, 36)):
            T.glut((XX == x) & (YY == y), stufe(LA, 0.9))
        # Zwei Daemonenhoerner, nach aussen und oben geschwungen
        for s in (1, -1):
            h = strich([(CX + s * 4, 33), (CX + s * 15, 31), (CX + s * 16, 18), (CX + s * 10, 9)], 3.6, 0.6, 60)
            T.form(h, HB, u="#000000")
            # Rillen quer zum Horn
            for t0 in (0.3, 0.45, 0.6, 0.75):
                p = np.array([(CX + s * 4, 33), (CX + s * 15, 31), (CX + s * 16, 18), (CX + s * 10, 9)], float)
                q = p.copy()
                while len(q) > 1:
                    q = q[:-1] * (1 - t0) + q[1:] * t0
                T.setze(h & (np.hypot(XX - q[0, 0], YY - q[0, 1]) < 3.6 - 3 * t0) & (np.abs((XX - q[0, 0]) * 0.3 + (YY - q[0, 1])) < 0.6), stufe(HB, 0.22))
            spitze = h & (np.hypot(XX - (CX + s * 10), YY - 9) < 2.2)
            T.glut(spitze, stufe(LA, 0.9))
        # Stirnstein mit Flammenzunge
        fl = poly([(28, 17), (30, 22), (31, 26), (28, 29), (25, 26), (26, 22)])
        T.glut(fl, stufe(LA, 0.7), stufe(LA, 0.5))
        T.glut(poly([(28, 21), (29, 25), (28, 27), (27, 25)]), stufe(LA, 1.0))
        g = raute(28, 32, 3)
        T.setze(weiten(g) & ~g, farbe("#000000"))
        T.form(g, OB, umriss=False)
        T.glut(raute(28, 32, 1), stufe(LA, 0.95))

    def zierde(self, T, platte):
        ringsteine(T, self, (-90, 0, 90, 180))
        ecken(T, self)
        stud(T, self, 157, 28, 1)
        # Lavarisse im Band
        for pts in (((70, 2), (74, 3), (78, 2)), ((104, 3), (109, 2), (113, 3)), ((132, 2), (136, 3)), ((88, 51), (93, 50), (97, 51)), ((120, 50), (125, 51))):
            T.glut(linie(pts) & grundform(), stufe(LA, 0.85))
        for w in (-130, -50, 50, 130):
            x = int(round(CX + 24.5 * math.cos(math.radians(w))))
            y = int(round(CY + 24.5 * math.sin(math.radians(w))))
            T.glut((XX == x) & (YY == y), stufe(LA, 0.9))

        def zahn(T, st, x, i):
            if i % 2 == 0:
                m = poly([(x - 1, 52), (x + 1, 52), (x, 55)])
                T.form(m, OB, umriss=False)
                T.setze(m & (YY == 52), stufe(HO, 0.5))
            else:
                T.glut(rechteck(x, 53, x, 54), stufe(LA, 0.85))
                T.glut((XX == x) & (YY == 55), stufe(LA, 1.0))
        unterkante(T, self, zahn, schritt=5)


SETS = (Drache, Licht, Goetter, Bezwinger, Schatten, Hoelle)


def bauen():
    os.makedirs(ZIEL, exist_ok=True)
    fertig = {}
    for cls in SETS:
        st = cls()
        T = aufbauen(st)
        a, g = T.bilder()
        a.save(os.path.join(ZIEL, st.name + ".png"))
        g.save(os.path.join(ZIEL, st.name + "_glow.png"))
        fertig[st.name] = (a, g)
    pruefen(fertig)
    return fertig


def pruefen(fertig):
    """Titelfeld und Rinnen innen frei und dunkel, Groesse, Leuchtebene nicht in den freien Feldern."""
    for name, (a, g) in fertig.items():
        assert a.size == (W, H) and g.size == (W, H), name
        A, G = np.asarray(a).astype(int), np.asarray(g).astype(int)
        x0, y0, x1, y1 = TITEL
        felder = [(x0, y0, x1, y1)] + [(a0 + 1, b0 + 1, a1 - 1, b1 - 1) for a0, b0, a1, b1 in RINNEN]
        for fx0, fy0, fx1, fy1 in felder:
            f = A[fy0:fy1 + 1, fx0:fx1 + 1]
            assert (f[..., :3].max(axis=2) <= 40).all() and (f[..., 3] >= 200).all(), (name, fx0, fy0)
            assert len(np.unique(f.reshape(-1, 4), axis=0)) == 1, (name, "Feld nicht einheitlich", fx0, fy0)
            assert (G[fy0:fy1 + 1, fx0:fx1 + 1, 3] == 0).all(), (name, "Leuchten im Feld")
        for a0, b0, a1, b1 in RINNEN:
            rand = np.concatenate((A[b0, a0:a1 + 1], A[b1, a0:a1 + 1], A[b0:b1 + 1, a0], A[b0:b1 + 1, a1]))
            assert (rand[:, 3] == 255).all(), (name, "Rinnenrand")
        assert set(np.unique(A[..., 3])) <= {0, 170, 225, 235, 255}, (name, np.unique(A[..., 3]))


def vorschau(fertig):
    """Alle sechs doppelt gross auf Spielszenen-Grau: links roh, rechts mit Leuchten, Beispieltext und Fuellung."""
    from PIL import ImageFont
    z = 2
    rand = 16
    bw, bh = W * z, H * z
    bild = Image.new("RGBA", (rand * 3 + bw * 2, rand + (bh + rand) * len(fertig)), (0, 0, 0, 255))
    # Spielszene: grauer Himmel, unten etwas dunkler, grobe Bloecke
    r = np.random.default_rng(3)
    hh, ww = bild.size[1], bild.size[0]
    g = np.linspace(128, 96, hh)[:, None] * np.ones((1, ww))
    blk = np.kron(r.integers(-6, 7, (hh // 16 + 1, ww // 16 + 1)), np.ones((16, 16)))[:hh, :ww]
    g = np.clip(g + blk, 0, 255)
    bild = Image.fromarray(np.dstack([g, g, g * 1.02, np.full_like(g, 255)]).astype(np.uint8), "RGBA")
    try:
        schrift = ImageFont.truetype("consola.ttf", 9)
    except OSError:
        schrift = ImageFont.load_default()
    titel = {"drachenkaiser": "Drachenkaiser", "lichtschwinge": "Lichtschwinge", "goetterwacht": "Goetterwacht",
             "kaiserbezwinger": "Kaiserbezwinger", "schattenschwur": "Schattenschwur", "hoellenfuerst": "Hoellenfuerst"}
    fuell = {"drachenkaiser": (212, 36, 42), "lichtschwinge": (255, 224, 122), "goetterwacht": (106, 224, 255),
             "kaiserbezwinger": (122, 212, 255), "schattenschwur": (154, 84, 244), "hoellenfuerst": (255, 90, 16)}
    for i, (name, (a, gl)) in enumerate(fertig.items()):
        y = rand + i * (bh + rand)
        bild.alpha_composite(a.resize((bw, bh), Image.NEAREST), (rand, y))
        b = a.copy()
        d = ImageDraw.Draw(b)
        d.text((60, 5), titel[name], font=schrift, fill=(255, 255, 255, 255))
        for k, (a0, b0, a1, b1) in enumerate(RINNEN):
            f = (0.8, 0.55, 0.3)[k]
            c = fuell[name] if k == 0 else ((90, 220, 90) if k == 1 else (90, 160, 255))
            d.rectangle((a0 + 1, b0 + 1, a0 + 1 + int((a1 - a0 - 2) * f), b1 - 1), fill=c + (255,))
            d.rectangle((a0 + 1, b0 + 1, a0 + 1 + int((a1 - a0 - 2) * f), b0 + 1), fill=tuple(min(255, v + 60) for v in c) + (255,))
        b.alpha_composite(gl)
        bild.alpha_composite(b.resize((bw, bh), Image.NEAREST), (rand * 2 + bw, y))
    os.makedirs(os.path.join(HIER, "vorschau"), exist_ok=True)
    bild.convert("RGB").save(os.path.join(HIER, "vorschau", "sethud-kontaktbogen.png"))


if __name__ == "__main__":
    f = bauen()
    print("geschrieben:", ", ".join(sorted(f)), "nach", ZIEL)
    if "--bilder" in sys.argv:
        vorschau(f)
