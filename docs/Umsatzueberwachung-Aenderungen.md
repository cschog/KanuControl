# Gemeinsame Umsatzberechnung – Änderungen und Prüfungen

Stand: 29.12.2026. Lokale Implementierung; kein Deployment.

## Problem und Verhalten

Umsatzampel und Finanz-Dashboard berechneten die Jahresprognose unabhängig voneinander. Die Ampel verwendete auch Verbrauchsschätzungen und erwartete Zahlungstermine, das Dashboard nur gespeicherte Verbrauchskosten und teilweise einen linearen Trend. Jahresabrechnungen wurden nicht eingelesen. Dadurch unterschieden sich die Werte bei identischer Auswahl.

Beide Ansichten verwenden jetzt `UmsatzService.finanzen` und den schreibfreien Kern `VermietungJahresberechnung`. Die bestehende Preis-, Rabatt- und Verbrauchsschätzung bleibt erhalten. Das Dashboard trennt Leistungsumsatz, Nettozahlungseingänge, bereits abgerechnete Forderungen, bestätigte Planung, Reservierungen, Jahresmieten und die einmalige Jahresprognose. Jede Kennzahl besitzt aufschlüsselbare Einzelpositionen. Die Mietbereichsverteilung bleibt proportional zu den vereinbarten Nettomieten und centgenau.

Leistungsumsatz folgt dem Leistungszeitraum beziehungsweise Mietjahr. Zahlungen folgen dem Zahlungsdatum. Jahresabrechnungen ersetzen das Soll ihrer Periode und addieren keinen zweiten Umsatz. Unbefristete und langfristige Jahresmieten werden über die betroffenen Kalenderjahre fortgeschrieben. Fehlt bei einem wiederkehrenden Vertrag die Zieljahresbuchung, erscheint die letzte bekannte vereinbarte Jahresmiete als sichtbare Schätzung; vorhandene Jahresperioden haben Vorrang. Storno, Kaution, interne Verrechnung, Rückzahlung und Rechnungskorrektur bleiben getrennt nachvollziehbar.

Beide Ansichten unterstützen alle oder einzelne Mietobjekte anhand ihrer ID. Die Ampelfarbe bewertet ausdrücklich die Prognose. Jahresdiagramm, Monatsübersicht und Quellenaufschlüsselung bleiben verfügbar. Mobile Einzelpositionen erscheinen als Karten. Die allgemeine Bedienungsanleitung wurde aktualisiert.

## Prüfungen

- Basisprüfung vor der nachstehenden Zahlungsstatuskorrektur: 110 ausgewählte Backend-Tests erfolgreich, darunter 23 Fälle des neuen Kerns.
- Status, Vorauszahlungen, Rückzahlungen, Kaution/Verrechnung, Rechnungskorrektur, unbefristeter Beginn in einem früheren Jahr, fehlende Jahresperioden, endliche Mehrjahresmiete und centgenaue Aufteilungen.
- Neue Nullable-Snapshotspalte mit Migration, wiederholter Anwendung und Rollback in zwei isolierten H2-Mandantenschemas geprüft. Historische Datensätze bleiben unverändert.
- Bestehende Verbrauchsschätzungs-, Warn-, Hintergrund-, Hibernate-, Berechtigungs- und Jahresabrechnungstests erfolgreich.
- Browserprüfung mit echten React-Komponenten und ausschließlich synthetischen API-Fixtures in Chrome: gleiche Prognose in beiden Ansichten bei Gesamtauswahl und einzelnen Objekten, Drilldown, Detailsummen, Jahreswechsel, Administration, Fehleranzeige und bestehender Airbnb-Aufschub.
- Frontend-Build mit TypeScript und Vite/PWA erfolgreich. Desktop und 390-Pixel-Mobilansicht visuell geprüft.

Backend-Aufruf im Serververzeichnis, mit lokal vorhandenem Byte-Buddy-Agenten:

```sh
mvn -o -q -DargLine="-javaagent:<lokaler-Pfad-zum-byte-buddy-agent.jar>" \
  -Dtest='Umsatz*Test,JahresabrechnungTest,VermietungJahresberechnungTest,FinanzDashboardTest,FinanzDashboardSecurityTest' test
```

Frontend: `npm run test:umsatz` und `npm run build`. Der Browser-Test benötigt Chrome und einen lokalen Testserver auf `127.0.0.1:18772`. Der explizite Java-Agent vermeidet das in der Sandbox fehlgeschlagene automatische Mockito-Self-Attach.

