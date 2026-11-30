# Security model

The app uses a single randomly generated 256-bit deployment key shared by all participating users. Google Tink authenticates encrypted text and uses AES-GCM-HKDF Streaming AEAD for supported attachments. Attachment bindings protect the association with their encrypted metadata. Android Keystore protects the stored key. MTProto separately protects transport to the chosen RSA-pinned gateway.

Anyone with the shared key can decrypt protected traffic they obtain and generate valid ciphertext. There is no content-level forward secrecy or cryptographic isolation between participants. A shared-key compromise can expose old captured content. Changing the key requires redistributing it securely and retaining the old key only if you intend to read previous history.

The server sees accounts, chat membership, routing, timing, sizes and activity. It can read ordinary profile photos and GIF animation bytes. Protected files, thumbnails, filenames and captions are encrypted, including GIF captions. Endpoint and user devices can retain decrypted caches. Server deletion cannot recall old backups, downloads, cached media or copies held by recipients.

Initial preparation needs source hosts, package repositories and image registries. Normal foreground messaging and local cryptography require a route to the deployed gateway. Push and external GIF discovery can depend on external networks. This project has not undergone an independent security audit.
## Audit status

The [preliminary encryption review](ENCRYPTION_AUDIT.md) identifies the key handling and outbound request guard. The comprehensive malicious-server audit and live tests remain outstanding.
