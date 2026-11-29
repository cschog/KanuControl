# Einheitliche Anwendungsdialoge

Alle im Frontend gefundenen nativen `alert`-, `confirm`- und `prompt`-Aufrufe wurden auf MUI umgestellt. Die Anzeige verwendet den vorhandenen `BaseDialog` und das Anwendungstheme. Bestätigungen sind asynchron; die fachliche Aktion beginnt erst nach einer positiven Antwort.

## Gefundene Stellen

| Bereich | Dialog |
|---|---|
| KJFP-Verwaltung | Beitragsstruktur löschen, Beitragsregel löschen, Namen einer Kopie eingeben |
| Administration | KiK-Zuschlag löschen, Fördersatz löschen, Hinweis nach gestartetem PLZ-Import |
| Vermietungsverwaltung | Rabatt löschen, Zählerstand löschen |
| Veranstaltungsbearbeitung | Ungespeicherte Änderungen bei interner Navigation, Verlassen der Maske und Abbrechen der Neuanlage verwerfen |
| Dokumente | Ungespeicherte Belegdrehungen verwerfen |
| Zentrale Fehlernavigation | Bearbeitung vor Fehlernavigation, Rückkehr oder Aktivierung einer Veranstaltung verlassen |

Die Auswahl einer anderen aktiven Veranstaltung verwendet bereits einen eigenen MUI-Dialog mit zusätzlichem Veranstaltungskontext.

## Wiederverwendung

`core/components/common/applicationDialogs.tsx` bietet:

- `await confirmDialog(message, options)`: `true` nach Bestätigung, sonst `false`.
- `await promptDialog(message, defaultValue, options)`: Eingabe oder `null` bei Abbruch.
- `await alertDialog(message, options)`: Hinweis mit Bestätigung.

Die Optionen erlauben Titel, Aktionsbeschriftung und eine rote Kennzeichnung destruktiver Aktionen. `ApplicationDialogView` verwendet `BaseDialog`, einschließlich dessen mobiler Darstellung. Dialoge werden nacheinander angezeigt. Eine bereits erledigte Anfrage kann durch wiederholte Klicks keine nachfolgende Anfrage bestätigen.

Interne Navigationsprüfungen setzen die ursprüngliche Aktion nach positiver Bestätigung fort. Eine bereits bestätigte Navigation erzeugt keine zweite Verwerfungsabfrage. Abbrechen und Escape verändern keine fachlichen Daten; Kopiername und mehrzeilige Hinweise bleiben erhalten.

## Browsergrenze

Beim tatsächlichen Schließen oder Neuladen eines Tabs bleibt der vorhandene `beforeunload`-Schutz aktiv. Diese Sicherheitsabfrage wird vom Browser vorgegeben und kann nicht durch einen asynchronen MUI-Dialog ersetzt werden. Sie ist von den nun vollständig umgestellten Anwendungsdialogen zu unterscheiden.

## Featurebase

Der schwebende Feedback-/Roadmap-Knopf und seine Featurebase-Komponente wurden entfernt. Im aktiven Anwendungscode sind keine Featurebase-Verlinkungen mehr vorhanden.

## Prüfstand

TypeScript, Produktionsbuild, ESLint aller geänderten Quelldateien und `git diff --check` sind erfolgreich. Die bestehenden Browserprüfungen für Programmentwurf, Veranstaltungskopie, Belegdrehung, Simulation und mobile Layouts sind erfolgreich. Die erweiterten MKV-Prüfungen bestehen bei 375, 768 und 1280 Pixeln: Löschung bestätigen/abbrechen mit Prüfung der Anfragezahl, Kopiername abbrechen/übernehmen per Enter, interne Navigation abbrechen/verwerfen, Rückkehr aus einer Bearbeitung und PLZ-Erfolgshinweis. Unerwartete native Anwendungsdialoge werden dabei als Testfehler gewertet; tatsächliche `beforeunload`-Ereignisse bleiben erlaubt. Die Löschdialoge wurden auch visuell geprüft.

Umgesetzt im lokalen Dev-Verzeichnis; kein Deployment nach TEST oder PROD ausgeführt.
