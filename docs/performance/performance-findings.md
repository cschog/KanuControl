# Priorisierte Befunde

Keine Performance-P1 oder gemessene Laufzeit-P2 belegt. P1 bei PERF-001 bezeichnet ausschließlich den fachlichen Datenverlust. P2 bei PERF-010 bezeichnet die nachgewiesene Messlücke. P4-Kandidaten vor Optimierung messen. Alle Maßnahmen sind Vorschläge, nicht umgesetzt.

## PERF-001 – KJFP Programmentwurf

- Priorität: P1 fachlich; keine Performance-P1
- Nachweisart: Durch Test nachgewiesen; PROD-Bytecode bestätigt
- Benutzeraktion: Veranstaltung umbenennen, Entwurf auslassen
- Dateien/Methoden: `core/service/veranstaltung/VeranstaltungServiceImpl.java:514–522` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: Im Namenszweig werden beide Entwurfsfelder unabhängig von ihrer Anwesenheit gesetzt. Bei Null werden sie gelöscht. Bei mitgesendetem Entwurf erfolgt die Bereinigung später erneut.
- Belege/Messwerte: Bestehender Test 1/1 grün; erweiterter Test 2 ausgeführt, 1 fachlicher Fehler: erwarteter Titel, tatsächlich null. PROD-Bytecode enthält denselben Zweig. Commit 03be6afa, 13.11.2026.
- SQL/HTTP/Zeiten: Keine SQL-/HTTP-Laufzeit gemessen.
- Vorschlag: Namenszweig auf Name begrenzen, vorhandene explizite Entwurfsprüfung beibehalten; Test für Name+ausgelassen, explizites Löschen und unverändert.
- Erwarteter Nutzen, nicht gemessen: Verhindert Datenverlust; vermeidet doppelte HTML-Bereinigung bei Name+Entwurf.
- Risiko / erforderliche Tests: Patch-/Null-Semantik und Leerstring fachlich absichern.
- Aufwandsschätzung: Klein, ca. 0.5 Tag einschließlich Review.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-002 – KJFP Frontend

- Priorität: P4 bis Zeitmessung
- Nachweisart: Durch Codeanalyse bestätigt
- Benutzeraktion: Veranstaltung speichern
- Dateien/Methoden: `Client src/kjfp/components/veranstaltung/VeranstaltungenScreen.tsx:236–260; core/components/context/AppProvider.tsx:17–33` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: Nach erfolgreichem Update wartet die Maske auf fetchData und reloadContext. Der Kontext lädt active-schema und danach aktive Veranstaltung. Erst anschließend wird Bearbeiten beendet.
- Belege/Messwerte: Statisch: ein Speicherrequest plus Listenrequest plus Schemarequest plus bei KJFP/Admin Aktivrequest = vier HTTP-Aufrufe im direkten Pfad. Folgeeffekte können weitere erzeugen; keine gemessene Netzwerkanzahl.
- SQL/HTTP/Zeiten: Speicherdauer ≈ PUT + max(Liste, Schema+Aktiv) + Rendern; Zeitanteile offen.
- Vorschlag: Response sofort in Detail-/Listenstate übernehmen; Kontext nur bei betroffenen Feldern gezielt aktualisieren. Erst Browser-Timing erfassen.
- Erwarteter Nutzen, nicht gemessen: Weniger Reloads und kürzere Wartezeit möglich; Einsparung nicht quantifiziert.
- Risiko / erforderliche Tests: Aktiver Kontext, Sortierung, Seitenwechsel, Warnungen und Fehler getrennt konsistent halten.
- Aufwandsschätzung: Mittel, ca. 1–2 Tage mit UI-Tests.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-003 – KJFP Backend

- Priorität: P4 bis Zeitmessung
- Nachweisart: Durch Codeanalyse bestätigt
- Benutzeraktion: Veranstaltung speichern
- Dateien/Methoden: `core/service/veranstaltung/VeranstaltungServiceImpl.java:548–713` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: Mit übermittelter Leiter-ID werden Person, vorhandener Leiter und Teilnehmerzuordnung auch ohne Leitungswechsel verarbeitet. Referenzen werden erneut aufgelöst; Finanzgruppe wird bei KJFP immer über getOrCreate geprüft.
- Belege/Messwerte: Mindestens drei explizite Repository-Leseaufrufe im Leiterzweig plus Teilnehmer-save; keine Gleichsetzung mit drei SQLs, da Persistence Context/Flush eingreifen.
- SQL/HTTP/Zeiten: SQL-Zahl, UPDATE-Zahl und Lockzeit nicht gemessen. save(managed) garantiert kein UPDATE.
- Vorschlag: Unveränderte IDs erkennen; ausschließlich nach fachlicher Prüfung redundante Pfade überspringen, Finanzgruppeninvarianten erhalten.
- Erwarteter Nutzen, nicht gemessen: Weniger Repositoryarbeit möglich; tatsächlicher Zeitgewinn offen.
- Risiko / erforderliche Tests: Leiterrolle, KJFP-Umschaltung, Alters-/Aktivitätsvalidierung und fehlende Finanzgruppe dürfen nicht übersprungen werden.
- Aufwandsschätzung: Mittel, 1–2 Tage.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-004 – KJFP Planung

