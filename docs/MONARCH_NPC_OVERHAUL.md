# Monarch powers and ordinary NPC progression

Accepted direction: 2026-12-06. Development branch:
`feature/monarch-npc-progression-20261206`.

This is the implementation and acceptance record for the user's request to
replace the broad power-family expansion with nine deep Monarch powers and to
give ordinary NPCs bounded growth, careers and useful teamwork. The request
supersedes new development of the old 74-family catalogue. Existing identifiers,
earned abilities, ownership, mastery and saves remain compatibility inputs.
The other power workers and independent city/economy branches remain intact.

The branch implements core techniques and authentic NPC ascension for all nine
identities. The continuation adds earned Frost guardians/fortifications and Iron
Body counter/protection refinements through the existing casts. Later development
adds earned Shadow command/general/legion service, dragon and beast reserve
formations, and [finite Sovereign Resistance](MONARCH_SOVEREIGN_RESISTANCE.md).
The [army controls](MONARCH_ARMY_ORDERS.md) document their exact ownership and
payment boundaries. [Earned Monarch Authority](MONARCH_AUTHORITY.md) adds original
physical fragments, native custody/trading, separate attunement and later
power-specific trials, and Partial/Complete gameplay. Player Judgment retains
its separate [authored Hall route](JUDGMENT_AUTHORITY.md). These additions require their own current-source validation;
the historical verification tables below retain their original source commits.
This is a
playable implementation, not a measured claim of endgame parity with Shadow or
a completed release. Source-specific verification, larger army development and
world integration remain distinguished below.

## World rules

The existing world power policy now carries versioned Monarch settings. The
existing owner/revision checks authorize edits; there is no second world-policy
file. Old policies decode as Existing progression. Adoption is explicit in the
existing World Settings -> NPC mastery page or through:

```text
/huntermonarch world mode living_world
/huntermonarch world reawakening false
/huntermonarch world candidate_chance 1000
```

The last value is a deterministic eligibility chance per million, not a random
roll every tick. The initial 1,000-per-million value is a provisional balance
setting, not measured population evidence. Eligibility never bypasses native
career availability, power restrictions, earned trials or kit readiness.

First adoption through these controls expands an **untouched default** awakening
pool to the eligible reduced roster and common techniques. This makes Ice and
Super Strength naturally reachable; their historical default weights were zero.
Existing custom family rules or rarity pools remain exact, including deliberate
zero odds, reservations and exclusions. Changing an already adopted mode does
not reset those settings. No existing character is redrawn.

Use `/huntermonarch status` for the player's native lineage,
`/huntermonarch selection` to reopen legitimately earned native Job Change
selection, and `/huntermonarch inspect` beside a visible Hunter for their saved
candidacy and any current blocker. `/huntermonarch roster` describes all nine
design identities; it does not grant them. `/huntermonarch development` shows
the actual saved specialization outcomes, distinct targets and encounters.
Inspecting an authenticated NPC also shows its available development. Void
owners can inspect their four routes with `/huntermonarch routes` and select a
slot with `/huntermonarch routes select <1-4>`.

| Mode | Ordinary progression | NPC candidacy | New Monarch claims |
| --- | --- | --- | --- |
| Existing progression | Preserve previous rules | Preserve previous behavior | Preserve native behavior |
| Player exclusive | Bounded ordinary growth | No new NPC candidacy | Player only; unique native claim |
| Unique Monarchs | Bounded ordinary growth | Existing candidates may continue; no new automatic candidacy | One holder per identity |
| Living world | Bounded ordinary growth | Rare, independent earned candidates | One holder per identity |
| Unrestricted | Bounded ordinary growth | Independent earned candidates | Multiple holders where native rules permit |

The existing Restricted / Balanced / Unrestricted **mastery** controls remain
independent. Unrestricted population does not grant mastery, Authority, infinite
resources or bypass a tighter native Vessel limit.

Unique Monarchs preserves eligible saved candidates but does not introduce new
ones automatically. An authored NPC introduction workflow is not implemented.

New acquisition is limited to the roster's stable component families and the
small common-technique catalogue. `enabled` is not turned off for old families:
doing so would break their saved runtime abilities. Previously held families
remain usable under their existing runtime restrictions. Retired IDs remain in
the catalogue and saved ownership. New family weights cannot bypass the roster.

