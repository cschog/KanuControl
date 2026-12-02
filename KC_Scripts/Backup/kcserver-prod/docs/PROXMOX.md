# Separater Änderungsvorschlag: Proxmox / MyBook8TB / NFS

**Aktiviert am 01.12.2026 nach ausdrücklicher Freigabe; siehe AKTIVIERUNG.md.**
Nachfolgend Änderungsvorschlag und Rollback als Referenz.
Der Export wird auch für PostgreSQL und andere VM-Konfigurationen verwendet.
Kein NFS-Neustart, Unmount oder Export-Reload während laufender Sicherungen.

## Verifizierte Grundlagen

Installiert: Proxmox 9.3.1; `/usr/share/perl5/PVE/Storage/DirPlugin.pm`
unterstützt is_mountpoint als Pfad. Insbesondere vor activate_storage werden
Mounts geprüft; für den verschachtelten Storage-Pfad ist der explizite
Eltern-Mount erforderlich. `is_mountpoint yes` wäre hier falsch, weil der
Storage-Unterordner selbst kein Mountpunkt ist.

Lokal installierte exports(5) dokumentiert `mountpoint=/pfad`. NFS hat bereits
eine automatisch generierte RequiresMountsFor-Abhängigkeit, bisher aber keine
explizite UUID-Prüfung. Das installierte vzdump-Hook-Beispiel dokumentiert
job-init/job-start/backup-start sowie STOREID/DUMPDIR.

## Vorschlag, einzeln prüfbar

1. `/etc/pve/storage.cfg`, `/etc/exports`, `/etc/fstab`, `/etc/vzdump.conf`,
   `/etc/pve/jobs.cfg` und eigene NFS-Drop-ins root-exklusiv sichern.
2. `proxmox/mybook8tb-guard.sh` root:root 0700 nach
   `/usr/local/sbin/mybook8tb-guard.sh` installieren und lesend ausführen.
   Prüft echten ext4-Mount und UUID, nicht nur einen vorhandenen Ordner.
3. Nur Storage mybook8tb ändern:

   ```bash
   pvesm set mybook8tb --is_mountpoint /mnt/mybook8tb
   ```

   Bestehender Pfad/content und sämtliche Retention bleiben erhalten.
   `pvesm status --storage mybook8tb` prüfen. Mountpoint-Prüfung allein
   verifiziert nicht die Identität des Datenträgers.
4. Vorhandenen NFS-Export um `mountpoint=/mnt/mybook8tb` ergänzen, siehe
   `proxmox/exports.proposed`. Keine weiteren Exporte oder Berechtigungen ändern.
5. UUID-Guard und `proxmox/nfs-mybook8tb-override.conf` als
   `/etc/systemd/system/nfs-server.service.d/mybook8tb.conf` installieren.
   Start und Reload prüfen UUID vor exportfs. BindsTo stoppt den NFS-Dienst,
   wenn systemd den Mount als gestoppt erkennt. Ein physischer Diskfehler kann
   dagegen weiterhin zu blockierender I/O führen; kein garantierter Timeout.
6. `/usr/local/sbin/vzdump-mybook8tb-guard.sh` aus dem Paket installieren.
   In `/etc/vzdump.conf` ergänzen:

   ```text
   script: /usr/local/sbin/vzdump-mybook8tb-guard.sh
   ```

   Zum Analysezeitpunkt kein bestehender Hook konfiguriert. Vor Aktivierung
   erneut prüfen; bei inzwischen vorhandenem Hook integrieren, nicht ersetzen.
   Nur Jobphasen für Storage mybook8tb oder expliziten dumpdir unter MyBook
   bekommen die UUID-Prüfung. Keine Änderung der VM-Liste oder Aufbewahrung.
7. Mit korrektem Mount `systemctl daemon-reload`, Guard, `exportfs -v`,
   `systemctl show nfs-server -p BindsTo -p Requires -p After` prüfen.
   Während des freigegebenen Wartungsfensters Export-Reload und NFS-Reload
   ausführen; bestehende Abhängigkeiten prüfen. Kein pauschaler NFS-Restart.
   Ein laufender Dienst übernimmt neue ExecStartPre-Regeln erst beim nächsten
   Start. Der Reload-Guard wird beim Reload verwendet.

## Abnahme und verbleibende Grenzen

VM-Retention bleibt `keep-daily=7,keep-weekly=4,keep-monthly=12`.
Der bestehende tägliche Proxmox-Job um 01:00 bleibt unverändert. Kein Eingriff
in PostgreSQL-, Keycloak-, Edge-, Monitoring-Backup oder MyBook6TB-Abläufe.

UUID-Guard positiv auf bestehender Platte testen; negative Fälle zuerst mit
gemocktem findmnt, danach in isolierter Test-VM/NFS-Umgebung: fehlender Mount,
lokales Ersatzverzeichnis, falsche UUID. Proxmox-Backup muss vor Schreiben
abbrechen, exportfs darf lokalen Ordner nicht bereitstellen. Alle VMs müssen
bei korrektem Export weiterhin sichern können. Ein realer Ausfalltest am
gemeinsamen produktiven Export benötigt gesonderte Planung.

Die vorgeschlagenen Kontrollen schützen verwaltete Abläufe. Privilegierte
manuelle Direktaufrufe von exportfs oder vzdump mit anderem Hook können
Kontrollen umgehen. Eine Storage-UUID-Garantie allein aus is_mountpoint wäre
falsch. Laufendes NFS kann bei physischem Ausfall blockieren, fällt aber nicht
automatisch auf den lokalen darunterliegenden Ordner zurück.

## Rollback

Nur eigene Ergänzungen rückgängig machen: ursprünglichen is_mountpoint-Wert
wiederherstellen (war nicht gesetzt), neue Export-Option entfernen, neuen
NFS-Drop-in und hinzugefügten Hook-Verweis entfernen, ursprüngliche Dateien
aus dem gesicherten Stand vergleichen/wiederherstellen. Keine konkurrierenden
neuen Konfigurationen überschreiben. daemon-reload, UUID/Mount prüfen und
Export/NFS während eines abgestimmten Fensters reloaden. Bestehende UUID-fstab
und VM-Retention nicht verändern. Keine Datenträger unmounten und keine
Backup-Archive löschen.
