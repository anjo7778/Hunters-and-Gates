# Canonical source 159160a3: original hosted results

**Status: acceptance remains incomplete.** The original canonical workflow finished with nine successful validation jobs and two failed validation jobs. The release job was skipped. This evidence checkpoint preserves both failures; it does not declare Phase 7 complete or replace their original results with later local validation.

## Source and run identity

- Repository: `anjo7778/Hunters-and-Gates`, PR 182.
- Requested head: `ebfe3a72c3ae1c6ea1d69ee0f4fc52e6b3f4e51d`.
- Actual CI merge: `159160a3edd2928cfd28da425a2a2082cf5001e0`.
- Tested tree: `f610952e87e2af6e55ecf41988c20bccd7c112f1`.
- Canonical run: [47101146169](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47101146169), attempt 1, final conclusion `failure`, updated at `2026-12-03T12:27:28Z`.
- Separate compatibility run: [47101146185](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47101146185), `success`.

The final API records are retained in `source/final-run-api.json` and `source/final-jobs-api.json`. The original source API record verifies the exact merge parents and tree. Per-job original metadata and checkout/log evidence remain with each result.

## Original validation matrix

| Original job | Job ID | Hosted conclusion | Verified evidence and limits |
| --- | --- | --- | --- |
| Ordinary build and native tests | 144234939335 | Success | 466 Python tests; 648 JUnit cases; 657 ordinary native cases; 399 Society-absent cases. Original XML inventories have no failures, errors or skips. |
| Rendered client | 144234939951 | Success | Unchanged client and Phase 2 strict verifiers pass; 2,922 checks and 336 declared smoke captures. The archive contains 380 PNGs including additional Phase 2 images. |
| Rendered cities | 144234939972 | Success | Unchanged strict verifier passes; 58 checks, five captures, 15/104 explicit fixture FULL requests; original city-native XML 698/698. |
| City order, seed 3 | 144234940159 | Success | Original independent-world strict verifier passes; 196 explicit FULL requests. Complete original result and six PNGs retained in the original ZIP. |
| City order, seed 23 | 144234939918 | Success | Original independent-world strict verifier passes; 196 explicit FULL requests. Complete original result and six PNGs retained in the original ZIP. |
| City-disabled order control | 144234940122 | Success | Diagnostic completed. It reports unequal actual block hashes/counts between the two ordinary worlds and explicitly sets `city_audit_acceptance=false`; this is not a strict city-world acceptance substitute. |
| Modern order, seed 24 | 144234939881 | Success | Unchanged independent comparator reproduces the hosted result: 226 matching full-height chunks, 22,216,704 block IDs per world, zero differences and all five plan identities equal. |
| Modern order, seed 29 | 144234939900 | Success | Unchanged independent comparator reproduces the hosted result: 238 matching full-height chunks, 23,396,352 block IDs per world, zero differences and all five plan identities equal. |
| Coastal ferry | 144234939948 | Success | Original native result and unchanged strict verifier pass: two paid ferry journeys, nine original PNGs, controlled 24-second integrated-server pause and actual saved-world reopen. |
| Native modern | 144234939917 | **Failure** | Chunk-generation process crash during the isolation batch: `IllegalStateException: Modern generation has no initialized failure boundary`. No final native XML; subsequent optional-profile stages did not run. |
| Normal rendered journeys | 144234939876 | **Failure** | NeoForge early-display startup `FileSystemNotFoundException`, before the fixture. No result JSON, no PNGs, no flight observations. The unchanged strict verifier independently rejects the absent result. |

Compatibility is separate from the eleven validation jobs. Its single server-smoke case passes against the pinned release addon `huntersgates-0.5.0-alpha.5.jar`, SHA256 `922dac72af6c16052c4a89a270d743e6b9c4168fb019317d1550f3ae3768d419`. It verifies the checked-out pack definition and pinned server mix, startup, 15 seconds after ready, save and clean shutdown. It does **not** build or execute the current Phase 7 implementation and does not test client gameplay or reopening.

## Failure boundaries

The complete native-modern crash log, original source-only artifact and read-only source analysis are in `native-modern/`. The initial deliberately exercised first-writer quarantine error is distinct from the later fatal missing-boundary error. The fatal crash happened before the landmark test batch. The source analysis identifies a partial global activation window in the older road-hook fixture, but the original log does not identify which of the two synchronous hook methods was active at the exact worker read. It does not prove that a landmark requested the failing chunk.

