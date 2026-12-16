"""Zusammenbau je Waffenart aus den Teilen eines Stils."""
import math

import numpy as np

from waffen_stil import *  # noqa: F401,F403
from waffen_kern import Form


def schwert(s, a, v, L=None, B=None, klinge=None, parier=None, knauf=None, gl=7.0, PB=None, aura=True):
    L = L or (21 + 0.9 * a + 1.5 * v.random())
    B = B or (4.0 + 0.2 * a + 0.4 * v.random())
    f = Form()
    h = gl / 2
    f.add(s.griff(-h, h, a))
    f.add(knauf if knauf is not None else s.knauf(a, v), (0, -h - 0.3, 0))
    f.add(parier if parier is not None else s.parier(PB or (9 + 0.7 * a), a, v), (0, h + 0.9, 0))
    f.add(klinge if klinge is not None else s.klinge(L, B, a, v), (0, h + 1.8, 0))
    if aura and a >= 5:
        s.aura(f, h + 5, h + L, B * 0.66, a, v)
    if a >= 7:
        prunk_klinge(s, f, h + 1.4, L, a, v)
    return {"": f}, {"tp": 0.8, "fp": 0.53, "griff": (0, 0, 0), "seiten": 2 if a < 4 else 3}


def dolch(s, a, v, L=None, B=None, klinge=None, parier=None, knauf=None, PB=None, aura=True):
    L = L or (11.5 + 0.5 * a + v.random())
    B = B or (3.2 + 0.12 * a)
    f = Form()
    f.add(s.griff(-2.6, 2.6, a, 1.4))
    f.add(knauf if knauf is not None else s.knauf(min(a, 4), v), (0, -2.8, 0), skala=0.8)
    f.add(parier if parier is not None else s.parier(PB or (8.0 + 0.4 * a), min(a, 4), v), (0, 3.4, 0), skala=0.72)
    f.add(klinge if klinge is not None else s.klinge(L, B, a, v), (0, 4.0, 0))
    if aura and a >= 5:
        s.aura(f, 6, 3 + L, B * 0.6, min(a, 5), v)
    if a >= 7:
        prunk_klinge(s, f, 4.0, L * 1.1, a, v, 0.66)
    return {"": f}, {"tp": 0.85, "fp": 0.66, "kipp_fp": 12, "griff": (0, 0, 0), "seiten": 2 if a < 5 else 3}


def axt(s, a, v, H=None, W=None, blatt=None, ruecken=None, doppel=False, y0=-7, y1=13, aura=True, kopf=10.0):
    H = H or (11.5 + 0.6 * a)
    W = W or (7.8 + 0.4 * a)
    f = Form()
    f.add(s.schaft(y0, y1, a, v, 1.25, (-4, 2.5)))
    f.add(s.schuh(a, v), (0, y0, 0), skala=0.85)
    b = blatt if blatt is not None else s.axtblatt(H, W, a, v)
    f.add(b, (0.4, kopf, 0))
    if doppel or (a >= 7 and blatt is None):
        f.add(b, (-0.4, kopf, 0), spiegel="x")
    else:
        f.add(ruecken if ruecken is not None else s.ruecken(H, a, v), (-0.2, kopf, 0))
    if a >= 3:
        f.add(s.spitze(5 + 0.4 * a + (2 if a >= 7 else 0), 2.0, min(a, 4), v), (0, y1 + 0.4, 0), skala=0.8)
    else:
        f.kasten(-0.8, y1 - 0.4, -0.8, 0.8, y1 + 0.8, 0.8, s.metall_m)
    if aura and a >= 5:
        s.aura(f, 8, 17, 4, a, v)
    if a >= 7:
        prunk_kopf(s, f, kopf, 5.4, a, v)
    return {"": f}, {"tp": 0.8, "fp": 0.56, "griff": (0, -1, 0), "seiten": 2 if a < 4 else 3}


