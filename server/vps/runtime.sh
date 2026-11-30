#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
[[ "$(pwd -P)" == /opt/friendsgram ]] || { echo "Install the VPS kit in /opt/friendsgram." >&2; exit 2; }
[[ $EUID == 0 ]] || { echo "Run with sudo." >&2; exit 2; }
umask 077
install -d -m 0700 private private/maintenance private/accounts
exec 9>private/maintenance/lock
flock -n 9 || { echo "Another FriendsGram management command is running." >&2; exit 1; }
compose() { docker compose --env-file .env -f compose.yaml -f compose.vps.yaml "$@"; }
pending=private/maintenance/pending.json

case "${1:-}" in
    init)
        if [[ ! -e .env ]]; then
            temp=$(mktemp .env.XXXXXXXX)
            trap 'rm -f -- "$temp"' EXIT
            printf 'MYSQL_ROOT_PASSWORD=%s\nFG_MYSQL_PASSWORD=%s\nFG_MINIO_PASSWORD=%s\nFRIENDSGRAM_GATEWAY_PORT=10443\nFRIENDSGRAM_BIND_ADDRESS=0.0.0.0\n' \
                "$(openssl rand -hex 32)" "$(openssl rand -hex 32)" "$(openssl rand -hex 32)" > "$temp"
            mv -T -- "$temp" .env
        fi
        if [[ ! -f private/accounts/accounts.json ]]; then
            printf '{}\n' > private/accounts/accounts.json
        fi
        chmod 0600 .env private/accounts/accounts.json
        for file in private/server_pkcs1.key private/gnetway.yaml; do
            [[ ! -f $file ]] || chmod 0600 "$file"
        done
        if [[ ! -s private/server_pkcs1.key ]]; then
            [[ ! -e private/gnetway.yaml ]] || { echo "Restore the existing RSA identity first." >&2; exit 1; }
            openssl genrsa -traditional -out private/server_pkcs1.key 2048
        fi
        openssl rsa -in private/server_pkcs1.key -RSAPublicKey_out -out private/server-public.pem
        python3 vps/gateway.py private/server-public.pem vps/gateway.template.yaml private/gnetway.yaml
        chmod 0600 private/server_pkcs1.key private/gnetway.yaml
        chmod 0644 private/server-public.pem
        compose config -q
        ;;
    start)
        [[ ! -e $pending ]] || { echo "Run vps/storage.py resume first." >&2; exit 1; }
        for file in .env private/gnetway.yaml private/server_pkcs1.key private/accounts/accounts.json vps/entrypoint.sh; do
            [[ -s $file ]] || { echo "Missing $file." >&2; exit 1; }
        done
        compose config -q
        compose up -d --no-build --pull never --wait --wait-timeout 480
        ;;
    export-public-key)
        [[ $# == 2 && -s private/server-public.pem ]] || { echo "Usage: runtime.sh export-public-key /absolute/path.pem" >&2; exit 2; }
        target=$(realpath -m -- "$2")
        [[ "$target" == /* && ! -e $target && ! -L $target ]]
        (umask 022; set -o noclobber; cat private/server-public.pem > "$target")
        printf 'Public RSA key exported to %s\n' "$target"
        ;;
    backup-private-key)
        [[ $# == 2 && -s private/server_pkcs1.key ]] || exit 2
        target=$(realpath -m -- "$2")
        [[ "$target" == /* && ! -e "$target" && ! -L "$target" ]]
        (set -o noclobber; cat private/server_pkcs1.key > "$target")
        chmod 0600 "$target"
        (cd -- "$(dirname -- "$target")" && sha256sum -- "$(basename -- "$target")")
        ;;
    stop) compose stop ;;
    status) compose ps -a ;;
    logs) compose logs --tail 100 "${@:2}" ;;
    add-user)
        [[ $# == 2 && ! -e $pending ]] || { echo "Usage: runtime.sh add-user USERNAME (outside maintenance)." >&2; exit 2; }
        compose exec -T teamgram /app/bin/friendsgram-admin add-user "$2"
        ;;
    *)
        echo "Usage: runtime.sh {init|start|stop|status|export-public-key PATH|backup-private-key PATH|logs [SERVICE]|add-user USERNAME}" >&2
        exit 2
        ;;
esac
