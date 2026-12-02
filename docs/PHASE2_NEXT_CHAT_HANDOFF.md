# Phase 2 continuation — combat, movement and appearance

Continue `feature/phase2-combat-appearance` / PR #54. Read the latest remote
head before editing or publishing; several project phases are developed in
parallel. The active managed release is still `0.5.0-alpha.5`.

## Release preflight follow-up

Both the exact-source push workflow 46956167716 and duplicate PR workflow
46956181459 now report all six required development jobs successful.
Publication was skipped in both. A fresh comparison between e00aa1e and
PR merge checkout 933baf9 showed zero changed files. At the preflight,
PR #54 remained draft, open, mergeable, and based on main
0ee7d04ae382e763f98d4ac86c9cdd319c1bb141.

[Release pin preflight](evidence/phase2/rendered-e00aa1e/release-preflight.json)
records exact tested dependency entries for Weapons of Miracles, ParCool
and Epic ParCool and matching CurseForge manifest entries. Static parity,
unique project IDs/filenames, loader version, existing Epic Fight pin and
current published first-party pin passed. The Phase 2-only additions
would increase the current third-party pack from 7 to 10 mods; this is a
proposed delta only, not an installed-pack acceptance result. Reconcile
against current main after the local gates pass. No release version was
reserved, no source branch was modified, and no pack pin was activated.

A later Linux container could start a disposable Xvfb display, unlike the
earlier workspace, but had no network resolution for github.com and no
complete Minecraft dependency checkout. This is not a native private-profile
run. The Windows test runner supplied to the user remains unexecuted here.
The original private render, physical gameplay, publication and local
Studio acceptance gates are unchanged. Continue on a display-capable
local machine with the unchanged private project and the reviewed Windows
procedure; do not upload the private artwork or captures.

## Scope and ownership

Finish native Epic Fight / Weapons of Miracles combat, ParCool / Epic ParCool
movement, camera interaction, and the shared HD Skin Studio appearance importer
and weighted body renderer. Preserve native SLR progression, native weapon
skills, Hunter Society, the current interfaces and all other phase branches.
Power-family expansion remains Phase 2.5. Do not import the SAO gameplay system.

The user has authorized implementation, verification, merge, publication and
Test Studio activation. Read `docs/RELEASING.md` before promotion. Existing
authorization does not make an unverified candidate a completed release.

Eye blinking remains optional under the user's existing acceptance. It is not
a Phase 2 completion or publication blocker.

## Current corrected source and accepted synthetic gates

The corrected implementation is
`e00aa1e2f8aa7c28ad411046caeaf0e93f2b2c8d`, tree
`5d9a2fbef1e1b1b8b8995d32e5e95bd7d8af5745`. The
[accepted rendered checkpoint and eight original captures](evidence/phase2/rendered-e00aa1e/README.md)
record **2,733 checks / 8,495 world frames**, **309 general + 39 Phase 2 captures**,
and both independent exact-source verifier passes. Push run `46956167716`,
client job `143731200949`, produced original artifact `15648228361`.

The original controls text is sharp at both recorded GUI scales and on the
second compact page. Native receipts preserve shared Left Ctrl for Sprint and
Fast Run through review, Apply and Undo. Enable ParCool is reviewed as
Ctrl+P → Ctrl+End for its native P overlap, then restored on Undo. All original
bindings are restored after the disposable fixture. Stale rejection, native
options persistence, personal-edit preservation and manual editor recovery
passed. The Appearance panel and four render-budget captures also passed
bounded assistant visual review. The budget proof includes one preparation /
one fallback, 30 cached torso frames, five hidden-layer frames and five
recovery frames. These synthetic cases do not certify private artwork or
physical playtest feel. The old `157e0c2` controls evidence remains rejected.

| Corrected-source gate | Verified result |
|---|---|
| Local build and tests | 347 Java, 302 Python, client-test compilation; 440 full native and 288 optional-absence cases, both persisted process exits 0 |
| Hosted PR build | 302 Python, 347 Java, 440 full native, 288 optional-absence; collector/package/upload succeeded |
| Hosted exact-e00 build | 302 Python, 347 Java, 440 full native, 288 optional-absence; original log, collector and packaging corroborated |
| Rendered cities | 474 native city tests; 58 client checks, 839 frames, five original captures; same saved world/profile/geometry/terrain, five block hashes and road topology preserved |
| Independent city-order seed 3 | Two fresh worlds; 98 matching full-height chunks, 196 FULL requests, six captures, 467 checks and 5,366 frames; strict verifier passed |
| Independent city-order seed 23 | Two fresh worlds; 98 matching full-height chunks, 196 FULL requests, six captures, 467 checks and 5,431 frames; strict verifier passed |
| City-disabled order control | Diagnostic only: 98 compared chunks, 97 differing block hashes/counts; `city_audit_acceptance=false` |

