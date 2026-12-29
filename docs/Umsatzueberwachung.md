# Umsatzüberwachung und Finanz-Dashboard

Stand: 29. Dezember 2026. Lokale Implementierung; kein Deployment.

## Verbindliche Berechnung ab dieser Korrektur

`UmsatzService.finanzen(jahr)` lädt Buchungen aller Mietobjekte, das Zahlungsbuch, bestehende Verbrauchssnapshots und die bewährte Verbrauchsschätzung, Planungen, Zusatzpositionen, Abrechnungsmetadaten und Dauermietverträge. `VermietungJahresberechnung` ist der gemeinsame, schreibfreie Berechnungskern. Die Ampel und ihre Warnprüfung verwenden dessen Ergebnis über `UmsatzBerechnung.ausJahresfinanzen`; das Dashboard über `FinanzDashboardService.ausJahresfinanzen`. Es gibt keine lineare Trendhochrechnung in der neuen Jahresprognose. Die bisherigen statischen Zahlungsjahres-/Dashboardrechner sind ausdrücklich veraltet und nur noch für historische Vergleichs- und Regressionstests vorhanden; kein produktiver Leseweg ruft sie auf.

Die sieben Kennzahlen werden aus denselben Einzelpositionen gebildet:

| Kennzahl | Regel |
| --- | --- |
| Tatsächlicher Umsatz | Bereits erbrachter, wertmäßig bekannter Leistungsanteil. Bei Kurzzeitbuchungen ist zusätzlich der Status ABRECHENBAR oder ABGESCHLOSSEN erforderlich; ein vergangenes Datum allein beweist keine erbrachte Leistung. Bestätigte Jahresmieten entstehen laufend. Tagesgenaue Aufteilung abgeschlossener Leistungstage; Mietende ist exklusiv; abgeschlossene Kurzzeitbuchungen mit An- und Abreise am selben Tag gelten ab diesem Leistungstag vollständig als erbracht. Ungeklärte Verbrauchskosten erhöhen nur die Erwartung, nicht den tatsächlichen Umsatz. |
| Zahlungseingänge | Tatsächliche Eingänge abzüglich Rückzahlungen im Jahr des Zahlungsdatums und bis zum Berechnungsstichtag. Kaution und interne Verrechnungen sind ausgeschlossen. Auch Zahlungen anderer Leistungsjahre und ausgeschlossener Buchungsstatus bleiben sichtbar. |
| Offene Forderungen | Bereits abgerechnetes Leistungssoll abzüglich zugeordneter Nettozahlungen, mindestens null. Ein bloßer Buchungsstatus BESTAETIGT ist keine Rechnung. |
| Bestätigte Buchungen | Noch nicht als tatsächlicher Umsatz erfasster Anteil von BESTAETIGT und ABRECHENBAR. Abgeschlossene Buchungen werden hier nicht aufgeführt. Die Kennzahl ist kein Zahlungssaldo. |
| Reservierungen | Noch nicht als tatsächlicher Umsatz erfasster Anteil von RESERVIERT. |
| Jahresmieten | Gesamtes erwartetes Jahressoll jährlicher Mietverhältnisse einschließlich bereits erbrachter und abgerechneter Teile. Diese Kennzahl überschneidet sich bewusst mit Umsatz und Buchungsstatus. |
| Jahresprognose | Einmaliges Leistungssoll aller berücksichtigten Buchungen/Jahresperioden plus zusätzliche klassifizierte Positionen. Zahlungen und Abrechnungen werden nicht noch einmal addiert. |

Die Kennzahlen sind keine sieben addierbaren Umsatzarten. Jede Spaltensumme lässt sich durch die Einzelpositionen im Dashboard prüfen. Die gesamte Kennzahlenkachel öffnet dafür einen Dialog mit direkten Links zur Abrechnung und Buchung. Die URL erhält Jahr, Mietobjekt, Kennzahl und Dialogzustand; nach Rückkehr bleibt der Kontext erhalten. Abrechnungsdirektlinks verwenden alle Jahre, damit auch ältere Dauermieten und jahresfremde Zahlungen sichtbar bleiben. Die Ampel bewertet ausdrücklich die **Jahresprognose**. Beide Ansichten wählen ein Kalenderjahr und entweder alle oder ein bestimmtes Mietobjekt. Die Auswahl erfolgt über die Objekt-ID; gleichnamige Objekte bleiben unterscheidbar. Die Detailnavigation übernimmt den Objektfilter. Ein eindeutig zuordenbarer Zusatz mit bisher nur textuellem Objektnamen wird für die Auswertung dem bekannten Objekt zugeordnet, ohne den Datensatz zu ändern; mehrdeutige Zuordnungen bleiben als Prüffall sichtbar.

