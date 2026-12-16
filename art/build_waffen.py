"""Baut alle Waffen, Schilde und Relikte des Ressourcenpakets.

Aufruf:  python build_waffen.py [--nur id,id] [--ohne-vorschau]

Liest gear.json und (falls vorhanden) gear-new.json, schreibt nach pack/assets/awakened,
dazu index-waffen.json und Kontaktboegen unter vorschau/waffen-*.png. Gleiche Eingabe, gleiches Ergebnis.
"""
import json
import math
import os
import re
import sys
import time

import numpy as np

import waffen_ausgabe as A
import waffen_kern as K
import waffen_typen as T
import waffen_vorschau as V
from waffen_einzeln import E
import waffen_prunk  # noqa: F401  (traegt die Prunkstuecke in E ein)
import waffen_drache  # noqa: F401  (Drachenkaiser-Waffen)
import waffen_gott  # noqa: F401  (Goetterwaffen aus der Goetterhalle)
import waffen_bezwinger  # noqa: F401  (Klinge des Kaiserbezwingers)
import waffen_bannklinge  # noqa: F401  (Bannklinge, Schild)
from waffen_kern import Form, saat
from waffen_reiche_a import Blood, Cog, Goblin, Tide, Tomb, Wrack
from waffen_reiche_b import Crypt, Ice, Inferno, Insect, Mondstil, Schlicht, Spider, Sturmstil, Void
from waffen_reiche_c import DornReich, Duene, Kette, Maske, Pilz, Spiegel, Wal, Werft
from waffen_relikte import relikt_form

HIER = os.path.dirname(os.path.abspath(__file__))
RUESTUNG = {"HELM", "BRUST", "BEINE", "SCHUHE"}
STUFE = {"GEWOEHNLICH": 1, "UNGEWOEHNLICH": 2, "SELTEN": 3, "EPISCH": 4, "LEGENDAER": 5, "MYTHISCH": 6, "GOETTLICH": 6, "URZEITLICH": 6}
REICHE = {"BLOOD": Blood, "WRACK": Wrack, "TIDE": Tide, "COG": Cog, "TOMB": Tomb, "GOBLIN": Goblin, "SPIDER": Spider, "CRYPT": Crypt, "ICE": Ice,
          "INSECT": Insect, "INFERNO": Inferno, "VOID": Void, "WERFT": Werft, "PILZ": Pilz, "DORN": DornReich, "KETTE": Kette, "DUENE": Duene,
          "SPIEGEL": Spiegel, "MASKE": Maske, "WAL": Wal}


def lade():
    alle, schon = [], set()
    for name in ("gear.json", "gear-new.json"):
        p = os.path.join(HIER, name)
        if not os.path.exists(p):
            continue
        with open(p, encoding="utf-8-sig") as f:
            for e in json.load(f):
                if e["type"] not in RUESTUNG and e["id"] not in schon:
                    schon.add(e["id"])
                    alle.append(e)
    return alle


def art_typ(e):
    """Art fuer Haltung und Zustaende: alles auf dem Dreizack wird geworfen wie ein Dreizack."""
    return "DREIZACK" if e.get("base") == "trident" else e["type"]


def aufwand(e):
    if e.get("prunk"):
        return 7
    a = STUFE.get(e.get("min", ""), 3)
    return min(6, a + (1 if e.get("unique") else 0))


def stil(e, a):
    r = e.get("realm", "")
    if r in REICHE:
        return REICHE[r]()
    t = (e["id"] + " " + e["name"]).lower()
    if "mond" in t:
        return Mondstil(a)
    if any(w in t for w in ("sturm", "blitz", "donner", "gewitter")):
        return Sturmstil(a)
    return Schlicht(a, saat(e["id"]) % 2)


