package de.echowp.newsflash;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashMap;
import java.util.Map;

/**
 * Interessen-Modell. Lernt nur lokal auf dem Gerät aus dem Leseverhalten:
 * Gewichte je Thema und je Quelle, begrenzt auf MIN..MAX, mit zeitlichem Abklingen.
 */
public class Interest implements Ranker.Weights {
    public static final double MIN = 0.1, MAX = 8.0;
    public static final double OPEN = 0.25, READ_SHORT = 0.25, READ_LONG = 0.5, BOOKMARK = 0.5, SHARE = 0.5,
            LIKE = 0.8, MORE = 1.0, LESS = -1.0, SKIP = -0.03;
    /** Nach so vielen Tagen ist die Hälfte einer gelernten Abweichung wieder abgeklungen. */
    public static final double HALF_LIFE_DAYS = 30;

    private static Interest inst;

    public static synchronized Interest get(Context c) {
        if (inst == null) inst = new Interest(c.getApplicationContext());
        return inst;
    }

    private final Db db;
    private final SharedPreferences prefs;
    private final Map<String, Double> w = new HashMap<String, Double>();
    private final Map<String, Double> dirty = new HashMap<String, Double>();

    private Interest(Context c) {
        db = Db.get(c);
        prefs = c.getSharedPreferences("p", Context.MODE_PRIVATE);
        try {
            w.putAll(db.weights());
        } catch (Exception ignored) {
        }
        decay();
    }

    public synchronized double topic(String id) {
        Double d = w.get("t:" + id);
        return d == null ? Topics.baseWeight(id) : d;
    }

    public synchronized double source(String name) {
        Double d = w.get("s:" + name);
        return d == null ? 1.0 : d;
    }

    private void put(String key, double v) {
        v = Math.max(MIN, Math.min(MAX, v));
        w.put(key, v);
        dirty.put(key, v);
    }

    /** Signal verbuchen: Themen des Artikels um dTopic, seine Quelle um dSource verschieben. */
    public synchronized void bump(Article a, double dTopic, double dSource) {
        String[] ts = a.topicList();
        for (int i = 0; i < ts.length; i++) {
            // das Hauptthema zählt voll, Nebenthemen halb
            double d = i == 0 ? dTopic : dTopic * 0.5;
            put("t:" + ts[i], topic(ts[i]) + d);
        }
        if (dSource != 0 && a.source != null && !a.isDigest()) {
            put("s:" + a.source, source(a.source) + dSource);
        }
        save();
    }

    public synchronized void setTopic(String id, double v) {
        put("t:" + id, v);
    }

    public synchronized void save() {
        if (dirty.isEmpty()) return;
        try {
            db.putWeights(new HashMap<String, Double>(dirty));
            dirty.clear();
        } catch (Exception ignored) {
        }
    }

    public synchronized void reset() {
        w.clear();
        dirty.clear();
        try {
            db.clearWeights();
        } catch (Exception ignored) {
        }
    }

    /** Gelernte Abweichungen klingen langsam Richtung Startwert ab (höchstens einmal täglich). */
    public synchronized void decay() {
        long now = System.currentTimeMillis();
        long last = prefs.getLong("lastDecay", 0);
        if (last == 0) {
            prefs.edit().putLong("lastDecay", now).apply();
            return;
        }
        double days = (now - last) / 86400000.0;
        if (days < 1) return;
        double f = Math.pow(0.5, days / HALF_LIFE_DAYS);
        for (String k : new HashMap<String, Double>(w).keySet()) {
            double base = k.startsWith("t:") ? Topics.baseWeight(k.substring(2)) : 1.0;
            put(k, base + (w.get(k) - base) * f);
        }
        prefs.edit().putLong("lastDecay", now).apply();
        save();
    }
}
