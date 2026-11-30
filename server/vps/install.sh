#!/usr/bin/env bash
set -euo pipefail
[[ $EUID == 0 ]] || { echo "Run with sudo." >&2; exit 2; }
source_dir=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
mode=${1:-online}
[[ $mode == online || $mode == offline ]] || { echo "Usage: sudo bash vps/install.sh online|offline" >&2; exit 2; }
target=/opt/friendsgram
if [[ $source_dir != "$target" && ( -e "$source_dir/.env" || -e "$source_dir/private" ) ]]; then
    echo "The source contains instance data. Use a clean initialization package." >&2
    exit 1
fi
if [[ -e $target && $(realpath -e -- "$target") != "$source_dir" ]]; then
    echo "/opt/friendsgram already exists. Refusing to overwrite it." >&2
    exit 1
fi
if [[ $source_dir != "$target" ]]; then
    mkdir -m 0755 -- "$target"
    cp -a -- "$source_dir/." "$target/"
fi
cd -- "$target"
if [[ $mode == online ]]; then
    bash vps/docker-install.sh online
    if [[ -n ${FG_MINIO_BINARIES:-} ]]; then
        FG_MINIO_BINARIES="$FG_MINIO_BINARIES" bash vps/build-images.sh
    else
        binaries=$(mktemp -d)
        trap 'rm -rf -- "$binaries"' EXIT
        bash vps/download-minio.sh "$binaries"
        FG_MINIO_BINARIES="$binaries" bash vps/build-images.sh
    fi
else
    bash vps/docker-install.sh offline "$target/offline/debs"
    (cd offline/vps && sha256sum -c --strict images.tar.gz.sha256)
    docker load -i offline/vps/images.tar.gz
fi
bash vps/runtime.sh init
bash vps/runtime.sh start
bash vps/runtime.sh status
printf 'Public RSA key: %s/private/server-public.pem\n' "$target"
