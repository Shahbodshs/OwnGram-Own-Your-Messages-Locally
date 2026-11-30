# Offline deployment

Prepare on an internet-connected Ubuntu 24.04 amd64 machine with Docker installed and ample disk space. From the server folder run `sudo bash vps/docker-install.sh stage "$PWD/offline/debs"` and `sudo bash vps/build-images.sh "$PWD/offline/vps"`. Keep the checksum sidecars with the Docker packages and the seven-image archive.

To make a fresh portable initialization package, package a clean copy of the public server source plus only the staged `offline/debs` and `offline/vps` directories. Exclude `.env`, `private/`, Docker volumes, runtime logs, production exports and database dumps. Generate an outer checksum alongside the archive with `sha256sum friendsgram-init.tar.gz > friendsgram-init.tar.gz.sha256`. Do not include unreviewed Docker binaries or publish exported images before reviewing the corresponding-source obligations.

On a matching target, verify the outer checksum with `sha256sum -c friendsgram-init.tar.gz.sha256` and check free space with `df -h`. Extract the archive into a new empty directory. From that directory run `sudo bash vps/install.sh offline`. The installer copies the toolkit to `/opt/friendsgram`, checks the staged package and image checksums, installs Docker, imports the seven images, generates a fresh server identity, and starts the services. Stop if integrity verification fails. The offline preparation host must itself have Docker installed to build the seven images.

For a private migration, transfer `private/server_pkcs1.key` separately over an authenticated SSH connection using restrictive permissions. Install it before running initialization at the new host. This preserves the RSA identity only. Account, database and media migration require coordinated backups and restoration. Keep the original deployment and backups until the replacement has been independently verified.


Use `sudo bash vps/pack-offline.sh /var/tmp/friendsgram-init.tar.gz` to build the fresh archive from the staged inputs. The packer checks the input checksums and available space, writes an archive to a temporary path, and creates an outer checksum after verification. Download the archive and checksum with SCP. Verify the downloaded checksum before removing the two staging files.

To prepare the pinned Linux amd64 MinIO release binaries, run `bash vps/download-minio.sh /tmp/owngram-minio`. The script verifies SHA-256 digests published on the upstream GitHub release assets. Use `sudo env FG_MINIO_BINARIES=/path/to/verified-binaries bash vps/build-images.sh`. The build aborts on a mismatch.

To export an existing RSA identity by itself, run `sudo bash vps/runtime.sh backup-private-key /var/tmp/friendsgram-private.key`. Record the printed checksum, transfer privately, and compare the received digest. This creates an administrator-only file. Keep it out of the public archive. Remove the temporary copy only after verifying receipt.
