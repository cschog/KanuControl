#!/usr/bin/env python3
"""Run as root on edge-prod. Add bounded KC diagnostic access timing; validate/reload or restore."""
import datetime, os, pathlib, subprocess, stat, json
if os.geteuid() != 0:
    raise SystemExit('Bitte auf edge-prod als root ausführen.')
root = pathlib.Path('/etc/nginx')
config = root / 'conf.d/kc-performance-timing.conf'
rotation = pathlib.Path('/etc/logrotate.d/kc-performance-timing')
old_log = '/var/log/nginx/kc-performance-timing.log'
log = '/var/log/nginx/kc-performance/timing.log'
logdir = pathlib.Path(log).parent
timer = pathlib.Path('/etc/systemd/system/kc-performance-logrotate.timer')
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
    if 'access_log ' + old_log + ' kc_performance if=$kc_perf_log;' in current:
        changes[path] = current.replace('access_log ' + old_log + ' kc_performance if=$kc_perf_log;', 'access_log ' + log + ' kc_performance if=$kc_perf_log;')
        continue
    if 'access_log ' + log + ' kc_performance if=$kc_perf_log;' in current:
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
        invoke-rc.d nginx rotate >/dev/null 2>&1
    endscript
}
'''
changes[timer] = '''[Unit]
Description=Hourly logrotate check for KC performance log size

[Timer]
OnCalendar=hourly
RandomizedDelaySec=5m
Persistent=true
Unit=logrotate.service

[Install]
WantedBy=timers.target
'''
# Use the existing service so daily and hourly triggers cannot rotate concurrently.
# This also evaluates other installed rules hourly, including their size criteria.
enabled = subprocess.run(['systemctl', 'is-enabled', timer.name], capture_output=True, text=True).stdout.strip() == 'enabled'
active = subprocess.run(['systemctl', 'is-active', timer.name], capture_output=True, text=True).stdout.strip() == 'active'
backup = pathlib.Path('/root/kc-nginx-timing-' + datetime.datetime.now().strftime('%Y%m%d-%H%M%S-%f'))
backup = backup.with_name(backup.name + '-' + str(os.getpid()))
backup.mkdir(mode=0o700)
originals = {p: p.read_bytes() if p.exists() else None for p in changes}
metadata = {p: (p.stat().st_uid, p.stat().st_gid, stat.S_IMODE(p.stat().st_mode)) for p in changes if p.exists()}
for index, (path, data) in enumerate(originals.items()):
    if data is not None:
        (backup / str(index)).write_bytes(data)
(backup / 'manifest.txt').write_text('\n'.join(f'{i}: {p}' for i, p in enumerate(changes)))
(backup / 'metadata.json').write_text(json.dumps({str(p): m for p, m in metadata.items()}, indent=2))
created_logdir = not logdir.exists()
reload_attempted = False
def write_file(path, data, owner, group, mode):
    temporary = path.with_name('.' + path.name + '.kc-' + str(os.getpid()))
    try:
        with temporary.open('xb') as stream:
            stream.write(data)
            os.fchown(stream.fileno(), owner, group)
            os.fchmod(stream.fileno(), mode)
        temporary.replace(path)
    finally:
        temporary.unlink(missing_ok=True)
try:
    if created_logdir:
        logdir.mkdir(mode=0o755)
        os.chown(logdir, 0, 0)
    if logdir.is_symlink() or not logdir.is_dir():
        raise RuntimeError('Unsicheres Logverzeichnis: ' + str(logdir))
    for path, data in changes.items():
        if path.is_symlink():
            raise RuntimeError('Unerwarteter Symlink: ' + str(path))
        write_file(path, data.encode(), 0, 0, 0o644)
    subprocess.run(['logrotate', '--debug', '/etc/logrotate.conf'], check=True)
    subprocess.run(['nginx', '-t'], check=True)
    subprocess.run(['systemctl', 'daemon-reload'], check=True)
    reload_attempted = True
    subprocess.run(['systemctl', 'reload', 'nginx'], check=True)
    # Start scheduling only after both configurations passed validation.
    subprocess.run(['systemctl', 'enable', '--now', timer.name], check=True)
except BaseException:
    for path, data in originals.items():
        if data is None:
            path.unlink(missing_ok=True)
        else:
            write_file(path, data, *metadata[path])
    if not active:
        subprocess.run(['systemctl', 'stop', timer.name], check=False)
    if not enabled:
        subprocess.run(['systemctl', 'disable', timer.name], check=False)
    subprocess.run(['systemctl', 'daemon-reload'], check=False)
    if reload_attempted:
        subprocess.run(['nginx', '-t'], check=True)
        subprocess.run(['systemctl', 'reload', 'nginx'], check=True)
    if created_logdir:
        try:
            logdir.rmdir()
        except OSError:
            pass  # Nginx may already have created a log; preserve its contents.
    raise
print('Aktiv. Sicherung:', backup)
print('Diagnoselog:', log)
print('Jetzt ADMIN-Vergleich auf TEST und PROD starten. Keine anderen Requests werden zusätzlich protokolliert.')
