"""Die Prunkstuecke: jedes von Hand entworfen. Gleiche Schnittstelle wie waffen_einzeln."""
import math

import numpy as np

import waffen_typen as T
from waffen_einzeln import einzel
from waffen_kern import Form, prof_flach, prof_klinge
from waffen_relikte import auge, buch, glocke, laterne
from waffen_stil import *  # noqa: F401,F403
from waffen_stil import stationen, geschwungen, kreis, bezier
from waffen_reiche_c import DornReich, Kette, Maske, Pilz, Spiegel, Werft, zeilen


def _cs(w):
    return math.cos(math.radians(w)), math.sin(math.radians(w))


# ================================================================ Blutkathedrale

@einzel("ablassarmbrust")
def _(s, a, v):
    z = Form()
    # Fensterrose ueber der Schiene, drei Bolzen, zwei Opferkerzen
    z.ring(0, 5.2, 2.2, 3.3, 0.8, 1.0, M["gold"], n=12)
    z.ring(0, 5.2, 2.2, 1.6, 0.4, 0.9, M["schwarzeisen"], n=8)
    for i in range(4):
        z.quader(0, 5.2, 2.2, 6.0, 0.4, 0.7 + 0.05 * i, M["schwarzeisen"], rz=45 * i)
    for i in range(8):
        c, si = _cs(45 * i + 22)
        z.quader(2.4 * c, 5.2 + 2.4 * si, 2.2, 1.0, 1.0, 0.5, s.glut if i % 2 else M["g_rubin_hell"], rz=45 * i)
    z.quader(0, 5.2, 2.4, 1.3, 1.3, 1.0, M["g_rubin_hell"], rz=45)
    z.kasten(-0.5, 1.4, 0.5, 0.5, 2.4, 2.4, M["gold"])
    for q in (-1, 0, 1):
        z.dorn((q * 1.5, 8.6, 0.4), (q * 2.6, 13.4 - abs(q) * 1.4, 0.4), 1.1, 0.9, M["schwarzeisen"])
        z.quader(q * 2.2, 11.4 - abs(q), 0.4, 0.5, 1.0, 1.0, s.glut, rz=45)
    for q in (-1, 1):
        z.achtkant(-9.8, -7.6, 1.2, M["wachs"], x=q * 1.9, z=0.6)
        z.flamme(q * 1.9, -7.7, 0.6, 1.3, 2.0, s.flamme)
        z.dorn((q * 1.2, 6.8, 0), (q * 4.0, 9.8, 0.6), 1.3, 0.9, M["gold"])
    z.schaedel(0, -5.6, 1.4, 0.95, M["knochen"], M["g_rubin_hell"], M["leder_dunkel"])
    return T.armbrust(s, 6, v, zusatz=z)


@einzel("kanzeldorn")
def _(s, a, v):
    k = Form()
    m = s._m()
    # Kathedralspitzen: Haupttrum und vier Nebentuerme
    k.platte(stationen((0, -1.0, 1.0), (3.4, -1.5, 1.5), (5.0, -2.2, 2.2), (6.4, -1.3, 1.3), (10, -1.2, 1.2), (16.5, 0, 0)), 1.1, m, rand=0.9, profil=prof_klinge(0.8))
    k.kasten(-0.28, 1.2, -0.68, 0.28, 12.4, 0.68, s.glut)
    k.quader(0, 5.0, 0, 1.8, 1.8, 1.4, M["gold"], rz=45)
    k.quader(0, 5.0, 0, 1.0, 1.0, 1.7, M["g_rubin_hell"], rz=45)
    for q in (-1, 1):
        k.dorn((q * 1.2, 0.4, 0), (q * 3.8, 9.6, 0), 1.7, 1.1, M["schwarzeisen"])
        k.dorn((q * 2.4, 0.2, 0.3), (q * 5.6, 5.8, 0.4), 1.4, 1.0, M["schwarzeisen"])
        k.dorn((0, 0.4, q * 1.2), (0, 7.4, q * 2.6), 1.4, 1.1, M["schwarzeisen"])
        k.quader(q * 3.9, 9.8, 0, 0.7, 0.7, 0.7, M["g_rubin_hell"], 35, 0, 45)
    # Kanzel
    k.achtkant(-2.6, -1.8, 5.4, M["gold"])
    k.achtkant(-1.9, 0.2, 4.4, M["schwarzeisen"])
    k.achtkant(0.1, 0.8, 5.2, M["gold"])
    for i in range(8):
        c, si = _cs(45 * i)
        k.kasten(2.2 * c - 0.3, -1.8, 2.2 * si - 0.3, 2.2 * c + 0.3, 0.2, 2.2 * si + 0.3, M["gold"] if i % 2 else M["schwarzeisen"])
        if i % 2 == 0:
            k.quader(2.0 * c, -0.8, 2.0 * si, 0.9, 1.3, 0.9, s.glut, ry=-45 * i)
    k.achtkant(-3.6, -2.5, 3.2, M["schwarzeisen"])
    for q in (-1, 1):
        k.flamme(q * 2.3, 0.7, 0, 1.3, 2.0, s.flamme)
        k.balken((q * 1.6, -2.6, 0), (q * 2.2, -8.6, 0.3), 1.2, 0.14, M["stoff_rot"], roll=8 * q)
    return T.speer(s, 5, v, spitze=k, aura=False, y1=12)


# ================================================================ Uhrwerkfestung

@einzel("kolbengabel")
def _(s, a, v):
    k = Form()
    for x, y, h in ((-4.2, 0, 5.0), (0, 1.4, 6.6), (4.2, 0, 5.0)):
        k.achtkant(y, y + 3.4, 2.6, M["messing"], x=x)
        k.achtkant(y + 0.4, y + 0.9, 2.9, M["kupfer"], x=x)
        k.achtkant(y + 2.6, y + 3.1, 2.9, M["kupfer"], x=x)
        k.kasten(x - 0.4, y + 1.2, -1.36, x + 0.4, y + 2.3, 1.36, s.glut)
        k.achtkant(y + 3.2, y + 5.2, 1.3, M["stahl"], x=x)
        k.platte([(x - 0.8, y + 5.0), (x + 0.8, y + 5.0), (x + 1.4, y + 6.4), (x, y + 5.4 + h), (x - 1.4, y + 6.4)], 0.9, M["stahl"].mit(farbe=[randfarbe(MESSING, 0.4, 0.1)]), rand=0.7, profil=prof_klinge(0.7))
    k.add(Form().achtkant(-5.2, 5.2, 2.0, M["kupfer"]), (0, -0.4, 0), (0, 0, 90))
    k.zahnrad(0, -0.4, 0, 2.6, 2.4, M["messing"], 10, M["kupfer"], 0, n=8)
    k.quader(0, -0.4, 0, 1.3, 1.3, 3.5, M["g_glut_hell"], rz=45)
    for q in (-1, 1):
        k.zahnrad(q * 5.4, -0.4, 0, 1.7, 1.2, M["messing"], 8, M["kupfer"], 0, n=6)
        k.zug([(q * 1.4, -1.0, 0.9), (q * 2.6, -2.4, 1.1), (q * 1.2, -4.0, 1.0)], 0.7, 0.7, M["kupfer"])
        k.quader(q * 2.2, 5.4, 0, 0.9, 0.9, 0.9, M["wolke"], 20, 30, 10)
        k.quader(q * 2.6, 6.4, 0.3, 0.6, 0.6, 0.6, M["wolke"], 40, 30, 10)
    k.scheibe(0, -3.0, 1.3, 1.3, 0.7, M["porzellan"])
    k.quader(0.2, -2.8, 1.7, 0.9, 0.25, 0.2, M["rotlack"], rz=40)
    return T.dreizack(s, 6, v, kopf=k, aura=False)


@einzel("unruhklinge")
def _(s, a, v):
    L = 26
    k = Form()
    # offener Rahmen mit Unruh und Spiralfeder, darueber die Klinge
    for q in (-1, 1):
        k.zug([(q * 1.2, -0.4, 0), (q * 3.8, 1.8, 0), (q * 3.8, 5.6, 0), (q * 1.6, 8.0, 0)], lambda t: 1.1, 1.3, M["messing"])
    k.ring(0, 3.8, 0, 2.6, 0.5, 0.8, M["gold"], n=12)
    for i in range(3):
        k.quader(0, 3.8, 0, 5.2, 0.4, 0.5 + 0.06 * i, M["gold"], rz=60 * i)
    for i in range(6):
        c, si = _cs(60 * i + 30)
        k.quader(2.9 * c, 3.8 + 2.9 * si, 0, 0.6, 0.9, 1.1, M["kupfer"], rz=60 * i + 30)
    pts = [((0.5 + 0.17 * i) * math.cos(i * 0.9), 3.8 + (0.5 + 0.17 * i) * math.sin(i * 0.9), 0.8) for i in range(9)]
    k.zug(pts, 0.25, 0.4, M["stahl"], ueber=0.06)
    k.quader(0, 3.8, 0, 1.0, 1.0, 2.2, M["g_glut_hell"], rz=45)
    p = stationen((7.4, -1.5, 1.5), (9.6, -2.6, 2.6), (16, -2.3, 2.3), (17, -1.5, 1.5), (18.2, -1.5, 1.5), (19.4, -2.3, 2.3), (L, 0, 0))
    k.platte(p, 1.0, M["stahl"].mit(farbe=[saum(MESSING, 0.8, 0.45)]), rand=1.0, profil=prof_klinge(1.0, kehle=0.6, kehle_bis=16))
    k.kasten(-0.4, 9.6, -0.6, 0.4, 16, 0.6, s.glut)
    for i in range(5):
        k.kasten(-0.75, 10.2 + 1.2 * i, -0.68, 0.75, 10.5 + 1.2 * i, 0.68, M["messing"])
    k.scheibe(0, 17.6, 0, 1.2, 1.4, M["kupfer"])
    k.quader(0, 17.6, 0, 0.8, 0.8, 1.7, M["g_glut_hell"], rz=45)
    k.kasten(-2.2, -0.8, -1.0, 2.2, 0.6, 1.0, M["messing"])
    return T.schwert(s, 6, v, L, 4, klinge=k, PB=12)


# ================================================================ Krypta

@einzel("sargnagler")
def _(s, a, v):
    f = Form()
    # Sarg als Schaft, Naegel im Deckel, Kreuz und Totenkopf
    p = [(-1.8, -12), (1.8, -12), (3.0, -2.0), (2.2, 4.6), (-2.2, 4.6), (-3.0, -2.0)]
    f.platte(p, 2.4, M["holz_dunkel"], rand=0.9, schneide=1.12, z=-0.2, profil=prof_flach(0.8, 0.2), randmat=M["grabeisen"])
    f.kasten(-0.4, -10, 0.9, 0.4, 1.8, 1.5, M["knochen"])
    f.kasten(-1.7, -3.0, 0.9, 1.7, -2.2, 1.46, M["knochen"])
    f.kasten(-0.6, 4.2, -0.8, 0.6, 9.0, 0.6, M["holz_dunkel"])
    f.kasten(-1.5, 5.6, -1.3, 1.5, 9.0, 0.9, M["grabeisen"])
    f.add(Form().schaedel(0, 0, 0, 1.7, M["knochen"], s.hell, M["leder_dunkel"]), (0, 7.4, 1.8), (-90, 0, 0))
    for x, y in ((-1.5, -10.8), (1.5, -10.8), (-2.4, -2.2), (2.4, -2.2), (-1.8, 3.6), (1.8, 3.6)):
        f.quader(x, y, 1.3, 0.7, 0.7, 0.7, M["eisen"], rz=45)
    f.kasten(-0.75, -5.2, -3.4, 0.75, -2.6, -1.3, M["leder_dunkel"])
    f.kasten(-0.25, -1.8, -2.6, 0.25, -0.4, -1.2, M["grabeisen"])
    for q in (-1, 1):
        f.balken((q * 1.6, 4.4, 0.2), (q * 2.2, 9.6, 0.4), 0.5, 0.5, M["eisen"])
        f.quader(q * 1.6, 4.2, 0.2, 1.1, 0.4, 1.1, M["eisen"])
        f.flamme(q * 2.6, -1.0, 0.9, 1.4, 2.4, s.flamme)
    f.kasten(-2.0, -9.4, -0.2, 2.0, -8.8, 1.2, s.glut)

    def nagel():
        b = Form()
        b.kasten(-0.35, 0, -0.35, 0.35, 7.0, 0.35, M["eisen"])
        b.dorn((0, 6.8, 0), (0, 9.8, 0), 0.8, 0.8, M["eisen"], n=2)
        b.quader(0, 0.2, 0, 1.3, 0.5, 1.3, M["eisen"])
        b.kasten(-0.4, 2.0, -0.4, 0.4, 2.6, 0.4, s.hell)
        return b
    return T.armbrust(s, 6, v, rumpf=f, bolzen=nagel())


