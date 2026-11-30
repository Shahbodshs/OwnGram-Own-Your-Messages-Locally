#!/usr/bin/env bash
set -euo pipefail
destination=${1:?Usage: bash vps/download-minio.sh EMPTY_DIRECTORY}
mkdir -p -- "$destination"
destination=$(cd -- "$destination" && pwd -P)
[[ -z $(ls -A -- "$destination") ]] || { echo "Destination must be empty." >&2; exit 1; }
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
curl --fail --location --retry 3 -o "$tmp/minio" 'https://github.com/minio/minio/releases/download/RELEASE.2025-09-07T16-13-09Z/minio.linux-amd64.RELEASE.2025-09-07T16-13-09Z'
curl --fail --location --retry 3 -o "$tmp/mc" 'https://github.com/minio/mc/releases/download/RELEASE.2025-08-13T08-35-41Z/mc.linux-amd64.RELEASE.2025-08-13T08-35-41Z'
cat > "$tmp/SHA256SUMS" <<'SUMS'
7c5bd8512c6e966455b1d198209358b2d191c77a83ab377c4073281065fb855f  minio
01f866e9c5f9b87c2b09116fa5d7c06695b106242d829a8bb32990c00312e891  mc
SUMS
(cd "$tmp" && sha256sum -c --strict SHA256SUMS)
install -m 0755 "$tmp/minio" "$tmp/mc" "$destination/"
install -m 0644 "$tmp/SHA256SUMS" "$destination/"
printf 'Verified MinIO binaries are in %s\n' "$destination"
