import de.echowp.newsflash.Sports;
import java.util.*;
public class SportsTest {
  static int fails = 0;
  static void check(String n, boolean ok) { System.out.println((ok ? "  ok   " : "  FAIL ") + n); if (!ok) fails++; }
  public static void main(String[] x) throws Exception {
    String teams = "{\"sports\":[{\"leagues\":[{\"teams\":[{\"team\":{\"id\":\"132\",\"displayName\":\"Bayern Munich\",\"shortDisplayName\":\"Bayern\",\"abbreviation\":\"MUN\"}},{\"team\":{\"id\":\"124\",\"displayName\":\"Borussia Dortmund\",\"shortDisplayName\":\"Dortmund\",\"abbreviation\":\"DOR\"}},{\"team\":{\"id\":\"122\",\"displayName\":\"FC Cologne\",\"shortDisplayName\":\"Cologne\"}}]}]}]}";
    List<Sports.Team> ts = Sports.parseTeams(teams);
    check("Vereinsliste: 3, sortiert, eingedeutscht (" + ts.get(0).name + ", " + ts.get(1).name + ", " + ts.get(2).name + ")", ts.size() == 3 && ts.get(0).name.equals("Borussia Dortmund") && ts.get(1).name.equals("FC Bayern München") && ts.get(2).name.equals("FC Köln"));
    // Scoreboard: Score als Text, Spiel läuft
    String sb = "{\"events\":[{\"id\":\"701\",\"date\":\"2026-11-10T19:45Z\",\"season\":{\"type\":1},\"status\":{\"type\":{\"name\":\"STATUS_IN_PROGRESS\",\"state\":\"in\",\"shortDetail\":\"67'\"}},\"competitions\":[{\"competitors\":[{\"homeAway\":\"home\",\"score\":\"2\",\"team\":{\"id\":\"132\",\"shortDisplayName\":\"Bayern\"}},{\"homeAway\":\"away\",\"score\":\"1\",\"team\":{\"id\":\"160\",\"shortDisplayName\":\"PSG\"}}]}]},"
      + "{\"id\":\"702\",\"date\":\"2026-11-10T19:45Z\",\"status\":{\"type\":{\"name\":\"STATUS_HALFTIME\",\"state\":\"in\",\"shortDetail\":\"HT\"}},\"competitions\":[{\"competitors\":[{\"homeAway\":\"away\",\"score\":\"0\",\"team\":{\"id\":\"5\",\"shortDisplayName\":\"Inter\"}},{\"homeAway\":\"home\",\"score\":\"0\",\"team\":{\"id\":\"6\",\"shortDisplayName\":\"Ajax\"}}]}]}]}";
    List<Sports.Game> g = Sports.parseEvents(sb, "uefa.champions");
    Sports.Game a = g.get(0);
    check("Live-Spiel: " + a.label + " · " + a.detail + " · " + Sports.line(a), a.live() && a.label.equals("Champions League") && Sports.line(a).equals("Bayern  2 : 1  PSG") && a.involves("132"));
    check("Heim/Auswärts nach homeAway, Halbzeit: " + Sports.line(g.get(1)) + " · " + g.get(1).detail, g.get(1).homeName.equals("Ajax") && g.get(1).detail.equals("Halbzeit"));
    // Team-Spielplan: Score als Objekt, beendet, Playoffs
    String sch = "{\"events\":[{\"id\":\"801\",\"date\":\"2026-11-08T14:30Z\",\"seasonType\":{\"type\":3},\"competitions\":[{\"status\":{\"type\":{\"name\":\"STATUS_FINAL\",\"state\":\"post\",\"completed\":true,\"shortDetail\":\"AET\"}},\"competitors\":[{\"homeAway\":\"home\",\"score\":{\"value\":3.0,\"displayValue\":\"3\"},\"team\":{\"id\":\"132\",\"shortDisplayName\":\"Bayern\"}},{\"homeAway\":\"away\",\"score\":{\"value\":2.0,\"displayValue\":\"2\"},\"team\":{\"id\":\"122\",\"shortDisplayName\":\"Cologne\"}}]}]},"
      + "{\"id\":\"802\",\"date\":\"2026-11-22T14:30Z\",\"competitions\":[{\"status\":{\"type\":{\"name\":\"STATUS_SCHEDULED\",\"state\":\"pre\",\"shortDetail\":\"11/22 - 3:30 PM\"}},\"competitors\":[{\"homeAway\":\"home\",\"team\":{\"id\":\"124\",\"shortDisplayName\":\"Dortmund\"}},{\"homeAway\":\"away\",\"team\":{\"id\":\"132\",\"shortDisplayName\":\"Bayern\"}}]}]}]}";
    g = Sports.parseEvents(sch, "ger.1");
    check("Beendet n. V., Score-Objekt, Köln eingedeutscht: " + Sports.line(g.get(0)) + " · " + g.get(0).detail, g.get(0).done() && Sports.line(g.get(0)).equals("Bayern  3 : 2  Köln") && g.get(0).detail.equals("Ende n. V.") && g.get(0).seasonType == 3);
    check("Kommendes Spiel ohne Ergebnis: " + Sports.line(g.get(1)), Sports.line(g.get(1)).equals("Dortmund  –  Bayern") && g.get(1).date == 1795357800000L);
    // Fußball-Tabelle
    String st = "{\"children\":[{\"name\":\"German Bundesliga\",\"standings\":{\"entries\":[{\"team\":{\"id\":\"124\"},\"stats\":[{\"name\":\"rank\",\"value\":1},{\"name\":\"gamesPlayed\",\"value\":10},{\"name\":\"points\",\"value\":25},{\"name\":\"pointDifferential\",\"value\":14}]},{\"team\":{\"id\":\"132\"},\"stats\":[{\"name\":\"rank\",\"value\":2},{\"name\":\"gamesPlayed\",\"value\":10},{\"name\":\"points\",\"value\":24},{\"name\":\"pointDifferential\",\"value\":19},{\"name\":\"wins\",\"value\":7},{\"name\":\"losses\",\"value\":0},{\"name\":\"ties\",\"value\":3}]}]}}]}";
    Sports.Standing s = Sports.parseStanding(st, "132");
    String txt = Sports.standingText(Sports.LEAGUES[0], s);
    check("Tabelle Fußball: " + txt, txt.equals("Platz 2 · 10 Spiele · 24 Pkt. · Tordiff. +19"));
    // NFL: Konferenzen, Platz über playoffSeed, Bilanz
    String nfl = "{\"children\":[{\"name\":\"American Football Conference\",\"standings\":{\"entries\":[{\"team\":{\"id\":\"12\"},\"stats\":[{\"name\":\"wins\",\"value\":8},{\"name\":\"losses\",\"value\":1},{\"name\":\"playoffSeed\",\"value\":1},{\"name\":\"overall\",\"displayValue\":\"8-1\"}]}]}},{\"name\":\"National Football Conference\",\"standings\":{\"entries\":[{\"team\":{\"id\":\"21\"},\"stats\":[{\"name\":\"wins\",\"value\":5},{\"name\":\"losses\",\"value\":4},{\"name\":\"ties\",\"value\":1},{\"name\":\"playoffSeed\",\"value\":7}]}]}}]}";
    txt = Sports.standingText(Sports.LEAGUES[2], Sports.parseStanding(nfl, "21"));
    check("Tabelle NFL: " + txt, txt.equals("Platz 7 in National Football Conference · Bilanz 5-4-1"));
    // NHL ohne Rang-Wert: Platz aus Punkten berechnet
    String nhl = "{\"children\":[{\"name\":\"Eastern Conference\",\"standings\":{\"entries\":[{\"team\":{\"id\":\"1\"},\"stats\":[{\"name\":\"points\",\"value\":30},{\"name\":\"wins\",\"value\":14},{\"name\":\"losses\",\"value\":4},{\"name\":\"otLosses\",\"value\":2}]},{\"team\":{\"id\":\"2\"},\"stats\":[{\"name\":\"points\",\"value\":24},{\"name\":\"wins\",\"value\":11},{\"name\":\"losses\",\"value\":7},{\"name\":\"otLosses\",\"value\":2}]},{\"team\":{\"id\":\"3\"},\"stats\":[{\"name\":\"points\",\"value\":27}]}]}}]}";
    txt = Sports.standingText(Sports.LEAGUES[3], Sports.parseStanding(nhl, "2"));
    check("Tabelle NHL (berechnet): " + txt, txt.equals("Platz 3 in Eastern Conference · Bilanz 11-7-2 · 24 Pkt."));
    check("Verein nicht in Tabelle", !Sports.parseStanding(nhl, "99").ok);
    check("Leere Antwort bricht nicht ab", Sports.parseEvents("{\"leagues\":[]}", "nfl").isEmpty());
    check("Wettbewerbe Bundesliga: " + Arrays.toString(Sports.LEAGUES[0].comps), Sports.LEAGUES[0].comps.length == 8);
    check("Suchname: " + de.echowp.newsflash.ClubsAccess.search("FC Bayern München") + " / " + de.echowp.newsflash.ClubsAccess.search("1. FC Heidenheim 1846") + " / " + de.echowp.newsflash.ClubsAccess.search("VfB Stuttgart") + " / " + de.echowp.newsflash.ClubsAccess.search("Kansas City Chiefs"),
      de.echowp.newsflash.ClubsAccess.search("FC Bayern München").equals("Bayern München") && de.echowp.newsflash.ClubsAccess.search("VfB Stuttgart").equals("Stuttgart") && de.echowp.newsflash.ClubsAccess.search("1. FC Heidenheim 1846").equals("Heidenheim") && de.echowp.newsflash.ClubsAccess.search("Kansas City Chiefs").equals("Kansas City Chiefs"));
    System.out.println(fails == 0 ? "SPORT-TESTS BESTANDEN" : fails + " SPORT-TEST(S) FEHLGESCHLAGEN");
    System.exit(fails == 0 ? 0 : 1);
  }
}
