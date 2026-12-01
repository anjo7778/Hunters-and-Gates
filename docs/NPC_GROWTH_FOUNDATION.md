# Human hunter growth foundation

## Ownership and scope

This branch is a parallel Phase 3 workstream; the power engine, ability
definitions, visuals and external asset acquisition remain independent. It adds
an immutable domain model, identity-keyed server ledger, native SavedData
serialization, and unit/GameTests. There is no new player level system,
native NPC mutation, client UI or awakening distribution.

The ledger is not connected to native NPC entities or event producers yet.
Do not advertise autonomous progression as playable on the basis of storage
and domain tests.

## Rank and potential

Human NPC ranks are E, D, C, B, A, S, SS, SSS, EX and X. Player-only
transcendence remains outside this type. Distinguish:

- Awakening rank: the original rank.
- Current rank: the hunter's current earned strength.
- Registered rank: the last authoritative public evaluation, which may lag.
- Unlocked ceiling: the currently accessible growth band.
- Potential ceiling: the fixed private absolute limit assigned at awakening.

The invariant is awakening <= registered <= current <= unlocked <= potential <= X.
A common family can have X potential and a rare family can have low potential.
Neither the player's strength nor the rarity of an NPC's family enters the
growth rules. No world-wide scaling to the player's current rank.

Training awards must be verified by the eventual authoritative society adapter.
They advance current rank within unlocked capacity; points cannot overflow or
bank at a locked ceiling. A reawakening can unlock one more band within the
original potential but does not grant rank or reroll the ceiling. The one-band
step is a provisional balancing choice, not a final distribution. The curve is injected, not a fixed global XP table. A hunter's exact nine
nonterminal rank thresholds, curve ID and positive maximum award per event are
frozen and stored with the identity. Award values, curve, starting rank and
potential distributions are deliberately not yet chosen.

## Persistent identity and reward contract

The ledger is indexed by an authoritative UUID, not by display name, entity
position, dimension or power family. Repeated registration returns false and
leaves the original entry unchanged. The server adapter must prove that this
is a new, eligible native hunter identity before registration; a missing
record for an existing hunter is an error to reconcile, not permission to
reroll. There is deliberately no automatic entity-join listener.

Each verified training, reawakening or reassessment event must carry the next
positive contiguous sequence for that hunter, starting at 1. A stale sequence
is ignored, a gap is rejected for ordered retry and an oversized training
award is rejected without consuming its sequence. An accepted event consumes
its sequence even at a growth ceiling. The server event producer must allocate
and persist sequences exactly once for authoritative outcomes, and reuse the
same sequence for retries. This high-water mark is not an authentication
mechanism or a substitute for a transactional event producer. No client
packets or public commands can award training or unlock capacity.

The native storage adapter uses the overworld's SavedData under
`data/huntersgates_npc_growth.dat`, shared by all dimensions. It saves schema
1, canonical UUIDs, explicit rank names, partial training, exact curve and
last accepted sequence. Successful registration or event application marks
the data dirty. Invalid ranks, missing/wrong-typed fields, duplicate IDs,
invalid thresholds, impossible progression, and unsupported schemas fail
closed. An existing unreadable save is not silently overwritten by an empty
ledger. Save timing is Minecraft's normal world-save lifecycle; the future
event producer must coordinate its durable event journal with those saves.
Deleting or externally restoring an old world file is not handled by the
sequence check alone. No real-world crash/restart or upstream identity
migration is certified by the initial roundtrip test.

The registry is lazy and does not change existing worlds simply by loading the
addon. Private entries and curves are server-only; only the registered-rank
projection is intended for later public UI. No power family or native stats
are changed by the ledger.

## Integration prerequisites

1. Inspect the pinned SLR and Hunter Society NPC entity types, identity,
   rank and persistence APIs. Determine which progression state is already
   owned by the existing mods; bridge it rather than creating a competing rank.
2. Choose stable server-owned identity and one creation/restore path. The
   potential must never be recomputed after creation. Use explicit stable
   rank IDs, not enum ordinals, in any future versioned storage format.
   Decide how to handle corrupt or missing data and legacy hunters without
   rerolling existing identities. Test death, unload, reload and replacement.
3. Map extended ranks to native rank/stat/encounter/loot APIs without silently
   clamping or modifying player progression. Apply rank-related stats through
   one authoritative adapter.
4. Accept training, survival, raid and reawakening events only on the server,
   with deduplication and bounded rewards. Avoid repeatedly rewarding idle,
   repeated or offscreen actions. Reserve capacity unlocks for eligible
   verified reawakening events; the domain method is not a public command.
5. Publish only the registered rank through the public status projection;
   private ceiling, progress and unlocked capacity are server-only. Actual
   strength can be demonstrated through combat; reevaluation must be explicit.
6. Connect the eventual power-family catalogue by stable family ID. NPC power
   use must use the shared ability engine, validated targeting and resource
   budgets rather than a player-only SLR executor.
7. Simulate far-away hunters using bounded aggregate outcomes and a scheduled
   work budget, not per-tick combat for every citizen. No offline growth while
   a singleplayer world is closed. Use the same growth invariants in either
   simulation mode.

## Evidence

The original seven domain tests passed the Phase 3 branch's addon CI and the
pack compatibility workflow. The new six ledger unit tests cover stable
identity, replay and gaps across snapshot restore, caps, rejected awards,
immutable curves and sequence exhaustion. Two native GameTests exercise actual
Minecraft SavedData disk serialization with a fresh storage instance and
malformed records. These new tests must pass the current branch CI before they
are reported as verified. A disk roundtrip is not an actual NPC save/rejoin
or crash-recovery test. Native identity, gameplay event authorization, rank
mapping and AI integration remain pending. The pack pin remains unchanged.
No new release is implied.
