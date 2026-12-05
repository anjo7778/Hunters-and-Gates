## Phase 6 qualification progress — still incomplete

Evidence update: 2026-12-05 08:35:24 UTC. PR 206 remains unmerged at `0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b`, actual test merge `d285f20293a1d60d08a8604749ab5467f4c59d6c`. Its existing final 21 checks remain **16 successful / 5 failed**. Isolated results and reader successes do not replace a fresh qualification of the combined source.

### Reviewed combined source is prepared, not published

Unreferenced candidate `157af49f3f8073843c6bb5a89d70df3dc34ec2a5`, tree `ca4794a21569a009b603cb62645822dd3f20840b`, has sole parent the current PR head. It combines the reviewed Windows/Eye, Modern, Ferry and Journey closures: **46 source/resource paths**, plus the substantive closeout inventory and a historical-README-preserving append. Root verified **48 declared changes: 20 replacements, 28 additions, no deletions**, with all 7,484 other parent leaves preserved. All 941 directory/root hashes match the actual candidate.

Source inventory: `382f6ebcdedfa7a8c97a341e3290e42818a587af`; complete plan: `13fd0e6c3ef3f5fe4bc1aaedd0cb2ae945352472`; root tree proof: `66cbfb930f057baaf86006602d12dad16b5c15ac`. The only cross-lane path collision is the gameTest TOML, resolved by the separately reviewed exact base-plus-two-appends blob `37c2d3769b1c4aaf84cbd14974fd9f57039f778b`. No canonical workflow or diagnostic opt-in is changed. The actual independent tree peer, fresh case-inventory review and final Journey evidence decision remain pending. No candidate ref or qualification run has been launched.

### Actual isolated outcomes

