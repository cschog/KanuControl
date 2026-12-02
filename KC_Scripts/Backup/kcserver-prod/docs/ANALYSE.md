# Bestandsaufnahme und Umsetzungsstand – 01.12.2026

## Quellen und Grenzen

Die bereitgestellte Spec A ist die fachliche Anforderungsgrundlage. Produktive
Aktivierung und Änderungen an Proxmox/NFS sind ausdrücklich separat freizugeben.
Server wurden lesend untersucht. Ein NFS-Funktionstest legte ausschließlich eine
28-Byte-Datei mit Hardlink in einem temporären, anschließend entfernten
Testverzeichnis außerhalb der Backup-Kategorien an. Integrationstests liefen
isoliert unter `/tmp`; keine produktiven Archive dienten als Testdaten.

## Deployment

Repository: `/Volumes/Merlin_Daten/Chris_Daten/Projects/Kanu/KanuControl`.
Es gibt bereits zahlreiche fachfremde, nicht eingecheckte Benutzeränderungen;
diese werden nicht verändert.

Aktueller Einstieg `kanucontrolServer/deploy-be.sh`: Maven `clean package
-DskipTests`, Auswahl einer `target/kcserver-*.jar`, SCP nach
`/opt/kcserver/kcserver.jar.new`, zeitgestempelte Kopie der vorherigen JAR,
atomarer Austausch, systemctl restart. HTTP-Prüfung `/v3/api-docs` auf Port 8090,
bis zu 60 Versuche, anschließend zehn Sekunden Stabilitätsprüfung mit gleichem
MainPID und weiterem HTTP-Aufruf. Kein automatischer JAR-Rollback, kein
integriertes DB-Backup und keine automatische Datenbank-Rückmigration gefunden.
Das ältere `KC_Scripts/Deployment/deploy-be.sh` überschrieb die JAR direkt und
wird durch einen Verweis auf den aktuellen Einstieg ersetzt.

Neue Fassung: eindeutige root-exklusive Upload-Verzeichnisse unter `/var/tmp`,
SHA-256-Prüfung vor und nach Kopie, exklusiver Deployment-Lock, unveränderte
Bereitschaftsprüfungen, Bereinigung ausschließlich danach. Schutzliste für
zusätzlich benötigte JARs. Keine Änderungen an `patchdeploy-*`.

Liquibase ist in den untersuchten application-prod/test/dev.properties
deaktiviert. Das beweist nicht, dass zur Laufzeit oder separat keine Migration
erfolgt. Vor einem Rollback müssen tatsächlich ausgeführte Migrationen und die
dazugehörigen PostgreSQL-Sicherungen geprüft werden. Keine automatische
Rückmigration und keine neuen DB-Backup-Abläufe eingeführt.

## kcserver-prod

SSH `root@192.168.100.32`, VM 104. `kcserver` ist lokal kein funktionierender
SSH-Alias. Dienstbenutzer chris, Java-JAR in `/opt/kcserver`, prod-Profil,
EnvironmentFile `/etc/kcserver/kcserver.env`. Keine Drop-ins gefunden.
Das EnvironmentFile wird bisher nicht gesichert; die neue Auswahl erfasst
`/etc/kcserver` samt Wiederherstellungskopien, ohne Inhalte zu protokollieren.
Keine separaten Git-Verzeichnisse unter /opt, /root oder /home gefunden.

Es liegen bereits genau die fünf in der Spec genannten Rollback-JARs vor.
Systemplatte: 38 GiB nutzbar, rund 4 GiB belegt, 32 GiB frei. Keine weitere
einmalige Bereinigung notwendig. Aktuelle JAR: 104.839.188 Bytes.

Vorhandene Backup-Skripte und Cronzeiten entsprechen der Spec. README nennt
noch Legolas. Neue Sicherung enthält zusätzlich Backup-/Deployment-Konfiguration,
Skripte, Mailkonfiguration, fstab, den neuen Cron-Eintrag, Logrotate und Promtail.
Secrets bleiben ausschließlich in restriktiv geschützten Archiven, nicht in Logs.

NFS 4.2, erwarteter Export, hard-Mount. findmnt meldet für denselben Pfad sowohl
autofs als auch nfs4. Der neue Checker filtert ausdrücklich nach nfs/nfs4,
prüft Quelle, Ziel und tatsächlichen Dateisystemtyp. Lokales Schreiben unter
einem fehlenden Mount wird nicht als Ausweichlösung verwendet.

MyBook: rund 4,4 TiB frei, rund 243 Millionen freie Inodes. Hardlinks über den
echten NFS-Export funktionieren: gleiche Inode, Linkzahl zwei, verbleibender
Link nach Entfernen des ersten lesbar. Keine vorhandenen Archive dedupliziert.

## Mail und Monitoring

Empfänger `c.schog@icloud.com`, Absender `info@kanucontrol.de` (Benutzervorgaben).
Exim4 aktiv, aber Konfigurationstyp `local`, kein Smarthost. Auch Proxmox hat
keinen SMTP-Relayhost. SMTP-Passwort noch nicht bereitgestellt. Kein Mailversand
ausgelöst. Die spätere Zustellung muss nach Relay-Konfiguration bis zum
Empfänger geprüft werden; sendmail-Erfolg allein bestätigt nur die Annahme.

Node Exporter läuft ohne Textfile-Verzeichnis. Promtail läuft als root und
liest bisher nur `/var/log/*.log`; Unterverzeichnis `/var/log/kc-backup` fehlt.
Loki-Endpunkt `http://192.168.100.35:3100/loki/api/v1/push`.
Textfile-Override, zusätzlicher Promtail-Job und Prometheus-Alarmregeln sind
vorbereitet, aber nicht aktiviert. Zentrale Prometheus-/Alertmanager-Konfiguration
und Zustellungswege wurden nicht verändert oder abschließend verifiziert.

## Proxmox und NFS

Proxmox VE 9.3.1. MyBook8TB liegt als ext4 auf `/dev/sdb1`, erwartete UUID
`69192cd5-c95e-4709-a5b3-7ae117eed764`. fstab verwendet UUID und `nofail`.
Storage `mybook8tb` zeigt nach `/mnt/mybook8tb/KC_Backup/proxmox`, bisher ohne
is_mountpoint. Installierter DirPlugin-Code unterstützt einen expliziten Pfad
als is_mountpoint und lehnt die Storage-Aktivierung bei fehlendem Mount ab.

NFS-Export unverändert `rw,sync,no_subtree_check,no_root_squash` für das LAN.
Bereits vom Generator eingerichtet: `RequiresMountsFor=/mnt/mybook8tb/KC_Backup`.
Zusätzlich vorbereitet: exportfs-mountpoint-Option laut lokal installierter
exports(5), UUID-Prüfung bei Start/Reload sowie BindsTo für den MyBook-Mount.
Diese Änderungen betreffen den gemeinsamen Export und benötigen eine eigene
Freigabe einschließlich abgestimmten Wartungsfensters. Kein produktiver
Unmount-, Ausfall- oder falscher-Datenträger-Test vorgenommen.
