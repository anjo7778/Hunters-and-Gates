# Native Food livestock custody

## Scope and current qualification

Both selected native controls **passed at `873b462` on 9 December 2026**,
with zero failures, errors or skips and normal native save/shutdown. The
[retained run](verification/regional-livestock-native-873b462/README.md)
includes the original XML, full log, command, source manifest and stopped-world
hashes. It qualifies the original-owner custody/output component and the
separate legacy-preservation control described below. The overall regional
economy workstream remains **incomplete**.

The [final ordinary build at `873b462`](verification/regional-build-873b462/README.md)
passed 1,712 tests across 341 classes and the original archive inspection.
That baseline profile excludes the Food GameTest holders; their successful
compilation and execution belong to the separate focused native run at the same source.

The fixture uses the published `FoodRuntime` owner and the overworld's original
`huntersgates_food_economy.dat`. It enters through the ordinary operator commission,
normal nineteen-site plan, original bounded construction method, and original
finite bootstrap. There is no detached replacement ledger for production, legacy
animal census, arbitrary founder count, alternate UUID authority, replacement
writer, or patched job deadline.

The pass is limited to declared component cuts and owner rehydration inside
one process. A full process restart, power loss, real-time animal movement,
native worker attendance and a completed regional supply chain remain
unqualified. The original domain clock advances to paid job deadlines. A declared
component work gate isolates the intended canonical job; it does not qualify
worker navigation. A same-body position change crosses a native chunk boundary
inside the original livestock premises; it does not qualify cow pathfinding.

## Implemented ownership and save order

`FoodLivestockCustody` stores each initialized site's active native UUID roster
inside the original `FoodSavedData`. Membership binds exact dimension and
supported species. Each site has at most 32 identities, including tentative
births; there are at most twelve roster-backed livestock/fishery sites across
the existing six-district limit. Empty membership does not erase initialization.
This uses neither a second economic owner nor an ever-growing list of consumed
identities.

Fresh founding derives eight land animals or sixteen fish from the original
bootstrap grant. It verifies the actual unfinished district, completed
construction cursor, original economy grant, planned business position,
unchanged founding population, absence of earlier founding and loaded entity
sections. It refuses caller-supplied replacement counts and established-body
censuses. The founding flag and initialized roster exist together before native
admission. A partial admission failure removes the attempted bodies and retains
the spent grant and initialized state, including an empty roster.

Animal-dependent production requires the healthy published original owner,
enabled production, initialized roster, ready original paid-input job and actual
eligible bodies. Every intersecting entity section must already be loaded;
checking block chunks alone is insufficient. An unavailable or pending entity
census yields unknown population, so observation cannot shrink the original
projection to zero or authorize a replacement herd.

For a negative-population harvest, the adapter first requires a healthy existing
original Food primary. It then retires the selected UUIDs in the live roster,
writes that same native owner, waits for its I/O worker and forces the resulting
primary file. `PrimarySavedDataCheckpoint` independently reads the actual raw
native data tag. The complete tag must equal both the expected write snapshot
and the current live snapshot, and that same stored tag must decode as healthy.
Only this completed check permits actual body discard and the original job's
output credit.

Raw primary comparison is intentional. Re-encoding a decoded `FoodEconomy` can
reorder existing JSON object keys without changing economic state. A logical
roundtrip therefore compares the entire semantic inner JSON and exact typed
outer fields. A completed native write instead compares its actual raw bytes'
data tag, including the saved economy bytes, against the expected snapshot.
Neither comparison ignores stock, jobs, schema, roster or other custody fields.

Healthy initialized ownership denies a consumed UUID when any older native
section restores it. Native join checks run even when the Food controller is
disabled, and normal site queries reconcile already loaded stale bodies. The
implementation does not scan historical entity regions, force-load animal
sections, or claim that saving only an animal's current chunk clears every old
copy. Confirmed native death can retire membership; unloading and temporary
absence do not issue new identities.

A birth batch first receives tentative live authority, counted within the same
32-identity limit. Its original business, recipe and ready time identify the
pending paid-input reservation. Every snapshot taken while that exact job
remains replayable omits the tentative batch, including a synchronous save
inside a newborn join callback. The same site's reentrant production is held.
After the original job completes, snapshots retain the admitted identities.
Cancellation of a partial batch removes its tentative memberships and bodies
without refunding or charging another input reservation.

## Native and inner schema compatibility

The two schema layers are independent:

