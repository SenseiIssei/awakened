"""Schreibt fertige Formen als Modelle, Texturen und Item-Definitionen ins Paket."""
import json
import os

import numpy as np
from PIL import Image

import waffen_kern as K
from waffen_kern import drehung_anzeige
from waffen_material import leuchttexturen

HIER = os.path.dirname(os.path.abspath(__file__))
PAKET = os.path.join(HIER, "pack", "assets", "awakened")
NS = "awakened"
GESCHRIEBEN = set()


def schreib(pfad, inhalt):
    """Schreibt nur bei Aenderung, damit ein zweiter Lauf nichts anfasst."""
    os.makedirs(os.path.dirname(pfad), exist_ok=True)
    GESCHRIEBEN.add(pfad)
    if isinstance(inhalt, str):
        inhalt = inhalt.encode("utf-8")
    if os.path.exists(pfad):
        with open(pfad, "rb") as f:
            if f.read() == inhalt:
                return
    with open(pfad, "wb") as f:
        f.write(inhalt)


def schreib_json(pfad, o):
    schreib(pfad, json.dumps(o, ensure_ascii=False, separators=(",", ":"), sort_keys=False) + "\n")


def schreib_json_schoen(pfad, o):
    zeilen = ["  " + json.dumps(k, ensure_ascii=False) + ": " + json.dumps(v) for k, v in o.items()]
    schreib(pfad, "{\n" + ",\n".join(zeilen) + "\n}\n")


def schreib_png(pfad, arr):
    import io
    b = io.BytesIO()
    Image.fromarray(np.asarray(arr, dtype=np.uint8), "RGBA").save(b, "PNG", optimize=False, compress_level=9)
    schreib(pfad, b.getvalue())


def schreib_leuchttexturen():
    for name, (bild, ft) in leuchttexturen().items():
        p = os.path.join(PAKET, "textures", "item", "gear", "fx", name + ".png")
        schreib_png(p, bild)
        schreib_json(p + ".mcmeta", {"animation": {"frametime": ft, "interpolate": True}})


# ---------------------------------------------------------------- Haltung

def _v(*a):
    return np.array(a, dtype=float)


# Vanilla-Werte: Drehung, Verschiebung, Groesse, Griffpunkt im Vanillabild (gegen die Mitte)
VAN = {
    "schwert": dict(tp=((0, -90, 55), (0, 4, 0.5), 0.85), fp=((0, -90, 25), (1.13, 3.2, 1.13), 0.68), griff=(-5.0, -5.0, 0), dz=-45),
    "kolben": dict(tp=((0, -90, 55), (0, 4, 1), 1.0), fp=((0, -90, 25), (0, 3, 0.8), 0.9), griff=(-5.0, -5.0, 0), dz=-45),
    "bogen": dict(tp=((-80, 260, -40), (-1, -2, 2.5), 0.9), fp=((0, -90, 25), (1.13, 3.2, 1.13), 0.68), griff=(-3.0, 2.6, 0), dz=-45,
                  tpl=((-80, -280, 40), (-1, -2, 2.5), 0.9), fpl=((0, 90, -25), (1.13, 3.2, 1.13), 0.68)),
    "armbrust": dict(tp=((-90, 0, -60), (2, 0.1, -3), 0.9), fp=((-90, 0, -55), (1.13, 3.2, 1.13), 0.68), griff=(0.6, -0.6, 0), dz=45,
                     tpl=((-90, 0, 30), (2, 0.1, -3), 0.9), fpl=((-90, 0, 35), (1.13, 3.2, 1.13), 0.68)),
    "speer": dict(tp=((5, 270, -40), (0, 2, 2), 1.7), fp=((-20, 90, -35), (3.13, 2, 0.13), 1.36), griff=(0.75, -0.75, 0), dz=45),
}


def _eff(rot, trans, links):
    r, t = _v(*rot), _v(*trans)
    if links:
        r, t = r * _v(1, -1, -1), t * _v(-1, 1, 1)
    return r, t


def _ablage(rot, trans, s, links=False):
    r, t = _v(*rot), _v(*trans)
    if links:
        r, t = r * _v(1, -1, -1), t * _v(-1, 1, 1)
    w = [((x + 180) % 360) - 180 for x in r]
    return {"rotation": [K._r(x, 2) for x in w], "translation": [K._r(x, 3) for x in t], "scale": [K._r(s, 3)] * 3}


def _hand(rot_eff, ziel, s, rel):
    A = drehung_anzeige(*rot_eff)
    return ziel - A @ (s * rel)


def einpass_anzeige(form, schieb, skala, rot, gross, mitte=(0, 0, 0), hoechst=None):
    """Anzeige so, dass die gedrehte Form in ein Quadrat der Groesse `gross` passt."""
    A = drehung_anzeige(*rot)
    P = np.vstack([k.ecken() for k in form.k]) * skala + schieb - 8
    q = P @ A.T
    lo, hi = q.min(0), q.max(0)
    s = gross / max(hi[0] - lo[0], hi[1] - lo[1])
    s = min(s, 4.0, hoechst / skala if hoechst else 4.0)
    t = -(lo + hi) / 2 * s + _v(*mitte)
    return _ablage(rot, t, s)


