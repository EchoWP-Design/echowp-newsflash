package de.echowp.newsflash;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Sortierung des Feeds: Interesse x Aktualität, Duplikate zusammenführen, Neues einstreuen. */
public final class Ranker {
    private Ranker() {}

    public interface Weights {
        double topic(String id);

        double source(String name);
    }

    /** Jeder n-te Platz im "Für mich"-Feed ist für Themen außerhalb der Interessen reserviert. */
    public static final int EXPLORE_EVERY = 5;

    private static final Set<String> STOP = new HashSet<String>(Arrays.asList(
            "eine", "einer", "einem", "einen", "eines", "nach", "über", "unter", "gegen", "wird", "werden",
            "wurde", "sind", "sein", "seine", "ihre", "mehr", "auch", "noch", "sich", "nicht", "with",
            "from", "that", "this", "after", "over", "says", "will", "have", "wegen", "beim", "soll",
            "sollen", "will", "wollen", "kann", "können", "neue", "neuer", "neues", "neuen", "about",
            "their", "into", "what", "warum", "wieso", "dies", "diese", "dieser", "aber", "oder", "liveblog"));

    public static double maxTopicWeight(Article a, Weights w) {
        double max = 0;
        for (String t : a.topicList()) max = Math.max(max, w.topic(t));
        return max == 0 ? Topics.BASE_WEIGHT : max;
    }

    public static double interest(Article a, Weights w) {
        String[] ts = a.topicList();
        double max = 0, sum = 0;
        for (String t : ts) {
            double x = w.topic(t);
            max = Math.max(max, x);
            sum += x;
        }
        double topic = ts.length == 0 ? Topics.BASE_WEIGHT : 0.7 * max + 0.3 * (sum / ts.length);
        double src = Math.sqrt(Math.max(0.25, Math.min(4.0, w.source(a.source))));
        return topic * src;
    }

    public static double recency(long published, long now) {
        double hours = Math.max(0, (now - published) / 3600000.0);
        return 1.0 / Math.pow(1.0 + hours / 8.0, 1.1);
    }

    public static double score(Article a, Weights w, long now) {
        String[] ts = a.topicList();
        double rec = recency(a.published, now);
        if (ts.length > 0 && Topics.SLOW.equals(ts[0])) {
            // Fachbeiträge veralten langsamer als Tagesnachrichten
            double hours = Math.max(0, (now - a.published) / 3600000.0);
            rec = Math.max(rec, 1.0 / Math.pow(1.0 + hours / 48.0, 1.1));
        }
        double s = interest(a, w) * rec;
        if (a.read) s *= 0.25;
        else if (a.seen) s *= 0.6;
        return s;
    }