- Priorität: P4 bis Schreibmessung
- Nachweisart: Durch Codeanalyse bestätigt
- Benutzeraktion: Planung laden
- Dateien/Methoden: `kjfp/service/planung/PlanungService.java:69–99; PlanungAutomatikService.java:20–119; entity/planung/Planung.java:105–109` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: GET auf nicht eingereichte Planung führt in Schreibtransaktion Automatik aus: SONSTIGE_EINNAHMEN entfernen, zehn Kategorien berechnen, Positionen bei Bedarf erzeugen und Felder setzen. Cascade ALL und orphanRemoval aktiv.
- Belege/Messwerte: Zehn Berechnungspfade pro entsprechendem GET statisch gezählt. PROD-Statistik Planungpositionen belegt frühere Schreibzugriffe, keine kausale Zuordnung zum GET.
- SQL/HTTP/Zeiten: Keine bestätigte Zahl unveränderter UPDATEs; Dirty Checking kann Writes vermeiden.
- Vorschlag: In TEST SQL-Zähler für wiederholtes GET; Berechnung und Persistenzentscheidung bei fachlich identischem Ergebnis unterscheiden.
- Erwarteter Nutzen, nicht gemessen: Kürzere Transaktionen und weniger Writes möglich; noch nicht gemessen.
- Risiko / erforderliche Tests: Automatische fachliche Aktualisierung erhalten; GET nicht bloß readOnly markieren.
- Aufwandsschätzung: Mittel, 2–3 Tage inklusive Integrationstest.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-005 – KJFP Teilnehmer

- Priorität: P4
- Nachweisart: Durch Codeanalyse bestätigt
- Benutzeraktion: Teilnehmer stapelweise hinzufügen
- Dateien/Methoden: `kjfp/service/teilnehmer/KjfpTeilnehmerService.java:287–326` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: Je Person Person laden, Existenz prüfen, bei neuer Person Mitgliedsfunktion prüfen und Teilnehmer speichern.
- Belege/Messwerte: Für N neue Personen statisch 3N Repository-Lesemethoden + N save-Aufrufe; 10/30/50/100 => 30/90/150/300 Leseaufrufe. Kein SQL-Messergebnis.
- SQL/HTTP/Zeiten: SQL und Transaktionslaufzeit offen.
- Vorschlag: Personen und Zuordnungen gesammelt laden; Mitgliedsfunktionen in Sammelabfrage; Konfliktprüfung beibehalten.
- Erwarteter Nutzen, nicht gemessen: Repository-Aufrufe können von linearer Anfragezahl auf wenige Sammelzugriffe sinken.
- Risiko / erforderliche Tests: Duplikate, Tenantisolation, Rollen und Fehler-/Rollbacksemantik erhalten.
- Aufwandsschätzung: Mittel, 1–2 Tage.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-006 – KJFP Beiträge

- Priorität: P4
- Nachweisart: Durch Codeanalyse bestätigt
- Benutzeraktion: Beitragsübersicht laden
- Dateien/Methoden: `kjfp/service/beitrag/BeitragsregelService.java:25–54; teilnehmer/KjfpTeilnehmerService.java:100–165` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: Gleiche Beitragsregeln werden pro Teilnehmer neu sortiert. Zahlungsnachweise werden als Projektion und Details separat geladen; Details besitzen bereits EntityGraph.
- Belege/Messwerte: Regelsortierung N-mal mit ungefähr O(N R log R). Zwei explizite Nachweis-Lademethoden. Kein belegtes SQL-N+1 bei Sollbeiträgen.
- SQL/HTTP/Zeiten: Laufzeit und allokierter Speicher offen.
- Vorschlag: Sortierte Regeln einmal pro Anfrage vorbereiten; Nachweisdatenbedarf vor Zusammenlegung prüfen.
- Erwarteter Nutzen, nicht gemessen: Weniger Sortierung/Allokation; bei kleinen Regeln wahrscheinlich begrenzt.
- Risiko / erforderliche Tests: Sortierungspriorität, Altersgrenzen, Rollen und Zahlungen unverändert halten.
- Aufwandsschätzung: Klein bis mittel, 0.5–1 Tag.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-007 – Fahrten

