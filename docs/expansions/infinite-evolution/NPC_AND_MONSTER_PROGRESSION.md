# NPC and monster progression

## Status and authority

This is the **accepted design and implementation contract** on the isolated
`planning/infinite-evolution-living-time` branch. The original design audited
main commit `86bfb6838065cc5703cf5fb989d1bc70b76e7c15`; implementation work now
extends that baseline on this branch. Source present here is not a merge,
release, or world activation. Existing worlds keep their settings. The continued
NPC growth, NPC Partial Authority and NPC Complete Authority switches are each
explicitly off until the world owner adopts the respective option.

The [expansion overview](../../INFINITE_EVOLUTION_EXPANSION.md) owns the complete
feature inventory and delivery status. [defaults.json](defaults.json) records
intended **new-world** defaults, not a deployed Minecraft configuration.
[Living Time and History](LIVING_TIME_AND_HISTORY.md) defines calendar,
offline-progression, story, and time-skip contracts. Existing worlds preserve
their settings until an explicit compatible migration; installing this design
does not reconfigure them. The intended new-world preset is separate from the
safe current implementation defaults.

The accepted direction removes the permanent X ceiling for eligible NPCs and
allows progression beyond God classification. It also permits monsters to keep
developing independently. An actor earns growth through its own activities and
opportunities; the player's level is never an input that silently raises its
strength. The player can become the strongest, and another actor can surpass the
player. Neither outcome is guaranteed.

### Implemented branch scope and proof boundaries

The branch has a real native continuation adapter, not only a level display.
`EvolutionProgress` stores exact level, XP and fractional learning progress inside
the existing native growth record. `NativeSocietyGrowthBridge` intercepts the
original native `awardXp` transaction for explicitly migrated profiles only.
Native scheduled training and raid producers increment their original activity
counters before that callback; those counters prevent replay. Enrollment awards
no historical XP. Pausing growth consumes new source checkpoints and preserves
already earned continuation, so re-enabling cannot bank the paused activity.

The pinned Hunter Society curve continues as `100 + 35L + 2L²` XP for the next
level, evaluated using exact integer arithmetic and a bounded search. The initial
learning efficiency is the native `0.85 + potential / 250` formula, frozen as an
exact permille value. Legacy hidden rank potential is not a continued level cap.
Native level/XP fields remain compatibility projections; the level field stops
at 100 while the canonical continuation keeps advancing. Player SLR progression
has **not** been replaced or proven numerically identical to this NPC curve.

Primitive native strength projections remain finite. A single shared native
damage-event adapter compares the attacker output and defender durability
relative to their real physical projections; it compensates for the inspected
native HP/attack limits without replacing hit detection, armor, dodge, death or
reward ownership. Equal extreme strengths cancel before conversion to floating
point. This is not literal arbitrary-precision native health. The current
supported save envelope bounds canonical level and XP to 12,000 bits and rejects
oversized decimal records; the codec accepts at most 4,096 digits per field.
An unsupported record is preserved through the existing quarantine mechanism,
not wrapped or reset. This is an explicit technical envelope, not a balanced
terminal level or a claim of mathematically unlimited machine storage.

The actual Society owner dossier shows continued level, remaining XP, earned
levels since migration, learning efficiency and current strength, separately
from registered Hunter rank. Packet fields are bounded; scientific notation is
presentation only. Public/visitor views do not gain those private measurements.
The native human-rank enum still ends at X. Numeric continuation does not create
an official God rank, God combat qualification, an NPC System or family Ascension.

The optional Authority path now has production source and custody adapters:

- Only the original witnessed native God encounter's real NPC death/drop path
  can issue a fragment. The receipt binds native instance, encounter, marker,
  stable Hunter, family and original physical drop. An arbitrary boss tag,
  copied stack, replacement ground entity or off-screen raid counter is not a
  discovery source.
- The original native NPC collects the physical item into its existing commerce
  escrow. The returning canonical home presence consumes that one item for a
  pending attunement. Possession or consumption alone grants no ability.
- Full authored family mastery is required; a grandfathered level-derived
  Transcendent checkpoint is insufficient. New useful outcomes after attunement
  complete two family trials through the same existing portfolio/evidence owner.
  Training, temporary targets, repeated target/encounter pairs and canceled hits
  cannot substitute for those outcomes.
- The first earned stage permits the existing Authority technique's primary
  operator. Complete requires its independent policy switch, an additional
  later fragment from another native instance, a second consumed item and later
  Complete trials; it also permits the existing accompanying ward. These are the
  current authored operators, not a claim that every future bespoke family
  Authority kit or Ascension has been implemented.
