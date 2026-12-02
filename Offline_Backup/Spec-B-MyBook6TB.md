# Spec B – Monatliches Offline Backup auf der MyBook6TB

Stand: 01.12.2026 · Zeitzone Europe/Berlin · Status: Am 02.12.2026 freigegeben und produktiv aktiviert; erster vollständiger Offline-Zyklus noch ausstehend

## 1 Ziel und Geltungsbereich

Das monatliche Offline-Backup überträgt die vorhandenen KanuControl-Sicherungen
von der MyBook8TB auf die MyBook6TB. Jeder erfolgreiche Monatsstand muss ohne
die MyBook8TB wiederherstellbar sein. Nach Abschluss wird die MyBook6TB sauber
ausgehängt und erst danach über die zugehörige Home-Assistant-Steckdose ausgeschaltet.

Ziele sind verlässliche Monatsstände, begrenzter Speicherverbrauch, Erhaltung
vorhandener Hardlinks, Schutz letzter gültiger Sicherungen, nachvollziehbare
Fehlerzustände und unabhängige Überwachung ausgebliebener Läufe. Der Auftrag
dieser Fassung ist die Spezifikation; Installation und Aktivierung erfolgen
erst nach eigener Freigabe der Umsetzung und der konkreten Änderungen.

Bestehende Online-Backups, deren Retention, NFS-Export und Anwendung bleiben
funktional unverändert. Die in Spec A aktivierten Schutzmaßnahmen werden wiederverwendet.

## 2 Infrastruktur und aktueller Ablauf

| Bestandteil | Festgestellter Stand |
|---|---|
| Ausführungsserver | proxmox, 192.168.100.2, SSH-Alias proxmox |
| Quelle | /mnt/mybook8tb/KC_Backup |
| Quellen-Dateisystem | ext4, UUID 69192cd5-c95e-4709-a5b3-7ae117eed764 |
| Ziel-Mountpunkt | /mnt/mybook6tb |
| Ziel-UUID laut fstab | 08932c71-9e6d-4e55-9780-0c8670ab7341 |
| Ziel-Dateisystem laut fstab | ext4, Optionen noauto,nofail |
| Bisheriges Snapshot-Verzeichnis | /mnt/mybook6tb/KC_Backup |
| Produktives Skript | /root/scripts/mybook6tb-backup.sh |
| Zeitplanung | Root-Cron: 10 20 2 * * |
| Geplanter nächster Lauf | 02.12.2026, 20:10 Uhr, bestehendes Skript |
| Home Assistant | http://192.168.100.10:8123 |
| Bestehender Status-Helper | input_text.backup_status |
| Bestehendes Lock | /var/lock/mybook6tb-backup.lock |
| Letzter vorhandener Status | ERROR 2026-11-02 20:11:02 |
| Ziel während Bestandsaufnahme | nicht eingebunden; Ziel-UUID nicht als angeschlossenes Gerät sichtbar |

Das Ziel wurde für diese Spezifikation nicht eingeschaltet oder gemountet.
Seine tatsächliche Kapazität, Belegung, Snapshot-Anzahl und Dateisystemidentität
müssen beim ersten ausdrücklich freigegebenen Vorabcheck geprüft werden.
Das Fehlen des ausgeschalteten Ziels ist außerhalb des Backup-Fensters normal.

Die älteren Repository-Dateien unter Offline_Backup beschreiben Touro 3.0/3.1.
Das auf Proxmox ausgeführte MyBook-Skript ist die maßgebliche Ausgangsversion;
eine Umsetzung darf die alten Dateien nicht ungeprüft produktiv installieren.

## 3 Festgestellte Probleme

Das aktuelle Skript verwendet rsync -a ohne -H und ohne --link-dest. Es erstellt
dadurch vollständige neue Kopien und erhält vorhandene Archiv-Hardlinks nicht.
Es veröffentlicht den Snapshot direkt nach rsync, ohne vollständigen Inhaltsvergleich.

Weitere zu behebende Punkte:

- Quelle wird nur als Verzeichnis geprüft; ein fehlender oder falscher Quellen-Mount
  wird nicht anhand von UUID und Dateisystem ausgeschlossen.
- Zielprüfung nach dem Mounten prüft keinen tatsächlichen UUID-/Dateisystemabgleich.
- Logs und Status liegen auf dem Quellen-Datenträger, nicht unabhängig davon lokal.
- Unvollständige Verzeichnisse werden am Anfang pauschal rekursiv entfernt.
- Zählung und Löschmuster unterscheiden nicht zuverlässig zwischen abgeschlossenen,
  unvollständigen und fremden Verzeichnissen.
- Der EXIT-Handler kann trotz fehlgeschlagenem umount den Status OK setzen.
  Fehlende Initialisierung von Statistikvariablen kann die Fehlerbehandlung zusätzlich stören.
- Laufender Quell-Log und wechselnde Online-Sicherungen können während der Kopie
  verändert werden. Ein rsync-Lauf ist kein atomarer Snapshot aller VMs und Datenbanken.
- HA-Zugriff benötigt explizite Verbindungs-/Antwortprüfung, Timeouts und geschützte Secrets.

Die Ursache des November-Fehlers ist damit noch nicht eindeutig bestimmt.
Sie ist vor dem ersten neuen Produktivlauf anhand geschützter Logs zu klären;
rohe Befehlszeilen oder Zugangsdaten dürfen dabei nicht veröffentlicht werden.

## 4 Sicherungsumfang und Aktualität

