# Was ist neu? – KanuControl 2.11.3

**Release: 29. Dezember 2026 · Client und Server: 2.11.3**

Bugfix-Release für Umsatzampel und Finanz-Dashboard:

- **Gemeinsame Jahresprognose:** Beide Ansichten verwenden dieselbe zentrale Berechnung für Mieten, Verbrauchserwartungen und jährliche Mietverhältnisse. Bei identischem Jahr und Mietobjekt stimmen die Prognosen überein.
- **Getrennte Kennzahlen:** Tatsächlicher Leistungsumsatz, Zahlungseingänge, offene Forderungen, bestätigte Buchungen, Reservierungen und Jahresmieten bleiben einzeln nachvollziehbar. Kautionen, Rückzahlungen und Korrekturen werden berücksichtigt; Rechnungen und Zahlungen erzeugen keinen doppelten Umsatz.
- **Dauermieten und Jahresabrechnungen:** Unbefristete und langfristige Jahresmieten erscheinen auch in späteren Mietjahren. Vorhandene Jahresabrechnungen ersetzen das jeweilige Soll. Fehlende Jahresperioden werden anhand der letzten bekannten Miete als Schätzung ausgewiesen. Neue Jahresabrechnungen speichern ihren festgestellten Betrag; historische Daten werden nicht rückwirkend verändert.
- **Details direkt öffnen:** Die gesamte Kennzahlenkachel öffnet einen Dialog. Von jeder vorhandenen Buchung führen getrennte Schaltflächen direkt zur Abrechnung oder zur Buchung. Rückkehr und Neuladen erhalten Jahr, Mietobjekt und Kennzahl. Ältere Dauermieten werden beim Öffnen nicht durch den Jahresfilter ausgeblendet.
- **Bezahlte Abschlüsse richtig einordnen:** Abgeschlossene Buchungen erscheinen nicht als bestätigte Restplanung. Zeitanteile einer bereits bezahlten Jahresmiete sind keine offenen Zahlungen. Abgeschlossene Tagesbuchungen werden trotz gleichem An- und Abreisetag als erbrachte Leistung erkannt. Zahlungsstand und vorhandener Abrechnungsbeleg werden getrennt benannt.
- **Desktop und Handy:** Auswahl aller oder einzelner Mietobjekte, Jahresdiagramm, Monatsübersicht und mobil lesbare Einzelpositionen. Die Ampelfarbe bewertet eindeutig die Jahresprognose.

Die Tenant-Migration `20261229-01-vermietung-umsatz-snapshot.xml` ergänzt die optionale Spalte `umsatz_betrag` für neue Abrechnungssnapshots. Alte Abrechnungen ohne Betragssnapshot und nicht eindeutig zuordenbare Vorauszahlungen älterer unbefristeter Buchungen bleiben gekennzeichnete Prüffälle.

Client und Server bei einer Bereitstellung gemeinsam aktualisieren und die Migration zuvor auf TEST prüfen. Ein Commit oder Push führt kein Deployment auf TEST oder PROD aus.

---

# Was ist neu? – KanuControl 2.11.2

**Release: 16. Dezember 2026 · Client und Server: 2.11.2**

Bugfix-Release mit folgenden Korrekturen:

- **Teilnehmeransicht:** Beide Listen bleiben ab 1000 CSS-Pixeln nebeneinander; mittlere Breiten verwenden eine kompakte, gut lesbare Schrift. Darunter steht die Kartenansicht mit erreichbarer Listenumschaltung bereit. Namen und Spalten werden vollständig angezeigt.
- **Verfügbare Personen:** Reine Vermietungspersonen erscheinen nicht mehr in der Teilnehmerauswahl. Personen mit KJFP-Sichtbarkeit bleiben auch dann verfügbar, wenn sie zusätzlich Mieter sind.
- **Sicherheitsabfragen:** Fehlende Bestätigungen beim Löschen von Mietobjekten, Mietbereichen und Eigenschaften sowie beim Entfernen von Mitgliedschaften, Teilnehmer- und Besatzungszuordnungen ergänzt.
- **Fehlermeldungen:** API-Fehler erscheinen einmal in der zuständigen Ansicht; die zusätzliche globale Snackbar entfällt. Pflichtfeldhinweise bleiben erhalten.
- **Performance-Diagnoselog:** Installer mit getrenntem Logpfad, geprüften Dateirechten, Validierung und Wiederherstellung sowie stündlicher Logrotate-Prüfung korrigiert. Die Änderung am Installer muss bei Bedarf gesondert angewendet werden.

