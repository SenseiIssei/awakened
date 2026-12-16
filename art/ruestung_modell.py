# -*- coding: utf-8 -*-
"""Modellbau: Kaesten, Blaetter, Hoerner, Zahnraeder; Texturen werden selbst gepackt."""
import json
import math
import os

import numpy as np
from PIL import Image

from ruestung_mal import Flaeche, Mat, zufall

D = 4  # Bildpunkte je Modelleinheit
SEITE = 64
NS = "awakened"


# ---------------------------------------------------------------- Drehung

def rot_matrix(x, y, z):
    """Wie JOML rotationZYX: R = Rz * Ry * Rx."""
    x, y, z = map(math.radians, (x, y, z))
    Rx = np.array([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]])
    Ry = np.array([[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]])
    Rz = np.array([[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]])
    return Rz @ Ry @ Rx


def matrix_winkel(R):
    """Zurueck zu x, y, z fuer R = Rz Ry Rx."""
    y = math.asin(max(-1, min(1, -R[2][0])))
    if abs(math.cos(y)) > 1e-6:
        x = math.atan2(R[2][1], R[2][2])
        z = math.atan2(R[1][0], R[0][0])
    else:
        x = 0.0
        z = math.atan2(-R[0][1], R[1][1])
    return tuple(math.degrees(a) for a in (x, y, z))


# ---------------------------------------------------------------- Packer

class Packer:
    """Legt Bilder mit einem Pixel Rand auf 64er Seiten."""

    def __init__(self):
        self.bilder = {}
        self.liste = []

    def gib(self, f):
        a = f.u8()
        k = (a.shape, a.tobytes())
        if k not in self.bilder:
            self.bilder[k] = len(self.liste)
            self.liste.append(a)
        return self.bilder[k]

    def pack(self):
        ordnung = sorted(range(len(self.liste)), key=lambda i: (-self.liste[i].shape[0], -self.liste[i].shape[1], i))
        # Hoehenlinie je Seite; jedes Bild kommt an die tiefste passende Stelle
        seiten, orte = [], {}
        for i in ordnung:
            h, w = self.liste[i].shape[:2]
            pw, ph = min(SEITE, w + 2), min(SEITE, h + 2)
            best = None
            for s, linie in enumerate(seiten):
                for x in range(0, SEITE - pw + 1):
                    y = int(linie[x:x + pw].max())
                    if y + ph <= SEITE and (best is None or y < best[2]):
                        best = (s, x, y)
                if best is not None:
                    break
            if best is None:
                seiten.append(np.zeros(SEITE, int))
                best = (len(seiten) - 1, 0, 0)
            s, x, y = best
            seiten[s][x:x + pw] = y + ph
            ox, oy = (pw - w) // 2, (ph - h) // 2
            orte[i] = (s, x + ox, y + oy, w, h, ox, oy)
        bilder = [np.zeros((SEITE, SEITE, 4), np.uint8) for _ in seiten]
        for i, (s, x, y, w, h, ox, oy) in orte.items():
            b = self.liste[i]
            if ox or oy:
                b = np.pad(b, ((oy, oy), (ox, ox), (0, 0)), mode="edge")
            bilder[s][y - oy:y - oy + b.shape[0], x - ox:x - ox + b.shape[1]] = b
        return bilder, orte


# ---------------------------------------------------------------- Modell

RICHTUNGEN = ("north", "south", "east", "west", "up", "down")
NORMALE = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def masse(r, v, b):
    dx, dy, dz = (b[i] - v[i] for i in range(3))
    if r in ("north", "south"):
        return dx, dy
    if r in ("east", "west"):
        return dz, dy
    return dx, dz


