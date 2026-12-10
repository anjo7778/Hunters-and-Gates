# Alpha 1 natural route: native owner review

Reviewed 2026-12-10. This is a source and pinned-binary route review, **not a
completed playthrough, timing guarantee or natural-survival acceptance**.
It proposes no native requirement, recipe, spawn or progression changes.
The [survival qualification](natural-survival-qualification.md) still requires
actual ordinary inputs, combat, reward provenance, death, same-world reopen
and target-platform evidence.

## Inputs and reproducible boundaries

The review used the following original runtime archives, not a reconstructed
implementation. Class and method names below identify the checked bytecode;
read-only `javap -p -c` and decompilation were used to follow calls.

| Archive | SHA-256 |
| --- | --- |
| `SLR1.3.3.jar` | `06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb` |
| `SLHS-1.0.11.jar` | `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd` |
| `slrdungeons-0.34.1-beta.jar` | `e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197` |

Addon boundaries were checked from release source `900930537` through rendered
candidate `35bcdab272079bbc048684c6d9579a4ca6225b53`; the cited facility, tablet,
Gate admission and public-money owners are unchanged between those revisions.
Recheck this route if an archive, recipe or relevant owner changes.

## The next ordinary actions

After the real evaluator and Association registration/license, the practical
mission-and-income target is an **independent Ranker Raid Contract completed
through an actual E-or-higher Gate**. A new public NPC party is suitable; joining
an already running external raid has a different contract predicate.

| Ordinary input | Actual owner and consequence |
| --- | --- |
| Obtain and craft a Hunter Tablet | Original `data/hunter_society/recipe/hunter_tablet.json`; no free tablet is assumed. |
| Use the tablet or its configured **Open Hunter Tablet** key, then **Native Hunter Hub** if the addon home appears | `HunterSocietyClient.openHub` requests native tablet access; `HunterSocietyAccessManager.openTablet/hasTablet` checks the real inventory. `HunterTabletClient` and `HunterTabletScreen` only present the authorized native screen. |
| Choose **Ranker** when the native career choice appears | Native `CHOOSE_RANKER` action reaches `PlayerGuildMembership.chooseCareerPath`; Association registration alone is not a substitute for this career choice. |
| Open **Operations / Raids**, click **Accept Raid Contract** | `HunterSocietyHubScreen.clickRankerRaids` sends `RANKER_RAID_CONTRACT`; `HunterSocietyHubService.performAction` calls `RankerCareerManager.completeRaidContract(player, false)`. Despite the method name, this accepts the contract; it pays nothing yet. |
| Read existing Gate rows; choose **Find Team** for an available Gate | `GateEntryManager.raidFinderRows` reads loaded Overworld Gates within 1,024 horizontal blocks, including actual UUID, rank, coordinates and occupancy. `RAID_FINDER_FIND_TEAM` calls `startRemoteMatchmaking`. A ready team is reserved for ten minutes; **Register** records a destination. Neither action transports the player. |
| Walk to that real Gate and interact | The original Gate interaction opens `GateEntryScreen`. If needed click **Find Raid Team**, review the native roster, then **Enter With Party**. These send `public_team` and `confirm_public_team` to `GateEntryManager.handleAction`. |
| Fight, defeat the actual boss and use the native exit | Native boss/instance owners record completion. The original return interaction marks the cleared Gate and returns to saved Overworld coordinates; `GateEntryManager.finishRaid` then recognizes that player's real entered session and native cleared-Gate record. If Cartenon replaces the return, follow that actual offered route instead. |

Read the live Controls mapping: native Society and SLRDungeons both declare H
defaults for different screens. `/huntersociety` is native help, not an alternate
Hub opener. A Gate found visually can be interacted with without a tablet;
the tablet is needed for this verified remote finder/contract UI route.

### Tablet acquisition is real progression

The original 3×3 recipe has rows `NGN`, `RCR`, `NIN`: four iron nuggets, one glass
pane, two redstone dust, one copper ingot and one iron ingot. It preserves the
normal recipe. From newly gathered resources, plan for tools, a crafting table,
fuel and smelting; redstone ore requires an iron-capable mining tool. The pinned
Minecraft 1.21.1 recipes use three iron ingots for an iron pickaxe, one ingot for
nine nuggets, and six glass for sixteen panes. Thus five iron ingots cover the
pickaxe plus this tablet's iron ingredients, with leftovers from the nugget and
pane batches; this is a material plan, not evidence that seed 9 has supplied it.
These facts were checked in the pinned Minecraft recipe resources and
`data/minecraft/tags/block/needs_iron_tool.json`.

