# Native adapter checkpoint at 5dbac6a

These are observed results from source commit
`5dbac6a20d360d9d23f4645a54ad5e9bc1f07a21` on 2026-12-04.
They establish the selected native adapter behaviors below. They do not approve
every discovered vehicle or changes made after that source revision.

| Runtime | Observed result | Accepted scope |
| --- | --- | --- |
| All automotive candidates | 7 native cases passed; no failures or skips | Actual MTS registry, staging, seats, cargo, native motion, packet authorization, and original-registration custody fixtures |
| MTS absent, existing transport enabled | 4 native cases passed; no failures or skips | Missing-provider handling, Automobility original-vehicle ownership/commerce, roadside recovery, and seats |
| Same absent-MTS build | 962 JUnit cases passed across 234 XML files; no failures or skips | Existing addon unit suite on this source |
| Requested core automotive cohort | 7 native cases passed, but experimental packs were also parsed | **Rejected as core-cohort evidence**; retained only as the diagnostic that exposed directory-based discovery |

Every retained run recorded the same Java/resource/profile fingerprint before
and after execution:
`e55467e0390357ba182e4acd095aa3c535f0b78a615edf3a3a0708f3394d343a`.
The source receipts include task arguments, selected methods, process result,
and the result of parsing the actual XML. A successful Gradle exit alone was
not accepted as native test evidence.

## What the native cases exercised

The all-candidate run used the exact engine and eleven JARs recorded in
[the all-cohort pins](../../../../profiles/global-automotive/all-smoke-pins.json).
The engine SHA-256 is
`1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251`
and its size is 6,131,756 bytes.

The actual native quad fixture verified that construction remains unpublished
until commit, linked seat entities carry the intended occupants, and releasing
one vehicle's seat does not remove an occupant from another vehicle. It also
checked native orientation after autonomous restore. The Merc230 fixture
preserved its original variant and three diamonds in the native glovebox
through save and restore, and rejected a deliberately missing native part
without dropping or duplicating cargo.

The handling fixture drove the registered OCP identity
`["mtsofficialpack", "quad", "_white"]` through native controls for 160 ticks.
It moved about 30.587 blocks along X and 2.762 along Z, reached a maximum reported
native speed of 0.2837848936120977, and stopped at zero speed. The
[raw trace](all/mts-native-handling.json) preserves the positions and measurements.
It explicitly supplied `lava` as test fuel. This is a controlled native motion
proof; it does not establish commercial fuel supply, road coverage, or handling
for other models.

The packet fixture used actual native packets after the optional Mixin
transformations. It exercised the actual sender and controller seat, revoked
keys, sender spoofing, cargo transfer, and rejection of clone/raw-stack/fuel/key
sync mutations. The custody fixture exercised the production road service:
one original registration, collection, storage, preserved native identity,
unauthorized callers, repeated collection, and corrupt-provider rollback.

The absent-MTS run exercised the same addon without the MTS runtime. Its four
cases covered preservation of saved native custody when the provider is
missing, the existing finite-gold original-vehicle dealership transfer,
roadside payment/reload/collection with retained cargo, and original
Automobility seats.

## Registry discovery and its limits

The native `PackParser` produced **2,158 vehicle variants**, of which **2,007**
met the fixture's structural road-candidate predicate. Every exact
pack/model/variant tuple resolved to the same native `ItemVehicle`, and no
duplicate tuples were accepted. The
[compact registry summary](all/registry-summary.json) records counts per native
pack, model counts, native pack IDs, and the digest of the full registry.

All 2,158 registry rows explicitly have `native_driving_qualified: false`.
A road candidate only means the native definition was motorized and did not
declare aircraft, blimp, or trailer flags. It does not show that its required
parts are installed, its model renders, or its physical behavior is suitable
for a public fleet. The full raw registry is 13,431,106 bytes; its SHA-256 and
the raw evidence location are recorded in [manifest.json](manifest.json).

