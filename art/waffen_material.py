"""Materialien, Farbrampen je Reich und animierte Leuchttexturen."""
import copy
import math

import numpy as np

from waffen_kern import rauschen, streu, zellen, saat, abstand


def hexfarbe(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=float)


class Rampe:
    def __init__(self, *farben):
        self.f = np.array([hexfarbe(x) for x in farben])

    def __call__(self, t, stufen=3):
        n = len(self.f) - 1
        x = np.clip(t, 0, 1) * n
        if stufen:
            x = np.round(x * stufen) / stufen
        i = np.minimum(x.astype(int), n - 1)
        w = (x - i)[:, None]
        return self.f[i] * (1 - w) + self.f[i + 1] * w


def R(text):
    return Rampe(*text.split())


# ---------------------------------------------------------------- Rampen (dunkel nach hell)

STAHL = R("#14181f #2a313b #475260 #6d7a89 #9aa7b4 #c8d2db #eef4f9")
DUNKELSTAHL = R("#0b0d12 #181c24 #2a303b #414a58 #626d7c #8c98a6 #bcc6d0")
EISEN = R("#15120f #2b2723 #474039 #686057 #8d857a #b5ada2 #dcd6cc")
LEDER = R("#140904 #2a140a #482511 #6a3a1b #8e5528 #b3773e #d49d5f")
LEDER_ROT = R("#140406 #2c080c #4d1016 #721a20 #98302f #bd5446 #dd8468")
LEDER_BLAU = R("#060a18 #0d1730 #17274e #243c72 #385a99 #5a82bf #8fb3e0")
LEDER_DUNKEL = R("#070608 #120f14 #201a22 #332a35 #4b3f4d #6a5c6b #8f808f")
HOLZ = R("#170c05 #2e1a0b #4a2d15 #6b4521 #8d6132 #b18449 #d2aa70")
HOLZ_DUNKEL = R("#0c0706 #1b100c #2e1d15 #452d20 #61432f #826047 #a88766")
HOLZ_BLEICH = R("#2c241b #4d4131 #73644d #998a6e #bcae91 #dad0b7 #f2ecda")
GOLD = R("#3a1d04 #6b3c07 #a3680f #d3981f #f2c443 #ffe588 #fffbd6")
MESSING = R("#1e0f05 #40230b #6d4214 #9d6820 #c99235 #ecbf62 #ffe9ab")
KUPFER = R("#210a05 #46180c #763018 #a84f29 #d27a46 #efab78 #ffd9b5")
SILBER = R("#232a36 #414b5a #66727f #929eab #bcc7d1 #e0e8ee #ffffff")
KNOCHEN = R("#2a2015 #54442c #80694a #ab946c #d0bd93 #ebdfbd #fffaea")

