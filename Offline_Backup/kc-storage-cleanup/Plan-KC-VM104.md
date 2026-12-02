# KC VM 104 Discard TRIM und Bereinigungsplan

Stand: 01.12.2026 · Europe/Berlin

Aktualisierung um 19:03 Uhr: Die fünf freigegebenen VM-Archive wurden über
die Proxmox-API entfernt. Bestandsprüfung und KC-Healthcheck erfolgreich.

## 1 Ergebnis der freigegebenen Optimierung

Discard ist für scsi0 von VM 104 aktiviert. Alle bisherigen Diskparameter wurden
erhalten: local-lvm:vm-104-disk-1, iothread=1, size=40G; ergänzt wurde discard=on.
Die installierte Proxmox-Version kann diese Option nicht hotpluggen. Nach
gesonderter Freigabe wurde die VM sauber heruntergefahren und neu gestartet.
Die laufende QEMU-Instanz enthält für die Hauptplatte discard=unmap; die
unveränderte EFI-Disk kann weiterhin discard=ignore verwenden.

Nach stabilem KC-Start und HTTP-Bereitschaft auf /v3/api-docs wurde fstrim -v /
ausgeführt. Es meldete 36.119.613.440 Bytes bzw. rund 33,6 GiB als getrimmt.
Die Thin-LV-Belegung sank von 75,40 % auf 11,61 %, entsprechend rund 30,2 auf
4,6 GiB bei unveränderter virtueller Plattengröße von 40 GiB. Gemeldete
TRIM-Bytes und tatsächlich zusätzlich freigegebene Blöcke sind verschiedene Größen.
Der vorhandene fstrim.timer bleibt aktiviert. Keine Änderung der VM-Backup-Retention.

Originalkonfiguration und Prüfergebnisse liegen root-exklusiv auf Proxmox:
/var/backups/kc-discard-104-20261201-185154.U1ONaT.
Der Zeiger /var/backups/kc-discard-104-last-snapshot nennt diesen Pfad.
Ein Rücknehmen von discard=on benötigt erneut einen geordneten VM-Stop/Start;
bereits freigegebene unbenutzte Blöcke werden dabei nicht wiederhergestellt.

## 2 Neues Backup und echter Restore Test

Neues geschütztes Backup:

```text
mybook8tb:backup/vzdump-qemu-104-2026_12_01-18_55_17.vma.zst
```

| Merkmal | Ergebnis |
|---|---|
| Vorher, 01.12.2026 um 01:05 | 22.897.421.980 Bytes / 21,32 GiB |
| Nachher, 01.12.2026 um 18:55 | 2.182.187.459 Bytes / 2,03 GiB |
| Größenreduktion | 90,47 % |
| Dauer des neuen Backup-Jobs | 29 Sekunden |
| Backup-Verfahren | Snapshot mit Guest-Agent freeze/thaw und zstd |
| Automatische Löschung während dieses Jobs | deaktiviert, remove=0 und keep-all=1 |
| Schutz neuer Sicherung | protected=1 |
| zstd-Integrität | erfolgreich |
| Vollständige VMA-Streamprüfung | erfolgreich |

Das neue Archiv wurde mit qmrestore tatsächlich in die freie Test-VM 109 auf
local-lvm zurückgesichert. Die Test-VM blieb ausgeschaltet, onboot wurde auf 0
gesetzt und net0 entfernt. Ihre Rootpartition wurde schreibgeschützt mit noload
eingebunden. Die aktuelle JAR, /etc/kcserver/kcserver.env und der Systemd-Service
stimmen bytegenau mit der produktiven VM überein; fünf reguläre Rollback-JARs
sind vorhanden. Zugangsdaten wurden nicht ausgegeben.

Das Test-Dateisystem wurde ausgehängt und ausschließlich Test-VM 109 samt ihren
neu erzeugten Disks wieder entfernt. VM 104 läuft und ihr HTTP-Healthcheck ist
erfolgreich. Das prüft Restore und Dateiinhalte, aber keinen vollständigen
Anwendungsstart mit PostgreSQL/Keycloak in einer isolierten Umgebung.

