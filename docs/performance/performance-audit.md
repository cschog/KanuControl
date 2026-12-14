# Auditbericht

## Ergebnis

Die subjektiv verlangsamte KJFP-Speicherung ist noch nicht durch eine gemessene End-to-End-Zeit reproduziert. Mehrere konkrete zusätzliche Arbeitsschritte sind im Code bestätigt. Eine belastbare Zuordnung der Sekundenanteile zu Speichern, SQL, Netzwerk und Reloads ist mit den vorhandenen Metriken nicht möglich. Keine erfundenen P95- oder SQL-Zahlen.

Ein eigenständiger fachlicher Fehler wurde durch einen neuen lokalen Regressionstest nachgewiesen: Name setzen und Programmentwurf auslassen löscht den Entwurf (PERF-001). Das ist unabhängig von der Performance zu behandeln.

PROD wurde tatsächlich lesend untersucht: Backend, PostgreSQL, Keycloak, Edge und Monitoring. Nach Aktivierung des VPN und Laden des SSH-Schlüssels waren die Systeme erreichbar. Backend-Zugang root; übrige Systeme über chris. DB-Statistiken über den vorhandenen Anwendungsbenutzer und bestehende Zugangsdaten ausschließlich im Prozessspeicher, ohne deren Ausgabe oder Speicherung. Keine Änderungen an Geschäftsdaten, Schema, Diensten, Konfiguration oder installierter Software.

## Versionsstand

| Komponente | Nachweis |
|---|---|
| Backend PROD | JAR-Manifest 2.9.9, Spring Boot 3.5.16; JAR vom 11.12.2026 16:27 |
| JVM PROD | Temurin 21.0.13.1+2 |
| Hibernate PROD | JAR enthält 6.6.53.Final |
| PostgreSQL PROD | Serverabfrage 18.7, Debian |
| JDBC PROD | JAR enthält PostgreSQL 42.7.14 |
| Frontend PROD | Ausgelieferte Releaseinformation 2.9.9; kein Beweis identischer Quellbytes |
| Nginx PROD | 1.26.3 |
| Prometheus PROD | 3.11.3 via build_info |
| React / MUI lokal | package.json React ^18.3.1, MUI ^7.3.7; keine Behauptung über konkrete ausgelieferte Auflösung |
| Keycloak-Version | Noch nicht verifiziert; SSH lesbar, Dockerzugriff ohne sudo nicht erlaubt |
| Proxmox-Version / VM-Zuweisung | Noch nicht direkt verifiziert; keine Hypervisoränderung |

## Untersuchung und Abdeckung

728 Java-Quelldateien inventarisiert: core 140, kjfp 310, fahrten 16, vermietung 259, api 2, Anwendungsklasse 1. Statische Breitenprüfung ersetzt kein Profiling sämtlicher Benutzeraktionen.

| Bereich | Geprüft | Offene Messung |
|---|---|---|
| KJFP Veranstaltung / Programmentwurf | Update-Pfad, DTO-Mapping, Referenzdaten, Leitungsverarbeitung, Regressionstest, Git-Herkunft | HTTP/SQL/Commit/UI-Dauer realer Speicherung |
| Teilnehmer / Beiträge / Zahlungen | Bulk-Schleife, Beitragsregel-Sortierung, Nachweis-Projektion und EntityGraph | Skalierung und SQL-Zähler pro Aktion |
| Planung / Simulation | GET mit Automatik, 10 Kategorien, Änderungsfähigkeit, orphanRemoval | Tatsächliche UPDATEs bei unverändertem GET; Förderberechnung |
| Abrechnung / Belege / Reisekosten / Dokumente / PDF | Abrechnungs-GET mit Synchronisation, Reisekosten-Sammlungsersatz, Uploadtransaktion, PDF-Renderer-Stichprobe, Tabellenstatistik | Upload-, PDF-, Positions- und Belegpfade je Datenmenge |
| Fahrten | Mapping mit Repository-Aufrufen je Fahrt/Boot; Kilometeraggregation | Query-Zahl und Payload je Flottengröße |
| Vermietung / Finanzen | Neue Umsatzberechnung mit Volltabellenladen, Hintergrundausführung, kostenlose Buchungen, Airbnb-Import | Zeiten nach Jahr/Buchungsmenge, SQL-Profile |
| Personen / Mitglieder / Vereine / Administration | Gemeinsames Mapping, Tabellenstatistik und Anfrage-Audit | Detaillierte Endpointprofile offen |
| Authentifizierung / Mandanten | Tokeninterceptor, AuditFilter, Schemawechsel und Rücksetzen; PROD-Migrationssignaturen | Token-Refresh-Häufigkeit, JWT-/Poolzeiten |
| WordPress / externe Schnittstellen | Integrationen inventarisiert; Airbnb-Netzwerk außerhalb äußerer Schreibtransaktion positiv geprüft | Latenz und reale Aufrufhäufigkeit |
| Zählerstandimport | Implementierung identifiziert, Tabellenstatistik gelesen | Importlaufzeit und Datenwachstum |
| Heizungssteuerung | Kein passender implementierter Heizungs-/Climate-Pfad in geprüften Java-/Integrationsdateien gefunden | Eventuelle externe Implementierung nicht ausgeschlossen |
| Infrastruktur / Scheduler / Monitoring | Alle benannten VMs erreichbar; Node-Metriken, Scheduler-Inventar und DB-Metadaten | Backupkorrelation, Hypervisor, aktuelle Pool-/JVM-Zeitreihen |

