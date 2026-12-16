# -*- coding: utf-8 -*-
"""Auswahl des Entwurfs: von Hand gezeichnete Saetze, sonst Reichsentwurf in eigener Farbstellung
und mit Zugaben nach Seltenheit (Juwelen, Strahlenkranz, Schwingen, schwebende Splitter)."""
import math

import ruestung_satz_a
import ruestung_satz_b
import ruestung_satz_c
import ruestung_satz_d
import ruestung_satz_e
import ruestung_satz_f
from ruestung_basis import M, AA, AV, KV, KH
from ruestung_mal import Flaeche, zufall

ALLE = {}
MODULE = [ruestung_satz_a, ruestung_satz_b, ruestung_satz_c, ruestung_satz_d, ruestung_satz_e, ruestung_satz_f]
try:
    import ruestung_satz_g
    MODULE.append(ruestung_satz_g)
except ImportError:
    pass
try:
    import ruestung_satz_h
    MODULE.append(ruestung_satz_h)
except ImportError:
    pass
try:
    import ruestung_satz_i
    MODULE.append(ruestung_satz_i)
except ImportError:
    pass
try:
    import ruestung_satz_j
    MODULE.append(ruestung_satz_j)
except ImportError:
    pass
try:
    import ruestung_satz_k
    MODULE.append(ruestung_satz_k)
except ImportError:
    pass
try:
    import ruestung_satz_l
    MODULE.append(ruestung_satz_l)
except ImportError:
    pass
for q in MODULE:
    ALLE.update(q.SAETZE)

# Reich: Grundentwuerfe, Leuchten, Schmuckmetall, Juwel
REICH = {
    "WRACK": (["sternentreiber", "huellenbrecher"], "plasma", "silber", "plasma"),
    "TIDE": (["tiefengaenger", "salzkoenig"], "laterne", "gold", "perlmutt"),
    "COG": (["taktgeber", "federwerk"], "ofen", "messing", "rubin"),
    "BLOOD": (["blutpakt", "schattenchor"], "rubinglut", "altgold", "rubin"),
    "TOMB": (["titanenhaut", "duenenruf"], "lapisglut", "gold", "lapis"),
    "GOBLIN": (["rottenkoenig"], "goblinglut", "kupfer", "rubin"),
    "SPIDER": (["netzweber"], "gift", "silber", "violett"),
    "CRYPT": (["beinhaus"], "geist", "altgold", "geist"),
    "ICE": (["frostkrone"], "frostglut", "silber", "eis"),
    "INSECT": (["schwarmpanzer"], "bernglut", "messing", "bernstein"),
    "INFERNO": (["glutherz"], "lava", "bronze", "rubin"),
    "VOID": (["leerengang"], "riss", "mond", "violett"),
    "": (["fechterzunft", "sturmrufer", "nachtfalter", "pilgerkluft", "kesselflicker"], "mondglut", "gold", "lapis"),
    "WERFT": (["WERFT"], "blitz", "kupfer", "lapis"),
    "PILZ": (["PILZ"], "spore", "messing", "bernstein"),
    "DORN": (["DORN"], "glasglut", "altgold", "rubin"),
    "KETTE": (["KETTE"], "seele", "stahl", "lapis"),
    "DUENE": (["DUENE"], "sonnenglut", "messing", "rubin"),
    "SPIEGEL": (["SPIEGEL"], "spiegelglut", "silber", "lapis"),
    "MASKE": (["MASKE"], "lampion", "gold", "rubin"),
    "WAL": (["WAL"], "biolicht", "walbein", "perlmutt"),
}


def klasse(name):
    return ruestung_satz_f.REICHE.get(name) or ALLE[name]


