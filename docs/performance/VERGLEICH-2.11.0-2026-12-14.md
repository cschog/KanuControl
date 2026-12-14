# TEST/PROD-Vergleich 2.11.0, 14.12.2026

Quelle: bestehende gespeicherte ADMIN-Berichte, ausschließlich lesend aus EKC abgerufen. PROD 22:45:57 MEZ, TEST 22:46:39 MEZ; jeweils COMPLETE, Version 2.11.0, 42 Messpunkte (6 Fälle × 7), ein zusätzlicher Aufwärmlauf je Fall. Beide Testkopien haben sieben Leiter. Je 105 erfasste HTTP-Aufrufe ohne Aufwärmung, alle HTTP/3 und mit Cloudflare-Antwortheader; keine Wiederholung. Tokenwartezeit maximal TEST 0,1 ms, PROD 0,2 ms. Keine neuen Schreibtests für diese Analyse ausgelöst.

## Mediane in Millisekunden

| Fall | TEST gesamt | PROD gesamt | TEST Speicherservice | PROD Speicherservice |
|---|---:|---:|---:|---:|
| Unverändert |154,2|261,3|22,47|23,69|
| Name |165,0|264,3|23,48|26,48|
| Programmentwurf |149,9|263,0|19,71|24,51|

| Unverändertes Speichern, einzelne Anfrage | TEST HTTP | PROD HTTP | TEST Server | PROD Server | TEST außerhalb Server | PROD außerhalb Server |
|---|---:|---:|---:|---:|---:|---:|
| SAVE |66,2|99,4|30,42|32,58|35,24|67,30|
| SCHEMA |40,5|75,7|6,05|9,74|34,39|67,11|
| LIST |52,1|87,8|17,81|19,92|32,48|66,03|
| ACTIVE |48,1|79,6|12,99|13,90|36,78|66,06|

Reload-Gesamtdauer: TEST 88,8 ms, PROD 157,3 ms. Der Client führt LIST parallel zur Kette SCHEMA → ACTIVE aus; Einzelzeiten werden daher nicht einfach aufsummiert. Mediane einzelner Phasen sind generell keine exakt additive Zerlegung des Gesamtmedians.

## Befunde

1. Größter nachgewiesener Unterschied: rund 30–35 zusätzliche ms pro authentifizierter HTTP-Anfrage außerhalb der gemessenen Serververarbeitung. Bereits AUTH ohne Geschäftsabfrage: HTTP 37,4 vs. 69,5 ms, Server 6,51 vs. 6,98 ms. Auch die anonyme 401-Probe ist langsamer: 35,3 vs. 83,2 ms; ihre Serverzeit fehlt und darf nicht als null angesetzt werden. Dieser Rest umfasst Browser, Netzwerk, Cloudflare, Proxy und Warteschlangen vor dem Filter. Cloudflare ist als verwendeter Pfad belegt, als alleiniger Verursacher nicht.
2. Nachgelagerte GETs multiplizieren diesen Aufwand: beim unveränderten Speichern 68,5 ms zusätzliche Reloadzeit, gegenüber 33,5 ms zusätzlicher ursprünglicher Speicher-HTTP-Zeit (separate Mediane). Das ist der größte Ablaufanteil des Gesamtunterschieds.
3. Kleinere echte Backend-/DB-Differenz: Speicherservice unverändert nur +1,22 ms, Name +3,00 ms, Entwurf +4,81 ms. SQL innerhalb Speicherservice unverändert 6,48 vs. 9,46 ms; einzelner Servicecommit 1–2 ms Größenordnung. Audit je Anfrage ungefähr TEST 3 ms, PROD 4,5–7,6 ms. Diese Anteile liegen innerhalb der Serverzeit und dürfen nicht zusätzlich addiert werden.

JWT globaler Median 0,598 vs. 0,491 ms; Tenant 0,00394 vs. 0,00384 ms; Verbindungserwerb 0,0162 vs. 0,0139 ms. Keine Anzeichen für Tokenrefresh-, Wiederholungs- oder Poolengpass in diesem Lauf. Kleine Antwortkörper der Schreibanfrage: ungefähr 1,6 KB; keine Erklärung durch einen wesentlich größeren Schreibresponse. Keine Aussage über Wire-Kompression oder sämtliche Reloadbytes.

NVMe kann die überwiegend außerhalb des Applikationsservers liegende Differenz nicht beseitigen. Gleicher Proxmox-Host bedeutet hier keine gleichen Pfade: edge-prod leitet TEST an 192.168.100.36:80 (weiterer TEST-Proxy), PROD direkt an 192.168.100.32:8090. Die bestehenden KC-/TEST-Nginx-Accesslogs verwenden laut gelesener Konfiguration das Standardformat ohne request_time/upstream_response_time; damit lässt sich die fehlende Zeit rückwirkend nicht genauer aufteilen.

## Empfohlene Reihenfolge

1. Zunächst öffentliche versus direkte Origin-Verbindung unter gleichen Bedingungen vergleichen; danach bei Bedarf begrenztes Nginx-Timing mit request_time/upstream_connect_time/upstream_header_time/upstream_response_time und zufälliger Diagnosekennung vorbereiten. Aufwand klein bis mittel, Risiko gering bei reiner Messung. Keine Konfiguration in dieser Analyse verändert. Keine pauschale Cloudflare- oder TLS-Umstellung ohne Befund.
2. Reloadnotwendigkeit nach dem Speichern prüfen, besonders unveränderte Schema-/Aktivdaten. Aufwand mittel, Risiko mittel wegen Datenaktualität/Tenantwechsel. Schätzung: Vermeidung einer vollständigen sequenziellen PROD-HTTP-Stufe könnte ungefähr 65–85 ms einsparen; anhand dieses einzelnen Laufs, keine zugesicherte Verbesserung. Parallele Aufrufe liefern keinen additiven Gewinn.
3. Audit-/DB-Pfad anschließend gezielt untersuchen, ohne Auditpflicht, Tenantgrenzen oder Transaktionssemantik zu ändern. Aufwand mittel, Risiko mittel. Aktuell nur Potenzial weniger ms je Anfrage belegt; Java-/Diskwechsel ist durch diese Messung nicht als wichtigste Maßnahme begründet.

Nur ein Lauf je Umgebung mit sieben Werten pro Fall, zeitlich nacheinander; keine belastbare Last-/P95-Aussage und kein Nachweis der genauen Cloudflare-/Netzwerkursache. JSON-Quellen und reproduzierbare Medianberechnung: `followup-evidence/comparison-2.11.0/`.
