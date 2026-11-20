package de.echowp.newsflash;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Themen und Schlagwort-Zuordnung.
 * Schlagwort-Syntax: "wort" = Wortanfang, "=wort" = ganzes Wort, "*wort" = irgendwo im Text.
 */
public final class Topics {
    private Topics() {}

    public static final String[] IDS = {
            "region", "notfallmed", "gesundheit", "aussen", "verteidigung", "innen", "usa", "israel", "nahost", "gaming", "wissen",
            "europa", "wirtschaft", "technik", "klima", "sport", "kultur", "panorama"};
    private static final String[] LABELS = {
            "Meine Region", "Notfall- & Einsatzmedizin", "Gesundheitspolitik", "Außenpolitik", "Verteidigung", "Innenpolitik", "Amerika", "Israel",
            "Naher Osten", "Gaming", "Naturwissenschaften",
            "Europa & Ukraine", "Wirtschaft", "Technik", "Klima & Umwelt", "Sport", "Kultur", "Panorama"};
    /** Die ersten elf Themen sind die Schwerpunkte mit hoher Startgewichtung. */
    public static final int FOCUS_COUNT = 11;
    /** Thema mit langsam erscheinenden Fachquellen: längere Aufbewahrung, langsameres Veralten. */
    public static final String SLOW = "notfallmed";
    public static final double FOCUS_WEIGHT = 3.0, BASE_WEIGHT = 1.0;

    private static final Map<String, String[]> KW = new LinkedHashMap<String, String[]>();

