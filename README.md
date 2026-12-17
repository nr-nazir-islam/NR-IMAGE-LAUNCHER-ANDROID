# NR Image Launcher (Android)

A transparent Android image launcher with an optional, explicitly paired connection to a Windows PC.

## Important behavior
- On first launch, the app opens Android's system photo/file picker. Android asks the user to select a file; the app does not request unrestricted storage access.
- Selecting an image only previews it. An image never executes code or launches an attached payload.
- Windows connection is optional and requires the user to enter the PC address and port, then tap Connect.
- The companion PowerShell listener is restricted to a small read-only command allowlist. It does not accept arbitrary shell commands, elevate privileges, or run as Administrator.
- Keep the PC listener on a trusted private network only. Do not expose its port to the internet.

## Android build
Open this project in Android Studio (JDK 17, Android Gradle Plugin 8.5.2) or run:

```bash
gradle :app:assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Windows companion
See `windows/Start-NRTerminalBridge.ps1`. Run it in a normal, non-Administrator PowerShell/Windows Terminal window. It displays the PC's local IPv4 addresses and listens only on the local network. The bridge accepts only the documented read-only commands.

## Pairing
1. Start the Windows companion on the PC.
2. Note the displayed LAN IPv4 address and port.
3. In the Android app, enter the address and port and tap Connect.
4. Use the built-in buttons for the supported read-only commands. No arbitrary command textbox is provided.

This is a starter project. Use it only on devices and networks you own or are authorized to use.
