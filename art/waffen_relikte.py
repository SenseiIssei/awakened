"""Relikte als kleine 3D-Gegenstaende. Feste Entwuerfe je Id, sonst Form nach Stichwort, sonst Wahrzeichen des Reichs."""
import math

import numpy as np

from waffen_kern import Form, prof_flach, prof_klinge
from waffen_stil import *  # noqa: F401,F403
from waffen_stil import stationen, geschwungen, kreis, bezier
from waffen_einzeln import glocke
from waffen_reiche_a import Tide, Cog, Tomb, Goblin
from waffen_reiche_b import Spider, Crypt, Insect, Inferno
from waffen_reiche_c import Kette, DornReich, Maske, Spiegel, Pilz, Werft, zeilen

REL = {}


def relikt(id_):
    def f(fn):
        REL[id_] = fn
        return fn
    return f


# ================================================================ Bausteine

def muenze(r, t, m, rand=None, praegung=None, loch=False):
    f = Form()
    f.platte(kreis(0, 0, r, 12), t, m, rand=r * 0.3, schneide=1.25, profil=prof_flach(r * 0.2, 0.22), randmat=rand or m)
    if praegung is not None:
        f.add(praegung)
    return f


def auge(r, weiss, iris, pupille, lid=None):
    """Augapfel, Blick nach +Z."""
    f = Form()
    f.kugel(0, 0, 0, r, weiss)
    f.scheibe(0, 0, r * 0.82, r * 0.62, r * 0.44, iris)
    f.quader(0, 0, r * 0.9, r * 0.34, r * 0.84, r * 0.42, pupille)
    f.quader(r * 0.3, r * 0.3, r * 0.96, r * 0.22, r * 0.22, r * 0.3, M["perle"])
    if lid is not None:
        f.quader(0, r * 0.78, r * 0.1, r * 1.9, r * 0.5, r * 1.7, lid, rx=14)
        f.quader(0, -r * 0.84, r * 0.1, r * 1.8, r * 0.36, r * 1.6, lid, rx=-12)
    return f


def phiole(inhalt, stopfen, fassung, h=8.0, hell=None):
    f = Form()
    f.achtkant(0.6, h * 0.62, 4.4, inhalt)
    f.achtkant(0, 0.8, 4.8, fassung)
    f.achtkant(h * 0.6, h * 0.72, 4.0, M["glas"])
    f.achtkant(h * 0.7, h * 0.92, 2.2, M["glas"])
    f.achtkant(h * 0.88, h * 0.98, 2.7, fassung)
    f.achtkant(h * 0.94, h * 1.16, 1.7, stopfen)
    for i in range(4):
        w = math.radians(90 * i + 45)
        f.quader(2.25 * math.cos(w), h * 0.36, 2.25 * math.sin(w), 0.5, h * 0.66, 0.5, fassung, ry=-90 * i)
    for x, y, z, r in ((0.6, h * 0.3, 2.1, 0.7), (-0.7, h * 0.46, 2.1, 0.5), (0.2, h * 0.16, 2.15, 0.5)):
        f.quader(x, y, z, r, r, 0.5, hell or inhalt, rz=45)
    return f


def sanduhr(sand, rahmen_m, hell):
    f = Form()
    for y in (0, 9.2):
        f.achtkant(y, y + 1.2, 6.2, rahmen_m)
    f.achtkant(1.1, 3.0, 4.6, M["glas"])
    f.achtkant(2.9, 4.4, 3.2, M["glas"])
    f.achtkant(4.3, 5.9, 1.4, M["glas"])
    f.achtkant(5.8, 7.4, 3.2, M["glas"])
    f.achtkant(7.3, 9.3, 4.6, M["glas"])
    f.achtkant(1.0, 2.5, 4.8, sand)
    f.achtkant(6.4, 7.2, 3.4, sand)
    f.achtkant(7.1, 8.2, 4.8, sand)
    f.kasten(-0.5, 3.6, -0.75, 0.5, 6.6, 0.75, hell)
    for i in range(4):
        w = math.radians(90 * i + 45)
        f.kasten(2.7 * math.cos(w) - 0.4, 1.0, 2.7 * math.sin(w) - 0.4, 2.7 * math.cos(w) + 0.4, 9.4, 2.7 * math.sin(w) + 0.4, rahmen_m)
    return f


def buch(deckel, ecken, zeichen_f, offen=False):
    f = Form()
    if offen:
        for q in (-1, 1):
            f.add(Form().quader(q * 2.7, 0, 0, 5.4, 7.6, 0.7, deckel).quader(q * 2.6, 0, 0.7, 4.9, 7.0, 0.9, M["papier"].mit(farbe=[zeilen()])), (0, 0, 0), (0, -q * 16, 0))
        f.quader(0, 0, 0.1, 0.9, 7.6, 1.2, deckel)
        return f
    f.kasten(-3.0, -4.0, 0.9, 3.0, 4.0, 1.5, deckel)
    f.kasten(-3.0, -4.0, -1.5, 3.0, 4.0, -0.9, deckel)
    f.kasten(-3.3, -4.0, -1.3, -2.4, 4.0, 1.3, deckel)
    f.kasten(-2.6, -3.7, -1.0, 2.7, 3.7, 1.0, M["papier"].mit(muster=[rippen(0.4, 0.14, 2)]))
    for y in (-3.5, 3.5):
        f.quader(2.5, y, 0, 1.4, 1.4, 3.3, ecken)
        f.kasten(-3.5, y - 0.4, -1.6, -2.2, y + 0.4, 1.6, ecken)
    f.kasten(1.9, -0.6, -1.7, 3.3, 0.6, 1.7, ecken)
    f.quader(-0.2, 0.2, 1.5, 2.4, 2.4, 0.4, ecken, rz=45)
    f.quader(-0.2, 0.2, 1.6, 1.4, 1.4, 0.5, zeichen_f, rz=45)
    return f


def krone(m, stein, zacken=8, r=3.6, h=4.6):
    f = Form()
    f.ring(0, 0, 0, r, 0.7, 2.0, m, n=8, achse="y")
    for i in range(zacken):
        w = 2 * math.pi * i / zacken
        c, s = math.cos(w), math.sin(w)
        f.dorn((r * c, 0.8, r * s), (r * 1.12 * c, h * (1.0 if i % 2 == 0 else 0.7), r * 1.12 * s), 1.4, 0.8, m, n=2)
        if i % 2 == 0:
            f.quader(r * 1.1 * c, 0, r * 1.1 * s, 0.9, 0.9, 0.9, stein, 45, 0, 45)
    return f


def laterne(licht, m, ring_m=None):
    f = Form()
    f.achtkant(0, 1.0, 5.0, m)
    f.achtkant(6.4, 7.2, 5.0, m)
    f.achtkant(7.1, 8.4, 3.2, m)
    f.achtkant(8.3, 9.0, 1.4, m)
    f.achtkant(1.2, 6.2, 2.6, licht)
    for i in range(4):
        w = math.radians(90 * i + 45)
        f.kasten(2.0 * math.cos(w) - 0.35, 0.8, 2.0 * math.sin(w) - 0.35, 2.0 * math.cos(w) + 0.35, 6.6, 2.0 * math.sin(w) + 0.35, m)
    f.ring(0, 9.8, 0, 1.2, 0.4, 0.5, ring_m or m, n=8)
    return f


def knochen(l, b, m):
    f = Form()
    f.achtkant(-l / 2, l / 2, b, m)
    for s in (-1, 1):
        for q in (-1, 1):
            f.quader(q * b * 0.55, s * (l / 2 + b * 0.2), 0, b * 1.1, b * 1.2, b * 1.15, m, rz=q * s * 18)
    return f


def anhaenger(f, y, m, z=0.0):
    """Oese und kurze Kette ueber einem Stueck."""
    f.ring(0, y, z, 0.9, 0.4, 0.5, m, n=6)
    Kette().kette(f, (0, y + 0.8, z), (0.8, y + 3.2, z), 3, 0.7)
    return f


def rolle(m, enden, siegel):
    f = Form()
    f.achtkant(-3.6, 3.6, 2.4, m)
    for s in (-1, 1):
        f.achtkant(s * 3.9 - 0.5, s * 3.9 + 0.5, 1.8, enden)
        f.achtkant(s * 4.6 - 0.4, s * 4.6 + 0.4, 1.0, enden)
    f.kasten(-1.4, -0.7, -1.4, 1.4, 0.7, 1.4, M["stoff_rot"])
    f.quader(0, 0, 1.4, 1.5, 1.5, 0.5, siegel, rz=45)
    return f.dreh((0, 0, 90))


# ================================================================ ohne Reich

@relikt("glueckspfennig")
def _(s, a, v):
    p = Form().quader(0, 0.4, 0, 1.6, 2.2, 1.5, M["kupfer"].mit(basis=0.62)).quader(0.4, 0.2, 0, 1.4, 0.8, 1.45, M["kupfer"].mit(basis=0.62)).quader(0, -1.4, 0, 2.6, 0.9, 1.42, M["kupfer"].mit(basis=0.6))
    f = muenze(4.4, 1.0, M["kupfer"], M["kupfer"], p)
    f.add(muenze(3.2, 0.9, M["messing"]), (3.0, -3.2, -1.4), (0, 24, 10))
    return f


@relikt("irrlicht")
def _(s, a, v):
    f = Form()
    f.achtkant(0, 0.8, 4.6, M["kupfer"])
    f.achtkant(0.7, 5.6, 4.0, M["glas"].mit(alpha=lambda u: (u.i == 0) | (u.i == u.nw - 1) | (u.j == 0) | (u.j == u.nh - 1) | ((u.i + u.j * 2) % 7 == 0), deckend=False))
    f.kugel(0, 3.0, 0, 1.1, M["g_spore_hell"], False)
    f.flamme(0, 2.6, 0, 2.2, 2.8, M["f_spore"])
    f.achtkant(5.5, 6.3, 4.4, M["kupfer"])
    f.achtkant(6.2, 7.2, 2.4, M["holz"])
    f.ring(0, 7.8, 0, 1.0, 0.35, 0.4, M["eisen"], n=6)
    for x, y, z in ((1.2, 4.4, 0.6), (-1.0, 1.8, 0.8), (0.6, 1.4, -1.0)):
        f.quader(x, y, z, 0.4, 0.4, 0.4, M["g_spore_hell"])
    return f


