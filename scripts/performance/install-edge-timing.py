#!/usr/bin/env python3
"""Run as root on edge-prod. Add bounded KC diagnostic access timing; validate/reload or restore."""
import datetime, os, pathlib, subprocess
if os.geteuid() != 0:
    raise SystemExit('Bitte auf edge-prod als root ausführen.')
root = pathlib.Path('/etc/nginx')
config = root / 'conf.d/kc-performance-timing.conf'
rotation = pathlib.Path('/etc/logrotate.d/kc-performance-timing')
log = '/var/log/nginx/kc-performance-timing.log'
text = r'''# Only ADMIN benchmark / explicit reload requests with a measurement UUID.
map "$host|$uri|$http_x_kc_measure" $kc_perf_log {
    default 0;
    "~^(test[.]kanucontrol[.]de|kc[.]kanucontrol[.]de)[|]/api/(admin/performance/(probe|ping|save)|veranstaltungen(/aktiv)?|active-schema)[|][0-9a-fA-F-]{36}$" 1;
}
log_format kc_performance escape=json
    '{"at":"$time_iso8601","host":"$host","id":"$http_x_kc_measure",'
    '"status":$status,"request_seconds":"$request_time",'
    '"upstream_connect_seconds":"$upstream_connect_time",'
    '"upstream_header_seconds":"$upstream_header_time",'
    '"upstream_response_seconds":"$upstream_response_time",'
    '"response_bytes":$body_bytes_sent}';
'''
changes = {config: text}
for name in ['test', 'kc']:
    path = (root / 'sites-enabled' / name).resolve()
    current = path.read_text()
    marker = '    location /api/ {'
    if current.count(marker) != 1:
        raise SystemExit(f'Erwartete API-Location nicht eindeutig: {path}')
    if 'access_log ' + log in current:
        continue
    if 'access_log' in current:
        raise SystemExit(f'Bestehende abweichende Accesslogs zuerst prüfen: {path}')
    addition = marker + '\n        # Preserve inherited standard access log; add only marked diagnostics.\n        access_log /var/log/nginx/access.log combined;\n        access_log ' + log + ' kc_performance if=$kc_perf_log;'
    changes[path] = current.replace(marker, addition)
changes[rotation] = log + ''' {
    daily
    rotate 7
    maxsize 10M
    missingok
    notifempty
    compress
    delaycompress
    create 0640 www-data adm
    sharedscripts
    postrotate
        if [ -f /run/nginx.pid ]; then kill -USR1 $(cat /run/nginx.pid); fi
    endscript
}
'''
backup = pathlib.Path('/root/kc-nginx-timing-' + datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
backup.mkdir(mode=0o700)
originals = {p: p.read_bytes() if p.exists() else None for p in changes}
for index, (path, data) in enumerate(originals.items()):
    if data is not None:
        (backup / str(index)).write_bytes(data)
(backup / 'manifest.txt').write_text('\n'.join(f'{i}: {p}' for i, p in enumerate(changes)))
try:
    for path, data in changes.items():
        path.write_text(data)
    subprocess.run(['nginx', '-t'], check=True)
    subprocess.run(['systemctl', 'reload', 'nginx'], check=True)
except BaseException:
    for path, data in originals.items():
        if data is None:
            path.unlink(missing_ok=True)
        else:
            path.write_bytes(data)
    subprocess.run(['nginx', '-t'], check=False)
    subprocess.run(['systemctl', 'reload', 'nginx'], check=False)
    raise
print('Aktiv. Sicherung:', backup)
print('Diagnoselog:', log)
print('Jetzt ADMIN-Vergleich auf TEST und PROD starten. Keine anderen Requests werden zusätzlich protokolliert.')