- Priorität: P4
- Nachweisart: Durch Codeanalyse bestätigt
- Benutzeraktion: Fahrten / Kilometer öffnen
- Dateien/Methoden: `fahrten/service/FahrtenService.java:92–104,128–129` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: DTO-Aufbau lädt Kanus je Fahrt, Besatzung je Kanu und ggf. Lizenzprüfung; Kilometer lädt Besatzung je eingeschlossener Fahrt.
- Belege/Messwerte: Statisch verschachtelte Repository-Aufrufe. Bei F Fahrten und B Bootszuordnungen mindestens F Bootslisten + B Besatzungslisten plus bedingte Lizenzprüfungen im Mapping; zusätzliche Lazy Loads offen.
- SQL/HTTP/Zeiten: Keine SQL-Zeit gemessen.
- Vorschlag: Sammelladen nach Fahrt-/Boots-IDs oder gezielte Projektion; Kilometeraggregation mit passender Query prüfen.
- Erwarteter Nutzen, nicht gemessen: Anfragezahl kann von Fahrt-/Bootszahl entkoppelt werden.
- Risiko / erforderliche Tests: Leere Fahrten, Lizenzdatum, Doppelzählung, Crew und Datumsfilter absichern.
- Aufwandsschätzung: Mittel, 1–3 Tage.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-008 – Vermietung Umsatz

- Priorität: P4
- Nachweisart: Durch Codeanalyse bestätigt; PROD-Quellgleichheit nicht gesichert
- Benutzeraktion: Umsatzjahr anzeigen und Hintergrundwarnung
- Dateien/Methoden: `vermietung/service/UmsatzService.java:31–56,90–99; UmsatzHintergrund.java` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: Jahresberechnung lädt alle Buchungen, Snapshots, Tarife und weitere Listen; offene Buchungen erhalten Verbrauchsvorschau. Mehrere Jahre können erneut rechnen. Hintergrundausführung bündelt Trigger bereits je Tenant.
- Belege/Messwerte: Mehrere unbeschränkte findAll-Aufrufe. Große zukünftige Datenmengen erhöhen Arbeit auch bei ausgewähltem Jahr.
- SQL/HTTP/Zeiten: Keine nachgewiesene Benutzerblockade; Hintergrund läuft ausdrücklich nicht im HTTP-Thread.
- Vorschlag: Repräsentatives TEST-Profil; geeignete zeitliche Filter/Projektionen und gemeinsamer Berechnungskontext.
- Erwarteter Nutzen, nicht gemessen: Bessere Skalierung; keine aktuelle P1/P2 ohne Messung.
- Risiko / erforderliche Tests: Jahresübergreifende Buchungen, Reservierungsdatum, Dauervermietung und historische Tarife erhalten.
- Aufwandsschätzung: Mittel bis groß, 2–4 Tage.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-009 – Systemweiter Anfrage-Audit

- Priorität: P4; Messkandidat hoher Bedeutung
- Nachweisart: Durch Codeanalyse bestätigt; Schreibvolumen PROD gemessen
- Benutzeraktion: Jeder authentifizierte persönliche API-Aufruf
- Dateien/Methoden: `core/audit/AuditFilter.java:32–94; service/AuditSessionService.java:22–47; repository/AuditSessionRepository.java:15–49` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: Vor filterChain wird synchron registerOrUpdate in eigener Transaktion ausgeführt. UPSERT aktualisiert last_seen bei jedem passenden Request. Parallele Requests derselben Sitzung können auf gleicher Sessionzeile konkurrieren.
- Belege/Messwerte: PROD kumulativ 60271 audit_session-UPDATEs von 65379 insgesamt (~92.2 %). Kausalität des Volumens plausibel, Laufzeit-/Lockproblem noch nicht gemessen.
- SQL/HTTP/Zeiten: Statisch ein UPSERT pro passendem Request; keine Zeitmessung pro UPSERT und aktuell keine Warte-Locks.
- Vorschlag: Dauer/Lockzeit in TEST mit parallelen Folge-GETs messen; fachlich erlaubtes Heartbeatintervall erst abstimmen.
- Erwarteter Nutzen, nicht gemessen: Weniger synchrone Writes und Sessionzeilenkonkurrenz möglich.
- Risiko / erforderliche Tests: Online-/Logout-/Auditgenauigkeit erhalten; keine Sicherheitsprüfung entfernen.
- Aufwandsschätzung: Mittel, Messung 1 Tag; Änderung 1–2 Tage nach Abstimmung.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.

