# Monster intelligence implementation and acceptance

This record tracks the implementation of the twelve accepted Phase 6.9 work
areas in [ROADMAP.md](ROADMAP.md). A documented contract, a passing model test,
a passing native scenario and an installed release are separate milestones.
The existing [Monster Society Engine](MONSTER_SOCIETY_ENGINE.md) remains the
owner of species, populations, factions, territories and conserved resources.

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

| Lane | Acceptance focus | Implementation and evidence |
|---|---|---|
| 6.9.1 | Individual cognition, species differences and lifetime development | Under implementation; no completion claim |
| 6.9.2 | Sight, attention, uncertainty, provenance and lost contact | Under implementation; no completion claim |
| 6.9.3 | Capability-limited physical tactics and reactions | Under implementation; no completion claim |
| 6.9.4 | Bounded learning, retention, decay and replay protection | Under implementation; no completion claim |
| 6.9.5 | Pack communication, leadership and morale | Under implementation; no completion claim |
| 6.9.6 | NPC Hunter opposition and existing expedition interfaces | Under implementation; no completion claim |
| 6.9.7 | Dungeon alarms, preparations, defense and retreat | Under implementation; no completion claim |
| 6.9.8 | Adaptive bosses and real advanced-power counterplay | Under implementation; no completion claim |
| 6.9.9 | Existing Monster Society strategy and knowledge transmission | Under implementation; no completion claim |
| 6.9.10 | Compatible summons and autonomous power metadata | Under implementation; no completion claim |
| 6.9.11 | Physical/offscreen ownership and persistent identity | Under implementation; no completion claim |
| 6.9.12 | Presets, memory policies, native verification and finite work | Under implementation; no completion claim |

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

`NativeMonsterIntelligenceGameTests` and `NativeSlrIntelligenceGameTests` are
part of both normal and Hunter-Society-absent GameTest runs. The evidence
collector reads their actual annotated methods from the candidate source and requires each method to pass
exactly once in each report. Missing, skipped, failed, duplicate or non-native
cases fail the existing release coverage check. An older report cannot satisfy
a newly added regression, even if it contains many unrelated passing cases.

The current source contains thirteen common native fixtures and five pinned
SLR/expansion adapter fixtures. These source counts are requirements, not a
claim of passing native runs. They cover:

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
  identify its caster.
- Actual accepted native damage, native hurt-immunity rejection and persistence
  of the resulting experience. A real ticking arrow from an invisible shooter
  must record personal danger without leaking that shooter's identity.
- Actual paid telekinetic control, native cooldown rejection and intelligence
  yielding to the existing movement owner without granting a cleanse.
- A live cave spider observing a paid blaster, waiting its reaction delay and
  physically crossing the beam lane through ordinary native navigation. The
  fixture asserts movement, not guaranteed avoidance of all damage.
- Exact pinned SLR and expansion creature admission without stat changes,
  native attack animation ownership, expansion combat states and existing
  ability controllers, and a real health-triggered boss phase transition.

The stationary sensing fixtures use disabled locomotion only to stabilize
geometry. They are not evidence of normal-tick movement or successful attack
avoidance. Controlled observation and NBT fixtures do not substitute for
actual paid attack, native damage-event or world-rejoin evidence.

The collector's focused Python regression suites currently pass **18 society
evidence tests and 18 release tests**. These results verify the evidence gate;
they do not establish that the new native gameplay fixtures have passed.

An initial local offline Gradle run passed all **450 existing and new unit
tests** and compiled the then-current GameTest sources. Later native fixtures
and runtime changes require fresh compilation and native runs. This preliminary
check does not establish process-restart, rendered-play or performance acceptance.

## Evidence and release status

No Phase 6.9 runtime acceptance, release publication or Test Studio activation
is recorded by this initial implementation record. Exact results, source
identity, remaining dependencies and limits must be filled from executed
evidence before a completion claim.
