# Abschlussbericht / Programm-PDF

Stand: 29. November 2026. Release 2.7.0; kein Deployment nach TEST/PROD.

## Verwendung

Gespeicherte Veranstaltung öffnen → **Abschlussbericht / Programm (PDF)** → **Programm hochladen**. Die Datei wird unabhängig von der Veranstaltungsmaske sofort gespeichert. Upload, Ersetzen und Entfernen sind auch während der Bearbeitung der Veranstaltungsdaten verfügbar. Änderungen an der PDF werden sofort gespeichert, unabhängig von Speichern/Abbrechen der Veranstaltungsdaten. Nach dem Aufklappen scrollt der Bereich ins Blickfeld; reduzierte Bewegung wird berücksichtigt. Eine unverschlüsselte, lesbare PDF mit mindestens einer Seite bis 10 MiB ist erlaubt. Originalbytes bleiben gespeichert; Dateinamen werden von Pfaden/Steuerzeichen bereinigt.

Alle hochgeladenen Seiten werden bei jeder Erzeugung der Abrechnung FM/JEM am Ende angehängt. Formulare im Anhang werden für den Export abgeflacht; Größe und Seitendrehung bleiben erhalten. Der Programmentwurf für die Anmeldung und alle anderen Dokumente bleiben separat. Alte Downloads werden nicht nachträglich geändert. Keine Übernahme bei Veranstaltungskopien. Die Datei ist optional und wird nicht als neue Abrechnungspflicht validiert.

## Ablage und API

Die Tenant-Migration `20261129-01-veranstaltung-programm.xml` erzeugt `veranstaltung_programm` mit Veranstaltungs-ID als Primärschlüssel/Fremdschlüssel, Binärdaten, Dateiname, Größe, Seitenzahl, UUID-Revision und vorhandenen Auditfeldern. `ON DELETE CASCADE` entfernt die Datei beim endgültigen Löschen der Veranstaltung. Kein neuer öffentlicher Dateipfad und keine zusätzliche externe Dateiablage.

Alle Endpunkte unter `/api/veranstaltungen/{id}/programm` verlangen ADMIN oder KJFP und verwenden die vorhandene Mandantenauswahl:

- GET: Metadaten oder leere Antwort bei noch nicht vorhandener Datei; fehlende Veranstaltung: 404.
- PUT multipart: `file`, optional `version`. Ohne Version nur Neuanlage, mit aktueller Version Ersetzen.
- GET `/pdf?version=…`: authentifizierte PDF-Abfrage, inline, ohne Cache. Veraltete Revision: 409.
- DELETE `?version=…`: entfernt nur die angezeigte Revision, bestätigt mit 204.

Upload/Entfernen sperren die Veranstaltungszeile innerhalb einer Transaktion. Parallele Änderungen werden mit 409 zurückgewiesen statt überschrieben. Ein ungültiger Upload ersetzt keine vorhandene Datei. Blob-URLs werden im Client bei Austausch/Verlassen freigegeben. Vorschau nutzt den PDF-Viewer des Browsers; Öffnen/Download stehen zusätzlich bereit.

## Prüfung

- `VeranstaltungProgrammTest`: Originalbytes, Metadaten, leere/ungültige/zu große/verschlüsselte PDFs, Revisionen, fehlende Veranstaltung, echte PDF-Abrechnung einschließlich Formularfelder, Seitenreihenfolge, Seitenformat und Drehung; unveränderte Abrechnung ohne Anhang.
- `VeranstaltungProgrammMigrationTest`: wiederholbare Migration, zwei isolierte Mandantenschemas, Löschkaskade (H2 PostgreSQL-Modus) und Schema-/Leseprüfung mit der unveränderten Hibernate-Namensstrategie aus `JpaMultiTenantConfig`. Die ID ist ausdrücklich auf `veranstaltung_id` gemappt, damit Dev und JUnit dieselbe Spalte verwenden.
- `KjfpHttpSecurityTest`: Upload/Metadaten/Entfernen nur für ADMIN/KJFP; Downloads ohne Anmeldung gesperrt.
- Clientfixture `tests/veranstaltung-programm`: Upload, Serverfehler, 409, Vorschau/Download, MUI-Bestätigungen, Eventwechsel und URL-Freigabe, Nur-Lesen, automatisches Scrollen im Inhaltsbereich, Layout 375/1100 px. Eingebunden in `npm run test:kjfp`.

Der Backend-Neustart ist für Code und Tenant-Migration erforderlich. Keine manuelle SQL-Ausführung gegen TEST/PROD.
