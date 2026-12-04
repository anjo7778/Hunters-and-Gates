# Actual NPC core-collection observation — proposed diagnostic only

This is an unapplied, test-only observation patch against diagnostic commit `3c3cc526987928f91d5f0ee443d50fdf4e868ad8`. It preserves the existing real actors, native collection functions, ownership predicates, movement, negative controls, native clocks, 4,000-tick post-discovery bound, and all later custody assertions. It does not repair or qualify the unexplained pickup failure.

## Original measured failure

The exact 3c3c Windows run `47282504658`, job `144871241073`, artifact `15817281159` passed the initial-boss guard and later failed the original stage-5, phase-0 custody deadline. The original terminal record contains 3,999 missing-core-lot returns, zero portal-query or movement waits, and `core_pickup_tick=0`. Between the first and last cache, home ticks advanced from 2,064 to 6,062 and the original helper's tick count advanced from 1,999 to 5,997. The helper therefore continued ticking. Cached body/drop coordinates were sampled after the fixture's existing target clear and body-to-drop positioning; they do not establish the earlier native collection callback's target, reach, line of sight, pickup delay, or custody-state identity.

The original log also records continuing nearby combat after boss death, but does not identify the selected finder's target at a collection callback. No particular pickup-refusal cause is established. The earlier 2be/6ffd initial-boss identity failure remains separate and unexplained.

The complete original bundle is preserved by handoff `7333d47e75647d21f20fc6eae98e78fdb4b38359`, mapping `06370735123df833586ecf6a5974213c74887941`. Its original phase-0 JSON is blob `07297d80c048edda2637533e6faf1d99bf86f557`; the complete original unsanitized job log is `07004b9943dbbe9a8442692300f4d6a9711ef529`. These originals are not duplicated here.

## What the proposed observer measures

Five fixture lines arm the observer only after the existing negative controls restore the original party authority, report at the existing phase-0 failure boundary or first observed fixture core lot, and release the observer during teardown. Removing those exact lines restores fixture blob `6eee99cf19975263c312f864a4fc42140fe37fc0` byte for byte. A `fixture_core_lot_present` diagnostic is emitted before the existing custody assertion and is not itself a successful custody receipt.

Two development-only mixins wrap the original native calls exactly once with unchanged arguments, returned values and exceptions. They observe the actual tick/collection eligibility, ledger result, profile/identity return, party/session returns, filtered native item query, target/alive result, distance, line of sight, pickup delay, and native collection return. The original authority functions are never invoked a second time for diagnostics. Existing entity lookup results are compared by reference with the watched original body/drop. The actual commerce object returned to the native function is compared with the fixture's cached object; explicitly labeled pure map reads retain before/after original-lot presence without calling the service getter again.

The observer only captures the exact watched original helper on its original thread. A same-UUID different-body tick increments a separate discontinuity counter and is not followed as a replacement actor. Calls concerning other item objects do not become authoritative observations of the watched original drop.

The new mixin configuration requires the actual `hunter_society` mod and its plugin additionally requires the existing `huntersgates.npcAegisAcquisition` JVM property. The unchanged native NPC run already supplies that property before startup. God, ordinary full-suite, and Society-absence runs do not apply these mixins. The observer has no dependency on an excluded GameTest holder and changes no build source-exclusion rule.

## Bounds and interpretation

At most the first 256 exact-body native tick invocations are captured. The first and last captured records are retained; later invocations are counted only. Aggregate actual `collectCore` return/true counts preserve an intermediate native success even when later tick contents differ. `native_tick_returned_normally=false` distinguishes a native exception from a normal return. Repeated fields retain the last actual return at that call site; an absent field means it was not observed, not that its predicate was false.

Body/drop poses are reads at native tick entry. Native call results are recorded when those calls return. Post-call lot fields are pure map reads after the original function. These are ordered observations, not an atomic whole-world snapshot.

There is one bounded `HG_NPC_CORE_COLLECTION` JSON report per watch. It is limited to 8,192 UTF-8 bytes and 512 characters per line, fitting the unchanged 2-MiB/1,024-character scrubbed-log collector. Oversized or failed serialization emits an explicit unavailable marker. The existing separate phase-0 report remains unchanged. No diagnostic is an acceptance waiver. Observer work adds bounded overhead, so a future observation run cannot retroactively establish the cause of a previous unobserved failure.

## Static verification and limits

The seven source files are listed with full Git/SHA256 identities in `source-manifest.json`. All are below `addon/src/gameTest/`; no production, build, workflow, verifier, version or pin file is modified. The fixture and test-mod manifest reverse exactly to 3c3c.

`production-source-binding.json` independently binds the affected production source and build rules byte for byte across actual compiled merge `cb7bf5cd543d3da0e149a0a61858338d87b807ba`, PR206 head `2be1a446c9cba652d411e6a87cf6c07633cb7bcd`, and diagnostic base 3c3c. The actual addon build artifact `15814447059` supplies the retained original class bytes. Its ZIP and JAR hashes, original release metadata and class hashes are recorded in `compiled-artifact-receipt.json`. This is a CI build artifact, not a published release.

The reproducible Python class-file reader verifies all 15 operation-wrapper targets, their declared minimum call counts, and five wrapped method descriptors against those exact compiled class bytes without loading or executing Java. `injection-target-review.json` contains the exact call offsets. This proves static target presence, not successful Mixin application or Java compilation. No local JVM, Gradle, Minecraft or javap was run.

Independent final source reviews are `9357972e9a2f9451f40fcc181943036d6efe2a11` (client peer) and `2285cc8ec2e7efec2c0c15b59bd440e280285b07` (CI peer). Hosted compilation and the unchanged complete Windows job remain necessary before interpreting any new native observation. The root agent owns integration, exact-source workflow launch and all refs.
