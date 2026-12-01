# Native hunter power integration

## Status and ownership

The `0.4.0-alpha.1` source candidate connects the shared power engine to existing
Hunter Society combatants. The published active pack remains `0.3.0-alpha.1`.
This work extends native character records and native action selection; it does
not add another NPC population, progression system or resource pool.

SLR retains player skills, mana and cooldowns. Hunter Society retains NPC classes,
mastery, fatigue recovery, navigation, threat selection, equipment, injuries,
guilds and scheduling. The optional adapter targets the locked `SLHS-1.0.11.jar`
(internal version `hunter_society` `0.17.0.14`); recheck its hooks when upgrading.
The [growth contract](NPC_GROWTH_FOUNDATION.md) owns human potential and progression.

## One character, one saved family

`NativePowerState` belongs to `SocietyHunterProfile.hunterId`, independent of a
presence entity's UUID. Schema 2 stores it under `huntersgates_powers` beside
`huntersgates_growth` in native character NBT. It contains the family ID, global
ready time, a monotonic earned power-mastery stage and at most 64 ability deadlines.
Schema 1 remains readable and is upgraded without losing deadlines or family. IDs use the catalog's 80-character
limit. Maps are immutable; expired entries are pruned on a successful cast and
deadline arithmetic saturates instead of wrapping.

Deadlines use overworld game time. Replacement presences and dimension changes
therefore use the same clock; a closed singleplayer world grants no elapsed-time
recovery. Native profile replacement preserves the existing power state or raw
quarantine tag before replacing the record. Reads never assign a family. Explicit
first binding waits for valid native growth enrollment and marks native SavedData
dirty when it commits.
Retirement stops casting without erasing the saved identity or deadlines.

The first binding supports the published platform's entity tags:

- A valid `huntersgates_family_v1` is adopted once. Without it, assignment uses
  stable hunter identity and world seed through the world
  [availability/ownership policy](POWER_POLICY.md). A well-formed unknown family remains
  saved and inactive instead of receiving another draw.
- Unexpired `cd_huntersgates:*` deadlines retain their remaining duration while
  moving from the presence's level clock to the overworld clock.
- A valid `huntersgates_hidden_potential_v1` can supply the initial ceiling only
  before earned extension outcomes or growth. The initialized native awakening
  rank is its lower bound. After binding, native growth is the sole potential
  authority; replacement entity tags cannot overwrite it.

Native startup can remove a loaded presence before growth enrollment. Hooks at
the start of native `savePhysicalState` and `discardManaged` therefore capture
its old tags first. A temporary `legacy_entity_v1` form of the same private
`huntersgates_powers` key holds the validated assignment and optional old ceiling.
It survives save/load and same-character replacement. Normal growth enrollment
consumes it before observing offscreen earned growth, and removes the temporary
ceiling from the power extension. If the eligible pool is empty, pending
potential and deadlines survive without inventing a family. Later entity tags
cannot replace pending data.
Cooldowns move to the overworld clock at capture and are never restarted on bind.

Only encountered legacy entity data can be imported. Migration does not force
old chunks to load or recover entities that were already discarded. If an old
ceiling is discovered after extension growth has already been earned, the existing
growth record remains authoritative as described above.

Wrong types, invalid IDs, unsupported schemas and identity mismatches preserve
the original data in quarantine and disable custom powers. Malformed legacy
input likewise receives a preserved quarantine marker. No silent family or
potential reroll repairs an invalid save. Persistence follows native world saves;
these rules do not establish crash recovery or arbitrary edited-save recovery.

## Native decision window and resources

The optional `HunterCombatAIManagerMixin` offers a custom ability immediately
**before `HunterSkillLibrary.skillsFor`**, after native canonical-vessel priority.
Native threat/detection checks, fatigue recovery, global action readiness and its
decision interval run first. A successful custom action occupies that native
action window. The adapter yields the following window to native class skills;
if none acts, custom selection can resume after another shared delay.

Only an active, alive, initialized managed hunter with valid growth and powers
can cast. NoAI, staging helpers, retirement requests, retirement, injuries and
recovery exclude casting. Eligibility is also checked by ongoing effects. Optional
native classes stay behind `SocietyPowerAccess`; unmanaged hunters retain the
existing fail-closed resource fallback when they lack native player mana state.

Managed casts use the native **0–100 fatigue** pool. The adapter checks affordability
before executing and commits costs only if the shared operation succeeds. It
updates both native entity fatigue and profile fatigue, the native global-action
deadline, native skill-use counters and the saved family/ability deadlines, then
retains the native equipment combat trigger. A synchronous XP callback during
execution is merged into the final cast commit, preserving the newly earned
mastery and paying the successful cast once. Reentrant casts are rejected until
that commit finishes. Native counterattack expenditure and any later native
global deadline are retained when committing the outer cast. It creates no player
capability or NPC mana balance.

