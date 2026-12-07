# Optional development owner: compatibility acceptance

This isolated profile proves **native nonphysical city compatibility with Hunter
Society absent**, plus **separately executed detached development capability
components**. It does not prove a generated HG full-shop fallback, physical city
services, development gameplay, or traffic in a Society-absent world.

## Why this is a separate gate

`ModernWorldServer.physicalRuntimeAvailable()` requires the reviewed vehicle
runtimes and Hunter Society. A full physical construction preset with Society
deliberately removed cannot satisfy that existing startup contract. Its native
construction reader also requires the actual physical owners and completed
construction. A successful Gradle process exit or compiled test holder is not
evidence that such a world started.

The construction fork already supports `external_construction=false`. Its
`CountryAlignedCityWorld` adapter then uses the saved `.../cities` policy and
ordinary external city binding without installing HG full infrastructure. The
compatibility profile uses the unchanged `city_civilization_native_trial`
preset, whose absent `external_construction` field decodes to false. The native
CityWorld land writers, Tellus delegate, construction source revision/patch, and
three original provider dependency pins remain unchanged.

The original Society-present `native-construction` job, its observer and strict
readers remain the full physical construction gates. The original civilization
profile and its version-1 reader also remain unchanged.

## What executes

| Evidence | Actual execution | Claim |
| --- | --- | --- |
| Native component XML | The two unchanged `InfrastructureDevelopmentPolicyGameTests` execute in the Society-absent GameTestServer, with the construction source set and isolated output directory. | Fresh capability selection preserves the full original shop in detached native chunks, while dependency changes preserve both saved structural and saved development policies. |
| Fresh native result | An ordinary dedicated server creates the actual nonphysical preset world. It binds saved country sites, performs the original finite terrain survey, and observes exactly nine adjacent FULL chunks through the native provider API. | Real nonphysical native city generation works with Society absent and no HG physical construction owner. |
| Native reopen result | A second Gradle/server JVM opens the same world directory. It restores the original saved geometry and terrain decisions without resurvey, then reads the same native chunks and generated block fingerprint. | The original nonphysical native city policy and blocks survive a real save and new-server reopen. |

The two component methods are unchanged:

- `freshAbsentDevelopmentOwnerKeepsFullOriginalShopAndExactReservations`
- `dependencyChangesPreserveSavedDevelopmentAndStructuralPolicies`

They retain their original 600-tick limits and assertions. Their chunk fixtures
are detached native `ProtoChunk` objects using the production writer; they are
not generated HG facilities inside the observed nonphysical world. The native
city observer retains the original **nine FULL chunks** and **ten-minute real
time bound**. No service clock, generation writer, or gameplay budget changes.

## Explicit profile and commands

Use a fresh isolated checkout/output with the normal pinned dependencies already
fetched and the construction candidate produced by the unchanged tracked
`tools/build_cityworld_terrain.py --profile construction ... --build` workflow.
`CITY_NATIVE_JAR` and `CITY_NATIVE_SHA` must come from that successful source
build receipt. Export `GITHUB_SHA` as the exact checkout commit for local use;
hosted Actions already supplies it. Do not reuse a failed or previous world as a
new fresh run.

From `addon/`, the common arguments are:

```bash
profile=(
  --no-daemon
  -PwithoutSociety=true
  -PcityProviderPreview=true
  -PcityConstruction=true
  -PcityDevelopmentCompatibilityProof=true
  "-PcityTerrainJar=$CITY_NATIVE_JAR"
  "-PcityTerrainSha256=$CITY_NATIVE_SHA"
  -PfullPackRuntime=true
  -PtransportRuntime=true
  -PcityPreviewRun=development-compatibility
)
```

Execute and verify the two original native component tests first:

