#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
target=${KC_DEPLOY_SSH_TARGET:-root@192.168.100.32}
[[ $target =~ ^[a-zA-Z0-9_.@:-]+$ && $target != -* ]] || exit 2
echo 'Building backend...'
./mvnw clean package -DskipTests
jar=
count=0
while IFS= read -r candidate; do jar=$candidate; count=$((count+1)); done < <(find target -maxdepth 1 -type f -name 'kcserver-*.jar' ! -name '*-original.jar')
[[ $count == 1 ]] || { echo 'Expected exactly one backend JAR' >&2; exit 2; }
checksum=$(shasum -a 256 "$jar" | cut -d' ' -f1)
# Unique root-only staging directory prevents concurrent uploads overwriting one another.
upload=$(ssh "$target" 'umask 077; mktemp -d /var/tmp/kcserver-upload.XXXXXXXXXX')
[[ $upload =~ ^/var/tmp/kcserver-upload\.[a-zA-Z0-9]+$ ]] || exit 2
scp "$jar" "$target:$upload/kcserver.jar"
ssh "$target" "/opt/kc-backup/kc-deploy-receive.sh '$upload/kcserver.jar' '$checksum'"
echo 'Backend deployed, checked, and rollback retention applied.'