Adoption never assigns a Monarch, resets a job, clears a native cooldown,
rerolls potential, grants a System, changes a player's level or takes away
already earned strength. Native progression and profession payments keep their
existing owners.

## Approved roster and distinct long-term development

| Monarch | Stable identity / component | Distinct development | Endgame identity |
| --- | --- | --- | --- |
| Shadow | Native `sololeveling:ashborn` | Existing shadow army and generals | Persistent warfare, extraction and recovery |
| Destruction | Native `sololeveling:antares`; `destruction`, `dragon` | Dragon heart and finite dragon legion | Burst, siege and destructive pressure |
| Judgment | Existing `huntersgates:soul_warden`; `sans` | Soul mastery, Osteoforge, Gaster formations and Colossus | Durable melee/magic combat, soul and gravity control |
| Frost | Native `sololeveling:sillad`; `ice` | Winter domain, guardians and fortifications | Territory and battlefield control |
| Evolution | Native `sololeveling:rakan`; `adaptation`, beast techniques | Earned traits, forms and beast lineage | Adaptation and flexible fighting styles |
| Plague | Registered `huntersgates:plague`; poison/regeneration techniques | Specialized organisms and bounded colonies | Sustained pressure, infection and recovery |
| Iron Body | Registered `huntersgates:iron_body`; strength/reinforcement | Body, defenses and native melee techniques | Individual frontline strength and durability |
| Creation | Registered `huntersgates:creation`; creation/projection/arsenal | Equipment, constructs and finite workshops | Preparation, equipment and constructed support |
| Void | Registered `huntersgates:void`; dimensional/portal techniques | Owned routes, spatial techniques and dimensions | Mobility and spatial control |

Mapping a native identity does not certify that its upstream kit implements our
full custom design. In pinned SLR, Ashborn is classified as `Vessel.Kind.RULER`;
the adapter therefore matches the actual stable identity, not kind alone.
Legacy native jobs outside this roster remain saved and are not silently
renamed or converted. Active revised modes reject new non-roster Monarch job
selection; existing native holders and unrelated native Ruler paths survive.

### Shared earned admission

All nine playable NPC paths require their
already owned primary family, actual earned Master mastery, a current effective
Master cap, the completed native career trial, an eligible living character and
an available claim in the real native Vessel ledger. Merely assigning the same
family, storing a level or completing career counters is insufficient. The
original native dynamic-progression switch also pauses future candidacy and
ascension. A restricted primary family cannot be replaced by an allowed
supporting family to bank candidacy history. Shadow additionally needs an
actual witnessed eligible hostile defeat and a saved retainer. NPC Judgment
also requires the world owner to opt Sans into NPC availability; its default
player-exclusive family rule remains enforced.

### Frost and Iron Body core techniques

| Technique | Actual runtime behavior |
| --- | --- |
| Winter Sovereignty | A finite seven-block field targets at most eight visible hostiles. Three confirmed damage pulses shatter a target; heat or lost exposure breaks the sequence. Learned Cold Bastion can raise three attackable ice pillars. No terrain is changed. |
| Frost Monarch Manifestation | Temporary native movement, armor, melee and knockback modifiers, with a native resistance effect and an ice mantle. Learned Winter Guardian adds one finite attackable ice body to the same paid cast. |
| Iron Monarch Rebuke | A finite 36-point mitigation reserve absorbs at most 65% of each incoming hit. Half of the blocked amount retaliates only against a valid attacker within five visible blocks. Earned counters and positioned ally protection use that same finite source; its reserve never recharges. |
| Iron Body Manifestation | Temporary native melee, armor and knockback modifiers with a distinct mantle; the original weapon moveset remains in use. |

All four techniques require the exact authenticated Monarch identity and earned
Master mastery on every cast and delayed lease. They use the existing native
player mana or Society fatigue, cooldowns, tactical window, targeting and shared
effect budgets. Ordinary family holders cannot use them. The following refinements deepen these
existing techniques without adding another cast list or changing their native
resource prices, cooldowns or lifetime. Measured Shadow parity remains unproven.

Iron Body is registered as a real contributed player Vessel. Its native
selection requires System level 100, earned Master Super Strength and the
original native Job Change eligibility. A one-use scope protects the actual
native assignment; direct assignment, creative/free and operator-opened
selection cannot manufacture the job. Frost retains native Sillad selection;
its added techniques require owned Master Ice and native System level 100.

