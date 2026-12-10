# Regional public leather: physical freight component

This increment adds one isolated native GameTest:

    NativeSocietyRegionalFreightJourneyGameTests.originalPublicLeatherTravelsBetweenCitiesInTheSameNativeVan

**Corrected native qualification passed on 2026-12-08:** the fresh run at
dd0ef164f3dae32826eb29859b789804ada9e88d produced exactly one matching native XML
testcase, without a failure, error or skipped entry, and exited normally. The
original van physically displaced 282.14792283414374 blocks on its 288-block
booked route, delivered three original leather and settled the original fare.

There were two native attempts. The first logged successful physical assertions
and exited 0, but produced zero XML testcases because its completion bypassed
the normal GameTest reporting lifecycle. It is retained as **unqualified
physical-log evidence**. Only the corrected second attempt supplies the native
report qualification. The existing 51-case recovery inventory and its endpoint
tests are unchanged; this additional component is not a full integration run.

## Exact source attribution and outcomes

| Gate or attempt | Executed source | Linked holders | Process result | Qualification |
| --- | --- | ---: | --- | --- |
| Without transport | d6cdcb5e9f1ca02c9395f6b003c99b26d81baf85 | 274 | Exit 0; 30.916 s; no timeout | Compilation and isolated linking only |
| Without Society | d6cdcb5e9f1ca02c9395f6b003c99b26d81baf85 | 186 | Exit 0; 19.011 s; no timeout | Compilation and isolated linking only |
| Native attempt 1 | d6cdcb5e9f1ca02c9395f6b003c99b26d81baf85 | 300 | Exit 0; 64.982 s; no timeout | Physical witnesses present; zero XML testcases; not accepted as native report qualification |
| Native attempt 2 | dd0ef164f3dae32826eb29859b789804ada9e88d | 300 | Exit 0; 51.461 s; no timeout | Exactly one matching testcase, no failure/error/skip, normal save and shutdown |

All four command receipts record committed, clean source at launch. Attempt 2
ran from 13:11:19.736 to 13:12:11.197 America/Toronto (18:11:19.736 to
18:12:11.197 UTC). Its XML names
originalpublicleathertravelsbetweencitiesinthesamenativevan in class
huntersgates:empty and records 4.886 seconds for that testcase. The framework
completion line records 5.562 seconds for the one-case test batch. These are
different measurements from the 51.461-second bounded process duration.

The only source change between the attempts is the holder's success/failure
scheduling: 5 inserted lines and 2 removed lines, including a comment. No
production code, native movement/custody assertion, old test, profile definition
or timeout changed. The holder is excluded from both optional profiles, and
their selected inputs were unchanged by this correction; their gates were not
rerun and remain attributed to d6cdcb5.

Publication used verified identical Git trees with different commit metadata:

| Executed local commit | Published commit object | Identical source tree |
| --- | --- | --- |
| d6cdcb5e9f1ca02c9395f6b003c99b26d81baf85 | e8cee00dbd0ae702bf743b5cf172599a4a19334b | ee6834f06b50f898d9b297876305f0ab0c3cace8 |
| dd0ef164f3dae32826eb29859b789804ada9e88d | d9d1d76ba19240c6d8c95d6af6ed9fa63ded4371 | 37ec4463085036dfd71459d953f96f9e3506a417 |

The subsequent evidence commit changes documentation only. The executed source
tree remains the qualification target.

## Corrected native observations

The ordered BOOKED, MATERIALIZED, NATIVE_ARRIVAL and PASSED witnesses preserve
these original identities:

| Identity | Value |
| --- | --- |
| Delivered parcel | 7f6451da-c59f-418a-b52d-d5cf4fd372c9 |
| Original public ticket | 4a1a03dd-7e8b-4132-a3ea-43349dd5fcf5 |
| Original public vehicle registration | d3488344-0e28-35ab-b990-34de587fe0be |
| Original native van body | 0e14f12d-d37e-336d-a281-c70b0dcd7347 |
| Separately cancelled control parcel | e4f751a8-9678-4462-b4fb-1c1429166ef4 |
| Original route | road/31fbcce8-164b-33ed-b32a-3460ff9941cb |
| Source / destination | f/0/0/government/0 / f/0/1/government/0 |

