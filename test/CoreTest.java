import de.echowp.newsflash.*;
import java.io.ByteArrayInputStream;
import java.util.*;

public class CoreTest {
    static int fails = 0;
    static void check(String name, boolean ok) { System.out.println((ok ? "  ok   " : "  FAIL ") + name); if (!ok) fails++; }
    static List<FeedParser.Item> parse(String xml) throws Exception { return FeedParser.parse(new ByteArrayInputStream(xml.getBytes("UTF-8"))); }
    static Article art(String id, String title, String source, String topics, long pub, boolean pay) {
        Article a = new Article(); a.id = id; a.title = title; a.source = source; a.topics = topics; a.published = pub; a.paywall = pay;
        a.link = "https://x/" + id; a.summary = "Anriss von " + source + " zu: " + title; a.region = "DE"; return a; }

    public static void main(String[] x) throws Exception {
        long now = System.currentTimeMillis();
        System.out.println("Feed-Parser");
        String rss = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><rss version=\"2.0\" xmlns:content=\"http://purl.org/rss/1.0/modules/content/\" xmlns:media=\"http://search.yahoo.com/mrss/\"><channel><title>Kanal</title><link>https://k</link>"
            + "<item><title>Bundestag beschließt Krankenhausreform &amp; Notfallreform</title><link>https://www.tagesschau.de/a1.html</link><description><![CDATA[<p>Der <b>Bundestag</b> hat die Reform beschlossen.</p>]]></description><content:encoded><![CDATA[<img src=\"https://images.tagesschau.de/a1.jpg\"/> Text]]></content:encoded><pubDate>Tue, 10 Nov 2026 18:30:00 +0100</pubDate><guid>a1</guid></item>"
            + "<item><title>Zweite Meldung</title><link>https://www.tagesschau.de/a2.html</link><media:group><media:title>Falscher Titel</media:title><media:content url=\"https://img/a2.jpg\" medium=\"image\"/></media:group><enclosure url=\"https://img/audio.mp3\" type=\"audio/mpeg\"/><pubDate>Tue, 10 Nov 2026 17:00:00 GMT</pubDate></item>"
            + "<item><title>Ohne Link</title></item>"
            + "</channel></rss>";
        List<FeedParser.Item> it = parse(rss);
        check("RSS: 2 gültige Einträge", it.size() == 2);
        check("RSS: Titel mit Entity", it.get(0).title.equals("Bundestag beschließt Krankenhausreform & Notfallreform"));
        check("RSS: Bild aus content:encoded", "https://images.tagesschau.de/a1.jpg".equals(Text.firstImage(it.get(0).content)));
        check("RSS: media:title überschreibt Titel nicht", it.get(1).title.equals("Zweite Meldung"));
        check("RSS: media:content als Bild, Audio ignoriert", "https://img/a2.jpg".equals(it.get(1).image));
        check("Datum RFC822 +0100", FeedParser.parseDate(it.get(0).date) == 1794331800000L);
        check("Datum GMT", FeedParser.parseDate(it.get(1).date) == 1794330000000L);
        String atom = "<?xml version=\"1.0\"?><feed xmlns=\"http://www.w3.org/2005/Atom\"><title>heise</title><entry><title type=\"html\">Steam Deck 2: Valve nennt Termin</title><link rel=\"alternate\" href=\"https://www.heise.de/news/x.html\"/><link rel=\"enclosure\" type=\"image/jpeg\" href=\"https://heise.de/x.jpg\"/><id>urn:1</id><updated>2026-11-10T18:30:00+01:00</updated><summary type=\"html\">&lt;p&gt;Valve hat das neue Handheld angekündigt.&lt;/p&gt;</summary></entry></feed>";
        it = parse(atom);
        check("Atom: Link, Bild, Datum", it.size() == 1 && it.get(0).link.equals("https://www.heise.de/news/x.html") && "https://heise.de/x.jpg".equals(it.get(0).image) && FeedParser.parseDate(it.get(0).date) == 1794331800000L);
        check("Atom: HTML im Anriss entfernt", Text.plain(it.get(0).description).equals("Valve hat das neue Handheld angekündigt."));
        check("Datum ISO Z mit Millisekunden", FeedParser.parseDate("2026-11-10T17:30:00.123456Z") == 1794331800123L);
        String rdf = "<?xml version=\"1.0\"?><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" xmlns=\"http://purl.org/rss/1.0/\" xmlns:dc=\"http://purl.org/dc/elements/1.1/\"><channel><title>DW</title></channel><item rdf:about=\"u\"><title>Iran: Neue Gespräche</title><link>https://www.dw.com/a</link><dc:date>2026-11-10T17:30:00Z</dc:date></item></rdf:RDF>";
        it = parse(rdf);
        check("RDF: Eintrag mit dc:date", it.size() == 1 && FeedParser.parseDate(it.get(0).date) == 1794331800000L);
        it = parse("<rss><channel><item><title>A</title><link>https://a</link></item><item><title>B &nbsp; kaputt</title>");
        check("Fehlerhaftes XML: gelesene Einträge bleiben", it.size() == 1);

        check("Leerer, gültiger Feed wird erkannt", parse("<rss version=\"2.0\"><channel><title>x</title></channel></rss>").isEmpty() && ((FeedParser.Result) parse("<rss version=\"2.0\"><channel><title>x</title></channel></rss>")).feed);
        check("HTML-Seite ist kein Feed", !((FeedParser.Result) parse("<html><body><p>Seite</p></body></html>")).feed);
        System.out.println("Umwandlung und Themen");
        Feed g = new Feed(FeedCatalog.GNEWS, "Mühlacker", "u", "LOC,BW", "region");
        FeedParser.Item gi = new FeedParser.Item(); gi.title = "Mühlacker: Gemeinderat stimmt für neues Feuerwehrhaus - Pforzheimer Zeitung"; gi.link = "https://news.google.com/rss/articles/abc"; gi.sourceName = "Pforzheimer Zeitung"; gi.description = "<a href=\"x\">Mühlacker: Gemeinderat…</a>";
        Article ga = FetcherAccess.convert(g, gi, now);
        check("Google News: Quelle und Titel getrennt", ga.source.equals("Pforzheimer Zeitung") && ga.title.equals("Mühlacker: Gemeinderat stimmt für neues Feuerwehrhaus"));
        check("Region erkannt (LOC, Thema region)", ga.inRegion("LOC") && ga.inRegion("BW") && ga.topicList()[0].equals("region"));
        Feed t = new Feed("tagesschau", null, "u", "DE", null);
        FeedParser.Item ti = new FeedParser.Item(); ti.title = "Bundeswehr: Pistorius will Sanitätsdienst stärken"; ti.link = "https://t/1"; ti.description = "Der Verteidigungsminister kündigt mehr Personal an."; ti.date = "Tue, 10 Nov 2026 18:30:00 +0100";
        check("Thema Verteidigung", FetcherAccess.convert(t, ti, 1794331800000L + 60000).topicList()[0].equals("verteidigung"));
        String[][] cases = {
            {"Warken legt Entwurf zur Krankenhausreform vor", "gesundheit"}, {"Trump droht Iran mit neuen Sanktionen", "usa"},
            {"Israel und Hamas verhandeln über Waffenruhe im Gazastreifen", "israel"}, {"Nintendo kündigt neues Zelda für die Switch 2 an", "gaming"},
            {"Forscher entdecken Exoplaneten mit Teleskop", "wissen"}, {"Koalition streitet im Bundestag über die Rente", "innen"},
            {"Hisbollah feuert Raketen aus dem Libanon", "nahost"}, {"Wadephul reist zu Gesprächen über Friedensplan nach Kiew", "aussen"}};
        for (String[] c : cases) { String r = Topics.classify(c[0], "", null); check(c[1] + " <- \"" + c[0] + "\" => " + r, ("," + r + ",").contains("," + c[1] + ",")); }
        check("Kein Fehltreffer 'us' in 'Museum'", !("," + Topics.classify("Neues Museum eröffnet mit großer Ausstellung", "", null) + ",").contains(",usa,"));
        check("BW erkannt", Topics.mentionsBW("Landtag in Stuttgart debattiert", "") && !Topics.mentionsBW("Hamburg plant Tunnel", ""));
        check("Paywall-Erkennung", Text.paywall("(S+) Die geheime Akte", "https://s") && Text.paywall("Titel", "https://www.welt.de/plus123/x.html") && Text.paywall("F+ Analyse", "x") && !Text.paywall("Bayern gewinnt 3:1", "https://www.zdf.de/n/a"));

        System.out.println("Ranking");
        final Map<String, Double> w = new HashMap<String, Double>();
        Ranker.Weights W = new Ranker.Weights() {
            public double topic(String id) { Double d = w.get(id); return d == null ? Topics.baseWeight(id) : d; }
            public double source(String s) { return 1; } };
        List<Article> l = new ArrayList<Article>();
        for (int i = 0; i < 30; i++) l.add(art("s" + i, "Sportmeldung Nummer " + i + " Tabelle Verein" + i + " Spieltag" + i, "kicker", "sport", now - i * 600000L, false));
        for (int i = 0; i < 30; i++) l.add(art("v" + i, "Verteidigung Thema" + i + " Bundeswehr Meldung" + i + " Lage" + i, i % 2 == 0 ? "tagesschau" : "ntv", "verteidigung", now - i * 600000L - 3600000L, false));
        List<Article> fy = Ranker.forYou(l, W, now);
        int focusTop = 0, exploreTop = 0; for (int i = 0; i < 10; i++) { if (fy.get(i).hasTopic("verteidigung")) focusTop++; else exploreTop++; }
        check("Schwerpunkt dominiert Top 10 (" + focusTop + "/10), Entdecken-Anteil " + exploreTop + "/10", focusTop == 8 && exploreTop == 2);
        check("Alle Artikel bleiben erhalten", fy.size() == 60 && new HashSet<Article>(fy).size() == 60);
        w.put("sport", 6.0); w.put("verteidigung", 0.3);
        fy = Ranker.forYou(l, W, now); focusTop = 0; for (int i = 0; i < 10; i++) if (fy.get(i).hasTopic("sport")) focusTop++;
        check("Nach Umgewichtung passt sich der Feed an (Sport " + focusTop + "/10)", focusTop >= 8);
        w.clear();
        Article old = art("o", "Alte Bundeswehr Meldung von gestern Abend", "ntv", "verteidigung", now - 30 * 3600000L, false);
        Article neu = art("n", "Frische Panorama Meldung aus Hamburg heute", "ntv", "panorama", now - 600000L, false);
        check("Aktualität schlägt altes Interesse", Ranker.score(neu, W, now) > Ranker.score(old, W, now));
        List<Article> d = new ArrayList<Article>();
        d.add(art("d1", "Bundestag beschließt umstrittene Krankenhausreform nach langer Debatte", "tagesschau", "gesundheit", now, false));
        d.add(art("d2", "Bundestag beschließt Krankenhausreform nach langer Debatte", "ntv", "gesundheit", now - 1000, false));
        d.add(art("d3", "Erdbeben erschüttert Norden Japans", "ntv", "panorama", now - 2000, false));
        List<Article> dd = Ranker.dedupe(d);
        check("Duplikate zusammengeführt", dd.size() == 2 && dd.get(0).dupCount == 1);

        System.out.println("Bezahlartikel");
        List<Article> p = new ArrayList<Article>();
        Article pay = art("p1", "Krankenhausreform: Warum kleine Kliniken im Enzkreis jetzt zittern", "SPIEGEL", "gesundheit", now, true);
        p.add(pay);
        p.add(art("f1", "Krankenhausreform trifft kleine Kliniken im Enzkreis besonders hart", "SWR Aktuell", "gesundheit", now - 3600000L, false));
        p.add(art("z1", "Fußball: Stuttgart gewinnt gegen Freiburg deutlich", "kicker", "sport", now, false));
        List<Article> r1 = Ranker.resolvePaywalls(p, false);
        check("Freie Alternative gefunden", pay.alternatives != null && pay.alternatives.size() == 1 && pay.alternatives.get(0).source.equals("SWR Aktuell") && r1.size() == 3);
        check("Ausblenden entfernt Bezahlartikel, Alternative bleibt", Ranker.resolvePaywalls(p, true).size() == 2);
        List<Article> q = new ArrayList<Article>();
        q.add(art("q1", "Geheimpapier: Pistorius plant radikalen Umbau der Bundeswehr-Führung", "SPIEGEL", "verteidigung", now, true));
        q.add(art("q2", "Pistorius plant offenbar radikalen Umbau der Bundeswehr-Führung", "FAZ", "verteidigung", now - 1800000L, true));
        q.add(art("q3", "Radikaler Umbau: Was Pistorius mit der Bundeswehr-Führung plant", "WELT", "verteidigung", now - 900000L, true));
        q.add(art("q4", "Einsamer Bezahlartikel über völlig anderes Themengebiet", "ZEIT ONLINE", "kultur", now, true));
        List<Article> r2 = Ranker.resolvePaywalls(q, true);
        Article dg = null; for (Article a : r2) if (a.isDigest()) dg = a;
        check("Nur Fragmente: Zusammenfassung erzeugt (" + r2.size() + " Einträge)", dg != null && dg.digestParts.size() == 3 && r2.size() == 1 && dg.source.equals(Ranker.DIGEST_SOURCE));
        if (dg != null) System.out.println("       " + dg.title + "\n       " + dg.summary);
        List<Article> r3 = Ranker.resolvePaywalls(q, false);
        check("Ohne Ausblenden: Einzelner Bezahlartikel bleibt, Cluster wird ersetzt", r3.size() == 2);
        check("Katalog: " + FeedCatalog.defaults().size() + " Quellen, Adressen eindeutig und https",
            uniqueHttps(FeedCatalog.defaults()));
        System.out.println(fails == 0 ? "ALLE TESTS BESTANDEN" : fails + " TEST(S) FEHLGESCHLAGEN");
        System.exit(fails == 0 ? 0 : 1);
    }
    static boolean uniqueHttps(List<Feed> fs) { Set<String> s = new HashSet<String>(); for (Feed f : fs) { if (!f.url.startsWith("https://") || !s.add(f.url)) { System.out.println("       Problem: " + f.url); return false; } } return true; }
}
