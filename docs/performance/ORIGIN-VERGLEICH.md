# Öffentliche Verbindung gegen lokalen Origin

`scripts/performance/compare-origin.py` vergleicht TEST/PROD mit einem Aufwärmlauf und sieben gewerteten, alternierenden anonymen Anfragen je Route. Erwartetes Ergebnis 401, keine Tokens, keine Schreiboperationen. TLS-Prüfung bleibt aktiv. Origin benutzt `--resolve` mit unverändertem Hostnamen/SNI. Öffentlich wird gezielt IPv6 verwendet: lokale IPv4-DNS-Auflösung zeigte bereits auf 192.168.100.34. Eine öffentliche Probe ohne Cloudflare-Header gilt als ungültig. Ergebnisse bleiben als JSON gespeichert. Ausführung im LAN mit IPv6 und curl-Unterstützung für HTTP/2:

```
python3 scripts/performance/compare-origin.py --output kc-origin-comparison.json
```

Erster erfolgreicher Vergleich, 14.12.2026: Median anonymer Gesamtzeit TEST öffentlich 75,890 ms / Origin 16,877 ms; PROD öffentlich 107,307 ms / Origin 19,174 ms. Alle vier Routen sieben gültige Messungen. Origin hier nur 2,297 ms Unterschied, öffentlich 31,417 ms. Damit ist der öffentliche Pfad als maßgeblicher Unterschied in diesem Lauf eingegrenzt. Cloudflare-Verarbeitung und übrige Netzwerk-/Proxyanteile sind noch nicht getrennt. Kein Nachweis einer Cloudflare-Fehlkonfiguration. Frische Verbindungen und curl HTTP/2 sind nicht direkt mit wiederverwendeten Browser-HTTP/3-Verbindungen oder authentifizierten Speicheraufrufen gleichzusetzen. Quellen: `followup-evidence/comparison-2.11.0/origin-comparison.json`. Die vorangehende Datei `origin-local-dns-comparison.json` enthält nur LAN-Auflösung und ist kein öffentlicher Vergleich.

## Nginx vorbereitete Instrumentierung

`scripts/performance/install-edge-timing.py` ist zur manuellen Ausführung als root auf edge-prod vorbereitet. Der bestehende chris-Zugang hat keine passwortlosen sudo-Rechte. Skript nach `/home/chris/kc-install-edge-timing.py` kopiert; noch nicht als root ausgeführt.

Es ergänzt ausschließlich für die bestehenden KC-/TEST-API-Locations ein bedingtes JSON-Log: gültig aussehende X-KC-Measure-Kennung, fest begrenzte Benchmark-/Reloadrouten, exakter TEST-/PROD-Hostname. Kein Token, Body, Querystring, Personenname oder Client-IP. Erfasst Kennung, Zeitpunkt, Status, request_time, upstream_connect/header/response_time und Responsebytes. Standardaccesslog bleibt erhalten. Rotation täglich, sieben Archive, zusätzlich maxsize 10M bei logrotate-Aufruf; dies ist keine harte Echtzeit-Dateigrößenbegrenzung.

Konfiguration wird gesichert, `nginx -t` muss erfolgreich sein, anschließend Reload. Bei Prüffehler/Reloadfehler Wiederherstellung und erneute Prüfung. Keine Änderung von Routen, TLS oder Authentifizierung. Erst die reale Ausführung prüft die Nginx-Konfiguration; lokal wurde Python-Syntax geprüft. Neue ADMIN-Läufe tragen die Kennungen bereits und können danach mit dem Log korreliert werden. Nginx-Zeiten in Sekunden; bei mehreren Upstreamversuchen keine blinde float-Konvertierung. request_time umfasst auch Übertragung zum Client; upstream_response_time ist kein reines Java-Service-Timing.
