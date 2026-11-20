package de.echowp.newsflash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Morgenbriefing: liest Wetter (Standort, Mühlacker, Dornstadt) und die Schlagzeilen der Nacht vor. */
public class BriefingActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final String LOCATION = "android.permission.ACCESS_COARSE_LOCATION";
    private static final String[] ORDINAL = {"Erstens", "Zweitens", "Drittens", "Viertens", "Fünftens"};

    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private TextToSpeech tts;
    private boolean ttsReady, ttsFailed, destroyed, started;
    private final List<String> spoken = new ArrayList<String>();
    private final List<String> waiting = new ArrayList<String>();
    private TextView text, state;
    private int utterance;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("p", MODE_PRIVATE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.bg));
        root.setFitsSystemWindows(true);

        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(getColor(R.color.bar));
        bar.setGravity(Gravity.CENTER_VERTICAL);
        ImageButton back = new ImageButton(this);
        back.setImageResource(R.drawable.ic_back);
        back.setBackgroundColor(0);
        back.setContentDescription("Zurück");
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(dp(56), dp(56)));
        TextView title = new TextView(this);
        title.setText("Morgenbriefing");
        title.setTextSize(20);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        title.setTextColor(getColor(R.color.barText));
        bar.addView(title);
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        state = new TextView(this);
        state.setTextSize(12);
        state.setTextColor(getColor(R.color.text2));
        state.setPadding(dp(16), dp(10), dp(16), dp(2));
        state.setText("Briefing wird vorbereitet …");
        root.addView(state);

        ScrollView sv = new ScrollView(this);
        text = new TextView(this);
        text.setTextSize(16);
        text.setLineSpacing(0, 1.25f);
        text.setTextColor(getColor(R.color.text));
        text.setPadding(dp(16), dp(8), dp(16), dp(16));
        sv.addView(text);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout buttons = new LinearLayout(this);
        buttons.setPadding(dp(8), dp(4), dp(8), dp(8));
        buttons.addView(button("Stopp", new View.OnClickListener() {
            public void onClick(View v) {
                waiting.clear();
                if (tts != null) tts.stop();
            }
        }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        buttons.addView(button("Nochmal", new View.OnClickListener() {
            public void onClick(View v) {
                if (tts != null) tts.stop();
                for (String s : new ArrayList<String>(spoken)) enqueue(s);
            }
        }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        buttons.addView(button("Stimme", new View.OnClickListener() {
            public void onClick(View v) {
                voiceDialog();
            }
        }), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(buttons);
        setContentView(root);

        try {
            tts = new TextToSpeech(getApplicationContext(), this);
        } catch (Throwable t) {
            ttsFailed = true;
        }

        boolean granted = checkSelfPermission(LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (!granted && !prefs.getBoolean("askedLocation", false)) {
            prefs.edit().putBoolean("askedLocation", true).apply();
            requestPermissions(new String[]{LOCATION}, 7);
        } else {
            begin();
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code == 7) begin();
    }

    private Button button(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(l);
        return b;
    }

    @Override
    public void onInit(int status) {
        if (destroyed) return;
        if (status != TextToSpeech.SUCCESS) {
            ttsFailed = true;
            state.setText("Keine Sprachausgabe verfügbar. Bitte in den Android-Einstellungen eine "
                    + "Sprachausgabe mit deutscher Stimme installieren. Der Text steht unten.");
            return;
        }
        try {
            int r = tts.setLanguage(Locale.GERMANY);
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
                tts.setLanguage(Locale.GERMAN);
            applyVoice();
        } catch (Throwable ignored) {
        }
        ttsReady = true;
        List<String> w = new ArrayList<String>(waiting);
        waiting.clear();
        for (String s : w) enqueue(s);
    }

    private void applyVoice() {
        if (tts == null) return;
        try {
            tts.setPitch(prefs.getFloat("ttsPitch", 0.9f));
            tts.setSpeechRate(prefs.getFloat("ttsRate", 1.0f));
            String name = prefs.getString("ttsVoice", null);
            if (name != null) {
                for (Voice v : tts.getVoices()) {
                    if (v.getName().equals(name)) {
                        tts.setVoice(v);
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /** Text anzeigen und vorlesen (ein Abschnitt pro Aufruf). */
    private void say(final String s) {
        ui.post(new Runnable() {
            public void run() {
                if (destroyed) return;
                spoken.add(s);
                text.append(s + "\n\n");
                enqueue(s);
            }
        });
    }

    private void enqueue(String s) {
        if (ttsFailed || tts == null) return;
        if (!ttsReady) {
            waiting.add(s);
            return;
        }
        try {
            tts.speak(s, TextToSpeech.QUEUE_ADD, null, "b" + (utterance++));
        } catch (Throwable ignored) {
        }
    }

    private void setState(final String s) {
        ui.post(new Runnable() {
            public void run() {
                if (!destroyed && !ttsFailed) state.setText(s);
            }
        });
    }

    private void begin() {
        if (started) return;
        started = true;
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            public void run() {
                try {
                    work(app);
                } catch (Throwable t) {
                    say("Das Briefing konnte nicht vollständig erstellt werden.");
                }
                setState("Wetterdaten: Open-Meteo · Schlagzeilen aus deinen Quellen");
            }
        }, "newsflash-briefing").start();
    }

    private void work(Context app) {
        Date now = new Date();
        say("Guten Morgen. Es ist " + new SimpleDateFormat("EEEE, 'der' d. MMMM", Locale.GERMANY).format(now)
                + ", " + new SimpleDateFormat("H 'Uhr' m", Locale.GERMANY).format(now).replace(" Uhr 0", " Uhr")
                + ". Zuerst das Wetter.");

        setState("Wetter wird abgerufen …");
        Location loc = currentLocation(app);
        if (loc != null) {
            String place = placeName(app, loc);
            say(Weather.speak(Weather.fetch("An deinem Standort" + (place == null ? "" : " " + place),
                    loc.getLatitude(), loc.getLongitude())));
        } else {
            say("Dein aktueller Standort ist nicht verfügbar.");
        }
        for (int i = 0; i < Weather.FAVORITES.length; i++) {
            // gespeicherten Ort auslassen, wenn der aktuelle Standort höchstens 20 km entfernt ist
            if (loc != null && Weather.nearFavorite(i, loc.getLatitude(), loc.getLongitude())) continue;
            say(Weather.speak(Weather.fetch((String) Weather.FAVORITES[i][0],
                    (Double) Weather.FAVORITES[i][1], (Double) Weather.FAVORITES[i][2])));
        }

        setState("Schlagzeilen der Nacht werden geladen …");
        Fetcher.Result r = Fetcher.refresh(app, true);
        if (r == null) {
            // es läuft bereits ein Abruf: kurz warten
            for (int i = 0; i < 40 && Fetcher.isRunning(); i++) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    break;
                }
            }
        }
        long t = System.currentTimeMillis();
        List<Article> all = Db.get(app).load(t - 2L * 86400000L);
        List<Article> top = Briefing.topHeadlines(all, Interest.get(app), t);
        if (top.isEmpty()) {
            say("Aus der vergangenen Nacht liegen keine Schlagzeilen vor.");
        } else {
            say(top.size() == Briefing.COUNT ? "Die fünf wichtigsten Schlagzeilen der vergangenen Nacht."
                    : "Die wichtigsten Schlagzeilen der vergangenen Nacht.");
            for (int i = 0; i < top.size(); i++) {
                Article a = top.get(i);
                if (Translator.isForeign(a)) Translator.translateSync(app, a);
                say(ORDINAL[i] + ": " + Translator.title(a) + ". Quelle: " + a.source + ".");
            }
        }
        say("Das war dein Briefing. Einen guten Tag.");
    }

    private Location currentLocation(Context app) {
        try {
            if (app.checkSelfPermission(LOCATION) != PackageManager.PERMISSION_GRANTED) return null;
            final LocationManager lm = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return null;
            Location best = null;
            for (String p : lm.getProviders(true)) {
                try {
                    Location l = lm.getLastKnownLocation(p);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (Throwable ignored) {
                }
            }
            if (best != null && System.currentTimeMillis() - best.getTime() < 3L * 3600000L) return best;
            // kein frischer Standort bekannt: einmalig neu bestimmen (höchstens 8 Sekunden warten)
            final CountDownLatch latch = new CountDownLatch(1);
            final Location[] got = new Location[1];
            final LocationListener ll = new LocationListener() {
                public void onLocationChanged(Location l) {
                    got[0] = l;
                    latch.countDown();
                }

                public void onStatusChanged(String p, int s, Bundle e) {
                }

                public void onProviderEnabled(String p) {
                }

                public void onProviderDisabled(String p) {
                }
            };
            try {
                lm.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, ll, Looper.getMainLooper());
                latch.await(8, TimeUnit.SECONDS);
            } catch (Throwable ignored) {
            } finally {
                try {
                    lm.removeUpdates(ll);
                } catch (Throwable ignored) {
                }
            }
            return got[0] != null ? got[0] : best;
        } catch (Throwable t) {
            return null;
        }
    }

    private String placeName(Context app, Location loc) {
        try {
            List<Address> l = new Geocoder(app, Locale.GERMANY)
                    .getFromLocation(loc.getLatitude(), loc.getLongitude(), 1);
            if (l != null && !l.isEmpty()) {
                String n = l.get(0).getLocality();
                if (n == null) n = l.get(0).getSubAdminArea();
                return n == null ? null : "in " + n;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private void voiceDialog() {
        if (!ttsReady || tts == null) return;
        final List<Voice> voices = new ArrayList<Voice>();
        try {
            for (Voice v : tts.getVoices()) {
                if (v.getLocale() != null && "de".equals(v.getLocale().getLanguage())) voices.add(v);
            }
        } catch (Throwable ignored) {
        }
        Collections.sort(voices, new java.util.Comparator<Voice>() {
            public int compare(Voice a, Voice b) {
                return a.getName().compareTo(b.getName());
            }
        });
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(8), dp(20), 0);
        final SeekBar pitch = slider(l, "Tonhöhe (links tiefer)", prefs.getFloat("ttsPitch", 0.9f));
        final SeekBar rate = slider(l, "Sprechtempo", prefs.getFloat("ttsRate", 1.0f));
        TextView hint = new TextView(this);
        hint.setText(voices.isEmpty() ? "Keine deutschen Stimmen gefunden."
                : "Deutsche Stimmen dieses Geräts – antippen zum Probehören und Übernehmen:");
        hint.setTextSize(12);
        hint.setPadding(0, dp(10), 0, dp(4));
        l.addView(hint);
        ScrollView sv = new ScrollView(this);
        LinearLayout vl = new LinearLayout(this);
        vl.setOrientation(LinearLayout.VERTICAL);
        sv.addView(vl);
        l.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)));
        final String current = prefs.getString("ttsVoice", null);
        int n = 1;
        for (final Voice v : voices) {
            TextView tv = new TextView(this);
            boolean offline = !v.isNetworkConnectionRequired();
            tv.setText("Stimme " + (n++) + "  (" + v.getName() + (offline ? "" : ", online") + ")"
                    + (v.getName().equals(current) ? "  ✓" : ""));
            tv.setTextSize(15);
            tv.setPadding(0, dp(10), 0, dp(10));
            tv.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    save(pitch, rate);
                    prefs.edit().putString("ttsVoice", v.getName()).apply();
                    applyVoice();
                    try {
                        tts.speak("Guten Morgen. So klingt diese Stimme.", TextToSpeech.QUEUE_FLUSH, null, "probe");
                    } catch (Throwable ignored) {
                    }
                }
            });
            vl.addView(tv);
        }
        new AlertDialog.Builder(this)
                .setTitle("Stimme")
                .setView(l)
                .setPositiveButton("Übernehmen", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        save(pitch, rate);
                        applyVoice();
                    }
                })
                .show();
    }

    private SeekBar slider(LinearLayout parent, String label, float value) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setPadding(0, dp(8), 0, 0);
        parent.addView(t);
        SeekBar sb = new SeekBar(this);
        sb.setMax(30); // 0,5 bis 2,0
        sb.setProgress(Math.max(0, Math.min(30, Math.round((value - 0.5f) * 20))));
        parent.addView(sb);
        return sb;
    }

    private void save(SeekBar pitch, SeekBar rate) {
        prefs.edit().putFloat("ttsPitch", 0.5f + pitch.getProgress() / 20f)
                .putFloat("ttsRate", 0.5f + rate.getProgress() / 20f).apply();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        destroyed = true;
        try {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
        } catch (Throwable ignored) {
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
