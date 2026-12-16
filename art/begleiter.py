# -*- coding: utf-8 -*-
"""Begleiterinnen: vier Spieler-Skins (64x64, schmale Arme) und ihr Zubehoer als Item-Modelle.

  kohaku  Fuchsgeist, weisses Haar, goldene Augen, weiss-rote Tracht mit goldenen Schnueren
  akane   Schwertkaempferin, schwarzer hoher Pferdeschwanz, rote Augen, dunkelblau mit Karmin, Schulterplatte links
  luna    Sternenmagierin, silberblaues Haar, violette Augen, dunkelblaues Sternenkleid mit Umhang
  hana    Heilerin, rosa Haar mit Seitenzopf, gruene Augen, weiss-goldenes Gewand mit hellgruenen Akzenten

Skins: textures/entity/begleiter/<id>.png (der Server verweist per Skin-Patch darauf).
Zubehoer: models/fx/begleiter/<name>.json, items/fx/begleiter/<name>.json, Texturen unter textures/item/fx/begleiter/.

Vertrag fuer das Zubehoer:
  - Kopf (fuchsohren, hexenhut, heiligenschein): sitzt als Helm-Gegenstand, Anzeige head wie bei den Helmen
    (Groesse 1.6, eine Modelleinheit ist ein Bildpunkt am Kopf, Kopf von 4 bis 12, vorn ist -z).
  - Hand (katana, sternenstab, bluetenstab): Anzeigen wie item/handheld, Griff dort, wo das Schwertbild ihn hat.
  - fuchsschweif: frei schwebend wie die Fluegel, Anzeige fixed ohne eigene Verschiebung, Ansatz genau bei (8, 8, 8),
    der Schweif zeigt nach hinten (+z) und unten, die Spitze biegt wieder hoch.

Aufruf: python -I art/begleiter.py           Skins und Zubehoer schreiben, pruefen
        python -I art/begleiter.py --bilder  dazu die Vorschau nach art/vorschau/
"""
import json
import math
import os
import site
import sys

HIER = os.path.dirname(os.path.abspath(__file__))
if HIER not in sys.path:
    sys.path.insert(0, HIER)
try:
    import numpy as np
except ImportError:
    # Mit python -I fehlt der Benutzerordner, dort liegen numpy und PIL
    sys.path.append(site.getusersitepackages())
    import numpy as np
from PIL import Image

import ruestung_basis as rb  # noqa: E402
from ruestung_basis import M, mat  # noqa: E402
from ruestung_mal import Flaeche  # noqa: E402
from ruestung_modell import Modell, gui_anzeige, SEITE  # noqa: E402

NS = "awakened"
WURZEL = os.path.join(HIER, "pack", "assets", NS)
IDS = ("kohaku", "akane", "luna", "hana")
ZUBEHOER = ("fuchsohren", "fuchsschweif", "katana", "hexenhut", "sternenstab", "heiligenschein", "bluetenstab")


def C(h, a=1.0):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)] + [a])


# ================================================================ Skin-Netz

# Teil: Grundebene (u, v), zweite Ebene (u, v), Breite, Hoehe, Tiefe
NETZ = {
    "kopf": ((0, 0), (32, 0), 8, 8, 8),
    "rumpf": ((16, 16), (16, 32), 8, 12, 4),
    "rarm": ((40, 16), (40, 32), 3, 12, 4),
    "larm": ((32, 48), (48, 48), 3, 12, 4),
    "rbein": ((0, 16), (0, 32), 4, 12, 4),
    "lbein": ((16, 48), (0, 48), 4, 12, 4),
}


class Skin:
    def __init__(self):
        self.a = np.zeros((64, 64, 4))

    def _uv(self, teil, ebene):
        b, o, w, h, d = NETZ[teil]
        return (o if ebene else b), w, h, d

    def f(self, teil, seite, ebene=0):
        """Ansicht auf eine Flaeche (zum Bemalen): oben, unten, rechts, vorn, links, hinten."""
        (u, v), w, h, d = self._uv(teil, ebene)
        x, y, ww, hh = {"oben": (u + d, v, w, d), "unten": (u + d + w, v, w, d), "rechts": (u, v + d, d, h),
                        "vorn": (u + d, v + d, w, h), "links": (u + d + w, v + d, d, h), "hinten": (u + 2 * d + w, v + d, w, h)}[seite]
        return self.a[y:y + hh, x:x + ww]

    def s(self, teil, ebene=0):
        """Umlaufender Streifen: rechts, vorn, links, hinten."""
        (u, v), w, h, d = self._uv(teil, ebene)
        return self.a[v + d:v + d + h, u:u + 2 * (w + d)]

    def alles(self, teil, farbe, ebene=0):
        for n in ("oben", "unten"):
            self.f(teil, n, ebene)[:] = farbe
        self.s(teil, ebene)[:] = farbe

    def u8(self):
        out = np.clip(np.rint(self.a * 255), 0, 255).astype(np.uint8)
        out[out[..., 3] < 128] = 0
        out[..., 3] = np.where(out[..., 3] >= 128, 255, 0)
        return out


def karte(ansicht, zeilen, pal):
    """Pixelbild aus Zeichen: '.' laesst frei, '_' loescht (durchsichtig)."""
    for y, z in enumerate(zeilen):
        for x, c in enumerate(z):
            if c == ".":
                continue
            if c == "_":
                ansicht[y, x] = 0
            else:
                ansicht[y, x] = pal[c]


def dunkler(ansicht, maske, f):
    ansicht[..., :3] = np.where(maske[..., None], ansicht[..., :3] * f, ansicht[..., :3])


def verlauf(ansicht, oben=1.05, unten=0.9):
    """Senkrechter Verlauf ueber eine Flaeche, nur auf Bemaltem."""
    h = ansicht.shape[0]
    f = np.linspace(oben, unten, h)[:, None, None]
    m = ansicht[..., 3:4] > 0
    ansicht[..., :3] = np.where(m, np.clip(ansicht[..., :3] * f, 0, 1), ansicht[..., :3])


def haarstreifen(ansicht, P, versatz=0, glanz=None, laengen=None):
    """Haar auf einem Streifen: Grundton, Straehnen jede dritte Spalte, Glanzring, dunkle Spitzen.
    laengen: je Spalte die Laenge (Rest bleibt frei)."""
    h, w = ansicht.shape[:2]
    for x in range(w):
        n = h if laengen is None else laengen[x % len(laengen)]
        for y in range(n):
            c = P["H"]
            if (x + versatz) % 3 == 0 and y >= 1:
                c = P["h"]
            if glanz is not None and y == glanz and (x + versatz) % 3 != 0:
                c = P["L"]
            if y == n - 1 and n >= 3:
                c = P["h"] if c is P["H"] else P["D"]
            ansicht[y, x] = c


def gesicht(sk, P, augen_zeile=3):
    """Gesicht im Anime-Stil auf der Vorderseite des Kopfes: grosse Augen mit Glanzpunkt, kleiner Mund."""
    v = sk.f("kopf", "vorn")
    v[:] = P["S"]
    v[0:2] = P["H"]
    v[2, 0] = v[2, 7] = P["h"]
    y = augen_zeile
    for x0 in (1, 5):
        v[y, x0:x0 + 2] = P["K"]
        v[y + 1, x0] = P["G"]
        v[y + 1, x0 + 1] = P["e"]
        v[y + 2, x0] = P["E"]
        v[y + 2, x0 + 1] = P["l"]
    v[y, 0] = v[y, 7] = P["s"]
    v[y + 3, 1] = v[y + 3, 6] = P["B"]
    v[y + 3, 4] = P["m"]
    v[7, 0] = v[7, 7] = P["s"]


