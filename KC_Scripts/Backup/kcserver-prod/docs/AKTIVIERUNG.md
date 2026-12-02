# Produktive Aktivierung – 01.12.2026, Europe/Berlin

Nach ausdrücklicher Freigabe des Benutzers aktiviert. Manitu-Testmail wurde
vom Benutzer als angekommen bestätigt. Kein Neustart der KC-Anwendung;
MainPID unverändert 694. NFS nur neu geladen, nicht neugestartet/unmountet.

## Aktiviert und geprüft

- Proxmox Storage mybook8tb mit is_mountpoint=/mnt/mybook8tb.
- NFS-Export mit mountpoint=/mnt/mybook8tb; UUID-/ext4-Guard vor exportfs
  bei Start und Reload; BindsTo für mnt-mybook8tb.mount.
- vzdump-Hook prüft die UUID vor Jobs/Backups auf diesem Storage.
  /etc/pve/jobs.cfg per Prüfsumme unverändert: gleiche VM-Jobs und Retention.
- Daily 03:00, Weekly Sonntag 03:45, Monthly Monatserster 04:15 in
  /etc/cron.d/kc-backup; drei alte root-Cronzeilen entfernt, keine Doppelplanung.
- Neue Skripte, Konfiguration, Remote-Deployment-Helfer, Logrotate und
  lokaler Watchdog alle zehn Minuten aktiv.
- Node-Exporter-Textfile-Collector und zusätzlicher Promtail-Job aktiv.
  Prometheus liefert alle drei Kategorie-Metriken mit Exitcode null;
  Loki liefert die KC-Backup-Logs. node_textfile_scrape_error=0.
- Die fünf vorhandenen Rollback-JARs bleiben erhalten; Retention-Dry-Run
  plant keine JAR-Löschung. Nächstes Anwendungsdeployment verwendet die
  bereits im Repository angepassten Einstiegsskripte.

## Tatsächliche Sicherungen

| Lauf | Archiv | Bytes | Laufzeit | Ergebnis |
|---|---|---:|---:|---|
| Daily, erster Lauf | kcserver_20261201_1744.tar.gz | 95.144.970 | 5 s | OK |
| Weekly-Initialisierung | kcserver_20261201_1744.tar.gz | 95.144.970 | 1 s | OK |
| Monthly-Initialisierung | kcserver_20261201_1744.tar.gz | 95.144.970 | 1 s | OK |
| Daily, nach Monitoring-Aktivierung | kcserver_20261201_1746.tar.gz | 95.145.153 | 5 s | OK |

Das erste Archiv hat in allen drei Kategorien Inode 26870308 und Linkzahl drei:
einmal physisch gespeichert. Das zweite Daily enthält die aktivierte lokale
Monitoring-Konfiguration. Rund 90,7 MiB statt bisher rund 9,7 GiB pro Archiv.
gzip-/TAR-Prüfung, Pflichtdateien und Rollback-JAR-Ausschluss erfolgreich.

Aus dem letzten echten Daily wurden JAR, EnvironmentFile, Systemd-Service und
SMTP-Zugangsdaten in ein root-exklusives temporäres Verzeichnis extrahiert
und ohne Inhaltsausgabe byteweise verglichen: alle identisch. Testkopien wieder
entfernt. Kein vollständiger Anwendungsrestore und keine DB-Rückmigration.

Alle vier Backup-Mails von Manitu über TLS mit geprüftem Zertifikat und
SMTP-Authentifizierung angenommen; Exim-Queue zuletzt leer.

## Retention und korrigierte Übergangsgrenze

Bestand nach Aktivierung: 15 Daily, 12 Weekly, 3 Monthly.
Während echter erfolgreicher Läufe regulär gelöscht:

- daily/kcserver_20261117_0300.tar.gz
- daily/kcserver_20261118_0300.tar.gz
- weekly/kcserver_20260906_0300.tar.gz

Keine außerplanmäßige Massenbereinigung. Zunächst war MAX_DELETE_PER_RUN=1
installiert. Da ein neuer Stand plus nur eine Löschung bestehenden Überbestand
konstant halten würde, wurde die Grenze anschließend auf 2 korrigiert:
normale Rotation plus höchstens ein zusätzlicher Altstand pro erfolgreichem
Lauf. Damit sinkt Weekly regulär von zwölf auf acht. Nach dieser Korrektur nur
Dry-Run, keine zusätzliche Löschung. Der neue Regressionstest simuliert neue
Wochenstände und bestätigt den schrittweisen Abbau. Insgesamt 28 Tests und
Bash-Syntaxprüfung erfolgreich. Rechte des Metrics-Elternverzeichnisses auf
0755 korrigiert, sodass der unprivilegierte Node Exporter lesen kann.

## Originale / Rollback auf den Servern

| System | Sicherung |
|---|---|
| kcserver-prod, ursprüngliche Skripte/Cron | /var/backups/kc-retention-20261201-174351.9p38Af |
| kcserver-prod, Monitoring-Konfiguration | /var/backups/kc-backup-monitoring-20261201-174511.* |
| kcserver-prod, SMTP | /var/backups/kc-smtp-20261201-174127.7Rqj8q |
| proxmox, Storage/Export/Jobs/Systemd | /var/backups/kc-mybook8tb-20261201-174341.zhG3pt |

Exakter Monitoring-Pfad steht in
/var/backups/kc-backup-monitoring-last-snapshot, Proxmox-Pfad in
/var/backups/kc-mybook8tb-last-snapshot. Installationspakete liegen auf beiden
Servern root-exklusiv in /root/kc-retention-activation-20261201.
Diese Server-Snapshots enthalten ggf. Zugangsdaten und wurden nicht lokal
heruntergeladen. Rollback gezielt nach INSTALLATION.md, MAIL.md und PROXMOX.md.

## Noch offen

Die fünf zentralen Prometheus-Alarmregeln wurden am 01.12.2026 gegen 18:20
vom Benutzer im Root-Terminal aktiviert und anschließend per API geprüft:
alle health=ok, state=inactive, keine Auswertungsfehler. Daily/Weekly/Monthly
liefern Exitcode 0. Rollback-Snapshot auf monitoring-prod:
/var/backups/kc-prometheus-20261201-182004.nZqUvk.
Scraping und Loki-Aufnahme funktionieren, lokaler Watchdog ist aktiv.
Prometheus meldet null aktive Alertmanager. Die zentrale externe Zustellung
ist daher weiterhin offen; lokale Backup-/Watchdog-Mails bleiben wirksam.
Kein produktiver Disk-/NFS-Ausfalltest; vollständigen Anwendungsrestore auf
isolierter VM mit PostgreSQL/Keycloak separat durchführen.
