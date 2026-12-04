# Sans ability identity and progression mapping

> **Sans V2:** Native IDs below remain compatibility technique identities. The player interface now groups retained techniques into ten powers through `SansV2Powers`; Colossus, Soul Drain and standalone Causality Lock are retired. See [V2 mapping and migration](SANS_V2_GAMEPLAY.md). Historical V1 counts and acquisition requirements below do not override V2.

**Design decision record; no runtime registration, migration, balance, or release claim.**

For the implementation's player controls and current qualification boundaries,
see [Playing Sans](SANS_PLAYABLE_GUIDE.md). The tables below preserve the original
identity and progression decisions.

This document reconciles the original 64-node roadmap, the approved intelligent-combat expansion, and the verified 47-entry development catalogue. Stable native cast identities are preserved; mastery improvements, reactions, saved settings, commands and visual variants are counted separately.

## 1. Counts and catalogue budget

| Category | Count | Meaning |
|---|---:|---|
| Existing registered roots |47|46 non-Authority cast/stance entries plus legacy `sans_authority` at source `9b388e941da5fee1bba0f74e43ecdd77ec2eda63`|
| New roots from original roadmap |17|Includes one Osteoforge root; its 3 forms are not 3 registrations|
| New roots from approved expansion |5|Soul Marionette, Causality Lock, Infinite Corridor, Gaster Constellation, Gaster Armageddon|
| **Complete design root inventory** |**69**|Existing 47 plus 22 planned roots; not 69 equipped hotbar buttons|
| Expansion nodes without cast roots |2|Soul Shatter is an earned on-hit modifier; Condemn is an Authority targeting command/mark|

The runtime parser currently caps each family at 64 roots. The complete approved design therefore needs a **reviewed Sans-only catalogue budget of 96**, with other-family limits, total-catalog limits, active constructs, concurrent sources, damage budgets and AI work budgets unchanged. 96 is an implementation storage bound with 27 spare entries, not a claim of 27 further designed skills. Do not raise a runtime limit in a documentation-only change, and do not hide the mismatch by dropping approved mechanics or folding distinct casts into arbitrary umbrella skills. Until the parser and all generated/native UI contracts support the reviewed budget, planned excess roots remain unregistered.

The 69 count reserves God-class Armageddon's identity; it remains unavailable until its separate native qualification is implemented. The initial player-only policy remains. This count does not grant future NPC Sans access or other divine brainstorming powers.

## 2. Existing 47 roots — preserve IDs, learned state and native semantics

All IDs in this table are in the `huntersgates` namespace. Mana words are **native pricing bands**, not exact percentages. The level floor is what current source admission adds; 1 means no additional level threshold, not free ownership. `A` means awakening availability; `L` means legitimate existing legacy ownership remains honored alongside effective mastery. Ten added ordinary techniques and Colossus require earned mastery and their explicit level; legacy Authority retains its native System/level 100 rule.

