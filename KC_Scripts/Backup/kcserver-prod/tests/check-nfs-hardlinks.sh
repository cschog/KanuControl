#!/bin/bash
# Explicit, tiny filesystem capability probe, outside backup categories.
set -euo pipefail
umask 077
[[ ${1:-} == --probe ]] || { echo 'Usage: check-nfs-hardlinks.sh --probe'; exit 2; }
cd /mnt/mybook8tb
[[ $(findmnt -rn -T . -t nfs,nfs4 -o SOURCE) == 192.168.100.2:/mnt/mybook8tb/KC_Backup ]]
[[ $(stat -f -c %T .) == nfs ]]
cd configs/kcserver-prod
testdir=$(mktemp -d .kc-hardlink-test.XXXXXXXX)
trap 'rm -f -- "$testdir/source" "$testdir/link"; rmdir -- "$testdir"' EXIT
printf 'KC hardlink capability test\n' > "$testdir/source"
ln -- "$testdir/source" "$testdir/link"
[[ $(stat -c %d:%i "$testdir/source") == "$(stat -c %d:%i "$testdir/link")" ]]
[[ $(stat -c %h "$testdir/link") == 2 ]]
stat -c '%n inode=%i links=%h bytes=%s' "$testdir/source" "$testdir/link"
rm -- "$testdir/source"
[[ $(stat -c %h "$testdir/link") == 1 ]]
grep -Fxq 'KC hardlink capability test' "$testdir/link"
echo 'PASS: NFS hardlink, identical inode, link count and Daily-style unlink'
