"""Von Hand ausgestaltete Waffen. Jede Funktion bekommt (Stil, Aufwand, Zufall) und liefert (Formen, Anzeigeoptionen)."""
import math

import numpy as np

import waffen_typen as T
from waffen_kern import Form, prof_flach, prof_klinge
from waffen_stil import *  # noqa: F401,F403
from waffen_stil import stationen, geschwungen, kreis, bezier
from waffen_reiche_a import Blood, Wrack, Tide, Cog, Tomb, Goblin
from waffen_reiche_b import Spider, Crypt, Ice, Insect, Inferno, Void, Schlicht, Mondstil, Sturmstil
from waffen_reiche_c import Kette, DornReich, Maske, Duene

E = {}


def einzel(id_):
    def f(fn):
        E[id_] = fn
        return fn
    return f


def sichel(s, R, B, a, mat, prof, n=8, bogen=200, randmat=None):
    """Sichelblatt: Halbmond, Fuss bei (0, 0), Schneide innen rechts."""
    aussen, innen_ = [], []
    for i in range(n + 1):
        t = i / n
        w = math.radians(180 - bogen * t)
        aussen.append((R + R * math.cos(w) * 1.02, R * 0.55 + R * math.sin(w)))
    for i in range(n, -1, -1):
        t = i / n
        w = math.radians(180 - bogen * t)
        d = B * math.sin(min(1.0, (1 - t) * 1.6) * math.pi / 2)
        innen_.append((R + (R - d) * math.cos(w) * 1.02, R * 0.55 + (R - d) * math.sin(w)))
    p = aussen + innen_[1:]
    return Form().platte(p, 1.0, mat, rand=B * 0.4, profil=prof, randmat=randmat)


# ================================================================ Schwerter

@einzel("erntesichel")
def _(s, a, v):
    s.griff_m = M["holz"]
    m = M["eisen"].mit(farbe=[randfarbe(STAHL, 0.5, 0.15)])
    b = Form()
    b.kasten(-0.7, -0.6, -0.7, 0.7, 3.0, 0.7, M["eisen"])
    b.add(sichel(s, 7.2, 2.6, a, m, prof_klinge(1.0)), (-1.2, 0.6, 0), (0, 0, 4))
    b.quader(0.1, 2.4, 0, 1.0, 1.0, 1.7, M["messing"], rz=45)
    f, o = T.schwert(s, a, v, klinge=b, parier=Form().achtkant(-0.6, 0.6, 2.2, M["eisen"]))
    return f, o


@einzel("letzte_messe")
def _(s, a, v):
    L, B = 25, 5.4
    k = s.klinge(L, B, a, v)
    # Kreuz in der Klinge
    k.kasten(-2.1, 6.2, -0.8, 2.1, 7.0, 0.8, M["gold"])
    k.kasten(-0.5, 4.0, -0.82, 0.5, 11.0, 0.82, M["gold"])
    k.quader(0, 6.6, 0, 1.6, 1.6, 1.9, s.glut, rz=45)
    p = s.parier(13, a, v)
    for q in (-1, 1):
        # gotisches Masswerk
        p.ring(q * 3.4, -1.6, 0, 1.3, 0.4, 0.8, M["gold"], n=8)
        p.quader(q * 3.4, -1.6, 0, 1.4, 1.4, 0.6, s.glut, rz=45)
    return T.schwert(s, a, v, L, B, klinge=k, parier=p)


@einzel("wundmal")
def _(s, a, v):
    L, B = 25, 5.0
    f = Form()
    b = B / 2
    dunkel = M["schwarzeisen"].mit(farbe=[randfarbe(STAHL, 0.45, 0.1)], basis=0.42)
    hell = M["silber"].mit(farbe=[randfarbe(RUBIN, 0.45, -0.1)])
    # zwei Klingenhaelften, dazwischen die offene Wunde
    r = [(0.5, 0), (b * 1.2, 0.4), (b * 1.1, L * 0.3), (b * 1.5, L * 0.42), (b * 1.1, L * 0.55), (b * 0.95, L * 0.8), (0.5, L), (0.4, L * 0.7), (0.9, L * 0.4), (0.4, L * 0.2)]
    l = [(-x, y * 0.94) for x, y in r][::-1]
    f.platte(r, 1.1, dunkel, rand=0.9, profil=prof_klinge(0.9))
    f.platte(l, 1.1, hell, rand=0.9, profil=prof_klinge(0.9))
    f.kasten(-0.3, 0.2, -0.25, 0.3, L * 0.84, 0.25, s.hell)
    f.zug([(0.2, 0.5, 0), (-0.5, L * 0.2, 0), (0.4, L * 0.4, 0), (-0.3, L * 0.6, 0), (0.1, L * 0.86, 0)], lambda t: 1.3 - 0.8 * t, 0.6, s.glut)
    for i in range(5):
        y = L * (0.12 + 0.14 * i)
        q = 1 if i % 2 else -1
        f.balken((-1.0, y, 0.5 * q), (1.0, y + 0.8, 0.5 * q), 0.4, 0.3, M["seide"])
    for i in range(4):
        f.quader((-1) ** i * (0.3 + 0.2 * i), -0.6 - 0.2 * i + L * 0.9, 0, 0.5, 1.2, 0.5, s.glut, rz=45)
    f.kasten(-b * 0.9, -0.8, -0.9, b * 0.9, 0.8, 0.9, M["gold"])
    return T.schwert(s, 6, v, L, B, klinge=f, PB=13)


@einzel("pendelklinge")
def _(s, a, v):
    L, B = 22, 3.4
    f = Form()
    b = B / 2
    f.platte(stationen((0, -b * 0.7, b * 0.7), (L * 0.5, -b * 0.62, b * 0.62), (L * 0.58, -b, b), (L, 0, 0)), 0.9, M["stahl"].mit(farbe=[saum(MESSING, 0.7, 0.4)]), rand=0.8, profil=prof_klinge(0.8))
    y = L * 0.62
    f.platte(kreis(0, y, 3.2, 12), 1.5, M["messing"], rand=1.0, schneide=0.7, profil=prof_flach(1.0, 0.24))
    f.ring(0, y, 0, 1.9, 0.4, 1.9, M["kupfer"], n=8)
    f.quader(0, y, 0, 1.6, 1.6, 2.0, s.glut, rz=45)
    f.kasten(-0.5, 0, -0.7, 0.5, y - 2, 0.7, M["kupfer"])
    f.kasten(-1.2, -0.6, -0.8, 1.2, 0.9, 0.8, M["messing"])
    return T.schwert(s, a, v, L, B, klinge=f)


@einzel("rote_pflicht")
def _(s, a, v):
    s = Crypt()
    s.griff_m, s.stoff = M["leder_rot"], M["stoff_rot"]
    L, B = 26, 5.0
    b = B / 2
    f = Form()
    m = M["stahl"].mit(farbe=[mischung(STOFF_ROT, L * 0.66, L * 0.1, 0.4), randfarbe(STAHL, 0.5, 0.2)])
    f.platte(stationen((0, -b, b), (L * 0.62, -b * 0.86, b * 0.86), (L * 0.86, -b * 0.7, b * 0.7), (L, 0, 0)), 1.0, m, rand=b * 0.5, profil=prof_klinge(b * 0.5, kehle=0.6, kehle_bis=L * 0.6))
    f.kasten(-0.3, 0.5, -0.58, 0.3, L * 0.6, 0.58, M["g_rubin"])
    # Schwurband um die Klinge
    for i in range(4):
        f.quader(0, 1.6 + 1.5 * i, 0, B * 1.08, 0.9, 1.4, M["stoff_rot"], rz=14 if i % 2 else -14)
    for q, l, w in ((1, 5.0, 24), (1, 3.6, 8), (-1, 4.2, -18)):
        f.balken((q * b * 0.9, 2.2, 0.2), (q * (b + math.sin(math.radians(abs(w))) * l + 0.6), 2.2 - l, 0.5), 1.1, 0.16, M["stoff_rot"])
    p = Form()
    for q in (-1, 1):
        p.zug([(q * 0.8, 0.3, 0), (q * 3.4, 0.9, 0), (q * 5.8, 0.2, 0)], lambda t: 1.7 - 0.3 * t, 1.4, M["grabeisen"])
        p.quader(q * 6.2, 0, 0, 1.9, 1.9, 1.6, M["knochen"], rz=45)
        p.quader(q * 6.2, 0, 0, 0.9, 0.9, 2.0, M["g_rubin_hell"], rz=45)
    p.schaedel(0, 0.1, 0.45, 1.5, M["knochen"], M["g_rubin_hell"], M["holz_dunkel"])
    p.add(Form().schaedel(0, 0, 0, 1.5, M["knochen"], M["g_rubin_hell"], M["holz_dunkel"]), (0, 0.1, -0.45), (0, 180, 0))
    s.glut, s.hell, s.flamme = M["g_rubin"], M["g_rubin_hell"], M["f_rubin"]
    return T.schwert(s, a, v, L, B, klinge=f, parier=p, aura=False)


@einzel("aschensichel")
def _(s, a, v):
    b = Form()
    m = M["obsidian_lava"].mit(farbe=[randfarbe(LAVA, 0.45, 0.15)])
    b.kasten(-1.1, -0.6, -0.9, 1.1, 3.4, 0.9, M["obsidian_lava"])
    b.add(sichel(s, 9.2, 4.2, a, m, prof_klinge(1.2, schneide=0.05), 9, 205), (-1.8, 0.4, 0), (0, 0, 6))
    for i, w in enumerate((165, 130, 95, 60)):
        c, si = math.cos(math.radians(w)), math.sin(math.radians(w))
        x, y = 7.4 + 9.2 * c, 5.6 + 9.2 * si
        b.dorn((x, y, 0), (x + 2.6 * c - 0.6, y + 2.6 * si, 0), 1.8, 0.8, M["obsidian"], n=3)
    for x, y, h in ((-1.6, 4.0, 4.4), (2.2, 13.0, 4.0), (8.6, 14.4, 3.6)):
        b.flamme(x, y, 0, 2.6, h, s.flamme)
    b.quader(0, 2.0, 0, 1.6, 1.6, 2.3, s.glut, rz=45)
    return T.schwert(s, a, v, klinge=b, aura=False)


@einzel("sandkoenig")
def _(s, a, v):
    L, B = 25, 5.4
    k = s.klinge(L, B, a, v)
    # Krone am Klingenfuss
    for i, x in enumerate((-3.2, -1.6, 0, 1.6, 3.2)):
        h = 4.4 - abs(x) * 0.5
        k.dorn((x * 0.8, 0.2, 0.9), (x * 1.15, h, 1.2), 1.0, 0.6, M["gold"], n=2)
        k.dorn((x * 0.8, 0.2, -0.9), (x * 1.15, h, -1.2), 1.0, 0.6, M["gold"], n=2)
        k.quader(x * 1.15, h + 0.1, 0, 0.6, 0.6, 2.9, M["rubin"] if i % 2 else M["lapis"], rz=45)
    for i in range(6):
        w = i * 1.9
        k.quader(math.cos(w) * 3.4, L * (0.3 + 0.1 * i), math.sin(w) * 1.8, 1.3, 0.35, 0.35, M["sandstein"], 0, -math.degrees(w) + 90, 18)
    return T.schwert(s, a, v, L, B, klinge=k, PB=13)


@einzel("sternensplitter")
def _(s, a, v):
    L, B = 23, 4.6
    f = Form()
    b = B / 2
    m = M["huelle"].mit(farbe=[mischung(PLASMA, L * 0.2, L * 1.1), randfarbe(PLASMA, 0.45, 0.2)], muster=[facetten(0.12, 2.4)])
    f.platte([(-b * 0.7, 0), (b * 0.6, 0), (b * 1.1, L * 0.2), (b * 0.7, L * 0.34), (b * 0.95, L * 0.6), (0.4, L), (-b * 0.5, L * 0.7), (-b * 1.05, L * 0.52), (-b * 0.6, L * 0.3), (-b * 1.15, L * 0.16)], 1.2, m, rand=b * 0.5, profil=prof_klinge(b * 0.6, grat=0.35))
    f.kasten(-0.2, 0.6, -0.7, 0.2, L * 0.72, 0.7, s.hell)
    for q, (x, y, l, w) in enumerate(((b, 1.0, 6.0, 30), (-b, 0.8, 5.0, -34), (b * 0.8, 5.5, 3.6, 24), (-b * 0.8, 6.0, 3.2, -28))):
        c, si = math.sin(math.radians(w)), math.cos(math.radians(w))
        f.kristall((x * 0.5, y, 0.3 * (-1) ** q), (x * 0.5 + c * l, y + si * l, 0.8 * (-1) ** q), 0.6, M["huelle_hell"] if q % 2 else s.glut)
    f.kasten(-b * 0.8, -0.7, -0.9, b * 0.8, 0.9, 0.9, M["huelle_glatt"])
    for i in range(3):
        f.quader((-1) ** i * (b * 1.5), L * (0.5 + 0.14 * i), 0, 0.7, 1.5, 0.6, s.hell if i % 2 else M["huelle_hell"], 20, 30, 45 - 20 * i)
    return T.schwert(s, a, v, L, B, klinge=f)