# Farbstellungen: Werkstoff wird waehrend des Bauens durch einen anderen ersetzt
STELLUNG = {
    "WRACK": [{"huelle": "stahl", "stahl": "dunkelstahl", "anzug": "fechtschwarz", "warn": "kupfer"},
              {"huelle": "dunkelstahl", "stahl": "silber", "anzug": "samt_schwarz", "plasma": "lapisglut", "warn": "rost"}],
    "TIDE": [{"oelzeug": "tiefeis", "patina": "perlmutt", "messing": "gold", "perlmutt": "koralle"},
             {"oelzeug": "tang", "patina": "bronze", "muschel": "koralle", "salz": "muschel", "laterne": "biolicht"}],
    "COG": [{"kupfer": "messing", "messing": "stahl", "altgold": "kupfer", "dunkelleder": "fechtschwarz"},
            {"kupfer": "patina", "messing": "bronze", "altgold": "patina", "pergament": "muschel"}],
    "BLOOD": [{"robe_rot": "samt_schwarz", "blutstoff": "robe_rot", "muschel": "schwarzeisen", "samt_schwarz": "robe_rot"},
              {"robe_rot": "blutstoff", "samt_schwarz": "robe_rot", "schwarzeisen": "eisen", "altgold": "silber"}],
    "TOMB": [{"titan": "sandstein", "lapis": "koralle", "lapisglut": "sonnenglut", "sandtuch": "frosttuch"},
             {"titan": "schwarzeisen", "sandtuch": "rotseide", "leinen": "sandtuch"}],
    "GOBLIN": [{"goblinleder": "dunkelleder", "schrott": "rost", "kupfer": "bronze"},
               {"goblinleder": "rucksack", "rost": "patina", "schrott": "eisen"}],
    "SPIDER": [{"spinnchitin": "schwarzeisen", "spinntuch": "samt_schwarz", "gift": "rubinglut"},
               {"spinnchitin": "kaefer", "spinntuch": "robe_rot", "seide": "leinen", "gift": "goblinglut"}],
    "CRYPT": [{"grabtuch": "samt_schwarz", "grabeisen": "eisen", "geist": "seele"},
              {"knochen": "schwarzeisen", "grabtuch": "grabeisen", "geist": "goblinglut"}],
    "ICE": [{"frosttuch": "fechtweiss", "tiefeis": "eis", "eis": "perlmutt"},
            {"frosttuch": "samt_schwarz", "silber": "mond", "pelz": "wolke"}],
    "INSECT": [{"kaefer": "patina", "kaefer_hell": "messing"},
               {"kaefer": "spinnchitin", "kaefer_hell": "bronze", "bernstein": "rubin", "bernglut": "rubinglut"}],
    "INFERNO": [{"obsidian": "schwarzeisen", "schlacke": "robe_rot"},
                {"obsidian": "schlacke", "schlacke": "obsidian", "lava": "sonnenglut"}],
    "VOID": [{"leerestein": "obsidian", "leerestoff": "samt_schwarz"},
             {"leerestein": "mond", "riss": "mondglut"}],
    "": [{"fechtweiss": "wolke", "fechtschwarz": "frosttuch", "rotseide": "tang", "sturmstahl": "stahl", "kupfer": "stahl",
          "wolltuch": "rucksack", "falter": "falterhell"},
         {"fechtweiss": "muschel", "fechtschwarz": "dunkelleder", "rotseide": "frosttuch", "sturmstahl": "dunkelstahl",
          "blitzgelb": "blitz", "kupfer": "bronze"}],
    "WERFT": [{"planke": "mahagoni", "mahagoni": "planke", "kupfer": "messing", "segel": "rotseide"},
              {"planke": "eisen", "mahagoni": "dunkelstahl", "segel": "wolke", "blitz": "blitzgelb"}],
    "PILZ": [{"hut": "leerestoff", "gruftholz": "dunkelleder", "spore": "goblinglut"},
             {"hut": "muschel", "lamelle": "hut", "gruftholz": "schlacke", "spore": "bernglut"}],
    "DORN": [{"rose": "wolke", "gusseisen": "stahl", "glas": "eis"},
             {"rose": "gold", "glas": "bernstein", "glasglut": "sonnenglut", "gusseisen": "schwarzeisen"}],
    "KETTE": [{"kerkereisen": "rost", "sackleinen": "wolltuch", "seele": "geist"},
              {"kerkereisen": "schwarzeisen", "sackleinen": "robe_rot", "altgold": "silber"}],
    "DUENE": [{"rotsand": "sandtuch", "tuerkkageroude": "robe_rot"},
              {"rotsand": "samt_schwarz", "tuerkkageroude": "rotseide", "kamelleder": "dunkelleder"}],
    "SPIEGEL": [{"buchleder": "robe_rot", "silber": "gold"},
                {"buchleder": "fechtschwarz", "pergament": "fechtweiss", "altgold": "silber"}],
    "MASKE": [{"zirkusrot": "samt_schwarz", "zirkusweiss": "gold"},
              {"zirkusrot": "leerestoff", "zirkusweiss": "muschel", "gold": "silber", "lampion": "riss"}],
    "WAL": [{"walhaut": "fleisch", "fleisch": "robe_rot", "biolicht": "geist"},
            {"walhaut": "grabeisen", "walbein": "knochen", "biolicht": "plasma"}],
}


