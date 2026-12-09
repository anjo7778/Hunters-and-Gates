# Functional generated buildings

Development continuation of gameplay checkpoint `63f0eea8932fe1deea49540da3be3ca94ce022a8`, cumulative in PR326. PR321 remains the preserved predecessor. This record describes this feature's behavior and evidence; it does not certify the entire city or authorize production activation.

The route-policy, residence-retirement and native final-approach follow-up after `a73d90bd3fac18996d3b76f038113326a97ee439` has passed its current-source local gates: **25 exact native cases, 41 reader controls and the full build with 1,067 JUnit tests**. The tested software-source aggregate is `e44fc2334cb380ba29287bfbc5d8c144a1febef5c94562adff468f447a2b3859` across 3,918 files. **The separate two-JVM residence gate and actual generated-building fresh/reopen gate remain pending.** Earlier results and failed attempts remain attributed to their own source below.

## Institutional reception and passenger desks

Original institution pages are available at the authored ground-floor reception lectern of guild headquarters, Association, government, police, containment, workshop, auction house, bank, insurance office, newsroom, university and freight terminal. The existing five retail and medical counters remain available.

The existing bus terminal, railway station, metro station, ferry terminal and airport passenger lecterns open the Travel section. All seven airport ground-floor check-in lecterns are recognized; the control tower is not. The ordinary passenger booking path admits a traveler at an original loaded passenger desk in addition to its existing exterior admission. This changes local access, not boarding or arrival.

Public terminal quotes and ordinary player personal bookings now use `TransportState.publicPassengerRoute`, the existing public-route identity predicate also used by registered-phone booking. The itinerary search excludes rescue, charter, owned-vehicle, owned-walk and private medical services even when those records offer a cheaper or faster route with a passenger mode. Such services remain registered for their original owners. The separate registered-phone endpoint, exact-itinerary and road-readiness checks retain their existing behavior.

The passenger regression registers private competitors alongside the public ferry. With the public route closed, the real Travel page must offer no public ticket and a purchase must preserve funds and create no trip. Reopening the public route must display its actual seven-gold fare despite the private competitors. These route-policy assertions passed in the current-source 25-case native selection, together with the original paid booking/refund checks.

Indoor access requires the exact authored lectern, loaded blocks, the original construction owner's ready facility, eligible nearby player, and existing property permission. Passenger desks remain separate from civilian work counters. Existing staff assignment, roles, service permissions, inventory, balances, construction and transport remain authoritative. Existing `CityCounterActivity` directs an already assigned employee to its admitted counter; no extra staff or services are created.

## Indoor training and personal academy

The observation lectern in a training center, academy, arena or laboratory opens the existing Training section. It remains training equipment rather than an institutional reception or employee work destination. The console follows the same exact-block, construction, property and six-block indoor access checks.

Personal academy progress and the program guide remain visible in the physical institution's academy page. Enrollment, exam and withdrawal require the viewer's current personal record target and the facility's country. `PlayerAcademyService` still owns license and awakening eligibility, available instructors, native gate clears, optimistic record identity and progression. The console does not award native clears, rank or certificates independently.

Existing training already provides paid practice, native targets, equipment reservations, recovery and cleanup. This change exposes that gameplay indoors; it does not claim to implement those pre-existing systems anew.

## Homes that match their residents

The original apartment registration creates twelve two-person households. The old furnished template has three beds. Fresh ordinary apartments now use `modern_furnished_v6_households`: twelve units over the existing three floors, twenty-four native beds and twelve initially empty native barrels. Each unit has kitchen/work furniture and seating; shared halls and the existing staircase remain available. Fresh ordinary houses have two beds.

`ResidentialFixtures` describes each unit's bed heads, native storage and interior bounds. `CityResidenceActivity` derives the generated household's unit and member's bed from the existing saved household identity. It does not add a population record, wallet, home registry or serialized furniture inventory. Existing household membership, home, property access, facility identity and construction readiness are checked before using a residence. Homes without enough authored beds do not acquire imaginary capacity.

