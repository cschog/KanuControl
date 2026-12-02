# Was ist neu? – KanuControl 2.8.0

**Quellstand: 2. Dezember 2026 · Client und Server: 2.8.0**

- **Airbnb → KC:** Automatischer Kalenderimport für das Bootshaus mit Anreise ab 1. Januar 2027. Jede Reservierung wird als eine Buchung für **Bootshaus komplett** übernommen; EG mit Wiese und OG werden über die Belegungsregeln gemeinsam gesperrt. Kalendersperren sind keine Buchungen. Der aktivierte Import läuft standardmäßig alle 15 Minuten und lässt sich manuell starten.
- **Offene Airbnb-Aufgaben:** Beim Einstieg in Vermietung öffnet KC direkt eine importierte Buchung mit Handlungsbedarf. Gastname, Personenzahl und Beträge werden ergänzt bzw. geprüft. Erledigte Prüfungen bleiben erledigt; neue Kalenderänderungen erzeugen erneut einen Hinweis. Stornierungen und Konflikte werden zur Prüfung vorgelegt.
- **Mieter direkt anlegen:** In der Buchung nach vorhandenen Mietern suchen oder einen neuen Mieter mit Vor- und Nachnamen anlegen. Der Server prüft erneut auf gleiche Namen. Bei mehreren Treffern ist eine ausdrückliche Auswahl nötig. Adresse und Kontaktdaten lassen sich später unter Mieter ergänzen.
- **JSON-Personenexport und Mitgliederimport:** Exportierte Personen wieder einlesen, vorhandene Einträge abgleichen, Feldunterschiede prüfen und optional einer Veranstaltung zuordnen. Der Importdialog schreibt erst bei der abschließenden Durchführung. Ein mandantenbezogenes Protokoll dokumentiert den Import.
- **Personen- und Vereinsbedienung:** Überarbeitete Auswahl-, Tabellen- und Bearbeitungsabläufe sowie zugehörige Browserprüfungen.
- **Betriebswerkzeuge:** Aktualisierte Backend-Deployment-Einstiege sowie Skripte und Dokumentation für Server-, Wochen-, Monats- und Offline-Backups, Aufbewahrung, Monitoring und Speicherbereinigung. Enthaltene Bestandsanalysen sind historische Betriebsdokumentation, keine auszuführenden Release-Schritte.
- **WordPress:** Buchungsanfrage-ZIP 0.1.20 im Repository; ältere ZIP-Stände und der doppelte Quellordner wurden bereinigt. Die installierte Pluginversion ist unabhängig von der KC-Version zu prüfen.

Server und Client gemeinsam bereitstellen. Neue Migrationen: global `2026-12-02-airbnb-kalender-import.xml` und mandantenbezogen `20261129-02-member-import-audit.xml`. Den Airbnb-Kalenderlink einmalig in der Verwaltung speichern und den Import aktivieren. Der Feed enthält keine vollständigen Gast- oder Preisdaten. Ein Commit, Push oder Git-Tag führt kein Deployment aus und aktiviert keine Backup- oder Infrastrukturänderungen.

---

# Was ist neu? – KanuControl 2.7.0

**Quellstand: 29. November 2026 · Client und Server: 2.7.0**

Release 2.7.0 ergänzt den PDF-Abschlussbericht und vereinheitlicht die Bedienung. Ein Commit, Push oder Release-Tag aktualisiert keine laufende TEST- oder PROD-Installation.

