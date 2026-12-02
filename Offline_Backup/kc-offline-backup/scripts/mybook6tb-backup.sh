#!/bin/bash
set -Eeuo pipefail
exec /usr/bin/python3 /root/scripts/kc-offline/offline_backup.py "$@"
