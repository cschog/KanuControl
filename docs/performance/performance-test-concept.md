# Reproduzierbares Testkonzept

Performance-/Last-/Schreibtests erst nach Freigabe auf DEV/TEST. Der bereits ausgeführte lokale Unit-Regressionstest prüft ausschließlich den fachlichen Namens-/Entwurfsfehler und ist kein Lasttest.

## Lokaler fachlicher Nachweis

Bestehender `ProgrammentwurfSpeicherungTest.saveOmittedAndClear`: 1 Test grün. Ergänzt in der Auditkopie: `renameMustPreserveOmittedProgramDraft`. Vorbelegter Titel/Inhalt, Update nur mit neuem Namen; Erwartung: Entwurf erhalten. Ergebnis: 2 Tests, 1 Failure, Titel tatsächlich null. Dadurch ist eine Lücke des bestehenden Tests gezeigt: Er prüft ausgelassene Entwurfsfelder nur ohne mitgesendeten Namen.

Reproduktion aus dem lokalen Audit-Arbeitsverzeichnis:

```bash
tools/maven/bin/mvn -o -f source/kanucontrolServer/pom.xml   -DargLine=-javaagent:/Users/chris/.m2/repository/net/bytebuddy/byte-buddy-agent/1.17.8/byte-buddy-agent-1.17.8.jar   -Dtest=ProgrammentwurfSpeicherungTest test
```

Expliziter Javaagent vermeidet in dieser Sandbox fehlschlagendes Mockito-Self-Attach. Initialer Testlauf scheiterte an dieser Umgebungseinschränkung; der anschließende Lauf mit Agent funktionierte. Keine Produktionsdatenbankverbindung durch diesen Mock-Test.

## Matrix und Durchführung nach Freigabe

- Repräsentative synthetische Mandanten, jeweils 10/30/50/100/250 Teilnehmer, kleine/große Finanz- und Dokumentenmengen. Originaldaten nur geeignet anonymisiert.
- Identische TEST-Infrastruktur, JDK, DB-Parameter und Datensnapshots pro Vergleich. Alte Version nur auf separatem kompatiblem TEST-Schema; niemals gegen PROD starten.
- Je Aktion getrennt Kaltstart dokumentieren; danach z. B. 10 Warmups und mindestens 100 verwertbare Wiederholungen für P95. P99 erst mit ausreichend großer Stichprobe; Anzahl und Streuung immer berichten.
- Reine Updateaktion, Gesamtdauer bis UI bedienbar, API-/SQL-Zahl, INSERT/UPDATE/DELETE, DB-/Backendzeit, Payloadbytes, Poolwartezeit, CPU/Heap/GC messen.
- Einzelbenutzer zuerst; anschließend realistische parallele Sessions nach ausdrücklicher Lasttestfreigabe. Auditzeilenkonkurrenz separat für eine Sitzung mit parallelen GETs prüfen.
- Planung zweimal unverändert laden: tatsächliche DML zählen und fachlich geforderte Automatik prüfen. Dirty Checking respektieren.
- Veranstaltung Name/Leiter/Entwurf einzeln und kombiniert; Bulk-Teilnehmer, Rollen, Beiträge, Zahlungen/Nachweise, Planungspositionen, Simulation, Abrechnungspositionen, Belege, Reisekosten, Upload/PDF und Kopieren jeweils separat.
- Außerhalb KJFP: Fahrten/Kilometer mit F Fahrten und B Booten; Personen-/Mitglieder-/Vereinslisten, Vermietung/Abrechnung/Umsatzjahre, WordPress, Zählerimport, Auth-/Tenantwechsel und Schedulerüberlappung.

## Abnahme und CI

Fachliche Assertions auf Daten und Berechtigungen zusätzlich zu Query-/Zeitbudgets. Relative Vorher/Nachher-Werte auf vergleichbarer Maschine; keine fragilen Millisekundenassertions in Unit-Tests. Deterministische Integrationsprüfungen für Querywachstum und unveränderte Writes bevorzugen. Regressionsbudget zunächst aus realer Baseline festlegen; Aktionsziele aus Auftrag nur Orientierung (einfaches Lesen 200 ms, einfaches Backend-Speichern 300 ms, komplex 750 ms, UI insgesamt 1000 ms, KJFP-Berechnung 1500 ms).

CI kann kleine synthetische Query-Budgettests ausführen; größere Zeit-/Lastmessung getrennt geplant auf TEST. Ergebnisse enthalten Commit, DB-Migration, Datenmenge, Warmup, N, Median/P95, Fehler und Ressourcenprofil. Keine geplante Automation oder Lasttests in diesem Audit eingerichtet.
