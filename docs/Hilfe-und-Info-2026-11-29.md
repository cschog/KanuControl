# Prüfung von README, Hilfe und Info am 29.11.2026

## Umfang

Geprüft und aktualisiert wurden README sowie alle neun in `InfoDialog.tsx` hinterlegten Hilfeseiten: Hilfeübersicht, KJFP, Vermietung, Fahrten, Homepage-Anbindung, Was ist neu, Datenschutz, Impressum und Über KanuControl. Ergänzend wurden die technische Versionsdokumentation und die Beschreibung der KJFP-Prüfungen aktualisiert.

## Inhaltliche Änderungen

- Stand 2.2.2 / 13.11.2026 in aktuellen Hilfeseiten auf die Basisversion 2.6.1 und Dokumentationsstand 29.11.2026 angehoben. Die neueren, noch nicht bereitgestellten Bedienänderungen stehen ausdrücklich als Entwicklungsstand in den aktuellen Hinweisen. Historische Release-Dateien und frühere Testergebnisse bleiben unverändert.
- KJFP: Menügruppen, suchbare aktive Veranstaltung, gemeinsame Auswahl des Mandanten, Info-Symbol, Namensaktualisierung, Unterscheidung Aktiv-Kennzeichnung/Datenstatus, Fehlernavigation mit Rückkehr, Archivierung und sichere Löschung von Beitragsstrukturen ergänzt.
- Die KJFP-Verwaltung mit ihren drei Reitern von den eigenen Seiten für Fördersätze, KiK und Fahrkosten-Konfiguration getrennt beschrieben.
- Gemeinsame MUI-Bestätigungen und Eingaben sowie die technische beforeunload-Ausnahme erläutert. Externe Feedbackverlinkung durch Kontakt zur Vereinsadministration bzw. zum Impressum ersetzt.
- Vermietungsanleitung um die Dialogbedienung und fehlende Inhaltsverzeichnis-Verweise auf bereits vorhandene Abschnitte ergänzt. Fahrtenanleitung hinsichtlich des tatsächlich sichtbaren Kopfkontextes präzisiert.
- Homepage-Anbindung auf das tatsächlich vorhandene ZIP-Paket 0.1.19 bezogen. Dessen Manifest wurde geprüft. Der Quellordner nennt weiterhin 0.1.18; die tatsächlich installierte WordPress-Version ist nicht aus dem Repository ableitbar. Beschriebenen Bereinigungsablauf der WordPress-Warteschlange um die Ausnahmen für unklare/offene Vorgänge präzisiert.
- README um Bedienänderungen, Hilfeverweise, Entwicklungsprofil, Worktree-/Portprüfung und aktuellen Paketstand ergänzt. Die Einschränkung des Versionsskripts bei vorhandenem package-lock.json in der Versionsdokumentation ausdrücklich beschrieben.

## Datenschutz und Impressum

Die vorhandenen Kontakt- und Adressangaben aus Impressum und Betreiberunterlagen wurden beibehalten, nicht extern bestätigt oder durch erfundene Angaben ergänzt. Fachlich verantwortliche Organisation und technischer Betrieb werden getrennt erläutert.

Die technische Beschreibung wurde am Code geprüft: Keycloak und Rollen, Mandantenschemas, öffentliche Mieternamen im Homepagekalender, Mail-/Dokumentversand, Browservorgaben, PWA-Dateien, Archivierung sowie das extern von i.ibb.co geladene Logo. Die Featurebase-Verlinkung ist im Entwicklungsstand entfernt.

Als rechtliche Referenzen wurden § 5 DDG sowie die Informationen der Sächsischen Datenschutz- und Transparenzbeauftragten zu Informationspflichten und Betroffenenrechten herangezogen. Diese Seiten sind in den betreffenden Hilfetexten verlinkt. Die konkreten Rechtsgrundlagen, Empfänger, Speicherfristen und gegebenenfalls ein Datenschutzbeauftragter müssen für die tatsächlich betriebene Installation bestimmt werden; sie wurden nicht aus dem Quellcode erfunden. AVV-/TOM-Vorlagen und vorhandene rechtliche PDFs wurden nicht verändert.

## Nachweise

- 116 interne Links und Überschriftsanker aus README und den neun Hilfeseiten erfolgreich geprüft.
- Echtes Hilfemenü und echter Markdown-Renderer: alle neun Seiten bei 375 und 1280 Pixeln geladen; passende Inhalte, Dokumentationsstände und fehlende Ladefehler geprüft.
- Navigation zwischen Hilfeseiten einschließlich direktem Sprung zu „Fehler beheben und zurückkehren“ erfolgreich.
- Kein horizontaler Überlauf; Bildschirmabbilder der Hilfe wurden zusätzlich visuell geprüft.
- Frontend-Produktionsbuild und `git diff --check` erfolgreich. Die erzeugten Info-Dateien stimmen mit den aktualisierten Quellen überein.
- Wiederholbare Prüfung unter `kanucontrolClient/tests/hilfe-info/`, eingebunden in den gemeinsamen KJFP-Testlauf.

Umgesetzt in der lokalen Dev-Arbeitskopie. Kein Deployment nach TEST oder PROD und keine rechtliche Vollständigkeitszusage für eine fremde oder nicht vollständig dokumentierte Installation.
