# Auswertung der gespeicherten DEV/TEST/PROD-Vergleiche

Die Benutzer-Screenshots zeigen gespeicherte Läufe vom 14.12.2026. TEST (20:07:17 CET) und PROD (20:04:38 CET) wurden lesend aus der Ergebnistabelle ausgewertet. Beide: KC 2.10.0, Java 21.0.13.1, Hauptleitung plus sieben Mitarbeiter, jeweils drei gewertete Messungen pro Fall. Quelle: die gespeicherten Einzelmessungen in `followup-evidence/comparison-2026-12-14/`.

## Mediane in Millisekunden

| Fall | TEST gesamt | PROD gesamt | TEST Backend-Service | PROD Backend-Service | TEST Reloads | PROD Reloads |
|---|---:|---:|---:|---:|---:|---:|
| Lesen / SELECT 1 | 43,2 | 100,6 | 1,523 | 2,992 | – | – |
| Unverändert speichern | 174,3 | 305,6 | 25,836 | 28,972 | 103,5 | 187,0 |
| Name ändern | 180,0 | 318,5 | 29,128 | 40,949 | 100,6 | 189,2 |
| Programmentwurf ändern | 166,5 | 316,6 | 26,027 | 35,698 | 91,8 | 194,4 |

| Fall | JDBC-Aufrufe TEST/PROD | TEST JDBC-Summe | PROD JDBC-Summe | TEST Commit | PROD Commit |
|---|---:|---:|---:|---:|---:|
| Unverändert | 13 / 13 | 8,580 | 9,980 | 1,126 | 1,916 |
| Name | 14 / 14 | 6,856 | 14,624 | 1,264 | 1,874 |
| Entwurf | 14 / 14 | 6,524 | 12,929 | 1,153 | 1,818 |

Die Gesamtmediane von PROD sind bei Schreibfällen 1,75–1,90-mal so hoch. Das ist keine Messung der reinen Festplattenleistung. Beim unveränderten Speichern unterscheiden sich die Servicezeiten um nur rund 3,1 ms, während der Gesamtunterschied rund 131,3 ms beträgt. SQL und Commit erklären diesen großen Abstand nicht. Bei Name/Entwurf ist auch der Service auf PROD langsamer, aber um etwa 12 bzw. 10 ms, nicht um die gesamten 139 bzw. 150 ms.

Die Mediane unterschiedlicher Teilgrößen gehören nicht zwingend zum selben Einzelaufruf. Daher werden sie nicht als exakt additive Zerlegung der Gesamtzeit dargestellt. JDBC-Zeit steckt im Service und darf nicht erneut dazuaddiert werden. Die drei GET-Reloads enthalten eine parallele Liste und einen sequenziellen Kontextpfad; ihre Gesamtzeit ist ebenfalls keine Summe aller Requests.

## Gleicher Proxmox-Host / NVMe

Nach Benutzerangabe laufen TEST und PROD auf derselben physischen Proxmox-Maschine. Das schließt unterschiedliche VM-Zuweisungen, CPU-Scheduling, Gastbetriebssysteme, Netzpfade und DB-Konfigurationen nicht aus. TEST verwendet Backend/PostgreSQL auf demselben Docker-Host; PROD verwendet separate Backend-/PostgreSQL-VMs. Der physische Host allein macht beide Pfade nicht gleich.

Der Lesetest führt `SELECT 1` aus und greift auf keine Geschäftstabelle zu. Er ist kein Disk-Benchmark. Dessen gemessene SQL-Dauer liegt bei TEST 0,223 ms und PROD 0,407 ms; die HTTP-Gesamtzeiten sind dennoch 43,2 bzw. 100,6 ms. Selbst eine schnellere Platte kann die außerhalb dieser Abfrage liegende Zeit nicht beseitigen. Die gemessenen Commitzeiten um 1–2 ms sind ebenfalls kein Beleg für einen dominanten Storageengpass.

## Was liegt außerhalb des gemessenen Serviceabschnitts?

HTTP minus Service enthält mehr als Netzwerk: Tokenverarbeitung im Client, Proxy-/TLS-/Verbindungsanteile, Warten und Verarbeitung in Servlet-/Security-/Tenant-/Auditfiltern sowie Serialisierung/Übertragung nach dem Service.

Im Code bestätigt: `AuditFilter` ruft vor dem Controller `AuditSessionService.registerOrUpdate()` auf; dieser führt pro angemeldeter persönlicher Anfrage ein transaktionales UPSERT aus. Diese Arbeit ist nicht Teil des Timers in `AdminPerformanceService`. Ebenso laufen JWT-/Tenantverarbeitung vor diesem Timer. Der Auditpfad ist damit eine konkrete noch ungemessene Stelle, aber keine bereits nachgewiesene Ursache des Zeitunterschieds. Keine Auditfunktion wurde deaktiviert oder optimiert.

Eine aktuelle zusätzliche Grundlatenzprüfung verwendete je Umgebung einen Aufwärmaufruf und fünf folgende anonyme GETs auf die geschützte Statusroute, ohne Authentifizierung/Schreibtest. Beide lieferten 401. Mit wiederverwendeter HTTPS-Verbindung lagen die Mediane bei TEST 7,089 ms und PROD 7,074 ms. Beide gingen in dieser Prüfung direkt über den lokalen IPv4-Edge und ohne Cloudflare-Antwortheader. Die DNS-Antworten enthalten zusätzlich öffentliche IPv6-Adressen. Dieser Python-/Betriebssystemzugriff beweist daher nicht den vom Browser bei den früheren Messungen gewählten Verbindungsweg. Er schließt unterschiedliche Browserrouten nicht aus und reproduziert auch nicht den authentifizierten Filterpfad.

## Konsequenz

Nachgewiesen sind höhere Reload-/HTTP-Zeiten außerhalb des gemessenen Services und moderate Unterschiede im Service selbst. Die konkrete Ursache des verbleibenden Abstandes ist noch nicht gemessen. Keine Behauptung „NVMe ist langsam“, „Cloudflare ist schuld“ oder „Audit ist schuld“ aus diesen Werten ableiten.

Nächste gezielte Messung: dieselbe Aktions-ID über Gesamt-Servletzeit, JWT/Tenant/Audit, Controller/Service und jeden Reload verfolgen; parallel den Browser-Verbindungsweg/TTFB erfassen. Das benötigt keine neue fachliche Schreibserie auf PROD und keine ausführlichen SQL-Texte. Erst danach zwischen Auth-/Auditpfad, Transport, einzelnen GETs oder VM-Ressourcen entscheiden. Drei Werte pro Fall bleiben eine kleine Stichprobe.

## Anzeige korrigiert

2.10.0 hatte die historischen Daten nur als rechte Vergleichsspalte verwendet. Die Messdaten waren vollständig gespeichert; die Hauptspalten hatten keinen aktuellen Lauf und zeigten deshalb 0/„–“. 2.10.1 trennt „Messlauf anzeigen“ und „Mit Messlauf vergleichen“: gespeicherte Einzelwerte füllen die Hauptspalten, der zweite Lauf bleibt unabhängig als Vergleich auswählbar. Historische Daten werden nicht geändert und müssen nicht neu gemessen werden. Fehlende, nie erfasste Werte bleiben „–“.
