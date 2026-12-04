# Completed public AIR identity and native fleet persistence

This is a source and original-evidence review of the failed full journey at
`0ecd167e156963dcc1243e7fac1c369b27d8baa6` (the tested merge tree equals the
`0ca29a8f` candidate tree). It changes no production code, fixture, verifier,
native state, timing or acceptance result. No JVM was run.

## Finding

The original runtime completed the passenger flight, charter and save/reopen.
Its unchanged strict verifier failed because the earlier public passenger
aircraft was absent from the fleet captured at the final save. The original
native observations show that absence before saving: aircraft
`-5771424180040760284` remained present at server tick 48694 and was absent by
48795; the save occurred at 58882. The saved and reopened sets contain the same
five identities. This failure is not evidence of an identity lost during
serialization or reopening.

The exact pinned MTR implementation permits public aircraft identities to end
after their circuit. `Siding.simulateVehicles` first simulates each body, keeps
one off-route depot occupant, and removes additional off-route occupants from
its current `vehicleIdMap`. It can create a standby body after the departing
vehicle clears the depot. The tested first-party configuration permits two
vehicles per AIR siding and a nonrepeating circuit. The current map is what
`iterateVehicles` exposes and `serializeFullData` saves; it is not an archive
of every aircraft used earlier in the session.

The missing aircraft's recorded circuit was 297,662 native milliseconds. The
sampled transition from initial idle to on-route occurred between ticks 42716
and 42817. Its disappearance occurred between 48694 and 48795. Those bounds
permit a circuit duration of 293,850–303,950 native milliseconds, containing
the recorded circuit length. Its standby sibling remains in the same siding.

**No removal callback was captured.** The source and timeline are consistent
with native circuit completion and duplicate depot-occupant retirement; they
do not identify the exact executed removal branch. Other removal conditions
exist in the native method. This review does not convert that consistency
into an observed causal trace.

## Appropriate proof boundaries

1. **Paid journey identity:** require the genuine booked/boarded body, matching
   native route/platform/model and authenticated rider, throughout the actual
   travel and original native arrival. A missing body while the trip is active
   must not be accepted as arrival or replaced by another vehicle. Retain all
   fare, doors, distance, movement, clock, timetable and deadline checks.
2. **Saved current fleet:** require exact equality between the authoritative
   fleet captured at save and the fleet observed after the same-world reopen.
   Retain the original ticket identities, arrived outcomes, paid balances and
   zero-duplicate checks. Do not substitute a cumulative historical fleet for
   the actual save snapshot.
3. **Completed public AIR history:** final-snapshot membership is not a native
   lifetime guarantee for an earlier completed flight. Any correction should
   require positive contemporaneous native identity/arrival evidence; merely
   accepting a missing ID or trusting a self-declared receipt is insufficient.
   No change to production fleet capacity or native retirement is justified.
4. **Private charter:** the original `PrivateAirService` contract is one direct
   exclusive paid flight on an existing public aircraft. It explicitly grants
   no permanent title to that siding identity. Boarding binds the exact booked
   ID; disappearance while reserved triggers ordinary cancellation/refund;
   arrival or cancellation ends the reservation and clears renter/guest state.
   The charter receipt and terminal ticket history survive; perpetual physical
   retention of the completed public body is not promised.
5. **Purchased aircraft and road vehicles:** retain their stronger ownership
   contract. `PrivateAircraftService` purchases a durable registration/native
   UUID pair, restores the exact UUID, captures native components on storage,
   and preserves owner/model/identities when copying state. The existing
   journey verifier requires all three owned aircraft registrations, native
   UUIDs and saved-data hashes to survive reopen, with zero duplicates and
   exact helicopter identity on recollection. This public-aircraft lifecycle
   finding supplies no exception to those checks or to the purchased bus and
   other owned road-vehicle persistence checks.

Surface train/ferry sidings currently use max-one capacity. This review does
not propose broadening their verification or changing their generation,
dispatch, persistence or movement rules.

## Binding and reproduction

`review.json` binds the original result, the exact relevant first-party blobs,
the native time samples and method-level findings. `native-source-manifest.json`
binds five class members to the exact 110,673,298-byte dependency with SHA256
`ff2b753d03f2bcc000d053a9014e4250c8ba720daa9b69b6899fe7dc26be1efa`.
`native-bytecode.txt` is derived disassembly including bootstrap targets,
not runtime stack or removal evidence. Branch operands are relative bytecode
offsets. `extract_native.py` reproduces those two files with Python and
`jawa==2.2.0`; it refuses any JAR that differs from the committed size/hash.

The failed original artifact is 15781143975, run 47210930214, job 144627804838,
19,187,631 bytes, SHA256
`41970a0e8494b11b5102d22cf7a620297c2e8d4d2ef8343b0484ee5eb90a4b87`.
The client evidence owner independently downloaded/replayed it. This audit
reads that restored original report and does not claim another download,
visual review, native execution, successful strict verification or final-tree
qualification.
