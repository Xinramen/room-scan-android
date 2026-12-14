# Room Scan Android

Scan room surfaces with an Android phone and edit the resulting 3D space. No measurements or markers. Blender is optional on a computer.

## Install once, then update inside the app

1. [Download version 0.2.0](./room-scan-0.2.0-debug.apk?raw=true) on your Android phone and install it over the previous version. Do not uninstall: the signing key and app ID are unchanged, so Android can preserve saved rooms.
2. Open Room Scan. Future versions are checked automatically when you open the Home screen (at most once an hour after a successful check).
3. Tap **Update app** when offered, or **Check for updates** on Home. The app fetches the APK itself; there is no need to visit GitHub.
4. On the first in-app update, Android asks you to allow Room Scan to install updates. Each installation still needs Android's confirmation.

An update is still an APK download, handled inside Room Scan. It is not a silent install or a code change without a new build. A fix must be built, signed, and published with a higher versionCode.

## Project and documentation

- [Complete Android source](./room-scan-source.zip)
- [Capture and update flow chart](./BUILD-FLOW.md)
- [Validation and remaining device checks](./VALIDATION.md)

Requires Android 8+ and an ARCore-compatible phone. Geometry is detected flat surface candidates; this version does not produce a textured or fully enclosed room. Device scanning and installer acceptance still require real-phone testing.

## Publish future fixes

The source ZIP includes the build instructions, updater, and release preparation script under android/tools. Keep the existing local signing keystore private and backed up. A different signing key will be rejected. Build/test a higher version, stage its versioned APK, updated source ZIP and update.json, then commit them together to main.

Current APK SHA-256: `46bb26340944df963a8dc862e91926c844813a51a54956c62d0d1702110ae62c`.
