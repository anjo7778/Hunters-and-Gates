# Phase 7 native forge movement ownership

Validated source commit: `735bcf6ccce34ac303f797bd1af84891a673b2a4`.

## Observed defect

The baseline is `e0dde0cef`. Root's fresh city-only suite had one failed forge journey among 696 cases. Its final idle position did not identify why the approach ended, so this investigation first added a read-only, actor-specific `EntityTickEvent.Post` observer before the existing production presentation tick. No production code, timing threshold or movement assertion changed for those diagnostic runs.

The isolated original journey passed. The subsequent fresh prefix run included the six kinetic/tournament cases that immediately preceded the original failure and the same forge journey. That run directly observed the first cancellation at native body tick 11:

- The original path still targeted the supported stand immediately west of the real anvil. It had advanced to node 2 of 6.
- The native navigation held a different path, targeting a point southeast of the anvil.
- The running owner was the original priority-7 `RandomStrollGoal` with `MOVE` control.
- The profile was still idle, the combat target was null, the workshop and actual anvil were valid, and 149 approach ticks remained.
- The production guard was `route-replaced`. The body had advanced only about 0.84 blocks toward the anvil.

The prefix completed with six passes and one global 240-tick timeout. Its preparation lasted long enough that the outer deadline arrived before the separate 200-walk-tick assertion. This is a directly observed idle-preemption defect on the unchanged production source. The first guard of the earlier full-suite failure was not instrumented; the receipt does not claim to have recovered that unrecorded trace.

`isolated.*`, `prefix-before-fix.*` and `diagnostic-source-before-fix.java.txt` preserve both outcomes and the exact tested diagnostic source.

## Correction

The existing Society-only mixin configuration now registers a native workstation movement goal at the head of `HunterEntity.registerGoals`. Registration order matters: the native `GoalSelector` iterates its insertion-ordered goal collection, so appending a new goal after idle wandering can leave a first-pass race even with a better numeric priority.

The new goal has priority 6 and only the `MOVE` flag. The original Society tactical combat owner (priority 2), legacy melee owner (priority 3) and owner-following goal (priority 4) retain precedence. Native look, jump, door and target behavior remains installed. The workstation goal is interruptible and has no movement, path-search, start or per-tick implementation of its own. `begin` still creates at most one ordinary native path; the existing entity tick still drives the same bounded approach and swing sequence.

Admission and continuation require the exact current native profile, valid workshop and anvil, no competing workshop job or travel, unchanged original path identity and the existing approach deadline. The goal's stop invokes the existing cancellation method, which stops only the exact still-owned path and preserves any replacement navigation. The goal belongs to the actor's own selector. No central value holding a strong actor reference was added, and no activity token is persisted.

The production approach remains 160 ticks. Both native journey tests retain the 240-tick total limit and the 200-walking-tick limit. The original identity, continuous movement, same-floor, anvil reach, real timed impact, original equipment, wallet, stock and workstation assertions remain.

## Native regressions

The original journey now requests the actual original `RandomStrollGoal` through its native `trigger()` API. Ordinary server entity ticks must still walk the original smith to its real anvil and produce the actual hammer impact. The test also observes the entire bounded work sequence finish and the same original idle goal resume. No goal is removed, no AI is disabled, and no manual actor/goal tick, relocation after setup or path retry is used.

The additional interruption case first observes six native walking ticks and real movement. It then introduces a real nearby Husk and assigns it as the original Fighter's native target. Success requires the exact live target, a different reachable live native path, elapsed native ticks, unchanged actor identity, and no remaining forge sequence. The path must be owned by the actual installed native Society `HunterTacticalCombatGoal`, rather than a test-created priority goal.

The first version of this new control incorrectly waited for the constructor's priority-3 legacy melee goal. The real Society priority-2 tactical owner correctly took control instead. `city-first-control.*`, `combat-admission.*` and their source snapshots retain the failed control and its concrete diagnosis. The observed tactical owner kept the exact live Husk as target, navigated through distinct native paths and eventually killed it. Correcting the control to observe that actual owner required no production or timing change.

The existing paid-supplier/forge fixture is included in the corrected checks. Its separate negative controls still require a pre-existing or replacing native path to be preserved, without extra crafting or wages.

A `GameTestListener` now closes the fixture on pass, failure, timeout and rerun, including unregistering the bounded diagnostic observer. Diagnostic snapshots are test-only.

## Validation scope

Fresh city-only prefix plus supplier and both native journey cases: **9/9 passed**, process exit 0. The observed impact was at native body tick 57, the original idle goal resumed at tick 80, and native tactical combat owned its distinct reachable route at tick 8. See `city-pass.log.txt` and `city-pass.xml`.

Fresh ordinary profile, the two native journeys plus the supplier/foreign-route case: **3/3 passed**, process exit 0. The impact was at native body tick 57, original idle resumed at tick 94, and tactical combat owned its distinct reachable route at tick 7. See `ordinary-pass.log.txt` and `ordinary-pass.xml`.

Fresh full-modern profile with both city and transport dependencies: **3/3 passed**, process exit 0. The impact was at native body tick 57, original idle resumed at tick 90, and tactical combat owned its distinct reachable route at tick 7. See `modern-pass.log.txt` and `modern-pass.xml`.

These filters are explicit diagnostic selections, not complete-profile acceptance. The added native case remains in the unfiltered suite. The selected run inventories were 697 registered cases for city-only, 656 for ordinary, and 745 for full modern. `validation.json` records the exact profile flags, filters, source hashes, evidence hashes and process results.

The mixin is configured under the existing `requiredMods=["hunter_society"]` boundary. Actual Society-absent boot and complete-profile verification are assigned to root's combined candidate run and are not claimed by this receipt. This investigation does not claim a new rendered-client or generated-city acceptance run.

Exact raw native logs are retained as deterministic `.log.gz` archives. The accompanying `.log.txt` transcripts contain every line with only trailing whitespace removed, so ordinary source whitespace checks and the repository’s generic log ignore do not omit the evidence. `validation.json` records both archive hashes and the uncompressed raw-log hashes.
