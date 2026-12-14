# Hilfe und Bedienungsanleitungen

**Dokumentationsstand: 14. Dezember 2026 · Version: KanuControl 2.11.1**

Die Hilfe beschreibt die Funktionen und Bedienverbesserungen von Release 2.11.1. Welche Fassung in DEV, TEST oder PROD läuft, hängt von der jeweiligen Bereitstellung ab.

Wähle die Anleitung für den Bereich, in dem du arbeiten möchtest. Die Module haben eigene Abläufe und einen eigenen Arbeitskontext.

## KJFP

[Bedienungsanleitung KJFP öffnen](/info/bedienungsanleitung-kjfp.md)

Für Vereine, Personen, Veranstaltungen mit Programmentwurf und Planungskopie, Teilnehmer, Förderung, Simulation, Planung, Beiträge, Abrechnung, Fahrkosten, Konten, Finanzausgleich und Dokumente.

## Vermietung

[Bedienungsanleitung Vermietung öffnen](/info/bedienungsanleitung-vermietung.md)

Für Mieter, Mietobjekte und Mietbereiche, Buchungen, Mietpreise, Rabatte, Verbrauchskosten, Anzahlung, Kaution, Sperrzeiten, Homepage-Anbindung sowie Airbnb-Kalenderexport und -import.

## Fahrten

[Bedienungsanleitung Fahrten öffnen](/info/bedienungsanleitung-fahrten.md)

Für gemeinsame Personen und Aktionen, Fahrten auf Flüssen, Kanus, Lizenzen, Besatzungen und die Kilometer-Auswertung. Veranstaltungsfinanzen werden bei KJFP-Zuordnung im KJFP-Modul bearbeitet.

## Homepage einrichten

[Anleitung zur Homepage-Anbindung öffnen](/info/homepage-anbindung.md)

Für die Verbindung von KC mit dem WordPress-Anfrageformular und dem Bootshauskalender. Diese Anleitung enthält auch die Einrichtung des technischen Zugangs und Hinweise zu E-Mails und Warteschlange.

## Orientierung

- Über die Modulauswahl wechselst du zwischen den freigeschalteten Bereichen.
- Im Kopfbereich siehst du den aktiven Verein und je nach Modul die Veranstaltung oder das Mietobjekt. Im KJFP-Bereich ist **Aktive Veranstaltung** blau hervorgehoben und durchsuchbar. Ein Wechsel betrifft alle Benutzer des Mandanten.
- Das Fragezeichen öffnet **Hilfe & Info**. Dort sind die Anleitungen für KJFP, Vermietung und Fahrten direkt erreichbar.
- Links zwischen den Anleitungen öffnen die passende Hilfe in diesem Fenster. Über **Hilfeübersicht** gelangst du wieder hierher.
- Das **× oben rechts** oder die Escape-Taste schließt die Hilfe.

[Aktuelle Änderungen anzeigen](/info/releases/releases.md) · [Über KanuControl](/info/about.md)

## Bestätigungen, Hinweise und Eingaben

Bestätigungen erscheinen im einheitlichen Anwendungsdialog. **Abbrechen**, Escape oder das Schließen der Nachfrage führt die vorgesehene Aktion nicht aus. Löschen wird ausdrücklich über **Löschen** bestätigt. Beim Kopieren kannst du den vorgeschlagenen Namen ändern und mit **Kopieren** übernehmen.

Eine Warnung über ungespeicherte Änderungen bedeutet, dass diese vor dem Verlassen gespeichert oder ausdrücklich verworfen werden müssen. Beim tatsächlichen Schließen oder Neuladen eines Browser-Tabs kann stattdessen die Sicherheitsabfrage des Browsers erscheinen.

## Fehler selbst beheben

Unter **Dokumente** öffnet **Fehler beheben** die passende Eingabestelle. Nach dem Speichern oder Abbruch führt **Zurück zur Validierung** wieder zur Dokumentprüfung. Einzelheiten stehen in der [KJFP-Anleitung](/info/bedienungsanleitung-kjfp.md#fehler-beheben-und-zuruckkehren).

## Performance-Vergleich für Administratoren

Unter **ADMIN → Performance-Vergleich** lässt sich ein wiederholbarer Kurztest starten. Ohne Schreibfreigabe wird nur lesend gemessen. Für echte Speichertests wird im EKC-Mandanten einmalig eine inaktive Testkopie aus Ardeche 2026 eingerichtet. Nach Bestätigung laufen Transportprobe ohne Anmeldung, authentifizierter Basisaufruf, Lesetest, unverändertes Speichern, Namensänderung und Programmentwurfänderung automatisch mit Aufwärmung und sieben Messungen je Fall. Name und Programmentwurf der Testkopie werden dabei verändert.

Die Ergebnisse werden automatisch gespeichert. Frühere Messläufe sind in der Historie auswählbar; für Vergleiche über Umgebungen hinweg dienen Export und Import. „Nach diesem Vorgang beenden“ speichert Teilmessungen. Die tatsächliche Laufzeit hängt auch von Version, Testdaten, Netzwerk und aktueller Systemlast ab. Die Testkopie wird nicht zur aktiven Veranstaltung.

## Datenschutz, Anbieter und Rückmeldungen

[Datenschutz](/info/datenschutz.md) · [Impressum](/info/impressum.md)

Rückmeldungen gibst du an die zuständige Vereinsadministration oder den im Impressum genannten Kontakt. Nenne den Bereich, den Arbeitsschritt und die angezeigten Frontend-/Backend-Versionen. Screenshots vor der Weitergabe auf personenbezogene Daten prüfen. Der frühere externe Feedback-/Roadmap-Knopf wurde entfernt.

Die aufklappbaren **HTTP- und Serverphasen** zeigen jeden Folge-GET sowie JWT-, Tenant-, Audit-, MVC- und Datenbankzeiten getrennt. Für Vergleiche von Umgebungen neue Läufe derselben Version verwenden; ältere Läufe enthalten diese zusätzlichen Phasen noch nicht.
