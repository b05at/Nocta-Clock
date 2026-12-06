# Nocta

Schlichte Vollbild-Uhr im Stil des Amazon Echo Show – gebaut für den **Echo Show 5 mit LineageOS 18** (Android 11, 960 × 480), läuft aber auf jedem Android ab 8.0.

Keine Sprachsteuerung, kein Bildschirmschoner, keine Extras – nur die Uhr.

## Funktionen

- **11 digitale Stile:** Echo (mit langsam wanderndem Farbverlauf), Klar, Dünn, Kontrast, Gestapelt, Kontur, Schmal, Mono, Elegant, Linie, Nacht
- **Farben ohne Rot/Grün:** 12 Einzelfarben (Eisblau, Weiß, Perlmutt, Himmelblau, Kobalt, Türkis, Bernstein, Gold, Sand, Lavendel, Violett, Flieder) und 7 Farbverläufe (Polarlicht, Ozean, Dämmerung, Mondlicht, Gletscher, Honig, Nebel)
- **Farbwechsel:** fest, fließend (alle 20 min weich zur nächsten Farbe) oder täglich eine andere
- 24 h / 12 h, Sekunden und Datum ein-/ausblendbar
- **Burn-in-Schutz**
  - Pixel-Verschiebung jede Minute (kreisförmig, wenige Pixel)
  - Uhr wandert alle 5/10/15/30 Minuten langsam an eine neue Stelle
  - schwarzer Hintergrund, nichts bleibt fix stehen
  - optional automatischer Zifferblatt-Wechsel (stündlich/täglich), einzelne Stile lassen sich davon ausnehmen
- **Zeitplan:** beliebig viele Zeitfenster mit Wochentagen (auch über Mitternacht).
  Zum Start schaltet Nocta das Display ein und zeigt die Uhr, am Ende schaltet es das Display aus.
- **Editor:** in den Einstellungen „Zifferblatt anpassen …“ – pro Stil Größe, Schriftstärke, Schriftart, Zeichenabstand, Doppelpunkt (gedimmt/blinkend), Minuten-Helligkeit, führende Null, Kontur, Ausrichtung, Datumsgröße und Großbuchstaben, mit Live-Vorschau
- **Bildschirm einschalten übersteuert den Zeitplan:** außerhalb eines Zeitfensters erscheint die Uhr für 5 min bis 8 Std, Standard 6 Std (Berühren verlängert), danach geht das Display wieder aus
- **Nachts dimmen:** eigene Helligkeit für einen Zeitraum
- **Updates direkt in der App** über GitHub-Releases

## Installation

1. Neueste `Nocta-x.apk` unter [Releases](https://github.com/b05at/nocta-clock/releases) laden und installieren
2. Nocta öffnen → **lange auf die Uhr drücken** → Einstellungen
3. Unter *Zeitplan* einmalig:
   - **Geräteadministrator aktivieren** – damit wird das Display am Ende sofort ausgeschaltet
   - **Über anderen Apps einblenden erlauben** – damit startet die Uhr zuverlässig von selbst
4. Mit *Test: Uhr in 1 Minute starten* prüfen: Display ausschalten, nach einer Minute muss die Uhr erscheinen

Per ADB geht Schritt 3 auch so:

```
adb shell appops set at.b05.nocta SYSTEM_ALERT_WINDOW allow
adb shell dpm set-active-admin at.b05.nocta/.AdminReceiver
```

## Bauen

GitHub Actions baut bei jedem Push auf `main` automatisch eine signierte APK und legt ein Release an.
Signiert wird mit dem Schlüssel in `keystore/` (oder optional über die Secrets `NOCTA_KEYSTORE_*`).
