# Spec B Umsetzung für das monatliche MyBook6TB Backup

Stand 02.12.2026: **produktiv installiert und aktiviert** nach ausdrücklicher Freigabe.
Monatlicher Start am Zweiten um 20:10 Europe/Berlin; erster vollständiger Offline-Zyklus noch ausstehend.
Aktivierungsnachweis: [02.12.2026](docs/AKTIVIERUNG-2026-12-02.md).

Die neue Lösung kopiert die bestehenden KC_Backup-Inhalte in eigenständig
lesbare Monatsstände, erhält Hardlinks und verwendet --link-dest zwischen
geprüften neuen Ständen. Vor Veröffentlichung werden alle regulären Dateien
aus fixierter Quelle und Ziel mit SHA-256 verglichen sowie Archive vollständig
gelesen. Erst nach Synchronisation und erfolgreichem Aushängen erhält HA ein
zeitlich begrenztes Abschaltticket. Eine feste Abschaltung um Mitternacht entfällt.

| Ablage | Inhalt |
|---|---|
| scripts/ | Bash-Einstieg, Python-Controller, Sicherheitsfunktionen, Quellenadapter, Watchdog, Metriken und Loki-Versand |
| config/ | Zentrale Konfiguration und 18 registrierte Backup-Aufrufe auf sechs VMs |
| home-assistant/ | Original und vorgeschlagene Automation ohne Token |
| monitoring/ | Cron, Logrotate, schreibgeschützter Metrikdienst und sieben Alarmregeln |
| tests/ | Isolierte Linux-Tests sowie ausdrücklich aktivierbare reine HA-Template-Prüfung |
| install-proxmox.py | Lesender Check oder explizite Installation, kein automatischer Kopierlauf |
| install-monitoring.py | Zentraler Regel-/Routen-Anschluss, ohne Container-Neustart |
| stage-smtp-password.py | Erst nach Freigabe: vorhandenes SMTP-Passwort über SSH direkt nach Proxmox übertragen |

Details: [Bestandsaufnahme](docs/ANALYSE.md), [Auswahl und Kapazität](docs/AUFBEWAHRUNG.md), [Installation und Rollback](docs/INSTALLATION.md),
[Betrieb und Restore](docs/BETRIEB.md), [Prüfergebnisse](docs/TESTS.md).

Die MyBook6TB wurde nach Freigabe ausschließlich schreibgeschützt geprüft und
anschließend ausgehängt und ausgeschaltet. Rund 4,16 TiB sind verfügbar;
die Auswahl umfasst je VM die neueste gültige Sicherung und sämtliche DB-/
Konfigurationsbereiche, derzeit rund 220 GiB. Ziel sind zwölf Monatsstände.
Bei Platzmangel werden die ältesten verwalteten, ungeschützten Stände einzeln
entfernt und der freie Platz erneut geprüft. Der neueste gültige Stand bleibt
auch bei einem anschließend fehlgeschlagenen Lauf erhalten.

Die zwei alten Oktober-Verzeichnisse bleiben unverwaltet erhalten und werden
weder automatisch gelöscht noch als ungeprüfte Hardlink-Referenz verwendet.
Änderungen an HA, sechs VM-Cronablagen, Mail, Monitoring und Proxmox-Job
wurden am 02.12.2026 ausdrücklich freigegeben und aktiviert. Ein tatsächlicher
Pilotlauf mit Restore-Nachweis bleibt Teil der produktiven Abnahme.
