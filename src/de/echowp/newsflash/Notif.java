package de.echowp.newsflash;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Benachrichtigungen über neue, zu den Interessen passende Meldungen (lokal erzeugt, ohne Server). */
public final class Notif {
    private Notif() {}

    static final String CHANNEL = "news";
    static final int JOB_ID = 4711;
    public static final String PERMISSION = "android.permission.POST_NOTIFICATIONS";
    public static final String EXTRA_OPEN = "open_id";

    /** Hintergrundprüfung etwa stündlich einplanen bzw. abschalten. */
    public static void schedule(Context c, boolean on) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            if (!on) {
                js.cancel(JOB_ID);
                return;
            }
            for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == JOB_ID) return;
            JobInfo job = new JobInfo.Builder(JOB_ID, new ComponentName(c, NewsJobService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(60L * 60000L)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Throwable ignored) {
        }
    }

    private static void ensureChannel(Context c, NotificationManager nm) throws Exception {
        // NotificationChannel gibt es erst ab Android 8; Aufruf per Reflection, da gegen API 23 gebaut wird
        Class<?> cc = Class.forName("android.app.NotificationChannel");
        Object ch = cc.getConstructor(String.class, CharSequence.class, int.class)
                .newInstance(CHANNEL, "Neue Meldungen", 3 /* IMPORTANCE_DEFAULT */);
        cc.getMethod("setDescription", String.class)
                .invoke(ch, "Wichtige neue Meldungen zu deinen Interessen und deiner Region");
        NotificationManager.class.getMethod("createNotificationChannel", cc).invoke(nm, ch);
    }

    /** Benachrichtigung für das Morgenbriefing; Antippen startet die Sprachausgabe. */
    public static void showBriefing(Context c) {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && c.checkSelfPermission(PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                return;
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            Class<?> cc = Class.forName("android.app.NotificationChannel");
            Object ch = cc.getConstructor(String.class, CharSequence.class, int.class)
                    .newInstance("briefing", "Morgenbriefing", 4 /* IMPORTANCE_HIGH */);
            cc.getMethod("setDescription", String.class)
                    .invoke(ch, "Tägliches Briefing um 6 Uhr mit Wetter und Schlagzeilen der Nacht");
            NotificationManager.class.getMethod("createNotificationChannel", cc).invoke(nm, ch);
            Intent it = new Intent(c, BriefingActivity.class);
            it.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(c, 601, it,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder b = Notification.Builder.class
                    .getConstructor(Context.class, String.class).newInstance(c, "briefing");
            b.setSmallIcon(R.drawable.ic_notify)
                    .setContentTitle("Guten Morgen – dein Briefing ist bereit")
                    .setContentText("Antippen: Wetter und die 5 wichtigsten Schlagzeilen der Nacht vorlesen")
                    .setColor(c.getColor(R.color.accent))
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            nm.notify(601, b.build());
        } catch (Throwable ignored) {
        }
    }

    /** Wählt aus den neu geladenen Artikeln die wichtigsten aus und meldet höchstens drei. */
    public static void notifyFresh(Context c, List<Article> fresh) {
        try {
            if (fresh == null || fresh.isEmpty()) return;
            if (!c.getSharedPreferences("p", Context.MODE_PRIVATE).getBoolean("notify", true)) return;
            if (Build.VERSION.SDK_INT >= 33
                    && c.checkSelfPermission(PERMISSION) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                return;
            int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            if (hour < 6 || hour >= 22) return; // Nachtruhe
            final Interest in = Interest.get(c);
            final long now = System.currentTimeMillis();
            List<Article> cand = new ArrayList<Article>();
            for (Article a : fresh) {
                if (a.paywall || now - a.published > 6L * 3600000L) continue;
                if (a.inRegion("LOC") || Ranker.maxTopicWeight(a, in) >= 2.5) {
                    a.score = Ranker.score(a, in, now);
                    cand.add(a);
                }
            }
            if (cand.isEmpty()) return;
            Collections.sort(cand, new Comparator<Article>() {
                public int compare(Article a, Article b) {
                    return Double.compare(b.score, a.score);
                }
            });
            List<Article> top = Ranker.dedupe(cand);
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            ensureChannel(c, nm);
            Db db = Db.get(c);
            for (int i = 0; i < top.size() && i < 3; i++) {
                Article a = top.get(i);
                Intent it = new Intent(c, MainActivity.class);
                it.putExtra(EXTRA_OPEN, a.id);
                it.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                int reqId = a.id.hashCode();
                PendingIntent pi = PendingIntent.getActivity(c, reqId, it,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                Notification.Builder b = Notification.Builder.class
                        .getConstructor(Context.class, String.class).newInstance(c, CHANNEL);
                String[] ts = a.topicList();
                String head = (ts.length > 0 ? Topics.label(ts[0]) : "Nachrichten") + " · " + a.source;
                b.setSmallIcon(R.drawable.ic_notify)
                        .setContentTitle(head)
                        .setContentText(a.title)
                        .setStyle(new Notification.BigTextStyle().bigText(a.title))
                        .setColor(c.getColor(R.color.accent))
                        .setAutoCancel(true)
                        .setWhen(a.published)
                        .setShowWhen(true)
                        .setContentIntent(pi);
                nm.notify(reqId, b.build());
                db.setFlag(a.id, "notified", true);
            }
        } catch (Throwable ignored) {
        }
    }
}
