# Independent city construction

**Historical implementation record for `a2fa55eaa2f412c76f5ec1fed5efe42e203a6fdd`.**
The later [growth, construction-supply and original-repair implementation](AUTONOMOUS_GROWTH_CONSTRUCTION_REPAIR.md)
has its own source-bound evidence. The behavior, bounds and limitations below
describe this earlier revision and are not a qualification of the continuation.

Implementation and qualification record, 2026-12-08. This change builds on
PR #325 (`b514b435871853de1fe4eb8676ce31f3127b3fbc`). It is an isolated
development candidate, not full city acceptance or installed-pack activation.

## Resulting behavior

Fresh infrastructure plans can admit independent construction in additional
existing city reservations. Each eligible city has its own original public
workshop, civic power/water source, supermarket, restaurant, deferred shop,
and deferred `HOUSE/0`. Local paid retail demand opens that city's shop.
After its shop commissions, an eligible original household can fund its home.

The construction engine uses the existing Society economy, property, household,
employee, item-custody and save owners. The original native construction writer
still owns each physical placement and Infrastructure owns final readiness.
Normal transport still owns route admission, actual movement and arrival.
Proximity to a possible access point is not proof of a usable route.

The change removes the global single-shop, single-house, single-workshop and
single-ore-source restrictions. It does not allocate new land or roads, add
district geometry, create industrial buildings, or generate construction
materials. The admitted sites use their already reserved shop and house lots.

## Fresh plans and saved worlds

`InfrastructureServer` applies `withAutonomousDevelopment()` only while
creating an authorized fresh plan, after selecting the original primary cohort
and its regional recovery donors. A complete untouched baseline site can be
selected; an incomplete or incompatible cohort is left unchanged.
Enrollment is deterministic and idempotent, bounded by the existing 288-site
geographic limit.

These explicit policies identify the additional sites:

| Reservation | Saved policy |
| --- | --- |
| Local civic/retail/development cohort | `modern_furnished_autonomous_growth_v1` |
| Local supermarket timber courtyard | `modern_furnished_autonomous_growth_timber_v1` |
| Local public workshop | `modern_furnished_autonomous_workshop_v1` |

The primary cohort and up to three original regional donor reservations retain
their previous identities and policies. Existing saved plans reopen through
`withSavedTemplatePolicies`; they are not converted or regenerated. Geometry,
entrances, footprints, rooms, omissions and road fingerprints do not change.
Older readers are not qualified to read newly expanded save records.

## Admission, money and workforce

Each project must pass the original checks for local demand, reserved land,
commissioned public supplier, registration capacity, actual treasury funds,
loaded clear blueprint, local utility capacity and a nearby eligible access
point. Existing uncommissioned projects reserve their future property/business
slots, so two cities cannot spend against one remaining slot. Commissioning
rechecks availability while excluding only its own reserved slot.

Power and water admission include the prospective consumer and require all
existing admitted consumers to fit. Each city retains the original six-unit
physical source and priority order. One city's unused capacity cannot satisfy
another city's shortfall. The household's existing savings remain in its
wallets until the local home can be admitted. Households, contributors and
members cannot belong to overlapping home reservations.

Construction selects existing local workshop engineers. A worker cannot hold
two projects or overlap original repair/cargo duties. Native attendance,
collision, whole-cell inspection, ordinary elapsed ticks and actual material
consumption remain required. Foreign replacements and partial damage hold
work instead of being overwritten. Paid-prefix repair and unused input return
retain their original funding/custody rules.

At most eight loaded lots receive a project visit per scheduler advance. A
saved rotating cursor prevents a held early site from blocking later sites.
Unloaded sites do not force chunks. Commodity gathering now retains independent
transient attendance per supplier or donor; two cities no longer replace or
block each other's original mining/timber work. Each attendance record still
requires the original state, worker, demand, work cell, tool and native time.

## Persistence and ownership

| Record | Bound and compatibility |
| --- | --- |
| Construction receipts | At most 576, one shop and one house per enrolled site |
| Household reservations | At most 288, exact original household/member identity |
| Utility observations | Four or five unique admitted facility kinds per site; at most 1,440 overall |
| Ore depletion | One original finite source per site, at most 288; no extraction replay |
| Reconstruction jobs | Existing global 256-job and 128-record-per-job limits retained |
| Construction visits | At most eight loaded lots per advance, with persisted rotation |