class Modell:
    def __init__(self, name, samen=0):
        self.name = name
        self.samen = samen
        self.el = []
        self.packer = Packer()
        self.gluten = set()
        self.anzeige = {}

    # ---- Bilder
    def _malbild(self, mat, w, h, richt, schluessel, ton=0.0, kante=1, zier=None):
        f = Flaeche(w, h, samen=zufall(self.samen, schluessel, richt).integers(1 << 30))
        t = {"up": 0.10, "down": -0.22}.get(richt, 0.0) + ton
        if callable(mat) and not isinstance(mat, Mat):
            mat(f, richt)
        else:
            f.form(f.alles(), mat, kante=min(kante, max(1, min(w, h) // 3)), ton=t,
                   relief=1.0 if min(w, h) > 2 else 0.6, verlauf=0.16 if h > 3 else 0.05)
        if zier is not None:
            zier(f, richt)
        return f

    # ---- Grundelemente
    def kasten(self, von, bis, mat, rot=None, um=None, licht=0, ohne="", nur=None, ton=0.0, kante=1, zier=None,
               sym=False, bilder=None, dichte=D):
        """rot = (x, y, z) in Grad um den Punkt um. sym: zusaetzlich an x=8 gespiegelt."""
        von = [float(a) for a in von]
        bis = [float(a) for a in bis]
        for i in range(3):
            if von[i] > bis[i]:
                von[i], bis[i] = bis[i], von[i]
        um = list(um) if um is not None else [(von[i] + bis[i]) / 2 for i in range(3)]
        seiten = {}
        for r in RICHTUNGEN:
            if nur is not None and r not in nur:
                continue
            if r in (ohne.split() if isinstance(ohne, str) else ohne):
                continue
            b, h = masse(r, von, bis)
            if b < 1e-4 or h < 1e-4:
                continue
            if isinstance(mat, Mat) and mat.glut and (bilder is None or r not in bilder):
                self.gluten.add(mat.name)
                seiten[r] = ("glut", mat.name, b, h)
                continue
            if bilder is not None and r in bilder:
                f = bilder[r]
            else:
                w = max(1, min(SEITE, int(round(b * dichte))))
                hh = max(1, min(SEITE, int(round(h * dichte))))
                f = self._malbild(mat, w, hh, r, (round(b, 2), round(h, 2), mat.name if isinstance(mat, Mat) else "x"),
                                  ton, kante, zier)
            seiten[r] = ("bild", self.packer.gib(f))
        if isinstance(mat, Mat) and mat.glut and licht == 0:
            licht = 15
        e = dict(von=von, bis=bis, rot=tuple(rot) if rot else None, um=um, licht=licht, seiten=seiten)
        self.el.append(e)
        if sym:
            self.el.append(self._gespiegelt(e))
        return e

    def _gespiegelt(self, e):
        v, b = list(e["von"]), list(e["bis"])
        v[0], b[0] = 16 - e["bis"][0], 16 - e["von"][0]
        um = [16 - e["um"][0], e["um"][1], e["um"][2]]
        rot = (e["rot"][0], -e["rot"][1], -e["rot"][2]) if e["rot"] else None
        s = {}
        for r, t in e["seiten"].items():
            z = {"east": "west", "west": "east"}.get(r, r)
            if t[0] != "bild":
                s[z] = t
            elif "kx" in t:
                s[z] = tuple(a for a in t if a != "kx")
            else:
                s[z] = t + ("kx",)
        # Spiegelbild: Textur ebenfalls spiegeln
        return dict(von=v, bis=b, rot=rot, um=um, licht=e["licht"], seiten=s)

    def spiegle_ab(self, start):
        """Alle Elemente ab Index start an x=8 spiegeln."""
        for e in list(self.el[start:]):
            self.el.append(self._gespiegelt(e))

    def blatt(self, f, mitte, b, h, rot=None, um=None, licht=0, sym=False, achse="z"):
        """Duennes Bild mit Durchsicht, von beiden Seiten sichtbar. achse = Flaechennormale."""
        x, y, z = mitte
        if achse == "z":
            von, bis, nur = (x - b / 2, y - h / 2, z), (x + b / 2, y + h / 2, z), ("north", "south")
        elif achse == "x":
            von, bis, nur = (x, y - h / 2, z - b / 2), (x, y + h / 2, z + b / 2), ("east", "west")
        else:
            von, bis, nur = (x - b / 2, y, z - h / 2), (x + b / 2, y, z + h / 2), ("up", "down")
        i = self.packer.gib(f)
        gegen = {"north": "south", "east": "west", "up": "down"}
        # Bildrand links liegt bei kleinerem x (achse z) bzw. kleinerem z (achse x)
        if achse == "y":
            seiten = {nur[0]: ("bild", i), gegen[nur[0]]: ("bild", i, "ky")}
        else:
            seiten = {nur[0]: ("bild", i, "kx"), gegen[nur[0]]: ("bild", i)}
        e = dict(von=list(map(float, von)), bis=list(map(float, bis)), rot=tuple(rot) if rot else None,
                 um=list(um) if um is not None else [float(x), float(y), float(z)], licht=licht, seiten=seiten)
        self.el.append(e)
        if sym:
            self.el.append(self._gespiegelt(e))
        return e

    def strecke(self, A, B, b0, mat, b1=None, dreh=0.0, sym=False, **k):
        """Balken von A nach B mit quadratischem Querschnitt b0 (b1 = Tiefe)."""
        A, B = np.array(A, float), np.array(B, float)
        d = B - A
        L = float(np.linalg.norm(d))
        if L < 1e-6:
            return None
        d = d / L
        x = math.degrees(math.asin(max(-1, min(1, d[2]))))
        z = math.degrees(math.atan2(-d[0], d[1]))
        R = rot_matrix(x, 0, z) @ rot_matrix(0, dreh, 0)
        w = matrix_winkel(R)
        b1 = b0 if b1 is None else b1
        return self.kasten((A[0] - b0 / 2, A[1], A[2] - b1 / 2), (A[0] + b0 / 2, A[1] + L, A[2] + b1 / 2), mat,
                           rot=w, um=list(A), sym=sym, **k)

    def kette(self, punkte, breiten, mat, sym=False, dreh=0.0, spitze=None, ueber=0.25, **k):
        """Horn oder Ranke: Balken entlang der Punkte mit abnehmender Breite."""
        n = len(punkte) - 1
        for i in range(n):
            A, B = np.array(punkte[i], float), np.array(punkte[i + 1], float)
            d = (B - A) / (np.linalg.norm(B - A) or 1)
            m = mat
            if spitze is not None and i == n - 1:
                m = spitze
            q = breiten[i]
            A2 = A - d * (q * ueber if i else 0)
            if isinstance(q, (tuple, list)):
                self.strecke(A, B, q[0], m, b1=q[1], sym=sym, dreh=dreh, **k)
            else:
                self.strecke(A2, B, q, m, sym=sym, dreh=dreh, **k)

    def kristall(self, A, B, b, mat, sym=False, licht=0, **k):
        """Zwei um 45 Grad versetzte Saeulen und eine duenne Spitze: wirkt wie ein Kristall."""
        A, B = np.array(A, float), np.array(B, float)
        C = A + (B - A) * 0.62
        self.strecke(A, C, b, mat, sym=sym, licht=licht, **k)
        self.strecke(A + (B - A) * 0.10, A + (B - A) * 0.80, b * 0.72, mat, dreh=45, sym=sym, licht=licht, ton=0.06, **k)
        self.strecke(C, B, b * 0.42, mat, sym=sym, licht=licht, ton=0.14, **k)

    def zahnrad(self, mitte, r, dicke, mat, zaehne=8, achse="x", nabe=None, sym=False, dreh0=0.0, loch=True):
        """Zahnrad aus gedrehten Balken. achse = Drehachse."""
        x, y, z = mitte
        n = zaehne // 2
        zb = r * 0.42
        for i in range(n):
            w = dreh0 + 180.0 * i / n
            t = dicke * (1.0 - 0.02 * i)
            if achse == "x":
                self.kasten((x - t / 2, y - r, z - zb / 2), (x + t / 2, y + r, z + zb / 2), mat, rot=(w, 0, 0), um=(x, y, z), sym=sym)
            elif achse == "z":
                self.kasten((x - zb / 2, y - r, z - t / 2), (x + zb / 2, y + r, z + t / 2), mat, rot=(0, 0, w), um=(x, y, z), sym=sym)
            else:
                self.kasten((x - zb / 2, y - t / 2, z - r), (x + zb / 2, y + t / 2, z + r), mat, rot=(0, w, 0), um=(x, y, z), sym=sym)
        # Scheibe
        q = r * 0.66
        for k, w in enumerate((dreh0, dreh0 + 45)):
            t = dicke * (1.12 + 0.05 * k)
            if achse == "x":
                self.kasten((x - t / 2, y - q, z - q), (x + t / 2, y + q, z + q), mat, rot=(w, 0, 0), um=(x, y, z), sym=sym)
            elif achse == "z":
                self.kasten((x - q, y - q, z - t / 2), (x + q, y + q, z + t / 2), mat, rot=(0, 0, w), um=(x, y, z), sym=sym)
            else:
                self.kasten((x - q, y - t / 2, z - q), (x + q, y + t / 2, z + q), mat, rot=(0, w, 0), um=(x, y, z), sym=sym)
        if nabe is not None:
            q = r * 0.3
            t = dicke * 1.6
            if achse == "x":
                self.kasten((x - t / 2, y - q, z - q), (x + t / 2, y + q, z + q), nabe, rot=(45, 0, 0), um=(x, y, z), sym=sym)
            elif achse == "z":
                self.kasten((x - q, y - q, z - t / 2), (x + q, y + q, z + t / 2), nabe, rot=(0, 0, 45), um=(x, y, z), sym=sym)
            else:
                self.kasten((x - q, y - t / 2, z - q), (x + q, y + t / 2, z + q), nabe, rot=(0, 45, 0), um=(x, y, z), sym=sym)

    def schale(self, streifen, oben, futter, x0=3.0, x1=13.0, y0=3.0, y1=13.0, z0=3.0, z1=13.0, dick=0.4, deckel=True,
               rueck=True, vorn=True):
        """Hohle Helmschale. streifen: umlaufendes Bild (rechts, vorn, links, hinten), oben: Deckelbild."""
        bx = int(round((x1 - x0) * D))
        bz = int(round((z1 - z0) * D))
        h = int(round((y1 - y0) * D))
        s = streifen
        re = s.teil(0, 0, bz, h)
        vo = s.teil(bz, 0, bz + bx, h)
        li = s.teil(bz + bx, 0, 2 * bz + bx, h)
        hi = s.teil(2 * bz + bx, 0, 2 * bz + 2 * bx, h)

        def innen(f):
            g = f.dreh(kx=True)
            if f.a.all():
                # ohne Loecher reicht eine kleine, geteilte Flaeche
                f2 = Flaeche(12, 12, samen=77)
                f2.form(f2.alles(), futter, kante=2, relief=-0.8, ton=-0.2, umriss=False)
                return f2
            f2 = Flaeche(f.w, f.h, samen=77)
            f2.form(f2.alles(), futter, kante=3, relief=-0.8, ton=-0.2, umriss=False)
            f2.a = g.a.copy()
            return f2

        def wand(von, bis, aussen, ri, gegen):
            self.kasten(von, bis, futter, nur=(ri, gegen), bilder={ri: aussen, gegen: innen(aussen)})
        wand((x1 - dick, y0, z0), (x1, y1, z1), re, "east", "west")
        if vorn:
            wand((x0, y0, z0), (x1, y1, z0 + dick), vo, "north", "south")
        wand((x0, y0, z0), (x0 + dick, y1, z1), li, "west", "east")
        if rueck:
            wand((x0, y0, z1 - dick), (x1, y1, z1), hi, "south", "north")
        if deckel:
            self.kasten((x0, y1 - dick, z0), (x1, y1, z1), futter, nur=("up", "down"),
                        bilder={"up": oben.dreh(kx=True, ky=True), "down": innen(oben)})

    # ---- Ausgabe
    def grenzen(self):
        """Huelle aller Ecken nach Drehung."""
        lo, hi = np.full(3, 1e9), np.full(3, -1e9)
        for e in self.el:
            for p in ecken(e):
                lo = np.minimum(lo, p)
                hi = np.maximum(hi, p)
        return lo, hi

    def entflackern(self):
        """Flaechen gleicher Richtung in derselben Ebene auseinanderziehen, auch bei gedrehten Teilen."""
        N, Dd, F = [], [], []
        for e in self.el:
            if e["rot"] and not any(abs(a) > 1e-6 for a in e["rot"]):
                e["rot"] = None
            for versuch in range(14):
                eigene = flaechen(e)
                if not N or not any(stoss_mit(f, np.array(N), np.array(Dd), F) for f in eigene):
                    break
                for k in range(3):
                    if e["bis"][k] - e["von"][k] > 1e-6:
                        e["von"][k] = round(e["von"][k] - 0.011, 4)
                        e["bis"][k] = round(e["bis"][k] + 0.011, 4)
                    else:
                        e["von"][k] = e["bis"][k] = round(e["von"][k] + 0.02, 4)
            for n, d, P in flaechen(e):
                N.append(n)
                Dd.append(d)
                F.append(P)

    def fertig(self):
        self.entflackern()
        for e in self.el:
            for k in range(3):
                e["von"][k] = float(np.clip(e["von"][k], -16, 32))
                e["bis"][k] = float(np.clip(e["bis"][k], -16, 32))
        bilder, orte = self.packer.pack()
        return bilder, orte

    def schreib(self, wurzel, datei, anzeige, teilchen=None, gui_licht="side"):
        bilder, orte = self.fertig()
        tex = {}
        tp = os.path.join(wurzel, "textures", "item", "gear")
        os.makedirs(tp, exist_ok=True)
        geschrieben = []
        for s, b in enumerate(bilder):
            n = "ruestung_%s_%d" % (datei, s)
            p = os.path.join(tp, n + ".png")
            Image.fromarray(b, "RGBA").save(p, optimize=True)
            geschrieben.append(p)
            tex["t%d" % s] = "%s:item/gear/%s" % (NS, n)
        for g in sorted(self.gluten):
            tex["g_" + g] = "%s:item/gear/ruestung_glut_%s" % (NS, g)
        tex["particle"] = tex.get("t0") or list(tex.values())[0]
        rund = lambda a: round(float(a), 4) if abs(a - round(a)) > 1e-6 else int(round(a))
        el = []
        for e in self.el:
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
        doc = {"gui_light": gui_licht, "textures": tex, "display": anzeige, "elements": el}
        mp = os.path.join(wurzel, "models", "gear")
        os.makedirs(mp, exist_ok=True)
        p = os.path.join(mp, datei + ".json")
        with open(p, "w", encoding="utf8", newline="\n") as fh:
            json.dump(doc, fh, ensure_ascii=False, separators=(",", ":"))
        geschrieben.append(p)
        ip = os.path.join(wurzel, "items", "gear")
        os.makedirs(ip, exist_ok=True)
        p = os.path.join(ip, datei + ".json")
        with open(p, "w", encoding="utf8", newline="\n") as fh:
            json.dump({"model": {"type": "minecraft:model", "model": "%s:gear/%s" % (NS, datei)}}, fh)
        geschrieben.append(p)
        return geschrieben


ECKEN = {
    "down": [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)],
    "up": [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)],
    "north": [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)],
    "south": [(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)],
    "west": [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)],
    "east": [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)],
}


