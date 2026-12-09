# Autonomous growth, construction supply and original repairs

Implementation candidate for PR #328, locally qualified on 2026-12-08.
This document describes the current source and its limits; it does not record
generated-world acceptance, a process restart, performance acceptance, release,
or activation in a player save. The earlier
[independent-city construction record](AUTONOMOUS_DEVELOPMENT_MULTICITY.md)
documents its own narrower source and evidence. Its passing results do not
qualify the additional implementation described here.

## Implemented increment and ownership

The candidate adds persistent, append-only roadside shop and house lots beyond
the original `SHOP/0` and `HOUSE/0`, finite construction recipe processing,
construction demand through existing intake/freight, paid restoration of
observed original commissioned buildings and road surfaces, and native walking
connections for commissioned additional lots. A saved upper bound permits
multiple additional lots; actual land, funds, materials, workers, routes and
utility capacity still decide whether any particular lot can proceed.

| Concern | Existing or added owner | Contract |
| --- | --- | --- |
| Frozen geometry and generation | `InfrastructurePlan.generationPlan()`, `InfrastructureGeneration`, `RoadConstructionServer` | Original facilities, road graph, palette and generated-chunk proofs remain the generation authority. |
| Additional land | `InfrastructureGrowthPlanner`, `InfrastructureSavedData` | Append an exact reservation after native loaded-land and frontage checks; do not construct it. |
| Projects and households | `CityDevelopment`, `CityHousingDemand`, `CityLifeState` | Use existing treasury, businesses, employees, households, escrow and native construction receipts. |
| Material transformations | `MunicipalConstructionRecipes`, `MunicipalRepairProduction`, `MunicipalRawSupply`, `MunicipalConcreteSupply` | Transform actual original stock through admitted native recipes, furnace work and water-contact concrete processing. |
| Incoming items | `MunicipalSupplyIntake`, `CityFreightService` | Existing purchases/donations, parcel custody, route booking and unloading remain authoritative. |
| Original damage | `CityReconstruction`, `CityOriginalRepair`, `CityPropertyRepairFunding` | Restore recorded original units against their original owner/public payer and finite material cargo. |
| Passenger movement | `TransportState`, `GrowthWalking`, `CityGrowthRoadTransfer` | Persist a pedestrian link, observe the original body, and preserve exact ticket/vehicle handoffs. |

No additional lot creates a resident, household, hunter profile, currency grant,
free building inventory or vehicle. Existing population and financial bounds
remain in force.

## Repeated roadside admission

[`CityGrowthDevelopment`](../../addon/src/main/java/com/huntersandgates/citylife/CityGrowthDevelopment.java)
runs after the existing bounded construction pass. It considers an existing
commissioned public construction workshop in a city whose original development
shop has commissioned. It requires an eligible, unassigned original workshop
engineer and holds a site while any previously appended lot remains
uncommissioned. Saved source rotation examines at most four workshop candidates
and performs at most one expensive loaded-land search per pass.

Retail expansion requires another 128 units of realized local supermarket and
restaurant sales above the largest sales watermark recorded by that site's
earlier retail projects. Re-reading the same sales does not repeatedly open
shops. Housing uses the original household/deed eligibility and savings rules.
A wealthy apartment owner is not an eligible tenant merely because its savings
meet the price. When the preliminary housing choice has no eligible applicant,
real retail demand may reuse only the still-unreserved empty survey for a
separately identified and priced shop proposal.

Admission is deliberately split into preview and exact commit:

1. `InfrastructureServer.previewGrowth` reads native loaded terrain and advances
   a persisted bounded search cursor. It reserves no land and spends no funds.
2. The growth owner checks the exact proposal's future registry slots, eligible
   workforce/household, treasury commitment with the existing 100-gold reserve,
   realized demand and complete local utility allocation.
3. `reserveLoaded(level, expected)` rechecks that identical proposal, including
   its identity, support, collisions and original road frontage. A changed
   candidate cannot inherit the earlier economic checks.
4. The original construction owner subsequently admits/funds the project and
   performs each material-backed native step. Reservation alone grants no
   building, completion receipt, property, business, occupant or travel service.

