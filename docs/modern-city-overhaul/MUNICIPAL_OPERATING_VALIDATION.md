# Operating municipal utilities — earlier manual-supply validation receipt

Recorded 2026-12-08 (America/Toronto). This preserved receipt qualifies only the earlier manual-supply implementation at the exact source below. [MUNICIPAL_OPERATING_UTILITIES.md](MUNICIPAL_OPERATING_UTILITIES.md) now describes a later autonomous supply and recovery continuation; these earlier results and limitations must not be transferred to that later source. This receipt does not qualify a combined city release.

## Exact source

| Identity | Value |
|---|---|
| Tested local commit | `3d481e7585b541a8a96847a1025f4657e10f4a7a` |
| Published code commit | `24e3687b02db600b2f7ae806e045a013f8dcdaf5` |
| Complete Git tree shared by both | `bed21b0358d406306fc1caa341767f849f880fe0` |
| Prior essential-power head | `25d9fa7d39d2c9dd6fa4c259c3a6092796008273` |
| Unchanged parent branch head (#323) | `357f4cf53e19a660524e4857a07af711a38751a8` |

The local and published code commits have different commit metadata and identical complete trees. The native launches recorded the tested local commit through `GITHUB_SHA`. The subsequent receipt commit changes documentation and evidence only. Results below apply to that exact code tree; they are not borrowed from the parent PR or earlier snapshots.

## Results

| Gate | Observed result |
|---|---|
| Complete Gradle `:build` task in the selected pinned-runtime profile | Passed, exit 0 |
| Complete JUnit suite | 1,058 tests in 255 suites; 0 failures, errors or skips |
| Production, client-test and GameTest compilation | Passed |
| Fixture watchdog | All 5 separate-JVM checks passed |
| Support-column verifier | Valid cellar and 6 corrupt/bounds controls passed |
| Society-present runtime isolation | 249 GameTest holders linked |
| Selected Society-present native municipal cases | Exactly 19 selected methods passed; 0 failures, errors or skips |
| Society-absent runtime isolation | 160 GameTest holders linked |
| Selected Society-absent native cases | Exactly 6 selected methods passed; 0 failures, errors or skips |
| Native shutdown, both profiles | All dimensions saved, server stopped, exit 0 |

The original XML files were parsed independently after execution. Each native method set and count matches its explicit selection manifest. The JUnit total was independently recomputed from all 255 original XML files. Every committed log/report was checked against its SHA-256 digest.

The present profile registered 1,156 tests and executed the selected 19. The absence profile registered 608 and executed the selected 6. Those numbers must not be reported as full native-suite passes.

The exact present runtime profile was `pack-no-cities-no-transport-society-legacy-city-provider-no-tacz`; the absent profile was `pack-no-cities-no-transport-no-society-legacy-city-provider-no-tacz`. The existing `fullPackRuntime` switch does not enable the separate city/transport groups, preview provider or TACZ candidate. Lost Cities, Automobility, MTR, Simple Planes and the optional CityWorld/Tellus/native civilization/construction/architecture/furnishings profiles were not active. City and transport APIs remained compile-only dependencies; the `legacy-city-provider` label does not establish that Lost Cities was loaded. The complete build and selected native results therefore do not qualify those combined runtime profiles.

## What the selected native tests establish

The generation fixture burns actual finite native furnace fuel with ordinary smelting input and ticks, observes recipe output and exhausted fuel, interrupts individual substations, and checks residential lamps and replacement blocks. It checks commissioned/public ownership, native ticking availability and the inability of an old saved observation mask or forged lit state to restore exhausted generation. The complete enrolled fixture includes both original house reservations: fourteen endpoints, thirteen consumers and twenty-two allocated units including the pump reserve.

The service fixture exercises an actual paid retail purchase and ordinary medical payment/healing, each consuming one clean-water level and producing one sewage level. Unpaid, duplicate-day and unavailable-service attempts retain their resources. It covers alternate ordinary clinic selection and pump-outage denial. Service code rechecks mutable eligibility and balances after callback-capable native vessel changes and before charging.

The waterworks fixture starts with actual empty tanks and collectors, then exercises finite service reservation and rollback, bounded rain filtration, charcoal consumption, sewage recycling/disposal, pump/meter interruption, full-sewer denial, the last available clean/sewage level, same-tick processing guards and native state codecs. Existing courier, bucket exchange, rain and dry-repair regressions remain in the selected run.

Template/policy cases cover both reserved houses and rejection of a third, supported building kinds and all four orientations, actual authored equipment positions, preserved rooms and old saved geometry, district isolation, and optional-owner policy behavior. The absence profile executes the six common template/policy cases without Hunter Society; it does not execute Society-owned service behavior.

## Reproduction and original artifacts

Toolchain: Eclipse Temurin **21.0.13.1+2**, Linux x64; pinned Gradle **9.2.1**. The official JDK archive URL and verified SHA-256 are recorded in the machine-readable summary. Pinned runtime dependencies were verified by the existing build task.

From `addon`, the build command is:

```sh
./gradlew --no-daemon --no-parallel --max-workers=2 -PfullPackRuntime=true :build
```

For native runs, use the same Gradle flags and `:runGameTestServer`, supply the exact `-PgameTestFilter=` expression from the relevant selection JSON, and set `GITHUB_SHA` to the checked-out source identity. The absent profile additionally uses `-PwithoutSociety=true`. The summary preserves the actual command arrays, filters and environment source identity used in this execution.

A temporary launcher supplied the execution environment's configured proxy and existing system Java truststore, retaining TLS verification. A separate Gradle cache avoided another conversation's live locks. No tracked build configuration, dependency pin, ordinary clock or test budget was changed for the final run.

All portable artifacts are in [docs/evidence/municipal-operating-utilities](../evidence/municipal-operating-utilities):

| Artifact | Contents |
|---|---|
| [validation-summary.json](../evidence/municipal-operating-utilities/validation-summary.json) | Source identities, results, commands, toolchain, file sizes and SHA-256 digests |
| [build.log](../evidence/municipal-operating-utilities/build.log) | Original complete final build output |
| [native-present.log](../evidence/municipal-operating-utilities/native-present.log) / [native-absent.log](../evidence/municipal-operating-utilities/native-absent.log) | Original final native launch, test and save/shutdown output |
| [native-present.xml](../evidence/municipal-operating-utilities/native-present.xml) / [native-absent.xml](../evidence/municipal-operating-utilities/native-absent.xml) | Original native result XML |
| [native-present-selection.json](../evidence/municipal-operating-utilities/native-present-selection.json) / [native-absent-selection.json](../evidence/municipal-operating-utilities/native-absent-selection.json) | Exact expected method sets and filters |
| [junit-original-xml.zip](../evidence/municipal-operating-utilities/junit-original-xml.zip) | All 255 original, unmodified JUnit XML files |
| [junit-manifest.json](../evidence/municipal-operating-utilities/junit-manifest.json) | Per-suite counts and original XML digests; match ZIP entry basenames to original execution paths |

Earlier environment/setup failures, the first incorrect native-filter selection and results from earlier source snapshots remain separate diagnostic evidence. They are not substituted for these exact-source results. Original native worlds remain in the execution workspace; they are not part of this compact portable receipt.

## Acceptance boundaries

These are controlled native fixtures and component/regression tests. They do not demonstrate a rendered generated-city traversal, a new-process restart/rejoin, city-scale performance, the entire registered native suites, autonomous supplier procurement in the added districts, or combined acceptance of parallel workstreams. The new district utility-repair path reuses existing crew/material machinery; this selection does not independently demonstrate an engineer completing that new district journey.

Physical generators, local conductors, transformers, service panels, tanks and valves are implemented within reservations. Connections between separate properties remain logical same-city links. Existing saved layouts retain their original policies. Destroyed furnace and inventory block entities still require manual replacement; residential water allocation does not introduce a household hygiene simulation.

Keep PR #327 draft pending reconciliation with final CityLife, recovery, functional-building, regional-economy and integration sources and the combined acceptance gates in the coding handoff. This receipt authorizes no main merge, release, installed-pack activation or player-save modification.
