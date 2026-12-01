# Native encounters, rewards and population acceptance

## Ownership and the two rank scales

The original Phase 3 baseline candidate retains SLR 1.3.3 and the pinned Hunter Society binary as
owners of dungeon instances, raid parties, guild deployments, rewards, equipment,
injuries and the daily society simulation. The addon projects earned human power
into the existing character and lets those owners consume it. It does not pay a
second raid reward, create replacement currencies or install another raid loop.

**Human rank and native gate threat are separate scales.** Human NPCs use
E, D, C, B, A, S, SS, SSS, EX and X, with X as their absolute ceiling. The pinned
native gate API uses numeric threats 1–9, labelled E, D, C, B, A, S, SS, NATIONAL
and GOD. The last two are existing encounter labels; they do not give an NPC a
God rank or the player's beyond-X progression. Do not rename those external API
values to SSS/EX or assume that their ordinal numbers describe a human rank.

A squad's **actual native numeric power** is compared with a gate's required
team power. Registered rank, team size, composition, readiness, finances and
native access rules still apply where the native owner requires them. The
registered label alone is not a promise that one Hunter can solo the corresponding
gate. The same native powers drive selection and simulated raid success; no value
is scaled to the player's current strength.

## Exact pinned native encounter and resource table

| Native threat | Label | Team power | Successful NPC mastery XP | Crystal item tier | Reserve | Base crystals per mining cycle |
| --- | --- | ---: | ---: | --- | ---: | ---: |
| 1 | E | 1,100 | 90 | E | 32 | 1 |
| 2 | D | 2,100 | 160 | D | 48 | 1 |
| 3 | C | 3,800 | 300 | C | 72 | 2 |
| 4 | B | 6,800 | 560 | B | 110 | 2 |
| 5 | A | 12,000 | 1,000 | A | 160 | 3 |
| 6 | S | 21,000 | 1,700 | S | 240 | 4 |
| 7 | SS | 34,000 | 2,600 | S | 300 | 5 |
| 8 | NATIONAL | 55,000 | 4,000 | S | 380 | 6 |
| 9 | GOD | 90,000 | 6,500 | S | 480 | 8 |

These are the real `HunterProgressionRules`, `EconomyBalance` and
`GuildStorageManager` contracts, not a new addon economy. Failed-raid base
mastery XP is `max(20, round(success XP × 0.35))`. The native relative-rank bonus
and native mastery aptitude multiplier then apply. Guild XP is a different native
balance: live deployment rewards are 200, 500, 1,200, 3,000, 8,000, 20,000, 35,000,
55,000 and 90,000 for threats 1–9. The addon does not convert those guild points
into Hunter XP.

Only the six native mana-crystal item types exist here. Their native unit values
are 10, 20, 60, 180, 320 and 640. Higher threats increase reserve and yield while
still using the real S crystal. Mining additionally applies native crew efficiency,
operating costs, finite reserves, storage capacity and accidents. A table value is
not an unconditional grant of that many items or that much money.

Native entity drops are another existing path. For example,
`DungeonMobLootDropProcedure` chooses crystals from actual SLR entity types;
several named bosses guarantee a native crystal, while common dungeon monsters
use random drops. Normal entity drops, native guild income, guild XP and Hunter
mastery must retain their distinct native owners. The native loot fixture kills
an actual wounded Goblin King through the managed-NPC damage path, observes the
real `LivingDeathEvent` credited to that independent NPC, and requires the actual
one-item `sololeveling:mana_crystal_a` entity that SLR spawns. It never invokes a
loot procedure or inserts an item. Repeated damage to the dead enemy cannot pay
again. SLR's separate Goblin King player/tamed-owner boss-clear notification does
not treat an independent NPC as a player; this crystal proof is not an automatic
gate-clear claim. Rendered enemy/death/item evidence remains a separate gate.

## Content and scaling boundaries

The installed SLR stack supplies physical E–S gates and its existing dungeon and
boss assets. Hunter Society's higher-threat numeric/economy APIs accept 7–9 and
its high-rank selector understands those inputs. Its ordinary abstract guild raid
selection still chooses threats 1–6. Dungeon Expansion `0.34.1-beta` is already
installed and pinned in this pack, and Hunter Society retains its native optional
compatibility bridge. These fixtures exercise the numeric/reward APIs, not a
physical high-threat dungeon-generation run. Passing the 7–9 API tests does not
prove a NATIONAL/GOD dungeon was generated or a new boss asset was added.

The native `DungeonMobLevelAdapter` supplies explicit instance/encounter/marker
identity, mob roles, requested levels and stable attribute modifiers for supported
runtime encounters. Its scaling method also heals the mob to its new maximum;
it belongs at initial spawn, not in a repeated difficulty-refresh loop. Preserve
that native instance and spawn ownership when connecting future content.

Human growth preserves each native innate baseline and scales it by
`2^(current human rank − awakening human rank)`, then native mastery, equipment,
condition and caps apply. Existing exceptional S characters enroll as SS at
13,000 innate power, SSS at 34,000, EX at 90,000 and X at 240,000. These enrollment
thresholds and personal growth bands are not the gate-team thresholds above.
Different classes and native baselines can overlap in effective power; evaluate
encounter suitability using the numeric value rather than silently replacing
frozen growth curves or assigning a new rank from a gate ordinal.

