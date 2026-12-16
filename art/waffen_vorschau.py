"""Kleiner Software-Renderer fuer die Vorschau. Liest das fertige Paket, prueft also auch die UVs."""
import json
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from waffen_kern import drehung, drehung_anzeige

HIER = os.path.dirname(os.path.abspath(__file__))
PAKET = os.path.join(HIER, "pack", "assets", "awakened")

ECK = {
    "west": ((0, 1, 0), (0, 1, 1), (0, 0, 0)), "east": ((1, 1, 1), (1, 1, 0), (1, 0, 1)),
    "down": ((0, 0, 1), (1, 0, 1), (0, 0, 0)), "up": ((0, 1, 0), (1, 1, 0), (0, 1, 1)),
    "north": ((1, 1, 0), (0, 1, 0), (1, 0, 0)), "south": ((0, 1, 1), (1, 1, 1), (0, 0, 1)),
}
NORM = {"west": (-1, 0, 0), "east": (1, 0, 0), "down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1)}
L0 = np.array([0.2, 1.0, -0.7]) / np.linalg.norm([0.2, 1.0, -0.7])
L1 = np.array([-0.2, 1.0, 0.7]) / np.linalg.norm([-0.2, 1.0, 0.7])
G0 = np.array([0.16, 0.17, 0.97])
G1 = np.array([-0.16, 0.97, 0.17])

_tex = {}
_mod = {}


def leeren():
    _tex.clear()
    _mod.clear()


def textur(ref, bild=0):
    ref = ref.split(":")[-1]
    if ref not in _tex:
        p = os.path.join(PAKET, "textures", ref + ".png")
        _tex[ref] = np.asarray(Image.open(p).convert("RGBA")).astype(np.float64)
    t = _tex[ref]
    w = t.shape[1]
    n = max(1, t.shape[0] // w)
    b = bild % n
    return t[b * w:(b + 1) * w]


def modell(ref):
    ref = ref.split(":")[-1]
    if ref in _mod:
        return _mod[ref]
    with open(os.path.join(PAKET, "models", ref + ".json"), encoding="utf-8") as f:
        m = json.load(f)
    if "parent" in m and m["parent"].startswith("awakened:"):
        e = modell(m["parent"])
        z = {"textures": {**e.get("textures", {}), **m.get("textures", {})}, "elements": m.get("elements", e.get("elements")),
             "display": {**e.get("display", {}), **m.get("display", {})}, "gui_light": m.get("gui_light", e.get("gui_light"))}
        m = z
    _mod[ref] = m
    return m


def waehle(id_, kontext="gui", benutzt=False, dauer=0, geladen=None):
    """Loest die Item-Definition fuer einen Zustand auf."""
    with open(os.path.join(PAKET, "items", "gear", id_ + ".json"), encoding="utf-8") as f:
        k = json.load(f)["model"]
    while True:
        t = k["type"].split(":")[-1]
        if t == "model":
            return k["model"]
        if t == "condition":
            k = k["on_true"] if benutzt else k["on_false"]
        elif t == "range_dispatch":
            z = k["fallback"]
            for e in k["entries"]:
                if dauer >= e["threshold"]:
                    z = e["model"]
            k = z
        elif t == "select":
            wert = kontext if k["property"].endswith("display_context") else geladen
            z = k["fallback"]
            for c in k["cases"]:
                w = c["when"] if isinstance(c["when"], list) else [c["when"]]
                if wert in w:
                    z = c["model"]
            k = z
        else:
            raise ValueError(t)


def vierecke(m, bild=0):
    """Alle Flaechen eines Modells: (p0, eu, ev, Normale gerastet, Textur, uv, Licht)."""
    tx = m.get("textures", {})
    aus = []
    for e in m["elements"]:
        a, b = np.array(e["from"], float), np.array(e["to"], float)
        r = e.get("rotation")
        Rm, o = np.eye(3), np.zeros(3)
        if r:
            o = np.array(r["origin"], float)
            if "axis" in r:
                Rm = drehung(**{r["axis"]: r["angle"]})
            else:
                Rm = drehung(r.get("x", 0), r.get("y", 0), r.get("z", 0))
        for name, f in e["faces"].items():
            c = [a + (b - a) * np.array(v) for v in ECK[name]]
            c = [Rm @ (p - o) + o for p in c]
            n = Rm @ np.array(NORM[name], float)
            i = int(np.abs(n).argmax())
            ns = np.zeros(3)
            ns[i] = np.sign(n[i])
            ref = f["texture"]
            while ref.startswith("#"):
                ref = tx[ref[1:]]
            aus.append((c[0], c[1] - c[0], c[2] - c[0], ns, textur(ref, bild), f["uv"], e.get("light_emission", 0)))
    return aus


class Buehne:
    def __init__(self, w, h, grund=(54, 57, 66)):
        self.w, self.h = w, h
        self.f = np.zeros((h, w, 3)) + np.array(grund, float)
        self.z = np.full((h, w), -1e18)

    def viereck(self, K, tex, uv, hell, zsign=1.0):
        """K: 3x3 Matrix [eu ev p0] in Bildkoordinaten (homogen)."""
        try:
            Ki = np.linalg.inv(K)
        except np.linalg.LinAlgError:
            return
        ecken = [K @ np.array(v, float) for v in ((0, 0, 1), (1, 0, 1), (0, 1, 1), (1, 1, 1))]
        if any(e[2] <= 1e-4 for e in ecken):
            return
        xs = [e[0] / e[2] for e in ecken]
        ys = [e[1] / e[2] for e in ecken]
        x0, x1 = max(0, int(math.floor(min(xs)))), min(self.w, int(math.ceil(max(xs))) + 1)
        y0, y1 = max(0, int(math.floor(min(ys)))), min(self.h, int(math.ceil(max(ys))) + 1)
        if x0 >= x1 or y0 >= y1:
            return
        yy, xx = np.mgrid[y0:y1, x0:x1]
        px, py = xx + 0.5, yy + 0.5
        q0 = Ki[0, 0] * px + Ki[0, 1] * py + Ki[0, 2]
        q1 = Ki[1, 0] * px + Ki[1, 1] * py + Ki[1, 2]
        q2 = Ki[2, 0] * px + Ki[2, 1] * py + Ki[2, 2]
        with np.errstate(divide="ignore", invalid="ignore"):
            a, b = q0 / q2, q1 / q2
        m = (a >= 0) & (a < 1) & (b >= 0) & (b < 1)
        if not m.any():
            return
        return a, b, q2, m, (slice(y0, y1), slice(x0, x1))

    def male(self, r, tex, uv, hell, tiefe):
        a, b, _, m, sl = r
        h, w = tex.shape[:2]
        u = (uv[0] + (uv[2] - uv[0]) * a) / 16 * w
        v = (uv[1] + (uv[3] - uv[1]) * b) / 16 * h
        ui = np.clip(np.nan_to_num(u), 0, w - 1).astype(int)
        vi = np.clip(np.nan_to_num(v), 0, h - 1).astype(int)
        t = tex[vi, ui]
        z = self.z[sl]
        m = m & (t[..., 3] > 25) & (tiefe > z)
        self.f[sl][m] = t[..., :3][m] * hell
        z[m] = tiefe[m]

    def ortho(self, quads, A, b, licht):
        """A (3x3), b: Modell nach Bild (x rechts, y unten, z zum Betrachter)."""
        for p0, eu, ev, ns, tex, uv, em in quads:
            P, U, V = A @ p0 + b, A @ eu, A @ ev
            n = np.cross(V, U)
            K = np.array([[U[0], V[0], P[0]], [U[1], V[1], P[1]], [0, 0, 1.0]])
            if U[0] * V[1] - U[1] * V[0] <= 0:
                continue
            r = self.viereck(K, tex, uv, 1)
            if r is None:
                continue
            tiefe = P[2] + U[2] * r[0] + V[2] * r[1]
            self.male(r, tex, uv, licht(ns), tiefe)

    def perspektive(self, quads, A, b, f, licht):
        """Modell nach Kamera (x rechts, y oben, z zum Betrachter), Brennweite f in Bildpunkten."""
        for p0, eu, ev, ns, tex, uv, em in quads:
            P, U, V = A @ p0 + b, A @ eu, A @ ev
            C = np.array([[f, 0, -self.w / 2], [0, -f, -self.h / 2], [0, 0, -1.0]])
            K = C @ np.column_stack([U, V, P])
            n = np.cross(V, U)
            if n @ (-(P + U / 2 + V / 2)) <= 0:
                continue
            r = self.viereck(K, tex, uv, 1)
            if r is None:
                continue
            self.male(r, tex, uv, licht(ns), r[2])

    def bild(self, klein=1):
        im = Image.fromarray(np.clip(self.f, 0, 255).astype(np.uint8))
        if klein > 1:
            im = im.resize((self.w // klein, self.h // klein), Image.BOX)
        return im


def anzeige(m, kontext):
    d = m.get("display", {}).get(kontext, {})
    return (np.array(d.get("rotation", (0, 0, 0)), float), np.array(d.get("translation", (0, 0, 0)), float),
            np.array(d.get("scale", (1, 1, 1)), float))


def matrix_anzeige(m, kontext, links=False):
    r, t, s = anzeige(m, kontext)
    if links:
        r = r * np.array([1, -1, -1])
        t = t * np.array([-1, 1, 1])
    A = drehung_anzeige(*r) @ np.diag(s)
    return A, t - A @ np.full(3, 8.0)


def mix(n, l0, l1):
    return min(1.0, (max(0, n @ l0) + max(0, n @ l1)) * 0.6 + 0.4)


def bild_gui(id_, px=200, ss=2, bild=0, **kw):
    m = modell(waehle(id_, "gui", **kw))
    b = Buehne(px * ss, px * ss)
    A, t = matrix_anzeige(m, "gui")
    k = px * ss / 16
    S = np.diag([k, -k, k])
    R = A / np.cbrt(abs(np.linalg.det(A)))
    vorn = m.get("gui_light", "side") == "front"
    l = (G0, G1) if vorn else (L0 * [1, 1, -1], L1 * [1, 1, -1])
    b.ortho(vierecke(m, bild), S @ A, S @ t + np.array([px * ss / 2, px * ss / 2, 0]), lambda n: mix(R @ n, *l))
    return b.bild(ss)


def _kastenfarbe(p0, p1, farbe):
    tex = np.zeros((1, 1, 4)) + np.array(list(farbe) + [255.0])
    e = {"from": p0, "to": p1}
    aus = []
    a, b = np.array(p0, float), np.array(p1, float)
    for name in ECK:
        c = [a + (b - a) * np.array(v) for v in ECK[name]]
        aus.append((c[0], c[1] - c[0], c[2] - c[0], np.array(NORM[name], float), tex, (0, 0, 16, 16), 0))
    return aus


def bild_dritte(id_, px=220, ss=2, benutzt=False, dauer=0, geladen=None, arm=None, gier=-35, nick=12, zoom=None, links=False):
    """Spielfigur mit Waffe in der Hand, schraeg von vorn."""
    kontext = "thirdperson_lefthand" if links else "thirdperson_righthand"
    m = modell(waehle(id_, kontext, benutzt=benutzt, dauer=dauer, geladen=geladen))
    b = Buehne(px * ss, px * ss, (92, 110, 128))
    zoom = zoom or px * ss / 52
    # Spielfigur im Modellraum (y nach unten, vorn ist -z)
    teile = []
    kopf = _kastenfarbe((-4, -8, -4), (4, 0, 4), (176, 136, 108))
    rumpf = _kastenfarbe((-4, 0, -2), (4, 12, 2), (70, 96, 140))
    bein1 = _kastenfarbe((-3.9, 12, -2), (0, 24, 2), (58, 58, 92))
    bein2 = _kastenfarbe((0, 12, -2), (3.9, 24, 2), (54, 54, 86))
    flip = np.diag([-1.0, -1.0, 1.0])
    Kam = drehung(x=nick) @ drehung(y=180 + gier)

    def zeig(quads, A, t, voll=True):
        S = np.diag([zoom, -zoom, zoom])
        G = S @ Kam @ flip
        mitte = G @ np.array([0, 8.0, 0])
        Rn = flip @ A / np.cbrt(abs(np.linalg.det(A)))
        # Spiegelung flip@A hat Determinante > 0, Umlaufsinn bleibt
        b.ortho(quads, G @ A, G @ t - mitte + np.array([px * ss / 2, px * ss / 2, 0]), lambda n: mix(Rn @ n, L0, L1))

    # die Figurkaesten sind im y-unten-Raum, flip hat det +1, also gleicher Umlaufsinn
    for q in (kopf, rumpf, bein1, bein2):
        zeig(q, np.eye(3), np.zeros(3))
    winkelr = arm if arm is not None else (-18, 0, 0)
    seite = 1 if links else -1
    Ra = drehung(*winkelr)
    pa = np.array([5.0 * seite, 2, 0])
    zeig(_kastenfarbe((-1 if links else -3, -2, -2), (3 if links else 1, 10, 2), (182, 142, 112)), Ra, pa)
    zeig(_kastenfarbe((-3 if links else -1, -2, -2), (1 if links else 3, 10, 2), (170, 132, 104)), np.eye(3), np.array([-5.0 * seite, 2, 0]))
    Ri = Ra @ drehung(x=-90) @ drehung(y=180)
    ti = pa + Ri @ np.array([-1.0 if links else 1.0, 2.0, -10.0])
    A, t = matrix_anzeige(m, kontext, links)
    zeig(vierecke(m), Ri @ A, Ri @ t + ti)
    return b.bild(ss)


def bild_erste(id_, px=220, ss=2, benutzt=False, dauer=0, geladen=None, links=False):
    """Blick aus den Augen (Sichtfeld 70 Grad)."""
    kontext = "firstperson_lefthand" if links else "firstperson_righthand"
    m = modell(waehle(id_, kontext, benutzt=benutzt, dauer=dauer, geladen=geladen))
    w, h = int(px * 1.78) * ss, px * ss
    b = Buehne(w, h, (120, 150, 176))
    f = h / 2 / math.tan(math.radians(35))
    A, t = matrix_anzeige(m, kontext, links)
    p = np.array([0.56 * (-1 if links else 1), -0.52, -0.72]) * 16
    Rn = A / np.cbrt(abs(np.linalg.det(A)))
    b.perspektive(vierecke(m), A, t + p, f, lambda n: mix(Rn @ n, L0, L1))
    return b.bild(ss)


def schrift(g=13):
    for n in ("segoeui.ttf", "arial.ttf"):
        try:
            return ImageFont.truetype(n, g)
        except OSError:
            pass
    return ImageFont.load_default()


def bogen(eintraege, pfad, spalten=6, zelle=(200, 200)):
    """Kontaktbogen: Liste aus (Bild, Beschriftung)."""
    zw, zh = zelle
    zeilen = (len(eintraege) + spalten - 1) // spalten
    W = Image.new("RGB", (spalten * zw, zeilen * (zh + 20)), (30, 32, 38))
    d = ImageDraw.Draw(W)
    s = schrift(13)
    for i, (im, text) in enumerate(eintraege):
        x, y = (i % spalten) * zw, (i // spalten) * (zh + 20)
        W.paste(im, (x + (zw - im.width) // 2, y))
        d.text((x + 4, y + zh + 1), text, fill=(222, 222, 230), font=s)
    os.makedirs(os.path.dirname(pfad), exist_ok=True)
    W.save(pfad)
    return pfad