Die bisherige Struktur unter KC_Backup bleibt grundsätzlich erhalten. Dazu zählen
Proxmox-VM-Backups, PostgreSQL-Backups, Konfigurationsbackups von KC, Keycloak,
Edge, Monitoring und Proxmox sowie vorhandene gesonderte Sicherungsbereiche.
Der verschachtelte Bereich KC_Backup/KC_Backup mit älteren Upgrade-Sicherungen
wird inventarisiert und nicht automatisch als überflüssig entfernt.

Zulässige Ausnahmen sind aktive Log-/Statusdateien des Offline-Laufs, temporäre
Archive und laufende/unvollständige Sicherungen. Jede Ausnahme wird konkret
dokumentiert. Ganze Systeme oder Kategorien dürfen nicht zur Platzoptimierung
stillschweigend entfallen. Bestehende alte KC-Konfigurationsarchive werden nicht umgeschrieben.

Vor dem Kopieren prüft eine verpflichtende Quellenliste für jedes benötigte
System den letzten erfolgreichen Sicherungsstand. Vorgesehene Startwerte für
täglich erzeugte VM-, PostgreSQL- und KC-Konfigurationsbackups sind maximal
36 Stunden; andere Produzenten erhalten Grenzen passend zu ihrem tatsächlichen
Zeitplan. Noch unbekannte Zeitpläne müssen vor Aktivierung geklärt werden.

Eine aktuelle Kopie alter Sicherungen gilt nicht als aktueller Wiederherstellungspunkt.
Fehlt ein erforderlicher Stand oder ist er zu alt, erfolgt ein Fehler statt einer
grünen Vollständigkeitsmeldung. Bewusste Ausnahmen benötigen eine dokumentierte
Entscheidung mit betroffenen Systemen, Datum und Restore-Auswirkung.

## 5 Kapazität und Aufbewahrungsziel

Am 01.12.2026 wurden folgende belegte Dateiblöcke gemessen, Hardlinks innerhalb
eines du-Aufrufs nur einmal gezählt:

| Bereich | Physisch belegte Bytes |
|---|---:|
| KC_Backup insgesamt | 1.252.273.278.976 |
| Proxmox | 1.084.978.491.392 |
| Konfigurationen | 161.797.074.944 |
| PostgreSQL | 5.335.781.376 |
| Verschachtelter älterer Sicherungsbereich | 160.190.464 |

Die gesamte MyBook8TB war laut df mit rund 2,5 TiB belegt; das ist nicht die
Größe des zu kopierenden Verzeichnisses. Die Quelle umfasst derzeit rund 1,14 TiB.
Die Zahlen der Unterbereiche sind Orientierungswerte; separate du-Aufrufe
können systemübergreifende Hardlinks mehrfach berücksichtigen.

Aufbewahrungsziel sind zwölf erfolgreiche Monatsstände. Das ist bei einer
6-TB-Platte erst nach Prüfung der tatsächlichen Delta-Größen belastbar.
Neu erzeugte komprimierte VM-Archive tragen andere Zeitstempel und können
trotz --link-dest jeden Monat fast vollständig neuen Platz belegen. Das
Verfahren dedupliziert ganze unveränderte Dateien, keine Blöcke innerhalb neuer Archive.

Vor jedem Lauf ermitteln:

- Zielkapazität, freie Bytes und Inodes, Dateisystemzustand und vorhandene Stände.
- Geschätzte neu benötigte Dateiblöcke bei Wiederverwendung zulässiger Hardlinks.
- Reserve von zunächst 20 GiB plus zusätzliche Metadaten-/Schätzreserve.
- Platzbedarf vor Retention: Der neue Stand muss neben den bisherigen gültigen
  Ständen fertiggestellt werden können.

Vorarbeit vom 01.12.2026: Für VM 104 wurde Discard aktiviert und TRIM nach
freigegebenem geordnetem Neustart durchgeführt. Ein neues, integritäts- und
restore-geprüftes VM-Backup ist dadurch nur 2,03 GiB statt 21,32 GiB groß.
Historische Archive sind unverändert vorhanden. Ein separater
[Bereinigungsplan für VM 104](kc-storage-cleanup/Plan-KC-VM104.md) benennt fünf
freigegebene Löschkandidaten mit rund 108,5 GiB; diese Sonderlöschung wurde
am 01.12.2026 um 19:03 Uhr ausgeführt. Die Quelle belegt anschließend
1.137.922.908.160 Bytes, rund 1,03 TiB. KC-Konfigurationsarchive sind dabei unverändert.
Die obige Größenaufnahme liegt zeitlich vor dem zusätzlichen neuen VM-Backup.

Eine erste Vollkopie bzw. ein Ersatzstand ohne nutzbare Hardlinks braucht
entsprechend mehr Platz. rsync-Dry-Run und Dateigrößen sind eine Prognose,
keine garantierte freie Kapazität. ENOSPC bleibt ein kontrollierter Fehler.

Entscheidung vom 01.12.2026: Je VM wird ausschließlich das neueste gültige,
abgeschlossene Backup übernommen (vm_selection=latest). DB- und
Konfigurationsbereiche bleiben vollständig enthalten. Aktuelle Auswahl rund
236.128.247.808 Bytes (220 GiB).

Bei zu wenig Platz werden vor der Kopie die ältesten verwalteten, ungeschützten
Offline-Stände einzeln entfernt und freie Bytes/Inodes jeweils neu geprüft.
Der neueste gültige Stand bleibt als Rückfall und Hardlink-Referenz erhalten.
Geschützte und unverwaltete historische Stände bleiben unverändert. Reicht der
Platz weiterhin nicht, kontrollierter Abbruch. Zwölf Monate sind ein Ziel;
Kapazitätsmangel darf die Zahl älterer Stände reduzieren. Keine Neuformatierung.

