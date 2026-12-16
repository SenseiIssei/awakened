# -*- coding: utf-8 -*-
"""Baut den Ruestungsteil des Ressourcenpakets.

    python build_ruestung.py            alles bauen
    python build_ruestung.py satz ...   nur diese Saetze oder Einzelstuecke
    python build_ruestung.py --bilder   danach die Kontaktboegen neu zeichnen

Liest gear.json und, falls vorhanden, gear-new.json. Neue Ids und Saetze werden ohne Zutun gebaut:
gibt es keinen Entwurf von Hand, entsteht er aus Reich, Seltenheit und Id.
"""
import glob
import json
import os
import sys

from PIL import Image

import ruestung_basis as rb
from ruestung_modell import Modell
from ruestung_mal import zufall

HIER = os.path.dirname(os.path.abspath(__file__))
WURZEL = os.path.join(HIER, "pack", "assets", "awakened")
NS = "awakened"
LISTEN = ["gear.json", "gear-new.json"]
ARTEN = ("HELM", "BRUST", "BEINE", "SCHUHE")


def lade_teile():
    teile, ids = [], set()
    for n in LISTEN:
        p = os.path.join(HIER, n)  # fehlt gear-new.json, ist das in Ordnung
        if not os.path.exists(p):
            continue
        with open(p, encoding="utf8") as fh:
            liste = json.load(fh)
        if isinstance(liste, dict):
            liste = liste.get("items") or list(liste.values())
        for t in liste:
            if t.get("type") in ARTEN and t["id"] not in ids:
                ids.add(t["id"])
                teile.append(t)
    return teile


def gruppen(teile):
    g = {}
    for t in teile:
        k = t.get("set") or t["id"]
        g.setdefault(k, []).append(t)
    return g


def entwurf(sid, teile, nummer=0):
    import ruestung_auto
    k = ruestung_auto.ALLE.get(sid)
    prunk = any(t.get("prunk") for t in teile)
    if k is not None:
        s = k(sid, teile, prunk)
        s.farben = {}
        return s
    return ruestung_auto.entwirf(sid, teile, prunk, nummer)


def schreib_json(p, d):
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf8", newline="\n") as fh:
        json.dump(d, fh, ensure_ascii=False, indent=1)
        fh.write("\n")


def speicher(a, *pfad):
    p = os.path.join(WURZEL, *pfad)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    Image.fromarray(a, "RGBA").save(p, optimize=True)


GUI = {"HELM": (18, 205, 0), "BRUST": (14, 200, 0), "BEINE": (12, 202, 0), "SCHUHE": (24, 214, 0)}
gluten = set()


def baue(sid, teile, index, nummer=0):
    import ruestung_auto
    s = entwurf(sid, teile, nummer)
    with ruestung_auto.Farben(s.farben):
        _baue(s, sid, teile, index)


def _baue(s, sid, teile, index):
    s.male()
    koerper = [t for t in teile if t["type"] != "HELM"]
    for t in teile:
        if t["type"] == "HELM":
            index[t["id"]] = {"equip": ""}
        else:
            index[t["id"]] = {"equip": sid}
    if koerper:
        tex = "%s:%s" % (NS, sid)
        lagen = {"humanoid": [{"texture": tex}], "humanoid_baby": [{"texture": tex}], "humanoid_leggings": [{"texture": tex}]}
        if hasattr(s, "fluegel_bild"):
            # Fluegel ueber die Elytra-Ebene: der Client zeichnet sie fuer jede Brust mit diesem Ausruestungsbild.
            lagen["wings"] = [{"texture": tex}]
            speicher(s.fluegel_bild(), "textures", "entity", "equipment", "wings", sid + ".png")
        schreib_json(os.path.join(WURZEL, "equipment", sid + ".json"), {"layers": lagen})
        speicher(s.ebene_aussen(), "textures", "entity", "equipment", "humanoid", sid + ".png")
        speicher(s.ebene_beine(), "textures", "entity", "equipment", "humanoid_leggings", sid + ".png")
        speicher(s.ebene_kind(), "textures", "entity", "equipment", "humanoid_baby", sid + ".png")
    for t in teile:
        m = Modell(t["id"], int(zufall("modell", t["id"]).integers(1 << 30)))
        rot = GUI[t["type"]]
        if t["type"] == "HELM":
            rot = s.helm_gui
            s.helm(m)
        elif t["type"] == "BRUST":
            s.modell_brust(m)
        elif t["type"] == "BEINE":
            s.modell_beine(m)
        else:
            s.modell_schuhe(m)
        m.schreib(WURZEL, t["id"], rb.anzeige(m, t["type"], rot))
        gluten.update(m.gluten)
        print("%-28s %-7s %3d Elemente, %d Texturen" % (t["id"], t["type"], len(m.el), len(m.packer.pack()[0])))


def glutdateien():
    for n in sorted(gluten):
        speicher(rb.gluttextur(rb.M[n]), "textures", "item", "gear", "ruestung_glut_%s.png" % n)
        schreib_json(os.path.join(WURZEL, "textures", "item", "gear", "ruestung_glut_%s.png.mcmeta" % n),
                     {"animation": {"interpolate": True, "frametime": 4}})


def main(argv):
    bilder = "--bilder" in argv
    nur = [a for a in argv if not a.startswith("--")]
    g = gruppen(lade_teile())
    ip = os.path.join(HIER, "index-ruestung.json")
    index = {}
    if nur:
        if os.path.exists(ip):
            with open(ip, encoding="utf8") as fh:
                index = json.load(fh)
        for k in nur:
            if k not in g:
                sys.exit("unbekannt: " + k)
    else:
        for p in glob.glob(os.path.join(WURZEL, "textures", "item", "gear", "ruestung_*")):
            os.remove(p)
        for u in ("humanoid", "humanoid_leggings", "humanoid_baby", "wings"):
            for p in glob.glob(os.path.join(WURZEL, "textures", "entity", "equipment", u, "*.png")):
                os.remove(p)
        for p in glob.glob(os.path.join(WURZEL, "equipment", "*.json")):
            os.remove(p)
    import ruestung_auto
    nummern = ruestung_auto.reihenfolge(g)
    for k, teile in g.items():
        if nur and k not in nur:
            continue
        baue(k, teile, index, nummern.get(k, 0))
    glutdateien()
    with open(ip, "w", encoding="utf8", newline="\n") as fh:
        fh.write("{\n" + ",\n".join(' %s: %s' % (json.dumps(k), json.dumps(v)) for k, v in sorted(index.items())) + "\n}\n")
    if bilder:
        import ruestung_vorschau
        ruestung_vorschau.alles(nur)


if __name__ == "__main__":
    main(sys.argv[1:])