def kopf_grund(sk, P, glanz=2):
    """Haar auf Kopfseiten, Hinterkopf und Scheitel, Haut am Kinn."""
    haarstreifen(sk.s("kopf"), P, glanz=glanz)
    o = sk.f("kopf", "oben")
    o[:] = P["H"]
    for x in range(8):
        if x % 3 == 1:
            o[:, x] = P["h"]
    o[3:5, 3:5] = P["L"]
    u = sk.f("kopf", "unten")
    u[:] = P["s"]
    u[6:] = P["D"]


def haut(sk, P):
    for t in ("rarm", "larm", "rbein", "lbein", "rumpf"):
        sk.alles(t, P["S"])


def zwei_arme(fn):
    """Malt rechts und links gleich (der linke Streifen ist dabei gespiegelt: innen und aussen vertauscht)."""
    def f(sk, *a, **k):
        fn(sk, "rarm", *a, **k)
        fn(sk, "larm", *a, **k)
    return f


def zwei_beine(fn):
    def f(sk, *a, **k):
        fn(sk, "rbein", *a, **k)
        fn(sk, "lbein", *a, **k)
    return f


# ---------------------------------------------------------------- gemeinsame Kleidungsteile

def rumpf_verlauf(sk):
    for e in (0, 1):
        for n in ("rechts", "vorn", "links", "hinten"):
            verlauf(sk.f("rumpf", n, e), 1.04, 0.9)
        for t in ("rarm", "larm", "rbein", "lbein"):
            for n in ("rechts", "vorn", "links", "hinten"):
                verlauf(sk.f(t, n, e), 1.04, 0.9)


def falten(ansicht, farbe, spalten, y0, y1):
    for x in spalten:
        ansicht[y0:y1, x] = farbe


# ================================================================ Kohaku

KOHAKU = dict(
    S=C("#f8ddcc"), s=C("#eac0ab"), B=C("#f6b8b0"), m=C("#e2a08e"), M=C("#c45c5e"),
    D=C("#a6a2c0"), h=C("#d4d2e4"), H=C("#efeef6"), L=C("#ffffff"),
    K=C("#4a2c1c"), G=C("#ffffff"), e=C("#a8620a"), E=C("#e6a422"), l=C("#ffd970"),
    w0=C("#ffffff"), w1=C("#eceef4"), w2=C("#cdd1de"), r0=C("#dc2c34"), r1=C("#ac1620"), r2=C("#760a14"),
    g0=C("#ffd65a"), g1=C("#c48a18"), so=C("#7a4a2a"),
)


def kohaku():
    P = KOHAKU
    sk = Skin()
    haut(sk, P)
    kopf_grund(sk, P)
    gesicht(sk, P)
    # zweite Kopfebene: Pony, Seitenstraehnen, langes Haar
    karte(sk.f("kopf", "vorn", 1), [
        "HHLHHLHH",
        "HhHHHhHH",
        "hH_Hh_Hh",
        "h______h",
        "H______H",
        "h______h",
        "H______H",
        "D______D"], P)
    for n in ("rechts", "links", "hinten"):
        haarstreifen(sk.f("kopf", n, 1), P, versatz=1 if n == "links" else 0, glanz=2)
    karte(sk.f("kopf", "oben", 1), ["HHHHHHHH", "HhHHHHhH", "HHhHHhHH", "HHHLLHHH", "HHHLLHHH", "HHhHHhHH", "HhHHHHhH", "HHHHHHHH"], P)
    # Rumpf: weisses Oberteil, roter Kragen, goldene Schnur mit Quasten, roter Guertel
    r = sk.s("rumpf")
    r[:] = P["w1"]
    v = sk.f("rumpf", "vorn")
    karte(v, [
        "WrWWWWrW",
        "WWrWWrWW",
        "WWWrrWWW",
        "WWWWrWWW",
        "WWWWWrWW",
        "WZWWWWZW",
        "WWWWWWWW",
        "WZWWWWZW",
        "gggggggg",
        "RRRRRRRR",
        "RQRRRRQR",
        "RRRRRRRR"], {"W": P["w1"], "Z": P["w2"], "r": P["r0"], "R": P["r1"], "Q": P["r2"], "g": P["g0"]})
    for n in ("rechts", "links", "hinten"):
        f = sk.f("rumpf", n)
        f[8] = P["g0"]
        f[9:12] = P["r1"]
    sk.f("rumpf", "oben")[:] = P["w0"]
    sk.f("rumpf", "unten")[:] = P["r1"]
    # goldene Schleife am Guertel, zwei Quasten haengen in der zweiten Ebene
    karte(sk.f("rumpf", "vorn", 1), [
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "..g..g..",
        "..gGGg..",
        "...gg...",
        "...GG...",
        "...rr..."], {"g": P["g0"], "G": P["g1"], "r": P["r0"]})
    # langes Haar auf dem Ruecken
    hh = sk.f("rumpf", "hinten", 1)
    haarstreifen(hh, P, versatz=2, laengen=[10, 11, 11, 10, 11, 11, 10, 9])
    for n, sp in (("rechts", 3), ("links", 0)):
        f = sk.f("rumpf", n, 1)
        for y in range(8):
            f[y, sp] = P["h"] if y % 3 == 0 else P["H"]
    vo = sk.f("rumpf", "vorn", 1)
    for y in range(5):
        vo[y, 0] = vo[y, 7] = P["H"] if y < 4 else P["h"]
    # Arme: weisse Aermel, unten weit mit roter Kante, Haende frei
    for t in ("rarm", "larm"):
        s = sk.s(t)
        s[0:9] = P["w1"]
        s[0] = P["w0"]
        s[8] = P["r0"]
        s[9:12] = P["S"]
        sk.f(t, "oben")[:] = P["w0"]
        sk.f(t, "unten")[:] = P["S"]
        z = sk.s(t, 1)
        z[0:10] = P["w0"]
        z[7] = P["g0"]
        z[8:10] = P["r0"]
        z[9] = P["r1"]
        sk.f(t, "oben", 1)[:] = 0
    # Beine: roter Rock in Falten, weisse Fussstruempfe, Sandalen
    for t in ("rbein", "lbein"):
        s = sk.s(t)
        s[0:8] = P["r0"]
        s[8:11] = P["w1"]
        s[11] = P["so"]
        v = sk.f(t, "vorn")
        v[10, 1:3] = P["r1"]
        v[9, 1:3] = P["r0"]
        sk.f(t, "oben")[:] = P["r1"]
        sk.f(t, "unten")[:] = P["so"]
        z = sk.s(t, 1)
        z[0:9] = P["r0"]
        for x in range(z.shape[1]):
            if x % 2 == 0:
                z[1:9, x] = P["r1"]
        z[8] = P["r2"]
    rumpf_verlauf(sk)
    return sk


# ================================================================ Akane

AKANE = dict(
    S=C("#f6d9c7"), s=C("#e6baa4"), B=C("#f3bcb2"), m=C("#dc9c8c"), M=C("#b8464c"),
    D=C("#08080e"), h=C("#171724"), H=C("#262638"), L=C("#4c4c72"),
    K=C("#0a0a12"), G=C("#ffffff"), e=C("#7c0a14"), E=C("#d01a2a"), l=C("#ff6466"),
    n0=C("#33467c"), n1=C("#22305c"), n2=C("#151d3c"), r0=C("#c41a2e"), r1=C("#8a0c1c"),
    p0=C("#e2e8f0"), p1=C("#a4aec0"), p2=C("#66708a"), sw=C("#121218"), sw2=C("#24242e"), ws=C("#e8e6ee"),
)


