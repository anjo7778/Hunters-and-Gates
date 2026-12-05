# f205 complete-report native authority interpretation

**Decision: the recovered report does not establish an admission or local-clear cause, and it does not justify a behavioral correction.** It confirms the existing platform-height failure and a sequence of completed timetable observations without a retained nonempty riding acknowledgement. It also identifies an exact, already-computed authority value that the posture reporter currently discards. Publishing that value would require no additional authority query.

This complements the controller/freshness analysis owned by Client and CI. It does not replace their report-preservation receipt, infer an earlier episode's cause, or treat native Gradle exit success as fixture acceptance.

## Exact original and scope

The complete original report is **63f237eb219c2a8ddf7fd28394be14197a270c58**, 767,794 bytes, SHA-256 af0ef67e9492e00757154e08e877066fc9b9e4812d25f3e5cbc0009b0c526314. I fetched this saved Git body once, rehashed it completely, then interpreted it. No original log, ZIP, retained copy, native runtime or source mutation was requested.

The original source is f205fd1c8b3f6332983616c77af81b6957345a85. The report has integer schema 1, status failed, nonnull platform-height error, and current step “walk through the actual native open doors for metro_transfer leg 1”, recorded at 2026-12-05T13:29:01.480910513Z. This is a failed fixture report, not evidence of a schema-format failure.

Exact current source bindings are Transit 3e85d43bf1396765eb5caf9db348184867248830, NativeTimetableObservation 146847ae46ff09d739fa357ed28f76659174cc56 and WorldSmoke 6a5ec0ddbdc4179ba86cc8b8fc0a4601d8e58aa6. All three complete bodies match the actual f205 narrow directory. Native map semantics use the already-retained instruction binding 30b175b7ec5d26aaae7479177706d2f1bbaee8d5 / a997bff08227a2f61d37b54ad8710eca0ba5a935; this is not a fresh installed-bytecode attestation.

## What the complete timetable record establishes

The entire native_waits.metro_transfer subtree is retained in the evidence selection, including all 125 progress rows. It reports TRAIN policy finite_native_train_rotation_v1, origin -5487248470031591103, destination 4616576468591111311 and route -198766831421999288.

| Quantity | Exact retained value |
|---|---:|
| Entry server tick | 29,090 |
| Entry native milliseconds | 1,796,476,902,896 |
| Original frozen budget | 2,207,100 ms / 44,142 ticks |
| Original native deadline | 1,796,479,109,996 |
| Completed progress / schedule revalidations | 125 |
| Latest retained native-wait server tick | 34,121 |
| Latest native milliseconds | 1,796,477,154,446 |
| Latest observed wall elapsed | 251,532 ms |
| Native elapsed entry → latest read | 251,550 ms / 5,031 ticks |
| Native deadline remainder at latest read | 1,955,550 ms |

Every retained progress row has exactly the four fields server_tick, native_millis, wall_elapsed_millis and riding_native_vehicle. Every riding string is empty. All native millisecond deltas exactly equal the retained server-tick delta times 50. The list is below the original 4,096 observation guard; it is the complete serialized consumed-progress list, not a census of every server submission or every native read elsewhere in the fixture.

No boarded_native_vehicle or boarded_server_tick is present. The latest four completed native-wait reads are at ticks 33,999, 34,039, 34,080 and 34,121, all with empty riding strings.

This episode ended on the original height assertion while substantial native schedule budget remained in that latest snapshot. That fact does not justify widening a bound or suppressing the assertion.

## An empty string is not an unconditional false native predicate

NativeTimetableObservation.read computes:

`requestedVehicle != 0 && simulator.isRiding(player.getUUID(), requestedVehicle) ? Long.toString(requestedVehicle) : ""`

The original short circuit produces the same empty result when requestedVehicle is zero and the native predicate is never invoked, and when a nonzero request's original predicate returns false. Reading and the serialized progress rows do not retain the requested argument or an evaluation flag.

Transit's nativeWait captures `long requested = leg.vehicle` before its original server.submit and passes that held value to the original read. The leg starts with the ordinary zero-initialized field and receives a selected vehicle before guide input. Consequently the early preselection rows must not be described as 125 false authority checks.