Original local reports remain in the
[local checkpoint](evidence/phase2/local-e00aa1e/README.md). The hosted
[PR build receipt](evidence/phase2/rendered-e00aa1e/build-checkpoint.json),
[exact-e00 build receipt](evidence/phase2/rendered-e00aa1e/build-e00aa1e-checkpoint.json),
[rendered-city receipt](evidence/phase2/rendered-e00aa1e/city-checkpoint.json)
and [city-disabled diagnostic](evidence/phase2/rendered-e00aa1e/city-disabled-diagnostic.json)
retain their separate boundaries. PR build job `143731216044` in run
`46956181459` used actual merge checkout
`933baf9aaf2585b31d09913721c8cc9aa3c8bf1c`; its tree independently matches `e00aa1e`.

The [seed-3 receipt](evidence/phase2/rendered-e00aa1e/city-order-seed3-checkpoint.json)
and [seed-23 receipt](evidence/phase2/rendered-e00aa1e/city-order-seed23-checkpoint.json)
retain that same actual PR merge source, with independently verified tree
equivalence to `e00aa1e`. In PR run `46956181459`, seed 3 used job
`143731216715` / artifact `15650400567`; seed 23 used job `143731216539` /
artifact `15652020038`. Their strict source/seed checks exited 0 and left the
original files unchanged. This proves the recorded reversed regional discovery
and explicit FULL request orders, not every internal scheduler ordering or
human transport/visual acceptance. The city-disabled diagnostic retains its
97 differences and false audit acceptance.

By the independent verifications at **20:32:40 UTC** and **20:33:25 UTC on
December 2, 2026**, **all distinct automated development gates had passing
evidence**. The direct feature build also succeeded in push job `143731200505`,
run `46956167716`, at exact `e00aa1e`. Its package is development metadata;
neither it nor the PR package proves a published/downloaded release JAR.
The full exact-source push workflow subsequently completed successfully:
at the **20:44:26 UTC** final check, all six required jobs in run `46956167716`
were successful and `publish-prerelease` was skipped as expected for a feature
branch. The [workflow status snapshot](evidence/phase2/rendered-e00aa1e/workflow-status.json)
records that result and the separately pending duplicate PR jobs. No release
was published by this workflow.

[Compatibility run 46956181451](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46956181451),
job `143731006991`, succeeded for the selected published **0.5.0-alpha.5** pack.
Its original report and log verify all five stages, the pinned alpha.5 addon,
and native tick/save/shutdown; client gameplay was not tested. Keep this
separate from publication, installation and activation of the development
candidate. Private Kuro and physical camera/combat acceptance remain pending.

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

## Tested implementation and local verification

The earlier combined implementation tested before the controls correction is
`157e0c2c566b0ee88dc69f3dda47adcf1ecad189`, tree
`d463dea528490c71141900ca2d1d5970485f6f6e`. The controls corrections above were
made after this source; read the latest branch head before continuing. Evidence-only
commits do not change the implementation, and this result does not certify
later corrective code. The branch development version is
`0.5.0-phase2-dev.2`; the managed release remains alpha.5.

The full build and client-test compilation passed with 344 Java tests. The
complete Python suite passed 285 tests, including 36 focused Phase 2 evidence
verifier tests. The exact implementation commit then passed all 440 required
native GameTests and all 288 native tests with optional Hunter Society absent.
Both native runs saved their worlds and shut down normally. Their separate
XMLs contain zero failures and zero skipped cases; the result collector also
passed the unit/native/optional coverage checks. See the
[local checkpoint](evidence/phase2/local-157e0c2/checkpoint.json).

## Rendered 157e0c2: automated pass, controls rejected

