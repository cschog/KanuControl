# Datenschutz

**Dokumentationsstand: 10. Dezember 2026 · Version: KanuControl 2.9.9**

## Verantwortlichkeit und Kontakt

KanuControl unterstützt Vereine und Verbände bei Veranstaltungen, KJFP-Abrechnungen, Fahrten und Vermietung. Über Zwecke, Umfang und Berechtigungen für die Vereinsdaten entscheidet der jeweils verantwortliche Verein bzw. die verantwortliche Organisation. Ansprechpartner für Auskunft, Berichtigung und Löschung ist zunächst diese Organisation.

Der Kontakt des im Projekt benannten Anbieters und technischen Betreibers steht im [Impressum](/info/impressum.md). Technischer Betrieb und Verantwortung für die fachlich erfassten Vereinsdaten sind zu unterscheiden. Einzelheiten einer Auftragsverarbeitung richten sich nach der tatsächlich vereinbarten Leistung.

Diese Seite beschreibt die Softwarefunktionen. Die verantwortliche Organisation muss sie um die für ihre konkrete Verarbeitung geltenden Angaben ergänzen, insbesondere Rechtsgrundlagen, konkrete Empfänger und Speicherdauern. Maßgeblich sind die tatsächliche Installation und Nutzung, nicht allein eine Versionsnummer. Hinweise zu den Informationspflichten bietet die [Datenschutzaufsicht zu Artikel 13 und 14 DSGVO](https://www.datenschutz.sachsen.de/informationspflichten.html).

## Verarbeitete Daten und Zwecke

Je nach freigeschalteten Modulen und Nutzung werden insbesondere folgende Angaben verarbeitet:

- Personen und Mitglieder: Namen, Geburtsdaten, Geschlecht, Anschrift, Kontaktangaben, Vereinszugehörigkeiten, Funktionen und Rollen.
- Veranstaltungen und KJFP: Veranstaltungsdaten, Teilnehmer und Leitung, Programmentwürfe, Angaben zur eFZ-Gültigkeit, Förderung, Beiträge und Zahlungsnachweise.
- Finanzen: Bankname, IBAN und BIC, Zahlungen, Rückzahlungen, Reisekosten, Belege, Finanzgruppen und Abrechnungen.
- Fahrten: Gewässer, Strecke, Kilometer, Kanus, Besatzungen und Lizenzen.
- Vermietung: Mieter und Veranstalter, Buchungen, Teilnehmerzahlen, Bemerkungen, Kautionen, Schäden, Zählerstände und Verbrauchskosten. Bei eingerichteter Zähleranbindung können Messwerte und Zeitstempel automatisch übernommen werden.
- Dokumente und Kommunikation: hochgeladene Dateien, gespeicherte PDFs, Empfängeradressen, Nachrichtentexte, Anhänge und Versandnachweise.
- Betrieb: Benutzerkonten, Rollen, Anmelde-, Sitzungs- und Auditdaten im Umfang der eingerichteten Funktionen. Beim Zugriff entstehen zudem technische Verbindungsdaten, beispielsweise bei Anwendungsserver, Reverse Proxy und Anmeldedienst.

Diese Funktionen dienen der Organisation von Vereinsaktivitäten, Förderung und Abrechnung, Vermietung und Kommunikation sowie Benutzerverwaltung, Nachvollziehbarkeit und technischem Betrieb. Erfasse nur die für den jeweiligen Zweck benötigten Angaben und achte besonders bei Bemerkungen, Programmentwürfen, Abschlussberichten und hochgeladenen Belegen auf deren Inhalt.

## Berechtigungen und Arbeitskontext

Die Anmeldung erfolgt über den eingerichteten Keycloak-Dienst. Zusätzliche Anmeldefaktoren wie OTP hängen von dessen Konfiguration ab. Der Zugriff wird durch Rollen und die Mandantenzuordnung begrenzt. Vereinsdaten werden in getrennten Datenbankschemas geführt; die Trennung ersetzt keine sorgfältige Vergabe der Zugriffsrechte.

Die aktive KJFP-Veranstaltung ist ein gemeinsamer Arbeitskontext des Mandanten. Ihr Wechsel ändert die Auswahl für andere Benutzer desselben Mandanten, aber nicht die Mandantenzuordnung. Fehlerlinks öffnen Datensätze im Rahmen der vorhandenen Berechtigungen. Die Anzeige einer Person im Header oder in einer Fehlermeldung ist keine öffentliche Freigabe.

## Übertragung an andere Systeme und Empfänger

Je nach Einrichtung werden Daten an die berechtigten Empfänger eines Vorgangs und die eingesetzten Systeme übermittelt. Dazu zählen beispielsweise der Anmeldedienst, der konfigurierte Maildienst, die Vereins-Homepage und Empfänger von Förderunterlagen, Abrechnungen oder Belegen. Der Betreiber muss die tatsächlich verwendeten Dienstleister und Empfänger benennen.

### Homepage und Kalender

Die WordPress-Anbindung überträgt Anfragen an KC. Das Formular kann Kontaktdaten, Anschrift, Teilnehmerzahlen, Bemerkungen und optionale Bankangaben erfassen. Die Verarbeitung der Homepage einschließlich ihrer eigenen Cookies und Protokolle muss in deren Datenschutzhinweisen erläutert werden.

Der freigegebene öffentliche Bootshauskalender kann **Buchungsnummern und vollständige Mieternamen** in Tagesdetails, Tooltips und zugänglichen Beschriftungen anzeigen. Diese Informationen sind für Homepagebesucher abrufbar; ein Tooltip macht sie nicht vertraulich. Kontakt- und Bankdaten sowie interne Sperrgründe gehören nicht zur öffentlichen Kalenderdarstellung. Prüfe diese Veröffentlichung vor der Freischaltung.

Der separate Airbnb-Kalenderexport enthält Belegungstitel wie **Belegt** und **Gesperrt**, keine Mieternamen oder Buchungsnummern. Der geheime Kalenderlink ermöglicht den Abruf und muss entsprechend geschützt werden.

### E-Mail und gespeicherte Dokumente

Das endgültige Programm bzw. der Abschlussbericht kann als PDF bei einer Veranstaltung in der mandantenbezogenen Datenbank gespeichert werden. Berechtigte KJFP-/Admin-Benutzer können die Datei ansehen, herunterladen, ersetzen oder entfernen. Bei der Erzeugung einer KJFP-Abrechnung wird die gespeicherte PDF angehängt; beim endgültigen Löschen der Veranstaltung wird die zugehörige Datei entfernt. Bereits heruntergeladene oder weitergegebene Abrechnungen werden dadurch nicht verändert.

Beim ausdrücklichen Versand werden Nachricht und ausgewählte Anhänge an die geprüften Empfänger übergeben. KC kann Nachrichten, Anhänge und Versandinformationen zur Nachvollziehbarkeit archivieren. Die erste Eingangsbestätigung einer Homepage-Anfrage wird durch WordPress verarbeitet; KC-Statusnachrichten und manueller Dokumentversand nutzen die KC-Mailkonfiguration.

Testmodi können Nachrichten an konfigurierte Testadressen umleiten. Eine Testumgebung oder ein Testempfänger anonymisiert die enthaltenen Personen- und Buchungsdaten nicht automatisch.

### Externe Ressourcen und Links

Das Logo im Anwendungskopf wird im aktuellen Quellstand von **i.ibb.co** geladen. Dabei stellt der Browser eine Verbindung zu diesem externen Anbieter her; technische Verbindungsdaten können dort verarbeitet werden. Auch die Anmeldung kann auf einem getrennten Keycloak-Host erfolgen. Beim Öffnen externer Links wird die jeweilige Zielseite aufgerufen.

Der frühere externe Feedback-/Roadmap-Knopf ist mit Release 2.7.0 entfernt. Es wird dort keine Featurebase-Verlinkung mehr angeboten.

## Speicherung im Browser

KC speichert bestimmte Bedienvorgaben lokal, beispielsweise den gewählten Verwaltungsreiter und zuletzt verwendete Referenzobjekte bei Dokumentaufnahmen. Die installierbare Web-App kann Anwendungsdateien zwischenspeichern. Hilfeseiten werden beim Öffnen neu angefordert. Für die Anmeldung können Sitzungscookies des eingerichteten Anmeldedienstes verwendet werden.

Lokale Vorgaben können nach einer Abmeldung erhalten bleiben. Auf gemeinsam genutzten Geräten nach der Arbeit abmelden und gespeicherte Browserdaten bei Bedarf entfernen. Das Löschen lokaler Daten entfernt keine serverseitigen Vereins-, Buchungs- oder Abrechnungsdaten.

## Aufbewahrung, Archivierung und Löschung

Die verantwortliche Organisation legt Speicherdauern und Löschverfahren nach Verarbeitungszweck, geltenden Pflichten und ihrer tatsächlichen Betriebskonfiguration fest. Dazu gehören auch gespeicherte Belege und PDFs, Versandnachweise, Protokolle und Sicherungskopien. Ein bloßer Softwarewechsel oder das Abmelden löscht diese Daten nicht.

**Archivieren** bzw. **Deaktivieren** blendet Datensätze für neue Vorgänge aus, erhält aber bestehende Verwendungen. Das gilt beispielsweise für verwendete Beitragsstrukturen. Eine Archivierung erfüllt daher nicht automatisch eine Anforderung zur Löschung personenbezogener Daten. Bestehende Referenzen und zulässige Aufbewahrung müssen vor einer Löschung geprüft werden.

## Rechte betroffener Personen

Im Rahmen der jeweils geltenden Voraussetzungen bestehen insbesondere Rechte auf Auskunft, Berichtigung, Löschung, Einschränkung der Verarbeitung, Datenübertragbarkeit und Widerspruch. Soweit eine Verarbeitung auf Einwilligung beruht, kann diese für die Zukunft widerrufen werden. Außerdem besteht ein Beschwerderecht bei der zuständigen Datenschutzaufsicht.

Wende dich zur Ausübung dieser Rechte an die verantwortliche Organisation. Eine verständliche Übersicht bietet die [Datenschutzaufsicht zu Betroffenenrechten](https://www.datenschutz.sachsen.de/meine-rechte.html).

## Betriebssicherheit und installationsbezogene Angaben

Berechtigungen, verschlüsselte Kommunikation im bereitgestellten Betrieb, Sicherungskopien, deren Aufbewahrung und die technischen Schutzmaßnahmen müssen zur tatsächlichen Installation passen. Die lokale Entwicklung kann über HTTP erfolgen; daraus folgt keine Zusicherung über die Sicherheit einer veröffentlichten Instanz.

Die konkrete Rechtsgrundlage, Empfängerliste, Aufbewahrungsfristen und gegebenenfalls ein Datenschutzbeauftragter lassen sich nicht vollständig aus dem Quellcode ableiten. Diese Angaben sind durch den Verantwortlichen für die betreffende Installation bereitzustellen. Diese Seite enthält dafür keine erfundenen Fristen oder Dienstleisterzusagen.

[Impressum](/info/impressum.md) · [Hilfeübersicht](/info/bedienungsanleitung.md)


## Airbnb-Kalenderimport

Der optionale Import speichert den vertraulichen Kalenderlink serverseitig sowie Reservierungskennung, Zeitraum und KC-Zuordnung. Er benötigt kein Airbnb-Passwort. Der Link wird nicht über die Konfigurationsantwort zurückgegeben. Vollständige Gast- und Preisdaten werden nicht aus dem Kalender bezogen. Der Zugriff auf Verwaltung und Prüfaufgaben ist auf ADMIN und VERMIETUNG beschränkt.