An existing resident walks through native navigation to a supported position beside the assigned bed. Only a settled resident at its actual home, with no pending trip or destination, may sleep. Admission checks native bedtime, a complete unoccupied authored bed, loaded surrounding cells, a supported bedside, physical proximity and visibility. Native sleeping owns pose and bed occupancy. The native villager sleep entry point also checks assigned-bed admission for tagged city civilians, so vanilla bed discovery cannot bypass it. Ordinary villagers keep their original behavior.

The intermediate native run exposed a final-approach defect: the native path finished with the resident still overlapping the bed edge at a height of 9/16 of a block, and residence steering did not continue the approach inside its one-block arrival tolerance. The strict sleep-height guard below half a block correctly denied admission. The follow-up uses native `MoveControl` for the short remaining approach to the supported bedside center, retaining native collision, gravity, movement speed, crossing permission and the strict sleep guard. `residentWalksOffTheNativeBedEdgeBeforeItsStrictSleepAdmission` adds a focused regression; the original walking assertion and its 240-tick budget remain unchanged. Both the original walking case and this bed-edge regression passed in the current-source 25-case selection.

Departure, lost property admission, injury/hostile conditions, missing furniture and native view retirement release residence activity. Bed use grants no health, currency or items. Storage is ordinary Minecraft block-entity inventory under the existing building property rules; the new unit association is not a second inventory or a new per-unit permission system.

The same native admission acquires the exact bed's original Minecraft POI reservation before publishing `HOME`. An existing matching native claim is reused. Rejection and wake cleanup release the native reservation before forgetting its key. When native death or AI independently releases a tagged civilian's home claim, its `HOME` key is also cleared so later view cleanup cannot release another villager's subsequent reservation.

### Native chunk retirement

Ticket demotion can make `hasChunkAt` false before the original native entity-leave callback and before terrain is saved. The retirement path now reads the original visible holder's already completed `FULL` chunk through `CityResidenceChunkAccessor`. For the canonical tagged resident, it clears the occupied head and its matching foot directly in those still-owned chunks, including a bed that spans two chunks. Native chunk dirtying and saving retain ownership of the changed blocks. The lookup creates no holder, terrain request, future or ticket.

When the head or native dismount neighborhood is unavailable, cleanup clears the sleeping position before native wake, avoiding the native search into unavailable neighboring cells. Native wake still restores pose and cooldown at the body's actual position. It does not relocate the body to a guessed destination. The ordinary loaded-neighborhood wake remains native, and transient city views still decline entity serialization instead of becoming another saved population owner.

Three new native cases specify the lifecycle acceptance:

| Case | Required native observation |
| --- | --- |
| Hidden entity section | Hide the actual native section, retain its original UUID without allocating a replacement, reveal and reuse the same body and health, then retire through the native section owner and inspect the entity-region save for absence of a second civilian copy. Section visibility changes are explicit component setup. |
| Actual ticket retirement | Remove the fixture's real tickets at an ordinary tick boundary; observe the asleep resident's native leave while its head is unavailable but the original unsaved `FULL` holder remains; require both bed halves free before terrain unload, actual native retirement, and released halves in both saved chunks without reacquiring terrain. |
| Loaded head with unavailable neighbors | Retain only the head's original `FULL` chunk while neighboring terrain becomes unavailable; a pending departure must release both bed halves and the HOME ticket, restore standing pose at the same position and leave the loaded-chunk count unchanged. |

These cases preserve the original biography, eleven-point test health and funded money. They use the shared native readiness preparation and a bounded 240-tick gameplay interval. All three passed in the current-source 25-case selection.

The two ticket fixtures publish their explicitly declared endpoint sleeper and change only their own forced/temporary-read tickets at an ordinary `ServerTickEvent.Pre` boundary, without an observer's PLAYER tickets. The partial-boundary fixture retains its original head `FULL` ticket. This corrects fixture interference with the native transition being observed; it does not suppress the production view owner, change section visibility in those ticket cases, advance time or relax the wake and retirement assertions. The intermediate boundary failure reported a compound precondition, so its output did not establish which individual condition failed. The successful fresh run subsequently observed the required original sleeping body, retained head and unavailable neighbor together before testing wake.

### Saved-world policy

Only fresh initialization enrolls original ordinary apartments and houses in v6. Existing v4 homes, municipal housing v5, the construction cohort, supplier policies and saved room metadata remain unchanged. Reopening uses the existing `create` and `withSavedTemplatePolicies` path to restore the exact saved policy and fingerprint. The change does not retrofit or overwrite furniture and player possessions in existing saves.