The search is an annex alongside existing original pavement, not a new street
or city-core generator. The
[`planner`](../../addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructureGrowthPlanner.java)
requires an existing commissioned, unlocked, unrented public anchor in the same
site, original road completion and matching native chunk proof, actual loaded
traversable frontage, and an original shoulder beside the proposed entrance.
It considers at most four anchors, 2,048 road visits and four full native
footprint inspections in a search slice. The anchor must remain within the
fixed 96-block envelope. Search rotation prevents an obstructed early candidate
from being the only candidate revisited forever.

Each added lot is the existing 16-by-16 one-storey shop or house template. Its
entire prospective volume must be empty, without fluids, block entities,
colliding occupants or protected work cells, above the permitted actual soil
support. Country boundaries, existing city-core reservations, road surfaces and
existing facility footprints are excluded. There is no vegetation clearing,
demolition, terrain levelling, remote chunk loading or arbitrary replacement of
player construction. Steep, wet, occupied, unproven or unloaded land can leave
a city with no admissible candidate.

The append manifest stores the complete facility, original local supplier,
original anchor, frontage and frozen road fingerprint. Its per-reservation
digest also binds the project and housing reservation. Canonical identities are
`SHOP/1..8` and `HOUSE/2..9`; `HOUSE/1` belongs to the original populated
settlement. Leading-zero aliases, foreign suppliers and nonzero workshop
ordinals are rejected. Shop and house additions share one eight-lot site cap.

## Physical construction and utility constraint

The new blueprint includes all 256 shallow foundation/forecourt floor cells,
the real terminal and an empty site locker. None is a generated initial cell
for an extension. The foundation sits above existing soil and provides a
one-block native walk-up from the original road shoulder. Doors and beds retain
their original two-cell, one-item construction units. The existing
**2,048-step limit is unchanged**; no alternative cheaper building is substituted
to avoid a missing material. See
[`DevelopmentBlueprint`](../../addon/src/main/java/com/huntersandgates/city/infrastructure/DevelopmentBlueprint.java)
and [`InfrastructureGeneration`](../../addon/src/main/java/com/huntersandgates/city/infrastructure/InfrastructureGeneration.java).

Actual workers, their existing duties, native attendance, reachable working
positions, collision checks, construction time, material cargo, paid-prefix
repair and unused-item return remain required. Registration capacity is
reserved against pending projects and checked again at commissioning. Housing
settlement uses the exact existing family and native arrival witness. When two
authorized tenant families leave the same apartment, the first known settlement
rebases only the remaining reservation's expected original deed version;
unrelated external deed changes still hold settlement.

The current physical utility source remains **six units**. Expanded observation
and request arrays do not expand that source. Both power and water admission
must serve every admitted consumer in the same site, including the proposed
consumer; unused capacity in another city is irrelevant.

| Fully commissioned original consumer | Power demand | Water demand |
| --- | ---: | ---: |
| Supermarket | 2 | 1 |
| Restaurant | 2 | 2 |
| `SHOP/0` | 1 | 1 |
| `HOUSE/0` | 1 | 1 |
| Total | **6** | **5** |

Thus a fully served original shop-and-home cohort has no spare power for an
additional lot in this branch. An eligible additional consumer may fit before
an uncommissioned original house, but eight saved reservation slots are not
permission to build eight consumers. Further growth holds when physical
capacity is exhausted. **PR #327's separately owned 24-unit fueled
power/water/sewage work is not integrated here.** Its physical source,
observation, consumption and commissioning semantics need reconciliation and
combined qualification; this candidate does not raise the six-unit allocator.

## Finite construction processing

[`MunicipalConstructionRecipes`](../../addon/src/main/java/com/huntersandgates/citylife/MunicipalConstructionRecipes.java)
defines a closed set of transformations and checks them against the loaded
native recipe manager, including exact outputs and empty crafting remainders.
A changed, absent or incompatible recipe holds the operation. Detached recipe
planning grants no items: it selects the next executable batch from actual
stock. The existing worker and storage owner must commit that batch.