HUELLE = R("#070a13 #101727 #1b273d #2b3c58 #43597a #6b86a8 #a6c0dc")
HUELLE_HELL = R("#1c2635 #34435a #55698a #8098b6 #adc2d8 #d5e4f1 #ffffff")
PLASMA = R("#04103c #0a2a86 #1256d6 #2b93ff #72c8ff #c4ecff #ffffff")
TUERKIS = R("#04181f #093239 #105658 #1b817a #39b09c #7fdcc2 #d2fbe9")
KORALLE = R("#3b0a1b #6a1730 #a22c46 #d7545f #f58a82 #ffbfae #ffeadd")
MUSCHEL = R("#4a3340 #7b5a64 #ab8788 #d4b5ac #efd9cb #fdf0e6 #ffffff")
PERLE = R("#7d7f9c #a5a9c0 #c8cbdb #e2e3ec #f3f1f4 #fffaf6 #ffffff")
TANG = R("#06140d #0e2a18 #1a4725 #2c6a32 #4b9144 #7fb861 #bde093")
GLUT = R("#2c0802 #6b1703 #b93606 #f26a0e #ffa52c #ffd978 #fff8dc")
SCHWARZEISEN = R("#070508 #110d13 #1f1921 #322a35 #4b414e #6f6371 #a3969f")
RUBIN = R("#1e0107 #4b0412 #83081f #c01432 #ee3a4d #ff8480 #ffd9cf")
SANDSTEIN = R("#3c2a17 #634828 #8d6b40 #b4925f #d6b985 #efdbae #fff5d8")
LAPIS = R("#060b2c #0d1a57 #16318c #2451c0 #4b7ee6 #8db3fa #d9e7ff")
SCHROTT = R("#15100d #2c221b #4a3a2e #6c5947 #8f7d69 #b5a591 #dcd1c1")
ROST = R("#260b04 #4b1a08 #78300f #a34c1a #c8702f #e49b57 #f6c893")
GRUENGLUT = R("#0b2403 #1f4d06 #40850c #73c41c #b1ee48 #dfff94 #fbffe0")
CHITIN_SP = R("#08050d #130c1d #231734 #392652 #573d78 #8163a6 #b99ad6")
SMARAGD = R("#002a0e #00561e #009a38 #16d65a #6cff9a #c4ffd4 #f4fff6")
GIFT = R("#0a2205 #1c4a08 #37800e #62bb1c #9ae53f #cfff85 #f7ffdb")
SEIDE = R("#544f60 #7d788c #a6a2b3 #cac7d3 #e5e3ea #f7f5f9 #ffffff")
GRABEISEN = R("#080c0c #141b1b #232e2e #394848 #566968 #81958f #b7c7bf")
GEIST = R("#02241f #06514a #0d8a78 #22c3a3 #66eccb #b5fde6 #f4fffb")
EISKRISTALL = R("#0c2a5c #164c92 #2478c6 #49a7e8 #86d0f8 #c4ecff #ffffff")
CHITIN_IN = R("#080405 #180a09 #2e130d #4a2110 #70391a #a3632a #e0a857")
BERNSTEIN = R("#3a1302 #712b04 #ae5207 #e38513 #ffb638 #ffdf7d #fff7d4")
OBSIDIAN = R("#050307 #0c080e #17101a #261a27 #3b2a38 #5c454f #8d727a")
LAVA = R("#330502 #7a1103 #c83306 #fb6c0c #ffa52a #ffdc70 #fff9d8")
LEERE = R("#030208 #090516 #130a2b #221349 #3b2175 #6340ad #9f7be0")
RISS = R("#2a0553 #5a0f9c #9326de #c65bff #e69bff #f7d2ff #ffffff")
STEIN = R("#17191c #2b2f33 #444a50 #636a71 #878e95 #aeb4ba #d8dcdf")
PAPIER = R("#4b3519 #7a5b30 #a98650 #cfae76 #e8cf9f #f7e8c6 #fffaea")
WACHS = R("#6b4a24 #9a7443 #c5a06a #e0c593 #f2e1ba #fcf3d9 #ffffff")
MOND = R("#1a2140 #333e68 #5a6895 #8c9bc2 #bcc9e4 #e3ebf8 #ffffff")
STURM = R("#0f1a2c #1d3252 #305280 #4b7cb0 #79a9d6 #b4d7f2 #f0fbff")
STOFF_ROT = R("#1f0408 #430911 #6f131c #9c242a #c5453f #e2786a #f7b9a6")
STOFF_LILA = R("#12061f #28103f #441e66 #653392 #8b56ba #b588dc #dfc3f5")
STOFF_GRUEN = R("#06150c #0e2c18 #1b4a28 #2f6d3c #519558 #86bd81 #c3e2b6")
BLATT = R("#06200a #0e3d12 #1c6220 #358c33 #5fb852 #9bdc83 #dcf8c4")
FLEISCH = R("#210509 #460c14 #741b22 #a13436 #c85e56 #e69384 #f9cdbd")
TINTE = R("#020308 #060a16 #0c1428 #152240 #22365e #385486 #5f82b5")
PILZHUT = R("#1d0714 #42102a #741f3c #a8374a #d65c56 #f29377 #ffd3b0")
PILZSTIEL = R("#3c3140 #65566a #928293 #bcacb3 #ddd0cc #f3eae0 #ffffff")
MYZEL = R("#1a1522 #332a40 #564a66 #82758f #b0a5b6 #dad2d8 #f8f4f4")
SPORE = R("#05261f #0a4d3c #12866050 #25c38c #7af0b0 #c8ffd0 #fbfff0".replace("12866050", "128660"))
ROSE = R("#24040f #520a22 #8d1538 #c62a54 #ee5c7e #ff9fb0 #ffe2e4")
GRUENGLAS = R("#06251c #0c4632 #166e4c #2c9c6c #5cc794 #a2e8bf #e9fff2")
RANKE = R("#070f06 #10220d #1d3d15 #325c20 #518034 #7fa855 #b8d18a")
KETTEN = R("#0a0c10 #171b22 #2a303a #444d5a #68737f #95a0aa #ccd4da")
SEELE = R("#03142e #062f63 #0c57a3 #2290de #62c8ff #b8ecff #f6feff")
ROTSAND = R("#2d0f08 #561f10 #87381b #b7572b #db8044 #f2b077 #ffe0b6")
SEIDENTUCH = R("#0c1430 #16265a #24408c #3c66bd #6a97de #a5c6f2 #e2effc")
SPIEGELGLAS = R("#20303f #3b566b #61869d #8fb4c6 #bddae4 #e4f5f8 #ffffff")
PORZELLAN = R("#6c5a66 #96828c #c2b0b4 #e2d6d4 #f5eeea #fdfaf7 #ffffff")
ROTWEISS = R("#3a0408 #6f0a12 #a81420 #d82a30 #f05a52 #ff9486 #ffd0c4")
WALFLEISCH = R("#1c0611 #3c0f22 #681f38 #96384f #c05f6c #e2939a #f8cdcb")
WALHAUT = R("#070d16 #101d2c #1e3145 #304a61 #4a6880 #7290a4 #abc4d0")
BIOLUM = R("#021a2c #053b5c #07709a #0bb0c8 #4cecdc #b4fff0 #f8fffc")
WOLKE = R("#4d6384 #7590b2 #a2bbd6 #c9dcec #e6f1f8 #f8fcff #ffffff")
SEGEL = R("#4a3d2a #7b6a4c #aa977 4 #d3c29e #ece1c4 #f9f3e0 #ffffff".replace("977 4", "9774"))
GLAS = R("#2c4c58 #4b7480 #729da6 #9cc3c8 #c4e0e2 #e4f4f4 #ffffff")


# ---------------------------------------------------------------- Muster (geben Helligkeitsversatz)

def _zelle(u, f=1.0):
    f = f * min(1.0, 2.2 / u.dichte)
    g = np.floor(u.L * u.dichte * f + 1e-6).astype(np.int64)
    g[:, 2] = np.floor(np.abs(u.L[:, 2]) * u.dichte * f + 1e-6)
    return g


def _sym(q):
    q = q.copy()
    q[:, 2] = np.abs(q[:, 2])
    return q


def koernung(amp):
    def f(u):
        g = _zelle(u)
        return (streu(g[:, 0], g[:, 1], g[:, 2], u.seed) - 0.5) * 2 * amp
    return f


def wolken(amp, skala=3.0, s=11):
    def f(u):
        return (rauschen(_sym(u.Q), skala, s) - 0.5) * 2 * amp
    return f


def buerste(amp, streck=5.0):
    def f(u):
        g = _zelle(u)
        g[:, u.lang] = np.floor(u.L[:, u.lang] * u.dichte / streck)
        return (streu(g[:, 0], g[:, 1], g[:, 2], u.seed) - 0.5) * 2 * amp
    return f