| Physical or custody observation | Recorded value |
| --- | ---: |
| Loaded and entity-ticking fixture chunks at admission | 85 / 85 |
| Native readiness preparation ticks | 31 |
| Booking / materialization game tick | 100 / 100 |
| First native generation / elapsed travel | 1 / 0 |
| Actual arrival game tick | 651 |
| Original native movement frames | 551 |
| Booked route distance | 288 blocks |
| Accumulated actual movement | 282.32322174015 blocks |
| Actual start-to-finish displacement | 282.14792283414374 blocks |
| Largest observed per-frame movement | 0.5508085489276704 blocks |
| Projected road progress at arrival | 282.14532602159306 blocks |
| Speed at arrival | 0 |
| Further real ticks checking replay | 40 |
| Total observed movement/replay interval | 591 game ticks |
| Final source / receiving leather | 2 / 3 |
| Original fare / cancelled refunds / earned fares | 1 / 1 / 1 |
| Treasury before / after | 980192 / 980192 |
| Business cash change | 0 |
| External inflow / outflow changes | 2 / 2 |

The van stopped approximately 5.8547 blocks before the surveyed endpoint, as
required by the unchanged native braking/parking condition. It did not traverse
288 physical blocks. Both actual distance measures exceed the 256-block
assertion. Its original native driver, frame, generation and custody chain
remained under continuous observation. The conserved five leather consist of
two left in the original source and three delivered into the original receiver.

Both raw native logs include normal all-dimensions save/shutdown and Gradle
success. The second run additionally records the required XML testcase.
Inventory-component and metadata preservation are assertions of the committed,
executed case; the package does not contain an exported barrel NBT snapshot or
claim that those inventories were independently reopened from disk.

## First-attempt reporting defect and correction

Attempt 1 called helper.succeed directly from LevelTickEvent.Post. In the pinned
Minecraft/NeoForge implementation, GameTestInfo.tick enters only while the case
is not done, runs tickInternal, then notifies pass/fail listeners if that
invocation completed the case. Direct earlier event completion set done before
the ordinary GameTest tick, bypassing ReportGameListener and the native JUnit
reporter's testcase append. The server's separate done/error tracker still
printed that its one required test passed.

This is why an exit-0 process and a PASSED witness did not suffice. The original
146-byte empty XML is preserved without repair. No testcase or successful
report was fabricated.

Commit dd0ef164f3dae32826eb29859b789804ada9e88d retains all physical assertions
and cleanup, then schedules success with helper.runAfterDelay(1, helper::succeed).
The failure path likewise schedules its existing failure through the helper.
The queue executes inside the next ordinary GameTestInfo.tick, allowing native
pass/fail notification. This changes neither the world clock nor the 40 replay
ticks. Pinned-source review covered GameTestInfo, GameTestHelper,
GameTestTicker, ReportGameListener and JUnitLikeTestReporter; an independent peer
reviewed the correction before the fresh rerun.

The first stopped world was preserved before the corrected fresh world was
created. Both world-preservation receipts are included. They record the moved
paths and original level.dat/XML hashes; whole worlds are not duplicated into
this compact package.

## Declared inputs and scope

The test admits four original facility records: a government, shop and workshop
in SiteKey(0,0), and a regional government in SiteKey(0,1), under the same
original public country owner. The original regional manufacturing enrollment
selects the receiving government. Relevant original native asset cells,
five source leather, nine receiving planks and nine receiving sugar cane are
explicit fixture inputs. Named unrelated stacks and native metadata must survive.

One straight road is built with the native construction kernel. Its canonical
fingerprint, native columns and chunk completion proofs agree. The original
freight quote selects the 288-block segment between the two government
entrances. Three stationary, non-spectator native players observe the whole road
from supported positions outside the lane. They never board or follow the van.

Facility admission and the road layout are declared component setup. This test
does not certify natural city generation, complete building commissioning,
worker production, crash recovery or durable reopening.

## Original ownership and physical proof

The test calls CityFreight for dispatch. The real transport quote owns its
route, ticket and public fare. Scoped HIGHEST and LOWEST level post-tick
listeners bracket the existing NORMAL-priority native road handler.

On a real native materialization cadence, the HIGHEST listener books the trip.
The existing road handler publishes the original delivery van. LOWEST requires
the exact origin sample, elapsed zero, generation one and native tick count zero.
Subsequent observations require the same body, vehicle registration, native
driver attachment, frame, trip and original parcel contents throughout.

Every later motion is a native entity tick. The test requires continuous
movement, native pavement, fixed observers, at least 256 blocks of accumulated
movement and at least 256 blocks of actual displacement. It never assigns a
vehicle position, elapsed progress, trip status, arrival or world clock.

