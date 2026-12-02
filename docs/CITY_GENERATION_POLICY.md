# Coordinated native city generation

Newly opted-in worlds select `canonical_native_city_v1` in schema 3 of
`huntersgates_physical_cities`. The terrain survey, country identities, relocation
rules, native assets and saved city footprints remain authoritative. The new
policy coordinates native chunk decoration and preserves its construction.
Schema-1 and schema-2 worlds retain their saved generation policy.

This document describes the implementation. Acceptance evidence must identify the
exact tested source. Earlier failed results in
[CITY_TERRAIN_POLICY.md](CITY_TERRAIN_POLICY.md) remain historical observations.

## Defects addressed

The unchanged two-world audit identified three independent mechanisms:

- Native single-chunk avoidance subtracts `MultiPos.SINGLE`'s `(-1,-1)` marker
  as an offset. Its shifted search can leave a generated `BuildingInfo` uncached,
  losing object-local deferred furniture work and permitting different later
  metadata. The exact-runtime correction normalizes those two subtractions in
  surveyed worlds.
- Native multi-building avoidance permanently caches a shared decision from a
  partial first view of the structure-reference footprint. Different approaches
  can admit or exclude the same complete building.
- Palette draws and ordinary cross-chunk features depend on surrounding terrain.
  Ordering only Lost Cities does not make complete chunks equal. Recorded natural
  writes also replaced finished walls with rooted dirt, mushrooms and forest rocks.

Schema 3 orders the complete native FEATURES stage for every origin able to write
the city. It preserves the natural feature pipeline and the original audit request
order. Existing FEATURES/FULL chunks are never decorated again.

Source and shipped-bytecode review also found a configuration-cache defect in the
pinned Lost Cities `1.21-8.4.8`: `AVOID_STRUCTURES_SET` starts as an empty, non-null
set, while `cacheAvoidedStructures()` populates it only when it is null. Its native
predicates therefore ignore the configured structure list in this state. The
schema-3 oracle reads the actual configured list through an exact-version mixin
accessor. It does not repair the native global cache or change legacy-world
predicates.

## Bounded dependency areas

Distances use Chebyshev chunk distance. Areas are unions of the admitted sites'
complete chunk rectangles.

| Area | Definition | Purpose |
| --- | --- | --- |
| Protected city | `P` | Saved occupancy; aprons do not enlarge it |
| Writers | `P + 1` | Every FEATURES origin able to write a city chunk |
| Prepared terrain | `P + 9` | Writers plus the reviewed eight-chunk read envelope |
| Activation apron | `P + 10` | Every origin able to modify prepared terrain |

The reviewed normal FEATURES pipeline has a one-chunk write radius. Native region
writes check it. The ore feature checks the same permission immediately before its
direct section writes. Lost Cities' bulk driver writes its own chunk; its region
writes use native permissions. The owned profile does not generate spheres. A
guarded zero-chance bridge shortcut avoids unused endpoint lookups that the native
planner otherwise performs before testing its configured zero probability.

Sites merge transitively when either writer set reaches the other's activation
apron. A canonical writer therefore cannot wait on another unfinished domain.
Activation aprons may overlap without merging; an exterior operation in their
overlap waits for both domains.

Each domain permits at most 2,048 writers, 8,192 prepared chunks and 12,288
activation coordinates. Geometry is checked before enumeration and while combining
sites. Oversized imported geometry fails before activation. Unadmitted logical
sites allocate no physical dependency area. Tests include dense supported country
settings at their minimum country size.

## Native scheduling

The gate wraps `ChunkMap.applyStep` only for FEATURES in a schema-3 activation
apron. Other statuses, dimensions, legacy worlds and distant terrain use their
original path.

The first intercepted operation starts its domain. Bounded server-thread batches
admit status-specific native tickets and request prepared chunks through the
nonblocking chunk-future path. CARVERS guarantees terrain and structure-reference
prerequisites. No worker waits synchronously for another chunk; production does
not request FULL merely to construct the city.

After preparation, writers execute once each in Z-then-X order on the original
world-generation mailbox, using their original native operation, cache and parent
chunk. Minecraft retains status bookkeeping. Public FEATURES completion remains
pending until every writer finishes, preventing FULL exposure and ordinary saves
of partially completed batches.

The audit still issues 98 explicit FULL requests per world in forward or reverse
order and retains each target only after its request returns. Production
prerequisite work is additional and is reported by separate coordinator counters.
Fixture request counts are not total chunk-generation counts or performance claims.

## Complete structure decisions

`CityStructureReferenceOracle` consumes exactly the prepared CARVERS map on the
server thread. It requests no chunks and retains no supplied chunks. It records
actual relevant structure-reference flags under the reviewed registry/tag and
avoidance configuration, then publishes an immutable view for native readers.

Classification preserves village, explicit-structure, adjacency and terrain
transition semantics over the complete building footprint. All sections share
avoidance; DIRECT remains local to a section containing the relevant reference.
Unprepared protected footprints return UNKNOWN without filling the native partial
decision cache.

