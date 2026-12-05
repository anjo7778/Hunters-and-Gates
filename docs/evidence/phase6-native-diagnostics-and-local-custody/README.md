# Phase 6 — checkpoint 8: native diagnostics and local custody

**Frozen observation: 2026-12-05 05:21:26 UTC. Phase 6 remains incomplete.**

This checkpoint appends evidence to checkpoint 7 at `82e82c48fc3a4d2327e47e342f221b470e407f54`. It preserves every earlier byte, including checkpoint 7's historical 03:23:48 UTC observation. The [frozen state](root/launches/checkpoint8-frozen-state.json) and [frozen custody ledger](root/launches/checkpoint8-frozen-custody.json) define this checkpoint's observation boundary. Individual runs were observed at the times stated below; the freeze time is not a claim that all runs were polled simultaneously.

## Qualification and pull request

The existing combined source remains failed: **21 required checks, 16 success and 5 failure**. All 21 original-log requests are consumed, with 18 originals saved and three retrieval failures. No new combined source has been qualified.

PR #206 remains open and unmerged, with head `0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b` on `integration/phase6-native-closeout-20261204` and base `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` on `main`. Its actual prior test merge is `d285f20293a1d60d08a8604749ab5467f4c59d6c`. The precision-corrected progress-9 body is `2406238e53a5d108f4b6d0df5aa10972e7fddb36`; the frozen PR record reports an update at 2026-12-05T04:59:06Z. These are the preserved PR facts, not a later live lookup.

## Isolated results

| Source and run | Preserved outcome | Scope |
| --- | --- | --- |
| Windows local collection `4857e45f1824ae548264d21e647fef83b61490f2`; run 47480017459, job 145548470777 | Complete original job **PASS**: NPC strict 1/1, Windows units 9/9, native workshop 55/55 | Isolated source qualification. Original log, complete diagnostic records and strict literals are retained. |
| Modern async observation `d21626fbcd48edea0596330955e480b6d56af0f5`; run 47478037348, job 145542068938 | Step 6 failed; steps 7–9 skipped; collector/upload succeeded | The sole original-log request failed with Transport closed and is permanently consumed. Native cause awaits the original artifact. |
| Journey movement observation `286959d27d47b25adcb912190cd5af2ab163de9c`; run 47478348972, job 145543057965 | Native step 7 failed; strict step 8 skipped; collector/upload succeeded | Actual STEP deadline at the border_taxi 256 m checkpoint. This is a separate episode from the earlier AIR total deadline. |

The completed-run API records report `updated_at` values of 04:47:40Z for Windows, 04:37:59Z for Modern and 04:43:55Z for Journey, all on 2026-12-05. Those API update timestamps are not substituted for an unrecorded polling time. See the exact [Windows](root/lc/terminal.json), [Modern](root/md/terminal.json) and [Journey](root/jd/terminal.json) terminal records.

Windows observed three escrow ticks, two normal collection returns and one true return. The first attempted collection refused an active pickup delay. At body tick 2800/drop tick 46, the eligible same-original core was collected with distance squared 3.0237220625674737, line of sight, expired delay, full authority and an owned lot. **The pickup guard was unexercised:** zero observed Pre, Post or final-return verdict events, and no witnessed negative-player/positive-NPC sequence. The success does not fill those missing observations or establish combined/released-pack acceptance. See the [isolated outcome](root/lc/outcome.json), [complete records](root/lc/record_bundle.json) and [native/strict literals](root/lc/qualification_records.json).

Journey's complete log chronology retains repeated stationary vehicle position/tick-count intervals and later red-signal observations. Those observations do not identify an omitted middle cause or connect the episode to the old AIR stall. The pending reader preserves the full report, watchdog and existing movement-observation section for interpretation.

## Pending runs at their recorded observation times

