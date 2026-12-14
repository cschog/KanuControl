# Gezielte KJFP-Speicherdiagnose: Aktivierung und Auswertung

Stand 14.12.2026. Auf spätere ausdrückliche Benutzerfreigabe auch in PROD aktiviert und als 2.10.0 auf TEST/PROD bereitgestellt. [Bereitstellungsnachweis](RELEASE-2.10.0.md).

## Aktivierung

Backend: Profil `dev`, `test` oder `prod` plus `KC_PERFORMANCE_ENABLED=true`. Ohne diese Property werden weder JDBC-Wrapper noch Filter/Transaktionslistener registriert. Ziel ist die Spring-Bean `dataSource`; weitere Pool-Beans werden nicht zusätzlich umwickelt. Keine Änderung an Tenant-Auswahl, Berechnungen, SQL-Logging, Geschäftstabellen oder Migrationen.

Vorgeschlagene Umgebungswerte für einen begrenzten Beobachtungszeitraum:

```text
KC_PERFORMANCE_ENABLED=true
KC_PERFORMANCE_SLOW_MS=500
KC_PERFORMANCE_SAMPLE_EVERY=20
KC_PERFORMANCE_MAX_LOGS_PER_MINUTE=60
LOGGING_LEVEL_KC_PERFORMANCE=INFO
```

Frontend beim Build: `VITE_KC_PERFORMANCE=true npm run build`. Ohne Build-Flag entstehen keine Aktionsheader, Browser-Messlogs oder Performance-Einträge. Backend kann unabhängig davon PUTs messen; die Zuordnung zu nachfolgenden GETs benötigt den aktivierten Frontend-Build.

Nur `PUT /api/veranstaltungen/:id` wird automatisch gemessen. Ausgewählte GETs (Veranstaltungsliste/-detail/-aktiv, active-schema, Beitragsstrukturen, Unterkunftsarten, Verpflegungsmodelle) werden mit gültiger zufälliger `X-KC-Action-Id` demselben Speichervorgang zugeordnet. Andere Routen werden nicht gemessen. Es werden keine Request-URLs, Datensatz-/Tenant-/Personen-IDs, Authentifizierungsdaten, Payloads, SQL-Texte oder Bindwerte ausgegeben. SQL erhält lediglich einen SHA-256-Fingerabdruck (erste 8 Bytes). Die zufällige Aktions-ID enthält keine Geschäftsdaten.

Bei aktivierter Diagnose wird jeder ausgewählte Request intern erfasst; ausgegeben werden nur Fehler, Requests ab 500 ms und über die Aktions-ID deterministisch ca. 5 % Vergleichsstichproben. Maximal 60 Logzeilen/Minute/Prozess, darüber werden Diagnosezeilen verworfen, ohne die Anfrage zu beeinflussen. Werte sind konfigurierbar; Obergrenze des Ausgabelimits ist 600. Ein langsamer PUT bedeutet nicht automatisch, dass auch jeder schnelle Folge-GET ausgegeben wird. Für eine vollständige kurze TEST-Aufzeichnung `sample-every=1` verwenden und Ausgabelimit beachten.

Ausgabe im bestehenden Backendlog: `KC_PERF {JSON}`. Felder: zufällige Request-ID, Aktions-ID, feste Routenkategorie, HTTP-Methode/-Status, Fehlerindikator, Content-Length soweit bekannt, Auswahlgrund und Zeitwerte `[Anzahl, SummeMillisekunden, MaximumMillisekunden]`. Keine neue öffentliche Managementschnittstelle oder Telemetrie-API.

Frontend: `KC_PERF_UI` in der Browserkonsole und der letzte `performance.getEntriesByName('kc-kjfp-save')`-Eintrag. Enthält PUT-, Listen-/Kontext-/Gesamtreloadzeit und Zeit vom Eintritt in handleSave bis zwei Animation Frames nach Abschluss. `handlerCompleted` bedeutet Abschluss des bestehenden Handlers, keine Garantie fachlicher/UI-Korrektheit. `paintObserved=false` kennzeichnet die 5-s-Ausweichfrist bei pausierten Animation Frames. Diese Browserdaten werden nicht automatisch zum Server übertragen und sind daher für vergangene Sitzungen nicht zentral verfügbar.

