# Waystones cold-reopen preparation review

## Original failure and its scope

The exact-source development client at
`1a4731c47e7a2a53da4f263cee2190c49198c45d`, run
`05f7b0f2-fce9-4af2-8e4b-9c42fd141644`, reproduced the post-reopen travel refusal.
This was the original normal seed-9 Alpha 1 world and the pinned Waystones
21.1.48 / Balm 21.0.68 runtime. It used the actual generated, activated hubs and
the provider's native destination menu. The retained result is **failed**, with
11 of 12 frames and 14 of 16 attestations, at
`native reopen travel reached original second hub`. Its terminal record was
written at `2026-12-10T19:44:25.342437616Z` after the existing step watchdog.

The original evidence remains under
`addon/build/alpha1-client/05f7b0f2-fce9-4af2-8e4b-9c42fd141644/` in the retained
source-build checkout. The diagnostic observer did not alter cancellation,
native requests, results, block entities, coordinates, chunks or payments. Its
preparation task returned the identical previous provider result. These hashes
identify the retained originals; this review is not a replacement result.

| Original file relative to the run directory | Bytes | SHA-256 |
| --- | ---: | --- |
| `alpha1-client-evidence/result.json` | 48,661 | `21d3b44d69dd48e7870e3f1bda011cd7d716778c8cef0128559714c5343d29b3` |
| `alpha1-runtime-inputs.json` | 6,122 | `a890a4af5ebeea2526a9efb1001659a0d59c1950715c8d88ac8d8b7dfc115a4c` |
| `alpha1-client.marker` | 37 | `9d545b64d0e1c93ed623f75223bf79f8e13a742564a6b4ed9dba21b762e92a5f` |
| `logs/latest.log` | 663,635 | `daada27af6365ab2402f64acea08c11c617765c323672b23374d7ce3845f9d68` |

This is component and rendered development-client evidence. It does not claim
that the client loaded the packaged candidate JAR, a natural survival journey,
human visual acceptance, or release readiness.

## Actual provider boundaries

The original result contains the bounded witness at
`observations.native_travel_diagnostics.provider.records`. Context 1 is the
first journey, from the already visited second hub to the first hub. Context 2
is the attempted return after the exact world was saved and reopened.

| Context and original sequence | Native game time | Original observation |
| --- | ---: | --- |
| 1, sequences 1–2 | 3120 | `Pre` and `Prepare` were not cancelled; the provider requested its original two destination chunks. |
| 1, sequence 3 | 3120 | The adapter's preparation task returned success. |
| 1, sequences 4–5 | 3120 | `Entity.Pre` was not cancelled and had no override. `Complete` reported a successful original player and no error. |
| 2, sequences 6–7 | 3295 | `Pre` and `Prepare` were not cancelled; the provider requested chunks `(-18,-21)` and `(-19,-21)`. |
| 2, sequence 8 | 3300 | The preparation task returned the adapter's refusal: “Your travel request changed while its destination was loading. Try again.” |
| 2, sequence 9 | 3300 | `Complete` reported no primary result and the same error. No `Entity.Pre` occurred for this context. |
| Sequences 10–11 | Client 3312 | The real client action bar received that same refusal twice. |

Every provider boundary above ran on its original **Server thread**, with
`server_thread=true`. The cold request kept the same world, server instance,
living connected player UUID, source UUID/anchor, target UUID/anchor, and player
position. The first hub's UUID was
`25e584c2-4c15-4cb4-8ac3-9dfcb12c0f25`; the second hub's UUID was
`897f6866-fa9a-4532-95d6-af11153d3d82`. The cold target retained its native upper
anchor `(-288,73,-323)`. The player remained at `(-192.5,72,91.5)` beside the
first hub.

The successful first trip also provides actual movement evidence for the
[upper-anchor landing calculation](waystone-landing-review.md): its native
anchor was `(-193,73,92)` and its unmodified final feet position was
`(-192.5,73.5,91.5)`. No larger descent allowance or coordinate correction is
needed. The cold failure happened before landing validation could authorize
movement or the native requirement owner could consume payment.

## Loading order and the rejected check