## 6 Zentrale Konfiguration und Rechte

Konfigurationsdatei vorzugsweise /etc/kc-offline-backup.conf, root:root 0600.
Skript weiterhin unter /root/scripts/mybook6tb-backup.sh; gemeinsame Funktionen
bei Bedarf im bestehenden Skriptbereich. Keine unnötigen neuen Frameworks.

```bash
SOURCE_MOUNT=/mnt/mybook8tb
SOURCE=/mnt/mybook8tb/KC_Backup
SOURCE_UUID=69192cd5-c95e-4709-a5b3-7ae117eed764
TARGET_MOUNT=/mnt/mybook6tb
TARGET_UUID=08932c71-9e6d-4e55-9780-0c8670ab7341
BACKUP_ROOT=/mnt/mybook6tb/KC_Backup
KEEP_MONTHLY=12
MAX_DELETE_PER_RUN=2
RESERVE_BYTES=21474836480
DEVICE_WAIT_SECONDS=180
LOCK_FILE=/run/lock/mybook6tb-backup.lock
LOG_DIR=/var/log/kc-offline-backup
STATE_DIR=/var/lib/kc-offline-backup
MAIL_FROM=info@kanucontrol.de
MAIL_TO=c.schog@icloud.com
```

Diese Werte sind Vorgaben für die Umsetzung, keine bereits installierte Konfiguration.
Den bestehenden Lock-Pfad /var/lock gegen /run/lock auf dem installierten System
auflösen; Alt- und Neuskript dürfen nicht versehentlich verschiedene Locks verwenden.

Snapshot-Wurzeln, Metadaten und lokale Status-/Logablagen sind root-exklusiv.
Archivdateien behalten erforderliche Eigentümer, Rechte, ACLs und Extended
Attributes. HA-Token und SMTP-Passwort stehen in geschützten separaten Dateien,
niemals im Repository oder in Mail/Logs. Kein set -x oder allgemeines Logging
von BASH_COMMAND. Physischer Zugriff auf die ausgeschaltete Platte ist zu schützen;
eine Einführung von Verschlüsselung benötigt eine separate Entscheidung samt Schlüssel-Restore.

## 7 Prüfung von Datenträgern und Pfaden

Vor jedem Schreiben und unmittelbar vor jeder Löschung werden Quelle und Ziel
anhand der tatsächlichen Mounttabelle, ext4-Typ, UUID und erwarteter Pfade geprüft.
Ein Verzeichnis, autofs-Eintrag, Gerätebuchstabe wie /dev/sdc oder ein Laufwerkslabel genügt nicht.

Die Quelle muss auf der erwarteten MyBook8TB liegen. Das Ziel muss ein anderes
Dateisystem mit exakt der erwarteten MyBook6TB-UUID sein. Untergeordnete Fremd-
Mounts, Bind-Mount-Umleitungen und Symlink-Komponenten werden abgewiesen.
Es darf weder in das lokale Verzeichnis unter einem fehlenden Mount noch
versehentlich auf die Quelle geschrieben werden.

Ein vorhandener Ziel-Mount mit falscher UUID wird nicht automatisch ausgehängt
oder ersetzt. Ein vor dem Lauf bereits korrekt gemountetes Ziel gilt als
manuell belegt; Standardverhalten ist Abbruch zur Klärung, damit der Job nicht
einen fremden Nutzer oder fremde offene Dateien aushängt.

Nach explizit erlaubtem Mounten werden UUID, Typ, Pfade, Schreibzugriff, Bytes,
Inodes und sichere Verzeichnisrechte erneut geprüft. Neue Backup-Verzeichnisse
werden ausschließlich auf dem verifizierten Ziel angelegt. Relative I/O aus
dem geprüften Dateisystem verhindert ein Ausweichen nach lokal bei einem Unmount.
Keine Mount-Reparatur, kein fsck am gemounteten Dateisystem und kein Formatieren im Backup-Skript.

Das Skript verwendet Bash Strict Mode (set -Eeuo pipefail), initialisiert alle
Status-/Statistikvariablen vor möglichen Fehlern und bewahrt die ursprüngliche
Fehlerursache. EXIT-/Signal-Handler müssen auch bei fehlenden Mounts, vollem
Log-Dateisystem oder einem umount-Fehler kontrolliert enden. Blockierende
USB-/Dateisystem-I/O lässt sich durch einen Shell-Timeout nicht zuverlässig
beenden; unabhängige lokale Überwachung ersetzt keine sichere Aushängeprüfung.

## 8 Konsistente Auswahl und parallele Online Backups

Zu Beginn wird ein festes Manifest abgeschlossener, unveränderlicher Quellartefakte
mit relativen Pfaden und deren individuellen Sicherungszeitpunkten erzeugt.
Die Vollständigkeit darf nicht allein aus einer Dateiendung abgeleitet werden.
Jeder Produzent benötigt einen belegbaren Abschlusszustand oder eine geeignete
Koordination. Dateien mit .incomplete/.partial, aktive Dumps und offene Schreibziele
werden nicht als fertige Sicherungen übernommen.

