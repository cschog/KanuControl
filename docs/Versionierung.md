# Versionierung

Client und Server verwenden gemeinsam MAJOR.MINOR.PATCH. Ein auslieferbares Änderungspaket erhält eine neue Version. Während der Arbeit an einem Paket bleibt sie gleich; noch nicht veröffentlichte Ergänzungen stehen unter „aktueller Entwicklungsstand“ in den Release-Hinweisen.

| Änderung | Beispiel |
| --- | --- |
| Fehlerkorrektur oder kleine kompatible Verbesserung | 2.6.1 → 2.6.2 |
| Neue kompatible Funktion | 2.6.1 → 2.7.0 |
| Produktmeilenstein: Fahrtenmodul funktioniert zuverlässig | 2.x → 3.0.0 |

V3.0.0 bleibt für das zuverlässig funktionierende Fahrtenmodul reserviert.

## Verbindlicher Abschluss jeder Änderung

Auf ausdrücklichen Benutzerwunsch werden bei jedem abgeschlossenen auslieferbaren Änderungspaket die Versionsnummern und Releasehinweise unaufgefordert mitgeführt, bevor der Stand auf GitHub aktualisiert wird. Kleine kompatible Korrekturen erhalten eine neue PATCH-Version; neue kompatible Funktionen eine MINOR-Version gemäß obiger Tabelle. Mehrere zusammengehörige, noch nicht versionierte Korrekturen dürfen zu einem Paket zusammengefasst werden. Nicht jeder Zwischencommit erhält eine eigene Version. Bereits veröffentlichte Versionsnummern und Release-Tags werden nicht nachträglich wiederverwendet oder verschoben.

Client, Server und beide Projektversionsfelder der npm-Lockdatei gemeinsam aktualisieren. Aktuelle Releasehinweise, eine eigene `V<Version>.md`, README, Hilfeübersicht, betroffene Bedienungsanleitungen und „Über KanuControl“ ebenfalls abgleichen. Historische Releasehinweise und Prüfungsnachweise behalten ihren damaligen Stand. Diese Regel gilt auch bei reinen Frontend-Korrekturen; Client und Server kennzeichnen weiterhin dasselbe auslieferbare Paket. Das WordPress-Plugin bleibt unabhängig.

## Gemeinsam zu pflegende Versionsfelder

- `kanucontrolClient/package.json`: `version`.
- `kanucontrolServer/pom.xml`: die direkte Projektversion, nicht die Spring-Boot-Parentversion.
- `kanucontrolClient/package-lock.json`: die oberste `version` und `packages[""].version`.

Die Yarn-Lockdatei enthält keine eigene Projektversion. Eine reine Änderung der Projektversion erfordert keine Neuauflösung sämtlicher Abhängigkeiten. Bei fachlichen Dependency-Änderungen sind die verwendeten Lockdateien gesondert konsistent zu halten.

Das vorhandene `scripts/bump-version.py` unterstützt `patch`, `minor`, `major` und `--dry-run`. **Es bricht beim derzeit vorhandenen package-lock.json bewusst ab.** Deshalb ist es im aktuellen Repository kein vollständiger Ein-Schritt-Weg für einen Release-Bump. Bis zu einer Erweiterung müssen die oben genannten Felder gemeinsam gepflegt und anschließend verglichen werden. Ein Abbruch des Skripts ist kein erfolgreicher Versionswechsel.

## Hinweise, Dokumentation und Prüfung

1. Versionsfelder von Client, Server und npm-Lockdatei vergleichen.
2. Aktuelle Hinweise unter `kanucontrolClient/public/info/releases/releases.md` ergänzen. Eine ausgelieferte Fassung als `V<Version>.md` archivieren.
3. README und die aktuellen Hilfe-/Infoseiten bei geänderten Funktionen abgleichen. Historische Release- und Prüfstände nicht rückwirkend als aktuelle Ergebnisse darstellen.
4. Relevante Tests und Builds ausführen; die Hilfeprüfung steht unter `kanucontrolClient/tests/hilfe-info/`.
5. Den geprüften Stand committen. Ein eigener Git-Tag wie `v2.6.1` kennzeichnet den genauen Release-Commit und wird nicht nachträglich auf einen anderen Stand verschoben.

Vite und die Backend-Konfiguration übernehmen die Projektversion für die Laufzeitanzeige. Auf schmalen Bildschirmen ist die Versionszeile im Kopf ausgeblendet. Das Auschecken eines anderen Worktrees, ein Commit, Push oder Tag aktualisiert keinen laufenden Server und keine bereits ausgelieferte Installation.

## Bereitstellung

Entwicklungsstand, Release-Tag und tatsächlich bereitgestellte Fassung sind getrennte Zustände. Für eine Aktualisierung sind die richtige Arbeitskopie bzw. Artefakte, Frontend und Backend sowie die vorgesehene Konfiguration zu verwenden. Erst eine gesonderte Bereitstellung und das Neuladen des Clients machen die neue Fassung in TEST oder PROD sichtbar. Das Versionsskript führt weder Commit noch Tag noch Deployment aus.

Das WordPress-Plugin besitzt eine eigene Version. Der vorhandene ZIP-Paketstand, sein Quellordner und die tatsächlich installierte WordPress-Fassung sind ebenfalls getrennt zu prüfen.
