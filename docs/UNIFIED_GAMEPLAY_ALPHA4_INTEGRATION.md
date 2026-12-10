# Unified gameplay integration — development only

## Current combined source — December 7, 2026

`integration/system-stability-unified-20261207` now includes the full system
source, monster intelligence and native NPC locomotion alongside accepted main
Food/Credits, the existing Monarch/NPC progression and Phase 8 baseline. Frozen
executable source **`109bdeb025964a9bf7576a75f5e8412eb7157218`**, tree
`9dc890704d8a627457513d047f00f657280038d2`, was clean throughout local validation.
The following documentation/evidence commits do not alter executable source.
The authenticated upload reissued Git commit metadata: uploaded executable
commit `225d04a8b25f188b439fe94267090ef26cb7b46a` has the identical complete
content tree. The [source map](verification/unified-20261207/uploaded-source-map.json)
records every verified file-tree and ordered-parent mapping. Local results keep
their original source identity; they do not become hosted acceptance receipts.

| Local check | Result on that source |
| --- | --- |
| Java unit suite | 1,469 tests, 313 reports; zero failures, errors or skips |
| Python suite | 1,359 checks passed with JDK 21 available |
| Production, native-test and client-test compilation | Passed |
| Selected native regressions | 53/53 passed: all 42 intelligence cases plus 11 Iron, Frost and transport cases |
| Actual production JAR inspection | Passed exact archive, metadata, Java 21 and bundled native provider checks |
| Source/pack consistency | Passed; manifest and pack lock remain byte-identical to accepted main |

The native run used the original complete city/transport/Society runtime and a
fresh disposable world, with an explicit 53-name diagnostic filter. It selected
53 of 1,276 registered cases. Its 2 GB local heap and two-processor limit did not
alter any fixture assertion or timeout. This filtered execution cannot replace
the unfiltered native, actual rendered, Windows, journey or restart gates.
See [the machine-readable record](verification/unified-20261207/local-validation.json)
and [original native XML](verification/unified-20261207/native-focused.xml).

### Integration corrections

Both independent monster branches used schema 10 for different terminal
ledgers. The combined decoder preserves objective-only and intelligence-only
schema 10, and combined schema 11. Current schema 12 also separates original
native observation ticks, delivery ticks and mission departure ticks from
Living Time ecology dates. Native retention continues with elapsed time while
a healthy paused ecology day remains frozen; unavailable clock authority
cannot invent a fallback date. Genuine old serialized fixtures include an
outbound mission and retain identities, histories, ownership and replay guards.

The previous 4 MB limit could reject legal combined histories. The retained
ledger caps now fit within an explicit 8,000,000-byte envelope: the saturated
schema-12 fixture round-trips 6,342,452 bytes, and an independent conservative
upper bound is 6,574,581 bytes. Summons also retain per-body fresh targets and
the original controller for unsupported newer Monarch bodies.

The UI probe requires the exact 71 integrated ability identities. Frost waits
for real native/global readiness; the embedded player receives its original
once-per-tick native maintenance. The NPC Iron fixture retains its original
self-hit, finite paid reserve, native counter, secondary-hit and replay checks.
It uses the established deterministic native nonreaction input and restores
the original controlled encounter geometry at the strike, preserving normal
physics, original payments, maximum attempts and the 175-tick limit. These
fixes resolve observed fixture failures without changing production combat.

The narrow native road-clearance correction releases only incident-owned
closures when original clearance predicates are satisfied, even while missing
civic facilities leave care pending. It does not manufacture responders or
spend funds. All four corresponding native regressions passed locally.

One shared regex selector now owns native diagnostic selection; the duplicate
Judgment selector interpreted the same property incompatibly. The modern CI
leaf also requires fresh nonempty native XML from both original profiles, so
Minecraft catching a startup error and returning zero cannot qualify the job.
The original 33 leaves / 11 groups / 131 critical steps remain mandatory. The
additive Linux/Windows legacy-save migration matrix expands the release candidate
to 35 leaves / 12 groups / 141 critical steps without changing those original gates.

### Remaining qualification and excluded work