@einzel("nullklinge")
def _(s, a, v):
    L = 27
    k = Form()
    m = s._m()
    # Grossklinge, an zwei Stellen gebrochen; die Stuecke schweben versetzt im Riss
    teile = [
        ([(-2.6, 0), (2.4, 0), (2.9, 2.6), (2.6, 7.6), (-2.5, 10.2), (-3.0, 3.0)], (0, 0, 0), 0),
        ([(-2.4, 11.0), (2.6, 8.4), (2.5, 13.8), (3.1, 16.2), (-2.6, 18.6), (-2.2, 14.6)], (0.5, 0.5, 0.2), -3),
        ([(-2.5, 19.4), (2.6, 17.2), (2.3, 20.6), (0.4, 27), (-1.4, 23.0)], (-0.3, 1.0, -0.1), 2),
    ]
    for p, pos, w in teile:
        k.add(Form().platte(p, 1.15, m, rand=1.0, profil=prof_klinge(1.1, kehle=0.5)), pos, (0, 0, w))
    k.kasten(-0.2, -0.4, -0.3, 0.2, L * 0.82, 0.3, s.hell)
    k.balken((-3.0, 10.9, 0), (3.2, 7.9, 0), 0.5, 0.34, s.hell)
    k.balken((-3.0, 19.6, 0), (3.4, 17.0, 0), 0.5, 0.34, s.hell)
    k.balken((-2.6, 11.0, 0), (2.8, 8.4, 0), 1.1, 0.2, s.glut)
    k.balken((-2.6, 19.8, 0), (2.8, 17.4, 0), 1.1, 0.2, s.glut)
    for i, (x, y, r) in enumerate(((3.8, 9.4, 1.0), (-3.8, 11.8, 0.9), (4.0, 18.0, 0.8), (-3.6, 20.4, 0.8), (3.4, 12.4, 0.6), (2.4, 24.8, 0.7), (-2.6, 25.4, 0.5))):
        k.quader(x, y, 0.4 * (-1) ** i, r, r * 1.6, r * 0.6, M["leere"] if i % 3 else s.hell, 20 * i, 30 * i, 25 * i)
    k.add(Form().ring(0, 0, 0, 4.6, 0.5, 0.3, s.glut, n=12), (0, 2.4, 0), (76, 0, 10))
    k.kasten(-2.2, -0.9, -0.9, 2.2, 0.5, 0.9, M["leere"])
    p = Form()
    for q in (-1, 1):
        p.platte([(q * 1.0, -0.9), (q * 4.2, -1.5), (q * 6.8, 0.8), (q * 7.4, 4.0), (q * 5.4, 1.8), (q * 1.0, 1.1)], 1.1, m, rand=0.8, profil=prof_flach(0.8, 0.2))
        p.quader(q * 7.4, 5.2, 0, 0.8, 1.4, 0.6, s.hell, rz=-q * 12)
    p.ring(0, 0, 0, 1.9, 0.6, 1.7, M["silber"], n=8)
    p.kugel(0, 0, 0, 1.1, Mat(LEERE, 0.06, kante=0.06), False)
    p.quader(0, 0, 0, 0.8, 0.8, 2.6, s.hell, rz=45)
    return T.schwert(s, a, v, L, 5, klinge=k, parier=p, aura=False)


# ================================================================ Dolche

@einzel("zwillingsmesser")
def _(s, a, v):
    f = Form()
    for q, m, g in ((-1, M["stahl"], M["leder_blau"]), (1, M["dunkelstahl"], M["leder_rot"])):
        t = Form()
        t.achtkant(-2.4, 2.4, 1.2, g)
        t.kasten(-0.75, -3.0, -0.75, 0.75, -2.3, 0.75, M["messing"])
        t.kasten(-1.6, 2.3, -0.7, 1.6, 3.1, 0.7, M["messing"])
        t.platte([(-0.9, 3.0), (1.0, 3.0), (1.3, 8), (0.4, 13.2), (-0.7, 9.5)], 0.7, m, rand=0.7, profil=prof_klinge(0.7))
        f.add(t, (q * 1.9, 0, -0.6 * q), (0, 0, -q * 20), spiegel="x" if q < 0 else "")
    return {"": f}, {"tp": 0.85, "fp": 0.66, "seiten": 2}


@einzel("namenlos")
def _(s, a, v):
    L, B = 15, 3.6
    f = Form()
    b = B / 2
    m = Mat(TINTE, 0.36, [wolken(0.1, 2.0), glanz(0.12, 6)], [randfarbe(SILBER, 0.4, 0.0)], kante=0.2)
    f.platte([(-b * 0.8, 0), (b * 0.8, 0), (b, L * 0.2), (b * 0.8, L * 0.66), (0, L), (-b * 0.6, L * 0.7), (-b * 0.7, L * 0.5), (-b, L * 0.2)], 0.9, m, rand=b * 0.5, profil=prof_klinge(b * 0.5))
    # leere Gravurtafel, deren Zeichen verwehen
    f.kasten(-0.7, 1.6, -0.56, 0.7, 5.4, 0.56, M["silber"].mit(basis=0.42))
    for i in range(7):
        r = 0.75 - 0.07 * i
        f.quader(1.4 + 0.5 * i + 0.2 * (i % 2), 4.0 + 1.3 * i, 0.3 * (-1) ** i, r, r, 0.3, M["tinte"] if i % 2 else M["silber"], 0, 20 * i, 15 * i)
    for i in range(3):
        f.quader(-1.4 - 0.4 * i, 8.4 + 1.8 * i, 0, 0.6, 0.9, 0.3, M["tinte"], 0, 0, 30 * i)
    f.kasten(-b * 0.8, -0.6, -0.8, b * 0.8, 0.7, 0.8, M["silber"])
    p = Form()
    p.kasten(-1.2, -0.7, -1.1, 1.2, 0.7, 1.1, M["dunkelstahl"])
    for q in (-1, 1):
        p.zug([(q * 1.0, 0, 0), (q * 3.2, -0.2, 0), (q * 4.8, 0.9, 0)], lambda t: 1.1 - 0.5 * t, 1.0, M["dunkelstahl"])
    k = Form().achtkant(-1.2, 0.2, 1.9, M["dunkelstahl"])
    k.ring(0, -2.2, 0, 1.2, 0.5, 0.9, M["silber"], n=8)
    s.griff_m = M["leder_dunkel"]
    return T.dolch(s, a, v, L, B, klinge=f, parier=p, knauf=k, aura=False)


@einzel("kelchdolch")
def _(s, a, v):
    L, B = 14, 3.4
    k = s.klinge(L, B, a, v)
    p = Form()
    # Kelch als Parierstange, gefuellt
    p.achtkant(-1.4, -0.6, 1.8, M["gold"])
    p.achtkant(-0.7, 0.4, 3.2, M["gold"])
    p.achtkant(0.3, 1.6, 4.6, M["gold"])
    p.achtkant(1.2, 1.75, 4.0, s.glut)
    for i in range(4):
        w = math.radians(90 * i)
        p.quader(2.3 * math.cos(w), 0.95, 2.3 * math.sin(w), 0.8, 0.8, 0.8, M["rubin"], 45, 0, 45)
    for q in (-1, 1):
        p.zug([(q * 2.2, 0.8, 0), (q * 4.4, 0.6, 0), (q * 5.2, -1.2, 0)], lambda t: 1.2 - 0.5 * t, 1.0, M["gold"])
        p.quader(q * 2.0, -0.5, 1.4, 0.45, 1.4, 0.45, s.glut)
    return T.dolch(s, a, v, L, B, klinge=k, parier=p)


@einzel("sekundenzeiger")
def _(s, a, v):
    L = 16
    f = Form()
    m = M["messing"].mit(farbe=[randfarbe(GOLD, 0.5, 0.15)])
    f.platte([(-0.8, 0), (0.8, 0), (0.7, L * 0.34), (2.0, L * 0.46), (0.9, L * 0.62), (0, L), (-0.9, L * 0.62), (-2.0, L * 0.46), (-0.7, L * 0.34)], 0.9, m, rand=0.7, profil=prof_klinge(0.6, grat=0.25))
    f.ring(0, L * 0.2, 0, 1.7, 0.5, 1.0, M["kupfer"], n=8)
    f.kasten(-0.18, L * 0.3, -0.56, 0.18, L * 0.8, 0.56, s.hell)
    p = Form()
    # Zifferblatt
    p.platte(kreis(0, 0.4, 4.0, 12), 1.2, M["porzellan"], rand=1.0, schneide=1.25, profil=prof_flach(0.7, 0.2), randmat=M["messing"])
    for i in range(12):
        w = math.radians(30 * i)
        p.quader(2.7 * math.cos(w), 0.4 + 2.7 * math.sin(w), 0, 0.8 if i % 3 == 0 else 0.5, 0.3, 1.4, M["leder_dunkel"], rz=30 * i)
    p.balken((0, 0.4, 0), (-1.6, 1.8, 0), 0.4, 1.6, M["dunkelstahl"])
    p.quader(0, 0.4, 0, 1.1, 1.1, 1.9, s.glut, rz=45)
    k = s.knauf(4, v)
    return T.dolch(s, a, v, L, 3, klinge=f, parier=p, knauf=k, aura=True)


@einzel("giftzahn")
def _(s, a, v):
    f = Form()
    p, mitte = s._fang(12.5, 3.6, 1.8)
    m = M["knochen"].mit(farbe=[mischung(GIFT, 7.5, 13, 0.3)])
    f.platte(p, 1.2, m, rand=0.9, profil=prof_flach(0.9, 0.22))
    f.balken((mitte(2.0), 2.0, 0), (mitte(8.0), 8.0, 0), 0.45, 1.34, s.glut)
    f.quader(mitte(12.5) - 0.2, 12.9, 0, 0.6, 1.0, 0.6, s.hell, rz=45)
    f.kasten(-1.7, -0.6, -0.9, 1.7, 1.2, 0.9, M["fleisch"])
    return T.dolch(s, a, v, klinge=f, parier=Form().kasten(-2.0, -0.8, -1.2, 2.0, 0.8, 1.2, M["chitin_sp"]))


@einzel("mutterfaden")
def _(s, a, v):
    L = 15
    f = Form()
    # grosse Naehnadel mit Oehr, Faden laeuft um die Klinge zur Spule
    m = M["silber"].mit(farbe=[mischung(CHITIN_SP, 6, -2, 0.3), randfarbe(SEIDE, 0.4, 0.1)])
    f.platte(stationen((0, -1.1, 1.1), (3.4, -1.5, 1.5), (L * 0.5, -1.0, 1.0), (L, 0, 0)), 0.9, m, rand=0.7, profil=prof_klinge(0.7))
    f.kasten(-0.4, 1.2, -0.6, 0.4, 4.0, 0.6, s.glut)
    pts = [(1.5 * math.cos(i * 1.1), 0.4 + 1.1 * i, 1.1 * math.sin(i * 1.1)) for i in range(10)]
    f.zug(pts, 0.28, 0.28, M["seide"], ueber=0.08)
    f.zug([pts[-1], (2.6, 11.6, 0.4), (3.8, 9.0, 0.2), (3.4, 5.4, 0)], 0.24, 0.24, M["seide"])
    f.quader(3.4, 4.6, 0, 1.0, 1.3, 1.0, s.glut, rz=45)
    p = Form()
    p.achtkant(-0.9, 0.9, 3.4, M["seide"].mit(muster=[ringe(0.6, 0.2)]))
    p.achtkant(0.8, 1.5, 4.4, M["chitin_sp"])
    p.achtkant(-1.5, -0.8, 4.4, M["chitin_sp"])
    for q in (-1, 1):
        for z in (-0.8, 0.8):
            p.bein((q * 1.8, 0.8 * z), (q * 4.4, 1.6 + z), (q * 5.8, -1.0 + z), 0.8, M["chitin_sp"], z)
    k = s.knauf(4, v)
    return T.dolch(s, a, v, L, 3, klinge=f, parier=p, knauf=k)


