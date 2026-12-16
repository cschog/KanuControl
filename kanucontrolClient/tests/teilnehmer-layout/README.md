# Teilnehmerlayout und Löschbestätigungen

Aus `kanucontrolClient/` starten:

```sh
node_modules/.bin/vite --config tests/teilnehmer-layout/vite.config.mts
node tests/teilnehmer-layout/check.mjs
node tests/teilnehmer-layout/delete-check.mjs
```

Die Vorschau verwendet die echten React-Komponenten und das Anwendungslayout.
Playwright simuliert API-Antworten; es werden keine echten Daten verändert.
Chromium muss über die vorhandene Playwright-Installation verfügbar sein.

- Layout bei 375, 599, 600, 768, 999, 1000, 1050, 1100, 1152, 1280, 1399,
  1400 und 1600 CSS-Pixeln, lange Namen, alle Spalten,
  gemeinsame Teilnehmeransicht einschließlich Förderbereich, kein Seitenüberlauf.
  Ab 1000 Pixeln beide Tabellen nebeneinander und Pfeile sofort sichtbar; darunter
  Karten mit ohne Seitenscrollen erreichbarem Listenwechsel. 35 verfügbare Personen
  und 17 Teilnehmer als Prüfdaten.
- Teilnehmerzuordnung entfernen: Abbruch ohne DELETE, Bestätigung mit einem DELETE.
- Mietobjekte, Mietbereiche, Eigenschaften, Mitgliedschaften, Besatzung und
  Veranstaltungen: Abbruch und Bestätigung; Mitgliedschaften über den Callback,
  die anderen Objekte über die Anzahl abgefangener DELETE-Anfragen.
- Screenshots entstehen unter `/tmp/teilnehmer-layout-*.png` und
  `/tmp/kc-delete-*.png`. Ausgewählte visuell geprüfte Nachweise liegen in `evidence/`.
- Build: `npm run build`; ESLint für die sechs geänderten Produktivdateien erfolgreich.
- Keine vollständige Prüfung aller Fachmasken, kein echter Browser-Zoom,
  keine Servertests und keine Prüfung auf TEST oder PROD.
