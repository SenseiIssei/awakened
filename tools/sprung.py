#!/usr/bin/env python3
"""
Bewegungs-Simulator fuer Vanilla-Spruenge (Stand 26.3, aus dem Spielcode abgelesen).

  python tools/sprung.py            Ergebnistabelle (Anteil gelungener Versuche)
  python tools/sprung.py neo       Neos um einen und zwei Bloecke, auf Bloecke und Leitern
  python tools/sprung.py bahn       Vergleichsbahnen fuer den Selbsttest der Java-Fassung

Gerechnet wird mit 20 Ticks je Sekunde, Spielerbox 0,6 x 1,8. Jedes Element wird
viele Male von einem "Menschen" versucht: er zielt ein paar Grad daneben, springt
nicht genau an der Kante ab und lenkt erst mit Verzoegerung nach. Der Anteil
gelungener Versuche sagt, wie schwer das Element ist.
"""
import math
import random
import sys

W, H = 0.3, 1.8
EPS = 1e-7
PX = 1 / 16.0


class Welt:
    """Bloecke als Kollisionsboxen je Zelle, dazu Leitern und Sonderbloecke."""

    def __init__(self):
        self.b = {}
        self.leiter = {}
        self.art = {}

    def voll(self, x, y, z, art=None, hoch=1.0):
        self.b[(x, y, z)] = [(x, y, z, x + 1, y + hoch, z + 1)]
        if art:
            self.art[(x, y, z)] = art

    def saeule(self, x, y, z, breit, hoch):
        """Mittig, breit in Pixeln, hoch in Pixeln."""
        r = breit / 32.0
        self.b[(x, y, z)] = [(x + .5 - r, y, z + .5 - r, x + .5 + r, y + hoch / 16.0, z + .5 + r)]

    def sprosse(self, x, y, z, face):
        """Leiter, die nach face zeigt (n: -z, s: +z, w: -x, o: +x)."""
        d = 3 * PX
        box = {'n': (x, y, z + 1 - d, x + 1, y + 1, z + 1), 's': (x, y, z, x + 1, y + 1, z + d),
               'w': (x + 1 - d, y, z, x + 1, y + 1, z + 1), 'o': (x, y, z, x + d, y + 1, z + 1)}[face]
        self.b[(x, y, z)] = [box]
        self.leiter[(x, y, z)] = face

    def boxen(self, x0, y0, z0, x1, y1, z1):
        out = []
        # Zaeune und Mauern ragen nach oben aus ihrer Zelle
        for i in range(math.floor(x0), math.floor(x1) + 1):
            for k in range(math.floor(z0), math.floor(z1) + 1):
                for j in range(math.floor(y0) - 1, math.floor(y1) + 1):
                    v = self.b.get((i, j, k))
                    if v:
                        out.extend(v)
        return out


def zelle(x, y, z):
    return (math.floor(x), math.floor(y), math.floor(z))


