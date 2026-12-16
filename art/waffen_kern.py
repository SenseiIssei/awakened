"""Kern des Waffengenerators: Formen aus gedrehten Quadern, gebackene Texturen, Modellausgabe.

Bauraum beim Entwerfen: Griffmitte bei (0, 0, 0), Waffe zeigt nach +Y, flache Seite nach +Z.
Beim Ausgeben wird alles in die Grenzen des Modellformats (-16 bis 32) geschoben.
"""
import hashlib
import math

import numpy as np

LICHT = np.array([-0.62, 0.58, 0.53])
LICHT = LICHT / np.linalg.norm(LICHT)

# Name, Achse, Vorzeichen, Achse und Richtung von u, Achse und Richtung von v (v laeuft im Bild nach unten)
SEITEN = [
    ("west", 0, -1, (2, 1), (1, -1)),
    ("east", 0, 1, (2, -1), (1, -1)),
    ("down", 1, -1, (0, 1), (2, -1)),
    ("up", 1, 1, (0, 1), (2, 1)),
    ("north", 2, -1, (0, -1), (1, -1)),
    ("south", 2, 1, (0, 1), (1, -1)),
]


def saat(text):
    return int.from_bytes(hashlib.sha256(text.encode("utf-8")).digest()[:8], "little")


# ---------------------------------------------------------------- Rauschen

def _misch(h):
    h = h.astype(np.uint32)
    h ^= h >> np.uint32(16)
    h *= np.uint32(0x7FEB352D)
    h ^= h >> np.uint32(15)
    h *= np.uint32(0x846CA68B)
    h ^= h >> np.uint32(16)
    return h


def streu(ix, iy, iz, s=0):
    """Ganzzahliger Streuwert je Zelle, 0 bis 1."""
    with np.errstate(over="ignore"):
        a = (np.asarray(ix, dtype=np.int64) & 0xFFFFFFFF).astype(np.uint32) * np.uint32(0x9E3779B1)
        b = (np.asarray(iy, dtype=np.int64) & 0xFFFFFFFF).astype(np.uint32) * np.uint32(0x85EBCA77)
        c = (np.asarray(iz, dtype=np.int64) & 0xFFFFFFFF).astype(np.uint32) * np.uint32(0xC2B2AE3D)
        h = _misch(a ^ _misch(b + np.uint32(s & 0xFFFFFFFF)) ^ (c + np.uint32(0x27D4EB2F)))
    return h.astype(np.float64) / 4294967295.0


def rauschen(p, skala, s=0):
    """Weiches Rauschen in 3D, 0 bis 1."""
    q = np.asarray(p, dtype=float) / skala
    f = np.floor(q)
    w = q - f
    w = w * w * (3 - 2 * w)
    f = f.astype(np.int64)
    r = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                g = (w[:, 0] if dx else 1 - w[:, 0]) * (w[:, 1] if dy else 1 - w[:, 1]) * (w[:, 2] if dz else 1 - w[:, 2])
                r = r + g * streu(f[:, 0] + dx, f[:, 1] + dy, f[:, 2] + dz, s)
    return r


def zellen(p, skala, s=0):
    """Zellenrauschen (Worley): Abstand zum naechsten und zum zweiten Punkt, dazu Zellnummer."""
    q = np.asarray(p, dtype=float) / skala
    f = np.floor(q).astype(np.int64)
    d1 = np.full(len(q), 9.0)
    d2 = np.full(len(q), 9.0)
    nr = np.zeros(len(q))
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for dz in (-1, 0, 1):
                cx, cy, cz = f[:, 0] + dx, f[:, 1] + dy, f[:, 2] + dz
                px = cx + streu(cx, cy, cz, s)
                py = cy + streu(cx, cy, cz, s + 1)
                pz = cz + streu(cx, cy, cz, s + 2)
                d = np.sqrt((q[:, 0] - px) ** 2 + (q[:, 1] - py) ** 2 + (q[:, 2] - pz) ** 2)
                naeher = d < d1
                d2 = np.where(naeher, d1, np.minimum(d2, d))
                nr = np.where(naeher, streu(cx, cy, cz, s + 3), nr)
                d1 = np.where(naeher, d, d1)
    return d1, d2, nr


# ---------------------------------------------------------------- Drehungen

def drehung(x=0, y=0, z=0):
    x, y, z = (math.radians(v) for v in (x, y, z))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return rz @ ry @ rx


def drehung_anzeige(x=0, y=0, z=0):
    """Reihenfolge der Anzeigewerte: erst z, dann y, dann x."""
    return drehung(x=x) @ drehung(y=y) @ drehung(z=z)


def winkel(r):
    """Zerlegt in die Reihenfolge der Modellelemente (Rz * Ry * Rx)."""
    s = -r[2, 0]
    if abs(s) > 0.99999:
        y = math.copysign(90.0, s)
        return 0.0, y, math.degrees(math.atan2(-r[0, 1], r[1, 1]))
    return (math.degrees(math.atan2(r[2, 1], r[2, 2])), math.degrees(math.asin(max(-1, min(1, s)))),
            math.degrees(math.atan2(r[1, 0], r[0, 0])))


# ---------------------------------------------------------------- Formen

