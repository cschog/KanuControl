"""Linux-only, standard-library safety and snapshot operations. No import side effects."""
import contextlib
import ctypes
import datetime as dt
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import signal
import stat
import subprocess
import time
from zoneinfo import ZoneInfo

NAME = re.compile(r'^\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}$')
META = '.kc-offline-manifest.json'
COMPLETE = '.kc-offline-complete.json'
CHILDREN = set()


def artifact_time(name):
    patterns = [(r'-(\d{4}_\d{2}_\d{2}-\d{2}_\d{2}_\d{2})\.', '%Y_%m_%d-%H_%M_%S'),
                (r'_(\d{8}_\d{4})\.', '%Y%m%d_%H%M')]
    for pattern, fmt in patterns:
        match = re.search(pattern, name)
        if match:
            return dt.datetime.strptime(match[1], fmt).replace(tzinfo=ZoneInfo('Europe/Berlin')).timestamp()
    raise ValueError('Unrecognised backup timestamp: ' + name)


def command(args, **kw):
    process = subprocess.Popen([str(x) for x in args], start_new_session=True, **kw)
    CHILDREN.add(process)
    try:
        code = process.wait()
        if code:
            raise subprocess.CalledProcessError(code, args)
        return code
    except BaseException:
        if process.poll() is None:
            os.killpg(process.pid, signal.SIGTERM)
            try:
                process.wait(timeout=15)
            except subprocess.TimeoutExpired:
                # Do not pretend that a hard-blocked I/O worker has stopped.
                raise RuntimeError('Child still active; no unmount or power-off permitted')
        raise
    finally:
        if process.poll() is not None:
            CHILDREN.discard(process)


def active_children():
    return any(p.poll() is None for p in CHILDREN)


def publish(root_fd, source, target):
    libc = ctypes.CDLL(None, use_errno=True)
    result = libc.renameat2(root_fd, os.fsencode(source), root_fd, os.fsencode(target), 1)
    if result:
        code = ctypes.get_errno()
        raise OSError(code, os.strerror(code))
    os.fsync(root_fd)


def atomic_json(path, value, mode=0o600):
    path = Path(path)
    temp = path.with_name(path.name + '.' + str(os.getpid()) + '.tmp')
    fd = os.open(temp, os.O_CREAT | os.O_EXCL | os.O_WRONLY | os.O_NOFOLLOW, mode)
    try:
        with os.fdopen(fd, 'w') as stream:
            json.dump(value, stream, ensure_ascii=True, indent=2)
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(temp, path)
        fd = os.open(path.parent, os.O_DIRECTORY)
        try:
            os.fsync(fd)
        finally:
            os.close(fd)
    finally:
        temp.unlink(missing_ok=True)


def secure_file(path):
    path = Path(path)
    s = path.lstat()
    if not stat.S_ISREG(s.st_mode) or s.st_uid != 0 or stat.S_IMODE(s.st_mode) != 0o600:
        raise ValueError('Expected root-owned regular file mode 0600: ' + str(path))
    return path


def no_symlinks(path):
    p = Path(path)
    if not p.is_absolute() or '..' in p.parts:
        raise ValueError('Unsafe path')
    for parent in reversed([p, *p.parents]):
        if parent.is_symlink():
            raise ValueError('Symlink component: ' + str(parent))


def mount_check(path, uuid, writable=False):
    path = Path(path)
    no_symlinks(path)
    data = json.loads(subprocess.check_output(['findmnt', '-J', '-M', str(path), '-o', 'TARGET,SOURCE,FSTYPE,UUID,OPTIONS'], text=True))
    items = data.get('filesystems', [])
    if len(items) != 1:
        raise ValueError('Expected one actual mount: ' + str(path))
    item = items[0]
    if item['target'] != str(path) or item['fstype'] != 'ext4' or item.get('uuid') != uuid:
        raise ValueError('Mount identity mismatch: ' + str(path))
    if writable and 'rw' not in item['options'].split(','):
        raise ValueError('Read-only mount: ' + str(path))
    targets = subprocess.check_output(['findmnt', '-rn', '-o', 'TARGET'], text=True).splitlines()
    if any(x.startswith(str(path) + '/') for x in targets):
        raise ValueError('Nested mount below ' + str(path))
    return path.stat().st_dev


