# Kalenderbelegung

`node --test tests/kalender-belegung/check.mjs` prüft Zeitanteile, die exklusive Mitternachtsgrenze und das Zusammenfassen von Sperren ohne freie Lücken oder andere Mietobjekte einzuschließen.

Für die visuelle Prüfung `node tests/kalender-belegung/server.cjs` starten und `KC_PLAYWRIGHT_MODULE=/pfad/zu/playwright node tests/kalender-belegung/browser.cjs` ausführen. Die Beispieldaten bilden den Vor-/Nachlauf am 13./14. Juni 2027 ab. Der Test prüft beide Sperrgründe im Dialog, Tastaturbedienung und Desktop/Mobilansicht. Es werden keine produktiven Daten verändert.