@einzel("tintendolch")
def _(s, a, v):
    f = Form()
    # Schreibfeder aus Stahl: Federkopf mit Schlitz, Tinte laeuft
    m = M["tinte"].mit(farbe=[randfarbe(TUERKIS, 0.5, 0.2), mischung(TUERKIS, 6, -2, 0.3)])
    f.platte([(-1.0, 0), (1.0, 0), (1.9, 4.4), (1.2, 8.0), (0.3, 13), (-0.3, 13), (-1.2, 8.0), (-1.9, 4.4)], 0.9, m, rand=0.9, profil=prof_klinge(0.8, kehle=0.2, kehle_von=5, kehle_bis=13))
    f.quader(0, 5.0, 0, 1.0, 1.0, 1.1, M["perle"], rz=45)
    for x, y, r in ((1.0, 11.4, 0.6), (-1.4, 9.2, 0.7), (1.8, 8.0, 0.5), (0.4, 14.0, 0.5)):
        f.quader(x, y, 0.1, r, r * 1.5, r, M["tinte"], rz=45)
    f.kasten(-1.3, -0.6, -0.8, 1.3, 0.9, 0.8, M["muschel"])
    return T.dolch(s, a, v, klinge=f)


@einzel("ebbe_und_flut")
def _(s, a, v):
    f = Form()
    flut = M["tuerkis"].mit(farbe=[mischung(LAPIS, 8, -2, 0.3), randfarbe(TUERKIS, 0.45, 0.35)])
    ebbe = M["muschel"].mit(farbe=[mischung(KORALLE, 6, -2, 0.3), randfarbe(PERLE, 0.45, 0.15)])
    for q, m, g in ((1, flut, M["g_eis"]), (-1, ebbe, M["g_perle"])):
        mitte = lambda y: 1.2 * math.sin(y * 0.36)
        p = geschwungen(mitte, lambda t: 1.35 * (1 - 0.5 * t), 0, 14.5, 7)
        k = Form().platte(p, 0.9, m, rand=0.7, profil=prof_klinge(0.7))
        for t in (0.16, 0.34, 0.5):
            k.quader(mitte(14.5 * t), 14.5 * t, 0, 0.6, 0.6, 1.2, g, rz=45)
        f.add(k, (q * 1.5, 0.2, 0), (0, 0, -q * 7), spiegel="x" if q < 0 else "")
    f.add(s._muschel(0, 0.2, 2.4, 1.8))
    f.quader(0, 0, 0, 1.2, 1.2, 2.3, M["g_perle"], rz=45)
    p = Form()
    for q, m in ((1, M["tuerkis"]), (-1, M["muschel"])):
        p.zug([(q * 0.6, 0, 0), (q * 3.0, -0.6, 0), (q * 4.8, 0.6, 0), (q * 4.4, 2.4, 0), (q * 3.2, 2.0, 0)], lambda t: 1.5 - 0.8 * t, 1.1, m)
    return T.dolch(s, a, v, klinge=f, parier=p)


@einzel("bindenklinge")
def _(s, a, v):
    k = s.klinge(13, 3.4, 2, v)
    leinen = M["papier"].mit(muster=[rippen(0.5, 0.1)], basis=0.66)
    for i in range(5):
        k.quader(0, 1.2 + 1.5 * i, 0, 3.6 - 0.1 * i, 0.95, 1.3, leinen, rz=15 if i % 2 else -11)
    k.balken((1.6, 2.0, 0.2), (3.4, -1.6, 0.6), 0.9, 0.14, leinen)
    k.balken((-1.5, 6.8, 0.1), (-3.2, 4.4, -0.5), 0.8, 0.14, leinen)
    s.griff_m = leinen.mit(muster=[wickel(1.5, 0.2)])
    return T.dolch(s, a, v, klinge=k)


@einzel("schattenfaden")
def _(s, a, v):
    f = Form()
    b = 1.6
    f.platte([(-b * 0.7, 0), (b * 0.7, 0), (b, 3), (b * 0.5, 9), (0, 17), (-b * 0.5, 9), (-b, 3)], 0.9, s._m(), rand=0.7, profil=prof_klinge(0.7))
    # Schattenzwilling, leicht versetzt
    f.add(Form().platte([(-b * 0.5, 0), (b * 0.5, 0), (b * 0.6, 2.4), (b * 0.3, 6), (0, 10.5), (-b * 0.3, 6), (-b * 0.6, 2.4)], 0.5, Mat(LEERE, 0.22, [wolken(0.08, 2)], kante=0.1), rand=0.6), (2.2, 0.6, -0.7), (0, 0, -9))
    pts = [(1.9 * math.cos(i * 1.25), 1.2 + 1.25 * i, 1.2 * math.sin(i * 1.25)) for i in range(9)]
    f.zug(pts, 0.24, 0.24, s.hell, ueber=0.08)
    f.quader(0, 2.0, 0, 1.0, 1.0, 1.3, s.glut, rz=45)
    return T.dolch(s, a, v, klinge=f)


@einzel("ionendolch")
def _(s, a, v):
    f = Form()
    f.platte([(-1.5, 0), (-0.7, 0), (-0.7, 9.4), (-1.1, 8.4), (-1.9, 5.5)], 1.1, s._m(), rand=0.5, profil=prof_klinge(0.5))
    f.platte([(0.7, 0), (1.5, 0), (2.1, 3.6), (1.2, 6.6), (0.7, 7.6)], 1.1, s._m(), rand=0.5, profil=prof_klinge(0.5))
    f.platte([(-0.8, 0.4), (0.8, 0.4), (0.8, 10), (0, 14.4), (-0.8, 10)], 0.5, s.glut, rand=0.6, schneide=0.8)
    f.kasten(-0.25, 0.6, -0.36, 0.25, 11.4, 0.36, s.hell)
    for y in (2.4, 5.2):
        f.kasten(-1.2, y, -0.45, 1.2, y + 0.5, 0.45, M["huelle_glatt"])
    for y, x in ((10.2, 1.5), (8.4, 2.0), (12.0, -1.2)):
        f.quader(x, y, 0, 0.5, 1.0, 0.4, s.hell, rz=20)
    f.kasten(-1.8, -0.7, -1.0, 1.8, 0.9, 1.0, M["huelle"])
    f.kasten(-1.2, 0.0, -1.1, 1.2, 0.35, 1.1, s.hell)
    return T.dolch(s, a, v, klinge=f)


# ================================================================ Aexte

@einzel("wurfbeil")
def _(s, a, v):
    f = Form()
    pts = [(0, -7, 0), (0.5, -3.5, 0), (0.2, 0, 0), (-0.4, 3.5, 0), (-0.3, 7.6, 0)]
    f.zug(pts, 1.3, 1.3, M["holz"])
    f.kasten(-0.85, -2.2, -0.8, 1.0, 1.6, 0.8, M["leder"])
    b = Form().platte([(-0.4, -1.6), (3.0, -2.2), (5.6, -5.0), (6.8, -1.5), (6.6, 2.2), (5.0, 4.4), (2.8, 1.8), (-0.4, 1.6)], 1.0, M["stahl"].mit(farbe=[saum(GOLD, 1.3, 0.4)]), rand=1.2, profil=prof_klinge(1.1))
    f.add(b, (0, 6.6, 0))
    f.dorn((-0.6, 6.6, 0), (-3.6, 7.6, 0), 1.6, 1.1, M["dunkelstahl"])
    f.kasten(-0.95, 4.8, -0.9, 0.8, 8.4, 0.9, M["dunkelstahl"])
    f.kasten(6.1, 4.6, -0.2, 6.9, 8.2, 0.2, M["g_sonne_hell"])
    f.quader(0.0, -7.4, 0, 1.6, 1.4, 1.6, M["messing"])
    f.quader(1.0, -8.8, 0, 0.8, 2.4, 0.12, M["stoff_rot"], rz=16)
    return {"": f}, {"tp": 0.85, "fp": 0.64, "seiten": 2}


@einzel("beichtaxt")
def _(s, a, v):
    H, W = 14, 9.4
    b = s.axtblatt(H, W, a, v)
    # Beichtgitter
    for i in range(3):
        b.kasten(W * 0.16 + i * 1.1, -1.5, -0.8, W * 0.16 + i * 1.1 + 0.35, 1.5, 0.8, M["gold"])
    return T.axt(s, a, v, H, W, blatt=b, ruecken=_kreuz(s))


def _kreuz(s):
    f = Form()
    f.kasten(-4.6, -0.5, -0.5, -0.4, 0.5, 0.5, M["gold"])
    f.kasten(-3.4, -1.9, -0.45, -2.5, 1.9, 0.45, M["gold"])
    f.dorn((-4.2, 0, 0), (-6.2, 0, 0), 1.2, 0.9, M["gold"], n=2)
    return f


@einzel("zahnradaxt")
def _(s, a, v):
    f = Form()
    r = 6.0
    f.add(Form().zahnrad(0, 0, 0, r, 1.4, M["messing"], 12, M["kupfer"], 4, n=10), (4.6, 0, 0))
    # ein Zahn fehlt, dafuer sitzt dort ein Klingensegment
    p = [(6.6, -4.2), (9.6, -6.0), (11.6, -2.6), (11.9, 1.4), (10.2, 5.2), (7.0, 4.0), (9.4, 0.4)]
    f.platte(p, 1.1, M["stahl"].mit(farbe=[saum(MESSING, 0.9, 0.4)]), rand=1.0, profil=prof_klinge(1.0))
    f.quader(4.6, 0, 0, 1.6, 1.6, 2.6, s.glut, rz=45)
    f.kasten(-1.0, -2.8, -1.0, 1.0, 2.8, 1.0, M["kupfer"])
    return T.axt(s, a, v, blatt=f)


@einzel("grabsense")
def _(s, a, v):
    f = Form()
    pts = [(0.6, -14, 0), (-0.4, -8, 0), (0.2, -2, 0), (0.8, 4, 0), (0.2, 10, 0), (-0.6, 16, 0)]
    f.zug(pts, 1.35, 1.35, M["holz_dunkel"], ueber=0.4)
    f.achtkant(-3.2, 2.6, 1.8, s.griff_m)
    f.balken((0.2, 5.0, 0), (2.8, 5.6, 0), 0.9, 0.9, M["knochen"])
    f.quader(3.0, 5.6, 0, 1.1, 1.6, 1.1, M["knochen"])
    # Sensenblatt nach +X, Spitze nach unten
    p = [(-0.8, 14.8), (1.2, 14.6), (6.0, 15.4), (10.8, 13.6), (14.2, 9.6), (15.6, 4.2), (12.0, 7.4), (8.4, 9.8), (4.6, 10.6), (0.6, 10.8), (-0.8, 12.0)]
    q = [(x, y + 3.0) for x, y in p]
    f.platte(q, 1.0, s._m(), rand=1.0, profil=prof_klinge(1.0), fein=0.4)
    for i in range(5):
        x = 1.2 + 2.2 * i
        y = 17.4 - 0.12 * i * i * 1.1
        s._wirbel(f, x, y, 0.95 - 0.1 * i)
    f.balken((0.6, 16.6, 0), (8.0, 15.6, 0), 0.4, 1.2, s.glut)
    f.schaedel(-0.5, 15.8, 0.5, 1.5, M["knochen"], s.hell, M["holz_dunkel"])
    f.dorn((-0.8, 17.0, 0), (-1.8, 20.4, 0), 1.2, 1.0, M["knochen"])
    f.flamme(3.0, 17.8, 0, 2.2, 3.2, s.flamme)
    f.kasten(0.0, -15.2, -0.8, 1.4, -13.6, 0.8, M["grabeisen"])
    f.quader(0.7, -16.0, 0, 1.0, 1.0, 1.0, s.hell, 35, 0, 45)
    return {"": f}, {"tp": 0.78, "fp": 0.5, "griff": (0, -1, 0), "seiten": 2}


@einzel("kettenbrecher")
def _(s, a, v):
    formen, o = T.axt(s, a, v)
    f = formen[""]
    k = Kette()
    k.kette(f, (0.9, 6.0, 0.6), (3.6, 1.0, 0.8), 4, 1.0)
    k.kette(f, (-0.9, 6.4, -0.4), (-3.0, 2.6, -0.5), 3, 1.0)
    f.quader(3.9, 0.2, 0.8, 0.9, 0.9, 0.9, s.hell, 35, 0, 45)
    f.ring(0, 6.6, 0, 1.4, 0.5, 1.4, M["eisen"], n=6, achse="y")
    return formen, o


