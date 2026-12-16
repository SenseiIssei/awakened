"""Baut das Ressourcenpaket: Waffen und Ruestungen zusammenfuehren, Tooltip-Rahmen malen, Fluegel bauen, zippen, Pruefsumme.

Aufruf: python -I art/paket.py      (danach die Mod bauen, sie enthaelt das Verzeichnis)
Ergebnis: art/aus/awakened-<sha1>.zip und src/main/resources/awakened_art.json
Die Fluegel (items/fx, models/fx, textures/item/fx) kommen aus fluegel.py und gehoeren nicht ins
Verzeichnis "items" der json (das listet nur Ausruestung unter gear/). Dasselbe gilt fuer die Begleiterinnen
aus begleiter.py (Skins unter textures/entity/begleiter, Zubehoer unter fx/begleiter).
"""
import hashlib
import json
import os
import site
import sys
import zipfile

A = os.path.dirname(os.path.abspath(__file__))
if A not in sys.path:
    sys.path.insert(0, A)
try:
    from PIL import Image, ImageDraw
except ImportError:
    # Mit python -I fehlt der Benutzerordner, dort liegt PIL
    sys.path.append(site.getusersitepackages())
    from PIL import Image, ImageDraw

R = os.path.dirname(A)
P = os.path.join(A, 'pack')

RAR = {'gewoehnlich': ((200, 200, 200), (120, 120, 120)), 'ungewoehnlich': ((111, 214, 106), (50, 120, 50)), 'selten': ((90, 169, 255), (30, 70, 150)),
       'episch': ((184, 102, 255), (80, 30, 140)), 'legendaer': ((255, 214, 90), (200, 110, 20)), 'mythisch': ((255, 127, 176), (190, 20, 60)),
       'goettlich': ((255, 243, 176), (90, 200, 230)), 'urzeitlich': ((255, 90, 216), (100, 40, 230))}


def mix(a, b, t):
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


def tooltip():
    d = os.path.join(P, 'assets/awakened/textures/gui/sprites/tooltip')
    os.makedirs(d, exist_ok=True)
    for i, (n, (hi, lo)) in enumerate(RAR.items()):
        bg = Image.new('RGBA', (100, 100), (0, 0, 0, 0))
        px = bg.load()
        for y in range(8, 92):
            for x in range(8, 92):
                t = (y - 8) / 84
                c = mix((18, 14, 26), mix(lo, (0, 0, 0), 0.86), t)
                px[x, y] = c + (244,)
        for x in range(9, 91):
            px[x, 7] = px[x, 92] = (12, 9, 18, 244)
        for y in range(9, 91):
            px[7, y] = px[92, y] = (12, 9, 18, 244)
        bg.save(os.path.join(d, n + '_background.png'))
        fr = Image.new('RGBA', (100, 100), (0, 0, 0, 0))
        dr = ImageDraw.Draw(fr)
        f = fr.load()
        for k in range(9, 91):
            t = k / 100
            c = mix(hi, lo, t)
            f[k, 9] = hi + (255,)
            f[k, 90] = lo + (255,)
            f[9, k] = f[90, k] = c + (255,)
            f[k, 8] = f[k, 91] = mix(lo, (0, 0, 0), 0.55) + (200,)
            f[8, k] = f[91, k] = mix(lo, (0, 0, 0), 0.55) + (200,)
        # Ecken je Seltenheit aufwendiger
        size = min(6, 2 + i)
        for cx, cy, sx, sy in ((9, 9, 1, 1), (90, 9, -1, 1), (9, 90, 1, -1), (90, 90, -1, -1)):
            for k in range(size + 1):
                f[cx - sx * 1 + sx * k * 0, cy] = hi + (255,)
                x, y = cx + sx * k, cy + sy * (size - k)
                if 0 <= x < 100 and 0 <= y < 100 and i >= 2:
                    f[x, y] = mix(hi, lo, k / max(1, size)) + (255,)
            if i >= 3:
                for ox, oy in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)):
                    f[cx + ox, cy + oy] = hi + (255,)
            if i >= 4:
                for k in range(1, 5):
                    f[cx - sx * 3 + sx * (k - 1), cy - sy * 3] = mix(hi, lo, k / 5) + (255,)
                    f[cx - sx * 3, cy - sy * 3 + sy * (k - 1)] = mix(hi, lo, k / 5) + (255,)
        if i >= 5:
            for k in (48, 49, 50, 51):
                f[k, 8] = f[k, 91] = hi + (255,)
            f[49, 7] = f[50, 7] = f[49, 92] = f[50, 92] = hi + (255,)
        fr.save(os.path.join(d, n + '_frame.png'))
        meta = lambda b, st: {"gui": {"scaling": {"type": "nine_slice", "width": 100, "height": 100, "border": b, **({"stretch_inner": True} if st else {})}}}
        json.dump(meta(9, False), open(os.path.join(d, n + '_background.png.mcmeta'), 'w'))
        json.dump(meta(16 if i >= 2 else 10, True), open(os.path.join(d, n + '_frame.png.mcmeta'), 'w'))