def streitkolben(s, a, v, B=None, H=None, T=None, kopf=None, y0=-8, y1=12, hy=None, aura=True):
    B = B or (10 + 0.4 * a)
    H = H or (6.4 + 0.2 * a)
    T = T or (6.0 + 0.2 * a)
    f = Form()
    f.add(s.schaft(y0, y1, a, v, 1.35, (-4, 2.5)))
    f.add(s.knauf(min(a, 4), v), (0, y0 + 0.2, 0), skala=0.9)
    f.add(kopf if kopf is not None else s.hammer(B, H, T, a, v), (0, hy or y1 + H * 0.4, 0))
    f.kasten(-1.1, y1 - 1.6, -1.1, 1.1, y1 + 0.1, 1.1, s.metall_m)
    if aura and a >= 5:
        s.aura(f, 8, 18, 6, a, v)
    if a >= 7:
        oben = (hy or y1 + H * 0.4) + H * 0.42
        f.add(s.spitze(8, 3.4, 2, v), (0, oben, 0))
        prunk_kopf(s, f, oben - H * 0.42, 6.6, a, v)
    return {"": f}, {"tp": 0.86, "fp": 0.5, "griff": (0, -1, 0), "seiten": 2 if a < 4 else 3}


def mit_bild(fn):
    """Stangenwaffen bekommen fuers Inventar ein zweites Modell mit kurzem Schaft."""
    def f(s, a, v, *args, **kw):
        st = v.bit_generator.state
        formen, o = fn(s, a, v, *args, **kw)
        v.bit_generator.state = st
        kurz = dict(kw)
        kurz["y0"] = kw.get("bild_y0", -5.5)
        kurz["griff"] = (-3.2, 0.6)
        kurz.pop("bild_y0", None)
        bild, _ = fn(s, a, v, *args, **kurz)
        formen["bild"] = bild[""]
        return formen, o
    return f


@mit_bild
def speer(s, a, v, L=None, B=None, spitze=None, y0=-21, y1=13, aura=True, griff=(-3, 3)):
    L = L or (10 + 0.6 * a)
    B = B or (4.8 + 0.3 * a)
    f = Form()
    f.add(s.schaft(y0, y1, a, v, 1.3, griff))
    f.add(s.schuh(a, v), (0, y0, 0))
    f.add(spitze if spitze is not None else s.spitze(L, B, a, v), (0, y1 + 1.0, 0))
    if a >= 4:
        f.kasten(-0.85, y1 - 4, -0.85, 0.85, y1 - 3.2, 0.85, s.akzent)
        f.quader(0, y1 - 3.6, 0, 1.1, 1.1, 2.1, s.glut, rz=45)
        for q in (-1, 1):
            f.quader(q * 0.9, y1 - 6.2, 0, 0.9, 4.2, 0.1, s.stoff, rz=q * 9)
    if a >= 7:
        f.add(s.parier(10, 4, v), (0, y1 + 0.6, 0), skala=0.85)
        f.add(heiligenschein(s, 4.2, 6), (0, y1 + 2.4, 0))
    if aura and a >= 5:
        s.aura(f, y1, y1 + L * 0.8, 3, a, v)
    return {"": f}, {"tp": 0.92, "fp": 0.6, "griff": (0, 0, 0), "seiten": 2 if a < 5 else 3}


@mit_bild
def dreizack(s, a, v, kopf=None, y0=-20, y1=12, aura=True, griff=(-3, 3)):
    f = Form()
    f.add(s.schaft(y0, y1, a, v, 1.3, griff))
    f.add(s.schuh(a, v), (0, y0, 0))
    if kopf is None:
        kopf = Form()
        kopf.add(s.spitze(10 + 0.4 * a, 2.8, a, v), (0, 0, 0))
        for q in (-1, 1):
            kopf.zug([(q * 0.5, -0.6, 0), (q * 3.0, -0.2, 0), (q * 3.6, 2.0, 0)], 1.2, 1.1, s.metall_m)
            kopf.add(s.spitze(6.4 + 0.3 * a, 2.0, 1, v), (q * 3.6, 2.0, 0), skala=0.9)
    f.add(kopf, (0, y1 + 0.6, 0))
    if a >= 7:
        f.add(heiligenschein(s, 5.6, 8), (0, y1 + 3.0, 0))
    if aura and a >= 5:
        s.aura(f, y1, y1 + 10, 6, a, v)
    return {"": f}, {"tp": 0.82, "fp": 0.64, "griff": (0, 0, 0), "seiten": 2 if a < 5 else 3}


