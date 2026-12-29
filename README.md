# KanuControl

Webbasierte Vereins-, Veranstaltungs- und Vermietungsverwaltung für Kanuvereine und Kanuverbände.

**Client und Server:** 2.11.3 · **Versionsstand:** 29. Dezember 2026

Release 2.11.3 vereinheitlicht Umsatzampel und Finanz-Dashboard, trennt Leistungsumsatz, Zahlungen und Forderungen, berücksichtigt Jahresmieten und Jahresabrechnungen und öffnet Details direkt aus den Kennzahlenkacheln. Eine additive Tenant-Migration ergänzt Betragssnapshots für neue Jahresabrechnungen; historische Daten bleiben unverändert. Details in den [Releasehinweisen](kanucontrolClient/public/info/releases/V2.11.3.md).

Release 2.11.2 korrigiert die responsive Teilnehmeransicht, die KJFP-Personenauswahl, fehlende Löschbestätigungen, doppelte API-Fehlermeldungen und den Performance-Logrotate-Installer. Keine neue Datenbankmigration; Details in den [Releasehinweisen](kanucontrolClient/public/info/releases/V2.11.2.md).

Release 2.11.1 bündelte den vollständigen Arbeitsstand einschließlich des auf PROD veröffentlichten Wartungsworkers: Der Wartungsstatus wird nur beim vollständigen HTML-Seitenaufruf geprüft; API-Aufrufe und nachgeladene Dateien werden sofort weitergeleitet. Die gemessenen PROD-Speichervorgänge waren danach in den Vergleichsläufen 36–50 % schneller. Der Stand erweitert den automatischen Performancevergleich um Transport-, Anmelde-, Filter- und einzelne Reloadphasen mit sieben Messungen je Fall. Historische Detailanzeigen und unabhängige Vergleichsauswahl sind enthalten. Der ADMIN-Performancevergleich, die dedizierte EKC-Testkopie und der Schutz des Programmentwurfs bei Teiländerungen sind enthalten. Die bisherigen Versionen ergänzen individuelle Einzelpreise je Buchung und bearbeitbare Mailtexte auch vor fehlgeschlagenen Versandwiederholungen. Der Funktionsumfang umfasst die mandantenweite Umsatzampel nach Zahlungsjahr, nachvollziehbare Einnahmenplanung und konfigurierbare Warnmails. Offene Airbnb-Aufgaben lassen sich bis zum nächsten KC-Start verschieben. Ein Push oder Git-Tag aktualisiert keine laufende Installation.

Versionsschema und gemeinsames Hochzählen: [docs/Versionierung.md](docs/Versionierung.md).

KanuControl unterstützt KJFP-Maßnahmen von der Simulation bis zur Abrechnung, gemeinsame Vereinsaktionen und Fahrten sowie die Vermietung von Objekten wie einem Bootshaus. Welche Module und Funktionen verfügbar sind, hängt von Freischaltung, Benutzerrollen und Konfiguration ab. Die tatsächlich laufenden Client- und Serverversionen stehen im Kopfbereich der Anwendung.

## Inhalt