## Entlastende Befunde

- Kein Swapverbrauch im Host-Snapshot; reichlich verfügbarer RAM. Das schließt kurze frühere Engpässe nicht aus.
- Keine ungegranteten Locks oder idle-in-transaction-Verbindungen im DB-Snapshot. Eigener Messzugriff ist die aktive Transaktion.
- Alle fünf Tenant-Schemata besitzen dieselbe geprüfte Spaltensignatur, Indexanzahl und Liquibase-Signatur. Keine vollständige Gleichheit aller Constraints/Indexdefinitionen daraus ableiten.
- KJFP-Nachweisdetails verwenden bereits einen EntityGraph; pauschaler N+1-Vorwurf für diese Beziehungen wäre unbelegt.
- Sollbeitragsberechnung führt in der untersuchten Regelmethode keine Repository-Abfrage pro Teilnehmer aus; sie sortiert die vorhandenen Regeln wiederholt.
- `spring.jpa.open-in-view=false`; Schema-Provider setzt beim Freigeben auf `kanu` zurück und verwirft Verbindungen bei Fehlern.
- Airbnb-Feedabruf erfolgt laut Service bewusst außerhalb einer äußeren Buchungstransaktion.

## Bearbeitungsstatus

Phase 1 ist als dokumentierte Bestandsaufnahme mit expliziten Versions-/Zugangslücken abgeschlossen. Phase 2 wurde auf PROD durchgeführt, bleibt für reale KJFP-Aktionszeiten und SQL-Statementzeiten unvollständig. Phase 3 liefert einen priorisierten Bericht und überprüfbare nächste Schritte; er ist kein vollständiger Nachweis der subjektiven Verlangsamung. Nach ca. 09:43 CET traten SSH-Resets und danach Timeouts auf. Ein JVM-/Log-Leseversuch lieferte deshalb keinen verwertbaren Beleg; der lokale hängende SSH-Prozess wurde beendet. Keine Ursache des Verbindungsabbruchs unterstellt.

Nginx-Version und aktive Grundeinstellungen sind lesend belegt: gzip on, access_log ohne im Hauptconfig-Ausschnitt definiertes Timingformat. Die separate Prüfung der Site-Konfiguration und Aggregation der Zugriffslogs scheiterte am Verbindungsabbruch; daraus wird kein endgültiger Beweis für fehlendes Request-Timing abgeleitet.

## Historie und Grenzen

Programmentwurffelder im Namenszweig stammen laut git blame aus `03be6afa` vom 13.11.2026. Dieser konkrete Defekt ist historisch zugeordnet. Eine zeitliche Korrelation mit der subjektiven Verlangsamung ist damit nicht bewiesen. Update- und Planungspfade existieren teils erheblich länger. Keine frühere Version wurde auf PROD gestartet.

Keine synthetischen Schreibaktionen, kein Lasttest und keine fachliche Optimierung. Keine Messung authentifizierter Geschäftsendpoints durch den Agenten, weil selbst GET Planung schreibt und AuditFilter für persönliche Konten Schreibzugriffe auslöst. Vorhandene echte Nutzeraufrufe und vorhandene Logs sind dafür der geeignete nächste Schritt. Nicht erhobene Werte bleiben ausdrücklich offen.