class Koerper:
    def __init__(self, w, x, y, z):
        self.w = w
        self.x, self.y, self.z = x, y, z
        self.vx = self.vy = self.vz = 0.0
        self.boden = True
        self.wand = False
        self.pause = 0
        self.gelandet = None

    def klon(self):
        k = Koerper(self.w, self.x, self.y, self.z)
        k.__dict__.update(self.__dict__)
        return k

    def klettert(self):
        return zelle(self.x, self.y, self.z) in self.w.leiter

    def reibung(self):
        a = self.w.art.get(zelle(self.x, self.y - 0.500001, self.z))
        return {'eis': 0.98, 'blaueis': 0.989, 'schleim': 0.8}.get(a, 0.6)

    @staticmethod
    def _achse(bx, boxen, a, d):
        """Bewegung d entlang Achse a (0 x, 1 y, 2 z), bis eine Box im Weg ist."""
        if abs(d) < EPS:
            return 0.0
        o1, o2 = [(1, 2), (0, 2), (0, 1)][a]
        for q in boxen:
            if bx[o1 + 3] - EPS <= q[o1] or bx[o1] + EPS >= q[o1 + 3] or bx[o2 + 3] - EPS <= q[o2] or bx[o2] + EPS >= q[o2 + 3]:
                continue
            if d > 0 and bx[a + 3] <= q[a] + EPS:
                d = min(d, q[a] - bx[a + 3])
            elif d < 0 and bx[a] >= q[a + 3] - EPS:
                d = max(d, q[a + 3] - bx[a])
            if abs(d) < EPS:
                return 0.0
        return d

    def _stoss(self, d):
        x0, y0, z0 = self.x - W, self.y, self.z - W
        bx = [x0, y0, z0, self.x + W, self.y + H, self.z + W]
        boxen = self.w.boxen(min(bx[0], bx[0] + d[0]) - .01, min(bx[1], bx[1] + d[1]) - .01, min(bx[2], bx[2] + d[2]) - .01,
                             max(bx[3], bx[3] + d[0]) + .01, max(bx[4], bx[4] + d[1]) + .61, max(bx[5], bx[5] + d[2]) + .01)
        if not boxen:
            return d

        def fahren(bx, d):
            bx = list(bx)
            out = [0.0, 0.0, 0.0]
            for a in ((1, 2, 0) if abs(d[0]) < abs(d[2]) else (1, 0, 2)):
                m = self._achse(bx, boxen, a, d[a])
                out[a] = m
                bx[a] += m
                bx[a + 3] += m
            return out
        m = fahren(bx, d)
        auf = m[1] != d[1] and d[1] < 0
        if (auf or self.boden) and (m[0] != d[0] or m[2] != d[2]):
            g = list(bx)
            if auf:
                g[1] += m[1]
                g[4] += m[1]
            hs = sorted({round(q[k] - g[1], 9) for q in boxen for k in (1, 4) if 0 <= q[k] - g[1] <= 0.6})
            for h in hs:
                if h == m[1]:
                    continue
                s = fahren(g, [d[0], h, d[2]])
                if s[0] ** 2 + s[2] ** 2 > m[0] ** 2 + m[2] ** 2:
                    return [s[0], s[1] + g[1] - bx[1], s[2]]
        return m

    def tick(self, yaw, vor=0.0, sprung=False, sprint=False, schleich=False):
        if self.pause > 0:
            self.pause -= 1
        if self.vx ** 2 + self.vz ** 2 < 9e-6:
            self.vx = self.vz = 0.0
        if abs(self.vy) < 0.003:
            self.vy = 0.0
        si, co = math.sin(math.radians(yaw)), math.cos(math.radians(yaw))
        if sprung:
            if self.boden and self.pause == 0:
                self.vy = max(0.42, self.vy)
                if sprint:
                    self.vx -= si * 0.2
                    self.vz += co * 0.2
                self.pause = 10
        else:
            self.pause = 0
        fr = self.reibung() if self.boden else 1.0
        if self.boden:
            tempo = 0.13 if sprint else 0.1
            if fr > 0.6:
                tempo *= 0.21600002 / fr ** 3
        else:
            tempo = 0.026 if sprint else 0.02
        v = vor * 0.98 * (0.3 if schleich else 1) * tempo
        self.vx -= si * v
        self.vz += co * v
        if self.klettert():
            self.vx = max(-.15, min(.15, self.vx))
            self.vz = max(-.15, min(.15, self.vz))
            self.vy = max(-.15, self.vy)
            if self.vy < 0 and schleich:
                self.vy = 0.0
        d = [self.vx, self.vy, self.vz]
        m = self._stoss(d)
        self.x += m[0]
        self.y += m[1]
        self.z += m[2]
        kx, kz = abs(d[0] - m[0]) > 1e-5, abs(d[2] - m[2]) > 1e-5
        self.wand = kx or kz
        ky = d[1] != m[1]
        self.boden = ky and d[1] < 0
        unter = self.w.art.get(zelle(self.x, self.y - 0.2, self.z))
        if kx:
            self.vx = 0.0
        if kz:
            self.vz = 0.0
        if ky:
            if self.boden and unter == 'schleim' and -self.vy > 0.08 and not schleich:
                t = m[1] / self.vy
                self.vy = (t * 0.08 - self.vy) * (1 + t * (0.98 - 1))
            else:
                self.vy = 0.0
        if (self.wand or sprung) and self.klettert():
            self.vy = 0.2
        self.vy = (self.vy - 0.08) * 0.98
        self.vx *= fr * 0.91
        self.vz *= fr * 0.91
        if self.boden and unter == 'schleim' and abs(self.vy) < 0.1 and not schleich:
            s = 0.4 + abs(self.vy) * 0.2
            self.vx *= s
            self.vz *= s


# ── Ziele und der "Mensch" ────────────────────────────────────────────────

class Ziel:
    """Trittflaeche (Box) oder Leiterzellen."""

    def __init__(self, box=None, leitern=None, p=None):
        self.box, self.leitern = box, leitern
        if p:
            self.p = p
        elif box:
            self.p = ((box[0] + box[3]) / 2, (box[2] + box[5]) / 2)
        else:
            self.p = (leitern[0][0] + .5, leitern[0][2] + .5)
        self.hoch = box[4] if box else min(c[1] for c in leitern) + .5

    def da(self, k):
        if self.leitern:
            return zelle(k.x, k.y, k.z) in self.leitern
        b = self.box
        return k.boden and abs(k.y - b[4]) < .01 and b[0] - W < k.x < b[3] + W and b[2] - W < k.z < b[5] + W


