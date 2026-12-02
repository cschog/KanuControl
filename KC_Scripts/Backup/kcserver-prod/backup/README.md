# kcserver-prod: Konfigurationsbackup und Deployment-Retention

## Infrastruktur und Sicherungsumfang

Proxmox `192.168.100.2`, MyBook8TB ext4, UUID
`69192cd5-c95e-4709-a5b3-7ae117eed764`. Export
`192.168.100.2:/mnt/mybook8tb/KC_Backup` ist auf kcserver-prod
`192.168.100.32` unter `/mnt/mybook8tb` als NFS4.2 eingebunden.

| System | Konfigurationsbackups |
|---|---|
| Proxmox | /mnt/mybook8tb/KC_Backup/configs/kcserver-prod |
| kcserver-prod | /mnt/mybook8tb/configs/kcserver-prod |

`/etc/kc-backup.conf` ist die zentrale, root-eigene Bash-Konfiguration (0600).
Sicherungsquellen: `/opt/kcserver`, `/etc/systemd/system`, `/home/chris`,
`/etc/kcserver`, `/opt/kc-backup`, die beiden KC-Konfigurationsdateien,
`/etc/exim4`, `/etc/mailname`, `/etc/fstab`, KC-Cron, KC-Logrotate und Promtail.
Externe zusätzliche Spring-Konfiguration muss als absolute Quelle explizit in
BACKUP_PATHS und ggf. REQUIRED_MEMBERS aufgenommen werden. Kein automatisches
Ausführen oder Protokollieren der EnvironmentFile-Inhalte.

Ausgeschlossen: `opt/kcserver/kcserver.jar.before-*`. Aktuelle `kcserver.jar`
bleibt enthalten. Archive sind 0600, Kategorien 0700, Logs/Status lokal 0700.
Das Backup enthält Zugangsdaten und ist entsprechend zu behandeln. Bestehende
Archive werden nicht umgeschrieben. Die Kategorie-Berechtigungen schützen auch
bisherige Archive gegenüber unprivilegierten NFS-Benutzern; privilegierte
LAN-Clients unter no_root_squash bleiben Teil des bestehenden Vertrauensmodells.

## Ablauf, Zeitplanung und Aufbewahrung

Daily 03:00: gemeinsamer Backup-Lock, geteilter Deployment-Lock,
Konfigurations-/NFS-/Quellprüfung, Schreibprobe, TAR mit relativem Pfad,
gzip- und TAR-Lesetest, Pflichtdateien-/Ausschlussprüfung, atomare Veröffentlichung
unter `kcserver_YYYYMMDD_HHMM.tar.gz`, erst danach Retention. Vorher
`.tar.gz.incomplete`; keine Wiederverwendung oder automatische Löschung solcher
Dateien. Eindeutigkeit: zweiter Lauf in derselben Minute bricht bei Kollision ab,
ohne zu überschreiben. Bei tar-Fehler, auch veränderter Quelle, keine Veröffentlichung.

Weekly Sonntag 03:45 und Monthly am Monatsersten 04:15 übernehmen ein vollständig
validiertes Daily **vom selben Kalendertag**, höchstens sechs Stunden alt, nicht
future-datiert. Monthly hängt nicht mehr von Weekly ab. Ein Stand je ISO-Woche
bzw. Kalendermonat, Wiederholungen prüfen den vorhandenen Stand und sind
idempotent. Nur abgeschlossene Archive werden berücksichtigt; alte Daily-Dateien
mit historischen Rollback-JARs oder ohne Pflichtdateien werden nicht übernommen.

Hardlink ist Standard: gleicher Datenträger, gleiche Inode, Linkzahl mindestens
zwei. Fallback: temporäre Kopie, vollständige Archivprüfung plus Bytevergleich,
atomare Veröffentlichung und Warnung. Vorhandene Archive werden nie
überschrieben oder nachträglich dedupliziert. Entfernen eines Daily-Links lässt
Weekly/Monthly unverändert erreichbar.

KEEP_DAILY=15, KEEP_WEEKLY=8, KEEP_MONTHLY=12 zählen erfolgreiche, abgeschlossene
Stände nach Zeitstempel im Namen. Historischer Überbestand läuft mit
MAX_DELETE_PER_RUN=2 schrittweise aus; die Zielgrenze wird dann nicht sofort
erreicht. Im Normalbetrieb wird bei einem zusätzlichen Stand der älteste
entfernt. Bei Überbestand erlaubt die zweite Löschung zusätzlich den Abbau
eines Altstands; mit Limit 1 würde der Überbestand bei jedem neuen Stand
konstant bleiben. Eine Erhöhung des Löschlimits bedarf einer bewussten Prüfung.
Nur reguläre Dateien mit exakt passendem Archivnamen, nur in drei expliziten
Kategorien, keine Symlinks oder rekursiven Löschungen. Kategorie und NFS werden
unmittelbar vor jedem Löschen nochmals geprüft. Andere Sicherungssysteme
bleiben unberührt.