def flaechen(e):
    """Je Seite: Normale, Abstand, Ecken im Raum."""
    v, b = e["von"], e["bis"]
    R = rot_matrix(*e["rot"]) if e["rot"] else None
    um = np.array(e["um"])
    out = []
    for r in e["seiten"]:
        P = np.array([[b[i] if c[i] else v[i] for i in range(3)] for c in ECKEN[r]], float)
        n = np.array(NORMALE[r], float)
        if R is not None:
            P = (P - um) @ R.T + um
            n = R @ n
        out.append((n, float(n @ P[0]), P))
    return out


def ueberlappen(P, Q, n, rand=0.03):
    """Trennachsentest zweier Vierecke in einer Ebene."""
    for A in (P, Q):
        for i in range(4):
            k = np.cross(n, A[(i + 1) % 4] - A[i])
            L = np.linalg.norm(k)
            if L < 1e-9:
                continue
            k = k / L
            p, q = P @ k, Q @ k
            if p.max() <= q.min() + rand or q.max() <= p.min() + rand:
                return False
    return True


def stoss_mit(f, N, D, F, nah=0.006):
    n, d, P = f
    for i in np.where((N @ n > 0.99995) & (np.abs(D - d) < nah))[0]:
        if ueberlappen(P, F[i], n):
            return True
    return False


