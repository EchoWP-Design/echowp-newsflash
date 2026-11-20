package de.echowp.newsflash;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/** Lädt alle aktiven Feeds parallel und speichert neue Artikel. */
public final class Fetcher {
    private Fetcher() {}

    public static class Result {
        public int ok, failed, added;
        public List<Article> fresh = Collections.synchronizedList(new ArrayList<Article>());
    }

    private static final AtomicBoolean RUNNING = new AtomicBoolean(false);
    private static final long MAX_AGE = 4L * 86400000L;
    /** Fachquellen (Blogs, Journale) erscheinen selten: dort gelten 30 Tage. */
    static final long MAX_AGE_SLOW = 30L * 86400000L;
    static final String UA = "Mozilla/5.0 (Linux; Android 14) EchoWP-Newsflash/1.0 (RSS-Reader)";

    public static boolean isRunning() {
        return RUNNING.get();
    }

    /** Blockiert bis alle Feeds geladen sind (höchstens ca. 40 Sekunden). Null, wenn schon ein Lauf aktiv ist. */
    public static Result refresh(Context ctx, final boolean markNotified) {
        if (!RUNNING.compareAndSet(false, true)) return null;
        final Result r = new Result();
        try {
            final Db db = Db.get(ctx);
            db.ensureDefaults();
            List<Feed> feeds = db.feeds();
            ExecutorService pool = Executors.newFixedThreadPool(8);
            final AtomicInteger ok = new AtomicInteger(), failed = new AtomicInteger(), added = new AtomicInteger();
            for (final Feed f : feeds) {
                if (!f.enabled) continue;
                pool.execute(new Runnable() {
                    public void run() {
                        try {
                            FeedParser.Result items = download(f.url);
                            // leere, aber gültige Feeds (z. B. Suche ohne aktuelle Treffer) sind kein Fehler
                            if (items.isEmpty() && !items.feed) throw new Exception("kein RSS-/Atom-Feed");
                            long now = System.currentTimeMillis();
                            List<Article> batch = new ArrayList<Article>();
                            for (FeedParser.Item it : items) {
                                Article a = toArticle(f, it, now);
                                if (a == null) continue;
                                a.notified = markNotified;
                                batch.add(a);
                            }
                            List<Article> ins = db.storeFeedResult(f.url, "OK · " + items.size() + " Einträge", batch);
                            r.fresh.addAll(ins);
                            added.addAndGet(ins.size());
                            ok.incrementAndGet();
                        } catch (Throwable t) {
                            failed.incrementAndGet();
                            String m = t.getMessage();
                            if (m == null) m = t.getClass().getSimpleName();
                            try {
                                db.setFeedStatus(f.url, "Fehler: " + Text.cut(m, 60), false);
                            } catch (Throwable ignored) {
                            }
                        }
                    }
                });
            }
            pool.shutdown();
            try {
                if (!pool.awaitTermination(40, TimeUnit.SECONDS)) pool.shutdownNow();
            } catch (InterruptedException ignored) {
            }
            r.ok = ok.get();
            r.failed = failed.get();
            r.added = added.get();
            try {
                db.cleanup(System.currentTimeMillis());
            } catch (Throwable ignored) {
            }
            SharedPreferences p = ctx.getSharedPreferences("p", Context.MODE_PRIVATE);
            p.edit().putLong("lastRefresh", System.currentTimeMillis())
                    .putInt("lastFailed", r.failed).putInt("lastOk", r.ok).apply();
        } finally {
            RUNNING.set(false);
        }
        return r;
    }

    static FeedParser.Result download(String address) throws Exception {
        String u = address;
        for (int hop = 0; hop < 4; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            try {
                c.setConnectTimeout(7000);
                c.setReadTimeout(12000);
                c.setInstanceFollowRedirects(true);
                c.setRequestProperty("User-Agent", UA);
                c.setRequestProperty("Accept",
                        "application/rss+xml, application/atom+xml, application/xml;q=0.9, text/xml;q=0.8, */*;q=0.5");
                c.setRequestProperty("Accept-Language", "de-DE,de;q=0.9,en;q=0.7");
                int code = c.getResponseCode();
                if (code >= 300 && code < 400) {
                    String loc = c.getHeaderField("Location");
                    if (loc == null) throw new Exception("HTTP " + code);
                    u = new URL(new URL(u), loc).toString();
                    // unverschlüsselte Weiterleitungen (z. B. Feedburner) auf https anheben
                    if (u.startsWith("http://")) u = "https://" + u.substring(7);
                    continue;
                }
                if (code != 200) throw new Exception("HTTP " + code);
                InputStream in = c.getInputStream();
                try {
                    return FeedParser.parse(in);
                } finally {
                    try {
                        in.close();
                    } catch (Exception ignored) {
                    }
                }
            } finally {
                c.disconnect();
            }
        }
        throw new Exception("zu viele Weiterleitungen");
    }

    static Article toArticle(Feed f, FeedParser.Item it, long now) {
        String link = it.link == null ? null : it.link.trim();
        if (link == null || !(link.startsWith("http://") || link.startsWith("https://"))) return null;
        String title = Text.plain(it.title);
        if (title.isEmpty()) return null;
        Article a = new Article();
        a.source = f.source;
        String summary = Text.plain(it.description != null ? it.description : it.content);
        if (FeedCatalog.GNEWS.equals(f.source)) {
            // Google News: "Schlagzeile - Quelle", die Beschreibung wiederholt nur den Titel
            String src = it.sourceName == null ? null : Text.plain(it.sourceName);
            int i = title.lastIndexOf(" - ");
            if (src == null && i > 0) src = title.substring(i + 3).trim();
            if (i > 0) title = title.substring(0, i).trim();
            if (src != null && !src.isEmpty()) a.source = src;
            summary = "";
        }
        if (summary.equals(title)) summary = "";
        a.title = Text.cut(title, 220);
        a.summary = Text.cut(summary, 320);
        a.link = link;
        a.id = sha1(link);
        a.feedUrl = f.url;
        String img = it.image;
        if (img == null) img = Text.firstImage(it.content);
        if (img == null) img = Text.firstImage(it.description);
        a.image = Text.fixUrl(img == null ? null : Text.decode(img));
        long d = FeedParser.parseDate(it.date);
        if (d <= 0 || d > now + 600000L) d = now;
        if (now - d > (Topics.SLOW.equals(f.topic) ? MAX_AGE_SLOW : MAX_AGE)) return null;
        a.published = d;
        a.fetched = now;
        a.paywall = Text.paywall(it.title, link);
        String topics = Topics.classify(a.title, a.summary, f.topic);
        String region = f.region == null ? "DE" : f.region;
        if (Topics.mentionsLocal(a.title, a.summary)) {
            if (!("," + topics + ",").contains(",region,")) topics = "region," + topics;
            region = addRegion(addRegion(region, "LOC"), "BW");
        } else if (Topics.mentionsBW(a.title, a.summary)) {
            region = addRegion(region, "BW");
        }
        a.topics = topics;
        a.region = region;
        return a;
    }

    private static String addRegion(String list, String r) {
        return ("," + list + ",").contains("," + r + ",") ? list : list + "," + r;
    }

    static String sha1(String s) {
        try {
            byte[] b = MessageDigest.getInstance("SHA-1").digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 10; i++) sb.append(String.format("%02x", b[i] & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
