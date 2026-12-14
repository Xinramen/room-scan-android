# Room Scan Android

Android prototype that scans detected room surfaces and opens an editable 3D
space. No measurements or markers are requested. Blender is optional on a
computer; it is not required on the phone.

## Downloads

- [Android APK — version 0.1.0, debug build](room-scan-0.1.0-debug.apk)
- [Complete Android source project](room-scan-source.zip)
- [Flow chart](BUILD-FLOW.md)
- [Validation results](VALIDATION.md)

The source archive contains the Android app, pinned Gradle wrapper, tests,
PowerShell build script, build instructions, and Blender importer. Extract it
and open the `android` folder in Android Studio.

## Install and use

Requires Android 8.0+ on an ARCore-compatible phone with Google Play Services
for AR. Download the APK and permit installation from the app used to download
it if Android prompts. This is a debug-signed development build.

Scan the floor and walls while moving slowly around the room. Follow coverage
prompts, then finish or explicitly review a partial scan. In the editor, drag
to orbit, pinch to zoom, and tap surfaces to recolour, move or hide them. Saved
spaces remain on the phone. Export creates a ZIP containing OBJ, materials and
project JSON for desktop editing.

## Current limitations

The app captures flat surface candidates, not a complete textured or watertight
room. Furniture tops can be detected as floor candidates. Doors and windows
are not automatically identified or cut out. Real-phone camera capture and
scan accuracy still need device testing.

Build, APK signature verification, four model/export unit tests, and Android
lint passed; lint has warnings but no errors. No room-upload service is used.

APK SHA-256:

```text
6d5cbfb904d135651caffc0b899006222a9f677d04e6c12580e6cc916c152d92
```
