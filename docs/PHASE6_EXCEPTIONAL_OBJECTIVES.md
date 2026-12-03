# Phase 6.5 individual exceptional objectives

## Design boundary

The existing ecological elite identity owns its personal objective inside the
same `MonsterSocietyState` checkpoint. A colony campaign is not an individual's
objective. The individual may pursue one actually observed intruder or Hunter,
or choose recovery when its actual wounds or finite home supplies require it.
These choices do not read the colony campaign. The existing native body,
navigation, combat, conserved physical lease, paid recovery and disaster owners
retain their authority.

One current plan and at most four recent terminal outcomes are retained per
existing elite identity, including its bounded predecessor history. A plan
records its exact target, last observed location, closest observed approach,
accepted native hits, health and outcome. A missing, hidden or unloaded target
suspends pursuit; it is not a kill. Elapsed time can abandon stale pursuit but
cannot manufacture progress or victory. The native post-death callback alone
confirms a kill. Recovery requires an observed improvement in actual health;
the objective service never supplies health, stock, XP, ranks or rewards.

Checkpoint schema 10 appends these records. Schemas 1–9 retain their existing
identities, resources and histories and migrate with no invented objectives.
Foreign identities, stale leases, malformed plans and duplicate records are
rejected. Release, restart, death and diaspora retain the corresponding existing
population and casualty policies. The service does not create factions,
creatures, chunk tickets, remote knowledge or another progression owner.

## Acceptance

The v12 local source snapshot passed all seven focused lifecycle/migration tests
and `exceptionalIndividualPursuesObservedThreatThroughRealNativeCombatAndReload`
in the full native pack/city/transport/Society profile. The native case restores
an existing conserved elite fixture and uses normal server/entity ticks to
choose an observed target, navigate toward it and inflict actual native melee
damage. It cancels the first lethal event and requires the target and unfinished
objective to survive; a later genuine native death must complete the exact
objective and record the existing disaster loss once. The test then reloads the
native saved state and verifies population, lease cost, identity, campaign and
outcome conservation without replay.

Original XML, the pre-execution compiled-file manifest, build/runtime logs and
the unchanged objective source hashes are retained in
[`evidence/phase6-exceptional-objectives-v12/receipt.json`](evidence/phase6-exceptional-objectives-v12/receipt.json).
The focused JUnit report contains **7 passed, 0 failed, 0 skipped**. All **51
mandatory Phase 6 native cases passed** in the same broader run. That broader
run contains **58 cases, 56 passed and 2 failed**: both failures are separate AIR
fixture identity collisions. The full 58-case run is not a pass. These receipts
qualify the recorded local source/classes; they do not replace hosted exact-head
CI or demonstrate naturally occurring elite acquisition.