## Leistungsjahr, Mietjahr, Zahlung und Abrechnung

Endliche Vermietungen ohne eigenes Mietjahr werden bei Jahresüberschreitung nach Miettagen aufgeteilt. Die Differenz gerundeter kumulierter Anteile erhält den exakten Gesamtbetrag, auch über Schaltjahre. Ein ausdrücklich zugeordnetes Mietjahr hat Vorrang. Jahresmieten auf Basis GANZJAEHRIG liefern für jedes betroffene Vertragsjahr ein eigenes Soll, auch bei Beginn 2025 und Auswahl 2027. Das Zahlungsdatum verschiebt diesen Leistungsumsatz nicht.

Für ein wiederkehrendes Mietverhältnis ohne erstellte Zieljahresbuchung wird die letzte bekannte vereinbarte Jahresmiete als sichtbare Schätzung verwendet. Eine vorhandene Jahresperiode ersetzt diese Prognose, auch wenn sie storniert wurde. Beendete/nicht wiederkehrende Verträge werden nur innerhalb ihres tatsächlichen Vertragszeitraums berücksichtigt. Die Prognose erzeugt weder Buchungen noch Rechnungen. Unbefristete Buchungen ohne auswertbare Jahrespreisgrundlage bleiben als Datenlücke ausgewiesen.

Vorhandene Jahresabrechnungen werden nach Buchung und Abrechnungsjahr eingelesen. Neu festgestellte Jahresabrechnungen speichern `vermietung_abrechnung.umsatz_betrag` unveränderlich mit dem festgestellten Leistungssoll; die eigene Jahresperiode umfasst auch ihre abgerechneten Nebenleistungen. Der gespeicherte Betrag ersetzt den Buchungsbetrag für diese Periode. Er ist kein zusätzlicher Umsatz. Bei regulären Rechnungsfassungen gilt nur die jüngste Fassung. Beleg-ID und Abrechnungsjahr stehen im Berechnungsgrund. Die Datenbankabfrage verwendet eine schlanke DTO-Projektion und lädt keine archivierten PDF-Dateien.

**Historische Grenzen:** Alte Jahresabrechnungen besitzen nur PDF und Metadaten, keinen auswertbaren Betragssnapshot. Sie werden als Abrechnungsnachweis verwendet; ersatzweise dient der aktuelle Buchungsbetrag als Soll. Ein ausdrücklicher Hinweis verlangt den Abgleich mit dem Originalbeleg. Keine automatische PDF-Auswertung und keine rückwirkende Befüllung. Bei alten unbefristeten Buchungen speichert das Zahlungsbuch kein Leistungsjahr. Für deren Saldo gilt weiterhin das dokumentierte Zahlungsjahr als Ersatzzuordnung; jahresfremde Vorauszahlungen müssen geprüft werden. Eigene Jahresperioden ordnen dagegen auch früher geleistete Zahlungen eindeutig über ihre Buchungs-ID zu. Diese Datenlücken werden nicht durch erfundene Zuordnungen verdeckt.

## Storno, Kaution, Korrekturen und Verbrauch

Stornierte Buchungen erzeugen kein weiteres Mietplansoll. Ein ausdrücklich gespeicherter Stornoeinbehalt zählt am Stornodatum; ohne Stornodatum dient der Mietbeginn als vorhandener Ersatzwert. Zahlungen und Rückzahlungen bleiben getrennte Cash-Positionen. Eine reine Zahlung oder Erstattung ändert das Leistungssoll nicht: Preisnachlass und Rechnungsberichtigung müssen im Buchungs-/Abrechnungsstand feststehen. Überzahlungen werden nicht als zusätzliche Erlöse interpretiert.

