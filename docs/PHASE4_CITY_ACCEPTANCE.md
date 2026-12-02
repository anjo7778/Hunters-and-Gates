# Phase 4.1 city acceptance record

**Status: Phase 4.1 development acceptance complete at
`a2b989f82ea0d0be497743e4dfc4dc4d6af3fe64`.** The corrected shutdown implementation
passed every original native, rendered and compatibility gate on the branch head
and its identical-tree PR checkout. All six original city archives were downloaded,
their archive digests verified, and their exact-source validators rerun successfully.
The two earlier shutdown failures remain recorded below. No required seed, request
manifest, block comparison, watchdog deadline or representative threshold changed.

This record concerns optional development, not pack activation or a city release.
The active `0.5.0-alpha.3` civic UI pack remains unchanged. Earlier failures remain
tied to their own sources in
[PHASE4_CITY_VERIFICATION.md](PHASE4_CITY_VERIFICATION.md) and
[CITY_TERRAIN_POLICY.md](CITY_TERRAIN_POLICY.md).

The implementation is described in
[CITY_GENERATION_POLICY.md](CITY_GENERATION_POLICY.md): new opt-in worlds use
schema 3 and `canonical_native_city_v1`, while the saved terrain survey remains
`sampled_native_grade_v1`. The reviewed runtime is Minecraft `1.21.1`, NeoForge
`21.1.259`, Java 21 and Lost Cities `1.21-8.4.8`, with the other dependencies and
overrides verified from the tested repository's lock file.

## Historical shutdown failures and their correction

Final documentation head `6f3c795f30bffc667a3f2e74a4423186fe95a596` and PR merge
`8c4bfb2363bc0e649e1b42e33d07f65e4b7e7e9b` have identical tree
`e515d0b4db6e2e5741a7d20f0bf4bf4c8f5bb9b3`. Their implementation and production
JAR are unchanged from the earlier passing source. The [head run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46730902688)
and [PR run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46730920446)
retained the following failures:

| Gate | Failure | Original artifact / archive SHA-256 |
| --- | --- | --- |
| PR seed 3 | Watchdog during forward-world save/close after all 98 requests; native cache-cleanup lock inversion | `15533209133` / `b373e189e9347db64bf5bb34de155962f665894648e44942d7566dc91ef37dc2` |
| Head seed 9 | Watchdog during initial save/close, before rejoin; native unload queue did not yield | `15531624811` / `46be7a179903ab783430b0779de02e3bc0c8f6e427c295e2bc6a258f75c8dbbe` |
| PR seed 9 | Same failing step and native unload-loop signature | `15534001399` / `1d6dd63fdb84e39c048c216f22be36e68a7693f34bccc16952b193fe279ce0b7` |

The seed-3 dump proves a two-lock cycle: the server holds `City.class` while
clearing a cache entry whose native generation thread holds a reservation and
waits for `City.class`. The complete original Lost Cities stopping callback,
including `Config.reset`, is therefore deferred for the actual schema-3 server
until native `stopServer` returns successfully after drain, save and level close.
`ServerStopped` alone cannot prove success because it also fires from `finally`
after an exception; it only discards an unexecuted callback. Startup, legacy and
no-plan timing stay native.

The seed-9 dumps show a RUNNABLE server inside native `scheduleUnload` /
`processUnloads`, with idle world-generation workers. Native source permits a
completed save future with remaining generation references to immediately
requeue indefinitely under shutdown's always-true budget, starving queued
reference-release callbacks. The exact holder was not captured, so that
mechanism is source-supported rather than observed object state. The correction
bounds each unload pass only while this addon's city session is draining,
retaining native callbacks and claims. After all native unload iterators return,
a bounded native chunk-main poll at `waitUntilNextTick` entry gives queued work
progress even when the native one-millisecond deadline already expired.
Deterministic native regressions exercise both real cache reservations and real
native holder/unload queues, including that expired-deadline boundary.

Head seeds 3 and 23, PR seed 23, ordinary rendered clients, build and compatibility
passed at that source; they did not waive the failed shutdown gates. The current
ledger below records a complete subsequent pass with the cleanup/unload correction.
The historical `f850` ledger retains its original source attribution.

## Current exact-source evidence ledger — a2b989f