Configured structure IDs come from the actual `AVOID_STRUCTURES` config value,
independently of the defective native cache described above. The oracle preserves
set semantics: order and duplicate entries do not change its identity, while
unregistered configured IDs remain in the fingerprint. Adding or removing an ID
therefore cannot silently reinterpret saved facts, even if that ID currently has
no registry entry. Village avoidance remains a separate switch. Explicit
structures, adjacency and terrain-flattening settings retain their native
classification rules over the complete footprint.

Compact SavedData binds facts to seed, dimension, geometry, dependency area,
native source and configuration. Strict codecs check types, bounds, ordering and
fingerprints. Rejoin validates and publishes saved facts before native planning.
Corrupt or changed facts remain preserved and cannot be replaced with a guess.

## Foundations anchored in original terrain

Before any FEATURES writer starts, `CityFoundations.prepare` examines the actual
CARVERS chunks in `P`. It records the positions of dry blocks with a full collision
shape and a sturdy upper face. The immutable per-domain bit masks contain no
chunk, world, block-state or block-entity references. Preparation uses only the
already completed native chunks and is bounded by the protected footprint and the
world's build height.

This timing is part of the support contract. Lost Cities can create a three-block
perimeter pad above a cave, and an earlier ordinary feature can place a floating
rock or log. Seeing a solid block immediately below a finished floor does not
prove that either pad reaches original terrain. Newly generated solid blocks are
preserved, but they cannot terminate the support search unless the same position
was a dry sturdy anchor before all FEATURES work.

The exact-runtime volume mixin captures the return value of the original
`BuildingInfo.getBuildingBottomHeight()` call during actual building construction.
That getter clamps and mutates native cellar/floor counts, so it is never called a
second time by the adapter. Streets start from their actual native ground grade.
For a street slope, the adapter reads the selected, rotated part from the native
driver after the original `generatePart` call; it does not choose a second part or
draw again from a palette or random source.

After the native driver has committed and native fixes have completed, support
preflights all 256 columns. Each actual load-bearing floor is followed downward to
the first still-dry, full, sturdy block whose original CARVERS anchor bit was set.
An original cave roof is a valid terrain anchor; support does not require a solid
column all the way to bedrock. Existing solid blocks are preserved, including
native pads. Air, fluid and other non-bearing gaps along that path receive stone
bricks. The native floor and all space above it remain unchanged, including
intended cellar interiors and street slopes.

A missing original anchor or a non-bearing block entity in the fill path rejects
the construction before any support column is written. Deliberate openings in the
native bottom plane do not create artificial foundation columns. A claimed
building or street with no actual bearing floor cannot silently pass. The adapter
applies only to an actual owned-profile city branch within admitted schema-3
overworld occupancy; native excluded chunks acquire no foundation claim, and
neither aprons nor legacy worlds acquire new city occupancy.

The construction claim extends atomically downward through the resulting support
and its original anchor while retaining the original upper clearance. Original
terrain masks and volume claims remain alive while a native writer can still
return, including forced-unload cancellation. They are released after the bounded
transaction finishes rather than retained as permanent world interception.

## Construction protection

The adapter captures the actual native construction branch and its existing
metadata result. Reserved volumes include building cellars, foundations, walls,
roof and intended air, plus native street surfaces and immediate clearance.

A typed nested `PlacedFeature` scope identifies feature execution. The city
generator and its own nested decorations can build within their volume. Other
features still run and may write outside it. The native permission check denies
only intersecting writes while the transaction is active. It performs no chunk
lookups, planner queries or random draws, and scopes close after exceptions.

Final writer completion releases transient volume claims. Every origin able to
write the city has then run. Completed cities need no permanent interception;
ordinary player edits retain normal Minecraft behavior.

## Shutdown and saved-world safety

Callbacks use the chunk source's main-thread executor, which native shutdown
continues to poll. The server executor is unsuitable after the stopped flag is
set: submitted callbacks can run inline on the submitting worker.

Normal shutdown retains active coordinator status tickets until native batches
finish. Held generation claims prevent ordinary autosave and unload from saving a
partial batch. Completed domains release tickets, operations and chunk references.

The pinned Lost Cities stopping listener normally clears planner caches before
Minecraft drains active generation. For an actual published schema-3 server the
adapter retains that complete original cleanup/reset callback until successful
native `stopServer` return, after drain, save and level close. This avoids the
observed native `City.class` / cache-reservation lock inversion. The exceptional
`ServerStopped` finally path only discards a still-pending callback; it never
performs unsafe cleanup. Original startup and legacy/no-plan timing are retained.