- Provenance, custody and grants extend the existing world-power saved owner and
  revision. Schema 1 remains the legacy format when the archive is empty; an
  Authority archive uses schema 2. Downgrades, future archives, malformed owner
  types and inconsistent cross-record provenance preserve the original data and
  pause that owner. Normal save/load round trips are distinct from crash recovery
  across the separate native item and world-policy files.
- All 15 eligible non-Sans families have authored trial definitions. Family
  availability, restricted opt-in, worldwide uniqueness, reservation and the
  existing Restricted/Balanced/Unrestricted mastery selector still apply.
  Disabling a permission suspends its effects and retains earned history and
  paid cooldowns. Neither Authority switch changes existing worlds automatically.

Authority component fixtures deliberately seed their earlier mastery, source
and trial backlog. They exercise actual original escrow consumption, real final
native casts, canceled hits, one native resource payment, qualification commits,
permission changes and codec quarantine. The separate optional
`npc_authority_native_acquisition` fixture traverses actual native party entry,
God encounter death/drops, original NPC pickup, return and attunement; its
disclosed controlled prerequisite is prior Gravity mastery. It expects
**Authority NONE, later trials pending**, not a fabricated full journey. Its
fresh-world/source-manifest verifier does not certify disk reopen or trial
completion. Test source and successful compilation are not passing native-run
evidence; the expansion overview and verification artifacts own those results.

Rare NPC Systems, authored God qualification, family Ascension, evolving talents,
and the full set of future monster ecologies remain separate work. The existing
monster continuation adapter uses stable native ecology identities, finite
resources and actual objective receipts; the root overview tracks its current
implementation and verification rather than treating all modes below as done.

## 1. Audited baseline and the policy being replaced

The original main implementation was more specific than the earlier
conversation's general promise of unlimited levels. This table describes that
audited baseline and the accepted changes; the branch scope above identifies
which integration now exists:

| Existing source or contract | Current behavior | Required future change |
| --- | --- | --- |
| [NpcGrowthProfile](../../../addon/src/main/java/com/huntersandgates/society/NpcGrowthProfile.java) | `HumanRank` contains E, D, C, B, A, S, SS, SSS, EX, X; growth is bounded by unlocked and fixed potential ceilings. | Replace the absolute X/potential ceiling policy through a versioned model; preserve earned ranks and registered assessments. |
| [NativeGrowthState](../../../addon/src/main/java/com/huntersandgates/society/NativeGrowthState.java) | Inline extension observes native training/raid/win totals, preserves baseline power and curve, and projects bounded rank growth. It owns neither native XP nor an independent timer. | Extend this authoritative path with verified outcomes, compatible progression representation, and migration. Do not introduce a competing character or XP ledger. |
| [NpcGrowthLedger](../../../addon/src/main/java/com/huntersandgates/society/NpcGrowthLedger.java) | Pure domain invariants require a threshold for every nonterminal human rank and have no next-rank threshold at X. | Version invariants and curve representation rather than merely appending ranks to an enum. |
| [NPC growth foundation](../../NPC_GROWTH_FOUNDATION.md) | Records frozen native growth rules, inline persistence, native mastery capped at 100, legacy potential, and public rank projection. | Audit all owners, limits, codecs, consumers, and native adapters before exposing an uncapped level. |
| [Power policy](../../POWER_POLICY.md) | Human NPCs stop at X; ordinary NPCs never receive the player's System; mastery restrictions and family acquisition use existing world policy. | Supersede the blanket progression ceiling for this expansion while retaining independent family acquisition and mastery controls. |
| [Power expansion contracts](../../POWER_EXPANSION_CONTRACTS.md) | NPC human potential stops at X; rare Partial Authority is allowed and Complete Authority defaults off; beyond-X policy is a separate decision. | This accepted expansion supplies that separate future policy decision. Eligible NPCs may earn beyond-X progression and Complete Authority under the new preset; existing saves and current runtime defaults are not silently changed. |

Earlier player-only beyond-X statements describe the prior policy. For this
expansion, ordinary NPCs can earn higher progression without becoming System
users. This supersession does **not** grant every family an Authority, remove
Sans exclusivity, award God qualification, or grant Ascension by reaching a
particular level.

Human rank, monster threat, native Gate rank, and equipment grade remain separate
scales. In particular, the existing native Gate API's Omega/God values must not
be copied into human rank fields or used as evidence of God qualification. See
[native encounter balance](../../NATIVE_ENCOUNTER_BALANCE.md).

## 2. One authoritative actor, several progression dimensions

