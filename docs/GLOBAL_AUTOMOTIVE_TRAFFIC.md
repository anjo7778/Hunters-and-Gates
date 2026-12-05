# Global Automotive & Traffic — candidate, not activated

## Native integration status

The feature branch now contains an optional adapter for the exact MTS 24.0.0
NeoForge 1.21.1 engine, alongside the original Automobility backend. The engine
JAR was acquired and matched against the successful core/all smoke receipts:
SHA-256 `1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251`,
6,131,756 bytes. Public API evidence is saved under
`docs/evidence/global-automotive/exact-mts-24.0.0/`.

`RoadVehicleBackends` routes an existing registration to its original provider.
MTS native keys use the actual pack/model/variant tuple from `PackParser`, not
filenames or concatenated guessed identifiers. Unknown providers, changed model
envelopes, missing native parts and unsupported engine versions fail closed.
The existing `TransportState` remains the vehicle, ticket and ownership owner.

Implemented paths include native staging/publication/rollback, capture and
restore of parts/cargo/fuel, actual linked-seat boarding and dismounting,
controller/ground/heading queries, native driver inputs, garage storage and
collection, recovery and incident integration. Medical crews and hunter
passengers use provider-owned seats; the existing MTR bridge retains its direct
seat contract. Controls do not teleport a vehicle or replace its physics.

MTS's own network channel requires an additional authenticated boundary for
managed cars. Exact-version optional mixins preserve the connection sender,
then check the existing ownership/ticket ledger, current native seat, range,
input bounds and item-transfer custody before dispatching native packets.
Client-supplied actor UUIDs and server-owned synchronization payloads cannot
serve as authorization. The packet tests include real native target objects and
actual item transfers.

### Verification and activation boundary

`-PautomotiveRuntime=none|core|all` selects a disposable development runtime.
The engine is an exact compile-only dependency when the runtime is `none`.
All eleven external JAR hashes/sizes are pinned; development JARs are neither
bundled into the addon nor committed. `.github/workflows/automotive-native.yml`
runs genuine Minecraft GameTests and refuses an empty, skipped or partial
expected suite. Native registry enumeration is labelled as discovery, not
as proof of driving qualification.

The added fixtures cover native seat lifecycle, occupied capture without
passenger duplication, exact cargo/fuel custody, missing-part rollback,
acceleration/steering/braking with explicitly supplied test fuel, authenticated
controls and cargo transfers, actual production garage collection/storage,
provider-mismatch rollback, and absence of MTS. Execution results are recorded
separately; the existence of a test is not a passing result.

The regional selector still needs an approved native model/loadout catalogue,
authoritative country traffic-side binding and the finite-stock transaction
boundary. In particular, many native pack vehicles are sold as unfinished
chassis; their factory defaults do not install every wheel or seat. No blanket
"all models drivable" approval, synthetic stock, free NPC fuel or automatic
conversion of saved vehicles is introduced. New native dealerships and public
fleet selection must consume genuinely qualified and stocked loadouts.

The managed manifest, active pack lock, main release and Test Studio activation
remain separate from this feature branch. Native render/animation acceptance,
road-grade/intersection behavior and full combined-stack acceptance remain
required before promotion.


Target: Minecraft 1.21.1 / NeoForge 21.1.259. The catalog in
`profiles/global-automotive/catalog.json` includes every previously selected
vehicle pack plus the parts and Official Content Pack dependencies. Publisher
file pages list the target game version and loader. R.A.G.E is a beta and HYPER
is a new release; isolate those two using the core/all cohorts.

## Prepare and test

From the checkout, use a **new** directory outside the repository, not an
existing game installation:

```sh
python tools/stage_global_automotive.py --output /tmp/hg-auto-core --cohort core
python tools/compatibility.py --source /tmp/hg-auto-core --output /tmp/hg-auto-core-results --accept-eula
python tools/stage_global_automotive.py --output /tmp/hg-auto-all --cohort all
python tools/compatibility.py --source /tmp/hg-auto-all --output /tmp/hg-auto-all-results --accept-eula
```

