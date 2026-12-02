# Bedienung Aufbewahrung und Restore

## Lauf und Prüfung

Nach freigegebener Installation bleibt der monatliche Start am Zweiten um
20:10 Uhr Europe/Berlin. HA schaltet wie bisher zehn Minuten vorher ein.
Ein bewusster manueller Lauf kann die bestätigte Steckdose ebenfalls anfordern.

```bash
/root/scripts/mybook6tb-backup.sh --help
/root/scripts/mybook6tb-backup.sh --check
/root/scripts/mybook6tb-backup.sh --dry-run
# Tatsächlicher Backup-Lauf, erst nach freigegebener Aktivierung:
/root/scripts/mybook6tb-backup.sh
```

Check/Dry-Run verändern keine Dateien oder HA-Zustände, mounten nicht und
schalten nicht ein. Dry-Run zeigt die Quellauswahl; ohne Ziel sind Referenz,
Kapazität und Retention ausdrücklich nicht verfügbar. Der Installationscheck
ist vor Installation mit install-proxmox.py --check möglich.

Ein realer Lauf hält denselben BSD-flock-Joblock wie das Alt-Skript. Die globale
Quellenkoordination verwendet dagegen POSIX-lockf, dessen Zusammenarbeit
zwischen lokalem Proxmox-ext4 und dem echten NFS-Client bereits getestet ist.
Kein zweiter Job oder Watchdog darf einen aktiven Worker übergehen.

Phasen: Quellenprüfung, Geräteerkennung, Mount, fixierte Auswahl, Kopieren,
vollständiges Verifizieren, atomare Veröffentlichung, begrenzte Retention,
Synchronisation, umount und bestätigte Abschaltung. Quelle und Ziel werden
an UUID, ext4, Mountpunkt und Dateisystemidentität geprüft. Keine Symlink-
Umleitungen, fremden Unter-Mounts oder automatischen Reparaturen. Das Ziel
wird nodev,nosuid,noexec gemountet. Ein bereits anderweitig gemountetes Gerät
gehört dem Operator und wird nicht automatisch übernommen.

## Sicherungsstände

Neue Stände liegen unter /mnt/mybook6tb/KC_Backup/YYYY-MM-DD_HH-MM-SS.
Vor Veröffentlichung endet der Name auf .incomplete. Eine vorhandene Struktur
wird niemals überschrieben, auch kein vorhandenes leeres Verzeichnis.

Jeder neue gültige Stand enthält .kc-offline-manifest.json und
.kc-offline-complete.json. Metadaten nennen Run-ID, Monatszuordnung, UUIDs,
Quellzeitpunkte, Auswahl/Ausschlüsse, Größen, Rechte, Xattr-/ACL-Prüfung,
Hardlink-Gruppen und SHA-256. Der Abschlussmarker bindet das Manifest über
eine weitere Prüfsumme. Eine passende Verzeichnisbezeichnung allein reicht nicht.

Aktive Offline-Logs, .nfs-Dateien, unvollständige Dateien und eigene
Koordinationsdaten werden ausgeschlossen. Die freigegebene VM-Politik latest ist in AUFBEWAHRUNG.md beschrieben.
Historische KC-Konfigurationsarchive
bleiben in der Quelle und werden unverändert mitgesichert; keine neue Sonderlöschung.
Frische Hostkonfiguration liegt zusätzlich unter configs/proxmox/offline-run.

rsync -aHAX erhält Eigentümer, Rechte, ACLs, Xattrs und Hardlink-Gruppen.
--link-dest verwendet nur einen bereits verwalteten gültigen neuen Stand als
Referenz. Danach wird jede Datei aus fixierter Quelle und Ziel gehasht, die
Quelle nochmals auf Änderungen geprüft und jedes unterstützte Archiv vollständig
gelesen. Alle Laufzeiten einschließlich zusätzlicher Lese-I/O sind im Pilotlauf
zu messen; eine feste Abschaltfrist ist nicht zulässig.

Nach einer gegebenenfalls nötigen vorgezogenen Platzbereinigung muss der neue Snapshot vollständig auf das Ziel passen.
Die Prognose zählt Hardlink-Gruppen einmal und rechnet vorhandene passende
Dateien nur bei vollständiger Übereinstimmung der rsync-erhaltenen Attribute
als wiederverwendbar. Sie ersetzt nicht die abschließende Inhaltsprüfung.
20 GiB Reserve und freie Inodes sind erforderlich. Bei Platzmangel älteste verwaltete, ungeschützte Stände einzeln löschen und neu messen; neuesten gültigen Stand erhalten. Keine Löschung unverwalteter Altstände.
Auch die Quelle muss Reserve für die nächste Online-VM-Backupserie behalten,
weil Quell-Hardlinks gelöschte Archivblöcke vorübergehend festhalten können.

Pro Kalendermonat ein regulärer Stand; Wiederholung bei vorhandener gültiger
Monatssicherung ist ein No-op ohne neue Retention oder aufgefrischten Daten-
Erfolgszeitstempel. Zwölf verwaltete Stände sind Obergrenze/Ziel, keine Zusage
über die mit 6 TB erreichbare Historie. Große neu datierte VM-Archive können
je Monat erheblichen zusätzlichen Platz benötigen. Geschützte Stände tragen
.kc-offline-protected. Automatische Retention entfernt nach neuem Erfolg
höchstens zwei alte ungeschützte verwaltete Stände pro Lauf.