| Dimension | Meaning and ownership contract |
| --- | --- |
| Hunter level and XP | General earned growth, using a compatible authoritative native progression path. The future extension must support continued development without a designed terminal level. |
| Official Hunter rank | Latest authorized evaluation; it can lag behind actual ability. An NPC cannot publish a private stat as an official assessment. |
| Actual combat strength | Derived from the native stat owner, abilities, mastery, equipment, condition, and encounter circumstances; not a single substitute for those systems. |
| Natural talent | Discipline-specific learning efficiency, preferences, and opportunity requirements; no permanent character maximum in the unlimited preset. |
| Combat experience | Evidence of meaningful encounters and learned tactics, separate from level and innate talent. |
| Physical conditioning | Strength, durability, endurance, and the limits imposed by injury or exhaustion. |
| Mana capacity and control | Available native resources and efficiency/precision; never a second addon mana balance. |
| Family mastery | Authored stages and earned milestones for each acquired family, with effective access governed by world and family policy. |
| Technique proficiency | Useful execution and improvement of a particular technique; no reward from rejected or repetitive meaningless actions. |
| Equipment proficiency | Experience with compatible weapons and equipment; does not replace actual item ownership or moveset support. |
| Job and specialization | Earned role development and authored job-change trials; not an automatic consequence of a rank label. |
| Transcendence | A distinct family progression milestone with its own conditions. |
| Authority | Partial or Complete Authority only for eligible families or specifically authored exceptional routes. |
| God qualification | Separate earned qualification and applicable world permission. |
| Family Ascension | Authored family evolution, after its prerequisites and trials; not granted by level, Authority possession, or a System flag alone. |

Two actors with the same level can differ greatly in tactics, specialization,
durability, resources, and available powers. Differences must remain explainable
through these records rather than hidden player-relative bonuses.

### Native ownership and curve compatibility

SLR remains the player progression owner. Hunter Society remains the managed
NPC profile, native XP, class, equipment, injury, scheduling, and combat owner.
The addon extends the established inline growth/power records and typed
`PowerHolder` identity. It must not create an alternative System, currency,
inventory, resource pool, or duplicate identity database to make a demo work.

The intended player/NPC progression relationship is a shared authoritative
progression contract and compatible base curve, with differences attributable
to actual talent, activities, resources, and configured NPC multipliers. The
current native player and NPC systems do not automatically satisfy that goal:
NPC native mastery XP, the existing human rank-training curve, and player levels
are not interchangeable quantities. Implementation must inspect the pinned
native APIs, document their units and limits, and version any required adapter
or native extension before promising equal level semantics.

Do not assign a new addon `level` merely to display large numbers while the
combat and XP owners still stop at their old limits. Do not overwrite native XP
to force a rank or power milestone. A compatible extension can store additional
fields under the existing authoritative actor, but all producers and consumers
must agree on that representation and its migration.

## 3. Unlimited progression and safe numbers

Unlimited means **no designed terminal gameplay level**. It does not mean Java
numbers, native health attributes, world storage, or rendering have infinite
capacity. Million-level examples from the conversation illustrate continued
progression; they establish neither implemented support nor rank thresholds.

Before activation, select and document:

1. The canonical level/XP representation, maximum supported serialized values,
   and comparison/formatting rules. Use a versioned extended representation if
   native numeric types are insufficient; do not rely on unchecked arithmetic.
2. Conversion into each native combat/stat API, including finite health, damage,
   mana, movement, range, cooldown, and client packet limits.
3. Curves that allow further meaningful growth without exponential native
   overflow, negative values, free zero-cost actions, or unbounded effect counts.
4. Behavior at an unsupported numeric boundary: preserve the actor and pending
   evidence, report the limitation, and prevent a corrupt award. Silent wrap,
   resetting an actor, or claiming infinite support while saturating every stat
   at the same value is unacceptable.
5. Bounded processing for a large earned award. A loop per level is not suitable
   for arbitrary catch-up; curve evaluation and checkpoints need a bounded or
   resumable algorithm.

Higher progression should broaden technique, efficiency, Authority applications,
and encounter choices as well as numeric strength. Effect budgets, collision
limits, animation pacing, and valid cooldown floors remain real constraints.
Those technical limits must be distinguished from a permanent progression cap.

## 4. Talent, builds, and personal growth

Generate a stable talent profile for each established native identity. Talents
may cover weapon disciplines, physical combat, magic, mana control, healing,
summoning, spatial techniques, and other authored disciplines. A specialist may
learn one discipline quickly and another slowly. Rarity, official rank, morality,
and the player's strength do not determine talent automatically.

Ordinary, talented, exceptional, prodigy, anomaly, transcendent, and divine were
offered as presentation categories for learning efficiency. Their population
weights, names, and multipliers are provisional. They do not establish seven
new ranks or seven immutable lifetime ceilings. Preserve them as tunable data
only after calibration against native population generation and actual play.

