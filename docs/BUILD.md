# Build and release

[English](../README.md) · [Português](../README.pt-BR.md) · [Español](../README.es.md)

## Local preview

Use Windows, PowerShell, JDK 17 or later and Android SDK Platform 35 with Build Tools 36.0.0. Set `JAVA_HOME` and `ANDROID_HOME` if the tools are outside the default Android Studio folders. In the repository root run

```powershell
.\build-apk.ps1 -Test
```

The build reads the version from `app/build.gradle`. It compiles the Java sources and Android resources, checks the remote commands, layouts, language list and translated format arguments, aligns and signs the universal APK, verifies its signature and computes SHA-256. Look in `build/preview/` for the APK and `SHA256SUMS`. The preview key is local to the build directory. Different signing identities cannot update each other's installations.

The project can also be opened in Android Studio. The Gradle project uses Android Gradle Plugin 8.7.3 and JDK 17. The Windows script is the same build path used in CI.

## Launcher artwork

The 44 adaptive launcher resources cover four theme variants of Remote and 20 color variants each of Orbit and Original. The manifest keeps legacy aliases for upgrades. If you change the accent palette, the remote artwork in `tools/remote_icon.py` or the base vectors in `app/src/main/res/drawable`, run `python tools/generate_launchers.py` from the project root and include the regenerated resources and manifest. Android Studio and the build script use the checked-in files directly.

## GitHub Actions

Pull requests and pushes to `main` build a preview. You can also run **Build Android APK** manually. Preview artifacts use a temporary test key on GitHub runners.

For signed releases, configure these four repository secrets under **Settings → Secrets and variables → Actions**. Keep the original keystore and passwords private and backed up. Future Android updates require the same signing identity.

| Secret | Value |
| --- | --- |
| `C6K_KEYSTORE_BASE64` | Base64 of the private release keystore file |
| `C6K_KEY_ALIAS` | Signing key alias |
| `C6K_STORE_PASSWORD` | Keystore password |
| `C6K_KEY_PASSWORD` | Signing key password |

For a local release build, set `C6K_KEYSTORE` to the path of your original keystore and supply the alias and both passwords through the environment. Run `.\build-apk.ps1 -Release -Test`. The files appear in `build/release/`. The script stops if signing settings are missing.

## Publish a version

1. Increase `versionCode` and update `versionName` in `app/build.gradle`. Review [the release notes template](RELEASE.md) and the three language editions.
2. Push the chosen commit to `main`. Wait for a successful build.
3. Create and push a tag matching the version, for example `v3.0.0`.

```sh
git tag -a v3.0.0 -m "C6K Controller 3.0.0"
git push origin v3.0.0
```

The release job checks the tag, signs the APK with the configured key and attaches the APK and `SHA256SUMS` to the GitHub release. The release body includes the digest, Android version, architectures and model compatibility. The digest is calculated after signing.

## In-app updates

The app reads the [public latest release](https://api.github.com/repos/VoidPassenger/C6K-Controller/releases/latest) and accepts a stable tag of the form `vMAJOR.MINOR.PATCH`. Publish the matching `C6K-Controller-MAJOR.MINOR.PATCH.apk` and `SHA256SUMS`. The client verifies the GitHub asset digest or falls back to that checksum file. Keep the same signing key, package name and a strictly increasing Android version code.

Automatic checks run only in the foreground. A new installation version gets a fresh lookup. Successful checks are reused for two minutes on reentry or ten minutes during active use. Failed requests back off from one to ten minutes. The last available version and its digest are kept separately from the reminder time, so closing a prompt does not discard the update. Manual checks ignore the automatic schedule.

## Implementation references

- [Android TV Remote v2 pairing, framing and command definitions](https://github.com/tronikos/androidtvremote2/tree/main/src/androidtvremote2)
- [Google TV deep links and app compatibility](https://www.home-assistant.io/integrations/androidtv_remote/#launching-activities)
- [MagiConnect protocol notes](https://github.com/Micpi/tcl-magiconnect/blob/main/docs/PROTOCOL.md)
- [TCL infrared captures](https://community.home-assistant.io/t/weird-ir-protocol/949113) and [RCA encoder reference](https://github.com/flipperdevices/flipperzero-firmware/tree/dev/lib/infrared/encoder_decoder/rca)
- [Android lock screen activity behavior](https://developer.android.com/reference/android/app/Activity#setShowWhenLocked(boolean))
- [Android lock screen visibility](https://developer.android.com/develop/ui/compose/notifications/create-notification#lockscreenNotification)

To test discovery, open the latest release API link above without signing in. A private repository can return HTTP 404 to the app even when an authenticated publisher can download its releases. The app saves a verified update to Downloads and asks Android to open the installer. Only Android 9 requests storage access.
