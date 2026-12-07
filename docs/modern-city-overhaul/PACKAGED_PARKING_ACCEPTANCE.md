# Packaged native parking acceptance contract

This optional proof runs the original parking fixture with the actual addon and
separate CityWorld provider JARs. It has its own explicit runtime identity:

`pack-cities-transport-society-city-provider-packaged-no-tacz`

The existing loose profile and all default host/checker commands retain their
original identity and behavior. Neither receipt type can qualify the other.
Adding these tasks or passing checker controls does not establish a successful
packaged native run, publish artifacts, install a managed profile, select a
player's world preset, or migrate a save.

## Runtime inputs

The sole loose mod is the unchanged `cityParkingTest` fixture output. Production
classes enter through these two inspected artifacts:

| Component | Exact artifact | Bound |
| --- | --- | --- |
| Original addon | `huntersgates-0.6.0-alpha.5.jar` | 20 MiB |
| Optional provider | `huntersgates-city-provider-0.1.0-parking-pilot.1.jar` | 256 KiB |

The packaged runtime configuration does not inherit `localRuntime`. It includes
the original full Society/city/transport pins, excludes legacy Lost Cities, and
uses the original stock CityWorld 7.3.1, Roads 2.0.0 and Tellus 0.8.4 binaries.
Wukong is loaded from the original addon Jar-in-Jar entry. A second external
Wukong JAR, loose main/provider outputs, terrain candidates, currency candidates,
TaCZ candidates and an additional loose mod are rejected. Tellus remains in this
qualified composition; its optional descriptor is not an absence proof.

New-world creation selects `huntersgates_city_provider:parking_pilot`. The
settings retain every accepted parking parameter, including 32 maximum floors,
and vanilla Nether/End definitions. The test preset is not used to select this
world. The stock codec is `cityworld:city`, with modern style, vanilla terrain
and the exact production settings resource.

## Explicit commands and processes

From the clean committed source, with the original dependency fetch completed:

```sh
python tools/run_native_parking_transport.py \
  --source "$GITHUB_SHA" --run-label qualification \
  --runtime-profile pack-cities-transport-society-city-provider-packaged-no-tacz

python tools/verify_native_parking_transport.py \
  --directory addon/build/city-parking-packaged-native-qualification \
  --expected-source "$GITHUB_SHA" \
  --runtime-profile pack-cities-transport-society-city-provider-packaged-no-tacz
```

The host launches the following existing fixture phases in four distinct native
JVMs. It never creates a gameplay result or copies retained files into a world.

| Phase | Optional Gradle task | Required original boundary |
| --- | --- | --- |
| Prepared | `runCityParkingPackagedPreparedCut` | Durable PREPARED, before economics; child exit 86 |
| Economics | `runCityParkingPackagedEconomicsCut` | Durable original economic owner, before COMMITTED; child exit 87 |
| Paid fresh | `runCityParkingPackagedNative` | Exact recovery, both paid taxi legs, midjourney freight, normal stop |
| Reopen | `runCityParkingPackagedNativeReopen` | Exact cold owner continuity, hold, native freight arrival, one claim, normal stop |

Each task requires `-PcityProviderPackaged=true`, the original full city and
transport flags, and a fresh run label. `cityProviderPreview=true` cannot be
combined with it. The packaged directory is separate from the loose proof:
`addon/build/city-parking-packaged-native-<label>`.

The original bounds are shared unchanged: 49 chunks, 64 endpoint attempts,
4,000 drive ticks, 40 no-player hold ticks and 1,200 host seconds per process.
The original abrupt-exit markers and actual Gradle child-exit diagnostics remain
mandatory. Native LastPlayed startup observations preserve exact pre-launch
bytes and typed clock/owner equality through the existing checkers. The package
observer creates no tickets, facilities, properties, refunds or cargo.

## Independent package and native provenance

`prepareCityParkingPackagedEnvironment` assembles and inspects both artifacts,
compiles the original fixture, and exports all four original ModDev launch
arguments without starting Minecraft. It records the actual launch entrypoint,
classpath, fixture roots and generated VM/program argument-file hashes. No
launch is synthesized from a guessed classpath.

The packaged source manifest uses schema 2. It retains the exact committed
revision/tree and source hashes, fixture-only runtime output, independent main
and provider compiled class hashes, processed main resources, whole artifact
hashes and entry inventories, provider source provenance, the exact native
dependency pins, original nested Wukong identity and launch-file hashes. Main
archive classes and resources must equal their independent build outputs.
Provider inspection retains its closed 11-file inventory. Actual inspected JAR
bytes are copied create-new to `packaged-artifacts/` outside the world.

Before any fixture owner action, every native JVM observes its actual ModList
files, the original core parent of nested Wukong, class module/resource origins
and representative class-resource bytes. SecureJar `union:` origins are read
through the real file APIs; no `file:` URL assumption is made. The actual
`java.class.path` and `fml.modFolders` must equal the original launch export.
FML's higher-priority `MOD_CLASSES` environment value must be absent or exactly
equal to those same fixture roots; `fml.modFoldersFile` must be empty.

After the actual Overworld exists, a separate observation records its codec,
stable settings identifier, seed, packaged settings and resolved native settings.
Resolving settings here reads the original native configuration and does not
construct a second generator, plan a district or request a chunk. Each cut,
recovery, paid and stopped receipt binds its own runtime/generator observation
hashes. The host checks each completed prefix before launching the next JVM.
Final verification requires all four distinct process observations and every
original gameplay, custody, clock and owner-file check.

## Retained evidence and qualification limits

Retain the complete packaged proof directory on success or failure, including
the world, raw original owner copies, startup primary/backups, host logs,
commissioning launch/cut receipts, source manifest, paired JAR copies and all
`city-parking-runtime-*.json` / `city-parking-generator-*.json` observations.
Also retain `addon/build/city-parking-packaged-launch.json`, the exact generated
`moddev/cityParkingPackaged*RunVmArgs.txt` and `*RunProgramArgs.txt` files, main
and provider compiled inputs, fixture output, processed main resources and the
package-inspector report. Retain the build/libs artifact pair even if failure
occurs before proof preparation.

An identical repeat build must be checked against the first pair's complete
SHA-256 values before qualification. A successful four-process run then
qualifies only that exact source, pair, dependency composition and preset. It
does not prove a Tellus-free runtime, every seed, geographic terrain preview,
existing-world adoption or release publication. Immutable published asset pins,
independent release receipts and the explicit managed profile remain separate
delivery requirements.