@einzel("faehrstange")
def _(s, a, v):
    s.schaft_m = M["holz_dunkel"]
    k = Form()
    # Bugkopf eines Kahns mit Bootshaken, Geisterlaterne an der Kette, Muenze
    k.platte([(-1.2, -1.0), (1.2, -1.0), (2.2, 2.0), (1.6, 5.0), (3.4, 8.6), (3.0, 11.6), (1.6, 13.0), (2.2, 10.2), (0.2, 7.0), (-1.6, 4.4), (-1.8, 1.4)], 1.5, M["holz_dunkel"].mit(farbe=[randfarbe(GRABEISEN, 0.5, 0.3)]), rand=0.9, profil=prof_flach(0.9, 0.2))
    k.platte([(-0.4, 4.0), (-2.6, 5.4), (-4.6, 9.0), (-3.8, 13.6), (-2.6, 9.6), (-0.8, 7.4), (0.8, 6.6)], 1.0, s._m(), rand=0.8, profil=prof_klinge(0.8))
    k.add(Form().schaedel(0, 0, 0, 1.5, M["knochen"], s.hell, M["leder_dunkel"]), (0.2, 2.4, 1.1))
    k.add(Form().schaedel(0, 0, 0, 1.5, M["knochen"], s.hell, M["leder_dunkel"]), (0.2, 2.4, -1.1), (0, 180, 0))
    kt = Kette()
    kt.kette(k, (2.8, 11.0, 0), (5.2, 6.6, 0), 4, 0.8)
    k.add(laterne(M["g_geist"], M["grabeisen"]), (5.3, -0.4, 0), (0, 0, 0), 0.62)
    k.flamme(5.3, 1.2, 0, 1.8, 3.0, s.flamme)
    k.scheibe(0, -2.6, 1.0, 1.1, 0.6, M["gold"])
    k.quader(0, -2.6, 1.2, 0.8, 0.8, 0.7, M["leder_dunkel"], rz=45)
    k.kasten(-1.0, -4.4, -1.0, 1.0, -0.6, 1.0, M["leder_dunkel"])
    for q, l in ((-1, 4.4), (1, 5.6)):
        k.quader(q * 1.4, -4.0 - l * 0.4, 0.2 * q, 1.1, l, 0.12, M["stoff_lila"], rz=q * 10)
    formen, o = T.speer(s, 5, v, spitze=k, aura=False, y1=9)
    # Ruderblatt am unteren Ende (nur am langen Modell)
    formen[""].platte([(-0.8, -19), (0.8, -19), (2.2, -22.5), (1.8, -26), (-1.8, -26), (-2.2, -22.5)], 0.9, M["holz_dunkel"], rand=0.8, profil=prof_flach(0.8, 0.2))
    return formen, o


# ================================================================ Dornenglashaus

@einzel("rosenschere")
def _(s, a, v):
    f = Form()
    for q, m in ((-1, M["gruenglas"].mit(farbe=[randfarbe(RANKE, 0.5, 0.2)])), (1, M["silber"].mit(farbe=[randfarbe(ROSE, 0.45, 0.1)]))):
        b = Form()
        b.platte([(-1.0, -0.4), (0.9, -0.4), (1.5, 3.0), (1.2, 9.0), (0.0, 17.0), (-0.6, 9.0)], 0.8, m, rand=0.8, profil=prof_klinge(0.8, grat=0.25))
        b.zug([(0, -0.2, 0), (-0.4, -3.0, 0), (-1.0, -5.0, 0)], 1.2, 1.0, M["ranke"])
        b.ring(-1.6, -7.6, 0, 2.4, 0.9, 1.0, M["dorn"], n=8)
        b.dorn((-3.9, -7.6, 0), (-5.4, -8.6, 0), 1.0, 0.8, M["dorn"], n=2)
        b.dorn((-1.6, -10.0, 0), (-1.0, -11.8, 0), 1.0, 0.8, M["dorn"], n=2)
        f.add(b, (0, 0, 0.35 * q), (0, 0, -q * 13), spiegel="x" if q > 0 else "")
    f.add(s.rose(1.9), (0, 0.4, 0))
    s.ranke(f, [(-0.8, -4.0, 0.8), (1.2, -2.0, 0.9), (2.4, 1.6, 0.6), (1.6, 4.6, 0.8), (2.8, 7.4, 0.4)], 0.8)
    s.ranke(f, [(0.8, -4.0, -0.8), (-1.4, -1.6, -0.9), (-2.4, 2.0, -0.6), (-1.8, 5.6, -0.7)], 0.7)
    f.add(s.rose(1.0), (2.9, 8.0, 0.4))
    f.add(s.rose(0.9), (-1.9, 6.2, -0.6))
    f.add(s.rose(0.9), (-2.2, -5.4, 0.2))
    for x, y, w in ((2.6, 2.2, 10), (-2.4, 3.2, 170), (1.4, -4.0, -30), (-2.6, -2.0, 200)):
        s.blatt(f, x, y, w, 2.0)
    for x, y in ((3.4, 12.0), (-2.8, 12.4), (0.6, 14.6)):
        f.quader(x, y, 0.4, 0.9, 0.7, 0.2, M["rose"], 30, 40 * x, 30)
    # Hand am Griff: die Ringe liegen unter der Griffmitte
    f.schieb(0, 7.0, 0)
    return {"": f}, {"tp": 0.76, "fp": 0.56, "griff": (0, 1.0, 0), "seiten": 3}


@einzel("rosengitter")
def _(s, a, v):
    f = Form()
    p = [(-6.4, -11), (6.4, -11), (6.4, 4), (4.6, 8.6), (0, 12), (-4.6, 8.6), (-6.4, 4)]
    f.platte(p, 0.7, M["gruenglas"], rand=1.2, schneide=2.2, z=1.4, profil=prof_flach(0.9, 0.18), randmat=M["holz_bleich"])
    for i in range(-2, 3):
        f.quader(i * 2.6, -0.6, 1.95, 0.55, 19 - abs(i) * 1.6, 0.6, M["holz_bleich"], rz=28)
        f.quader(i * 2.6, -0.6, 2.25, 0.55, 19 - abs(i) * 1.6, 0.6, M["holz_bleich"], rz=-28)
    s.ranke(f, [(-5.6, -10.4, 2.6), (-3.0, -7.0, 3.0), (-4.8, -3.0, 2.8), (-2.4, 0.6, 3.1), (-4.2, 4.4, 2.8), (-1.6, 7.6, 2.8), (0, 10.4, 2.6)], 1.0)
    s.ranke(f, [(5.6, -10.2, 2.6), (3.2, -6.4, 3.0), (4.8, -2.4, 2.8), (2.6, 1.4, 3.1), (4.2, 5.0, 2.8), (1.4, 8.0, 2.8)], 1.0)
    for x, y, r in ((0, 1.6, 2.3), (-4.0, -5.4, 1.4), (4.0, -4.6, 1.3), (-3.4, 5.4, 1.1), (3.6, 6.0, 1.2), (0.4, -7.6, 1.3)):
        f.add(s.rose(r), (x, y, 2.8))
    for x, y, w in ((-2.0, 2.4, 150), (2.2, 0.8, -20), (-5.0, -7.4, 200), (5.0, -6.4, -30), (1.6, -8.6, -40)):
        s.blatt(f, x, y, w, 2.4, 2.6)
    for q in (-1, 1):
        for y in (-7, -1, 4.6):
            f.dorn((q * 6.2, y, 1.6), (q * 8.6, y + 1.2, 2.0), 1.4, 1.1, M["dorn"], n=2)
    f.dorn((0, 11.4, 1.4), (0, 14.2, 1.4), 1.6, 1.2, M["dorn"], n=2)
    return T.schild(s, 6, v, form=f, aura=False)


# ================================================================ Sturmkarawane

@einzel("luftspiegler")
def _(s, a, v):
    f = Form()
    mitte = lambda y: -2.4 * (y / 16) ** 2 + 1.0 * math.sin(y / 16 * 2.6)
    p = geschwungen(mitte, lambda t: 1.9 * (1 - 0.6 * t), 0, 16, 7)
    f.platte(p, 1.0, M["stahl"].mit(farbe=[mischung(ROTSAND, 8, -2), saum(MESSING, 0.7, 0.4)]), rand=0.9, profil=prof_klinge(0.9))
    # zwei Trugbilder aus flimmerndem Glas
    flimmer = M["spiegelglas"].mit(rampe=SEIDENTUCH, basis=0.66)
    for q, sk in ((-1, 0.86), (1, 0.72)):
        f.add(Form().platte(p, 0.3, flimmer, rand=0.9, profil=prof_flach(0.6, 0.2), max_kern=5), (q * 2.6, 0.8, -0.6 * q), (0, q * 16, -q * 12), sk)
    for i in range(3):
        t = 0.14 + 0.16 * i
        f.quader(mitte(16 * t), 16 * t, 0, 0.9, 0.9, 1.3, M["g_sonne_hell"], rz=45)
    # Skorpion: Scheren als Parierstange, Schwanz als Knauf
    g = Form()
    g.quader(0, 0, 0, 3.4, 2.0, 2.2, M["rotsand"])
    g.quader(0, 0.2, 0, 2.2, 1.4, 2.6, M["messing"])
    g.quader(0, 0.2, 0, 1.1, 1.1, 3.0, M["g_sonne_hell"], rz=45)
    for q in (-1, 1):
        g.zug([(q * 1.4, 0, 0), (q * 3.6, -0.6, 0), (q * 5.0, 0.8, 0)], 1.2, 1.2, M["rotsand"])
        g.dorn((q * 4.8, 0.8, 0), (q * 6.6, 3.6, 0), 1.4, 1.0, M["rotsand"])
        g.dorn((q * 4.6, 1.2, 0), (q * 4.8, 4.0, 0), 1.1, 0.9, M["rotsand"])
        for i in range(2):
            g.bein((q * 1.4, -0.4), (q * 3.0, -1.4 - 0.4 * i), (q * 4.0, -3.2 - 0.8 * i), 0.6, M["messing"], 0.8 - 1.6 * i)
    kn = Form()
    kn.zug([(0, 0.2, 0), (0.4, -1.8, 0), (1.8, -3.2, 0), (3.6, -3.0, 0), (4.4, -1.4, 0)], lambda t: 1.6 - 0.5 * t, lambda t: 1.5 - 0.4 * t, M["rotsand"].mit(muster=[ringe(1.0, 0.2)]))
    kn.dorn((4.4, -1.6, 0), (3.4, 0.6, 0), 1.0, 0.8, M["g_gift_hell"], n=2)
    s.tuch(kn, -0.4, -1.0, 4.0, -18)
    return T.dolch(s, 6, v, 16, 3.4, klinge=f, parier=g, knauf=kn, aura=False)


@einzel("karawanenlanze")
def _(s, a, v):
    k = Form()
    k.platte(stationen((0, -0.7, 0.7), (2.0, -1.4, 1.4), (5.6, -2.7, 2.7), (8.0, -1.7, 1.7), (10, -1.5, 1.5), (16, 0, 0)), 1.0, M["stahl"].mit(farbe=[saum(MESSING, 0.8, 0.45), mischung(ROTSAND, 6, -2)]), rand=1.0, profil=prof_klinge(1.0, grat=0.3))
    k.quader(0, 5.4, 0, 1.6, 1.6, 1.4, M["messing"], rz=45)
    k.quader(0, 5.4, 0, 0.9, 0.9, 1.7, M["g_sonne_hell"], rz=45)
    # Halbmond mit Gloeckchen
    for q in (-1, 1):
        k.zug([(q * 0.6, -0.6, 0), (q * 3.4, -0.2, 0), (q * 5.2, 1.8, 0), (q * 5.2, 4.4, 0), (q * 3.8, 6.2, 0)], lambda t: 1.4 - 0.8 * t, 1.0, M["messing"])
        for i, (x, y) in enumerate(((2.0, -0.4), (4.4, 0.8), (5.6, 3.6))):
            k.add(glocke(0.62, 1.7, M["gold"], M["messing"], M["leder_dunkel"]), (q * x, y - 2.9, 0.2))
        k.balken((q * 4.4, 0.6, 0.2), (q * 4.4, -0.8, 0.2), 0.2, 0.2, M["leder_rot"])
        s.tuch(k, q * 1.0, -2.0, 8.0, q * 16, M["seidentuch"] if q > 0 else M["seidentuch_rot"])
        s.tuch(k, q * 0.8, -2.4, 5.6, q * 38, M["seidentuch_rot"] if q > 0 else M["seidentuch"], 0.5)
    k.achtkant(-3.4, -0.2, 2.2, M["messing"])
    k.kasten(-0.9, -2.2, -1.2, 0.9, -1.5, 1.2, M["lapis"])
    return T.speer(s, 5, v, spitze=k, aura=False, y1=12)


# ================================================================ Goblinhoehle

