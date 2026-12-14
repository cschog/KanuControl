# ADMIN: automatischer Performance-Vergleich

Stand 14.12.2026. Frontend und Backend 2.10.0 sind auf TEST und PROD installiert; der reguläre DEV-Quellstand ist aktualisiert. Keine Live-Testkopie wurde bisher angelegt. [Bereitstellungsnachweis](RELEASE-2.10.0.md).

## Bedienung

1. Als ADMIN den EKC-Mandanten öffnen: **ADMIN → Performance-Vergleich**.
2. Einmalig **Ardeche 2026** (auch Akzentschreibweisen werden erkannt) als Quelle auswählen und **Testkopie anlegen**. Das erzeugt eine inaktive, markierte Kopie. Wiederholtes Einrichten liefert dieselbe Kopie zurück.
3. **Echte Speichertests einschließen** aktivieren und die Änderungen an dieser Testkopie bestätigen. Ohne diese Auswahl läuft nur der lesende Vergleich.
4. **Vergleich starten**. Ab hier läuft der Test ohne manuelle Eingriffe: Ausgangszustand vorbereiten, Lesen, unverändert speichern, Name ändern, Programmentwurf ändern. Je Fall eine Aufwärmung, dann drei gewertete Messungen, nacheinander.
5. Der Lauf wird automatisch in der Datenbank gespeichert. In **Gespeicherte Messläufe** einen früheren Lauf auswählen, um die Mediane gegenüberzustellen. Ergebnisse aus einer anderen Umgebung über **Ergebnis herunterladen / Vergleichsdatei laden** vergleichen.

**Nach diesem Vorgang beenden** stoppt nach der laufenden Anfrage; die Teilmessungen werden mit STOPPED gespeichert. Bei einem Fehler endet die Serie und speichert vorhandene gewertete Messungen mit ERROR. COMPLETE kennzeichnet einen vollständig durchgelaufenen Test. Bei einem Speicher-/Netzfehler wird die fehlende Bestätigung angezeigt; die sichtbaren Ergebnisse lassen sich weiterhin herunterladen. Beim Schließen/Absturz des Browsers vor Abschluss ist die abschließende Übertragung nicht garantiert; die Seite warnt beim Verlassen eines laufenden Tests.

## Reproduzierbarkeit

Vor jedem Schreibvergleich werden ausschließlich Name und Programmentwurf der Testkopie auf dieselben Werte gesetzt: `[PERF-TEST] Ardeche 2026 A`, `Performance-Test`, `<p>PERF A</p>`. Dieses Vorbereitungsupdate liegt außerhalb der gewerteten Messungen. NAME und DRAFT wechseln danach jeweils zwischen gleich langen A/B-Werten; warm-up plus drei Messungen führen bei vollständigem Lauf wieder zum Ausgangswert. Ein erneut gestarteter Lauf setzt den Ausgangszustand auch nach einem Fehler wieder fest.

Ein kompletter Lauf verwendet einen lesenden Fall sowie drei Schreibfälle. Es entstehen insgesamt 13 tatsächliche Updates der Testkopie (Vorbereitung plus je vier Aufrufe für drei Schreibfälle), einschließlich echter Commits. Nach jedem Speicheraufruf werden die drei expliziten Listen-/Kontext-GETs wie im KJFP-Speicherablauf ausgeführt. Es gibt keine parallele Lastgenerierung oder beliebig konfigurierbare Schleifenanzahl.

Vergleichbar sind definierte Abläufe; identische Zeitwerte sind nicht zu erwarten. Datenmenge, Anzahl der Mitarbeiter, Versionen, Browser-/Netzwerkpfad und momentane Systemlast beeinflussen die Ergebnisse. Die Testkopie muss je Umgebung aus dem entsprechenden Datenstand eingerichtet werden. Daten werden nicht automatisch zwischen DEV, TEST und PROD übertragen. Die Mitarbeiterzahl der Quelle wird beim Kopieren übernommen und in den Ergebnissen ausgewiesen; es wird nicht automatisch eine andere Teamgröße erzeugt.

## Was wird gemessen?

- Client-Gesamtzeit je Fall: ADMIN-Anfrage plus nachfolgende explizite GET-Reloads.
- Client-HTTP-Zeit der ADMIN-Anfrage, einschließlich Axios-/Tokenverarbeitung; keine reine Netzwerklatenz.
- Backend- und Transaktionszeit; beim Lesefall zusätzlich SELECT-1-Dauer.
- Beim Speichern: derselbe KJFP-Update-Service wie im normalen Formular, einschließlich echter Transaktion/Commit. Der ADMIN-Aufruf enthält zusätzlich das Ermitteln/Prüfen und Sperren der Testkopie. Seine SQL-Zahlen sind daher nicht identisch mit einem gewöhnlichen PUT.
- JDBC-Ausführungszahl, -Summenzeit, langsamste Ausführung je Fingerabdruck, Commitzeit und Serviceabschnitte, falls die vorhandene Backend-Diagnose aktiviert ist. Fehlende SQL-Zeiten bleiben null/„–“, sie werden nicht als gemessene Nullzeiten ausgegeben.
- Größe der JSON-Diagnoseantwort, nicht die fachliche Veranstaltungs-Payload oder komprimierte Netzwerkbytes.

Tabellarisch werden Mediane und Messungszahl gezeigt; die gespeicherte JSON-Datei enthält die Einzelwerte. Drei Messungen eignen sich als wiederholbarer Kurzvergleich, nicht für belastbare P95-/Lasttestaussagen. Der ADMIN-Test misst keine vollständige Formularvalidierung, Editorverarbeitung oder Paint-/Bedienbarkeitsdauer der normalen Veranstaltungsansicht. Dafür bleibt die zuvor vorbereitete Messung regulärer Speichervorgänge zuständig.

