# Room Scan Android

Native Android prototype built from [BUILD-FLOW.md](BUILD-FLOW.md). Requires
Android 8.0+ and an ARCore-supported phone with Google Play Services for AR.
No user-entered measurements, marker, floor plan or account is required.

## Update from GitHub inside the app

Version 0.2.0 introduces the updater. Install this version over 0.1.0 once;
do not uninstall the old app. Future builds can be fetched using **Check for
updates** on Home. The app also checks automatically on entering Home through
an activity resume, with a one-hour cooldown after a successful check. New
versions are offered as **Update app**. It downloads the APK from the public
repository itself and opens Android's installer. No GitHub sign-in or browser
download is needed. Android still requires installation approval and, on first
use, permission for Room Scan to install packages.

The updater checks `update.json` in `Xinramen/room-scan-android` on `main`.
It accepts strictly newer version codes, HTTPS APKs from that repository, the
declared size and SHA-256, the same application ID, and exactly the installed
signing identity. Incomplete or mismatched downloads cannot reach installation.
It preserves local projects through normal Android app updates.

For future fixes, run `./android/tools/publish-update.ps1 -Notes 'Describe the fix'`
from PowerShell in the source workspace. It increments the version, builds and
tests, stages the APK and source, then commits and pushes to GitHub through a
separate checkout. See [PUBLISHING.md](PUBLISHING.md). Publishing source alone
does not update installed apps. Keep the original ignored signing key privately
backed up; `build-apk.ps1` rejects a missing or different key. Never upload it.

The initial permission/installer flow must still be tested on a real phone.
Network failures leave scanning/editing available and allow manual retry.

## Use

1. Install the debug APK on a compatible phone. Open Room Scan and grant camera
   permission. Install/update Google Play Services for AR when prompted.
2. Choose **Four-photo room**. Read its position-by-position instructions and
   [the full guide](FOUR-PHOTO-GUIDE.md). Capture photos 1/2 of the same opposite
   wall from the ends of your starting wall, then photos 3/4 of the starting
   wall from the opposite corners. Keep the app open between positions.
3. On each frozen photo, mark floor-left, floor-right, ceiling-right and
   ceiling-left. All four target-wall junctions must be visible. Retake rather
   than guessing a hidden junction. The app triangulates matching rays and
   rejects inconsistent geometry. No plane detector is needed for this mode.
4. Drag to orbit, pinch to zoom, and tap a surface to select it. Change colour,
   move along its normal, or hide it. The Surfaces list selects/restores hidden
   surfaces. Undo restores the previous geometry and materials.
5. Save locally or Export to a location selected through Android's file picker.
   The ZIP contains `project.json`, `room.obj`, `room.mtl`, and import instructions.

The old **Experimental automatic surface scan** remains available as an
alternative; its overlays and coverage prompts depend on detected planes and
do not establish a full room.

Scans are saved automatically on entering the editor and when leaving it. Home
lists saved projects. OBJ omits hidden surfaces; JSON retains them. Exported
geometry is in metres in ARCore's right-handed Y-up world coordinates.

## Blender

Extract the ZIP and import `room.obj` with Forward -Z and Up Y. Keep `room.mtl`
beside it. Alternatively use the provided JSON importer to retain hidden surfaces:

```powershell
blender --background --python android/blender/import_room.py -- project.json room.blend
```

Blender does not run on the phone. Its importer is provided for desktop processing;
no render server or Blender runtime is bundled into the APK.

## Scope and accuracy

The four-photo mode fits a closed structural shell for a four-wall room with
a flat floor/ceiling. Scale comes from AR tracking and is an estimate. It uses
manually identified junctions, not automatic corner recognition. It does not
remove furniture, classify fixtures, cut doors/windows, or apply photographic
textures. Photos and calibration are retained locally and included in export.
The editor uses flat colours and a perspective polygon renderer. This is not
survey-grade CAD and needs real-device validation.

In the legacy automatic mode, the finish gate requires an upward horizontal candidate, three vertical
candidates and at least 1 metre displacement from the initial camera position.
This is a capture cue, not proof of a full room or reliable dimensions. Tracking
loss disables finishing until tracking recovers. Partial export stays available.

The app itself does not upload scans. Google's AR runtime has its own data
processing policies, linked prominently on Home. Depth API and cloud anchors
are not enabled. A future iOS capture client can target the versioned JSON model.

## Build

Pinned toolchain: Java 17, Gradle 8.11.1, Android Gradle Plugin 8.9.1, Android
SDK platform 35, build tools 35.0.0, ARCore 1.48.0. Dependencies require network
on the first build. From PowerShell:

```powershell
./android/build-apk.ps1 -JavaHome 'C:/path/to/jdk17' -AndroidSdk 'C:/path/to/sdk'
```

The script builds a debug-signed APK, runs Android lint and JVM model/export
tests. Output: `android/app/build/outputs/apk/debug/app-debug.apk`. Gradle and
Android user caches and the debug key stay under ignored `android/.gradle`.
This is a development build, not a Play Store release. The included Gradle
wrapper pins its distribution and checksum; a separate Gradle installation is
not necessary. [Validation results](VALIDATION.md) distinguish build checks from
real-device checks.

## Phone acceptance checks

- Permission denied, permission permanently denied, unsupported device, AR
  installation and camera-in-use errors produce recoverable guidance.
- Camera orientation and plane outlines align on a real device.
- Scan a floor and several walls; verify no manual scale entry occurs.
- Pause/resume scanning, lose/recover tracking, cancel, and start a new session.
- Confirm selected surfaces, hidden restoration, undo and reopening saved edits.
- Export via Android's document picker; open the OBJ and JSON in Blender.
- Compare dimensions against an independently measured test room during developer
  validation; no such measurement is requested in the product flow.

Real-device acceptance checks are required before treating scanning as validated.

References: [ARCore setup](https://developers.google.com/ar/develop/java/enable-arcore),
[ARCore privacy requirements](https://developers.google.com/ar/develop/privacy-requirements),
[AGP 8.9 compatibility](https://developer.android.com/build/releases/agp-8-9-0-release-notes).
