# Gemeinsame Veranstaltungen und Teilnehmer

`com.kcserver.core` besitzt die gemeinsamen Entities `Veranstaltung` und
`Teilnehmer`, ihre Repositories, DTOs, Mapper, Suchkriterien sowie die
Verwaltungsservices und Controller. `fahrten` und `kjfp` verwenden dieselben
Identitäten und Repositories. Es gibt keine doppelten Veranstaltungs- oder
Teilnehmertabellen.

## Fachliche Zuordnung

- `core`: Stammdaten, allgemeine Teilnahme, Suche, Stammdatenänderungen und
  koordinierte Löschprüfung einschließlich bestehender Modulreferenzen.
- `kjfp`: Förderberechnung, FM/JEM-Regeln, fachliche Teilnehmeraufnahme,
  KJFP-Zuordnung, Beitragsübersicht, Beitragsstrukturzuweisung, Finanzgruppen,
  Abrechnung, Nachweise und PDF-Ausgaben.
- `fahrten`: Fahrten, Gewässer, Kanus, Lizenzen und Besatzungen.

Die KJFP-Teilnehmeraufnahme und die Zuordnung liegen in
`KjfpTeilnehmerController` / `KjfpTeilnehmerService`. Finanzendpunkte einer
Veranstaltung liegen im `KjfpVeranstaltungController`. FM/JEM-Regeln werden
über `KjfpVeranstaltungRegeln` aufgerufen. Die Zuweisung einer Beitragsstruktur
liegt im `VeranstaltungBeitragsstrukturService`.

## Kompatibilität

HTTP-Pfade, JSON-Felder, Rollenprüfungen, Entity-Namen, Tabellen, Spalten und
Fremdschlüssel bleiben erhalten. Daher ist für diesen Umbau keine
Datenbankmigration erforderlich. Die bisherigen KJFP-Verknüpfungen und
Felder in Entities und Antwort-DTOs bleiben bewusst bestehen; `core` ist
damit noch kein unabhängig von den Fachmodulen startbares Java-Modul.
Die gemeinsamen Services koordinieren weiterhin modulübergreifende
Validierung und Löschbedingungen. Eine spätere Aufteilung der persistenten
Fachdaten in eigene Erweiterungstabellen wäre eine separate Datenmigration.

`VeranstaltungTyp` bleibt in `kjfp`, weil seine Werte FM/JEM und seine
Altersgrenzen Förderregeln beschreiben. `VeranstaltungScope`,
`TeilnehmerRolle`, der Rollenconverter und das allgemeine `CodeEnum`
gehören zu `core`.

## Prüfung

Der JPA-Scan-Test prüft die Erkennung gemeinsamer Entities und der Fahrten-
Entities. Die Veranstaltungs- und Teilnehmer-Integrationstests prüfen die
bestehenden API-Abläufe. Zusätzlich wird allgemeine Teilnahme bei
deaktiviertem KJFP sowie das nachträgliche Zuordnen und Entfernen der
KJFP-Zuordnung über den ausgelagerten Controller geprüft.


## Teilnehmeransicht: responsive Tabellen (16.12.2026)

Die Teilnehmeransicht verwendete zwei Tabellen mit festen Spaltenbreiten und eine
mittlere Aktionsspalte mit zwei Zwölfteln der Gesamtbreite. Bei schmaleren Fenstern
oder vergrößerter Browserdarstellung lagen dadurch Spalten außerhalb des sichtbaren
Tabellenbereichs; lange Namen wurden abgeschnitten.

Nach Rückmeldung zu den Zwischenbreiten wurde die zunächst eingeführte
Stapelung der beiden Tabellen vollständig entfernt. Ab 1000 CSS-Pixeln stehen
beide Listen samt Zuordnungspfeilen nebeneinander; darunter wird die vorhandene
Kartenansicht mit dauerhaft erreichbarer Listenumschaltung verwendet. Zwischen
1000 und 1399 Pixeln werden Tabellen und Filter mit 0,9 rem (14,4 Pixel bei
Standardeinstellung) dargestellt. Breitere Ansichten behalten die bisherige
Tabellenschrift. Zellinhalte dürfen umbrechen; Überschriften bleiben vollständig
lesbar. Lange Listen bleiben scrollbar.