def bau(e, variante):
    a = aufwand(e)
    s = stil(e, a)
    v = np.random.default_rng(saat(e["id"]))
    typ = e["type"]
    if typ == "RELIKT":
        return "relikt", {"": relikt_form(e, s, a, v)}, {"seiten": 2}
    if e["id"] in E:
        art = "schwert" if typ == "WERKZEUG" else T.BAU[art_typ(e)][0]
        formen, o = E[e["id"]](s, a, v)
    elif typ == "WERKZEUG":
        art = "schwert"
        formen, o = T.werkzeug(s, a, v, T.picke(s, a, v))
    else:
        art, fn = T.BAU.get(typ, ("schwert", T.schwert))
        kw = {}
        if variante % 2 == 1:
            if typ == "SCHWERT":
                kw["klinge"] = s.spitze(26, 5.8, a, v)
            elif typ == "DOLCH":
                kw["klinge"] = s.spitze(13, 4.4, a, v)
            elif typ == "AXT":
                kw["doppel"] = True
            elif typ == "STREITKOLBEN":
                kw["kopf"] = s.hammer(8.4, 8.6, 8.0, a, v)
            elif typ == "STAB":
                k = Form()
                k.add(s.stabkopf(min(a, 4), v))
                k.add(Form().ring(0, 0, 0, 5.4, 0.4, 0.4, s.metall_m, n=12), (0, 4.2, 0), (66, 0, 16))
                for i in range(5):
                    k.quader(5.4 * math.cos(1.26 * i), 4.2 + 1.4 * math.sin(1.26 * i), 5.0 * math.sin(1.26 * i), 0.9, 0.9, 0.9, getattr(s, "hell", s.glut), 35, 0, 45)
                kw["kopf"] = k
        formen, o = fn(s, a, v, **kw)
    if typ in ("SCHWERT", "DOLCH", "AXT", "WERKZEUG"):
        for f in formen.values():
            f.umklappen("x")
        g = o.get("griff", (0, 0, 0))
        o["griff"] = (-g[0], g[1], g[2])
    return art, formen, o


def stutzen(f, grenze):
    """Nimmt die unwichtigsten Kleinteile weg, bis die Grenze eingehalten ist."""
    while len(f.k) > grenze:
        def wert(k):
            h = sorted(k.h)
            return h[1] * h[2] * (2.2 if k.mat.glut else 1.0) + (4 if k.nur else 0)
        i = min(range(len(f.k)), key=lambda j: wert(f.k[j]))
        f.k.pop(i)


def erzeuge(e, variante):
    art, formen, o = bau(e, variante)
    grenze = 138 if e.get("prunk") else 110 if aufwand(e) >= 5 else 92
    for f in formen.values():
        K.normalisieren(f)
        K.unsichtbares_weg(f)
        stutzen(f, grenze)
    return art, A.ausgeben(e["id"], art, formen, o)


ZUSATZ = re.compile(r"^(\d|zug\d|pfeil|rakete|block|wurf|bild)$")


def aufraeumen(ids):
    """Entfernt veraltete Dateien der eigenen Ids (zum Beispiel ein zweites Blatt, das es nicht mehr gibt)."""
    ids = set(ids)
    for ordner, endung in (("models/gear", ".json"), ("textures/item/gear", ".png"), ("items/gear", ".json")):
        d = os.path.join(A.PAKET, *ordner.split("/"))
        if not os.path.isdir(d):
            continue
        for n in sorted(os.listdir(d)):
            if not n.endswith(endung):
                continue
            stamm = n[:-len(endung)]
            eigen = stamm in ids or (("_" in stamm) and stamm.rsplit("_", 1)[0] in ids and ZUSATZ.match(stamm.rsplit("_", 1)[1]))
            if eigen and os.path.join(d, n) not in A.GESCHRIEBEN:
                os.remove(os.path.join(d, n))


TITEL = {"SCHWERT": "schwerter", "DOLCH": "dolche", "AXT": "aexte", "STREITKOLBEN": "kolben", "SPEER": "speere", "DREIZACK": "speere", "STAB": "staebe",
         "WERKZEUG": "aexte", "BOGEN": "boegen", "ARMBRUST": "armbrueste", "SCHILD": "schilde", "RELIKT": "relikte"}