- **Arbeitskontext klar erkennbar:** Die aktive KJFP-Veranstaltung ist dezent blau hervorgehoben. Die Erläuterung liegt am separaten Info-Symbol und verdeckt die geöffnete Auswahl nicht. Nach erfolgreichem Speichern einer Namensänderung wird die Anzeige im Kopf aktualisiert.
- **Einheitliche Dialoge:** Bestätigungen, Hinweise und Namenseingaben verwenden den gemeinsamen MUI-Stil. Das betrifft unter anderem Beitragsstrukturen und Regeln, Fördersätze, KiK-Zuschläge, Rabatte, Zählerstände sowie das Verwerfen ungespeicherter Änderungen. Abbrechen führt die Aktion nicht aus. Nur die Sicherheitsabfrage beim tatsächlichen Schließen oder Neuladen eines Tabs bleibt browsergesteuert.
- **Direkte Fehlerbehebung:** Dokumenthinweise öffnen die passende Bearbeitung. Nach Speicherung oder Abbruch führt die Rückkehraktion zur erneuten Dokumentprüfung.
- **Rückmeldungen:** Der externe Feedback-/Roadmap-Knopf wurde entfernt. Rückmeldungen gehen an die Vereinsadministration oder den Kontakt im Impressum.
- **Abschlussbericht als PDF:** Im Detail einer gespeicherten Veranstaltung lässt sich ein endgültiges Programm bzw. ein Abschlussbericht hochladen, ansehen, herunterladen, ersetzen und entfernen. Eine unverschlüsselte PDF bis 10 MB wird automatisch an neu erzeugte Abrechnungen FM/JEM angehängt. Der Programmentwurf bleibt separat für die Anmeldung; Veranstaltungskopien übernehmen die Abschluss-PDF nicht.
- **Programm-Upload direkt nutzbar:** Die PDF kann auch während der Bearbeitung der Veranstaltungsdaten hochgeladen werden. Beim Aufklappen scrollt der Bereich ins Blickfeld. Änderungen an der PDF werden unabhängig von den Veranstaltungsdaten sofort gespeichert.
- **Verständliche Löschhinweise:** Bei verwendeten Beitragsstrukturen fordert der Hinweis zum Ändern der Veranstaltungszuordnung auf. Archivieren behält bestehende Zuordnungen.
- **Dev-Anmeldung:** Der Frontend-Port bleibt fest auf 5173; bei belegtem Port stoppt Vite, statt auf eine für Keycloak ungültige Rücksprungadresse auszuweichen.
- **Hilfe aktualisiert:** Hilfeübersicht, Modulhandbücher, Homepage-Anbindung, Über-Seite, Datenschutz und Impressum sind mit dem aktuellen Funktionsstand abgeglichen. Die Anleitung zur Homepage nennt das im Repository vorhandene WordPress-ZIP-Paket 0.1.19; die tatsächlich installierte Version ist getrennt zu prüfen.

Für die Programm-PDF ist die neue mandantenbezogene Datenbankmigration `20261129-01-veranstaltung-programm` erforderlich. Beim nächsten Serverstart wird sie über den vorhandenen Liquibase-Ablauf eingespielt. Es wurde kein Deployment nach TEST oder PROD ausgeführt.

---

# Was ist neu? – KanuControl 2.6.1

**Quellstand: 29. November 2026 · Client und Server: 2.6.1**

- Die Gestaltung des KJFP-Startmenüs folgt jetzt deutlicher der Skizze aus dem MKV-Feedback: drei eingerahmte Bereiche mit zentrierten Überschriften und einer gemeinsamen, begrenzten Inhaltsbreite.
- Basisdaten stehen ab Tabletbreite in zwei Spalten, Dokumente und Verwaltung ebenfalls. Die drei Finanzschritte stehen am Desktop in einer Arbeitsfolge nebeneinander. Auf Smartphones ordnen sich die Funktionen untereinander an.
- Die aktive Veranstaltung steht am Desktop rechts im Kopfbereich, getrennt von Logo, Mandant und Versionsangaben. Auf Smartphone und Tablet erhält die suchbare Auswahl eine volle Zeile.
- Die bestehenden Farben, Bezeichnungen, Berechtigungen, Fehlernavigation und Aktivierungslogik bleiben erhalten.

Keine neue Datenbankmigration. Für TEST vorbereitet; kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.6.0

**Quellstand: 29. November 2026 · Client und Server: 2.6.0**

- Das KJFP-Startmenü gliedert sich in **Basisdaten**, **Finanzen** sowie **Konfiguration und erzeugte Dokumente**.
- Die aktive Veranstaltung ist im Kopfbereich deutlich gekennzeichnet und lässt sich dort durchsuchen und wechseln. Die Auswahl gilt weiterhin für alle Benutzer des Mandanten. Bearbeitungen werden vor dem Wechsel geschützt.
- Dokumentprüfungen bieten **Fehler beheben**: Betroffene Personen, Vereine und Veranstaltungen öffnen sich direkt zur Bearbeitung. **Zurück zur Validierung** kehrt zum Dokument zurück und prüft die Angaben erneut.
- Verwendete Beitragsstrukturen melden beim Löschen einen verständlichen fachlichen Konflikt. Nicht verwendete Strukturen werden einschließlich ihrer Regeln gelöscht. **Archivieren** blendet Strukturen für neue Zuordnungen aus; vorhandene Zuordnungen und Berechnungen bleiben erhalten. Archivierte Strukturen lassen sich filtern und reaktivieren.