Vor der separat freigegebenen Sonderbereinigung waren alle 16 ursprünglichen
VM-104-Archive erhalten. Nach dieser Bereinigung verbleiben einschließlich des
neuen Archivs zwölf VM-104-Sicherungen.
Das neue geschützte Archiv bleibt zusätzlich erhalten. Der Schutz sollte
nach weiteren bestätigten regulären Sicherungen bewusst wieder aufgehoben
werden, damit nicht dauerhaft ein zusätzlicher Sonderstand liegen bleibt.

## 3 Bereinigungsoption ohne Sonderlöschung

Die unveränderte Proxmox-Aufbewahrung lautet keep-daily=7, keep-weekly=4,
keep-monthly=12. Der nächste reguläre VM-Backup-Lauf ist am 02.12.2026 um 01:00.
Neue Sicherungen sollten aufgrund des wirksamen Discards wesentlich kleiner
ausfallen; dies beim nächsten Lauf nochmals überprüfen.

Ohne Sonderlöschung laufen die alten großen täglichen Archive regulär aus.
Einzelne Wochen-/Monatsstände bleiben entsprechend der bestehenden Politik
größer und länger erhalten. Diese Option erhält alle bisher geplanten
Wiederherstellungspunkte und braucht keine vorgezogene Datenlöschung.

## 4 Konkreter Vorschlag für eine beschleunigte Bereinigung

**Nach ausdrücklicher Freigabe ausgeführt.** Genau diese fünf historischen
VM-104-Archive wurden mit der Proxmox-Backup-Entfernen-Funktion einschließlich
ihrer zugehörigen Metadaten entfernt:

| Archiv im Storage mybook8tb:backup | Bytes | GiB |
|---|---:|---:|
| vzdump-qemu-104-2026_11_25-01_04_32.vma.zst | 23.739.320.215 | 22,11 |
| vzdump-qemu-104-2026_11_26-13_09_57.vma.zst | 23.872.257.818 | 22,23 |
| vzdump-qemu-104-2026_11_27-01_04_40.vma.zst | 23.012.598.369 | 21,43 |
| vzdump-qemu-104-2026_11_28-01_04_47.vma.zst | 22.972.929.484 | 21,40 |
| vzdump-qemu-104-2026_11_30-01_04_44.vma.zst | 22.935.372.193 | 21,36 |
| Summe | 116.532.478.079 | 108,53 |

Die vorgeschlagenen Dateien waren zum Inventarzeitpunkt nicht geschützt.
Sie sind nicht grundsätzlich wertlos: Die fünf individuellen täglichen
Wiederherstellungspunkte entfallen bei der Löschung unwiderruflich. Die
Aufbewahrung von sieben täglichen Punkten wäre dadurch vorübergehend
unterschritten, bis neue tägliche Sicherungen nachgewachsen sind. Deshalb
wurde die Sonderbereinigung ausdrücklich als Ausnahme freigegeben.

### Erhaltene Wiederherstellungspunkte

- Das neue geprüfte und geschützte VM-Backup vom 01.12.2026 um 18:55.
- Das letzte VM-Backup vor der Umstellung vom 01.12.2026 um 01:05.
- Bestehende Wochenstände vom 08., 15., 22. und 29.11.2026.
- Bestehende ältere Monatsstände vom 28.06., 26.07., 30.08., 27.09.,
  25.10. und 01.11.2026.

Dies sind die nach dem Vorschlag zunächst verbleibenden Stände. Die normale
Retention läuft anschließend weiter. Der Vorschlag ändert keine zentrale
Aufbewahrungsregel und betrifft keine andere VM.

### Prüfungen unmittelbar vor einer späteren Ausführung

1. Frisches Inventar lesen und bestätigen, dass alle Kandidaten noch existieren,
   Namen und Größen passen und keine zusätzlichen Schutz-/Migrationsgründe bekannt sind.