| Stable ID | Canonical name | Current level floor | Current gate | Native band | CD seconds |
|---|---|---:|---|---|---:|
| `bone_barrage` | Bone Barrage | 1 | A — awakening | LOW | 3 |
| `shortcut` | Hunter Shortcut | 1 | A — awakening | LOW | 5 |
| `gaster_blaster` | Gaster Blaster | 1 | A — awakening | HIGH | 12 |
| `sans_authority` | Hunter Sans Authority | 100 | Native System | APEX | 30 |
| `sans_blaster_wall` | Blaster Wall | 1 | master / L | APEX | 14 |
| `sans_twin_blasters` | Hunter Twin Blasters | 1 | intermediate / L | LOW | 5 |
| `sans_quad_blasters` | Hunter Quad Blasters | 1 | intermediate / L | MEDIUM | 6.5 |
| `sans_crossfire` | Hunter Crossfire | 1 | advanced / L | MEDIUM | 7 |
| `sans_blaster_barrage` | Hunter Blaster Barrage | 1 | advanced / L | HIGH | 10 |
| `sans_tracking_blasters` | Hunter Tracking Blasters | 1 | advanced / L | HIGH | 9 |
| `sans_blaster_shield` | Hunter Blaster Shield | 1 | advanced / L | HIGH | 11 |
| `sans_counter_blaster` | Hunter Counter Blaster | 1 | advanced / L | MEDIUM | 9 |
| `sans_orbital_blasters` | Hunter Orbital Blasters | 1 | expert / L | HIGH | 12 |
| `sans_blaster_formation` | Hunter Blaster Formation | 1 | expert / L | APEX | 14 |
| `sans_concentrated_judgment` | Hunter Concentrated Judgment | 1 | expert / L | APEX | 13 |
| `sans_blaster_dome` | Hunter Blaster Dome | 1 | master / L | APEX | 16 |
| `sans_blaster_tunnel` | Hunter Blaster Tunnel | 1 | master / L | APEX | 17 |
| `sans_judgment_rain` | Hunter Judgment Rain | 1 | transcendent / L | APEX | 22 |
| `sans_bone_spikes` | Hunter Bone Spikes | 1 | intermediate / L | LOW | 5.5 |
| `sans_bone_wall` | Hunter Bone Wall | 1 | advanced / L | HIGH | 10 |
| `sans_bone_prison` | Hunter Bone Prison | 1 | advanced / L | HIGH | 11 |
| `sans_bone_wave` | Hunter Bone Wave | 1 | advanced / L | MEDIUM | 8 |
| `sans_bone_armor` | Hunter Bone Armor | 1 | intermediate / L | MEDIUM | 10 |
| `sans_blue_bones` | Hunter Blue Bones | 1 | advanced / L | HIGH | 11 |
| `sans_bone_storm` | Hunter Bone Storm | 1 | master / L | APEX | 15 |
| `sans_autonomous_bone_manipulation` | Hunter Autonomous Bone Manipulation | 1 | master / L | APEX | 14 |
| `sans_blue_soul` | Hunter Blue Soul | 1 | advanced / L | MEDIUM | 8 |
| `sans_soul_slam` | Hunter Soul Slam | 1 | advanced / L | HIGH | 9 |
| `sans_gravity_reversal` | Hunter Gravity Reversal | 1 | expert / L | HIGH | 11 |
| `sans_soul_immobilization` | Hunter Soul Immobilization | 1 | expert / L | HIGH | 10 |
| `sans_chain_shortcut` | Hunter Chain Shortcut | 1 | expert / L | HIGH | 11 |
| `sans_emergency_shortcut` | Hunter Emergency Shortcut | 1 | expert / L | HIGH | 15 |
| `sans_instinctive_dodge` | Hunter Instinctive Dodge | 1 | expert / L | HIGH | 11 |
| `sans_karmic_retribution` | Hunter Karmic Retribution | 1 | expert / L | HIGH | 13 |
| `sans_judgment_domain` | Hunter Judgment Domain | 1 | master / L | APEX | 18 |
| `sans_absolute_judgment` | Hunter Absolute Judgment | 1 | transcendent / L | APEX | 40 |
| `sans_gaster_colossus` | Hunter Gaster Colossus | 50 | advanced — earned | NOMINAL | 30 |
| `sans_bone_lance` | Hunter Bone Lance | 15 | beginner — earned | MEDIUM | 4 |
| `sans_soul_impact` | Hunter Soul Impact | 35 | intermediate — earned | MEDIUM | 7 |
| `sans_soul_restoration` | Hunter Soul Restoration | 38 | intermediate — earned | HIGH | 30 |
| `sans_soul_grip` | Hunter Soul Grip | 41 | advanced — earned | MEDIUM | 8 |
| `sans_bone_vortex` | Hunter Bone Vortex | 55 | advanced — earned | HIGH | 15 |
| `sans_soul_crush` | Hunter Soul Crush | 55 | advanced — earned | HIGH | 15 |
| `sans_skeletal_cataclysm` | Hunter Skeletal Cataclysm | 87 | master — earned | APEX | 40 |
| `sans_skeletal_reconstruction` | Hunter Skeletal Reconstruction | 80 | expert — earned | APEX | 60 |
| `sans_soul_dominion` | Hunter Soul Dominion | 84 | master — earned | APEX | 30 |
| `sans_blastermination` | Hunter Blastermination | 81 | master — earned | APEX | 30 |

