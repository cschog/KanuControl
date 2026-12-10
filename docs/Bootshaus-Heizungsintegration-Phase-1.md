# Bootshaus-Heizungsintegration: Analyse und Implementierungsplan

Stand: 05.12.2026. Status: Phase 1 abgeschlossen; Architekturvorschläge zur Abstimmung, keine Freigabe zur Umsetzung oder Aktivierung.

## 1. Auftrag und untersuchter Stand

Untersucht wurde das vom Auftrag benannte gemeinsame Repository mit `kanucontrolServer/` und `kanucontrolClient/` unter `/Volumes/Merlin_Daten/Chris_Daten/Projects/Kanu/KanuControl`, Commit `857dd134d3b9e7629ef7be8ac2377cc28ee820ca` (zu Beginn sauberer Arbeitsstand). Das Backend verwendet laut POM Java 21 und Spring Boot 3.5.16. Der eingefügte Auftrag beschränkt die aktuelle Arbeit ausdrücklich auf Analyse und Planung.

Die folgenden Quellpfade sind relativ zu diesem Repository. Es wurden weder TEST/PROD noch Datenbanken oder Home Assistant angesprochen. Aussagen zum tatsächlichen Datenbestand, HA-Konfigurationsdateien und Verhalten der Weishaupt bei HA-Ausfall sind daher ausdrücklich offen. Die vorhandenen HA-Entitäten und Parameter sind Angaben aus dem Auftrag, keine vor Ort verifizierten Befunde. Keine Implementierung, Migration, Zugangsdatenanlage oder Heizungsänderung gehört zu dieser Phase.

## 2. Befunde im bestehenden Code

### Vermietungsmodell

- `kanucontrolServer/src/main/java/com/kcserver/vermietung/entity/Buchung.java`: genau ein `Mietobjekt`, mehrere `BuchungMietbereich`, Status als Enum; `anreise` und `abreise` als nicht-nullfähige `LocalDateTime`. Die Buchung enthält personenbezogene und finanzielle Daten und darf deshalb nicht als bestehendes DTO für die Integration wiederverwendet werden.
- `entity/BuchungMietbereich.java` im selben Paket: Verknüpfung von Buchung und Bereich, eindeutig pro Paar; enthält zusätzlich Preis- und Mengeninformationen. Es gibt keine eigenen Nutzungszeitintervalle pro Bereich.
- `entity/Mietbereich.java`: gehört genau einem Objekt; besitzt derzeit kein Heizungsmerkmal. Neben Voraussetzungen für Direkt-/Airbnb-Buchungen existiert eine rekursive Belegungszusammensetzung (`belegteMietbereiche`). Eine Sammelbuchung kann somit Komponenten belegen, ohne dass diese zwingend eigene Buchungspositionen sind.
- `entity/MietbereichEigenschaft.java`: frei benannte Eigenschaften mit Enum-Typ einschließlich BOOLEAN, deren Wert jedoch als String gespeichert wird. Für eine sicherheitsrelevante feste Semantik ungeeignet: keine eindeutige maschinenlesbare Kennung, freie Bezeichnungen, mögliche Mehrfacheinträge. Deshalb eigenes typisiertes Feld statt Eigenschaft mit bestimmtem Namen.
- `entity/Mietobjekt.java`: optionale `LocalTime anreisezeit/abreisezeit`, keine Objektzeitzone; außerdem wiederkehrende Vermietungen. `Buchung.isUnbefristet()` erkennt den Sentinel 31.12.3000 14:00.
- `enumtype/Buchungsstatus.java`: enthält zusätzlich zum Auftrag `ABRECHENBAR`. Auch dieser Status muss ausgeschlossen werden. Filter immer positiv auf `BESTAETIGT`, keine Ausschlussliste.
- `repository/BuchungRepository.java`: vorhandene Abfragen verwenden bereits die strikte Überschneidung `anreise < bis AND abreise > von`. Dashboard-Abfragen laden teils Mieter oder komplette Entities; sie sind für den minimalen Export nicht zu verwenden.
- `service/BuchungService.java`: Detailabruf kann eine abgelaufene bestätigte Buchung in einen Folgestatus überführen und speichern. Die neue Integration darf diesen Servicepfad nicht aufrufen. Rein lesender eigener Abfragepfad erforderlich.

### Zeiten und Altbestand