@mit_bild
def stab(s, a, v, kopf=None, y0=-15, y1=13, aura=True, kopfskala=1.25, griff=(-3, 3)):
    f = Form()
    f.add(s.schaft(y0, y1, a, v, 1.35, griff))
    f.add(s.schuh(a, v), (0, y0, 0), skala=0.9)
    f.add(kopf if kopf is not None else s.stabkopf(a, v), (0, y1 + 1.2, 0), skala=kopfskala)
    if a >= 4:
        f.quader(0, y1 - 3.0, 0, 1.3, 1.3, 1.9, s.juwel, rz=45)
        f.kasten(-0.9, y1 - 3.6, -0.8, 0.9, y1 - 2.4, 0.8, s.akzent)
    if a >= 7:
        kopfskala *= 1.1
        nk = s.spitze(7.5, 2.6, 1, v)
        for q in (-1, 1):
            f.add(nk, (q * 1.2, y1 + 0.4, 0), (0, 0, -q * 62), 0.85, spiegel="x" if q < 0 else "")
        f.add(heiligenschein(s, 6.6, 8, (72, 0, 10)), (0, y1 + 6.0, 0))
    if aura and a >= 5:
        s.aura(f, y1 + 1, y1 + 8, 5, a, v)
    return {"": f}, {"tp": 0.8, "fp": 0.6, "kipp_tp": -30, "kipp_fp": 26, "griff": (0, 0, 0), "seiten": 2 if a < 4 else 3}


def werkzeug(s, a, v, kopf, y0=-9, y1=13):
    f = Form()
    f.add(s.schaft(y0, y1, a, v, 1.25, (-4, 2.5)))
    f.add(s.schuh(a, v), (0, y0, 0), skala=0.8)
    f.add(kopf, (0, y1, 0))
    return {"": f}, {"tp": 0.8, "fp": 0.6, "griff": (0, -1, 0), "seiten": 2}


def picke(s, a, v):
    f = Form()
    pts = [(-8.6, -2.4, 0), (-6.2, 0.2, 0), (-3, 1.4, 0), (0, 1.7, 0), (3, 1.4, 0), (6.2, 0.2, 0), (8.6, -2.4, 0)]
    f.zug(pts[1:-1], 1.9, 1.6, s.klinge_m)
    for q in (-1, 1):
        f.dorn((q * 5.8, 0.5, 0), (q * 9.0, -3.0, 0), 1.8, 1.5, s.klinge_m)
    f.kasten(-1.2, -0.6, -1.1, 1.2, 2.8, 1.1, s.metall_m)
    f.quader(0, 1.4, 0, 1.3, 1.3, 2.6, s.akzent, rz=45)
    return f


def beweglich(f, ab):
    """Sehne und Geschoss werfen keinen gemalten Schatten, damit alle Zustaende dieselben Texturen teilen."""
    for k in f.k[ab:]:
        k.mat = k.mat.mit(deckend=False)
        k.seed = 900 + k.seed % 7


BOGENZUG = {"": (0.0, 0.0), "zug0": (2.2, 1.0), "zug1": (4.6, 2.2), "zug2": (7.2, 3.6)}


def bogen(s, a, v, H=None, griff=None, arm=None, pfeil=None, aura=True, sehne=None, zusatz=None):
    H = H or (23.5 + 0.5 * a)
    st = v.bit_generator.state
    formen = {}
    for z, (zug, biege) in BOGENZUG.items():
        v.bit_generator.state = st
        f = Form()
        f.add(griff if griff is not None else s.bogengriff(a, v))
        w = (arm or s.wurfarm)(H, a, v, biege)
        f.add(w)
        f.add(w, spiegel="y")
        if zusatz:
            f.add(zusatz)
        if a >= 7:
            # zweites, kleineres Armpaar und ein Wappen am Griff
            w2 = s.wurfarm(H * 0.62, 3, v, 0)
            f.add(w2, (-1.6, 0.4, 0), (0, 0, -24), 0.8)
            f.add(w2, (-1.6, -0.4, 0), (0, 0, 24), 0.8, spiegel="y")
            f.quader(-1.4, 0, 0, 2.2, 2.2, 1.9, s.akzent, rz=45)
            f.quader(-1.4, 0, 0, 1.3, 1.3, 2.4, getattr(s, "hell", s.glut), rz=45)
        if aura and a >= 5:
            v.bit_generator.state = st
            s.aura(f, -H * 0.32, H * 0.32, 3, a, v)
        fest = len(f.k)
        ende = s.armlinie(H, biege)[-1]
        sx = ende[0] + 0.1
        nock = (sx + zug * 1.15, 0, 0) if zug else None
        m = sehne or s.sehne
        if nock:
            for q in (-1, 1):
                f.balken((sx, q * ende[1], 0), nock, 0.3, 0.3, m, roll=20 * q)
            f.add((pfeil or s.pfeil)(), (nock[0] - 3.2, 0, 0))
        else:
            f.kasten(sx - 0.15, -ende[1], -0.15, sx + 0.15, ende[1], 0.15, m)
        beweglich(f, fest)
        formen[z] = f
    return formen, {"tp": 0.86, "fp": 0.66, "griff": (0, 0, 0), "seiten": 3}