**Starter correction:** Bone Barrage, Hunter Shortcut and Gaster Blaster remain available at awakening. The old roadmap's level 21 Gaster entry must never re-lock Gaster or erase earlier entitlement. Existing skills are not retroactively given the roadmap's different level or mastery gates; later optional improvements have separate entitlements.

**Authority distinction:** `sans_absolute_judgment` is the existing paid Transcendent coordinated stance. The job evolution called Absolute Judgment and true Authority are separate qualifications. Existing `sans_authority` is a legacy cast; new true-Authority benefits require the new qualification and cannot be inferred from this old ID alone.

## 3. Twenty-two planned roots

These stable IDs are proposed design identities, not claims that they are registered on the consolidated source. Preserve any already-reviewed successor branch using these exact identities rather than creating duplicates. All ordinary gates require the assigned Sans family, relevant earned mastery and native ownership. Authority gates additionally require the authored native job/evolution, fragment/attunement and separate trial. No ordinary branch skill requires the Sans job merely to keep using it.

| Proposed stable ID | Technique | Gate | Branch | Identity boundary |
|---|---|---|---|---|
| `sans_osteoforge` | Osteoforge | 5 / Beginner | Osteoforge | One paid manifestation; three native weapon forms; form selection is a command, not three roots. |
| `sans_bone_platform` | Bone Platform | 10 / Beginner | Bone | Temporary physical support; own collision-safe placement and expiry. |
| `sans_shortcut_anchor` | Shortcut Anchor | 25 / Intermediate | Spatial | Owner anchor and return share one source and cooldown; no second return skill. |
| `sans_bone_cage` | Bone Cage | 28 / Intermediate | Bone | Destructible enclosure; keep legacy Bone Prison's restraint distinct. |
| `sans_spatial_pursuit` | Spatial Pursuit | 60 / Advanced | Spatial | Approach an observed hostile without teleporting through cover. |
| `sans_spatial_exchange` | Spatial Exchange | 60 / Advanced | Spatial | Opposed, collision-safe swap; separate from ordinary Shortcut. |
| `sans_phantom_step` | Phantom Step | 65 / Expert | Spatial | Manual evasive blink with its own mana/stamina payment and recovery. |
| `sans_orange_bones` | Orange Bones | 68 / Expert | Bone | Stationary-target pressure; incompatible simultaneous Blue/Orange trap disallowed. |
| `sans_soul_drain` | Soul Drain | 70 / Expert | Soul | Interruptible damage channel; capped paid-cost refund, never a profitable loop. |
| `sans_soul_levitation` | Soul Levitation | 70 / Expert | Soul | Paid sustained aerial movement. |
| `sans_bone_fortress` | Bone Fortress | 75 / Expert | Bone | Larger temporary defensive enclosure; keep Bone Wall and Bone Cage independently available. |
| `sans_soul_overdrive` | Soul Overdrive | 85 / Master | Soul | Paid sustained enhancement; incompatible modifier groups do not stack. |
| `sans_spatial_prison` | Spatial Prison | 95 / Master | Spatial | Local suppression of eligible teleportation; walking escape remains. |
| `sans_dimensional_shortcut` | Dimensional Shortcut | 95 / Master | Spatial | Validated discovered travel; destination and encounter permissions remain authoritative. |
| `sans_battle_trance` | Battle Trance | 98 / Master | Osteoforge | Finite native weapon stamina-efficiency window; no combo/resource reset. |
| `sans_absolute_dominion` | Absolute Dominion | 100-equivalent + earned true Authority | Authority | Bounded spatial/soul field, distinct from ordinary Judgment Domain and Soul Dominion. |
| `sans_final_judgment` | Final Judgment | 100-equivalent + earned true Authority | Authority | Paid staged single-target finisher; no unconditional kill or permanent control. |
| `sans_soul_marionette` | Soul Marionette | 70 / Expert + learned Soul Grip, Blue Soul, Soul Slam, Soul Crush and Gravity Reversal | Soul | Independent controlled soul link with six-direction impulses; existing soul casts remain separately usable. |
| `sans_causality_lock` | Causality Lock | 100-equivalent + new Transcendent qualification | Spatial | Qualified hostile spatial anchor/recall, not time rewind. |
| `sans_infinite_corridor` | Infinite Corridor | 100-equivalent + earned true Authority | Authority | Finite paid linked apertures with bounded path/hop budgets. |
| `sans_gaster_constellation` | Gaster Constellation | 100-equivalent + new Transcendent qualification | Blaster / Colossus | Independent sustained aerial deployment; does not replace Absolute Judgment or autonomous Legion profile. |
| `sans_gaster_armageddon` | Gaster Armageddon | Future native God-class qualification + Ascension completion + earned true Authority and Transcendent mastery | Blaster / Colossus | Reserved independent adaptive combined deployment. Remains unavailable until the future native qualification exists; no display-rank or level-only grant. |

