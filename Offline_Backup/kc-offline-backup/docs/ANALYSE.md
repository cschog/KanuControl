# Bestandsaufnahme für Spec B am 01.12.2026

## Datenträger und bestehende Snapshots

Quelle /mnt/mybook8tb/KC_Backup auf Proxmox, ext4-UUID
69192cd5-c95e-4709-a5b3-7ae117eed764. Nach der separat freigegebenen VM-104-
Bereinigung rund 1,03 TiB belegt. Alte KC-Konfigurationsarchive unverändert.

Ziel /mnt/mybook6tb, ext4-UUID 08932c71-9e6d-4e55-9780-0c8670ab7341.
Schreibgeschützter Vorabcheck mit ro,noload nach ausdrücklicher Freigabe:

| Messung | Bytes |
|---|---:|
| Dateisystemkapazität | 5.952.692.051.968 |
| Für normale Nutzung verfügbare Bytes | 4.574.775.549.952 |
| Freie Inodes | 183.143.342 |
| Verzeichnis 2026-10-01_16-48-49, belegte Blöcke | 535.454.494.720 |
| Verzeichnis 2026-10-02_20-10-03, belegte Blöcke | 542.384.480.256 |

Reserveblöcke/Metadaten erklären, weshalb Kapazität minus verfügbare Bytes
nicht einfach der Summe der beiden Verzeichnisse entspricht. Nach Prüfung
regulär ausgehängt und switch.plug_kcbackup wieder off. Keine Daten verändert.

## Home Assistant und November Fehler

API http://192.168.100.10:8123, Automation 1785260492736,
automation.kc_backup_steckdose, Steckdose switch.plug_kcbackup.
Der Benutzer bestätigte die ausschließliche Versorgung der MyBook6TB.
Helper input_text.backup_status steht auf ERROR.

Bestehende Automation: täglich 20:00/00:00 triggern, Einschalten nur am Zweiten,
Ausschalten nur am Dritten. Keine Prüfung von Backupabschluss oder umount.
Die neue Automation ersetzt ausschließlich diese feste Abschaltung durch ein
frisches, an Run-ID/UUID gebundenes Ereignis nach nachgewiesenem umount.

Letzter Fehler: Am 02.11.2026 um 20:10 begann das Warten auf die erwartete UUID;
um 20:11:02 meldete der Job, dass die MyBook6TB nicht gefunden wurde. Kein
belegter Platz- oder rsync-Fehler dieses Laufs. Eine rückwirkend eindeutige
Unterscheidung zwischen ausgebliebener Einschaltung, USB-Erkennung und Hardware-
Wakeup ist aus den vorhandenen Meldungen nicht möglich. Der freigegebene
Vorabcheck erkannte dieselbe Platte erfolgreich. Neue Statusfelder und längeres
Geräte-Wartefenster machen einen erneuten Ausfall konkret sichtbar.

## Quellen und Koordination

Alle erforderlichen aktuellen VM-/DB-/Konfigurationsgruppen sind vorhanden.
Ihre Zeitstempel im Namen werden zusätzlich zur mtime geprüft. PostgreSQL-
Dumps, tar/gzip und zstd werden nicht lediglich anhand einer Endung akzeptiert.
Für VMA-Dateien ist ein passender erfolgreicher Abschluss im Proxmox-Log nötig.

| VM | Zweck | Vorgeschlagene Eingriffe |
|---|---|---|
| 100 | postgres-prod | Drei Root-Cron-Aufrufe mit Quellenadapter umgeben |
| 103 | keycloak-prod | Drei Root-Cron-Aufrufe mit Quellenadapter umgeben |
| 104 | kcserver-prod | Drei Aufrufe in /etc/cron.d/kc-backup umgeben; Watchdog unverändert |
| 105 | edge-prod | Drei Root-Cron-Aufrufe umgeben; DDNS-Zeile unverändert |
| 106 | monitoring-prod | Drei Aufrufe umgeben; Weekly/Monthly auf tatsächlich vorhandene Skripte richten |
| 107 | kc-test | Drei PostgreSQL-Testbackup-Aufrufe umgeben |

