"""Die Klinge des Kaiserbezwingers: Beute fuer den Sieg ueber den weissen Drachenkaiser.

Eine Klinge aus weissem Drachenbein, in zwei Haelften gewachsen, dazwischen ein blassblauer Kern aus Licht.
Am Ruecken der Haelften stehen Wirbelzacken, die Parierstange ist ein Drachenkopf mit zwei Schwingen
aus Bein und blassem Gold, der Knauf eine Klaue um ein Drachenherz. Gleiche Schnittstelle wie waffen_einzeln.
"""
import math

import waffen_typen as T
from waffen_einzeln import einzel
from waffen_kern import Form, prof_klinge
from waffen_stil import *  # noqa: F401,F403

DRACHENBEIN = R("#57556a #8a889c #b7b6c6 #d8d8e3 #ecedf3 #f8f9fc #ffffff")
BLASSGOLD = R("#3e3018 #6e5a32 #a28c58 #cbb682 #e6d7aa #f6eed2 #fffdf3")

M["kb_drachenbein"] = Mat(DRACHENBEIN, 0.58, [maserung(0.05, 1.3), wolken(0.05, 2.2)], koern=0.015)
M["kb_drachenbein_rand"] = Mat(DRACHENBEIN, 0.62, [wolken(0.04, 2.0)], [randfarbe(SILBER, 0.6, 0.1)], koern=0.0)
M["kb_blassgold"] = metall(BLASSGOLD, 0.6, farbe=[randfarbe(SILBER, 0.5, 0.12)])


def _cs(w):
    return math.cos(math.radians(w)), math.sin(math.radians(w))


@einzel("kaiserbezwinger_klinge")
def _(s, a, v):
    L, b, g = 25.0, 3.0, 0.42
    bn, rd, go, si = M["kb_drachenbein"], M["kb_drachenbein_rand"], M["kb_blassgold"], M["silber"]
    ke, kh = M["g_eis"], M["g_eis_hell"]
    Ls = L * 0.78

    def breite(y):
        return b * (1 - 0.22 * y / L)

    # Klinge: zwei Haelften aus Bein mit Wirbelzacken an der Schneide, dazwischen der Kern
    k = Form()
    for q in (-1, 1):
        zacken = []
        for i, y in enumerate((2.0, 4.6, 7.2, 9.8, 12.4, 15.0, 17.6)):
            zacken += [(breite(y) + 0.55, y - 0.4), (breite(y + 1.3), y + 1.3)]
        rechts = [(g, 0), (b + 0.3, 0)] + zacken + [(breite(Ls) * 0.95, Ls), (g, Ls)]
        k.platte([(q * x, y) for x, y in rechts], 1.0, bn, rand=0.8, profil=prof_klinge(0.75, schneide=0.18), randmat=rd)
    w = breite(Ls) * 0.95
    k.platte([(-w, Ls), (w, Ls), (w * 0.8, Ls + 2.4), (0, L), (-w * 0.8, Ls + 2.4)], 1.0, bn, rand=0.8, profil=prof_klinge(0.8, grat=0.3), randmat=rd)
    k.kasten(-g - 0.04, 0.2, -0.36, g + 0.04, Ls, 0.36, ke)
    k.auflage(-0.34, Ls, 0.34, Ls + 3.4, 1.1, ke)
    # Rippen aus Gold quer ueber den Kern, wie Wirbel
    for y in (3.2, 8.4, 13.6):
        k.kasten(-0.9, y, -0.56, 0.9, y + 0.5, 0.56, go)
    # Schwebende Lichtsplitter um die Spitze
    for i, (x, y, z) in enumerate(((-4.6, 10.0, 0.5), (4.4, 14.0, -0.4), (-3.4, 18.6, -0.2), (3.0, 21.8, 0.5))):
        gr = 0.6 - 0.08 * i
        k.quader(x, y, z, gr, gr * 1.6, gr, kh if i % 2 else ke, 0, 0, 35 if x > 0 else -35)

    # Parier: Drachenkopf in der Mitte, zwei Schwingen aus Bein mit goldenen Fingern
    p = Form()
    p.kasten(-1.7, -0.9, -1.25, 1.7, 1.1, 1.25, si)
    p.kasten(-1.9, 0.9, -1.4, 1.9, 1.35, 1.4, go)
    # Kopf: Schnauze nach unten zum Griff, Hoerner nach oben an der Klinge entlang
    p.kasten(-1.0, -2.2, -1.0, 1.0, -0.8, 1.0, si)
    p.quader(0, -2.6, 0, 1.3, 0.8, 1.6, si, 0, 0, 0)
    for c in (-1, 1):
        p.quader(c * 0.62, -1.4, 1.02, 0.5, 0.3, 0.16, kh)
        p.quader(c * 0.62, -1.4, -1.02, 0.5, 0.3, 0.16, kh)
        p.dorn((c * 1.2, 1.2, 0), (c * 1.9, 4.6, 0), 0.7, 0.7, bn, n=2)
    p.stein(0, 0.1, 1.25, 0.7, ke)
    p.stein(0, 0.1, -1.25, 0.7, ke)
    for q in (-1, 1):
        # Arm der Schwinge, dann Finger, zwischen ihnen Haut aus Bein
        arm = [(q * 1.8, 0.2, 0), (q * 4.0, 1.4, 0), (q * 6.2, 3.4, 0), (q * 7.0, 5.6, 0)]
        p.zug(arm, lambda t: 1.0 - 0.45 * t, 0.9, go)
        for (fx, fy) in ((7.6, 1.0), (6.4, -0.6)):
            p.balken((q * 6.2, 3.4, 0), (q * fx, fy, 0), 0.4, 0.6, go)
        haut = [(q * 1.8, 0.4), (q * 4.0, 1.6), (q * 6.2, 3.6), (q * 7.5, 1.0), (q * 6.6, 0.1), (q * 6.3, -0.7), (q * 4.6, -0.2), (q * 3.4, -1.2), (q * 1.8, -0.6)]
        p.platte(haut, 0.5, M["perle"], rand=0.5, profil=prof_klinge(0.5, schneide=0.1), randmat=go)
        p.quader(q * 7.0, 6.1, 0, 0.6, 0.6, 0.6, kh, 0, 0, 45)

    # Knauf: Klaue aus blassem Gold um ein Drachenherz
    kn = Form()
    kn.achtkant(-0.8, 0.4, 1.9, go)
    kn.stein(0, -2.1, 0, 1.25, ke)
    for i in range(4):
        c, si_ = _cs(90 * i + 45)
        kn.balken((c * 0.6, -0.6, si_ * 0.6), (c * 1.45, -2.0, si_ * 1.45), 0.55, 0.55, go)
        kn.balken((c * 1.45, -2.0, si_ * 1.45), (c * 0.7, -3.4, si_ * 0.7), 0.45, 0.45, go)
    kn.dorn((0, -3.3, 0), (0, -4.6, 0), 0.8, 0.8, bn, n=2)

    s.griff_m, s.metall_m = M["leder_blau"], M["kb_blassgold"]
    f, o = T.schwert(s, 6, v, L, b * 2, klinge=k, parier=p, knauf=kn, aura=False)
    o["seiten"] = 3
    return f, o