Keine zusätzliche Liquibase-Migration erforderlich: Das vorhandene Aktiv-Kennzeichen wird wiederverwendet. Client und Server gemeinsam für TEST bereitstellen. Kein Deployment nach PROD ausgeführt.

---

# Was ist neu? – KanuControl 2.5.2

**Quellstand: 20. November 2026 · Client und Server: 2.5.2**

- Bei Buchungen ohne vereinbarte oder erfasste Kaution entfallen leere Kautionspositionen, Kautionshinweise und entsprechende Zusätze in der Abrechnungsübersicht. Auch ein älteres Konfigurationskennzeichen erzeugt keine Nullzeilen mehr. Bereits erfasste Kautionseingänge und Rückzahlungen bleiben sichtbar, auch nach Deaktivierung oder vollständiger Erstattung.
- Gespeicherte Buchungen bieten im Kopf und in der unteren Aktionsleiste **Zur Abrechnung** – auch im Status **Bestätigt**. Der Aufruf öffnet die bestehende Abrechnung der Buchung, ohne ihren Status zu ändern oder eine Zahlung zu erzeugen. Bei ungespeicherten Änderungen muss zunächst gespeichert oder abgebrochen werden.
- In der Zahlungserfassung wird „Kaution“ nur angeboten, wenn ein vereinbarter Kautionsbetrag oder bestehende Kautionsbewegungen vorliegen.

Keine zusätzliche Datenbankmigration erforderlich. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.5.1

**Quellstand: 20. November 2026 · Client und Server: 2.5.1**

- Die Abrechnungsübersicht bietet jetzt wie die Buchungsübersicht kombinierbare Filter für **Mietobjekt**, **Jahr** und **Status**. Der bisherige Zusatzfilter für nicht ausgeglichene Salden bleibt erhalten und berücksichtigt auch offene Rückzahlungen.
- Mietobjekte werden anhand ihrer eindeutigen Zuordnung gefiltert, auch wenn mehrere Objekte denselben Namen tragen. Das Jahr richtet sich wie bei Buchungen nach dem Mietbeginn.
- Die Filterauswahl bleibt im Link gespeichert, beim Neuladen und nach einer Zahlungserfassung erhalten. Direkt aufgerufene, ausgeblendete Buchungen lassen sich über „Buchung anzeigen“ wieder einblenden.
- Die Filter sind auch auf kleinen Bildschirmen nutzbar. Es ist keine zusätzliche Datenbankmigration nötig. Client und Server müssen gemeinsam aktualisiert werden, damit die Abrechnungsdaten die Mietobjekt-ID enthalten.

Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.5.0

**Quellstand: 20. November 2026 · Client und Server: 2.5.0**

## Mietobjekte flexibel abrechnen

- Gas, Strom und Wasser lassen sich je Mietobjekt unabhängig aktivieren. Buchungen ohne Verbrauch benötigen keine Zählerstände und können ohne Verbrauchswarnungen abgeschlossen werden.
- Kaution und Anzahlung können je Mietobjekt ein- oder ausgeschaltet werden. Die Buchungsmaske zeigt die relevanten Felder. Bestehende Buchungsvereinbarungen und Zahlungen bleiben bei späteren Konfigurationsänderungen erhalten.
- Tages-, Zeitraum-, Buchungs- und Jahrespreise verwenden weiterhin die vorhandene Preis- und Abrechnungslogik. Mehrere Mietbereiche können gemeinsam abgerechnet werden.

## Jahresmieten und wiederkehrende Mietverhältnisse

