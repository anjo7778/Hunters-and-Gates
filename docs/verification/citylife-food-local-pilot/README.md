# Citylife local food pilot: verification history

[Generated CityWorld storefront registration](native-storefront-registration.md)
adds explicit loaded-only inspection and registration of typed native shops,
persisted physical receipts, original Citylife property/business ownership and
live readiness. It preserves the frozen parking root and also supports a
storefront-only root. This supplies the native retail admission contract;
generated-shop food delivery and full-district placement still require separate
qualification. The generic Citylife SHOP catalogue does not import native trades.

The new [explicit supplier enrollment commands](enrollment.md) connect the
trusted binding operation to owner-controlled production use for existing
registered retail. Inspection is read-only; fresh enrollment validates the
original physical mapping and native primary owners, retains stock and money,
and saves the one-way finite supplier binding through Society. Registered native
storefront IDs can now use that same enrollment contract when its unchanged
source, distance and readiness requirements are met.

The latest continuation, [Actual native save failures and ordinary retry](save-failures.md), qualifies all four original settlement save boundaries under real Linux directory-write denial. Four native cases produced eight captured temporary-file creation failures and recovered without duplicate cargo or payment. The independent artifact check and 15 rejection-control tests passed. The [validation record](save-failures-validation.json) preserves exact inputs, raw report links and the corrected ordinary startup-wage baseline. These local component results retain their original source attribution; their new committed-source CI remains a separate gate.

The checkpoint-restart continuation is documented in [Reopening a saved receiver receipt in a second native process](checkpoint-restart.md), with its [validation record](checkpoint-restart-validation.json) and unchanged native [interruption](checkpoint-restart-fault.json) and [recovery](checkpoint-restart-resume.json) reports. Two separate dedicated JVMs qualify one commissioned full-checkpoint cut: the second reloads the saved receipt and original driver, acknowledges it once, completes both physical returns and the next delivery, and preserves total money. Final source/shop bread is 0/32. The original local results retain their exact tested source identities.

[Published checkpoint-restart CI](checkpoint-restart-ci.md) and its [exact evidence](checkpoint-restart-ci.json) now qualify the `60c6eb78` tree: the original uploaded two-process artifact passed independent verification, together with the main addon and food gates. Its city profile also passed the previously failing winter case; that observation does not establish the historical cause. Separate rendered-client and native-modern failures remain recorded.

[Generated-city supply scope](generated-supply-scope.md) preserves the earlier source-pinned inspection and links its subsequent enrollment and storefront implementations. Normal full-food-district placement still needs its own routing analysis. Explicit enrollment and the default-off pilot remain intentional.

The automatic-cycle continuation, based on `d08119616f12d22c80054989660bdd2e7f5c7ea9`, is documented in [Automatic local food cycle and optional Society compatibility](automatic-cycle.md), with its [validation record](automatic-cycle-validation.json). It fixes the observed Society-absent runtime regression and executes two automatic deliveries and physical returns through the original native owners and scheduler.

[Published-source CI results](automatic-cycle-ci.md) and their [machine-readable evidence](automatic-cycle-ci.json) qualify the subsequent `2cfb8d8a` tree: its food jobs and main addon build, native tests, benchmark retention and packaging passed. Separate winter-combat and rendered-client failures remain recorded; the complete workflow is not reported as passed.

The sections below preserve the earlier docking and checkpoint increment and its original validation snapshot.

This increment belongs to draft PR #301, on parent `755fa85aae8fb25e499ce0f9d2dd39de46521315`. The production pilot remains disabled unless the JVM explicitly selects `huntersgates.cityFoodLocalPilot=true`. Existing stores are not automatically enrolled.

## Corrected behavior

### A paid driver can finish approaching the pickup dock

Ordinary worker movement stopped within 1.7 blocks of its station, while Citylife admission required 1.4 blocks. A driver stopped 1.5 blocks from the correct loading dock could therefore remain ineligible indefinitely: without an admitted shipment, its stricter pickup movement was never requested.

`FoodRuntime` now uses one station-approach helper from both materialization and `NativeGate.canWork`. For the enabled pilot, an on-duty warehouse or agricultural-center driver heading to its own loading dock, with neither cargo nor collection work, uses the existing 1.4-block city arrival radius. The final approach within 24 blocks uses the original authenticated city-courier movement helper, including body identity, passenger, AI, panic, loaded-search and pedestrian signal checks. Other worker approaches retain their original 1.7-block behavior.

The new native docking regression calls `NativeGate.canWork` against detached original food data with a paid driver and declared commissioned district identity. In the default JVM it checks the original ordinary-work stop. In the explicitly enabled JVM it requires actual movement from 1.5 blocks into the strict docking boundary. The original caller would immediately report work arrival at 1.5 blocks; the enabled regression rejects that behavior. This statement follows the code path; an executed old-source mutation test is not claimed.

A second native movement component requires the same UUID to travel dock → city endpoint → dock → city endpoint. Source preflight rejects the next pickup until the body physically returns. This exercises local movement, rather than an entire automatically scheduled and settled journey. The immediate post-payment source-counter leg still follows the existing citizen routine before it selects the dock.

### Persistence of existing work is independent of the next order

Previously, the scheduler reached the previous-acknowledgement save retry only after checking fresh demand, an operational route and a docked driver. A live supplier credit whose source checkpoint had not saved could consequently wait for unrelated future delivery eligibility. The pickup-reservation save retry also depended on operation remaining available.

The scheduler now passes its exact mapped destination to `NativeCitySupplySettlement.visitMapped`. This bounded per-destination path persists an existing pickup reservation despite operational closure, and can repair a previously paid acknowledgement with a full store or unavailable driver. It still requires the original cached owners, exact source and destination position, saved enrollment, and independently decoded primary receipt evidence. An unaccepted receiver still requires an operational route. A closed route cannot admit fresh cargo, and a visit repairing an acknowledgement returns before a new reservation.

