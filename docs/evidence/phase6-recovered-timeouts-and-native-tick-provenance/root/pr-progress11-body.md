## Phase 6 qualification progress — still incomplete

Evidence update: 2026-12-05 06:31:29 UTC. This PR remains unmerged at `0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b`; its actual test merge is `d285f20293a1d60d08a8604749ab5467f4c59d6c`. The existing final 21 checks remain **16 successful / 5 failed**. Isolated diagnostic or corrected-fixture runs below do not replace a fresh final qualification on the combined source.

### Isolated results and current work

- **Windows local collection: isolated full PASS.** Commit `4857e45f1824ae548264d21e647fef83b61490f2`, [run 47480017459](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47480017459), job `145548470777`, completed all 13 original steps. Strict evidence reports 1/1 NPC, 9/9 unit and 55/55 native checks. The actual original drop was collected by the intended finder with the full original authority and owned lot: first collection return was false while the pickup delay was active; the later return was true at drop tick 46 with the delay expired and original line of sight. No player pickup guard callback was exercised in that run, and no guard success is inferred. The tested production local-collection correction and the earlier narrowly scoped custody guard remain separate carry-forward elements.
- **Eye: isolated full PASS.** Commit `fffa432e3c01ecfe94c1ce3fc42331c6193a864b`, [run 47444323469](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47444323469), completed the original 20 steps, 5,687 checks and 653 screenshots, including 15 Eye continuous-cast/save-rejoin checks. This still requires validation in the final combined source.
- **Ferry F174: actual native failure, complete report recovered.** Commit `f17427ed6250b529999c92a4d1f3759df0da42cc`, [run 47481780036](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47481780036), failed during leg-1 boarding when the original passenger drowned. Native command step 7 returned process success; strict step 8 failed. Process exit is not scenario acceptance. The complete original log is `cfccceaa47ad0fe06899d497d98eba7e0d9c7003`. Reader `589ee4773cc0fb73c6662cfa555ac35bdc089157`, [run 47486871349](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47486871349), recovered the complete 149,933-byte original report `59e4085e331b98b06654fafa7490084fcaccd381` and independently replayed its whole protocol section; recovery receipt `2c7c15d0355a5e51bf5119cb0c71225111b7c05c`. The optional watchdog member is explicitly missing. The report records a successful native doorway-box match, followed 11.458425 ms later by actual native empty-clamp clearance and an exit packet. A later non-exit packet was rejected with the actual door multiplier at -1, followed by native disembark/Exit/clear. Those are distinct events. The original floor-clamp operands/results were not recorded, so no geometry, timer, admission, support or actor change is justified from this sequence alone. A narrow passive clamp capture is being prepared under the original bounds.
- **Modern D216: full originals recovered; task-provenance diagnostic running.** The D216 full profile has 1 failed testcase record, 0 errors and 0 skips among 1,111 records / 1,102 unique class/name pairs. The failure is the original landmark-finish assertion; cold-signal passes. Original tickets and a pending center entity-ticking future remained present. Shared worker activity does not establish ownership of the particular dependency. Reader `29e2aecc1094bd38acb45eebc68bd2f33d1f2f10`, [run 47483188270](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47483188270), recovered the nine selected originals; seven absence-profile outputs are missing because those native workflow steps were skipped. Recovery `350530560994f73d1ce144252ec93ccc2f497860`. The original D216 job-log request failed and remains spent/unavailable. New diagnostic `529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc`, [run 47488706602](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47488706602), is in progress on its original full native job. Independent source and complete-tree reviews are clear. It observes an actual returned center generation-task reference and synchronous native holder calls while preserving all fixture bounds, tickets, native calls, deadlines, workflow steps and output caps. No native success or repair is claimed.
- **Journey 286: complete taxi-step failure evidence recovered; vehicle-ticking diagnostic in final review.** Reader `cf2b77ba0cd1986abee3fc1dafeb1b3235b48e0b`, [run 47483094686](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47483094686), recovered the complete report `30cc84550b10a05736d381687eb9887302c5c84a`, watchdog `48a7f6965162090c5ec62d016fb7b2852ff8ac2a` and whole movement section; recovery `8978fb8cda5192f2366ad727e4d53df50d0fdf7c`. This episode hit the original 240-second taxi-step deadline at 230.353937/256 m projected progress, with total-fixture time still available. It is distinct from the earlier AIR total-deadline failure. Passenger-packet movement counters do not describe all taxi work; a signal-head ticking predicate does not establish taxi ticking. The new passive source distinguishes original boarded/held references from original UUID lookup results and observes the taxi's actual native lifecycle/eligibility calls. All source and runtime limits remain in place. Compilation, installed selector application, runtime coverage and outcome remain pending.

