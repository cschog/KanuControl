#!/usr/bin/env python3
"""Isolated Linux tests: no production mounts, switches, archives or services."""
import datetime
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile
import ast
import re
import runpy
import unittest
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'scripts'))
import offline_core as c
from offline_backup import Worker
import offline_metrics
from zoneinfo import ZoneInfo

UUID = 'test-uuid'


class TestOffline(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory(prefix='kc-offline-test-')
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.source = self.root / 'source'
        self.source.mkdir()
        self.target = self.root / 'target'
        self.target.mkdir()

    def archive(self):
        p = self.source / 'configs/kcserver-prod/daily/test.tar.gz'
        p.parent.mkdir(parents=True, exist_ok=True)
        with tarfile.open(p, 'w:gz') as archive:
            data = b'fixture, not a real credential'
            info = tarfile.TarInfo('etc/kcserver/kcserver.env')
            info.size = len(data)
            archive.addfile(info, io.BytesIO(data))
        return p

    def copy(self, reference=None):
        args = ['rsync', '-aHAX', '--numeric-ids', '--modify-window=-1']
        if reference:
            args.append('--link-dest=' + str(reference))
        c.command([*args, '--', str(self.source) + '/', str(self.target) + '/'])

    def snapshot(self, name):
        p = self.target / name
        p.mkdir()
        c.atomic_json(p / c.META, {'schema': 1, 'files': []})
        c.atomic_json(p / c.COMPLETE, dict(schema=1, run_id='a' * 32, snapshot=name,
                        target_uuid=UUID, manifest_sha256=c.sha256(p / c.META)))
        return p

    def worker(self):
        for name in ('state', 'logs'):
            (self.root / name).mkdir(exist_ok=True)
        config = dict(state_dir=str(self.root / 'state'), log_dir=str(self.root / 'logs'),
                      source=str(self.source), target_mount=str(self.target), target_root=str(self.target),
                      target_uuid=UUID, ha_switch='switch.fixture', ha_status='input_text.fixture')
        return Worker(config)

    def test_real_copy_checksum_and_archive(self):
        self.archive()
        rows = c.manifest(self.source)
        self.copy()
        result = c.verify(self.source, self.target, rows, '/not-needed')
        self.assertTrue(any(x.get('sha256') for x in result))

    def test_pin_archive_and_copy_mutable_metadata(self):
        archive = self.archive()
        metadata = self.source / 'notes.txt'
        metadata.write_text('note')
        pin = self.root / 'payload'
        c.pin_source(self.source, pin)
        self.assertEqual(archive.stat().st_ino, (pin / archive.relative_to(self.source)).stat().st_ino)
        self.assertNotEqual(metadata.stat().st_ino, (pin / 'notes.txt').stat().st_ino)
        archive.unlink()
        self.assertTrue((pin / 'configs/kcserver-prod/daily/test.tar.gz').is_file())

    def test_hardlink_groups_preserved(self):
        p = self.archive()
        (self.source / 'weekly').mkdir()
        os.link(p, self.source / 'weekly/same.tar.gz')
        rows = c.manifest(self.source)
        self.copy()
        c.verify(self.source, self.target, rows, '/not-needed')
        a = self.target / p.relative_to(self.source)
        b = self.target / 'weekly/same.tar.gz'
        self.assertEqual(a.stat().st_ino, b.stat().st_ino)
        a.unlink()
        c.validate_archive(b, '/not-needed')

    def test_broken_hardlink_group_rejected(self):
        p = self.archive()
        os.link(p, self.source / 'other.tar.gz')
        rows = c.manifest(self.source)
        self.copy()
        b = self.target / 'other.tar.gz'
        data = b.read_bytes()
        b.unlink()
        b.write_bytes(data)
        os.utime(b, ns=(b.stat().st_atime_ns, p.stat().st_mtime_ns))
        with self.assertRaises(ValueError):
            c.verify(self.source, self.target, rows, '/not-needed')

    def test_link_dest_and_changed_file_preserve_old_snapshot(self):
        p = self.source / 'data'
        p.write_text('old')
        self.copy()
        prior = self.target
        self.target = self.root / 'second'
        self.target.mkdir()
        self.copy(prior)
        self.assertEqual((prior / 'data').stat().st_ino, (self.target / 'data').stat().st_ino)
        p.write_text('new content')
        self.target = self.root / 'third'
        self.target.mkdir()
        self.copy(prior)
        self.assertNotEqual((prior / 'data').stat().st_ino, (self.target / 'data').stat().st_ino)
        self.assertEqual((prior / 'data').read_text(), 'old')

    def test_mutated_pinned_source_rejected(self):
        p = self.archive()
        rows = c.manifest(self.source)
        self.copy()
        p.write_bytes(b'changed source')
        with self.assertRaises(ValueError):
            c.verify(self.source, self.target, rows, '/not-needed')

    def test_corrupted_copy_rejected(self):
        p = self.archive()
        rows = c.manifest(self.source)
        self.copy()
        b = self.target / p.relative_to(self.source)
        raw = bytearray(b.read_bytes()); raw[-1] ^= 1
        b.write_bytes(raw)
        os.utime(b, ns=(b.stat().st_atime_ns, p.stat().st_mtime_ns))
        with self.assertRaises(ValueError):
            c.verify(self.source, self.target, rows, '/not-needed')

    def test_required_vm_completion_log(self):
        p = self.source / 'vzdump-qemu-104-2026_12_01-01_00_00.vma.zst'
        p.touch()
        with self.assertRaises(ValueError): c.assert_closed_vm(p)
        p.with_name(p.name.removesuffix('.vma.zst') + '.log').write_text('INFO: Finished Backup of VM 104 (00:00:29)')
        c.assert_closed_vm(p)

    def test_no_follow_symlink_and_exclusions(self):
        (self.source / 'link').symlink_to('/etc/shadow')
        for name in ('x.incomplete', '.nfs123', '.kc-offline.coordination.lock'):
            (self.source / name).touch()
        rows = c.manifest(self.source)
        self.assertEqual(len(rows), 1)
        self.assertEqual(rows[0]['kind'], 'symlink')

    def test_fifo_rejected(self):
        os.mkfifo(self.source / 'pipe')
        with self.assertRaises(ValueError): list(c.walk(self.source))

    def test_atomic_publish_refuses_even_empty_existing_directory(self):
        (self.target / 'temporary').mkdir()
        (self.target / 'final').mkdir()
        fd = os.open(self.target, os.O_DIRECTORY)
        try:
            with self.assertRaises(FileExistsError): c.publish(fd, 'temporary', 'final')
            self.assertTrue((self.target / 'temporary').exists())
            c.publish(fd, 'temporary', 'other-final')
            self.assertTrue((self.target / 'other-final').exists())
        finally: os.close(fd)

    def test_pinned_fd_never_redirects_to_replacement_directory(self):
        fd = os.open(self.target, os.O_DIRECTORY)
        try:
            real = self.root / 'renamed'
            self.target.rename(real)
            self.target.mkdir()
            os.mkdir('temporary', dir_fd=fd)
            c.publish(fd, 'temporary', 'final')
            self.assertTrue((real / 'final').exists())
            self.assertFalse((self.target / 'final').exists())
        finally: os.close(fd)

    def test_only_managed_snapshots_rotate(self):
        for i in range(1, 16): self.snapshot(f'2026-01-{i:02d}_20-10-00')
        (self.target / '2025-01-01_20-10-00').mkdir()
        (self.target / '2024-01-01_20-10-00.incomplete').mkdir()
        plans = c.retention_plan(self.target, UUID, 12, 2, '2026-01-15_20-10-00')
        self.assertEqual([p.name for p in plans], ['2026-01-01_20-10-00', '2026-01-02_20-10-00'])
        for p in plans: c.remove_managed(self.target, p, UUID, lambda: None)
        self.assertTrue((self.target / '2025-01-01_20-10-00').exists())
        self.assertTrue((self.target / '2024-01-01_20-10-00.incomplete').exists())

    def test_protected_and_current_snapshot_kept(self):
        for i in range(1, 5): self.snapshot(f'2026-01-{i:02d}_20-10-00')
        (self.target / '2026-01-01_20-10-00/.kc-offline-protected').touch()
        plans = c.retention_plan(self.target, UUID, 2, 2, '2026-01-04_20-10-00')
        self.assertNotIn('2026-01-01_20-10-00', [x.name for x in plans])
        self.assertNotIn('2026-01-04_20-10-00', [x.name for x in plans])

    def test_forged_or_modified_manifest_rejected(self):
        p = self.snapshot('2026-01-01_20-10-00')
        self.assertTrue(c.valid_snapshot(p, UUID))
        self.assertFalse(c.valid_snapshot(p, 'wrong-disk'))
        (p / c.META).write_text('tampered')
        self.assertFalse(c.valid_snapshot(p, UUID))

    def test_space_retention_oldest_first_remeasures_and_keeps_latest(self):
        names = ['2026-01-01_20-10-00', '2026-02-01_20-10-00', '2026-03-01_20-10-00']
        for name in names: self.snapshot(name)
        worker = object.__new__(Worker)
        worker.c = dict(target_uuid=UUID, reserve_bytes=20, min_free_inodes=1)
        worker.state = {'removed': []}
        worker.target_fd = None
        worker.target_guard = mock.Mock()
        worker.save = mock.Mock()
        small = type('V', (), dict(f_bavail=10, f_frsize=1, f_favail=100))()
        large = type('V', (), dict(f_bavail=200, f_frsize=1, f_favail=100))()
        with mock.patch('offline_backup.os.statvfs', side_effect=[small, small, large]), mock.patch.object(c, 'estimate_new_bytes', return_value=100):
            remaining = worker.ensure_capacity(self.target, [])
        self.assertEqual(worker.state['removed'], names[:2])
        self.assertEqual([p.name for p in remaining], names[2:])

    def test_space_retention_preserves_protected_latest_and_legacy(self):
        old = self.snapshot('2026-01-01_20-10-00')
        (old / '.kc-offline-protected').touch()
        latest = self.snapshot('2026-02-01_20-10-00')
        legacy = self.target / '2025-01-01_20-10-00'; legacy.mkdir()
        worker = object.__new__(Worker)
        worker.c = dict(target_uuid=UUID, reserve_bytes=20, min_free_inodes=1)
        worker.state = {'removed': []}; worker.target_fd = None
        worker.target_guard = mock.Mock(); worker.save = mock.Mock()
        small = type('V', (), dict(f_bavail=0, f_frsize=1, f_favail=100))()
        with mock.patch('offline_backup.os.statvfs', return_value=small), mock.patch.object(c, 'estimate_new_bytes', return_value=100):
            with self.assertRaisesRegex(ValueError, 'Insufficient capacity'):
                worker.ensure_capacity(self.target, [])
        self.assertTrue(all(p.exists() for p in [old, latest, legacy]))
        self.assertEqual(worker.state['removed'], [])

    def test_symlink_retention_candidate_rejected(self):
        p = self.snapshot('2026-01-01_20-10-00')
        link = self.target / '2025-01-01_20-10-00'
        link.symlink_to(p, target_is_directory=True)
        with self.assertRaises(ValueError): c.remove_managed(self.target, link, UUID, lambda: None)

    def test_unmount_error_never_emits_poweroff_ticket(self):
        w = self.worker(); w.mounted_by_us = True
        w.target_guard = lambda: None
        w.state['target_mounted'] = True
        w.state['unsafe_to_power_off'] = True
        with mock.patch.object(c, 'command', side_effect=[0, RuntimeError('busy')]), mock.patch.object(w, 'ha') as ha:
            with self.assertRaises(RuntimeError): w.finish_target()
        ha.assert_not_called()
        self.assertTrue(w.state['target_mounted'])
        self.assertTrue(w.state['unsafe_to_power_off'])

    def test_active_io_never_unmounts(self):
        w = self.worker(); w.mounted_by_us = True
        with mock.patch.object(c, 'active_children', return_value=True), mock.patch.object(c, 'command') as cmd:
            with self.assertRaises(RuntimeError): w.finish_target()
        cmd.assert_not_called()

    def test_successful_unmount_ticket_has_current_identity(self):
        w = self.worker(); w.mounted_by_us = True
        w.target_guard = lambda: None
        w.state['data_state'] = 'OK'
        with mock.patch.object(c, 'command'), mock.patch('subprocess.run', return_value=mock.Mock(returncode=1)), mock.patch.object(w, 'ha', side_effect=[{}, {'state': 'off'}, {'state': 'OK:' + w.run_id}]) as ha:
            w.finish_target()
        path, data = ha.call_args_list[0].args
        self.assertEqual(path, 'events/kc_offline_backup_ready')
        self.assertTrue(data['unmounted'])
        self.assertEqual(data['run_id'], w.run_id)
        self.assertEqual(data['target_uuid'], UUID)
        self.assertEqual(w.state['last_offline_month'], w.month)

    def test_job_lock_interoperates_with_original_flock(self):
        path = self.root / 'lock'
        with c.lock(path, posix=False):
            p = subprocess.run(['flock', '-n', str(path), 'true'])
            self.assertNotEqual(p.returncode, 0)

    def test_readonly_inspect_does_not_mount_or_switch(self):
        w = self.worker(); w.readiness = lambda **kwargs: None
        with mock.patch('subprocess.run', return_value=mock.Mock(returncode=1)), mock.patch.object(w, 'ha') as ha:
            w.inspect(True)
        ha.assert_not_called()
        self.assertFalse(w.state_path.exists())

    def test_calendar_due_month_berlin(self):
        zone = ZoneInfo('Europe/Berlin')
        self.assertEqual(offline_metrics.due_month(datetime.datetime(2026, 12, 3, 11, 59, tzinfo=zone)), 202611)
        self.assertEqual(offline_metrics.due_month(datetime.datetime(2026, 12, 3, 12, 0, tzinfo=zone)), 202612)
        self.assertEqual(offline_metrics.due_month(datetime.datetime(2027, 1, 1, tzinfo=zone)), 202612)
        self.assertFalse(offline_metrics.overdue({'last_offline_month': '2026-12'}, datetime.datetime(2026, 12, 4, tzinfo=zone)))

    def test_artifact_timestamp_is_filename_time_not_copy_mtime(self):
        zone = ZoneInfo('Europe/Berlin')
        expected = datetime.datetime(2026, 12, 1, 2, 0, tzinfo=zone).timestamp()
        self.assertEqual(c.artifact_time('kanucontrol_20261201_0200.dump'), expected)
        self.assertEqual(c.artifact_time('vzdump-qemu-104-2026_12_01-02_00_00.vma.zst'), expected)
        with self.assertRaises(ValueError): c.artifact_time('unknown.dump')

    def test_allocation_estimate_respects_hardlinks_and_attributes(self):
        p = self.archive()
        os.link(p, self.source / 'other.tar.gz')
        rows = c.manifest(self.source)
        self.assertEqual(c.estimate_new_bytes(rows), p.stat().st_size)
        self.copy()
        self.assertEqual(c.estimate_new_bytes(rows, self.target), 0)
        (self.target / 'other.tar.gz').chmod(0o600)
        self.assertEqual(c.estimate_new_bytes(rows, self.target), p.stat().st_size)

    def test_state_metrics_without_nfs_and_no_secret_values(self):
        directory = self.root / 'metrics-parent/metrics'
        offline_metrics.publish(directory, dict(last_offline_month='2026-12', in_progress=False, exit_code=0))
        text = (directory / 'kc_offline_backup.prom').read_text()
        self.assertIn('kc_offline_last_offline_month 202612', text)
        self.assertIn('kc_offline_in_progress 0', text)
        self.assertNotIn('password', text)
        self.assertEqual(len(list(directory.iterdir())), 1)

    def test_rsync_into_pinned_directory_fd(self):
        (self.source / 'file').write_text('data')
        fd = os.open(self.target, os.O_DIRECTORY)
        try:
            c.command(['rsync', '-aHAX', '--', str(self.source) + '/', f'/proc/self/fd/{fd}/'], pass_fds=(fd,))
        finally:
            os.close(fd)
        self.assertEqual((self.target / 'file').read_text(), 'data')

    def test_actual_guest_cron_rewriter_preserves_redirects_and_removes_bash_prefix(self):
        source = Path(__file__).resolve().parents[1] / 'install-proxmox.py'
        tree = ast.parse(source.read_text())
        assignment = next(n for n in tree.body if isinstance(n, ast.Assign) and any(isinstance(t, ast.Name) and t.id == 'GUEST' for t in n.targets))
        guest_tree = ast.parse(ast.literal_eval(assignment.value))
        functions = [n for n in guest_tree.body if isinstance(n, ast.FunctionDef)]
        namespace = {'re': re}
        exec(compile(ast.Module(body=functions, type_ignores=[]), '<reviewed-guest-functions>', 'exec'), namespace)
        config = {'producers': {'edge-daily': {'original_script': '/opt/kc-backup/edge-backup.sh'}}}
        original = '45 2 * * * /bin/bash /opt/kc-backup/edge-backup.sh >> /var/log/edge.log 2>&1\n# unrelated\n'
        changed = namespace['rewrite_cron'](original, config)
        self.assertEqual(changed, '45 2 * * * /usr/bin/python3 /opt/kc-offline-coordinator/producer.py edge-daily >> /var/log/edge.log 2>&1\n# unrelated\n')
        with self.assertRaises(AssertionError): namespace['rewrite_cron'](original + original, config)

    def test_mount_identity_type_and_nested_mounts(self):
        value = {'filesystems': [{'target': str(self.target), 'fstype': 'autofs', 'uuid': UUID, 'options': 'rw'}]}
        with mock.patch('subprocess.check_output', return_value=json.dumps(value)):
            with self.assertRaises(ValueError): c.mount_check(self.target, UUID)
        value['filesystems'][0]['fstype'] = 'ext4'
        with mock.patch('subprocess.check_output', return_value=json.dumps(value)):
            with self.assertRaises(ValueError): c.mount_check(self.target, 'wrong-uuid')
        with mock.patch('subprocess.check_output', side_effect=[json.dumps(value), str(self.target) + '\n' + str(self.target / 'foreign')]):
            with self.assertRaises(ValueError): c.mount_check(self.target, UUID)

    def test_metrics_acl_denies_other_lan_peers(self):
        program = Path(__file__).resolve().parents[1] / 'monitoring/metrics-server.py'
        namespace = runpy.run_path(str(program))
        handler = object.__new__(namespace['Handler'])
        handler.client_address = ('203.0.113.9', 12345)
        handler.path = '/metrics'
        handler.send_error = mock.Mock()
        handler.do_GET()
        handler.send_error.assert_called_once_with(403)
        metric = self.root / 'fixture.prom'
        metric.write_text('fixture 1\n')
        handler.client_address = ('192.168.100.35', 12345)
        handler.send_response = mock.Mock()
        handler.send_header = mock.Mock()
        handler.end_headers = mock.Mock()
        handler.wfile = io.BytesIO()
        with mock.patch.dict(handler.do_GET.__globals__, {'METRICS': metric}):
            handler.do_GET()
        handler.send_response.assert_called_once_with(200)
        self.assertIn(b'fixture 1', handler.wfile.getvalue())

    def test_secret_permissions_and_symlinks_rejected(self):
        p = self.root / 'secret'
        p.write_text('fixture-not-a-real-secret')
        p.chmod(0o644)
        with self.assertRaises(ValueError): c.secure_file(p)
        p.chmod(0o600)
        self.assertEqual(c.secure_file(p), p)
        link = self.root / 'secret-link'
        link.symlink_to(p)
        with self.assertRaises(ValueError): c.secure_file(link)

    def test_latest_vm_selection_keeps_databases_and_configs_complete(self):
        directory = self.source / 'proxmox/dump'
        directory.mkdir(parents=True)
        old = 'vzdump-qemu-104-2026_11_30-01_00_00'
        new = 'vzdump-qemu-104-2026_12_01-01_00_00'
        unfinished = 'vzdump-qemu-104-2026_12_02-01_00_00'
        for stem in (old, new):
            (directory / (stem + '.vma.zst')).write_text(stem)
            (directory / (stem + '.log')).write_text('Finished Backup of VM 104')
            (directory / (stem + '.vma.zst.notes')).write_text('note')
        (directory / (unfinished + '.vma.zst')).write_text('partial')
        (directory / (unfinished + '.log')).write_text('Starting Backup')
        (self.source / 'postgres').mkdir()
        for name in ('old.dump', 'new.dump'): (self.source / 'postgres' / name).write_text('fixture')
        self.archive()
        pin = self.root / 'selected'
        c.pin_source(self.source, pin, 'latest')
        self.assertTrue((pin / 'proxmox/dump' / (new + '.vma.zst')).exists())
        self.assertTrue((pin / 'proxmox/dump' / (new + '.log')).exists())
        self.assertFalse((pin / 'proxmox/dump' / (old + '.vma.zst')).exists())
        self.assertFalse((pin / 'proxmox/dump' / (old + '.vma.zst.notes')).exists())
        self.assertFalse((pin / 'proxmox/dump' / (unfinished + '.vma.zst')).exists())
        self.assertEqual(len(list((pin / 'postgres').glob('*.dump'))), 2)
        self.assertTrue((directory / (old + '.vma.zst')).exists())
        self.assertTrue((pin / 'configs/kcserver-prod/daily/test.tar.gz').exists())

    def test_latest_policy_rejects_unknown_archive_format(self):
        directory = self.source / 'proxmox/dump'
        directory.mkdir(parents=True)
        (directory / 'vzdump-qemu-104-2026_12_01-01_00_00.vma.gz').touch()
        with self.assertRaises(ValueError): c.vm_selection(self.source, 'latest')
        self.assertIsNone(c.vm_selection(self.source, 'all'))


if __name__ == '__main__': unittest.main(verbosity=2)