def akane():
    P = AKANE
    sk = Skin()
    haut(sk, P)
    kopf_grund(sk, P)
    gesicht(sk, P)
    # Pony seitlich gekaemmt, Haar an den Seiten kurz, oben der Zopfansatz mit rotem Band
    karte(sk.f("kopf", "vorn", 1), [
        "HHHHLHHH",
        "HHhHHHhH",
        "Hh_HHh_h",
        "h____h_h",
        "h______h",
        "_______h",
        "________",
        "________"], P)
    for n in ("rechts", "links"):
        haarstreifen(sk.f("kopf", n, 1), P, glanz=2, laengen=[6, 7, 7, 6, 7, 7, 6, 5])
    hk = sk.f("kopf", "hinten", 1)
    haarstreifen(hk, P, glanz=2, laengen=[6, 7, 8, 8, 8, 8, 7, 6])
    karte(hk, ["...rr...", "..rRRr..", "...rr..."], {"r": P["r0"], "R": P["r1"]})
    karte(sk.f("kopf", "oben", 1), ["HHHHHHHH", "HhHHHHhH", "HHHLLHHH", "HHhHHhHH", "HHHHHHHH", "HhHHHHhH", "HHHrrHHH", "HHrRRrHH"],
          {**P, "r": P["r0"], "R": P["r1"]})
    # Rumpf: dunkelblaues Kampfoberteil, gekreuzter Kragen in Karmin, Schaerpe mit Knoten
    v = sk.f("rumpf", "vorn")
    karte(v, [
        "NrNNNNrN",
        "NNrNNrNN",
        "NNNrrNNN",
        "NNNNrNNN",
        "NNNNNrNN",
        "NNNNNNNN",
        "NNNNNNNN",
        "RRRRRRRR",
        "RrRRRRKR",
        "NNNNNNKk",
        "NNNNNNNk",
        "NNNNNNNN"], {"N": P["n0"], "n": P["n1"], "r": P["r0"], "R": P["r0"], "K": P["r1"], "k": P["r1"], "S": P["S"]})
    for n in ("rechts", "links", "hinten"):
        f = sk.f("rumpf", n)
        f[:] = P["n0"]
        f[7:9] = P["r0"]
    sk.f("rumpf", "hinten")[2:6, 3:5] = P["n1"]
    sk.f("rumpf", "oben")[:] = P["n1"]
    sk.f("rumpf", "unten")[:] = P["n2"]
    # Pferdeschwanz ueber den Ruecken (zweite Ebene)
    karte(sk.f("rumpf", "hinten", 1), [
        "..HHHH..",
        "..HhHH..",
        "..HHhH..",
        "..LHHh..",
        "...HhH..",
        "...hHH..",
        "...HHh..",
        "...hH...",
        "...D....",
        "........",
        "........",
        "........"], P)
    # Arme: Aermel, Karminbund, dunkle Armbinden; links eine Schulterplatte
    for t in ("rarm", "larm"):
        s = sk.s(t)
        s[0:7] = P["n0"]
        s[7] = P["r0"]
        s[8:11] = P["sw2"]
        s[8:11, ::2] = P["sw"]
        s[11] = P["S"]
        sk.f(t, "oben")[:] = P["n0"]
        sk.f(t, "unten")[:] = P["S"]
    lo = sk.f("larm", "oben", 1)
    lo[:] = P["p0"]
    lo[:, 2] = P["p1"]
    for n in ("vorn", "links", "hinten"):
        f = sk.f("larm", n, 1)
        f[0:3] = P["p1"]
        f[0] = P["p0"]
        f[3] = P["r0"]
    sk.f("larm", "links", 1)[1:3, 1:3] = P["p2"]
    sk.f("larm", "rechts", 1)[0] = P["p1"]
    # Beine: dunkle Hose, schwarze Stiefel mit Karminschnuerung
    for t in ("rbein", "lbein"):
        s = sk.s(t)
        s[0:7] = P["n1"]
        s[7:12] = P["sw2"]
        s[11] = P["sw"]
        v = sk.f(t, "vorn")
        for y in (8, 10):
            v[y, 1:3] = P["r0"]
        v[9, 1:3] = P["sw"]
        sk.f(t, "oben")[:] = P["n1"]
        sk.f(t, "unten")[:] = P["sw"]
        z = sk.s(t, 1)
        z[7] = P["sw"]
        z[6] = P["r1"]
    sk.f("rbein", "rechts")[0:7, 1] = P["r1"]
    sk.f("lbein", "links")[0:7, 2] = P["r1"]
    # Kragen in der zweiten Ebene
    karte(sk.f("rumpf", "vorn", 1), ["r______r", "_r____r_"], {"r": P["r0"]})
    rumpf_verlauf(sk)
    return sk


# ================================================================ Luna

LUNA = dict(
    S=C("#f9e0d2"), s=C("#ecc5b2"), B=C("#f6bcc0"), m=C("#e2a0a0"), M=C("#c45c74"),
    D=C("#56689a"), h=C("#8b9fca"), H=C("#bccdee"), L=C("#ecf2ff"),
    K=C("#2c1c4a"), G=C("#ffffff"), e=C("#4a1c8c"), E=C("#8a4cdc"), l=C("#c8a0ff"),
    d0=C("#28346e"), d1=C("#1b2252"), d2=C("#10143a"), st=C("#ffe684"), sw=C("#ffffff"), vi=C("#7a4ad0"),
    si=C("#c6cee6"), go=C("#f2c64e"), ti=C("#1a1a30"),
)


def sterne(ansicht, P, dichte=0.12, samen=0):
    r = np.random.default_rng(samen)
    h, w = ansicht.shape[:2]
    for y in range(h):
        for x in range(w):
            if ansicht[y, x, 3] > 0 and r.random() < dichte:
                ansicht[y, x] = P["st"] if r.random() < 0.6 else P["sw"]


def luna():
    P = LUNA
    sk = Skin()
    haut(sk, P)
    kopf_grund(sk, P)
    gesicht(sk, P)
    karte(sk.f("kopf", "vorn", 1), [
        "HHHHHHHH",
        "LHhHHhHL",
        "Hh_HH_hH",
        "h______h",
        "H______H",
        "h______h",
        "h______h",
        "________"], P)
    for n in ("rechts", "links", "hinten"):
        haarstreifen(sk.f("kopf", n, 1), P, versatz=2, glanz=2)
    karte(sk.f("kopf", "oben", 1), ["HHHHHHHH", "HHhHHhHH", "HhHLLHhH", "HHHLLHHH", "HHhHHhHH", "HhHHHHhH", "HHHHHHHH", "HHHHHHHH"], P)
    # Rumpf: Sternenkleid mit silbernem Kragen und violetter Brosche, goldener Guertel
    for n in ("rechts", "vorn", "links", "hinten"):
        sk.f("rumpf", n)[:] = P["d0"]
    v = sk.f("rumpf", "vorn")
    v[0, :] = P["si"]
    v[1, 2:6] = P["si"]
    v[1, 3:5] = P["vi"]
    v[2, 3:5] = P["si"]
    v[8] = P["go"]
    v[8, 3:5] = P["vi"]
    for n in ("rechts", "links", "hinten"):
        sk.f("rumpf", n)[8] = P["go"]
    for n, sa in (("vorn", 1), ("rechts", 2), ("links", 3), ("hinten", 4)):
        f = sk.f("rumpf", n)
        tmp = f.copy()
        sterne(tmp, P, 0.06, sa)
        f[3:8] = tmp[3:8]
        f[9:] = tmp[9:]
    sk.f("rumpf", "oben")[:] = P["d1"]
    sk.f("rumpf", "unten")[:] = P["d1"]
    # Umhang in der zweiten Ebene: ueber Schultern und Ruecken, innen violett
    um = sk.f("rumpf", "hinten", 1)
    um[:] = P["d1"]
    um[0:2] = P["d0"]
    sterne(um, P, 0.1, 7)
    um[11] = P["go"]
    um[0, 0:8:7] = P["vi"]
    for n, sp in (("rechts", 0), ("links", 3)):
        f = sk.f("rumpf", n, 1)
        f[:, sp] = P["vi"]
        f[0:2, :] = P["d1"]
    sk.f("rumpf", "oben", 1)[:] = P["d1"]
    sk.f("rumpf", "oben", 1)[1:3, 3:5] = P["go"]
    karte(sk.f("rumpf", "vorn", 1), ["dG____Gd", "_g____g_"], {"d": P["d1"], "G": P["go"], "g": P["go"]})
    # Haar fallt ueber den Umhang
    karte(um, ["HHHHHHHH", "HhHHhHHh", "hHhHHhHH", "_hH_hH_h", "__h__h__"], P)
    # Arme: lange Aermel mit weitem Saum, silberner Bund
    for t in ("rarm", "larm"):
        s = sk.s(t)
        s[0:10] = P["d0"]
        s[10:12] = P["S"]
        s[9] = P["si"]
        tmp = s.copy()
        sterne(tmp, P, 0.06, 11 if t == "rarm" else 12)
        s[1:8] = tmp[1:8]
        sk.f(t, "oben")[:] = P["d0"]
        sk.f(t, "unten")[:] = P["S"]
        z = sk.s(t, 1)
        z[7:10] = P["d1"]
        z[9] = P["vi"]
        z[7] = P["si"]
    # Beine: Rock bis ans Knie (zweite Ebene), dunkle Struempfe, Stiefel mit Silberschnalle
    for t in ("rbein", "lbein"):
        s = sk.s(t)
        s[0:7] = P["d0"]
        s[7:9] = P["ti"]
        s[9:12] = P["d2"]
        s[11] = P["ti"]
        sk.f(t, "vorn")[9, 1:3] = P["si"]
        sk.f(t, "oben")[:] = P["d0"]
        sk.f(t, "unten")[:] = P["ti"]
        z = sk.s(t, 1)
        z[0:7] = P["d0"]
        sterne(z[0:6], P, 0.1, 21 if t == "rbein" else 22)
        z[6] = P["go"]
        for x in range(0, z.shape[1], 3):
            z[1:6, x] = P["d1"]
    rumpf_verlauf(sk)
    return sk