## Aussagegrenzen

- HTTP-Zeit: Servletfilter einschließlich synchroner Security-/Tenant-/Controller-/Serialisierungspfade; kein Browser-/VPN-/Edge-Transfer. Logformatierung selbst liegt außerhalb des gemessenen Intervalls.
- `transaction`: beforeBegin bis afterCommit/afterRollback; einschließlich Begin/Flush/Commit, ohne nachfolgendes Ressourcen-Cleanup. Mehrere Transaktionen werden summiert. `jdbc-commit` misst den JDBC-Commitaufruf separat.
- JDBC-Zeit: Dauer von execute/executeQuery/executeUpdate/executeBatch am Treiber, keine reine PostgreSQL-Serverzeit. Ergebnisiteration, Mapping, Bindzeit und Poolwartezeit sind nicht vollständig darin enthalten. Batchausführung zählt als ein Treiberaufruf, nicht als einzelne Statements. Der geprüfte lokale Pfad verwendet keine Batches und liefert 5 bzw. 6 Ausführungen.
- Abschnitte und JDBC-/Transaktionszeiten überschneiden sich; sie dürfen nicht addiert werden. `event-save-before-commit` ist ausdrücklich keine Commitmessung.
- Request-Content-Length kann -1 sein; Response-Content-Length kann fehlen. Tatsächliche Transfergrößen und HTTP-Anzahl liefert der Browserkollektor, nicht das Backendlog allein.
- Erfassung ist request-/threadlokal und für den synchronen geprüften MVC-Pfad ausgelegt. Asynchrone Hintergrundarbeit wird nicht als Teil der Anfrage ausgegeben. Unwrap auf native Treiberobjekte kann die JDBC-Erfassung umgehen.
- Der JDBC-Wrapper hat Messaufwand. Es wurde kein belastbarer PROD-Overheadwert gemessen. Deshalb begrenztes Beobachtungsfenster, Vergleich mit deaktivierter Diagnose und nach Auswertung wieder abschalten. Stichproben begrenzen die Ausgabe, nicht den internen Erfassungsaufwand der ausgewählten Requests.

## Wiederholbarer TEST-Vergleich

Synthetische Veranstaltung mit gültigem KJFP-Verein, volljähriger aktiver Hauptleitung, Datum/Zeit, Unterkunft, Verpflegung, Beitragsstruktur, VK-Finanzgruppe und kleinem Programmentwurf verwenden. Fachlich gibt es eine Hauptleitung (`LEITER`), zusätzliche Leitungskräfte als `MITARBEITER`; nicht mehrere LEITER-Datensätze erzeugen, da der bestehende Updatepfad eine einzelne Leitung erwartet.

1. TEST-Version und Messflags dokumentieren; Tenant ausschließlich mit Testdaten. Browser, Netzwerkpfad, Uhrzeit, Version und Datenmenge festhalten. Keine gleichzeitigen fachlichen Änderungen während einer Serie.
2. Einen unveränderten vollständigen Form-Speichervorgang zweimal aufwärmen. Danach mindestens fünf Wiederholungen messen. Aktions-ID, HTTP-Zeiten/-Anzahl und Transfergrößen zusammen mit Backendlogs auswerten.
3. Dieselbe Baseline vor jedem Fall wiederherstellen und außerhalb der Messung speichern: unverändert; Name ändern; Programmentwurf ändern; unverändertes Speichern mit Hauptleitung plus vier Mitarbeitern. Größere Entwürfe und andere Datenmengen erst als separat beschriftete Serie.
4. Kein einzelnes Mittel oder P95 aus fünf Werten als Produktionsaussage verwenden. Median, Minimum/Maximum und Rohwerte zeigen; Aufwärmung, Reihenfolge, Fehler und Ausreißer aufbewahren. Korrektheit der gespeicherten Werte und sichtbaren Ansicht prüfen.