The generated Alpha **Guild headquarters does not supply a native Guild
Computer**. `InfrastructureGeneration.build` uses
`ModernFacilityTemplates.block/institution`; `GUILD_HQ` receives ordinary
lecterns, slabs and barrel furnishings. `CityInstitutionService.pages(GUILD_HQ)`
exposes addon Overview/Hunters/Services/News, not native computer authorization.
The native `openRegistrationComputer` supports a real
`hunter_society:guild_computer` within eight blocks, but that API does not prove
one exists in the generated settlement. The addon **Native Hub** button also
requests tablet access and does not waive the inventory check. Native evaluator
rewards are stats, class pack/powers and bound Hunter ID, not this device.

## E rank does not block the native D team route

In `GateEntryManager.handleAction`, a guildless public team is refused for E–S
Gates only when `playerRank < gateRank - 1` (with additional S-rank restrictions).
An E player therefore passes the D rank test. The ordinary solo assessment
refuses a player below the Gate's rank, but the public party route requires no
paid solo permit, System flag or level-40 prerequisite.

For E/D the original roster needs at least two available independent helpers,
up to four selected, and combined power at least 76% of native
`HunterProgressionRules.gateTeamPower`. Availability, reservations, Gate state,
distance and the addon license/ownership checks still apply. These are actual
conditions to observe, not a guarantee that a roster is ready immediately.
`CivicGateEntryMixin` and `GateAccessService` recheck ordinary player admission.

SLRDungeons' standalone `RankAccess` also has default headroom one, but SLHS
`DungeonExpansionRankAccessMixin` defers that check to the Society owner in this
combined runtime. The proof for this pack is the actual Society admission
branch above, not an assumption that two independent rank filters are active.

Reevaluation is not a necessary shortcut: native
`HunterEvaluationRules.resolvedEvaluationRank` respects earned/certified rank
and a level floor (D at 15), while `XPGainProcedure` requires the System player
flag for its XP award. Repeated evaluation does not itself earn that level.

### A real eligible Gate can appear without placement

Native `GlobalGateTimerProcedure` advances once per 20 game ticks with default
`soloGateDelay=400`. At the first eligible spawn call,
`GateSpawnerUtil.spawnNearRandomOverworldPlayer` specially creates
`PortalSewersEntity` while `firstNaturalGateSpawned` is false. Original
`GuildGateHelper.gateRank` identifies `portal_sewers` as D, and
`PortalSewersRightClickedOnEntityProcedure` targets `dungeon_dimension_d`.
This provides a native D source for a fresh E player before System progression.
SLHS' original site-search mixin attempts a dry site 64–180 blocks away for
that first Gate, with 96-block separation from other Gates. The base notification
rule defaults true and reports actual coordinates. Roughly 400 game-seconds is
an initial attempt budget, not guaranteed wall-clock success: site failures,
other Gate spawns resetting the shared timer, loading and world activity matter.

Separately, SLRDungeons `GateSeeding.onLevelTick/seedNear` polls every 200 ticks.
Its default eight-minute setting gives a 1-in-48 attempt chance per poll,
followed by real nearby-cap, rank/level, content and ground checks. It is another
natural source, not a fixed seed-9 appointment. The finder sees loaded entities;
an empty result is not permission to place a Gate, assign a dungeon or force its
spawn timer. Native public `/slrdungeons story`, `/slrdungeons quests` and
`/slrdungeons yard` are informational/ordinary quest paths, distinct from the
privileged `dev` subtree; `yard` reports an existing yard and can report that
none has been established.

## What assisted kills and clears actually credit

SLHS `GateEntryManager.spawnRaidHelpers` creates native `HunterEntity` bodies
for the selected real profiles, calls `npc.tame(player)`, and records their
profile and party owner. `HunterEntity` extends `TamableAnimal`. SLR
`ShadowKillCreditHelper.creditedPlayer` resolves a tamed body's Player owner,
including through projectile ownership. This establishes actual helper kill
attribution without calling a reward method from a test driver.

