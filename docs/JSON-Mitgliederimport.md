# JSON Export und Mitgliederimport

In der Personenliste erzeugt **Auswahl → JSON exportieren** eine wieder importierbare Datei. **JSON importieren** öffnet denselben fünfstufigen Dialog wie **Teilnehmer aus JSON importieren** in der gemeinsamen beziehungsweise KJFP-Teilnehmerverwaltung. Der bestehende CSV-Vereinsimport und die CSV-Endpunkte bleiben erhalten.

## Bestandsanalyse und Umsetzung

Im Ausgangsstand existierte ausschließlich der CSV-Import mit `dryRun`, kein JSON-Mitgliederformat. Die JSON-Erweiterung nutzt die bestehenden `PersonService`, `MitgliedService`, `TeilnehmerService`, `KjfpTeilnehmerService`, `PersonMapper` und `PersonDataStatusService`. Die vorhandenen CSV-Endpunkte verlangen `verein:write`; die neuen Endpunkte verwenden das bestehende Rollenmodell ADMIN/KJFP/FAHRTEN.

Die Erweiterung besteht aus einer gemeinsamen Analyse-/Ausführungspipeline, einem gemeinsamen React-/MUI-Dialog und den Einstiegen in Personen-, Vereins- und Teilnehmerverwaltung. Personen, Vereinsmitgliedschaften und Teilnahmen werden getrennt behandelt. Die einzige neue Datenbanktabelle ist das Importprotokoll; bestehende fachliche Tabellen und das CSV-Format werden nicht verändert.

## Ablauf

1. JSON-Datei auswählen; regulär können fehlende Mitgliedschaften angelegt werden. Beim Einstieg aus einer Veranstaltung ist dies standardmäßig ausgeschaltet.
2. Analyse prüfen: neue, identische, abweichende, mehrdeutige, unvollständige und fehlerhafte Zeilen. Bis zur Durchführung gibt es keine Datenbankänderungen, auch keine persistierte Vorschau.
3. Globale Strategie für eindeutige vorhandene Personen wählen und Entscheidungen einzeln anpassen. Standard ist unverändertes Verwenden. Feldvergleich erlaubt gezielte Übernahme; leere Werte löschen keine vorhandenen Werte. Ergänzen füllt nur leere Felder. Mögliche Dubletten verlangen bei Neuanlage eine ausdrückliche Bestätigung.
4. Optional die aktive Veranstaltung wählen, KJFP-Zuordnung und Rollen konfigurieren und einzelne Personen ausschließen. Dies ist unabhängig von der Mitgliedschaftsanlage. Übersprungene Personen werden niemals zugeordnet.
5. Zusammenfassung prüfen und **Import durchführen** wählen. Anschließend sind Ergebnisübersicht und CSV-Ergebnisdownload verfügbar.

Zurückgehen erhält die Auswahl. Tabellen sind durchsuchbar, filterbar, sortierbar und auf 25 Zeilen pro Seite begrenzt. Im mobilen Dialog kann die Tabelle horizontal gescrollt werden.

## Dateiformat

Die Version bezeichnet den Aufbau der Datei, nicht die Anwendungsversion. Der Import unterstützt Version 1 und lehnt unbekannte Versionen ausdrücklich ab.

```json
{
  "format": "KanuControl-Personen",
  "version": 1,
  "personen": [
    {
      "person": {
        "vorname": "Erika",
        "name": "Beispiel",
        "geburtsdatum": "2001-05-12",
        "sex": "W",
        "email": "erika@example.org",
        "strasse": "Beispielstraße 1",
        "plz": "52062",
        "ort": "Aachen",
        "countryCode": "DE",
        "aktiv": true
      },
      "vereine": [
        { "name": "Beispielverein", "abk": "BV", "hauptVerein": true }
      ]
    }
  ]
}
```

Vor dem Export kann zwischen **Basisdaten ohne Bankverbindung und Telefonnummern, mit eFZ** (Vorgabe im Dialog) und **allen Personendaten einschließlich Bankverbindung und eFZ** gewählt werden. Beide Varianten enthalten Stammdaten, Adresse, E-Mail, Vereinszuordnungen und das eFZ-Datum. Die Basisvariante enthält keine Felder `bankName`, `iban`, `bic`, `telefon` oder `telefonFestnetz`; das Backend entfernt sie vor der Übertragung. Vollständige Exporte enthalten alle von `PersonSaveDTO` unterstützten Personenfelder. Beide Varianten verwenden unverändert Dateiversion 1 und sind wieder importierbar; fehlende Bank- und Telefonfelder löschen beim Aktualisieren keine vorhandenen Werte. Der Exportendpunkt unterstützt den Queryparameter `scope=BASIC` beziehungsweise `scope=FULL`. Für bisherige API-Aufrufer ohne Parameter bleibt `FULL` erhalten. Mitgliedschaften werden separat über Vereinsname und Kürzel beschrieben. Technische Personen-, Mitgliedschafts- und Vereins-IDs werden nicht exportiert; entsprechende fremde Personenfelder werden beim Einlesen ignoriert. JSON-Dateien früherer Importversionen gibt es im Ausgangsstand nicht.