| Layer | Accepted version and behavior |
| --- | --- |
| Native `FoodSavedData` envelope 1 | Preserves the original field set when no initialized livestock roster exists. A roster field injected into this envelope is rejected. |
| Native `FoodSavedData` envelope 3 | Requires the bounded roster field, initialized site records and existing original custody fields. An initialized empty roster still retains this version. Older native readers reject this envelope. |
| Inner `FoodEconomy` JSON 1 | Preserves the original economy without regional extensions. |
| Inner `FoodEconomy` JSON 2 | Preserves the existing explicit regional custody maps and non-food extensions. |

Prospective livestock ownership changes the outer envelope, not the inner
economic schema. Both envelope 3 / economy 1 and envelope 3 / economy 2 are
valid combinations when their respective original authorities are present.
Malformed, duplicate or incoherent roster data quarantines rather than
falling back to a new ledger.

An absent site record means legacy or uninitialized ownership; it is distinct
from an initialized empty herd. Such legacy bodies remain visible and intact,
but animal-dependent production stays held. There is no automatic adoption or
migration census. A founding flag, scalar count and body tags cannot establish
which older identities were already consumed. The implementation establishes
ownership prospectively and does not claim to repair that missing history.
Missing or quarantined owners likewise remain unavailable; they cannot be
interpreted as an empty authoritative roster.

## Conservative loss and remaining proof

An unavailable original primary refuses harvest before retirement. If a write
fails or returns an ambiguous result after retirement, the adapter issues no
output and does not put the UUID back into the roster. Further production
holds until an independent original-primary read agrees with the live
retirement. A normal save can resolve that hold without recovering output.

An abrupt exit after retirement but before output persistence can lose the
animal or leave its paid reservation held. A retry does not infer completed
work from absence and may incur further conservative loss. There is no
lossless job/animal recovery receipt. The passing component models such a
cut by rehydrating the exact original primary; a separate full process-restart
proof remains pending. Native death loot, egg-item consumption, unrelated crop
paths and whole-filesystem power-loss durability are outside this guarantee.

## Declared fixture bounds

- One clear elevated footprint, remote from the allocated GameTest structure.
- Exactly 56 explicitly requested chunks: seven by eight, including the normal
  plan's service lanes and original animal-observation margins.
- Original native entity readiness has the shared thirty-second preparation
  deadline. The subsequent component has the declared 200-tick gameplay bound.
- The original forced-chunk set and loaded-chunk count must remain unchanged
  during custody/output transitions after preparation.
- Two distinct normal commissioning grants reuse the same restored empty
  footprint sequentially. Each construction invocation retains its original
  256-placement maximum. The second grant exists only to interrupt founding
  after a real first animal admission.
- Listeners, native visibility, directory permissions, ticket ownership, and
  the previous Food enable/hunger setting are restored. Fixture bodies and
  blocks are cleaned up. Cleanup preserves the original finite ledger history;
  it does not rewind a durable retirement or reinstall an obsolete owner.

## Qualified native observations at `873b462`

`FoodLivestockCustodyGameTests.originalLivestockRetirementRejectsSavedSectionReplayAndInterruptedGrants`
passed every assertion below. Its 56 explicit chunks remained bounded, the
observed loaded count stayed at 2,719 during custody/output transitions, and
the original forced-chunk set remained unchanged.

| Control | Observed result |
| --- | --- |
| Normal founding | Exactly eight land animals and sixteen fish from the original bootstrap, with three cows, three chickens, and two pigs in the land grant. |
| Valid schema three | A healthy full `FoodSavedData` roundtrip retains exact typed outer NBT, plans, founding flags, initialized rosters, and the complete semantic inner economy. Existing JSON object-key order is not treated as economic state. |
| Original entity section | The original entity manager saves the actual cow to its old native entity-region file. Its storage reads that section asynchronously; the test waits for completion before accessing detached decoded bodies. |
| Cross-chunk consumption | The same registered cow moves into another loaded chunk within the same premises. An original paid canonical meat job retires its UUID in the exact original primary before physical removal and output. |
| Finite breeder floor | The same still-ready job cannot consume another cow once only the two native breeding cows remain. The successful job credits exactly three beef and one leather, with no duplicate dropped items. |
| Original-primary cut | Detached primary readback contains the retired UUID set and the still-pending job before output credit. Rebinding that exact primary models owner rehydration at this conservative cut; the unsaved output is lost. |
| Saved-body replay | The actual native join event rejects the cow decoded from its older saved entity section, including while Food is disabled. |
| Already loaded stale body | A separately declared existing-loaded control restores the saved stock marker onto an actually registered old body. Normal population observation removes it without adopting its UUID. |
| Unknown authority and disabled save | Unknown or quarantined owners report unknown population and cannot consume stock. Disabled Food or native saves deny production while preserving original identities. |
| Real primary-write failure | A ready original poultry job encountered actual POSIX denial of native temporary-file creation. The original `SavedData` / `IOUtilities.atomicWrite` exception was observed. It left zero chicken output, an unconsumed body, and retained in-memory retirement. |
| Recovery from failed save | Further production remains held while native primary and live retirement disagree. A normal original save resolves that disagreement; stale-body reconciliation does not recover lost output. |
| Interrupted two-fish birth | Cancellation of the second actual native admission removes both attempted bodies and tentative IDs. The original job and its two-kelp reservation remain; inputs are neither duplicated nor refunded. |
| Reentrant birth snapshot | Each newborn join sees tentative live admission authority, while a full schema-three save/reload omits the entire tentative batch and retains the exact original pending job. A reentrant production attempt fails. |
| Completed birth | The original job completes once, exactly two real newborns remain registered, and the next full snapshot and native primary retain their exact UUIDs. |
| Pending entity data | An actually empty chunk already inside the original observation margin is unloaded and reloaded through native entity-manager transitions. Both unavailable and pending states return unknown population; the original runtime observer preserves the existing model count. |
| Interrupted founding | A second normal grant cancels its second actual land-animal admission. The original owner retains a healthy initialized-empty roster, and neither retry nor exact-primary rehydration reissues that grant. |