The initial cost mapping is provisional:

| Catalog cost band | NOMINAL | LOW | MEDIUM | HIGH | APEX |
| --- | --- | --- | --- | --- | --- |
| Base fatigue | 4 | 8 | 16 | 28 | 44 |

For native rank score `r` clamped to 1–6 and mastery `m` clamped to 1–100, the
charged cost is `max(2, ceil(base × (1.20 − 0.08 × (r − 1)) × (1 − 0.001 × (m − 1))))`.
The E..S base global delays are 110/90/75/60/45/30 ticks, multiplied by
`1 − (m − 1)/800`, rounded up and floored at 20 ticks. Ability cooldowns are at
least 50 ticks. These are balance rules, not measured combat parity across ranks.

Each family exposes at most 32 catalog abilities to the adapter. Ready choices
are ordered by their last use represented in the saved deadlines, then stable
ability ID. Each candidate must match the saved family, use supported operators,
fit its bounded useful range, meet its configured effective NPC mastery stage
and have a valid visible native target. Teleport
also rejects passengers and targets already close enough. Unsupported or
unsuccessful choices leave the native skill path available.

## Confirmed NPC Kinetic guards

New Kinetic acquisition is enabled for managed native Tanker, Fighter and Assassin
classes in this source candidate. Those are the exact pinned SLR classes with a
real block branch; Ranger dodges, Mage/Healer use wards, and unmanaged hunters have
no verified guard producer. This is a current runtime capability check, not a
permanent lore restriction. The filter runs before rarity/family selection and
before an ownership claim, including unassigned pending migrations. Existing,
assigned legacy and ledger-recovered families remain preserved even when the
current class cannot block. Other families retain their existing rules.

The exact pinned SLR `1.3.3` integration observes `HunterAIHelper.block` as called by
`HunterHurtProcedure.onEntityAttacked(LivingIncomingDamageEvent)`. Native SLR
still decides whether to block and performs the defense. The observer calls the
original method once and credits charge only when an initially uncanceled,
positive finite incoming hit is canceled by that successful block branch for
the same eligible managed defender and hostile attacking entity. Native target,
raid, guild and team protection still applies.

The credited amount is the incoming damage canceled at that event stage, before
armor and potion reductions. It is not an estimate of health loss. Dodge, ward,
ordinary hits, passive damage reductions, ally hits and unrelated canceled events
do not earn energy. The NPC block uses native particles and a shield-block sound;
it has no held-shield pose. The existing Epic Fight player guard bridge remains
separate because its pinned guard producers use player skill patches.

The shared transient charge keeps the player rules: 50% of confirmed blocked
damage, capacity 40, decay 0.05 per elapsed game tick, and at most one guard credit
per game tick. An eligible Beginner can release at least one charge toward its
validated native target. The release requires loaded line of sight and hostile
targets inside the 5.5-block range and forward cone, hits at most eight in stable
nearest-first order, and drains the stored charge before damage callbacks. Real
counterattacks may earn new charge, but cannot recursively release it before the
current action and native resource commit finish. Invalid targets or insufficient
charge do not spend charge, fatigue or cooldowns.

A successful release retains the existing `3 + energy × 0.65` damage and short
expanding wave. The wave records its originating ability and caster, so normal
eligibility, mastery and lifecycle rules also apply to it. Charge is tied to the
physical presence and is never saved in the native character profile; replacement,
level departure, death or loss of eligibility clears it. Saved family and
ability/global deadlines remain attached to the stable native identity.

Hunter Society cancels SLR's original hunter tick, including the only call that
normally advances `slr_hunter_defense_cd`. This previously left a managed
hunter's first defensive reaction on a permanent countdown. The existing server
entity-tick hook now decrements only that positive native counter once per
physical entity per server tick. It does not run suppressed SLR AI, touch unrelated
skill/backline timers, add a scheduler or fabricate a successful guard. The native
block still chooses and sets its own cooldown.

## Targets, aim and lifecycle

Primary and secondary effects use native hostility and visibility rules, raid
alliance checks, guild-support friendly-fire protection and SLR's existing
team/pet/shadow/PvP helper. Target and caster must share a level and the target
must be alive. The common engine also requires loaded line of sight. This
protection applies to debuffs and other effects as well as direct damage.