Exceptional teachers, discoveries, artifacts, breakthroughs, and sustained
practice may improve learning opportunities or efficiency. A breakthrough needs
a valid source and cannot be replayed by unloading an NPC or changing settings.
Existing worlds must not reroll talent whenever a presence entity is recreated.

Builds develop from available powers, training, instructors, equipment, injuries,
and chosen roles. Supported examples include a durable frontliner, berserker,
mage, assassin, guardian, healer, summoner, or versatile combat specialist. These
are specializations, not mandatory stat templates. Physical toughness and magic
are compatible; no family is forced into a one-hit-point caricature.

## 5. Activities, contribution, and experience

| Activity | Intended progression evidence | Conditions |
| --- | --- | --- |
| Conditioning and academy lessons | Useful practice and foundational proficiency | An actual session, eligible instruction/facility, time, resources, and participation. |
| Sparring | Technique and tactical practice | Valid opponents and learning value; distinguish training from lethal hostility. |
| Focused power training | Compatible mastery/proficiency evidence | Native resource costs and meaningful drills; stationary spam and rejected casts do not count. |
| Gate raids and missions | Earned combat/career growth | Real admitted participants, encounter objectives, finite supplies, and recorded outcomes. |
| Difficult encounters | Relevant combat experience | Contribution and challenge matter; merely being present or repeatedly harming oneself does not qualify. |
| Bosses and legendary trials | Exceptional earned progression | Authored eligibility and successful objectives, with one reward settlement. |
| Discovery and new techniques | Knowledge or mastery evidence | A real discovery, compatible family, validated technique, and stable event identity. |
| Healing, shielding, control, scouting, logistics | Appropriate shared encounter credit | Useful attributable contribution to a valid objective; no repeated overheal or artificial damage farming. |

Experience considers enemy challenge, effective contribution, encounter risk,
and diminishing value of trivial repetition. Exact formulas are provisional.
Higher level does not make every E-rank monster worth a high-level reward.
Defeating an opponent is not the only way to contribute, and a finishing blow
must not monopolize a support team's credit.

All award producers must submit server-owned evidence to the established owner.
Evidence records identify the actor, activity/encounter, ordered event or
checkpoint, successful outcome, contribution, costs, and applicable rule version.
Do not invent missing historical encounters from cumulative counters; the current
adapter already distinguishes a latest known raid from older aggregate history.

NPCs have finite time, money, equipment, travel, access, and recovery needs.
Activities compete for those resources. An off-screen raid cannot also leave its
participants available for a simultaneous local mission. Changing day length
does not multiply a completed raid's XP or create additional completed sessions.
Training activities declare their actual duration and clock owner.

## 6. Schedules, ambitions, and aging

Daily schedules combine training, missions, preparation, equipment maintenance,
recovery, paid work, travel, relationships, meals, leisure, and sleep as appropriate
to an NPC. Use the shared calendar and scheduling owners described in
[Living Time and History](LIVING_TIME_AND_HISTORY.md); no second daily timer.

Long-term ambitions include becoming strongest, surpassing a rival, wealth,
protecting family, leading a guild, revenge, political control, immortality,
divine progression, and retirement. They influence choices and risk tolerance,
not free XP. A power-obsessed villain may progress quickly because of its actions;
being evil alone grants no growth modifier. A complacent or retired Hunter may
stop undertaking dangerous activities.

NPCs can seek mentors, move to stronger guilds, change country, buy equipment,
teach compatible techniques, and train apprentices. Public fame requires a
known accomplishment. Academies cannot teach an incompatible innate family just
because a famous Hunter demonstrated its signature technique.

Age, experience, physical condition, and lifespan remain separate. Young
Hunters may learn quickly; veterans retain tactical expertise. Physical decline
depends on the applicable physiology and powers. Extended life or immortality
must be supported by an earned ability or explicit authored condition. High
level alone does not grant it, and immortality does not imply invulnerability.

## 7. Breakthroughs and family evolution

Accepted breakthrough categories include physical awakening, mana awakening,
second awakening, combat enlightenment, power evolution, Transcendence,
Authority acquisition/evolution, God qualification, and family Ascension. Each
has authored prerequisites, evidence, costs, consequences, and replay protection.

Near-death encounters can contribute to an exceptional breakthrough when its
conditions allow. They must not make deliberately farming lethal damage the
optimal universal training method. A crisis is not an automatic resurrection,
full heal, qualification, or ability unlock.

