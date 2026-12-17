# NR Image Launcher (Android) — permission test build

## Requested permissions only
- Photos / image files: `READ_MEDIA_IMAGES` (Android 13+), `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+), or `READ_EXTERNAL_STORAGE` (Android 12 and older).
- Foreground location: `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION`.

INTERNET is used only for the HTTPS relay. The app requests image access and foreground location only; it does not request camera, microphone, contacts, SMS, phone, background location, accessibility service, overlay, boot receiver, or background service permissions.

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
The app now includes a foreground-only HTTPS relay client. Pair it using the Vercel pairing code; location access is requested only after you approve a location request on the phone. The Windows companion supports only the fixed allowlisted actions.


## Location security test and Google Maps

The Android app includes a local **RUN LOCATION SECURITY TEST** control. It checks the Android runtime permission state and records whether foreground location permission is absent or already granted. When permission is absent, the test does not request GPS; it records that Android reports access denied.

When the user has granted foreground location permission and explicitly approves a remote location request in the app, the app can read the most recent available foreground location. **OPEN LAST LOCATION IN GOOGLE MAPS** opens that permitted coordinate in Google Maps (or a compatible browser). This uses a Google Maps URL and does not embed the Maps SDK.

This is a defensive permission-enforcement check, not a permission bypass test. It does not attempt to obtain GPS coordinates without Android permission, hide location collection, or run a background location service. Rebuild the APK after source changes.
