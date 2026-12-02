# Installation und Rollback

## Stand und Freigabegrenze

**Produktiv aktiviert am 01.12.2026 nach Freigabe.**
Aktueller Nachweis: AKTIVIERUNG.md. Nachfolgend Installations-/Rollback-Referenz.
Spec A, Abschnitt 17 Phase 5 verlangt „Erst nach erfolgreicher Prüfung und
ausdrücklicher Freigabe“. Proxmox-/NFS-Änderungen werden separat freigegeben.
SMTP-Empfang am Ziel und zentrale Alarmierung sind noch nicht abgenommen.

## Voraussetzungen

Debian/Linux, Bash 4+, GNU tar/coreutils/findutils, util-linux (flock, findmnt),
gzip, curl, Java/Maven wie bisher. Python3 ist nur für Tests erforderlich.
Kein neues Laufzeit-Framework. Exim4 bereits vorhanden; Manitu-Mailversand
nach docs/MAIL.md einrichten und testen. Keine Passwörter in Paket/Git ablegen.

Original-KC-Deployment während Installation und Abnahme nicht verwenden.
Wartungsfenster ohne laufende Deployments oder alte Backup-Prozesse wählen.
Installer ist für Erstinstallation gedacht und bricht bei vorhandenen neuen
Konfigurationen ab; spätere Updates müssen bestehende Einstellungen erhalten.

## Reihenfolge nach ausdrücklicher Freigabe

1. Prüfsummen und Paket prüfen. Alle Änderungen am Repository vor Installation
   ansehen; kein Maven-Build oder Deploy während der Vorbereitung nötig.
2. Mailweg einrichten und echten Testeingang bestätigen (separat freigegebener
   Versand). Proxmox-/NFS-Absicherung separat nach docs/PROXMOX.md aktivieren.
3. Paket z.B. in ein root-exklusives `/root/kc-retention-review` übertragen.
   Nicht ungeschützt unter einem gemeinsam schreibbaren Pfad installieren.
4. Syntax und Tests erneut ausführen, sofern sich Dateien geändert haben:

   ```bash
   python3 tests/test_retention.py
   find backup deployment monitoring proxmox -name '*.sh' -exec bash -n {} \;
   ```

5. `bash install-kc.sh --apply` auf kcserver-prod. Installer startet keine
   Sicherung, führt keinen Dienstneustart und keine JAR-Bereinigung aus.
   Er sperrt neue Backups/Deployments, verweigert laufende Altprozesse,
   prüft echtes NFS und sichert originale Skripte und root-Crontab unter
   `/var/backups/kc-retention-<ZEITSTEMPEL>.<ZUFALL>/` (0700).
   Dann entfernt er nur die drei bisherigen KC-Backup-Zeilen aus root-Crontab,
   installiert Skripte/config/Logrotate, prüft read-only Check/Dry-Run und
   aktiviert `/etc/cron.d/kc-backup`. Zeiten bleiben 03:00, Sonntag 03:45,
   Monatserster 04:15; Watchdog kommt alle zehn Minuten hinzu.
   Kategorie-Verzeichnisse werden 0700; Archive selbst nicht umgeschrieben.
6. Check-/Dry-Run-Logs im Snapshot prüfen; kein unerwarteter Löschkandidat.
   In der Übergangsphase höchstens zwei geplante Löschungen je Kategorie/Lauf
   (normale Rotation plus höchstens ein zusätzlicher Altstand).
   ROOT-Crontab und /etc/cron.d prüfen: keine doppelten KC-Jobs.
7. Nach Freigabe einen Daily-Lauf bewusst starten, Status, Archiv, Exim-Mail,
   Größe, gzip/tar, erforderliche Mitglieder und Ausschlüsse prüfen.
   Ein echter Lauf kann reguläre Retention ausführen; dafür ist die
   Aktivierungsfreigabe erforderlich. Kein funktionaler Produktionsrestore.
8. Node-Exporter-Override aus monitoring/node_exporter-override.conf nach
   `/etc/systemd/system/node_exporter.service.d/kc-backup.conf` installieren.
   Bestehende ExecStart-Flags erneut prüfen und ggf. erhalten. Eigentümer/
   Modus des Metrics-Verzeichnisses root:root 0755, Dateien 0644.
   daemon-reload und **nur nach Freigabe** Node Exporter neu starten;
   http://127.0.0.1:9100/metrics auf `kc_backup_` prüfen.