def blick(dx, dz):
    return math.degrees(math.atan2(-dx, dz))


def kante(box, px, pz, rx, rz):
    """Wie weit die Mitte in Richtung r noch laufen kann, bis die Fuesse von der Flaeche rutschen."""
    t = 1e9
    if rx > 1e-6:
        t = min(t, (box[3] + W - px) / rx)
    elif rx < -1e-6:
        t = min(t, (box[0] - W - px) / rx)
    if rz > 1e-6:
        t = min(t, (box[5] + W - pz) / rz)
    elif rz < -1e-6:
        t = min(t, (box[2] - W - pz) / rz)
    return t


def ueber(k, hoch, dx, dz, dist):
    """Wie weit die Landung auf Hoehe hoch ohne weitere Eingabe ueber das Ziel hinausgeht."""
    y, vy, n, fx, fz, vx, vz = k.y, k.vy, 0, 0.0, 0.0, k.vx, k.vz
    while (vy > 0 or y > hoch) and n < 40:
        y += vy
        vy = (vy - .08) * .98
        fx += vx
        fz += vz
        vx *= .91
        vz *= .91
        n += 1
    return (fx * dx + fz * dz) / (dist or 1) - dist


def fangen(k, ziel):
    """Auf der Trittflaeche gelandet: gegenhalten und zur Mitte."""
    px, pz = ziel.p[0] - k.x, ziel.p[1] - k.z
    zur = math.hypot(px, pz)
    v = math.hypot(k.vx, k.vz)
    if v > 0.06 and (k.vx * px + k.vz * pz <= 0 or zur < 0.3):
        k.tick(blick(-k.vx, -k.vz), 1)
    elif zur > 0.25:
        k.tick(blick(px, pz), 0.4)
    else:
        k.tick(0, 0)


# Plan vom Block aus: (Startversatz quer, Laufwinkel, Luftwinkel, Ticks davon, Zielversatz quer[, Absprung so weit vor der Kante])
GERADE = (0.0, 0, 0, 0, 0.0)


def flug(w, start, ziel, plan, rnd, noise=1.0, unten=-7.0, spur=None):
    q0, wl, w1, n1, zv = plan[:5]
    am = plan[5] if len(plan) > 5 else 0.17
    mx, mz = (start[0] + start[3]) / 2, (start[2] + start[5]) / 2
    zx, zz = ziel.p
    bx, bz = zx - mx, zz - mz
    l = math.hypot(bx, bz) or 1
    bx, bz = bx / l, bz / l
    grund = blick(bx, bz)
    nx, nz = -bz, bx
    zx, zz = zx + nx * zv, zz + nz * zv
    lx = -math.sin(math.radians(grund + wl))
    lz = math.cos(math.radians(grund + wl))
    breit = min(kante(start, mx, mz, nx, nz), kante(start, mx, mz, -nx, -nz))
    quer = max(-breit + .03, min(breit - .03, q0 * breit + rnd.gauss(0, 0.06) * noise))
    sx, sz = mx + nx * quer, mz + nz * quer
    hinten = max(0, kante(start, sx, sz, -lx, -lz) - 0.1 - rnd.random() * 0.15 * noise)
    k = Koerper(w, sx - lx * hinten, start[4], sz - lz * hinten)
    ab = max(0.015, rnd.gauss(am, 0.09 * noise))
    s1, s2 = rnd.gauss(0, 2.4) * noise, rnd.gauss(0, 2.4) * noise
    n1 = n1 + (rnd.choice((-1, 0, 0, 1)) if noise and n1 else 0)
    irr = 1 + rnd.gauss(0, 0.07) * noise
    gesprungen = False
    luft = stand = 0
    for t in range(140):
        if spur is not None:
            spur.append((round(k.x, 3), round(k.y, 3), round(k.z, 3)))
        if not gesprungen:
            rest = kante(start, k.x, k.z, lx, lz)
            v = math.hypot(k.vx, k.vz)
            gesprungen = rest - v * .6 <= ab + .12 or rest <= ab + .05
            k.tick(grund + wl + s1, 1, gesprungen, not k.wand)
            if k.boden is False and not gesprungen and t > 2:
                return False
            continue
        luft += 1
        dx, dz = zx - k.x, zz - k.z
        dist = math.hypot(dx, dz)
        if ziel.da(k):
            if ziel.leitern:
                return True
            stand += 1
            if stand >= 8:
                return True
            fangen(k, ziel)
            continue
        stand = 0
        if k.boden and luft > 1:
            return False
        if luft <= n1:
            k.tick(grund + w1 + s1, 1, False, not k.wand)
            continue
        vor = 1
        if ziel.box and luft >= 3:
            u = ueber(k, ziel.hoch, dx, dz, dist) * irr
            vor = -1 if u > .3 else 0 if u > 0 else 1
        k.tick((blick(dx, dz) if dist > .05 else grund) + s2, vor, False, vor > 0 and not k.wand)
        if k.y < min(start[4], ziel.hoch) + unten:
            return False
    return False