Keine neue Datenbankmigration. Client und Server bei einer Bereitstellung gemeinsam aktualisieren. Dieser Commit führt kein Deployment auf TEST oder PROD aus.

---

# Was ist neu? – KanuControl 2.11.1

**Release: 14. Dezember 2026 · Client und Server: 2.11.1**

- **Schnellerer PROD-Zugriff:** Der Cloudflare-Wartungsworker prüft den Status beim vollständigen Öffnen oder Neuladen einer KC-Seite. Speichern, API-Aufrufe, interne Navigation und nachgeladene Dateien warten nicht mehr auf die externe Statusdatei. Offene Sitzungen erkennen neu eingeschaltete Wartung erst beim nächsten vollständigen Dokumentladen. Die Wartungsseite bleibt erhalten.
- **Gemessene Verbesserung:** In den dokumentierten PROD-Vergleichsläufen sank die gesamte Speicherdauer je Fall um 36–50 %. Dies sind konkrete Messwerte dieser Läufe, keine garantierte Dauereinsparung.
- **Programmentwurf erhalten:** Änderungen anderer Veranstaltungsfelder löschen den KJFP-Programmentwurf nicht. Ausgelassen/null lässt jedes Entwurfsfeld unverändert; Leerstring löscht ausdrücklich; Text ersetzt das Feld.
- **ADMIN-Performancevergleich:** Reproduzierbare gespeicherte Messläufe mit sieben Messungen pro Fall, historischen Detailspalten und Vergleich zwischen Umgebungen. Optional echte Schreibfälle ausschließlich an der markierten, inaktiven EKC-Testkopie. HTTP-, Anmelde-, Tenant-, Audit-, SQL-, Commit- und einzelne Reloadphasen werden getrennt erfasst.
- **Gesamter offener Arbeitsstand enthalten:** Umsatzüberwachung und Jahresprognose, Einnahmenplanung und Warnungen, flexible Vermietungsauswahl und Stammdaten-Nachladen, individuelle Mietpreise, bearbeitbare Versandtexte und die dokumentierten Korrekturen aus 2.9.x–2.11.0.

Die Worker-Version **88e9bf7b** ist separat auf PROD veröffentlicht; Backend und Frontend laufen dort derzeit weiterhin mit **2.11.0**. Dieses Git-Release stellt keine laufende Installation neu bereit. Der Gesamtstand gegenüber dem letzten Git-Release 2.8.0 enthält auch die bereits dokumentierten additiven Tenant-Migrationen für Umsatzüberwachung, erlassene Verbrauchskosten und die Performancehistorie; 2.11.1 selbst fügt keine weitere Migration hinzu. Client und Server bei einer späteren Bereitstellung gemeinsam aktualisieren.

---

# Was ist neu? – KanuControl 2.11.0

**Entwicklungsstand: 14. Dezember 2026 · Client und Server: 2.11.0**

- **Erweiterter Performancevergleich:** Transport ohne Anmeldung (erwartete HTTP 401), authentifizierter Basisaufruf und Datenbank-Lesetest werden getrennt geprüft. Optional folgen die drei echten Schreibfälle an der markierten Testkopie. Je Fall werden ein Aufwärmlauf und sieben Messungen ausgeführt.
- **Vollständiger Anfrageweg:** Unter „HTTP- und Serverphasen“ stehen Tokenwartezeit, gesamte Serverzeit, JWT-Prüfung, Tenant-Initialisierung, Audit, MVC, JDBC/Commit und jeder einzelne Folge-GET. Protokoll und Cloudflare-Antwortheader helfen beim Vergleich des tatsächlichen Browserzugriffs.
- **Gespeicherte Einzelphasen:** Neue Läufe speichern die zusätzlichen Werte im Format V2. Bestehende V1-Läufe bleiben lesbar und vollständig in ihren vorhandenen Detailspalten sichtbar. Nicht gemessene Werte bleiben leer.

Keine neue Datenbankmigration. Die Berechtigungsprüfung bleibt unverändert; die Transportprobe umgeht keine Anmeldung. Schreibtests bleiben auf die markierte, inaktive EKC-Testkopie begrenzt.

---

# Was ist neu? – KanuControl 2.10.1

**Entwicklungsstand: 14. Dezember 2026 · Client und Server: 2.10.1**

