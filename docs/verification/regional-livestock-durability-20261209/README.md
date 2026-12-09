# Regional livestock durability: unresolved gap and proposed boundary

Date: 2026-12-09. Read-only implementation review against commit `69679ca`.

This is a design and evidence note, not a native pass or an implemented fix. No
production code changed and no JVM or native test ran for this review. The
current livestock consumption path remains **unqualified for abrupt-crash
duplication safety**. Existing normal stop/reopen evidence does not cover this
cut.

## Observed failure

`addon/src/main/java/com/huntersandgates/food/world/FoodProductionSites.java`,
`commitProduction`, selects actual tagged animals of the recipe's species,
requires two breeding animals to remain, and calls `Mob.discard()` on the
selected bodies. It then returns success. The slaughter path has neither an
entity-storage checkpoint nor a durable record of consumed native UUIDs.

`addon/src/main/java/com/huntersandgates/food/economy/FoodEconomy.java`,
`advanceBusiness`, credits the reserved output and removes the original job
when that gate returns success. A Food save can therefore contain credited
leather/beef while an older native entity-section save still contains the cow.
After an abrupt process exit, that cow can return and be selected again.

Additional relevant source facts:

- `FoodProductionSites.animals` recognizes stock from
  `huntersgates_food_livestock` and `huntersgates_food_site` tags, live presence
  inside the site's inflated bounds, and UUID order. There is no comparison
  with an authoritative set of live stock identities.
- `addPopulation` creates ordinary persistent native bodies with random UUIDs.
  `synchronizePopulation` may found a herd when explicitly allowed, but does
  not recreate missing established animals when `allowIncrease` is false.
- `FoodRuntime.buildPending` calls that founding path and records only the
  site's membership in `livestockFounded`. Breeding also goes through
  `FoodProductionSites.commitProduction`.
- `FoodEconomy.Job` currently stores recipe, ready time, outputs, and population
  delta. It does not store native animal custody or a unique harvest receipt.
  Negative population is reserved when the job starts.
- `FoodSavedData` schema 1 has founding flags, the original economy, and
  districts, but no live-animal roster. `observePopulation` only reduces
  capacity; it is not proof of individual identity or retirement.
- `FoodDistrictBuilder.fullyLoaded` checks native block-chunk availability.
  This does not by itself establish that asynchronous entity sections have
  finished loading.

These are actual implementation gaps. Missing abrupt-crash qualification is a
separate validation gap. The physical finite-herd assertions in
`FoodWorldGameTests` demonstrate body removal, breeder preservation and no
automatic recreation within one running world. They do not establish what an
older entity region contains after a crash. `FoodFiniteGoodsSourceTest` also
labels its manufacturing fixture as a domain fixture and supplies leather as
an input; that is not native cow-retirement evidence.

## Why a scoped section flush is insufficient on its own

The pinned engine exposes useful original-owner APIs:

- `PersistentEntitySectionManager.areEntitiesLoaded(long)` checks entity-load
  state. Its private `storeChunkSections(long, Consumer)` can serialize an
  individual chunk through `EntityPersistentStorage`.
- `EntityStorage.storeEntities` writes original entity NBT through
  `SimpleRegionStorage`. `SimpleRegionStorage.synchronize(true)` and `read`
  provide a native write barrier and original stored-NBT observation.
- Existing main mixins `NativeEntitySectionsAccessor` and
  `NativeEntitySectionStorageAccessor` expose the native manager and section
  storage. They do not currently expose the complete save/read barrier above.

Those APIs were inspected from the installed pinned engine's class metadata
and bytecode; no engine behavior test was run. In particular, the private
store method may request a chunk's entities when its state is fresh, so a
bounded implementation would have to check `areEntitiesLoaded` first.

An animal can move after an earlier save. Flushing and independently reading
only its current chunk proves absence there, not absence in a former persisted
chunk. Tracking loaded origins in memory improves that evidence but does not
discover a stale copy left in some other chunk by a previous crash. Clearing
such tracking on restart would lose precisely the information needed for this
case. Nested passengers also require explicit UUID inspection if section NBT
is used as evidence.

`saveAll` is not a proven bounded substitute. It touches the manager's wider
save set, may wait for pending native loads, and offers no fixed per-harvest
work budget. It also cannot demonstrate that every historical unloaded
location of a UUID has been rewritten. A full entity-region scan or raw region
rewrite would change the scope and ownership model and is not proposed here.