class Farben:
    """Ersetzt Werkstoffe, solange der Block laeuft."""

    def __init__(self, tausch):
        self.tausch = tausch or {}

    def __enter__(self):
        self.alt = dict(M)
        M.update({k: self.alt[v] for k, v in self.tausch.items() if k in self.alt and v in self.alt})

    def __exit__(self, *a):
        M.clear()
        M.update(self.alt)


class Zugabe:
    """Mischklasse: Zugaben nach Seltenheit und Prunk."""
    reich = ""
    stufe = 0       # 0 nichts, 1 Juwel, 2 legendaer, 3 Prunk
    muster = 0

    def _rollen(self):
        _, g, me, ju = REICH.get(self.reich, REICH[""])
        return M[g], M[me], M[ju]

    def male(self):
        super().male()
        if self.stufe < 1:
            return
        gl, me, ju = self._rollen()
        K, A, L, S = self.K, self.A, self.L, self.S
        da = lambda f: f.a.any()
        if da(A):
            A.juwel(AA, 4, 2.4, ju, me)
            if self.stufe >= 2:
                A.glut(A.rechteck(-1, 33, 65, 34) & (A.a > 0), gl, 1, 0.4)
            if self.stufe >= 3:
                A.zier(A.linie([(AA - 18, 1), (AA, 1), (AA + 18, 1)], 2) & (A.a > 0), me)
                for dx in (-10, 10):
                    A.juwel(AA + dx, 6, 1.6, ju, me)
                A.zier(A.rechteck(-1, 44, 65, 46), me)
        if da(K):
            if self.stufe >= 2:
                for s in (-1, 1):
                    K.zier(K.linie([(KV + s * 13, 1), (KV + s * 10, 12), (KV + s * 12, 24), (KV + s * 8, 36)], 1.8), me)
                K.juwel(KV, 44, 2.4, ju, me)
            if self.stufe >= 3:
                for s in (-1, 1):
                    K.glut(K.linie([(KV + s * 11, 4), (KV + s * 8, 12), (KV + s * 10, 24), (KV + s * 6, 36)], 0.9), gl, 1, 0.4)
                for i in range(12):
                    w = math.radians(30 * i)
                    K.zier(K.linie([(KH + 13 * math.cos(w), 22 + 17 * math.sin(w)), (KH + 16 * math.cos(w), 22 + 20 * math.sin(w))], 1.8)
                           & K.rechteck(64, 0, 96, 48), me)
        if da(L) and self.stufe >= 2:
            L.zier(L.rechteck(-1, 0, 65, 2), me)
            L.glut(L.rechteck(AA - 0.5, 4, AA + 0.5, 22), gl, 1, 0.4)
        if da(S) and self.stufe >= 2:
            S.zier(S.rechteck(-1, 44, 65, 46), me)
            S.juwel(AV, 37, 1.8, ju, me)

    # ---- 3D-Zugaben am Helm
    def _kranz(self, m, r=8.4):
        gl, me, ju = self._rollen()
        P = lambda q, w, z: (8 + q * math.cos(w), 9 + q * math.sin(w), z)
        for i in range(9):
            m.strecke(P(r, math.radians(-8 + 22 * i), 14.6), P(r, math.radians(14 + 22 * i), 14.6), 0.8, me, b1=0.6)
        for i in range(5):
            w = math.radians(18 + 36 * i)
            m.strecke(P(5.0, w, 13.4), P(r + 2.6, w, 14.7), 0.9, me, b1=0.5)
            m.strecke(P(r + 2.2, w, 14.65), P(r + 3.8, w, 14.75), 0.55, gl, b1=0.4)

    def _splitter(self, m):
        gl, me, ju = self._rollen()
        for i in range(8):
            w = math.radians(45 * i + 22)
            r = 9.4
            x, z = 8 + r * math.sin(w), 8 - r * math.cos(w)
            y = 12.4 + 1.2 * math.sin(2 * w)
            h = 1.6 if i % 2 else 2.2
            rot = (0, -math.degrees(w), 45 if i % 2 else 0)
            m.kasten((x - 0.6, y - h, z - 0.4), (x + 0.6, y + h, z + 0.4), me, rot=rot, um=(x, y, z))
            m.kasten((x - 0.3, y - h * 0.5, z - 0.5), (x + 0.3, y + h * 0.5, z + 0.5), gl, rot=rot, um=(x, y, z))

    def _schwingen(self, m):
        gl, me, ju = self._rollen()
        f = Flaeche(44, 40, samen=self.samen)
        for k in range(5):
            t = k / 4
            lx, ly = 18 + 24 * t, 36 - 34 * t
            q = f.poly((1, 24 + 6 * (1 - t)), (6, 14 + 10 * (1 - t)), (lx * 0.75, ly + 1), (lx, ly), (lx - 1, ly + 6),
                       (lx * 0.7, ly + 9), (6, 28 + 6 * (1 - t)))
            f.form(q, me, kante=2, aussen=True, ton=0.06 * k - 0.16)
            f.mal(f.linie([(5, 22 + 8 * (1 - t)), (lx - 2, ly + 3)], 0.9) & q, 0.7)
        f.glut(f.poly((2, 22), (7, 17), (9, 23), (6, 28)), gl, 2, 0.5)
        m.blatt(f, (17.2, 12.6, 10.4), 9.4, 8.6, rot=(0, 28, 10), um=(13, 10, 9), sym=True)
        m.kasten((13.0, 8.4, 7.6), (14.2, 10.8, 10.0), me, rot=(45, 0, 0), sym=True)

    def _schwebkrone(self, m):
        gl, me, ju = self._rollen()
        y = 20.5
        P = lambda a, yy, r=4.6: (8 + r * math.sin(a), yy, 8 - r * math.cos(a))
        for i in range(8):
            w, w2 = math.radians(45 * i), math.radians(45 * (i + 1))
            m.strecke(P(w, y), P(w2, y), 0.8, me)
            m.strecke(P(w, y), P(w, y + (3.0 if i % 2 == 0 else 1.8), 5.2), 0.8, me)
            if i % 2 == 0:
                p = P(w, y + 3.2, 5.3)
                m.kasten([a - 0.5 for a in p], [a + 0.5 for a in p], gl, rot=(45, 0, 45))

    def helm(self, m):
        super().helm(m)
        if self.stufe >= 3:
            wahl = [("_kranz", "_splitter"), ("_schwingen", "_schwebkrone"), ("_kranz", "_schwebkrone"), ("_schwingen", "_splitter")][self.muster % 4]
        elif self.stufe == 2:
            wahl = [("_kranz",), ("_schwingen",), ("_splitter",), ("_schwebkrone",)][self.muster % 4]
        else:
            wahl = ()
        grenze = 138 if self.prunk else 90
        for w in wahl:
            n = len(m.el)
            getattr(self, w)(m)
            if len(m.el) > grenze:
                del m.el[n:]

    def zier_brust(self, m):
        super().zier_brust(m)
        gl, me, ju = self._rollen()
        if self.stufe >= 2:
            for (x, z, h) in ((14.6, 8, 3.4), (13.4, 6.2, 2.2), (13.4, 9.8, 2.2)):
                m.strecke((x, 13.6, z), (x + 0.8, 13.6 + h, z), 0.9, me, sym=True)
                if self.stufe >= 3:
                    m.strecke((x + 0.75, 13.4 + h, z), (x + 1.0, 14.6 + h, z), 0.5, gl, sym=True)
        if self.stufe >= 3:
            P = lambda q, w, z: (8 + q * math.cos(w), 9 + q * math.sin(w), z)
            for i in range(7):
                w = math.radians(30 * i)
                m.strecke(P(0.5, w, 11), P(7.6, w, 11.4), 0.8, me, b1=0.5)
                m.strecke(P(7.2, w, 11.4), P(8.8, w, 11.4), 0.5, gl, b1=0.4)


