# OwnGram

**Publication in progress.** The server toolkit and documentation are available here. The Android source and APK upload are pending. See Release checks for tested and untested features.

**Your server. Your conversations. Your control.**

OwnGram is an Android messaging client derived from Telegram Android. It connects to a self-hosted Teamgram Community server selected during setup. The server administrator issues usernames and passwords. Participants independently share one content key.

Private and group chats support encrypted text, photos, voice recordings and ordinary attachments. Profile photos and GIF animation bytes are stored in readable form on the server. GIF captions are encrypted. Round video messages stay disabled. Reactions and forwarding are outside this release.

## Start here

1. Read [Installation](INSTALLATION.md) for VPS setup and Android builds.
2. Use [Offline deployment](OFFLINE_DEPLOYMENT.md) to stage dependencies in advance.
3. Read [Server management](SERVER_MANAGEMENT.md) before deleting data.
4. See [Troubleshooting](TROUBLESHOOTING.md), [Security](SECURITY.md), [Licensing](THIRD_PARTY_NOTICES.md), [Contributing](CONTRIBUTING.md) and [Changelog](CHANGELOG.md).

Teamgram handles accounts, message routing and updates. MySQL stores structured data, Redis caches records, Kafka carries internal events, etcd supports service discovery, and MinIO stores media. The MinIO client prepares buckets. Clients connect to the gateway TCP port. Keep the internal service ports private.

Review [Release checks](RELEASE_CHECKS.md) before publishing or deploying this candidate.

## Server installation quick start

From the uploaded `server` directory on a fresh Ubuntu 24.04 amd64 VPS, run `sudo bash vps/install.sh online`. It installs under `/opt/friendsgram`, prepares images, initializes the server and starts it. The generated public RSA key is `/opt/friendsgram/private/server-public.pem`. Export a copy with `sudo bash /opt/friendsgram/vps/runtime.sh export-public-key /tmp/owngram-public.pem`. The separate `backup-private-key` command handles the private identity and its output must remain secret. Follow [Installation](INSTALLATION.md) for the full sequence.

## Project status

The Android protocol retains internal FriendsGram identifiers for compatibility. The public app uses a separate package ID and signing key. Initial setup requires your own server address, RSA public key, account and shared content key.

OwnGram has not undergone an independent security audit. Live public-server installation, offline restoration and physical-device tests are pending. The [preliminary encryption audit](ENCRYPTION_AUDIT.md) and [release checks](RELEASE_CHECKS.md) describe tested and untested areas. The included server toolkit is intended for Ubuntu 24.04 amd64.

## Android APK

The separately signed ARM64 release APK supports Android 6.0 and later. Review its build, signature and source distribution obligations before relying on it. Protected text, photos, voice and ordinary attachments use the shared content key. Profile pictures and GIF bytes are visible to the server. See [Security](SECURITY.md).