def fluegel():
    """Fluegel fuer den Flugmodus neu bauen und pruefen (Drachenfluegel, Lichtschwingen)."""
    import fluegel as fl
    fl.bauen()
    fl.pruefen()
    for n in ('drachen_fluegel_l', 'drachen_fluegel_r', 'licht_fluegel_l', 'licht_fluegel_r'):
        for t in ('items', 'models'):
            assert os.path.exists(os.path.join(P, 'assets/awakened', t, 'fx', n + '.json')), (t, n)


def begleiter():
    """Skins und Zubehoer der Begleiterinnen neu bauen und pruefen (textures/entity/begleiter, fx/begleiter)."""
    import begleiter as bg
    bg.bauen()
    f = bg.pruefen()
    assert not f, f


def main():
    tooltip()
    fluegel()
    begleiter()
    json.dump({"pack": {"description": "Awakened", "pack_format": 97, "min_format": 97, "max_format": 97}}, open(os.path.join(P, 'pack.mcmeta'), 'w'))
    items = {}
    for n in ('index-waffen.json', 'index-ruestung.json'):
        f = os.path.join(A, n)
        if not os.path.exists(f):
            continue
        for k, v in json.load(open(f, encoding='utf-8')).items():
            if os.path.exists(os.path.join(P, 'assets/awakened/items/gear', k + '.json')):
                items[k] = v.get('equip')
    out = os.path.join(A, 'aus')
    os.makedirs(out, exist_ok=True)
    tmp = os.path.join(out, 'paket.zip')
    with zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for root, dirs, fs in os.walk(P):
            dirs.sort()
            for f in sorted(fs):
                p = os.path.join(root, f)
                rel = os.path.relpath(p, P).replace(os.sep, '/')
                data = open(p, 'rb').read()
                if f.endswith(('.json', '.mcmeta')):
                    data = json.dumps(json.loads(data), separators=(',', ':')).encode()
                i = zipfile.ZipInfo(rel, (2026, 1, 1, 0, 0, 0))
                i.compress_type = zipfile.ZIP_DEFLATED
                z.writestr(i, data)
    sha = hashlib.sha1(open(tmp, 'rb').read()).hexdigest()
    name = 'awakened-' + sha[:12] + '.zip'
    for f in os.listdir(out):
        if f.startswith('awakened-'):
            os.remove(os.path.join(out, f))
    os.replace(tmp, os.path.join(out, name))
    json.dump({"sha1": sha, "file": name, "items": items}, open(os.path.join(R, 'src/main/resources/awakened_art.json'), 'w'), indent=0)
    print(name, len(items), 'Teile', os.path.getsize(os.path.join(out, name)) // 1024, 'KB')


main()