## PERF-010 – Monitoring / SQL-Beobachtung

- Priorität: P2 Messbarkeit
- Nachweisart: Durch Produktionsmessung nachgewiesen
- Benutzeraktion: Diagnose sämtlicher Aktionen
- Dateien/Methoden: `PROD Prometheus targets / series; JAR-Libs und application.properties; pg_extension` (Serverpfade relativ zu `kanucontrolServer/src/main/java/com/kcserver/`, sofern nicht Client angegeben).
- Ursache: Hostmonitoring vorhanden, aber keine API/JVM/Hikari/pg_stat-Serien. Prometheus-Registry im JAR nicht gefunden. In Anwendungs-DB fehlt pg_stat_statements; track_io_timing off.
- Belege/Messwerte: 7 Targets up; passende App-Metrikquery liefert leere Ergebnismenge.
- SQL/HTTP/Zeiten: Keine API-P50/P95/P99 oder SQL-Statementzeiten rekonstruierbar.
- Vorschlag: Vorhandenes kcMonitoring erweitern, abgesicherter Actuator-Scrape, Histograms und DB-Exporter/pg_stat_statements nach gesonderter Konfigurations-/Restartfreigabe.
- Erwarteter Nutzen, nicht gemessen: Erlaubt tatsächliche Ursachen- und Regressionsmessung; keine direkte Laufzeitverbesserung zugesagt.
- Risiko / erforderliche Tests: Labelkardinalität, sensible Daten, Overhead und Managementzugriff kontrollieren.
- Aufwandsschätzung: Mittel, 1–3 Tage nach Zugangs-/Konfigurationsprüfung.
- Status: Audit abgeschlossen für beschriebenen Nachweis; Umsetzung und zeitliche Verifikation offen.
## PERF-011 – Abrechnung wird beim Öffnen synchronisiert

- Modul / Aktion: KJFP, Abrechnung öffnen.
- Priorität / Nachweisart: P4, durch Codeanalyse bestätigt; keine Zeitmessung.
- Dateien: `kjfp/controller/abrechnung/AbrechnungController.java:24`, `kjfp/service/abrechnung/AbrechnungService.java:55`, `AbrechnungSynchronisationsService.java:40`.
- Ursache: GET ruft getOrCreate auf, kann Abrechnung anlegen und führt stets Synchronisation von Teilnehmerbeiträgen und KJFP aus. Danach werden Reisekosten, Teilnehmer und Rückzahlungen für die Zusammenfassung gelesen. Kein rein lesender Abruf.
- SQL/HTTP/Messwerte: mindestens ein fachlicher GET, mehrere explizite Repositoryzugriffe und potenzielle DML; konkrete SQL-/Schreibzahl und Laufzeit nicht gemessen. Keine Behauptung, dass unveränderte Positionen immer geschrieben werden.
- Auswirkung: Nachgelagerte Reloads können fachliche Berechnung und Schreibtransaktionen auslösen; passive PROD-Messung darf diesen GET nicht unbesehen selbst erzeugen.
- Vorschlag / erwarteter Nutzen: TEST-Profil für erstes und wiederholtes Öffnen; konsistente Änderungsentscheidung und gezieltes Aktualisieren prüfen. Nutzen nicht quantifiziert.
- Risiken / Tests: Zuschuss, Teilnehmerbeiträge, Reisekosten und automatische Belege müssen aktuell bleiben; Wiederholung ohne Änderung sowie Teilnehmer-/Zahlungsänderung prüfen.
- Aufwand / Status: Untersuchung ca. 1 Tag; Änderung erst nach Messung und Freigabe, nicht umgesetzt.

## PERF-012 – Reisekosten ersetzt untergeordnete Sammlungen