# ================================================================ Hana

HANA = dict(
    S=C("#fbe3d6"), s=C("#efc7b4"), B=C("#f8b8c0"), m=C("#e6a0a0"), M=C("#cc5a70"),
    D=C("#b84c70"), h=C("#e283a2"), H=C("#f7b2c6"), L=C("#ffdbe6"),
    K=C("#6a2a3c"), G=C("#ffffff"), e=C("#1a6a38"), E=C("#36b062"), l=C("#90eca6"),
    w0=C("#ffffff"), w1=C("#f3f0e6"), w2=C("#d9d3c0"), go=C("#f3c95a"), g1=C("#c28c22"),
    gr=C("#9be2a2"), g2=C("#5eb46e"), bl=C("#ffffff"), bp=C("#ffb8cc"),
)


def hana():
    P = HANA
    sk = Skin()
    haut(sk, P)
    kopf_grund(sk, P)
    gesicht(sk, P)
    karte(sk.f("kopf", "vorn", 1), [
        "HHHHHHHH",
        "HHLHHHhH",
        "hH_hH_Hh",
        "h______h",
        "f______H",
        "_______h",
        "_______H",
        "_______h"], {**P, "f": P["bp"]})
    # Bluetenspange rechts ueber dem Ohr
    karte(sk.f("kopf", "rechts", 1), ["........", "........", ".....bB.", "....bpb.", ".....bg.", "......g."], {"b": P["bl"], "B": P["bp"], "p": P["go"], "g": P["g2"]})
    haarstreifen(sk.f("kopf", "hinten", 1), P, glanz=2, laengen=[7, 8, 8, 8, 8, 8, 8, 7])
    rr_ = sk.f("kopf", "rechts", 1)
    tmp = np.zeros_like(rr_)
    haarstreifen(tmp, P, glanz=2, laengen=[6, 7, 7, 6, 6, 5, 4, 3])
    rr_[:] = np.where(rr_[..., 3:4] > 0, rr_, tmp)
    # Seitenzopf links: Haar an der linken Kopfseite bis unten, dann ueber die Schulter nach vorn
    karte(sk.f("kopf", "links", 1), [
        "HHHHHHHH",
        "HhHHhHHh",
        "LHLHLHLH",
        "HhHHhHHh",
        "HHhHHHhH",
        "hHHHhHHH",
        "_HhHHHhh",
        "_hHHHHHH"], P)
    karte(sk.f("kopf", "oben", 1), ["HHHHHHHH", "HhHHHHhH", "HHhLLhHH", "HHHLLHHH", "HHhHHhHH", "HhHHHHhH", "HHHHHHHH", "HHHHHHHH"], P)
    # Rumpf: weisses Gewand, goldener Stehkragen, Blattzeichen, gruene Schaerpe
    for n in ("rechts", "vorn", "links", "hinten"):
        sk.f("rumpf", n)[:] = P["w1"]
    karte(sk.f("rumpf", "vorn"), [
        "GgGGGGgG",
        "WGWWWWGW",
        "WWGWWGWW",
        "WWWGGWWW",
        "WWGnnGWW",
        "WWWGGWWW",
        "WWWWWWWW",
        "WZWWWWZW",
        "nnnnnnnn",
        "NGNNNNGN",
        "WWWWWWWW",
        "WZWWWWZW"], {"W": P["w1"], "Z": P["w2"], "G": P["go"], "g": P["g1"], "n": P["gr"], "N": P["g2"]})
    for n in ("rechts", "links", "hinten"):
        f = sk.f("rumpf", n)
        f[0] = P["go"]
        f[8] = P["gr"]
        f[9] = P["g2"]
    sk.f("rumpf", "oben")[:] = P["w0"]
    sk.f("rumpf", "unten")[:] = P["w1"]
    # Zopf ueber der linken Schulter vorn (zweite Ebene), mit gruenem Band
    karte(sk.f("rumpf", "vorn", 1), [
        "______hH",
        "______Hh",
        "______hH",
        "______Hh",
        "______hH",
        "______Hh",
        "______gg",
        "______HD",
        "_______D"], {**P, "g": P["gr"]})
    karte(sk.f("rumpf", "links", 1), ["H___", "h___"], P)
    karte(sk.f("rumpf", "hinten", 1), ["hHHHHHHh", "_hHhHhH_", "__h_h___"], P)
    # Arme: weite weisse Aermel mit Goldkante, innen gruen
    for t in ("rarm", "larm"):
        s = sk.s(t)
        s[0:9] = P["w1"]
        s[9:12] = P["S"]
        sk.f(t, "oben")[:] = P["w0"]
        sk.f(t, "unten")[:] = P["S"]
        z = sk.s(t, 1)
        z[5:10] = P["w0"]
        z[8] = P["go"]
        z[9] = P["gr"]
        z[0, :] = P["go"]
    # Beine: Gewand bis zum Knoechel, gruener Saum, helle Schuhe
    for t in ("rbein", "lbein"):
        s = sk.s(t)
        s[0:10] = P["w1"]
        s[9] = P["gr"]
        s[10] = P["w1"]
        s[11] = P["go"]
        sk.f(t, "oben")[:] = P["w1"]
        sk.f(t, "unten")[:] = P["g1"]
        z = sk.s(t, 1)
        z[0:10] = P["w0"]
        for x in range(0, z.shape[1], 2):
            z[2:9, x] = P["w1"]
        z[8] = P["go"]
        z[9] = P["gr"]
    rumpf_verlauf(sk)
    return sk


SKINS = {"kohaku": kohaku, "akane": akane, "luna": luna, "hana": hana}


# ================================================================ Zubehoer

