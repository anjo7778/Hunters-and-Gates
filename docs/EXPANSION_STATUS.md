# Complete-family expansion — implementation status

This is the **0.5 development lane**. Managed installations remain pinned to the
verified 0.4 starter release. The accepted target is
[COMPLETE_FAMILY_EXPANSION.md](COMPLETE_FAMILY_EXPANSION.md); starter-kit evidence
does not complete that target.

## Shared contracts implemented

- All 74 families now have authored design targets, covering 675 intended
  additional techniques, unique mechanical Transcendence, counters, NPC tactics,
  optional artifacts, asset plans and five initial hybrids. Design entries are
  explicitly pending implementation and gameplay acceptance.
- Authority eligibility is selective catalogue data: 16 candidates. The other
  58 historical `_authority` IDs are Master signatures. All 223 historical IDs
  and native learned/equipped names are preserved and checked against the pinned
  legacy boundary. True Authority fragment/trial runtime remains unfinished.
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
tracking ray calculations. All 14 requested blaster formation skills are now
registered. Shield/Dome have finite real hostile projectile/attack interception;
Counter Blaster fires damaging return beams only after an eligible interception.
Every formation for one character shares its exposure and reaction pacing.
Native tests cover allocations of 2/4/8/16/24/32/64, actual geometry, clipped
damage, friendly-projectile protection and lease cleanup. The rendered client
also demonstrates actual interceptions and all 64 firing Judgment Rain beams.
Crowded performance acceptance and eventual Complete-Authority 128 remain
unfinished. Coordinated autonomy is described below.

## Bone fields

The eight requested bone techniques are registered: Spikes, Wall, Prison, Wave,
Armor, Blue Bones, Storm and finite Autonomous Bone Manipulation. Every field
uses one server controller with render-only instances of the existing licensed
FxUndertale bone mesh. Wall/Armor have finite real interception; Prison applies
a native binding lease; Wave advances over loaded terrain; Blue Bones compares
observed positions and spares stationary targets. Semantic blue glow preserves
the owner's saved palette. Controls are released when their controller ends.

The local bone checkpoint passes 141 JVM tests, 312 native GameTests and 103
repository checks (one platform skip). The rendered client passes 2,531 checks
with 343 screenshots, including all 245 current skills and real defensive
interceptions. Native coverage is 245 player and 229 NPC techniques plus the 16
legacy Authority denials. This checkpoint is retained as historical evidence.

## Soul, gravity and movement checkpoint

Nine additional Sans techniques are registered: Blue Soul, Soul Slam, Gravity
Reversal, Soul Immobilization, Chain Shortcut, Emergency Shortcut, Instinctive
Dodge, Karmic Retribution and Judgment Domain. Gravity, bindings and retribution
are bounded native leases; retribution can coexist with gravity and be cleansed
separately. Reactive escapes require a real hostile attack and safe loaded
footing. Domain control ends when its controller ends or its target leaves.
Three unchanged soul sprites from the pinned MIT FxUndertale archive have
verified provenance. The actual client captures their above-head markers.

Owned-family automation preferences persist in backward-compatible portfolio
schema 2. The archive and self-owned `/hunterpowers automation` controls expose
toggles, targeting, range, construct limits, resource reserves and dismissal.
These preferences grant no mastery, skills or System ownership.

This local checkpoint passes 143 JVM tests, 320 native GameTests and 104
repository checks (one platform skip). The actual client passes 2,603 checks
with 352 screenshots and the independent evidence verifier accepts all 254
registered skills. A composed dash now resolves its area impact at the actual
destination, including native NPC reach estimation; cancellation prevents an
orphan impact. Dedicated native tests cover timing, costs and cancellation.

## Absolute Judgment checkpoint

The Transcendent Sans stance now coordinates skulls and bones through one shared
controller. A weak individual threat receives three nodes by default; stronger
or grouped threats receive a larger bounded allocation, capped at 16 by its
separate autonomous budget and the character's saved limit. Manual walls and
rain are never automatically cast. Dormant guards, independent offensive target
tracking, repositioning, paid nearby-ally protection, real interceptions and
conditional counters use the same canonical lease and native friendship rules.
Offense and reactions spend existing player mana or the native Hunter's fatigue
while respecting saved reserves. Safe evasions are finite; emergency relocation
can occur once per activation. Toggles apply immediately, and dismissal removes
only the autonomous stance. Skull jaws can repeat charge/fire cycles; bones and
skulls remain render-only instances with no individual server tick.

