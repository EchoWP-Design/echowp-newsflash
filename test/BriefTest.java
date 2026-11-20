import de.echowp.newsflash.*;
import java.util.*;
public class BriefTest {
    public static void main(String[] x) throws Exception {
        String json = "{\"latitude\":48.94,\"longitude\":8.84,\"timezone\":\"Europe/Berlin\",\"current\":{\"time\":\"2026-11-11T06:00\",\"interval\":900,\"temperature_2m\":-2.4,\"apparent_temperature\":-6.1,\"weather_code\":45,\"wind_speed_10m\":8.3},\"daily\":{\"time\":[\"2026-11-11\"],\"weather_code\":[61],\"temperature_2m_max\":[6.7],\"temperature_2m_min\":[-3.2],\"precipitation_probability_max\":[65],\"precipitation_sum\":[1.8]}}";
        Weather.Report r = Weather.parse(json, "Mühlacker");
        System.out.println(r.ok + " | " + Weather.speak(r));
        System.out.println(Weather.line(r));
        System.out.println(Weather.speak(Weather.parse("kaputt", "Dornstadt")));
        if (!r.ok || !Weather.speak(r).contains("minus 2 Grad") || !Weather.speak(r).contains("minus 3 bis 7 Grad")) throw new RuntimeException("Wettertext falsch");
        long now = new GregorianCalendar(2026, Calendar.NOVEMBER, 11, 6, 0).getTimeInMillis();
        final Ranker.Weights W = new Ranker.Weights() { public double topic(String id) { return Topics.baseWeight(id); } public double source(String s) { return 1; } };
        List<Article> l = new ArrayList<Article>();
        String[][] d = { {"Bundeswehr verlegt Sanitätskräfte nach Litauen","verteidigung","-3"}, {"Bundeswehr verlegt weitere Sanitätskräfte nach Litauen","verteidigung","-4"},
          {"Pistorius kündigt neues Wehrdienstmodell im Bundestag an","verteidigung","-5"}, {"Dritte Verteidigungsmeldung über Panzerlieferung Verzögerung","verteidigung","-2"},
          {"Trump unterzeichnet Haushaltsgesetz nach langem Streit","usa","-6"}, {"Krankenhausreform: Länder fordern Nachbesserungen im Bundesrat","gesundheit","-7"},
          {"Fußball: Stuttgart siegt spät in der Champions League","sport","-7.5"}, {"Meldung vom Vorabend vor der Nacht zur Rente","innen","-10"}, {"Nintendo zeigt neues Zelda","gaming","-1"} };
        int i = 0;
        for (String[] s : d) { Article a = new Article(); a.id = "a" + i; a.title = s[0]; a.topics = s[1]; a.source = "Quelle" + (i++); a.link = "https://x/" + i; a.published = now + (long) (Double.parseDouble(s[2]) * 3600000L); l.add(a); }
        List<Article> top = Briefing.topHeadlines(l, W, now);
        for (Article a : top) System.out.println("  " + a.topics + " | " + a.title + (a.dupCount > 0 ? "  (+" + a.dupCount + ")" : ""));
        boolean ok = top.size() == 5 && top.get(0).title.startsWith("Bundeswehr verlegt Sanitätskräfte");
        for (Article a : top) if (a.title.contains("Vorabend") || a.title.contains("Fußball") || a.title.contains("Dritte")) ok = false;
        java.lang.reflect.Method m = Briefing.class.getDeclaredMethod("nextTrigger", long.class); m.setAccessible(true);
        long t1 = (Long) m.invoke(null, new GregorianCalendar(2026, Calendar.NOVEMBER, 10, 21, 0).getTimeInMillis());
        long t2 = (Long) m.invoke(null, new GregorianCalendar(2026, Calendar.NOVEMBER, 11, 5, 30).getTimeInMillis());
        long t3 = (Long) m.invoke(null, now);
        ok &= t1 == now && t2 == now && t3 == now + 86400000L;
        System.out.println(ok ? "BRIEFING-TESTS BESTANDEN" : "BRIEFING-TESTS FEHLGESCHLAGEN");
        System.exit(ok ? 0 : 1);
    }
}
class SlowTest { public static void main(String[] x) {
  long now = System.currentTimeMillis();
  de.echowp.newsflash.Feed f = new de.echowp.newsflash.Feed("JSOM", null, "u", "INT", "notfallmed");
  de.echowp.newsflash.FeedParser.Item i = new de.echowp.newsflash.FeedParser.Item(); i.title = "Whole blood at point of injury: a case series"; i.link = "https://j/1";
  i.date = new java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", java.util.Locale.US).format(new java.util.Date(now - 12L*86400000L));
  de.echowp.newsflash.Article a = de.echowp.newsflash.FetcherAccess.convert(f, i, now);
  de.echowp.newsflash.Feed g = new de.echowp.newsflash.Feed("ntv", null, "u", "DE", null);
  boolean ok = a != null && a.topicList()[0].equals("notfallmed") && de.echowp.newsflash.FetcherAccess.convert(g, i, now) == null;
  String[] t = {"Notarzt reanimiert Radfahrer nach Unfall", "TCCC guidelines update on tourniquet conversion", "Bundeswehr übt Verwundetenversorgung mit Rettungshubschrauber", "Prolonged field care: lessons from Ukraine"};
  for (String s : t) { String r = de.echowp.newsflash.Topics.classify(s, "", null); System.out.println("  " + r + " <- " + s); ok &= ("," + r + ",").contains(",notfallmed,"); }
  ok &= !("," + de.echowp.newsflash.Topics.classify("Bayern gewinnt Pokalspiel in München", "", null) + ",").contains(",notfallmed,");
  System.out.println(ok ? "FACHQUELLEN-TEST BESTANDEN" : "FACHQUELLEN-TEST FEHLGESCHLAGEN"); System.exit(ok ? 0 : 1); } }
