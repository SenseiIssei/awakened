"""Die Goetterwaffen aus der Goetterhalle: Thronglut, Grundlos, Blutmondsichel, Spiegelzepter, Kaiserspeer.

Seltenheit GOETTLICH, ueber allem anderen. Jede Waffe traegt das Zeichen der Halle: einen schwebenden
Goldring mit Steinen aus Goetterlicht. Gleiche Schnittstelle wie waffen_einzeln.
"""
import math

import waffen_typen as T
from waffen_einzeln import einzel
from waffen_kern import Form, prof_flach, prof_klinge
from waffen_stil import *  # noqa: F401,F403
from waffen_stil import stationen, geschwungen, kreis

# ---------------------------------------------------------------- eigene Werkstoffe

ASCHE = R("#0c0909 #1b1615 #2c2523 #413835 #5a4f4b #7d706b #a89a93")
NICHTS = R("#000000 #020106 #05030c #0a0617 #110a25 #1c1138 #2c1b52")
BLUTSTAHL = R("#100103 #250409 #430811 #6a0f1b #951a27 #c4413c #ec8770")
ELFENBEIN = R("#5e5040 #8f7f66 #bcae92 #dcd1b8 #f0e8d4 #fbf7ec #ffffff")

M["gt_asche"] = Mat(ASCHE, 0.42, [wolken(0.14, 1.6), poren(0.18, 1.2, 0.26)], [funkeln("#ff9a3a", 0.03)], koern=0.06)
M["gt_nichts"] = Mat(NICHTS, 0.4, [wolken(0.07, 3.0)], [funkeln("#efe2ff", 0.035), funkeln("#9f7be0", 0.03, 7)], kante=0.08, ao=0.15, koern=0.0)
M["gt_blutstahl"] = metall(BLUTSTAHL, 0.5, farbe=[randfarbe(SILBER, 0.55, 0.12)])
M["gt_blutstahl_matt"] = metall(BLUTSTAHL, 0.44)
M["gt_kaisergold"] = metall(GOLD, 0.58, farbe=[randfarbe(SILBER, 0.5, 0.16)])
M["gt_elfenbein"] = Mat(ELFENBEIN, 0.56, [maserung(0.06, 1.4), wolken(0.06, 2.0)], koern=0.02)
M["gt_spiegel"] = M["spiegelglas"].mit(basis=0.3, farbe=[randfarbe(SILBER, 0.5, 0.05)])


def _cs(w):
    return math.cos(math.radians(w)), math.sin(math.radians(w))


def goetterring(r, n=10, steine=4, rot=(70, 0, 12), stein=None, b=0.36, t=0.42):
    """Zeichen der Goetterhalle: schmaler Goldring, darauf Steine aus Goetterlicht."""
    f = Form()
    f.ring(0, 0, 0, r, b, t, M["gold"], n=n)
    g = stein or M["g_goetter_hell"]
    for i in range(steine):
        c, s = _cs(360 / steine * i + 90)
        f.quader(r * c, r * s, 0, 0.82, 0.82, 0.82, g, 0, 0, 45 + 360 / steine * i)
    return Form().add(f, (0, 0, 0), rot)


def funken(f, pts, mats, gross=0.55):
    """Schwebende Funken: kleine gedrehte Wuerfel."""
    for i, (x, y, z) in enumerate(pts):
        g = gross * (1.0 - 0.18 * (i % 3))
        f.quader(x, y, z, g, g, g, mats[i % len(mats)], 35 + 10 * i, 20 * i, 45)
    return f


# ================================================================ Thronglut (Schwert)