- Einzelne Jahresbuchungen besitzen ein eigenes Mietjahr, unabhängig von der Buchungsnummer. Der Jahrespreis richtet sich nach dem Preisstand am 1. Januar des Mietjahrs.
- Unter **Mietobjekte → Mietverhältnisse** können dauerhafte Verträge mit Mietbereichen, Mieter, optionalem Veranstalter sowie Beginn und optionalem Ende verwaltet werden. Wiederkehrende Vermietungen müssen am Mietobjekt freigegeben sein.
- Jede Jahresperiode erhält eine eigene Buchung mit gespeicherten Preisen, zugeordneten Zahlungen und Abrechnung. Eine Übersicht zeigt Miete, offenen Betrag oder Guthaben und Status und öffnet die jeweilige Buchung.
- Wiederholte Periodenerzeugung legt dasselbe Vertragsjahr nicht doppelt an. Beendete Mietverhältnisse erzeugen keine neuen Perioden. Die automatische Vorbereitung des nächsten Jahres bleibt standardmäßig deaktiviert und benötigt eine ausdrückliche Freigabe je Umgebung und Mandant; dabei werden keine E-Mails versendet.
- Neue Jahresperioden berücksichtigen ihre zugeordneten Kosten und Zahlungen unabhängig vom Zahlungsdatum. Bei konfiguriertem Verbrauch wird dieser zuerst über die reguläre Schlussabrechnung festgestellt. Die bisherige kalenderjährliche Zahlungszuordnung älterer unbefristeter Buchungen bleibt erhalten.

## Bankverbindungen einmal zentral pflegen

- Primäres und sekundäres Konto werden für alle Mietobjekte eines Mandanten gemeinsam unter **Verwaltung → Preise & Kosten → Bankverbindungen** gepflegt. Die Kontoeingaben entfallen am Mietobjekt.
- Die Auswahl der Bankverbindung bleibt je Buchung erhalten. Neue Vorschauen und künftig erzeugte Dokumente verwenden die zentrale Konfiguration; bereits gespeicherte PDFs werden nicht verändert.
- Eindeutige bisherige Konten werden bei der Migration übernommen. Bei abweichenden Bankdaten zeigt die Verwaltung die bisherigen Konten mit ihren Quellen an und verlangt eine ausdrückliche Auswahl und Bestätigung. Bis zur Klärung ist die betroffene Bankrolle bei kostenpflichtigen Direktbuchungen gesperrt. Die Quelldaten und bestehenden Buchungsauswahlen bleiben erhalten.

## Dokumente und Bestand erhalten

- Frühere Rechnungsfassungen bleiben erhalten. Ersetzte erzeugte oder manuell importierte Dokumentfassungen werden vor der Ersetzung im vorhandenen Archiv gesichert.
- Festgestellte Jahresabrechnungen werden nicht durch erneutes Feststellen überschrieben. Vorschauen mit aktuellen Buchungsdaten bleiben möglich.
- Bestehende Bootshausabläufe, Zahlungsverwaltung und Dokumentvorlagen werden weiterverwendet.

**Hinweis für den Betrieb:** Beim regulären Serverstart werden die neuen Tenant-Migrationen `20261120-01-flexible-vermietung.xml` und `20261120-02-zentrale-bankverbindungen.xml` ausgeführt. Vorhandene Verbrauchszuordnungen werden berücksichtigt; es werden nicht pauschal alle Verbrauchsarten aktiviert. Bei widersprüchlichen alten Bankdaten ist anschließend eine Klärung in der zentralen Verwaltung erforderlich. Diese Versionsanhebung führt selbst kein Deployment und keine produktive Datenbankmigration aus.

---

# Was ist neu? – KanuControl 2.4.1

**Quellstand: 19. November 2026 · Client und Server: 2.4.1**

- Unbefristete Buchungen erhalten einen eigenen Jahresabschluss. Die Jahresabrechnung kann jederzeit im laufenden Kalenderjahr erstellt werden, wenn die Buchung im Abrechnungsjahr beginnt oder bereits läuft. Buchungsstatus, fehlendes Enddatum und Kalenderbelegung bleiben erhalten.
- Eine Vorschau zeigt die vereinbarte Miete und die Mietzahlungen/Anzahlungen mit Zahlungsdatum im Abrechnungsjahr. Es erfolgt keine zeitanteilige Kürzung. Kaution und Verbrauchskosten sind nicht Teil der Jahresabrechnung; der Jahresabschluss löst keine Rückzahlung und keine E-Mail aus.
- Für jedes Jahr gibt es ein aktuelles Dokument. Eine erneute Erstellung ersetzt das PDF desselben Jahres, etwa nach einer Zahlungskorrektur. Abrechnungen anderer Jahre bleiben getrennte Jahresabschlüsse. Airbnb und „Ohne Abrechnung“ erhalten einen Jahresabschluss ohne PDF.
- Reservierungen können ohne Bankdaten und ohne Bestätigungsmail bestätigt werden. Die Kaution wird auch bei kurzfristiger Stornierung vollständig zur Rückzahlung berücksichtigt; bereits erfolgte Erstattungen werden abgezogen. Der alte Status „Anfrage“ erscheint nicht im Buchungskalender.
- Ergänzt die Vermietungsabläufe: Homepage-Reservierung mit separater Eingangsbestätigung, Wiederherstellung stornierter Buchungen als bestätigt, Zahlungskorrekturen auch nach Abschluss sowie Stammdaten-Zusammenführung.

