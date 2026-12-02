#!/usr/bin/env python3
"""Opt-in pure HA template checks. No state/config writes or switch actions."""
import argparse
import json
from pathlib import Path
import re
import shlex
import time
import urllib.request


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--live-ha', action='store_true')
    args = parser.parse_args()
    if not args.live_ha:
        parser.error('Explicit --live-ha required; invokes pure template API only')
    old = Path('/root/scripts/mybook6tb-backup.sh').read_text()
    match = re.search(r'^HA_TOKEN=(.+)$', old, re.M)
    token = shlex.split(match.group(1))[0] if match else Path('/etc/kc-offline-backup/ha-token').read_text().strip()
    root = Path(__file__).resolve().parents[1]
    automation = json.loads((root / 'home-assistant/automation.proposed.json').read_text())
    expression = automation['actions'][0]['choose'][1]['conditions'][1]['value_template']
    def api(path, data=None):
        request = urllib.request.Request('http://192.168.100.10:8123/api/' + path,
                   data=None if data is None else json.dumps(data).encode(),
                   headers={'Authorization': 'Bearer ' + token, 'Content-Type': 'application/json'})
        with urllib.request.urlopen(request, timeout=15) as result:
            return result.read().decode()
    entities = ('switch.plug_kcbackup', 'input_text.backup_status')
    before = [json.loads(api('states/' + e))['state'] for e in entities]
    base = dict(run_id='a' * 32, target_uuid='08932c71-9e6d-4e55-9780-0c8670ab7341',
                unmounted=True, issued_at=time.time() - 5, backup_state='OK')
    cases = [('fresh', {}, 'RUNNING:' + 'a' * 32, True),
             ('expired', {'issued_at': time.time() - 600}, 'RUNNING:' + 'a' * 32, False),
             ('wrong_uuid', {'target_uuid': 'wrong'}, 'RUNNING:' + 'a' * 32, False),
             ('mounted', {'unmounted': False}, 'RUNNING:' + 'a' * 32, False),
             ('replay', {}, 'OK:' + 'a' * 32, False),
             ('other_run', {'run_id': 'b' * 32}, 'RUNNING:' + 'a' * 32, False),
             ('invalid_run', {'run_id': 'invalid'}, 'RUNNING:' + 'a' * 32, False)]
    for name, changes, state, expected in cases:
        data = dict(base, **changes)
        prefix = '{% macro states(entity) %}' + state + '{% endmacro %}\n'
        prefix += '{% set trigger = ' + json.dumps({'event': {'data': data}}) + ' %}\n'
        actual = api('template', {'template': prefix + expression}).strip()
        assert actual == str(expected), name
        print('PASS HA template:', name)
    after = [json.loads(api('states/' + e))['state'] for e in entities]
    assert before == after
    print('PASS: no switch/helper changes; no automation saved')


if __name__ == '__main__':
    main()
