# Functional generated buildings

Development continuation of gameplay checkpoint `63f0eea8932fe1deea49540da3be3ca94ce022a8`, cumulative in PR326. PR321 remains the preserved predecessor. This record describes this feature's behavior and evidence; it does not certify the entire city or authorize production activation.

## Institutional reception and passenger desks

Original institution pages are available at the authored ground-floor reception lectern of guild headquarters, Association, government, police, containment, workshop, auction house, bank, insurance office, newsroom, university and freight terminal. The existing five retail and medical counters remain available.

The existing bus terminal, railway station, metro station, ferry terminal and airport passenger lecterns open the Travel section. All seven airport ground-floor check-in lecterns are recognized; the control tower is not. The ordinary passenger booking path admits a traveler at an original loaded passenger desk in addition to its existing exterior admission. This changes local access, not boarding or arrival.

Indoor access requires the exact authored lectern, loaded blocks, the original construction owner's ready facility, eligible nearby player, and existing property permission. Passenger desks remain separate from civilian work counters. Existing staff assignment, roles, service permissions, inventory, balances, construction and transport remain authoritative. Existing `CityCounterActivity` directs an already assigned employee to its admitted counter; no extra staff or services are created.

## Indoor training and personal academy

The observation lectern in a training center, academy, arena or laboratory opens the existing Training section. It remains training equipment rather than an institutional reception or employee work destination. The console follows the same exact-block, construction, property and six-block indoor access checks.

Personal academy progress and the program guide remain visible in the physical institution's academy page. Enrollment, exam and withdrawal require the viewer's current personal record target and the facility's country. `PlayerAcademyService` still owns license and awakening eligibility, available instructors, native gate clears, optimistic record identity and progression. The console does not award native clears, rank or certificates independently.

Existing training already provides paid practice, native targets, equipment reservations, recovery and cleanup. This change exposes that gameplay indoors; it does not claim to implement those pre-existing systems anew.

## Homes that match their residents

The original apartment registration creates twelve two-person households. The old furnished template has three beds. Fresh ordinary apartments now use `modern_furnished_v6_households`: twelve units over the existing three floors, twenty-four native beds and twelve initially empty native barrels. Each unit has kitchen/work furniture and seating; shared halls and the existing staircase remain available. Fresh ordinary houses have two beds.

`ResidentialFixtures` describes each unit's bed heads, native storage and interior bounds. `CityResidenceActivity` derives the generated household's unit and member's bed from the existing saved household identity. It does not add a population record, wallet, home registry or serialized furniture inventory. Existing household membership, home, property access, facility identity and construction readiness are checked before using a residence. Homes without enough authored beds do not acquire imaginary capacity.

An existing resident walks through native navigation to a supported position beside the assigned bed. Only a settled resident at its actual home, with no pending trip or destination, may sleep. Admission checks native bedtime, a complete unoccupied authored bed, loaded surrounding cells, a supported bedside, physical proximity and visibility. Native sleeping owns pose and bed occupancy. The native villager sleep entry point also checks assigned-bed admission for tagged city civilians, so vanilla bed discovery cannot bypass it. Ordinary villagers keep their original behavior.

Departure, lost property admission, injury/hostile conditions, missing furniture and native view retirement release residence activity. Bed use grants no health, currency or items. Storage is ordinary Minecraft block-entity inventory under the existing building property rules; the new unit association is not a second inventory or a new per-unit permission system.

The same native admission acquires the exact bed's original Minecraft POI reservation before publishing `HOME`. An existing matching native claim is reused. Rejection and wake cleanup release the native reservation before forgetting its key. When native death or AI independently releases a tagged civilian's home claim, its `HOME` key is also cleared so later view cleanup cannot release another villager's subsequent reservation.

### Saved-world policy

Only fresh initialization enrolls original ordinary apartments and houses in v6. Existing v4 homes, municipal housing v5, the construction cohort, supplier policies and saved room metadata remain unchanged. Reopening uses the existing `create` and `withSavedTemplatePolicies` path to restore the exact saved policy and fingerprint. The change does not retrofit or overwrite furniture and player possessions in existing saves.

Legacy residence descriptions expose only their actual authored beds, including island offsets and the penthouse's inhabited upper floors. A saved legacy apartment can therefore retain more residents than beds; it is not silently rebuilt or reported as having fresh-template capacity.

## Validation contract