**New Transcendent qualification** means the effective level-100 threshold, existing earned Transcendent mastery, all six Master certificates and the Transcendent combat trial. It is independent of Soul Warden job ownership and never revokes already-earned legacy Transcendent skills or summon slots. Full numerical behavior is defined in [the complete design](SANS_FINAL_DESIGN.md).

All level numbers are uncompressed design levels; apply the approved native-compatible cap mapping only to new gates. Existing learned skills, saved stats, native jobs and cooldowns are preserved. No level-based gate alone grants Transcendence, Authority, God-class status, or a new weapon-provider entitlement.

## 4. Original 64 roadmap rows — exact disposition

E=existing root preserved; A=descriptive alias of an existing mechanic, with no canonical rename; N=new root; P=earned modifier; R=event-driven reaction; U=separately entitled profile or upgrade. Non-root keys below are proposed design keys, not additional native skills or a parallel resource/progression system. Original row levels are retained as reference so the mapping can be audited; the disposition states when they must not become new gates.

| Roadmap row | Original target level | Roadmap name | Disposition | Root or design key | Final interpretation |
|---:|---:|---|---|---|---|
|1|1|Bone Barrage|E|`bone_barrage`|Preserve awakening access and the current LOW / 3s cast; level 1 remains.|
|2|1|Hunter Shortcut|E|`shortcut`|Preserve awakening access and current LOW / 5s, 6-block baseline.|
|3|1|Soul Regeneration|P|`soul_regeneration`|Awakening modifier; native health regeneration only.|
|4|5|Osteoforge|N|`sans_osteoforge`|Level 5 / Beginner; forms are owner-bound commands within this root.|
|5|8|Bone Eruption|A|`sans_bone_spikes`|Bone Eruption is descriptive alias for the same marked spike mechanic. Preserve Bone Spikes ID/name and existing Intermediate entitlement; no retroactive level 8 gate or early grant.|
|6|10|Karmic Retribution|E+P|`sans_karmic_retribution`|Preserve the paid Expert finite cast. The separately earned 80/Master refinement requires the original cast and gives +10% eligible Karmic damage only during its actual paid finite lease; the roadmap's passive/level 10 wording does not grant or replace the cast.|
|7|10|Bone Platform|N|`sans_bone_platform`|Level 10 / Beginner; distinct support construct.|
|8|12|Bone Wall|E|`sans_bone_wall`|Retain Advanced/legacy entitlement and working cost/cooldown; level 12/Beginner in the old table does not regate it.|
|9|15|Mana Circulation|P|`mana_circulation`|Level 15 / Beginner native regeneration modifier.|
|10|15|Bone Lance|E|`sans_bone_lance`|Current level15 / Beginner addition is already registered.|
|11|18|Skeletal Counter|R|`osteoforge.skeletal_counter`|Level 18 / Beginner earned response after a real native parry; explicit permission, debit and recovery. No extra cast root or fabricated parry.|
|12|20|Bone Reinforcement|P|`bone_reinforcement`|Level 20 / Beginner native guard-stamina modifier.|
|13|21|Gaster Blaster|E|`gaster_blaster`|Preserve awakening access. Level 21 is not a new unlock gate. Current HIGH / 12s and 24-block baseline remain until an explicit reviewed balance migration.|
|14|23|Blue Bones|E|`sans_blue_bones`|Retain Advanced/legacy entitlement; the old level 23/Intermediate line does not grant it early.|
|15|25|Reflex Dodge|U/R|`sans_instinctive_dodge::reflex`|Separate optional manual reaction entitlement at 25 / Intermediate; does not unlock the legacy Expert automatic-stance profile. Native profile-aware admission required before enabling.|
|16|25|Shortcut Anchor|N|`sans_shortcut_anchor`|Level 25 / Intermediate.|
|17|28|Bone Cage|N|`sans_bone_cage`|Level 28 / Intermediate; distinct from legacy Bone Prison.|
|18|30|Blue Soul|E|`sans_blue_soul`|Keep Advanced/legacy entitlement and finite gravity lease; old level 30/Intermediate proposal does not regate.|
|19|32|Endless Endurance|P|`endless_endurance`|Level 32 / Intermediate native stamina-regeneration modifier.|
|20|35|Soul Impact|E|`sans_soul_impact`|Current level35 / Intermediate.|
|21|35|Bone Prison|E|`sans_bone_prison`|Keep Advanced/legacy entitlement and restraint behavior; new Cage cannot overwrite it.|
|22|38|Soul Restoration|E|`sans_soul_restoration`|Current level38 / Intermediate.|
|23|40|Soul Reinforcement|P|`soul_reinforcement`|Level 40 / Intermediate, bounded shortening of eligible incoming control.|
|24|41|Soul Grip|E|`sans_soul_grip`|Current level41 / Advanced.|
|25|43|Bone Storm|E|`sans_bone_storm`|Keep Master/legacy entitlement and existing finite storm; old level 43/Advanced line cannot lower gate.|
|26|45|Bone Armor|U|`sans_bone_armor::sustained`|Level 45 / Advanced separately earned sustained profile. Original Intermediate finite protective bone profile, learned state and cost/cooldown remain intact.|
|27|45|Soul Reversal|R|`soul_reversal`|Level 45 / Advanced response to an eligible native magical threat; explicit activation window/permission, real payment, bounded redirect and recovery; no new root.|
|28|48|Blaster Formation|E|`sans_blaster_formation`|Keep Expert/legacy entitlement and existing parallel formation; old level 48/Advanced line does not lower gate.|
|29|50|Spatial Counter|R|`spatial_counter`|Level 50 / Advanced native defensive response, alternate to conflicting movement reactions; payment, safe destination and recovery required.|
|30|50|Gaster Colossus|E|`sans_gaster_colossus`|Current level50 / Advanced. Saved summon slots and commands do not add roots.|
|31|52|Bone Wave|E|`sans_bone_wave`|Preserve Advanced/legacy access; level 52 does not remove existing ownership.|
|32|55|Bone Vortex|E|`sans_bone_vortex`|Current level55 / Advanced.|
|33|55|Soul Crush|E|`sans_soul_crush`|Current level55 / Advanced.|
|34|58|Adaptive Recovery|P|`adaptive_recovery`|Level 58 / Advanced conditional native regeneration modifier with internal recovery.|
|35|60|Spatial Pursuit|N|`sans_spatial_pursuit`|Level 60 / Advanced.|
|36|60|Spatial Exchange|N|`sans_spatial_exchange`|Level 60 / Advanced.|
|37|61|Blaster Guardian|U|`sans_blaster_shield::guardian`|Level 61 / Expert separately earned sustained interception profile. Preserve finite Advanced Blaster Shield and its current payment/cooldown.|
|38|63|Gravity Reversal|E|`sans_gravity_reversal`|Preserve Expert/legacy entitlement and bounded vertical impulse; level 63 does not remove existing ownership.|
|39|65|Phantom Step|N|`sans_phantom_step`|Level 65 / Expert; distinct from Reflex/Instinctive automatic defense.|
|40|65|Blaster Crossfire|A|`sans_crossfire`|Blaster Crossfire is descriptive name for existing Crossfire; keep its ID, canonical name and Advanced/legacy entitlement.|
|41|68|Orange Bones|N|`sans_orange_bones`|Level 68 / Expert.|
|42|70|Soul Drain|N|`sans_soul_drain`|Level 70 / Expert.|
|43|70|Soul Levitation|N|`sans_soul_levitation`|Level 70 / Expert.|
|44|72|Blaster Convergence|A|`sans_concentrated_judgment`|Blaster Convergence is descriptive alias for existing converging Concentrated Judgment; preserve Expert/legacy access and canonical ID/name.|
|45|75|Bone Fortress|N|`sans_bone_fortress`|Level 75 / Expert; distinct defensive geometry, not a rename of Bone Wall.|
|46|75|Blaster Orbit|U|`sans_orbital_blasters::orbit`|Level 75 / Expert separately earned sustained commanded profile. Keep original finite Orbital Blasters profile and existing cost/cooldown.|
|47|78|Unbreakable Soul|P|`unbreakable_soul`|Level 78 / Expert, bounded native stagger-resistance modifier.|
|48|80|Skeletal Reconstruction|E|`sans_skeletal_reconstruction`|Current level 80 / Expert.|
|49|81|Blastermination|E|`sans_blastermination`|Current level 81 / Master.|
|50|84|Soul Dominion|E|`sans_soul_dominion`|Current level 84 / Master.|
|51|85|Soul Overdrive|N|`sans_soul_overdrive`|Level 85 / Master.|
|52|87|Skeletal Cataclysm|E|`sans_skeletal_cataclysm`|Current level 87 / Master.|
|53|90|Last Breath|R|`last_breath`|Level 90 / Master eligible lethal-hit response, paid on real success; explicit opt-in policy and long shared recovery. No extra cast root.|
|54|93|Autonomous Bone Barrage|U|`sans_autonomous_bone_manipulation::barrage`|Level 93 / Master sustained paid-volley refinement. Preserve legacy finite manually activated autonomous field and canonical ID/name.|
|55|95|Spatial Prison|N|`sans_spatial_prison`|Level 95 / Master.|
|56|95|Dimensional Shortcut|N|`sans_dimensional_shortcut`|Level 95 / Master.|
|57|98|Battle Trance|N|`sans_battle_trance`|Level 98 / Master.|
|58|100|Autonomous Blaster Legion|U|`sans_absolute_judgment::legion`|New Transcendent qualification for the offensive autonomous profile. Preserve original combined finite Absolute Judgment stance, controls and canonical ID; share source/allocation limits and do not duplicate its squad.|
|59|100|Absolute Soul Control|P|`absolute_soul_control`|New Transcendent qualification for this modifier, never unconditional resistance bypass.|
|60|100|Transcendent Reflex|U/R|`sans_instinctive_dodge::transcendent_reflex`|New Transcendent qualification for this upgrade of the explicitly owned Reflex reaction profile. Shares its native defensive recovery; no second dodge charge/cooldown reset.|
|61|100|Absolute Dominion|N|`sans_absolute_dominion`|Separate earned true Authority root.|
|62|100|Immortal Will|U/R|`last_breath::immortal_will`|New Transcendent qualification for this improvement of Last Breath. Same trigger, payment owner and 240s recovery; not an additional resurrection.|
|63|100|Sans Authority|U|`sans_authority::true_authority`|Keep native System + level 100 legacy profile and legitimate earned behavior. New job/trial/attunement qualification grants only the new true-Authority profile; no automatic grandfathering.|
|64|100|Final Judgment|N|`sans_final_judgment`|Separate true-Authority root, as expanded into the staged cinematic finisher.|