@einzel("koeniginnenkiefer")
def _(s, a, v):
    f = Form()
    for q in (-1, 1):
        p, mitte = s.mandibel(15, 4.6, q, 4)
        k = Form().platte(p, 1.2, s._m(), rand=1.0, profil=prof_klinge(1.0, schneide=0.12), fein=0.4)
        for t in (0.1, 0.24, 0.38):
            k.quader(mitte(t) + q * 0.4, 15 * t + 0.6, 0, 1.2, 1.8, 1.5, s.glut, rz=q * 20)
        f.add(k, (q * 3.6, 0.4, 0), (0, 0, q * 6))
    # Koeniginnenkopf mit Facettenaugen und Krone
    f.kugel(0, -0.4, 0, 3.2, M["chitin_in"])
    for q in (-1, 1):
        f.kugel(q * 2.0, 0.8, 1.7, 1.2, s.glut, False)
        f.kugel(q * 2.0, 0.8, -1.7, 1.2, s.glut, False)
    for x in (-1.6, 0, 1.6):
        f.dorn((x, 1.6, 0), (x * 1.5, 4.8 - abs(x) * 0.5, 0), 1.2, 1.0, M["gold"])
        f.quader(x * 1.5, 5.0 - abs(x) * 0.5, 0, 0.8, 0.8, 0.8, s.hell, 35, 0, 45)
    formen, o = T.axt(s, a, v, blatt=f, ruecken=Form(), kopf=12.0, y1=11, aura=False)
    g = Form()
    g.add(s.schaft(-8, 11, a, v, 1.4, (-4, 2.5)))
    g.add(s.schuh(a, v), (0, -8, 0))
    g.add(f, (0, 13, 0))
    s.aura(g, 6, 20, 9, a, v)
    return {"": g}, dict(o, fp=0.5)


@einzel("ankeraxt")
def _(s, a, v):
    f = Form()
    m = M["tuerkis"].mit(farbe=[flecken(ROST, 0.62, 2.4), randfarbe(TUERKIS, 0.5, 0.3)])
    for q in (-1, 1):
        arm = [(0, -1.8), (q * 3.4, -1.0), (q * 6.2, 1.2), (q * 7.6, 4.6), (q * 9.0, 3.4), (q * 8.8, 8.2), (q * 4.8, 6.4), (q * 6.0, 5.2), (q * 5.0, 2.8), (q * 3.0, 1.4), (0, 1.2)]
        f.platte(arm, 1.4, m, rand=1.0, profil=prof_klinge(0.9))
        f.quader(q * 7.4, 5.8, 0, 1.1, 1.1, 1.7, M["perle"], rz=45)
    f.kugel(0, -0.2, 0, 1.6, M["muschel"], False)
    f.quader(0, -0.2, 0, 1.3, 1.3, 3.6, s.glut, rz=45)
    s._koralle(f, (-2.6, 1.2), 3.0, -10, 0.8, 0.5)
    g = Form()
    # der Anker haengt kopfueber: Arme oben, Ring am Griffende
    g.add(s.schaft(-9, 12, a, v, 1.4, (-4, 2.5)))
    g.ring(0, -11.0, 0, 1.9, 0.7, 1.0, M["tuerkis"], n=8)
    g.add(f, (0, 13.0, 0), (0, 0, 180))
    g.kasten(-4.2, 4.6, -0.7, 4.2, 6.0, 0.7, M["holz_bleich"])
    for q in (-1, 1):
        g.kasten(q * 4.2 - 0.5, 4.4, -0.8, q * 4.2 + 0.5, 6.2, 0.8, M["tuerkis"])
    Kette().kette(g, (0.6, -11.4, 0), (3.6, -7.0, 0.4), 4, 0.9, 0.6)
    return {"": g}, {"tp": 0.8, "fp": 0.52, "griff": (0, -1, 0), "seiten": 2}


@einzel("titanenkeil")
def _(s, a, v):
    f = Form()
    W, H = 10, 12
    p = [(-1.0, -2.6), (2.0, -3.4), (5.0, -5.4), (9.0, -6.2), (10.8, -2.0), (10.8, 2.2), (9.0, 6.2), (4.6, 5.0), (2.0, 3.2), (-1.0, 2.6)]
    m = M["sandstein"].mit(farbe=[randfarbe(KNOCHEN, 1.0, 0.2), saum(GOLD, 1.2, 0.45)], muster=[rippen(1.6, 0.08, 0)])
    f.platte(p, 2.4, m, rand=1.6, schneide=0.45, profil=prof_klinge(1.6, schneide=0.1))
    f.auflage(2.0, -2.0, 6.0, 2.0, 2.5, s.rune)
    for y in (-2.2, 2.2):
        f.kasten(-1.6, y - 0.6, -1.5, 2.2, y + 0.6, 1.5, M["gold"])
    f.quader(0.4, 0, 0, 1.8, 1.8, 2.9, M["lapis"], rz=45)
    return T.axt(s, a, v, blatt=f)


# ================================================================ Streitkolben

@einzel("gesellenhammer")
def _(s, a, v):
    f = Form()
    f.kasten(-3.0, -2.2, -2.2, 4.6, 2.2, 2.2, M["dunkelstahl"])
    f.kasten(4.4, -2.5, -2.5, 5.6, 2.5, 2.5, M["stahl"])
    f.platte([(-2.6, -2.2), (-2.6, 2.2), (-6.4, 0.5), (-6.4, -0.5)], 3.2, M["dunkelstahl"], rand=1.0, schneide=0.8)
    f.kasten(-1.0, -2.7, -2.4, 1.0, 2.8, 2.4, M["messing"])
    f.quader(5.6, 0, 0, 0.4, 2.2, 2.2, M["g_glut"])
    return T.streitkolben(s, a, v, kopf=f, H=5)


def glocke(r, h, m, saum_m, innen_m):
    """Glocke, Krone oben bei y = h, Oeffnung bei y = 0."""
    f = Form()
    f.achtkant(h * 0.86, h, r * 0.9, m)
    f.achtkant(h * 0.6, h * 0.88, r * 1.35, m)
    f.achtkant(h * 0.28, h * 0.62, r * 1.6, m)
    f.achtkant(h * 0.1, h * 0.3, r * 1.85, m)
    f.achtkant(0, h * 0.13, r * 2.2, saum_m)
    f.achtkant(-h * 0.02, h * 0.06, r * 1.5, innen_m)
    return f


@einzel("totenglocke")
def _(s, a, v):
    f = Form()
    b = M["schwarzeisen"].mit(farbe=[streifen(GOLD, 8.4, 0.08, 1)])
    g = glocke(3.6, 8.4, b, M["gold"], s.glut)
    f.add(g, (-1.0, 0, 0), (0, 0, 90))
    f.add(g, (1.0, 0, 0), (0, 0, -90))
    f.kugel(10.2, 0, 0, 1.3, M["dunkelstahl"], False)
    f.kugel(-10.2, 0, 0, 1.3, M["dunkelstahl"], False)
    f.kasten(-1.6, -3.0, -2.0, 1.6, 3.4, 2.0, M["gold"])
    f.quader(0, 0, 0, 2.2, 2.2, 4.8, s.glut, rz=45)
    f.dorn((0, 3.2, 0), (0, 7.2, 0), 1.8, 1.8, M["schwarzeisen"])
    for q in (-1, 1):
        f.quader(q * 9.0, 0, 0, 0.3, 4.0, 4.0, M["gold"], rx=45)
    return T.streitkolben(s, a, v, kopf=f, H=6, hy=15)


@einzel("stundenschlag")
def _(s, a, v):
    f = Form()
    for z in (-1, 1):
        f.platte(kreis(0, 0, 5.4, 12), 1.0, M["porzellan"], rand=1.2, schneide=1.3, z=z * 2.4, profil=prof_flach(0.8, 0.2), randmat=M["messing"])
        for i in range(12):
            w = math.radians(30 * i)
            f.quader(3.9 * math.cos(w), 3.9 * math.sin(w), z * 2.9, 1.1 if i % 3 == 0 else 0.6, 0.35, 0.3, M["leder_dunkel"], rz=30 * i)
        f.balken((0, 0, z * 3.1), (0, 3.4, z * 3.1), 0.5, 0.3, M["dunkelstahl"])
        f.balken((0, 0, z * 3.2), (-1.6 * z, 1.8, z * 3.2), 0.6, 0.3, s.glut)
        f.quader(0, 0, z * 3.1, 1.0, 1.0, 0.8, M["gold"], rz=45)
    f.add(Form().achtkant(-2.2, 2.2, 8.6, M["messing"]), (0, 0, 0), (90, 0, 0))
    for q in (-1, 1):
        f.add(Form().achtkant(0, 2.2, 5.0, M["stahl"]), (q * 4.6, 0, 0), (0, 0, -90 * q))
        f.add(Form().achtkant(0, 0.8, 6.0, M["messing"]), (q * 6.4, 0, 0), (0, 0, -90 * q))
    f.add(glocke(1.0, 2.4, M["gold"], M["gold"], s.glut), (0, 5.2, 0))
    return T.streitkolben(s, a, v, kopf=f, H=8, hy=16)


@einzel("knorrkeule")
def _(s, a, v):
    f = Form()
    m = M["holz_dunkel"]
    for y0, y1, b, x in ((-8, -2, 1.5, 0.2), (-2.4, 3, 1.8, 0), (2.6, 7, 2.6, -0.2), (6.6, 11.4, 4.0, 0.1), (11, 16.4, 5.4, 0.2), (16, 19, 4.4, 0)):
        f.achtkant(y0, y1, b, m, x=x)
    f.quader(2.0, 8.2, 0.5, 2.2, 2.4, 2.2, m, 10, 20, 30)
    f.quader(-2.2, 12.6, 1.0, 2.4, 2.6, 2.4, m, 20, 10, -24)
    f.quader(1.6, 16.2, -1.4, 2.2, 2.0, 2.2, m, 10, 30, 14)
    f.kasten(-0.95, -4.6, -0.95, 1.2, 1.2, 0.95, M["leder"])
    for p0, p1 in (((2.4, 13, 0), (5.4, 14, 0.4)), ((-2.4, 14.6, 0), (-5.2, 16, -0.4)), ((0.4, 12, 2.4), (0.8, 12.8, 5.0)), ((-0.6, 15, -2.4), (-1.0, 16, -5.0)), ((0.4, 18.6, 0), (0.8, 21.2, 0.3))):
        s._zahn(f, p0, p1, 1.4)
    f.quader(0.1, 9.4, 0, 4.4, 0.8, 4.2, M["rost"], rz=5)
    f.quader(0.2, 10.6, 0, 4.8, 0.5, 4.6, M["leder"], rz=-4)
    return {"": f}, {"tp": 0.86, "fp": 0.52, "griff": (0, -1.6, 0), "seiten": 2}


@einzel("schlackenhammer")
def _(s, a, v):
    f = Form()
    # gespaltener Amboss
    m = M["obsidian_lava"]
    f.platte([(-6.4, 1.0), (-9.6, 2.8), (-6.0, 4.0), (6.4, 4.0), (7.0, 2.4), (4.0, 0.8), (3.0, -1.6), (4.4, -3.6), (-4.4, -3.6), (-3.0, -1.6)], 6.4, m, rand=1.4, schneide=0.86, profil=prof_flach(1.0, 0.2))
    f.zug([(-1.4, 4.2, 0), (0.2, 2.2, 0), (-0.8, 0.4, 0), (0.6, -1.6, 0), (-0.4, -3.8, 0)], 0.7, 6.7, s.glut)
    f.zug([(3.2, 4.1, 0), (2.6, 2.4, 0), (3.6, 1.0, 0)], 0.5, 6.64, s.glut)
    f.kasten(-5.6, 3.8, -2.6, 5.4, 4.6, 2.6, M["obsidian"])
    f.kasten(-3.8, 4.4, -1.6, 2.8, 4.9, 1.6, s.glut)
    f.flamme(-1.0, 4.6, 0, 4.6, 5.0, s.flamme)
    for q in (-1, 1):
        f.dorn((q * 3.6, -3.0, 0), (q * 5.4, -5.6, 0), 1.6, 1.4, M["obsidian"], n=2)
    return T.streitkolben(s, a, v, kopf=f, H=6, hy=15.5)


