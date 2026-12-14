# PERF-001 und gezielte Speicherdiagnose – Ergebnis

Stand 14.12.2026. PERF-001 ist behoben und separat committed: `284f90a`. Diagnose ist auf ausdrücklichen Folgewunsch auch für PROD vorbereitet, standardmäßig deaktiviert. Kein Deployment, keine erzeugte PROD-Testaktion, keine PROD-Daten-/Schema-/Dienständerung.

## Messwerte und Quellen

Ein realer lokaler PostgreSQL-Servicevergleich wurde mit dem vollständigen Form-DTO, echten Spring-Service-/Transaktionsproxies und synthetischen Testdaten durchgeführt. Quelle: `followup-evidence/backend-prod-ready.log`, extrahierte Werte in `local-summary.json`. Java 21, Maven offline, lokales PostgreSQL, Testprofile test+junit, eigenes Schema. Je Fall 2 Aufwärmungen und 5 Messungen; Baseline vor jeder Messung außerhalb des Messintervalls committed zurückgesetzt. Quelle unverändert aus Audit-Snapshot plus hier dokumentierten Änderungen. Die Serien wurden geordnet durchgeführt; kein randomisierter Lasttest. Parallel gestartete lokale Build-/Browserprozesse sind mögliche Störgrößen. Deshalb keine Skalierungs-/PROD-/P95-Aussage aus diesen kleinen Stichproben.

Alle Zeiten in ms, Mediane. SQL bezeichnet hier JDBC-execute-Aufrufe; keine Batches im gemessenen Pfad.

| Fall | Service einschließlich Commit | Transaktion einschließlich Commit | JDBC-Ausführungen | JDBC-Summe | JDBC-Commit |
|---|---:|---:|---:|---:|---:|
| unverändert | 9,712 | 9,642 | 5 | 2,411 | 0,440 |
| Name geändert | 9,799 | 9,716 | 6 | 2,322 | 0,376 |
| Entwurf geändert | 8,162 | 8,079 | 6 | 1,397 | 0,335 |
| Hauptleitung + 4 Mitarbeiter, unverändert | 7,914 | 7,814 | 5 | 1,605 | 0,494 |

Die späteren Fälle sind nicht deshalb nachweislich schneller: Aufwärmung, JIT, Reihenfolge und kleine Stichprobe begrenzen den Vergleich. Vorläufige Kalibrierung hatte denselben JDBC-Pfad durch zwei verschachtelte DataSources doppelt gezählt. Das wurde vor obiger Auswertung korrigiert: nur die Bean dataSource wird umwickelt; finale Messungen zeigen eine Verbindung/einen Commit pro Vorgang. Diese frühen Rohwerte wurden nicht in die Tabelle übernommen.

In der lokalen vollständigen Payload werden Verein/Leiter/Unterkunft/Verpflegung trotz vorhandener Referenzen erneut über Repositorymethoden abgefragt; ihre jeweiligen Mediane sind 0,117 / 0,048 / 0,070 / 0,045 ms. Repositoryaufrufe sind nicht automatisch zusätzliche SQLs: der vorhandene Fetch-Join und Persistence Context können Referenzen bereits enthalten. Beitragsstruktur mit Lock: 0,723 ms. Programmbereinigung: 0,293 ms. KJFP-Warn-/Typberechnung: 0,007 ms. DTO-Mapping: 0,013 ms. Diese Messung weist keinen Sekundenengpass im DTO-Mapping oder in der KJFP-Berechnung nach.

## Die drei größten gemessenen Serviceabschnitte

Über 20 lokale Messungen, Median der Abschnittsdauer, einschließlich dortiger JDBC-/ORM-Arbeit:

1. Leitungsverarbeitung: 2,855 ms. Sie läuft auch bei erneut mitgesendeter unveränderter leiterId; bestehende Rolle suchen, Teilnehmer suchen/anlegen und speichern sowie Altersprüfung sind im Code belegt.
2. VK-Finanzgruppe sicherstellen: 1,604 ms. Bereits bestehende Gruppe wird erneut gesucht; sie wurde im Fixture vorher angelegt.
3. Veranstaltung mit Referenzen laden: 1,114 ms. Notwendiger Ladepfad mit Fetch-Joins, nicht als unnötige Arbeit eingestuft.

