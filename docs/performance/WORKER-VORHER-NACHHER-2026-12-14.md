# Worker-Änderung: gemessener Vorher-/Nachher-Vergleich

14.12.2026. Vorher: PROD22:55:40 MEZ / TEST22:55:24 MEZ. Nachher: PROD23:31:26 MEZ (`e2b9ab99-5996-46e9-832d-b6fb6dbbcb5d`), TEST23:31:51 MEZ (`85987b35-2da5-4540-8cca-63dd01f53eba`). Jeweils COMPLETE,42 Messpunkte,7 Wiederholungen/Fall, ein vorheriger Aufwärmlauf, Backend/Frontend2.11.0, Testkopie mit7 Leitern. Worker auf PROD von cde205eb auf88e9bf7b geändert. TEST-Workerpfad unverändert (keine entsprechende Route). Bestehende Berichte ausschließlich lesend abgerufen; keine eigene Schreibserie gestartet.

## PROD gesamte Aktion, Median ms

| Fall | Vorher | Nachher | Änderung |
|---|---:|---:|---:|
| Unverändert speichern |247,2|158,5|−35,9 %|
| Name ändern |341,3|172,1|−49,6 %|
| Programmentwurf ändern |274,6|156,9|−42,9 %|

## Zuordnung bei unverändertem Speichern

| Messung | PROD vorher | PROD nachher |
|---|---:|---:|
| Speicheranfrage Browser |93,2|64,9|
| Speicheranfrage Edge request_time |30,0|30,0|
| Speicheranfrage Java server-total |28,09|28,91|
| Paarweise Browser minus Edge |64,2|33,9|
| Reloads gesamt |152,5|93,1|

Die lokal gemessene Verarbeitung bleibt praktisch gleich, während rund30 ms Zusatzaufwand außerhalb Edge je Anfrage entfallen. Die Reloadkette verliert ebenfalls einen großen Teil ihrer Wartezeit. Das passt unmittelbar zur entfernten seriellen Statusabfrage im PROD-Worker. Transportprobe ohne Anmeldung:82,4 →36,2 ms gesamte Aktion.

## Vergleich mit aktuellem TEST

Unverändert TEST143,4 / PROD158,5 ms: PROD nur noch15,1 ms bzw.10,5 % langsamer. Entwurf TEST133,2 / PROD156,9 ms:23,7 ms bzw.17,8 %. NAME aktuell TEST233,0 / PROD172,1 ms; TEST weist hier eine deutliche temporäre Verzögerung außerhalb Edge und teilweise bei Audit/Commit auf. Deshalb keine pauschale Behauptung, PROD sei in allen Fällen exakt gleich schnell oder schneller.

Neue210 HTTP-Anfragen vollständig mit Nginx korreliert (105 je Umgebung, kein fehlender/doppelter Treffer). Alle über Cloudflare und HTTP/3; jeweils ein Versuch, kein Retry. Die Verbesserung beruht daher nicht auf einem versehentlichen Wechsel zum lokalen Origin. Beim unveränderten SAVE beträgt Browser-minus-Edge jetzt TEST33,4 / PROD33,9 ms: der vorher große Pfadunterschied ist in diesem Fall nahezu verschwunden.

## Aussagegrenzen und nächste Schritte

Gemessene Verbesserung in diesen Läufen, keine garantierte Dauereinsparung. Vorher-/Nachherläufe zeitlich getrennt; Netzwerk- und Lastschwankungen bleiben möglich. Der NAME-Fall vorher auf PROD und nachher auf TEST zeigt solche Schwankungen. Mediane einzelner Phasen sind nicht exakt additiv. Wartung=true wurde nur in41 lokalen Stubfällen geprüft, nicht auf PROD aktiviert. HTML-Startnavigation enthält weiterhin die externe Statusprüfung.

Kein Anlass für einen größeren Java-/DB-/VM-Umbau aus diesem Befund. Worker-Änderung beibehalten, vorhandenen ADMIN-Vergleich bei Bedarf wiederholen. Verbleibende kleine SQL-/Commitunterschiede können durch getrennte PROD-DB-VM mitbedingt sein, sind hier aber nicht isoliert erklärt. Erst bei erneut störender Restlatenz weitere gezielte Untersuchung von Audit-/Commitspitzen oder unnötigen Reloads.

Quellen: `followup-evidence/comparison-edge-2.11.0/` (vorher), `followup-evidence/worker-after-88e9bf7b/` (nachher). Darin Originalberichte, Nginx-Zeilen, Median- und Korrelationsskripte. Dokumentationscommit enthält keine erneute Produktänderung.
