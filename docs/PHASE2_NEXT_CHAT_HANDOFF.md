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

Eye blinking remains optional under the user's existing acceptance. It is not
a Phase 2 completion or publication blocker.

## Current corrected source and local gates

The corrected implementation is
`e00aa1e2f8aa7c28ad411046caeaf0e93f2b2c8d`, tree
`5d9a2fbef1e1b1b8b8995d32e5e95bd7d8af5745`. Its full build and client-test
compilation passed with **347 Java tests**; the complete **302-test Python
suite** also passed. The clean corrected checkout then passed **440 full
native GameTests** and **288 native tests without optional Hunter Society**.
Both native processes have persisted exit code **0**, zero failures or skipped
cases, complete saved dimensions and normal shutdown. The collector's native
society/family coverage checks passed. Read the
[corrected local receipt and original reports](evidence/phase2/local-e00aa1e/README.md).

At **19:52 UTC on December 2**, all six jobs in each corrected-source
[push powers run 46956167716](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46956167716)
and [PR powers run 46956181459](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46956181459)
were queued. Their client jobs are `143731200949` and `143731217236`,
respectively. PR merge checkout `933baf9aaf2585b31d09913721c8cc9aa3c8bf1c`
has the identical source tree. Query fresh exact-source status before
continuing; these observations are not current rendered results. At the
**19:54:28 UTC** follow-up, push city-disabled job `143731200969` was running;
the other five push jobs and all six PR jobs were still queued.

[Compatibility run 46956181451](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46956181451),
job `143731006991`, succeeded for the selected published **0.5.0-alpha.5** pack.
The downloaded original report passed all five compatibility stages; its
server log identifies the loaded alpha.5 addon and normal tick/save/shutdown.
Its addon hash matches the selected pack lock, and client gameplay was not tested.
Keep that boundary separate from development Phase 2 publication, installation
and activation acceptance. This checkpoint contains no accepted corrected
client captures, current city-render acceptance or private-model render.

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
assertions did not catch these two defects. New corrective-source combined
client receipts and readable captures are required; no post-fix rendered
result is recorded here.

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
Its combined native client run, original screenshot review and remaining hosted
gates are still pending here. No corrected rendered success is inferred from
either these headless server results or historical `157e0c2` evidence.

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

1. Run the implemented controls text-rendering and narrowly scoped
   modifier-carrier corrections in the combined native client at the
   exact corrective source with strengthened readability and proposal checks.
   Preserve existing runtime assertions and normal combat/parkour ownership.
2. Review new readable controls captures at supported GUI scales and on later
   pages; verify the shared Sprint/FastRun binding stays intact. Do not reuse
   the rejected `157e0c2` controls captures as proof of a fix. Confirm the native
   mesh fallback/recovery remains correct in that source. Check both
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
