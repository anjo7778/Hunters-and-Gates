# Sans — complete combat and progression design

> **Sans V2 development:** The current branch's ten-power design, Colossus retirement and personal-combat migration supersede the V1 catalogue below. See [Sans V2 gameplay](SANS_V2_GAMEPLAY.md) and [the shared animation contract](SANS_V2_ANIMATION_CONTRACT.md). The retained V1 sections document historical identity and acceptance; they do not certify V2.

**Design baseline 1.0 · 2 December 2026 (America/Toronto).** This is the implementation contract for the complete approved Sans design. The mechanics, ownership rules, progression, controls and initial tuning are specified here. New tuning is a first-playable balance baseline, not a claim that it has been measured in Minecraft. Existing working abilities retain their current native values until an explicitly reviewed balance migration.

This document supersedes the unresolved proposals in the earlier 64-node handoff and incorporates the approved autonomous-combat expansion. It does not activate skills, alter production code, grant progression, merge gameplay branches or publish a build. The companion [ability and entitlement mapping](SANS_ABILITY_MAPPING.md) distinguishes existing registrations, new cast roots, reactions, passives, variants and commands.

**Implementation status, 3 December 2026.** The current source has 69 authored Sans cast/stance roots, a Sans-only 96-root parser allowance (64 for other families), and reconciled design metadata for the paid active Karmic Retribution and Absolute Judgment sources. Absolute Dominion, Final Judgment, Infinite Corridor and Gaster Armageddon are the four higher Authority/God roots within that count; the base 0.6.0-alpha.1 release keeps them locked. This separately reviewed follow-up implements their user-approved earned qualification route, including the God quest before independent Ascension, as recorded in [the progression runtime](SANS_AUTHORITY_RUNTIME.md). The [playable guide](SANS_PLAYABLE_GUIDE.md) describes the current controls and implementation boundaries. The [release receipt](https://github.com/anjo7778/Hunters-and-Gates/blob/d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee/docs/verification/sans-0.6.0-alpha.1.json) records the accepted source, published artifact, native and rendered checks, and managed activation for 0.6.0-alpha.1.

The source-status statements retained from the 2 December design baseline are historical. In particular, the former parser limit and incomplete `design.json` inventory below describe implementation work that the current source has since completed. The mechanics and acceptance requirements remain the design contract. Earlier implementation checkpoint documents retain the status and test counts of their original sources; the current playable guide and release receipt describe the delivered build.

## 1. Identity and scope

Sans is a durable melee-and-magic hunter. The player fights with native weapons, shapes the battlefield with bones, controls eligible souls and lets already-cast blasters execute their own positioning and firing. Good play comes from choosing targets, managing pressure and resources, and combining distinct tools. The player can master all six branches; there is no mutually exclusive subclass choice inside Sans.

| Branch | Main contribution | Signature interaction |
|---|---|---|
| Bone | Projectiles, cover, lanes, armor and staged eruptions | Shape a route before a blaster fires |
| Blaster / Colossus | Charged ranged attacks, formations and sustained companions | Coordinate independent attacks while fighting in melee |
| Soul | Gravity, displacement, resistance pressure and recovery of a held target | Publish a real throw trajectory for predictive fire |
| Spatial | Safe movement, anchors, counters and qualified apertures | Reach a useful position without ignoring collision or enemy resistance |
| Osteoforge | One manifested native arsenal with three forms | Move between Agony, Staff and Moonless without resetting their native state |
| Vitality | Regeneration, deliberate healing and bounded emergency survival | Sustain a frontline fight through resource decisions |

True Authority is a separate qualification above these branches. God-class development is a later native-compatible extension; it does not make the player invulnerable or define the world's final possible rank.

The initial Sans release is player-only. Player-owned Colossi and hostile trial creatures have AI. Existing legitimate saves and unrelated legacy regressions are preserved. Future stronger NPCs and ranks can use the shared encounter interfaces without automatically receiving Sans family access.

### Compatibility decisions

- Preserve every one of the 47 registered entries in the audited consolidated candidate, including the three awakening skills: Bone Barrage, Shortcut and Gaster Blaster. The old level-21 Gaster proposal is removed; level progression never revokes its awakening access.
- Preserve learned IDs, native cooldown owners, costs, resource rules, quests, class, rank, stats, jobs and legitimate legacy entitlements. New benefits have their own earned qualifications.
- `sans_absolute_judgment` remains the existing Transcendent coordinated stance. The later job-stage UI says **Absolute Judgment — job evolution**. Its entitlement is different from the stance.
- `sans_authority` keeps its legitimate legacy behavior. **True Authority qualification** adds the new judgment-state profile and new Authority techniques; owning the old cast alone does not grant them.
- Karmic Retribution remains a paid active finite lease. Soul Shatter and later mastery refinements supplement it without silently converting it into a free passive.
- Native SoloCraft/SLR owns resources and progression; Epic Fight and the weapon provider own melee actions. No second mana, XP, stamina or job ledger is introduced.

## 2. Player controls and simultaneous actions

### Ability bar and management

Use the existing **two ability pages, eight slots each, sixteen total**. Z switches the ability page. The vanilla item hotbar remains separately usable. Rebinding is supported; the settings screen reports overlaps with item selection, Epic Fight and other native inputs before a binding is applied. Do not globally steal number keys or silently replace an existing binding.

Passives have no hotbar slot. One Osteoforge entry manifests the arsenal; a separate configurable cycle action selects Spear → Staff → Eclipse → Spear. Staff stance controls and Moonless Recto/Verso retain their native inputs. Colossus orders live in its owner menu and optional bindings. Blaster variants are loadout profiles, not duplicate copies of every spell. Reactions are learned, enabled responses with explicit triggers and cooldowns.

The Sans panel groups Loadout, Blasters, Automation, Colossus, Appearance and Progression. It shows the actual native cost, current cooldown, learned qualification and precise lock reason. A locked skill names its missing level, certificate, trial, native job stage or unavailable provider. Settings can be changed without equipping them as skills. Profile changes apply to future actions; an already committed action keeps the profile and price it started with.

### Action ownership

| Activity | Player commitment | What may continue alongside it |
|---|---|---|
| Native melee / parry / dodge | Original provider's action and recovery windows | Already-paid blasters, bones, Colossi, passive effects |
| Ordinary spell | Brief cast commitment; native interruption rules | Movement or another action when the original commitment permits it |
| Autonomous formation | One admission gesture, then independent execution | Player melee, movement and compatible casts |
| Soul Marionette | Maintained eligible soul link; short impulses | Movement and compatible paid bone/blaster casts |
| Reconstruction heal | 1.2-second deliberate channel | Existing autonomous constructs continue; incompatible owner actions interrupt healing |
| Final Judgment | Initial 0.8-second commitment, then a 12-second attack sequence | Player movement after commitment; existing compatible paid sources |

No form switch, teleport counter or automation cancels a committed native attack to erase its recovery. A denied action leaves the current action intact. Presentation can shorten or blend a gesture without shortening the actual charge, hit window, recovery or cooldown.

Soul Marionette has an explicit **Control Soul** modifier layer. While held, configurable directional inputs mean forward/back/left/right/up/down relative to the captured view; outside it, ordinary movement is unchanged. The default bindings remain unassigned wherever they conflict with the user's controls. A visible link indicator, immediate Release action and loss-of-focus cleanup make the mode clear. Optional automatic impulses require their own explicit setting; autonomous blaster aim is enabled by default for an admitted offensive cast.

## 3. Native resource and combat rules

### Prices and payment

Existing LOW, MEDIUM, HIGH, APEX and other native bands keep their actual native prices. They are not redefined as universal percentages. A percentage specified for a new mechanic means a request to the native pricing/debit path using the player's current maximum, with native rounding and overflow checks. Every quote shown to the player comes from that same path.

An action is validated before payment. Once payment and action admission commit, a miss, interruption or voluntary cancellation does not refund it. A new preflight rejection before invoking native casting leaves resources and cooldowns unchanged. Once the native cast is invoked, its actual failure and cooldown semantics remain authoritative; legacy `noEffect` behavior is not silently rewritten. Later volleys and optional upkeep are independent committed native payments. A paid deployment never licenses unlimited future shots. No source may create a private refundable resource balance, charge twice, duplicate a shot or revive a spent receipt.

Baseline automatic-action reserve is **20%** of maximum mana, adjustable **0–90%**. Colossus recovery keeps its existing **25%** default local reserve. For an automatic Colossus action, use the larger of the global and local optional reserve, while reserving the next mandatory upkeep bill. Ordinary manual casts retain their existing native spending rules and may use the optional reserve; they do not acquire a new future-upkeep prohibition. Manual Colossus beams and recovery retain their own next-upkeep requirement. Manual spending can therefore cause a later unaffordable source to dismiss. The UI shows the resulting affordability; no unfunded action is queued.

Resource arbitration runs in this order: already-due mandatory upkeep; admitted manual actions and armed survival reactions; paid defensive reactions; explicitly selected offensive actions; autonomous offense; optional repair. There is one native debit owner. Within the same priority, stable oldest-source order prevents starvation and alternating priority prevents one summon monopolizing optional recovery. All per-source charges remain visible in the mana breakdown.

### Damage, stacking and protection

Native attributes, damage types, armor, resistance and faction/target rules remain authoritative. New relative damage values refer to the existing same-caster native attack calculation before target mitigation, not a parallel stat. Static caps limit active work and bonus percentages; they do not impose a new level or native-stat ceiling.

- Existing formations keep their actual per-source exposure budget. Extra skulls, mixed variants and portal segments divide or reshape that budget; they do not multiply a paid cast into independent full-damage copies.
- Overdrive, Battle Trance, the legacy Absolute Judgment stance and the new Sans Authority state occupy one exclusive combat-stance channel. Switching waits for safe native exit and does not reset recovery or resources.
- Permanent job and learned passive modifiers use named native sources. Evolution replaces the previous stage's total modifier. Regen bonuses from Sans are additive against the native baseline and capped at +50%; base native regeneration still applies. Emergency recovery uses the stronger eligible modifier rather than stacking several copies.
- Soul Drain can return at most half of its own actual paid initial cost, only from real damage to an eligible target, and never beyond native maximum mana. It cannot finance a positive resource loop through summons, neutral entities, reflections or self-damage.
- New soft movement restrictions use the strongest eligible reduction rather than adding several sources together, with a 75% total slowdown ceiling for new refinements; native/boss restrictions can be stricter. Combining Dominion fields therefore cannot become an unannounced permanent root.
- Blue Bones evaluates voluntary movement. Orange Bones evaluates voluntary stillness. Forced displacement is not voluntary movement, and a zone cannot demand mutually exclusive movement states. New contradictory markers suppress the newer conflicting rule in the overlap.
- Cover, safe lanes, charge warnings, protection rules, boss resistance and finite control windows remain meaningful at every progression tier.

### Shared soul-control resistance

All new movement restriction and forced-displacement techniques share one target-side resistance history, regardless of caster, summon or portal. They also observe actual recent legacy control, so an old Grip or Immobilization cannot provide a fresh budget for a new follow-up. Reapplying another name does not reset history. Successive new hard-control applications have duration multipliers **1.0, 0.5, 0.25, 0**; the first is also limited to **2 seconds**. A new effect cannot extend total loss of meaningful movement beyond **3.5 seconds in any rolling 10 seconds**. Four consecutive seconds free of hard control reset the multiplier sequence; the rolling duration ceiling still applies. A denied application grants no new hit and does not postpone that recovery. Existing legacy durations remain unchanged until a reviewed balance migration; stronger native restrictions override every new effect.

Marionette attachment, slow fields and a cinematic's total length are not continuous hard stuns. A normal mobile target gets a minimum 0.75-second response window between forced impulses. An elite can shorten or resist a displacement; a categorically immune boss never loses that immunity through Soul Shatter. Bosses can still receive eligible damage, readable marks and allowed slowdown if their native rules permit it. Other players additionally respect the server's PvP and anti-control policy. No display rank alone grants an unavoidable hit or an unconditional immunity.

## 4. Progression, mastery and jobs

### Preserve the earned mastery ladder

The existing progression remains: **Bone Geometry → Safe Shortcuts → Crossing Rays → Coordinated Judgment → Independent Sentencing**. These are the existing Intermediate, Advanced, Expert, Master and Transcendent challenges. Their legitimate earned unlocks stay available. The old skills' actual gates and all eleven later additions are recorded in the companion mapping; recommended roadmap levels never become retroactive locks.

New post-Master branch certificates supply evidence for the new Transcendent trial and job evolution. They supplement the original mastery ladder. They do not require owning Soul Warden, a new Transcendent technique or true Authority.

| New Master certificate | Required useful evidence |
|---|---|
| Bone | 12 eligible bone outcomes, 5 distinct hostile targets, 4 encounters |
| Blaster / Colossus | 10 formation outcomes across 5 targets / 4 encounters, plus 6 combat outcomes from one legitimately summoned, funded Colossus across 3 targets / 3 encounters, including its mana-free physical attacks |
| Soul | 10 useful soul outcomes, 5 targets, 4 encounters; resisted no-ops do not count |
| Spatial | 6 safe useful teleports across 3 threats / 4 encounters, plus 4 real evasions across 3 threats / 3 encounters |
| Osteoforge | 3 confirmed native melee outcomes in each form, 3 real guard/parry outcomes, 2 safe form transitions in separate pressured encounters, 4 encounters total |
| Vitality | 5 actual wound-healing outcomes across 5 encounters; self-harm farming and overheal do not count |

Evidence is server-observed, source-owned and rate-limited to meaningful combat windows. Neutral mobs, ally damage, fabricated client events, one target hit repeatedly in one tick, free-cast fixtures and farm-tagged targets provide no progression. Explicitly sanctioned early training remains valid only where the existing mastery definition allows it. Osteoforge certification accepts a verified native WoM Staff fallback; a third-party Wukong port is never a progression dependency.

The **new Transcendent qualification** requires effective level 100, the existing earned Transcendent mastery, all six Master certificates and the Transcendent trial. It unlocks the new Transcendent improvements. An existing Transcendent skill or previously earned Colossus slot is preserved even if its historical earning path was different.

### Native job lineage

| Stage | Qualification | Total stage modifiers: HP / mana / stamina / native regen / Sans magic |
|---|---|---|
| Awakened Sans | Legitimate native awakening | Native baseline |
| Soul Warden | Native Job Change eligibility, default level 40; native Igris/advancement requirements; Judgment trial; legitimate native Vessel selection | +10% / +10% / +10% / +10% / +8% |
| Sovereign of Judgment | Same native Soul Warden lineage; effective level 100; all six certificates; new Transcendent qualification | +20% / +20% / +15% / +20% / +15% |
| Absolute Judgment — job evolution | Sovereign; native System/attunement and legitimate fragment requirements; separate Authority trial | +30% / +25% / +20% / +25% / +20% |
| God of Judgment — ascension | Absolute Judgment lineage; separately earned God-qualification quest; claimed Ascension trial | Retain Absolute-stage modifiers; power growth uses native higher-rank stats and earned techniques |

These are total first-playable stage bonuses, not cumulative additions. Evolution never refills health, mana or stamina, resets cooldowns, replaces an existing different job or claims a second job. Native ownership restrictions win. Soul Warden is chosen through the real native contributed-Vessel selection flow after the normal quest eligibility is satisfied. The Judgment trial supplements that flow; it does not substitute for Igris or a native advancement.

A Sans player who already owns another native job can still earn ordinary branch mastery, the new Transcendent combat qualification and its non-job benefits. The UI separately explains why the Soul Warden lineage is unavailable. True Authority and the God lineage retain the actual native System, finished Soul Warden job, learned ownership and resource requirements. The user-approved Sans extension supplies the missing God qualification through a separate earned quest after claimed Authority, followed by the independent Ascension trial. It does not rewrite the native rank display, create a shadow job or grant a world-wide God rank. The route and qualification boundaries are specified in [the earned progression runtime](SANS_AUTHORITY_RUNTIME.md) and [God-qualification quest](SANS_GOD_QUALIFICATION_QUEST.md).

### Levels and caps

Default levels use a standard 1–100 roadmap. Higher caps and uncapped play preserve those milestones and allow further native growth. Optional compressed caps C from 1–99 use `1 + floor((L - 1) × (C - 1) / 99)` for new roadmap level gates. Ties retain prerequisite order. The native quest threshold is compressed only when the native quest supports it; otherwise the settings screen warns that full job progression is unavailable at that configuration.

Uncompressed low caps intentionally leave higher nodes ineligible. Changing a cap never lowers stored levels or stats, removes learned skills or revokes legitimate mastery/jobs. At C=1, quests, certificates and ordered challenges are still required. There is no automatic true Authority at level 100 and no fixed upper world rank implied by this design.

## 5. Judgment trials and encounters

All trials are bounded owner-linked encounters with loaded safe geometry, readable hazards and native resource rules. One server-owned attempt records witnesses and rewards. Completed chambers checkpoint; an unfinished chamber restarts on rejoin without refilling resources or granting its reward. Abandonment ends the attempt. Practice replay gives no duplicate job, certificate or unique reward. Outside players cannot complete objectives or damage the trial boss for the entrant.

### Trial of Judgment: first job

Every objective is reachable at the native level-40 Job Change point. The arsenal room accepts an ordinary legitimate native weapon and defense; playable Osteoforge is optional. The Soul room accepts repeated useful outcomes from one already-owned appropriate soul technique; it does not require three later spells.

| Chamber | Completion | Encounter and readable counterplay |
|---|---|---|
| Bone Hall | Defeat 8 guardians; useful outcomes from 3 accessible owned bone techniques | Marked spikes and alternating lanes; gaps, destructible cover and flank routes |
| Arsenal Duel | 12 real native melee hits, 3 real defenses and defeat the duelist | Committed combos, delayed heavy, visible guard break and recovery; ordinary native weapons work |
| Endurance | 90 actual combat seconds and 3 defeated waves | Waves at 0, 30 and 60 seconds; finite targets, no hidden replenishment or free refills |
| Spatial Seals | 4 separated seals and 4 useful safe evasions | Alternating marked lanes; base Shortcut reaches each legal route; collision remains active |
| Soul Chamber | Defeat 3 empowered guardians; 3 confirmed useful soul outcomes | Interruptible channels, resistance windows and cover; Soul Impact is sufficient when earned |
| Judgment Colossus | All 3 phases witnessed and boss defeated | The phase design below; player skill and current native resources decide the result |

The final arena has four broken pillars, a clear outer movement lane and multiple safe paths. Pillars block actual beam traces. A pillar can be broken by an announced encounter attack; it never disappears without a cue. No arena transition or close-range collision suffocates the player.

| Boss health | Moves | Timing and openings |
|---|---|---|
| 100–70% | Claw, bite, directional mouth beam | Physical windups at least 0.6s; beam charge 1.2s; beam locks its main lane before firing; 1.5s recovery |
| 70–35% | Same core plus two finite add waves and breakable bone cages | At most 4 active adds; cages visibly form for 1s and leave a breakable escape; no beam begins inside an unseen cage |
| Below 35% | Slow sweeping beam and 3 marked eruption rings | Sweep charge 1.5s with 2 clear safe sectors; rings warn for 1s and erupt sequentially; 2s opening after the sequence |

The boss does not require a player-owned Colossus, a level-50 skill, Soul Warden itself or Authority to defeat. Its scripted encounter resources are separate from player summon upkeep; it is an original hostile trial creature, not an NPC Sans bearer.

### Higher trials

**Transcendent trial:** existing earned Transcendent mastery, all six Master certificates, effective level 100, six shortened branch rooms followed by the empowered Colossus. Each branch room has one useful objective matching its certificate. The summon segment requires only one paid Colossus. The finale requires 120 seconds of funded mixed combat and boss defeat. Completed chambers checkpoint. Job ownership is not an admission requirement for the combat qualification.

**Authority trial:** Sovereign lineage plus native attunement, all six certificates and Transcendent qualification. Three linked 60-second encounters test restraint, resistance-aware control and coordinated combat, followed by an empowered three-phase boss. One continuous attempt; failure restarts the trial. No Authority-only technique is required. No repeated hard-control chain can substitute for engaging the mechanics. A successful single native claim grants the new true-Authority qualification.

**Ascension trial:** available only after claimed True Authority and the separate earned God-qualification quest. The quest requires fresh useful paid outcomes from all six branches across three encounters, all three native arsenal forms and a native defense; its complete objective and receipt rules are in [the quest specification](SANS_GOD_QUALIFICATION_QUEST.md). Claiming this quest admits the trial without completing it. Three 60-second phases require useful outcomes from each branch and at least three independently owned advanced techniques, followed by a boss defeat within a 10-minute attempt. Gaster Armageddon is the reward and cannot be a prerequisite. Multiple Colossi, a specific skin or a Wukong provider are never required. God qualification does not end future native progression or stop stronger enemies from existing.

Higher-trial witnesses are fixed as follows. Every count means a distinct useful native outcome under the same anti-farming rules as the certificates; a multi-hit receipt cannot satisfy several counts in one instant.

| Trial segment | Required witnessed completion |
|---|---|
| Transcendent Bone room | 6 bone outcomes using 2 distinct owned bone roots, 3 defeated guardians and 3 marked waves safely evaded |
| Transcendent Blaster room | 3 formation outcomes on 2 targets; one funded Colossus active through 20 combat seconds and 3 of its useful combat outcomes; clear the room |
| Transcendent Soul room | 3 useful soul outcomes, one on each of 3 guardians; interrupt 1 telegraphed channel with an eligible owned technique; defeat them |
| Transcendent Spatial room | 4 different seals, 4 safe useful Shortcut-family evasions and 2 actual native dodge/defense outcomes |
| Transcendent Osteoforge room | 2 confirmed melee outcomes per form, 2 real native defenses and 2 safe transitions; defeat the duelist |
| Transcendent Vitality room | Survive 60 combat seconds and clear 2 waves; 2 actual paid healing outcomes each restoring at least 5% max HP lost to those hostiles |
| Transcendent finale | 120 combat seconds; useful outcomes from 4 distinct owned roots across at least 3 branches; all boss phases and defeat |
| Authority restraint encounter | 60 combat seconds; defeat 4 guardians using at least 2 attack families; cancel or hold fire through 2 clearly announced sanctuary intervals where enemies are native-protected; no attack admission during either interval |
| Authority resistance encounter | 60 combat seconds; 3 useful non-displacement soul outcomes on resistant guardians and 3 damage outcomes from other branches; clear all 3 guardians |
| Authority coordination encounter | 60 combat seconds; 6 useful outcomes across 3 branches, 2 real defenses and one funded single Colossus through 20 seconds; clear both waves |
| Authority finale | Defeat all 3 boss phases in the same uninterrupted attempt; no new Authority-only technique required |
| Ascension command phase | 60 combat seconds; 3 native weapon outcomes, 3 formation outcomes and 3 outcomes from one funded Colossus; clear 3 finite waves |
| Ascension resistance phase | 60 combat seconds; 3 useful soul outcomes and 3 safe spatial outcomes, with 2 actual paid wound-heals; defeat 3 resistant guardians |
| Ascension judgment phase and finale | 60 combat seconds then defeat the 3-phase boss; across the whole attempt use 3 distinct already-owned nonstarter technique roots spanning at least 2 branches; finish within 10 minutes |

The Transcendent boss uses the first trial's native encounter scaling with 25% more HP and 15% more attack damage; its final sweep reverses once after a visible 0.8s pause. The Authority boss uses 50% more HP and 25% more damage, two staggered directional beams with at least 1.5s warning, and at most four adds. The Ascension boss uses native God-qualified encounter scaling, the same finite three-phase structure, two moving safe sectors and at most six adds. All retain physical cover, the stated warning minima and the shared resistance rules. Native target protection during sanctuary intervals is an announced encounter mechanic; it does not create a way to damage protected targets.

## 6. Bone, Spatial and sustained Soul additions

The following table fixes the new ordinary cast defaults. Percentages refer to native maximum mana; `St` refers to native maximum stamina. Cooldowns start on successful admission unless an exit cooldown is explicitly stated. Numbers apply to the new mechanic, not to a similarly named legacy cast. General range growth does not automatically enlarge local areas, blink distances, cage size or healing radius.

| New root | Level / mastery | Initial price / cooldown | Complete initial behavior |
|---|---|---|---|
| Osteoforge | 5 / Beginner | 5% / 3s | One paid manifestation; 22-tick handoff; no upkeep or ordinary-melee mana cost; native forms described in section 9 |
| Bone Platform | 10 / Beginner | 2% / 5s | One 3×3 support surface, placement within 8 blocks, 12s life, 0.5s visible formation; valid collision and head clearance; no terrain replacement |
| Shortcut Anchor | 25 / Intermediate | 5% / 15s | One owner anchor for 12s; one return within 24 blocks included in the paid source; current safe destination required; failed return does not fabricate a second anchor |
| Bone Cage | 28 / Intermediate | 5% / 12s | One target-area enclosure, radius 2 / height 3, placement within 12 blocks, 1s formation, 6s life; destructible bars and at least one breakable exit |
| Spatial Pursuit | 60 / Advanced | 5% / 8s | Safe approach to an observed hostile within 24 blocks; stop 2–4 blocks from it; 0.25s departure tell; no placement behind an obstructing wall |
| Spatial Exchange | 60 / Advanced | 10% / 15s | Swap with one eligible target within 16 blocks after a 0.6s warning; target resistance and both collision volumes checked; the move is all-or-nothing |
| Phantom Step | 65 / Expert | 5% + 5% St / 12s | Directional safe blink up to 6 blocks; 0.15s commitment; at most 0.2s native evade window; no extension of an existing dodge window |
| Orange Bones | 68 / Expert | 5% / 10s | Radius-4 marked field within 16 blocks, 0.75s warning, 8s life; same-caster Blue Bones exposure budget, but damages voluntary stillness; no contradictory overlap trap |
| Soul Drain | 70 / Expert | 10% / 18s | 3s interruptible channel, 16-block visible link, 0.5s pulses; total damage budget equals one same-caster Soul Impact; proportional refund capped at half the actual initial payment |
| Soul Levitation | 70 / Expert | 1% for each funded second / 2s exit recovery | Controlled horizontal speed no faster than native walking; vertical speed up to 3 blocks/s, at most 16 blocks above a supported surface; forbidden travel volumes remain forbidden; lost funding ends lift and returns normal fall rules |
| Bone Fortress | 75 / Expert | 18% / 30s | Up to 8 destructible panels within radius 5, 1.2s build, 12s life; at least one two-block exit, no crush placement or world-block changes |
| Soul Overdrive | 85 / Master | 2% for each funded second / 10s after exit | +20% eligible Sans magic damage while active; first second paid at entry; occupies exclusive stance channel; no flat resource refill |
| Spatial Prison | 95 / Master | 18% / 30s | Radius-6 field within 24 blocks, 1s charge, 8s life; suppress only eligible enemy teleport attempts; walking/jumping out is possible; native immunity, admin travel and encounter authority remain respected |
| Dimensional Shortcut | 95 / Master | 18% / 60s | 3s stationary channel to an already discovered, native-authorized safe waypoint; no hostile pressure in the preceding 10s; cross-dimension travel requires an actual authorized native route; no arbitrary coordinates |
| Battle Trance | 98 / Master | 10% / 45s | 15s of 15% lower eligible native weapon stamina costs; preserves original melee timing, gauge, skill ownership and recovery; occupies exclusive stance channel |
| Absolute Dominion | True Authority | 30% / 90s | 1s charge; radius-10 field centered within 24 blocks; 10s duration; 35% eligible movement slow plus eligible teleport suppression, checked each 0.5s; walking out releases its control; no automatic damage |
| Final Judgment | True Authority | 30% / 120s | One finite 12s attack sequence against a valid target within 64 blocks at Authority / 128 at qualified God; section 8 specifies its attack/control budget |

New Platform, Cage and Fortress health uses native attackable-construct handling, with total starting health equal to 50%, 50% and 200% of the caster's native maximum HP respectively, distributed over their physical pieces. Health is captured at admission and never refills through a profile change. Target protection applies to attacks on constructs. The platform gives a 1s visible expiry warning; it grants no hidden fall immunity. Summoning these structures cannot clip or imprison protected players, block an essential trial exit, or create permanent blocks.

Existing Bone Barrage, Bone Spikes, walls, waves, prison, armor, storm, Soul Slam, Blue Soul, Gravity Reversal, immobilization, teleports and Judgment Domain keep their audited native behavior. The companion mapping records the exact aliases and separates finite existing profiles from the following new sustained profiles.

### New profiles on existing roots

Each profile has an independently earned entitlement and a quoted payment, but shares the root's native cooldown and source ownership. Selecting another profile cannot cast twice, refresh charges or erase the longer outstanding cooldown. Keep the original finite profile selectable.

| Profile | Gate | New-profile policy |
|---|---|---|
| Sustained Bone Armor | 45 / Advanced | Pay original Bone Armor admission, then 1%/s; 15% eligible damage reduction; source-local mitigation, no stacking with its finite profile |
| Blaster Guardian on Shield | 61 / Expert | Pay original Shield admission; 0.5%/s idle upkeep and 2% per actual eligible interception; maximum one interception each 2s; cannot intercept unreflectable attacks or provide free offense |
| Blaster Orbit on Orbital Blasters | 75 / Expert | Pay original Orbital admission; 0.5%/s upkeep; explicitly commanded four-node volley costs 5%, at least 4s between volleys; motion alone does not damage |
| Autonomous Bone Barrage on Autonomous Bone Manipulation | 93 / Master | Pay original admission; subsequent finite volleys cost 2%, at least 2s apart; maximum 8 active launched bones from this source; cover and target validity checked every volley |
| Autonomous Blaster Legion on the legacy Absolute Judgment root | New Transcendent qualification | Pay original root admission; 1%/s upkeep; at most 8 active skulls; a four-node Standard volley costs 5% at least every 4s; occupies that source's exclusive stance/profile; independent offense permission required |
| True Sans Authority state on `sans_authority` | True Authority | 18% admission, 90s shared root cooldown, 20s state; +25% eligible Sans magic; no automatic attacks or new resources; exclusive stance channel; legacy Authority profile remains distinct |

## 7. Gaster variants and combat intelligence

### Four profiles, one existing ability system

The Standard skull and every existing Standard formation retain their identity. Phantom, Titan and Judgment are profiles chosen independently of the hotbar skill. Mixed formations use the already-owned profiles only. A preset is checked at admission and its complete composition is quoted before payment. Retargeting never buys an unquoted Titan or Judgment skull.

| Variant | Earned gate | Damage budget / price weight relative to the same Standard cast | Charge / width | Role |
|---|---|---|---|---|
| Standard | Existing ability ownership | 1.00 / 1.00 | Existing timing and width | Balanced baseline; preserves original behavior |
| Phantom | 48 / Advanced | 0.65 / 0.70 | 0.65× charge, minimum 0.35s; 0.60× width | Agile pursuit and bounded tracking; no armor penetration |
| Titan | 81 / Master | 2.20 / 2.75 | 1.75× charge, minimum 1.2s; 1.50× width | Heavy artillery; up to 20% of eligible native armor mitigation bypassed |
| Judgment | True Authority | 1.25 / 1.60 | 1.20× charge, minimum 0.8s; original width | Soul pressure; up to 20% of eligible magical resistance bypassed; valid Karmic interactions |

Damage multipliers apply to total eligible damage across the original exposure window, not once per rendered frame. The original hit-count/exposure ceilings still apply. Mixed price is the current Standard native quote multiplied by the mean node price weight, rounded once by the native payment path. Damage allocation uses the original formation's shares and the corresponding profile multiplier. Standard-only presets therefore preserve the original calculation. Penetration affects only supported native mitigation; it does not pierce blocks, damage protected entities or remove categorical immunity.

Supported firing profiles are continuous, sweep, rapid pulse, charged, delayed, converging, pursuit and manual aim. They are available only where the selected skill has a valid authored behavior. The user can choose a preferred variant, per-formation mix and manual override. Automatic variant selection stays within the preapproved affordable composition.

### Automatic execution

The player selects an eligible target or area and casts. The server director chooses safe skull locations, aims, coordinates charges and fires that finite paid formation. The player resumes native combat as soon as the cast commitment ends. Automatic execution of that cast does not enable independent later casts; Legion, Constellation or another learned autonomous mode supplies that separate permission.

Positioning modes are Personal, Blind Spot, Surround, Aerial, Ambush, Predictive, Manual and Adaptive. Blind Spot uses the target's real observed orientation; it does not reveal hidden targets or skip warnings. Candidate positions need loaded collision clearance and a valid mouth ray. If none works, the source waits within its existing lifetime, uses a permitted alternate location or expires. It never invents damage behind cover.

The director chooses among:

- **Tracking:** follow an actually observed moving target at the profile's bounded angular rate; a fast dodge can escape.
- **Predictive:** aim at an intercept using observed velocity and real committed soul impulses; unknown acceleration remains uncertain.
- **Execution:** prepare a clearly telegraphed lane for an expected intersection; a resisted or changed throw makes the shot replan before lock, miss or expire.

Default maximum charging aim rates are Standard 90°/s, Phantom 180°/s, Titan 35°/s and Judgment 70°/s. Ordinary fixed shots lock aim 0.2s before firing. Explicit sweep/tracking profiles keep their authored firing motion and slower permitted firing tracking; they do not silently become unrestricted homing rays. Cover loss is rechecked on the actual damage trace. No client-supplied prediction becomes a guaranteed hit.

### Automation permissions

| Mode | Permitted intent |
|---|---|
| Defensive | Respond to a real valid threat with learned, enabled defenses; no unrelated target acquisition |
| Balanced | Support the player's current engaged hostile and preserve reserve |
| Aggressive | Initiate only against currently detected, permitted hostiles using an owned autonomous technique |
| Dominion | Prioritize a valid Condemn mark and coordinate independently funded owned sources |

Separate toggles govern independent blaster offense, automatic bones, defensive interception, dodge, emergency teleport, recovery and Colossus cooperation. All default **off** until their corresponding ability is earned and the player enables the permission; automatic positioning/aim for a manually admitted cast defaults **on**. Colossus retains its explicit Follow/Guard/Attack/Hold state. Mode changes never grant abilities. Manual pause, release, target selection and individual summon orders override automatic intent.

## 8. Soul Marionette, the selected six and Final Judgment

These are the seven approved additions to the original roadmap. No extra temporal suspension, rewind, broad reality alteration, Untouchable, Divine Edicts or Throne of Judgment is included. Suggested earlier names such as Gravity Ricochet, Gaster Relay, Bad Time or Soul Cataclysm may describe player combinations; they are not new mandatory skills.

| Technique | Qualification | Price / cooldown | Complete behavior |
|---|---|---|---|
| Soul Marionette | 70 / Expert; owned Grip, Blue Soul, Slam, Crush and Gravity Reversal | 5% acquisition + 1% per held second / 18s | One 6s target-bound link; at least 0.75s of freedom after the end of an actual forced-control interval before another impulse; at most 3 blocks per impulse before resistance/collision, 12-block total displacement ceiling; real trajectory supplies blaster prediction; immediate release |
| Soul Shatter | 84 + ordinary earned Master + Soul Master certificate | No additional cast price; requires an actually landed paid soul outcome | Up to 3 independently expiring stacks, 5% eligible resistance reduction each, maximum 15%; 6s life, at most one stack per target each second; strongest eligible instance across owners; cleanse works; immunity is preserved |
| Causality Lock | New Transcendent qualification | 5% to mark + 5% for one recall / 25s from mark | One visible safe-position anchor, 6s life, 0.6s recall tell; one attempted committed recall; same permitted dimension and current link required; displacement cap 16 / 32 / 64 blocks at Transcendent / Authority / God |
| Infinite Corridor | True Authority | Per pair: 10% creation + 1%/s / 45s shared activation cooldown | One pair at Authority, up to two at God; 20s maximum life; observed loaded endpoints; eligible projectiles, own paid beams and permitted movement can traverse; at most two distinct transitions per attack; no reused pair in one path |
| Gaster Constellation | New Transcendent qualification | 10% admission + 0.5%/s + 2% per Standard volley / 30s | One sustained 12-skull aerial formation; at most 3 skulls fire per paid volley, minimum 2s between volleys; variant-weighted volley cost; idle upkeep continues; no short fixed life while funded |
| Gaster Armageddon | Earned God-qualification quest and claimed Ascension | 30% Standard opening package, variant weighted, plus 2%/s during 12s attack / 120s | Up to 48 skulls in 8 staggered waves of 6; each fires once; opening pays finite shots, upkeep maintains coordination; existing bones, soul links, portals and Colossi cooperate under their own costs and ownership |
| Condemn | True Authority | Free targeting command; 2s reassignment interval | One visible 15s priority mark on an eligible observed hostile; directs already-owned authorized sources; no damage, resistance debuff, free summon or tracking beyond permitted detection; manual orders take priority |

Condemn is independently usable through targeting controls, optional binding or a loadout shortcut. It does not consume an additional registered cast root. Soul Shatter is an earned on-hit modifier. The other five additions have independent cast roots. This classification preserves all seven mechanics without disguising several spells as a single skill.

Infinite Corridor endpoints stay in the same permitted dimension, each within 32 blocks of the owner at Authority / 64 at God; pair separation is at most 64 / 128 blocks respectively. Both endpoints must be currently observed, loaded and safe. The owner, consenting permitted allies, fitting owner-bound Colossi and eligible owned attacks may use a pair. An enemy can traverse only through a separately paid, successful native-permitted displacement with its ordinary resistance and protection checks; the portal grants no new control.

Corridor consumes the attack's remaining permitted path length, including the spatial entrance-to-exit distance. Every segment is traced in loaded geometry. A redirected attack preserves one owner, one payment and one hit/exposure identity. Personal movement also validates the destination, passenger state, encounter rules and native travel permission. Closing a pair releases travelers to their last safe position; it cannot strand or duplicate an entity.

For the new roots, define B as the total eligible damage budget of one same-caster Standard Gaster Blaster cast. One paid three-node Standard Constellation volley has **0.6B total**, split equally, with 1s charge and 1s firing. The entire 48-node Standard Armageddon package has **4B total**, split over all admitted nodes, with 1.2s charge and 1.5s firing per node. Profile damage/price weights apply to those shares; a node is never one free full B. Existing legacy sources keep their own actual budgets.

Armageddon's first wave begins after a 1.5s deployment warning; subsequent waves start 1.25s apart, so the last is admitted at 10.25s, before the 12s coordination phase ends. Quoted variant charge is bounded at 2.1s and firing at 1.5s for this source; all eight waves finish within an 18s absolute lifetime. Already admitted shots finish only while the source remains valid; failed upkeep or ownership loss retires the remaining sequence. One body or portal cannot be counted as two cooperating sources. Armageddon itself creates no Colossus, corridor or soul tether.

### Final Judgment: a finite cinematic attack

Choose a single **12-second** attack timeline. The 30% native opening cost covers this finisher's own finite bone/blaster package. Independently active auxiliary sources retain their own payment. The caster commits for the initial 0.8s, then can move and defend within native action rules. Cinematic camera framing is optional and never forces another player's camera.

| Time | Sequence | Target's counterplay |
|---|---|---|
| 0–1s | Visible judgment mark and brief eligible soul seizure | Resist, cleanse, break sight, interrupt initial commitment |
| 1–7s | Six spaced directional impulse opportunities, each with a visible bone lane | Shared control resistance limits actual displacement; movement/defense gaps; blocked or resisted throws stay blocked |
| 7–10s | Up to 6 coordinated blaster nodes at the actual current target region | Charge tells, cover, native defenses and real dodging |
| 10–12s | One aerial/converging finish with 1s clear charge, then recovery | Escape the converging lane, cover or interrupt source; no forced placement into it |

Total first-playable damage budget is **three same-caster Standard Gaster Blaster cast budgets**, split 30% among bone stages, 40% among coordinated blasters and 30% to the finish. Stage shares are finite and are not reissued on a miss. Inside this finisher, eligible variant selection is cosmetic: the authored stage timings and fixed quoted budget override ordinary profile timing/damage multipliers. Native mitigation and protection apply to every hit. There is no health-percentage execution or automatic kill.

The 12s timeline is not a 12s stun. Shared hard-control resistance can deny later impulses completely. A resisted target still faces the remaining visible attack lanes at its real location. Leaving the valid link, dimension, encounter or detection context retires uncommitted stages. Defeating the target ends the source; it does not retarget the remaining finisher to a second victim.

## 9. Osteoforge: one native arsenal

| Form | Native provider | Required identity |
|---|---|---|
| Bone Spear | Weapons of Miracles Agony | Original attacks, movement, innates, sounds, guard and native state |
| Bone Staff | Reviewed Wukong JinGuBang 1.0.0-neoforge-staff-port.1 bundled with 0.6.0-alpha.1; original WoM Staff fallback for a missing or unreviewed provider | Original staff moveset only; Wukong spells are outside the approved port |
| Bone Eclipse | Weapons of Miracles Moonless | Original attacks, disappearing behavior, Recto/Verso and independent state |

The staff choice is explicit and fixed for one paid manifestation. Availability shows the actual provider; WoM Staff is never labeled JinGuBang. An unverified provider remains unavailable. All other Sans abilities remain usable while the arsenal is equipped, subject to their native action commitments.

The 22-tick summon is fixed: dominant arm raises during ticks 0–5; floor energy appears 5–8; the bone weapon rises 8–15; it travels toward the real hand 15–19; catch and native capability handoff occur 19–22. Before the handoff, the presentation weapon cannot attack. An airborne/no-floor cast uses a visible condensed-bone emergence beside the lower body and the same handoff timing. Both dominant hands, normal/slim rigs and supported native animation rigs use the real hand transform.

Form morphs take **12 ticks**: 0–3 release into a controlled pose, 3–9 retract/reshape/extend, 9–12 settle into the next form. Capability changes occur once at the native safe handoff boundary. Spear tip retracts to Staff; Staff contracts into Eclipse; Eclipse fragments extend into Spear. A blocked action rejects the cycle before mutation. No cycle occurs during attack, held-charge, hitstun, recovery or an unsafe equipment state. Form changes cost no extra mana and cannot refill or merge any resource.

Each form preserves its own original innate gauge, stacks, timer decay, cooldown, stance and mutable native skill data. Staff additionally preserves original stance, Focus, charged progress and dodge state; Moonless preserves Recto/Verso independently. Time-sensitive state follows actual native decay while dormant. Prior player dodge/equipment state returns correctly when the staff or manifestation ends. First-time form initialization uses legitimate native defaults and grants no earned charges or unowned skills.

There is exactly one owner-bound manifested item. Ordinary melee has no additional mana or durability burden; native stamina and legitimate innate rules remain governed by the original provider and reviewed resource integration. The displaced real item is held by one custody owner and restored exactly once. Drop, sale, storage, trade, copying, foreign-owner use and stale-item replay cannot retain the temporary weapon. Cancellation, failed handoff, death, logout, dimension change and revocation retire the source and recover real equipment. A failed switch restores outgoing equipment/state or safely retires the manifestation.

Bone cosmetics use a slender articulated Spear, long segmented Staff and curved Eclipse blade. They retain original native hand relationships and collider timing. Native movesets are reused; an animation imitation is never presented as the original. The reviewed native Wukong provider is now built alongside the addon and packaged with its corresponding source archive. Its scope, licensing, custody and verification boundaries are recorded in the [native staff guide](WUKONG_STAFF_PORT.md); the [release receipt](https://github.com/anjo7778/Hunters-and-Gates/blob/d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee/docs/verification/sans-0.6.0-alpha.1.json) must bind the actual accepted runtime and source artifacts before delivery.

## 10. Gaster Colossus

The Colossus is an attackable skeletal dragon with a Gaster skull and swept-back crests. Its jaw and beam follow the actual mouth transform. It has native ground/flight navigation, finite physical hurtboxes, safe passenger handling and a persistent owner slot. It remains while its owner retains it and pays upkeep; there is no short arbitrary summon lifetime.

### Costs, actions and recovery

| Action | Extra native mana | Timing / result |
|---|---:|---|
| Initial summon of one slot | 18% | Level 50 + earned Advanced; 30s native summon cooldown; 22-tick assembly; no attacks or riding before assembly completes |
| Mandatory upkeep | 1% per second per active Colossus | Applies while idle or on Hold as well as in combat |
| Claw | 0 | 3s attack cooldown; committed close strike |
| Bite | 0 | 5s; committed close bite |
| Tail sweep | 0 | 8s; actual rear/side arc |
| Physical ground slam | 0 | 15s; marked local physical impact, no terrain destruction or free magical eruption |
| Gaster beam | 4% | 1s charge; 10s cooldown; line of sight, current target and next upkeep reserve rechecked at fire |
| Ordinary repair | 1% | Restore up to 5% of that body's maximum HP; Low / Normal / High intervals 4s / 2s / 1s |
| Reconstruction after defeat | 18% | 4s rebuild; returns at 25% HP after valid placement and successful body admission |
| Movement, riding, orders, dismiss | 0 | Native safe timing; no free attack or cooldown reset |

Only the beam among the five combat attacks spends extra owner mana. An unaffordable beam falls back to a valid physical attack when its order permits one; unaffordable upkeep retires the source. Each body has a shared recovery plus per-attack cooldowns. Mounted and autonomous commands use the same scheduler, geometry and price. Beam starts are staggered across bodies by at least 0.25s; simultaneous requests cannot all spend the same reserve.

Initial body-health scaling preserves the current native candidate's `clamp(2 × owner maximum HP, 32, 1024)` baseline. That is a bounded summon-health balance value, not a cap on the player's native HP or future ranks. Physical attacks keep native strength scaling and the existing damage attribution. Higher-rank body scaling is a distinct later tuning migration, never a silent reset of the saved slot's health fraction.

Manual dismissal, death, zero mana, insufficient next upkeep, logout, invalid dimension or lost ownership ends the live source. Dismiss/resummon retains the saved slot health fraction and relevant recovery; it does not heal for free. A defeated slot stays defeated until a legitimate paid reconstruction or paid defeated-slot recast completes. A deliberate recast uses its actual initial 18% payment, not an additional reconstruction charge. No paid reconstruction ticket survives loss of its source, and a failed body admission cannot resurrect the slot twice.

### Earned independent slots

| Slot | How it is earned | Rules after earning |
|---|---|---|
| 1 | Level 50 + earned Advanced, learn the summon | One independent paid source and saved health record |
| 2 | Existing earned Transcendent mastery; sustain slot 1 through 60 actual paid combat seconds, 10 confirmed hits and 3 distinct eligible hostiles | Separate full summon payment, upkeep, health and recovery |
| 3 | Slot 2 certificate; maintain two live paid Colossi for 120 combat seconds each; 20 total confirmed hits, at least 5 per body, across 5 distinct eligible hostiles | Same independence; hard maximum 3 active owned bodies |

Idle upkeep, free casts, neutral/farm-tagged targets and other summons do not earn certificates. Unfinished relevant encounter progress resets on dismissal/logout/source loss; earned certificates persist. Earning a slot creates no free body. These existing summon challenges stay independent of Soul Warden job ownership and preserve already earned outcomes.

Upkeep is charged through the shared native account. If the combined next bill cannot be paid, dismiss newest sources first until the remaining paid set is affordable. Each slot's owner can inspect health, phase, upkeep and current order; a selection never redirects a stale command to another body.

The existing management screen has **Roster, Orders, Attacks and Recovery** pages. Follow, Guard, Attack, Hold, Ride, Land and Dismiss target the selected owned body. Hold suppresses voluntary attacks. Ride requires explicit rider attack input. Recovery provides repair/reconstruction toggles, reserve, priority and beam policy with Apply/Revert. Changing policy does not heal, summon, alter earned capacity or bypass a current cooldown.

## 11. Vitality, passives and reactions

All learned modifiers below act through native resources and combat hooks. They do not consume active slots. Their UI states the current amount, trigger, cooldown and whether the feature is armed. Automatic reactions require permission; ordinary manual parry/dodge remains usable.

| Node | Gate | Final first-playable rule |
|---|---|---|
| Soul Regeneration | Awakening | +10% native health-regeneration rate; no extra instant-heal loop |
| Mana Circulation | 15 / Beginner | +10% native mana-regeneration rate |
| Bone Reinforcement | 20 / Beginner | 10% lower eligible native guard stamina cost; combined Sans guard/Trance reduction capped at 25% |
| Endless Endurance | 32 / Intermediate | +10% native stamina-regeneration rate; preserves native recovery lockouts |
| Soul Reinforcement | 40 / Intermediate | 15% shorter newly applied eligible control durations; source-local, no blanket cleanse or immunity |
| Adaptive Recovery | 58 / Advanced | Crossing below 35% HP arms +20% native health regen for 6s; 20s cooldown; no refresh while cooling down and no instant heal |
| Unbreakable Soul | 78 / Expert | +15% eligible native stagger resistance; no general damage immunity |
| Karmic Retribution refinement | 80 / Master; original cast owned | +10% eligible damage only inside the actually paid native Karmic lease; no free proc, extra lease, indefinite refresh or change to the original finite profile |
| Absolute Soul Control | New Transcendent qualification | +20% eligible control duration or impulse strength before shared resistance/collision ceilings; never lifts categorical immunity |
| Last Breath | 90 / Master | One eligible otherwise-lethal rescue to 15% maximum HP if 10% mana is affordable; 240s persistent cooldown; no resurrection, void rescue or forced-removal bypass |
| Immortal Will | New Transcendent qualification | Upgrades the same Last Breath to 25% HP and clears eligible movement debuffs; same 10% cost and same 240s cooldown; no second charge |

Soul Restoration retains its level-38 Intermediate native HIGH cast, 30s cooldown and up-to-15% healing. Skeletal Reconstruction retains its level-80 Expert native APEX cast, 60s cooldown, 24-tick channel and up-to-30% healing. Damage, movement beyond 0.5 block, attacking, item use or another useful incompatible Sans cast interrupts Reconstruction. Neither healing skill revives, refunds on interruption or earns progress from overheal/self-damage farming.

| Reaction | Gate | Trigger and resource contract |
|---|---|---|
| Skeletal Counter | 18 / Beginner | After a real native parry with a paid Osteoforge form, pay 2% to empower the next committed native melee hit within 2s by 25%; 8s cooldown; no fabricated extra animation or hit |
| Reflex Dodge profile | 25 / Intermediate | Explicit timed native-evade input; 5% stamina, 8s reaction recovery floor plus a newly started native root cooldown (currently 11s), whichever expires later; at most 0.15s qualifying window; does not grant the legacy Expert automatic stance |
| Soul Reversal | 45 / Advanced | Explicit 0.3s armed response to one native-reflectable magical projectile; 5% mana, 15s cooldown; redirect at 50% original damage through native ownership/protection rules; unreflectable beams and protected attacks stay unreflectable |
| Spatial Counter | 50 / Advanced | A real successful native defense may offer one safe relocation beside a valid attacker within 12 blocks; 5% mana, 12s cooldown, maximum 4-block displacement; no occupied destination or through-wall swap |
| Transcendent Reflex | New Transcendent qualification | Upgrades the same manual Reflex window to at most 0.25s; preserves native limits, stamina cost and shared cooldown |

One incoming event can trigger at most one new movement reaction and one compatible defensive resolution. The player's selected reaction wins; otherwise survival, manual defense, defensive teleport and ordinary automatic evade are considered in that order. New reactions observe an already-resolved native defense and cannot duplicate it. A pending native commitment can deny a reaction. New Reflex, Transcendent Reflex and Spatial Counter profiles share the new movement-recovery rule and honor their native root cooldowns. Every manual Reflex admission starts the existing 11s root clock as well as its 8s floor. Existing legacy Instinctive Dodge and Emergency Shortcut retain their original 11s and 15s native cooldown semantics and are not retroactively given a new cross-root cooldown in this design update. A broader legacy defense balance migration requires explicit review. Last Breath/Immortal Will share one source and cannot chain.

## 12. Distance progression and remote summoning

The six distance dimensions are **owner-to-target acquisition, owner-to-summon placement, muzzle-to-hit ray length, sustained activity radius, soul/anchor link length and local effect radius**. They are evaluated separately. A larger target range does not enlarge a cage, a blast radius, a teleport step or a heal.

Existing Standard local profiles preserve their current 24-block single-beam and common 32-block formation baselines. The earned extended-targeting profile supplies the following progression. At the 2 December design baseline, its native migration and world simulation were pending. The implemented targeting and actual 110/180-block rendered warning/firing checks are recorded in the [playable guide](SANS_PLAYABLE_GUIDE.md) and [release receipt](https://github.com/anjo7778/Hunters-and-Gates/blob/d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee/docs/verification/sans-0.6.0-alpha.1.json).

| Qualification | General acquisition R |
|---|---:|
| Awakening | 24 blocks |
| Beginner | 32 |
| Intermediate | 48 |
| Advanced | 64 |
| Expert | 96 |
| Master | 128 |
| New Transcendent qualification | 192 |
| True Authority | 256 |
| Native-qualified God class | 512 |

The milestone is an entitlement ceiling, not a mandatory active scan radius. Standard extended acquisition and maximum muzzle ray use R. Phantom uses R up to a maximum 256 at God. Titan uses 2R from its Master gate, and Judgment uses 1.5R from true Authority. Each profile still needs its own learned variant and underlying ability. Existing native formation timing/cover rules continue to apply.

| Feature | Transcendent | True Authority | Qualified God | Distance being limited |
|---|---:|---:|---:|---|
| Standard extended | 192 | 256 | 512 | Acquisition and independent muzzle-ray maximum |
| Phantom extended | 192 | 256 | 256 | Acquisition and independent muzzle-ray maximum |
| Titan extended | 384 | 512 | 1,024 | Acquisition and independent muzzle-ray maximum |
| Judgment extended | Locked | 384 | 768 | Acquisition and independent muzzle-ray maximum |
| Soul Marionette | 64 | 96 | 128 | Owner-to-target live link; Expert/Master start at 24/32 |
| Soul Shatter | 64 | 96 | 128 | Maximum eligible hit acquisition; starts at 32 at Master; never extends the underlying attack |
| Causality Lock | 96 | 128 | 256 | Acquisition and recall link; actual displacement remains 16/32/64 |
| Condemn | Locked | 256 | 512 | Owner-to-mark link and actual detection |
| Constellation | 192 | 256 | 512 | Formation activity envelope around owner |
| Armageddon | Locked | Locked | 512 | Formation activity envelope around owner |

Remote blasters may occupy a valid location up to **12 blocks around the selected eligible target**, with owner-to-muzzle placement limited to that profile's acquisition limit plus 12. All actual damage recipients must still lie inside the source's eligible owner-distance envelope and its valid muzzle path. The placement allowance therefore cannot extend acquisition or turn a local beam into global damage.

Mixed formations check entitlement per node: effective reach is the minimum of that node's variant range and the source's activity envelope, where one exists. A Titan cannot lend its range to a Phantom. Constellation and Armageddon's activity envelope stays at most 512 at God even when their Titan nodes could individually support longer ordinary casts. Each recipient still needs valid native targeting/protection and an actual unobstructed path.

For example, a qualified God Standard can acquire an actually observed target 500 blocks away and place a muzzle 10 blocks behind it if both positions and the necessary ray are actively simulated. A Phantom capped at 256 cannot perform that acquisition. Titan's 1,024 ceiling and Judgment's 768 ceiling remain distinct from the generic 512 milestone.

Loaded/ticking chunks, world border, native perception, encounter boundaries, target protection and current collision determine whether the nominal distance is usable. No cast force-loads a giant radius or damages unseen unloaded entities. Rejected remote preflight does not spend the cast. A committed source that loses valid simulation stops safely without inventing damage or loot. Portals consume their actual path budget and cannot extend acquisition. Future ranks can extend qualified curves through native-supported progression; simulation work remains finite.

## 13. Eye of Judgment, motion and visual language

Eye of Judgment is available **at awakening**, cosmetic and free, with no skill point or additional active node. Save the user's mode, eye side, palette, intensity, trail choice and bounded head-local offsets. Supported modes are Progressive, Cast Only, Combat Only, Always On and Off. Always On and Off are available immediately; progression changes the available visual style and the Progressive default, never forces a mode.

| Earned stage / action | Progressive presentation |
|---|---|
| Awakening | Brief pulses on Bone Barrage, Shortcut and Gaster Blaster |
| Soul Warden | Combat glow while actually engaged |
| Soul Overdrive | Stronger short trail while the paid state is active |
| Transcendent mastery | Continuous steady glow with distinct cast pulses |
| True Authority | Bounded additional aura while its authorized state is active |

Classic uses ivory bones with cyan/yellow eye energy. Crimson/Black uses dark bone accents and crimson energy. Existing void, divine and frost palettes remain available. Body appearance, smooth bone/skull surfaces and energy color remain customizable. The eye is a head-local effect, not a mandatory skin edit. It respects invisibility, spectator hiding, opaque headgear, hair/masks, normal/slim rigs and supported HD/custom heads. No cosmetic choice changes hitboxes, detection, timing or damage.

Retain the approved Gaster poses and Gravity Slam gesture. Default casting is animation-light: head/arm follows the target first, torso follows next, and feet pivot only for a larger sustained offset. Short gestures blend back into native locomotion; idle breathing and deterministic small gesture variation keep repetition natural. Close threats reduce gesture amplitude without reducing cast duration or telegraph readability. Low mana changes visual intensity only within readable bounds. Signature deployment, Osteoforge handoff, Colossus assembly and Final Judgment receive dedicated sequences; autonomous attacks do not repeatedly seize the player's entire body.

The Standard skull keeps its recognizable shape. Phantom is smaller and swept back, Titan broad and reinforced, Judgment ivory/black with cyan/gold channels. Each has a distinct charge sound/shape and a correctly aligned jaw/muzzle. Bone attacks use physical forms and visible activation markers; blue/orange movement rules also have readable symbols and animation for color accessibility. Long beams use finite geometry and level-of-detail effects, never one particle per block. Any imported assets or motions must have usable permission and retained attribution; no dependency on Cosindra or repeated external-download requests is introduced.

## 14. Enemy response and finite simulation

Enemies respond to real visible cues according to their actual movement, perception, stamina and intelligence. Mindless mobs may continue charging. Armored foes may commit to a tanking defense. Agile enemies can leave a telegraphed lane; trained Hunters can flank or interrupt; bosses can adapt to repeated observed patterns. Reaction does not read the player's hidden inputs or grant perfect dodges. A sufficiently strong enemy can resist control and overwhelm the player at any named rank.

The hazard interface exposes finite beam charge lanes, active rays, bone markers and permitted control effects. AI sees only the cues it could legitimately perceive and uses its own native action/recovery budget. A failed dodge remains a failed dodge. Pattern memory is bounded to the last four relevant observed attacks over 20 seconds, and does not reveal future casts. Native movement capability, not a displayed rank, decides which reaction is physically possible.

### Initial work budgets

These are admission defaults to measure during implementation, not performance claims. Never omit authoritative collision or damage checks to make a frame look fast.

| Budget | Initial extension default |
|---|---:|
| New + current visible blaster nodes considered for extension admission | 128 per owner; 64 per individual formation |
| New sustained/finite extension formation controllers | 4 per owner, also bounded by native construct admission |
| Server-wide blaster-node extension admission ceiling | 1,024; configurable within measured server limits |
| Earned Colossi | 3 per owner; additional server body cap |
| Marionette / Causality / Condemn sources | 1 of each per owner |
| Infinite Corridor pairs | 1 at Authority, 2 at qualified God |
| Candidate targets / candidate positions per director update | 16 / 8 |
| Full director planning interval | Once per 4 ticks per source, staggered |
| Source-local rendering | Distance-based LOD; never changes server geometry or damage |

The 128-node target allows a 64-node legacy formation, a 12-node Constellation and a 48-node Armageddon to coexist when the underlying native controller admission also permits it. Existing already-admitted sources finish correctly. If verified legacy admission allows more than this initial extension target, preserve that native behavior and reject new extension admissions until capacity is available; do not silently nerf or truncate the legacy cast. Global budgets can reject new sources before invoking native casting/payment. A larger character range does not increase the number of targets scanned per update.

Every attack uses one source identity, finite lifetime/paid upkeep, bounded hit accounting and actual owner attribution. Cleanup on death, disconnect, dimension transition, source revocation, invalid provider or world unload retires its effects exactly once. Saved records retain entitlements, health fractions, cooldown obligations and user settings; they do not serialize live funded entities or reusable payment tokens. No mechanic relies on forced chunk loading, remote placeholder damage or attacks from an unloaded source.

## 15. Complete inventory and implementation handoff

The [mapping](SANS_ABILITY_MAPPING.md) accounts for all **64 original roadmap rows** and **7 later selected nodes**. Those 71 conceptual nodes include existing skills, passive improvements, reactions, forms and commands. They are not 71 hotbar buttons.

The current authored native cast/stance inventory has **69 roots**: **47 preserved + 17 original-roadmap additions + 5 independent expansion additions**. The five expansion roots are Marionette, Causality Lock, Infinite Corridor, Constellation and Armageddon. Soul Shatter is a modifier; Condemn is a targeting command. Three Osteoforge forms are one cast root, three Colossus slots are one summon root, and the four blaster variants are profiles.

**Historical implementation requirement (2 December):** the then-current 64-per-family parser limit and 36-entry `design.json` inventory needed reconciliation. **Current source:** the parser permits 96 roots for Sans while retaining 64 for every other family; the authored ability catalogue and `design.json.registered_ids` both contain the same 69 existing IDs. Karmic Retribution is documented as a paid active finite lease, and Absolute Judgment as a paid active coordinated stance. Generated catalogue metadata is checked against the authored source. These storage and metadata corrections do not enlarge active combat budgets, create additional abilities, change prices or qualifications, or rename saved IDs.

### Historical source-specific status at the design baseline

This table preserves the original implementation boundary from the 2 December design baseline. Statements about missing implementation are historical; the [playable guide](SANS_PLAYABLE_GUIDE.md), [native staff guide](WUKONG_STAFF_PORT.md) and [exact release receipt](https://github.com/anjo7778/Hunters-and-Gates/blob/d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee/docs/verification/sans-0.6.0-alpha.1.json) record the delivered implementation and acceptance. That base release keeps the four higher Authority/God roots locked; the separately reviewed earned-qualification follow-up is documented in [the progression runtime](SANS_AUTHORITY_RUNTIME.md). Natural-play balance and the separate cinematic port retain their own acceptance.

| Area | What this design establishes | Runtime status boundary |
|---|---|---|
| Existing 47 entries | Exact stable identities, old gates/costs/CD preserved | Audited on the consolidated candidate; not proof of a final all-Sans release |
| Osteoforge | Full native handoff, state, custody and visual contract | Current implementation and exact-source acceptance are recorded in the playable and native staff guides |
| Colossus | Earned 3-slot behavior, free physical attacks, paid beam/upkeep/recovery | Earlier component/native evidence exists; complete combined release/gameplay acceptance is separate |
| Jobs and trials | Reachable Job Change, separate ordinary mastery, native lineage, exact encounter objectives | Candidate implementations do not establish completed native selection, evolutions or natural playthrough |
| New profiles, passives, expansion and ranges | Complete initial gameplay rules and numerical defaults | Requires implementation and measured balance |
| Eye and presentation | Full modes, progression and motion contract | Existing renderer/settings and later visual work have separate acceptance |

### Required acceptance for the implementation

1. **Ownership and compatibility:** all 47 old IDs, awakening Gaster access, earned old mastery/Authority, saved jobs, native prices and cooldowns survive migration; new gates never grant old unowned skills accidentally.
2. **Original native weapons:** exercise every form's actual combos, sprint/aerial/charged attacks, movement, guard, innates, sound and native state. Cycle during legal and illegal windows; preserve Focus, timers, dodge, Recto/Verso and real displaced equipment through failure and lifecycle cleanup.
3. **Resource economy:** native traces show each initial cast, autonomous volley, idle upkeep, repair, beam and reconstruction charged once. Free Colossus physical attacks remain free; manual ordinary casts keep native behavior; insufficient funds never produce future attacks.
4. **Control and targeting:** resisted Marionette/recall/Final Judgment cannot force later hits. Shared control resistance, cover, Blue/Orange semantics, teleport protection, portal path identity and target loss remain correct across multiple owners.
5. **Progression:** earn the first job at level 40 using accessible mechanics; earn all six certificates and the new Transcendent trial without needing the job or a reward being unlocked. Verify native Vessel selection, all evolution claims, repeat attempts, existing jobs and caps 1/25/50/100/above-100/uncapped.
6. **Summons and persistence:** earn slots through real paid combat; verify independent health, stable selection, paid repair/reconstruction, newest-first upkeep loss and actual save/rejoin/death. Settings and certificates persist; live payment sources do not.
7. **Real frames and input:** both ability pages and vanilla bar, safe remapping, soul-control release, all form handoffs, normal/slim/both-hand rigs, eye modes/occlusion, mouth-aligned beams and moving targets. Screenshots or source code alone do not establish working native input.
8. **Ranges and performance:** check each actual boundary, especially Phantom 256 / Standard 512 / Judgment 768 / Titan 1,024 at God, owner vs muzzle distance, portal distance, unloaded targets and crowded formations. Measure dedicated server and client load with real collision/damage enabled.
9. **Delivery:** exact-source build, applicable component/native/rendered regressions, natural-world balance and save migration precede merge, publication, pack activation and Test Studio delivery. This design update claims none of those runtime outcomes.

The base Sans release 0.6.0-alpha.1 delivers its approved available branches, variants and selected techniques while keeping the four higher Authority/God roots and their dependent profiles locked. [The earned Authority/God follow-up](SANS_AUTHORITY_RUNTIME.md) implements fragment custody, True Authority, the user-approved God-qualification quest and separate Ascension admission for those roots. Its [draft PR #196](https://github.com/anjo7778/Hunters-and-Gates/pull/196) has separate source-bound acceptance, release and activation; the base release does not acquire those unlocks merely because this design is updated. Balance changes discovered in actual play should update a versioned numerical baseline while preserving the identities, ownership and accepted gameplay scope.

## 16. Reviewed sources

This document combines the historical inspected source with the settled design defaults. The dates and exact commits below identify that baseline evidence. Current implementation and completed delivery evidence are maintained in the [playable guide](SANS_PLAYABLE_GUIDE.md) and [release receipt](https://github.com/anjo7778/Hunters-and-Gates/blob/d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee/docs/verification/sans-0.6.0-alpha.1.json); the historical references below are not a substitute for exact-source acceptance.

- [Approved intelligent-combat expansion, 14e36c82](https://github.com/anjo7778/Hunters-and-Gates/blob/14e36c82abc053ea4b6533d11234ef2d35cf8f88/docs/SANS_FINAL_DESIGN.md): four variants, autonomy, Marionette, six selected techniques, scalable ranges and future native ranks.
- [Audited 47-entry catalogue, 9b388e94](https://github.com/anjo7778/Hunters-and-Gates/blob/9b388e941da5fee1bba0f74e43ecdd77ec2eda63/powers/families/sans/abilities.json): exact existing IDs, native cost bands, cooldowns and behavior.
- [Current admission and legacy gates, 9b388e94](https://github.com/anjo7778/Hunters-and-Gates/blob/9b388e941da5fee1bba0f74e43ecdd77ec2eda63/addon/src/main/java/com/huntersandgates/platform/PowerEvolution.java).
- [Existing earned mastery, 029c36d0](https://github.com/anjo7778/Hunters-and-Gates/blob/029c36d04b9c4d1445fcbe537278acbc8a715165/powers/families/sans/mastery.json).
- [Colossus design and source-specific checkpoints, 029c36d0](https://github.com/anjo7778/Hunters-and-Gates/blob/029c36d04b9c4d1445fcbe537278acbc8a715165/docs/SANS_COLOSSUS_COMBAT_CORE.md).
- [Osteoforge native provider/custody requirements, 029c36d0](https://github.com/anjo7778/Hunters-and-Gates/blob/029c36d04b9c4d1445fcbe537278acbc8a715165/docs/SANS_OSTEOFORGE.md).
- [Native job/progression foundation, b729d0a4](https://github.com/anjo7778/Hunters-and-Gates/blob/b729d0a408f2d4ceec85d404bcbd84e546a685ed/docs/SANS_NATIVE_PROGRESSION_FOUNDATION.md).
- [Soul Warden native selection candidate, b729d0a4](https://github.com/anjo7778/Hunters-and-Gates/blob/b729d0a408f2d4ceec85d404bcbd84e546a685ed/docs/SANS_NATIVE_SOUL_WARDEN.md).
- [Branch certificates, b729d0a4](https://github.com/anjo7778/Hunters-and-Gates/blob/b729d0a408f2d4ceec85d404bcbd84e546a685ed/docs/SANS_BRANCH_CERTIFICATES.md) and [Judgment Hall candidate](https://github.com/anjo7778/Hunters-and-Gates/blob/b729d0a408f2d4ceec85d404bcbd84e546a685ed/docs/SANS_JUDGMENT_HALL_RUNTIME.md).
- [Isolated native Wukong restoration checkpoint, 8f0155bd](https://github.com/anjo7778/Hunters-and-Gates/blob/8f0155bd851c03a00a1925668112e1ca887f0234/docs/WUKONG_STAFF_PORT.md): source/component progress is distinct from native port compilation and full gameplay acceptance.