MIN_FREE_KIB=1048576 und MIN_FREE_INODES=1000 sind Mindestreserven vor dem Lauf,
keine garantierte Prognose der späteren Archivgröße. ENOSPC bleibt ein Fehler
ohne Veröffentlichung/Retention. Eine Unterschreitung nach erfolgreichem Backup
wird als Warnung gemeldet.

## Bedienung und Fehlerbehandlung

```bash
/opt/kc-backup/kcserver-backup.sh --help
/opt/kc-backup/kcserver-backup.sh --check
/opt/kc-backup/kcserver-backup.sh --dry-run
/opt/kc-backup/kcserver-backup.sh
/opt/kc-backup/kcserver-weekly.sh --dry-run
/opt/kc-backup/kcserver-monthly.sh
```

--check listet Quellen und vorhandene Archive, prüft erwartetes NFS und freie
Bytes/Inodes. --dry-run zeigt zusätzlich den aktuellen Retention-Plan mit
KEEP/DELETE. Beide erstellen/löschen keine Archive oder Statusdateien und
führen keine Schreibprobe aus. Sie können das bestehende automount aktivieren.
Write-Zugriff wird erst im echten Lauf geprüft. Keine Prognose neuer Archivgröße.

Exit-Codes: 0 erfolgreicher Archivstand (ggf. Warnung), 2 Konfiguration/Argumente,
20 Mount/Pfad/Platz, 21 Quellen/Pflichtdateien, 22 Namenskollision,
23 tar/Transfer, 24 Archivvalidierung, 25 fehlender/veralteter Daily-Stand,
26 Übernahme/Hardlink-Prüfung, 75 Lockkonflikt, 130/143 Signal, sonst Werkzeugfehler.
Retentionfehler nach gültiger Veröffentlichung werden als Warnung geführt;
der erfolgreiche Archivstand und dessen Zeitstempel bleiben erhalten.

NFS: Quelle, Mountpunkt und Dateisystemtyp müssen stimmen. autofs allein genügt
nicht. Pfade werden nach Wechsel ins verifizierte Dateisystem relativ benutzt;
der Arbeitsverzeichnisbezug verhindert lokales Ausweichen bei einem Unmount.
Kein automatisches Remounten, kein Fallback auf die VM-Platte, kein Wechsel
auf soft-NFS. Verzeichnisse werden dort nicht vom Backup neu angelegt.

Ein hard-NFS-Aufruf kann im Kernel ununterbrechbar blockieren. timeout oder
SIGKILL garantieren keine Beendigung. Deshalb lokale running-Statusdatei und
Metriken **vor** NFS-I/O; lokaler Watchdog alle zehn Minuten, Alarm ab zwei
Stunden. Ein blockierter Worker behält sein Lock. Keine weiteren Worker erzwingen,
Lockdatei nicht löschen, kein lazy-/force-Unmount. Zuerst Server, Datenträger und
Netz prüfen; Wartung gemeinsam mit anderen NFS-Nutzern abstimmen.

## Logs, Status, Mail und Monitoring

Logs `/var/log/kc-backup/kcserver-{daily,weekly,monthly}.log`, Deployment-Log
`kcserver-deployment-retention.log`, Watchdog `watchdog.log`.
Logrotate täglich, 30 Dateien, Kompression verzögert. Kein copytruncate;
laufende Prozesse schreiben bis zum Ende in die geöffnete Datei.

Atomare TSV-Statusdateien `/var/lib/kc-backup/{daily,weekly,monthly}.status`:
last_attempt/last_success als Unixzeit, status, archive, bytes, duration,
exit_code und reason. last_success wird bei Fehlern nicht auf null gesetzt.
Die Statusdatei ist Datenformat, nicht als Shellcode ausführen.
Bei Lockkonflikt keine Überschreibung des aktiven Worker-Status; separater
Logeintrag/Mail. Temporäre Archive bei Fehlern bleiben zur Diagnose liegen,
werden nie als Quelle akzeptiert. Kontrollierte manuelle Entfernung erst nach
Wiederherstellung des Mounts, ohne aktiven Worker, unter Backup-Lock.

Mail nach jedem regulären Versuch über Exim/sendmail, Absender
`info@kanucontrol.de`, Empfänger `c.schog@icloud.com`, beide konfigurierbar.
Betreff OK/WARNING/ERROR, Laufzeit, Archivgröße, NFS, Validierung, Anzahlen,
Speicher, Hardlink/Kopie, Löschliste, Warnungen und Logpfad. Frühe Fehler melden
noch nicht ermittelte Daten als unknown. Mail-Einlieferungsfehler werden separat
protokolliert und als Metrikwarnung geführt; Archiv-Erfolg bleibt bestehen.
Einlieferung ist keine Zustellungsbestätigung; Exim-Queue/Logs prüfen.
Fehlerhafte Konfiguration kann bereits vor Einrichtung von Logs/Mail abbrechen:
Cron-Ausgabe und fehlende/überfällige Metriken dienen als zweite Kontrolle.