ARMBRUSTZUG = {"": (0.0, 0.0), "zug0": (2.0, 0.0), "zug1": (4.4, 1.2), "zug2": (6.6, 2.4), "pfeil": (6.6, 2.4), "rakete": (6.6, 2.4)}


def armbrust(s, a, v, B=None, rumpf=None, arm=None, bolzen=None, aura=False, zusatz=None, sehne=None):
    """Schuss zeigt nach +Y, Oberseite nach +Z."""
    B = B or (18 + 0.5 * a)
    st = v.bit_generator.state
    formen = {}
    for z, (zug, biege) in ARMBRUSTZUG.items():
        v.bit_generator.state = st
        f = Form()
        f.add(rumpf if rumpf is not None else armbrustrumpf(s, a, v))
        armf = (arm or armbrustarm)(s, B, a, v, biege)
        f.add(armf)
        f.add(armf, spiegel="x")
        if zusatz is not None:
            f.add(zusatz)
        if a >= 7:
            f.add(s.parier(8, 3, v), (0, 8.6, 0.2), (0, 0, 0), 0.7)
            f.add(s.spitze(6, 2.8, 1, v), (0, 9.4, 0.2), skala=0.8)
            f.add(heiligenschein(s, 3.4, 6, (0, 0, 0)), (0, 6.6, 1.6))
        fest = len(f.k)
        ende = armbrustlinie(s, B, biege)
        m = sehne or s.sehne
        sy = ende[1]
        ny = 3.6 - zug if zug else sy
        if zug:
            for q in (-1, 1):
                f.balken((q * ende[0], sy, 1.1), (0, ny, 1.2), 0.3, 0.3, m, roll=15 * q)
        else:
            f.kasten(-ende[0], sy - 0.15, 0.95, ende[0], sy + 0.15, 1.25, m)
        if z == "pfeil":
            f.add(bolzen if bolzen is not None else bolzenform(s), (0, ny, 1.35))
        if z == "rakete":
            f.add(raketenform(s), (0, ny, 1.5))
        beweglich(f, fest)
        formen[z] = f
    return formen, {"tp": 0.78, "fp": 0.6, "griff": (0, -1.0, 0), "seiten": 3}


def armbrustrumpf(s, a, v):
    f = Form()
    f.kasten(-1.0, -11, -0.9, 1.0, 8.4, 0.5, s.schaft_m)
    f.kasten(-1.3, -11.6, -2.2, 1.3, -7.2, 0.7, s.schaft_m)
    f.kasten(-0.45, -6, 0.3, 0.45, 8.0, 0.75, s.metall_m)
    f.kasten(-0.75, -4.2, -2.6, 0.75, -1.4, -0.6, s.griff_m)
    f.kasten(-0.25, -0.8, -2.2, 0.25, 0.6, -0.7, s.metall_m)
    f.kasten(-1.35, 5.4, -1.3, 1.35, 8.8, 0.9, s.metall_m)
    f.kasten(-0.9, -2.6, 0.4, 0.9, -1.6, 1.3, s.akzent)
    if a >= 3:
        f.quader(0, 7.1, 0, 1.2, 1.2, 2.9, s.juwel, rz=45)
    if a >= 4:
        f.quader(0, -9.4, -0.6, 1.4, 1.4, 3.0, s.glut, rz=45)
        f.kasten(-1.1, 0, -0.6, 1.1, 0.5, 0.6, s.akzent)
        f.kasten(-1.1, 3, -0.6, 1.1, 3.5, 0.6, s.akzent)
    return f


def armbrustlinie(s, B, biege):
    """Ende des rechten Arms: der Wurfarm des Bogens, um 90 Grad gelegt."""
    x, y, _ = s.armlinie(B, biege)[-1]
    return (y * 0.98, 7.2 - x * 0.98)


def armbrustarm(s, B, a, v, biege):
    f = Form()
    f.add(s.wurfarm(B, a, v, biege), (0, 7.2, 0), (0, 0, -90), 0.98)
    return f