# Plan von der Leiter aus: (Winkel gegen die Wandnormale, Ticks davon, Sprungtaste so lange in der Luft, Sprint, Zielversatz)
def leiterflug(w, zellen, face, hoehe, ziel, plan, rnd, noise=1.0, unten=-8.0, spur=None):
    w1, n1, los, sprint, zv = plan
    c = zellen[0]
    ox, oz = {'n': (0, -1), 's': (0, 1), 'w': (-1, 0), 'o': (1, 0)}[face]
    k = Koerper(w, c[0] + .5 - ox * 0.0125, hoehe - abs(rnd.gauss(0, 0.07)) * noise, c[2] + .5 - oz * 0.0125)
    k.boden = False
    zx, zz = ziel.p
    l = math.hypot(zx - k.x, zz - k.z) or 1
    nx, nz = -(zz - k.z) / l, (zx - k.x) / l
    zx, zz = zx + nx * zv, zz + nz * zv
    grund = blick(ox, oz)
    s1, s2 = rnd.gauss(0, 3) * noise, rnd.gauss(0, 3) * noise
    n1 = n1 + (rnd.choice((-1, 0, 0, 1)) if noise and n1 else 0)
    for i in range(1 + int(rnd.random() * 2 * noise)):
        k.tick(grund, 0, False, False, True)
    luft = stand = 0
    weg = False
    for t in range(150):
        if spur is not None:
            spur.append((round(k.x, 3), round(k.y, 3), round(k.z, 3)))
        weg = weg or zelle(k.x, k.y, k.z) not in zellen
        luft += weg
        dx, dz = zx - k.x, zz - k.z
        dist = math.hypot(dx, dz) or 1
        if ziel.da(k):
            if ziel.leitern:
                return True
            stand += 1
            if stand >= 8:
                return True
            fangen(k, ziel)
            continue
        stand = 0
        if weg and k.boden and luft > 1:
            return False
        sp = not weg or luft < los
        if t < n1:
            k.tick(grund + w1 + s1, 1, sp, sprint and not k.wand)
        else:
            vor = 1
            if ziel.box and weg:
                u = ueber(k, ziel.hoch, dx, dz, dist)
                vor = -1 if u > .35 else 0 if u > .05 else 1
            k.tick(blick(dx, dz) + s2, vor, sp, sprint and vor > 0 and not k.wand)
        if k.y < hoehe + unten:
            return False
    return False


def verfeinern(lauf, n=150, roh=5000):
    """Schwere Elemente (Neos): freie Suche nach dem besten Plan, dann Feinschliff mit Fehlern."""
    r = random.Random(21)
    gut = []
    for i in range(roh):
        s = r.choice((-1, 1))
        p = (s * r.uniform(.3, 1), s * r.uniform(-5, 38), s * r.uniform(-70, 45), r.randrange(0, 13), s * r.uniform(-.5, .7), r.choice((.1, .2, .35, .5, .7, .9)))
        if lauf(p, FEST, 0):
            gut.append(p)
            if len(gut) >= 40:
                break
    if not gut:
        return (0.0, None)

    def wert(p, n=40):
        q = random.Random(31)
        return sum(lauf(p, q, 1) for _ in range(n)) / n
    best = max((wert(p), p) for p in gut)
    for i in range(150):
        p = best[1]
        c = (p[0] + r.gauss(0, .12), p[1] + r.gauss(0, 5), p[2] + r.gauss(0, 7), max(0, p[3] + r.choice((-1, 0, 0, 1))), p[4] + r.gauss(0, .1), max(.05, p[5] + r.gauss(0, .08)))
        w = wert(c)
        if w > best[0]:
            best = (w, c)
    q = random.Random(5)
    return (sum(lauf(best[1], q, 1) for _ in range(n)) / n, tuple(round(x, 2) for x in best[1]))


FEST = random.Random(1)
QUER = (0.0, .45, -.45, .9, -.9)


def plaene_block():
    yield GERADE
    for zv in (.2, -.2):
        yield (0, 0, 0, 0, zv)
    r = random.Random(3)
    alle = [(q, wl, w1, n1, zv) for q in QUER for wl in (0, 12, -12, 25, -25) for w1 in (0, 12, -12, 25, -25, 45, -45)
            for n1 in (2, 4, 6, 8, 10) for zv in (0, .25, -.25, .45, -.45)]
    r.shuffle(alle)
    yield from alle