@einzel("kesseldeckel")
def _(s, a, v):
    f = Form()
    eisen = M["schrott"]
    f.platte(kreis(0, 0, 8.8, 12), 1.0, eisen, rand=1.4, schneide=1.6, z=1.4, profil=prof_flach(1.1, 0.22), randmat=M["eisen"])
    f.platte(kreis(0, 0, 6.2, 10), 0.8, eisen, rand=1.3, schneide=0.7, z=2.0, profil=prof_flach(1.1, 0.2))
    f.ring(0, 0, 2.2, 4.2, 0.5, 0.8, M["rost"], n=10)
    # Deckelgriff, Kelle, Gabel, Flicken, Eintopf
    f.zug([(-2.0, 0, 2.4), (-2.0, 0, 4.2), (0, 0, 4.9), (2.0, 0, 4.2), (2.0, 0, 2.4)], 0.9, 0.9, M["holz_dunkel"])
    f.quader(3.8, 3.6, 2.5, 3.6, 3.0, 0.7, M["rost"].mit(muster=[nieten(1.6)]), rz=-24)
    f.quader(-4.0, -3.6, 2.5, 3.4, 3.4, 0.7, M["eisen"].mit(muster=[nieten(1.6)]), rz=14)
    f.balken((-7.4, -6.8, 3.0), (-1.6, 6.4, 3.0), 0.6, 0.5, M["holz_dunkel"])
    f.achtkant(6.0, 8.2, 2.6, M["eisen"], x=-1.2, z=3.2)
    f.balken((7.2, -6.6, 2.9), (2.0, 5.2, 2.9), 0.5, 0.5, M["eisen"])
    for i in (-1, 0, 1):
        f.balken((1.9 + 0.7 * i, 5.4 + 0.2 * i, 2.9), (0.8 + 0.8 * i, 8.0 + 0.3 * i, 2.9), 0.36, 0.36, M["eisen"])
    for x, y, r in ((-5.4, 2.6, 1.6), (5.8, -1.6, 1.3), (1.0, -6.0, 1.5), (-2.6, 6.2, 1.0), (-6.4, -1.4, 0.9)):
        f.quader(x, y, 2.3, r, r, 0.8, s.glut, rz=20 * x)
        f.quader(x * 1.02, y - r * 0.9, 2.3, r * 0.4, r * 1.2, 0.7, M["g_gruen_hell"])
    for i in range(8):
        c, si = _cs(45 * i + 10)
        s._schraube(f, 7.5 * c, 7.5 * si, 2.1, 0.9, 0.7)
    for w in (70, 160, 250, 340):
        c, si = _cs(w)
        s._zahn(f, (8.2 * c, 8.2 * si, 1.5), (11.0 * c, 11.0 * si, 2.2), 1.4)
    return T.schild(s, 6, v, form=f, aura=False)


@einzel("krimskramstab")
def _(s, a, v):
    k = Form()
    # Sack voller Beute auf dem Stock
    k.kugel(0, 2.4, 0, 2.9, M["leder_glatt"])
    k.achtkant(4.6, 5.8, 3.4, M["leder_glatt"])
    k.achtkant(4.3, 4.8, 3.0, M["seide"])
    k.quader(1.0, 2.0, 2.6, 2.0, 1.8, 0.6, M["stoff_gruen"], rz=14)
    # Loeffel, Knochen, Zahnrad, Schluessel, Kerze, Fisch, Schwertspitze
    k.balken((-1.0, 5.2, 0.4), (-2.6, 9.6, 0.6), 0.5, 0.4, M["silber"])
    k.quader(-2.8, 10.2, 0.6, 1.3, 1.8, 0.5, M["silber"], rz=20)
    k.balken((0.8, 5.0, -0.6), (2.4, 9.0, -0.8), 0.8, 0.8, M["knochen"])
    k.quader(2.2, 9.4, -0.8, 1.0, 1.0, 1.0, M["knochen"], rz=20)
    k.quader(2.9, 9.0, -0.8, 1.0, 1.0, 1.0, M["knochen"], rz=50)
    k.zahnrad(1.8, 6.4, 1.0, 1.6, 0.7, M["messing"], 8, M["kupfer"], 0, n=6)
    k.ring(-1.6, 7.2, -0.8, 0.9, 0.4, 0.5, M["gold"], n=6)
    k.balken((-1.5, 6.4, -0.8), (-1.2, 4.4, -0.8), 0.4, 0.4, M["gold"])
    k.achtkant(5.0, 8.4, 1.1, M["wachs"], x=0.1, z=0.9)
    k.flamme(0.1, 8.4, 0.9, 1.6, 2.6, s.flamme)
    k.platte([(-0.6, 5.4), (0.8, 5.4), (0.6, 10.0), (0, 11.4), (-0.4, 9.8)], 0.6, M["stahl"], rand=0.5, z=-0.9, profil=prof_klinge(0.5))
    k.balken((2.6, 1.6, 0.6), (5.0, 0.6, 1.0), 0.5, 0.5, M["knochen"])
    for i in range(3):
        k.balken((3.2 + 0.6 * i, 2.3 - 0.4 * i, 0.8), (3.0 + 0.6 * i, 0.5 - 0.3 * i, 0.9), 0.3, 0.3, M["knochen"])
    k.quader(5.4, 0.4, 1.0, 1.0, 1.1, 0.9, M["knochen"], rz=-20)
    # haengende Anhaenger: Schaedel, Flasche, Muenzen
    k.quader(-2.8, 0.2, 0.8, 0.25, 2.4, 0.25, M["seide"])
    k.schaedel(-2.9, -1.6, 0.8, 0.9, M["knochen"], s.hell, M["leder_dunkel"])
    k.quader(2.6, -1.0, 1.0, 0.25, 2.0, 0.25, M["seide"])
    k.achtkant(-3.6, -2.0, 1.4, s.glut, x=2.6, z=1.0)
    k.achtkant(-2.1, -1.4, 0.8, M["holz_bleich"], x=2.6, z=1.0)
    k.scheibe(-1.0, -0.8, 1.6, 0.8, 0.4, M["gold"])
    k.quader(1.0, 2.2, 2.95, 0.7, 0.7, 0.4, s.hell, rz=45)
    k.kasten(-1.1, -2.4, -1.1, 1.1, 0.4, 1.1, M["leder"])
    return T.stab(s, 6, v, kopf=k, kopfskala=1.1, aura=False)


# ================================================================ Eispalast

@einzel("firnzack")
def _(s, a, v):
    k = Form()
    schnee = M["porzellan"].mit(rampe=SILBER, basis=0.82)
    for x, y, h, b in ((-4.0, 0.4, 9.6, 2.1), (0, 1.6, 13.0, 2.6), (4.0, 0.4, 9.2, 2.1)):
        p = [(x - b * 0.7, y), (x + b * 0.7, y), (x + b, y + h * 0.24), (x + b * 0.5, y + h * 0.42), (x + b * 0.66, y + h * 0.56), (x + 0.1, y + h), (x - b * 0.6, y + h * 0.6), (x - b * 0.44, y + h * 0.46), (x - b, y + h * 0.28)]
        k.platte(p, 1.3, M["eis"], rand=1.0, profil=prof_klinge(1.0, grat=0.35))
        k.platte([(x - b * 0.5, y + h * 0.66), (x - b * 0.1, y + h * 0.6), (x + b * 0.2, y + h * 0.68), (x + b * 0.46, y + h * 0.62), (x + 0.1, y + h * 1.02)], 1.6, schnee, rand=0.6, schneide=0.8, max_kern=4)
        k.kasten(x - 0.18, y + 0.6, -0.74, x + 0.18, y + h * 0.56, 0.74, s.hell)
    for q in (-1, 1):
        k.zug([(q * 0.6, -0.8, 0), (q * 3.0, -0.6, 0), (q * 4.0, 0.8, 0)], 1.5, 1.4, M["silber"])
        k.kristall((q * 3.6, -0.2, 0.3), (q * 7.0, 2.6, 0.6), 0.8, M["eis"])
        k.kristall((q * 1.6, 0.0, 0.8), (q * 2.4, 4.0, 1.8), 0.6, M["eis"])
        k.quader(q * 2.2, 0.2, 0, 1.8, 0.8, 1.8, schnee, rz=q * 8)
        k.quader(q * 5.6, -1.4, 0.2, 0.7, 0.7, 0.7, schnee, 20, 30, 40)
    k.quader(0, -0.2, 0, 2.6, 2.6, 2.2, M["silber"], rz=45)
    k.quader(0, -0.2, 0, 1.5, 1.5, 2.8, s.glut, rz=45)
    k.quader(0, 1.4, 0, 3.4, 0.9, 2.0, schnee)
    return T.dreizack(s, 6, v, kopf=k, aura=False)


@einzel("spiegelsee")
def _(s, a, v):
    f = Form()
    p = kreis(0, 0, 9.6, 12, rx=0.78)
    see = M["spiegelglas"].mit(rampe=EISKRISTALL, basis=0.62, farbe=[mischung(TINTE, 2, -12, 0.2)])
    f.platte(p, 0.8, see, rand=1.3, schneide=1.9, z=1.4, profil=prof_flach(1.2, 0.16), randmat=M["silber"])
    # gespiegelter Mond und Risse
    f.scheibe(0, 3.4, 1.9, 1.9, 0.5, M["g_mond_hell"])
    for i, w in enumerate((2.6, 2.0, 1.4)):
        f.kasten(-w, -1.6 - 1.4 * i, 1.6, w, -1.2 - 1.4 * i, 2.0, M["g_mond"])
    for pts in ([(-6, -2, 1.95), (-3.4, -0.6, 1.95), (-2.6, 1.6, 1.95), (0.4, 0.4, 1.95)], [(5.8, 3, 1.95), (3.6, 1.2, 1.95), (3.0, -2.4, 1.95), (0.6, -4.8, 1.95)], [(-2.6, 1.6, 1.95), (-4.2, 5.4, 1.95)]):
        f.zug(pts, 0.26, 0.3, s.hell)
    schnee = M["porzellan"].mit(rampe=SILBER, basis=0.82)
    for i in range(10):
        w = 36 * i + 18
        c, si = _cs(w)
        r0x, r0y = 6.6, 8.6
        l = 1.3 + 0.14 * ((i * 7) % 4)
        f.kristall((r0x * c, r0y * si, 1.5), (r0x * c * l, r0y * si * l, 2.2 + 0.2 * (i % 2)), 1.0 if i % 2 else 0.75, M["eis"])
    for x, y, b in ((-5.0, -6.8, 3.6), (4.8, -6.6, 3.2), (0, -9.2, 4.0), (-6.6, 2.0, 1.8), (6.6, -0.6, 1.8)):
        f.quader(x, y, 1.9, b, 1.4, 1.6, schnee, rz=6 * x)
    # Tannen am Ufer
    for x, h in ((-4.2, 3.4), (-2.6, 2.4), (4.0, 3.0)):
        f.dorn((x, -6.2, 2.2), (x, -6.2 + h, 2.2), 1.6, 0.7, M["gruenglas"], n=2)
    return T.schild(s, 6, v, form=f, aura=False)


# ================================================================ Daemonenschloss

@einzel("brandstifter")
def _(s, a, v):
    L = 17
    f = Form()
    # Flammenklinge: Glut aussen, Russ innen, am Griff eine Zuendschnur
    aussen = [(-1.4, 0), (1.4, 0), (2.8, 2.2), (1.9, 4.4), (2.9, 7.0), (1.6, 9.0), (2.2, 11.6), (0.6, 13.4), (0.8, 17.4), (-0.8, 14.0), (-0.6, 12.0), (-2.0, 10.6), (-1.3, 8.0), (-2.6, 6.0), (-1.7, 3.6), (-2.7, 1.8)]
    f.platte(aussen, 0.7, M["g_lava"], rand=0.9, schneide=0.9)
    innen_ = [(x * 0.62, 0.4 + y * 0.8) for x, y in aussen]
    f.platte(innen_, 1.2, M["obsidian_lava"], rand=0.6, schneide=0.8, profil=prof_klinge(0.6, schneide=0.05))
    f.kasten(-0.2, 0.6, -0.7, 0.2, 9.0, 0.7, M["g_lava_hell"])
    for q, y in ((1, 3.0), (-1, 5.6), (1, 9.6)):
        f.flamme(q * 2.2, y, 0, 1.9, 3.2, s.flamme, ry=30 * y)
    for x, y in ((2.8, 12.8), (-2.4, 13.6), (1.8, 16.0), (-1.4, 17.4)):
        f.quader(x, y, 0.2, 0.45, 0.45, 0.45, M["g_lava_hell"], 30, 30, 45)
    f.kasten(-1.8, -0.6, -1.0, 1.8, 0.8, 1.0, M["obsidian"])
    kn = Form()
    kn.achtkant(-1.0, 0.2, 1.8, M["kupfer"])
    kn.zug([(0, -0.8, 0), (0.8, -2.4, 0.2), (0.2, -4.0, 0), (1.4, -5.4, 0.2)], 0.6, 0.6, M["seide"].mit(basis=0.4))
    kn.quader(1.5, -5.8, 0.2, 0.9, 0.9, 0.9, M["g_lava_hell"], 35, 0, 45)
    kn.flamme(1.5, -5.6, 0.2, 1.6, 2.2, s.flamme)
    return T.dolch(s, 6, v, L, 4, klinge=f, knauf=kn, PB=11)