@contextlib.contextmanager
def lock(path, exclusive=True, wait=0, create=True, posix=True):
    flags = os.O_RDWR | os.O_NOFOLLOW
    if create:
        flags |= os.O_CREAT
    fd = os.open(path, flags, 0o600)
    deadline = time.monotonic() + wait
    try:
        while True:
            try:
                # POSIX locks, also interoperable with Linux NFSv4 clients.
                (fcntl.lockf if posix else fcntl.flock)(fd, (fcntl.LOCK_EX if exclusive else fcntl.LOCK_SH) | fcntl.LOCK_NB)
                break
            except BlockingIOError:
                if time.monotonic() >= deadline:
                    raise TimeoutError('Lock busy: ' + str(path))
                time.sleep(0.2)
        yield fd
    finally:
        os.close(fd)


def fingerprint(path):
    s = path.lstat()
    return [s.st_dev, s.st_ino, s.st_size, s.st_mtime_ns, stat.S_IMODE(s.st_mode), s.st_uid, s.st_gid]


def attrs(path):
    return {k: hashlib.sha256(os.getxattr(path, k, follow_symlinks=False)).hexdigest()
            for k in sorted(os.listxattr(path, follow_symlinks=False))}


def sha256(path):
    fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW)
    h = hashlib.sha256()
    with os.fdopen(fd, 'rb') as stream:
        for data in iter(lambda: stream.read(8 * 1024 * 1024), b''):
            h.update(data)
    return h.hexdigest()


def excluded(rel):
    parts = Path(rel).parts
    return (parts[0] == 'logs' or any(x.startswith(('.kc-offline', '.nfs')) for x in parts)
            or any(x.endswith(('.incomplete', '.partial', '.tmp')) for x in parts))


def walk(root):
    """Never follows symlinks or crosses filesystem boundaries."""
    root = Path(root)
    device = root.stat().st_dev
    def visit(directory):
        for p in sorted(directory.iterdir()):
            rel = p.relative_to(root).as_posix()
            if excluded(rel):
                continue
            s = p.lstat()
            if s.st_dev != device:
                raise ValueError('Filesystem boundary: ' + rel)
            if stat.S_ISDIR(s.st_mode):
                yield rel, p, 'directory'
                yield from visit(p)
            elif stat.S_ISREG(s.st_mode):
                yield rel, p, 'file'
            elif stat.S_ISLNK(s.st_mode):
                yield rel, p, 'symlink'
            else:
                raise ValueError('Unsupported source object: ' + rel)
    yield from visit(root)


def assert_closed_vm(path):
    match = re.fullmatch(r'vzdump-qemu-(\d+)-.*\.vma\.zst', path.name)
    if match:
        log = path.with_name(path.name.removesuffix('.vma.zst') + '.log')
        if not log.is_file() or log.is_symlink():
            raise ValueError('Missing VM completion log: ' + path.name)
        text = log.read_text(errors='replace')
        if 'Finished Backup of VM ' + match[1] not in text:
            raise ValueError('VM archive not marked complete: ' + path.name)


def vm_selection(source, policy):
    if policy == 'all':
        return None
    if policy != 'latest':
        raise ValueError('Unknown VM selection policy')
    latest = {}
    directory = Path(source) / 'proxmox/dump'
    if not directory.exists():
        return set()
    for p in directory.iterdir():
        if p.name.endswith(('.vma.gz', '.vma.lzo', '.vma.xz')):
            raise ValueError('Unsupported VM format in latest-only policy')
        match = re.fullmatch(r'(vzdump-qemu-(\d+)-\d{4}_\d{2}_\d{2}-\d{2}_\d{2}_\d{2})\.vma\.zst', p.name)
        if not match or p.is_symlink() or not p.is_file():
            continue
        try:
            assert_closed_vm(p)
        except ValueError:
            continue
        stamp = artifact_time(p.name)
        if match[2] not in latest or stamp > latest[match[2]][0]:
            latest[match[2]] = (stamp, match[1])
    return {entry[1] for entry in latest.values()}


