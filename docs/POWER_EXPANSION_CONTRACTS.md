# Complete-family expansion contracts

**Future policy amendment:** [Infinite Evolution](INFINITE_EVOLUTION_EXPANSION.md)
accepts earned NPC progression beyond X/God, selective earned Complete NPC
Authority in its future preset, and optional rare NPC Systems. It preserves
family eligibility, native ownership, saved world policy and actual trials.
Earlier ceilings/defaults below remain the current baseline until a verified
versioned migration implements that expansion.

Status: integration and implementation in progress. This is the contract for
the next source version; the active 0.4 starter release remains immutable.
The [accepted specification](COMPLETE_FAMILY_EXPANSION.md) supersedes earlier
universal-Authority and player-only-fragment plans. A starter, a design entry,
a stage marker, or compilation alone does not complete a family.

## Ownership and integration

The integration branch retains the native Hunter Society implementation from
PR #5 and the appearance implementation from PR #6. Their original branches
remain intact. All-family gameplay, native identity/policy/resource tests, and
appearance/resource/render evidence must pass together before publication.

| Data or decision | Authoritative owner | Power expansion's extension |
|---|---|---|
| Hunter identity, rank, hidden potential, native XP and fatigue | Native HGS profile and growth adapter | Reference the same typed `PowerHolder` and stable hunter UUID |
| Power availability, unique claims, reservations and odds | `PowerPolicySavedData` / `PowerPolicyServer` | Add validated additional acquisition; never create a parallel holder index |
| Player mana, cooldowns, skill learning and interface | Native SLR APIs | Learn only earned abilities, retain stable names/IDs and paid deadlines |
| Managed NPC casting | Native decision seam and fatigue commit | Tactical family choices share native pacing, reentrancy and eligibility |
| Acquired families and individual mastery | Player power attachment / existing native power extension | Immutable bounded portfolio; native rank/XP are inputs to capacity, never automatic mastery grants |
| Fragment instances, attunement and Authority grants | Existing world-power owner, with durable transaction records | Real item instance UUIDs refer to the same typed holder and native inventories |
| Cosmetics | Existing appearance attachment and cast snapshot | Shared formations carry an immutable owner palette; clients never decide hits |
| Facilities, property, auctions, guild news and economy | Main gameplay track | Explicit validated training/loot/trade hooks, no second inventory or currency |

## Independent progression

Each acquired family owns Beginner, Intermediate, Advanced, Expert, Master and
Transcendent progress. Hunter rank, awakening rarity, mastery and Authority are
independent axes. A weak E-rank can earn exceptional technique while retaining
its native energy and strength limitations. NPC human potential still stops at X.

Progress is evidence of authored challenges and useful training/combat outcomes,
not a second spendable XP pool. Evidence must come from successful server-owned
operations: rejected casts, self-hits, allies, temporary summons, dead targets,
replayed events and repetitive stationary spam cannot grant milestones. Challenge
records bound targets, encounter windows, cadence and counts. Facility providers
must attest their native identity and meaningful drill; a client packet cannot
declare a completed challenge.

The existing native-level-derived NPC stage is a legacy checkpoint. Migration
preserves that earned primary-family stage once; later native level changes must
not grant mastery to every family. New families start at Beginner. Lowering an
NPC effective cap suspends disallowed abilities and owned effects while retaining
earned progress, cooldowns and effects contributed by other sources.

## Ability IDs and Authority migration

All 223 starter milestone skill IDs and native names remain stable. The 74
`*_authority` IDs are retained. Noneligible families reclassify their old skill as
a high-mastery signature; they do not gain true Authority from its historical name.
Existing learned skills are grandfathered without silently granting an Authority,
new mastery, the System, native level, or God rank.

Initial true-Authority candidates are Sans, Time, Dimensional Manipulation,
Reality, Gravity, Creation, Destruction, Soul Manipulation, Probability,
Adaptation, Limitless, Vector Manipulation, Necromancy, Divine Energy, Ability
Theft and Copy. Eligibility and exceptional authored fusion routes are data-driven.
Fragment compatibility cannot create eligibility. Partial and Complete Authority
require distinct attunement/trials beyond Transcendence; possession alone grants
neither. The legacy System/level-100 gate is retained as migration evidence rather
than being treated as an automatic new-fragment grant.

NPC fragment discovery/ownership/trading and extremely rare Partial Authority
default on. Complete NPC Authority defaults off. Explicit Complete permission
does not grant the player's System or bypass X; beyond-X policy is a separate
decision. Availability, reservation, uniqueness, mastery and resource checks also
apply to copying, theft, fusion, artifacts and autonomous effects. Sans defaults
to player-exclusive with explicit NPC opt-in.

## Shared formations and safety

A formation is one server controller with bounded independently posed visual
nodes. Nodes are not separately ticking Minecraft entities. Server geometry,
charge phases, target selection, wall-clipped endpoints and damage determine the
client presentation. Cached client render instances reuse the licensed geometry
and jaw animation. Normal movement remains available during manual casts.

The first reference is a 4 by 6 wall of 24 Gaster Blasters. Planned geometries
include wall, crossfire, orbit, dome, tunnel and rain; firing modes include parallel,
simultaneous, sequential, sweep, converge and independent tracking. Shared victim
exposure and damage budgets prevent overlapping nodes from multiplying one hit
without bound. Existing actor/region/entity/effect limits remain enforced.

Manual burst capacity and persistent autonomy capacity are separate allocations.
Provisional mastery capacities are 1 / 4 / 8 / 16 / 32 / 64; Complete Authority may
reach 128 only after smaller formations pass actual rendered and server profiling.
Manual massive attacks remain manual by default. Autonomous behavior must choose
proportionate actions, honor mana reserves, protect allies, and yield to overrides.

## Acceptance

Per-family records distinguish design, implementation, server tests, rendered
tests, save/reload, counters, NPC policies, fusion, balance and performance. Every
new signature needs actual native casting and rendered evidence. Formation tests
record 1, 4, 8, 16, 24, 32 and 64 nodes, server tick timing, client frame timing,
memory, clipping, animated jaws, movement and cleanup. An untested 128-node option
must not be enabled by default or described as verified.

The nine reference families are Sans, Fire, Spirit Arsenal, Gravity, Limitless,
Ten Shadows, Regeneration, Saiyan and Time. Prove the contracts across those
different mechanics before expanding the remaining waves. The pack pin changes
only after the exact source, licensed artifacts, native tests, rendered gameplay,
released distributable and Studio upgrade/rollback all verify.
