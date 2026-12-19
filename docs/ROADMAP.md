# Hunters & Gates development scope

<a id="revised-master-release-roadmap--2026-12-14"></a>

## Revised master release roadmap — 2026-12-15

**Mod-first path to v1.0 Stable (owner decision, 2026-12-19).** Follow the [binding mod-first delivery policy and candidate register](MASTER_RELEASE_ROADMAP_20261212.md#21-mod-first-delivery-policy--approved-2026-12-19) before writing another generic Minecraft subsystem. Reuse existing qualified native code, installed dependencies, data and free licensed assets first. Evaluate external providers only for a demonstrated remaining need and net reduction in implementation, integration and testing effort. Prioritize KubeJS/LootJS, WorldEdit (development only), existing city/furniture and vehicle providers, selective SecurityCraft/FramedBlocks/Chipped, equipment/accessory providers, existing Gate content plus a small controlled dungeon/monster pilot, and Easy NPC/FTB Quests for authored dialogue/objective presentation. Start profiling with spark and selectively test performance candidates. This is an evaluation shortlist, not approval to add every listed dependency.

Keep Awakening, ranks/progression, full Judgment and other agreed Monarch scope, Hunter Society, guild delegation, Gates, native rewards, finite economy, World Progression Director, combat and persistence authoritative. Maintain the Alpha 3 five- then six-city scope and actual Survival qualification. Reuse selected assets/content and simple city services; no bespoke generic quest engine, new combat engine, new economy, redundant block/furniture/vehicle framework or second AI owner where an existing solution meets the requirement. Alpha 4 retains the original dynamic story and small divine encounter roster. Freeze new optional dependencies and scope at Beta. Keep the post-1.0 expansion lock, preserve historical code, tests and save IDs, and qualify existing exposed functionality. No changes to pack pins, saves, release status or runner authorization follow from this roadmap edit. Rebaseline only with measured development savings and acceptance results.

**Hunter gameplay priority (2026-12-15).** [Alpha 3 scope and acceptance](ALPHA3_LIVING_CITIES.md#hunter-gameplay-in-alpha-3) supersedes earlier civilian realism requirements. Keep the six cities, hybrid world simulation, three-hour day, visuals and Hunter systems. Focus on finding Gates, preparing a team or going solo, clearing raids, trading rewards, gaining recognition and growing a guild. Keep civilian life lightweight. [Living Earth](POST_1_0_EXPANSION_ROADMAP.md#civilian-life-and-city-simulation) holds the deferred simulation features under the post-1.0 lock. Preserve earlier code, saves, tests and evidence.

**Owner decision (2026-12-15).** [Alpha 3.2 — Metropolitan Expansion](ALPHA3_NATIONAL_WORLDGEN_20261214.md#alpha-32--metropolitan-expansion) replaces international expansion. No Alpha release requires countries, political borders, national governments or scaling by country count. Keep legacy code, save compatibility and test records. Reconsider countries only if the owner restores them after Alpha.

**One shared world.** The [six-city plan](ALPHA3_NATIONAL_WORLDGEN_20261214.md#main-city-roster) starts with the private reference maps of Mattupolis, Midtown Manhattan, Lakeline and Greenfield. The owner selected [Los Perrito 1.2.2](ALPHA3_LIVING_CITIES.md#los-perrito-qualification) for the fifth city in Alpha 3.1 on December 16, 2026. Pause Weston repairs and retain its evidence and save identity. Adapt Zeemo’s Future City as the sixth city and sole world capital in Alpha 3.2. Both additions await import and verification.

**Alpha 3 playability (2026-12-16).** Follow the [seven open priorities](ALPHA3_LIVING_CITIES.md#playable-alpha-3-priorities) from fresh world creation through native testing and the earned Survival week. [Beginner Association jobs](ALPHA3_LIVING_CITIES.md#beginner-association-jobs) provide the first paid work without requiring equipment or a prior Gate clear.

**Alpha 3 everyday life (2026-12-15).** [Everyday life and the seven-day playtest](ALPHA3_LIVING_CITIES.md#everyday-life-and-the-seven-day-playtest) covers housing, earned purchases, vehicles, the Hunter phone, social life, fame, emergency alerts and basic repairs. Qualify the Mattupolis week with earned income, then verify the five-city economy and repeat the week alongside six-city travel tests.

**Construction scope (2026-12-15).** [Simple construction in Alpha 3](ALPHA3_LIVING_CITIES.md#simple-construction-in-alpha-3) covers limited development of approved vacant lots, player orders from a fixed catalogue, decorative work sites and basic repairs after Gate outbreaks. Keep large-scale disaster recovery in Alpha 4. Detailed construction simulation belongs exclusively to the locked [Living Earth expansion](POST_1_0_EXPANSION_ROADMAP.md#advanced-construction). This decision supersedes broader construction requirements for pre-1.0 releases.

**Alpha 3.1.1 vehicle task.** Codex owns the [Kuruma conversion pilot](ALPHA3_LIVING_CITIES.md#kuruma-conversion-pilot) for HYPER Motors Dasko and Raijo, including source review, implementation and in-game comparison with Automobility. Keep the existing road fix first.

**Alpha 3.1.1 roads and free roam.** [Street infrastructure and driving](ALPHA3_LIVING_CITIES.md#street-infrastructure-and-driving) covers the mod trials, reusable street upgrades, signs, signals, Gate alerts, parking, bridges and a car for local exploration. Keep the Lakeline fix first, then validate one district before wider rollout.

**Alpha 3 living cities.** [Living cities, world time and adding cities](ALPHA3_LIVING_CITIES.md) defines the approved calendar, individual Hunters and basic civilian routines, property and service requirements, and a repeatable way to extend an existing archipelago. Use the new 180-minute default for new worlds. Preserve original saves and the current road priorities.

**Current owner-approved Judgment-first, living-world-first release scope.** Read the
[consolidated master release roadmap](MASTER_RELEASE_ROADMAP_20261212.md) first,
particularly section 3.3 for the streamlined pre-1.0 scope and acceptance matrix.
It includes the imported-city approach, reuse-first and zero-cost
asset policies, latest local Sans redesign requirement, parallel worker workflow,
permanent UI/visual/audio track, and the newly approved Guild Empire, Hunter
Ascension, Sovereign Covenants/Apostles, Human Conflict and Underworld, era-aware
World Progression Director and divine monster expansion.

**Open Alpha 3.1.1 fix — divided roads.** Correct the two-way markings on each half of divided boulevards. Check both sides together for consistent lane directions and intersection markings in all four cities. See the [Lakeline regression test](ALPHA3_NATIONAL_WORLDGEN_20261214.md#311--imported-city-correctness-and-performance-first).

**Alpha 3 update (2026-12-14).** The owner selected authored city imports as the primary method for new urban areas. The private four-city Archipelago is the reference. Retain CityWorld for existing saves and comparisons. Follow the [Metropolitan Archipelago implementation and testing handoff](ALPHA3_NATIONAL_WORLDGEN_20261214.md) for lane checks, startup profiling, asset rights and qualification. This decision changes the plan only. It does not authorize distribution, activation or save migration. Codex owns implementation and test selection. Keep source-matched public Linux and private Windows testing where safe. Automatic dispatch remains pending.

**Mandatory Codex expansion lock:** [POST_1_0_EXPANSION_ROADMAP.md](POST_1_0_EXPANSION_ROADMAP.md) is inactive/reference-only. Do not use it for implementation, planning, workers, branches, assets, tests, merges or prerequisites until the complete main roadmap through 1.0 is integrated, verified and explicitly accepted, and the owner separately authorizes expansion development. No post-1.0 parallel workers. Continue only approved main-roadmap work, preserve deferred code, and do not treat this backlog as an instruction set.

| Release | Current required direction |
| --- | --- |
| Alpha 1 — Awakening | Preserve candidate; finish outstanding human acceptance. |
| Alpha 2 — Age of Monarchs | Full Judgment, reused native Shadow, seven functional simplified Monarchs, shared progression and representative endgame qualification; no seven separate bespoke God campaigns. |
| Alpha 3.1 — Metropolitan Foundations | Qualify imported cities, street connections and performance first in one shared world, then licensed architecture, functional cities, Society/Gates/intelligence, Guild Empire/deputy management, Ascension, Covenants/Apostles, human conflict and World Progression Director. Qualify intercity simulation, economy and performance across five cities. |
| Alpha 3.2 — Metropolitan Expansion | Connect Future City after 3.1 acceptance. Verify six-city travel, trade, occasional simulated relocation, guild branches and rivalries, city and global recognition, simultaneous Gate emergencies, save continuity and performance. |
| Alpha 4 — War of Sovereigns | Dynamic eras, rival Monarchs and patron factions, shared advanced Ascension/Covenants, advanced guild and faction alliances, human and supernatural conflicts, small divine roster and functional disaster recovery. |
| Beta — Complete Experience | Integrated ordinary gameplay, balancing, performance, persistence, visuals/UI/audio, compatibility and acceptance. |
| 1.0 | Stable, polished and documented RPG. |
| Post-1.0 | Full individual Monarch expansions, extensive custom quests and inherited movesets, advanced civilian/corporate/industrial simulation and transport, larger divine civilizations, Beyond the Sovereigns/Outer Gods and optional expansions. |

The future-release additions supersede contradictory older **design scope** only
where the master roadmap explicitly states a change, including the ordinary-human
power ceiling exceptions, selected starting-era threat eligibility, and optional
physical transport/utility depth. Preserve all existing native authorities,
earned progression, compatibility and acceptance constraints. Historical
implementation receipts below remain unchanged and are not evidence that newly
approved features exist.

Finish current Alpha 2, prepare independent future-alpha work in isolated
worktrees, and qualify releases sequentially. No main/release merge, publication,
Test Studio activation, existing-save conversion or other deployment is authorized
by this documentation update. The previously discussed timeline is provisional
and must be reassessed for the enlarged scope using actual milestone evidence.

---

### Alpha 2.1 — Progression and Balance Overhaul

The [master roadmap section 3.1](MASTER_RELEASE_ROADMAP_20261212.md#31-alpha-21--progression-and-balance-overhaul-within-alpha-2)
adds the owner-approved shared progression and assessment corrections within
Alpha 2, not a separate release. Retain all nine Monarchs and latest integrated
ranged Sans. This explicit exception to the earlier scope restriction covers
XP and one-time Authority rewards, calibrated Hunter and monster power brackets,
imperfect observation and legal rank, contextual Gate readiness, fair First Job
and God combat, between-trial recovery, mana/admission, navigation,
client/server synchronization and safe supported save migration. All eight
identified issues and the God admission gap have required evidence lanes.
Full Alpha 3/4 gameplay remains deferred. No arbitrary threshold reduction,
test bypass, unearned progression or existing-world conversion is authorized.
These are design requirements; implementation and qualification remain open.

**Judgment damage scaling correction:** [section 3.1.7](MASTER_RELEASE_ROADMAP_20261212.md#317-judgment-gaster-damage-scaling--remove-the-fixed-gameplay-ceiling) removes the fixed 1,024 pre-multiplier Standard Gaster damage ceiling while retaining the existing square-root Intelligence curve, 12 base damage, Titan 2.5x multiplier, paid output and native safety. Apply narrowly to Gasters; retain unrelated legacy spell limits and qualify actual high-stat delivery. No firing cadence change or implementation pass is implied.

---

### Revised Monarch trial policy

The [master roadmap section 3.2](MASTER_RELEASE_ROADMAP_20261212.md#32-monarch-acquisition-and-natural-advancement--shadow-exception)
supersedes the earlier default requirement for non-Shadow Monarch trials.
Shadow retains its native Job Change and Igris. Destruction, Judgment, Frost,
Evolution, Plague, Iron Body, Creation and Void instead acquire and develop
through legitimate natural awakening/claim, ordinary gameplay, mastery and
earned milestones, without mandatory bespoke trials. Judgment specifically
retains guaranteed exclusive player Association awakening, no minimum level.
Keep existing trials, assets and evidence for optional profiles/later content;
do not extend Judgment's special acquisition eligibility to all Monarchs.
Authority/God qualification, native resource/claim checks, contextual power
assessment, the eight correction lanes and genuine gameplay qualification
remain mandatory. This is an approved design change, not a gameplay-pass claim.

---

### Latest release scope reduction — approved 2026-12-13

The [master roadmap section 3.3](MASTER_RELEASE_ROADMAP_20261212.md#33-judgment-first-release-scope-and-streamlined-qualification--approved-2026-12-13)
is the binding minimum scope and acceptance policy for Alpha 2 through 1.0.
Full Judgment remains mandatory; reuse native Shadow, keep the other seven
custom Monarchs functional with distinct core kits, shared natural mastery,
Authority, basic manifestations and existing assets. They remain credible
independent NPC allies, rivals, enemies and patrons. Do not require seven
full bespoke God campaigns, unique advancement quests, cinematic transformations
or expanded individual movesets before 1.0. Shadow alone retains the
native mandatory Job Change; Judgment remains player-exclusive from awakening.

All nine need real per-kit verification, plus full Judgment, native Shadow
compatibility, representative shared endgame qualification and integrated
release regressions. Keep all eight correction lanes and God admission audit.
Preserve historical tests and failures; report optional/deferred scope separately,
never as passes. Do not waive assertions for required gameplay.

Retain modern functional cities, roads and Waystones, finite economy,
autonomous Guild Empire with vice leadership, branches and raids, shared
Hunter Ascension and Covenants/Apostles, intelligent NPCs/monsters, basic
relationships, world progression/starting eras, major conflicts, a small
distinct divine-boss roster and functional reconstruction. Defer deep
interiors everywhere, full public transport, physical industrial logistics,
complex corporate management, extensive bespoke inherited/class campaigns,
large scripted/voice-acted stories, deep families/generations, large divine
civilizations and individual Monarch expansions until after 1.0. Preserve
working existing code and qualified assets. No feature removal or automatic
release approval. Reassess schedule after measured Alpha 2/3 qualification.
This owner-approved revision supersedes contradictory earlier breadth targets
without erasing their historical records.

---

**Historical record below.** The December 10 roadmap and earlier phase plans retain their original wording. The December 15 decision above supersedes all country and international expansion requirements for Alpha. Preserve prior results as evidence of the versions tested.


## Approved playable release roadmap - 2026-12-10

This is the current release prioritization approved by the project owner. It
supersedes the previous requirement to finish the entire civilization simulation
before the first deliberately scoped playable alpha. The historical numbered
implementation phases and all their evidence remain below; their phase numbers
are not the new release numbers.

| Release milestone | Required scope |
| --- | --- |
| Alpha 1 - Awakening | Six native SLR Hunter classes, combat/movement, awakening/ranks/skills, Gates, Hunter Association, guilds, basic NPC Hunter activities, equipment/economy, basic functional settlements, Waystones, and verified existing events/services. |
| Alpha 2 - Age of Monarchs | Nine Monarchs, Sans V2, advanced leveling/mastery, Authority, God qualification and deeper endgame. |
| Alpha 3 - Modern Civilization | Imported urban layouts, compatible national geography, regional architecture, functional living cities and deeper civilian life. |
| Alpha 4 - Living World | Regional production, utilities, large-scale disaster recovery and dynamic history. |
| Beta - Complete Experience | Combined enabled systems, long-running simulation, balancing, performance, visual polish and ordinary gameplay qualification. |

### Alpha 1 Hunter experience revision — started 2026-12-10

The owner authorized starting a focused Alpha 1 overhaul on
`feature/alpha1-hunter-experience-20261210`, based on the preserved Alpha 1
candidate `a89f47c6b653d4cc88a5a9d4824aea2809e4c234`. The first increment connects
the existing native registered Gate to direction/distance guidance and a
current-assignment page. The [staged overhaul plan](ALPHA1_HUNTER_EXPERIENCE_OVERHAUL.md)
separates this implementation from later gameplay corrections and optional
encounter/event additions. Development version `0.7.1-alpha.1` is unpublished;
source work does not qualify a release, change active pack pins or complete
the other alpha milestones.

Alpha 1 replaces mandatory physical transportation with Waystones. Cars, buses,
trains, aircraft, ferries, traffic/tickets and physical freight are not Alpha 1
requirements. Keep existing development, IDs and compatible saved data intact.
Roads and walking remain useful; do not make the full transport or city-overhaul
runtime a hidden dependency of the simplified release. Defer physical utilities
and autonomous industry; use the existing finite economic inventory and
scheduled restock/travel abstractions without adding parallel money, progression,
population or property owners.

The active implementation target is the isolated branch
`release/alpha2-age-of-monarchs`, starting from the immutable Alpha 1 candidate
`a89f47c6b653d4cc88a5a9d4824aea2809e4c234`. Read the
[Alpha 2 scope and handoff](ALPHA2_AGE_OF_MONARCHS_HANDOFF.md) before continuing.
The first Alpha 2 increment establishes an explicit development profile, exact
save identity and candidate qualification; its other new Monarch campaigns
remain closed until their native progression is integrated and verified.

The continuation on `feature/alpha2-monarch-integration-20261211` retains the
Alpha 1 Hunter-experience revision and selectively integrates shared numerical
progression, the newer Sans ranged core and physical Authority Fragment custody.
See [the current integration status](ALPHA2_INTEGRATION_STATUS.md) for actual
implementation, original failures and uncompleted campaign gates. The
[newer ranged specification](SANS_RANGED_REDESIGN_SPEC.md) determines Sans trial
ordering; source integration alone does not complete the Alpha 2 milestone.

The existing `release/alpha1-awakening` branch and its
[Alpha 1 scope and handoff](ALPHA1_AWAKENING_HANDOFF.md) remain separate. The full
Monarch and Sans redesigns are not Alpha 1 release blockers. Alpha 1's automated
candidate evidence does not replace natural Survival progression, physical
human controls, a full client restart or actual Windows performance acceptance.
Preserve all future work rather than delete it.
Any further scope expansion, main merge, publication or managed-pack activation
requires the applicable reviewed acceptance and explicit authorization.

The "Alpha 1" name here is a product milestone, not permission to reuse or
overwrite a previously published addon version. The current published/pinned
artifact at adoption is 0.6.0-alpha.4; the merged Alpha.5 core is source, not
a released new pack.

The remaining historical roadmap is preserved verbatim as the design/evidence
record. Where older status labels or release pins disagree with newer exact
source receipts, use the current branch, actual lock and source-bound evidence.

## Accepted Monarch and NPC redesign — 2026-12-06

The user has authorized the [nine-Monarch and NPC progression overhaul](MONARCH_NPC_OVERHAUL.md).
This supersedes further expansion of the 74-family roster: preserve stable IDs,
existing earned powers and saves, but focus new development on nine deep Monarch
powers and a small reusable ordinary-Hunter technique catalogue. Ordinary NPCs
develop native mastery, professions, equipment and teamwork within earned power;
authenticated Monarchs can develop beyond ordinary limits. Existing native
progression, ownership, payments, combat and world-simulation owners remain in
charge. The branch implements all nine core kits and earned NPC ascension, with
earned Frost guardians/fortifications and Iron Body counter/protection refinements
in the continuation. The linked acceptance record separates that work from later Authorities, larger armies,
world integration and measured endgame parity. Other historical
phase records below retain their original evidence and future exclusions.

This records the accepted direction separately from implementation status.
The first implementation is the player-power alpha described in POWERS_ALPHA.md.
The repository manifest/lock currently pin `0.6.0-alpha.1`; the
[Sans release receipt](verification/sans-0.6.0-alpha.1.json) records its
publication and activation. Version-specific milestone descriptions below
retain their historical releases. The Phase 6 `0.6.0-alpha.2` candidate remains
subject to [final source qualification, publication and separate activation](PHASE6_NATIVE_COMPLETION_STATUS.md).
Expanded Phase 3.1–3.15 is complete within the published alpha acceptance boundaries;
Phases 3.16 (Advanced Hunter Society Simulation) and 3.17 (Dynamic World History
and Story) are accepted future work, not implemented;
[PHASE3_VERIFICATION.md](PHASE3_VERIFICATION.md) records the exact source, runtime
evidence, artifact and active-pack compatibility. Further Phase 2.5 depth and Phase 4
physical infrastructure retain their accepted scope.
Phase 4.1's country-linked city foundation has passed its complete native,
rendered and compatibility gates as an optional, default-off development
integration. The shutdown corrections passed at source
`a2b989f82ea0d0be497743e4dfc4dc4d6af3fe64` and its identical-tree PR checkout.
The [acceptance record](PHASE4_CITY_ACCEPTANCE.md) binds that closure, the earlier
successful source and the intervening shutdown failures to their own evidence.
Later infrastructure retains the subphases below. This optional city foundation
does not add Lost Cities to the managed pack.
A published addon tag does not itself change the installed pack pin.

## Project boundaries

- Minecraft 1.21.1 / NeoForge; singleplayer first.
- Keep SLR's System/status window and one authoritative progression model.
- Use Epic Fight and native Weapons of Miracles combat; add compatible ParCool /
  Epic ParCool traversal after testing the exact versions together.
- Human NPCs should use natural idle, walking and running animations. Standard
  vanilla humanoid walking is not the intended final presentation; preserve
  creature-specific rigs and authenticate each supported NPC integration.
- Reuse existing/native-compatible animations, including visible active-cast
  movement. No custom player combat animation pipeline.
- This is independent from the SAO gameplay project. No SAO wheel, floor system,
  stance framework or separate mastery tree is part of this initial scope.
- The approved shared appearance work is the standalone 8K skin/custom-body
  renderer. Its extraction and Epic Fight validation are still pending here.

## 1. First playable power slice â€” shipped 0.2.0-alpha.2 baseline

- Native skill registration, mana/cooldown ownership and saved player family.
- Sans: bones, manual short teleport and one charged blaster.
- Lightning: reinforcement and a limited chain attack.
- Spirit Arsenal: a small coordinated floating-weapon formation.
- Kinetic: verified guard-energy storage and an aimed release.
- Native GameTests, reproducible build and a verified permanent prerelease.
- Managed Test Studio delivery code, hashed addon/dependency pins and journaled rollback.
- Studio 0.5.1 is published and the eight-mod alpha pack is active in the shared
  `MTS-Hunters-and-Gates` Prism instance.
- The 0.2.0-alpha.2 baseline added actionable awakening/help/status feedback and
  regression coverage for first-use commands and shared-instance delivery.
- A disposable, rendered Minecraft client check must pass alongside native
  GameTests before the next powers release is published. The verified release
  must then be pinned and pass the distributable-pack compatibility check.

Phase 1 shipped item-model effects. The published 0.3.0-alpha.1 platform replaces
those prototypes with licensed animated Sans constructs and three Quaternius
weapon meshes. Its source, tests and promotion gates are described below.
Automated rendered-client evidence is kept separate from human physical-input
playtesting and acceptance of camera/combat feel.

## All-family platform — retained 0.4 starter-kit baseline

The released 0.4 starter baseline, retained by the published 0.5 society release,
contains 149 starters and 74 historically named player Authorities for all 74
families, registered through native SLR skills. The 0.6 development source
preserves those IDs/names and currently registers 277 techniques; it reclassifies
58 legacy capstones as Master signatures and retains 16 true Authority candidates. All 74 kits
are registered and available for explicit selection subject to the implemented
world availability/ownership policy. Default random weights retain the original
four-family pool with its restrictions; newly added families with
`automatic_awakening=false` start at zero random weight. Owners can configure them
through the shared settings, and existing saved rules are preserved. The managed
pack still follows its lock pin; source definitions are not deployment.

The [complete 74-row implementation table](FAMILY_STATUS.md) records each kit and
its actual local gameplay/render evidence. The [engine contract](POWER_PLATFORM.md)
covers the bounded effect operators, native ownership, progression, safety limits and cleanup.
The [asset library](../asset-library/) contains 67 licensed records from FxUndertale,
Kenney, Quaternius and Wings, with source hashes, authors and packaged notices.

| Milestone | Current implementation | Required verification / continuing work |
|---|---|---|
| Universal engine | Data-driven kits, reusable movement/control/defense/summon/form operators, source-specific production renderers | Complete native matrix, rendered gallery, safety/performance gates |
| All family starters | Two or more starters per family; existing Sans/Lightning/Arsenal/Kinetic identities retained | Every player and NPC kit must pass actual native gameplay tests |
| Historical capstones and selective Authority | All 74 legacy IDs/names retained; 58 Master signatures and 16 true Authority candidates in development | Preserve earned progression and native legacy gates; new fragment/attunement/trial runtime remains pending |
| Forms and visual library | Standalone Sans model/animation/audio, 3D blades, licensed textured wing rigs, distinct procedural family effects and native summons | Review actual captures, clipping/readability, sound and crowded-fight polish |
| Native NPC integration | Stable profile growth/family/mastery, native fatigue/global pacing and utility priorities, protected targets, four-family sustained Society probes | All-family starter/Authority-denial matrix and lifecycle tests must pass again on the merged source |
| World settings | World-creation/ESC availability, ownership, eligible odds and NPC mastery controls | Exact-source authority, stale-edit, acquisition and save/rejoin evidence |
| Delivery | Immutable source/build gates, manifest pins, Studio synchronization/backups/rollback retained | Publish only verified artifact, test exact pack and Studio delivery, then activate pin |

These are starter kits and evolution foundations. Broader fictional move sets,
bespoke summon rigs where needed, full sound design, multiplayer adversarial
coverage, large battles and human combat-feel acceptance remain explicit follow-up
work for every family. No family is called visually complete from a catalog row,
cooldown change or server boot alone. The original 0.3 verification remains in
[its historical report](VERIFICATION_0_3_0.md).

The suite includes JVM rule tests, native GameTests with and without optional
Hunter Society, and rendered player/NPC fixtures with save/rejoin. Record the
actual completed run and source before calling any release verified. Performance
evidence is a bounded cast-spam check and capped-client frame intervals, not a
claim that 200 simultaneous families run smoothly.

Power-specific Transcendent mastery is distinct from player-only progression
beyond the NPC X Hunter-rank ceiling. The six-stage NPC policy is implemented in
the 0.5 release; further family-specific Transcendent mechanics and fusion
remain Phase 2.5 work. The historical family-kit report and original society
baseline report retain their source identities; [Phase 3 verification](PHASE3_VERIFICATION.md)
records the combined release gates.

The immutable 0.4 starter release and its activation through PR #10 remain
historical evidence in [VERIFICATION_0_4_0.md](VERIFICATION_0_4_0.md). The current
manifest/lock pin selects the published 0.5.0-alpha.5 society/tournament release; the 0.6
development source is not activated by this merge. The 74 historical capstone
IDs remain preserved legacy abilities, not the eligibility policy below.

## 2. Combat, appearance and movement baseline — verified development baseline; final acceptance pending

The development candidate uses hash-pinned Epic Fight 21.17.3.1, WoM 2.0.178,
ParCool 3.4.3.3 and Epic ParCool 21.0.0. Real Minecraft tests established local
64–8192 PNG import, slim/classic selection, Studio v2 JSON body contours,
connected clothing edges, native skeletal rendering in both views, armor
fallback, save/rejoin, walking/jumping, initial native Agony/Moonless attacks,
fast run/slide/crawl/stairs and recovery. Native defense and no-cost/cooldown
cast arbitration passed isolated server tests. See the source-specific
[Phase 2 checkpoint](PHASE2_COMBAT_MOVEMENT_APPEARANCE.md).
Remaining acceptance: full integrated source verification, chained native
attacks and innates, live defense and interruption, camera/obstacle coverage,
control/visual review with the private profile, published dependency pins and
Windows delivery. The active managed release remains 0.5.0-alpha.5.

The [NPC locomotion candidate](NPC_LOCOMOTION.md) adds native Epic Fight
presentation for exact SLR Hunters and the stationary Association secretary,
preserving existing AI, skins, equipment and action ownership. It has separate
native and rendered acceptance gates. It does not claim a universal civilian or
boss conversion, or completed NPC Epic Fight weapon combos.

## 2.5. Complete families, individual mastery and awakening policy — in progress

The [complete-family specification](COMPLETE_FAMILY_EXPANSION.md) and
[integration contracts](POWER_EXPANSION_CONTRACTS.md) govern this phase. They
supersede universal Authority eligibility and player-exclusive fragment possession.
All 74 families receive individual mastery and unique Transcendence; true
Authority is selective. Preserve all legacy Authority skill IDs and earned
abilities by reclassifying noneligible skills as signatures. Authority,
Transcendence, awakening rarity and Hunter rank remain independent.

NPC fragment ownership/discovery/trading and extremely rare Partial Authority
default enabled; Complete NPC Authority defaults disabled. An explicit Complete
exception grants neither the unique player System nor an automatic beyond-X rank.
Fragment compatibility never creates eligibility or bypasses world acquisition,
mastery, native resources, reservations or uniqueness.

Integrate existing native society/policy and appearance work while preserving
their tests. Prove persistent family mastery and shared controllers with Sans,
Fire, Spirit Arsenal, Gravity, Limitless, Ten Shadows, Regeneration, Saiyan and
Time, then expand the remaining families in waves. Start with 24 independently
animated blasters under one server controller. No family is complete before its
full moveset, mechanical Transcendence and actual Minecraft visuals are tested.

This phase extends the existing data-driven [power platform](POWER_PLATFORM.md);
it does not introduce a second System, mana/cooldown owner, XP economy or custom
player combat-animation pipeline. The existing family IDs, native skills and
saved progression must remain compatible. The 0.5.0-alpha.1 release implements
availability, eligible player/NPC draws, persistent typed ownership, six earned
NPC mastery stages and world-creation/ESC settings. The four existing kits remain
the original default random pool; all 74 authored starter kits are implemented and can
be selected explicitly subject to policy. Managed NPC Kinetic has confirmed
native guards and AI release, with new assignments limited to blocking classes.
These implemented rules are active in 0.5.0-alpha.1. See [POWER_POLICY.md](POWER_POLICY.md) for implemented rules, validation
boundaries and the older-world unique-ownership safeguard.

| Subphase | Accepted scope |
|---|---|
| 2.5.1 | Shared ability and progression contracts, native integration and validation |
| 2.5.2 | Per-family rarity, awakening probabilities, availability, exclusivity and world ownership |
| 2.5.3 | A Power Design Catalogue specifying each family's active/passive abilities, offense, defense, mobility, unlocks, costs, limits, targeting and visuals |
| 2.5.4 | Six power mastery stages and independently configurable NPC mastery restrictions |
| 2.5.5 | Unique, family-specific Transcendent mastery mechanics, independent of Hunter rank |
| 2.5.6 | Dual awakening, power combinations, fusion eligibility, hybrid abilities and fusion mastery |
| 2.5.7 | Bounded autonomous summons, attacks, defense, targeting and player overrides where appropriate |
| 2.5.8 | Licensed/reused animations and resource-pack effects, family-specific visuals and configurable colors |
| 2.5.9 | World-creation and in-game settings, persistence, balance and compatibility tests |
| 2.5.10 | Selective Authority, stable legacy-skill reclassification, family trials and distinct Partial/Complete states |
| 2.5.11 | Persistent Authority Fragments, anti-duplication, NPC ownership/trading and existing economy hooks |
| 2.5.12 | Shared large formations, family-specific autonomy and progressive 1â€“64-node native/render/performance tests |

The pre-merge power checkpoint has a complete authored design catalogue,
independent acquired-family mastery, selective 16-family Authority metadata,
58 preserved legacy capstones reclassified as Master signatures, 36 registered
Sans techniques and 13 Fire techniques. It passes 336 native GameTests and a
2,734-check rendered client run with 370 screenshots, including 64 firing
skulls, coordinated Absolute Judgment, real defensive interceptions, bone/soul
mechanics, licensed wolf/stag summons, Fire columns/storms and immediate lease
cleanup. Progressive formation performance is measured through 64; crowded
acceptance remains pending. These are verified components; 74-family unique
Transcendence, fragments, trials, fusions and remaining full movesets are
incomplete. No family is marked fully expanded. See
[EXPANSION_STATUS.md](EXPANSION_STATUS.md) and [POWER_DESIGN_CATALOGUE.md](POWER_DESIGN_CATALOGUE.md).

The subsequent Arsenal component checkpoint preserves 277 registered techniques
and passes 148 JVM tests, 343 native GameTests and 112 repository checks (one
existing platform skip). Its interrupted client receipt does not verify Arsenal
rendering or weapon performance; those gates remain pending. The 0.6 integration
must rerun the combined society/power/visual source. The immediate priority is
the [parallel handoff readiness gate](POWER_PARALLEL_HANDOFF.md): establish
family-scoped sources, reviewed shared extension contracts and independently
discoverable tests, then publish a verified READY checkpoint before the six
family lanes begin. Preserve the published 0.5 release pin throughout.

### Power availability and awakening probabilities

Keep three independent controls: **who can possess a power**, **how likely an
eligible awakening is to produce that power**, and **how far an NPC can master it**.
Use the shared catalogue as the source of truth; new families automatically appear
in the settings rather than requiring bespoke UI code.

- Per-family availability modes: Shared (multiple holders), Worldwide Unique
  (one holder across the entire save, including unloaded dimensions and NPCs),
  Player Exclusive (NPC-ineligible), and Disabled (not available for new
  acquisition). Optional player reservation prevents an NPC from claiming an
  eligible unique power before the player's awakening. NPC access is explicitly
  opt-in for restricted/anomalous families.
- Ordinary families such as Fire, Ice and Gravity are shared by default.
  Sans and selected exceptional anime-inspired powers default to Player
  Exclusive; if NPC access is enabled, the user can choose worldwide uniqueness
  or shared ownership separately. The unique player System itself is never
  available to NPCs.
- Configurable player/NPC awakening weights and rarity distributions are
  separate from starting rank, current strength and hidden potential. Restricted
  powers have zero NPC awakening probability by default. The implemented policy uses raw
  player rarity weights of 6000/2500/1000/400/100 and NPC weights of
  7000/2400/500/95/5. These represent the full-pool proposals of player
  60%/25%/10%/4%/1% and an opted-in NPC restricted pool of 0.05%; actual odds
  renormalize over nonempty eligible groups. The editor exposes individual family
  weights and the resulting eligible random odds. Filter unavailable/claimed/reserved
  entries before drawing; define deterministic fallback for empty pools.
- For the singleplayer owner, support random awakening, random awakening in a
  chosen rarity, choosing an eligible starting family and reserving a unique
  family. The planned ordinary player start is E-rank regardless of rarity;
  NPC starting ranks vary independently of their powers.
- Persist unique ownership and validate acquisition server-side across awakening,
  reawakening, copying, theft and fusion. Do not let hybrid acquisition bypass a
  restricted or unique component's policy. Do not silently replace or remove
  powers already owned when future-awakening settings change; handle legacy
  conflicts and any explicit ownership reset separately.

### NPC mastery restrictions

Expose a world-wide default (Balanced) and a per-family override (inherit global
by default, with exceptional/anime-inspired families eligible for explicit
Restricted presets). The setting is separate from availability and awakening
weight; enabling an NPC family does not automatically grant unlimited mastery.

| Mode | NPC behavior |
|---|---|
| Restricted | Configurable mastery cap: Beginner, Intermediate, Advanced, Expert or Master. Abilities above the cap, including Transcendent abilities, cannot be unlocked or used. |
| Balanced | Full family progression subject to the NPC's individual natural potential, training, resources and energy capacity; Transcendent mastery is possible for sufficiently capable NPCs. |
| Unrestricted | No natural power-mastery ceiling; NPCs may earn all family mastery levels including Transcendent, with normal unlock, energy, cooldown and combat rules still enforced. |

None of these NPC mastery settings restrict the player. Even Unrestricted NPCs
remain subject to the human X **Hunter rank** ceiling, the unique player System
policy and ordinary native resource/AI constraints. Transcendent **power mastery**
does not confer God rank or the player-only beyond-X Authority path. Persist earned
mastery separately from the configured effective cap; lowering a cap suspends
higher abilities rather than silently erasing earned progress. Enforce the cap
on AI casts, autonomous abilities, passive effects, fusion and all other ability
activation paths; cancel newly disallowed ongoing effects safely.

### Individual power mastery and Transcendence

Use Beginner, Intermediate, Advanced, Expert, Master and Transcendent as the
shared mastery vocabulary, mapped into the existing authoritative progression
model. Each family has its own unlock progression, limitations and fundamentally
different maximum-mastery mechanics, not just damage/cooldown increases and not
universal automation. Transcendence may express autonomy, transformation,
dominion, evolution, creation or conceptual control according to the family.

For example, Sans may progress from manual blaster firing to shielding,
interception, counterattack and independent coordinated blaster offense/defense
at Transcendent mastery. Fire may instead evolve into primordial flames, and
Spatial Manipulation into advanced control of distance and portals. These are
design targets, not implemented abilities. Define each family's final kit,
including any optional automation controls, resource reserves, target filtering,
summon limits and suppression compatibility, in the Power Design Catalogue.
Preserve normal locomotion and native combat animations. Active power use must
include appropriate visible player/NPC casting movement, using compatible
existing/native animations or permission-cleared source-mod casting clips.
Particles, beams and animated summons alone do not satisfy this requirement.
Similar techniques may share a fitting clip; new clips fill documented gaps
through the existing animation system without a separate player pipeline.

Match charge/hold/release/recovery motion to the accepted ability lifecycle
where applicable. Instant abilities may use brief gestures without added
windup; passives and reactive actions need no artificial casting sequence.
Preserve aim, native combat and locomotion unless the technique explicitly
requires a restriction. Verify third-person caster movement, supported
first-person hand/arm presentation, applicable NPC rigs, interruption and
return to normal motion. Missing shared playback hooks remain lead-owned
requests and caster animation stays pending until verified. See the
[all-six casting-motion contract](POWER_PARALLEL_HANDOFF.md#player-and-npc-casting-motion--required-in-all-six-lanes).

### Settings and integration

The release provides the same persistent world policy through the fourth
world-creation tab and ESC > Hunters & Gates Settings, with Power Availability,
Awakening Odds and NPC Mastery pages. The Power Fusion page remains planned. Changing future
availability or probabilities must not reroll existing hunters. Apply mastery
restriction changes safely to existing NPCs without granting free progression.
The server validates edits by the integrated owner's UUID and revision; LAN
operator permission does not grant world ownership. Stale edits preserve the
draft until explicit Reload. Dedicated-server editing is outside this
singleplayer-first scope. Planned catalog rows are visible but inactive.

Keep the existing parallel work split: main gameplay development owns shared
engine contracts, progression, policy/settings and NPC integration; Codex power
work owns individual family designs/abilities, models, entity animations and
per-technique caster-animation selection/mapping/timing; shared player-animation
playback, synchronization and blending hooks belong to the power integration lead.
Resource-pack work owns visual assets, glow/particle/beam presets and color
customization. Validate Sans as a reference family before scaling the new
contracts to every enabled family. Keep the existing asset-license, native
GameTest, rendered-client and release promotion gates. No catalogue-only entry
counts as a finished power.

## 3. Hunter society — 3.1–3.15 completed in 0.5.0-alpha.1; 3.16–3.17 planned

The original baseline requested for completion covers native identity/growth,
power integration, mixed squad behavior, public assessment, existing encounter
and loot contracts, abstract countries and the measured population workload.
The accepted Phase 3.1–3.15 additions below are implemented and verified in the
0.5.0-alpha.1 society release. [The society guide](SOCIETY_GUIDE.md) maps the actual
controls, [the acceptance matrix](PHASE3_ACCEPTANCE.md) maps each subphase to its
native contracts, and [the verification record](PHASE3_VERIFICATION.md) identifies
the combined source, passing native/rendered gates and exact activated artifact.

The release extends existing Hunter Society character records with stable
hidden potential, earned training, rare capacity unlocks and delayed public rank
evaluation. Identity follows the native hunter profile rather than a presence
entity. Inline native persistence keeps growth, family, cooldowns and activity
checkpoints together; duplicate observations do not award native XP or extension growth twice, and
malformed extensions are preserved in quarantine without replacing the character.

First enrollment waits for native bootstrap, population migrations, canonical
initialization and initial world history to finish. Existing native outcomes are
checkpointed. Native classes, mastery, equipment, injuries, scheduling and combat
AI retain their ownership; the extension projects earned numeric power through
native recalculation. This integration is included in the active 0.5.0-alpha.1 pack.

The optional combat adapter now offers Sans, Lightning, Spirit Arsenal and Kinetic powers
inside the native decision window, after canonical-vessel and native emergency
heal/defense/escape priority. Offensive powers share the existing native action
choice, and Shortcut respects the native retreat/protect/backline intent. It uses
native fatigue and global-action pacing, protected native targets and shared
effects with validated aim, own-stat damage and lifecycle cleanup. First binding
adopts valid legacy family/cooldown data and reconciles initial potential into
the native growth authority. Kinetic observes actual SLR block reactions, stores
bounded transient energy and releases it through normal native AI. The adapter
also restores the native defensive countdown suppressed by managed presence AI,
without running a second action loop.

Human ranks are E, D, C, B, A, S, SS, SSS, EX and X. Starting strength, current
strength, registered rank and fixed potential are different values. No NPC gains
a limitless System or scales automatically to the player. Native rank fields
retain E..S, with higher extension ranks represented through numeric power.
Only the player has the planned path beyond the human ceiling to God.

See [NPC_GROWTH_FOUNDATION.md](NPC_GROWTH_FOUNDATION.md) for provisional balance,
native growth and validation boundaries, and
[NPC_COMBAT_INTEGRATION.md](NPC_COMBAT_INTEGRATION.md) for the implemented combat
contract. The original society checkpoint and its source-specific evidence remain
in [PR #5](https://github.com/anjo7778/Hunters-and-Gates/pull/5); the all-family lane
also retains its historical verification. [PHASE3_VERIFICATION.md](PHASE3_VERIFICATION.md)
records the final combined release gates, including native NPC casts, damage,
expanded services and actual save/rejoin.
The release includes native mixed-squad priority/target coordination,
registered SS–X nameplates and authorized Society Hub displays, existing threat
1–9 team/reward contracts, native boss drops, persistent countries and regional
simulation, and a sustained 48-loaded/1,024-offscreen population workload.
[PHASE3_ACCEPTANCE.md](PHASE3_ACCEPTANCE.md) preserves the required unit, native,
optional-dependency and rendered-client contracts for future changes. The final
release evidence covers both this baseline and the expanded Phase 3.1–3.15 services.
All 74 authored starter kits from the parallel power lane are retained; further
kit depth remains Phase 2.5 work.

Additional combat, visual, city, economy and gate mods are tracked separately in
[MOD_INTEGRATION_PLAN.md](MOD_INTEGRATION_PLAN.md), with their Phase 2/4 placement,
dependencies and candidate status. Their availability does not mark Phase 3 done.

The released native bridge enforces implemented Phase 2.5 availability, typed worldwide
ownership, eligible awakening draws and NPC mastery through the native bridge.
Existing families and earned mastery are preserved. Older worlds without a
complete ownership index block new unique grants; corrupt saves are preserved
in quarantine. Normal save/rejoin is covered, not crash-atomic transactions
across native/player/chunk files. Power-mastery stages remain distinct from
Hunter rank and do not introduce another progression or resource owner.
Further family-specific Transcendence, fusion and starter-kit expansion retain the
accepted parallel Phase 2.5 work. Physical world/infrastructure and transport
remain Phase 4.

### Countries and regional simulation — verified 0.5 baseline

The implementation generates persistent fictional country records with configurable
count, bounded territorial extent, names, capital and regional city sites.
Governments, national Hunter Associations, native guild affiliations, public
national rankings, laws and diplomatic relations are separate from native hunter
origin, guild-controlled gate rights and local settlement ownership. Nationality
is stable; residence can change without requiring guild membership. Defaults
remain neutral/open and never assign player-hostile faction behavior.

International emergency response filters the existing native responder selection
through country policy, preserving the native team/reward owner. Seeded offscreen
migration follows the committed native simulation cycle and observes active/busy/
retiring state. Country and city records, pending citizen work/cursor, diplomacy,
response IDs and totals persist together. Native operation attribution supports
idempotent reconciliation after save/load; corrupt/future data is preserved and
unreadable policy defers open emergencies until recovery.

[COUNTRIES_REGIONAL_SIMULATION.md](COUNTRIES_REGIONAL_SIMULATION.md) documents the
world-creation and ESC controls, record/policy contracts, bounded per-profile work,
whole-population costs, persistence limits and the Folkhold source assessment.
The implementation uses first-party code after evaluating its MIT algorithms;
no Folkhold binary, medieval population or copied source/assets are installed.
Planned city footprints are contained and non-overlapping. The Phase 4.1
adapter uses these saved footprints for optional new-world Lost Cities generation.
Physical terrain and city construction have their own
[acceptance record](PHASE4_CITY_ACCEPTANCE.md), including the completed shutdown
correction gates; connected infrastructure retains the later Phase 4 subphases.
Country tests alone do not certify generated cities.

### Expanded Hunter careers, relationships and organizations — completed 0.5 scope

The 0.5 release extends the retained native systems with persistent life, civic,
commerce and organization records. Its exact-source verification and immutable
release are recorded above. Physical city, building and transportation generation
remain Phase 4. The accepted requirements below remain the regression contract.

| Subphase | Accepted scope |
|---|---|
| 3.1 | Persistent Hunter identities, personalities, ambitions and personal history |
| 3.2 | Awakening career decisions, licensing, registration, evaluation and reassessment |
| 3.3 | Autonomous training, specializations, instructors, mentors and Hunter academies |
| 3.4 | Careers, daily routines, finances, retirement and generational replacement |
| 3.5 | Relationships, memories, families, friendship, romance and rivalries |
| 3.6 | National Hunter Association departments, laws and international licenses |
| 3.7 | Autonomous guilds, recruitment, contracts, leadership, politics and independent careers |
| 3.8 | Reputation, titles, public rankings, fame, media and information secrecy |
| 3.9 | Rogue Hunters, criminal groups, intelligence brokers, investigations and warrants |
| 3.10 | Autonomous parties, raid preparation, teamwork, rescue and solo authorization |
| 3.11 | Hunter economy, specialist professions, commissions, auctions and sponsorships |
| 3.12 | Society events, elite councils, private security, managers, insurance and memorials |
| 3.13 | Persistent offscreen Hunter and organizational simulation (shared with Phase 8) |
| 3.14 | Countries, governments, diplomatic relationships and national policies |
| 3.15 | International recruitment, migration, cooperation and regional progression |

Maintain the native SLR/SLHS Hunter identity and progression contracts; reuse
verified native systems where possible. An awakened civilian need not become
a combat Hunter. Registered Hunters may pursue solo or guild careers,
instruction, research, professional noncombat work, Association service or
retirement. Personalities may combine ambition, caution, heroism, greed,
loyalty, independence, competitiveness and other traits, influencing risk,
career goals, training and party compatibility. Persistent relationships and
memories arise from actual interactions, rescues, betrayals, competitions,
shared missions and daily life. NPCs pursue their own objectives independently
of the player. Families and generational replacement must be bounded, persistent
and consistent with existing NPC identities.

National Hunter Associations handle registration, rank evaluation, research,
gate administration, investigations, emergency response, medical recovery,
training and intelligence. Support international license recognition,
configurable national rules for public power use and property damage, and
cooperative emergency response. Preserve optional guild membership and solo
raiding; career progress, purchases and travel cannot require guild membership
as a blanket rule. Guilds autonomously recruit, negotiate contracts, pay members,
develop raid teams, secure access to gates, buy equipment, open regional
branches, compete, merge or disband, and replace leaders. Add internal
promotions, leadership disputes and succession without duplicate guild owners.

Official rank, actual strength, demonstrated ability, public reputation and
private information must remain distinct. Public records may include registered
rank, affiliation, disclosed achievements, titles and verified discoveries.
Actual strength and undisclosed abilities are estimates derived from witnessed
or reported events, never omniscient reads of private player state. Preserve
the secrecy of the unique System and hidden potential. Support concealment,
anonymous activities, rumors, investigative follow-up and national/international
leaderboards for recorded Hunter, guild, raid, rescue, solo and competition
achievements. News reflects actual world events rather than automatically
revealing private discoveries.

Support ordinary and high-end Hunter markets, rare-item auctions with real
NPC bidding and ownership transfers, sponsorship offers from companies,
optional personal managers for contracts/appointments, insurance, commissions,
private security and intelligence brokers. Specialists include blacksmiths,
enchanters, alchemists, equipment engineers and artifact/dimensional researchers;
their expertise, materials, reputation and actual work determine the equipment
they can produce. Master specialists may make exceptional commissions or
discover rare designs, but not automatically generate unlimited legendary
equipment. Countries may specialize in particular industries. Use the shared
economy and item ownership records.

Rogue Hunters, illegal guilds, black markets, corruption, secret research
organizations, bounty contracts and investigations are optional simulated
society activities, with coherent consequences and configurable intensity.
Maintain regional and international warrants, elite Hunter councils, memorials
and records of retired/deceased Hunters. Dynamic events include important
awakenings, re-evaluations, guild recruitment competition, leadership losses,
failed raids, rescue missions, public discoveries, rivalries, migration and
national emergencies. Use persistent event histories and bounded probabilities,
not artificial constant crises or world-wide scaling to the player.


### Phase 3.16 — Advanced Hunter Society Simulation — planned

**Accepted expansion, not implemented or verified.** The verified Phase 3.1–3.15
baseline remains complete within its published alpha boundaries. Build on its
native identity, population, power, progression, commerce, civic, life and
country authorities instead of introducing a competing simulation. The default
direction for new Hunters & Gates worlds is an original, living Hunter Society
inspired by the setting, not a replay of the manhwa storyline.

| Workstream | Accepted scope |
|---|---|
| 3.16.1 | Seeded original hunters, civilians, guilds, institutions, national-level hunters and world history; no canon characters by default |
| 3.16.2 | Ordinary human growth distinct from the unique player System; internal compatibility counters, experience, mastery, ambition and natural potential |
| 3.16.3 | Autonomous guild competition, politics, recruitment, leadership, mergers, bankruptcy, monopolies, rivalries and configurable conflict |
| 3.16.4 | Regional supply and demand, finite inventories, prices, trade, procurement, transport dependencies and specialist careers |
| 3.16.5 | Academies, advanced curricula, examinations, certifications, graduation, mentorship and career placement |
| 3.16.6 | Specialist craftsmanship, famous artisans, exceptional commissions and original equipment design discoveries; agents negotiating contracts and salaries |
| 3.16.7 | Autonomous Association/government decisions, international cooperation, summits and national/international tournaments |
| 3.16.8 | Dynamic public news, interviews, breaking reports, archives, rankings, legendary achievements and historical/generational change |
| 3.16.9 | World-creation controls, migration, privacy, stable persistence, bounded offscreen simulation and exact-source acceptance |
| 3.16.10 | Advanced autonomous raid and tactical simulation: contextual risk, preparation, encounters, individual capabilities, rescue/retreat, physical/offscreen handoff and conserved outcomes |

#### Original world generation and persistent identity

- Default new-world mode generates original identities, names, appearances
  (using compatible, licensed appearance assets), personality traits, backgrounds,
  ambitions, careers, classes, awakening ranks and powers. Generate original guild
  names, leaders, members, reputation, alliances, rivalries and political
  relationships. Include rare S/SS/SSS/EX/X and national-level Hunters,
  independent Hunters and optional rogue organizations. National-level status
  is a distinction, not an automatic new rank or player-only System grant.
- Audit the native SLR/SLHS bootstrap, canonical roster, initial history,
  special vessels, replacement factories and hard-coded character references
  before changing them. Prevent canon identities and storyline events from
  entering an opted-in original world through initial creation or subsequent
  replacement/spawn paths, while preserving native role, combat, quest and
  service contracts. Keep generic mechanics and existing powers; do not require
  named manhwa characters to fill functional roles. Retain existing worlds'
  identities and progress; any legacy/canon option must be explicit and
  separately verified, not the original-world default.
- Persist a world-specific society seed and generation version, stable native
  UUIDs, ownership and organization references; use the saved seed for
  deterministic initialization and persist resulting records. Same seed and
  configuration/version should reproduce initial society; different seeds
  should produce meaningfully different rosters, rank/class distributions and
  histories. Never regenerate saved people, guilds, relationships or initial
  history on launch, reconnect or configuration edits.
- Generate plausible age-appropriate founding histories, rivalries, historical
  gate disasters, awakenings and legendary achievements, clearly identified
  as pre-world history. Do not use fictional historical events to manufacture
  actual post-start raid completions, spendable rewards, items or evidence.
  Initial and later rankings derive from the actual saved population and
  disclosed records; no hard-coded canon or sample leaderboard rows. Distinguish
  registered rank, publicly estimated strength, reputation and private power.
- NPCs must be real persistent simulated people, not names on a leaderboard:
  train, awaken/reawaken, form parties, raid and earn rewards, buy/commission/
  upgrade equipment, join/leave/create/manage guilds, develop relationships,
  trade, recruit, compete, gain reputation, get injured, retire, die and be
  succeeded. Apply ordinary eligibility, resources and native outcome checks.
  Do not force progression, victory or recruitment around the player.

#### Ordinary Hunters versus the unique System

- Only the player has the unique System and the planned path beyond the
  human X Hunter-rank ceiling toward God. Ordinary Hunters have no in-world
  RPG level, XP meter, System quests, stat allocation or limitless progression.
  They can improve through earned physical training, combat experience,
  technique/ability mastery, equipment and rare authorized reawakening,
  limited by fixed natural potential and unlocked capacity. Reawakening unlocks
  capacity, not free strength. Power mastery stages, Hunter rank and national
  distinction are separate; follow Phase 2.5 power ownership/rarity rules.
- Preserve native XP/level fields internally if required for SLHS compatibility,
  rewards, AI or persisted profiles. Treat them as implementation counters,
  not evidence of System access; audit their consumers and replace or adapt
  their public/admin presentation with experience, mastery, registered rank and
  permitted power measures. Any ordinary-Hunter admin controls must remain
  owner-authorized and not expose private values through public packets.
  Keep earned progression, native balances, save migration and idempotent awards
  intact; do not introduce a second XP award loop or delete existing progress.
- Registration/reassessment controls the public registered rank. Hidden potential
  and the unique System remain private, and powerful NPCs can rival the player
  without secretly receiving the player's System or auto-scaling to player power.

#### Functional expansion across the eight Society pages

The left column describes the verified Phase 3 baseline (see
[SOCIETY_GUIDE.md](SOCIETY_GUIDE.md) and
[PHASE3_VERIFICATION.md](PHASE3_VERIFICATION.md)); the right column is planned
functional depth, not a visual redesign or a claim of implementation.

| Page | Existing foundation | Planned expansion |
|---|---|---|
| Society | Native guilds, recruitment, succession, regional offices and country relations | Original society generation, deeper guild politics, competition, wars, mergers, insolvency, monopolies and autonomous decisions |
| Hunters | Persistent personalities, memories, relationships, careers, training, rare reawakening, retirement and bounded adoptive families | Ordinary human progression presentation, individual goals/ambitions, career planning, recruitment and generational changes among elite Hunters |
| Academies | Paid training, instructors, mentors, students and specialties | Advanced programs, enrollment prerequisites, exams, certifications, graduation and career placement; physical campuses in Phase 4 |
| Market | Actual item auctions, NPC bids, settlement, claims and refunds | New equipment, ores/crystals from Phase 6, regional stocks, supply/demand and pricing, international trade and supply chains |
| Services | Commissions, blacksmithing, enchanting, alchemy, escorts, managers, sponsorships and insurance | Specialist craftsmanship/reputation, unique inventions and commissions, agents negotiating contracts/salaries and physical service businesses |
| Association | Nine departments, licensing, evaluation, investigations, warrants and international recognition | Autonomous governance, departmental decisions, diplomacy and summits, emergency cooperation and physical headquarters |
| News | Recorded events, memorials, public achievements, standings and raid challenges | Detailed articles, interviews, breaking news, historical archives, famous Hunters and historical changes in rankings |
| Policies | National laws, licensing, crime, family options and international recognition | Original-world controls, configurable economic/political behavior, simulation intensity and owner-authorized policy choices |

Guild conflicts and economic competition must arise from actual goals, gate
rights, treasury, contracts, diplomacy and configurable legal consequences.
Support peaceful competition, legitimate consolidation and failure/succession;
do not force perpetual hostility or scripted wars. Bankruptcy/monopoly handling
must preserve item ownership, outstanding claims and contractual obligations.
Markets use finite items, resources, money and conserved settlements rather
than conjured supply or inflationary rewards. Tie production to available
materials, recipes, expertise, time and demand; master specialists can discover
exceptional designs and accept finite commissions, not mint unlimited unique
gear. Managers/agents negotiate within authorized budgets and honor contracts.
Use the Phase 6 material/equipment registry rather than duplicate item owners.

Academy examinations, licenses, graduation and specializations require actual
earned training and approved assessments. Political decisions, summits and
international tournaments use existing policy, eligibility, treasury and
recorded-outcome authorities (tournament gameplay remains Phase 5). News
can describe verified events and declared interviews/rumors with appropriate
provenance and uncertainty; never expose hidden stats, confidential family
records, the player's System or fabricated post-start achievements.

#### Emergent stories and world-creation controls

Allow autonomous events to produce consequences instead of imposing a fixed
campaign. Example: a guild leader dies in a failed high-threat/Omega Gate raid,
triggering actual succession, possible dissolution, recruitment competition
and new opportunities for independent Hunters or the player. An unknown Hunter
may experience an eligible rare reawakening and later become a rival. A
world's strongest Hunter may retire, die or be surpassed. These are examples
of conditional outcomes, not mandatory scripts or pre-awarded victories.
NPCs and organizations continue evolving during ordinary in-world time even
when the player focuses solely on gates; singleplayer time stops when closed.

Add owner-authorized world-creation options, with safe validation and
persisted defaults:

| Setting | Proposed initial choices |
|---|---|
| Society generation | Original procedural society (default); explicit legacy compatibility mode only if supported |
| Society seed | Separate optional seed; otherwise derive deterministically from world seed |
| Starting Hunter population | Small 1,000; Normal 3,000; Large 10,000; Massive 50,000 (targets subject to workload validation; not a promise of supported sizes) |
| Starting history | First Awakening (new gates); Developing (early guilds); Established (mature society); Veteran (decades of history) |
| Dynamic progression | Enable/disable earned NPC growth |
| Permanent NPC deaths | [NPC Hunter deaths are always permanent](ALPHA3_LIVING_CITIES.md#hunter-deaths-and-player-recovery). Any configurable behavior applies only to other NPCs. Preserve legacy save data. Players respawn at the nearest safe, operating hospital. If none qualifies, use a safe home the player can access, then a protected public spawn. |
| Dynamic guild formation | Enable/disable creation; preserve existing ownership |
| Procedural world events | Configurable frequency/intensity, including optional conflict and crime |
| Exceptional NPC awakenings | Enable/disable eligible rare outcomes within human limits and Phase 2.5 policy |

The starting-history selector is exposed by 3.16.9; its era definitions,
historical milestones and narrative consequences are specified in Phase 3.17.
Both use the same persisted world configuration and history authority.

These options are design targets; defaults, bounds and interactions must be
validated against native population and save rules before release. Preserve
existing safe crime/challenge defaults. History presets affect initial social
maturity, not actual elapsed player progression. Never reroll existing
characters, ownership or saved history when settings change.

#### Dependencies and acceptance

Phase 4 owns physical academies, guild headquarters/offices, Association
and rank-evaluation centers, blacksmith/enchantment/alchemy workshops,
equipment/crystal shops, auction houses, insurance/agent offices, hospitals,
research laboratories, public/private training facilities, arenas, news
offices and gate containment facilities. Coordinate with the city-generation
lane: attach buildings and NPC staff to these same stable organization IDs,
support real visits, work, training and purchases, and retain remote tablet
access without a duplicate transaction engine. Use verified licensed assets
and the shared placement pipeline; do not count an abstract organization or
generic Lost Cities building as a working specialized facility. Phase 6 owns
new material/equipment content; Phase 5 owns tournament gameplay; Phase 8
owns large-scale performance integration. These dependencies may be delivered
incrementally without blocking the original-roster and core progression work.

Offscreen people use lightweight persistent native records and bounded,
resumable world-cycle work; only appropriate nearby participants materialize
as entities. No forced chunks, duplicate presences, fabricated offscreen
outcomes, unearned rewards or wall-clock simulation while singleplayer is
closed. Preserve interrupted work, schema versions, owner permissions and
quarantine/recovery of invalid data. Benchmark configured sizes and loaded
populations; cap or disable presets that cannot meet measured tick, memory
and persistence budgets. The prior 48-loaded/1,024-offscreen test does not
certify 50,000 Hunters.

Require deterministic seed/configuration tests, different-seed variation,
absence of canon identities through bootstrap and replacement in original
mode, valid guild/role references, actual earned human growth and System
isolation, conserved inventory/finances, real academy/civic outcomes,
deferred public rank reassessment, privacy and no invented live news,
save/rejoin without rerolls or lost claims, migration of existing saves,
bounded multi-generation/long-run simulation, optional-dependency and
performance tests. Exercise all eight pages and new-world options in actual
rendered clients against their authoritative server state. Physical facilities
and transport retain their separate Phase 4 acceptance gates. Promote
through the existing exact-source, native, rendered-client, compatibility
and release gates; no roadmap entry alone counts as implementation.


#### Phase 3.16.10 — Advanced Autonomous Raid and Tactical Simulation (planned)

Expand native raid resolution into bounded expedition/encounter simulation for
unloaded operations and improve corresponding loaded NPC tactics. This is a
functional expansion of the existing Hunter Society, not a new population,
combat engine, dungeon generator or reward economy. See the preserved native
baseline in [NATIVE_ENCOUNTER_BALANCE.md](NATIVE_ENCOUNTER_BALANCE.md) and
[NPC_COMBAT_INTEGRATION.md](NPC_COMBAT_INTEGRATION.md). The currently released
native team-power checks remain in effect until a compatible replacement passes
all gates. Do not present this specification as existing gameplay.

| Lane | Scope |
|---|---|
| 3.16.10a | Audit native raid entry, independent/guild team selection, gate ownership, deployment, completion/failure, physical instance and reward hooks; define single authoritative operation lifecycle |
| 3.16.10b | Hunter capability and role model, enemy/environment profiles, uncertain scouting and contextual raid risk; replace sum-of-power dominance |
| 3.16.10c | Autonomous recruitment, leader/role assignment, planning, supplies, preparation, access, travel and support contracts |
| 3.16.10d | Deterministic bounded encounter simulation with individual decisions, ability synergy, resource/condition tracking, enemy tactics and boss phases |
| 3.16.10e | Adaptation, morale, communication, rest, withdrawal, casualty recovery, rescue, reinforcements, gate-break and partial/failed outcomes |
| 3.16.10f | Single-authority physical/offscreen transitions, persistence, replay-safe native settlement, observed reports and UI exposure |
| 3.16.10g | Comparative balance, scripted scenario tests, actual native/live combat checks, long-run population and performance acceptance |

**Strength assessment, not a universal power threshold.**

Use the [Alpha 3 Association roster rules](ALPHA3_LIVING_CITIES.md#gate-raid-requirements)
when selecting an authorized party. Assess combat risk separately.

- Preserve Hunter ranks, registered assessments, existing gate threat/rank API,
  innate power, fixed human potential and the unique player's System. Keep
  numeric power and optional combined strength as approximate planning,
  balancing and legacy compatibility statistics, not the sole determinant of
  success. Neither an A-rank label nor a large sum of weak participants proves
  the ability to defeat a particular enemy.
- Audit every native hard team-power gate and downstream consumer before
  changing it. Replace hard aggregate-power requirements in supported raids
  with contextual risk assessment and lawful, configurable Association/guild
  admission rules. Preserve genuine ownership, licensing, gate availability,
  party limits, equipment/readiness and other verified native safety contracts.
  Do not bypass native authorization or silently weaken unsupported encounters.
  Dangerous legal raids may proceed with explicit warnings/appropriate informed
  decisions; NPCs consider personal risk and may refuse a plan.
- Permit viable solos, unconventional squads and specialized teams; never
  require a tanker/healer or a fixed number of every class universally.
  A powerful solo hunter may outperform an uncoordinated group; a weaker team
  with the right counters may outperform a numerically stronger team. Do not
  guarantee the weaker team wins or scale enemies to the player.
- Estimate risk from individual offense, defense, speed, perception, endurance,
  range, mobility, control, support, training, combat experience, available
  power-family abilities/mastery, equipment quality/durability and condition.
  Derive capabilities from authoritative native data and reviewed ability
  metadata, not a duplicate RPG stat allocation or XP system. Distinguish
  approximate intelligence from actual private combat capability. Native NPC
  fatigue, cooldowns and existing resources remain authoritative; do not invent
  a second NPC mana pool. Assess survivability, objectives and ability matchups
  separately from damage output. Return explainable risk bands and uncertainty,
  rather than false exact success percentages from incomplete intelligence.
- Enemy profiles use actual registered gate/monster content: anatomy, attacks,
  defenses, armor, resistances/weaknesses, mobility, range, senses, crowd
  behavior, regeneration, summons, threat targeting and boss phases where
  supported. Environmental profiles account for layout/choke points, cover,
  visibility, hazards, isolation, escape routes and objective deadlines. Use
  reviewed data adapters for real content; unknown mechanics are explicitly
  unsupported or conservatively approximated, never silently treated as a
  verified physical encounter. Phase 6 owns new gates/monsters/boss content.

**Autonomous expedition preparation and command.**

- Discover or receive legitimate gate reports; verify ownership/permits and
  reserve exactly one existing operation. Scout and identify threat estimates,
  enemy types, environmental conditions and possible escape routes; intelligence
  can be incomplete, outdated or wrong. Only lawful observed discoveries
  become public. Hidden boss traits and undiscovered locations are not
  automatically revealed through the tablet or used as omniscient NPC knowledge.
- Recruit available independent/guild hunters by fit, contracts, finances,
  residence/travel eligibility, prior teamwork, risk appetite, goals, fatigue,
  injuries and resources. Respect current commitments; no duplicate concurrent
  deployments, forced recruits or fictitious availability. Select a capable
  leader, deputy and mission-dependent combat, reconnaissance, support,
  extraction and reserve assignments. Roles are tactical, not new permanent
  classes; a hunter may cover several when their actual abilities allow it.
- Compare candidate strategies and risk/expected cost rather than always
  selecting highest total power. Use personality, caution, ambition,
  confidence, leadership, reputation, relationships, communication and trust
  to shape choices; do not force irrational suicidal behavior or unavoidable
  scripted betrayals. Reserve actual owned gear, consumables, budget, transport
  and optional medical/support contracts. Purchase only available finite stock
  through the existing economy. Phase 4 physical travel/gate access is a
  dependency; abstract travel must honor distance, access and elapsed world
  time without teleporting a physical hunter or forcing chunks.
- Persist a mission plan: objective, operation/gate ID, participant IDs, roles,
  strategy, known intel, risk limits, planned supplies, reserves, evacuation
  route and fallback leader. Plans may be revised by actual decisions after
  new information. Unavailable supplies or recruits can delay, resize or
  cancel a plan without granting rewards.

**Encounter-by-encounter simulation.**

Use a persistent expedition state machine, for example: discovered -> planning
-> assembly/travel -> entry -> exploration/scouting -> encounter -> reassessment
-> boss/objective -> extraction -> settlement/recovery. Retreat, rescue,
reinforcement, abandonment, gate break, death and cancellation are explicit
branches rather than automatic success/failure flags. Consume real world time
and finite actions/resources; multiple encounters may take multiple native
cycles. Supported gates need a shared content descriptor for encounter groups,
boss/objective requirements and relevant environment, not an invented live
Minecraft dungeon layout. Seed abstract scenario generation by stable world
and operation identities, and persist generated scenario/progress. Real
physical instance geometry, enemies and observed results take precedence
whenever the native instance is authoritative.

- Resolve combat in bounded turns or tactical phases, not one total-power
  comparison and not a full per-tick physics/animation simulation. Track
  individual positions/zones (front, backline, cover, flank, separation),
  target, health, condition, fatigue, cooldowns, ammunition/consumables,
  equipment wear and status effects as supported by authoritative data.
  Apply the actual ability's capability, cost, cooldown, target constraints,
  effect/duration, mastery and matchup tags. Reuse the loaded combat decision
  policy and common effect metadata where possible; abstract outcomes must
  not execute physical-only world effects or pretend to have played animations.
- Choose actions by current threat, role, objectives, visible intel, available
  resources and tactical situation: scout, attack, defend, dodge, interrupt,
  draw aggro, protect an ally, heal, shield, support, cleanse, reposition,
  focus fire, kite, crowd control, disengage or recover. Do not implement a
  separate set of unrestricted powers; only the hunter's earned abilities
  and compatible native equipment/actions may contribute. Area effects,
  immunities, range, friendly protection and target eligibility remain
  respected. Utility, support and defensive abilities matter alongside DPS.
- Enemies make bounded choices consistent with their actual traits and phase:
  pressure exposed hunters, counter repeated tactics, swarm, disengage,
  ambush or use supported special mechanics. Terrain and objectives change
  action utility. Simulate relevant encounters in sequence, with health,
  fatigue, damage, broken gear, consumables, deaths and elapsed time carried
  forward. No free full recovery between fights; rest costs time and cannot
  be performed when unsafe. No generic instant boss victory from rank,
  arbitrary superiority bonuses or endless damage sponge fights.
- Teamwork can improve protection, communication, timing and combo
  effectiveness, and rivalries/poor leadership can impair coordination.
  Model morale from danger, casualties, experience and leadership, with
  bounded effects; individuals may warn allies, break formation, refuse an
  order, protect a teammate or retreat. A lost leader triggers actual deputy
  succession or disorganization, not automatic party annihilation.
- After an encounter, reassess remaining supplies, injuries, opponent intel,
  fatigue, morale, escape options, gate stability and mission progress.
  Permit continuing, changing formations, retreating, resting, using support
  items, abandoning an optional objective, requesting aid or evacuating a
  casualty. Requests create actual eligible/resourced rescue or reinforcement
  commitments with communication/travel time; aid is not guaranteed to arrive.
  No unlimited rescues, repeated heal loops or unexplained instant extraction.

**Outcomes, consequence chains and authority.**

- Distinguish completed objective, verified clear, partial progress, orderly
  retreat, emergency extraction, failed raid, cancellation, missing/rescued
  hunters and casualties. A boss defeat is a gate clear only when the native
  objective/completion contract says so. Support incapacitation or lasting
  injury only through compatible condition/recovery rules; preserve existing
  mortality policy. Fatalities, recovery, lost/retained gear, outstanding
  expenses, salvage and rescue outcomes must follow committed events.
- Integrate gate deadlines, break risk, rescue requests, containment and
  civilian emergencies with the existing gate and civic authority, and
  Phase 4's future physical emergency response. Only committed operations
  may generate guild financial consequences, succession, fame, investigation,
  insurance or news. Optional investigations after failure and debriefs
  should attribute actual known decisions and outcomes, not fabricate guilt
  or publish secret powers. No rewards for cancelled/aborted activities
  beyond verified eligible partial-work rules.
- Preserve native party, deployment, hunter, guild, inventory, gate,
  progression and completion/failure owners. One stable operation ID plus
  sequenced encounter/action/settlement IDs; persist random state or
  deterministic event keys, participant reservations, pending actions,
  consumption, recovery, partial loot and completion state. Replaying a
  tick, callback, save or reconnect must not spend supplies twice, reroll
  casualties, respawn a defeated boss, duplicate items, pay rewards twice
  or create extra XP/levels. Keep the existing native historical/reward
  contracts for successful and failed raids and explicitly migrate/reconcile
  any changed partial-outcome contract. Use finite owned inventory/treasury
  and native loot tables, not parallel item/gold/XP systems.
- While an operation is abstract, advance only its authoritative saved
  expedition state. When actual live combat is active, the native physical
  dungeon/AI owns encounters and commits observed events; abstract resolution
  cannot run concurrently or overwrite physical casualties/loot. Define a
  verified handoff at supported safe checkpoints, preserving participant
  identity, enemies/objectives, current condition, costs, loot and remaining
  time. If equivalent physical materialization or reconciliation is not
  supported, defer the transition or keep that operation in its existing
  native authoritative mode; never generate a second copy or invent a
  precise physical scene from an abstract summary. Player joins/leaves,
  unloading, death, disconnect and save/reload must not reset the operation
  or resurrect someone. No forced chunks or simulation while the
  singleplayer world is closed.
- Extend existing Guild, Operations, Emergency, Hunter, Association, News
  and Tablet views with authorized scout reports, role composition, known
  strengths/weaknesses, risk and confidence, planned supplies, raid phase,
  elapsed time, distress/rescue requests, casualties, retreat/clear outcome
  and debrief. Provide inspectable reasons for recruitment, risk rejection
  and major tactical decisions where appropriate. Public data is limited
  to disclosed reports/registered information; private potential, personal
  powers, secret intel and unique System data stay protected. Debug tools
  may expose diagnostic state only to authorized owners; not a second
  transaction/command authority.

**Performance, sequencing and acceptance.**

Implement incrementally: audit and deterministic scenario model; preparation
and contextual risk; low-rank abstract encounters; supported ability/enemy
matchups, bosses, injuries/rescue; then physical handoffs and higher threats,
UI/long-run performance. Keep existing live/native behavior for unsupported
gates and old worlds until tested, and version/migrate in-progress operations
without losing rights, participants, costs or rewards. Phase 2.5 supplies
reviewed family/mastery and casting metadata; Phase 4 owns physical sites,
movement, emergencies and access; Phase 6 owns new encounter/content assets;
Phase 8 owns large-scale integration. Do not block these independent lanes
or claim full physical raid parity from abstract tests.

Schedule due operation work through the shared server-thread world-cycle
scheduler with bounded per-tick time/work, encounter sizes, participant counts,
queue sizes and adaptive detail. Near/active raids retain physical simulation;
distant routine raids may use coarser tactical phases with the same conserved
outcomes. No unlimited nested simulation, forced terrain generation, full
offscreen pathfinding or wall-clock catch-up. Persist backlogs/fair cursors,
report capacity limits, and defer rather than discard due outcomes. A numeric
power comparison may support cheap scouting or candidate ranking, not
silently replace the new encounter authority for supported operations.
Benchmark active raids and wider world populations on representative hardware;
50,000 stored hunters are a target, not 50,000 simultaneous combat entities.

Require unit/property tests and native integration tests for: same-power
different composition and enemy matchup outcomes across deterministic scenario
sets; capable solo, unconventional team and failed overconfident high-power
team; incomplete/false intel; role and power synergy, counters, cooldown and
fatigue/resource conservation; rest, retreat, leader loss, injury, death and
rescue with and without aid; scarce equipment and funds; objective/boss
conditions and gate deadlines; unsupported-ability fallback; no duplicate
participants or overlapping commitments; deterministic checkpoint/reload,
retry/replay protection, old-world migration, corruption quarantine;
physical/abstract handoff and native reward conservation; authorization and
information redaction; bounded work/fairness with many simultaneous raids.
Compare aggregate failure, casualty, retreat, clear and economy rates with
the native baseline and supported live-combat fixtures to tune credible
balance. Do not require a particular weak team to win every seeded fight or
claim exact live/abstract equivalence from scripted examples. Test actual
Minecraft encounters, rendered UI, ordinary play, save/rejoin and full
compatibility before promotion. Native Phase 3 verification is the preserved
baseline, not proof of the new mechanics.


### Phase 3.17 — Dynamic World History and Story — planned

**Accepted scope, not implemented or verified.** Build an original, emergent
world history on the Phase 3.16 society rather than a fixed replay of the
manhwa. The player participates in the world's story but is not its only
source of change. The native SLR System remains the unique player's progression
owner; ordinary Hunters retain their human growth limits and independent goals.

| Subphase | Accepted scope |
|---|---|
| 3.17.1 | Starting-era selection and consistent initial world state |
| 3.17.2 | Seeded procedural pre-world history and persistent chronology |
| 3.17.3 | Event-driven historical milestones and transitions between eras |
| 3.17.4 | Legendary Hunters, historical figures, achievements and succession |
| 3.17.5 | Dynamic rivalries, alliances, competition and conflicts |
| 3.17.6 | Emergent story arcs and optional event-linked player objectives |
| 3.17.7 | Player reputation, legacy and lasting historical impact |
| 3.17.8 | Historical archives, news, monuments and memorials |
| 3.17.9 | World crises, recovery and long-term consequences |
| 3.17.10 | Integration with the independent Monster Society Engine |

#### Starting eras and historical initialization

Expose the same owner-authorized starting-history setting defined in 3.16.9.
These are different world beginnings, not different player levels or guaranteed
story outcomes. Derive the initial state from the saved society/world seed and
generation version. Use age-appropriate rosters, organization maturity, actual
initial resources and compatible infrastructure; do not regenerate saved
people, possessions or historical records after world creation.

| Starting era | Intended initial state |
|---|---|
| First Awakening | A modern civilian world at the emergence of gates and awakened humans. Hunter-specific institutions, careers, licensing, guilds, equipment industries and experience develop from early conditions through actual events. |
| Developing | Early guilds, developing Associations, initial training programs, specialist businesses and emerging national competition. |
| Established | A mature Hunter society with established guilds, academies, functioning markets, experienced Hunters and recorded public rankings. |
| Veteran | Decades of pre-world Hunter history, generations of Hunters, veteran organizations, past disasters, legendary achievements and their surviving consequences. |

First Awakening must not erase ordinary modern cities, transport, governments
or civilian services just because Hunter-specific institutions are young.
Phase 4 supplies compatible physical infrastructure; new Hunter facilities
become available according to actual organizational development. Later eras
may start with appropriate existing Hunter facilities and institutions.
No preset awards the player past raid clears, strength, money or equipment,
and initial NPC resources must obey the existing initialization and ownership
rules. Historical backstory is explicitly distinguished from post-start live
events and cannot mint native rewards or fabricate actual raid evidence.

#### Event-driven world development

- Record the first verified awakenings and exceptional rank assessments,
  formation of guilds and Associations, breakthroughs in craftsmanship,
  major gate disasters, meaningful alliances and other historical milestones.
  Their occurrence and order depend on actual eligible conditions, not a fixed
  calendar or a mandatory victory. A milestone is recorded only once per
  defined scope, with a persistent event identity and in-world date.
- Era transitions reflect meaningful social development, including independent
  regional differences, rather than automatically granting all regions the
  same infrastructure or strength. Do not force universal progress on a
  particular date. Exact thresholds are a balancing and verification task.
- Persistent stories may connect several genuine events: a failed raid, a
  guild leader's death, succession or bankruptcy, competing recruitment,
  subsequent investigations, and recovery. Independent Hunters, civilians,
  guilds and governments can act without the player's involvement.
- Legendary status and the player's legacy derive from recorded achievements,
  recognized reputation, discoveries and sustained consequences. Other Hunters
  may become legends, retire, be surpassed or die. Preserve the distinction
  between public recognition, registered rank, private potential and System
  access. Do not guarantee that the player is the first or strongest Hunter.
- Offer optional contextual opportunities through existing Society, news,
  contracts and native System interfaces where compatible. Respect what each
  actor actually knows, voluntary participation, eligibility and authorized
  rewards. Do not manufacture conflicts, raids, victories or progression to
  satisfy a predetermined narrative.
- Academies may preserve and teach universal combat, physical conditioning,
  raid tactics, teamwork and other compatible expertise. Power-specific
  techniques require the student's actual compatible awakened family and
  normal mastery requirements. Teaching never grants an unrelated or
  unavailable supernatural power; copying, dual awakening and fusion remain
  governed by Phase 2.5.

#### Shared history, crises and consequences

Use bounded, persistent event records with stable source IDs, affected
identities, causal references, in-world dates and disclosure/provenance rules.
The history layer observes committed authoritative outcomes; it does not own
a second economy, progression, raid resolution, NPC roster or simulation clock.
Deduplicate observations after save/rejoin and keep pre-world backstory,
verified reports, rumors and private information distinct. Archives may
summarize older records without losing required causal and ownership evidence.

Connect public news and archives to recorded events. Memorials and monuments
must refer to actual eligible historical records, use the Phase 4 placement
and property rules, and avoid silently modifying existing player builds.
Integrate Phase 5 competition results, Phase 6 equipment discoveries and
world-class threats, Phase 7 public communications and Phase 8 bounded
simulation when those systems are available.

The separate Monster Society Engine retains ownership of its species,
populations, resources, development and territorial expansion. Once its
physical encounters and invasions are verified, publish actual gate ecology,
threat escalation, conflict and recovery outcomes into the shared chronology.
Human and monster societies may develop at different rates. No forced war,
mandatory invasion, scripted human victory or fabricated historical encounter.
Keep optional monster-engine absence safe; neither system requires a second
copy of the other's entities, rewards or territory.

#### Acceptance and implementation order

Begin with the Phase 3.16 original roster and one persisted starting-era
contract; then add the authoritative event/history layer, milestone evaluation
and public presentation. Connect dependent gameplay lanes incrementally.
Verify each starting preset, reproducibility and different-seed variation,
event-driven rather than date-forced transitions, independent NPC outcomes,
correct compatible-power training, player opt-out, news privacy, causal
consistency, no invented rewards, save/rejoin without duplicate or lost
events, existing-world migration and bounded multi-generation performance.
Test actual world-creation selection and history/news interfaces in a
rendered client. Treat unimplemented Phase 4–8 and Monster Society hooks
as dependencies, not evidence of finished story gameplay.

## 4. Living world and gates — city foundation accepted; later subphases planned

Modern cities, hunter registration, guilds, contracts, raids, rescue/extraction,
gate breaks, emergency response and reconstruction. Use existing structures and
mods where verified; avoid puzzle-dependent dungeons. Persist offscreen outcomes
and NPC identity. Singleplayer world time stops while the game is closed.

Keep native dungeon content and identify overlapping campaign/skill/guild systems
before integration. Death/injury, replacement hunters, recruitment and recovery
must let society continue without making individual lives meaningless.

### Phase 4.1 city foundation — accepted development implementation

The optional adapter for pinned Lost Cities `1.21-8.4.8` connects native city
generation to the existing country, capital and regional-site records. Its
**Physical cities** creation option defaults to **Off** and is available only
with the supported optional runtime. Applying it to a new world stages the
country settings and city choice for that exact world path and owner. The server
binds the native profile before generation and persists the approved geometry.
Existing worlds have no retrofit toggle, and a missing or invalid activation or
changed geometry cannot silently enable generation.

The first profile disables native decay, random extra cities, highways and
railways while retaining native building generation and local hierarchical
streets inside eligible city chunks. Those local streets do not establish a
connected road graph or transport service. The implementation and exact dependency
boundary are described in [LOST_CITIES_ADAPTER.md](LOST_CITIES_ADAPTER.md).

The implementation combines the [bounded initial terrain survey](CITY_TERRAIN_POLICY.md)
with the [coordinated native construction policy](CITY_GENERATION_POLICY.md).
New opt-in worlds save schema 3: complete native structure decisions and original
terrain anchors precede canonically ordered native FEATURES operations. Foundations
fill unsupported gaps below actual native floors; scoped construction protection
prevents later natural features from damaging them. Failed partial generation is
quarantined before reuse. Existing schema-1/2 worlds retain their saved policies,
and rejoining a schema-3 world never repeats its terrain survey.

The corrected implementation at `a2b989f82ea0d0be497743e4dfc4dc4d6af3fe64`
passed the full
[branch-head workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737612427),
the [PR workflow](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626510)
at checkout `5f300a96330d21af8e595a697c87c11575ddd065`, and
[active-pack compatibility](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626589).
Both tested sources have tree `e237a56f17df5f16c4f9133f63f5139333cc422e`.
The evidence includes 227 Python tests, 203 Java unit tests, 397 city-enabled native
tests, 366 native tests without Lost Cities, 242 tests without Hunter Society,
and 2,257 ordinary rendered-client checks with 287 screenshots.

At both tested sources, seed 9 passed 51 checks and 15 explicit FULL requests for
real creation, city generation and save/close/rejoin. All five sampled hashes
survived rejoin without a terrain resurvey. Complete floor-to-anchor support,
actual original-ground water and the unchanged outside sample passed. Seeds 3
and 23 each passed all 98 full-height block-ID hash/count/native-metadata
comparisons across two independently created worlds with reversed request/discovery
orders and exactly 196 explicit FULL requests. Complete selected city footprints
and their one-chunk rims were physically audited without extra fixture requests.
All six head/PR city artifacts passed their exact-source validators and recorded
both normal server closures, with no watchdog failure.

The earlier complete pass at `f850c51b658d1b273120e8f1888d1b00a6d98e7c` remains
historical. Repeated final runs at `6f3c795f30bffc667a3f2e74a4423186fe95a596`
and its PR checkout exposed a native cache-lock inversion during early cleanup
and a native unload queue that did not yield. Those failures remain retained.
The corrected source above closes both gates through deferred native cleanup,
bounded unload passes and native executor progress; no seed, request manifest,
comparison threshold or watchdog deadline was weakened.
The [Phase 4.1 acceptance record](PHASE4_CITY_ACCEPTANCE.md) contains exact sources,
artifact digests, measured support/grade/water/structure results, screenshot review
and reproduction commands. Earlier failures remain in the terrain policy's
historical evidence, and the [first-generation proof](PHASE4_CITY_VERIFICATION.md)
retains its original source-specific meaning.

The accepted coast/river policy rejects or relocates sampled wet candidates and
supports admitted unsampled water from original terrain anchors. It does not
guarantee a physical city at every logical site or an admitted waterfront city.
Actual native slopes, neighboring grade changes and exclusions remain visible;
this acceptance does not imply uniformly flat streets or vehicle driveability.
Connected roads, vehicle trials, furnished services, civilian routines and public
transport retain their later subphases and acceptance gates. The active eight-mod
`0.5.0-alpha.3` pack remains unchanged by this optional development integration.

### Phase 4.2 gate access — development verification

The [gate-access implementation](PHASE4_GATE_ACCESS.md) adds temporary entry
permissions around the pinned native gate owner and raid transaction. Guild
masters can authorize independent Hunters; Association and government policies
use scoped permits. Rights bind the gate, dimension, recipient, actual entry
mode, current owner or civic mandate, and native expiry cycle. A singleton
player lobby still requires solo permission and native solo readiness.

Direct actions, native raid starts, party/finder requests and every human party
member are checked before new entry. Existing committed return travel remains
available after revocation or expiry. Ownership changes invalidate old grants,
and native payments, reservations, helpers, dungeon entry and rewards remain
with their original owners. The [exact native contract audit](PHASE4_GATE_ACCESS_NATIVE_AUDIT.md)
records the pinned APIs and the distinction between entry rights and the native
paid solo-power override.

This development work includes strict civic-save migration and `/huntergates`
controls. Its validation record distinguishes actual entry/payment and
save/reopen observations from instrumented completion boundaries. Autonomous
selectors conservatively skip restricted sites until candidate-specific
permissions can be evaluated. Physical facilities and broader autonomous
permit management retain their separate requirements. No release or active
pack pin is changed by this work.

### Phase 4.3 road topology — development implementation

The automatic road planner now persists a seed-stable graph bound to the saved
country/city geometry and frozen city admission. It records city junctions and
boundary entrances, regional/national corridors, actual shared national-border
anchors and explicit planned intersections. Raw local street hints come from
the exact pinned Lost Cities hierarchical planner without requesting chunks.
The optional city profile and existing physical-city schemas are unchanged.

Read-only `/hunterroads` status, city-list and route queries expose the saved
plan. Strict bounded NBT restoration preserves exact anchors and topology;
malformed/future data is retained and pauses road planning. Existing worlds
receive planning-only provenance. Countries changing names, laws or diplomacy
do not reroll their physical planning identity.

All corridors remain unsurveyed. Logical reachability is separate from city
admission, actual street joins, mainland membership and driveable routes.
Phase 4.4 construction and the later vehicle/transport gates remain required;
future facility access must use real reserved building/gate entrances. The
actual-client proof extends the city fixture with pre-spawn publication,
permission-zero production queries and exact save/reopen without new chunk
requests. See [the road-network guide](PHASE4_ROAD_NETWORK.md) and
[native street/highway audit](PHASE4_ROAD_NATIVE_AUDIT.md).

### Modern countries, cities and transportation — accepted scope

| Subphase | Accepted scope |
|---|---|
| 4.1 | Country territories, capital and regional city placement, qualified city imports and road integration |
| 4.2 | Gate ownership, raid rights, Association permits and independent solo access |
| 4.3 | Connected city street, regional, national and international road graph |
| 4.4 | Vehicle-friendly road construction, bridges, tunnels, intersections and border crossings |
| 4.5 | Vehicle engine evaluation (Automobility baseline; Immersive Vehicles alternative), ownership, dealerships, garages and parking |
| 4.6 | Road navigation, route planning and optional JourneyMap integration |
| 4.7 | Autonomous civilian/Hunter traffic, emergency transport and offscreen travel |
| 4.8 | Shared transportation acceptance gates: world generation, connectivity, operation, persistence and performance (applies to all following subphases too) |
| 4.9 | Licensed infrastructure asset library and automatic station, airport, port and terminal placement |
| 4.10 | Connected regional, intercity, international and urban railway infrastructure |
| 4.11 | Automated railway operations: native rail registration, stations, depots, fleets, routes and timetables |
| 4.12 | Buses, taxis, metro, ferries, passenger flights and emergency/private transport |
| 4.13 | Passenger demand, ticketing, transfers, travel UI and public transport economy |
| 4.14 | Civilian identities, households, employment, daily routines and businesses |
| 4.15 | Automatically generated furnished residences, luxury estates and purchasable properties |
| 4.16 | Private and public training facilities, functional equipment and automatic installation |
| 4.17 | Gate ecology, civilian disasters, evacuation, emergency services and reconstruction |
| 4.18 | Street addresses, freight and additional modern transport services |

Use the imported-city method in [master roadmap section 4.1](MASTER_RELEASE_ROADMAP_20261212.md#41-imported-cities-and-national-geography) for new physical cities. Validate Minecraft 1.21.1 and NeoForge 21.1.259 compatibility. Derive the road graph from surveyed city streets and prove each intercity connection. Add bounded links where needed. Keep city placement and national borders consistent with Phase 3 country records. Preserve original architecture and avoid damaged roads, unintended duplicate structures and changes to old saves. Older generator-specific implementation notes remain compatibility history.

### Connected road network and vehicle integration

**Every generated mainland city must have a continuous driveable road route to
its capital and to other mainland cities through the national/international
network.** This is network reachability, not a direct highway between every
pair. Connect separate landmasses where appropriate using driveable bridges,
tunnels or vehicle-compatible ferry transport; clearly distinguish any
intentional isolated locations or restricted/temporarily closed routes.

- Plan an authoritative, seed-stable road graph before affected chunks generate:
  international highways between countries/capitals, national highways,
  regional connectors, local city streets, and access routes to major gates,
  Hunter Association offices, guild headquarters, hospitals and emergency
  facilities. Add junctions, exits and sensible alternate routes; place
  checkpoints where roads cross national boundaries.
- Validate road-to-road joins at chunk boundaries, city entrances and
  intersections. Use physically traversable road surfaces, gradients, turning
  radii, clearances, bridge/tunnel entrances and parking access suited to
  the selected vehicle engine's collision and handling. Choose dimensions from actual
  representative vehicle tests, not arbitrary assumptions about the mod.
  Avoid sudden cliffs, missing segments, blocked lanes, excessive slopes,
  impassable water crossings and roads ending in buildings. Use terrain-aware
  routing and bounded generation; never destroy existing player builds to
  repair a route. Persist generated routes and safe migration policy.
- Automobility remains the planned baseline until an exact-version comparison
  with Immersive Vehicles is completed (see vehicle selection below). Pin and
  test the selected engine on the exact loader/pack before activating it.
  Reuse compatible slope/road blocks if appropriate; support ordinary player
  driving throughout the network. Plan dealerships, garages, parking lots,
  roadside service areas/rest stops and other vehicle infrastructure; integrate
  actual fuel/maintenance mechanics only if supported or intentionally added.
- Use the same graph for optional JourneyMap road/navigation integration
  (verify the API before selecting the implementation), travel distances,
  gate dispatch, route planning, border rules and emergency detours.
  Border controls must be configurable; countries' political access policies
  do not invalidate physical connectivity.
- NPC driving and civilian traffic require separate verified AI/vehicle
  integration; neither a vehicle engine nor its content packs alone establish
  autonomous drivers.
  Hunters and guilds travel to gates, civilians commute, and police,
  ambulances and evacuation vehicles respond to incidents. Simulate distant
  trips as lightweight records on the shared Phase 3 scheduler and materialize
  vehicles only near loaded areas. Prevent duplicate travelers, stuck traffic
  and unbounded entity/chunk-loading costs. Close the game to pause simulation.

### Vehicle selection, variety and ownership

Automobility is the baseline; evaluate Immersive Vehicles (Minecraft Transport
Simulator) as a potentially broader alternative for cars, commercial and
emergency vehicles, aircraft and customizable vehicle content. Candidate packs
include the Immersive Vehicles Official Content Pack, UNU Civilian Vehicles,
its required parts pack, and the Official Automobile Pack. Verify the exact
1.21.1 NeoForge artifacts, required dependencies, content coverage, native
APIs, licensing, renderer/SLR/Epic Fight compatibility and performance.
Do not assume all candidate versions or vehicle types are supported. Prefer
one primary vehicle engine rather than duplicate ownership/physics systems;
switch the baseline only after a documented comparison and successful testing.
Minecraft Transit Railway (MTR) and Public Transport Mod are separately
evaluated public-transport candidates, not automatic additions to the live pack.

Aim for compact cars, sedans, luxury cars, SUVs, sports cars, motorcycles and
scooters, pickups, vans, trucks, buses, taxis, police/medical/fire vehicles,
guild equipment and raid transport, helicopters, private/passenger aircraft,
boats, ferries and rail vehicles where supported. Reuse suitable existing
models and content packs before commissioning new assets. Integrate vehicle
registration/ownership, keys and locks, dealerships (including used vehicles),
rental, garages, repairs, supported customization, NPC purchases and guild
fleets with the shared economy. Evaluate configurable fuel consumption,
damage, maintenance, insurance, theft, driving-license requirements and traffic
violations; avoid mandatory excessive maintenance or duplicate native mechanics.
Traffic density must be configurable, including disabled. NPC transport choices
depend on income, profession, location and travel needs rather than player rank.

### Infrastructure asset library and placement

**Zero player construction or manual transportation configuration is required
for the normal generated world.** Reuse finished, suitably licensed Minecraft
builds and schematics rather than requiring the player to design or place
stations, terminals, airports or tracks. Build a reusable infrastructure asset
library with reviewed provenance, redistribution/adaptation permissions,
attribution, version/block-palette compatibility, validated interiors and
metadata. Download availability alone is not permission to redistribute.

Candidate references for asset review, not preapproved bundled assets:
[Modern American Airport](https://www.planetminecraft.com/project/modern-american-airport-schematic-1-20-1/),
[mextremel airport](https://www.planetminecraft.com/project/minecraft-airport/),
[Gare de Minecraft](https://www.planetminecraft.com/project/gare-de-minecraft-minecraft-train-station-map-download-schematic/),
and [regional railway station](https://www.planetminecraft.com/project/train-station-5571490/).
Use WorldEdit or equivalent conversion tooling in development only; convert
reviewed schematic/world assets to reusable Lost Cities custom building assets
or Minecraft structure templates (split into bounded multi-chunk sections for
large complexes). No manual schematic pasting or mandatory editing tools for
the player. Use original or openly licensed alternatives when permission or
compatibility is insufficient.

Each asset defines its footprint, rotation, terrain/foundation needs,
clearance, entrances, road/rail/platform/terminal connection anchors and
functional integration points. Plan site reservation before affected chunks
generate, with deterministic placement and nonoverlapping footprints; use
Lost Cities styles/assets for compatible structures and a dedicated large-site
planner when necessary. Large airports require flat or appropriately graded
land, runway approach clearance and road access, not random placement inside
a downtown grid. Avoid cutting through occupied buildings or altering
existing player construction.

| Facility | Small town | Regional city | Capital/major metropolitan area |
|---|---|---|---|
| Bus stops | Yes | Yes | Yes |
| Bus terminal | Where demand warrants | Yes | Yes |
| Railway station | On the regional network | Yes | Central station and regional services |
| Metro/subway | Not required | Optional | Where city scale warrants |
| Regional airport | Not required | Where geography/demand warrants | As appropriate |
| International airport | Not required | Optional major hub | Planned national/international hub |
| Helipads | Where needed | Yes | Including hospitals and suitable rooftops |
| Parking/garages | Local | Yes | Multi-level where appropriate |
| Port/ferry terminal | Coastal demand | Coastal demand | Coastal demand |

Provide terminals, runways, taxiways, stands, hangars and control towers as
appropriate to airports; platforms, entrances, concourses and depots for
railway stations; bus bays, stops, shelters, ferry docks, helipads and parking.
Provide functional entrances, safe passenger access and road connections.
The same asset pipeline may supply other approved city facilities (Hunter
Association and guild headquarters, hospitals, police stations, dealerships,
hotels, shops, restaurants and emergency facilities).

### Connected railway network and automatic operation

Use a seed-stable multimodal transportation graph derived from the country,
city and facility registry. Reuse the Lost Cities railway corridors, surface
and underground station assets, tunnels and bridges where compatible; inspect
the pinned version rather than assume its rail generation is complete or
compatible with the operational train engine. Plan local metro loops/lines,
regional services connecting towns to cities, intercity express links between
major cities, international links between capitals and suitable freight
corridors. Provide transfers between services and cross-border connectivity
where geography permits; islands may use ferries or flights instead of
impossible rail routes.

- Reserve railway rights-of-way and station footprints before chunk
  generation; route around terrain/building conflicts with terrain-aware
  curves, grade, clearance, tunnels, bridges, junctions and passing or
  turnback tracks. Coordinate with the road graph at crossings and
  interchanges. Generate physical segments lazily and consistently at chunk
  boundaries regardless of exploration direction, without pregenerating a
  whole country. Preserve generated route identities across saves.
- Register operational rails, rail endpoints/nodes, platform track sections,
  stations, sidings and depots through the selected train engine's verified
  native integration. Vanilla rails or decorative railway meshes alone do
  not establish a functioning MTR route. Adapt station schematic anchors
  to the real rail geometry and platform lengths; validate rail directions,
  slopes, curves, clearance, junctions, depot access and return paths.
- Automatically provision train fleets, service routes, route directions,
  stopping patterns, depot assignments, departure boards and timetables
  once the relevant infrastructure is ready. Resolve partially generated
  routes safely, prevent duplicate registration on chunk reload, and
  handle service startup, closure, rerouting and recovery after save/load.
  Use an authoritative persistent route registry; do not require player
  use of creative dashboards, rail tools or manual timetable setup.
- MTR is a candidate for automated trains/metro and possibly other modes.
  Its exact 1.21.1 NeoForge version, native Java/server data contracts,
  route registration and synchronization need proof of concept. Do not
  rely on the removed older HTTP management API or assume a stable public
  API. If supported integration is unavailable, evaluate another maintained
  train engine or a bounded custom adapter, retaining the zero-manual-setup
  requirement. Public Transport Mod is a separate candidate for buses,
  traffic, pedestrians, trams and signals; verify rather than duplicate
  the selected engine's functionality.
- Illustrative service speeds (not tested vehicle guarantees): metro
  60â€“100 km/h, regional 100â€“160, intercity express 160â€“200, international
  high-speed 250â€“300, freight 60â€“100. Tune to actual track geometry, selected
  vehicle capabilities, world distances, stopping safety and performance.

### Other public transportation and passenger services

Provide public travel without private vehicle ownership: city buses and
scheduled bus routes, on-demand taxis, metro, intercity/international trains,
coastal ferries and scheduled flights between appropriate airport hubs.
Private aircraft, helicopters and emergency transport supplement ordinary
services. Allow physical travel as a passenger; optional safe travel skipping
for long journeys must preserve time, fares, destinations and NPC outcomes
without duplicating travelers. Use separate configurable options for
simulation complexity and traffic density.

Automatically construct compatible stop locations, terminals, depots, routes
and schedules from the city and country plan. Buses/taxis follow driveable
roads; boats/ferries connect navigable water routes and accessible docks;
airports use aircraft-appropriate runways, approach and departure paths or
helipads. A generated building is not proof that a transport mode works.
Verify the actual flight, ferry and ground transport support of MTR, Public
Transport Mod or the selected vehicle engine before committing to an adapter.
Where a candidate cannot operate a planned mode, retain the requirement and
record the missing integration rather than claiming it is implemented.

NPCs commute, shop, travel to work and gates, visit other regions and respond
to emergencies using the available modes, based on demand, travel cost,
schedules and availability. Keep vehicles and travelers physical near the
player; use lightweight trip records and the existing Phase 3 scheduler for
distant travel without keeping entire routes loaded. Preserve identities,
tickets, cargo/ownership, transfer state and trip progress on materialization,
unloading, save/reload, interruptions and gate-break detours. Avoid two
competing schedulers for the same vehicle; integrate with native transit
simulation where available. Trips stop progressing when the singleplayer
world closes.

Use the shared economy (evaluate the planned Lightman's Currency integration)
for fares, tickets, rental and travel expenses without duplicate currency.
Support station/airport information boards, departure/arrival times,
destinations, routes/transfers, ticket purchase/validation, cancellation or
service disruption, passenger boarding/alighting, configurable international
travel and border policies, and optional map/GPS navigation. A player should
be able to enter a naturally generated station or airport, purchase a ticket,
board a working service and reach another city or country without constructing
or configuring transport first.

### Gate access and independent Hunters

Follow the [Alpha 3 Gate raid requirements](ALPHA3_LIVING_CITIES.md#gate-raid-requirements)
for ordinary party sizes and Hunter rank quotas, recruitment, exceptional solo
permits and illegal entry. Apply them alongside contextual combat readiness.

Guild membership is optional throughout progression. Public, Association,
unclaimed and other eligible gates may support independent parties or authorized
solo raids. Guild-owned and government-restricted gates use permits or owner
authorization rather than a blanket guild-membership requirement. Exceptional
solo clearance is based on demonstrated capability, not party size alone.
Under [S-rank solo clearance](ALPHA3_LIVING_CITIES.md#s-rank-solo-clearance),
players and NPC Hunters can earn a one-time permit without a prior solo S-rank
clear. One verified solo S-rank clear grants provisional clearance and three
total grant permanent clearance. Reevaluation remains optional.
Preserve native SLR dungeon and access contracts where possible; test the
integration rather than introduce competing gate owners.

### Civilian life, property and private training facilities â€” planned

Civilian society must exist independently of Hunter society. Provide apartments,
houses, hotels, employment, shops, restaurants, supermarkets, schools,
universities, gyms, cinemas, parks, clinics, hospitals, government services and
other modern facilities according to city scale and demand. NPCs commute, work,
earn and spend money, maintain households, visit businesses and use available
transport. Businesses and institutions use persistent records; do not physically
tick every worker in distant cities. Provide ordinary healthcare and post-raid
recovery through medical facilities, including ambulances and emergency dispatch.

#### Generated private properties

Extend the existing infrastructure asset library and placement pipeline to
reviewed, suitably licensed, furnished residential and specialty builds.
Zero manual construction, schematic pasting or furnishing is required for
the normal player experience. Use compatible Lost Cities building styles,
multi-chunk templates and the dedicated site planner for larger complexes.
Validate interiors, foundations, clearances, connection anchors and access.

| Property | Placement and features |
|---|---|
| Luxury penthouse | Selected upper skyscraper floors in affluent districts; furnished interiors and building access |
| Private mansion | Affluent neighborhoods, suburbs or suitable countryside; optional gardens and pool |
| Private training facility | Dedicated building or reinforced underground rooms attached to a residence or estate |
| Private garage | Standalone, mansion-attached or underground vehicle storage with driveable access |
| Private hangar | Appropriate airport or private airfield site, with aircraft-compatible access |
| Private helipad | Suitable rooftops or estates with verified clearance |
| Private island estate | Optional rare coastal site with safe dock/boat or helicopter access |

Generate properties as part of the city/region plan before affected chunks
are built. Reserve footprints and underground volumes together to prevent
collisions with foundations, basements, metro lines, utilities, roads or
other structures. Luxury estates may combine a residence, pool, helipad,
garage, laboratory, elevator/stairs and underground combat arena. Include
multiple layouts and price tiers; not every house needs every amenity.
Buildings exist before purchase, can be owned by NPCs or listed by real estate
services, and can be purchased fully constructed. Support multiple properties,
rentals/hotel stays, storage, access permissions, keys/keycards and optional
private security. Prefabricated upgrades and professional installations may
expand eligible reserved spaces automatically; never overwrite player
construction, belongings or another owner's property. Handle purchase,
sale, ownership and migration atomically through the shared world/economy
records. Connect property listings to Phase 7's services.

#### Private and public training facilities

Offer prebuilt public training centers, academy/guild facilities and private
facilities that independent Hunters can buy without guild membership.
Facility grades E through X determine the supported training scenarios,
containment and equipment. Provide automatic equipment upgrades and NPC
installation services rather than mandatory player construction.

| Room or equipment | Intended function |
|---|---|
| Combat arena / adjustable training dummy | Configurable opponent rank, health, resistances and repeatable combat scenarios |
| Destruction chamber / barrier generator | Contain bounded large attacks and evaluate facility capacity |
| Gravity chamber / regulator | Adjustable training gravity with safe exit and cleanup |
| Reflex chamber / testing system | Reaction, dodge, guard and interception practice |
| Endurance chamber / mana analyzer | Evaluate stamina, energy output, efficiency and recovery |
| Precision range | Target practice for ranged techniques and summons |
| Research/fusion laboratory | Physical workspace and equipment for compatible experiments via the power team's contracts |
| Simulation chamber / hologram projector / monster simulation core | Replay discovered enemy and boss scenarios with selectable difficulty |
| Recovery room / recovery capsule | Controlled recovery between sessions |
| Observation room / measurement terminal | Display test results and practice performance |
| Power testing terminal | Safe evaluation of ability ranges and effects using the native power interfaces |

Facilities must support the existing families through shared integration
points rather than a separate facility engine for every power. Coordinate
actual power progression, unlock rewards and analytics with the power team.
Training can provide appropriate earned progression through those contracts,
but simulated enemies cannot produce real gate loot, valuable drops, unlimited
healing or exploitable repeatable raid rewards. Bound entity/construct usage,
protect nearby civilians and property, provide emergency stops and reject
unsafe simulations for the facility's grade. Verify ownership, equipment,
containment, entry/exit and persistence. Phase 6 may provide a private training
dimension for exceptional endgame scenarios.

#### Gate ecology and civilian disasters

Preserve verified native SLR dungeon content and access contracts. Expand
gate events where compatible: lifespans/deadlines, dungeon breaks, mistaken
rank evaluations, red gates, hidden double dungeons, escaped monster migration
and persistent threats. National emergencies may trigger joint rescue/raid
operations, evacuations, hospital care and transport interruptions. Gate
resources and recovered monster materials enter the shared economy. Simulate
damage and reconstruction with bounded event records; do not overwrite
protected player property or silently erase possessions. Emergency response
and recovery need to work without player intervention. Avoid puzzle-dependent
dungeons and arbitrary unavoidable disasters in the player's property.

**Phase 4.17 development update — dynamic destruction core.** The development
branch adds opt-in supported attack damage, saved per-block ownership and edit
conflicts, bounded registered-section collapse, actual gate-clearance checks
and native-wallet repair sponsorship. The bridge uses existing city public
funds and workshops when the world's city services are enabled and eligible.
The feature branch integrates the accepted Phase 6 main source.
See [the destruction guide](DYNAMIC_DESTRUCTION.md).
Infrastructure downtime, civilian evacuation, physical rebuilding workers,
property insurance/liability and distant city recovery remain follow-on
integration; this does not mark Phase 4.17 complete. The initial core passed
native tests with and without Hunter Society and independent rendered gameplay.
Current source-specific integration results are tracked in
[PR #202](https://github.com/anjo7778/Hunters-and-Gates/pull/202).

Add functional traffic lights/signals, road signs, street names and addresses,
destination navigation, delivery services, freight trucks/trains/ships/air
cargo where supported, towing, road closures and detours. Optional passports
and border rules use national policies without blocking ordinary gameplay by
default. Integrate with existing road/rail/service registries instead of
adding competing transportation networks.

### Transportation acceptance gates

Before enabling the new pack features, verify exact mod versions and pinned
dependencies in disposable test worlds. Test multiple seeds and both chunk
generation orders; prove graph reachability for every planned mainland city,
verify real generated road segments and road joins, and drive representative
vehicles from the selected engine between cities and across a national border. Include
mountain slopes, bridges/tunnels, urban junctions, off/on ramps, parking and
water crossings where present. Verify save/reload, safe handling of existing
chunks, gate access, SLR/SLHS compatibility, rendered client gameplay and
bounded road generation/offscreen traffic costs. Report actual evidence
separately for topology, world generation, vehicle playtesting and performance.
Do not change the live pack or claim in-game compatibility solely from a source
review or standalone algorithm test.

Extend the same gates to the infrastructure and public-transport subphases:
verify asset permissions and block palettes; generate representative towns,
cities, capitals and coastal/airport sites in multiple seeds and exploration
orders; validate all reserved footprints and connection anchors. Verify
physical rail continuity and native operational graph reachability, platform
and depot connectivity, automatic route/fleet/timetable registration and
idempotent reload. Demonstrate a train journey from a generated station to a
different city (and across a border), including return/depot operation.
Test each additional service independently: bus/taxi boarding and arrival,
metro transfer, ferry/water connectivity and airport/flight boarding and
arrival where supported. Test ticket purchase, NPC trips, emergency detours,
save/reload, missing/partially generated segments, no duplicate vehicles and
bounded chunk/entity/tick costs. Record real rendered singleplayer evidence
that a new world provides usable facilities and services without manual
construction or configuration. Mod declarations, downloaded schematics,
algorithm tests and server boot alone do not pass these gates.

## 5. Tournaments and suppression — implemented and verified in alpha.5

Published in `0.5.0-alpha.5` and selected by the pack definition. The
[Phase 5 guide and acceptance matrix](PHASE5_TOURNAMENTS.md) describe physical
bouts, assessed entry, temporary suppression, the tournament interface, funded
prizes and sponsorship integration. The [verification record](PHASE5_VERIFICATION.md)
records the verified source, published bytes and activation review.

The integrated candidate `2281b764cdd2798c8d3dc84de77c1b27dc648867` passed
309 Java tests, 433 native GameTests, 281 tests without optional Hunter Society,
467 city-native GameTests, 249 Python tests, all 76 required method checks and
38 licensed assets locally. Its exact-head hosted workflow passed all core,
rendered and city gates. Complete client8 verification recorded 2,462 checks,
309 original captures and a real save/rejoin, with the Monster Society gallery
and persistence checks retained. Source PR #46 is merged; release source
`e5af6e83639a168f9cc7299a0aeb35e7fe5e845d` has the same verified tree.
Release workflow 46819386983 passed all six prerequisite jobs and publication;
the public JAR's size and SHA-256 were independently verified. The manifest and
lock select `0.5.0-alpha.5`. [Activation PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50)
requires published-pack compatibility and Windows delivery checks before merge.

Official tournaments use knockout, surrender and ring-out rules with effect
cleanup. Genuine newcomer events and rank-limited open events have distinct
admission checks. Stronger eligible players can enter open divisions with
enforced limits on damage, health, mana, movement, defenses, equipment, summons
and lingering effects. Removing a limiter cannot refill health or mana.
Concealment changes public information separately. Releasing a limiter during
an active bout disqualifies its participant.

### Hunter evaluations and international competitions

Provides official rank assessment and reassessment, competitive training,
academy events and national/international tournaments. Independent Hunters can
enter without guild membership. Recorded results determine rankings, titles,
sponsorship eligibility and funded prizes. Event rules match entrants without
scaling the entire world to the player. Guild championships use one representative
per native guild in individual bouts. Equipment eligibility, summons and
lingering effects remain subject to suppression. The owner explicitly builds
and registers physical arenas with spectator galleries and medical recovery;
city generation does not automatically place these venues. The owner can
configure competition frequency. Simulated outcomes and repeatable training
cannot mint rare items or bypass normal progression.

## 6. Advanced gates, equipment, endgame and System services — source candidate; final qualification pending

The integrated implementation and its source-specific evidence are tracked in
[the current completion status](PHASE6_NATIVE_COMPLETION_STATUS.md) and
[PR #190](https://github.com/anjo7778/Hunters-and-Gates/pull/190). The latest
original combined trial failed four of its twenty-one required execution leaves.
Reviewed corrections still require final-source native/rendered execution;
component results and an earlier release do not establish Phase 6 completion.
The scope below remains the accepted direction. Alpha.2 is not yet published
or selected by the managed pack.

This phase covers world-facing endgame content and the general item economy.
Individual power-family expansion and related evolution policy remain owned by
the separate power-development work; use its reviewed shared contracts.

| Subphase | Accepted scope |
|---|---|
| 6.1 | Advanced gates, rare encounters, hidden bosses and dimensional expeditions |
| 6.2 | Data-driven general item catalogue, materials, consumables and artifact rules |
| 6.3 | Equipment grades, rarity, unique ownership, upgrades and evolving equipment |
| 6.4 | Specialist crafting, commissions, research and rare-item economy integration |
| 6.5 | World-class threats, independent exceptional entities and meaningful endgame consequences |
| 6.6 | Native System feature expansion and progression-linked private dimensional space |
| 6.7 | Endgame balance, acquisition, persistence and compatibility testing |

### Item catalogue, equipment and world economy

Reuse compatible existing weapons, armor, licensed assets and native Epic Fight /
Weapons of Miracles movesets before creating new models. Add a data-driven
catalogue with stable item identifiers, acquisition, rarity, grade, effects,
ownership, compatibility and lifecycle rules. Integrate native SLR items and
economy rather than duplicate equivalent mechanics. Separate effective
equipment grade (E through X and Omega/God where appropriate) from rarity
(Common, Uncommon, Rare, Epic, Legendary, Mythical, Unique, Divine); these
are initial balancing categories, not a requirement to make a rare item
overpowered. Truly Unique items have one persistent identity/worldwide
ownership record and can be found, owned, traded, inherited or auctioned by
NPCs before the player finds them. Validate transfers and acquisition on the
authoritative server; avoid duplicate drops, rewards, copies and trade exploits.

General item candidates (review native equivalents before adding):

| Category | Examples / intended use |
|---|---|
| General Hunter artifacts | Mana Core, Dimensional Ring, Guardian Pendant, Regeneration Ring, Phantom Cloak, Suppression Bracelet, Soul Anchor, Spatial Compass, Emergency Recall Crystal, Mana Battery and Temporal Amulet |
| Monster materials | Scales, fangs, bones, organs, enchanted hides and other appropriate drops |
| Gate materials | Mana crystals, dimensional fragments, unstable minerals and research samples |
| Medical consumables | Healing supplies, antidotes and emergency recovery kits |
| Refinement materials | Reinforcement stones and refinement catalysts |
| Rare consumables | Bounded resistance elixirs and recovery items |
| Research items | Unidentified artifacts, ancient inscriptions and recoverable records |
| General System rewards | Personal dungeon keys, upgrade fragments, dimensional keys, eligible technique imprints and simulation archives, subject to native compatibility |

Favor meaningful artifact properties (storage, protection, sensing, recovery
or eligible extraction) rather than only percentage bonuses. Items cannot
invalidate gate restrictions, ownership, resource costs or progression
requirements. Emergency extraction respects red gates and other applicable
native access/exit rules. Ordinary dungeon and raid rewards feed a shared
market with actual demand; rare items must not be endlessly farmable through
simulated encounters or repeated reward claims.

Some exceptional equipment can evolve through use, discoveries, commissions
or compatibility with its owner. Proposed equipment stages are Dormant,
Awakened, Resonant, Ascended and Transcendent; these are equipment states,
not a second player mastery system. Not all items evolve. Preserve signature
equipment across upgrades, implement bounded mechanics and safe ownership
transfer, and prevent infinite enhancement loops. Specialists and industries
can craft, repair, research, refine and commission equipment from real
materials and capabilities. Add trade, shops, auctions and NPC purchases
using Phase 3 and Phase 7 services. Test the economy against supply inflation
and duplicate transactions.

### Endgame world and private System services

Provide advanced gates and hidden encounters, distinctive boss mechanics,
dimensional expeditions, independent Monarch-like or other exceptional
entities with their own objectives, and world-class threats that challenge
strong Hunters without artificially scaling all ordinary enemies. Decisions
may influence regions, guilds, emergencies and society through actual
persistent consequences. Preserve the ordinary human Hunter-rank policy and
native player progression. Use optional discoveries and world events to
create meaningful late-game objectives instead of forcing every major
event to revolve around the player.

Extend the existing native SLR System rather than replace it or create
another stat, XP, mana or quest owner. World-facing features include optional
emergency/hidden quests, a private achievement and encounter archive,
discoveries and expandable System storage where compatible. Unlock additional
System services progressively through native progression; exact thresholds
and UI ownership need native integration review. The System observes eligible
world events, optionally presents objectives and records accomplishments,
but does not manufacture every gate or know everything about every NPC.
Keep private information separate from the public Hunter network.

At exceptional player progression, evaluate an optional personal dimension
with prebuilt residence, safe training grounds, storage/display and trophy
rooms, laboratory and simulated encounters, plus eligible summon storage
where supported by the relevant native contracts. Access is controlled by
the player's System, with explicit invitations if supported and safe return
paths/registered property portals. This is not a second progression world
or source of unbounded resources. Validate dimension creation, containment,
terrain templates, ownership, travel, exit on death/disconnect, save/reload
and cleanup. Preserve existing world saves and normal solo gameplay.

### Phase 6.9 — Universal Monster Intelligence and Adaptive Behavior (implementation in review)

The native implementation is under acceptance in
[PR #191](https://github.com/anjo7778/Hunters-and-Gates/pull/191).
[MONSTER_INTELLIGENCE.md](MONSTER_INTELLIGENCE.md) records the implemented
adapters, executed evidence and remaining owner dependencies. The requirements
below remain the acceptance contract; a passing focused test run does not by
itself complete the full native, rendered, persistence and compatibility gates.

Add the complete monster-intelligence expansion across individual creatures,
packs, commanders, dungeon populations, bosses and compatible monster summons.
Intelligent enemies challenge both players and NPC Hunters. This is accepted
future work; existing tactics, colony behavior or exceptional-individual logic
are foundations, not evidence that the full expansion is implemented.

Use common capability, perception, knowledge and decision contracts around
the existing native combat and society owners. "Universal" means a shared
integration approach with species-specific behavior, not identical minds or
an unconditional replacement of every mob's AI. Audit native SLR monsters,
first-party creatures and compatible vanilla/modded hostile entities; enable
only reviewed adapters and retain native behavior for unsupported mechanics.
Do not introduce a second combat loop, progression system, population ledger,
resource pool or reward authority. The existing Monster Society baseline and
its limits remain documented in [MONSTER_SOCIETY_ENGINE.md](MONSTER_SOCIETY_ENGINE.md).

| Lane | Accepted scope |
|---|---|
| 6.9.1 | Individual cognition, personality, species tendencies, descriptive intelligence profiles and lifetime development |
| 6.9.2 | Senses, attention, uncertain perception, information provenance and threat recognition |
| 6.9.3 | Physical tactical combat, attack avoidance, counters, terrain, resources and capability limits |
| 6.9.4 | Adaptive learning, individual/group memory, retention and persistent opponent knowledge |
| 6.9.5 | Communication, pack roles, leadership, morale, cooperation and disrupted coordination |
| 6.9.6 | NPC Hunter opposition, preparation, expertise, learned responses and academy/debrief integration |
| 6.9.7 | Intelligent dungeon inhabitants, scouting, alarms, prepared defenses, relocation and survival |
| 6.9.8 | Adaptive bosses, exceptional individuals and capability-based responses to advanced powers |
| 6.9.9 | Existing Monster Society integration, hierarchy, diplomacy, culture, knowledge transmission and supported evolution |
| 6.9.10 | Compatible summons and autonomous power coordination, including the Sans encounter contract |
| 6.9.11 | Authoritative physical/offscreen continuity, identity, persistence and information disclosure |
| 6.9.12 | Configurable sophistication/memory, bounded performance, incremental delivery and acceptance |

#### 6.9.1 — Individual cognition and development

- Represent intelligence, perception, reaction, memory, adaptability,
  creativity, discipline, courage, self-preservation, leadership, combat
  experience and cooperation, alongside personality. Reuse existing traits
  where available; these are behavioral inputs, not a new player stat sheet.
  Species establishes tendencies and supported capabilities; individuals can
  differ in training, experience, temperament and learned habits.
- Keep behavioral intelligence distinct from native magical Intelligence,
  rank, raw power, speed and mastery. A cunning low-rank creature can plan a
  good ambush while a powerful instinctive creature remains predictable.
  Understanding an attack does not supply the speed, strength or ability to
  counter it. No rank automatically grants perfect tactics.
- Support configurable descriptive profiles such as Mindless, Instinctive,
  Animal, Cunning, Humanlike, Exceptional, Genius and Transcendent. These
  describe decision complexity; they are not Hunter ranks, native mastery
  stages, guaranteed powers or permanent universal ceilings. Mindless or
  instinctive behavior can remain appropriate throughout an entity's life.
- Allow supported learning and behavioral development over an individual's
  lifetime through actual experience, training, leadership and social contact.
  Evolution or new combat abilities require the existing species/progression
  prerequisites. Learning alone does not mint XP, mana, ranks, resistance or
  equipment. Keep rank/profile registries extensible for later stronger NPCs
  and additional ranks without changing current human potential rules here.
  Do not promise that God-class Sans permanently outclasses every future NPC
  or scale ordinary enemies to the player's strength.

#### 6.9.2 — Perception and knowledge

- Use actual sight, field of attention, line of sight, lighting, range and
  sound; add scent, vibration or magical sensing only for species/abilities
  that support them. Visibility, obstacles, distance, distraction and the
  creature's state influence detection and reaction. Hearing an attack may
  reveal a direction or approximate source without identifying an exact target.
- Separate world truth from what each creature believes. Record the source,
  time, location uncertainty and confidence of observations or received
  reports. Losing contact leads to remembered locations, search, caution or
  abandonment, not continuous knowledge of the target behind walls.
- Recognize observable charge cues, projectile paths, beam lanes, equipment
  use and demonstrated roles. Do not read hidden player inputs, queued casts,
  private cooldowns, undisclosed powers or undiscovered dungeon state as AI
  knowledge. Predictions may fail; deception, decoys and changed tactics can
  mislead an opponent when compatible with its senses.
- Give species- and experience-appropriate reaction delays, attention limits
  and mistakes. Superior senses require an actual capability and its costs;
  higher difficulty cannot grant universal vision or instant reactions.

#### 6.9.3 — Tactical combat within real capabilities

- Choose attacks, spacing, repositioning, dodges, cover, flanks, ambushes,
  pursuit, kiting, interruptions, feints, focus fire and disengagement from
  perceived threats, objectives and available actions. Recognize repeated
  patterns, reassess dangerous enemies, pressure exposed support units after
  identifying their role, break formations, protect allies and coordinate
  combinations of existing attacks. Creativity selects viable combinations;
  it does not generate unrestricted spells or new native movesets.
- Account for hazards, choke points, height, escape routes, attack reach,
  projectile travel and actual cover interaction. A creature can leave a beam
  lane or try to bait a committed shot; collision, movement speed and the
  attack's real tracking limits determine whether that succeeds. Terrain
  manipulation requires a supported ability and existing world protections.
- Respect anatomy, locomotion, equipment, training, animation commitments,
  attack recovery, cooldowns, native stamina/mana/fatigue, ammunition and
  condition. Distinguish passive armor, active blocking/parrying, evasion,
  resistance and regeneration. A humanoid trained with a suitable weapon may
  guard; an armored beast does not acquire a sword block from its armor stat.
- Conserve resources, exploit observed openings, select worthwhile targets,
  interrupt only within a valid window, and retreat or seek aid when the
  creature's temperament and situation permit. Fear, confidence, injuries,
  exhaustion and morale influence decisions without a universal mandatory
  flee threshold. Intelligence never guarantees an escape or a successful
  counter against a physically overwhelming attack.

#### 6.9.4 — Learning and persistent memory

- Learn from actual observations and outcomes: dangerous charge cues,
  repeated sequences, opponent movement habits, successful/failed defenses,
  unsafe locations, escape routes and effective team combinations. First
  exposure can surprise a creature; repeated evidence may improve recognition
  and preparation. Distinguish a hypothesis from a demonstrated counter and
  revise stale or contradicted beliefs.
- Support encounter, short-term, long-term and lifetime memory policies.
  Individual memory follows a stable creature identity; pack/faction knowledge
  is shared only through eligible communication, teaching or species-specific
  mechanisms. An unrelated newly spawned monster does not automatically know
  the player's private attack history. Death does not broadcast memory unless
  an actual supported witness or transmission mechanism provides it.
- Preserve salient experiences, opponent signatures, confidence, known risks
  and learned preferences in bounded records. Lifetime retention means durable
  selected knowledge, not an unlimited log of every movement and damage event.
  Define decay, consolidation, replacement and deliberate forgetting without
  discarding ownership or required outcome receipts.
- Learned avoidance is separate from biological resistance or evolution.
  Exposure cannot silently grant immunity, a cleanse, a new skill or permanent
  stat growth. Supported resistance/evolution must use its own explicit
  prerequisites, costs and limits, with actual acquired capabilities reflected
  consistently in physical and offscreen combat.

#### 6.9.5 — Groups, communication and command

- Coordinate scouts, defenders, attackers, ranged units, support and leaders
  where the species and available members permit. Use warnings, calls,
  gestures, orders or actual species communication for threat reports,
  formations, synchronized attacks, retreats and reinforcement requests.
- Respect communication range, occlusion where relevant, comprehension,
  travel/delivery time, attention and faction trust. A local warning can help
  an ally notice a blind-spot threat; it does not instantly inform every member
  of the species worldwide. Hive awareness requires an explicit supported
  connection, scope and interruption rule.
- Let courage, discipline, loyalty, rivalry, leadership, self-preservation and
  recent casualties affect cohesion and cooperation. A lost commander may
  produce deputy succession, competing orders or disorganization. Interrupted
  communication can delay responses; aid requires real available members,
  resources and travel rather than spawning free reinforcements.

#### 6.9.6 — Consequences for NPC Hunters

Apply the same monster perception, learning, costs and counterplay against
native NPC Hunters and players. Phase 3.16.10 remains responsible for Hunter
plans, recruitment, operations, combat decisions, recovery and settlement.
Smarter monsters can cause failed ambush avoidance, disrupted formations,
injuries, retreats or failed raids; a higher Hunter rank is not an automatic
victory, and a clever lower-rank side is not guaranteed an upset.

Connect actual scouting and survivor debriefs to uncertain risk estimates,
preparation, compatible equipment, counters, leadership, teamwork, withdrawal,
rescue and reinforcements. Use existing expertise/personality owners for the
discussed Duelist, Tactician, Commander, Monster Specialist, Genius, Veteran,
Prodigy and Survivalist concepts; these are behavioral specializations, not
new mandatory classes or ranks. Academies and mentors can transmit verified
knowledge and teach compatible techniques through existing training rules.
Learning about a monster never grants an incompatible power or a second System.

#### 6.9.7 — Intelligent dungeon populations

Allow supported inhabitants to patrol, scout, raise alarms, choose ambush
positions, guard routes, protect leaders/resources, stage reinforcements and
prepare fallback positions using their actual population, time and supplies.
Survivors can change tactics after an encounter and persist warranted defensive
preparations across returns to the same enduring dungeon/territory. Relocation,
retreat or evacuation of vulnerable members follows existing population,
path/access and gate rules; no duplicated defenders or free reconstructed army.

Preparations must fit the actual dungeon lifetime, physical layout and native
objective contract. Traps or changed terrain require a supported mechanic,
finite resources and placement permissions. Reuse navigation and compatible
animations; no puzzle-dependent progression, arbitrary edits to player builds,
guaranteed ambush triggers or invasion manufactured merely because the player
entered an area. City evacuation and human emergency response remain owned by
the existing Phase 4/CityLife services.

#### 6.9.8 — Adaptive bosses and exceptional individuals

Give bosses and exceptional monsters distinct personalities, priorities,
resource use, supporting-unit coordination and supported phase behavior.
They can recognize repeated openings, defend objectives, alter attack order,
change positioning or withdraw when their encounter contract permits. Phase
transitions, vulnerabilities, resistances and special counters must come from
the actual encounter definition; being a boss or having high intelligence
does not grant universal immunity, input reading or a perfect counter kit.

Advanced-power scenarios must include the discussed Sans interactions:

| Observed threat | Eligible response and limitation |
|---|---|
| Charging blaster or Gaster Constellation lanes | Leave predicted firing lanes, seek cover that actually blocks the attack, or pressure an accessible caster; detection, reaction time, geometry and movement determine success |
| Blind-spot, overhead or remote summon | React after a valid visual/audio/special-sense cue or ally warning; no automatic rear vision or knowledge of an unobserved summon |
| Soul Marionette or Final Judgment sequence | Contest control through actual resistance or interrupt an accessible caster in a valid window; a held creature cannot freely dodge when its movement is controlled |
| Gaster Colossus | Recognize and prioritize the summon, evade its attacks or attack its caster when a viable route/ability exists; no free damage or compulsory aggro |
| Soul Shatter or Condemn | Use a genuine compatible defense, cleanse, prevention or avoidance opportunity defined by the power; cognition alone supplies no soul immunity |
| Causality Lock or Infinite Corridor | Use an available spatial/control counter or a valid escape/interruption opportunity; attack an anchor only if that power actually defines an attackable anchor |
| Gaster Armageddon | Attempt an available escape, interruption or sufficient defense within the real warning window; some creatures remain unable to survive or evade it |

These are encounter requirements, not new abilities granted to every monster
or changes to the separate Sans design. Ordinary monsters may be overwhelmed;
future stronger or better-prepared opponents remain possible under their own
progression and content policy.

#### 6.9.9 — Monster Society, culture and evolution

Extend the existing species, identity, colony, population, faction, territory,
resource, diplomacy and development owners. Individual observations and valid
reports can influence hierarchy, relationships, alliances, hostility, scouting,
resource defense, strategy, withdrawal and supported relocation/migration.
Preserve finite populations, existing exceptional individuals, lineage,
successors and conserved supplies rather than creating a second civilization.
The current engine's physical representation and migration limits remain in
force until a separately verified expansion replaces them.

Support species-appropriate traditions, culture and knowledge transmission
through survivors, instruction, records or explicitly supported inherited/hive
mechanisms. Kinship alone does not supply detailed memories of an unwitnessed
fight. Better leadership or learned tactics may improve a faction's decisions;
promotion, variants and evolution still require existing development rules.
Monster and human societies develop from their own circumstances, with no
forced war, scripted human victory or automatic evolution to match the player.
Phase 3.17 records eligible committed consequences; public reports reveal only
observed/disclosed information. Optional society integration must remain safe.

#### 6.9.10 — Summons and autonomous power coordination

Compatible monster summons use supported senses, target eligibility, orders,
roles, threat selection and coordinated actions through their existing owner
and lifetime rules. Persist only the knowledge their actual identity/ownership
contract permits; dismissing and resummoning must not duplicate learned state,
reset paid resources or create an extra independent population.

Integrate enemy decisions with the reviewed autonomous-power metadata. Preserve
the separate Sans design's planned automatic Tracking, Predictive and Execution
selection, coordinated bones/blasters/soul control and eligible Colossus commands
through its designated coordinator. Runtime delivery and verification remain
owned by the separate Sans work. Predicted aiming uses observable motion and
the caster's own committed throw; it does not read an enemy's uncommitted future
input. Preserve rotation/firing limits, ranges, native costs, cooldowns, summon
budgets and targeting rules. Monster adaptation responds to actual cues and outcomes;
neither side receives guaranteed hits or guaranteed evasion. This interface
does not grant NPC access to player-exclusive Sans or other restricted powers.

#### 6.9.11 — Physical/offscreen continuity and disclosure

Share reviewed capability, knowledge and decision metadata between loaded
combat and Phase 3.16.10's bounded encounter simulation. Loaded native combat
owns physical movement, collision, damage and observed outcomes; an offscreen
model cannot run a second fight or overwrite those results. Use stable creature,
group and operation identities and verified transitions that preserve health,
resources, cooldowns, morale, learned knowledge and outstanding commitments.
Keep unsupported encounters in their existing authoritative mode.

Save/reload, unload, despawn, death, ownership changes and materialization must
preserve legitimate state without resetting danger, resurrecting enemies,
duplicating populations, rerolling learning or paying items/XP twice. Persist
bounded pending work and observation/event identifiers so a repeated callback
does not count as a second learning exposure. Preserve old worlds through
versioned migration; unknown/corrupt state follows existing quarantine rules.

Expose understandable observed behavior and legitimate scout/debrief reports
through existing interfaces. Separate private beliefs, uncertain reports and
world truth; normal UI cannot reveal hidden AI plans, undiscovered abilities or
private System information. Owner diagnostics may explain decisions and
unsupported adapters without becoming a new gameplay authority.

#### 6.9.12 — Settings, performance and acceptance

Provide the discussed sophistication presets Basic, Advanced, Realistic and
Extreme, with documented behavior capabilities and finite budgets. Provide
Encounter, Short-term, Long-term and Lifetime memory policies, plus per-species
or capability controls where useful. Select defaults and retention/budget values
through implementation testing; these names do not promise an installed setting
or measured performance. Higher sophistication changes decision depth and
coordination, not hidden damage multipliers, omniscience or perfect reactions.
Settings changes must preserve required identities/outcome receipts and safely
consolidate retained memories under the configured bounds.

Use bounded utility/behavior-tree or equivalent native-compatible decisions,
not a per-NPC LLM requirement. Near active combat uses full physical AI; nearby
background activity can update less often; active offscreen raids use bounded
tactical resolution; distant populations use strategic records; inactive
creatures retain only warranted state. Integrate with the Phase 8 scheduler,
finite per-tick work, fair cursors, memory/queue limits, pathfinding budgets and
existing entity caps. Do not force chunks, generate terrain for thinking,
simulate a closed singleplayer world or discard committed outcomes under load.
Defer expensive decisions explicitly when budgets are exhausted.

Deliver incrementally: audit and capability adapters; traits/perception and
physical actions; learning/memory; pack coordination; Hunter/dungeon/boss
integration; Monster Society and summon interfaces; then verified offscreen
handoffs, configuration and broad performance coverage. Reuse tested existing
behavior throughout; no unfinished lane is promoted merely because the roadmap
or an abstract decision prototype exists.

Acceptance must demonstrate:

- Cunning low-rank and instinctive high-rank opponents behave differently
  without receiving fabricated stats, abilities or rank-based perfect play.
- The same creature policies challenge players and NPC Hunters; different
  outcomes follow actual perception, tactics, capabilities and resources.
- Occlusion, lost contact, sounds, deception, blind spots and communication
  limits prevent unearned knowledge; predictions and dodges can fail.
- Repeated observed tactics can produce appropriate learning; novel opponents,
  unshared private information, changed tactics and stale beliefs remain
  distinguishable. Save/reload or repeated events do not create extra learning.
- Active guard, passive armor, evasion, regeneration and resistance remain
  separate; anatomy, equipment, action commitments, costs and counter windows
  are enforced in native gameplay, including the Sans scenarios above.
- Packs coordinate and can lose communication or leadership; reinforcements,
  dungeon preparations, retreat and evacuation conserve actual participants,
  resources and elapsed time. No mandatory puzzle is added to progression.
- Compatible bosses, summons and modded creatures use reviewed adapters;
  unsupported content, missing optional dependencies and old saves retain
  safe native behavior without creating a duplicate AI or population owner.
- Physical/offscreen transitions, death, despawn, ownership changes,
  save/rejoin, replay and migration preserve outcomes, private knowledge,
  resources and identity without duplicate loot, XP, bodies or healing.
- Each sophistication and memory preset has bounded state/work, fair backlog
  handling and measured server tick, client frame, memory and save-size costs
  across active fights and large stored populations. Stored population is not
  a claim of that many simultaneous physical combatants.

Use deterministic scenario/regression checks plus actual native combat,
rendered behavior, ordinary play, persistence and compatibility evidence before
marking a lane implemented. Physical and abstract models must conserve the
same rules and outcomes at handoff; do not claim identical fight choreography
or exact live/offscreen results from a scripted example alone.

## 7. Smartphones, communications and modern services — planned

Add a functional modern smartphone as a public-world interface distinct
from the private SLR System. Provide contact lists, messages, guild and
Association notices, gate alerts based on known public reports, news,
rankings, map/navigation, public transport schedules/booking, real estate
listings, marketplace, banking and emergency contacts. NPCs may contact the
player about recruitment, appointments, contracts, rescue requests or
relationships through actual world events. Keep notifications configurable
and avoid repetitive interruptions; information obeys the Phase 3
knowledge/secrecy rules. No public smartphone application exposes the
player's private System, undisclosed strength or hidden powers.

Integrate banking, payment accounts, savings, merchant transactions,
international payments and optional currency policy with the chosen shared
economy (Lightman's Currency remains a candidate pending native compatibility
verification). Reuse any verified existing features rather than duplicate
balances. Support safe transactions for rent, property purchase, transport
tickets, vehicle purchases, equipment and services. Provide ordinary modern
items where not already supplied by a compatible mod: smartphone,
Hunter license, passport, bank card, property keycard, vehicle keys,
smartwatch, Hunter scanner, gate detector, security terminal and vehicle
locator/controller. Identity and access credentials must use persistent
server-side ownership and permissions; scanners return reasonable estimates,
not hidden potential or omniscient private data. Vehicle location or recall
is limited to supported safe behavior, never arbitrary teleportation of
other owners' vehicles.

## 8. Large-scale simulation, optimization and integration — initial baseline in development

The isolated [Phase 8 baseline](PHASE8_SIMULATION_BASELINE.md) begins with
regional scheduling measurements, reproducible population evidence and native
Hunter continuity checks. It preserves the existing simulation owners and
processing limits. Large-population scaling, integrated Phase 6/7 acceptance,
long-running world tests and release promotion remain pending.

Performance and lifecycle correctness are cross-cutting acceptance
requirements from the first implementation, not deferred until Phase 8.
Use the shared regional scheduler and persistent entity/organization
identities across Hunter society, civilians, economy, gates, property,
transport and emergencies. Use distance- and activity-aware simulation:

| Scope | Simulation level |
|---|---|
| Near the player / active combat | Physical NPC AI, combat, vehicles, animations and actual game events |
| Surrounding loaded region | Reduced-frequency background decisions where safe; preserve active gameplay |
| Unloaded cities | Abstract work, training, trips, contracts, raids and business transactions |
| Distant countries | Bounded population, economy, political and Hunter activity records |
| Singleplayer world closed | Simulation paused; no wall-clock catch-up |

Persist checkpoints and transactional outcomes; materialize/dematerialize
entities idempotently without duplicated Hunters, vehicles, inventory, loot,
money, training rewards or quests. Preserve stable identity, ownership,
health, cooldown/progression state and trip/event progress where applicable.
Avoid unbounded chunk loading, forced pregeneration, pathfinding, NPC counts,
summons, event queues and simultaneous expensive updates. Provide world
settings for population, traffic, simulation distances/budgets and event
frequency, with safe defaults. Time-budget long operations and report
backlogs and degraded behavior instead of silently skipping important state.

Test long-running simulations across multiple countries, populated cities,
repeated raids, transport journeys, emergencies, property ownership, auctions,
economy transactions, save/reload, migration and game restarts. Compare
server tick time, client frame intervals/FPS, memory, entity counts, save size
and queue budgets on representative hardware. Verify actual rendered gameplay
and ordinary user-input playtests; no claim that thousands of physical NPCs
or all high-level powers can run simultaneously without measured evidence.
Require reproducible acceptance gates, compatibility checks, immutable
release artifacts and safe Test Studio deployment/rollback. Preserve all
existing development lanes and coordinate shared interfaces before changes.

## Further family expansion

Expand the authored starter kits in the [family table](FAMILY_STATUS.md) while
retaining native progression and the shared engine. Future families up to the
100â€“200 long-term target need distinct kits, verified art and actual Minecraft
evidence. Existing family rarity must not become a maximum-strength ceiling.

## Evidence standards

Compilation, rule tests, native GameTests, pack startup and client playtesting are
different checks. Report each honestly. Never replace missing visual/gameplay
evidence with a successful server boot. Keep test worlds and third-party binaries
out of source control, and preserve existing player progress in Studio updates.

## V. Resource packs and visual identity â€” parallel development track

This track runs alongside gameplay and power development, not after the entire
world is complete. The visuals branch is `development/visuals`. See
[Visuals workspace and integration contract](../visuals/README.md).

| Stage | Scope | Initial status |
| --- | --- | --- |
| V1 | Shared emissive/tintable material and effect profile contract | Data, cast snapshot API and shared renderer; native Sans integration verified |
| V2 | Power Appearance Studio: presets, independent colors, per-player saved cosmetics | Standalone preview + native editor/save protocol verified in rendered client |
| V3 | Power-specific beams, particles, trails and impact effects | Static/animated galleries and actual Sans beam/charge hookup verified |
| V4 | Match ability effects to Codex's models, native animations and licensed sounds | FxUndertale model tint, Crimson beam, bone emission and Shortcut sync tests passed; soul echo and native player-eye rendering checks passed (V13) |
| V5 | Gate visuals by rank and type, readable threat telegraphs | Base/Omega/stabilization galleries and read-only inspection verified; native gate hook pending |
| V6 | Equipment materials, rarity effects and accessories | Catalog, UV material/emission, weapon sweep and preview automated tests passed; equipped hooks pending |
| V7 | Modern-world roads, architecture, shops and interiors | Expanded city/interior pack native checks passed; managed delivery and city-provider integration pending |
| V8 | Gate-world and dungeon environmental textures | Ten original material palettes (40 textures), combined native resource and fixture checks passed; actual gate-world mapping pending |
| V9 | Visual polish and icons for the native SLR/SLS UI | Original atlas, exact-JAR native resolver, packaging and actual equipped-window rendering tests passed; full skill-list navigation/human acceptance pending |
| V10 | Verified third-party resource overrides | All eight optional packs passed native reload/restoration; Hunter Society mounting/protected resource checks verified; Dungeon Expansion entity atlases deliberately excluded |
| V11 | Iris/shader/no-shader compatibility and optional lighting/bloom | Complementary full active regression passed (46656027681); Photon reaches Omega fixture, Iris-off gallery regression and current retest pending; Veil-only surface light verified separately (46655717276); combined shaders + Veil and physical tests pending |
| V12 | Low, Balanced, High and Cinematic presets; client/performance regression evidence; indexed optional pack bundle | Local quality preference and indexed nine-pack artifact generation verified; hardware performance and managed delivery pending |
| V13 | Finish Sans cosmetic channels and owner-specific presentation | Soul/eye build, unit and GameTests passed; Epic Fight Head-joint adapter and rendered retest passed (46590024505); custom HD alignment and front-facing human acceptance pending |

Sans is the reference implementation: classic, crimson/black, void, divine,
frost and free custom colors. Independent skull material, eye, charge, beam
core, beam glow, aura, bone material/glow, soul aura and shortcut trail colors.
Changing colors is cosmetic only: native mana, cooldown, rank, skills, damage,
awakening, and mechanical warning colors are unchanged. Dark materials use
contrasting emissive accents, not an assumption that black emits light. No
grinding or rank prerequisite for cosmetic colors. Preserve the existing
SLR/SLS status and skill interfaces, and reuse the approved HD skin renderer.

Core visual assets needed by abilities belong in the addon at integration time.
Optional environment/compatibility packs remain separately installable.
No third-party models, textures, sounds or binaries may be copied without an
asset-level license/attribution check. Codex owns combat and animated assets;
this track owns visual profile data, original effect textures, appearance UI,
and client presentation. The main gameplay track owns simulation and progression.
Use pull requests and a shared appearance adapter contract rather than
concurrent edits to combat files. Compilation or a successful server boot does
not prove effect rendering, shader compatibility or physical-input playability.