| Record | Value |
| --- | --- |
| Tested branch-head source | `a2b989f82ea0d0be497743e4dfc4dc4d6af3fe64` |
| Tested PR merge checkout | `5f300a96330d21af8e595a697c87c11575ddd065` |
| Identical source tree, confirmed from Git objects/API | `e237a56f17df5f16c4f9133f63f5139333cc422e` |
| Preserved main base, including planned Phase 3.16 | `06992436e4b04f0c408305a327cda231580cce40` |
| Branch-head workflow | [46737612427](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737612427), push, passed |
| PR workflow | [46737626510](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626510), pull-request merge checkout, passed |
| Active-pack compatibility workflow | [46737626589](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626589), passed |
| Successful workflow completion, UTC | Head: `2026-12-01T20:36:41Z`; PR: `2026-12-01T20:37:00Z`; compatibility: `2026-12-01T20:28:18Z` |
| Python / existing asset-license records | 227 tests passed / 38 records verified in the branch-head build log |
| Java unit tests | 203 passed; zero failures, errors or skips in retained XML |
| Native integration with Lost Cities | 397 passed in each `rendered-cities` artifact; zero failures, errors or skips |
| Native integration without Lost Cities | 366 passed; zero failures, errors or skips |
| Native integration without optional Society | 242 passed; zero failures, errors or skips |
| Ordinary rendered-client regression | 2,257 checks and 287 screenshots; downloaded evidence passes the exact-source validator |
| Production packaging | Verified JAR checksum; no client/game-test or watchdog classes packaged |
| Acceptance decision | Original Phase 4.1 gates, including the reopened shutdown gates, passed within the explicit scope below |

The artifacts below retain separate head and PR stamps. Every downloaded archive
matched the recorded GitHub **archive** SHA-256. The city validators independently
accepted all six directories; neither a success label nor a diagnostic summary
was substituted for the original JSON, PNGs, native XML and scrubbed logs.

| Required evidence | Workflow | Artifact ID | Archive SHA-256 |
| --- | --- | --- | --- |
| Seed 9, head | `46737612427` | `15536099251` | `d2dc4099f224808fa6b147eb8da096d99bba803546618a20078c43f7e52ff772` |
| Seed 3, head | `46737612427` | `15535669886` | `34240ac6c0cc846e516582438c7ec1dd4ac190a0c910cd33d40daa474a3f57ee` |
| Seed 23, head | `46737612427` | `15536729376` | `8c7b604aaa7def6d240556b7867edf1394423ddbe06f2401a3f23ae38eb0f769` |
| Seed 9, PR | `46737626510` | `15537880024` | `5aba6480648b3547bfda1f2f74b7d765a2583daed4344d5d47608f83cc08530a` |
| Seed 3, PR | `46737626510` | `15537341382` | `6336ee8d28f4518d9416050bcaff79f0cd7b9570f375628f54b41ed37400d102` |
| Seed 23, PR | `46737626510` | `15535344973` | `ebe39f10a7e59b4f0a7c62213d227224a100c15f247dea3ed14a6863dde61bed` |
| Unit/native/optional absence | `46737612427` | `15536458367` | `645404511e6245c6618dc153f4e6b3935c01e29fc4eaf89412f6c519752c3cfc` |
| Ordinary rendered client | `46737612427` | `15536513823` | `3cd94e1a71c0901963d71d28744aca0e457e2ce75394fe753581d28b368319b5` |
| First-party addon | `46737612427` | `15536508250` | `881d6830d5e73fec61310b9f4138d5b2ff20709a790558ecee90d90ead8bb9df` |
| Active-pack compatibility | `46737626589` | `15534134921` | `01966adc96fbbf1b76fd54ef6be5c2aeaa6c6fc457c7fe103f4d897355966c61` |

The current development JAR is `huntersgates-0.5.0-alpha.3.jar`, **2,157,538 bytes**,
SHA-256 `6385dcff02ab44db7cb8cc2d681c971fe2e9b38564fd9d120acd3572489d074f`.
Its inherited version/tag labels in build metadata do not publish or activate a
release. Compatibility separately booted, ticked, saved and stopped the existing
eight-mod pinned pack; it is not evidence that the development JAR was installed.

Both seed-9 native XML files explicitly contain all five new passing regressions:

- `nativeStoppingWaitsForSuccessfulDrainWithoutClearingAnActiveCache`
- `nativeStartupAndLegacyStoppingKeepTheirOriginalTiming`
- `stoppedFinallyWithoutSuccessfulDrainCannotClearLiveNativeState`
- `nativeUnloadYieldsUntilAnExpiredServerWaitReleasesItsClaim`
- `unloadBudgetsPreserveUnownedLifecycleScopeAndNativeFalse`

These exercise real native cache reservations and holder/unload queues, including
the transformed base-server wait with its deadline already expired. All six city
logs contain two normal all-dimension save completions, and no city archive
contains a watchdog timeout artifact. Every independent-order world records its
own plan removed after close. Earlier failed artifacts remain failed.

The compact [machine-readable ledger](evidence/phase4-city-a2b989f.json) preserves
the source/run/artifact identities, computed results and qualification details.
The original archives remain authoritative. This documentation commit does not
relabel their source stamps or claim that later commits have already run.

## Historical exact-source evidence ledger — f850

