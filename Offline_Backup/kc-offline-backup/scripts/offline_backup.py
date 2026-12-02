#!/usr/bin/env python3
"""Monthly offline-backup controller. Linux/Python 3.13, no third-party modules."""
import argparse
import datetime as dt
from email.message import EmailMessage
import fnmatch
import json
import logging
import os
from pathlib import Path
import shutil
import signal
import smtplib
import ssl
import subprocess
import sys
import time
import urllib.request
import uuid
from zoneinfo import ZoneInfo

import offline_core as core
import offline_metrics


def configuration():
    c = json.loads(core.secure_file('/etc/kc-offline-backup.json').read_text())
    fixed = dict(source_mount='/mnt/mybook8tb', source='/mnt/mybook8tb/KC_Backup',
                 source_uuid='69192cd5-c95e-4709-a5b3-7ae117eed764',
                 target_mount='/mnt/mybook6tb', target_root='/mnt/mybook6tb/KC_Backup',
                 target_uuid='08932c71-9e6d-4e55-9780-0c8670ab7341',
                 pin_root='/mnt/mybook8tb/.kc-offline-source',
                 state_dir='/var/lib/kc-offline-backup', log_dir='/var/log/kc-offline-backup',
                 metrics_dir='/var/lib/node_exporter/textfile_collector',
                 loki_url='http://192.168.100.35:3100/loki/api/v1/push',
                 lock_file='/run/lock/mybook6tb-backup.lock',
                 ha_switch='switch.plug_kcbackup', ha_status='input_text.backup_status')
    for k, v in fixed.items():
        if c.get(k) != v:
            raise ValueError('Unsafe fixed configuration: ' + k)
    for k in ('keep_monthly', 'max_delete', 'reserve_bytes', 'min_free_inodes', 'device_wait_seconds', 'lock_wait_seconds'):
        if type(c.get(k)) is not int or c[k] < 1:
            raise ValueError('Invalid positive integer: ' + k)
    if c.get('vm_selection') not in ('all', 'latest'):
        raise ValueError('Explicit VM selection required')
    if c['ha_url'] != 'http://192.168.100.10:8123' or c['smtp_host'] != 'mail.manitu.de' or c['smtp_port'] != 587:
        raise ValueError('Unexpected notification destination')
    for path in (c['state_dir'], c['log_dir'], c['pin_root'], c['target_root']):
        core.no_symlinks(path)
    return c