Kautionsbewegungen werden aus Umsatz und Zahlungseingängen der Vermietung ausgeschlossen. Ein auf Verbrauchskosten umgebuchter Kautionsbetrag mindert einmal die Forderung, erzeugt aber keinen erneuten Zahlungseingang und keinen zusätzlichen Leistungsumsatz. Einbehaltene Kautionen bleiben ohne fachliche Klassifikation ausgeschlossen; ein Hinweis fordert die Prüfung.

Vereinbarte Miete, Rabatte, Reinigung, Zusatzleistungen und die vorhandene Verbrauchsschätzung werden weiterverwendet. Gespeicherte beziehungsweise festgestellte Verbrauchskosten haben Vorrang vor Schätzungen; manuelle Gesamtverbrauchsschätzungen ersetzen nur nicht finalisierte Schätzungen. Bei Verbrauchskostenerlass bleibt der Verbrauch vollständig ausgeschlossen. Zahlungsplanungstermine bleiben gespeichert und bearbeitbar, verschieben aber keinen Leistungsumsatz mehr. Zusatzpositionen sind ausschließlich für noch nicht enthaltene Leistungen/Korrekturen vorgesehen; bei bereits vereinnahmten historischen Zusatzpositionen ist das vorhandene Datum zugleich die angenommene Leistungs- und Zahlungszuordnung.

Die Mietbereichsgruppierung verteilt eine gemeinsame Leistungsposition wie bisher proportional zu den vereinbarten Nettomieten, bei fehlendem Mietgewicht gleichmäßig, und weist Centreste einmal zu. Es handelt sich nicht um getrennt gebuchte Rechnungspositionen. Die ursprüngliche Mehrbereichsposition bleibt sichtbar.

## Bezahlte Abschlüsse und zeitliche Leistungsabgrenzung

Zeitanteile von Jahresmieten bis zum Kalenderjahresende sind keine offenen Zahlungen. Eine abgeschlossene Jahresmiete erscheint deshalb nicht unter „Bestätigte Buchungen“, selbst wenn ihre Leistung zeitanteilig noch bis Jahresende läuft. Der tatsächliche Leistungsumsatz bleibt davon getrennt: Er entsteht nach dem Leistungszeitraum, nicht erst durch Zahlung und auch nicht automatisch vollständig durch eine Vorauszahlung. Das Jahressoll bleibt vollständig in Jahresmieten und Prognose enthalten. Eine echte, bereits abgerechnete Restforderung bleibt unter „Offene Forderungen“ sichtbar.

Die Einzelposition nennt den tatsächlichen zugeordneten Zahlungsstand („vollständig bezahlt“, „teilweise bezahlt“ oder keine zugeordnete Zahlung) getrennt vom vorhandenen Abrechnungsbeleg. Ein fehlendes in KC hinterlegtes Abrechnungsdokument wird nicht mehr als „noch nicht abgerechnet“ behauptet. Rechnerische Leistungsabgrenzungen bei abgeschlossenen Jahresmieten sind ausdrücklich kein zusätzlicher Zahlungsanspruch. Abgeschlossene Tagesbuchungen mit gleichem An- und Abreisetag erzeugen keinen künstlichen Restbetrag.

## Ursache und Nachweise

Die bisher getrennten Rechenwege behandelten erwartete Verbrauchskosten unterschiedlich. Die gemeinsame Berechnung führt vereinbarte Mieten, Verbrauchserwartungen und Jahresmieten in beiden Ansichten zusammen. Allgemeine Prüfungen, Grenzen und Rollback sind in [Änderungen und Prüfungen](Umsatzueberwachung-Aenderungen.md) dokumentiert. Die interne Produktionsauswertung bleibt lokal und ist von Git ausgeschlossen.

Die folgende Dokumentation hält frühere Implementierungsstände fest. Ihre eigenständige Zahlungsjahresprognose und abweichenden Dashboardwerte wurden durch die vorstehenden Regeln ersetzt; Betriebsfreigaben, Mandantentrennung und Hintergrundverarbeitung bleiben erhalten.

