# Phase 7 native charter catalog: before and after validation

## Result and acceptance boundary

The same two native tests produced **one pass and one intended failure before the correction**, then **two passes after the correction**. In the new regression, both real generated flight directions previously returned the catalog rejection. After the correction, both reached the existing empty-aircraft availability check. The original passenger-isolation test also passed in both runs. [Before run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47213556049) · [After run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47214845260) · [Retained originals and independent reviews](evidence/phase7-native-charter-catalog/README.md)

This result proves the bounded catalog correction and its rejection controls. Both after-run positive observations returned the ordinary stock-wait message; neither observation purchased or boarded an aircraft. **Paid charter travel, owned-aircraft travel, and save/reopen remain requirements of the full transport run.** These focused diagnostics do not complete Phase 7 or replace the required CI matrix.

## Defect and narrow correction

Production native registration publishes the two directions of a generated flight as `PROVISIONED`. The existing transport availability check accepts a verified, usable native route in that state. Charter selection instead applied `TransportState.publicPassengerRoute`, whose separate public-catalog policy requires `READY`. The generated native flights therefore failed charter catalog selection before the aircraft, open-door, rider and reservation checks could run.

The correction changes two production files:

- `TransportState.hasPublicPassengerIdentity` contains the existing passenger-mode and private-ID exclusions without changing their expression. `publicPassengerRoute` retains its original null and `READY` requirement, then calls that shared identity predicate. Public-phone admission remains strict.
- `PrivateAirService.offer` uses the shared identity predicate before its existing `FLIGHT`, exact-origin, exact-destination and `state.available` checks. All subsequent facility readiness, international policy, native platform, native route, open-door, empty-aircraft, rider, reservation, payment and boarding checks retain their original code.

