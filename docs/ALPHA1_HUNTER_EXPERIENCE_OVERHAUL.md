# Alpha 1 Hunter experience overhaul

Started 2026-12-10 (America/Toronto). **Status: registered guidance and the bounded
Home/continuation increment are implemented; current-source qualification is in progress.**
This document records the owner's authorization to start the overhaul and the
priority direction discussed during the Alpha 1 playtest. It is a staged plan,
not an implementation result, test receipt or release acceptance. Later
brainstorming is listed as scoped candidates, not an unconditional expansion of
every Alpha 1 release requirement.

## 1. Baseline and purpose

- Repository: `anjo7778/Hunters-and-Gates`.
- Isolated working branch: `feature/alpha1-hunter-experience-20261210`.
- Unpublished development version: `0.7.1-alpha.1`; existing download identities
  remain unchanged.
- Starting source: `a89f47c6b653d4cc88a5a9d4824aea2809e4c234`, from
  `release/alpha1-awakening`.
- Runtime remains Minecraft 1.21.1 / NeoForge, singleplayer first, with the
  existing reduced Alpha 1 profile and its pinned native providers.
- The [Alpha 1 handoff](ALPHA1_AWAKENING_HANDOFF.md) and the approved release
  table at the top of [ROADMAP.md](ROADMAP.md) retain their scope and ownership
  rules. Historical qualification failures and successes keep their original
  source identities; this plan does not relabel either.

Make the existing Hunter loop understandable and satisfying in ordinary play:
choose a real job, register for a real Gate, find its entrance, fight with the
earned class and equipment, complete the native objective, receive the correct
reward and prepare for another run. Keep working native systems and improve
the specific gaps found in that journey.

The supplied Applications and Hunter Society Home screenshots motivate the
interface work: many similarly prominent destinations and world statistics
appear before the player's next task. They do not prove that a feature is
missing from every other screen or that similarly named apps are duplicates.
Inspect their actual owners and actions before consolidating them.

## 2. First increment: registered Gate guidance and task continuity

The first concrete deliverable is guidance to the Gate the player actually
registered to clear, integrated with the Home/action flow. It must function
through ordinary player actions rather than a command-only test shortcut.

| Player situation | Intended behavior |
| --- | --- |
| No registered destination | Show an honest empty state and the existing action for finding/registering a Gate; do not invent an assignment. |
| Registration succeeds | Show the confirmed registered entrance, status and next step. A compact compass/HUD guide points toward its entrance in the same dimension. The first increment does not add Gate names, assessed ranks or other private data to the destination projection. |
| Player travels locally | Update bearing and horizontal distance from actual player position. Preserve the target through ordinary walking and authorized travel. |
| Player opens Home again | Prioritize the active assignment/destination and a relevant continue/track action over aggregate world statistics. Keep native rank, credits and guild context available. |
| Native entry is being prepared | Report that the accepted entry is being prepared and the player should wait for admission. Do not mislabel this as an unfinished team setup. Registration, matchmaking/readiness and actual entry remain separate actions. |
| Player enters the dungeon | Stop presenting an Overworld bearing as a usable dungeon direction. Use the real native session state; navigation inside the dungeon is a separate candidate, not permission to reveal all objectives. |
| Gate expires, clears, changes or cannot be located | Reconcile against the native owner, retire obsolete guidance and explain what is known. An unavailable location without an observed target is not proof of a closed Gate. Do not silently substitute a different Gate. |
| Player saves and returns | Preserve the compass visibility preference. Native logout cancels Gate registration and team reservations, so a reopened world starts without that cancelled assignment. Clear previous world/connection data and require a real new registration; never recreate the old team or destination from a screen cache. |

### Native contracts to preserve

