# f205 recovered Journey report: source-bound decision

**The recovered report confirms the platform-height fixture failure but does not establish why native local riding cleared or whether a particular admission path rejected the player. No behavior change is justified by these records.** The report also resolves the apparent verifier-schema discrepancy: the cited statement is one compound success assertion, and the retained failed status makes that assertion false despite a valid integer schema.

## Preserved original and current episode

The complete original report is `63f237eb219c2a8ddf7fd28394be14197a270c58`, 767,794 bytes, SHA-256 `af0ef67e9492e00757154e08e877066fc9b9e4812d25f3e5cbc0009b0c526314`. It was recovered with unchanged reviewed decoder `7013b36a325dc1e63de7c9b6d638a13e5c60abce`, saved untouched and fully read back before native content analysis. The inspection, separately derived movement wrapper and complete lossless frame transport were also saved and fully read back.

Recovery `1fbb9251d61e7b908c37e228245e23c2d7098437` binds three complete frames, zero portable omissions and 96,258 payload bytes. The exact optional watchdog path is explicitly **missing** in the archive manifest. This is not an omitted portable frame. The whole derived wrapper confirms that `journey_movement_chunk_observation` is absent in the raw report; it does not establish absence of native calls.

This is source `f205fd1c8b3f6332983616c77af81b6957345a85`, native run 47521769408/job 145679491520. The native command succeeded, the independent strict verifier failed, and collection/upload succeeded. Those distinct outcomes remain unchanged.

The report contains lexical integer `schema: 1`, `status: failed`, and records `2026-12-05T13:29:01.480910513Z`. Its current step is “walk through the actual native open doors for metro_transfer leg 1”; its non-null error is the original disposable observer's validated-platform-height exception. It contains 786 completed-check strings and 36 screenshots. These are partial-report counts, not acceptance.

## Report freshness and the actual failure boundary

The source normal failure handler closes observation, wins the watchdog finish guard, logs the original exception and calls `report("failed", error.toString())`. WorldSmoke constructs the outer `recorded_at` with `Instant.now()` and publishes the report through the existing atomic writer. The actual stack reaches `observeRailBoarding`'s original height-loss assertion at Transit1527. The error is not a total-budget or native-schedule deadline message.

Outer failure publication does not refresh every nested field. WorldSmoke copies the last stored native-wait map and existing native-journey receipts. Their own observation ticks, history caps and first-occurrence rules remain authoritative.

The decisive posture receipt has a trigger at client tick 34,141, at Y=84.23152379758702 against the original validated anchor Y=85. The existing threshold is 85−0.65=84.35. The asynchronous posture sample is later: server/client tick 34,143, Y=84. These are separate trigger, execution and consumption points. The source records the reason and then throws on consuming that returned sample.

## What the timetable and authority history now establish

The complete `native_waits.metro_transfer` value retains 125 progress rows and 125 schedule revalidations. Its first read is server tick 29,090; its latest serialized read is tick 34,121, native milliseconds 1,796,477,154,446 and observed wall elapsed 251,532 ms. Every published riding string is empty.

The original frozen budget is 2,207,100 ms / 44,142 ticks. At the latest serialized native-wait read, 1,955,550 native milliseconds remain before its frozen deadline. The entry `residual_millis` field is not this remaining-at-latest quantity. The later height-loss diagnostic is 22 server ticks / 1,100 native milliseconds after the latest serialized native-wait row. Neither elapsed wall time nor the original per-leg budget supports widening a deadline.

The independent native-source review `43aea55a353ffd9e5a36f1ba3c7d79b0c1101044` binds the crucial qualification: the original Reading computes an empty string both when the requested vehicle is zero and the native predicate is not invoked, and when a nonzero request returns false. The serialized progress rows do not retain that requested input. They cannot be described as 125 unconditional false native admission checks.

The selected-door and first rider phases name vehicle `512077303303659798`, car 0. They show the last authority value known to the controller at their capture points. Client attachment, relative movement, visible-body registration and `door_multiplier=-1` are not server admission verdicts.

