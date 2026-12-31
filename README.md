<div align="center">

<strong>English</strong> &nbsp;·&nbsp; <a href="README.pt-BR.md">Português (Brasil)</a> &nbsp;·&nbsp; <a href="README.es.md">Español</a>

# C6K Controller

[**Stable release 3.0.0**](https://github.com/VoidPassenger/C6K-Controller/releases/tag/v3.0.0)

An Android remote built specifically for the **2025 TCL C6K**. The 2026 model has not been tested.

**Android 9+** &nbsp;·&nbsp; **IR + Wi-Fi** &nbsp;·&nbsp; **Google TV**

[**Download APK**](https://github.com/VoidPassenger/C6K-Controller/releases/latest) &nbsp;·&nbsp; [Build guide](docs/BUILD.md) &nbsp;·&nbsp; [GitHub Actions](https://github.com/VoidPassenger/C6K-Controller/actions/workflows/android.yml)

</div>

<table>
<tr>
<td align="center" width="25%"><strong>Remote</strong><br><br><a href="docs/screenshots/home.png"><img src="docs/screenshots/home.png" width="220" alt="Remote"></a></td>
<td align="center" width="25%"><strong>App launcher</strong><br><br><a href="docs/screenshots/apps.png"><img src="docs/screenshots/apps.png" width="220" alt="App launcher"></a></td>
<td align="center" width="25%"><strong>Settings</strong><br><br><a href="docs/screenshots/settings.png"><img src="docs/screenshots/settings.png" width="220" alt="Settings"></a></td>
<td align="center" width="25%"><strong>Full notification</strong><br><br><a href="docs/screenshots/notification.png"><img src="docs/screenshots/notification.png" width="220" alt="Full notification"></a></td>
</tr>
</table>

## Choose a connection

Tap **Next**. You can sync with Google TV now or tap **Not now**. Use the connection icon at the top right of the remote to switch between infrared and Wi-Fi.

The remote follows your phone’s language by default. Choose a language on the [welcome screen](docs/screenshots/welcome.png) or in **[Settings → Language](docs/screenshots/languages.png)**. The app supports English, Brazilian Portuguese, Spanish, French and Italian, with English as the fallback. Select **System default** to follow the phone again.

| | Infrared | Wi-Fi |
| --- | --- | --- |
| Setup | Point a phone with an IR emitter at the TV. This is the default mode. | Connect both devices to the same network. Select the TV or enter its local IP address. |
| Inputs and numbers | The physical **Input** and **123** commands open the TV's menus. | Pick a named input or enter numbers on the phone. |
| Apps | Use the six dedicated IR shortcuts. | Choose installed apps or enter an Android package name. |
| Typing | Use the TV's on-screen keyboard. | Select a text field on the TV and type on the phone. |

Wi-Fi uses the local MagiConnect protocol and reconnects to the last TV. A short power press uses the selected connection. Waking the TV over Wi-Fi depends on network standby. Holding Power always uses infrared.

If your router changes the TV’s IP, the remote looks for the same TV on the local network and verifies its identity before moving commands to a new address. If automatic discovery is blocked, tap the connection icon, choose **Wi-Fi** and enter the IP from the TV’s network settings. **Forget Wi-Fi connection** removes the saved Wi-Fi TV while keeping Google TV pairing, shortcuts and themes. Google TV verifies its saved key separately. If the TV revokes authorization, sync again.

### [Sync remote](docs/screenshots/sync.png)

Connect your phone and TV to the same Wi-Fi network. Select your TCL or enter its IP address. Enter the six characters displayed for **C6K Controller** on the TV. To pair later or change TVs, open **Settings → Sync remote**. The phone stores the TV’s public key fingerprint and address. The pairing code is never saved.

- **Google Assistant** uses the Google TV Remote Service’s Search key in either mode. Only this button needs Wi-Fi when using the standard IR remote. The other IR buttons continue working offline. The app starts connecting to the paired TV when you open the remote. Your first tap waits for the connection to be ready.
- **[Open via Google TV](docs/screenshots/link.png)** is an optional shortcut. Press and hold YouTube, Netflix, Prime Video, Disney+, Plex or Twitch, then choose the Google TV action. Link handling depends on the TV app version. Normal taps keep using dedicated IR commands or MagiConnect. See [supported app links](https://www.home-assistant.io/integrations/androidtv_remote/#launching-activities).

## Make it yours

- **Apps** starts with Netflix, YouTube, Prime Video, Disney+, Globoplay and TCL Channel. Tap the pencil to add, reorder or replace shortcuts. Crop your own artwork to 16:9, ideally 640 × 360 px. The remote fits app images to the same rounded 16:9 frame. If the TV only shares a square icon, the remote looks for a matching TV banner on your phone and otherwise extends the icon background.
- **Appearance** includes Dark, Light, Amoled and [Purple](docs/screenshots/purple.png). Pick from ten accent colors, three launcher icons and three button styles, including Outline. Power stays red. You can also invert the keys, show labels and adjust their size and corners. Purple starts with Violet and a dark header. Channels are on the left and volume on the right.
- **[Remote design](docs/screenshots/design.png)** offers Full height, With margins and [Borderless remote](docs/screenshots/borderless.png). The app stays in portrait on phones.
- **[App icon](docs/screenshots/launcher.png)** offers three adaptive designs. The new default, Remote, follows the theme. Orbit and Original also follow your accent color.
- **Inputs** lets you label HDMI ports and assign icons to a console, player or computer.
- **Quick controls** give the home screen widget and notification separate Simple, Full, Media, TV and Custom layouts. Drag, resize or rotate buttons in Custom. Media uses left, OK and right, so playback behavior depends on the TV app.

The [Full home screen widget](docs/screenshots/widget-full.png) fits the D-pad between the side buttons. If you only see a row of shortcuts, enlarge the widget to make room for the D-pad.

## Lock screen

In **Settings → Lock screen**, enable **Show on lock screen** and choose [Simple](docs/screenshots/lock-simple.png) or [Full](docs/screenshots/lock-full.png). Expand the notification for the directional pad. The regular notification layout returns after unlock.

**[Large panel](docs/screenshots/lock-panel.png)** opens a larger remote over the lock screen. Choose it in **Lock screen layout** and tap **Open panel** in Settings or the notification. Leave the panel open when you turn off the display to see it again when you wake the phone. Tap × to close it. The system may still require authentication to open the panel.

The public controls omit the TV name. Anyone holding the locked phone may be able to operate the TV. Android and the phone manufacturer decide whether controls are visible and which actions require unlocking. If you only see the icon, tap it or expand the notification shade. Check **Android visibility** if nothing appears.

## Updates and support

Open **[Settings → App](docs/screenshots/app-settings.png)**. **Update alerts** checks GitHub on launch and when you return, with at least two minutes between automatic checks. While the remote stays open it checks every ten minutes. Turn it off to skip automatic requests. **Check for updates** works anytime. The check contacts GitHub without sending your TV name, IP address on the local network or remote history. The update check needs a public GitHub release. A build with a different signing key cannot update the installed app. Automatic alerts stay visible for at least two seconds to prevent accidental dismissal. You can start the download immediately.

If a panel is open, the [update alert](docs/screenshots/update-alert.png) waits. A dot on the settings icon and a [card in Settings](docs/screenshots/update-card.png) let you reopen it. After you dismiss an alert, the same version can be shown again on a later visit after 30 minutes. A newer release can appear immediately. The screenshots use an example version.

1. Choose **Download and install**. The remote checks the SHA-256 digest, package name, version and signature before saving the APK in Downloads.
2. If prompted, allow this source for C6K Controller and return to the app. Confirm the update in the Android installer. On Android 9, saving to Downloads also needs storage access.
3. Open **[About](docs/screenshots/about.png)** and tap **GitHub** to visit the repository. [Report a bug or request a feature](https://github.com/VoidPassenger/C6K-Controller/issues) there.

C6K Controller is a nonprofit project by **VoidPassenger**. It was tested only on the 2025 TCL C6K. TCL is unaffiliated with this app and does not provide support for it.

## Install and verify

Download the universal APK and `SHA256SUMS` from the [same release](https://github.com/VoidPassenger/C6K-Controller/releases). Compare the SHA-256 checksum before installing. On Linux, run `sha256sum -c SHA256SUMS`. On Windows, run `Get-FileHash .\C6K-Controller-*.apk -Algorithm SHA256` and compare the result with the release.

| Requirement | Supported |
| --- | --- |
| Android | 9 (API 28) or later |
| Architectures | ARMv7 (`armeabi-v7a`), ARM64 (`arm64-v8a`), `x86`, `x86_64` |
| Package | `io.github.voidpassenger.controllerc6k` |
| Hardware | The APK contains no native libraries. IR commands require an emitter. |

If IR appears unresponsive, open **Settings → Test infrared** and test Volume + with the TV on. Try 38 kHz first, then 56 or 58 kHz. Android can report emitter support, but only the TV's response confirms the profile.

[Build, test and release](docs/BUILD.md) · [Report an issue](https://github.com/VoidPassenger/C6K-Controller/issues)

Independent project. TCL and the featured app names and logos belong to their respective owners.