Main remains `83018d47e24310c6add022f7ed8db5d2216584bb`. The combined version is
development `0.6.0-alpha.5`; no release, installed build or managed-pack
activation is claimed. Full same-attempt Powers acceptance and independent
compatibility must identify this PR's actual synthetic merge, ordered parents
and tree. Publication, native packaged qualification, Windows delivery and
activation retain their separate requirements.

Newer Monarch `ede91f40bbda38ca7887555afc0f3811ad2bad24`, compatibility recovery
`dda87f8b52c15f5410ed842a95d3b958f1af840d`, Phase 7
`f05ff0d53115be9cd526491c06e705353f5d5662` and full-city PR #262
`165f2ab313e78fe2811d70081b2daea62486b7ca` are not included. Their independent
branches and active work remain intact. The records below retain their original
historical source and verification scope.

## Historical integration sequence

Started December 6, 2026 (Toronto). Preserve accepted alpha.4 main `83018d47e24310c6add022f7ed8db5d2216584bb`, including its food/Credits and native gameplay owners, and the original active pack pin. No main merge, release, or activation is implied.

First development checkpoint: Monarch/NPC progression PR #242 at `4ae967c2d72f0db68938d8d6cb4f699caed622e5`, a direct descendant of accepted main; runtime and rendering qualification remains outstanding on the newer Frost/Iron refinements.

Phase 8 initial telemetry/continuity slice PR #195 at `f49cb27f7e9034f4ee98e74bccb6a3a35bab2a1d`: import all 21 nonconflicting changed blobs with exact modes and SHAs; reconcile five source/document conflicts with the current integration tree (preserve the newer bridge's clock accessor, existing runtime logic, evidence collectors, and roadmap entries). Keep alpha.4 mod version and the original WORK_CONTINUATION.md rather than replacing them with an older feature-version/handoff. Historical evidence remains attributed to its original execution. This is a source integration, not a tested combined gameplay result. No native builds or tests have executed for this combination in this session.

Next: qualify this source; reconcile shared system owners, monster intelligence and Phase 7 against this branch without altering their original development branches. Do not independently merge overlapping stacks. Preserve the original mandatory acceptance gates, player saves, pack pins and paused work. The modern city branch remains isolated until its own combined acceptance.

## Shared-system foundation continuation

A successor to draft PR #250 preserves its original queued CI because both workflows cancel older in-progress runs for the same PR. This source combines its frozen checkpoint `6e2d569421623a6ccd257088e8d02581a929fbf4` with PR #209 `d572aa43d06c19687953c9eb60e7e7dff111c8ed` (including #207 and #208). Three-way tree inventory: 52 incoming paths, 48 copied with exact blob/mode identity, four reconciled with the current source. Preserve Phase 8 regional telemetry while using the identical legacy clock conversion, preserve the WorldCredits import and current economy methods, and retain existing acceptance workflows and version pins. Adds shared infrastructure and readiness queries, typed incident/history projections, atomic incident closure reconciliation, clock-domain helpers, save checkpoint guards and bounded performance instrumentation. Full combined compile, native, rendered, save/reopen and compatibility acceptance remain unverified. Later shared-system PRs #210–218 and transport follow-ups remain to reconcile; do not claim their complete implementation or qualification. Preserve the original branches and CI. This is a development candidate, not an installed build.

## Transport safeguards and diagnostic continuation

Frozen #252 `cb5633c47326082c1e471f8582c0f24ad5d00762` plus #216 `1d7f261c6824a8ae10ff0dca259e0690da5f9cf8` (includes #210–215). Three-way inventory: 26 incoming paths, 18 copied exactly and eight overlaps. Reconcile seven overlapping files; retain the newer EntityDepartureGameTests byte-for-byte, including its existing positive diagnostics and blocked-return test. Preserve existing alpha.4 currency labels, payment settlement, refund owner and pre-existing headroom guards. Add exact ticket/manifest preflight, revision-safe mutations, vehicle sale/purchase/rental admission, paid recovery clock and native regression coverage. Preserve original workflow release dependencies including food and currency, and the legacy system-stability-only acceptance receipt jobs without expanding their scope: those older 12-leaf receipts do not qualify the unified matrix. The new candidate still needs independent exact-current-source acceptance of every existing workflow, including food and Credits. The remaining #217/#218 city/provider and final-platform reconciliation, monster intelligence, Phase 7 and other lanes are not claimed integrated. No local Minecraft/Gradle execution; source and tree verification only. Preserve #252 and its queued CI as a frozen predecessor.

