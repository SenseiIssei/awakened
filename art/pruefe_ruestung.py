# -*- coding: utf-8 -*-
"""Prueft den Ruestungsteil: Abdeckung, JSON, Verweise, Groessen, Grenzen, Flackern, Inventarlage.

    python pruefe_ruestung.py
"""
import json
import os
import sys

import numpy as np
from PIL import Image

import build_ruestung as br
from ruestung_modell import flaechen, rot_matrix, stoss_mit
from ruestung_render import ECK

fehler, warnung = [], []
W = br.WURZEL


def lies(p):
    try:
        with open(p, encoding="utf8") as fh:
            return json.load(fh)
    except Exception as e:
        fehler.append("%s: %s" % (os.path.relpath(p, W), e))
        return None


def pfad(ref, ordner, endung):
    ns, p = ref.split(":") if ":" in ref else ("minecraft", ref)
    if ns != br.NS:
        return None
    return os.path.join(W, ordner, p + endung)


gesehen = {}


def textur(ref, wo):
    p = pfad(ref, "textures", ".png")
    if p is None:
        fehler.append("%s: fremde Textur %s" % (wo, ref))
        return
    if p in gesehen:
        return
    gesehen[p] = True
    if not os.path.exists(p):
        fehler.append("%s: Textur fehlt: %s" % (wo, ref))
        return
    if "textures%sitem%s" % (os.sep, os.sep) not in os.path.normpath(p):
        fehler.append("%s: Textur nicht unter textures/item: %s" % (wo, ref))
    w, h = Image.open(p).size
    if os.path.exists(p + ".mcmeta"):
        d = lies(p + ".mcmeta")
        if not d or "animation" not in d:
            fehler.append("%s: mcmeta ohne animation" % ref)
        if w not in (16, 32) or h % w:
            fehler.append("%s: animierte Textur %dx%d" % (ref, w, h))
    elif w > 64 or h > 64 or w & (w - 1) or h & (h - 1):
        fehler.append("%s: Groesse %dx%d" % (ref, w, h))


def huelle(doc, rot):
    R = rot_matrix(rot[0], 0, 0) @ rot_matrix(0, rot[1], 0) @ rot_matrix(0, 0, rot[2])
    lo, hi = np.full(3, 1e9), np.full(3, -1e9)
    for e in doc["elements"]:
        v, b = np.array(e["from"], float), np.array(e["to"], float)
        P = np.array([[x, y, z] for x in (v[0], b[0]) for y in (v[1], b[1]) for z in (v[2], b[2])])
        if "rotation" in e:
            r = e["rotation"]
            w = {"x": 0, "y": 0, "z": 0}
            if "axis" in r:
                w[r["axis"]] = r["angle"]
            else:
                w.update({k: r[k] for k in "xyz"})
            um = np.array(r["origin"], float)
            P = (P - um) @ rot_matrix(w["x"], w["y"], w["z"]).T + um
        Q = (P - 8) @ R.T
        lo, hi = np.minimum(lo, Q.min(0)), np.maximum(hi, Q.max(0))
    return lo, hi


def flackern(doc, name):
    """Gleich gerichtete Flaechen in derselben Ebene, auch bei gedrehten Elementen."""
    N, D, F, z = [], [], [], 0
    for e in doc["elements"]:
        rot = None
        if "rotation" in e:
            r = e["rotation"]
            w = {"x": 0, "y": 0, "z": 0}
            if "axis" in r:
                w[r["axis"]] = r["angle"]
            else:
                w.update({k: r[k] for k in "xyz"})
            rot = (w["x"], w["y"], w["z"])
        q = dict(von=e["from"], bis=e["to"], rot=rot, um=e.get("rotation", {}).get("origin", [8, 8, 8]), seiten=e["faces"])
        eigene = flaechen(q)
        if N:
            z += sum(stoss_mit(f, np.array(N), np.array(D), F, 0.004) for f in eigene)
        for n, d, P in eigene:
            N.append(n)
            D.append(d)
            F.append(P)
    if z:
        fehler.append("%s: %d Flaechen liegen in derselben Ebene" % (name, z))


