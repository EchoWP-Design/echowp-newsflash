package de.echowp.newsflash;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Morgenbriefing: täglicher Wecker um 06:00 Uhr Systemzeit und Auswahl der Schlagzeilen der Nacht. */
public final class Briefing {
    private Briefing() {}

    public static final String ACTION = "de.echowp.newsflash.BRIEFING";
    public static final int HOUR = 6, MINUTE = 0, COUNT = 5;

    private static PendingIntent pending(Context c) {
        Intent i = new Intent(c, BriefingReceiver.class).setAction(ACTION);
        return PendingIntent.getBroadcast(c, 600, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static long nextTrigger(long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, HOUR);
        cal.set(Calendar.MINUTE, MINUTE);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= now + 5000) cal.add(Calendar.DAY_OF_YEAR, 1);
        return cal.getTimeInMillis();
    }

    /** Nächsten 06:00-Uhr-Termin einplanen (oder abschalten). */
    public static void schedule(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PendingIntent pi = pending(c);
            if (!c.getSharedPreferences("p", Context.MODE_PRIVATE).getBoolean("briefing", true)) {
                am.cancel(pi);
                return;
            }
            long t = nextTrigger(System.currentTimeMillis());
            boolean exact = true;
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    exact = (Boolean) AlarmManager.class.getMethod("canScheduleExactAlarms").invoke(am);
                } catch (Throwable ignored) {
                    exact = false;
                }
            }
            if (exact) {
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
                    return;
                } catch (Throwable ignored) {
                }
            }
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        } catch (Throwable ignored) {
        }
    }

    /** Beginn der "vorangegangenen Nacht": 22:00 Uhr des Vortags (vor 22 Uhr) bzw. heute 22:00 Uhr. */
    static long nightStart(long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        if (cal.get(Calendar.HOUR_OF_DAY) < 22) cal.add(Calendar.DAY_OF_YEAR, -1);
        cal.set(Calendar.HOUR_OF_DAY, 22);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    /**
     * Die wichtigsten Schlagzeilen seit Beginn der Nacht: Interesse des Nutzers, verstärkt wenn
     * mehrere Quellen dieselbe Meldung bringen. Sind es zu wenige, wird auf 14 Stunden erweitert.
     */
    public static List<Article> topHeadlines(List<Article> all, final Ranker.Weights w, long now) {
        List<Article> out = pick(all, w, nightStart(now), now);
        if (out.size() < COUNT) out = pick(all, w, now - 14L * 3600000L, now);
        return out.size() > COUNT ? new ArrayList<Article>(out.subList(0, COUNT)) : out;
    }

    private static List<Article> pick(List<Article> all, final Ranker.Weights w, long from, long to) {
        List<Article> l = new ArrayList<Article>();
        for (Article a : all) {
            if (a.hidden || a.paywall || a.published < from || a.published > to) continue;
            a.score = Ranker.interest(a, w);
            l.add(a);
        }
        Comparator<Article> byScore = new Comparator<Article>() {
            public int compare(Article a, Article b) {
                return Double.compare(b.score, a.score);
            }
        };
        Collections.sort(l, byScore);
        l = Ranker.dedupe(l);
        for (Article a : l) a.score *= 1.0 + 0.6 * Math.min(4, a.dupCount);
        Collections.sort(l, byScore);
        // höchstens zwei Meldungen mit demselben Hauptthema, damit das Briefing nicht einseitig wird
        List<Article> out = new ArrayList<Article>();
        java.util.Map<String, Integer> perTopic = new java.util.HashMap<String, Integer>();
        for (Article a : l) {
            String[] ts = a.topicList();
            String t = ts.length > 0 ? ts[0] : "";
            Integer n = perTopic.get(t);
            if (n != null && n >= 2) continue;
            perTopic.put(t, n == null ? 1 : n + 1);
            out.add(a);
            if (out.size() >= COUNT) break;
        }
        return out;
    }
}
