# Auswahl und Kapazitätsentscheidung

Am 01.12.2026 freigegeben: vm_selection=latest. Je VM wird nur das neueste
gültige Backup kopiert. Bei Platzmangel werden die ältesten verwalteten,
ungeschützten Offline-Stände gelöscht; der neueste gültige Stand bleibt erhalten.

| Auswahl | Heutige belegte Bytes als Größenbasis |
|---|---:|
| Gesamte bisherige Online-Quelle | 1.137.922.908.160 |
| Davon alle VM-Archive | 970.626.715.648 |
| Nur neuester abgeschlossener Stand je VM, zehn VMs | 68.832.055.296 |
| Neuester VM-Stand plus sämtliche übrigen Bereiche | 236.128.247.808 |

Die Variante latest entspricht derzeit rund 220 GiB je voller Auswahl.
DB-, Test-DB-, Konfigurations- und ältere gesonderte Sicherungsbereiche bleiben
vollständig enthalten. Bei VM-Dateien werden nur ältere VM-Archive und deren
zugehörige Log-/Notes-/Protected-Begleitdateien nicht in den neuen Offline-Stand
übernommen. Es werden keine Online-Dateien gelöscht und keine Online-Retention
oder bestehenden Offline-Snapshots verändert.

Für jede VM wird das zeitlich neueste nachweislich abgeschlossene VMA-zstd-
Archiv gewählt. Ein gerade noch laufendes neueres Archiv wird nicht als fertig
behandelt. Pflicht-VMs brauchen dennoch einen ausreichend frischen gültigen
Stand. Die Auswahlpolitik und einzelne Sicherungszeitpunkte stehen im Manifest.
Unbekannte VMA-Kompressionsformate werden in latest nicht still übergangen.

## Konservative Rechnung bei heutigen Datenmengen

Auf dem Ziel sind 4.574.775.549.952 Bytes verfügbar; die beiden alten Oktober-
Stände sind darin bereits berücksichtigt. Zwölf komplette neue latest-Auswahlen
brauchten ohne jede Wiederverwendung rund 2,83 TB. Ein dreizehnter temporärer
Stand vor Retention und 20 GiB Reserve passen ebenfalls: danach blieben
rechnerisch rund 1,48 TB frei. Neue Hardlinks können den tatsächlichen Bedarf
zusätzlich reduzieren.

Diese Rechnung unterstellt gleichbleibende Datenmengen, nicht gleichbleibende
Dateiinhalte. Zukünftiges Datenwachstum ist nicht garantiert abgedeckt und wird
vor jedem Lauf erneut gegen reale Kapazität geprüft. Die heutige ganze Online-
Historie all hat bereits rund 1,03 TiB pro voller Auswahl; zwölf solche
Monatsstände sind auf 6 TB nur bei erheblich ausreichender dateiübergreifender
Wiederverwendung möglich und aktuell nicht belastbar nachgewiesen.

## Wiederherstellungspunkte

latest bewahrt je Monat einen VM-Wiederherstellungspunkt pro VM. Tages-/Wochen-
Zwischenstände bleiben auf der MyBook8TB gemäß deren Retention verfügbar,
werden aber nicht zusätzlich in jedem Offline-Monat vollständig konserviert.
Die Aufbewahrung zielt auf zwölf Monatsstände. Bei Kapazitätsmangel darf sie
kürzer ausfallen: vor dem Kopieren wird jeweils der älteste ungeschützte
verwaltete Stand entfernt, danach werden reale freie Bytes und Inodes erneut
geprüft. Hardlinks können verhindern, dass eine Löschung viel Platz freigibt.
Der neueste gültige Stand, geschützte Stände und die zwei unverwalteten
Oktober-Verzeichnisse werden nicht automatisch gelöscht. Reicht der Platz
dann weiterhin nicht, bricht der Lauf kontrolliert ab. Nach erfolgreicher
Veröffentlichung gilt zusätzlich die reguläre Zwölf-Monats-Retention.