[Backend-Prüfzahlen](umsatz-pruefung-2026-12-29/backend-tests.json), [Browser-Prüflauf](umsatz-pruefung-2026-12-29/frontend-tests.txt), [Build](umsatz-pruefung-2026-12-29/build-ergebnis.json), [Desktop](umsatz-pruefung-2026-12-29/dashboard-desktop.png), [Mobil](umsatz-pruefung-2026-12-29/dashboard-mobil.png), [Ampel mobil](umsatz-pruefung-2026-12-29/ampel-mobil.png). Screenshots und veröffentlichte Tests enthalten synthetische Daten.

Nicht durchgeführt: vollständige projektweite Testsuite, Integration der neuen Migration auf einem PostgreSQL-TEST-/PROD-System, Deployment und End-to-End-Abnahme gegen ein aktualisiertes Produktivbackend.

## Datenmodellgrenzen und Rollback

Alte Jahresabrechnungen besitzen keinen gespeicherten Betragssnapshot. Sie gelten als Abrechnungsnachweis; ersatzweise dient der aktuelle Buchungsbetrag als gekennzeichnetes Soll. Abweichende historische Preise müssen mit dem Originalbeleg abgeglichen werden. Alte unbefristete Buchungen speichern an Zahlungen kein Leistungsjahr; jahresfremde Vorauszahlungen bleiben deshalb ein ausdrücklicher Prüffall. Eigene Jahresperioden ordnen Zahlungen über ihre Buchungs-ID eindeutig zu. Es findet kein historischer Backfill statt.

Neue Jahresabrechnungen speichern `vermietung_abrechnung.umsatz_betrag`. Die mandantenbezogene Migration `20261229-01-vermietung-umsatz-snapshot.xml` ergänzt nur diese Nullable-Spalte. Vor einer gesonderten Inbetriebnahme reguläre Sicherung und TEST-Abnahme durchführen; Backend und Frontend zusammen ausrollen. Ein Code-Rollback kann die zusätzliche Spalte stehen lassen und erhält damit neue Betragssnapshots. Vor einem expliziten Liquibase-Rollback die neuen Snapshotwerte sichern, da dieser die Spalte entfernt.

Interne Produktionsauswertung und zugehörige SQL-/Ergebnisdateien werden ausschließlich lokal aufbewahrt und über `.gitignore` von der Veröffentlichung ausgeschlossen.

## Nachbesserung: Details unmittelbar aus den Kennzahlen öffnen

Der bisherige Klick auf die Überschrift wechselte nur die weit unten stehende Positionsliste. Das wirkte wie ein nicht funktionierender Link; Betrag und restliche Kachel reagierten nicht. Jetzt öffnet die gesamte Kachel einschließlich Betrag und Beschreibung einen benannten Detaildialog. Alle sieben Kennzahlen, leere Kategorien und Positionen ohne bereits erstellte Jahresbuchung sind abgedeckt. Im Dialog führen getrennte Schaltflächen direkt zur Abrechnung oder zur Buchung. Unterhalb von 600 Pixeln verwendet der Dialog den gesamten Bildschirm und zeigt lesbare Positionskarten.

Die Auswahl von Jahr, Mietobjekt und Kennzahl sowie der Dialogzustand liegen in URL-Parametern. Rückkehr aus Abrechnung und Buchung sowie Neuladen stellen denselben Kontext wieder her. Abrechnungsdirektlinks enthalten die Buchungs-ID und `jahr=ALLE`, damit ein abweichendes Zahlungs-/Leistungsjahr oder ein älterer Beginn unbefristeter Buchungen die Zielbuchung nicht ausblendet. Es werden keine Buchungen angelegt und keine Daten geschrieben.

Der Browser-Test verwendet jetzt auch die echte `AbrechnungPage` mit synthetischen Daten. Er prüft den Klick auf den Betrag, alle sieben Kacheln per Tastatur, beide Detailziele, eine ältere aufgeklappte Dauermiete, Rückkehr mit erhaltenem Objekt-/Kennzahlfilter, Neuladen, leere Kategorien und die mobile Dialogansicht. Die Umsatzberechnung im Backend bleibt unverändert; Backend-Tests werden für diese reine Frontend-Nachbesserung nicht erneut ausgeführt.

