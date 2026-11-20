import de.echowp.newsflash.*;
import java.util.*;
public class TransTest {
  static int fails = 0;
  static void check(String n, boolean ok) { System.out.println((ok ? "  ok   " : "  FAIL ") + n); if (!ok) fails++; }
  public static void main(String[] x) throws Exception {
    String[][] c = {{"Israel says it will expand operations in the north after talks stall","1"},
      {"Pistorius kündigt neues Wehrdienstmodell im Bundestag an","0"},
      {"Trump signs spending bill as shutdown deadline looms","1"},
      {"Bayern gewinnt 3:1 gegen Dortmund","0"},
      {"Netanjahu: Gespräche über Waffenruhe gehen weiter","0"},
      {"إسرائيل تعلن توسيع العمليات","1"},
      {"TCCC guidelines update on tourniquet conversion in the field","1"},
      {"Steam Deck 2: Valve nennt Termin","0"}};
    for (String[] t : c) { Article a = new Article(); a.title = t[0]; a.summary = ""; boolean f = Translator.isForeign(a); check((f ? "fremd  " : "deutsch") + " <- " + t[0], f == t[1].equals("1")); }
    String js = "[[[\"Israel kündigt Ausweitung an\",\"Israel announces expansion\",null,null,10],[\"\\n\\nDie Armee teilte mit.\",\"\\n\\nThe army said.\",null,null,10]],null,\"en\",null,null,null,1]";
    String out = TransAccess.parse(js);
    check("Antwort zusammengesetzt: " + out.replace("\n", "⏎"), out.equals("Israel kündigt Ausweitung an\n\nDie Armee teilte mit."));
    String w = Translator.webUrl("https://www.bbc.com/news/world-1?a=1&b=2");
    check("Web-Übersetzung: " + w, w.equals("https://translate.google.com/translate?sl=auto&tl=de&hl=de&u=https%3A%2F%2Fwww.bbc.com%2Fnews%2Fworld-1%3Fa%3D1%26b%3D2"));
    String[] clubs = {"FC Bayern München", "VfB Stuttgart", "FC Köln", "1. FC Heidenheim 1846", "Borussia Mönchengladbach", "Karlsruher SC", "SC Freiburg"};
    for (String n : clubs) { List<String> k = Kicker.candidates(n); System.out.println("  " + n + " -> " + k); }
    check("Bayern zuerst fc-bayern-muenchen", Kicker.candidates("FC Bayern München").get(0).equals("fc-bayern-muenchen"));
    check("Köln enthält 1-fc-koeln", Kicker.candidates("FC Köln").contains("1-fc-koeln"));
    check("Heidenheim enthält 1-fc-heidenheim-1846", Kicker.candidates("1. FC Heidenheim 1846").contains("1-fc-heidenheim-1846"));
    System.out.println(fails == 0 ? "ÜBERSETZUNGS-TESTS BESTANDEN" : fails + " FEHLGESCHLAGEN"); System.exit(fails == 0 ? 0 : 1);
  }
}
class TransTest2 { public static void main(String[] x) {
  String[][] c = {{"Merz in Washington","0"},{"Tesla in der Krise","0"},{"Tote bei Angriff auf Kiew","0"},{"Was Pistorius jetzt plant","0"},{"Biden: A new chapter for Gaza","1"},{"Houthis attack ship off Yemen","1"}};
  int f = 0; for (String[] t : c) { de.echowp.newsflash.Article a = new de.echowp.newsflash.Article(); a.title = t[0]; a.summary = ""; boolean r = de.echowp.newsflash.Translator.isForeign(a); System.out.println((r == t[1].equals("1") ? "  ok   " : "  FAIL ") + (r ? "fremd  " : "deutsch") + " <- " + t[0]); if (r != t[1].equals("1")) f++; }
  System.exit(f == 0 ? 0 : 1); } }
