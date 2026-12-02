#!/bin/bash
set -Eeuo pipefail
umask 077
[[ $EUID == 0 && $(hostname -s) == monitoring-prod ]] || { echo 'Run as root on monitoring-prod'; exit 2; }
source_dir=$(cd "$(dirname "$(readlink -f "$0")")" && pwd)
# Copy reviewed input into a root-owned staging directory before using it.
snapshot=$(mktemp -d /var/backups/kc-prometheus-$(date +%Y%m%d-%H%M%S).XXXXXX)
mkdir "$snapshot/stage"
cp -- "$source_dir/prometheus.proposed.yml" "$snapshot/stage/prometheus.yml"
cp -- "$source_dir/docker-compose.proposed.yml" "$snapshot/stage/docker-compose.yml"
mkdir "$snapshot/stage/rules"
cp -- "$source_dir/kc-backup.yml" "$snapshot/stage/rules/kc-backup.yml"
cd /opt/monitoring
[[ $(sha256sum prometheus.yml | cut -d' ' -f1) == f2d7894c55dde4a95b0aa3ec94e27df61a10d76df1104888e36ddc007b1ba18f ]] || { echo 'Prometheus config changed; abort'; exit 2; }
[[ $(sha256sum docker-compose.yml | cut -d' ' -f1) == 2e0f4b8322cb1462b1ad7ec6afd22c02bb7251970bc313de73920e2153736b1d ]] || { echo 'Compose config changed; abort'; exit 2; }
[[ ! -e rules/kc-backup.yml && ! -L rules && ! -L rules/kc-backup.yml ]] || { echo 'Existing/symlinked rules; abort'; exit 2; }
docker compose version >/dev/null
image=$(docker inspect -f '{{.Image}}' prometheus)
image_ref=$(docker inspect -f '{{.Config.Image}}' prometheus)
[[ $(docker image inspect -f '{{.Id}}' "$image_ref") == "$image" ]] || { echo 'Local image tag differs from running image; abort to avoid upgrade'; exit 2; }
tar -czf "$snapshot/originals.tar.gz" prometheus.yml docker-compose.yml
docker inspect prometheus > "$snapshot/container-before.json"
chmod 755 "$snapshot/stage" "$snapshot/stage/rules"
chmod 644 "$snapshot/stage/prometheus.yml" "$snapshot/stage/rules/kc-backup.yml"
docker run --rm --network none --read-only --entrypoint /bin/promtool -v "$snapshot/stage:/etc/prometheus:ro" "$image" check config /etc/prometheus/prometheus.yml
docker compose -f "$snapshot/stage/docker-compose.yml" config --quiet
rollback() {
    rc=$?
    trap - ERR
    echo "Activation failed; restoring configuration from $snapshot" >&2
    tar -xzf "$snapshot/originals.tar.gz" -C /opt/monitoring
    rm -f -- /opt/monitoring/rules/kc-backup.yml
    docker compose up -d --no-deps --pull never prometheus || true
    exit "$rc"
}
trap rollback ERR
mkdir -p rules
chmod 755 rules
install -o root -g root -m 644 "$snapshot/stage/rules/kc-backup.yml" rules/kc-backup.yml
# Preserve existing file inode: configuration is already a bind mount.
cat "$snapshot/stage/prometheus.yml" > prometheus.yml
cat "$snapshot/stage/docker-compose.yml" > docker-compose.yml
docker compose up -d --no-deps --pull never prometheus
ready=false
for ((attempt=0;attempt<30;attempt++)); do
    if curl -fsS --max-time 2 http://127.0.0.1:9090/-/ready >/dev/null; then ready=true; break; fi
    sleep 1
done
[[ $ready == true ]]
curl -fsS --max-time 10 http://127.0.0.1:9090/api/v1/rules > "$snapshot/rules-after.json"
python3 - "$snapshot/rules-after.json" <<'CHECK'
import json,sys
r=json.load(open(sys.argv[1]))
groups=[g for g in r['data']['groups'] if g['name']=='kc-backup']
assert len(groups)==1 and len(groups[0]['rules'])==5, 'Expected five loaded KC backup rules'
print('PASS: all five KC backup alarm rules loaded')
CHECK
trap - ERR
printf '%s\n' "$snapshot" > /var/backups/kc-prometheus-last-snapshot
printf 'Activation successful. Rollback snapshot: %s\n' "$snapshot"
echo 'Central external notifications still require an Alertmanager/Grafana notification route; local KC backup mails and watchdog remain active.'