Textfile-Metriken `/var/lib/node_exporter/textfile_collector/kc_backup_*.prom`:
Zeit letzter Versuch/Erfolg, in_progress, Exitcode, Archivgröße, Warnflag.
Node Exporter muss dieses Verzeichnis lesen; Regeldatei und Promtail-Erweiterung
liegen im Installationspaket. Keine zentralen Systeme werden automatisch geändert.
Prometheus muss den KC-Exporter scrapen und die Alarmregeln laden; Alertmanager
muss einen getesteten Empfänger haben. Ohne das ist zentrale Alarmierung nicht
abgenommen. Watchdog liest ausschließlich lokalen Zustand und mailt höchstens
alle sechs Stunden pro Kategorie bei hängendem/überfälligem Lauf. Vor dem ersten
Lauf existieren noch keine Statusdateien; Missing-Metrics-Alarm deckt das ab.

## Deployment und Rollback

`/etc/kc-deployment.conf`: KC_DEPLOY_KEEP_ROLLBACKS=5 und
KC_DEPLOY_PROTECTED=(...) mit exakten JAR-Basisnamen. Schutzdateien zählen
zusätzlich zu den fünf regulären historischen JARs. Nur reguläre Dateien nach
`^kcserver\.jar\.before-[0-9]{8}-[0-9]{6}$`; Sortierung nach Dateiname, nicht mtime.

Upload wird außerhalb der Backup-Quellen gestaged. Remote-Empfänger hält den
Deployment-Lock exklusiv über Austausch, Neustart, Healthchecks und Bereinigung;
Backup hält denselben Lock geteilt. Fehlgeschlagenes Deployment führt niemals
zur Retention oder automatischer DB-Rückmigration. Fehlgeschlagene Uploads/
Deployments können geschützte Staging-Verzeichnisse unter /var/tmp behalten;
erst nach Diagnose entfernen. Nicht das alte .jar.new-Verfahren parallel benutzen.

```bash
/opt/kc-backup/kc-deploy-retention.sh --dry-run
```

Manueller JAR-Rollback nur nach Prüfung der DB-Migrationen und zugehörigen
PostgreSQL-Sicherung. JAR vorher in KC_DEPLOY_PROTECTED aufnehmen. Den gesamten
manuellen Austausch/Neustart/Healthcheck unter exklusivem
`flock /run/lock/kcserver-deploy.lock` ausführen. Kein automatischer DB-Rollback.
Unkoordinierte manuelle Deployments können durch Locks nicht verhindert werden.

## Restore

1. Archiv wählen, Rechte schützen; gzip -t und tar -tzf vollständig prüfen.
2. Zunächst in ein neues, root-exklusives Restore-Verzeichnis extrahieren,
   nicht ungeprüft nach /. Pflichtdateien und fehlende historische JARs prüfen.
3. Externe Dienste (PostgreSQL/Keycloak) und separat gesicherte Datenbanken
   passend zum Anwendungsstand bereitstellen. Dieses Archiv ist kein DB-Backup.
4. JAR, /etc/kcserver, Service/Drop-ins und benötigte EnvironmentFiles nach
   Prüfung gezielt wiederherstellen, Eigentümer/Rechte setzen, Benutzer chris
   bereitstellen. Keine gesamten systemd-/home-Verzeichnisse blind überschreiben.
5. Backup-/Mail-/Monitoring-Konfiguration gezielt wiederherstellen. fstab dient
   als Referenz, nicht ungeprüft auf eine neue VM kopieren. Mount erst prüfen.
6. systemctl daemon-reload, Dienst starten, stabilen MainPID und
   http://127.0.0.1:8090/v3/api-docs prüfen. Fachlichen Funktionstest ergänzen.
7. Auf einer isolierten Restore-VM mit Testzugängen prüfen. Produktionszugänge
   dürfen keine Testmails/Schreibzugriffe auf produktive Fremdsysteme auslösen.

Synthetische Restore-Tests sind automatisiert; ein vollständiger Anwendungs-
Restore mit PostgreSQL/Keycloak und ein produktiver Ausfalltest bleiben separate
Abnahmeschritte. Originalskripte und Cron vor Installation sichern. Detaillierte
Installation, Skript-Rollback und separat freizugebende Proxmox-/NFS-Änderungen
stehen in docs/INSTALLATION.md und docs/PROXMOX.md des Lieferpakets.