Vorgesehen ist eine geschützte Quellbereitstellung über Hardlinks auf der
MyBook8TB außerhalb des exportierten KC_Backup-Verzeichnisses, beispielsweise
/mnt/mybook8tb/.kc-offline-source/<RUN_ID>. Sie hält bereits abgeschlossene
Archive bis zum Kopierende erreichbar, auch wenn Online-Retention deren
ursprüngliche Namen entfernt. Verzeichnisse werden separat aufgebaut; mutable
Metadaten werden unter kurzem Lock eingefroren bzw. separat kopiert.

Diese Bereitstellung ist nur für nachweislich unveränderliche Dateien zulässig.
Hardlinks allein sind keine Momentaufnahme laufend beschriebener Dateien.
Während Auswahl und Verknüpfung müssen Abschluss-/Löschvorgänge geeignet
koordiniert werden; Fehler oder Änderungen führen zu erneuter Auswahl oder Abbruch.
Für ungeklärte Produzenten kein vorgetäuschter konsistenter Erfolg.

Die Quelle benötigt ausreichend Reserve, weil ihre Retention freigegebene
Blöcke während bestehender Quell-Hardlinks noch nicht physisch freigibt. Der
Platzbedarf paralleler neuer Online-Backups ist zu berücksichtigen. Nach
Abschluss werden ausschließlich die zur aktuellen Run-ID gehörenden
Quell-Verknüpfungen sicher entfernt, ohne die ursprünglichen Archivnamen zu berühren.

Die nötigen kurzen Locks bzw. Abschlussnachweise sind vor Implementierung pro
Backup-System festzulegen. Daily-Backups und Proxmox-Jobs werden nicht über
Stunden gesperrt. Der aus Spec A bekannte KC-Backup-/Deployment-Lock wird
korrekt mitgenutzt; zusätzliche Integrationspunkte anderer Produzenten separat
dokumentieren. Keine Änderung ihrer Backup-Formate oder Retention.

Ein Monatsstand ist eine Sammlung unabhängig erzeugter Sicherungen, keine
gleichzeitige transaktionale Sicherung aller VMs und Datenbanken. Restore-Zeiten
und Datenbank-/Anwendungsversionen müssen deshalb im Manifest erkennbar sein.

## 9 Kopierverfahren und Hardlinks

Jeder Lauf erzeugt ein neues leeres Zielverzeichnis mit eindeutigem Namen,
beispielsweise 2026-12-02_20-10-00.incomplete. Die bewährte Namensstruktur
YYYY-MM-DD_HH-MM-SS bleibt für fertige Stände erhalten. Eine Run-ID schützt
gegen Kollisionen und wird in Metadaten und Status mitgeführt.

Grundlage ist rsync -aHAX --numeric-ids mit einem geprüften --link-dest auf
einen gültigen vorherigen Snapshot desselben Ziel-Dateisystems. -H erhält
Hardlink-Gruppen innerhalb der übertragenen Auswahl; --link-dest nutzt
unveränderte Dateien vorheriger Stände wieder. Daily/Weekly/Monthly einer
KC-Datei müssen innerhalb eines gemeinsamen Transfers erfasst werden.

Falls das Ziel grundlegende Hardlink-Funktionen nicht zuverlässig unterstützt,
bricht der Lauf vor der großen Kopie mit Entscheidungsvorlage ab. Ein vorher
freigegebener Modus mit Vollkopien ist nur nach erneuter Kapazitätsprüfung erlaubt.
Fehlende Hardlink-Treffer wegen geänderter Dateiattribute werden als reale
Neukopien in der Kapazität berücksichtigt.

Verboten sind --inplace, --append, Schreiben in fertige Snapshots und pauschale
nachträgliche chmod/chown-Änderungen an bereits verlinkten Dateien. Änderungen
solcher Dateien könnten alle referenzierenden Stände beeinflussen. Wiederholungen
arbeiten standardmäßig mit einem neuen leeren .incomplete-Verzeichnis; kein
ungeprüftes Fortsetzen eines teilweise mit Altständen verlinkten Verzeichnisses.

Kein --delete außerhalb des eindeutig verwalteten neuen temporären Zielbaums.
Eine Löschung bestehender Monatsstände erfolgt ausschließlich durch separate Retention.

## 10 Validierung und Veröffentlichung

Ein Stand wird nur veröffentlicht, wenn alle erforderlichen Schritte erfolgreich sind:

1. Konfiguration, Locks, Quellenalter, Geräteidentität und Kapazität prüfen.
2. Geschützte unveränderliche Quellauswahl einschließlich Manifest bereitstellen.
3. Leeres .incomplete-Ziel anlegen und rsync ausführen; jeden Exitcode ungleich
   null einschließlich 23/24 als Fehler behandeln, nicht pauschal ignorieren.
4. Manifest und Zielbestand auf Anzahl, relative Pfade, Größen, Dateitypen,
   Eigentümer/Rechte, ACLs/Xattrs und benötigte Hardlink-Gruppen vergleichen.
5. Für reguläre Dateien SHA-256 aus der fixierten Quelle und dem Ziel vergleichen.
   Zielprüfungen lesen die Daten tatsächlich; rsync-Metadatenvergleich allein reicht nicht.
6. Benötigte Archive auf Lesbarkeit prüfen, mindestens aktuelle Konfigurationen
   und die für den Restore vorgesehenen VM-/DB-Sicherungen mit geeigneten Tools.
   Verfahren und Mehrfach-I/O mit der Laufzeitplanung abstimmen.
7. Pflichtartefakte für alle vorgesehenen VMs/Dienste bestätigen. Aus Spec A
   mindestens die aktuelle JAR und /etc/kcserver/kcserver.env im KC-Archiv nachweisen.