def selected(rel, stems):
    if stems is None or not rel.startswith('proxmox/dump/'):
        return True
    match = re.fullmatch(r'(vzdump-qemu-\d+-\d{4}_\d{2}_\d{2}-\d{2}_\d{2}_\d{2})(?:\.vma\.zst(?:\.(?:notes|protected))?|\.log)', Path(rel).name)
    return match is None or match[1] in stems


def pin_source(source, payload, vm_policy='all'):
    """Caller holds coordinator EX. Archive bytes are pinned; small mutable metadata copied."""
    source, payload = Path(source), Path(payload)
    stems = vm_selection(source, vm_policy)
    payload.mkdir(mode=0o700)
    for rel, p, kind in walk(source):
        if not selected(rel, stems):
            continue
        target = payload / rel
        if kind == 'directory':
            target.mkdir(mode=0o700)
        elif kind == 'symlink':
            target.symlink_to(os.readlink(p))
        else:
            before = fingerprint(p)
            if p.name.endswith(('.tar.gz', '.vma.zst', '.dump')):
                assert_closed_vm(p)
                os.link(p, target, follow_symlinks=False)
            else:
                # Metadata/log/notes/SQL are private copies, not live hardlinks.
                command(['cp', '--preserve=all', '--reflink=auto', '--', p, target])
            if fingerprint(p) != before:
                raise ValueError('Source changed while selecting: ' + rel)
    # Restore directory/symlink metadata only on newly created objects, never on archives.
    for rel, p, kind in reversed(list(walk(source))):
        if kind != 'file':
            target = payload / rel
            shutil.copystat(p, target, follow_symlinks=False)
            os.chown(target, p.lstat().st_uid, p.lstat().st_gid, follow_symlinks=False)


def manifest(root):
    rows = []
    for rel, p, kind in walk(root):
        s = p.lstat()
        row = dict(path=rel, kind=kind, mode=stat.S_IMODE(s.st_mode), uid=s.st_uid, gid=s.st_gid, mtime_ns=s.st_mtime_ns, xattrs=attrs(p))
        if kind == 'file':
            row.update(size=s.st_size, source_fingerprint=fingerprint(p), hardlink_group=f'{s.st_dev}:{s.st_ino}')
        elif kind == 'symlink':
            row['link'] = os.readlink(p)
        rows.append(row)
    return rows