@relikt("wegstein")
def _(s, a, v):
    f = Form()
    f.platte([(-3.4, -4), (3.0, -4.2), (4.2, -1), (3.4, 2.6), (0.8, 4.6), (-2.6, 3.8), (-4.2, 0.4)], 2.6, M["stein"], rand=1.2, schneide=0.7, profil=prof_flach(1.2, 0.22))
    f.platte([(0, 3.0), (1.8, 0.2), (0.6, 0.2), (0.6, -2.8), (-0.6, -2.8), (-0.6, 0.2), (-1.8, 0.2)], 2.9, M["g_sonne"], rand=0.5, schneide=0.96)
    return f


@relikt("seelenlaterne")
def _(s, a, v):
    f = Form()
    f.achtkant(0, 1.0, 5.4, M["dunkelstahl"])
    f.achtkant(6.4, 7.2, 5.4, M["dunkelstahl"])
    f.achtkant(7.1, 8.6, 3.4, M["dunkelstahl"])
    f.achtkant(8.4, 9.4, 1.4, M["silber"])
    f.flamme(0, 0.9, 0, 3.6, 5.6, M["f_seele"])
    f.schaedel(0, 3.0, 0.2, 1.2, M["g_seele"], M["leder_dunkel"], M["leder_dunkel"])
    for i in range(6):
        w = math.radians(60 * i)
        f.kasten(2.3 * math.cos(w) - 0.28, 0.8, 2.3 * math.sin(w) - 0.28, 2.3 * math.cos(w) + 0.28, 6.6, 2.3 * math.sin(w) + 0.28, M["dunkelstahl"])
    f.ring(0, 10.2, 0, 1.3, 0.4, 0.5, M["silber"], n=8)
    return f


@relikt("torsiegel")
def _(s, a, v):
    f = Form()
    f.platte(kreis(0, 0, 5.0, 12), 1.6, M["dunkelstahl"], rand=1.4, schneide=1.2, profil=prof_flach(1.0, 0.24), randmat=M["silber"])
    f.ring(0, 0, 0, 3.2, 0.5, 2.0, M["gold"], n=12)
    # Torbogen in der Mitte
    f.platte([(-1.4, -2.2), (1.4, -2.2), (1.4, 0.8), (0.8, 2.0), (0, 2.5), (-0.8, 2.0), (-1.4, 0.8)], 1.9, M["g_leere"], rand=0.5, schneide=0.9)
    for q in (-1, 1):
        f.kasten(q * 1.8 - 0.35, -2.4, -1.1, q * 1.8 + 0.35, 1.2, 1.1, M["silber"])
    f.kasten(-0.12, -2.2, -1.0, 0.12, 2.0, 1.0, M["g_leere_hell"])
    for i in range(8):
        w = math.radians(45 * i + 22)
        f.quader(4.2 * math.cos(w), 4.2 * math.sin(w), 0, 0.9, 0.9, 2.2, M["g_seele_hell"] if i % 2 else M["gold"], rz=45 * i)
    for i in range(4):
        w = math.radians(90 * i + 45)
        f.dorn((4.8 * math.cos(w), 4.8 * math.sin(w), 0), (6.8 * math.cos(w), 6.8 * math.sin(w), 0), 2.0, 1.4, M["silber"], n=2)
    f.add(Form().ring(0, 0, 0, 6.4, 0.25, 0.25, M["g_leere_hell"], n=12), (0, 0, 0), (24, 18, 0))
    return f


@relikt("kleeblatt")
def _(s, a, v):
    f = Form()
    for i in range(4):
        w = 45 + 90 * i
        b = Form().platte([(0, 0.3), (1.6, 1.0), (2.4, 2.6), (1.8, 3.9), (0.6, 4.0), (0, 3.2), (-0.6, 4.0), (-1.8, 3.9), (-2.4, 2.6), (-1.6, 1.0)], 0.7, M["blatt"].mit(farbe=[saum(BLATT, 0.8, 0.5, 0.25)]), rand=0.8, profil=prof_flach(0.6, 0.2))
        f.add(b, (0, 0.8, 0.06 * i), (14 * (-1) ** i, 0, w))
    f.zug([(0, 0.6, 0), (0.4, -2.4, 0.1), (1.4, -5.0, 0.2)], lambda t: 0.8 - 0.2 * t, 0.7, M["ranke"])
    f.quader(0, 0.8, 0, 1.0, 1.0, 1.2, M["g_spore"], rz=45)
    return f


@relikt("wetzstein")
def _(s, a, v):
    f = Form()
    f.kasten(-4.6, -1.4, -1.6, 4.6, 0.4, 1.6, M["stein"])
    f.kasten(-4.2, 0.3, -1.4, 3.4, 1.0, 1.4, M["stein"].mit(basis=0.62))
    f.kasten(-4.8, -2.2, -2.0, 4.8, -1.2, 2.0, M["holz"])
    f.balken((-3.0, 1.1, 0.4), (2.6, 1.1, -0.6), 0.3, 0.3, M["stahl"])
    for x, y, z in ((3.2, 1.8, 0.4), (3.9, 2.6, -0.3), (2.6, 2.4, -0.8)):
        f.quader(x, y, z, 0.4, 0.4, 0.4, M["g_glut_hell"], 45, 0, 45)
    return f.dreh((0, 25, 0))


@relikt("federkiel")
def _(s, a, v):
    f = Form()
    m = M["seide"].mit(muster=[rippen(0.7, 0.14)])
    f.zug([(-2.4, -6, 0), (-1.0, -2, 0), (0.6, 2, 0), (2.6, 6, 0)], 0.4, 0.4, M["knochen"])
    p = [(-1.0, -2.4), (0.6, -1.0), (2.4, 2.0), (3.4, 5.4), (2.9, 7.0), (1.2, 5.6), (-0.4, 3.0), (-1.4, 0.4)]
    f.platte(p, 0.4, m.mit(farbe=[mischung(STOFF_LILA, 3, 8)]), rand=0.8, profil=prof_flach(0.6, 0.14))
    f.dorn((-2.2, -5.4, 0), (-3.4, -8.0, 0), 0.8, 0.6, M["gold"], n=2)
    f.quader(-3.2, -8.4, 0, 0.7, 1.0, 0.7, M["tinte"], rz=20)
    return f


@relikt("lederbeutel")
def _(s, a, v):
    f = Form()
    m = M["leder_glatt"]
    f.kugel(0, 0, 0, 3.4, m)
    f.achtkant(-3.2, -2.0, 4.6, m)
    f.achtkant(2.4, 3.6, 3.0, m)
    f.achtkant(3.5, 4.0, 2.4, M["gold"])
    f.achtkant(3.9, 5.4, 3.8, m)
    f.quader(2.0, 2.0, 1.6, 0.4, 3.0, 0.4, M["seide"], rz=20)
    f.quader(0, 0.4, 3.4, 1.4, 1.4, 0.5, M["messing"], rz=45)
    for x, z in ((0.6, 0.4), (-0.8, -0.3), (0.1, -0.9)):
        f.quader(x, 5.5, z, 1.3, 0.5, 1.3, M["gold"], 20 * x, 30, 14)
    return f


@relikt("knieschoner")
def _(s, a, v):
    f = Form()
    for q, z in ((-1, 0.6), (1, -0.6)):
        t = Form()
        t.kugel(0, 0, 0, 2.2, M["leder_glatt"], False)
        t.quader(0, 0, 1.2, 3.0, 4.0, 1.4, M["leder_glatt"])
        t.quader(0, 0.2, 1.9, 1.8, 2.4, 0.7, M["eisen"])
        for y in (-1.6, 1.8):
            t.quader(0, y, -0.2, 4.6, 0.8, 2.6, M["leder_dunkel"])
            t.quader(1.6, y, 1.4, 0.8, 1.0, 0.4, M["messing"])
        f.add(t, (q * 2.5, q * 0.5, z), (0, 0, 8 * q))
    return f


@relikt("glockenschnur")
def _(s, a, v):
    f = Form()
    f.add(glocke(1.7, 4.2, M["messing"], M["gold"], M["leder_dunkel"]), (0, -4, 0))
    f.kugel(0, -4.4, 0, 0.8, M["dunkelstahl"], False)
    f.zug([(0, 0.2, 0), (0.5, 2.0, 0.2), (-0.5, 4.0, -0.2), (0.2, 6.0, 0)], 0.9, 0.9, M["leder_rot"].mit(muster=[wickel(1.0, 0.2)]), ueber=0.15)
    f.quader(0.1, 2.9, 0, 1.6, 0.8, 1.6, M["leder_rot"])
    f.quader(0.2, 6.4, 0, 1.8, 1.2, 1.8, M["leder_rot"])
    f.quader(1.6, -0.8, 0, 0.6, 2.8, 0.6, M["leder_rot"], rz=18)
    return f


@relikt("mondscheibe")
def _(s, a, v):
    f = Form()
    f.platte(kreis(0, 0, 4.8, 12), 1.0, M["tinte"], rand=1.2, schneide=1.3, profil=prof_flach(0.8, 0.2), randmat=M["silber"])
    # Mondphasen: Sichel leuchtet, Vollmond dahinter
    sich = []
    for i in range(9):
        w = math.radians(60 + 240 * i / 8)
        sich.append((3.6 * math.cos(w), 3.6 * math.sin(w)))
    for i in range(8, -1, -1):
        w = math.radians(60 + 240 * i / 8)
        sich.append((0.9 + 2.9 * math.cos(w) * 0.9, 2.9 * math.sin(w)))
    f.platte(sich, 1.6, M["g_mond"], rand=0.7, schneide=0.8)
    f.quader(1.6, 0.8, 0, 1.0, 1.0, 1.5, M["g_mond_hell"], rz=45)
    f.quader(2.6, -1.4, 0, 0.6, 0.6, 1.5, M["g_mond_hell"], rz=45)
    f.quader(1.4, 2.6, 0, 0.5, 0.5, 1.5, M["g_mond_hell"], rz=45)
    for i in range(8):
        w = math.radians(45 * i)
        f.quader(5.2 * math.cos(w), 5.2 * math.sin(w), 0, 1.1, 1.1, 1.1, M["silber"] if i % 2 else M["mond"], rz=45 * i + 45)
    f.add(Form().ring(0, 0, 0, 6.4, 0.3, 0.3, M["silber"], n=12), (0, 0, 0), (62, 20, 0))
    f.quader(5.6, 2.0, 2.6, 1.1, 1.1, 1.1, M["g_mond_hell"], 35, 0, 45)
    return f


