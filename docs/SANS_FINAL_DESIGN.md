# Sans — final player combat design and release handoff

**Design targets, not implementation or verification claims.** 2026-12-02.
Reviewed lead baseline `a03f40a3e1a3a0bb4d912b81fb3707ddd430ad1b`. The lead owns runtime changes; this document does not change registration, assets, release pins or tests. Finish and release Sans before extending these systems to the other 73 families.

## 1. Non-negotiable boundaries and compatibility

MC 1.21.1 NeoForge; use installed SoloCraft/SLR, Epic Fight and Weapons of Miracles. Sans is a durable frontline melee/magic hybrid, not a one-HP character. Player-only release: no NPC Sans bearers or NPC-bearer tests; player summons and hostile trial bosses need AI. Native Hunter class, rank, stats, level, mana, stamina, equipment, quests, job and ownership remain authoritative. No replacement XP/mana/jobs. Mastery, job, Transcendence and true Authority are distinct; all six branches can eventually be mastered. Existing cross-family interfaces and earned data are preserved.

Read [existing Osteoforge research](SANS_OSTEOFORGE.md), [family status](../powers/families/sans/status.md), [ability catalog](../powers/families/sans/abilities.json), [mastery](../powers/families/sans/mastery.json), [power policy](POWER_POLICY.md), [SLR integration](SLR_INTEGRATION.md) and [release procedure](RELEASING.md). The original design baseline included 36 registered legacy entries; the linked family status records subsequent implementation and its current count. The 64 target nodes below supplement/reconcile those entries, not delete anything or imply 64 cast buttons.

- Map existing matching mechanics to their current IDs after review; keep extra legacy moves (Twin/Quad, Tracking, Shield, Counter, Dome, Tunnel, Wall, Rain, Soul Slam, Chain/Emergency Shortcut, etc.). Never rename an ID or silently replace learned functionality. Candidate aliases to audit: Eruption/Bone Spikes, Crossfire, Orbit/Orbital, Convergence/Concentrated Judgment, autonomous bones, Reflex/Instinctive Dodge. They are not automatic merges.
- Existing `sans_absolute_judgment` is a coordinated **Transcendent stance**, not the proposed job evolution of the same display name. Keep its ID, existing allocation and earned access. Existing `sans_authority` is separately registered with older mechanics; preserve legitimate learned legacy behavior while requiring the new Authority qualification for new true-Authority benefits. Audit old ownership/entitlements rather than grandfathering new Authority. Never overwrite native Ruler's Authority.
- Existing Karmic Retribution is an active finite lease, not a passive. Retain that cast; introduce any proposed passive as a bounded nonstacking mastery improvement only after compatibility review. Likewise preserve existing numeric costs and effects until balance/testing establishes safe changes.
- `family.json` currently says both `npc_use: true` and player-exclusive default. Enforce player-only scope in admission without introducing new NPC content or corrupting existing saves. Do not extend this handoff to other families.

## 2. Progression and mastery

Standard 100, custom caps above 100 and uncapped keep target levels. Optional compressed cap C (integer 1–99): effective level = 1 + floor((original level − 1) × (C − 1) / 99). 100 maps to C; ties follow prerequisite order, never auto-grant. Default native Job Change level 40 maps with the same formula only if the native quest supports it. Explicit native thresholds must remain reachable or configuration must warn/reject full-progression mode. Uncompressed lower caps intentionally prevent upper eligibility; warn. Never reduce stored levels, stats, earned skills/jobs/mastery on cap changes; disable further leveling above the cap. Even C=1 requires all quests and sequential mastery.

B/I/A/E/M = Beginner/Intermediate/Advanced/Expert/Master mastery evidence, T = earned all six Master certifications plus Transcendent trial, AU = Sovereign job evolution plus Authority prerequisites and separate trial. Starters unlock at awakening. Each other node needs its level, prior relevant nodes and earned mastery evidence; mastery objectives must only use mechanics already available at that point. Existing mastery challenges may be reused after auditing circular gates; validated hostile/training outcomes, distinct encounters and cooldown windows, not spam/neutral mobs. No job gate on ordinary/T branch skills. Authority remains separately gated; native fragment/attunement and ownership rules must be honored. No automatic authority at level 100.

## 3. Compact ability targets

Branches Bn bone, G blaster/Colossus, S soul, P spatial, O Osteoforge, V vitality. Types A active, Psv passive, R reaction, Tgl toggle, F form, Au Authority. Cost proposal (percentage of native max mana, rounded/debited by actual native rules): L=2%, M=5%, H=10%, X=18%, U=30%; St=5% native max stamina. CD in seconds; — no extra cast cost. These are proposed balance targets, not changes to existing working costs. Each row's gate includes its listed level. Native commitments and shared cooldowns apply.