---

## Historischer Stand – Version 2.9.0

Stand: 10. Dezember 2026. Implementierungs- und Prüfhinweise, keine Deployment-Anweisung.

## Berechnung und Datenmodellprüfung

Die bisherige Finanzübersicht ordnet Werte dem Mietbeginn zu und verwendet auch Endbeträge und eine lineare Trendprognose. Für die Umsatzampel ist sie fachlich ungeeignet. `UmsatzBerechnung` berechnet deshalb eine eigenständige Zahlungsjahresprognose für Startseite, Detailansicht und Warnmails aus denselben Daten. Sie verwendet BigDecimal und speichert keine Umsatzsummen.

Vorhandene Daten: Buchungen aller Objekte, vereinbarte Mietpreise und Rabatte, Herkunft HOMEPAGE bzw. Buchungsquelle DIREKT/AIRBNB, Zahlungsbewegungen mit Datum/Kategorie/Art, Verbrauchssnapshots und Vorschau, Reinigung, Zusatzpositionen und Stornierungsdaten. RESERVIERT, BESTAETIGT, ABRECHENBAR und ABGESCHLOSSEN liefern Erwartungen. Bei STORNIERT zählen verbleibende tatsächliche Einnahmen; ANFRAGE und ABGELEHNT liefern keine Prognose. Inkonsistente Zahlungen in ausgeschlossenen Status werden als Hinweis angezeigt.

Lücken: Genaue zukünftige Zahlungstermine und Verbrauchsschätzungen sind bisher nicht durchgehend gespeichert. `umsatz_planung` ergänzt pro endlicher Buchung bzw. pro Jahr einer unbefristeten Jahresmiete diese Planungsdaten. Nullwerte verwenden gekennzeichnete Annahmen anhand der Zahlungsmodalität. Offene überfällige Beträge bleiben ihrem ursprünglichen Zahlungsjahr zugeordnet. Ein automatischer Jahresübertrag findet nicht statt. Bekannte Pauschalen und Tagespreise werden mit der vorhandenen datumsgültigen, auf Mehrdeutigkeit geprüften Tarifauswahl einbezogen. Fehlender Zählerverbrauch ist keine stillschweigende Null. Eine explizite Verbrauchsschätzung ist der gesamte erwartete Verbrauchsbetrag; endgültige Snapshots ersetzen sie.

Tatsächliche Einnahmen folgen dem Bewegungsdatum, einschließlich Anzahlungen für Folgejahre und negativer Rückzahlungen. Vordatierte Zahlungsbewegungen werden bis zum Datum als erwartete Einnahmen ausgewiesen und nicht zusätzlich als offener Buchungsbetrag gezählt. Offene Miete und Nebenkosten berücksichtigen bekannte Zahlungen über alle Jahre. Bei unbefristeter Jahresmiete verwendet der Altbestand das Zahlungsjahr als Mietjahr. Ein fehlendes Leistungsjahr verhindert die automatische eindeutige Zuordnung jahresfremder Vorauszahlungen; ein ausdrücklicher Datenhinweis weist darauf hin. Solche Fälle müssen fachlich geprüft und bei Bedarf durch dokumentierte Korrekturpositionen ergänzt werden.

Kautionsbewegungen werden ausgeschlossen. Die vorhandene gepaarte Kautionsverrechnung zählt nur auf der umsatzrelevanten Verbrauchsseite. Kautionseinbehalte werden mangels steuerlicher Klassifikation nicht pauschal als Umsatz eingeordnet; ein Hinweis fordert die fachliche Zuordnung. `umsatz_zusatz` erfasst zusätzliche, bereits klassifizierte Vermietungseinnahmen, Rückzahlungen und Korrekturen, soweit noch nicht anderweitig erfasst. Bereits im Zahlungsbuch enthaltene Beträge dürfen dort nicht erneut erfasst werden. Airbnb-Beträge werden wie eingegeben verwendet; ein zusätzlicher Brutto-/Provisionsprüfhinweis wird nicht angezeigt.

