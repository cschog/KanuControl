# KJFP: mobile Browserregression

Prüft die echten Teilnehmer-, Konten- und Fahrkostenansichten im AppLayout mit dem Anwendungstheme. API-Aufrufe werden vollständig durch lokale Fixtures ersetzt; es werden keine echten Daten verändert.

Chromium und WebKit: 320, 375, 390 und 430 px Hochformat, 844×390 Querformat und 1280 px Desktop. Geprüft werden Überläufe mit langen Namen, erreichbare mobile Aktionen, Teilnehmer hinzufügen/entfernen, Mitarbeiterrolle mit Alterswarnung und Abbrechen/Bestätigen, Kontenanlage, Kontenzuordnungsdialog, Fahrkostendatum und Fahrtabschnittformular. Eine reduzierte Ansichtshöhe ergänzt die Layoutprüfung, ersetzt aber keine echte iOS-Bildschirmtastatur.

`npm run test:kjfp` führt auch diese Prüfung aus. Voraussetzung: `npm install -D @playwright/test` und `npx playwright install chromium webkit`.

Screenshots liegen standardmäßig unter `/tmp/kjfp-mobile-artifacts`; `MOBILE_ARTIFACTS` kann das Ziel ändern. WebKit ist eine Safari-nahe Testengine; echte Geräte bleiben für iOS-Tastatur, PDF-Vorschau und installierte PWA ergänzend notwendig.
