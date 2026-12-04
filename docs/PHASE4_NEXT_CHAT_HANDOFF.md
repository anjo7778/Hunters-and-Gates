# Phase 4 â€” saved progress and next-chat handoff

## Newer Codex takeover checkpoint

The user subsequently requested that Codex handle the remaining work. Read
[PHASE4_CODEX_HANDOFF.md](PHASE4_CODEX_HANDOFF.md) on
`checkpoint/phase4-codex-handoff-20261202` first. It records the actual completed
candidate run, optional-runtime fixture correction, unresolved metro boarding
failure, retained originals, interrupted local diagnostic and delivery steps.
The older history below is preserved; its pending-state descriptions are not
the latest acceptance status.

## Resumption update

The checkpoint was restored and authenticated on December 2, 2026. The three
local road checks listed as pending in the original handoff below are now
complete: source `64e6a5c` passes 385 Java tests and all 14 combined native road
controls, including the exact saved graded U neighborhood. Production route
bytes are unchanged. See [the original continuation evidence](evidence/phase4-native-corner-controls-64e6a5c.json)
and [current work continuation](../WORK_CONTINUATION.md).

The unchanged complete normal-journey diagnostic
[46921282208](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46921282208)
on `750ca6f` completed the bus, long border taxi and original vehicle gallery,
then failed its first international-train boarding step at the unchanged
240-second deadline. Its only addition to the checkpoint was the copied
diagnostic workflow. The original native fleet was present and progressing;
the longer service circuit still occupied the single-track component. An
actual native rotation control subsequently measured a 418,800 ms native wait
before the next matching public open-door stop, with unchanged production.
After reviewing the concrete observer correction and its validation, the user
explicitly approved the bounded rail/metro timetable exception on December 2.
The approved observer retains the 240-second native-clock stall guard and the
45/48/60-minute fixture/process/job limits, but permits a progressing rail
boarding wait longer than four minutes within its frozen native deadline.
See [the explicit decision and retained validation](PHASE4_NATIVE_RAIL_WAIT_PROPOSAL.md).
The later explicitly approved AIR-only exception is recorded in [its decision](PHASE4_NATIVE_AIR_WAIT_APPROVAL.md); neither exception changes other ordinary step limits.

Coastal diagnostic
[46917851087](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46917851087)
passed 179 checks, nine original images, both paid rides, the deliberate pause
and save/reopen. Its original evidence nevertheless exposed delayed final
alighting: valid native final-platform metadata is empty while doors are open.
The read-only correction now recognizes that exact completed native platform
for both player and NPC arrival owners. Actual native TRAIN and BOAT controls
fail on the old predicate and pass on the corrected one; each also rejects 15
inconsistent states, and the existing paid civilian train/rejoin/alighting
control passes. See [the complete terminal audit](PHASE4_NATIVE_FINAL_PLATFORM.md).
The no-load road diagnostic regression also passes on the corrected source.

Final combined-source acceptance, release and separate activation remain pending.
The following saved handoff is retained as the original checkpoint history.

## Original saved handoff

Saved at the user's request on **December 2, 2026**, before changing chats.
The task remains: **finish Hunters & Gates Phase 4.1â€“4.18 completely**, including
source acceptance, the actual addon release, and separate Test Studio activation.
The user has already authorized this work. The latest request pauses further
implementation in this chat to preserve progress. Do not request the same
authorization again when the user asks to resume.

## Start here

1. Read this file and the root `WORK_CONTINUATION.md` on branch
   **`checkpoint/phase4-final-20261202`** in
   **`anjo7778/Hunters-and-Gates`**. The checkpoint is newer than PR #52.
2. Inspect the actual checkpoint branch head and tree. Local commits and
   published commits have different identities because publication uses the
   GitHub Git Data API; their complete trees were checked for equality.
3. Check the final result of the already running coastal diagnostic
   [46917851087](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46917851087).
   Do not rerun it blindly. Retain and inspect its original artifacts.
4. Finish the small, explicitly pending road checks below, then publish the
   combined source to the existing feature branch and run all required gates.
5. Continue through release and separate activation. Phase 4 is not done yet.

## Repository and publication state