NPC signature techniques use validated family-specific abilities and compatible
modifiers. Do not generate unrestricted executable powers. A fire specialist can
develop increasingly sophisticated flames without automatically gaining true
Authority; the earlier conversational fire-to-Authority example requires an
explicit exceptional evolution/fusion route before it is valid.

The selective eligibility rules in
[Complete Family Expansion](../../COMPLETE_FAMILY_EXPANSION.md) remain authoritative
for family identity. Partial and Complete Authority remain distinct. Fragments
can be discovered, owned, traded, or attuned under their existing ownership and
compatibility rules; possession does not confer Authority or God rank.

The future new-world preset permits eligible NPCs to attempt earned beyond-X,
God, Ascension, and Complete Authority progression. It grants none at world
creation. Existing per-family and world restrictions still apply. Enabling
unlimited level progression must not turn a Restricted mastery policy into
Unrestricted, enable an ineligible family, or reset a saved earned milestone.

## 8. Ordinary Hunters and optional NPC System users

| Capability | Ordinary awakened NPC | Actual NPC System user |
| --- | --- | --- |
| Internal level/stat growth | Through validated training, encounters, and compatible progression | Same authoritative progression contract, plus authored System opportunities. |
| Mastery, jobs, Transcendence | Earned under family and world rules | Earned under the same eligibility rules. |
| God/Authority/Ascension eligibility | Available where the new-world policy and family permit | System ownership does not waive those requirements. |
| A System interface or narrative notifications | No automatic grant | Only the implemented System template's facilities. |
| Instant stat allocation | No System allocation route | Only if authored and supported by the native actor adapter. |
| System inventory, quests, and exclusive rewards | No automatic grant | Only actual supported facilities, real ownership, and earned settlement. |
| Sans or another player-exclusive family | Unavailable while that restriction applies | Still unavailable while that restriction applies. |

**Rare NPC System users are optional and off by default in the future preset.**
Rarity and acquisition conditions remain uncalibrated. Enabling them is an
explicit world choice; it does not convert every NPC or silently grant a System
to an existing character.

Different NPC Systems may have authored identities, goals, quests, and incentives.
They share the established authoritative progression and item owners; they are
not parallel free-running XP or inventory economies. Audit native NPC support
before implementation. If a player-only native API cannot represent an NPC,
provide a reviewed compatible actor adapter or keep that facility unavailable;
never spoof player identity or overwrite the player's System ownership.

System identity is independent of family rarity, hunter rank, morality, and
worldwide uniqueness. An NPC System user can be a rival, ally, or antagonist.
Copying, theft, fusion, artifacts, and System rewards all pass the same family
availability, restricted opt-in, reservation, ownership, mastery, and resource
checks. Sans stays player-exclusive unless the user explicitly changes that rule.

## 9. Combat growth and native movesets

Experience can improve dodging, blocking, parrying, resource management,
positioning, coordinated attacks, targeting, equipment choices, retreat,
recognition of illusions, and counters to known powers. Distinguish an actor's
decision quality from its native attack execution.

Use verified native Epic Fight/WoM movesets and existing combat integration where
the NPC's actual entity and weapon support them. Do not replace the user's
preferred movesets with custom approximations, and do not claim every civilian
or donor entity supports Epic Fight merely because Hunters do. Any unsupported
entity/weapon pairing is an explicit integration task.

Counter knowledge must have provenance: observation, survived encounters,
training, trusted intelligence, or research. Repeated public use can reveal a
player's tactics; an unobserved private build does not become universal NPC
knowledge. Counters have costs, limits, and counterplay. Experience can let a
lower-level specialist defeat an inexperienced opponent, without making level
or resource differences irrelevant.

Growth uses the same combat reality for heroes, villains, allies, and rivals.
Existing native fatigue, global action delay, targeting, ownership, and cooldown
commits remain in force. An XP callback during an attack must not overwrite
newly earned progression or skip payment for that attack.

## 10. Monster ecology and independent growth

Monsters receive a compatible persistent growth model appropriate to their
species and identity. It includes biological/magical development, useful combat
experience, mana absorption where supported by the environment, learned powers,
adaptation, and possible evolution. Intelligence and social organization vary by
species and individual; not every creature is a human strategist.

| Mechanism | Intended behavior |
| --- | --- |
| Experience and survival | Encounters, contribution, injury, recovery, and survival affect development. Ordinary despawning/replacement must not duplicate a persistent champion. |
| Mana-rich habitats | Available environmental resources affect growth and attract competition; resources are not invented for a desired level. |
| Species evolution | Authored compatible forms and conditions, retaining identity, history, and appropriate equipment/ownership. |
| Tactical adaptation | Responses to observed or shared threats, bounded by memory and species capability. No instant universal immunity. |
| Champions and ancient beings | Exceptional individuals with a coherent origin, age, achievements, or authored encounter history. A rare ancient start is distinguishable from simulated earned growth. |
| Intelligent societies | Territories, leaders, organized raids, supplies, alliances, and monster kingdoms where supported by the species. |
| Transcendent/divine evolution | Earned or explicitly authored higher forms and eligible Authorities, with native protections and encounters integrated. |
| Higher-dimensional threats | New realms and encounters beyond familiar classifications, with readable threat information and meaningful rewards. |