class Worker:
    def __init__(self, c):
        self.c = c
        self.started = int(time.time())
        self.run_id = uuid.uuid4().hex
        now = dt.datetime.now(ZoneInfo('Europe/Berlin'))
        self.stamp = now.strftime('%Y-%m-%d_%H-%M-%S')
        self.month = now.strftime('%Y-%m')
        self.state = dict(schema=1, run_id=self.run_id, month=self.month, last_attempt=self.started,
                          phase='STARTING', phase_since=self.started, in_progress=True,
                          data_state='NOT_STARTED', target_mounted=False, unsafe_to_power_off=False,
                          last_data_success=0, last_offline_success=0, last_offline_month='',
                          exit_code=0, warnings=[], removed=[], snapshot='', new_bytes_estimate=0)
        self.state_path = Path(c['state_dir']) / 'offline.status.json'
        if self.state_path.exists():
            old = json.loads(self.state_path.read_text())
            for key in ('last_data_success', 'last_offline_success', 'last_offline_month'):
                self.state[key] = old.get(key, self.state[key])
        self.mounted_by_us = False
        self.pin = None
        self.target_fd = None
        self.required_snapshots = []

    def save(self, phase=None):
        if phase and self.state['phase'] != phase:
            self.state.update(phase=phase, phase_since=int(time.time()))
            logging.info('phase=%s run=%s', phase, self.run_id)
        self.state['duration'] = int(time.time()) - self.started
        core.atomic_json(self.state_path, self.state)
        if self.c.get('metrics_dir'):
            offline_metrics.publish(self.c['metrics_dir'], self.state)

    def source_guard(self):
        return core.mount_check(self.c['source_mount'], self.c['source_uuid'], True)

    def target_guard(self):
        device = core.mount_check(self.c['target_mount'], self.c['target_uuid'], True)
        if self.target_fd is not None and os.fstat(self.target_fd).st_dev != device:
            raise ValueError('Target filesystem replaced during run')
        return device

    def ha(self, path, data=None):
        secret = core.secure_file(self.c['ha_token_file']).read_text().strip()
        request = urllib.request.Request(self.c['ha_url'] + '/api/' + path,
                    data=None if data is None else json.dumps(data).encode(),
                    headers={'Authorization': 'Bearer ' + secret, 'Content-Type': 'application/json'})
        with urllib.request.urlopen(request, timeout=15) as result:
            return json.load(result)

    def coordinator(self):
        return core.lock(Path(self.c['source']) / '.kc-offline.coordination.lock',
                         wait=self.c['lock_wait_seconds'], create=False)

    def readiness(self, require_markers=True):
        self.source_guard()
        source = Path(self.c['source'])
        now = time.time()
        next_online_bytes = 0
        self.required_snapshots = []
        for directory, pattern, max_age in self.c['required_groups']:
            candidates = [p for p in (source / directory).glob(pattern) if p.is_file() and not p.is_symlink()]
            if not candidates or not 0 <= now - max(p.stat().st_mtime for p in candidates) <= max_age:
                raise ValueError('Missing/stale required source group: ' + directory + '/' + pattern)
            newest = max(candidates, key=lambda p: core.artifact_time(p.name))
            captured = core.artifact_time(newest.name)
            if not 0 <= now - captured <= max_age:
                raise ValueError('Filename capture time is stale/future: ' + newest.name)
            self.required_snapshots.append(dict(group=directory + '/' + pattern,
                latest=newest.relative_to(source).as_posix(), captured_at=captured))
        for vm in self.c['vm_ids']:
            candidates = list((source / 'proxmox/dump').glob(f'vzdump-qemu-{vm}-*.vma.zst'))
            complete = []
            for p in candidates:
                try:
                    core.assert_closed_vm(p)
                    complete.append(p)
                except ValueError:
                    pass
            if not complete or not 0 <= now - max(p.stat().st_mtime for p in complete) <= 129600:
                raise ValueError('No fresh completed backup for VM ' + str(vm))
            newest = max(complete, key=lambda p: core.artifact_time(p.name))
            captured = core.artifact_time(newest.name)
            if not 0 <= now - captured <= 129600:
                raise ValueError('VM backup capture timestamp is stale/future: ' + str(vm))
            self.required_snapshots.append(dict(group='VM ' + str(vm),
                latest=newest.relative_to(source).as_posix(), captured_at=captured))
            next_online_bytes += newest.stat().st_size
        v = os.statvfs(source)
        if v.f_bavail * v.f_frsize < next_online_bytes + self.c.get('reserve_bytes', 21474836480):
            raise ValueError('Insufficient source reserve for pinned blocks plus next online backup set')
        if require_markers:
            for producer in self.c['producers']:
                p = source / '.kc-offline-producers' / (producer + '.json')
                m = json.loads(p.read_text())
                if m.get('status') != 'OK' or not 0 <= now - m.get('last_success', 0) <= 129600:
                    raise ValueError('Producer coordination not ready: ' + producer)
            # pg_restore performs a full custom-format decode later, not just TOC listing.
            if not Path(self.c['pg_restore']).is_file():
                raise ValueError('Required compatible PostgreSQL pg_restore missing')
            for directory, pattern, _ in self.c['required_groups']:
                if pattern.endswith('.dump'):
                    latest = max((source / directory).glob(pattern), key=lambda p: core.artifact_time(p.name))
                    core.validate_archive(latest, self.c['pg_restore'])

    def inspect(self, dry=False):
        self.readiness(require_markers=False)
        c = self.c
        print('Source UUID, required source groups and completed VM backups: OK')
        print('Source selection excludes logs, temporary files, .nfs files and .kc-offline controls')
        print('Producer adapters and pg_restore must be installed before a real run')
        if dry:
            stems = core.vm_selection(c['source'], c.get('vm_selection', 'all'))
            for rel, p, kind in core.walk(Path(c['source'])):
                if not core.selected(rel, stems):
                    print('EXCLUDE_OLDER_VM', rel)
                    continue
                if kind == 'file':
                    core.assert_closed_vm(p)
                print('SELECT', kind, rel)
            print('ADD fresh Proxmox host configuration during real run only')
        mount = subprocess.run(['mountpoint', '-q', c['target_mount']]).returncode == 0
        if not mount:
            print('Target: OFFLINE_EXPECTED; capacity/reference/retention unavailable; no power or mount action')
            return
        core.mount_check(c['target_mount'], c['target_uuid'])
        root = Path(c['target_root'])
        if root.is_symlink() or not root.is_dir():
            raise ValueError('Missing/unsafe target root')
        v = os.statvfs(root)
        print('Target free bytes:', v.f_bavail * v.f_frsize)
        print('Target free inodes:', v.f_favail)
        for p in sorted(root.iterdir()):
            print('MANAGED' if core.valid_snapshot(p, c['target_uuid']) else 'LEGACY/UNMANAGED', p.name)
        if dry:
            for p in core.retention_plan(root, c['target_uuid'], c['keep_monthly'], c['max_delete'], ''):
                print('WOULD_REMOVE_AFTER_NEW_SUCCESS', p.name)

    def mount_target(self):
        c = self.c
        if subprocess.run(['mountpoint', '-q', c['target_mount']]).returncode == 0:
            raise ValueError('Target already mounted; operator ownership unclear')
        self.state['unsafe_to_power_off'] = True
        self.save('WAITING_DEVICE')
        self.ha('services/input_text/set_value', {'entity_id': c['ha_status'], 'value': 'RUNNING:' + self.run_id})
        self.ha('services/switch/turn_on', {'entity_id': c['ha_switch']})
        self.save()
        device = Path('/dev/disk/by-uuid') / c['target_uuid']
        deadline = time.monotonic() + c['device_wait_seconds']
        while not device.exists():
            if time.monotonic() >= deadline:
                try:
                    self.state['power_state_at_failure'] = self.ha('states/' + c['ha_switch'])['state']
                except Exception:
                    self.state['power_state_at_failure'] = 'unavailable'
                raise TimeoutError('Expected target disk did not appear; no power-off ticket')
            time.sleep(2)
        if subprocess.run(['findmnt', '-rn', '-S', str(device.resolve())], stdout=subprocess.DEVNULL).returncode == 0:
            raise ValueError('Target device is already mounted elsewhere; operator ownership unclear')
        kind = subprocess.check_output(['blkid', '-s', 'TYPE', '-o', 'value', str(device)], text=True).strip()
        if kind != 'ext4':
            raise ValueError('Unexpected target filesystem')
        core.command(['mount', '-t', 'ext4', '-o', 'nodev,nosuid,noexec', 'UUID=' + c['target_uuid'], c['target_mount']])
        self.mounted_by_us = True
        self.target_guard()
        root = Path(c['target_root'])
        if root.is_symlink() or not root.is_dir():
            raise ValueError('Expected backup root missing; no automatic creation on unknown media')
        if root.stat().st_uid != 0:
            raise ValueError('Backup root is not root-owned; explicit operator review required')
        self.target_fd = os.open(root, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW)
        self.target_guard()
        os.fchmod(self.target_fd, 0o700)
        self.state['target_mounted'] = True
        self.save()

    def collect_host(self, payload):
        path = payload / 'configs/proxmox/offline-run'
        path.mkdir(mode=0o700, parents=True, exist_ok=True)
        output = path / ('proxmox-host-config-' + self.stamp + '.tar.gz')
        sources = ['etc/pve', 'etc/network', 'etc/hosts', 'etc/fstab', 'etc/exports', 'etc/vzdump.conf',
                   'etc/cron.d', 'etc/systemd/system', 'root/scripts', 'usr/local/sbin',
                   'etc/kc-offline-backup.json', 'etc/kc-offline-backup']
        for s in sources:
            if not Path('/' + s).exists():
                raise ValueError('Required host restore path missing: /' + s)
        metadata = self.pin / 'host-meta/metadata'
        metadata.mkdir(parents=True, mode=0o700)
        for name, args in [('packages.tsv', ['dpkg-query', '-W', '-f=${binary:Package}\t${Version}\n']),
                           ('enabled-services.txt', ['systemctl', 'list-unit-files', '--state=enabled', '--no-pager']),
                           ('pve-version.txt', ['pveversion'])]:
            data = subprocess.check_output(args)
            (metadata / name).write_bytes(data)
        cron = subprocess.run(['crontab', '-l'], capture_output=True)
        if cron.returncode not in (0, 1):
            raise ValueError('Cannot capture root cron')
        (metadata / 'root.crontab').write_bytes(cron.stdout)
        core.atomic_json(metadata / 'capture.json', {'run_id': self.run_id, 'captured_at': int(time.time())})
        core.command(['tar', '-czf', output, '-C', '/', *sources, '-C', metadata.parent, 'metadata'], stdout=subprocess.DEVNULL)
        output.chmod(0o600)

    def prepare_source(self):
        c = self.c
        self.save('SELECTING_SOURCE')
        with self.coordinator():
            self.readiness()
            active = json.loads(subprocess.check_output(['pvesh', 'get', '/nodes/proxmox/tasks', '--source', 'active', '--output-format', 'json'], text=True))
            if any(x.get('type') in ('vzdump', 'qmrestore', 'imgdel') for x in active):
                raise ValueError('Concurrent Proxmox backup/restore/delete task; retry later')
            self.source_guard()
            pins = Path(c['pin_root'])
            pins.mkdir(mode=0o700, exist_ok=True)
            if pins.is_symlink() or pins.stat().st_uid != 0 or pins.stat().st_mode & 0o777 != 0o700:
                raise ValueError('Unsafe source pin directory')
            self.pin = pins / self.run_id
            self.pin.mkdir(mode=0o700)
            core.atomic_json(self.pin / 'owner.json', {'run_id': self.run_id, 'source_uuid': c['source_uuid']})
            payload = self.pin / 'payload'
            core.pin_source(c['source'], payload, c['vm_selection'])
            self.collect_host(payload)
            rows = core.manifest(payload)
            core.atomic_json(self.pin / 'selection.json', rows)
        return payload, rows

    def ensure_capacity(self, root, rows):
        c = self.c
        while True:
            self.target_guard()
            managed = sorted(p for p in root.iterdir() if core.valid_snapshot(p, c['target_uuid']))
            needed = core.estimate_new_bytes(rows, managed[-1] if managed else None)
            v = os.statvfs(root)
            self.state['new_bytes_estimate'] = needed
            self.state['free_bytes'] = v.f_bavail * v.f_frsize
            self.save()
            if v.f_favail >= len(rows) + c['min_free_inodes'] and self.state['free_bytes'] >= needed + c['reserve_bytes']:
                return managed
            # Keep the newest completed snapshot, including the link-dest reference.
            candidates = [p for p in managed[:-1] if not (p / '.kc-offline-protected').exists()]
            if not candidates:
                raise ValueError('Insufficient capacity; newest, protected and legacy snapshots preserved')
            oldest = candidates[0]
            self.save('SPACE_RETENTION')
            core.remove_managed(root, oldest, c['target_uuid'], self.target_guard, root_fd=self.target_fd)
            self.state['removed'].append(oldest.name)
            self.save()
            # Hardlinks may release few bytes: measure actual free capacity after each removal.

    def copy_and_verify(self, payload, rows):
        c = self.c
        self.target_guard()
        root = Path('/proc/self/fd') / str(self.target_fd)
        managed = self.ensure_capacity(root, rows)
        temporary = root / (self.stamp + '.incomplete')
        final = root / self.stamp
        if temporary.exists() or temporary.is_symlink() or final.exists() or final.is_symlink():
            raise ValueError('Snapshot name collision')
        os.mkdir(temporary.name, mode=0o700, dir_fd=self.target_fd)
        self.save('COPYING')
        # Pass pinned directory FD to rsync: a mount removal cannot redirect into local disk.
        target = f'/proc/self/fd/{self.target_fd}/{temporary.name}/'
        args = ['rsync', '-aHAX', '--numeric-ids', '--modify-window=-1', '--stats']
        if managed:
            args.append('--link-dest=' + f'/proc/self/fd/{self.target_fd}/{managed[-1].name}')
        args += ['--', str(payload) + '/', target]
        core.command(args, pass_fds=(self.target_fd,))
        self.save('VERIFYING')
        verified = core.verify(payload, temporary, rows, c['pg_restore'])
        kc = [p for p in temporary.glob('configs/kcserver-prod/daily/kcserver_*.tar.gz') if p.is_file()]
        newest = max(kc, key=lambda p: p.name)
        listing = subprocess.check_output(['tar', '-tzf', newest], text=True).splitlines()
        required = {'opt/kcserver/kcserver.jar', 'etc/kcserver/kcserver.env', 'etc/systemd/system/kcserver.service'}
        if not required.issubset(set(listing)) or any(x.startswith('opt/kcserver/kcserver.jar.before-') for x in listing):
            raise ValueError('Latest KC archive lacks restore files or contains rollback JARs')
        metadata = dict(schema=1, run_id=self.run_id, snapshot=self.stamp, month=self.month,
                        source_uuid=c['source_uuid'], target_uuid=c['target_uuid'], started=self.started,
                        verified_at=int(time.time()), selection=verified,
                        required_source_snapshots=self.required_snapshots,
                        vm_selection=c['vm_selection'],
                        exclusions=['logs', '*.incomplete', '*.partial', '*.tmp', '.nfs*', '.kc-offline*'])
        core.atomic_json(temporary / core.META, metadata)
        marker = dict(schema=1, run_id=self.run_id, snapshot=self.stamp, month=self.month,
                      target_uuid=c['target_uuid'], manifest_sha256=core.sha256(temporary / core.META))
        core.atomic_json(temporary / core.COMPLETE, marker)
        self.save('PUBLISHING')
        with self.coordinator():
            for row in rows:
                if row['kind'] == 'file' and core.fingerprint(payload / row['path']) != row['source_fingerprint']:
                    raise ValueError('Pinned source changed before publication')
            self.target_guard()
            core.command(['sync', '-f', temporary])
            core.publish(self.target_fd, temporary.name, final.name)
        self.state.update(data_state='OK', last_data_success=int(time.time()), snapshot=final.name)
        self.save('RETENTION')
        for p in core.retention_plan(root, c['target_uuid'], c['keep_monthly'], c['max_delete'], final.name):
            core.remove_managed(root, p, c['target_uuid'], self.target_guard, root_fd=self.target_fd)
            self.state['removed'].append(p.name)
            self.save()

    def finish_target(self):
        c = self.c
        if not self.mounted_by_us:
            return
        if core.active_children():
            raise RuntimeError('I/O child still active; leaving disk mounted and powered on')
        self.save('UNMOUNTING')
        self.target_guard()
        v = os.fstatvfs(self.target_fd) if self.target_fd is not None else os.statvfs(c['target_mount'])
        self.state['free_bytes'] = v.f_bavail * v.f_frsize
        core.command(['sync', '-f', c['target_mount']])
        if self.target_fd is not None:
            os.close(self.target_fd)
            self.target_fd = None
        core.command(['umount', c['target_mount']])
        self.mounted_by_us = False
        device = str((Path('/dev/disk/by-uuid') / c['target_uuid']).resolve())
        if subprocess.run(['findmnt', '-rn', '-S', device], stdout=subprocess.DEVNULL).returncode == 0:
            raise ValueError('Target device remains mounted; no power-off ticket')
        self.state.update(target_mounted=False, unsafe_to_power_off=False)
        self.save('WAITING_POWER_OFF')
        self.ha('events/kc_offline_backup_ready', dict(run_id=self.run_id, target_uuid=c['target_uuid'],
                 unmounted=True, issued_at=time.time(), backup_state=self.state['data_state']))
        deadline = time.monotonic() + 60
        prefix = 'OK:' if self.state['data_state'] == 'OK' else ('NOOP:' if self.state['data_state'] == 'ALREADY_PRESENT' else 'ERROR:')
        while time.monotonic() < deadline:
            if (self.ha('states/' + c['ha_switch'])['state'] == 'off'
                    and self.ha('states/' + c['ha_status'])['state'] == prefix + self.run_id):
                self.state['power_off_confirmed'] = True
                if self.state['data_state'] == 'OK':
                    self.state.update(last_offline_success=int(time.time()), last_offline_month=self.month)
                self.save()
                return
            time.sleep(2)
        raise TimeoutError('Unmounted target not confirmed powered off; check HA automation')

    def release_pin(self):
        if self.pin is None:
            return
        if core.active_children():
            raise RuntimeError('Active I/O child; source pin retained')
        self.source_guard()
        if self.pin.parent != Path(self.c['pin_root']) or self.pin.name != self.run_id:
            raise ValueError('Invalid pin cleanup path')
        owner = json.loads((self.pin / 'owner.json').read_text())
        if owner != {'run_id': self.run_id, 'source_uuid': self.c['source_uuid']}:
            raise ValueError('Pin ownership mismatch')
        # Same-filesystem traversal and symlink-safe rmtree; only our newly created run.
        list(core.walk(self.pin))
        fd = os.open(self.pin.parent, os.O_DIRECTORY | os.O_NOFOLLOW)
        try:
            if os.fstat(fd).st_dev != self.source_guard():
                raise ValueError('Pin filesystem changed')
            shutil.rmtree(self.pin.name, dir_fd=fd)
        finally:
            os.close(fd)
        self.pin = None

    def send_mail(self):
        c = self.c
        message = EmailMessage()
        message['From'], message['To'] = c['mail_from'], c['mail_to']
        result = 'ERROR' if self.state['exit_code'] else ('WARNING' if self.state['warnings'] else 'OK')
        message['Subject'] = '[OFFLINE BACKUP ' + result + '] proxmox - MyBook6TB'
        message.set_content(json.dumps(self.state, ensure_ascii=False, indent=2) + '\nLog: ' + c['log_dir'])
        password = core.secure_file(c['smtp_password_file']).read_text().rstrip('\r\n')
        with smtplib.SMTP(c['smtp_host'], c['smtp_port'], timeout=30) as smtp:
            smtp.ehlo()
            smtp.starttls(context=ssl.create_default_context())
            smtp.ehlo()
            smtp.login(c['smtp_user'], password)
            smtp.send_message(message)

    def run(self):
        rc = 0
        self.save()
        try:
            self.readiness()
            self.mount_target()
            # Do not change timestamps or rotate on idempotent repeats.
            done = [p for p in Path(self.c['target_root']).iterdir()
                    if core.valid_snapshot(p, self.c['target_uuid']) and p.name[:7] == self.month]
            if done:
                self.state.update(data_state='ALREADY_PRESENT', snapshot=sorted(done)[-1].name)
                self.save()
            else:
                payload, rows = self.prepare_source()
                self.copy_and_verify(payload, rows)
        except Exception as error:
            rc = 1
            if self.state['data_state'] == 'NOT_STARTED':
                self.state['data_state'] = 'ERROR'
            # No traceback, command output or credential contents in logs/status/mail.
            self.state['error'] = type(error).__name__ + ': ' + str(error)[:300]
            logging.error('backup failed: %s', self.state['error'])
        finally:
            try:
                self.finish_target()
            except Exception as error:
                rc = 1
                self.state['warnings'].append('Safe finish failed: ' + type(error).__name__)
                logging.error('safe finish failed; do not force power-off: %s', type(error).__name__)
            try:
                self.release_pin()
            except Exception as error:
                self.state['warnings'].append('Source pin cleanup failed: ' + type(error).__name__)
            self.state.update(exit_code=rc, in_progress=False)
            self.save('ERROR' if rc else 'COMPLETE')
            try:
                self.send_mail()
            except Exception as error:
                self.state['warnings'].append('Mail failed: ' + type(error).__name__)
                logging.error('mail failed: %s', type(error).__name__)
                self.save()
        return rc


