# OwnGram encryption review — preliminary

This document records a limited source review. It is not a comprehensive audit and does not establish resistance to a malicious VPS.

## Key lifecycle

- `android/TMessagesProj/src/main/java/org/telegram/ui/LoginActivity.java:3189` reads the shared key from the input field and passes it to the local key store. The field is cleared after saving.
- `android/TMessagesProj/src/main/java/org/telegram/friendsgram/SharedKeyStore.java:31` uses a file in Android's no-backup directory. The AES-GCM wrapping key is stored in Android Keystore, and raw input bytes are cleared after use. Java strings and cryptographic-library memory have separate lifetimes.
- `android/TMessagesProj/src/main/java/org/telegram/friendsgram/SharedContentCipher.java:36` initializes Tink Streaming AEAD from the shared secret. The same secret is held by every participant. Anyone who has it can decrypt captured ciphertext and create valid messages.
- `android/TMessagesProj/src/main/java/org/telegram/tgnet/ConnectionsManager.java:426` passes outbound requests through `SharedMessageTransport.prepare`. That class encrypts text, protected media metadata and GIF captions, rejects unsupported operations, and permits the documented profile-photo and GIF media exceptions. The GIF uploader validates the file before marking it for that exception.
- `android/TMessagesProj/src/main/AndroidManifest.xml:97` disables backups, and `android/TMessagesProj/src/main/res/xml/friendsgram_data_extraction_rules.xml` excludes application data from supported transfer categories.

## What remains to be verified

The source review has not traced every Java and native request, crash handler, log, analytics path or local cache. It has not tested a malicious server, Logcat or network captures with a disposable canary key. The public APK has not passed physical-device or live-VPS integration tests. Runtime instrumentation and a separate security review are needed before claiming that a server administrator cannot obtain keys or protected plaintext.

The server can see account identities, routing, membership, timing and sizes, and can read GIF media and profile photos. There is no content-level forward secrecy or per-user isolation. Devices may retain decrypted caches. Server-side deletion cannot erase clients' copies or older backups.