| Level | Node | Branch/type | Gate | Effect | Cost / CD | Counter |
|---:|---|---|---|---|---|---|
|1|Bone Barrage|Bn/A|Starter|Aimed projectile volley|L/2|Cover|
|1|Hunter Shortcut|P/A|Starter|Safe 8-block blink|L/5|Predict landing|
|1|Soul Regeneration|V/Psv|Starter|+10% native health regen|—|Pressure|
|5|Osteoforge|O/F|B|Manifest native arsenal|M/3|Interrupt|
|8|Bone Eruption|Bn/A|B|Marked ground spikes|M/6|Move|
|10|Karmic Retribution|S/Psv*|B|Capped refreshing damage lease; preserve legacy cast|—*|Cleanse|
|10|Bone Platform|Bn/A|B|Temporary standing platform|L/5|Expiry|
|12|Bone Wall|Bn/A|B|Breakable barrier|M/12|Flank|
|15|Mana Circulation|V/Psv|B|+10% native mana regen|—|Expenditure|
|15|Bone Lance|Bn/A|B|Piercing projectile|M/4|Sidestep|
|18|Skeletal Counter|O/R|B|Bonus strike after real parry|L/8|Feint|
|20|Bone Reinforcement|O/Psv|B|10% lower guard stamina cost|—|Guard pressure|
|21|Gaster Blaster|G/A|I|Charged aimed beam|M/5|Cover|
|23|Blue Bones|Bn/A|I|Punish voluntary motion|M/8|Stop|
|25|Reflex Dodge|P/R|I|Timed native evade|St/8|Delay|
|25|Shortcut Anchor|P/A|I|One anchor, return within 24 blocks|M/15|Control anchor|
|28|Bone Cage|Bn/A|I|Destructible enclosure|M/12|Break|
|30|Blue Soul|S/A|I|Increased gravity, limited jumping|M/10|Resist|
|32|Endless Endurance|V/Psv|I|+10% stamina regen|—|Pressure|
|35|Soul Impact|S/A|I|Close magical stagger burst|M/7|Spacing|
|35|Bone Prison|Bn/A|I|Brief breakable restraint|H/20|Break|
|38|Soul Restoration|V/A|I|Heal 15% max HP|H/30|Interrupt|
|40|Soul Reinforcement|V/Psv|I|15% shorter control effects|—|Damage|
|41|Soul Grip|S/A|A|Pull one eligible target|M/8|Resist|
|43|Bone Storm|Bn/A|A|Localized projectile rain|H/15|Exit|
|45|Bone Armor|Bn/Tgl|A|15% damage reduction|1%/s|Drain|
|45|Soul Reversal|S/R|A|Timed partial magical redirect|M/15|Melee|
|48|Blaster Formation|G/A|A|Parallel beam lanes|H/12|Gaps|
|50|Spatial Counter|P/R|A|Timed defense relocates beside attacker|M/12|Feint|
|50|Gaster Colossus|G/Tgl|A|Sustained skeletal dragon|X+upkeep/30|Kill/drain|
|52|Bone Wave|Bn/A|A|Advancing ground wave|M/8|Jump|
|55|Bone Vortex|Bn/A|A|Rotating pull field|H/15|Exit|
|55|Soul Crush|S/A|A|Single target compression burst|H/15|Resist|
|58|Adaptive Recovery|V/Psv|A|Regen boost below 35% HP|—/20|Pressure|
|60|Spatial Pursuit|P/A|A|Blink toward marked enemy|M/8|Break sight|
|60|Spatial Exchange|P/A|A|Safe eligible target swap|H/15|Resist|
|61|Blaster Guardian|G/Tgl|E|Intercept eligible projectiles|Upkeep+L/intercept|Melee|
|63|Gravity Reversal|S/A|E|Brief reversed gravity|H/15|Resist|
|65|Phantom Step|P/A|E|Directional evasive blink|M+St/12|Predict|
|65|Blaster Crossfire|G/A|E|Intersecting opposing beams|H/15|Leave crossing|
|68|Orange Bones|Bn/A|E|Punish stationary targets|M/10|Move|
|70|Soul Drain|S/A|E|Damage channel, refund at most half paid cost|H/18|Interrupt|
|70|Soul Levitation|S/Tgl|E|Controlled aerial movement|1%/s|Drain|
|72|Blaster Convergence|G/A|E|Beams converge on lock point|X/20|Evade|
|75|Bone Fortress|Bn/A|E|Temporary defensive enclosure|X/30|Flank|
|75|Blaster Orbit|G/Tgl|E|Commanded rotating beams|Upkeep+M/volley|Predict|
|78|Unbreakable Soul|V/Psv|E|15% stagger resistance|—|Pressure|
|80|Skeletal Reconstruction|V/A|E|Channel 30% HP heal|X/60|Interrupt|
|81|Blastermination|G/A|M|Sequential sweeping beams|X/30|Safe lanes|
|84|Soul Dominion|S/A|M|Area movement/jump suppression|X/30|Exit|
|85|Soul Overdrive|S/Tgl|M|+20% magic damage|2%/s|Disengage|
|87|Skeletal Cataclysm|Bn/A|M|Staged eruption|X/40|Markers|
|90|Last Breath|V/R|M|Eligible lethal survival at 15% HP|H/240|Follow-up|
|93|Autonomous Bone Barrage|Bn/Tgl|M|Paid automatic volleys|L/volley|Cover|
|95|Spatial Prison|P/A|M|Suppress eligible teleportation|X/30|Walk out|
|95|Dimensional Shortcut|P/A|M|Validated discovered travel|X/60|Travel restrictions|
|98|Battle Trance|O/A|M|15% cheaper native weapon stamina, 15s|H/45|Stall|
|100|Autonomous Blaster Legion|G/Tgl|T|Coordinated paid automatic attacks|Upkeep+per attack|Cover|
|100|Absolute Soul Control|S/Psv|T|+20% eligible control effectiveness|—|Resist|
|100|Transcendent Reflex|P/R|T|Upgraded dodge window|St/shared 8|Delay|
|100|Absolute Dominion|P/Au|AU|Bounded spatial/soul field|U/90|Exit|
|100|Immortal Will|V/Psv|T|Last Breath recovers 25%, clears movement debuffs|H/shared 240|Follow-up|
|100|Sans Authority|S/Au|AU|20s judgment state, +25% magic|X/90|Survive|
|100|Final Judgment|G/Au|AU|Telegraphed combined finisher|U/120|Safe zones|