| Run / job | Exact source | Last observed UTC | Recorded state |
| --- | --- | --- | --- |
| Ferry 47481780036 / 145554154029 | `f17427ed6250b529999c92a4d1f3759df0da42cc` | 2026-12-05 05:16:50 | In progress; original terminal log pending |
| Journey original reader 47483094686 / 145558377055 | `cf2b77ba0cd1986abee3fc1dafeb1b3235b48e0b` | 2026-12-05 05:20:15 | Queued; original helper log pending |
| Modern original reader 47483188270 / 145558676349 | `29e2aecc1094bd38acb45eebc68bd2f33d1f2f10` | 2026-12-05 05:20:15 | Queued; original helper log pending |

The Ferry source has independent source and complete-tree reviews; runtime sufficiency remains pending. The two readers are custody-only inspections. Their static proofs, successful launch records or future artifact recovery cannot grant native acceptance. Exact contracts, ready-only fills, tree proofs, launch records and registrations are retained under [root/launches](root/launches/).

## Original-input custody

The frozen root ledger records **39 consumed original job-log budgets and three pending root-owned original logs**. These are root-owned counts, separate from the failed combined qualification's 21-request ledger. Consumed does not mean that a log body was recovered.

It also records **16 original ZIP budgets**, including the two newly allocated reader requests, and **two retained-copy ZIP budgets**. Original artifact **15916250395** belongs to Journey286; artifact **15915677722** belongs to Modern D216. Each budget was allocated before its reviewed helper launch. **Physical acquisition of either ZIP had not yet been observed by root at this freeze.** The ledger's allocation status must not be restated as a completed download.

Root exclusively owns each pending single original helper-log request and the two allocated original ZIP requests. Failed original requests remain spent; neither a retry nor an alternate original endpoint is authorized. Complete original bytes, derived sections, portable omissions, missing files and retrieval failures retain their distinct recorded states.

## Source recovery and evidence layout

The evidence includes 31 individually matched historical source members and 12 complete contemporary regenerated source members. It does **not** claim recovery of the historical whole archive or equivalence to installed runtime bytecode. Contemporary members are copied only under [native-sources](native-sources/), with their exact original provenance.

There are **469 payload paths before this README and INDEX**: all 421 authenticated draft paths, 47 root launch/frozen rows and the root launch inventory itself. [INDEX.json](INDEX.json) lists all 469 payloads plus this README, with exact Git blob, byte count and SHA256 identities. **INDEX excludes itself expressly** to avoid circular hashing. The final additions map therefore contains 471 paths: payloads, README and INDEX.

The [root launch inventory](root/launches/checkpoint8-root-launch-inventory.json) supplements the [authenticated normalized draft](root/launches/checkpoint8-input-normalized-map.json). The [normalization proof](root/launches/checkpoint8-input-normalization-proof.json) retains the source-map and identity-verification distinctions. Root-supplied prior full readbacks remain labeled as supplied; this document preparation did not re-fetch full plans or original logs.

The two earlier Modern pending17 prose paths remain unchanged. The later contract and README are retained separately as `docs/evidence/phase6-d216-modern-async-originals/final-peer-contract.json` and `README-final-peer.md`. Both immutable maps and the exact relocation policy remain in the normalized draft. Shared blobs at different requested evidence paths have explicit roles; no conflicting path was overwritten.

This evidence branch retains inherited non-document differences and must not be merged as production source. Root separately verifies complete checkpoint-7 parent preservation and the final additive tree before CAS. Creating these documentation blobs does not perform that CAS.

## Remaining work

The frozen plan still requires evidence-backed Modern and Journey corrections, the Ferry candidate's terminal validation, and fresh required checks on an exact combined source followed by the ordinary merge. The later work remains the 12 exact-source native release prerequisites and publisher, immutable alpha.2 JAR, separate schema-3/16-archive pack activation, released-pack native server and Windows install/update/rollback/resync/repair evidence, and truthful final Phase 6 documentation.

No combined qualification, release, pack activation or Phase 6 completion is claimed here. Original actors, authority, clocks, limits and acceptance requirements remain the recorded contract.
