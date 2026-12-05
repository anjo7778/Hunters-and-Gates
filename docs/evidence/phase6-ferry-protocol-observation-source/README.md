# FERRY original-call observation candidate

This candidate adds a bounded test-only observation profile on exact `a6b42e2a63462857a99d275f15708bdb5a57675f` (tree `eafe1d4addeb8996501a2e5364d3bed31dedbbef`). It preserves the complete original ferry behavior and strict acceptance checks.

## Reason for the observation

The recovered failed return-ferry report `4ea03044c4c22122d060dd94ae017052bb430ae6` retains 69 authoritative wait samples, all with an empty riding vehicle. The passenger died during boarding before its native timetable deadline. The report does not retain the actual local-start, admission, disembark or clear calls. The existing rail observer intentionally disarmed on FERRY, so its missing trace cannot establish absence of those calls.

## Exact source changes

- Four clientTest files only. The full 14-hunk patch and indexed derivation reconstruct every complete original file in reverse.
- The existing rail property/profile remains intact. The dedicated `huntersgates.ferryProtocolObservation` flag additionally requires the existing modern and ferry fixture properties, no modern-order profile, exact MTR 4.1.0-beta.2, and the existing five-target allowlist.
- The controller supplies only its actual actor and already-selected FERRY door identity, including a context update immediately before unchanged ordinary input.
- The original startRiding call, its original canMountOn result and every actual iteration of boxContains are observed without a second evaluation. Identical original arguments and exceptions are preserved.
- The two exact native riding-vehicle clear instructions are separately labeled after their original writes. Their branch predicates are not re-evaluated.
- Existing packet scheduler/consumer, admission operands, rejection/disembark and client Exit hooks remain byte-identical.

## Bounds and reading the trace

The existing protocol ring retains the first 16 and last 80 events and 16 contexts. A separate local-start buffer retains at most 3 contexts, each with deduplicated first/latest/first-floor-match return rows, aggregate counts, and only first/first-matching actual box results. This prevents repeated start checks from displacing protocol events. Unscoped top-level calls allocate no capture; nested unscoped calls mask an outer observation.

The total 128 KiB serialization cap, existing 15-second reporting cadence and terminal cleanup remain unchanged. The new data still uses the legacy `native_rail_protocol_observation` report field/kind and adds `observation_profile: FERRY`. Missing, capped, evicted, unscoped or in-flight events remain unknown. A start field snapshot is not an authoritative rider acknowledgement; scheduling, consumer invocation, admission result and Exit delivery remain separate facts.

## Validation and remaining gate

Pure V8 source checks verified all 14 patch/indexed spans both ways, all 941 reconstructed parent directories, 30 unchanged helper methods, 3 unchanged native handlers and exact pinned instruction sites. The original native source proves one canMountOn site and one boxContains site inside a continuing iterator, plus clear writes at bytecode offsets 240 and 845.

No Java compilation, Mixin application, native gameplay or runtime behavior model was run. The complete original 9-step ferry workflow retains its route/seed/size, native pause/reopen, strict verifier, original collector, action pins and 45/35-minute limits; only the diagnostic runtime flag and standalone push plumbing are added. Root owns candidate assembly, final tree review and any hosted execution. No earlier failure cause or future acceptance is claimed.

## Independent review

The final client composition/retention peer is `4d4d06e243d4aededc8e947a914f32c642a72c0b`, supplementing its complete original-source review `de50904970b3f42bfcdd613a64c2a6390950a04c`. The final native call/ABI/lifecycle peer is `87ec833d2cc7af778097938b8cbd0335cc117442`. Both bind the exact final helper `fcf7087caa02dc143dee0aefa073ee182eb6638c`, four-source map and full patch. Runtime efficacy and final assembled-tree review remain pending.
