# Ferry origin platform readiness correction

**The candidate compiles and all 51 existing ferry/journey verifier controls pass. It has not had a rendered coastal replay. Canonical CI remains required.**

The corrected source is `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java`, SHA-256 `bd4706865810c2bfc9ad711931e3b159b97e0ee779ca8aa4dde7ee82639fbb74`. The exact patch, source-boundary checks, pinned API audit, launch command, compile log, compiled class hashes and independent review findings are retained here. No production source changes are part of this correction.

## Original failure and scope of the diagnosis

The [original coastal evidence](../original-coastal-boarding-failure/README.md) belongs to published head `bc1e157a9327c97eef1dd521f00c843641f3f33e`, tested merge `57bed37be591f5225d4d9ea7cec99818d047a400`, equal tree `8e9f47892725e94642ad793888520031993d95a1`. That run completed all 24 asynchronous endpoint FULL requests and bought the original 2-gold ferry ticket. It failed before authoritative boarding when the passenger fell below the original departure-platform height guard.

The expected feet were `(2944.5, 64.0, -1674.5)`; the failing position had `y=63.231523797587016`. All five retained boarding samples showed the client floor as `minecraft:void_air`, `on_ground=false`, downward motion and no fixture forward/jump input. The preceding synchronization step had required only proximity and a closed screen. An unobstructed body box and matching coordinates cannot establish a supporting platform.

The native dock's boarding chunk `(184, -105)` lies outside the explored facility footprint, whose origin chunk rows end at `-106`. The dock is four chunk rows from the actual paid terminal, within the existing configured view distance of five. Ordinary terrain delivery is therefore the intended preparation path. The original logs do not record the exact server supporting block and contain no client chunk-ignore/unload diagnostic that establishes a cause. These observations support a fixture readiness gap; they do not establish a production dock-geometry defect.

## What changes

Only ferry origins use the new poll. The same original two approach/synchronization steps remain, with their existing watchdog boundaries.

1. While the customer remains at the actual paid terminal, the first step observes the already cached client dock and all collision-neighbor chunks. The floor must be the original native `PlatformHelper`, with real dry support, clear headroom and an unobstructed body. The coordinate must equal `WaterwayPlan.dock(origin).boarding()`.
2. One pending server future reads that same original customer's world and cached dock. Once both sides have observed actual support, it performs the original survival-mode approach teleport once. No further approach teleport is allowed after the journey starts.
3. The second existing step waits for both client and server to be near the original coordinate, naturally grounded on supported terrain. It also reads the original server `awaitingPositionFromClient` state and requires the actual native teleport acknowledgement to have cleared it.

The bounded `cached_native_ferry_platform_v1` diagnostic records each side's original chunk presence, floor, support, collision, position, velocity and ground state; server observations also record the native pending-ack operand. It retains at most 16 history samples and has no acceptance authority over boarding or travel. Failure cleanup marks the active approach abandoned before queued work can enter its relocation branch.

There are no new explicit chunk requests or tickets, support-block writes, view-distance changes, forced rides, velocity/gravity changes or teleport retries. The original `0.65`-metre height guard remains unchanged. The 240-second ordinary step bound, 2,700,000-ms coastal fixture bound, 35-minute CI process bound, endpoint request bound and native timetable rules remain unchanged.

## Pinned native API and geometry checks

[pinned-api-audit.json](pinned-api-audit.json) records hashes from the actual Minecraft 1.21.1 / NeoForge 21.1.259 source archive used by the build. [native-cache-api-excerpts.txt](native-cache-api-excerpts.txt) retains the exact inspected methods.

- Server `getChunkNow` observes the original cache/visible holder without managed blocking. The public server `getChunk(..., false)` can still enter a managed wait, so the correction does not use it as a readiness probe.
- Client `getChunk(..., FULL, false)` returns a matching cached chunk or null, without the empty-chunk fallback. The pinned empty fallback returns `VOID_AIR` for blocks.
- The actual native matching teleport acknowledgement clears `awaitingPositionFromClient`. The fixture only reads that field.
- The existing `BoardingApproachPath.supported` helper checks loaded support at its actual collision-shape height, dry body space and headroom. The new fixture additionally requires original MTR platform material.

Four relevant geometry controls already passed in the original full-modern native artifact `15890115509`: frozen continuous-water curves; nearby island geometry; actual original ferry doorways at both stopping ends; and station/dock access in every facing. The ferry doorway case includes all four port facings and the canonical island orientation. Their production and test source hashes still match published `bc1e157`; these prior results are attributed in [source-boundaries.json](source-boundaries.json). They support the authored-coordinate/API review and are not a new execution of the readiness correction.

That same receipt verifies byte-identical `appendLeg`, `select`, `explore`, `releaseEndpoint`, `walkIntoVehicle`, `nativeWait`, `guideSupportedDoor` and `observe` methods against the correction's parent. The non-ferry approach statements and predicates are unchanged apart from enclosing branch/indentation. The entire modern-world harness/watchdog source is unchanged.

## Validation and remaining gate

The exact [compile command](run-final-compile.sh) completed with exit 0 and `BUILD SUCCESSFUL in 31s`. Both `compileClientTestJava` and `compileGameTestJava` actually executed. [receipt.json](receipt.json) binds the candidate source to the compiled outer class and the three new nested classes; [the compressed log](final-compile.log.gz) retains the complete build output. The combined command's Forge unit-test task was up-to-date; it is not represented as a new ferry test.

`PYTHONPATH=tests python -m unittest test_modern_ferry test_modern_journeys` passed all 51 existing verifier controls in 0.483 seconds, exit 0. [verifier-controls.log](verifier-controls.log) preserves the actual output. These controls validate the existing acceptance-verifier rules, not actual client chunk delivery.

Root and two independent reviewers found no blocking source issue in the exact frozen candidate. Their review covers one-shot asynchronous relocation, abandonment, self-collision exclusion, original native acknowledgement, real platform predicates and unchanged limits.

**No candidate gameplay, boarding, movement, return, pause or reopen result is claimed.** A canonical coastal CI replay must still produce the original complete receipts and images and pass the unchanged strict verifier. If ordinary dock delivery or authored support fails, the bounded readiness gate must fail with the actual operands retained.