Shared rules: native target protection, boss resistance/diminishing returns, bounded control and projectile count; no movement trap where Blue/Orange overlap; forced displacement does not count as voluntary motion. No infinite dodge/heal/CC loop. No stacking Overdrive/Authority/Battle Trance. Dodge/Last Breath upgrades share earlier cooldowns. Toggle upkeep and autonomous shots charged via native resources; no free action from queued or unloaded sources. Validate loaded collision space and encounter restrictions for every teleport. No replacement stats; balance using native combat scaling. Resolve exact timings, damage, durations, radii, unspecified toggle costs and native modifier caps in the lead balance pass; don't present unverified values as locked.

## 4. Eye of Judgment (user-approved addition)

Immediately available **on awakening at level 1**, cosmetic, no skill point, resource charge or additional roadmap node. Default progression: L1 cast pulses on Bone Barrage/Shortcut; L21 blaster pulses; earned Soul Warden combat glow; learned Soul Overdrive (85) stronger animated trail while active; earned Transcendent mastery permits continuous glow; earned Authority adds a bounded aura. User-selectable always-on, combat-only, cast-only or off from awakening; mastery changes available intensity/style, never forces an unwanted mode. Offer classic cyan/yellow flicker and crimson/black using saved palette, intensity, trail, left/right eye and head-local position. Do not alter skin pixels or leak invisible/spectator/hidden player positions; respect opaque headgear, hair and masks.

The original baseline supplied `SansEyePulse`, `SansPlayerEyeLayer`, `appearance/sans.json` and the classic/crimson/void/divine/frost palettes. The current implementation reuses those components and adds saved Progressive, Cast Only, Combat Only, Always On and Off modes, saved left/right eye selection, and bounded server-to-client state. Progressive enables steady glow with earned Transcendent mastery; steady glow remains continuous across cast pulses. The eye anchor has fixed positions for the two sides. Adjustable offsets, Overdrive trails, Authority aura and the proposed job-stage glow still require implementation. Verify real drawn frames on normal/slim, Epic Fight and supported HD/custom heads; left/right position, blink/occlusion, both presets, remote visibility, saved settings and bounded cleanup. See the family status for executed acceptance evidence. No dependency on a mandatory skin replacement.

## 5. Colossus (revised user-approved mana policy)

Level 50 + Advanced mastery. Skeletal dragon body, Gaster skull and swept-back crests; jaw/beam aligned to actual mouth in every yaw/pitch. One owner-bound summon initially. Proposed summon cost 18% max mana, 30s resummon cooldown; continuous 1% max mana each second **per Colossus, including idle**. No fixed short lifetime. Manual dismiss, death, zero mana, insufficient next upkeep, lost ownership/invalid world cleanup end it. Native regeneration may sustain it.

