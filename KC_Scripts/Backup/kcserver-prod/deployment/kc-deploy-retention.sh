#!/bin/bash
set -Eeuo pipefail
export LC_ALL=C
umask 077

deployment_config() {
    local conf=/etc/kc-deployment.conf name
    [[ -f $conf && ! -L $conf && $(stat -c %u "$conf") == 0 && $(stat -c %a "$conf") == 600 ]] || return 2
    source "$conf"
    [[ $KC_DEPLOY_KEEP_ROLLBACKS =~ ^[0-9]+$ ]] || return 2
    declare -p KC_DEPLOY_PROTECTED >/dev/null || return 2
    for name in "${KC_DEPLOY_PROTECTED[@]}"; do
        [[ $name =~ ^kcserver\.jar\.before-[0-9]{8}-[0-9]{6}$ ]] || return 2
    done
}

# Caller owns /run/lock/kcserver-deploy.lock throughout deployment + cleanup.
# Only kc-deploy-receive invokes apply after all health checks have passed.
cleanup_rollbacks() {
    local mode=$1 name pin protected listing count=0
    local -a candidates=()
    [[ $mode == apply || $mode == --dry-run ]] || return 2
    [[ -f kcserver.jar && ! -L kcserver.jar ]] || return 2
    listing=$(find . -maxdepth 1 -type f -printf '%f\n') || return 1
    mapfile -t candidates < <(printf '%s\n' "$listing" | sort -r)
    for name in "${candidates[@]}"; do
        [[ $name =~ ^kcserver\.jar\.before-[0-9]{8}-[0-9]{6}$ ]] || continue
        protected=false
        for pin in "${KC_DEPLOY_PROTECTED[@]}"; do [[ $name != "$pin" ]] || protected=true; done
        if [[ $protected == true ]]; then
            printf '%s PROTECTED %s\n' "$(date --iso-8601=seconds)" "$name"
        elif ((count < KC_DEPLOY_KEEP_ROLLBACKS)); then
            printf '%s KEEP %s\n' "$(date --iso-8601=seconds)" "$name"
            count=$((count+1))
        else
            printf '%s DELETE mode=%s %s\n' "$(date --iso-8601=seconds)" "$mode" "$name"
            [[ $mode != apply ]] || { [[ -f $name && ! -L $name ]] && rm -- "$name"; }
        fi
    done
}

if [[ ${BASH_SOURCE[0]} == "$0" ]]; then
    case ${1:-} in
        --help) echo 'Usage: kc-deploy-retention.sh --dry-run (read only). Apply only from successful deployment.'; exit 0;;
        --dry-run) deployment_config; exec 9>/run/lock/kcserver-deploy.lock; flock -s -w 60 9; cd /opt/kcserver; cleanup_rollbacks --dry-run;;
        *) exit 2;;
    esac
fi
