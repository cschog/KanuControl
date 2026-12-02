#!/usr/bin/env python3
"""Independent local watchdog; never mounts, copies, unmounts or calls HA."""
import json
import logging
from pathlib import Path
import time

import offline_core as core
import offline_metrics
import offline_logs
from offline_backup import configuration, Worker


def main():
    c = configuration()
    with core.lock('/run/lock/kc-offline-watchdog.lock', posix=False):
        state_path = Path(c['state_dir']) / 'offline.status.json'
        state = json.loads(state_path.read_text()) if state_path.exists() else {}
        offline_metrics.publish(c['metrics_dir'], state)
        try:
            offline_logs.ship(c)
        except Exception as error:
            logging.warning('Loki log submission failed: %s', type(error).__name__)
        now = int(time.time())
        reason = None
        if state.get('unsafe_to_power_off') and not state.get('in_progress'):
            reason = 'Target may still be mounted; do not force power-off'
        elif state.get('in_progress') and now - state.get('phase_since', now) > offline_metrics.PHASE_BUDGET.get(state.get('phase'), 3600):
            reason = 'Offline worker exceeded phase budget; inspect local logs and I/O'
        elif offline_metrics.overdue(state):
            reason = 'Successful offline cycle missing for due calendar month'
        if not reason:
            return 0
        marker = Path(c['state_dir']) / 'watchdog-last-mail.json'
        old = json.loads(marker.read_text()) if marker.exists() else {}
        if now - old.get('sent_at', 0) < 21600:
            return 0
        logging.error(reason)
        mail = Worker(c)
        mail.state = dict(state, exit_code=1, watchdog_error=reason)
        mail.send_mail()
        core.atomic_json(marker, {'sent_at': now})
    return 0


if __name__ == '__main__':
    try:
        raise SystemExit(main())
    except Exception as error:
        logging.error('Watchdog failed: %s', type(error).__name__)
        raise SystemExit(1)