| Attack/action | Extra owner mana | Proposed recovery |
|---|---:|---:|
|Claw|0|3s|
|Bite|0|5s|
|Tail sweep|0|8s|
|Physical ground slam|0|15s|
|Gaster beam|4% max mana|10s|
|Walk/fly/ride/commands/dismiss|0|Native safe timing|

**Only the beam among these attacks charges extra mana.** Physical attacks are ordinary finite animation-committed melee, not magical ground eruptions disguised as free melee. If a beam is unaffordable, use available physical attacks; if upkeep is unaffordable, dismiss. Reserve upcoming upkeep before atomic beam payment; no shot if payment fails, no double debit on miss/interruption/rejoin. Charge/aim ~1s, line of sight and cover; actual ray and mouth align. Claws/bite use close hurtboxes; tail sweeping arc; slam marked ground area; no terrain destruction, hit spam or friendly fire.

Commands: Follow (safe distance), Guard (owner/location), Attack (valid marked enemy), Hold (no auto attack), Ride (controlled movement, no free attack), Land (safe ground), Dismiss (selected summon). Ground/flight navigation, avoid obstacles and unsafe teleport, safe passenger dismount and ownership/target validation. Collision must not suffocate or block essential exits. Use a global attack recovery plus per-attack cooldowns; prevent overlapping physical hit windows. Owner-mounted and autonomous commands share the same rules.

One at L50, two after earned Transcendent summon challenge, three after a harder multi-summon endurance challenge (hard per-player cap 3 proposed, plus configurable server-wide caps). Independent health, upkeep and beam costs; stagger beams and honor reserve; dismiss newest first if insufficient upkeep. Require per-summon payment and no cost-free extra attacks. Dismiss/resummon cannot heal or reset cooldowns for free; persist appropriate health/recovery or explicit death recovery. Cleanup on logout, death, dimension transition, revocation; no forced chunk loading or orphans. Hostile trial boss uses bounded encounter AI, not owner mana.

## 6. Osteoforge

Follow the existing SANS_OSTEOFORGE document. Bone Spear original WoM Agony; Bone Staff original JinGuBang only with permitted, tested 1.21.1 provider, otherwise original WoM Staff; Bone Eclipse original WoM Moonless. Preserve movement, combos, hitboxes, innates, original cooldowns and focus/charges/Recto/Verso independently. Do not recreate and label animations original. No ordinary melee mana or weapon durability burden; native innate costs remain governed by reviewed integration.

Reuse the existing proposed 22-tick choreography: dominant arm ~90°, ground energy, raise weapon from valid floor, travel into real hand, catch and enable native moveset. Airborne fallback; both hands and normal/slim rigs. Paid initial manifestation, one manifested weapon, free configurable safe form cycle; no switch/dismiss during committed attack/recovery or resetting native state. Respect native decay rules, safe handoff and custody; prevent drop/copy/sale/storage exploits, restore displaced real equipment exactly once on cancel, death, logout and failed handoff. No other Sans abilities disabled by equipping a form; respect native commitment. Existing staff-provider investigation is not implementation proof.

## 7. Job and trial

Awaken Sans; at native Job Change threshold (default 40) complete Trial of Judgment and claim Soul Warden through legitimate native job/quest/Vessel rules. Existing Vessel holders keep their job; no forced conversion or second job. If native support is unavailable, gate job claim explicitly rather than creating parallel job data. Level 100 equivalent + all six Master branches + Transcendent trial qualifies Sovereign of Judgment (same job evolution). Separate native-compatible fragment/attunement/Authority trial and valid evolution yields Absolute Judgment. Only then unlock Absolute Dominion, Sans Authority and Final Judgment as new true Authority benefits. Preserve original earned class/rank/stats/abilities. Verify actual native ownership and evolution support.

Proposed total noncumulative reversible modifiers (HP/mana/stamina/native regeneration/Sans magic): Soul Warden +10/10/10/10/8%; Sovereign +20/20/15/20/15%; Absolute Judgment +30/25/20/25/20%. No refill or cooldown reset on evolution; cap stacked modifiers and verify native hooks. These are tuning proposals.

Original Judgment Hall-inspired dungeon; complete level-40 trial without requiring higher skills:
1. Bones: defeat eight guardians using three accessible bone techniques; marked spikes, gaps, breakable cover.
2. Arsenal: 12 native melee hits, three real defenses, defeat duelist; telegraphed combos and guard breaks.
3. Endurance: survive 90s and defeat three waves, no free refills.
4. Space: activate four separated seals, evade alternating spatial hazards using safe Shortcut.
5. Soul: defeat three empowered guardians with level-40-accessible soul mechanics, interruptible channels and resistance.
6. Hostile Judgment Colossus: 100–70% HP melee/directional beams, 70–35% add waves/cages, below 35% sweeping beams/marked eruptions with recovery. Cover blocks beams, no permanent cheese.