### Earned Frost and Iron Body refinements

The continuation after the verified core checkpoint adds five optional
certificates inside the original Ice and Super Strength portfolios. They require
authenticated Monarch ownership, earned/effective Master, permitted progression,
under-pressure outcomes and the exact paid native source. Direct engine execution
without a native payment cannot earn these records or fund the new mechanics.
The shared distinct-target/encounter filters remain authoritative. No new XP,
ability IDs, player animation system or ordinary Master requirement is introduced.

| Certificate | Earned through | Result |
| --- | --- | --- |
| Winter Guardian | Nine confirmed Winter-domain outcomes; at least three opponents and three encounters | A later paid manifestation can deploy one 32-health ice guardian for the original cast lifetime. |
| Cold Bastion | After Guardian, six actual guardian damage outcomes; at least three opponents and three encounters | A later paid Winter domain can deploy three anchored, 16-health ice pillars. |
| Tempered Counter | Six actual Rebuke guard outcomes; at least three opponents and two encounters | Store a short counter against the responsible attacker, then spend it through a confirmed native melee hit. |
| Living Rampart | Six useful native melee hits while manifested; at least three opponents and two encounters | Interpose between a nearby ally and a direct attacker to spend the existing Rebuke reserve protecting that ally. |
| Breach Counter | After Counter and Rampart, six actual ally-protection outcomes; at least three opponents and two encounters | A successful charged native melee hit can distribute its finite stored impact across at most two other nearby visible hostiles. |

Frost's guardian is a real temporary native-health body with a visible ice model.
It uses loaded collision-safe movement, an ordinary attack cadence and bounded
native target selection. Its actual damage is attributed as summon assistance,
not as the owner's melee. Fire disables its attacks and deals doubled native fire
damage. Unsafe, occupied or unbudgeted deployment locations create no body.

Cold Bastion pillars occupy the visible attackable space and remain anchored at
the cast location. A crossing hostile attack can spend actual pillar health to
prevent at most 75% of that hit, capped at eight points per interception. Native
immunity frames and incoming-damage cancellation remain intact: protection cannot
claim health that was not actually spent. Flanking, heat, destruction, losing the
source and leaving its leash provide counterplay. There are no terrain writes,
free replacement blocks, item drops or permanent constructs. The bodies share
existing owner/regional construct limits and tournament restrictions.

Iron's new responses do not replenish the original 36-point reserve. Rampart
requires actual body interposition within four blocks of an ally and protects
at most 35% of a direct attack. Indirect projectiles and flanking bypass it; one
external intercession is considered per incoming hit. Ordinary self-defense can
still apply to the remaining damage under its original rules.

Tempered Counter stores 25% of genuinely prevented hostile harm, with a maximum
of six impact for one aggressor, nine across the whole cast, and four tracked
aggressors. A confirmed direct native melee hit against the same visible attacker
within five blocks spends that receipt once on native knockback. The original
Epic Fight/WoM weapon attack remains intact. Breach divides at most six of that
stored impact between two secondary hostiles within three blocks; it does not
add another hit to the primary target or reset immunity frames. Secondary waves
cannot recursively fund further counters or protection certificates.

Unused counters expire after 60 normal ticks, escape from range/sight, source
cleanup, or reserve exhaustion. Consumption and expiry never refund the cast's
impact budget. Learned certificates persist with the original portfolio; live
bodies, counter receipts and protection do not survive their original source.
`/huntermonarch development` and authenticated NPC inspection explain the saved
requirements and actual benefits.

The focused verification below must distinguish supplied Master/native identity
or completed-certificate setup from outcomes earned during the run. The first
Guardian-unlock scenario is scoped to this specialization journey; it does not
claim a complete new-player awakening-to-endgame playthrough.

### Remaining Monarch core techniques

The current catalogue adds **21 exact Monarch techniques** across the preserved
families: 19 are available to qualified players and NPCs; two are NPC Shadow
adapters. Native player Shadow remains owned by SLR. Registering these adapters
never gives an NPC player capabilities, a System, or native player-only skills.

