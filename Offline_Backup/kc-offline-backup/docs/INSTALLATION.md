# Installation und Rollback für Spec B

## Freigabe und Voraussetzungen

**Am 02.12.2026 freigegeben und aktiviert.** Historische Installationsanleitung;
Erstinstallation nicht erneut ausführen. Siehe AKTIVIERUNG-2026-12-02.md.

Vor der Aktivierung galt: Die nachfolgenden Eingriffe sind konkret vorbereitet
und benötigen gemeinsam die produktive Aktivierungsfreigabe. Der bisherige
Proxmox-Cron und die alte feste HA-Abschaltung bleiben bis dahin unverändert.
Der nächste alte Offline-Job ist für den 02.12.2026 um 20:10 geplant.

Benötigt: Root auf proxmox, bestehende QEMU-Guest-Agents der VMs 100, 103–107,
SSH-Zugang zu monitoring-prod und dessen Root-Terminal für die zentrale
Installation. Kein neuer SSH-Schlüssel und keine Passwortweitergabe im Chat.
MyBook6TB muss zum Installationsbeginn ausgehängt und ausgeschaltet sein.
Keine laufenden Backup-Produzenten oder konkurrierenden Installationen.

## Prüffähiger Umfang

1. Neues Steuerprogramm und Konfiguration auf Proxmox; alte Version mit Token
   bleibt ausschließlich in root-exklusivem Snapshot gesichert.
2. PostgreSQL-Client 17 aus den bestehenden offiziellen Debian-Paketquellen,
   ohne DB-Server. Aktuelle Produktions-/Test-Dumps wurden mit dieser Version
   bereits vollständig kompatibel dekodiert.
3. Koordinationsfile und Abschlussmarker auf dem verifizierten Quellen-Dateisystem.
4. Quellenadapter und 18 Cron-Aufrufe auf sechs VMs, einschließlich der
   Korrektur der beiden falschen Monitoring-Skriptnamen. Bestehende eigentliche
   Skripte und Retention bleiben erhalten; neue Dateien entstehen mit umask 077.
5. Eine HA-Automation ändern: Einschaltzeit bleibt, feste Mitternachtsabschaltung
   entfällt, sichere Abschaltung nur nach frischem passenden Ticket. Beim
   Speichern wird die HA-Automationskonfiguration neu geladen, nicht HA neu gestartet.
6. Lokales Logging, Logrotate, Watchdog-Cron und schreibgeschützter Metrikdienst.
   Netzwerk: 192.168.100.2:9101, nur Monitoring 192.168.100.35 und Proxmox selbst
   bekommen Metriken; alle anderen Quell-IPs erhalten 403. Keine Steuer- oder
   Secret-Schnittstelle. Bestehende PVE-Firewall nicht pauschal öffnen.
7. Zentral Prometheus-Target, sieben Regeln und Alertmanager-Route
   (KCBackup|OfflineBackup).*; HUP-Reload, kein Container-Neustart/Upgrade.
8. Ein gekennzeichneter SMTP-Test von Proxmox und ein zentraler Testalarm an
   c.schog@icloud.com. Kein erfundener erfolgreicher Daten-/Offline-Status.

Der Installer startet **keinen** Kopier-/Retentionslauf. Er schaltet die Zielplatte
nicht ein. Die zwei alten Oktober-Stände bleiben unangetastet.

## Reihenfolge nach Freigabe

### A Geheimnis geschützt bereitstellen

Vom Arbeitsplatz mit den bestehenden SSH-Zugängen:

```bash
python3 stage-smtp-password.py --apply
```

Dies liest nur den Mail-Account info@kanucontrol.de aus der vorhandenen
Exim-Credentialdatei auf kcserver-prod und überträgt das Passwort im SSH-Pipe
nach /root/manitu-smtp-password auf Proxmox (0600). Es wird weder im Terminal
ausgegeben noch lokal gespeichert. Ein abweichender vorhandener Zielwert wird
nicht überschrieben. Das HA-Token wird erst auf Proxmox direkt aus dem alten
Skript in /etc/kc-offline-backup/ha-token übernommen.

### B Paket prüfen und auf Proxmox installieren

Paket in root-exklusivem /root/kc-offline-review-20261201 bereitstellen. Vor
Ausführung Prüfsummen mit SHA256SUMS prüfen und aktuelle Quellenfreigaben lesen.

```bash
python3 /root/kc-offline-review-20261201/install-proxmox.py --check
python3 /root/kc-offline-review-20261201/install-proxmox.py --apply
```

--check liest nur: Original-HA-Hash/Objektvergleich, Steckdose off, Ziel nicht
gemountet, Quell-UUID, Europe/Berlin, alle 18 vorhandenen Cronzuordnungen und
Skripte, Pflichtquellen samt im Namen codierter Aufnahmezeit. Bei Abweichung
stoppen und zuerst den Diff prüfen.

--apply sichert Root-Cron, Altskript, HA-Original und Paketstände unter
/var/backups/kc-offline-install-<Zeitstempel> (0700). Danach wird nur die alte
monatliche Root-Cronzeile deaktiviert. Guest-Adapter werden über die bereits
vorhandene Proxmox-QGA-Verwaltung installiert; jeder Gast sichert seine konkrete
Cronablage in /var/backups/kc-offline-coordinator-<Zeitstempel>.

Die Quellenmarker werden zunächst unter globalem EX anhand der vorhandenen
frischen Dateien und vollständiger Archiv-/Dumpprüfung initialisiert. Ihr
Erfolgszeitpunkt bleibt der Zeitpunkt des tatsächlichen Quellstands und wird
nicht auf den Installationszeitpunkt vorgerückt. Erst danach HA speichern,
zurücklesen, SMTP testen und neuen monatlichen Cron aktivieren.