This local checkpoint passes 144 JVM tests and 326 native GameTests. The actual
full-pack client passes 2,616 checks with 354 screenshots; the independent
verifier checks all 255 registered skills, the complete mixed autonomous
allocation, its actual firing skulls and a real hostile interception. The
rendered-evidence regression suite passes 47 cases. Native tests additionally
cover insufficient-resource dormancy, no free immunity, ally ownership/cost,
live toggles, emergency escape, dismissal beside a manual wall and NPC upkeep.
This completes registration and initial functional/rendered verification of
the requested Sans techniques, not full-family acceptance: selective Authority,
fragments/trials, fusion, crowded performance and the full balance/mastery
playthrough remain pending.

The rendered test's squad resource observer now snapshots the existing native
fatigue pools at the real decision return. This avoids comparing a delayed UI
poll against a resource that may already have regenerated; it never mutates
native resources or timing and is excluded from the production addon JAR.

Five Quaternius CC0 creature candidates (animated wolf, stag, evolved dragon,
evolved golem and frog) were downloaded and structurally inspected. Their
source URLs, hashes and license evidence are recorded in
`asset-library/candidates/creature-models.json`. The cartoon dragon, golem and
frog were rejected for the intended reference powers and remain unshipped.
The reviewed wolf/stag conversion retains only original geometry, materials,
skin weights and authored idle/walk/attack clips. The stag's antlers remain a
head attachment. A bounded cached renderer reuses pose arrays and uses opaque
materials, including distinct black/white Divine Dog variants. The existing
`ten_shadows_1` and signature IDs/names/costs/timing remain intact; their hounds
use the new leased bodies. Round Deer adds finite recovery for the most wounded
eligible nearby ally. The existing native summon owner handles targeting,
movement, attributed damage, expiry, suppressed-policy cleanup and reward
protection. No new NPC decision loop or permanent pet inventory is introduced.

This local checkpoint passes 328 native GameTests and 106 repository checks
(one platform skip). The actual full-pack client passes 2,640 checks with 355
screenshots, including all 256 skills, actual licensed creature geometry in the
corresponding capture frame and the seven repeated formation workloads. The
independent verifier accepts the source catalogue and image hashes. Native
creature tests verify actual hound damage, party recovery, distinct variants,
no serialization/reward payout and immediate lease cleanup. Full Ten Shadows
and other shikigami still require their remaining models, mechanics and trials.

The repeatable formation workload uses three real native casts at each
1/4/8/16/24/32/64 capacity. It records actual visible and firing node maxima,
frame intervals, native server tick samples, native mana paid, live heap values
and controller cleanup. The fixture resets cooldowns and refills mana between
casts to measure rendering/simulation load; it does not prove a production cast
rate or resource balance. The 120 FPS-capped local development run measured a
17.5 ms p95 firing-frame interval and 20.9 ms p95 server tick for 64 skulls,
with zero surviving controllers. These are machine-specific measurements, not
crowded-battle acceptance or a universal FPS guarantee. Complete Authority 128
remains disabled pending the additional tests and Authority runtime.

## Verification checkpoints

- Local combined baseline: 119 JVM and 268 native GameTests before progression
  runtime changes.
- Integrated checkpoint `f7ea73c`: 138 JVM tests, 308 native GameTests and 100
  repository checks (one platform skip). Its actual client passed 2,323 checks
  and produced 309 screenshots; the independent verifier accepted native
  outcomes and all required screenshot hashes. This includes the current 224
  skills, native NPC beam/Kinetic/squad/loot, country UI, public rank presentation,
  shared appearance and actual reconnect.
- Blaster checkpoint: 140 JVM tests, 310 native GameTests and 102 repository
  checks (one platform skip). Native coverage verifies 237 player techniques,
  221 NPC techniques and 16 mastery-only Authority denials. The actual combined
  Windows client passed 2,461 checks with 335 screenshots and the independent
  evidence verifier accepted all configured skull counts and real interceptions.
- The current native tests include the newly integrated
  country, squad, presentation, encounter and population workload contracts; actual native
  projectile hits advancing the authored Sans milestone while misses and
  temporary victims grant nothing; actual save/load and death-clone retention;
  stale native resource writers cannot erase an initialized portfolio.
- The 24-skull wall and 64-skull Judgment Rain have clear firing overviews,
  preserving licensed animated skulls and saved appearance. Crowded high-count
  performance and complete family playthrough acceptance remain pending.