### Evidence and remaining acceptance

Evidence checkpoint 8 remains live at `4716ba728a5fce0fd4668962c9a415020f6e5856` on `diagnostic/phase6-source-evidence-20261204`, frozen at 05:21:26 UTC. Later Ferry completion and Modern/Journey/Ferry original recoveries are separately saved with complete-log/readback custody; checkpoint 9 is being assembled without rewriting earlier snapshots.

Root has consumed 43 original job-log budgets and has one pending original log for the new Modern diagnostic. Original archive budgets are tracked separately; the F174 archive was acquired once by its fixed reader. New retained-copy artifacts have not been downloaded again. Binary transport preservation uses verified creation SHA plus complete base64 readback and strict re-decoding; it is not described as direct binary-blob readback.

The completion sequence remains: finish the remaining evidence-supported corrections; compose the exact final source; pass all 21 fresh required checks; ordinary merge; pass the 12 release prerequisites and publisher on the same release source; verify the immutable public alpha.2 JAR/checksums; separately activate all 16 archives with schema 3; validate the released-pack native server and all five Windows install/update/rollback/resync/repair operations; then publish truthful final documentation. Release and activation remain pending.

### What this source changes

- **Original-lair retention, five game-test files.** The first successful original generation callback retains the same nine authored-room chunks before entry. The original boss object, UUID, provenance, room, alive/full-health checks and cleanup contract stay in place. The five files exactly match the isolated Windows source that passed its fresh native NPC acquisition and unchanged strict verifier.
- **Ambient spawn readiness, two production files.** Immediately before the original height query, the existing optional Society mixin checks the selected candidate's existing visible holder and completed FULL chunk result. An unavailable candidate returns through the native nullable failure path. The direct dry-spawn predicate likewise returns its native false result for an unavailable column. Available candidates continue through the original height, fluid, state and collision checks. The helper requests no chunks and performs no wait or world write.
- **Precise behavior boundary.** The first unavailable candidate ends that finder invocation; the already-consumed random prefix is preserved. Native caller failure handling and the existing reconciliation cadence own subsequent work. External collision-shape and `noCollision` callbacks retain their original behavior; the guard is not a claim that every downstream third-party query is nonblocking.

The complete candidate contains **7,504 leaves and 941 directories**: 7,497 parent leaves preserved, three replaced, four added and none removed. All **19 canonical workflows**, all **124 client-test files**, every validator, resource, build input and documentation file are unchanged. The two production paths and five game-test paths are the complete delta. No diagnostic wrapper or passive target/altar observer is added by this commit.

Independent review reconstructed every candidate directory/root hash, compared every leaf tuple and ordered parent, and verified the five retention files against the actual successful Windows source. Full plan: `082a90b1e8593341f6a75d280fa0bd527e130404`; root proof: `bc70d2934ce540ea35a4c4616e6d7eb06ae6b481`; independent peer/proof: `976d9484fbc3cb05b7f41c273105476cd9fd6fd0` / `31b0fb9007aa64fcc6bc4c311144c177e327a3f5`.

### Exact qualification registration

The eight runs are attempt 1, event head `0dba9ac0`, PR 206, base `86bfb683`. Source binding `5a720f92bd5f5e2dd89919490c4e7ae6f88350b9` records the actual test merge and complete reviewed tree. Registry `add302ed1819ede5f85766d1ca69187e4eb357ed` records all 21 exact job IDs, checkout roles and exclusive original-log owners.