The report's `final_fleet`, final schedules and visibility come from the latest completed native-wait Reading at tick 34,121. They are later than the first frozen-timetable log but still precede the terminal posture sample; terminal report writing does not make them terminal native samples.

A concrete omitted value is now identified. The later posture submissions at ticks 34,139 and 34,143 call the existing `railObserver.read(player, leg.vehicle)`. Their returned Reading already contains `ridingVehicle`; the reporter copies its clock/fleet/client-visibility values but omits that riding result. The full report therefore cannot recover those later authority values. The posture read evaluates `leg.vehicle` inside the original server lambda, unlike nativeWait's submission-time captured argument. Any future witness must preserve that distinction.

## Controller retention still leaves the relevant decision state unknown

CI's complete report/log replay `9196aa461777aad693f04e61a060217d4ef16a70` confirms:

- Four supported-approach values are first occurrences of their phases, under the six-phase bound.
- Three rider-input values are first occurrences, under the five-phase bound. The relative-motion record has three ordinary input requests; it is not a packet or admission result.
- Boarding decisions retain samples 108–123 of 123, under the 16-row history bound.
- Posture history retains samples 22–29, plus the three named first-event records.
- The report contains no metro fresh-rail-window receipt, native protocol section or movement section.

All retained controller values match the corresponding complete original log records. The report adds no current path index, height-changing-approach flag, prepared/release identity or guide phase at the original local-riding check or selected-null-before-clear branch.

The selected-null branch's application of the original waiting-anchor height check after clearing approach fields is established source provenance. It does not establish the cause of native local riding loss or justify removing that safety check.

## The verifier's first traceback line does not identify a schema defect

The pinned `verify_modern_smoke.py` source at lines 71–73 contains one condition:

```python
require(result.get("schema") == 1 and type(result.get("schema")) is int
        and result.get("status") == "passed" and result.get("error") is None,
        "The modern-world run did not finish successfully.")
```

The original traceback displays the first line of this statement. It does not isolate its first conjunct as the failure.

For the preserved report, the schema conjuncts pass. The status comparison is false, so the compound condition fails and its error getter is short-circuited. The report independently contains a non-null height-loss error. This is a static projection of the retained values through the exact source condition, not a replay or newly measured identity of the verifier's earlier input bytes.

The executed journey verifier uses `foundation.EVIDENCE`, which resolves to `addon/build/modern-test-world/modern-evidence`, and the workflow supplies no different evidence path. The subsequent `--collect-only` uses the same directory and delegates to the existing client collector. That function reads bounded log/crash tails and writes only `diagnostic-<source>.txt` files. It does not read, stage, copy or rewrite `result.json`. The upload retains that directory.

There is no source-supported staged-record substitution or collector schema rewrite to explain. The exact earlier verifier read was not separately hashed, so no earlier byte-identity measurement is manufactured. Root's earlier log-only receipt remains an accurate record of what was then known; the recovered report now supplies the missing data.

## Supported next action

The remaining useful change is observational and requires separate root review. The smallest authority publication would retain the exact already-used requested argument and the already-returned posture Reading's riding result, alongside its existing timestamps. CI's separate scalar-only proposal addresses the missing controller fields at the original local-riding and selected-null-before-clear points.

Neither requires a new world query, scheduled probe, future polling, join, extra native call or altered result. They still would not independently identify a packet/admission or local-clear cause. All original actor, vehicle, ticket, input, support, admission, height, clock, deadline and cleanup behavior remains required. No implementation, source mutation or new runtime is authorized by this analysis.

## Durable verification

Own literal/source binding `92b25fca55810cf7464f93d5d93eeefbf0bdf601` contains the exact report prefix, original failure/traceback lines, 13 complete source spans and an embedded reproducible 46-check static proof. Native's independent 601-check package retains the entire 125-row subtree and request/publication semantics; CI's 41-check receipt binds the complete retained controller/log correspondence.

All three reviews use the preserved current episode. No original or retained-copy endpoint, verifier/JVM/native execution, source/ref mutation or speculative repair was performed. The exclusive decode slot was released after complete preservation.
