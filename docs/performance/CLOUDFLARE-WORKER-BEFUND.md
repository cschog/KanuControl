# Cloudflare-Prüfung 14.12.2026

Dashboard nach manueller Anmeldung ausschließlich lesend geprüft. Workers Routes: genau eine Route `kc.kanucontrol.de/*` → `kc-maintenance`. Keine TEST-Route. Aktive Worker-Version in Quick Edit: `cde205eb`. Keine Änderung gespeichert/deployt. Rules Overview: keine Redirect-, URL-Rewrite-, Configuration-, Origin-, Request-/Response-Header-, Cache-, Cache-Response-, Compression- oder Trace-Regeln. Dies ist keine vollständige Prüfung aller Security-/Legacy-Page-Regeln.

Der sichtbare aktive Worker-Code erwartet vor jedem Request zunächst `fetch("https://zwergpiraten.net/kc/status.json", {cf:{cacheTtl:0,cacheEverything:false},headers:{"Cache-Control":"no-cache"}})` und `response.json()`. Erst anschließend gibt er bei maintenance=false den ursprünglichen Request weiter. Bei maintenance=true lässt er /api/, /realms/, /resources/ ebenfalls unverändert weiterlaufen; alle übrigen Pfade werden mit302 auf die Wartungsseite umgeleitet. Statusfehler werden gefangen und es wird weitergeleitet (bestehendes Verhalten). Kein explizites Timeout im sichtbaren Code.

Damit ist ein unnötiger externer serieller Request vor jedem PROD-API-Aufruf nachgewiesen, den TEST nicht hat. Das passt zum gemessenen zusätzlichen Aufwand außerhalb edge-prod. Wie viele ms genau dieser Worker verursacht, ist noch nicht isoliert gemessen; kein Vorher/Nachher-Nachweis.

Vorbereiteter Patch: `scripts/performance/cloudflare/kc-maintenance.js`; normalisierte Abschrift der gelesenen Version unter `kc-maintenance.before.js` (keine bytegenaue Cloudflare-Exportdatei). Nur vorhandene Ausnahmeprüfung für /api/, /realms/, /resources/ vor die Statusabfrage verschoben. Diese Requests werden ohnehin unabhängig vom Wartungsstatus weitergeleitet. Webseiten-/Asset-Wartungsprüfung bleibt unverändert. Kein globaler Worker-Bypass, keine Route-/TLS-/Security-/Authänderung.

Prüfung: `node scripts/performance/cloudflare/check.mjs`: 23 Fälle erfolgreich, darunter Wartung an/aus, Request/Responseidentität einschließlich unverändertem POST-Request, Pfadgrenzen, Redirect und Statusausfall. Lokale Stubtests; keine reale Worker-Neubereitstellung und keine gemessene Verbesserung.

Empfehlung: diesen kleinen Patch nach Freigabe auf PROD bereitstellen, dann denselben ADMIN-Lauf wiederholen und über Nginx korrelieren. Erwartete Einsparung mehrere zehn ms je API-Anfrage ist eine Schätzung auf Basis des bisher beobachteten öffentlichen Pfadunterschieds. Bestehende Version cde205eb als Rollback verfügbar halten. Falls Ziel weiter ein direkter authentifizierter Browservergleich ist: lokale Zuordnung separat vorbereiten, nicht die globalen Cloudflare-DNS-/Proxy-/Security-Einstellungen verändern.

## Gewünschte Variante: Prüfung nur beim KC-Start

Auf Benutzerwunsch auf vollständige HTML-Navigation begrenzt: Öffnen, Neuladen und direktes Aufrufen eines Deep Links. GET/HEAD mit Sec-Fetch-Dest document/iframe/frame oder Sec-Fetch-Mode navigate; bei fehlenden Fetch-Metadaten HTML-Accept als Fallback. Bestehende API-/Keycloakausnahmen werden stets zuerst geprüft. JavaScript/CSS, Serviceworker, Fetch/XHR und Schreibaufrufe lösen keine Statusabfrage aus. Keine Session-Cookies oder neue Speicherung nötig. Interne SPA-Navigation prüft nicht erneut; eine geöffnete Sitzung bemerkt neu aktivierte Wartung erst beim nächsten vollständigen Dokumentladen. Bestehender Fail-open bei Statusausfall unverändert.

Lokale Stubtests erweitert: 41 Fälle erfolgreich. Änderung vorbereitet, noch nicht in Cloudflare veröffentlicht. Dafür steht ausschließlich der geprüfte Worker-Code zur Änderung an; alte aktive Version cde205eb bleibt Rückfallstand. Anschließend ADMIN-Vergleich wiederholen und Kennungen mit Nginx korrelieren. Tatsächliche Verbesserung bisher nicht gemessen.

## Veröffentlichung nach ausdrücklicher Freigabe

Am 14.12.2026 nach Benutzerauftrag „ja bitte veröffentlichen“ über Cloudflare Quick Edit veröffentlicht. Neue aktive Version **88e9bf7b**, vorher cde205eb. Editorinhalt nach Einsetzen vollständig über die Oberfläche zurückgelesen und identisch zum eingesetzten Entwurf bestätigt. Dashboard zeigt 88e9bf7b (Active) Latest und deaktivierten Deploy-Button nach erfolgreicher Veröffentlichung. Keine Route-/DNS-/TLS-/Security-Einstellungen verändert.

Die API-Vorschau protokolliert nur „API/Keycloak wird durchgelassen“, keine externe Statusabfrage für diese Invocation. Öffentliche IPv6-/Cloudflare-Prüfung mit aktiver TLS-Validierung: API401, HTML-Dokumentnavigation200, registerSW.js200. 41 lokale Workerfälle erneut erfolgreich. Wartung wurde nicht auf PROD eingeschaltet; Redirectpfad bei maintenance=true ausschließlich lokal mit Stubs geprüft. Öffentliche Einzelanfragen sind Funktionsprüfungen, keine belastbare Vergleichsmessung. Live-Beleg: `followup-evidence/worker-88e9bf7b-public-check.json`.

Für den tatsächlichen Performanceeffekt jetzt denselben ADMIN-Schreibvergleich auf der markierten PROD-Kopie erneut ausführen und mit dem vorherigen Lauf vergleichen. Backend-/Frontendversion bleibt2.11.0, da nur der separate Cloudflare-Worker verändert wurde.
