# Validation

Build performed December 13, 2026 (America/Los_Angeles).

## Version 0.3.0 — four-photo reconstruction

- Build, APK assembly and Android lint passed with the guided capture mode.
- Fourteen JVM tests passed: five new four-photo tests plus the nine previous
  model/export and update tests. Synthetic calibrated views reconstruct a
  4-by-5-by-2.6 metre shell; repeated positions, mismatched corner labels,
  parallel/disagreeing rays are rejected. Tests also verify capture metadata
  survives independent snapshots and all four image files enter the export.
- The new mode disables plane detection and uses tracked camera matrices plus
  user-marked junctions. Display-oriented framebuffer capture and calibration
  are implemented but have not been validated on a physical Android camera.
- No real-photo accuracy, photorealistic texture, automatic corner recognition
  or survey-grade dimension claim is made. A real-phone capture test is still
  required. Test the four guide positions and reject hidden/out-of-frame corners.

## Version 0.2.0 — GitHub updates

- Android compilation, APK assembly and lint passed with the updater included.
- Nine JVM tests passed (four existing model/export tests and five update-policy
  tests). Update tests cover version gating, trusted URLs, metadata size/package
  checks, incomplete/corrupt downloads and matching signing identities.
- The updater downloads from the public repository, verifies APK size/hash and
  installed signing identity, then delegates installation to Android.
- The local original signing key is retained. A public certificate fingerprint
  is pinned in source; the private key remains ignored and is excluded from ZIPs.
- Real-device permission, installer and update-data-preservation checks remain
  untested because no Android phone is connected. No silent-install claim is made.

## Initial version 0.1.0

- `assembleDebug`: passed with Java 17, Gradle 8.11.1 and Android SDK 35.
- `lintDebug`: passed with zero errors. Remaining warnings include the pinned
  older ARCore dependency, portrait orientation, editor draw allocations, and
  platform attributes ignored on older Android releases. No lint baseline or
  error suppression was added.
- `testDebugUnitTest`: four tests, zero failures/errors. Covers independent
  project snapshots for undo, JSON round-trip, schema rejection, coverage gates,
  ZIP entries, OBJ triangle indices, units and hidden-surface export handling.
- Standalone `RoomGeometryTest`: passed plane transforms, rotated normals,
  polygon picking, coverage gates and degenerate geometry rejection.
- `apksigner verify --verbose`: passed; APK Signature Scheme v2; one debug signer.
- `aapt dump badging`: application `com.roomclear.scan`, version `0.1.0`, minimum
  API 26 (Android 8), target API 35.
- Blender importer: Python syntax compilation passed. Blender execution was not
  available and is not claimed as tested.
- `adb devices`: no connected Android device. Camera/ARCore installation,
  lifecycle, rendering, scan accuracy, touch interaction and document-picker
  acceptance require real-device testing using the README checklist.

The supplied APK is a functional source implementation and compiled development
artifact. These checks do not establish end-to-end scan quality or production
readiness. No new paid image-model calls were made.