def haltung(art, form, schieb, skala, o):
    """Alle Anzeigewerte. rel: Griffpunkt gegen die Modellmitte."""
    rel = schieb - 8 + _v(*o.get("griff", (0, 0, 0))) * skala
    d = {}
    gui = o.get("gui", {"relikt": (18, -28, 0), "schild": (12, -28, -4), "armbrust": (8, -12, 45), "bogen": (8, -14, -45)}.get(art, (10, -20, -45)))
    gz = gui[2]
    d["gui"] = einpass_anzeige(form, schieb, skala, gui, o.get("gui_gross", 15.4))
    if art == "schild":
        d["thirdperson_righthand"] = {"rotation": [0, 90, 0], "translation": [10, 6, -4], "scale": [1, 1, 1]}
        d["thirdperson_lefthand"] = {"rotation": [0, 90, 0], "translation": [10, 6, 12], "scale": [1, 1, 1]}
        d["firstperson_righthand"] = {"rotation": [0, 180, 5], "translation": [-10, 1.75, -10], "scale": [1.25, 1.25, 1.25]}
        d["firstperson_lefthand"] = {"rotation": [0, 180, 5], "translation": [10, 0, -10], "scale": [1.25, 1.25, 1.25]}
        d["ground"] = einpass_anzeige(form, schieb, skala, (0, 0, 0), 8, (0, 3, 0))
        d["fixed"] = einpass_anzeige(form, schieb, skala, (0, 180, 0), 15)
        d["on_shelf"] = einpass_anzeige(form, schieb, skala, (0, 0, 0), 15)
        return d
    if art == "relikt":
        g = o.get("hand", 8.5)
        for k, rot, m, gr in (("thirdperson_righthand", (8, 20, 0), (0, 3.2, 1.2), g), ("firstperson_righthand", (6, -24, 0), (0.0, 3.2, -1.0), g * 0.85)):
            a = einpass_anzeige(form, schieb, skala, rot, gr, m)
            d[k] = a
            d[k.replace("right", "left")] = dict(a)
        d["ground"] = einpass_anzeige(form, schieb, skala, (0, 0, 0), 7, (0, 3, 0))
        d["fixed"] = einpass_anzeige(form, schieb, skala, (0, 180, 0), 11)
        d["on_shelf"] = einpass_anzeige(form, schieb, skala, (0, 0, 0), 13)
        d["head"] = einpass_anzeige(form, schieb, skala, (0, 180, 0), 8, (0, 14, 0))
        return d
    d["ground"] = einpass_anzeige(form, schieb, skala, (0, 0, gz), 10, (0, 3, 0))
    d["fixed"] = einpass_anzeige(form, schieb, skala, (0, 180, gz), 16)
    d["on_shelf"] = einpass_anzeige(form, schieb, skala, (0, 0, gz), 14)
    if art == "dreizack":
        s = o.get("tp", 0.85) / skala
        for k, rot, z, g in (("thirdperson", (0, 60, 0), (0.07, -1.9, 0.93), s), ("firstperson", (0, -90, 25), (4.2, -2.2, 0.8), o.get("fp", 0.8) / skala)):
            for seite, links in (("_righthand", False), ("_lefthand", True)):
                zz = _v(*z) * (_v(-1, 1, 1) if links else 1)
                r = _v(*rot) * (_v(1, -1, 1) if links and k == "thirdperson" else 1)
                d[k + seite] = _ablage(r, _hand(r, zz, g, rel), g, links)
        return d
    van = VAN[{"stab": "schwert"}.get(art, art)]
    for k, kurz, gr in (("thirdperson", "tp", o.get("tp", van["tp"][2])), ("firstperson", "fp", o.get("fp", van["fp"][2]))):
        for seite, links in (("_righthand", False), ("_lefthand", True)):
            if links and kurz + "l" in van:
                rot, trans, sv = van[kurz + "l"]
            elif links:
                rot, trans, sv = van[kurz]
                rot = (rot[0], -rot[1], -rot[2])
            else:
                rot, trans, sv = van[kurz]
            r, t = _eff(rot, trans, links)
            ziel = t + drehung_anzeige(*r) @ (sv * _v(*van["griff"]))
            # in der eigenen Sicht lehnen lange Waffen leicht nach vorn, damit die Spitze im Bild bleibt
            vorgabe = 23 if kurz == "fp" and art in ("schwert", "kolben", "stab") else 0
            r = r + _v(0, 0, van["dz"] + o.get("kipp_" + kurz, vorgabe))
            s = gr / skala
            d[k + seite] = _ablage(r, _hand(r, ziel, s, rel), s, links)
    return d


# ---------------------------------------------------------------- Modelle schreiben