The new native fixtures explicitly place original template blocks and use the original saved-data services. Their setup is not natural generation or construction evidence. Endpoint placement is labeled component setup; the separate walking case observes ordinary native ticks without teleporting the resident after setup. Native save/load in these cases is same-process serialization, not a second-process world reopen.

| Coverage | What it establishes |
| --- | --- |
| Residential policy unit tests | Fresh-only enrollment, preservation of the municipal cohort and reservations, restoration of both saved-policy lineages, rejection of unrelated kinds/dimensions. |
| Native residential template tests | Actual complete bed pairs and empty barrels; exact native pathfinder routes to every apartment bedside and through stair landings; legacy positions and infrastructure serialization. |
| Native residence identity test | Twenty-four distinct member beds, twelve household storage assignments, original resident/body/container retained across Society serialization, native occupation/reservation and departure wake, no healing or currency/items issued; late cleanup cannot release a subsequent claimant's native reservation. |
| Native residence admission test | Wrong-bed and through-partition native sleep rejected with reservations returned, incomplete and occupied beds denied, existing sleeper retained, pending arrival and revoked property access rejected. |
| Native residence walking test | Original resident moves under ordinary entity ticks before native sleep and wakes on ordinary ticks when departure becomes pending. |
| Native passenger tests | Exact authored desk interaction emits Travel, actual displayed ferry booking debits once, access/route denials preserve balances, original waiting ticket survives serialization and refunds once. |
| Native training tests | Exact observation-console interaction opens Training for all four kinds; original paid practice owns the debit, target, reservation and cleanup; original personal academy owns enrollment, exam and withdrawal. |
| Retained counter and routine tests | Original indoor reception, paid retail/care, employee role/presence admission, and deferred civilian routine ownership remain covered. |

### Recorded execution — 2026-12-08

The complete implementation passed the normal full-pack/city/transport build, including client and GameTest compilation, runtime isolation, and **1,067 JUnit tests across 254 suites**, with zero failures, errors or skips. All **14 selected native cases** above passed in a fresh disposable native server, with zero failures, errors or skips. The three new residential policy tests also passed independently before the full suite. The same software-source snapshot remained unchanged across the successful compile, policy, native and full-build runs: `b9303a481fc1a81e1cb69d69c5e5f0b6725b79421a0782a4b31b071ec45d2f6d`.

The [validation record](../evidence/functional-buildings-20261208/validation.json) contains the profile, exact changed-source hashes, all unit-suite counts/digests, native case names and candidate JAR digest. The original [native XML](../evidence/functional-buildings-20261208/native-results.xml), [policy XML](../evidence/functional-buildings-20261208/residential-policy-results.xml), and [native selection filter](../evidence/functional-buildings-20261208/native-filter.txt) are retained alongside it. The first native attempt failed before XML because the new training fixture enabled modern generation before declaring its chunks; setup ordering was corrected and a separate fresh run passed. Production quarantine and existing test budgets were preserved.

Earlier PR321 and pre-change PR326 CI results are prior-source evidence only. Their native and rendered failures remain failures until independently resolved and rerun; the passing scoped checks do not erase them or certify the remaining acceptance boundaries.

## Remaining acceptance boundaries

- Generic native CityWorld lots provide geometry metadata. They are not automatically admitted properties, staffed businesses or commissioned construction. That integration has its own owner and is not replaced here with a parallel commissioning registry.
- These component cases do not prove natural-world furniture survival, completed player/NPC passenger journeys, or fresh-process saved-world reopening. Run the existing exact-source generation, native travel, rendered city and reopen gates before integration acceptance.
- The loaded-head wake fallback avoids probing unloaded neighboring terrain, but the current residence fixtures keep those chunks loaded and do not exercise that branch. If the bed head is already absent when view retirement runs, native wake cannot clear its saved occupation flag. The ordinary chunk-retirement ordering still needs an explicit acceptance case; transient city bodies are not serialized as a second population owner.
- An inherited ordinary-terminal route-selection difference remains separate transport work: mode-filtered ordinary booking does not apply the stricter public-route identity predicate used by registered-phone booking. This change does not alter route policy or claim to resolve that difference.
- Reconcile with the accepted integration source and concurrent citylife, recovery, economy, power and development work. Keep the development PR unmerged until required combined acceptance. No production release, main merge or managed preview activation is authorized by this feature record.