`service/BuchungService.pruefeBuchungszeiten()` fordert für reguläre neue/geänderte Buchungen Standardzeiten des Objekts, explizite Buchungszeitpunkte und ein positives Intervall; Jahresmieten nehmen einen Sonderpfad. `service/AirbnbImportWorker.java` kombiniert Kalenderdaten mit den Standardzeiten des Objekts. Der Client initialisiert Zeiten in `hooks/useBuchungForm.ts`; sein Hilfsverfahren verwendet bei fehlender Standardzeit zunächst Mitternacht, während die Formularoberfläche die Neuanlage dann einschränkt. Das ist kein Nachweis der fachlichen Richtigkeit alter Daten.

Wesentlich: `db/changelog/changes/20261101-01-buchung-anreise-abreise-standardzeiten.xml` setzt **für alle damals vorhandenen Buchungen** die Uhrzeiten aus dem Mietobjekt neu und verwendet bei fehlenden Objektzeiten 16:00 (Anreise) bzw. 14:00 (Abreise). Die Spalten sind `TIMESTAMP WITHOUT TIME ZONE`. Aus einem heute gespeicherten Wert allein ist die ursprüngliche Herkunft nicht sicher feststellbar. Nicht behaupten, dass alle Buchungen individuell bestätigte Uhrzeiten enthalten.

Fachlicher Vorschlag vor Phase 2: gespeicherte eindeutige Zeiten als Buchungszeitpunkte verwenden, aber betroffene Altbuchungen vor Aktivierung anhand Datenprüfung und gegebenenfalls Backup/Migrationshistorie fachlich bestätigen oder korrigieren. Fehlende, nicht positive oder wegen Zeitumstellung uneindeutige Intervalle niemals still ersetzen oder aus dem Export entfernen. Der gesamte betroffene Abruf scheitert mit einem stabilen Datenqualitätsfehler; HA behält seinen letzten gültigen Bestand. Keine neue pauschale 16-/14-Uhr-Regel. Tatsächliche Anzahl betroffener Datensätze ist noch unbekannt. Mitternacht allein beweist keinen Fehler.

### Authentifizierung und Mandantengrenze

`vermietung/zaehlerimport/MeterImportSecurity.java` hat eine eigene zustandslose Security-Chain mit `@Order(1)` für `/api/integrationen/zaehler-import` und Unterpfade. Nur POST am exakten Pfad ist erlaubt. Header `X-KC-Import-Key`, Prüfung der Schlüssellänge und SHA-256-Abgleich mit `MessageDigest.isEqual`, Principal `ha-meter-import`, ausschließlich `ROLE_METER_IMPORT`, `Cache-Control: no-store`; SecurityContext wird bereinigt. Controller erzwingt zusätzlich die Rolle.

`MeterImportConfig` bindet genau einen Mandanten und freigegebene Zähler an diesen Zugang; keine allgemeine Maschinenkontenverwaltung. `MeterImportService` prüft die Bindung erneut und greift mit eigener JDBC-Transaktion explizit auf das konfigurierte Schema zu. Er nutzt nicht das normale JPA-Tenant-Routing. Mehrere Mandanten werden vom heutigen einzelnen Konfigurationssatz nicht abgedeckt.

`core/config/SecurityConfig.java` schützt sonstige APIs per JWT; `core/tenancy/JwtTenantFilter.java` erwartet JWT und setzt TenantContext. Der Zählerimport ist explizit ausgenommen. Ein zusätzlicher Key-Endpunkt benötigt die gleiche kontrollierte Ausnahme, sonst kann der Tenant-Filter einen gültigen Schlüsselzugriff ablehnen. Filterregistrierung und Bereinigung müssen auch außerhalb isolierter MockMvc-Tests geprüft werden.

`application.properties` sieht Umgebungsvariablen für den Zählerimport vor. `application-prod.properties` enthält dagegen auch einen fest eingetragenen Hash und Mandanten-/Zählerbindungen; dort ist der Import im Quellstand deaktiviert. Kein Klartextschlüssel wurde in den untersuchten Klassen gefunden; keine Aussage über das gesamte Repository oder den Laufzeitstand. Für die neue Integration ausschließlich externe Konfiguration einschließlich Hash, keine Übernahme bestehender Werte.

### Verwaltung und Konventionen

`controller/MietbereichController.java`: `/api/vermietung/objekte/{mietobjektId}/bereiche`, Rollen ADMIN/VERMIETUNG. `service/MietbereichService.java` mappt manuell bei create, update und toDTO. Alle drei Wege sind zu ergänzen.

