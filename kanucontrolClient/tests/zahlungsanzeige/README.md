# Gemeinsame Anzeige der Kautionsverrechnung

`node --test tests/zahlungsanzeige/check.mjs` prüft Paarbildung anhand von Datum/Betrag/Kategorie, mehrfache Verrechnungen, unvollständige Altbestände und eigene Notizen.

Für den isolierten Browsertest `node tests/zahlungsanzeige/server.cjs` starten und `KC_PLAYWRIGHT_MODULE=/pfad/zu/playwright node tests/zahlungsanzeige/browser.cjs` ausführen. Er prüft Auswahl, Bestätigungssumme, Abbrechen und die gemeinsame Übergabe beider IDs. Es werden ausschließlich Beispieldaten verwendet; keine produktiven Zahlungen werden verändert.


`node --test tests/zahlungsanzeige/nebenkosten.mjs` prüft die gesamte offene Nebenkostensumme einschließlich Extra-Reinigung und Entschädigungen. Für den tatsächlichen Abschlussdialog `node tests/zahlungsanzeige/abschluss-server.cjs` starten und `KC_PLAYWRIGHT_MODULE=/pfad/zu/playwright node tests/zahlungsanzeige/abschluss-browser.cjs` ausführen. Die vier Fälle umfassen vollständige Kosten, bereits verrechneten Verbrauch, Zusatzpositionen ohne Verbrauch und begrenzte Kaution. Es werden keine produktiven Finanzdaten verändert.