```bash
./gradlew "${profile[@]}" \
  '-PgameTestFilter=(freshAbsentDevelopmentOwnerKeepsFullOriginalShopAndExactReservations|dependencyChangesPreserveSavedDevelopmentAndStructuralPolicies)$' \
  :test :compileCityProviderJava :compileGameTestJava \
  :verifyGameTestRuntimeIsolation :runGameTestServer
python ../tools/verify_city_development_compatibility.py components \
  build/gametest-development-compatibility/gametest-results.xml \
  --source "$GITHUB_SHA" \
  --receipt build/gametest-development-compatibility/component-proof.json
```

Generate and verify the actual nonphysical native city world:

```bash
./gradlew "${profile[@]}" :runCityProviderNative
python ../tools/verify_city_development_compatibility.py native \
  build/city-provider-native-development-compatibility/city-development-compatibility-native-result.json \
  --world build/city-provider-native-development-compatibility/world \
  --source "$GITHUB_SHA" --native-sha "$CITY_NATIVE_SHA" \
  --components-xml build/gametest-development-compatibility/gametest-results.xml \
  --receipt build/city-provider-native-development-compatibility/city-development-compatibility-native-proof.json
```

Preserve a fresh-result and saved-byte evidence export before reopen, as the
workflow does. Never use that export as the fixture world. Then start a second
server JVM using the same original directory:

```bash
./gradlew "${profile[@]}" -PcityDevelopmentCompatibilityReopen=true :runCityProviderNative
python ../tools/verify_city_development_compatibility.py native \
  build/city-provider-native-development-compatibility/city-development-compatibility-reopen-result.json \
  --world build/city-provider-native-development-compatibility/world \
  --source "$GITHUB_SHA" --native-sha "$CITY_NATIVE_SHA" \
  --components-xml build/gametest-development-compatibility/gametest-results.xml \
  --reopen \
  --original ../work/evidence/development-absence-fresh/city-development-compatibility-native-result.json \
  --receipt build/city-provider-native-development-compatibility/city-development-compatibility-reopen-proof.json
```

`.github/workflows/modern-city-overhaul.yml` contains the complete export and
failure-retention steps in `native-development-absence`. It retains the source
build receipt/log, exact constructed JAR, unchanged construction source manifest
and patch, original provider lock, actual native component XML, component logs/crashes, fresh
saved-byte export, both native result/proof files, native logs/crashes, and
original saved owner files. The observer does not copy, replace, or regenerate
the input world on reopen.

For a downloaded artifact, check the retained JAR size/SHA-256 against
`hg-terrain-build.json`, then check its `Implementation-Version` and `Build-Commit`
against the retained source manifest before using it for a local profile run.
The ordinary Gradle profile performs the same selected-file SHA and source
identity admission. Retaining the JAR makes that review possible without a new
fork build; a receipt alone is not a copy of the tested binary.

## Strict evidence boundaries

The new reader requires the exact construction fork version and loaded JAR
SHA-256, exact source commit, actual Society absence, native external cities on,
native external construction off, the version-2 `cities` policy, and no active
HG modern-world/infrastructure owner. The four physical saved owner files and
their backups must also be absent.

A native result becomes passing only after the existing `NativeStopEvidence`
hook observes successful native server shutdown. The reader checks the actual
`level.dat` and original country/city/provider owner bytes against that final
receipt. It checks the original nine native chunk measurements, shifted support
planes, native road clearance, and generated block fingerprint.

The observer hashes the actual final two-case XML. The independent reader
requires exactly both successful native cases, with no missing, duplicated,
extra, failed, skipped, or wrong-fixture case. Reopen binds the exact fresh
result bytes, unchanged component XML, same world path and seed, different JVM
identity, same saved geometry/provider policy, and the same actual block and
chunk observations. Neither compilation nor Gradle's success banner can satisfy
these checks.

Reader unit tests use explicitly fabricated parser inputs to exercise rejection
contracts. They are not native acceptance evidence. The new hosted job must
execute all three native phases before this compatibility gate can be reported
as passed.