Species have different growth opportunities; a long-lived exceptional goblin
could evolve far beyond its starting form if an authored route allows it. This
does not make ordinary goblins scale to the player or promise that every species
can reach every power type.

Keep habitats, territorial pressures, food/mana supply, casualties, reproduction
or repopulation, and recovery in the world model where relevant. Stronger
predators cannot consume an inexhaustible stream of fabricated prey solely to
gain XP. Equivalent player/NPC encounters need consistent reward and resource
accounting.

## 11. Gates, eras, and challenge distribution

Gates may reflect dimensional activity, realm origin, mana conditions, invasion
history, discoveries, and other recorded world events. World eras depend on
qualifying events; elapsed years alone are not an automatic unlock. New realms
can introduce stronger inhabitants without retroactively increasing every
existing local monster's level.

E-rank and other beginner content must continue to exist for newly awakened
Hunters. Higher threats are added to an ecology and encounter distribution, not
substituted for the whole population. Ordinary districts need coherent exposure,
containment, evacuation, and recovery behavior so that growth does not inevitably
empty the world.

The previous tables ranging from ordinary monsters to primordial beings are
illustrative labels, not exact level bands or native rank thresholds. Define
actual encounter difficulty using ability matchups, team composition, resources,
conditions, and validated stats. Reaching a high monster level does not bypass
native God protections or grant an NPC a player-only Divine Blade exception.
Any new compatible damage/qualification route needs its own implementation and
acceptance.

| Offered mode | Meaning |
| --- | --- |
| Static | No progression-driven change to existing monster strength; authored encounters retain their configured difficulty. |
| Natural | Individual monsters and populations develop through their own resolved activities and environment. |
| Dynamic | Encounter availability and new threats respond to actual world conditions and dimensional events. |
| Adaptive | Explicitly identified optional trials may scale to admitted participants, with advertised rules and controlled rewards. |
| Cataclysmic | An opt-in aggressive world-development preset with faster or more frequent dangerous developments; numeric settings require calibration. |

The intended default combines **Natural and Dynamic**. Model these as compatible
components rather than accidentally making the UI choose only one. Adaptive
scaling is disabled for ordinary world encounters. Cataclysmic changes rates and
conditions; it must not create unexplained levels or waive story protection.

## 12. Persistent simulation, rivals, and public knowledge

The same actor uses full nearby gameplay, simplified relevant regional activity,
or distant event simulation according to the existing society/world owners.
Moving between representations does not create a new identity, free heal,
replacement inventory, talent reroll, or second reward settlement.

Off-screen activities resolve actual participants, travel, admission, supplies,
challenge, contribution, success/failure, injury, loot, and growth. No elapsed
time alone proves a successful raid. Large populations use bounded work,
resumable event batches, and persistence checkpoints; they do not materialize
thousands of entities or simulate every tick of a century.

Rivalries, friendships, grudges, cooperation, and nemesis histories operate
between NPCs as well as with the player. A spared enemy can train, change goals,
gain equipment, or become an ally. Return encounters are contingent on survival
and events; no guarantee makes the rival stronger than the player.

Evil Hunters and criminal guilds use the same progression rules. Loot, theft,
research, extortion, and recruitment require their own lawful/hostile simulation
outcomes and consequences, not special villain XP. The broader faction design
and criminal threat classification belong to the
[expansion overview](../../INFINITE_EVOLUTION_EXPANSION.md).

Rankings include known Hunters, guilds, wanted actors, rising talent, and
historical/deceased legends. The public display uses known assessments and
records. Unknown strength remains unknown, and hidden potential/actual stats
must not leak through leaderboard packets. A rumor is not a verified measurement.
False evaluations and concealment use detection and investigation rules rather
than rewriting the true authoritative actor.

## 13. Settings and intended defaults

These are design controls. The canonical machine-readable preset is
[defaults.json](defaults.json). A control is not implemented merely because it
appears there. Numeric learning rates, population shares, rarity, training
durations, and encounter thresholds remain provisional until calibrated.

