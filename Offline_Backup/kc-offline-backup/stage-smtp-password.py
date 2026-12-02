#!/usr/bin/env python3
"""After activation approval only: stream existing SMTP password over two SSH connections.

No local secret file, no secret stdout in the calling terminal, no SSH key copied.
"""
import argparse
import shlex
import subprocess
import sys

READ = r'''
from pathlib import Path
import sys
values=[]
for line in Path('/etc/exim4/passwd.client').read_text().splitlines():
    if not line.strip() or line.lstrip().startswith('#'): continue
    parts=line.split(':',2)
    if len(parts)==3 and parts[:2]==['mail.manitu.de','info@kanucontrol.de']:
        values.append(parts[2])
if len(values)!=1 or not values[0]: raise SystemExit(2)
sys.stdout.buffer.write(values[0].encode())
'''
WRITE = r'''
import os,sys,stat
from pathlib import Path
raw=sys.stdin.buffer.read(16384)
if not raw or len(raw)>=16384 or b'\n' in raw or b'\r' in raw: raise SystemExit(2)
p=Path('/root/manitu-smtp-password')
if p.exists() or p.is_symlink():
    s=p.lstat()
    if not stat.S_ISREG(s.st_mode) or s.st_uid!=0 or stat.S_IMODE(s.st_mode)!=0o600: raise SystemExit(2)
    if p.read_bytes().rstrip(b'\r\n')!=raw: raise SystemExit(3)
else:
    fd=os.open(p,os.O_WRONLY|os.O_CREAT|os.O_EXCL|os.O_NOFOLLOW,0o600)
    with os.fdopen(fd,'wb') as f: f.write(raw)
'''


def main():
    parser = argparse.ArgumentParser(description='Transfer info@kanucontrol.de SMTP secret from KC to Proxmox after activation approval')
    parser.add_argument('--apply', action='store_true')
    args = parser.parse_args()
    if not args.apply:
        parser.error('Explicit --apply required')
    source = subprocess.Popen(['ssh', '-o', 'BatchMode=yes', 'root@192.168.100.32', 'python3 -c ' + shlex.quote(READ)], stdout=subprocess.PIPE)
    target = subprocess.Popen(['ssh', '-o', 'BatchMode=yes', 'proxmox', 'python3 -c ' + shlex.quote(WRITE)], stdin=source.stdout)
    source.stdout.close()
    result = target.wait()
    original = source.wait()
    if result or original:
        print('Secret staging failed; no credential contents displayed', file=sys.stderr)
        return 1
    print('SMTP password staged root-only on Proxmox; no secret contents displayed or stored locally')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
