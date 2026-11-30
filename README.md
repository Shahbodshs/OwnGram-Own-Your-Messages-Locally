# OwnGram — Self-Hosted Private Messaging

**Your server. Your conversations. Your control.**

## Guides and downloads

- [Complete installation guide](INSTALLATION.md) — prepare the VPS, start the server, export and verify the RSA public key, create accounts, and connect Android phones.
- [Offline deployment guide](OFFLINE_DEPLOYMENT.md) — prepare an initialization package and restore it on a compatible host.
- [Server management](SERVER_MANAGEMENT.md) — service status, storage, maintenance and recovery.
- [Troubleshooting](TROUBLESHOOTING.md) — connection, build and service problems.
- [Security model](SECURITY.md), [preliminary encryption review](ENCRYPTION_AUDIT.md), [third-party notices](THIRD_PARTY_NOTICES.md), and [release checks](RELEASE_CHECKS.md).
- [Download the signed ARM64 APK](https://github.com/Shahbodshs/OwnGram-Own-Your-Messages-Locally/releases/tag/v13.2.2-owngram) and view the [Android source](android/).

> **Current status:** Clean VPS installation, offline restoration, and physical-device integration are still unverified. The encryption implementation has not undergone an independent security audit. Account listing, removal, password reset, and active-session revocation are not implemented in the public manager.


## 1. Introduction

OwnGram is an open-source, self-hosted Android messaging application based on Telegram Android and a modified Teamgram Community backend.

Unlike ordinary Telegram, OwnGram connects to a server that you own and administer. Users do not need to register with Telegram's official servers or provide real phone numbers.

OwnGram is designed primarily for small, trusted groups that want to establish their own independent messaging network without relying on centralized messaging providers.

One of the main objectives of OwnGram is to enable communication even when international internet services are unavailable, provided that users can still reach their self-hosted server.

## 2. Why OwnGram?

Most conventional messaging applications depend on infrastructure managed by external companies. Users generally have limited control over where their information is stored, how the infrastructure operates and whether the service remains accessible.

OwnGram takes a different approach by allowing individuals and communities to deploy and manage their own messaging infrastructure.

With OwnGram, you can:

- Host your messaging server independently.
- Decide who can access your network.
- Create and distribute user accounts.
- Control server-side data retention.
- Communicate without registering a phone number.
- Encrypt protected conversation content before it reaches the server.
- Maintain communication without access to international internet services, provided your server remains reachable.
- Deploy the same application across independently hosted servers.

## 3. Main Features

### Messaging

- Private conversations.
- Group conversations.
- Text messages and emojis.
- Picture sharing.
- Voice messages.
- Ordinary file attachments.
- Local GIF sending and animated playback.
- Profile pictures.

### Authentication and connectivity

- Administrator-created user accounts.
- Username and password authentication.
- No phone-number registration.
- Configurable server IP address or domain.
- Configurable server port.
- Manual RSA public-key import.
- Independent server identities.
- No APK recompilation required when connecting to a different compatible server.

### Security and privacy

- Application-level content encryption.
- Randomly generated 256-bit shared encryption keys.
- Google Tink cryptographic libraries.
- Android Keystore-protected local key storage.
- Local encryption and decryption of protected conversation content.
- Encrypted ordinary attachments and protected attachment metadata.
- Server identity verification using RSA public keys.

### Server administration

- Docker-based deployment.
- Automated server initialization.
- Automatic RSA key generation.
- User account creation.
- Server resource monitoring.
- Storage-management utilities.
- Message-history management.
- Interrupted maintenance recovery.
- Portable offline deployment support.

Round video messages are disabled. Voice calls, video calls, message reactions and forwarding are not currently supported.

> **Development status:** OwnGram is an experimental messaging project and has not undergone an independent security audit. Review the security documentation and verified test results before relying on it for sensitive communications.

---

## 4. System Architecture

OwnGram consists of two main components:

1. A modified Android application installed on users' devices.
2. A self-hosted Teamgram Community server running on a Linux VPS.

The server infrastructure uses Docker and Docker Compose to coordinate the required services.

| Component | Purpose |
|---|---|
| Android application | User interface, authentication, networking, encryption and decryption |
| Teamgram | Messaging, user accounts, conversations and message delivery |
| MySQL | Stores message records and account-related information |
| MinIO | Stores uploaded media and files |
| Redis | Caching and temporary application state |
| Kafka | Message and event processing |
| etcd | Internal service discovery |
| Docker Compose | Coordinates the server infrastructure |

### How protected messages are delivered

```text
Sender's Android device
          |
          v
Local content encryption
          |
          v
Encrypted message
          |
          v
OwnGram / Teamgram server
          |
          v
Storage and message delivery
          |
          v
Recipient's Android device
          |
          v
Local content decryption
          |
          v
Readable message
```

The server is responsible for authenticating users, managing conversations, storing information and delivering messages.

However, the server does not require the shared content-encryption key to perform these operations.

---

## 5. Encryption and Security

OwnGram separates server authentication, transport encryption and application-level content encryption.

These mechanisms serve different purposes and should not be confused with one another.

### 5.1. RSA server identity

Every independent OwnGram server has its own RSA key pair:

- An RSA private key.
- A matching RSA public key.

The private key remains on the server and is used during the MTProto connection handshake.

The public key is distributed to authorized users and imported into their Android applications.

This allows the Android application to verify the identity of the server before establishing a trusted connection.

The RSA public key is not the key used to encrypt private conversation content.

### 5.2. Application-level content encryption

OwnGram uses a randomly generated, shared 256-bit secret for application-level content encryption.

Protected conversation content is encrypted on the sender's Android device before transmission.

The receiving device uses the same shared key to decrypt the content.

The encryption implementation uses Google Tink, including AES-GCM-HKDF Streaming AEAD for supported attachments.

The shared content key is intended to remain exclusively on authorized users' devices and must never be uploaded to the messaging server.

### 5.3. Understanding the different keys

| Key | Purpose | Storage location |
|---|---|---|
| SSH private key | Administrator access to the VPS | Administrator's computer |
| SSH public key | Authorizes administrator SSH access | VPS |
| Teamgram RSA private key | Server authentication | VPS and secure private backups |
| Teamgram RSA public key | Server identity verification | Android devices |
| Shared content-encryption key | Conversation encryption and decryption | Authorized Android devices |
| Android signing key | Application signing and updates | Developer's secure storage |

These keys are independent and are not interchangeable.

### 5.4. What information is encrypted?

| Information | Application-level encryption |
|---|---|
| Private text messages | Yes |
| Group text messages | Yes |
| Ordinary chat pictures | Yes |
| Voice recordings | Yes |
| Ordinary file attachments | Yes |
| Protected attachment filenames | Yes |
| Protected attachment captions | Yes |
| Protected attachment metadata | Yes |
| GIF animation bytes | No |
| Ordinary profile pictures | No |
| Usernames | No |
| Group names and memberships | No |
| Message timestamps | No |
| IP addresses | No |
| Communication and routing metadata | No |

GIF animation bytes and ordinary profile pictures are intentional exceptions to the application-level encryption architecture.

### 5.5. Can the server administrator read conversations?

OwnGram is designed to prevent the server administrator from reading protected conversation content using server-side information alone.

If the encryption implementation works correctly and the shared content key remains exclusively on authorized devices, access to the server's database, storage, network traffic or RSA private key should not be sufficient to decrypt protected messages.

However, server administrators can still access communication metadata and intentionally unencrypted content.

The security of the system depends on correct implementation, secure key distribution, trustworthy Android builds and uncompromised user devices.

### 5.6. Security limitations

OwnGram currently uses a universal shared-key architecture.

Consequently:

- All participants in the same OwnGram network use the same content-encryption key.
- Individual conversations do not have independently negotiated content keys.
- There is no forward secrecy at the content-encryption layer.
- Compromising one participant's key may expose previously recorded protected content.
- Removing a user does not automatically revoke their knowledge of the shared key.
- Users who possess the shared key can decrypt ciphertext they obtain.
- The server can observe communication metadata and interfere with message delivery.
- A compromised device or vulnerable application may expose sensitive information.
- Server-side deletion does not guarantee deletion of previously downloaded or cached content.

OwnGram should not be considered equivalent to Signal's security architecture.

---

## 6. Operation Without International Internet Access

A major objective of OwnGram is to reduce dependency on external internet services.

Conventional messaging applications normally require access to their providers' infrastructure. OwnGram instead communicates directly with a user-configured server.

```text
          International Internet
                   X
                   |
          No external connection


Android Device A
        |
        | Reachable network
        |
  OwnGram Server
        |
        | Reachable network
        |
Android Device B
```

If international internet connectivity becomes unavailable but users can still reach their OwnGram server, supported messaging functionality is designed to continue operating.

This includes:

- Authentication.
- Private conversations.
- Group conversations.
- Text messaging.
- Picture sharing.
- Voice messages.
- Ordinary file transfers.
- Local content encryption and decryption.
- Local GIF functionality.

External services, including some push-notification mechanisms and external GIF search services, may remain unavailable.

OwnGram does not create network connectivity where none exists. Every participating device must still have a working network route to the server.

---

## 7. Getting Started

Setting up OwnGram involves two main stages:

1. Preparing and deploying the server.
2. Installing and configuring the Android application.

### 7.1. Server requirements

The following specifications are recommended as a starting point for a small group of approximately 10–15 users.

| Component | Recommended specification |
|---|---|
| Operating system | Ubuntu 24.04 LTS |
| Architecture | x86-64 / amd64 |
| CPU | 4 virtual CPU cores |
| RAM | 8 GB |
| Storage | 50 GB or more |
| SSH access | Required |
| Messaging gateway | TCP port 10443 by default |
| Network | Reachable IP address or domain |

Actual resource requirements depend on the number of users, media usage and message retention.

### 7.2. Preparing the server

The OwnGram server toolkit provides the necessary scripts and configuration files for deploying the messaging infrastructure.

The general installation process is:

1. Purchase or prepare a compatible VPS.
2. Connect to the VPS using SSH.
3. Download and upload the OwnGram server toolkit.
4. Install Docker and Docker Compose.
5. Build or import the seven required Docker images.
6. Initialize the server.
7. Generate the server's RSA identity.
8. Start the server services.
9. Configure the VPS firewall.
10. Verify server connectivity and service health.
11. Export the RSA public key.
12. Create individual user accounts.

A complete, beginner-friendly installation tutorial is available in the server installation documentation.

### 7.3. Obtaining the RSA public key

During server initialization, OwnGram generates a unique RSA key pair.

The administrator must obtain the generated public PEM file and distribute it to users through a trusted channel.

Users will import this public key into their Android applications.

**Never distribute the server's RSA private key to users.**

Each independent OwnGram deployment must have its own RSA identity.

### 7.4. Generating the shared content-encryption key

Before configuring the Android application, generate a cryptographically random 32-byte key on a trusted local computer.

On Windows PowerShell:

```powershell
$keyBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($keyBytes)
[Convert]::ToBase64String($keyBytes)
$rng.Dispose()
```

On Linux or macOS:

```bash
openssl rand -base64 32
```

The resulting Base64 string is the shared content-encryption key.

Every authorized participant in the same OwnGram network must configure the same key.

Distribute it securely and independently of the messaging server.

Do not publish the key, embed it in an APK or include it in server configuration files.

### 7.5. Installing the Android application

Download the compatible signed OwnGram APK from the project's verified release.

Each participant requires the following information:

| Required information | Description |
|---|---|
| OwnGram APK | Compatible Android application |
| Server address | VPS IP address or domain |
| Server port | Default: 10443 |
| RSA public key | Public PEM generated by the server |
| Username | Assigned by the administrator |
| Password | Assigned by the administrator |
| Content-encryption key | Shared secret distributed securely |

After installing the application:

1. Open OwnGram.
2. Enter the server address and port.
3. Import the server's RSA public PEM file.
4. Verify the RSA fingerprint against the administrator's trusted copy.
5. Enter your assigned username and password.
6. Configure the shared content-encryption key.
7. Complete the login process.
8. Start a private conversation or create a group.

The exact interface may vary between application versions.

You do not need to compile a separate APK for every independently deployed OwnGram server, provided the application supports runtime RSA public-key import.

---

## 8. Offline Server Deployment

OwnGram supports preparing a portable server initialization package while internet access is available.

The package can contain:

- Required Docker images.
- Compatible offline Docker installation packages.
- Server configuration templates.
- Database initialization files.
- Runtime management scripts.
- Storage-management utilities.
- Installation and restoration scripts.
- Integrity checksums.

This allows administrators to prepare the necessary dependencies in advance and subsequently deploy OwnGram on a compatible VPS without downloading international dependencies.

A generic initialization package creates a fresh deployment with its own server identity and credentials.

It does not contain existing conversations, user accounts, uploaded files or private encryption keys.

Preserving existing server identities and live application data requires a separate private backup and migration procedure.

---

## 9. Server Administration

OwnGram provides server-management utilities designed to simplify common administration tasks.

Supported operations include:

| Operation | Purpose |
|---|---|
| User creation | Provision new user accounts |
| User listing | Not implemented in the public manager |
| Service monitoring | Check whether server components are running |
| Service startup | Start the messaging infrastructure |
| Service shutdown | Temporarily stop the infrastructure |
| Storage reporting | Inspect disk and Docker storage consumption |
| Resource monitoring | Inspect CPU and memory usage |
| Media cleanup | Delete eligible old unreferenced encrypted attachments |
| History deletion | Clear supported server-side conversation history |
| Maintenance recovery | Resume interrupted storage operations |
| Offline preparation | Prepare portable installation dependencies |

Destructive maintenance operations should be previewed before execution.

Administrators should not manually delete database files or Docker volumes to manage message history.

Certain operations, such as individual password resets, complete account removal, active-session revocation and automatic encryption-key rotation, may require additional implementation.

Refer to the server-management documentation for supported commands and their limitations.

---

## 10. Documentation

OwnGram documentation is organized into separate guides so that both beginners and experienced developers can find the information they need.

| Documentation | Description |
|---|---|
| Server Installation | Complete VPS deployment tutorial |
| Android Setup | Application installation, RSA import and authentication |
| Directory Guide | Explanation of server directories, files and Docker volumes |
| Encryption | Cryptographic architecture and verification procedures |
| Offline Deployment | Preparing and deploying offline packages |
| Server Management | User accounts, databases, storage and maintenance |
| Troubleshooting | Common errors, expected outputs and recovery instructions |
| Security | Threat model, security limitations and vulnerability reporting |
| Building Android | Compiling and signing the Android application |

The installation documentation provides exact commands, working directories, example terminal outputs and troubleshooting instructions.

---

## 11. Intended Use Cases

OwnGram is primarily intended for:

- Families and trusted groups.
- Small private communities.
- Self-hosting enthusiasts.
- Individuals interested in independent messaging infrastructure.
- Software developers studying messaging architectures.
- Communities experiencing limited access to external messaging services.
- Researchers and students interested in applied cryptography, Android development and distributed systems.

OwnGram is currently designed for small-scale independent deployments rather than large commercial messaging networks.

---

## 12. Project Philosophy

OwnGram is built around four principles.

### Independence

Users should be able to operate their own messaging infrastructure without depending entirely on a centralized service provider.

### Ownership

Administrators should control their own server, configuration, access policies and data-retention procedures.

### Transparency

The application and deployment infrastructure should be available for inspection, modification and independent security review.

### Accessibility

Deploying a private messaging server should not require extensive previous experience with Linux, Docker, networking or cryptography.

---

## 13. Contributing

Contributions are welcome from developers, researchers, security reviewers and self-hosting enthusiasts.

Areas of interest include:

- Android development.
- Backend development.
- Cryptographic security.
- Independent security audits.
- Improved key-management mechanisms.
- Per-conversation encryption.
- Forward secrecy.
- Deployment automation.
- Offline dependency management.
- Server administration.
- Documentation.
- Performance optimization.
- Bug fixes.

Please report potential security vulnerabilities responsibly. Do not publish production credentials, private keys or sensitive user information in public issue reports.

---

## 14. Acknowledgments

OwnGram builds upon existing open-source technologies, including:

- Telegram Android.
- Teamgram Community.
- Google Tink.
- Docker.
- MySQL.
- MinIO.
- Redis.
- Apache Kafka.
- etcd.

The project acknowledges the work of the developers and communities behind these technologies.

All applicable upstream licenses and copyright notices must be preserved.

OwnGram is an independent project and is not affiliated with or endorsed by Telegram.

## 15. License

Refer to the repository's license files and third-party notices for applicable licensing terms.

The project includes modifications to existing open-source software, and the relevant upstream licensing obligations apply.

---

**OwnGram**

**Your server. Your conversations. Your control.**

