import pathlib, tempfile, subprocess, types, os
from unittest.mock import patch

source = pathlib.Path(__file__).with_name('install-edge-timing.py').read_text()

def scenario(fail=False):
    with tempfile.TemporaryDirectory() as directory:
        base = pathlib.Path(directory)
        code = source
        for prefix in ['/etc/nginx', '/etc/logrotate.d', '/etc/systemd/system', '/var/log/nginx', '/root/kc-nginx-timing-']:
            code = code.replace(prefix, str(base) + prefix)
        for path in ['etc/nginx/conf.d', 'etc/nginx/sites-enabled', 'etc/logrotate.d', 'etc/systemd/system', 'var/log/nginx', 'root']:
            (base / path).mkdir(parents=True, exist_ok=True)
        old = str(base) + '/var/log/nginx/kc-performance-timing.log'
        original = 'server {\n    location /api/ {\n        access_log /var/log/nginx/access.log combined;\n        access_log ' + old + ' kc_performance if=$kc_perf_log;\n    }\n}\n'
        for name in ['test', 'kc']:
            (base / 'etc/nginx/sites-enabled' / name).write_text(original)
        rotation = base / 'etc/logrotate.d/kc-performance-timing'
        rotation.write_text('old rule')
        rotation.chmod(0o664)
        calls = []
        def run(args, **kwargs):
            calls.append(args)
            if fail and args[:2] == ['logrotate', '--debug']:
                raise subprocess.CalledProcessError(1, args)
            return types.SimpleNamespace(stdout='disabled\n', returncode=0)
        def execute():
            with patch('os.geteuid', return_value=0), patch('os.chown'), patch('os.fchown'), patch('subprocess.run', side_effect=run):
                exec(compile(code, 'installer', 'exec'), {})
        if fail:
            try:
                execute()
            except subprocess.CalledProcessError:
                pass
            else:
                raise AssertionError('validation failure was ignored')
            assert rotation.read_text() == 'old rule'
            assert rotation.stat().st_mode & 0o777 == 0o664
            assert (base / 'etc/nginx/sites-enabled/test').read_text() == original
            assert ['systemctl', 'reload', 'nginx'] not in calls
        else:
            execute()
            first = rotation.read_bytes()
            execute()
            assert rotation.read_bytes() == first
            assert rotation.stat().st_mode & 0o777 == 0o644
            assert 'rotate 7' in rotation.read_text() and 'maxsize 10M' in rotation.read_text()
            assert old not in (base / 'etc/nginx/sites-enabled/test').read_text()
            assert calls.index(['logrotate', '--debug', '/etc/logrotate.conf']) < calls.index(['systemctl', 'reload', 'nginx'])
            assert not any('--force' in arg or arg == '-f' for call in calls for arg in call)

scenario()
scenario(fail=True)
print('PASS: migration, repeated deployment, permissions, validation order, rollback')