@einzel("thronglut")
def _(s, a, v):
    """Aschethron: zweigeteilte Flammenklinge aus Obsidian mit gluehendem Kern, Parier als Thron mit zwei Feuerschalen."""
    L, b, g = 26.0, 3.2, 0.4
    ob, go = M["obsidian"], M["gold"]
    klinge_m = M["obsidian"].mit(farbe=[randfarbe(LAVA, 0.4, -0.1)])
    kern_m = M["obsidian"].mit(farbe=[flecken(ASCHE, 0.62, 1.8)])
    Ls = L * 0.74

    def welle(y, auf=0.0):
        return b * (1 - 0.26 * y / L) + auf

    k = Form()
    zacken = [(welle(y, 0.75 if i % 2 == 0 else -0.45), y) for i, y in enumerate((1.6, 3.9, 6.2, 8.5, 10.8, 13.1, 15.4, 17.7))]
    for q in (-1, 1):
        rechts = [(g, 0), (b + 0.4, 0)] + zacken + [(welle(Ls) * 0.96, Ls), (g, Ls)]
        p = [(q * x, y) for x, y in rechts]
        k.platte(p, 1.0, kern_m, rand=0.85, profil=prof_klinge(0.8, schneide=0.16), randmat=klinge_m)
    w = welle(Ls) * 0.96
    k.platte([(-w, Ls), (w, Ls), (w * 0.86, Ls + 2.0), (0, L), (-w * 0.86, Ls + 2.0)], 1.0, kern_m, rand=0.85, profil=prof_klinge(0.8, grat=0.3), randmat=klinge_m)
    # gluehender Kern zwischen den Haelften, oben als Glutstreif auf der Spitze
    k.kasten(-g - 0.04, 0.2, -0.38, g + 0.04, Ls, 0.38, M["g_lava"])
    k.auflage(-0.36, Ls, 0.36, Ls + 3.6, 1.1, M["g_lava"])
    # Hitzerisse nur am Fuss der Klinge
    k.auflage(-b - 0.3, 0.3, -g - 0.1, 4.6, 1.07, M["r_lava"])
    k.auflage(g + 0.1, 0.3, b + 0.3, 3.6, 1.07, M["r_lava"])
    funken(k, [(-4.8, 9.0, 0.6), (4.6, 12.4, -0.5), (-4.0, 15.8, -0.3), (3.8, 18.8, 0.7), (-2.8, 21.6, 0.2), (2.6, 24.2, -0.4)],
           [M["g_glut_hell"], M["g_lava"], M["g_lava_hell"]])
    k.add(goetterring(5.2, n=10, steine=4, rot=(0, 0, 45)), (0, 8.6, -0.9))

    # Thron als Parierstange: Sitz mit Krone, Lehnen als Parier, an den Enden Feuerschalen
    p = Form()
    p.kasten(-3.0, -1.2, -1.3, 3.0, 0.9, 1.3, ob)
    p.kasten(-3.2, 0.7, -1.45, 3.2, 1.2, 1.45, go)
    for q in (-1, 1):
        x = q * 5.6
        p.balken((q * 2.8, 0.2, 0), (x, 0.9, 0), 1.4, 1.6, ob)
        p.balken((q * 2.8, 0.95, 0), (x, 1.65, 0), 0.4, 1.8, go)
        p.achtkant(-1.4, 2.0, 1.6, ob, x=x)
        p.achtkant(-1.9, -1.2, 2.1, go, x=x)
        p.achtkant(1.8, 2.6, 2.6, go, x=x)
        for c in (-1, 1):
            p.quader(x + c * 1.25, 3.0, 0, 0.5, 1.1, 0.9, go, rz=-c * 22)
        p.flamme(x, 2.5, 0, 2.0, 4.0, M["f_lava"])
        p.quader(x, 3.1, 0, 0.9, 0.9, 0.9, M["g_lava_hell"], 0, 0, 45)
        p.dorn((x, -1.8, 0), (x - q * 0.6, -3.6, 0), 1.1, 0.9, go, n=2)
    # Krone vorn und hinten auf dem Sitz
    for z in (1.42, -1.42):
        p.kasten(-1.6, -0.9, z - 0.2, 1.6, -0.1, z + 0.2, go)
        for x, h in ((-1.2, 1.1), (0, 1.6), (1.2, 1.1)):
            p.quader(x, -0.1 + h * 0.35, z, 0.55, h, 0.4, go, rz=45 if x == 0 else 0)
        p.quader(0, -0.5, z + (0.15 if z > 0 else -0.15), 0.8, 0.8, 0.4, M["g_lava_hell"], rz=45)

    kn = Form()
    kn.achtkant(-1.0, 0.4, 2.1, go)
    kn.stein(0, -2.0, 0, 1.2, M["g_lava"])
    for i in range(4):
        c, si = _cs(90 * i + 45)
        kn.balken((c * 0.7, -0.7, si * 0.7), (c * 1.25, -2.9, si * 1.25), 0.45, 0.45, go)
    kn.dorn((0, -3.1, 0), (0, -4.6, 0), 0.9, 0.9, go, n=2)

    s.griff_m, s.metall_m = M["leder_dunkel"], M["gold"]
    f, o = T.schwert(s, 6, v, L, b * 2, klinge=k, parier=p, knauf=kn, aura=False)
    o["seiten"] = 3
    return f, o