The [native route review](alpha1/natural-route-owner-review.md) documents
`GateEntryManager.raidFinderRows`, native registration and remote matchmaking.
At this source family, finder rows describe loaded Overworld Gates within
1,024 horizontal blocks; ready teams have an existing ten-minute reservation.
Recheck the actual pinned owner before adapting it. A lookup that does not find
an unloaded Gate is not, by itself, proof that the registered Gate was cleared.
Use authoritative validity/expiry information and distinguish uncertainty from
confirmed removal without forcing remote chunks to load.

Accepting a Ranker Raid Contract, registering a destination, reserving helpers
and entering a Gate are different actions. The native method named
`completeRaidContract(player, false)` accepts a contract without paying it.
Do not infer a completed quest or reward from a method name or button label.
The reviewed native logout owner cancels the finder registration and team
reservation. Keep that session boundary: only the HUD visibility preference is
persistent, and remembered presentation coordinates cannot restore a cancelled
assignment. A fresh registration is required after leaving and reopening the
world.

Before entry, the first increment follows the last successfully registered destination. The
native finder can retain a previously reserved team at Gate A while accepting
a new destination at Gate B. This tracker follows B; it does not claim to
represent A's reserved team or alter native reservation precedence. Once native
entry begins, the owner removes the finder registration and records the active
raid. That active identity then drives preparation and entered status. Only an
entered active session with its exact native completion token can leave a
completed-result view after cleanup. A failed entry cannot restore registration
or receive a clear result from cached coordinates.

Guidance is a projection of the requesting player's existing native state,
not a second mission registry. Server-side authorization still controls which
destination and details the player may receive. Use a bounded refresh strategy;
do not scan every world entity, generate Gate sites, create chunk tickets or
expose another Hunter's private assignment to make the compass work.

Native tablet possession/access, career choice, license, Gate ownership,
readiness, costs and actual entry rules remain effective. The
[Gate access contract](PHASE4_GATE_ACCESS.md) requires checks at the real entry
boundary; a tracking marker grants no permit, ownership or reward.

Waystones retain the [existing discovery and travel guards](alpha1/waystones.md).
Navigation does not unlock a destination, teleport directly into a dungeon,
carry NPCs through a disabled provider route or permit escape from an active
Gate or advancement trial. A later map/nearest-discovered-Waystone shortcut is
only useful if the existing providers can support it truthfully.

The compass uses the right side of the world HUD, below the status-effect and
boss-bar bands and above the native bottom combat controls. It also keeps an
eight-pixel gap from the widest pinned native quest panel. Its original left-side placement
overlapped the native Ranger passive panel in the actual rendered client at
source `ded74b1413866aa4ebe74c1df9ffc6077391fd14`: only 168 of the expected 384
accent pixels remained visible at GUI scale 2. The correction moves the panel;
it retains the independent 90% framebuffer visibility requirement. Viewports
smaller than 390 by 240 GUI units suppress the compact overlay, while the
assignment screen remains available. The required rendered views remain
1280 by 720 physical pixels at GUI scales 2 and 3. At source `9bb50b8598ea20d2057076bfdbc37ebfdad1e687`, the original
[Alpha 1 run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48724189087)
passed the 12 original frames and all 11 navigation/Home frames with 23
navigation attestations. Review of the original scale-2 and scale-3 compass
images confirmed the actual native class HUD no longer obscured it. This is
source-bound development-client component evidence, not ordinary Survival
or packaged Windows gameplay acceptance.
The navigation evidence reader accepts the native unawakened level of zero,
as recorded in that original fixture and initialized by the pinned native
player owner. It still rejects negative levels and any before/after change;
the player state is not raised or rewritten to satisfy the reader.

## 3. Subsequent interface work

The highlighted **My assignment** tile opens the registered destination and
compass controls. Its original **Open Hunter Hub**, **Back**, and compass
controls remain, with **Operations / Raids**, **Career record**, and **Return to
world** as direct continuation actions. Compact windows shorten those labels
without changing the action. Operations and Career first restore the actual
native Hub supplied by the authorized tablet session, then send its existing
page request. The server rechecks the device/session and chooses the allowed
tab. A new local tab value or a copied native account is not used as proof of
access. Leaving that connection or world closes the assignment page.

