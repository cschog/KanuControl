# Buchungsfilter und Mietzeitraum

Im Clientverzeichnis `npm run test:buchungszeitraum` ausführen. Benötigt die vorhandenen Entwicklungsabhängigkeiten und installiertes Chrome. Der Test startet und beendet seinen lokalen Vite-Server selbst; API-Zugriffe werden durch Fixtures ersetzt.

Prüft den echten `useBuchungForm`-Hook für neue und bestehende Buchungen, unveränderte Daten beim Laden, Vorwärts-/Rückwärtsverschiebungen, manuell geändertes Mietende, andere Formularänderungen, Reset, unbefristete Buchungen und ausbleibende Schreibzugriffe. Kalenderfälle umfassen Sommer-/Winterzeit, Monats-/Jahreswechsel, Schaltjahr, Tagesbuchungen und fehlende/ungültige Daten in Berlin, UTC und New York. Die Abreiseuhrzeit bleibt bei einer kalendarischen Verschiebung erhalten. Ein Quelltextcheck sichert Standardstatus und Filterbeschriftung.

Die bestehenden Browserprüfungen in `tests/mietpreis` und `tests/buchungspuffer` ergänzen Preisberechnung und Konfliktbehandlung.