def glanz(amp=0.16, periode=7.0, breite=0.16, schief=1.0, phase=0.0):
    """Schraege Glanzstreifen ueber die ganze Form."""
    def f(u):
        w = ((u.Q[:, 1] + schief * u.Q[:, 0]) / periode + phase + streu(u.kasten.seed % 3, 1, 1)) % 1.0
        return np.where(w < breite, amp, np.where((w > breite + 0.07) & (w < breite + 0.13), amp * 0.6, 0.0))
    return f


def maserung(amp=0.13, periode=1.1):
    def f(u):
        q = _sym(u.L)
        st = q.copy()
        st[:, u.lang] *= 0.16
        n = rauschen(st + streu(u.seed % 97, 3, 5) * 9, periode, 5)
        g = np.sin(n * 19)
        return g * amp
    return f


def wickel(periode=2.2, tief=0.24, kreuz=False):
    """Schraeg gewickelter Griff; die Baender laufen um alle vier Seiten."""
    def f(u):
        a = u.lang
        o = [x for x in range(3) if x != a]
        hx, hz = u.h[o[0]], u.h[o[1]]
        x, z = u.L[:, o[0]], u.L[:, o[1]]
        if u.achse == a:
            return np.full(len(x), -0.12)
        if u.achse == o[1]:
            phi = np.where(u.L[:, o[1]] > 0, x + hx, 2 * hx + 2 * hz + hx - x)
        else:
            phi = np.where(u.L[:, o[0]] > 0, 2 * hx + hz - z, 4 * hx + 2 * hz + z + hz)
        um = 4 * (hx + hz)
        y = u.L[:, a]
        w = ((y + phi / um * periode * 1.0) / periode) % 1.0
        r = np.where(w < 0.24, -tief, np.where(w < 0.5, tief * 0.55, np.where(w > 0.82, -tief * 0.35, 0.0)))
        if kreuz:
            w2 = ((y - phi / um * periode) / periode + 0.37) % 1.0
            r = np.where(w2 < 0.2, -tief * 0.8, r)
        return r
    return f


def ringe(periode=1.5, tief=0.2, dunkel=0.3):
    """Querrillen entlang der langen Achse."""
    def f(u):
        w = (u.L[:, u.lang] / periode + 0.25) % 1.0
        return np.where(w < dunkel, -tief, np.where(w < dunkel + 0.25, tief * 0.5, 0))
    return f


def facetten(amp=0.2, skala=2.2, s=3, streck=1.0):
    def f(u):
        q = _sym(u.Q)
        q[:, 1] = q[:, 1] * streck
        d1, d2, nr = zellen(q, skala, s)
        return (nr - 0.5) * 2 * amp + np.where(d2 - d1 < 0.1, amp * 0.8, 0)
    return f


def poren(tief=0.3, skala=1.3, gross=0.28, s=9):
    def f(u):
        d1, d2, nr = zellen(_sym(u.Q), skala, s)
        return np.where((d1 < gross) & (nr > 0.35), -tief, np.where((d1 < gross + 0.14) & (nr > 0.35), tief * 0.35, 0))
    return f


def schichten(amp=0.14, periode=1.6, welle=0.5):
    def f(u):
        n = rauschen(_sym(u.Q), 2.6, 4)
        w = u.Q[:, 1] / periode + n * welle * 2
        return (streu(np.floor(w), 0, 0, 7) - 0.5) * 2 * amp
    return f


def nieten(abst=3.0, tief=0.28):
    def f(u):
        s = max(2, int(round(abst * u.dichte)))
        if u.nw < 4 or u.nh < 4:
            return np.zeros(len(u.i))
        ei = (u.i % s == 1) | (u.i == u.nw - 2)
        ej = (u.j % s == 1) | (u.j == u.nh - 2)
        rand = (u.i == 1) | (u.i == u.nw - 2) | (u.j == 1) | (u.j == u.nh - 2)
        p = ei & ej & rand
        u_ = np.zeros(len(u.i))
        u_[p] = tief
        q = (np.roll(p.reshape(u.nh, u.nw), 1, 0)).ravel()
        u_[q & ~p] = -tief
        return u_
    return f


def paneel(px=4.0, py=5.0, tief=0.22, s=21):
    """Versetzte Plattenfugen."""
    def f(u):
        x = u.Q[:, 0] if u.achse != 0 else u.Q[:, 2]
        y = u.Q[:, 1] if u.achse != 1 else u.Q[:, 2]
        zeile = np.floor(y / py)
        xo = x + streu(zeile, 1, 2, s) * px
        fx, fy = (xo / px) % 1.0, (y / py) % 1.0
        fuge = (fx < 0.5 / (px * u.dichte) * 2) | (fy < 0.5 / (py * u.dichte) * 2)
        ton = (streu(np.floor(xo / px), zeile, 3, s) - 0.5) * 0.16
        return np.where(fuge, -tief, ton)
    return f


def woelbung(amp=0.25):
    """Runde Schattierung quer zur langen Achse, wie bei einem Rohr."""
    def f(u):
        o = [a for a in range(3) if a != u.achse and a != u.lang]
        if not o or u.achse == u.lang:
            return np.zeros(len(u.i))
        a = o[0]
        x = u.L[:, a] / max(u.h[a], 1e-6)
        return amp * (0.45 - (x + 0.25) ** 2 * 0.8)
    return f


def laengs(amp=0.25, hell_oben=True):
    def f(u):
        x = u.L[:, u.lang] / max(u.h[u.lang], 1e-6)
        return amp * (x if hell_oben else -x)
    return f


def verlauf(y0, y1, von, bis):
    def f(u):
        t = np.clip((u.Q[:, 1] - y0) / (y1 - y0), 0, 1)
        return von + (bis - von) * t
    return f