9. monitoring/promtail-scrape.yml als zusätzlichen Job in bestehendes
   scrape_configs integrieren; keine bestehenden Jobs ersetzen. Konfiguration
   mit installiertem Promtail prüfen, dann freigegebenen Reload/Restart
   ausführen. Logeintrag in Loki nachweisen.
10. monitoring/prometheus-rules.yml zentral aufnehmen, mit promtool prüfen,
    Prometheus kontrolliert reloaden. Scrape-Target/Labels und Alertmanager
    prüfen. Missing-Metrics-Regeln ggf. mit vorhandenen Target-Labels auf
    kcserver-prod eingrenzen; Paket geht von genau einem KC-Backup-Host aus.
    Tagesalarm nach 26h, Wochenalarm nach 8 Tagen, Monatsalarm nach 33 Tagen;
    laufender Worker nach 2h. Erste Weekly-/Monthly-Stände regulär oder als
    bewusst freigegebene Initialisierung anlegen. Fehlende Anfangsmetriken
    nicht als erfolgreiche Backups initialisieren.
11. Repository-Einstieg erst nach installierten Remote-Helfern produktiv
    verwenden. Beim nächsten ohnehin geplanten Deployment JAR-Retention
    beobachten; kein unnötiges Deployment nur für einen Test auslösen.

## Installationsfehler

Installer stoppt mit Fehlercode und nennt den Snapshot. Nicht blind erneut
ausführen. Da Alt-Cron bereits deaktiviert sein kann, sofort Zustand prüfen
und anhand des Snapshots entweder Installation abschließen oder zurückrollen.
Cron und externe Deployment-Aufrufe währenddessen gesperrt halten. Keine
automatische Wiederaufnahme alter unsicherer Backups bei halber Installation.

## Skript-Rollback nach Freigabe

1. Aktuellen Stand ebenfalls root-exklusiv sichern. KC-Cron-Datei deaktivieren,
   keine laufenden Backups/Deployments; Locks verwenden. Bei hängendem NFS keine
   Prozesse/Locks gewaltsam übergehen.
2. Snapshot-Pfad wählen und originals.tar.gz prüfen. Nur gesicherte
   Skripte/Konfigurationen aus diesem Snapshot gezielt nach / zurückspielen.
   Dateien, die laut existed.list vor Installation fehlten, gezielt entfernen:
   neue kc-backup.conf, kc-deployment.conf, KC-Cron/Logrotate sowie neu
   hinzugekommene Helfer; keine fremden Dateien in /opt/kc-backup löschen.
3. Die drei ursprünglichen Backup-Skripte und README aus dem Archiv müssen
   vor Wiederherstellung der alten Cronjobs vorhanden sein.
   Gesicherte root.crontab mit aktuellem Stand vergleichen und nur eigene
   Änderungen rückgängig machen; neue fremde Cronjobs erhalten.
4. Ursprüngliche Kategorie-Modi bei Bedarf anhand category-modes.txt gezielt
   wiederherstellen. Restriktivere Rechte dürfen bewusst bestehen bleiben.
5. Lokalen Deployment-Einstieg auf vorherigen Stand zurücksetzen bzw. den
   bereitgestellten Repository-Diff rückwärts anwenden, sofern keine späteren
   Benutzeränderungen kollidieren. Alten Deployment-Aufruf erst dann verwenden.
6. Eigene Node-Exporter-/Promtail-/Prometheus-Ergänzungen anhand separater
   Konfigurationssicherungen entfernen und freigegeben reloaden. Exim-Rollback
   siehe MAIL.md, Proxmox/NFS-Rollback siehe PROXMOX.md.
7. Erstellte Archive und Hardlinks **nicht löschen**. Gültige neue Backups
   bleiben nutzbar. Neue lokale Status-/Logdateien zur Diagnose aufbewahren.

Die alten Backup-Skripte besitzen die in der Spec beschriebenen Schwächen.
Ein Rollback stellt deren Verhalten wieder her und sollte zeitlich begrenzt
sein. Ein Script-Rollback ist kein JAR-/Datenbank-Rollback.
