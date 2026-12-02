# Airbnb → KC: Bootshaus ab 2027

## Umfang

Der Import übernimmt Airbnb-Reservierungen mit **Anreise ab 1. Januar 2027** in das Mietobjekt **Bootshaus**, ausschließlich als eine Position **Bootshaus komplett** (EG mit Wiese und OG). Ein aktivierter Import kann bereits vor Januar laufen und die Buchungen für 2027 übernehmen. Es handelt sich um einen Datumsfilter, nicht um einen erst am 1. Januar startenden Dienst.

Der als Airbnb-Inserat gekennzeichnete Mietbereich muss eindeutig „Bootshaus komplett“ sein. Seine Belegungsregeln müssen EG mit Wiese und OG einschließen. Einzelne Etagen müssen nicht für Airbnb aktiviert werden. Werden noch die früheren EG/OG-Importeinstellungen verwendet, müssen diese einmal neu gespeichert werden; bestehende Buchungen werden nicht automatisch umgebaut.

Eine Reservierung wird durch den Buchungsverweis im Airbnb-Feed erkannt. Allgemeine „Not available“-Zeiträume und zurückgespiegelte KC-Ereignisse werden nicht als Buchungen angelegt. KC verwendet das exklusive Airbnb-Enddatum als Abreisetag und ergänzt die am Mietobjekt eingestellten Uhrzeiten.

Neue Buchungen haben die Quelle **AIRBNB** und den Status **BESTAETIGT**. Die normale Buchungslogik prüft Mietbereiche, Kapazität, Sperrzeiten, Puffer und Stammdaten. Der Import versendet keine E-Mails und erzeugt keine Buchungs-PDFs. Gastdaten und Preise lassen sich anschließend über die vorhandenen KC-Funktionen ergänzen.

## Einrichtung nach Bereitstellung

1. Server und Client aus den aktualisierten Quellen bauen und über den üblichen Veröffentlichungsweg bereitstellen. Die globale Liquibase-Migration `2026-12-02-airbnb-kalender-import.xml` wird benötigt.
2. Unter **Vermietung → Verwaltung → Vorlagen & Anbindungen → Airbnb-Kalender** das **Bootshaus** wählen.
3. Im Bereich **Airbnb → KC: Bootshaus importieren** den direkt von Airbnb kopierten iCal-Exportlink eingeben. Der vorhandene Link von `kc.kanucontrol.de/api/kalender/airbnb/…` gehört zur Gegenrichtung und ist hier ungeeignet.
4. Import aktivieren und speichern, anschließend **Jetzt synchronisieren** wählen.
5. Die übernommene Buchung öffnen, den tatsächlichen Gast zuordnen oder ergänzen sowie Personenzahl und Airbnb-Zahlungen prüfen. Der Kalender enthält keine vollständigen Gast- oder Preisdaten. Die anfänglichen KC-Katalogpreise sind keine aus Airbnb ausgelesenen Preise oder Auszahlungen.

Der Exportlink wird serverseitig für den Abruf gespeichert. Er wird von der Konfigurations-API nicht zurückgegeben und nach dem Speichern aus dem Eingabefeld entfernt. Ein Airbnb-Passwort wird weder benötigt noch gespeichert. Datenbank und Sicherungen müssen wie andere vertrauliche KC-Daten geschützt bleiben. Es werden nur zugelassene Airbnb-HTTPS-Kalenderadressen abgerufen; Weiterleitungen, fremde Hosts und übergroße Antworten werden abgelehnt.

Der automatische Abruf erfolgt standardmäßig alle 15 Minuten, erstmals eine Minute nach Serverstart. Konfigurierbar über `vermietung.airbnb.import-intervall-ms` und `vermietung.airbnb.import-start-ms`. Die Aktivierung bezieht sich nur auf diese KC-Importkonfiguration; der vorhandene KC→Airbnb-Export wird unabhängig verwaltet.

## Einstieg in Vermietung und offene Aufgaben

Beim Öffnen von **Vermietung** prüft KC offene Airbnb-Aufgaben und öffnet direkt die erste zugehörige KC-Buchung, sortiert nach Anreise. Hinweise nennen fehlende Gastdaten, fehlende Personenzahl und die notwendige Prüfung der Beträge. **Angaben ergänzen** öffnet die Bearbeitung.

Nach dem Speichern und Prüfen wird **Daten und Beträge geprüft** gewählt. Fehlender Gastname oder fehlende Personenzahl können nicht weggeklickt werden. Der Button bestätigt ausdrücklich auch die manuelle Betragsprüfung; eine automatische Kontrolle der Airbnb-Preise ist mit dem Kalender nicht möglich. Eine Prüfsumme verhindert das Bestätigen eines inzwischen veralteten Stands.

