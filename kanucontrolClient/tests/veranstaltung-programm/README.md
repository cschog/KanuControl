# Veranstaltung: Abschlussbericht / Programm-PDF

Ausführen über `npm run test:kjfp` oder bei laufendem gemeinsamem Testserver:

```sh
TEST_URL=http://127.0.0.1:5177/tests/veranstaltung-programm/index.html node tests/veranstaltung-programm/check.mjs
```

Der Test verwendet ausschließlich API-Fixtures. Er prüft Dateiauswahl/Fehler, Upload, Revisionkonflikte, Vorschau/Download, MUI-Abbruch bei Ersetzen und Entfernen, Eventwechsel, Blob-URL-Freigabe, Nur-Lesen, automatisches Scrollen im Inhaltsbereich und das Layout bei 375/1100 px. Die PDF-Inhaltsverarbeitung und das Anhängen an die echte Abrechnung werden zusätzlich in den Servertests `VeranstaltungProgramm*Test` geprüft.
