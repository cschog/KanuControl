# Bedienungsanleitung Vermietung

**Anwendung:** KanuControl 2.11.3 · **Dokumentationsstand:** 29. Dezember 2026

Diese Anleitung beschreibt die Vermietung von Objekten wie dem Bootshaus. Für Veranstaltungen, Förderung und Veranstaltungsfinanzen gibt es die [Bedienungsanleitung KJFP](/info/bedienungsanleitung-kjfp.md).

## Inhalt

- [1. Einstieg und Arbeitskontext](#1-einstieg-und-arbeitskontext)
- [2. Mieter und Kontakte](#2-mieter-und-kontakte)
- [3. Mietobjekte und Mietbereiche](#3-mietobjekte-und-mietbereiche)
- [4. Eine Buchung anlegen](#4-eine-buchung-anlegen)
- [5. Buchungsstatus und Bearbeitung](#5-buchungsstatus-und-bearbeitung)
- [6. Buchungsliste und KC-Kalender](#6-buchungsliste-und-kc-kalender)
- [7. Mietpreise und Rabatte](#7-mietpreise-und-rabatte)
- [8. Abrechnung, Anzahlung und Kaution](#8-abrechnung-anzahlung-und-kaution)
- [Umsatzampel und Zahlungsplanung](#umsatzampel-und-zahlungsplanung)
- [Finanz-Dashboard: Jahresumsatz und Planungsgrenze](#finanz-dashboard-jahresumsatz-und-planungsgrenze)
- [Verbrauch & Belegung](#verbrauch-belegung)
- [9. Verbrauchskosten und Zähler](#9-verbrauchskosten-und-zahler)
- [10. Sperrzeiten](#10-sperrzeiten)
- [11. Homepage-Anfragen und Bootshauskalender](#11-homepage-anfragen-und-bootshauskalender)
- [12. Airbnb-Kalenderexport](#12-airbnb-kalenderexport)
- [13. Dokumente, E-Mails und Versandarchiv](#13-dokumente-e-mails-und-versandarchiv)
- [14. Häufige Fragen](#14-haufige-fragen)
- [Jahresabrechnung bei unbefristeten Buchungen](#jahresabrechnung-bei-unbefristeten-buchungen)
- [Sperren vor und nach einer Buchung](#sperren-vor-und-nach-einer-buchung)
- [Zeitanteile im KC-Belegungskalender](#zeitanteile-im-kc-belegungskalender)
- [Kalenderposition und Statusfilter](#kalenderposition-und-statusfilter)
- [Kaution mit sämtlichen Nebenkosten verrechnen](#kaution-mit-samtlichen-nebenkosten-verrechnen)


## 1. Einstieg und Arbeitskontext

Wähle nach der Anmeldung das Modul **Vermietung**. Dafür benötigst du die Rolle VERMIETUNG oder ADMIN. Ist nur dieses Modul freigeschaltet, wird es direkt geöffnet.

Das Startmenü enthält **Veranstalter**, **Mieter**, **Mietobjekte**, **Buchung**, **Abrechnung**, **Finanz-Dashboard**, **Verbrauch & Belegung** und **Verwaltung**. Im Kopfbereich stehen Verein und eine suchbare Auswahl „Aktives Mietobjekt“. Wähle das gewünschte Objekt dort und bestätige den Wechsel. Er gilt für alle Benutzer des Mandanten. Der Bestätigungsdialog weist auf ungespeicherte Eingaben hin; mit „Abbrechen“ bleiben sie erhalten. Prüfe diesen Kontext vor dem Anlegen einer Buchung.

Die Verwaltung enthält mehrere Reiter. **Sperrzeiten** und **Airbnb-Export** stehen rechts hinter **Homepage-Anbindung**. Wenn nicht alle Reiter sichtbar sind, scrolle die Reiterleiste horizontal oder nutze den Pfeil am rechten Rand. Auf einem kleinen Bildschirm kannst du die Leiste verschieben.

### Bestätigungen und Hinweise

Löschabfragen, beispielsweise für Rabatte und Zählerstände, erscheinen als Anwendungsdialog mit **Abbrechen** und einer ausdrücklich beschrifteten Bestätigung. Erst **Löschen** startet die Löschanfrage. Abbrechen oder Escape verändert die Daten nicht. Bei ungespeicherten Eingaben vor dem Verlassen zuerst speichern oder bewusst verwerfen; beim Schließen des Browser-Tabs kann die browserseitige Sicherheitsabfrage erscheinen.

## 2. Mieter und Kontakte

Öffne **Vermietung → Mieter**. Suche zuerst nach der Person, bevor du einen neuen Kontakt anlegst. Pflege Name, E-Mail-Adresse, Telefon und Anschrift der verantwortlichen Person.

Bei einer neuen Buchung wählst du den Mieter im Suchfeld aus. Eine frei eingetippte Suche allein ist noch keine Zuordnung; wähle einen Treffer aus. Bei Homepage-Anfragen werden neue Kontakte angelegt, ohne bestehende Personendaten anhand einer unbestätigten E-Mail-Adresse zu überschreiben. Prüfe daher mögliche doppelte Kontakte in KC.

Eine korrekte E-Mail-Adresse ist für Statusnachrichten an Mieter von Homepage-Buchungen erforderlich.

### Mieter archivieren oder löschen

**Archivieren** kennzeichnet den Mietereintrag als inaktiv. Der Kontakt und seine Buchungen bleiben erhalten; in der Liste steht „Archiviert“. Eine auch in KJFP verwendete Person kann weiterhin als Kontakt auswählbar sein.

Zum endgültigen Entfernen einen Mieter auswählen und **Löschen** anklicken. KC fragt mit dem Namen des Mieters nach; erst **Mieter löschen** bestätigt den Vorgang. **Abbrechen** oder Escape verwirft die Nachfrage.

Ein Mieter kann erst gelöscht werden, wenn **keine zugehörige Buchung mehr vorhanden ist**. Das gilt für alle Buchungsstatus, auch Anfragen, abgelehnte, stornierte und abgeschlossene Buchungen. Solange die Liste Buchungen ausweist, ist die Schaltfläche gesperrt und ein Hinweis erklärt den Grund. Die Serverprüfung schützt zusätzlich vor zwischenzeitlich hinzugekommenen Buchungen.

Nach dem Löschen der zugehörigen Buchungen die Mieterverwaltung neu öffnen bzw. neu laden. Anschließend ist das Löschen des Mieters möglich. Der Mietereintrag wird entfernt; eine zugehörige KJFP-Person bleibt erhalten.


## 3. Mietobjekte und Mietbereiche

Öffne **Vermietung → Mietobjekte**. Ein Mietobjekt ist das übergeordnete Objekt, beispielsweise „Bootshaus“. Mietbereiche sind die einzeln auswählbaren Räume und Extras, beispielsweise EG mit Wiese, OG, Grill oder Bettwäsche.

### Mietobjekt vorbereiten

1. Bezeichnung, Beschreibung und Anschrift pflegen.
2. **Standard-Anreisezeit** und **Standard-Abreisezeit** hinterlegen, beispielsweise 16:00 und 14:00 Uhr.
3. Festlegen, ob das Objekt mietbar ist und ob Direktbuchung bzw. Airbnb erlaubt sind.
4. Das gewünschte Objekt als aktiv wählen.
5. Die zugehörigen Mietbereiche, Bestände und Berechnungsarten prüfen.

### Bestand und Buchungsquelle

Der Bestand beschreibt die verfügbare Anzahl eines Mietbereichs oder Extras. Ein Bereich mit Bestand 1 kann nur einmal gleichzeitig belegt werden. Ein Extra mit größerem Bestand kann mit einer Menge gebucht werden.

Für Direkt- und Airbnb-Buchungen sind die jeweils freigegebenen Mietbereiche auswählbar. Fehlt ein Bereich im Buchungsformular, prüfe seine Freigabe für die verwendete Buchungsquelle.

### Abhängigkeiten und gemeinsame Belegung

Unter **Verwaltung → Abhängigkeiten** werden benötigte weitere Mietbereiche und gemeinsam belegte Ressourcen verwaltet. Wenn OG nur zusammen mit EG gebucht werden darf, muss diese Voraussetzung eingerichtet sein. Direkt- und Airbnb-Voraussetzungen können unterschiedlich sein.

Das Formular ergänzt verfügbare Voraussetzungen beim Auswählen. Wird eine Voraussetzung abgewählt, können davon abhängige Positionen ebenfalls entfernt werden. Die Serverprüfung kontrolliert den Mietumfang nochmals beim Speichern und bei verbindlichen Statuswechseln.

## 4. Eine Buchung anlegen

Öffne **Vermietung → Buchung** und starte die Anlage einer Direkt- oder Airbnb-Buchung für das aktive Mietobjekt.

1. Mieter suchen und auswählen oder direkt mit Vor- und Nachnamen anlegen. Vorhandene Namen werden nochmals geprüft; weitere Stammdaten lassen sich später unter Mieter ergänzen.
2. Veranstalter auswählen, sofern relevant. Mieter und Veranstalter werden getrennt gepflegt; Veranstalter können auch Organisationen sein.
3. Anreise- und Abreisedatum sowie Uhrzeiten prüfen.
4. Mietbereiche auswählen.
5. Preise und Rabatte kontrollieren.
6. Teilnehmerzahlen, Bemerkung sowie bei Direktbuchung Anzahlung und Kaution erfassen.
7. Speichern und anschließend den passenden Status wählen.

### Aufklappbare Buchungsbereiche

Die Maske ist in sieben aufklappbare Bereiche gegliedert: Mieter/Veranstalter/Rabatt, Aufenthalt, Mietbereiche/Preise, Zahlung, Verbrauch, Schäden und interne Angaben. Eingaben bleiben beim Zuklappen erhalten. Zusammenfassungen im Bereichskopf helfen beim Prüfen. Speicherfehler öffnen den betroffenen Bereich.

Die Aktionsleiste bleibt am unteren Rand erreichbar. **Löschen** steht unter **Weitere Aktionen**. Vor dem Abrechnungsabschluss zeigt KC eine vorbereitende Übersicht der gespeicherten Buchungs-, Zahlungs- und Verbrauchsdaten. Bei noch ungespeicherten Änderungen zuerst speichern und die Übersicht neu prüfen.

### Checkbox oder Menge

Bei **Bestand 1** erscheint eine Checkbox ohne Mengenfeld. Das Auswählen übernimmt automatisch Menge 1; das Abwählen entfernt die Position. Bei größerem Bestand bleibt die Mengenangabe erhalten.

### Zeitraum und Mindestaufenthalt

Anreise und Abreise werden mit Uhrzeiten gespeichert. In KC sind auch Buchungen am selben Tag möglich, sofern das Ende zeitlich nach dem Beginn liegt. Das Homepageformular verwendet die konfigurierten Anreise-/Abreisezeiten und ist auf Übernachtungsanfragen ausgerichtet. Freitag 16:00 Uhr bis Samstag 14:00 Uhr ist eine Übernachtung; eine Dauer von 24 Stunden ist dafür nicht erforderlich.

Bei „Buchung ohne Enddatum“ ist die Laufzeit noch offen. Tagespreise werden vorläufig ohne eine unbegrenzte Laufzeit dargestellt. Für eine endgültige Abrechnung wird ein konkretes Ende benötigt.

### Buchungsnummer

Neue Buchungsnummern richten sich nach dem Jahr der Anreise und werden innerhalb dieses Jahres fortlaufend vergeben, beispielsweise 2027-001. Bereits vergebene Nummern werden nicht allein durch das Öffnen einer Buchung verändert.

## 5. Buchungsstatus und Bearbeitung

- **Anfrage:** Bearbeitung ist offen. Die Anfrage blockiert noch keinen Bestand.
- **Reserviert:** Vorläufige Belegung; blockiert den ausgewählten Mietumfang.
- **Bestätigt:** Verbindliche Belegung; blockiert den ausgewählten Mietumfang.
- **Abgelehnt:** Eine Anfrage wird nicht angenommen.
- **Storniert:** Eine zuvor reservierte, bestätigte oder abrechenbare Buchung wurde aufgehoben.
- **Abrechenbar:** Der Aufenthalt kann abgerechnet werden. Beim Öffnen einer bestätigten Buchung nach der Abreise kann KC diesen Status setzen.
- **Abgeschlossen:** Die Abrechnung ist abgeschlossen.

Aus einer Anfrage kannst du reservieren, bestätigen oder ablehnen. Aus „Reserviert“ kannst du bestätigen oder stornieren. Eine bestätigte Buchung kann storniert oder nach der Abreise abgerechnet werden.

Beim Reservieren und Bestätigen prüft KC Bestand und Sperrzeiten erneut. Eine frühere Verfügbarkeitsanzeige oder eine Eingangsbestätigung aus dem Formular ist noch keine verbindliche Zusage.

Zum Korrigieren einer abgeschlossenen Abrechnung kann sie wieder auf **Abrechenbar** geöffnet werden. Nach der Korrektur muss erneut abgeschlossen werden; Verbrauchskosten werden dabei nochmals geprüft und berechnet.

## 6. Buchungsliste und KC-Kalender

In der Buchungsübersicht kannst du nach Mietobjekt filtern und zwischen Liste und Kalender wechseln. In der Liste grenzt der Filter **Jahr** die Buchungen nach ihrem Anreisejahr ein; **Alle Jahre** zeigt den gesamten Bestand. Der Jahresfilter lässt sich mit Mietobjekt und Buchungsstatus kombinieren. Für das Anlegen aus einer Kalenderauswahl muss das aktive Mietobjekt im Filter ausgewählt sein.

Im Kalender markieren zwei Klicks den Beginn und das Ende eines Zeitraums. Über **Buchung für Zeitraum anlegen** werden diese Daten in ein neues Formular übernommen. Prüfe dort die Uhrzeiten und den Mietumfang.

Buchungen zeigen ihren Status. Sperrzeiten erscheinen als **Gesperrt**; der interne Grund ist in KC im Tooltip sichtbar. Ein markierter Zeitraum ist noch keine Buchung und keine Reservierung.

## 7. Mietpreise und Rabatte

Unter **Verwaltung → Mietpreise** werden die Preise je Mietbereich, Buchungsquelle und Gültigkeit gepflegt. Für Direktbuchung und Airbnb können unterschiedliche Preise gelten.

Bei der Berechnungsart **TAG** gilt:

```text
Einzelpreis × Menge × Miettage
```

Die Miettage entsprechen der Differenz der Kalendertage von Anreise und Abreise, mindestens jedoch einem Miettag. Freitag 16:00 Uhr bis Sonntag 14:00 Uhr ergibt zwei Miettage. Bei 300 Euro pro Tag und Menge 1 sind das 600 Euro. Ein Rabatt von 50 Prozent reduziert diese Summe auf 300 Euro.

Andere Berechnungsarten, etwa eine Pauschale pro Buchung, werden nicht mit Miettagen multipliziert. Im Formular werden der verwendete Preis, die Berechnungsart und gegebenenfalls die Miettage angezeigt.

Unter **Verwaltung → Rabatte** werden die vorgesehenen Mietbereichsrabatte gepflegt. Individuelle Buchungsrabatte sind im Buchungsformular zu prüfen. Gespeicherte Preis- und Rabattschnappschüsse sind für bestehende Buchungen maßgeblich; eine Preisänderung in der Verwaltung bedeutet keine automatische Neuberechnung aller alten Buchungen.

### Bestehende Mietpreise bewusst neu aus dem Katalog übernehmen

Buchung öffnen und **Ändern** wählen. Bei **Mietbereiche / Positionen** die Option **Mietpreise aus Katalog neu übernehmen** aktivieren und den gewünschten **Preisstand (Stichtag)** auswählen. Die Anzeige vergleicht die bisherige Preisbasis mit den Katalogpreisen. Erst **Speichern** übernimmt für alle gewählten Positionen den am Stichtag gültigen Einzelpreis und die im Mietbereich hinterlegte Berechnungsart. Damit kann etwa eine aus Excel importierte Pauschale pro Buchung durch den Katalogpreis pro Tag ersetzt werden.

Die Option ist standardmäßig ausgeschaltet. Abwählen oder Abbrechen erhält die bisherigen Preise. Die gewählte Rabattregel bleibt erhalten und wird auf der neuen Preisbasis berechnet; Miettage werden unverändert nach der Datumsdifferenz berechnet. Fehlt für eine Position ein gültiger Katalogpreis, kann die Neuberechnung nicht gespeichert werden. Stornierte und abgelehnte Buchungen sind ausgeschlossen. Bereits archivierte Rechnungs-PDFs bleiben unverändert.

## 8. Abrechnung, Anzahlung und Kaution

Öffne **Vermietung → Abrechnung** oder die Schaltfläche **Abrechnung** einer Buchung. Dort werden Soll, erfasste Zahlungen, offene Beträge und Bewegungen zu Anzahlung, Miete, Verbrauchskosten und Kaution betrachtet.

Die Liste startet mit dem aktuellen Jahr. Über **Jahr (Mietbeginn)** wählst du das Anreisejahr oder **Alle Jahre**. Der Filter lässt sich mit Mietobjekt und Status kombinieren. Bei Jahresmieten wird das jeweilige Abrechnungsjahr verwendet. Unbefristete Jahresmieten erscheinen im laufenden Kalenderjahr; andere Buchungen werden nach Mietbeginn gefiltert.

### Jahresmiete und Jahreswechsel

Bei Jahresmietbuchungen wird eine ausgeglichene Jahresmiete automatisch als **Abgeschlossen** geführt. Eine Teilzahlung oder ein nachträglich wieder offener Saldo führt zu **Bestätigt**. Für Jahresperioden mit noch abzurechnenden Verbrauchskosten bleibt die reguläre Schlussabrechnung erforderlich.

Bei unbefristeten Jahresmieten zählen nur Mietzahlungen und Anzahlungen mit Zahlungsdatum im laufenden Kalenderjahr zum Jahressaldo. Im neuen Jahr wird die Jahresmiete erneut fällig; Zahlungen des Vorjahres und bestehende PDFs bleiben in der Historie erhalten. Die Belegung läuft weiter. Wiederkehrende Mietverhältnisse erhalten eine eigene bestätigte Folgejahresbuchung mit separatem Saldo; das bezahlte Vorjahr bleibt abgeschlossen. Jahreswechsel werden beim Serverstart, täglich und bei der Anzeige der bestehenden Buchungen geprüft. Es werden dabei keine E-Mails versendet.

### Sollbeträge und Zahlungseingänge

Ein im Buchungsformular eingetragener Anzahlungs- oder Kautionsbetrag ist eine Forderung und noch kein Zahlungseingang. Tatsächliche Eingänge müssen als Finanzbewegung erfasst werden.

Die Anzahlung ist Teil der gesamten Miete und wird nicht zusätzlich zur Miete berechnet. Bei Airbnb-Buchungen werden in KC keine Anzahlungs- oder Kautionsforderungen erhoben.

### Zahlungsvariante

Bei Direktbuchungen stehen **Anzahlung**, **Zahlung bei Abrechnung**, **Gesamtmiete im Voraus** und **Ohne Abrechnung** zur Verfügung. Die Auswahl beeinflusst die angezeigten Zahlungsanforderungen. **Ohne Abrechnung** kennzeichnet eine kostenlose Buchung; prüfe diese Auswahl bewusst. Primäre bzw. sekundäre Bankverbindung und vereinbarte Beträge vor dem Speichern kontrollieren.

Die Kontodaten werden einmal für alle Mietobjekte des Mandanten unter **Verwaltung → Preise & Kosten → Bankverbindungen** gepflegt. Am Mietobjekt gibt es dafür keine eigenen Eingabefelder. Die Auswahl der primären oder sekundären Bankverbindung bleibt je Buchung erhalten. Änderungen zentraler Kontodaten gelten für neue Vorschauen; bereits gespeicherte PDF-Dokumente werden nicht verändert.

Werden bei der Umstellung unterschiedliche bisherige Bankdaten erkannt, zeigt die zentrale Verwaltung die Konten mit dem jeweiligen Mietobjekt als Quelle an. Prüfe die abweichenden Konten, übernimm oder erfasse das gemeinsame Konto und bestätige die Auswahl ausdrücklich vor dem Speichern. Die betroffene Bankrolle ist bis zur Klärung gesperrt; bestehende Buchungszuordnungen und gespeicherte Dokumente bleiben erhalten.

### Rückzahlungen und Verrechnung

Eingänge, Rückzahlungen und Verrechnungen werden je Kategorie erfasst. Prüfe Betrag, Datum und Kategorie, bevor du speicherst. Die Übersicht berücksichtigt bereits erfasste Bewegungen bei offenen Beträgen und Guthaben.

Vor dem Abschließen muss die Kaution geklärt sein. Noch nicht zurückgezahlte oder verrechnete Kaution kann den Abschluss einer Direktbuchung verhindern. Verwende die Finanzübersicht zur Prüfung der zugehörigen Bewegungen.

## 9. Verbrauchskosten und Zähler

Unter **Verwaltung → Verbrauchskosten** und **Zählerverwaltung** werden Verbrauchsarten, Preise und Zähler eingerichtet. Zähler können den relevanten Mietbereichen zugeordnet werden.

**Preiswahl ab Version 2.3.2:** Historische Preise können jeweils als eigene Zeile mit „Gültig von“ und optionalem „Gültig bis“ erfasst werden. Mehrere Zeiträume innerhalb einer Position sind ebenfalls möglich. Die Abrechnung verwendet je Mietobjekt und Verbrauchsart (Strom, Gas, Wasser) genau den Preis, der am Anreisetag gültig war, für die gesamte Buchung. Beginn und Ende zählen einschließlich; ein leeres Ende bedeutet unbegrenzt. Frühere und spätere Zeiträume werden automatisch ausgelassen. Beispiel: Eine Buchung ab 14.10.2022 verwendet den Preis des Zeitraums 01.01.2022–30.06.2026, auch wenn die Abrechnung erst später erstellt wird.

Eine Aktivierung oder Deaktivierung ist für Verbrauchspreise nicht mehr vorgesehen. Auch frühere inaktive Einträge werden nach ihren Zeiträumen ausgewählt. Die **Verbrauchsart** ist für die Zuordnung maßgebend, nicht die frei gewählte Bezeichnung. Je Verbrauchsart darf am Anreisetag nur ein Preis gelten. Lücken und Überschneidungen blockieren den Abschluss mit einem Hinweis; gleiche Preise in zwei überlappenden Zeilen werden nicht doppelt berechnet. Wenn eine Verbrauchsart für das Mietobjekt gar nicht eingerichtet ist, entsteht dafür keine Position. Bereits abgeschlossene Abrechnungen behalten ihre gespeicherten Werte.


Erfasse für eine Buchung die benötigten Zählerstände und prüfe die Verbrauchskostenvorschau. Beim Abschließen werden die Verbrauchskosten geprüft und gespeichert. Werden Daten nachträglich korrigiert, öffne die Abrechnung wieder und schließe sie nach der Prüfung erneut ab.

### Entfernte Ablesungen für die Abrechnung freigeben

Bei einer abrechenbaren Direktbuchung sucht KC je Zähler die zeitlich nächstliegende Ablesung zu Anreise und Abreise. Bis einschließlich 24 Stunden Abstand ist keine zusätzliche Freigabe erforderlich. Bei größerem Abstand zeigt die Verbrauchsvorschau die nächstliegenden Stände, Ablesezeitpunkte und vorläufigen Kosten an. Diese Vorschläge zählen noch nicht als vollständig berechnete Verbrauchskosten.

Beim **Abschließen** lädt KC die Vorschau neu. Der Dialog **Entfernte Zählerstände verwenden?** zeigt Anfangs- und Endstand, die jeweiligen Ablesezeitpunkte, den Abstand zu den Buchungsterminen und die Kosten. Prüfe, ob der gemessene Zeitraum für diese Buchung verwendbar ist; er kann Verbrauch außerhalb des Aufenthalts enthalten. Mit **Werte verwenden und abschließen** erlaubst du die Verwendung dieser konkreten Stände. **Abbrechen** lässt die Buchung und bisherige Verbrauchskosten unverändert.

Die Zustimmung gilt nur für die angezeigten Stände und den geprüften Buchungszeitraum. Ändern sich diese vor dem Speichern, muss die aktuelle Vorschau erneut geprüft werden. Fehlende Ablesungen, derselbe Stand für Anfang und Ende, falsche zeitliche Reihenfolge und fallende Zählerstände bleiben gesperrt. Die tatsächlich verwendeten Werte und Ablesezeitpunkte werden beim Abschluss im Verbrauchskosten-Snapshot gespeichert. Beim Wiederöffnen und erneuten Abschließen wird erneut geprüft und gegebenenfalls nachgefragt. Für Airbnb bleibt die Verbrauchsabrechnung entfallen.

## 10. Sperrzeiten

Öffne **Verwaltung → Sperrzeiten** und wähle das Mietobjekt.

1. **Ganztägig** aktivieren oder abwählen.
2. Bei Ganztag den ersten und den letzten gesperrten Tag eingeben. Beide Tage sind eingeschlossen. Für einen einzelnen Tag dasselbe Datum zweimal wählen.
3. Bei einer Sperre mit Uhrzeit Beginn und Ende angeben.
4. Internen Grund eintragen und speichern.

Eine Sperre gilt für alle Mietbereiche des ausgewählten Objekts. Sie verhindert neue Buchungen und Homepage-Anfragen im betroffenen Zeitraum sowie das Reservieren oder Bestätigen einer überschneidenden älteren Anfrage.

Überlappende Sperren werden abgewiesen. Vorhandene reservierte, bestätigte, abrechenbare oder abgeschlossene Buchungen müssen vor dem Anlegen einer überschneidenden Sperre geklärt werden; KC nennt die betroffenen Buchungsnummern. Eine Sperre ändert diese Buchungen nicht automatisch.

Mit **Ändern** änderst du eine Sperrzeit. **Sperre aufheben** erfordert eine Bestätigung. Ist der Datensatz inzwischen geändert worden, lade die Liste neu und prüfe den aktuellen Stand.

Der interne Grund bleibt in KC. Auf der Homepage und im Airbnb-Feed wird nur **Gesperrt** ausgegeben.

## 11. Homepage-Anfragen und Bootshauskalender

Die WordPress-Anbindung wird unter **Verwaltung → Homepage-Anbindung** konfiguriert. Mit der Rolle VERMIETUNG oder ADMIN können diese Einstellungen gelesen und geändert werden. Auch Dokumentvorlagen, PDF-Briefpapier und Abschluss sind mit dem normalen Vermietungszugriff bearbeitbar.

Eine neue Homepage-Anfrage wird als **Anfrage** mit Kennzeichnung **Homepage-Anfrage** und Buchungsquelle **Direkt** übernommen. Prüfe Kontakt, Zeitraum, Mietbereiche, Preis, Teilnehmerzahlen sowie Anzahlung und Kaution, bevor du reservierst oder bestätigst.

Der Bootshauskalender auf der Homepage zeigt fest **Erdgeschoss mit Wiese**. Die Tagesfelder enthalten Datum, Zeitbalken und Buchungsnummern; Beim Darüberfahren sind Uhrzeiten und vollständiger Mietername abrufbar. Der Name ist damit öffentlich für alle Homepagebesucher zugänglich; Kontaktdaten und interne Sperrgründe werden nicht ausgegeben. Sperren erscheinen als schraffierte Balken. Ein freier zukünftiger Tag kann das vorbelegte Anfrageformular öffnen.

Ein Abreisetag kann dort teilweise belegt und ab der nächsten Anreisezeit wieder verfügbar sein. Das Formular prüft immer den ganzen gewünschten Aufenthalt. Für den Airbnb-Export gilt die gesonderte Regel im nächsten Kapitel.

Die vollständige Einrichtung mit WordPress-Shortcodes, technischen Zugangsdaten, E-Mail-Versand und Warteschlange steht in der [Anleitung zur Homepage-Anbindung](/info/homepage-anbindung.md).

## 12. Airbnb-Kalenderexport

Öffne **Verwaltung → Airbnb-Export**. Für das ganze Bootshaus sind **EG und OG** auszuwählen. Eine Belegung eines dieser Bereiche blockiert das gesamte Airbnb-Inserat.

1. Bootshaus auswählen und die vorausgewählten Bereiche EG und OG prüfen.
2. **Export zu Airbnb aktivieren** einschalten.
3. **Export-Link erstellen** anklicken. Damit werden auch die Einstellungen gespeichert.
4. Den angezeigten **Airbnb-iCal-Link** kopieren.
5. Bei Airbnb den Inseratskalender öffnen: **Verfügbarkeit → Kalender verknüpfen → Mit anderer Website verknüpfen**.
6. Den Link als externen Kalender hinzufügen, beispielsweise unter „KC Bootshaus“, und den Import prüfen.

Falls Airbnb zuerst die Übersicht mit einer Zeile je Inserat zeigt, öffne zunächst den einzelnen Inseratskalender über den Inseratsnamen.

### Was blockiert Airbnb?

Reservierte und bestätigte Buchungen von EG oder OG sowie Sperrzeiten des Mietobjekts. Reine Anfragen werden nicht exportiert. Der Feed enthält nur Datumsbereiche mit **Belegt** oder **Gesperrt**, ohne Namen, Buchungsnummern oder interne Sperrgründe.

**Auch der Abreisetag bleibt bei Airbnb vollständig gesperrt.** Freitag bis Sonntag um 14:00 Uhr blockiert deshalb auch die Sonntagnacht; eine neue Anreise ist bei Airbnb frühestens Montag möglich. Das verändert weder die gespeicherte Abreisezeit in KC noch die Mietpreisberechnung. Ein Ende exakt um 00:00 Uhr gilt weiterhin als exklusive Tagesgrenze.

Ganztägige Sperren können außerdem die Nacht vor dem gesperrten Tag betreffen, wenn deren Abreise in die Sperre fällt. Eine Sperre ausschließlich in der Wechselpause von 14:00 bis 16:00 Uhr überschneidet sich mit keiner Standardübernachtung.

### Aktualisierung und Link

Airbnb ruft importierte Kalender normalerweise alle drei Stunden ab; du kannst den Abruf dort auch manuell aktualisieren. Die Schritte beschreibt die [Airbnb-Hilfe zur Kalendersynchronisierung](https://www.airbnb.de/help/article/99). Der Export enthält die kommenden zwei Jahre sowie die letzten 30 Tage.

Der geheime Link wird nur unmittelbar nach dem Erzeugen angezeigt. Er bleibt nach dem Schließen der Hilfe oder der Verwaltung gültig. **Neuen Link erzeugen** macht den bisherigen Link ungültig und erfordert eine Bestätigung. Ersetze ihn anschließend bei Airbnb.

Wird der Export deaktiviert und gespeichert, liefert der vorhandene Link einen gültigen, leeren Kalender. Airbnb-Buchungen werden in dieser Ausbaustufe noch nicht nach KC importiert.

## 13. Dokumente, E-Mails und Versandarchiv

### Dokumente unabhängig vom Buchungsstatus vorbereiten

In der Buchung können Reservierungsbestätigung, Endabrechnung und Simulationsabrechnung unabhängig von einer Statusaktion vorbereitet werden. **Vorschau** erzeugt eine neue Fassung; **Gespeichertes Dokument öffnen** zeigt die zuletzt gespeicherte bzw. importierte Fassung. Speichern/Ersetzen und PDF-Import ändern den Buchungsstatus nicht und lösen keinen Versand aus. Bei einer vorhandenen Fassung muss eine Ersetzung bewusst bestätigt werden.

Eine Simulationsabrechnung trägt die Kennzeichnung **ENTWURF / SIMULATION – keine endgültige Rechnung**. Sie erfasst keine Zahlungen und ersetzt keinen regulären Abrechnungsabschluss. Änderungen an Buchung oder Zahlungen können eine gespeicherte Fassung veralten lassen; Hinweise vor der Verwendung prüfen und bei Bedarf eine neue Vorschau erzeugen.

Das optionale Feld **Frühere Buchungsnummer** unter den internen Angaben erleichtert den Umstieg aus alten Listen. Es verändert die aktuelle Buchungsnummer nicht.

### Versand und Archiv

Vor einem manuellen Versand prüfst du Empfänger, CC, Betreff, Nachricht und die ausgewählte PDF-Fassung. Erst die ausdrückliche Versandaktion übergibt die Nachricht an SMTP. Im **Versandarchiv** lassen sich die versandte Fassung und die verwendeten Texte nachvollziehen. Spätere Änderungen ersetzen keinen früheren Anhang im Archiv.

WordPress verschickt weiterhin die erste Eingangsbestätigung einer Homepage-Anfrage. Statusnachrichten aus KC und der manuelle Dokumentversand laufen über die SMTP-Konfiguration des KC-Servers. Die ausgelieferte WordPress-Erweiterung holt keine neuen Statusmail-Aufträge mehr ab.

Im globalen oder mietobjektbezogenen Testmodus wird an die Testadresse gesendet; CC und BCC werden unterdrückt. Eine erfolgreiche SMTP-Übergabe ist noch kein Zustellnachweis. Bei unklarem Versandstatus zuerst den vorhandenen Vorgang, das Archiv und den zuständigen Mailausgang prüfen; bewusstes erneutes Senden kann doppelte Nachrichten verursachen.

## 14. Häufige Fragen

### Ich finde Sperrzeiten oder Airbnb-Export nicht

Die Reiter stehen weit rechts in der Verwaltung. Scrolle die Reiterleiste horizontal. Falls die Bereiche auch dann fehlen, prüfe den veröffentlichten Frontend-Stand und lade KC vollständig neu.

### Ein Mietbereich fehlt im Buchungsformular

Prüfe das aktive Mietobjekt und die Freigabe des Bereichs für Direktbuchung bzw. Airbnb. Kontrolliere außerdem seine Voraussetzungen.

### Eine Anfrage lässt sich nicht bestätigen

Bestand und Sperrzeiten werden beim Statuswechsel erneut geprüft. Kontrolliere zwischenzeitliche Belegungen und den gesamten Zeitraum. Bei Homepage-Buchungen muss die erforderliche Mieter-E-Mail-Adresse gültig sein.

### Der Kalender ist frei, der Aufenthalt lässt sich trotzdem nicht buchen

Ein einzelnes Kalenderfeld bestätigt nicht die Verfügbarkeit aller Nächte, aller gewählten Mengen und aller erforderlichen Bereiche. Maßgeblich ist die vollständige Prüfung beim Absenden oder Statuswechsel.

### Bei Airbnb sehe ich noch den alten Stand

Aktualisiere den verknüpften Kalender bei Airbnb manuell und prüfe, ob dort der aktuelle KC-Link hinterlegt ist. Nach einer Linkerneuerung muss die URL bei Airbnb ersetzt werden.

### Die Abrechnung lässt sich nicht abschließen

Prüfe Zählerstände, Verbrauchskosten und noch offene Kautionsvorgänge. Folge der konkreten Fehlermeldung; das Ändern eines Sollbetrags allein erfasst keine Zahlung.

[Zur Hilfeübersicht](/info/bedienungsanleitung.md)


## Finanz-Dashboard: Jahresumsatz und Planungsgrenze

Unter **Vermietung → Finanz-Dashboard** wählst du ein Kalenderjahr sowie **Alle Mietobjekte** oder ein einzelnes Objekt. Dieselbe Auswahl liefert dieselbe Jahresprognose wie die Umsatzampel. Die Auswahl verändert nicht das aktive Mietobjekt des Vereins.

Das Dashboard trennt **Tatsächlicher Umsatz**, **Zahlungseingänge**, **Offene Forderungen**, **Bestätigte Buchungen**, **Reservierungen**, **Jahresmieten** und **Jahresprognose**. Klicke auf eine Kennzahlenkachel – auch Betrag und Beschreibung sind anklickbar. Ein Dialog zeigt sofort die zugehörigen Einzelpositionen und ihre Summe. Über **Abrechnung öffnen** gelangst du zu Zahlungen und Abrechnungsdetails; **Buchung öffnen** führt zu den Vermietungsdaten. Bei mehreren Positionen wählst du die gewünschte Buchung aus. Auf kleinen Bildschirmen erscheinen die Positionen als Karten in einem Vollbilddialog. Die Rückkehr zum Finanz-Dashboard erhält Jahr, Mietobjekt und Kennzahl; auch Neuladen erhält diese Auswahl. Noch nicht erstellte Jahresbuchungen sind entsprechend gekennzeichnet und besitzen noch keine Abrechnung. Die Kennzahlen überschneiden sich: Jahresmieten und offene Forderungen sind bereits in der Prognose enthalten und dürfen nicht noch einmal addiert werden. **Bestätigte Buchungen** zeigt geplanten Leistungsumsatz bestätigter oder abrechenbarer Buchungen, keinen offenen Zahlungsbetrag. Abgeschlossene Buchungen sind dort ausgeschlossen. Ob tatsächlich noch Geld fehlt, zeigt **Offene Forderungen** beziehungsweise die jeweilige Abrechnung.

Umsatz folgt dem Leistungszeitraum beziehungsweise Mietjahr. Tatsächlicher Umsatz umfasst bereits erbrachte Leistungstage mit bekanntem Betrag. Kurzzeitbuchungen müssen dafür abrechenbar oder abgeschlossen sein; ein vergangenes Datum allein genügt nicht. Bestätigte Jahresmieten entstehen laufend; ein rechnerischer Zeitanteil bis Jahresende ist bei bereits bezahlter Jahresmiete keine Nachforderung. Abgeschlossene Tagesbuchungen mit gleichem An- und Abreisetag werden als erbrachte Leistung erkannt. Geschätzte Verbrauchskosten bleiben zunächst erwartet. Zahlungseingänge folgen ausschließlich dem Zahlungsdatum, abzüglich Rückzahlungen und ohne Kaution oder interne Verrechnungen. Eine Vorauszahlung für 2027 kann deshalb als Zahlung 2026 erscheinen, während die Miete zur Jahresprognose 2027 gehört. Zahlung und Rechnung erzeugen keinen zusätzlichen Umsatz.

Jahresmieten für Liegeplätze, Container und andere Dauermietverhältnisse werden in jedem betroffenen Mietjahr berücksichtigt. Bestehende Jahresabrechnungen ersetzen das jeweilige Buchungssoll. Fehlt bei einem wiederkehrenden Vertrag noch die Jahresbuchung, erscheint die letzte bekannte Jahresmiete als ausdrücklich gekennzeichnete Schätzung. Hinweise nennen historische Abrechnungen ohne Betragssnapshot und nicht eindeutig zuordenbare Vorauszahlungen älterer unbefristeter Buchungen. Bitte diese Fälle mit dem Originalbeleg prüfen.

Jahresdiagramm, Monatsübersicht und Buchungsquellen ergänzen die Einzelpositionen. Es gibt keine lineare Trendhochrechnung. Die separat gespeicherte **Planungsgrenze** des Dashboards gilt für alle Mietobjekte des Vereins; sie ist unabhängig von den zentralen Warnschwellen der Ampel. Das Dashboard berücksichtigt ausschließlich Vermietungen in KC.

## Verbrauch & Belegung

Unter **Vermietung → Verbrauch & Belegung** wählst du Mietobjekt und Kalenderjahr. Die Übersicht zeigt Gas, Wasser und Strom pro zugeordnetem Zähler in dessen hinterlegter Einheit (z. B. m³ oder kWh). Unterschiedliche Einheiten werden nicht addiert oder automatisch umgerechnet. Auch inaktive Zähler mit historischen Daten bleiben sichtbar. Über **Zählerstände** öffnest du die Zählerverwaltung direkt.

Grundlage sind jeweils zwei aufeinanderfolgende Ablesungen. Nur deren Differenz ist gemessen. Liegt das ganze Messintervall innerhalb einer Buchungszeit oder ganz ohne Buchung, ist die Zuordnung eindeutig. Überspannt ein Intervall Buchungen und Leerzeiten, Monats- oder Jahresgrenzen, wird der Verbrauch zeitanteilig verteilt und als **geschätzt** gekennzeichnet. Häufigere Ablesungen, besonders bei An- und Abreise, verbessern die Aussagekraft. Es wird nicht über die letzte vorhandene Ablesung hinaus hochgerechnet. Lücken und fallende Zählerstände (z. B. bei einem Zählerwechsel) werden ausgelassen und erläutert.

Die Kennzahlen vergleichen Verbrauch in Zeiten **mit Buchung** und **ohne Buchung**, zusätzlich jeweils pro 24 abgedeckte Stunden. „Ohne Buchung“ ist kein Nachweis tatsächlichen Leerstands: Vereinsnutzung, Reinigung, Heizung und Sperrzeiten können ebenfalls Verbrauch verursachen. Reservierte, bestätigte, abrechenbare und abgeschlossene Buchungen zählen; Anfragen, abgelehnte und stornierte Buchungen nicht. Die genauen Uhrzeiten werden berücksichtigt, überlappende Buchungen zählen zeitlich nur einmal.

Das Monatsdiagramm stellt Verbrauch und Buchungsanteil gegenüber. Schraffierte Säulen kennzeichnen zeitanteilige Schätzungen. Die grauen Markierungen und Striche in der Tabelle bedeuten **keine Messdaten**, nicht Nullverbrauch. Der Buchungsanteil bezieht sich auf die betrachtete Monatszeit bis zum Datenstand; die Verbrauchssummen dagegen nur auf die durch gültige Ableseintervalle abgedeckten Stunden. Beachte deshalb die Messabdeckung.

Das Streudiagramm verwendet nur vollständige, gemessene Intervalle im gewählten Zeitraum. Jeder Punkt vergleicht den Buchungsanteil mit dem gemessenen Verbrauch pro 24 Stunden desselben Intervalls. Pearson r wird erst bei mindestens drei Intervallen mit Unterschieden in Buchungsanteil und Verbrauchsrate angezeigt. Geschätzte Monatsstücke werden nicht als unabhängige Messpunkte gezählt. Ein Zusammenhang beweist keine Ursache; insbesondere bei Gas beeinflussen Wetter und Heizverhalten den Verbrauch.

Der Zeitstrahl und die aufklappbare Intervalltabelle zeigen die zugehörigen Buchungsnummern. Maßgeblich ist die aktuelle Zuordnung der Zähler zu Mietbereichen. Wird ein Zähler über mehrere Mietobjekte geteilt, umfasst seine Auswertung auch deren zugeordnete Buchungen und trägt einen entsprechenden Hinweis. Der gemessene Gesamtverbrauch eines gemeinsamen Zählers lässt sich ohne zusätzliche Messungen nicht auf die einzelnen Objekte aufteilen. Diese Übersicht verändert keine Verbrauchsabrechnung und keine Zählerstände.


## Jahresabrechnung bei unbefristeten Buchungen

**Offene Mietjahre:** Beim Saldo werden alle noch nicht ausgeglichenen Jahre bis zum aktuellen Kalenderjahr mit ihrem jeweiligen Restbetrag angezeigt. Der hervorgehobene aktuelle Saldo nennt ausdrücklich sein Abrechnungsjahr. Zahlungen werden nach ihrem erfassten Zahlungsjahr berücksichtigt; ausgeglichene Jahre erscheinen nicht in der offenen Liste. Rückzahlungen werden als solche gekennzeichnet. Die Beträge bleiben je Jahr getrennt und werden nicht übertragen. Der Filter „Nur nicht ausgeglichener Saldo“ berücksichtigt auch offene Vorjahre, wenn das aktuelle Jahr bereits ausgeglichen ist.

**Dauerhafte Jahresmiete oder einzelne Jahresperiode:** Für einen dauerhaft vermieteten Liegeplatz das tatsächliche Beginndatum eintragen, „Buchung ohne Enddatum“ aktivieren und das Mietjahr leer lassen. Das Feld **Mietjahr für eine einzelne Jahresperiode (optional)** bezeichnet ausschließlich eine begrenzte Periode vom 1. Januar bis zum 1. Januar des Folgejahrs. Es ist nicht das Startjahr einer dauerhaften Vermietung. Die beiden Varianten schließen sich direkt im Formular aus: Bei gesetztem Mietjahr ist „Buchung ohne Enddatum“ gesperrt; bei einer Buchung ohne Enddatum ist das Mietjahr gesperrt. Zum Wechsel zuerst die bisherige Auswahl aufheben.

Bei einer gespeicherten Buchung ohne Enddatum steht im Anzeigemodus der Bereich **Jahresabrechnungen** zur Verfügung. „Jahresabrechnung [Jahr] prüfen und abschließen“ öffnet die Vorschau. Nach der Prüfung speichert „Jahr abschließen – ohne E-Mail“ den Jahresabschluss. Das geht jederzeit im laufenden Kalenderjahr, wenn die Buchung im Abrechnungsjahr beginnt oder bereits läuft. Stornierte und abgelehnte Buchungen werden nicht auf diesem Weg abgerechnet.

Die Buchung bleibt unbefristet und behält ihren bisherigen Status und ihre Kalenderbelegung. Der Jahresabschluss rechnet die vereinbarte Miete ohne zeitanteilige Kürzung ab. Er berücksichtigt Mietzahlungen und Anzahlungen nach ihrem Zahlungsdatum im Kalenderjahr. Zahlungen anderer Jahre, Kaution und Verbrauchskosten werden nicht eingerechnet. Eine Kaution wird dadurch nicht zurückgezahlt und das Mietverhältnis wird nicht beendet. Für eine tatsächliche Schlussabrechnung ist weiterhin ein tatsächliches Enddatum erforderlich.

Die PDF-Vorschau verwendet die bestehende Abrechnungsvorlage und das Mandanten-Briefpapier. Es wird keine E-Mail automatisch versendet. Für Airbnb und „Ohne Abrechnung“ wird nur der Jahresabschluss ohne PDF gespeichert. Ein vorhandenes Dokument kann für das laufende Jahr neu erstellt werden und ersetzt dann die bisherige Fassung dieses Jahres. Abrechnungen anderer Kalenderjahre bleiben separat abrufbar. Nach Änderungen an Zahlungen, Mietpreisen oder Vorlagen muss die Vorschau erneut geprüft werden.


### Sperren vor und nach einer Buchung

Unter **Verwaltung → Sperrzeiten** das Mietobjekt **Bootshaus** auswählen. Im Bereich „Sperre vor und nach Buchungen“ lassen sich Vor- und Nachlauf getrennt in Stunden oder Tagen angeben. Ein Tag entspricht 24 Stunden ab Anreise beziehungsweise Abreise. Die Sperre betrifft das gesamte ausgewählte Mietobjekt einschließlich seiner Mietbereiche; andere Mietobjekte bleiben frei.

Die Option „Diese Zeiten automatisch für alle neu erfassten Buchungen verwenden“ legt die Vorgabe für neue Buchungen fest. Bestehende Buchungen ändern sich dadurch nicht. Für vorhandene zukünftige Buchungen kann man alle, ausgewählte oder keine übernehmen. „Änderungen prüfen“ zeigt die betroffenen Buchungen und Konflikte. Erst die anschließende Bestätigung speichert die Änderung. Bei Konflikten bleiben vorhandene Buchungen bestehen; ihre Überschneidung mit den neuen Sperrzeiten muss ausdrücklich bestätigt werden. Mit 0 Stunden kann eine Sperre entfernt werden.

In einer manuell erfassten oder bearbeiteten Buchung lassen sich die eigenen Vor- und Nachlaufzeiten ändern. Überschneidet die Buchung eine Buchungssperre, erscheint vor dem Speichern eine Konfliktabfrage. „Sperre überschreiben und speichern“ erlaubt genau die angezeigten Überschneidungen. Die Prüfung auf tatsächliche Doppelbelegungen und unabhängige manuelle Sperrzeiten bleibt bestehen. Die Homepage kann Buchungssperren nicht überschreiben.

Buchungssperren wandern bei einer Terminänderung mit und entfallen bei Stornierung oder Ablehnung. Sie erscheinen im internen Kalender und auf der Homepage sowie im aktivierten Airbnb-Export. Bei unbefristeten Buchungen entsteht eine Nachlaufsperre erst nach Festlegung des tatsächlichen Endes. Änderungen an Vorgaben wirken nur auf neu angelegte oder ausdrücklich ausgewählte Buchungen.


### Zeitanteile im KC-Belegungskalender

Der Kalender zeigt Buchungen mit Buchungsnummer und Mietername sowie einem Balken auf einer Tagesachse von 00 bis 24 Uhr. Gelb steht für reserviert, Rot für belegt, schraffiertes Grau für gesperrt. Die Uhrzeiten unter dem Balken machen Anreise, Abreise und teilweise gesperrte Tage sichtbar. Ein Klick auf die Buchung öffnet ihre Details. Stornierte und abgelehnte Buchungen bleiben als durchgestrichene Hinweise sichtbar und belegen keinen Zeitraum.

Überlappende oder direkt angrenzende Sperren desselben Mietobjekts erscheinen als ein gemeinsamer Sperrbalken. „2 Gründe“ bedeutet beispielsweise, dass sich der Nachlauf einer abreisenden Buchung und der Vorlauf der nächsten Buchung überschneiden. Ein Klick auf den Sperrbalken zeigt beide ursprünglichen Gründe mit ihrem vollständigen Zeitraum. Freie Lücken werden nicht überbrückt. Die einzelnen gespeicherten Sperrzeiten bleiben erhalten.


### Kalenderposition und Statusfilter

Beim Öffnen einer Buchung aus dem KC-Kalender bleiben der angezeigte Monat, die Tagesposition und eine markierte Zeitraumsauswahl für die Rückkehr erhalten. Das gilt auch auf Mobilgeräten im internen Scrollbereich der Anwendung.

Beim Wechsel von der Liste in den Kalender wird dessen Statusfilter auf „Alle Status“ gestellt. Die Liste behält ihre eigene bisherige Statusauswahl; eine Änderung des Kalenderfilters verändert den Listenfilter nicht.

Das WordPress-Plugin ab Version 0.1.18 zeigt pro Tag eine gemeinsame Sperrzeile. Überlappende Sperren werden vereinigt; getrennte Sperrzeiten behalten ihre freien Lücken im Balken. Die Tagesdetails zeigen weiterhin die einzelnen Originalzeiträume.


### Kaution mit sämtlichen Nebenkosten verrechnen

Die Kautionsverrechnung berücksichtigt die aktuellen Verbrauchskosten, die Extra-Reinigung und Entschädigungen gemeinsam. Bereits erfasste Zahlungen und Verrechnungen auf diese Nebenkosten werden angerechnet. Der Vorschlag ist auf die noch offenen Nebenkosten und die tatsächlich verfügbare Kaution begrenzt. Auch ohne Verbrauchskosten können Extra-Reinigung und Entschädigungen mit der Kaution verrechnet werden.

Beispiel: 107,60 € Verbrauch + 30,00 € Extra-Reinigung + 20,00 € Entschädigung ergeben 157,60 € Nebenkosten. Sind 107,60 € bereits verrechnet, werden bei einer weiteren Verrechnung nur die offenen 50,00 € vorgeschlagen. Die Ausführung erfolgt weiterhin ausdrücklich über den Verrechnungsbutton; die Einzelpositionen der Rechnung bleiben erhalten.


## Airbnb-Import und offene Aufgaben

Unter **Verwaltung → Vorlagen & Anbindungen → Airbnb-Kalender** das Bootshaus auswählen und den Airbnb-Exportlink im Bereich **Airbnb → KC** speichern. **Import von Airbnb aktivieren** einschalten. **Jetzt synchronisieren** startet einen zusätzlichen Abruf; automatisch läuft der aktivierte Import alle 15 Minuten.

Übernommen werden Reservierungen mit Anreise ab 01.01.2027 ausschließlich für **Bootshaus komplett**. Dieser als Airbnb-Inserat gekennzeichnete Bereich muss EG mit Wiese und OG über seine Belegung sperren. Einzelne Etagen stehen auf Airbnb nicht zur Auswahl. Gastdaten und Preise müssen ergänzt werden; allgemeine Kalendersperren werden nicht als Buchungen angelegt.

Beim Öffnen von Vermietung erscheint zuerst die Aufforderung, offene Airbnb-Aufgaben zu prüfen. **Jetzt bearbeiten** öffnet die erste Buchung mit Handlungsbedarf. Mit **Später bearbeiten** kannst du andere Aktivitäten durchführen. Der Aufschub gilt für die aktuelle KC-Sitzung und wird nicht dauerhaft gespeichert: Beim nächsten vollständigen Start oder Neuladen von KC erscheint die Aufforderung erneut. Die offenen Aufgaben bleiben in der Übersicht sichtbar und gelten weiterhin als ungeprüft. Auch in der Buchungsansicht führt **Später bearbeiten** zur freien Vermietungsübersicht. **Angaben ergänzen** startet die Bearbeitung. Nach dem Speichern Gastdaten, Personenzahl und Airbnb-Beträge prüfen und **Daten und Beträge geprüft** wählen. Über **Nächste offene Airbnb-Aufgabe** geht es weiter; **Zur Vermietungsübersicht** öffnet das normale Menü. Neue Kalenderänderungen und Stornierungshinweise werden erneut zur Prüfung vorgelegt. KC storniert oder löscht keine Buchung allein deshalb, weil ein Kalendereintrag fehlt.


## Umsatzampel und Zahlungsplanung

Die **Umsatzampel** erscheint auf der Vermietungsstartseite als aufklappbare Zeile mit Jahr, Objektwahl, Ampelstatus und **Jahresprognose**. Die Farbe bewertet die Prognose nach Leistungsjahr / Mietjahr. Wähle **Alle Mietobjekte** oder ein einzelnes Objekt. Bei identischer Auswahl stimmt die Prognose mit dem Finanz-Dashboard überein. Standard ist das aktuelle Kalenderjahr; auch frühere und künftige Jahre sind wählbar. Ausgeklappt erscheinen tatsächlicher Leistungsumsatz, zusätzlich erwarteter Umsatz, Grenze und Spielraum. Zahlungseingänge stehen getrennt im Finanz-Dashboard.

Die Ampel ist standardmäßig unter 19.000 € GRÜN, ab 19.000 € GELB und ab 22.000 € ROT. Ab 25.000 € erscheint zusätzlich die Grenzwarnung; bei Überschreitung wird der Spielraum negativ. Die Prognose enthält tatsächlichen Leistungsumsatz und zusätzlich erwartete Leistungen. Zahlungen und Abrechnungen erhöhen sie nicht ein zweites Mal. Rückzahlungen mindern die Zahlungseingänge; Preisnachlässe und Korrekturen werden über den festgestellten Buchungs-/Abrechnungsbetrag berücksichtigt. Rückzahlbare Kautionen zählen nicht. Einbehaltene Kautionen müssen nach tatsächlicher Verwendung eingeordnet werden. Die eingegebenen Airbnb-Beträge werden unverändert als umsatzrelevante Beträge verwendet.

**Berechnung und Einnahmen im Detail** zeigt jede berücksichtigte Position, tatsächlichen oder erwarteten Zahlungszeitpunkt und Hinweise auf Datenlücken. Über die Buchungsnummer öffnest du die Buchung. Aufschlüsselungen stehen für Mietobjekt, Mietbereich, Quelle, Status und Monat bereit. Zahlungen für mehrere Mietbereiche werden rechnerisch nach vereinbarten Nettomieten verteilt; Centreste werden genau einmal zugeordnet. Die Einzelposition bleibt als gemeinsame Buchungszahlung erkennbar.

**Automatische Verbrauchsschätzung:** Für fehlende Zählerwerte verwendet KC abgeschlossene Vorjahresbuchungen desselben Mietobjekts mit denselben Mietbereichen, Mengen und Zählern sowie derselben Verbrauchseinheit. Der Gesamtverbrauch der Vergleichsbuchungen wird durch ihre gesamten Miettage geteilt. Dieser durchschnittliche Tagesverbrauch wird mit der Aufenthaltsdauer und dem Tarif bei Mietbeginn multipliziert. Pauschalen und Tagespreise werden direkt nach Tarif angesetzt. Die geschätzte Einzelposition zeigt Durchschnitt, Miettage, Preis, Anzahl der Vergleichsbuchungen und Jahre. Ohne passende Daten bleibt der fehlende Anteil sichtbar. Manuelle Gesamtverbrauchsschätzungen und endgültige Verbrauchskosten haben Vorrang. Bei Airbnb werden keine zusätzlichen Verbrauchskosten auf den eingegebenen Buchungsbetrag aufgeschlagen.

Unter **Zahlungsplanung und Verbrauchsschätzung** wählst du eine Buchung und pflegst erwartete Termine für Anzahlung, Miete und Nebenkosten sowie eine Verbrauchsschätzung als Gesamtbetrag. Bei unbefristeter Jahresmiete gilt die Planung für das ausgewählte Jahr. Leere Termine verwenden nachvollziehbare Standardannahmen: Anzahlung bei Reservierung, Direktmiete sieben Tage vor Anreise, Airbnb bei Anreise, Abrechnung und Nebenkosten 14 Tage nach Mietende. Diese Termine dienen der Zahlungsplanung. Sie verschieben keine Leistung in eine andere Jahresprognose. Geschätzte Verbrauchsbeträge sind ausdrücklich gekennzeichnet. Die Planung ändert keine vertraglichen Fristen und keine Buchungs- oder Abrechnungsdaten. Endgültige Verbrauchskosten ersetzen eine Schätzung automatisch.

**Sonstige Vermietungseinnahmen** erfasst zusätzliche, bisher nicht im Zahlungsbuch enthaltene Einnahmen, Rückzahlungen und fachlich begründete Korrekturen. Negative Beträge sind für Rückzahlungen und Korrekturen möglich. Tatsächliche Zahlungen benötigen ein vergangenes oder heutiges Datum und dürfen nicht geschätzt sein. Bereits im Zahlungsbuch enthaltene Beträge dürfen hier nicht erneut erfasst werden.

**Administration → Umsatzüberwachung Vermietung** konfiguriert die drei Grenzwerte, automatische Warnmails sowie Empfänger und optionale CC-Adressen. Es gilt `0 < GELB < ROT < maximale Jahresumsatzgrenze`. Produktive automatische Warnmails sind ausschließlich aus PROD erlaubt. Der SMTP-Testmodus ersetzt alle Empfänger durch die konfigurierte Testadresse und entfernt CC. Gleiche Warnstände werden nicht wiederholt gemeldet; nach einer Rückstufung ist eine neue Warnung möglich.

Die Ampel berechnet sich nach relevanten gespeicherten Änderungen neu. Sie sperrt in dieser Ausbaustufe keine Airbnb-, Homepage- oder manuellen Buchungen. Fehlende Angaben sind keine Nullumsätze; beachte die Hinweise zur Vollständigkeit. Die Umsatzampel ersetzt keine steuerliche Gesamtumsatzermittlung des Vereins. Das **Finanz-Dashboard** verwendet dieselbe Berechnung und trennt zusätzlich Zahlungseingänge, Forderungen, Buchungsstatus und Jahresmieten.

### Verbrauchskosten für eine Buchung erlassen

Wähle beim Bearbeiten der Buchung unter **Verbrauch und Zählerstände** die Option **Verbrauchskosten werden nicht in Rechnung gestellt**. Die Kosten werden weder zum Saldo und zur Umsatzprognose addiert noch als Rechnungspositionen ausgegeben. Miete und andere Zusatzkosten bleiben erhalten. Vor dem Abschluss lässt sich die Option wieder ausschalten; dann gilt die normale Verbrauchsabrechnung. Bereits erfasste Zählerstände werden nicht gelöscht. Bei abgeschlossenen Buchungen ist diese Option gesperrt.

Klicke in der Umsatzampel oder Umsatzüberwachung auf **Zusätzlich erwarteter Umsatz**, um die noch erwarteten Leistungen des ausgewählten Leistungsjahres und Mietobjekts zu sehen. Bereits erbrachte und wertmäßig feststehende Leistungen sind ausgeblendet. Über die Buchungsnummer öffnest du die jeweilige Buchung. **Alle Einnahmen** hebt den Filter wieder auf. Weitere erwartete Einnahmen ohne Buchung bleiben in der Liste enthalten, damit sie den Gesamtbetrag vollständig erklärt.

Bei einem **Zahlungseingang** über Miete oder Nebenkosten genügt der Gesamtbetrag: KC deckt zuerst offene Miete (unter Anrechnung vorhandener Anzahlungen), dann offene Nebenkosten. Es entstehen bei Bedarf zwei Positionen mit demselben Datum und derselben Bemerkung. Ein Überschuss bleibt Mietguthaben. Kaution und Anzahlung werden weiterhin separat erfasst. Unvollständige Nebenkosten müssen vor der Aufteilung des darüber hinausgehenden Betrags geprüft werden. Jahresmieten bleiben nach Kalenderjahr getrennt.

**Anzahlungen für Folgejahresbuchungen:** Tatsächlich eingegangene Anzahlungen zählen im Jahr ihres Zahlungsdatums zu den Zahlungseingängen. Der erwartete Leistungsumsatz bleibt im zugeordneten Mietjahr enthalten. Die Zahlung wird nicht zusätzlich zur Miete als Umsatz gezählt.

### Individuellen Mietpreis vereinbaren

Unter **Mietbereiche / Positionen** kann der **Einzelpreis [Mietbereich] (€)** geändert werden. Er gilt vor Rabatt und je hinterlegter Berechnungseinheit (z. B. Übernachtung oder Jahr); Menge und Dauer werden weiterhin berücksichtigt. Der Preis gilt nur für diese Buchung. **Preisänderung verwerfen** nimmt eine noch nicht gespeicherte Änderung zurück. Bereits gespeicherte Vereinbarungen bleiben bei späteren normalen Änderungen erhalten. **Mietpreise neu berechnen** übernimmt bewusst wieder den Katalog und entfernt noch nicht gespeicherte Preisüberschreibungen.

### Mieter-Mail vor Versand anpassen

Öffne die jeweilige **Nachrichtenvorschau** für Reservierung, Bestätigung, Ablehnung, Stornierung oder Abschluss. **Betreff** und **Mailtext für diesen Versand** sind bearbeitbar. Klicke nach einer Änderung auf **Änderungen übernehmen und neu prüfen**, prüfe die aktualisierte Nachricht und setze die Prüfbestätigung erneut. Erst der anschließende Versandknopf sendet die Mail. Vorlagen bleiben unverändert. Auch vor einer fehlgeschlagenen Versandwiederholung kannst du den Text anpassen; dafür ist weiterhin die Prüfung des Postausgangs und die ausdrückliche Wiederholungsbestätigung erforderlich. Frühere Archivversuche bleiben erhalten. Bereits bestätigte SMTP-Übergaben werden nicht nachträglich geändert.
