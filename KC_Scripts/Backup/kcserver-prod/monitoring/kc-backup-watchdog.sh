#!/bin/bash
# Local-only watchdog: never touches NFS or the worker's locks.
set -Eeuo pipefail
umask 077
source /opt/kc-backup/kc-backup-lib.sh
load_config
validate_config
exec 9>/run/lock/kcserver-backup-watchdog.lock
flock -n 9 || exit 0
now=$(date +%s)
for category in daily weekly monthly; do
    case $category in daily) max_age=93600;; weekly) max_age=691200;; monthly) max_age=2851200;; esac
    status=$STATE_DIR/$category.status
    [[ -f $status && ! -L $status ]] || continue
    attempt=$(awk -F '\t' '$1=="last_attempt" {print $2}' "$status")
    success=$(awk -F '\t' '$1=="last_success" {print $2}' "$status")
    state=$(awk -F '\t' '$1=="status" {print $2}' "$status")
    [[ $attempt =~ ^[0-9]+$ && $success =~ ^[0-9]+$ ]] || exit 2
    reason=
    if [[ $state == running ]] && ((now-attempt > STUCK_AFTER_SECONDS)); then reason='Worker is stuck; possible hard NFS I/O';
    elif ((now-success > max_age)); then reason='Successful backup is overdue'; fi
    [[ -n $reason ]] || continue
    marker=$STATE_DIR/watchdog-$category.sent
    sent=0
    [[ ! -f $marker ]] || read -r sent < "$marker"
    [[ $sent =~ ^[0-9]+$ ]] || sent=0
    ((now-sent > 21600)) || continue
    printf '%s [%s] ERROR: %s\n' "$(date --iso-8601=seconds)" "$category" "$reason" >> "$LOG_DIR/watchdog.log"
    if printf 'From: %s\nTo: %s\nSubject: [BACKUP ERROR] kcserver-prod - %s watchdog\n\n%s\nLast attempt: %s\nLast success: %s\nSee local backup logs; no NFS I/O attempted.\n' \
        "$MAIL_FROM" "$MAIL_TO" "$category" "$reason" "$attempt" "$success" | timeout --kill-after=5 "$MAIL_TIMEOUT_SECONDS" /usr/sbin/sendmail -f "$MAIL_FROM" -oi -t; then
        tmp=$(mktemp "$STATE_DIR/.watchdog.XXXXXX")
        printf '%s\n' "$now" > "$tmp"; mv -fT "$tmp" "$marker"
    else
        printf '%s mail submission failed\n' "$(date --iso-8601=seconds)" >> "$LOG_DIR/watchdog.log"
    fi
done