- **Windows local collection: full isolated PASS.** Source `4857e45f1824ae548264d21e647fef83b61490f2`, [run 47480017459](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47480017459), job `145548470777`: all 13 steps, 1/1 NPC, 9/9 unit and 55/55 native checks. The intended finder collected the original fully owned drop after its pickup delay expired, at drop tick 46 with the original line of sight. No player pickup-guard callback was exercised; guard runtime success is not inferred.
- **Eye: full isolated PASS.** Source `fffa432e3c01ecfe94c1ce3fc42331c6193a864b`, [run 47444323469](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47444323469): all original 20 steps, 5,687 checks and 653 screenshots, including 15 continuous-cast/save-rejoin Eye checks.
- **Ferry FBB: full isolated PASS with complete original report recovered.** Source `fbb9308de9db38fe532d00929ce31304e0123bad`, [run 47493625394](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47493625394), job `145591691133`: original native and strict steps succeeded. The complete source-bound report is passed, with **179 recorded checks, nine screenshots, outbound and return ferry journeys**, and same-world wallet/fleet persistence evidence. The strict verifier included the original required clock pause. Full original native log: `6cf41a4f7ec5b2ca599e94fb7fd2868d2b7183c6`; full 425,468-byte report: `7104b92916f6221094ab2dfa84956f044062b0c9`; full derived protocol value: `1d376ad779dc844b5ee76be966f99c6a0ab6d900`.
- **Ferry recovery is complete and separately scoped.** Reviewed reader `138c9520872a36a6a99cb189a690e37de5d80d68`, [run 47498447511](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47498447511), job `145606784826`, succeeded. Recovery `67776f43f4d02494bf42a08112351e897a44a7ff` verifies all three declared portable frames, zero omissions, strict raw-report parsing and whole-value protocol replay. Original ZIP `15922023894` was acquired once by the reviewed hosted reader; retained custody copy `15923726477` is unrequested. This custody result does not grant combined-source acceptance.
- **Earlier Ferry F174 failure remains recorded.** [Run 47481780036](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47481780036) failed strict acceptance after the original passenger drowned. Its recovered report `59e4085e331b98b06654fafa7490084fcaccd381` separates an early actual empty-clamp clearing from a later closed-door rejection. FBB's passive observation delta is not claimed as a production repair, and the later pass does not rewrite that failure.
- **Modern529b: TWO actual failures, diagnosis held without a justified correction.** [Run 47488706602](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47488706602), job `145576254814`, failed. Complete XML `10c728e219d0c77ec5209e7aabd75ae3417697f2`, recovered by successful reader [47493475432](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47493475432), contains 1,111 records / 1,102 distinct class-name pairs, two failures, no errors or skips. The landmark reached its original observation bound with zero builds; the used-car case failed native entity-I/O/ticking readiness before transactions; cold signal passed. Exact owned dependency flow reaches the fourth region future. Source ordering and an active worker do not demonstrate a scheduling defect. Primary analysis `ad0ff5c19504c2dc54785c398734b6f90114a8c6` and independent `405150a7e8aa7d084e5ce6dc5c7de0d3b844a845` preserve the unresolved producer/service and readiness-operand discriminators. No timer, pacing or bounds change is selected.
- **Journey ED600: actual TOTAL-deadline failure, full report recovery in progress.** [Run 47490471534](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47490471534), job `145581813559`, failed native step 7; strict step 8 was skipped. Full original log `b2220f06cdd30bb0c5f2de8ead424d7d6d5af2f7` (4,844,572 bytes) and custody `9662fd576c2500cf44bedb23cb29b131064e4df8` are preserved. The complete-log analysis `75e4c7370d10c749f25405b7ada1193209493aff` records passenger-flight completion followed by charter availability waiting at 07:54:46 UTC, then the original 75-minute total deadline at 08:01:30 UTC. The charter's first native timetable read completed; its terminal state and actual Offer result are not established by the log. This is distinct from the earlier286 taxi STEP timeout.
- **Journey reader succeeded; root report interpretation is pending.** Reviewed reader `4c960e1c92387357b9cbff57024a5d415d3ae9f4`, [run 47499551557](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47499551557), job `145610246657`, is terminal success. Original ZIP `15923260384` has one allocated, consumed hosted-reader budget; root has not requested a second original or interpreted unseen frames. Its sole helper-log request remains pending terminal source/custody capture. Source audit `27d2e805fdc3cc7a52f3a3fbf128388d31dc3db3` finds availability-before-purchase consistent with the production API. No speculative ordering change or new Journey diagnostic is selected.

### Evidence and current custody

Evidence checkpoint 10 is now live at `3d6f3f45e55fa3fd3fbf371180d596c60db4fdcb` on `diagnostic/phase6-source-evidence-20261204`. It preserves its **07:39:03 UTC freeze**, with all 10,202 parent leaves unchanged and 174 documentation additions. Peer `5fde6897ba5b9b407716edc0d24d8df3ef9bd081` verifies complete actual trees; fresh CAS readback is `fb4458037dc5c12a7d4259410e04eef0b91871fe`. Later Ferry/Journey outcomes are separate records, not backfilled into the frozen snapshot. Inherited non-document differences on the evidence branch are not a production overlay.

Current root custody is **48 consumed original job-log requests, one pending JR2 helper log, 20 spent original ZIP budgets and two spent retained-copy ZIP budgets**. The Modern529b native-log request's Transport-closed error remains an unavailable, spent log; correction `7361635afe798fe49494c10153fe6ba89a3496c8` is authoritative. Complete saved UTF-8 originals are preserved and fully read back before analysis. Binary custody uses verified creation plus full saved-base64 readback, strict decode and rehash; direct binary Git readback is not claimed. No original endpoint is retried.

### Remaining release gates

The final reviewed source still requires its **first fresh complete canonical 21-job qualification**, ordinary merge, all **12 release prerequisites plus publisher**, immutable public alpha.2 JAR, separate **16-archive/schema-3 activation**, released-pack native server verification, Windows install/update/rollback/resync/repair and final evidence-bound documentation. Original actors, custody, funds, items, room/reach/chunk bounds, clocks, deadlines and cleanup remain protected. No failed check is waived or counted as a pass.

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
