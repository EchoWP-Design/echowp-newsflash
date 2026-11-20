package de.echowp.newsflash;

import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;

import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.helpers.DefaultHandler;

/** Liest RSS 2.0, RSS 1.0 (RDF) und Atom. */
public final class FeedParser {
    private FeedParser() {}

    public static class Item {
        public String title, link, description, content, image, date, guid, sourceName;
    }

    private static final int MAX_ITEMS = 60;

    /** Ergebnisliste; feed=true, wenn das Dokument als RSS/Atom erkannt wurde (auch ohne Einträge). */
    public static class Result extends ArrayList<Item> {
        public boolean feed;
    }

    public static Result parse(InputStream in) {
        H h = new H();
        try {
            SAXParserFactory f = SAXParserFactory.newInstance();
            try {
                f.setFeature("http://xml.org/sax/features/external-general-entities", false);
                f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            } catch (Throwable ignored) {
            }
            try {
                f.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            } catch (Throwable ignored) {
            }
            SAXParser p = f.newSAXParser();
            p.parse(new InputSource(in), h);
        } catch (Done d) {
            // genug Einträge gelesen
        } catch (Throwable t) {
            // fehlerhaftes XML: bis dahin gelesene Einträge behalten
        }
        return h.items;
    }

    private static class Done extends RuntimeException {
        Done() {
            super("done");
        }
    }

    private static String local(String localName, String qName) {
        String n = (qName != null && !qName.isEmpty()) ? qName : localName;
        if (n == null) return "";
        int i = n.indexOf(':');
        return i >= 0 ? n.substring(i + 1) : n;
    }

    private static boolean isMedia(String uri, String qName) {
        return (qName != null && qName.startsWith("media:"))
                || (uri != null && uri.contains("search.yahoo.com/mrss"));
    }

    private static boolean looksLikeImage(String url, String type, String medium) {
        if (url == null) return false;
        if (type != null) return type.startsWith("image");
        if (medium != null) return medium.equals("image");
        String l = url.toLowerCase(Locale.ROOT);
        return l.contains(".jpg") || l.contains(".jpeg") || l.contains(".png") || l.contains(".webp");
    }

    private static class H extends DefaultHandler {
        final Result items = new Result();
        Item cur;
        int depth, itemDepth;
        StringBuilder buf;
        String capture;

        @Override
        public void startElement(String uri, String localName, String qName, Attributes at) {
            depth++;
            String n = local(localName, qName);
            if (depth == 1 && (n.equals("rss") || n.equals("feed") || n.equals("RDF"))) items.feed = true;
            if (cur == null) {
                if (n.equals("item") || n.equals("entry")) {
                    cur = new Item();
                    itemDepth = depth;
                }
                return;
            }
            boolean media = isMedia(uri, qName);
            boolean direct = depth == itemDepth + 1;
            capture = null;
            buf = null;
            if (media || n.equals("enclosure") || n.equals("thumbnail")) {
                String url = at.getValue("url");
                if (n.equals("thumbnail") && url != null) {
                    if (cur.image == null) cur.image = url;
                } else if ((n.equals("content") || n.equals("enclosure"))
                        && looksLikeImage(url, at.getValue("type"), at.getValue("medium"))) {
                    if (cur.image == null) cur.image = url;
                }
                return;
            }
            if (!direct) return;
            if (n.equals("link")) {
                String href = at.getValue("href");
                if (href != null) {
                    String rel = at.getValue("rel");
                    String type = at.getValue("type");
                    if (rel == null || rel.equals("alternate")) {
                        if (cur.link == null) cur.link = href;
                    } else if (rel.equals("enclosure") && type != null && type.startsWith("image")) {
                        if (cur.image == null) cur.image = href;
                    }
                    return;
                }
                start("link");
            } else if (n.equals("title")) start("title");
            else if (n.equals("description") || n.equals("summary")) start("description");
            else if (n.equals("encoded") || n.equals("content")) start("content");
            else if (n.equals("pubDate") || n.equals("published") || n.equals("date")) start("date");
            else if (n.equals("updated")) start("updated");
            else if (n.equals("guid") || n.equals("id")) start("guid");
            else if (n.equals("source")) start("source");
        }

        void start(String what) {
            capture = what;
            buf = new StringBuilder();
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            if (buf != null && buf.length() < 20000) buf.append(ch, start, length);
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            if (cur != null && capture != null && buf != null && depth == itemDepth + 1) {
                String v = buf.toString().trim();
                if (!v.isEmpty()) {
                    if (capture.equals("title")) {
                        if (cur.title == null) cur.title = v;
                    } else if (capture.equals("link")) {
                        if (cur.link == null) cur.link = v;
                    } else if (capture.equals("description")) {
                        if (cur.description == null) cur.description = v;
                    } else if (capture.equals("content")) {
                        if (cur.content == null) cur.content = v;
                    } else if (capture.equals("date")) {
                        cur.date = v;
                    } else if (capture.equals("updated")) {
                        if (cur.date == null) cur.date = v;
                    } else if (capture.equals("source")) {
                        cur.sourceName = v;
                    } else if (capture.equals("guid")) {
                        if (cur.guid == null) cur.guid = v;
                    }
                }
                capture = null;
                buf = null;
            }
            if (cur != null && depth == itemDepth) {
                if (cur.link == null && cur.guid != null && cur.guid.startsWith("http")) cur.link = cur.guid;
                if (cur.title != null && cur.link != null) items.add(cur);
                cur = null;
                if (items.size() >= MAX_ITEMS) throw new Done();
            }
            depth--;
        }
    }

    private static final String[] FORMATS = {
            "EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz", "EEE, dd MMM yyyy HH:mm Z",
            "dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mm:ss.SSSZ", "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mmZ", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd"};

    /** Datum aus RSS/Atom lesen; 0 wenn unlesbar. */
    public static long parseDate(String s) {
        if (s == null) return 0;
        s = s.trim();
        if (s.isEmpty()) return 0;
        // ISO 8601: "Z" und "+01:00" in "+0100" umwandeln
        if (s.length() > 10 && s.charAt(4) == '-' && s.charAt(10) == 'T') {
            if (s.endsWith("Z") || s.endsWith("z")) s = s.substring(0, s.length() - 1) + "+0000";
            else {
                int n = s.length();
                if (n > 6 && s.charAt(n - 3) == ':' && (s.charAt(n - 6) == '+' || s.charAt(n - 6) == '-'))
                    s = s.substring(0, n - 3) + s.substring(n - 2);
            }
            // Sekundenbruchteile auf drei Stellen kürzen
            int dot = s.indexOf('.');
            if (dot > 0) {
                int e = dot + 1;
                while (e < s.length() && Character.isDigit(s.charAt(e))) e++;
                String frac = (s.substring(dot + 1, e) + "000").substring(0, 3);
                s = s.substring(0, dot + 1) + frac + s.substring(e);
            }
        }
        for (String f : FORMATS) {
            try {
                SimpleDateFormat df = new SimpleDateFormat(f, Locale.US);
                df.setLenient(false);
                if (!f.endsWith("Z") && !f.endsWith("zzz")) df.setTimeZone(TimeZone.getTimeZone("UTC"));
                Date d = df.parse(s);
                if (d != null) return d.getTime();
            } catch (Exception ignored) {
            }
        }
        return 0;
    }
}