Legacy residence descriptions expose only their actual authored beds, including island offsets and the penthouse's inhabited upper floors. A saved legacy apartment can therefore retain more residents than beds; it is not silently rebuilt or reported as having fresh-template capacity.

### Compatibility and test contracts

The native road-arrival holder directly imports Automobility bodies and is now excluded when `transportRuntime=false`, matching the existing optional transport profile boundary. Its five cases remain available and passed in the full transport selection. The separate profile without transport compiled and linked 267 holders; its 630-class inventory contains neither `NativeSocietyRoadArrivalGameTests` nor its nested classes. This validates optional-class isolation, not a transport journey with that dependency absent.

The fresh rain-policy fixture now compares rain admission between plans using the same fresh residential policy. It explicitly checks the intended v4-to-v6 residential differences against the legacy planner, while preserving exact identities, reservations, geography, rooms, entrances, supplier policy and municipal development. It still requires exactly one supplier policy change for admitted rain and exact restoration of saved finite/rain policies across capability changes. Both original holder methods passed in the 25-case selection. This corrects a test-contract mismatch introduced by fresh residential policy selection; it adds no production rain capability or rainfall outcome.

## Validation contract

The declared GameTest fixtures explicitly place original template blocks and use the original saved-data services. Their setup is not natural generation or construction evidence. Endpoint placement is labeled component setup; the separate walking case observes ordinary native ticks without teleporting the resident after setup. The identity fixture's Society serialization remains a same-process check. The lifecycle cases add actual native chunk/entity saves, while the standalone residence gate below requires a genuinely separate JVM. These are distinct acceptance scopes.

The following table describes assertion scopes. The source-specific execution record below distinguishes passing local component checks from the two still-pending standalone fresh/reopen gates.

| Coverage | Required assertion |
| --- | --- |
| Residential policy unit tests | Fresh-only enrollment, preservation of the municipal cohort and reservations, restoration of both saved-policy lineages, rejection of unrelated kinds/dimensions. |
| Native residential template tests | Actual complete bed pairs and empty barrels; exact native pathfinder routes to every apartment bedside and through stair landings; legacy positions and infrastructure serialization. |
| Native residence identity test | Twenty-four distinct member beds, twelve household storage assignments, original resident/body/container retained across Society serialization, native occupation/reservation and departure wake, no healing or currency/items issued; late cleanup cannot release a subsequent claimant's native reservation. |
| Native residence admission test | Wrong-bed and through-partition native sleep rejected with reservations returned, incomplete and occupied beds denied, existing sleeper retained, pending arrival and revoked property access rejected. |
| Native residence walking tests | Original resident moves under ordinary entity ticks before native sleep and wakes on ordinary ticks when departure becomes pending; the additional bed-edge regression requires the native final approach to reach the supported bedside before strict sleep admission. |
| Native passenger tests | Exact authored desk interaction emits Travel, public quotes/booking reject private route identities, actual displayed public ferry booking debits once, access/route denials preserve balances, original waiting ticket survives serialization and refunds once. |
| Native training tests | Exact observation-console interaction opens Training for all four kinds; original paid practice owns the debit, target, reservation and cleanup; original personal academy owns enrollment, exam and withdrawal. |
| Retained counter and routine tests | Original indoor reception, paid retail/care, employee role/presence admission, and deferred civilian routine ownership remain covered. |
| Three native residence lifecycle cases | Hidden-section identity reuse, actual ticket-driven cross-chunk retirement with released bed halves on disk, and loaded-head wake without acquiring unavailable neighbors. |
| Two-JVM residence gate | Normal shutdown begins with twenty-four original sleepers, native chunk/section retirement releases their beds and POI claims before saving, and same-world new-process loading preserves households, wallets, v6 rooms and native barrel components; the original runtime republishes each canonical resident once. |
| Opt-in generated-building trial | The existing real native construction owner generates the selected originally unready facilities, the ordinary Society cursor registers their original property/population, and actual saved native cells and owners survive the same-world new-server reopen. |

### Separate two-JVM residence gate — execution pending

