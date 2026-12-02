#!/bin/bash
set -Eeuo pipefail
export LC_ALL=C
umask 077
source /opt/kc-backup/kc-deploy-retention.sh
[[ $EUID == 0 && $# == 2 ]] || exit 2
upload=$1; expected=$2
[[ $upload =~ ^/var/tmp/kcserver-upload\.[a-zA-Z0-9]+/kcserver\.jar$ && $expected =~ ^[0-9a-f]{64}$ ]] || exit 2
dir=${upload%/*}
[[ -d $dir && ! -L $dir && $(stat -c %u:%a "$dir") == 0:700 && -f $upload && ! -L $upload && $(stat -c %u "$upload") == 0 ]] || exit 2
deployment_config
mkdir -p /var/log/kc-backup
chmod 700 /var/log/kc-backup
exec > >(tee -a /var/log/kc-backup/kcserver-deployment-retention.log) 2>&1
exec 9>/run/lock/kcserver-deploy.lock
flock -w 300 9 || exit 75
new=
trap 'rc=$?; if [[ $new == .kcserver-new.* && -f $new && ! -L $new ]]; then rm -- "$new" || true; fi; [[ $rc == 0 ]] || echo "Deployment failed: no automatic JAR cleanup or DB rollback"; exit "$rc"' EXIT
[[ $(sha256sum "$upload" | cut -d' ' -f1) == "$expected" ]] || exit 23
cd /opt/kcserver
[[ -f kcserver.jar && ! -L kcserver.jar ]] || exit 2
backup="kcserver.jar.before-$(date +%Y%m%d-%H%M%S)"
[[ ! -e $backup && ! -L $backup ]] || exit 22
cp -p -- kcserver.jar "$backup"
# Keep the previous JAR until successful startup. No automatic DB migration.
new=$(mktemp .kcserver-new.XXXXXX)
cp -- "$upload" "$new"
chown --reference=kcserver.jar "$new"
chmod --reference=kcserver.jar "$new"
[[ $(sha256sum "$new" | cut -d' ' -f1) == "$expected" ]] || exit 23
mv -T -- "$new" kcserver.jar
systemctl restart kcserver
pid=$(systemctl show kcserver -p MainPID --value)
[[ $pid =~ ^[1-9][0-9]*$ ]] || exit 1
ready=false
for ((attempt=0; attempt<60; attempt++)); do
    [[ $(systemctl show kcserver -p MainPID --value) == "$pid" ]] && systemctl is-active --quiet kcserver || break
    if curl --fail --silent --max-time 15 http://127.0.0.1:8090/v3/api-docs >/dev/null; then ready=true; break; fi
    sleep 2
done
[[ $ready == true ]] || exit 1
sleep 10
[[ $(systemctl show kcserver -p MainPID --value) == "$pid" ]]
systemctl is-active --quiet kcserver
curl --fail --silent --max-time 5 http://127.0.0.1:8090/v3/api-docs >/dev/null
sha256sum kcserver.jar
systemctl status kcserver --no-pager
echo 'All deployment checks passed; applying rollback retention'
cleanup_rollbacks apply
rm -- "$upload"
rmdir -- "$dir"