Beim Serverstart wird die zusätzliche Mandantenmigration `20261119-02-jahresabrechnung.xml` für die getrennten Jahresabrechnungen ausgeführt. Bestehende Abschlussrechnungen bleiben erhalten. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.3.2

**Quellstand: 17. November 2026 · Client und Server: 2.3.2**

- Die Verbrauchsabrechnung wählt je Mietobjekt und Verbrauchsart genau den Preis, dessen Zeitraum den Anreisetag enthält. Dieser Preis gilt für den gesamten Aufenthalt.
- Historische Preise dürfen als getrennte Positionen erfasst bleiben. Positionen mit früheren oder späteren Zeiträumen werden automatisch ausgelassen; ein Zusammenführen ist nicht nötig. Mehrere Preiszeiträume innerhalb einer Position werden weiterhin unterstützt.
- Aktiv-Schalter und Aktiv-Status entfallen bei Verbrauchskosten. Auch bisher inaktive Preise werden anhand ihrer Zeiträume berücksichtigt.
- Fehlende oder sich überschneidende Preise werden je Verbrauchsart verständlich gemeldet und verhindern eine unvollständige oder doppelte Abrechnung. Bezeichnung und Mengeneinheit machen aus überlappenden Preisen keine getrennten Verbrauchsarten.
- Abgeschlossene Buchungen behalten ihre gespeicherten Verbrauchskosten. Die Prüfung der zur Buchung gehörenden Zählerstände bleibt bestehen.

Es ist keine zusätzliche Datenmigration nötig. Bestehende Preiszeiträume können unverändert verwendet werden. Sind bisher inaktive doppelte Einträge vorhanden, müssen deren Zeiträume bereinigt werden. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.3.1

**Quellstand: 17. November 2026 · Client und Server: 2.3.1**

In der Verbrauchskostenverwaltung werden alle hinterlegten Preise mit ihrem Gültigkeitszeitraum angezeigt. Damit bleiben historische und zukünftige Preise auch ohne aktuell gültigen Preis direkt in der Übersicht und auf Mobilgeräten sichtbar.

Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.3.0

**Quellstand: 17. November 2026 · Client und Server: 2.3.0**

- Verbrauchspreise lassen sich mit Gültigkeitsbeginn und optionalem Enddatum verwalten, auch rückwirkend. Neue Zeiträume begrenzen unveränderte Nachbarzeiträume automatisch.
- Für die gesamte Buchung gilt der Preis am Anreisetag. Fehlende Preise werden in der Vorschau angezeigt und verhindern den Abschluss.
- Abgeschlossene Buchungen verwenden ihre gespeicherten Verbrauchskosten. Kostenlose Buchungen behalten ihre Verbrauchswerte für Auswertungen ohne Kostenforderung.
- Vorhandene Preise werden bei der nächsten Mandantenmigration ab dem 1. Januar 0001 übernommen; bestehende Abrechnungssnapshots bleiben erhalten.
- Fördersätze, KiK-Zuschläge und Fahrkosten-Konfiguration stehen unter Administration. Die entsprechenden KJFP-Reiter entfallen.

Diese Versionsnummer bezeichnet den vorbereiteten Quellstand. Es wurde kein Deployment ausgeführt. Die tatsächlich laufenden Versionen stehen im Kopfbereich der Anwendung.

---

# Was ist neu? – KanuControl 2.2.2

**Dokumentationsstand: 13. November 2026 · Client und Server: 2.2.2**

## KJFP: Programmentwurf und Anmeldung