The separately passing compatibility test
`FoodWorldGameTests.foodLegacyLivestockCannotAcquireCustodyOrRespawnFromProjectedCounts`
uses four explicitly unqualified legacy cow bodies. Four satisfies the old meat
recipe's population threshold, so its refusal cannot be explained by too few
animals. Both obsolete mutation and unknown-owner production paths refused;
larger or smaller projected counts neither created nor deleted those animals.
The actual eight-founder and finite-breeder assertions belong to the original-owner
fixture above.

## Qualification and evidence

Use the existing focused Food GameTest runtime (`--food-tests` in the native
launcher, or `-PfoodTestsOnly=true` for the underlying Gradle profile) and
`gameTestFilter` to select the new custody method and the legacy compatibility
method. The baseline profile deliberately excludes `Food*GameTests` holders;
an empty selection there neither compiles nor qualifies the Food fixture.
The focused Food profile compiles `DiagnosticGameTestFilterMixin` and retains
only that selector in its diagnostic mixin configuration. Its other test mixin
configurations remain empty. Without a filter, the selector leaves the complete
focused Food registration unchanged; currency-only configuration keeps its
existing empty diagnostic configuration.

At `873b462`, this focused profile compiled the exact fixture and executed
exactly the two requested methods. The original result contains two passing
cases, and the log records normal server shutdown. Both commissioning calls
returned the original nineteen-premises queued response. Because the disposable
GameTest server's default operator level is zero, the fixture temporarily used
an original level-two operator entry, honored the permission-change event,
checked effective native authority, and restored the previous entry. Food's
permission check, complete preflight, plan and finite grants stayed unchanged.

The retained attempt history distinguishes the corrections from execution:

| Attempt | Result |
| --- | --- |
| [`fc4e9d9` baseline profile](verification/regional-livestock-fc4e9d9-profile-refusal/README.md) | Empty Food selection refused before the native server started; zero cases, no native pass. The 1,712-test ordinary build remains valid. |
| [`cf3f23d` focused compile](verification/regional-livestock-cf3f23d-compile-refusal/README.md) | Unavailable two-BlockPos AABB constructor rejected; zero native cases. The correction used the identical lower corners as Vec3 without changing bounds. |
| [`2cf781f` native run](verification/regional-livestock-2cf781f-commission-refusal/README.md) | Legacy control passed; custody failed during operator commissioning before founding or production. Normal save/shutdown does not make this an overall pass. |
| [`873b462` focused native run](verification/regional-livestock-native-873b462/README.md) | Both selected controls passed, with zero failures, errors or skips and normal save/shutdown. |

The successful run emitted `HG_FOOD_LIVESTOCK_CUSTODY_PASS` with the cow UUID,
old and moved chunks, explicit chunk count, loaded count, and explicit
`owner_rehydration_component_not_process_restart` scope. The retained XML and
normal shutdown independently establish execution completion. The expected
atomic-write AccessDeniedException in that same log is the exercised failure
control, not an unreported test failure.

The bounded roster codec has separate ordinary rejection controls. This native
fixture does not claim a complete thirty-two-animal physical capacity trial or
loss-of-power durability. Generated freight and population scenes, recurring
non-food intake, funded roadside recovery and full process-restart acceptance
remain separate outstanding work. This pass does not change the previously
failed population scene into a passing population/employment result.