@einzel("pfortenschild")
def _(s, a, v):
    f = Form()
    rahmen_p = [(-7.0, -11), (7.0, -11), (7.0, 4.4), (4.6, 9.0), (0, 11.6), (-4.6, 9.0), (-7.0, 4.4)]
    f.platte(rahmen_p, 0.7, M["g_lava"], rand=1.3, schneide=2.6, z=1.2, randmat=M["obsidian"], profil=prof_flach(1.0, 0.2))
    # zwei Torfluegel, leicht geoeffnet
    for q in (-1, 1):
        t = Form().platte([(0.3, -9.6), (5.4, -9.6), (5.4, 3.8), (3.6, 7.4), (0.3, 9.4)], 1.0, M["obsidian_lava"], rand=0.9, profil=prof_flach(0.9, 0.2), randmat=M["obsidian"], max_kern=6)
        for y in (-7.4, -2.4, 2.8):
            t.kasten(0.4, y - 0.4, -0.7, 5.2, y + 0.4, 0.7, M["kupfer"])
            t.quader(4.6, y, 0.6, 0.9, 0.9, 0.6, M["kupfer"], rz=45)
        f.add(t, (0, 0, 2.2), (0, 10, 0), spiegel="x" if q < 0 else "")
    # Tuerklopfer: Daemonenfratze mit Ring
    f.quader(0, 1.6, 3.2, 4.6, 4.0, 1.4, M["obsidian"])
    f.quader(0, 0.2, 3.5, 3.2, 1.6, 1.4, M["obsidian"])
    for q in (-1, 1):
        f.quader(q * 1.2, 2.0, 3.9, 1.3, 0.7, 0.5, M["g_lava_hell"], rz=q * 18)
        f.zug([(q * 1.8, 3.2, 3.4), (q * 3.6, 4.2, 3.6), (q * 4.4, 6.4, 3.4)], lambda t: 1.5 - 1.0 * t, lambda t: 1.3 - 0.7 * t, M["obsidian"].mit(muster=[ringe(1.0, 0.16)]))
        f.dorn((q * 0.8, 0.0, 4.1), (q * 0.7, -1.4, 4.3), 0.7, 0.6, M["knochen"], n=2)
        f.dorn((q * 6.6, 6.2, 1.4), (q * 9.0, 10.6, 1.6), 1.8, 1.4, M["obsidian"])
        f.dorn((q * 6.6, -9.0, 1.4), (q * 9.2, -11.0, 1.6), 1.6, 1.2, M["obsidian"], n=2)
        f.flamme(q * 2.0, 8.8, 1.2, 2.2, 3.4, s.flamme)
    f.ring(0, -2.4, 4.2, 1.9, 0.6, 0.7, M["kupfer"], n=8)
    f.quader(0, -9.6, 2.2, 10, 0.8, 0.8, M["g_lava_hell"])
    return T.schild(s, 6, v, form=f, aura=False)


# ================================================================ Ameisennest

def ameise(g=1.0, hell=None):
    f = Form()
    f.quader(-1.3, 0, 0, 1.6, 1.0, 1.1, M["chitin_in"])
    f.quader(0, 0, 0, 0.9, 0.7, 0.7, M["chitin_in"])
    f.quader(1.1, 0.1, 0, 1.1, 0.9, 0.9, M["chitin_in"])
    f.quader(1.4, 0.3, 0, 0.5, 0.4, 1.0, hell or M["g_bernstein_hell"])
    for x in (-0.4, 0.1, 0.6):
        f.quader(x, -0.4, 0, 0.2, 0.9, 2.0, M["chitin_in"], rz=20 * x)
    t = Form()
    return t.add(f, skala=g)


@einzel("treiberbogen")
def _(s, a, v):
    def arm(H, a_, v_, biege):
        f = Form()
        pts = s.armlinie(H, biege, 5)
        f.zug(pts, lambda t: 1.8 - 0.8 * t, lambda t: 1.4 - 0.5 * t, M["chitin_in"], ueber=0.3)
        # Ameisenkolonne laeuft den Arm hinauf, Eier haengen darunter
        for i in (0, 2, 4):
            p, q = pts[i], pts[i + 1]
            w = math.degrees(math.atan2(q[1] - p[1], q[0] - p[0]))
            f.add(ameise(0.8), ((p[0] + q[0]) / 2 - 1.1, (p[1] + q[1]) / 2, 0), (0, 0, w))
        for i in (1, 3):
            f.quader(pts[i][0] + 0.7, pts[i][1], 0.3, 0.9, 1.3, 0.9, M["g_bernstein_hell"], rz=30)
            f.quader(pts[i][0] + 0.8, pts[i][1] + 1.2, -0.3, 0.7, 1.0, 0.7, M["bernstein"], rz=10)
        e = pts[-1]
        f.dorn(e, (e[0] - 1.8, e[1] + 1.8, 0), 1.2, 0.9, M["chitin_in"], n=2)
        f.dorn(e, (e[0] + 0.2, e[1] + 2.4, 0), 1.0, 0.8, M["chitin_in"], n=2)
        return f
    g = Form()
    g.achtkant(-2.2, 2.2, 1.8, M["leder"])
    g.kugel(-1.6, 0, 0, 1.5, M["bernstein"], False)
    g.quader(-1.8, 0, 0, 1.2, 1.2, 3.4, M["g_bernstein_hell"], rz=45)
    for q in (-1, 1):
        g.zug([(-1.8, q * 1.0, 0), (-3.4, q * 2.4, 0), (-4.8, q * 2.0, 0), (-5.2, q * 0.6, 0)], lambda t: 1.1 - 0.6 * t, 0.9, M["chitin_in"])
        g.zug([(-1.4, q * 0.8, 0.8), (-2.6, q * 1.6, 2.0), (-2.2, q * 3.2, 2.6)], 0.4, 0.4, M["chitin_in"])
    return T.bogen(s, 5, v, H=26, arm=arm, griff=g, aura=False)


@einzel("wabenzepter")
def _(s, a, v):
    k = Form()
    rand_m = M["bernstein"].mit(farbe=[], basis=0.42)
    # sieben Waben
    orte = [(0, 4.6)] + [(3.3 * _cs(60 * i + 30)[0], 4.6 + 3.3 * _cs(60 * i + 30)[1]) for i in range(6)]
    for i, (x, y) in enumerate(orte):
        k.ring(x, y, 0.15 * (i % 3), 1.62, 0.55, 1.8 + 0.1 * (i % 3), rand_m, n=6, versatz=0)
        if i not in (2, 5):
            k.quader(x, y, 0, 2.3, 2.0, 1.1, M["g_bernstein"] if i else M["g_bernstein_hell"])
    # Honigtropfen
    for x, y, h in ((-2.6, 0.6, 2.2), (0.4, 0.2, 3.0), (2.8, 1.2, 1.8), (4.8, 4.0, 1.4)):
        k.quader(x, y - h / 2, 0.2, 0.7, h, 0.7, M["bernstein"])
        k.quader(x, y - h, 0.2, 0.9, 0.9, 0.9, M["g_bernstein_hell"], 35, 0, 45)
    for q in (-1, 1):
        k.zug([(q * 0.6, -1.6, 0), (q * 3.6, -1.2, 0), (q * 6.0, 1.4, 0), (q * 6.6, 4.6, 0), (q * 5.8, 7.4, 0)], lambda t: 1.5 - 0.9 * t, 1.1, M["chitin_in"])
        k.dorn((q * 5.6, 1.0, 0), (q * 7.6, 0.4, 0), 1.0, 0.8, M["chitin_in"], n=2)
        # Bienen
        k.add(ameise(0.7), (q * 5.0, 9.2 + q, 0.8), (0, 90 - 90 * q, 12))
        for z in (-0.5, 0.5):
            k.quader(q * 5.0, 10.0 + q, 0.8 + z, 1.4, 0.9, 0.08, M["seide"], rx=40 * z, rz=20 * q)
    for x in (-1.8, 0, 1.8):
        k.dorn((x, 8.6, 0), (x * 1.3, 11.8 - abs(x) * 0.5, 0), 1.2, 1.0, M["gold"], n=2)
        k.quader(x * 1.3, 12.0 - abs(x) * 0.5, 0, 0.8, 0.8, 0.8, M["g_bernstein_hell"], 35, 0, 45)
    k.achtkant(-2.6, 0.4, 2.0, M["chitin_in"])
    k.achtkant(-1.8, -1.0, 2.5, M["bernstein"])
    return T.stab(s, 6, v, kopf=k, kopfskala=1.0, aura=False)


# ================================================================ Kettengefaengnis

@einzel("richtschwert")
def _(s, a, v):
    L = 25
    f = Form()
    m = M["kettenstahl"].mit(farbe=[randfarbe(STAHL, 0.6, 0.18)])
    # breite Klinge, oben schraeg wie ein Fallbeil
    p = [(-2.6, 0), (2.6, 0), (2.9, L * 0.5), (3.2, L * 0.8), (3.2, L), (-3.0, L * 0.8), (-2.8, L * 0.5)]
    f.platte(p, 1.1, m, rand=1.2, profil=prof_klinge(1.1, kehle=0.8, kehle_bis=L * 0.64))
    f.auflage(-0.9, 2.0, 1.1, L * 0.62, 1.24, M["z_seele"])
    f.kasten(-2.2, L * 0.68, -0.64, 2.4, L * 0.76, 0.64, s.glut)
    for x in (-1.5, -0.4, 0.7, 1.8):
        f.kasten(x - 0.2, L * 0.66, -0.72, x + 0.2, L * 0.78, 0.72, M["eisen"])
    for y in (L * 0.66, L * 0.77):
        f.kasten(-2.7, y - 0.25, -0.7, 2.9, y + 0.25, 0.7, M["kettenstahl"])
    s.kette(f, (-2.8, 1.0, 0.8), (2.8, 6.2, 0.9), 6, 1.0, 0.3)
    s.kette(f, (2.8, 1.0, -0.8), (-2.8, 6.2, -0.9), 6, 1.0, 0.3)
    f.flamme(0, L * 0.8, 0, 2.4, 3.4, s.flamme)
    f.kasten(-2.9, -0.8, -1.1, 2.9, 0.8, 1.1, M["kettenstahl"])
    g = Form()
    # Fallbeilrahmen als Parierstange
    for q in (-1, 1):
        g.kasten(q * 5.4 - 0.7, -1.6, -0.8, q * 5.4 + 0.7, 4.4, 0.8, M["holz_dunkel"])
        g.kasten(q * 5.4 - 0.9, 3.6, -1.0, q * 5.4 + 0.9, 4.6, 1.0, M["eisen"])
        g.quader(q * 5.4, 5.2, 0, 1.2, 1.2, 1.2, s.hell, 35, 0, 45)
        s.kette(g, (q * 5.4, -1.6, 0), (q * 5.0, -5.4, 0.2), 4, 0.9)
    g.kasten(-5.6, -0.9, -0.9, 5.6, 0.8, 0.9, M["kettenstahl"])
    g.add(s.schloss(1.25), (0, 0.4, 0))
    return T.schwert(s, 6, v, L, 5.6, klinge=f, parier=g, aura=False)


@einzel("kettenkugel")
def _(s, a, v):
    f = Form()
    f.add(s.schaft(-9, 6, 6, v, 1.4, (-4, 2.5)))
    f.add(s.knauf(4, v), (0, -8.8, 0), skala=0.8)
    f.ring(0, 6.8, 0, 1.2, 0.6, 1.0, M["eisen"], n=8)
    f.achtkant(4.8, 6.2, 2.2, M["kettenstahl"])
    s.kette(f, (0, 7.6, 0), (2.2, 11.4, 0.2), 4, 1.3)
    kugel = Mat(KETTEN, 0.4, [wolken(0.08, 2.6), glanz(0.1, 9)], [adern(SEELE, 5.2, 0.035)], koern=0.03)
    x, y = 3.0, 16.4
    f.kugel(x, y, 0, 4.6, kugel)
    f.ring(x, y, 0, 4.6, 0.9, 1.6, M["eisen"], n=10, achse="y")
    f.add(s.schloss(1.2), (x, y - 0.4, 4.9))
    for d in ((1, 0.3, 0), (-1, 0.3, 0), (0.2, 1, 0), (0.2, 0.2, -1), (0.7, 0.75, 0.5), (-0.7, 0.8, 0.4), (0.75, -0.7, -0.4), (-0.75, -0.65, -0.4)):
        n = math.sqrt(sum(q * q for q in d))
        e = [q / n for q in d]
        f.dorn((x + 4.0 * e[0], y + 4.0 * e[1], 4.0 * e[2]), (x + 7.0 * e[0], y + 7.0 * e[1], 7.0 * e[2]), 2.0, 2.0, M["eisen"], n=3)
    s.kette(f, (x - 4.4, y - 1.0, 0.8), (x - 6.8, y - 6.0, 0.6), 4, 1.0)
    s.kette(f, (x + 3.8, y - 2.4, 0.2), (x + 5.4, y - 7.4, -0.2), 4, 1.0)
    f.ring(x + 5.6, y - 8.6, -0.2, 1.1, 0.5, 0.9, M["eisen"], n=6)
    f.schieb(-1.2)
    return {"": f}, {"tp": 0.8, "fp": 0.48, "griff": (-1.2, -1, 0), "seiten": 3}


# ================================================================ Maskenzirkus