def plaene_leiter():
    r = random.Random(3)
    alle = [(w1, n1, los, sp, zv) for w1 in (0, 30, -30, 60, -60, 85, -85) for n1 in (0, 3, 5, 7, 9, 12, 16) for los in (0, 3) for sp in (False, True) for zv in (0, .25, -.25)]
    r.shuffle(alle)
    yield (0, 0, 0, False, 0)
    yield from alle


def beste(lauf, plaene, grenze, n, spalte=10):
    """Plan suchen (ohne Fehler), die besten mit Fehlern pruefen; liefert (Anteil, Plan)."""
    gut = []
    for i, p in enumerate(plaene):
        if i >= grenze or len(gut) >= spalte:
            break
        if lauf(p, FEST, 0):
            gut.append(p)
    best = (0.0, None)
    for p in gut:
        r = random.Random(11)
        q = sum(lauf(p, r, 1) for _ in range(24)) / 24
        if q > best[0]:
            best = (q, p)
        if q > .97:
            break
    if best[1] is None:
        return (0.0, None)
    r = random.Random(5)
    return (sum(lauf(best[1], r, 1) for _ in range(n)) / n, best[1])


# ── Szenen ────────────────────────────────────────────────────────────────

def block(x, y, z):
    return (x, y, z, x + 1, y + 1, z + 1)


def vom_block(w, s, z, unten=-7.0):
    return ('b', lambda p, r, noise: flug(w, s, z, p, r, noise, unten))


def von_leiter(w, a, f, h, z):
    return ('l', lambda p, r, noise: leiterflug(w, a, f, h, z, p, r, noise))


def luecke(gap, dy, seit=0, lauf=1, art=None, decke=None):
    w = Welt()
    for i in range(lauf):
        w.voll(0, 0, -i, art)
    w.voll(seit, dy, gap + 1)
    if decke is not None:
        for zz in range(-1, gap + 3):
            for xx in (-1, 0, 1):
                if decke == 2.5:
                    w.b[(xx, 3, zz)] = [(xx, 3.5, zz, xx + 1, 4, zz + 1)]
                else:
                    w.voll(xx, 1 + int(decke), zz)
    return vom_block(w, (0, 0, 1 - lauf, 1, 1, 1), Ziel(block(seit, dy, gap + 1)))


def zur_leiter(gap, unten, hoch, seite='vorn', versatz=0, decke=None):
    """Block zu freistehender Saeule mit Leiter; gap = Luftbloecke bis zur Leiterzelle, unten = unterste Sprosse (1 = Fusshoehe)."""
    w = Welt()
    w.voll(0, 0, 0)
    if seite == 'vorn':
        l, s, f = (versatz, gap + 1), (versatz, gap + 2), 'n'
    elif seite == 'quer':
        l, s, f = (versatz, gap + 1), (versatz + 1, gap + 1), 'w'
    else:
        l, s, f = (versatz, gap + 2), (versatz, gap + 1), 's'
    for y in range(unten - 2, unten + hoch + 1):
        w.voll(s[0], y, s[1])
    for i in range(hoch):
        w.sprosse(l[0], unten + i, l[1], f)
    if decke:
        for zz in range(-1, gap + 1):
            w.voll(0, 1 + decke, zz)
    p = {'vorn': (l[0] + .5, l[1] + .75), 'quer': (l[0] + .5, l[1] + .5), 'hinten': (l[0] + .5, l[1] + .4)}[seite]
    return vom_block(w, block(0, 0, 0), Ziel(leitern=[(l[0], unten + i, l[1]) for i in range(hoch)], p=p))


def leiter_leiter(gap, dh, lang=4, versatz=0):
    """Zwei Saeulen gegenueber; gap Luftzellen zwischen den Leitern, dh = oberste Zielsprosse gegen oberste Startsprosse."""
    w = Welt()
    a = [(0, i, 0) for i in range(6)]
    for c in a:
        w.sprosse(*c, 's')
        w.voll(c[0], c[1], -1)
    b = [(versatz, 5 + dh - lang + 1 + i, gap + 1) for i in range(lang)]
    for c in b:
        w.sprosse(*c, 'n')
        w.voll(c[0], c[1], gap + 2)
    return von_leiter(w, a, 's', 5.75, Ziel(leitern=b, p=(versatz + .5, gap + 1.75)))


def leiter_ecke(dh, lang=3):
    """Um die Ecke derselben Saeule: von der Sued- auf die Ostseite; dh = oberste Zielsprosse gegen oberste Startsprosse."""
    w = Welt()
    for i in range(-6, 10):
        w.voll(0, i, 0)
    a = [(0, i, 1) for i in range(5)]
    for c in a:
        w.sprosse(*c, 's')
    b = [(1, 4 + dh - lang + 1 + i, 0) for i in range(lang)]
    for c in b:
        w.sprosse(*c, 'o')
    return von_leiter(w, a, 's', 4.75, Ziel(leitern=b, p=(1.35, .5)))


