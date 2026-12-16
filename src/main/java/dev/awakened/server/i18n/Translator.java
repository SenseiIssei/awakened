package dev.awakened.server.i18n;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import dev.awakened.server.Awakened;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.codec.StreamCodec;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Deutsch nach Englisch. Das Woerterbuch (awakened_en.json) kennt ganze
 * Texte und Muster mit {}; eingesetzte Teile werden selbst wieder uebersetzt.
 * Zahlen spielen beim Vergleich keine Rolle.
 */
public final class Translator {
    private Translator() {}

    /** Platzhalter fuer die k-te Zahl eines Textes. */
    private static final char NUM = '', GAP = '', DONE = '';
    private static final int NUMS = 0x700, MAX = 30000;

    private record Template(String[] lit, String[] out, int[] order, int weight, boolean strict, String longest) {}
    private record Wrapped(List<String> de, List<String> en) {}

    private static final Map<String, String> EXACT = new HashMap<>(), UPPER = new HashMap<>();
    private static final List<Template> TEMPLATES = new ArrayList<>();
    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<Wrapped>> WRAPPED = new ConcurrentHashMap<>();
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();
    /** Nur fuer Tests: Texte ohne Uebersetzung. */
    public static final Set<String> MISSING = System.getProperty("awakened.missing") == null ? null : ConcurrentHashMap.newKeySet();

    static { load(); }