| Item | State at save |
|---|---|
| Durable working checkpoint | `checkpoint/phase4-final-20261202` â€” use its current remote head |
| Continuing source branch | `feature/phase4-final-acceptance` |
| Draft source review | [PR #52](https://github.com/anjo7778/Hunters-and-Gates/pull/52) |
| Published feature head, before newest fixes | `1f9b9114d3ffc38682be0a6b2aadcd5064e204d3` |
| Its complete tree | `ffd5e4742fa1e42e40e696a42cfc5b91045186ee` |
| Equal-tree PR test checkout | `8a3179da4dc5c51a333881abea503f87f615e079` |
| Preserved main baseline | `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141` â€” recheck before merge |
| Addon source version | `0.6.0-alpha.1` |
| Active pack | `0.5.0-alpha.5`, schema 2 |
| New release and activation | Not published or activated |
| Previous durable checkpoint parent | `f28bf688a42b7d83d74a986a1ebbf77604eff7d5`, tree `c724ff076d50e3dc39ac13edae8f0c6e711fbad2` |
| Older source review | PR #38 is superseded; do not merge it |

Preserve the merged UI, Monster Society, Phase 5 tournament work, and native
ownership. Ordinary services are automatically generated. Do not require player
construction or turn the accepted hidden dungeon into a puzzle. Do not weaken
timeouts, assertions, route ownership, native physics, or release prerequisites.

## What is implemented and already proven

The Phase 4 city, road, transport, civilian, property, training, gate-event and
freight implementation is present. The 18-row scope matrix is in
`PHASE4_ACCEPTANCE.md`. This is final reliability work, not a restart of Phase 4.

On published source `1f9b911` and its equal-tree PR checkout, both original native
evidence lanes passed: **381 Java tests, 486 ordinary native tests, 310 ordinary
tests without Hunter Society, 565 full modern native tests, and 376 modern tests
without Society**, with zero failures, errors or skips. Isolation checks passed.

The independently inspected push artifacts also passed:

- Ordinary rendered acceptance: **2,462 checks and 309 original PNG captures**.
- City rendered acceptance: **58 checks and 5 captures**; city-native **527 tests**.
- Independent city seeds 3 and 23: **467 checks and 6 captures each**, all 98
  selected full-height chunk hashes equal in each comparison.
- Independent modern seeds 24 and 29: all **225 / 238 chunks**, respectively,
  equal between newly created forward/reverse worlds. These are 22,118,400 and
  23,396,352 scanned blocks per world. Cold generation remains costly; exact
  measured timings are retained, not hidden.

The latest finished full runs are:

- [Push 46905261225](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46905261225):
  **9/11** required jobs passed; normal travel and coastal return failed.
- [PR 46905279725](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46905279725):
  **10/11** passed; normal travel failed. Coastal completed **176 checks, 9
  original PNGs, paid outward and return journeys, a 24-second pause and reopen**.

These results do not grant acceptance to the newer correction source.

### Corrections retained before this checkpoint

- Native client rendering uses the completed server simulation timestamp, with
  bounded interpolation. A complete local coastal return and the PR coastal
  run passed the deliberate 24-second pause. Native physics/timetables remain
  authoritative. The other coastal return still needs diagnosis.
- GPS keeps plan and route identities separate, honors real closures, supports
  current-road backtracking and arrival, and neither moves nor charges the
  player or loads remote roads. Actual rendered terminal controls and guidance
  passed in the normal diagnostic before its later train failure.
- Native retreat waits for the actual entity-ticking footprint before its
  unchanged observation clock. Its focused and full suites passed.
- Native expiry, break spawning, red-gate hold/completion/return and native
  portal identity have actual GameTest evidence. Controlled saved age and the
  test chance setting are explicitly disclosed; this is not a natural ten-day
  or three-percent-frequency claim.
- Native camp build/undo/reward guards preserve deed/lease cells, occupied or
  unknown block entities, changed cauldron states and original items. Original
  native planning, timing, reward and cleanup ownership remain intact.
- Ticket observation now identifies the current player's actual purchase. A
  concrete diagnostic retained one player ticket plus two simultaneous civilian
  tickets, demonstrating the old global-count assertion's false positive.
- Diagonal road traffic now filters the broad-phase rectangle with an exact
  translated native hitbox sweep. The original false deadlock failed the old
  scenario, then passed in **147 native ticks**, retaining both original bodies
  and zero collisions. Real stationary same-lane obstacles still stop traffic.
- Signal and traffic observations now record exact decisions, actual heads,
  pedestrians, native bodies and blockers. No signal policy was relaxed.
- Test-only live rail/ferry diagnostics retain bounded observations before a
  failure. A scoped disposable-observer guard prevents unrelated native mob
  damage during noncombat journeys and ends before persistence checks. It does
  not change production player abilities, health, entities or world rules.

## Newest road change and the precise remaining checks

Original source commit **`606122ad74fd23ac8cbfa87b12eb8e461e952801`** adds `Path`'s immutable lane-join cache and
`NativeTransportCornerTrafficGameTests`. It preserves frozen route points,
distance, fingerprints, saved references and closure cells. At suitable 90-degree
corners, opposite lanes meet separate bounded miter points. Overlapping ramps on
short S connectors combine one common outer normal. Short U and terminal-linked
groups preserve the original center taper rather than reversing their inner lane.

The final implementation was independently reviewed. Reviewed
`RoadVehicleRoute.java` SHA-256:
`1c60650812973963d82e968c6f75705a721a93bae84946cff5c9a08805c6e99f`.
All three focused native tests passed on this final source:

| Native scenario | Result |
|---|---|
| Opposing taxis through a long 90-degree corner | Both complete, 267 ticks |
| Saved short S-bend, which previously deadlocked at 580 ticks | Both complete, 155 ticks |
| Short U with its actual full incoming/outgoing context | Both complete, 403 ticks |

Each checks original native identities, native collision counters, actual
movement and queried pavement. The U scene translates real horizontal geometry
onto flat pavement. Its initial truncated fixture omitted a 56m approach and
failed off-pavement; that result is retained as a fixture-boundary diagnostic,
not presented as a proven production failure.

**Still pending on this newest corner source:**

1. Add/execute the narrowly scoped pure continuity, short-S, preserved-U and
   terminal tests that were planned but not yet written at the save request.
2. Strengthen the U control with the exact retained original half-block grades
   and neighboring saved spans. The geometry is already extracted and checked.
3. Run the combined native corner plus existing bus-turning, terminal-parking,
   graded-road and spacing/real-obstacle controls, then normal Java/client
   compilation. The earlier bus/terminal/grade controls passed on the earlier
   long-corner implementation; do not claim them for this final short-S source.
4. Run complete final-source acceptance, including the real generated normal
   journey. Do not add a priority/admission scheduler speculatively.

### Exact saved geometry available

The retained graph analysis used the real seed-70 saved plan: 1,551 vertices,
1,575 spans, 75 access endpoints and 5,550 ordered source-equivalent shortest
routes. It is static geometry analysis, not native execution. It located the
actual short S and U contexts and retained the relevant complete neighborhood.
The 18-vertex/17-span neighborhood preserves original grades; surface queries
match the complete saved plan at all 7,178 bounded columns. Its original JSON
SHA-256 is `11633710430cbd70eb42431d9a0f73b4c177908937b86398665ac44d1f941438`.

## Running ferry diagnostic â€” inspect before doing more

- Branch: `diagnostic/phase4-coastal-20261202b`.
- Head: `526235f76c6156cf0803050df36533cb706222e6`.
- Parent: `f28bf688a42b7d83d74a986a1ebbf77604eff7d5`.
- [Run 46917851087](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46917851087),
  job **143590727839**.
- At the save request, step 7 was running: generated coastal docks, paid return
  ferry, 24-second server pause and native reopen. Setup/runtime preparation passed.
- Both complete trees were authenticated. The only added file is
  `.github/workflows/phase4-coastal-diagnostic.yml`; its job is byte-for-byte
  identical to the existing coastal job. Original 45-minute job, 35-minute client,
  seed 70 / 8 countries / size 4096 / 3 regionals, boarding choices, movement
  bounds, and `--require-clock-pause` verifier remain unchanged.
- It exercises the observer guard and detailed diagnostics but **predates the
  new corner change**. It is early feedback, not final-source acceptance.

The old failed coastal push artifact is **15620690467**, SHA-256
`816e92a7027ddb515ba6b84822e6d3e2702889983707b3d84b487fa2ae0ddd69`.
The successful PR artifact is **15621575375**, SHA-256
`4f1599034f2a9e394d64535f2962e2fc2dc0d5a7a81808d97551c019b923065c`.
Both originals are committed. The failed return used the original island depot's
72,979ms/12-section loop; the successful return used the port depot's
128,702ms/20-section itinerary. This difference is **not established causation**.
Do not change boarding selection based on that difference alone.

## Other unresolved normal-journey observations

The previous combined-source normal runs failed the border taxi's 256m checkpoint.
Push diagnostics showed real `driverStop=vehicle`; the PR run showed
`signalStop=true` even during some apparent EW-green phases. The old reports
cannot identify the exact blocker/head/pedestrian branch. New diagnostics retain
that information. The independently reproduced diagonal and corner bugs are
fixed locally; their full generated journey still needs to be replayed.

An earlier diagnostic [46901588307](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46901588307)
reached international train boarding with a valid player-owned paid ticket,
then failed. It observed an empty distance-filtered client MTR collection before
a Corpse Crawler killed the observer around 52 seconds. That does not prove an
empty server fleet. The remaining dead-player observation window was invalid.
The scoped guard and actual server/client fleet snapshots address the observation
gap. Do not invent a production train fix without the new evidence.

The complete train, metro, public/private flight, private aircraft and shared
save/reopen chain has not yet passed. Native fixture totals cannot substitute
for that actual rendered journey.

## Release and activation sequence after all source gates pass

1. Publish the combined accepted candidate to `feature/phase4-final-acceptance`,
   updating PR #52. Keep every required gate in `powers.yml`, `client.yml`,
   `city-client.yml` and `modern-world.yml`. Verify exact source/tree identities,
   original reports, all required original PNGs and each strict validator.
2. Recheck main, preserve any newer work, ready and merge PR #52 using its actual
   expected head. Close PR #38 as superseded after the accepted source is merged.
3. Create `release/huntersgates-v0.6.0-alpha.1` at reviewed main. Its publisher
   reruns all eleven required gates. Do not bypass them or call a CI JAR a release.
4. Verify the actual public addon bytes, SHA-256, size, tag/source and sole mod
   identity/version; use the emitted exact `first_party` pin.
5. Complete `docs/release-candidates/0.6.0-alpha.1/` and promote the root manifest
   and lock in a **separate activation PR**. The template's hash and size remain
   null until that actual release. The intended schema-3 installation contains
   twelve artifacts: nine CurseForge, two reviewed external runtimes, one addon.
6. Require actual installed-pack dedicated-server compatibility and real Windows
   alpha.5-to-new-pack install/update, rollback, resync and missing-addon repair.
   Merge only after those results pass and the final acceptance is reviewed.
7. Update the 18-row acceptance matrix, README, roadmap, player guide, transport
   audits and handoff with the real final results. Preserve historical evidence.

[Minecraft Test Studio 0.5.2](https://github.com/anjo7778/Minecraft-Test-Studio/releases/tag/v0.5.2)
is already published and verified: 212 tests, Tk smoke, packaged application
self-test, asset hashes and all 994 internal manifest hashes passed. Its launcher
was packaged, not separately executed. No extra Studio release is needed.
Do not claim the user's own installation is synchronized from the active pin.

## Evidence and environment for resumption

Key durable records are in `docs/evidence/` and their linked audits:

- `phase4-hosted-native-1f9b911.json` and original ZIPs/logs.
- `phase4-ci-1f9b911/checkpoint.json`, retained reports, source identities,
  original modern order/control ZIPs and representative city PNGs. All original
  rendered PNGs were independently downloaded/decoded, but only four city PNGs
  are retained in this repo; complete older hosted artifacts expire after seven days.
- `phase4-coastal-ci-1f9b911.json` plus both complete original coastal ZIPs/logs.
- Native traffic sweep, client-clock, GPS, retreat, portal and camp audits and
  their exact original source/input evidence.
- `PHASE4_NATIVE_CORNER_CHECKPOINT.md` and
  `phase4-native-corner-606122a.json`, with original positive/negative native
  logs, XML and historical fixture snapshots.
- `phase4-road-corner-saved-geometry/`, including original saved NBT, source
  snapshots, the analysis script/results, exact grades and SHA-256 manifest.
- `phase4-coastal-diagnostic-526235f-pending.json`, the authenticated running
  diagnostic source and status snapshot.

If the existing workspace survives, root is
`/workspace/scratch/c8e16ef8422a/Hunters-and-Gates`. Relevant sibling worktrees:
`phase4-road-traffic-check`, `phase4-ferry-diagnostics`,
`phase4-rail-observer-check`, `phase4-activation`, and
`phase4-coastal-diagnostic-b`. The activation worktree is still based on older
source and has no active pin edits or remote PR; refresh it from accepted main
before promotion. Do not reuse its stale source as the final candidate.

Only **one local Minecraft JVM/shared Gradle cache user at a time**. At this
checkpoint no local native test JVM remains running. The final corner run
finished before saving. Agent-local runtime-library symlinks are intentionally
untracked and must not be committed.

JDK: `build-tools/jdk-21.0.13.1+2`; Gradle: `build-tools/gradle-9.2.1/bin/gradle`;
launcher: `/workspace/scratch/c8e16ef8422a/phase4-gradle.py`;
cache: `/workspace/scratch/c8e16ef8422a/phase4-gradle-cache`.
The launcher accepts `--project-dir` and refreshes the live proxy configuration.
The local actual client display used authenticated Xorg/Mesa, not Xvfb.
Do not rerun known passing lanes without a changed source or a concrete gate.

Git fetch is available. Shell git push lacks authentication in this workspace;
the authenticated GitHub tools can create blobs/trees/commits and update refs.
Verify every uploaded blob SHA and the entire resulting tree. Update the
feature ref with its actual current expected SHA and `force:false`. The saved
checkpoint descends from `1f9b911`, so a properly checked fast-forward is possible.
Never print or commit temporary signed artifact download URLs.

The previous agents were `ticket_purchase` (road/normal journey),
`ferry_continuity` (coastal/geometry), and `native_readiness` (native/build and
source review). Their essential results are saved here; do not assume their
runtime state or tool stores exist in a new chat. A fresh team can divide those
same lanes while root owns city, independent generation and publication.
