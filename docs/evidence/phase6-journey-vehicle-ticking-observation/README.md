# Journey vehicle-ticking passive witness

## Status and purpose

The source is frozen against `286959d27d47b25adcb912190cd5af2ab163de9c`. It adds passive evidence for the original Journey episode that failed the ordinary **border_taxi 256 m step deadline**. The original episode remains failed. No native cause, source correction efficacy, or full qualification is claimed.

The preceding evidence distinguished a currently held passenger vehicle from the fresh UUID lookup used by RoadTrafficServer, but did not compare their references or observe the vehicle's own ticking lifecycle and eligibility. The previous movement witness's 200 normal movement returns and zero scoped downstream position requests retain their original narrow meaning. This extension does not reinterpret those counters as absence of vehicle work.

## Exact changes

Seven clientTest files form the source map. Three existing files change: the movement helper receives three lifecycle/report bridges, the road fixture receives three passive bridges, and the existing opt-in mixin configuration registers three new mixins. Four files are new: a vehicle witness and native tick, native lifecycle, and first-party lookup mixins. All production, gameTest, WorldSmoke, plugin, TOML and canonical workflow bytes remain outside the source delta.

The road fixture supplies the body already checked by its original boarding assertions and the current body already read inside observe(). It passes the existing ticket, saved vehicle/entity UUIDs and world-clock scalar. No actor, position, input, destination, paid leg, native admission, distance/projection guard, funds, timeout, route, or collection operation changes.

The lookup mixin wraps the **first original getEntity(UUID) call** in RoadTrafficServer.diagnostics: the saved vehicle registration. It forwards that call once and compares its actual result against the boarded body and the latest fixture-held body. The second original lookup concerns a blocking vehicle and remains untouched. An unequal object with the same UUID is recorded, then discarded from observer storage; it is not substituted for a fixture actor or adopted by UUID.

## Owner and native call scope

An original ServerLevel.tick(BooleanSupplier) wrapper establishes world/thread ownership and forwards the unchanged callback once. Nested world ticks mask and restore ownership in finally. An unscoped top-level unrelated, wrong-thread or closed-watch call allocates no mask. At the existing entityManager.tick call, the observer records that original receiver and binds it to the actual owner.

The lifecycle hooks wrap the manager's source-proven startTicking(EntityAccess) and stopTicking(EntityAccess) methods. The counters named native_ticking_start and native_ticking_end mean **manager-method wrapper entry, normal return, or abrupt unwind**. The retained source bodies each contain the original callback call. The separate LevelCallback generic declaration was unavailable, so no interface invocation descriptor was guessed. These counters are not direct callback acknowledgements under arbitrary later transformations.

Per-entity eligibility is inside a native lambda. The installed library versions announced in the preserved original log are Fabric Mixin 0.16.4+mixin.0.8.7 and MixinExtras 0.5.5. Immutable release-source inspection establishes the descriptor-pattern selector and immutable argument-only capture APIs. The selector requires the actual declared TickRateManager and ProfilerFiller capture types, in any order, exactly one non-array Entity argument and void return. It does not guess a synthetic method name or local slot. Static handlers avoid assuming lambda staticness.

The selector excludes both isPositionEntityTicking(BlockPos) and the separate two-Entity tickPassenger method. The subject isRemoved target has three aggregate instruction sites; the carrier's receiver is forwarded but excluded from the subject witness by direct reference comparison. Discard, frozen and range each require exactly one site. All require/allow counts are application gates, not counts of executions per game tick. Actual installed matching remains unproved until the hosted run.

Original tickNonPassenger and the actual Entity.tick invocation have separate observations. Thus entry to the former is not automatically equated with an actual Entity.tick call; the retained source contains the ordinary cancellable pre-event between them.

## Identity, counters and retention

The new subject retains at most the boarded Entity, the latest originally verified held Entity and the actual owning entity-manager receiver: three additional native references alongside the existing held phase actor/world/thread context. Only the current or last road subject is retained. Previous subjects are counted as not retained, and close clears all native references.

Per-site totals aggregate observations for the boarded reference and successive verified held references in that subject. held_reference_changes records these transitions. Retained rows carry entry-time identity hashes and direct same-reference relations. Counts are not silently reinterpreted as belonging only to the final held object; identity hashes are diagnostic values rather than globally unique identities.

Nine fixed site counters distinguish wrapper entry, observed normal return, abrupt unwind, true/false result and null/non-null lookup result. A non-invoked predicate has no false return. Scope loss, missing initial ownership, pre-arm history, late calls, active-cap refusal and omitted history remain explicit coverage limits. A normal lifecycle-method return is not a query of later ticking membership.

At most two new calls are active. Completion retention uses the same first-one, latest-two and longest-two shape as the existing movement witness. The original movement counters and retention are unchanged. The extension adds no entity/chunk query, native predicate evaluation, future polling/callback, join, task, wait, drain, ticket, preload, clock mutation or gameplay write.

## Complete serialization assessment

The vehicle section is inserted into the parent map **before the existing complete Gson serialization check**. The original hard bounds remain 65,536 UTF-8 bytes and 2,048 lines, with the unchanged explicit payload_bound refusal and observer_snapshot_error behavior.

The reproducible serialization-only projection includes the entire parent document: two active movements, two active requests, five distinct retained requests, three holder rows per request, plus the complete vehicle section with nine sites, two active calls, five retained calls and one subject. It uses conservative numeric widths and fully populated nullable alternatives, without running Java, Gson, native code, a decoder or an acceptance fixture.

The saturated ASCII-width projection is **54,375 bytes and 1,325 lines**. A deliberately escape-expanded profile is **70,055 bytes and 1,325 lines**, exceeding the byte cap. That second case would be refused by the existing actual bound; the cap is not increased. These profiles are capacity assessments, not fabricated native records or promises of universal retention.

## Verification and review boundaries

The final static checker passes 2,501 source/hash/reconstruction checks. All eleven indexed spans and eleven unified hunks reconstruct complete files in both directions. Of 74 original method declarations, 69 remain directly byte-identical; five differ only by the declared passive bridges. All eleven forwarding handlers retain one original operation, its receiver/arguments, return and exception path.

Two narrow review corrections are preserved independently: lifecycle hooks moved from an unproven interface descriptor to the manager's proven own methods, and the owner-scope helper stopped allocating for unscoped ineligible top-level ticks. Earlier manifests remain superseded evidence, not runnable alternatives.

The full original Journey wrapper is 58f4434726ae98f714bb6f289074399b48f154d2. Its **complete 2,038-byte jobs suffix** includes the unchanged existing opt-in and all nine original steps. Only name, push branch and concurrency metadata change. Its independent wrapper peer is d1688e948f25548aba84debb3b0e7e5d20063677.

Native source provenance distinguishes individually historical-hash-matched ServerLevel and entity-manager members from a recovered whole historical archive, which is not claimed. Library release source is not a fresh extraction of installed JARs. Successful compilation, mapping, descriptor application, actual native observations and qualification remain hosted gates. Root owns the concrete tree, reference, launch and every original endpoint.