- **Historische Performancewerte vollständig anzeigen:** „Messlauf anzeigen“ füllt alle vorhandenen Detailspalten einschließlich HTTP, Backend, Reloads, Datenbank, SQL-Anzahl und Commit. Gespeicherte Messungen müssen nicht wiederholt werden.
- **Getrennte Vergleichsauswahl:** Mit „Mit Messlauf vergleichen“ lässt sich unabhängig ein zweiter gespeicherter Lauf wählen. Importierte Dateien bleiben als Vergleich verfügbar. Auch historische Ergebnisse lassen sich direkt wieder herunterladen.
- **Messgrenzen sichtbar:** Die Oberfläche erläutert, dass die Backend-Spalte den Test-Service misst; vorgeschaltete Filter gehören nicht zu diesem Abschnitt. HTTP minus Backend ist keine reine Netzwerkzeit.

Keine neue Datenbankmigration und keine Änderung des Speicherablaufs. Freischaltungen für die markierte Testkopie bleiben in DEV, TEST und PROD erhalten.

---

# Was ist neu? – KanuControl 2.10.0

**Entwicklungsstand: 14. Dezember 2026 · Client und Server: 2.10.0**

- **Performance-Vergleich im ADMIN-Modul:** Wiederholbarer Kurztest mit Lesetest und optional echten KJFP-Speicherfällen. Der Ablauf startet nach ausdrücklicher Auswahl selbständig mit festen Ausgangswerten, Aufwärmung und drei Messungen je Fall.
- **Gespeicherte Messhistorie:** Ergebnisse und Teilmessungen werden je Mandant und Umgebung gespeichert. Frühere Läufe lassen sich vergleichen; Export und Import ermöglichen Vergleiche zwischen DEV, TEST und PROD.
- **Eigene EKC-Testkopie:** Eine inaktive, markierte Kopie von Ardeche 2026 kann für Schreibtests eingerichtet werden. Die bisher aktive Veranstaltung bleibt aktiv. Zahlungen und Abrechnungen werden nicht kopiert.
- **Programmentwurf erhalten:** Änderungen am Namen oder anderen Feldern löschen einen ausgelassenen Programmentwurf nicht mehr. Ausgelassen/null erhält den Wert; ausdrückliches Leeren entfernt ihn.
- **Gezielte Messlogs:** Optional aktivierbare, begrenzte Backend-Messung mit SQL-Fingerabdrücken und Commitzeiten, ohne SQL-Texte oder Bindwerte. DEV, TEST und PROD aktivieren die Diagnose und die auf die Testkopie begrenzten ADMIN-Schreibtests. Die PROD-Freischaltung wurde ausdrücklich freigegeben.

Eine Tenant-Migration legt ausschließlich die neue Ergebnistabelle an. Die Testkopie entsteht erst durch den Einrichtungsaufruf. Der tatsächliche Bereitstellungsstand wird getrennt dokumentiert.

---

# Was ist neu? – KanuControl 2.9.9

**Entwicklungsstand: 11. Dezember 2026 · Client und Server: 2.9.9**

- **Individuelle Mietpreise:** Bei jeder Mietposition lässt sich der Einzelpreis vor Rabatt direkt in der Buchung ändern. Menge und Berechnungsart (z. B. Tag/Übernachtung, Buchung oder Jahr) bleiben maßgeblich. Der vereinbarte Preis wird als Buchungspreis gespeichert und beim normalen Speichern beibehalten; Katalogpreise und andere Buchungen bleiben unverändert. Neue Positionen können mit individuellem Preis auch ohne Katalogpreis angelegt werden. Die bewusste Katalog-Neuberechnung verwirft nicht gespeicherte Preisüberschreibungen.
- **Mailtext vor jedem Mieter-Versand:** Betreff und Mailtext lassen sich im Nachrichtendialog für Reservierung, Bestätigung, Ablehnung, Stornierung und Abschluss bearbeiten. Änderungen gelten nur für diesen Versand und müssen vor dem Senden übernommen und neu geprüft werden. Auch vor der Wiederholung eines fehlgeschlagenen Versands ist die Textbearbeitung möglich; alte Archivnachrichten und der gespeicherte PDF-Anhang bleiben unverändert. Bereits von SMTP bestätigte Nachrichten bleiben unveränderlich.

Keine neue Datenbankmigration. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.8

**Entwicklungsstand: 11. Dezember 2026 · Client und Server: 2.9.8**