## Schutz der Quelle und Tenant-Isolation

- Alle Endpunkte `/api/admin/performance/**` benötigen ADMIN, einschließlich Historie und lesender Probe.
- Schreibtest und Kopiereinrichtung sind auf ausdrücklichen Benutzerwunsch in DEV, TEST und PROD freigeschaltet und zusätzlich auf den konfigurierten EKC-Tenant begrenzt. Die APIs akzeptieren für Schreibmessungen keine frei wählbare Veranstaltungs-ID.
- Nur die eindeutig persistiert markierte, KJFP-aktive und als Veranstaltung inaktive Testkopie darf geändert werden. Name und Beschreibung enthalten eine feste Testmarkierung. Mehrere markierte Kopien oder eine aktivierte/unmarkierte Kopie blockieren Schreibtests.
- Ein transaktionaler PostgreSQL-Advisory-Lock verhindert sich überschneidende Einrichtung/Testschritte auch über mehrere Backendprozesse. Vor dem Update wird die Kopie zusätzlich unter Zeilensperre neu gelesen.
- Das Anlegen ist eine eigene atomare Transaktion. Kopiert werden skalare Veranstaltungsfelder, Programmentwurf, unabhängige Planung, neue VK-Finanzgruppe sowie neue Zuordnungen zur Hauptleitung und zu bestehenden Mitarbeitern. Personen werden referenziert; Zahlungen, Nachweise, Abrechnungen, Dokumentdateien und Reisekosten werden nicht kopiert. Die Beschreibung der Testkopie trägt die persistente Markierung und die Quell-ID.
- Der Kopierpfad setzt zu keinem Zeitpunkt die bisher aktive Veranstaltung um. Die Quelle wird nicht gespeichert oder verändert. Bei einem Fehler werden alle neuen Kopierdatensätze zurückgerollt.
- Der Test ändert Name/Programmentwurf der Kopie ausdrücklich. Er versucht nicht, eine reale Veranstaltung vorübergehend zu verändern und anschließend „zurückzusetzen“.
- Historien liegen in einer eigenen Tabelle `performance_comparison_run` je Tenant-Schema. Serverseitig erzeugte Umgebungs-/Versions-/Tenant-Metadaten werden gespeichert. Wechsel des Tenants während des Laufs wird beim Speichern der Ergebnisse abgewiesen. SQL-Texte, Bindwerte und fachliche Inhalte werden nicht in die Ergebnisdatei aufgenommen. Die POST-Nutzdaten zur Ergebnisspeicherung sind größen-/anzahlbeschränkt und validiert; Browserzeiten sind clientgemeldete Messungen, kein manipulationssicherer Benchmarknachweis.

## Freischaltung / Deployment

Zusätzlich zur neuen Oberfläche/API ist die Tenant-Migration `20261214-01-performance-comparison.xml` erforderlich. Sie legt ausschließlich die neue Ergebnistabelle samt Zeitindex an; bestehende Geschäftstabellen werden nicht verändert. Historien werden nicht automatisch gelöscht. Normale Datenbanksicherungen sollten die neue Tenant-Tabelle einschließen.

```text
KC_PERFORMANCE_ADMIN_WRITES_ENABLED=true
KC_PERFORMANCE_FIXTURE_TENANT=ekc_eschweilerkanuclub
```

Für SQL-/Commitdetails zusätzlich `KC_PERFORMANCE_ENABLED=true` mit Profil dev/test/prod. Der ADMIN-Test benötigt für Browserzeiten und Historie weder VITE-KC-PERFORMANCE-Flag noch ein Nginx-Timingformat. Die frühere passive Messung regulärer Nutzer-Speichervorgänge ist davon unabhängig.

Die Kopie wird erst nach Deployment durch den ausdrücklich ausgelösten Einrichtungsaufruf angelegt, nicht bei Migration, App-Start oder Öffnen der Seite. Noch keine Einrichtung oder künstliche Schreibserie auf einer Live-Umgebung erfolgt. Die spätere ausdrückliche Benutzerfreigabe zur PROD-Freischaltung einschließlich Schreibtests ersetzte die ursprüngliche Vorgabe, PROD unverändert zu lassen.

## Validierung

- Abschließender gezielter Backendlauf: **67 Tests, 0 Fehler, 0 übersprungen**, einschließlich bestehender PERF-001-/KJFP-/Tenant-Regressionen.
- Reale lokale PostgreSQL-Integration: atomare, wiederholt aufrufbare Kopie; Quelle/aktive Veranstaltung unverändert; echte Updates mit jeweils einem Commit; feste Ausgangswerte nach wiederholter Vorbereitung; Rollback durch realen Datenbank-Constraintfehler; Featureflag und andere Tenants sperren Schreiben; Ergebnisse nach erneutem Lesen vorhanden und gegenüber einem zweiten Tenant unsichtbar.
- Methodensicherheit: alle acht ADMIN-Endpunkte sperren KJFP-/Vermietungs-/User-/Integrationsrollen.
- Browser-Fixtures: automatischer Ablauf, Vorbereitung, drei gewertete Werte je Fall, ausdrückliche Schreibfreigabe, Historie nach Seitenreload, Vergleichsimport/-export, kontrollierter Abbruch sowie persistierte ERROR-Teilmessungen; Desktop und 375px. Zusätzlich der gesamte vorhandene KJFP-Browserlauf.
- Produktionsbuild mit TypeScript erfolgreich; bestehende Chunkgrößenwarnung bleibt.

Belege unter `followup-evidence/admin-final-backend.log`, `admin-final-browser.log`, `admin-final-build.log`. Keine aus Fixtures erzeugten Zeiten werden als PROD-Messwerte ausgegeben.
