#!/usr/bin/env bash
set -euo pipefail
mode=${1:-}
shift || true
. /etc/os-release
[[ $ID == ubuntu && $VERSION_CODENAME == noble && $(dpkg --print-architecture) == amd64 ]] || {
    echo "Use Ubuntu 24.04 Noble amd64." >&2; exit 1;
}
[[ $EUID == 0 ]] || { echo "Run with sudo or inside a root container." >&2; exit 1; }

packages=(docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin ca-certificates openssl python3 iproute2 util-linux git curl gzip tar coreutils)
check_conflicts() {
    local package state
    for package in docker.io docker-compose docker-compose-v2 podman-docker containerd runc; do
        state=$(dpkg-query -W -f='${db:Status-Status}' "$package" 2>/dev/null || true)
        if [[ $state == installed ]]; then
            printf 'Remove or migrate the conflicting package %s before installing Docker Engine.\n' "$package" >&2
            exit 1
        fi
    done
}

repository() {
    apt-get update
    apt-get install -y --no-install-recommends ca-certificates curl
    install -m 0755 -d /etc/apt/keyrings
    curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
    chmod a+r /etc/apt/keyrings/docker.asc
    cat >/etc/apt/sources.list.d/docker.sources <<'APT'
Types: deb
URIs: https://download.docker.com/linux/ubuntu
Suites: noble
Components: stable
Architectures: amd64
Signed-By: /etc/apt/keyrings/docker.asc
APT
    apt-get update
}

case "$mode" in
    online)
        check_conflicts
        repository
        apt-get install -y --no-install-recommends "${packages[@]}"
        systemctl enable --now docker
        ;;
    stage)
        [[ $# == 1 ]] || { echo "Specify an empty package output directory." >&2; exit 2; }
        mkdir -p -- "$1"
        destination=$(cd -- "$1" && pwd -P)
        (
            cd "$destination"
            shopt -s nullglob dotglob
            entries=(*)
            (( ${#entries[@]} == 0 )) || { echo "The package output directory must be empty." >&2; exit 1; }
        )
        scratch=$(mktemp -d)
        trap 'rm -rf -- "$scratch"' EXIT
        # Resolve as if the destination has none of these packages installed.
        : > "$scratch/initial-status"
        repository
        apt-get -o "Dir::State::status=$scratch/initial-status" -o "Dir::Cache::archives=$scratch" --download-only --no-install-recommends \
            install -y "${packages[@]}"
        cp -- "$scratch"/*.deb "$destination/"
        (
            cd "$destination"
            sha256sum -- ./*.deb > SHA256SUMS
        )
        ;;
    offline)
        check_conflicts
        [[ $# == 1 ]] || { echo "Specify the staged package directory." >&2; exit 2; }
        cd -- "$1"
        archives=()
        while read -r digest package; do
            if [[ ! $digest =~ ^[0-9a-f]{64}$ || ! $package =~ ^\./[[:alnum:]_.+%~:-]+\.deb$ ||
                  ! -f $package || -L $package ]]; then
                echo "Unexpected entry in the package manifest." >&2
                exit 1
            fi
            archives+=("$package")
        done < SHA256SUMS
        (( ${#archives[@]} ))
        sha256sum -c --strict SHA256SUMS
        apt-get --no-download --no-install-recommends install -y "${archives[@]}"
        systemctl enable --now docker
        ;;
    *)
        echo "Usage: docker-install.sh online | stage DIRECTORY | offline DIRECTORY" >&2
        exit 2
        ;;
esac
