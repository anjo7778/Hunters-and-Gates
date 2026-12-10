# Alpha 1 natural survival qualification

This is an executable acceptance route and a record of its current gaps. It is
**not a completed playthrough or a release pass**. The source additions below
must still compile and run on the final pinned candidate. The handoff's real
survival, ordinary input, same-world reopen and target-platform requirements
remain required even when the native components pass.

## The default route and its owners

The reviewed native input is `SLR1.3.3.jar`, SHA-256
`06faf641fa6e294c8d33029458bd4a5fd70eee1a00ceadd3ff0fbc57495ecbeb`.
These prerequisites were checked against that binary's actual methods and
must be checked again if the pack pin changes.

| Stage | Player action and required observation | Native authority |
| --- | --- | --- |
| Evaluation | Use the real Association evaluator, hold contact, accept its result, receive its class/rank, native starter rewards and Hunter ID once | `HunterEvaluationManager`, `HunterEvaluationRewardService`, `HunterClassRegistry` |
| Registration | Use the generated service lectern, Association page, `Register`, then `Collect license` when available | `CityInstitutionService`, `SocietyPortal`, `CivicService` |
| Ordinary hunting | Accept a real available mission/contract, enter an eligible ranked Gate, fight with normal inputs and class skills, obtain real drops/rewards and use its original return | Original native Gate, dungeon, combat, quest and reward owners |
| System | Complete the native Cartenon offer and Temple encounter, then accept the actual pending awakening choice | `CartenonTempleManager`, `CartenonProgressSavedData`, `SystemPlayerAccess` |
| Level 40 | Earn XP through the enabled native gameplay loop; preserve receipts identifying how XP and money were earned | Original SLR progression and reward owners |
| First Job Change | Enter the visible native Job Change quest, complete the original Igris encounter and advancement phase, then select Shadow and finish its presentation | `JobChangeQuestEntryProcedure`, `JobChangeQuestManager`, `JobChangeAttemptSavedData`, native Vessel claim owner |
| Continued play | Spend earned money, craft/equip earned gear, discover/use Waystones, recover from normal death, save and reopen the same world | Existing economy, inventory, equipment, Waystones and persistence owners |

Evaluation is class/rank awakening. It does **not** grant System eligibility.
The native ordinary Cartenon offer requires 1–3 distinct eligible dungeon boss
clear tags, with the count determined from the player's stable UUID. Its native
guard checks the dimension paths `dungeon_dimension_d`, `_c`, `_b`, `_a`, `_s`
and `_snow`; it does not check the Gate's displayed rank. In the pinned SLR,
`DatapackDungeonGateHandler.destinationFor` sends both E and D datapack Gates
to `dungeon_dimension_d`, so a genuine eligible E datapack boss clear can
contribute. The original boss-credit and active-participant checks still apply.
Neither evaluation nor an isolated clear establishes the complete survival
route. See [the native route owner review](natural-route-owner-review.md) for
ordinary D team admission, helper attribution, tablet access and earned income.
Do not write the clear history or spawn an offered Gate as a substitute.

The separate `soloLevelingStoryMode` introduction defaults to false in the
pinned native gamerules. It has its own world owner and introductory encounter.
Enabling that alternative is a distinct configuration and qualification; it
does not prove the default route described here.

Native first Job Change defaults are level **40** and **50** advancement
points. Unlock depends on the System, level, no existing job, original quest
state and the Overworld. The internal `startDungeonRun` and `unlock` helpers
perform native mutations and are not player admission APIs. Call the actual
quest entry action or interact with its native UI/portal. The reviewed player
action `JobChangeQuestEntryProcedure.execute` checks native quest visibility,
current trial state, dimension and retry admission before it starts a run.
Writing `unlocked_quests`, `jobtimer`, `jobadvpoint`, the attempt ledger or a
Vessel claim is controlled setup, never naturally earned eligibility.

## Player execution and evidence

Start with a newly created **normal Overworld Survival** save using the exact
Alpha 1 candidate, required Society runtime and pinned dependencies. Keep the
selected default profile and normal progression requirements. Record the
candidate source, artifact/dependency hashes, configuration, seed, world
identity and start state. Use the existing bound controls shown in Minecraft's
Controls screen; this document does not invent default combat key mappings.

1. Walk into the generated Association. Its Alpha template now reserves the
   real native evaluator four blocks into the central aisle from the entrance.
   Use the physical evaluator. The original screen is
   `HunterEvaluationScreen`; hold the contact chamber until scanning starts,
   wait for the original result, choose `ACCEPT RESULT`, then `CLOSE RECORD`.
   Record the selected class, any style, rank, native card and starter rewards.
   Reopening must lead to reevaluation without duplicating initial rewards.
2. Use the Association's actual service lectern. Open Association and use
   `Register`; collect the license when offered. Record the real native
   registration and public rank. Guild membership is optional: either join
   through the existing recruitment process or keep an independent Hunter.
   Neither path may require an administrative membership assignment.