The selected-door and retained local-rider events identify **512077303303659798**, car 0. The first selected-door phase is client tick 33,980. The local-riding-unacknowledged, ordinary-rider-input and relative-motion phases are client ticks 34,114, 34,115 and 34,118 respectively, and each carries an empty last_authoritative_riding_vehicle. Those values establish the selected body and the last acknowledgement known to the controller at those observations. They are not a serialized per-submission argument trace and do not establish continuous nonadmission between reads.

The retained native isRiding method compares a UUID-to-vehicle map value with the requested vehicle. Neither the visible client body nor the server's client-visibility registration is that map result. The final visible-body record and door_multiplier=-1 therefore cannot substitute for an admission verdict, prove a rejection, or prove a packet was delivered.

## Later posture reads contain a result that is currently discarded

The latest native-wait row is tick 34,121. The separate first-wait-drift posture read is tick 34,139 / native 1,796,477,155,346. The height-loss posture read is tick 34,143 / native 1,796,477,155,546: **22 server ticks and 1,100 native milliseconds after the latest serialized native-wait row**.

The later posture reads are real additional NativeTimetableObservation reads. Transit1540 calls:

`leg.railObserver.read(player, leg.vehicle)`

inside the original server submission, before the original railServerPosture call. That returned Reading contains ridingVehicle. But the publication at1503–1506 copies its tick, native milliseconds, fleet and client visibility, and then the posture fields; it never copies reading.ridingVehicle(). The full report therefore cannot reveal the authority result already computed for those later samples.

The two argument-timing rules differ and must be preserved by any future observation: nativeWait captures leg.vehicle before submission; the posture lambda evaluates the volatile leg.vehicle at server execution immediately as the original read argument. Moving the latter field read to submission would change the observed input. Any added scalar receipt should capture it once at its existing evaluation point.

Reading is also not an atomic native snapshot. Its native clock value is read before the schedule/fleet scan, its riding predicate is later, and serverTick/observedAtNanos are read afterward; client-visibility collection follows during construction. These fields provide the original Reading's ordering and timestamps, not the exact CPU instant of the isRiding invocation.

Finally, observeRailBoarding is consumed before nativeWait in walkIntoVehicle. Its height-loss require can therefore throw before the next nativeWait completion is consumed. Terminal report publication does not turn the previous native-wait row into a fresh terminal authority sample.

## Residual discriminator and source decision

The complete report has no native_rail_protocol_observation section. Current f205 did not enable that profile. The report supplies no original packet-send result, exact allowPacket verdict/evaluated refusal, numeric native local-clear site, or actual Simulator.ride invocation/return. The separately recorded native local relative movement remains distinct from server authority.

The smallest missing-data publication is now concrete: retain the exact already-used requested argument and the already-returned Reading.ridingVehicle from the existing posture observation, alongside that Reading's existing timestamps. When the captured request is nonzero and the read returned normally, the original expression supplies the native predicate result without a new query. It would reduce the gap at the 34,139/34,143 samples. It still would not identify why a packet was rejected, why local native state cleared, or whether a specific packet caused a later native update.

This is a proposed observation, not an implemented correction. Root and CI were notified to keep the existing scalar proposal frozen until review. The separate design-only native boundary proposal dd6aea27ce1d8e82bdb0e8fff5d60db50bb245eb remains conditional on root choosing the unresolved native boundary after this report analysis. No actor, pose, floor, timer, input, deadline, admission, packet or cleanup change is cleared.

## Reproducible evidence

- Ten complete saved inputs: d7369fb9cb679d5610c44c9e6dfca8bad4429346
- Entire metro native-wait value, exact relevant report subtrees and thirteen complete indexed source spans: 03c558079413b6d3eafa45bb14b11bf2b30b955f
- Static checker: c9fce126f5a0debe3df9612e1b39bb1cc42423d3
- Exact **601-check** result: 23b8cd9afb4359a0aa7775fa26b8a76ce3f8f1b8

The checker verifies every retained progress row's shape, value and clock relation; exact whole report-subtree equality; complete input hashes and actual source paths; and the original request/evaluation/publication distinction. It performs no reader replay, native simulation or causal reconstruction.
