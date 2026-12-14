# Diagnoseversion 2.11.0 – Auslieferung 14.12.2026

Quellcommit: `ac1d078`. TEST und PROD mit passendem Backend und Frontend bereitgestellt und geprüft. DEV-Projekt enthält denselben Quellstand; laufende DEV-Prozesse müssen neu starten.

Backend: 81 Tests, keine Fehler, nichts übersprungen. Alle zwölf KJFP-Browserszenarien erfolgreich, einschließlich erweitertem ADMIN-Vergleich, Historie, Abbruch und Fehlerfällen. TEST- und PROD-Frontendbuild erfolgreich.

Backend-JAR SHA-256: `bab98bad939c63ee77286de372793fb9d3910d2fbff5d07e8a13ab3f9a493f9f`.

TEST: Docker-Neustart erfolgreich; interne OpenAPI enthält neuen geschützten Ping-Endpunkt. PROD: regulärer Deploymentempfänger mit Prüfsumme, Sicherung und Dienststabilitätsprüfung erfolgreich; installierte Prüfsumme stimmt überein. Beide öffentlichen Frontendeinstiege entsprechen bytegleich ihren neuen Builds. Nicht angemeldete Ping-Anfragen liefern weiterhin 401.

PROD-Rollback-JAR: `/opt/kcserver/kcserver.jar.before-20261214-204816`. Frontends wurden vor Ersetzung in sibling dist.before-2.11.0-Zeitstempelverzeichnisse gesichert. Keine neue Datenbankmigration. Keine künstliche PROD-Schreibserie durch das Deployment gestartet.

Messumfang, Grenzen und Reproduktion: [Erweiterte Messung](ERWEITERTE-MESSUNG-2.11.0.md). Neue Phasen benötigen neue Läufe; historische V1-Messungen bleiben lesbar und erhalten keine erfundenen Zusatzwerte.

Belege unter `followup-evidence/`: `release-2.11.0-final-backend.log`, `release-2.11.0-browser.log`, `release-2.11.0-test-frontend.log`, `release-2.11.0-prod-frontend.log`, `release-2.11.0-prod-deployment.log`, `release-2.11.0-public-check.json`.