@einzel("messerorgel")
def _(s, a, v):
    z = Form()
    # Faecher aus sieben Messern vor einer Trommel
    z.add(Form().achtkant(-2.8, 2.8, 4.4, M["rotweiss"]), (0, -2.0, 1.4), (0, 0, 90))
    for q in (-1, 1):
        z.add(Form().achtkant(-0.4, 0.4, 4.9, M["gold"]), (q * 2.6, -2.0, 1.4), (0, 0, 90))
    for i in range(7):
        w = -54 + 18 * i
        b = Form()
        b.kasten(-0.35, 1.4, -0.35, 0.35, 3.0, 0.35, M["rotlack"] if i % 2 else M["porzellan"])
        b.kasten(-0.7, 2.9, -0.4, 0.7, 3.3, 0.4, M["gold"])
        b.platte([(-0.6, 3.2), (0.6, 3.2), (0.7, 6.0), (0, 8.4), (-0.6, 6.0)], 0.5, M["stahl"], rand=0.5, profil=prof_klinge(0.5), max_kern=2)
        z.add(b, (0, 5.6, 1.5 + 0.12 * (i % 2)), (0, 0, -w))
    z.add(s.maske(0.95), (0, 5.6, 2.4))
    for q in (-1, 1):
        s.schelle(z, q * 3.6, -2.0, 1.4, 0.7)
        s.schelle(z, q * 1.9, -9.4, 0.4, 0.7)
    for i, (x, y) in enumerate(((3.6, 1.8), (-3.4, 2.4), (4.4, -5.4), (-4.2, -5.0), (2.8, -7.4), (-2.6, 0.2))):
        z.quader(x, y, 2.4, 0.7, 0.5, 0.14, (M["rotlack"], M["gold"], M["seidentuch"], M["porzellan"])[i % 4], 40 * i, 30 * i, 50 * i)
    return T.armbrust(s, 5, v, zusatz=z)


@einzel("harlekinsense")
def _(s, a, v):
    f = Form()
    raute = M["porzellan"].mit(farbe=[rauten()])
    f.achtkant(-15, 17, 1.6, raute)
    f.achtkant(-3.2, 2.8, 1.9, M["leder_rot"])
    for y in (-10, -4, 3.6, 9):
        f.achtkant(y - 0.4, y + 0.4, 2.2, M["gold"])
    s.schelle(f, 0, -16.2, 0, 1.2)
    # Sensenblatt: rot-weiss gestreift mit Goldsaum
    p = [(-0.8, 15.4), (1.6, 15.2), (6.0, 16.2), (10.8, 14.6), (14.2, 10.6), (15.6, 4.8), (11.8, 8.4), (8.2, 10.8), (4.6, 11.8), (1.4, 12.0), (-0.8, 12.8)]
    f.platte([(x, y + 3.6) for x, y in p], 1.0, M["porzellan"].mit(farbe=[streifen(ROTWEISS, 3.4, 0.5, 0, 0.5, -0.12), randfarbe(GOLD, 0.5, 0.08)]), rand=1.0, profil=prof_klinge(1.0, 0.14, 0), fein=0.4)
    # drei Masken: Lachen, Weinen, Wut
    f.add(s.maske(0.99, M["g_sonne_hell"]), (0.2, 17.6, 1.2))
    f.add(s.maske(0.99, M["g_eis_hell"]), (0.2, 17.6, -1.2), (0, 180, 0))
    f.add(s.maske(0.8, M["g_rubin_hell"]), (-2.4, 17.8, 0), (0, -90, 8))
    for q, (x, y, m) in enumerate(((-2.0, 22.6, M["rotlack"]), (1.6, 23.4, M["porzellan"]))):
        f.zug([(0.2, 20.2, 0), (x * 0.7, y - 1.0, 0), (x * 1.8, y - 0.6, 0)], lambda t: 1.9 - 1.0 * t, lambda t: 1.6 - 0.7 * t, m)
        s.schelle(f, x * 1.9, y - 1.4, 0, 0.7)
    for x, y, m in ((8, 20.6, M["rotlack"]), (12, 18.4, M["gold"]), (5, 12.6, M["porzellan"]), (9.4, 11.6, M["seidentuch"])):
        f.quader(x, y, 0.8, 0.7, 0.5, 0.14, m, 40, 30 * x, 50)
    f.balken((1.2, 14.0, 0.2), (3.4, 9.6, 0.4), 1.2, 0.16, M["stoff_rot"])
    f.balken((-1.0, 14.0, 0.2), (-2.6, 10.4, -0.2), 1.1, 0.16, M["segel"])
    return {"": f}, {"tp": 0.78, "fp": 0.48, "griff": (0, -1, 0), "seiten": 3}


def rauten():
    rot, gold = hexfarbe("#c81e2a"), hexfarbe("#f2c443")

    def f(u, rgb, t):
        x = u.Q[:, 0] if u.achse != 0 else u.Q[:, 2]
        k = (np.floor((x + u.Q[:, 1] * 0.6) / 0.9) + np.floor((x - u.Q[:, 1] * 0.6) / 0.9)) % 2 == 0
        h = (0.6 + 0.8 * np.clip(t, 0, 0.8))[:, None]
        rgb[k] = np.clip(rot * h[k], 0, 255)
        return rgb
    return f


# ================================================================ Pilzgruft

@einzel("myzelstab")
def _(s, a, v):
    k = Form()
    k.add(s.pilz(3.4, 3.6), (0, 0, 0))
    k.quader(0, 5.0, 0, 5.4, 0.5, 5.4, s.glut, ry=45)
    # Hexenring aus kleinen Pilzen, Myzelfaeden haengen und greifen
    for i in range(7):
        c, si = _cs(360 / 7 * i + 12)
        k.add(s.pilz(0.85, 0.8, i % 2 == 0), (5.4 * c, 1.0 + 0.8 * math.sin(i * 2), 5.4 * si))
        k.balken((5.4 * c, 1.0 + 0.8 * math.sin(i * 2), 5.4 * si), (1.0 * c, -0.6, 1.0 * si), 0.3, 0.3, M["myzel"])
    for i in range(6):
        c, si = _cs(60 * i + 30)
        k.quader(2.5 * c, 2.6, 2.5 * si, 0.22, 2.6 + (i % 3) * 0.6, 0.22, s.hell)
    for i, (x, y, z) in enumerate(((2.6, 7.6, 0.8), (-2.4, 8.4, -0.6), (0.6, 9.4, 0.4), (-3.6, 6.6, 1.0), (3.8, 5.6, -1.0))):
        k.quader(x, y, z, 0.5, 0.5, 0.5, s.hell, 45, 0, 45)
    for q in (-1, 1):
        k.zug([(q * 0.4, -0.2, 0.4), (q * 1.4, -2.2, 0.8), (q * 0.8, -4.4, 0.8), (q * 1.4, -6.0, 0.4)], lambda t: 0.8 - 0.4 * t, 0.6, M["myzel"])
        k.zug([(0.3, -0.4, q * 0.6), (-0.8, -2.8, q * 1.0), (0.6, -5.0, q * 0.8)], lambda t: 0.7 - 0.3 * t, 0.6, M["myzel"])
    k.achtkant(-2.0, 0.4, 2.2, M["myzel"])
    return T.stab(s, 6, v, kopf=k, kopfskala=1.1, aura=False)


@einzel("bovistkeule")
def _(s, a, v):
    k = Form()
    bovist = Mat(PILZSTIEL, 0.66, [wolken(0.1, 2.6), poren(0.16, 1.9, 0.2)], koern=0.03)
    k.kugel(0, 0.4, 0, 5.2, bovist)
    # aufgeplatzte Spalten mit Sporenlicht
    for pts in ([(-2.6, 3.8, 3.2), (-0.8, 1.8, 4.9), (0.6, 0.6, 5.0), (1.4, -2.0, 4.6)], [(0.6, 0.6, 5.1), (3.2, 1.6, 3.8)], [(2.4, 3.0, -3.6), (0.4, 1.0, -5.1), (-1.8, -0.6, -4.8)], [(-5.0, 1.8, 0.6), (-5.2, -0.8, 0.2), (-4.2, -2.6, -0.8)], [(5.0, 2.0, -0.4), (5.2, -0.6, 0.6)]):
        k.zug(pts, 1.1, 0.9, s.glut)
        k.zug([tuple(q * 1.03 for q in p) for p in pts], 0.45, 0.6, s.hell)
    k.ring(0, 5.2, 0, 1.2, 0.8, 0.8, M["myzel"], n=6, achse="y")
    k.quader(0, 5.2, 0, 1.5, 0.8, 1.5, s.glut, ry=45)
    for i in range(7):
        w = i * 0.9
        k.quader(0.5 * math.sin(i * 2.1) * i * 0.4, 6.4 + 0.9 * i, 0.5 * math.cos(i * 2.1) * i * 0.4, 0.9 - 0.08 * i, 0.9 - 0.08 * i, 0.9 - 0.08 * i, s.hell if i % 2 else M["g_spore"], 30 * i, 20, 45)
    k.add(s.pilz(1.4, 1.2), (3.2, -3.6, 2.4), (20, 0, -100))
    k.add(s.pilz(1.1, 1.0), (-3.6, -3.4, 2.0), (20, 0, 110))
    k.add(s.pilz(0.9, 0.9), (-1.0, -4.4, -3.0), (-70, 0, 20))
    for q in (-1, 1):
        k.zug([(q * 0.8, -4.6, 0.4), (q * 1.6, -6.2, 0.8), (q * 0.9, -8.4, 0.8)], lambda t: 1.0 - 0.4 * t, 0.8, M["myzel"])
    return T.streitkolben(s, 6, v, kopf=k, H=6, hy=16.4, aura=False)


# ================================================================ Spinnenhoehle

@einzel("giftspindel")
def _(s, a, v):
    z = Form()
    faden = M["seide"].mit(muster=[ringe(0.6, 0.18)])
    # Spindel auf der Schiene, Fadenkreuz und Giftzaehne vorn
    z.achtkant(-6.4, -0.6, 3.2, faden, z=1.8)
    z.achtkant(-5.4, -1.6, 3.9, faden, z=1.8)
    for y in (-6.8, -0.2):
        z.achtkant(y - 0.4, y + 0.4, 4.8, M["chitin_sp"], z=1.8)
    z.kasten(-0.5, -4.6, 3.6, 0.5, -2.4, 4.1, s.hell)
    z.balken((0.8, -0.4, 2.8), (0.2, 7.4, 1.4), 0.25, 0.25, M["seide"])
    z.balken((-0.8, -0.4, 2.8), (-0.2, 7.4, 1.4), 0.25, 0.25, M["seide"])
    for q in (-1, 1):
        z.zug([(q * 0.8, 8.6, 0.2), (q * 2.2, 10.6, 0.6), (q * 1.6, 13.0, 0.4)], lambda t: 1.5 - 0.8 * t, lambda t: 1.3 - 0.6 * t, M["chitin_sp"])
        z.dorn((q * 1.7, 12.6, 0.4), (q * 0.5, 15.0, 0.2), 1.0, 0.8, s.hell, n=2)
        for i in range(3):
            z.bein((q * 1.2, 5.4 - 2.4 * i), (q * 4.0, 7.6 - 3.4 * i), (q * 5.8, 4.6 - 4.2 * i), 0.8, M["chitin_sp"], 1.6 - 0.4 * i)
        z.quader(q * 0.7, 8.0, 1.6, 0.8, 0.8, 0.8, s.hell, rz=45)
        z.quader(q * 1.7, 7.2, 1.4, 0.6, 0.6, 0.6, s.glut, rz=45)
    z.kugel(0, 7.0, 0.8, 1.7, M["chitin_sp"], False)
    z.kugel(0, -10.4, -0.4, 2.2, M["chitin_sp"], False)
    z.quader(0, -10.0, 0.6, 1.0, 1.0, 2.4, s.glut, rz=45)
    z.quader(0, -11.2, 0.6, 1.0, 1.0, 2.3, s.glut, rz=45)
    return T.armbrust(s, 5, v, zusatz=z)


@einzel("achtaugenschild")
def _(s, a, v):
    f = Form()
    p = [(-4.6, 9.4), (0, 10.8), (4.6, 9.4), (7.2, 5), (7.2, -1), (5.0, -6.4), (2.4, -8.6), (0, -8.0), (-2.4, -8.6), (-5.0, -6.4), (-7.2, -1), (-7.2, 5)]
    f.platte(p, 1.4, s._m(), rand=1.7, schneide=1.2, z=1.5, profil=prof_flach(1.4, 0.22))
    f.kugel(0, 4.6, 1.8, 3.2, M["chitin_sp"])
    f.kugel(0, -1.6, 1.6, 3.6, M["chitin_sp"])
    # acht Augen, sieben halb geschlossen
    lage = [(-2.0, 0.6, 4.4, 1.5, True), (2.0, 0.6, 4.4, 1.5, False), (-4.6, 2.2, 3.2, 1.2, False), (4.6, 2.2, 3.2, 1.2, False), (-1.4, 4.6, 4.6, 1.0, False), (1.4, 4.6, 4.6, 1.0, False), (-3.8, 5.4, 3.2, 0.9, False), (3.8, 5.4, 3.2, 0.9, False)]
    for x, y, z, r, offen in lage:
        f.scheibe(x, y, z, r, 1.0, M["tinte"] if not offen else M["g_gift_hell"])
        f.quader(x, y - (0 if offen else r * 0.35), z + 0.35, r * 0.5, r * (1.3 if offen else 0.5), 0.6, M["tinte"] if offen else M["g_gift"])
        if not offen:
            f.quader(x, y + r * 0.45, z + 0.3, r * 1.9, r * 0.9, 1.0, M["chitin_sp"], rx=12)
    for q in (-1, 1):
        f.zug([(q * 1.6, -4.0, 3.6), (q * 2.6, -6.6, 4.4), (q * 1.8, -9.6, 4.0)], lambda t: 2.4 - 1.0 * t, lambda t: 2.0 - 0.8 * t, M["chitin_sp"])
        f.dorn((q * 1.9, -9.2, 4.0), (q * 0.8, -12.4, 3.6), 1.5, 1.1, M["g_gift_hell"], n=2)
        for i, y in enumerate((7.4, 3.0, -1.6, -5.6)):
            f.bein((q * 6.2, y), (q * 8.4, y + 2.6 - i), (q * 9.6, y - 2.2 - 0.6 * i), 1.0, M["chitin_sp"], 1.8)
    for x, y in ((-3.2, -4.4), (3.2, -4.4)):
        f.quader(x, y, 2.6, 1.0, 1.0, 1.4, M["seide"], rz=45)
    return T.schild(s, 6, v, form=f, aura=False)