- Modul / Aktion: KJFP, Reisekosten speichern.
- Priorität / Nachweisart: P4, durch Codeanalyse bestätigt.
- Dateien: `kjfp/service/reisekosten/ReisekostenabrechnungServiceImpl.java:300–365`, `kjfp/entity/fahrkosten/Reisekostenabrechnung.java:82`.
- Ursache: Update leert Mitfahrer und Fahrtabschnitte und baut sie aus dem Request neu auf. Personen und Zuordnungsvalidierungen werden in verschachtelten Schleifen aufgerufen; Fahrtabschnitte besitzen orphanRemoval.
- Messwerte / SQL/HTTP: Keine Laufzeit oder DML-Zahl gemessen. Wiederholte findById-Aufrufe sind nicht automatisch wiederholte SQLs wegen Persistence Context. Bestehende Fahrtabschnitte können als Orphans entfernt und neue angelegt werden; exaktes Hibernate-Verhalten auf TEST zählen.
- Auswirkung / Vorschlag: Unveränderten Save gegen Änderung eines Abschnitts vergleichen; bei belegtem Nutzen nach stabiler Abschnittsidentität abgleichen und Personen gesammelt laden.
- Erwarteter Nutzen: Weniger Lösch-/Einfügearbeit möglich; nicht gemessen.
- Risiken / Tests: Reihenfolge, Mitfahrer, Ausschluss doppelter Abrechnung, Kilometer und Referenzintegrität erhalten; unveränderte Speicherung und Teiländerung absichern.
- Aufwand / Status: 1–3 Tage nach Messung; nicht umgesetzt.

## PERF-013 – Dokumentprüfung innerhalb der Uploadtransaktion

- Modul / Aktion: KJFP, Dokument hochladen.
- Priorität / Nachweisart: P4, durch Codeanalyse bestätigt.
- Datei: `kjfp/service/abrechnung/DokumentService.java:32,124–150,559–659`.
- Ursache: Uploadmethoden laufen unter Klassen-Schreibtransaktion. Nach Laden der Fachreferenz werden Dateiinhalt gelesen und Bild-/PDF-Dimensionen ermittelt; PDF wird mit Loader.loadPDF geöffnet. Damit kann Dateiverarbeitung nach bereits begonnener DB-Arbeit stattfinden.
- Messwerte / SQL/HTTP: Dateilimit 10 MiB laut Code. Transaktionsdauer, Speicherallokation, SQL- und Requestzahlen nicht gemessen.
- Vorschlag / erwarteter Nutzen: Datei-Vorprüfung auf TEST getrennt von Fachreferenz-/Persistenzphase profilieren; bei belegtem Nutzen Verarbeitung vor kurzen DB-Abschnitt verlagern. Zeitgewinn offen.
- Risiken / Tests: Datei- und Inhaltsprüfung, Größenlimit, Ausrichtung, Berechtigungsprüfung, Referenzkonsistenz und atomare Speicherung erhalten; kein ungeprüfter Inhalt darf persistiert werden.
- Aufwand / Status: 1–2 Tage nach Messung; nicht umgesetzt.

## PERF-014 – HTTP-401-Wiederholung ohne explizite Begrenzung

- Modul / Aktion: Systemweite Authentifizierung, fehlgeschlagener API-Aufruf.
- Priorität / Nachweisart: P4, durch Codeanalyse bestätigter Kontrollfluss; tatsächliches Auftreten nicht gemessen.
- Datei: Client `src/core/api/client/apiClient.ts:48–57`.
- Ursache: Auf 401 folgt updateToken(0) und erneuter Aufruf desselben apiClient. Eine explizite Retry-Markierung fehlt; liefert der wiederholte Request wieder 401 und Tokenprüfung wirft nicht, kann die Folge weiterlaufen. updateToken(30) vor normalen Requests bedeutet dagegen nicht, dass jedes Mal ein Netzwerk-Refresh erfolgt.
- Messwerte / SQL/HTTP: Anzahl tatsächlich wiederholter Requests und Token-Refreshes offen, keine Schleife auf PROD ausgelöst.
- Auswirkung / Vorschlag: In isoliertem TEST wiederholte 401 simulieren; Wiederholung auf einen Versuch begrenzen und anschließend verständlichen Authentifizierungsfehler behandeln.
- Erwarteter Nutzen: Verhindert mögliche Requestfolgen bei anhaltender 401; kein belegter Zusammenhang zur normalen KJFP-Speicherung.
- Risiken / Tests: Abgelaufenes Token, Refreshfehler, dauerhaftes 401 und erneute Anmeldung unterscheiden; keine Autorisierungsprüfung abschwächen.
- Aufwand / Status: Klein, 0.5–1 Tag; nicht umgesetzt.