# ================================================================ Grundlos (Dolch)

@einzel("grundlos")
def _(s, a, v):
    """Dolch ohne Schatten: schwarze Klinge wie ein Loch im Raum, nur der Rand leuchtet. Der Knauf ist ein Schwarzes Loch."""
    L = 16.0
    ni, gl, glh = M["gt_nichts"], M["g_leere"], M["g_leere_hell"]
    k = Form()
    p = geschwungen(lambda y: 0.75 * math.sin(math.pi * y / L * 0.95), lambda t: 2.0 * (1 - t) ** 0.55 + 0.05, 0, L, n=7)
    k.platte(p, 0.8, ni, rand=0.5, profil=prof_klinge(0.45, schneide=0.5, grat=0.2), randmat=gl)
    k.kasten(-1.1, -0.5, -0.5, 1.1, 0.5, 0.5, ni)
    # die Spitze loest sich in Splitter auf
    k.quader(0.15, L + 1.3, 0, 0.8, 1.3, 0.6, ni, rz=38)
    k.quader(-0.2, L + 2.9, 0, 0.55, 0.9, 0.5, glh, rz=-30)
    k.quader(0.3, L + 4.1, 0, 0.35, 0.35, 0.35, gl, 30, 0, 45)
    funken(k, [(-2.8, 5.0, 0.4), (2.6, 8.4, -0.3), (-1.9, 12.6, 0.2)], [glh, M["g_goetter_hell"], gl], 0.45)
    k.add(goetterring(3.0, n=10, steine=4, rot=(0, 0, 45), b=0.3, t=0.34), (0.3, 3.6, -0.7))

    # Parier: kein Steg, nur schwebende Sichelsplitter, nach hinten gekehrt
    pa = Form()
    pa.stein(0, 0.1, 0, 1.15, glh)
    for q in (-1, 1):
        pa.zug([(q * 1.9, 0.7, 0), (q * 3.6, 0.5, 0), (q * 5.0, -0.6, 0), (q * 5.8, -2.6, 0)], lambda t: 1.3 - 0.75 * t, 0.85, ni)
        pa.balken((q * 2.0, 0.95, 0), (q * 4.4, 0.6, 0), 0.32, 0.9, glh)
        pa.quader(q * 6.0, -3.4, 0, 0.75, 0.75, 0.75, glh, 30, 0, 45)

    # Knauf: Schwarzes Loch mit Ring aus Licht
    kn = Form()
    kn.kasten(-0.75, -0.35, -0.75, 0.75, 0.45, 0.75, M["silber"])
    kn.kugel(0, -2.1, 0, 1.35, ni)
    kn.add(Form().ring(0, 0, 0, 2.35, 0.42, 0.3, glh, n=10), (0, -2.1, 0), (72, 0, 18))

    s.griff_m, s.metall_m = M["leder_dunkel"], M["silber"]
    f, o = T.dolch(s, 6, v, L, 4.0, klinge=k, parier=pa, knauf=kn, aura=False)
    o["seiten"] = 3
    return f, o


# ================================================================ Blutmondsichel (Axt)