def modell(t, doc):
    n = t["id"]
    tex = doc.get("textures", {})
    for k, v in tex.items():
        textur(v, n)
    el = doc.get("elements", [])
    grenze = 140 if t.get("prunk") else 90
    if not el:
        fehler.append(n + ": kein Element")
    if len(el) > grenze:
        fehler.append("%s: %d Elemente (hoechstens %d)" % (n, len(el), grenze))
    for e in el:
        for a in e["from"] + e["to"]:
            if not -16 <= a <= 32:
                fehler.append("%s: Grenze ueberschritten %s" % (n, a))
        if any(x > y + 1e-6 for x, y in zip(e["from"], e["to"])):
            fehler.append("%s: from groesser als to" % n)
        if not 1 <= len(e.get("faces", {})) <= 6:
            fehler.append("%s: Element ohne Flaechen" % n)
        if not 0 <= e.get("light_emission", 0) <= 15 or not isinstance(e.get("light_emission", 0), int):
            fehler.append("%s: light_emission" % n)
        for r, f in e.get("faces", {}).items():
            if r not in ECK:
                fehler.append("%s: Richtung %s" % (n, r))
            if f["texture"].lstrip("#") not in tex:
                fehler.append("%s: Textur %s nicht erklaert" % (n, f["texture"]))
            if any(not -1e-6 <= a <= 16 + 1e-6 for a in f["uv"]):
                fehler.append("%s: uv %s" % (n, f["uv"]))
        if "rotation" in e:
            r = e["rotation"]
            if not (("axis" in r and "angle" in r) or all(k in r for k in "xyz")) or "origin" not in r:
                fehler.append("%s: Drehung %s" % (n, r))
    d = doc.get("display", {})
    for k in ("gui", "ground", "fixed", "firstperson_righthand", "thirdperson_righthand") + (("head",) if t["type"] == "HELM" else ()):
        if k not in d:
            fehler.append("%s: Anzeige %s fehlt" % (n, k))
    for k, a in d.items():
        if any(abs(x) > 80 for x in a.get("translation", [0])) or any(abs(x) > 4 for x in a.get("scale", [1])):
            fehler.append("%s: Anzeige %s ausserhalb" % (n, k))
    if "gui" in d:
        lo, hi = huelle(doc, d["gui"]["rotation"])
        s, tr = d["gui"]["scale"][0], d["gui"]["translation"]
        for k in (0, 1):
            if lo[k] * s + tr[k] < -8.05 or hi[k] * s + tr[k] > 8.05:
                fehler.append("%s: ragt im Inventar heraus" % n)
    if t["type"] == "HELM":
        if d["head"]["scale"] != [1.6, 1.6, 1.6]:
            warnung.append("%s: Kopfgroesse abweichend" % n)
    flackern(doc, n)


def main():
    teile = br.lade_teile()
    index = lies(os.path.join(br.HIER, "index-ruestung.json")) or {}
    for t in teile:
        i = t["id"]
        e = index.get(i)
        if e is None or "equip" not in e:
            fehler.append(i + ": fehlt im Index")
            continue
        it = lies(os.path.join(W, "items", "gear", i + ".json"))
        if it:
            ref = it["model"]["model"]
            p = pfad(ref, "models", ".json")
            if not p or not os.path.exists(p):
                fehler.append("%s: Modell fehlt %s" % (i, ref))
            else:
                doc = lies(p)
                if doc:
                    modell(t, doc)
        if t["type"] == "HELM":
            if e["equip"] != "":
                fehler.append(i + ": Helm muss equip leer haben")
            continue
        eq = lies(os.path.join(W, "equipment", e["equip"] + ".json"))
        if not eq:
            continue
        for ebene, groesse in (("humanoid", (256, 128)), ("humanoid_leggings", (256, 128)), ("humanoid_baby", (256, 256))):
            for l in eq["layers"].get(ebene, []):
                p = pfad(l["texture"], os.path.join("textures", "entity", "equipment", ebene), ".png")
                if not p or not os.path.exists(p):
                    fehler.append("%s: Ebene %s fehlt" % (i, ebene))
                elif Image.open(p).size != groesse:
                    fehler.append("%s: Ebene %s Groesse" % (i, ebene))
            if ebene not in eq["layers"]:
                fehler.append("%s: Ebene %s nicht erklaert" % (i, ebene))
        # die richtige Stelle muss bemalt sein
        a = np.asarray(Image.open(os.path.join(W, "textures", "entity", "equipment", "humanoid_leggings" if t["type"] == "BEINE" else "humanoid", e["equip"] + ".png")))[..., 3]
        feld = {"BRUST": a[80:128, 64:160], "BEINE": a[80:128, 0:64], "SCHUHE": a[104:128, 0:64]}[t["type"]]
        if (feld > 0).mean() < 0.4:
            fehler.append("%s: Koerperebene kaum bemalt" % i)
    for k in index:
        if k not in {t["id"] for t in teile}:
            warnung.append("Index kennt unbekannte Id " + k)
    print("%d Teile geprueft, %d Texturen, %d Fehler, %d Hinweise" % (len(teile), len(gesehen), len(fehler), len(warnung)))
    for x in fehler:
        print("FEHLER ", x)
    for x in warnung:
        print("Hinweis", x)
    return 1 if fehler else 0


if __name__ == "__main__":
    sys.exit(main())
