# Civic interface and native tablet visual redesign

This lane is based on the approved Countries, Hunter Society and Hunter Tablet
concepts. It is a first implementation, not a pixel-identical visual acceptance.

## Implemented source scope

- Countries: Overview, City sites, Rankings, Relations, Names & laws, and the
  new-world country editor. Wide screens have an independently searchable and
  pageable country directory, records and national inspector. The regional
  schematic is drawn from public saved country rectangles and planned city
  coordinates. It is not a terrain map or a claim that cities have generated.
- Society: all eight existing pages use the shared navigation, compact native
  records, separate search and transaction fields, and a record inspector.
  Native action names, value hints, authenticated requests and save data are
  preserved. Public rows remain server-projected rather than invented dashboard
  statistics. The native Hub remains accessible.
- Hunter Tablet: the original world-entry native Hunter Society hub opens a
  device home with shortcuts into the actual Countries, Society and powers
  screens. The original hub instance is available via Native Hunter Hub; the
  native guild, team, raid, gate and profile subpages are **not** replaced yet.
  No input packet is intercepted, no ownership check is bypassed and no new
  tablet-only transaction engine is introduced.

## Art and layout

The original art in assets/huntersgates/textures/gui/civic_theme.png is cropped
from the three generated concept images approved in the UI design conversation:
a skyline strip, decorative blue crystal, national crest, portal, metal bezel
and ornamental frame. No fake concept numbers or text are included. The
128x64 texture is deliberately small in this first candidate; sharper
higher-resolution frame, button, emblem, icon, portrait and background assets
and closer reference spacing remain visual refinement work. Native Minecraft
fonts and native widgets remain in use. The three-panel layout targets GUI
scale 2 at desktop resolutions and falls back to a compact layout on smaller
logical viewports; global GUI scale is never changed by production UI.

Artwork SHA-256: d1ec6a03b37136592b69918eb0a062019f31d4624e1c35198d75f4d89bf3b6dd.
Reference image SHA-256 (Countries, Society, Tablet respectively):
7649974bc9e71095c94e3d1998600cf8c791eafaa36c22b8cb820ae922a4aeb2,
4bbd4abe6e3493dd4c868192b46014694fe6f8d90a4b8c2b6ac04c67cb33bd7f,
aac7db0684cfdcbb56d1af5a595d843846b54fe881064f918384f6f2fdcfe0f1.

## Acceptance

Require fresh unit, native and rendered-client checks on the exact candidate.
The rendered fixture opens the native tablet, verifies its compact and wide
home and then accesses the original native roster, and captures both wide
Countries and Society layouts. All prior country creation, migration,
diplomacy, policy, Society purchase/escrow, registration, conflict and
save/rejoin checks remain. Review actual captures against the concepts before
calling the visuals complete. Do not promote a source candidate as a published
Test Studio build; preserve the active 0.5.0-alpha.2 pin until release gates.