| Needed output family | Implemented processing | Inputs that must actually exist |
| --- | --- | --- |
| Foundation and stone trim | Native cobblestone-to-stone and stone-to-smooth-stone smelting; admitted slab/stone-brick recipes | Real stone/cobblestone, fuel and furnace time |
| Glass and stained glass | Native sand/red-sand smelting; exact light-blue stained-glass recipe | Sand, fuel, glass and supported dye ingredients |
| Quartz building blocks | Quartz-block crafting, native smooth-quartz smelting, existing slab/stair recipes | Real quartz or intermediate blocks, fuel and time |
| Lighting | Exact sea-lantern recipe | Prismarine shards and crystals |
| Beds and furnishings | White/coloured wool and bed paths; planks, slabs, sticks, barrel, fence, smoker, paper, book, bookshelf and lectern paths | Actual logs/planks, wool/string, dyes, sugar cane, leather and other recipe inputs |
| Metal and tools | Existing metal recipes plus native raw iron/copper smelting and iron-pickaxe recipe | Actual finite ore/metal, fuel and tools |
| Concrete and road marking material | Native white/gray/yellow powder crafting followed by physical hydration and collection | Actual sand, gravel, dye, powder, water and a valid tool |
| Blackstone road material | Native polished-blackstone and slab recipes | Actual blackstone |

This is processing capability, not evidence of autonomous production of every
leaf ingredient. Existing finite ore, timber and regional material owners
remain the only producers already present. Sand, gravel, quartz, prismarine,
string, dyes or other shortages do not appear merely because a recipe accepts
them. A supported recipe can remain blocked indefinitely when its real inputs
are unavailable.

### Native furnace and concrete work

Smelting uses the original actual furnace inventory, admitted fuel and loaded
native cooking time. Loading a furnace input is not a completed output. The
original supply adapter must later collect its actual result.

Fresh authorized plans apply `withConstructionWorkshops()` after the original
multi-site enrollment. The primary workshop receives
`modern_furnished_construction_workshop_v2`; additional workshop cohorts receive
`modern_furnished_growth_workshop_v2`. These policies add a small dry contained
workcell inside the existing reserved workshop footprint. The overlay creates
containment, **not water, powder or finished concrete**. Older saved workshop
policies keep their original geometry.

The concrete owner obtains an actual water bucket, either from held stock or
by consuming an actual bucket and draining a full original reservoir cauldron.
Native bucket emptying supplies the basin and returns the empty bucket. Powder
is removed from original stock; native `ConcretePowderBlock` placement decides
the hydrated state from real adjacent fluid. The worker must physically attend
the basin/workcell from a supported reachable stance. Collection requires the
actual concrete block, an appropriate real tool, valid native drops,
`mobGriefing`, room for the result, and actual removal of that block.

One saved `ConstructionWork` receipt per original workshop tracks `POWDER`,
`BLOCK` and `COLLECTED`, its exact project or repair, worker, work index and
owned basin water. An interrupted native callback, changed target or displaced
locker cannot create a second output. Recovery retires the exact original
receipt or holds it; a conflicting block is not converted into stock. The
existing tool receives wear when the collection is observed. See
[`MunicipalConcreteSupply`](../../addon/src/main/java/com/huntersandgates/citylife/MunicipalConcreteSupply.java).

## Construction demand, intake and freight

[`CityConstructionSupply`](../../addon/src/main/java/com/huntersandgates/citylife/CityConstructionSupply.java)
reads funded unfinished blueprints, their current carried stock, valid funded
original-repair needs, and any in-flight concrete receipt. It requests bounded
finished stock and the real inputs for the current blocking recipe. Current
inputs precede later finished products so the bounded offer list cannot hide
the ingredient that blocks progress. Existing stored and carried items reduce
the need.

A request is not a purchase or delivery receipt. Each workshop exposes at most
16 offers, each at most 16 items; the aggregate query stops at 32 offers.
Standing item targets are capped at 64 and checked against the real 27-slot
locker. The quote also respects the original public treasury reserve. Actual
intake checks demand, ownership, exact plain items, current stock, price,
available destination space and payment again. Voluntary player purchases and
donations retain their original transfer/financial owner. No arbitrary
inventory, named item or synthetic restock substitutes for held native inputs.

