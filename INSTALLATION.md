# OwnGram server and Android installation

This guide explains how to set up a new server and connect Android devices. Commands marked **Windows PowerShell** run on your computer. Commands marked **Ubuntu SSH** run on the VPS after you connect.

The installer and offline restoration have not yet been tested on a clean VPS. Read [Release checks](RELEASE_CHECKS.md) before deployment. Keep existing servers and backups available during migration.

## 1. What you need

- An Ubuntu 24.04 LTS **amd64 / x86-64** VPS with SSH access. A starting point is 4 CPU cores, 8 GB RAM and at least 50 GB storage, plus space to build images and retain backups.
- A reachable public IPv4 address or a domain pointing to it. TCP port **10443** is the default messaging port.
- An Android phone with Android 6.0 or newer and an ARM64 processor. The [OwnGram APK prerelease](https://github.com/Shahbodshs/OwnGram-Own-Your-Messages-Locally/releases/tag/v13.2.2-owngram) is signed for ARM64.
- Internet access during online server preparation. For installation without downloads later, first prepare a package using [Offline deployment](OFFLINE_DEPLOYMENT.md).
- An SSH account and either an SSH key accepted by the VPS or the provider's prescribed login method.

The example address `203.0.113.10`, user `ubuntu`, and username `alice` are placeholders. Replace them with your own values.

## 2. Understand the three keys

Your **SSH private key** grants you administrative access to the VPS. Keep it on your computer. The **Teamgram RSA private key** identifies the server and stays on the VPS. Its matching **RSA public key** is the PEM file users import into OwnGram. The separate **shared content-encryption key** is a secret distributed to participants to encrypt and decrypt protected messages.

Users need the RSA public key and shared content key. They do not need either private key. Verify the server public-key fingerprint with the administrator over a trusted channel.

## 3. Prepare your SSH connection

On your Windows computer, open **PowerShell**. If you need a new SSH key, run:

```powershell
ssh-keygen -t ed25519 -f "$env:USERPROFILE\.ssh\owngram"
```

This creates a private file `owngram` and a public file `owngram.pub` in your Windows user profile's `.ssh` folder. Give the provider the contents of the `.pub` file when configuring SSH access. Keep the private file private. If your VPS provider gave you a different key or SSH user, use those details instead.

In **Windows PowerShell**, set the connection details:

```powershell
$server = 'ubuntu@203.0.113.10'
$key = "$env:USERPROFILE\.ssh\owngram"
ssh -i $key $server
```

Replace the example user, address and key path. On the first connection, compare the displayed SSH host fingerprint with the provider's console before accepting it. A successful connection opens a shell on Ubuntu.

If SSH reports `Permission denied (publickey)`, check the VPS username, selected private-key file and public key configured with the provider. If Windows reports that the private key's permissions are too open, review them with `icacls $key` and restrict access to your Windows account before retrying. If the host fingerprint changes unexpectedly, verify it with the provider before reconnecting.

## 4. Download the toolkit on Windows

Open the [OwnGram repository](https://github.com/Shahbodshs/OwnGram-Own-Your-Messages-Locally), select **Code → Download ZIP**, and extract it on your Windows computer. The extracted root contains a `server` folder with `compose.yaml` and a `vps` folder.

In **Windows PowerShell**, change to the extracted repository root. Replace the example path:

```powershell
cd 'C:\Users\YourName\Downloads\OwnGram-Own-Your-Messages-Locally-main'
$server = 'ubuntu@203.0.113.10'
$key = "$env:USERPROFILE\.ssh\owngram"
scp -i $key -r .\server "${server}:~/friendsgram-kit"
```

This uploads the public server toolkit into the remote user's home directory under `friendsgram-kit`. If `scp` reports a connection or permission error, check the same address, username, key and SSH access used in step 3.

## 5. Open the server port

In the VPS provider's firewall or networking console, allow inbound **TCP 10443** to the server. Keep the internal MySQL, Redis, Kafka, etcd and MinIO ports private. If Ubuntu's own firewall is enabled, configure it to allow SSH and the gateway port as well. Preserve your current SSH access when changing firewall rules.

## 6. Install and start the server

Connect to the VPS using the `ssh` command in step 3. In the **Ubuntu SSH terminal**, run:

```bash
cd ~/friendsgram-kit
sudo bash vps/install.sh online
```

On a clean supported host, the installer copies the toolkit to `/opt/friendsgram`, installs Docker Engine and Compose, prepares seven images, generates fresh service passwords and the RSA identity, creates the gateway configuration, and waits for the services to start. It refuses to overwrite an existing deployment at `/opt/friendsgram`.

The process needs internet access to package repositories, source repositories, release assets and image registries. It can take a while. The MinIO downloader verifies pinned release checksums. If the installer exits with an error, stop and inspect the output before retrying. A retry after a partial installation requires inspecting `/opt/friendsgram` first because the installer protects an existing target.

For a prepared offline package, use the separate procedure in [Offline deployment](OFFLINE_DEPLOYMENT.md). It must be assembled beforehand on a compatible online Ubuntu system.

## 7. Check the services

In the **Ubuntu SSH terminal**:

```bash
cd /opt/friendsgram
sudo bash vps/runtime.sh status
sudo bash vps/runtime.sh logs teamgram
df -h
```

The intended status is that the long-running services are up and healthy, with the MinIO initialization container completed successfully. The exact Docker output and timing vary. If a service is unhealthy, inspect its logs, for example `sudo bash vps/runtime.sh logs mysql`, and consult [Troubleshooting](TROUBLESHOOTING.md). The project has not verified a clean public installation end to end.

## 8. Export the RSA public key

Initialization creates these files on the VPS:

| File | Purpose |
| --- | --- |
| `/opt/friendsgram/private/server-public.pem` | Public key to give users for app configuration |
| `/opt/friendsgram/private/server_pkcs1.key` | Server's private identity. Keep private and back it up securely |
| `/opt/friendsgram/private/gnetway.yaml` | Generated gateway configuration with the matching fingerprint |
| `/opt/friendsgram/.env` | Generated service credentials. Keep private |

In the **Ubuntu SSH terminal**, export a public-key copy:

```bash
cd /opt/friendsgram
sudo bash vps/runtime.sh export-public-key /tmp/owngram-public.pem
```

The command refuses to overwrite an existing destination. The file is public information, but verify its fingerprint with the administrator over a trusted channel. Initialization prints the MTProto fingerprint. To display it again on the VPS:

```bash
sudo python3 vps/gateway.py /opt/friendsgram/private/server-public.pem vps/gateway.template.yaml /tmp/owngram-fingerprint-check.yaml
```

The printed 16-digit hexadecimal fingerprint should match the value shown by the app after import. The temporary YAML is an output of the check and does not change the active gateway configuration.

To copy only the **public** PEM to Windows, leave the SSH terminal and run this in **Windows PowerShell**:

```powershell
$server = 'ubuntu@203.0.113.10'
$key = "$env:USERPROFILE\.ssh\owngram"
scp -i $key "${server}:/tmp/owngram-public.pem" "$env:USERPROFILE\Downloads\owngram-public.pem"
```

Transfer `owngram-public.pem` from the Windows Downloads folder to the Android phone by a trusted method. The manager's `backup-private-key` command serves a different purpose. It exports the server's private identity for a private backup or migration. Do not give that file to users or publish it.

## 9. Create accounts

In the **Ubuntu SSH terminal**:

```bash
cd /opt/friendsgram
sudo bash vps/runtime.sh add-user alice
```

Replace `alice` with the desired account name. Give the generated credentials to that user privately. The public manager currently provides account creation. It does not provide account listing, removal, password reset or session revocation commands.

## 10. Create the shared content key

Generate a new 32-byte key **on a trusted local computer**, rather than on the messaging server. In **Windows PowerShell**:

```powershell
$keyBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($keyBytes)
[Convert]::ToBase64String($keyBytes)
$rng.Dispose()
```

The output is the shared content key. Give the same value to authorized participants through a secure channel. Keep it out of the repository, APK, server configuration and logs. Anyone who learns it can decrypt protected content they obtain, including previously captured messages. See [Security](SECURITY.md).

## 11. Check remote connectivity

From a different network, run this in **Windows PowerShell**, substituting your server's address:

```powershell
Test-NetConnection 203.0.113.10 -Port 10443
```

The intended result is `TcpTestSucceeded : True`. This confirms a TCP connection to the port. It does not by itself verify RSA authentication or messaging. If it fails, check the service status, listening port, provider firewall and Ubuntu firewall.

## 12. Install and connect the Android app

1. Download the signed ARM64 APK from the [OwnGram prerelease](https://github.com/Shahbodshs/OwnGram-Own-Your-Messages-Locally/releases/tag/v13.2.2-owngram), transfer it to the phone and install it using Android's package installer.
2. Open OwnGram. In **Server address**, enter the VPS public IP or domain. For the default port use `203.0.113.10`. For a different port append it, for example `203.0.113.10:10444`.
3. Tap the **Server RSA** control. Choose **Import PEM** and select `owngram-public.pem`, or paste the PEM public key. Both PKCS#1 and SubjectPublicKeyInfo public PEM formats are supported.
4. Compare the fingerprint displayed in the app with the administrator's value from step 8. Confirm only when they match.
5. Enter the administrator-issued username and password and the shared content-encryption key. Complete sign-in.

Before the first successful login, you can correct the address and imported public key. After a successful login, the Android profile is bound to that server identity. Use a separate Android user or work profile to connect to a different server without mixing accounts and cached data. If the server RSA identity changes, obtain and verify its new public key before configuring the new profile.

## 13. Test with two users

Create two accounts and install/configure the app on two phones. In a private conversation and a group, test text, an ordinary photo, a voice recording, and a file. Send a local GIF and a silent MP4 animation and check playback. Use the same shared content key on both devices.

Test a deliberately incorrect content key in a separate test profile and confirm protected content cannot be decrypted. Review [Server management](SERVER_MANAGEMENT.md) for the scope of server-side encryption checks. GIF animation bytes and ordinary profile pictures are intentionally readable by the server.

These are **remaining live tests**. The public APK and server toolkit have not been verified together on physical phones and a clean VPS. Operation without international internet access also needs a test on your networks.

## 14. Everyday server management

Run these in the **Ubuntu SSH terminal** from `/opt/friendsgram`:

```bash
cd /opt/friendsgram
sudo bash vps/runtime.sh status
sudo bash vps/runtime.sh logs teamgram
sudo bash vps/runtime.sh stop
sudo bash vps/runtime.sh start
sudo python3 vps/storage.py report
```

Stopping makes the service unavailable until it is started again. For backups, maintenance previews, history deletion and recovery, read [Server management](SERVER_MANAGEMENT.md) before running destructive commands. Keep private identity, accounts, database and media backups protected and coordinated.

## 15. Android source builds

From the repository root on a supported development machine, run `python3 android/bootstrap-dependencies.py` to prepare pinned dependencies. Use JDK 21, Android SDK 36, NDK 27.2.12479018 and Gradle 8.13. Set `ANDROID_HOME`, then enter the `android` folder and run `gradle :TMessagesProj_App:assembleAfatDebug`. The debug APK is generated under `TMessagesProj_App/build/outputs/apk/afat/debug/`.

For a release, create a separate signing keystore outside the checkout using `keytool -genkeypair -keystore ~/owngram-release.p12 -storetype PKCS12 -alias owngram -keyalg RSA -keysize 3072 -validity 10000`. Configure `FG_RELEASE_KEYSTORE`, `FG_RELEASE_KEY_ALIAS`, `FG_RELEASE_STORE_PASSWORD` and `FG_RELEASE_KEY_PASSWORD` in your private build environment. Future APK updates need the same release signing identity. Keep that key and its passwords private. Review the exact build configuration and licensing obligations before distributing a build.