`tools/run_residence_restart.py` reuses the prepared ordinary dedicated development-restart runtime and explicitly selects only `ResidenceRestartServer`. It requires one exact clean committed source across two JVMs, distinct process identities, normal native shutdown and the same actual world directory. The four other restart observers are disabled. The preparation manifest binds the source, compiled classes, original runtime JARs and canonical launch arguments.

The fresh JVM uses the declared v6 apartment fixture, creates one initial night after native readiness, and puts three papers with a native custom name and household/run component into one actual barrel. The ordinary runtime must publish the original twenty-four residents, place each in its own native bed and retain all twenty-four reservations for twenty ordinary ticks. Normal shutdown is requested while every original body remains asleep. The native server's ticket drain and section owner must trigger the original residence cleanup, release the bed halves and HOME tickets, and retire each body as `UNLOADED_TO_CHUNK` before saving. The fixture performs no explicit civilian discard or wake. Each phase retains native 20 TPS and a fixed 240-tick observation bound; the observation does not change either clock.

The resume JVM loads the original Society and infrastructure SavedData, forced-chunk owner and observer playerdata. It binds the exact saved infrastructure component after readiness, without authoring a building, assigning population or inventory, adding chunk tickets, creating civilian bodies or setting a clock. The original runtime must republish the same twenty-four UUIDs exactly once, recover their original assignments, complete the same native occupation interval and undergo another normal shutdown while asleep. Passive observations must record each original sleeping body at its native leave callback and the released bed halves and free HOME ticket before its original terrain chunk is saved. Captured references to those exact original chunks support final inspection without querying closed terrain or acquiring new chunks.

`tools/verify_residence_restart.py` checks both process receipts and their native clocks, the exact twenty-four sleeping leave observations, native pre-save terrain unloads, native section removal reasons, retained checkpoint bytes and actual final saved files. It reads original household/home/property/wallet data, v6 infrastructure policy and rooms, all twelve barrel block entities and the papers' item components, native region palettes for all forty-eight released bed halves, twenty-four free native HOME tickets, and entity regions for absence of serialized civilian duplicates, including passengers. An earlier explicit fixture discard cannot qualify this strengthened gate. The checkpoint file copies are immutable evidence; the second JVM reopens the original live world. Synthetic reader-control tests exercise rejection behavior and never count as native gameplay evidence.

Prepare the existing `prepareDevelopmentRestartRun` and `prepareDevelopmentRestartEnvironment` tasks in the pinned profile, then invoke `python tools/run_residence_restart.py --source <exact-40-character-commit> --java <java-21-executable>`. The independent reader accepts `python tools/verify_residence_restart.py <host-result.json> --source <same-commit>`. Neither a same-process serialization roundtrip nor a fabricated stop receipt can qualify this gate. It does not claim natural generation, a completed walking journey or crash atomicity.

### Opt-in actual generated-building trial — execution pending

The existing full native construction run can enable `-PcityFunctionalBuildingProof=true` alongside `-PcityConstructionProof=true` and its existing construction profile. This opt-in requires the original Society runtime. `NativeFunctionalBuildingTrial`, called by `CityConstructionNativeProbe`, adds observations without replacing the ordinary construction checks, production defaults or the existing twenty-minute native construction bound.

The trial selects an originally unready v6 apartment, an ordinary v6 house ending in `/1`, a bus terminal and a training center from the existing saved infrastructure plan. It requests their bounded original footprints through ordinary native `FULL` generation and requires the original committed generation and infrastructure receipts before facility readiness. It waits for the existing Society registration cursor; the observer neither grants a property/population nor invokes a block writer. The selected residences must have the original thirteen two-person households in total, twenty-six native bed pairs and thirteen empty barrels. The bus passenger desk and training observation console must exist as their actual authored native lecterns.

On reopen, the trial selects the same original facility IDs and verifies existing complete chunk payloads on disk before requesting `FULL`; missing terrain cannot be regenerated and presented as persistence. It requires the same saved plan, ready facilities, native furniture, storage and household identities. The observation is stored under `functional_buildings` in the original construction result and remains subject to that run's successful native stop and saved-owner checks.