def bolzenform(s):
    f = Form()
    f.kasten(-0.3, 0, -0.3, 0.3, 8.0, 0.3, M["holz_bleich"])
    f.quader(0, 8.4, 0, 1.4, 1.4, 0.6, s.klinge_m, rz=45)
    f.quader(0, 8.2, 0, 0.5, 2.2, 0.7, s.glut)
    f.quader(0, 0.9, 0, 1.5, 1.6, 0.14, s.stoff)
    f.quader(0, 0.9, 0, 0.14, 1.6, 1.4, s.stoff)
    return f


def raketenform(s):
    f = Form()
    f.achtkant(1.0, 7.0, 1.8, M["stoff_rot"])
    f.kasten(-0.85, 2.0, -0.85, 0.85, 2.5, 0.85, M["gold"])
    f.kasten(-0.85, 5.2, -0.85, 0.85, 5.7, 0.85, M["gold"])
    f.dorn((0, 6.8, 0), (0, 9.4, 0), 1.9, 1.9, s.klinge_m)
    f.kasten(-0.2, -1.6, -0.2, 0.2, 1.2, 0.2, M["holz_bleich"])
    f.quader(0, 0.9, 0, 0.8, 0.8, 0.8, M["g_lava_hell"])
    return f


def schild(s, a, v, form=None, aura=True):
    f = Form()
    f.add(form if form is not None else s.schild(a, v))
    f.add(s.schildgriff())
    if aura and a >= 5:
        n0 = len(f.k)
        s.aura(f, -8, 9, 8.4, a, v)
        for k in f.k[n0:]:
            k.c = k.c + np.array([0, 0, 1.8])
    if a >= 7:
        nk = s.spitze(7, 3.0, 1, v)
        for q in (-1, 1):
            f.add(nk, (q * 4.6, 7.4, 1.4), (0, 0, -q * 34), 0.8, spiegel="x" if q < 0 else "")
        f.add(heiligenschein(s, 6.4, 8, (0, 0, 0)), (0, 0, 2.6))
    return {"": f}, {"seiten": 2 if a < 4 else 3}


def heiligenschein(s, r, n=8, rot=(64, 0, 16)):
    """Schwebender Ring mit Leuchtsteinen."""
    f = Form()
    f.ring(0, 0, 0, r, 0.4, 0.5, s.akzent, n=12)
    g = getattr(s, "hell", s.glut)
    for i in range(n):
        w = 2 * math.pi * i / n
        f.quader(r * math.cos(w), r * math.sin(w), 0, 0.9, 0.9, 0.9, g if i % 2 == 0 else s.metall_m, 0, 0, 45 + math.degrees(w))
    t = Form()
    return t.add(f, (0, 0, 0), rot)


def prunk_klinge(s, f, y, L, a, v, gross=1.0):
    """Prunkklingen: zwei Nebenklingen und ein Ring ueber der Parierstange."""
    nk = s.spitze(L * 0.42, 2.8, 1, v)
    for q in (-1, 1):
        f.add(nk, (q * 3.0 * gross, y - 0.2, 0), (0, 0, -q * 30), 0.9 * gross, spiegel="x" if q < 0 else "")
    f.add(heiligenschein(s, 4.6 * gross, 6, (70, 0, 12)), (0, y + 2.2, 0))
    f.k.extend(Form().quader(0, y - 1.0, 0, 1.5, 1.5, 3.6, getattr(s, "hell", s.glut), rz=45).k)
    return f


def prunk_kopf(s, f, y, r, a, v):
    """Prunk fuer Aexte, Haemmer und Staebe: Spitze oben, Seitenzier, Ring um den Kopf."""
    f.add(heiligenschein(s, r, 8, (66, 0, 14)), (0, y, 0))
    f.add(s.parier(8.5, 3, v), (0, y - r * 0.95, 0), (0, 0, 180), 0.8)
    return f


BAU = {"SCHWERT": ("schwert", schwert), "DOLCH": ("schwert", dolch), "AXT": ("schwert", axt), "STREITKOLBEN": ("kolben", streitkolben),
       "SPEER": ("speer", speer), "DREIZACK": ("dreizack", dreizack), "STAB": ("stab", stab), "BOGEN": ("bogen", bogen),
       "ARMBRUST": ("armbrust", armbrust), "SCHILD": ("schild", schild)}
