#!/bin/bash
set -Eeuo pipefail
umask 077
[[ $EUID == 0 && $(hostname -s) == monitoring-prod ]] || { echo 'Run as root on monitoring-prod'; exit 2; }
source_dir=$(cd "$(dirname "$(readlink -f "$0")")" && pwd)
# Check the secret without printing any part of it.
python3 - <<'SECRET'
from pathlib import Path
import stat
p=Path('/root/manitu-smtp-password')
s=p.lstat()
assert stat.S_ISREG(s.st_mode) and s.st_uid==0 and stat.S_IMODE(s.st_mode)==0o600, 'Password must be a root-owned regular file with mode 0600'
v=p.read_bytes().rstrip(b'\r\n')
assert v and b'\n' not in v and b'\r' not in v and b'\x00' not in v, 'Expected one nonempty password line'
print('PASS: protected password file present; no contents displayed')
SECRET
cd /opt/monitoring
[[ $(sha256sum prometheus.yml | cut -d' ' -f1) == 080ca03d0dbc9511591c60660b0272cbd4896bb26e93f8f24dfbbb993c9c76c8 ]] || { echo 'Prometheus config changed; abort'; exit 2; }
[[ $(sha256sum docker-compose.yml | cut -d' ' -f1) == 130babfff27960c677eb8a4611629f91fec6859cbec15f01ec2d0b5db38e195a ]] || { echo 'Compose config changed; abort'; exit 2; }
[[ ! -e alertmanager && ! -L alertmanager ]] || { echo 'Existing alertmanager directory; abort for manual review'; exit 2; }
if docker container inspect alertmanager >/dev/null 2>&1; then echo 'Existing Alertmanager container; abort'; exit 2; fi
docker compose version >/dev/null
snapshot=$(mktemp -d /var/backups/kc-alertmanager-$(date +%Y%m%d-%H%M%S).XXXXXX)
tar -czf "$snapshot/originals.tar.gz" prometheus.yml docker-compose.yml
mkdir -p "$snapshot/stage/alertmanager" "$snapshot/stage/rules"
cp -- "$source_dir/prometheus.proposed.yml" "$snapshot/stage/prometheus.yml"
cp -- "$source_dir/docker-compose.proposed.yml" "$snapshot/stage/docker-compose.yml"
cp -- "$source_dir/alertmanager.yml" "$snapshot/stage/alertmanager/alertmanager.yml"
cp -- "$source_dir/test-mail.py" "$snapshot/test-mail.py"
cp -- rules/*.yml "$snapshot/stage/rules/"
docker compose -f "$snapshot/stage/docker-compose.yml" config --quiet
am_image=prom/alertmanager:v0.35.1
docker pull "$am_image"
docker image inspect "$am_image" --format '{{json .RepoDigests}}' > "$snapshot/alertmanager-image-digests.json"
# Pin the installed configuration to the downloaded digest, not a mutable tag.
am_digest=$(docker image inspect "$am_image" --format '{{index .RepoDigests 0}}')
[[ $am_digest == prom/alertmanager@sha256:* || $am_digest == docker.io/prom/alertmanager@sha256:* ]] || { echo 'Unexpected image digest'; exit 2; }
python3 - "$snapshot/stage/docker-compose.yml" "$am_digest" <<'PIN'
from pathlib import Path
import sys
p=Path(sys.argv[1]); s=p.read_text()
assert s.count('prom/alertmanager:v0.35.1')==1
p.write_text(s.replace('prom/alertmanager:v0.35.1',sys.argv[2]))
PIN
am_uid=$(docker run --rm --network none --read-only --entrypoint /bin/id "$am_digest" -u)
am_gid=$(docker run --rm --network none --read-only --entrypoint /bin/id "$am_digest" -g)
[[ $am_uid =~ ^[0-9]+$ && $am_gid =~ ^[0-9]+$ && $am_uid != 0 ]]
# Validation has no network access and uses only a dummy password file.
printf 'validation-placeholder' > "$snapshot/stage/alertmanager/smtp_password"
docker run --rm --user 0:0 --network none --read-only --entrypoint /bin/amtool -v "$snapshot/stage/alertmanager:/etc/alertmanager:ro" "$am_digest" check-config /etc/alertmanager/alertmanager.yml
prom_image=$(docker inspect -f '{{.Image}}' prometheus)
docker run --rm --user 0:0 --network none --read-only --entrypoint /bin/promtool -v "$snapshot/stage:/etc/prometheus:ro" "$prom_image" check config /etc/prometheus/prometheus.yml
rollback() {
    rc=$?
    trap - ERR
    echo "Activation failed; restoring central configuration from $snapshot" >&2
    tar -xzf "$snapshot/originals.tar.gz" -C /opt/monitoring
    docker kill --signal=HUP prometheus || true
    docker rm -f alertmanager >/dev/null 2>&1 || true
    echo 'Protected Alertmanager directory and data volume retained for diagnosis; no credentials printed.' >&2
    exit "$rc"
}
trap rollback ERR
install -d -o root -g "$am_gid" -m 750 /opt/monitoring/alertmanager
install -o root -g "$am_gid" -m 640 "$snapshot/stage/alertmanager/alertmanager.yml" /opt/monitoring/alertmanager/alertmanager.yml
python3 - <<'COPYSECRET'
from pathlib import Path
p=Path('/opt/monitoring/alertmanager/smtp_password')
p.write_bytes(Path('/root/manitu-smtp-password').read_bytes().rstrip(b'\r\n'))
p.chmod(0o600)
COPYSECRET
chown root:"$am_gid" /opt/monitoring/alertmanager/smtp_password
chmod 640 /opt/monitoring/alertmanager/smtp_password
cat "$snapshot/stage/docker-compose.yml" > docker-compose.yml
docker compose up -d --no-deps --pull never alertmanager
ready=false
for ((attempt=0;attempt<30;attempt++)); do
    if curl -fsS --max-time 2 http://127.0.0.1:9093/-/ready >/dev/null; then ready=true; break; fi
    sleep 1
done
[[ $ready == true ]]
# Existing Prometheus bind mount keeps its inode; HUP reloads without restart.
cat "$snapshot/stage/prometheus.yml" > prometheus.yml
docker kill --signal=HUP prometheus >/dev/null
python3 - <<'VERIFY'
import json,time,urllib.request
for attempt in range(20):
    with urllib.request.urlopen('http://127.0.0.1:9090/api/v1/alertmanagers',timeout=5) as r: data=json.load(r)
    if any('alertmanager:9093' in a['url'] for a in data['data']['activeAlertmanagers']):
        print('PASS: Prometheus has an active Alertmanager target'); break
    time.sleep(1)
else: raise RuntimeError('Prometheus did not load Alertmanager target')
VERIFY
python3 "$snapshot/test-mail.py"
trap - ERR
printf '%s\n' "$snapshot" > /var/backups/kc-alertmanager-last-snapshot
printf 'Activation successful. Rollback snapshot: %s\n' "$snapshot"
echo 'Verify mail: [KC BACKUP FIRING] KCBackupMailTest (a recovery mail may follow).'
