# Monster intelligence implementation and acceptance

This record tracks the implementation of the twelve accepted Phase 6.9 work
areas in [ROADMAP.md](ROADMAP.md). A documented contract, a passing model test,
a passing native scenario and an installed release are separate milestones.
The existing [Monster Society Engine](MONSTER_SOCIETY_ENGINE.md) remains the
owner of species, populations, factions, territories and conserved resources.

## Unified source integration — 2026-12-07

The integration starts from `fc4884222b07427c374c5de17b09fc8fa5df14d5`
and combines monster intelligence `83562e17fb9e3d9db0e40a70f3bdaa21220bad2d`
with native NPC locomotion `b3dcdaf111b0031fc2b457a9f3165af9f42c7974`.
The earlier validation records below belong to their identified source commits;
the combined source still requires its own complete native and rendered gates.

Monster Society schema 12 stores both colony intelligence and individual elite
objectives. The two independent schema-10 layouts are decoded strictly as
objective-only or intelligence-only legacy saves, preserving their identities,
physical leases, knowledge and replay ownership. Ambiguous unequal interpretations,
truncated payloads, trailing bytes and future schemas remain rejected. The finite
checkpoint ceiling is now 8,000,000 bytes because simultaneously capped colony
knowledge and all retained elite objective histories exceed the former 4 MB
ceiling. The capacity fixture populates both ledgers and requires an exact
round-trip without discarded historical records.

Schema 12 separates elapsed knowledge time from ecology dates. Native observations
keep their original elapsed tick, event and witness. Each group now persists an
elapsed delivery tick and a bounded elapsed checkpoint; each mission persists its
actual elapsed departure tick. Retention and replay never multiply a Living Time
ecology date by 24,000. A healthy paused calendar retains its frozen ecology day
while actual observations, deliveries and elapsed expiry continue. Missing or
corrupt ecology authority refuses group mutations and strategic overrides.

Schema 10 and 11 knowledge is first validated with its original wire format and
chronology. Its inferred elapsed delivery is the earliest time allowed by the
old visibility predicates: `max(observedTick, deliveredDay * 24000)`. Original
observation ticks and IDs remain unchanged. Legacy missions retain the old
day-start departure cutoff. New missions carry an observed elapsed departure
tick through every transition and restart; a messenger excludes knowledge
delivered after either its elapsed departure tick or its ecology departure day.
New abstract border/debrief reports use the actual owner operation commit tick;
the original encounter date remains in the mission's ecology provenance.

The focused Java model suite passes 66 tests with no skips. Genuine schema-10/11
fixtures include an outbound mission and were generated with the unchanged
schema-11 parent classes, not by relabeling the new writer. The simultaneously
saturated schema-12 checkpoint is 6,342,452 bytes. A conservative sum of all
current serialized record caps, maximum enum spellings, 128-byte ASCII cues and
64 supplementary-code-point incident names is 6,574,581 bytes, below the
8,000,000-byte ceiling. These are model/codec results; native adapters and the
combined candidate still require their own native and rendered acceptance.

Temporary cognition controls only the six reviewed vanilla summon bodies. Newer
Monarch bodies retain their existing native paid controller, and each summon
selects from fresh valid hostile candidates after any preceding summon attacks.
Existing Sans movement ownership and its actual reflected projectile/beam paths
are preserved; outcome observations wrap the existing native hit calls and
committed path segments. Academy knowledge is granted only inside the existing
successful paid lesson completion branch.

The reusable `npc-locomotion-smoke / rendered-npc-locomotion` job runs without a
branch-specific condition and is a prerequisite of release publication. It uses
its isolated six-scene fixture and exact-source evidence verifier. Current pack
pins, addon version, food/Credits behavior and the other required gates remain
part of the unified source.

## Supported runtime scope and remaining dependencies