def borsten(amp=0.2):
    def f(u):
        g = _zelle(u)
        n = streu(g[:, 0], np.floor(u.L[:, 1] * u.dichte / 2), g[:, 2], u.seed)
        return np.where(n > 0.82, amp, np.where(n < 0.12, -amp, 0))
    return f


def rippen(periode=1.2, tief=0.22, achse=1):
    def f(u):
        w = (u.Q[:, achse] / periode) % 1.0
        return np.where(w < 0.28, -tief, np.where(w < 0.55, tief * 0.4, 0))
    return f


def faecher(x0, y0, zahl=9, tief=0.22, winkel=160):
    """Strahlen von einem Punkt aus, fuer Muscheln und Sonnen."""
    def f(u):
        w = np.degrees(np.arctan2(u.Q[:, 0] - x0, u.Q[:, 1] - y0))
        k = (w / winkel * zahl + 0.5) % 1.0
        return np.where(k < 0.22, -tief, np.where((k > 0.4) & (k < 0.7), tief * 0.55, 0))
    return f


def bogenringe(x0, y0, periode=1.6, tief=0.14):
    def f(u):
        r = np.hypot(u.Q[:, 0] - x0, u.Q[:, 1] - y0)
        return np.where((r / periode) % 1.0 < 0.25, -tief, 0.0)
    return f


# ---------------------------------------------------------------- Farbauftraege

def flecken(rampe, schwelle=0.6, skala=2.4, s=31, dt=0.0, korn=0.25):
    """Zweites Material in Flecken (Rost, Patina, Moos)."""
    def f(u, rgb, t):
        n = rauschen(_sym(u.Q), skala, s) * (1 - korn)
        g = _zelle(u)
        n = n + korn * streu(g[:, 0], g[:, 1], g[:, 2], u.seed + 5)
        m = n > schwelle
        rgb[m] = rampe(t[m] + dt)
        return rgb
    return f


def adern(rampe, skala=2.6, breite=0.09, s=17, t0=0.75, hof=None, streck=1.0):
    """Leuchtende Risse entlang der Zellgrenzen."""
    def f(u, rgb, t):
        q = _sym(u.Q)
        q[:, 1] = q[:, 1] * streck
        q = q + (rauschen(q, 1.4, 3)[:, None] - 0.5) * 0.8
        d1, d2, nr = zellen(q, skala, s)
        e = d2 - d1
        if hof:
            m = e < breite * 2.3
            rgb[m] = hof(np.full(m.sum(), 0.28) + t[m] * 0.3)
        m = e < breite
        rgb[m] = rampe(t0 - e[m] / breite * 0.35)
        return rgb
    return f


def funkeln(farbe, menge=0.03, s=41):
    c = hexfarbe(farbe)

    def f(u, rgb, t):
        g = _zelle(u)
        m = streu(g[:, 0], g[:, 1], g[:, 2], u.seed + s) < menge
        rgb[m] = rgb[m] * 0.15 + c * 0.85
        return rgb
    return f


def punkte(farbe, skala=1.8, gross=0.3, s=61):
    """Helle runde Tupfen, zum Beispiel auf Pilzhueten."""
    c = hexfarbe(farbe)

    def f(u, rgb, t):
        d1, d2, nr = zellen(_sym(u.Q), skala, s)
        m = (d1 < gross) & (nr > 0.3)
        rgb[m] = c * (0.72 + 0.4 * np.clip(t[m], 0, 0.7))[:, None]
        return np.clip(rgb, 0, 255)
    return f


def schiller(staerke=26, skala=2.2):
    """Perlmutt: Farbton wandert zwischen Rosa, Tuerkis und Gelb."""
    def f(u, rgb, t):
        n = rauschen(_sym(u.Q), skala, 77) * 6.28 + u.Q[:, 1] * 0.5
        v = np.column_stack([np.sin(n), np.sin(n + 2.1), np.sin(n + 4.2)])
        return np.clip(rgb + v * staerke, 0, 255)
    return f


def mischung(rampe, y0, y1, korn=0.25, achse=1):
    """Uebergang in eine zweite Rampe entlang einer Achse, gekoernt."""
    def f(u, rgb, t):
        w = np.clip((u.Q[:, achse] - y0) / (y1 - y0), 0, 1)
        g = _zelle(u)
        w = np.clip(w + (streu(g[:, 0], g[:, 1], g[:, 2], u.seed + 9) - 0.5) * korn, 0, 1)[:, None]
        w = np.round(w * 5) / 5
        return rgb * (1 - w) + rampe(t) * w
    return f


def rahmen(rampe, abst=0, dicke=1, dt=0.12, mind=5):
    """Eingelegter Rahmen auf jeder Flaeche."""
    def f(u, rgb, t):
        if u.nw < mind or u.nh < mind:
            return rgb
        r = np.minimum(np.minimum(u.i, u.nw - 1 - u.i), np.minimum(u.j, u.nh - 1 - u.j))
        m = (r >= abst) & (r < abst + dicke)
        rgb[m] = rampe(t[m] + dt)
        return rgb
    return f


def streifen(rampe, periode=3.0, breite=0.35, achse=1, schief=0.0, dt=0.0, y0=-99, y1=99):
    def f(u, rgb, t):
        w = ((u.Q[:, achse] + schief * u.Q[:, 0]) / periode) % 1.0
        m = (w < breite) & (u.Q[:, 1] > y0) & (u.Q[:, 1] < y1)
        rgb[m] = rampe(t[m] + dt)
        return rgb
    return f


def randfarbe(rampe, weite=0.5, dt=0.1):
    """Faerbt den Saum eines Umrisses (nur mit Umriss)."""
    def f(u, rgb, t):
        if not u.kasten.mat.umriss:
            return rgb
        d, _ = abstand(u.kasten.mat.umriss[0], u.Q[:, :2])
        m = d < weite
        rgb[m] = rampe(t[m] + dt)
        return rgb
    return f