mat("bg_fell", "fell", "#8c8aa6", "#c4c2d8", "#e6e5f0", "#f7f7fb", "#ffffff")
mat("bg_fellrot", "fell", "#5a0a12", "#9a1620", "#d42c34", "#f05a56", "#ffa49a")
mat("bg_ohr", "fell", "#8a3a46", "#c45e6a", "#ec9aa2", "#fbc6c8", "#fff0ee")
mat("bg_gold", "blank", "#4a2a06", "#93600e", "#d49b22", "#f8d35a", "#fff6c4")
mat("bg_stahl", "blank", "#2a303c", "#5c6676", "#a2adbd", "#dde4ee", "#ffffff")
mat("bg_griff", "leder", "#070710", "#10101c", "#1c1c2e", "#2c2c44", "#46466a")
mat("bg_karmin", "samt", "#2a0408", "#5a0a12", "#961424", "#c8283a", "#f06068")
mat("bg_hut", "samt", "#070a1e", "#0e1434", "#18224e", "#26346e", "#3e5096")
mat("bg_violett", "samt", "#1c0a3a", "#341464", "#55229a", "#7c40cc", "#b07cf0")
mat("bg_holz", "leder", "#1a1430", "#2c2448", "#433868", "#5e5088", "#8274aa")
mat("bg_hellholz", "leder", "#6a5a44", "#9c8a6c", "#cbb994", "#e8dcbc", "#fff8e4")
mat("bg_blatt", "glatt", "#0e3a18", "#1e6a2c", "#3aa048", "#7ad07a", "#c4f4b8")
mat("bg_bluete", "glatt", "#a8506e", "#d77e9a", "#f4aec2", "#ffd6e2", "#ffffff")
mat("bg_stern", "glatt", "#5a3a00", "#b8820a", "#ffd23a", "#fff08a", "#ffffff", glut=True)
mat("bg_schein", "glatt", "#6a4204", "#c08a14", "#ffd24a", "#fff09a", "#fffdf0", glut=True)
mat("bg_violettglut", "glatt", "#2a0a5a", "#5a28b8", "#9a64ff", "#d4b4ff", "#ffffff", glut=True)

KOPF = {
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.6, 1.6, 1.6]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
    "thirdperson_righthand": {"rotation": [60, 180, 0], "translation": [0, 2.5, 1.5], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_lefthand": {"rotation": [60, 180, 0], "translation": [0, 2.5, 1.5], "scale": [0.5, 0.5, 0.5]},
    "firstperson_righthand": {"rotation": [0, 160, 0], "translation": [1, 3, 0], "scale": [0.5, 0.5, 0.5]},
    "firstperson_lefthand": {"rotation": [0, 200, 0], "translation": [1, 3, 0], "scale": [0.5, 0.5, 0.5]},
}
HAND = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4, 0.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4, 0.5], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}
SCHWEBE = {
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
}

DIAG = np.array([1.0, 1.0, 0.0]) / math.sqrt(2)
QUER = np.array([-1.0, 1.0, 0.0]) / math.sqrt(2)


def an(t, q=0.0, z=0.0, griff=(3.4, 3.4, 8.0)):
    """Punkt auf der Diagonale vom Griff aus: t entlang, q quer (zur Schneide), z in die Tiefe."""
    return tuple(np.array(griff) + DIAG * t + QUER * q + np.array([0, 0, z]))


def fuchsohren():
    m = Modell("fuchsohren", 11)
    fe, fr, oh, go = M["bg_fell"], M["bg_fellrot"], M["bg_ohr"], M["bg_gold"]
    hinten = Flaeche(16, 22, samen=3)
    q = hinten.poly((0, 22), (2, 10), (7, 0), (9, 0), (14, 9), (16, 22))
    hinten.form(q, fe, kante=1, aussen=True, verlauf=0.3, stil="fell")
    hinten.form(q & (hinten.Y < 5), fr, kante=1, aussen=True, umriss=False, schatten=False)
    vorn = Flaeche(16, 22, samen=4)
    vorn.form(q, fe, kante=1, aussen=True, verlauf=0.3, stil="fell")
    innen = vorn.poly((3.5, 22), (5, 12), (8, 4.5), (11, 12), (12.5, 22))
    vorn.form(innen, oh, kante=1, relief=-0.6, schatten=False, stil="fell")
    for x in (6, 8, 10):
        vorn.form(vorn.linie([(x, 22), (x + (8 - x) * 0.3, 15)], 1.0), fe, kante=1, umriss=False, schatten=False)
    vorn.form(q & (vorn.Y < 5), fr, kante=1, aussen=True, umriss=False, schatten=False)
    for x, w in ((5.4, 14), ):
        m.blatt(vorn, (x, 14.6, 6.8), 4.0, 5.5, rot=(-10, 0, w), um=(x, 12.2, 6.9), sym=True)
        m.blatt(hinten, (x, 14.6, 7.25), 4.0, 5.5, rot=(-10, 0, w), um=(x, 12.2, 6.9), sym=True)
        m.kasten((x - 1.6, 12.0, 6.3), (x + 1.6, 13.4, 7.7), fe, rot=(-10, 0, w), um=(x, 12.2, 6.9), sym=True)
    # goldene Schnur mit roter Quaste am rechten Ohr
    m.kasten((10.0, 12.6, 6.1), (12.2, 13.2, 6.5), go, rot=(-10, 0, -14), um=(10.6, 12.2, 6.9))
    m.kasten((12.0, 11.2, 6.1), (12.5, 12.8, 6.5), go)
    m.kasten((11.85, 10.2, 6.0), (12.65, 11.3, 6.6), M["bg_karmin"])
    return m, KOPF, (20, 200, 0)


def fuchsschweif():
    m = Modell("fuchsschweif", 12)
    fe, fr = M["bg_fell"], M["bg_fellrot"]
    # Ansatz bei (8, 8, 8), erst nach hinten und unten, dann weich nach oben gebogen
    pkt = [(8, 8, 8), (8, 7.1, 9.8), (8, 6.4, 12.0), (8, 6.2, 14.3), (8, 6.7, 16.5), (8, 7.8, 18.3), (8, 9.2, 19.4)]
    dick = [1.5, 2.7, 3.6, 3.9, 3.4, 2.3]
    for i in range(len(pkt) - 1):
        A, B = np.array(pkt[i], float), np.array(pkt[i + 1], float)
        d = (B - A) / np.linalg.norm(B - A)
        A2 = A - d * 0.6 if i else A
        mt = fe
        m.strecke(A2, B + d * 0.2, dick[i], mt, ton=0.02 * i)
        m.strecke(A2 + d * 0.15, B, dick[i] * 0.84, mt, dreh=45, ton=0.05)
    # rotes Band kurz vor der hellen Spitze, wie eine Schnur um das Fell
    A, B = np.array(pkt[5], float), np.array(pkt[6], float)
    m.strecke(A - (B - A) * 0.05, A + (B - A) * 0.3, dick[5] * 1.12, fr, ton=0.04)
    m.strecke(A + (B - A) * 0.02, A + (B - A) * 0.25, dick[5] * 0.98, M["bg_gold"], dreh=45)
    return m, SCHWEBE, (10, 110, 0)