Vorhandene Personen werden anhand normalisiertem Vor-/Nachnamen und Geburtsdatum gesucht. Vereinszugehörigkeiten unterstützen die Unterscheidung gleichnamiger Treffer. Gleiche Namen mit abweichendem Geburtsdatum werden zur ausdrücklichen Klärung angeboten. Wiederholte Namen in der Datei werden vorsichtig als mögliche Dubletten gekennzeichnet, auch wenn verschiedene Geburtstage vorliegen. Fehlerhafte einzelne Zeilen können ausdrücklich übersprungen werden; syntaktisch ungültiges JSON wird als Datei abgelehnt.

Ein optionaler Zielverein ersetzt für die neu anzulegenden Mitgliedschaften die Vereinsauswahl aus der Datei. Ohne Zielverein müssen die exportierten Vereinsnamen und Kürzel im Zielmandanten eindeutig vorhanden sein. Vereine werden nicht automatisch angelegt. Bereits bestehende Mitgliedschaften und Hauptvereine bleiben unverändert. Bei einer neuen Person wird die erste importierte Mitgliedschaft Hauptverein; die Reihenfolge bevorzugt den exportierten Hauptverein.

## Backend und Sicherheit

| Operation | Endpunkt |
|---|---|
| Auswahl exportieren | `POST /api/mitglieder-json/export` mit Personen-ID-Liste aus dem aktuellen Mandanten |
| Zulässige aktive Veranstaltungen | `GET /api/mitglieder-json/veranstaltungen` |
| Analyse und Bestätigungsvorschau | `POST /api/mitglieder-json/preview` mit Dokument, Entscheidungen und Optionen |
| Geprüfte Vorschau durchführen | `POST /api/mitglieder-json/execute` mit `previewId` |

Alle Operationen prüfen Anmeldung, Rolle und aktuellen Mandanten serverseitig. Mitgliedschaften erfordern ADMIN oder KJFP. FAHRTEN kann Personen ohne Mitgliedschaftsanlage und zulässige Fahrtenzuordnungen importieren. KJFP-Zuordnungen erfordern ADMIN oder KJFP. Der Export beschränkt sich auf die im Personenbereich sichtbaren Personen des aktuellen Schemas.

Die Ausführung akzeptiert ausschließlich ein serverseitig hinterlegtes, an Benutzer und Mandant gebundenes Vorschauticket. Sie prüft die Daten erneut und läuft in einer Transaktion. Ein PostgreSQL-Advisory-Lock serialisiert Importe pro Mandant; vorhandene Personen, Veranstaltung und vorhandene Abrechnung werden zusätzlich gesperrt. Veränderte Personen-, Mitgliedschafts-, Kandidaten-, Teilnahme- oder Veranstaltungsdaten machen eine neue Vorschau erforderlich. Derselbe Vorschauauftrag kann nicht mehrfach ausgeführt werden. Ein erneuter Dateiimport verwendet vorhandene Entitäten, sofern keine bewusste Dubletten-Neuanlage gewählt wird.

Neue KJFP-Teilnahmen verwenden die vorhandenen Services und Datenstatusprüfungen. Altersfehler bei Mitarbeiterrollen blockieren die Ausführung. Fehlende Teilnehmerdaten und eFZ-Hinweise bleiben entsprechend der bestehenden Anlagefunktionen nachträglich ergänzbar und werden in der Vorschau angezeigt. Bestehende Teilnehmer werden vollständig unangetastet gelassen, auch wenn sie bisher nicht zur KJFP-Fachverwaltung gehören. Beitragsermittlung und Förderfähigkeit verwenden weiterhin die bestehenden Fachservices; der Import setzt keine eigene Förderzusage und verändert keine Zahlungsdaten.

## Grenzen und Betrieb