The candidate supplies bounded perception, memory, learning and legal tactical
decisions for the reviewed physical creature adapters, the currently implemented
attack cues, and the existing Monster Society and native Hunter profile owners.
The roster and limits below define its support. Additional creatures, boss phases,
prepared defenses, evolutions and counter techniques require their own reviewed
native capabilities and encounter definitions. The twelve roadmap lanes describe
the broader integration contract; listing a lane here does not declare every
conceptual behavior or future content item implemented.

### Existing Advanced Raids dependency

**Advanced Raids / Phase 3.16.10 remains the owner dependency for individual
offscreen enemy combat.** The installed Hunter Society
`IndependentHunterWorldRuntime.resolveLiveRaids` resolves aggregate raid operations. It
does not provide the stable individual enemy identities and committed per-enemy
action/outcome events needed to give each offscreen enemy a durable mind and a
verified combat history.

The current integration authenticates the existing native operation counter
change, checks survivor status and actual release/return, and debriefs facts that
the Hunter really observed. `LifeOutcomeMixin`,
`NativeHunterIntelligence.afterNativeRaid` and the existing life/academy owners
provide that boundary. An aggregate raid result cannot create enemy sightings,
invent individual monster experiences or run a second offscreen fight. Full
individual offscreen tactical resolution requires Advanced Raids to expose its
enemy identities, authoritative action/outcome events and ownership transitions.
Existing loaded combat, guarded physical/offscreen survivor transfers and
Monster Society's own bounded operation knowledge remain within their present
owners.

### Advanced Sans runtime ownership

The unified source already contains the advanced Sans power owner. This
intelligence integration exercises the existing paid `gaster_blaster`, committed
construct/projectile cues, actual native control and compatible summon leases.
The power owner retains costs, ranges, firing/control geometry, warnings and
combat effects, including redirected corridor paths. Observing those native
outcomes does not grant creatures new techniques or certify new technique-specific
counter behavior. The encounter contract in roadmap 6.9.8 and 6.9.10 continues
to require separate native acceptance for each supported counter.

## Invariants

- Behavioral cognition is independent of Hunter rank, native magical
  Intelligence, damage, health, movement speed and learned power availability.
- A creature can act on actual observations, retained knowledge and legitimate
  messages. It cannot inspect an opponent's queued input, secret cooldowns or
  unobserved current position.
- Intelligence chooses among a creature's real actions. Anatomy, navigation,
  action commitments, native resources, collision and cooldowns still apply.
  Learning does not confer a new power, immunity or rank.
- Player and NPC Hunter opponents use the same perception and learning rules.
  Information supplied by an actual ally has provenance, range and freshness.
- A physical guard keeps its stable individual identity across representation
  leases. Death, reload and duplicate events cannot multiply learning, bodies,
  resources, rewards or paid actions.
- Distant operations and loaded combat have one authoritative owner at a
  time. Intelligence supplies decisions and knowledge to those owners; it
  does not resolve a second battle or grant offscreen loot.
- Perception, planning, memory and communication use finite budgets. A full
  budget defers work or admission explicitly. Production code does not force
  chunks or simulate a closed singleplayer world.

## Coverage record

The implementation and evidence columns are updated from the actual candidate
source and executed checks before delivery. They must not be inferred from
the roadmap alone.