2. Korrekte MyBook8TB-UUID und Mount sicherstellen; keine konkurrierende
   VM-Sicherung, Restore-Prüfung oder Offline-Quellbereitstellung bearbeiten.
3. Neues Restore-geprüftes Archiv erneut bestätigen; letzten Vorher-Stand für
   die Dauer der Bereinigung gegen unbeabsichtigtes Pruning sichern.
4. Kandidaten einzeln mit Behalten-/Entfernen-Liste anzeigen. Linkzahlen prüfen:
   Ein zusätzlich bestehender Hardlink kann die tatsächlich freigegebenen Bytes reduzieren.
5. Erst nach Freigabe exakt diese Volume-IDs entfernen, jede Entfernung protokollieren.
6. Anschließend freie Bytes, Inventar, erhaltene Wochen-/Monatsstände und
   Schutzstatus prüfen; VM 104 und HTTP-Bereitschaft erneut bestätigen.

Keine Umwandlung oder nachträgliche Bearbeitung alter VMA-Archive. Ein unverändert
großes historisches Backup schrumpft durch heutiges TRIM nicht nachträglich.

## 5 Separater nächster Schritt für KC Konfigurationsarchive

Die rund 149 GiB alten KC-Konfigurationsarchive enthalten historische JAR-Kopien
und sind von der VM-Backup-Bereinigung unabhängig. Eine mögliche weitere
Sonderbereinigung betrifft die zwölf alten Daily-Konfigurationsarchive vom
19.–30.11.2026 mit zusammen rund 104 GiB; neue kleine Archive und der letzte Vorher-Stand vom 01.12. um
03:00 blieben erhalten. Weekly/Monthly würden dabei nicht verändert.

Auch diese Option reduziert vorübergehend die Zahl der Daily-Stände und
benötigt einen eigenen geprüften Löschplan samt Freigabe. Noch keine
Konfigurationsarchive im Rahmen dieses Auftrags entfernt. Es gelten weiterhin
die in Spec A aktivierten regulären Retention-Regeln.

## 6 Auswirkung auf Spec B

Der Discard-Fehler als Ursache unnötig großer neuer VM-104-Archive ist behoben.
Das zusätzliche Archiv beansprucht rund 2,03 GiB. Die freigegebene Löschung
hat anschließend 116.532.568.064 Bytes einschließlich kleiner Metadaten
freigegeben, rund 108,53 GiB. Die Offline-Quelle belegt danach
1.137.922.908.160 Bytes, rund 1,03 TiB. Auf MyBook8TB sind rund 4,5 TiB frei.
Neues Archiv und letzter Vorher-Stand sind protected=1. Alle nicht
freigegebenen VM-104-Archive sind erhalten, andere VMs unverändert.
Der Ziel-Kapazitätscheck für MyBook6TB bleibt erforderlich.

Andere große VM-Archive werden nicht allein wegen ihrer Größe als fehlerhaft
eingestuft. Änderungen an weiteren VMs benötigen eine eigene Prüfung von
Belegung, Discard, Konsistenz und Restore. Die MyBook6TB und ihre bestehende
Zeitplanung wurden durch diese Arbeit nicht verändert.

## 7 Nachweise

- inventory-20261201.json enthält ausschließlich Archivmetadaten, keine Credentials.
- Auf Proxmox im oben genannten root-exklusiven Verzeichnis: originale
  VM-Konfiguration, Backup-Inventare vorher/nachher, vzdump-Log, zstd-/VMA-Prüfung,
  qmrestore-Log, Test-VM-Konfiguration und restore-files.check.
- Abschließende Prüfung bestätigt laufende VM 104, scsi0 mit discard=on,
  Thin-LV-Belegung 11,61 %, aktiven KC-Dienst, HTTP-Erfolg und aktivierten fstrim.timer.

Löschprotokoll: cleanup-result-20261201.json. Server-Audit unter
/var/backups/kc-discard-104-20261201-185154.U1ONaT/cleanup-20261201-190300.
