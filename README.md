# Room Scan Android

Build an estimated four-wall room from four guided, tracked camera photos and matching corner marks. No measurements or markers. Blender is optional on a computer. The old automatic surface scan remains experimental.

## Install once, then update inside the app

1. [Download version 0.3.0](./room-scan-0.3.0-debug.apk?raw=true) on your Android phone and install it over the previous version. Do not uninstall: the signing key and app ID are unchanged, so Android can preserve saved rooms.
2. Open Room Scan. Future versions are checked automatically when you open the Home screen (at most once an hour after a successful check).
3. Tap **Update app** when offered, or **Check for updates** on Home. The app fetches the APK itself; there is no need to visit GitHub.
4. On the first in-app update, Android asks you to allow Room Scan to install updates. Each installation still needs Android's confirmation.

An update is still an APK download, handled inside Room Scan. It is not a silent install or a code change without a new build. A fix must be built, signed, and published with a higher versionCode.

## Project and documentation

- [Browse Android source](./android)
- [Complete Android source](./room-scan-source.zip)
- [Capture and update flow chart](./BUILD-FLOW.md)
- [Detailed four-photo capture instructions and reconstruction method](./FOUR-PHOTO-GUIDE.md)
- [Validation and remaining device checks](./VALIDATION.md)

Requires Android 8+ and an ARCore-compatible phone. On Home choose **Four-photo room** and follow its instructions. Photos 1/2 show the same opposite wall; photos 3/4 show the same starting wall. Mark floor-left, floor-right, ceiling-right and ceiling-left on each frozen image. The app triangulates the matching rays and fits a level floor, flat ceiling and four vertical walls, rejecting inconsistent captures. It does not depend on detected wall/floor planes. It still needs motion tracking and visible junctions. The result is an estimated shell with editable colours, not a textured scan or survey-grade CAD. Real-phone capture and installer acceptance still require device testing.

## Publish future fixes

Run `./android/tools/publish-update.ps1 -Notes "Describe the fix"` in PowerShell from the source workspace. It increments the version, builds and tests, stages the source and APK, commits and pushes to this repository, and verifies the public download. Git must be signed in through Git Credential Manager. The original signing keystore must be restored privately when using a new computer; never upload it. See [publishing instructions](./android/PUBLISHING.md).

Latest changes: Guided four-photo capture: mark matching floor and ceiling corners to triangulate a closed editable room shell without automatic surface detection. Includes per-photo instructions, retakes and photo/calibration export.

Current APK SHA-256: `78799c79b11bb512e384a43c780b8f07bb7449b3eb00be4adb34a50bea356e8d`.