Die Mietbereichsübersicht verteilt gemeinsame Buchungspositionen proportional zu den vereinbarten Nettomieten, bei fehlendem Mietgewicht gleichmäßig. Sie ist ausdrücklich als rechnerische Zuordnung erläutert; Centreste werden genau einmal zugewiesen. Die Originalposition mit allen betroffenen Mietbereichen bleibt sichtbar.

## Änderungen, Mandanten und Warnungen

Liquibase ergänzt im jeweiligen Mandantenschema `umsatz_einstellung`, `umsatz_warnstand`, `umsatz_planung` und `umsatz_zusatz`. Planungen referenzieren bestehende Buchungen und werden beim Löschen mit entfernt. Die Einstellungen starten mit 19.000/22.000/25.000 € und deaktivierten Warnmails. Nur ADMIN ändert die Einstellungen; ADMIN und VERMIETUNG lesen Umsatzdaten und pflegen ergänzende Angaben. Eine Versionsprüfung verhindert das Überschreiben gleichzeitig geänderter Einstellungen.

Ein Hibernate-Listener beobachtet relevante Entity- und Collection-Änderungen einschließlich Dirty Checking. Der Integrator wird auch in die produktive manuell konfigurierte EntityManagerFactory eingebunden. Erst nach erfolgreichem Commit wird einmal pro Transaktion unter dem ursprünglichen TenantContext in einer eigenen Transaktion je betroffenem Kalenderjahr neu berechnet. Ein Rollback löst keine Warnung aus. Ein SQL-Schreibzugriff außerhalb von Hibernate erzeugt keine Entity-Ereignisse; künftige solche Umsatzimporte müssen den Neuberechnungspfad ausdrücklich aufrufen.

Die mandantenlokale Einstellungszeile wird beim Warnstandvergleich gesperrt. `umsatz_warnstand` speichert nur eine Stufe je Jahr: 0 GRÜN, 1 GELB, 2 ROT, 3 Maximalgrenze erreicht/überschritten. Höhere Stufen erzeugen bei aktiviertem Versand eine Mail, gleiche und sinkende nicht. Nach einer Rückstufung ist eine neue Warnung möglich. Betrachtet werden Jahre aus Buchungen, Zahlungseingängen, Planungen, zusätzlichen Einnahmen, gespeicherten Warnständen sowie aktuelles und folgendes Jahr.

Die bestehende unabhängige PROD-Freigabe wird wiederverwendet: Runtime PROD, app.environment PROD, Profil prod ohne dev/test/junit. DEV/TEST versenden keine produktiven automatischen Warnmails. Im ausdrücklich aktivierten SMTP-Testmodus wird ausschließlich der validierte Testempfänger verwendet, niemals produktive Empfänger oder CC. Fehlgeschlagene Warnberechnung oder SMTP-Übergabe wird protokolliert und rollt die erfolgreiche Buchungsänderung nicht zurück. Bereits erfolgreich verarbeitete Kalenderjahre bleiben unabhängig von einem Fehler in einem anderen Jahr gespeichert. Der Warnstand des fehlgeschlagenen Jahres bleibt bei einem Versandfehler unverändert; die nächste relevante Änderung versucht die Warnung erneut. SMTP bietet keine transaktionale Exactly-once-Garantie bei unklarer Serverannahme.

Die Oberfläche lädt bei erfolgreichen Vermietungsänderungen und Rückkehr zum Fenster neu. Es existiert keine ausschließlich periodische Berechnung. Die Warnstufe und ihre zentrale Berechnung bilden den Erweiterungspunkt für spätere Kanalregeln. In dieser Version ruft kein Umsatzcode Verfügbarkeits-, Sperr- oder Ablehnungsaktionen auf.

## Airbnb-Aufschub

Der Startdialog bietet „Jetzt bearbeiten“ und „Später bearbeiten“. Der Aufschub liegt ausschließlich im Arbeitsspeicher, getrennt nach Benutzer, Mandant und authentifizierter Sitzung. Modulwechsel behalten den Aufschub bei, vollständiges Neuladen oder ein Neustart setzen ihn zurück. Offene Aufgaben bleiben in der Übersicht sichtbar. Es wird keine Prüfquittierung geschrieben. Auch die bestehende Buchungsansicht bietet „Später bearbeiten“, sofern keine ungespeicherte Bearbeitung aktiv ist.

