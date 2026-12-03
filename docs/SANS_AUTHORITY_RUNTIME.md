# Earned Sans Authority and God progression

This development branch adds an earned progression owner for the previously
unavailable Authority and God gates. It is an addon extension integrated with
the actual SLR System, finished Soul Warden job, learned skills, resources and
combat outcomes. SLR 1.3.3 does not supply a built-in God qualification API.
The separately earned God quest is the user-approved solution to that missing
prerequisite. The native rank display and job identity are not rewritten.

This follow-up does not update `pack.lock.json`, publish a release or activate
an installed profile. The base Sans/Wukong/Osteoforge work is separately released
as 0.6.0-alpha.1. This earned Authority/God extension retains its own review,
release and installed-pack activation.

## Earned route

| Step | Requirement and action | Result |
|---|---|---|
| Transcendent | Existing Transcendent mastery, all six Master branch certificates, the effective level threshold and the separate Transcendence trial | New Transcendent certificate and one recorded Judgment Fragment achievement reward |
| Fragment delivery | `/hunterjudgment fragment collect` with an empty inventory slot | One real registered fragment item with recorded custody |
| Judgment attunement | Actual native System, finished Soul Warden job, new Transcendent qualification; hold the genuine item and use `/hunterjudgment attune` or use the item | One consumed fragment and a durable attunement receipt |
| True Authority | `/hunterjudgment enter authority`; finish all four rooms in one continuous attempt | Separate trial certificate and committed Authority claim; Absolute Judgment stage |
| God qualification | `/hunterjudgment god start`, earn the ten new objectives, then `/hunterjudgment god claim` | Eligibility for the independent Ascension trial |
| Ascension | `/hunterjudgment enter ascension`; complete the three phases and boss within ten minutes | Separate Ascension certificate and claim; God of Judgment stage and Gaster Armageddon |

Transcendent remains independent of the Soul Warden job. The later lineage needs
the actual finished job. An existing legitimate Soul Warden does not need a
synthetic replacement Job Change certificate. The legacy learned
`sans_authority` skill, level 100, a saved profile preference and certificate bits
without the world's earned receipts do not grant True Authority.

Players who already completed Transcendence before this reward existed can use
`/hunterjudgment fragment challenge`. This requires a fresh full Transcendence
trial in one visit and issues the same once-per-owner achievement. Earlier room
checkpoints do not count. Practice runs never issue fragments or qualifications.
The once-per-owner Transcendence achievement is the initial authored fragment
source in this implementation, not a claim that every future fragment source
or a general NPC marketplace is implemented.

## Continuous higher trials

Authority and Ascension use the existing dedicated Judgment Hall, native combat
and resources, bounded enemy waves, and journaled return. Leaving, dying,
disconnecting or restarting the server clears the current continuous attempt.
Earned earlier certificates, attunement and quest progress remain intact.

| Trial room | Required useful evidence |
|---|---|
| Authority: restraint | 60 combat seconds, four guardians, two attack branches, and two announced protected sanctuary intervals with no offensive admission |
| Authority: resistance | 60 combat seconds, three useful non-displacement soul outcomes, three damage outcomes from other branches, and three defeated resistant guardians |
| Authority: coordination | 60 combat seconds, six useful outcomes across three branches, two actual defenses, one funded Colossus maintained for twenty seconds, and both waves cleared |
| Authority: finale | All three boss phases defeated in the same uninterrupted attempt |
| Ascension: command | 60 combat seconds, three native weapon outcomes, three formation outcomes and three funded Colossus outcomes; three waves cleared |
| Ascension: resistance | 60 combat seconds, three useful soul outcomes, three safe spatial outcomes, two actual paid wound-heals and three defeated resistant guardians |
| Ascension: finale | 60 combat seconds and the three-phase boss; across the whole attempt, three distinct already-owned advanced technique roots spanning at least two branches; final defeat before the ten-minute limit |

Sanctuary is announced before and during its protected interval. It pauses the
restraint combat clock, removes the owner's active offensive sources, protects
the encounter guardians and rejects offensive cast admission before native
payment. Attempting an offensive action fails restraint. Defensive, healing and
safe movement actions remain available. No Authority-only root is needed to
earn Authority, and Armageddon is never an Ascension prerequisite.

Resistance warns the player to use cover or defense against its incoming soul
strike. The instruction to interrupt a marked guardian belongs to the dedicated
Soul chamber's interruptible channel. This prompt correction changes no combat
rule or objective threshold.

The God quest requires fresh post-Authority evidence from all six branches,
each in three distinct encounters, plus a genuine hit with each paid native
arsenal form and one native defense. See
[the exact quest objectives and evidence rules](SANS_GOD_QUALIFICATION_QUEST.md).

## Techniques now reachable through earned qualification