- Existing 0.4 release/Studio upgrade/rollback evidence remains historical and
  valid for that immutable release. No 0.5 candidate is released or activated.

Hosted native and rendered checks also pass for the soul/preferences checkpoint
`8284cb8` (run `46637382557`) and coordinated Sans checkpoint `3748983`
(run `46640381245`). Later local changes require new exact-source hosted
evidence before promotion.

## Fire reference checkpoint

Ten authored Fire techniques retain the original three IDs and native names:
Firebreak, Flame Jet, Flame Pillar, Ash Veil, Kindled Mark, Backdraft Counter,
Warmth Transfer, Crown of Embers, Controlled Firestorm and Primordial Flame.
They introduce finite interception cells, destination-timed dash impacts,
anchored columns, owned ash blindness, consumable ignition marks and conversion
of a charged offensive zone into allied recovery. Primordial Flame steers a
safe retreat corridor and recycles a consumed zone into a short-lived ward;
useful autonomous combustion pays existing native upkeep and honors reserves.
No operation edits terrain, creates a new energy pool or grants Authority.

The shared field controller handles at most 16 cells, retaining the existing
actor/world construct budgets and shared per-victim exposure limits. Native
tests cover actual chained hits, finite guards, native costs, reserve denial
with a positive control, fire immunity, native allies, coexistence with soul
gravity, cleanup and preservation of separately applied potion effects. Ash
blindness ends when its target leaves the field. Distance culling uses the
visible effect's extent instead of the tiny controller body; field evidence
accounts for the network's 1/4096-block position/size encoding.

Family settings expose only implemented controls. Sans retains its coordinated
controls; Fire exposes offense, defense, corridor steering, reserves and
dismissal. The read-only archive also exposes supported control names for the
shared System UI owner.

The current native checkpoint passes 148 JVM tests and 336 Minecraft GameTests.
The actual integrated client passes 2,734 checks with 370 screenshots and the
independent evidence verifier accepts all 266 registered techniques, native
squad resource commits and reconnect. Flame columns reference Minecraft's
animated fire atlas without copying its textures; the denser authored ash cloud
retains licensed particle art. The signature captures were visually reviewed.
The production 0.5 development JAR passes the archive allowlist and all 67 asset
records/notices verify against its actual bytes. These components do not
complete Fire, its fusion path or the full 74-family target.

Two integration gates were repaired without changing native resource recovery
or production country-work budgets. The test observes custom fatigue payment at
the actual cast commit, before native periodic regeneration can temporarily
separate entity values from profile checkpoints. The sustained cohort waits for
the existing bounded country/growth reconciliation before measuring its full
1,200 active ticks. Packaging admits the exact reviewed animated-animal CC0
notice while retaining the strict production archive allowlist.

## Arsenal checkpoint before parallel authoring

Eleven additional Arsenal techniques register a conserved weapon allocation,
finite guards and counters, paid Dominion, exact pin release and Recall,
escorts and manual formations through 64. Original IDs/native names remain.
The checkpoint passes 148 JVM, 343 native Minecraft and 112 repository checks
(one existing platform skip), including seven dedicated Arsenal cases and the
full 277-skill player/NPC matrix. A client run was interrupted before it reached
the Arsenal additions. Its partial frames are not rendered/performance
acceptance; those gates remain pending for the reconciled READY baseline.

The Summons and weapons lane inherits this checkpoint, Divine Dogs/Round Deer,
their licensed assets and outstanding tests. The Elemental lane inherits the
verified Fire expansion. Gravity and Authority research drafts remain outside
the runtime baseline until individually reviewed; no incomplete mechanic is
silently promoted as ready content.

## Unfinished acceptance

The expanded movesets, unique mechanical
Transcendence for all 74 families, selective true Authority runtime, real
fragments and attunement/consumption, Partial/Complete trials, authored fusions,
family automation controls and the full verification/performance matrix remain
in progress. Legacy true Authority skills still retain their native System and
level-100 gates while the new fragment/trial runtime is built. No family is
marked fully expanded.

The source now integrates society `7462a8c` (countries, squads,
encounter/presentation/workload evidence) and visual `6b4f17b` (shader/camera
verification). Their original branches and unrelated roadmap additions remain
intact. Native delayed operations use the shared step leases, including borrowed
source policy/cap rechecks and per-family mastery credit.