def leiter_gegenseite(dh, lang=3):
    """Ganz herum auf die Rueckseite derselben Saeule."""
    w = Welt()
    for i in range(-6, 10):
        w.voll(0, i, 0)
    a = [(0, i, 1) for i in range(5)]
    for c in a:
        w.sprosse(*c, 's')
    b = [(0, 4 + dh - lang + 1 + i, -1) for i in range(lang)]
    for c in b:
        w.sprosse(*c, 'n')
    return von_leiter(w, a, 's', 4.75, Ziel(leitern=b, p=(.6, -.4)))


def leiter_quer(gap, dh, lang=3):
    """Leiter zu Leiter an derselben Wand, gap Wandbloecke dazwischen."""
    w = Welt()
    for x in range(-2, 8):
        for y in range(-7, 11):
            w.voll(x, y, 0)
    a = [(0, i, 1) for i in range(5)]
    for c in a:
        w.sprosse(*c, 's')
    b = [(gap + 1, 4 + dh - lang + 1 + i, 1) for i in range(lang)]
    for c in b:
        w.sprosse(*c, 's')
    return von_leiter(w, a, 's', 4.75, Ziel(leitern=b, p=(gap + 1.5, 1.5)))


def leiter_block(gap, dy):
    """Von der Leiter auf einen Block gegenueber; dy = Oberkante gegen Oberkante der obersten Sprosse."""
    w = Welt()
    a = [(0, i, 0) for i in range(6)]
    for c in a:
        w.sprosse(*c, 's')
        w.voll(c[0], c[1], -1)
    w.voll(0, 5 + dy, gap + 1)
    return von_leiter(w, a, 's', 5.75, Ziel(block(0, 5 + dy, gap + 1)))


def sprosse_sprosse(dx, dy):
    """Einzelne Sprossen an einer Wand: auf der Oberkante stehen, zur naechsten springen (dx seitlich, dy hoch)."""
    w = Welt()
    for x in range(-3, 9):
        for y in range(-4, 11):
            w.voll(x, y, 0)
    w.sprosse(0, 0, 1, 's')
    w.sprosse(dx, dy, 1, 's')
    return vom_block(w, (0, 0, 1, 1, 1, 1 + 3 * PX), Ziel(leitern=[(dx, dy, 1)], p=(dx + .5, 1.35)))


def neo(dick, dy=0, lauf=1, ziel='block', vor=0, nach=0):
    """
    Um einen Pfosten (dick Bloecke tief) herum, Landung direkt dahinter. vor/nach = Luft vor und hinter dem Pfosten,
    lauf = Laenge der Anlaufflaeche. ziel: block, leiter (Saeule hinter dem Pfosten, Leiter zum Spieler),
    rueck (Leiter auf der Rueckseite des Pfostens selbst).
    """
    w = Welt()
    for i in range(lauf):
        w.voll(0, 0, -i)
    for i in range(dick):
        for y in range(-3, 6):
            w.voll(0, y, 1 + vor + i)
    n = 1 + vor + dick + nach
    s = (0, 0, 1 - lauf, 1, 1, 1)
    if ziel == 'block':
        w.voll(0, dy, n)
        z = Ziel(block(0, dy, n))
    elif ziel == 'leiter':
        zellen = [(0, dy + i, n) for i in range(1, 4)]
        for c in zellen:
            w.sprosse(*c, 'n')
            w.voll(c[0], c[1], n + 1)
        z = Ziel(leitern=zellen, p=(.5, n + .5))
    else:
        zellen = [(0, dy + i, n) for i in range(1, 4)]
        for c in zellen:
            w.sprosse(*c, 's')
        z = Ziel(leitern=zellen, p=(.6, n + .4))
    return vom_block(w, s, z)


def fenster(vor, nach, hoch, unten, art='block', dy=0):
    """Wand mit Fenster (1 breit, hoch Bloecke, Unterkante unten ueber der Standflaeche) quer im Weg."""
    w = Welt()
    w.voll(0, 0, 0)
    zw = vor + 1
    for x in range(-3, 4):
        for y in range(-3, 8):
            lo, hi = 1 + unten, 1 + unten + hoch
            if x == 0 and lo <= y < hi:
                if y + 1 > hi:
                    w.b[(x, y, zw)] = [(x, y + .5, zw, x + 1, y + 1, zw + 1)]
                continue
            w.voll(x, y, zw)
    zz = zw + nach + 1
    if art == 'block':
        w.voll(0, dy, zz)
        z = Ziel(block(0, dy, zz))
    else:
        zellen = [(0, dy + y, zz) for y in range(4)]
        for c in zellen:
            w.sprosse(*c, 'n')
            w.voll(c[0], c[1], zz + 1)
        z = Ziel(leitern=zellen, p=(.5, zz + .75))
    return vom_block(w, block(0, 0, 0), z)


