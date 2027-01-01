# Income Tax Statement

A bilingual, offline Android income tax calculator. The Android app bundles `index.html` locally in a WebView; it does not need an internet connection. Income entries and language preference are stored on the device. PDF export creates a table-formatted PDF and saves it directly in Downloads (Android 10 and later); older Android versions ask where to save the file.

## Build the APK

With Android SDK 36 and JDK 17 or later installed:

```powershell
./gradlew.bat assembleDebug
```

The installable debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Install on a phone

Copy the APK to the Android phone, open it, and approve installation for the file manager/browser if prompted. The APK is debug-signed for direct sideloading; it is not a Play Store release.

Tax is calculated progressively using the rates displayed in the app. This is an estimate based on the user-provided slabs, not a tax filing or official tax advice.
