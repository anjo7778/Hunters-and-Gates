# Alpha 1 - Awakening: release scope and implementation handoff

Adopted 2026-12-10 by the project owner. This is the working contract for the
first deliberately scoped playable Hunter RPG release. It is not a claim that
an Alpha 1 candidate has already passed. Preserve the full project roadmap
and all later work. This document and the roadmap update are documentation-only.

## 1. Start here

- Repository: `anjo7778/Hunters-and-Gates`.
- Dedicated working branch: `release/alpha1-awakening`.
- Initial source base: merged main commit
  `65fd35aeec8200cf58aff5d9ad180e502e28e757` (PR #305, unified Alpha.5/SLR core).
- Minecraft 1.21.1, NeoForge 21.1.259, Java 21, singleplayer first.
- At adoption, the published and pack-lock-pinned addon is
  `0.6.0-alpha.4`. Do not confuse the new product milestone with an existing
  version/tag, and do not modify a published artifact.
- Read ROADMAP.md, RELEASING.md, PACK_RUNTIME_DELIVERY.md, the relevant native
  owner contracts and current exact-source PR evidence. Fetch current refs
  before relying on the snapshot below.
- Do not alter main, existing development branches, managed Test Studio,
  Dev006 or existing player saves. Do not force-push, overwrite prior evidence,
  merge, release or activate without the applicable acceptance and explicit
  authorization.

## 2. Required player experience

A fresh survival player can awaken, receive a native Hunter class and rank,
register with the Association, discover a settlement and a Waystone, take a
mission, enter a ranked Gate, fight with normal combat and skill controls,
return with earned XP/currency/materials, buy/craft/equip gear, join a guild or
hunt independently, and qualify for the first legitimate Job Change.
The player must be able to continue this repeatable loop, survive normal
death/recovery and reopen the same save without administrative grants,
Creative mode, fixture-only setup, or an unfinished infrastructure dependency.

### Include

| Feature | Alpha 1 policy |
| --- | --- |
| System, leveling, stats, mastery, ranks, awakening | Existing native SLR owners. No second XP/stat economy. |
| Hunter classes | Fighter, Tank, Mage, Assassin, Ranger, Healer; native class skills, costs, slots, availability and first Job Change. |
| Combat/movement | Epic Fight, Weapons of Miracles, ParCool/Epic ParCool; preserve native animation ownership and existing working controls. |
| Appearance | Existing verified HD skin/body options; defer new complex visual work. |
| Gates and monsters | Existing ranked Gates, dungeons, native bosses, raids, finite rewards, bounded outbreaks; safe entry and return. |
| Association/guilds | Existing registration, licenses, rank evaluation, contracts, recruitment, teams, raids, rankings, and verified tournaments. |
| NPC Hunters | Existing awakening, combat, equipment, progression and independent activities. Local walking; bounded existing offscreen scheduling. |
| Gear/economy | Native SLR/Forgeworks gear, verified crafted equipment, artifacts/runestones, shops, blacksmiths and auctions; one existing currency/wallet. |
| Settlements | Modest generated functional settlements with reachable Association/guild/service counters, retail/workshop, training and treatment where supported. |
| Travel | Waystones for player travel; ordinary local walking and existing bounded abstract distant NPC journeys. |
| Phone | Only existing working applications. Hide unavailable transport and advanced utility actions. |
| Story/events | Basic awakening/progression objectives, existing verified events. |
| Advanced jobs | Only already-qualified native advancement routes (including native Shadow Monarch if qualified under this profile). Do not require all nine Monarch campaigns or expose unverified powers. |

### Simplify without creating technical debt

- Choose the existing reliable terrain/city provider, with basic physical
  settlement generation qualified in the no-transport runtime. The current
  pack includes Lost Cities; it is a starting candidate, not automatic proof
  of compatibility after simplification. Prefer one documented predictable
  new-world setup. Avoid mandatory Tellus downloads or the unfinished
  geographic generator. No automatic conversion of existing worlds.
- Keep actual service/property identity, access, payments and readiness.
  Do not require municipal electricity/water/sewage, automatic building
  construction, or physical supply chains for the simplified profile. A
  ready service must be genuinely usable; no placeholder success buttons.
- Use existing finite inventories and scheduled restock transactions. Retain
  funds, supplier policy, transaction IDs, inventory limits, prices, and
  idempotence. Do not mint money, fabricate successful cargo receipts or
  add a parallel wallet. Avoid requiring regional trucks, industry or
  recurring raw-material production.
- Preserve local native NPC behavior and actual nearby participation.
  Distant work/raids/travel use existing bounded simulation where supported.
  No global population spawning or new competing scheduler.
- Preserve old IDs, saves, ownership and historical earned records. Retire or
  disable the unselected gameplay only through explicit versioned/profile
  policy; never silently strip existing equipment, reset progression, or
  reassign jobs on load. Where backward compatibility cannot yet be safely
  supported, document a new-world-only restriction and keep old saves usable
  with their original release.
- Reuse existing service, economy, progression, property, society and gate
  owners; later releases should deepen the same systems, not rewrite a
  disposable Alpha 1 simulation.

### Explicitly deferred (not deleted)

Full nine-Monarch redesign, Sans V2/advanced uncapped growth, Authority/God
expansion; Tellus real geography, full CityWorld overhaul and architecture;
advanced civilian life; physical vehicles, traffic, rail/metro, planes, boats,
tickets and physical freight; autonomous utilities, industry, city growth,
upgrades and large-scale reconstruction; dynamic eras/voice acting; massive
populations and cinematic polish. Physical transport development is preserved
for possible later use, not a renewed Alpha 1 or later-release requirement
unless the owner explicitly selects it.

## 3. Waystones and transportation isolation

1. Inspect official Waystones and Balm distribution metadata for exact
   Minecraft 1.21.1/NeoForge compatibility, licensing, version/file IDs,
   transitive requirements, hashes and installed native behavior. Pin exact
   verified inputs through the existing pack definition mechanism in a
   candidate profile. Do not add a fictional file ID or change live pins.
2. Prefer discovered/activated destinations at essential settlement hubs.
   Reuse supported Waystones placement/registration APIs after inspecting
   them; no second teleport or travel registry. Recommended defaults:
   ordinary overworld travel without a fee, manual discovery, limited
   portable escape. Validate configuration capability; if a portable item
   cannot be securely restricted, disable it for Alpha 1.
3. Deny unauthorized teleportation out of active Gates, instances and
   advancement trials, and enforce applicable combat/ownership restrictions
   at the actual server-side action boundary. Preserve legitimate native
   Gate entry/exit and permitted travel. Test bypass attempts as well as
   successful activation, travel, interruption and restart.
4. Inventory every physical-transport dependency and conditional linkage,
   including MTR, Automobility, Simple Planes and any other actual provider.
   Build a real no-physical-transport dependency/profile configuration.
   Do not merely hide the menus while loading incompatible classes.
   Preserve existing optional-provider code, old travel records and original
   transport qualification workflows. No unapproved mutation of old saves.
5. Replace travel UI actions and NPC/service admission dependencies that
   otherwise require a taxi, train, ferry, freight or vehicle arrival.
   Use existing walking and abstract journey owners; do not claim a
   simulated journey is physically driven. Unavailable vehicle apps/actions
   should be removed or clearly unavailable, not dead ends.
6. Test the exact intended profile with Hunter Society and required ordinary
   dependencies. Keep applicable absent-Society and optional-provider isolation
   regression coverage. Any new Alpha 1-specific CI inventory must be
   explicitly derived from enabled functionality; do not relabel failures,
   weaken enabled gameplay assertions, or remove the historical full-profile
   gates from other branches.

## 4. Source snapshot and integration decisions

These are source-scoped observations, not acceptance of the new Alpha 1 profile.

| Source | Observed state / decision |
| --- | --- |
| PR #305, merged main base above | Accepted unified core and SLR integration; use as initial foundation. |
| PR #54, merged | Combat, movement and HD appearance implementation; use existing verified controls and regressions. |
| PR #330, head d2ed025056605d61cebc592c0eed6c062949e32e | Native six-class redesign and retired superhero-family acquisition policy; 170 required class checks, current full qualification pending. Finish/reconcile only after checking latest source. Preserve archival identities. |
| PR #340, head 2b10e62dd99f9c91eed1b8c2199d42a1d05011d0 | Exact-head addon run 48530211945 passed all 12 executed jobs, including build, rendered city/modern journeys, native modern and rendered client. Compatibility run 48530211984 passed. Publication skipped. Draft; review dependency/conflict and selected gameplay scope before bringing changes over. |
| PR #326, head ace4b30e195337f66b850c0e4286a3740ceb826d | Working functional settlement/home/counter components and passing PR full native cohorts, but broader independent push/cold/journey/restart gates still open. Select essential services; do not import all unfinished dependencies blindly. |
| PR #318 and #205 | Monarch and Sans V2 future-release drafts, not required for Alpha 1. |
| PR #331, #327, #322/#333, #328/#336/#339 | Geographic generation, municipal utilities, regional economy and autonomous development/reconstruction remain separate drafts for later releases. |

Useful evidence: PHASE3_VERIFICATION.md, PHASE5_VERIFICATION.md,
PHASE4_PLAYER_GUIDE.md, PHASE6_EQUIPMENT.md,
PHASE2_COMBAT_MOVEMENT_APPEARANCE.md, SYSTEM_INTEGRATION_ACCEPTANCE.md.
All older document status/pack pins are historical; use current Git refs,
actual lock, native results and original artifact identity.

At adoption the current pack lock still includes transport dependencies and
does not include Waystones or Balm. No dedicated reduced profile, approved
Waystones version, or complete Alpha 1 survival qualification exists yet.
Do not present the conversational ~85% estimate as measured release readiness.

## 5. Execution order and release blockers

Maintain a single release-owner integration branch. Work in this order;
refresh the relevant PR sources and document exact selected changes and
reasons before applying them. Do not merge unrelated feature branches
merely because they pass isolated tests.

- [x] Create dedicated Alpha 1 branch and document the accepted scope.
- [ ] Reconcile the current accepted core and reviewed class/integration
      changes; qualify native class skills, migration and first Job Change.
- [ ] Pin and integrate Waystones/Balm in an isolated candidate pack.
- [ ] Make the no-physical-transport profile real, including optional linkage,
      travel UI, NPC walking/abstract travel, and disabled old actions.
- [ ] Qualify a modest generated settlement and essential reachable services
      without mandatory advanced utilities/construction/freight.
- [ ] Verify ordinary Hunter Society, equipment, native currency, finite
      restock, property/access and verified existing phone/event features.
- [ ] Confirm the user-approved feature list; disable unqualified advanced
      acquisitions and unselected services with safe saved-data behavior.
- [ ] Complete real natural survival onboarding, Gate entry/combat/reward/return,
      earned purchase/crafting, guild/mission participation and Job Change
      without administrator commands or Creative mode.
- [ ] Verify positive and negative Waystones behavior, combat/trial/Gate
      escape guards, local walking and abstract travel/custody; no phantom
      vehicles, tickets, duplicate payments or rewards.
- [ ] Test normal death, same-world save/reopen, interrupted transactions,
      new-world policy, optional provider absence and legacy migration or
      explicit supported-version refusal.
- [ ] Run source-bound unit, native, rendered, package and compatibility
      gates on the actual reduced profile. Measure ordinary Windows
      singleplayer startup, tick/frame time, memory and key controls.
      Human-input playtesting must not be claimed from automated screenshots.
- [ ] Record exact candidate source, dependency hashes, CI receipts and all
      failures, select a new collision-free addon version, request explicit
      promotion approval, and follow reviewed publication/activation gates.

No final release from a document-only commit, no claim that a passing older
source qualifies the current candidate, no green result from skipped,
cancelled or incomplete execution. Retain original full civilization and
physical transportation test inventories in their own development lanes.
If a required Alpha 1 feature cannot qualify, report it as a blocker or
request a scope decision; do not silently change the contract.

## 6. Future development lanes

Alpha 2: Monarchs, Sans and advanced progression.
Alpha 3: Tellus/CityWorld, architecture and functional civilian cities.
Alpha 4: autonomous economy, utilities, construction/reconstruction and history.
Beta: integration, balance, scale/performance and ordinary gameplay testing.

Parallel work may continue on existing isolated branches, but those branches
must not block Alpha 1 unless an explicitly required shared owner depends on
a proven fix. Reconcile shared owners semantically rather than overwriting
either implementation.
