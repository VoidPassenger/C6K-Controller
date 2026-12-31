# C6K Controller {{version}}

Control your **2025 TCL C6K** over infrared or local Wi-Fi. This first stable release brings the remote, app shortcuts and lock screen controls together in one universal Android APK.

[English guide](https://github.com/VoidPassenger/C6K-Controller/blob/v{{version}}/README.md) · [Português do Brasil](https://github.com/VoidPassenger/C6K-Controller/blob/v{{version}}/README.pt-BR.md) · [Español](https://github.com/VoidPassenger/C6K-Controller/blob/v{{version}}/README.es.md)

## Highlights

- Control the TV over **infrared or local Wi-Fi**. The remote can find the same TV after its network address changes.
- Sync with **Google TV** to open Assistant using the TV microphone and launch supported apps. The standard infrared keys work offline.
- Choose from four themes, adjust the buttons and customize your apps and HDMI shortcuts.
- Keep the remote handy with a home screen widget, notification or an optional large lock screen panel.
- Use the app in English, Portuguese, Spanish, French or Italian. Check for signed releases in Settings.

<table>
<tr>
<td align="center" width="25%"><strong>Remote</strong><br><br><img width="200" alt="Remote" src="https://raw.githubusercontent.com/VoidPassenger/C6K-Controller/v{{version}}/docs/screenshots/home.png"></td>
<td align="center" width="25%"><strong>Apps</strong><br><br><img width="200" alt="Apps" src="https://raw.githubusercontent.com/VoidPassenger/C6K-Controller/v{{version}}/docs/screenshots/apps.png"></td>
<td align="center" width="25%"><strong>Settings</strong><br><br><img width="200" alt="Settings" src="https://raw.githubusercontent.com/VoidPassenger/C6K-Controller/v{{version}}/docs/screenshots/settings.png"></td>
<td align="center" width="25%"><strong>Full notification</strong><br><br><img width="200" alt="Full notification" src="https://raw.githubusercontent.com/VoidPassenger/C6K-Controller/v{{version}}/docs/screenshots/notification.png"></td>
</tr>
</table>

<details>
<summary>Português do Brasil</summary>

Primeira versão estável do C6K Controller para a TCL C6K de 2025. Use infravermelho ou Wi-Fi, personalize os atalhos de apps e entradas e acesse o controle pelos widgets e pela tela de bloqueio. O Google Assistente usa o microfone da TV. A versão de 2026 ainda não foi testada.

</details>

<details>
<summary>Español</summary>

Primera versión estable de C6K Controller para la TCL C6K de 2025. Usa infrarrojos o Wi-Fi, personaliza los accesos a las aplicaciones y entradas, y controla el televisor desde los widgets o la pantalla de bloqueo. El Asistente de Google utiliza el micrófono de la TV. El modelo de 2026 aún no se ha probado.

</details>

## Install

Download **`{{apk}}`** from Assets. One APK covers all the architectures listed below.

| Compatibility | Details |
| --- | --- |
| Android | 9 (API 28) or newer |
| ARM | ARMv7 (`armeabi-v7a`) and ARM64 (`arm64-v8a`) |
| Intel / AMD | `x86` and `x86_64` |
| TV | TCL C6K 2025 with Google TV. The 2026 model has not been tested. |
| Package | `io.github.voidpassenger.controllerc6k` |

Infrared needs a built-in emitter. For Wi-Fi, connect both devices to the same network and select the TV. Holding Power requires infrared. Google TV Remote Service handles pairing. The TV handles voice input. Lock screen controls are optional and depend on Android notification settings.

Android requires the same signing key for updates. If you have a preview signed with a different key, uninstalling it clears your settings and custom shortcuts.

## Verify the APK

Download `SHA256SUMS` into the same folder as the APK. Run `sha256sum -c SHA256SUMS` on Linux or `shasum -a 256 -c SHA256SUMS` on macOS. In Windows PowerShell, compare `(Get-FileHash .\{{apk}} -Algorithm SHA256).Hash` with this digest.

```text
{{hash}}  {{apk}}
```

Independent project. The trademarks and app artwork belong to their respective owners.
