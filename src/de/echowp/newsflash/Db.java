package de.echowp.newsflash;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lokale Datenbank: Artikel, Quellen, Interessen-Gewichte. */
public class Db extends SQLiteOpenHelper {
    private static Db inst;

    public static synchronized Db get(Context c) {
        if (inst == null) inst = new Db(c.getApplicationContext());
        return inst;
    }

    private Db(Context c) {
        super(c, "news.db", null, 2);
    }

    @Override
    public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE articles (id TEXT PRIMARY KEY, title TEXT, summary TEXT, link TEXT,"
                + " image TEXT, source TEXT, feedUrl TEXT, region TEXT, topics TEXT, published INTEGER,"
                + " fetched INTEGER, paywall INTEGER DEFAULT 0, read INTEGER DEFAULT 0,"
                + " seen INTEGER DEFAULT 0, bookmarked INTEGER DEFAULT 0, hidden INTEGER DEFAULT 0,"
                + " liked INTEGER DEFAULT 0, notified INTEGER DEFAULT 0)");
        d.execSQL("CREATE INDEX idx_pub ON articles(published)");
        d.execSQL("CREATE TABLE feeds (url TEXT PRIMARY KEY, source TEXT, name TEXT, region TEXT,"
                + " topic TEXT, enabled INTEGER DEFAULT 1, custom INTEGER DEFAULT 0, status TEXT,"
                + " lastOk INTEGER DEFAULT 0)");
        d.execSQL("CREATE TABLE weights (k TEXT PRIMARY KEY, w REAL)");
        onUpgrade(d, 1, 2);
    }

    @Override
    public void onUpgrade(SQLiteDatabase d, int o, int n) {
        if (o < 2) d.execSQL("CREATE TABLE IF NOT EXISTS translations (id TEXT PRIMARY KEY, title TEXT, summary TEXT)");
    }

    public void putTranslation(String id, String title, String summary) {
        ContentValues v = new ContentValues();
        v.put("id", id);
        v.put("title", title);
        v.put("summary", summary);
        getWritableDatabase().insertWithOnConflict("translations", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    // ---------- Artikel ----------

    public boolean insert(Article a) {
        ContentValues v = new ContentValues();
        v.put("id", a.id);
        v.put("title", a.title);
        v.put("summary", a.summary);
        v.put("link", a.link);
        v.put("image", a.image);
        v.put("source", a.source);
        v.put("feedUrl", a.feedUrl);
        v.put("region", a.region);
        v.put("topics", a.topics);
        v.put("published", a.published);
        v.put("fetched", a.fetched);
        v.put("paywall", a.paywall ? 1 : 0);
        v.put("notified", a.notified ? 1 : 0);
        return getWritableDatabase().insertWithOnConflict("articles", null, v,
                SQLiteDatabase.CONFLICT_IGNORE) != -1;
    }

    /** Ergebnis eines Feed-Abrufs in einer Transaktion speichern; liefert die neu eingefügten Artikel. */
    public List<Article> storeFeedResult(String feedUrl, String status, List<Article> items) {
        List<Article> added = new ArrayList<Article>();
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (Article a : items) if (insert(a)) added.add(a);
            setFeedStatus(feedUrl, status, true);
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return added;
    }

    public List<Article> load(long since) {
        List<Article> out = new ArrayList<Article>();
        Cursor c = getReadableDatabase().rawQuery("SELECT a.id,a.title,a.summary,a.link,a.image,a.source,a.feedUrl,"
                + "a.region,a.topics,a.published,a.fetched,a.paywall,a.read,a.seen,a.bookmarked,a.hidden,a.liked,"
                + "a.notified,t.title,t.summary FROM articles a LEFT JOIN translations t ON t.id=a.id"
                + " WHERE a.hidden=0 AND (a.published>? OR a.bookmarked=1)"
                + " ORDER BY a.published DESC LIMIT 4000", new String[]{String.valueOf(since)});
        try {
            while (c.moveToNext()) {
                Article a = new Article();
                a.id = c.getString(0);
                a.title = c.getString(1);
                a.summary = c.getString(2);
                a.link = c.getString(3);
                a.image = c.getString(4);
                a.source = c.getString(5);
                a.feedUrl = c.getString(6);
                a.region = c.getString(7);
                a.topics = c.getString(8);
                a.published = c.getLong(9);
                a.fetched = c.getLong(10);
                a.paywall = c.getInt(11) != 0;
                a.read = c.getInt(12) != 0;
                a.seen = c.getInt(13) != 0;
                a.bookmarked = c.getInt(14) != 0;
                a.hidden = c.getInt(15) != 0;
                a.liked = c.getInt(16) != 0;
                a.notified = c.getInt(17) != 0;
                a.transTitle = c.getString(18);
                a.transSummary = c.getString(19);
                if (a.source == null) a.source = "";
                if (a.title == null) a.title = "";
                out.add(a);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void setFlag(String id, String col, boolean value) {
        if (!(col.equals("read") || col.equals("seen") || col.equals("bookmarked") || col.equals("hidden")
                || col.equals("liked") || col.equals("notified")))
            return;
        ContentValues v = new ContentValues();
        v.put(col, value ? 1 : 0);
        getWritableDatabase().update("articles", v, "id=?", new String[]{id});
    }

    public void setFlagAll(Collection<String> ids, String col) {
        if (ids.isEmpty()) return;
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (String id : ids) setFlag(id, col, true);
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    public void cleanup(long now) {
        String d8 = String.valueOf(now - 8L * 86400000L), d35 = String.valueOf(now - 35L * 86400000L);
        getWritableDatabase().delete("articles", "bookmarked=0 AND fetched<? AND (published<?"
                + " OR (published<? AND topics NOT LIKE ?))",
                new String[]{d8, d35, d8, "%" + Topics.SLOW + "%"});
        getWritableDatabase().execSQL("DELETE FROM translations WHERE id NOT IN (SELECT id FROM articles)");
    }

    // ---------- Quellen ----------

    public List<Feed> feeds() {
        List<Feed> out = new ArrayList<Feed>();
        Cursor c = getReadableDatabase().rawQuery("SELECT url,source,name,region,topic,enabled,custom,"
                + "status,lastOk FROM feeds ORDER BY custom DESC, region, name", null);
        try {
            while (c.moveToNext()) {
                Feed f = new Feed();
                f.url = c.getString(0);
                f.source = c.getString(1);
                f.name = c.getString(2);
                f.region = c.getString(3);
                f.topic = c.getString(4);
                f.enabled = c.getInt(5) != 0;
                f.custom = c.getInt(6) != 0;
                f.status = c.getString(7);
                f.lastOk = c.getLong(8);
                out.add(f);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void addFeed(Feed f, boolean replace) {
        ContentValues v = new ContentValues();
        v.put("url", f.url);
        v.put("source", f.source);
        v.put("name", f.name);
        v.put("region", f.region);
        v.put("topic", f.topic);
        v.put("enabled", f.enabled ? 1 : 0);
        v.put("custom", f.custom ? 1 : 0);
        getWritableDatabase().insertWithOnConflict("feeds", null, v,
                replace ? SQLiteDatabase.CONFLICT_REPLACE : SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void ensureDefaults() {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            List<Feed> defs = FeedCatalog.defaults();
            java.util.Set<String> urls = new java.util.HashSet<String>();
            for (Feed f : defs) {
                addFeed(f, false);
                urls.add(f.url);
            }
            // voreingestellte Quellen entfernen, die es im aktuellen Katalog nicht mehr gibt
            Cursor c = d.rawQuery("SELECT url FROM feeds WHERE custom=0", null);
            List<String> gone = new ArrayList<String>();
            try {
                while (c.moveToNext()) if (!urls.contains(c.getString(0))) gone.add(c.getString(0));
            } finally {
                c.close();
            }
            for (String u : gone) d.delete("feeds", "url=?", new String[]{u});
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    /** Nachrichten-Feed zu einem Lieblingsverein (custom=2) setzen oder entfernen. */
    public void setTeamFeed(String oldUrl, Feed f) {
        SQLiteDatabase d = getWritableDatabase();
        if (oldUrl != null) d.delete("feeds", "url=? AND custom=2", new String[]{oldUrl});
        if (f == null) return;
        ContentValues v = new ContentValues();
        v.put("url", f.url);
        v.put("source", f.source);
        v.put("name", f.name);
        v.put("region", f.region);
        v.put("topic", f.topic);
        v.put("enabled", 1);
        v.put("custom", 2);
        d.insertWithOnConflict("feeds", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public void setFeedEnabled(String url, boolean on) {
        ContentValues v = new ContentValues();
        v.put("enabled", on ? 1 : 0);
        getWritableDatabase().update("feeds", v, "url=?", new String[]{url});
    }

    public void setFeedStatus(String url, String status, boolean ok) {
        ContentValues v = new ContentValues();
        v.put("status", status);
        if (ok) v.put("lastOk", System.currentTimeMillis());
        getWritableDatabase().update("feeds", v, "url=?", new String[]{url});
    }

    public void deleteFeed(String url) {
        getWritableDatabase().delete("feeds", "url=?", new String[]{url});
    }

    // ---------- Gewichte ----------

    public Map<String, Double> weights() {
        Map<String, Double> m = new HashMap<String, Double>();
        Cursor c = getReadableDatabase().rawQuery("SELECT k,w FROM weights", null);
        try {
            while (c.moveToNext()) m.put(c.getString(0), c.getDouble(1));
        } finally {
            c.close();
        }
        return m;
    }

    public void putWeights(Map<String, Double> m) {
        SQLiteDatabase d = getWritableDatabase();
        d.beginTransaction();
        try {
            for (Map.Entry<String, Double> e : m.entrySet()) {
                ContentValues v = new ContentValues();
                v.put("k", e.getKey());
                v.put("w", e.getValue());
                d.insertWithOnConflict("weights", null, v, SQLiteDatabase.CONFLICT_REPLACE);
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
    }

    public void clearWeights() {
        getWritableDatabase().delete("weights", null, null);
    }
}
