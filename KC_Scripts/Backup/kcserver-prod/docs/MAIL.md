# Mailversand über Manitu – aktiviert am 01.12.2026

Absender `info@kanucontrol.de`, Empfänger `c.schog@icloud.com`.
Laut [Manitu-Anleitung](https://www.manitu.de/blog/15/E-Mail-Protokolle-welches-soll-ich-verwenden/)
ist der Server `mail.manitu.de`, Port 465 mit implizitem TLS; Benutzername ist
die vollständige E-Mail-Adresse. Testmail vom Benutzer als angekommen bestätigt. Passwort nur auf dem Server.
Nicht in Git, Chat,
Shell-History, Paket oder Log ablegen.

kcserver-prod verwendet Exim4 mit `dc_use_split_config='false'`. Vor Änderungen
`/etc/exim4`, `/etc/mailname` und ggf. `/etc/email-addresses` root-exklusiv sichern.
Nach ausdrücklicher Aktivierungsfreigabe in
`/etc/exim4/update-exim4.conf.conf` konfigurieren:

```text
dc_eximconfig_configtype='smarthost'
dc_smarthost='mail.manitu.de::465'
```

Bestehende lokalen Domains, Schnittstellen und Weiterleitungsregeln erhalten.
In `/etc/exim4/exim4.conf.localmacros` ergänzen, vorhandene Makros prüfen:

```text
REMOTE_SMTP_SMARTHOST_PROTOCOL = smtps
REMOTE_SMTP_SMARTHOST_HOSTS_REQUIRE_TLS = *
REMOTE_SMTP_SMARTHOST_TLS_VERIFY_HOSTS = *
REMOTE_SMTP_SMARTHOST_TLS_VERIFY_CERTIFICATES = /etc/ssl/certs/ca-certificates.crt
```

Die installierte Transportvorlage unterstützt diese Makros. Authentifizierung
erfolgt aus `/etc/exim4/passwd.client`; root:Debian-exim, Modus 0640. Dort gezielt
einen Host-Eintrag setzen, ohne vorhandene fremde Einträge zu überschreiben:

```text
mail.manitu.de:info@kanucontrol.de:<PASSWORT DIREKT IM GESCHÜTZTEN EDITOR EINGEBEN>
```

Anschließend `update-exim4.conf`, `exim4 -bV`,
`exim4 -bP transport remote_smtp_smarthost` und Routing mittels
`exim4 -bt c.schog@icloud.com` prüfen. Erst nach gültiger Konfiguration
`systemctl reload exim4`. Einen angeforderten Testversand durchführen,
`/var/log/exim4/mainlog`, `paniclog`, Mailqueue und echten Eingang prüfen.
Kein SMTP-Debug mit Passwortausgabe verwenden.

Eine erfolgreiche sendmail-Annahme garantiert keine spätere Zustellung.
Queue/Exim-Fehler müssen überwacht werden; bei Einrichtung insbesondere
Hostname-Matching für passwd.client und TLS-Zertifikatsprüfung testen.
Lokale Einlieferungsfehler werden vom Backup separat gemeldet, ohne den
erfolgreichen Archivstand zurückzunehmen.

Rollback: gesicherte Exim-Konfiguration wiederherstellen, Konfiguration erneut
generieren und prüfen, Exim reload; Mailqueue nicht pauschal löschen.