@einzel("donnerfuerst")
def _(s, a, v):
    s = Inferno()
    st = Sturmstil(6)
    s.glut, s.hell = M["g_blitz"], M["g_blitz_hell"]
    f = Form()
    m = M["obsidian"].mit(farbe=[adern(R("#153a9c #2c78e6 #6ab9ff #c2ecff #fdfff0"), 3.2, 0.06, hof=R("#081030 #10225c #1d3f9c"))])
    f.quader(0, 0, 0, 11, 7.4, 7.0, m)
    f.quader(0, 0, 0, 9, 8.6, 6.2, m)
    for q in (-1, 1):
        f.kasten(q * 5.4 - 0.9, -4.4, -4.2, q * 5.4 + 0.9, 4.4, 4.2, M["dunkelstahl"])
        f.kasten(q * 6.6 - 0.6, -3.4, -3.2, q * 6.6 + 0.6, 3.4, 3.2, M["gold"])
        f.quader(q * 7.2, 0, 0, 0.5, 3.6, 3.6, s.glut, rx=45)
        # Blitzhoerner
        f.zug([(q * 3.6, 4.0, 0), (q * 5.6, 5.4, 0), (q * 4.8, 7.0, 0), (q * 7.0, 8.6, 0), (q * 6.4, 10.8, 0)], lambda t: 1.6 - 1.0 * t, lambda t: 1.2 - 0.6 * t, s.hell)
        f.dorn((q * 3.0, -3.8, 0), (q * 4.6, -6.6, 0), 1.6, 1.2, M["gold"], n=2)
    for i, x in enumerate((-2.4, 0, 2.4)):
        f.dorn((x, 4.0, 0), (x * 1.1, 8.2 + (1.6 if x == 0 else 0), 0), 1.5, 1.3, M["gold"])
    f.quader(0, 7.0, 0, 1.2, 1.2, 1.7, s.hell, rz=45)
    for z in (-1, 1):
        f.quader(0, 0, z * 3.5, 4.0, 4.0, 0.8, M["gold"], rz=45)
        f.zug([(0.8, 2.6, z * 4.0), (-0.8, 0.5, z * 4.0), (0.6, 0.1, z * 4.0), (-0.9, -2.8, z * 4.0)], 0.8, 0.5, s.hell)
    formen, o = T.streitkolben(s, 6, v, kopf=f, H=7, hy=15.6, aura=False)
    g = formen[""]
    for i in range(6):
        w = i * 1.05
        x, z = 8.6 * math.cos(w), 4.6 * math.sin(w)
        g.zug([(x, 14 + 2 * (i % 3), z), (x * 1.08, 12.6 + 2 * (i % 3), z), (x * 0.96, 11.4 + 2 * (i % 3), z)], 0.35, 0.35, s.hell)
    return formen, o


@einzel("kometenfaust")
def _(s, a, v):
    f = Form()
    # Komet: dunkler Kern mit Plasmarissen, vorn gepanzerte Knoechel, hinten der Schweif
    m = M["huelle_glatt"].mit(farbe=[adern(PLASMA, 2.8, 0.07, hof=PLASMA)], muster=[facetten(0.1, 2.2)])
    f.kugel(0, 0, 0, 4.4, m)
    for i, y in enumerate((-2.1, 0, 2.1)):
        for j, z in enumerate((-1.9, 0, 1.9)):
            d = 4.9 - 0.16 * (y * y + z * z)
            f.quader(d, y, z, 1.6, 1.75, 1.6, M["huelle"] if (i + j) % 2 else M["huelle_hell"], rz=-y * 4, ry=z * 4)
    f.quader(5.6, 0, 0, 1.4, 1.2, 1.2, s.hell, rx=45)
    f.ring(0.6, 0, 0, 4.5, 0.9, 1.2, M["huelle"], n=10, achse="x")
    f.ring(0.6, 0, 0, 4.2, 0.6, 1.6, s.glut, n=10, achse="x")
    for i in range(9):
        w = i * 2.4
        r = 1.0 + 0.28 * i
        y, z = r * math.sin(w), r * math.cos(w)
        l = 6.4 - 0.4 * i
        f.dorn((-2.6, y, z), (-3.4 - l, y * 0.7 + 0.8, z * 0.7), 1.5 - 0.06 * i, 1.2, s.hell if i % 3 == 0 else s.glut, n=2)
    return T.streitkolben(s, a, v, kopf=f, H=6, hy=16, aura=False)


# ================================================================ Schlichte Speere

@einzel("torspeer")
def _(s, a, v):
    k = s.spitze(11, 5.0, 2, v)
    # kleiner Torbogen unter dem Blatt, darin ein Schimmer
    for q in (-1, 1):
        k.zug([(q * 0.6, -1.4, 0), (q * 2.6, -1.2, 0), (q * 2.8, 1.4, 0), (q * 1.6, 3.0, 0)], 0.9, 0.9, M["eisen"])
    k.quader(0, 1.6, 0, 1.0, 1.0, 1.7, M["g_seele_hell"], rz=45)
    return T.speer(s, a, v, spitze=k)


@einzel("jagdspeer")
def _(s, a, v):
    f = Form()
    f.platte([(-0.6, 0), (0.6, 0), (2.2, 2.6), (1.5, 3.4), (2.0, 5.6), (0, 11.5), (-2.0, 5.6), (-1.5, 3.4), (-2.2, 2.6)], 0.9, M["dunkelstahl"].mit(farbe=[randfarbe(STAHL, 0.5, 0.2)]), rand=0.9, profil=prof_klinge(0.9, grat=0.3))
    f.kasten(-0.85, -3.4, -0.85, 0.85, 1.0, 0.85, M["leder"])
    for q, w, m in ((1, 16, M["stoff_gruen"]), (-1, -20, M["seide"]), (1, 34, M["stoff_rot"])):
        f.quader(q * 1.4, -4.2, 0.2 * q, 1.0, 4.2, 0.14, m.mit(muster=[rippen(0.8, 0.12)]), rz=w)
    f.dorn((0.6, -1.0, 0), (2.2, -2.6, 0), 0.9, 0.7, M["knochen"], n=2)
    f.dorn((-0.6, -1.0, 0), (-2.2, -2.6, 0), 0.9, 0.7, M["knochen"], n=2)
    return T.speer(s, a, v, spitze=f)


# ================================================================ Speere und Dreizacke

@einzel("achtbeiner")
def _(s, a, v):
    k = s.spitze(12, 5.4, 4, v)
    for q in (-1, 1):
        for i, (y, kx, ky, ex, ey) in enumerate(((-0.6, 3.4, 2.6, 5.4, 5.6), (-1.4, 3.8, 0.6, 6.4, 1.6), (-2.2, 3.6, -1.8, 6.0, -3.0))):
            k.bein((q * 0.6, y), (q * kx, ky), (q * ex, ey), 0.9, M["chitin_sp"], 0.5 * (1 - i))
    for x, y in ((-0.5, -0.2), (0.5, -0.2), (-0.3, 0.6), (0.3, 0.6)):
        k.quader(x, y, 0, 0.5, 0.5, 2.2, s.hell, rz=45)
    return T.speer(s, a, v, spitze=k)


@einzel("korallenspeer")
def _(s, a, v):
    s.schaft_m = M["koralle"]
    k = s.spitze(11, 4.8, 3, v)
    for w, y, h in ((40, 1.0, 5.0), (-46, 0.4, 4.6), (64, -2.0, 3.6), (-60, -2.6, 3.4)):
        s._koralle(k, (0.3 if w > 0 else -0.3, y), h, w, 1.0, 0.3 if w > 0 else -0.3)
    return T.speer(s, a, v, spitze=k)


@einzel("leviathanrippe")
def _(s, a, v):
    s.schaft_m = M["knochen"]
    f = Form()
    # gebogene Riesenrippe als Blatt, Barten und Tiefenlicht
    mitte = lambda y: 3.0 * math.sin(y / 17 * 2.4) - 1.6 * y / 17
    p = geschwungen(mitte, lambda t: 2.5 * (1 - 0.6 * t), 0, 17, 8)
    f.platte(p, 1.3, M["knochen"].mit(farbe=[mischung(TUERKIS, 4, -3, 0.3), randfarbe(PERLE, 0.5, 0.15)]), rand=1.1, profil=prof_klinge(1.0, kehle=0.4, mitte=lambda y: 3.0 * np.sin(y / 17 * 2.4) - 1.6 * y / 17, kehle_bis=12))
    for i in range(6):
        t = 0.14 + 0.1 * i
        x = mitte(17 * t) - 2.5 * (1 - 0.6 * t)
        f.dorn((x + 0.6, 17 * t, 0), (x - 2.6 + 0.2 * i, 17 * t + 1.0, 0), 1.1, 0.8, M["knochen"], n=2)
    for i in range(4):
        t = 0.1 + 0.15 * i
        f.quader(mitte(17 * t), 17 * t + 0.4, 0, 1.0 - 0.14 * i, 1.0 - 0.14 * i, 1.7, M["g_biolum"], rz=45)
    f.kugel(0, -0.8, 0, 1.6, M["muschel"], False)
    f.quader(0, -0.8, 0, 1.3, 1.3, 3.6, M["g_biolum_hell"], rz=45)
    s._koralle(f, (0.6, -1.2), 2.6, 80, 0.7, 0.3, 1)
    s.glut, s.hell = M["g_biolum"], M["g_biolum_hell"]
    return T.speer(s, a, v, spitze=f, y0=-20, y1=9)


@einzel("deichsel")
def _(s, a, v):
    f = Form()
    # Streitwagenrad hinter dem Blatt, Pferdebuegel
    k = s.spitze(11, 5.0, a, v)
    k.ring(0, -3.2, 0, 3.4, 0.8, 1.0, M["gold"], n=12)
    for i in range(4):
        k.quader(0, -3.2, 0, 6.4, 0.45, 0.7 - 0.05 * i, M["sandstein"], rz=45 * i)
    k.quader(0, -3.2, 0, 2.0, 2.0, 1.7, M["gold"])
    k.quader(0, -3.2, 0, 1.2, 1.2, 2.1, M["lapis"], rz=45)
    for q in (-1, 1):
        k.zug([(q * 0.6, -7.2, 0), (q * 3.6, -7.6, 0), (q * 5.2, -6.2, 0), (q * 4.8, -4.4, 0)], lambda t: 1.1 - 0.4 * t, 1.0, M["gold"])
        k.quader(q * 4.0, -9.4, 0.2, 0.9, 3.6, 0.14, M["stoff_rot"], rz=q * 8)
    return T.speer(s, a, v, spitze=k, y1=15, y0=-19)


@einzel("grabwaechter")
def _(s, a, v):
    k = s.spitze(12, 5.4, a, v)
    # Schakalkopf am Blattfuss
    for z, w in ((0.9, 0), (-0.9, 180)):
        k.add(Form().quader(0, 0.6, 0, 2.0, 2.2, 1.2, M["obsidian"]).quader(0, -0.2, 0.8, 1.0, 1.1, 1.8, M["obsidian"]).quader(-0.7, 2.4, -0.2, 0.7, 2.0, 0.5, M["obsidian"], rz=10)
              .quader(0.7, 2.4, -0.2, 0.7, 2.0, 0.5, M["obsidian"], rz=-10).quader(-0.5, 0.8, 0.55, 0.5, 0.35, 0.3, s.hell).quader(0.5, 0.8, 0.55, 0.5, 0.35, 0.3, s.hell)
              .quader(0, -0.9, 0.2, 2.4, 0.7, 1.4, M["gold"]), (0, 0, z), (0, w, 0))
    return T.speer(s, a, v, spitze=k)


@einzel("fischerdreizack")
def _(s, a, v):
    f, o = T.dreizack(s, a, v)
    for form in f.values():
        netz = M["seide"].mit(basis=0.5, alpha=alpha_netz(0.9, 0.2), deckend=False)
        form.quader(1.6, 6.4, 0.3, 4.2, 5.6, 0.08, netz, rz=14)
        form.quader(0, 8.8, 0, 1.9, 0.7, 1.9, M["seide"])
        form.quader(2.6, 3.4, 0.4, 0.9, 0.9, 0.9, M["kupfer"], 35, 0, 45)
    return f, o


@einzel("tiefenzorn")
def _(s, a, v):
    k = Form()
    m = M["tuerkis"].mit(farbe=[mischung(PERLE, 7, 16), randfarbe(PERLE, 0.5, 0.12)])
    k.platte(stationen((0, -0.7, 0.7), (4, -0.9, 0.9), (6.4, -1.9, 1.9), (9, -1.3, 1.3), (15.5, 0, 0)), 1.2, m, rand=0.8, profil=prof_klinge(0.8, grat=0.3))
    for q in (-1, 1):
        p = [(q * 0.4, -1.0), (q * 3.4, -1.2), (q * 5.4, 0.8), (q * 5.6, 4.4), (q * 4.8, 7.6), (q * 5.6, 8.0), (q * 5.0, 12.6), (q * 3.2, 8.2), (q * 3.9, 7.2), (q * 3.7, 4.0), (q * 2.8, 1.4), (q * 0.4, 1.0)]
        k.platte(p, 1.1, m, rand=0.8, profil=prof_klinge(0.8))
        k.platte([(q * 5.2, 1.4), (q * 8.2, 3.6), (q * 5.5, 4.6)], 0.5, M["muschel"], rand=0.6)
        k.platte([(q * 5.4, 5.0), (q * 7.4, 6.8), (q * 5.2, 7.2)], 0.5, M["muschel"], rand=0.5)
        s._koralle(k, (q * 1.2, -1.2), 3.0, q * 100, 0.8, 0.4, 1)
        k.quader(q * 4.7, 2.6, 0, 1.0, 1.0, 1.5, s.glut, rz=45)
    k.kasten(-0.24, 1.6, -0.7, 0.24, 11, 0.7, M["g_biolum_hell"])
    k.kugel(0, 0, 0, 1.9, M["perle"])
    k.quader(0, 0, 0, 1.4, 1.4, 4.2, M["g_biolum_hell"], rz=45)
    for i in range(6):
        w = i * 1.05
        k.quader(3.4 * math.cos(w), -2.0 + 0.6 * i, 3.4 * math.sin(w), 0.6, 0.6, 0.6, s.hell, 45, 0, 45)
    return T.dreizack(s, a, v, kopf=k, aura=False)


