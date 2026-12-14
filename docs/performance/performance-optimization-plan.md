# Plan zur Abstimmung

Keine hier beschriebene Optimierung implementiert; kein Deployment. Reihenfolge richtet sich nach belegtem Risiko und benötigter Messbarkeit.

| Paket | Umfang / Ergebnis | Voraussetzung / Abnahme |
|---|---|---|
| A | PERF-001 separat korrigieren, roter Regressionstest wird grün | Fachliche Freigabe; Null/Leerstring und Name+Entwurf abgedeckt |
| B | Existierende Monitoringanlage um API/JVM/Hikari erweitern, normale Aktionen zeitlich erfassen | Abgesicherter Managementpfad; separate PROD-Konfigurations- und Deploymentfreigabe |
| C | TEST-Matrix für Update, Reloads, Audit-UPSERT und Planungs-GET | Synthetische Daten, SQL-/Writezähler, vergleichbarer Snapshot |
| D | Nach Messung redundante Reloads und unveränderte Leiterverarbeitung einzeln reduzieren | Vorher/Nachher-P50/P95, UI-/Kontextkonsistenz |
| E | Nach Messung Bulk-Teilnehmer und Fahrten-Abfragen sammeln | SQL-Skalierung und fachliche Gleichheit |
| F | Planung-/Abrechnungspersistenz, Reisekosten, Uploadtransaktion und Umsatzberechnung nur nach Profilbefund verbessern | Konsistenz-/Jahresgrenzentests, keine pauschalen Caches |

Paket B kann ohne pg_stat_statements beginnen; DB-Statementbeobachtung separat abstimmen. Falls shared_preload_libraries das Modul noch nicht lädt, wäre ein geplanter DB-Neustart erforderlich. Extension muss gezielt für die Anwendungsdatenbank eingerichtet werden; Rechte, query-text-Zugriff und Overhead zuvor prüfen. Keine eigenständige Aktivierung.

Pro Paket unabhängiger Commit/PR, relevante bestehende Tests, TEST-Performancevergleich und Review. Deployment auf PROD separat freigeben. Rollback: vorheriges Artefakt/Konfiguration; eventuelle spätere Indexmigration mit Liquibase und schreib-/lockbewusstem Rollout. Derzeit gibt es keine durch Messung begründete Indexänderung.

Keine geschätzten Millisekundengewinne als Zusage. Abnahme soll reale Vergleichswerte, Request-/SQL-Zahlen und funktionale Gleichheit enthalten. Ein grüner Unit-Test ersetzt keinen Produktionsvergleich.

Separates kleines Robustheitspaket: PERF-014 (einmaliger 401-Retry) zunächst isoliert testen und zur Freigabe vorlegen. Kein Nachweis als Ursache normaler Speicherlatenz.
