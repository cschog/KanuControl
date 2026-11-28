# Buchungssperren

Isolierte UI-Prüfung mit Beispieldaten. Keine produktiven Daten werden geschrieben.

1. `node tests/buchungsmaske-struktur/server.cjs` starten.
2. `KC_PLAYWRIGHT_MODULE=/pfad/zu/playwright node tests/buchungspuffer/check.cjs` ausführen.

Prüft Stunden/Tage, ausgewählte zukünftige Buchungen, Vorschau, konfliktfreien Abbruch, ausdrückliche Übernahme, manuelle Sperrüberschreibung und mobile Darstellung. Serverregeln einschließlich veralteter Bestätigungen und Migration prüft `BuchungspufferTest` / `BuchungspufferMigrationTest`.