| Lane | Acceptance focus | Current implementation; acceptance remains separate |
|---|---|---|
| 6.9.1 | Individual cognition, species differences and lifetime development | `CognitionTraits` and `MonsterMind` provide deterministic individual traits, personalities, descriptive profiles and experience-based recognition/reaction. Native combat statistics remain with their existing owners. |
| 6.9.2 | Sight, attention, uncertainty, provenance and lost contact | `MonsterIntelligenceRuntime` reads loaded sight geometry, attention, invisibility, light and actual emitted cues. Remembered targets remain at observed locations; anonymous sounds and hidden impacts reveal no caster identity. |
| 6.9.3 | Capability-limited physical tactics and reactions | `IntelligentMovementGoal` installs bounded native paths after reaction and ownership checks. `NativeAttackOutcomes` learns from actual final damage/block events and committed projectile/beam geometry. A focused native paid-blaster scenario has passed physical lateral movement and actual outcome assertions; final source-wide acceptance remains separate. |
| 6.9.4 | Bounded learning, retention, decay and replay protection | Versioned `MonsterMind` records and `MonsterIntelligenceSavedData` preserve bounded knowledge, provenance, receipts, selected retention and fair expiry. Schema 2 compacts expired encounter knowledge into dormant development records that retain traits, experience, morale and the replay floor; schema 1 migrates, while corrupt/future native NBT is preserved read-only. |
| 6.9.5 | Pack communication, leadership and morale | `GroupCommunication` and `GroupTactics` supply bounded local reports, actual-member roles, cohesion and command changes. Runtime reports require visible/heard eligible allies and witnessed losses. |
| 6.9.6 | NPC Hunter opposition and existing expedition interfaces | Common monster perception applies to players and NPC Hunters. Native Hunter profiles gain private bounded knowledge, existing-skill preference, verified survivor debriefs and paid academy knowledge transfer through existing owners. Individual offscreen enemy combat still depends on the Advanced Raids owner described above. |
| 6.9.7 | Dungeon alarms, preparations, defense and retreat | `NativeDungeonIntelligence` requires a real native instance and tracked encounter population, retains only visited locations and yields to native ability/state ownership. Its three native encounter scenarios passed the focused intelligence run; final full-profile acceptance remains separate. |
| 6.9.8 | Adaptive bosses and real advanced-power counterplay | Exact reviewed boss/creature adapters retain native phase controllers and movement locks. Actual implemented attacks provide counterplay cues. The existing advanced Sans runtime retains power ownership; additional encounter-specific counters require their own reviewed native capability and evidence. |
| 6.9.9 | Existing Monster Society strategy and knowledge transmission | Existing colony, expedition, diplomacy and campaign owners use authenticated bounded knowledge, witnessed return reports and actual delivery timing. The jointly saturated society ledgers remain within the finite combined checkpoint ceiling. |
| 6.9.10 | Compatible summons and autonomous power metadata | Existing paid summon leases retain their owner, targets, duration and combat costs. `OwnedSummonIntelligence` gives eligible lease-owned summons private temporary cognition; resummoning does not copy a dismissed mind. The advanced Sans coordinator remains with its existing power runtime owner. |
| 6.9.11 | Physical/offscreen ownership and persistent identity | Stable sentry identities, authenticated release/adoption and original-witness reports preserve existing body/population ownership. The continuity fixture includes compressed native-file round-trip and stale-body rejection. Advanced Raids must supply its individual enemy owner/events before that offscreen combat contract can be completed; full client rejoin acceptance remains separate. |
| 6.9.12 | Presets, memory policies, native verification and finite work | Owner configuration and diagnostics, finite decision/scan/path/state budgets and exact-case full/absence evidence are present. Final native, client and performance evidence must still be recorded below. |

## Runtime policy and settings

Reviewed first-party guards, selected vanilla hostiles, ten exact SLR creature
implementations and four exact Dungeon Expansion implementations use the shared
contracts. Registry identity and implementation class are both checked for native
mod adapters. Unreviewed bosses such as Sillad retain their original movement
owner. A compatible summon is admitted by its actual temporary owner and lease,
not by treating every owned creature as an independent permanent population.

The native attack tracker records a defense outcome only from final damage/block
values or a real fired segment crossing a previously occupied body after a
successful navigation start and actual movement. Removing a charge does not
prove a dodge. A later actual hit by a returning projectile can correct an
earlier evasion; distinct stable receipts keep that correction bounded and
prevent replayed callbacks from teaching the same outcome repeatedly.

