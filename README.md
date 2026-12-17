<p align="center"><img src="branding/echowp-banner.png" alt="EchoWP" width="433"></p>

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
- **Update-Hinweis (ab 1.3):** prüft beim Start höchstens einmal am Tag die GitHub-Releases und bietet die neue APK zum Herunterladen an; in den Einstellungen „Nach Updates suchen“
- Benachrichtigungen bei wichtigen neuen Meldungen

## App-Symbol

Nach dem EchoWP Corporate Design: Elefant mit Echo-Bogen in Gelb #FFD400 auf Schwarz #0A0A0A, dazu eine kleine Zeitung als Produktzeichen (Bauweise wie EchoWP-Mail). Quellen und Generator unter [`design/`](design/), in der App als `res/drawable/ic_launcher_fg.xml` (Vordergrund) und `ic_launcher_mono.xml` (Android-13-Themensymbole).

![Symbol](design/echowp-newsflash_symbol_rund_1024.png)

## Installieren

Die fertige APK liegt unter [`apk/EchoWP-Newsflash.apk`](apk/EchoWP-Newsflash.apk). Auf dem Handy herunterladen, öffnen und bei Play Protect „Trotzdem installieren" wählen.

## Bauen

Ohne Gradle, mit den Ubuntu-Paketen `aapt`, `dalvik-exchange`, `zipalign`, `apksigner`, `android-sdk-platform-23`:

```bash
./build.sh
```

Das Skript fragt das Passwort des Signierschlüssels ab; alternativ vorher `export KEYSTORE_PASS=…` setzen. Ergebnis: `EchoWP-Newsflash.apk`. Der Signierschlüssel `release.keystore` ist bewusst **nicht** im Repository. Fehlt er, erzeugt `build.sh` einen neuen; eine damit signierte APK lässt sich aber nicht über die installierte Version aktualisieren.

## Automatischer Build (GitHub Actions)

Bei jeder Änderung am Quellcode baut `.github/workflows/build-apk.yml` die APK, signiert sie, führt die Tests aus und legt sie unter `apk/` ab (zusätzlich als Download im jeweiligen Lauf unter „Actions“). Manuell startbar über Actions → „APK bauen“ → „Run workflow“.

Benötigte Secrets (Settings → Secrets and variables → Actions):

| Name | Inhalt |
|---|---|
| `KEYSTORE_BASE64` | `release.keystore` als Base64-Text |
| `KEYSTORE_PASS` | Passwort des Schlüssels |

## Tests

Die Kernlogik (Feed-Parser, Themen, Ranking, Bezahlartikel, Briefing, Sport, Übersetzung) wird mit den Klassen in `test/` auf dem Rechner geprüft.

## Datenquellen

RSS-Feeds der jeweiligen Medien, Google News (Suchfeeds), Open-Meteo (Wetter), ESPN (inoffizielle Sport-Schnittstelle), Google Übersetzer (inoffizielle Schnittstelle).

## Lizenz

MIT, siehe [`LICENSE`](LICENSE).
