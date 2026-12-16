"""Prueft das fertige Waffenpaket: JSON, Verweise, Grenzen, Abdeckung, Flackern, Textmarker.

Aufruf:  python pruefe_waffen.py      Rueckgabe 0 = alles in Ordnung
"""
import json
import math
import os
import re
import sys

import numpy as np
from PIL import Image

import build_waffen as W
import waffen_kern as K

HIER = os.path.dirname(os.path.abspath(__file__))
PAKET = os.path.join(HIER, "pack", "assets", "awakened")
KONTEXTE = ["gui", "ground", "fixed", "on_shelf", "firstperson_righthand", "firstperson_lefthand", "thirdperson_righthand", "thirdperson_lefthand"]
RICHTUNG = {"down", "up", "north", "south", "west", "east"}
fehler, warnung = [], []


def lade(p):
    try:
        with open(p, encoding="utf-8") as f:
            return json.load(f)
    except (OSError, ValueError) as e:
        fehler.append("%s: %s" % (os.path.relpath(p, PAKET), e))
        return None


def modellpfad(ref):
    ns, p = ref.split(":")
    if ns != "awakened":
        fehler.append("fremdes Modell " + ref)
    return os.path.join(PAKET, "models", p + ".json")


def modelle_im_item(o):
    if isinstance(o, dict):
        if o.get("type") == "minecraft:model":
            yield o["model"]
        for v in o.values():
            yield from modelle_im_item(v)
    elif isinstance(o, list):
        for v in o:
            yield from modelle_im_item(v)


_tex = {}


def pruefe_textur(ref, wo):
    if ref in _tex:
        return
    _tex[ref] = 1
    ns, p = ref.split(":")
    if ns != "awakened" or not p.startswith("item/"):
        fehler.append("%s: Textur %s liegt nicht unter textures/item" % (wo, ref))
        return
    d = os.path.join(PAKET, "textures", p + ".png")
    if not os.path.exists(d):
        fehler.append("%s: Textur %s fehlt" % (wo, ref))
        return
    with Image.open(d) as im:
        w, h = im.size
        if im.mode != "RGBA":
            warnung.append("%s: Modus %s" % (ref, im.mode))
        a = np.asarray(im.convert("RGBA"))[:, :, 3]
    if ((a > 0) & (a < 255)).any():
        warnung.append("%s: halbdurchsichtige Bildpunkte" % ref)
    if w & (w - 1) or w > 64:
        fehler.append("%s: Breite %d" % (ref, w))
    if os.path.exists(d + ".mcmeta"):
        m = lade(d + ".mcmeta")
        if m is None or "animation" not in m or h % w or w > 32:
            fehler.append("%s: Animation passt nicht (%dx%d)" % (ref, w, h))
    elif h & (h - 1) or h > 64:
        fehler.append("%s: Hoehe %d" % (ref, h))


def pruefe_modell(ref, prunk, grenze):
    m = lade(modellpfad(ref))
    if m is None:
        return None
    eltern = m
    if "parent" in m:
        eltern = lade(modellpfad(m["parent"]))
        if eltern is None:
            return None
    el = eltern.get("elements") or []
    if not el:
        fehler.append(ref + ": keine Elemente")
    if len(el) > grenze:
        fehler.append("%s: %d Elemente (Grenze %d)" % (ref, len(el), grenze))
    tx = eltern.get("textures", {})
    if "particle" not in tx:
        fehler.append(ref + ": particle fehlt")
    for t in tx.values():
        pruefe_textur(t, ref)
    benutzt = set()
    for i, e in enumerate(el):
        for k in ("from", "to"):
            if len(e[k]) != 3 or any(not math.isfinite(v) or v < -16 or v > 32 for v in e[k]):
                fehler.append("%s Element %d: %s %s" % (ref, i, k, e[k]))
        if any(a > b for a, b in zip(e["from"], e["to"])):
            fehler.append("%s Element %d: from groesser als to" % (ref, i))
        r = e.get("rotation")
        if r is not None:
            if "origin" not in r or not (("axis" in r and "angle" in r) or {"x", "y", "z"} <= set(r)):
                fehler.append("%s Element %d: Drehung unvollstaendig" % (ref, i))
        le = e.get("light_emission", 0)
        if not isinstance(le, int) or not 0 <= le <= 15:
            fehler.append("%s Element %d: light_emission %s" % (ref, i, le))
        if not e.get("faces") or not set(e["faces"]) <= RICHTUNG:
            fehler.append("%s Element %d: Flaechen" % (ref, i))
        for f in e["faces"].values():
            if not f["texture"].startswith("#") or f["texture"][1:] not in tx:
                fehler.append("%s Element %d: Textur %s" % (ref, i, f["texture"]))
            benutzt.add(f["texture"][1:])
            if any(v < 0 or v > 16 for v in f["uv"]):
                fehler.append("%s Element %d: uv %s" % (ref, i, f["uv"]))
    for k in KONTEXTE:
        d = eltern.get("display", {}).get(k)
        if d is None:
            fehler.append("%s: Anzeige %s fehlt" % (ref, k))
        elif any(abs(v) > 80 for v in d.get("translation", [0])) or any(abs(v) > 4 for v in d.get("scale", [1])):
            fehler.append("%s: Anzeige %s ausserhalb der Grenzen" % (ref, k))
    return el, eltern