| Technique | Gate | Native price and lifetime |
|---|---|---|
| Absolute Dominion | Claimed True Authority | 30% maximum mana, 90-second cooldown; one-second charge, ten-second field and 35% eligible slow; no automatic damage |
| Final Judgment | Claimed True Authority | 30%, 120-second cooldown; finite twelve-second sequence against its captured valid target |
| Infinite Corridor | Claimed True Authority; second pair at God | 10% per pair plus 1% per second per pair, 45-second shared activation cooldown; twenty-second maximum life |
| Gaster Armageddon | Earned God quest and claimed Ascension | Standard 30% opening package plus 2% per second during twelve seconds, 120-second cooldown; 48 nodes in eight staggered waves |

The new Authority stance, Judgment blaster variant and Condemn command use the
same earned gate. Their existing individual learning, native admission and
source-ownership requirements still apply. God retains Absolute-stage modifier
totals; this extension does not invent a higher native rank or refill resources.

Final Judgment now uses its captured target throughout the finite sequence.
Nearby bystanders cannot replace that target or multiply its three-blaster
damage budget. Armageddon's Standard package retains a four-blaster exposure
budget per victim across its 48 nodes; it can reach multiple observed hostiles.
Crowded-combat balance remains a separate acceptance task.
Existing native ray obstruction, protection, resistance, resource and cleanup
checks remain active.

The Motion Lab cinematic work is separate. This branch makes the existing native
twelve-second Final Judgment controller reachable and tested; it does not claim
to port a new animation timeline or new bone formations from that design tool.

## Persistence, custody and recovery

The existing `PowerPolicySavedData` world owner stores typed fragment custody,
immutable achievement/attunement/trial identities and the bounded God quest.
Schema 1 saves migrate to schema 2 while preserving policy and existing family
ownership; migration creates no fragment, qualification, job or rank. Invalid or
future data is retained and quarantined rather than reset into fresh rewards.

One achievement can issue one fragment. Transfer never issues another reward or
qualifies the recipient. The owner may hold an unconsumed fragment and use
`/hunterjudgment fragment transfer <recipient>` to transfer custody to an eligible
Sans player within eight blocks in the same world. The recipient needs an empty
inventory slot and must meet their own attunement and trial requirements.

Collection is retryable when inventory is full. If a recorded unconsumed item is
missing, collection rotates its instance identity before recovery; every older
dropped or copied stack becomes inert. A consumed fragment can never be
recovered or transferred. A stale physical copy cannot consume a second time.
This also recovers the item after a split inventory/world save without minting a
second achievement.

If an earlier Authority or Ascension certificate survived but its world claim
did not, the ordinary `enter` command offers a fresh full continuous recovery
trial after rechecking prerequisites. Finishing commits the missing claim and
preserves the earlier certificate. A certificate alone never restores a claim.

## Verification boundary

The automated checks cover the bounded progression rules, replay/custody rules,
schema migration, native item admission, paid technique dispatch and selected
live Hall mechanics. Earlier qualification fixtures disclose synthetic prior
mastery/room witnesses before exercising native job selection, item
delivery/consumption, journal and final checkpoint APIs.

A supplemental native run completes the new God quest using actual paid actions
across three encounters after a disclosed prior Authority fixture. A separate
case completes one actual Coordination room from empty measured proof inside
the same genuinely admitted session, after a disclosed two-room prefix. Both
use controlled scripted opponents. Neither establishes a complete human
playthrough of the higher trials. Native world and player serialization round
trips establish save/load behavior within the process, not an actual server
restart.

The [historical validation results](verification/sans-authority-god/README.md),
[continued local verification](verification/sans-authority-god/continued-validation.md),
[first hosted round](verification/sans-authority-god/continued-hosted-first-round.md),
[second hosted round](verification/sans-authority-god/continued-hosted-second-round.md)
and [third hosted round](verification/sans-authority-god/continued-hosted-third-round.md)
retain their original source identities, counts and acceptance boundaries.
The first hosted round completed the full native suites, but failed packaging
and rendered acceptance; the subsequent fixes address the exact notice allowlist,
the airborne Levitation fixture and repeated Armageddon qualification work.
The second round established complete paid Authority rendering and successful
packaging on its recorded sources. Separate native-fixture and observer-arrival
failures led to further preparation corrections, whose evidence remains separate.
The third round passed all required hosted gates on its push and PR sources.
A separate local full-suite run still reproduced native starter-item delivery
changing the God fixture's empty hand during a summon. The
[inventory correction](verification/sans-authority-god/continued-native-inventory-fix.md)
preserves that failure and records the subsequent 768-case pass with native
delivery intact and the original hand restored by production cleanup.
The current required CI results and source are tracked in
[draft PR #196](https://github.com/anjo7778/Hunters-and-Gates/pull/196).
Full human progression balance and the separate cinematic presentation still
require their own acceptance.