| Record | Value |
| --- | --- |
| Branch-head source | `f850c51b658d1b273120e8f1888d1b00a6d98e7c` |
| PR merge source | `ad082056858b78d59610feabfdce6b854123ae32` |
| Identical source tree, confirmed from Git objects/API | `912d70090065c9aad7ff01c8bd0e59a21ac8fe00` |
| Preserved main/civic UI base | `1ce7d0d220d2f7df706c17c4066d3a560fb7e091` |
| Branch-head workflow | [46725561391](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46725561391), push |
| PR workflow | [46725573435](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46725573435), pull-request merge checkout |
| Compatibility workflow | [46725573319](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46725573319), passed |
| Successful workflow completion, UTC | Head: `2026-12-01T19:33:35Z`; PR: `2026-12-01T19:32:45Z`; each original JSON also retains its exact `recorded_at` |
| Python / existing asset-license records | 227 tests passed / 38 records verified in the branch-head build log |
| Java unit tests | 203 passed; zero failed or skipped |
| Native integration without Lost Cities | 366 passed; zero failed or skipped |
| Native integration with Lost Cities | 392 passed in each `rendered-cities` job; zero failed, errored or skipped |
| Native integration without optional Society | 242 passed in the hosted build, independently corroborated locally; zero failed or skipped |
| Ordinary rendered-client regression | 2,257 checks and 287 screenshots passed its validator |
| Production JAR isolation | No client-test diagnostics or test classes in the production JAR |
| Acceptance decision | Phase 4.1 gates passed within the explicit scope and limits below; later transportation and pack release gates remain separate |

The six branch-head artifact names use the complete suffix
`f850c51b658d1b273120e8f1888d1b00a6d98e7c`. The table names their prefix, ID and
**archive** digest; each artifact was retrieved from workflow `46725561391`.

| Required evidence / artifact-name prefix | Artifact ID | Archive SHA-256 |
| --- | --- | --- |
| Seed 9 / `huntersgates-rendered-cities-` | `15528228639` | `b583d6c9d129c8c775a8ae1752a1989b69cfe69570558a3605c2344a88a8032c` |
| Seed 3 / `huntersgates-city-order-3-` | `15532070229` | `561f4643bfd7c4393e75bb2d37f878c9c74f8af644384653f1a6b912a15f8c13` |
| Seed 23 / `huntersgates-city-order-23-` | `15530128147` | `9e25f884ccc32065081cf1729d082f65082378e423111653882fe44f04f74b64` |
| Unit/native/optional absence / `huntersgates-test-results-` | `15528612806` | `c77e09d1ef789027e3c8b2feaa612deb4bb89fb42dc5ea444b00e9b440d250a3` |
| Ordinary client / `huntersgates-rendered-client-` | `15530906680` | `e03a44e755ca6df1f2e77bacb13639c4366fc57ad238801f9518a848eaaef14e` |
| First-party addon / `huntersgates-` | `15529172697` | `d532ce53e56ca0634c38c2590da6badce1fb7b5dfa9c1f3927e9f58aec2db580` |

The JAR inside its archive is `huntersgates-0.5.0-alpha.3.jar`, **2,152,259 bytes**,
SHA-256 `f1683061c0ff4bd6527ed671124d68d85d168f9f45e3e722b3e9d1de3e0b1a0b`.
Its inherited version label does not make this development build a replacement
for the separately activated civic UI release.

The independently verified PR city artifacts use suffix
`ad082056858b78d59610feabfdce6b854123ae32` in workflow `46725573435`:

| Same city artifact prefix as above | PR artifact ID | Archive SHA-256 |
| --- | --- | --- |
| Seed 9 | `15530706661` | `3dfea453331a96626e027a1a47b0b1ba9e2993fbb88e59033e805701f2b90cf7` |
| Seed 3 | `15533020217` | `e768ee8c757092d3ecf403d696a0ed70a9faf718d45f69b183e47ebc4339d167` |
| Seed 23 | `15532240329` | `90a3c576bb99fd5e5b05725950fe2aafbab7e6dc80b078cb4dc80b5c4e307cab` |

Branch and PR source stamps remain distinct even though their trees are identical.
Original JSON, native XML, calibration, PNGs and scrubbed logs were inspected from
these archives. A later documentation-only commit does not change this tested
implementation source; its own CI is separate evidence. Diagnostic summaries and
the city-disabled order control were not substituted for city acceptance.

## Current requirement matrix

All rows below passed their implemented checks at the current `a2b989f` source
and its identical-tree PR checkout; the preceding `f850` section is historical.

