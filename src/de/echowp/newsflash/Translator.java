package de.echowp.newsflash;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;

import java.net.URLEncoder;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Übersetzung fremdsprachiger Meldungen mit Google Übersetzer: Schlagzeile und Anriss inline
 * (über die frei erreichbare Web-Schnittstelle von Google Übersetzer) sowie ganze Artikel
 * über die Webseiten-Übersetzung von translate.google.com.
 */
public final class Translator {
    private Translator() {}

    private static final ExecutorService POOL = Executors.newSingleThreadExecutor();
    private static Handler ui;

    private static synchronized Handler ui() {
        if (ui == null) ui = new Handler(Looper.getMainLooper());
        return ui;
    }
    private static final Set<String> INFLIGHT = Collections.synchronizedSet(new HashSet<String>());
    private static final Set<String> FAILED = Collections.synchronizedSet(new HashSet<String>());
    private static final String SEP = "\n\n";

    private static final Set<String> DE = words("der die das und ist nicht mit für auf ein eine einen im zu den dem "
            + "von sich des bei nach wird werden über auch noch nur aus wie vor gegen soll sind hat neue neuer");
    // nur Wörter, die im Deutschen praktisch nicht vorkommen ("in", "was", "will" fehlen bewusst)
    private static final Set<String> EN = words("the and of to is for on with as at by from after over says said "
            + "his her its are new how why what who has have be been into amid more than their it this that a an "
            + "but not we you they he she could would before about up out off just can may could should");

    private static Set<String> words(String s) {
        return new HashSet<String>(java.util.Arrays.asList(s.split(" ")));
    }

    /** Grobe Spracherkennung: deutsch oder nicht. */
    public static boolean isForeign(Article a) {
        if (a.foreign != null) return a.foreign;
        a.foreign = isForeignText(a.title + " " + (a.summary == null ? "" : a.summary));
        return a.foreign;
    }

    static boolean isForeignText(String text) {
        String t = text.toLowerCase(Locale.ROOT);
        int nonLatin = 0, letters = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (Character.isLetter(c)) {
                letters++;
                if (c > 0x24F) nonLatin++;
            }
        }
        if (letters > 0 && nonLatin * 3 > letters) return true;
        int de = 0, en = 0;
        for (String w : t.split("[^\\p{L}]+")) {
            if (DE.contains(w)) de++;
            if (EN.contains(w)) en++;
        }
        if (t.indexOf('ä') >= 0 || t.indexOf('ö') >= 0 || t.indexOf('ü') >= 0 || t.indexOf('ß') >= 0) de += 2;
        return (en >= 2 && en > de) || (en >= 1 && de == 0);
    }

    /** Ganze Webseite über Google Übersetzer öffnen. */
    public static String webUrl(String link) {
        try {
            return "https://translate.google.com/translate?sl=auto&tl=de&hl=de&u=" + URLEncoder.encode(link, "UTF-8");
        } catch (Exception e) {
            return link;
        }
    }

    public static void retry(Article a) {
        FAILED.remove(a.id);
    }

    public static boolean failed(Article a) {
        return FAILED.contains(a.id);
    }

    /** Im Hintergrund übersetzen, Ergebnis speichern; done läuft danach auf dem UI-Thread. */
    public static void translateAsync(final Context ctx, final Article a, final Runnable done) {
        if (a.transTitle != null || FAILED.contains(a.id) || !INFLIGHT.add(a.id)) return;
        final Context app = ctx.getApplicationContext();
        POOL.execute(new Runnable() {
            public void run() {
                try {
                    translateSync(app, a);
                } finally {
                    INFLIGHT.remove(a.id);
                    if (done != null) ui().post(done);
                }
            }
        });
    }

    /** Blockierend übersetzen (nicht auf dem UI-Thread aufrufen). */
    public static boolean translateSync(Context ctx, Article a) {
        if (a.transTitle != null) return true;
        try {
            String src = a.title + (a.summary == null || a.summary.isEmpty() ? "" : SEP + a.summary);
            String out = call(src);
            if (out == null || out.trim().isEmpty()) throw new Exception("leer");
            int i = out.indexOf(SEP);
            a.transTitle = (i >= 0 ? out.substring(0, i) : out).trim();
            a.transSummary = i >= 0 ? out.substring(i + SEP.length()).trim() : "";
            try {
                Db.get(ctx).putTranslation(a.id, a.transTitle, a.transSummary);
            } catch (Throwable ignored) {
            }
            return true;
        } catch (Throwable t) {
            FAILED.add(a.id);
            return false;
        }
    }

    static String call(String text) throws Exception {
        String u = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=de&dt=t&q="
                + URLEncoder.encode(text, "UTF-8");
        return parse(Sports.get(u));
    }

    /** Antwortformat: [[["Übersetzung","Original",...],...],null,"en",...] */
    static String parse(String json) throws Exception {
        JSONArray segs = new JSONArray(json).getJSONArray(0);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < segs.length(); i++) {
            JSONArray s = segs.optJSONArray(i);
            if (s != null && !s.isNull(0)) sb.append(s.getString(0));
        }
        return sb.toString();
    }

    /** Anzeigetitel: Übersetzung, falls vorhanden und nicht auf Original umgeschaltet. */
    public static String title(Article a) {
        return a.transTitle != null && !a.showOriginal ? a.transTitle : a.title;
    }
}