On Windows use unused paths outside the checkout instead of /tmp. Accept the
Minecraft EULA only if authorized. Staging downloads the exact published files,
records SHA-256 and size, creates an independent manifest and lock, and retains
all base mods and overrides. The first download is a candidate acquisition,
not approval of the bytes; independently review the receipt before promotion.
If download, validation, metadata or server startup fails, do not omit a pack
or change a pin silently. The existing compatibility runner is a smoke test,
not a native driving test. If a content-only pack lacks NeoForge metadata,
explicitly investigate the MTS content discovery path; do not bypass the
runner's checks without reviewed evidence.

## Integration contract and qualification

The initial candidate is based on main and **does not modify** its active
manifest, lock, release, or Studio activation. Rebase the candidate on the
approved integration stack with Phase 4/7, new city generation and country
policies before gameplay qualification. Existing Automobility/transport
ownership and routes remain authoritative. Do not replace or convert vehicles
in saved worlds yet.

- Validate installed pack vehicle and part registries, recipe dependencies,
  models, texture/audio paths, collision dimensions and memory. Catalog
  preferences do not assert individual vehicle IDs or verified inventories.
- Implement an optional MTS transport adapter behind the existing transport
  interface; preserve stable vehicle, route, owner, passenger and cargo IDs.
  Never create a second fare, wallet, route, or ownership ledger.
- Use actual country policies for traffic side, driving laws, plates and
  region selection; the catalog's presets are fallback proposals. Allow
  global imports and finite inventory via the existing regional freight and
  economy systems, not free infinite vehicles.
- Test manual driving, NPC steering, slopes/road grades, intersections,
  parking, passengers, public transit, emergency dispatch, freight, fuel,
  maintenance, save/reopen and chunk transitions. Preserve the existing
  Phase 4/7 rail, ferry and air behavior. Test Epic Fight and ParCool mounting
  and dismounting, large-population performance and absence of MTS.
- Add dealership, traffic, police/emergency and import/export integration
  only through existing authoritative APIs. A working pack is not evidence
  these systems are implemented.
- Compare core and all cohorts, record native rendered evidence, then review
  exact locks and separately approve activation. Until then Automobility is
  not replaced and no main release is changed.

No third-party binaries are committed or redistributed. Exact CurseForge
references are recorded in the catalog. No game or compatibility test has
been executed by this staging commit.

## Static MTS inventory

The candidate builder now records `mts-inventory.json` from the same downloaded
JAR bytes used to compute the lock. It inspects pack master identities, classic,
layered and modular vehicle definition paths, category counts, duplicate pack IDs
and ambiguous master layouts without extracting or publishing third-party assets.
The inventory is a discovery aid, **not** a native registry or drivable car count.
Conditional entries, variant names, aircraft, trailers and cross-pack references
require native verification. Missing masters and identity collisions remain
visible; no synthetic vehicle IDs are inserted into country or transport data.
The workflow uploads the inventory alongside receipts and cancels superseded
runs for this feature branch. All eleven catalog pins were compared to their
CurseForge file listings; that confirms published metadata only, not downloaded
bytes or native runtime behavior.

## Regional selection core — source only

`RegionalVehicleSelector` is a pure Java selection component for **new**
road registrations. Its logical model ID must be assigned by the reviewed
catalog; its native key must be the unambiguous fully qualified provider
identity. The caller supplies the exact active-stack fingerprint, reviewed
native models, authoritative country traffic side and road dimensions,
allowed packs and currently available stock. It rejects missing or stale
qualification, duplicate logical/native IDs, wrong service role, untested
traffic side, inadequate cargo/seats/clearance/grade, and manual-only models
for NPC trips. It returns empty when no candidate qualifies; it neither
manufactures stock nor selects an unsafe substitute.

For eligible new cars, regional suppliers receive a configurable-in-future
3:1 per-model preference over allowed imports; this is not a guarantee of a
particular regional market share. Selection is seed-stable for a request
with the same inventory and world/country identity, independent of registry
iteration order. It does not reserve stock or mutate saved vehicles.