| Requirement | Implemented evidence mechanism | Observed acceptance |
| --- | --- | --- |
| Country identity, occupancy and placement | Full-chunk bounds; saved identities; bounded native sampling, admission and nearby relocation | Native sampling/calibration passed; seed 9 relocated its capital from `(1,-7)` to `(-95,89)`, retained the regional site, and kept the outside probe non-city |
| Modern native buildings and local streets | Owned profile, native parts/palettes, disabled decay and unintended extra routes/cities | Real capital/regional samples and all required PNGs passed unchanged representative checks; original images show native buildings, streets, parks and varied heights |
| Foundations over caves or fluids | Original CARVERS anchor positions, native bottom planes, downward preflight and stone-brick filling | Native cave/fluid/pad/void regressions passed; every selected constructed footprint passed its final floor-to-anchor scan, including actual preexisting water |
| Slopes and neighboring terrain | Actual native slope-part output; complete protected footprint and one-chunk rim | Grade 71/77 examples, cut/raise, water, clearance and join metrics retained below; no universal flatness or outside-rim smoothing claim |
| Native structure conflicts | Centered SINGLE correction; immutable whole-footprint oracle; actual configured avoidance list | Native village/multi/mansion/outpost rules passed; seed 23 independently reconstructed 11 adjacent and 4 direct village exclusions without foundation ownership |
| Independent generation orders | Canonical native FEATURES writers with held publication | Both seeds passed 98 complete comparisons and exactly 196 explicit FULL requests per pair, with opposite actual regional discovery/request order; PR corroborated both |
| Save/rejoin and legacy isolation | Saved policy/domain identity; no rejoin resurvey; schema-1/2 policy preservation | Seed 9 preserved all five sampled hashes and both domains, rescanned four existing city results, and saved/closed normally; legacy/corruption regressions passed |
| Failure and shutdown behavior | Scoped failure propagation, retained in-flight claims and persistent quarantine | Native lifecycle/failure/quarantine regressions passed, including first-writer CARVERS rejoin refusal; all rendered worlds closed with saved dimensions |
| Optional runtime and pack boundaries | Exact-version adapter, default-off choice, new-world-only authorization | 397 city-enabled, 366 city-absent and 242 Society-absent native tests passed; ordinary client/compatibility passed and production JAR excludes diagnostics |

Representative native test names, grouped by purpose:

- Sampling and placement: `nativePairedHeightsAreRepeatableWithoutChunkRequests`,
  `liveFactoryAndUnknownSubclassNeverInventSupportedGeneration`,
  `recordsFixedSeedTerrainCalibrationWithoutGeneratingWorldChunks`,
  `compressedSurveyRetainsMovedReadyAndRejectedSitesWithoutResampling`.
- Original-ground support: `cavityAndFloodedUndersidesGainSupportWithoutFillingTheBasement`,
  `nativePadsAndIncomingFeatureRocksCannotMasqueradeAsOriginalTerrain`,
  `missingAnchorFailsBeforeAnyIsolatedPadCanBeWritten`,
  `actualSlopedStreetPlanesAndTheirAnchorsStayProtected`,
  `buildHeightAndBlockEntitiesBoundTheSupportPrimitive`.
- Structure rules: `singleChunkUsesCenteredReferencesOnlyForSurveyedWorlds`,
  `wholeNativeFootprintWaitsForCompleteFactsAndSurvivesCompressedReload`,
  `configuredMansionAndOutpostUseActualListAndRejectChangedConfiguration`,
  `configuredStructureAdjacencyAndFlatteningKeepNativeRules`.
- Lifecycle and failures: `outsideApproachOrdersBothDomainsHoldsPublicationAndDrainsOrCancelsSafely`,
  `caughtNativeConstructionFailureCannotCompleteFeatures`,
  `nestedSelectorsCannotSwallowOrReplaceTheFirstOwnedConstructionFailure`,
  `firstWriterStillAtCarversIsBlockedAfterCompressedRejoin`,
  `malformedAndFutureQuarantineRemainExactAndCannotBeCleared`.
- Legacy and activation: `loadingLegacyWorldsNeverSelectsTheNewGenerationPolicy`,
  `legacyOutsideAndNestedInvocationsCannotAcquireFoundationOwnership`,
  `existingWorldRejectsBindingWithoutChangingNativeOrCountryState`,
  `creationReadinessAndCancellationNeverChangeNativeSelections`.

These named regressions passed in the retained city-enabled native XML. Static
presence of a test or diagnostic class was not used as acceptance evidence.

## Unchanged rendered acceptance gates

| Fixture | Successful branch-head job | Successful PR job |
| --- | --- | --- |
| Seed 9 save/rejoin | [142965658427](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737612427/job/142965658427) | [142965709903](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626510/job/142965709903) |
| Seed 3 independent worlds | [142965658277](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737612427/job/142965658277) | [142965709955](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626510/job/142965709955) |
| Seed 23 independent worlds | [142965658656](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737612427/job/142965658656) | [142965709456](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626510/job/142965709456) |

### Seed 9: actual creation, generation, save and rejoin

