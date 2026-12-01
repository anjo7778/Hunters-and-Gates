# Hunters & Gates settings redesign

## Design target

Recreate the approved three-panel, pixel-style settings mockup as a working
native client screen, not a static background or a global resource-pack
replacement. Keep the existing ESC entry and the new-world settings editor.
Use dark blue/slate surfaces, pale metallic edges, blue selected states,
readable typography, a left navigation rail, searchable family cards, a
selected-family inspector and a fixed footer. Adapt to GUI scaling; compact
screens use stacked navigation and the same in-list controls.

## Current candidate

- Themed native buttons retain mouse, keyboard, focus and narration behavior.
- Search matches name, stable family ID and category; category filtering and
  empty results are explicit. Original pixel icons have category fallbacks.
- The desktop inspector reads the selected family's real availability, NPC
  mastery, effective cap, known holders and base eligible awakening odds.
  Its controls edit the same local draft. No fictitious world counters or
  implied NPC access for player-exclusive powers.
- Availability, mastery, opt-in, reservation, starting family, rarity and
  numeric weights retain their existing policy semantics. The new-world
  draft, Apply/Reload, permissions, request IDs, revision conflicts and
  existing unique-ownership migration safeguards are unchanged.
- Countries and Hunter Society remain linked native pages. Their own
  internal screens are not restyled in this change.
- The first pass uses original procedural UI chrome/pixel glyphs and native
  cycle buttons, not a finished custom textured sprite atlas or true
  dropdown popup. Do not claim pixel-identical visuals before review.
- No new gameplay, power, resource pack, release pin or server data schema.

## Verification and integration

Standalone Java 21 bounds/spacing checks were run against the exact
SettingsLayout.java blob ecd75503f9abebd1add0d2417d5b883fc48c7343:
85,224 combinations of GUI-scaled dimensions from 320–1920 by 240–1080
in 8-pixel increments, creation/world and warning/no warning, passed.
JUnit layout checks and native rendered-client search/category regressions
are included. The actual Minecraft runtime was unavailable locally;
Minecraft compilation and rendered evidence must pass hosted CI.

Review in-game screenshots against the approved mockup, especially the
availability, mastery, awakening, upgraded-world warning, new-world and
stale-revision pages. Check common GUI scales, keyboard traversal, long
family names, actual settings transactions, live inspector updates and
clipped/scrollable rows. Review icon and border fidelity, readable controls
and genuine selection menus; polish further where needed. Retain all
existing exact-source native/rendered/save-rejoin gates. Keep this branch
separate until visual review and integration with the main and power lanes
are complete. Never publish or activate a pack from an unverified UI change.
