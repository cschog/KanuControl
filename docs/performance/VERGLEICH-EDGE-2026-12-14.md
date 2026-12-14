# Vergleich mit Nginx-Korrelation, 14.12.2026

TEST: 22:55:24 MEZ, Lauf `e61cb97f-9518-4a03-9f08-37afd52806b2`; PROD: 22:55:40 MEZ, Lauf `8112bf7f-d89d-4e39-a5c9-02dcc80e5173`. Beide COMPLETE, Version 2.11.0, jeweils 42 Messpunkte und sieben Werte pro Fall. Quellen ausschließlich bestehende gespeicherte ADMIN-Berichte und maximal 600 letzte Zeilen des begrenzten Nginx-Logs. Keine neue Schreibaktion ausgelöst.

Alle 105 HTTP-Anfragen je Umgebung über die Messkennung eindeutig mit genau einer Nginx-Zeile verbunden; kein fehlender/doppelter Treffer. Nginx-Instrumentierung damit auf realen Aufrufen nachgewiesen. Lokale Rohdaten, Medianberechnung und Korrelationsskript unter `followup-evidence/comparison-edge-2.11.0/`.

## Unverändert speichern – Mediane in ms

| Abschnitt | TEST | PROD |
|---|---:|---:|
| Gesamte Benutzeraktion |146,0|247,2|
| Speicheranfrage Browser |58,5|93,2|
| Speicheranfrage Nginx request_time |24,0|30,0|
| Speicheranfrage Java server-total |22,24|28,09|
| Außerhalb Edge, paarweise Browser minus Nginx |35,5|64,2|
| Nachfolgende Reloads zusammen |87,8|152,5|

Weitere Fälle gesamt: Name 149,9 / 341,3 ms; Entwurf 151,6 / 274,6 ms. PROD hat in diesem Lauf zusätzliche Schwankungen; sieben Werte sind keine belastbare Last-/P95-Messung.

Die bereits anonyme 401-Probe braucht im Browser TEST 33,7 vs. PROD 82,3 ms, am Edge dagegen 3 vs. 2 ms. Auch ohne Fachlogik existiert damit der große öffentliche Pfadunterschied.

## Nachgewiesene Zuordnung

1. Größter Unterschied außerhalb des Edge: beim unveränderten Speichern 35,5 vs. 64,2 ms. Die gleiche Größenordnung erscheint in allen Folge-GETs. Cloudflare und Browser-/Netzwerkpfad sind enthalten; eine bestimmte Cloudflare-Einstellung ist noch nicht als Ursache belegt. Nicht als reine Netzwerklatenz interpretieren.
2. Folge-GETs verstärken die Differenz: 64,7 ms zusätzlicher Reloadaufwand. LIST läuft parallel zur Kette SCHEMA → ACTIVE. Mehrere Roundtrips bleiben dadurch auf dem kritischen Pfad.
3. Kleinere Backenddifferenz: SAVE Java insgesamt rund +5,85 ms. Interner Speicherservice 15,99 vs. 20,63 ms, davon SQL 5,36 vs. 8,21 ms. PROD-Audit hat teilweise Ausreißer: AUTH audit-register Median11,75 ms, jdbc-commit 8,93 ms; bei unverändertem SAVE audit-register dagegen4,55 ms. Commit-/Auditspitzen verdienen gesonderte Prüfung, erklären aber die weit größere Differenz außerhalb Edge nicht.

Nginx request_time minus upstream_response_time hat in jeder Fall-/Requestgruppe Median0 ms; Connect zum Upstream typischerweise0–1 ms. Upstream minus Java umfasst meist etwa1–2,5 ms. Somit kein Hinweis auf einen großen lokalen Nginx-/VM-Netzwerk-Overhead in diesen Anfragen. Zeitauflösung1 ms; Abweichungen bis ungefähr1 ms und gelegentliche negative Differenzen durch unterschiedliche Uhren/Timer sind keine negative Laufzeit. Mediane sind nicht exakt additiv. request_time enthält Client-I/O am Edge, upstream_response_time enthält den ganzen Upstreamantwortpfad.

## Nächster sinnvoller Schritt

Gezielter identischer Vergleich im Browser direkt zum Origin über lokale DNS-/Hosts-Zuordnung für kc.kanucontrol.de und test.kanucontrol.de auf192.168.100.34, mit unverändertem HTTPS und Anmeldung. Cloudflare-Header müssen dabei fehlen. Dies würde die bisherigen curl-401-Befunde mit echten authentifizierten Browser-Speicheraufrufen ergänzen; bisher nicht durchgeführt. Keine globale DNS-/Cloudflare-Abschaltung und keine Sicherheitsausnahme nötig. Alternativ zunächst nur vorhandene Cloudflare-/Proxyregeln für beide Hostnamen lesend vergleichen.

Erst danach gezielte Reduktion unnötiger Reloads prüfen. Keine Java-/Disk-/DB-Konfiguration aufgrund dieser Messungen verändert. Keine Verbesserung als gemessen ausgeben, bevor identische Folgeläufe vorliegen.