Checkpoint completed chambers, native death consequences, restart unfinished encounter on rejoin with no resource refill; abandonment ends attempt. Persist ownership/objectives, prevent boundary escapes, outside help and unapproved summons; one transactional quest reward; practice replay no repeat job/mastery/unique reward. Native-safe checkpoint/instance behavior must be verified. Transcendent variant requires all six Master branches including weapon transitions and single-summon management; Authority variant harder no-restart chambers and empowered boss. No Authority-only skill needed to earn Authority.

## 8. Handoff acceptance

- Lead audits exact current registration/legacy save migration and native APIs before changes. Document existing ID mapping and reconcile job/Authority naming; report unsupported native behavior.
- Preserve working original casts and verified facing fix. Smooth HD bones/skulls, correct mouth-aligned beams, native gestures, user palette/glow and semantic movement symbols; no cosmetic combat advantage. Keep licenses and dependencies pinned.
- Verify every new progression node, mastery prerequisites (including caps 1/25/50/100/above-100/uncapped and already-above-cap saves), native costs/cooldowns, original equipment and job ownership, legacy IDs/learned skills, UI, summon commands/AI/multiplicity/mana, trial rewards and eye rendering. Specifically test each free physical attack with owner mana trace, paid beam with insufficient/sufficient mana, idle upkeep, simultaneous summons and cleanup/rejoin.
- Do not add NPC Sans bearers or NPC-bearer acceptance work. Validate player and player-owned summons/hostile trial boss. Maintain unrelated existing regressions.
- Record exact source and actual gameplay evidence, compile/native/client tests, performance, save/rejoin/death and dependency checks. Merge, publish and activate in Minecraft Test Studio via release procedure only when accepted. No other family rollout before Sans release acceptance.

This is a design handoff. Proposed values and unresolved native integration points need real evidence; no new gameplay or Test Studio activation is claimed.


## 9. Approved design direction — intelligent Sans combat expansion (2026-12-02)

This addendum records the user's requested expansion of the Sans design. The earlier release requirements, native progression and existing learned IDs remain intact. Numeric values below are design/balance targets, not present runtime behavior. Implement on reviewed successor branches; do not destabilize already-running release or native acceptance work. Existing player-only Sans admission remains the initial release policy. Future configurable NPC growth, stronger NPCs, ranks beyond God and possible NPC family access are explicitly supported by the design, not activated here.

### 9.1 Three additional Gaster Blaster types

Keep the existing Standard skull, model and abilities. Introduce a reusable variant profile (model, jaw animation, muzzle/beam alignment, charge, width, tracking limits, damage, cost, penetration, sound and presentation), not four copies of each registered skill. Use only original or permitted assets; references are inspiration, not licensed game assets. All beams retain real collision, visible charges, native damage/target checks and exposure budgets.

| Variant | Role | Behavior | Progression target |
|---|---|---|---|
| Standard | General purpose | Balanced damage, cost, timing and tracking; existing identity | Existing unlock |
| Phantom | Fast pursuit | Small agile skull, quick charge, low individual damage, blind-spot/pursuit attacks and melee follow-up | Advanced candidate |
| Titan | Heavy artillery | Large reinforced skull, wider long-range beam, partial armor penetration, slower charge and high cost | Master candidate |
| Judgment | Soul pressure | Distinct ivory/black skull, cyan/gold energy, soul-based magical damage, Karmic Retribution integration, partial magical penetration | Earned true Authority |

Exact variant gates, damage and penetration are balance decisions; never let an earlier unlock or mixed formation bypass a later variant's entitlement. Choose variant independently of skill slots, with optional per-skill formation presets, automatic selection restricted to owned variants, and manual override. Support mixed formations (e.g. a fully qualified 24-node wall: 16 Standard, 4 Phantom, 3 Titan, 1 Judgment). Preserve old learned IDs, cooldown ownership, payment, exposure and formation behavior when using the legacy Standard profile. Firing profiles: continuous, sweeping, rapid pulse, charged, delayed, converging, pursuit and manual aim where supported; these are behavior profiles rather than mandatory new hotbar skills.

### 9.2 Gaster Combat Intelligence — automatic execution

Default interaction: the player aims/selects a valid target and casts the chosen ability; blasters execute the formation and individual positioning, aim and firing coordination automatically while the player can move, evade, fight with native Osteoforge, or use other permitted skills. Keep native commitment and brief casting gestures; do not immobilize the caster for an entire formation. Manual aim/positioning and variant choice remain optional.

