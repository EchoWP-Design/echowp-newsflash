package de.echowp.newsflash;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/** Wetter über Open-Meteo (frei, ohne Schlüssel): aktuelles Wetter und Tagesprognose. */
public final class Weather {
    private Weather() {}

    public static class Report {
        public String place;
        public double temp, feels, wind, min, max, rainSum;
        public int code, dayCode, rainProb = -1;
        public boolean ok;
    }

    public static String describe(int code) {
        switch (code) {
            case 0: return "klar";
            case 1: return "überwiegend klar";
            case 2: return "teils bewölkt";
            case 3: return "bedeckt";
            case 45: case 48: return "neblig";
            case 51: return "leichter Nieselregen";
            case 53: return "Nieselregen";
            case 55: return "starker Nieselregen";
            case 56: case 57: return "gefrierender Nieselregen";
            case 61: return "leichter Regen";
            case 63: return "Regen";
            case 65: return "starker Regen";
            case 66: case 67: return "gefrierender Regen";
            case 71: return "leichter Schneefall";
            case 73: return "Schneefall";
            case 75: return "starker Schneefall";
            case 77: return "Schneegriesel";
            case 80: return "leichte Regenschauer";
            case 81: return "Regenschauer";
            case 82: return "heftige Regenschauer";
            case 85: case 86: return "Schneeschauer";
            case 95: return "Gewitter";
            case 96: case 99: return "Gewitter mit Hagel";
            default: return "wechselhaft";
        }
    }

    public static Report fetch(String place, double lat, double lon) {
        Report r = new Report();
        r.place = place;
        HttpURLConnection c = null;
        try {
            String u = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                    + "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m"
                    + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,"
                    + "precipitation_sum&timezone=auto&forecast_days=1", lat, lon);
            c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", Fetcher.UA);
            if (c.getResponseCode() != 200) return r;
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            return parse(bo.toString("UTF-8"), place);
        } catch (Throwable t) {
            return r;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    public static Report parse(String json, String place) {
        Report r = new Report();
        r.place = place;
        try {
            JSONObject o = new JSONObject(json);
            JSONObject cur = o.getJSONObject("current");
            r.temp = cur.getDouble("temperature_2m");
            r.feels = cur.optDouble("apparent_temperature", r.temp);
            r.code = cur.optInt("weather_code", -1);
            r.wind = cur.optDouble("wind_speed_10m", 0);
            JSONObject d = o.getJSONObject("daily");
            r.max = d.getJSONArray("temperature_2m_max").getDouble(0);
            r.min = d.getJSONArray("temperature_2m_min").getDouble(0);
            r.dayCode = d.getJSONArray("weather_code").optInt(0, r.code);
            JSONArray pp = d.optJSONArray("precipitation_probability_max");
            if (pp != null && !pp.isNull(0)) r.rainProb = pp.optInt(0, -1);
            JSONArray ps = d.optJSONArray("precipitation_sum");
            if (ps != null && !ps.isNull(0)) r.rainSum = ps.optDouble(0, 0);
            r.ok = true;
        } catch (Throwable t) {
            r.ok = false;
        }
        return r;
    }

    /** Entfernung zweier Punkte in Kilometern (Großkreis). */
    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double p1 = Math.toRadians(lat1), p2 = Math.toRadians(lat2);
        double dp = p2 - p1, dl = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dp / 2) * Math.sin(dp / 2)
                + Math.cos(p1) * Math.cos(p2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** Gespeicherte Orte: Name, Breite, Länge. */
    public static final Object[][] FAVORITES = {{"Mühlacker", 48.9497, 8.8392}, {"Dornstadt", 48.4689, 9.9419}};
    /** Liegt der aktuelle Standort so nah an einem gespeicherten Ort, entfällt dessen eigene Vorhersage. */
    public static final double SAME_PLACE_KM = 20.0;

    public static boolean nearFavorite(int i, double lat, double lon) {
        return distanceKm(lat, lon, (Double) FAVORITES[i][1], (Double) FAVORITES[i][2]) <= SAME_PLACE_KM;
    }

    static String deg(double v) {
        long n = Math.round(v);
        return (n < 0 ? "minus " + (-n) : String.valueOf(n)) + " Grad";
    }

    /** Satz zum Vorlesen. */
    public static String speak(Report r) {
        if (r == null || !r.ok) return (r == null ? "Ort" : r.place) + ": Wetterdaten sind gerade nicht abrufbar.";
        StringBuilder sb = new StringBuilder();
        sb.append(r.place).append(": Aktuell ").append(deg(r.temp)).append(", ").append(describe(r.code));
        if (Math.abs(r.feels - r.temp) >= 3) sb.append(", gefühlt ").append(deg(r.feels));
        if (r.wind >= 30) sb.append(", Wind mit ").append(Math.round(r.wind)).append(" Kilometern pro Stunde");
        sb.append(". Im Tagesverlauf ").append(describe(r.dayCode)).append(" bei ")
                .append(Math.round(r.min) < 0 ? "minus " + (-Math.round(r.min)) : String.valueOf(Math.round(r.min)))
                .append(" bis ").append(deg(r.max)).append(".");
        if (r.rainProb >= 0) sb.append(" Niederschlagswahrscheinlichkeit ").append(r.rainProb).append(" Prozent.");
        return sb.toString();
    }

    /** Zeile für die Anzeige. */
    public static String line(Report r) {
        if (r == null || !r.ok) return (r == null ? "Ort" : r.place) + ": keine Wetterdaten";
        return String.format(Locale.GERMANY, "%s: %d° %s · heute %d° bis %d°, %s%s", r.place, Math.round(r.temp),
                describe(r.code), Math.round(r.min), Math.round(r.max), describe(r.dayCode),
                r.rainProb >= 0 ? " · Regen " + r.rainProb + " %" : "");
    }
}