8. Restore-Metadaten und Prüfergebnisse im temporären Stand vervollständigen und
   Daten sowie notwendige Dateisystem-Metadaten zuverlässig auf das Ziel schreiben.
9. Erst dann innerhalb desselben Dateisystems atomar auf den endgültigen Namen
   umbenennen. Keine bestehende Zieldatei/-struktur überschreiben.
10. Reguläre Retention, Abschlussbericht, erneute Synchronisation und sauberes
    Aushängen durchführen. Erst danach sichere Abschaltfreigabe erteilen.

Das Manifest umfasst Schema-Version, Run-ID, Monatszuordnung, Quell-UUID,
Ziel-UUID, Beginn/Ende, Auswahl/Ausschlüsse, Sicherungszeitpunkte, Dateiliste,
Prüfsummen, Hardlink-Nachweise und Prüfergebnisse. Dateinamen mit Leerzeichen,
Zeilenumbrüchen und Sonderzeichen sind sicher zu verarbeiten, etwa mit JSON
oder NUL-getrennten Werkzeugketten. Keine Shell-Auswertung von Manifestdaten.

Kopiererfolg und Archivintegrität beweisen noch keinen vollständigen
Anwendungsrestore. Dieser wird zusätzlich auf einer isolierten VM getestet.

## 11 Monatsstände und Löschsicherheit

Pro Kalendermonat grundsätzlich ein erfolgreicher regulärer Stand. Ein erneuter
Aufruf bei bereits gültigem Monatsstand ist ein nachvollziehbarer No-op; er
erneuert keinen Erfolgszeitpunkt einer alten Sicherung und führt keine weitere
Retention aus. Ein ausdrücklich angeforderter Ersatzstand bleibt bis zur
vollständigen Prüfung zusätzlich bestehen und wird eindeutig dokumentiert.

Neue Stände gelten nur mit vollständigen, passenden Verwaltungsmetadaten als
automatisch löschbar. Vorhandene historische Verzeichnisse werden zunächst
inventarisiert. Ihre Übernahme in die Retention erfordert Prüfung von Inhalt,
Monatszuordnung und Schutzstatus; ein passender Verzeichnisname allein reicht nicht.

Reguläre Retention nach neuer erfolgreicher Veröffentlichung; vorgezogene Platzbereinigung gemäß Abschnitt 5 ist ausdrücklich erlaubt. Bei mehr als zwölf
verwalteten Ständen älteste ungeschützte zuerst entfernen, höchstens zwei pro
erfolgreichem Lauf. Damit kann zusätzlich zur normalen Rotation ein historischer
Überbestand schrittweise schrumpfen. Geschützte Restore-/Migrationsstände bleiben erhalten.

Vor jeder rekursiven Entfernung: UUID-/Mountprüfung, kanonischer verwalteter
Elternpfad, exaktes Namensmuster, Manifestzuordnung, kein Symlink, kein darin
enthaltener fremder Mount. Aktueller Zielstand und verwendete Referenz bleiben
während der Erstellung geschützt. Unvollständige oder fremde Verzeichnisse
werden nicht als Monatsstände gezählt und nicht pauschal gelöscht.

Reguläres Namensmuster:
`^[0-9]{4}-[0-9]{2}-[0-9]{2}_[0-9]{2}-[0-9]{2}-[0-9]{2}$`.
Datum und Uhrzeit zusätzlich semantisch prüfen; das Muster ersetzt weder
Manifestprüfung noch Ziel-UUID-Nachweis.

Eine spätere Bereinigung verwaister .incomplete-/Quellbereitstellungen ist
ein eigener protokollierter Vorgang unter Lock, mit Run-ID-Prüfung und Dry-Run.
Keine automatischen Rettungsversuche durch Löschen gültiger Backups bei ENOSPC.

## 12 Aushängen und Home Assistant

Datensicherung und Abschaltsicherheit sind zwei getrennte Zustände. Ein
korrektes Archiv kann bereits vorhanden sein, obwohl ein fehlgeschlagenes
umount die Abschaltung noch verbietet. Umgekehrt darf ein fehlgeschlagener
Backup-Lauf nach sauberem Aushängen gefahrlos beendet werden, ohne als
erfolgreiche Sicherung zu gelten.

Home Assistant besitzt die eindeutige Zuständigkeit für die Steckdose. Das
Skript besitzt Mount, Kopieren, Validierung und umount. Einschaltvorlauf,
Steckdosen-Entity und bestehende Automationen müssen vor Umsetzung geprüft werden.
input_text.backup_status darf nur weiterverwendet werden, wenn er tatsächlich
exklusiv für dieses Backup zuständig ist; andernfalls eigenen Helper ergänzen.

Verbindlicher Ablauf:

1. Aktuellen Run eindeutig anlegen; alte Abschaltfreigaben verfallen lassen.
2. Ziel gezielt einschalten lassen bzw. die bestätigte bestehende Einschalt-
   Automation abwarten. Nach Geräteerkennung UUID erneut prüfen.
3. Während WAITING_DEVICE, COPYING, VERIFYING, RETENTION und UNMOUNTING bleibt
   automatische Abschaltung gesperrt. Keine feste Uhrzeit als harte Abschaltgrenze.
4. Nach Daten-/Metadaten-Synchronisation Ziel regulär aushängen. Bei EBUSY oder
   I/O-Fehler keine Abschaltung, kein umount -l/-f, keine erzwungene Prozessbeendigung.
