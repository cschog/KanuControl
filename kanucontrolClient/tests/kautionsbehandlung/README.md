# Kautionsbehandlung und offene Zahlungen

Isolierter Browsertest mit Beispieldaten; produktive Zahlungen werden nicht angesprochen.

1. `node tests/kautionsbehandlung/server.cjs`
2. `KC_PLAYWRIGHT_MODULE=/pfad/zu/playwright node tests/kautionsbehandlung/browser.cjs`

Geprüft werden offene Rück- und Restzahlungen einschließlich abgeschlossener Vorjahresbuchungen, Such- und Sortierfunktion, Pflichtbegründung, Live-Saldo, Teilrückzahlung, spätere Korrektur und eine 390 Pixel breite Darstellung.

Backend-Tests: `KautionsbehandlungTest`, `KautionsbehandlungMigrationTest` sowie die vorhandenen Abrechnungs- und Kautionsverrechnungstests. Die Migration ergänzt nur nullable Felder im Mandantenschema. Historische Zahlungsbuchungen und die bisherige Behandlung bleiben erhalten, bis eine Behandlung ausdrücklich gespeichert wird. Der Filter verwendet den tatsächlichen Geldsaldo ohne noch angeforderte, aber nie geleistete Kaution. Das bestehende Mietende einschließlich Uhrzeit wird serverseitig geprüft.

Die Auswahl einer Behandlung erfasst keine Überweisung. Ausgeführte Rückzahlungen und interne Verrechnungen werden weiterhin separat erfasst. Einbehalte reduzieren das Guthaben als eigener Abrechnungsposten, ohne eine Zahlungsbewegung zu erzeugen. Bereits archivierte Rechnungen bleiben erhalten; eine geänderte Behandlung wird in einer neu ausgestellten Fassung dokumentiert.