    static {
        KW.put("notfallmed", new String[]{"notfallmedizin", "rettungsdienst", "notfallsanitäter", "notarzt",
                "notärzt", "*reanimation", "polytrauma", "schockraum", "präklini", "=tccc", "=tecc", "=tc3",
                "tourniquet", "taktische medizin", "taktischen medizin", "taktische verwundetenversorgung",
                "einsatzmedizin", "wehrmedizin", "combat medic", "combat casualty", "casualty care",
                "prolonged field care", "prolonged casualty care", "damage control", "hemorrhage",
                "haemorrhage", "blutungskontrolle", "atemwegsmanagement", "airway", "resuscitation",
                "prehospital", "pre-hospital", "paramedic", "=ems", "medevac", "casevac", "verwundet",
                "sanitätsdienst", "special operations medic", "special operations medicine", "=sof medic",
                "luftrettung", "rettungshubschrauber", "intensivtransport", "intubation", "=rsi",
                "whole blood", "vollblut", "triage", "=manv", "massenanfall", "tranexam", "ketamin",
                "emergency medicine", "emergency physician", "critical care", "trauma care", "traumaversorgung",
                "thoraxdrainage", "koniotomie", "cricothyro", "walking blood bank", "field hospital",
                "role 1", "role 2", "rettungswache", "leitstelle", "telenotarzt"});
        KW.put("gesundheit", new String[]{"gesundheit", "*krankenh", "*klinik", "krankenkasse", "*pflege",
                "warken", "lauterbach", "*arzt", "*ärzt", "patient", "medikament", "arznei", "*impf",
                "pandemie", "=rki", "=gkv", "=pkv", "notfallreform", "rettungsdienst", "notaufnahme",
                "apotheke", "=who", "kassenbeitr", "patientenakte", "notfallsanitäter", "intensivstation",
                "health", "hospital", "vaccine", "medicaid", "medicare", "=nhs", "epidemi", "infektion",
                "*medizin", "krebs", "organspende", "sterbehilfe", "palliativ"});
        KW.put("aussen", new String[]{"außenpoliti", "aussenpoliti", "außenminister", "diplomat",
                "botschafter", "=uno", "vereinte nationen", "vereinten nationen", "=un-sicherheitsrat",
                "sicherheitsrat", "sanktion", "*gipfel", "wadephul", "auswärtiges amt", "auswärtigen amt",
                "staatsbesuch", "foreign minister", "foreign policy", "diplomacy", "sanctions", "summit",
                "=g7", "=g20", "=brics", "friedensplan", "waffenruhe", "ceasefire", "peace talks",
                "völkerrecht", "united nations", "secretary of state", "handelsabkommen"});
        KW.put("verteidigung", new String[]{"bundeswehr", "verteidigung", "=nato", "rüstung", "wehrpflicht",
                "wehrdienst", "pistorius", "*soldat", "militär", "armee", "*panzer", "*drohne", "kampfjet",
                "luftwaffe", "=heer", "*rakete", "luftabwehr", "flugabwehr", "defense", "defence",
                "military", "=army", "missile", "troops", "pentagon", "airstrike", "luftangriff",
                "waffenlieferung", "*waffen", "sanitätsdienst", "truppen", "kriegsschiff", "fregatte",
                "=navy", "air force", "warfare", "manöver", "generalinspekteur", "aufrüstung", "taurus",
                "reservist", "zivilschutz", "bevölkerungsschutz"});
        KW.put("innen", new String[]{"bundesregierung", "bundestag", "bundesrat", "koalition", "merz",
                "kanzler", "=cdu", "=csu", "=spd", "=afd", "grüne", "=fdp", "=bsw", "linkspartei",
                "=linke", "landtag", "ministerpräsident", "innenminister", "dobrindt", "klingbeil",
                "migration", "*asyl", "verfassungsschutz", "bürgergeld", "*rente", "bundeshaushalt",
                "wahlkampf", "landtagswahl", "bundestagswahl", "kretschmann", "özdemir", "union",
                "bundespräsident", "steinmeier", "grundgesetz", "bundesverfassungsgericht",
                "gesetzentwurf", "kabinett", "schuldenbremse", "landesregierung", "abschiebung",
                "innenpolitik", "sozialstaat", "mindestlohn"});
        KW.put("usa", new String[]{"=usa", "=us", "=u.s", "amerika", "trump", "washington", "weißes haus",
                "weiße haus", "weißen haus", "white house", "us-kongress", "congress", "us-senat",
                "republikaner", "demokraten", "republican", "democrat", "biden", "=vance", "=fbi", "=cia",
                "kalifornien", "california", "texas", "new york", "midterm", "zwischenwahl",
                "supreme court", "us-präsident", "us-regierung", "us-", "florida", "american",
                "musk", "rubio", "hegseth", "kanada", "mexiko"});
        KW.put("israel", new String[]{"israel", "netanjahu", "netanyahu", "tel aviv", "jerusalem", "=idf",
                "knesset", "westjordanland", "west bank", "hamas", "gaza", "geisel", "hostage",
                "antisemit", "siedler", "settler"});
        KW.put("nahost", new String[]{"nahost", "naher osten", "nahen osten", "middle east", "=iran",
                "iranisch", "iranian", "teheran", "tehran", "syrien", "syria", "libanon", "lebanon",
                "hisbollah", "hezbollah", "huthi", "houthi", "jemen", "yemen", "saudi", "katar", "qatar",
                "=irak", "iraq", "gaza", "palästin", "palestin", "ägypten", "egypt", "golfstaat",
                "emirate", "türkei", "erdogan", "kurden", "jordanien", "mullah"});
        KW.put("gaming", new String[]{"gaming", "videospiel", "computerspiel", "playstation", "xbox",
                "nintendo", "switch 2", "=steam", "=ps5", "=ps6", "gamer", "e-sport", "esport", "=gta",
                "zelda", "ubisoft", "activision", "blizzard", "bethesda", "=valve", "gamescom",
                "rollenspiel", "shooter", "=dlc", "early access", "spielkonsole", "=rpg", "video game",
                "=game", "=games", "pc-spiel", "open-world", "multiplayer", "singleplayer", "=mmo",
                "steam deck", "spieleentwickler", "trailer", "gameplay", "=patch", "*spieletest",
                "fortnite", "minecraft", "call of duty", "battlefield", "elden ring", "pokémon"});
        KW.put("wissen", new String[]{"wissenschaft", "forscher", "forschung", "forschende", "studie",
                "*physik", "chemie", "*biolog", "astronom", "weltraum", "weltall", "=nasa", "=esa",
                "teleskop", "quanten", "evolution", "=dna", "genom", "archäolog", "fossil", "dinosaur",
                "planet", "galaxie", "galaxy", "schwarzes loch", "black hole", "=mars", "=mond",
                "science", "scientist", "researchers", "physics", "telescope", "nobelpreis", "teilchen",
                "=cern", "raumfahrt", "spacex", "raumsonde", "asteroid", "komet", "neurowissen",
                "mathemat", "kernfusion", "exoplanet", "molekül", "bakterien", "virus", "viren",
                "species", "astronaut", "universum", "geolog", "vulkan", "erdbeben"});
        KW.put("europa", new String[]{"=eu", "eu-", "europa", "europäisch", "brüssel", "ukrain", "russland",
                "russisch", "putin", "selenskyj", "zelensky", "kreml", "kremlin", "moskau", "moscow",
                "kiew", "kyiv", "frankreich", "macron", "großbritannien", "polen", "russia", "european",
                "starmer", "italien", "meloni", "ungarn", "orbán", "orban", "von der leyen"});
        KW.put("wirtschaft", new String[]{"wirtschaft", "konjunktur", "inflation", "=dax", "börse",
                "*aktie", "unternehmen", "*konzern", "insolvenz", "arbeitsmarkt", "*zoll", "*zölle",
                "=ezb", "zinsen", "export", "economy", "market", "tariff", "stocks", "*bank", "mercedes",
                "porsche", "bosch", "=zf", "automobil", "autobauer", "stellenabbau", "umsatz", "gewinn",
                "rezession", "arbeitslos", "tarif", "gewerkschaft", "ig metall", "verdi", "daimler",
                "=sap", "volkswagen", "=vw", "=bmw", "start-up", "mittelstand", "steuer"});
        KW.put("technik", new String[]{"=ki", "ki-", "künstliche intelligenz", "künstlicher intelligenz",
                "software", "smartphone", "apple", "google", "microsoft", "openai", "anthropic", "*chip",
                "halbleiter", "cyber", "hacker", "internet", "=app", "=ai", "=tech", "android", "iphone",
                "datenschutz", "digital", "nvidia", "roboter", "linux", "windows", "sicherheitslücke",
                "chatgpt", "rechenzentrum", "glasfaser", "mobilfunk", "=5g", "e-auto", "elektroauto",
                "tesla", "akku", "batterie"});
        KW.put("klima", new String[]{"klima", "umwelt", "wetter", "unwetter", "hochwasser", "hitze",
                "=co2", "energie", "windkraft", "windrad", "solar", "atomkraft", "climate", "emission",
                "naturschutz", "artensterben", "dürre", "waldbrand", "wildfire", "sturm", "hurrikan",
                "hurricane", "erderwärmung", "klimagipfel", "=cop31", "heizung", "wärmepumpe",
                "kohleausstieg", "strompreis", "gaspreis"});
        KW.put("sport", new String[]{"fußball", "bundesliga", "=vfb", "=ksc", "hoffenheim", "sc freiburg",
                "champions league", "=dfb", "trainer", "olympi", "formel 1", "tennis", "handball",
                "=wm", "=em", "*sport", "=nfl", "=nba", "football", "nationalmannschaft", "nagelsmann",
                "fc bayern", "dortmund", "=bvb", "eishockey", "basketball", "biathlon", "skispringen",
                "radsport", "leichtathletik", "premier league", "transfer", "heidenheim", "pokal"});
        KW.put("kultur", new String[]{"*film", "kino", "=serie", "musik", "konzert", "theater", "=buch",
                "literatur", "museum", "*kunst", "festival", "oscar", "netflix", "album", "schauspieler",
                "regisseur", "roman", "ausstellung", "oper", "=tv", "fernsehen", "streaming", "sänger",
                "band", "buchmesse", "berlinale"});
        KW.put("panorama", new String[]{"unfall", "polizei", "feuerwehr", "=brand", "prozess", "gericht",
                "urteil", "mord", "verbrechen", "promi", "royal", "festnahme", "vermisst", "überfall",
                "tödlich", "verletzt", "razzia", "staatsanwaltschaft", "evakuier", "explosion",
                "messerangriff", "betrug", "einbruch", "tierheim", "zoo"});
    }