# ================================================================ Staebe

@einzel("irrlichtstab")
def _(s, a, v):
    f = Form()
    pts = [(0, -1.2, 0), (-0.6, 1.4, 0), (0.6, 3.8, 0), (2.6, 4.6, 0), (3.4, 3.4, 0)]
    f.zug(pts, lambda t: 1.2 - 0.5 * t, lambda t: 1.2 - 0.5 * t, M["holz"])
    f.balken((3.4, 3.6, 0), (3.4, 2.4, 0), 0.25, 0.25, M["eisen"])
    f.kasten(2.5, 2.0, -0.9, 4.3, 2.4, 0.9, M["eisen"])
    f.kasten(2.5, -0.6, -0.9, 4.3, -0.2, 0.9, M["eisen"])
    for x in (-1, 1):
        for z in (-1, 1):
            f.kasten(3.4 + x * 0.8 - 0.12, -0.4, z * 0.8 - 0.12, 3.4 + x * 0.8 + 0.12, 2.2, z * 0.8 + 0.12, M["eisen"])
    f.quader(3.4, 0.8, 0, 1.0, 1.0, 1.0, M["g_spore_hell"], 35, 0, 45)
    f.quader(-0.2, 2.2, 0, 1.6, 0.7, 1.6, M["leder"])
    return T.stab(s, a, v, kopf=f, kopfskala=1.35)


@einzel("sturmstab")
def _(s, a, v):
    f = Form()
    f.kasten(-0.4, 0, -0.4, 0.4, 8.0, 0.4, M["kupfer"])
    for y, r in ((1.6, 2.4), (3.6, 2.0), (5.4, 1.6)):
        f.ring(0, y, 0, r * 0.8, 0.5, 0.5, M["kupfer"], n=8, achse="y")
        f.quader(0, y, 0, r * 1.6, 0.3, 0.3, M["dunkelstahl"])
    f.quader(0, 8.4, 0, 1.5, 1.5, 1.5, s.hell, 35, 0, 45)
    for q in (-1, 1):
        f.zug([(q * 0.3, 7.8, 0), (q * 1.8, 6.8, 0.4), (q * 1.4, 5.6, 0.4), (q * 2.8, 4.4, 0)], 0.35, 0.35, s.hell)
    f.achtkant(-1.6, 0.6, 1.9, M["dunkelstahl"])
    return T.stab(s, a, v, kopf=f)


@einzel("gauklerstab")
def _(s, a, v):
    m = Maske()
    s.schaft_m = M["rotweiss"]
    f = Form()
    f.add(m.maske(1.0, M["g_sonne_hell"]), (0, 3.4, 0.3))
    f.add(m.maske(1.0, M["g_geist_hell"]), (0, 3.4, -0.3), (0, 180, 0))
    for i, q in enumerate((-1, 1)):
        f.zug([(q * 1.4, 5.6, 0), (q * 3.4, 7.2, 0), (q * 5.0, 5.8, 0)], lambda t: 2.0 - 1.0 * t, lambda t: 1.6 - 0.7 * t, (M["stoff_lila"], M["stoff_gruen"])[i])
        m.schelle(f, q * 5.0, 5.0, 0, 0.8)
    f.quader(0, 7.4, 0, 0.6, 2.4, 1.6, M["gold"], rz=0)
    # drei Wirkungen: Feuer, Frost, Gift
    for i, g in enumerate(("lava_hell", "eis_hell", "gift_hell")):
        w = 2.1 * i + 0.4
        f.quader(4.4 * math.cos(w), 2.0 + 0.8 * i, 3.4 * math.sin(w), 0.9, 0.9, 0.9, M["g_" + g], 35, 0, 45)
    f.achtkant(-1.6, 0.4, 1.9, M["gold"])
    return T.stab(s, a, v, kopf=f)


@einzel("orgelpfeife")
def _(s, a, v):
    f = Form()
    zinn = M["silber"].mit(basis=0.5)
    for i, (x, h) in enumerate(((-3.6, 6.0), (-2.2, 8.0), (0, 10.4), (2.2, 8.4), (3.6, 6.4))):
        r = 1.9 if x == 0 else 1.5
        f.achtkant(0.6, h, r, zinn, x=x)
        f.achtkant(h - 0.1, h + 0.5, r * 1.12, M["gold"], x=x)
        f.kasten(x - r * 0.3, 2.2, -r * 0.54, x + r * 0.3, 3.0, r * 0.54, s.glut)
        f.achtkant(-0.6, 0.7, r * 0.7, zinn, x=x)
    f.kasten(-4.8, 1.2, -0.8, 4.8, 1.8, 0.8, M["schwarzeisen"])
    f.kasten(-4.6, 4.4, -0.7, 4.6, 4.9, 0.7, M["gold"])
    f.platte([(-4.6, -0.2), (-3.0, -1.6), (3.0, -1.6), (4.6, -0.2)], 1.8, M["schwarzeisen"], rand=0.6)
    for q in (-1, 1):
        f.dorn((q * 4.6, 1.5, 0), (q * 6.6, 4.4, 0), 1.2, 0.9, M["schwarzeisen"])
    f.quader(0, 1.5, 0, 1.6, 1.6, 2.4, s.glut, rz=45)
    return T.stab(s, a, v, kopf=f, kopfskala=1.05)


@einzel("ventilstab")
def _(s, a, v):
    f = Form()
    f.achtkant(-0.6, 5.0, 1.8, M["kupfer"])
    f.achtkant(1.2, 3.4, 2.8, M["messing"])
    f.ring(0, 6.6, 0, 2.6, 0.7, 0.8, M["rotlack"], n=8)
    for i in range(2):
        f.quader(0, 6.6, 0, 5.0, 0.6, 0.6 + 0.06 * i, M["rotlack"], rz=45 + 90 * i)
    f.quader(0, 6.6, 0, 1.3, 1.3, 1.5, M["messing"])
    f.zug([(1.0, 2.2, 0), (3.2, 2.2, 0), (3.2, 4.4, 0)], 1.2, 1.2, M["kupfer"])
    f.achtkant(4.2, 5.0, 1.8, M["messing"], x=3.2)
    f.achtkant(4.8, 5.3, 1.1, s.glut, x=3.2)
    for i, (x, y, r) in enumerate(((3.4, 6.2, 1.1), (3.0, 7.4, 0.9), (3.8, 8.4, 0.7))):
        f.quader(x, y, 0, r, r, r, M["wolke"], 20 * i, 30, 20)
    f.zug([(-0.9, 1.6, 0), (-2.4, 1.2, 0), (-2.4, -1.2, 0), (-0.7, -1.2, 0)], 0.7, 0.7, M["kupfer"])
    f.quader(0, 2.3, 1.4, 1.6, 1.6, 0.4, M["porzellan"], rz=45)
    f.quader(0.2, 2.5, 1.6, 0.9, 0.25, 0.2, M["rotlack"], rz=45)
    return T.stab(s, a, v, kopf=f)


@einzel("totenlicht")
def _(s, a, v):
    f = Form()
    f.achtkant(-1.4, 1.0, 2.0, M["grabeisen"])
    for i in range(4):
        w = math.radians(90 * i + 45)
        f.zug([(1.0 * math.cos(w), 0.6, 1.0 * math.sin(w)), (2.2 * math.cos(w), 2.6, 2.2 * math.sin(w)), (1.5 * math.cos(w), 4.6, 1.5 * math.sin(w))], lambda t: 0.8 - 0.3 * t, 0.7, M["knochen"])
    f.quader(0, 1.6, 0, 1.8, 1.4, 1.8, M["wachs"])
    f.flamme(0, 2.0, 0, 3.2, 5.6, s.flamme)
    f.quader(0, 2.8, 0, 0.9, 1.2, 0.9, s.hell, 0, 45, 0)
    f.ring(0, 1.4, 0, 1.7, 0.5, 0.5, M["grabeisen"], n=8, achse="y")
    for q in (-1, 1):
        f.quader(q * 1.8, -1.0, 0, 0.2, 2.6, 0.2, M["eisen"], rz=q * 8)
        f.schaedel(q * 2.0, -2.8, 0, 0.8, M["knochen"], s.hell, M["holz_dunkel"])
    return T.stab(s, a, v, kopf=f)


@einzel("nordlichtstab")
def _(s, a, v):
    f = s.stabkopf(a, v)
    farben = ["spore", "eis", "leere", "spore", "biolum"]
    # wehende Lichtbaender
    for i in range(8):
        t = i / 7
        x = -6.0 + 12 * t
        z = 1.8 * math.sin(t * 7) - 1.4
        f.quader(x, 6.0 + 1.6 * math.sin(t * 5), z, 1.8, 5.0 + 1.6 * math.sin(t * 9 + 1), 0.16, M["g_" + farben[i % 5]], 0, 30 * math.cos(t * 7), 8 * math.sin(t * 6))
    return T.stab(s, a, v, kopf=f, kopfskala=1.1)


@einzel("kokonstab")
def _(s, a, v):
    f = Form()
    seide = M["seide"].mit(muster=[wickel(1.0, 0.16, True)])
    for y0, y1, b in ((0.2, 1.4, 2.4), (1.2, 2.8, 3.6), (2.6, 5.2, 4.4), (5.0, 6.8, 3.8), (6.6, 8.2, 2.6)):
        f.achtkant(y0, y1, b, seide)
    f.kasten(-0.4, 2.4, -2.3, 0.4, 6.0, 2.3, s.glut)
    f.quader(0.9, 4.4, 0, 0.5, 2.4, 4.5, s.glut, rz=20)
    for q in (-1, 1):
        f.bein((q * 0.8, -0.6), (q * 3.4, 0.6), (q * 2.6, 3.6), 0.8, M["chitin_sp"], 0.8)
        f.bein((q * 0.8, -0.8), (q * 3.6, -0.4), (q * 3.0, 2.0), 0.7, M["chitin_sp"], -1.0)
        f.bein((q * 1.0, 7.6), (q * 3.2, 9.4), (q * 4.4, 7.6), 0.7, M["chitin_sp"], 0.3)
    f.quader(0, 8.6, 0, 0.4, 1.4, 0.4, M["seide"])
    f.kasten(-1.0, -1.6, -1.0, 1.0, 0.4, 1.0, seide)
    return T.stab(s, a, v, kopf=f, kopfskala=1.15)


@einzel("obeliskenstab")
def _(s, a, v):
    f = Form()
    m = M["sandstein"].mit(farbe=[rahmen(GOLD, 0, 1, 0.1)])
    f.kasten(-2.2, -0.6, -2.2, 2.2, 0.4, 2.2, M["gold"])
    f.kasten(-1.7, 0.3, -1.7, 1.7, 3.6, 1.7, m)
    f.kasten(-1.5, 3.5, -1.5, 1.5, 6.6, 1.5, m)
    f.kasten(-1.3, 6.5, -1.3, 1.3, 9.0, 1.3, m)
    f.kasten(-1.05, 8.9, -1.05, 1.05, 9.8, 1.05, M["gold"])
    f.kasten(-0.75, 9.7, -0.75, 0.75, 10.5, 0.75, M["gold"])
    f.kasten(-0.4, 10.4, -0.4, 0.4, 11.3, 0.4, s.hell)
    zz = M["z_sonne"]
    f.kasten(-1.0, 0.6, -1.78, 1.0, 8.4, 1.78, zz, nur={"north", "south"})
    f.kasten(-1.78, 0.6, -1.0, 1.78, 8.4, 1.0, zz, nur={"west", "east"})
    for q in (-1, 1):
        f.add(s.fluegel(4.6, 4.6, q, 0.7), (q * 1.4, 0.2, 0))
    f.kasten(-1.8, 3.2, -1.8, 1.8, 3.7, 1.8, M["lapis"])
    f.kasten(-1.2, -1.8, -1.2, 1.2, -0.5, 1.2, M["lapis"])
    return T.stab(s, a, v, kopf=f, kopfskala=1.1)


