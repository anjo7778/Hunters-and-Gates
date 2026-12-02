# Phase 2 continuation — combat, movement and appearance

Continue `feature/phase2-combat-appearance` / PR #54. Read the latest remote
head before editing or publishing; several project phases are developed in
parallel. The active managed release is still `0.5.0-alpha.5`.

## Scope and ownership

Finish native Epic Fight / Weapons of Miracles combat, ParCool / Epic ParCool
movement, camera interaction, and the shared HD Skin Studio appearance importer
and weighted body renderer. Preserve native SLR progression, native weapon
skills, Hunter Society, the current interfaces and all other phase branches.
Power-family expansion remains Phase 2.5. Do not import the SAO gameplay system.

The user has authorized implementation, verification, merge, publication and
Test Studio activation. Read `docs/RELEASING.md` before promotion. Existing
authorization does not make an unverified candidate a completed release.

## Verified source before this continuation

The starting head was `e144dcb72121b14441acb6cdfe679b14264391a1`, tree
`aa15f9185d0b29d0ac4783d3df693947b60f7fcd`. Its PR merge checkout
`3dcabbfa1addc1b275627daa2f2e24d8dc5d1145` has the identical tree.

- Local build: 324 Java tests, 255 Python tests and client-test compilation
  passed. The downloader verified all 11 development dependency JARs.
- Hosted build job `143666836318` in run `46938632751` passed: 440 required
  native tests and 288 with optional Hunter Society absent, plus packaging.
  That full source workflow also passed the rendered client, rendered cities,
  both independent generation-order seeds and city-disabled control.
  Compatibility run `46939163936` passed for the still-selected published pack;
  it is not a distributable Phase 2 release acceptance.
- Combined rendered client job `143668955394` in PR run `46939163785` passed
  2,701 checks and 7,610 rendered world frames at the identical-tree PR merge
  checkout above. Downloaded artifact `15640239088` passed the strict Phase 2
  verifier, including all 31 Phase 2 framebuffer hashes. See the durable
  [source-specific receipt](evidence/phase2/combined-e144dcb/checkpoint.json)
  and six original synthetic framebuffer captures beside it.
- Earlier isolated client run `46938161390`, source
  `50a9b4887aa8b48ac5a396691c0f4c8c8087538b`, passed 2,701 checks and 8,431
  rendered world frames. Artifact `15637872400` passed the strict Phase 2
  verifier after download.
- These client runs prove the actual native offhand swap/attack, a real hit
  interrupting an attack (health 20 to 16), ordinary attack recovery, the native
  camera obstruction correction, vault and existing power/tournament regressions.
  It also passed the corrected `weapon_projection_authority` gallery fixture.

These results belong to their recorded source trees. They do not certify later
controls, render-budget or private-profile verification changes. Read current
Actions status and the development checkpoint before deciding what to rerun.

## Current implementation and local verification

The combined implementation is committed at
`157e0c2c566b0ee88dc69f3dda47adcf1ecad189`, tree
`d463dea528490c71141900ca2d1d5970485f6f6e`. Later checkpoint-only commits do not
change that implementation. The branch development version is
`0.5.0-phase2-dev.2`; the managed release remains alpha.5.

The full build and client-test compilation passed with 344 Java tests. The
complete Python suite passed 285 tests, including 36 focused Phase 2 evidence
verifier tests. The exact implementation commit then passed all 440 required
native GameTests and all 288 native tests with optional Hunter Society absent.
Both native runs saved their worlds and shut down normally. Their separate
XMLs contain zero failures and zero skipped cases; the result collector also
passed the unit/native/optional coverage checks. See the
[local checkpoint](evidence/phase2/local-157e0c2/checkpoint.json).

At 19:08 UTC on December 2, GitHub had created no check suite or workflow run
for this commit. PR #54 was confirmed open, draft and mergeable; one close/reopen
attempt at 19:05 UTC was recorded but had not produced checks. The workflow
files are unchanged from the passing baseline and the branch/path filters
match. GitHub's official [Actions/Webhooks incident](https://www.githubstatus.com/incidents/121bhnw0ptrb)
reported delayed or unstarted workflows and paused background work; its 18:48
UTC update still reported delayed Actions processing. This is consistent with
the missing dispatch, but public metadata does not establish the cause of
this individual commit's delay. Do not repeatedly change source or reopen the
PR to manufacture another event. Check for recovered current-source runs
before choosing any further launch action.