| Monarch | Implemented core mechanics | Persistent earned development |
| --- | --- | --- |
| Shadow | Two NPC-only adapters deploy authenticated retained creatures and a finite Shadow mantle. Real hostile defeat provenance is required; allied, farm, temporary and player bodies are rejected. | The initial six stored retainers and three active bodies develop into Command (32 stored/four active) and Legion (128 stored/six active) through actual retainer service, an earned general and bounded recovery. The original Society profile and native summon/fatigue owners remain authoritative. Native player extraction, armies and generals remain unchanged. |
| Destruction | Ruin Breath commits a telegraphed cone before three finite volleys. Turning the caster cannot redirect the paid source. Manifestation preserves native melee and can deploy earned dragons. | Dragon Heart, Vanguard and Legion certificates earn a first, second and third dragon and corresponding form traits. Combat evidence lives in the original family portfolio. |
| Judgment | A bounded verdict field records actual hostile harm to the owner or native allies, then spends a finite whole-cast retaliation budget. Leaving or losing sight clears that target's debt. Manifestation adds an existing native bone guard. | Verdict, Guard and Discipline certificates improve the finite budget and form traits. The existing six-chamber player trial, Osteoforge, Gaster formations and Colossus retain their gates. Supported later Authority controls require the new actual fragment/Partial/Complete Hall chain; God roots remain unavailable. |
| Evolution | The manifested base body can earn predator and defensive traits. Pack deployment fails without a learned lineage. | Real manifested attacks, useful Adaptive Carapace defense and pack assistance unlock wolves, an armored bear, a third cohort and native form improvements. |
| Plague | A confirmed susceptible target seeds a bounded infection. Each later pulse admits at most two nearby new carriers, up to eight; there is no same-pulse cascade. Fire, cleansing, brief exit, lost sight and foreign poison break ownership. Two attackable brood organisms and a finite regenerating carapace complete the core kit. | Symbiosis and Organisms certificates enable limited healing from confirmed field or brood damage. Undead-only or otherwise immune target sets cannot charge an empty infection cast. |
| Creation | A workshop consumes one original iron ingot and repairs a finite 24 durability across real equipped items. A guardian consumes two ingots. Both effects expire without a material refund. A separate articulated form uses native armor and melee. | Workshop Craft raises future repair reserve to 36. Guardian Blueprint raises guardian health from 48 to 64 and base hit damage from 6 to 8. Repairs for recently wounded allies can earn genuine support evidence. |
| Void | Folded Horizon tracks up to eight visible hostiles and adds bounded damage for movement since the preceding pulse. Owned routes use safe, visited and already loaded endpoints. A spatial mantle preserves ordinary collision and weapon movement. | Four owned routes persist with revision/owner checks. Fold research and native player level 150 allow permitted cross-dimension travel. Boundary research increases the finite movement-damage bonus. NPC Fold research expands saved route capacity from two to four; movement remains within its native world and tactical intent. |

Plague, Creation, Void and Iron Body are contributed real player Vessels. Their
selection requires System level 100, their own earned Master family and the
original native Job Change eligibility. A scoped native selection protects the
assignment and unique claim. Native player Shadow, Destruction, Frost and
Evolution stay upstream-owned; Judgment retains its protected native trial.

The learned refinements are optional certificates inside existing individual
family progression. They do not form a second XP account, grant ordinary Master,
or silently become a new prerequisite for Transcendence. New certificate awards
honor active world progression, character lifecycle and effective mastery;
already earned records survive pauses and reloads. Repeated hits on the same
target in one encounter cannot complete a certificate.

Creation debits the original player inventory or the NPC's original Commerce
lots. Foreign, equipped, reserved, press, bid, freight and other custody-bound
stock cannot fund a construct. Located stock must belong to the NPC's healthy
current country in the Overworld; legacy unlocated carried stock remains usable.
The exact original items, reservations and location are rechecked before debit.
No new material balance, salary, item copy or crafting reward is introduced.

Void records are bounded and strictly decoded. Foreign-owner, malformed and
future-schema records remain untouched and unusable. Selection changes only
owned metadata; placing and travelling both require an original native paid
cast. A destination must remain loaded, collision-free, unoccupied, within the
world border and permitted by native motion/dimension and Sans interdiction
rules. Player same-world routes have a 48-block range. NPC routes retain the stricter
original tactical usefulness and movement checks; learned Fold expands their
route capacity from two to four without extending native pursuit limits. Cross-world travel neither creates
nor loads a destination and cannot bypass a dungeon, castle, Judgment Hall or
private Sanctuary restriction.