`tools/verify_functional_buildings_native.py` extends the strict original construction reader and independently reads the actual saved infrastructure, Society and region data for these selected facilities. Its interface is `python tools/verify_functional_buildings_native.py <result.json> --world <saved-world> --source <exact-commit>`; reopen additionally requires `--reopen --original <immutable-fresh-result.json> --original-world <immutable-fresh-world-evidence-copy>`. Runtime reopening still uses the original live world, not the evidence copy. Reader-control fixtures are synthetic rejection controls only.

This generated-building gate addresses actual generation, ordinary registration and saved-world retention of the selected cells and owners. The paid desk and training GameTests exercise interaction/payment on declared fixtures. Neither scope proves a passenger boarded, traversed a real route and arrived; the existing completed player/NPC journey gates remain separate.

### Prior-source recorded execution — 2026-12-08

The implementation committed as `a73d90bd3fac18996d3b76f038113326a97ee439` passed the normal full-pack/city/transport build, including client and GameTest compilation, runtime isolation, and **1,067 JUnit tests across 254 suites**, with zero failures, errors or skips. Its **14 selected native cases** passed in a fresh disposable native server, with zero failures, errors or skips. The three residential policy tests also passed independently before that full suite. The same software-source snapshot remained unchanged across those successful compile, policy, native and full-build runs: `b9303a481fc1a81e1cb69d69c5e5f0b6725b79421a0782a4b31b071ec45d2f6d`. These numbers predate the route-filter correction, chunk-retirement follow-up, three lifecycle cases, two-JVM residence gate and generated-building trial described above.

The [validation record](../evidence/functional-buildings-20261208/validation.json) contains the profile, exact changed-source hashes, all unit-suite counts/digests, native case names and candidate JAR digest. The original [native XML](../evidence/functional-buildings-20261208/native-results.xml), [policy XML](../evidence/functional-buildings-20261208/residential-policy-results.xml), and [native selection filter](../evidence/functional-buildings-20261208/native-filter.txt) are retained alongside it. The first native attempt failed before XML because the new training fixture enabled modern generation before declaring its chunks; setup ordering was corrected and a separate fresh run passed. Production quarantine and existing test budgets were preserved.

Earlier PR321 and pre-change PR326 CI results are prior-source evidence only. Their native and rendered failures remain failures until independently resolved and rerun; the passing scoped checks do not erase them or certify the remaining acceptance boundaries.

### Intermediate failed follow-up attempts

The frozen software-source snapshot `5a1135936a44d6d83f9e42eb9ea248230af0a0bdf6c03dd308bc9e08a169ff4f` executed 22 selected native cases: **20 passed and two failed**, with zero errors or skips. The unchanged walking case exhausted its original gameplay budget with the resident still at bed-edge height `81.5625`; the actual-ticket-retirement case rejected a proximity discard because that is not native `UNLOADED_TO_CHUNK` retirement. These failures remain failures. Their audit, XML, source manifest and original world are preserved under `work/functional-buildings-ci-acceptance-20261208/native22-frozen-01*`.

The next frozen snapshot, `c4463762fcfa7c78694b5a1f49674d56871abe79158dd69238cefc7ffb69a04e`, attempted the expanded 25-case selection but ended **FAILED_INCOMPLETE**: the native process exited 137, Gradle exited 1, and no final XML existed. Its partial XML contains four cases with one failure and twenty-one expected cases missing. The failure was the loaded-head/unavailable-neighbor fixture's compound precondition. The output cannot identify a particular failed conjunct, and exit 137 alone does not establish an OOM cause. This is not a 24/25 result or a completed selection. The original world and diagnostic evidence remain under `work/functional-buildings-ci-acceptance-20261208/native25-frozen-02*`.

The retained [first-attempt audit](../evidence/functional-buildings-20261208/continuation-local/failed-attempt01-audit.json) and [incomplete second-attempt audit](../evidence/functional-buildings-20261208/continuation-local/incomplete-attempt02-audit.json) preserve these outcomes. The subsequent endpoint/ticket fixture correction and unchanged production assertions were exercised in a separate fresh 25-case run. Its complete pass below does not relabel either failed attempt.

### Prior-source remote CI outcomes