@relikt("sonnensplitter")
def _(s, a, v):
    f = Form()
    f.kristall((0, -5, 0), (0.6, 6.4, 0.2), 2.0, M["g_sonne"], 0.4)
    f.kristall((-0.6, -4, 0.4), (-4.2, 2.6, 1.0), 1.1, M["sonne"], 0.45)
    f.kristall((0.6, -4, -0.4), (4.4, 1.6, -0.8), 1.2, M["sonne"], 0.45)
    f.kristall((0.4, -4, 0.6), (2.2, -0.4, 3.0), 0.8, M["g_sonne_hell"], 0.45)
    f.kasten(-0.5, -3, -1.4, 0.5, 3.4, 1.4, M["g_sonne_hell"])
    for i in range(10):
        w = math.radians(36 * i)
        r0, r1 = 5.4, 7.0 + 1.4 * (i % 2)
        f.dorn((r0 * math.cos(w), r0 * math.sin(w), -1.0), (r1 * math.cos(w), r1 * math.sin(w), -1.0), 1.2, 0.5, M["gold"], n=2)
    f.ring(0, 0, -1.0, 5.2, 0.5, 0.6, M["gold"], n=12)
    for i in range(5):
        w = i * 1.3
        f.quader(4.0 * math.cos(w), 3.6 * math.sin(w), 2.4, 0.5, 0.5, 0.5, M["g_sonne_hell"], 45, 0, 45)
    return f


@relikt("weltenkompass")
def _(s, a, v):
    f = Form()
    f.platte(kreis(0, 0, 5.2, 12), 1.8, M["gold"], rand=1.1, schneide=1.2, profil=prof_flach(0.8, 0.24))
    f.platte(kreis(0, 0, 3.9, 12), 2.1, M["tinte"].mit(farbe=[funkeln("#cfe8ff", 0.05), bl("#62c8ff")]), rand=1.0)
    # vierzackige Rose, schwebende Nadel
    for i in range(4):
        w = math.radians(90 * i)
        f.dorn((0.4 * math.cos(w), 0.4 * math.sin(w), 0), (3.6 * math.cos(w), 3.6 * math.sin(w), 0), 1.5, 2.5, M["silber"], n=2)
        w = math.radians(90 * i + 45)
        f.dorn((0.4 * math.cos(w), 0.4 * math.sin(w), 0), (2.3 * math.cos(w), 2.3 * math.sin(w), 0), 1.1, 2.4, M["gold"], n=2)
    f.dorn((-0.4, -0.5, 1.8), (2.2, 3.0, 1.8), 0.9, 0.4, M["g_rubin_hell"], n=2)
    f.dorn((0.4, 0.5, 1.8), (-2.2, -3.0, 1.8), 0.9, 0.4, M["g_seele_hell"], n=2)
    f.quader(0, 0, 1.8, 1.2, 1.2, 0.9, M["g_sonne_hell"], rz=45)
    # drei Weltenringe und vier kleine Welten
    f.add(Form().ring(0, 0, 0, 6.6, 0.4, 0.4, M["gold"], n=12), (0, 0, 0), (66, 0, 14))
    f.add(Form().ring(0, 0, 0, 7.4, 0.3, 0.3, M["silber"], n=12), (0, 0, 0), (50, 36, 0))
    f.add(Form().ring(0, 0, 0, 6.0, 0.3, 0.3, M["messing"], n=12), (0, 0, 0), (20, 70, 0))
    for i, (g, w, z) in enumerate((("lava_hell", 0.5, 2.0), ("eis_hell", 2.2, -1.6), ("gift_hell", 3.7, 2.2), ("leere_hell", 5.3, -2.0))):
        f.kugel(6.6 * math.cos(w), 6.2 * math.sin(w), z, 0.75, M["g_" + g], False)
    f.ring(0, 6.6, 0, 1.2, 0.5, 0.6, M["gold"], n=8)
    return f


def bl(farbe):
    return funkeln(farbe, 0.04, 90)


# ================================================================ Blutkathedrale

@relikt("blutphiole")
def _(s, a, v):
    f = phiole(M["g_rubin"], M["wachs"].mit(rampe=STOFF_ROT), M["gold"], 8, M["g_rubin_hell"])
    f.quader(0, 1.0, 2.5, 1.2, 2.2, 0.4, M["gold"])
    f.quader(0, 1.3, 2.5, 2.2, 0.8, 0.36, M["gold"])
    return f


@relikt("dornenkranz")
def _(s, a, v):
    f = Form()
    d = DornReich()
    n = 14
    for k, (r, hoch, ph) in enumerate(((4.4, 0.7, 0), (4.6, 0.7, 1.6))):
        pts = [((r + 0.5 * math.sin(i * 2.2 + ph)) * math.cos(2 * math.pi * i / n), hoch * math.sin(i * 1.8 + ph), (r + 0.5 * math.sin(i * 2.2 + ph)) * math.sin(2 * math.pi * i / n)) for i in range(n + 1)]
        f.zug(pts, 0.8, 0.8, M["dorn"])
        if k == 0:
            for i in range(0, n, 1):
                p = pts[i]
                w = math.atan2(p[2], p[0])
                f.dorn(p, (p[0] + 1.6 * math.cos(w), p[1] + (1.6 if i % 2 else -1.2), p[2] + 1.6 * math.sin(w)), 0.8, 0.6, M["dorn"], n=2)
    f.add(d.rose(1.5), (0, 0.6, 4.9))
    f.add(d.rose(1.0), (-3.4, 0.6, 3.4), (0, -40, 0))
    f.add(d.rose(1.0), (3.4, 0.4, 3.4), (0, 40, 0))
    for x in (-1.4, 1.2):
        f.quader(x, -1.6, 5.0, 0.5, 1.2, 0.5, M["g_rubin_hell"], rz=0)
    return f.dreh((28, 0, 0))


@relikt("rubinscherbe")
def _(s, a, v):
    f = Form()
    f.platte([(-2.6, -4.6), (1.4, -5.4), (3.4, -1.2), (2.2, 1.4), (3.0, 4.8), (-0.4, 5.6), (-3.2, 1.6)], 1.2, M["g_rubin"], rand=1.2, schneide=0.5)
    f.platte([(-1.6, -3.2), (1.0, -3.8), (2.0, -0.8), (1.2, 1.2), (1.6, 3.2), (-0.4, 3.8), (-1.8, 1.0)], 1.7, M["rubin"], rand=0.8)
    f.zug([(-2.8, -4.4, 0), (-3.3, 1.6, 0), (-0.4, 5.6, 0)], 0.7, 1.6, M["schwarzeisen"])
    f.zug([(0.4, 0.2, 0), (2.8, 4.8, 0)], 0.5, 1.9, M["schwarzeisen"])
    f.quader(4.4, -3.4, 0.6, 1.2, 1.8, 0.8, M["g_rubin_hell"], 10, 20, 30)
    return f


@relikt("wachsengel")
def _(s, a, v):
    f = Form()
    w = M["wachs"]
    f.achtkant(-5, -4, 4.4, M["gold"])
    f.achtkant(-4.1, -1.6, 3.8, w)
    f.achtkant(-1.8, 0.8, 3.0, w)
    f.achtkant(0.6, 2.0, 2.2, w)
    f.kugel(0, 3.0, 0, 1.3, w, False)
    for q in (-1, 1):
        f.platte([(q * 0.8, 0.2), (q * 2.4, -1.8), (q * 4.6, 0.4), (q * 5.4, 4.0), (q * 4.0, 3.4), (q * 2.6, 2.6)], 0.6, w.mit(muster=[faecher(0, 0, 14, 0.14, 200)]), rand=0.8, z=-0.8)
        f.quader(q * 0.9, 0.4, 1.0, 0.8, 2.4, 0.8, w, rx=-30, rz=q * 20)
        f.quader(q * 0.45, 3.1, 0.95, 0.3, 0.3, 0.3, M["leder_dunkel"])
        f.quader(q * 0.45, 2.3, 1.0, 0.25, 1.1, 0.3, M["g_rubin_hell"])
        f.quader(q * 1.7, -2.8, 1.0, 0.6, 2.4, 0.6, w)
    f.ring(0, 5.0, 0, 1.4, 0.3, 0.3, M["g_sonne_hell"], n=8, achse="y")
    f.flamme(0, 4.2, 0, 1.4, 2.2, M["f_rubin"])
    return f


# ================================================================ Uhrwerkfestung

@relikt("uhrfeder")
def _(s, a, v):
    f = Form()
    pts = []
    for i in range(22):
        w = i * 0.62
        r = 0.9 + 0.2 * i
        pts.append((r * math.cos(w), r * math.sin(w), 0))
    f.zug(pts, 0.4, 2.2, M["stahl"].mit(farbe=[streifen(KUPFER, 1.0, 0.2, 2)]), ueber=0.1)
    f.quader(0, 0, 0, 1.2, 1.2, 3.0, M["messing"], rz=20)
    f.quader(pts[-1][0], pts[-1][1], 0, 1.4, 1.4, 2.6, M["messing"], rz=30)
    f.quader(0, 0, 0, 0.6, 0.6, 3.3, M["g_glut_hell"], rz=45)
    return f


@relikt("zahnkranz")
def _(s, a, v):
    f = Form()
    f.zahnrad(0, 0, 0, 5.0, 1.6, M["messing"], 12, M["kupfer"], 3, n=12)
    f.quader(0, 0, 0, 1.6, 1.6, 2.8, M["g_glut_hell"], rz=45)
    f.zahnrad(5.0, -4.2, 0.6, 2.4, 1.2, M["kupfer"], 8, M["messing"], 0, n=8)
    f.zahnrad(-4.6, 4.4, -0.5, 1.9, 1.1, M["stahl"], 8, M["messing"], 0, n=8)
    f.add(Form().ring(0, 0, 0, 3.0, 0.3, 1.9, M["g_glut"], n=8), (0, 0, 0))
    return f


@relikt("messingauge")
def _(s, a, v):
    f = auge(3.6, M["messing"], M["g_glut"], M["leder_dunkel"])
    f.ring(0, 0, 2.2, 2.5, 0.7, 1.6, M["kupfer"], n=8)
    f.ring(0, 0, 3.2, 1.9, 0.4, 1.0, M["messing"], n=8)
    for i in range(4):
        w = math.radians(90 * i + 45)
        f.quader(2.5 * math.cos(w), 2.5 * math.sin(w), 3.0, 0.6, 0.6, 0.6, M["stahl"], rz=45)
    f.add(Form().achtkant(0, 2.4, 1.8, M["kupfer"]), (0, 0, -2.8), (-90, 0, 0))
    f.zahnrad(0, 0, -4.4, 1.8, 0.8, M["messing"], 8, M["kupfer"], 0, n=8)
    f.zug([(3.2, 0.4, 0), (4.6, 1.4, -0.4), (4.2, 3.0, -0.6), (2.0, 3.4, -0.4)], 0.5, 0.5, M["kupfer"])
    return f