## Prüfungen

Server: `./mvnw -Dtest=UmsatzBerechnungTest,UmsatzServiceTest,UmsatzWarnServiceTest,UmsatzSecurityTest,UmsatzMigrationTest,UmsatzEreignisTest,UmsatzHibernateTest test`.

Die Tests prüfen alle acht Standardgrenzen, mehrere Objekte/Bereiche/Quellen/Status, Teilzahlungen, jahresfremde Anzahlungen und Rückzahlungen, offene abgerechnete Beträge, korrigierte Verbrauchskosten, Stornos, Kaution und Verrechnung, Schätzungen und Datenlücken, centgenaue Bereichsverteilung, Tarifmehrdeutigkeit, Konfigurationsvalidierung, Warnstufenwechsel, Rückstufung, SMTP-Routing und Fehler, Berechtigungen, Migration mit Rollback und Mandantenschemas. Echte Hibernate-Commits und Rollbacks verifizieren den Integrator und die Neuberechnung mit TenantContext.

Client: `npm run test:umsatz` verwendet echte React-Komponenten und API-Fixtures in Chrome. Es prüft Ampel und Kennzahlen, Jahreswechsel, negative Spielräume, Detailansicht, Schätzkennzeichnung, Planungs-/Einnahmenbearbeitung, Buchungslink, Administration, Fehleranzeige und mobiles Layout sowie Airbnb-Aufschub, freie Navigation, erneute Erinnerung nach Neuladen und ausbleibende Schreibzugriffe beim Verschieben.

Die Datenbankprüfung nutzt isolierte H2-Schemas im PostgreSQL-Modus. Eine Migration gegen eine laufende TEST-/PROD-Datenbank oder ein Deployment gehört nicht zu diesem Prüfstand.


## Korrektur 2.9.1: explizite Spaltenzuordnung

Die produktive EntityManagerFactory verwendet die Standard-Namensstrategie von Hibernate. Ohne `@Column(name="verbrauch_schaetzung")` wurde das Java-Feld `verbrauchSchaetzung` unverändert in SQL übernommen; PostgreSQL meldete die nicht vorhandene Spalte `verbrauchschaetzung`. Das betraf bereits `findAll()` auf einer leeren Planungstabelle. Die vorhandene Liquibase-Spalte ist korrekt und bleibt unverändert.

`UmsatzPersistenzTest` reproduzierte den Fehler vor der Korrektur mit `Schema-validation: missing column [verbrauchSchaetzung]`. Er validiert alle vier Umsatz-Entities gegen die tatsächliche Migration ohne Spring-Boot-Namensstrategie und prüft Lesen, Schreiben und Ändern der Schätzung in zwei Mandantenschemas. Die bisherigen getrennten Berechnungs- und Migrationstests hatten diese Kombination nicht abgedeckt.


## Korrektur 2.9.2: Kalenderjahre ohne Übertrag

Überfällige Anzahlung, Miete und Nebenkosten behalten den gespeicherten oder fachlich abgeleiteten Zahlungstermin. Der Wechsel des aktuellen Tages oder Jahres verschiebt keine Forderung in eine andere Jahresprognose. Fehlen Reservierungsversand- und Erstellungsdatum einer Anzahlung, wird der Mietbeginn als ausdrücklich geschätzter Termin verwendet, niemals der Tag des Aufrufs. Nachträgliche Erstellungs- oder Versanddaten nach Mietbeginn werden ebenfalls nicht als historische Anzahlungsfrist verwendet; ohne ausdrückliche Planung gilt dann der Mietbeginn als Schätzung. Ein überfälliger gespeicherter Termin bleibt ein belegter Termin und wird nicht allein wegen der Überfälligkeit als geschätzt gekennzeichnet.