The immediately preceding physical observation must satisfy the unchanged
native low-speed parking condition. Only then may the ordinary road handler
produce the exact ARRIVED ticket, retire its original body and earn its fare.
The existing CityFreight owner subsequently deposits exactly three leather into
the original regional barrel, preserving every unrelated slot and component.

The native driver authority is CityAutopilotAttachment; this freight mode has
no separately mounted NPC driver. Cargo remains in authenticated native item
escrow linked to the trip rather than being copied into a vehicle inventory.

## Cancellation, accounting and replay

A synchronous predeparture control books and cancels an earlier genuine public
parcel. Temporarily locking the receiving property prevents immediate
redispatch while the original cancelled item returns to its source. The exact
public refund and original native inventory return must occur once.

The actual journey uses a distinct original parcel and ticket. Cancellation by
a stranger and cancellation by the public account both fail after materialization.
The source remains at two leather until actual native delivery adds three at
the receiver.

The original earned fare returns through transport revenue to the same public
treasury. The test checks exact fare debits and credits, refund/revenue custody,
total gold and the treasury-plus-business boundary. Ordinary retail restocking
can transfer existing business cash into the treasury; that internal transfer
does not stand in for the freight credit. No sale or wage is awarded.

Forty further real native ticks repeat ordinary freight processing and require
unchanged inventories, claimed parcels, retired tickets and exact settled
accounts. The original workshop repair remains unfinished.

## Bound, profile and cleanup

The existing native readiness helper admits loaded and entity-ticking fixture
chunks within its unchanged 30-second preparation bound and existing outer
tick backstop. Gameplay then has a separate new 2,400-tick budget. No existing
case timeout or readiness helper changes.

The holder follows the existing NativeSociety source exclusion when Society
is absent. One matching source exclusion also keeps its direct Automobility
imports out of the existing profile without transport.

Cleanup unregisters only its scoped listeners, discards only its original
fixture body and observers, restores changed blocks and original native chunk
proofs, releases only its newly forced chunks, and restores the previous road,
geometry and society service entries. Cleanup attempts every restoration even
when an earlier step fails.

## Retained commands, artifacts and integrity

Each of the four result JSON files retains the complete executed argument list,
working directory, Java environment, profile, source commit/tree, clean-source
receipt, UTC start/end times, elapsed time, timeout flag, exit code and original
uncompressed log hash. The native records also retain their original XML hashes.

All invocations used offline Gradle, no daemon, no parallel work, at most two
workers, a 768 MiB Gradle JVM and a 2 GiB native JVM capped at two active CPUs.
The host runner waits at most 300 seconds before terminating its process group,
then allows 30 seconds before forceful cleanup if necessary. Neither attempt
timed out. That host safeguard is separate from the unchanged 30-second native
readiness gate and new 2,400-tick gameplay bound.

The exact native target and anchored selection were:

    -PgameTestFilter=originalpublicleathertravelsbetweencitiesinthesamenativevan$
    :verifyGameTestRuntimeIsolation :runGameTestServer

The optional gates selected only :verifyGameTestRuntimeIsolation with their
respective absent-runtime property. Full exact commands, paths and environment
values are in the result JSONs; the preserved run_physical_validation.py is the
actual bounded host runner. Its unchanged timber-command.json input is retained
because the runner derives the common flags/environment from that input before
substituting the physical filter. It is not an additional timber qualification
in this package.

Four complete original logs are compressed with gzip level 9, an empty filename
and mtime 0. Decompression was checked byte-for-byte against each original.
Both XML files, four result JSONs, both world-preservation receipts, the root
independent verification record, runner and runner input are copied verbatim.
The evidence manifest includes original log hashes, compressed artifact
hashes/sizes, source blob hashes, exact source trees and the publication mapping.

| Native artifact | SHA-256 of the original bytes |
| --- | --- |
| First native log | e3048572c610a8e208befab54343b5727e6e207c953fbac97d729dd0a22b852a |
| First native XML: zero testcases | 0042b0df6d41478c18d8aca58d7bef3199d620a0044da1054c4c0e188a4c935f |
| Corrected native log | 95e99f88128c4544736648c434e15059ad0251df0717b0760b2804b775d5d912 |
| Corrected native XML: one qualifying testcase | 7518f0bc7cc78fac16c55b1163da71f8572470d1f810d56d20c90111f63b86e0 |

SHA256SUMS covers every packaged file except itself. From this directory:

    sha256sum --check SHA256SUMS

Root and an independent peer checked the raw run, XML, original identity chain,
timing and accounting. Final package review also checks decompressed logs,
copied receipts, file hashes and unchanged source before the documentation-only
commit.
