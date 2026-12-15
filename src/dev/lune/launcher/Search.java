package dev.lune.launcher;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Ranks apps for a search query. Better kinds of match come first:
 *   0 name starts with the query        "spo"  -> Spotify
 *   1 a word starts with it             "maps" -> Google Maps
 *   2 the initials start with it        "gm"   -> Google Maps
 *   3 the name contains it              "tify" -> Spotify
 *   4 one typo away from a word         "gmial"-> Gmail
 *   5 letters appear in order           "sptfy"-> Spotify
 * Both the custom name and the original name are checked. Within a tier, apps
 * opened more often come first, then alphabetical.
 */
final class Search {

    private Search() { }

    static List<AppEntry> rank(List<AppEntry> apps, String rawQuery, final Map<String, Integer> usage) {
        String q = normalize(rawQuery);
        final List<AppEntry> out = new ArrayList<>();
        if (q.isEmpty()) return out;
        final Map<AppEntry, Integer> tier = new java.util.HashMap<>();
        final Map<AppEntry, Integer> order = new java.util.HashMap<>();
        for (int i = 0; i < apps.size(); i++) {
            AppEntry a = apps.get(i);
            int t = tier(normalize(a.sortKey), q);
            if (a.renamed()) t = Math.min(t, tier(normalize(a.origKey), q));
            if (t == Integer.MAX_VALUE) continue;
            tier.put(a, t);
            order.put(a, i);
            out.add(a);
        }
        Collections.sort(out, new Comparator<AppEntry>() {
            @Override public int compare(AppEntry a, AppEntry b) {
                int c = Integer.compare(tier.get(a), tier.get(b));
                if (c != 0) return c;
                c = Integer.compare(count(usage, b), count(usage, a));
                if (c != 0) return c;
                return Integer.compare(order.get(a), order.get(b));
            }
        });
        return out;
    }

    private static int count(Map<String, Integer> usage, AppEntry a) {
        Integer n = usage.get(a.key);
        return n == null ? 0 : n;
    }

    /** Lowercase, accents removed ("Café" -> "cafe"), whitespace collapsed. */
    static String normalize(String s) {
        String n = Normalizer.normalize(s.toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return n.trim().replaceAll("\\s+", " ");
    }

    /** Match tier for one name, or MAX_VALUE for no match. */
    private static int tier(String name, String q) {
        if (name.startsWith(q)) return 0;
        String[] words = name.split("[\\s\\-_.:]+");
        for (String w : words) if (w.startsWith(q)) return 1;
        if (q.length() >= 2 && words.length >= 2 && q.indexOf(' ') < 0) {
            StringBuilder ini = new StringBuilder();
            for (String w : words) if (!w.isEmpty()) ini.append(w.charAt(0));
            if (ini.toString().startsWith(q)) return 2;
        }
        if (name.contains(q)) return 3;
        if (q.length() >= 4) {
            for (String w : words) {
                if (w.length() < q.length() - 1) continue;
                // Compare against the word's start, so "gmial" matches "gmail" and "spotfi" "spotify".
                String head = w.substring(0, Math.min(w.length(), q.length()));
                if (typoDistance(head, q) <= 1) return 4;
            }
        }
        if (q.length() >= 3 && isSubsequence(q.replace(" ", ""), name.replace(" ", ""))) return 5;
        return Integer.MAX_VALUE;
    }

    private static boolean isSubsequence(String q, String s) {
        int j = 0;
        for (int i = 0; i < s.length() && j < q.length(); i++) if (s.charAt(i) == q.charAt(j)) j++;
        return j == q.length();
    }

    /** Edit distance where swapping two neighbouring letters counts as one edit. */
    private static int typoDistance(String a, String b) {
        int n = a.length(), m = b.length();
        int[][] d = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) d[i][0] = i;
        for (int j = 0; j <= m; j++) d[0][j] = j;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1))
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
            }
        }
        return d[n][m];
    }
}