Vorbereiteter interaktiver Browserkollektor, aus `kanucontrolClient` starten:

```sh
CHROME_PATH='/Applications/Google Chrome.app/Contents/MacOS/Google Chrome' node ../scripts/performance/measure-save.mjs https://test.kanucontrol.de /tmp/kc-save-measurements.json
```

Er öffnet einen frischen Browser. Anmeldung und Vorbereitung des jeweiligen TEST-Falls erfolgen manuell. Nach Eingabe des Fallnamens klickt der Kollektor auf Speichern und wartet auf die Rückkehr zu Ändern plus zwei Frames. Bei fehlender UI-Rückkehr wird ein Fehler/Timeout dokumentiert, keine erfolgreiche Aktionszeit behauptet. Er erlaubt ausschließlich TEST/localhost. Auf PROD werden ausschließlich reguläre Nutzeraktionen und lesende Logauswertung verwendet, keine erzeugten Testschreibvorgänge.

Reproduzierbarer lokaler Servicevergleich (nicht HTTP/UI), Maven und Java 21 vorausgesetzt:

```sh
mvn -o -f kanucontrolServer/pom.xml -Dkc.perf.local=true -Dtest=VeranstaltungSaveMeasurementTest test
python3 scripts/performance/summarize.py <maven-log> /tmp/local-summary.json
```

JUnit-Konfiguration verwendet die bestehende lokale PostgreSQL-Testdatenbank und ein eigenes Schema `kjfp_save_perf_test`, synthetische Fixtures, zwei Aufwärmungen und fünf Messungen je Fall. Die Klasse ist ohne `-Dkc.perf.local=true` deaktiviert. Niemals auf eine entfernte Datenbank umkonfigurieren. Auf diesem Rechner war zusätzlich der explizite Byte-Buddy-javaagent nötig; der genaue getestete Befehl steht im Rohbeleg. Bei Dateisynchronisationsproblemen aus einer frischen Quellkopie unter /private/tmp bauen.

## Deployment und Rücknahme

Vor Freigabe: separate Commits prüfen; lokale Snapshot-Basis enthält bereits zuvor vorhandene Änderungen und ist kein freigegebenes Gesamtpaket. Nur die beiden fachlichen Änderungen (PERF-001 und Diagnose) in den vorgesehenen Release-Stand übernehmen, dort Tests/Build wiederholen und den normalen dokumentierten Releaseprozess verwenden. Keine pauschale Übertragung der gesamten Auditkopie. Der produktive Stand muss vor Deployment mit dem Release-Artefakt abgeglichen werden.

Nach expliziter Freigabe: Backend-/Frontend-Artefakte im normalen Releaseprozess bereitstellen, Messwerte wie oben setzen und reguläre echte Speichervorgänge beobachten. Keine Nginx-Änderung für diese Backendlogs notwendig. Benutzer-VPN war instabil; vor operativem Zugriff einen stabilen administrativen Zugang sicherstellen.

Rücknahme der Diagnose: `KC_PERFORMANCE_ENABLED=false` und Backend regulär neu starten; Frontend-Build ohne `VITE_KC_PERFORMANCE=true` zurücknehmen. Bei einem Fehler vorheriges freigegebenes Artefakt über den normalen Rollbackprozess einsetzen. Keine DB-Rückmigration erforderlich. PERF-001 möglichst unabhängig von der Diagnose beibehalten.

## Wiederholbarer ADMIN-Test

Für einen selbständig ablaufenden Vergleich mit gespeicherter Historie siehe [ADMIN-Vergleich](ADMIN-VERGLEICH.md). Dieser neue Funktionsumfang hat eine eigene Ergebnistabelle und eine ausdrücklich ausgelöste EKC-Testkopie; die bisherigen passiven Messlogs bleiben davon unabhängig.