Die Verwaltungs-API nutzt `ApiResponse<T>` mit `{data,warnings}`. Der existierende Zähler-Maschinenendpunkt liefert dagegen ein direktes minimales Resultat. Empfehlung: auch für den neuen Maschinenvertrag direkte Antwort, ausdrücklich dokumentiert; Pfad wie bisher deutsch unter `/api/integrationen`.

## 3. Architekturentscheidungen (vorgeschlagen)

### ADR-H01: KanuControl exportiert ausschließlich Daten

Keine HA-Verbindung, Schaltbefehle oder Heizphasenberechnung im Server. HA bleibt Eigentümer der Regelung und der lokalen Ausfallsicherheit. Buchungsbeginn/-ende werden unverändert exportiert, weder durch Buchungspuffer noch Vorheizdauer erweitert.

### ADR-H02: Heizungsrelevanz am Mietbereich

Neues Feld `Mietbereich.heizungsrelevant`, Datenbank `mietbereich.heizungsrelevant BOOLEAN NOT NULL DEFAULT FALSE`. Kein Backfill anhand von Namen und keine automatische Aktivierung vorhandener Bereiche. Camping bleibt false, sofern nicht ausdrücklich anders konfiguriert. Eine Buchung ist relevant, wenn mindestens eine tatsächlich gebuchte Position auf einen entsprechend markierten Bereich zeigt. Die Antwort enthält nur die heizungsrelevanten gebuchten Bereichs-IDs, dedupliziert und sortiert.

Aktuelle Bereichskonfiguration gilt beim nächsten erfolgreichen Abruf auch für bestehende Buchungen; kein Snapshot im Buchungsdatensatz. Änderungen der Heizungsrelevanz bewusst als betriebswirksam kenntlich machen.

**Abstimmung nötig:** Soll eine lediglich über `belegteMietbereiche` belegte Komponente Heizbedarf auslösen? Vorschlag für die erste Version: nur explizite Buchungspositionen, Sammelbereiche selbst passend markieren. Damit bleibt die Regel einfach und entspricht dem Auftrag „gebuchte Mietbereiche“. Wenn Komponenten ebenfalls zählen sollen, muss dies vor Umsetzung einschließlich Antwortsemantik und Zyklusbehandlung vereinbart werden. Voraussetzungen sind ebenfalls kein impliziter Heizbedarf.

### ADR-H03: Separater Maschinenzugang mit Objektbindung

Wiederverwendung des technischen Musters, nicht des Import-Schlüssels oder seiner Schreibrolle. Neue Komponenten im Paket `com.kcserver.vermietung.heating`: `HeatingIntegrationConfig`, `HeatingIntegrationSecurity`, `HeatingBookingsController`, `HeatingBookingsService`, `HeatingBookingsQuery`, explizite Response-Records.

Eigene Security-Chain mit `@Order(2)` ausschließlich für den neuen Pfad und seine Unterpfade, nur GET am exakten Pfad; alle anderen Methoden/Unterpfade denyAll. Header `X-KC-Heating-Key`; Rolle `ROLE_HEATING_READ`, Controller mit passendem `@PreAuthorize`. Bestehende allgemeine JWT-Chain bleibt nachgeordnet. Weder Zählerimport-Schlüssel noch Benutzer-/Admin-JWT allein gewähren Zugriff. Heizschlüssel darf außerhalb dieses Pfads keinerlei Rechte vermitteln.

Für Erweiterbarkeit Konfiguration als Liste benannter Zugänge: `enabled=false` als Gesamtschalter; je Zugang technische ID, eigener SHA-256-Hash, exakt ein validierter Tenant, nichtleere Positivliste erlaubter Mietobjekt-IDs und gültige `zone` (EKC: Europe/Berlin). Startvalidierung gegen leere/ungültige Bindungen und doppelte Schlüssel-Hashes. Schlüssel mit mindestens 256 Bit Zufall, nur extern speichern; HA später via secrets. Kein selbst gewählter Tenant im Request. Rotation durch kontrollierte externe Aktualisierung; bei Bedarf zwei zeitlich begrenzt überlappende Zugänge. Keine Adminrollen und keine neuen Keycloak-Rollen erforderlich.

Jeder gültige Schlüssel erzeugt einen unveränderlichen internen Zugriffskontext. Keine Mandanten-, Schema- oder Objektwerte aus fremden Headers übernehmen. Nach Abschluss/Fehler Security- und gegebenenfalls TenantContext bereinigen. Keine automatische Mandantenanlage über diesen Endpunkt.

