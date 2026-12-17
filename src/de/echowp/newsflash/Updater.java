package de.echowp.newsflash;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Update-Hinweis wie bei EchoWP-Mail und EchoWP-ToDo: beim Start höchstens einmal am Tag die neueste
 * Version aus den GitHub-Releases lesen und bei Bedarf fragen, ob die neue APK geladen werden soll.
 * Die APK lädt der Browser; die App selbst installiert bewusst nichts (die Berechtigung
 * „Andere Apps installieren“ lässt Play Protect die App blockieren).
 * Ohne Internet passiert einfach nichts.
 */
final class Updater {
    static final String NAME = "EchoWP-Newsflash";
    static final String REPO = "EchoWP-Design/echowp-newsflash";
    static final String APK = "EchoWP-Newsflash.apk";
    private static final String API = "https://api.github.com/repos/" + REPO + "/releases?per_page=10";
    private static final Pattern TAG = Pattern.compile("^v(\\d+(?:\\.\\d+){0,2})$");
    private static final long TAG_MS = 24L * 60 * 60 * 1000;

    private Updater() {}

    /** Vergleicht Versionen wie 1.2 und 1.10.1 zahlenweise: negativ, 0 oder positiv. */
    static int vergleiche(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int p = i < x.length ? zahl(x[i]) : 0, q = i < y.length ? zahl(y[i]) : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static int zahl(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Neueste passende Version: {Version, APK-Link}, oder null. */
    static String[] neueste(String json) throws Exception {
        JSONArray list = new JSONArray(json);
        String[] best = null;
        for (int i = 0; i < list.length(); i++) {
            JSONObject r = list.getJSONObject(i);
            if (r.optBoolean("draft") || r.optBoolean("prerelease")) continue;
            // Testversionen (Test-Signatur) lassen sich nicht über die echte App installieren
            if (r.optString("name").contains("Testversion")) continue;
            Matcher m = TAG.matcher(r.optString("tag_name"));
            if (!m.matches()) continue;
            String url = null;
            JSONArray assets = r.optJSONArray("assets");
            for (int k = 0; assets != null && k < assets.length(); k++) {
                JSONObject a = assets.getJSONObject(k);
                if (APK.equals(a.optString("name"))) url = a.optString("browser_download_url", null);
            }
            if (url == null) continue;
            if (best == null || vergleiche(m.group(1), best[0]) > 0) best = new String[] {m.group(1), url};
        }
        return best;
    }

    /**
     * Beim Start (manuell = false): höchstens einmal am Tag, still im Hintergrund.
     * Aus den Einstellungen (manuell = true): sofort, mit Rückmeldung auch ohne neue Version.
     */
    static void pruefen(final Activity a, final boolean manuell) {
        final String version;
        try {
            PackageInfo p = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
            version = p.versionName;
        } catch (Exception e) {
            return;
        }
        final SharedPreferences sp = a.getSharedPreferences("updater", Activity.MODE_PRIVATE);
        if (!manuell && System.currentTimeMillis() - sp.getLong("zuletzt", 0) < TAG_MS) return;
        if (manuell) Toast.makeText(a, "Suche nach Updates …", Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override
            public void run() {
                final String[] neu;
                try {
                    neu = neueste(laden(API));
                } catch (Exception e) {
                    // offline oder GitHub nicht erreichbar: beim Start morgen wieder
                    if (manuell) melden(a, "GitHub ist gerade nicht erreichbar. Später erneut versuchen.");
                    return;
                }
                sp.edit().putLong("zuletzt", System.currentTimeMillis()).apply();
                if (neu == null || vergleiche(neu[0], version) <= 0) {
                    if (manuell) melden(a, "Du hast die neueste Version (" + version + ").");
                    return;
                }
                a.runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!a.isFinishing()) zeigen(a, neu, version);
                    }
                });
            }
        }, "updater").start();
    }

    private static void melden(final Activity a, final String text) {
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(a, text, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static void zeigen(final Activity a, final String[] neu, String version) {
        new AlertDialog.Builder(a)
                .setTitle("Neue Version verfügbar")
                .setMessage(NAME + " " + neu[0] + " ist da (installiert: " + version + ").\n\n"
                        + "Tippe auf „Herunterladen“, öffne danach die geladene Datei und bestätige "
                        + "„Aktualisieren“. Deine Einstellungen bleiben erhalten.")
                .setPositiveButton("Herunterladen", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        try {
                            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(neu[1])));
                        } catch (Exception e) {
                            // kein Browser vorhanden
                        }
                    }
                })
                .setNegativeButton("Später", null)
                .show();
    }

    private static String laden(String adresse) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(adresse).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", NAME + "-Updater");
        try {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }
}