def validate_archive(path, pg_restore):
    if path.name.endswith('.tar.gz'):
        command(['gzip', '-t', '--', path], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        command(['tar', '-tzf', path], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    elif path.name.endswith('.vma.zst'):
        # zstd verifies its checksum while streaming; VMA verifies the actual VM archive.
        decoder = subprocess.Popen(['zstd', '-dc', '--', str(path)], stdout=subprocess.PIPE,
                                   stderr=subprocess.DEVNULL, start_new_session=True)
        CHILDREN.add(decoder)
        try:
            try:
                command(['vma', 'verify', '-'], stdin=decoder.stdout,
                        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
            finally:
                decoder.stdout.close()
            code = decoder.wait()
            if code:
                raise subprocess.CalledProcessError(code, ['zstd', str(path)])
        except BaseException:
            if decoder.poll() is None:
                try:
                    os.killpg(decoder.pid, signal.SIGTERM)
                except ProcessLookupError:
                    pass
                try:
                    decoder.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    raise RuntimeError('Archive decoder still active; no unmount or power-off permitted')
            raise
        finally:
            if decoder.poll() is not None:
                CHILDREN.discard(decoder)
    elif path.name.endswith('.dump'):
        # Full decode to SQL in /dev/null, not just pg_restore --list.
        command([pg_restore, '--file=/dev/null', '--no-owner', '--no-acl', path], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)


def verify(source, target, rows, pg_restore, archive_validation=True):
    actual = {r['path']: r for r in manifest(target)}
    if set(actual) != {r['path'] for r in rows}:
        raise ValueError('Target file selection differs')
    groups = {}
    result = []
    for row in rows:
        a, b = Path(source) / row['path'], Path(target) / row['path']
        out = actual[row['path']]
        for key in ('kind', 'mode', 'uid', 'gid', 'mtime_ns', 'xattrs', 'size', 'link'):
            if row.get(key) != out.get(key):
                raise ValueError('Metadata mismatch: ' + row['path'] + ' ' + key)
        record = {k: v for k, v in row.items() if k != 'source_fingerprint'}
        if row['kind'] == 'file':
            if fingerprint(a) != row['source_fingerprint']:
                raise ValueError('Pinned source mutated: ' + row['path'])
            digest = sha256(a)
            if sha256(b) != digest or fingerprint(a) != row['source_fingerprint']:
                raise ValueError('Checksum/source stability failure: ' + row['path'])
            inode = (b.stat().st_dev, b.stat().st_ino)
            key = row['hardlink_group']
            if key in groups and groups[key] != inode:
                raise ValueError('Source hardlink group was not preserved')
            groups[key] = inode
            if archive_validation:
                validate_archive(b, pg_restore)
            record['sha256'] = digest
        result.append(record)
    return result


def estimate_new_bytes(rows, reference=None):
    """Conservative whole-file allocation estimate, not proof of backup integrity."""
    previous = {r['path']: r for r in manifest(reference)} if reference is not None else {}
    groups = {}
    for row in rows:
        if row['kind'] == 'file':
            groups.setdefault(row['hardlink_group'], []).append(row)
    required = 0
    keys = ('kind', 'mode', 'uid', 'gid', 'mtime_ns', 'xattrs', 'size')
    for members in groups.values():
        old = [previous.get(r['path']) for r in members]
        reusable = all(p is not None and all(p.get(k) == r.get(k) for k in keys)
                       for r, p in zip(members, old))
        if reusable:
            reusable = len({p['hardlink_group'] for p in old}) == 1
        if not reusable:
            required += members[0]['size']
    return required


def valid_snapshot(path, target_uuid):
    p = Path(path)
    try:
        if not NAME.fullmatch(p.name) or p.is_symlink() or not p.is_dir():
            return False
        dt.datetime.strptime(p.name, '%Y-%m-%d_%H-%M-%S')
        marker, meta = p / COMPLETE, p / META
        if marker.is_symlink() or meta.is_symlink():
            return False
        done = json.loads(marker.read_text())
        return (done['schema'] == 1 and done['snapshot'] == p.name and done['target_uuid'] == target_uuid
                and re.fullmatch(r'[0-9a-f]{32}', done['run_id']) is not None
                and sha256(meta) == done['manifest_sha256'])
    except (OSError, KeyError, ValueError, TypeError):
        return False


def retention_plan(root, uuid, keep, maximum, current):
    items = sorted(p for p in Path(root).iterdir() if valid_snapshot(p, uuid))
    excess = max(0, len(items) - keep)
    return [p for p in items if p.name != current and not (p / '.kc-offline-protected').exists()][:min(excess, maximum)]


def remove_managed(root, candidate, uuid, guard, root_fd=None):
    root, candidate = Path(root), Path(candidate)
    guard()
    if root_fd is None:
        no_symlinks(root)
    if candidate.parent != root or not valid_snapshot(candidate, uuid) or (candidate / '.kc-offline-protected').exists():
        raise ValueError('Unsafe retention candidate')
    # Traversal rejects nested mounts, symlinks are not followed by rmtree.
    list(walk(candidate))
    assert shutil.rmtree.avoids_symlink_attacks
    fd = os.dup(root_fd) if root_fd is not None else os.open(root, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW)
    try:
        guard()
        shutil.rmtree(candidate.name, dir_fd=fd)
    finally:
        os.close(fd)