The original `development`, `housingDevelopment`, `housing` and municipal ore
fields remain the first records and retain their old encoding. Additional
records are optional bounded arrays. Existing saves with no additional records
do not acquire empty extension fields. Strict decoding rejects duplicate
facilities, households, members, workers, invalid local utility sets, foreign
suppliers, malformed ore masks, and out-of-range cursors.

Every project's escrow and every unpurchased deed reservation contributes to
the original `totalGold` conservation check. Deed settlement selects its exact
house. It neither creates new residents nor moves original residents merely
because the geometry is ready. Their original homes and access remain until
the existing native arrival witness completes occupancy.

## Supply, freight and reconstruction

Repair procurement, workshop hardware recovery, bucket returns, intake, raw
extraction and water supply resolve the workshop belonging to the actual work
site. Carried items retain their exact original supplier through interruption,
save/reload and return. Local native stock cannot authorize another city's
collection or receive another city's returned cargo.

The existing freight owner may dispatch a bounded shipment for each enrolled
workshop. Local public donors can serve their own workshop. Regional recovery
and leather donors retain their original primary-workshop relationship;
this change does not silently redistribute their stock among additional sites.
Route quotes, fares, vehicle movement, exact parcel ownership and actual
arrival/unloading remain necessary. At most one new municipal shipment is
opened per dispatch pass, and each workshop retains its outstanding-shipment
guard.

The earlier reconstruction batching work remains present: larger recorded
damage sets split into existing bounded jobs, with recorded iron-door support
units kept together. Repeated observations do not duplicate unpaid claims;
later damage to paid work can create a new legitimate claim. This candidate
does not extend public reconstruction to privately owned buildings or create
a new road-repair authority.

## Qualification

Full production and native test compilation passed. The full JVM run passed
**1,077 tests in 255 XML reports**, without failure, error or skip. Production
and JVM test inputs remained unchanged afterwards; the final combined command
reused those passing JVM results with Gradle's `UP-TO-DATE` outcome.

The final native source was frozen before the combined run, which passed the
exact **14 selected cases: eight new controls and six original construction/
reconstruction regressions**. A separate process without optional Society
passed the exact **three infrastructure controls**. Neither result set contains
a failure, error or skip. The selected present runtime linked 304 GameTest
holders; that count is linkage coverage, not executed tests. All 3,620 source
file hashes still matched the final snapshot after execution.

The first native attempt remains a **13/14 failed run** in the
[verification record](../evidence/autonomous-development-multicity-20261208/README.md).
Its mining fixture kept the source loaded but did not retain the destination
facility or the ordinary worker-visibility prerequisites. Correcting only the
fixture made both original workers consume their separate finite ore cells
after 60 native ticks, within the unchanged 90-tick work bound. A targeted
rerun and the final complete selected set both passed. The original failed
XML, log and source snapshot remain preserved separately.

The focused workflow repeats the full JVM suite, eight new native controls,
six original regressions, and three infrastructure controls without optional
Society in separate jobs against its exact commit. Every native group requires
the expected case set and no failure, error or skip. Local results do not imply
a hosted workflow passed. Existing workflows and evidence remain unchanged.

The new native fixtures explicitly author two sites' endpoint blocks, finite
stock and worker positions. Paid-prefix fixtures declare the original inputs
and transfer actual existing escrow to provider cash. They prove the stated
component behavior; they do not claim an organically generated district,
complete autonomous journey, fresh-world supply chain or process restart.
Codec round trips are distinguished from a disk save and separate-process
rejoin.

## Remaining requirements and integration boundary

Complete self-sufficient city growth is still not established. Concrete,
stained glass, smooth quartz, sea lanterns and beds have no autonomous material
production chain in this source. Some slab/stair recipes consume existing
base material; local metal supply is finite. Regional manufacturing and
leather freight currently target selected workshop hardware repairs, not the
full development blueprint. Construction correctly waits for real materials;
the implementation does not invent stock or silently substitute buildings.

Dynamic district reservation, repeated growth within one city beyond its two
existing lots, industrial expansion/upgrades, private reconstruction, broader
road recovery, and full multi-city generated-world/performance/rendered
acceptance remain separate unmet requirements. These are not implied by the
multi-site implementation or its component test results.

The separately owned municipal-services PRs #323/#327 change shared plan,
observation and service code. They were inspected but not merged here. Their
additional power/service policies require semantic reconciliation with this
candidate. The separately owned integration PR #218 and regional economy
work retain their acceptance gates. No main merge, release, managed activation
or modification of player saves follows from this record.