Die beiden alten Oktober-Verzeichnisse haben keine neuen Verwaltungsnachweise.
Sie bleiben unverwaltet, unberührt und werden weder gelöscht noch ungeprüft
als Referenz benutzt. Eine spätere Adoption oder gesonderte Löschung benötigt
einen eigenen Inhalts-/Kapazitätsnachweis und Freigabe. Unvollständige Stände
werden ebenfalls nicht pauschal gelöscht. Ein fremder oder darin gemounteter
Pfad darf nie rekursiv entfernt werden.

## Fehler und Abschaltung

Ein gültiger Datenstand und ein abgeschlossener Offline-Zyklus sind getrennt.
Bei umount-Fehler bleibt die Platte eingeschaltet, selbst wenn die Datensicherung
bereits gültig veröffentlicht wurde. Kein umount -l/-f, keine erzwungene
Abschaltung, kein automatisches Löschen von Locks. Ein blockierter I/O-Prozess
lässt sich nicht zuverlässig durch einen Shell-Timeout beenden.

HA erhält erst nach erfolgreichem umount und Prüfung weiterer Mounts ein
authentifiziertes Ereignis kc_offline_backup_ready. Run-ID muss zum Helper
RUNNING:<Run-ID> passen, UUID stimmen, unmounted=true und Ticket höchstens fünf
Minuten alt sein. Nach Abschaltung muss die Steckdose off und der Helper mit
derselben Run-ID quittiert sein. Erst dann wird last_offline_success gesetzt.
Ein ERROR-Datenlauf darf nach sicherem Aushängen geordnet abschalten, bleibt
aber ERROR. Ein No-op erhält ebenfalls keinen neuen Daten-Erfolgszeitpunkt.

Logs: /var/log/kc-offline-backup, täglich rotiert, 60 Versionen.
Status: /var/lib/kc-offline-backup/offline.status.json, atomar und root-exklusiv.
Metriken: /var/lib/node_exporter/textfile_collector/kc_offline_backup.prom,
öffentlich lesbare Zahlen ohne Secrets. Der Statusdienst ist auf Proxmox
und Monitoring-IP begrenzt. Watchdog alle zehn Minuten, gemeinsame Mail-Drosselung von sechs
Stunden für Watchdog-Meldungen.
Kopier- und Prüfphasen haben getrennte Budgets von sechs bzw. zwölf Stunden;
die Überschreitung warnt und schaltet niemals hart ab.

Loki bekommt neue lokale unkomprimierte Logzeilen einschließlich der verzögert
komprimierten Rotationsdatei. Cursor wird erst nach Bestätigung fortgeschrieben.
Ältere bereits komprimierte Logs bleiben lokal erhalten und benötigen nach
längerer Loki-Störung gegebenenfalls eine separate Nachübertragung.

Exitcode 0: gültiger Abschluss bzw. bestätigter No-op; Warnungen im Status prüfen.
Exitcode 1: Lauf fehlgeschlagen oder sicherer Abschluss nicht bestätigt.
Exitcode 2: frühe Konfigurations-/Aufruf-/Lockfehler. Mailfehler entwertet den
gültigen Datenstand nicht, wird separat in Status und lokaler Logdatei erfasst.
Auch bei frühem Fehler sorgen Cron-Ausgabe, fehlende Metriken und kalenderbezogene
Fälligkeitsüberwachung für Sichtbarkeit.

## Restore

Die Quelle MyBook8TB darf für den Test ausgeschaltet bzw. nicht erreichbar sein.
MyBook6TB bewusst anhand UUID möglichst read-only auf einem isolierten System
einbinden. Gültigen Stand und Manifest wählen, SHA-256 und Archivtests prüfen.
Benötigte Archive auf separates Arbeitsmedium kopieren; niemals im hardverlinkten
Snapshotbestand arbeiten. Einen alten Hardlink-Namen zu löschen verändert
andere Links nicht; Schreibzugriffe auf denselben Inode dagegen schon.

VM aus dem ausgewählten VMA unter einer neuen VM-ID ohne Start zurücksichern,
onboot deaktivieren und Netzwerk vor einem Boot entfernen/isolieren. Datenbank-
Backup mit passender PostgreSQL-Zielversion wiederherstellen, Konfigurationen,
Keycloak und Anwendung passend zum Quellzeitpunkt zusammenführen. Erst dann
isoliert starten und fachliche Funktion prüfen. Produktive SMTP-/API-Zugänge
dürfen im Test keine echten Nachrichten oder Schreibzugriffe auslösen.

Ein Pilotlauf muss mindestens echte Dateien aus dem neuen Offline-Stand
zurücklesen und eine repräsentative VM-/Anwendungswiederherstellung nachweisen.
Die bereits erfolgreiche Restore-Prüfung des getrimmten VM-104-Online-Backups
ersetzt diesen Test des tatsächlichen MyBook6TB-Stands nicht.
