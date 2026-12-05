# Optional native NPC System: clinical template

This implements the first reviewed NPC actor adapter under
[NPC and Monster Progression §8](NPC_AND_MONSTER_PROGRESSION.md#8-ordinary-hunters-and-optional-npc-system-users).
It supplies a real prospective quest, an earned reward in the original NPC
progression record, and private custody of already owned original items.
It does not claim that the pinned player System APIs support NPCs.

## Explicit world choice and authored calibration

`/hunterevolution npc_systems enable` enables new opportunities. The independent
option defaults to false; enabling NPC growth, supernatural combat, Authority,
the calendar, or this addon does not enable it. Disabling the option prevents
new acquisitions and deposits. An already acquired quest still consumes its
later completed objective with a terminal `DISABLED` receipt, without XP.
Owned items remain withdrawable.

The first template is `clinical-v1`. Its fixed cohort is one of 256 SHA-256
buckets of the world seed, typed original Hunter UUID, and template identifier.
Rank, family, class, morality, personality and player strength are not inputs.
Repeated work or reloading cannot reroll the cohort. This is an **authored
provisional rarity**, not a measured population or gameplay balance result.
No existing profile gains a System by loading, saving or scanning its history.

The quest's 28 raw XP is a deliberately modest authored starting value equal
to the pinned rank-one native training minimum. It is not a measured balance
result. The existing canonical efficiency or original native potential scaling
still applies. Ordinary support XP from the same real appointment remains the
separately reviewed seven raw XP described in
[Medical Support XP](MEDICAL_SUPPORT_XP.md); acquisition itself adds no quest XP.

## Actual clinical producer and one prospective objective

The source remains `ProfessionDutyService` / `MedicalDutyService`, including the
existing local physical medic, eligible patient, finite daily professional-work
slot, quiet period, line of sight, native healing event and actual health gain.
The existing medical observer proves a bounded real hostile wound and consumes
that wound as health is restored. It rejects cancelled, farmed or non-hostile
damage, arbitrary health writes, unsupported healing and invalid identities.
Raw saved health does not recreate wound evidence after load.

An enabled member of the rare cohort acquires the template only when a new
original appointment commits a full two HP of proven recovery. The acquisition
receipt identifies the original medic, original patient, original aggressor,
wound, actual restored health and native work cycle.

Acquisition opens one objective: complete another full two-HP appointment in a
later original Society work cycle for a **different patient** and a different
proven wound. The original service's once-per-day admission remains in force.
New partial or same-patient appointments can update the observed source, but
they cannot complete the objective or become deferred reward claims. A terminal
objective has no repeatable rewards or automatic follow-up quest.

The medical producer privately constructs a synchronous one-use completion
capability. The System owner privately constructs a separate completed-quest
capability only while that original work transaction is still current. The
growth owner precomputes the terminal quest receipt and canonical XP transition
before committing them to the same original `HunterSocietySavedData` authority.
No public method accepting a label, XP amount, arbitrary Hunter UUID or forged
work counter can construct this completion capability.

| Original recipient | Settlement |
| --- | --- |
| Already adopted continued growth, both relevant policies enabled, valid native progression policy | Add 28 raw XP to the same `EvolutionProgress`; preserve real training/raid/win counters, rank history and the medical receipt. |
| Continued growth disabled or System disabled | Consume the completed objective as `DISABLED`; no banked XP. |
| Unadopted native actor, original dynamic progression available | Call the original `HunterProgressionRules.awardXp(28)` under its existing level/potential rules. A scoped identity guard prevents that System call's generic observation hook from adopting continuation. |
| Quarantined or invalid growth | Preserve original growth bytes and consume the completed objective as `QUARANTINED`; no reward. |
| Already terminal objective | No additional settlement. |

The ordinary `awardEvolution` requirement for actual new training/raid evidence
is unchanged. The dedicated quest arithmetic is package-private and reached
through the original completion capability. There is no second XP balance and
no training-session, raid, win, personal story or restricted-family reward.
Family ownership, mastery, native resources, God/Authority/Ascension conditions,
and the player-exclusive Sans restriction retain their existing owners.

## Private inventory with one original item owner

The inventory uses capacity **nine original commerce lots**. The same
`CommerceState.Lot` retains its UUID, native Hunter owner, original serialized
`ItemStack`, price and transaction history. Private storage changes that lot's
status to `SYSTEM_STORED` and records its acquisition receipt and storage tick.
It creates no second stack, player vault, mirrored container or item balance.

`NativeNpcSystemActor` is a short-lived authenticated capability resolved from
the actual loaded canonical Overworld `HunterEntity`. It verifies the server thread,
current native SavedData, exact current profile, current service owner, physical
presence UUID, healthy System record, native life status and suppression state.
A recreated body, old profile after reload, arbitrary entity tag or foreign
Hunter UUID cannot substitute for that actor. No player packet or public
directory exposes its private contents. Cross-dimension access is unavailable;
the existing country/stock owner describes the Overworld and is not inferred
from another dimension's coordinates.

Deposits require the explicit option, a healthy idle actor, local original stock,
available capacity and a precisely decodable original item. Only finite items
already supported by the reviewed `NpcArtifactUse` adapter can enter. Equipped
or selected items, armor view leases, auctions, bids, freight, refining,
workshop holds, duty stock, dungeon materials, printed collectibles and unique
Aegis custody cannot enter this ordinary private path. Unknown or malformed
item data remains with its original owner.

The existing native artifact decision uses private reserves only after finding
an actual supported need, target, effect and accessory slot. It withdraws only
the chosen original, then applies the unchanged native charge debit, saved
family cooldown and effect transaction. A stored item is not a free use and
cannot evade equipment slots or cooldowns. Private reserves also count toward
the existing automatic purchase preference so storage cannot induce duplicate
purchases. An idle actor can stow compatible unused original reserves through
the same admission checks.

Withdrawal remains available while the option is disabled. It returns the same
original to ordinary custody at the authenticated actor's physical country.
Original terminal-owner maintenance releases valid private custody before the
existing retirement/estate logic runs. Missing owners, mismatched acquisitions
or quarantine preserve the item for recovery; no replacement owner or live body
is fabricated.

## Persistence and compatibility

The optional profile field `huntersgates_npc_system` has an exact schema and
field set. Absent records stay absent. Unknown versions, extra fields, malformed
source identities or mismatched native owners preserve the original field in
an independent System quarantine. That quarantine does not replace, clear or
repair the growth/power quarantine. Native profile replacement preserves the
same identity's System record through the existing original owner hook.

Evolution policy remains schema 2 until the System option is first explicitly
enabled; adopted policy schema 3 retains the flag even after disable. Commerce
remains schema 1 until the first actual private deposit; adopted schema 2
retains this history even after every item is withdrawn. The private custody
subtag has its own exact schema. Capacity and conflicting item leases are
validated on save and load. Older untouched optional fields and original
item components are not silently rewritten to adopt this facility.

All native profile hooks remain inside the existing conditional Hunter Society
mixins. The global option itself does not load optional NPC providers. The
existing player System capability, private vault, archive, quests and personal
story are not used as NPC storage or impersonated by this adapter.

## Focused qualification and limits

The isolated Java 21 production compilation passed. A focused small-heap JUnit
run passed **59 tests**, including **21 new** strict state/codec, original-lot
invariant and independent-policy tests. These test fixed rare identity,
prospective source order, distinct patients, disabled terminal consumption,
canonical arithmetic without counter forgery, exact codec rejection, nine-slot
capacity, conflicting custody, and unchanged legacy schema behavior.

`NativeSocietyNpcSystemGameTests` supplies three native producer-path cases:

1. Real hostile wound and native quiet ticks → original appointment → rare
   acquisition → later distinct patient's original work → canonical reward →
   whole native save/load and producer replay rejection. An equally authentic
   source outside the cohort remains without a System.
2. Disabled acquisition, disabled completion, unadopted original-native XP even
   with continuation enabled at settlement, preserved growth quarantine, and
   reload/re-enable without banking old work.
3. Real acquisition → actual seller item and funded original auction → same-lot
   private custody → private/public access checks → whole native reload → real
   artifact urgency, original charge and deadline → safe disable withdrawal →
   independent System quarantine and original terminal-owner release.

The fixtures disclose their controlled prerequisites: cohort-selected original
UUIDs, native career and continuation setup, finite original wallets and seller
items, real survival logins, real native hostile attacks, and advancing the
original Society cycle for the next work or auction day. They do not manufacture
successful work/training/raid counters. Reload checks use the actual whole
Society codec; they are not a claim of process-restart gameplay. **All three
native cases passed**, first in the focused integration and then in the combined
local run of **483 unit cases and 52 native cases**, with no failures or skips.
The coupled original medical-support cases also passed. A real login-teleport
fixture correction placed the second patient through the native connection and
acknowledged its emitted packet; medical distance and quiet-period admission
remain unchanged. Exact committed-source hosted qualification follows this
local run.

This first template does not implement a general NPC System catalogue, private
player GUI, instant stat allocation, personal-story quest replay, NPC reward
items, unique relic acquisition, or any new family/Authority bypass. Those
facilities require their own reviewed native actor adapters and real producers.
