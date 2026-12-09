# Current functional-building CI audit — 2026-12-09

[PR #326](https://github.com/anjo7778/Hunters-and-Gates/pull/326), source `87f78ac512ac81edf79f664da4c58b2450a2c140`, PR run [48232262167](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48232262167). The merge checkout has identical file content. This audit reads original artifact bytes and GitHub job metadata; it starts no new tests. Full job-log access failed with `Transport closed`, so unavailable exception causes are not invented.

All three downloaded artifact ZIP byte counts and SHA-256 digests match GitHub. Each failed test-holder file is unchanged from gameplay base `63f0eea8932fe1deea49540da3be3ca94ce022a8`. Shared lifecycle changes are still subject to regression review.

| Cohort | UTC start → completion | Native cases | Failures | New functional/residence/template cases |
| --- | --- | ---: | ---: | --- |
| [native-modern](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48232262167/job/148058902524) | 2026-12-09T06:09:05Z → 2026-12-09T06:28:50Z | 1285 | 6 | 16 passed, none rejected |
| [rendered-cities](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48232262167/job/148058902499) | 2026-12-09T05:52:20Z → 2026-12-09T06:14:19Z | 1210 | 5 | 16 passed, none rejected |
| [build](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48232262167/job/148058902410) | 2026-12-09T05:50:00Z → 2026-12-09T06:11:58Z | 1169 | 4 | 16 passed, none rejected |

The exact cases, original XML messages, artifact/XML digests and source links are in [current-ci-audit.json](current-ci-audit.json). The 16-case statement covers the five named functional/residence/template holders; it is not a full-suite pass or natural-generation proof.

## Concrete failure groups

- **Citylife construction and locomotion:** full SHOP exhausted its unchanged 23,999-tick window at cursor 0 and zero pickups; the last retained worker sample is WORKING at the legacy supplier, horizontally colliding on an unfinished door path. HOUSE timed out before commissioning at cursor 38 in build, 129 in city-only and 55 with transport. Legacy v5/v4 policies and a WORKING engineer exclude new v6 bedroom geometry as the direct failed stage; broader lifecycle interactions remain unproved.
- **Lectern prerequisite fixtures:** AIRBORNE, WORK and OBSTRUCTED failures remain in PATH with `nativeEndpointCompleted=false`. The fixture tags the body as a city civilian only after FINISH, which was not reached. Direct residence steering is excluded for this pre-descent body. The intended negative guard assertions were not exercised, so the results do not demonstrate invalid descent admission.
- **Custody fixture overlap:** the asynchronous 21-tick construction fixture shares `huntersgates_city_development_custody` with synchronous custody fixtures. Their common fixture swaps singleton Society/Infrastructure owners and discards bodies by deterministic civilian IDs during cleanup. The actual delayed failure has all 15 chunks ready but the engineer removed; another case reports only InvocationTargetException. This is a concrete source-level interference mechanism to investigate, not a proved nested exception cause.
- **Municipal readiness and movement:** bucket-death setup reached only five of ten I/O sections and one ticking section before its original bound; fire dispatch also failed ticking-section readiness. The paid bucket return observed 4.00373941173301 blocks of movement and failed its original bound. XML alone cannot distinguish a dismount issue from relocation or observation timing.
- **Raised worker return:** the original diagnostic records native descent, four real items collected and one paid step, but the final body is airborne. Its grounded-attendance conjunction failed. Real partial progress does not qualify the case.

## Separate acquisition reader mismatch

The original NPC native case has one passing XML case and a pass receipt. Its actual profile is `pack-no-cities-no-transport-society-legacy-city-provider-no-tacz`. The shared reader accepts only `pack-(cities|no-cities)-(transport|no-transport)-society-no-tacz`. That predicate necessarily rejects the actual profile; all recorded source hashes match the current feature head. This is established by the original manifest and source, while the exact CI traceback remains unavailable. Later reader clauses were not rerun, and the failed job remains failed.

Sources: [shared profile reader](https://github.com/anjo7778/Hunters-and-Gates/blob/87f78ac512ac81edf79f664da4c58b2450a2c140/tools/verify_god_acquisition.py), [NPC reader](https://github.com/anjo7778/Hunters-and-Gates/blob/87f78ac512ac81edf79f664da4c58b2450a2c140/tools/verify_npc_aegis_acquisition.py), [original build artifact](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48232262167/artifacts/16254593895).

The God native stage was skipped after the primary native failure; its always-running reader failed afterward. This is not evidence of a newly executed God gameplay failure. Acquisition evidence remains under its shared integration owner.

## Completion boundary

Natural generated construction/registration and genuine fresh-world/reopen acceptance remain required. Preserve the current failed cohorts and original clocks. Route inherited citylife construction, municipal readiness/movement and acquisition-reader findings to their existing owners; coordinate any change to shared lifecycle code. The successful PR rendered journey and residence restart have separate evidence and cannot close these failures.