At 19:12 UTC the delayed checks appeared: [push powers run 46948313681](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46948313681),
[PR powers run 46948497906](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46948497906)
and [compatibility run 46948497077](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46948497077).
The rendered-client jobs were `143702541932` and `143703181765`, initially
queued. This evidence-only checkpoint does not advance the feature ref or
cancel those source checks. Read their current outcomes before continuing.

The new native controls and render-budget definitions have compiled but have
not executed in a rendered Minecraft client. No new GUI screenshots, native
fallback/recovery result or current-source city-render acceptance is claimed.

## Private profile and local-render limitation

The original user file is
`Kuro_Crimson_Techwear_1024_crown_fixed.appearance (1).json`. It is a Studio v2
Cinematic project with Classic arms, `artworkFirst=false`, and a 1024 PNG.
The original Studio Cinematic rule enables its contour even though the stored
`bodyContour` checkbox is false. Chest depth is 0.85, width 1.0 and position 7.85.
Preserve the selected arm model; do not silently turn this original into Slim.

The original artwork is private. Do not add it, derivative captures, absolute
paths or its base64 PNG to this public repository or Actions artifacts. The
local-only profile test must use a private disposable runtime and verify the
exact chosen file, model, settings and embedded texture. Synthetic CI remains
an independent, strict acceptance path.

In the December 2 cloud workspace, Java 21 and the complete addon/client test
sources compile, but creating an AF_UNIX display socket returns EPERM. The
installed Xorg dummy display cannot start. A private-profile Minecraft render
test was therefore not performed here; neither numerical checks nor synthetic
captures should be called approval of the user's model in Minecraft.

## Completion gates

1. Verify the combined controls review, bounded renderer fallback and exact
   private-profile test support in the native client. Preserve all existing
   runtime assertions and normal combat/parkour ownership.
2. Review the actual rendered results for the combined source, including
   controls at supported GUI scales and the native mesh fallback. Check both
   independent city-generation seeds, city-disabled control, rendered city
   save/rejoin, full native tests and optional-Society absence.
3. Run the private model in a display-capable local Minecraft runtime. Review
   actual armor, clothing edges, body/chest, first-person arms and animation
   frames. Keep physical keyboard/mouse and subjective camera/combat acceptance
   distinct from synthetic native KeyMapping evidence.
4. Promote the tested WoM, ParCool and Epic ParCool dependency pins only as
   part of the accepted pack work. Choose a new unused release version and
   reconcile with current `main`; do not claim another phase's reserved version.
5. Follow source merge, immutable publication and public-JAR/checksum
   verification, then installed-pack compatibility and Windows
   install/update/rollback/resync/repair checks before activating the pack pin.
   A committed pin does not prove the user's local Studio has synchronized it.

No Phase 2 completion, release publication or Test Studio activation is claimed
by this handoff.

## Local private-profile verification command

In a separate display-capable local checkout, select the original project with
`HG_PHASE2_APPEARANCE_PROJECT` and set `GITHUB_SHA` to the exact clean checkout
commit before starting the disposable `runClientSmoke` Gradle task. Do not set
`CI` or `GITHUB_ACTIONS`; private fixtures are refused whenever either exists.
The probe does not upload files, and its local output contains private captures
that must remain on that machine.

After the native client closes successfully, run:

```text
python tools/verify_client_smoke.py
python tools/verify_phase2_appearance.py --local-profile --expected-source <exact-tested-40-character-commit>
```

The second verifier checks the selected file and embedded PNG hashes, exact
effective body settings, selected arm model, dimensions and actual saved
appearance after rejoin. It retains every combat, parkour, camera, native mesh,
controls and render-budget acceptance assertion. The initial synthetic
64/1024/8192 texture cases remain required. Default CI verification always uses
the fixed synthetic profile and cannot accept a private-profile report.
