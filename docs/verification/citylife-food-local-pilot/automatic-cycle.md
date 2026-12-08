# Automatic local food cycle and optional Society compatibility

This continuation of draft PR #301 is based on `d08119616f12d22c80054989660bdd2e7f5c7ea9`. It fixes an observed optional-dependency regression, executes the complete commissioned local food cycle, and corrects a bounded evidence-retention problem exposed by the previous CI run. The production pilot remains disabled by default.

## Optional Society regression

The previous commit's food-without-Society and Lightman-without-Society jobs failed with `NoClassDefFoundError: com/nexshey/huntersociety/data/HunterSocietySavedData`. `FoodRuntime.moveWorkerToStation` called `NativeCitySupplyScheduler.enabled()` before checking whether Society was installed. Resolving that class can link its native Society types even when the flag itself is false.

`FoodRuntime` now checks Society presence before resolving the scheduler in station movement, the controller tick and shutdown. The existing city-destination lookup already had that ordering. This preserves ordinary food work when Society is absent, including when a user requests the pilot JVM option. The actual docking regression covers that fallback, and a new lifecycle case executes the real work tick and stop handler on a detached controller instance while restoring the original caches.

All 47 native food cases passed with actual food mods and Society absent, both with the pilot requested and with it off. The real Lightman/food/Society-absent profile passed all 62 cases. These runs used their complete selected profiles, without a diagnostic filter.

## Executed automatic local cycle

`NativeSocietyCityFoodPilotGameTests.nativeCityFoodPilotUsesAutomaticTwoDeliveryCycle` commissions a local warehouse and SHOP fixture using their real templates and endpoint geometry. It installs isolated original Food and Society owners in the actual world storage/publication slots and writes their initial native checkpoints. The source has 16 finite loaves and an original paid driver; the receiver starts with its ordinary 16 loaves and a target of 32.

After setup, actual registered server events perform mapping, admission, pickup, navigation, arrival, source checkpointing, receiver settlement, supplier acknowledgement and return movement. The test never directly reserves cargo, supplies an arrival result, applies a receiver receipt or acknowledges payment. The existing 20-tick food work cadence and 200-tick destination visits are retained.

The enabled run completed two eight-loaf deliveries and both physical returns in **2,184 world ticks**. The original UUID and body persisted throughout, and walked approximately **60.47 blocks**. Each shipment paid 32 Credits once. Source stock changed **16 → 0**; receiver bread changed **16 → 32**; combined fixture money remained **1,001,100 → 1,001,100**, including ordinary worker wages. A further scheduler interval admitted no third shipment.

| Shipment | Admitted | Physical arrival | Source READY observed on disk | Receiver receipt observed on disk | Source payment observed on disk | Back at dock |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | 401 | 469 | 801 | 1001 | 1201 | 1328 |
| 2 | 1401 | 1463 | 1801 | 2001 | 2201 | 2328 |

These are first-observed world ticks, not file-write timestamps. A normal global autosave can make saved READY and a saved receiver receipt first visible together; the test still requires exact primary READY, prior physical arrival and matching live/saved receiver evidence. The supplier acknowledgement must be observed subsequently.

The pilot-off control used the same eligible scene for **440 world ticks**, spanning two normal scheduler opportunities. It admitted no cargo, created no receipt or acknowledgement, moved no goods or money, and kept the original driver at the dock.

The fixture restores and verifies previous owner identities, serialized contents, dirty flags, storage/publication/cursor slots, workshop queue and food lease entries, primary and backup bytes/timestamps, and original scene blocks. It removes its courier and releases its owned chunk tickets. Success artifacts are written only after cleanup verification. The initial test attempt used a runner origin outside the infrastructure's existing coordinate bounds; only the fixture location was corrected. No production geometry or movement limit changed.

Native outputs are retained as [pilot on](automatic-cycle-pilot-on.json) and [pilot off](automatic-cycle-pilot-off.json). Their source marker remains `local`; [automatic-cycle-validation.json](automatic-cycle-validation.json) identifies the tested base, changed source blobs, cases, commands and report hashes.

## Evidence collection and CI coverage