def saum(rampe, innen, weite=0.5, dt=0.1):
    """Eingelegte Linie in festem Abstand zum Umriss."""
    def f(u, rgb, t):
        if not u.kasten.mat.umriss:
            return rgb
        d, _ = abstand(u.kasten.mat.umriss[0], u.Q[:, :2])
        m = (d > innen) & (d < innen + weite)
        rgb[m] = rampe(t[m] + dt)
        return rgb
    return f


def runen_muster(u0, breite, hoehe, sat):
    """Zeichen aus Strichen in 3x5 Feldern, Maske."""
    zeichen = [0b111101101101111, 0b010110010010111, 0b101101111001001, 0b111100111001111, 0b010101101101010,
               0b100100111101101, 0b111010010010010, 0b001011101111101, 0b110101110101110, 0b101010010010101]
    return zeichen


def zeichen(rampe, x0, x1, y0, y1, px=0.5, t0=0.8, s=3, dicht=0.5):
    """Gravur: senkrechte Zeichenreihe in einem Feld der Form."""
    zz = runen_muster(0, 0, 0, 0)

    def f(u, rgb, t):
        if u.achse != 2:
            return rgb
        x, y = u.Q[:, 0], u.Q[:, 1]
        m = (x >= x0) & (x < x1) & (y >= y0) & (y < y1)
        if not m.any():
            return rgb
        cx = np.floor((x - x0) / ((x1 - x0) / 3)).astype(int)
        hoch = (x1 - x0) / 3 * 6.5
        zn = np.floor((y - y0) / hoch).astype(int)
        ry = np.floor(((y - y0) / hoch - zn) * 6.5).astype(int)
        an = np.zeros(len(x), bool)
        nr = (streu(zn, 1, 1, s) * len(zz)).astype(int) % len(zz)
        tab = np.array(zz)
        ok = m & (ry < 5) & (cx >= 0) & (cx < 3)
        bit = (4 - np.clip(ry, 0, 4)) * 3 + np.clip(cx, 0, 2)
        an[ok] = ((tab[nr[ok]] >> bit[ok]) & 1) > 0
        rgb[an] = rampe(np.full(an.sum(), t0))
        return rgb
    return f


def alpha_netz(skala=1.6, breite=0.16, s=13):
    def f(u):
        d1, d2, nr = zellen(_sym(u.Q), skala, s)
        return d2 - d1 < breite
    return f


# ---------------------------------------------------------------- Material

class Mat:
    def __init__(self, rampe, basis=0.5, muster=(), farbe=(), kante=0.2, koern=0.04, ao=0.55, licht=0, glut=None,
                 kachel=8.0, ganz=False, stufen=2, licht_fl=1.0, alpha=None, deckend=True):
        self.rampe, self.basis = rampe, basis
        self.muster = list(muster) + ([koernung(koern)] if koern else [])
        self.farbe = list(farbe)
        self.kante, self.ao, self.licht = kante, ao, licht
        self.glut, self.kachel, self.ganz = glut, kachel, ganz
        self.stufen, self.licht_fl, self.alpha = stufen, licht_fl, alpha
        self.deckend = deckend and alpha is None
        self.umriss = None

    def mit(self, muster=(), farbe=(), **kw):
        m = copy.copy(self)
        m.muster = self.muster + list(muster)
        m.farbe = self.farbe + list(farbe)
        for k, v in kw.items():
            setattr(m, k, v)
        return m

    def mit_umriss(self, p, prof):
        m = copy.copy(self)
        m.umriss = (np.asarray(p, dtype=float), prof)
        return m

    def malen(self, u, d, ao):
        t = np.full(len(u.i), self.basis) + d - ao * self.ao
        for m in self.muster:
            t = t + m(u)
        if self.umriss:
            p, prof = self.umriss
            if u.achse == 2:
                t = t + prof(u.Q[:, :2], p, licht_bau(u.kasten))
            else:
                t = t + 0.04
        rgb = self.rampe(t, self.stufen)
        for f in self.farbe:
            rgb = f(u, rgb, t)
        a = np.full(len(u.i), 255.0)
        if self.alpha is not None:
            a = np.where(self.alpha(u), 255.0, 0.0)
        bild = np.column_stack([rgb, a])
        return np.clip(np.round(bild), 0, 255).astype(np.uint8).reshape(u.nh, u.nw, 4)


def licht_bau(k):
    """Lichtrichtung in den Entwurfskoordinaten eines (evtl. gespiegelten, gedrehten) Teils."""
    l = np.linalg.inv(k.B).T @ k.R.T @ np.array([-0.8, 0.6, 0.0])
    n = np.hypot(l[0], l[1])
    return l[:2] / n if n > 1e-6 else np.array([-0.8, 0.6])


def leucht(name, kachel=8.0, licht=15, ganz=False, deckend=True):
    """Leuchtmaterial mit animierter Textur."""
    return Mat(STAHL, glut=name, kachel=kachel, licht=licht, ganz=ganz, deckend=deckend)


# Grundmaterialien
def metall(rampe, basis=0.5, **kw):
    kw.setdefault("muster", [buerste(0.028, 7), wolken(0.05, 4.5), glanz(0.08, 9.5)])
    kw.setdefault("koern", 0.022)
    return Mat(rampe, basis, **kw)


def matt(rampe, basis=0.5, **kw):
    kw.setdefault("muster", [wolken(0.11, 2.2)])
    kw.setdefault("koern", 0.07)
    return Mat(rampe, basis, **kw)


M = {}


