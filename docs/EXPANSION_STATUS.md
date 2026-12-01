# Complete-family expansion — implementation status

This is the **0.5 development lane**. Managed installations remain pinned to the
verified 0.4 starter release. The accepted target is
[COMPLETE_FAMILY_EXPANSION.md](COMPLETE_FAMILY_EXPANSION.md); starter-kit evidence
does not complete that target.

## Shared contracts implemented

- Acquired powers remain owned when selecting another family. Native learned
  skills and existing integrations remain intact. The existing worldwide
  ownership ledger validates additional acquisition, including uniqueness,
  reservation, player exclusivity and NPC policy.
- Six individual mastery stages persist per acquired family in the existing
  character owner. They do not grant native XP, mana, rank or System ownership.
  Existing native NPC mastery checkpoints and learned player techniques have a
  bounded, one-time legacy migration. Corrupt/future data is retained.
- All 74 families have authored milestone contracts, covering five transitions
  beyond Beginner. Useful outcomes include confirmed damage, actual guards,
  controls, allied recovery of recent hostile wounds and combat movement.
  Misses and temporary summons grant no mastery. Encounter/target witnesses,
  minimum spacing and monotonic storage prevent simple replay/farming.
- Native System/archive adapters can read `PowerArchive.owned`; training/quest
  owners can register a validator through `PowerTrainingHooks`. No client claim
  grants mastery. Full native UI and offscreen facility adapters remain shared
  main-development integration work, not a second System or training economy.
- Metadata permits 256 acquired-family records per character while retaining
  the previous maximum worldwide ownership-claim count. This changes no entity,
  active summon, construct or simulation limit.

## First large formation

`sans_blaster_wall` is a Master signature using one shared server entity for a
4×6 wall. Each of its 24 presentation nodes has its own licensed FxUndertale
skull, jaw animation, eyes, palette, charge and clipped beam. Nodes do not tick as
Minecraft entities. Shared exposure limits prevent 24 overlapping beams from
dealing 24 independent hits. The native skill charges once and permits normal
movement. Native tests cover geometry/orientation, firing, terrain, ally safety,
native cost, unearned casts, canceled allocation and lifecycle cleanup.

The controller supports bounded wall/crossfire/orbit/dome/tunnel/rain/wedge
geometry and parallel/simultaneous/sequential/sweeping/converging/independent/
tracking ray calculations. **Only the 24-wall skill is registered so far.**
Other layouts, defense/interception behavior, tactical autonomy and the full
Sans moveset require their own native and rendered acceptance. Counts through
64 and eventual Complete-Authority 128 are not yet performance-accepted.

## Verification checkpoints

- Local combined baseline: 119 JVM and 268 native GameTests before progression
  runtime changes.
- Integrated checkpoint `f7ea73c`: 138 JVM tests, 308 native GameTests and 100
  repository checks (one platform skip). Its actual client passed 2,323 checks
  and produced 309 screenshots; the independent verifier accepted native
  outcomes and all required screenshot hashes. This includes the current 224
  skills, native NPC beam/Kinetic/squad/loot, country UI, public rank presentation,
  shared appearance and actual reconnect.
- Current native checkpoint: 308 passing GameTests, including the newly integrated
  country, squad, presentation, encounter and population workload contracts; actual native
  projectile hits advancing the authored Sans milestone while misses and
  temporary victims grant nothing; actual save/load and death-clone retention;
  stale native resource writers cannot erase an initialized portfolio.
- The 24-skull wall has a clear charge/firing overview, preserving its licensed
  animated skulls and saved appearance. Larger formation counts and the other
  unregistered layouts still require their own gameplay/performance acceptance.
- Existing 0.4 release/Studio upgrade/rollback evidence remains historical and
  valid for that immutable release. No 0.5 candidate is released or activated.

These are local development checkpoints. Exact-source hosted evidence is
required again after the next society/visual merge and before any release.

## Unfinished acceptance

The complete design catalogue and expanded movesets, unique mechanical
Transcendence for all 74 families, selective true Authority runtime, real
fragments and attunement/consumption, Partial/Complete trials, authored fusions,
family automation controls and the full verification/performance matrix remain
in progress. Current catalogue Authority metadata is still legacy and must be
reclassified before this lane is accepted. No family is marked fully expanded.

The source now integrates society `7462a8c` (countries, squads,
encounter/presentation/workload evidence) and visual `6b4f17b` (shader/camera
verification). Their original branches and unrelated roadmap additions remain
intact. Native delayed operations use the shared step leases, including borrowed
source policy/cap rechecks and per-family mastery credit.