Überprüfen: keine Doppelplanung; KC-Watchdog und Edge-DDNS unverändert;
Adaptermarker OK; pg_restore vorhanden; HA weiterhin off; alte Mitternachts-
Abschaltung in genau dieser Automation entfernt. Metrikdienst funktioniert
lokal, Konfiguration/Secrets root-exklusiv, öffentliche Metrikordner 0755.

### C Zentralen Anschluss aktivieren

Paket im Benutzerverzeichnis von monitoring-prod bereitstellen; im dortigen
Root-Terminal nach Freigabe:

```bash
python3 /home/chris/kc-offline-review/install-monitoring.py --apply
```

Voraussetzung ist der erreichbare Proxmox-Metrikdienst. Falls eine vorhandene
PVE-Firewall die Verbindung verhindert, nur den benötigten TCP-Port 9101 von
192.168.100.35 zu Proxmox gezielt freigeben; vorher vorhandene Regeln prüfen
und Änderung separat protokollieren. Kein pauschales Firewall-Abschalten.

Das zentrale Skript sichert Konfigurationen, validiert mit vorhandenen
Container-Images netzlos, ändert nur Regel-/Scrape-/Routing-Konfiguration,
lädt beide Dienste per HUP und prüft sieben gesunde Regeln sowie die aktive
Route. Bei diesen Konfigurationsfehlern erfolgt automatische Rücknahme.
Der SMTP-Smoke-Test ist eine nachfolgende Abnahme; sein Fehler lässt die
geprüften Konfigurationen zur Diagnose bestehen. Eingang von
[KC BACKUP FIRING] OfflineBackupMailTest bestätigen; eine Entwarnung folgt ggf.
nach fünf Minuten. Der Betreff verwendet die vorhandene KC-Route/Formatvorlage.

### D Erster echter Lauf und Abnahme

Nach erfolgreichem Setup einen bewusst freigegebenen manuellen Pilotlauf
starten oder den ersten regulären Termin als beaufsichtigten Pilotlauf nutzen.
Die freie Kapazität reicht derzeit grundsätzlich für die erste neue Auswahl;
Engine prüft sie vor Kopie erneut. Kopie, Hashes und Archivprüfungen können
mehrere Stunden dauern; keine feste Strom-Abschaltfrist setzen.

Abnahme: Datei-/Archiv-Auswahl, SHA-256, Hardlinks, aktuelle Hostkonfiguration,
Platz/Laufzeit, kein unerwarteter Retentionskandidat, sauberes umount,
frisches HA-Ticket, bestätigtes off und passende Helper-Quittung. Danach
Datei-/VM-Restore vom tatsächlichen MyBook6TB-Stand, Quelle dabei entbehrlich.
Noch kein voller Pilotlauf im Rahmen der Implementierung erfolgt.

Bis zum ersten neuen nachgewiesenen Offline-Zyklus ist ein kalenderbezogener
Missing-Backup-Alarm aufgrund des fehlgeschlagenen November-Laufs sachlich
erwartbar. Er wird nicht durch künstliches Setzen eines Erfolgswerts unterdrückt.

## Fehler bei der Installation

Nicht blind erneut --apply starten: Erstinstallation verweigert vorhandene
neue Konfigurationen. Der alte monatliche Job kann bereits deaktiviert sein.
Keine halb installierte Kombination aus altem Skript und neuer/alter HA-
Abschaltregel laufen lassen. Ziel nicht manuell ausschalten, solange der
Mountzustand unklar ist. Snapshots und Gast-Rückmeldungen unter dem Host-
Snapshot zeigen, welche Schritte bereits angewendet wurden.

## Rollback

1. Neuen monatlichen Cron deaktivieren; kein aktiver Worker/Produzent. Lock
   nicht löschen oder übergehen. Ist I/O blockiert, erst deren Ursache beheben.
2. HA-Steckdose nicht hart abschalten. Vor jeder Rücknahme sicherstellen,
   dass das Ziel nicht gemountet ist; ggf. regulär aushängen.
3. Auf Gästen die in cron.path bezeichnete Ablage anhand cron.original
   vergleichen und ausschließlich eigene Wrapper-Ersetzungen rückgängig machen.
   Neue fremde Cronänderungen erhalten. Die ursprünglichen eigentlichen
   Backup-Skripte wurden nicht überschrieben.
4. Auf Proxmox die neue Cron-Datei und den Metrikdienst deaktivieren. Altskript
   aus dem Host-Snapshot wiederherstellen, Root-Cron nur nach Vergleich.
   Keine gültigen Snapshots oder nicht eindeutig eigenen Dateien löschen.
5. Alte HA-Automation **nicht automatisch** mit ihrer unsicheren festen
   Abschaltung wieder einschalten. Zusammenpassenden sicheren Übergang
   festlegen, beispielsweise vorläufig manuelle Steuerung bei deaktiviertem
   Monatsjob. Dann gezielt freigegebenen Original-/Übergangsstand zurückspielen.
6. Zentral nur eigene Regeldatei, Scrape-Eintrag und Route nach Konfigurations-
   vergleich zurücknehmen, mit promtool/amtool prüfen und per HUP laden.
   SMTP-Zugangsdaten und bestehende KC-Regeln nicht entfernen.
7. Neue lokale Status-/Logs und Server-Snapshots zur Diagnose behalten.
   Unvollständige Zielstände/Quellpins nur separat unter Lock mit eigener
   Run-ID-Prüfung bereinigen. Keine rekursiven pauschalen Cleanup-Kommandos.

Der zusätzliche Debian-Client kann bei Bedarf nach Vergleich der Paketliste
entfernt werden; keine gemeinsam benötigten Bibliotheken pauschal autoremove.