Auf monitoring-prod verweisen die alten Weekly-/Monthly-Cronzeilen auf
monitoring-weekly-backup.sh bzw. monitoring-monthly-backup.sh. Vorhanden sind
monitoring-weekly.sh bzw. monitoring-monthly.sh. Der Adapter verwendet die
tatsächlich vorhandenen Implementierungen; diese Korrektur ist Teil des
gesondert freizugebenden Cron-Diffs.

Die eigentlichen Backup-Skripte, Zeitpunkte und Retention bleiben erhalten.
Ein Adapter setzt umask 077, hält ein POSIX-SH-Lock auf dem gemeinsamen NFS-
Koordinationsfile und serialisiert Aufrufe derselben VM. Nach erfolgreichem
Skriptlauf prüft er neue/geänderte Archive und schreibt einen Abschlussmarker.
Der Offline-Controller nimmt nur kurz EX während Auswahl/Pinning sowie der
letzten Stabilitätsprüfung. Datenkopie und lange Hash-/Archivprüfung laufen
ohne diesen EX-Lock. Feste Archivbytes werden über Hardlinks festgehalten;
kleine mutable Metadaten werden privat kopiert. Änderungen während der
Übertragung führen vor Veröffentlichung zum Abbruch, nicht zu einem Mischstand.

Bestehende Proxmox-Backup-/UUID-Guards bleiben unverändert. Ein aktiver vzdump,
Restore oder Löschjob verhindert die Auswahl; jeder VMA-Eintrag benötigt
zusätzlich seinen Abschlussnachweis. Ein gerade neu erscheinender unvollständiger
VMA-Stand lässt die Auswahl kontrolliert scheitern. Manuelle unkoordinierte
Aufrufe sollen künftig den Adapter verwenden; Dateistabilitätsprüfungen bleiben
auch für solche Ausnahmefälle aktiv.

Das separate Proxmox-Konfigurationsbackup ist seit 26.07.2026 nicht aktualisiert.
Die neue Offline-Lösung erfasst deshalb zusätzlich aktuelle Hostkonfiguration,
Skripte, Secrets, Root-Cron, Paketstände und aktivierte Dienste direkt im neuen
Monatsstand. Alte Hostarchive und ihr vorhandenes Skript werden nicht verändert.

## Werkzeuge und Benachrichtigung

Proxmox hat Python 3.13, rsync 3.5 und die nötigen Linux-Werkzeuge, jedoch kein
pg_restore und keinen bestehenden Host-Exporter/Promtail-Agenten. Der offizielle
Debian-Client 17.12 wurde nur in /tmp entpackt: Er konnte die aktuellen mit
PostgreSQL 18.7 erzeugten Produktions- und Test-Dumps vollständig nach /dev/null
dekodieren. Für die spätere Installation genügt postgresql-client-17 aus den
bereits konfigurierten Debian-Quellen; kein neuer Paketserver und kein DB-Server.
Der eigentliche Datenbank-Restore erfolgt weiterhin mit der passenden Zielversion.

Mail direkt über authentifiziertes STARTTLS mail.manitu.de:587, Absender
info@kanucontrol.de, Empfänger c.schog@icloud.com. Bestehende Postfix-/PVE-
Benachrichtigungskonfiguration wird nicht umgebaut. Der Client übernimmt das
bereits bestätigte SMTP-Passwort erst bei Aktivierungsfreigabe über SSH direkt
von kcserver-prod nach Proxmox, ohne lokale Passwortdatei oder Chat-Ausgabe.

Ein kleiner schreibgeschützter Statusdienst auf 192.168.100.2:9101 liefert
ausschließlich bereits lokal erzeugte Backup-Metriken. Zugelassen sind nur
192.168.100.35 und Proxmox selbst. Er liest keine Archive oder Secrets und
besitzt keine Schalt-/Mount-Schnittstelle. Sieben zentrale Alarmregeln und die
Erweiterung der bestehenden Alertmanager-Route sind vorbereitet. Lokaler
Watchdog aktualisiert Kalenderfälligkeit, meldet Hänger unabhängig von NFS
und überträgt neue lokale Logzeilen an den vorhandenen Loki-Endpunkt.
