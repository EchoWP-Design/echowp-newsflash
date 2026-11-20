package de.echowp.newsflash;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Sportdaten über die öffentlich erreichbare (inoffizielle, undokumentierte) JSON-Schnittstelle von ESPN:
 * Vereinslisten, Tabellen, Spielpläne und Live-Ergebnisse. Ohne Konto und Schlüssel.
 */
public final class Sports {
    private Sports() {}

    static final String SITE = "https://site.api.espn.com/apis/site/v2/sports/";
    static final String STANDINGS = "https://site.api.espn.com/apis/v2/sports/";

    public static class League {
        public final String key, label, sport, espn;
        /** Wettbewerbe, in denen Vereine dieser Liga spielen können (Liga, Pokal, Europa, Testspiele). */
        public final String[] comps;
        public final boolean soccer;

        League(String key, String label, String sport, String espn, String... comps) {
            this.key = key;
            this.label = label;
            this.sport = sport;
            this.espn = espn;
            this.comps = comps;
            this.soccer = sport.equals("soccer");
        }
    }

    static final String[] SOCCER_COMPS = {"ger.dfb_pokal", "uefa.champions", "uefa.europa", "uefa.europa.conf",
            "ger.super_cup", "ger.playoff.relegation", "club.friendly"};

    public static final League[] LEAGUES = {
            new League("bl1", "Bundesliga", "soccer", "ger.1", concat("ger.1", SOCCER_COMPS)),
            new League("bl2", "2. Bundesliga", "soccer", "ger.2", concat("ger.2", SOCCER_COMPS)),
            new League("nfl", "NFL", "football", "nfl", "nfl"),
            new League("nhl", "NHL", "hockey", "nhl", "nhl"),
            new League("mlb", "MLB", "baseball", "mlb", "mlb")};

    private static String[] concat(String first, String[] rest) {
        String[] out = new String[rest.length + 1];
        out[0] = first;
        System.arraycopy(rest, 0, out, 1, rest.length);
        return out;
    }

    public static String compLabel(String comp) {
        if (comp == null) return "";
        if (comp.equals("ger.1")) return "Bundesliga";
        if (comp.equals("ger.2")) return "2. Bundesliga";
        if (comp.equals("ger.dfb_pokal")) return "DFB-Pokal";
        if (comp.equals("uefa.champions")) return "Champions League";
        if (comp.equals("uefa.europa")) return "Europa League";
        if (comp.equals("uefa.europa.conf")) return "Conference League";
        if (comp.equals("ger.super_cup")) return "Supercup";
        if (comp.equals("ger.playoff.relegation")) return "Relegation";
        if (comp.equals("club.friendly")) return "Testspiel";
        return comp.toUpperCase(Locale.ROOT);
    }

    public static class Team {
        public String id, name, shortName, abbr;
    }

    public static class Game {
        public String id, comp, label, state = "pre", detail = "", homeId, homeName, awayId, awayName;
        public String homeScore = "", awayScore = "";
        public long date;
        public int seasonType;

        public boolean live() {
            return "in".equals(state);
        }

        public boolean done() {
            return "post".equals(state);
        }

        public boolean involves(String teamId) {
            return teamId != null && (teamId.equals(homeId) || teamId.equals(awayId));
        }
    }

    public static class Standing {
        public boolean ok;
        public int pos, played;
        public String group = "", record = "";
        public double points, diff;
        public boolean hasPoints;
    }

    // ---------------- Netzwerk ----------------