def schmal(breit, hoch, gap, dy=0, start='schmal'):
    """Schmale Trittflaeche: Pfosten breit Pixel, Oberkante hoch Pixel."""
    w = Welt()
    h, r0 = hoch / 16.0, breit / 32.0
    if start == 'schmal':
        w.saeule(0, 0, 0, breit, hoch)
        s = (.5 - r0, 0, .5 - r0, .5 + r0, h, .5 + r0)
    else:
        w.voll(0, 0, 0)
        s = block(0, 0, 0)
    w.saeule(0, dy, gap + 1, breit, hoch)
    return vom_block(w, s, Ziel((.5 - r0, dy, gap + 1.5 - r0, .5 + r0, dy + h, gap + 1.5 + r0)))


def schleim(fall, gap, rauf, gap2):
    """Hinunter auf Schleim (fall tiefer, gap Luft), zurueckfedern auf einen Block rauf ueber dem Schleim (gap2 Luft)."""
    w = Welt()
    w.voll(0, 0, 0)
    w.voll(0, -fall, gap + 1, 'schleim')
    w.voll(0, -fall + rauf, gap + gap2 + 2)
    z2 = Ziel(block(0, -fall + rauf, gap + gap2 + 2))

    def f(p, r, noise):
        schief = r.gauss(0, 2.4) * noise
        k = Koerper(w, .5 + r.gauss(0, .06) * noise, 1, .0)
        ab = max(.015, r.gauss(.17, .09 * noise))
        gespr = feder = False
        for t in range(170):
            if z2.da(k):
                return True
            if not gespr:
                gespr = 1.3 - k.z - math.hypot(k.vx, k.vz) * .6 <= ab + .12
                k.tick(schief, 1, gespr and p[0] == 0, True)
                continue
            vorher = k.vy
            d = (gap + 1.5 if not feder else gap + gap2 + 2.5) - k.z
            u = ueber(k, -fall + 1 if not feder else -fall + rauf + 1, 0, d, abs(d) or 1)
            vor = -1 if u > .3 else 0 if u > 0 else 1
            k.tick(blick(.5 - k.x, 2) + schief * .5, vor if d > 0 else -vor, False, feder and vor > 0)
            if vorher < -.2 and k.vy > .2:
                feder = True
            if k.y < -fall - 4 or (k.boden and not feder and t > 14 and k.y < 0.9 and abs(k.vy) < .1):
                return False
        return False
    return ('s', f)


TABELLE = {}


def zeige(name, faelle, n=120, grenze=700):
    print(name, flush=True)
    for txt, (art, f) in faelle:
        if art == 's':
            q, p = beste(f, [(0,), (1,)], 2, n)
        else:
            q, p = beste(f, plaene_block() if art == 'b' else plaene_leiter(), grenze, n)
        TABELLE[(name, txt)] = q
        print('   %-44s %3d %%   %s' % (txt, round(q * 100), p if q else ''), flush=True)


