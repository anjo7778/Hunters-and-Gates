# Phase 4 civilian, property, training and delivery services

This document describes the implemented development contracts and their evidence.
It is not a pack promotion or a substitute for the complete fresh-world/rendered
transport acceptance gate.

## One authoritative save and simulation clock

`CityLifeState` is attached to the existing `HunterSocietySavedData` through
`SocietyServicesState`. `SocietyServices.tick` advances it under the existing
native Society simulation cycle and a bounded work budget. There is no parallel
wall-clock simulation, second player wallet, second Hunter biography, or second
gate owner.

The outer services schema is version 2. The exact prior version-1 envelope
containing life/civic/commerce migrates to empty city-life and transport domains.
Unknown or inconsistent data preserves the original entire extension in
quarantine; it does not expose partially decoded accounts or replace an unreadable
save with defaults. The city JSON decoder validates field sets, ranges, references,
money conservation and bounded lists. In-development schema-1 city payloads changed
during this unshipped feature branch. Reusing a disposable world from an earlier
WIP may therefore quarantine that WIP extension; fresh acceptance worlds are
required. That does not change the legacy Phase 3 migration contract.

Principal limits include 16,384 property records, 8,192 civilian identities,
4,096 households, 8,192 businesses, 512 incidents, 512 Hunter travel attachments,
1,024 training reports, 16 simultaneous practice sessions, and a configurable
0–64 nearby civilian density. Commissioning uses only completed infrastructure
receipts. It never forces construction chunks.

## Civilian society and economy

Civilian identities use ordinary native villagers as physical views. Their UUIDs,
households, names, adult ages, homes, employment, positions, health, daily routine,
gold and trip IDs are saved independently of Hunters. They receive no fake native
Hunter profile, combat power family, rank progression or loot privilege.

An apartment commissions twelve two-person households. A designated occupied
house commissions one; an empty listing remains available to the player. Homes
authorize their actual residents. Employment is bounded by business staffing,
uses local facility kinds, and fills essential medical/police/fire posts from
existing eligible citizens as those facilities become ready. It does not create
new biographies to staff a building that has just loaded.

Routines choose home, work/study, shopping and leisure periods. Wages require
actual working attendance and are paid from the employer's finite cash once per
native cycle. Necessities transfer the resident's existing gold to the business
once per cycle. Initial public capital is issued once per country, then split
into business and household balances. Money crossing the native player/Hunter
wallet boundary is explicitly accounted for; no commodity purchase or fare is
silently minted.

Nearby views use loaded collision-free activity points rather than piling every
resident on a single doorway. A committed trip retains an existing visible
civilian, tags the exact ticket, and moves them toward the departure entrance.
The production road materializer then navigates/boards that same villager. The
ordinary city routine retains both the approaching and seated traveler. Native
save/load reconnects the same identity. Distant views are checkpointed and removed;
the shared transport state carries the trip without loading the whole route.
Visible waiting passengers cannot finish by the distant-cycle shortcut. Explicitly
disabled traffic remains a supported simulation choice rather than freezing the
economy. Marked crossings use the actual road signal permission API.

## Built property, access and useful services

Purchase and rental operate on complete, automatically generated facilities.
Listing versions reject stale concurrent purchases; native gold is debited only
after validation. Titles, guest grants, rentals, expiry, installed equipment and
upgrades survive the native checkpoint. Keycards describe a title but do not grant
authority independently of the saved owner/lease/guest registry: copied or revoked
cards cannot bypass it.

Access covers actual interaction, building alterations and physical entry.
`CityPropertyAccess` checks the completed private volume on the server player
tick and returns an unauthorized or revoked occupant only to a verified loaded
exterior point. It permits exit, does not overwrite terrain, does not force
chunks, and does not choose an arbitrary world spawn. The exterior lectern
terminal stays available for listings. Public and civilian pathing remains usable.

Shops supply actual native food items with native-wallet payment, finite saved
stock and paid supplier restocking. Stock cannot restock repeatedly within one
cycle. Hospital/clinic treatment heals an actual injured player by a bounded
amount, costs native gold, and shares a persistent once-per-cycle recovery limit.
Civilian patients travel to a completed medical facility and pay from their own
or an existing finite public account. Garage services use the same property
ownership/rental permissions as residences.

## Training: actual bounded practice

Training rooms and equipment anchors come from the original generated facility
templates. Public capital facilities begin at a higher grade than regional ones.
Paid private installations use native gold, upgrade real blocks/equipment, and
remain limited by the facility's containment. Supported scenarios include actual
practice targets, timed/reflex/precision/endurance work, gravity changes,
recovery, measurement, power tests, learned-ability laboratory experiments and
discovered-enemy replay.

The session has a real underground arena, fixed duration, bounded entities and
constructs, shared native power restrictions and a low-health emergency stop.
Arena containment includes its walkable floor; only the horizontal edges are
inset. Shared power execution, ordinary melee, effects, native boss projectiles,
mob griefing, explosions, player building actions, logout and restart cleanup are
handled. Native mana and learned-ability ownership remain the original contracts.
Laboratory reports record only abilities that really executed; they do not unlock
invented fusion progression.

