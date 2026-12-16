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

## Doppelte API-Fehlermeldungen (16.12.2026)

Der Axios-Response-Interceptor hat bei jedem fehlgeschlagenen Schreibzugriff das Ereignis `kc-save-error` ausgelöst. `GlobalFormFeedback` zeigte dadurch zusätzlich zum Fehlerdialog oder Fehlerhinweis der aufrufenden Maske eine separat zu schließende Snackbar an. Dieser globale API-Meldeweg wurde entfernt. Die API weist Fehler weiterhin unverändert an den Aufrufer zurück; fachliche Fehlerdialoge, lokale Hinweise und globale Pflichtfeldvalidierung bleiben erhalten. Die Korrektur gilt für alle Bereiche, die diesen API-Client verwenden.

Direkt im maßgeblichen Repository umgesetzt; kein Deployment. Rücknahme durch Wiederherstellen des Ereignisversands in `apiClient.ts` und des zugehörigen Listeners in `FormFeedback.tsx` möglich.

Prüfnachweis: `npm run build` (TypeScript und Produktionsbuild) erfolgreich; vorhandener Hinweis auf Bundlegrößen über 500 kB. ESLint der beiden geänderten Produktivdateien und `git diff --check` erfolgreich. Die bestehende MKV-Browserprüfung wurde um `GlobalFormFeedback`, die einmalige Anzeige eines API-Speicherfehlers, vollständiges Schließen mit einmaligem OK, Löschfehler ohne zusätzliche Snackbar und weiterhin funktionierende Pflichtfeldhinweise ergänzt. Keine Prüfung auf TEST oder PROD; kein vollständiger Durchlauf aller Fachmasken.

Erweiterte Browserprüfung mit Chromium bei 375, 768 und 1280 Pixeln vollständig erfolgreich. Fehlerdialog bei 1280 Pixeln anhand des Screenshots visuell geprüft: eine Meldung, keine obere Snackbar.


## Sicherheitsabfragen bei Löschaktionen (16.12.2026)

Vorgabe: Das Löschen fachlicher Objekte und das Entfernen bestehender Zuordnungen
muss eine ausdrückliche Sicherheitsabfrage auslösen. Abbrechen, Escape und das
Schließen der Abfrage dürfen keinen Löschzugriff ausführen.

Bestehende Bestätigungen unter anderem für Veranstaltungen, Personen einschließlich
Sammellöschung, Vereine, Beitragsstrukturen und Regeln, Unterkunftsarten,
Verpflegungsmodelle, Fördersätze, KiK-Zuschläge, Finanzgruppen, Belege,
Buchungspositionen, Dokumente, Reisekosten, Mieter, Veranstalter, Sperrzeiten,
Rabatte, Zählerstände und Programm-PDFs wurden im Quellcode nachvollzogen.
Vermietungsbuchungen besitzen bereits die Abfrage „Buchung dauerhaft löschen?“
in `BuchungActionBar`; sie bleibt erhalten, ohne zusätzliche doppelte Nachfrage.

Fehlende Abfragen ergänzt für Mietobjekte, Mietbereiche, Mietbereichseigenschaften,
Vereinsmitgliedschaften, Teilnehmerzuordnungen und Besatzungsmitglieder. Verwendet
wird der bestehende asynchrone MUI-Dialogdienst. Die Abfragen nennen das betroffene
Objekt beziehungsweise die Person; Teilnehmerzuordnungen nennen Anzahl und
Veranstaltung. Die Lösch-APIs und serverseitigen Löschbedingungen bleiben erhalten.

Browsernachweise: `tests/teilnehmer-layout/check.mjs` prüft Teilnehmerzuordnungen
bei fünf Fensterbreiten; `delete-check.mjs` prüft Abbruch und Bestätigung in den
Ansichten für Mietobjekte, Mietbereiche, Eigenschaften, Mitgliedschaften,
Besatzung und Veranstaltungen. Die API-Antworten werden vollständig simuliert;
keine echten Objekte werden gelöscht. Bestehende weitere Fachmasken wurden nicht
vollständig interaktiv durchlaufen. Kein Deployment nach TEST oder PROD.
Rücknahme durch gezieltes Entfernen der neu ergänzten `confirmDialog`-Aufrufe und
Imports aus den sechs betroffenen Produktivdateien möglich.