The world owner can use `/hunterintelligence status`, `enabled true|false`,
`sophistication basic|advanced|realistic|extreme`,
`memory encounter|short_term|long_term|lifetime`, and `budget <1..128>`.
`inspect` is an owner diagnostic for a visible nearby supported creature; it is
not a public interface exposing private enemy plans. Disabled intelligence
preserves existing records and leaves native gameplay owners in control.

| Setting | Default or bounded behavior |
|---|---|
| Sophistication | Advanced; Basic uses simpler reactions, Realistic permits additional supported feints, and Extreme permits additional learned coordination. None changes damage or grants a new native skill. |
| Retention | Long-term: 168,000 world ticks. Encounter is 1,200 ticks; Short-term is 12,000; Lifetime retains selected bounded facts without time expiry. |
| Remembered opponents / cues | 8 opponents and 8 cues per opponent by default; hard caps are 32 and 16. |
| Outcome receipts | 128 per mind by default, with a hard cap of 256 and a replay watermark protecting evicted old receipts. |
| Decision work | 16 decisions per server tick, nominally every 10 ticks per eligible creature; a fair queue defers excess work. |
| Stored individual minds | Default active admission cap 2,048; active and dormant identities together have a hard cap of 8,192 and a separate 32,000,000-byte encoded-state budget. Existing identities survive a lowered admission limit. |
| Dormant development | An expired, unloaded identity retains a compact record of at most 256 encoded bytes. Expiry does not erase lifetime development or free a living identity slot. Confirmed permanent destruction retires an independently owned identity; verified physical/offscreen transfers preserve their actual survivor owner. |
| Native attack watches | At most 256 live sources and 16 observers per source. These transient watches do not own or repeat combat effects. |

All retention values count world ticks. Closed singleplayer worlds do not
accumulate simulated observations. These bounds describe implementation limits,
not a measured promise of thousands of simultaneous physical combatants.

## Verification procedure

Use the exact pinned dependencies from the repository locks. The build checks
their sizes and SHA-256 hashes; another development workspace's filename alone
does not establish compatibility. The canonical local commands run from
`addon/`:

```sh
./gradlew --offline --no-daemon -PfullPackRuntime=true test compileGameTestJava
./gradlew --offline --no-daemon -PfullPackRuntime=true runGameTestServer
./gradlew --offline --no-daemon -PfullPackRuntime=true -PwithoutSociety=true runGameTestServer
```

The optional dependency profile must retain monster intelligence tests unless
a test explicitly requires the absent owner. Native test discovery uses
`@GameTestHolder("huntersgates")`; new fixtures must run through production
perception, damage, movement, persistence and lifecycle paths.

Model scenarios must exercise incomplete and stale knowledge, failed
predictions, repeated genuine exposure, message isolation, death/reload,
finite ledgers and deterministic interrupted work. Native scenarios must
verify occlusion and blind spots, real threat cues, resource/action limits,
actual movement, player/NPC handling, saved identity and unsupported-content
fallback. A direct NBT adapter round-trip proves serialization; it does not
prove a full process restart, world rejoin or crash recovery.

Native fixtures may prepare disposable terrain and request uniquely owned
test tickets. Those preparations must be cleaned up on success, failure and
rerun, and must never be presented as production chunk-loading behavior.
Physical movement assertions must wait for native terrain/entity readiness
and retain finite deadlines.

### Required native fixture coverage

The evidence collector reads the actual annotated methods from every required
intelligence holder in the candidate source and requires each method to pass
exactly once in each report. Missing, skipped, failed, duplicate or non-native
cases fail the existing release coverage check. An older report cannot satisfy
a newly added regression, even if it contains many unrelated passing cases.