@relikt("pendelgewicht")
def _(s, a, v):
    f = Form()
    f.balken((0, 6.4, 0), (0, 0, 0), 0.7, 0.5, M["messing"])
    f.platte(kreis(0, -1.4, 3.6, 12), 2.2, M["messing"], rand=1.2, schneide=0.7, profil=prof_flach(1.2, 0.24))
    f.ring(0, -1.4, 0, 2.2, 0.4, 2.5, M["kupfer"], n=8)
    f.quader(0, -1.4, 0, 1.8, 1.8, 2.7, M["g_glut"], rz=45)
    f.quader(0, 6.6, 0, 1.6, 1.0, 1.2, M["kupfer"])
    f.quader(0, 2.6, 0, 1.4, 0.8, 1.0, M["kupfer"])
    f.dorn((0, -4.8, 0), (0, -6.4, 0), 1.4, 1.2, M["messing"], n=2)
    return f


@relikt("letzte_stunde")
def _(s, a, v):
    f = Form()
    # Taschenuhr, Zeiger kurz vor zwoelf, Glas gesprungen
    f.add(Form().achtkant(-0.9, 0.9, 9.6, M["gold"]), (0, 0, 0), (90, 0, 0))
    f.platte(kreis(0, 0, 4.0, 12), 2.2, M["porzellan"], rand=1.0)
    f.ring(0, 0, 0, 4.4, 0.8, 2.6, M["gold"], n=12)
    for z in (-1, 1):
        for i in range(12):
            w = math.radians(90 - 30 * i)
            f.quader(3.1 * math.cos(w), 3.1 * math.sin(w), z * 1.15, 0.9 if i % 3 == 0 else 0.5, 0.32, 0.24, M["leder_dunkel"] if i else M["g_rubin_hell"], rz=90 - 30 * i)
        f.balken((0, 0, z * 1.3), (-0.3 * z, 2.8, z * 1.3), 0.4, 0.3, M["dunkelstahl"])
        f.balken((0, 0, z * 1.4), (-0.5 * z, 1.8, z * 1.4), 0.6, 0.3, M["g_rubin"])
        f.quader(0, 0, z * 1.4, 0.8, 0.8, 0.6, M["gold"], rz=45)
        f.zug([(0.8, -0.4, z * 1.3), (1.6, -1.6, z * 1.3), (1.2, -2.4, z * 1.3), (2.6, -3.0, z * 1.3)], 0.22, 0.3, M["g_sonne_hell"])
    f.achtkant(4.8, 5.8, 1.5, M["gold"])
    f.ring(0, 6.8, 0, 1.2, 0.4, 0.6, M["gold"], n=8)
    Kette().kette(f, (1.0, 7.4, 0), (5.6, 4.8, 0), 5, 0.7, 0.8)
    for i in range(6):
        w = 1.05 * i + 0.3
        f.quader(6.2 * math.cos(w), 5.8 * math.sin(w), 0.8 * (-1) ** i, 0.6, 1.0, 0.5, M["g_sonne_hell"] if i % 2 else M["messing"], rz=60 * i)
    return f


# ================================================================ Krypta

@relikt("kerzenstummel")
def _(s, a, v):
    f = Form()
    f.achtkant(-4.4, -3.6, 6.0, M["grabeisen"])
    f.ring(3.4, -3.4, 0, 1.2, 0.4, 0.6, M["grabeisen"], n=6)
    f.achtkant(-3.7, 0.6, 3.4, M["wachs"])
    f.achtkant(0.4, 1.0, 2.8, M["wachs"])
    for x, z, h in ((1.7, 0.4, 2.6), (-1.5, 0.8, 3.4), (0.4, 1.7, 2.0), (-0.6, -1.7, 2.4)):
        f.quader(x, 0.6 - h / 2, z, 0.8, h, 0.8, M["wachs"])
    f.quader(0, 1.4, 0, 0.3, 1.0, 0.3, M["leder_dunkel"])
    f.flamme(0, 1.4, 0, 2.2, 3.6, M["f_geist"])
    return f


@relikt("fingerknochen")
def _(s, a, v):
    f = Form()
    pts = [(-3.4, -4.6, 0), (-1.2, -1.6, 0.3), (1.2, 1.4, 0.2), (3.4, 4.2, 0)]
    for i in range(3):
        p, q = pts[i], pts[i + 1]
        f.balken(p, q, 1.8 - 0.3 * i, 1.6 - 0.3 * i, M["knochen"])
        f.quader(q[0], q[1], q[2], 2.2 - 0.4 * i, 1.8 - 0.3 * i, 1.9 - 0.3 * i, M["knochen"], rz=40)
    f.quader(pts[0][0], pts[0][1], 0, 2.4, 2.0, 2.2, M["knochen"], rz=40)
    f.dorn((3.2, 4.0, 0), (4.6, 6.2, 0), 1.2, 0.8, M["knochen"], n=2)
    f.ring(-0.2, -0.2, 0.3, 1.5, 0.6, 0.7, M["gold"], n=8, achse="x")
    f.quader(0.4, 1.2, 1.6, 0.9, 0.9, 0.9, M["g_geist_hell"], 35, 0, 45)
    f.flamme(4.4, 5.4, 0, 1.8, 2.4, M["f_geist"])
    return f


# ================================================================ Goblins

@relikt("rattenzahn")
def _(s, a, v):
    f = Form()
    f.zug([(-0.6, 4.2, 0), (0.6, 1.4, 0), (0.6, -1.8, 0)], lambda t: 2.8 - 0.6 * t, lambda t: 2.2 - 0.4 * t, M["knochen"])
    f.dorn((0.6, -1.6, 0), (-1.0, -6.0, 0), 2.2, 1.8, M["knochen"])
    f.quader(-0.6, 4.4, 0, 3.2, 1.6, 2.6, M["rost"], rz=14)
    f.kasten(-1.4, 2.4, -1.4, 1.9, 3.4, 1.4, M["leder"])
    f.ring(-0.9, 5.9, 0, 0.9, 0.35, 0.5, M["eisen"], n=6)
    f.quader(0.9, -0.4, 1.0, 0.5, 2.4, 0.4, M["walknochen"].mit(basis=0.4), rz=8)
    return f


@relikt("hortmuenze")
def _(s, a, v):
    f = Form()
    f.add(muenze(4.6, 1.2, M["gold"], M["gold"], Form().schaedel(0, 0.2, 0.2, 1.6, M["gold"].mit(basis=0.4), M["g_gruen_hell"], M["leder_dunkel"])), (0, 1.0, 0.8), (0, 0, 8))
    f.add(muenze(3.0, 0.9, M["messing"]), (-3.8, -3.4, -0.6), (30, 20, 0))
    f.add(muenze(2.8, 0.9, M["gold"]), (3.8, -3.8, -0.2), (40, -24, 0))
    f.quader(2.8, 3.6, 0.9, 1.6, 1.8, 1.6, M["leder_dunkel"], rz=36)
    return f


# ================================================================ Eispalast

@relikt("eisblume")
def _(s, a, v):
    f = Form()
    for ring, (n, r, w0, rx) in enumerate(((6, 4.6, 0, 18), (6, 3.2, 30, 40))):
        for i in range(n):
            b = Form().platte([(0, 0.4), (1.2, 1.6), (1.0, r * 0.8), (0, r), (-1.0, r * 0.8), (-1.2, 1.6)], 0.6, M["eis"], rand=0.6, profil=prof_flach(0.6, 0.2))
            f.add(Form().add(b, (0, 0, 0), (rx, 0, 0)), (0, 0, 0.3 * ring), (0, 0, 60 * i + w0))
    f.quader(0, 0, 1.6, 1.4, 1.4, 1.4, M["g_eis_hell"], 35, 0, 45)
    f.zug([(0, -0.6, -0.6), (0.4, -3.2, -0.9), (-0.4, -6.4, -0.6)], 0.6, 0.6, M["silber"])
    f.add(Form().platte([(0, 0), (1.8, 0.6), (3.0, 2.0), (1.2, 1.6)], 0.4, M["eis"], rand=0.5), (0.2, -4.4, -0.8))
    return f


@relikt("frostauge")
def _(s, a, v):
    f = auge(3.4, M["eis"], M["g_eis"], M["tinte"])
    for i in range(8):
        w = math.radians(45 * i + 12)
        f.kristall((2.6 * math.cos(w), 2.6 * math.sin(w), -0.6), ((5.2 + (i % 2)) * math.cos(w), (5.2 + (i % 2)) * math.sin(w), -1.8), 0.75, M["eis"])
    f.ring(0, 0, 1.6, 2.6, 0.5, 0.8, M["silber"], n=8)
    f.quader(0, 0, 4.0, 0.3, 1.8, 0.4, M["g_eis_hell"])
    return f


# ================================================================ Daemonenschloss

@relikt("glutkohle")
def _(s, a, v):
    f = Form()
    m = M["obsidian_lava"]
    f.kugel(0, 0, 0, 3.4, m)
    f.quader(1.4, 1.2, 1.0, 4.2, 3.6, 3.8, m, 20, 34, 14)
    f.quader(-1.6, -1.0, -0.6, 4.0, 3.8, 4.2, m, -14, 20, -22)
    for x, y, z, r in ((0.6, 1.6, 3.0, 1.3), (-2.0, 0.2, 2.2, 1.0), (1.8, -1.4, 2.4, 0.9), (0.4, 3.4, 0.2, 1.4)):
        f.quader(x, y, z, r, r, r, M["g_lava"], 30, 20, 45)
    f.flamme(0.4, 2.4, 0.4, 2.6, 3.4, M["f_lava"])
    return f