For tracked datapack encounters,
`DungeonEncounterRuntime.onLivingDeath/completeInstance` observes the real boss
encounter completion, uses that kill-credit helper, and passes exact active
instance participants to `CartenonTempleManager.onDungeonBossDefeated`.
Untracked native bosses use `BossKilledProcedure` and the same credit helper.
The player must remain an eligible actual participant. Native helpers are not
additional System-owning player participants.

Cartenon's guard is a **dimension-path whitelist**, not a displayed-rank test:
`dungeon_dimension_d`, `_c`, `_b`, `_a`, `_s`, `_snow`. Its saved owner counts
distinct nonblank dungeon tags and derives a target of one to three from the
stable player UUID. It requires an eligible player credited source, unresolved
participants without System access, and the actual Temple dimension. In SLR
`DatapackDungeonGateHandler.destinationFor`, **E and D both map to
`dungeon_dimension_d`**; fresh datapack instances defer their normal return
portal, so the runtime boss callback can make the Cartenon offer. A genuine E
datapack clear can therefore count. This does not imply that every E-labelled
Gate, arbitrary death or environmental kill earns that invitation.

When the offer succeeds, original owners can suppress the normal return and
create the allowed-player Cartenon Gate. The player still has to enter it,
complete the Temple encounter and accept the actual pending awakening choice.
`resolveAwakeningChoice` is an outcome handler, not a setup shortcut. A target
of one can make even the first raid include this longer encounter.

## Earned public money and the first purchase

An E independent **Raid Contract** targets an E-or-higher clear, expires after
three Society cycles, and records a reward of **3,200**. A newly led public NPC
party is not `joinedExisting`, so it can satisfy this contract. In contrast,
the native **Emergency Response** requires assisting an existing external raid;
ordinary RAID contracts reject that external-support outcome.

`GateEntryManager.finishRaid` requires an entered session and the actual Gate
UUID in native `MapVariables.GatesCleared` before calling
`RankerCareerManager.recordGateClear`. That owner calls
`tryCompleteFieldContract`, checks rank/type/expiry, pays through
`PlayerGuildFunds.add`, updates career earnings and clears the contract. The
existing addon `PlayerGuildFundsMixin` routes this world-market boundary to
`WorldCredits.add` when builtin/Lightman's Credits is the selected authority.
Thus this real finite contract reward can fund a later available shop quote;
accepting the contract, reading a balance or merely entering a Gate cannot.

SLRDungeons **First Blood** is a different owner: ten credited normal-tier
`DungeonMobEntity` kills at E or above, excluding shadows and unearned mobs,
complete the first story goal for 40 story points and one native skill award.
Its `SlrKills.credit` resolves a direct player, an owned dungeon shadow, or a
player returned by the victim's kill-credit state. It does not explicitly map
Society helpers through the SLR tame-owner helper, so helper-only kills must
not be promised as First Blood progress. Story points and
`HunterGold`'s native `PlayerVariables.golds` are not public Credits. The early
World Quest rewards likewise name points/items, not this contract payment.

For the paid route, capture the accepted contract, Gate UUID/rank, real party,
entry, combat/boss, return, native completion feedback, career-clear increase,
and public balance before/after; then capture the actual quoted purchase and
inventory delivery. The passive observer's existing payout-receipt list is
not a complete field-contract transaction journal. Its balance samples alone
cannot establish causality, and `natural_survival_accepted` remains false.

## Practical execution limit

The next useful natural target is **gather/craft the tablet → choose Ranker →
accept a contract → discover and enter a real available Gate with a native
team**. Continue to real combat/return/payment if the observed world permits.
This uses existing player controls and owners, but requires exploration,
crafting, travel, roster availability and responsive combat; it cannot be
guaranteed by a short fixed UI timeout. No survival mining/combat bot or new
simulation was added by this review. A missing device, unavailable Gate or
insufficient team should be reported as the observed unfinished stage.

No rank/System progression deadlock was found in these admission and credit
owners. Generated GuildHQ computer access must not be claimed. Actual
survivability, encounter navigation, reward/return execution, continued
Cartenon/level-40/Job-Change play and human-input/Windows qualification remain
unproved by this audit.
