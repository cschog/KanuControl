# Bearbeitung des Abrechnungsmailtexts

`node tests/mailtext-bearbeitung/server.cjs` starten, danach `KC_PLAYWRIGHT_MODULE=/pfad/zu/playwright node tests/mailtext-bearbeitung/browser.cjs` ausführen.

Prüft den tatsächlichen BuchungsnachrichtDialog bei 1280 und 390 Pixeln: Übernahmeaktion im sichtbaren Dialogfuß, Mailtext/Betreff ändern, Version weiterreichen, Prüfbestätigung zurücksetzen, Ausführung erst nach erneuter Prüfung mit aktuellem Fingerprint. Bei einem simulierten Speicherfehler bleiben Eingaben erhalten und die Übernahme wiederholbar. Alle API-Aufrufe sind lokal ersetzt; es werden keine Buchungen geändert und keine E-Mails versendet.
