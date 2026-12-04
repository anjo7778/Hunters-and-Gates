# Phase 4 candidate e5c9575 — native and generation evidence review

This review preserves the original results for candidate
`e5c9575f2b0721eecfd25c4be5f287c915ee7b50`, tree
`70299c7f4c18653f1e0d38f1f034348f7f173d42`. It is a partial acceptance record:
the modern native lane failed, and the separately corrected fixture must still
pass the final combined-source hosted gates. This record does not accept the
normal passenger journey, publish an addon or activate a pack.

The [machine-readable record](evidence/phase4-native-generation-e5c9575/record.json)
contains exact artifact identities, independently checked hashes, original ZIPs,
compressed authenticated logs and the retained verifier outputs. The original
push native archive and correction records remain in the
[optional-runtime fixture investigation](PHASE4_ROAD_DIAGNOSTIC_OPTIONAL_FIXTURE.md).

## Source identity and core tests

[Push run 46929313473](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46929313473)
tests e5c9575. The actual checkout for
[PR run 46932755847](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46932755847)
is `060c622b7a264152aaa4f91997c744b046b3a0f9`, whose authenticated Git tree
exactly matches e5c9575. Its parents are the main baseline `0ee7d04` and
e5c9575. The PR's later advertised merge-ref identity does not replace this
original tested checkout.

The original push core build archive independently confirms **385 Java tests,
486 ordinary native tests and 310 ordinary tests without Hunter Society**, all
with zero failures, errors or skips. Its authenticated log also records
**320 Python tests and 45 licensed asset records**. This core runtime excludes
the city and transport profiles; it cannot substitute for modern native tests.
Every archived core entry matches its retained extraction byte-for-byte.

## The native failure and its narrow correction

Both original push and PR native lanes report the same result:

| Runtime | Selected tests | Failures | Errors / skips |
|---|---:|---:|---:|
| Full city and transport profile | 574 | 0 | 0 / 0 |
| Same profile without Hunter Society | 384 | 1 | 0 / 0 |

The sole failure is
`actualRoadDiagnosticRetainsLoadedObstacleWithoutLoadingAbsentTargetChunk`.
Its reflection lookup resolves the unrelated optional
`SocietyHunterProfile` signature before it invokes the diagnostic sampler.
The failed lanes also pass the city-only 71-holder isolation step, but skip
the subsequent full-profile restoration after the failed absence run. Neither
original native lane is accepted.

Commit `24e77a9ee055532c4b1b48898890b272454b14f0` changes only the native test's
lookup to `MethodHandles.privateLookupIn(...).findStatic(...)` for the exact
existing sampler signature. It preserves all diagnostic assertions, the
200-tick deadline, three partial reads, geometry, native chunk ownership and
cleanup. The test remains included in the absence runtime. Production
`RoadTrafficServer.java` is byte-identical before and after the correction.

The corrected fixture bytes exactly match the previously executed local
source `ba68e80faf60a9fb4368423a8d71a97c004ad582`: **384 complete absence tests
pass**, and a separately filtered full-profile run passes **one selected native
fixture**. Corrected city-only and restored full-profile isolation checks also
pass. The one-test run is not a second complete 574-test pass. All 19 retained
correction artifact hashes and applicable uncompressed hashes were rechecked.

## Independent modern generation

Both original modern order archives were checked against GitHub's artifact
digest and size, compared byte-for-byte with every extracted file, and rerun
through the unchanged source's strict
`tools/compare_modern_generation_order.py`. The verifier decodes both original
creation PNGs per seed and requires separate fresh worlds, opposite cold FULL
request order, matching physical plans, complete full-height block coverage,
normal shutdown and released generation ownership.

| Seed | Compared full-height chunks | Blocks scanned per world | Differences | Slowest FULL request, forward / reverse |
|---|---:|---:|---:|---:|
| 24 | 225 | 22,118,400 | 0 | 115.393 s / 96.034 s |
| 29 | 238 | 23,396,352 | 0 | 80.490 s / 63.469 s |

These are two-country, 1,024-block-country fixtures with one regional site per
country. They establish the stated deterministic construction samples and
retain their actual cold-generation costs. They are not evidence that a
maximum-size 288-city world was constructed or that all generation is instant.

## Remaining acceptance

The corrected fixture must be included in the combined candidate. All required
canonical source and PR gates, including the full normal passenger chain and
native optional-runtime transitions, must pass for that combined source.
Original failures remain preserved. Publication still requires the gated
release branch, verification of the actual public JAR and checksum, then a
separate schema-3 activation review with actual installed-pack server and
Windows delivery checks.
