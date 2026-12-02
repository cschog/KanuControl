#!/bin/bash
# Proposed hook for /etc/vzdump.conf, preserves VM retention and job schedule.
set -euo pipefail
case ${1:-} in
    job-init|job-start|backup-start)
        if [[ ${STOREID:-} == mybook8tb || ${DUMPDIR:-} == /mnt/mybook8tb/* ]]; then
            /usr/local/sbin/mybook8tb-guard.sh
        fi
        ;;
esac