Das sind die drei größten nachgewiesenen lokalen Abschnitte, **keine nachgewiesenen Ursachen der historischen PROD-Verlangsamung**. JDBC-Zeiten sind darin enthalten und werden nicht nochmals addiert. SQL-Fingerabdrücke mit Anzahl, Summe und langsamstem Einzelaufruf stehen im JSON-Beleg. Kein einzelner lokaler Ausreißer wird zur PROD-Ursache erklärt.

## Gesamter Benutzerablauf und offene Messungen

Codepfad: Formularvalidierung → PUT (Tokenprüfung/-refresh davor möglich) → parallel Listenreload und Kontextreload; Kontext lädt active-schema und danach aktive Veranstaltung → React-Zustandsänderungen. Damit sind nach dem PUT drei explizite GETs belegt (bei KJFP-Berechtigung), bevor der Handler endet. Weitere durch Komponenten ausgelöste Requests müssen im Browser erfasst werden. Die Zahl ist eine Codepfadaussage, keine aus heutigen PROD-Aufrufen rekonstruierte Messung.

Vorhandene Audit-Metriken liefern Hostzustand, keine konkreten Speicheraktionszeiten. Der erneute direkte Log-Leseversuch als chris scheiterte am Dateileserecht. Der Benutzer stellte anschließend einen Logausschnitt bereit: lokal 3.547 parsebare Zeilen vom 14.12.2026, 00:53:28 bis 12:05:53 CET; kein Aufruf von /api/veranstaltungen und keine Requestdauerfelder. Quelle und SHA-256 sowie anonymisierte Auswertung: `edge-pasted-summary.json`. Der Ausschnitt ist abgeschnitten, keine Vollständigkeitsbehauptung. Dass heute niemand KC verwendete, widerlegt die berichtete frühere Verlangsamung nicht. Historische Zeiten sind ohne damalige Timingdaten nicht nachträglich rekonstruierbar.

Der beigefügte Ping zeigt 8/8 Antworten, 24,742–321,619 ms (Mittel 104,690 ms) und SSH-Abbrüche. Das ist ein Befund über die aktuelle administrative VPN-Verbindung, kein Nachweis zur damaligen Nutzerverbindung oder einer KJFP-Ursache. Auf Benutzerhinweis wurden weitere VPN-Zugriffe eingestellt.

Noch nicht gemessen: echte Browser-Gesamtzeit, HTTP-/Reload-Einzelzeiten, Transfergrößen und Serverzeiten desselben realen PROD-Speichervorgangs. Die vorbereitete Instrumentierung und der Browserkollektor schließen diese Lücken bei künftigen Vorgängen. Browserzeiten werden zunächst lokal sichtbar und nicht automatisch zentral gespeichert. Genaue Aktivierung, Begrenzung, Messdefinitionen und Rücknahme: `DIAGNOSE-BETRIEB.md`.

Zusätzlicher statischer Vertragsbefund: apiClient entpackt ApiResponse.data, während updateVeranstaltung/handleSave weiterhin eine SaveResponse-Hülle mit data/warnings erwarten. Das kann die Auswahl nach einem erfolgreichen PUT verlieren und Warnungen verwerfen. Kein Zeitnachweis; in dieser Diagnose nicht beiläufig korrigiert. Vor einem Release im Zielstand gezielt reproduzieren und separat behandeln. Vergleichbare unbedingte Detailfeld-Zuweisungen bei Teilupdates sind in `PERF-001.md` dokumentiert.

## Konkrete nächste Schritte, Aufwand und Risiko

Aufwände und mögliche Verbesserungen sind **Schätzungen**, keine gemessenen Optimierungsergebnisse.