@einzel("blutmondsichel")
def _(s, a, v):
    """Mondaxt: das Blatt ist eine Sichel, deren Hoerner den Schaft fassen. In ihrer Hoehlung haengt der Blutmond."""
    bs, bm, sw, go = M["gt_blutstahl"], M["gt_blutstahl_matt"], M["schwarzeisen"], M["gold"]
    f = Form()
    kopf = 10.0
    c, R, W, w0 = -1.0, 8.4, 3.1, 80.0
    n = 9
    aussen = [(c + R * _cs(-w0 + 2 * w0 * i / n)[0], kopf + R * _cs(-w0 + 2 * w0 * i / n)[1]) for i in range(n + 1)]
    innen = []
    for i in range(n - 1, 0, -1):
        w = -w0 + 2 * w0 * i / n
        r = R - W * math.cos(math.radians(w) / math.radians(w0) * math.pi / 2) ** 0.75
        innen.append((c + r * _cs(w)[0], kopf + r * _cs(w)[1]))
    f.platte(aussen + innen, 1.1, bs, rand=1.1, profil=prof_klinge(1.1, schneide=0.12), kern=bm)
    # Blutrinne in der Sichel
    rinne = [(c + (R - 1.35) * _cs(w)[0], kopf + (R - 1.35) * _cs(w)[1], 0) for w in (-50, -30, -10, 10, 30, 50)]
    f.zug(rinne, 0.42, 1.24, M["g_rubin"], ueber=0.12)
    # Blutmond in der Hoehlung, gefasst von einem dunklen Reif
    mx = 2.55
    f.kugel(mx, kopf, 0, 1.45, M["g_rubin"])
    f.ring(mx, kopf, 0, 1.78, 0.3, 0.7, sw, n=10)
    # Tropfen an der Schneide
    for w, l in ((-38, 1.0), (-22, 1.5), (-8, 0.8)):
        x, y = c + (R + 0.1) * _cs(w)[0], kopf + (R + 0.1) * _cs(w)[1]
        f.quader(x, y - l * 0.4, 0, 0.42, l, 0.42, M["rubin"])
    # Schaft
    s.schaft_m, s.griff_m, s.metall_m = sw, M["leder_dunkel"], go
    f.add(s.schaft(-9, 18.6, a, v, 1.3, (-4, 2.5)))
    f.add(s.schuh(a, v), (0, -9, 0), skala=0.9)
    for y in (kopf - 8.2, kopf + 8.2):
        f.achtkant(y - 0.6, y + 0.6, 2.0, go)
        f.quader(0, y, 0, 1.0, 1.0, 2.3, M["g_rubin"], rz=45)
    # Ruecken: gekruemmter Dorn wie die Spitze einer zweiten, kleinen Sichel
    f.kasten(-1.4, kopf - 1.0, -0.8, -0.5, kopf + 1.0, 0.8, go)
    f.dorn((-1.2, kopf, 0), (-4.6, kopf - 0.9, 0), 1.6, 0.9, bs)
    f.quader(-1.0, kopf, 0, 0.9, 0.9, 1.9, M["g_rubin_hell"], rz=45)
    # Spitze oben
    f.dorn((0, 18.2, 0), (0, 23.6, 0), 1.9, 1.3, bs)
    f.add(goetterring(2.5, n=8, steine=4, rot=(0, 0, 45)), (0, 20.6, -0.7))
    return {"": f}, {"tp": 0.8, "fp": 0.56, "griff": (0, -1, 0), "seiten": 3}


# ================================================================ Spiegelzepter (Stab)

