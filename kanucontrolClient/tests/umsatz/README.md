# Umsatzüberwachung

`node tests/umsatz/check.mjs` startet einen lokalen Vite-Testserver und prüft die tatsächlichen React-Komponenten in Chrome. Benötigt die vorhandene Playwright-Installation (bei Bedarf `KC_PLAYWRIGHT_MODULE` setzen). API-Antworten sind Fixtures; es werden keine echten Buchungen geändert oder Mails versendet.

Geprüft werden Kennzahlen, Jahresauswahl, rote Grenzwarnung und negativer Spielraum, Schätzkennzeichnung, Zahlungsplanung, zusätzliche Einnahmen, direkte Buchungsnavigation, Adminvalidierung und Speichern, Fehleranzeige ohne irreführenden grünen Status und mobiles Layout. Die serverseitigen Fach-, Transaktions-, Sicherheits- und Migrationstests liegen im Server unter `Umsatz*Test`.
