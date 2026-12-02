#!/bin/bash
# Proposed /usr/local/sbin/mybook8tb-guard.sh; no changes made by this check.
set -euo pipefail
target=/mnt/mybook8tb
[[ $(findmnt -rn -M "$target" -o FSTYPE) == ext4 ]]
[[ $(findmnt -rn -M "$target" -o UUID) == 69192cd5-c95e-4709-a5b3-7ae117eed764 ]]
