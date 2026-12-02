#!/usr/bin/env python3
"""Send and resolve one identifiable synthetic alert; never modify real alerts."""
import datetime
import json
import time
import urllib.request

BASE = 'http://127.0.0.1:9093'


def get(path):
    with urllib.request.urlopen(BASE + path, timeout=10) as response:
        return response.read().decode()


def metric(name):
    total = 0
    for line in get('/metrics').splitlines():
        if line.startswith(name + '{') and 'integration="email"' in line:
            total += float(line.rsplit(' ', 1)[1])
    return total


def post(alert):
    request = urllib.request.Request(BASE + '/api/v2/alerts', data=json.dumps([alert]).encode(), headers={'Content-Type': 'application/json'}, method='POST')
    with urllib.request.urlopen(request, timeout=10) as response:
        assert response.status == 200


now = datetime.datetime.now(datetime.timezone.utc)
alert = {
    'labels': {'alertname': 'OfflineBackupMailTest', 'instance': 'monitoring-prod', 'category': 'mail-test', 'severity': 'info', 'test_id': now.strftime('%Y%m%d%H%M%S')},
    'annotations': {'summary': 'Controlled test of central offline-backup alert email delivery; no backup failure.'},
    'startsAt': now.isoformat(),
    'endsAt': (now + datetime.timedelta(minutes=3)).isoformat(),
}
before = metric('alertmanager_notification_latency_seconds_count')
before_failed = metric('alertmanager_notifications_failed_total')
post(alert)
try:
    for attempt in range(90):
        failed = metric('alertmanager_notifications_failed_total')
        if failed > before_failed:
            raise RuntimeError('SMTP notification failed; inspect Alertmanager logs. Password was not displayed.')
        if metric('alertmanager_notification_latency_seconds_count') > before:
            print('PASS: Alertmanager email notification completed; verify receipt at c.schog@icloud.com')
            break
        time.sleep(1)
    else:
        raise TimeoutError('No completed email notification within 90 seconds')
finally:
    alert['endsAt'] = datetime.datetime.now(datetime.timezone.utc).isoformat()
    post(alert)
    print('Synthetic test alert resolved; a recovery mail may follow after group_interval')
