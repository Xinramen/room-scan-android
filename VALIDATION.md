# Validation

Build performed December 13, 2026 (America/Los_Angeles).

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