5. Prüfen, dass weder der erwartete Mount noch ein anderer Mount des Zielgeräts
   verbleibt. Nur selbst verwaltete Mounts werden ausgehängt.
6. Erst dann ein kurzes, authentifiziertes Abschaltticket mit aktueller Run-ID,
   Ziel-UUID und Zeitstempel an HA melden, beispielsweise maximal fünf Minuten gültig.
7. HA schaltet nur die bestätigte Ziel-Steckdose, nur für genau diesen Lauf und
   nur bei frischem Ticket aus; alte OK-/ERROR-Werte lösen keine Abschaltung aus.
8. Rückmeldung der Steckdose getrennt vom Mountzustand speichern. Strom aus
   ersetzt keine Prüfung von umount. Nachweis der Offline-Phase protokollieren.

Kann HA nicht erreicht werden, bleibt der Datenzustand erhalten und es gibt
eine Warnung/Fehlermeldung. Bei weiterhin gemountetem oder unklarem Zielzustand
bleibt die Platte eingeschaltet. Ein Watchdog darf warnen, aber niemals allein
wegen einer Laufzeitüberschreitung hart abschalten. Ist das Dateisystem bei
einem Fehler sicher ausgehängt, darf ein frisches Fehlerticket eine geordnete
Abschaltung erlauben; die Datensicherung bleibt dennoch ERROR.

Die genaue HA-Änderung samt bisheriger Automationen und Rückfallverhalten ist
ein eigener Liefergegenstand und vor Aktivierung gesondert nachvollziehbar vorzulegen.

## 13 Zeitplanung und Befehlsoptionen

Der bestehende monatliche Start am Zweiten um 20:10 Uhr Europe/Berlin bleibt
Standard. Kein zusätzlicher Timer parallel zum bestehenden Cronjob. Eine
Umstellung auf systemd wäre separat zu begründen; nachgeholte Läufe nach einem
Neustart dürfen ohne passende Einschaltkoordination nicht unbemerkt beginnen.

Es gibt keinen garantierten kurzen Zeitraum bis zur Abschaltung. Kopie und
vollständige Prüfsummen von über einem TiB können mehrere Stunden benötigen.
Laufzeitprognose aus gemessener Kopier-/Leserate ableiten; bei großer Laufzeit
warnen und das Laufzeitbudget mit HA abstimmen, niemals die Prüfung still verkürzen.

Unterstützte Bedienung:

| Option | Verhalten |
|---|---|
| --help | Parameter und sichere Bedienung erklären |
| --check | Konfiguration, Quelle, Zeitplanung, Geräte-/Zielzustand lesen; ausgeschaltetes Ziel als erwarteten Offline-Zustand ausweisen |
| --dry-run | Auswahl, erwartete neue Daten, Hardlink-Referenz und Retention zeigen; bei ausgeschaltetem Ziel Zielanalyse ausdrücklich als nicht verfügbar markieren |
| regulärer Lauf | Einschaltkoordination, Mount, Kopie, Prüfung, Retention, umount und Abschaltticket |
| gesonderte Resume-/Cleanup-Optionen | nur falls sicher implementiert, mit expliziter Run-ID und eigenem Dry-Run |

Check/Dry-Run schalten nichts ein, mounten nichts, erzeugen keine Quellbereitstellung,
keine Archive und keine produktiven Statuswerte. Ein geplanter schreibender
Hardlink-/Kapazitätstest wird ausdrücklich von diesen Modi getrennt.

## 14 Status Mail und Monitoring

Lokale Logs unter /var/log/kc-offline-backup, atomare Statusdatei unter
/var/lib/kc-offline-backup; unabhängig von beiden MyBooks. Rotation und
restriktive Rechte wie bei Spec A. Optionale Kopien eines fertigen Berichts
auf MyBook8TB ersetzen den lokalen Zustand nicht.

Statusfelder mindestens: Run-ID, Zeitraum, Monatszuordnung, Phase, Datenzustand,
letzter Versuch, letzter erfolgreicher Datenstand, letzter erfolgreich
abgeschlossener Offline-Zyklus, Ziel-Mountzustand, Abschaltticket/-Bestätigung,
Snapshotname, rsync-/Prüf-/umount-/HA-Exitcodes, Laufzeiten, Bytes, freie Bytes,
Anzahl Stände, Löschliste, Fehler und Warnungen. Fehlversuche erhalten die
vorherigen Erfolgszeitpunkte. Daten-Erfolg wird nach Veröffentlichung gesetzt;
Offline-Erfolg erst nach sauberem Aushängen und bestätigter Abschaltung.

Nach jedem regulären Versuch Mail an c.schog@icloud.com von info@kanucontrol.de:
[OFFLINE BACKUP OK], [OFFLINE BACKUP WARNING] oder [OFFLINE BACKUP ERROR].
Inhalt: Datenstand, Aktualität pro Pflichtquelle, Prüfstatus, Hardlinks/neue Bytes,
Platz, Retention, Mount-/Stromzustand, Laufzeit, Fehler und Logpfad. Keine Secrets.
Ein Mailfehler entwertet keinen gültigen Datenstand, bleibt jedoch sichtbar.

Auf Proxmox ist Postfix vorhanden, aber kein Smarthost eingerichtet. Der in
Spec A bestätigte Versand auf kcserver-prod bedeutet nicht, dass Proxmox bereits
extern zustellen kann. Für Proxmox einen getesteten authentifizierten Versandweg
vorlegen; kein offenes Relay und keine unbemerkte Nutzung lokaler Mailqueues.

