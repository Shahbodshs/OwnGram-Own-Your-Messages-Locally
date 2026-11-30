# OwnGram — Public Open-Source GitHub Release

> **Current availability** — The Android source is in `android/`, the VPS toolkit is in `server/`, and the signed ARM64 APK is available in [the OwnGram 13.2.2 prerelease](https://github.com/Shahbodshs/OwnGram-Own-Your-Messages-Locally/releases/tag/v13.2.2-owngram). Physical-device and live VPS testing remain pending. The encryption implementation has not undergone an independent security audit.

**OwnGram — Your server. Your conversations. Your control.**


## 1. Preserve my personal project

Create a separate project directory named `OwnGram-Public`.

Under no circumstances should you modify, delete or overwrite my existing personal project, APKs, source code, signing keys, server backups or deployment configurations.

All modifications must be made inside the new public project directory.

Use my existing local source code as the starting point. Do not unnecessarily download a fresh Telegram source code repository and lose the modifications already implemented.

## 2. Rebrand the application

Rename the public application to OwnGram.

Apply the branding consistently throughout:

- Application display name.
- Login screen.
- Settings.
- Application resources.
- APK filenames.
- GitHub repository structure.
- Documentation.
- Server toolkit.
- Installation instructions.

Use the tagline:

**Your server. Your conversations. Your control.**

Use a separate Android application ID and signing identity so the public application does not interfere with my personal FriendsGram installation.

If internal protocol identifiers, encrypted attachment formats or database identifiers retain the FriendsGram name, document this clearly. Do not blindly rename technical identifiers in a way that breaks compatibility.

## 3. Remove all personal information

Perform a comprehensive privacy and security inspection of the entire project.

Remove all personal or deployment-specific information, including:

- Existing and previous VPS IP addresses.
- Personal domains.
- Teamgram RSA public and private keys.
- Personal RSA fingerprints.
- SSH keys.
- Shared AES encryption keys.
- Usernames and passwords.
- Database and MinIO credentials.
- API credentials.
- Access tokens.
- Personal email addresses.
- Personal filesystem paths.
- Android signing keystores and passwords.
- Existing user accounts.
- Messages, pictures, voice recordings and attachments.
- Server logs.
- Database dumps.
- Personal deployment archives.
- Personal development-environment configurations.

Inspect source code, native libraries, resources, nested archives, configuration files and compiled binaries.

Do not simply hide sensitive files using `.gitignore`. Ensure they are physically absent from the public release.

Initialize a clean Git repository without including my previous development history.

Do not print discovered production secrets in your report.

## 4. Make OwnGram completely server-independent

The public Android APK must not contain my personal server address or RSA identity.

Every user must be able to configure:

- Server IP address or domain.
- Server port.
- RSA public key.
- Administrator-issued username.
- Administrator-issued password.
- Shared content-encryption key.

The RSA public key must be importable through a PEM file or manual entry where supported.

Requirements:

- Support standard PKCS#1 and SubjectPublicKeyInfo RSA public-key PEM formats.
- Validate the imported RSA key locally.
- Calculate the correct MTProto RSA fingerprint.
- Load the imported key into the actual native MTProto networking layer before authentication.
- Persist the configuration locally.
- Reject invalid and mismatched RSA keys.
- Allow users to correct incorrectly entered information before successful authentication.
- Force a fresh verified handshake when the RSA identity changes, even when the IP and port remain unchanged.
- Never automatically trust an unknown RSA key supplied by the server.
- Safely isolate previous sessions when switching servers.

Users must not need to recompile the APK to connect to their own independently deployed OwnGram server.

## 5. Preserve existing functionality

Preserve the functionality implemented in my latest personal Android version:

- Username and password authentication.
- Private conversations.
- Group conversations.
- Text messages.
- Pictures.
- Voice recordings.
- Ordinary file attachments.
- Profile pictures.
- Local GIF sending and animated playback.
- Configurable server addresses.
- Manual RSA public-key import.
- Operation without international internet access when the server remains reachable.

Keep round video messages disabled.

Do not introduce forwarding, message reactions, voice calls or video calls unless they are already supported and explicitly requested.

Do not introduce unnecessary backend modifications or redesign the application.

## 6. Preserve the encryption architecture

Preserve the existing application-level encryption implementation.

This includes:

- A randomly generated 256-bit shared content-encryption key.
- Google Tink cryptographic libraries.
- AES-GCM-HKDF Streaming AEAD where currently implemented.
- Android Keystore-protected local key storage.
- Encrypted private and group text messages.
- Encrypted chat pictures.
- Encrypted voice recordings.
- Encrypted ordinary attachments.
- Encrypted attachment filenames and protected metadata.
- Encrypted captions.
- Existing attachment-binding and authentication mechanisms.
- Fail-closed encryption behavior.
- No plaintext fallback for protected content.

The content-encryption key must never be embedded in the APK, transmitted to the server, written to logs or included in server deployment packages.

Every independent OwnGram network must use its own randomly generated content-encryption key.

### Intentional encryption exceptions

Preserve the latest application's intentional exceptions:

- Ordinary profile pictures are not application-level encrypted.
- GIF animation bytes may be sent unencrypted using Teamgram's standard GIF handling.
- GIF captions must retain text encryption.
- All ordinary protected chat content must remain encrypted.

Verify that the GIF and profile-picture exceptions cannot be used to bypass encryption for unrelated protected content.

## 7. Perform a comprehensive encryption security audit

Assume the VPS provider is potentially malicious and has unrestricted access to:

- Server memory.
- MySQL.
- MinIO.
- Redis.
- Kafka.
- etcd.
- Network traffic.
- Docker containers.
- Server logs.
- The server's RSA private key.
- MTProto session information.

Determine whether the VPS administrator could obtain the shared content-encryption key or decrypt protected conversations using information available on the server.

Trace the entire encryption key lifecycle through the actual source code.

Inspect authentication requests, network serialization, Java and native code, Logcat, crash reports, analytics, shared preferences, Android backups, temporary files, exception handlers and uploaded metadata.

Use a disposable test encryption key to test for leakage of:

- Raw key bytes.
- Base64 representations.
- Hexadecimal representations.
- Derived secret keys.
- Other recoverable representations.

Investigate whether a malicious server can trick the existing Android application into transmitting protected plaintext or the encryption key.

Do not rely exclusively on encrypted network traffic or zero plaintext database matches as proof of security.

Report exact source filenames, functions, line numbers, findings and test results.

Do not provide unsupported security guarantees.

### Document inherent security limitations

Clearly explain:

- The universal shared-key architecture.
- Lack of forward secrecy at the content-encryption layer.
- Lack of cryptographic isolation between users sharing the same key.
- Consequences of shared-key compromise.
- Metadata visible to the server.
- Unencrypted GIF and profile-picture content.
- Local device storage and caching considerations.
- Limitations of server-side deletion.
- Differences between transport encryption and content encryption.

Do not claim that OwnGram provides the same security guarantees as Signal.

## 8. Prepare a complete public VPS toolkit

Provide a complete toolkit allowing someone with no previous server-administration experience to deploy their own OwnGram server.

The toolkit must include:

- Docker Compose configurations.
- Pinned Teamgram source references or legally distributable source archives.
- Required Teamgram modifications.
- Docker installation scripts.
- Docker Compose installation scripts.
- Server image-building scripts.
- Database initialization.
- Redis configuration.
- Kafka configuration.
- etcd configuration.
- MySQL configuration.
- MinIO configuration.
- MinIO client configuration.
- Gateway configuration.
- Automatic server initialization.
- Automatic RSA key generation.
- RSA fingerprint calculation.
- Public RSA key export.
- Secure service-credential generation.
- Account-creation utilities.
- Runtime management utilities.
- Storage-management utilities.
- Encryption-verification instructions.

Every independent installation must generate its own RSA identity and service credentials locally.

Never distribute my personal RSA identity or service credentials.

## 9. Correct the existing VPS toolkit problems

Review the current public VPS toolkit and incorporate all the fixes we identified during previous deployments and subsequent source-code reviews.

### Go dependency proxy

The current `build-images.sh` contains an incorrectly escaped variable expression:

```bash
--build-arg "FG_GOPROXY=\${FG_GOPROXY:-https://proxy.golang.org|direct}"
```

Ensure Bash correctly expands the variable:

```bash
--build-arg "FG_GOPROXY=${FG_GOPROXY:-https://proxy.golang.org|direct}"
```

Verify the corresponding Dockerfile correctly uses this build argument.

### CRLF line endings

The current source-preparation implementation only searches for shell scripts inside `teamgramd`.

Ensure normalization covers the entire extracted source tree, including root-level `build.sh`.

For example:

```python
for script in build.rglob("*.sh"):
```

Do not normalize binary files.

### Missing host dependencies

Ensure all required host dependencies are installed, including Git, Python, OpenSSL and any other utilities referenced by the scripts.

Do not assume these are already installed on a minimal Ubuntu VPS.

### MinIO compilation and registry problems

Our previous live VPS deployment encountered MinIO source-compilation and registry-access failures.

Incorporate the previously successful approach using pinned, verified official MinIO and MinIO client release binaries.

Provide a documented alternative for downloading these binaries on an internet-connected computer and transferring them to the VPS.

Validate all checksums before building Docker images.

Ensure that the documented environment-variable names match the actual implementation.

### SQL initialization

Preserve the previously implemented SQL migration corrections.

Verify that the database initializes successfully on a clean server.

### Fresh installation script

Provide a complete automated fresh installation script.

It should:

1. Verify operating-system compatibility.
2. Check available disk space.
3. Verify that required Docker images exist.
4. Refuse to overwrite an existing deployment.
5. Install all necessary files into the permanent application directory.
6. Generate secure service credentials.
7. Initialize the account store.
8. Generate a unique RSA key pair.
9. Calculate the correct RSA fingerprint.
10. Generate the matching gateway configuration.
11. Start the server.
12. Verify service health.
13. Display the gateway port and public RSA key location.

The installation script must not accidentally overwrite an existing server identity or live database.

## 10. Simplify RSA public-key export

Make obtaining the public RSA key straightforward for inexperienced users.

The current toolkit generates:

```text
/opt/friendsgram/private/server-public.pem
```

The corresponding private key is:

```text
/opt/friendsgram/private/server_pkcs1.key
```

Update these paths consistently if the public version changes its installation directory.

Clearly distinguish public-key export from private-key backup.

The existing `export-rsa` command exports the private key. Rename it to make its purpose unmistakable, or provide an explicit warning and a separate public-key export command.

Provide documentation explaining:

- Why RSA keys are required.
- How the server generates them.
- Where they are stored.
- How to download only the public key using SCP.
- How to transfer the public PEM to Android.
- How to import it.
- How to verify its fingerprint.
- What happens when the RSA identity changes.
- Why the SSH key and shared AES key are different from the Teamgram RSA key.

Users must never need the server's RSA private key to configure the Android application.

## 11. Preserve and verify storage management

Use the latest corrected storage-management implementation.

Preserve support for:

- Checking available disk space.
- Checking Docker storage usage.
- Reporting persistent-volume sizes.
- Previewing destructive maintenance.
- Deleting eligible old unreferenced encrypted media.
- Wiping message history.
- Preserving accounts and group memberships during supported history deletion.
- Cleaning unused Docker data.
- Cleaning eligible archived logs.
- Recovering from interrupted maintenance.
- Resuming maintenance.
- Safely cancelling maintenance when supported.

Specifically, preserve the correction for MinIO objects that are already absent.

An already-missing object must not interrupt maintenance, but genuine MinIO failures must still be reported.

Test successful deletion, missing-object deletion and genuine-error handling.

Document the actual scope of the storage utilities, including whether ordinary GIFs, profile pictures and unmanaged media are excluded.

Do not claim that server-side history deletion removes previously cached messages from Android devices.

Clearly document unsupported administration functionality, including account removal, password reset and active-session revocation if these have not been implemented.

## 12. Support offline server deployment

Provide a method for preparing a portable offline server initialization package.

The package should contain:

- All seven required Docker images.
- Compatible offline Docker installation packages.
- Docker Compose dependencies.
- Server configuration templates.
- Database initialization.
- Runtime management scripts.
- Storage-management scripts.
- Installation and restoration scripts.
- Integrity checksums.

Users should be able to prepare the package while internet access is available and subsequently install it on a compatible VPS without downloading international dependencies.

The publicly distributed initialization package must not contain:

- Existing accounts.
- Messages.
- Uploaded media.
- Live database contents.
- Private RSA identities.
- Production service credentials.
- Shared content-encryption keys.

Fresh installations must generate their own identity and credentials.

Provide a separate private export mechanism allowing administrators to preserve their own RSA identity when migrating between VPS servers.

Distinguish fresh initialization packages from complete live-data backups.

Review the licensing requirements for redistribution of Docker images, binaries and offline software dependencies.

## 13. Preserve operation without international internet access

OwnGram must be designed to operate when users can reach their self-hosted server but cannot access international internet services.

Do not introduce mandatory external dependencies during normal operation for:

- Authentication.
- User discovery.
- Message delivery.
- Group creation.
- Media uploads.
- Media downloads.
- Content encryption.
- Local GIF functionality.
- Configuration retrieval.

Clearly document which dependencies are required during initial installation and which are required during normal operation.

Explain potential limitations involving push notifications, background delivery and external GIF search services.

Test this functionality rather than assuming it works.

## 14. Create comprehensive public documentation

Create a complete, beginner-friendly GitHub README and supplementary Markdown documentation.

All documentation must use the final OwnGram branding and match the actual final toolkit.

Do not reuse outdated commands that reference nonexistent scripts or incorrect paths.

Assume that the reader has no previous experience with VPS servers, Linux, Docker, SSH, RSA keys or Teamgram.

### Application overview

Explain:

- What OwnGram is.
- Why it exists.
- Its available features.
- How it differs from ordinary Telegram.
- How Android communicates with the server.
- The purpose of each server component.
- How encryption works.
- What the server administrator can and cannot access.
- Known security limitations.

### Complete server installation

Explain every step, starting with:

1. Selecting and purchasing a VPS.
2. Choosing Ubuntu 24.04 LTS amd64.
3. Recommended CPU, RAM and storage.
4. Obtaining an SSH private key.
5. Connecting through Windows PowerShell.
6. Fixing SSH private-key permission errors.
7. Downloading the server toolkit.
8. Uploading the toolkit.
9. Extracting the toolkit.
10. Installing Docker and Docker Compose.
11. Building or importing the seven Docker images.
12. Installing the application files.
13. Initializing the server.
14. Generating RSA keys.
15. Downloading the RSA public key.
16. Starting the services.
17. Checking container health.
18. Configuring the provider firewall.
19. Opening TCP port 10443 or the configured gateway port.
20. Verifying connectivity.
21. Creating user accounts.
22. Generating a shared encryption key on a trusted local computer.
23. Installing the Android APK.
24. Importing the RSA public key.
25. Entering server and authentication information.
26. Testing messaging functionality.
27. Verifying content encryption.
28. Preparing and restoring an offline package.

### Complete directory guide

Include a comprehensive explanation of the actual directory structure.

Distinguish:

- Local Windows directories.
- Temporary VPS upload directories.
- Permanent server installation directories.
- Docker container filesystems.
- Docker persistent volumes.
- Database storage.
- Media storage.
- Account storage.
- RSA key storage.
- Gateway configuration.
- Maintenance-state files.
- Runtime scripts.
- Build artifacts.
- Backup archives.

For every important directory and file, explain:

- Its exact path.
- What it contains.
- Why it exists.
- Which component uses it.
- Whether it is created automatically.
- Whether users should modify it.
- Whether it must be backed up.
- Whether deleting it could damage the deployment.

Provide a directory tree diagram.

Explain which working directory users must enter before performing administration commands.

Do not require users to navigate manually inside Docker's database or media storage directories for ordinary management.

### Documentation style

For every relevant command, provide:

- The exact command.
- Its purpose.
- The terminal in which it should be executed.
- The required working directory.
- Clearly marked placeholders.
- A realistic example.
- Expected terminal output.
- Success indicators.
- Common errors.
- Warnings that can safely be ignored and under what conditions.
- Errors that require stopping.
- Recovery instructions.

Clearly distinguish Windows PowerShell from the Ubuntu SSH terminal.

Distinguish illustrative terminal output from output that was actually observed during testing.

### Emergency and administration documentation

Include instructions for:

- Creating users.
- Listing users.
- Checking service status.
- Starting and stopping the server.
- Restarting services.
- Monitoring disk storage.
- Monitoring CPU and RAM.
- Inspecting Docker volumes.
- Checking logs.
- Inspecting databases safely.
- Verifying encrypted messages.
- Verifying encrypted attachments.
- Deleting eligible old media.
- Wiping message history.
- Recovering from failed maintenance.
- Preparing offline packages.
- Migrating to a new VPS.
- Backing up the server identity.
- Backing up live data consistently.

Do not invent unsupported administration commands.

All documentation should be written in Markdown. No PDF is required for the public repository.

## 15. Organize the GitHub repository

Create a professional repository structure similar to:

```text
OwnGram-Public/
├── android/
│   └── Android application source
├── server/
│   ├── compose.yaml
│   ├── compose.vps.yaml
│   ├── Dockerfiles
│   ├── Teamgram modifications
│   └── vps/
│       ├── docker-install.sh
│       ├── build-images.sh
│       ├── prepare-source.py
│       ├── install-fresh.sh
│       ├── RSA identity utilities
│       ├── runtime.sh
│       ├── storage.py
│       └── offline deployment utilities
├── docs/
│   ├── INSTALLATION.md
│   ├── ANDROID_SETUP.md
│   ├── DIRECTORY_GUIDE.md
│   ├── ENCRYPTION.md
│   ├── OFFLINE_DEPLOYMENT.md
│   ├── SERVER_MANAGEMENT.md
│   └── TROUBLESHOOTING.md
├── README.md
├── SECURITY.md
├── CONTRIBUTING.md
├── CHANGELOG.md
├── RELEASE_CHECKLIST.md
├── LICENSE
├── THIRD_PARTY_NOTICES.md
└── .gitignore
```

This structure is illustrative. Adjust it to the actual project requirements and ensure every documented path matches the final implementation.

The main README should link to the supplementary documentation.

Use generic example IP addresses, usernames, paths and credentials.

## 16. Verify open-source licensing

Inspect the applicable licenses for:

- Telegram Android.
- Teamgram Community.
- Google Tink.
- MinIO.
- MySQL.
- Redis.
- Kafka.
- etcd.
- Other redistributed dependencies and native libraries.

Preserve upstream copyright notices and required license files.

Comply with applicable attribution, source-distribution and copyleft obligations.

Do not assume that all dependencies, compiled binaries or Docker images can be redistributed without restrictions.

Identify any unresolved licensing obligations before publication.

## 17. Prepare public Android builds

Use a separate signing identity for OwnGram.

Never include my personal Android signing keystore or its credentials.

Provide instructions for generating and securely preserving the new public-release signing key.

If producing an APK:

- Use the public OwnGram application ID.
- Use the separate signing identity.
- Verify its signing certificate.
- Calculate its SHA-256 checksum.
- Inspect the APK for sensitive embedded information.
- Document supported Android architectures and versions.
- Explain how future releases can be signed consistently.
- Ensure no personal server configuration is embedded.
- Verify runtime RSA import in the actual native networking implementation.

Preserve my personal APK and signing configuration completely unchanged.

## 18. Perform pre-release security scans

Scan the complete public release directory.

Inspect:

- Source files.
- Hidden files.
- Native code.
- Configuration files.
- Nested archives.
- APK contents.
- Compiled binaries.
- Build artifacts.
- Git metadata.

Use appropriate secret-scanning tools such as Gitleaks or TruffleHog where available, combined with targeted searches for known personal deployment identifiers.

Verify that the public application cannot connect to my personal VPS or use my personal RSA identity by default.

Do not declare the release ready for publication if unresolved sensitive-data findings remain.

## 19. Testing and verification

Perform all feasible automated and live tests using disposable credentials and keys.

Test:

- Clean Ubuntu server installation.
- Docker installation.
- All seven Docker image builds.
- Database initialization.
- Automatic RSA generation.
- RSA public-key export.
- RSA public-key import.
- Invalid RSA key rejection.
- Mismatched RSA fingerprint rejection.
- Username and password authentication.
- Private conversations.
- Group conversations.
- Multilingual messages.
- Emojis.
- Encrypted text messages.
- Encrypted pictures.
- Encrypted voice recordings.
- Encrypted ordinary attachments.
- GIF sending.
- Profile pictures.
- Prevention of unintended plaintext uploads.
- Encryption-key leakage.
- Incorrect encryption-key behavior.
- Database encryption verification.
- MinIO attachment encryption verification.
- Storage cleanup.
- Message-history deletion.
- Interrupted maintenance recovery.
- Missing-object handling.
- Offline package preparation.
- Offline restoration.
- Operation without international internet access.

Do not claim that a live VPS deployment, physical-device test or offline restoration passed unless it was actually performed.

Clearly distinguish:

- Static source-code inspection.
- Unit tests.
- Integration tests.
- Live server tests.
- Physical Android device tests.
- Untested scenarios.

## 20. Final deliverables

Provide:

1. Complete sanitized `OwnGram-Public` directory.
2. GitHub-ready Android source code.
3. Corrected public VPS toolkit.
4. Fresh-server installation scripts.
5. Offline deployment utilities.
6. Comprehensive Markdown documentation.
7. Complete server directory guide.
8. Public signed APK, if feasible.
9. APK checksum and signing-certificate information.
10. Security audit report.
11. Secret-scanning results.
12. Automated and live test results.
13. Licensing compliance summary.
14. Known functionality and security limitations.
15. Exact instructions for publishing the repository on GitHub.

Do not publish or push anything to GitHub automatically.

Stop after preparing the public release and completing the available security checks.

I will personally review all files and findings before making the repository public.

Prioritize privacy, security, reproducibility, beginner-friendly installation, comprehensive documentation and preservation of the existing working application.

**Most importantly, do not modify my personal FriendsGram project or its backups.**



---

# Practical guides

The following guides describe the toolkit currently published in this repository. The preceding text is the supplied project specification. See the release status below for completed work and outstanding tests.

## Installation guide

Start with Ubuntu 24.04 LTS x86-64, 4 virtual CPU cores, 8 GB RAM and at least 50 GB of storage. Image preparation also requires temporary disk space. In the provider console, permit SSH from your address and TCP 10443 from networks that should connect. The examples use the documentation address 203.0.113.10. Substitute your VPS address.

## Windows PowerShell

Generate an SSH key with `ssh-keygen -t ed25519` if the provider allows you to upload the public half. Select that public key when provisioning. Keep the private half locally. If the provider supplied a key and Windows reports overly broad permissions, limit access to your own account before retrying.

```powershell
$server = 'ubuntu@203.0.113.10'
$key = "$env:USERPROFILE/.ssh/id_ed25519"
scp -i $key -r .\server "${server}:~/friendsgram-kit"
ssh -i $key $server
```

Verify the host fingerprint against the provider before accepting the SSH prompt. A successful connection opens the Ubuntu shell. Permission denied usually means the username, key, or provider authorization is wrong. Use the provider console to confirm those details.

## Ubuntu SSH shell

Run on a clean host. Place the toolkit at its expected location.

```bash
cd ~/friendsgram-kit
sudo bash vps/install.sh online
cd /opt/friendsgram
sudo bash vps/runtime.sh status
sudo bash vps/runtime.sh add-user alice
```

The installer sets up Docker Engine and Compose. The image script builds and saves the seven amd64 images from the specified source and image tags. Initialization creates fresh random service credentials and a local RSA identity. Save the administrator-issued password from the add-user command privately. The status command should show running healthy services and a completed MinIO initializer. These are expected results, not a transcript of a tested public deployment. Stop on any failed build, invalid Compose file, or unhealthy dependency and see [Troubleshooting](TROUBLESHOOTING.md).

Export the public PEM with `sudo bash vps/runtime.sh export-public-key /tmp/owngram-public.pem`, then display it with `cat /tmp/owngram-public.pem`. Save the PEM block to a local file, and compare the app fingerprint with the value printed by initialization. Keep the RSA private key on the server.

Generate a shared key independently with `openssl rand -base64 32` on a trusted system. Distribute it privately to intended participants. Never paste it into a server configuration or repository.

From Windows, check the external route with `Test-NetConnection 203.0.113.10 -Port 10443`. Expect `TcpTestSucceeded : True`. In the app enter the address and optional port, import the server public key, verify the fingerprint, and enter your credentials and shared key. Test with two accounts in private and group chats. Send text, a photo, voice, an attachment and a multi-frame GIF. Verify that an incorrect content key fails to decrypt protected data.

## Android builds

Run the dependency bootstrap under Linux from the repository root with `python3 android/bootstrap-dependencies.py`. This fetches pinned upstream dependencies. Use JDK 21, Android SDK 36 and NDK 27.2.12479018. Set `ANDROID_HOME`, enter `android/`, and run `gradle :TMessagesProj_App:assembleAfatDebug` with Gradle 8.13. The debug APK should appear under `TMessagesProj_App/build/outputs/apk/afat/debug/`.

For release signing, generate a private signing keystore **outside the checkout** with `keytool -genkeypair -keystore ~/friendsgram-release.p12 -storetype PKCS12 -alias friendsgram -keyalg RSA -keysize 3072 -validity 10000`. Configure `FG_RELEASE_KEYSTORE`, `FG_RELEASE_KEY_ALIAS`, `FG_RELEASE_STORE_PASSWORD` and `FG_RELEASE_KEY_PASSWORD` in a private build environment. Reuse that key for future releases. Run the intended release variant and verify it with Android SDK `apksigner verify --print-certs path/to/app.apk`. Release build and redistribution checks are required before publishing APKs. This checkout uses a separate public package prefix.

## Offline deployment

Prepare on an internet-connected Ubuntu 24.04 amd64 machine with Docker installed and ample disk space. From the server folder run `sudo bash vps/docker-install.sh stage "$PWD/offline/debs"` and `sudo bash vps/build-images.sh "$PWD/offline/vps"`. Keep the checksum sidecars with the Docker packages and the seven-image archive.

To make a fresh portable initialization package, package a clean copy of the public server source plus only the staged `offline/debs` and `offline/vps` directories. Exclude `.env`, `private/`, Docker volumes, runtime logs, production exports and database dumps. Generate an outer checksum alongside the archive with `sha256sum friendsgram-init.tar.gz > friendsgram-init.tar.gz.sha256`. Do not include unreviewed Docker binaries or publish exported images before reviewing the corresponding-source obligations.

On a matching target, verify the outer checksum with `sha256sum -c friendsgram-init.tar.gz.sha256` and check free space with `df -h`. Extract the archive into a new empty directory. From that directory run `sudo bash vps/install.sh offline`. The installer copies the toolkit to `/opt/friendsgram`, checks the staged package and image checksums, installs Docker, imports the seven images, generates a fresh server identity, and starts the services. Stop if integrity verification fails. The offline preparation host must itself have Docker installed to build the seven images.

For a private migration, transfer `private/server_pkcs1.key` separately over an authenticated SSH connection using restrictive permissions. Install it before running initialization at the new host. This preserves the RSA identity only. Account, database and media migration require coordinated backups and restoration. Keep the original deployment and backups until the replacement has been independently verified.


Use `sudo bash vps/pack-offline.sh /var/tmp/friendsgram-init.tar.gz` to build the fresh archive from the staged inputs. The packer checks the input checksums and available space, writes an archive to a temporary path, and creates an outer checksum after verification. Download the archive and checksum with SCP. Verify the downloaded checksum before removing the two staging files.

To prepare the pinned Linux amd64 MinIO release binaries, run `bash vps/download-minio.sh /tmp/owngram-minio`. The script verifies SHA-256 digests published on the upstream GitHub release assets. Use `sudo env FG_MINIO_BINARIES=/path/to/verified-binaries bash vps/build-images.sh`. The build aborts on a mismatch.

To export an existing RSA identity by itself, run `sudo bash vps/runtime.sh backup-private-key /var/tmp/friendsgram-private.key`. Record the printed checksum, transfer privately, and compare the received digest. This creates an administrator-only file. Keep it out of the public archive. Remove the temporary copy only after verifying receipt.

## Server management

Run commands from `/opt/friendsgram` in the Ubuntu shell. Use `sudo bash vps/runtime.sh add-user alice` to issue credentials. This toolkit exposes add-user. Account listing, revocation and password reset are not implemented as public manager commands.

Use `sudo bash vps/runtime.sh status` for health, `sudo bash vps/runtime.sh logs teamgram` for recent gateway/application service output and `sudo bash vps/runtime.sh stop` followed by `sudo bash vps/runtime.sh start` to restart. Use `df -h`, `free -h`, `uptime` and `sudo docker system df` for system metrics. Log rotation and Kafka retention are set in the VPS Compose override.

Preview actions with `sudo python3 vps/storage.py report`, `sudo python3 vps/storage.py cleanup`, `sudo python3 vps/storage.py prune-media --days 30`, and `sudo python3 vps/storage.py reset-history`. Back up first. Adding `--apply` requests confirmation before destructive operations. The history reset targets chat data and preserves accounts, authentication, key files and instance configuration. Read the preview before approving. Use `sudo python3 vps/storage.py resume` to finish interrupted maintenance. Do not remove maintenance journals by hand.

Only tracked protected document objects are eligible for the managed object removal queue. Ordinary GIFs, profile pictures and unmanaged objects can remain after history deletion. Backups, local device caches and recipients' copies are outside the scope of server deletion.

To inspect stored data, use a disposable deployment and uniquely identifiable test strings and files. Verify the database stores the `FG1:` or `FGM1:` envelope, that original attachment names and captions are absent, and that protected objects cannot be opened as their original file types. Separately verify that GIF and profile images are readable as documented. An envelope prefix alone cannot prove correct encryption.


After sending a disposable test message containing the marker `FG_TEST_ONLY_012345`, run the following read-only query from the toolkit folder. It reports counts and leaves database contents out of the console.

```bash
sudo docker compose --env-file .env -f compose.yaml -f compose.vps.yaml exec -T mysql sh -ec '
  MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql --batch --raw -uroot teamgram -e "$1"
' fg "SELECT COUNT(*) AS rows_with_envelopes FROM messages WHERE LOCATE('FG1:',message_data)>0 OR LOCATE('FGM1:',message_data)>0; SELECT COUNT(*) AS rows_with_clear_marker FROM messages WHERE LOCATE('FG_TEST_ONLY_012345',message_data)>0;"
```

Expect the envelope count to increase after new protected sends and the clear-marker count to remain zero. Check the send itself succeeded before interpreting a zero. This query exercises the expected message table and cannot establish correctness for every storage location.

## Troubleshooting

- **SSH permission denied.** Verify the account and public key in the VPS console. On Windows, inspect private key permissions with `icacls $key`. Give only your account access before retrying. A changed host key requires verifying the new fingerprint with the provider.
- **Go proxy 403.** Retry from an online build host using `sudo env FG_GOPROXY='https://proxy.golang.org|direct' bash vps/build-images.sh`. A pipe permits falling back after any proxy error. Verify that the selected source mirrors are reachable and that checksums succeed.
- **Registry or build access fails.** Prepare the offline bundle on a reachable network. Resolve all seven image tags and verify checksums. An incomplete bundle cannot initialize an offline host.
- **Unhealthy services.** Run `sudo bash vps/runtime.sh status` and `sudo bash vps/runtime.sh logs mysql`, replacing the last name as needed. Keep existing volumes while investigating. Resolve permission, schema or credential failures before starting Teamgram.
- **App sign-in times out.** Verify the gateway port from an external network, the listener with `sudo ss -ltn`, then the RSA fingerprint. If a first attempt failed, correct the address and reimport the key. Use a separate Android profile for another server after first successful sign-in.
- **No background notification.** Open the app and check the gateway directly. External push and external GIF search can be unavailable while foreground messaging and locally stored GIF uploads still work.

## Security model

The app uses a single randomly generated 256-bit deployment key shared by all participating users. Google Tink authenticates encrypted text and uses AES-GCM-HKDF Streaming AEAD for supported attachments. Attachment bindings protect the association with their encrypted metadata. Android Keystore protects the stored key. MTProto separately protects transport to the chosen RSA-pinned gateway.

Anyone with the shared key can decrypt protected traffic they obtain and generate valid ciphertext. There is no content-level forward secrecy or cryptographic isolation between participants. A shared-key compromise can expose old captured content. Changing the key requires redistributing it securely and retaining the old key only if you intend to read previous history.

The server sees accounts, chat membership, routing, timing, sizes and activity. It can read ordinary profile photos and GIF animation bytes. Protected files, thumbnails, filenames and captions are encrypted, including GIF captions. Endpoint and user devices can retain decrypted caches. Server deletion cannot recall old backups, downloads, cached media or copies held by recipients.

Initial preparation needs source hosts, package repositories and image registries. Normal foreground messaging and local cryptography require a route to the deployed gateway. Push and external GIF discovery can depend on external networks. This project has not undergone an independent security audit.
## Audit status

The [preliminary encryption review](ENCRYPTION_AUDIT.md) identifies the key handling and outbound request guard. The comprehensive malicious-server audit and live tests remain outstanding.

## Release and test status

This is a local source candidate. Review its dependencies and finish the live checks before publishing.

## Completed

- Fresh Git repository with zero commits and no configured remotes. No personal build artifacts, archives or runtime data were copied.
- Targeted byte and path scans for known deployment identifiers, old RSA public material, private-key headers, common token formats and prohibited artifact types.
- Pinned Teamgram source preparation and SQL patch against the local pinned checkout.
- Nine storage tests, including dry run, history scope, successful deletion, a matching missing-object diagnostic, a genuine-error diagnostic and continuation after interruption. MinIO replies were simulated.
- A disposable 2048-bit key checked in the Android Java RSA parser and gateway fingerprint generator. Both public PEM formats and malformed inputs were exercised. The gateway test used an adapter for the OpenSSL process because the host could not launch POSIX tooling.

## Pending before distribution

- Review licenses and corresponding-source obligations for the exact dependency set and all proposed binary distributions.
- Build the public Android variant with clean dependencies and a separate signing key. Check the resulting manifest and native binaries for embedded endpoints and keys.
- Build and start the seven images and restore the offline package on a disposable Ubuntu 24.04 amd64 VPS. Docker Engine and the shell environment were unavailable here.
- Verify real device sign-in, wrong RSA rejection, private and group messaging, audio, GIF and profile media, protected database and object contents, and operation with international network access disabled.
- Test MinIO maintenance and recovery against the actual pinned service. Run an independent secret scanner on the final staged repository and any binary artifacts.

The targeted scan is not a security audit. This folder contains no public APK or prebuilt operating-system and server packages.

## Toolkit review

- Bash syntax passed on Ubuntu 24.04.4 WSL. Pinned source preparation passed with CRLF in root and nested shell scripts.
- Nine storage unit tests passed, including simulated missing-object and failure cases.
- Offline archive creation, verification and extraction passed using dummy inputs. Real image loading and restoration remain untested.
- Clean VPS installation and live MinIO tests remain untested. The local Docker engine was unavailable.
- Pinned MinIO checksums match GitHub release asset metadata. Actual binary downloads remain untested.
- The public Android tree now has ignored dependency checkouts and build outputs from APK preparation. A clean export and renewed security review are required before publishing.