Every Monarch targets equal endgame potential, earned independently. Balance is
not a promise of identical damage, identical armies or equal outcomes at every
stage. Test equivalent investment in duels, sustained raids, defense, mobility,
resource recovery and army pressure. Do not publish arbitrary 1-10 ratings as
measured balance. Some matchups can favor particular powers while retaining
counterplay.

## Shared Monarch capabilities

The shared runtime should reuse existing native mana/stamina, cooldowns,
ownership, mastery, active-cast presentation, summon/controller budgets,
equipment, input slots and save lifecycle. It must not replace SLR's System or
create another player XP pool.

Approved capabilities are Presence, Spiritual Body Manifestation, Authority,
Domain, Sovereign Resistance, servant communication where applicable, and
continued endgame development. Each needs actual power-specific mechanics and
counters. A list of names or generic damage multipliers is insufficient.

The implemented native route preserves awakening, normal family development,
the unique job trial, earned forms and existing Transcendence. Later Authority
admission requires that genuine earned and effective Transcendent qualification,
then an original fragment and two distinct continuous trials. Native Job Change
remains the player selection authority. Judgment keeps its actual six-chamber
trial and stable Sans certificates. Only the supported Authority roots open
through their completed native proof chain; God and Ascension remain unavailable.

Persistent armies may be large in storage. Active entities, formations,
projectiles, terrain work and scans remain finite. Uncapped advancement does not
remove resource costs, cooldown floors, loaded-world checks or the game's numeric
limits.

Equipment uses the existing rarity/crafting/material owners and native Epic
Fight/WoM movesets. Judgment retains Agony, the original staff provider,
Moonless, Gaster Colossus and the previously approved durable hybrid design.
No new player animation pipeline is authorized by this document.

## Ordinary NPCs

### Hunters

Native Society level remains its bounded mastery value. It is used by teaching,
tuition, efficiency and combat; the overhaul must not overwrite it with a
Monarch level or erase it to hide a UI number.

The existing inline `NativeGrowthState` owns raw-power growth. Explicit v2
adoption retains earned rank, innate baseline, potential and partial progress,
then checkpoints existing activity totals. Ordinary training and raids continue
to earn native mastery without routine raw-rank grinding. An enabled rare
reawakening needs new qualifying successful-raid evidence; the same event does
not also grant the unlocked strength. Disabling growth or changing modes must
not bank or replay old activity.

Turning the mode back to Existing progression suspends extension rewards for
already-adopted v2 characters; it does not roll those saves back to the old rank
grinding rules. Earned strength and partial progress remain saved. This prevents
mode switching from replaying old activity or rerolling a character's potential.

Veteran labels describe experience. Rank still describes registered awakened
power. Equipment and tactics affect practical effectiveness without secretly
changing either identity or potential. No NPC scales to the player's level.
For adopted, readable profiles, nameplates, Countries and authorized native
Society Hub hunter dossiers, recruitment and guild rosters use public
experience/profession labels. Concealed, quarantined or unadopted records do not
supply this metadata; views retain their existing legacy fallback where no
authorized label is available. Native numeric mastery fields remain available
to their actual simulation owners; player and guild levels retain their own
meaning.

### Professionals and civilians

Existing professional work and reputation drive progression. Paid commissions,
completed crafting, finite supplies, professional qualifications and real work
receipts retain their existing owners. No combat XP or second salary is awarded
for civilian work. Profession labels derive from actual existing records.

The Society profile applies to managed Society characters, including awakened
people with civilian careers. This is not evidence that every generated city
pedestrian has a complete persistent career simulation.

### Career and party loop

The required loop is guild membership, paid/earned training, a suitable Gate,
real reward settlement, equipment improvement, useful skills, and greater
responsibility. Existing native healing, defense, taunt, escape and support
decisions must remain available. Improve those integrations before introducing
a second party AI scheduler.

Common techniques cover fighters, tanks, elemental mages, healers, rangers and
assassins. Native resource limits and capability/readiness checks apply; listing
a family does not turn an unfinished module on. Academies teach applicable
techniques and weapon fundamentals; they do not grant incompatible innate powers.

A bounded companion can eventually be outgrown by an uncapped player. Suitable
raids, guild leadership, training, district protection, research and logistics
keep characters useful. Exceptional advancement can help selected companions;
automatic player-level matching is excluded.