- **Anzahlungen für Folgejahre richtig zuordnen:** Offene Anzahlungen werden frühestens im Mietjahr erwartet. Ein früheres Erfassungs-, Reservierungs- oder Planungsdatum erhöht die Prognose des Vorjahrs nicht. Nur tatsächlich verbuchte Eingänge mit erreichtem Zahlungsdatum zählen dort; der bezahlte Anteil wird im Folgejahr nicht erneut erwartet.
- **Vordatierte Anzahlungen:** Liegt das Zahlungsdatum noch in der Zukunft und vor dem Mietjahr, bleibt der Betrag bis zum Zahlungsdatum in der Prognose des Mietjahrs.

Keine neue Datenbankmigration. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.7

**Entwicklungsstand: 10. Dezember 2026 · Client und Server: 2.9.7**

- **Erwartete Einnahmen direkt öffnen:** Ein Klick auf „Zusätzlich erwartet“ in der Umsatzampel oder Umsatzüberwachung öffnet die zugehörigen Einzelpositionen des gewählten Zahlungsjahres. Bereits vereinnahmte Zahlungen werden ausgeblendet; Buchungen lassen sich direkt öffnen. Weitere erwartete Einnahmen bleiben enthalten, damit die Positionen zum angezeigten Gesamtbetrag passen.
- **Filter wechseln:** „Alle Einnahmen“ zeigt wieder sämtliche Positionen. Der Filter bleibt beim Jahreswechsel erhalten und ist über die URL teilbar.

- **Zahlungseingang aufteilen:** Eingänge bei Miete oder Nebenkosten decken zuerst offene Miete, danach offene Nebenkosten einschließlich Extra-Reinigung und Entschädigungen. Vorhandene Anzahlungen werden angerechnet; Kautionen bleiben getrennt. Ein Überschuss bleibt Mietguthaben. Die Teilbeträge werden atomar mit gleichem Datum und gleicher Bemerkung gespeichert.

Keine neue Datenbankmigration. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.6

**Entwicklungsstand: 10. Dezember 2026 · Client und Server: 2.9.6**

- **Schneller speichern:** Die Umsatzwarnprüfung läuft nach erfolgreichem Commit in einem eigenen Hintergrund-Thread. Änderungen desselben Mandanten werden zusammengefasst; Änderungen während einer laufenden Prüfung lösen einen weiteren Durchlauf aus. Fehler der Prüfung ändern den Speichererfolg nicht und werden protokolliert.
- **Gespeicherte Daten direkt anzeigen:** Bei Buchungen entfällt das erneute Laden der bereits vollständigen Speicherantwort. Mietobjekte werden aus der Speicherantwort direkt in Liste und Header übernommen; zusätzliche Listen- und Detailabfragen entfallen.
- **Buchungsnummern sortiert:** Einzelpositionen, buchungsbezogene Hinweise und die Buchungsauswahl sind aufsteigend nach Buchungsnummer sortiert. Innerhalb einer Buchung stehen die Positionen nach Zahlungsdatum; sonstige Einnahmen folgen am Ende.
- **Gezielter Stammdaten-Cache:** Mietobjektlisten, Mietbereiche, Rabatte und Verbrauchskonfigurationen bleiben für bis zu 30 Sekunden im Arbeitsspeicher. Gleichzeitige identische Anfragen werden zusammengefasst. Änderungen an Mietobjekt-Stammdaten leeren den Cache. Mandanten und Anmeldesitzungen sind getrennt. Buchungen, Salden, Zahlungen und Verfügbarkeitsprüfungen werden weiterhin frisch abgefragt.

Keine neue Datenbankmigration. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.5

**Entwicklungsstand: 10. Dezember 2026 · Client und Server: 2.9.5**

- **Mietobjekt im Header:** Wie bei der KJFP-Veranstaltung wird das aktive Mietobjekt in einer suchbaren Auswahl im Kopfbereich angezeigt. Der bestätigte Wechsel gilt für alle Benutzer des Mandanten und lädt die Vermietungsansicht neu. Auf ungespeicherte Eingaben wird hingewiesen. Der bisherige „Aktiv“-Knopf in der Mietobjektverwaltung entfällt.
- **Verbrauchskosten je Buchung erlassen:** Unter „Verbrauch und Zählerstände“ kann „Verbrauchskosten werden nicht in Rechnung gestellt“ gewählt werden. Die Verbrauchskosten entfallen aus Saldo, erwarteten Umsätzen und Rechnungspositionen. Miete, Extra-Reinigung und Entschädigungen werden weiterhin berechnet. Die Option kann vor dem Abschluss wieder aufgehoben werden; abgeschlossene Rechnungen bleiben unverändert.

