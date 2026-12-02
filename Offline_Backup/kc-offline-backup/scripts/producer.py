#!/usr/bin/env python3
"""Additive coordinator around existing backup commands. No changes to their retention."""
import json
import os
from pathlib import Path
import subprocess
import sys
import time

import offline_core as core


def files(groups, root):
    result = {}
    for directory, pattern in groups:
        for p in (root / directory).glob(pattern):
            if p.is_file() and not p.is_symlink():
                result[p] = core.fingerprint(p)
    return result


def main():
    os.umask(0o077)
    if os.geteuid() != 0 or len(sys.argv) != 2:
        raise ValueError('Usage (root): producer.py <registered-producer>')
    conf = json.loads(core.secure_file('/etc/kc-offline-producer.json').read_text())
    name = sys.argv[1]
    entry = conf['producers'][name]
    if not name.replace('-', '').isalnum():
        raise ValueError('Invalid producer name')
    root = Path('/mnt/mybook8tb')
    expected = '192.168.100.2:/mnt/mybook8tb/KC_Backup'
    rows = subprocess.check_output(['findmnt', '-rn', '-T', str(root), '-t', 'nfs,nfs4', '-o', 'SOURCE'], text=True).strip()
    if rows != expected:
        raise ValueError('Wrong/missing NFS export; no producer started')
    shared = root / '.kc-offline.coordination.lock'
    marker = root / '.kc-offline-producers' / (name + '.json')
    core.no_symlinks(marker)
    if not marker.parent.is_dir():
        raise ValueError('Coordinator not installed on server')
    for path in entry['command']:
        if not path.startswith('/'):
            raise ValueError('Absolute command paths required')
    with core.lock('/run/lock/kc-offline-producer.lock', wait=300, posix=False):
        with core.lock(shared, exclusive=False, wait=600, create=False):
            old = json.loads(marker.read_text()) if marker.exists() else {}
            status = dict(schema=1, producer=name, last_attempt=int(time.time()),
                          last_success=old.get('last_success', 0), status='RUNNING')
            core.atomic_json(marker, status)
            before = files(entry['groups'], root)
            code = 1
            try:
                core.command(entry['command'])
                after = files(entry['groups'], root)
                for directory, pattern in entry['groups']:
                    candidates = [p for p in after if p.parent == root / directory and p.match(pattern)]
                    if not candidates or not 0 <= time.time() - max(p.stat().st_mtime for p in candidates) <= entry.get('max_age', 129600):
                        raise ValueError('Missing/stale producer output group')
                validated = []
                for p, signature in after.items():
                    if before.get(p) != signature:
                        core.validate_archive(p, conf.get('pg_restore', '/usr/bin/pg_restore'))
                        if core.fingerprint(p) != signature:
                            raise ValueError('Producer output changed during validation')
                        validated.append(p.relative_to(root).as_posix())
                status.update(status='OK', last_success=int(time.time()), validated_outputs=validated)
                code = 0
            except Exception as error:
                status.update(status='ERROR', error_type=type(error).__name__)
                print('Coordinated producer failed: ' + type(error).__name__, file=sys.stderr)
            finally:
                status['exit_code'] = code
                core.atomic_json(marker, status)
            return code


if __name__ == '__main__':
    sys.exit(main())
