# Current PR206 CORE qualification originals

This bundle preserves the successful CORE job for the executed PR merge `cb7bf5cd543d3da0e149a0a61858338d87b807ba`, whose tree `3433c7a1faa079f1da73576db6866569741b94b0` equals PR206 head `2be1a446c9cba652d411e6a87cf6c07633cb7bcd`. The merge parents are `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` and `2be1a446c9cba652d411e6a87cf6c07633cb7bcd`. Run `47274969211`, job `144846976477`, artifact `15814681599`.

The CORE leaf passed. This is not whole-PR acceptance: the current Windows initial-boss guard and native-modern tournament/landmark failures remain explicit separate required-leaf failures. It is not publication, pack activation, a human playtest or qualification of a later source.

## Unchanged originals

[original.zip](original.zip) is the actual 3,027,108-byte Actions archive, SHA256 `043d122c3c4f10c44bd651d78413d8ee6a84df1d283fbf8c68a354dd213cc48f`, Git blob `9c98ea295df31dcca44423bc3c40105b8aa4e0c7`. Every one of its 262 members was read and CRC-verified; [archive-manifest.json](archive-manifest.json) records all exact member sizes and hashes. Total uncompressed contents are 25,491,667 bytes.

The complete original source manifests, unit XMLs and native inventory/ledger/escrow bytes remain inside that unchanged archive. Selected original XMLs, receipts, family evidence and the already-scrubbed dedicated NPC log are also copied byte-for-byte under `originals/`. Derived summaries and the local replay report have separate names and do not replace original receipts.

## XML and unchanged strict replay

All 236 XML files were parsed. Every failure/error/skipped node and every declared suite counter is clean, and present suite test totals match their testcase records.

| Original profile | Testcase records | Outcome |
| --- | ---: | --- |
| Unit tests | 951 | pass |
| Full native integration | 1,011 | pass |
| Society-absent integration | 595 | pass |
| Genuine player God acquisition | 1 | pass |
| Genuine NPC-first Aegis acquisition | 1 | pass |
| Total | 2,559 | no failure/error/skip |

Both acquisition inputs were reconstructed only by copying the original archived files to the layouts expected by the unchanged strict Python verifiers. Their `verify_run(directory, None)` calls passed. The exact verifier blobs are God `405dbc355ed605e84317968eeff733f3a09c7e4b` and NPC `fe7cf6a43dd9e29648e745dc4b0d015e19034b1c`; the reader checks that those bytes equal the executed source.

[Strict replay and source review](strict-and-source-review.json) independently hashes every original declared source entry against read-only Git objects: 2,925 for God and 2,926 for NPC. It recomputes Git blob identities and SHA256 bytes, and confirms the actual merge tree and ordered parents. Original hosted receipts record `workspace_bytes_verified: true` and 3,155 compiled-manifest entries per acquisition. The artifacts do not upload those `.class` bytes, so local replay correctly records `workspace_bytes_verified: false`. No independent recompilation or compiled-byte revalidation is claimed.

The included [audit reader](audit_native_receipts.py) is read-only. To reproduce it, extract the original ZIP into a new owned directory, place the two exact canonical verifiers in an adjacent `tools/` directory, and pass `--originals`, `--git-repo`, `--commit cb7bf5cd543d3da0e149a0a61858338d87b807ba` and `--output`. Its later verdict comparison handles the actual God/NPC result fields separately and expressly preserves the local/hosted compiled-byte distinction. It changes no strict verifier.

## Actual acquisition and custody observations

The player fixture completed in 998 native ticks with 49 player attacks and 36 native damage hits. The original native boss began at its full 5,683.43994140625 health. Both exceptional crystal and treasure outcomes were `NONE`; no RNG forcing is claimed. The original receipt discloses the controlled invulnerable entrant and pre-provisioned prerequisite weapon, and proves actual inventory and production-ledger reload plus negative original-event redelivery.

The NPC fixture completed in 2,937 native ticks, with original core pickup at tick2,620, 109 NPC attacks, 100 native damage hits and 120 actual player altar strikes. The original boss health was 5,672.7998046875. Original native actor/custody identities are preserved in the [NPC evidence](originals/npc-aegis-acquisition/evidence.json):

| Identity | Original UUID |
| --- | --- |
| Native player participant and final owner | `b1b33982-cd5d-453f-b160-d95230682ec5` |
| NPC profile and discovery finder | `9e19ac65-a361-4c98-b808-a96d7f44ac5b` |
| Original native raid body | `206fb455-2a7c-444a-af0d-014f6f2b656f` |
| Original core drop | `bf5ad052-f237-49f8-9686-983a070b3b40` |
| Final unique identity | `99535ac7-afba-4c38-938b-3247d0c9ecae` |

The receipt includes actual native return, an injured return requiring six controlled native recovery cycles (cycle1 to7), original frame custody throughout recovery, actual payment20, original core/frame consumption, first NPC ownership/ward, resale, final owner/revision4 and exact ledger/inventory/escrow reload. Overall controlled native cycles advance1 to24; `seven_elapsed_gameplay_days` remains false. Prerequisite stock and entrant/helper survival controls remain disclosed. There were 447 exact helper survival interventions involving native `inWall` and `mob` damage types.

The funded/restored original escrow files are 968,580/968,870 compressed bytes and contain 2,819 native profiles each. Original accounted NBT is 36,851,992/36,854,886 bytes, within the unchanged64MiB budget and8MiB file limit. These are independently read by the unchanged strict verifier, not manufactured replacement state.

## Coverage boundaries

All four melee/altar unavailability and recovery counters are zero. This run therefore exercises neither retry branch. No failure-only phase0 terminal query snapshot was emitted; the actual native-exit versus null/dimension fallback query selection is not recorded here.

The original dedicated NPC log contains exactly one `HG_TEST_NATIVE_KEEPALIVE_REPLIES handled=1 source=actual_successful_outbound_packets` row. It establishes one reported native reply-handler call from an actual successful outbound challenge, not an independent read of the native pending-ID fields. Native observer identity, geometry, ownership, deadlines and custody remain governed by the unchanged source assertions.

[Source and custody summary](source-and-custody-summary.json) keeps those measured facts and limitations machine-readable. No local JVM, Gradle, Minecraft or javap was run, and no source, index, ref, clock or bound was changed during this evidence review.
