#!/bin/bash
# Linux/Bash 4+, GNU coreutils/tar/findutils, util-linux, gzip, Exim sendmail.
set -Eeuo pipefail
export LC_ALL=C
umask 077

log() { printf '%s [%s] %s\n' "$(date --iso-8601=seconds)" "$CATEGORY" "$*"; }
die() { log "ERROR: $1"; REASON=$1; exit "${2:-1}"; }
warn() { WARNINGS+="$*; "; log "WARNING: $*"; }
valid_name() { [[ $1 =~ ^kcserver_[0-9]{8}_[0-9]{4}\.tar\.gz$ ]]; }

load_config() {
    local config=/etc/kc-backup.conf
    [[ -f $config && ! -L $config ]] || { echo 'Missing regular /etc/kc-backup.conf' >&2; return 2; }
    [[ $(stat -c %u "$config") == 0 && $(stat -c %a "$config") == 600 ]] || return 2
    source "$config"
}

validate_config() {
    local key path
    for key in KEEP_DAILY KEEP_WEEKLY KEEP_MONTHLY MAX_DELETE_PER_RUN DAILY_MAX_AGE_SECONDS MIN_FREE_KIB MIN_FREE_INODES LOCK_WAIT_SECONDS MAIL_TIMEOUT_SECONDS STUCK_AFTER_SECONDS; do
        [[ ${!key:-} =~ ^[1-9][0-9]*$ ]] || return 2
    done
    [[ $BACKUP_MOUNT == /mnt/mybook8tb && $BACKUP_ROOT == "$BACKUP_MOUNT/configs/kcserver-prod" ]] || return 2
    [[ $EXPECTED_NFS_SOURCE == 192.168.100.2:/mnt/mybook8tb/KC_Backup ]] || return 2
    [[ $BACKUP_LOCK == /run/lock/kcserver-backup.lock && $DEPLOY_LOCK == /run/lock/kcserver-deploy.lock ]] || return 2
    [[ $LOG_DIR == /var/log/kc-backup && $STATE_DIR == /var/lib/kc-backup ]] || return 2
    [[ $METRICS_DIR == /var/lib/node_exporter/textfile_collector ]] || return 2
    [[ $MAIL_TO =~ ^[a-zA-Z0-9._+%-]+@[a-zA-Z0-9.-]+$ && $MAIL_FROM =~ ^[a-zA-Z0-9._+%-]+@[a-zA-Z0-9.-]+$ ]] || return 2
    ((${#BACKUP_PATHS[@]} && ${#REQUIRED_MEMBERS[@]})) || return 2
    for path in "${BACKUP_PATHS[@]}"; do
        [[ $path == /* && $path != / && $path != *$'\n'* && $path != *'/../'* && $path != "$BACKUP_MOUNT"* ]] || return 2
    done
    for path in "${REQUIRED_MEMBERS[@]}"; do
        [[ $path != /* && $path != *'..'* && $path != *$'\n'* ]] || return 2
    done
}

# Use the kernel's mount table before any stat/df on NFS. autofs is insufficient.
# cd pins the mounted filesystem; a later unmount cannot redirect relative I/O
# into the underlying local directory. Never use lazy/forced unmount during a run.
assert_mount() {
    local target=${1:-.} row source type mount
    row=$(findmnt -rn -T "$target" -t nfs,nfs4 -o SOURCE,FSTYPE,TARGET) || return 20
    [[ $row != *$'\n'* ]] || return 20
    read -r source type mount <<< "$row"
    [[ $source == "$EXPECTED_NFS_SOURCE" && ( $type == nfs || $type == nfs4 ) && $mount == "$BACKUP_MOUNT" ]] || return 20
    [[ $(stat -f -c %T "$target") == nfs ]] || return 20
    NFS_RESULT=OK
}

enter_backup() {
    # Explicit automount trigger. Hard NFS I/O can block here: local watchdog
    # and already-published attempt metrics remain independent of this process.
    [[ -d $BACKUP_MOUNT ]] || return 20
    cd -- "$BACKUP_MOUNT" || return 20
    assert_mount . || return 20
    [[ $(pwd -P) == "$BACKUP_MOUNT" ]] || return 20
    [[ ! -L configs && -d configs && ! -L configs/kcserver-prod && -d configs/kcserver-prod ]] || return 20
    cd configs/kcserver-prod || return 20
    assert_mount .
}

check_space() {
    local free inodes
    free=$(df -Pk . | awk 'END {print $4}')
    inodes=$(df -Pi . | awk 'END {print $4}')
    [[ $free =~ ^[0-9]+$ && $inodes =~ ^[0-9]+$ ]] || return 20
    FREE_KIB=$free
    (( free >= MIN_FREE_KIB && inodes >= MIN_FREE_INODES ))
}

category_ok() { [[ $1 == daily || $1 == weekly || $1 == monthly ]] && [[ -d $1 && ! -L $1 ]] && assert_mount "$1"; }

inventory() {
    local category=$1 name listing
    category_ok "$category" || return 20
    listing=$(find "$category" -mindepth 1 -maxdepth 1 -type f -printf '%f\n') || return 20
    while IFS= read -r name; do
        valid_name "$name" && printf '%s\n' "$name"
    done <<< "$listing"
    return 0
}

validate_archive() {
    local file=$1 listing member
    listing=$(mktemp "$STATE_DIR/archive-list.XXXXXX") || return 1
    # Read the entire compressed stream and tar structure; do not stop at first match.
    if ! gzip -t -- "$file" || ! tar -tzf "$file" > "$listing"; then
        rm -f -- "$listing"; return 1
    fi
    if grep -Eq '^/?(\./)?opt/kcserver/kcserver\.jar\.before-' "$listing"; then
        rm -f -- "$listing"; return 1
    fi
    for member in "${REQUIRED_MEMBERS[@]}"; do
        if ! grep -Fxq -- "$member" "$listing"; then rm -f -- "$listing"; return 1; fi
    done
    rm -f -- "$listing"
    VALIDATION_RESULT=OK
}

retention() {
    local category=$1 keep=$2 dry=${3:-false} name excess listing count=0
    local -a archives=()
    category_ok "$category" || return 20
    listing=$(inventory "$category") || return 20
    mapfile -t archives < <(printf '%s\n' "$listing" | sed '/^$/d' | sort)
    excess=$((${#archives[@]} - keep))
    for name in "${archives[@]}"; do
        if ((excess > 0 && count < MAX_DELETE_PER_RUN)); then
            log "DELETE${dry:+ plan=$dry}: $category/$name"
            if [[ $dry == false ]]; then
                category_ok "$category" || return 20
                assert_mount "$category/$name" || return 20
                [[ -f $category/$name && ! -L $category/$name ]] || return 1
                rm -- "$category/$name" || return 1
                DELETED+="$category/$name; "
            fi
            count=$((count + 1)); excess=$((excess - 1))
        else
            [[ $dry != true ]] || log "KEEP: $category/$name"
        fi
    done
    ((excess <= 0)) || log "Historical excess: $excess; gradual expiry on subsequent successful runs"
}

read_last_success() {
    LAST_SUCCESS=0
    if [[ -f $STATE_DIR/$CATEGORY.status && ! -L $STATE_DIR/$CATEGORY.status ]]; then
        LAST_SUCCESS=$(awk -F '\t' '$1=="last_success" {print $2}' "$STATE_DIR/$CATEGORY.status")
        [[ $LAST_SUCCESS =~ ^[0-9]+$ ]] || LAST_SUCCESS=0
    fi
}

publish_status() {
    local rc=$1 state=$2 tmp metric now
    now=$(date +%s)
    tmp=$(mktemp "$STATE_DIR/$CATEGORY.status.XXXXXX") || return 1
    printf 'last_attempt\t%s\nlast_success\t%s\nstatus\t%s\narchive\t%s\nbytes\t%s\nduration\t%s\nexit_code\t%s\nreason\t%s\n' \
        "$START" "$LAST_SUCCESS" "$state" "$ARCHIVE" "$BYTES" "$((now-START))" "$rc" "$REASON" > "$tmp"
    mv -fT -- "$tmp" "$STATE_DIR/$CATEGORY.status"
    metric=$(mktemp "$METRICS_DIR/.kc_backup_$CATEGORY.XXXXXX") || return 1
    printf 'kc_backup_last_attempt_seconds{category="%s"} %s\nkc_backup_last_success_seconds{category="%s"} %s\nkc_backup_in_progress{category="%s"} %s\nkc_backup_last_exit_code{category="%s"} %s\nkc_backup_archive_bytes{category="%s"} %s\nkc_backup_warning{category="%s"} %s\n' \
        "$CATEGORY" "$START" "$CATEGORY" "$LAST_SUCCESS" "$CATEGORY" "$IN_PROGRESS" "$CATEGORY" "$rc" "$CATEGORY" "$BYTES" "$CATEGORY" "$WARNING_FLAG" > "$metric"
    chmod 644 "$metric"
    mv -fT -- "$metric" "$METRICS_DIR/kc_backup_$CATEGORY.prom"
}

send_report() {
    local rc=$1 result=$2
    {
        printf 'From: %s\nTo: %s\nSubject: [BACKUP %s] kcserver-prod - %s\nContent-Type: text/plain; charset=UTF-8\n\n' "$MAIL_FROM" "$MAIL_TO" "$result" "$CATEGORY"
        printf 'Hostname: %s\nCategory: %s\nResult: %s\nDate: %s\nExit code: %s\nDuration: %ss\nArchive: %s\nBytes: %s\nNFS: %s\nValidation: %s\n' \
            "$(hostname)" "$CATEGORY" "$result" "$(date --iso-8601=seconds)" "$rc" "$(($(date +%s)-START))" "$ARCHIVE" "$BYTES" "$NFS_RESULT" "$VALIDATION_RESULT"
        printf 'Counts (daily/weekly/monthly): %s\nFree KiB: %s\nPromotion: %s\nDeleted: %s\nWarnings: %s\nError: %s\nLog: %s/kcserver-%s.log\n' "$COUNTS" "$FREE_KIB" "$METHOD" "$DELETED" "$WARNINGS" "$REASON" "$LOG_DIR" "$CATEGORY"
    } | timeout --kill-after=5 "$MAIL_TIMEOUT_SECONDS" /usr/sbin/sendmail -f "$MAIL_FROM" -oi -t
}

finish() {
    local rc=$? result=OK
    trap - EXIT ERR INT TERM
    set +e
    IN_PROGRESS=0
    if ((rc != 0)); then result=ERROR; [[ -n $REASON ]] || REASON="Operation failed (exit $rc); see step in local log"; fi
    [[ -z $WARNINGS || $result != OK ]] || result=WARNING
    [[ $result != WARNING ]] || WARNING_FLAG=1
    publish_status "$rc" "$result" || log 'ERROR: failed to publish local status'
    log "Result=$result exit=$rc archive=$ARCHIVE warnings=$WARNINGS reason=$REASON"
    if ! send_report "$rc" "$result"; then
        log 'WARNING: mail submission failed; backup result unchanged'
        WARNING_FLAG=1
        REASON+="; mail submission failed"
        publish_status "$rc" "$result" || true
    fi
    # Do not attempt NFS cleanup in an EXIT trap: it can block error reporting.
    # Incomplete archives are retained for diagnosis and never selected/rotated.
    exit "$rc"
}

daily() {
    local path
    local -a paths=()
    for path in "${BACKUP_PATHS[@]}"; do
        [[ -e $path && ! -L $path ]] || die "Missing or symlinked backup source: $path" 21
        paths+=("${path#/}")
    done
    for path in "${REQUIRED_MEMBERS[@]}"; do
        [[ -f /$path && ! -L /$path ]] || die "Missing required regular file: /$path" 21
    done
    ARCHIVE="kcserver_$(date +%Y%m%d_%H%M).tar.gz"
    [[ ! -e daily/$ARCHIVE && ! -L daily/$ARCHIVE && ! -e daily/$ARCHIVE.incomplete && ! -L daily/$ARCHIVE.incomplete ]] || die 'Archive timestamp collision; retry next minute' 22
    assert_mount daily || die 'NFS check failed before archive creation' 20
    log "Creating daily/$ARCHIVE.incomplete"
    # GNU tar gets relative members via -C /; exclude before-* at all depths.
    tar --create --gzip --file="daily/$ARCHIVE.incomplete" --exclude='opt/kcserver/kcserver.jar.before-*' -C / -- "${paths[@]}" || die 'tar failed; no publication or retention' 23
    log 'Validating complete archive'
    validate_archive "daily/$ARCHIVE.incomplete" || die 'Archive validation failed' 24
    assert_mount daily || die 'NFS check failed before publication' 20
    mv -nT -- "daily/$ARCHIVE.incomplete" "daily/$ARCHIVE"
    [[ ! -e daily/$ARCHIVE.incomplete ]] || die 'Archive publication collision' 22
    METHOD=created
}

promote() {
    local latest stamp day epoch now existing source target candidate candidate_day
    category_ok daily || die 'Invalid Daily directory' 20
    latest=$(inventory daily | sort | tail -1)
    [[ -n $latest ]] || die 'No completed Daily archive' 25
    stamp=${latest#kcserver_}; day=${stamp:0:8}
    epoch=$(date -d "${day:0:4}-${day:4:2}-${day:6:2} ${stamp:9:2}:${stamp:11:2}:00" +%s) || die 'Invalid Daily timestamp' 25
    now=$(date +%s)
    [[ $day == "$(date +%Y%m%d)" ]] && ((now >= epoch && now-epoch <= DAILY_MAX_AGE_SECONDS)) || die 'Daily is stale or future-dated' 25
    # Revalidate sources, including legacy archives: never trust filename alone.
    validate_archive "daily/$latest" || die 'Daily validation failed' 24
    if [[ $CATEGORY == monthly ]]; then
        existing=$(inventory monthly | sort | awk -v prefix="kcserver_${day:0:6}" 'index($0,prefix)==1 {print; exit}')
    else
        existing=
        while IFS= read -r candidate; do
            candidate_day=${candidate#kcserver_}; candidate_day=${candidate_day:0:8}
            if [[ $(date -d "${candidate_day:0:4}-${candidate_day:4:2}-${candidate_day:6:2}" +%G-%V) == "$(date +%G-%V)" ]]; then
                existing=$candidate; break
            fi
        done < <(inventory weekly | sort)
    fi
    if [[ -n $existing ]]; then
        validate_archive "$CATEGORY/$existing" || die 'Existing period archive is invalid; refusing replacement' 24
        ARCHIVE=$existing; METHOD=existing; log 'Period already published; idempotent no-op'; return
    fi
    ARCHIVE=$latest; source="daily/$latest"; target="$CATEGORY/$latest"
    [[ ! -e $target && ! -L $target && ! -e $target.incomplete && ! -L $target.incomplete ]] || die 'Promotion target collision' 22
    assert_mount "$CATEGORY" || die 'NFS check failed before promotion' 20
    if ln -- "$source" "$target"; then
        [[ $(stat -c %d:%i "$source") == "$(stat -c %d:%i "$target")" && $(stat -c %h "$target") -ge 2 ]] || die 'Hardlink verification failed' 26
        METHOD=hardlink
    else
        warn 'Hardlink unavailable; using validated temporary copy'
        cp --no-clobber -- "$source" "$target.incomplete" || die 'Fallback copy failed' 26
        validate_archive "$target.incomplete" && cmp -s -- "$source" "$target.incomplete" || die 'Fallback copy verification failed' 24
        assert_mount "$CATEGORY" || die 'NFS check failed before copy publication' 20
        mv -nT -- "$target.incomplete" "$target"
        [[ ! -e $target.incomplete ]] || die 'Copy publication collision' 22
        METHOD=copy
    fi
}

inspect() {
    local cat keep path
    enter_backup || die 'Expected NFS mount not available' 20
    check_space || die 'Insufficient space/inodes or df failed' 20
    log "NFS=$NFS_RESULT free_KiB=$FREE_KIB (write access not probed in read-only mode)"
    for path in "${BACKUP_PATHS[@]}"; do
        log "SOURCE $path"
        [[ -e $path && ! -L $path ]] || return 21
        if [[ $MODE == --dry-run ]]; then
            find "$path" -path '/opt/kcserver/kcserver.jar.before-*' -prune -o -print || return 21
        fi
    done
    log 'EXCLUDE opt/kcserver/kcserver.jar.before-*; current JAR remains included'
    for cat in daily weekly monthly; do
        category_ok "$cat" || return 20
        keep=KEEP_${cat^^}
        if [[ $MODE == --dry-run ]]; then retention "$cat" "${!keep}" true; else inventory "$cat" | sort; fi
    done
}

main() {
    CATEGORY=$1; shift
    MODE=${1:-run}
    (($# <= 1)) || { echo 'Too many arguments' >&2; return 2; }
    if [[ $MODE == --help ]]; then
        echo 'Usage: kcserver-{backup,weekly,monthly}.sh [--help|--check|--dry-run]'
        echo 'Check/dry-run are read-only; dry-run shows current retention, not a future archive.'
        return
    fi
    [[ $MODE == run || $MODE == --check || $MODE == --dry-run ]] || return 2
    load_config && validate_config || { echo 'Invalid/missing root-owned configuration' >&2; return 2; }
    NFS_RESULT=not-checked; VALIDATION_RESULT=not-checked; FREE_KIB=unknown
    REASON=; WARNINGS=; DELETED=; ARCHIVE=; BYTES=0; METHOD=none; COUNTS=unknown
    [[ $MODE == run ]] || { inspect; return; }
    [[ $EUID == 0 ]] || return 2
    mkdir -p -- "$LOG_DIR" "$STATE_DIR" "$METRICS_DIR"
    chmod 700 "$LOG_DIR" "$STATE_DIR"
    chmod 755 "${METRICS_DIR%/*}" "$METRICS_DIR"
    exec >> "$LOG_DIR/kcserver-$CATEGORY.log" 2>&1
    # Acquire before installing EXIT trap: a concurrent rejected run must never
    # overwrite the active owner's status/metrics. Cron logs the conflict.
    START=$(date +%s)
    exec 9>"$BACKUP_LOCK"
    if ! flock -w "$LOCK_WAIT_SECONDS" 9; then
        REASON='Lock conflict; active run owns status'
        log "$REASON"
        send_report 75 ERROR || log 'WARNING: conflict mail submission failed'
        return 75
    fi
    START=$(date +%s); IN_PROGRESS=1; WARNING_FLAG=0
    read_last_success
    trap finish EXIT
    trap 'REASON="Interrupted"; exit 130' INT
    trap 'REASON="Terminated"; exit 143' TERM
    publish_status 0 running
    log 'Acquiring shared deployment lock'
    exec 8>"$DEPLOY_LOCK"
    flock -s -w "$LOCK_WAIT_SECONDS" 8 || die 'Deployment lock timeout' 75
    enter_backup || die 'Expected NFS mount not available' 20
    check_space || die 'Insufficient space/inodes or df failed' 20
    local cat keep probe
    for cat in daily weekly monthly; do category_ok "$cat" || die "Missing or unsafe category: $cat" 20; done
    assert_mount . || die 'NFS check failed before write probe' 20
    probe=$(mktemp .write-probe.XXXXXX) || die 'NFS write probe failed' 20
    rm -- "$probe"
    if [[ $CATEGORY == daily ]]; then daily; else promote; fi
    BYTES=$(stat -c %s "$CATEGORY/$ARCHIVE")
    LAST_SUCCESS=$(date +%s)
    keep=KEEP_${CATEGORY^^}
    retention "$CATEGORY" "${!keep}" false || warn 'Retention failed; valid archive retained'
    COUNTS="$(inventory daily | wc -l)/$(inventory weekly | wc -l)/$(inventory monthly | wc -l)"
    check_space || warn 'Low free space after backup'
}