def _reg():
    M.update(
        stahl=metall(STAHL, 0.6), dunkelstahl=metall(DUNKELSTAHL, 0.48), eisen=metall(EISEN, 0.5),
        silber=metall(SILBER, 0.62), gold=metall(GOLD, 0.56), messing=metall(MESSING, 0.54), kupfer=metall(KUPFER, 0.52),
        leder=matt(LEDER, 0.5, muster=[wickel(2.0)]), leder_rot=matt(LEDER_ROT, 0.5, muster=[wickel(2.0)]),
        leder_blau=matt(LEDER_BLAU, 0.46, muster=[wickel(2.0)]), leder_dunkel=matt(LEDER_DUNKEL, 0.5, muster=[wickel(2.0)]),
        leder_glatt=matt(LEDER, 0.5), holz=Mat(HOLZ, 0.5, [maserung()]), holz_dunkel=Mat(HOLZ_DUNKEL, 0.5, [maserung()]),
        holz_bleich=Mat(HOLZ_BLEICH, 0.5, [maserung(0.11)]),
        knochen=Mat(KNOCHEN, 0.6, [wolken(0.1, 2.0), poren(0.16, 1.7, 0.2)], koern=0.04),
        huelle=metall(HUELLE, 0.44, muster=[wolken(0.05, 5), paneel(3.5, 4.5, 0.18), buerste(0.03)]),
        huelle_glatt=metall(HUELLE, 0.46), huelle_hell=metall(HUELLE_HELL, 0.55),
        tuerkis=metall(TUERKIS, 0.52), koralle=Mat(KORALLE, 0.52, [wolken(0.14, 1.8), poren(0.22, 1.1, 0.3)], koern=0.05),
        muschel=Mat(MUSCHEL, 0.6, [wolken(0.08, 2.5)], [schiller(9)]), perle=Mat(PERLE, 0.62, [wolken(0.1, 1.2)], [schiller(12, 1.4)]),
        tang=matt(TANG, 0.45), schwarzeisen=metall(SCHWARZEISEN, 0.46), rubin=Mat(RUBIN, 0.55, [facetten(0.17, 1.2)], licht=6, ao=0.3),
        sandstein=Mat(SANDSTEIN, 0.55, [schichten(0.1), wolken(0.08, 1.6)], koern=0.06),
        lapis=Mat(LAPIS, 0.48, [wolken(0.12, 1.4)], [funkeln("#f2c443", 0.03)], koern=0.05),
        schrott=Mat(SCHROTT, 0.48, [wolken(0.12, 2.2), buerste(0.05)], [flecken(ROST, 0.56, 2.0)], koern=0.07),
        rost=matt(ROST, 0.46), chitin_sp=Mat(CHITIN_SP, 0.42, [woelbung(0.24), wolken(0.06, 2.5), glanz(0.12, 6.0, 0.12)], koern=0.03),
        seide=Mat(SEIDE, 0.62, [wolken(0.06, 1.2)], koern=0.05), grabeisen=metall(GRABEISEN, 0.46),
        eis=Mat(EISKRISTALL, 0.58, [facetten(0.15, 2.4, 3, 0.45), laengs(0.1)], [funkeln("#ffffff", 0.025)], kante=0.3, ao=0.3, licht=5),
        chitin_in=Mat(CHITIN_IN, 0.46, [woelbung(0.24), wolken(0.07, 2.4), glanz(0.12, 6.0, 0.12)], koern=0.03),
        bernstein=Mat(BERNSTEIN, 0.56, [wolken(0.16, 1.4), glanz(0.14, 5, 0.12)], [funkeln("#fff3b8", 0.02)], licht=7, ao=0.3),
        obsidian=Mat(OBSIDIAN, 0.4, [facetten(0.16, 2.0, 8), glanz(0.1, 7)], kante=0.26),
        obsidian_lava=Mat(OBSIDIAN, 0.4, [facetten(0.13, 2.0, 8)], [adern(LAVA, 3.4, 0.055, hof=R("#1a0604 #3a0c05 #64160a #8f2408"))], kante=0.24),
        leere=Mat(LEERE, 0.36, [facetten(0.12, 2.6, 6), wolken(0.08, 3)], [funkeln("#d9b8ff", 0.018)], kante=0.3),
        stein=Mat(STEIN, 0.5, [wolken(0.12, 2.0), facetten(0.07, 1.6)], koern=0.07),
        papier=matt(PAPIER, 0.62), wachs=Mat(WACHS, 0.62, [wolken(0.08, 1.4), laengs(0.1)]),
        mond=Mat(MOND, 0.6, [wolken(0.12, 1.8), poren(0.14, 1.9, 0.3)], licht=6), sturm=metall(STURM, 0.55),
        stoff_rot=matt(STOFF_ROT, 0.48), stoff_lila=matt(STOFF_LILA, 0.48), stoff_gruen=matt(STOFF_GRUEN, 0.48),
        blatt=Mat(BLATT, 0.5, [wolken(0.1, 1.2)]), fleisch=Mat(FLEISCH, 0.5, [wolken(0.16, 1.1)], koern=0.06),
        tinte=Mat(TINTE, 0.42, [wolken(0.14, 1.8), glanz(0.14, 6)]), glas=Mat(GLAS, 0.62, [glanz(0.2, 3.5, 0.2)], ao=0.2),
        dorn=Mat(R("#12080a #26120f #402018 #5d3324 #7d4c35 #a06e4e #c6966f"), 0.45, [maserung(0.1)]),
        pilzhut=Mat(PILZHUT, 0.5, [wolken(0.1, 1.8)], [punkte("#fbeee0", 1.7, 0.3)]), pilzhut_glatt=Mat(PILZHUT, 0.5, [wolken(0.12, 1.8)]),
        pilzstiel=Mat(PILZSTIEL, 0.58, [maserung(0.08, 0.9), wolken(0.08, 1.6)]), myzel=Mat(MYZEL, 0.5, [poren(0.18, 0.9, 0.32), wolken(0.1, 1.4)]),
        rose=Mat(ROSE, 0.5, [wolken(0.18, 0.9)]), gruenglas=Mat(GRUENGLAS, 0.55, [glanz(0.2, 4.0, 0.2), wolken(0.08, 2)], ao=0.3, licht=4),
        ranke=Mat(RANKE, 0.48, [wolken(0.12, 1.2), woelbung(0.2)]), kettenstahl=metall(KETTEN, 0.46, farbe=[flecken(ROST, 0.82, 2.2)]),
        rotsand=Mat(ROTSAND, 0.5, [schichten(0.1, 1.2), wolken(0.08, 1.4)], koern=0.07), seidentuch=matt(SEIDENTUCH, 0.5),
        seidentuch_rot=matt(STOFF_ROT, 0.55), spiegelglas=Mat(SPIEGELGLAS, 0.58, [glanz(0.26, 5.0, 0.22), verlauf(-8, 20, -0.1, 0.12)], kante=0.3, ao=0.25, koern=0.0, licht=3),
        porzellan=Mat(PORZELLAN, 0.62, [wolken(0.05, 2.4), glanz(0.08, 7, 0.1)], koern=0.015), rotlack=Mat(ROTWEISS, 0.5, [glanz(0.12, 6, 0.1), wolken(0.06, 2)], koern=0.02),
        rotweiss=Mat(PORZELLAN, 0.62, [wolken(0.04, 2)], [streifen(ROTWEISS, 3.0, 0.5, 1, 0.7, -0.12)], koern=0.015),
        walfleisch=Mat(WALFLEISCH, 0.5, [wolken(0.2, 1.2), glanz(0.14, 4, 0.12)], koern=0.04), walhaut=Mat(WALHAUT, 0.46, [wolken(0.12, 2.4), glanz(0.1, 7, 0.1)], [funkeln("#4cecdc", 0.02)]),
        walknochen=Mat(KNOCHEN, 0.6, [wolken(0.1, 2.4), poren(0.14, 1.5, 0.2), laengs(0.06)], [flecken(WALHAUT, 0.78, 2.2)]),
        wolke=Mat(WOLKE, 0.62, [wolken(0.14, 1.3)], licht=4), segel=Mat(SEGEL, 0.58, [rippen(1.6, 0.06), wolken(0.06, 2)]),
        sonne=Mat(R("#7a3800 #b86400 #eb9a0c #ffc93a #ffe680 #fff6c4 #ffffff"), 0.58, [facetten(0.14, 1.6)], licht=10, ao=0.2),
    )
    for n, g in dict(g_plasma="plasma", g_lava="lava", g_geist="geist", g_gift="gift", g_leere="leere", g_rubin="rubin",
                     g_eis="eis", g_sonne="sonne", g_bernstein="bernstein", g_gruen="gruen", g_blitz="blitz", g_mond="mond",
                     g_perle="perle", g_glut="glut").items():
        M[n] = leucht(g)