### ADR-H04: Explizite minimale JDBC-Leseabfrage

Anlehnung an die bestehende sichere Schemaadressierung: `TenantSchemaName.quoted()` nur auf den authentifizierten Konfigurationswert anwenden; alle sonstigen Werte als SQL-Parameter. Eigene read-only Transaktion mit konsistentem Snapshot (bei mehreren Abfragen REPEATABLE READ) und Rücksetzen aller Connection-Eigenschaften. Kein Ändern eines ungeprüften search_path; keine Auswahl eines Default-Mandanten. Keine Nutzung des schreibenden Buchungsdetail-Service.

Abfrage auf `buchung`, `buchung_mietbereich`, `mietbereich`; nur IDs, Zeiten, Heizungsmerkmal. Objekt-Positivliste erzwingen und Objektzugehörigkeit der Bereiche zusätzlich prüfen. Filter ausschließlich BESTAETIGT und markierte Bereiche. Keine Personen-/Finanztabellen laden. Die JDBC-Lösung umgeht JPA-Mandantenfilter absichtlich; die explizite Mandantenbindung muss daher durch PostgreSQL-Integrationstests belegt werden. Connection-readOnly ersetzt die Autorisierung nicht.

## 4. Konkreter API-Vertragsvorschlag

`GET /api/integrationen/heizung/buchungen`

Header: `X-KC-Heating-Key: <extern gespeicherter Schlüssel>`, `Accept: application/json`. Über Internet ausschließlich HTTPS; Absicherung am vorhandenen Reverse Proxy prüfen, keine Weiterleitung von Schlüsseln über HTTP. Schlüssel weder in URL noch Logs. Kein CORS-Bedarf für HA.

| Parameter | Vertrag |
| --- | --- |
| `from` | optional, ISO-8601 mit explizitem Offset, z.B. `2026-12-10T12:00:00+01:00` |
| `to` | optional, gleiches Format; nur gemeinsam mit from zulässig |
| `rentalObjectId` | optional, positive Ganzzahl, muss im Zugriffskontext freigegeben sein |

Ohne Zeitraum: `from=now` einer injizierten Clock, `to=from` plus 30 Kalendertage in der Zugangszeitzone. Damit kann die reale Dauer beim Zeitwechsel von 720 Stunden abweichen. Mit Zeitraum: `from < to`, maximale reale Dauer 90 Tage als vorgeschlagene Ressourcengrenze. Pluszeichen in Query-Offsets URL-kodieren (`%2B`); UTC `Z` ist ebenfalls erlaubt. Unbekannte oder mehrfach vorkommende Parameter ablehnen. Einzelne Zeitgrenze, fehlender Offset, ungültige IDs und Überschreitung der Grenze ergeben 400.

Fenster ist halboffen `[from,to)`. Ergebnis enthält relevante Buchungen mit `start < to AND end > from`, also bereits laufende Buchungen vollständig. Originalintervalle nicht am Fenster abschneiden. Zeitfilter nach eindeutiger Umrechnung auf Instants anwenden; eine lokale SQL-Vorfilterung muss bei Zeitwechseln ausreichend breite Kandidaten liefern und darf nicht allein maßgeblich sein. Abgeschlossene und genau an from endende Buchungen fehlen. Stabil sortieren nach start, bookingId. Keine Pagination und kein stilles Abschneiden; Ressourcenlimitüberschreitung muss als Fehler erkennbar sein.

Erfolg 200, `Content-Type: application/json`, `Cache-Control: no-store`:

```json
{
  "generatedAt": "2026-12-10T12:00:00+01:00",
  "windowFrom": "2026-12-10T12:00:00+01:00",
  "windowTo": "2027-01-09T12:00:00+01:00",
  "bookings": [
    {
      "bookingId": 4711,
      "rentalObjectId": 1,
      "rentalAreaIds": [1, 2],
      "start": "2026-12-11T16:00:00+01:00",
      "end": "2026-12-13T16:00:00+01:00",
      "heatingRelevant": true
    }
  ]
}
```