3. Discover and activate the local native Waystone by ordinary interaction.
   Reach the other selected settlement by normal movement, discover its
   Waystone, and test travel between the two actual native destinations.
   Keep the original discovery requirement and approved travel guards. An
   undiscovered destination or a fixture relocation is not a traveled route.
4. Take an available mission/contract from the existing Hunter interfaces.
   Record its exact native identity and terms. Enter an actually present
   ranked Gate through its original interaction and readiness checks. Fight
   with normal attack, defense, movement and paid class skills; collect drops,
   complete the original objective and return through the legitimate exit.
   Record the entry/instance identity, combat, clear, payment and return, not
   just the final wallet or level. Repeat this loop with normal survival
   preparation until the native Cartenon offer becomes available.
5. Enter the offered Cartenon Gate through its real interaction and play the
   native Temple encounter. The original awakening choice appears only after
   its actual encounter conditions. Accept that original prompt and verify
   the System and native accepted Cartenon record. A direct capability write,
   synthetic damage event, scripted death callback or fabricated pending-choice
   flag does not complete this step. The detailed encounter and default offer
   route still need an actual playthrough; they are not certified by the
   evaluator component.
6. Continue genuine hunts, native quests and permitted economic activities to
   earn level 40. Buy an item with earned currency through the real finite
   shop, craft or commission usable gear from earned materials, then equip and
   use it. Keep transaction/item identities and before/after balances. Verify
   that insufficient funds and an unavailable stock item fail without a debit
   or fabricated delivery. Do not inject money, materials, loot or XP to make
   a natural receipt pass.
7. Open the now-visible native Job Change quest and use its entry action from
   the Overworld. Defeat the real Igris encounter and earn the original
   advancement points through its actual eligible kills. Select the admitted
   native Shadow route through its normal selection control. Wait for the
   native Shadow presentation to finish. Record the same original attempt,
   unique native claim, identity, finished quest and post-trial return. A
   selection screen or a pending presentation alone is incomplete evidence.
8. Resume the ordinary loop after the job change. Exercise normal death and
   recovery with the pack's actual rules, including equipment/resources and
   access. Save and quit, close the process, launch the same immutable pack,
   and reopen the same world. Verify class/style/rank, System, native job and
   claim, research, equipment, money, registration, mission records and actual
   discovered Waystones. Repeat a purchase and a journey after reopen to
   expose stale ownership and duplicate reward/payment defects.

Keep native and rendered receipts for those actions. Screenshots can show a
window, scene or result but cannot establish ordinary keyboard/mouse use,
normal damage or the origin of money and materials by themselves. Windows
singleplayer startup, practical controls, frame/tick/memory behavior and human
combat/visual acceptance remain their own release gates.

## Added native evaluator components

The rendered settlement fixture now also drives the real initial contact hold,
result acceptance and close-record controls in the generated evaluator, then
the physical Association's `Register` and `Collect license` buttons before any
fixture funding or relocation. It retains exact before/after native rewards,
class/rank, registration and bound credentials, with no XP, level, System/job
or wallet grant. This added route still requires an actual final-source run.
Its later shopping/travel setup is explicitly controlled, so a complete
component pass cannot qualify the full natural-survival route.

`Alpha1AwakeningGameTests` adds two required cases under the actual Alpha 1
policy and original default story setting:

- `nativeEvaluatorCommitsOneInitialClassWithoutGrantingSystemOrProgression`
- `nativeEvaluatorRejectsForgedOutOfRangeAndMissingStationActionsAtCommit`

Each begins with `TestHunters.unawakened`, the real SLR capability, Survival
mode and an original evaluator block entity. A real in-memory game connection
is registered with the native network loop, reusing the connection lifecycle
of `NativeSocietyGatePreparationGameTests`. The server drives the actual player
ticks and original session deadlines. The fixture invokes the original block
interaction and native session actions; it never edits a timer, stage,
class/rank, System flag, level, XP, currency, quest history or reward inventory.

The component observes the original phases before accepting. It checks native
class/rank, exactly one Hunter ID, original initial-reward markers and refusal
to enter the unearned Job Change through its real player action. Duplicate
acceptance, stale session tokens, another player's token, out-of-range requests
and removal of the actual station must leave native state and rewards intact.
Negative commit checks run at a genuine eligible decision phase, followed by
the positive native acceptance; they cannot pass merely because no player was
ever eligible. Actual player NBT save/load and a real reevaluation session
check the reward/session persistence boundary.

The station, arena, connection and position are controlled component setup.
These tests are not physical settlement discovery, a natural Gate fight,
Cartenon, Igris, complete first Job Change, rendering, physical input or a
whole-process reopen. The seven earlier Alpha class/NPC cases deliberately
supply historical or prepared eligibility and keep that disclosure.

## Read-only journey observation

Use the separate [manual natural-client launch and resume instructions](manual-natural-client.md)
for human play with only this passive observer. That development-source path
has its own fresh UUID directory and guarded same-source resume. The packaged
Windows client remains a separate manual installation and qualification.