The bound native tablet's ordinary Hunter Home now leads with the current
assignment and its next step. Its profile retains the server-provided rank,
level and available public balance; the balance comes from the existing
`PlayerGuildFunds` boundary, including its `WorldCredits` integration. Its guild
panel retains membership, role, guild progression, directory/raid links and the
original pending-invitation Accept/Decline actions. The layout used for those
buttons is also used for hit testing. The server's `RANKER` mode includes
ordinary guild members; owners, officers and vice masters use the unchanged
management Home. Career-choice/founder screens and computer access remain
under their original native presentation.

Readiness is reviewed at the real entrance: **Return to world** closes the
tablet, after which the player interacts with the Gate. That original entry
flow supplies current eligibility, team options, terms and rejection feedback.
The continuation UI does not poll the native entry snapshot, send an entry
mutation merely to inspect it, create a reservation, or bypass the current
dimension/distance, civic, ownership or readiness checks. The navigation
projection remains read-only.

For a witnessed clear, **Career record** opens the actual native progression
page and **Operations / Raids** offers the next selection. A clear marker or
current wallet balance is not presented as an individual reward receipt. The
existing clear/contract/payment owners retain their own settlement behavior;
this increment adds no claim button or second payment. An actual paid-run
receipt remains part of the ordinary Survival qualification, not a result
inferred from this Home layout.

The following broader interface targets remain candidates for separately
bounded follow-up work, selected from the native inventory:

- Make Home answer what the Hunter is doing and what action is available next.
  Explain registration, travelling, readiness, active raid and completion from
  real records. Do not manufacture a saved state machine alongside the owners.
- Explain each app's purpose in player language. Review Hunters, Native Hunter
  Hub, Hunter Society and Association before renaming or combining entry points.
  Keep the existing dark theme, working native routes, scoped fonts and Back
  behavior described in [Hunter Network](HUNTER_NETWORK_OVERHAUL.md).
- Present actual Gate requirements, team availability, fees/reward terms and
  rejection reasons. Display reward results from committed transactions. If the
  native owner pays automatically, do not add a second claim payment.
- Prioritize member actions for members and management actions for authorized
  officers/owners. Client visibility never substitutes for server permission.
- Link a supported service, training action, purchase or return to its existing
  destination. Show only real stock, prices, eligibility and facilities.
- Add concise actionable notices for genuine registration, expiry, readiness
  and reward events where an existing owner supplies those events. Keep their
  scope local; this does not require a new messaging service.

Only the Home, continuation and entrance-readiness explanation described above
are implemented by this bounded second increment. The remaining targets are
not claimed as delivered by that work.

## 4. Gameplay priorities beyond the menus

Use actual playtest findings to select a bounded change from this list. Adding
content is not a substitute for making one complete existing Gate run work.

| Priority | Bounded improvement target | Reuse and boundary |
| --- | --- | --- |
| Encounters | Improve a small set of packs, elites or boss situations so positioning, defense and target choice matter. | Reuse installed Gate/boss assets and encounter owners. Prefer readable behavior over health inflation; do not promise a new boss catalogue. |
| Class usability | Make the earned low-level role useful with normal attacks, defense and paid skills. Check relevant solo and party behavior for all six roles. | [Hunter classes](HUNTER_CLASSES.md) retains SLR class, rank, mana, cooldown, learned-skill and slot ownership; use Epic Fight/WoM movement and attacks. No second skill economy or early advanced-job grant. |
| Earned rewards and equipment | Make an ordinary successful hunt contribute to a useful purchase, craft or upgrade that can be used in the next fight. | Keep native loot, credits, inventory limits, recipes and transaction identities. Inspect balance before changing it; no free replacement wallet or duplicate clear payment. |
| Difficulty progression | Preserve the satisfaction of becoming stronger while harder native Gates remain meaningful choices. | [Native encounters](NATIVE_ENCOUNTER_BALANCE.md) distinguishes human rank from Gate threat and uses actual team power. Do not automatically scale every enemy to the player or overwrite earned rank curves. |
| Small NPC team reliability | Verify an existing eligible public team can be reserved, join the actual Gate, fight and return with correct equipment and outcome. | Reuse native membership, reservation, combat, injury and reward owners. The reviewed E/D public route requires at least two independent helpers, with up to four selected; do not invent a one-helper exception. |
| Death and recovery | Make loss, respawn, legitimate return/re-entry and persistent progression behave consistently through ordinary death and reload. | Preserve current Survival rules and native job/claim owners. Do not silently enable keep-inventory, reset awakening or use teleportation to bypass a locked Gate. |
| Bounded local consequences | Consider a small existing contract, reputation, service or outbreak outcome that the player can observe. | Reuse verified event/history/service owners. New mission types, additional guild benefits and new events remain candidates to scope after the main loop; they are not new unconditional release blockers. |

