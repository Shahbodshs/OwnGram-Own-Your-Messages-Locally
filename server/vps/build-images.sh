#!/usr/bin/env bash
set -euo pipefail
bundle=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
destination=${1:-"$bundle/offline/vps"}
mkdir -p -- "$destination"
destination=$(cd -- "$destination" && pwd -P)
[[ $(docker info --format '{{.OSType}}/{{.Architecture}}') =~ ^linux/(x86_64|amd64)$ ]] || {
    echo "Use a running amd64 Linux Docker Engine." >&2; exit 1;
}
build=$(mktemp -d)
archive=$(mktemp "$destination/.images.XXXXXXXX")
trap 'rm -f -- "$archive"; rm -rf -- "$build"' EXIT
pin=8adf26bc071159c12a62c22ad49625a73e922e79
git -C "$build" init -q
git -C "$build" fetch --depth 1 https://github.com/teamgram/teamgram-server.git "$pin"
git -C "$build" checkout -q --detach FETCH_HEAD
[[ $(git -C "$build" rev-parse HEAD) == "$pin" ]]
rm -rf -- "$build/.git"
python3 "$bundle/vps/prepare-source.py" "$bundle" "$build"

sql="$build/teamgramd/deploy/sql"
platform=linux/amd64
docker build --platform "$platform" --build-arg "FG_GOPROXY=${FG_GOPROXY:-https://proxy.golang.org|direct}" -t friendsgram/teamgram:8adf26b-vps1 "$build"
docker build --platform "$platform" -t friendsgram/mysql:8.0-local1 "$sql"
if [[ -n ${FG_MINIO_BINARIES:-} ]]; then
    binaries=$(realpath -- "$FG_MINIO_BINARIES")
    (cd "$binaries" && sha256sum -c --strict SHA256SUMS)
    for binary in minio mc; do
        [[ -f "$binaries/$binary" && ! -L "$binaries/$binary" ]]
        grep -Eq "^[0-9a-f]{64} [ *](\./)?$binary$" "$binaries/SHA256SUMS"
    done
    install -m 0755 "$binaries/minio" "$binaries/mc" "$sql/"
    curl -fsSL https://raw.githubusercontent.com/minio/minio/RELEASE.2025-09-07T16-13-09Z/LICENSE -o "$sql/minio-LICENSE"
    curl -fsSL https://raw.githubusercontent.com/minio/mc/RELEASE.2025-08-13T08-35-41Z/LICENSE -o "$sql/mc-LICENSE"
    docker build --platform "$platform" --target server -f "$bundle/media-binaries.Dockerfile" -t friendsgram/minio:2025-09-07 "$sql"
    docker build --platform "$platform" --target client -f "$bundle/media-binaries.Dockerfile" -t friendsgram/mc:2025-08-13 "$sql"
else
    docker build --platform "$platform" --target server -f "$bundle/media.Dockerfile" -t friendsgram/minio:2025-09-07 "$sql"
    docker build --platform "$platform" --target client -f "$bundle/media.Dockerfile" -t friendsgram/mc:2025-08-13 "$sql"
fi

base_images=(redis:7.4-alpine quay.io/coreos/etcd:v3.5.11 apache/kafka:3.9.0)
for image in "${base_images[@]}"; do docker pull --platform "$platform" "$image"; done
images=(friendsgram/teamgram:8adf26b-vps1 friendsgram/mysql:8.0-local1 friendsgram/minio:2025-09-07 friendsgram/mc:2025-08-13 "${base_images[@]}")
docker image save "${images[@]}" | gzip -1 > "$archive"
gzip -t "$archive"
mv -T -- "$archive" "$destination/images.tar.gz"
chmod 0644 "$destination/images.tar.gz"
(cd "$destination" && sha256sum images.tar.gz > images.tar.gz.sha256)
docker image inspect --format '{{join .RepoTags ","}} {{.Id}} {{.Os}}/{{.Architecture}}' "${images[@]}" > "$destination/images.ids.txt"
printf 'Image bundle prepared in %s\n' "$destination"