The smoke creates a normal-noise world with one 1,024-block country and one
regional site. The fixed seed is 9. It must retain the actual creation-UI choice,
naturally admitted capital/regional sites, building and clear paved-street
representatives, the outside-footprint check, and all four original screenshots.
No test geometry is placed to manufacture those examples.

The fixture must save and close the real integrated server, reopen the same world,
and preserve its native profile, country geometry, terrain decisions, generation
policy and existing sampled block hashes. Rejoin must not resurvey terrain. The
four already-existing city FULL rereads also repeat the floor-to-anchor support
proof; the outside reread does not acquire city support. Physical auditing adds
no FULL request or ticket.

Both runs completed **51 checks, four screenshots and 15 explicit FULL requests**,
within the unchanged 104-request bound. Nine city candidate requests were reused
by the physical recorder; the other six were the outside sample and five saved
world rereads. Capital building/street chunks were `(-7,4)` / `(-6,5)`; regional
building/street chunks were `(-24,-20)` / `(-23,-21)`; the outside chunk was `(3,14)`.
The building samples retained 4,112 / 4,106 manufactured blocks and 396 / 412 glass
blocks. Street samples retained 224 / 148 clear paved columns and 14 / 1 through
paved lines, respectively, under the original three-block-clearance predicate.

The actual capital relocation used candidate 7 and 24 sampled coordinates; the
regional site remained at `(-357,-327)` with nine sampled coordinates. Rejoin
preserved all five sampled hashes, the native profile and saved geometry,
terrain and generation-policy fingerprints, with **no resurvey**. Both complete
structure domains remained saved. The four city rereads checked **1,022 supported
columns and 2,398 support blocks**, with zero failures. Both logs show two normal
all-dimension save completions and final server closure. Neither run produced a
watchdog timeout artifact.

### Seeds 3 and 23: genuinely independent world pairs

Each audit uses one 8,192-block country with eight logical regional sites and
selects the lowest two naturally admitted regional IDs. The required seeds remain
3 and 23. Each world requests the same fixed two seven-by-seven regional manifests:
98 explicit FULL requests per world, 196 per pair. The reverse world reverses
every request, and native events must independently show reversed regional
discovery. The player stays away until generation and scans finish. Targets must
be cold; worlds, save folders and native provider identities must be distinct.

All 98 complete build-height block-registry-ID hashes, block-count maps and native
metadata must agree. Mutable block-state properties are outside that existing
hash definition. Physical building/street representatives, exact request counts,
native event coverage, six bound screenshots, ticket release and old-world
cleanup remain required. No removed chunk, substituted seed, reordered test
request list or approximate comparison may turn a failed pair into acceptance.

The physical audit adds complete selected protected domains, including merged
peers, and their one-chunk writer rim. It does not enlarge the fixed 98-chunk FULL
request manifest. Production prerequisite generation is separate work and is
reported by coordinator counters.

Seed 3 selected regional IDs **5 and 7**; seed 23 selected **4 and 5**. In every
pair, the original 98 requests were reversed exactly, and actual native events
independently showed the corresponding reverse regional discovery. Every pair
passed all **98** full-height hashes, block-count maps and native metadata checks
with **196** explicit FULL requests. Every scanned chunk retained the exact
original native metadata object through readback, with unchanged captured fields
and zero event/recorder errors.

For each seed, the two head worlds and two PR worlds also had identical complete
98-chunk dictionaries and identical physical-output reports. Seed 3 completed
domains with 81 / 90 original FEATURES operations and 625 / 650 CARVERS terrain
prerequisites. Seed 23 completed two domains of 81 writers and 625 prerequisites
each. Failed domains and final fixture-retention tickets were zero. Coordinator
snapshots are earlier observations: seed 3's head forward snapshot records five
held FEATURES futures and five owned tickets after both selected writer batches
completed; the PR forward snapshot records eight of each. Both reverse snapshots
record zero, as do all seed-23 snapshots. Later normal save/close and plan removal
passed; this record does not relabel the earlier nonzero snapshots as zero.
The prerequisite and coordinator counts are separate from the explicit FULL
request manifest.

The seed-3 representatives were city 5 building `(0,-165)` / street `(4,-165)`
and city 7 building `(-172,-10)` / street `(-166,-10)`. Seed 23 used city 4 building
`(-176,166)` / street `(-172,166)` and city 5 building `(-3,-169)` / street `(0,-165)`.
Each world has its original creation and two regional PNGs. All 16 original
branch-head city screenshots and 11 PR world screenshots were additionally viewed.
They show modern native buildings, intact facades, streets, parks and surrounding
terrain. Distant client rendering differs between captures: seed 3's
`forward_regional_2.png` omits a distant brown tower visible in the reverse view;
seed 23's far tower also has different visible extents. Seed 9 shows an additional
far-right building after rejoin while its central buildings remain consistent.
These image differences do not themselves prove differing server blocks; the
complete seed-3/23 block/support comparisons pass. The images are not
pixel-identical, do not expose every underside, and do not establish human visual
approval.

