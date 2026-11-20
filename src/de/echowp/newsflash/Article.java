package de.echowp.newsflash;

import java.util.Set;

/** Ein Nachrichtenartikel. */
public class Article {
    public String id, title, summary, link, image, source, feedUrl, region, topics;
    public long published, fetched;
    public boolean paywall, read, seen, bookmarked, hidden, liked, notified;

    // nur zur Laufzeit
    public int dupCount;
    public double score;
    /** Übersetzung (Google Übersetzer); showOriginal schaltet die Anzeige zurück. */
    public String transTitle, transSummary;
    public boolean showOriginal;
    public Boolean foreign;
    public Set<String> tokens;
    /** Frei lesbare Artikel anderer Quellen zum selben Thema (nur bei Bezahlartikeln). */
    public java.util.List<Article> alternatives;
    /** Gesetzt bei einer automatisch erzeugten Zusammenfassung ("KI-Interpretation"). */
    public java.util.List<Article> digestParts;

    public boolean isDigest() {
        return digestParts != null;
    }

    public String[] topicList() {
        if (topics == null || topics.isEmpty()) return new String[0];
        return topics.split(",");
    }

    public boolean hasTopic(String t) {
        for (String s : topicList()) if (s.equals(t)) return true;
        return false;
    }

    public boolean inRegion(String r) {
        return region != null && ("," + region + ",").contains("," + r + ",");
    }
}