def katana():
    m = Modell("katana", 13)
    st, gr, go, ka, sw = M["bg_stahl"], M["bg_griff"], M["bg_gold"], M["bg_karmin"], M["dunkel"]

    def griffbild(f, richt):
        f.form(f.alles(), gr, kante=1)
        for y in range(0, f.h, 4):
            f.form(f.poly((0, y), (f.w / 2, y + 2), (f.w, y), (f.w, y + 1), (f.w / 2, y + 3), (0, y + 1)), ka, kante=1, umriss=False, schatten=False)

    def klingenbild(f, richt):
        f.form(f.alles(), st, kante=1, verlauf=0.0)
        if richt in ("north", "south"):
            f.setz(f.rechteck(0, -1, f.w * 0.35, f.h + 1), M["bg_stahl"].ton(6))
            f.setz(f.linie([(f.w * 0.38, 0), (f.w * 0.44, f.h * 0.3), (f.w * 0.36, f.h * 0.6), (f.w * 0.42, f.h)], 0.9), M["bg_stahl"].ton(4))
    # Griff: dunkel mit Karminwicklung, Knauf in Gold, rote Schnur
    m.strecke(an(-2.9), an(2.4), 1.15, gr, zier=griffbild)
    m.strecke(an(-3.4), an(-2.8), 1.35, go)
    m.strecke(an(-3.3, 0, 0), an(-4.4, -0.6, 0.6), 0.35, ka)
    m.strecke(an(-4.4, -0.6, 0.6), an(-5.6, 0.2, 0.9), 0.35, ka)
    # Stichblatt: rund in Schwarz mit Goldrand, Hals in Gold
    for w in (0, 45):
        m.strecke(an(2.4), an(2.95), 3.0, sw, b1=3.0, dreh=w)
    m.strecke(an(2.35), an(3.0), 2.4, go, b1=2.4, dreh=22.5)
    m.strecke(an(2.95), an(3.7), 1.0, go, b1=0.55)
    # Klinge in drei Gliedern, leicht gebogen (Ruecken zur Querrichtung)
    t = [3.6, 9.0, 14.4, 19.2]
    q = [0.0, 0.25, 0.65, 1.2]
    b = [0.95, 0.9, 0.82]
    for i in range(3):
        A, B = an(t[i], q[i]), an(t[i + 1], q[i + 1])
        m.strecke(A, B, b[i], st, b1=0.3, zier=klingenbild)
    A, B = an(19.1, 1.2), an(20.8, 1.85)
    m.strecke(A, B, 0.6, st, b1=0.26)
    return m, HAND, (0, 0, 0)


def hexenhut():
    m = Modell("hexenhut", 14)
    hu, vi, go, gl = M["bg_hut"], M["bg_violett"], M["bg_gold"], M["bg_stern"]

    def bandbild(f, richt):
        f.form(f.alles(), vi, kante=1)
        f.zier(f.rechteck(-1, 0, f.w + 1, 1.2) | f.rechteck(-1, f.h - 1.2, f.w + 1, f.h + 1), go)
        for x in range(2, f.w, 7):
            f.setz(f.stern(x + 1.5, f.h / 2, 2.2, 0.9, 4), go.ton(6))

    # Krempe: zwei um 45 Grad versetzte flache Kaesten
    m.kasten((1.0, 12.5, 1.0), (15.0, 13.0, 15.0), hu, kante=2)
    m.kasten((1.6, 12.55, 1.6), (14.4, 12.95, 14.4), hu, rot=(0, 45, 0), um=(8, 12.75, 8), kante=2)
    # Kegel in Stufen, je ein zweiter Kasten um 45 Grad gedreht, damit er rund wirkt; die Spitze knickt nach hinten
    stufen = [(12.9, 14.6, 8.6, 0.0), (14.5, 16.0, 7.4, 0.2), (15.9, 17.3, 6.2, 0.5), (17.2, 18.5, 5.0, 0.9), (18.4, 19.6, 3.9, 1.4)]
    for y0, y1, bb, dz in stufen:
        m.kasten((8 - bb / 2, y0, 8 - bb / 2 + dz), (8 + bb / 2, y1, 8 + bb / 2 + dz), hu, kante=1)
        c = bb * 0.9
        m.kasten((8 - c / 2, y0 + 0.05, 8 - c / 2 + dz), (8 + c / 2, y1 - 0.05, 8 + c / 2 + dz), hu, rot=(0, 45, 0), um=(8, y0, 8 + dz), kante=1, ton=0.05)
    m.kasten((6.6, 19.3, 9.2), (9.4, 21.2, 12.0), hu, rot=(-28, 0, 0), um=(8, 19.4, 10.6), kante=1)
    m.kasten((7.2, 20.6, 11.4), (8.8, 22.4, 13.0), hu, rot=(-58, 0, 0), um=(8, 20.8, 12.2), kante=1)
    m.kasten((7.6, 21.8, 13.3), (8.4, 22.6, 14.3), go, rot=(-70, 0, 0), um=(8, 22.0, 13.8))
    # Sternenband
    m.kasten((3.55, 13.0, 3.55), (12.45, 14.4, 12.45), vi, zier=bandbild, ohne="up down")
    # leuchtender Stern vorn und eine Mondsichel
    m.kasten((7.2, 13.0, 3.3), (8.8, 14.6, 3.5), gl, rot=(0, 0, 45), um=(8, 13.8, 3.4))
    m.kasten((7.6, 12.6, 3.25), (8.4, 15.0, 3.45), gl)
    m.kasten((9.8, 15.6, 3.9), (10.4, 17.4, 4.2), go, rot=(0, 0, -20), um=(10.1, 16.5, 4.0))
    m.kasten((10.3, 15.4, 3.9), (10.9, 16.0, 4.2), go)
    m.kasten((10.3, 17.0, 3.9), (10.9, 17.6, 4.2), go)
    return m, KOPF, (18, 200, 0)


def sternenstab():
    m = Modell("sternenstab", 15)
    ho, si, gl, vi, go = M["bg_holz"], M["bg_stahl"], M["bg_stern"], M["bg_violettglut"], M["bg_gold"]
    m.strecke(an(-6.0), an(14.0), 0.9, ho)
    for t in (-6.2, -1.6, 2.2, 13.6):
        m.strecke(an(t), an(t + 0.6), 1.2, si)
    # Mondsichel um den Stern: Bogen aus kurzen Gliedern
    mitte = np.array(an(17.4))
    r = 2.6
    alt = None
    for k in range(8):
        w = math.radians(200 + 26 * k)
        p = mitte + QUER * (r * math.cos(w)) + DIAG * (r * math.sin(w))
        if alt is not None:
            m.strecke(alt, p, 0.7 - 0.03 * abs(k - 4), go, b1=0.5)
        alt = p
    m.strecke(an(14.2), an(15.2), 0.9, go)
    # Stern: zwei gekreuzte Rauten und ein Kern, alles leuchtend
    c = tuple(mitte)
    for w in (0, 45):
        m.kasten((c[0] - 1.6, c[1] - 1.6, c[2] - 0.25), (c[0] + 1.6, c[1] + 1.6, c[2] + 0.25), gl, rot=(0, 0, w), um=c)
    m.kasten((c[0] - 0.7, c[1] - 0.7, c[2] - 0.5), (c[0] + 0.7, c[1] + 0.7, c[2] + 0.5), vi, rot=(0, 0, 22.5), um=c)
    for i, (a_, b_) in enumerate(((1.6, 2.4), (-1.8, 1.4), (2.2, -1.2))):
        p = mitte + QUER * a_ + DIAG * b_
        m.kasten(tuple(p - 0.3), tuple(p + 0.3), gl, rot=(0, 0, 45), um=tuple(p))
    return m, HAND, (0, 0, 0)


def heiligenschein():
    m = Modell("heiligenschein", 16)
    sc, go = M["bg_schein"], M["bg_gold"]
    n, r, y = 12, 4.6, 16.4
    neig = math.radians(12)

    def P(w, rr=r):
        x, z = rr * math.cos(w), rr * math.sin(w)
        return (8 + x, y + z * math.sin(neig), 8.6 + z * math.cos(neig))
    for i in range(n):
        a, b = 2 * math.pi * i / n, 2 * math.pi * (i + 1) / n
        m.strecke(P(a), P(b), 0.6, sc, b1=0.5)
    for i in range(4):
        w = math.pi / 4 + i * math.pi / 2
        p = P(w, r + 0.9)
        m.kasten((p[0] - 0.35, p[1] - 0.35, p[2] - 0.35), (p[0] + 0.35, p[1] + 0.35, p[2] + 0.35), go, rot=(45, 0, 45), um=p)
    return m, KOPF, (40, 200, 0)