@relikt("daemonenhorn")
def _(s, a, v):
    f = Form()
    m = M["obsidian"].mit(muster=[ringe(1.2, 0.16)])
    pts = [(-4.4, -4.6, 0), (-1.4, -5.0, 0), (1.8, -3.6, 0), (3.8, -0.8, 0), (4.0, 2.6, 0), (2.4, 5.6, 0), (0.2, 7.2, 0)]
    f.zug(pts, lambda t: 3.8 * (1 - 0.82 * t), lambda t: 3.6 * (1 - 0.8 * t), m)
    f.add(Form().achtkant(-0.8, 0.8, 4.4, M["gold"]), (-4.6, -4.6, 0), (0, 0, 96))
    f.add(Form().achtkant(-0.4, 0.4, 3.2, M["g_lava_hell"]), (-5.4, -4.5, 0), (0, 0, 96))
    f.ring(0.6, -4.2, 0, 1.9, 0.5, 0.9, M["gold"], n=8, achse="x")
    f.zug([(-2.0, -4.6, 1.9), (1.4, -3.4, 1.8), (3.2, -0.6, 1.4), (3.6, 2.4, 1.0)], 0.4, 0.4, M["g_lava"])
    for i, (x, y) in enumerate(((2.4, -2.4), (4.6, 0.6), (4.4, 3.4))):
        f.dorn((x, y, 0), (x + 1.8, y - 0.8 + 0.9 * i, 0), 1.2 - 0.2 * i, 1.0, M["obsidian"], n=2)
    f.flamme(-5.2, -4.0, 0, 2.4, 3.0, M["f_lava"])
    Kette().kette(f, (-3.6, -2.8, 0), (2.0, 4.6, 0), 6, 0.7, 1.4)
    return f


# ================================================================ Ameisennest

@relikt("bernsteinkaefer")
def _(s, a, v):
    f = Form()
    # Kaefer im Bernsteinblock
    f.quader(0, 0, -0.4, 6.4, 8.0, 2.8, M["bernstein"])
    f.quader(0, 0, -0.4, 7.6, 6.0, 2.4, M["bernstein"])
    f.quader(0, -0.6, 1.2, 3.0, 4.2, 1.2, M["chitin_in"])
    f.kasten(-0.12, -2.8, 1.0, 0.12, 1.4, 1.95, M["bernstein"])
    f.quader(0, 2.2, 1.2, 2.0, 1.4, 1.0, M["chitin_in"])
    for q in (-1, 1):
        for i in range(3):
            f.zug([(q * 1.2, 1.2 - 1.4 * i, 1.2), (q * 2.6, 1.8 - 1.5 * i, 1.4), (q * 3.2, 0.4 - 1.6 * i, 1.2)], 0.4, 0.4, M["chitin_in"])
        f.dorn((q * 0.4, 2.8, 1.2), (q * 1.0, 4.2, 1.3), 0.6, 0.5, M["chitin_in"], n=2)
        f.quader(q * 0.7, 2.5, 1.6, 0.5, 0.5, 0.5, M["g_bernstein_hell"])
    f.quader(2.4, 3.0, 0.8, 1.2, 1.2, 1.0, M["g_bernstein_hell"], rz=20)
    return f


@relikt("fuehler")
def _(s, a, v):
    f = Form()
    for q in (-1, 1):
        pts = [(q * 0.6, -4.6, 0), (q * 1.4, -1.6, 0.4), (q * 2.2, 1.4, 0.2), (q * 4.0, 3.8, -0.2), (q * 5.8, 4.6, 0.2)]
        f.zug(pts, lambda t: 1.2 - 0.6 * t, lambda t: 1.1 - 0.5 * t, M["chitin_in"].mit(muster=[ringe(0.9, 0.2)]))
        f.quader(q * 6.0, 4.8, 0.2, 1.5, 1.5, 1.5, M["g_bernstein_hell"], 35, 0, 45)
        for i in (1, 2, 3):
            p = pts[i]
            f.dorn(p, (p[0] + q * 0.2, p[1] + 1.6, p[2] + 0.4), 0.6, 0.5, M["chitin_in"], n=2)
    f.quader(0, -5.0, 0, 3.4, 1.8, 2.2, M["chitin_in"])
    f.quader(0, -4.8, 0.9, 2.2, 0.8, 0.8, M["bernstein"])
    return f


# ================================================================ Spinnenhoehle

@relikt("seidenspule")
def _(s, a, v):
    f = Form()
    f.achtkant(-3.0, 3.0, 4.6, M["seide"].mit(muster=[ringe(0.8, 0.16), wickel(1.2, 0.1)]))
    for y in (-3.6, 3.6):
        f.achtkant(y - 0.6, y + 0.6, 6.2, M["chitin_sp"])
        f.achtkant(y - 0.75, y + 0.75, 2.0, M["g_gift"])
    f.zug([(2.2, -1.0, 1.4), (4.0, -2.2, 1.8), (4.8, -4.4, 1.2), (3.6, -6.0, 0.4)], 0.3, 0.3, M["seide"])
    f.quader(0, 0, 2.4, 0.9, 0.9, 0.4, M["g_gift_hell"], rz=45)
    return f.dreh((0, 0, 16))


@relikt("giftdruese")
def _(s, a, v):
    f = Form()
    f.kugel(0, -0.4, 0, 3.2, M["fleisch"].mit(rampe=STOFF_LILA))
    f.kugel(1.8, 1.8, 0.8, 1.7, M["fleisch"].mit(rampe=STOFF_LILA), False)
    for x, y, z, r in ((0.2, -0.8, 2.6, 2.0), (-2.0, 0.6, 1.4, 1.2), (2.0, 2.0, 1.8, 1.2), (0.8, -2.8, 0.8, 1.1)):
        f.quader(x, y, z, r, r, r, M["g_gift"], 20, 30, 40)
    f.zug([(-0.8, 2.2, 0), (-1.6, 4.0, 0.2), (-0.4, 5.4, 0.2)], lambda t: 1.4 - 0.5 * t, 1.1, M["fleisch"].mit(rampe=STOFF_LILA))
    for i, (x, y) in enumerate(((-0.2, 6.6), (0.4, 8.0), (-0.1, 9.2))):
        f.quader(x, y, 0.2, 0.9 - 0.2 * i, 1.2 - 0.2 * i, 0.9 - 0.2 * i, M["g_gift_hell"], rz=45)
    return f


# ================================================================ Ertrunkene Stadt

@relikt("perlauge")
def _(s, a, v):
    t = Tide()
    f = Form()
    f.add(Form().add(t._muschel(0, 0, 5.4, 1.4)), (0, 1.0, -1.6), (-14, 0, 0))
    f.add(Form().add(t._muschel(0, 0, 4.6, 1.4)), (0, -3.0, -0.2), (72, 0, 0))
    f.add(auge(2.4, M["perle"], M["g_biolum"], M["tinte"]), (0, 0.6, 0.8))
    return f


@relikt("gezeitenglas")
def _(s, a, v):
    f = Form()
    f.achtkant(0, 1.0, 6.0, M["muschel"])
    f.achtkant(0.9, 3.0, 5.2, M["tuerkis"].mit(licht=8))
    f.achtkant(2.9, 3.5, 5.0, M["g_eis"])
    f.zug([(-2.0, 3.4, 0.6), (-0.6, 4.4, 0.6), (0.8, 3.6, 0.6), (2.0, 4.6, 0.4)], 0.9, 1.6, M["g_eis_hell"])
    rand = lambda u: (u.i == 0) | (u.i == u.nw - 1) | (u.j == 0) | (u.j == u.nh - 1) | (u.i == 2)
    f.achtkant(3.4, 6.8, 5.3, M["glas"].mit(alpha=rand, deckend=False))
    f.achtkant(6.7, 7.6, 4.0, M["glas"])
    f.achtkant(7.5, 9.0, 2.4, M["glas"])
    f.achtkant(8.8, 10.4, 1.9, M["holz_bleich"])
    f.quader(0.8, 1.8, 2.7, 1.2, 0.8, 0.4, M["koralle"], rz=20)
    f.quader(-1.2, 4.8, 0.4, 1.0, 0.6, 0.3, M["perle"], rz=-20)
    f.ring(0, 8.2, 0, 1.7, 0.4, 0.5, M["tuerkis"], n=8, achse="y")
    return f


@relikt("ankerherz")
def _(s, a, v):
    f = Form()
    m = M["tuerkis"].mit(farbe=[flecken(ROST, 0.64, 2.0)])
    f.kasten(-0.7, -4.0, -0.7, 0.7, 4.0, 0.7, m)
    f.kasten(-3.0, 2.6, -0.6, 3.0, 3.6, 0.6, m)
    f.ring(0, 5.2, 0, 1.3, 0.6, 0.8, m, n=8)
    f.zug([(-5.0, -0.8, 0), (-4.2, -3.2, 0), (-2.0, -5.0, 0), (0, -5.4, 0), (2.0, -5.0, 0), (4.2, -3.2, 0), (5.0, -0.8, 0)], 1.3, 1.2, m)
    for q in (-1, 1):
        f.dorn((q * 4.6, -2.0, 0), (q * 5.6, 1.0, 0), 2.4, 1.0, m, n=2)
    f.platte([(0, -3.4), (2.4, -0.6), (2.2, 1.0), (1.0, 1.6), (0, 0.8), (-1.0, 1.6), (-2.2, 1.0), (-2.4, -0.6)], 2.4, M["koralle"], rand=0.9, schneide=0.65, profil=prof_flach(0.9, 0.22))
    f.quader(0, -0.6, 0, 1.3, 1.3, 2.9, M["g_rubin_hell"], rz=45)
    return f


@relikt("salzstein")
def _(s, a, v):
    f = Form()
    m = M["perle"].mit(farbe=[], muster=[facetten(0.12, 1.6)])
    for x, y, z, r, rx, ry, rz in ((0, -1, 0, 4.4, 10, 20, 8), (2.4, 1.0, 0.8, 3.0, 24, 40, 14), (-2.4, 0.4, 0.6, 3.2, -16, 30, -20), (0.4, 3.0, -0.6, 2.6, 30, 10, 30), (1.4, -2.8, 2.0, 2.2, 20, 60, 10)):
        f.quader(x, y, z, r, r, r, m, rx, ry, rz)
    f.quader(0.6, 0.6, 2.6, 0.9, 0.9, 0.6, M["g_perle_hell"], 20, 30, 45)
    f.quader(-1.6, 2.4, 1.6, 0.6, 0.6, 0.6, M["g_perle_hell"], 20, 30, 45)
    return f


# ================================================================ Titanengrab