    static String get(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        try {
            c.setConnectTimeout(8000);
            c.setReadTimeout(12000);
            c.setRequestProperty("User-Agent", Fetcher.UA);
            c.setRequestProperty("Accept", "application/json");
            int code = c.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream(64 * 1024);
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return bo.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    public static List<Team> teams(League l) throws Exception {
        return parseTeams(get(SITE + l.sport + "/" + l.espn + "/teams?limit=200"));
    }

    public static Standing standing(League l, String teamId) throws Exception {
        return parseStanding(get(STANDINGS + l.sport + "/" + l.espn + "/standings"), teamId);
    }

    /** Aktueller Spieltag bzw. aktuelle Woche der Liga (für den Live-Ergebnisdienst). */
    public static List<Game> matchday(League l) throws Exception {
        return parseEvents(get(SITE + l.sport + "/" + l.espn + "/scoreboard?limit=100"), l.espn);
    }

    public static List<Game> scoreboard(League l, String comp, long from, long to) throws Exception {
        return parseEvents(get(SITE + l.sport + "/" + comp + "/scoreboard?limit=300&dates="
                + ymd(from) + "-" + ymd(to)), comp);
    }

    static String ymd(long t) {
        SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(new Date(t));
    }

    /**
     * Alle Spiele eines Vereins in allen Wettbewerben: Spielplan der Liga (inkl. Playoffs) plus
     * Ergebnislisten von Pokal, Europapokal, Relegation und Testspielen im Zeitraum ±28 Tage.
     */
    public static List<Game> teamGames(League l, String teamId, long now) {
        Map<String, Game> byId = new LinkedHashMap<String, Game>();
        String base = SITE + l.sport + "/" + l.espn + "/teams/" + teamId + "/schedule";
        String[] variants = l.soccer ? new String[]{base} : new String[]{base, base + "?seasontype=3"};
        for (String u : variants) {
            try {
                for (Game g : parseEvents(get(u), l.espn)) if (g.involves(teamId)) byId.put(g.id, g);
            } catch (Throwable ignored) {
            }
        }
        if (l.soccer) {
            long from = now - 28L * 86400000L, to = now + 28L * 86400000L;
            for (String comp : l.comps) {
                try {
                    // Ergebnisse aus dem Wettbewerb haben Vorrang (korrekte Wettbewerbsbezeichnung)
                    for (Game g : scoreboard(l, comp, from, to)) if (g.involves(teamId)) byId.put(g.id, g);
                } catch (Throwable ignored) {
                    // Wettbewerb läuft gerade nicht oder ist nicht verfügbar
                }
            }
        }
        List<Game> out = new ArrayList<Game>(byId.values());
        Collections.sort(out, new Comparator<Game>() {
            public int compare(Game a, Game b) {
                return a.date == b.date ? 0 : (a.date < b.date ? -1 : 1);
            }
        });
        return out;
    }

    // ---------------- Auswertung ----------------

    public static List<Team> parseTeams(String json) throws Exception {
        List<Team> out = new ArrayList<Team>();
        JSONObject o = new JSONObject(json);
        JSONArray sports = o.getJSONArray("sports");
        for (int i = 0; i < sports.length(); i++) {
            JSONArray leagues = sports.getJSONObject(i).optJSONArray("leagues");
            if (leagues == null) continue;
            for (int j = 0; j < leagues.length(); j++) {
                JSONArray ts = leagues.getJSONObject(j).optJSONArray("teams");
                if (ts == null) continue;
                for (int k = 0; k < ts.length(); k++) {
                    JSONObject t = ts.getJSONObject(k).optJSONObject("team");
                    if (t == null) t = ts.getJSONObject(k);
                    Team team = new Team();
                    team.id = t.optString("id");
                    team.name = germanName(t.optString("displayName", t.optString("name")));
                    team.shortName = germanName(t.optString("shortDisplayName", team.name));
                    team.abbr = t.optString("abbreviation");
                    if (!team.id.isEmpty() && !team.name.isEmpty()) out.add(team);
                }
            }
        }
        Collections.sort(out, new Comparator<Team>() {
            public int compare(Team a, Team b) {
                return a.name.compareToIgnoreCase(b.name);
            }
        });
        return out;
    }

    public static List<Game> parseEvents(String json, String comp) throws Exception {
        List<Game> out = new ArrayList<Game>();
        JSONObject o = new JSONObject(json);
        JSONArray evs = o.optJSONArray("events");
        if (evs == null) return out;
        for (int i = 0; i < evs.length(); i++) {
            try {
                Game g = parseEvent(evs.getJSONObject(i), comp);
                if (g != null) out.add(g);
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    static Game parseEvent(JSONObject e, String comp) throws Exception {
        JSONArray comps = e.optJSONArray("competitions");
        if (comps == null || comps.length() == 0) return null;
        JSONObject c = comps.getJSONObject(0);
        JSONArray cs = c.optJSONArray("competitors");
        if (cs == null || cs.length() < 2) return null;
        Game g = new Game();
        g.id = e.optString("id");
        g.comp = comp;
        g.label = compLabel(comp);
        g.date = FeedParser.parseDate(e.optString("date", c.optString("date")));
        JSONObject st = e.optJSONObject("status");
        if (st == null) st = c.optJSONObject("status");
        if (st != null) {
            JSONObject ty = st.optJSONObject("type");
            if (ty != null) {
                g.state = ty.optString("state", "pre");
                g.detail = statusText(ty.optString("name"), ty.optString("shortDetail", ty.optString("detail")));
            }
        }
        JSONObject season = e.optJSONObject("seasonType");
        if (season != null) g.seasonType = season.optInt("type", season.optInt("id", 0));
        if (g.seasonType == 0 && e.optJSONObject("season") != null) g.seasonType = e.getJSONObject("season").optInt("type", 0);
        for (int i = 0; i < cs.length(); i++) {
            JSONObject t = cs.getJSONObject(i);
            JSONObject team = t.optJSONObject("team");
            String id = team != null ? team.optString("id", t.optString("id")) : t.optString("id");
            String name = team != null ? germanName(team.optString("shortDisplayName", team.optString("displayName"))) : "";
            String score = score(t.opt("score"));
            if ("home".equals(t.optString("homeAway")) || (i == 0 && g.homeId == null && !"away".equals(t.optString("homeAway")))) {
                g.homeId = id;
                g.homeName = name;
                g.homeScore = score;
            } else {
                g.awayId = id;
                g.awayName = name;
                g.awayScore = score;
            }
        }
        return g;
    }

    static String score(Object s) {
        if (s == null || s == JSONObject.NULL) return "";
        if (s instanceof JSONObject) {
            JSONObject o = (JSONObject) s;
            String d = o.optString("displayValue", "");
            if (!d.isEmpty()) return d;
            double v = o.optDouble("value", Double.NaN);
            return Double.isNaN(v) ? "" : String.valueOf((long) v);
        }
        return String.valueOf(s);
    }

    /** Statusangaben auf Deutsch. */
    static String statusText(String name, String shortDetail) {
        String n = name == null ? "" : name;
        String d = shortDetail == null ? "" : shortDetail.trim();
        if (n.contains("POSTPONED")) return "verschoben";
        if (n.contains("CANCELED") || n.contains("CANCELLED")) return "abgesagt";
        if (n.contains("SUSPENDED")) return "unterbrochen";
        if (n.contains("HALFTIME") || d.equals("HT")) return "Halbzeit";
        if (d.equals("FT") || d.equals("Final") || d.equals("FT-90")) return "Ende";
        if (d.equals("AET")) return "Ende n. V.";
        if (d.startsWith("FT-Pens") || d.equals("Pens")) return "Ende n. E.";
        if (d.equals("Final/OT")) return "Ende n. V.";
        if (d.equals("Final/SO")) return "Ende n. P.";
        if (d.startsWith("Final/")) return "Ende (" + d.substring(6) + ")";
        return d;
    }

    public static Standing parseStanding(String json, String teamId) throws Exception {
        Standing s = new Standing();
        List<JSONObject> groups = new ArrayList<JSONObject>();
        collectGroups(new JSONObject(json), groups);
        for (JSONObject grp : groups) {
            JSONArray entries = grp.getJSONObject("standings").getJSONArray("entries");
            List<Map<String, Double>> stats = new ArrayList<Map<String, Double>>();
            List<Map<String, String>> disp = new ArrayList<Map<String, String>>();
            int found = -1;
            for (int i = 0; i < entries.length(); i++) {
                JSONObject en = entries.getJSONObject(i);
                Map<String, Double> m = new HashMap<String, Double>();
                Map<String, String> dv = new HashMap<String, String>();
                JSONArray st = en.optJSONArray("stats");
                if (st != null) for (int k = 0; k < st.length(); k++) {
                    JSONObject x = st.getJSONObject(k);
                    String key = x.optString("name", x.optString("type"));
                    if (x.has("value") && !x.isNull("value")) m.put(key, x.optDouble("value"));
                    dv.put(key, x.optString("displayValue"));
                }
                stats.add(m);
                disp.add(dv);
                JSONObject t = en.optJSONObject("team");
                if (t != null && teamId.equals(t.optString("id"))) found = i;
            }
            if (found < 0) continue;
            Map<String, Double> m = stats.get(found);
            s.ok = true;
            s.group = grp.optString("name", "");
            s.pos = positive(m.get("rank"));
            if (s.pos == 0) s.pos = positive(m.get("playoffSeed"));
            if (s.pos == 0) s.pos = rankBy(stats, found);
            s.played = positive(m.get("gamesPlayed"));
            if (m.containsKey("points")) {
                s.points = m.get("points");
                s.hasPoints = true;
            }
            Double diff = m.get("pointDifferential");
            if (diff == null) diff = m.get("differential");
            s.diff = diff == null ? 0 : diff;
            int w = positive(m.get("wins")), lo = positive(m.get("losses")), ti = positive(m.get("ties"));
            int ot = positive(m.get("otLosses")) + positive(m.get("overtimeLosses"));
            s.record = w + "-" + lo + (ot > 0 ? "-" + ot : "") + (ti > 0 ? "-" + ti : "");
            String overall = disp.get(found).get("overall");
            if (overall != null && overall.matches("\\d+-\\d+(-\\d+)?")) s.record = overall;
            if (s.played == 0) s.played = w + lo + ti + ot;
            return s;
        }
        return s;
    }

    private static int positive(Double d) {
        return d == null || d.isNaN() || d < 0 ? 0 : (int) Math.round(d);
    }

    private static int rankBy(List<Map<String, Double>> stats, int idx) {
        String key = stats.get(idx).containsKey("points") ? "points" : "winPercent";
        Double mine = stats.get(idx).get(key);
        if (mine == null) return idx + 1;
        int better = 0;
        for (Map<String, Double> m : stats) {
            Double v = m.get(key);
            if (v != null && v > mine) better++;
        }
        return better + 1;
    }

    private static void collectGroups(JSONObject o, List<JSONObject> out) {
        JSONObject st = o.optJSONObject("standings");
        if (st != null && st.optJSONArray("entries") != null) out.add(o);
        JSONArray ch = o.optJSONArray("children");
        if (ch != null) for (int i = 0; i < ch.length(); i++) {
            JSONObject c = ch.optJSONObject(i);
            if (c != null) collectGroups(c, out);
        }
    }

    /** Englische ESPN-Schreibweisen deutscher Vereine eindeutschen. */
    public static String germanName(String n) {
        if (n == null) return "";
        String[][] r = {{"Bayern Munich", "FC Bayern München"}, {"Munich", "München"}, {"Cologne", "Köln"},
                {"Nuremberg", "Nürnberg"}, {"Hanover", "Hannover"}, {"Dusseldorf", "Düsseldorf"},
                {"Monchengladbach", "Mönchengladbach"}, {"Furth", "Fürth"}, {"Koln", "Köln"},
                {"Munster", "Münster"}, {"Braunschweig", "Braunschweig"}, {"Saarbrucken", "Saarbrücken"}};
        for (String[] p : r) n = n.replace(p[0], p[1]);
        return n;
    }

    // ---------------- Anzeige ----------------

    public static String when(long t, long now) {
        Date d = new Date(t);
        SimpleDateFormat day = new SimpleDateFormat("yyyyMMdd", Locale.GERMANY);
        String time = new SimpleDateFormat("HH:mm", Locale.GERMANY).format(d);
        if (day.format(d).equals(day.format(new Date(now)))) return "Heute " + time;
        if (day.format(d).equals(day.format(new Date(now + 86400000L)))) return "Morgen " + time;
        if (day.format(d).equals(day.format(new Date(now - 86400000L)))) return "Gestern " + time;
        return new SimpleDateFormat("EE, dd.MM. HH:mm", Locale.GERMANY).format(d);
    }

    public static String line(Game g) {
        boolean scored = (g.live() || g.done()) && !g.homeScore.isEmpty();
        return g.homeName + (scored ? "  " + g.homeScore + " : " + g.awayScore + "  " : "  –  ") + g.awayName;
    }

    public static String standingText(League l, Standing s) {
        if (s == null || !s.ok) return "Tabelle: nicht verfügbar";
        StringBuilder sb = new StringBuilder("Platz ").append(s.pos);
        if (!l.soccer && !s.group.isEmpty()) sb.append(" in ").append(s.group);
        if (l.soccer) {
            if (s.played > 0) sb.append(" · ").append(s.played).append(" Spiele");
            if (s.hasPoints) sb.append(" · ").append((long) s.points).append(" Pkt.");
            long d = Math.round(s.diff);
            sb.append(" · Tordiff. ").append(d > 0 ? "+" + d : String.valueOf(d));
        } else {
            sb.append(" · Bilanz ").append(s.record);
            if (l.key.equals("nhl") && s.hasPoints) sb.append(" · ").append((long) s.points).append(" Pkt.");
        }
        return sb.toString();
    }
}
