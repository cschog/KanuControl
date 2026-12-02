#!/usr/bin/env python3
"""Reviewed installation only. --check is read-only; --apply never starts an offline backup."""
import argparse
import ast
import base64
import datetime as dt
from email.message import EmailMessage
import fcntl
import json
import os
from pathlib import Path
import re
import shlex
import shutil
import smtplib
import ssl
import subprocess
import sys
import time
import urllib.request

ROOT = Path(__file__).resolve().parent
sys.path.insert(0, str(ROOT / 'scripts'))
import offline_core as core


GUEST = r'''
import base64,json,os,re,subprocess,sys,datetime
from pathlib import Path
p=json.loads(base64.b64decode(sys.argv[1]))
assert os.geteuid()==0
profile=p['profile']
cron_file=profile.get('cron_file')
assert cron_file in (None,'/etc/cron.d/kc-backup')
old=Path(cron_file).read_text() if cron_file else subprocess.check_output(['crontab','-l'],text=True)
def rewrite_cron(old,profile):
    new=old
    for name,entry in profile['producers'].items():
        pattern=r'(?<!\S)(?:/bin/bash\s+)?'+re.escape(entry['original_script'])+r'(?=\s|$)'
        count=0; lines=[]
        for line in new.splitlines(True):
            if line.lstrip().startswith('#'): lines.append(line); continue
            line,n=re.subn(pattern,'/usr/bin/python3 /opt/kc-offline-coordinator/producer.py '+name,line)
            count+=n; lines.append(line)
        assert count==1, 'Expected one cron command: '+entry['original_script']
        new=''.join(lines)
    return new

for entry in profile['producers'].values():
    assert Path(entry['command'][-1]).is_file(), 'Missing intended backup script'
new=rewrite_cron(old,profile)
commands=[e['original_script'] for e in profile['producers'].values()]
processes=subprocess.check_output(['ps','-eo','args='],text=True).splitlines()
assert not any(any(command in line for command in commands) for line in processes), 'Backup producer active; retry in idle window'
if p['apply']:
    os.umask(0o077)
    snapshot=Path('/var/backups/kc-offline-coordinator-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
    snapshot.mkdir(mode=0o700)
    (snapshot / 'packages.before.tsv').write_bytes(subprocess.check_output(['dpkg-query', '-W', '-f=${binary:Package}\t${Version}\n']))
    (snapshot/'cron.original').write_text(old)
    (snapshot/'cron.path').write_text(cron_file or 'root-crontab')
    target=Path('/opt/kc-offline-coordinator')
    assert not target.exists(), 'Already installed; reviewed upgrade required'
    target.mkdir(mode=0o700)
    for name,value in p['files'].items():
        out=target/name; out.write_bytes(base64.b64decode(value)); out.chmod(0o700)
    config=Path('/etc/kc-offline-producer.json')
    assert not config.exists()
    config.write_text(json.dumps(profile,indent=2)); config.chmod(0o600)
    if cron_file:
        temporary=Path('/etc/cron.d/.kc-backup.offline-stage')
        temporary.write_text(new); temporary.chmod(0o644)
        os.replace(temporary,cron_file)
    else:
        subprocess.run(['crontab','-'],input=new,text=True,check=True)
    print('APPLIED '+str(snapshot))
else:
    print('CHECK_OK '+str(profile['vmid'])+' '+str(len(profile['producers']))+' cron entries')
'''


def guest(profile, apply=False):
    files = {name: base64.b64encode((ROOT / 'scripts' / name).read_bytes()).decode()
             for name in ('offline_core.py', 'producer.py')}
    payload = base64.b64encode(json.dumps(dict(profile=profile, apply=apply, files=files)).encode()).decode()
    result = json.loads(subprocess.check_output(['qm', 'guest', 'exec', str(profile['vmid']), '--',
                        '/usr/bin/python3', '-c', GUEST, payload], text=True))
    if result.get('exitcode') != 0:
        last = result.get('err-data', '').strip().splitlines()[-1:]
        reason = last[0] if last and last[0].startswith('AssertionError:') else 'guest check failed'
        raise RuntimeError('VM ' + str(profile['vmid']) + ': ' + reason)
    print(result.get('out-data', '').strip())
    return result


def token():
    text = Path('/root/scripts/mybook6tb-backup.sh').read_text()
    match = re.search(r'^HA_TOKEN=(.+)$', text, re.M)
    if not match:
        raise ValueError('Original HA credential source missing; reviewed upgrade required')
    value = shlex.split(match.group(1), comments=True)
    if len(value) != 1 or not re.fullmatch(r'[A-Za-z0-9._-]+', value[0]):
        raise ValueError('Unsupported HA credential format')
    return value[0]


def ha(secret, path, value=None):
    request = urllib.request.Request('http://192.168.100.10:8123/api/' + path,
              data=None if value is None else json.dumps(value).encode(),
              headers={'Authorization': 'Bearer ' + secret, 'Content-Type': 'application/json'})
    with urllib.request.urlopen(request, timeout=15) as result:
        return json.load(result)