The fix does not promote a route to `READY`, synthesize an aircraft, alter a timetable or clock, change a price, or extend a test bound. The complete before-to-after diagnostic comparison contains exactly these two production files; the test, workflow and runtime inputs are unchanged. [Exact before-to-after comparison](https://github.com/anjo7778/Hunters-and-Gates/compare/bfb596a61587cf5904994a0085a88179c16c3714...63ac5f0aec3bae3c3a68d2e2bada22cc23fcecfe)

## Regression and preserved controls

`NativeTransportCharterCatalogGameTests.generatedProvisionedNativeFlightsReachCharterStockInBothDirections` waits for production native registration, then requires exactly two generated `PROVISIONED` routes with their actual link proof and an actual native A–B–A timetable. The fixture physically installs the production-generated airport transactions at isolated endpoints before recording their completion. Both endpoints must have their real terminal and boarding platform, and native aircraft must exist.

The test uses the existing 2,000-tick native-registration bound. Its new endpoints and batch are isolated from the older AIR-dispatch fixtures; their original coordinates, test bodies and assertions remain unchanged. The passing after run checks exact retirement immediately after cleanup and again two ordinary game ticks later. The failing before run stops before these post-cleanup assertions; its failure listener is present and no cleanup exception was recorded, but its post-cleanup state was not independently logged.

Fourteen negative offer checks run before the two positive directions:

| Guard | Cases |
|---|---:|
| Incomplete destination, incomplete origin, absent native registration | 3 |
| Closed international policy and closed exact native link | 2 |
| `PLANNED`, `INCOMPLETE`, `CLOSED`, `FAILED` route status | 4 |
| Rescue, charter, owned-aircraft and owned-walk private identities | 4 |
| Unfinished road stock | 1 |
| **Total** | **14** |

Each of the sixteen offer calls compares exact before-and-after snapshots in memory: wallet, encoded transport state, native aircraft and extra data, native routes and depots, and world/native clocks. The log records the offer, control identity, clocks and `unchanged=true` only after the equality assertion succeeds; the raw snapshot objects are not emitted. All sixteen equality assertions pass in each hosted diagnostic. The regression also checks that the general public-catalog predicate still rejects the generated `PROVISIONED` routes.

The unchanged companion test is `savedExclusiveFlightRejectsForeignPaidPassengersAndWrongAircraft`. The new positive assertion accepts only an authenticated immediately available aircraft or the precise existing stock-wait message. In these two after-run directions, the observed result was:

> Wait for an empty aircraft at this airport with open doors for the selected destination.

## Exact hosted source and evidence mapping

| Item | Before | After |
|---|---|---|
| Workflow run | `47213556049` | `47214845260` |
| Job | `144636977984` | `144641532203` |
| Remote source | `bfb596a61587cf5904994a0085a88179c16c3714` | `63ac5f0aec3bae3c3a68d2e2bada22cc23fcecfe` |
| Source tree | `70e973b8e4cfc218642e73ac4d9ee138bf23e496` | `f5cb2f7e4ce2793ec8cc6390a871ed488cc01549` |
| Same-tree local source | `30bf16fcf1599be6c2e3c13654ebe5a456f7482a` | `17014508a8f37a3d34dca543c76fb14e58794f6a` |
| Selected native identities | 2 of 773 registered | The same 2 of 773 registered |
| Result | 1 pass / 1 intended assertion failure | 2 passes |
| Native process exit | 1 | 0 |
| Original artifact | `15777951606` | `15780170274` |
| Original ZIP size | 44,649 bytes | 42,682 bytes |
| Original ZIP SHA256 | `54ef3893cfd1c57b7ef35bf0d6aaa12757ef8639bb6e413ead2b603545284f1e` | `e043e404cac03551a1d454839d51437c3add6301448edfc0db2c323f6387489b` |

The evidence package preserves the original artifacts, complete compressed job logs, original member hashes, source/runtime identity checks and independent semantic reviews. The before failure remains a failure in its retained native XML and process evidence. The after evidence is tied to the exact two-file correction and the same selected identities, nineteen source inputs and twenty-mod native runtime profile. [Evidence index](evidence/phase7-native-charter-catalog/README.md)

## Relation to the failed full transport run

The preceding full required run, `47190209551`, completed six paid journeys for 28 gold before failing during charter availability. It recorded 998 checks and 47 captures. The wait lasted about 34 minutes 16 seconds and exhausted the native-schedule deadline; the fixture had used about 103 minutes 37 seconds of its approved 120 minutes. Its terminal snapshot contained the same catalog rejection, and no charter purchase had occurred. [Preserved full-run audit](PHASE7_PR193_CORRECTED_CI.md)

That historical run did not retain every route status at each individual offer call. Its snapshot is consistent with this defect; the newly failing regression establishes the mismatch directly using production-generated routes. The historical run is not retrospectively reclassified as a pass.

## Clean integration and remaining acceptance

The integration includes the new regression, its minimal fixture/support changes and the two production-file correction. It also includes the separately validated gate reward test-oracle correction. The temporary charter diagnostic workflow and timber diagnostic instrumentation are excluded. [Gate credit validation](PHASE7_NATIVE_GATE_CREDIT_VALIDATION.md)

The combined code candidate before this report and charter evidence is local commit `d971c7622ea4f45876606eebaabba97727dd2398` and remote commit `9bec44decfdd84041eb2d4a0c5f82009bb924476`; both have tree `74e642e12eb4c91a697246280ca25bc06c9b70ba`. The five charter-related source files match the after diagnostic exactly. This mapping identifies prepared source; it does not claim a full CI result for that commit.

| Required native profile | Expected cases on the combined source |
|---|---:|
| Ordinary native | 674 |
| Ordinary without Society | 402 |
| City native prerequisite | 715 |
| Full modern native | 773 |
| Full modern without Society | 485 |

The full eleven-job required matrix must run against the published combined source. The earlier city timber failure remains an unreproduced historical failure; no speculative timber change or timeout increase is included. Required city success must be established by the new full run.

The approved transport limits remain **120 minutes for the fixture, 123 minutes for the process and 135 minutes for CI**. The individual 45-minute AIR bounds, 240-second guards, gameplay/payment assertions and save/reopen requirements remain unchanged. The PR remains a draft pending full acceptance.
