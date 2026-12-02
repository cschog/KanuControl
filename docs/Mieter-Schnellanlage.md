# Mieter direkt in der Buchung auswählen oder anlegen

In der Buchungsbearbeitung im Abschnitt **Mieter und Veranstalter** einen Namen eingeben. KC zeigt vorhandene Personen/Mieter zur Auswahl an. Über **„[Name] als Mieter anlegen oder zuordnen“** wird der Name für die Schnellanlage übernommen. Vor- und Nachname lassen sich vor der Übernahme prüfen, insbesondere bei mehrteiligen Namen.

Der Server gleicht Vor- und Nachnamen vor der Anlage erneut mit vorhandenen, nicht zusammengeführten Mietern desselben Mandanten ab. Groß-/Kleinschreibung, Unicode-Darstellung und mehrfache Leerzeichen werden vereinheitlicht. Ein eindeutiger Treffer wird übernommen; seine bisherigen Kontaktdaten und Kennzeichnungen bleiben erhalten. Bei mehreren namensgleichen Mietern muss der passende vorhandene Eintrag ausdrücklich in der Suche gewählt werden. Unterschiedliche Schreibweisen werden nicht automatisch als dieselbe Person behandelt.

Ist kein Mieter vorhanden, wird er mit Vor- und Nachnamen angelegt. Bei einer Airbnb-Buchung erhält der neue Mieter die Airbnb-Kennzeichnung. Adresse, E-Mail, Telefonnummer und weitere Stammdaten sind für diesen Schritt nicht erforderlich und können später unter **Mieter** ergänzt werden. Der neue Mieter ist sofort gespeichert; die Zuordnung zur Buchung muss anschließend über das Speichern der Buchung übernommen werden. Ein Abbruch der Buchungsbearbeitung entfernt den bereits angelegten Mieter nicht.

Eine neue Texteingabe hebt die bisherige Mieterauswahl auf. Bloßer Text gilt nicht als ausgewählter Mieter: Vorhandenen Treffer auswählen oder die Schnellanlage abschließen. Im Lesemodus lässt sich kein Mieter anlegen.

Die neue Route `POST /api/vermietung/mieter/schnellanlage` steht nur ADMIN und VERMIETUNG zur Verfügung. Eine PostgreSQL-Transaktionssperre serialisiert parallele Schnellanlagen innerhalb desselben Mandanten. Der bestehende Mieterbereich bleibt unverändert; eine Datenbankmigration ist nicht nötig. Server und Client müssen gemeinsam veröffentlicht werden.

Geprüft mit Servertests für Namensabgleich, Neuanlage, unveränderte Bestandsdaten, Mehrdeutigkeit, zusammengeführte Alteinträge, Mandantenkontext und Rollenrechte sowie den vorhandenen Mietertests. Der Browsertest unter `kanucontrolClient/tests/mieter-schnellanlage` prüft Auswahl, Texteingabe, Neuanlage, Rückgabe eines vorhandenen Mieters, Konfliktanzeige und Lesemodus mit simulierten API-Antworten auf Mobil- und Desktopbreite. Zusätzlich wird der Client-Produktionsbuild ausgeführt.