## Native Monarch ownership and NPC candidacy

Player identity comes from the actual native VesselRegistry. Native selection
and the shared `VesselClaimSavedData` own player claims. Unique-mode admission
uses the same claim keys, including native legacy keys, instead of an unrelated
family-count approximation. Existing conflicting holders are preserved.

The pinned Society profile has no general NPC Monarch identity field. A new
versioned extension therefore lives inside the same authoritative saved native
profile and is authenticated by exact saved object and stable hunter UUID.
Presence entities, names, family IDs and rank are not sufficient proof.

Living-world candidates observe new committed training/raid counters. Saves
deduplicate observations and preserve progress when presence entities are
recreated. A candidate is not a Monarch and earns no uncapped Monarch power.
Ascension requires the actual NPC kit, a meaningful earned trial and a shared
native claim. The career component currently requires 12 new training sessions,
six new completed raids and five wins after candidacy, plus earned and effective
Master family mastery. Where the kit is absent, the candidate reports the blocker.

An authenticated NPC Monarch's earned growth uses the existing inline growth
extension with its own level, leaving native mastery untouched. Conversion must
checkpoint totals once, preserve already earned power, prevent double awards and
use bounded/saturating arithmetic. All nine core kits use this real ascension
path. Changing population mode preserves owned sovereignty and earned strength;
Player exclusive or Existing progression checkpoint subsequent outcomes without
granting new NPC Monarch levels. Corrupt policy suspends projection while
preserving the stored history.

Native claims and Society profiles are separate native save files. A saved
sovereign can recover its same-identity missing claim after an interrupted save
only when the normal current admission limits still permit it. It cannot take a
different owner's slot. Death and retirement do not silently release the native
claim; succession is not implemented by this change.

The initial NPC growth curve uses 100 earned activity units per Monarch level
and adds 2% of that NPC's own preserved human baseline per level after the first.
It retains the existing 4-unit training / 24-unit successful raid / 16-unit
other completed raid observations. These values are provisional model behavior,
not a tested claim of parity with the player or Shadow Monarch. Long-integer
saturation protects storage and native projection; it is not a designed level
cap. No player-level or elapsed-offline-time input enters this curve.

## World integration and later implementation

Rival Monarchs may join organizations, act independently, cooperate, threaten
regions and participate in earned world events. Wars must use existing society,
incident, Gate, evacuation and reconstruction owners. Introducing a title is
not implementation of those behaviors. No parallel country/invasion scheduler
or implicit rewrite of the separate city work is permitted.

The shared ownership, migration and controls are now followed by actual core
adapters for every roster entry. World wars, regional succession and country
reconstruction remain separate integration work; this branch does not claim
that a new title or combat kit implements them.

## Acceptance and current limitations

The present branch adds policy, roster, migration, candidate/identity rules,
ordinary NPC bounded progression, presentation and all nine playable core NPC
Monarch paths. This does not establish full endgame parity or release readiness.
Before a complete release:

- Prove old-save reload, preserved IDs, earned strength and native payments.
- Prove ordinary training, paid professions, Gate settlement, equipment and
  tactical use through actual native gameplay.
- Prove new-world and existing-world policy editing, network validation,
  visible unavailable-prerequisite feedback and owner authorization.
- Maintain positive native player/NPC evidence for all 21 exact techniques. The two
  NPC-only Shadow adapters require real NPC receipts and rendered NPC bodies;
  they cannot be substituted with player casts or a skipped-case claim.
- Qualify the implemented individual later trials and Partial/Complete
  Authority refinements through their actual native earning and paid runtime
  paths. See the current Authority evidence rather than treating historical
  core passes as qualification of those later changes. The bounded cohorts and
  stored rosters do not establish full-scale active armies or measured endgame
  parity. Preserve unsupported God roots until their real prerequisites exist.
- Verify save/rejoin/death/dismissal, friendly-fire policy, native resources,
  finite active work and actual native Epic Fight/WoM presentation.
- Run the existing combined native, optional-dependency, rendered, performance
  and installed-pack gates on the final exact source before merge/release.

No release pin, user world, installed pack or independent development branch is
changed by this candidate. Test receipts below must distinguish baseline,
working-tree, exact-commit and full-release evidence.

### Verified Frost and Iron Body refinements