A rescue, extraction or elite-hunt variant may be a useful later experiment,
but only after inspecting the available objective and reward owners. A new
escort system, raid scheduler, NPC hiring economy or civilian simulation is
outside the first increment.

## 5. Execution sequence and status

| Increment | Concrete scope | Exit evidence | Status |
| --- | --- | --- | --- |
| 1. Registered Gate guidance | Native destination projection, compact direction/distance guidance, valid/empty/unavailable states and Home/action continuity. | Actual registration through the supported native screen; correct entrance guidance and invalidation; targeted native/persistence/rendered evidence plus ordinary Survival use. | Implemented; all four navigation native cases and the rendered supplement passed at the source checkpoint below. Ordinary Survival use remains unexecuted. |
| 2. Assignment continuation | Task-focused ordinary Hunter Home; direct native Operations/Career routes; return to the real entrance for current readiness; truthful clear/progression and balance presentation; retained member/invite flows. | Current-source rendered route/control evidence and native owner regressions. An ordinary accepted run through return and original payment remains separate Survival qualification. | Implemented; the bounded rendered routes and controls passed at the source checkpoint below. Ordinary earned clear/payment remains unexecuted. No new reward receipt or payment owner. |
| 3. Gameplay corrections | Fix demonstrated combat/class/reward/recovery problems in the existing loop, one bounded correction at a time. | Repeated real Gate runs, useful earned equipment, ordinary death/recovery and unchanged native progression/ownership. | Priorities identified; fixes depend on observed defects. |
| 4. Selected depth | Evaluate a small mission/encounter variation or local consequence and any remaining native-team reliability work. | A separately specified, playable and source-qualified addition using existing owners. | Candidate work; not implied completion or mandatory scope expansion. |

### Verified source checkpoint and remaining diagnostics

The original [Alpha 1 run at `9bb50b8`](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48724189087)
finished with five of six jobs passing: source/build (1,692 Python tests and
1,534 JVM cases), actual packaged two-process save/reopen, rendered components,
all 170 legacy class cases, and optional-Society absence. Native components
finished all 78 cases with 77 passes; the existing civilian walking-custody
case reached its unchanged 500-tick deadline. All four navigation cases passed.
Its original failure has no phase or body/path snapshots, so whether physical
arrival or the later offscreen return stalled remains unknown. Bounded passive
observations are added to that fixture without changing its deadline,
geometry, admission, movements or arrival assertions. Its source compiles. A
local single-case flat-world diagnostic selected the intended case but stopped
during startup because the original Alpha settlement guard requires its normal
generated settlement plan. That attempt executed no walking case and supplies
no reproduction or acceptance evidence; the guard remains unchanged.