@relikt("skarabaeusauge")
def _(s, a, v):
    f = Form()
    t = Tomb()
    f.quader(0, -0.8, 0, 4.6, 6.0, 3.0, M["lapis"])
    f.quader(0, -0.8, 0, 5.4, 4.4, 2.6, M["lapis"])
    f.quader(0, 2.8, 0, 3.4, 1.8, 2.4, M["gold"])
    f.kasten(-0.2, -3.8, 1.0, 0.2, 1.4, 1.8, M["gold"])
    f.kasten(-2.6, 1.2, 0.8, 2.6, 1.7, 1.75, M["gold"])
    f.quader(0, 4.6, 0, 2.6, 2.6, 1.6, M["gold"], rz=45)
    f.quader(0, 4.6, 0, 1.6, 1.6, 2.0, M["g_sonne_hell"], rz=45)
    f.quader(0, 4.6, 0, 0.4, 1.5, 2.2, M["tinte"])
    for q in (-1, 1):
        f.add(t.fluegel(5.4, 5.0, q, 0.7), (q * 1.8, 0.2, -0.4))
        for i in range(3):
            f.zug([(q * 2.2, 0.6 - 1.6 * i, 0.4), (q * 3.8, 0.0 - 1.7 * i, 0.6), (q * 4.2, -1.4 - 1.6 * i, 0.4)], 0.55, 0.5, M["gold"])
    return f


@relikt("stundensand")
def _(s, a, v):
    return sanduhr(M["sandstein"].mit(basis=0.62), M["gold"], M["g_sonne_hell"])


@relikt("titanenknochen")
def _(s, a, v):
    f = knochen(9, 2.4, M["knochen"])
    for y in (-2.6, 0, 2.6):
        f.achtkant(y - 0.5, y + 0.5, 3.0, M["gold"])
    f.auflage(-1.0, -2.0, 1.0, 2.0, 2.6, M["z_sonne"])
    f.quader(0, 0, 1.4, 1.2, 1.2, 0.8, M["lapis"], rz=45)
    f.quader(0.3, 5.4, 0, 0.6, 2.0, 2.7, M["g_sonne"], rz=14)
    return f.dreh((0, 0, -38))


@relikt("kanopendeckel")
def _(s, a, v):
    f = Form()
    # Schakalkopf als Deckel
    f.achtkant(-4.6, -3.4, 6.2, M["gold"])
    f.achtkant(-3.5, -2.0, 5.2, M["sandstein"])
    f.achtkant(-2.2, 0.4, 4.4, M["lapis"].mit(farbe=[streifen(GOLD, 1.3, 0.4, 1)]))
    f.quader(0, 1.6, 0, 3.6, 3.2, 3.4, M["obsidian"])
    f.quader(0, 1.0, 2.6, 1.8, 1.7, 3.0, M["obsidian"])
    f.quader(0, 1.6, 4.1, 1.0, 0.6, 0.5, M["leder_dunkel"])
    for q in (-1, 1):
        f.dorn((q * 1.3, 2.8, -0.4), (q * 1.9, 6.4, -0.4), 1.7, 1.0, M["obsidian"])
        f.quader(q * 1.1, 2.0, 1.75, 0.9, 0.5, 0.4, M["g_sonne_hell"], rz=q * 14)
        f.quader(q * 1.9, 0.6, 0.6, 0.6, 3.0, 2.2, M["gold"])
    return f


# ================================================================ Die Leere

@relikt("leerenauge")
def _(s, a, v):
    f = auge(3.2, M["leere"], M["g_leere"], Mat(LEERE, 0.05, kante=0.05))
    f.add(Form().ring(0, 0, 0, 4.8, 0.7, 0.3, M["g_leere"], n=12), (0, 0, 0), (64, 0, 18))
    f.add(Form().ring(0, 0, 0, 5.8, 0.4, 0.24, M["g_leere_hell"], n=12), (0, 0, 0), (64, 0, 18))
    for i in range(8):
        w = 0.785 * i
        f.quader(5.0 * math.cos(w), 4.6 * math.sin(w), 1.2 * math.sin(2 * w), 1.0, 1.7, 0.8, M["leere"] if i % 2 else M["g_leere_hell"], 30 * i, 20 * i, 45 * i)
    f.quader(0, 0, 3.4, 0.3, 2.6, 0.4, M["g_leere_hell"])
    return f


@relikt("staubglas")
def _(s, a, v):
    f = Form()
    f.achtkant(0, 0.9, 5.2, M["silber"])
    rand = lambda u: (u.i == 0) | (u.i == u.nw - 1) | (u.j == 0) | (u.j == u.nh - 1) | (u.i == u.nw - 3)
    f.achtkant(0.8, 6.6, 4.6, M["glas"].mit(alpha=rand, deckend=False, rampe=RISS, basis=0.6))
    f.achtkant(6.5, 7.4, 5.2, M["silber"])
    f.achtkant(7.3, 8.6, 2.2, M["leere"])
    for i in range(9):
        w = i * 2.4
        f.quader(1.2 * math.cos(w), 1.6 + 0.5 * i, 1.2 * math.sin(w), 0.7, 0.7, 0.7, M["g_leere_hell"] if i % 2 else M["leere"], 30 * i, 20 * i, 45)
    f.quader(0, 3.6, 0, 1.5, 1.9, 1.5, M["g_leere"], 20, 30, 40)
    return f


@relikt("bauplan")
def _(s, a, v):
    f = Form()
    blau = M["papier"].mit(rampe=LAPIS, basis=0.36, farbe=[gitter(LAPIS, 0.85), plan(RISS)])
    f.quader(0, 0, 0, 8.4, 9.6, 0.4, blau)
    for q in (-1, 1):
        f.add(Form().achtkant(-5.4, 5.4, 1.7, M["papier"].mit(rampe=LAPIS, basis=0.5)), (0, q * 5.0, 0.3), (0, 0, 90))
        for x in (-1, 1):
            f.add(Form().achtkant(-0.5, 0.5, 2.2, M["silber"]), (x * 5.4, q * 5.0, 0.3), (0, 0, 90))
            f.quader(x * 6.4, q * 5.0, 0.3, 0.9, 0.9, 0.9, M["g_leere_hell"], 35, 0, 45)
    # die gezeichnete Welt hebt sich ab, ein Stueck fehlt
    f.quader(0, 0.6, 1.8, 2.6, 2.6, 2.6, M["leere"], 35, 0, 45)
    f.add(Form().ring(0, 0, 0, 3.0, 0.25, 0.25, M["g_leere_hell"], n=12), (0, 0.6, 1.8), (66, 0, 10))
    f.quader(0, 0.6, 1.8, 1.4, 1.4, 1.4, M["g_leere_hell"], 35, 45, 45)
    for x, y, z in ((2.6, -2.6, 1.4), (-2.8, 2.8, 1.2), (-2.4, -3.0, 0.9), (3.0, 3.2, 1.0)):
        f.quader(x, y, z, 0.8, 0.8, 0.8, M["g_leere_hell"] if x > 0 else M["leere"], 20, 30, 45)
    return f


def gitter(rampe, t0):
    def f(u, rgb, t):
        if u.achse != 2:
            return rgb
        m = (np.floor(u.Q[:, 0] * 2) % 4 == 0) | (np.floor(u.Q[:, 1] * 2) % 4 == 0)
        rgb[m] = rampe(t[m] + 0.16)
        return rgb
    return f


def plan(rampe):
    def f(u, rgb, t):
        if u.achse != 2:
            return rgb
        r = np.hypot(u.Q[:, 0], u.Q[:, 1] - 0.6)
        m = (np.abs(r - 3.2) < 0.25) | ((np.abs(u.Q[:, 0]) < 0.2) & (r < 4)) | ((np.abs(u.Q[:, 1] + 3.6) < 0.2) & (np.abs(u.Q[:, 0]) < 3))
        rgb[m] = rampe(np.full(m.sum(), 0.85))
        return rgb
    return f


# ================================================================ Sternenwrack

@relikt("sternenkern")
def _(s, a, v):
    f = Form()
    f.quader(0, 0, 0, 3.4, 3.4, 3.4, M["g_plasma"], 35, 0, 45)
    f.quader(0, 0, 0, 3.0, 3.0, 3.0, M["g_plasma_hell"], 10, 45, 20)
    for i in range(6):
        d = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)][i]
        f.dorn(tuple(1.6 * x for x in d), tuple(5.4 * x for x in d), 1.6, 1.4, M["g_plasma_hell"], n=2)
    f.add(Form().ring(0, 0, 0, 4.2, 0.9, 0.8, M["huelle"], n=8), (0, 0, 0), (20, 30, 0))
    f.add(Form().ring(0, 0, 0, 5.0, 0.5, 0.5, M["huelle_hell"], n=12), (0, 0, 0), (74, 0, 24))
    return f


@relikt("schwerelinse")
def _(s, a, v):
    f = Form()
    f.platte(kreis(0, 0, 3.6, 12), 1.0, M["g_plasma"], rand=1.2, schneide=0.6)
    f.platte(kreis(0, 0, 2.2, 10), 1.5, M["spiegelglas"], rand=0.9, schneide=0.6)
    f.ring(0, 0, 0, 4.3, 1.0, 1.6, M["huelle"], n=12)
    for i in range(4):
        w = math.radians(90 * i + 45)
        f.quader(4.6 * math.cos(w), 4.6 * math.sin(w), 0, 1.4, 1.6, 2.1, M["huelle_hell"], rz=90 * i + 45)
    f.kasten(-0.8, -8.4, -0.7, 0.8, -4.6, 0.7, M["leder_blau"])
    f.quader(0, -8.6, 0, 1.9, 0.8, 1.7, M["huelle_hell"])
    f.quader(-0.8, 0.8, 0.9, 0.7, 1.6, 0.4, M["g_plasma_hell"], rz=-40)
    return f


@relikt("funkenspule")
def _(s, a, v):
    f = Form()
    f.achtkant(-5, -3.6, 5.6, M["huelle"])
    f.achtkant(-3.7, 3.0, 2.8, M["kupfer"].mit(muster=[ringe(0.7, 0.24, 0.36)]))
    f.achtkant(2.8, 3.6, 3.6, M["huelle_hell"])
    f.ring(0, 4.6, 0, 2.0, 1.2, 1.2, M["huelle_hell"], n=8, achse="y")
    f.kugel(0, 4.8, 0, 1.2, M["g_blitz"], False)
    for i in range(4):
        w = 1.57 * i + 0.4
        c, si = math.cos(w), math.sin(w)
        f.zug([(2.4 * c, 4.4, 2.4 * si), (3.6 * c, 5.6, 3.6 * si), (3.4 * c, 3.6, 3.4 * si), (4.8 * c, 2.2, 4.8 * si), (4.0 * c, -0.4, 4.0 * si), (2.4 * c, -3.4, 2.4 * si)], 0.32, 0.32, M["g_blitz_hell"])
    for i in range(4):
        w = math.radians(90 * i)
        f.quader(2.6 * math.cos(w), -4.3, 2.6 * math.sin(w), 1.0, 0.9, 1.0, M["g_plasma_hell"])
    f.flamme(0, 4.8, 0, 2.0, 3.4, M["f_plasma"])
    return f