- Veranstaltungsdaten und Programmentwurf stehen in zwei unabhängig aufklappbaren Bereichen.
- Der optionale Programmentwurf unterstützt Überschrift, Fett/Kursiv, Listen, Absätze und Zeilenumbrüche und wird gemeinsam mit der Veranstaltung gespeichert.
- Die Anmeldung übernimmt den gespeicherten Entwurf nach den beiden vorhandenen Formularseiten; längere Programme erhalten weitere Seiten.
- Fahrkosten werden in der vorgesehenen Formularzeile ausgegeben. Kultur / Programm wird unter „Sonstige Kosten“ berücksichtigt und fließt in die Gesamtsumme ein.

## KJFP: Kopieren mit eigener Planung

- Beim Kopieren einer KJFP-Veranstaltung entsteht eine eigene Planung im Status „In Bearbeitung“.
- Teilnehmerzahlen, Beiträge, Preise, Kostenansätze und Planungspositionen werden übernommen. Automatische Beträge werden für die neuen Veranstaltungsdaten neu berechnet.
- Auch Unterkunft, Verpflegung, Ort, Beitragsstruktur, Beschreibung, Gebühreneinstellungen und Programmentwurf werden übernommen.
- Die Vorlage bleibt als eigene Planung erhalten. Teilnehmerlisten, Abrechnung und Belege werden nicht kopiert.
- Bei manueller Änderung des Teilnehmer- oder Mitarbeiterbeitrags wird „Beitragsvorschlag übernehmen“ in der Simulation wieder aktiv.

## Vermietung: Bedienung und Dokumente seit 2.1.1

Die aktuellen Versionen ergänzen die ältere Hilfe insbesondere um:

- Getrennte Mieter- und Veranstalterverwaltung.
- Sieben aufklappbare Buchungsbereiche und eine erreichbare Aktionsleiste; Löschen steht unter „Weitere Aktionen“.
- Jahresfilter nach Mietbeginn in der Abrechnung und überarbeitete Tabellen- und Formularbedienung.
- Vorschau, Speichern/Ersetzen, PDF-Import und manuellen Versand von Buchungsdokumenten unabhängig von Statusaktionen.
- Simulationsabrechnungen mit eindeutiger Entwurfskennzeichnung, frühere Buchungsnummern und nachvollziehbares Versandarchiv.
- Direkten Statusmail- und Dokumentversand über KC-SMTP. WordPress übernimmt weiterhin die erste Eingangsbestätigung.

## Qualität und Versionsanzeige

Der Produktionsbuild des Clients und der vollständige Server-Testlauf für 2.2.2 sind erfolgreich. Von 829 Testfällen wurden 814 ausgeführt und 15 optionale PostgreSQL-Integrationstests mangels gesonderter Testdatenbank-Konfiguration übersprungen; es gab keine Fehler oder fehlgeschlagenen Prüfungen.

Die tatsächlich laufenden Frontend- und Backend-Versionen stehen im Kopfbereich. Der dokumentierte Quellstand sagt nicht aus, ob eine Installation bereits aktualisiert wurde.

[Bedienungsanleitung KJFP](/info/bedienungsanleitung-kjfp.md) · [Bedienungsanleitung Vermietung](/info/bedienungsanleitung-vermietung.md) · [Bedienungsanleitung Fahrten](/info/bedienungsanleitung-fahrten.md) · [Homepage-Anbindung](/info/homepage-anbindung.md)

---

# Frühere Versionshinweise

Die folgenden Angaben dokumentieren den damaligen Stand und sind keine Beschreibung des aktuellen Prüfstands.

# Was ist neu? – KanuControl 2.1.1

**Veröffentlicht: 6. November 2026**

## Fahrten und gemeinsame Veranstaltungsverwaltung

- Neues Fahrtenmodul mit Fahrten, Gewässern, Kanus, Lizenzen und Besatzungen.
- Veranstaltungen und Teilnehmer werden gemeinsam verwaltet; KJFP und Fahrten verwenden dieselben Stammdaten.
- KJFP-Zuordnungen lassen sich getrennt von der allgemeinen Teilnahme verwalten.
- In Abrechnungsbuchungen kann der KJFP-Anteil getrennt vom Gesamtbetrag erfasst werden.

## Vermietung und Homepage

- Statusmails werden direkt vom KC-Backend über SMTP versendet; ein Testmodus kann Nachrichten an eine festgelegte Testadresse umleiten.
- WordPress übernimmt weiterhin die Eingangsbestätigungen, fragt aber keine Statusmail-Aufträge mehr ab.
- Verbrauchsabrechnungen berücksichtigen auch Buchungen am selben Tag und suchen zeitlich getrennte Anfangs- und Endablesungen.
- Hinweise zu Ablesungen außerhalb des Buchungszeitraums sowie Buchungs- und Finanzansichten wurden überarbeitet.