- [Module und Funktionen](#module-und-funktionen)
- [Architektur und Technologie](#architektur-und-technologie)
- [Projektstruktur](#projektstruktur)
- [Lokale Entwicklung](#lokale-entwicklung)
- [Build und Tests](#build-und-tests)
- [Betrieb und Dokumentation](#betrieb-und-dokumentation)
- [Lizenz und Marken](#lizenz-und-marken)

## Module und Funktionen

### KJFP

- Vereine, Personen, Mitglieder und Teilnehmer mit kontextabhängiger Datenprüfung.
- Veranstaltungen mit Unterkunft, Verpflegung, Beitragsstruktur und gemeinsam nutzbaren Stammdaten für KJFP und Fahrten.
- Simulation und gespeicherte Planung mit Beiträgen, Kostenansätzen, Förderung und KiK-Berücksichtigung.
- Kopieren einer KJFP-Veranstaltung einschließlich einer unabhängigen Planung im Status „In Bearbeitung“.
- Optionaler formatierter Programmentwurf; Ausgabe nach den beiden bestehenden Seiten der PDF-Anmeldung, bei Bedarf über mehrere Seiten.
- Teilnehmerbeiträge, Zahlungsnachweise, Rückzahlungen, Belege, Konten/Finanzgruppen, Reisekosten, Finanz-Dashboard und Finanzausgleich.
- Dokumentprüfung mit direkten Bearbeitungszielen und Rückkehr zur erneuten Prüfung, PDF-Ausgaben sowie Verwaltung von Beleg- und Zahlungsnachweisdokumenten.
- Gruppiertes Startmenü und suchbare, mandantenweit gemeinsame Veranstaltungsauswahl im Kopfbereich; gespeicherte Namensänderungen werden nachgeladen.
- Sichere Löschung unbenutzter Beitragsstrukturen einschließlich ihrer Regeln, fachlicher Konflikt bei bestehenden Verwendungen und Archivierung mit Reaktivierung.

Die Planung gehört jeweils zu einer Veranstaltung. Sie ist keine eigenständige Jahresplanungsverwaltung.

[Bedienungsanleitung KJFP](kanucontrolClient/public/info/bedienungsanleitung-kjfp.md)

### Vermietung

- Getrennte Mieter- und Veranstalterverwaltung, Mietobjekte, Mietbereiche, Bestände, Preise und Rabatte.
- Direkt- und Airbnb-Buchungen, Statusabläufe, Sperrzeiten und Kalenderansichten.
- Anzahlung, Zahlungsvarianten, Kaution, Verbrauchskosten, Zählerstände und Abrechnung.
- Finanz-Dashboard sowie Verbrauchs- und Belegungsauswertung.
- Vorschau, Speichern/Ersetzen, PDF-Import, Simulationsabrechnung und manueller Dokumentversand mit Versandarchiv.
- Homepage-Anfrageformular und Bootshauskalender über die WordPress-Anbindung.
- Direkter KC-SMTP-Versand für Statusnachrichten und Dokumente; WordPress übernimmt weiterhin die erste Eingangsbestätigung.
- Geschützter einseitiger iCal-Export von KC zu Airbnb; kein Airbnb-Import in dieser Ausbaustufe.

[Bedienungsanleitung Vermietung](kanucontrolClient/public/info/bedienungsanleitung-vermietung.md)

### Fahrten

- Gemeinsame Personen, Aktionen und Teilnehmerzuordnungen.
- Flüsse/Gewässer und Fahrten mit Datum, Strecke, Uhrzeiten und Kilometern.
- Kanus, private Veranstaltungsboote, Lizenzen und Besatzungen.
- Kilometer-Auswertung nach Teilnehmer und Gewässer.

[Bedienungsanleitung Fahrten](kanucontrolClient/public/info/bedienungsanleitung-fahrten.md)

### Gemeinsame Funktionen

Keycloak-Anmeldung, rollenbasierte Zugriffe, mandantenbezogene Datenhaltung, Administration sowie Audit- und Sitzungsfunktionen. Anwendungsbestätigungen, Hinweise und Namenseingaben nutzen gemeinsame MUI-Dialoge. Der browserseitige Schutz beim Schließen oder Neuladen eines Tabs bleibt erhalten. Der externe Featurebase-Knopf wurde entfernt. KJFP und Fahrten verwenden dieselben Personen- und Veranstaltungsstammdaten; fachliche Zuordnungen bleiben unterscheidbar.

## Architektur und Technologie

```text
React / TypeScript / Vite
          |
          v
Spring Boot REST API ---- Keycloak / OpenID Connect
          |
          v
PostgreSQL mit getrennten Vereinsschemas
```

Das Frontend verwendet unter anderem React 18, Material UI, TanStack Table, React Router und Axios. Das Backend verwendet Java 21, Spring Boot 3, Spring Security, Hibernate/JPA und Liquibase. PDFs werden mit Apache PDFBox verarbeitet; jsoup bereinigt den Programmentwurf. Die Datenbankstruktur wird über getrennte globale und Tenant-Migrationen gepflegt.

Die konkrete Server-, Reverse-Proxy-, TLS-, Backup- und Monitoring-Konfiguration hängt von der Installation ab. Docker kann dafür genutzt werden, ist aber keine Voraussetzung für jeden lokalen Entwicklungsschritt.

## Projektstruktur

```text
kanucontrolClient/       React-/TypeScript-Frontend und öffentliche Hilfe
kanucontrolServer/       Spring-Boot-Backend und Datenbankmigrationen
integrationen/          Integrationsquellen, unter anderem WordPress
WordPress_Plugin/       Ausgelieferte WordPress-ZIP-Pakete
keycloak/               Projektdateien zur Authentifizierungsanbindung
docs/                   Fachliche und technische Dokumentation
legal/                  Rechtliche Betriebsunterlagen und Drittanbietertexte
```

Das neueste im Repository abgelegte WordPress-ZIP-Paket ist **0.1.20**. Der ältere Integrationsquellordner `integrationen/wordpress/kc-buchungsanfrage/` nennt **0.1.11**; der zuvor doppelt abgelegte Quellordner und ältere ZIP-Stände wurden bereinigt. Paketstand, Quellordner und tatsächlich installierte WordPress-Version sind daher getrennt zu prüfen. Die Pluginversion ist unabhängig von der KanuControl-Version.

## Lokale Entwicklung

### Voraussetzungen

- Java 21 für das Backend.
- Node.js 22 oder neuer entsprechend `kanucontrolClient/package.json`; die `.nvmrc` wählt die Hauptversion 22.
- Yarn Classic für das vorhandene `yarn.lock`.
- Maven oder der mitgelieferte Maven Wrapper.
- PostgreSQL, Keycloak und die für die eigene Entwicklungsumgebung eingerichtete Konfiguration.

Die versionierten Konfigurationsdateien sind vor einem Start mit der eigenen Datenbank-, Keycloak- und Mandantenkonfiguration abzugleichen. Zugangsdaten und Secrets gehören in die dafür vorgesehenen lokalen bzw. betrieblichen Einstellungen.

### Backend starten

Aus dem Repository-Hauptverzeichnis:

```sh
cd kanucontrolServer
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Alternativ kann eine passend installierte Maven-Version über `mvn` verwendet werden. Die Anwendung verwendet laut Basiskonfiguration Port 8090; abweichende Profile können andere Einstellungen setzen.

### Frontend starten

In einem weiteren Terminal, ausgehend vom Repository-Hauptverzeichnis:

```sh
nvm install
nvm use
cd kanucontrolClient
yarn install --frozen-lockfile
yarn dev
```

Die beiden `nvm`-Befehle sind nur bei Verwendung von nvm nötig. Ein vorhandener `package-lock.json` erlaubt alternativ `npm ci` und `npm run dev`; vorhandene Lockdateien nicht unbeabsichtigt mit unterschiedlichen Paketmanagern neu erzeugen. Das Frontend benötigt die Werte `VITE_KEYCLOAK_URL`, `VITE_KEYCLOAK_REALM` und `VITE_KEYCLOAK_CLIENT_ID` für die eigene Installation. Der Vite-Entwicklungsserver verwendet fest Port 5173 (`strictPort: true`), damit die Keycloak-Rücksprungadresse nicht durch einen automatischen Wechsel auf 5174 ungültig wird. Bei belegtem Port den bisherigen Dev-Prozess prüfen und beenden. Er leitet `/api` an `http://localhost:8090` weiter.

### Richtigen Stand und belegte Ports prüfen

`git status --short --branch` und `git log -1 --oneline` zeigen den Stand der tatsächlich gestarteten Arbeitskopie. Eine Änderung in einem anderen Worktree erscheint erst, wenn der Dev-Server auch diesen Stand verwendet. Nach einer Backend-Änderung neu kompilieren und neu starten; das Frontend lädt Quelländerungen normalerweise über Vite nach.

Pro Port nur einen Dev-Server starten. Falls 8090 oder 5173 belegt ist, zuerst den bisherigen Prozess und dessen Arbeitsverzeichnis prüfen. Nicht zusätzlich zu einem bereits im Hintergrund gestarteten Backend einen zweiten Prozess auf 8090 starten. Ein Maven-„BUILD SUCCESS“ allein bestätigt keinen erfolgreichen Anwendungsstart; maßgeblich sind die Spring-Startmeldung und der tatsächlich erreichbare Dienst.

## Build und Tests

### Frontend

Im Verzeichnis `kanucontrolClient`:

```sh
yarn build
yarn lint
yarn test:kjfp
```

Der Build führt TypeScript-Prüfung und Vite/PWA-Build aus; die Ausgabe liegt in `dist/`. Zusätzliche Browserprüfungen liegen unter `kanucontrolClient/tests/` und verwenden je nach Test API-Mocks. Einrichtung und Aufruf stehen in den jeweiligen README-Dateien.

### Backend

Im Verzeichnis `kanucontrolServer`:

```sh
./mvnw clean test
```

Die Spring-Integrationstests verwenden die lokale PostgreSQL-Testkonfiguration aus `src/test/resources/application-junit.properties`. Diese Konfiguration muss auf eine geeignete Testdatenbank zeigen. Der Testlauf legt Testschemas an und bereinigt Testdaten; hierfür keine Produktivdatenbank verwenden.

Ein Teil der PostgreSQL-Integrationstests benötigt ausdrücklich bereitgestellte separate Testinstanzen und die Variablen `KC_BELEG_TEST_URL`, `KC_DOCUMENT_TEST_JDBC`, `KC_PAKET_TEST_PG` bzw. `KC_IMPORT_TEST_JDBC`. Ohne diese Konfiguration werden die betreffenden Tests übersprungen. Einzelne Klassen prüfen zusätzlich feste lokale Ports bzw. Benutzer. Siehe die Testklassen und die [Belegnummern-Dokumentation](docs/BELEGNUMMERN.md), [Buchungsdokumentation](docs/Buchungsdokumente-Vorschau-Versand.md) und [Vorlagenpakete](docs/Vorlagenpakete.md).

**Prüfstand für V2.2.2:** Client-Produktionsbuild erfolgreich; vollständiger Serverlauf mit 829 Testfällen, davon 814 ausgeführt und 15 optionale Integrationstests übersprungen, ohne Fehler oder fehlgeschlagene Prüfungen. Das ist ein dokumentierter Release-Prüfstand und keine Zusage über jede spätere Umgebung oder Änderung.

## Betrieb und Dokumentation

- [Hilfeübersicht](kanucontrolClient/public/info/bedienungsanleitung.md)
- [Aktuelle Release-Hinweise](kanucontrolClient/public/info/releases/releases.md)
- [Homepage-Anbindung](kanucontrolClient/public/info/homepage-anbindung.md)
- [Datenschutz](kanucontrolClient/public/info/datenschutz.md)
- [Impressum](kanucontrolClient/public/info/impressum.md)
- [Über KanuControl](kanucontrolClient/public/info/about.md)
- [Einheitliche MUI-Dialoge](docs/MUI-Dialoge.md)
- [MKV-Umsetzung 2.6.0](docs/releases/2.6.0-mkv-usability.md)
- [Visueller Abgleich 2.6.1](docs/releases/2.6.1-mkv-optik.md)
- [Programmentwurf](docs/KJFP-Programmentwurf.md)
- [Veranstaltung mit Planung kopieren](docs/KJFP-Veranstaltungskopie.md)
- [Infrastruktur](docs/infrastructure.md)
- [Deployment-Unterlagen](docs/deployment.md)

Alle neun Seiten unter „Hilfe & Info“ sind in `InfoDialog.tsx` den jeweiligen Dateien unter `kanucontrolClient/public/info/` zugeordnet. Links zwischen diesen Seiten werden im Hilfefenster geöffnet. Historische Release-Dateien bleiben als frühere Prüfstände erhalten.

Die technischen Betriebsunterlagen beschreiben die projektspezifische Installation. Vor einer Bereitstellung sind die tatsächliche Konfiguration und die vorgesehenen Liquibase-Migrationen zu prüfen.

Die Datenschutzseite enthält auch die im Code erkennbaren Verbindungen zum Anmeldedienst, zur Homepage und zum extern geladenen Logo. Konkrete Rechtsgrundlagen, Empfänger, Aufbewahrungsfristen und Betreiberpflichten müssen zur jeweiligen Installation passen; Quellcode und allgemeine Hilfe ersetzen diese Angaben nicht.

## Lizenz und Marken

KanuControl wird unter der [Apache License 2.0](LICENSE) bereitgestellt. Copyright-, Herkunfts- und Drittanbieterhinweise stehen in [NOTICE.md](NOTICE.md).

Die Lizenzversion **2.0** ist unabhängig von der Softwareversion **2.11.2**. Für Produktname, Logo und Icon gelten die [Markenhinweise](TRADEMARK.md), einschließlich der dort erläuterten Herkunftsnennung. Drittanbieterkomponenten behalten ihre jeweiligen Lizenzen.

Copyright © 2026 Chris Schog.

### Abschlussbericht / Programm-PDF

Im Detail einer gespeicherten Veranstaltung kann im Bereich **Abschlussbericht / Programm (PDF)** eine PDF bis 10 MB hochgeladen, angezeigt, heruntergeladen, ersetzt oder entfernt werden. Sie wird an neu erzeugte KJFP-Abrechnungen FM/JEM angehängt; der Programmentwurf bleibt separat für die Anmeldung. Die Datei wird mandantenbezogen in der Datenbank gespeichert, beim Kopieren nicht übernommen und beim Löschen der Veranstaltung mit entfernt.

Die Tenant-Migration `20261129-01-veranstaltung-programm.xml` wird mit dem Serverstart ausgeführt. Für die neue Funktion muss das Backend mit dem aktuellen Code neu gestartet werden. Technische Details und Prüfungen: [Programm-PDF](docs/Veranstaltung-Programm-PDF.md).


### JSON Personenexport und Mitgliederimport

Die Personenauswahl bietet **JSON exportieren**. Dieselbe Datei lässt sich über **JSON importieren** oder **Teilnehmer aus JSON importieren** erneut einlesen. Der fünfstufige Dialog erkennt vorhandene Personen, zeigt Feldunterschiede, erlaubt individuelle Importentscheidungen und eine optionale Veranstaltungszuordnung. Erst die abschließende Durchführung schreibt Daten. Bestehende Mitgliedschaften, Hauptvereine, Teilnehmerrollen und Zahlungen bleiben geschützt.

Die Tenant-Migration `20261129-02-member-import-audit.xml` ergänzt das Importprotokoll. Backend und Frontend gemeinsam aktualisieren. Format, Berechtigungen, Grenzen und Prüfungen: [JSON-Mitgliederimport](docs/JSON-Mitgliederimport.md).