RAENGE = ["GEWOEHNLICH", "UNGEWOEHNLICH", "SELTEN", "EPISCH", "LEGENDAER", "MYTHISCH", "GOETTLICH", "URZEITLICH"]
OHNE_WORT = [(("sturm", "blitz", "donner", "gewitter"), "sturmrufer"), (("mond", "nacht", "falter", "stern", "traum"), "nachtfalter"),
             (("kessel", "kupfer", "topf", "flick"), "kesselflicker"), (("pilger", "wander", "staub", "weg"), "pilgerkluft"),
             (("klinge", "fecht", "duell", "zunft", "ritter", "stahl"), "fechterzunft")]


def reihenfolge(gruppen):
    """Zaehlt je Reich durch, damit zwei neue Saetze eines Reichs verschieden aussehen."""
    zaehler, out = {}, {}
    for sid, teile in gruppen.items():
        if sid in ALLE:
            continue
        r = teile[0].get("realm") or ""
        if r not in REICH:
            r = ""
        k = zaehler.get(r, 0)
        zaehler[r] = k + 1
        out[sid] = k
    return out


def entwirf(sid, teile, prunk, nummer):
    reich = teile[0].get("realm") or ""
    if reich not in REICH:
        reich = ""
    namen = REICH[reich][0]
    neu = reich in ruestung_satz_f.REICHE
    basis = namen[nummer % len(namen)]
    if reich == "":
        text = " ".join(str(t.get(k, "")) for t in teile for k in ("name", "flavor", "setName")).lower()
        for worte, n in OHNE_WORT:
            if any(w in text for w in worte):
                basis = n
                break
    st = STELLUNG.get(reich, [{}])
    if neu:
        wahl = [{}] + st
        farben = wahl[nummer % len(wahl)]
    else:
        farben = st[(nummer // len(namen)) % len(st)]
    rang = max([RAENGE.index(t["min"]) if t.get("min") in RAENGE else 2 for t in teile] or [2])
    einzeln = any(t.get("unique") for t in teile)
    stufe = 3 if prunk or rang >= 5 else 2 if rang == 4 or einzeln else 1 if rang == 3 else 0
    # nicht jede Stufe soll gleich aussehen: Zugabe aus der laufenden Nummer und der Id
    muster = (nummer + int(zufall("auto", sid).integers(4))) % 4
    cls = type("Auto_" + sid, (Zugabe, klasse(basis)), dict(reich=reich, stufe=stufe, muster=muster))
    s = cls(sid, teile, prunk)
    s.farben = farben
    return s
