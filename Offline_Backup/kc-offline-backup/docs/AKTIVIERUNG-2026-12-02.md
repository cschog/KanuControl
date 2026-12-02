# Aktivierung am 02.12.2026

Nach ausdrücklicher Freigabe produktiv eingerichtet:

- Proxmox-Controller und Secrets root-exklusiv; PostgreSQL-Client 17.12 installiert.
- Alle 18 Cron-Aufrufe auf sechs VMs über Quellenadapter; Marker aus echten aktuellen Archiven initialisiert.
- HA-Automation geändert und zurückgelesen; feste Mitternachtsabschaltung entfernt.
- Monatlicher Cron am Zweiten 20:10 Europe/Berlin, Watchdog alle zehn Minuten; alter Doppeljob entfernt.
- Je VM neuestes abgeschlossenes Backup; vollständige DB-/Konfigurationsbereiche.
- Platzbereinigung älteste verwaltete ungeschützte Stände; neuesten Stand erhalten.
- Metrikdienst aktiv; Zugriff von Monitoring erfolgreich, Zugriff von KC-Server mit 403 abgewiesen.
- Sieben zentrale Alarmregeln gesund und erweiterte Alertmanager-Route geladen; HUP ohne Container-Neustart.
- Proxmox-SMTP-Test übergeben. Zentraler SMTP-Test erfolgreich, synthetischer Alarm anschließend aufgelöst. Eingang im Benutzerpostfach noch nicht bestätigt.

Snapshots:

- Proxmox: /var/backups/kc-offline-install-20261202-091909
- Gäste: je /var/backups/kc-offline-coordinator-20261202-0919xx
- Monitoring: /var/backups/kc-offline-monitoring-20261202-092141

Bei Aktivierung korrigiert: mkdir unter umask 077 erzeugte für den DynamicUser-Metrikdienst ein nicht lesbares Programmverzeichnis; explizit 0755 gesetzt. Installationscode enthält jetzt Dienstbereitschaftsprüfung. Zentrale Prüfung wartete zunächst nur 30 Sekunden bei einminütiger Regelauswertung; Änderung wurde automatisch zurückgenommen. Wartebudget auf 120 Sekunden erhöht, erneute Aktivierung erfolgreich.

Kein manueller Kopier-/Retentionslauf gestartet. MyBook6TB weiterhin off/unmounted. Erster regulärer Lauf am 02.12.2026 um 20:10; vollständige Hash-/Archivprüfung, tatsächliche Abschaltquittung und Restore vom neuen Zielstand stehen noch aus. Bestehende alte Oktober-Stände unverändert.
