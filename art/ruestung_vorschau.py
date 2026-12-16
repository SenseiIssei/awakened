# -*- coding: utf-8 -*-
"""Kontaktboegen: Puppe vorn, schraeg, hinten, dazu Helm gross und Inventarbilder."""
import os
import sys

from PIL import Image, ImageDraw

import build_ruestung as br
import ruestung_render as rr

ZIEL = os.path.join(br.HIER, "vorschau")


def _tex(u, sid):
    p = os.path.join(br.WURZEL, "textures", "entity", "equipment", u, sid + ".png")
    return rr.lade(p) if os.path.exists(p) else None


def puppe_quads(sid, teile):
    arten = {t["type"]: t for t in teile}
    e, l = _tex("humanoid", sid), _tex("humanoid_leggings", sid)
    q = rr.puppe(e, l, brust="BRUST" in arten, beine="BEINE" in arten, schuhe="SCHUHE" in arten)
    if "HELM" in arten:
        q += rr.helm_quads(br.WURZEL, arten["HELM"]["id"])
    return q


def platz(px, dunkel=False):
    im = Image.new("RGBA", (px, px), (139, 139, 139, 255))
    d = ImageDraw.Draw(im)
    d.line([(0, px - 1), (0, 0), (px - 1, 0)], fill=(55, 55, 55, 255), width=max(1, px // 18))
    d.line([(px - 1, 0), (px - 1, px - 1), (0, px - 1)], fill=(255, 255, 255, 255), width=max(1, px // 18))
    return im


def satzbild(sid, teile, hoch=420):
    w = 1180
    im = rr.unterlage(w, hoch)
    d = ImageDraw.Draw(im)
    q = puppe_quads(sid, teile)
    f = hoch / 46.0
    for i, (rx, ry) in enumerate(((4, 180), (12, 215), (8, 0), (14, 320))):
        s = rr.szene(q, 225, hoch, rx, ry, f, mitte=(0, -6.0, 0))
        im.alpha_composite(s, (i * 222, 0))
    y = 26
    helm = [t for t in teile if t["type"] == "HELM"]
    x0 = 895
    for i, t in enumerate(teile):
        px = 128
        inv = rr.inventar(br.WURZEL, t["id"], px)
        pos = (x0 + (i % 2) * 138, y + (i // 2) * 138)
        im.alpha_composite(platz(px), pos)
        im.alpha_composite(inv, pos)
    for i, t in enumerate(teile):
        px = 48
        im.alpha_composite(platz(px), (x0 + i * 54, y + 284))
        im.alpha_composite(rr.inventar(br.WURZEL, t["id"], px), (x0 + i * 54, y + 284))
    t = teile[0]
    d.text((10, 6), "%s  (%s, %s)" % (t.get("setName") or t["name"], t.get("realm") or "ohne Reich", t["min"]), font=rr.schrift(18), fill=(240, 240, 240, 255))
    return im


def alles(nur=()):
    os.makedirs(ZIEL, exist_ok=True)
    rr.leeren()
    g = br.gruppen(br.lade_teile())
    bogen = []
    for sid, teile in g.items():
        if nur and sid not in nur:
            continue
        im = satzbild(sid, teile)
        im.convert("RGB").save(os.path.join(ZIEL, "ruestung-satz-%s.png" % sid))
        bogen.append((sid, teile, im))
    if nur:
        return
    # Uebersicht: alle Saetze schraeg von vorn
    b, h = 190, 330
    sp = 8
    z = (len(bogen) + sp - 1) // sp
    ueb = rr.unterlage(sp * b, z * h)
    d = ImageDraw.Draw(ueb)
    ueb2 = rr.unterlage(sp * b, z * h)
    d2 = ImageDraw.Draw(ueb2)
    for i, (sid, teile, _) in enumerate(bogen):
        q = puppe_quads(sid, teile)
        x, y = (i % sp) * b, (i // sp) * h
        ueb.alpha_composite(rr.szene(q, b, h - 24, 8, 205, 6.6, mitte=(0, -6, 0)), (x, y + 20))
        ueb2.alpha_composite(rr.szene(q, b, h - 24, 8, 25, 6.6, mitte=(0, -6, 0)), (x, y + 20))
        n = teile[0].get("setName") or teile[0]["name"]
        for dd in (d, d2):
            dd.text((x + 6, y + 3), n, font=rr.schrift(13), fill=(235, 235, 235, 255))
    ueb.convert("RGB").save(os.path.join(ZIEL, "ruestung-alle-vorn.png"))
    ueb2.convert("RGB").save(os.path.join(ZIEL, "ruestung-alle-hinten.png"))
    # Inventar
    alle = [t for _, teile, _ in bogen for t in teile]
    px, sp = 100, 12
    z = (len(alle) + sp - 1) // sp
    inv = rr.unterlage(sp * px, z * px)
    for i, t in enumerate(alle):
        x, y = (i % sp) * px, (i // sp) * px
        inv.alpha_composite(platz(96), (x + 2, y + 2))
        inv.alpha_composite(rr.inventar(br.WURZEL, t["id"], 96), (x + 2, y + 2))
    inv.convert("RGB").save(os.path.join(ZIEL, "ruestung-inventar.png"))
    # Helme gross
    helme = [t for t in alle if t["type"] == "HELM"]
    b, h, sp = 230, 230, 6
    z = (len(helme) + sp - 1) // sp
    hb = rr.unterlage(sp * b, z * h)
    d = ImageDraw.Draw(hb)
    for i, t in enumerate(helme):
        q = [x for x in rr.puppe() if x.p[:, 1].max() > -14] + rr.helm_quads(br.WURZEL, t["id"])
        x, y = (i % sp) * b, (i // sp) * h
        hb.alpha_composite(rr.szene(q, b, h, 10, 208, 10.5, mitte=(0, 4.5, 0)), (x, y))
        d.text((x + 6, y + 4), t["name"], font=rr.schrift(13), fill=(235, 235, 235, 255))
    hb.convert("RGB").save(os.path.join(ZIEL, "ruestung-helme.png"))


if __name__ == "__main__":
    alles(sys.argv[1:])