def flackern(ref, el):
    """Zaehlt sich ueberdeckende Flaechen derselben Ebene im fertigen Modell."""
    F = []
    for i, e in enumerate(el):
        a, b = np.array(e["from"], float), np.array(e["to"], float)
        R, o = np.eye(3), np.zeros(3)
        r = e.get("rotation")
        if r:
            o = np.array(r["origin"], float)
            R = K.drehung(**{r["axis"]: r["angle"]}) if "axis" in r else K.drehung(r["x"], r["y"], r["z"])
        c, h = R @ ((a + b) / 2 - o) + o, (b - a) / 2
        for name, ax, s, (ua, us), (va, vs) in K.SEITEN:
            if name in e["faces"]:
                n = R[:, ax] * s
                p = c + n * h[ax]
                F.append((i, n, n @ p, p, R[:, ua], R[:, va], h[ua], h[va]))
    N = np.array([f[1] for f in F])
    C = np.array([f[3] for f in F])
    g = np.triu((N @ N.T > 0.9999) & (np.abs(np.einsum("ik,jk->ij", N, C) - (N * C).sum(1)[:, None]) < 0.004), 1)
    zahl = 0
    for x, y in zip(*np.nonzero(g)):
        A, B = F[x], F[y]
        if A[0] != B[0] and K.rechteck_schnitt(A[3], A[4], A[5], A[6], A[7], B[3], B[4], B[5], B[6], B[7]):
            zahl += 1
    return zahl


def griff_probe(e, eltern):
    """Der Griff muss in der Hand liegen: kleinster Abstand der Form zur Handmitte der dritten Person."""
    from waffen_vorschau import matrix_anzeige
    if e["type"] in ("SCHILD", "RELIKT"):
        return
    A, t = matrix_anzeige(eltern, "thirdperson_righthand")
    hand = {"BOGEN": None, "ARMBRUST": None, "SPEER": (0, 0.2, 2), "DREIZACK": (0, -1.9, 0.93)}.get(W.art_typ(e), (0, -1.9, 1.5))
    if hand is None:
        return
    best = 99
    for x in eltern["elements"]:
        a, b = np.array(x["from"], float), np.array(x["to"], float)
        R, o = np.eye(3), np.zeros(3)
        r = x.get("rotation")
        if r:
            o = np.array(r["origin"], float)
            R = K.drehung(**{r["axis"]: r["angle"]}) if "axis" in r else K.drehung(r["x"], r["y"], r["z"])
        # Hand in Elementkoordinaten
        p = np.linalg.solve(A, np.array(hand, float) - t)
        l = R.T @ (p - o) + o
        d = np.maximum(np.maximum(a - l, l - b), 0)
        best = min(best, float(np.linalg.norm(d)) * abs(np.linalg.det(A)) ** (1 / 3))
    if best > 1.2:
        fehler.append("%s: Griff %.1f neben der Hand" % (e["id"], best))


def main():
    alle = W.lade()
    index = lade(os.path.join(HIER, "index-waffen.json")) or {}
    ids = {e["id"] for e in alle}
    if set(index) != ids:
        fehler.append("index-waffen.json: fehlt %s, zu viel %s" % (sorted(ids - set(index)), sorted(set(index) - ids)))
    zahl = el_max = flack = 0
    summe = 0
    for e in alle:
        i = e["id"]
        if index.get(i) != {"equip": None}:
            fehler.append(i + ": Eintrag im Index")
        it = lade(os.path.join(PAKET, "items", "gear", i + ".json"))
        if it is None or "model" not in it:
            fehler.append(i + ": Item-Definition")
            continue
        refs = list(modelle_im_item(it))
        soll = {"BOGEN": 4, "ARMBRUST": 6, "SCHILD": 2, "DREIZACK": 3, "SPEER": 2, "STAB": 2}.get(W.art_typ(e), 1)
        if len(set(refs)) != soll:
            fehler.append("%s: %d Zustaende statt %d" % (i, len(set(refs)), soll))
        grenze = 140 if e.get("prunk") else 110 if W.aufwand(e) >= 5 else 92
        for ref in sorted(set(refs)):
            r = pruefe_modell(ref, e.get("prunk"), grenze)
            if not r:
                continue
            zahl += 1
            el_max = max(el_max, len(r[0]))
            summe += len(r[0])
            n = flackern(ref, r[0])
            if n:
                flack += n
                warnung.append("%s: %d Flaechenpaare in einer Ebene" % (ref, n))
        r = lade(modellpfad("awakened:gear/" + i))
        if r:
            griff_probe(e, r)
    # Schreibregeln: keine Gedankenstriche, keine Herkunftshinweise
    muster = re.compile("[" + chr(0x2013) + chr(0x2014) + "]|\\b" + "(" + "|".join(["Clau" + "de", "Anth" + "ropic", "Ch" + "atG" + "PT", "K" + "I-generiert"]) + ")\\b")
    for n in sorted(os.listdir(HIER)):
        if re.match(r"(waffen_.*|build_waffen|pruefe_waffen)\.py$|index-waffen\.json$", n):
            with open(os.path.join(HIER, n), encoding="utf-8") as f:
                if muster.search(f.read()):
                    fehler.append(n + ": unerlaubte Zeichen oder Hinweise")
    print("%d Stueck, %d Modelle, %d Texturen, hoechstens %d Elemente (im Mittel %.0f), %d Flackerpaare" % (len(alle), zahl, len(_tex), el_max, summe / max(1, zahl), flack))
    for w in warnung:
        print("Warnung:", w)
    for f in fehler:
        print("FEHLER:", f)
    print("OK" if not fehler else "%d Fehler" % len(fehler))
    return 1 if fehler else 0


if __name__ == "__main__":
    sys.exit(main())