`journeys/normal/` retains the complete original startup evidence and independent source/config comparison. The first failure occurs in securejarhandler's `UnionFileSystemProvider.getFileSystem` during NeoForge `SimpleBufferBuilder$Format` initialization. No normal journey, flight availability or landmark gameplay outcome can be inferred from that run. There was no retry while collecting these originals.

A later **local test-only** road-hook correction and its fresh 746/746 native result are retained separately in [phase7-road-hook-isolation-2caf12a7](../phase7-road-hook-isolation-2caf12a7/README.md). Those bytes use a different source tree and local JVM settings. They do not change the hosted failure at 159160a3 or supply an exact-source absence/rendered pass for the correction.

## Rendered and save/rejoin evidence

The client strictly verifies the original report and capture hashes against the tested source. It records actual reopening with world-settings revision 165 preserved, Society-policy revision 2 preserved, the single escrowed original market item returned, and a fresh synthetic appearance texture/shape restored. The forge visual case completes one controlled native strike and retains the original hand item. Its explicit scope is `controlled_native_visual_only`; autonomous walking/production acceptance belongs to the separate native tests.

The city fixture creates one fixed-seed normal-noise world using the actual native creation screen, inspects generated capital and regional blocks, closes the integrated server, and reopens that same save. Native profile, country geometry, frozen terrain decisions, road graph and all five sampled block-ID hashes remain equal. Its full original report also retains physical foundation/terrain observations. The 15 requests count only explicit fixture FULL calls, separately from ordinary spawn and client render-distance loading. This job does not prove independent generation-order equality, operational road connectivity, or vehicle driveability.

`source/root-visual-review.json` records exactly ten original frames directly inspected by root, with their exact source/member hashes and durable paths: three forge phases; bank, phone market, Society market and rejoined market claim; regional skyline, road-status view and rejoined city. Readable UI, forge hand poses and impact particles were observed in those views. The rejoined skyline retained visible supported foreground buildings. The road-status view has detached-looking distant upper slabs; no cause, permanent geometry defect or culling explanation is established. **Human visual acceptance remains `not_claimed`.** No unviewed frame is counted.

The coastal record is a separate seed-70, eight-country ferry fixture. It retains exact paid ticket/vehicle identities, original motion and platform checks, the 24-second pause, preserved native clock/head and same-world reopen. Nine original images were inspected by the responsible agent. The fixture's original observer protection and test funding are explicitly recorded. Its maximum observed completed-tick duration is diagnostic evidence, not a demonstrated CPU/root-cause finding or a general performance guarantee.

## Retention and independent verification

- Complete original outer ZIPs are retained for ordinary, native-modern, cities, compatibility, city orders/control, both modern orders, coastal ferry and normal startup. Their original member hashes and complete losslessly compressed job logs remain alongside them.
- The 62,386,354-byte client outer ZIP remains identified by its original API metadata and SHA256 `bcaf7e2d615505f58799cf28b9dfc03c906be350105be1ff4c740c0111df436b`. To keep this checkpoint bounded, the repository retains all three original nonimage members losslessly in `client/original-nonimage-members.zip`, nine selected original PNG payloads, and the complete 383-member manifest including all 380 original PNG hashes. The other 371 PNG payloads and the original outer ZIP are **not** copied into this repository. `client/retention-scope.json` names every retained and omitted image.
- Before retention, all 398 files in the rendered-client, city and compatibility archives were rechecked against their unchanged original ZIP members after strict verification. All 50 tracked tool files matched the tested tree's bytes and executable modes. Original verifier functions received supported explicit evidence/source arguments; no collector overwrote the downloaded evidence.
- Original receipts intentionally preserve their original `/tmp` paths as provenance. This README, retention mapping and final repository manifest identify durable copies. Derived ZIPs/gzip files are labelled; they are never called original outer artifacts.
- Earlier fd144 failures and diagnostic non-reproductions remain in their previous evidence directories. This checkpoint does not modify or erase them.

All collection and verification here is read-only with respect to implementation, CI runs and canonical refs. Only the isolated docs evidence branch is checkpointed.