| Reihenfolge | Maßnahme / Befund | Aufwand geschätzt | Risiko / erwartete Verbesserung |
|---|---|---|---|
| 1 | PERF-001 unabhängig veröffentlichen, nach Releaseprüfung | 0,5 Tag einschließlich Abnahme | niedrig; verhindert belegten Entwurfsverlust, keine Performancezusage |
| 2 | vorbereitete begrenzte Diagnose zunächst TEST prüfen, dann nach Freigabe auf PROD aktivieren; normale reale Aktionen abwarten | 0,5–1 Tag plus Beobachtungszeit | gering bis mittel wegen zusätzlichem JDBC-Wrapper/Messaufwand; liefert belastbare Zuordnung statt geschätzter Sekunden |
| 3 | Response-Hüllenvertrag im Zielrelease reproduzieren und separat korrigieren | 0,5–1 Tag | mittel; fachlich sichtbare Auswahl-/Warnungsverarbeitung, kein belegter Geschwindigkeitsgewinn |
| 4 | Nur falls PROD-Profil Leitungsverarbeitung bestätigt: unveränderte Leitung gezielt behandeln; Alters-/Rollen-/KJFP-Synchronisation erhalten | 0,5–1 Tag | mittel; lokale Abschnittszeit ca. 2,9 ms ist nur eine Größenordnung/Obergrenze für vollständigen Wegfall, kein versprochener Gewinn |
| 5 | Falls Reloads dominieren: Listen-/Kontext-Reload nach tatsächlich geänderten Daten einschränken und frische PUT-Daten nutzen | 1–2 Tage | mittel wegen mandantenweiter aktiver Veranstaltung und Kontextkonsistenz; Schätzung bis zu drei Requests weniger in geeigneten Fällen, Zeitgewinn erst nach Messung quantifizierbar |
| 6 | VK-Gruppensicherung nur bei nachgewiesenem relevanten Anteil optimieren | 0,5–1 Tag | mittel, da automatische Sicherstellung bestehen bleiben muss; lokal nur ca. 1,6 ms Abschnitt, derzeit kein dringender Zeitgrund |

Kein DB-Tuning, Cache, Index oder Umbau ohne zusätzlichen Befund. Notwendiges Veranstaltungsladen wird nicht wegen seines Rangs entfernt. Produktive Tenant-Isolation, Fachregeln und Berechnungen bleiben erhalten.

## Prüfungen und Commits

PERF-001: vorhandenen Test zuerst rot reproduziert (2 Tests, 1 fachlicher Fehler). Danach 32 betroffene Backendtests und zehn bestehende KJFP-Browserszenarien grün, einschließlich ergänzter Payloadprüfungen. Commit `284f90a`.

Diagnose: abschließender Backendlauf 59 Tests, 0 Fehler, 0 übersprungen; einschließlich echter lokaler Commitmessungen, Profil-/Schalterprüfung, Routen-/Kontextbereinigung, JDBC-Fehlerweitergabe, Schematrennung, Rate-Limit, Tenantgrenzen und ursprünglicher Fachtests. Ein erwarteter PostgreSQL-Constraintfehler gehört zum vorhandenen Rollback-Nachweistest und lässt den Test grün. Aktivierter Frontend-Produktionsbuild einschließlich TypeScript grün; bestehende Chunkgrößenwarnung, kein neuer Buildfehler. Alle elf KJFP-Browserszenarien sowohl mit aktivierter als auch deaktivierter Diagnose grün; der neue Test prüft PUT-/GET-Korrelation, Phasenzeiten, Paintabschluss und fehlende Geschäftsdaten in der Ausgabe. Kein vollständiger Lauf aller Backendklassen behauptet.

Rohbelege: `backend-prod-ready.log`, `frontend-prod-build.log`, ursprüngliche PERF-001-Belege sowie frontend-instrumentation-final.log und frontend-diagnostics-disabled.log unter `followup-evidence`. Unterwegs aufgetretene Testumgebungsprobleme (Sandbox-Ports/Mockito/PDF, doppelte synchronisierte class-Dateien, Profilreihenfolge und zu breit gefasster neuer Browser-API-Mock) wurden behoben bzw. aus frischer lokaler Buildkopie umgangen. Automatische Ausführungsfreigaben liefen mehrfach in ein Timeout; erfolgreiche Wiederholungen lieferten die genannten Belege, daraus entstand keine PROD-Änderung.

Arbeitsbasis: lokale Snapshot-Sicherung `96244a7`, übernommener Audit-Quellstand einschließlich bereits vorher vorhandener Änderungen. Das ist kein neuer freigegebener Produktivrelease. Originalprojekt und dessen uncommittete Änderungen bleiben unberührt. Diagnose-Commit: `097bd71`. Quellpatch beider Änderungen gegen den aktuellen Original-Arbeitsstand mit `git apply --check` erfolgreich geprüft; keine Anwendung vorgenommen. Bericht-Commit wird im Abschluss genannt.
