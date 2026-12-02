#!/bin/bash
set -Eeuo pipefail
source "$(dirname "$(readlink -f "$0")")/kc-backup-lib.sh"
main monthly "$@"
