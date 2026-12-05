# Native rail admission boundary source handoff

This is a default-off observation component on exact f205fd1c8b3f6332983616c77af81b6957345a85. It contains six source files: three replacements and three additions. It changes no Transit/controller code, production guard, native operation, clock, input, actor, geometry, timetable, ticket, or acceptance bound. Root composes the separate controller component, shared build forwards and isolated workflow.

## Observed boundaries

The unchanged native start callbacks supply original arguments, before/after fields and actually returned canMount/boxContains values. The unchanged movement mixin already passes clear site 0 and site 1 immediately after the two original ridingVehicleId writes; only the new rail profile distinguishes their labels. No Ferry floor/clamp detail is enabled.

A new guard bridge observes the original Optional.orElse ordinal1 result and original VehicleRidingEntity.isOnVehicle return. The existing original allowPacket/reject path and operand order remain intact. An unevaluated on-vehicle predicate stays unobserved. Actual rejection messages are retained only from the original reject arguments; multiple original rejects have a count and last reason.

Root explicitly expanded the initial selected-only ride proposal after reviewing the retained native body: the new authority wrapper observes both original Simulator.ride(UUID,long) and Simulator.stopRiding(UUID), sharing the same two first/latest mutation roles and two active captures. It requires the current selected context, exact already-observed Simulator reference and armed UUID. A ride retains its actual vehicle argument even when different from the selected vehicle. A stop row has only its actual UUID argument; zero is not used as a missing vehicle sentinel. The retained eleven-byte ride body puts the mapping, and the ten-byte stop body removes it. Neither a call nor normal return proves originating-packet correlation or continuing authority.

Only one opaque Simulator reference is retained, learned from an already-returned original guard result. A different reference in the same context marks binding ambiguous and disables matching. Context change, invalid selection and finish release it. No lookup or native map query is added. Pre-binding mutations, different/ambiguous receivers, dropped contexts and observations after close remain unavailable.

## Retention and exception fidelity

Two latest selected contexts each hold 24 fixed role references. Repeated begin/return rows coalesce by their scalar call identity. There are at most two pending scalar captures for each of nine method-call kinds; the two clear kinds complete synchronously under the observation lock. Parent empty START and ADMISSION masks follow actual nesting even when no record is admitted. This is not a claim that native stack depth is two.

All original calls remain outside observation locks. Child lock acquisition is only parent-to-child; the child never calls the parent. New native wrappers call the original once and preserve its normal/abrupt path. No-throw completion/cancellation guards handle null, refused, closed and late tokens. The retained field named ride_binding_unavailable counts matching-UUID entries for both mutation operations when the receiver binding cannot be used; its historical label does not imply that those entries were all ride calls. Context changes or closure abandon pending capture without resurrecting it.

Records and snapshots contain immutable scalar maps/lists or fixed-column compact JSON-array text. Missing columns are null; normal, abrupt, unobserved and observed_write are distinct. Context truncation is evaluated from the already-held original journey/model strings. The old parent's own truncation behavior is unchanged.

## Validation and limitations

The 616-check static source proof reconstructs all 28 indexed spans and 25 unified hunks both ways, preserves 45 complete protected declarations and all original public entry signatures, and checks 20 exact source/native-body spans against 33 complete inputs. It binds the existing ordinal 0/1 caller bodies, eight original guard Optional sites, the unique on-vehicle site and exact put/remove descriptors.

The separate 1,743-check static serialization projection populates all 48 distinct role records and every source-known field. Actual-depth ordinary output is 32,238 bytes. Full-width-counter output 34,212 bytes and deliberately escaped text 148,560 bytes exceed the unchanged 32,768-byte guard and are refused; the fallback is 359 bytes. A complete preserved earlier Ferry protocol value plus the new ordinary component is 121,126 bytes under the unchanged 131,072-byte parent guard. That is a conservative data union, not a claim that the mutually exclusive profiles execute together. Arbitrary other old-record growth or text is still subject to the runtime refusals.

These are source/text checks and a static serialization projection, not Java compilation, Gson execution, installed Mixin application or native acceptance. Saved native bytecode and release-linked MixinExtras sources are not a fresh f205 installed-bytecode attestation. The earlier failure remains unresolved; observations are not a repair.

## Immutable bindings

- Source map: 5f814ae2a7a624b330a32f03c44bd8dca43d81c5
- Full indexed derivation: fc2224234828b0e2c39bd107cdf74928b4de7f32
- Full unified patch: 6246c0684d83437bf0472f59ed0b27e9896e1f64
- Author checker/proof: 4a1b64c395c4583e805ad4fa280dc0eec3d6a8fe / 2cd4f21c7831ef61ca713f8b26236fa4c6834d4c
- Full input manifest: 85fda45ddf00a19caa7c5196994b0ecf88529c61
- Source/native literal binding: 4fdd72600409871728e11e958f3cc714ce587d52
- Projection script/proof: eef8898f7e507c152e42f7aa9e9a523405666538 / 3dd16b0a6f8cf9ec5cab39211102fc8e54589131
- Root approved put/remove scope adjustment: 62f44cce0604538a286f8e4479b465caf25712c1
- Root shared forwarding derivation: 27eab58e68a249b5aeb2782685e5b0a598ca9db7

No original endpoint, ref, tree, branch, native execution or launch was performed by this source author. Independent source review and root's concrete composition/hosted gates are separate.