The entire finished bill is not required before a project may wait for
procurement: funded project demand is what makes those requests meaningful.
Each native construction step still requires its exact physical material.
Labor/business commitment and later material purchasing remain distinct
existing-currency flows.

The existing freight owner can now consume those live construction requests
from eligible original public surplus. It books the original actual route and
fare, removes the exact item stack once, persists the original parcel, and
unloads only after the existing arrival/intake checks. There is at most one
new municipal dispatch per pass and one outstanding relevant shipment per
destination workshop. The existing 512-parcel and serialized-item bounds
remain. Freight delivers to the commissioned workshop; it does not invent a
vehicle access spur to a new building. Original construction/repair carrier
custody owns delivery from that source to the worksite.

Same-site public donors serve their original workshop. Regional donor
membership and its original primary-workshop relationship remain unchanged;
this patch does not redistribute all regional stock among secondary cities.
The separate food/leather ledger is not treated as a native barrel. The
regional-economy owner remains **PR #322, coordination head
`093da6c80716fc2844e249c7d5b52763ed69a16f`**, with active native district
qualification. Its work is not evidence that autonomous raw construction
producers are already available in this candidate. See
[`CityFreightService`](../../addon/src/main/java/com/huntersandgates/citylife/CityFreightService.java)
and [`MunicipalSupplyIntake`](../../addon/src/main/java/com/huntersandgates/citylife/MunicipalSupplyIntake.java).

## Funded restoration of observed original assets

### Completed buildings

The original explosion/damage observer can record exact original cells in a
commissioned development building, including its template foundation,
terminal, empty-container shell, furnishings and supported two-cell door/bed
units. It checks the completed original project and actual observed template
state. It does not infer missing player furnishings from an empty space or
scan the world to reconstruct unobserved past damage.

[`CityOriginalRepair`](../../addon/src/main/java/com/huntersandgates/citylife/CityOriginalRepair.java)
inspects only the recorded original unit. Unrelated owner furnishings outside
that unit no longer invalidate an otherwise legitimate repair. A foreign
replacement, occupied cell, unsafe/protected location, missing support,
unloaded area or modified container holds work. Compatible surviving halves
of an original door or bed remain in place. Restoring a barrel restores its
shell, not its lost inventory; a cauldron shell does not restore free water.

Each contract freezes the observed deed owner and version. New automatic
spending is authorized only for the exact public account or living same-city
civilian owner, without a renter. A changed deed or owner stops spending;
player owners are not automatically charged. A private civilian repair
contract can let its assigned actual engineer open a nearby original door
through native interaction. It grants no guest list, key, teleport or
replacement of the owner's door.

The original local workshop supplies one actual item through existing cargo.
Immediately before the guarded native write, the existing repair job reserves
the material quote plus one unit of labor from the original payer. A known
rollback restores exact cargo and refunds that payer when its account can
receive it. A completed live write settles material and labor once. An
interrupted saved payment receipt conservatively settles material alone,
without inventing successful work or refunding a consumed item. Escrow remains
in the original conservation accounting. See
[`CityPropertyRepairFunding`](../../addon/src/main/java/com/huntersandgates/citylife/CityPropertyRepairFunding.java).

### Original road surfaces

Road repair authority comes from the frozen road plan, original surface
palette and furniture overrides, matching loaded `CHUNK_PROOF`, and saved
chunk completion. Geography must match the original city or the exact
original access-spur membership of the supplying workshop. It is not inferred
from the nearest city. The observer additionally checks that the threatened
actual block matches that proof.

Only supported single original surface items within 96 blocks of the eligible
same-site public workshop are admitted. Jobs retain the exact road
fingerprint, palette, country and city; the public treasury pays through the
same material/carrier/repair path. Unsupported layered/double slabs, absent
native item mappings and conflicting replacements hold. Deep terrain
supports, tunnels, unrecorded road geometry and new roads are outside this
authority. Repair does not create or extend generation readiness. See
[`RoadConstructionServer.originalSurface`](../../addon/src/main/java/com/huntersandgates/transport/roads/RoadConstructionServer.java).

