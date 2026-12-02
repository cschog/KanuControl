"""Bounded local log shipping. No backup mounts, HA control or credentials."""
import json
from pathlib import Path
import time
import urllib.request

import offline_core as core


def ship(c):
    position = Path(c['state_dir']) / 'loki-positions.json'
    old = json.loads(position.read_text()) if position.exists() else {}
    new = dict(old)
    streams = []
    stamp = time.time_ns()
    for p in sorted(Path(c['log_dir']).glob('*.log*')):
        if p.is_symlink() or not p.is_file() or p.name.endswith('.gz'):
            continue
        s = p.stat()
        key = str(s.st_dev) + ':' + str(s.st_ino)
        offset = old.get(key, 0)
        if offset > s.st_size:
            offset = 0
        with p.open('rb') as f:
            f.seek(offset)
            data = f.read(262144)
        # Do not commit partial lines; keep the remainder for the next run.
        data = data[:data.rfind(b'\n') + 1]
        if not data:
            continue
        values = []
        for line in data.decode('utf-8', errors='replace').splitlines():
            values.append([str(stamp), line[:16384]])
            stamp += 1
        streams.append({'stream': {'job': 'kc-offline-backup', 'host': 'proxmox', 'filename': p.name}, 'values': values})
        new[key] = offset + len(data)
    if not streams:
        return
    request = urllib.request.Request(c['loki_url'], data=json.dumps({'streams': streams}).encode(),
                                     headers={'Content-Type': 'application/json'}, method='POST')
    with urllib.request.urlopen(request, timeout=10) as response:
        if response.status not in (200, 204):
            raise RuntimeError('Loki did not acknowledge logs')
    core.atomic_json(position, new)