**Nächste offene Airbnb-Aufgabe** führt zum nächsten Fall. **Zur Vermietungsübersicht** öffnet das normale Menü ohne erneute automatische Weiterleitung. Nicht importierbare Ereignisse sind dort mit **Import prüfen** sichtbar. Ein Fehler beim Laden der Aufgaben sperrt den übrigen Vermietungsbereich nicht.

Nach erfolgreicher Prüfung wird dieselbe Buchung beim nächsten Einstieg nicht erneut vorgelegt. Neue Airbnb-Zeiten, verschwundene Ereignisse oder neue Konflikthinweise öffnen die Aufgabe wieder. Ein identischer Kalenderabruf lässt erledigte Aufgaben erledigt.

## Abgleich und Konflikte

- Ereignisse sind durch Mandant, Mietobjekt und Airbnb-UID eindeutig zugeordnet. Wiederholte Abrufe erzeugen keine zweite Buchung.
- Eine passende bereits manuell erfasste Airbnb-Buchung wird als möglicher Doppelbestand erkannt. In der Importverwaltung kann die bestehende Buchung mit passendem Zeitraum ausdrücklich zugeordnet werden.
- Airbnb-Terminänderungen werden nur automatisch übernommen, solange KC die ursprünglichen Kalenderzeiten hat und die Buchung reserviert oder bestätigt ist. Lokale Terminänderungen sowie abgeschlossene/stornierte Buchungen werden nicht überschrieben.
- Gastzuordnung, Bemerkungen, Teilnehmer und andere lokale Ergänzungen bleiben beim Abgleich erhalten.
- Explizite Stornierungen und aus dem Feed verschwundene zukünftige Buchungen erzeugen einen Prüfhinweis. Sie löschen oder stornieren keine KC-Buchung automatisch. Historische Buchungen bleiben erhalten.
- Netzwerkfehler und ungültige Kalender ändern keine Buchung. Jeder Buchungsimport läuft in einer eigenen Transaktion; ein Konflikt rollt auch einen gerade neu angelegten Platzhaltergast zurück und verhindert die übrigen Reservierungen nicht.
- Importierte Buchungszeiträume werden nicht wieder in den KC→Airbnb-Feed gespiegelt. Eigene KC-Puffer bleiben im Export enthalten. Die Belegung innerhalb von KC und auf der Homepage bleibt wirksam.
- Es findet keine Änderung der Reservierung auf Airbnb statt. Preis-, Gast- oder Terminänderungen in KC schreiben nicht nach Airbnb zurück.

## Erster bekannter Fall

Der vom Nutzer am 2. Dezember 2026 bereitgestellte Airbnb-Feed wurde lesend abgerufen. Er enthielt eine Reservierung **5.–7. März 2027** und zwei allgemeine Kalendersperren. Der Name **Imme Arink** stammt aus der Angabe des Nutzers, nicht aus dem Feed. Der Feed stellt einen Reservierungsverweis und die letzten vier Telefonnummernziffern bereit; diese Telefonnummernziffern werden nicht in die Importtabellen übernommen.

Nach der ersten echten Übernahme ist diese Reservierung dem Gast Imme Arink zuzuordnen. Der lokale Browsertest verwendet ausschließlich simulierte Gäste, Buchungsnummern und Kalenderlinks. Er ist kein Nachweis einer produktiven Übernahme.

## Prüfungen

Serverprüfungen decken Parser und tatsächlich bereitgestelltes Feedformat, Datumsfilter, EG/OG, Dubletten, Änderungen, lokale Ergänzungen, Stornierungen, Netzwerkfehler, Transaktionsrollback, Migration/Rollback, Mandantentrennung, Rollenrechte und Aufgabenprüfung ab. Bestehende Buchungs-, Preis- und Homepageprüfungen werden mit ausgeführt.

Der Browsertest liegt unter `kanucontrolClient/tests/airbnb-import`. Er startet die echten Komponenten mit simulierten API-Antworten, ohne produktive Buchungen anzulegen. Lokaler Aufruf:

```sh
npx vite --config tests/airbnb-import/vite.config.mts
node tests/airbnb-import/check.mjs
```

Zusätzlich werden TypeScript-Projektprüfung und vollständiger Client-Produktionsbuild ausgeführt. Der Rückimport muss nach Veröffentlichung mit dem echten Airbnb-Link und der tatsächlichen KC-Belegung geprüft werden.
