# KanuControl 2.11.1 – vollständiger Release-Stand

14.12.2026. Enthält sämtliche offenen KC-Produktänderungen, Tests und Dokumentationsänderungen seit dem vorhandenen Arbeitsstand sowie die Performancebefunde und den bereits veröffentlichten Cloudflare-Worker. Versionen in package.json, package-lock.json (beide Projektfelder) und pom.xml gemeinsam2.11.1. PERF-001 im KC-Hauptrepository separat als `d1b0971` committed. Frühere Hashes in historischen Diagnoseberichten beziehen sich auf die isolierte Diagnosearbeitskopie.

## Prüfung

- Backendvollauf:1879 Fälle in259 Suiten. Zunächst0 Assertionfehler,1 Laufzeitfehler durch fest vorausgesetztes temporäres PDF-Ausgabeverzeichnis;33 bedingt übersprungene Tests.
- PDF-Test auf JUnit-TempDir umgestellt, beide Fälle erneut erfolgreich; anschließendes Maven verify einschließlich Paketierung erfolgreich. Zusammengeführte finale Ergebnisse:1846 erfolgreiche Tests,0 verbleibende Fehler,33 übersprungen. Kein unveränderter zweiter Gesamtlauf behauptet.
- Übersprungen:32 spezielle PostgreSQL-Fälle ohne deren separat einzurichtende Umgebungsvariablen sowie1 opt-in lokaler Performancemessfall. Einzelheiten in `followup-evidence/release-2.11.1-tests.json`.
- Alle12 lokalen KJFP-/ADMIN-Browserszenarien erfolgreich, einschließlich Historie, Diagnose und Programmentwurf. Zusätzlich7 Vermietungs-Browsersuiten (Umsatz, Cache, Header, Zeitraum, Mietpreis, Abrechnungsfilter, Mailtext),6 Verbrauchspreistests und41 Workerfälle erfolgreich.
- Frontendbuilds für TEST und PROD erfolgreich. Java21, Node22, Maven offline mit explizitem ByteBuddy-Agent; alle Browserprüfungen gegen lokale API-Fixtures. Keine produktiven Testdatenaktionen durch die Releaseprüfung.
- Failsafe meldet keine zusätzlichen IT-Namensmuster; kein JaCoCo-Coverageergebnis wegen fehlender Ausführungsdatei behauptet.

Buildbelege lokal im Arbeitsbereich unter `/Users/chris/Documents/ChatGPT/KanuControl/releases/2.11.1/`. Maschinenlesbare Ergebnis-/Prüfsummenzusammenfassung im Repository unter `followup-evidence/release-2.11.1-tests.json`.

## Reproduktion

Backend aus kanucontrolServer: JAVA_HOME auf JDK21 setzen; `mvn -o -DargLine=-javaagent:<lokales-maven-repository>/net/bytebuddy/byte-buddy-agent/1.17.8/byte-buddy-agent-1.17.8.jar verify`.
Frontend aus kanucontrolClient: `npm run build -- --mode production`; entsprechend `--mode test`. KJFP: `PLAYWRIGHT_MODULE=@playwright/test npm run test:kjfp`, mit installiertem Chrome. Zusätzliche Tests gemäß den jeweiligen README-Dateien unter tests/. Worker: `node scripts/performance/cloudflare/check.mjs` aus Repositorywurzel.

## Bereitstellung

Dieser Releaseauftrag committtet und pusht den Quellstand und den Tag; er führt kein neues TEST-/PROD-Deployment aus. Laufende KC-Frontends/Backends bleiben2.11.0. Worker88e9bf7b ist bereits separat veröffentlicht. Bei späterer Bereitstellung Client und Server gemeinsam aktualisieren. Gegenüber Git-Release2.8.0 sind additive Migrationen für Umsatzüberwachung, erlassene Verbrauchskosten und Performancehistorie enthalten;2.11.1 selbst ergänzt keine weitere Migration.