Replay requires the player's actual native gate-clear history and recorded enemy
kill statistic. The supported controlled native set is Husk, Skeleton, Spider,
Wither and Warden, with boss grade minima. This is not a claim to clone every SLR
or expansion boss. Targets use native entities/renderers and real attacks but
cannot produce real gate loot, valuable death drops, XP, native raid rewards or
repeatable free healing. Damage reports measure actual health/absorption loss,
not overkill. Temporary gravity, owned constructs and simulation-induced effects
are cleaned up; pre-existing effects resume with elapsed duration deducted.

## Disasters, recovery and reconstruction

The connected autonomous producers are the native gate-break lifecycle,
observed native ordinary-fire ticks, and actual native road-vehicle collision
transitions. The latter two retain their separate presence, motion, ownership,
funding and protected-property checks. Existing
workers and affected residents receive real emergency trips; poverty does not
block the zero-fare rescue service. Medical workers attend the hospital, other
responders attend the shelter, injured residents use the medical destination,
and closures belong to the source incident. Resolving one incident cannot reopen
a manual closure or another incident's overlapping closure. Native monster combat
remains the native responder owner's decision.

After native resolution the saved incident progresses through recovery and
releases citizens only when no other active incident still needs them. Real
public explosion damage records the original non-container block state palette.
Reconstruction uses loaded air only, a finite public budget and a workshop
payment. It excludes private/leased properties, inventories, fluids and changed
replacement blocks. A living/collidable occupant postpones a block repair rather
than permanently abandoning it. Loose drops remain intact.

The exact native deadline, break, red-gate and escaped-threat implementation is
recorded in [the ecology audit](PHASE4_GATE_ECOLOGY_NATIVE_AUDIT.md). The
persisted mistaken public assessment keeps native rank, payment and entry
authoritative. The original hidden double dungeon uses two real native combat
chambers and requires both bosses; its passage opens after the first actual boss
death without a puzzle or duplicate completion owner. Native fire response
requires an existing present firefighter and finite payment. Road recovery
preserves actual passengers, refunds, native cargo and other closures, and
returns freight only at the matching real garage after the paid recovery.
The full native checkpoint below executed these behaviors; rendered journey
acceptance remains a separate gate.

## Native Hunter travel

`HunterCityTravel` attaches to successful native guild gate occupancy, independent
group assignment and gate-break responder selection. Journeys reference native
Hunter/operation IDs, actual facility entrances, a real transport ticket, the
final gate approach and the native presence UUID. They use native `marketGold`
and the existing Society clock. Native guild roster cancellation and independent
group cancellation remain authoritative.

An existing native Hunter walks to boarding and rides the actual native vehicle.
`TransportHunterBridge` reuses that exact entity. Distant retirement invokes the
native physical-state save and managed discard, while the attachment preserves
the view UUID for the native factory. A visible final approach uses real native
navigation. The native Society cycle is a full 24,000-tick game day; it remains
the financial and biography clock. Short journeys use transport seconds derived
from the existing saved Minecraft game time, under the same Society coordinator.
Distant first/final walking uses that shared transport clock without forcing
chunks. A loaded civilian or Hunter walking leg can complete only when its real
body reaches the ready destination. Materialization respects the native
48-Hunter budget.
Native raid combat timing is deferred until arrival, then retains its original
duration. Repeated callbacks do not charge again or create another operation.

The integration is deliberately attached to native gate operations, not a claim
that every older native abstract Hunter activity now has physical city travel.

## Addresses and exact native freight

The infrastructure plan supplies deterministic addresses and public terminal
identities. Freight uses existing transport services and native fare payment.
The server escrows an actual held `ItemStack`, including native components,
custom data and wear. Its saved private payload binds the exact sender,
recipient, origin, destination, trip and cargo ID. Arrived cargo is claimable
only by the recipient at the correct completed destination with inventory space.
Pre-dispatch cancellation can return the same item; there is no mid-route cargo
teleport. Claim creates a tombstone and retires only the matching terminal trip.
The native proof uses a damaged, uniquely named/serialized diamond sword and
rejects a second claim after reload.

## Evidence boundaries

`NativeSocietyCityLifeGameTests` covers real native persistence/quarantine,
completed deed transactions, physical entry/revocation/exit, actual practice
targets/no loot, player groceries/stock/medical care, exact native freight,
civilian view identity, emergency employee/evacuee trips and overlapping closures.
The full source-specific [CI checkpoint](evidence/phase4-ci-eeb523/checkpoint.json)
at `eeb523da0e06df2914b4a4a32ac2a83f8225ca80` passes all 559 native tests with
the city and transport engines, and all 375 in the separate Society-absence
profile. Its retained original XML includes the corrected explosion
reconstruction/occupant/item case, actual fire response, mistaken assessment,
two-boss encounter, road collision, public-bus rescue and exact freight recovery.
The old attempt-6 reconstruction failure is historical, not the current result.

`NativeTransportHunterCityTravelGameTests` also executes actual native
walking/boarding/checkpoint/rematerialization/final approach and combat timing;
`NativeTransportCityLifeGameTests` keeps the existing civilian's real body through
bus boarding and reload. Pure city state tests additionally exercise conserved
accounts and strict saved identity. Native fixtures do not establish all natural
seed distributions, complete rendered transport, or maximum populated-world
performance. Those retain their separate shared Phase 4 acceptance gates, and
the final integrated source must pass the complete workflow again.