def main():
    parser = argparse.ArgumentParser(description='Monthly offline backup; --check/--dry-run never mount or switch')
    parser.add_argument('mode', nargs='?', choices=['run'], default='run')
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--dry-run', action='store_true')
    args = parser.parse_args()
    os.umask(0o077)
    c = configuration()
    worker = Worker(c)
    if args.check or args.dry_run:
        worker.inspect(args.dry_run)
        return 0
    if os.geteuid() != 0:
        raise PermissionError('Root required')
    for p in (Path(c['state_dir']), Path(c['log_dir'])):
        p.mkdir(mode=0o700, exist_ok=True)
    logging.basicConfig(filename=str(Path(c['log_dir']) / 'mybook6tb-backup.log'),
                        level=logging.INFO, format='%(asctime)s %(levelname)s %(message)s')
    def interrupted(signum, frame):
        raise InterruptedError('Signal ' + str(signum))
    signal.signal(signal.SIGTERM, interrupted)
    signal.signal(signal.SIGINT, interrupted)
    # BSD flock intentionally matches the original shell script's job lock.
    with core.lock(c['lock_file'], wait=0, posix=False):
        return worker.run()


if __name__ == '__main__':
    try:
        sys.exit(main())
    except Exception as error:
        print(type(error).__name__ + ': ' + str(error)[:300], file=sys.stderr)
        sys.exit(2)