The pinned provider source is
[Waystones commit 7e28aca5](https://github.com/TwelveIterations/Waystones/tree/7e28aca5f0a71827fb2cfbbfb151ca76519149f8).
The downloaded `waystones-neoforge-1.21.1-21.1.48.jar` has SHA-256
`55d35d06bc273a97324c0a24728d199dc9e42f43c57f62d3ec61969eb09bae06`.
Its actual bytecode agrees with this ordering:

1. `WaystoneTeleportManager.loadDestinationChunks` chains the supported
   preparation tasks before requesting the native FULL futures. Each FULL
   completion is routed through `MinecraftServer.execute`, then completes the
   shared future. The observed continuation was on the server thread; moving
   validation off that authority or removing the thread check is unwarranted.
2. The exact NeoForge 21.1.259 Minecraft sources used by this build show
   `ChunkStatusTasks` registering newly loaded block entities through
   `LevelChunk.registerAllBlockEntitiesAfterLevelLoad` before returning the FULL
   chunk. That method queues them through `Level.addFreshBlockEntities`.
3. `Level.tickBlockEntities` invokes the queued original `onLoad` callbacks on a
   native level tick. FULL completion alone does not establish that this pass
   has happened. `ServerTickEvent.Post` in a strictly later server tick occurs
   after that normal level pass.
4. The pinned Waystones block entity initially holds `InvalidWaystone`.
   Server-side disk `loadAdditional` restores the saved UUID; its native
   `onLoad`/`loadBackingWaystone` resolves the original registered identity.
   `getWaystone` and `WaystonesAPI.getWaystoneAt` read the current field directly.
5. The adapter's original `sameRecordedSite` calls `physicalBase`, which requires
   both physical halves to report the same valid native UUID. Calling that check
   directly in FULL completion can reject an intact pair whose original
   callbacks are still queued.

The recorded unchanged context narrows the original refusal to the loaded
physical-site check. The original witness does not log each block entity's
instantaneous private field. The block-entity timing diagnosis follows from
the exact native loading sequence and is exercised directly by the new native
codec regression; it should not be represented as an extra observed field in
the failed result. Ordinary provider proxy/onLoad handling updates the existing
manager identity, so there is no evidence for rewriting the registry position
or accepting a different identity.

The retained terminal generation snapshot reports both original city domains
complete, zero failed city domains and zero city generation tickets. A late
unloaded destination after the failed request's provider ticket expires does
not establish a generation deadlock. No generation owner or budget changes are
part of this correction.

## Correction and safeguards

[Alpha1Waystones](../../addon/src/main/java/com/huntersandgates/integration/waystones/Alpha1Waystones.java)
now returns a pending supported preparation future after FULL completion. It
validates only at `ServerTickEvent.Post` when the native server tick count is
strictly greater than the enqueue tick. A warm valid request incurs the same
single-tick boundary; a stopped server or a rolled-back clock refuses.

The temporary queue has a hard limit of 256 entries and one entry per original
`ServerPlayer` identity. It rejects a stale actor/current-player-list binding
before enqueueing, retains the exact original world, player and stone IDs, and
rechecks those identities and every existing `reason(context,true)` guard after
the wait. Logout and both normal stopping and final stopped events complete
pending work with a refusal. An unexpected validation exception remains an
exceptional provider future, preserving the native failure-reporting path.

The queue has no saved data and creates no owner, registry, teleport, chunk
request, chunk ticket, balance or payment. It never calls `onLoad`, initializes
a Waystone, changes an activation or substitutes an arrival coordinate. The
provider retains its existing FULL futures, tickets, destination selection and
requirement consumption. The final `Entity.Pre` guard remains unchanged,
including direct/forced travel, exact player identity, native Gate/trial/combat
state, permissions, physical pair and safe-landing checks.

## Verification still required on the integrated source

This correction adds two cases to the original 68, preserving all 68
original entries and adding:

- `nativeColdDestinationWaitsForOriginalBlockEntityInitializationBeforeConsumption`:
  save both actual target block entities, reconstruct them with native
  `BlockEntity.loadStatic`/`Level.setBlockEntity`, assert that their native API
  identities are not initialized yet, and call the real asynchronous travel
  API. Before a later tick, require no completed teleport or consumption. Let
  the real server initialize both halves, then require one native requirement
  consumption, the original player at the original destination, unchanged XP,
  the original two UUIDs and retained activation.
- `nativeColdDestinationRemovalStillRefusesBeforeRequirementsConsume`: use the
  same uninitialized native reload, start the real preparation, and remove the
  upper target block during the wait. Require terminal refusal, no movement and
  zero consumption. The wait grants no exception for a damaged destination.

The existing late-trial and departed-source cases remain required. Direct
Java 21 compilation of the changed adapter, holder and runner, eight strict
reader tests, and inventory consistency checks passed during preparation.
These checks are not execution of the new native cases. The complete integrated
native inventory and a new exact-source rendered save/reopen journey must pass
before this failure can be considered resolved. The original failed run stays
failed, and no release approval is implied.