Dies ist die vollständige JSON-Wurzel ohne `data`-Wrapper. Typen: IDs positive Long-Werte, Bereiche nichtleeres Array eindeutiger IDs; Zeitfelder OffsetDateTime, heatingRelevant boolesch und in diesem gefilterten Feed immer true. HA darf IDs nicht durch verlustbehaftete Zahlenkonvertierung verändern. Keine Buchungsnummern, Freitexte, Namen, Kontakte oder Zahlungsdaten. `updatedAt` zunächst weglassen: Buchungs-Auditzeit allein deckt Bereichsänderungen nicht zuverlässig ab. `generatedAt` ist Erstellungszeit des konsistenten Snapshots, kein Änderungs-Cursor.

**Leerer Erfolg:** identische Metadaten und `bookings: []`. Nur ein vollständig validierter 200-Body ersetzt den bisherigen Cache atomar. Neue Snapshot-Liste ersetzt die alte vollständig; dadurch wirken Stornierungen, Statuswechsel, Bereichsänderungen und Löschungen ohne Delta-Protokoll. Kein 204 und zunächst keine 304/ETag-Logik.

Fehlervertrag für den Integrationspfad einheitlich in Filter und Controller herstellen, unabhängig vom allgemeinen Exception-Handler:

```json
{"error":{"code":"BOOKING_TIME_INVALID","message":"Buchungszeiten müssen fachlich geklärt werden."}}
```

Keine Buchungsliste in Fehlerantworten. 400 INVALID_QUERY, 401 UNAUTHORIZED bei fehlendem/falschem Schlüssel oder deaktiviertem Zugang, 403 FORBIDDEN für nicht erlaubtes Objekt/Verfahren, 422 BOOKING_TIME_INVALID für unauflösbare Datenzeiten, 503 INTEGRATION_UNAVAILABLE bei fehlender konfigurierte Ressource/Schema oder Datenbankausfall. Technische unerwartete Fehler 500 INTERNAL_ERROR mit neutraler Meldung. Keine SQL-, Schema-, Key- oder personenbezogenen Details in Antworten. Für gültige Bindungen mit inzwischen gelöschtem Objekt kein irreführendes leeres 200 liefern.

### Zeitzonen und Planungshorizont

Gespeicherte LocalDateTime-Werte als lokale Zeit in der konfigurierten Zugangszeitzone interpretieren, nicht in der Serverzeitzone. Für jeden Zeitpunkt `ZoneRules.getValidOffsets()` prüfen: genau ein Offset ist eindeutig; null (Sommerzeitlücke) oder zwei (Winterzeit-Doppelstunde) ergeben nach diesem Vorschlag 422 statt Java-Standardkorrektur. Fachliche Auflösung oder explizite Offset-Speicherung ist vor Freigabe zu entscheiden. Keine globale Typmigration bestehender Buchungen für diese erste Integration.

Wenn künftig ein Mietobjekt mehrere Integrationen hat, muss seine Zeitzone konsistent sein; langfristig eigenes Objekt-Zeitzonenfeld erwägen. Der aktuelle Zugang darf nur Objekte derselben fachlichen Zeitzone enthalten.

HA muss beim Abruf zukünftige Vorheizphasen vollständig abdecken. Ein 30-Tage-Fenster reicht für die vorgesehenen Stundenwerte; spätere Konfigurationsgrenzen für Vorheizen und Cachealter müssen zum abrufbaren Horizont passen. Mit wachsendem Cachealter wird die verbleibende Zukunftsabdeckung kürzer; außerhalb des verlässlich abgedeckten Zeitraums darf HA keinen sicheren Leerstand behaupten.

## 5. Betroffene Dateien und Migrationen in Phase 2

| Bereich | Konkrete Dateien/Änderungen |
| --- | --- |
| Modell | `kanucontrolServer/src/main/java/com/kcserver/vermietung/entity/Mietbereich.java`: Feld mit false-Initialwert |
| Verwaltungsvertrag | `.../vermietung/dto/MietbereichDTO.java`: nullable Boolean im Schreibvertrag erwägen; bei Update fehlendes Feld erhält bisherigen Wert, Create ohne Feld false; explizites null ablehnen |
| Mapping | `.../vermietung/service/MietbereichService.java`: create/update/toDTO; bestehende Controllerrollen erhalten |
| Client-Typen | `kanucontrolClient/src/vermietung/types/Mietbereich.ts`, `MietbereichSave.ts` |
| Formular | `.../hooks/useMietbereichForm.ts`, `.../components/mietobjekte/mietbereiche/MietbereichBaseForm.tsx`, `MietbereichFormView.tsx`; Checkbox und Hinweis auf Wirkung für bestehende Buchungen |
| Übersicht | `.../components/mietobjekte/mietbereiche/MietbereichTable.tsx`: Kennzeichen sinnvoll ergänzen |
| Client-API | `.../api/mietbereichApi.ts`: Payload-/Mappingdurchleitung prüfen, kein Heizungs-Maschinenschlüssel im Client |
| Integration neu | `.../vermietung/heating/`: Config, Security, Controller, Service, Query, Response-/Error-Records, Fehlerbehandlung und Clock-Konfiguration |
| Tenantfilter | `.../core/tenancy/JwtTenantFilter.java`: exakte Ausnahme für den abgesicherten Integrationspfad; Servletfilter-Registrierung prüfen |
| Konfiguration | `kanucontrolServer/src/main/resources/application.properties`: deaktivierte externe Integrationskonfiguration; keine Bindungen oder Hashes in PROD-Datei ergänzen |
| Dokumentation | dieses Dokument plus spätere API-/Betriebsdokumentation, OpenAPI mit eigenem apiKey-SecurityScheme |

