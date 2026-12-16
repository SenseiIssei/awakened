"""Bannklinge: ein riesiges schwarzes Breitschwert, das als Schild getragen wird.

Breite, fast rechteckige Klinge aus mattem Schwarzeisen ohne Spitze, das Ende grob abgebrochen, die Schneiden
gezackt und angeschlagen, die Kanten dunkelgrau. Duenne tiefrote Risse glimmen schwach, als waere die Klinge
an jedem gebrochenen Zauber selbst ein Stueck gesprungen. Kantiger Handschutz, der Griff mit dunklem,
abgenutztem Stoff umwickelt, ein Fetzen davon haengt lose herab. Der Schildgriff sitzt hinter der Klinge,
beim Blocken steht sie flach vor dem Koerper (Haltung kommt aus waffen_ausgabe).
Gleiche Schnittstelle wie waffen_einzeln.
"""
import waffen_typen as T
from waffen_einzeln import einzel
from waffen_kern import Form, prof_klinge
from waffen_material import LEUCHT, leucht
from waffen_stil import *  # noqa: F401,F403

BANNEISEN = R("#050406 #0b0a0d #131116 #1c1a20 #27242b #34313a #45414b")
BANNKANTE = R("#0f0f12 #19191d #24242a #313137 #404047 #525259 #68686f")
BANNSTOFF = R("#060506 #0e0b0d #171215 #211a1e #2c2428 #3a3035 #4a3f44")
BANNGLUT = R("#1a0003 #3c0007 #66000e #8e0a18 #b81a26 #de3c40 #ff7a70")

# Schwaches Glimmen: eigene Leuchttextur, dunkler als Rubin, langsam pulsierend
LEUCHT["bann"] = (BANNGLUT, 0.25, 0.85, 6)
M["g_bann"] = leucht("leucht_bann", licht=9)
M["bann_eisen"] = Mat(BANNEISEN, 0.5, [wolken(0.09, 2.2), buerste(0.03, 6)], [flecken(BANNKANTE, 0.8, 2.6), randfarbe(BANNKANTE, 0.7, 0.05)], koern=0.05, kante=0.25)
M["bann_kante"] = Mat(BANNKANTE, 0.46, [wolken(0.08, 1.6), buerste(0.04, 5)], koern=0.06, kante=0.3)
M["bann_stoff"] = matt(BANNSTOFF, 0.5, muster=[wickel(1.8, 0.3, kreuz=True), wolken(0.12, 1.4)])
M["bann_fetzen"] = matt(BANNSTOFF, 0.48, muster=[wolken(0.14, 1.2)])


def _klinge_umriss():
    """Rechts von unten nach oben, abgebrochenes Ende, links von oben nach unten. Kerben in beiden Schneiden."""
    rechts = [(6.2, -8.0), (6.2, -4.4), (5.1, -3.7), (6.15, -3.0), (6.1, 2.4), (5.3, 3.1), (5.6, 3.6), (6.05, 4.0),
              (5.95, 8.0), (5.0, 8.5), (5.9, 9.1), (5.8, 10.4)]
    bruch = [(4.7, 12.0), (3.6, 10.9), (2.2, 13.0), (0.9, 11.5), (-0.4, 12.4), (-1.9, 10.6), (-3.1, 11.7), (-4.6, 10.0)]
    links = [(-5.85, 10.7), (-5.95, 6.2), (-5.0, 5.6), (-6.05, 4.9), (-6.15, -0.6), (-5.4, -1.3), (-6.2, -2.0), (-6.2, -8.0)]
    return rechts + bruch + links


def _riss(f, punkte, z0, z1, mat, b=0.32):
    """Glimmender Riss: kurze Balken, die nur vorn und hinten aus der Klinge treten."""
    for p0, p1 in zip(punkte[:-1], punkte[1:]):
        f.balken((p0[0], p0[1], (z0 + z1) / 2), (p1[0], p1[1], (z0 + z1) / 2), b, z1 - z0, mat, nur={"north", "south"}, ueber=0.08)