## Bounded native-road and MTR geometry continuation

Frozen #253 `25a0cea1e634a7a9ce62aad0bb33bc5e2a986d06` remains unchanged. A full #218 merge is not safe at this checkpoint: the earlier comparison against Phase 6's ancestor found 576 incoming paths and 106 overlapping nonidentical paths, including unrelated economy, provider, power, release and verification changes. Instead selectively import 16 exact source/test blobs from #218 `de4a3b1b229c634f7bc6f52787d097b79c18d2a8` (including the hardened successor of #217's geometry extraction). No #217/#218 full ancestry is claimed. Each selected path was absent or identical to its original Phase 6 base in #253; RoadConstructionPlan, RoadNetworkPlan, MtrNativeAdapter and MtrMixinPlugin are byte-identical across source and current trees. Reconcile one registration file by adding only the two pinned-MTR fallback mixins, preserving the original plugin and existing registrations. Existing native road owner now delegates finite lane steering to RoadLaneGeometry; pure bounded corridor/route finder and exact observed-route reference validation are available for later provider wiring. No CityWorld registration, native parking, provider activation, new tickets/commissioning, provider save migration or city-overhaul acceptance is implied. MTR fallback caches only identical immutable RailMath during the exact ClientData fallback scope; mutable Rail construction and authoritative lookup remain native. Original unit, golden geometry and four native MTR regression cases are included; historical source tests are not combined execution evidence. CI/build/physical traffic validation remain mandatory. No local clone (GitHub DNS unavailable in container), Gradle or Minecraft execution. Keep original alpha.4 versions, pack pins, all original workflows, main, other branches and saves unchanged. Remaining #218 provider/platform wiring, full acceptance and monster intelligence still need reconciliation.


## December 7: full system source reconciliation

The next isolated candidate starts at PR #254
`fc4884222b07427c374c5de17b09fc8fa5df14d5` and merges PR #247
`8e99696b0ba32a3b17a748e523228169df73d97a`. The accepted main Food/Credits
owners, Monarch/NPC source, Phase 8 metrics and previous bounded road/rail
corrections remain included. The full system stack adds native city provider
integration, destruction recovery, diagnostics, checkpoint protection and the
original Windows/restart acceptance wiring. This is a source merge; it does
not promote either donor's historical test evidence into combined acceptance.

Eight overlapping paths required reconciliation. Registration preserves both
Monarch vessels and destruction/diagnostic listeners. The country owner retains
one published-state accessor and the existing regional telemetry. Transport's
refund conflict is whitespace-only; its revision and escrow rules are unchanged.
Native departure predicates and limits stay identical, with stable observed
values in failure messages. The remote cue fixture retains the existing trace
and the system lane's failure-only native snapshot, without changing its three
native tick boundaries or any eligibility assertion. The roadmap retains the
implemented initial Phase 8 baseline and all future scope exclusions.

The candidate adopts the system lane's reserved `0.6.0-alpha.5` development
version so the optional native provider's exact core contract remains coherent.
The active manifest/pack pins and published release objects remain unchanged.
This supersedes the earlier development-only instructions to keep alpha.4 for
this combined source; the historical source records above retain their own
original identities.

The root branch name `integration/system-stability-unified-20261207` preserves
the full system acceptance trigger. Every original 32-leaf Powers execution,
all ten dependency groups, exact-source receipt matching, independent
compatibility, packaged native qualification and delivery/activation gates are
still required. No native game, rendered journey, Windows acquisition or
save/reopen success is claimed by conflict resolution or Python source checks.


### Required rendered NPC locomotion on the combined source

The incoming monster/NPC integration retains its separate actual rendered NPC
locomotion workflow. The system acceptance inventory therefore expands to
**33 execution leaves in 11 groups**, preserving every original leaf and adding
`npc-locomotion-smoke / rendered-npc-locomotion`. Its exact native runtime
preparation, rendered idle/walk/run/equipment execution and independent evidence
verification must all succeed on the same candidate/run/attempt. Missing,
skipped, failed, cancelled, stale or partial results block acceptance. The
prerelease publisher also retains this dependency; the old 32-leaf receipt
cannot certify the combined source. This wiring alone makes no native or
rendered success claim.