The existing `FoodBlockCheckpoint` is a useful ordering example, but its fixed
block positions do not move between native saves. Its current-chunk evidence
cannot simply be applied to mobile animals.

## Recommended authority: bounded live identities in the original owner

The defensible direction is a bounded **active UUID roster in the existing
Food owner**, attached to each established livestock/fishery business. This
does not require an accumulating tombstone set, another economic owner, a
sidecar journal, a region scan, or a claim that two independent saves are
atomic. Once a UUID is removed from an initialized roster, absence continues
to deny it even if a much older native chunk later restores that body.

Each membership must bind the exact site, native dimension, UUID and supported
species. Reject duplicates across owners and cap active identities at the
existing 32-per-site population bound; include pending births in that bound.
Only actually commissioned livestock/fishery sites may own a roster. A
missing roster and an initialized empty roster must be distinct states.

This authority must be used together by all of these paths:

1. **Founding.** Allocate the finite founder identities under the original
   district grant. The roster, grant status and commission progress must have
   coherent original-owner serialization. An interrupted foundation must not
   generate a second roster or replace missing established members.
2. **Breeding.** Bind each new UUID to the already-funded original job. Enroll
   the identity before calling native admission, so the join gate can recognize
   it; successful job completion and roster additions must serialize together.
   A partial `addFreshEntity` failure must remove tentative admissions without
   leaving reusable capacity or new grant authority. A newborn saved only in
   entity storage, with no membership in the recovered Food owner, must not be
   adopted as a free replacement after restart.
3. **Harvest.** Select only actual, owned, eligible native bodies. Persist the
   membership retirement before exposing the corresponding output. A failed
   or ambiguous checkpoint must withhold output and pause/reconcile; blindly
   putting UUIDs back into the live roster can undo a retirement that reached
   disk despite an error response.
4. **Admission and existing-body queries.** Reject stale tagged bodies before
   admission when the healthy original owner has an initialized roster and
   denies that identity. Filter/reconcile already loaded bodies as well;
   adding a join handler alone misses bodies present before initialization.
   Neither a body tag nor a matching population count can re-enroll an absent
   UUID. Checking an existing owner must not initialize a new Food ledger.
5. **Ordinary lifecycle.** Confirmed native death can retire membership;
   cancellation, chunk unload, temporary absence, or an escaped animal must
   not be treated as proof of death or permission to create a replacement.

Admission protection must not depend on the Food controller currently being
enabled: an initialized disabled owner still owns its roster.
`FoodRuntime.existingData` already provides checkpoint-aware lookup without
starting the controller. If the original owner is missing, unreadable or
quarantined, deny production and new identity enrollment. Do not silently
convert unavailable ownership into an empty authoritative roster and destroy
all saved bodies. The exact treatment of such unresolved joins must be
specified before implementation; the guarantee cannot extend to an owner
whose identity data is unavailable.

The existing monster path provides a relevant local event-ordering example:
`MonsterGateEvents` rejects retired joins at `HIGHEST` and rechecks at
`LOWEST`; `NativeMonsterGateBridge` also reconciles already watched bodies.
Its durable retirement authority is a precedent, not a ready-made livestock
implementation.

## Transaction and recovery decisions that must be explicit

A small **safety-only** implementation can retire membership on the original
Food primary, wait for the write and verify that primary independently, then
discard the actual selected bodies and return success to the existing job.
It can conservatively lose an animal or reserved work at an interrupted cut.
It must never compensate by importing stock, resurrecting a UUID, or issuing
a fresh founding grant.

| Abrupt exit cut | Permitted conservative outcome | Forbidden recovery |
| --- | --- | --- |
| Before a verified retirement checkpoint | No output credit; original primary remains the authority | Trusting a dirty live roster as proof of persistence |
| Retirement saved, body still serialized | Restored body denied by absent membership; no new output implied | Re-enrolling that UUID from its native tags |
| Body removed, job output not checkpointed | Lost animal or held reservation | Crediting output merely because no body can be found |
| Output and job completion saved | Output remains and consumed UUID is denied in every later section | Crediting the same completed job again |
| Save result ambiguous | Hold and independently reconcile original primary | Rollback of retirement based only on the thrown exception |

