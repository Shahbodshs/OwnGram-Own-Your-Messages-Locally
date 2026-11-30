#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)
destination=$(realpath -m -- "${1:?Provide full output tar.gz path outside the checkout}")
[[ ! -e "$destination" && ! -e "$destination.sha256" ]]
case "$destination" in "$root/"*) echo "Choose an output outside the toolkit." >&2; exit 2;; esac
cd "$root"
(cd offline/debs && sha256sum -c --strict SHA256SUMS)
(cd offline/vps && sha256sum -c --strict images.tar.gz.sha256)
shopt -s nullglob
files=(LICENSE *.go compose.yaml compose.vps.yaml *.Dockerfile vps/*.sh vps/*.py vps/*.yaml
       offline/debs/*.deb offline/debs/SHA256SUMS offline/vps/images.tar.gz offline/vps/images.tar.gz.sha256)
for file in "${files[@]}"; do [[ -f "$file" && ! -L "$file" ]]; done
required=$(du -k -c -- "${files[@]}" | awk 'END {print $1}')
available=$(df -Pk -- "$(dirname -- "$destination")" | awk 'END {print $4}')
(( available > required + 102400 )) || { echo "Insufficient free disk space." >&2; exit 1; }
temp=$(mktemp "$(dirname -- "$destination")/.fg-package.XXXXXXXX")
trap 'rm -f -- "$temp"' EXIT
tar -czf "$temp" -- "${files[@]}"
gzip -t "$temp"
mv -T -- "$temp" "$destination"
(cd "$(dirname -- "$destination")" && sha256sum -- "$(basename -- "$destination")" > "$(basename -- "$destination").sha256")