    private static void load() {
        try (var in = Translator.class.getResourceAsStream("/awakened_en.json")) {
            if (in == null) { Awakened.LOG.warn("[System] Woerterbuch fehlt"); return; }
            Map<String, String> m = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), new TypeToken<Map<String, String>>() {}.getType());
            for (var e : m.entrySet()) add(e.getKey(), e.getValue());
            TEMPLATES.sort((a, b) -> b.weight - a.weight);
        } catch (Exception e) { Awakened.LOG.error("[System] Woerterbuch", e); }
    }

    private static void add(String de, String en) {
        List<String> nd = new ArrayList<>(), ne = new ArrayList<>();
        String kd = norm(de.replaceAll("\\{\\d*}", String.valueOf(GAP)), nd);
        List<Integer> order = new ArrayList<>();
        Matcher m = Pattern.compile("\\{(\\d*)}").matcher(en);
        int auto = 0;
        while (m.find()) order.add(m.group(1).isEmpty() ? auto++ : Integer.parseInt(m.group(1)));
        String ke = norm(en.replaceAll("\\{\\d*}", String.valueOf(GAP)), ne);
        // Zahlen der Uebersetzung denen des Originals zuordnen
        StringBuilder b = new StringBuilder();
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < nd.size(); i++) free.add(i);
        for (int i = 0; i < ke.length(); i++) {
            char c = ke.charAt(i);
            if (!num(c)) { b.append(c); continue; }
            String v = ne.get(c - NUM);
            Integer hit = null;
            for (Integer k : free) if (english(nd.get(k)).equals(english(v))) { hit = k; break; }
            if (hit == null) b.append(v);
            else { b.append((char) (NUM + hit)); free.remove(hit); }
        }
        ke = b.toString();
        if (kd.indexOf(GAP) < 0) {
            // Kommt eine Zahl im Englischen nicht vor, gilt der Eintrag nur woertlich
            if (!free.isEmpty()) { EXACT.putIfAbsent("=" + de, en); return; }
            EXACT.putIfAbsent(kd, ke);
            UPPER.putIfAbsent(upper(kd), upper(ke));
            return;
        }
        String[] lit = kd.split(String.valueOf(GAP), -1), out = ke.split(String.valueOf(GAP), -1);
        int weight = 0, letters = 0;
        String longest = "";
        for (String s : lit) {
            weight += s.length();
            for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) letters++;
            if (s.length() > longest.length() && !hasNum(s)) longest = s;
        }
        if (letters < 3 || out.length != lit.length) return;
        int[] o = new int[order.size()];
        for (int i = 0; i < o.length; i++) o[i] = Math.min(order.get(i), lit.length - 2);
        TEMPLATES.add(new Template(lit, out, o, weight, letters < 9, longest));
    }

    private static String upper(String s) { return s.toUpperCase(Locale.GERMAN); }

    /** Zahlen durch Platzhalter ersetzen. */
    private static String norm(String s, List<String> nums) {
        int n = s.length();
        StringBuilder b = null;
        int i = 0;
        while (i < n) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') { if (b != null) b.append(c); i++; continue; }
            if (b == null) { b = new StringBuilder(n); b.append(s, 0, i); }
            int j = i + 1;
            while (j < n) {
                char d = s.charAt(j);
                if (d >= '0' && d <= '9') { j++; continue; }
                if ((d == '.' || d == ',' || d == ':') && j + 1 < n && s.charAt(j + 1) >= '0' && s.charAt(j + 1) <= '9') { j++; continue; }
                break;
            }
            if (nums.size() >= NUMS) { b.append(s, i, j); i = j; continue; }
            b.append((char) (NUM + nums.size()));
            nums.add(s.substring(i, j));
            i = j;
        }
        return b == null ? s : b.toString();
    }

    private static String english(String num) {
        if (num.indexOf(',') >= 0 && num.indexOf('.') < 0 && num.indexOf(',') == num.lastIndexOf(',')) return num.replace(',', '.');
        return num;
    }

    /** Ein ganzer Text. Ohne Treffer kommt er unveraendert zurueck. */
    public static String tr(String s) {
        if (!letters(s)) return number(s);
        String word = EXACT.get("=" + s);
        if (word != null) return word;
        List<String> nums = new ArrayList<>(4);
        String k = norm(s, nums);
        String r = CACHE.get(k);
        if (r == null) {
            r = find(k, 0);
            if (r == null) {
                if (MISSING != null && MISSING.size() < 20000) MISSING.add(s);
                r = k;
            }
            if (CACHE.size() > MAX) CACHE.clear();
            CACHE.put(k, r);
        }
        if (r.equals(k)) return s;
        if (nums.isEmpty()) return r;
        StringBuilder b = new StringBuilder(r.length() + 8);
        for (int i = 0; i < r.length(); i++) {
            char c = r.charAt(i);
            if (c >= NUM && c < NUM + nums.size()) b.append(english(nums.get(c - NUM)));
            else b.append(c);
        }
        return b.toString();
    }

    /** "12,5 %" wird zu "12.5 %". */
    private static String number(String s) {
        int c = s.indexOf(',');
        if (c <= 0 || c != s.lastIndexOf(',') || c + 1 >= s.length()) return s;
        return Character.isDigit(s.charAt(c - 1)) && Character.isDigit(s.charAt(c + 1)) ? s.replace(',', '.') : s;
    }

    private static boolean num(char c) { return c >= NUM && c < NUM + NUMS; }

    private static boolean hasNum(String s) {
        for (int i = 0; i < s.length(); i++) if (num(s.charAt(i))) return true;
        return false;
    }

    private static boolean letters(String s) {
        for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) return true;
        return false;
    }

    /** Eingesetztes: Zahlen und Zeichen sind schon fertig, sonst nachschlagen; notfalls unveraendert. */
    private static String part(String s, int depth) {
        if (!letters(s)) return s;
        String r = find(s, depth + 1);
        return r == null ? s : r;
    }

    private static String exact(String k) {
        String t = k.strip();
        if (t.isEmpty()) return null;
        String head = k.substring(0, k.indexOf(t)), tail = k.substring(head.length() + t.length());
        String q = renum(k), n = renum(t);
        String r = EXACT.get(q);
        if (r != null) return back(r, k);
        for (String v : new String[]{n, n + " ", " " + n, " " + n + " "}) {
            r = EXACT.get(v);
            if (r != null) return head + back(r.strip(), t) + tail;
        }
        // Satzzeichen am Ende, das im Woerterbuch fehlt
        if (t.length() > 2 && ":.!,".indexOf(t.charAt(t.length() - 1)) >= 0) {
            r = EXACT.get(n.substring(0, n.length() - 1));
            if (r != null) return head + back(r, t) + t.charAt(t.length() - 1) + tail;
        }
        if (t.length() > 2 && t.equals(upper(t))) {
            r = UPPER.get(n);
            if (r != null) return head + back(r, t) + tail;
        }
        return null;
    }

    /** Zahlen eines Ausschnitts neu von 0 an zaehlen, wie im Woerterbuch. */
    private static String renum(String k) {
        if (!hasNum(k)) return k;
        StringBuilder b = new StringBuilder(k.length());
        int n = 0;
        for (int i = 0; i < k.length(); i++) {
            char c = k.charAt(i);
            b.append(num(c) ? (char) (NUM + n++) : c);
        }
        return b.toString();
    }

    private static String back(String r, String k) {
        if (!hasNum(k)) return r;
        List<Character> map = new ArrayList<>(4);
        for (int i = 0; i < k.length(); i++) if (num(k.charAt(i))) map.add(k.charAt(i));
        StringBuilder b = new StringBuilder(r.length());
        for (int i = 0; i < r.length(); i++) {
            char c = r.charAt(i);
            b.append(num(c) && c - NUM < map.size() ? map.get(c - NUM).charValue() : c);
        }
        return b.toString();
    }

    private static final String[] SEPS = {" · ", "  ", " | ", ", ", ": ", " + ", " (", " / ", " > ", "» "};

    private static String find(String k, int depth) {
        if (k.length() > 2000) return null;
        String r = exact(k);
        if (r != null || depth > 3) return r;
        if (k.indexOf('\n') >= 0) {
            StringBuilder b = new StringBuilder();
            boolean hit = false, first = true;
            for (String s : k.split("\n", -1)) {
                if (!first) b.append('\n');
                first = false;
                String t = letters(s) ? find(s, depth + 1) : null;
                hit |= t != null;
                b.append(t == null ? s : t);
            }
            return hit ? b.toString() : null;
        }
        for (Template t : TEMPLATES) {
            if (!k.contains(t.longest)) continue;
            String m = match(t, k, depth);
            if (m != null) return m;
        }
        // Roemische Stufe am Ende: "Blitzschlag III"
        int sp = k.lastIndexOf(' ');
        if (sp > 0 && sp < k.length() - 1 && roman(k, sp + 1)) {
            String t = exact(k.substring(0, sp));
            if (t != null) return t + k.substring(sp);
        }
        // Zahl oder Zeichen vor oder nach einem bekannten Text
        int f = 0, e = k.length();
        while (f < e && !Character.isLetter(k.charAt(f))) f++;
        while (e > f && !Character.isLetter(k.charAt(e - 1))) e--;
        if (e > f && (f > 0 || e < k.length())) {
            String t = exact(k.substring(f, e));
            if (t != null) return k.substring(0, f) + t + k.substring(e);
        }
        for (String sep : SEPS) {
            int at = k.indexOf(sep);
            if (at < 0) continue;
            String a = k.substring(0, at), b = k.substring(at + sep.length()), end = "";
            if (sep.equals(" (") && b.endsWith(")")) { end = ")"; b = b.substring(0, b.length() - 1); }
            String x = part(a, depth), y = part(b, depth);
            if (x.equals(a) && y.equals(b)) continue;
            return x + sep + y + end;
        }
        return null;
    }

    private static boolean roman(String s, int from) {
        for (int i = from; i < s.length(); i++) if ("IVX".indexOf(s.charAt(i)) < 0) return false;
        return true;
    }

    private static String match(Template t, String k, int depth) {
        String[] lit = t.lit;
        int n = lit.length - 1;
        if (!starts(k, 0, lit[0])) return null;
        String[] in = new String[n];
        int at = lit[0].length();
        for (int i = 1; i <= n; i++) {
            int p = i == n ? k.length() - lit[n].length() : indexOf(k, lit[i], at);
            if (p < at || !starts(k, p, lit[i])) return null;
            in[i - 1] = k.substring(at, p);
            if (t.strict && !in[i - 1].isEmpty()) {
                String l = lit[i - 1], r = lit[i], x = in[i - 1];
                if (!l.isEmpty() && Character.isLetter(l.charAt(l.length() - 1)) && Character.isLetter(x.charAt(0))) return null;
                if (!r.isEmpty() && Character.isLetter(r.charAt(0)) && Character.isLetter(x.charAt(x.length() - 1))) return null;
            }
            at = p + lit[i].length();
        }
        if (at != k.length()) return null;
        // Zahlen aus dem festen Text der Reihe nach sammeln
        List<Character> fix = new ArrayList<>(2);
        int pos = 0;
        for (int i = 0; i <= n; i++) {
            for (int j = 0; j < lit[i].length(); j++) if (num(k.charAt(pos + j))) fix.add(k.charAt(pos + j));
            pos += lit[i].length() + (i < n ? in[i].length() : 0);
        }
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.out.length; i++) {
            for (int j = 0; j < t.out[i].length(); j++) {
                char c = t.out[i].charAt(j);
                b.append(num(c) && c - NUM < fix.size() ? fix.get(c - NUM).charValue() : c);
            }
            if (i < t.order.length) b.append(part(in[t.order[i]], depth));
        }
        return b.toString();
    }

    private static boolean same(char a, char b) { return a == b || (num(a) && num(b)); }

    private static boolean starts(String k, int at, String lit) {
        if (at < 0 || at + lit.length() > k.length()) return false;
        for (int i = 0; i < lit.length(); i++) if (!same(k.charAt(at + i), lit.charAt(i))) return false;
        return true;
    }

    private static int indexOf(String k, String lit, int from) {
        if (lit.isEmpty()) return from;
        for (int i = from; i + lit.length() <= k.length(); i++) if (starts(k, i, lit)) return i;
        return -1;
    }

    // ---------------- Umbrochene Texte ----------------

    /** Vom Zeilenumbruch gemeldet, damit zusammengehoerige Zeilen wiedererkannt werden. */
    public static void wrapped(String full, List<String> lines, int width) {
        if (lines.size() < 2 || SEEN.size() > 20000 || !SEEN.add(width + "|" + full)) return;
        String en = tr(full);
        if (en.equals(full)) return;
        WRAPPED.computeIfAbsent(lines.get(0), x -> new CopyOnWriteArrayList<>()).add(new Wrapped(List.copyOf(lines), split(en, width)));
    }

    private static List<String> split(String s, int width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String w : s.split(" ")) {
            if (!line.isEmpty() && line.length() + 1 + w.length() > width) { out.add(line.toString()); line.setLength(0); }
            if (!line.isEmpty()) line.append(' ');
            line.append(w);
        }
        if (!line.isEmpty()) out.add(line.toString());
        return List.copyOf(out);
    }

    /** Beschreibungszeilen: umbrochene Absaetze am Stueck, der Rest einzeln. */
    public static List<Component> lore(List<Component> in) {
        List<Component> out = new ArrayList<>(in.size() + 2);
        boolean change = false;
        for (int i = 0; i < in.size(); ) {
            Component c = in.get(i);
            Wrapped hit = null;
            for (String leaf : leaves(c)) {
                List<Wrapped> l = WRAPPED.get(leaf);
                if (l == null) continue;
                for (Wrapped w : l) {
                    if ((hit != null && hit.de.size() >= w.de.size()) || i + w.de.size() > in.size()) continue;
                    boolean ok = true;
                    for (int k = 1; k < w.de.size() && ok; k++) ok = leaves(in.get(i + k)).contains(w.de.get(k));
                    if (ok) hit = w;
                }
            }
            if (hit != null) {
                int n = hit.de.size();
                for (int k = 0; k < hit.en.size(); k++) {
                    int src = Math.min(k, n - 1);
                    out.add(component(replace(in.get(i + src), hit.de.get(src), DONE + hit.en.get(k))));
                }
                i += n;
                change = true;
            } else {
                Component t = component(c);
                change |= t != c;
                out.add(t);
                i++;
            }
        }
        while (out.size() > 256) out.remove(out.size() - 1);
        return change ? out : in;
    }

    private static List<String> leaves(Component c) {
        List<String> l = new ArrayList<>(3);
        leaves(c, l);
        return l;
    }

    private static void leaves(Component c, List<String> l) {
        if (c.getContents() instanceof PlainTextContents t && !t.text().isBlank()) l.add(t.text());
        for (Component s : c.getSiblings()) leaves(s, l);
    }

    private static Component replace(Component c, String from, String to) {
        ComponentContents k = c.getContents();
        if (k instanceof PlainTextContents t && t.text().equals(from)) k = PlainTextContents.create(to);
        MutableComponent m = MutableComponent.create(k).setStyle(c.getStyle());
        for (Component s : c.getSiblings()) m.append(replace(s, from, to));
        return m;
    }

    // ---------------- Komponenten ----------------

    /** Uebersetzte Komponente; unveraendert dieselbe Instanz. */
    public static Component component(Component c) {
        ComponentContents k = c.getContents(), nk = k;
        if (k instanceof PlainTextContents t) {
            String s = t.text();
            if (!s.isEmpty()) {
                String e = s.charAt(0) == DONE ? s.substring(1) : tr(s);
                if (!e.equals(s)) nk = PlainTextContents.create(e);
            }
        } else if (k instanceof TranslatableContents t) {
            Object[] a = t.getArgs(), b = null;
            for (int i = 0; i < a.length; i++) {
                if (!(a[i] instanceof Component x)) continue;
                Component y = component(x);
                if (y != x) { if (b == null) b = a.clone(); b[i] = y; }
            }
            if (b != null) nk = new TranslatableContents(t.getKey(), t.getFallback(), b);
        }
        Style st = c.getStyle(), ns = st;
        if (st.getHoverEvent() instanceof HoverEvent.ShowText h) {
            Component y = component(h.value());
            if (y != h.value()) ns = st.withHoverEvent(new HoverEvent.ShowText(y));
        }
        List<Component> sib = c.getSiblings(), nsib = sib;
        for (int i = 0; i < sib.size(); i++) {
            Component x = sib.get(i), y = component(x);
            if (y != x) { if (nsib == sib) nsib = new ArrayList<>(sib); nsib.set(i, y); }
        }
        if (nk == k && ns == st && nsib == sib) return c;
        MutableComponent m = MutableComponent.create(nk).setStyle(ns);
        for (Component x : nsib) m.append(x);
        return m;
    }

    /** Codec, der beim Verschicken an englische Clients uebersetzt. */
    public static <B> StreamCodec<B, Component> codec(StreamCodec<B, Component> in) {
        return StreamCodec.of((b, c) -> in.encode(b, Lang.active() ? safe(c) : c), in::decode);
    }

    private static Component safe(Component c) {
        try { return component(c); } catch (RuntimeException e) {
            Awakened.LOG.error("[System] Uebersetzen: " + c.getString(), e);
            return c;
        }
    }
}