# ================================================================ Spiegelarchiv

@einzel("trugspiegel")
def _(s, a, v):
    f = Form()
    p = kreis(0, 0.6, 9.8, 12, rx=0.7)
    f.platte(p, 0.8, M["spiegelglas"].mit(farbe=[mischung(TINTE, 0, -14, 0.2)]), rand=1.4, schneide=2.1, z=1.4, profil=prof_flach(1.1, 0.18), randmat=M["silber"])
    # das furchtsame Spiegelbild
    geist_m = M["spiegelglas"].mit(rampe=SPIEGELGLAS, basis=0.82)
    f.platte([(-2.6, 4.8), (0, 6.0), (2.6, 4.8), (3.0, 1.6), (1.8, -1.4), (0, -2.6), (-1.8, -1.4), (-3.0, 1.6)], 0.5, geist_m, rand=0.9, z=2.0, profil=prof_flach(0.8, 0.14), max_kern=5)
    for q in (-1, 1):
        f.quader(q * 1.2, 2.4, 2.3, 1.1, 1.5, 0.4, M["tinte"], rz=-q * 14)
        f.quader(q * 1.2, 2.2, 2.4, 0.5, 0.6, 0.4, s.hell)
        f.zug([(q * 2.2, -2.0, 2.1), (q * 3.4, -5.0, 2.1), (q * 1.6, -7.4, 2.1)], 0.9, 0.4, geist_m)
    f.quader(0, -0.6, 2.3, 1.2, 1.7, 0.4, M["tinte"])
    f.zug([(-5.6, 6.0, 2.0), (-3.6, 3.6, 2.1), (-4.0, 0.6, 2.1), (-1.8, -3.4, 2.1), (-2.4, -8.0, 2.0)], 0.26, 0.4, s.hell)
    f.zug([(5.4, 5.0, 2.0), (3.6, 1.0, 2.1), (4.4, -3.4, 2.0)], 0.24, 0.4, s.hell)
    # Rahmen: Krallen, Federn, Edelsteine
    for i in range(8):
        w = 45 * i + 22
        c, si = _cs(w)
        f.quader(6.6 * c, 0.6 + 9.2 * si, 1.9, 1.9, 1.9, 1.3, M["silber"], rz=w)
        f.quader(6.6 * c, 0.6 + 9.2 * si, 2.1, 0.9, 0.9, 1.6, M["lapis"] if i % 2 else s.hell, rz=w)
    for q in (-1, 1):
        f.zug([(q * 4.6, 8.6, 1.8), (q * 7.0, 9.6, 2.0), (q * 7.4, 12.2, 2.0), (q * 5.6, 13.4, 2.0)], lambda t: 1.2 - 0.6 * t, 1.0, M["silber"])
        f.add(s.feder((q * 1.6, 10.0, 1.4), (q * 3.8, 14.4, 1.6), 1.6))
        f.zug([(q * 4.8, -7.0, 1.8), (q * 7.2, -8.6, 2.0), (q * 6.6, -11.4, 2.0)], lambda t: 1.2 - 0.6 * t, 1.0, M["silber"])
    f.quader(0, 10.8, 2.0, 2.6, 2.6, 1.6, M["silber"], rz=45)
    f.quader(0, 10.8, 2.2, 1.4, 1.4, 1.8, s.hell, rz=45)
    f.dorn((0, -8.8, 1.6), (0, -12.6, 1.8), 2.0, 1.4, M["silber"])
    return T.schild(s, 6, v, form=f, aura=False)


@einzel("seitenweiser")
def _(s, a, v):
    k = Form()
    # schwebendes aufgeschlagenes Buch, lose Blaetter kreisen, Federkiel als Zeiger
    b = buch(M["leder_blau"], M["silber"], s.hell, offen=True)
    k.add(b, (0, 4.6, 0.4), (-26, 0, 0), 0.92)
    for q in (-1, 1):
        for y in (-3.3, 3.3):
            k.add(Form().quader(0, 0, 0, 1.2, 1.2, 1.0, M["silber"]), (q * 4.6, 4.6 + y * 0.82, 0.4 + (1.4 if y > 0 else -1.2)), (-26, 0, 0))
    k.quader(0, 4.8, 1.4, 0.7, 5.2, 0.4, s.hell, rx=-26)
    papier = M["papier"].mit(farbe=[zeilen()])
    for i in range(7):
        w = 0.9 * i + 0.3
        k.quader(6.0 * math.cos(w), 2.0 + 1.3 * i, 4.0 * math.sin(w), 1.7, 2.2, 0.12, papier, 30 * math.sin(w), math.degrees(-w) + 60, 24 * math.cos(2 * w))
    k.add(s.feder((1.0, 3.6, 2.0), (4.6, 10.6, 1.2), 2.0))
    k.ring(0, 0.2, 0, 2.2, 0.5, 0.6, M["silber"], n=10, achse="y")
    for q in (-1, 1):
        k.zug([(q * 0.6, -1.0, 0), (q * 2.6, -0.4, 0), (q * 3.2, 1.4, 0), (q * 2.2, 2.6, 0)], lambda t: 1.0 - 0.5 * t, 0.9, M["silber"])
    k.quader(0, 0.6, 0, 1.4, 1.4, 1.4, s.hell, 35, 0, 45)
    k.achtkant(-2.2, -0.2, 1.8, M["silber"])
    k.quader(0.9, -2.8, 0.8, 0.7, 4.6, 0.1, M["stoff_rot"], rz=-8)
    return T.stab(s, 6, v, kopf=k, kopfskala=1.05, aura=False)


# ================================================================ Ertrunkene Stadt

@einzel("lockrachen")
def _(s, a, v):
    z = Form()
    haut = M["tuerkis"].mit(farbe=[mischung(TINTE, 8, -8, 0.3)])
    # Anglerfisch: Ober- und Unterkiefer klaffen um die Schiene
    z.platte([(-2.6, -6.4), (2.6, -6.4), (4.0, -0.6), (3.4, 5.0), (2.0, 8.6), (-2.0, 8.6), (-3.4, 5.0), (-4.0, -0.6)], 2.6, haut, rand=1.2, schneide=0.7, z=2.0, profil=prof_flach(1.2, 0.22))
    z.platte([(-2.4, -2.0), (2.4, -2.0), (3.2, 5.0), (2.2, 10.0), (-2.2, 10.0), (-3.2, 5.0)], 1.4, haut, rand=1.0, schneide=0.7, z=-2.0, profil=prof_flach(1.0, 0.22))
    z.kasten(-2.2, 0, 0.4, 2.2, 7.6, 0.8, M["fleisch"])
    z.kasten(-2.0, 0, -1.3, 2.0, 8.6, -1.0, M["fleisch"])
    for i in range(5):
        x = -2.2 + 1.1 * i
        z.dorn((x, 7.6 - 0.3 * abs(i - 2), 1.0), (x * 1.06, 8.8, -1.0 - 0.3 * (i % 2)), 0.8, 0.8, M["knochen"], n=2)
        z.dorn((x * 0.9, 9.2 - 0.3 * abs(i - 2), -1.2), (x, 10.2, 0.6 + 0.3 * (i % 2)), 0.7, 0.7, M["knochen"], n=2)
    for q in (-1, 1):
        z.kugel(q * 3.0, 3.0, 3.0, 1.2, M["perle"], False)
        z.quader(q * 3.4, 3.8, 3.4, 0.9, 0.9, 1.0, M["g_biolum_hell"], rz=45)
        z.platte([(q * 3.4, -2.0), (q * 6.4, -5.2), (q * 5.2, -1.0), (q * 6.2, 1.2), (q * 3.8, 1.0)], 0.5, M["muschel"], rand=0.8, z=1.4, profil=prof_flach(0.6, 0.16))
    # Koederlicht an der Angel
    z.zug([(0, 2.0, 3.2), (0, 2.6, 6.0), (0, 6.6, 8.0), (0, 11.0, 7.2), (0, 12.6, 5.4)], lambda t: 0.9 - 0.4 * t, 0.6, haut)
    z.kugel(0, 13.0, 4.4, 1.3, M["g_biolum_hell"], False)
    z.quader(0, 13.0, 4.4, 2.0, 2.0, 2.0, M["g_biolum"], 35, 0, 45)
    for y in (-4.4, -1.4, 1.4):
        z.platte([(-0.4, y - 1.2), (0.4, y - 1.2), (0.3, y + 1.0), (-0.3, y + 1.0)], 2.4, M["muschel"], rand=0.4, z=3.6)
    return T.armbrust(s, 4, v, zusatz=z)


@einzel("nesselstab")
def _(s, a, v):
    k = Form()
    glocke_m = M["perle"].mit(rampe=PERLE, farbe=[schiller(22, 1.8), mischung(KORALLE, 8, 2, 0.3)], licht=8)
    k.quader(0, 5.4, 0, 7.4, 1.8, 5.6, glocke_m)
    k.quader(0, 5.4, 0, 5.6, 1.76, 7.4, glocke_m)
    k.quader(0, 7.0, 0, 5.8, 1.8, 5.8, glocke_m)
    k.quader(0, 8.4, 0, 3.8, 1.2, 3.8, glocke_m)
    k.quader(0, 4.4, 0, 6.6, 0.5, 6.6, M["g_biolum"], ry=22)
    k.quader(0, 6.4, 0, 2.4, 2.4, 7.0, M["g_biolum_hell"], rz=45)
    k.quader(0, 6.4, 0, 7.0, 2.2, 2.2, M["g_perle"], rx=45)
    # Tentakel in Wellen
    for i in range(8):
        c, si = _cs(45 * i + 10)
        r = 2.9
        l = 5.0 + 1.6 * (i % 3)
        pts = [(r * c + 0.5 * math.sin(i + j * 1.6), 4.4 - l * j / 4, r * si + 0.5 * math.cos(i * 2 + j * 1.6)) for j in range(5)]
        k.zug(pts, lambda t: 0.6 - 0.25 * t, lambda t: 0.6 - 0.25 * t, M["g_biolum"] if i % 2 else M["koralle"])
    for q in (-1, 1):
        k.zug([(q * 0.6, -1.2, 0), (q * 2.4, 0, 0), (q * 2.0, 2.2, 0), (q * 0.8, 4.2, 0)], lambda t: 1.0 - 0.3 * t, 0.9, M["tuerkis"])
        # kleine Begleitquallen
        x, y = q * 5.6, 8.6 - q * 1.6
        k.quader(x, y, 0.6 * q, 1.9, 1.0, 1.9, glocke_m)
        k.quader(x, y + 0.6, 0.6 * q, 1.2, 0.7, 1.2, glocke_m)
        for d in (-0.5, 0.5):
            k.quader(x + d, y - 1.3, 0.6 * q, 0.22, 1.8, 0.22, M["g_biolum_hell"])
    k.quader(0, -0.4, 0, 1.6, 1.6, 2.2, M["perle"], rz=45)
    k.achtkant(-2.2, -0.6, 1.9, M["muschel"])
    return T.stab(s, 6, v, kopf=k, kopfskala=1.1, aura=False)


# ================================================================ Titanengrab