Delayed checks appeared during GitHub's December 2
[Actions/Webhooks incident](https://www.githubstatus.com/incidents/121bhnw0ptrb).
The exact-source [push powers run 46948313681](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46948313681)
then completed build job `143702540905` and rendered-client job `143702541932`
successfully. The client passed **2,729 automated checks and 7,588 rendered
world frames**. Original artifact `15643198402` passed both independent
verifiers from exact source `157e0c2` after its archive size and SHA-256 were
checked. It contains **309 general captures and 38 Phase 2 captures**; five
additional PNGs are synthetic fixtures, not framebuffer captures.

The [rendered checkpoint](evidence/phase2/rendered-157e0c2/checkpoint.json)
retains the archive, report, source and verifier hashes and seven byte-identical
original captures. Read its [review summary](evidence/phase2/rendered-157e0c2/README.md)
before treating any automated success as visual acceptance.

**Controls are rejected and must not be accepted from this old evidence.**
The actual wide, compact and paginated captures show blurred titles,
explanations and proposal descriptions while native widget labels remain
crisp. The subsequent corrected source addresses rendering order and the
double-blur defect.
The original native receipt also proposes moving ParCool Fast Run from left
Control to End because of Enable Parcool on Ctrl+P, breaking the deliberate
Sprint/FastRun carrier relationship. The planner correction must preserve that
running pair and review the Enable Parcool primary-key overlap with native
Social Interactions, while retaining unrelated modifier-conflict detection.
The passing native Apply/Undo, persistence, stale-preview and restoration
assertions did not catch these two defects. The subsequent `e00aa1e` combined client receipts and readable original
captures now establish those corrections; they are retained separately above.

**The four render-budget captures were visually cleared for their recorded
synthetic cases.** Native receipts show the bounded fallback, **30 subsequent
cached torso frames**, **5 contour-off/layers-hidden frames**, and **5 frames
of recovery** to the original selected synthetic project. Preparations and
fallbacks stayed bounded; hidden layers submitted no outer vertices; ordinary
connected clothing edges returned after recovery. This is assistant inspection
of synthetic evidence, not human playtest approval or a render of private Kuro.

At the last read-only poll, **19:30:24 UTC on December 2**, all four push city
jobs remained queued. Replacement PR run `46949307695` had seed-3 independent
city comparison running and five other jobs queued; compatibility run
`46949308030` remained queued. Earlier PR/compatibility runs `46948497906` and
`46948497077` were already cancelled at that poll. No
current-source city acceptance is established here. Monitoring stopped while
the controls fixes were prepared; query fresh exact-source statuses when
resuming and do not create repeated events just to force the queue.

## Corrective candidate after the rejected controls review

The controls and Appearance screens now let the pinned native `Screen.render`
perform its background pass once, then draw their custom text. The planner
preserves the intentional shared Sprint/FastRun modifier carrier while still
reviewing Enable Parcool's conflicting primary key and unrelated modifier
relationships. Native assertions check the running pair before Apply, after
Apply and after Undo.

The combined native probe now opens the actual Appearance link, waits for
rendering, captures its unmodified framebuffer and checks navigation back to
the controls parent. Independent pixel checks require sharp custom text in all
three controls captures and the compact Appearance panel. They reject all
three original blurred `157e0c2` controls images; synthetic verifier fixtures
are never counted as game evidence.

Corrected source `e00aa1e` passed the local build, **347 Java tests**, the complete
**302-test Python suite**, and fresh **440/288 full/optional native-server gates**
with both process exits retained. Those results are recorded in the
[source-bound local checkpoint](evidence/phase2/local-e00aa1e/checkpoint.json).
Its combined native client run and original screenshot review subsequently
passed, as recorded in the accepted rendered checkpoint above. Both independent
city-order seeds subsequently passed at the identical-tree PR merge source;
private/physical acceptance remains pending. The new
rendered result comes from original corrected-source evidence, not from these
headless server results or historical `157e0c2` evidence.

## Private profile and local-render limitation

The original user file is
`Kuro_Crimson_Techwear_1024_crown_fixed.appearance (1).json`. It is a Studio v2
Cinematic project with Classic arms, `artworkFirst=false`, and a 1024 PNG.
Its original file SHA-256 is
`f922fdf728c6acc6c8e188be822930f593ae794dd91aa3e418f20245b1202993`.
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

1. Run the original private model in a display-capable local Minecraft runtime
   using the [Windows quickstart](PHASE2_PRIVATE_WINDOWS_CHECK.md). Review
   actual armor, clothing edges, body/chest, first-person arms and animation
   frames without publishing the private artwork or captures.
2. Complete physical keyboard/mouse and subjective camera/combat acceptance.
   Keep it distinct from the passed synthetic native-widget/KeyMapping proof.
   Eye blinking is optional, not an acceptance blocker.
3. Promote the tested WoM, ParCool and Epic ParCool dependency pins only as
   part of accepted pack work. Choose a new unused release version and
   reconcile with current `main`; do not claim another phase's reserved version.
   Retain the accepted client/build/rendered-city and both strict seed receipts.
   If implementation changes, rerun the affected gates against that source;
   duplicate queued jobs do not make already evidenced distinct gates pending.
4. Follow source merge, immutable publication and public-JAR/checksum
   verification, then installed-pack compatibility and Windows
   install/update/rollback/resync/repair checks before activating the pack pin.
   A committed pin does not prove the user's local Studio has synchronized it.

No Phase 2 completion, release publication or Test Studio activation is claimed
by this handoff.

## Local private-profile verification command

Use the [reviewed Windows quickstart](PHASE2_PRIVATE_WINDOWS_CHECK.md) for the
real batch wrapper, pinned dependencies, exact `e00aa1e` checkout, original
project checksum and complete commands. Its preparation creates a separate
checkout and leaves the managed Test Studio instance untouched. This procedure
has been reviewed against the source; private native execution is still pending.

In a separate display-capable local checkout, select the original project with
`HG_PHASE2_APPEARANCE_PROJECT` and set `GITHUB_SHA` to the exact clean checkout
commit before starting the disposable `runClientSmoke` Gradle task. If `CI` or
`GITHUB_ACTIONS` exists, stop: private fixtures are refused even when the value
is empty or false. Do not remove those markers to bypass the guard.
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