def vorschau(alle):
    V.leeren()
    ziel = os.path.join(HIER, "vorschau")
    gruppen = {}
    for e in alle:
        gruppen.setdefault(TITEL.get(e["type"], "sonst"), []).append(e)
    for g, es in sorted(gruppen.items()):
        es = sorted(es, key=lambda e: (e["realm"], e["id"]))
        V.bogen([(V.bild_gui(e["id"], 200), e["id"] + " " + e["realm"]) for e in es], os.path.join(ziel, "waffen-" + g + ".png"), 7, (200, 200))
    reiche = {}
    for e in alle:
        reiche.setdefault(e["realm"] or "OHNE", []).append(e)
    for r, es in sorted(reiche.items()):
        es = sorted(es, key=lambda e: (e["type"], e["id"]))
        V.bogen([(V.bild_gui(e["id"], 220), e["id"]) for e in es], os.path.join(ziel, "waffen-reich-" + r.lower() + ".png"), 6, (220, 220))
    edel = [e for e in alle if aufwand(e) >= 5 and e["type"] != "RELIKT"]
    V.bogen([(V.bild_gui(e["id"], 300), e["name"]) for e in edel], os.path.join(ziel, "waffen-edel.png"), 5, (300, 300))
    prunk = [e for e in alle if e.get("prunk")]
    if prunk:
        V.bogen([(V.bild_gui(e["id"], 300), e["name"]) for e in prunk], os.path.join(ziel, "waffen-prunk.png"), 5, (300, 300))
    # In der Hand: je Art die edelsten Stuecke
    hand = []
    je = {}
    for e in sorted(alle, key=lambda e: (-aufwand(e), e["id"])):
        je.setdefault(e["type"], []).append(e)
    posen = {"SCHILD": (-54, 0, 0), "DREIZACK": (180, 0, 0), "BOGEN": (-90, -6, 0), "ARMBRUST": (-85, 17, 0)}
    for t in sorted(je):
        for e in je[t][:3]:
            i = e["id"]
            kw = dict(benutzt=True, dauer=1.0)
            hand += [(V.bild_dritte(i, 200, gier=30), i), (V.bild_dritte(i, 200, gier=60, arm=posen.get(art_typ(e), (-90, 0, 0)), **kw), "benutzt"),
                     (V.bild_erste(i, 200), "eigene Sicht"), (V.bild_erste(i, 200, **kw), "eigene Sicht, benutzt")]
    V.bogen(hand, os.path.join(ziel, "waffen-haende.png"), 4, (356, 200))


def main(arg):
    nur = None
    if "--nur" in arg:
        nur = set(arg[arg.index("--nur") + 1].split(","))
    alle = lade()
    zaehler = {}
    for e in alle:
        k = (e["realm"], e["type"])
        e["_var"] = zaehler.get(k, 0)
        zaehler[k] = e["_var"] + (0 if e["id"] in E else 1)
    A.schreib_leuchttexturen()
    t0 = time.time()
    for e in alle:
        if nur and e["id"] not in nur:
            continue
        art, k = erzeuge(e, e["_var"])
        print("%-22s %-9s Teile %3d  Blaetter %d  Dichte %.1f%s" % (e["id"], art, k["elemente"], k["blaetter"], k["dichte"], "  FLACKERN %d" % k["rest"] if k["rest"] else ""))
    if not nur:
        aufraeumen(e["id"] for e in alle)
        A.schreib_json_schoen(os.path.join(HIER, "index-waffen.json"), {e["id"]: {"equip": None} for e in alle})
    print("%d Stueck in %.0f s" % (len(alle) if not nur else len(nur), time.time() - t0))
    if "--ohne-vorschau" not in arg and not nur:
        vorschau(alle)


if __name__ == "__main__":
    main(sys.argv[1:])
