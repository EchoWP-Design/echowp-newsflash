package de.echowp.newsflash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Reiter "Meine Vereine": Tabelle, letztes/nächstes Spiel in allen Wettbewerben, Live-Ergebnisse, News. */
public class ClubsView extends ScrollView {
    public interface Host {
        List<Article> articles();

        void openArticle(Article a);

        void setStatus(String s);

        void refreshNews();
    }

    private static final long FULL_MS = 5L * 60000L, LIVE_POLL_MS = 30000L, IDLE_POLL_MS = 5L * 60000L;

    private final Activity act;
    private final Host host;
    private final SharedPreferences prefs;
    private final LinearLayout box;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Map<String, Data> data = new HashMap<String, Data>();
    private boolean active, busy;
    private long lastUpdate;

    static class Data {
        String teamId, teamName;
        Sports.Standing standing;
        List<Sports.Game> games = new ArrayList<Sports.Game>();
        List<Sports.Game> matchday = new ArrayList<Sports.Game>();
        long full;
        String error;
    }

    private final Runnable poll = new Runnable() {
        public void run() {
            if (active) update(false);
        }
    };

    public ClubsView(Activity a, Host h) {
        super(a);
        act = a;
        host = h;
        prefs = a.getSharedPreferences("p", Activity.MODE_PRIVATE);
        box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(4), dp(12), dp(24));
        addView(box);
    }

    public void setActive(boolean on) {
        active = on;
        ui.removeCallbacks(poll);
        if (on) {
            render();
            update(false);
        }
    }

    public void shutdown() {
        active = false;
        ui.removeCallbacks(poll);
        bg.shutdownNow();
    }

    static String favKey(Sports.League l) {
        return "fav_" + l.key;
    }

    private boolean anyFavorite() {
        for (Sports.League l : Sports.LEAGUES) if (prefs.getString(favKey(l), null) != null) return true;
        return false;
    }

    // ---------------- Daten ----------------

    /** Daten laden: komplett alle 5 Minuten, sonst nur Live-Daten (aktueller Spieltag, heutige Spiele). */
    private void update(final boolean force) {
        if (busy) return;
        busy = true;
        bg.execute(new Runnable() {
            public void run() {
                long now = System.currentTimeMillis();
                for (Sports.League l : Sports.LEAGUES) {
                    String id = prefs.getString(favKey(l), null);
                    if (id == null) {
                        synchronized (data) {
                            data.remove(l.key);
                        }
                        continue;
                    }
                    Data d;
                    synchronized (data) {
                        d = data.get(l.key);
                        if (d == null || !id.equals(d.teamId)) {
                            d = new Data();
                            d.teamId = id;
                            data.put(l.key, d);
                        }
                    }
                    d.teamName = prefs.getString("favname_" + l.key, "");
                    boolean full = force || now - d.full > FULL_MS;
                    try {
                        if (full) {
                            try {
                                d.standing = Sports.standing(l, id);
                            } catch (Throwable t) {
                                d.standing = null;
                            }
                            List<Sports.Game> g = Sports.teamGames(l, id, now);
                            if (!g.isEmpty() || d.games.isEmpty()) d.games = g;
                            d.full = now;
                        } else {
                            refreshToday(l, d, now);
                        }
                        d.matchday = Sports.matchday(l);
                        d.error = null;
                    } catch (Throwable t) {
                        d.error = t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
                    }
                }
                lastUpdate = System.currentTimeMillis();
                ui.post(new Runnable() {
                    public void run() {
                        busy = false;
                        if (!active) return;
                        render();
                        ui.removeCallbacks(poll);
                        ui.postDelayed(poll, liveSoon() ? LIVE_POLL_MS : IDLE_POLL_MS);
                    }
                });
            }
        });
    }

    /** Spiele des Vereins, die heute laufen oder anstehen, aus dem jeweiligen Wettbewerb neu laden. */
    private void refreshToday(Sports.League l, Data d, long now) {
        List<String> comps = new ArrayList<String>();
        for (Sports.Game g : d.games) {
            if (Math.abs(g.date - now) < 14L * 3600000L && !comps.contains(g.comp)) comps.add(g.comp);
        }
        for (String comp : comps) {
            try {
                for (Sports.Game n : Sports.scoreboard(l, comp, now - 86400000L, now + 86400000L)) {
                    if (!n.involves(d.teamId)) continue;
                    for (int i = 0; i < d.games.size(); i++) {
                        if (d.games.get(i).id.equals(n.id)) {
                            n.label = d.games.get(i).label;
                            d.games.set(i, n);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }

    /** Läuft gerade ein Spiel oder beginnt eines in den nächsten 20 Minuten? */
    private boolean liveSoon() {
        long now = System.currentTimeMillis();
        synchronized (data) {
            for (Data d : data.values()) {
                for (List<Sports.Game> l : java.util.Arrays.asList(d.games, d.matchday)) {
                    for (Sports.Game g : l) {
                        if (g.live()) return true;
                        if ("pre".equals(g.state) && g.date - now < 20L * 60000L && now - g.date < 4L * 3600000L)
                            return true;
                    }
                }
            }
        }
        return false;
    }

    // ---------------- Anzeige ----------------

    public void render() {
        box.removeAllViews();
        Button choose = new Button(act);
        choose.setText(anyFavorite() ? "Vereine ändern" : "Vereine auswählen");
        choose.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                chooseDialog();
            }
        });
        box.addView(choose);
        if (!anyFavorite()) {
            box.addView(text("Wähle pro Liga einen Lieblingsverein (Bundesliga, 2. Bundesliga, NFL, NHL, MLB). "
                    + "Hier erscheinen dann Tabellenplatz, letztes und nächstes Spiel in allen Wettbewerben, "
                    + "Live-Ergebnisse vom aktuellen Spieltag und aktuelle Meldungen zum Verein.", 14, R.color.text2, false));
            host.setStatus("Noch keine Vereine gespeichert");
            return;
        }
        long now = System.currentTimeMillis();
        boolean anyLive = false;
        for (Sports.League l : Sports.LEAGUES) {
            Data d;
            synchronized (data) {
                d = data.get(l.key);
            }
            String id = prefs.getString(favKey(l), null);
            if (id == null) continue;
            String name = prefs.getString("favname_" + l.key, "");
            LinearLayout card = card();
            card.addView(text(l.label.toUpperCase(Locale.GERMANY), 11, R.color.accent, true));
            TextView title = text(name, 20, R.color.text, true);
            title.setTypeface(Typeface.SERIF, Typeface.BOLD);
            card.addView(title);
            if (d == null || d.full == 0) {
                card.addView(text(d != null && d.error != null ? "Daten nicht abrufbar: " + d.error : "Lade Daten …",
                        13, R.color.text2, false));
                box.addView(card);
                continue;
            }
            card.addView(text(Sports.standingText(l, d.standing), 14, R.color.text, false));

            Sports.Game live = null, last = null, next = null;
            List<Sports.Game> upcoming = new ArrayList<Sports.Game>();
            for (Sports.Game g : d.games) {
                if (g.live()) live = g;
                else if (g.done() && !"verschoben".equals(g.detail) && !"abgesagt".equals(g.detail)) last = g;
                else if ("pre".equals(g.state) && g.date > now - 3L * 3600000L) upcoming.add(g);
            }
            if (!upcoming.isEmpty()) next = upcoming.get(0);
            if (live != null) {
                anyLive = true;
                card.addView(gameRow("LIVE · " + live.label + " · " + live.detail, Sports.line(live), true));
            }
            if (last != null) {
                card.addView(gameRow("Letztes Spiel · " + last.label + " · " + Sports.when(last.date, now) + " · "
                        + last.detail + result(last, id), Sports.line(last), false));
            } else {
                card.addView(text("Letztes Spiel: keine Daten", 13, R.color.text2, false));
            }
            if (next != null) {
                card.addView(gameRow("Nächstes Spiel · " + next.label + " · " + Sports.when(next.date, now),
                        Sports.line(next), false));
            }
            if (upcoming.size() > 1) {
                StringBuilder sb = new StringBuilder("Weitere Termine:");
                for (int i = 1; i < upcoming.size() && i < 4; i++) {
                    Sports.Game g = upcoming.get(i);
                    sb.append("\n").append(Sports.when(g.date, now)).append(" · ").append(g.label).append(" · ")
                            .append(id.equals(g.homeId) ? "vs. " + g.awayName : "bei " + g.homeName);
                }
                card.addView(text(sb.toString(), 13, R.color.text2, false));
            }
            if (d.error != null) card.addView(text("Teilweise veraltet: " + d.error, 11, R.color.accent, false));

            // Meldungen zum Verein
            List<Article> news = newsFor(l, name);
            if (!news.isEmpty()) {
                card.addView(text("Aktuelle Meldungen", 12, R.color.accent, true));
                card.addView(text(l.soccer ? "Quelle: kicker" : "Quelle: Google News", 11, R.color.text2, false));
                for (final Article a : news) {
                    if (Translator.isForeign(a) && a.transTitle == null && !Translator.failed(a)
                            && prefs.getBoolean("autoTranslate", true)) {
                        Translator.translateAsync(act, a, new Runnable() {
                            public void run() {
                                if (active) render();
                            }
                        });
                    }
                    String tt = Translator.title(a) + (a.transTitle != null && !a.showOriginal ? " (übersetzt)" : "");
                    TextView tv = text("• " + tt + "  (" + a.source + ", " + MainActivity.ago(a.published) + ")",
                            14, R.color.text, false);
                    tv.setOnClickListener(new View.OnClickListener() {
                        public void onClick(View v) {
                            host.openArticle(a);
                        }
                    });
                    card.addView(tv);
                }
            }
            box.addView(card);

            // Live-Ergebnisdienst: aktueller Spieltag der Liga
            if (!d.matchday.isEmpty()) {
                LinearLayout md = card();
                md.addView(text((l.soccer ? "Spieltag " : "Aktuelle Spiele ") + l.label, 13, R.color.accent, true));
                List<Sports.Game> sorted = new ArrayList<Sports.Game>(d.matchday);
                Collections.sort(sorted, new Comparator<Sports.Game>() {
                    public int compare(Sports.Game a, Sports.Game b) {
                        return a.date == b.date ? 0 : (a.date < b.date ? -1 : 1);
                    }
                });
                for (Sports.Game g : sorted) {
                    if (g.live()) anyLive = true;
                    String st = g.live() ? "LIVE " + g.detail : g.done() ? g.detail : Sports.when(g.date, now);
                    TextView row = text(Sports.line(g) + "   " + st, 13,
                            g.live() ? R.color.accent : R.color.text, g.involves(id));
                    md.addView(row);
                }
                box.addView(md);
            }
        }
        String t = lastUpdate == 0 ? "lädt …"
                : "aktualisiert " + new SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(new Date(lastUpdate));
        host.setStatus((anyLive ? "LIVE · Ergebnisse alle 30 s · " : "Sportdaten · ") + t);
    }

    private static String result(Sports.Game g, String id) {
        try {
            int h = Integer.parseInt(g.homeScore.trim()), a = Integer.parseInt(g.awayScore.trim());
            int mine = id.equals(g.homeId) ? h : a, other = id.equals(g.homeId) ? a : h;
            return mine > other ? " · Sieg" : mine < other ? " · Niederlage" : " · Unentschieden";
        } catch (Exception e) {
            return "";
        }
    }

    private List<Article> newsFor(Sports.League l, String name) {
        List<Article> out = new ArrayList<Article>();
        String feed = prefs.getString("teamfeed_" + l.key, null);
        String key = searchName(name).toLowerCase(Locale.GERMANY);
        List<Article> all = host.articles();
        if (all == null) return out;
        List<Article> other = new ArrayList<Article>();
        for (Article a : all) {
            if (a.hidden) continue;
            boolean own = feed != null && feed.equals(a.feedUrl);
            boolean named = key.length() >= 4 && a.title.toLowerCase(Locale.GERMANY).contains(key);
            // Fußball: kicker ist die Grundlage; andere Quellen nur, wenn kicker nichts liefert
            boolean kicker = a.source != null && a.source.toLowerCase(Locale.ROOT).startsWith("kicker");
            if (l.soccer) {
                if (own || (kicker && named)) out.add(a);
                else if (named) other.add(a);
            } else if (own || named) {
                out.add(a);
            }
        }
        if (out.isEmpty()) out = other;
        Collections.sort(out, new Comparator<Article>() {
            public int compare(Article a, Article b) {
                return a.published == b.published ? 0 : (a.published > b.published ? -1 : 1);
            }
        });
        return Ranker.dedupe(out).size() > 5 ? new ArrayList<Article>(Ranker.dedupe(out).subList(0, 5)) : Ranker.dedupe(out);
    }

    /** Kernname für Suche und Abgleich: "FC Bayern München" -> "Bayern München", "Kansas City Chiefs" bleibt. */
    static String searchName(String n) {
        String s = n, prev;
        do {
            prev = s;
            s = s.replaceAll("^(1\\. |FC |SC |SV |VfB |VfL |TSG |SpVgg |SG |TSV |FSV )", "")
                    .replaceAll(" (FC|SC|1846|1899|04|05|09|96|98)$", "").trim();
        } while (!s.equals(prev));
        return s.length() < 4 ? n : s;
    }

    // ---------------- Auswahl ----------------

    private void chooseDialog() {
        final LinearLayout l = new LinearLayout(act);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(8), dp(20), 0);
        final ProgressBar pb = new ProgressBar(act);
        l.addView(pb);
        final AlertDialog dlg = new AlertDialog.Builder(act)
                .setTitle("Lieblingsvereine")
                .setView(l)
                .setNegativeButton("Abbrechen", null)
                .setPositiveButton("Speichern", null)
                .create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        bg.execute(new Runnable() {
            public void run() {
                final Map<String, List<Sports.Team>> lists = new HashMap<String, List<Sports.Team>>();
                final StringBuilder errors = new StringBuilder();
                for (Sports.League lg : Sports.LEAGUES) {
                    List<Sports.Team> t = cachedTeams(lg);
                    if (t == null) {
                        try {
                            t = Sports.teams(lg);
                            cacheTeams(lg, t);
                        } catch (Throwable e) {
                            errors.append(lg.label).append(" ");
                            t = new ArrayList<Sports.Team>();
                        }
                    }
                    lists.put(lg.key, t);
                }
                ui.post(new Runnable() {
                    public void run() {
                        if (!dlg.isShowing()) return;
                        fillDialog(dlg, l, pb, lists, errors.toString().trim());
                    }
                });
            }
        });
    }

    private void fillDialog(final AlertDialog dlg, LinearLayout l, ProgressBar pb,
                            final Map<String, List<Sports.Team>> lists, String errors) {
        l.removeView(pb);
        l.addView(text("Pro Liga ein Verein. Alle Wettbewerbe mit Vereinsbeteiligung werden berücksichtigt.",
                12, R.color.text2, false));
        if (!errors.isEmpty())
            l.addView(text("Nicht ladbar: " + errors + " – Internetverbindung prüfen.", 12, R.color.accent, false));
        final Map<String, Spinner> spinners = new HashMap<String, Spinner>();
        for (Sports.League lg : Sports.LEAGUES) {
            l.addView(text(lg.label, 13, R.color.text, true));
            List<Sports.Team> ts = lists.get(lg.key);
            List<String> names = new ArrayList<String>();
            names.add("— kein Verein —");
            int sel = 0;
            String cur = prefs.getString(favKey(lg), null);
            for (int i = 0; i < ts.size(); i++) {
                names.add(ts.get(i).name);
                if (ts.get(i).id.equals(cur)) sel = i + 1;
            }
            Spinner sp = new Spinner(act);
            ArrayAdapter<String> ad = new ArrayAdapter<String>(act, android.R.layout.simple_spinner_item, names);
            ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
            sp.setAdapter(ad);
            sp.setSelection(sel);
            sp.setEnabled(!ts.isEmpty());
            l.addView(sp);
            spinners.put(lg.key, sp);
        }
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                save(lists, spinners);
                dlg.dismiss();
            }
        });
    }

    private void save(Map<String, List<Sports.Team>> lists, Map<String, Spinner> spinners) {
        SharedPreferences.Editor e = prefs.edit();
        Db db = Db.get(act);
        boolean any = false;
        for (Sports.League lg : Sports.LEAGUES) {
            Spinner sp = spinners.get(lg.key);
            List<Sports.Team> ts = lists.get(lg.key);
            if (sp == null || ts == null || ts.isEmpty()) {
                if (prefs.getString(favKey(lg), null) != null) any = true;
                continue; // Liste nicht geladen: bisherige Auswahl behalten
            }
            int pos = sp.getSelectedItemPosition();
            String oldFeed = prefs.getString("teamfeed_" + lg.key, null);
            if (pos <= 0) {
                e.remove(favKey(lg)).remove("favname_" + lg.key).remove("teamfeed_" + lg.key);
                try {
                    db.setTeamFeed(oldFeed, null);
                } catch (Throwable ignored) {
                }
                continue;
            }
            any = true;
            Sports.Team t = ts.get(pos - 1);
            String q = "\"" + searchName(t.name) + "\" when:7d";
            // Fußball: vorläufig kicker-Meldungen über Google News, bis der kicker-Vereinsfeed gefunden ist
            Feed f = lg.soccer
                    ? new Feed("kicker", t.name, FeedCatalog.gnews("site:kicker.de " + q), "DE", "sport")
                    : new Feed(FeedCatalog.GNEWS, t.name, FeedCatalog.gnewsEn(q), "INT", "sport");
            if (lg.soccer) resolveKicker(lg, t.name, f.url);
            e.putString(favKey(lg), t.id).putString("favname_" + lg.key, t.name).putString("teamfeed_" + lg.key, f.url);
            try {
                db.setTeamFeed(oldFeed, f);
            } catch (Throwable ignored) {
            }
        }
        e.apply();
        if (any) {
            // gespeicherte Vereine sind ein Interessen-Signal für Sport
            Interest in = Interest.get(act);
            if (in.topic("sport") < 2.0) in.setTopic("sport", 2.0);
            in.save();
        }
        synchronized (data) {
            data.clear();
        }
        render();
        update(true);
        host.refreshNews();
    }

    /** Im Hintergrund den kicker-Vereinsfeed suchen und statt der Google-News-Suche eintragen. */
    private void resolveKicker(final Sports.League lg, final String name, final String fallbackUrl) {
        new Thread(new Runnable() {
            public void run() {
                String url = Kicker.resolve(name);
                if (url == null) return;
                if (!name.equals(prefs.getString("favname_" + lg.key, null))) return;
                try {
                    Db.get(act).setTeamFeed(prefs.getString("teamfeed_" + lg.key, fallbackUrl),
                            new Feed("kicker", name, url, "DE", "sport"));
                } catch (Throwable ignored) {
                    return;
                }
                prefs.edit().putString("teamfeed_" + lg.key, url).apply();
                ui.post(new Runnable() {
                    public void run() {
                        host.refreshNews();
                    }
                });
            }
        }, "kicker-resolve").start();
    }

    private List<Sports.Team> cachedTeams(Sports.League l) {
        String s = prefs.getString("teams_" + l.key, null);
        long t = prefs.getLong("teams_t_" + l.key, 0);
        if (s == null || System.currentTimeMillis() - t > 7L * 86400000L) return null;
        try {
            JSONArray a = new JSONArray(s);
            List<Sports.Team> out = new ArrayList<Sports.Team>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Sports.Team tm = new Sports.Team();
                tm.id = o.getString("id");
                tm.name = o.getString("n");
                tm.shortName = o.optString("s", tm.name);
                out.add(tm);
            }
            return out.isEmpty() ? null : out;
        } catch (Throwable e) {
            return null;
        }
    }

    private void cacheTeams(Sports.League l, List<Sports.Team> ts) {
        try {
            JSONArray a = new JSONArray();
            for (Sports.Team t : ts) a.put(new JSONObject().put("id", t.id).put("n", t.name).put("s", t.shortName));
            prefs.edit().putString("teams_" + l.key, a.toString())
                    .putLong("teams_t_" + l.key, System.currentTimeMillis()).apply();
        } catch (Throwable ignored) {
        }
    }

    // ---------------- Bausteine ----------------

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(act);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundResource(R.drawable.card);
        c.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(lp);
        return c;
    }

    private View gameRow(String head, String body, boolean live) {
        LinearLayout r = new LinearLayout(act);
        r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, dp(8), 0, 0);
        r.addView(text(head, 12, live ? R.color.accent : R.color.text2, live));
        r.addView(text(body, live ? 17 : 15, R.color.text, true));
        return r;
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(act.getColor(color));
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