@einzel("spiegelzepter")
def _(s, a, v):
    """Handspiegel als Zepterkopf. Im Glas steht eine leuchtende Gestalt, darueber ein Faecher aus fuenf Splittern."""
    si, go, sp = M["silber"], M["gold"], M["gt_spiegel"]
    glh, gl = M["g_spiegel_hell"], M["g_spiegel"]
    k = Form()
    cy, rx, ry = 6.0, 2.9, 3.9
    # Hals mit Fassung
    k.achtkant(-1.4, 0.4, 1.5, si)
    k.achtkant(0.2, 0.8, 2.1, go)
    k.zug([(-2.4, cy - ry + 0.2, 0), (-1.2, 1.0, 0), (0, 0.6, 0), (1.2, 1.0, 0), (2.4, cy - ry + 0.2, 0)], 0.7, 0.9, go)
    # Spiegelglas mit Silberrand
    k.platte(kreis(0, cy, ry, 10, rx=rx / ry), 0.7, sp, rand=0.6, profil=prof_flach(0.6, 0.15), randmat=si)
    # Goldener Rahmen
    pts = [(rx * 1.12 * _cs(w)[0], cy + ry * 1.1 * _cs(w)[1], 0) for w in range(-90, 271, 30)]
    k.zug(pts, 0.6, 1.1, go, ueber=0.18)
    # die Gestalt im Glas
    for z in (0.36, -0.36):
        k.quader(0, cy + 1.6, z, 0.9, 0.9, 0.06, glh, nur={"north", "south"})
        k.quader(0, cy - 0.15, z, 1.3, 2.3, 0.06, glh, nur={"north", "south"})
        for q in (-1, 1):
            k.quader(q * 0.95, cy + 0.0, z, 0.36, 1.9, 0.06, glh, rz=q * 14, nur={"north", "south"})
            k.quader(q * 0.36, cy - 2.05, z, 0.42, 1.6, 0.06, glh, rz=-q * 6, nur={"north", "south"})
    # Faecher aus fuenf Splittern ueber dem Spiegel
    for i, w in enumerate((-56, -28, 0, 28, 56)):
        c, sn = _cs(90 + w)
        r0, r1 = ry * 1.12, ry * 1.12 + (3.6 if w == 0 else 2.6 - 0.25 * abs(w) / 28)
        p0 = (c * r0 * 0.8, cy + sn * r0, 0)
        p1 = (c * r1 * 0.85, cy + sn * r1, 0)
        k.kristall(p0, p1, 0.5 if w else 0.62, glh if w == 0 else M["spiegelglas"])
    # Voluten seitlich am Rahmen
    for q in (-1, 1):
        k.zug([(q * rx * 1.1, cy - 0.6, 0), (q * (rx + 1.4), cy - 1.2, 0), (q * (rx + 1.8), cy + 0.2, 0), (q * (rx + 1.1), cy + 0.8, 0)],
              lambda t: 0.6 - 0.2 * t, 0.7, go)
        k.quader(q * (rx + 1.15), cy + 0.85, 0, 0.6, 0.6, 0.6, gl, 0, 0, 45)
    k.quader(0, cy + ry * 1.12, 0, 0.9, 0.9, 1.3, M["g_goetter_hell"], rz=45)
    k.add(goetterring(2.7, n=10, steine=4, rot=(84, 0, 0), b=0.34, t=0.4), (0, 0.1, 0))

    s.schaft_m, s.griff_m, s.metall_m, s.akzent, s.juwel = si, M["leder_blau"], go, go, glh
    formen, o = T.stab(s, 6, v, kopf=k, aura=False, kopfskala=1.2)
    for z, f in formen.items():
        # Spiegelglasringe im Schaft (das Inventarbild hat einen kurzen Schaft)
        for y in ((6.5,) if z == "bild" else (-6.0, 6.5)):
            f.achtkant(y - 0.7, y + 0.7, 1.75, M["spiegelglas"])
            f.kasten(-1.0, y - 0.95, -1.0, 1.0, y - 0.7, 1.0, go)
            f.kasten(-1.0, y + 0.7, -1.0, 1.0, y + 0.95, 1.0, go)
    return formen, o


# ================================================================ Kaiserspeer (Speer am Dreizack)

