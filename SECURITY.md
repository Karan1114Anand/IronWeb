# Security

Ironweb stores everything on the device (Room database and DataStore) and has no accounts or backend. Its only network use is opening links in your browser and the embedded YouTube player. Cloud backup is disabled and cleartext traffic is turned off.

## Reporting a problem

Please open a private security advisory on this repository (Security tab, "Report a vulnerability"). If that is not available, open an issue without exploit details and I will get in touch. I aim to reply within a week.

## Supported versions

Only the latest release gets fixes.

## Verifying a download

Each release lists the SHA-256 of the APK. Compare it with `sha256sum IronWeb-v*.apk` before installing.
