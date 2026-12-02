#!/bin/bash
# Activation only after explicit user approval; never called by tests.
set -Eeuo pipefail
umask 077
[[ ${1:-} == --apply ]] || { echo 'Usage: install-kc.sh --apply (production activation; requires explicit approval)'; exit 2; }
[[ $EUID == 0 && $(hostname -s) == kcserver-prod ]] || exit 2
cd "$(dirname "$(readlink -f "$0")")"
package=$PWD
for path in /etc/kc-backup.conf /etc/kc-deployment.conf /etc/cron.d/kc-backup; do
    [[ ! -e $path && ! -L $path ]] || { echo "Already configured: $path; use reviewed manual upgrade" >&2; exit 2; }
done
find backup deployment monitoring -name '*.sh' -exec bash -n {} \;
exec 9>/run/lock/kcserver-backup.lock
flock -n 9 || { echo 'Backup running; aborting' >&2; exit 75; }
exec 8>/run/lock/kcserver-deploy.lock
flock -n 8 || { echo 'Deployment running; aborting' >&2; exit 75; }
# Original jobs do not lock: refuse if one is active.
if pgrep -f '(^|[ /])kcserver-(backup|weekly|monthly)\.sh([[:space:]]|$)' >/dev/null; then
    echo 'Legacy backup process running; aborting' >&2; exit 75
fi
cd /mnt/mybook8tb
[[ $(findmnt -rn -T . -t nfs,nfs4 -o SOURCE) == 192.168.100.2:/mnt/mybook8tb/KC_Backup ]]
[[ $(stat -f -c %T .) == nfs ]]
cd configs/kcserver-prod
for cat in daily weekly monthly; do [[ -d $cat && ! -L $cat ]]; done
# Capture originals before disabling cron. No backup archives are modified.
snapshot=$(mktemp -d /var/backups/kc-retention-$(date +%Y%m%d-%H%M%S).XXXXXX)
crontab -l > "$snapshot/root.crontab"
existing=()
for path in opt/kc-backup etc/kc-backup.conf etc/kc-deployment.conf etc/cron.d/kc-backup etc/logrotate.d/kc-backup; do
    if [[ -e /$path ]]; then existing+=("$path"); printf '%s\n' "$path" >> "$snapshot/existed.list"; fi
done
tar -czf "$snapshot/originals.tar.gz" -C / -- "${existing[@]}"
for cat in daily weekly monthly; do stat -c '%a %u %g %n' "$PWD/$cat" >> "$snapshot/category-modes.txt"; done
awk '!/^[^#].*\/opt\/kc-backup\/kcserver-(backup|weekly|monthly)\.sh([[:space:]]|$)/' "$snapshot/root.crontab" > "$snapshot/root.crontab.new"
trap 'rc=$?; echo "Installation interrupted (exit $rc); originals and crontab: $snapshot. Review INSTALLATION.md before restoring." >&2; exit "$rc"' ERR
crontab "$snapshot/root.crontab.new"
mkdir -p /opt/kc-backup /var/log/kc-backup /var/lib/kc-backup /var/lib/node_exporter/textfile_collector
chmod 700 /var/log/kc-backup /var/lib/kc-backup
chmod 755 /var/lib/node_exporter /var/lib/node_exporter/textfile_collector
for cat in daily weekly monthly; do chmod 700 "$PWD/$cat"; done
for file in kcserver-backup.sh kcserver-weekly.sh kcserver-monthly.sh kc-backup-lib.sh; do
    install -o root -g root -m 700 "$package/backup/$file" "/opt/kc-backup/$file"
done
for file in kc-deploy-retention.sh kc-deploy-receive.sh; do
    install -o root -g root -m 700 "$package/deployment/$file" "/opt/kc-backup/$file"
done
install -o root -g root -m 700 "$package/monitoring/kc-backup-watchdog.sh" /opt/kc-backup/kc-backup-watchdog.sh
install -o root -g root -m 600 "$package/backup/kc-backup.conf" /etc/kc-backup.conf
install -o root -g root -m 600 "$package/deployment/kc-deployment.conf" /etc/kc-deployment.conf
install -o root -g root -m 644 "$package/backup/README.md" /opt/kc-backup/README.md
install -o root -g root -m 644 "$package/monitoring/kc-backup.logrotate" /etc/logrotate.d/kc-backup
# Install active cron last, after read-only acceptance. No backup started here.
install -o root -g root -m 600 "$package/monitoring/kc-backup.cron" "$snapshot/cron.new"
# Source path exists for checks, but all cron lines are initially commented.
sed 's/^/# staged /' "$snapshot/cron.new" > /etc/cron.d/kc-backup
chmod 644 /etc/cron.d/kc-backup
/opt/kc-backup/kcserver-backup.sh --check > "$snapshot/check.log"
/opt/kc-backup/kcserver-backup.sh --dry-run > "$snapshot/dry-run.log"
install -o root -g root -m 644 "$snapshot/cron.new" /etc/cron.d/kc-backup
echo "Installed; original files: $snapshot. Run --check/--dry-run and follow INSTALLATION.md. No services restarted."
