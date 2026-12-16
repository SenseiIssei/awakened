# -*- coding: utf-8 -*-
"""Fluegel fuer den Flugmodus: Drachenfluegel (Drachenkaiser) und Lichtschwingen.

Je Art zwei Item-Modelle, links und rechts, fuer je eine item_display am Ruecken.
Vertrag mit dem Java-Code:
  - Anzeige fixed ohne eigene Verschiebung, Drehung oder Skalierung (der Code setzt alles selbst).
  - Fluegelansatz (Schulter, Drehpunkt) genau bei (8, 8, 8), der Modellmitte.
  - rechter Fluegel nach +x bis 32, linker nach -x bis -16, nach oben bis y 32, leicht nach hinten (+z).
  - Vorderseite des Spielers ist -z.
Gebaut wird nur der rechte Fluegel. Der linke ist sein exaktes Spiegelbild (x wird zu 16 - x) und
benutzt dieselben Texturen.

Haut und Federn sind duenne Platten mit ausgestanzter Textur (Alpha 0 oder 255), Vorder- und
Rueckseite zeigen dasselbe Bild an derselben Stelle. Knochen, Krallen und Juwelen sind gedrehte Kaesten.

Aufruf: python -I art/fluegel.py           Modelle und Texturen schreiben
        python -I art/fluegel.py --bilder  dazu den Kontaktbogen zeichnen
"""
import itertools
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

from ruestung_modell import matrix_winkel, rot_matrix  # noqa: E402

NS = "awakened"
WURZEL = os.path.join(HIER, "pack", "assets", NS)
UNTEN, OBEN = -16.0, 32.0
SEITE = 64
MITTE = np.array((8.0, 8.0, 8.0))

# Ecken je Flaeche in der Reihenfolge, in der Minecraft die UV verteilt: (u0,v0) (u0,v1) (u1,v1) (u1,v0)
ECK = {
    "down": [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)],
    "up": [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)],
    "north": [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)],
    "south": [(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)],
    "west": [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)],
    "east": [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)],
}
RICHT = {"down": (1, -1), "up": (1, 1), "north": (2, -1), "south": (2, 1), "west": (0, -1), "east": (0, 1)}


def _drehungen():
    out = []
    for p in itertools.permutations(range(3)):
        for s in itertools.product((1, -1), repeat=3):
            P = np.zeros((3, 3))
            for i in range(3):
                P[p[i], i] = s[i]
            if np.linalg.det(P) > 0:
                out.append(P)
    out.sort(key=lambda P: -np.trace(P))
    return out


DREH = _drehungen()


def einh(v):
    v = np.asarray(v, float)
    return v / np.linalg.norm(v)


def farbe(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float) / 255


def rampe(pal, t):
    """Fuenf Farbstufen, t zwischen 0 und 1 (auch als Feld)."""
    p = np.array([farbe(h) for h in pal])
    t = np.clip(np.asarray(t, float), 0, 1) * (len(p) - 1)
    i = np.clip(np.floor(t).astype(int), 0, len(p) - 2)
    f = (t - i)[..., None]
    return p[i] * (1 - f) + p[i + 1] * f