def ecken(e):
    v, b = e["von"], e["bis"]
    pts = [np.array((x, y, z)) for x in (v[0], b[0]) for y in (v[1], b[1]) for z in (v[2], b[2])]
    if e["rot"]:
        R = rot_matrix(*e["rot"])
        um = np.array(e["um"])
        pts = [R @ (p - um) + um for p in pts]
    return pts


def anzeige_huelle(m, rot):
    """Huelle nach Drehung (wie die Anzeige: Rx Ry Rz)."""
    x, y, z = rot
    R = rot_matrix(x, 0, 0) @ rot_matrix(0, y, 0) @ rot_matrix(0, 0, z)
    lo, hi = np.full(3, 1e9), np.full(3, -1e9)
    for e in m.el:
        for p in ecken(e):
            q = R @ (p - 8)
            lo, hi = np.minimum(lo, q), np.maximum(hi, q)
    return lo, hi


def gui_anzeige(m, rot=(20, 200, 0), ziel=15.6, hoechstens=1.6):
    lo, hi = anzeige_huelle(m, rot)
    b, h = hi[0] - lo[0], hi[1] - lo[1]
    s = min(ziel / max(b, 1e-3), ziel / max(h, 1e-3), hoechstens)
    mx, my = (lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2
    return {"rotation": list(rot), "translation": [round(-mx * s, 3), round(-my * s, 3), 0], "scale": [round(s, 4)] * 3}