| Control | Offered choices and intended policy |
| --- | --- |
| NPC maximum level | Unlimited by default; optional finite owner-selected cap. Earlier numeric cap examples were UI proposals, not rank definitions. |
| NPC experience multiplier | Configurable. Equal-base progression is the baseline; slow, competitive, extreme, and rapid presets need measured numeric tuning. |
| NPCs surpassing the player | Allowed by earned independent progression; no forced catch-up. |
| Artificial player-level scaling | Off. It is not a hidden difficulty feature. |
| NPC mastery restrictions | Keep Restricted, Balanced, and Unrestricted plus per-family overrides. Existing saved choices remain authoritative. Unlimited general growth does not override a deliberate mastery restriction. |
| Restricted mastery | Limits available mastery/abilities according to the explicit configured policy while retaining earned history. |
| Balanced mastery | Uses individual aptitude, learning, authored milestones, and energy/resource limits; it must not accidentally restore a permanent overall level ceiling. |
| Unrestricted mastery | Allows all eligible family stages to be earned; no instant mastery, free energy, or family availability bypass. |
| NPC God qualification, evolution, Ascension | Future preset permits attempts and earned acquisition under the relevant world/family rules. |
| NPC Complete Authority | Future preset permits earned acquisition for eligible families; current default-off saves are preserved until migration. |
| Rare NPC Systems | Optional, off by default; acquisition rates/conditions provisional. |
| Autonomous training and dungeon progression | Intended enabled with actual outcomes, native admission, supplies, schedules, and recovery. |
| NPC immortality acquisition | Permitted when earned and supported by the actor's abilities; not an automatic level reward. |
| NPC rivalries and evil NPC progression | Intended enabled, using persistent relationships and the same growth rules. |
| Permanent NPC deaths | Configurable under the expansion's death and campaign-dependency policies; not enabled by a mere growth counter. |
| Off-screen simulation | Intended enabled while the world runs, with budgets and native identity/resource ownership. |
| Offline world progression | Disabled by default; opt-in modes and limits are defined by Living Time. |
| Player-exclusive powers | Preserve the existing availability controls and Sans default. |
| Monster progression | Natural plus Dynamic by default; retain Static, explicit Adaptive trials, and Cataclysmic options. |

The old balanced aptitude field and the old potential ceiling are separate
concepts. Their future migration must be explicit; simply renaming either field
does not implement evolving talent. Lowering an effective ability cap should
suspend newly disallowed effects without erasing earned history or refunding
cooldowns. Lowering a level cap must not destroy existing strength silently;
define an explicit policy for existing above-cap actors before exposing that edit.

## 14. Migration and implementation dependencies

Before enabling this expansion in an existing world:

1. **Audit the pinned native runtime.** Identify every hard limit and API consumer
   in player/NPC XP, rank, training, stats, packet serialization, combat, Gates,
   rewards, evaluations, and UI. Confirm optional Hunter Society behavior too.
2. **Version the profile and curve.** Preserve stable hunter identity, awakening,
   current and registered ranks, native level/XP, original power baselines,
   partial earned progress, exact frozen curve, consumed activity counters,
   sequence, injuries, class, equipment, family, and cooldowns. Do not reinterpret
   old enum ordinals as new rank categories.
3. **Preserve ownership.** Extend the existing native inline record and world
   power owner. Keep typed holder keys and worldwide claims. A presence UUID or
   new System template must not create a second holder for the same Hunter.
4. **Migrate potential deliberately.** Retain the legacy ceiling as historical
   data and define a reviewed deterministic transition to the new growth model.
   Do not reroll talent, lower earned strength, or translate an old ceiling into
   free levels, Authority, or qualification. Existing fixed mastery aptitude also
   needs its own defined compatibility rule.
5. **Avoid retrospective rewards.** Enrollment checkpoints stay consumed;
   discarded excess at an old ceiling cannot be reconstructed as banked XP.
   Unknown historical raid difficulty cannot be invented. A migration awards no
   missing decades of progress merely because the cap was removed.
6. **Preserve mastery correctly.** Grandfather the existing earned primary-family
   stage once where required by the power contracts. New families begin at their
   valid initial stage. A large new level must not grant all family mastery or
   restore suspended skills without checking effective policy.
7. **Retain native adapters.** Native E..S carrier fields and human extended
   evaluations are distinct. Add future rank presentation through a compatible
   mapping instead of writing unsupported Omega/God strings into native fields.
8. **Treat economic and combat integration as requirements.** Finite supplies,
   native party admission, discoveries, unique items, property, appointments,
   equipment compatibility, and actual damage protections must work together.
   NPC crafting remains limited to X-grade finished equipment; Omega/God items
   remain discovery-only and never imply their owner's Hunter rank.