## 5. Approved seven-node expansion

| Approved node | Classification | Identity | Gate | Independent use |
|---|---|---|---|---|
| Soul Marionette | New root | `sans_soul_marionette` |70/Expert and relevant earned soul casts|Start/release an owned soul link; directional controls are commands inside that paid link. No requirement for Constellation or Final Judgment.|
| Soul Shatter | Earned modifier | `modifier:sans_soul_shatter` |84 + ordinary earned Master + Soul Master certificate|Eligible already-paid soul hits build bounded, expiring resistance pressure. Its certificate uses earlier soul abilities and does not require Shatter. No free extra hit, unconditional boss vulnerability, independent damage pulse or additional hotbar cast.|
| Causality Lock | New root | `sans_causality_lock` |New Transcendent qualification|Place and invoke a qualified spatial anchor with native payment/recovery; works without Marionette.|
| Infinite Corridor | New root | `sans_infinite_corridor` |Earned true Authority|Open finite linked apertures; eligible travel/projectile routing works without Armageddon. Paid own beams preserve original ownership and exposure.|
| Gaster Constellation | New root | `sans_gaster_constellation` |New Transcendent qualification|Deploy paid long-lived aerial formation independently; it does not replace the existing tactical Absolute Judgment stance.|
| Gaster Armageddon | Reserved new root | `sans_gaster_armageddon` |Future native God-class qualification and Ascension completion plus earned true Authority / Transcendent|Separate combined deployment. Requires only learned permitted components; no forced prerequisite hotbar sequence. Future qualification is not yet claimed implemented.|
| Condemn | Authority command/mark | `command:sans_condemn` |Earned true Authority|Mark/clear a valid observed target for already-enabled, owned, paid attacks; no forced sequence, extra summon or unconditional multiplier. Free command; 2s reassignment interval and 15s expiry; no native damage effect.|

