# Performance-Monitoring

## Ist-Zustand

Bestehendes zentrales Prometheus 3.11.3 mit 15-s-Scrape, Node Exporter für alle vier Anwendungs-VMs und Monitoring-VM, zusätzlichem Offline-Proxmox-Target. Alle sieben Targets waren up. Grafana-/Loki-Ports vorhanden; Versionen und vollständige Dashboard-/Alertregeln nicht direkt verifiziert. Kein paralleler Monitoringstack nötig.

Spring Boot Actuator ist enthalten; Exposition laut geprüftem Anwendungskonfigurationsstand nur health/info. Keine micrometer-registry-prometheus im installierten JAR gefunden. Keine http_server_requests-, JVM-, Hikari- oder pg_stat-Serien im vorhandenen Prometheus. Vorhandene Node-Daten erlauben keine Endpoint-Latenzrekonstruktion. Die interne API kann unabhängig davon Metriken im Speicher führen; fehlendes Scraping ist kein Beweis, dass Micrometer intern gar nichts erfasst.

## Ergänzungsvorschlag, noch nicht umgesetzt

- Bestehendes kcMonitoring um abgesicherten Backend-Scrape ergänzen: Prometheus-Registry, Actuator-Freigabe nur intern/autorisiert und Netzfilter. Kein öffentlich ungeschützter Managementzugriff.
- HTTP-Histogramme nach normalisiertem Routentemplate, Methode und Statusklasse; P50/P95/P99, Requestanzahl und Fehlerrate. Keine Datensatz-IDs, Personen, Sitzungsschlüssel oder freie URLs als Labels.
- JVM-Heap/GC-Pausen, Threads, Hikari aktive/idle/pending/max, Erwerbs- und Timeoutzeiten. Normale SQL-Zähler zunächst auf TEST an Ereignisse koppeln.
- PostgreSQL Exporter über vorhandenen Stack mit geeigneter Leseberechtigung. Locks, Transaktionsalter, Verbindungen, Tempfiles, WAL/Checkpoints und Autovacuum. pg_stat_statements erst separat freigeben; Querytext nicht unkontrolliert exportieren.
- Scheduler-Laufzeit, Erfolg/Fehler und letzte Ausführung nach begrenztem Jobnamen, ohne freie Tenant-/Datensatzlabels.
- Browser-Messung trennt Submit→Response, nachgelagerte GETs und UI-Bedienbarkeit. Vorhandene echte Nutzeraktionen bevorzugen; Telemetrie-Sampling und Datenschutz vorher klären.

## Vorgeschlagene Warnungen

| Signal | Bedingung, zunächst auf TEST abstimmen |
|---|---|
| API-Latenz | P95 über Aktionsziel 15 min, nur bei ausreichendem Requestvolumen (z. B. >=100 im Fenster) |
| Regression | P95 >1.5× vergleichbarer Baseline und über absolutem Mindestwert, 15 min |
| Pool | pending >0 anhaltend 5 min oder Connection-Timeouts; aktive/max als Kontext |
| DB-Transaktion | Alter >60 s über mindestens 5 min; tatsächliche Wartesituation separat |
| GC | erhöhter Pausenanteil über 10–15 min, passend zum JVM-Profil |
| Hintergrundjob | Laufzeit >2× dokumentierter Baseline oder fällige Ausführung fehlt, jobabhängig |
| Ressourcen | RAM verfügbar <10 % oder I/O-/CPU-Sättigung anhaltend; Hypervisor und Gast gemeinsam bewerten |

Schwellwerte sind Vorschläge, keine aktiven Alarmregeln. Gruppierung, for-Dauer, Wartungszeiten und Benachrichtigung nur bei anhaltender Störung vermeiden tägliches Rauschen. Keine Benachrichtigungen versendet.

## Scheduler-Inventar, lokaler Stand

| Job | Häufigkeit laut Code | Prüffokus |
|---|---|---|
| PostalCodeImportScheduler | monatlich am 1., 03:00 | Import-/Backupüberschneidung, große Stammdatentabelle |
| JahresmietstatusScheduler | täglich 00:01 Berlin | Tenantdurchlauf / Schreibmenge |
| JahresperiodenScheduler | konfigurierbar, Standard täglich 06:00 Berlin | Wiederholung unveränderter Perioden |
| HausmeisterBerichtScheduler | sonntags 15–23 Uhr alle 5 min Berlin | Fälligkeitsprüfung vs. tatsächlicher Versand |
| AirbnbImportScheduler | fixedDelay Standard 15 min, Start 60 s | Feed-/Tenantdurchlauf, Netzwerkfehler |
| KostenloseBuchungScheduler | fixedDelay 60 s | Schemainventar und fällige Buchungen je Tenant |
| AuditSessionCleanupService | fixedDelay 5 min | Session-Updates und Indexnutzung |
| UmsatzHintergrund | ereignisgetriebener Executor, je Tenant gebündelt | Mehrjahresberechnungen und Poolkonkurrenz |

Zeitplan aus Code ist nicht identisch mit tatsächlich geladenen PROD-Overrides. Laufzeiten, Überlappungen und Auswirkung parallel zu Benutzern noch nicht gemessen. Betriebssystemtimer wurden zusätzlich erfasst; Backup-Cron und Proxmoxjobs noch nicht vollständig korreliert.
