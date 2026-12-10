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
returns a pending supported preparation future after FULL completion. It
validates only at `ServerTickEvent.Post` when the native server tick count is
strictly greater than the enqueue tick. A warm valid request incurs the same
single-tick boundary. A stopped server, disabled Alpha profile or rolled-back
clock refuses rather than completing a stale request.

The temporary queue has a hard limit of 256 entries and one entry per original
`ServerPlayer` identity. It rejects a stopped server or stale actor/current
player-list binding before enqueueing, retains the exact original world,
player and stone IDs, and rechecks those identities and every existing
`reason(context,true)` guard after the wait. Native requirement consumption
occurs only after that complete revalidation. The final `Entity.Pre` guard
remains unchanged.

Completed work leaves the queue before its future completes. Logout, normal
stopping and final stopped events remove only their owning player/server and
complete pending work with refusal. A second request cannot displace a pending
request. Unexpected validation failures remain exceptional provider futures.
The queue has no saved data and creates no owner, registry, teleport, chunk
request, chunk ticket, balance or payment. It never invokes `onLoad`, initializes
a Waystone, changes an activation, reads private UUID fields, rewrites native
coordinates or substitutes an arrival.

### Reconciliation of the concurrent candidates

The production adapter is restored byte-for-byte from
`35fe6da9ae51bfe92ca1c3fee2e1bd4c6ed9b007`. The competing
`49eb9fc7ef7081d512b29d633623981a327601b6` revision introduced a warm-path
shortcut and a conditional `LevelTickEvent.Post` wait but removed the explicit
running/stopped-server checks, post-wait Alpha profile check, 256-entry budget
and strict later-tick refusal. Those removals are not required to solve the
observed FULL-to-onLoad gap, so this reconciliation retains the earlier
production safeguards.

The useful fixture improvements from `49eb9fc7` remain: the original provider
FULL future must finish before the controlled native deserialization, and
current authority is challenged during the resulting real pending interval.
Two new assertions from that revision are omitted: merely rotating a still
valid stone, or reconstructing its original block entities with their unchanged
native UUIDs, does not establish a changed owner or unsafe arrival. The native
registry, both physical UUIDs, original site and current travel guards remain
authoritative; Java object identity and an otherwise valid facing property do
not become additional travel owners. All assertions from the earlier native
cases remain covered, including damaged physical-half refusal.

## Native regression coverage

The complete native inventory now contains 74 cases: all 68 prior entries,
the two versioned cold-load cases introduced in `3366f85cb` below, and four
[Alpha service and transport-policy components](transport-policy-native-coverage.md).

- `nativeColdDestinationWaitsForOriginalBlockEntityInitializationBeforeConsumption`
  restores both real block entities through the native codecs and queues their
  original load callbacks. It requires pending travel with no movement or
  consumption, then later actual arrival, one native requirement consumption,
  unchanged XP, unchanged UUIDs and retained activation.
- `nativeColdDestinationRemovalStillRefusesBeforeRequirementsConsume` starts
  the same native cold request and removes its upper physical block. It
  requires terminal refusal, no movement and zero consumption.

The original successful travel case is also stronger: a declared HIGH-priority
fixture preparation task restores the original target block entities
immediately after the provider's actual FULL futures and before the adapter's
preparation task. This makes the precise uninitialized-view window unavoidable
regardless of how quickly the fixture terrain was already loaded. It verifies
both original serialized UUIDs and invalid pre-onLoad native views; it never
manually calls `onLoad`. The actual level performs those callbacks. The case
then requires the original player's movement, one native requirement
consumption, unchanged XP/Hunter progression/mana, retained activations and the
original native anchor.

The existing late-trial and departed-source methods now exercise that same
cold wait. The latter retains its source-movement assertion and also tests
changed source UUID, target UUID, target site, a distinct same-profile actor
object, and removed actor. Mutations occur while the actual provider future
is pending. Site mutation occurs after native onLoad, before the later
`ServerTickEvent.Post` guard, because native
onLoad may legitimately restore its own recorded coordinate. Refusals must
preserve original position apart from declared source movement, XP,
discoveries and zero requirement consumption. Mutation errors are reported
through the GameTest sequence rather than thrown into the level event loop.

These are declared component fixtures. The versioned inventory and runner
remain unchanged at 74 named cases; the reconciliation does not remove a case
or reuse another source's native result. Direct Java 21 compilation of the
reconciled adapter and holder, together with the current unchanged `TestHunters`
source, passed against 97 retained runtime/classpath entries. The production
file is byte-identical to `35fe6da9`; the two Waystones holders retain all 13
named methods, and the complete inventory is unchanged at 74.

No native server or client was launched for this reconciliation. Its combined
fixtures remain unexecuted until a fresh native run. Compilation does not
establish a native pass, a natural survival journey or human visual acceptance.
The final integrated source still requires its own native and rendered
qualification. Original failed receipts remain failed and do not qualify a
newer source or a release.
