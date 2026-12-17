package de.echowp.newsflash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String[] TABS = {"Für mich", "Region", "BW", "Deutschland", "International", "Gemerkt",
            "Meine Vereine"};
    private static final String[] TAB_REGION = {null, "LOC", "BW", "DE", "INT", null, null};
    private static final int TAB_FORYOU = 0, TAB_SAVED = 5, TAB_CLUBS = 6;
    private static final long SHOW_AGE = 4L * 86400000L;
    private static final long SHOW_AGE_SLOW = 30L * 86400000L;
    private static final long AUTO_REFRESH_MS = 2L * 60000L;

    private Db db;
    private Interest interest;
    private ImageLoader images;
    private SharedPreferences prefs;
    private final ExecutorService bg = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());

    private List<Article> all = new ArrayList<Article>();
    private List<Article> shown = new ArrayList<Article>();
    private List<Article> pendingList;
    private int tab = 0;
    private String chip = null;
    private String query = "";
    private int generation = 0;
    private boolean refreshing;
    private int maxFirst = 0;
    private Article pendingRead;
    private long pendingReadStart;
    private String openId;
    private boolean destroyed, loadedOnce, rebuildOnStart;

    private ListView list;
    private Adapter adapter;
    private LinearLayout tabsView, chipsView;
    private TextView status, empty;
    private ProgressBar progress;
    private EditText search;
    private float downY = -1;
    private ClubsView clubs;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.activity_main);
        db = Db.get(this);
        interest = Interest.get(this);
        images = new ImageLoader(this);
        prefs = getSharedPreferences("p", MODE_PRIVATE);
        if (b != null) {
            tab = b.getInt("tab", 0);
            chip = b.getString("chip");
        }
        else Updater.pruefen(this, false);

        list = (ListView) findViewById(R.id.list);
        tabsView = (LinearLayout) findViewById(R.id.tabs);
        chipsView = (LinearLayout) findViewById(R.id.chips);
        status = (TextView) findViewById(R.id.status);
        empty = (TextView) findViewById(R.id.empty);
        progress = (ProgressBar) findViewById(R.id.progress);
        search = (EditText) findViewById(R.id.search);
        ((TextView) findViewById(R.id.dateline)).setText(
                new SimpleDateFormat("EEEE, d. MMMM yyyy", Locale.GERMANY).format(new Date()));

        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnScrollListener(new AbsListView.OnScrollListener() {
            public void onScrollStateChanged(AbsListView v, int s) {
            }

            public void onScroll(AbsListView v, int first, int visible, int total) {
                if (first > maxFirst) maxFirst = first;
            }
        });
        // Ziehen nach unten am Listenanfang aktualisiert
        list.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downY = atTop() ? e.getY() : -1;
                        break;
                    case MotionEvent.ACTION_UP:
                        if (downY >= 0 && atTop() && e.getY() - downY > dp(130)) refresh(true);
                        downY = -1;
                        break;
                    case MotionEvent.ACTION_CANCEL:
                        downY = -1;
                        break;
                }
                return false;
            }
        });

        findViewById(R.id.btnRefresh).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                refresh(true);
            }
        });
        findViewById(R.id.btnSettings).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                rebuildOnStart = true;
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });
        findViewById(R.id.btnSearch).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggleSearch();
            }
        });
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.ROOT);
                recompute(true);
            }
        });
        status.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (pendingList != null) applyList(pendingList, true);
            }
        });

        clubs = new ClubsView(this, new ClubsView.Host() {
            public List<Article> articles() {
                return all;
            }

            public void openArticle(Article a) {
                open(a);
            }

            public void setStatus(String s) {
                if (tab == TAB_CLUBS) {
                    status.setTextColor(getColor(R.color.text2));
                    status.setText(s);
                }
            }

            public void refreshNews() {
                refresh(false);
            }
        });
        clubs.setVisibility(View.GONE);
        ((ViewGroup) list.getParent()).addView(clubs, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildTabs();
        showClubs(tab == TAB_CLUBS);
        handleIntent(getIntent());

        boolean notify = prefs.getBoolean("notify", true);
        Notif.schedule(this, notify);
        Briefing.schedule(this);
        if (notify && Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("askedNotify", false)) {
            prefs.edit().putBoolean("askedNotify", true).apply();
            try {
                if (checkSelfPermission(Notif.PERMISSION)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{Notif.PERMISSION}, 1);
            } catch (Throwable ignored) {
            }
        }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i);
        if (openId != null) reload(false);
    }

    private void handleIntent(Intent i) {
        if (i != null && i.hasExtra(Notif.EXTRA_OPEN)) {
            openId = i.getStringExtra(Notif.EXTRA_OPEN);
            i.removeExtra(Notif.EXTRA_OPEN);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putInt("tab", tab);
        b.putString("chip", chip);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (tab == TAB_CLUBS) clubs.setActive(true);
        buildChips();
        // Inhalt bei jedem Aufruf der App aktualisieren
        boolean due = System.currentTimeMillis() - prefs.getLong("lastRefresh", 0) > AUTO_REFRESH_MS;
        if (!loadedOnce || rebuildOnStart) {
            loadedOnce = true;
            rebuildOnStart = false;
            reload(due);
        } else if (due) {
            refresh(false);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pendingRead != null) {
            long sec = (SystemClock.elapsedRealtime() - pendingReadStart) / 1000;
            if (sec >= 60) interest.bump(pendingRead, Interest.READ_LONG, 0.15);
            else if (sec >= 20) interest.bump(pendingRead, Interest.READ_SHORT, 0.1);
            pendingRead = null;
            adapter.notifyDataSetChanged();
        }
    }

    private void showClubs(boolean on) {
        clubs.setVisibility(on ? View.VISIBLE : View.GONE);
        list.setVisibility(on ? View.GONE : View.VISIBLE);
        ((View) chipsView.getParent()).setVisibility(on ? View.GONE : View.VISIBLE);
        if (on) empty.setVisibility(View.GONE);
        clubs.setActive(on);
    }

    @Override
    protected void onStop() {
        super.onStop();
        clubs.setActive(false);
        applySkips();
        interest.save();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        destroyed = true;
        clubs.shutdown();
        bg.shutdown();
    }

    @Override
    public void onBackPressed() {
        if (search.getVisibility() == View.VISIBLE) {
            toggleSearch();
            return;
        }
        super.onBackPressed();
    }

    private void run(Runnable r) {
        if (destroyed) return;
        try {
            bg.execute(r);
        } catch (Throwable ignored) {
        }
    }

    // ---------- Daten ----------

    /** Artikel aus der Datenbank laden, danach optional Feeds aktualisieren. */
    private void reload(final boolean thenRefresh) {
        run(new Runnable() {
            public void run() {
                List<Article> l;
                try {
                    l = db.load(System.currentTimeMillis() - SHOW_AGE_SLOW);
                } catch (Throwable t) {
                    l = new ArrayList<Article>();
                }
                final List<Article> loaded = l;
                ui.post(new Runnable() {
                    public void run() {
                        if (destroyed) return;
                        all = loaded;
                        recompute(true);
                        if (openId != null) {
                            for (Article a : all) {
                                if (a.id.equals(openId)) {
                                    open(a);
                                    break;
                                }
                            }
                            openId = null;
                        }
                        if (thenRefresh || loaded.isEmpty()) refresh(false);
                    }
                });
            }
        });
    }

    private void refresh(boolean byUser) {
        if (refreshing) return;
        refreshing = true;
        progress.setVisibility(View.VISIBLE);
        if (byUser) status.setText("Aktualisiere …");
        if (shown.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            empty.setText("Meldungen werden geladen …");
            // beim ersten Start schon während des Ladens Zwischenstände zeigen
            ui.postDelayed(new Runnable() {
                public void run() {
                    if (destroyed || !refreshing || !shown.isEmpty()) return;
                    reload(false);
                    ui.postDelayed(this, 2500);
                }
            }, 2500);
        }
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                Fetcher.Result res = null;
                List<Article> l = null;
                try {
                    res = Fetcher.refresh(app, true);
                    l = db.load(System.currentTimeMillis() - SHOW_AGE_SLOW);
                } catch (Throwable ignored) {
                }
                final Fetcher.Result r = res;
                final List<Article> loaded = l;
                ui.post(new Runnable() {
                    public void run() {
                        refreshing = false;
                        progress.setVisibility(View.INVISIBLE);
                        if (destroyed) return;
                        if (loaded != null) {
                            // Lesestatus der Sitzung behalten
                            all = loaded;
                        }
                        if (r != null && r.ok == 0 && r.failed > 0) {
                            Toast.makeText(MainActivity.this,
                                    "Keine Quelle erreichbar. Besteht eine Internetverbindung?",
                                    Toast.LENGTH_LONG).show();
                        }
                        recompute(atTop() || shown.isEmpty());
                    }
                });
            }
        }, "newsflash-refresh").start();
    }

    /** Liste für aktuellen Tab/Filter neu berechnen. replace=false: nur anbieten, wenn der Nutzer gerade liest. */
    private void recompute(final boolean replace) {
        final int gen = ++generation;
        final List<Article> src = all;
        final int t = tab;
        final String c = chip, q = query;
        final boolean hidePaywall = prefs.getBoolean("hidePaywall", false);
        run(new Runnable() {
            public void run() {
                List<Article> out;
                try {
                    out = build(src, t, c, q, hidePaywall);
                } catch (Throwable th) {
                    out = new ArrayList<Article>();
                }
                final List<Article> result = out;
                ui.post(new Runnable() {
                    public void run() {
                        if (gen != generation || destroyed) return;
                        if (replace) {
                            applyList(result, true);
                        } else if (result.size() > 0 && !sameTop(result)) {
                            pendingList = result;
                            status.setText("Neue Meldungen verfügbar – hier tippen");
                            status.setTextColor(getColor(R.color.accent));
                        } else {
                            updateStatus();
                        }
                    }
                });
            }
        });
    }

    private boolean sameTop(List<Article> l) {
        return !shown.isEmpty() && !l.isEmpty() && shown.get(0).id.equals(l.get(0).id)
                && shown.size() == l.size();
    }

    private List<Article> build(List<Article> src, int t, String c, String q, boolean hidePaywall) {
        long now = System.currentTimeMillis();
        List<Article> l = new ArrayList<Article>();
        String region = TAB_REGION[t];
        for (Article a : src) {
            if (a.hidden) continue;
            if (t == TAB_CLUBS) continue;
            if (t == TAB_SAVED) {
                if (!a.bookmarked) continue;
            } else {
                if (now - a.published > (a.hasTopic(Topics.SLOW) ? SHOW_AGE_SLOW : SHOW_AGE)) continue;
                if (region != null && !a.inRegion(region)) continue;
            }
            if (c != null && !a.hasTopic(c)) continue;
            if (!q.isEmpty()) {
                String hay = (a.title + " " + (a.summary == null ? "" : a.summary) + " " + a.source)
                        .toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            l.add(a);
        }
        if (t == TAB_SAVED) return Ranker.chrono(l);
        if (t == TAB_CLUBS) return new ArrayList<Article>();
        l = Ranker.resolvePaywalls(l, hidePaywall);
        List<Article> out = t == TAB_FORYOU ? Ranker.forYou(l, interest, now) : Ranker.chrono(l);
        return out.size() > 500 ? new ArrayList<Article>(out.subList(0, 500)) : out;
    }

    private void applyList(List<Article> l, boolean toTop) {
        applySkips();
        pendingList = null;
        shown = l;
        maxFirst = 0;
        adapter.notifyDataSetChanged();
        if (toTop) list.setSelection(0);
        if (tab == TAB_CLUBS) {
            empty.setVisibility(View.GONE);
            clubs.render();
            return;
        }
        empty.setVisibility(l.isEmpty() ? View.VISIBLE : View.GONE);
        if (l.isEmpty()) {
            empty.setText(tab == TAB_SAVED ? "Noch nichts gemerkt."
                    : refreshing ? "Meldungen werden geladen …"
                    : !query.isEmpty() ? "Keine Treffer für die Suche."
                    : "Keine Meldungen. Zum Aktualisieren nach unten ziehen.");
        }
        updateStatus();
    }

    private void updateStatus() {
        if (tab == TAB_CLUBS) return;
        status.setTextColor(getColor(R.color.text2));
        long last = prefs.getLong("lastRefresh", 0);
        StringBuilder sb = new StringBuilder();
        if (last > 0) {
            sb.append("Aktualisiert ").append(new SimpleDateFormat("HH:mm", Locale.GERMANY).format(new Date(last)));
        } else {
            sb.append("Noch nicht aktualisiert");
        }
        sb.append(" · ").append(shown.size()).append(" Meldungen");
        int failed = prefs.getInt("lastFailed", 0);
        if (failed > 0) sb.append(" · ").append(failed).append(failed == 1 ? " Quelle" : " Quellen").append(" nicht erreichbar");
        status.setText(sb.toString());
    }

    /** Überscrollte, nicht geöffnete Meldungen zählen als schwaches Desinteresse. */
    private void applySkips() {
        if (maxFirst <= 0 || shown.isEmpty()) return;
        final List<String> ids = new ArrayList<String>();
        int n = Math.min(maxFirst, shown.size());
        for (int i = 0; i < n; i++) {
            Article a = base(shown.get(i));
            if (a.read || a.seen || a.liked || a.bookmarked) continue;
            a.seen = true;
            ids.add(a.id);
            interest.bump(a, Interest.SKIP, 0);
        }
        maxFirst = 0;
        if (ids.isEmpty()) return;
        try {
            run(new Runnable() {
                public void run() {
                    try {
                        db.setFlagAll(ids, "seen");
                    } catch (Throwable ignored) {
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    /** Bei einer Zusammenfassung trägt der erste Teilartikel den gespeicherten Zustand. */
    private static Article base(Article a) {
        return a.isDigest() ? a.digestParts.get(0) : a;
    }

    private void setFlag(final Article a, final String col, final boolean v) {
        run(new Runnable() {
            public void run() {
                try {
                    db.setFlag(a.id, col, v);
                } catch (Throwable ignored) {
                }
            }
        });
    }

    // ---------- Aktionen ----------

    private void onCardClick(final Article a) {
        if (a.isDigest()) {
            showDigest(a);
            return;
        }
        if (a.paywall && a.alternatives != null && !a.alternatives.isEmpty()) {
            final List<Article> alts = a.alternatives;
            String[] items = new String[alts.size() + 1];
            for (int i = 0; i < alts.size(); i++)
                items[i] = "Frei lesbar · " + alts.get(i).source + "\n" + alts.get(i).title;
            items[alts.size()] = "Original (Bezahlartikel) · " + a.source;
            new AlertDialog.Builder(this)
                    .setTitle("Zum selben Thema")
                    .setItems(items, new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int which) {
                            if (which < alts.size()) {
                                // das Interesse gilt dem Thema: beide als gelesen werten
                                a.read = true;
                                setFlag(a, "read", true);
                                open(alts.get(which));
                            } else {
                                open(a);
                            }
                        }
                    })
                    .show();
            return;
        }
        open(a);
    }

    private void open(Article a) {
        interest.bump(a, Interest.OPEN, 0.1);
        a.read = true;
        setFlag(a, "read", true);
        pendingRead = a;
        pendingReadStart = SystemClock.elapsedRealtime();
        adapter.notifyDataSetChanged();
        boolean viaGoogle = Translator.isForeign(a) && prefs.getBoolean("translateOpen", true);
        openUrl(viaGoogle ? Translator.webUrl(a.link) : a.link);
    }

    private void openWith(Article a, boolean translated) {
        interest.bump(a, Interest.OPEN, 0.1);
        a.read = true;
        setFlag(a, "read", true);
        pendingRead = a;
        pendingReadStart = SystemClock.elapsedRealtime();
        adapter.notifyDataSetChanged();
        openUrl(translated ? Translator.webUrl(a.link) : a.link);
    }

    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            // als "Custom Tab" im Browser öffnen (In-App-Ansicht), ohne Zusatzbibliothek
            Bundle extras = new Bundle();
            extras.putBinder("android.support.customtabs.extra.SESSION", null);
            i.putExtras(extras);
            i.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", getColor(R.color.bar));
            i.putExtra("android.support.customtabs.extra.TITLE_VISIBILITY", 1);
            i.putExtra("android.support.customtabs.extra.SHARE_MENU_ITEM", true);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Kein Browser gefunden.", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Artikel konnte nicht geöffnet werden.", Toast.LENGTH_SHORT).show();
        }
    }

    private void showDigest(final Article d) {
        int pad = dp(20);
        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, dp(12), pad, dp(8));
        sv.addView(box);

        TextView badge = new TextView(this);
        badge.setText("KI-INTERPRETATION");
        badge.setTextSize(10);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        badge.setTextColor(getColor(R.color.kiText));
        badge.setBackgroundResource(R.drawable.badge_ki);
        badge.setPadding(dp(6), dp(2), dp(6), dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        box.addView(badge, lp);

        TextView note = new TextView(this);
        note.setText("Automatisch zusammengestellt aus den frei sichtbaren Textauszügen mehrerer "
                + "Bezahlartikel zum selben Thema. Kein redaktioneller Text – Angaben können "
                + "unvollständig sein. Antippen öffnet die jeweilige Quelle.");
        note.setTextSize(12);
        note.setTextColor(getColor(R.color.text2));
        note.setPadding(0, dp(8), 0, dp(8));
        box.addView(note);

        for (final Article p : d.digestParts) {
            TextView src = new TextView(this);
            src.setText(p.source + " · " + ago(p.published));
            src.setTextSize(12);
            src.setTypeface(Typeface.DEFAULT_BOLD);
            src.setTextColor(getColor(R.color.accent));
            src.setPadding(0, dp(10), 0, 0);
            box.addView(src);

            TextView tv = new TextView(this);
            String body = p.title + (p.summary == null || p.summary.isEmpty() ? "" : "\n" + p.summary);
            tv.setText(body);
            tv.setTextSize(15);
            tv.setTextColor(getColor(R.color.text));
            tv.setPadding(0, dp(2), 0, dp(6));
            tv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    open(p);
                }
            });
            box.addView(tv);
        }
        new AlertDialog.Builder(this)
                .setTitle(d.title)
                .setView(sv)
                .setPositiveButton("Schließen", null)
                .show();
        Article b = base(d);
        if (!b.read) interest.bump(d, Interest.OPEN, 0);
        for (Article p : d.digestParts) {
            if (!p.read) {
                p.read = true;
                setFlag(p, "read", true);
            }
        }
        d.read = true;
        adapter.notifyDataSetChanged();
    }

    private void toggleLike(Article a) {
        Article b = base(a);
        b.liked = !b.liked;
        a.liked = b.liked;
        interest.bump(a, b.liked ? Interest.LIKE : -Interest.LIKE, b.liked ? 0.25 : -0.25);
        setFlag(b, "liked", b.liked);
        adapter.notifyDataSetChanged();
    }

    private void toggleBookmark(Article a) {
        Article b = base(a);
        b.bookmarked = !b.bookmarked;
        a.bookmarked = b.bookmarked;
        interest.bump(a, b.bookmarked ? Interest.BOOKMARK : -Interest.BOOKMARK, 0);
        setFlag(b, "bookmarked", b.bookmarked);
        adapter.notifyDataSetChanged();
    }

    private void showMenu(View anchor, final Article a) {
        final String[] ts = a.topicList();
        final String label = ts.length > 0 ? Topics.label(ts[0]) : "diesem Thema";
        String[] items = {"Mehr zu „" + label + "“", "Weniger zu „" + label + "“", "Teilen",
                "Mit Google Übersetzer öffnen", "Original öffnen"};
        new AlertDialog.Builder(this).setItems(items, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dlg, int which) {
                if (which == 0) {
                    interest.bump(a, Interest.MORE, 0.3);
                    Toast.makeText(MainActivity.this, "Mehr zu „" + label + "“", Toast.LENGTH_SHORT).show();
                } else if (which == 1) {
                    interest.bump(a, Interest.LESS, -0.3);
                    if (a.isDigest()) {
                        for (Article p : a.digestParts) {
                            p.hidden = true;
                            setFlag(p, "hidden", true);
                        }
                    } else {
                        a.hidden = true;
                        setFlag(a, "hidden", true);
                    }
                    shown.remove(a);
                    adapter.notifyDataSetChanged();
                    Toast.makeText(MainActivity.this, "Weniger zu „" + label + "“", Toast.LENGTH_SHORT).show();
                } else if (which == 3 || which == 4) {
                    if (!a.isDigest()) openWith(a, which == 3);
                } else {
                    interest.bump(a, Interest.SHARE, 0);
                    try {
                        Intent s = new Intent(Intent.ACTION_SEND);
                        s.setType("text/plain");
                        s.putExtra(Intent.EXTRA_SUBJECT, a.title);
                        s.putExtra(Intent.EXTRA_TEXT, a.title + "\n" + a.link);
                        startActivity(Intent.createChooser(s, "Teilen"));
                    } catch (Throwable ignored) {
                    }
                }
            }
        }).show();
    }

    private void toggleSearch() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (search.getVisibility() == View.VISIBLE) {
            search.setText("");
            search.setVisibility(View.GONE);
            if (imm != null) imm.hideSoftInputFromWindow(search.getWindowToken(), 0);
        } else {
            search.setVisibility(View.VISIBLE);
            search.requestFocus();
            if (imm != null) imm.showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    // ---------- Tabs und Themen-Chips ----------

    private void buildTabs() {
        tabsView.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setPadding(dp(10), 0, dp(10), 0);
            TextView tv = new TextView(this);
            tv.setText(TABS[i]);
            tv.setTextSize(14);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding(dp(2), dp(10), dp(2), dp(8));
            boolean sel = i == tab;
            tv.setTextColor(getColor(sel ? R.color.barText : R.color.barTextDim));
            tv.setTypeface(sel ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            cell.addView(tv);
            View line = new View(this);
            line.setBackgroundColor(sel ? getColor(R.color.brand) : 0);
            cell.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)));
            cell.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (tab == idx) {
                        list.setSelection(0);
                        return;
                    }
                    tab = idx;
                    buildTabs();
                    showClubs(tab == TAB_CLUBS);
                    recompute(true);
                }
            });
            tabsView.addView(cell);
        }
    }

    private void buildChips() {
        chipsView.removeAllViews();
        List<String> ids = new ArrayList<String>();
        Collections.addAll(ids, Topics.IDS);
        Collections.sort(ids, new Comparator<String>() {
            public int compare(String a, String b) {
                return Double.compare(interest.topic(b), interest.topic(a));
            }
        });
        ids.add(0, null);
        for (final String id : ids) {
            TextView tv = new TextView(this);
            tv.setText(id == null ? "Alle" : Topics.label(id));
            tv.setTextSize(13);
            tv.setPadding(dp(14), dp(7), dp(14), dp(7));
            tv.setBackgroundResource(R.drawable.chip);
            boolean sel = id == null ? chip == null : id.equals(chip);
            tv.setSelected(sel);
            tv.setTextColor(getColor(sel ? R.color.chipSelText : R.color.text));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(3), 0, dp(3), 0);
            tv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    chip = id;
                    buildChips();
                    recompute(true);
                }
            });
            chipsView.addView(tv, lp);
        }
    }

    // ---------- Hilfen ----------

    private boolean atTop() {
        if (list.getChildCount() == 0) return true;
        return list.getFirstVisiblePosition() == 0 && list.getChildAt(0).getTop() >= list.getPaddingTop() - 2;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    static String ago(long t) {
        long min = Math.max(0, (System.currentTimeMillis() - t) / 60000L);
        if (min < 1) return "gerade eben";
        if (min < 60) return "vor " + min + " Min.";
        long h = min / 60;
        if (h < 24) return "vor " + h + " Std.";
        long d = h / 24;
        if (d == 1) return "gestern";
        if (d < 7) return "vor " + d + " Tagen";
        return new SimpleDateFormat("d. MMM", Locale.GERMANY).format(new Date(t));
    }

    private static class Holder {
        View card;
        ImageView image;
        TextView ki, topic, headline, summary, alt, meta, translate;
        ImageButton like, bookmark, more;
    }

    /** Neu zeichnen, sobald eine Übersetzung eingetroffen ist (gebündelt). */
    private final Runnable redraw = new Runnable() {
        public void run() {
            ui.removeCallbacks(redrawNow);
            ui.postDelayed(redrawNow, 250);
        }
    };
    private final Runnable redrawNow = new Runnable() {
        public void run() {
            if (destroyed) return;
            adapter.notifyDataSetChanged();
            if (tab == TAB_CLUBS) clubs.render();
        }
    };

    private class Adapter extends BaseAdapter {
        public int getCount() {
            return shown.size();
        }

        public Object getItem(int i) {
            return shown.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        public View getView(int pos, View v, ViewGroup parent) {
            final Holder h;
            if (v == null) {
                v = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_article, parent, false);
                h = new Holder();
                h.card = v.findViewById(R.id.card);
                h.image = (ImageView) v.findViewById(R.id.image);
                h.ki = (TextView) v.findViewById(R.id.ki);
                h.topic = (TextView) v.findViewById(R.id.topic);
                h.headline = (TextView) v.findViewById(R.id.headline);
                h.summary = (TextView) v.findViewById(R.id.summary);
                h.alt = (TextView) v.findViewById(R.id.alt);
                h.meta = (TextView) v.findViewById(R.id.meta);
                h.translate = (TextView) v.findViewById(R.id.translate);
                h.like = (ImageButton) v.findViewById(R.id.like);
                h.bookmark = (ImageButton) v.findViewById(R.id.bookmark);
                h.more = (ImageButton) v.findViewById(R.id.more);
                h.card.setClipToOutline(true);
                v.setTag(h);
            } else {
                h = (Holder) v.getTag();
            }
            final Article a = shown.get(pos);

            if (a.image != null && !a.image.isEmpty()) {
                h.image.setVisibility(View.VISIBLE);
                images.load(a.image, h.image);
            } else {
                h.image.setTag(null);
                h.image.setImageDrawable(null);
                h.image.setVisibility(View.GONE);
            }

            h.ki.setVisibility(a.isDigest() ? View.VISIBLE : View.GONE);
            StringBuilder tp = new StringBuilder();
            String[] ts = a.topicList();
            for (int i = 0; i < ts.length && i < 2; i++) {
                if (tp.length() > 0) tp.append(" · ");
                tp.append(Topics.label(ts[i]));
            }
            if (a.paywall) tp.append(tp.length() > 0 ? " · " : "").append("Bezahlartikel");
            h.topic.setText(tp.toString());

            // Fremdsprachige Meldungen: Übersetzung anzeigen bzw. anfordern
            final boolean foreign = !a.isDigest() && Translator.isForeign(a);
            if (foreign && a.transTitle == null && prefs.getBoolean("autoTranslate", true) && !Translator.failed(a))
                Translator.translateAsync(MainActivity.this, a, redraw);
            boolean showTrans = a.transTitle != null && !a.showOriginal;
            String summaryText = showTrans ? a.transSummary : a.summary;
            h.headline.setText(Translator.title(a));
            h.headline.setAlpha(a.read ? 0.55f : 1f);
            if (foreign) {
                h.translate.setVisibility(View.VISIBLE);
                h.translate.setText(a.transTitle == null ? "Übersetzen" : a.showOriginal ? "Deutsch" : "Original");
                h.translate.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View x) {
                        if (a.transTitle == null) {
                            Translator.retry(a);
                            Translator.translateAsync(MainActivity.this, a, redraw);
                            Toast.makeText(MainActivity.this, "Wird übersetzt …", Toast.LENGTH_SHORT).show();
                        } else {
                            a.showOriginal = !a.showOriginal;
                            adapter.notifyDataSetChanged();
                        }
                    }
                });
            } else {
                h.translate.setVisibility(View.GONE);
            }
            if (summaryText == null || summaryText.isEmpty()) {
                h.summary.setVisibility(View.GONE);
            } else {
                h.summary.setVisibility(View.VISIBLE);
                h.summary.setText(summaryText);
                h.summary.setMaxLines(a.isDigest() ? 6 : 3);
            }

            if (a.paywall && a.alternatives != null && !a.alternatives.isEmpty()) {
                StringBuilder sb = new StringBuilder("Frei lesbar bei ");
                for (int i = 0; i < a.alternatives.size() && i < 3; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(a.alternatives.get(i).source);
                }
                h.alt.setText(sb.toString());
                h.alt.setVisibility(View.VISIBLE);
            } else {
                h.alt.setVisibility(View.GONE);
            }

            StringBuilder meta = new StringBuilder();
            if (a.isDigest()) meta.append(a.digestParts.size()).append(" Quellen");
            else meta.append(a.source);
            meta.append(" · ").append(ago(a.published));
            if (showTrans) meta.append(" · übersetzt");
            if (a.dupCount > 0)
                meta.append(" · +").append(a.dupCount).append(a.dupCount == 1 ? " weitere Quelle" : " weitere Quellen");
            h.meta.setText(meta.toString());

            Article b = base(a);
            h.like.setImageResource(b.liked ? R.drawable.ic_heart : R.drawable.ic_heart_border);
            h.like.setColorFilter(getColor(b.liked ? R.color.accent : R.color.text2));
            h.bookmark.setImageResource(b.bookmarked ? R.drawable.ic_bookmark : R.drawable.ic_bookmark_border);
            h.bookmark.setColorFilter(getColor(b.bookmarked ? R.color.accent : R.color.text2));

            h.card.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    onCardClick(a);
                }
            });
            h.like.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    toggleLike(a);
                }
            });
            h.bookmark.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    toggleBookmark(a);
                }
            });
            h.more.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    showMenu(x, a);
                }
            });
            return v;
        }
    }
}