| Workflow | Required checks | Run |
|---|---:|---|
| Hunter powers addon | 12 | [47420134157](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47420134157) |
| Phase 6 workshop preflight | 2 | [47420134195](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47420134195) |
| Phase 6 process restart | 2 | [47420134137](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47420134137) |
| Compatibility | 1 | [47420134127](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47420134127) |
| Currency | 1 | [47420134106](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47420134106) |
| History rules | 1 | [47420134186](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47420134186) |
| Published pack delivery | 1 | [47420134180](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47420134180) |
| Curios dependency audit | 1 | [47420134134](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47420134134) |

Powers, compatibility, currency and history check out the actual PR merge. Preflight/restart check out the exact head. Delivery checks head and base; Curios has no checkout and retains its event/workflow binding. The final acceptance must respect those distinct roles.

### Observed evidence and its limits

The original `7bffa/a4dd` matrix remains **17 successful and four failed checks**. Its CORE, Windows, Linux and rendered-journey failures remain preserved.

- **Windows correction:** [run 47395394951](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47395394951), source `3b57cfdc`, passed the original NPC acquisition and strict custody verifier with the exact five retained files. This is source-specific component evidence.
- **CORE observer:** [run 47396223775](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47396223775), source `ef1936e4`, passed native acquisition and strict verification. Its two captured collection ticks had null targets; the first waited for pickup delay and the second collected the original drop. The live-target snapshot was not triggered. It neither identifies nor resolves the earlier live-target refusal.
- **Linux altar observer:** [run 47405774337](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47405774337), source `69f28ead`, passed native acquisition and strict verification in a different original room. Six native altar sets were observed, with no first-outside record or capture omission/error; the retained latest set includes native primary-search failure followed by fallback success. The earlier unavailable-geometry creation/motion history remains unobserved.
- **AIR evidence:** the original watchdog caught `HunterPresenceManager.isDryHunterSpawn` reaching `Level.getFluidState` and a synchronous chunk wait. The concurrent structure-generation worker is not linked to that exact awaited chunk, and this snapshot does not explain the complete flight delay. The exact pinned Society class and full disassembly were recovered by [static helper 47413735074](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47413735074). The complete original bytes, reversible byte view and source-bound analyses are preserved in [evidence checkpoint 89acdbc4](https://github.com/anjo7778/Hunters-and-Gates/tree/89acdbc430532634ba3bef57a48fc03f8f6aed72/docs/evidence). Actual combined compilation, Mixin application and full AIR completion remain qualification obligations.

Original body/provenance checks, room and reach bounds, item/fund custody, native input/boarding requirements, clocks, deadlines and cleanup are preserved. The new source must pass every original gate without waiving the earlier failures.

### Remaining closeout gates

1. Resolve the observed failures with reviewed, evidence-backed corrections, then complete and verify all 21 required checks on the resulting exact final source and actual test merge before an ordinary qualified merge.
2. Complete all 12 native release prerequisites and the publisher on the qualified release source, and verify the immutable public alpha.2 JAR.
3. Apply the separate 16-archive/schema 3 activation, then verify the released-pack server and actual Windows install/update/rollback/resync/repair behavior.
4. Update the final completion documents from those actual receipts, preserving the existing Phase 4, Phase 7, Sans and other historical boundaries.

### Preserved original submission

The text below is retained byte-for-byte as the historical submission. Its candidate counts, run status and source hashes describe that earlier stage; the current status and scope are above.

---

## Why this change is needed

Phase 6 release qualification exposed assumptions in the native test connections, NPC return lookup, workshop fuel checkpoint and rendered rail input. This PR corrects those fixtures while retaining the real native completion paths and original acceptance requirements.

**This is the final combined source candidate; source qualification is pending. Alpha.2 remains unpublished and the active managed pack still pins alpha.1.**

## What changes

- **Native connection:** answer the exact actual keepalive challenge after its successful outbound write through the original native listener. The corrected diagnostic recorded an actual reply, without a timeout-state override.
- **NPC return:** center the existing query box on the original dungeon instance’s current native exit when present in the correct dimension. Keep its extent, instance UUID filter, uniqueness check, actual portal interaction, original party movement and 4,000-tick limit. Cache the actual query bounds in the existing failure snapshots.
- **Workshop fuel:** manually settle an INSERTED receipt once; preserve an already SETTLED receipt for the original held-surplus assertion. Native charge, payment, reload, final release and no repeated burn remain required.
- **Rail input:** bind the actual selected vehicle before input, recover onto actual overlapping support and use ordinary walking/jumping along the original supported path. Keep real native boarding, ticket/body ownership, height guards, clocks, deadlines, captures and the full AIR implementation.
- **Failure evidence:** retain bounded original phase-0 and diagonal-readiness observations after their original guards fail.

The code delta is seven test/support source files, accompanied by two review documents. Production source, native world geometry, dependency and active-pack pins, acceptance verifiers and all workflow job commands remain as reviewed in main. Four existing workflow path filters also include the closeout review directory, as explained below. Diagnostic-only workflows are not imported.

## Original evidence and limits

The [original 27bb diagnostic](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47253572949) passed 951 unit cases, 1,011 full core native cases, genuine God acquisition, 1,052 city cases, and 1,111 full / 681 absence modern cases. Its separate NPC run failed the original deadline after 26 missing-core observations and 3,973 empty portal queries. The helper had collected the original core and kept ticking. The original exit location, portal suppression and visibility were not recorded.

The [read-only original inspection](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47258802359) preserved that failure, checked exact archive identities/CRCs, and replayed the unchanged receipt checks against original source files. Canonical artifacts omit compiled classes, so the receipt replay does not claim independent compiled-byte verification.

Independent static reviews bind final NPC source `6eee99cf` and rail source `06a1c43a`. The observed fuel checkpoints exercise INSERTED; they do not demonstrate the SETTLED skip branch. The corrected rail journey is separately [running on its frozen diagnostic source](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47267521775); its remaining door-open window is not assumed.

The old [6db release](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47242255457) also failed three preparatory entity-readiness guards and one arsenal cast. Their exact underlying predicates were not retained, and source review establishes no additional behavior or timing change. Those exact cases passed separately on 27bb and remain mandatory on this combined source. Earlier failures are not converted into passes.

## Complete source-check registration

The first candidate `ad4ab888` (tested merge `b28398bd`) registered 17 of the 21 required leaves. Delivery, history, currency and Curios workflows had narrower pull-request path filters, so waiting could not register those four checks.

Commit `2be1a446` adds `docs/evidence/phase6-native-closeout-source-review/**` to each of those four existing filters. Each workflow gains exactly one 64-byte line; removing it reproduces every original byte. All job commands, assertions, permissions, concurrency and time limits are unchanged. The seven Java blobs are identical to the first candidate. The root verified all 5,538 tree leaves and the sole-parent ancestry before the expected-SHA branch update.

All eight original workflows and 21 required leaves must now qualify this synchronized head and its actual tested merge tree. Initial-candidate executions are retained separately; they do not qualify the new head. At the preserved 05:32:09 UTC checkpoint, initial CORE and Windows preflight had started, while the other 15 registered leaves remained queued.

## Qualification required before closeout

- All 21 required source leaves must pass against this candidate and its actual tested merge tree. Fresh Java compilation and complete NPC/rail execution are still required.
- The final source must then pass the full release graph and publish its actual immutable alpha.2 JAR.
- The actual published JAR must pass separate 16-archive managed-pack server and Windows install/update/rollback/resync/repair qualification before activation.

No local JVM, Gradle, Minecraft or javap was run for this preparation. The first candidate is an ordinary child of existing release head `6dbf8145`, whose tree equals current main `86bfb683`. The trigger correction is its ordinary child, preserving normal release ancestry.

[Exact source review](https://github.com/anjo7778/Hunters-and-Gates/blob/2be1a446c9cba652d411e6a87cf6c07633cb7bcd/docs/evidence/phase6-native-closeout-source-review/source-review.json) · [Preserved original evidence](https://github.com/anjo7778/Hunters-and-Gates/tree/diagnostic/phase6-source-evidence-20261204/docs/evidence)