The native recovery regression uses actual Food and Society owners in isolated temporary `DimensionDataStorage`. Four finite eight-unit ledger deliveries fill every food deficit. It checks reservation persistence during closure, blocked receiver application during closure, exact source/position denials, final acknowledgement persistence without a driver, conservation of money and goods, no new cargo during acknowledgement repair, and unchanged completed owner bytes on repetition. Arrival and mapping are declared. A direct domain acknowledgement after the receiver is saved constructs the unsaved-source window; this is not an injected operating-system save failure or separate-process crash test.

### Every advertised commodity exists in the default catalog

The first expanded native recovery fixture stopped on `Unknown food: minecraft:apple`. Citylife and shipment admission advertise bread, apple, baked potato and cooked beef, but the default `FoodCatalog` omitted apple. Native startup already discovers safe vanilla edibles, so this failure demonstrates a baseline/detached-domain catalog inconsistency, not missing apples in every initialized world.

The default catalog now includes apple with nutrition 4 and wholesale price 4, matching existing native discovery. Four parameterized domain cases exercise quotation, original-stock reservation, ordered saved receipts, reopening, replay denial and final goods/money conservation for all four foods. A compatibility case proves that primary decoding preserves a saved catalog that lacks apple, preserves an existing apple identity and price, and refuses a conflicting replacement. This change adds neither inventory nor a production recipe, and does not normalize catalog evidence while reading a checkpoint.

## Native fixture readiness

An initial default run and an enabled run passed, but a subsequent default repeat failed the new round-trip fixture's initial docking preflight before movement. That log did not identify the rejecting predicate; it does not prove the historical cause. The fixture had relied on surrounding search chunks being loaded incidentally by other GameTests.

All three local courier fixtures now request bounded, fixture-owned search-region tickets and observe actual loaded chunks and entity-ticking movement-floor chunks before starting. Tickets are removed on pass, failure or rerun. Preparation diagnostics record missing chunks and elapsed setup ticks; the initial round-trip assertion includes body state, exact distances, endpoint walkability and missing search chunks. Production movement still does not load chunks. Original case identities, movement assertions, arrival radii and 300/160/600-tick timeouts remain intact. The focused economy compilation allowlist includes the existing non-holder `NativeFixtureReadiness` support class; test selection is unchanged.

## Verification

Final results and exact source blob identities are recorded in [validation.json](validation.json). Local execution uses Temurin JDK 21.0.13.1+2, Gradle 9.2.1 and the repository's pinned NeoForge 21.1.259 dependencies. Original family-source and dependency-integrity checks run normally.

| Check | Result |
| --- | --- |
| Addon and native GameTest compilation | Passed |
| Actual repository domain tests, Gson 2.10.1 / JUnit Platform 1.11.4 | 82 passed; zero failures or skips |
| Complete focused food native suite, pilot default off | 46 passed; zero failures |
| Complete focused food native suite, pilot explicitly on | 46 passed; zero failures |
| Selected original-owner checkpoint and recovery GameTests | 3 passed; zero failures |

The domain run compiles the actual `food/economy` package, `CityLifeState`, `CityLifeCodec` and six repository test classes with `javac --release 21`; it uses no substitute implementation or native stubs. The recovery test covers all 2,304 policy evidence combinations, and the schedule test covers an 8,192-store rotation. The native food profile executes its complete 46-case source selection. The Society checkpoint run selects three cases from the broader native suite and is explicitly diagnostic.

The final enabled run uses a separate task-owned Gradle cache after a shared-cache lock blocked one launch. An initial isolated-cache attempt subsequently lost its daemon during Minecraft initialization, before tests ran; its cause was not established. The successful repeat bounds the server heap to 1536m, the Gradle heap to 768m and processors/workers to two. These launch settings do not alter test selection or gameplay limits. Final fixture setup took 0–11 ticks with the pilot off and 0–18 ticks with it enabled, within the unchanged original test timeouts.

Run the native food suite from `addon` in a disposable development checkout with the pinned dependencies prepared:

```bash
./gradlew :runGameTestServer -PfullPackRuntime=true -PfoodTestsOnly=true \
  -PcurrencyBackend=builtin --no-daemon --console=plain

JAVA_TOOL_OPTIONS='-Dhuntersgates.cityFoodLocalPilot=true -Xmx1536m -XX:ActiveProcessorCount=2' \
  ./gradlew :runGameTestServer -PfullPackRuntime=true -PfoodTestsOnly=true \
  -PcurrencyBackend=builtin '-Dorg.gradle.jvmargs=-Xmx768m -XX:ActiveProcessorCount=2' \
  --no-daemon --max-workers=2 --console=plain
```

The checkpoint component selection is:

```bash
./gradlew :runGameTestServer -PfullPackRuntime=true \
  '-PgameTestFilter=(primaryCityCheckpointReadsOnlyCompleteSavedSocietyEnvelope|cityFoodSettlementUsesOrderedNativeOwnerCheckpoints|cityFoodPersistenceVisitsDoNotRequireFreshDeliveryEligibility)' \
  --no-daemon --console=plain
```

## Qualification still required

These results cover the domain, actual worker docking, local physical movement, and native owner checkpoint components. A generated-city journey through the real infrastructure mapping, published owners and automatic cursor still needs end-to-end qualification. Independent-process interruption/restart, real save-failure injection, throughput and save-latency measurements, and regional vehicle freight remain outstanding. Full native/rendered acceptance, including the original unrelated travel gates, is not replaced by these focused results.

This remains a draft local pilot. Main, release configuration, managed pack pins, Test Studio and player saves are outside this increment.