The previous addon workflow also failed packaging. Its retained artifact shows that a **19,902,381-byte** native log exceeded the collector's 16 MiB whole-file bound, so the required full-profile intelligence benchmark was unavailable. All native cases in that artifact passed, but case counts cannot replace the benchmark. The exact first exception raised by packaging was unavailable, and the original oversized full log was omitted from the artifact; this repair cannot retroactively certify that run.

The collector now scans and retains complete required benchmark-source logs within the existing finite **128 MiB** diagnostic ceiling. XML and incidental logs keep their **16 MiB** bound. The **64 KiB** benchmark payload cap, exactly-one measurement, schema/workload/profile checks and independent packaging reread remain enforced. Source changes and incomplete retention fail closed. Controlled tests prove that a valid marker beyond 16 MiB is retained and independently accepted, while a duplicate added to the retained source is rejected even if the old result JSON is unchanged.

CI now includes a pilot-requested Society-absent food profile and separate enabled/disabled automatic-cycle runs. The new native holder is part of exact Society case accounting and is excluded by the existing optional-Society profile rule. Each cycle job requires exactly its named native case and the artifact's actual mode, source, stock/money result and cleanup proof. The workflow's verification step was exercised against both real local outputs and rejected the inactive output when an enabled result was required.

## Verification

| Check | Executed result |
| --- | --- |
| Addon and selected native GameTest compilation | Passed |
| Complete native food profile; Society absent, pilot requested | 47 passed |
| Complete native food profile; Society absent, pilot off | 47 passed |
| Complete Lightman/food profile; Society absent, pilot off | 62 passed |
| Automatic commissioned local cycle, pilot on | One case passed; two settled deliveries and two physical returns |
| Eligible local cycle, pilot off | One case passed; zero deliveries across 440 ticks |
| Food evidence tooling | 50 passed |
| Society evidence and exact case accounting | 34 passed |
| Release packaging controls | 39 passed |
| Native observation retention | 11 passed |

Every listed native run returned exit code zero with no failed, errored or skipped cases, and its recorded source inputs were unchanged during execution. Execution used Temurin 21.0.13.1+2, Gradle 9.2.1, Minecraft 1.21.1 and pinned NeoForge 21.1.259. Original dependency-integrity and generated-source checks ran normally.

An initial lifecycle-test compilation omitted NeoForge's required `BooleanSupplier` event argument; it was corrected before the passing runs. The Lightman run logged caught player-name lookup exceptions because the GameTest server has no profile cache; exact pinned bytecode handles that failure through its stored-name fallback. All 62 cases and server shutdown completed, which does not establish separate-process bank persistence.

To reproduce the cycle in a disposable development checkout, prepare the repository's pinned full-pack dependencies, then run from `addon`:

```bash
JAVA_TOOL_OPTIONS='-Dhuntersgates.cityFoodLocalPilot=true -Xmx1536m -XX:ActiveProcessorCount=2' \
  ./gradlew :runGameTestServer -PfullPackRuntime=true -PcurrencyBackend=builtin \
  '-PgameTestFilter=nativeCityFoodPilotUsesAutomaticTwoDeliveryCycle$' \
  '-Dorg.gradle.jvmargs=-Xmx768m -XX:ActiveProcessorCount=2' \
  --no-daemon --max-workers=2 --console=plain
```

Repeat with `huntersgates.cityFoodLocalPilot=false` for the inert control. The complete compatibility commands and JVM options are recorded in the validation JSON; those profiles additionally use their unchanged `foodTestsOnly`/`currencyTestsOnly` selection and a local `foodHeap=1536m` resource cap.

## Qualification still outstanding

This establishes a commissioned local automatic cycle. Naturally generated city admission/placement, independent-process crash/restart, real save-failure injection, regional freight, throughput/save-latency measurements and the original full native/rendered release gates remain outstanding.

The previous head's compatibility and packaged parking workflows passed, while its addon workflow remained failed. Separate observed failures concerned rendered NPC caster gestures, a private-charter journey, and legacy-wallet checkpoint fixtures; their complete causal relationship to this PR was not established here. These local passes do not turn those historical runs into successes.

The draft remains unmerged. The pilot requires explicit JVM opt-in and store enrollment; this increment does not activate a user world or change release/managed-pack configuration.