    static Set<String> tokens(String title) {
        Set<String> out = new HashSet<String>();
        if (title == null) return out;
        String[] parts = title.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{Nd}]+");
        for (String p : parts) if (p.length() >= 4 && !STOP.contains(p)) out.add(p);
        return out;
    }

    /** Entfernt Meldungen mit nahezu gleicher Schlagzeile; die erste in der Liste bleibt. */
    public static List<Article> dedupe(List<Article> sorted) {
        List<Article> kept = new ArrayList<Article>();
        Map<String, List<Integer>> index = new HashMap<String, List<Integer>>();
        Set<String> links = new HashSet<String>();
        for (Article a : sorted) {
            a.dupCount = 0;
            if (a.tokens == null) a.tokens = tokens(a.title);
            if (a.link != null && !links.add(a.link)) continue;
            Article dup = null;
            if (a.tokens.size() >= 3) {
                Map<Integer, Integer> shared = new HashMap<Integer, Integer>();
                for (String t : a.tokens) {
                    List<Integer> l = index.get(t);
                    if (l == null) continue;
                    for (Integer i : l) {
                        Integer c = shared.get(i);
                        shared.put(i, c == null ? 1 : c + 1);
                    }
                }
                for (Map.Entry<Integer, Integer> e : shared.entrySet()) {
                    Article k = kept.get(e.getKey());
                    if (Math.abs(k.published - a.published) > 48L * 3600000L) continue;
                    int inter = e.getValue();
                    int union = k.tokens.size() + a.tokens.size() - inter;
                    if (union > 0 && (double) inter / union >= 0.6) {
                        dup = k;
                        break;
                    }
                }
            }
            if (dup != null) {
                if (!a.source.equals(dup.source)) dup.dupCount++;
                continue;
            }
            int pos = kept.size();
            kept.add(a);
            for (String t : a.tokens) {
                List<Integer> l = index.get(t);
                if (l == null) {
                    l = new ArrayList<Integer>();
                    index.put(t, l);
                }
                l.add(pos);
            }
        }
        return kept;
    }

    public static final String DIGEST_SOURCE = "KI-Interpretation";

    private static boolean related(Article a, Article b) {
        if (a == b || a.source.equals(b.source)) return false;
        if (Math.abs(a.published - b.published) > 48L * 3600000L) return false;
        int inter = 0;
        Set<String> small = a.tokens.size() < b.tokens.size() ? a.tokens : b.tokens;
        Set<String> big = small == a.tokens ? b.tokens : a.tokens;
        for (String t : small) if (big.contains(t)) inter++;
        if (inter < 3) return false;
        int union = a.tokens.size() + b.tokens.size() - inter;
        return inter >= 5 || (double) inter / union >= 0.3;
    }

    /**
     * Bezahlartikel behandeln: Gibt es zum selben Thema frei lesbare Artikel anderer Quellen, werden
     * sie als Alternativen angehängt. Gibt es nur weitere Bezahl-Anrisse, werden die frei sichtbaren
     * Textauszüge zu einer gekennzeichneten Zusammenfassung ("KI-Interpretation") gebündelt.
     */
    public static List<Article> resolvePaywalls(List<Article> in, boolean hidePaywall) {
        Map<String, List<Article>> index = new HashMap<String, List<Article>>();
        boolean any = false;
        for (Article a : in) {
            a.alternatives = null;
            if (a.tokens == null) a.tokens = tokens(a.title);
            any |= a.paywall;
            for (String t : a.tokens) {
                List<Article> l = index.get(t);
                if (l == null) {
                    l = new ArrayList<Article>();
                    index.put(t, l);
                }
                l.add(a);
            }
        }
        if (!any) return in;
        Set<Article> removed = new HashSet<Article>();
        List<Article> digests = new ArrayList<Article>();
        for (Article p : in) {
            if (!p.paywall || removed.contains(p) || p.tokens.size() < 3) continue;
            Set<Article> cand = new HashSet<Article>();
            for (String t : p.tokens) {
                List<Article> l = index.get(t);
                if (l != null && l.size() < 400) cand.addAll(l);
            }
            List<Article> free = new ArrayList<Article>(), paid = new ArrayList<Article>();
            for (Article c : cand) {
                if (!related(p, c)) continue;
                if (c.paywall) paid.add(c);
                else free.add(c);
            }
            if (!free.isEmpty()) {
                Collections.sort(free, new Comparator<Article>() {
                    public int compare(Article a, Article b) {
                        return a.published == b.published ? 0 : (a.published > b.published ? -1 : 1);
                    }
                });
                p.alternatives = free.size() > 4 ? new ArrayList<Article>(free.subList(0, 4)) : free;
                continue;
            }
            List<Article> parts = new ArrayList<Article>();
            parts.add(p);
            Set<String> sources = new HashSet<String>();
            sources.add(p.source);
            for (Article c : paid) {
                if (removed.contains(c) || !sources.add(c.source)) continue;
                parts.add(c);
                if (parts.size() >= 5) break;
            }
            if (parts.size() < 2) continue;
            removed.addAll(parts);
            digests.add(digest(parts));
        }
        List<Article> out = new ArrayList<Article>(in.size());
        for (Article a : in) {
            if (removed.contains(a)) continue;
            if (hidePaywall && a.paywall) continue;
            out.add(a);
        }
        out.addAll(digests);
        return out;
    }

    static Article digest(List<Article> parts) {
        Article p = parts.get(0);
        Article d = new Article();
        d.id = "ki:" + p.id;
        d.title = "Überblick: " + p.title;
        d.link = p.link;
        d.source = DIGEST_SOURCE;
        d.region = p.region;
        d.topics = p.topics;
        d.digestParts = parts;
        d.read = true;
        StringBuilder sb = new StringBuilder();
        for (Article a : parts) {
            d.published = Math.max(d.published, a.published);
            if (d.image == null) d.image = a.image;
            d.read &= a.read;
            String frag = a.summary == null || a.summary.length() < 30 ? a.title : a.summary;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(a.source).append(": ").append(Text.cut(frag, 140));
        }
        d.summary = sb.toString();
        d.liked = p.liked;
        d.bookmarked = p.bookmarked;
        d.seen = p.seen;
        d.tokens = p.tokens;
        return d;
    }

    /** Chronologische Liste (für Regionen-Tabs). */
    public static List<Article> chrono(List<Article> in) {
        List<Article> l = new ArrayList<Article>(in);
        Collections.sort(l, new Comparator<Article>() {
            public int compare(Article a, Article b) {
                return a.published == b.published ? 0 : (a.published > b.published ? -1 : 1);
            }
        });
        return dedupe(l);
    }

    /** Personalisierter Feed. */
    public static List<Article> forYou(List<Article> in, final Weights w, long now) {
        List<Article> main = new ArrayList<Article>(in);
        for (Article a : main) a.score = score(a, w, now);
        Collections.sort(main, new Comparator<Article>() {
            public int compare(Article a, Article b) {
                return Double.compare(b.score, a.score);
            }
        });
        main = dedupe(main);

        // Entdecken-Pool: Themen, die aktuell nicht zu den Interessen zählen, das Neueste zuerst
        List<Article> explore = new ArrayList<Article>();
        for (Article a : main) {
            if (!a.read && !a.seen && maxTopicWeight(a, w) <= 1.5 && now - a.published < 36L * 3600000L)
                explore.add(a);
        }
        Collections.sort(explore, new Comparator<Article>() {
            public int compare(Article a, Article b) {
                return a.published == b.published ? 0 : (a.published > b.published ? -1 : 1);
            }
        });

        List<Article> out = new ArrayList<Article>(main.size());
        Set<String> used = new HashSet<String>();
        int mi = 0, ei = 0;
        String lastSource = null;
        while (out.size() < main.size()) {
            Article pick = null;
            if (out.size() % EXPLORE_EVERY == EXPLORE_EVERY - 1) {
                while (ei < explore.size() && used.contains(explore.get(ei).id)) ei++;
                if (ei < explore.size()) pick = explore.get(ei++);
            }
            if (pick == null) {
                while (mi < main.size() && used.contains(main.get(mi).id)) mi++;
                if (mi >= main.size()) break;
                pick = main.get(mi);
                // nicht dieselbe Quelle direkt hintereinander, wenn es eine nahe Alternative gibt
                if (lastSource != null && lastSource.equals(pick.source)) {
                    for (int j = mi + 1, seen = 0; j < main.size() && seen < 6; j++) {
                        Article c = main.get(j);
                        if (used.contains(c.id)) continue;
                        seen++;
                        if (!lastSource.equals(c.source)) {
                            pick = c;
                            break;
                        }
                    }
                }
            }
            used.add(pick.id);
            out.add(pick);
            lastSource = pick.source;
        }
        return out;
    }
}