The Phase 4/7 preview at `0b1f990af7616cc0db4b759edea52dc1aba89431`
shows the real integration boundaries: `TransportState` owns vehicle and trip
records, `TransportService.OFFERS` holds the six existing role offers,
`VehicleOwnershipService` owns transactions, `RoadTrafficServer` directly
handles Automobility entities, and `PhoneVehicleService` reads that same
ownership and native runtime. Integrate an optional MTS provider through
these owners rather than adding a second garage, trip or payment ledger.
The current country view has no explicit traffic-side field; obtain it
from the approved country policy expansion, never infer it from country
names. Preserve existing model IDs and saved registrations; choose new
models only at the authoritative purchase/provisioning boundary and
revalidate stock and price before commit. The static inventory report is
not an approved native model registry.

Seven Java regression tests cover this isolated component. The native
MTS provider, approved registry import, country policy binding, actual
NPC steering, ownership/stock transaction integration and native tests
remain outstanding. No existing backend or managed pack is modified.

## Initial physical backend seam (historical design)

`RoadVehicleBackend<E extends Entity>` separates unpublished native creation,
restore, autonomous restore, capture/parked capture, steering, braking, parking
approach and road clearance from the authoritative trip and ownership logic.
`AutomobilityRoadBackend` delegates these operations to the existing
`AutomobilityAdapter` without changing the model keys, native NBT or control
implementation. `RoadTrafficServer` now uses that interface for 34 physical
operation call sites, while retaining the existing Automobility entity type
and identity tags. That initial commit ran only with Automobility; the current native implementation is described above.

This is an incremental refactor, not multi-backend gameplay. In particular,
native speed, hitboxes, passenger and incident handling, spawn/dematerialize
custody, phone/garage/ownership entry points and persistent provider binding
still need review before enabling another backend. Never fall back from
a saved MTS registration to an Automobility body or decode one provider's
native payload in the other. New selection and stock transactions must keep
the existing authoritative transport and society owners.

Publisher references for the intended MTS engine:
- https://www.curseforge.com/minecraft/mc-mods/minecraft-transport-simulator/files/7926606
- https://modrinth.com/mod/immersive-vehicles/version/24.0.0-1.21.1

They identify the exact released 24.0.0 NeoForge 1.21.1 candidate, not its
downloaded byte digest, native classes or validated method signatures.
The native provider must be implemented against acquired exact release
bytes and tested with real content packs. Do not assume API equivalence
with older public forks or package the upstream engine in the addon.
That initial refactor enabled no native MTS provider or runtime migration;
see the current implementation and activation boundary above.
Existing full-stack native transport regressions remain mandatory.

## Persistent model/provider identity (initial binding)

The existing `TransportState.Vehicle.model` is immutable for a saved vehicle
registration. `RoadModelBinding` uses that invariant rather than changing
transport schema 2 or creating parallel saved state. All six existing road
frame IDs retain Automobility custody. A future approved MTS native
pack/model/variant key receives a distinct bounded
`huntersgates_mts:<sha256>` ID. The native registry must resolve that key and
validate the binding; the hash is an identity, not a qualification receipt.

Automobility's road traffic path now checks that it owns the registration
before creating/restoring bodies, boarding a saved service, garage
collection/storage, interaction, joining/leaving, and the guarded recovery
path. Missing/foreign model IDs fail closed rather than being decoded as
Automobility frame IDs. Existing ownership records, model IDs and payloads
are not converted. That initial binding did not yet contain an MTS provider. The current provider
is described above; native dealership offers and cross-provider migration are
not enabled by this binding.

Verification: a local Java 21 compilation of the exact
`RoadModelBinding.java` blob `e4507bf60e38eb5d002dd343cecb82f0f679f83a`
passed 27 standalone assertions (legacy frames, foreign/malformed IDs,
stable bounded MTS ID, variant/case distinction and malformed native keys).
Four repository JUnit methods cover the same contract but have not been run
in the full addon suite. This is **not** a native Minecraft or persistence
regression pass. The full-stack road integration remains unqualified.