@einzel("kaiserspeer")
def _(s, a, v):
    """Goldener Kaiserspeer: breites Blatt mit goldenem Blitz, Adlerschwingen, Kronenfassung und Strahlenkranz."""
    go, kg, gh = M["gold"], M["gt_kaisergold"], M["g_sonne_hell"]
    k = Form()
    # Kronenfassung
    k.achtkant(-1.0, 1.0, 1.9, go)
    k.achtkant(0.9, 2.2, 2.7, go)
    for i in range(4):
        c, sn = _cs(90 * i + 45)
        k.dorn((c * 1.1, 2.0, sn * 1.1), (c * 1.4, 3.4, sn * 1.4), 0.6, 0.55, go, n=2)
    for z in (1.36, -1.36):
        k.quader(0, 1.55, z, 1.0, 1.0, 0.4, M["lapis"], rz=45)
    # Adlerschwingen: drei Federn je Seite, nach oben geschwungen
    for q in (-1, 1):
        for j, (ex, ey, bb) in enumerate(((5.0, 6.6, 1.5), (5.4, 4.4, 1.3), (4.6, 2.6, 1.1))):
            k.dorn((q * 1.2, 2.2 + 0.25 * j, -0.2 * j), (q * ex, ey, -0.2 * j), bb, 0.7, kg if j != 1 else go, n=2)
        k.quader(q * 1.5, 2.6, 0, 0.8, 0.8, 0.8, gh, 0, 0, 45)
    # Blatt
    y0 = 2.6
    p = stationen((y0, -1.2, 1.2), (y0 + 2.4, -2.7, 2.7), (y0 + 6.0, -2.5, 2.5), (y0 + 10.6, -1.1, 1.1), (y0 + 14.6, 0, 0))
    k.platte(p, 1.0, kg, rand=1.0, profil=prof_klinge(0.9, grat=0.25))
    # goldener Blitz im Blatt
    blitz = [(0.0, y0 + 0.8, 0), (0.9, y0 + 3.4, 0), (-0.7, y0 + 5.4, 0), (0.7, y0 + 7.8, 0), (-0.3, y0 + 10.2, 0), (0.0, y0 + 12.0, 0)]
    k.zug(blitz, lambda t: 0.62 - 0.25 * t, 1.16, gh, ueber=0.1)
    # Strahlenkranz hinter dem Blatt
    kranz = Form()
    kranz.ring(0, 0, 0, 4.4, 0.42, 0.42, go, n=12)
    for i in range(8):
        c, sn = _cs(22.5 + 45 * i)
        kranz.balken((c * 4.7, sn * 4.7, 0), (c * 6.0, sn * 6.0, 0), 0.5, 0.36, go if i % 2 else M["g_goetter_hell"])
    k.add(kranz, (0, y0 + 6.4, -0.8))
    # Kaiserbanner unter der Fassung
    k.kasten(-2.0, -1.2, -0.5, 2.0, -0.7, 0.5, go)
    k.quader(1.3, -3.6, 0.0, 2.0, 4.6, 0.14, M["stoff_rot"], rz=4)
    k.quader(1.3, -1.6, 0.0, 2.1, 0.5, 0.2, go, rz=4)
    k.quader(1.44, -5.8, 0.0, 2.0, 0.4, 0.18, go, rz=4)
    k.quader(1.3, -3.6, 0.12, 0.9, 0.9, 0.1, gh, rz=45)
    k.quader(-1.6, -2.2, 0, 0.5, 2.4, 0.5, go)
    k.quader(-1.6, -3.7, 0, 0.9, 0.9, 0.9, gh, 0, 0, 45)

    s.schaft_m, s.griff_m, s.metall_m, s.akzent = M["gt_elfenbein"], M["leder_rot"], go, go
    formen, o = T.dreizack(s, 6, v, kopf=k, aura=False)
    for z, f in formen.items():
        for y in ((6.0, 9.5) if z == "bild" else (-12.0, -7.0, 6.0, 9.5)):
            f.kasten(-0.8, y - 0.3, -0.8, 0.8, y + 0.3, 0.8, go)
        f.quader(0, 7.75, 0, 1.1, 1.1, 1.9, M["lapis"], rz=45)
    return formen, o