If recovery must also preserve the exact completed work, add a bounded native
animal reservation to the original production job. It needs a stable job
identity, exact selected UUIDs/species, and a phase that distinguishes durable
retirement from credited completion. Persist retirement intent before body
removal; persist output credit and job/receipt retirement in the same original
Food snapshot. A retry must find that exact reservation, not select a new cow
and call it a replay. Recipe ID alone is reused across jobs. A new recovery
receipt must not outlive or conflict with an independently restarted job.

The safety-only and work-preserving variants have different guarantees. The
implementation and documentation must choose one rather than describing a
loss-tolerant ordering as an atomic or lossless entity transaction. In
particular, replaying a still-pending job after membership was retired can
consume another animal; preventing that loss requires the reservation above.

Original-owner write/read patterns already exist in
`NativeCitySupplySettlement.writeExisting`, `RegionalSupplyCheckpoint` and
`FoodSavedData.readPrimary`: bind the exact owner/path, complete the write,
force the primary, independently decode it, and compare the expected state.
`PrimarySavedDataCheckpoint` explicitly says readback alone does not prove a
disk sync. A Food-only livestock path must not unconditionally rely on the
optional Society `WorkshopDataStorageAccessor`; use an appropriate original
Food owner binding instead. File forcing and readback should not be described
as a stronger whole-filesystem power-loss guarantee than they provide.

## Migration limitation

Schema-1 worlds have no authoritative live identity history. A one-time census
of currently loaded, correctly tagged bodies is an observation, not proof
that none is an older already-consumed cow. The scalar population and founding
flag cannot supply that missing evidence. This fix cannot retrospectively
qualify historical consumption under the old code.

Do not automatically manufacture a roster from the ledger's expected count,
recreate bodies, or repeatedly adopt all tagged newcomers. Any permitted
legacy census needs all intersecting **entity sections**, not merely block
chunks, already loaded; exact species/site/dimension checks; a bounded count;
and a once-only durable initialized state. Excess, partial visibility and
unproven identities must hold migration. Because an apparently matching
census still cannot prove past retirement, strict migration must remain held
without an explicitly defined compatibility boundary. A fresh commissioned
roster can establish the guarantee prospectively without claiming this older
history is proven.

## Next implementation and test boundary

Implement one coherent change after deciding migration and loss semantics:

- `FoodSavedData.java`: bounded roster codec, initialized state, ownership
  checks and quarantine validation, with an explicit compatible schema plan.
- `FoodRuntime.java`: founder and production integration, existing-owner
  admission/query protection, and lifecycle handling without reseeding.
- `food/world/FoodProductionSites.java`: owned-body selection and tentative
  birth/harvest operations; remove direct bypasses of roster authority.
- A focused Food-local custody/checkpoint class: original-owner binding,
  completed retirement write and independent primary readback.
- `FoodEconomy.java`: only if work-preserving recovery is selected, expose and
  persist the exact original job/animal reservation and completion transition.

No new entity-storage mixin is needed merely to enforce a live roster. If an
implementation does add Food mixins, update the exact Food configuration
expectations in `tools/power_release.py` and `tests/test_power_release.py`;
do not relax their allowlist.

Keep validation narrow but independent of the implementation's own claims:

1. Codec and state tests: 32-member bound including tentative births, duplicate
   UUID across sites, unsupported species/dimension, initialized-empty versus
   unmigrated, malformed/future data, and no unknown-UUID re-enrollment.
2. Ordering/failure tests: failed and ambiguous original-owner save, independent
   readback mismatch, no output before retirement proof, and the chosen loss
   or exact-reservation recovery behavior at each cut in the table.
3. Native focused controls: found real tagged animals; save a cow in one native
   section; move it across a chunk boundary; harvest through the real original
   job; restore an old serialized body after reading the saved Food owner; and
   prove that the same UUID is denied both on join and in already-loaded
   queries. Check no leather, meat, live population or founding credit appears
   a second time. A raw `Mob.discard` assertion is insufficient.
4. Birth/founder interruption controls: partial native admission, newborn-only
   entity save, original-owner-only save, disabled Food, and an unavailable
   original owner. Assert no replacement grant, no free newborn, no forced
   chunk loads and no increase in the bounded live roster.
5. A bounded restart scenario must separate the original Food primary from
   intentionally stale original entity storage. A successful graceful shutdown
   can flush away the very cut being tested and therefore cannot serve as that
   evidence.

None of these proposed tests has been run in this review. The current regional
acceptance limits and existing native qualification requirements remain
unchanged.
