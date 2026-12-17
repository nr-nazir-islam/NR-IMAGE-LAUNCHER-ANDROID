# NR Image Launcher (Android) — permission test build

## Requested permissions only
- Photos / image files: `READ_MEDIA_IMAGES` (Android 13+), `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+), or `READ_EXTERNAL_STORAGE` (Android 12 and older).
- Foreground location: `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION`.

No INTERNET, camera, microphone, contacts, SMS, phone, background location, accessibility service, overlay, boot receiver, or background service permission is declared in this test build.

The app requests the selected permissions at launch, then opens Android's image picker. An image is only previewed; it never executes code.

## Launch from Termux
After installing the APK, run:
```sh
am start -n com.nr.imagelauncher/.MainActivity
```
This launches the visible app only. It does not grant permissions or bypass Android's permission prompts. Grant the requested permissions in the app's Android system dialog.

## Build
Open in Android Studio with JDK 17, or run:
```sh
gradle :app:assembleDebug
```
APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Note
This permission-test build intentionally has no Windows network bridge. Android requires the normal INTERNET permission for LAN communication with a Windows PC; it has been removed to honor the current request for only file and location permissions.