## Original-anchor and physical-output evidence

`CityFoundations.prepare` captures dry, full, sturdy anchor **positions** from
actual CARVERS chunks before the first FEATURES operation in a generation domain.
All protected masks are captured before any writer runs and retain no chunk or
world references. Native cellar bottom heights come from the original getter
call; slope planes come from the actual selected and rotated native part.

A later solid pad, rock or log cannot masquerade as original terrain. Support
preserves such solids and fills intervening non-bearing gaps until a surviving
original anchor is reached. Natural cave roofs can be anchors; a continuous
bedrock connection is not required. Floors and intended cellar space above them
remain intact. Missing anchors and non-bearing block entities reject the complete
preflight before support writes begin.

For each protected chunk, `physical_city_output` must retain all 256 native floor
and original anchor heights, with matching absence masks, valid build bounds and
correct support counts. The anchor's registry identity is captured at native
construction completion; this is distinct from its older CARVERS position
provenance. The final scan checks the actual floor, every intervening support
block and that retained anchor identity after all selected writer batches finish.
Later native, natural or structure writes cannot be hidden by the initial fill's
success. Rejoin repeats that predicate using plain retained metadata and the
existing FULL results.

The independent Python validator reconstructs protected and rim coordinates from
validated saved geography/admission, checks all column masks and ranges, and
recomputes support totals and grade accounting. The in-game predicate establishes
the block-shape/fluid checks; Python does not load a Minecraft world. Executable
negative controls share the final/rejoin predicate and reject hidden air/fluid
gaps, removed floors, changed anchors and invalid bounds.

### Reading the terrain and rim metrics

The baseline is actual pre-FEATURES CARVERS terrain, not the nine sampled survey
heights. Final surface metrics use the highest dry full sturdy block excluding
leaves/logs and report fluid above it. Within a building chunk, the highest solid
surface can be its roof. `maximum_raise` there is therefore not a landscaping fill
volume. An aggregate city-floor/exterior step can compare a building's lowest
cellar floor with exterior ground; it is not automatically an above-ground cliff.
Street-floor ranges and street-to-street joins are reported separately.

The record retains actual grade, clearance, cut/raise, rim and water measurements.
Parks, stairs, structures and city boundaries do not share one universal flatness
threshold. These observations do not establish a connected road graph or vehicle
driveability. The following values are **per generated world**, not sums across
the repeated head/PR or forward/reverse runs. Seeds 3 and 23 have identical complete
physical-output reports across all four worlds per seed. Seed 9's scalar support/edge totals agree,
but its head and PR physical reports differ at one unprotected rim surface cell:
chunk `(-23,-17)`, flattened Z/X index `243`, is height `68` in head and `67` in PR;
that chunk's raised-column count is `9` versus `8`. All other physical fields and
the five required saved/rejoined sample hashes agree. Seed 9 proves same-world
persistence and support, not complete cross-run terrain identity.

| Physical support metric | Seed 9 | Seed 3 | Seed 23 |
| --- | --- | --- | --- |
| Protected chunks / additional rim chunks | 170 / 80 | 105 / 66 | 98 / 64 |
| Building / street / native-excluded chunks | 50 / 120 / 0 | 53 / 52 / 0 | 53 / 30 / 15 |
| Supported columns checked | 43,411 | 26,579 | 21,143 |
| Actual support blocks checked | 119,535 | 50,540 | 62,620 |
| Failed support columns | 0 | 0 | 0 |
| New stone-brick foundation blocks | 7,552 | 2,231 | 6,649 |
| Fluid blocks replaced by foundation support | 659 | 515 | 109 |
| Maximum recorded original-anchor gap | 38 | 18 | 64 |
| Original CARVERS wet surface columns: protected / rim | 162 / 121 | 477 / 861 | 16 / 90 |
| Final wet surface columns: protected / rim | 152 / 55 | 126 / 691 | 122 / 75 |
| Capture errors / duplicates / additional helper FULL requests / additional helper tickets | 0 / 0 / 0 / 0 | 0 / 0 / 0 / 0 | 0 / 0 / 0 / 0 |

All selected writer batches completed before final scans. Every protected native
selection and foundation completion was captured, the full one-chunk rim was
covered, and the recorder released its chunk/world references. Native-excluded
chunks have no foundation ownership and no invented floor/anchor planes.