| Native holder | Current required cases | Required profiles |
|---|---:|---|
| `NativeMonsterIntelligenceGameTests` | 15 | Full and without optional Society |
| `NativeSlrIntelligenceGameTests` | 5 | Full and without optional Society |
| `NativeOwnedSummonIntelligenceGameTests` | 2 | Full and without optional Society |
| `NativeDungeonIntelligenceGameTests` | 3 | Full and without optional Society |
| `NativeSocietyHunterIntelligenceGameTests` | 6 | Full; requires the native Hunter Society owner |
| `NativeSocietyContinuityIntelligenceGameTests` | 3 | Full; requires the native stale-body admission owner |
| `NativeBudgetIntelligenceGameTests` | 1 | Full and without optional Society |
| `NativeDormantIntelligenceGameTests` | 3 | Full and without optional Society |
| `NativePerceptionIntelligenceGameTests` | 2 | Full and without optional Society |
| `NativeLifecycleIntelligenceGameTests` | 2 | Full and without optional Society |

These 42 full-profile and 33 absence-profile cases define the current source
requirements. The focused runs recorded below passed all 42 intelligence cases
and all 33 cases applicable without optional Society; the complete profiles
still require matching final reports.
The common native fixtures cover:

- Real forward sight, an opaque wall, a rear blind spot and bounded hearing.
- The same native visibility geometry for a survival player and an NPC Hunter.
- Reviewed hostile admission without native attribute changes, and passive
  creature fallback.
- Stable survivor identity through the existing guard release, society NBT
  and a different physical lease.
- Native intelligence NBT preserving settings, world seed, observed positions,
  provenance and exposure receipts without sharing private beliefs.
- Capacity rejection, bounded fair expiry across repeated save/reopen and
  preservation of loaded identities.
- Read-only preservation of an unknown future checkpoint.
- Authenticated current-lease colony reports, the existing society save,
  exposure replay prevention and population conservation.
- A real learned SANS blaster cast that spends native mana; active observers
  learn the visible charge once while an observer behind real cover cannot
  identify its caster. Discarding that charge before firing must not teach an
  evasion, hit, block or failed counter.
- Actual accepted native damage, native hurt-immunity rejection and persistence
  of the resulting experience. A real ticking arrow from an invisible shooter
  must record personal danger without leaking that shooter's identity.
- A real equipped native shield, its activation delay and final blocked damage,
  with a durable blocked-defense observation distinct from passive armor.
- Actual paid telekinetic control, native cooldown rejection and intelligence
  yielding to the existing movement owner without granting a cleanse.
- A wounded native witch's real potion consumption and healing, an evoker's
  server-owned spell windup, an ignited creeper's advancing fuse, and an actual
  shield-triggered ravager attack, stun and recovery roar. Fresh cognition
  decisions must yield while those native actions remain committed.
- A live cave spider observing a paid blaster, waiting its reaction delay and
  physically crossing the beam lane through ordinary native navigation. The
  fixture asserts movement, not guaranteed avoidance of all damage.
- Exact pinned SLR and expansion creature admission without stat changes,
  native attack animation ownership, expansion combat states and existing
  ability controllers, and a real health-triggered boss phase transition.
- Native Hunter profile persistence and quarantine, actual LOS, verified
  settlement followed by physical return, paid mentor transfer, exact registered
  physical identity, and real harm changing existing native withdrawal intent.
- Schema migration and dormant development surviving native NBT reload,
  retention changes, old-event replay and a saturated lifetime identity cap.
- Copied physical guard identities must be rejected without retiring the
  legitimate live representative or transferring its private learning.
- Native ground and wall-climber pursuit must stop using an unseen target's
  changing coordinates, physically search its last observed point, retain the
  native target owner and resume ordinary pursuit only after actual sight returns.
- Ordinary permanent discard, native non-destroying unload/dimension reasons,
  entity NBT rejoin and later dormant discard must preserve or retire only the
  verified current identity. A real survivor transfer preserves identity even
  when cognition is disabled and there are no learned facts to copy.

The stationary sensing fixtures use disabled locomotion only to stabilize
geometry. They are not evidence of normal-tick movement or successful attack
avoidance. Controlled observation and NBT fixtures do not substitute for
actual paid attack, native damage-event or world-rejoin evidence.