Neue Migration vorgeschlagen: `kanucontrolServer/src/main/resources/db/changelog/changes/20261205-01-heizungsrelevanz.xml`; vor Umsetzung Namenskollision prüfen. Im `db.changelog-tenant.yaml` aufnehmen, nicht nur in einem globalen Schema. Add column BOOLEAN, default false, NOT NULL; keine Aktivierungsupdates, keine Änderung alter ChangeSets. Rollback entfernt die Spalte und verliert damit Konfiguration: nur nach Rückkehr auf kompatible Anwendungsversion und gesicherter Konfiguration.

Vorhandener Index `idx_buchung_mietobjekt_anreise_abreise` sowie Join-Indizes existieren. Zunächst wiederverwenden, mit repräsentativem EXPLAIN auf TEST prüfen; zusätzlichen partiellen BESTAETIGT-Index nur bei gemessenem Bedarf als eigenen ChangeSet ergänzen.

`TenantLiquibaseMigrator` kann bei Fehlern nichtführende Tenants überspringen und für bestehende Schemas ohne Changelog synchronisieren. Deshalb nicht aus einer globalen Erfolgsmeldung auf vollständige Migration schließen: Spalte und ChangeSet je Zieltenant explizit prüfen, insbesondere bei Alt-Schemas. Nach Migration bleiben alle Bereiche false; Aktivierung ist ein gesonderter Konfigurationsschritt nach Bestätigung der Objekt-/Bereichs-IDs.

## 6. Testkonzept und Abnahme

Dies ist ein Testplan, keine Aussage über bereits ausgeführte Funktionstests. Für eine reine Dokumentationsänderung wurden keine Builds oder Datenbanktests gestartet.

### Backend und Verwaltung

- Neue Unit-Tests mit fixer Clock für Defaultfenster, getrennte/mangelhafte Parameter, maximale Dauer, exakte Intervallgrenzen, laufende und zukünftige Buchungen, Jahreswechsel, vollständige Originalintervalle und stabile Sortierung.
- Alle sieben vorhandenen Status einzeln testen; nur BESTAETIGT erscheint. Camping false, gemischte Buchung true, mehrere relevante Bereiche, Deduplizierung, Änderung des Merkmals an bestehender Buchung sowie erfolgreiche leere Antwort.
- Zeitumstellung Europe/Berlin: normale Winter-/Sommerzeiten, 28.03.2027 02:30 als Lücke, 31.10.2027 02:30 als Doppelstunde; keine stille Normalisierung. Positive Dauer nach Instant-Konvertierung prüfen. Null-/defekte Intervalle, Altzeiten, unbefristete und Jahresmieten als eigene Fixtures.
- Security-Test analog `src/test/java/kc/isolated/MeterImportHttpSecurityTest.java`, aber gemeinsam mit Import- und allgemeiner Security-Chain: richtiger/falscher/fehlender/deaktivierter Key; ausschließlich GET; kein ADMIN-/VERMIETUNG-Zwang; Import-Key und Heiz-Key gegenseitig unwirksam; Heiz-Key hat keinen Zugriff auf Buchungsdetails, Personen, Schreib-APIs oder Zählerimport; JWT allein reicht nicht. Konfiguration mehrerer Zugänge und Hash-Kollisionen prüfen.
- Echte PostgreSQL-Tests analog `vermietung/zaehlerimport/MeterImportPostgresTest.java` und `core/tenancy/TenantBoundaryPostgresTest.java`: zwei Tenant-Schemas mit gleichen IDs, getrennte Schlüssel/Objektbindungen, manipulierte Header/Parameter ohne Auswirkung, SQL-Identifier-Validierung; abwechselnde Requests und Fehler auf wiederverwendeten Poolconnections ohne Kontextleck. Vorher/nachher Datenvergleich belegt rein lesenden Zugriff.
- Zusätzlich Web-Kontext-Test einschließlich tatsächlicher Servletfilter-Registrierung; isolierte Security-Chain-Tests allein erkennen doppelte/global registrierte Tenantfilter nicht zuverlässig.
- Migration mit Altbestand, frischem Tenant und zwei Tenants: alles false, NOT NULL/default wirksam, idempotenter erneuter Lauf und kontrollierter Rollback. Liquibase-Tests im POM standardmäßig ausgenommen; Profil `liquibase-test` ausdrücklich berücksichtigen.
- Verwaltungs-Roundtrip und Berechtigungen prüfen: true/false speichern, Anzeige nach Neuladen, ausgelassenes Feld durch ältere Clients löscht true nicht; unveränderte Preis-, Rabatt-, Zähler-, Airbnb- und Abhängigkeitsfelder.
- JSON-Schematests als Positivliste aller erlaubten Felder; keine PII auch bei Fehlern oder Logs. Cache-Control sowohl bei Erfolg als auch Fehlern. Datenbankfehler und inkonsistente Objektbindung ergeben Fehler statt leerer Liste.

