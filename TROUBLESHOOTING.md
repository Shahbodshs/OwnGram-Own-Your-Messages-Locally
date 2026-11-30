# Troubleshooting

- **SSH permission denied.** Verify the account and public key in the VPS console. On Windows, inspect private key permissions with `icacls $key`. Give only your account access before retrying. A changed host key requires verifying the new fingerprint with the provider.
- **Go proxy 403.** Retry from an online build host using `sudo env FG_GOPROXY='https://proxy.golang.org|direct' bash vps/build-images.sh`. A pipe permits falling back after any proxy error. Verify that the selected source mirrors are reachable and that checksums succeed.
- **Registry or build access fails.** Prepare the offline bundle on a reachable network. Resolve all seven image tags and verify checksums. An incomplete bundle cannot initialize an offline host.
- **Unhealthy services.** Run `sudo bash vps/runtime.sh status` and `sudo bash vps/runtime.sh logs mysql`, replacing the last name as needed. Keep existing volumes while investigating. Resolve permission, schema or credential failures before starting Teamgram.
- **App sign-in times out.** Verify the gateway port from an external network, the listener with `sudo ss -ltn`, then the RSA fingerprint. If a first attempt failed, correct the address and reimport the key. Use a separate Android profile for another server after first successful sign-in.
- **No background notification.** Open the app and check the gateway directly. External push and external GIF search can be unavailable while foreground messaging and locally stored GIF uploads still work.