The historical raw registry called `PackParser.faultMap`
`native_parser_faults`. Inspection of the exact engine bytecode showed that
this map records a pack's declared dependency list when at least one dependency
is present. Its twelve entries are **not parser-error counts**. The compact
summary preserves the raw values with this clarification. Actual native
parser/model diagnostics remain in the preserved logs and must be assessed
separately. [The bytecode audit](native-discovery-bytecode.json) records the
exact class hashes, methods, and instruction offsets for both discovery and
this map's semantics. The deliberately corrupt part in the rollback fixture also emits
a native load error, which that negative case catches and verifies.

## Why the first core run is rejected

The requested core classpath omitted Hyper Motors and R.A.G.E, but the actual
core registry still contained `hypermotors` and `blockyrage*`. Exact MTS 24.0.0
`InterfaceLoader.init` scans every JAR in the engine file's parent directory,
as well as the game directory's `mods` folder. All eleven downloads shared
the development cache directory, so the native parser discovered the two
experimental archives independently of NeoForge's selected classpath.

The [core diagnostic](core-contaminated/registry-summary.json) therefore records
`cohort_isolation_accepted: false`. Its seven passing behavior fixtures do not
make it isolated core evidence. A corrected run must stage only the selected
pinned JARs beside its runtime engine and verify the actual native pack IDs.
The historical result has not been overwritten or relabeled.

## Evidence layout and reproduction

The committed files are bounded receipts, the actual small native XML files,
the handling trace, and summary manifests. The full registry, complete native
logs, Gradle console output, and all 234 JUnit XML files remain in the raw
directories listed by [manifest.json](manifest.json). Every raw artifact has a
SHA-256 and byte size; [the JUnit summary](absence/junit-summary.json) includes
each XML's count and digest plus a deterministic aggregate hash.

The environment used JDK 21.0.13.1, Gradle 9.2.1, Minecraft 1.21.1, and NeoForge
21.1.259, with the existing pinned full pack, city, and transport dependencies.
Gradle ran with one worker and a 512 MiB heap; Java compilation used a separate
1,536 MiB worker, and native GameTests used a 1,536 MiB heap. Those bounds are
environment settings, not changes to simulation time or fixture thresholds.

At the recorded source, the test command was equivalent to:

```sh
GITHUB_SHA=5dbac6a20d360d9d23f4645a54ad5e9bc1f07a21 \
  ./gradlew --no-daemon --no-parallel --max-workers=1 \
  -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  -PautomotiveRuntime=all -PautomotiveTestHeapMiB=1536 \
  '-PgameTestFilter=actualRegistryVariantsResolveExactlyAndEmitNativeDiscovery|stagingIsUnpublishedAndRealNativeSeatsReleaseOnlyTheirOccupant|nativeCargoAndVariantSurviveEscrowAndMissingPartsFailWithoutDroppingInventory|nativeFactoryQuadAcceleratesSteersAndBrakesWithoutPositionWrites|actualSenderAndSeatGuardNativeControlsCargoAndRevokedKeys|originalRegistrationCollectsStoresAndRejectsCorruptRestoreWithoutProviderFallback|nativeSeatSnapshotSurvivesDismountWithoutReleasingAnotherVehicle|missingMtsLeavesOriginalCustodyUnchangedAndDoesNotLoadItsClasses' \
  :runGameTestServer
```

Run this from `addon` after obtaining the exact development dependencies.
The leading colon selects the addon task rather than also running similarly
named tasks in subprojects. The filter matches native method names, not Java
class names. Inspect the actual XML and expected method set after execution.
The exact absent-MTS filter and its additional `:test` task are retained in
[its source receipt](absence/source.json).

No rendered-client acceptance, complete catalog qualification, public traffic
deployment, default managed-pack activation, or main-branch merge is implied
by these receipts. Later integration changes require their own source-bound
verification.
