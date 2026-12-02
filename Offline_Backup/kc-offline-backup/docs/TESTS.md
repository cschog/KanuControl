# Prüfungen und Abnahmegrenzen

## Ausgeführt während Implementierung

- 34 isolierte Linux-Funktionstests in neu erzeugten /tmp-Verzeichnissen auf
  Proxmox, ausschließlich mit künstlichen Archiven und Dateien. Ergebnisse
  werden in test-run.txt festgehalten. Testverzeichnisse anschließend entfernt.
- Tatsächliches GNU-rsync mit -aHAX/--link-dest: erhaltene Hardlink-Gruppen,
  Unlink eines Namens ohne Datenverlust, neue Inodes für Änderungen, unveränderte
  alte Stände, Schreibziel über gepinnten Verzeichnis-FD.
- SHA-/Archivfehler, geänderte Quelle, Metadaten-/Hardlink-Abweichungen,
  FIFO-/Symlink-Sicherheit, sichere atomare Veröffentlichung ohne Überschreiben.
- Verwaltete Retention, Schutzmarker, aktuelle Stände, Legacy-/Incomplete-
  Verzeichnisse, abweichende UUID und manipuliertes Manifest.
- Erfolgreiches Aushängen vor Ticket sowie keine HA-Aufrufe bei umount-Fehler
  oder noch aktiver I/O. Offline-Erfolg benötigt off plus aktuelle Helper-Quittung.
- Berliner Monatsfälligkeit einschließlich Jahreswechsel und Grenze Dritter 12:00.
- Die tatsächliche in Guest-Adapterinstallationen verwendete Cron-Umschreibung:
  Bash-Präfix entfernen, Redirects erhalten, doppelte/unbekannte Zuordnung ablehnen.
- Hostübergreifender POSIX-Lock: EX auf Proxmox verhindert SH auf dem echten
  KC-NFS-Client. Nur temporäres .kc-offline-lock-test-20261201 verwendet und entfernt.
- MyBook6TB nach Freigabe kurz an, ro,noload geprüft, sauber aus und Steckdose off.
  Keine Testdateien auf dem Ziel, keine alten Daten oder Snapshots geändert.
- Reine HA-Template-Auswertung: frisches Ticket akzeptiert; abgelaufen,
  falsche UUID, gemountet, Replay, falscher Lauf und ungültige Run-ID abgelehnt.
  Helper und Steckdose vor/nach unverändert; keine Automation gespeichert.
- Offizielle Debian-Clientpakete nur temporär entpackt: pg_restore 17.12 liest
  aktuelle Produktions-/Test-Dumps von PostgreSQL 18.7 vollständig nach /dev/null.
  Keine Paketinstallation oder DB-Verbindung in diesem Test.
- Lesender Installationscheck: ursprüngliche HA-Automation passt, Ziel off,
  sechs VMs mit allen 18 Cronzuordnungen vorhanden. Keine Produktivinstallation.

Zusätzlich geprüft: latest-Auswahl mit vollständigen DB-/Konfigurationsbereichen,
Behalten der ursprünglichen Online-Dateien und Abweisen unbekannter VM-Formate.
Sieben neue PromQL-Ausdrücke wurden vom echten Prometheus rein lesend geparst.

Zusätzlich wurde die tatsächliche neue Archivfunktion rein lesend am geschützten
VM-104-Archiv vom 01.12.2026 um 18:55 geprüft: zstd-Stream und vollständige
VMA-Integrität erfolgreich, keine aktiven Prüfkinder übrig, Archiv unverändert.

## Reproduzieren

```bash
python3 tests/test_offline.py
bash -n scripts/mybook6tb-backup.sh
# Nur auf Proxmox, ausdrücklich reine Live-Template-Auswertung:
python3 tests/check_ha_templates.py --live-ha
# Nur lesende Systemprüfung vor Installation:
python3 install-proxmox.py --check
```

Die positiven Mount-/HA-Fehlerfalltests verwenden Testdoubles. Sie ersetzen
keinen produktiven Strom-/Datenträger-Ausfalltest. Kein echter Backend- oder
VM-Neustart war für die Implementierung von Spec B nötig.

## Noch bei Aktivierung zu prüfen

- Debian-Clientinstallation und Bootstrap aller Quellenmarker in der echten Umgebung.
- Gespeicherte/reloadete HA-Automation; reale Abschaltquittung nach tatsächlichem umount.
- SMTP-Versand von Proxmox und zentraler Testalarm einschließlich Posteingang.
- Metrikzugriff von Monitoring erlaubt, von anderer LAN-IP abgewiesen; ggf.
  vorhandene PVE-Firewall gezielt ergänzen. Loki-Aufnahme realer Offline-Logs.
- promtool/amtool-Konfigurationsprüfung im vorhandenen Container und echte
  zentrale Regeln/Route; Parserprüfung per Query allein ist kein Regel-Reload.
- Erster voller Kopier-/Hash-/Archivlauf und gemessene Platz-/Zeitwerte.
- Restore echter Dateien und VM/Anwendung vom neuen Offline-Stand.
- Langfristige Kapazität für zwölf Monatsstände anhand der neu belegten
  Bytes je Monat. Nur die erste volle Auswahl ist aktuell grundsätzlich abgesichert.

Zusätzlich geprüft: vorgezogene Platzbereinigung löscht älteste Stände einzeln,
misst nach jeder Löschung neu und erhält neuesten, geschützte und unverwaltete Stände.
