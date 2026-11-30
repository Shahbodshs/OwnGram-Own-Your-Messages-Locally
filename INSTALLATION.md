# Installation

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