def bluetenstab():
    m = Modell("bluetenstab", 17)
    ho, go, bl, la, gl = M["bg_hellholz"], M["bg_gold"], M["bg_bluete"], M["bg_blatt"], M["bg_schein"]
    m.strecke(an(-6.0), an(14.4), 0.85, ho)
    for t in (-6.2, 2.2, 13.8):
        m.strecke(an(t), an(t + 0.55), 1.15, go)
    # Ranke mit Blaettern am Kopf
    for t, s in ((11.0, 1), (12.4, -1)):
        p = np.array(an(t, 0.5 * s))
        m.kasten(tuple(p - np.array([0.9, 0.5, 0.15])), tuple(p + np.array([0.9, 0.5, 0.15])), la, rot=(0, 0, 45 + 35 * s), um=tuple(p))
    # Bluete: fuenf Blaetter um eine goldene Mitte, Mitte leuchtet sanft
    mitte = np.array(an(16.4))
    for k in range(5):
        w = math.radians(90 + 72 * k)
        d = QUER * math.cos(w) + DIAG * math.sin(w)
        p = mitte + d * 1.5
        ang = math.degrees(math.atan2(d[1], d[0])) - 90
        m.kasten(tuple(p - np.array([0.85, 1.3, 0.2])), tuple(p + np.array([0.85, 1.3, 0.2])), bl, rot=(0, 0, ang), um=tuple(p))
    c = tuple(mitte + np.array([0, 0, -0.15]))
    m.kasten((c[0] - 0.65, c[1] - 0.65, c[2] - 0.35), (c[0] + 0.65, c[1] + 0.65, c[2] + 0.35), gl, rot=(0, 0, 45), um=c)
    return m, HAND, (0, 0, 0)


BAU = {"fuchsohren": fuchsohren, "fuchsschweif": fuchsschweif, "katana": katana, "hexenhut": hexenhut,
       "sternenstab": sternenstab, "heiligenschein": heiligenschein, "bluetenstab": bluetenstab}


def schreib_fx(m, name, anzeige, gui_rot):
    """Wie Modell.schreib, aber unter fx/begleiter und mit eigenen Leuchttexturen."""
    bilder, orte = m.fertig()
    tp = os.path.join(WURZEL, "textures", "item", "fx", "begleiter")
    os.makedirs(tp, exist_ok=True)
    tex = {}
    for s, b in enumerate(bilder):
        n = "%s_%d" % (name, s)
        Image.fromarray(b, "RGBA").save(os.path.join(tp, n + ".png"), optimize=True)
        tex["t%d" % s] = "%s:item/fx/begleiter/%s" % (NS, n)
    for g in sorted(m.gluten):
        n = "glut_" + g
        Image.fromarray(rb.gluttextur(M[g]), "RGBA").save(os.path.join(tp, n + ".png"), optimize=True)
        with open(os.path.join(tp, n + ".png.mcmeta"), "w", encoding="utf8", newline="\n") as fh:
            json.dump({"animation": {"interpolate": True, "frametime": 4}}, fh)
        tex["g_" + g] = "%s:item/fx/begleiter/%s" % (NS, n)
    tex["particle"] = tex.get("t0") or list(tex.values())[0]
    rund = lambda a: round(float(a), 4) if abs(a - round(a)) > 1e-6 else int(round(a))
    el = []
    for e in m.el:
        o = {"from": [rund(a) for a in e["von"]], "to": [rund(a) for a in e["bis"]]}
        if e["rot"] and any(abs(a) > 1e-6 for a in e["rot"]):
            x, y, z = e["rot"]
            un = [rund(a) for a in e["um"]]
            nz = [(ax, w) for ax, w in zip("xyz", (x, y, z)) if abs(w) > 1e-6]
            if len(nz) == 1:
                o["rotation"] = {"origin": un, "axis": nz[0][0], "angle": rund(nz[0][1])}
            else:
                o["rotation"] = {"origin": un, "x": rund(x), "y": rund(y), "z": rund(z)}
        if e["licht"]:
            o["light_emission"] = int(e["licht"])
        fs = {}
        for r, t in e["seiten"].items():
            if t[0] == "glut":
                b, h = t[2], t[3]
                k = min(1.0, 4.0 / max(b, h) * 4.0)
                u, v = min(16.0, max(1.0, b * 4 * k)), min(16.0, max(1.0, h * 4 * k))
                fs[r] = {"uv": [0, 0, rund(u), rund(v)], "texture": "#g_" + t[1]}
            else:
                s, x, y, w, h, _, _ = orte[t[1]]
                f = 16.0 / SEITE
                uv = [x * f, y * f, (x + w) * f, (y + h) * f]
                if "kx" in t[2:]:
                    uv[0], uv[2] = uv[2], uv[0]
                if "ky" in t[2:]:
                    uv[1], uv[3] = uv[3], uv[1]
                fs[r] = {"uv": [rund(a) for a in uv], "texture": "#t%d" % s}
        o["faces"] = fs
        el.append(o)
    d = {k: dict(v) for k, v in anzeige.items()}
    if anzeige is HAND:
        d["gui"] = gui_anzeige(m, gui_rot, ziel=16.0, hoechstens=1.0)
    else:
        d["gui"] = gui_anzeige(m, gui_rot)
    doc = {"gui_light": "front" if anzeige is HAND else "side", "textures": tex, "display": d, "elements": el}
    mp = os.path.join(WURZEL, "models", "fx", "begleiter")
    ip = os.path.join(WURZEL, "items", "fx", "begleiter")
    os.makedirs(mp, exist_ok=True)
    os.makedirs(ip, exist_ok=True)
    with open(os.path.join(mp, name + ".json"), "w", encoding="utf8", newline="\n") as fh:
        json.dump(doc, fh, ensure_ascii=False, separators=(",", ":"))
    with open(os.path.join(ip, name + ".json"), "w", encoding="utf8", newline="\n") as fh:
        json.dump({"model": {"type": "minecraft:model", "model": "%s:fx/begleiter/%s" % (NS, name)}}, fh)
    return len(el)


# ================================================================ Ablauf

def bauen():
    sd = os.path.join(WURZEL, "textures", "entity", "begleiter")
    os.makedirs(sd, exist_ok=True)
    for n, fn in SKINS.items():
        Image.fromarray(fn().u8(), "RGBA").save(os.path.join(sd, n + ".png"), optimize=True)
    tp = os.path.join(WURZEL, "textures", "item", "fx", "begleiter")
    if os.path.isdir(tp):
        for f in os.listdir(tp):
            os.remove(os.path.join(tp, f))
    zahl = {}
    for n in ZUBEHOER:
        m, anz, rot = BAU[n]()
        zahl[n] = schreib_fx(m, n, anz, rot)
    return zahl