@einzel("schakalgabel")
def _(s, a, v):
    k = Form()
    m = M["gold"].mit(farbe=[saum(LAPIS, 0.7, 0.4)])
    k.platte(stationen((1.6, -0.8, 0.8), (6.0, -1.0, 1.0), (7.6, -1.9, 1.9), (9.4, -1.1, 1.1), (15.4, 0, 0)), 1.1, m, rand=0.8, profil=prof_klinge(0.8, grat=0.3))
    for q in (-1, 1):
        k.platte([(q * 0.6, -0.8), (q * 3.8, -1.2), (q * 6.0, 1.2), (q * 5.8, 5.6), (q * 6.6, 6.2), (q * 5.2, 11.8), (q * 4.2, 6.2), (q * 4.6, 5.4), (q * 4.4, 2.0), (q * 3.0, 0.8), (q * 0.6, 1.0)], 1.1, m, rand=0.8, profil=prof_klinge(0.8))
        k.quader(q * 5.1, 3.0, 0, 1.2, 1.2, 1.5, M["lapis"], rz=45)
    # Schakalkopf, darunter die Herzwaage
    for z, w in ((1.0, 0), (-1.0, 180)):
        h = Form()
        h.quader(0, 1.0, 0, 2.6, 2.6, 1.6, M["obsidian"])
        h.quader(0, 0.0, 1.2, 1.4, 1.4, 2.4, M["obsidian"])
        h.quader(0, 0.5, 2.5, 0.8, 0.5, 0.4, M["leder_dunkel"])
        for q in (-1, 1):
            h.dorn((q * 0.9, 2.0, -0.2), (q * 1.4, 5.0, -0.2), 1.1, 0.7, M["obsidian"], n=2)
            h.quader(q * 0.75, 1.3, 0.85, 0.7, 0.4, 0.3, M["g_sonne_hell"], rz=q * 12)
        h.quader(0, -1.0, 0.3, 3.4, 0.9, 2.0, M["lapis"])
        h.quader(0, -1.7, 0.2, 3.0, 0.6, 1.8, M["gold"])
        k.add(h, (0, 0.4, z), (0, w, 0))
    k.balken((-5.2, -2.6, 0), (5.2, -3.4, 0), 0.6, 0.8, M["gold"])
    for q, y in ((-1, -2.6), (1, -3.4)):
        for d in (-1.0, 1.0):
            k.balken((q * 5.0, y, 0), (q * 5.0 + d, y - 3.0, 0), 0.2, 0.2, M["gold"])
        k.achtkant(y - 3.6, y - 3.0, 2.8, M["gold"], x=q * 5.0)
    k.quader(-5.0, -4.8, 0, 1.4, 1.4, 1.4, M["g_rubin_hell"], 35, 0, 45)
    k.add(Spiegel().feder((4.2, -6.0, 0), (6.2, -3.6, 0.2), 1.2))
    k.achtkant(-2.6, -0.6, 1.8, M["gold"])
    return T.dreizack(s, 6, v, kopf=k, aura=False)


@einzel("saeulenstempel")
def _(s, a, v):
    k = Form()
    stein = M["sandstein"].mit(muster=[rillen(0.9, 0.2)])
    # liegende Saeule mit Kapitellen, Hieroglyphen glimmen
    for i, (x0, x1, b, m) in enumerate(((-5.2, 5.2, 5.4, stein), (-6.2, -4.8, 6.6, M["gold"]), (4.8, 6.2, 6.6, M["gold"]), (-7.6, -6.0, 7.8, M["sandstein"]), (6.0, 7.6, 7.8, M["sandstein"]), (-8.2, -7.4, 8.4, M["gold"]), (7.4, 8.2, 8.4, M["gold"]), (-1.2, 1.2, 6.4, M["lapis"]), (-1.6, -1.1, 6.7, M["gold"]), (1.1, 1.6, 6.7, M["gold"]))):
        k.add(Form().achtkant(x0, x1, b, m), (0, 0, 0), (0, 0, -90))
    for q in (-1, 1):
        k.quader(q * 8.3, 0, 0, 0.4, 3.6, 3.6, M["lapis"], rx=45)
        k.quader(q * 8.4, 0, 0, 0.4, 2.0, 2.0, M["g_sonne_hell"], rx=45)
        k.auflage(q * 3.2 - 1.0, -2.0, q * 3.2 + 1.0, 2.0, 5.6, s.rune)
        for z in (-1, 1):
            # Lotosblaetter am Kapitell
            k.dorn((q * 6.2, 1.0, z * 3.2), (q * 8.0, 1.6, z * 5.0), 1.8, 0.7, M["lapis"], n=2)
            k.dorn((q * 6.2, -1.0, z * 3.2), (q * 8.0, -1.6, z * 5.0), 1.8, 0.7, M["lapis"], n=2)
        k.dorn((q * 6.2, 3.4, 0), (q * 8.2, 5.4, 0), 2.0, 0.8, M["lapis"], n=2)
        k.dorn((q * 6.2, -3.4, 0), (q * 8.2, -5.4, 0), 2.0, 0.8, M["lapis"], n=2)
        k.add(s.fluegel(5.0, 3.6, q, 0.7), (q * 0.6, 3.4, 0))
        k.quader(0, 0, q * 3.4, 2.2, 2.2, 0.8, M["gold"], rz=45)
        k.quader(0, 0, q * 3.6, 1.2, 1.2, 0.8, M["g_sonne_hell"], rz=45)
    k.kugel(0, 5.0, 0, 1.5, M["g_sonne"], False)
    k.ring(0, 5.0, 0, 2.2, 0.5, 0.7, M["gold"], n=10)
    for x, y, z in ((4.4, 4.6, 1.6), (-4.2, -4.6, 1.2), (-5.4, 4.4, -1.4)):
        k.quader(x, y, z, 0.9, 0.7, 0.8, M["sandstein"], 30, 20, 40)
    return T.streitkolben(s, 6, v, kopf=k, H=6, hy=15.4, aura=False)


def rillen(per, tief):
    def f(u):
        if u.achse == u.lang:
            return np.zeros(len(u.i))
        a = [x for x in range(3) if x not in (u.lang, u.achse)][0]
        w = (u.L[:, a] / per) % 1.0
        return np.where(w < 0.3, -tief, np.where(w < 0.6, tief * 0.3, 0))
    return f


# ================================================================ Die Leere

@einzel("kehrseite")
def _(s, a, v):
    f = Form()
    hell = M["porzellan"].mit(rampe=SILBER, basis=0.72, farbe=[randfarbe(GOLD, 0.6, 0.1), saum(RISS, 1.4, 0.4, 0.0)])
    dunkel = s._m()
    # zwei Haelften eines Schildes, gegeneinander verschoben, dazwischen der Riss
    h = [(0.5, -9.8), (3.0, -7.8), (6.6, -2.2), (6.8, 5.0), (4.8, 8.6), (1.6, 10.6), (0.2, 7.0), (1.4, 3.0), (0.2, -0.8), (1.2, -5.0)]
    f.add(Form().platte(h, 1.2, hell, rand=1.3, schneide=1.3, profil=prof_flach(1.1, 0.2)), (0.5, 0.8, 1.9), (0, -6, 0))
    d = [(-0.5, 9.6), (-3.0, 10.6), (-6.4, 7.0), (-7.0, 0.6), (-5.0, -5.6), (-0.8, -11.2), (0.2, -6.4), (-0.8, -2.4), (0.4, 1.8), (-0.8, 5.6)]
    f.add(Form().platte(d, 1.2, dunkel, rand=1.3, schneide=1.3, profil=prof_flach(1.1, 0.2)), (-0.5, -0.6, 1.5), (0, 6, 0))
    f.zug([(0.2, 10.4, 1.4), (-0.2, 6.6, 1.4), (0.8, 2.4, 1.4), (-0.4, -1.6, 1.4), (0.6, -5.8, 1.4), (-0.2, -10.6, 1.4)], 1.5, 0.5, s.glut)
    f.zug([(0.2, 10.4, 1.5), (-0.2, 6.6, 1.5), (0.8, 2.4, 1.5), (-0.4, -1.6, 1.5), (0.6, -5.8, 1.5), (-0.2, -10.6, 1.5)], 0.6, 0.7, s.hell)
    # je ein Auge der Gegenseite
    f.scheibe(3.8, 3.4, 2.5, 1.7, 0.9, Mat(LEERE, 0.12, kante=0.1))
    f.quader(3.8, 3.4, 2.9, 1.1, 1.1, 0.7, s.hell, rz=45)
    f.scheibe(-3.8, -2.6, 2.3, 1.7, 0.9, M["porzellan"])
    f.quader(-3.8, -2.6, 2.7, 1.1, 1.1, 0.7, Mat(LEERE, 0.12, kante=0.1), rz=45)
    for i in range(6):
        y = -8 + 3.2 * i
        f.quader((-1) ** i * (7.6 + 0.4 * (i % 3)), y, 1.6 + 0.3 * (i % 2), 0.9, 1.6, 0.8, M["leere"] if i % 2 else M["silber"], 20 * i, 30 * i, 24 * i)
    for q, m in ((1, M["silber"]), (-1, M["leere"])):
        f.dorn((q * 4.4, 8.4 * (1 if q > 0 else 0.9), 1.6), (q * 7.2, 12.0, 1.8), 1.6, 1.0, m)
        f.dorn((q * 4.6, -6.4, 1.6), (q * 7.0, -9.6, 1.8), 1.6, 1.0, m)
    return T.schild(s, 6, v, form=f, aura=False)


@einzel("sternnadel")
def _(s, a, v):
    k = Form()
    m = M["silber"].mit(farbe=[mischung(LEERE, 8, -1, 0.3), randfarbe(RISS, 0.4, 0.1)])
    # Nadel mit Oehr, der Faden fuehrt durch ein Sternbild
    k.platte([(-0.9, 0), (-1.9, 2.4), (-1.9, 5.6), (-0.9, 8.0), (-0.6, 13), (0, 20), (0.6, 13), (0.9, 8.0), (1.9, 5.6), (1.9, 2.4), (0.9, 0)], 1.0, m, rand=0.6, profil=prof_klinge(0.6), max_kern=8)
    k.platte([(-0.7, 3.0), (0.7, 3.0), (0.8, 5.0), (0, 6.2), (-0.8, 5.0)], 1.3, Mat(LEERE, 0.06, kante=0.05), rand=0.5)
    k.quader(0, 4.4, 0, 0.6, 2.2, 1.5, s.hell, rz=0)
    sterne = [(0, 4.4, 0), (3.6, 6.2, 0.6), (5.4, 9.6, -0.4), (2.6, 12.2, 0.8), (-2.8, 11.0, 0.4), (-4.8, 7.6, -0.6), (-3.2, 2.2, 0.6), (-5.6, -0.4, 0)]
    for i in range(len(sterne) - 1):
        k.balken(sterne[i], sterne[i + 1], 0.2, 0.2, s.hell)
    for i, (x, y, z) in enumerate(sterne[1:]):
        r = 1.0 if i % 3 == 0 else 0.75
        k.quader(x, y, z, r, r, r, s.hell, 35, 0, 45)
        k.quader(x, y, z, r * 0.28, r * 2.4, r * 0.28, s.hell)
        k.quader(x, y, z, r * 2.4, r * 0.26, r * 0.26, s.hell)
    k.ring(0, -0.8, 0, 2.0, 0.5, 0.8, M["silber"], n=10)
    k.quader(0, -0.8, 0, 1.6, 1.6, 1.2, s.glut, rz=45)
    for q in (-1, 1):
        k.platte([(q * 1.8, -1.6), (q * 4.0, -2.0), (q * 5.0, 1.0), (q * 3.2, 0.2)], 0.7, s._m(), rand=0.6)
    return T.speer(s, 5, v, spitze=k, aura=False, y1=10, y0=-20)


# ================================================================ Walkadaver

@einzel("rippenbogen")
def _(s, a, v):
    def arm(H, a_, v_, biege):
        f = Form()
        pts = s.armlinie(H, biege, 6)
        f.zug(pts, lambda t: 2.3 - 1.2 * t, lambda t: 1.7 - 0.8 * t, M["walknochen"], ueber=0.3)
        # zweite, kuerzere Rippe davor, Barten dazwischen
        p2 = [(x - 1.9 - 0.5 * i * (1 if i < 3 else 0.2), y * 0.84, 0) for i, (x, y, z) in enumerate(pts[:5])]
        f.zug(p2, lambda t: 1.4 - 0.9 * t, lambda t: 1.2 - 0.6 * t, M["walknochen"])
        for i in (1, 2, 3):
            f.balken((pts[i][0] - 0.4, pts[i][1], 0), (p2[i][0] + 0.2, p2[i][1], 0), 0.5, 0.4, M["walhaut"])
            f.quader(pts[i][0], pts[i][1] + 0.9, 0, 0.8, 0.8, 1.9 - 0.2 * i, s.glut, rz=30 * i)
        f.quader(pts[0][0] - 0.2, pts[0][1] + 0.4, 0, 2.4, 2.0, 2.1, M["walfleisch"], rz=8)
        f.quader(pts[-1][0] - 0.1, pts[-1][1], 0, 1.2, 1.0, 1.2, M["walknochen"], rz=30)
        return f

    def harpune():
        f = Form()
        f.kasten(-10, -0.3, -0.3, 3.4, 0.3, 0.3, M["holz_bleich"])
        f.platte([(-13.6, 0), (-10.4, 1.5), (-10.8, 0.4), (-9.4, 0.5), (-9.4, -0.5), (-10.8, -0.4), (-10.4, -1.5)], 0.7, M["walknochen"], rand=0.5, profil=prof_klinge(0.5))
        f.quader(-11.4, 0, 0, 0.8, 0.8, 1.0, s.hell, rz=45)
        f.zug([(2.6, -0.2, 0.3), (3.6, -1.4, 0.4), (3.0, -2.8, 0.2)], 0.3, 0.3, M["seide"])
        return f
    g = Form()
    g.achtkant(-2.2, 2.2, 1.9, M["walhaut"])
    for y in (-1.9, 0, 1.9):
        g.quader(-1.0, y, 0, 1.6, 1.4, 2.2, M["walknochen"])
        g.dorn((-1.6, y, 0), (-3.4, y * 1.3 + 0.2, 0), 1.2, 0.9, M["walknochen"], n=2)
    g.quader(-1.2, 0, 0, 0.9, 0.9, 2.8, s.hell, rz=45)
    return T.bogen(s, 5, v, H=27, arm=arm, griff=g, pfeil=harpune, aura=False)