The continuation's [verification bundle](verification/monarch-refinements-20261206/README.md)
and [receipt](verification/monarch-refinements-20261206/receipt.json) record the
completed scoped gates. Code qualification is `6fede8a7a3b60368d599f739a60d00b248c9e9d6`. Each earlier
execution retains its actual source; the final documentation/evidence commit
does not relabel those runs.

| Gate | Result | Actual execution |
| --- | --- | --- |
| JVM and native/client compilation | **1,116 JVM cases passed** | `1c26771c` |
| Focused native gameplay | **18/18 passed** | `3930a211`; 11 refinement cases, four Ice/Strength player/NPC matrices and three existing cases |
| Society absent | **9/9 passed** | `516c33a8`; player-only refinement cases and two player matrices |
| Targeted Python contracts | **134/134 passed** | `6fede8a7`; includes strict native follow-up evidence rejection |
| Focused rendered gallery | **172 checks / 14 PNGs** | `6fede8a7`; four paid player casts, three development frames |
| Final development build | **Passed** | `6fede8a7`; JVM reports reused unchanged from Compile49, no duplicate test total |

The actual first Guardian and Tempered Counter journeys begin with explicit
Master/job prerequisites and earn their first certificate through paid outcomes
and real encounter breaks. Later benefits and gallery scenes explicitly supply
completed certificates. Iron's captured follow-up uses native forward input and
actual melee reach; it retains the original counter time/range and damage guards.
The complete natural later-certificate journeys, full client/reconnect and
measured Shadow parity remain open. The two-family checks do not constitute a
fresh full-catalogue regression run.

The addon from this historical checkpoint is `huntersgates-0.6.0-alpha.4.jar`, **21,342,679 bytes**, SHA-256
`056ca6c26dffa53a0c1ec0e6bdd15a181e3ce2f48f3a9d91d8eb629dcefeb292`. This is a development candidate; release pins and the installed
pack retain their existing state. Original failed attempts, source transitions,
screenshots and invocation-only environment adjustments are preserved alongside
the passing results.

### Verified nine-Monarch core implementation

This is the earlier core checkpoint, published as `928a78eb`. The later Frost
and Iron continuation changes runtime inputs and requires its own verification;
these historical results are not relabeled as tests of those changes.

The completed local core gates are recorded in the
[verification bundle](verification/monarch-npc-20261206/README.md) and its
[machine-readable receipt](verification/monarch-npc-20261206/receipt.json).
Original XML, source manifests, validator results, focused screenshots and
historical failure provenance remain separately identifiable.

| Gate | Completed result | Execution scope |
| --- | --- | --- |
| Full native core | **1,049 / 1,049 cases passed** | Fresh full-pack world at `5d199100`; no failed, errored or skipped XML entries. |
| Family gameplay validation | **74 player and 74 NPC family entries passed** | 336 positive player abilities, 294 NPC abilities and two explicit NPC-only Shadow capabilities; expected admission denials remain separately recorded. |
| Build and client test compilation | **Passed; 1,102 JVM tests passed** | Original build at `5d199100`, with all 253 JUnit XML files retained. |
| Complete Society-absence runtime | **607 / 607 cases passed** | Fresh world at `a02f433f`, with all 74 player-family entries and no NPC gameplay claim. |
| Complete Python suite | **1,067 tests passed** | Actual execution at implementation commit `c9da05ef`; later targeted generation and runtime-package checks retain their own receipts. |
| Focused rendered Monarch gallery | **332 checks, 30 hash-verified PNGs** | 19 genuinely paid player casts and two genuinely paid native NPC Shadow casts across 807 rendered frames and 554 world frames. |
| Deterministic generation | **74 preserved families / 343 abilities; no drift** | Catalogue and generated provider checks passed; retained legacy IDs are compatibility data. |

The complete core and build used commit
`5d199100af46e2a45ecd12e0af2e81d5478363ff`, with 4,166 addon/powers inputs and
source digest
`8b76038e51927b83dd22947d5fd13d803b57dc9fd5cfb992759290c71256ca7f`.
The final Society-absence run used
`a02f433f7b0b74c5daacf88df7bf7b59e7025c56`, with digest
`9e813c261f7d3b4d73c9a6fe19d95ddf52d320b8fc4b122c842fa3193ed3bf96`.
Their only difference is read-only packet/source/geometry diagnostics in one
existing Sans GameTest. Its original warning timing and safety assertions remain
intact. The earlier complete core/build executions are not relabeled as later
runs; the exact diagnostic delta and passing focused follow-up are preserved.