@einzel("bannklinge")
def _(s, a, v):
    f = Form()
    ei, ka, st, fe, gl = M["bann_eisen"], M["bann_kante"], M["bann_stoff"], M["bann_fetzen"], M["g_bann"]
    z = 1.5
    d = 1.5
    # Klinge
    f.platte(_klinge_umriss(), d, ei, rand=1.0, schneide=0.62, z=z, profil=prof_klinge(1.0, 0.16, 0.18), randmat=ka, max_kern=14)
    # Hohlkehle in der Mitte, dunkler, endet vor dem Bruch
    f.kasten(-0.6, -7.2, z - d / 2 - 0.06, 0.6, 5.6, z + d / 2 + 0.06, Mat(BANNEISEN, 0.36, [buerste(0.04, 5)], koern=0.04))
    # Risse: vom Bruch nach unten, von den Kerben nach innen
    zr0, zr1 = z - d / 2 - 0.05, z + d / 2 + 0.05
    for pts in (
        [(2.2, 12.6), (2.6, 10.4), (1.6, 8.6), (2.4, 6.4), (1.4, 4.0)],
        [(-1.9, 10.4), (-2.8, 8.8), (-2.2, 6.8), (-3.4, 4.6)],
        [(5.2, 3.3), (3.8, 2.6), (3.2, 0.8), (1.6, -0.6)],
        [(-5.2, -1.3), (-3.8, -2.2), (-3.4, -4.0), (-2.0, -5.2)],
        [(5.2, -3.7), (4.0, -4.6), (4.4, -6.2)],
    ):
        _riss(f, pts, zr0, zr1, gl)
    # Splitter am Bruch: lose Kanten, leicht verdreht
    f.quader(3.0, 11.7, z, 1.2, 1.4, d * 0.9, ka, rz=24)
    f.quader(-2.6, 11.3, z, 1.0, 1.2, d * 0.9, ka, rz=-30)
    # Handschutz: kantiger Balken mit abgeschraegten Enden und Mittelstueck
    f.kasten(-6.6, -9.8, z - 1.5, 6.6, -8.0, z + 1.5, ka)
    for q in (-1, 1):
        f.quader(q * 7.4, -9.4, z, 2.0, 2.4, 2.6, ka, rz=q * 28)
        f.quader(q * 8.4, -10.3, z, 1.2, 1.6, 2.0, ei, rz=q * 40)
    f.kasten(-2.4, -10.4, z - 1.9, 2.4, -7.6, z + 1.9, ei)
    f.quader(0, -9.0, z + 1.95, 1.4, 1.4, 0.3, gl, rz=45)
    f.quader(0, -9.0, z - 1.95, 1.4, 1.4, 0.3, gl, rz=45)
    # Griff mit Stoffwicklung, Knauf kantig
    f.kasten(-1.15, -14.4, z - 1.15, 1.15, -10.4, z + 1.15, st)
    for y in (-13.4, -11.6):
        f.kasten(-1.3, y - 0.25, z - 1.3, 1.3, y + 0.25, z + 1.3, M["bann_fetzen"])
    f.kasten(-1.8, -15.9, z - 1.8, 1.8, -14.4, z + 1.8, ka)
    f.quader(0, -15.15, z, 1.9, 1.0, 1.9, ei, ry=45)
    # loser Stofffetzen am Handschutz
    f.balken((-1.4, -10.8, z + 1.25), (-3.6, -14.6, z + 1.6), 1.2, 0.18, fe)
    f.balken((-3.6, -14.6, z + 1.6), (-3.0, -15.8, z + 1.7), 0.9, 0.16, fe)

    s.griff_m, s.metall_m = M["bann_stoff"], M["bann_kante"]
    return T.schild(s, 6, v, form=f, aura=False)