Tatsächliche Zahlungen und Rückzahlungen zählen weiterhin ausschließlich im Jahr ihres erfassten Zahlungsdatums. Eine echte Zahlung für eine ältere Buchung ist kein rechnerischer Forderungsübertrag. Anzahlungen für Folgejahresbuchungen zählen im laufenden Jahr nur mit tatsächlich verbuchtem und bereits erreichtem Zahlungsdatum. Offene Anzahlungen werden frühestens im Mietjahr erwartet; frühere Erfassungs-, Versand- und Planungstermine genügen nicht. Der Regressionstest umfasst Altbestand ohne Zahlungsbewegungen, Anzahlung/Miete/Nebenkosten über den Jahreswechsel und tatsächliche spätere Teilzahlungen.


## Ergänzungen 2.9.4

Die Startseitenkarte ist zunächst eine kompakte, aufklappbare Zeile. Jahresauswahl, Status und Jahresprognose sowie ein Warnsymbol bei Grenzüberschreitung oder Datenlücken bleiben sichtbar. Kennzahlen, Fortschritt, Hinweise und Detailnavigation erscheinen ausgeklappt.

`UmsatzVerbrauchschaetzung` ergänzt fehlende Zählerwerte aus abgeschlossenen Vorjahresbuchungen desselben Mietobjekts mit identischem Mietbereichs-/Mengenprofil, Zähler, Verbrauchsart und Einheit. Gewichteter Tagesdurchschnitt = Summe physischer Verbräuche / Summe Miettage. Bewertet wird mit der Aufenthaltsdauer und dem gültigen Tarif bei Mietbeginn, nicht mit historischen Eurobeträgen. Miettage sind wie in der bestehenden Abrechnung mindestens ein Tag. Aktuelle erfolgreiche Vorschauwerte, gespeicherte Abrechnungswerte und manuelle Gesamtschätzungen haben Vorrang. Doppelte Snapshots pro Buchung/Zähler, negative Mengen, kostenlose Buchungen, fremde Bereiche/Objekte, nicht abgeschlossene Aufenthalte und spätere bzw. laufende Buchungsjahre werden nicht als Vergleichsbasis verwendet. Eine tatsächlich gemessene Nullmenge ist gültig. Fehlende Vergleichsdaten bleiben unvollständig sichtbar. Die Erklärung steht in der geschätzten Einzelposition; ein zusammenfassender Hinweis beschreibt die Methode.

`BuchungFinanzenDTO.offeneJahressalden` liefert nicht ausgeglichene Mietjahre bis zum aktuellen Kalenderjahr. Grundlage bleibt dieselbe bestehende `mitJahresstand(...).saldo()`-Berechnung mit der vereinbarten Jahresmiete und den Zahlungsvorgängen des jeweiligen Jahres. Positive und negative Jahressalden werden getrennt ausgegeben; es werden keine Jahre miteinander verrechnet oder Beträge übertragen. Die Abrechnungsseite nennt die Jahre bereits im Buchungskopf und erläutert Einzelbeträge neben dem aktuellen Jahressaldo. Offene Vorjahre bleiben im Saldo-Filter sichtbar.

## Hintergrundprüfung ab 2.9.6

Nach einem erfolgreichen Commit plant der Hibernate-Listener die Warnprüfung im eigenen Executor ein. Er übergibt den Mandanten ausdrücklich; der Worker stellt den vorherigen Thread-Kontext anschließend wieder her. Pro Mandant wird höchstens eine Aufgabe vorgemerkt. Änderungen während der Berechnung werden in einem Folgedurchlauf verarbeitet. Rollbacks lösen keine Aufgabe aus. Die Speicherantwort wartet weder auf Jahresberechnungen noch auf Warnmails. Fehler werden protokolliert; weitere Änderungen können die Prüfung erneut auslösen. Die Aufgaben liegen im Arbeitsspeicher, werden beim regulären Herunterfahren abgearbeitet und nach einem Prozessabbruch durch spätere Änderungen erneut angestoßen.

Ab Version 2.9.8 werden vordatierte Anzahlungs-Eingänge mit noch nicht erreichtem Zahlungsdatum vor dem Mietjahr für die Prognose dem Mietjahr zugeordnet. Beim Erreichen des erfassten Zahlungsdatums zählt der Eingang im tatsächlichen Zahlungsjahr. Die Zahlungsbewegung selbst wird nicht geändert.