## Prüfstand

Der Frontend-Produktionsbuild ist erfolgreich. Der Backend-Testlauf umfasst 455 Tests: 452 erfolgreich, zwei fehlgeschlagene Prüfungen im Finanzdashboard und einen Fehler durch eine fehlende Testabhängigkeit im AbrechnungSynchronisationsServiceTest. Der Stand ist damit nicht vollständig fehlerfrei getestet.

## Betrieb und Aktualisierung

Frontend und Backend tragen die Version 2.1.1. Für den direkten Mailversand müssen die SMTP-Umgebungsvariablen des Backends eingerichtet werden; die Konfiguration ist in der Infrastruktur-Dokumentation beschrieben.

Die enthaltenen Liquibase-Migrationen erweitern Veranstaltungen und Teilnehmer, legen die Fahrtenstrukturen an und entfernen das Feld für geschätzte Geburtsdaten. Vor der Bereitstellung ist eine Datenbanksicherung erforderlich; die entfernten Kennzeichnungen werden bei einem Rollback nicht wiederhergestellt.

---

# Was ist neu? – KanuControl 2.1.0

**Dokumentationsstand: 3. November 2026**

## Zwei Bedienungsanleitungen

Die Hilfe unterscheidet jetzt klar zwischen **KJFP** und **Vermietung**. Beide Anleitungen stehen direkt im Menü **Hilfe & Info**. Die bisherige allgemeine Hilfe dient als Einstieg; Kapitel und weiterführende Anleitungen lassen sich im Hilfefenster öffnen.

- [Bedienungsanleitung KJFP](/info/bedienungsanleitung-kjfp.md)
- [Bedienungsanleitung Vermietung](/info/bedienungsanleitung-vermietung.md)
- [Einrichtung der Homepage-Anbindung](/info/homepage-anbindung.md)

## Vermietung

- Mieterverwaltung, Buchungsnummern nach Anreisejahr und Teilnehmerangaben.
- Direkt- und Airbnb-Buchungen mit getrennten Freigaben und Mietpreisen.
- Checkbox ohne Mengenfeld bei Bestand 1; Mengenfeld bei größerem Bestand.
- Mietbereichsvoraussetzungen und gemeinsame Belegungsressourcen.
- Anzahlung, Kaution, Miete, Verbrauchskosten und zugehörige Finanzbewegungen.
- Sperrzeiten je Mietobjekt, ganztägig oder mit Uhrzeit, einschließlich Konfliktprüfung.
- Homepage-Anfrageformular und kompakter Bootshauskalender mit tatsächlichen Belegungszeiten, Buchungsnummern und Sperrbalken.
- KC → Airbnb als geschützter iCal-Link für das ganze Bootshaus mit EG und OG. Reservierte und bestätigte Buchungen sowie Sperrzeiten werden berücksichtigt. Auch der Abreisetag wird bei Vermietungen für Airbnb vollständig gesperrt.

Der Homepagekalender zeigt weiterhin die genauen Uhrzeiten. Die zusätzliche Sperrung des Abreisetags für Airbnb verändert nicht die Miettage oder die gespeicherten Buchungszeiten in KC.

## KJFP

Die Anleitung zu Vereinen, Personen, Veranstaltungen und Teilnehmern sowie zu Simulation, Planung, Beiträgen, Abrechnung, Fahrkosten, Konten, Finanzausgleich und Dokumenten ist jetzt als eigener Leitfaden aufbereitet. Kapitelnummern und Zahlungsweg-Erklärungen wurden überprüft und überarbeitet.

## Orientierung

Die Reiter **Sperrzeiten** und **Airbnb-Export** stehen rechts in der Vermietungsverwaltung. Die Reiterleiste lässt sich horizontal verschieben.

Die Hinweise beschreiben den aktuellen Quellstand. Ein neu bereitgestelltes Frontend muss geladen sein, damit neue Menüeinträge und Hilfetexte sichtbar werden. Die tatsächlich laufenden Versionen stehen im Kopfbereich.

[Zur Hilfeübersicht](/info/bedienungsanleitung.md)
