package de.echowp.newsflash;

import java.util.ArrayList;
import java.util.List;

/** Voreingestellte, frei zugängliche Quellen. Regionen: LOC, BW, DE, INT. */
public final class FeedCatalog {
    private FeedCatalog() {}

    static String gnews(String q) {
        try {
            return "https://news.google.com/rss/search?q=" + java.net.URLEncoder.encode(q, "UTF-8")
                    + "&hl=de&gl=DE&ceid=DE:de";
        } catch (Exception e) {
            return "https://news.google.com/rss?hl=de&gl=DE&ceid=DE:de";
        }
    }

    /** Google-News-Suche in der englischsprachigen Ausgabe. */
    static String gnewsEn(String q) {
        try {
            return "https://news.google.com/rss/search?q=" + java.net.URLEncoder.encode(q, "UTF-8")
                    + "&hl=en-US&gl=US&ceid=US:en";
        } catch (Exception e) {
            return "https://news.google.com/rss?hl=en-US&gl=US&ceid=US:en";
        }
    }

    public static final String GNEWS = "Google News";

    public static List<Feed> defaults() {
        List<Feed> l = new ArrayList<Feed>();
        // --- Region Mühlacker / Enzkreis / Bietigheim ---
        l.add(new Feed(GNEWS, "Mühlacker", gnews("Mühlacker when:7d"), "LOC,BW", "region"));
        l.add(new Feed(GNEWS, "Enzkreis", gnews("Enzkreis when:7d"), "LOC,BW", "region"));
        l.add(new Feed(GNEWS, "Bietigheim-Bissingen", gnews("Bietigheim-Bissingen when:7d"), "LOC,BW", "region"));
        l.add(new Feed(GNEWS, "Pforzheim", gnews("Pforzheim when:3d"), "LOC,BW", "region"));
        l.add(new Feed(GNEWS, "Pforzheimer Zeitung", gnews("site:pz-news.de when:3d"), "LOC,BW", "region"));
        l.add(new Feed(GNEWS, "Mühlacker Tagblatt", gnews("site:muehlacker-tagblatt.de when:7d"), "LOC,BW", "region"));
        l.add(new Feed(GNEWS, "Bietigheimer Zeitung / SWP", gnews("site:swp.de (Bietigheim OR Bissingen OR Sachsenheim) when:7d"), "LOC,BW", "region"));
        l.add(new Feed(GNEWS, "Ludwigsburger Kreiszeitung", gnews("site:lkz.de when:3d"), "LOC,BW", null));
        // --- Baden-Württemberg ---
        l.add(new Feed("SWR Aktuell", "Baden-Württemberg", "https://www.swr.de/~rss/swraktuell/swraktuell-bw-100.xml", "BW", null));
        l.add(new Feed("tagesschau", "Baden-Württemberg", "https://www.tagesschau.de/inland/regional/badenwuerttemberg/index~rss2.xml", "BW", null));
        l.add(new Feed(GNEWS, "Stuttgarter Zeitung", gnews("site:stuttgarter-zeitung.de when:2d"), "BW", null));
        l.add(new Feed(GNEWS, "Stuttgarter Nachrichten", gnews("site:stuttgarter-nachrichten.de when:2d"), "BW", null));
        l.add(new Feed(GNEWS, "Schwarzwälder Bote", gnews("site:schwarzwaelder-bote.de when:2d"), "BW", null));
        l.add(new Feed(GNEWS, "ka-news", gnews("site:ka-news.de when:2d"), "BW", null));
        l.add(new Feed("Landesregierung BW", null, "https://www.baden-wuerttemberg.de/de/service/rss/xml/rss-alle-meldungen", "BW", "innen"));
        l.add(new Feed(GNEWS, "Baden-Württemberg", gnews("Baden-Württemberg when:2d"), "BW", null));
        // --- Deutschland ---
        l.add(new Feed("tagesschau", "Startseite", "https://www.tagesschau.de/index~rss2.xml", "DE", null));
        l.add(new Feed("tagesschau", "Inland", "https://www.tagesschau.de/inland/index~rss2.xml", "DE", "innen"));
        l.add(new Feed("tagesschau", "Innenpolitik", "https://www.tagesschau.de/inland/innenpolitik/index~rss2.xml", "DE", "innen"));
        l.add(new Feed("tagesschau", "Wirtschaft", "https://www.tagesschau.de/wirtschaft/index~rss2.xml", "DE", "wirtschaft"));
        l.add(new Feed("tagesschau", "Wissen", "https://www.tagesschau.de/wissen/index~rss2.xml", "DE", "wissen"));
        l.add(new Feed("tagesschau", "Alle Meldungen", "https://www.tagesschau.de/infoservices/alle-meldungen-100~rss2.xml", "DE", null));
        l.add(new Feed("tagesschau", "Gesundheit", "https://www.tagesschau.de/wissen/gesundheit/index~rss2.xml", "DE", "gesundheit"));
        l.add(new Feed("tagesschau", "Forschung", "https://www.tagesschau.de/wissen/forschung/index~rss2.xml", "DE", "wissen"));
        l.add(new Feed("tagesschau", "Klima", "https://www.tagesschau.de/wissen/klima/index~rss2.xml", "DE", "klima"));
        l.add(new Feed("ZDFheute", null, "https://www.zdf.de/rss/zdf/nachrichten", "DE", null));
        l.add(new Feed("Deutschlandfunk", "Nachrichten", "https://www.deutschlandfunk.de/nachrichten-100.rss", "DE", null));
        l.add(new Feed("Deutschlandfunk", "Politik", "https://www.deutschlandfunk.de/politikportal-100.rss", "DE", null));
        l.add(new Feed("Deutschlandfunk", "Wissen", "https://www.deutschlandfunk.de/wissen-106.rss", "DE", "wissen"));
        l.add(new Feed("ntv", "Startseite", "https://www.n-tv.de/rss", "DE", null));
        l.add(new Feed("ntv", "Politik", "https://www.n-tv.de/politik/rss", "DE", null));
        l.add(new Feed("ntv", "Wissen", "https://www.n-tv.de/wissen/rss", "DE", "wissen"));
        l.add(new Feed("SPIEGEL", "Schlagzeilen", "https://www.spiegel.de/schlagzeilen/index.rss", "DE", null));
        l.add(new Feed("SPIEGEL", "Politik", "https://www.spiegel.de/politik/index.rss", "DE", null));
        l.add(new Feed("SPIEGEL", "Wissenschaft", "https://www.spiegel.de/wissenschaft/index.rss", "DE", "wissen"));
        l.add(new Feed("SPIEGEL", "Netzwelt", "https://www.spiegel.de/netzwelt/index.rss", "DE", "technik"));
        l.add(new Feed("ZEIT ONLINE", "Startseite", "https://newsfeed.zeit.de/index", "DE", null));
        l.add(new Feed("ZEIT ONLINE", "Politik", "https://newsfeed.zeit.de/politik/index", "DE", null));
        l.add(new Feed(GNEWS, "ZEIT ONLINE Wissen", gnews("site:zeit.de (Wissenschaft OR Forschung OR Studie) when:3d"), "DE", "wissen"));
        l.add(new Feed("ZEIT ONLINE", "Gesundheit", "https://newsfeed.zeit.de/gesundheit/index", "DE", "gesundheit"));
        l.add(new Feed("FAZ", "Aktuell", "https://www.faz.net/rss/aktuell/", "DE", null));
        l.add(new Feed("FAZ", "Politik", "https://www.faz.net/rss/aktuell/politik/", "DE", null));
        l.add(new Feed("WELT", "Aktuell", "https://www.welt.de/feeds/latest.rss", "DE", null));
        l.add(new Feed("WELT", "Politik", "https://www.welt.de/feeds/section/politik.rss", "DE", null));
        l.add(new Feed("Süddeutsche Zeitung", "Topthemen", "https://rss.sueddeutsche.de/rss/Topthemen", "DE", null));
        l.add(new Feed("Süddeutsche Zeitung", "Politik", "https://rss.sueddeutsche.de/rss/Politik", "DE", null));
        l.add(new Feed("taz", null, "https://taz.de/!p4608;rss/", "DE", null));
        l.add(new Feed("Tagesspiegel", null, "https://www.tagesspiegel.de/contentexport/feed/home", "DE", null));
        l.add(new Feed("Handelsblatt", null, "https://www.handelsblatt.com/contentexport/feed/schlagzeilen", "DE", "wirtschaft"));
        l.add(new Feed("Deutsche Welle", null, "https://rss.dw.com/rdf/rss-de-all", "DE", null));
        // Gesundheitspolitik
        l.add(new Feed("Deutsches Ärzteblatt", null, "https://www.aerzteblatt.de/rss/news.asp", "DE", "gesundheit"));
        l.add(new Feed("Ärzte Zeitung", null, "https://www.aerztezeitung.de/News.rss", "DE", "gesundheit"));
        l.add(new Feed("Bundesgesundheitsministerium", null, "https://www.bundesgesundheitsministerium.de/meldungen.xml", "DE", "gesundheit"));
        l.add(new Feed(GNEWS, "Pharmazeutische Zeitung", gnews("site:pharmazeutische-zeitung.de when:3d"), "DE", "gesundheit"));
        l.add(new Feed(GNEWS, "Gesundheitspolitik", gnews("Gesundheitspolitik OR Krankenhausreform OR Notfallreform when:2d"), "DE", "gesundheit"));
        // Notfallmedizin, taktische Medizin, Special Operations Medicine
        String nm = "notfallmed";
        l.add(new Feed(GNEWS, "Notfallmedizin", gnews("Notfallmedizin OR Rettungsdienst OR Notfallsanitäter OR Notarzt when:3d"), "DE", nm));
        l.add(new Feed(GNEWS, "Taktische Medizin", gnews("\"taktische Medizin\" OR TCCC OR Einsatzmedizin OR Wehrmedizin OR \"Sanitätsdienst der Bundeswehr\" when:14d"), "DE", nm));
        l.add(new Feed("Nerdfallmedizin", null, "https://nerdfallmedizin.blog/feed/", "DE", nm));
        l.add(new Feed(GNEWS, "dasFOAM", gnews("site:dasfoam.org when:30d"), "DE", nm));
        l.add(new Feed("news-papers.eu", null, "https://news-papers.eu/?feed=rss2", "DE", nm));
        l.add(new Feed("Pin-Up-Docs", null, "https://pin-up-docs.de/feed/", "DE", nm));
        l.add(new Feed(GNEWS, "rettungsdienst.de", gnews("site:rettungsdienst.de when:7d"), "DE", nm));
        l.add(new Feed(GNEWS, "Wehrmedizin und Wehrpharmazie", gnews("site:wehrmed.de when:30d"), "DE", nm));
        l.add(new Feed(GNEWS, "Tactical Medicine", gnewsEn("\"tactical combat casualty care\" OR \"tactical medicine\" OR \"combat medic\" OR \"prolonged field care\" when:14d"), "INT", nm));
        l.add(new Feed(GNEWS, "Special Operations Medicine", gnewsEn("\"special operations\" medic OR \"special forces\" medic OR \"special operations medicine\" OR \"military medicine\" OR pararescue when:30d"), "INT", nm));
        l.add(new Feed("Prolonged Field Care Collective", null, "https://prolongedfieldcare.org/feed/", "INT", nm));
        l.add(new Feed("Next Generation Combat Medic", null, "https://nextgencombatmedic.com/feed/", "INT", nm));
        l.add(new Feed(GNEWS, "Journal of Special Operations Medicine", gnewsEn("site:jsomonline.org when:30d"), "INT", nm));
        l.add(new Feed(GNEWS, "BMJ Military Health", gnewsEn("site:militaryhealth.bmj.com when:30d"), "INT", nm));
        l.add(new Feed("EMCrit", null, "https://emcrit.org/feed/", "INT", nm));
        l.add(new Feed("REBEL EM", null, "https://rebelem.com/feed/", "INT", nm));
        l.add(new Feed("First10EM", null, "https://first10em.com/feed/", "INT", nm));
        l.add(new Feed("St Emlyn's", null, "https://www.stemlynsblog.org/feed/", "INT", nm));
        l.add(new Feed("Life in the Fast Lane", null, "https://litfl.com/feed/", "INT", nm));
        l.add(new Feed("JEMS", null, "https://www.jems.com/feed/", "INT", nm));
        l.add(new Feed(GNEWS, "SJTREM", gnewsEn("site:sjtrem.biomedcentral.com when:30d"), "INT", nm));
        l.add(new Feed("Prehospital Emergency Care", null, "https://www.tandfonline.com/feed/rss/ipec20", "INT", nm));
        // Verteidigung
        l.add(new Feed("Augen geradeaus!", null, "https://augengeradeaus.net/feed/", "DE", "verteidigung"));
        l.add(new Feed("hartpunkt", null, "https://www.hartpunkt.de/feed/", "DE", "verteidigung"));
        l.add(new Feed("ES&T", null, "https://esut.de/feed/", "DE", "verteidigung"));
        l.add(new Feed("Bundeswehr", null, "https://www.bundeswehr.de/service/rss/de/517054/feed", "DE", "verteidigung"));
        l.add(new Feed(GNEWS, "Bundeswehr", gnews("Bundeswehr OR Verteidigungspolitik OR Sanitätsdienst when:2d"), "DE", "verteidigung"));
        // Wissenschaft / Technik
        l.add(new Feed("Spektrum.de", null, "https://www.spektrum.de/alias/rss/spektrum-de-rss-feed/996406", "DE", "wissen"));
        l.add(new Feed("scinexx", null, "https://www.scinexx.de/feed/", "DE", "wissen"));
        l.add(new Feed("heise online", null, "https://www.heise.de/rss/heise-atom.xml", "DE", "technik"));
        l.add(new Feed("Golem.de", null, "https://rss.golem.de/rss.php?feed=ATOM1.0", "DE", "technik"));
        // Gaming
        l.add(new Feed("GameStar", null, "https://www.gamestar.de/news/rss/news.rss", "DE", "gaming"));
        l.add(new Feed("GamePro", null, "https://www.gamepro.de/rss/gamepro.rss", "DE", "gaming"));
        l.add(new Feed("PC Games", null, "https://www.pcgames.de/feed.cfm?menu_alias=home", "DE", "gaming"));
        l.add(new Feed("Eurogamer.de", null, "https://www.eurogamer.de/feed", "DE", "gaming"));
        l.add(new Feed("IGN Deutschland", null, "https://de.ign.com/feed.xml", "DE", "gaming"));
        l.add(new Feed("4Players", null, "https://www.4players.de/feed", "DE", "gaming"));
        // Auffüllen: Sport, Kultur
        l.add(new Feed("Sportschau", null, "https://www.sportschau.de/index~rss2.xml", "DE", "sport"));
        l.add(new Feed("kicker", null, "https://newsfeed.kicker.de/news/aktuell", "DE", "sport"));
        l.add(new Feed("kicker", "Bundesliga", "https://newsfeed.kicker.de/news/bundesliga", "DE", "sport"));
        l.add(new Feed("kicker", "2. Bundesliga", "https://newsfeed.kicker.de/news/2-bundesliga", "DE", "sport"));
        l.add(new Feed("Deutschlandfunk Kultur", null, "https://www.deutschlandfunkkultur.de/kulturnachrichten-100.rss", "DE", "kultur"));
        // --- International ---
        l.add(new Feed("tagesschau", "Ausland", "https://www.tagesschau.de/ausland/index~rss2.xml", "INT", null));
        l.add(new Feed("tagesschau", "Amerika", "https://www.tagesschau.de/ausland/amerika/index~rss2.xml", "INT", "usa"));
        l.add(new Feed("tagesschau", "Europa", "https://www.tagesschau.de/ausland/europa/index~rss2.xml", "INT", "europa"));
        l.add(new Feed("tagesschau", "Asien / Nahost", "https://www.tagesschau.de/ausland/asien/index~rss2.xml", "INT", null));
        l.add(new Feed("SPIEGEL", "Ausland", "https://www.spiegel.de/ausland/index.rss", "INT", null));
        l.add(new Feed("ZEIT ONLINE", "Ausland", "https://newsfeed.zeit.de/politik/ausland/index", "INT", null));
        l.add(new Feed("FAZ", "Ausland", "https://www.faz.net/rss/aktuell/politik/ausland/", "INT", null));
        l.add(new Feed("WELT", "Ausland", "https://www.welt.de/feeds/section/politik/ausland.rss", "INT", null));
        l.add(new Feed("Euronews", null, "https://de.euronews.com/rss", "INT", null));
        l.add(new Feed("BBC News", "World", "https://feeds.bbci.co.uk/news/world/rss.xml", "INT", null));
        l.add(new Feed("BBC News", "Middle East", "https://feeds.bbci.co.uk/news/world/middle_east/rss.xml", "INT", "nahost"));
        l.add(new Feed("BBC News", "US & Canada", "https://feeds.bbci.co.uk/news/world/us_and_canada/rss.xml", "INT", "usa"));
        l.add(new Feed("BBC News", "Science", "https://feeds.bbci.co.uk/news/science_and_environment/rss.xml", "INT", "wissen"));
        l.add(new Feed("The Guardian", "World", "https://www.theguardian.com/world/rss", "INT", null));
        l.add(new Feed("The Guardian", "US", "https://www.theguardian.com/us-news/rss", "INT", "usa"));
        l.add(new Feed("NPR", "News", "https://feeds.npr.org/1001/rss.xml", "INT", "usa"));
        l.add(new Feed("NPR", "Politics", "https://feeds.npr.org/1014/rss.xml", "INT", "usa"));
        l.add(new Feed("POLITICO", "US", "https://rss.politico.com/politics-news.xml", "INT", "usa"));
        l.add(new Feed("POLITICO Europe", null, "https://www.politico.eu/feed/", "INT", "europa"));
        l.add(new Feed("New York Times", "World", "https://rss.nytimes.com/services/xml/rss/nyt/World.xml", "INT", null));
        l.add(new Feed("Al Jazeera", null, "https://www.aljazeera.com/xml/rss/all.xml", "INT", null));
        l.add(new Feed("Times of Israel", null, "https://www.timesofisrael.com/feed/", "INT", "israel"));
        l.add(new Feed("Jerusalem Post", null, "https://www.jpost.com/rss/rssfeedsfrontpage.aspx", "INT", "israel"));
        l.add(new Feed("Jüdische Allgemeine", null, "https://www.juedische-allgemeine.de/feed/", "INT", "israel"));
        l.add(new Feed("France 24", null, "https://www.france24.com/en/rss", "INT", null));
        l.add(new Feed("Defense News", null, "https://www.defensenews.com/arc/outboundfeeds/rss/?outputType=xml", "INT", "verteidigung"));
        l.add(new Feed("Breaking Defense", null, "https://breakingdefense.com/feed/", "INT", "verteidigung"));
        l.add(new Feed("Nature", null, "https://www.nature.com/nature.rss", "INT", "wissen"));
        l.add(new Feed("ScienceDaily", null, "https://www.sciencedaily.com/rss/all.xml", "INT", "wissen"));
        l.add(new Feed("Phys.org", null, "https://phys.org/rss-feed/", "INT", "wissen"));
        l.add(new Feed("Eurogamer", "international", "https://www.eurogamer.net/feed", "INT", "gaming"));
        l.add(new Feed("PC Gamer", null, "https://www.pcgamer.com/rss/", "INT", "gaming"));
        return l;
    }
}