def rauschen(w, h, saat, stufen=(4, 8)):
    r = np.random.default_rng(saat)
    out = np.zeros((h, w))
    for k, s in enumerate(stufen):
        g = r.random((h // s + 2, w // s + 2))
        g = np.kron(g, np.ones((s, s)))[:h, :w]
        out += g / (k + 1)
    return (out - out.mean()) / (out.std() + 1e-9)


def rgba(rgb, a=None):
    h, w = rgb.shape[:2]
    out = np.ones((h, w, 4))
    out[..., :3] = np.clip(rgb, 0, 1)
    if a is not None:
        out[..., 3] = a
    return out


def u8(a):
    return np.clip(np.rint(a * 255), 0, 255).astype(np.uint8)


def in_poly(x, y, poly):
    """Gerade-ungerade-Regel, vektorisiert."""
    inn = np.zeros(np.shape(x), bool)
    n = len(poly)
    for i in range(n):
        x0, y0 = poly[i]
        x1, y1 = poly[(i + 1) % n]
        if y0 == y1:
            continue
        k = ((y0 > y) != (y1 > y))
        xs = x0 + (y - y0) * (x1 - x0) / (y1 - y0)
        inn ^= k & (x < xs)
    return inn


def abstand_linie(x, y, pts):
    """Kleinster Abstand der Punkte (x, y) zu einem Linienzug."""
    d = np.full(np.shape(x), 1e9)
    for (x0, y0), (x1, y1) in zip(pts[:-1], pts[1:]):
        dx, dy = x1 - x0, y1 - y0
        L = dx * dx + dy * dy
        t = np.clip(((x - x0) * dx + (y - y0) * dy) / (L + 1e-12), 0, 1)
        d = np.minimum(d, np.hypot(x - (x0 + t * dx), y - (y0 + t * dy)))
    return d


def bezier(a, k, b, n=10):
    a, k, b = map(np.asarray, (a, k, b))
    t = np.linspace(0, 1, n)[:, None]
    return list(map(tuple, (1 - t) ** 2 * a + 2 * (1 - t) * t * k + t * t * b))


def lerp(a, b, t):
    return tuple(np.asarray(a, float) + (np.asarray(b, float) - np.asarray(a, float)) * t)


def drehe2(v, grad):
    c, s = math.cos(math.radians(grad)), math.sin(math.radians(grad))
    return np.array((c * v[0] - s * v[1], s * v[0] + c * v[1]))


# ---------------------------------------------------------------- Ebenen

class Ebene:
    """Affine Abbildung Fluegelflaeche (u, v) -> Modellraum (relativ zur Schulter), durch drei Punkte."""

    def __init__(self, p2, p3):
        a2, b2, c2 = (np.asarray(p, float) for p in p2)
        a3, b3, c3 = (np.asarray(p, float) for p in p3)
        self.o2, self.o3 = a2, a3
        M2 = np.column_stack((b2 - a2, c2 - a2))
        M3 = np.column_stack((b3 - a3, c3 - a3))
        self.L = M3 @ np.linalg.inv(M2)
        self.Lp = np.linalg.pinv(self.L)
        n = einh(np.cross(self.L[:, 0], self.L[:, 1]))
        self.n = n if n[2] >= 0 else -n

    def zu3(self, q):
        return self.o3 + self.L @ (np.asarray(q, float) - self.o2)

    def zu2(self, X):
        return (np.asarray(X) - self.o3) @ self.Lp.T + self.o2


# ---------------------------------------------------------------- Texturen

class Texturen:
    def __init__(self, praefix):
        self.praefix = praefix
        self.dateien = {}   # name -> (bild, mcmeta oder None)
        self.seiten = []
        self._regal = None

    def neu(self, name, bild, meta=None):
        self.dateien[name] = (bild, meta)
        return name

    def ref(self, name):
        return "%s:item/fx/%s" % (NS, name)

    def breite(self, name):
        return self.dateien[name][0].shape[1]

    def packen(self, kacheln):
        """Regalpacker auf 64er Seiten mit einem Pixel Luft. Gibt je Kachel (seite, x, y)."""
        ordnung = sorted(range(len(kacheln)), key=lambda i: (-kacheln[i].shape[0], -kacheln[i].shape[1]))
        orte = [None] * len(kacheln)
        seiten = []
        for i in ordnung:
            h, w = kacheln[i].shape[:2]
            assert w <= SEITE and h <= SEITE, (w, h)
            platz = None
            for si, s in enumerate(seiten):
                for r in s["regale"]:
                    if r["h"] >= h and r["x"] + w <= SEITE:
                        platz = (si, r["x"], r["y"])
                        r["x"] += w + 1
                        break
                if platz:
                    break
                if s["frei"] + h <= SEITE:
                    s["regale"].append({"y": s["frei"], "h": h, "x": w + 1})
                    platz = (si, 0, s["frei"])
                    s["frei"] += h + 1
                    break
            if platz is None:
                seiten.append({"regale": [{"y": 0, "h": h, "x": w + 1}], "frei": h + 1})
                platz = (len(seiten) - 1, 0, 0)
            orte[i] = platz
        namen = []
        for si in range(len(seiten)):
            bild = np.zeros((SEITE, SEITE, 4))
            for i, (s, x, y) in enumerate(orte):
                if s == si:
                    h, w = kacheln[i].shape[:2]
                    bild[y:y + h, x:x + w] = kacheln[i]
            namen.append(self.neu("%s_%d" % (self.praefix, si), bild))
        return orte, namen

    def schreiben(self, ziel):
        for name, (bild, meta) in self.dateien.items():
            Image.fromarray(u8(bild), "RGBA").save(os.path.join(ziel, name + ".png"))
            if meta:
                json.dump(meta, open(os.path.join(ziel, name + ".png.mcmeta"), "w"), indent=1)


def animiert(einzel, faktoren, frametime):
    """Bildfolge untereinander, jede Stufe mit eigener Helligkeit (Leuchten pulsiert)."""
    bilder = [einzel(f) for f in faktoren]
    return np.concatenate(bilder, axis=0), {"animation": {"interpolate": True, "frametime": frametime}}


PULS = (1.0, 0.6, 0.9, 0.52, 0.42, 0.38, 0.38, 0.42)   # Herzschlag: zweimal kurz, dann Ruhe


# ---------------------------------------------------------------- Modellbau

class Bau:
    def __init__(self, tex, saat):
        self.tex = tex
        self.el = []
        self.rng = np.random.default_rng(saat)
        self.platten = []   # (c, A, h, bild, licht, shade)

    def _element(self, c, A, h, flaechen, licht=0, shade=True):
        """c, A, h: Mitte (Schulter = 0), Achsen als Spalten, halbe Masse. flaechen(R, hl, c) -> faces oder None."""
        cw = np.asarray(c, float) + MITTE
        for P in DREH:
            R = A @ P
            hl = np.abs(P.T) @ np.asarray(h, float)
            lo, hi = cw - hl, cw + hl
            if lo.min() < UNTEN + 1e-4 or hi.max() > OBEN - 1e-4:
                continue
            faces = flaechen(R, hl, cw)
            if faces is None:
                continue
            e = {"from": [round(float(v), 4) for v in lo], "to": [round(float(v), 4) for v in hi]}
            if not np.allclose(R, np.eye(3), atol=1e-9):
                wx, wy, wz = matrix_winkel(R)
                assert np.allclose(rot_matrix(wx, wy, wz), R, atol=1e-6)
                e["rotation"] = {"origin": [round(float(v), 4) for v in cw], "x": round(wx, 4), "y": round(wy, 4), "z": round(wz, 4)}
            if not shade:
                e["shade"] = False
            if licht:
                e["light_emission"] = int(licht)
            e["faces"] = faces
            self.el.append(e)
            return e
        raise ValueError("Element passt nicht in -16..32: %s %s" % (cw, h))

    @staticmethod
    def _ecken(R, hl, cw, name):
        return [cw + R @ ((np.array(b) * 2 - 1) * hl) for b in ECK[name]]

    def kasten(self, c, A, h, tex, licht=0, shade=None, voll=False, nur=None):
        """Kasten mit gekachelter Textur (Dichte etwa 3 Pixel je Einheit). voll: ganze Textur je Flaeche."""
        k = 3.0 * 16 / self.tex.breite(tex)
        ref = "#" + tex

        def fl(R, hl, cw):
            out = {}
            for name in ECK:
                ax, sg = RICHT[name]
                if nur is not None and not any(np.allclose(R[:, ax] * sg, s * A[:, i]) for i, s in nur):
                    continue
                q = self._ecken(R, hl, cw, name)
                if voll:
                    out[name] = {"uv": [0, 0, 16, 16], "texture": ref}
                    continue
                w = min(16.0, np.linalg.norm(q[3] - q[0]) * k)
                hh = min(16.0, np.linalg.norm(q[1] - q[0]) * k)
                u0 = round(float(self.rng.uniform(0, 16 - w)), 2)
                v0 = round(float(self.rng.uniform(0, 16 - hh)), 2)
                out[name] = {"uv": [u0, v0, round(u0 + w, 2), round(v0 + hh, 2)], "texture": ref}
            return out
        return self._element(c, A, h, fl, licht, shade if shade is not None else not licht)

    def platte(self, c, A, h, tex, rect, licht=0, shade=True):
        """Duenne Platte, nur Vorder- und Rueckseite. rect = (u0, v0, u1, v1) in UV der Textur:
        u laeuft entlang A[:,0], v gegen A[:,1] (oben im Bild = +A[:,1])."""
        ref = "#" + tex
        c = np.asarray(c, float)
        cw0 = c + MITTE
        e1, e2 = A[:, 0], A[:, 1]
        ha, hb = h[0], h[1]
        U0, V0, U1, V1 = rect

        def abb(X):
            a = (X - cw0) @ e1
            b = (X - cw0) @ e2
            return (U0 + (a + ha) / (2 * ha) * (U1 - U0), V0 + (hb - b) / (2 * hb) * (V1 - V0))

        def fl(R, hl, cw):
            out = {}
            for name in ECK:
                ax, sg = RICHT[name]
                nw = R[:, ax] * sg
                if abs(abs(nw @ A[:, 2]) - 1) > 1e-6:
                    continue
                q = self._ecken(R, hl, cw, name)
                uv = [abb(p) for p in q]
                if abs(uv[0][0] - uv[1][0]) > 1e-4 or abs(uv[0][1] - uv[3][1]) > 1e-4:
                    return None
                out[name] = {"uv": [round(float(uv[0][0]), 4), round(float(uv[0][1]), 4), round(float(uv[2][0]), 4), round(float(uv[2][1]), 4)], "texture": ref}
            return out
        return self._element(c, A, h, fl, licht, shade)

    # Formen -------------------------------------------------------

    @staticmethod
    def achsen(e1, n):
        e1 = einh(e1)
        e2 = einh(np.cross(n, e1))
        return np.column_stack((e1, e2, np.cross(e1, e2)))

    def stab(self, p0, p1, b, d, tex, n, licht=0, rund=True, ueber=0.0):
        """Knochen von p0 nach p1, b breit in der Ebene, d dick quer dazu. rund: zweiter Kasten um 45 Grad."""
        p0, p1 = np.asarray(p0, float), np.asarray(p1, float)
        L = np.linalg.norm(p1 - p0) + 2 * ueber
        A = self.achsen(p1 - p0, n)
        c = (p0 + p1) / 2
        self.kasten(c, A, (L / 2, b / 2, d / 2), tex, licht)
        if rund:
            e1, e2, e3 = A[:, 0], A[:, 1], A[:, 2]
            B = np.column_stack((e1, (e2 + e3) / math.sqrt(2), (e3 - e2) / math.sqrt(2)))
            s = (b + d) / 2 * 0.40
            self.kasten(c, B, (L / 2 * 0.96, s, s), tex, licht)

    def klotz(self, c, groesse, tex, n, winkel=45.0, licht=0, voll=False, achse=(1, 0, 0)):
        """Kasten in der Fluegelebene, um winkel gedreht (Juwelen, Fassungen)."""
        A = self.achsen(achse, n)
        e1, e2 = A[:, 0], A[:, 1]
        c1, s1 = math.cos(math.radians(winkel)), math.sin(math.radians(winkel))
        A = np.column_stack((c1 * e1 + s1 * e2, -s1 * e1 + c1 * e2, A[:, 2]))
        return self.kasten(c, A, np.asarray(groesse, float) / 2, tex, licht, voll=voll)

    def dorn(self, p0, richtung, laenge, breite, texe, n, kruemmung=0.0, stufen=3, licht=0):
        """Kralle oder Stachel: Stufen werden schmaler und biegen um kruemmung Grad je Stufe (in der Ebene)."""
        p = np.asarray(p0, float)
        r = einh(richtung)
        for i in range(stufen):
            f = 1 - i / stufen
            l = laenge / stufen * (1.25 if i == 0 else 1.0)
            q = p + r * l
            self.stab(p, q, breite * f, breite * f * 0.85, texe[min(i, len(texe) - 1)], n, licht=licht, rund=False, ueber=0.12)
            p = q - r * 0.12
            ax = einh(np.cross(n, r))
            r = einh(r * math.cos(math.radians(kruemmung)) + ax * math.sin(math.radians(kruemmung)))
        return p

    # Haut -------------------------------------------------------

    def haut(self, poly, ebene, muster, dichte=3.0, dicke=0.1, licht=0):
        """Flaeche als Vieleck in (u, v), in Kacheln bis 64 Pixel zerlegt und auf Platten gelegt."""
        n = ebene.n
        P3 = np.array([ebene.zu3(q) for q in poly])
        o = P3[0]
        ex0 = einh(np.array((1.0, 0, 0)) - n * n[0])
        ey0 = np.cross(n, ex0)
        best = None
        for k in range(36):
            th = math.radians(k * 5)
            e1 = math.cos(th) * ex0 + math.sin(th) * ey0
            e2 = np.cross(n, e1)
            a, b = (P3 - o) @ e1, (P3 - o) @ e2
            fl = (a.max() - a.min()) * (b.max() - b.min())
            if best is None or fl < best[0]:
                best = (fl, e1, e2, a.min(), a.max(), b.min(), b.max())
        _, e1, e2, a0, a1, b0, b1 = best
        W = int(math.ceil((a1 - a0) * dichte)) + 2
        H = int(math.ceil((b1 - b0) * dichte)) + 2
        a0 -= 1 / dichte
        b1 += 1 / dichte
        ii, jj = np.meshgrid(np.arange(W) + 0.5, np.arange(H) + 0.5)
        A_ = a0 + ii / dichte
        B_ = b1 - jj / dichte
        X = o + A_[..., None] * e1 + B_[..., None] * e2
        uv = ebene.zu2(X)
        u, v = uv[..., 0], uv[..., 1]
        maske = in_poly(u, v, poly)
        bild = muster(u, v)
        bild[..., 3] = np.where(maske, bild[..., 3], 0)
        bild[..., 3] = np.where(bild[..., 3] > 0.5, 1.0, 0.0)
        nx, ny = int(math.ceil(W / SEITE)), int(math.ceil(H / SEITE))
        Ax = np.column_stack((e1, e2, n))
        for ty in range(ny):
            for tx in range(nx):
                x0, x1 = tx * W // nx, (tx + 1) * W // nx
                y0, y1 = ty * H // ny, (ty + 1) * H // ny
                sub = bild[y0:y1, x0:x1]
                al = sub[..., 3] > 0
                if not al.any():
                    continue
                ys, xs = np.where(al)
                x0b, x1b = x0 + xs.min(), x0 + xs.max() + 1
                y0b, y1b = y0 + ys.min(), y0 + ys.max() + 1
                kach = bild[y0b:y1b, x0b:x1b].copy()
                am, bm = a0 + (x0b + x1b) / 2 / dichte, b1 - (y0b + y1b) / 2 / dichte
                c = o + am * e1 + bm * e2
                h = ((x1b - x0b) / 2 / dichte, (y1b - y0b) / 2 / dichte, dicke / 2)
                self.platten.append((c, Ax, h, kach, licht))

    def platten_setzen(self):
        if not self.platten:
            return
        orte, namen = self.tex.packen([p[3] for p in self.platten])
        for (c, A, h, kach, licht), (s, x, y) in zip(self.platten, orte):
            hh, ww = kach.shape[:2]
            self.platte(c, A, h, namen[s], (x / 4, y / 4, (x + ww) / 4, (y + hh) / 4), licht=licht)
        self.platten = []


# ---------------------------------------------------------------- Ausgabe

def modell_json(bau, texnamen):
    tex = {k: bau.tex.ref(k) for k in texnamen}
    tex["particle"] = bau.tex.ref(texnamen[0])
    return {
        "gui_light": "front",
        "textures": tex,
        "display": {
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
            "gui": {"rotation": [20, 200, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.2, 0.2, 0.2]},
        },
        "elements": bau.el,
    }


def spiegeln(e):
    """Element an der Ebene x = 8 spiegeln (rechter Fluegel -> linker)."""
    f = {}
    lo, hi = e["from"], e["to"]
    f["from"] = [round(16 - hi[0], 4), lo[1], lo[2]]
    f["to"] = [round(16 - lo[0], 4), hi[1], hi[2]]
    if "rotation" in e:
        r = dict(e["rotation"])
        r["origin"] = [round(16 - r["origin"][0], 4), r["origin"][1], r["origin"][2]]
        if "axis" in r:
            if r["axis"] in "yz":
                r["angle"] = -r["angle"]
        else:
            r["y"], r["z"] = -r["y"], -r["z"]
        f["rotation"] = r
    for k in ("shade", "light_emission"):
        if k in e:
            f[k] = e[k]
    tausch = {"east": "west", "west": "east"}
    faces = {}
    for name, fc in e["faces"].items():
        u0, v0, u1, v1 = fc["uv"]
        faces[tausch.get(name, name)] = dict(fc, uv=[u1, v0, u0, v1])
    f["faces"] = faces
    return f


def schreiben(name, modell):
    md = os.path.join(WURZEL, "models", "fx")
    idd = os.path.join(WURZEL, "items", "fx")
    os.makedirs(md, exist_ok=True)
    os.makedirs(idd, exist_ok=True)
    links = dict(modell, elements=[spiegeln(e) for e in modell["elements"]])
    for seite, m in (("r", modell), ("l", links)):
        n = "%s_%s" % (name, seite)
        json.dump(m, open(os.path.join(md, n + ".json"), "w"), separators=(",", ":"))
        json.dump({"model": {"type": "minecraft:model", "model": "%s:fx/%s" % (NS, n)}}, open(os.path.join(idd, n + ".json"), "w"))


# ---------------------------------------------------------------- Drachenfluegel

DR = ("#260306", "#560910", "#9a111b", "#d4242a", "#ff6a55")
DS = ("#060203", "#120508", "#22090e", "#371016", "#521a20")
GO = ("#4a2c06", "#8f5e10", "#d39a1c", "#ffd24a", "#fff3b0")
JW = ("#003d14", "#008a2c", "#22e05a", "#9effa8", "#f4fff4")
AD = ("#3a0206", "#9a0c16", "#ff2a22", "#ff8a4a", "#ffe2b0")
KL = ("#3a2408", "#7a5418", "#c9a050", "#f0dca0", "#fffaf0")


def tex_drache(T):
    w = 32
    y, x = np.mgrid[0:w, 0:w] + 0.5
    # Knochen: dunkle Schuppenplatten mit rotem Saum
    sy, sx = 5.0, 6.0
    row = np.floor(y / sy)
    xo = x + (row % 2) * sx / 2
    fx = (xo % sx) / sx * 2 - 1
    fy = (y % sy) / sy
    t = 0.62 - 0.45 * fy + 0.12 * (1 - np.abs(fx)) + 0.05 * rauschen(w, w, 11)
    rand = (fy > 0.78) | (np.abs(fx) > 0.86)
    rgb = rampe(DS, t * 1.15)
    rgb = np.where((fy < 0.25)[..., None] & ~rand[..., None], rampe(DR, 0.35 + 0.2 * (1 - np.abs(fx)))[...], rgb)
    rgb = np.where(rand[..., None], farbe(DS[0]), rgb)
    T.neu("drachen_knochen", rgba(rgb))
    # Gold mit Kante
    g = 16
    y, x = np.mgrid[0:g, 0:g] + 0.5
    t = 0.55 + 0.25 * np.sin(x * 0.9 + y * 0.4) * 0.5 + 0.08 * rauschen(g, g, 12, (2, 4)) - 0.15 * (y / g)
    T.neu("drachen_gold", rgba(rampe(GO, t + 0.1)))
    # Kralle: Elfenbein mit Goldadern
    t = 0.55 + 0.25 * (1 - y / g) + 0.1 * rauschen(g, g, 13, (2, 4))
    T.neu("drachen_klaue", rgba(rampe(KL, t)))
    # Juwel: Facetten, pulsiert
    r = np.hypot(x - 8, y - 8) / 8
    fac = (np.abs(x - 8) + np.abs(y - 8)) / 8
    hl = np.exp(-((x - 5.5) ** 2 + (y - 5.0) ** 2) / 5.0)

    def juwel(f):
        t = 0.95 - 0.55 * fac + 0.12 * ((np.floor(x / 4) + np.floor(y / 4)) % 2) + 0.5 * hl
        t = t * (0.55 + 0.45 * f) + 0.1 * f
        rgb = rampe(JW, t)
        rgb = np.where((fac > 1.25)[..., None], rampe(JW, 0.25 + 0.25 * f), rgb)
        return rgba(rgb)
    T.neu("drachen_juwel", *animiert(juwel, PULS, 3))

    # Ader: gluehender Kern, im Takt
    def ader(f):
        q = np.abs(y - 8) / 8
        t = 0.78 - 0.5 * q + 0.06 * rauschen(g, g, 14, (2, 4))
        t = t * (0.45 + 0.55 * f) + 0.12 * f
        return rgba(rampe(AD, t))
    T.neu("drachen_ader", *animiert(ader, PULS, 3))


def drachen_fluegel():
    T = Texturen("drachen_haut")
    tex_drache(T)
    B = Bau(T, 7)
    # Entwurf (u nach aussen, v nach oben, z nach hinten), Schulter = 0
    P = dict(S=(0, 0), E=(6.0, 8.0), W=(9.0, 19.0), T1=(19.5, 25.5), T2=(24.0, 15.0), T3=(22.5, 3.0),
             T4=(15.5, -6.5), B=(1.0, -6.5), D=(6.6, 23.2))
    Z = dict(S=0.0, W=2.8, T1=7.4, T2=4.2, T3=6.8, T4=3.2, D=3.8)
    # Krallen laufen ueber die Spitzen hinaus: Platz pruefen und alles einheitlich skalieren
    ende = []
    for t in ("T1", "T2", "T3", "T4"):
        d = einh(np.subtract(P[t], P["W"]))
        ende.append(np.add(P[t], d * 3.4))
    ende.append(np.add(P["D"], einh(np.subtract(P["D"], P["W"])) * 3.0))
    umax = max(max(p[0] for p in ende), max(p[0] for p in P.values()))
    vmax = max(max(p[1] for p in ende), max(p[1] for p in P.values()))
    s = min(1.0, 22.6 / umax, 22.6 / vmax)
    P = {k: (v[0] * s, v[1] * s) for k, v in P.items()}
    Z = {k: v * s for k, v in Z.items()}

    def p3(k):
        return np.array((P[k][0], P[k][1], Z[k]))

    # Innenfeld (Arm bis Koerper) liegt in der Ebene durch S, W, T4; daraus folgen E und B
    eD = Ebene((P["S"], P["W"], P["T4"]), (p3("S"), p3("W"), p3("T4")))
    for k in ("E", "B"):
        Z[k] = float(eD.zu3(P[k])[2])
    S3, E3, W3, B3, D3 = (p3(k) for k in ("S", "E", "W", "B", "D"))
    TT = [p3("T%d" % i) for i in range(1, 5)]
    T2d = [P["T%d" % i] for i in range(1, 5)]
    W2 = np.array(P["W"])

    def bucht(a, b, tief=0.55):
        a, b = np.asarray(a), np.asarray(b)
        m = (a + b) / 2
        ch = np.linalg.norm(b - a)
        k = m + einh(W2 - m) * ch * tief
        return bezier(a, k, b, 14)

    # Freie Kanten (Buchten zwischen den Fingerspitzen, unten zurueck zum Koerper)
    frei = [bucht(T2d[i], T2d[i + 1], 0.52 + 0.05 * i) for i in range(3)]
    frei.append(bucht(T2d[3], P["B"], 0.42))
    mS, mW = np.array(P["S"]), W2
    perp = drehe2(einh(mW - mS), 90)
    vorder = bezier(mS, (mS + mW) / 2 + perp * 1.6 * s, mW, 10)
    # Knochen in 2D (fuer Schatten auf der Haut)
    knochen2 = [[P["S"], P["E"], P["W"]]] + [[P["W"], t] for t in T2d] + [[P["W"], P["D"]]]

    # Adern: je Feld zwei Hauptadern (leuchtend) und feine Seitenadern (nur gemalt)
    felder = [(W2, T2d[0], T2d[1], frei[0]), (W2, T2d[1], T2d[2], frei[1]), (W2, T2d[2], T2d[3], frei[2])]
    haupt, fein = [], []
    for wurzel, ta, tb, kante in felder:
        for tt in (0.33, 0.68):
            ziel = np.array(kante[int(round(tt * (len(kante) - 1)))])
            start = wurzel + (np.asarray(ta) - wurzel) * (0.16 + 0.1 * tt) + (np.asarray(tb) - wurzel) * (0.16 + 0.1 * (1 - tt))
            ziel = ziel + einh(wurzel - ziel) * 1.0 * s
            mitte = (start + ziel) / 2 + drehe2(einh(ziel - start), 90) * 0.7 * s * (1 if tt < 0.5 else -1)
            haupt.append([tuple(start), tuple(mitte), tuple(ziel)])
    # Innenfeld: zwei Adern vom Arm zur unteren Bucht
    for ta, tt in ((0.55, 0.3), (0.85, 0.68)):
        start = np.array(lerp(P["E"], P["W"], ta - 0.45)) + np.array((0.9, -0.6)) * s
        ziel = np.array(frei[3][int(round(tt * (len(frei[3]) - 1)))])
        ziel = ziel + einh(start - ziel) * 1.0 * s
        mitte = (start + ziel) / 2 + drehe2(einh(ziel - start), -90) * 0.6 * s
        haupt.append([tuple(start), tuple(mitte), tuple(ziel)])
    r = np.random.default_rng(21)
    for h in haupt:
        a, m, z = map(np.asarray, h)
        for tt in (0.35, 0.62, 0.85):
            seg = (m - a) if tt < 0.5 else (z - m)
            q = a + (m - a) * (tt / 0.5) if tt < 0.5 else m + (z - m) * ((tt - 0.5) / 0.5)
            for sg in (-1, 1):
                d = drehe2(einh(seg), sg * (30 + r.uniform(-8, 8)))
                L = (1.6 + r.uniform(0, 1.6)) * s
                e = q + d * L
                fein.append([tuple(q), tuple(e)])
                d2 = drehe2(d, -sg * 25)
                fein.append([tuple(e - d * 0.4 * L), tuple(e - d * 0.4 * L + d2 * L * 0.55)])

    def muster(u, v):
        hh, ww = u.shape
        dk = np.full(u.shape, 1e9)
        for k in knochen2:
            dk = np.minimum(dk, abstand_linie(u, v, k))
        df = np.full(u.shape, 1e9)
        for k in frei + [vorder]:
            df = np.minimum(df, abstand_linie(u, v, k))
        dh = np.full(u.shape, 1e9)
        for k in haupt:
            dh = np.minimum(dh, abstand_linie(u, v, k))
        dfe = np.full(u.shape, 1e9)
        for k in fein:
            dfe = np.minimum(dfe, abstand_linie(u, v, k))
        rw = np.hypot(u - W2[0], v - W2[1]) / (16 * s)
        t = 0.38 + 0.08 * np.clip(rw, 0, 1.2) + 0.12 * np.clip(dk / (4.5 * s), 0, 1) - 0.16 * np.clip(1 - dk / (1.8 * s), 0, 1)
        t -= 0.08 * np.clip(1 - np.abs(df - 1.6 * s) / (0.7 * s), 0, 1)
        # Schuppen in versetzten Reihen
        sy, sx = 1.25 * s, 1.5 * s
        row = np.floor(v / sy)
        uo = u + (row % 2) * sx / 2
        fx = (uo % sx) / sx * 2 - 1
        fy = 1 - (v % sy) / sy
        t += 0.07 - 0.13 * fy + 0.04 * (1 - np.abs(fx))
        t = np.where((fy > 0.82) | (np.abs(fx) > 0.88), t - 0.09, t)
        n = rauschen(ww, hh, int(abs(u[0, 0] * 1000)) % 9999, (2, 5))
        t += 0.025 * n
        # Adern
        t = np.where(dfe < 0.3 * s + 0.05, np.minimum(t, 0.17), t)
        t = np.where(dh < 0.42, 0.12, t)
        t = np.where(dh < 0.18, 0.2, t)
        # Saum
        t = np.where(df < 0.85, np.maximum(t, 0.68), t)
        t = np.where(df < 0.45, 0.1, t)
        return rgba(rampe(DR, t))

    # Haut: drei Felder zwischen den Fingern, das Innenfeld, das Vorderfeld vor dem Arm
    for i in range(3):
        poly = [tuple(W2)] + frei[i]
        e = Ebene((P["W"], T2d[i], T2d[i + 1]), (W3, TT[i], TT[i + 1]))
        B.haut(poly, e, muster)
    poly = [tuple(W2), T2d[3]] + frei[3][1:] + [P["S"], P["E"]]
    B.haut(poly, eD, muster)
    poly = vorder + [P["E"]]
    B.haut(poly, eD, muster)
    B.platten_setzen()

    nG = eD.n
    # Arm: Oberarm und Unterarm
    B.stab(S3, E3, 2.1, 1.9, "drachen_knochen", nG, ueber=0.4)
    B.stab(E3, W3, 1.75, 1.6, "drachen_knochen", nG, ueber=0.4)
    # Finger mit Knoechel in der Mitte, Krallen an den Spitzen
    breiten = (1.45, 1.3, 1.15, 1.0)
    ebenen = [Ebene((P["W"], T2d[0], T2d[1]), (W3, TT[0], TT[1]))] + \
             [Ebene((P["W"], T2d[i], T2d[i + 1]), (W3, TT[i], TT[i + 1])) for i in range(3)]
    for i, T3 in enumerate(TT):
        d = einh(T3 - W3)
        start = W3 + d * 0.9
        K = W3 + (T3 - W3) * 0.48
        nf = einh(ebenen[i].n + ebenen[min(i + 1, 3)].n) if i < 3 else einh(ebenen[3].n + nG)
        b = breiten[i]
        B.stab(start, K, b, b * 0.9, "drachen_knochen", nf, ueber=0.2)
        B.stab(K, T3, b * 0.72, b * 0.66, "drachen_knochen", nf, ueber=0.2, rund=False)
        B.klotz(K, (1.35, 1.35, 1.4), "drachen_gold", nf, 45, achse=d)
        B.klotz(K, (0.75, 0.75, 1.8), "drachen_juwel", nf, 45, licht=15, voll=True, achse=d)
        B.klotz(T3, (1.0, 1.0, 1.0), "drachen_gold", nf, 45, achse=d)
        B.dorn(T3 + d * 0.3, d, 3.0 * s, 1.0, ("drachen_gold", "drachen_klaue", "drachen_klaue"), nf, kruemmung=-16)
    # Daumen mit Kralle nach oben
    dD = einh(D3 - W3)
    B.stab(W3 + dD * 0.8, D3, 0.95, 0.9, "drachen_knochen", nG, rund=False, ueber=0.2)
    B.dorn(D3, dD, 2.8 * s, 0.9, ("drachen_gold", "drachen_klaue", "drachen_klaue"), nG, kruemmung=20)
    # Stacheln an der Vorderkante des ersten Fingers
    d1 = einh(TT[0] - W3)
    auf = einh(np.cross(nG, d1))   # links von der Fingerrichtung, also oben
    for tt, L in ((0.22, 1.6), (0.48, 1.4), (0.74, 1.1)):
        q = W3 + (TT[0] - W3) * tt
        B.dorn(q, auf * 0.8 + d1 * 0.6, L * s, 0.7, ("drachen_knochen", "drachen_knochen", "drachen_gold"), ebenen[0].n, kruemmung=-14, stufen=2)
    # Stachel am Ellbogen nach unten aussen, einer ueber der Schulter
    dE = einh(np.cross(nG, einh(W3 - E3)))
    B.dorn(E3, -dE * 0.7 - einh(W3 - E3) * 0.7, 2.4 * s, 0.9, ("drachen_knochen", "drachen_knochen", "drachen_gold"), nG, kruemmung=12, stufen=3)
    B.dorn(S3 + np.array((0.6, 0.8, 0)), np.array((-0.25, 1, 0.15)), 2.2 * s, 1.0, ("drachen_knochen", "drachen_knochen", "drachen_gold"), nG, kruemmung=-14, stufen=3)
    # Gelenke: goldene Fassungen mit gruenem Juwel
    B.klotz(S3, (3.0, 3.0, 2.6), "drachen_gold", nG, 0, achse=E3 - S3)
    B.klotz(S3, (2.9, 2.9, 2.4), "drachen_gold", nG, 45, achse=E3 - S3)
    B.klotz(S3, (1.8, 1.8, 3.2), "drachen_juwel", nG, 45, licht=15, voll=True, achse=E3 - S3)
    B.klotz(E3, (2.2, 2.2, 2.2), "drachen_gold", nG, 45, achse=W3 - E3)
    B.klotz(E3, (1.2, 1.2, 2.7), "drachen_juwel", nG, 45, licht=15, voll=True, achse=W3 - E3)
    B.klotz(W3, (2.9, 2.9, 2.5), "drachen_gold", nG, 0, achse=W3 - E3)
    B.klotz(W3, (2.8, 2.8, 2.3), "drachen_gold", nG, 45, achse=W3 - E3)
    B.klotz(W3, (1.9, 1.9, 3.1), "drachen_juwel", nG, 45, licht=15, voll=True, achse=W3 - E3)
    # Goldkrone am Handgelenk: drei kurze Zacken
    for wk in (-35, 5, 45):
        d = einh(drehe2(einh(np.subtract(P["W"], P["E"])), wk).tolist() + [0.15])
        B.dorn(W3 + d * 1.2, d, 1.3 * s, 0.55, ("drachen_gold",), nG, stufen=2)
    # Leuchtende Adern als duenne Staebe auf der Haut
    eb_haupt = [ebenen[1], ebenen[1], ebenen[2], ebenen[2], ebenen[3], ebenen[3], eD, eD]
    for h, eb in zip(haupt, eb_haupt):
        a, m, z = (eb.zu3(q) for q in h)
        B.stab(a, m, 0.34, 0.32, "drachen_ader", eb.n, licht=15, rund=False, ueber=0.05)
        B.stab(m, z, 0.28, 0.26, "drachen_ader", eb.n, licht=15, rund=False, ueber=0.05)
    texnamen = list(T.dateien)
    return B, T, texnamen


# ---------------------------------------------------------------- Lichtschwingen

WS = ("#8a7a5a", "#cfc3a8", "#efe8d8", "#fffaf0", "#ffffff")
LG = ("#6a4208", "#b07a12", "#e6b52a", "#ffe27a", "#fff8d0")
LB = ("#0a4a7a", "#2a8ad0", "#7ad0ff", "#d0f2ff", "#ffffff")


def tex_licht(T):
    g = 16
    y, x = np.mgrid[0:g, 0:g] + 0.5
    t = 0.62 + 0.2 * (1 - y / g) + 0.06 * rauschen(g, g, 31, (2, 4))
    bild = rampe(WS, t + 0.1)
    bild = np.where(((y % 8) < 1.2)[..., None], rampe(LG, 0.55 + 0.0 * x), bild)
    T.neu("licht_knochen", rgba(bild))
    t = 0.6 + 0.2 * np.sin(x * 0.8 + y * 0.5) * 0.5 + 0.08 * rauschen(g, g, 32, (2, 4)) - 0.12 * (y / g)
    T.neu("licht_gold", rgba(rampe(LG, t + 0.12)))
    fac = (np.abs(x - 8) + np.abs(y - 8)) / 8
    hl = np.exp(-((x - 5.5) ** 2 + (y - 5.0) ** 2) / 5.0)

    def juwel(f):
        t = 0.92 - 0.5 * fac + 0.1 * ((np.floor(x / 4) + np.floor(y / 4)) % 2) + 0.5 * hl
        t = t * (0.6 + 0.4 * f) + 0.1 * f
        rgb = rampe(LB, t)
        rgb = np.where((fac > 1.25)[..., None], rampe(LB, 0.3 + 0.2 * f), rgb)
        return rgba(rgb)
    T.neu("licht_juwel", *animiert(juwel, (0.55, 0.7, 0.9, 1.0, 0.9, 0.7, 0.55, 0.5), 4))

    # Federn: links Schwungfeder (spitz), rechts Deckfeder (rund); Spitze oben, Kiel unten
    W, H = 32, 32
    y, x = np.mgrid[0:H, 0:W] + 0.5

    def feder(x0, spitz):
        lx = x - x0           # 0..16
        q = 7.0               # Kiel
        yy = y / H            # 0 oben .. 1 unten
        if spitz:
            prof = np.clip(np.minimum(yy / 0.32, 1.0), 0, 1) ** 0.6 * np.clip((0.97 - yy) / 0.12, 0, 1) ** 0.5
            links, rechts = 4.6 * prof, 7.6 * prof
        else:
            prof = np.sqrt(np.clip(1 - ((0.42 - yy) / 0.42) ** 2, 0, 1)) * (yy < 0.42) + (yy >= 0.42) * np.clip((0.97 - yy) / 0.2, 0, 1) ** 0.5
            links, rechts = 6.4 * prof, 7.6 * prof
        d = lx - q
        innen = (lx >= 0) & (lx < 16) & (((d < 0) & (-d < links)) | ((d >= 0) & (d < rechts)))
        kiel = (lx >= 0) & (lx < 16) & (np.abs(d - 0.25) < 0.55) & (yy > 0.08) & (yy < 1.0)
        rel = np.where(d < 0, -d / np.maximum(links, 1e-3), d / np.maximum(rechts, 1e-3))
        rand = innen & (rel > 0.82)
        return innen, kiel, rand, yy, rel

    def bild(f):
        out = np.zeros((H, W, 4))
        for x0, spitz in ((0, True), (16, False)):
            innen, kiel, rand, yy, rel = feder(x0, spitz)
            band = np.exp(-((yy - f) / 0.12) ** 2) if f >= 0 else 0 * yy
            faser = 0.035 * np.sin((x - x0) * 1.6 + y * 2.6 * np.sign(x - x0 - 7.0 + 1e-3))
            t = 0.93 - 0.16 * rel ** 2 + faser - 0.05 * yy + 0.1 * band
            rgb = rampe(WS, t)
            # Spitze zart golden, Saum hell gegen die Nachbarfeder, Kiel golden
            spitze = innen & (yy < 0.16 + 0.05 * rel)
            rgb = np.where(spitze[..., None], rgb * 0.55 + rampe(LG, 0.7 + 0.2 * band) * 0.45, rgb)
            rgb = np.where(rand[..., None], rampe(WS, 0.5 + 0.1 * band), rgb)
            rgb = np.where((rand & (yy < 0.2))[..., None], rampe(LG, 0.6 + 0.25 * band), rgb)
            rgb = np.where(kiel[..., None], rampe(WS, 0.72 + 0.1 * band) * 0.55 + rampe(LG, 0.8 + 0.15 * band) * 0.45, rgb)
            m = innen | kiel
            out[m, :3] = rgb[m]
            out[m, 3] = 1
        return out
    T.neu("licht_feder", *animiert(bild, (-1, 1.0, 0.8, 0.6, 0.4, 0.2, 0.0, -1, -1, -1), 3))


def licht_fluegel():
    T = Texturen("licht_feder_seite")
    tex_licht(T)
    B = Bau(T, 9)
    P = dict(S=(0, 0), E=(5.0, 7.0), W=(10.0, 14.0), H=(13.5, 17.5))
    # (Ort auf dem Knochen, Winkel, Laenge): Handschwingen am Handknochen, Armschwingen am Unterarm
    prim = [(1.0, 52, 10.5), (0.9, 41, 11.5), (0.78, 30, 12.3), (0.66, 19, 12.8), (0.54, 8, 13.0),
            (0.42, -3, 12.8), (0.30, -14, 12.4), (0.18, -25, 12.0), (0.06, -36, 11.4)]
    sek = [(0.9, -46, 10.8), (0.76, -54, 10.6), (0.62, -61, 10.4), (0.48, -68, 10.2), (0.34, -74, 10.0),
           (0.2, -80, 9.8), (0.06, -86, 9.6)]
    ter = [(0.85, -90, 9.0), (0.6, -94, 8.4), (0.35, -98, 7.6)]
    glied = {"prim": ("W", "H"), "sek": ("E", "W"), "ter": ("S", "E")}

    def spitze(a, b, t, wk, L):
        return np.array(lerp(P[a], P[b], t)) + drehe2((1, 0), wk) * L
    sp = [spitze(*glied["prim"], *f) for f in prim] + [spitze(*glied["sek"], *f) for f in sek] + [spitze(*glied["ter"], *f) for f in ter]
    umax = max(p[0] for p in sp)
    vmax = max(max(p[1] for p in sp), P["H"][1] + 3)
    s = min(1.0, 22.8 / umax, 22.6 / vmax)
    P = {k: np.array(v) * s for k, v in P.items()}
    e = Ebene(((0, 0), (1, 0), (0, 1)), ((0, 0, 0), (1, 0, 0.2), (0, 1, 0.07)))
    n = e.n
    S3, E3, W3, H3 = (e.zu3(P[k]) for k in ("S", "E", "W", "H"))
    rect_s = (0, 0, 8, 16)
    rect_d = (8, 0, 16, 16)

    def feder(wurzel2, wk, L, breite, versatz, rect, licht=13):
        d2 = drehe2((1, 0), wk)
        a = e.zu3(wurzel2 - d2 * 0.8 * s)
        b = e.zu3(wurzel2 + d2 * L * s)
        e2 = einh(b - a)
        e1 = einh(np.cross(e2, n))
        A = np.column_stack((e1, e2, n))
        c = (a + b) / 2 + n * versatz
        B.platte(c, A, (breite * s / 2, np.linalg.norm(b - a) / 2, 0.03), "licht_feder", rect, licht=licht)

    # Kette S-E-W-H als Weg 0..1, dazu der Winkel der Schwungfedern an jeder Stelle
    kp = [P[k] for k in ("S", "E", "W", "H")]
    kl = np.concatenate(([0], np.cumsum([np.linalg.norm(kp[i + 1] - kp[i]) for i in range(3)])))
    kl = kl / kl[-1]

    def ort(t):
        i = min(2, int(np.searchsorted(kl, t, side="right")) - 1)
        f = (t - kl[i]) / (kl[i + 1] - kl[i])
        return kp[i] + (kp[i + 1] - kp[i]) * f, math.degrees(math.atan2(*(kp[i + 1] - kp[i])[::-1]))
    tab = []
    for name, fl in (("ter", ter), ("sek", sek), ("prim", prim)):
        i0 = {"ter": 0, "sek": 1, "prim": 2}[name]
        for t, wk, L in fl:
            tab.append((kl[i0] + (kl[i0 + 1] - kl[i0]) * t, wk))
    tab.sort()

    def winkel(t):
        return float(np.interp(t, [a for a, _ in tab], [b for _, b in tab]))

    stufen = (-0.14, 0.0, 0.14)
    k = 0
    for name, fl, br in (("prim", prim, 3.4), ("sek", sek, 3.6), ("ter", ter, 3.5)):
        a, b = glied[name]
        for t, wk, L in fl:
            feder(np.array(lerp(P[a], P[b], t)), wk, L, br, stufen[k % 3], rect_s)
            k += 1
    # Deckfedern: grosse Reihe ueber den Kielen, kleine Reihe dicht am Knochen, je vorn und hinten
    for t0, t1, anz, L, br, ebn, mitn in ((kl[1] * 0.6, 1.0, 10, 5.8, 3.4, 0.36, 0.0), (0.04, 0.96, 10, 3.6, 3.0, 0.62, 0.35)):
        for seite in (-1, 1):
            for i in range(anz):
                t = t0 + (t1 - t0) * (i + 0.5) / anz
                q, kw = ort(t)
                wk = winkel(t) * (1 - mitn) + kw * mitn
                wurzel = q + drehe2((1, 0), wk) * (0.5 if mitn == 0 else 0.1) * s
                feder(wurzel, wk, L, br, seite * (ebn + 0.1 * (i % 2)), rect_d)
    # Knochen weissgold, Gelenke mit hellblauem Juwel
    B.stab(S3, E3, 1.5, 1.6, "licht_knochen", n, ueber=0.3)
    B.stab(E3, W3, 1.3, 1.45, "licht_knochen", n, ueber=0.3)
    B.stab(W3, H3, 1.1, 1.3, "licht_knochen", n, ueber=0.3)
    for q, g, wk in ((S3, 2.6, 0), (E3, 2.0, 45), (W3, 2.3, 45), (H3, 1.7, 45)):
        B.klotz(q, (g, g, g * 0.9), "licht_gold", n, wk, achse=E3 - S3)
        B.klotz(q, (g * 0.6, g * 0.6, g * 1.2), "licht_juwel", n, 45, licht=15, voll=True, achse=E3 - S3)
    # Strahlen um das Handgelenk
    for wk in (70, 110, 150, 190):
        d = einh(e.zu3(drehe2((1, 0), wk)) - e.zu3((0, 0)))
        B.dorn(W3 + d * 1.0, d, 2.6 * s, 0.45, ("licht_gold",), n, stufen=2, licht=15)
    return B, T, list(T.dateien)


# ---------------------------------------------------------------- Ablauf

def bauen():
    tziel = os.path.join(WURZEL, "textures", "item", "fx")
    os.makedirs(tziel, exist_ok=True)
    for f in os.listdir(tziel):
        if f.startswith(("drachen_", "licht_")):
            os.remove(os.path.join(tziel, f))
    ergebnis = {}
    for name, f in (("drachen_fluegel", drachen_fluegel), ("licht_fluegel", licht_fluegel)):
        B, T, texnamen = f()
        T.schreiben(tziel)
        m = modell_json(B, texnamen)
        schreiben(name, m)
        ergebnis[name] = len(B.el)
    return ergebnis


def pruefen():
    """Grenzen der fertigen Modelle: from/to und die gedrehte Geometrie in -16..32, hoechstens 120 Elemente,
    Anzeige fixed neutral, alle Texturen vorhanden. Gibt die Ausdehnung je Modell zurueck."""
    out = {}
    for name in ("drachen_fluegel", "licht_fluegel"):
        for s in ("l", "r"):
            n = "%s_%s" % (name, s)
            m = json.load(open(os.path.join(WURZEL, "models", "fx", n + ".json")))
            assert len(m["elements"]) <= 120, n
            assert m["display"]["fixed"] == {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}, n
            for t in m["textures"].values():
                assert os.path.exists(os.path.join(WURZEL, "textures", t.split(":")[1] + ".png")), t
            lo, hi = np.full(3, 1e9), np.full(3, -1e9)
            for e in m["elements"]:
                a, b = np.array(e["from"]), np.array(e["to"])
                assert a.min() >= UNTEN and b.max() <= OBEN, (n, e["from"], e["to"])
                R, o = np.eye(3), np.zeros(3)
                if "rotation" in e:
                    r = e["rotation"]
                    R, o = rot_matrix(r["x"], r["y"], r["z"]), np.array(r["origin"])
                for c in itertools.product((0, 1), repeat=3):
                    p = R @ (a + (b - a) * np.array(c) - o) + o
                    lo, hi = np.minimum(lo, p), np.maximum(hi, p)
            assert lo.min() >= UNTEN - 1e-3 and hi.max() <= OBEN + 1e-3, (n, lo, hi)
            out[n] = (len(m["elements"]), lo.round(2).tolist(), hi.round(2).tolist())
    return out


# ---------------------------------------------------------------- Vorschau

def vorschau():
    import ruestung_render as rr
    from PIL import ImageDraw
    rr.leeren()
    ziel = os.path.join(HIER, "vorschau")
    os.makedirs(ziel, exist_ok=True)
    SK = 2.5
    ANKER = {"l": np.array((-2.2, -3.0, 3.0)), "r": np.array((2.2, -3.0, 3.0))}

    def figur(satz):
        e = rr.lade(os.path.join(WURZEL, "textures", "entity", "equipment", "humanoid", satz + ".png"))
        l = rr.lade(os.path.join(WURZEL, "textures", "entity", "equipment", "humanoid_leggings", satz + ".png"))
        q = rr.puppe(e, l)
        hp = os.path.join(WURZEL, "models", "gear", satz + "_helm.json")
        if os.path.exists(hp):
            q += rr.helm_quads(WURZEL, satz + "_helm")
        return q

    def fluegel(name):
        out = []
        for s in ("l", "r"):
            qs, _ = rr.modell_quads(WURZEL, os.path.join("..", "fx", "%s_%s" % (name, s)))
            out += [rr.Quad(q.p * SK + ANKER[s], q.uv, q.tex, q.licht, q.kull) for q in qs]
        return out

    ansichten = ((8, 205, "schraeg von vorn"), (10, 0, "von hinten"), (22, 330, "schraeg von hinten"), (-12, 180, "von vorn, unten"))
    bw, bh = 560, 470
    zeilen = (("drachen_fluegel", "drachenkaiser", "Drachenfluegel (Drachenkaiser)"), ("licht_fluegel", "lichtschwinge", "Lichtschwinge"))
    bogen = rr.unterlage(bw * len(ansichten), bh * len(zeilen) + 10)
    d = ImageDraw.Draw(bogen)
    for zi, (name, satz, titel) in enumerate(zeilen):
        q = figur(satz) + fluegel(name)
        for ai, (rx, ry, txt) in enumerate(ansichten):
            im = rr.szene(q, bw, bh, rx, ry, 4.3, mitte=(0, 15, 0))
            bogen.alpha_composite(im, (ai * bw, zi * bh + 10))
            d.text((ai * bw + 8, zi * bh + 12), "%s, %s" % (titel, txt), font=rr.schrift(15), fill=(240, 240, 240, 255))
    bogen.convert("RGB").save(os.path.join(ziel, "fluegel-kontaktbogen.png"))
    # Einzelne Fluegel gross, flach von vorn (Pruefung der Form)
    gross = rr.unterlage(1400, 700)
    for i, name in enumerate(("drachen_fluegel", "licht_fluegel")):
        qs = []
        for s in ("l", "r"):
            m, _ = rr.modell_quads(WURZEL, os.path.join("..", "fx", "%s_%s" % (name, s)))
            qs += [rr.Quad(qq.p + np.array((-1.5 if s == "l" else 1.5, 0, 0)), qq.uv, qq.tex, qq.licht, qq.kull) for qq in m]
        gross.alpha_composite(rr.szene(qs, 700, 700, 0, 180, 13.0, mitte=(0, 8, 0)), (i * 700, 0))
    gross.convert("RGB").save(os.path.join(ziel, "fluegel-form.png"))


if __name__ == "__main__":
    bauen()
    for k, v in pruefen().items():
        print(k, "Elemente", v[0], "von", v[1], "bis", v[2])
    if "--bilder" in sys.argv:
        vorschau()