The separate [broad run at the same source](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48724189160)
recorded 24 failures among 1,196 native cases; those failures are neither waived
nor counted as passes. Its remote-caster rendering reached all five captures,
then the owner-menu probe ran after the original host had released its native
Sans qualification. This checkpoint moves that existing menu probe before the
original Constellation cast, within the host's live qualification scope, and
checks actual eligibility/channel readiness before opening it. It does not
create another owner or change production eligibility. The changed test
lifecycle needs its own actual rendered execution.

These are historical results tied to `9bb50b8`, not a pass assigned to later
commits. No whole-overhaul or release acceptance follows from this checkpoint.

Inspect and reuse existing implementations before each increment. Commit and
review cohesive changes separately; do not import unrelated branches solely
because their tests passed in isolation. Keep package qualification separate
from implementation progress. This plan sets no invented completion percentage
or calendar promise.

## 6. Real Survival acceptance and evidence

Follow the existing [natural Survival route](alpha1/natural-survival-qualification.md)
and its [manual observation launcher](alpha1/manual-natural-client.md). Use a
new disposable normal Survival world on the exact candidate, ordinary controls
and earned tablet/resources. Retain the source, dependency/configuration hashes,
world identity and original observations. Component fixtures support individual
claims; they do not replace a natural playthrough.

| Check | Required observed result |
| --- | --- |
| Registration to entrance | Accept a real eligible job, register an actual Gate and reach that same entrance using the guidance. Native Gate UUID/location agree; the tracker creates no Gate, team or reward. |
| State and access | Empty state, readiness delay, eligibility refusal and actual closure/expiry are understandable. Refreshing or repeating an action grants no access, currency or items. |
| Normal travel and dimensions | Walking and permitted discovered-Waystone travel retain valid guidance. Dungeon entry stops misleading Overworld bearings; navigation does not bypass existing travel restrictions. |
| Combat, clear and reward | Use normal combat and paid class skills, finish the original objective, observe original drops/payment and return through the legitimate native exit. The tracker does not claim a clear from a missing entity. |
| Next-run usefulness | Spend earned currency or materials through real finite stock/crafting, equip the result and use it in another encounter. Keep actual before/after transaction and item evidence. |
| NPC participation | Where the existing party route is used, observe actual native helpers entering, fighting and returning. An abstract completion record is not proof of physical participation. |
| Death and same-world reopen | Observe ordinary death and recovery, save, close and reopen. Retain legitimate class/rank/progression, inventory/currency outcomes and the compass preference. Respect native logout cancellation: no restored registration/team, duplicated rewards or resurrected target. |
| Controls and readability | Review the actual HUD and screens at the user's GUI scale 2 and a compact supported size. Direction, text and buttons remain readable without covering normal combat controls. |

Preserve the legitimate Cartenon/System and first Job Change requirements from
the baseline contract. Tracking, interface changes and test fixtures must not
grant their eligibility. Targeted regression checks should cover concrete
changed behavior; broaden verification only for affected owners or required
release gates. Record failed, incomplete and unrun cases explicitly. Automated
input or screenshots are not a claim of human combat-feel acceptance.

## 7. Preservation and release boundary

Work stays on the isolated development branch. Preserve stable IDs, original
earned records, published artifact bytes, active pack pins and existing player
saves. Avoid save-format changes for a read-only destination view. If a later
change requires migration, document and qualify it explicitly against the
profile's existing refusal/preservation rules before touching a real save.

Full Monarch/Sans redesign, advanced uncapped progression, Tellus/CityWorld,
municipal utilities, regional freight, autonomous construction/reconstruction,
large populations and dynamic eras remain in their approved later lanes.
No physical transport dependency is reintroduced for a compass or job route.

Starting this overhaul does not itself publish a new release, merge main or
activate Test Studio. Follow [RELEASING.md](RELEASING.md),
[PACK_RUNTIME_DELIVERY.md](PACK_RUNTIME_DELIVERY.md) and the Alpha handoff's
applicable acceptance/promotion rules. A future deliverable must identify its
exact source, actual test results, remaining limits and a new artifact identity;
it must never replace the original Alpha 1 download under the same identity.