class Kasten:
    __slots__ = ("c", "h", "R", "c0", "B", "mat", "nur", "seed", "rang")

    def __init__(self, c, h, R, mat, nur=None, seed=0, rang=0.0):
        self.c = np.array(c, dtype=float)
        self.h = np.maximum(np.array(h, dtype=float), 0.02)
        self.R = np.array(R, dtype=float)
        self.c0 = self.c.copy()
        self.B = self.R.copy()
        self.mat = mat
        self.nur = nur
        self.seed = seed
        self.rang = rang

    def kopie(self):
        k = Kasten(self.c, self.h, self.R, self.mat, self.nur, self.seed, self.rang)
        k.c0 = self.c0.copy()
        k.B = self.B.copy()
        return k

    def ecken(self):
        v = np.array([[x, y, z] for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * self.h
        return self.c + v @ self.R.T


EINHEIT = np.eye(3)


class Form:
    """Sammlung von Quadern mit Bauwerkzeugen. Alle Werkzeuge geben die Form selbst zurueck."""

    def __init__(self):
        self.k = []

    # ---- Grundbausteine
    def quader(self, x, y, z, b, h, t, mat, rx=0, ry=0, rz=0, nur=None):
        self.k.append(Kasten((x, y, z), (b / 2, h / 2, t / 2), drehung(rx, ry, rz), mat, nur, len(self.k)))
        return self

    def kasten(self, x0, y0, z0, x1, y1, z1, mat, nur=None):
        c = ((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)
        h = (abs(x1 - x0) / 2, abs(y1 - y0) / 2, abs(z1 - z0) / 2)
        self.k.append(Kasten(c, h, EINHEIT, mat, nur, len(self.k)))
        return self

    def balken(self, p0, p1, b, t, mat, roll=0, nur=None, ueber=0.0):
        """Quader von p0 nach p1 (lokale Y-Achse), Breite b (quer), Tiefe t."""
        p0, p1 = np.array(p0, dtype=float), np.array(p1, dtype=float)
        if len(p0) == 2:
            p0, p1 = np.append(p0, 0.0), np.append(p1, 0.0)
        d = p1 - p0
        n = np.linalg.norm(d)
        if n < 1e-6:
            return self
        y = d / n
        ref = np.array([0, 0, 1.0]) if abs(y[2]) < 0.95 else np.array([1.0, 0, 0])
        x = np.cross(y, ref)
        x /= np.linalg.norm(x)
        z = np.cross(x, y)
        R = np.column_stack([x, y, z]) @ drehung(y=roll)
        c = (p0 + p1) / 2
        self.k.append(Kasten(c, (b / 2, n / 2 + ueber, t / 2), R, mat, nur, len(self.k)))
        return self

    def add(self, andere, pos=(0, 0, 0), rot=(0, 0, 0), skala=1.0, spiegel=""):
        R = drehung(*rot)
        M = np.diag([-1.0 if a in spiegel else 1.0 for a in "xyz"])
        pos = np.array(pos, dtype=float)
        n = len(self.k)
        for q in andere.k:
            k = q.kopie()
            k.c = pos + R @ (skala * (M @ q.c))
            k.R = R @ (M @ q.R @ M)
            k.h = q.h * skala
            k.B = q.B @ M / skala
            k.seed = q.seed + n
            self.k.append(k)
        return self

    def spiegel(self, achsen="x"):
        """Haengt ein gespiegeltes Gegenstueck an."""
        alt = Form()
        alt.k = list(self.k)
        return self.add(alt, spiegel=achsen)

    def umklappen(self, achsen="x"):
        """Spiegelt die ganze Form."""
        alt = Form()
        alt.k = self.k
        self.k = []
        return self.add(alt, spiegel=achsen)

    def dreh(self, rot, um=(0, 0, 0)):
        alt = Form()
        alt.k = self.k
        self.k = []
        R = drehung(*rot)
        um = np.array(um, dtype=float)
        return self.add(alt, pos=um - R @ um, rot=rot)

    def schieb(self, x=0, y=0, z=0):
        for k in self.k:
            k.c = k.c + np.array([x, y, z], dtype=float)
        return self

    # ---- zusammengesetzte Formen
    def zug(self, punkte, breite, tiefe, mat, ueber=0.25, stufe=0.05):
        """Kette von Balken entlang einer Linie. breite/tiefe: Zahl oder Funktion von 0..1."""
        n = len(punkte) - 1
        fb = breite if callable(breite) else (lambda t: breite)
        ft = tiefe if callable(tiefe) else (lambda t: tiefe)
        for i in range(n):
            t = (i + 0.5) / n
            self.balken(punkte[i], punkte[i + 1], fb(t), ft(t) - stufe * (i % 2), mat, ueber=ueber)
        return self

    def dorn(self, p0, p1, b, t, mat, n=3, spitz=0.22):
        """Spitzer Dorn: zwei zusammenlaufende Leisten, Kern und feine Spitze."""
        p0, p1 = np.array(p0, dtype=float), np.array(p1, dtype=float)
        d = p1 - p0
        l = np.linalg.norm(d)
        y = d / l
        ref = np.array([0, 0, 1.0]) if abs(y[2]) < 0.95 else np.array([1.0, 0, 0])
        x = np.cross(y, ref)
        x /= np.linalg.norm(x)
        w = b * 0.42
        ende = p0 + d * (0.86 if n > 2 else 0.97)
        for s in (-1, 1):
            self.balken(p0 + x * s * (b - w) / 2, ende, w, t * (0.84 if s > 0 else 0.8), mat)
        if n > 2:
            self.balken(p0, p0 + d * 0.5, b * 0.62, t, mat)
            self.balken(p0 + d * 0.62, p1, b * 0.24, t * 0.5, mat)
        return self

    def flamme(self, x, y, z, b, h, mat, ry=0):
        """Zwei gekreuzte Flammenflaechen, Fuss bei y."""
        self.quader(x, y + h / 2, z, b, h, 0.04, mat, ry=ry + 20, nur={"north", "south"})
        self.quader(x, y + h / 2, z, b, h, 0.04, mat, ry=ry + 110, nur={"north", "south"})
        return self

    def schaedel(self, x, y, z, r, mat, auge, dunkel, skala=1.0):
        """Kleiner Totenkopf, Gesicht nach +Z."""
        f = Form()
        f.quader(0, 0.25, -0.1, 2.0, 1.6, 2.0, mat)
        f.quader(0, 0.35, -0.1, 1.6, 1.75, 1.75, mat)
        f.quader(0, -0.65, 0.2, 1.3, 0.7, 1.3, mat)
        for s in (-1, 1):
            f.quader(s * 0.46, 0.05, 0.75, 0.52, 0.52, 0.55, auge)
            f.quader(s * 0.5, -0.4, 0.45, 0.62, 0.36, 1.0, mat)
        f.quader(0, -0.35, 0.78, 0.26, 0.34, 0.3, dunkel)
        f.quader(0, -1.1, 0.25, 1.1, 0.35, 1.0, mat)
        for i in (-1, 0, 1):
            f.quader(i * 0.36, -0.86, 0.76, 0.22, 0.4, 0.14, mat)
        return self.add(f, (x, y, z), skala=r)

    def bein(self, p0, knie, p1, b, mat, z=0.0):
        """Gegliedertes Spinnenbein."""
        a = np.array([p0[0], p0[1], z])
        k = np.array([knie[0], knie[1], z * 1.3])
        e = np.array([p1[0], p1[1], z * 0.6])
        self.balken(a, k, b, b * 0.9, mat, ueber=0.15)
        self.quader(k[0], k[1], k[2], b * 1.2, b * 1.2, b * 1.05, mat, rz=45)
        self.balken(k, k + (e - k) * 0.6, b * 0.78, b * 0.7, mat, ueber=0.1)
        self.balken(k + (e - k) * 0.5, e, b * 0.42, b * 0.4, mat)
        return self

    def ring(self, x, y, z, r, b, t, mat, n=8, achse="z", von=0.0, bis=360.0, versatz=0.0):
        """Ring aus n Balken. r: mittlerer Halbmesser, b: radiale Breite, t: Tiefe entlang der Achse."""
        f = Form()
        voll = abs(bis - von) >= 359.9
        schritt = (bis - von) / n
        la = 2 * (r + b / 2) * math.tan(math.radians(abs(schritt)) / 2)
        for i in range(n):
            w = math.radians(von + versatz + schritt * (i + 0.5))
            c, s = math.cos(w), math.sin(w)
            f.quader(r * c, r * s, 0, b, la if voll else la, t - 0.04 * (i % 2), mat, rz=math.degrees(w))
        rot = {"z": (0, 0, 0), "x": (0, 90, 0), "y": (90, 0, 0)}[achse]
        return self.add(f, (x, y, z), rot)

    def zahnrad(self, x, y, z, r, t, mat, zaehne=8, nabe=None, speichen=4, achse="z", kernmat=None, zahn=None, n=None):
        f = Form()
        if speichen == 0 and r < 3.2:
            # kleines volles Rad: durchgehende Zahnleisten plus Scheibe
            zz = max(3, (zaehne + 1) // 2)
            for i in range(zz):
                f.quader(0, 0, 0, 2 * r * 1.12, r * 0.36, t * (0.8 - 0.03 * i), mat, rz=180 / zz * i)
            f.quader(0, 0, 0, r * 1.5, r * 1.5, t, mat)
            f.quader(0, 0, 0, r * 1.5, r * 1.5, t * 0.96, mat, rz=45)
            if nabe is not False:
                f.quader(0, 0, 0, r * 0.72, r * 0.72, t * 1.28, nabe or mat, rz=22)
                f.quader(0, 0, 0, r * 0.72, r * 0.72, t * 1.24, nabe or mat, rz=67)
            rot = {"z": (0, 0, 0), "x": (0, 90, 0), "y": (90, 0, 0)}[achse]
            return self.add(f, (x, y, z), rot)
        zahn = zahn if zahn else r * 0.26
        rr = r * 0.82
        n = n or 8
        f.ring(0, 0, 0, rr, r * 0.3, t, mat, n=n, versatz=180 / n)
        for i in range(zaehne):
            w = 360 / zaehne * i
            c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
            f.quader((r + zahn * 0.1) * c, (r + zahn * 0.1) * s, 0, zahn * 1.5, r * 0.32, t * 0.82, mat, rz=w)
        for i in range(speichen):
            w = 360 / speichen * i + 20
            c, s = math.cos(math.radians(w)), math.sin(math.radians(w))
            f.quader(rr * 0.5 * c, rr * 0.5 * s, 0, rr, r * 0.2, t * (0.55 - 0.05 * (i % 2)), mat, rz=w)
        if nabe is not False:
            f.quader(0, 0, 0, r * 0.5, r * 0.5, t * 1.3, nabe or mat)
            f.quader(0, 0, 0, r * 0.5, r * 0.5, t * 1.22, nabe or mat, rz=45)
        rot = {"z": (0, 0, 0), "x": (0, 90, 0), "y": (90, 0, 0)}[achse]
        return self.add(f, (x, y, z), rot)

    def kugel(self, x, y, z, r, mat, fein=True):
        if not fein:
            a, b = 1.96 * r, 1.12 * r
            self.quader(x, y, z, a, b, b, mat)
            self.quader(x, y, z, b, a, b, mat)
            self.quader(x, y, z, b, b, a, mat)
            return self
        a, b, c, d, e = 2 * r, 0.8 * r, 1.54 * r, 0.72 * r, 1.24 * r
        self.quader(x, y, z, a, b, b, mat)
        self.quader(x, y, z, b, a, b, mat)
        self.quader(x, y, z, b, b, a, mat)
        self.quader(x, y, z, c, c, d, mat)
        self.quader(x, y, z, c, d, c, mat)
        self.quader(x, y, z, d, c, c, mat)
        self.quader(x, y, z, e, e, e, mat)
        return self

    def scheibe(self, x, y, z, r, t, mat):
        """Achteckige Scheibe, Flaeche nach Z."""
        for i in range(4):
            self.quader(x, y, z, 2 * r, 0.83 * r, t - 0.04 * i, mat, rz=45 * i)
        return self

    def stein(self, x, y, z, r, mat, lang=1.0, fassung=None):
        """Geschliffener Stein: auf der Spitze stehender Wuerfel plus Gegenstueck."""
        self.quader(x, y, z, r * 1.25, r * 1.25 * lang, r * 1.0, mat, rz=45)
        self.quader(x, y, z, r * 0.95, r * 0.95 * lang, r * 1.35, mat, rz=45)
        if fassung is not None:
            self.quader(x, y, z, r * 1.65, r * 1.65 * lang, r * 0.7, fassung, rz=45)
        return self

    def kristall(self, p0, p1, r, mat, spitz=0.35):
        """Sechskantkristall von p0 (Fuss) nach p1 (Spitze)."""
        p0, p1 = np.array(p0, dtype=float), np.array(p1, dtype=float)
        l = np.linalg.norm(p1 - p0)
        m = p0 + (p1 - p0) * (1 - spitz)
        e = p0 + (p1 - p0) * (1 - spitz * 0.42)
        self.balken(p0, m, r * 2, r * 1.15, mat)
        self.balken(p0, p0 + (m - p0) * 0.985, r * 1.95, r * 1.12, mat, roll=60)
        self.balken(p0, p0 + (m - p0) * 0.97, r * 1.9, r * 1.1, mat, roll=120)
        self.balken(m, e, r * 1.25, r * 1.05, mat, roll=30)
        self.balken(e, p1, r * 0.62, r * 0.6, mat, roll=15)
        return self

    def achtkant(self, y0, y1, b, mat, x=0, z=0, t=None):
        t = t or b
        a = 0.4142
        self.kasten(x - b / 2, y0, z - t * a * 0.62, x + b / 2, y1, z + t * a * 0.62, mat)
        self.kasten(x - b * a * 0.62, y0 + 0.02, z - t / 2, x + b * a * 0.62, y1 - 0.02, z + t / 2, mat)
        self.kasten(x - b * 0.4, y0 + 0.04, z - t * 0.4, x + b * 0.4, y1 - 0.04, z + t * 0.4, mat)
        return self

    def platte(self, poly, dicke, mat, rand=1.1, schneide=0.55, z=0.0, kern=None, profil=None, fein=0.5, randmat=None,
               max_kern=14, rand_aus=()):
        """Flache Platte mit beliebigem Umriss: schraege Randleisten plus Kernflaechen.

        Die Schattierung (Fase, Schneide, Hohlkehle) wird ueber den Abstand zum Umriss gemalt.
        """
        p = np.array(poly, dtype=float)
        if flaeche(p) < 0:
            p = p[::-1]
        n = len(p)
        pr = profil or prof_flach()
        m_kern = (kern or mat).mit_umriss(p, pr)
        m_rand = (randmat or mat).mit_umriss(p, pr)
        for i in range(n):
            if i in rand_aus:
                continue
            a, b = p[i], p[(i + 1) % n]
            vor, nach = p[(i - 1) % n], p[(i + 2) % n]
            d = b - a
            l = np.linalg.norm(d)
            if l < 0.08:
                continue
            d = d / l
            nin = np.array([-d[1], d[0]])
            wa, wb = innenwinkel(vor, a, b), innenwinkel(a, b, nach)
            w = min(rand, max(0.3, l * 1.6))
            # Randleiste darf nicht durch die Gegenseite stossen
            tiefe = tiefe_innen(p, (a + b) / 2, nin, i)
            w = min(w, max(0.22, tiefe * 0.92))
            stufen = [(w, 0.0)]
            if (wa < 80 or wb < 80) and w > 0.4:
                stufen.append((w * 0.42, 0.0))
            for si, (ww, _) in enumerate(stufen):
                ea = ww / math.tan(math.radians(wa)) if wa < 88 else 0.0
                eb = ww / math.tan(math.radians(wb)) if wb < 88 else 0.0
                if ea + eb > l * 0.9:
                    f = l * 0.9 / (ea + eb)
                    ea, eb = ea * f, eb * f
                q0, q1 = a + d * ea, b - d * eb
                m = (q0 + q1) / 2 + nin * ww / 2
                dick = dicke * schneide - 0.035 * (i % 4) * min(1, dicke) - 0.11 * si * min(1, dicke)
                dick = max(dick, 0.12)
                k = Kasten((m[0], m[1], z), (np.linalg.norm(q1 - q0) / 2, ww / 2, dick / 2),
                           drehung(z=math.degrees(math.atan2(d[1], d[0]))), m_rand, None, len(self.k))
                self.k.append(k)
        for j, (x0, y0, x1, y1) in enumerate(fuellung(p, rand, fein, max_kern)):
            dick = dicke - 0.03 * (j % 4)
            self.kasten(x0, y0, z - dick / 2, x1, y1, z + dick / 2, m_kern)
        return self

    def auflage(self, x0, y0, x1, y1, tiefe, mat, z=0.0):
        """Leuchtauflage, die vorn und hinten knapp ueber der Flaeche liegt."""
        return self.kasten(x0, y0, z - tiefe / 2, x1, y1, z + tiefe / 2, mat, nur={"north", "south"})

    # ---- Auswertung
    def grenzen(self):
        e = np.vstack([k.ecken() for k in self.k])
        return e.min(0), e.max(0)


# ---------------------------------------------------------------- Umrisse

def flaeche(p):
    x, y = p[:, 0], p[:, 1]
    return 0.5 * np.sum(x * np.roll(y, -1) - np.roll(x, -1) * y)


def innenwinkel(a, b, c):
    u, v = a - b, c - b
    w = math.degrees(math.atan2(v[0] * u[1] - v[1] * u[0], u @ v))
    return w if w > 0 else w + 360


def tiefe_innen(p, m, n, ohne):
    """Abstand von m entlang n bis zur gegenueberliegenden Kante."""
    best = 99.0
    k = len(p)
    for i in range(k):
        if i == ohne:
            continue
        a, b = p[i], p[(i + 1) % k]
        d = b - a
        den = n[0] * d[1] - n[1] * d[0]
        if abs(den) < 1e-9:
            continue
        t = ((a[0] - m[0]) * d[1] - (a[1] - m[1]) * d[0]) / den
        s = ((a[0] - m[0]) * n[1] - (a[1] - m[1]) * n[0]) / den
        if t > 1e-4 and -1e-6 <= s <= 1 + 1e-6:
            best = min(best, t)
    return best


def abstand(p, q):
    """Vorzeichenloser Abstand der Punkte q zum Umriss p, Nummer der naechsten Kante."""
    a = p
    b = np.roll(p, -1, axis=0)
    d = b - a
    ll = np.maximum((d * d).sum(1), 1e-9)
    ap = q[:, None, :] - a[None]
    t = np.clip((ap * d[None]).sum(2) / ll, 0, 1)
    dif = ap - t[:, :, None] * d[None]
    e = np.sqrt((dif * dif).sum(2))
    i = e.argmin(1)
    return e[np.arange(len(q)), i], i


def innen(p, q):
    x, y = q[:, 0], q[:, 1]
    r = np.zeros(len(q), bool)
    n = len(p)
    j = n - 1
    for i in range(n):
        xi, yi = p[i]
        xj, yj = p[j]
        if abs(yj - yi) > 1e-12:
            k = ((yi > y) != (yj > y)) & (x < (xj - xi) * (y - yi) / (yj - yi) + xi)
            r ^= k
        j = i
    return r


def fuellung(p, rand, zelle, max_n):
    """Zerlegt das Innere eines Umrisses in wenige Rechtecke ohne Ueberlappung."""
    x0, y0 = p.min(0)
    x1, y1 = p.max(0)
    while (x1 - x0) / zelle * (y1 - y0) / zelle > 5200:
        zelle *= 1.25
    nx, ny = max(1, int(math.ceil((x1 - x0) / zelle))), max(1, int(math.ceil((y1 - y0) / zelle)))
    ox = (x0 + x1) / 2 - nx * zelle / 2
    oy = (y0 + y1) / 2 - ny * zelle / 2
    gx = ox + (np.arange(nx) + 0.5) * zelle
    gy = oy + (np.arange(ny) + 0.5) * zelle
    xx, yy = np.meshgrid(gx, gy)
    q = np.column_stack([xx.ravel(), yy.ravel()])
    dist, _ = abstand(p, q)
    drin = innen(p, q)
    s = np.where(drin, dist, -dist).reshape(ny, nx)
    erlaubt = s > zelle * 0.72 + 0.08
    ziel = s > rand * 0.8
    if not ziel.any():
        return []
    frei = erlaubt.copy()
    offen = ziel & frei
    aus = []
    gesamt = offen.sum()
    while offen.sum() > max(1, gesamt * 0.012) and len(aus) < max_n:
        best = None
        # groesstes Rechteck nach offener Zielflaeche
        hoch = np.zeros(nx, int)
        cum = np.vstack([np.zeros((1, nx), int), offen.cumsum(0)])
        for r in range(ny):
            hoch = np.where(frei[r], hoch + 1, 0)
            stapel = []
            for c in range(nx + 1):
                h = hoch[c] if c < nx else 0
                start = c
                while stapel and stapel[-1][1] > h:
                    s0, hh = stapel.pop()
                    zahl = int((cum[r + 1, s0:c] - cum[r + 1 - hh, s0:c]).sum())
                    groesse = zahl - 0.15 * (hh * (c - s0) - zahl) - 0.4 * (hh + c - s0) * 0.1
                    if zahl > 0 and (best is None or groesse > best[0]):
                        best = (groesse, r + 1 - hh, s0, r + 1, c)
                    start = s0
                if h > 0 and (not stapel or stapel[-1][1] < h):
                    stapel.append((start, h))
        if best is None:
            break
        _, r0, c0, r1, c1 = best
        frei[r0:r1, c0:c1] = False
        offen[r0:r1, c0:c1] = False
        aus.append((ox + c0 * zelle, oy + r0 * zelle, ox + c1 * zelle, oy + r1 * zelle))
    return aus


# ---------------------------------------------------------------- Profile (gemalte Fasen)

def _fase(q, p, breite, staerke, licht):
    d, i = abstand(p, q)
    b = np.roll(p, -1, axis=0) - p
    n = np.column_stack([b[:, 1], -b[:, 0]])
    n = n / np.maximum(np.linalg.norm(n, axis=1), 1e-9)[:, None]
    l = n[i] @ licht
    return d, np.where(d < breite, staerke * l, 0.0)


def prof_flach(breite=0.8, staerke=0.2, rand=0.06):
    def f(q, p, licht):
        d, t = _fase(q, p, breite, staerke, licht)
        return t + np.where(d < 0.45, rand, 0)
    return f


def prof_klinge(breite=1.3, staerke=0.17, schneide=0.2, kehle=0.0, mitte=None, kehle_von=-99, kehle_bis=99, grat=0.0):
    """Klinge mit heller Schneide, schraeger Fase und wahlweise Hohlkehle oder Grat."""
    def f(q, p, licht):
        d, t = _fase(q, p, breite, staerke, licht)
        t = t + np.where(d < 0.42, schneide, 0) - np.where((d >= breite) & (d < breite + 0.5), 0.07, 0)
        xm = mitte(q[:, 1]) if mitte is not None else 0.0
        dx = q[:, 0] - xm
        if kehle > 0:
            drin = (np.abs(dx) < kehle) & (q[:, 1] > kehle_von) & (q[:, 1] < kehle_bis) & (d > 0.7)
            t = t + np.where(drin, -0.2 - 0.2 * np.sign(licht[0]) * np.clip(dx / kehle, -1, 1), 0)
        if grat > 0:
            t = t + np.where((np.abs(dx) < grat) & (d > 0.7), np.where(dx * licht[0] > 0, 0.12, -0.12), 0)
        return t
    return f


# ---------------------------------------------------------------- Backen

class Flaeche:
    __slots__ = ("kasten", "seite", "nw", "nh", "P", "L", "N", "verdeckt", "ao", "bild", "ort", "umlauf")


def _in_kaesten(pts, ks):
    """Zaehlt, ob Punkte in irgendeinem Kasten liegen (je Kasten ein Vektor)."""
    c = np.array([k.c for k in ks])
    h = np.array([k.h for k in ks])
    R = np.array([k.R for k in ks])
    return c, h, R


def drin_maske(pts, c, h, R, eps=0.0):
    aus = np.zeros(len(pts), bool)
    for j in range(len(c)):
        d = pts - c[j]
        grob = np.abs(d).max(1) < np.linalg.norm(h[j]) + 0.1
        if not grob.any():
            continue
        idx = np.nonzero(grob)[0]
        l = np.abs(d[idx] @ R[j])
        aus[idx] |= (l < h[j] + eps).all(1)
    return aus


def _drehgruppe():
    aus = []
    for p in ((0, 1, 2), (0, 2, 1), (1, 0, 2), (1, 2, 0), (2, 0, 1), (2, 1, 0)):
        for v in range(8):
            m = np.zeros((3, 3))
            for i in range(3):
                m[i, p[i]] = -1.0 if v >> i & 1 else 1.0
            if np.linalg.det(m) > 0:
                aus.append(m)
    return sorted(aus, key=lambda m: -np.trace(m))


DREHGRUPPE = _drehgruppe()


def normalisieren(form):
    """Tauscht Achsen gedrehter Quader so, dass die Restdrehung moeglichst klein ist."""
    for k in form.k:
        if k.nur or k.mat.ganz:
            continue
        best, wert = None, np.trace(k.R) + 1e-6
        for P in DREHGRUPPE:
            t = np.trace(k.R @ P.T)
            if t > wert:
                best, wert = P, t + 1e-6
        if best is not None:
            k.R = k.R @ best.T
            k.B = k.B @ best.T
            k.h = np.abs(best) @ k.h


def entflackern(form, runden=8):
    """Findet Flaechen in derselben Ebene, die sich ueberdecken, und verschiebt eine davon ein wenig."""
    ks = form.k

    def seiten(i, a=None):
        k = ks[i]
        for name, ax, s, (ua, us), (va, vs) in SEITEN:
            if (a is not None and ax != a) or (k.nur and name not in k.nur):
                continue
            n = k.R[:, ax] * s
            c = k.c + n * k.h[ax]
            yield i, ax, n, n @ c, c, k.R[:, ua], k.R[:, va], k.h[ua], k.h[va]

    alle = [f for i in range(len(ks)) for f in seiten(i)]
    N = np.array([f[2] for f in alle])
    C = np.array([f[4] for f in alle])
    K = np.array([f[0] for f in alle])

    def streit(f, ohne):
        m = (N @ f[2] > 0.9995) & (np.abs((C - f[4]) @ f[2]) < 0.012) & (K != ohne)
        for j in np.nonzero(m)[0]:
            g = alle[j]
            if rechteck_schnitt(f[4], f[5], f[6], f[7], f[8], g[4], g[5], g[6], g[7], g[8]):
                return j
        return -1

    offen = 0
    for runde in range(runden):
        offen = streitfaelle = 0
        moeglich = ((N @ N.T > 0.9995) & (np.abs(N @ C.T - (N * C).sum(1)[:, None]) < 0.012) & (K[:, None] != K[None])).any(1)
        for x in np.nonzero(moeglich)[0]:
            f = alle[x]
            j = streit(f, f[0])
            if j < 0:
                continue
            streitfaelle += 1
            g = alle[j]
            # die kleinere Flaeche weicht aus
            wer = f if f[7] * f[8] <= g[7] * g[8] else g
            i, a = wer[0], wer[1]
            h0 = ks[i].h[a]
            geklappt = False
            for d in (-0.018, 0.018, -0.034, 0.034, -0.05, 0.05, -0.068, 0.068, -0.086, 0.086, 0.11, -0.11, 0.135, 0.16):
                if h0 + d < 0.03:
                    continue
                ks[i].h[a] = h0 + d
                if all(streit(q, i) < 0 for q in seiten(i, a)):
                    geklappt = True
                    break
            if not geklappt:
                ks[i].h[a] = h0
                offen += 1
                continue
            for y in np.nonzero(K == i)[0]:
                for q in seiten(i, alle[y][1]):
                    if (q[2] @ alle[y][2]) > 0.999:
                        alle[y] = q
                        N[y], C[y] = q[2], q[4]
        if not streitfaelle:
            return 0
    return offen


def unsichtbares_weg(form):
    """Entfernt Quader, die ganz in einem anderen deckenden Quader stecken."""
    weg = []
    for i, k in enumerate(form.k):
        e = k.ecken()
        for j, q in enumerate(form.k):
            if i == j or not q.mat.deckend:
                continue
            l = np.abs((e - q.c) @ q.R)
            if (l < q.h - 1e-3).all():
                weg.append(i)
                break
    form.k = [k for i, k in enumerate(form.k) if i not in set(weg)]


def rechteck_schnitt(c1, u1, v1, a1, b1, c2, u2, v2, a2, b2):
    """Ueberlappen sich zwei Rechtecke derselben Ebene merklich (Trennachsen)?"""
    d = c2 - c1
    for ax in (u1, v1, u2, v2):
        r1 = a1 * abs(u1 @ ax) + b1 * abs(v1 @ ax)
        r2 = a2 * abs(u2 @ ax) + b2 * abs(v2 @ ax)
        if abs(d @ ax) > r1 + r2 - 0.05:
            return False
    return True


def flaechen_sammeln(form, dichte):
    fl = []
    for k in form.k:
        for seite in SEITEN:
            name, a, s, (ua, us), (va, vs) = seite
            if k.nur and name not in k.nur:
                continue
            g = 2 * k.h
            nw = int(min(64, max(1, round(g[ua] * dichte))))
            nh = int(min(64, max(1, round(g[va] * dichte))))
            u = ((np.arange(nw) + 0.5) / nw * 2 - 1) * us
            v = ((np.arange(nh) + 0.5) / nh * 2 - 1) * vs
            uu, vv = np.meshgrid(u, v)
            L = np.zeros((nw * nh, 3))
            L[:, a] = s * k.h[a]
            L[:, ua] = uu.ravel() * k.h[ua]
            L[:, va] = vv.ravel() * k.h[va]
            f = Flaeche()
            f.kasten, f.seite, f.nw, f.nh, f.L = k, seite, nw, nh, L
            f.P = k.c + L @ k.R.T
            f.N = k.R[:, a] * s
            fl.append(f)
    return fl


def verdecken_und_ao(form, fl, dichte):
    dicht = [k for k in form.k if k.mat.deckend]
    c, h, R = _in_kaesten(None, dicht)
    if not len(c):
        for f in fl:
            f.verdeckt = np.zeros(len(f.P), bool)
            f.ao = np.zeros(len(f.P))
        return
    P = np.vstack([f.P for f in fl])
    N = np.vstack([np.repeat(f.N[None], len(f.P), 0) for f in fl])
    verd = drin_maske(P + N * 0.025, c, h, R, 0.0)
    sicht = np.nonzero(~verd)[0]
    ps, ns = P[sicht], N[sicht]
    ref = np.where(np.abs(ns[:, [1]]) < 0.9, np.array([[0, 1.0, 0]]), np.array([[1.0, 0, 0]]))
    t1 = np.cross(ns, ref)
    t1 /= np.linalg.norm(t1, axis=1)[:, None]
    t2 = np.cross(ns, t1)
    occ = np.zeros(len(ps))
    proben = [(0.45, 0, 0, 1.0)]
    for w in range(4):
        x, y = math.cos(math.pi / 2 * w + 0.5), math.sin(math.pi / 2 * w + 0.5)
        proben.append((0.35, 0.6 * x, 0.6 * y, 0.8))
        proben.append((0.9, 1.1 * x, 1.1 * y, 0.45))
    ges = sum(q[3] for q in proben)
    for hh, x, y, g in proben:
        occ += g * drin_maske(ps + ns * hh + t1 * x + t2 * y, c, h, R, 0.0)
    ao = np.zeros(len(P))
    ao[sicht] = occ / ges
    i = 0
    for f in fl:
        n = len(f.P)
        f.verdeckt, f.ao = verd[i:i + n], ao[i:i + n]
        i += n


class Umstand:
    """Alles, was ein Material ueber die Bildpunkte einer Flaeche wissen kann."""
    __slots__ = ("P", "Q", "L", "h", "N", "NQ", "achse", "nw", "nh", "i", "j", "seed", "dichte", "lang", "kasten", "ua", "va")


def malen(f, dichte, rng_seed):
    k = f.kasten
    name, a, s, (ua, us), (va, vs) = f.seite
    u = Umstand()
    u.P = f.P
    u.L = f.L
    u.Q = k.c0 + f.L @ k.B.T
    u.h = k.h
    u.N = f.N
    u.achse, u.nw, u.nh = a, f.nw, f.nh
    u.ua, u.va = ua, va
    u.i = np.tile(np.arange(f.nw), f.nh)
    u.j = np.repeat(np.arange(f.nh), f.nw)
    u.seed = (rng_seed + k.seed * 7919) & 0x7FFFFFFF
    u.dichte = dichte
    u.lang = int(np.argmax(k.h))
    u.kasten = k
    mat = k.mat
    n2 = np.array([f.N[0], f.N[1], abs(f.N[2])])
    d = 0.11 * float(n2 @ LICHT) * mat.licht_fl
    # Kantenglanz: Rand einer Flaeche hell, wenn die Nachbarflaeche zum Licht zeigt
    if mat.kante > 0 and not mat.umriss:
        kd = np.zeros(len(f.P))
        for (ax, rs, pos, nn) in ((ua, us, u.i, f.nw), (va, vs, u.j, f.nh)):
            if nn < 3:
                continue
            for seite, maske in ((-rs, pos == 0), (rs, pos == nn - 1)):
                r = k.R[:, ax] * seite
                g = float(np.array([r[0], r[1], abs(r[2])]) @ LICHT)
                kd = kd + np.where(maske, mat.kante * (g if g > 0 else g * 0.8) + mat.kante * 0.25, 0)
        d = d + kd
    return mat.malen(u, d, f.ao)


class Seite:
    """Ein 64er Blatt mit einfacher Rechteckpackung."""

    def __init__(self):
        self.frei = [(0, 0, 64, 64)]
        self.bild = np.zeros((64, 64, 4), np.uint8)

    def setze(self, w, h):
        best = None
        for (x, y, fw, fh) in self.frei:
            if w <= fw and h <= fh:
                g = (min(fw - w, fh - h), max(fw - w, fh - h))
                if best is None or g < best[0]:
                    best = (g, x, y)
        if best is None:
            return None
        _, x, y = best
        neu = []
        for (fx, fy, fw, fh) in self.frei:
            if x >= fx + fw or x + w <= fx or y >= fy + fh or y + h <= fy:
                neu.append((fx, fy, fw, fh))
                continue
            if x > fx:
                neu.append((fx, fy, x - fx, fh))
            if x + w < fx + fw:
                neu.append((x + w, fy, fx + fw - x - w, fh))
            if y > fy:
                neu.append((fx, fy, fw, y - fy))
            if y + h < fy + fh:
                neu.append((fx, y + h, fw, fy + fh - y - h))
        raus = []
        for i, r in enumerate(neu):
            if not any(j != i and r[0] >= q[0] and r[1] >= q[1] and r[0] + r[2] <= q[0] + q[2] and r[1] + r[3] <= q[1] + q[3]
                       and (r != q or j < i) for j, q in enumerate(neu)):
                raus.append(r)
        self.frei = raus
        return x, y


def backen(formen, name, dichten=(2.6, 2.2, 2.0, 1.7, 1.4, 1.2, 1.0, 0.8), max_seiten=2):
    """Malt alle Flaechen aller Zustaende und packt sie gemeinsam auf 64er Blaetter."""
    rs = saat(name) & 0x7FFFFFFF
    for dichte in dichten:
        je = {}
        texel = 0
        for z, form in formen.items():
            je[z] = flaechen_sammeln(form, dichte)
        texel = max(sum(f.nw * f.nh for f in fl if not f.kasten.mat.glut) for fl in je.values())
        if texel * 0.36 > max_seiten * 4096 and dichte != dichten[-1]:
            continue
        sicht = {}
        for z, form in formen.items():
            fl = je[z]
            verdecken_und_ao(form, fl, dichte)
            s = [f for f in fl if not f.verdeckt.all()]
            for f in s:
                if not f.kasten.mat.glut:
                    f.bild = malen(f, dichte, rs)
            sicht[z] = [f for f in s if f.kasten.mat.glut or f.bild[:, :, 3].any()]
        seiten = [Seite()]
        schon = {}
        ok = True
        alle = [f for s in sicht.values() for f in s if not f.kasten.mat.glut]
        for f in sorted(alle, key=lambda f: (-max(f.nw, f.nh), -f.nw * f.nh)):
            b = f.bild
            treffer = None
            for spx in (0, 1):
                for spy in (0, 1):
                    v = b[:, ::-1] if spx else b
                    v = v[::-1] if spy else v
                    key = (v.shape, v.tobytes())
                    if key in schon:
                        treffer = schon[key] + (spx, spy)
                        break
                if treffer:
                    break
            if treffer:
                nr, x, y, spx, spy = treffer
            else:
                spx = spy = 0
                ort = None
                for nr, seite in enumerate(seiten):
                    ort = seite.setze(f.nw, f.nh)
                    if ort:
                        break
                if not ort:
                    if len(seiten) >= max_seiten:
                        ok = False
                        break
                    seiten.append(Seite())
                    nr = len(seiten) - 1
                    ort = seiten[nr].setze(f.nw, f.nh)
                x, y = ort
                seiten[nr].bild[y:y + f.nh, x:x + f.nw] = b
                schon[(b.shape, b.tobytes())] = (nr, x, y)
            f.ort = (nr, x, y, spx, spy)
        if ok:
            return seiten, sicht, dichte
    raise RuntimeError(name + ": passt nicht auf " + str(max_seiten) + " Blaetter")


def _r(v, n=3):
    v = round(float(v), n)
    return int(v) if v == int(v) else v


def elemente(form, sichtbar, schieb, skala, texname, dichte):
    """Modellelemente im Spielformat."""
    je = {}
    for f in sichtbar:
        je.setdefault(id(f.kasten), []).append(f)
    aus = []
    texturen = {}
    for k in form.k:
        fs = je.get(id(k))
        if not fs:
            continue
        c = k.c * skala + schieb
        h = k.h * skala
        e = {"from": [_r(v) for v in c - h], "to": [_r(v) for v in c + h]}
        wx, wy, wz = (0.0 if abs(w) < 0.01 else w for w in winkel(k.R))
        if wx or wy or wz:
            rot = {"origin": [_r(v) for v in c]}
            einzeln = [(a, w) for a, w in (("x", wx), ("y", wy), ("z", wz)) if w]
            if len(einzeln) == 1:
                rot["axis"], rot["angle"] = einzeln[0][0], _r(einzeln[0][1], 3)
            else:
                rot["x"], rot["y"], rot["z"] = _r(wx, 3), _r(wy, 3), _r(wz, 3)
            e["rotation"] = rot
        if k.mat.licht:
            e["light_emission"] = int(k.mat.licht)
        faces = {}
        for f in fs:
            name = f.seite[0]
            if k.mat.glut:
                key = k.mat.glut
                g = 2 * k.h
                ua, va = f.seite[3][0], f.seite[4][0]
                gr = k.mat.kachel
                if k.mat.ganz:
                    uv = [0, 0, 16, 16]
                else:
                    tw = min(16.0, max(1.0, round(g[ua] * 16 / gr)))
                    th = min(16.0, max(1.0, round(g[va] * 16 / gr)))
                    s = saat(texname + str(k.seed) + name)
                    ox = (s % 997) % int(17 - tw) if tw < 16 else 0
                    oy = ((s >> 12) % 997) % int(17 - th) if th < 16 else 0
                    if key.startswith("rune_"):
                        ox, oy = ox // 4 * 4, oy // 4 * 4
                    uv = [ox, oy, ox + tw, oy + th]
                texturen[key] = key
                faces[name] = {"uv": [_r(v) for v in uv], "texture": "#" + key}
            else:
                nr, x, y, spx, spy = f.ort
                u0, v0, u1, v1 = x / 4, y / 4, (x + f.nw) / 4, (y + f.nh) / 4
                if spx:
                    u0, u1 = u1, u0
                if spy:
                    v0, v1 = v1, v0
                faces[name] = {"uv": [_r(v) for v in (u0, v0, u1, v1)], "texture": "#b" + str(nr)}
        e["faces"] = faces
        aus.append(e)
    return aus, texturen


def einpassen(form, kippe=None):
    """Verschiebung und Verkleinerung, damit alle Elemente in -16 bis 32 liegen."""
    lo, hi = form.grenzen()
    m = (lo + hi) / 2
    m[0] = 0 if abs(m[0]) < 10 else m[0]
    m[2] = 0 if abs(m[2]) < 10 else m[2]
    skala = 1.0
    for _ in range(40):
        schieb = 8 - m * skala
        ok = True
        for k in form.k:
            c = k.c * skala + schieb
            h = k.h * skala
            if (c - h < -15.95).any() or (c + h > 31.95).any():
                ok = False
                break
        if ok:
            return schieb, skala
        skala *= 0.97
    raise RuntimeError("zu gross")