Condemn is deliberately a targeting command, not a zero-cost damage skill. If later design adds direct damage, a stat debuff, an autonomous attack or independently paid spell effect, promote it to a distinct native root and revise the total rather than smuggling an effect into a command. Soul Shatter is an on-hit mastery modifier; if a manually activated debuff is desired, it likewise requires a separately counted root. No such additional mechanics are assumed here.

Standard/Phantom/Titan/Judgment are reusable blaster variant profiles, not four copies of every ability. Firing/placement profiles, mixed-formation presets, mana reserve, stance preferences, Eye settings, Colossus slots and commands, and Osteoforge form cycling consume no additional cast identities. Profiles cannot bypass variant entitlement, native payment, cooldown, control resistance or node budgets.

## 6. Profile admission and compatibility contract

A profile is a real server-owned behavior choice, not a display-name alias that silently changes an old skill:

1. The default legacy profile keeps its current stable ID, learned ownership, native cost/cooldown and behavior. Saved legacy loadouts select it unless the player explicitly chooses a newly earned profile.
2. A new profile has its own earned entitlement, accepted mode identifier, validated input, full preflight, atomic native payment, lifecycle and saved source state. Owning a root does not automatically own every profile. Reflex's 25/Intermediate manual reaction therefore does not grant the old Expert automatic stance; mode-aware admission is required before that profile can ship.
3. A root's existing cooldown remains authoritative and starts on every successful profile admission. Reflex's 8s reaction floor also starts the native 11s root cooldown; whichever expires later wins. Profile-specific recovery is additional and cannot shorten it; switching profiles cannot clear cooldowns, refill resources or duplicate active sources. All finite and sustained profiles obey the same conservation/ownership limits.
4. New sustained Guardian, Orbit, Bone Barrage and Legion profiles keep per-action payment/upkeep and explicit end conditions. They do not convert old one-payment finite casts into unmetered permanent sources. Native behavior and source state are restored safely when a profile ends.
5. New reactions may not duplicate a defensive resolution of the same hostile event. Skeletal Counter, Soul Reversal, Spatial Counter, Reflex and Last Breath use explicit priority and per-event receipts and observe native defenses already resolved. Existing legacy Instinctive Dodge/Emergency Shortcut keep their original cross-root cooldown semantics; the new shared recovery governs new profiles and upgrades. Automatic triggers cannot bypass real parry, safe destination, incoming damage qualification or affordability.
6. New modifier/reaction records are earned refinements attached to native family/mastery ownership. They do not create a second XP, mana, stamina, job, health or Authority system. Losing eligibility removes only the refinement's live effects and cannot delete legitimate legacy ownership.
7. Use separate display labels for the Transcendent stance, the job evolution and true-Authority state even where historical names coincide. Retain canonical registry IDs in saved data and migrations.