def ausgeben(id_, art, formen, o):
    """formen: dict Zustand -> Form ('' ist der Grundzustand). Gibt Kennzahlen zurueck."""
    haupt = formen[""]
    for f in formen.values():
        o.setdefault("rest", 0)
        o["rest"] += K.entflackern(f)
    if art == "schild":
        schieb, skala = np.zeros(3), 1.0
    else:
        alle = K.Form()
        for f in formen.values():
            alle.k += f.k
        schieb, skala = K.einpassen(alle)
    max_s = o.get("seiten", 2)
    blaetter, sicht, dichte = K.backen(formen, id_, max_seiten=max_s)
    tex = {}
    for i, s in enumerate(blaetter):
        n = id_ + ("" if i == 0 else "_" + str(i))
        schreib_png(os.path.join(PAKET, "textures", "item", "gear", n + ".png"), s.bild)
        tex["b" + str(i)] = NS + ":item/gear/" + n
    disp = haltung(art, haupt, schieb, skala, o)
    if "bild" in formen:
        fb = formen["bild"]
        for kx, rot, gr, mi in (("gui", disp["gui"]["rotation"], o.get("gui_gross", 15.4), (0, 0, 0)), ("ground", (0, 0, -45), 10, (0, 3, 0)),
                                ("fixed", (0, 180, -45), 16, (0, 0, 0)), ("on_shelf", (0, 0, -45), 14, (0, 0, 0))):
            disp[kx] = einpass_anzeige(fb, schieb, skala, rot, gr, mi)
    zahl = 0
    for zustand, f in formen.items():
        el, fx = K.elemente(f, sicht[zustand], schieb, skala, id_, dichte)
        zahl = max(zahl, len(el))
        t = dict(tex)
        for k in sorted(fx):
            t[k] = NS + ":item/gear/fx/" + k
        t["particle"] = tex["b0"]
        m = {"gui_light": o.get("gui_licht", "front"), "textures": t, "display": disp, "elements": el}
        schreib_json(os.path.join(PAKET, "models", "gear", id_ + ("_" + zustand if zustand else "") + ".json"), m)

    def mod(z=""):
        return {"type": "minecraft:model", "model": NS + ":gear/" + id_ + ("_" + z if z else "")}

    item = {"model": mod()}
    if art == "bogen":
        item = {"model": {"type": "minecraft:condition", "property": "minecraft:using_item", "on_false": mod(), "on_true": {
            "type": "minecraft:range_dispatch", "property": "minecraft:use_duration", "scale": 0.05, "fallback": mod("zug0"),
            "entries": [{"threshold": 0.65, "model": mod("zug1")}, {"threshold": 0.9, "model": mod("zug2")}]}}}
    elif art == "armbrust":
        item = {"model": {"type": "minecraft:select", "property": "minecraft:charge_type", "cases": [
            {"when": "arrow", "model": mod("pfeil")}, {"when": "rocket", "model": mod("rakete")}],
            "fallback": {"type": "minecraft:condition", "property": "minecraft:using_item", "on_false": mod(), "on_true": {
                "type": "minecraft:range_dispatch", "property": "minecraft:crossbow/pull", "fallback": mod("zug0"),
                "entries": [{"threshold": 0.58, "model": mod("zug1")}, {"threshold": 1.0, "model": mod("zug2")}]}}}}
    elif art == "schild":
        block = {
            "thirdperson_righthand": {"rotation": [45, 155, 0], "translation": [-3.49, 11, -2], "scale": [1, 1, 1]},
            "thirdperson_lefthand": {"rotation": [45, 155, 0], "translation": [11.51, 7, 2.5], "scale": [1, 1, 1]},
            "firstperson_righthand": {"rotation": [0, 180, -5], "translation": [-15, 3.25, -11], "scale": [1.25, 1.25, 1.25]},
            "firstperson_lefthand": {"rotation": [0, 180, -5], "translation": [5, 5, -11], "scale": [1.25, 1.25, 1.25]}}
        schreib_json(os.path.join(PAKET, "models", "gear", id_ + "_block.json"), {"parent": NS + ":gear/" + id_, "display": block})
        item = {"model": {"type": "minecraft:condition", "property": "minecraft:using_item", "on_false": mod(), "on_true": mod("block")}}
    elif art == "dreizack":
        wurf = {}
        rel = schieb - 8 + _v(*o.get("griff", (0, 0, 0))) * skala
        s = o.get("tp", 0.85) / skala
        for seite, links in (("_righthand", False), ("_lefthand", True)):
            r = _v(0, 90, 180)
            wurf["thirdperson" + seite] = _ablage(r, _hand(r, _v(0, -1.9, 1), s, rel), s, links)
        schreib_json(os.path.join(PAKET, "models", "gear", id_ + "_wurf.json"), {"parent": NS + ":gear/" + id_, "display": wurf})
        item = {"model": {"type": "minecraft:condition", "property": "minecraft:using_item", "on_false": mod(), "on_true": mod("wurf")}}
    elif art == "speer":
        item["swap_animation_scale"] = 1.95
    if "bild" in formen:
        item["model"] = {"type": "minecraft:select", "property": "minecraft:display_context",
                         "cases": [{"when": ["gui", "ground", "fixed", "on_shelf"], "model": mod("bild")}], "fallback": item["model"]}
    schreib_json(os.path.join(PAKET, "items", "gear", id_ + ".json"), item)
    return {"elemente": zahl, "blaetter": len(blaetter), "dichte": dichte, "rest": o["rest"]}
