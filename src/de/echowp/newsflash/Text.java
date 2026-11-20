package de.echowp.newsflash;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text-Hilfen: HTML entfernen, Entities, Paywall-Erkennung. */
public final class Text {
    private Text() {}

    private static final Pattern TAG = Pattern.compile("<[^>]{0,2000}>");
    private static final Pattern SCRIPT = Pattern.compile("(?is)<(script|style)[^>]*>.*?</\\1>");
    private static final Pattern WS = Pattern.compile("\\s+");
    private static final Pattern ENT = Pattern.compile("&(#x?[0-9a-fA-F]{1,7}|[a-zA-Z]{2,8});");
    private static final Pattern IMG = Pattern.compile("(?i)<img[^>]+src\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern PLUS_TITLE =
            Pattern.compile("(^|[\\s(\\[])(s|z|f|t|k|h|sz|stz|stn)\\+([\\s)\\]:]|$)");
    private static final Pattern PLUS_LINK = Pattern.compile(
            "(/plus/|/plus[0-9]|heise-plus|/faz-plus|sz-plus|bild-plus|/premium/|plus-inhalt|reduced=true|/abo/|/paid/)");
    private static final Map<String, String> E = new HashMap<String, String>();

    static {
        String[] e = {"amp", "&", "lt", "<", "gt", ">", "quot", "\"", "apos", "'", "nbsp", " ",
                "auml", "ä", "ouml", "ö", "uuml", "ü", "Auml", "Ä", "Ouml", "Ö", "Uuml", "Ü", "szlig", "ß",
                "ndash", "–", "mdash", "—", "hellip", "…", "laquo", "«", "raquo", "»", "bdquo", "„",
                "ldquo", "“", "rdquo", "”", "lsquo", "‘", "rsquo", "’", "euro", "€", "eacute", "é",
                "egrave", "è", "agrave", "à", "shy", "", "copy", "©", "deg", "°"};
        for (int i = 0; i < e.length; i += 2) E.put(e[i], e[i + 1]);
    }

    public static String decode(String s) {
        if (s == null || s.indexOf('&') < 0) return s;
        Matcher m = ENT.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String g = m.group(1), r = null;
            try {
                if (g.startsWith("#x") || g.startsWith("#X")) {
                    r = new String(Character.toChars(Integer.parseInt(g.substring(2), 16)));
                } else if (g.startsWith("#")) {
                    r = new String(Character.toChars(Integer.parseInt(g.substring(1))));
                } else {
                    r = E.get(g);
                }
            } catch (Exception ex) {
                r = null;
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(r == null ? m.group() : r));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** HTML zu reinem Text. */
    public static String plain(String html) {
        if (html == null) return "";
        String s = html;
        if (s.indexOf('<') >= 0) {
            s = SCRIPT.matcher(s).replaceAll(" ");
            s = TAG.matcher(s).replaceAll(" ");
        }
        s = decode(s);
        if (s.indexOf('<') >= 0 && s.indexOf('>') >= 0) s = TAG.matcher(s).replaceAll(" ");
        return WS.matcher(s).replaceAll(" ").trim();
    }

    public static String cut(String s, int max) {
        if (s == null || s.length() <= max) return s;
        int i = s.lastIndexOf(' ', max);
        if (i < max / 2) i = max;
        return s.substring(0, i).trim() + " …";
    }

    public static String firstImage(String html) {
        if (html == null) return null;
        Matcher m = IMG.matcher(html);
        while (m.find()) {
            String u = decode(m.group(1));
            String l = u.toLowerCase(Locale.ROOT);
            if (l.contains("pixel") || l.contains("feedburner") || l.contains("/track") || l.endsWith(".gif"))
                continue;
            return u;
        }
        return null;
    }

    public static String fixUrl(String u) {
        if (u == null) return null;
        u = u.trim();
        if (u.isEmpty()) return null;
        if (u.startsWith("//")) u = "https:" + u;
        if (u.startsWith("http://")) u = "https://" + u.substring(7);
        if (!u.startsWith("https://")) return null;
        return u;
    }

    /** Heuristik: Ist der Artikel als Bezahlinhalt gekennzeichnet? */
    public static boolean paywall(String title, String link) {
        String t = title == null ? "" : title.toLowerCase(Locale.ROOT);
        String l = link == null ? "" : link.toLowerCase(Locale.ROOT);
        if (t.contains("spiegel+") || t.contains("heise+") || t.contains("bild+") || t.contains("stz-plus")
                || t.contains("stn-plus") || t.contains("plus-artikel") || t.contains("welt+")
                || t.contains("faz+") || t.contains("sz plus"))
            return true;
        if (PLUS_TITLE.matcher(t).find()) return true;
        return PLUS_LINK.matcher(l).find();
    }
}