`Alpha1NaturalJourneyObservation` is included only in the Alpha 1 client test
source set. It activates for `huntersgates.alpha1Client=true` or an explicit
`huntersgates.alpha1NaturalObservation=true`, and only records an integrated
server using the real Alpha 1 policy. The existing launcher supplies
`huntersgates.alpha1Source` and `huntersgates.alpha1Run`; a manual run without
source binding is recorded as unbound.

The observer writes a new uniquely named JSON document in
`alpha1-natural-evidence` under the test game directory. It reads native
class/rank/System/level/XP/wallet/job, inventory digest, evaluator markers,
Cartenon records, trial state, dimension and instance identity. It records
actual login, logout, server-stop, death, respawn and attributed entity-death
events, plus command root names without collecting arguments. It never changes
world state or calls a quest/reward mutation. Sampling is once per 20 player
ticks; routine file flushes are bounded to 200 ticks, with immediate lifecycle
flushes. At 4,000 events it reports the omitted count instead of silently
claiming a complete trace.

The state now records `public_currency` separately from private native SLR
`native_gold`. It reads only an already-existing Credits saved owner through
the native storage lookup; it never initializes the currency owner, an account,
or a payout. A healthy builtin owner exposes the player's actual public balance
and whether the loaded configuration permits payment. Missing or unreadable
owners are recorded as unavailable without inventing a zero balance. The bank
backend uses the pinned Lightman's Currency provider's existing server cache.
Its `hasAccount` check must succeed before the observer reads that
same existing personal account on the server thread. Only its real main-chain
balance is reported; the observer never opens an account or invokes the ordinary
lazy bank reference getter. An unavailable or different provider, missing account,
unreadable balance or legacy public wallet remains explicitly unobserved. A bank
balance alone does not certify that all native payment prerequisites are met.

Up to 32 existing native payout receipts belonging to this player are retained
per state sample, ordered by original receipt ID, with the original owner,
amount, reason and paid flag. The total and omitted count are explicit. These
are the existing currency owner's limited native payout liabilities, including
supported signing bonuses and guild settlements; they are not a complete shop,
Gate, quest or wage transaction history. An observed balance or payout record
does not establish how every purchase was funded or prove natural progression.

The Cartenon lookup likewise uses the pinned native saved-data factory with
`storage.get`. The original `CartenonProgressSavedData.get` creates its owner
when absent, so the observer no longer calls it. The test-only observer reads
only the existing private `FACTORY` field once; it does not replace it or invoke
a private mutation. If that field is inaccessible or no readable original owner
exists, `cartenon_observation` reports the limitation and the resolved/accepted
flags remain unobserved. The native quest, class and Vessel accessors used here
were checked against the pinned binary to avoid changing player progress.

An automated rendered component must call
`recordFixtureInput(player, description)` before any supplied funds, progression,
materials or other setup. That method annotates evidence only. It cannot make
the setup natural or authorize a gameplay write. Keep rendered trade setup
separate from a later genuine economic journey.

The document always says `observations_only_not_accepted` and
`natural_survival_accepted: false`. A native state transition does not prove
what caused it; an XP/wallet increase cannot be authenticated merely because
an enemy died nearby. Commands and declared inputs are useful disclosures,
not a complete detector of outside writes. Repeated login sessions in the
same client process are recorded separately from whole-process reopen proof.
An independent review of actual inputs and original owner receipts is still
necessary. No observed milestone automatically turns this log into a release
pass.

## Concrete remaining automation and acceptance gaps

| Gap | Existing evidence that does not close it | Required next evidence |
| --- | --- | --- |
| Default natural Gate/Cartenon driver | `RenderedClientSmoke` directly assigns a class in its awakening setup; native Gate components deliberately construct instances and use controlled combat | Real fresh player entry/combat/rewards/return, distinct qualifying boss clears, naturally offered Cartenon and actual accepted encounter |
| Earned economic and level progression | `RenderedModernWorldSmoke` supplies a large customer wallet and observer relocation; the prepared class case supplies level/selection eligibility | Native causal reward/transaction records and actual play from fresh evaluation through earned level 40 |
| First actual Igris/Shadow journey | Prepared level 40 selector tests verify claim/admission/identity, not earned attempt history or completed presentation | Actual Igris attempt and eligible advancement kills, normal selection and native presentation completion |
| Whole-process persistence | Native player NBT round trips and same-process reconnects cover narrower boundaries | Exact candidate shutdown/relaunch with the same save and conserved owned state, followed by useful gameplay |
| Ordinary input and target platform | Automated control invocations, native assertions and captured frames | Human keyboard/mouse play and Windows singleplayer performance/delivery evidence |

No existing fixture reviewed here automates the complete default natural
survival route. Completing the new evaluator tests cannot remove these
blockers. Failures must retain the original step, source, state and action
evidence; do not substitute fixture grants, remove enabled assertions or
rename partial execution as a natural survival pass.
