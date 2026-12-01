# Human hunter growth foundation

## Ownership and scope

This branch is a parallel Phase 3 workstream; the power engine, ability
definitions, visuals and external asset acquisition remain independent. It adds
only an immutable domain model and rule tests. There is no new player level
system, native NPC mutation, client UI, awakening distribution or save format.

The model is not connected to Minecraft entities yet. Do not advertise
autonomous progression as playable on the basis of these rule tests.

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
step is a provisional balancing choice, not a final distribution. The curve
is injected, not a fixed global XP table. It must be stable/versioned for a
stored profile; award values, curve, starting rank and potential distributions
are deliberately not yet chosen.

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

The unit-test suite covers progression, evaluation lag, locked ceilings,
reawakening, X cap, invalid state, large awards and public data separation.
Native integration and in-game behavior remain untested until the adapter
exists. The pack pin remains unchanged. No new release is implied.
