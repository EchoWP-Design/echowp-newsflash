import de.echowp.newsflash.Weather;
public class DistTest { public static void main(String[] a) {
  double[][] p = {{48.8922,8.6946},{48.9497,8.8392},{48.7758,9.1829},{48.4011,9.9876},{48.9590,9.1305},{52.52,13.405}};
  String[] n = {"Pforzheim","Mühlacker","Stuttgart","Ulm","Bietigheim","Berlin"};
  boolean[][] exp = {{true,false},{true,false},{false,false},{false,true},{false,false},{false,false}};
  boolean ok = true;
  for (int i = 0; i < p.length; i++) { boolean m = Weather.nearFavorite(0,p[i][0],p[i][1]), d = Weather.nearFavorite(1,p[i][0],p[i][1]);
    System.out.printf("%-10s Mühlacker %5.1f km %s | Dornstadt %5.1f km %s%n", n[i], Weather.distanceKm(p[i][0],p[i][1],48.9497,8.8392), m?"auslassen":"ansagen", Weather.distanceKm(p[i][0],p[i][1],48.4689,9.9419), d?"auslassen":"ansagen");
    ok &= m==exp[i][0] && d==exp[i][1]; }
  System.out.println(ok ? "ENTFERNUNGSTEST BESTANDEN" : "FEHLGESCHLAGEN"); System.exit(ok?0:1); } }
