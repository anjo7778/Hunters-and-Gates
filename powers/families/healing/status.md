# Healing — implementation status

### FORMS-001 supplement — native recovery and ally support intent

The inspected `NativeSocietyPowerBridge.recoveryAbility()` recognizes legacy HEAL, warmth transfer, healer summons and healing aura/transformation operators; it does not classify EXTENSION recovery. `tickRecovery()`/`performCast()` currently admit no-enemy recovery for a caster below 65% HP. That does not provide an entry for a healthy healer with an injured real ally and no hostile target. New recovery handlers therefore need reviewed default-denied recovery/support metadata and current intent through the existing native decision/support owner, alongside actual paid activation and bounded recovery allocation. No family AI scheduler or hostile-target bypass is proposed.

Required acceptance: a genuine registered native healer identifies an actually injured native ally, respects raid/guild/party relationships and loaded range/LOS, enters the ordinary native support decision, pays actual fatigue/cadence once and produces an attributed accepted recovery delta. A healthy group, foreign/ineligible ally, canceled healing, stale identity, suppressed source and absent Society remain negative cases. Enemy-target matrix success is not proof of this natural support path. This supplement is a pending shared integration request; no production support API or passing NPC recovery trial is claimed.

Owner: `forms-support`. Stable family ID: `healing`.

Full-family acceptance: **pending**. Preserved registration, starter or component
evidence does not establish complete moveset, mastery, Transcendence, Authority,
fusion, balance or performance acceptance. Keep unverified content explicit.

## Preserved checkpoint row

| Healing | Restoring Touch; Sanctuary; Healing Authority | healing_authority — signature | Passed locally | Passed locally | Pending |

## Lane evidence

Record source SHA, commands, native outcomes, rendered artifact links, counters,
cleanup/save checks and remaining shared-interface requests here. Do not commit
runtime worlds, private logs, credentials or third-party mod JARs.

## Forms/support shared contract request

### FORMS-001 — attributed recovery and effect eligibility

The READY `FamilyExecution` exposes hit/control/teleport/upkeep, but no recovery operation. Calling `LivingEntity.heal` bypasses the shared useful-wound receipt, while directly calling `PowerMasteryEvents` from a handler is explicitly forbidden. The legacy HEAL operator chooses its own area targets and cannot express this family's bounded urgent-patient queue.

Requested contract: a canonical-lease operation accepting one eligible patient, finite requested HP (0 < amount <= 8), and an optional reviewed cleanse category. It returns actual admitted recovery/cleanse outcome and records useful hostile-wound credit once through the existing owner. Include a read-only bounded wound snapshot/category query, without exposing or duplicating progression ownership. No synthetic mana or new cooldown owner.

Repro/acceptance: two allies at 3/20 and 12/20 HP with real recent hostile wounds; a triage pulse of 4 must heal only the 3/20 patient to 7/20, use the existing cast/upkeep payment and let the shared owner record actual accepted healing and useful hostile-wound evidence once. The activation allocation is separate from mastery attribution; remaining mastery wound credit is never a spendable healing balance. Full-health, dead, occluded, temporary, suppressed, policy-revoked and stale-lease requests must be denied by the shared owner. Friendly or self-farmed harm grants no mastery credit; any ordinary recovery allowed by native policy still consumes actual accepted healing from the activation allocation. Preserve separately owned beneficial statuses and prove save/rejoin retains mastery without replaying recovery. Regeneration, Phoenix, Purification and Angel can consume this same reviewed contract.

Request status: the lead has reviewed the recovery design; implementation and exact native-tested API delivery remain pending. This is a dependency specification, not a delivered production capability.

## Forms/support lane intake — 2026-12-01

Branch `power/forms-support` starts at verified READY `09715a8d83e702d53210b8a11a768352b99ec642`. Family-local asset research now records primary project links, permission decisions and preserved reusable resources. Research remains `in_progress`: no new donor art was imported, no comparative rendering is claimed and the complete moveset/Transcendence is not yet accepted. Native costs, stable skill IDs/names and existing gameplay remain unchanged by this research checkpoint.

### FORMS-005 — research contribution regression fixture

Repro: `python -m unittest discover -s tests -q` on this lane runs 174 cases: one failure and one pre-existing skip. `test_family_research.FamilyResearchTests.test_current_74_family_scaffolds_are_honestly_pending_and_pure` line 77 requires all 74 research records to remain `pending` with empty candidate lists. Any required, honest worker research invalidates that baseline-only assertion. The lead-owned test was left untouched. Please distinguish unchanged initial scaffolds from valid in-progress/reviewed worker contributions while preserving the existing schema, provenance, negative-case and side-effect checks. The actual research generator and `tools/verify_asset_library.py` pass. This request needs no runtime/schema change.

Resolution: the lead implemented `516617f44f3dc761f81119239452f297c2bb5a1c`, merged into this lane through `f7057724cecedf901d42a727a6f0d81990cdb5f8`. All 23 focused research tests pass with real lane contributions. The corrected test and readiness documents came from the reviewed lead commit; this worker made no independent shared-test edit. A second pre-fix full-suite run remained uncompleted and was superseded; it is not counted as passing evidence. The corrected full suite subsequently passed 175 tests with one skip. Diagnostic traces showed slow fixture I/O rather than establishing a deadlock.

## Shared dependency map

Pending contracts: `FORMS-001, FORMS-002`. Bounded attributed triage of actual hostile wounds, eligible cleanse and a prepared one-shot rescue window. These are required reviewed capabilities, not delivered interfaces or family-completion evidence. See the [lead-owned shared API register](https://github.com/anjo7778/Hunters-and-Gates/blob/feature/complete-power-families/docs/POWER_SHARED_API_STATUS.md) and the detailed Healing, Reflection, Saiyan and Angel requests in this lane.

## Family-local triage planning

The lead has reviewed recovery design using the existing native HP/resource/wound owners, a finite allocation per activation and actual accepted healing deltas. That is reviewed design only; FORMS-001 is not delivered. The family-local `TriageSelection` is a pure planner awaiting the approved adapter: it receives at most eight authoritative patient snapshots and the remaining allocation approved by the shared owner, selects one eligible patient by lowest health fraction, then greatest deficit and stable identity, and requests at most eight HP within both missing HP and the remaining allocation. The representative Merciful Restoration pulse remains four HP.

The planner owns no HP, native mana, wound records, mastery evidence, allocation ledger or persistent state. It has no provider registration or runtime call site. A future approved adapter must requery/revalidate eligibility and pass the request through canonical recovery; accepted-delta accounting and outcome attribution remain shared. Malformed/duplicate/oversized snapshots fail closed. Ten family-local JVM cases cover triage priority, different native HP pools, bounded requests, identity ties, invalid/ineligible patients and the absence of mutation or local spending. Their execution is pending for this revision; native recovery, NPC behavior, mastery progression and rendered acceptance remain pending.

Exact planner source `0da967d2a972cdaaf3050f52bb3a7887cf0468d9` passes all 213 JVM tests, including ten Healing selection cases, with zero skipped/failed/error cases. The production build and game/client test compilation pass. The ignored receipt is `test-results/forms-support/healing-planner-0da967d/`. This is pure selection/compilation evidence only; no Healing native outcome, NPC behavior, mastery transition or rendered acceptance is claimed for this planner.