- Position modes: personal (beside/above owner), blind spot (relative to real target orientation/awareness), surround, aerial, ambush, predictive interception, manual aim, adaptive. Choose valid loaded locations with clear muzzle rays, sufficient collision clearance, dimension/encounter permission and no friendly fire. Re-evaluate after cover, movement, or target changes. Avoid appearance inside solid blocks, arbitrary through-wall beams, instant unseen damage and overlapping placements. Blind-spot attack is not permission to see hidden or unobserved targets; telegraphs and fair reaction windows still apply.
- Shared server-side encounter director: stable target identity and eligibility, last observed position/velocity, current resistance and permitted soul-control state, expected path, beam charge/remaining time, candidate intercept point, shot/formation budget and Condemn priority. Individual skulls may select different targets/angles and fire at different times; no double hit/debit from duplicate events. Reserve finite attack lanes, prevent pointless overkill and avoid infinite resummon or retarget loops.
- Automatically choose Tracking (follow real target position with angular/speed limits), Predictive (aim at reachable future position using observed velocity or committed soul impulse) and Execution (hold a telegraphed lane for an expected intersection). Recalculate while charging; firing lock, sweep speed and tracking behavior follow the actual profile. If a target escapes, resists or terrain blocks an expected trajectory, replan, miss, or safely expire; never teleport an opponent into a beam or guarantee a hit merely because the player cast.
- Adaptive decisions: moving targets favor predictive/Phantom shots; protected targets favor eligible penetration profiles; evasive targets get staggered angles; target cover triggers safe reposition or loss of shot; group threats split the paid allocation. Defenses/counters require their own learned, enabled and paid ability, actual threat/interception and valid reserve. A normal cast never grants autonomous offense or unlimited extra skulls.
- Use a common targeting/event interface for bones, blasters, soul abilities, Colossus and later families. Sans first; no premature cross-family rollout or new external AI dependency. Native server combat remains authoritative; client only presents effects and sends validated commands.

### 9.3 Soul Marionette and Final Judgment