@relikt("bordlog")
def _(s, a, v):
    f = buch(M["huelle"], M["huelle_hell"], M["g_plasma_hell"])
    f.quader(0.4, -2.4, 1.56, 3.0, 0.5, 0.3, M["g_plasma"])
    f.quader(-0.6, 2.8, 1.56, 1.8, 0.4, 0.3, M["g_plasma"])
    f.quader(0.6, -4.4, 0.2, 0.8, 2.4, 0.2, M["stoff_rot"])
    return f.dreh((0, 24, 6))


# ================================================================ Stichwoerter fuer neue Relikte

def _f_auge(s, a, v):
    f = auge(3.3, s.klinge_m, s.glut, M["leder_dunkel"], s.metall_m)
    f.ring(0, 0, -0.4, 4.0, 0.6, 0.9, s.akzent, n=10)
    return f


def _f_muenze(s, a, v):
    return muenze(4.4, 1.2, s.akzent, s.metall_m, Form().quader(0, 0, 0, 2.6, 2.6, 1.6, s.metall_m, rz=45).quader(0, 0, 0, 1.4, 1.4, 1.9, s.glut, rz=45))


def _f_phiole(s, a, v):
    return phiole(s.glut, s.akzent, s.metall_m, 8, s.hell if hasattr(s, "hell") else s.glut)


def _f_buch(s, a, v):
    return buch(s.stoff, s.metall_m, s.glut, offen=v.random() < 0.35).dreh((0, 22, 6))


def _f_krone(s, a, v):
    return krone(s.metall_m, s.glut, 8 if a < 5 else 10)


def _f_laterne(s, a, v):
    return laterne(s.glut, s.metall_m, s.akzent)


def _f_glocke(s, a, v):
    f = glocke(2.6, 6.2, s.metall_m, s.akzent, s.glut)
    f.kugel(0, -0.4, 0, 1.1, s.kern_m, False)
    f.ring(0, 7.2, 0, 1.2, 0.5, 0.7, s.akzent, n=8)
    f.quader(0, 3.0, 2.3, 1.4, 1.4, 0.6, s.glut, rz=45)
    return f


def _f_herz(s, a, v):
    f = Form()
    f.platte([(0, -5.0), (3.6, -1.0), (4.0, 1.8), (2.4, 3.8), (0.8, 3.2), (0, 2.0), (-0.8, 3.2), (-2.4, 3.8), (-4.0, 1.8), (-3.6, -1.0)], 3.0, s.akzent, rand=1.4, schneide=0.6, profil=prof_flach(1.2, 0.22))
    f.quader(0, 0, 0, 2.4, 2.4, 3.5, s.glut, rz=45)
    for q in (-1, 1):
        f.zug([(q * 0.8, 3.0, 0), (q * 1.4, 5.0, 0.3), (q * 2.8, 6.0, 0.2)], 1.0, 1.0, s.metall_m)
    f.ring(0, -0.4, 0, 4.6, 0.5, 0.6, s.metall_m, n=10)
    return f


def _f_schaedel(s, a, v):
    f = Form().schaedel(0, 0, 0, 2.8, s.akzent if s.name in ("CRYPT", "WAL", "GOBLIN") else M["knochen"], s.hell if hasattr(s, "hell") else s.glut, M["leder_dunkel"])
    f.quader(0, 2.6, 0, 4.6, 0.8, 4.6, s.metall_m)
    return f


def _f_ring(s, a, v):
    f = Form().ring(0, -1.0, 0, 3.4, 1.1, 1.7, s.metall_m, n=12)
    f.quader(0, 3.4, 0, 3.0, 1.2, 2.4, s.akzent)
    f.stein(0, 4.6, 0, 1.7, s.glut, fassung=s.akzent)
    return f


def _f_schluessel(s, a, v):
    f = Form()
    f.ring(0, 5.0, 0, 2.0, 0.9, 1.0, s.metall_m, n=8)
    f.quader(0, 5.0, 0, 1.4, 1.4, 1.3, s.glut, rz=45)
    f.achtkant(-5.0, 3.2, 1.3, s.metall_m)
    for y, l in ((-4.4, 2.6), (-3.0, 1.8), (-1.6, 2.4)):
        f.kasten(0.4, y - 0.5, -0.45, l + 0.4, y + 0.5, 0.45, s.akzent)
    f.achtkant(2.0, 2.9, 2.0, s.akzent)
    return f.dreh((0, 0, 30))


def _f_kelch(s, a, v):
    f = Form()
    f.achtkant(-5, -4.2, 4.6, s.metall_m)
    f.achtkant(-4.3, -1.0, 1.3, s.metall_m)
    f.achtkant(-2.9, -2.1, 2.1, s.akzent)
    f.achtkant(-1.1, 0.2, 3.4, s.metall_m)
    f.achtkant(0.1, 3.4, 5.2, s.metall_m)
    f.achtkant(2.8, 3.6, 4.4, s.glut)
    for i in range(4):
        w = math.radians(90 * i)
        f.quader(2.7 * math.cos(w), 1.8, 2.7 * math.sin(w), 1.0, 1.0, 1.0, s.juwel, 45, 0, 45)
    return f


def _f_maske(s, a, v):
    m = Maske()
    if s.name == "MASKE":
        return m.maske(1.4)
    f = Form()
    f.platte([(-3.4, 4), (3.4, 4), (4.2, 1), (3.0, -2.6), (0, -5), (-3.0, -2.6), (-4.2, 1)], 1.6, s.klinge_m, rand=1.2, schneide=0.7, profil=prof_flach(1.0, 0.2))
    for q in (-1, 1):
        f.quader(q * 1.7, 1.0, 0.8, 1.8, 0.8, 0.5, s.glut, rz=q * 16)
        f.dorn((q * 2.6, 3.6, 0), (q * 4.6, 7.0, 0), 1.6, 1.0, s.metall_m)
    f.quader(0, -0.6, 0.9, 0.9, 2.0, 0.7, s.metall_m)
    f.quader(0, -2.8, 0.8, 2.4, 0.5, 0.4, M["leder_dunkel"])
    return f


def _f_sanduhr(s, a, v):
    return sanduhr(s.akzent, s.metall_m, s.glut)


def _f_spiegel(s, a, v):
    f = Form()
    f.platte(kreis(0, 1.4, 4.0, 12, rx=0.84), 0.9, M["spiegelglas"], rand=1.1, profil=prof_flach(0.9, 0.14))
    f.ring(0, 1.4, 0, 3.8, 0.8, 1.3, s.metall_m, n=12)
    f.achtkant(-7.0, -2.4, 1.5, s.griff_m)
    f.quader(0, -7.2, 0, 1.6, 1.6, 1.6, s.akzent, 35, 0, 45)
    f.quader(0, 5.8, 0, 1.7, 1.7, 1.5, s.akzent, rz=45)
    f.balken((-1.4, -0.4, 0), (1.6, 3.2, 0), 0.4, 1.0, s.glut)
    return f


def _f_kristall(s, a, v):
    f = Form()
    for i, (x, z, h, r) in enumerate(((0, 0, 8.4, 1.7), (2.0, 0.6, 5.4, 1.1), (-1.9, 0.7, 5.0, 1.1), (0.6, -1.8, 4.6, 1.0), (-0.6, 1.9, 3.6, 0.9))):
        f.kristall((x * 0.5, -3.6, z * 0.5), (x * 1.3, -3.6 + h, z * 1.3), r, s.glut if i % 2 == 0 else s.klinge_m, 0.4)
    f.quader(0, -3.8, 0, 5.0, 1.6, 4.6, s.metall_m, ry=20)
    f.quader(0, -4.2, 0, 4.6, 1.2, 5.0, s.metall_m, ry=50)
    return f


def _f_feder(s, a, v):
    f = Spiegel().feder((-2.6, -6, 0), (3.0, 6.4, 0), 3.0)
    f.quader(-1.6, -3.8, 0, 1.4, 1.2, 1.4, s.akzent, rz=24)
    f.quader(-1.0, -2.4, 0, 0.9, 0.9, 1.3, s.glut, rz=45)
    return f


def _f_zahn(s, a, v):
    f = Form()
    f.zug([(-0.8, 4.0, 0), (0.6, 1.4, 0), (0.6, -1.6, 0)], lambda t: 3.0 - 0.6 * t, lambda t: 2.4 - 0.4 * t, M["knochen"])
    f.dorn((0.6, -1.4, 0), (-1.0, -6.0, 0), 2.3, 1.9, M["knochen"])
    f.achtkant(3.4, 4.8, 3.6, s.metall_m)
    f.quader(0, 4.0, 1.8, 1.2, 1.2, 0.6, s.glut, rz=45)
    return anhaenger(f, 5.8, s.metall_m)


def _f_knochen(s, a, v):
    f = knochen(9, 2.2, M["knochen"])
    for y in (-2.2, 2.2):
        f.achtkant(y - 0.5, y + 0.5, 2.8, s.metall_m)
    f.quader(0, 0, 0, 1.4, 1.4, 2.8, s.glut, rz=45)
    return f.dreh((0, 0, -36))


def _f_stein(s, a, v):
    f = Form()
    f.platte([(-3.4, -4), (3.0, -4.2), (4.2, -1), (3.4, 2.6), (0.8, 4.6), (-2.6, 3.8), (-4.2, 0.4)], 2.8, s.kern_m, rand=1.2, schneide=0.7, profil=prof_flach(1.2, 0.22))
    f.auflage(-2, -3, 2, 3, 2.9, s.rune)
    f.quader(0, 0, 0, 1.4, 1.4, 3.1, s.glut, rz=45)
    return f


def _f_rolle(s, a, v):
    return rolle(M["papier"], s.metall_m, s.glut).dreh((0, 20, 14))


def _f_kette(s, a, v):
    f = Form()
    k = Kette()
    k.kette(f, (-4.6, 3.4, 0), (4.6, 3.4, 0), 9, 1.3, 3.6)
    f.add(k.schloss(1.5), (0, -2.6, 0))
    return f


def _f_pilz(s, a, v):
    p = Pilz()
    f = Form()
    f.add(p.pilz(3.0, 3.6), (0, -5, 0))
    f.add(p.pilz(1.5, 2.2), (2.6, -5, 1.0), (0, 0, -14))
    f.add(p.pilz(1.2, 1.6), (-2.6, -5, 0.6), (0, 0, 16))
    f.quader(0, -5.2, 0, 7, 1.0, 5, M["myzel"], ry=14)
    return f


