#!/usr/bin/env bash
set -euo pipefail
if [[ -e /opt/friendsgram-maintenance/pending.json ]]; then
    echo "FriendsGram maintenance is pending. Run vps/storage.py resume on the host." >&2
    exit 1
fi
[[ ${FG_MYSQL_PASSWORD:-} =~ ^[0-9a-f]{64}$ && ${FG_MINIO_PASSWORD:-} =~ ^[0-9a-f]{64}$ ]]
umask 077
cd /app
for service in authsession biz media msg sync; do
    file="etc2/$service.yaml"
    grep -Eq 'DSN: teamgram:[^@]+@tcp\(mysql:3306\)/teamgram' "$file"
    sed -i -E "s#(DSN: teamgram:)[^@]+(@tcp\\(mysql:3306\\)/teamgram)#\\1${FG_MYSQL_PASSWORD}\\2#" "$file"
done
grep -Eq '^  SecretAccessKey: [a-z0-9]+$' etc2/dfs.yaml
sed -i -E "s#^  SecretAccessKey: [a-z0-9]+\$#  SecretAccessKey: ${FG_MINIO_PASSWORD}#" etc2/dfs.yaml
unset FG_MYSQL_PASSWORD FG_MINIO_PASSWORD

cd /app/bin
children=()
shutdown() {
    trap - EXIT TERM INT
    if (( ${#children[@]} )); then
        kill -TERM "${children[@]}" 2>/dev/null || true
        wait || true
    fi
}
trap shutdown EXIT
trap 'exit 143' TERM
trap 'exit 130' INT
for service in idgen status authsession dfs media biz msg sync bff session gnetway; do
    "./$service" "-f=../etc2/$service.yaml" &
    children+=("$!")
    if [[ $service == bff ]]; then sleep 5; else sleep 1; fi
done
wait -n "${children[@]}"
exit 1