| Grade and edge observation | Seed 9 | Seed 3 | Seed 23 |
| --- | --- | --- | --- |
| Native building/street grade values | 71, 77 | 71, 77 | 71 |
| City boundary columns compared | 1,152 | 928 | 768 |
| Maximum city-floor/exterior-surface difference | 18 | 28 | 17 |
| Exterior fluid at or above city floor | 0 | 0 | 0 |
| Street chunk-join pairs compared | 2,521 | 896 | 320 |
| Maximum street chunk-join step | 6 | 6 | 0 |
| Street chunk-join steps over one block | 272 | 32 | 0 |
| Maximum surface cut / rise inside protected footprint | 36 / 54 | 26 / 48 | 21 / 106 |
| Maximum surface cut / rise in the rim | 17 / 22 | 5 / 35 | 7 / 27 |

The original height arrays, final height arrays, all 256 floor/anchor positions,
retained anchor registry IDs and per-chunk counters remain in `result.json`.
Neither the roof-inclusive rise of 106 nor the cellar-inclusive boundary
differences are silently reclassified as landscaping fill or surface cliffs.

### Actual native structure exclusion

Seed 23's captured 3x3 reference rows were available, untruncated and mutually
consistent across all four worlds; their union covered all 162 writer chunks.
An independent reconstruction of whole-footprint and margin rules produced
**83 NONE, 11 ADJACENT and 4 DIRECT** decisions, matching every final city and
direct-avoidance field. The exclusions reference a native
`minecraft:village_taiga` start at chunk `(7,-163)`, all affecting selected city 5:

- The 2x2 footprint `x=2..3, z=-168..-167`: four adjacent exclusions.
- The 3x3 footprint `x=1..3, z=-166..-164`: six adjacent and three direct
  exclusions, with the direct column at `x=3`.
- Single chunks `(2,-163)` and `(3,-163)`: adjacent and direct respectively.

Trial-chamber references also occurred and correctly remained non-excluding under
the configured policy. The formerly unstable `(1,-167)` remained a native street,
at grade 71 with no direct avoidance, and retained its original object/fields
through readback. Configured mansion/outpost behavior is additionally covered by
the transformed native regressions; this record does not claim a physically
generated mansion/outpost showcase in these rendered seeds.

## Coast and river contract

The placement policy handles sampled open water conservatively: all nine sampled
ocean-floor and surface heights must agree. A sampled wet candidate is rejected
or moved to the first valid nearby candidate; no unsuitable fallback is admitted.
If all bounded candidates fail, the site remains in country records with physical
city generation off. The policy does not promise an admitted coastal or river city,
or a broader search for every suitable location in a country.

The nine-point screen can miss narrow unsampled water or underground cavities.
Actual native construction then uses the original-anchor support contract, with
real-block fluid/cavity regressions and final physical scans checking its output.
Native neighboring-terrain changes and water at the rim are measured explicitly.
This is the implemented contract for Phase 4.1; bridge/tunnel routing and road
crossings remain later transportation work.

Final wet-surface counts are not called a coastline or river: native park fountains
can produce them. Here the original CARVERS scans independently establish actual
preexisting water inside admitted footprints. For example, seed 9 street chunk
`(-9,5)` has **84 original wet columns**, **50 fluid blocks replaced** and **118
new foundation blocks**, followed by passing final support verification. This is
real unsampled-water construction evidence; the fixture placed no geometry to
create it. It does not identify the water as a river/coast or promise an admitted
waterfront showcase. Conservative sampled-water rejection, real native fluid/cave
regressions and these final physical scans jointly close the implemented contract
without changing either required independent-order seed.

## Current closure decision

Earlier seed-23 metadata/order mismatches and rendered shutdown failures remain
failed evidence for their historical sources. The policy resolves the observed
generation blockers through canonical production writer ordering, complete saved
structure-reference facts, original-terrain foundation anchoring, construction
protection, failure propagation beyond the native exception catch, and persistent
first-writer quarantine. The corrected full native cleanup timing and bounded
unload/main-executor progress close the two later shutdown blockers. All unchanged
strict seed-3/23, seed-9 save/rejoin, native, ordinary-client and compatibility gates
pass on the current recorded source and identical-tree PR checkout.

This closes those Phase 4.1 blockers rather than reinterpreting the earlier
results. It is not a promise that every old schema world becomes deterministic,
that every possible scheduler/terrain/mod combination was tested, or that a
failed world is repaired automatically.

## Legacy, activation, failure and pack boundaries

Physical cities default to Off and require an exact new-world path/owner handoff
with the supported optional runtime. Existing worlds have no retrofit switch.
Schema-1 worlds retain their original activation/geometry behavior; schema-2
worlds retain their survey and generation behavior. They do not silently select
the new coordinator or foundations. Unknown generators remain unsupported and
unadmitted. Foreign dimensions/profiles and distant terrain retain their native
paths.

The owned profile uses native modern building/style assets and local streets,
with decay, unwanted random city occupancy, highways and railways disabled. The
structure oracle reads the actual configured avoidance list despite the pinned
native cache defect, without repairing that global cache for legacy worlds.

