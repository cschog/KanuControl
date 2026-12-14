# Bereitstellung KanuControl 2.10.0 – 14.12.2026

Die Benutzerfreigabe zur PROD-Freischaltung einschließlich echter Schreibtests wurde ausdrücklich erteilt. TEST und PROD wurden mit Frontend und Backend 2.10.0 aktualisiert. Der reguläre DEV-Projektordner enthält denselben Quellstand und dieselben Versions-/Freischaltwerte; ein eventuell laufender DEV-Prozess muss diesen Stand neu laden.

## Bereitgestellter Stand

- Releasevorbereitung: `2f3452f`; tatsächlichen EKC-Quellnamen unterstützen: `a3f4c50`.
- Finales Backend-JAR SHA-256: `c253c6e079f8fa987a57f5787ceec228d98261ef5b57315029ab49906a68d7da`.
- TEST: Host kc-test, JAR `/opt/kanucontrol/kcserver/kcserver.jar`, reguläres Docker-Neustartskript. Finale API nach dem Neustart erreichbar, Profil test, keine KC_PERFORMANCE-Umgebungs-Overrides.
- PROD: Host kcserver-prod (192.168.100.32), JAR `/opt/kcserver/kcserver.jar`, vorhandener Prüfsummen-/Sicherungs-/Startprüfungs-Empfänger. Dienststart und dessen Nachprüfung erfolgreich; installierte JAR-Checksumme entspricht dem finalen Artefakt. Profil prod, keine KC_PERFORMANCE-Umgebungs-Overrides.
- Frontend TEST: `edge-prod:/var/www/kc_client-test/dist`, TEST-Build mit TEST-Keycloakkonfiguration.
- Frontend PROD: `edge-prod:/var/www/kc_client/dist`, Produktionsbuild. Einstieg und Serviceworker wurden nach Bereitstellung der Assets atomar ersetzt. Alte Hash-Assets bleiben für offene Tabs vorhanden.
- Öffentliche Prüfung beider Frontends: Einstieg identisch zum neuen Build und ADMIN-Schaltflächen-Asset tatsächlich ausgeliefert. Nicht angemeldete ADMIN-Anfragen liefern 401.
- Neue Ergebnistabelle auf TEST und in allen fünf PROD-Tenants lesend nachgewiesen. Keine Geschäftsdaten durch diese Prüfung verändert.

DEV-, TEST- und PROD-Profile aktivieren `kc.performance.enabled=true` und `kc.performance.admin-writes-enabled=true`. Schreibtests bleiben auf den festgelegten Tenant und die eindeutig markierte, inaktive Kopie begrenzt. Ein Lauf erfordert weiterhin die ausdrückliche Auswahl in der ADMIN-Oberfläche. Ein Deployment startet keine Schreibserie und erzeugt keine Testkopie automatisch.

## Quelle / noch ausstehender UI-Schritt

Die ausdrücklich benannte PROD-Quelle heißt tatsächlich **2026 Ardeche**, ID **1**, im Tenant `ekc_eschweilerkanuclub`; sie ist nicht die aktive Veranstaltung. Die Einrichtung unterstützt nun sowohl „Ardeche 2026“ als auch „2026 Ardeche“ und Akzentschreibweisen.

Zum Kopieren über die abgesicherte ADMIN-API wird eine angemeldete ADMIN-Sitzung benötigt. Der Browseraufruf öffnete die reguläre PROD-Anmeldeseite; es wurden keine Zugangsdaten aus Dateien gesucht oder ausgegeben. Noch keine Live-Kopie angelegt und keine künstliche Schreibserie auf PROD ausgeführt. Nach Anmeldung: ADMIN → Performance-Vergleich → Quelle auswählen → Testkopie anlegen.

## Sicherungen

- TEST-JAR vor erster Aktualisierung: `/opt/kanucontrol/kcserver/kcserver.jar.before-2.10.0-20261214-195155`.
- PROD-JAR vor erster Aktualisierung: `/opt/kcserver/kcserver.jar.before-20261214-195448` (2.9.9). Die reguläre Rollback-Retention hat diese Sicherung behalten.
- TEST-Frontend: `/var/www/kc_client-test/dist.before-2.10.0-20261214-195227`.
- PROD-Frontend: `/var/www/kc_client/dist.before-2.10.0-20261214-195420`.
- Die additive Migration legt eine neue Historientabelle an. Bei Artefakt-Rollback die Tabelle bestehen lassen; kein automatischer Datenbank-Rollback und keine Löschung gespeicherter Ergebnisse.

## Prüfung

Finales Backend-Paket: 67 Tests, 0 Fehler, 0 übersprungen; einschließlich realer lokaler PostgreSQL-Commit-/Rollback-/Tenant-Prüfungen und zusätzlicher Regression der tatsächlichen Quellnamen. Beide Frontend-Builds und alle zwölf KJFP-Browserszenarien grün. Die Browserregression verwendet lokale Fixtures; keine Aussage über gemessene reale PROD-Speichergeschwindigkeit.

Belege: `followup-evidence/release-2.10.0-final-backend.log`, `release-2.10.0-browser.log`, `release-2.10.0-test-frontend.log`, `release-2.10.0-prod-frontend.log`, `release-2.10.0-test-deployment.log`, `release-2.10.0-prod-final-deployment.log` und `release-2.10.0-public-check.json`.
