# Spec A – KC Deployment-Retention und Konfigurationsbackups

Implementierungspaket und überprüfbare Aktivierungsvorbereitung, Stand 01.12.2026.
Produktiv aktiviert nach ausdrücklicher Freigabe. Details zu Prüfungen, regulärer
Retention und Rollback: [Aktivierungsprotokoll](docs/AKTIVIERUNG.md).

| Ablage | Inhalt |
|---|---|
| backup/ | Daily/Weekly/Monthly, gemeinsame Bibliothek, Konfiguration, neue Betriebs-README |
| deployment/ | Sicherer Deployment-Einstieg, Remote-Empfänger, JAR-Retention und Schutzliste |
| monitoring/ | Watchdog, Cron, Logrotate, Node-Exporter-/Promtail-/Prometheus-Vorlagen |
| proxmox/ | Separat freizugebende Mount-, UUID-, Export- und vzdump-Absicherung |
| tests/ | Isolierte Linux-Integrationstests und expliziter NFS-Hardlink-Probe |
| docs/ | Analyse, Mail, Installation, Rollback, Proxmox-Vorschlag, Testergebnisse |

Start: [Analyse](docs/ANALYSE.md), [Installation](docs/INSTALLATION.md),
[Betrieb und Restore](backup/README.md), [Mail](docs/MAIL.md),
[Proxmox/NFS](docs/PROXMOX.md), [Testergebnisse](docs/TESTERGEBNISSE.md).

Keine neue Hardware oder externe Backup-Dienstleistung benötigt. Noch offen:
Zentraler externer Benachrichtigungsweg für die inzwischen aktiven Alarmregeln
und vollständiger Anwendungsrestore in isolierter VM. SMTP, Backup, Proxmox/NFS, lokaler Watchdog
und Metrik-/Logübertragung sind aktiv. Authentifizierungsmaterial wird nicht
mitgeliefert.
