package de.echowp.newsflash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/** Einstellungen: Benachrichtigungen, Bezahlartikel, Interessen-Gewichte, Quellen. */
public class SettingsActivity extends Activity {
    private Db db;
    private Interest interest;
    private SharedPreferences prefs;
    private LinearLayout box, weightsBox, feedsBox;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        db = Db.get(this);
        interest = Interest.get(this);
        prefs = getSharedPreferences("p", MODE_PRIVATE);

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
        title.setText("Einstellungen");
        title.setTextSize(20);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        title.setTextColor(getColor(R.color.barText));
        bar.addView(title);
        root.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        ScrollView sv = new ScrollView(this);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(32));
        sv.addView(box);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        // --- Allgemein ---
        header("Allgemein");
        Switch notify = new Switch(this);
        notify.setText("Benachrichtigungen bei wichtigen neuen Meldungen");
        style(notify);
        notify.setChecked(prefs.getBoolean("notify", true));
        notify.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton v, boolean on) {
                prefs.edit().putBoolean("notify", on).apply();
                Notif.schedule(SettingsActivity.this, on);
                if (on && Build.VERSION.SDK_INT >= 33) {
                    try {
                        if (checkSelfPermission(Notif.PERMISSION)
                                != android.content.pm.PackageManager.PERMISSION_GRANTED)
                            requestPermissions(new String[]{Notif.PERMISSION}, 1);
                    } catch (Throwable ignored) {
                    }
                }
            }
        });
        box.addView(notify);
        hint("Die App prüft etwa stündlich im Hintergrund auf neue Meldungen zu deiner Region und deinen "
                + "stärksten Interessen. Höchstens drei Hinweise pro Prüfung, keine zwischen 22 und 6 Uhr.");

        Switch tr = new Switch(this);
        tr.setText("Fremdsprachige Schlagzeilen automatisch übersetzen");
        style(tr);
        tr.setChecked(prefs.getBoolean("autoTranslate", true));
        tr.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton v, boolean on) {
                prefs.edit().putBoolean("autoTranslate", on).apply();
            }
        });
        box.addView(tr);
        Switch trOpen = new Switch(this);
        trOpen.setText("Fremdsprachige Artikel übersetzt öffnen");
        style(trOpen);
        trOpen.setChecked(prefs.getBoolean("translateOpen", true));
        trOpen.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton v, boolean on) {
                prefs.edit().putBoolean("translateOpen", on).apply();
            }
        });
        box.addView(trOpen);
        hint("Übersetzung mit Google Übersetzer. Dafür werden Schlagzeile und Anriss bzw. die Artikeladresse an "
                + "Google gesendet. Auf jeder fremdsprachigen Karte schaltet „Original“/„Deutsch“ um; "
                + "im ⋮-Menü lässt sich jeder Artikel übersetzt oder im Original öffnen.");

        Switch brief = new Switch(this);
        brief.setText("Morgenbriefing um 06:00 Uhr");
        style(brief);
        brief.setChecked(prefs.getBoolean("briefing", true));
        brief.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton v, boolean on) {
                prefs.edit().putBoolean("briefing", on).apply();
                Briefing.schedule(SettingsActivity.this);
            }
        });
        box.addView(brief);
        hint("Benachrichtigung um 06:00 Uhr Systemzeit. Antippen liest das Wetter für deinen Standort, "
                + "Mühlacker und Dornstadt sowie die fünf wichtigsten Schlagzeilen der Nacht vor. Bist du "
                + "höchstens 20 km von einem der beiden Orte entfernt, entfällt dessen eigene Vorhersage.");
        Button play = new Button(this);
        play.setText("Briefing jetzt abspielen");
        play.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new android.content.Intent(SettingsActivity.this, BriefingActivity.class));
            }
        });
        box.addView(play);

        Switch hide = new Switch(this);
        hide.setText("Bezahlartikel ausblenden");
        style(hide);
        hide.setChecked(prefs.getBoolean("hidePaywall", false));
        hide.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton v, boolean on) {
                prefs.edit().putBoolean("hidePaywall", on).apply();
            }
        });
        box.addView(hide);
        hint("Erkannte Bezahlartikel werden markiert. Gibt es zum selben Thema frei lesbare Artikel anderer "
                + "Quellen, werden diese angeboten. Zusammenfassungen aus mehreren Anrissen bleiben sichtbar "
                + "und sind als „KI-Interpretation“ gekennzeichnet.");

        // --- Interessen ---
        header("Interessen");
        hint("Die Gewichte passen sich deinem Leseverhalten an (Öffnen, Lesedauer, Gefällt mir, Merken, "
                + "Teilen, Mehr/Weniger davon, Überscrollen). Alles bleibt auf dem Gerät. Du kannst sie hier "
                + "auch von Hand setzen.");
        weightsBox = new LinearLayout(this);
        weightsBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(weightsBox);
        buildWeights();
        Button reset = new Button(this);
        reset.setText("Interessen zurücksetzen");
        reset.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(SettingsActivity.this)
                        .setMessage("Alle gelernten Interessen auf die Startwerte zurücksetzen?")
                        .setPositiveButton("Zurücksetzen", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                interest.reset();
                                buildWeights();
                            }
                        })
                        .setNegativeButton("Abbrechen", null)
                        .show();
            }
        });
        box.addView(reset);

        // --- App-Version ---
        header("App-Version");
        String ver = "?";
        try {
            ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            // bleibt "?"
        }
        hint("Installiert: EchoWP-Newsflash " + ver + ". Beim Start prüft die App höchstens einmal am Tag, "
                + "ob es eine neue Version gibt, und bietet sie zum Herunterladen an.");
        Button upd = new Button(this);
        upd.setText("Nach Updates suchen");
        upd.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Updater.pruefen(SettingsActivity.this, true);
            }
        });
        box.addView(upd);

        // --- Quellen ---
        header("Quellen");
        hint("Nur frei zugängliche RSS-/Atom-Feeds. Der Status zeigt das Ergebnis des letzten Abrufs; "
                + "nicht erreichbare Quellen kannst du abwählen.");
        Button add = new Button(this);
        add.setText("Eigene Quelle hinzufügen");
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                addFeedDialog();
            }
        });
        box.addView(add);
        feedsBox = new LinearLayout(this);
        feedsBox.setOrientation(LinearLayout.VERTICAL);
        box.addView(feedsBox);
        buildFeeds();
    }

    @Override
    protected void onStop() {
        super.onStop();
        interest.save();
    }

    private void buildWeights() {
        weightsBox.removeAllViews();
        for (final String id : Topics.IDS) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(4), 0, dp(4));
            TextView name = new TextView(this);
            name.setText(Topics.label(id));
            name.setTextSize(14);
            name.setTextColor(getColor(R.color.text));
            row.addView(name, new LinearLayout.LayoutParams(dp(132), ViewGroup.LayoutParams.WRAP_CONTENT));
            SeekBar sb = new SeekBar(this);
            sb.setMax(80);
            sb.setProgress((int) Math.round(interest.topic(id) * 10));
            final TextView val = new TextView(this);
            val.setTextSize(13);
            val.setTextColor(getColor(R.color.text2));
            val.setGravity(Gravity.END);
            val.setText(String.format(Locale.GERMANY, "%.1f", interest.topic(id)));
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int p, boolean fromUser) {
                    if (!fromUser) return;
                    double v = Math.max(1, p) / 10.0;
                    interest.setTopic(id, v);
                    val.setText(String.format(Locale.GERMANY, "%.1f", v));
                }

                public void onStartTrackingTouch(SeekBar s) {
                }

                public void onStopTrackingTouch(SeekBar s) {
                    interest.save();
                }
            });
            row.addView(sb, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(val, new LinearLayout.LayoutParams(dp(36), ViewGroup.LayoutParams.WRAP_CONTENT));
            weightsBox.addView(row);
        }
    }

    private static String regionLabel(String r) {
        if (r == null) return "";
        if (r.startsWith("LOC")) return "Region";
        if (r.startsWith("BW")) return "BW";
        if (r.startsWith("INT")) return "International";
        return "Deutschland";
    }

    private void buildFeeds() {
        feedsBox.removeAllViews();
        List<Feed> feeds;
        try {
            db.ensureDefaults();
            feeds = db.feeds();
        } catch (Throwable t) {
            return;
        }
        for (final Feed f : feeds) {
            CheckBox cb = new CheckBox(this);
            cb.setText(f.name + "  (" + regionLabel(f.region) + (f.custom ? ", eigene" : "") + ")");
            cb.setTextSize(14);
            cb.setTextColor(getColor(R.color.text));
            cb.setChecked(f.enabled);
            cb.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
                public void onCheckedChanged(CompoundButton v, boolean on) {
                    try {
                        db.setFeedEnabled(f.url, on);
                    } catch (Throwable ignored) {
                    }
                }
            });
            if (f.custom) {
                cb.setOnLongClickListener(new View.OnLongClickListener() {
                    public boolean onLongClick(View v) {
                        new AlertDialog.Builder(SettingsActivity.this)
                                .setMessage("Quelle „" + f.name + "“ entfernen?")
                                .setPositiveButton("Entfernen", new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface d, int w) {
                                        db.deleteFeed(f.url);
                                        buildFeeds();
                                    }
                                })
                                .setNegativeButton("Abbrechen", null)
                                .show();
                        return true;
                    }
                });
            }
            feedsBox.addView(cb);
            TextView st = new TextView(this);
            String s = f.status == null ? "noch nicht abgerufen" : f.status;
            st.setText(s + (f.custom ? " · lange drücken zum Entfernen" : ""));
            st.setTextSize(11);
            boolean err = f.status != null && f.status.startsWith("Fehler");
            st.setTextColor(getColor(err ? R.color.error : R.color.text2));
            st.setPadding(dp(32), 0, 0, dp(4));
            feedsBox.addView(st);
        }
    }

    private void addFeedDialog() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(20), dp(8), dp(20), 0);
        final EditText name = new EditText(this);
        name.setHint("Name der Quelle");
        name.setInputType(InputType.TYPE_CLASS_TEXT);
        final EditText url = new EditText(this);
        url.setHint("Feed-Adresse (https://…)");
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        final Spinner region = new Spinner(this);
        final String[] labels = {"Region", "Baden-Württemberg", "Deutschland", "International"};
        final String[] codes = {"LOC,BW", "BW", "DE", "INT"};
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, labels);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        region.setAdapter(ad);
        region.setSelection(2);
        l.addView(name);
        l.addView(url);
        l.addView(region);
        new AlertDialog.Builder(this)
                .setTitle("Eigene Quelle")
                .setView(l)
                .setPositiveButton("Hinzufügen", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String n = name.getText().toString().trim();
                        String u = url.getText().toString().trim();
                        if (u.startsWith("http://")) u = "https://" + u.substring(7);
                        if (!u.startsWith("https://")) u = "https://" + u;
                        if (n.isEmpty() || u.length() < 12 || u.indexOf('.') < 0) {
                            Toast.makeText(SettingsActivity.this, "Bitte Name und gültige Adresse angeben.",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        Feed f = new Feed(n, null, u, codes[region.getSelectedItemPosition()], null);
                        f.custom = true;
                        try {
                            db.addFeed(f, true);
                        } catch (Throwable ignored) {
                        }
                        buildFeeds();
                    }
                })
                .setNegativeButton("Abbrechen", null)
                .show();
    }

    private void header(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(13);
        t.setAllCaps(true);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(getColor(R.color.accent));
        t.setPadding(0, dp(22), 0, dp(6));
        box.addView(t);
    }

    private void hint(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(12);
        t.setTextColor(getColor(R.color.text2));
        t.setPadding(0, dp(2), 0, dp(8));
        box.addView(t);
    }

    private void style(Switch s) {
        s.setTextSize(15);
        s.setTextColor(getColor(R.color.text));
        s.setPadding(0, dp(10), 0, dp(4));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