Vorhandenes Prometheus/Loki/Alertmanager bevorzugt nutzen. Auf Proxmox wurde
kein Node-Exporter-/Promtail-Dienst gefunden; die Übertragung lokaler Zustände
ist deshalb konkret einzuplanen, beispielsweise durch passend abgesicherte Agenten.
Neue Netzwerkfreigaben separat aufführen. HA ist zusätzliche Anzeige, nicht
die einzige Überwachung des eigenen ausgebliebenen Jobs.

Erforderliche zentrale Regeln:

- OfflineBackupFailed: aktueller Lauf fehlgeschlagen oder Abschluss unsicher.
- OfflineBackupMissed: bis zum Dritten, 12:00 Uhr, kein erfolgreich abgeschlossener
  Zyklus für den fälligen Kalendermonat; nicht nur ein pauschales 30-Tage-Alter.
- OfflineBackupStuck: Phase seit konfigurierter plausibler Frist unverändert
  bzw. Laufzeitbudget überschritten; tatsächlichen Arbeitsschritt berücksichtigen.
- OfflineBackupUnsafeToPowerOff: umount fehlgeschlagen bzw. Abschaltung trotz
  behaupteter Sicherheit nicht eindeutig zulässig.
- OfflineBackupLowSpace und OfflineBackupMetricsMissing.

Regeln müssen im bestehenden Alertmanager einen expliziten Mailweg bekommen.
Die bisherige Route KCBackup.* erfasst neue OfflineBackup.*-Namen nicht automatisch.
Testalarm und Entwarnung bis zum tatsächlichen Mail-Eingang prüfen.

## 15 Restore und Erhalt alter Stände

Jeder Monatsstand enthält ein unabhängig lesbares vollständiges Verzeichnisbild
der ausgewählten Artefakte. Hardlinks zwischen Monatsständen verringern den
Speicherbedarf; zum Lesen wird kein älterer Snapshot als zusätzliche Datei gebraucht.
Ein beschädigter gemeinsamer Inode kann allerdings mehrere Monatsstände betreffen.

Restore-Anleitung:

1. Zielplatte bewusst einschalten und anhand UUID geschützt, möglichst read-only,
   auf separatem Restore-System einbinden.
2. Gültigen Stand und Manifest wählen, Prüfsummen und Pflichtdateien prüfen.
3. Benötigte VM-/DB-/Konfigurationsartefakte auf separates Arbeitsziel kopieren;
   niemals im hardverlinkten Archivbestand bearbeiten.
4. Proxmox-VM testweise unter neuer VM-ID auf isolierter Storage wiederherstellen;
   Netzwerk gegen produktive Datenbanken, Mail und externe Integrationen isolieren.
5. PostgreSQL-Backup und Anwendungsversion passend wählen, KC-Konfiguration,
   Keycloak und weitere benötigte Dienste kontrolliert wiederherstellen.
6. Systemstart, Datenlesbarkeit und fachliche Kernfunktionen nachweisen.
7. Restore-Ziel und Resultat dokumentieren, MyBook6TB anschließend sauber aushängen.

Vor Abnahme mindestens ein echter Datei-/Archivrestore und ein repräsentativer
VM-/Anwendungsrestore in isolierter Umgebung. Danach mindestens vierteljährlich
abwechselnde VM-/DB-Restore-Tests und vollständige Integritätsprüfung aller
aufbewahrten Monatsstände nach festzulegendem, kapazitätsgerechtem Plan.
Eine ausgeschaltete Platte im selben Raum bietet keine eigenständige Absicherung
gegen Standortverlust; externer Lagerort ist eine gesonderte Betriebsentscheidung.

## 16 Abnahmetests

| Test | Erwartetes Ergebnis |
|---|---|
| Quelle nicht gemountet oder falsche UUID | Abbruch vor jeder Zieländerung |
| Quelle als lokaler Ersatzordner | Keine grüne Sicherung und keine Retention |
| Ziel ausgeschaltet im Check | Erwarteten Offline-Zustand melden, kein Einschalten |
| Ziel beim regulären Lauf nicht verfügbar | Zeitlich begrenztes Warten, ERROR und Mail |
| Falsches Zielgerät, Symlink oder verschachtelter Mount | Kontrollierter Abbruch ohne Schreib-/Löschzugriff |
| Bereits manuell gemountetes Ziel | Standardmäßig Abbruch statt fremdem umount |
| Unzureichende Bytes/Inodes | Kein Löschen letzter gültiger Stände zum Freiräumen |
| Laufende oder veraltete Pflichtquelle | Kein vollständiger erfolgreicher Monatsstand |
| Quell-Retention während Kopie | Fixierte gültige Artefakte bleiben lesbar; keine gemischte Auswahl |
| rsync-Fehler, Signal oder Abbruch | Kein fertiger erfolgreicher Snapshot |
| Prüfsummen-/Archivfehler | Keine Veröffentlichung, keine reguläre Retention |
| Hardlinks Daily/Weekly/Monthly | Auf dem Ziel gleiche Inode innerhalb der Gruppe |
| Unveränderte Datei im Folgemonat | Gleiche Ziel-Inode über --link-dest |
| Geänderte Datei im Folgemonat | Neuer Inode; alte Datei und ihre Metadaten unverändert |
| Entfernung eines alten Monatsstands | Alle verbleibenden Stände vollständig lesbar |
| Wiederholung im selben Monat | Gültigen vorhandenen Stand melden, keine zusätzliche Löschung |
| Mehr als zwölf verwaltete Stände | Erst nach Erfolg älteste zulässige, höchstens zwei entfernen |
| Historischer Überbestand plus neuer Stand | Überbestand schrumpft statt konstant zu bleiben |
| Fremdes oder .incomplete-Verzeichnis | Keine pauschale Löschung oder falsche Zählung |
| Paralleler Lauf | Gemeinsames Lock verhindert Konflikt ohne Statusüberschreibung |
| umount schlägt fehl | Keine Abschaltfreigabe, Daten-Erfolg getrennt sichtbar |
| HA nicht erreichbar oder veraltetes OK | Keine unsichere Stromabschaltung |
| Frisches Ticket, korrekte Run-ID, Ziel ausgehängt | Nur bestätigte Ziel-Steckdose abschalten |
| Mail-/Monitoring-Ausfall | Lokal protokollieren, keine falsche Datenverlustmeldung |
| Fälliger Monatslauf fehlt | Zentraler kalenderbezogener Alarm und zugestellte Mail |
| Restore mit ausgeschalteter MyBook8TB | Ausgewählte Dateien/VM aus MyBook6TB nutzbar |