@einzel("zwoelftes_siegel")
def _(s, a, v):
    f = Form()
    # Siegelscheibe, elf zerbrochene und ein heiles Siegel im Kreis
    f.platte(kreis(0, 4.8, 2.6, 10), 1.4, M["gold"], rand=0.9, schneide=0.8, profil=prof_flach(0.8, 0.22))
    f.auflage(-2.0, 2.8, 2.0, 6.8, 1.6, M["z_rubin"])
    f.ring(0, 4.8, 0, 4.2, 0.3, 0.4, M["gold"], n=12)
    for i in range(12):
        w = math.radians(90 - 30 * i)
        x, y = 4.9 * math.cos(w), 4.8 + 4.9 * math.sin(w)
        if i == 0:
            f.quader(x, y + 0.3, 0, 2.0, 2.0, 1.1, M["rubin"], rz=45)
            f.quader(x, y + 0.3, 0, 1.1, 1.1, 1.5, M["g_rubin_hell"], rz=45)
        else:
            f.quader(x, y, 0, 1.2, 1.0, 0.8, M["wachs"].mit(rampe=STOFF_ROT), rz=-30 * i + 12 * (i % 3))
    f.kasten(-0.8, -1.6, -0.8, 0.8, 2.4, 0.8, M["gold"])
    f.kasten(-0.95, 0.0, -0.95, 0.95, 0.6, 0.95, M["lapis"])
    return T.stab(s, a, v, kopf=f, kopfskala=1.1)


@einzel("ereignisstab")
def _(s, a, v):
    f = s.stabkopf(6, v)
    f.add(Form().ring(0, 0, 0, 4.7, 0.3, 0.14, M["g_sonne_hell"], n=12), (0, 4.6, 0), (40, 0, 22))
    for i in range(6):
        w = i * 1.05
        r = 4.6 + 0.5 * (i % 2)
        f.quader(r * math.cos(w), 4.6 + r * math.sin(w) * 0.8, 1.2 * math.sin(w * 2), 0.9, 1.5, 0.7, M["leere"], 30 * i, 20 * i, 40 * i)
    return T.stab(s, 6, v, kopf=f, aura=False)


# ================================================================ Boegen

@einzel("muenzwerfer")
def _(s, a, v):
    s = Schlicht(4, 1)
    s.schaft_m = M["holz_dunkel"]
    s.akzent = M["gold"]

    def arm(H, a_, v_, biege):
        f = Form()
        pts = s.armlinie(H, biege, 5)
        f.zug(pts, lambda t: 1.7 - 0.8 * t, lambda t: 1.4 - 0.5 * t, M["holz_dunkel"])
        for i, r in ((1, 1.5), (3, 1.2), (5, 1.0)):
            x, y, _z = pts[i]
            f.scheibe(x - 0.3, y, 0, r * 1.15, 1.4, M["gold"])
            f.quader(x - 0.3, y, 0, r * 0.9, r * 0.9, 1.7, M["gold"].mit(basis=0.35), rz=20)
        return f

    def pfeil():
        f = Form()
        f.kasten(-8, -0.22, -0.22, 3.4, 0.22, 0.22, M["gold"])
        f.scheibe(-8.4, 0, 0, 1.3, 0.5, M["gold"])
        f.quader(-8.4, 0, 0, 1.1, 1.1, 0.7, M["g_sonne_hell"], rz=45)
        return f

    z = Form().scheibe(-1.5, 0, 0, 2.0, 1.2, M["gold"]).quader(-1.5, 0, 0, 1.3, 1.3, 1.5, M["g_sonne_hell"], rz=45)
    return T.bogen(s, a, v, arm=arm, pfeil=pfeil, zusatz=z)


@einzel("rosendorn")
def _(s, a, v):
    d = DornReich()

    def arm(H, a_, v_, biege):
        f = s.wurfarm(H, a_, v_, biege)
        pts = s.armlinie(H, biege)
        f.add(d.rose(1.1), (pts[2][0] - 0.6, pts[2][1] + 0.6, 0))
        d.blatt(f, pts[4][0], pts[4][1], 150, 1.8)
        d.ranke(f, [(pts[0][0] + 0.8, pts[0][1], 0.2), (pts[1][0] - 0.8, pts[1][1], 0.5), (pts[3][0] + 0.7, pts[3][1], 0.3), (pts[4][0] - 0.5, pts[4][1], 0)], 0.5, False)
        return f
    s.schaft_m = M["dorn"]
    return T.bogen(s, a, v, arm=arm, zusatz=Form().add(d.rose(1.2), (-1.0, 0, 0)))


@einzel("steinschleuder")
def _(s, a, v):
    formen = {}
    for z, (zug, biege) in T.BOGENZUG.items():
        f = Form()
        f.achtkant(-9, 0.6, 1.8, M["holz_dunkel"])
        f.kasten(-1.05, -6.4, -1.05, 1.05, -2.0, 1.05, M["leder"])
        for q in (-1, 1):
            f.zug([(0, 0, q * 0.2), (0.2, 2.4, q * 2.0), (-0.2, 5.6, q * 2.9), (-0.4, 8.6, q * 3.0)], lambda t: 1.6 - 0.4 * t, lambda t: 1.6 - 0.4 * t, M["holz_dunkel"])
            f.quader(-0.4, 8.0, q * 3.0, 1.6, 0.7, 1.6, M["leder"])
            f.balken((-0.4, 8.2, q * 3.0), (1.2 + zug * 1.1, 7.8 - zug * 0.35, q * 0.9), 0.5, 0.3, M["leder_glatt"])
        f.quader(1.3 + zug * 1.1, 7.8 - zug * 0.35, 0, 0.5, 1.6, 2.2, M["leder_glatt"], rz=-10)
        f.quader(0.6 + zug * 1.1, 7.8 - zug * 0.35, 0, 1.6, 1.5, 1.6, M["stein"], 20, 30, 14)
        f.quader(0, 0.6, 0, 1.9, 0.8, 1.9, M["rost"], rz=6)
        s._zahn(f, (-0.6, -8.4, 0), (-2.4, -9.8, 0), 1.1)
        f.quader(0, -9.2, 0, 2.0, 1.0, 2.0, M["rost"])
        formen[z] = f
    return formen, {"tp": 0.8, "fp": 0.62, "griff": (0, -3.8, 0), "seiten": 2, "gui": (10, -62, -20)}


@einzel("skarabaeenbogen")
def _(s, a, v):
    g = Form()
    g.achtkant(-2.2, 2.2, 1.6, M["leder"])
    # Skarabaeus am Griff, Fluegel gehen in die Wurfarme ueber
    g.quader(-1.5, 0, 0, 2.2, 3.2, 2.6, M["lapis"])
    g.quader(-1.7, 0, 0, 2.4, 2.2, 2.2, M["lapis"])
    g.quader(-1.6, 2.0, 0, 1.6, 1.2, 1.8, M["gold"])
    g.kasten(-3.0, -1.6, -0.12, -0.4, 1.6, 0.12, M["gold"])
    g.quader(-2.9, 0.6, 0.8, 0.5, 0.8, 0.8, s.hell)
    g.quader(-2.9, 0.6, -0.8, 0.5, 0.8, 0.8, s.hell)
    for q in (-1, 1):
        for i in range(3):
            g.balken((-1.4, 1.0 - 1.0 * i, q * 1.2), (-2.4, 1.6 - 1.4 * i, q * 2.4), 0.4, 0.4, M["gold"])
        g.add(s.fluegel(5.4, 3.4, -1, 0.7), (-1.0, q * 1.2, 0), (0, 0, -60), spiegel="y" if q < 0 else "")
    return T.bogen(s, a, v, griff=g)


@einzel("letzter_funkspruch")
def _(s, a, v):
    z = Form()
    # Funkantenne und Schuessel
    z.ring(-2.2, 0, 0, 2.6, 0.5, 0.6, M["huelle_hell"], n=10, achse="x")
    z.quader(-1.8, 0, 0, 0.4, 3.8, 3.8, M["huelle"])
    z.quader(-1.75, 0, 0, 0.38, 3.8, 3.8, M["huelle"], rx=45)
    z.kasten(-4.4, -0.2, -0.2, -1.6, 0.2, 0.2, M["huelle_hell"])
    z.quader(-4.6, 0, 0, 0.9, 0.9, 0.9, M["g_rubin_hell"], 35, 0, 45)
    for i, r in enumerate((1.4, 2.2, 3.0)):
        z.ring(-5.4 - 0.9 * i, 0, 0, r, 0.22, 0.2, s.hell, n=6, achse="z", von=140, bis=220)
    for q in (-1, 1):
        z.balken((0.6, q * 2.6, 0.9), (0.8, q * 7.4, 2.2), 0.24, 0.24, M["silber"])
        z.quader(0.8, q * 7.6, 2.25, 0.6, 0.6, 0.6, M["g_rubin_hell"])
    return T.bogen(s, a, v, zusatz=z, aura=False)


@einzel("leerenbogen")
def _(s, a, v):
    z = Form()
    z.add(Form().ring(0, 0, 0, 2.6, 0.5, 0.2, s.glut, n=10), (-1.0, 0, 0), (0, 62, 0))
    z.kugel(-1.0, 0, 0, 1.2, Mat(LEERE, 0.08, kante=0.08), False)
    for i in range(5):
        w = i * 1.26
        z.quader(-2.0 + 2.2 * math.cos(w), 4.0 * math.sin(w), 1.6 * math.cos(w * 2), 0.7, 1.1, 0.6, M["leere"] if i % 2 else s.hell, 30 * i, 40 * i, 20 * i)

    def pfeil():
        f = Form()
        f.kasten(-9, -0.2, -0.2, 3.4, 0.2, 0.2, s.hell)
        f.quader(-9.0, 0, 0, 1.8, 1.8, 0.4, Mat(LEERE, 0.06, kante=0.1), rz=45)
        f.quader(-9.0, 0, 0, 1.0, 1.0, 0.6, s.glut, rz=45)
        f.quader(2.8, 0, 0, 1.6, 1.2, 0.14, M["leere"])
        return f
    return T.bogen(s, a, v, zusatz=z, pfeil=pfeil)


# ================================================================ Armbrueste

@einzel("signalarmbrust")
def _(s, a, v):
    z = Form()
    z.achtkant(-2.6, 1.0, 2.0, M["g_rubin_hell"], z=2.4)
    z.achtkant(0.8, 1.5, 2.4, M["messing"], z=2.4)
    z.achtkant(-3.2, -2.4, 2.4, M["messing"], z=2.4)
    for x in (-1, 1):
        z.kasten(x * 1.0 - 0.15, -2.8, 2.2, x * 1.0 + 0.15, 1.2, 2.6, M["messing"])
    z.kasten(-0.2, -1.4, 0.4, 0.2, -0.6, 1.6, M["messing"])
    return T.armbrust(s, a, v, zusatz=z)


@einzel("federarmbrust")
def _(s, a, v):
    z = Form()
    for q in (-1, 1):
        z.zahnrad(q * 2.2, 2.0, 0.2, 2.0, 1.0, M["messing"], 8, M["kupfer"], 0, n=8)
        for i in range(5):
            z.quader(q * 1.5, -6.4 + 1.1 * i, 0.4, 1.3, 0.45, 1.3, M["stahl"], rz=14)
        z.kasten(q * 1.5 - 0.2, -7.2, 0.2, q * 1.5 + 0.2, -1.2, 0.6, M["dunkelstahl"])
    z.zahnrad(0, -9.6, 1.4, 1.8, 0.7, M["kupfer"], 6, M["messing"], 0, n=6)
    z.quader(0, -9.6, 1.5, 0.8, 0.8, 1.2, s.glut, rz=45)
    z.achtkant(-0.6, 3.6, 1.2, M["messing"], z=2.4)
    z.quader(0, 3.8, 2.4, 0.9, 0.3, 0.9, s.glut)
    return T.armbrust(s, a, v, zusatz=z)