- Das Personenmodell besitzt kein dauerhaftes Schätzkennzeichen für Geburtsdaten. Ein optionales `geburtsdatumGeschaetzt: true` in einer Importzeile bewirkt einen Vergleich nach Geburtsjahr und einen Hinweis; das Kennzeichen wird nicht gespeichert.
- Das Mitgliedschaftsmodell besitzt keine Mitgliedsnummer. Eine optionale `mitgliedsnummer` wird angezeigt und mit einem Hinweis versehen, aber weder zur automatischen Identifikation verwendet noch gespeichert.
- Die normale Teilnehmerrolle ist im vorhandenen Modell `null`, Mitarbeiter ist `M`. Eine neue Leitung wird ausschließlich über die bestehende Leiterauswahl gesetzt, damit der Import keine vorhandene Leitung oder Teilnehmerrolle ändert.
- Die Veranstaltungsauswahl folgt `aktiv` und den Modulkennzeichen. Veranstaltungen mit abgeschlossener Abrechnung werden ausgeschlossen. Einen zusätzlichen Stornierungsstatus gibt es im Veranstaltungsmodell nicht.
- Der Dialog nimmt Dateien bis 10 MB an; das Backend begrenzt den Import auf 5000 Personen. Die Analyse lädt die sichtbaren Personen des aktuellen Mandanten zur normalisierten Suche. Eine produktionsnahe Lastmessung für sehr große Mandanten steht aus.
- Vorschauen liegen höchstens 30 Minuten im Speicher und werden regelmäßig bereinigt. Pro Benutzer/Mandant gilt die zuletzt erstellte Vorschau; insgesamt sind 64 gleichzeitig offene Vorschauen erlaubt. Ein Serverneustart erfordert eine neue Analyse. Bei mehreren Backendinstanzen muss die Vorschau samt Ausführung auf dieselbe Instanz gelangen, beispielsweise über bestehendes Loadbalancer-Routing.
- Die Sperre serialisiert Importvorgänge; sie ist keine allgemeine Sperre für jede bestehende Personenanlage außerhalb dieses Importwegs. Ein globaler normalisierter Unique-Index wird wegen möglicher Bestandsdubletten nicht eingeführt.

Vor dem Einsatz Backend und Frontend gemeinsam bereitstellen. Die Tenant-Liquibase-Migration `20261129-02-member-import-audit.xml` legt `member_import_audit` an. Sie nutzt die vorhandenen `Auditable`-Spalten für Zeitpunkt und Benutzer und speichert nur Zähler und Ergebnisstatus im jeweiligen Mandantenschema. Fehlgeschlagene bestätigte Durchführungen werden separat protokolliert. JSON-Inhalte werden nicht in Importlogs geschrieben. Weitere Konfigurationsschlüssel sind nicht erforderlich.

## Prüfungen

`MemberTransferServiceTest` prüft Importstrategien, Feldschutz, leere Werte, normalisierte Identifikation, mehrdeutige Treffer, Dateidubletten, ausdrückliche Neuanlage, geschätzte Daten, technische IDs, fehlerhafte Zeilen, Mitgliedschaften, Rollen, Warnungen, Berechtigungen, Vorschautickets und Änderungskonflikte.

`MemberTransferIntegrationTest` verwendet echte PostgreSQL-Transaktionen für Rundlauf und Wiederholung, Mitgliedschaftserhalt, Hauptvereinschutz, Teilnehmerimport ohne Mitgliedschaft, individuelle Veranstaltungsausschlüsse, unveränderte Teilnehmerdaten, Rollback nach einem späten Datenbankfehler, zwischenzeitliche Änderungen und getrennte Mandantenschemas.

`MemberTransferHttpSecurityTest` prüft die produktive HTTP-Sicherheitskette für ADMIN/KJFP/FAHRTEN, andere Rollen und fehlende Anmeldung. Die Browserprüfung `tests/member-json/check.mjs` testet den tatsächlichen Dialog einschließlich Dateiprüfung, Abbruch, Zurücknavigation, Feldwahl, Rollen, Veranstaltungsausschluss, Ausführungsschutz, Ergebnisdownload, Suche, Pagination und mobiler Darstellung. Sie ist in `npm run test:kjfp` integriert.

Die Backendtests können mit einer dedizierten lokalen PostgreSQL-Testdatenbank ausgeführt werden:

```sh
mvn test '-Dtest=MemberTransfer*Test,Person*Test,Mitglied*Test,Teilnehmer*Test,Csv*Test,KjfpHttpSecurityTest,TestTenantDataSourceTest' \
  -Dspring.datasource.url='jdbc:postgresql://127.0.0.1:55449/kanu_json_test?currentSchema=kanu' \
  -Dspring.datasource.username=kc_json_test -Dspring.datasource.password=
```

Das Schema `kanu` muss in dieser ausschließlich für Tests verwendeten Datenbank existieren. Die PostgreSQL-Integrationstests verwenden das eigene Schema `member_import_test`; der Mandantentest legt zusätzlich ein zufälliges Schema an und entfernt es wieder. Nicht parallel gegen dieselbe Testdatenbank ausführen. Builds: `mvn -DskipTests package` und `npm run build`.