def tabelle(n=120):
    for dy in (1, 0, -1, -2):
        zeige('Block zu Block, dy %+d' % dy, [('Luecke %d seitlich %d' % (g, s), luecke(g, dy, s)) for g in (1, 2, 3, 4) for s in (0, 1, 2)], n, 60)
    for d in (2, 2.5, 3):
        zeige('Kopfstoss, Decke %.1f' % d, [('Luecke %d' % g, luecke(g, 0, decke=d)) for g in (1, 2, 3)], n, 120)
    for seite in ('vorn', 'quer', 'hinten'):
        for u, h in ((1, 3), (2, 2), (0, 4), (-2, 3)):
            zeige('Block zu Leiter %s, unterste %+d, %d Sprossen' % (seite, u, h), [('Luecke %d seitlich %d' % (g, v), zur_leiter(g, u, h, seite, v)) for g in (1, 2, 3, 4) for v in (0, 1)], n, 500)
    zeige('Block zu Leiter unter Decke 2', [('Luecke %d, unterste %+d' % (g, u), zur_leiter(g, u, 3, 'vorn', 0, 2)) for g in (1, 2, 3) for u in (1, 0, -1)], n, 100)
    for dh in (2, 1, 0, -1, -2, -3):
        zeige('Leiter zu Leiter gegenueber, hoechste Zielsprosse %+d' % dh, [('Luecke %d versetzt %d' % (g, v), leiter_leiter(g, dh, 4, v)) for g in (1, 2, 3) for v in (0, 1)], n)
        zeige('Leiter zu Leiter quer, hoechste Zielsprosse %+d' % dh, [('Luecke %d' % g, leiter_quer(g, dh)) for g in (1, 2, 3)], n)
    zeige('Leiter um die Ecke', [('hoechste Zielsprosse %+d' % dh, leiter_ecke(dh)) for dh in (2, 1, 0, -1, -2)], n)
    zeige('Leiter auf die Gegenseite', [('hoechste Zielsprosse %+d' % dh, leiter_gegenseite(dh)) for dh in (1, 0, -1, -2, -3)], n)
    zeige('Leiter zu Block', [('Luecke %d, dy %+d' % (g, dy), leiter_block(g, dy)) for g in (1, 2, 3) for dy in (0, -1, -2, -3)], n)
    zeige('Sprosse zu Sprosse (Wand)', [('seitlich %d, hoch %+d' % (dx, dy), sprosse_sprosse(dx, dy)) for dx in (0, 1, 2, 3, 4) for dy in (2, 1, 0) if dx or dy == 2], n)
    zeige('Fenster', [('davor %d danach %d hoch %.1f ab %+d dy %+d %s' % (a, b, h, u, dy, art), fenster(a, b, h, u, art, dy)) for art in ('block', 'leiter') for (a, b) in ((1, 1), (0, 1), (0, 2), (2, 0)) for (h, u, dy) in ((3, 0, 0), (2.5, 0, 0), (2.5, 0, -1), (2, 0, -1), (2, 1, 0))], n, 120)
    for nm, b, h in (('Mauer', 8, 24), ('Zaun', 4, 24), ('Kette', 3, 16), ('Laterne', 6, 7), ('Endstab', 4, 16)):
        zeige('Schmal: ' + nm, [('Luecke %d dy %+d' % (g, dy), schmal(b, h, g, dy)) for g in (1, 2, 3) for dy in (0, -1)] + [('von Block, Luecke %d' % g, schmal(b, h, g, 0 if h <= 16 else -1, 'block')) for g in (1, 2, 3)], n, 80)
    zeige('Schleim', [('Fall %d Luecke %d, rauf %d Luecke %d' % q, schleim(*q)) for q in ((2, 1, 1, 1), (2, 1, 2, 1), (3, 1, 2, 2), (3, 1, 3, 1), (3, 2, 2, 1), (4, 1, 3, 2), (4, 2, 3, 1))], n)
    zeige('Anlauf auf Eis', [('%d Eis, Luecke %d' % (l, g), luecke(g, 0, 0, l, 'eis')) for l in (4, 6) for g in (3, 4, 5)], n, 60)
    zeige('Anlauf auf Stein', [('%d Stein, Luecke %d' % (l, g), luecke(g, 0, 0, l)) for l in (2, 3, 4) for g in (3, 4)], n, 60)


def neos(n=150):
    """Um einen und um zwei Bloecke herum, auf Bloecke und auf Leitern (freie Suche, dauert knapp zwei Minuten)."""
    for d in (1, 2):
        for art in ('block', 'leiter', 'rueck'):
            for dy in (0, -1, -2, -3, -4):
                if art == 'block' and dy < -2:
                    continue
                for lauf in (1, 2, 3):
                    for nach in ((0, 1) if art == 'leiter' else (0,)):
                        q, p = verfeinern(neo(d, dy, lauf, ziel=art, nach=nach)[1], n, 3000)
                        if q > .05:
                            print('Pfosten %d, %-6s dy %+d, Anlauf %d, Luft dahinter %d: %3d %%   %s' % (d, art, dy, lauf, nach, round(q * 100), p), flush=True)


def bahnen():
    """Feste Bahnen, die die Java-Fassung auf 1e-5 nachrechnen muss."""
    w = Welt()
    for z in range(-6, 1):
        w.voll(0, 0, z)
    k = Koerper(w, .5, 1, -4.5)
    out = []
    for t in range(40):
        k.tick(0, 1, t == 12, True)
        out.append((k.x, k.y, k.z))
    print('LAUF', ' '.join('%.6f,%.6f' % (q[1], q[2]) for q in out[8:28]))
    w = Welt()
    for y in range(0, 6):
        w.voll(0, y, -1)
        w.sprosse(0, y, 0, 's')
    k = Koerper(w, .5, 0, .4875)
    k.boden = False
    out = []
    for t in range(45):
        k.tick(180 if t < 30 else 0, 1, t >= 30, False)
        out.append((k.x, k.y, k.z))
    print('LEITER', ' '.join('%.6f,%.6f' % (q[1], q[2]) for q in out[25:45]))


if __name__ == '__main__':
    a = sys.argv[1:] or ['tabelle']
    if a[0] == 'bahn':
        bahnen()
    elif a[0] == 'neo':
        neos()
    else:
        tabelle(int(a[1]) if len(a) > 1 else 120)