@einzel("blasrohr")
def _(s, a, v):
    formen = {}
    for z in T.ARMBRUSTZUG:
        f = Form()
        rohr = M["holz_dunkel"].mit(muster=[ringe(3.4, 0.2, 0.16)], farbe=[streifen(TANG, 6.8, 0.12, 1)])
        f.achtkant(-11, 12, 1.9, rohr)
        f.achtkant(11.6, 12.8, 2.4, M["knochen"])
        f.kasten(-0.5, 12.6, -0.5, 0.5, 12.95, 0.5, M["leder_dunkel"])
        f.achtkant(-12.6, -10.6, 2.5, M["knochen"])
        for y in (-4.0, 4.0):
            f.kasten(-1.1, y - 0.9, -1.1, 1.1, y + 0.9, 1.1, M["leder"])
        f.kasten(-0.6, -2.6, -2.8, 0.6, -1.4, -0.6, M["leder"])
        # Giftbeutel und Federn
        f.kugel(0, 1.0, -1.9, 1.1, s.glut, False)
        f.quader(0, 1.0, -1.0, 0.6, 1.0, 0.8, M["leder"])
        for i, (w, m) in enumerate(((20, M["blatt"]), (-18, M["stoff_rot"]), (2, M["seide"]))):
            f.quader(1.0 + 0.2 * i, 5.4 - 0.5 * i, 0.6 - 0.5 * i, 0.9, 3.8, 0.12, m, 0, 20, 160 + w)
        s._zahn(f, (0.8, 8.0, 0), (2.6, 9.4, 0), 0.9)
        s._zahn(f, (-0.8, 8.4, 0), (-2.4, 10.0, 0), 0.9)
        if z in ("zug1", "zug2", "pfeil", "rakete"):
            f.dorn((0, 12.6, 0), (0, 15.6, 0), 0.6, 0.6, M["knochen"], n=2)
            f.quader(0, 15.4, 0, 0.4, 0.7, 0.4, s.hell)
        formen[z] = f
    return formen, {"tp": 0.8, "fp": 0.6, "griff": (0, -1.4, 0), "seiten": 2, "gui": (12, -20, 45)}


@einzel("schwarmwerfer")
def _(s, a, v):
    z = Form()
    # Wabenstock auf dem Ruecken, Larven glimmen
    wabe = M["chitin_in"].mit(farbe=[flecken(BERNSTEIN, 0.6, 1.2)])
    for y0, y1, b in ((-7.6, -6.0, 3.0), (-6.2, -3.0, 4.6), (-3.2, 0.4, 5.2), (0.2, 2.4, 3.8)):
        z.achtkant(y0, y1, b, wabe, z=2.2, t=b * 0.8)
    for x, y, r in ((0, -4.6, 1.2), (1.3, -2.8, 1.0), (-1.3, -2.6, 1.0), (0, -1.0, 1.2), (1.2, 0.2, 0.8), (-1.0, -5.6, 0.8)):
        z.quader(x, y, 3.9, r, r, 1.0, s.hell, rz=30)
    for q in (-1, 1):
        for i in range(3):
            z.bein((q * 2.0, -5.4 + 2.6 * i), (q * 4.0, -5.0 + 2.8 * i), (q * 5.2, -7.0 + 3.0 * i), 0.7, M["chitin_in"], 1.4)
        z.zug([(q * 0.7, 8.4, 0.4), (q * 1.8, 10.2, 0.6), (q * 1.0, 11.8, 0.6)], lambda t: 1.0 - 0.5 * t, 0.8, M["chitin_in"])
    return T.armbrust(s, a, v, zusatz=z)


@einzel("sonnenarmbrust")
def _(s, a, v):
    z = Form()
    z.kugel(0, 7.2, 1.6, 1.7, s.hell)
    z.ring(0, 7.2, 1.2, 2.7, 0.6, 0.8, M["gold"], n=10)
    for i in range(9):
        w = math.radians(22.5 * i)
        z.dorn((3.0 * math.cos(w), 7.2 + 3.0 * math.sin(w), 1.2), (5.4 * math.cos(w) * (1 if i % 2 else 0.85), 7.2 + 5.4 * math.sin(w) * (1 if i % 2 else 0.85), 1.2), 1.1, 0.6, M["gold"], n=2)
    for q in (-1, 1):
        z.add(s.fluegel(4.2, 3.4, q, 0.6), (q * 1.0, -5.0, 0.2))
    z.auflage(-1.0, -5.0, 1.0, 3.0, 1.9, s.rune)
    return T.armbrust(s, a, v, zusatz=z)


# ================================================================ Schilde

@einzel("bollwerk")
def _(s, a, v):
    f = Form()
    p = [(-7.2, -11.5), (7.2, -11.5), (7.2, 9.6), (4.6, 11.8), (-4.6, 11.8), (-7.2, 9.6)]
    f.platte(p, 1.2, M["dunkelstahl"].mit(muster=[nieten(3)]), rand=1.5, schneide=1.5, z=1.5, profil=prof_flach(1.1, 0.2), randmat=M["stahl"])
    for y in (-6.4, 0.4, 7.0):
        f.kasten(-6.4, y - 0.8, 1.4, 6.4, y + 0.8, 2.6, M["stahl"])
        for x in (-5.2, -2.6, 2.6, 5.2):
            f.quader(x, y, 2.6, 0.8, 0.8, 0.8, M["messing"], rz=45)
    f.kasten(-1.1, -11, 1.4, 1.1, 11, 2.8, M["stahl"])
    f.quader(0, 0.4, 2.8, 4.0, 4.0, 1.6, M["silber"], rz=45)
    f.quader(0, 0.4, 3.0, 2.2, 2.2, 2.0, M["lapis"], rz=45)
    for x in (-5.0, 0, 5.0):
        f.kasten(x - 1.3, 10.8, 0.9, x + 1.3, 12.9, 2.2, M["dunkelstahl"])
    return T.schild(s, a, v, form=f)


@einzel("buntglasschild")
def _(s, a, v):
    f = Form()
    p = [(-6.2, -10.5), (6.2, -10.5), (6.2, 3.0), (4.8, 7.4), (0, 11.8), (-4.8, 7.4), (-6.2, 3.0)]
    f.platte(p, 1.0, M["schwarzeisen"], rand=1.2, schneide=1.7, z=1.4, profil=prof_flach(0.9, 0.2), randmat=M["schwarzeisen"].mit(farbe=[saum(GOLD, 0.45, 0.4)]))

    def glas(farbe):
        return Mat(R(farbe), 0.6, [facetten(0.14, 1.3), glanz(0.14, 4, 0.16)], licht=7, kante=0.3, ao=0.2)
    rot, blau = glas("#3a0610 #7a1020 #c02038 #ee5060 #ffa0a0"), glas("#081a50 #14389c #2a68dc #66a4ff #c4e0ff")
    gelb, gruen, lila, haut = glas("#6a3a04 #b4740c #f0b428 #ffe070 #fff8d0"), glas("#083a1c #127038 #2cac5c #74e09a #d4ffe0"), glas("#240a48 #4c1a88 #8040cc #b484f4 #e8d4ff"), glas("#7a4a30 #b07a58 #dcae8c #f4d8bc #fff4e4")
    # unbekannter Heiliger: Nimbus, Kopf, Gewand
    f.quader(0, 5.6, 2.0, 4.8, 4.8, 0.5, gelb)
    f.quader(0, 5.6, 2.0, 4.8, 4.8, 0.46, gelb, rz=45)
    f.quader(0, 5.4, 2.3, 2.2, 2.6, 0.5, haut)
    f.quader(0, 5.5, 2.42, 1.7, 0.4, 0.4, M["schwarzeisen"])
    f.platte([(-3.4, -9.2), (3.4, -9.2), (2.6, 0.5), (1.6, 3.8), (-1.6, 3.8), (-2.6, 0.5)], 0.6, blau, rand=0.8, z=2.1)
    f.platte([(-1.2, -9.2), (1.2, -9.2), (0.9, 2.6), (-0.9, 2.6)], 0.8, rot, rand=0.5, z=2.2)
    for q in (-1, 1):
        f.quader(q * 4.2, -6.6, 1.95, 2.2, 5.2, 0.4, gruen)
        f.quader(q * 4.2, -1.0, 1.95, 2.2, 5.2, 0.4, lila)
        f.quader(q * 4.0, 4.0, 1.95, 2.0, 3.6, 0.4, rot)
        f.kasten(q * 3.0 - 0.25, -9.8, 1.6, q * 3.0 + 0.25, 4.0, 2.4, M["schwarzeisen"])
        f.balken((q * 2.4, 1.0, 2.5), (q * 4.4, 3.2, 2.5), 1.0, 0.6, blau)
    for y in (-3.8, 1.7):
        f.kasten(-5.4, y - 0.25, 1.6, 5.4, y + 0.25, 2.36, M["schwarzeisen"])
    f.quader(0, -1.4, 2.7, 1.6, 1.6, 0.8, s.hell, rz=45)
    f.dorn((0, 11.0, 1.4), (0, 14.2, 1.4), 1.6, 1.2, M["schwarzeisen"])
    return T.schild(s, a, v, form=f)


@einzel("pulsschlag")
def _(s, a, v):
    f = Form()
    f.platte(s.schildform(a, v), 1.1, M["sandstein"], rand=1.5, schneide=1.45, z=1.5, profil=prof_flach(1.2, 0.2), randmat=M["gold"])
    # schlagendes Herz in goldenem Brustkorb
    herz = [(0, -5.4), (3.6, -1.0), (4.0, 1.6), (2.4, 3.6), (0.6, 2.6), (0, 1.6), (-0.6, 2.6), (-2.4, 3.6), (-4.0, 1.6), (-3.6, -1.0)]
    f.platte(herz, 2.2, M["g_rubin"], rand=1.4, schneide=0.6, z=2.4)
    f.quader(-1.4, 1.6, 3.0, 1.6, 1.6, 1.4, M["g_rubin_hell"], rz=20)
    f.quader(0.9, -0.6, 3.1, 1.2, 2.2, 1.2, M["g_rubin_hell"], rz=-30)
    for q in (-1, 1):
        f.zug([(q * 0.8, 3.0, 3.2), (q * 1.2, 5.4, 3.0), (q * 2.8, 6.8, 2.6)], 1.0, 1.0, M["fleisch"])
        for i in range(4):
            y = 3.4 - 2.4 * i
            f.zug([(q * 5.4, y + 0.6, 1.8), (q * 4.4, y + 0.4, 3.6), (q * 1.6, y - 0.4, 4.1)], lambda t: 1.0 - 0.3 * t, 0.7, M["gold"])
        f.add(s.fluegel(4.0, 3.2, q, 0.6), (q * 1.0, 6.6, 2.4))
    f.kasten(-0.5, -8.6, 1.6, 0.5, -5.0, 2.9, M["lapis"])
    f.quader(0, 8.2, 2.3, 2.0, 2.0, 1.4, M["lapis"], rz=45)
    f.quader(0, 8.2, 2.6, 1.0, 1.0, 1.4, s.hell, rz=45)
    for y in (-7.0, -8.6):
        f.kasten(-4.4, y - 0.35, 1.4, 4.4, y + 0.35, 2.3, M["lapis"])
    return T.schild(s, a, v, form=f, aura=False)


# ================================================================ Werkzeuge

@einzel("tiefenpicke")
def _(s, a, v):
    f = Form()
    for q in (-1, 1):
        f.zug([(q * 0.8, 1.2, 0), (q * 3.6, 1.4, 0), (q * 6.0, 0.2, 0)], lambda t: 2.1 - 0.4 * t, 1.8, M["dunkelstahl"])
        f.kristall((q * 5.4, 0.6, 0), (q * 9.4, -3.6, 0), 1.0, M["eis"])
        f.quader(q * 3.2, 1.4, 0, 1.0, 1.0, 2.2, M["g_eis_hell"], rz=45)
    f.kasten(-1.4, -0.8, -1.2, 1.4, 3.0, 1.2, M["dunkelstahl"])
    f.quader(0, 1.2, 0, 1.5, 1.5, 2.8, M["g_eis"], rz=45)
    f.dorn((0, 2.8, 0), (0, 5.2, 0), 1.6, 1.4, M["silber"], n=2)
    return T.werkzeug(s, a, v, f)


@einzel("wurzelhacke")
def _(s, a, v):
    d = DornReich()
    f = Form()
    f.zug([(0, 0, 0), (2.6, 0.9, 0), (5.4, 0.2, 0)], lambda t: 1.6 - 0.2 * t, 1.6, M["holz_dunkel"])
    f.platte([(4.6, 1.2), (6.6, 0.8), (7.0, -1.8), (6.0, -5.2), (4.9, -2.0)], 2.4, M["eisen"], rand=0.8, schneide=0.7, profil=prof_klinge(0.8))
    for y, z in ((0.6, 0.5), (-0.2, -0.5), (1.0, 0)):
        f.zug([(-0.4, y, z), (-2.4, y + 0.8, z), (-4.2, y - 0.4, z * 1.6), (-4.8, y - 2.4, z * 2)], lambda t: 0.9 - 0.5 * t, 0.8, M["holz_dunkel"])
    f.kasten(-1.1, -1.0, -1.0, 1.1, 1.9, 1.0, M["holz"])
    d.blatt(f, 0.4, 1.8, 60, 2.0)
    d.blatt(f, -0.6, 1.6, 120, 1.7)
    d.blatt(f, 2.4, 1.4, 80, 1.4)
    f.quader(0, 0.4, 0, 1.0, 1.0, 2.3, M["g_spore"], rz=45)
    return T.werkzeug(s, a, v, f)
