"""Drachenkaiser-Waffen: Drachenklaue, Ascalon, Drachenkanone. Gleiche Schnittstelle wie waffen_einzeln."""
import waffen_typen as T
from waffen_einzeln import einzel
from waffen_kern import Form, prof_klinge
from waffen_stil import *  # noqa: F401,F403

ROT, GOLD, JUWEL = "rotlack", "gold", "g_smaragd"


@einzel("drachenklaue")
def _(s, a, v):
    """Panzerhandschuh: Faust um den Griffpunkt, Unterarmschiene nach unten, Krallen nach vorn."""
    f = Form()
    rt, go, jw, dk = M[ROT], M[GOLD], M[JUWEL], M["schwarzeisen"]
    # Unterarm: achteckige Schiene mit Schuppenplatten
    f.achtkant(-13.5, -2.6, 2.9, rt)
    for i, y in enumerate((-12.4, -10.0, -7.6, -5.2)):
        for q in (-1, 1):
            f.quader(0, y, q * 2.7, 4.4 - 0.25 * i, 2.6, 0.7, rt, rx=q * 14)
        f.quader(0, y + 1.2, 0, 6.2, 0.5, 6.2, go)
    f.achtkant(-14.4, -13.4, 3.3, go)
    f.achtkant(-3.0, -2.2, 3.4, go)
    # Faust
    f.kasten(-2.5, -2.2, -2.4, 2.5, 3.2, 2.4, rt)
    f.kasten(-2.7, 2.2, -2.6, 2.7, 3.6, 2.6, dk)
    # Juwel auf dem Handruecken (beide Seiten, damit es in jeder Hand zu sehen ist)
    for q in (-1, 1):
        f.quader(0, 0.4, q * 2.6, 3.4, 3.4, 0.6, go, rz=45)
        f.quader(0, 0.4, q * 2.95, 2.4, 2.4, 0.5, jw, rz=45)
        f.quader(0, -8.6, q * 3.2, 1.8, 1.8, 0.5, jw, rz=45)
    # Krallen ueber den Knoecheln
    for x in (-1.8, -0.6, 0.6, 1.8):
        f.dorn((x, 3.4, 0.6), (x * 1.2, 7.4, 1.6), 0.9, 0.8, go)
    # Dornen am Handgelenk und am Ellbogen
    for q in (-1, 1):
        f.dorn((q * 2.6, -3.6, 0), (q * 5.6, -1.0, 0.4), 1.4, 1.0, go)
        f.dorn((q * 2.4, -12.6, 0), (q * 4.6, -15.6, 0), 1.2, 0.9, go)
        f.dorn((q * 2.4, -9.0, 0), (q * 4.0, -10.4, 0), 0.9, 0.7, rt)
    return {"": f}, {"tp": 0.78, "fp": 0.55, "griff": (0, 0, 0), "seiten": 3}


@einzel("ascalon")
def _(s, a, v):
    """Drachentoeterschwert: lange helle Klinge mit goldener Kehle, Parier wie zwei Fluegel."""
    L = 24
    f = Form()
    p = [(-2.0, 0), (2.0, 0), (2.2, L * 0.6), (1.6, L * 0.88), (0, L), (-1.6, L * 0.88), (-2.2, L * 0.6)]
    f.platte(p, 1.0, M["silber"], rand=1.1, profil=prof_klinge(1.0, kehle=0.7, kehle_bis=L * 0.75))
    f.auflage(-0.5, 1.2, 0.5, L * 0.7, 1.12, M["g_sonne_hell"])
    for y in (L * 0.2, L * 0.45):
        f.kasten(-1.0, y - 0.25, -0.62, 1.0, y + 0.25, 0.62, M[GOLD])
    g = Form()
    for q in (-1, 1):
        g.dorn((q * 1.2, 0.4, 0), (q * 6.6, 3.6, 0), 1.6, 0.8, M[GOLD])
        g.dorn((q * 1.6, -0.2, 0), (q * 5.0, -1.8, 0), 1.0, 0.6, M[GOLD])
    g.kasten(-1.8, -0.9, -1.0, 1.8, 1.0, 1.0, M[GOLD])
    g.quader(0, 0.1, 0, 1.4, 1.4, 2.2, M[JUWEL], rz=45)
    k = Form()
    k.quader(0, 0, 0, 1.8, 1.8, 1.8, M[GOLD], 45, 0, 45)
    k.quader(0, 0, 0, 1.0, 1.0, 2.0, M[JUWEL], rz=45)
    return T.schwert(s, 6, v, L, 4.4, klinge=f, parier=g, knauf=k, aura=False)


@einzel("drachenkanone")
def _(s, a, v):
    """Armbrust mit Drachenkopf als Muendung und Juwel im Schaft."""
    z = Form()
    rt, go, jw, dk = M[ROT], M[GOLD], M[JUWEL], M["schwarzeisen"]
    # Kopf an der Muendung (+Y), Oberseite +Z
    z.kasten(-1.7, 8.2, 0.2, 1.7, 11.8, 2.6, rt)
    z.kasten(-1.3, 11.8, 0.4, 1.3, 13.4, 2.0, rt)
    z.kasten(-1.2, 8.6, -0.6, 1.2, 12.6, 0.2, dk)
    for x in (-0.9, 0, 0.9):
        z.dorn((x, 13.2, 0.4), (x, 14.4, 0.0), 0.5, 0.4, go)
    for q in (-1, 1):
        z.quader(q * 1.35, 11.0, 2.3, 0.8, 0.5, 0.4, jw, rz=-q * 18)
        z.dorn((q * 1.2, 9.0, 2.4), (q * 2.6, 6.2, 4.6), 1.0, 0.8, go)
        z.dorn((q * 1.6, 9.6, 1.2), (q * 3.4, 8.0, 1.6), 0.7, 0.6, rt)
    z.kasten(-0.4, 8.6, 2.5, 0.4, 12.0, 2.9, go)
    # Juwel im Schaft und Goldbaender
    z.quader(0, 1.6, 1.6, 2.2, 2.2, 0.6, go, rz=45)
    z.quader(0, 1.6, 1.9, 1.5, 1.5, 0.5, jw, rz=45)
    for y in (-3.0, 5.4):
        z.kasten(-1.3, y - 0.3, -0.4, 1.3, y + 0.3, 1.8, go)
    return T.armbrust(s, 5, v, zusatz=z)
