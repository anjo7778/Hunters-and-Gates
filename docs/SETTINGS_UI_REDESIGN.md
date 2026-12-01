# Hunters & Gates settings redesign

## Design target

Recreate the approved three-panel pixel-style settings mockup as a working
native client screen, not a static background or a global resource-pack
replacement. Retain the ESC entry and the new-world editor. Use dark blue/slate
surfaces, pale metallic edges, blue selection states, readable typography,
a left navigation rail, searchable family cards, selected-family inspector
and fixed footer. Adapt to GUI scaling; smaller screens use stacked navigation
and the same in-list controls.

## Implemented revisions

- Themed native controls retain mouse/keyboard events, focus and narration.
  Desktop navigation includes original pixel icons; wide family rows use
  inline controls to display more entries without sacrificing the small-screen
  stacked layout.
- Search matches names, stable IDs and categories. The category chooser opens
  an actual selection menu; empty results clear the inspector selection.
- Anchored native choice menus provide direct availability, rarity, mastery
  mode, mastery cap and initial-awakening selection instead of click cycling.
  The starting-power picker includes a searchable, paginated catalogue.
  Cancel and outside-click dismiss the modal without changing policy. Selecting
  a value only edits the existing local draft; Apply remains authoritative.
- The desktop inspector reads actual availability, mastery, effective cap,
  known holders and base eligible odds. No invented counters or implied NPC
  access for player-exclusive families.
- Preserve native policy semantics, local new-world drafts, Apply/Reload,
  owner validation, request IDs, stale revisions and save migration safeguards.
  Country and Hunter Society buttons retain their native destination screens.
- Paint original panel chrome **after** vanilla background blur, then render
  native controls. The first rendered test exposed the title and panel art
  being blurred by the previous draw order; the second revision fixes this
  ordering and makes the wider presentation an explicit test target.
- No new gameplay, power, resource pack, release pin or server schema.
  The art uses original procedural chrome and pixel symbols. This is not yet
  a claim of pixel-perfect equivalence to the reference artwork.

## Verified checkpoint and current acceptance

The first revision, head `fe323b4bd903307f0a41ba0e4f0f0b586adbdd7b`,
was tested at PR integration commit `8a2adcd4a849ee15d4ccc215af8257da833ca394`.
[Native and rendered workflow 46668064462](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46668064462)
passed both build-and-test (including native GameTests with and without Hunter
Society) and the rendered client; its result.json contains 2,159 passing
recorded checks. [Compatibility 46668064378](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46668064378)
passed. That compatibility run uses the existing locked pack, not a published
new UI addon. The captured 960x540 GUI-scale-2 frames were inspected: native
controls worked, but the compact layout and blurred header fell short of the
approved three-panel mockup.

The revised exact layout blob `384a1844ccce5331fc1e120ae344b8420faf5cff`
was independently compiled with Java 21 and checked for navigation, panel,
list, footer and inspector bounds at every integer width 320–1920 and height
240–1080, in creation/world and warning/no-warning modes. All **5,385,764**
combinations passed (4,264,188 wide; 1,121,576 compact; 3,931,704 dense).
These are coordinate checks, not in-game visual acceptance.

The updated native client fixture exercises dropdown selection, starting-power
search and cancel, category selection, original permission/revision checks,
and a GUI-scale-1 desktop capture named settings_mastery_wide. It restores
GUI scale 2 and verifies that the draft stays intact. The evidence verifier
requires the real desktop capture and its layout observations. The second revision was tested at head `1eb90541b9f8aea5a6019affbcb73c00b9c3941f`
(PR integration `51a6f0fd37fde901df38aa3c0d6536d9e4e475a8`).
[Workflow 46670791445](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46670791445)
passed its build/unit/native GameTest job, but **failed the rendered-client gate**.
The native EditBox notified its responder during cursor initialization, recursively
re-entering ChoiceScreen.init and overflowing the stack. This prevented completion
of the requested desktop capture; do not reuse a first-revision screenshot as proof.

## Third revision: picker stability and original family icons

- Keep the actual search EditBox, choice buttons and pagination controls alive
  while filtering or paging. Initialize cursor/focus before binding the responder;
  identical text notifications are ignored. Recalculate matches and update the
  existing option slots, including active/visible state and tooltips, rather than
  rebuilding the screen from its own search callback.
- Render 74 original shaded 12x12 family glyphs from SettingsGlyphs, replacing
  the previous category-level symbols. Preserve a safe fallback for an unknown
  future family ID. The authored catalogue matches all 74 current IDs exactly;
  no imported model, texture, new dependency or global resource override is used.
- Regression coverage checks the glyph catalogue, unique artwork, alpha/size
  validity and fallback, and exercises repeated native search edits, no-match
  results, clearing, paging, selection and cancellation without replacing the
  search field.
- The third revision requires its own exact-source build and rendered-client
  checks. The crash repair and artwork are source changes, not yet verified
  in-game. Final visual fidelity and real desktop/compact captures remain
  release acceptance requirements.

Before merging, inspect the new desktop and compact screenshots, check
readability, keyboard/mouse selection, scaling, overflow and reference fidelity,
and coordinate with the visual and power lead branches. Keep normal release
and managed delivery gates. Never claim Test Studio availability from a draft
PR or an uploaded CI artifact.

## 0.5.0-alpha.2 release and managed delivery

The third UI revision was merged in [PR #15](https://github.com/anjo7778/Hunters-and-Gates/pull/15)
after its [native/rendered verification](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46672348943)
and [compatibility checks](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46672348961)
passed. The release source is `457797d3eaadd78a5c1e00954a347c17dbb87580`.
The exact-source [release workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46676967964)
passed 141 unit tests, 346 native Minecraft GameTests, the optional-dependency
suite and 2,179 rendered-client checks with 276 screenshots. The publication job
succeeded. The built JAR's bytes, mod metadata and receipt were independently
checked against the published asset's SHA-256 and size.

| Release field | Value |
|---|---|
| Published tag | [huntersgates-v0.5.0-alpha.2](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.2) |
| Addon | `huntersgates-0.5.0-alpha.2.jar` |
| Size | 1924255 bytes |
| SHA-256 | `d620705df7ea9d3e179a7930a50b006e5f80ffe3bda9ba0f48c9ea2c98bd55b5` |

The activation change advances only the existing managed addon pin and pack
version; third-party dependencies and overrides are preserved. The activation PR
must pass distributable-pack compatibility before merge. After activation, use
Test Studio's **Get latest build** and launch the existing instance. The expected
versions are Pack 0.5.0-alpha.2 and Powers 0.5.0-alpha.2. Automated evidence is not
proof of synchronization on the user's machine or pixel-identical visual polish.
