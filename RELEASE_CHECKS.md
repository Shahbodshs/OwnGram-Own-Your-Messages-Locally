# Release checks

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