`GenericTableTanstack` bietet dafür die optionale Eigenschaft `mobileView`.
Nur die Teilnehmeransicht nutzt diese explizite Kartenumschaltung. Ohne diese
Eigenschaft bleibt das bisherige Verhalten anderer Tabellen erhalten.

Browserprüfungen mit Chromium und simulierten API-Antworten bei 375, 599, 600, 768, 999, 1000, 1050, 1100,
1152, 1280, 1399, 1400 und 1600 Pixeln: keine horizontal überlaufenden Seiten oder Tabellen,
kein abgeschnittener Zellinhalt, einschließlich langer Namen sowie Rolle und
Förderbereich. Teilnehmer entfernen: Abbruch ohne DELETE, Bestätigung mit genau
einem DELETE. Desktop- und Tablet-Screenshots visuell geprüft. Zusätzliche Prüfungen sichern
nebeneinanderstehende Tabellen, sofort sichtbare Zuordnungspfeile und den ohne
Seitenscrollen erreichbaren Listenwechsel bei 35 verfügbaren Personen und
17 zugeordneten Teilnehmern ab.

Reproduzierbare Prüfungen und Bildnachweise unter
`kanucontrolClient/tests/teilnehmer-layout/`. Direkt im maßgeblichen Repository
umgesetzt; kein Deployment und keine Prüfung mit produktiven Daten. Ein echter
Browser-Zoom wurde nicht automatisiert; geprüft wurden die entsprechenden
kleineren verfügbaren CSS-Fensterbreiten. Rücknahme durch gezieltes Zurücknehmen
der Layoutänderungen in `TeilnehmerScreen.tsx` und der optionalen
`mobileView`-Eigenschaft möglich.


## Verfügbare Personen: KJFP-Sichtbarkeit (16.12.2026)

In beiden `TeilnehmerRepository.findAvailable`-Abfragen fehlte die bereits in der
KJFP-Personensuche verwendete Einschränkung `p.kjfpSichtbar = true`. Dadurch wurden
auch reine Vermietungspersonen als verfügbare Teilnehmer angeboten. Beide
Abfragen filtern jetzt auf KJFP-Sichtbarkeit, bevor Ergebnisliste, Seiteneinteilung
und Personenzähler gebildet werden. Es ist kein Filter nach bloßem Vorhandensein
eines Mieterdatensatzes: KJFP-Personen, die zusätzlich Mieter sind, bleiben
verfügbar. Suche, Vereinsfilter, Aktivfilter und der Ausschluss bereits
zugeordneter Personen bleiben erhalten. Bestehende Teilnehmerzuordnungen und
Personendaten werden nicht verändert. Das Frontend-Layout bleibt unverändert.

Prüfnachweis: `mvn -o -Dtest=TeilnehmerAvailableSichtbarkeitTest,VermietungPersonenSucheTest test`
in `kanucontrolServer/`, erfolgreich mit Java 21 am 16.12.2026: 6 Tests,
0 Fehler, 0 übersprungene Tests; Produktions- und Testquellen erfolgreich kompiliert.
Der neue Test führt die tatsächliche Repository-JPQL beider Abfragevarianten gegen
ein isoliertes H2-Suchmodell aus. Er prüft Sichtbarkeit, Namenssuche, Vereins- und
Aktivfilter sowie den Ausschluss bereits zugeordneter Personen. Der bestehende
Test der Vermietungspersonensuche sichert weiterhin deren kombinierte Auswahl.
Keine Prüfung gegen PostgreSQL/Mandantenintegration oder produktive Daten;
kein Deployment. Direkt im maßgeblichen Projektverzeichnis integriert.