Soul Marionette is an earned soul-branch technique built on existing Soul Grip, Blue Soul, Soul Slam, Gravity Reversal and Soul Crush; preserve those learned casts. Hold or toggle a finite target-bound grip, then issue directional impulses (forward/back/left/right/up/down relative to the caster's selected view) with configurable modifier-layer controls. Proposed W/S/A/D/Space/Shift mapping is only active while explicitly controlling a soul, must not silently consume ordinary movement, dodge, Epic Fight or other existing hotbar inputs. Permit alternate binds, immediate release and normal player movement outside that layer. No hardcoded unreviewed key conflicts.

Publish actual committed impulses and collision-bounded projected trajectory to Gaster Combat Intelligence. Tracking handles a held soul; Predictive estimates interception after a throw; Execution holds a prepared lane for the throw. The player can cast paid bone/blaster abilities while holding an eligible soul, with native commitment, upkeep, strength-versus-resistance, diminishing returns, break-free and encounter rules. Forced motion is not voluntary movement for blue/orange bones. Large or stronger enemies may resist displacement entirely; no clipping through blocks or forced chunk loading. Clean up on release, expiry, death, unload, dimension change, disconnect or invalid target. This is real interactive movement and hit detection, not particles around a frozen mob.

Final Judgment (existing true-Authority target in section 3) becomes the cinematic single-target finisher: soul seizure, sequential six-direction gravity onslaught with bone attacks, coordinated blaster execution, then aerial/converging finishing beam. Initial tuning target 12–15 seconds, 30% native maximum mana, 120-second base cooldown; actual native receipts and eligible damage scaling required. Use resistance-aware alternatives, charge telegraphs, escape/recovery windows and collision-safe impulses. Interrupt/cancel with valid cleanup; no immunity to a stronger opponent, free attacks, repeated permanent stun or unconditional kill.

Earlier brainstorming candidates such as Gravity Ricochet, Karmic Reckoning, Gaster Relay, Bone Labyrinth, Soul Fracture, Soul Singularity, Shortcut Execution, Judgment Pursuit, Bad Time, Gaster Apocalypse, Last Corridor and Soul Cataclysm may be realized as mastery combos/presets or deferred backlog, not additional mandatory standalone registrations. Prefer composing existing systems (especially the chosen six below) over overlapping skills.

### 9.4 Six selected advanced techniques

The user narrowed the proposed divine additions to these six; prioritize their meaningful interactions over adding unrelated time/reality powers.

| Technique | Proposed gate | Behavior and counterplay |
|---|---|---|
| Soul Shatter | Earned Master soul mastery | Valid soul attacks gradually apply a bounded, expiring resistance debuff. Strong opponents may become more susceptible, never guaranteed vulnerable; recovery, cleansing and opposing strength matter. No permanent stat loss or infinite stacking. |
| Causality Lock | Transcendent | Mark a hostile's valid location; a later paid/qualified recall returns them if permitted, creating combo timing. Spatial anchor, not world-time rewind. Validate resistance, dimension, safe collision, age and distance; failed anchor cannot bypass protections. |
| Infinite Corridor | True Authority | Temporary linked spatial apertures route eligible projectiles, paid own beams and permitted movement. Portal-aware blaster aiming uses validated entrance/exit paths, finite hop budget, obstruction/collision checks, native damage ownership and encounter boundaries. No arbitrary wall penetration, permanent loops, duplication or unauthorized travel. |
| Gaster Constellation | Transcendent | Long-lived autonomous aerial formation; paid acquisition and finite upkeep/volleys, independently tracks and bombards hostile targets in an active radius. Cover, range, resource exhaustion and opposing defenses remain valid. |
| Gaster Armageddon | Future God-class qualification | Large adaptive mixed legion, coordinated across heights and target groups; integrates souls, bones, spatial routing and Colossus. Native cost, bounded active node budget, reserve, telegraphs, target prioritization, staged deployment and graceful degradation. Not an unconditional map-wide attack. |
| Condemn | True Authority | Visible target-bound Judgment Mark, prioritizing a valid enemy in active/authorized blasters, bones and Colossus. Configurable priority/retarget; mark expiry, death, loss of permission or detection clears it. Not free summons, an omniscient locator or an unconditional damage multiplier. |

Example composition: Condemn -> Constellation -> Soul Shatter -> Soul Marionette + Causality Lock -> Armageddon -> Final Judgment. Infinite Corridor can relay eligible paid beams in the same system. Each part must be independently usable and counterable; no forced sequence or requirement to hold all six on the hotbar.

### 9.5 Autonomy controls and future divine progression

Expose a saved Sans combat settings interface; automatic positioning/aim and soul coordination are defaults for active offensive casts. Independent offense, defensive blasters, automatic bones, dodging, emergency teleport, regeneration and Colossus cooperation each have user-selectable permission and their own existing/proposed learned ability, finite cost, cooldown and real trigger. Modes Defensive / Balanced / Aggressive / Dominion express priority and willingness to initiate; they never unlock abilities, change faction permissions or bypass native costs. Include configurable minimum mana reserve (initial proposal 20%, UI range 0–90%), target/mark rules and dismiss/pause/manual override. Aggressive modes require actual valid hostile targets; no attacks on civilians, neutral entities or allies. Preserve movement and manual weapon control; player decisions remain meaningful.

Reuse/extend existing Reflex Dodge, Emergency Shortcut, Autonomous Bone Barrage, Autonomous Blaster Legion, Absolute Soul Control, recovery, Colossus and Authority rather than duplicate passives. Divine Reflex, Gaster Sovereignty, Skeletal Sovereignty, Spatial Instinct, Soul Awareness, Judgment Perception, Soul Preservation, Divine Counter, Colossus Sovereignty and Absolute Resistance are concept names for possible qualified upgrades/behaviors, not independently approved new nodes. Keep the initial Absolute Judgment job evolution and earned Authority intact. A possible future God of Judgment ascension (and any higher ranks) requires a separate native-compatible qualification design, not automatic level or rank renaming. Do not include proposed temporal suspension/rewind, broad reality alteration, other Divine Edicts, Untouchable or Throne of Judgment as mandatory work: the user preferred a narrower six-technique expansion.

Do not assume God is the final world rank or that Sans is guaranteed invincible against a lower rank. Use native stats, actual soul strength/resistance, opposing Authority, perception versus speed, penetration versus defense, resource economy and intelligence. Allow future NPCs to grow beyond today's limits via configurable world progression; initial player-only Sans rule remains until explicit NPC access policy is changed. No permanent immunity based solely on display rank. No artificial universal level ceiling; mastery, rank and earned Authority gates stay independent. Stronger enemies can resist, dodge, adapt, disrupt and overwhelm even a God-class character.

### 9.6 Attack distance progression and remote summoning

Baseline values observed in the Sans ability catalog: Standard beam 24 blocks, most multi-blaster beams 32, most bone fields 16, Soul Grip/Crush 14, Blue Soul/Soul Slam/Gravity Reversal 16, Soul Impact radius 6 and Judgment Domain radius 8. Colossus extension range 48 is not proof of its actual beam range. Preserve the current baseline until approved runtime migration and native tests.

Separate distance dimensions: (1) targeting/acquisition distance from owner, (2) summon placement distance from owner, (3) actual beam length from muzzle, (4) sustained formation/activity radius, (5) valid soul link/anchor distance, (6) local area radius. Do not accidentally apply a targeting range to damage radius or multiply these dimensions into uncontrolled global range.

| Progression | Proposed general blaster targeting range (blocks) |
|---|---:|
| Awakening | 24 |
| Beginner | 32 |
| Intermediate | 48 |
| Advanced | 64 |
| Expert | 96 |
| Master | 128 |
| Transcendent | 192 |
| True Authority | 256 |
| God class | 512 |

The early 24/32 progression references range eligibility, not a new Gaster Blaster unlock before its existing prerequisites. Later scaling is based on earned mastery, perception/Authority and native progression rather than level alone. These are milestone targets and not permanent caps; post-God growth is supported through reviewed higher ranks/curves and configurable world policy.

| Technique | Proposed God-class distance (blocks) | Dimension |
|---|---:|---|
| Soul Marionette | 128 | Owner-to-target/control link |
| Soul Shatter | 128 | Acquisition |
| Causality Lock | 256 | Acquisition/valid recall link; bound actual displacement independently |
| Condemn | 512 | Acquisition/mark link |
| Phantom Blaster | 256 | Variant maximum targeting/beam design target, independently validated |
| Standard Blaster | 512 | Variant maximum targeting/beam design target, independently validated |
| Judgment Blaster | 768 | Variant maximum targeting/beam design target, independently validated |
| Titan Blaster | 1,024 | Variant maximum targeting/beam design target, independently validated |
| Gaster Constellation | 512 | Formation activity radius |
| Gaster Armageddon | 512 | Formation activity radius |

Variant-specific distances override the generic progression milestone only when learned and qualified; no unearned access. Exact summon radius, real beam maximum, local damage radius, costs and interpolation between milestones require separate reviewed configuration and evidence. Prefer target-relative placement instead of a 500-block beam when appropriate: e.g. acquire a valid target 500 blocks away and summon an eligible variant 10 blocks behind them in a loaded safe space. A Phantom with a 256-block acquisition limit cannot perform that 500-block example unless later progression explicitly expands that limit or a separately qualified shared targeting technique allows it.

Server performance and fairness: acquire only valid observed or explicitly authorized marked targets in the same allowed dimension/encounter; no automatic attacks into unexplored/unloaded chunks or across protected boundaries. Never bulk force-load a 512-block radius. Respect actual loaded/ticking chunks, visibility rules, world border, collision and ray clipping; gracefully defer or reject remote casts outside active simulation with an explicit result and native payment semantics. Use spatial indexing, bounded candidate and per-tick ray/AI budgets, scheduled updates, deterministic cleanup and client tracking/LOD; do not represent long beams with per-block particles. Technical resource budgets remain finite even when character progression is uncapped; greater progression can scale qualified power and efficiency without unbounded active entities or scan work. Larger-range simulated combat, if later desired, needs a separately reviewed server-side encounter model; no damage or loot claims against unloaded targets here.

### 9.7 Enemy reaction and validation

Enemy AI must not simply wait to be hit. Use readable attack cues and actual movement/defense capabilities; mindless mobs may charge, armored ones may tank, agile/intelligent mobs can dodge, experienced Hunters can flank/interrupt, bosses can adapt. Reaction time, stamina, perception, resistance and cooldowns determine outcomes; no reading player inputs, perfect dodges or free invulnerability. Use actual beam charge lanes and bone markers for limited hazard avoidance. Higher intelligence may remember bounded recent patterns; predictability and cover still work both ways. A shared AI hazard interface is intended for future families, with Sans validated first. Verify the existing movement allowance versus deliberate beam evasion; do not claim the latter is already present.

Additional acceptance for the expansion: (a) every owned variant and mixed formation uses correct models, jaw/muzzle geometry, telegraphs and real native damage; (b) automatic blind-spot/predictive placement and fallback in moving, dodging, occluded and multiple-target encounters; (c) interactive six-direction soul control, manual release, resistance, trajectory interception, loss of target and paid coordinated Final Judgment; (d) all six chosen techniques and their interactions, native qualification and counterplay; (e) settings persistence, permissions, reserve, native payment/cooldowns, no friendly attacks and finite cleanup; (f) distance boundaries at each milestone/variant, target vs muzzle distance, unloaded targets, chunk transitions, portals, range changes, reconnect/death and high-level saves; (g) measured dedicated-server and rendered-client performance across many simultaneous summons and mixed formations; (h) actual enemy evasion, stronger opponent resistance and future-rank compatibility without enabling new NPC Sans bearers. Maintain all pre-existing release evidence and regression requirements. Record exact tested commits; no runtime completion or release claim from this documentation-only change.
