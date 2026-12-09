# Bounded regional metadata diagnostic

`-PcityRegionalMetadataOnly=true` uses the existing fresh regional native
task to inspect the original CityWorld metadata and stop before allocating
any physical regional scene. It is a diagnostic, never regional acceptance.
Omitting the flag, or setting it to `false`, retains the normal acceptance
path. Values other than the exact strings `true` and `false` are rejected.

## Invocation

Use an exact clean source checkout with the pinned dependencies described in
[the regional acceptance instructions](native-regional-food-acceptance.md).
From the repository root, choose a new, unused run label:

```bash
export GITHUB_SHA="$(git rev-parse HEAD)"
export CI=true
cd addon
./gradlew --no-daemon --console=plain --max-workers=2 \
  -Dorg.gradle.jvmargs=-Xmx512m \
  -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  -PcityProviderPreview=true -PcityPreviewRun=regional-metadata-01 \
  -PcityRegionalMetadataOnly=true \
  runCityRegionalFoodNative
```

The native server retains its existing `-Xms512m` / `-Xmx4096m` heap. The
command above uses the same 512 MiB Gradle daemon cap as the monitored native
runs. There is no additional runtime profile or alternate generator.
Preparation refuses an existing fixture world or source manifest. The flag
is recorded as Boolean `metadata_only: true` in `regional-food-source.json`
and checked against the actual process property before discovery starts.

`runCityRegionalFoodNativeReopen` rejects this flag. A diagnostic world also
cannot qualify for normal reopen: its manifest differs from normal mode and
it has no passing fresh receipt.

## What executes

Ordinary dedicated-server startup and the existing cold-observation control
run first. The same asynchronous `NativeRegionalFoodScenePlanner.discover`
call then completes. Its full original observations are retained before the
fixture returns from stage 0, ahead of `chunks.addAll(selection.chunks())`
and every physical scene load, endpoint admission, district commission, and
delivery. The fixture requests normal server shutdown and retains the
ordinary cleanup and saved-owner lifecycle.

The seed remains 9, with anchor `(4096, 0, 0)`, discovery radius 4096 and one
120-second metadata deadline. The shared 1024-query allowance still reserves
256 after the survey's inclusive 768-query cut. Original parking and store
queries retain their 512-block radius and 16-result limits; candidate cases
remain bounded by 64. The physical scene limit remains 144 chunks, but the
diagnostic allocates none of them. No terrain, plan, endpoint, or physical
approval rule changes.

This does not mean that ordinary server startup generates no chunks or
creates no saved owners. Zero physical scene counts refer to the regional
fixture's scene work, which has not begun.

## Receipts and limits

The example writes under
`addon/build/city-regional-food-native-regional-metadata-01/`:

- `regional-food-metadata.json` contains source, seed, process identity, the
  complete `observations.metadata_scene_selection`, and actual zero scene,
  physical case, parking-attempt and delivery counts.
- `regional-food-metadata-stopped.json` binds that report's SHA-256 to the
  same normally stopped process and records available original owner hashes
  and absent owners. Available original owner copies use
  `checkpoints/metadata/`, retaining the existing hash checks.

Both receipts explicitly state `metadata_only: true`, `diagnostic_only:
true`, `passed: false`, `acceptance_eligible: false`, and
`acceptance_qualified: false`. No normal fresh or reopen receipt is emitted.
The main receipt also states `physical_approval: false`.

`status: diagnostic_complete` means the bounded diagnostic completed.
`discovery_result` separately reports `hypothesis`, `no_candidate`, or
`failed`, preserving the planner's original failure and partial observations.
An earlier runtime failure has status `failed` and discovery result
`not_completed`. A metadata hypothesis grants no physical siting, parking,
storefront, route, or construction approval. Unknown cells remain unknown.

**Process exit 0, a successful Gradle task, and a completed diagnostic are
not acceptance.** The ordinary acceptance verifier explicitly rejects a
metadata-only source manifest or either report; its normal filename, phase,
status and physical-evidence requirements remain in force. Check that both
diagnostic receipts exist and that the stopped receipt hashes the actual
metadata report before using the observations to decide what to investigate
next. The [retained execution at `873b462`](verification/regional-metadata-873b462/README.md)
completed within the original limits and found no new eligible parking pair.
Its diagnostic completion establishes neither viable generated land nor a
regional gameplay pass.

The [later mall diagnostic at `04b4ef6`](verification/regional-metadata-04b4ef6/README.md)
charges the original mall nomination predicates to the same shared allowance.
All ten returned false. It completed 839 total observations in 20,876 ms, retained
the same eligible parking pair and performed zero regional physical work. Its
original reports remain diagnostic-only; no new physical retry was justified.