_reg()


# ---------------------------------------------------------------- animierte Texturen

LEUCHT = {
    "plasma": (PLASMA, 0.45, 1.0, 3), "lava": (LAVA, 0.4, 1.0, 5), "geist": (GEIST, 0.48, 0.95, 4), "gift": (GIFT, 0.42, 0.95, 4),
    "leere": (RISS, 0.2, 0.95, 4), "rubin": (RUBIN, 0.5, 0.92, 5), "eis": (EISKRISTALL, 0.55, 1.0, 5),
    "sonne": (R("#b86400 #eb9a0c #ffc93a #ffe680 #fff6c4 #ffffff"), 0.3, 1.0, 4), "bernstein": (BERNSTEIN, 0.45, 1.0, 5),
    "gruen": (GRUENGLUT, 0.45, 1.0, 4), "smaragd": (SMARAGD, 0.45, 1.0, 4), "blitz": (R("#153a9c #2c78e6 #6ab9ff #c2ecff #fdfff0 #fff7a8"), 0.2, 1.0, 2),
    "spore": (SPORE, 0.5, 1.0, 5), "seele": (SEELE, 0.48, 1.0, 4), "biolum": (BIOLUM, 0.45, 1.0, 5), "rose": (ROSE, 0.5, 0.95, 6),
    "spiegel": (SPIEGELGLAS, 0.45, 1.0, 5),
    # Goetterlicht: zieht zwischen hellem Himmelblau und warmem Gold hin und her
    "goetter": (R("#2a78a8 #5cc0e2 #aee8f4 #f2fbf4 #fff4c2 #ffe07a #fffdf0"), 0.36, 1.0, 5),
    "mond": (MOND, 0.5, 1.0, 6), "perle": (PERLE, 0.45, 1.0, 6), "glut": (GLUT, 0.42, 0.98, 4),
}
RISSE = {"lava": LAVA, "leere": RISS, "plasma": PLASMA, "rubin": RUBIN, "geist": GEIST, "gift": GIFT, "bernstein": BERNSTEIN, "eis": EISKRISTALL, "spore": SPORE, "seele": SEELE, "biolum": BIOLUM}
RUNEN = {"sonne": GOLD, "geist": GEIST, "leere": RISS, "plasma": PLASMA, "eis": EISKRISTALL, "rubin": RUBIN, "lava": LAVA, "gift": GIFT, "seele": SEELE}
FLAMMEN = {"lava": LAVA, "geist": GEIST, "gift": GIFT, "rubin": RUBIN, "leere": RISS, "plasma": PLASMA, "sonne": GOLD, "seele": SEELE, "spore": SPORE}
BILDER = 8


for _n in list(LEUCHT):
    _r = LEUCHT[_n]
    LEUCHT[_n + "_hell"] = (_r[0], 0.78, 1.0, _r[3])


