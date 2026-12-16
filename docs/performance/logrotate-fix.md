# Logrotate-Fix für edge-prod

## Ursache und Änderung

Der bisherige Installer schrieb die Regel mit `Path.write_text`, ohne Eigentümer oder Modus festzulegen. Vorhandene Rechte bleiben dabei erhalten, neue Rechte hängen von der umask ab (0664 ist bei umask 0002 möglich). Die damalige umask ist nicht nachgewiesen. Zudem überschnitt sich der explizite Pfad mit `/var/log/nginx/*.log`.

Der Installer migriert beide bekannten API-Accesslog-Zeilen auf `/var/log/nginx/kc-performance/timing.log`. Die Nginx-Standardlogs bleiben bestehen. Die eigene Regel verwendet daily, rotate 7, maxsize 10M, compress und delaycompress sowie das distributionsübliche `invoke-rc.d nginx rotate`. Die alte Performance-Datei wird weder verschoben noch gelöscht und bleibt unter der bestehenden Nginx-Regel.

Konfigurationsdateien werden atomar als root:root mit 0644 installiert. Vor dem Nginx-Reload werden die vollständige Logrotate-Konfiguration und Nginx geprüft (Exit-Code muss 0 sein). Bei Fehlern werden Inhalte und ursprüngliche Metadaten wiederhergestellt. Sicherungen liegen unter `/root/kc-nginx-timing-*`, einschließlich manifest.txt und metadata.json.

Ein eigener stündlicher Timer aktiviert den bestehenden logrotate.service. Dadurch werden täglicher und stündlicher Aufruf über dieselbe systemd-Unit serialisiert und dieselbe Statusdatei verwendet. **Alle installierten Regeln werden dadurch zusätzlich stündlich geprüft.** Zeitkriterien bleiben bestehen; Größenkriterien anderer Regeln können früher greifen. Kein `--force`, kein Serverneustart. Die Timeraktivierung kann einen regulär fälligen Lauf auslösen.

10M ist keine harte Obergrenze: Wachstum bis zur nächsten Prüfung (stündlich plus bis zu fünf Minuten Verzögerung) kommt hinzu. Sieben Generationen begrenzen die Anzahl, nicht eine garantierte Bytezahl. Das neue Logverzeichnis liegt außerhalb des vorhandenen Nginx-Wildcards.

## Anwendung auf edge-prod

Das aktualisierte Skript vom lokalen Rechner nach `/home/chris/kc-install-edge-timing.py` übertragen. In der bestehenden Root-Sitzung:

```sh
python3 /home/chris/kc-install-edge-timing.py
```

Nur nach erfolgreichem Abschluss:

```sh
logrotate --debug /etc/logrotate.conf
rc=$?
printf 'Debug-Exit-Code: %s\n' "$rc"
nginx -t
stat -c '%U:%G %a %n' /etc/logrotate.d/kc-performance-timing
systemctl list-timers --all --no-pager kc-performance-logrotate.timer logrotate.timer
ls -lh /var/log/nginx/kc-performance/timing.log
```

Einen bekannten ADMIN-Performance-Aufruf durchführen und die neue Logausgabe prüfen. Der Debug-Lauf führt keine Rotation und keine postrotate-Skripte aus. Das Reopen-Verhalten ist daher beim nächsten regulären Lauf zusätzlich zu beobachten. Für die Wiederholbarkeitsprüfung kann dasselbe Installationsskript erneut ausgeführt werden.

## Tests und Grenzen

Isolierte Python-Tests: Migration, zweimalige Installation, 0644, Validierungsreihenfolge und Wiederherstellung einschließlich 0664 bei simuliertem Debug-Fehler bestanden.

Debian-Bookworm-Container: zweimalige Installation mit echtem Nginx und Logrotate sowie anschließender vollständiger Debug-Lauf bestanden, root:root 644 bestätigt. Systemctl war im Container simuliert; Timeraktivierung und echter Nginx-Reload wurden dort nicht ausgeführt. Die Timer-Unit wurde anschließend in einem separaten Debian-Container mit `systemd-analyze verify` erfolgreich validiert. Kein PROD-Zugriff und keine erzwungene Rotation.

Die Untersuchung fand weitere Logrotate-Installationen in Backup-Werkzeugen für andere Hosts. Diese erzeugen nicht die betroffene KC-Performance-Regel und wurden nicht verändert.
