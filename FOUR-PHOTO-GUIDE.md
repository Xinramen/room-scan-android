# Four photos to an editable room

This mode is for one room with four walls and a flat floor/ceiling. It avoids
automatic surface detection. It still needs working ARCore motion tracking;
four imported gallery pictures alone do not supply reliable metric scale.

## Before you start

Turn on the room lights. Keep doors and furniture still. Clean the camera lens.
Choose a route around the four corners that is safe to walk. Stand a step inside
each corner; do not press the phone against the walls. Hold the phone upright
at a comfortable chest/eye level. You do not enter its height or any dimensions.
Use the in-app camera throughout; do not zoom or switch cameras. Keep the app
open while moving so all four views share one tracked coordinate system.

The photos must include both ends of the target wall, where it meets the floor
and ceiling. Step back or angle the camera until all four junctions are visible.
Do not guess corners hidden by furniture: clear the view or use a different
capture position. For an L-shaped room, vaulted ceiling or hidden junctions,
this four-wall mode is not an appropriate reconstruction method.

## Where to stand and aim

```text
     STARTING WALL — target of photos 3 and 4
       A / photo 1 ------------ B / photo 2
       |                              |
       |       walk A → B → C → D      |
       |                              |
       D / photo 4 ------------ C / photo 3
     OPPOSITE WALL — target of photos 1 and 2
```

1. **Photo 1 — near A.** Aim across the room at the opposite wall. Include its
   two floor corners and two ceiling corners. Hold still and capture.
2. **Photo 2 — near B.** Move along your starting wall to its other end. Keep
   the camera open and aim at the SAME opposite wall as photo 1. Capture the
   same four physical corners from this different position. Do not take both
   photos while standing in the same place and rotating the phone.
3. **Photo 3 — near C.** Continue to the next corner around the room. Turn to
   face the wall you originally stood beside (A–B). Include its two floor and
   two ceiling junctions, hold still, and capture.
4. **Photo 4 — near D.** Move along to the final corner and aim at the SAME
   starting wall as photo 3. Capture those same four physical corners again.

At each photo the app freezes the image and asks you to tap, in order:
**floor-left → floor-right → ceiling-right → ceiling-left**, as they appear in
that image. The outline should trace the target wall. You are identifying
visible junctions, not entering measurements. Undo a misplaced tap or retake
the photo if a junction is out of frame. For photo 2 match the wall from photo
1; for photo 4 match the wall from photo 3.

## How the four images become a model

```mermaid
flowchart TD
    A[Read guide; choose four-wall room] --> B[Initialize camera and motion tracking]
    B --> C[Capture views 1 and 2 of opposite wall]
    C --> D[Mark matching floor and ceiling corners]
    D --> E[Capture views 3 and 4 of starting wall]
    E --> F[Mark matching floor and ceiling corners]
    F --> G[Unproject taps using each view's camera matrices]
    G --> H[Triangulate matching rays in tracked metres]
    H --> I{Baseline, ray agreement and room geometry valid?}
    I -- No --> J[Explain problem; retake affected views or restart]
    J --> C
    I -- Yes --> K[Fit level floor and ceiling; create four vertical walls]
    K --> L[Inspect/edit 3D shell; save or export photos and geometry]
```

Each capture records the displayed camera image, its timestamp, world-space
camera origin and inverse view-projection matrix. This keeps the displayed
pixel coordinates and the reconstruction rays aligned, including portrait
rotation and cropping. Two corresponding rays determine a 3D corner by their
closest approach. No wall/floor plane detector is used for this calculation.

Reject weak baselines, near-parallel rays, intersections behind the cameras,
large disagreement between paired rays, inconsistent floor/ceiling heights,
crossed footprints and very small/implausible rooms. Fit the accepted corners
to a level floor, flat ceiling and vertical walls; do not force right angles.
Output six editable surfaces. Store the four photos, taps and camera metadata
with the project and include them in exports for inspection/reconstruction.

This produces an estimated structural shell, not survey-grade CAD or a
photorealistic reconstruction. Photo texture projection and automatic
door/window cutouts are separate future stages. Motion-tracking drift,
inaccurate taps and obscured corners can still make the result inaccurate.

## Why this method

Ordinary four-corner photos have wide viewpoint changes, repeated textures and
often blank walls. Treating them as a panorama cannot recover depth. The app
instead uses tracked camera poses and explicit matching corner observations.
This makes the geometry problem constrained and provides failure checks.

References:

- [magicplan corner marking and ceiling capture](https://help.magicplan.app/scan-a-room-in-seconds-using-lidar)
- [ARCore camera projection and view matrices](https://developers.google.com/ar/reference/java/com/google/ar/core/Camera)
- [ARCore environment limitations](https://developers.google.com/ar/design/environment/definition)
