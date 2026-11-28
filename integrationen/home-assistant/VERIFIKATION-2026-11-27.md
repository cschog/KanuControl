# Zählerimport: DEV-Verifikation und TEST-Bereitstellung, 27.11.2026

DEV-Arbeitskopie: `/Users/chris/Documents/ChatGPT/KanuControl/meter-import-dev`.
Die gezielten Änderungen wurden in das ursprüngliche Projekt übernommen.
Keine Änderungen am Client, am Endpunkt oder JSON-Format.

## Erfolgreiche DEV-Prüfungen

19 Java-Tests, keine Fehler, keine übersprungenen Tests:
- MeterImportPostgresTest: 6 Tests gegen lokale PostgreSQL-DEV-Datenbank; eigene temporäre Schemas einschließlich Migration, anschließend entfernt.
- MeterImportHttpSecurityTest: 5 Tests mit Spring-Security-Filterketten.
- MeterImportConfigTest: 1 Test für Spring-Binding der Mehrzähler-Map und geschlossene Freigabe bei ungültiger Konfiguration.
- AirbnbHttpSecurityTest: 7 Regressionstests.

Abgedeckt: Strom/kWh, Gas/m³, Wasser/m³, unveränderte drei Nachkommastellen,
falsche Einheit, falsche physische Nummer, widersprüchliche Zählerkonfiguration,
nicht freigegebener Zähler und anderer Mandant, idempotente Wiederholungen und
16 parallele Übertragungen, Offset-Äquivalenz, Zeitumstellung und Zeitvalidierung,
fehlender/falscher/deaktivierter Schlüssel und Zugriffsbeschränkung auf die Import-Route.

Ausführung mit Java 21 und dem vorhandenen ByteBuddy-Agent:

```sh
KC_IMPORT_TEST_JDBC=jdbc:postgresql://localhost:5432/kanu \
KC_IMPORT_TEST_USER=kcuser KC_IMPORT_TEST_PASSWORD='<DEV-Passwort>' \
mvn -DargLine=-javaagent:$HOME/.m2/repository/net/bytebuddy/byte-buddy-agent/1.17.8/byte-buddy-agent-1.17.8.jar \
-Dtest=MeterImportConfigTest,MeterImportPostgresTest,MeterImportHttpSecurityTest,AirbnbHttpSecurityTest test
```

HA: `test_templates.py` erfolgreich mit PyYAML/Jinja2. Bestehende Stromvorlagen,
Sensorvalidierung und Wiederholungen sowie beide neuen Volumenzähler-Automationen
auf Syntax, exakte Einheit und unveränderten Volumenwert geprüft. Kein echter
HA-Neustart, `ha core check` oder authentifizierter Ende-zu-Ende-Import ausgeführt.

## TEST

Backend-JAR: `kcserver-2.5.3.jar`, gebaut mit `mvn -DskipTests package` nach erfolgreichen Tests.
SHA-256: `70a1592f6ecdf75421e479e70529bc26c18d4352e42d45377ef00da96b28f1e5`.
Übertragung nach `/opt/kanucontrol/kcserver/kcserver.jar` und Neustart mittels
`sudo -n /usr/local/bin/kc-test-restart`.
Vorheriges JAR gesichert unter `/opt/kanucontrol/kcserver/kcserver-before-meter-volume-20261127.jar`;
Compose-Sicherung unter `/opt/kanucontrol/kcserver/compose-before-meter-volume-20261127.yml`.

Rein lesend geprüft: TEST-Zähler 1 STROM/kWh, 2 GAS/m³ (Nummer 12863),
3 WASSER/m³ (Nummer 3), jeweils aktiv.

**Offene Administration:** Die root-eigene `/opt/kanucontrol/docker-compose.yml`
ist für den Deployment-Benutzer nicht schreibbar; sudo erlaubt ausschließlich den
Neustart. Keine Berechtigung erweitert oder umgangen. Bestehender Import-Schlüssel
und bestehende Freigabe unverändert. `TEST-meter-import.override.yaml` enthält die
konkrete Ergänzung für Gas und Wasser im selben Mandanten. Ein Administrator muss
sie in die Compose-Konfiguration übernehmen und neu starten, bevor der bestehende
Schlüssel auch diese beiden Zähler importieren kann. Keine neuen Schlüssel erzeugt.

TEST-Start bestätigt: `Started KcServerApplication`, Container läuft.
Öffentlicher HTTPS-Smoke-Test: POST ohne Import-Schlüssel liefert HTTP 401.
Die Prüfsumme auf TEST stimmt mit dem DEV-Artefakt überein.
Die noch nicht aktivierte Freigabe-Datei liegt auf TEST unter
`/opt/kanucontrol/kcserver/meter-import.override.pending.yaml` bereit.