@einzel("bartenforke")
def _(s, a, v):
    k = Form()
    # Walfluke als Krone, drei Knochenzinken, Barten wie Vorhaenge
    for q in (-1, 1):
        k.platte([(q * 0.4, -1.4), (q * 3.4, -1.8), (q * 6.2, 0.4), (q * 6.6, 4.6), (q * 5.6, 12.0), (q * 4.2, 6.0), (q * 4.0, 3.0), (q * 2.2, 1.4), (q * 0.4, 1.4)], 1.4, M["walknochen"], rand=1.0, profil=prof_klinge(0.9))
        for i in range(5):
            x = q * (1.2 + 0.6 * i)
            k.balken((x, 1.4 + 0.3 * i, 0), (x * 1.04, 5.6 - 0.2 * i, 0.1), 0.42, 0.3, M["walhaut"])
        k.platte([(q * 0.6, -2.0), (q * 4.0, -1.8), (q * 7.4, -4.6), (q * 8.6, -2.6), (q * 6.0, 0.8), (q * 0.8, 0.8)], 0.8, M["walhaut"], rand=0.9, profil=prof_flach(0.8, 0.2))
        for i, (x, y) in enumerate(((5.6, 2.6), (5.5, 5.4), (5.4, 8.0))):
            k.quader(q * x, y, 0, 0.9 - 0.12 * i, 0.9 - 0.12 * i, 1.7, s.glut, rz=20 * i)
        k.quader(q * 5.6, -2.4, 0, 0.7, 0.7, 1.1, s.hell, rz=45)
    k.platte(stationen((0.6, -1.0, 1.0), (5.0, -1.2, 1.2), (8.0, -1.9, 1.9), (9.8, -1.1, 1.1), (15.8, 0, 0)), 1.3, M["walknochen"], rand=0.9, profil=prof_klinge(0.9, grat=0.3))
    for i in range(3):
        k.quader(0, 5.0 + 2.2 * i, 0, 1.0 - 0.15 * i, 1.0 - 0.15 * i, 1.7, s.glut, rz=45)
    k.kugel(0, -0.2, 0, 1.9, M["walfleisch"], False)
    k.scheibe(0, 0, 0, 1.3, 4.2, M["walhaut"])
    k.quader(0, 0, 0, 1.4, 0.8, 4.6, s.hell)
    k.quader(0, 0, 0, 0.35, 0.9, 4.8, M["tinte"])
    return T.dreizack(s, 6, v, kopf=k, aura=False)


# ================================================================ Himmelswerft

@einzel("takelbogen")
def _(s, a, v):
    def arm(H, a_, v_, biege):
        f = Form()
        pts = s.armlinie(H, biege, 5)
        f.zug(pts, lambda t: 2.0 - 0.9 * t, lambda t: 1.6 - 0.6 * t, M["holz"])
        for i in (1, 2, 3, 4):
            f.quader(pts[i][0], pts[i][1], 0, 2.1 - 0.25 * i, 0.6, 2.0 - 0.25 * i, M["kupfer"], rz=8 * i - 16)
        # Segel vor dem Arm, Rahe, Taue, Blockrolle, Wimpel
        f.add(s.segel([(pts[1][0] - 1.0, pts[1][1] - 1.0), (pts[4][0] - 1.4, pts[4][1]), (pts[3][0] - 4.0, pts[3][1] + 0.2), (pts[2][0] - 4.8, pts[2][1] - 0.8)], 0.3))
        f.balken((pts[1][0] - 0.6, pts[1][1] - 1.0, 0), (pts[2][0] - 5.4, pts[2][1] - 1.0, 0), 0.5, 0.5, M["holz_dunkel"])
        f.balken((pts[2][0] - 5.2, pts[2][1] - 0.8, 0), (pts[4][0] - 0.8, pts[4][1] + 0.4, 0), 0.2, 0.2, M["seide"])
        f.scheibe(pts[3][0], pts[3][1], 0, 0.9, 1.9, M["messing"])
        e = pts[-1]
        f.balken(e, (e[0] - 0.6, e[1] + 2.6, 0), 0.5, 0.5, M["holz_dunkel"])
        f.platte([(e[0] - 0.6, e[1] + 2.6), (e[0] - 0.5, e[1] + 1.2), (e[0] - 3.4, e[1] + 1.6)], 0.2, M["stoff_rot"], rand=0.5)
        f.quader(e[0] - 0.7, e[1] + 3.0, 0, 0.9, 0.9, 0.9, s.hell, 35, 0, 45)
        return f
    z = Form()
    z.add(s.steuerrad(2.4, 1.4), (-1.6, 0, 0))
    z.quader(-1.6, 0, 0, 0.9, 0.9, 2.4, s.hell, rz=45)
    return T.bogen(s, 5, v, H=26, arm=arm, zusatz=z, aura=False)


@einzel("enterspiess")
def _(s, a, v):
    k = Form()
    k.platte(stationen((0, -0.7, 0.7), (4.0, -1.0, 1.0), (6.0, -2.2, 2.2), (8.4, -1.4, 1.4), (14.6, 0, 0)), 1.0, M["stahl"].mit(farbe=[saum(KUPFER, 0.7, 0.4)]), rand=0.9, profil=prof_klinge(0.9, grat=0.3))
    # drei Enterhaken
    for i in range(3):
        g = Form()
        g.zug([(0.6, -1.2, 0), (3.4, -0.2, 0), (5.2, -2.2, 0), (5.0, -4.8, 0)], lambda t: 1.4 - 0.5 * t, 1.1, M["dunkelstahl"])
        g.dorn((5.1, -4.4, 0), (3.6, -7.2, 0), 1.2, 0.9, M["stahl"], n=2)
        g.quader(3.6, -0.6, 0, 1.0, 1.0, 1.4, M["kupfer"], rz=45)
        k.add(g, (0, 2.4, 0), (0, 120 * i, 0))
    k.achtkant(-0.6, 2.6, 2.4, M["kupfer"])
    k.achtkant(0.6, 1.4, 2.8, M["messing"])
    k.zug([(0.2, 3.0, 0.7), (-0.5, 5.2, 0.7), (0.5, 7.4, 0.7), (-0.3, 10.2, 0.5)], 0.4, 0.4, s.hell)
    k.zug([(0.2, 3.0, -0.7), (-0.5, 5.2, -0.7), (0.5, 7.4, -0.7), (-0.3, 10.2, -0.5)], 0.4, 0.4, s.hell)
    # Tauwicklung und Wimpel
    k.achtkant(-5.4, -1.0, 2.0, M["seide"].mit(basis=0.46, muster=[ringe(0.7, 0.24)]))
    k.zug([(0.8, -4.8, 0.6), (2.2, -6.4, 0.8), (1.6, -8.6, 0.6), (2.6, -10.4, 0.6)], 0.5, 0.5, M["seide"].mit(basis=0.46))
    k.add(s.segel([(-0.8, -1.4), (-0.8, -5.0), (-6.4, -2.4)], 0.2))
    k.platte([(-0.8, -2.4), (-0.8, -3.6), (-4.6, -2.8)], 0.34, M["stoff_rot"], rand=0.5)
    return T.speer(s, 5, v, spitze=k, aura=False, y1=12)


# ================================================================ Sternenwrack

@einzel("kielspalter")
def _(s, a, v):
    f = Form()
    m = s._m()
    # abgerissene Kielplatte mit Spanten, Riss voller Plasma
    p = [(0.4, -4.0), (3.4, -5.0), (6.0, -8.6), (9.6, -9.4), (11.8, -5.0), (11.0, -2.6), (12.4, -0.6), (11.4, 1.6), (12.2, 5.2), (9.4, 9.0), (6.2, 7.6), (3.6, 4.6), (0.4, 4.0)]
    f.platte(p, 1.4, m, rand=1.4, profil=prof_klinge(1.2))
    f.zug([(12.0, -0.4, 0), (9.6, 0.4, 0), (8.0, -0.8, 0), (5.8, 0.6, 0), (3.6, -0.2, 0)], lambda t: 1.1 - 0.5 * t, 1.8, s.glut)
    f.zug([(9.6, 0.4, 0), (8.8, 2.8, 0), (9.4, 5.0, 0)], lambda t: 0.7 - 0.3 * t, 1.74, s.glut)
    f.zug([(8.0, -0.8, 0), (7.6, -3.6, 0), (8.8, -5.6, 0)], lambda t: 0.7 - 0.3 * t, 1.72, s.glut)
    for y0, y1 in ((-6.6, -3.4), (3.2, 6.2)):
        f.balken((3.0, y0 * 0.5, 0), (9.0, y0 if y0 < 0 else y1, 0), 0.9, 2.1, M["huelle_glatt"])
    for x, y in ((4.4, 2.6), (4.4, -2.6), (6.8, 5.4), (6.8, -5.6), (9.6, -7.0), (9.6, 6.6)):
        f.quader(x, y, 0, 0.9, 0.9, 1.9, M["huelle_hell"], rz=45)
    # verbogene Rohre am Bruch, Truemmer
    f.zug([(6.2, 7.4, 0.2), (6.8, 9.6, 0.4), (8.4, 10.4, 0.2)], 0.7, 0.7, M["kupfer"])
    f.zug([(4.0, 4.6, -0.3), (3.6, 7.2, -0.4), (4.8, 8.6, -0.2)], 0.5, 0.5, M["huelle_hell"])
    for i, (x, y) in enumerate(((13.4, 2.6), (13.8, -2.8), (12.8, 7.2), (12.6, -8.0))):
        f.quader(x, y, 0.4 * (-1) ** i, 1.1, 0.8, 0.5, M["huelle_hell"] if i % 2 else s.hell, 30 * i, 40, 30 * i)
    for y in (-3.0, 0, 3.0):
        f.kasten(-1.2, y - 0.7, -1.2, 1.4, y + 0.7, 1.2, M["huelle_glatt"])
    f.quader(0, 0, 0, 1.6, 1.6, 3.0, s.hell, rz=45)
    r = Form()
    r.quader(-2.4, 0, 0, 2.8, 3.4, 2.2, M["huelle"])
    for y in (-1, 1):
        r.quader(-4.2, y, 0, 1.2, 1.4, 1.5, M["huelle_glatt"])
        r.quader(-5.0, y, 0, 0.6, 1.0, 1.1, s.hell)
        r.dorn((-5.2, y, 0), (-8.4, y * 1.3, 0), 0.9, 0.9, s.glut, n=2)
    return T.axt(s, 6, v, blatt=f, ruecken=r, aura=False, y1=12)


@einzel("dreisonnengabel")
def _(s, a, v):
    k = Form()
    m = s._m()
    k.platte(stationen((0, -0.8, 0.8), (3.0, -1.0, 1.0), (4.4, -1.6, 1.6), (5.6, -0.9, 0.9)), 1.1, m, rand=0.7)
    for q in (-1, 1):
        k.platte([(q * 0.6, -1.2), (q * 3.6, -1.6), (q * 6.0, 0.4), (q * 6.2, 3.6), (q * 5.0, 4.4), (q * 4.4, 2.0), (q * 3.0, 0.6), (q * 0.6, 0.8)], 1.1, m, rand=0.8, profil=prof_flach(0.8, 0.2))
        k.kasten(q * 2.4 - 0.9, -0.6, -0.64, q * 2.4 + 0.9, -0.2, 0.64, s.glut)
    # drei Sonnen mit Umlaufringen, darueber die Spitzen
    for x, y, r, gl, gh in ((-5.4, 6.4, 1.5, "plasma", "plasma_hell"), (0, 8.0, 1.9, "sonne", "sonne_hell"), (5.4, 6.4, 1.5, "rose", "rose_hell")):
        k.kugel(x, y, 0, r, M["g_" + gl], False)
        k.quader(x, y, 0, r * 1.5, r * 1.5, r * 1.5, M["g_" + gh], 35, 0, 45)
        k.add(Form().ring(0, 0, 0, r * 1.55, 0.3, 0.4, M["huelle_hell"], n=8), (x, y, 0), (68, 0, 18 if x >= 0 else -18))
        k.platte([(x - 0.9, y + r * 1.1), (x + 0.9, y + r * 1.1), (x + 1.2, y + r + 1.6), (x, y + r + 6.4 + (1.6 if x == 0 else 0)), (x - 1.2, y + r + 1.6)], 0.9, m, rand=0.7, profil=prof_klinge(0.7), max_kern=4)
        k.kasten(x - 0.2, y + r * 1.2, -0.56, x + 0.2, y + r + 3.6, 0.56, M["g_" + gh])
        for d in (-1, 1):
            k.balken((x + d * r * 0.9, y - r * 1.0, 0), (x + d * r * 1.1, y + r * 0.9, 0), 0.5, 0.7, M["huelle_hell"])
    k.achtkant(-2.6, 0.2, 2.2, M["huelle_glatt"])
    k.achtkant(-1.8, -1.2, 2.6, s.glut)
    return T.dreizack(s, 6, v, kopf=k, aura=False)