Managed NPC aim follows its validated native target. Chain starts at that target;
formation release and teleport do not depend on unrelated body gaze. A lost or
invalid target prevents a later formation release. Damage reads the hunter's own
intelligence, including when it has a player owner. Owning-player intelligence
does not amplify the NPC's attack.

Runtime state records its original family and originating ability. Mastery cap
changes immediately cancel newly disallowed effects; surviving effects also
recheck authority on subsequent ticks. Allowed lower-stage effects remain, and
potion cleanup preserves contributions applied by other sources. Earned mastery
is never reduced by a cap. The complete stages and ability mapping are documented
in [POWER_POLICY.md](POWER_POLICY.md).

Runtime state records its original family. Ineligibility, family changes,
death/removal and level departure clear transient state and tracked constructs;
timed effects independently reject an invalid actor or changed family. Existing
construct, effect, summon and timed-state budgets still apply. Selection adds no
offscreen combat, chunk loading or parallel scheduler. These bounds do not prove
a safe population size or large-battle frame rate.

## Supported families and remaining Phase 3 work

| Family | Managed NPC behavior in this candidate |
| --- | --- |
| Sans | Bone barrage, target-directed loaded-ground Shortcut and charged Gaster Blaster |
| Lightning | Native-stat reinforcement and protected target-led chain attack |
| Spirit Arsenal | Bounded floating-weapon formation with validated target aim on release |
| Kinetic | Confirmed native blocks earn bounded transient energy; normal native AI releases a protected forward shockwave using native fatigue and pacing |

The adapter does not equip donor items. Other catalog families, Authority abilities
and their distinct kits remain planned. Further Phase 3 work includes broader
squad tactics, extended public-rank presentation, encounter/loot mappings, balance
and population workloads.
The candidate now applies Phase 2.5 availability/ownership and NPC mastery
policies to new assignment and existing custom effects. Human NPCs remain capped
at X Hunter rank. Earned Transcendent power mastery does not confer the player's
System or beyond-X Authority path, and no Transcendent family kit is added here.

## Evidence and release gates

The preceding settings/mastery checkpoint passed compilation, 80 JUnit tests,
91 full-pack native GameTests, 54 GameTests with Hunter Society absent and 56
Python tests. Its rendered client passed 179 checks with 16 screenshots. The
Kinetic checkpoint adds actual native block/release, repeated defense, reentrancy,
lifecycle and owned-wave evidence; completed counts must be read from its matching
source run. Production JAR checks retain all 23 licensed
asset records and required notices.
CI and rendered-client run references are recorded against their source revisions
in [PR #5](https://github.com/anjo7778/Hunters-and-Gates/pull/5). Both native and
rendered-client gates must pass for the release source before promotion.

The evidence layers exercise different contracts:

- Pure tests cover immutable deadlines, bounded maps, saturation and initial
  potential migration. Storage GameTests exercise transformed native profile
  save/load, legacy adoption, replacement identity and quarantine. Additional
  fixtures invoke the real native save/discard methods for one owned presence,
  then verify pending save/load, replacement and offscreen binding; they do not
  rerun global startup reconciliation over the shared test server.
- Combat GameTests exercise the native decision hook, costs, eligibility, target
  protections and Kinetic guard/release behavior. Kinetic fixtures trigger actual
  incoming damage, preserve normal native reaction selection, check recurring
  defense countdowns and reject false credit or recursive casts. Shared runtime
  fixtures cover chain target choice, formation aim, own-stat damage and cleanup.
- The rendered fixture enables normal native AI on a managed Sans hunter, observes
  its actual cast, one native skill use, fatigue cost and target health loss, then
  requires a firing Gaster Blaster frame with the exact observed construct UUID,
  completed charge and positive beam length. A separate managed Tanker receives a
  real native blocked hit, then releases Kinetic through normal AI; capture must
  show the exact server-observed wave UUID while its production renderer is live.
  Guard charge, damage, native expenditure and deadlines are independently checked.
  The fixture retains the player visual checks.
- The client save/rejoin fixture stops and reopens the integrated server, compares
  a fresh native profile's growth/resources and checks family/cooldowns through a
  new presence UUID. It also checks saved Kinetic family/cooldowns without carrying
  transient energy into the replacement. Fixtures freeze only after their
  cast/damage captures. Hidden
  potential remains server-side; no inspection UI is added.

Fixtures use controlled targets and deterministic test setup. They do not replace
natural encounter testing, physical-input play, crash recovery or sustained
population profiling. See [POWER_PLATFORM.md](POWER_PLATFORM.md) for the shared
engine and promotion gates, and [MOD_INTEGRATION_PLAN.md](MOD_INTEGRATION_PLAN.md)
for additional mods outside this source change.
