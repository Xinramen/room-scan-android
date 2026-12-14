# Room Scan Android

Scan room surfaces with an Android phone and edit the resulting 3D space. No measurements or markers. Blender is optional on a computer.

## Install once, then update inside the app

1. [Download version 0.2.1](./room-scan-0.2.1-debug.apk?raw=true) on your Android phone and install it over the previous version. Do not uninstall: the signing key and app ID are unchanged, so Android can preserve saved rooms.
2. Open Room Scan. Future versions are checked automatically when you open the Home screen (at most once an hour after a successful check).
3. Tap **Update app** when offered, or **Check for updates** on Home. The app fetches the APK itself; there is no need to visit GitHub.
4. On the first in-app update, Android asks you to allow Room Scan to install updates. Each installation still needs Android's confirmation.

An update is still an APK download, handled inside Room Scan. It is not a silent install or a code change without a new build. A fix must be built, signed, and published with a higher versionCode.

## Project and documentation

- [Browse Android source](./android)
- [Complete Android source](./room-scan-source.zip)
- [Capture and update flow chart](./BUILD-FLOW.md)
- [Validation and remaining device checks](./VALIDATION.md)

Requires Android 8+ and an ARCore-compatible phone. Geometry is detected flat surface candidates; this version does not produce a textured or fully enclosed room. Device scanning and installer acceptance still require real-phone testing.

## Publish future fixes

Run `./android/tools/publish-update.ps1 -Notes "Describe the fix"` in PowerShell from the source workspace. It increments the version, builds and tests, stages the source and APK, commits and pushes to this repository, and verifies the public download. Git must be signed in through Git Credential Manager. The original signing keystore must be restored privately when using a new computer; never upload it. See [publishing instructions](./android/PUBLISHING.md).

Latest changes: Set up Git publishing for future tested fixes and signed in-app updates.

Current APK SHA-256: `ddf4348564764703017a908de1e83800814790c9c37ecca40d937bbd644999d5`.