def _f_rose(s, a, v):
    d = DornReich()
    f = Form()
    f.add(d.rose(2.6), (0, 2.6, 0))
    d.ranke(f, [(0, 0.6, 0), (0.6, -2.0, 0.2), (-0.4, -4.4, 0), (0.4, -7.0, 0)], 0.9)
    d.blatt(f, 0.4, -2.0, 24, 2.8)
    d.blatt(f, -0.2, -3.8, 156, 2.6)
    return f


def _f_muschel(s, a, v):
    t = Tide()
    f = Form()
    f.add(t._muschel(0, 0, 5.2, 1.8))
    f.kugel(0, -1.6, 1.4, 1.4, s.glut, False)
    return f


def _f_zahnrad(s, a, v):
    f = Form().zahnrad(0, 0, 0, 4.8, 1.6, s.metall_m, 10, s.akzent, 4, n=10)
    f.quader(0, 0, 0, 1.4, 1.4, 2.8, s.glut, rz=45)
    return f


def _f_kompass(s, a, v):
    f = muenze(4.8, 1.8, s.metall_m)
    f.platte(kreis(0, 0, 3.5, 12), 2.1, M["tinte"], rand=1.0)
    for i in range(4):
        w = math.radians(90 * i)
        f.dorn((0.4 * math.cos(w), 0.4 * math.sin(w), 0), (3.2 * math.cos(w), 3.2 * math.sin(w), 0), 1.2, 2.5, s.akzent, n=2)
    f.dorn((0, 0, 1.6), (1.8, 2.4, 1.6), 0.9, 0.4, s.glut, n=2)
    f.ring(0, 5.8, 0, 1.0, 0.4, 0.6, s.metall_m, n=8)
    return f


def _f_horn(s, a, v):
    f = Form()
    pts = [(-4.4, -4.2, 0), (-1.4, -4.6, 0), (1.8, -3.2, 0), (3.8, -0.4, 0), (3.8, 3.0, 0), (2.2, 5.8, 0)]
    f.zug(pts, lambda t: 3.6 * (1 - 0.8 * t), lambda t: 3.4 * (1 - 0.78 * t), s.klinge_m)
    f.add(Form().achtkant(-0.8, 0.8, 4.2, s.metall_m), (-4.6, -4.2, 0), (0, 0, 96))
    f.add(Form().achtkant(-0.4, 0.4, 3.0, s.glut), (-5.4, -4.1, 0), (0, 0, 96))
    f.ring(3.6, 0.6, 0, 1.4, 0.5, 0.9, s.metall_m, n=8, achse="y")
    return f


def _f_segel(s, a, v):
    w = Werft()
    f = Form()
    f.add(w.steuerrad(4.2, 1.2))
    f.quader(0, 0, 0, 1.2, 1.2, 2.6, s.glut, rz=45)
    return f


def _f_puppe(s, a, v):
    f = Form()
    m = s.stoff
    f.kugel(0, 2.8, 0, 2.2, M["porzellan"], False)
    f.achtkant(-2.8, 1.2, 3.0, m)
    f.achtkant(-4.4, -2.6, 4.6, m)
    for q in (-1, 1):
        f.quader(q * 2.4, -0.4, 0, 1.2, 3.6, 1.2, m, rz=q * 24)
        f.quader(q * 0.8, 3.0, 1.9, 0.6, 0.8, 0.4, s.glut)
    f.quader(0, 1.9, 2.1, 1.6, 0.3, 0.3, M["leder_dunkel"])
    f.quader(0, 5.0, 0, 3.0, 1.0, 3.0, s.metall_m)
    f.quader(0, -0.6, 1.6, 1.0, 1.0, 0.5, s.akzent, rz=45)
    return f


def _f_kerze(s, a, v):
    f = Form()
    f.achtkant(-4.6, -3.8, 5.4, s.metall_m)
    f.achtkant(-3.9, 1.6, 3.0, M["wachs"])
    for x, z, h in ((1.5, 0.4, 3.0), (-1.4, 0.6, 2.2)):
        f.quader(x, 1.4 - h / 2, z, 0.7, h, 0.7, M["wachs"])
    f.quader(0, 1.9, 0, 0.3, 0.9, 0.3, M["leder_dunkel"])
    f.flamme(0, 2.0, 0, 2.4, 3.8, s.flamme)
    return f


def _f_wuerfel(s, a, v):
    f = Form()
    f.quader(0, 0, 0, 5.6, 5.6, 5.6, s.klinge_m, 18, 30, 10)
    f.quader(0, 0, 0, 5.0, 5.0, 6.0, s.akzent, 18, 30, 10)
    t = Form()
    for x, y in ((-1.4, 1.4), (1.4, -1.4), (0, 0)):
        t.quader(x, y, 2.9, 1.0, 1.0, 0.6, s.glut)
    for x, z in ((-1.3, 0), (1.3, 0)):
        t.quader(x, 2.7, z, 1.0, 0.5, 1.0, s.glut)
    t.quader(2.7, 0, 0, 0.5, 1.2, 1.2, s.glut)
    f.add(t, (0, 0, 0), (18, 30, 10))
    return f


def _f_anker(s, a, v):
    return REL["ankerherz"](s, a, v)


def _f_kompakt(s, a, v):
    """Wahrzeichen des Reichs auf kleinem Sockel."""
    f = Form()
    f.add(s.stabkopf(a, v), (0, 0, 0), skala=1.0)
    f.achtkant(-2.6, -1.4, 4.4, s.metall_m)
    f.achtkant(-3.4, -2.5, 5.4, s.akzent)
    return f


STICHWORT = [
    (("auge", "blick", "iris"), _f_auge), (("muenze", "pfennig", "taler", "groschen", "obolus", "dukat"), _f_muenze),
    (("phiole", "flasche", "flakon", "trank", "serum", "tinktur", "elixier", "tinte", "traene", "tropfen", "oel"), _f_phiole),
    (("buch", "folian", "log", "band", "kodex", "tagebuch", "register", "chronik", "katalog"), _f_buch), (("krone", "diadem", "kranz", "stirnreif"), _f_krone),
    (("laterne", "lampe", "leuchte", "licht", "windlicht"), _f_laterne), (("glocke", "schelle", "gong"), _f_glocke), (("herz",), _f_herz),
    (("schaedel", "totenkopf", "kopf"), _f_schaedel), (("ring", "siegelring", "reif"), _f_ring), (("schluessel", "dietrich", "schloss"), _f_schluessel),
    (("kelch", "pokal", "becher", "gral"), _f_kelch), (("maske", "laecheln", "grinsen", "gesicht", "nase"), _f_maske),
    (("sanduhr", "stunde", "uhr", "sand"), _f_sanduhr), (("spiegel", "linse", "brille", "monokel"), _f_spiegel),
    (("kristall", "splitter", "scherbe", "prisma", "zapfen", "stachel"), _f_kristall), (("feder", "kiel", "fluegel"), _f_feder),
    (("zahn", "fang", "kralle", "klaue", "barte"), _f_zahn), (("knochen", "wirbel", "rippe", "finger"), _f_knochen),
    (("rolle", "karte", "plan", "brief", "pergament", "seite", "vertrag", "kalender", "lesezeichen"), _f_rolle), (("kette", "fessel", "schelle", "handschelle"), _f_kette),
    (("pilz", "spore", "myzel", "hut", "morchel"), _f_pilz), (("rose", "bluete", "blume", "knospe", "samen", "dorn"), _f_rose),
    (("muschel", "perle", "schnecke"), _f_muschel), (("zahnrad", "getriebe", "kurbel", "propeller"), _f_zahnrad), (("kompass", "nadel", "sextant", "wind"), _f_kompass),
    (("horn", "floete", "pfeife"), _f_horn), (("segel", "steuer", "rad", "wolke"), _f_segel), (("puppe", "marionette", "engel", "figur", "statue"), _f_puppe),
    (("kerze", "docht", "wachs", "kohle", "glut"), _f_kerze), (("wuerfel", "los", "karten"), _f_wuerfel), (("anker", "haken"), _f_anker),
    (("stein", "tafel", "siegel", "amulett", "talisman", "rune", "brocken"), _f_stein),
]


def relikt_form(e, s, a, v):
    if e["id"] in REL:
        return REL[e["id"]](s, a, v)
    # Stichworte: erst Id und Name, dann Vorlage des bisherigen Aussehens
    def glatt(t):
        return t.lower().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
    for text in (glatt(e["id"]) + " " + glatt(e["name"]), glatt(e.get("flavor", ""))):
        treffer = []
        for worte, fn in STICHWORT:
            for w in worte:
                i = text.rfind(w)
                if i >= 0:
                    treffer.append((i + len(w), len(w), fn))
        if treffer and text.startswith(glatt(e["id"])):
            f = max(treffer, key=lambda t: (t[0], t[1]))[2](s, a, v)
            return zier(f, s, a, v)
    return zier(_f_kompakt(s, a, v), s, a, v)


def zier(f, s, a, v):
    """Mehr Aufwand bei hoher Seltenheit: Ringe, Funken, Strahlen."""
    lo, hi = f.grenzen()
    m = (lo + hi) / 2
    r = max(hi[0] - lo[0], hi[1] - lo[1]) / 2
    if a >= 4:
        for i in range(a - 1):
            w = 6.28 * i / (a - 1) + 0.4
            f.quader(m[0] + (r + 0.8) * math.cos(w), m[1] + (r + 0.6) * math.sin(w), 1.2 * (-1) ** i, 0.45, 0.45, 0.45, getattr(s, "hell", s.glut), 35, 0, 45)
    if a >= 5:
        f.add(Form().ring(0, 0, 0, r + 0.4, 0.4, 0.5, s.metall_m, n=12), tuple(m), (66, 0, 16))
    if a >= 7:
        # Strahlenkranz hinter dem Stueck
        z = float(lo[2]) - 0.4
        f.ring(m[0], m[1], z, r * 0.95, 0.9, 0.8, s.akzent, n=12)
        for i in range(12):
            w = math.radians(30 * i)
            l = r * (1.5 if i % 2 == 0 else 1.25)
            f.dorn((m[0] + r * 0.95 * math.cos(w), m[1] + r * 0.95 * math.sin(w), z), (m[0] + l * math.cos(w), m[1] + l * math.sin(w), z), 1.6, 0.6, s.metall_m if i % 2 else s.akzent, n=2)
            if i % 2 == 0:
                f.quader(m[0] + r * 1.02 * math.cos(w), m[1] + r * 1.02 * math.sin(w), z, 1.0, 1.0, 1.2, getattr(s, "hell", s.glut), rz=45 + 30 * i)
    return f