9. **Preserve invalid or future data.** Unknown schemas, incompatible curves,
   missing ownership, malformed counters, or unsupported numeric values retain
   their original records in the established quarantine path. Do not enroll a
   fresh actor over corrupt state. Backups and explicit recovery precede any
   destructive reset.
10. **Make policy activation explicit.** The new-world preset and existing-world
    migration are separate operations. Validate stored settings and family
    exceptions before activation. No automatic merge, release, or migration is
    implied by this design branch.

## 15. Acceptance checklist

These remain full-expansion acceptance gates, **not a claim that every item is
passing because its source or a focused test exists**. Unit/domain tests, native
integration, save/reopen, rendered behavior, and performance measurements each
prove different things. See the branch scope and verification artifacts for
the narrower checks actually completed.

### Identity, growth, and native ownership

- [ ] One managed Hunter retains the same identity, XP owner, equipment, talent,
  milestones, and cooldowns across presence replacement, dimension travel,
  unloading, native record replacement, and save/reopen.
- [ ] Replaying the same training, raid, support contribution, or breakthrough
  grants nothing twice, including when a native XP callback occurs during a cast.
- [ ] Changing only the absent player's level does not alter otherwise identical
  NPC progression, monster growth, or normal encounter generation.
- [ ] Higher progression is reflected in the real authoritative native combat
  and progression owners, not only in an addon display value.
- [ ] Shared curve/adapter units are documented and tested; no migration copies
  rank-training units into native XP as if they were the same currency.
- [ ] Trivial encounters, overheal, self-damage, allies, temporary summons,
  rejected actions, and stationary spam cannot produce unlimited reward loops.
- [ ] Support contributions, training costs, raid supplies, travel, fatigue,
  injuries, and recovery produce coherent native outcomes.

### Powers, Systems, and restrictions

- [ ] Ordinary NPC progression does not grant System-only quests, inventory,
  allocation, notifications, or ownership.
- [ ] NPC Systems remain disabled in the future default preset and require a
  supported explicit acquisition route when enabled.
- [ ] System ownership, artifacts, fusion, copying, or theft cannot bypass Sans
  exclusivity, restricted opt-in, worldwide uniqueness, reservation, or family
  eligibility.
- [ ] Beyond-X growth does not automatically grant Transcendence, Partial or
  Complete Authority, God qualification, or family Ascension.
- [ ] Restricted/Balanced/Unrestricted policies and per-family overrides retain
  earned history while suspending only effects that become disallowed.
- [ ] NPC tactics use observed knowledge and verified native movesets; no hidden
  player-build disclosure or unsupported blanket animation claim.

### Migration, high values, and public information

- [ ] Existing E..X profiles preserve their earned state, frozen curve evidence,
  consumed checkpoints, and settings; migration is idempotent and rewards no
  discarded historical progress.
- [ ] Very large awards, levels, comparisons, serialization, and native stat
  conversions cannot wrap, become NaN/infinite, erase progress, or stall a tick.
- [ ] Numeric boundary behavior and maximum supported representations are
  explicit; test cases do not equate finite-type saturation with uncapped growth.
- [ ] Native carrier ranks, actual strength, official assessments, monster
  threat, Gate difficulty, and gear grade remain distinct.
- [ ] Rankings, nameplates, news, and client packets expose authorized knowledge
  only; hidden potential and unmeasured strength are not leaked.
- [ ] Unknown schemas/corrupt records preserve original data and do not produce
  replacement identities or fresh talent rolls.

### Monsters, world simulation, and performance

- [ ] Natural and Dynamic modes operate together; beginner encounters remain
  available in an advanced world without universal player-relative scaling.
- [ ] Species evolution and persistent champions retain identity and valid
  histories; respawn/despawn or layer transitions cannot duplicate them.
- [ ] Explicit Adaptive trials identify their rules and participants, prevent
  reward farming, and do not change ordinary world monsters.
- [ ] Native God defenses and qualification checks are exercised using actual
  eligible combatants; a label or large stat is not accepted as authorization.
- [ ] Off-screen resolution settles finite resources, injuries, discoveries,
  deaths, and rewards once; concurrent activities cannot reuse the same actor,
  unique item, or supplies.
- [ ] Large populations and long catch-up runs remain within measured budgets
  with resumable work, save/reopen checkpoints, and no unbounded entity spawning.
- [ ] Offline-default, manual-skip, calendar, and protected-campaign behavior pass
  the sibling Living Time acceptance gates before integrated activation.

Main remains bounded by its existing implementation until reviewed changes are
merged and explicitly adopted. This isolated branch includes real optional
native adapters and their proofs while preserving the full accepted design;
it does not certify that every future progression feature is finished or enable
them in a user's world merely by existing.