The prior `a73d90bd3fac18996d3b76f038113326a97ee439` push [rendered-client job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48185547349/job/147900443746) failed after its unchanged 120-second wait for `probe_sans_twin_blasters_eye_combat_only_on`; the evidence verifier correctly rejected the failed client receipt. The [PR rendered-client job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48185554762/job/147899713960) passed 5,691 checks and 653 screenshots on merge `83b6286e4e7d03812bea3def12b010d835c17321`. Both commits have Git tree `38d5ebee56a1217ff1cda346f877c0e1bd4a1a7e`. The differing outcomes do not establish the missing frame's cause, and the PR pass does not erase the push failure. They are prior-source rendered evidence, not current-source city/residence acceptance.

The prior rendered-cities lane also remains failed overall: `existingHouseholdFundsEntireHouseAndActuallyMovesIntoIt` exhausted its unchanged 23,999-tick construction window at cursor 74, and rendering was skipped after native preflight failure. That existing household construction blocker was not repaired or rerun by this scoped local selection. The optional-holder and rain-contract corrections above do not establish acceptance of that whole lane.

### Current follow-up execution status

The publication candidate's local gates passed on the unchanged 3,918-file software-source snapshot `e44fc2334cb380ba29287bfbc5d8c144a1febef5c94562adff468f447a2b3859`. The source remained unchanged during each gate and was independently rehashed against the tested manifest before publication. The [current validation record](../evidence/functional-buildings-20261208/continuation-local/validation.json) retains the source attribution, gate receipts, reader-control summary and changed-file hashes.

| Current-source local gate | Recorded result |
| --- | --- |
| Production, client and GameTest compilation | Passed in the original full-pack/city/transport/Society profile; runtime isolation linked 293 holders. |
| Construction observer compilation | Passed with the original construction profile; this is compilation only, not execution of the natural fresh/reopen gate. |
| Exact focused native selection | All 25 expected case names passed, with zero failures, errors or skips; native and Gradle exit 0 and normal native stop observed. Includes passenger filtering, both walking cases, all three lifecycle cases, five existing road-arrival cases and both rain-policy cases. |
| Independent reader controls | All 41 passed: 12 generated-building controls, 16 residence-restart controls and 13 original construction controls. These synthetic format/rejection controls do not qualify native generation or a second JVM. |
| Normal full build | Passed with the actual unit executor: 1,067 tests across 254 suites, zero failures, errors or skips; client/GameTest compilation and runtime isolation also completed. |
| Profile without transport | Compilation and isolation passed: 267 linked holders and 630 compiled classes, with the road-arrival holder and all nested classes absent. |

The [native audit](../evidence/functional-buildings-20261208/continuation-local/native-audit.json) and [complete native XML](../evidence/functional-buildings-20261208/continuation-local/native-results.xml) record exact selection and outcomes. The [full-build audit](../evidence/functional-buildings-20261208/continuation-local/full-build-audit.json) retains all unit-suite results. The successful native run used a 2,048 MiB host heap with no CPU override and no gameplay-budget changes; host OOM-counter changes are recorded with process attribution unavailable.

**Pending:** the residence gate's actual two-JVM normal shutdown/reopen execution and the opt-in generated-building gate's actual fresh/reopen execution, each on the exact published candidate source. Completed passenger journeys, rendered city/residence review and whole-city integration are separate acceptance scopes and are not supplied by these local results.

## Remaining acceptance boundaries

- Generic native CityWorld lots provide geometry metadata. They are not automatically admitted properties, staffed businesses or commissioned construction. That integration has its own owner and is not replaced here with a parallel commissioning registry.
- The private-route selection, native final-approach and chunk-retirement corrections passed their exact current-source local native regressions. This is scoped component validation; it does not substitute for the two standalone fresh/reopen gates or combined integration.
- The two-JVM residence and opt-in actual generated-building gates are now available, but their exact-source successful fresh/reopen receipts remain required. Their separate scopes do not provide completed player/NPC passenger journeys, native rendered city/residence review or whole-city acceptance.
- Generic CityWorld commissioning, broader physical services and integration acceptance remain with their existing owners. Preserve the original generation, native travel, rendered city and reopen requirements and their budgets.
- Reconcile with the accepted integration source and concurrent citylife, recovery, economy, power and development work. Keep the development PR unmerged until required combined acceptance. No production release, main merge or managed preview activation is authorized by this feature record.
