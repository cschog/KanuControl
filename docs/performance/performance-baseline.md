# Messbaseline

Messfenster: 14.12.2026 ca. 09:38–09:45 CET; genaue Zeitstempel in Rohbelegen. Momentaufnahme und vorhandener 24-h-Rückblick, kein Lasttest.

## Hosts

| VM | RAM gesamt MiB | RAM verfügbar MiB beim SSH-Snapshot | Swap genutzt MiB |
|---|---:|---:|---:|
| kcserver-prod | 3914 | 2808 | 0 |
| postgres-prod | 5864 | 5274 | 0 |
| keycloak-prod | 3854 | 2760 | 0 |
| edge-prod | 1906 | 1573 | 0 |
| monitoring-prod | 3854 | 2485 | 0 |

Backend-Dienst aktiv, 40 Tasks, Prozess-RSS 736668 KiB, systemd MemoryCurrent 865677312 Bytes (unterschiedliche Messgrößen). Prozesslaufzeit ca. 135117 s. Dies ist keine Pool-/Heapmessung.

## PostgreSQL

- Version 18.7; Datenbankgröße 319542975 Bytes (~304.7 MiB).
- 11 Verbindungen: zehn idle, eine aktive Messabfrage; kein idle in transaction im Snapshot.
- Kein ungegranteter Lock im Snapshot; kumulativ null Deadlocks laut pg_stat_database.
- Kumulativ 1003650 Block Reads und 86089263 Hits: Cache-Hit-Verhältnis ca. 98.85 %. Das ist kein Zeitintervall und kein Beweis für Storage-Sättigung.
- 16 temporäre Dateien, 18972672 Bytes (~18.1 MiB) kumulativ; Reset-Zeit leer. Zeitliche Zuordnung offen.
- shared_buffers 128 MiB, work_mem 4 MiB, effective_cache_size 4 GiB, max_connections 100. Keine pauschale Tuningempfehlung aus Einzelwerten.
- track_io_timing off. Nullwerte der pg_stat_io-Zeitspalten sind keine gemessenen Null-Latenzen.
- Installierte Extensions nur plpgsql und btree_gist; pg_stat_statements in dieser DB nicht installiert. Ob Modul vorab geladen ist, ist ohne pg_read_all_settings nicht verifiziert.
- Messbenutzer kcuser besitzt weder pg_monitor noch pg_read_all_stats/pg_read_all_settings. Sichtbarkeit entsprechend eingeschränkt.
- 65379 Tabellen-UPDATEs kumulativ, davon 60271 auf audit.audit_session (~92.2 %). Kein Beweis über Dauer oder unmittelbare Verursachung einzelner Benutzeraktionen.
- Größte Tabelle nach geschätzter Zeilenzahl postal_code: 307538. Große Geschäftstabellen: zaehlerstand ca.1255, Person 364, Buchung 231 (jeweils größter sichtbarer Mandant). Seq-Scans auf kleinen Tabellen sind häufig sinnvoll.
- Fünf Schemata: je 897 geprüfte Spalten und 167 Indizes. Je 190 Liquibase-Einträge mit identischer Signatur. Veranstaltungen exakt gezählt: 8 bzw. 2 in den beiden belegten Mandanten, sonst 0. Teilnehmerzahlen aus pg_stat sind Schätzungen.

## Monitoring

Sieben aktive Prometheus-Targets, alle up im Snapshot, Intervall 15 s. Host-Exporter, Prometheus und Offline-Proxmox-Exporter vorhanden; keine HTTP/JVM/Hikari/pg_stat-Metrikserien gefunden.

24-h-Abfragen und vollständige PromQL-Ausdrücke: `evidence/prometheus-baseline.json`. Min verfügbarer RAM ca. 70.7 % Backend und 89.5 % DB; maximale 5-Minuten-Disk-Busy ca. 4.96 % Backend und 0.49 % DB. Keine nachgewiesene anhaltende RAM- oder Disk-Sättigung im abgetasteten Fenster. Downsampling 5 min kann kürzere Spitzen auslassen.

Aktiv verbrauchte CPU (user/nice/system/irq/softirq, über Kerne normalisiert): höchster abgetasteter 5-min-Mittelwert in 24 h Backend ca. 0.82 %, PostgreSQL 1.14 %, Keycloak 4.32 %, Edge 0.73 %, Monitoring 18.67 %. I/O-Wartezeit wird dabei separat behandelt; kürzere Spitzen können fehlen.

CPU-Auswertung `1-idle` liefert teils unplausible gemeinsame Spitzen, die nicht zur Moduszerlegung passen. Diese Werte werden nicht als CPU-Engpass gewertet. Aktive CPU-Modi und Datenlücken müssen zusammen geprüft werden. Der anfänglich verwendete Ausdruck für mittlere Leselatenz enthält `clamp_min(...,1)` und unterschätzt bei geringer IOPS; daraus wird kein belastbarer Latenzwert abgeleitet.

## Noch keine Aktionsbaseline

| Metrik | Status |
|---|---|
| Speichern bis UI bedienbar | Nicht gemessen |
| Speicherrequest P50/P95/P99 | Nicht verfügbar |
| SQL-Anzahl und SQL-Zeit pro Aktion | Nicht verfügbar |
| Reload-Zeit pro Aktion | Codepfad bestätigt, nicht zeitlich gemessen |
| Locks / Verbindungen | Snapshot, kein durchgehendes Profil |
| HTTP- und SQL-Schreibzahlen je Aktion | Keine Messung; Codezahlen separat in Befunden |

Orientierungswerte aus Auftrag bleiben Ziele und sind keine erreichte Baseline. Reproduzierbar nachzumessen mit normalen Nutzeraktionen, Browser-Timing und später freigegebener TEST-Instrumentierung.