## Native pedestrian links and road-to-walk transfers

After exact project commissioning, `InfrastructureGrowthPlanner.pedestrianPath`
can return the loaded original-road path from the saved public anchor through
frontage and shoulder to the new entrance. The paid entrance foundation must
already exist. The construction-time access check does not pretend that an
unbuilt doorway is a passenger stop.

[`GrowthWalking`](../../addon/src/main/java/com/huntersandgates/transport/service/GrowthWalking.java)
registers zero-fare forward/reverse walking links, bounded to 192 units of path
distance. Their saved references include the exact reservation fingerprint,
ordered foot positions and road-closure cells. Reopening verifies that exact
saved link, its direction, endpoints, native road blocks and completion
proofs. Original vehicle routing joins the original anchor; growth links
never become `RoadVehicleRoute` geometry. New quotations filter out invalid
cached growth links and trim the route cache once before composing a quote.
Routes referenced by saved tickets remain protected from cache eviction.

Native navigation moves the existing civilian or hunter. Elapsed walking
progress is derived from that body's observed position; an offscreen time
estimate cannot complete a growth leg. Actual arrival requires the original
live, unmounted actor at the real destination entrance, within the existing
four-block acceptance radius. Blocked, altered or unloaded paths hold the
ticket. Repeated completion cannot settle it twice.

For a road vehicle followed by a growth walking leg,
[`CityGrowthRoadTransfer`](../../addon/src/main/java/com/huntersandgates/citylife/CityGrowthRoadTransfer.java)
adds a same-call native handoff. It checks the original ticket, vehicle,
passenger, next-link manifest and civilian or hunter/profile/journey identity.
The original cancellable native dismount completes before any passenger fare
settles. Cancellation or a changed/reentrant callback leaves the original
owner available for retry. Only the exact existing next-leg `TRANSFER`
receipt can release that same body at its actual local exit. A zero-progress
native observation preserves that exit in the saved walking state. The
vehicle handoff cannot move a hunter straight to the final lot or discard a
civilian and later recreate it at a stale departure position.

An earlier ordinary leg may legitimately finish under its existing offscreen
owner. If the next growth leg is still an untouched `TRANSFER` with zero
elapsed progress and no body, materialization uses its exact saved origin
entrance. An already observed `TRAVELLING` growth leg retains its saved native
position. Neither case credits final growth arrival or changes the prior
travel clock/fare rules.

## Persistence, migration and bounds

`InfrastructurePlan.fingerprint()` deliberately remains the frozen baseline
generation/city identity. `generationPlan()` excludes all appended lots;
`growthFingerprint()` and each reservation's fingerprint separately bind the
append manifest. Native generation and road initialization use the frozen
baseline, so encountering a new lot's chunk cannot auto-generate its building
or manufacture a generation receipt.

Infrastructure schema 2 adds optional `growth`, `growth_fingerprint` and
`growth_search` fields. Existing saved template policies are reopened through
their original exact geometry; fresh workshop v2 selection is not retrofitted
into old saves. Legacy v1 workshops therefore do not acquire a concrete basin
or the new repeated-growth eligibility simply by loading this code. Invalid,
duplicate, colliding or hash-mismatched manifest data is rejected while the
original saved data is preserved.

City records retain their original first development/housing fields and add
bounded optional project records, exact reservation fingerprints, rotating
cursors, construction-work receipts and repair funding/payment/road proof
fields. Legacy base projects have no growth fingerprint. New projects must
bind their canonical local `WORKSHOP/0` and exact appended facility. Old saves
without these records do not receive fabricated pending work. Downgrade to an
older reader after writing new records is not qualified.