def pruefen():
    """Skins 64x64 mit Durchsicht nur in der zweiten Ebene, Modelle in den Grenzen, Texturen vorhanden."""
    fehler = []
    for n in IDS:
        p = os.path.join(WURZEL, "textures", "entity", "begleiter", n + ".png")
        a = np.asarray(Image.open(p).convert("RGBA"))
        if a.shape != (64, 64, 4):
            fehler.append("%s: Groesse %s" % (n, a.shape))
        sk = Skin()
        sk.a = a.astype(float) / 255
        for t in NETZ:
            for s in ("oben", "unten", "rechts", "vorn", "links", "hinten"):
                if (sk.f(t, s)[..., 3] < 1).any():
                    fehler.append("%s: Loch in der Grundebene %s %s" % (n, t, s))
    for n in ZUBEHOER:
        m = json.load(open(os.path.join(WURZEL, "models", "fx", "begleiter", n + ".json"), encoding="utf8"))
        it = json.load(open(os.path.join(WURZEL, "items", "fx", "begleiter", n + ".json"), encoding="utf8"))
        if it["model"]["model"] != "%s:fx/begleiter/%s" % (NS, n):
            fehler.append(n + ": Item-Definition")
        if not 0 < len(m["elements"]) <= 90:
            fehler.append("%s: %d Elemente" % (n, len(m["elements"])))
        for t in m["textures"].values():
            pfad = os.path.join(WURZEL, "textures", t.split(":")[1] + ".png")
            if not os.path.exists(pfad):
                fehler.append("%s: Textur fehlt %s" % (n, t))
            else:
                b = Image.open(pfad)
                w, h = b.size
                if w > 64 or (w & (w - 1)) or (h % w):
                    fehler.append("%s: Texturgroesse %s" % (n, b.size))
        for e in m["elements"]:
            if min(e["from"]) < -16 or max(e["to"]) > 32:
                fehler.append("%s: Grenze" % n)
            for f in e["faces"].values():
                if any(not 0 <= u <= 16 for u in f["uv"]):
                    fehler.append("%s: uv" % n)
        if n == "fuchsschweif" and m["display"]["fixed"] != {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}:
            fehler.append("fuchsschweif: fixed nicht neutral")
    return fehler


# ---------------------------------------------------------------- Vorschau

def puppe_skin(t, arm=(0, 0, 0)):
    """Spielermodell mit schmalen Armen und beiden Ebenen (Koordinaten wie ruestung_render.puppe)."""
    import ruestung_render as rr
    k = lambda *a, **kw: rr.kasten_quads(t, *a, tw=64.0, th=64.0, **kw)
    ra, la = (arm[0], 0, 6.0 + arm[2]), (-arm[0], 0, -6.0 - arm[2])
    q = []
    for e, g in ((0, 0.0), (1, 0.5)):
        u, v = NETZ["kopf"][e]
        q += k(u, v, -4, -8, -4, 8, 8, 8, gr=g)
    for e, g in ((0, 0.0), (1, 0.25)):
        u, v = NETZ["rumpf"][e]
        q += k(u, v, -4, 0, -2, 8, 12, 4, gr=g)
        u, v = NETZ["rarm"][e]
        q += k(u, v, -2, -2, -2, 3, 12, 4, gr=g, pose=(-5, 2.5, 0), rot=ra)
        u, v = NETZ["larm"][e]
        q += k(u, v, -1, -2, -2, 3, 12, 4, gr=g, pose=(5, 2.5, 0), rot=la)
        u, v = NETZ["rbein"][e]
        q += k(u, v, -2, 0, -2, 4, 12, 4, gr=g, pose=(-1.9, 12, 0))
        u, v = NETZ["lbein"][e]
        q += k(u, v, -2, 0, -2, 4, 12, 4, gr=g, pose=(1.9, 12, 0))
    return q


def kopfteil(name):
    import ruestung_render as rr
    return rr.helm_quads(WURZEL, os.path.join("..", "fx", "begleiter", name))


def schweif(winkel=0.0, versatz=(0, 0, 0)):
    """Drei gefaecherte Schweife hinter der Huefte (wie der Server sie setzt: Ansatz an der Huefte)."""
    import ruestung_render as rr
    from ruestung_modell import rot_matrix
    qs, _ = rr.modell_quads(WURZEL, os.path.join("..", "fx", "begleiter", "fuchsschweif"))
    out = []
    for w in (-28, 0, 28):
        R = rot_matrix(0, w, 0)
        for q in qs:
            # Modell: vorn ist -z, wie die Puppe
            p = (q.p @ R.T) * 0.9 + np.array((0, -11.0, 2.2)) + np.array(versatz)
            out.append(rr.Quad(p, q.uv, q.tex, q.licht, q.kull))
    return out


def vorschau():
    import ruestung_render as rr
    import waffen_vorschau as V
    from PIL import ImageDraw
    rr.leeren()
    ziel = os.path.join(HIER, "vorschau")
    os.makedirs(ziel, exist_ok=True)
    kopf = {"kohaku": ["fuchsohren"], "akane": [], "luna": ["hexenhut"], "hana": ["heiligenschein"]}
    hand = {"kohaku": None, "akane": "katana", "luna": "sternenstab", "hana": "bluetenstab"}
    ans = ((6, 205, "schraeg von vorn"), (8, 155, "von vorn links"), (10, 20, "von hinten"), (14, 320, "schraeg von hinten"))
    bw, bh = 300, 420
    bogen = rr.unterlage(bw * len(ans) + 520, bh * len(IDS))
    d = ImageDraw.Draw(bogen)
    for zi, n in enumerate(IDS):
        t = rr.lade(os.path.join(WURZEL, "textures", "entity", "begleiter", n + ".png"))
        q = puppe_skin(t)
        for k in kopf[n]:
            q += kopfteil(k)
        if n == "kohaku":
            q += schweif()
        for ai, (rx, ry, txt) in enumerate(ans):
            im = rr.szene(q, bw, bh, rx, ry, bh / 46.0, mitte=(0, -8.0, 0))
            bogen.alpha_composite(im, (ai * bw, zi * bh))
            d.text((ai * bw + 8, zi * bh + 6), "%s, %s" % (n, txt), font=rr.schrift(14), fill=(240, 240, 240, 255))
        # Gesicht gross
        kq = [x for x in q if x.p[:, 1].min() > -0.6]
        bogen.alpha_composite(rr.szene(kq, 250, 250, 4, 200, 13.0, mitte=(0, 6.5, 0)), (len(ans) * bw, zi * bh))
        x0 = len(ans) * bw + 260
        for i, z in enumerate(kopf[n] + ([hand[n]] if hand[n] else []) + (["fuchsschweif"] if n == "kohaku" else [])):
            pos = (x0 + (i % 2) * 130, zi * bh + 10 + (i // 2) * 130)
            from ruestung_vorschau import platz
            bogen.alpha_composite(platz(124), pos)
            bogen.alpha_composite(rr.inventar(WURZEL, os.path.join("..", "fx", "begleiter", z), 124), pos)
    bogen.convert("RGB").save(os.path.join(ziel, "begleiter-kontaktbogen.png"))
    # Handzubehoer: dritte Person, erste Person, Inventar
    V.leeren()
    stuecke = [x for x in ZUBEHOER if BAU[x]()[1] is HAND]
    hb = Image.new("RGBA", (310 * len(stuecke), 800), (50, 54, 64, 255))
    for i, z in enumerate(stuecke):
        r = os.path.join("..", "fx", "begleiter", z)
        hb.alpha_composite(V.bild_dritte(r, 300, gier=-35).convert("RGBA"), (i * 310, 0))
        hb.alpha_composite(V.bild_erste(r, 170).convert("RGBA").resize((302, 170)), (i * 310, 310))
        hb.alpha_composite(V.bild_gui(r, 300).convert("RGBA"), (i * 310, 490))
    hb.convert("RGB").save(os.path.join(ziel, "begleiter-handzubehoer.png"))
    # Skins flach
    flach = Image.new("RGBA", (64 * 4 * 4 + 30, 256), (60, 64, 74, 255))
    for i, n in enumerate(IDS):
        b = Image.open(os.path.join(WURZEL, "textures", "entity", "begleiter", n + ".png")).resize((256, 256), Image.NEAREST)
        flach.alpha_composite(b, (i * 266, 0))
    flach.convert("RGB").save(os.path.join(ziel, "begleiter-skins.png"))


if __name__ == "__main__":
    z = bauen()
    for k, v in z.items():
        print("%-16s %3d Elemente" % (k, v))
    f = pruefen()
    for x in f:
        print("FEHLER", x)
    print("OK" if not f else "%d Fehler" % len(f))
    if "--bilder" in sys.argv:
        vorschau()