The latest completed local Java unit run passed **456 tests**, and client and
GameTest sources compile. Complete Python discovery passed **366 tests**,
including **26 society evidence tests, 18 release tests and 62 client evidence
tests**. The client verifier includes the updated scalar/history consistency
and fixture cleanup requirements. Tooling checks do not establish that rendered
gameplay or persistent world rejoin has passed.

The current candidate passed **all 42 focused native intelligence scenarios**
with zero failures. A separate focused run without optional Hunter Society
passed **all 33 applicable scenarios**, with zero failures or skips. This
includes actual paid movement and resolved attack
outcomes, native commitment ownership, physical identity and lifecycle
regressions, dormant development, all 16 workload configurations, and both
ground and wall-climber lost-sight/reacquisition scenarios. The ground regression
identified a native `GroundPathNavigation` entity-path override that bypassed the
base perception hook. That exact override now applies the same visibility gate;
the scenario's hidden-path, remembered-position and actual-movement assertions
were retained. These focused profiles are preflights; they do not substitute
for the complete native suite, full optional-dependency run or rendered client.

The current candidate also passed the **complete local native suite with cities
enabled: all 528 required tests, with zero failures**. That run includes the
corrected ground-navigation perception gate and the existing squad-cover
scenario with its teammate query fixture corrected. It verifies the complete
city-enabled native profile; fresh hosted base-profile and absence-profile
acceptance, rendered client cleanup and persistent rejoin remain pending.

Earlier checkpoint `8fb71189` passed the complete hosted native suite, the
separate run without optional Society, evidence collection and verified
packaging in workflow `47143525609`. Checkpoint `26a191b4` subsequently passed
493 of 494 full native cases; its one failure exposed the ground-navigation
bypass described above, and its absence and packaging steps did not run.
Compatibility workflow `47149265300` passed. The corrected candidate still
requires complete hosted base-profile and absence-profile reports for final acceptance.

Checkpoint `26a191b4` also completed the rendered intelligence combat encounter,
its actual rendered screenshot and all 16 preset measurements. The overall
client scenario later failed an existing limiter reconnect check because the
disposable combat probe had left its fixture mana state behind. The probe now
restores the original native `Mana`, `MP` and exact regeneration tag after its
paid-cast proof. This cleanup fix awaits fresh rendered CI; complete client
acceptance and persistent world rejoin remain pending.

### Required native workload measurements

The budget fixture measures **16 live native hostiles** with ordinary AI and
unchanged movement statistics, plus a separate save owner containing **2,048
stored fixture identities**. The stored identities do not become physical
combatants. Its target is deliberately invulnerable so that the measured
workload persists across all four sophistication presets and four retention
policies. This fixture does not claim that thousands of simultaneous loaded
combatants have been tested.

Each of the 16 configuration pairs records approximately 40 actual server
ticks, the four-decision ceiling, deferred work, service of all 16 bodies,
first-service delay, server/cognition mean, 95th percentile and maximum tick
time, encoded-state and native-NBT sizes, serialization time and process heap
use. The native fixture asserts the work ceiling and fair service. Timing and
heap values are measurements of the test environment, not invented universal
performance limits.

`HG_INTELLIGENCE_BENCH` schema 1 is required exactly once in each profile's own
native log. The collector validates all 16 distinct pairs, positive measurements,
the configured budget, service within the measured window and the 32,000,000-byte
encoded-state limit. Full and optional-Society-absent measurements are exported
as separate artifacts. Packaging re-reads the actual copied logs and compares
their complete validated measurements with the recorded summary; XML test counts
alone cannot substitute for this evidence.

## Evidence and release status

Final Phase 6.9 acceptance, release publication and Test Studio activation remain
pending. Passing checks above belong to their identified checkpoint; complete
native, absence and rendered/rejoin evidence must match the final candidate
before a completion claim.
