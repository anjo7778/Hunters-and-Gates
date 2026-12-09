# Regional native integration: ordinary build and test record

## Verified result

The original Gradle production compilation, complete GameTest Java compilation,
native storefront/workshop fixture compilation and **all 1,621 ordinary JUnit
tests passed**, with zero failures, errors or skips across 331 test classes.

The exact execution source was
`c5c4f8db0215b308fef2b53767b70ea4630eb673`. The source remained unchanged during
the 102.421-second command. This source includes the original native
Food/CityLife/Transport custody bridge, construction bamboo/stick integration,
native workshop admission, stopped-carrier handoff checks and native final
docking. `summary.json` records the before/after source and actual report counts.

The separate focused domain/NBT command passed **238 tests**, with zero failures,
errors or skips, at `3d4eacf1`. Its original source and dependency hashes are in
`domain-manifest.json`; these results overlap the full suite and are not added
to the 1,621-test count.

## Retained evidence

| File | Contents |
| --- | --- |
| `command.json` | Exact original Gradle invocation, working directory and execution source |
| `summary.json` | Exit status, elapsed time and original JUnit totals |
| `gradle.log.gz` | Complete successful compilation and test output |
| `junit-1621.tar.gz` | All 331 original JUnit XML reports, including every test case |
| `source-manifest.json.gz` | Exact committed source/resource hashes and actual original runtime mod hashes |
| `domain-summary.json` | Focused original domain/NBT result |
| `domain-manifest.json` | Exact focused source and original mapped-Minecraft dependency identities |
| `preflight-failure-summary.json`, `preflight-failure.log.gz` | Earlier root-checkout preflight refusal while its pinned runtime dependency directory was absent |
| `checksums.json` | SHA-256 of each retained evidence payload |

## Original runtime and preparation

The command used Java 21, Gradle 9.2.1, the pinned NeoForge 21.1.259 runtime and
the project's unchanged `fullPackRuntime`, `cityRuntime`, `transportRuntime`
and `cityProviderPreview` profiles. `CI=true` selected ModDevGradle's existing
official binary-patched compilation mode, as in the repository's CI; it did not
replace production code with mocks or change dependency pins.

The initial checkout lacked its ignored runtime dependency directory. Its
original hash-checking preflight rejected GeckoLib before compilation. The
retry pointed that directory at the already prepared original pinned jars;
`verifyPinnedDependencies` then passed. A local Maven cache supplied exact
original JUnit/DevLaunch artifacts after network preparation. The repository's
build files, versions and test filters were unchanged by that preparation.

For an environment with the original dependencies available through its normal
repositories, the equivalent project command is:

```sh
CI=true ./gradlew --no-daemon --console=plain --max-workers=2 \
  -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  -PcityProviderPreview=true \
  compileJava compileGameTestJava compileCityStorefrontTestJava test
```

## Claim boundary

These are completed production compilations and executed ordinary tests. The
GameTest and native fixture sources were compiled, not counted as gameplay
passes. They do not prove native crop growth, generated premises, walking,
vehicle motion, accident tow, loaded-world primary saves or independent process
reopen. Those require their own actual native execution records.

The later original crop-chunk checkpoint, full regional native observer and
native household/civic admission continuation are not retroactively qualified
by this source-specific run. Each later native or full-suite result must retain
its own execution source and original outputs.
