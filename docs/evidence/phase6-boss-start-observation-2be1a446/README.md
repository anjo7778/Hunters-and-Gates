# Failure-only native boss-start observation

This is an unlaunched diagnostic-source preparation against PR206 head `2be1a446c9cba652d411e6a87cf6c07633cb7bcd`, tree `3433c7a1faa079f1da73576db6866569741b94b0`. It is not a gameplay correction, a diagnosis of the failed constituent, or a native acceptance result. The canonical PR was left unchanged during preparation.

## Original failure and its limit

The original Windows preflight run `47274969158`, job `144846949361`, artifact `15813087429` failed the dedicated NPC acquisition at the shared God fixture's stage 3 untouched-boss assertion. The original XML case time is 8.509 seconds; 9.651 seconds is the separate GameTest server completion summary. The original log and exact fixture are bound in [the independent failure review](original-failure-review.json).

The preceding guards establish one tracked native body, an actual loaded LivingEntity lookup, and the authored boss type. The failed assertion conjoins original observed-object membership, runtime-spawn provenance, matching instance/encounter/marker, original-lair containment, alive status, and full health. No individual result was retained. The last progress message was earlier stage 2: its `boss=none` is the unassigned fixture field, not proof that no native boss existed. Likewise its zero fixture damage counters cannot prove full health, because their listeners match that not-yet-assigned field. Combat, phase 0 return lookup and custody had not been reached. No production or movement change is supported by these original facts.

## Exact proposed observation

[The patch](candidate.patch) changes only `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGodAcquisitionGameTests.java`. [The manifest](source-manifest.json) binds original blob `f49ce3525056753e2a7e252d0f39e367c33b96ee`, candidate `d87a6316bc13fa3388b6689a36afbfa8dc32a1d8`, and patch `f37f2f77e711a4bd0573e15fa5394b931fd29c34`.

The exact original eight-part short-circuit expression is evaluated once into a boolean. Only a false result invokes the observer. The original assertion and literal message then execute in a `finally` block, so a reporting or serialization problem cannot replace the original refusal. The successful path performs no new scalar snapshot reads or reporting before the original health-baseline capture.

The bounded snapshot contains the eight conjuncts recomputed from the failure snapshot, exact held body UUID/position/block/health/max/alive/removal state, expected and observed native provenance, original room bounds and marker position, observed-original set size, and the existing cached game time/stage tick. It is explicitly post-predicate data, not a claim that every operand was evaluated by the earlier short-circuit expression. Nonfinite float health is represented as an explicit string rather than silently omitted.

All reads use the already-held boss/tag/instance/encounter/marker/lair references. There is no additional entity, world, chunk, authority or clock lookup; no tick, wait, replay, collection, recovery, mutation, movement or metadata change. The existing original activation/combat/custody/test/wall-clock limits remain intact. No stateful success marker, receipt or acceptance relaxation is added.

## Retention and verification scope

One pretty-printed `HG_GOD_NATIVE_SPAWN_GUARD` record is limited to 8,192 characters total and 512 characters per line. An explicit unavailable marker is emitted if bounded formatting cannot succeed. These limits fit the existing unmodified scrubbed-log collector's 2 MiB tail and 1,024-character line limit. Native/Java compilation and an actual original-profile diagnostic run remain pending; no local JVM, Gradle, Minecraft or javap was used.

Read-only text comparison confirms the original conjunction and assertion message are exact, and the patch has no whitespace-check output. Independent peer review covers the exact final source/patch bytes and their reconstruction to the original fixture. No workflow, verifier, production, dependency, pin, index or ref is changed by this preparation.
