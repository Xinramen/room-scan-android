# Room Scan Android

The flow below was created before implementation. No measurement entry is part
of the capture or editing flow.

Version 0.3.0 makes the [four-photo flow](FOUR-PHOTO-GUIDE.md) the primary
capture mode. Its four tracked views and user-marked junctions triangulate a
six-surface shell without plane detection. The original automatic surface
scanner below remains explicitly experimental.

```mermaid
flowchart TD
    A[Home: scan or reopen local project] --> B{Camera permission and ARCore ready?}
    A --> U[Check public GitHub update metadata]
    U --> V{Newer version available?}
    V -- No --> A
    V -- Yes --> W[Offer Update app]
    W --> X[Download and verify hash, package, version and signing key]
    X --> Y[Request Android install permission if needed]
    Y --> Z[Android confirms installation; saved rooms retained]
    Z --> A
    B -- No --> C[Explain requirement and retry or return home]
    C --> B
    B -- Yes --> D[Start tracked camera capture]
    D --> E[Walk around room; accumulate plane polygons in metres]
    E --> F{Tracking, movement and surface coverage sufficient?}
    F -- No --> G[Show missing coverage and continue scanning]
    G --> E
    F -- Yes --> H[Freeze detected surface mesh]
    E --> P[Explicitly review partial scan]
    P --> H
    H --> I[Editable 3D view]
    I --> J[Orbit, zoom, select, recolour, move, hide, undo]
    J --> I
    I --> K[Save locally or export project plus OBJ and MTL]
    K --> I
    I --> L[New scan]
    L --> B
```

Implementation mapping: `MainActivity` owns navigation, permissions, ARCore
installation and persistence. `ScanView` owns camera rendering and tracked
surface acquisition. `RoomModel` owns portable geometry, editing and exports.
`EditorView` owns orbit, zoom, picking and 3D drawing.
`GitHubUpdater` owns release checks and the Android installer handoff;
`UpdatePolicy` validates metadata, and `UpdateProvider` grants read-only access
to the verified APK. Updates do not prompt during capture or editing.

The coverage check is a heuristic, not a completeness guarantee: an upward
horizontal plane, three vertical planes and camera travel of at least 1 metre.
Plane detection is not semantic room reconstruction: furniture tops can appear
as horizontal surfaces, and windows/doors are not automatically cut out. The
editor labels surfaces as candidates; no inferred walls close unobserved gaps.
Partial scans are explicitly labeled. A future reconstruction stage can consume
the exported geometry without changing the measurement-free capture contract.
