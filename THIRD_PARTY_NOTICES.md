# Third-party notices and release review

- Telegram Android upstream is identified in `android/bootstrap-dependencies.py`. Its [GPL license and notices](https://github.com/TelegramMessenger/Telegram-Android) apply to the Android fork. Review corresponding source and build inputs before redistributing binaries.
- Teamgram Community is pulled at an exact commit. The pinned source's license is preserved in `server/LICENSE`. Keep upstream notices alongside any conveyed derivative.
- [Tink Java](https://github.com/tink-crypto/tink-java/blob/main/LICENSE) uses Apache 2.0.
- [MinIO Server](https://github.com/minio/minio/blob/master/LICENSE) and [MinIO Client](https://github.com/minio/mc) use AGPLv3. Review exact release tags and preserve applicable license and source obligations when conveying images.
- MySQL, Redis, Kafka, etcd, native Android components and base images have their own terms. Inventory their exact versions and licenses before binary or image distribution. This candidate contains neither the operating system installers nor the prebuilt APK or server image archives.