Datenbankmigration ergänzt die Buchungsoption; bestehende Buchungen behalten ihre bisherige Berechnung. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.4

**Entwicklungsstand: 10. Dezember 2026 · Client und Server: 2.9.4**

- **Kompakte Umsatzampel:** Die Vermietungsstartseite zeigt zunächst eine einzelne Zeile mit Jahr, Status und Jahresprognose. Ein Klick klappt die Kennzahlen, den Fortschrittsbalken, Hinweise und den Link zur Detailansicht auf bzw. wieder zu.
- **Warnungen bleiben erkennbar:** Grenzwarnungen und Datenlücken erscheinen auch eingeklappt als Warnsymbol. Die Jahresauswahl ist unabhängig vom Aufklappen bedienbar.

- **Verbrauchsschätzung aus Vorjahren:** Fehlende Zählerverbräuche werden aus abgeschlossenen Vorjahresbuchungen desselben Mietobjekts mit identischen Mietbereichen und Zählern geschätzt. Der Durchschnitt je Miettag wird auf die Aufenthaltsdauer und den Tarif bei Mietbeginn angewendet. Die Berechnung steht bei der geschätzten Einzelposition. Manuelle Schätzungen und endgültige Abrechnungen haben Vorrang.
- **Airbnb-Beträge:** Die eingegebenen Beträge zählen unverändert zur Umsatzprognose. Der zusätzliche Brutto-/Provisionsprüfhinweis entfällt.
- **Offene Mietjahre:** Die Abrechnung nennt die noch nicht ausgeglichenen Jahre mit ihrem jeweiligen Restbetrag. Es gibt keinen Übertrag und keine Verrechnung zwischen Jahren. Offene Vorjahre bleiben auch bei ausgeglichenem aktuellem Jahressaldo sichtbar.

Keine Datenbankmigration. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.3

**Entwicklungsstand: 10. Dezember 2026 · Client und Server: 2.9.3**

- **Mietjahr verständlicher:** Das Feld heißt „Mietjahr für eine einzelne Jahresperiode (optional)“. Der Hilfetext erklärt die begrenzte Periode und unterscheidet sie vom Beginn einer dauerhaften Vermietung.
- **Widersprüchliche Eingaben verhindert:** Eine Jahresperiode und „Buchung ohne Enddatum“ schließen sich bereits im Formular aus. Bei gesetztem Mietjahr ist das Kontrollkästchen gesperrt; bei unbefristeter Buchung ist das Mietjahr gesperrt. Zum Wechsel zuerst die bisherige Auswahl aufheben.

Keine Datenbankmigration und keine Änderung bestehender Buchungen. Kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.2

**Entwicklungsstand: 10. Dezember 2026 · Client und Server: 2.9.2**

- **Jahresprognose ohne Übertrag:** Offene Beträge aus früheren Zahlungsjahren werden nicht mehr automatisch in das aktuelle Jahr verschoben. Jede Jahresansicht enthält ausschließlich die diesem Zahlungsjahr zugeordneten Beträge.
- **Überfällige Termine bleiben erhalten:** Anzahlung, Miete und Nebenkosten behalten ihren gespeicherten oder abgeleiteten Zahlungstermin. Fehlende historische Anzahlungsdaten verwenden den Mietbeginn als gekennzeichnete Schätzung, nicht den Aufruftag.
- **Tatsächliche Zahlungen:** Zahlungseingänge und Rückzahlungen bleiben dem tatsächlich erfassten Zahlungsdatum zugeordnet. Anzahlungen für eine Buchung im Folgejahr zählen im Jahr ihres Zahlungseingangs bzw. geplanten Zahlungstermins.

Keine neue Datenbankmigration und keine Änderung gespeicherter Buchungen oder Zahlungen. Backend erneut bereitstellen; kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.1

**Entwicklungsstand: 10. Dezember 2026 · Client und Server: 2.9.1**