## 7. Verified-source discrepancies this mapping resolves

- The consolidated 47-root catalogue is newer than `design.json`, which still enumerates 36 original IDs. Do not use that stale list to delete the eleven additions.
- `design.json` labels Karmic Retribution and Absolute Judgment as passive. Both are paid active finite behavior in current ability definitions; this mapping preserves that fact.
- `SANS_TECHNIQUE_EXPANSION.md` describes its historical 43-entry checkpoint; `SANS_ADVANCED_TECHNIQUES.md` describes 45. They are historical receipts, not current counts after Cataclysm and Blastermination.
- Current `family.json` retains `npc_use:true` together with player-exclusive default; new technique admission is hard player-only for Colossus and ten additions. The design's complete player-only release policy still needs consistent admission/configuration validation; metadata is not proof that every legacy path is blocked.
- Native LOW/MEDIUM/HIGH/APEX bands must not be relabeled as exact 2/5/10/18-percent charges. Proposed percentages are balance targets unless an actual native integration owns and verifies the payment. Colossus' reviewed custom 18% summon/1%-per-second upkeep/4% beam policy is separate.

## 8. Pinned sources

- [Consolidated 47-entry catalogue](https://github.com/anjo7778/Hunters-and-Gates/blob/9b388e941da5fee1bba0f74e43ecdd77ec2eda63/powers/families/sans/abilities.json), blob `328b7b1a40dfb2612a5ad2e7122488cab41e23a0`.
- [Current native admission](https://github.com/anjo7778/Hunters-and-Gates/blob/9b388e941da5fee1bba0f74e43ecdd77ec2eda63/addon/src/main/java/com/huntersandgates/platform/PowerEvolution.java), blob `4fb16bcac2449dd2483c4369d4282b37a29c4db5`; [new-technique gates](https://github.com/anjo7778/Hunters-and-Gates/blob/9b388e941da5fee1bba0f74e43ecdd77ec2eda63/addon/src/main/java/com/huntersandgates/families/sans/SansTechniqueRules.java), blob `f49ec0a7e131246bed8f7036efe97ab38587f2d6`.
- [Current catalogue schema and 64-root budget](https://github.com/anjo7778/Hunters-and-Gates/blob/9b388e941da5fee1bba0f74e43ecdd77ec2eda63/addon/src/main/java/com/huntersandgates/platform/PowerCatalog.java).
- [Original 64-node design with compatibility boundaries](https://github.com/anjo7778/Hunters-and-Gates/blob/9b388e941da5fee1bba0f74e43ecdd77ec2eda63/docs/SANS_FINAL_DESIGN.md), blob `292c43f42b125506ca5cb830c47894f3b0c2f0e7`.
- [Approved intelligent-combat expansion](https://github.com/anjo7778/Hunters-and-Gates/blob/14e36c82abc053ea4b6533d11234ef2d35cf8f88/docs/SANS_FINAL_DESIGN.md), section 9; branch `design/sans-autonomous-combat-range`, exact source `14e36c82abc053ea4b6533d11234ef2d35cf8f88`.

This file is a design mapping. It does not claim 69 native skills are registered, new profile gates are implemented, a 96-root parser exists, or any pending behavior has passed Minecraft/runtime/rendered acceptance.

