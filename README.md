# EchoWP-Newsflash

Android-Nachrichten-App (ab Android 8) im Stil einer klassischen News-App.

## Funktionen

- **Feed „Für mich"** mit lokalem Interessen-Algorithmus (Öffnen, Lesedauer, Like, Merken, Teilen, Mehr/Weniger davon, Überscrollen)
- **Reiter:** Region (Mühlacker, Enzkreis, Bietigheim), Baden-Württemberg, Deutschland, International, Gemerkt, Meine Vereine
- **Rund 130 frei zugängliche RSS-/Atom-Quellen**, eigene Quellen ergänzbar, Status je Quelle in den Einstellungen
- **Schwerpunkte:** Gesundheitspolitik, Notfall- & Einsatzmedizin, Außen-, Verteidigungs- und Innenpolitik, Amerika, Israel, Naher Osten, Gaming, Naturwissenschaften
- **Bezahlartikel:** Kennzeichnung, freie Alternativen anderer Quellen, Bündelung frei sichtbarer Anrisse als „KI-Interpretation"
- **Morgenbriefing um 06:00 Uhr** mit Sprachausgabe: Wetter (Standort, Mühlacker, Dornstadt; Open-Meteo) und die fünf wichtigsten Schlagzeilen der Nacht
- **Meine Vereine:** je ein Favorit für Bundesliga, 2. Bundesliga, NFL, NHL, MLB; Tabellenplatz, Spiele in allen Wettbewerben, Live-Ergebnisse, Vereinsnews (Fußball: kicker)
- **Google Übersetzer** für fremdsprachige Schlagzeilen und Artikel
- Benachrichtigungen bei wichtigen neuen Meldungen

## Installieren

Die fertige APK liegt unter [`apk/EchoWP-Newsflash.apk`](apk/EchoWP-Newsflash.apk). Auf dem Handy herunterladen, öffnen und bei Play Protect „Trotzdem installieren" wählen.

## Bauen

Ohne Gradle, mit den Ubuntu-Paketen `aapt`, `dalvik-exchange`, `zipalign`, `apksigner`, `android-sdk-platform-23`:

```bash
./build.sh
```

Das Skript fragt das Passwort des Signierschlüssels ab; alternativ vorher `export KEYSTORE_PASS=…` setzen. Ergebnis: `EchoWP-Newsflash.apk`. Der Signierschlüssel `release.keystore` ist bewusst **nicht** im Repository. Fehlt er, erzeugt `build.sh` einen neuen; eine damit signierte APK lässt sich aber nicht über die installierte Version aktualisieren.

## Tests

Die Kernlogik (Feed-Parser, Themen, Ranking, Bezahlartikel, Briefing, Sport, Übersetzung) wird mit den Klassen in `test/` auf dem Rechner geprüft.

## Datenquellen

RSS-Feeds der jeweiligen Medien, Google News (Suchfeeds), Open-Meteo (Wetter), ESPN (inoffizielle Sport-Schnittstelle), Google Übersetzer (inoffizielle Schnittstelle).