- **Umsatzampel lädt wieder:** Die Zuordnung der Verbrauchsschätzung zur vorhandenen Datenbankspalte wurde korrigiert. Unter der produktiven Hibernate-Konfiguration verursachte die abweichende Schreibweise in 2.9.0 einen Serverfehler, auch ohne gespeicherte Planungsangaben.
- **Persistenzprüfung ergänzt:** Alle vier neuen Umsatz-Entities werden gegen das per Liquibase angelegte Schema geprüft. Der Test umfasst leere Tabellen, gespeicherte und geänderte Verbrauchsschätzungen sowie getrennte Mandanten.

Keine zusätzliche Datenbankmigration und keine Datenkorrektur erforderlich. Der korrigierte Server muss neu gebaut und bereitgestellt werden. Es wurde kein Deployment ausgeführt.

---

# Was ist neu? – KanuControl 2.9.0

**Entwicklungsstand: 10. Dezember 2026 · Client und Server: 2.9.0**

- **Umsatzampel in Vermietung:** Alle Mietobjekte, Mietbereiche und Buchungsquellen werden gemeinsam nach Kalenderjahr überwacht. Tatsächlich vereinnahmte Zahlungen und zusätzlich erwartete Einnahmen ergeben die Jahresprognose. Der Zahlungszeitpunkt entscheidet über das Kalenderjahr; Anzahlungen für spätere Vermietungen zählen bei Eingang.
- **Nachvollziehbare Details:** Einzelpositionen mit direkten Buchungslinks sowie Aufschlüsselungen nach Objekt, Mietbereich, Quelle, Status und Monat. Gemeinsame Zahlungen werden nach Nettomietanteilen centgenau auf Bereiche verteilt. Rückzahlungen werden abgezogen; rückzahlbare Kautionen zählen nicht. Airbnb-Provisionen werden nicht pauschal abgezogen.
- **Planung ergänzen:** Zahlungstermine und Verbrauchsschätzungen je Buchung pflegen. Schätzungen und Datenlücken sind sichtbar. Sonstige Einnahmen und Korrekturen können separat erfasst werden; bereits im Zahlungsbuch enthaltene Beträge dürfen dort nicht erneut eingetragen werden.
- **Administration:** Unter „Umsatzüberwachung Vermietung“ GELB, ROT und maximale Jahresumsatzgrenze sowie Warnmail-Empfänger und CC pflegen. Standardwerte: 19.000 €, 22.000 € und 25.000 €. Warnmails sind zunächst deaktiviert.
- **Automatische Warnungen:** Nach gespeicherten relevanten Änderungen erfolgt eine Neuberechnung. Eine höhere Warnstufe einschließlich Erreichen der Maximalgrenze löst bei aktiviertem Versand eine Mail aus. Gleiche Warnstände erzeugen keine weitere Mail; nach Rückstufung wird beim erneuten Überschreiten wieder informiert. Produktive automatische Mails sind auf PROD begrenzt; SMTP-Testmodus ersetzt sämtliche Empfänger und entfernt CC.
- **Kürzere Airbnb-Preisangaben:** Die Buchungszusammenfassung zeigt „Mietpreis“; der zusätzliche Hinweis „kein Rabatt“ entfällt bei Airbnb.
- **Airbnb-Bearbeitung verschieben:** Beim Öffnen von Vermietung erinnert ein Dialog an offene Airbnb-Aufgaben. „Jetzt bearbeiten“ öffnet die Buchung, „Später bearbeiten“ gibt das Menü frei. Der Aufschub gilt nur bis zum nächsten vollständigen Start oder Neuladen von KC. Die offenen Aufgaben bleiben sichtbar und werden nicht als geprüft markiert.

Die erste Ausbaustufe sperrt keine Buchungskanäle und verändert keine Airbnb-Verfügbarkeit. Sie ist eine Prognose der erfassten Vermietungseinnahmen; weitere Vereinsumsätze und unbekannte Beträge sind nicht automatisch enthalten. Die vorhandene Finanzübersicht nach Mietbeginn bleibt eine gesonderte Auswertung.

Client und Server gemeinsam bereitstellen. Mandantenmigration `20261210-01-umsatzueberwachung.xml` ergänzt Einstellungen, Warnstände, Planungsangaben und sonstige Einnahmen. Produktive Warnmails benötigen zusätzlich zur Mandanteneinstellung die bestehende PROD-Freigabe (`KC_ENVIRONMENT=PROD`, `app.environment=PROD`, ausschließlich zulässige PROD-Profile) und aktiviertes SMTP. Kein Deployment, Push oder Git-Tag wurde ausgeführt.

---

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
