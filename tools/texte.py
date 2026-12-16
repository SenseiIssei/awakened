"""Sammelt alle sichtbaren deutschen Texte aus dem Quelltext als Muster.

Zusammengesetzte Ausdruecke ("Noch " + n + " Leben") werden zu einem Muster mit
Platzhaltern: "Noch {} Leben". Ausgabe: JSON-Liste (sortiert, ohne Doppelte).
Aufruf: python texte.py <quellordner> <ausgabe.json>
"""
import json, os, re, sys

SRC, OUT = sys.argv[1], sys.argv[2]
TOK = re.compile(r'''//[^\n]*|/\*.*?\*/|"""(?:.*?)"""|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\])'|[A-Za-z_$][\w$]*|\d[\w.]*|\s+|.''', re.S)
IDENT = re.compile(r'^[a-z0-9_:./#%*+\-]*$')


def unesc(s):
    return bytes(s, 'utf-8').decode('unicode_escape').encode('latin-1').decode('utf-8') if '\\u' not in s and '\\' in s else s.replace('\\n', '\n').replace('\\"', '"').replace('\\\\', '\\')


def lit(t):
    body = t[1:-1]
    return body.replace('\\n', '\n').replace('\\"', '"').replace("\\'", "'").replace('\\\\', '\\')


def visible(s):
    core = s.replace('{}', '').strip()
    if not re.search(r'[A-Za-zÄÖÜäöüß]', core):
        return False
    if IDENT.match(core) and not re.search(r'[äöüß]', core):
        return False
    if re.match(r'^[a-z][a-z0-9_]*(\.[a-z0-9_]+)+$', core):
        return False
    if re.match(r'^[A-Z][A-Z0-9_]*$', core) and '_' in core:
        return False
    if core.startswith(('fs_', 'fs$', 'minecraft:', 'awakened', 'dev.awakened')):
        return False
    return True


def toks(src):
    for m in TOK.finditer(src):
        t = m.group(0)
        if t.isspace() or t.startswith('//') or t.startswith('/*'):
            continue
        yield t


def scan(src):
    ts = list(toks(src))
    found = set()
    n = len(ts)
    i = 0
    used = set()
    # Verkettungen: links oder rechts ein +, gleiche Klammertiefe
    for i in range(n):
        if not (ts[i].startswith('"') and not ts[i].startswith('"""')) or i in used:
            continue
        # LOG-Zeilen ueberspringen
        back = ' '.join(ts[max(0, i - 8):i])
        if re.search(r'LOG \. (info|warn|error|debug)', back):
            continue
        # nach links erweitern
        left = []
        j = i
        while j - 1 >= 0 and ts[j - 1] == '+':
            # Ausdruck vor dem + ueberspringen
            k = j - 2
            depth = 0
            start = k
            while k >= 0:
                t = ts[k]
                if t in ')]':
                    depth += 1
                elif t in '([':
                    if depth == 0:
                        break
                    depth -= 1
                elif depth == 0 and t in (',', ';', '{', '}', '=', '?', ':', '+', 'return', '>', '<', '&', '|', '-') and not (t in '-'):
                    break
                start = k
                k -= 1
            if start > j - 2:
                break
            seg = ts[start:j - 1]
            left.insert(0, seg)
            j = start
        parts = left + [[ts[i]]]
        used.add(i)
        e = i + 1
        while e < n and ts[e] == '+' and e + 1 < n:
            k = e + 1
            depth = 0
            while k < n:
                t = ts[k]
                if t in '([':
                    depth += 1
                elif t in ')]':
                    if depth == 0:
                        break
                    depth -= 1
                elif depth == 0 and t in (',', ';', '{', '}', '?', ':', '+'):
                    break
                k += 1
            seg = ts[e + 1:k]
            if not seg:
                break
            parts.append(seg)
            if len(seg) == 1 and seg[0].startswith('"'):
                used.add(e + 1)
            e = k
        out = ''
        for seg in parts:
            if len(seg) == 1 and seg[0].startswith('"'):
                out += lit(seg[0])
            else:
                if not out.endswith('{}'):
                    out += '{}'
        if visible(out):
            found.add(out)
    return found


alltext = {}
for root, _, fs in os.walk(SRC):
    for f in fs:
        if not f.endswith('.java') or os.sep + 'mixin' in root:
            continue
        p = os.path.join(root, f)
        rel = os.path.relpath(p, SRC).replace(os.sep, '/')
        for s in scan(open(p, encoding='utf-8').read()):
            alltext.setdefault(s, set()).add(rel)
json.dump([{'de': k, 'wo': sorted(v)[:2]} for k, v in sorted(alltext.items(), key=lambda x: (sorted(x[1])[0], x[0]))], open(OUT, 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
print(len(alltext), sum(len(k) for k in alltext))