A failed native writer can leave changed blocks while its status is still
CARVERS. Its first failure is therefore recorded before native claims/tickets
are released. The persistent quarantine guard refuses schema-3 world loading
before normal FEATURES can reinterpret such partial terrain as a fresh baseline.
Malformed, unknown or unreadable quarantine data is preserved and blocks reuse.
There is no automatic retry, clearing or repair path. Region files and separate
SavedData files do not form an atomic crash-recovery transaction; this policy does
not claim otherwise.

Watchdogs and physical-recording diagnostics exist only in the explicit disposable
client fixture. Their thread diagnostics are bounded, and timeout results remain
failed. Neither their classes nor process termination belong in the production
addon JAR.

The active managed pack is `0.5.0-alpha.3`, including the separately verified civic
UI release. Those activation and release pins are preserved. This city work remains
optional development: this acceptance does not activate Lost Cities in that pack,
publish a city release or certify later roads, vehicles, furniture, facilities,
railway or public-transport subphases. Those actions and scopes retain their own
authorization and acceptance gates.

## Reproduction

Use a clean checkout of the recorded source, Java 21, the repository Gradle wrapper
and a Linux rendering environment with Xvfb/software OpenGL. The canonical hosted
commands live in [city-client.yml](../.github/workflows/city-client.yml) and
[powers.yml](../.github/workflows/powers.yml). Dependency preparation verifies the
pinned files; it does not authorize bypassing a restricted environment's network
or display permissions.

From a clean checkout of the tested source, bind local evidence to that exact
commit. Do not stamp a later documentation checkout as if it were this run:

```bash
git status --short
CITY_ACCEPTANCE_SOURCE="a2b989f82ea0d0be497743e4dfc4dc4d6af3fe64"
test "$(git rev-parse HEAD)" = "$CITY_ACCEPTANCE_SOURCE"
export GITHUB_SHA="$CITY_ACCEPTANCE_SOURCE"
export LIBGL_ALWAYS_SOFTWARE=true
export ALSOFT_DRIVERS=null
python tools/fetch_addon_dependencies.py --full-pack
python -m unittest discover -s tests -v
```

Run unit, native, watchdog and final-column predicate checks:

```bash
cd addon
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true test verifyCityFixtureWatchdog verifyCitySupportColumns jar runGameTestServer
cd ..
```

Retain `addon/build/test-results/test/`,
`addon/build/gametest-world/gametest-results.xml` and
`addon/build/gametest-world/terrain-evidence/terrain-calibration.json` before
another native run replaces the disposable directory. The optional-absence runs
use the same pinned dependency preparation but omit `cityRuntime`:

```bash
cd addon
./gradlew --no-daemon -PfullPackRuntime=true build runGameTestServer
./gradlew --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer
cd ..
```

Retain each run's XML/log separately. Render seed 9 and apply its independent gate:

```bash
cd addon
timeout --signal=TERM --kill-after=30s 25m xvfb-run -a -s '-screen 0 1280x720x24' ./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true runCityClientSmoke
cd ..
python tools/verify_city_smoke.py --expected-source "$CITY_ACCEPTANCE_SOURCE"
```

Run each independent seed in a separate clean checkout, as the CI matrix does, or
retain its complete evidence directory before launching the next seed. The audit
preparation task recreates `addon/build/city-audit-world` on every invocation.

```bash
cd addon
timeout --signal=TERM --kill-after=30s 30m xvfb-run -a -s '-screen 0 1280x720x24' ./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PcityAuditSeed=3 runCityTerrainAudit
cd ..
python tools/verify_city_terrain_audit.py --expected-seed 3 --expected-source "$CITY_ACCEPTANCE_SOURCE"
```

```bash
cd addon
timeout --signal=TERM --kill-after=30s 30m xvfb-run -a -s '-screen 0 1280x720x24' ./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true -PcityAuditSeed=23 runCityTerrainAudit
cd ..
python tools/verify_city_terrain_audit.py --expected-seed 23 --expected-source "$CITY_ACCEPTANCE_SOURCE"
```

For downloaded artifacts, use the verifier from their recorded source:

```bash
python tools/verify_city_smoke.py --evidence /absolute/path/to/seed9-artifact --expected-source FULL_TESTED_COMMIT_SHA
python tools/verify_city_terrain_audit.py --evidence /absolute/path/to/seed3-artifact --expected-seed 3 --expected-source FULL_TESTED_COMMIT_SHA
python tools/verify_city_terrain_audit.py --evidence /absolute/path/to/seed23-artifact --expected-seed 23 --expected-source FULL_TESTED_COMMIT_SHA
```

`--collect-only` retains diagnostics without granting acceptance. Preserve a failed
JSON and any `diagnostic-watchdog*.txt`; do not replace them with a later partial
or running result. Original screenshots support recorded generated examples, not
a claim of human physical-input playtesting or final visual approval.