    private static final String[] BW = {"baden-württemberg", "baden-wuerttemberg", "stuttgart",
            "karlsruhe", "mannheim", "freiburg", "heidelberg", "=ulm", "tübingen", "bodensee",
            "schwarzwald", "heilbronn", "pforzheim", "reutlingen", "konstanz", "ludwigsburg", "esslingen",
            "kretschmann", "südwesten", "schwäbisch", "badisch", "ravensburg", "friedrichshafen",
            "offenburg", "villingen", "sindelfingen", "böblingen", "göppingen", "aalen", "baden-baden",
            "landtag in stuttgart", "rhein-neckar", "ostalb", "hohenlohe", "oberschwaben", "=bw"};

    /** Mühlacker, Enzkreis, Bietigheim und direkte Umgebung. */
    private static final String[] LOCAL = {"mühlacker", "muehlacker", "enzkreis", "bietigheim",
            "bissingen", "pforzheim", "vaihingen", "maulbronn", "illingen", "ötisheim", "knittlingen",
            "wiernsheim", "niefern", "öschelbronn", "sachsenheim", "besigheim", "kreis ludwigsburg",
            "landkreis ludwigsburg", "dürrmenz", "lomersheim", "enzberg", "lienzingen", "sternenfels",
            "neuenbürg", "remchingen", "königsbach", "tamm", "ingersheim", "löchgau", "enztal"};

