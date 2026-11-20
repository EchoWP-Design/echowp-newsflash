package de.echowp.newsflash;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Vereins-Feeds von kicker.de: newsfeed.kicker.de/team/<vereinskürzel>. */
public final class Kicker {
    private Kicker() {}

    public static final String BASE = "https://newsfeed.kicker.de/team/";

    /** Bekannte kicker-Kürzel; Schlüssel ist ein Namensbestandteil (klein geschrieben). */
    private static final String[][] KNOWN = {
            {"bayern", "fc-bayern-muenchen"}, {"dortmund", "borussia-dortmund"}, {"leverkusen", "bayer-04-leverkusen"},
            {"leipzig", "rb-leipzig"}, {"stuttgart", "vfb-stuttgart"}, {"frankfurt", "eintracht-frankfurt"},
            {"freiburg", "sc-freiburg"}, {"hoffenheim", "tsg-hoffenheim"}, {"hoffenheim", "1899-hoffenheim"},
            {"mönchengladbach", "borussia-mgladbach"}, {"mönchengladbach", "bor-moenchengladbach"},
            {"wolfsburg", "vfl-wolfsburg"}, {"bremen", "werder-bremen"}, {"mainz", "1-fsv-mainz-05"},
            {"augsburg", "fc-augsburg"}, {"union", "1-fc-union-berlin"}, {"köln", "1-fc-koeln"},
            {"heidenheim", "1-fc-heidenheim-1846"}, {"pauli", "fc-st-pauli"}, {"hamburg", "hamburger-sv"},
            {"schalke", "fc-schalke-04"}, {"bochum", "vfl-bochum"}, {"bochum", "vfl-bochum-1848"},
            {"nürnberg", "1-fc-nuernberg"}, {"kaiserslautern", "1-fc-kaiserslautern"},
            {"düsseldorf", "fortuna-duesseldorf"}, {"hertha", "hertha-bsc"}, {"hannover", "hannover-96"},
            {"karlsruhe", "karlsruher-sc"}, {"darmstadt", "sv-darmstadt-98"}, {"paderborn", "sc-paderborn-07"},
            {"fürth", "spvgg-greuther-fuerth"}, {"magdeburg", "1-fc-magdeburg"}, {"elversberg", "sv-elversberg"},
            {"braunschweig", "eintracht-braunschweig"}, {"münster", "preussen-muenster"},
            {"bielefeld", "arminia-bielefeld"}, {"kiel", "holstein-kiel"}, {"dresden", "dynamo-dresden"},
            {"ulm", "ssv-ulm-1846"}, {"regensburg", "jahn-regensburg"}, {"osnabrück", "vfl-osnabrueck"}};

    static String slug(String s) {
        String t = s.toLowerCase(Locale.GERMANY).replace("ä", "ae").replace("ö", "oe").replace("ü", "ue")
                .replace("ß", "ss").replace(".", "");
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return t.replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }

    /** Mögliche kicker-Kürzel in sinnvoller Reihenfolge (bekannte zuerst, dann aus dem Namen gebildete). */
    public static List<String> candidates(String name) {
        Set<String> c = new LinkedHashSet<String>();
        String low = name.toLowerCase(Locale.GERMANY);
        for (String[] k : KNOWN) if (low.contains(k[0])) c.add(k[1]);
        String base = slug(name);
        String noNum = base.replaceAll("-\\d{2,4}$", "");
        String core = slug(ClubsView.searchName(name));
        c.add(base);
        c.add(noNum);
        if (!base.startsWith("1-")) c.add("1-" + base);
        c.add(core);
        c.add("fc-" + core);
        c.add("1-fc-" + core);
        c.remove("");
        List<String> out = new ArrayList<String>(c);
        return out.size() > 8 ? out.subList(0, 8) : out;
    }

    /** Erstes Kürzel, dessen Feed Meldungen zum Verein enthält; null, wenn keines passt. */
    public static String resolve(String name) {
        String[] keys = ClubsView.searchName(name).toLowerCase(Locale.GERMANY).split("\\s+");
        for (String s : candidates(name)) {
            try {
                FeedParser.Result r = Fetcher.download(BASE + s);
                if (r.isEmpty()) continue;
                for (FeedParser.Item it : r) {
                    String t = (Text.plain(it.title) + " " + Text.plain(it.description)).toLowerCase(Locale.GERMANY);
                    for (String k : keys) if (k.length() >= 4 && t.contains(k)) return BASE + s;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