### TEST-Abnahme in Phase 2

Nach abgestimmtem Plan lokalen Build, gezielte Tests, Typecheck und relevante Clientchecks ausführen. Deployment auf TEST erst im Rahmen der vereinbarten Phase 2. Eigener TEST-Zugang; vorerst keine produktiven Schlüssel und kein Zugriff auf HA. Manuelle API-Vertragsprüfung einschließlich Änderungen/Stornierungen, Fenstergrenzen, Fehlern, allen Schema-Migrationen und HTTPS-/Log-Konfiguration dokumentieren. Erst danach Phase 3.

### Spätere HA-Abnahme

Vor Bearbeitung echte Konfiguration, zentrale Automation, Dashboard-YAML, manuelle Buttons und Helfer exportieren und sichern. Bestehende Modi behalten; nur eine zentrale Instanz schreibt `select.hzk0_betriebsart_hk1_vorgabe`. API-Abruf und Cache dürfen parallel arbeiten, aber keine weiteren Schaltautomationen schaffen. Dry-Run standardmäßig aktiv, keine Heizungsänderung.

Cache muss komplette validierte Snapshots neustartfest und atomar speichern; Fehler dürfen Bestand und letzten Erfolgszeitpunkt nicht ersetzen. Validierung umfasst Typen, Offsets, Fenster, Intervallordnung, eindeutige Buchungs-IDs, freigegebene Objekte und vollständige Antwort. Nach Neustart Cache laden, Alter/Abdeckung prüfen, sofort abrufen, Sollzustand neu berechnen.

Vorgeschlagene Kurzbuchungsregel zur Abstimmung: effektive Absenkung vor Ende = min(konfigurierter Dauer, halber Buchungsdauer). Damit bleibt mindestens die erste Hälfte als reguläre Nutzungsheizphase verfügbar; Nachtabsenkung ist eine unabhängige Regel und garantiert dabei keine durchgehende Normalphase. Falls selbst nachts eine Mindestheizdauer während der Nutzung garantiert werden soll, braucht es eine zusätzliche Prioritätsentscheidung.

Normalanforderungen aller Buchungen gemeinsam auswerten: Vorheizen hat Vorrang vor Nachtabsenkung, Heizbedarf anderer Buchungen vor früher Absenkung. Uhrzeitprogramme lokal in Europe/Berlin auswerten, Stundenabstände als reale Zeitdauern. Kurze, aufeinanderfolgende und überlappende Buchungen, neue/stornierte/verschobene Buchungen, Parameteränderungen und beide Zeitwechsel simulieren.

Manuelle Buttons müssen kontrolliert in den passenden manuellen Modus wechseln oder eine Bestätigung verlangen; bloßes Schreiben der Weishaupt-Entität bei aktiver Automatik reicht nicht. Bei unavailable keine Schaltaktion; bei Rückkehr neu berechnen und nur bei abweichender Vorgabe schreiben. Schaltfehler, Abruffehler, veralteter Cache, echte leere Antwort, HA-Neustart und Kommunikationswiederkehr separat testen. Wiederholte Fehlermeldungen begrenzen; Status/letzter Erfolg/Alter/Grund/echte Betriebsart im Dashboard sichtbar machen. Energie-, Technik- und Zeitprogramm-Ansichten auf iPhone/iPad erhalten.