While a coordinator session is draining, each native unload pass receives at
most 512 true budget checks, still respecting any earlier native false result.
This prevents shutdown's unlimited budget from starving the chunk main executor
when an unload callback immediately reschedules against a completed save future
with outstanding generation claims. Native callbacks, claims and queue contents
are retained. At native `waitUntilNextTick` entry, after all chunk-source ticks
and unload iterators have returned, the adapter polls each live draining session's
actual chunk main executor up to 64 times. This guarantees a polling opportunity
even if unloading consumed native shutdown's one-millisecond tick deadline; an
expired deadline otherwise skips the ordinary server's chunk-source polls. No
callbacks or claims are completed manually. The native finite initial excess-queue
allowance remains intact. Ordinary ticks and levels without a live draining
session retain their original supplier and polling behavior.
Forced-unload cancellation uses a private marker to cancel pending native holder
statuses without false FEATURES success or a fatal flag in the next integrated
server. Other failures retain native fatal-error handling.

The pinned native city feature catches `Exception` around its terrain generator.
An owned construction failure is therefore retained in the typed placement
scope and rethrown after that native catch returns. Nested selectors retain the
same first cause. A failed support operation cannot publish successful FEATURES.

A failed first writer can already have changed blocks while its native persisted
status remains CARVERS. Before releasing claims or futures, the coordinator records
a bounded domain failure in `huntersgates_city_generation_quarantine`. Cancellation
after a writer starts records the same unresolved state; a normal drained exit
does not. Schema-3 world loading checks this record before any generation can
resume. A retained failure or malformed record refuses the load, preserving the
world instead of treating partial construction as original terrain. The record
has no automatic clearing or repair path, and legacy policies never load it.

A fully saved domain must have retained structure facts and can verify/load them.
An observed mixed saved writer batch, or decorated prerequisites surrounding fresh
writers, is rejected with existing blocks preserved. Minecraft region files and
separate SavedData files are not an atomic crash-recovery transaction. The policy
does not claim to repair an interrupted multi-file save.

## Validation

The [Phase 4.1 acceptance record](PHASE4_CITY_ACCEPTANCE.md) closes the shutdown
gates for corrected implementation `a2b989f82ea0d0be497743e4dfc4dc4d6af3fe64`
and PR checkout `5f300a96330d21af8e595a697c87c11575ddd065`, both with source tree
`e237a56f17df5f16c4f9133f63f5139333cc422e`. The complete
[head](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737612427),
[PR](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626510) and
[compatibility](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46737626589)
workflows passed. Both sets of original seed-9 save/rejoin and seed-3/23
independent-world artifacts passed the unchanged validators, including normal
shutdown. The record separately retains the earlier complete pass at
`f850c51b658d1b273120e8f1888d1b00a6d98e7c` and the subsequent shutdown failures
at `6f3c795f30bffc667a3f2e74a4423186fe95a596` and its PR checkout.

The corrected source passed 397 city-enabled native tests, including five new
regressions for native cache reservations, successful/exceptional cleanup
boundaries, legacy/startup timing, native unload self-rescheduling and expired
wait deadlines. The accepted implementation remains optional, default-off and
new-world-only; this verification does not merge, release or activate it in the
managed pack. The mechanisms below describe how the terrain/order results are
established and bounded.

Tests cover dependency closure, bounds, strict policy and legacy roundtrips,
transformed native avoidance, real feature-write permissions, outside approaches,
shared aprons, native future publication and lifecycle. The rendered audit retains
its original full-height equality, metadata, physical-city and request-accounting
gates. Its independent Python validator reconstructs domain fingerprints from
validated saved geography and admission.

Foundation regressions use isolated native ProtoChunks and real native block
shapes. They cover cave and fluid gaps, intended cellar air, original anchors,
sloped floor planes and clearance, native pads and incoming feature rocks,
missing-anchor preflight, build-height bounds, block entities, and legacy/foreign
ownership. Their fixture permits native local-coordinate heightmap reads but
rejects foreign global coordinates, out-of-height access and any world chunk
request.

The client-only physical recorder observes original CARVERS columns and the
actual native choice and foundation result. After all selected writer batches
complete, it rereads every captured floor-to-anchor column throughout complete
selected protected domains and their one-chunk rim. Later natural or structure
writes therefore cannot be hidden by an earlier successful fill result. Existing
FULL results replace retained references when available; the recorder creates no
additional chunk request or ticket. Same-world rejoin uses the existing city
rereads to repeat the support proof against retained plain floor, anchor and
registry-identity metadata after world/chunk references have been released.

Per-column planes, final continuity checks, cut/fill changes, water, street
clearance and adjacent grades are emitted as physical evidence. Parks, stairs,
native structures and city boundaries do not share one universal flatness limit,
so these terrain and grade measurements remain explicit metrics. Executable
negative controls use the same final/rejoin predicate to reject hidden air or
fluid gaps, removed floors, changed anchors and invalid bounds. This documents the
acceptance mechanism; it does not substitute for exact-head rendered results.

The explicitly enabled disposable city clients also have a wall-clock watchdog.
A blocked render-thread disconnect produces a bounded thread diagnostic and failed
result. The watchdog and process-termination operation exist only in clientTest
and are excluded from the production JAR.