Lösch-, Fehler-, Platz- und Abschalttests zunächst mit künstlichen Daten und
gemocktem HA bzw. separatem Testmedium. Kein destruktiver Test auf den
vorhandenen Offline-Sicherungen, keine Test-Abschaltung der produktiven Platte.

## 17 Umsetzung und Liefergegenstände

1. Bestandsaufnahme abschließen: alte Fehlerursache, Ziel-Inhalt/Kapazität,
   HA-Automationen/Steckdose, Quellenabschluss pro Produzent und Quellenalter.
2. Kapazitätsnachweis für zwölf Monatsstände mit gemessenem oder konservativ
   geschätztem Monatsdelta vorlegen; nötige Änderungen explizit entscheiden.
3. Konfiguration, sichere Skripte, Locking, Manifest, Hardlinks, Prüfung,
   Retention, Status, Mail und Monitoring implementieren; HA-Änderung separat ausweisen.
4. Automatisierte Tests, Bash-Syntax, ShellCheck sofern verfügbar und isolierte
   Integrationstests ausführen; genaue Ergebnisse und Grenzen dokumentieren.
5. Zeitgestempelte Sicherung alter Skripte, Cron, HA-Konfiguration und relevanter
   Systemkonfigurationen; nachvollziehbaren Installations- und Rollback-Plan erstellen.
6. Dry-Run mit echten Metadaten und freigegebenem Ziel-Vorabcheck vorlegen.
7. Erst nach ausdrücklicher Aktivierungsfreigabe alte Planung atomar ablösen,
   einmaligen Pilotlauf mit Restore- und Abschaltnachweis ausführen.
8. Regulären Folgemonat anhand zentraler Metriken und Mailzustellung beobachten.

Lieferumfang: Analyse, überarbeitetes produktives Skript, gemeinsame Funktionen
falls nötig, Konfiguration/Secret-Vorlagen ohne Werte, Quellenmanifest-/Statusschema,
Logrotation, Mailanbindung, Monitoring-Regeln und Route, HA-Änderung, Tests,
aktualisierte Offline-README, Installation, Skript-/HA-Rollback, Restore-Anleitung
und Abschlussbericht. Bestehende Skriptversionen werden nicht gelöscht.

Ein Rollback aktiviert alte unsichere Abschaltregeln nicht automatisch. Cron,
Skript und HA müssen zusammen in einen überprüften kompatiblen Zustand gebracht
werden; bereits erstellte gültige neue Snapshots bleiben erhalten.

## 18 Vor Umsetzung zu klärende Punkte

- Welche HA-Steckdose versorgt ausschließlich die MyBook6TB, wann wird sie
  eingeschaltet und welche bestehenden Trigger schalten sie wieder aus?
- Welche realen Zielkapazitäten, gültigen Monatsstände und freien Reserven
  liegen auf der derzeit ausgeschalteten Platte vor?
- Reicht die gemessene Kapazität für zwölf vollständige Monatsauswahlen mit
  den großen, monatlich wechselnden VM-Archiven? Falls nicht, welche bewusste
  Änderung an Zielanzahl, Umfang oder Datenträger wird freigegeben?
- Wie werden abgeschlossene unveränderliche Quellartefakte bei jedem der
  vorhandenen Backup-Produzenten nachgewiesen und kurzzeitig fixiert?
- Soll die Platte physisch extern gelagert werden, und ist Verschlüsselung mit
  separat getesteter Schlüsselwiederherstellung gewünscht?

## 19 Quellen und technische Referenzen

- Lesende Proxmox-Bestandsaufnahme vom 01.12.2026: fstab, lsblk/findmnt,
  Root-Crontab, produktives /root/scripts/mybook6tb-backup.sh, geschützter
  Status und aggregierte Quellgrößen. Keine Secrets in diese Spec übernommen.
- Repository Offline_Backup: ältere Touro-Skripte und README als historische Referenz.
- Spec A und Aktivierungsprotokolle unter KC_Scripts/Backup/kcserver-prod.
- [Offizielle rsync-Dokumentation](https://www.samba.org/ftp/rsync/generated-files/rsync.1.html):
  -H, --link-dest, Dateiattribute und Risiken veränderter hardverlinkter Dateien.
- [Offizielle systemd-Timer-Dokumentation](https://freedesktop.org/software/systemd/man/latest/systemd.timer.html):
  Verhalten nachgeholter Kalenderläufe bei einer gegebenenfalls später beschlossenen Timer-Umstellung.