    public static boolean mentionsLocal(String title, String summary) {
        String t = ((title == null ? "" : title) + " " + (summary == null ? "" : summary))
                .toLowerCase(Locale.ROOT);
        for (String kw : LOCAL) if (hit(t, kw)) return true;
        return false;
    }

    public static String label(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return LABELS[i];
        return id;
    }

    public static boolean known(String id) {
        for (String s : IDS) if (s.equals(id)) return true;
        return false;
    }

    public static boolean isFocus(String id) {
        for (int i = 0; i < FOCUS_COUNT; i++) if (IDS[i].equals(id)) return true;
        return false;
    }

    public static double baseWeight(String id) {
        return isFocus(id) ? FOCUS_WEIGHT : BASE_WEIGHT;
    }

    static boolean hit(String text, String kw) {
        char c0 = kw.charAt(0);
        boolean whole = c0 == '=', any = c0 == '*';
        if (whole || any) kw = kw.substring(1);
        int idx = 0, n = text.length();
        while ((idx = text.indexOf(kw, idx)) >= 0) {
            int end = idx + kw.length();
            boolean startOk = any || idx == 0 || !Character.isLetterOrDigit(text.charAt(idx - 1));
            boolean endOk = !whole || end >= n || !Character.isLetterOrDigit(text.charAt(end));
            if (startOk && endOk) return true;
            idx = idx + 1;
        }
        return false;
    }

    /** Ordnet einem Artikel bis zu drei Themen zu (kommagetrennt, wichtigstes zuerst). */
    public static String classify(String title, String summary, String feedTopic) {
        String t = title == null ? "" : title.toLowerCase(Locale.ROOT);
        String s = summary == null ? "" : summary.toLowerCase(Locale.ROOT);
        final Map<String, Integer> score = new LinkedHashMap<String, Integer>();
        for (Map.Entry<String, String[]> e : KW.entrySet()) {
            int sc = 0;
            for (String kw : e.getValue()) {
                if (hit(t, kw)) sc += 2;
                else if (hit(s, kw)) sc += 1;
            }
            if (sc >= 2) score.put(e.getKey(), sc);
        }
        List<String> ids = new ArrayList<String>(score.keySet());
        Collections.sort(ids, new Comparator<String>() {
            public int compare(String a, String b) {
                return score.get(b) - score.get(a);
            }
        });
        List<String> out = new ArrayList<String>();
        if (feedTopic != null && !feedTopic.isEmpty() && known(feedTopic)) out.add(feedTopic);
        for (String id : ids) {
            if (out.size() >= 3) break;
            if (!out.contains(id)) out.add(id);
        }
        if (out.isEmpty()) out.add("panorama");
        StringBuilder sb = new StringBuilder();
        for (String id : out) {
            if (sb.length() > 0) sb.append(',');
            sb.append(id);
        }
        return sb.toString();
    }

    public static boolean mentionsBW(String title, String summary) {
        String t = ((title == null ? "" : title) + " " + (summary == null ? "" : summary))
                .toLowerCase(Locale.ROOT);
        for (String kw : BW) if (hit(t, kw)) return true;
        return false;
    }
}