The pinned presence adapter uses square-root numeric-power scaling and caps
physical health at 2,048, attack damage at 260, armor at 60, movement speed at
0.62 and knockback resistance at 0.98. Native fatigue remains 0–100. Higher human
power cannot be assumed to produce unlimited health, speed or one-hit damage.
Those inherited caps and the custom-family fatigue costs are release balance
choices to evaluate with actual encounter results; changing them requires an
explicit reviewed balance change and appropriate persistence migration.

## Native completion and failure contracts

`GateOperationsManager.completeDeploymentForGate` and its missing-gate fallback
reach the same native completion owner. It records each member's raid/win and
native mastery, native guild income/reputation/XP, the existing operation history,
and then removes the deployment. The addon award observer consumes the committed
native counters once. Repeating completion after removal cannot replay money,
mastery, growth or history. This is separate from crash-atomic transactions across
several native save files.

The native failure path records losses, reduced native mastery and injury/recovery;
fatality is controlled by the caller's existing native contract. A failed raid does
not acquire success income. Native equipment is assigned and drawn by
`HunterEquipmentManager`; earned growth and replacement presences preserve its
saved weapons, quality and numeric bonus. Growth does not manufacture an equipment
upgrade or reroll a valid native loadout.

`NativeSocietyEncounterGameTests` checks the exact external tables, high-threat
team selection with earned numeric strength, real native completion and its repeat
guard at threats 1/6/7/8/9, native failure/injury, equipment preservation and finite
E–X physical stats. These fixtures use existing native API paths; the fallback
completion test does not claim that an automatic boss-death trigger was exercised.

## Sustained loaded and offscreen workload

`NativeSocietyPopulationGameTests` uses its own isolated GameTest batch:

- 48 actual loaded Hunters, matching `MAX_MATERIALIZED_GLOBAL`; 12 squads each
  contain native Mage, Healer, Fighter and Tanker roles with the four baseline cohort
  families. B-rank, native level-61 fixtures provide a repeatable workload.
- 24 actual hostile mobs, replaced only after death/removal to sustain combat.
  The fixture never calls the custom casting engine, grants guard energy, resets
  a defensive cooldown or refills Hunter fatigue/health.
- 1,024 additional native offscreen records, enrolled by the ordinary bridge at
  no more than 32 records per tick. Reconciliation must not create activity XP.
  The regional observer separately registers at most 16 identities per tick;
  all 1,024 offscreen and 48 loaded native UUIDs must be reconciled to the same
  country ledger without duplicate character records.
- 120 warm-up ticks and 1,200 active server ticks. The real native AI, defense,
  healing, custom powers and presence reconciliation run throughout the active
  interval. Natural guard credits and actual cooldown advances are observed.
- A finite arena is prepared and loaded by the fixture. Native behavior may add
  no extra forced chunks. Vanilla item litter is periodically collected so the
  benchmark measures the stated combat workload rather than unbounded drops.

Hard gates require stable one-character/one-presence identity, all 48 participants
remaining materialized, finite resources, at most 12 constructs and four timed
states per Hunter, shared local caps of 256 constructs/128 effects and the existing
512 global runtime cap, and full owned-effect/profile/ticket cleanup. The benchmark
also explicitly executes one existing native daily society cycle and reports its
cost separately. Hunter Society's daily pass is synchronous across the population;
this test does not relabel that upstream work as budgeted. The growth sweep also
copies the native ID collection before its bounded per-profile work.

`HG_POPULATION_BENCH` emits a compact JSON result into the collected native CI log:
actual sample counts, p50/p95/max tick milliseconds, the separate daily-cycle cost,
peak entities/effects, native guard credits, family cooldown advances, regional
registration counts/budget and invariant results. Timings describe that exact runner, pack and workload. They are not a
universal 50 ms tick promise, GPU/FPS measurement or maximum safe population for
all worlds. Candidate test results and the rendered mixed-encounter evidence are
recorded only after those gates execute on the candidate source revision.

## Countries and the original baseline scope

The country implementation in [COUNTRIES_REGIONAL_SIMULATION.md](COUNTRIES_REGIONAL_SIMULATION.md)
provides persistent configurable national/capital/regional-city records,
nationality/residence independent of guild membership, governments/Associations,
laws, public rankings, migration, diplomatic cooperation and native emergency
response policy. Native dispatch tests exercise the real emergency manager and
its strongest lawful team, saved operation attribution, replay guard, and
unreadable-policy deferral without consuming an open incident.

[PHASE3_ACCEPTANCE.md](PHASE3_ACCEPTANCE.md) maps the original baseline scope to
its required exact-source tests: mixed native squads, visible registered ranks,
real NPC Goblin King death/native crystal drop, sustained loaded/offscreen and
regional work, native screens and save/rejoin. The existing Sans/Kinetic probes
remain complementary evidence for their own guards/casts. All 74 starter kits
from the other development lane are preserved and have their own combined-source
matrix/gallery gates. The later Phase 3.1–3.15 additions remain planned; these
encounter, country and workload contracts do not complete those expanded systems.

Physical Lost Cities infrastructure, connected roads, rail/vehicle/public
transport services, civilian traffic and newly selected boss mods remain in the
accepted Phase 4 plan. Individual additional power kits and resource-pack assets
retain the parallel Phase 2.5 handoff. A passed native API or fallback-completion
test never counts as evidence that a new physical dungeon or automatic
instance-boss completion path has been built.