def write_secret(path, data):
    fd = os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY | os.O_NOFOLLOW, 0o600)
    with os.fdopen(fd, 'wb') as stream:
        stream.write(data)


def bootstrap(c, profiles):
    source = Path(c['source'])
    for profile in profiles:
        for name, entry in profile['producers'].items():
            if not name.endswith('-daily'):
                continue
            selected = []
            for directory, pattern in entry['groups']:
                paths = [p for p in (source / directory).glob(pattern) if p.is_file() and not p.is_symlink()]
                latest = max(paths, key=lambda p: p.stat().st_mtime)
                before = core.fingerprint(latest)
                if not 0 <= dt.datetime.now().timestamp() - latest.stat().st_mtime <= 129600:
                    raise ValueError('Stale baseline group')
                core.validate_archive(latest, c['pg_restore'])
                if core.fingerprint(latest) != before:
                    raise ValueError('Baseline changed during validation')
                selected.append(latest)
            core.atomic_json(source / '.kc-offline-producers' / (name + '.json'),
                dict(schema=1, producer=name, status='OK', bootstrap_verified=True,
                     last_attempt=int(dt.datetime.now().timestamp()),
                     last_success=int(min(p.stat().st_mtime for p in selected)),
                     validated_outputs=[p.relative_to(source).as_posix() for p in selected]))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--apply', action='store_true')
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    if args.apply == args.check:
        parser.error('Choose exactly --check or --apply')
    if os.geteuid() != 0 or subprocess.check_output(['hostname', '-s'], text=True).strip() != 'proxmox':
        raise ValueError('Root on proxmox required')
    os.umask(0o077)
    c = json.loads((ROOT / 'config/kc-offline-backup.json').read_text())
    profiles = json.loads((ROOT / 'config/producer-profiles.json').read_text())
    for p in (ROOT / 'scripts').glob('*.py'):
        ast.parse(p.read_text())
    core.command(['bash', '-n', ROOT / 'scripts/mybook6tb-backup.sh'])
    core.mount_check(c['source_mount'], c['source_uuid'], True)
    if subprocess.check_output(['timedatectl', 'show', '-p', 'Timezone', '--value'], text=True).strip() != 'Europe/Berlin':
        raise ValueError('Monthly cron requires confirmed Europe/Berlin host timezone')
    if subprocess.run(['mountpoint', '-q', c['target_mount']]).returncode == 0:
        raise ValueError('Target mounted; refuse installation')
    secret = token()
    old_ha = ha(secret, 'config/automation/config/' + c['ha_automation_id'])
    expected_ha = json.loads((ROOT / 'home-assistant/automation.original.json').read_text())
    if old_ha != expected_ha:
        raise ValueError('HA automation changed; review first')
    if ha(secret, 'states/' + c['ha_switch'])['state'] != 'off':
        raise ValueError('Target plug not off; resolve ownership first')
    for profile in profiles:
        guest(profile)
    if not args.apply:
        from offline_backup import Worker
        Worker(c).inspect(dry=False)
        print('CHECK_OK: source, HA original, target off and all producer mappings. No changes made.')
        print('Apply also needs /root/manitu-smtp-password mode 0600; no offline backup is started by installer.')
        return 0
    password = core.secure_file('/root/manitu-smtp-password').read_bytes().rstrip(b'\r\n')
    if not password or b'\n' in password or b'\r' in password:
        raise ValueError('Invalid SMTP password file')
    for p in ('/etc/kc-offline-backup.json', '/etc/kc-offline-backup', '/etc/cron.d/kc-offline-backup',
              '/root/scripts/kc-offline', '/usr/local/lib/kc-offline-metrics',
              '/etc/systemd/system/kc-offline-metrics.service', '/etc/logrotate.d/kc-offline-backup',
              c['source'] + '/.kc-offline.coordination.lock', c['source'] + '/.kc-offline-producers'):
        if Path(p).exists() or Path(p).is_symlink():
            raise ValueError('Already installed: ' + p)
    stamp = dt.datetime.now().strftime('%Y%m%d-%H%M%S')
    snapshot = Path('/var/backups/kc-offline-install-' + stamp)
    snapshot.mkdir(mode=0o700)
    (snapshot / 'packages.before.tsv').write_bytes(subprocess.check_output(['dpkg-query', '-W', '-f=${binary:Package}\t${Version}\n']))
    with core.lock(c['lock_file'], posix=False):
        old_cron = subprocess.check_output(['crontab', '-l'], text=True)
        (snapshot / 'root.crontab').write_text(old_cron)
        shutil.copy2('/root/scripts/mybook6tb-backup.sh', snapshot / 'mybook6tb-backup.sh.original')
        core.atomic_json(snapshot / 'automation.original.json', old_ha)
        lines = [line for line in old_cron.splitlines(True) if line.lstrip().startswith('#') or '/root/scripts/mybook6tb-backup.sh' not in line]
        if len(old_cron.splitlines()) - len(lines) != 1:
            raise ValueError('Expected exactly one old monthly cron entry')
        subprocess.run(['crontab', '-'], input=''.join(lines), text=True, check=True)
        core.command(['apt-get', 'install', '-y', '--no-install-recommends', 'postgresql-client-17'])
        destination = Path('/root/scripts/kc-offline')
        destination.mkdir(mode=0o700)
        for p in (ROOT / 'scripts').glob('*.py'):
            shutil.copyfile(p, destination / p.name)
            (destination / p.name).chmod(0o700)
        private = Path('/etc/kc-offline-backup')
        if private.exists():
            raise ValueError('Existing secret directory; manual review required')
        private.mkdir(mode=0o700)
        write_secret(private / 'ha-token', secret.encode())
        write_secret(private / 'smtp-password', password)
        write_secret('/etc/kc-offline-backup.json', json.dumps(c, indent=2).encode())
        for key in ('state_dir', 'log_dir'):
            Path(c[key]).mkdir(mode=0o700, exist_ok=True)
        source = Path(c['source'])
        coordination = source / '.kc-offline.coordination.lock'
        if coordination.exists() or coordination.is_symlink():
            raise ValueError('Unexpected existing coordination lock; review first')
        write_secret(coordination, b'')
        (source / '.kc-offline-producers').mkdir(mode=0o700)
        with core.lock(coordination, wait=0, create=False):
            for profile in profiles:
                result = guest(profile, apply=True)
                core.atomic_json(snapshot / ('guest-' + str(profile['vmid']) + '.json'), result)
            bootstrap(c, profiles)
        from offline_backup import Worker
        worker = Worker(c)
        worker.readiness()
        proposed = json.loads((ROOT / 'home-assistant/automation.proposed.json').read_text())
        ha(secret, 'config/automation/config/' + c['ha_automation_id'], proposed)
        ha(secret, 'services/automation/reload', {})
        if ha(secret, 'config/automation/config/' + c['ha_automation_id']) != proposed:
            raise ValueError('HA configuration read-back mismatch')
        if ha(secret, 'states/' + c['ha_switch'])['state'] != 'off':
            raise ValueError('Unexpected power change during installation')
        shutil.copyfile(ROOT / 'scripts/mybook6tb-backup.sh', '/root/scripts/mybook6tb-backup.sh')
        Path('/root/scripts/mybook6tb-backup.sh').chmod(0o700)
        for src, dst in [('monitoring/kc-offline-backup.logrotate', '/etc/logrotate.d/kc-offline-backup'),
                         ('monitoring/kc-offline-metrics.service', '/etc/systemd/system/kc-offline-metrics.service')]:
            shutil.copyfile(ROOT / src, dst)
            Path(dst).chmod(0o644)
        metrics_program = Path('/usr/local/lib/kc-offline-metrics')
        metrics_program.mkdir(mode=0o755)
        metrics_program.chmod(0o755)
        shutil.copyfile(ROOT / 'monitoring/metrics-server.py', metrics_program / 'metrics-server.py')
        (metrics_program / 'metrics-server.py').chmod(0o644)
        import offline_metrics
        offline_metrics.publish(c['metrics_dir'], {})
        core.command(['systemctl', 'daemon-reload'])
        core.command(['systemctl', 'enable', '--now', 'kc-offline-metrics.service'])
        for attempt in range(20):
            try:
                with urllib.request.urlopen('http://192.168.100.2:9101/metrics', timeout=3) as response:
                    if b'kc_offline_last_attempt_seconds' in response.read():
                        break
            except OSError:
                pass
            time.sleep(0.5)
        else:
            raise ValueError('Metrics service not ready')
        # A clearly marked mail test; no fictitious successful backup status is written.
        message = EmailMessage()
        message['From'], message['To'] = c['mail_from'], c['mail_to']
        message['Subject'] = '[OFFLINE BACKUP TEST] proxmox SMTP setup'
        message.set_content('Spec B mail test. No offline backup has been run by the installer.')
        with smtplib.SMTP(c['smtp_host'], c['smtp_port'], timeout=30) as smtp:
            smtp.ehlo(); smtp.starttls(context=ssl.create_default_context()); smtp.ehlo()
            smtp.login(c['smtp_user'], password.decode()); smtp.send_message(message)
        # Activate monthly scheduling only after successful source, HA and SMTP setup.
        shutil.copyfile(ROOT / 'monitoring/kc-offline-backup.cron', '/etc/cron.d/kc-offline-backup')
        Path('/etc/cron.d/kc-offline-backup').chmod(0o644)
    print('APPLIED; no offline backup started. Snapshot: ' + str(snapshot))
    return 0


if __name__ == '__main__':
    try:
        raise SystemExit(main())
    except Exception as error:
        print('Installation stopped: ' + type(error).__name__ + ': ' + str(error)[:250], file=sys.stderr)
        print('If apply had started, old monthly cron may be disabled; inspect /var/backups/kc-offline-install-* and follow rollback instructions. Do not blindly retry.', file=sys.stderr)
        raise SystemExit(1)
