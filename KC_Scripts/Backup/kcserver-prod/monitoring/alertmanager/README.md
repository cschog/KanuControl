# Zentraler SMTP-Versand: vorbereitet, noch nicht aktiviert

Root-Kommando auf monitoring-prod:

```bash
bash /home/chris/kc-alertmanager/install.sh
```

Voraussetzung: /root/manitu-smtp-password als root-eigene reguläre Datei 0600
mit genau einer Passwortzeile; keine Ausgabe des Passworts. Der unprivilegierte
SSH-Zugang kann die Datei nicht prüfen. Das erledigt das Root-Skript am Anfang.

Verwendet den offiziellen Container prom/alertmanager:v0.35.1 und pinnt nach
Download die exakte RepoDigest. Version laut
[offiziellen Releases](https://github.com/prometheus/alertmanager/releases/tag/v0.35.1).
SMTP über mail.manitu.de:587, STARTTLS erforderlich, Zertifikatsprüfung aktiv;
Passwortdatei entsprechend der
[Alertmanager-Konfiguration](https://prometheus.io/docs/alerting/latest/configuration/).
SMTP-TLS-Handshake vom Server wurde bereits erfolgreich geprüft.

Der Installer sichert Compose/Prometheus unter /var/backups/kc-alertmanager-*.
Er verändert ausschließlich die vorbereiteten zentralen Konfigurationsdateien,
erstellt den Alertmanager mit persistentem Volume und lädt Prometheus per HUP
ohne Neustart neu. Andere Container werden nicht erneuert. Port 9093 ist auf
dem Host ausschließlich an 127.0.0.1 gebunden. Keine neuen öffentlichen Ports.
Nur Alarme KCBackup.* erhalten den Mailweg; andere Alarmfamilien werden durch
diese neue Route nicht versendet. Secrets bleiben auf dem Server, außerhalb Git.

Konfigurationsprüfung mit amtool/promtool in netzlosen Read-only-Containern
vor Aktivierung. Vorhandene Produktivkonfiguration muss den gelesenen
Prüfsummen entsprechen, sonst Abbruch. Bestehende Alertmanager-Installation
wird nicht überschrieben. Bei Aktivierungsfehler automatische Rücknahme der
Compose-/Prometheus-Änderungen; neue Secrets und Volume geschützt zur Diagnose
aufbewahrt. Wiederholung nach Fehler nur nach Zustandsprüfung.

Anschließend synthetischer KCBackupMailTest an c.schog@icloud.com von
info@kanucontrol.de. Test prüft abgeschlossene Benachrichtigung anhand der
Latenz-Histogrammzählung und unveränderter Fehlerzahl; reine Versuche genügen
nicht. Nur dieser Testalarm wird danach aufgelöst, bestehende Alarme bleiben
unverändert. Eine Entwarnungsmail kann nach fünf Minuten folgen. Empfang vom
Benutzer bestätigen lassen. Keine Empfehlung, echte Backupfehler zu erzeugen.

Stand: Bash-Syntax und eingebettete Python-Blöcke lokal geprüft. Container-
Konfigurationsvalidierung, Passwort-/SMTP-Anmeldung und End-to-End-Mailtest
stehen bis zur Ausführung des Root-Skripts noch aus.
