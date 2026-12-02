#!/usr/bin/env python3
"""Run as root on monitoring-prod after Proxmox installation; never edits SMTP secrets."""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time
import urllib.request
import datetime as dt

ROOT = Path(__file__).resolve().parent


def command(args):
    subprocess.run(args, check=True)


def get(url):
    with urllib.request.urlopen(url, timeout=10) as r:
        return r.read()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--apply', action='store_true')
    args = parser.parse_args()
    if not args.apply:
        parser.error('Use --apply only after explicit activation approval')
    if os.geteuid() != 0 or subprocess.check_output(['hostname', '-s'], text=True).strip() != 'monitoring-prod':
        raise ValueError('Root on monitoring-prod required')
    os.umask(0o077)
    text = get('http://192.168.100.2:9101/metrics').decode()
    if 'kc_offline_last_attempt_seconds' not in text:
        raise ValueError('Proxmox status endpoint not ready; no changes made')
    base = Path('/opt/monitoring')
    prom = base / 'prometheus.yml'
    am = base / 'alertmanager/alertmanager.yml'
    old_prom, old_am = prom.read_text(), am.read_text()
    needle = '  - /etc/prometheus/rules/kc-backup.yml'
    matcher = 'alertname=~"KCBackup.*"'
    if old_prom.count(needle) != 1 or old_am.count(matcher) != 1:
        raise ValueError('Expected existing configuration changed; review first')
    new_prom = old_prom.replace(needle, needle + '\n  - /etc/prometheus/rules/kc-offline-backup.yml')
    new_prom += "\n  - job_name: 'kc-offline-proxmox'\n    static_configs:\n      - targets: ['192.168.100.2:9101']\n"
    new_am = old_am.replace(matcher, 'alertname=~"(KCBackup|OfflineBackup).*"')
    snapshot = Path('/var/backups/kc-offline-monitoring-' + dt.datetime.now().strftime('%Y%m%d-%H%M%S'))
    snapshot.mkdir(mode=0o700)
    (snapshot / 'prometheus.original.yml').write_text(old_prom)
    (snapshot / 'alertmanager.original.yml').write_text(old_am)
    rule = base / 'rules/kc-offline-backup.yml'
    if rule.exists() or rule.is_symlink():
        raise ValueError('Rule file already exists; reviewed update needed')
    prom_image = subprocess.check_output(['docker', 'inspect', '-f', '{{.Image}}', 'prometheus'], text=True).strip()
    am_image = subprocess.check_output(['docker', 'inspect', '-f', '{{.Image}}', 'alertmanager'], text=True).strip()
    stage = snapshot / 'stage'
    (stage / 'rules').mkdir(parents=True)
    shutil.copytree(base / 'rules', stage / 'rules', dirs_exist_ok=True)
    shutil.copyfile(ROOT / 'monitoring/prometheus-rules.yml', stage / 'rules/kc-offline-backup.yml')
    (stage / 'prometheus.yml').write_text(new_prom)
    (stage / 'alertmanager.yml').write_text(new_am)
    (stage / 'smtp_password').write_text('validation-placeholder')
    command(['docker', 'run', '--rm', '--user', '0:0', '--network', 'none', '--read-only', '--entrypoint', '/bin/promtool',
             '-v', str(stage) + ':/etc/prometheus:ro', prom_image, 'check', 'config', '/etc/prometheus/prometheus.yml'])
    command(['docker', 'run', '--rm', '--user', '0:0', '--network', 'none', '--read-only', '--entrypoint', '/bin/amtool',
             '-v', str(stage) + ':/etc/alertmanager:ro', am_image, 'check-config', '/etc/alertmanager/alertmanager.yml'])
    try:
        shutil.copyfile(stage / 'rules/kc-offline-backup.yml', rule)
        rule.chmod(0o644)
        prom.write_text(new_prom)
        am.write_text(new_am)
        command(['docker', 'kill', '--signal=HUP', 'alertmanager'])
        command(['docker', 'kill', '--signal=HUP', 'prometheus'])
        for attempt in range(120):
            state = json.loads(get('http://127.0.0.1:9090/api/v1/rules'))
            group = [g for g in state['data']['groups'] if g['name'] == 'kc-offline-backup']
            if group and len(group[0]['rules']) == 7 and all(r.get('health') == 'ok' for r in group[0]['rules']):
                break
            time.sleep(1)
        else:
            raise RuntimeError('Offline rules did not become healthy')
        status = json.loads(get('http://127.0.0.1:9093/api/v2/status'))
        if '(KCBackup|OfflineBackup)' not in status.get('config', {}).get('original', ''):
            raise RuntimeError('Alertmanager did not load the extended receiver route')
    except Exception:
        prom.write_text(old_prom); am.write_text(old_am); rule.unlink(missing_ok=True)
        command(['docker', 'kill', '--signal=HUP', 'alertmanager'])
        command(['docker', 'kill', '--signal=HUP', 'prometheus'])
        raise
    # Reuse the already-tested AM mail smoke test with its own test alert family.
    test = ROOT / 'monitoring/test-mail.py'
    command(['/usr/bin/python3', str(test)])
    print('APPLIED seven offline rules and receiver route; no container restarted. Snapshot: ' + str(snapshot))


if __name__ == '__main__':
    try:
        raise SystemExit(main())
    except Exception as error:
        print('Monitoring installation failed: ' + type(error).__name__, file=sys.stderr)
        raise SystemExit(1)
