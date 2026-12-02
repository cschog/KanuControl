"""Local-only status metrics; importing or calling never accesses backup filesystems."""
import datetime as dt
import os
from pathlib import Path
from zoneinfo import ZoneInfo

PHASE_BUDGET = {'WAITING_DEVICE': 300, 'SELECTING_SOURCE': 1200, 'COPYING': 21600,
                'VERIFYING': 43200, 'PUBLISHING': 1800, 'RETENTION': 3600, 'SPACE_RETENTION': 3600,
                'UNMOUNTING': 300, 'WAITING_POWER_OFF': 180}


def due_month(now=None):
    now = now or dt.datetime.now(ZoneInfo('Europe/Berlin'))
    year, month = now.year, now.month
    if now < dt.datetime(year, month, 3, 12, tzinfo=now.tzinfo):
        month -= 1
        if month == 0:
            year, month = year - 1, 12
    return year * 100 + month


def overdue(state, now=None):
    month = state.get('last_offline_month', '').replace('-', '')
    return (int(month) if month else 0) < due_month(now)


def publish(directory, state):
    path = Path(directory)
    path.mkdir(parents=True, mode=0o755, exist_ok=True)
    # These directories contain only public metrics, not secret state.
    path.chmod(0o755)
    path.parent.chmod(0o755)
    month = state.get('last_offline_month', '').replace('-', '')
    values = {
        'last_attempt_seconds': state.get('last_attempt', 0),
        'last_data_success_seconds': state.get('last_data_success', 0),
        'last_offline_success_seconds': state.get('last_offline_success', 0),
        'last_offline_month': int(month) if month else 0,
        'due_month': due_month(),
        'last_exit_code': state.get('exit_code', 0),
        'in_progress': int(state.get('in_progress', False)),
        'unsafe_to_power_off': int(state.get('unsafe_to_power_off', False)),
        'phase_since_seconds': state.get('phase_since', 0),
        'phase_budget_seconds': PHASE_BUDGET.get(state.get('phase'), 3600),
        'free_bytes': state.get('free_bytes', 0),
        'warning': int(bool(state.get('warnings'))),
    }
    temp = path / ('.kc_offline.' + str(os.getpid()) + '.tmp')
    with temp.open('x') as stream:
        for key, value in values.items():
            stream.write('kc_offline_' + key + ' ' + str(value) + '\n')
        stream.flush()
        os.fsync(stream.fileno())
    temp.chmod(0o644)
    os.replace(temp, path / 'kc_offline_backup.prom')