Bei Datenalter über Grenzwert vorläufig konservativ Normalbetrieb und Störung, keine Leerstandsannahme; Details innerhalb bekannter Phasen fachlich bestätigen. HA-Dry-Run und manueller Modus bleiben auch bei Fehlern vorrangig. Vollständigen HA-Ausfall separat betrachten: die Rückfallregel in HA kann dann nicht wirken. Beibehaltene Weishaupt-Vorgabe und mögliche native Rückfalloption mit Anlagenverantwortlichen bzw. Herstellerunterlagen prüfen, nicht durch Abschalten an der laufenden Anlage ungefragt testen.

## 7. Offene Entscheidungen vor Umsetzung/Aktivierung

| Entscheidung | Vorschlag / erforderliche Klärung |
| --- | --- |
| Altzeiten | Bestehende gespeicherte Werte erst nach fachlicher Bestandsprüfung als verbindlich ansehen; keine neue Ersatzzeit |
| DST-Lücke/Doppelstunde | 422 bei uneindeutiger lokaler Zeit; gegebenenfalls zukünftige explizite Offset-Erfassung gesondert planen |
| Sammelbereiche | Nur explizit gebuchte Positionen, Sammelbereich selbst markieren; abweichende Komponentenregel vor Phase 2 festlegen |
| Mietobjekte/Bereiche | Tatsächliche IDs und Zuordnung für EKC bestätigen, keine Ableitung aus Namen |
| Jahres-/Dauermieten | Nach aktueller Anforderung eingeschlossen, sofern BESTAETIGT und relevant; klären, ob das fachlich Dauerheizen bedeuten soll |
| Maschinenvertrag | Direkte JSON-Wurzel, eigener Header, Zugangs-/Objektbindung und maximal 90 Tage bestätigen |
| Kurzbuchungen | Frühe Absenkung maximal halbe Mietdauer; Nachtpriorität separat bestätigen |
| Rückfallbetrieb | Konservativ Normal bei zu alten/unklaren Daten ausdrücklich vor Produktivaktivierung abstimmen |
| HA-Ausfall | Native Regelung/letzte Vorgabe und unabhängigen Rückfall tatsächlich verifizieren |
| HA-Bestand | Zugriff oder Konfigurationsexport erst für Phase 3; Persistenzmechanismus anhand vorhandener HA-Version/Erweiterungen auswählen |

## 8. Risiken, Auswirkungen und Reihenfolge

Größtes fachliches Risiko sind historisch abgeleitete Zeiten und ungeklärte Sammel-/Dauermietsemantik. Größtes technisches Risiko ist ein neuer Maschinenpfad außerhalb des JWT-Tenant-Routings. Darauf konzentrieren sich Bestandsprüfung und Tests. Ein falsch behandeltes Teilresultat könnte Stornierungen oder Leerstand vortäuschen; deshalb nur vollständige erfolgreiche Snapshots ersetzen und Datenqualitätsfehler nicht verschlucken.

Das zusätzliche Bereichsfeld betrifft bestehende Verwaltungs-Payloads: ältere Clients dürfen es beim Speichern nicht unbeabsichtigt deaktivieren. Die Migration ändert zunächst keinen Heizbedarf; nach Freigabe bewirken Konfigurationsänderungen jedoch sofort den nächsten Export. Kein Einfluss auf Preise, Abrechnung, Buchungsstatus, Puffer, Kalender oder bestehende Zeitprogramme beabsichtigt; entsprechende Regressionen testen. Ein separates Lesemodul vermeidet vorhandene Buchungsservice-Nebenwirkungen.

Reihenfolge nach Abstimmung: (1) Fachentscheidungen und Datenbestandsprüfung; (2) Migration und kompatible Verwaltung; (3) isolierte Security und minimaler Export; (4) automatisierte Tests/API-Dokumentation und TEST-Abnahme; (5) gesicherte HA-Konfiguration und Dry-Run; (6) gemeinsame Integrations- und Ausfalltests; (7) gesonderte ausdrückliche Freigabe für PROD, produktive Schlüssel und aktive Buchungsautomatik. Warmwasser, Solltemperaturen und Frostschutz bleiben außerhalb dieses Vorhabens.