| Resource or work | Bound in current source |
| --- | --- |
| Existing city sites | 288 |
| Added lots | Eight mixed shop/house lots per site; 2,304 total |
| Development records | 2,880, including two original lots per site |
| Housing reservations | 2,592, with existing household/member exclusivity |
| Utility observations | At most 13 facilities per site; 3,744 overall; physical capacity still six |
| Blueprint / carried construction stock | 2,048 steps; 64 carried items |
| Construction scheduler | At most eight loaded lot visits per pass, persisted rotation |
| Growth search | Four source candidates and one expensive search per pass; four anchors, 2,048 road visits, four native candidates per slice |
| Concrete custody | One receipt per original workshop; at most 288 |
| Recipe planning | 64 planned steps, depth 16, bounded detached search/ingredient sets |
| Repair observation / jobs | At most 512 threatened cells per observation, 256 jobs and 128 records per job |
| Construction intake / freight | 16 offers per workshop, 32 aggregate offers, at most 16 items per offer; existing 512-parcel cap |
| Pedestrian / transport registry | Growth path distance at most 192; existing 8,192 routes, 8,192 tickets and 16 itinerary legs |

These are workload/storage ceilings, not measured throughput, latency or
population-scale performance results. No runtime search forces distant chunks.

## Verification

The full JVM suite passed **1,098 cases in 259 XML reports**, with no failures,
errors or skips. The final selected native run passed **all 33 exact cases**:
eight earlier multi-city cases, nineteen new growth/supply/repair/transfer cases
and six original regressions. A separate Society-absent process passed **all six
selected infrastructure cases**. Both processes saved their dimensions and
exited successfully. Runtime linkage counts of 312/188 holders are separate
from executed test counts.

The final invocation reused the passing JVM reports (`:test UP-TO-DATE`);
the previous invocation executed the 1,098 tests on identical production and
JVM-test inputs. Its only subsequent input change was the new civilian
transfer fixture's visibility prerequisite. All **3,814 source/build/tool
inputs**, including **3,644 addon source files**, matched the frozen manifest
through final native and optional-absence verification. The parent commit
`a2fa55eaa2f412c76f5ec1fed5efe42e203a6fdd` identifies the base of this initially
uncommitted candidate, not the new tested implementation by itself.

See the [original XML, commands, hashes and independent audit](../evidence/autonomous-growth-20261208/README.md).
The first three native attempts remain recorded as failed at 24/33, 30/33
and 32/33. Corrections fixed the original road-supplier collection and the
first zero-progress native walking observation, plus explicit fixture
terrain, native visibility, storage, material and vehicle-publication
prerequisites. Original assertions, native clocks and gameplay bounds were
retained. The focused workflow now checks five groups on the exact published
commit; these local results do not claim a hosted outcome.

The candidate includes focused JVM and native controls for manifest
identity/collision/persistence, exact native admission, complete paid blueprint
cells, bounded utility allocation, housing/deed version behavior, recipe and
concrete custody, intake/freight consumers, original property/road repairs,
commissioned pedestrian arrival, and civilian and hunter road-to-walk
transfers.

The native component fixtures declare their initial population, finite stock,
paid construction/arrival checkpoints and native loaded geometry. A component
can demonstrate subsequent original-owner processing, custody, walking or
dismount without proving the preceding organically generated-world journey.
Codec round trips and native saved-tag restoration are not a disk save,
separate process restart or player rejoin. The evidence records the exact
source, commands, selected cases, failures/retries and successful results;
earlier PR evidence is not presented as current-source evidence.

## Remaining integration limits

Repeated annex geometry and its owners are implemented, but current six-unit
power can block further construction even when land, money and workers are
available. The separately owned PR #327 utility expansion must be reconciled
and qualified before this branch can claim sustained serviced expansion.
PR #322's active native regional district qualification remains a separate
source/evidence boundary. A real end-to-end raw-material production and
delivery path must be demonstrated for each required input; recipe tables,
price quotes and logical regional accounts are not those producers.

This increment does not add industrial districts, additional utility plants,
new street or transport geometry, building level/height upgrades, replacement
of occupied buildings, or unlimited growth. It does not authorize automatic
spending from player-owned deeds or restoration of unknown lost inventories.
Original-surface road repair is not general terrain or tunnel reconstruction.

Full generated-world admission, combined native supply and service journeys,
disk/process restart, long-running multi-city fairness/performance and
rendered/player-facing acceptance remain unclaimed. Shared transport and
municipal/regional integration owners retain their existing gates. This
document authorizes no main merge, release, installed-pack activation or
mutation of player saves.
