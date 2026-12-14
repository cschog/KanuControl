# Erweiterte Diagnose des TEST-/PROD-Unterschieds

Die bisher gespeicherten Läufe weisen vor allem einen Unterschied außerhalb des Test-Serviceabschnitts und in den Reloads nach. Eine endgültige Zuordnung zu Netzwerk, Authentifizierung oder Audit ist damit noch nicht möglich. Die Erweiterung dient dieser gezielten Trennung; keine fachliche Optimierung wurde vorgenommen.

## Ablauf

Ein Aufwärmlauf und sieben gewertete Messungen je Fall, sequenziell:

1. TRANSPORT: Browser-Fetch ohne Authorization oder Anmeldecookies auf die bereits geschützte Probe. HTTP 401 ist das erwartete Ergebnis. Keine neue öffentliche Route und keine Ausnahme von der Security-Policy.
2. AUTH: winziger authentifizierter ADMIN-Aufruf, ohne eigene Geschäfts-/DB-Abfrage im Controller. JWT-, Tenant- und Auditpfad laufen regulär. Die bestehenden Audit-Metadatenupdates gehören deshalb trotzdem zur Anfrage.
3. READ: authentifizierter SELECT-1-/Transaktionsfall wie bisher.
4. UNCHANGED, NAME, DRAFT: nur bei bestätigter Schreibfreigabe. Gleicher Updatepfad an der einzigen markierten, inaktiven Testkopie; feste Vorbereitung wie zuvor.

Ohne Schreibauswahl entstehen 21 gespeicherte Messungen, mit Schreibauswahl 42. Einschließlich Aufwärmung und Vorbereitung umfasst ein vollständiger Schreibvergleich 25 tatsächliche Updates der Testkopie (1 Vorbereitung + 3 × 8). Jeder gespeicherte Schreibaufruf hat weiterhin die drei expliziten Folge-GETs. Kein paralleler Lastgenerator und keine frei einstellbare Schleifenzahl.

## Servermessung

Nur Anfragen mit zufälliger `X-KC-Measure`-Kennung und genau begrenzten Diagnose-/Reloadrouten werden vollständig gemessen. Der äußerste Filter läuft vor Security und hält die synchron erzeugte Diagnoseantwort bis zum Ende der Verarbeitung zwischen. Die Antwort bleibt inhaltlich unverändert; die zusätzliche Pufferung gehört zum Diagnoseaufwand. Es werden keine Tokens, Queryparameter, SQL-Texte oder Geschäftsdaten ausgegeben.

`X-KC-Request-Metrics` enthält ausschließlich feste Phasennamen und numerische `[Anzahl, Summe-ms, Maximum-ms]`. `Server-Timing` enthält zusätzlich die gesamte gemessene Serverzeit.

- `server-total`: Filterbeginn vor Security bis fertige Antwort vor dem Kopieren zum Socket; einschließlich synchroner JWT-/Tenant-/Audit-/MVC-Verarbeitung und Serialisierung. Warteschlangen vor dem Filter und die tatsächliche Socketübertragung sind nicht enthalten.
- `jwt-decode`: der bestehende JwtDecoder wird unverändert delegiert, einschließlich identischer Fehler. Keine andere Validierung, kein Tokenlogging und keine Berechtigungsänderung.
- `tenant-initialize`: bestehende Tenantinitialisierung, unverändert aufgerufen.
- `audit-register`: bestehendes Audit-UPSERT einschließlich seiner Transaktionsgrenze, unverändert aufgerufen.
- `mvc`: Handlerinterceptor von preHandle bis afterCompletion, einschließlich der MVC-Antwortverarbeitung. Der zusätzliche `controller`-Wert der Diagnoseendpunkte liegt darin und wird nicht dazuaddiert.
- `connection-acquire`, `jdbc-execute`, `jdbc-commit`/rollback: aggregiert über den ganzen markierten Request, einschließlich Audit vor dem Test-Service. SQL-Zeit liegt in Audit/MVC und ist kein zusätzlicher addierbarer Zeitblock. Batches zählen weiterhin als Treiberausführung.

Bei früh bereits festgeschriebenen Fehlerantworten (insbesondere 401 via sendError) können die Messheader fehlen. Die anonyme Transportzeit wird dennoch clientseitig gemessen; fehlende Serverphasen werden nicht als null Millisekunden dargestellt. Asynchrone Arbeit nach Rückkehr gehört nicht zum synchronen Messumfang. Der Threadkontext wird bei Erfolg und Ausnahme bereinigt.

## Browsermessung / Interpretation

Jeder logische Aufruf erhält eine eigene Messung: AUTH/READ/SAVE und die getrennten LIST-, SCHEMA- und ACTIVE-Reloads. Gespeichert werden HTTP-Zeit, Tokenwartezeit, maximal beobachtete Versuchsanzahl, Antwortstatus, verfügbare Serverphasen sowie DNS-/Connect-/TLS-/TTFB-Werte und Protokoll aus Resource Timing. `viaCloudflare` bedeutet ausschließlich, dass die konkrete Browserantwort einen cf-ray-Header enthielt. Kein Rückschluss aus einem separaten DNS-Test auf die Browserverbindung.

Bei automatischen Axios-Wiederholungen umfasst die Clientzeit alle Versuche; der Serverheader gehört zum letzten Versuch. Die Versuchsanzahl und kumulierte Tokenwartezeit machen solche Fälle erkennbar. Resource-Timing-Werte fehlen, falls der Browser keinen eindeutig passenden Eintrag bereitstellt. Eine leere Protokollangabe wird als unbekannt behandelt.

Die aufklappbare Phasentabelle zeigt neben beiden Vergleichsläufen:

- Gesamte Serverzeit gegenüber Client-HTTP-Zeit.
- JWT/Tenant/Audit/MVC und darin enthaltene JDBC-/Commitarbeit.
- Server-Rest außerhalb der getrennten JWT-, Tenant-, Audit- und MVC-Spannen.
- „Außerhalb Server“ = Client-HTTP minus Tokenwartezeit minus Serverzeit. Das enthält Netzwerk, Proxy, Clientarbeit, mögliche Wiederholungen und Warteschlangen vor dem Filter; es ist **keine reine Netzwerklatenz**.

Mediane einzelner Phasen dürfen nicht als exakt additive Zerlegung des Gesamtmedians behandelt werden. Auch sieben Werte liefern keinen belastbaren P95 oder Lastnachweis. TEST und PROD auf demselben Proxmox-Host können verschiedene VM-/Container-/DB-/Browserpfade verwenden. Diese Messung unterscheidet die Anteile, ohne eine Ursache vorwegzunehmen.

## Historie / Vergleich

Neues Format `KC_ADMIN_PERF_V2`, maximal 64 gespeicherte Messpunkte und 500.000 UTF-8-Bytes pro Bericht. Das passt in die bestehende Textspalte; keine Migration. V1-Berichte bleiben lesbar. Ein fehlender Backendabschnitt bei TRANSPORT wird als null gespeichert, nicht als gemessene Nullzeit. Das Frontend zeigt V1-Details weiterhin und weist darauf hin, dass alte Läufe keine neuen HTTP-Phasen enthalten.

Für die Ursachenanalyse bitte neue Läufe derselben Version auf DEV, TEST und PROD erzeugen und vergleichen. Bisherige Daten werden nicht geändert. Die Erweiterung selbst startet keinen PROD-Schreibtest.
