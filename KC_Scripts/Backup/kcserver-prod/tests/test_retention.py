#!/usr/bin/env python3
"""Linux integration tests, only in a freshly created temporary directory.

No privileged mounts, production paths or production archives are touched.
Mount-positive tests substitute only assert_mount; rejection tests exercise the
real checker against this local filesystem. Config-loading is not mocked in
production entry points.
"""
import datetime
import io
import os
from pathlib import Path
import subprocess
import tarfile
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
LIB = ROOT / 'backup/kc-backup-lib.sh'
DEPLOY = ROOT / 'deployment/kc-deploy-retention.sh'


class BackupTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory(prefix='kc-retention-test-')
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        for directory in ('daily', 'weekly', 'monthly', 'state'):
            (self.root / directory).mkdir()

    def bash(self, code, *, mounts=True, ok=True):
        prelude = f'''source '{LIB}'
source '{DEPLOY}'
cd '{self.root}'
CATEGORY=daily; STATE_DIR='{self.root}/state'
REQUIRED_MEMBERS=(opt/kcserver/kcserver.jar etc/kcserver/kcserver.env)
NFS_RESULT=unknown; VALIDATION_RESULT=unknown; DELETED=; WARNINGS=; REASON=
ARCHIVE=; METHOD=; DAILY_MAX_AGE_SECONDS=21600; MAX_DELETE_PER_RUN=1
'''
        if mounts:
            prelude += 'assert_mount() { NFS_RESULT=OK; };\n'
        result = subprocess.run(['bash', '-c', prelude + code], text=True, capture_output=True)
        if ok:
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        else:
            self.assertNotEqual(result.returncode, 0, result.stdout + result.stderr)
        return result

    def archive(self, name=None, *, rollback=False, missing=False):
        name = name or f'kcserver_{datetime.datetime.now():%Y%m%d_%H%M}.tar.gz'
        path = self.root / 'daily' / name
        with tarfile.open(path, 'w:gz') as archive:
            names = ['opt/kcserver/kcserver.jar']
            if not missing:
                names.append('etc/kcserver/kcserver.env')
            if rollback:
                names.append('opt/kcserver/kcserver.jar.before-20260101-010101')
            for member in names:
                info = tarfile.TarInfo(member)
                info.size = 4
                archive.addfile(info, io.BytesIO(b'test'))
        return name

    def test_strict_name_filter(self):
        self.bash('valid_name kcserver_20261201_0300.tar.gz; ! valid_name other.tar.gz; ! valid_name kcserver_20261201_0300.tar.gz.incomplete')

    def test_gradual_retention_and_dry_run(self):
        for day in range(1, 21):
            (self.root / 'daily' / f'kcserver_202611{day:02d}_0300.tar.gz').touch()
        (self.root / 'daily/foreign.tar.gz').touch()
        (self.root / 'outside').write_text('keep')
        (self.root / 'daily/kcserver_20250101_0300.tar.gz').symlink_to(self.root / 'outside')
        self.bash('retention daily 15 true')
        self.assertEqual(len(list((self.root / 'daily').iterdir())), 22)
        self.bash('retention daily 15 false')
        self.assertFalse((self.root / 'daily/kcserver_20261101_0300.tar.gz').exists())
        self.assertTrue((self.root / 'daily/kcserver_20261102_0300.tar.gz').exists())
        self.assertEqual((self.root / 'outside').read_text(), 'keep')
        self.assertTrue((self.root / 'daily/foreign.tar.gz').exists())

    def test_all_category_limits(self):
        self.bash('''for cat in daily weekly monthly; do
case $cat in daily) keep=15;; weekly) keep=8;; monthly) keep=12;; esac
for ((i=1;i<=keep+1;i++)); do printf -v name 'kcserver_202601%02d_0300.tar.gz' "$i"; touch "$cat/$name"; done
retention "$cat" "$keep" false
[[ $(inventory "$cat" | wc -l) == "$keep" ]]
done''')

    def test_historical_excess_shrinks_with_each_new_week(self):
        self.bash('''MAX_DELETE_PER_RUN=2
for ((i=1;i<=12;i++)); do printf -v name 'kcserver_202601%02d_0300.tar.gz' "$i"; touch "weekly/$name"; done
for ((run=1;run<=4;run++)); do
printf -v name 'kcserver_202602%02d_0300.tar.gz' "$run"; touch "weekly/$name"
retention weekly 8 false
[[ $(inventory weekly | wc -l) == "$((12-run))" ]]
done''')

    def test_no_delete_on_bad_mount(self):
        name = self.archive()
        self.bash('assert_mount() { return 20; }; retention daily 1 false', ok=False)
        self.assertTrue((self.root / 'daily' / name).exists())

    def test_reject_symlink_category(self):
        (self.root / 'weekly').rmdir()
        (self.root / 'weekly').symlink_to(self.root / 'daily')
        self.bash('category_ok weekly', ok=False)

    def test_reject_local_filesystem(self):
        self.bash('BACKUP_MOUNT=/mnt/mybook8tb; EXPECTED_NFS_SOURCE=192.168.100.2:/mnt/mybook8tb/KC_Backup; assert_mount .', mounts=False, ok=False)

    def test_wrong_nfs_export(self):
        self.bash('''findmnt() { echo 'wrong:/export nfs4 /mnt/mybook8tb'; }
BACKUP_MOUNT=/mnt/mybook8tb; EXPECTED_NFS_SOURCE=192.168.100.2:/mnt/mybook8tb/KC_Backup
assert_mount .''', mounts=False, ok=False)

    def test_reject_autofs(self):
        self.bash('''findmnt() { echo 'systemd-1 autofs /mnt/mybook8tb'; }
BACKUP_MOUNT=/mnt/mybook8tb; EXPECTED_NFS_SOURCE=192.168.100.2:/mnt/mybook8tb/KC_Backup
assert_mount .''', mounts=False, ok=False)

    def test_valid_archive_and_required_files(self):
        name = self.archive()
        self.bash(f'validate_archive daily/{name}; [[ $VALIDATION_RESULT == OK ]]')
        name = self.archive(missing=True)
        self.bash(f'validate_archive daily/{name}', ok=False)

    def test_reject_historical_jars_and_corruption(self):
        name = self.archive(rollback=True)
        self.bash(f'validate_archive daily/{name}', ok=False)
        (self.root / 'daily' / name).write_bytes(b'broken')
        self.bash(f'validate_archive daily/{name}', ok=False)

    def test_real_tar_exclusion_relative_paths(self):
        source = self.root / 'source/opt/kcserver'
        source.mkdir(parents=True)
        (source / 'kcserver.jar').write_text('current')
        (source / 'kcserver.jar.before-20260101-000000').write_text('old')
        self.bash('tar -czf daily/exclusion.tar.gz --exclude="opt/kcserver/kcserver.jar.before-*" -C source opt/kcserver')
        with tarfile.open(self.root / 'daily/exclusion.tar.gz') as archive:
            names = archive.getnames()
        self.assertIn('opt/kcserver/kcserver.jar', names)
        self.assertFalse(any('before-' in name for name in names))

    def test_hardlink_promotion_and_daily_unlink(self):
        name = self.archive()
        self.bash('CATEGORY=weekly; promote; [[ $METHOD == hardlink ]]')
        daily = self.root / 'daily' / name
        weekly = self.root / 'weekly' / name
        self.assertEqual(daily.stat().st_ino, weekly.stat().st_ino)
        self.assertEqual(weekly.stat().st_nlink, 2)
        daily.unlink()
        self.bash(f'validate_archive weekly/{name}')

    def test_copy_fallback(self):
        name = self.archive()
        self.bash('ln() { return 1; }; CATEGORY=monthly; promote; [[ $METHOD == copy && -n $WARNINGS ]]')
        self.assertNotEqual((self.root / 'daily' / name).stat().st_ino, (self.root / 'monthly' / name).stat().st_ino)
        self.assertEqual((self.root / 'daily' / name).read_bytes(), (self.root / 'monthly' / name).read_bytes())

    def test_monthly_idempotence(self):
        self.archive()
        self.bash('CATEGORY=monthly; promote; promote; [[ $METHOD == existing ]]; [[ $(inventory monthly | wc -l) == 1 ]]')

    def test_weekly_idempotence(self):
        self.archive()
        self.bash('CATEGORY=weekly; promote; promote; [[ $METHOD == existing ]]; [[ $(inventory weekly | wc -l) == 1 ]]')

    def test_stale_source_never_promoted_or_rotated(self):
        self.archive('kcserver_20200101_0300.tar.gz')
        self.bash('CATEGORY=monthly; promote; retention monthly 12 false', ok=False)
        self.assertEqual(list((self.root / 'monthly').iterdir()), [])

    def test_invalid_source_never_promoted(self):
        self.archive(rollback=True)
        self.bash('CATEGORY=weekly; promote', ok=False)
        self.assertEqual(list((self.root / 'weekly').iterdir()), [])

    def test_jar_retention_pin_and_unrelated_files(self):
        (self.root / 'kcserver.jar').touch()
        for day in range(1, 9):
            (self.root / f'kcserver.jar.before-202611{day:02d}-030000').touch()
        (self.root / 'kcserver.jar.before-custom').touch()
        self.bash('KC_DEPLOY_KEEP_ROLLBACKS=5; KC_DEPLOY_PROTECTED=(kcserver.jar.before-20261101-030000); cleanup_rollbacks --dry-run')
        self.assertEqual(len(list(self.root.glob('kcserver.jar.before-2026*'))), 8)
        self.bash('KC_DEPLOY_KEEP_ROLLBACKS=5; KC_DEPLOY_PROTECTED=(kcserver.jar.before-20261101-030000); cleanup_rollbacks apply')
        self.assertEqual(len(list(self.root.glob('kcserver.jar.before-2026*'))), 6)
        self.assertTrue((self.root / 'kcserver.jar.before-20261101-030000').exists())
        self.assertTrue((self.root / 'kcserver.jar.before-custom').exists())
        self.assertTrue((self.root / 'kcserver.jar').exists())

    def test_flock_blocks_concurrent_worker(self):
        self.bash('exec 9>test.lock; flock -x 9; ! flock -n test.lock true')

    def test_failed_tar_never_publishes_or_retains(self):
        self.bash('''BACKUP_PATHS=("$PWD/state"); REQUIRED_MEMBERS=()
tar() { return 2; }
daily
retention daily 15 false''', ok=False)
        self.assertEqual(list((self.root / 'daily').glob('*.tar.gz')), [])

    def test_failed_validation_never_publishes(self):
        self.bash('''BACKUP_PATHS=("$PWD/state"); REQUIRED_MEMBERS=()
validate_archive() { return 1; }
daily''', ok=False)
        self.assertEqual(list((self.root / 'daily').glob('*.tar.gz')), [])
        self.assertEqual(len(list((self.root / 'daily').glob('*.incomplete'))), 1)

    def test_inventory_error_never_deletes(self):
        name = self.archive()
        self.bash('find() { return 1; }; retention daily 1 false', ok=False)
        self.assertTrue((self.root / 'daily' / name).exists())

    def test_restore_synthetic_archive(self):
        name = self.archive()
        destination = self.root / 'restore'
        destination.mkdir()
        self.bash(f'tar -xzf daily/{name} -C restore')
        self.assertEqual((destination / 'opt/kcserver/kcserver.jar').read_bytes(), b'test')
        self.assertEqual((destination / 'etc/kcserver/kcserver.env').read_bytes(), b'test')

    def test_status_and_mail_failure_do_not_erase_success(self):
        (self.root / 'metrics').mkdir()
        result = self.bash('''METRICS_DIR="$PWD/metrics"; LOG_DIR="$PWD"
START=$(date +%s); LAST_SUCCESS=$START; ARCHIVE=test.tar.gz; BYTES=4
IN_PROGRESS=0; WARNING_FLAG=0; FREE_KIB=100; COUNTS=1/0/0; METHOD=created
send_report() { return 1; }
trap finish EXIT
true''')
        status = (self.root / 'state/daily.status').read_text()
        self.assertIn('status\tOK', status)
        self.assertIn('exit_code\t0', status)
        self.assertIn('mail submission failed', status)
        self.assertIn('mail submission failed', result.stdout)
        metric = (self.root / 'metrics/kc_backup_daily.prom').read_text()
        self.assertIn('kc_backup_warning{category="daily"} 1', metric)
        self.assertEqual(len(list((self.root / 'metrics').iterdir())), 1)

    def test_failed_deployment_never_cleans_and_success_does(self):
        # Relocate the actual receiver into the fixture; fake service/network
        # tools. All path replacement is in this temporary test copy only.
        app = self.root / 'app'
        app.mkdir()
        (app / 'kcserver.jar').write_text('old')
        for day in range(1, 8):
            (app / f'kcserver.jar.before-202501{day:02d}-030000').write_text('old')
        upload = self.root / 'kcserver-upload.TEST'
        upload.mkdir(mode=0o700)
        artifact = upload / 'kcserver.jar'
        artifact.write_text('new')
        import hashlib
        checksum = hashlib.sha256(b'new').hexdigest()
        helper = self.root / 'helper.sh'
        helper.write_text(f'''source '{DEPLOY}'
deployment_config() {{ KC_DEPLOY_KEEP_ROLLBACKS=5; KC_DEPLOY_PROTECTED=(); }}
systemctl() {{
case "$1" in restart) return 0;; show) echo 123;; is-active) return 0;; status) return 0;; esac
}}
curl() {{ [[ $TEST_HEALTH == ok ]]; }}
sleep() {{ :; }}
''')
        receiver = (ROOT / 'deployment/kc-deploy-receive.sh').read_text()
        receiver = receiver.replace('/opt/kc-backup/kc-deploy-retention.sh', str(helper))
        receiver = receiver.replace('/opt/kcserver', str(app)).replace('/var/log/kc-backup', str(self.root / 'logs'))
        receiver = receiver.replace('/run/lock/kcserver-deploy.lock', str(self.root / 'deploy.lock'))
        receiver = receiver.replace('/var/tmp/kcserver-upload', str(self.root / 'kcserver-upload'))
        script = self.root / 'receive.sh'
        script.write_text(receiver)
        result = subprocess.run(['bash', str(script), str(artifact), checksum], env={**os.environ, 'TEST_HEALTH': 'fail'}, capture_output=True, text=True)
        self.assertNotEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(len(list(app.glob('kcserver.jar.before-*'))), 8)
        # Restore fixture name collision after failed test, without touching
        # actual deployment files; the second run is a new deployment.
        for path in app.glob('kcserver.jar.before-*'):
            if not path.name.startswith('kcserver.jar.before-202501'):
                path.unlink()
        result = subprocess.run(['bash', str(script), str(artifact), checksum], env={**os.environ, 'TEST_HEALTH': 'ok'}, capture_output=True, text=True)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(len(list(app.glob('kcserver.jar.before-*'))), 5)

    def test_proxmox_uuid_guard(self):
        guard = ROOT / 'proxmox/mybook8tb-guard.sh'
        self.bash(f'''findmnt() {{ if [[ $* == *FSTYPE* ]]; then echo ext4; else echo 69192cd5-c95e-4709-a5b3-7ae117eed764; fi; }}
source '{guard}' ''')
        self.bash(f'''findmnt() {{ if [[ $* == *FSTYPE* ]]; then echo ext4; else echo wrong-uuid; fi; }}
source '{guard}' ''', ok=False)
        self.bash(f"findmnt() {{ return 1; }}; source '{guard}'", ok=False)

    def test_readonly_dry_run_does_not_change_state(self):
        self.archive()
        before = sorted(str(path.relative_to(self.root)) for path in self.root.rglob('*'))
        self.bash('''enter_backup() { :; }; check_space() { FREE_KIB=10000; }
BACKUP_PATHS=("$PWD/state"); KEEP_DAILY=15; KEEP_WEEKLY=8; KEEP_MONTHLY=12
MODE=--dry-run; inspect''')
        after = sorted(str(path.relative_to(self.root)) for path in self.root.rglob('*'))
        self.assertEqual(before, after)


if __name__ == '__main__':
    unittest.main(verbosity=2)
