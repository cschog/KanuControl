# Testergebnisse – 01.12.2026

## Automatisierte Linux-Tests

28 Integrationstests erfolgreich; vollständige Ausgabe in `test-run.txt`.
Ausgeführt auf kcserver-prod ausschließlich in einem neu erzeugten,
root-exklusiven `/tmp/kc-retention-tests.*`-Verzeichnis. Das Verzeichnis und
Transportarchiv wurden anschließend entfernt. Testdaten werden jeweils mit
Python tempfile erstellt und entfernt; keine produktiven Archive verwendet.

Geprüft:

- Namenfilter, Daily/Weekly/Monthly-Grenzen, schrittweiser historischer Abbau.
- Dry-Run ohne Archiv-/Statusänderung, Symlink-Kategorien und fremde Dateien.
- Abbruch bei lokalem Dateisystem, autofs, falschem Export und Inventarfehlern.
- Pflichtdateien, ungültige Archive, gzip/TAR-Korruption, Rollback-JAR-Ausschluss.
- Echtes GNU-tar mit relativen Pfaden und aktuellem JAR bei Ausschluss alter JARs.
- Hardlink-Übernahme, gleiche Inode/Linkzahl, Erhalt nach Daily-Unlink.
- Sichere Kopie beim Hardlink-Fehler, Bytegleichheit, idempotente Wochen/Monate.
- Veraltete oder ungültige Daily-Quelle ohne Übernahme/Retention.
- Deployment-Retention mit Schutzliste, erhaltene aktuelle/fremde Dateien.
- Tatsächlicher Remote-Deployment-Code in isoliertem Pfad mit simuliertem
  systemctl/curl: fehlgeschlagener Healthcheck ohne Löschung; Erfolg mit fünf JARs.
- flock-Konkurrenz, tar-Fehler/Validierungsfehler ohne Veröffentlichung.
- Synthetischer Restore mit Byteprüfung von JAR und Konfiguration.
- Atomare lokale Status-/Metrikdateien und Mailfehler ohne Verlust des Backup-Erfolgs.
- Proxmox-UUID-Guard positiv und negativ (findmnt simuliert, keine realen Mountänderungen).

Alle Bash-Dateien mit dem auf Linux installierten `bash -n` geprüft.
ShellCheck ist weder lokal noch auf der Test-VM installiert und wurde nicht
nachinstalliert. promtool und die zentrale Prometheus-Konfiguration wurden
nicht verwendet; deren Abnahme ist Teil der Aktivierung.

## Echte NFS-Prüfung

Einmaliger, expliziter Capability-Test mit 28 Bytes außerhalb daily/weekly/monthly.
NFS4.2-Hardlink erfolgreich, beide Inode 26870313, Linkzahl zwei. Nach Entfernung
des ersten Namens Linkzahl eins, verbliebene Datei korrekt lesbar. Testverzeichnis
und beide Dateinamen anschließend entfernt. Keine bestehenden Archive geändert.

findmnt meldete autofs und nfs4 gleichzeitig; die Bibliothek filtert daher
ausdrücklich NFS-Typen und akzeptiert autofs allein nicht.

Zusätzlich wurde die tatsächliche neue Bibliotheksfunktion enter_backup samt
assert_mount und check_space rein lesend auf dem produktiven NFS-Mount
ausgeführt: NFS=OK, 4.674.390.016 KiB frei. Keine Statusdateien oder Archive
angelegt; kein produktiver Ausfall simuliert.

## Produktionsabnahme nach Aktivierung

Siehe AKTIVIERUNG.md: echte Daily-/Weekly-/Monthly-Läufe, Teil-Restore, SMTP,
Metrik-Scrape und Loki-Aufnahme inzwischen erfolgreich. Nachfolgend ursprüngliche
Abnahmeliste; verbleibend sind zentrale Alarmregeln, isolierter Ausfalltest und
vollständiger Anwendungsrestore.

## Ursprüngliche Abnahmeliste

- Erstes echtes verkleinertes Daily-Archiv, gemessene Größe und Laufzeit.
- Tatsächlicher Manitu-Mailversand einschließlich Empfang bei iCloud.
- Zentraler Prometheus-Scrape, Regelvalidierung mit promtool, Alertmanager-Zustellung,
  Loki-Aufnahme, initiale Weekly-/Monthly-Stände.
- Installations-/Rollback-Prozedur auf realem System nach Freigabe.
- Proxmox-/NFS-Aktivierung und kontrollierter Ausfalltest in isolierter Umgebung.
- Vollständiger Anwendungsrestore auf separater VM mit passender PostgreSQL-
  Sicherung, Keycloak und fachlichem Funktionstest.

Die positiven Mounttests des automatisierten Backuplaufs sind isolierte
Funktionsprüfungen mit ersetzter assert_mount-Funktion. Sie ersetzen keinen
realen NFS-Ausfalltest. Kein Produktionsdienst wurde für Tests neugestartet.