Visuelle Nachweise: [Detaildialog Desktop](umsatz-pruefung-2026-12-29/finanz-details-desktop.png), [Detaildialog mobil](umsatz-pruefung-2026-12-29/finanz-details-mobil.png). Der [Browser-Prüflauf](umsatz-pruefung-2026-12-29/frontend-tests.txt) enthält die ergänzte Navigation; Frontend-Build und `git diff --check` ergänzen die Prüfung.

## Versionsabschluss 2.11.3

Die Umsatzkorrektur und ihre Detailnavigation werden gemeinsam als Bugfix-Paket 2.11.3 geführt. Client, Server und beide Projektversionsfelder der npm-Lockdatei stimmen überein; Abhängigkeiten wurden nicht neu aufgelöst. README, aktuelle Hilfe-/Infoseiten und Releasehinweise wurden abgeglichen. Der Frontend-Build und die Backend-Kompilierung sind erfolgreich; die tatsächliche Versionsübernahme wurde im Bundle und in der generierten Backend-Konfiguration geprüft. Die bestehende Hilfe-/Info-Prüfung validiert 121 interne Links/Anker und alle neun Hilfeseiten bei 375 und 1280 Pixeln. Historische Nachweise behalten ihren ursprünglichen Stand.

[Versionsprüfung 2.11.3](umsatz-pruefung-2026-12-29/version-2.11.3.json), [Releasehinweise mobil](umsatz-pruefung-2026-12-29/release-2.11.3-mobil.png), [Releasehinweise Desktop](umsatz-pruefung-2026-12-29/release-2.11.3-desktop.png). Kein Deployment durchgeführt.

## Korrektur: Bezahlte Abschlüsse sind keine bestätigte Restplanung

Die bisherige Zuordnung verwendete für alle nicht reservierten Buchungen den rechnerisch noch nicht erbrachten Leistungsanteil als „Bestätigte Buchungen“. Dadurch erschienen selbst abgeschlossene Jahresmieten mit kleinen Restanteilen bis Jahresende in dieser Kennzahl. Die Beträge waren keine offenen Zahlungen. Jetzt ist die Kennzahl auf BESTAETIGT und ABRECHENBAR begrenzt; ABGESCHLOSSEN ist ausgeschlossen. Die zeitliche Leistungsabgrenzung, Zahlungsbewegungen, echte Forderungen und die Jahresprognose bleiben eigenständige Größen.

Zusätzlich wurde eine abgeschlossene Kurzzeitbuchung mit gleichem An- und Abreisetag dauerhaft als nicht erbracht behandelt, weil der Datumsunterschied null ist. Sobald der Leistungstag erreicht und die Leistung als abrechenbar/abgeschlossen festgestellt ist, zählt nun ihr bekannter Betrag vollständig als erbrachter Umsatz. Zukünftige Leistungstage werden weiter nicht vorweggenommen.

Der Berechnungsgrund trennt den zugeordneten Zahlungsstand vom hinterlegten Abrechnungsbeleg. „Kein Abrechnungsbeleg hinterlegt“ ersetzt die irreführende Behauptung „noch nicht abgerechnet“. Für abgeschlossene Jahresmieten wird eine verbleibende Zeitabgrenzung ausdrücklich als kein zusätzlicher Zahlungsanspruch bezeichnet. Keine historischen Zahlungs- oder Buchungsdaten wurden verändert. Die Korrektur gehört zum Paket 2.11.3.

Zusätzliche Regressionen prüfen vollständig bezahlte abgeschlossene Jahresmieten, Tagesbuchungen vor/am/nach dem Stichtag sowie eine echte Restforderung nach Rückzahlung. Die öffentliche Testbasis verwendet ausschließlich synthetische Beträge; produktive Prüfergebnisse bleiben lokal.

Aktueller Prüfstand 2.11.3: **116 Backend-Tests erfolgreich, 0 Fehler, 0 Fehlschläge, 0 übersprungen**, darunter 29 Fälle des gemeinsamen Kerns. Zusätzlich 5 Browser-Prüfgruppen, Frontend-Build, 121 Hilfelinks/Anker und alle neun Hilfeseiten bei 375 und 1280 Pixeln erfolgreich. Nachweise: [Backend 2.11.3](umsatz-pruefung-2026-12-29/backend-tests-2.11.3.json), [Browser 2.11.3](umsatz-pruefung-2026-12-29/frontend-tests-2.11.3.txt), [Hilfe 2.11.3](umsatz-pruefung-2026-12-29/hilfe-tests-2.11.3.txt). Keine vollständige projektweite Testsuite oder PostgreSQL-TEST-/PROD-Migration durchgeführt; keine produktive Bereitstellung.