Across implementation `c9da05ef` through final diagnostic qualification, only
four native GameTest files changed. Production, client, catalogue, and all 263
files under `tools/` and `tests/` remain identical. Some Python tests inspect Java
sources, so the complete Python execution keeps its original commit rather than
claiming another complete run at the final diagnostic head.

The gallery retains its original `local` source tag. Its before/after content
manifests are identical and bind the actual captured inputs to `c9da05ef`, even
though HEAD changed from the earlier checkpoint during capture. Separate manual
inspection confirmed the final Void orbit ribbons after their winding correction.
The automatic full-client and human-visual-acceptance flags remain false;
Judgment framing, cohort-label overlap and partial NPC Shadow occlusion remain
presentation limitations.

The verified addon is `huntersgates-0.6.0-alpha.4.jar`, **21,306,002 bytes**,
with SHA-256:

```text
60f8cd6d35dee6ff8fd5c475f2c68fad25c19be3a3b794957ca3c8d27993d04b
```

Final native invocations used a 3 GiB native heap, a 512 MiB Gradle heap, two
reported native processors and one Gradle worker. Earlier attempts include a
proven 2 GiB Java heap OOME, exits 137 with unproven causes, and an absence run
interrupted by filesystem ENOSPC. Those are preserved as failed/incomplete
attempts. Closed disposable worlds were losslessly archived with per-file
verification to restore disk headroom; code, primary receipts and user worlds
were not removed. The original Sans warning failure lacked causal observations;
its cause is not inferred from the subsequent passing diagnostic and full runs.

These gates establish the implemented core behavior and its stated compatibility
scope. They do not establish a complete natural earning playthrough, polished
full-client/reconnect acceptance, installed-pack performance, every dependency
combination, or measured endgame equality with Shadow. The later design and
release boundaries above remain in force.

### First playable checkpoint

The two-path checkpoint was verified before the remaining roster work. Its
runtime/family source manifest contained 4,127 inputs, with manifest SHA-256
`1b6b4fed15d2908128d0dfdc75cb097b74e95c2c0b9b33f2620cb0a8de450c88`.
The built addon SHA-256 was
`d591d3f4b4b7c64a90946caf491fff88942bce5f7d9138d056491d74a369d4a9`.
These identify a working-tree checkpoint, not a published release.

- The full-pack build and all 1,088 JVM tests passed.
- The full native core ran 1,031 cases: 1,030 passed, and one Frost fixture
  checked its fourth milestone one tick before the next real pulse. The fixture
  now waits for the actual accepted outcomes within a finite bound. Its complete
  three-case holder then passed against the same long-running test world;
  production cooldowns, pulses, payments and prerequisites did not change.
- The full family evidence validator passed all 74 preserved player and 74 NPC
  family entries, including positive native qualification for all four new
  Frost/Iron techniques. The brief heat/exit regression also passed in the full
  core run.
- The complete optional-Society-absence profile passed all 601 native cases and
  its exact all-74-player-family evidence. Optional NPC classes remained absent
  from that runtime; it makes no NPC gameplay claim.
- The focused rendered gallery passed 140 checks and captured 11 screenshots
  across 656 rendered frames. Winter, ice mantle, Iron ward and Iron mantle
  rendered without blank or missing-texture defects. Native quest and advancement
  overlays obscure parts of these frames; this is focused rendering evidence,
  not polished visual acceptance or a full reconnect/installed-pack check.
- A previous complete Python run passed 1,055 tests. After adding strict native
  Monarch qualification receipt validation, the affected family and client
  evidence groups passed 57 and 113 tests respectively. Those groups are not
  described as a second complete Python run.

The corrected test-only checkpoint has manifest SHA-256
`8444676e165691dd3139b296522995775453f1dca24902763cd8dae2d576261d`.
Synthetic earned-state qualification fixtures are explicitly labeled as such:
they exercise real native selection and payment but do not prove a complete
natural progression playthrough. Their restoration scope covers native
capability fields, persistent flags, the fixture actor's claim and world policy.
Vanilla advancement and recipe-book managers are not snapshotted; those side
effects stay in the disposable test world.