def _wellen(n, t, sat, kmax=3, zahl=7):
    """Nahtlos kachelndes, in der Zeit umlaufendes Feld."""
    rng = np.random.default_rng(sat)
    y, x = np.mgrid[0:n, 0:n] / n
    v = np.zeros((n, n))
    for _ in range(zahl):
        kx, ky = rng.integers(-kmax, kmax + 1, 2)
        w = rng.choice([-1, 1])
        v += np.sin(2 * math.pi * (kx * x + ky * y + w * t) + rng.random() * 6.28) / (1 + 0.3 * (abs(kx) + abs(ky)))
    return v


def leuchttexturen():
    """Name -> (Bild, mcmeta)."""
    aus = {}
    for name, (rampe, lo, hi, ft) in LEUCHT.items():
        fr = []
        for b in range(BILDER):
            v = _wellen(16, b / BILDER, saat("w" + name) % 100000)
            v = (v - v.min()) / (v.max() - v.min())
            v = lo + (hi - lo) * v
            if name in ("leere",):
                g = np.random.default_rng(5).random((16, 16)) > 0.965
                v = np.where(g, 1.0, v)
            rgb = rampe(v.ravel(), 2).reshape(16, 16, 3)
            fr.append(np.dstack([rgb, np.full((16, 16), 255)]))
        aus["leucht_" + name] = (np.vstack(fr), ft)
    for name, rampe in RISSE.items():
        yy, xx = np.mgrid[0:32, 0:32]
        # nahtlose Zellgrenzen: Punkte gespiegelt wiederholen
        rng = np.random.default_rng(saat("r" + name) % 100000)
        pk = rng.random((9, 2)) * 32
        alle = np.vstack([pk + np.array([dx, dy]) * 32 for dx in (-1, 0, 1) for dy in (-1, 0, 1)])
        wx = xx + 1.6 * np.sin(yy / 32 * 2 * math.pi * 3) + 0.8 * np.sin(xx / 32 * 2 * math.pi * 5)
        wy = yy + 1.6 * np.sin(xx / 32 * 2 * math.pi * 2 + 1)
        d = np.sqrt((wx[..., None] - alle[:, 0]) ** 2 + (wy[..., None] - alle[:, 1]) ** 2)
        d.sort(axis=2)
        e = d[..., 1] - d[..., 0]
        fr = []
        for b in range(BILDER):
            v = _wellen(32, b / BILDER, saat("rw" + name) % 100000, 2)
            v = (v - v.min()) / (v.max() - v.min())
            t = 0.98 - np.clip(e / 2.0, 0, 1) * 0.35 - 0.3 * v
            a = np.where(e < 1.55, 255, 0)
            rgb = rampe(t.ravel(), 2).reshape(32, 32, 3)
            fr.append(np.dstack([rgb, a]))
        aus["riss_" + name] = (np.vstack(fr), 4)
    zz = runen_muster(0, 0, 0, 0)
    for name, rampe in RUNEN.items():
        maske = np.zeros((32, 32), bool)
        rng = np.random.default_rng(saat("z" + name) % 100000)
        # vier Spalten zu 8 Bildpunkten, je vier Zeichen mit 2er Punkten waere zu gross: 5x7 Feld je Zeichen
        for sp in range(4):
            for ze in range(4):
                c = zz[rng.integers(len(zz))]
                for r in range(5):
                    for s in range(3):
                        if (c >> ((4 - r) * 3 + (2 - s))) & 1:
                            maske[ze * 8 + 1 + r + (1 if r > 2 else 0), sp * 8 + 2 + s] = True
        fr = []
        for b in range(BILDER):
            yy = np.mgrid[0:32, 0:32][0] / 32
            v = 0.5 + 0.5 * np.sin(2 * math.pi * (yy + b / BILDER))
            rgb = rampe((0.55 + 0.42 * v).ravel(), 3).reshape(32, 32, 3)
            fr.append(np.dstack([rgb, np.where(maske, 255, 0)]))
        aus["rune_" + name] = (np.vstack(fr), 3)
    for name, rampe in FLAMMEN.items():
        fr = []
        rng = np.random.default_rng(saat("f" + name) % 100000)
        feld = rng.random((16, 16))
        for k in range(2):
            feld = (feld + np.roll(feld, 1, 0) + np.roll(feld, -1, 0) + np.roll(feld, 1, 1)) / 4
        feld = (feld - feld.min()) / (feld.max() - feld.min())
        yy, xx = np.mgrid[0:16, 0:16]
        for b in range(BILDER):
            f1 = np.roll(feld, -b * 2, 0)
            h = (15 - yy) / 15.0
            mitte = np.abs(xx - 7.5 - 1.2 * np.sin((yy + b * 2) / 16 * 2 * math.pi)) / 8
            s = 1.15 - h * 0.95 - mitte ** 1.5 * 1.15 * (0.55 + h) + (f1 - 0.5) * 0.75
            t = np.clip(0.35 + s * 0.75, 0, 1)
            rgb = rampe(t.ravel(), 2).reshape(16, 16, 3)
            fr.append(np.dstack([rgb, np.where(s > 0.12, 255, 0)]))
        aus["flamme_" + name] = (np.vstack(fr), 3)
    return aus


for _n in RISSE:
    M["r_" + _n] = Mat(STAHL, glut="riss_" + _n, kachel=16.0, licht=15, deckend=False)
for _n in RUNEN:
    M["z_" + _n] = Mat(STAHL, glut="rune_" + _n, kachel=16.0, licht=15, deckend=False)
for _n in FLAMMEN:
    M["f_" + _n] = Mat(STAHL, glut="flamme_" + _n, ganz=True, licht=15, deckend=False)
for _n in list(LEUCHT):
    M["g_" + _n] = leucht("leucht_" + _n)
