# Sans Authority/God validation

This page preserves the earlier validation record and its original counts.
The [December 3 continuation](continued-validation.md) records the integrated
tree, the later full Python regression, and two additional native acceptance
cases. Its results do not retroactively change the historical run below.
The later [native inventory correction](continued-native-inventory-fix.md)
records a separate full-suite regression and the verified fixture repair.
The [third hosted round](continued-hosted-third-round.md) preserves both complete
passing workflows on the preceding source without erasing that local failure.
Current source and required CI gates are tracked in
[draft PR #196](https://github.com/anjo7778/Hunters-and-Gates/pull/196).

Gameplay source: `6198a7584069e0c2f9603b5dad0117db08b4f550`, based on the
separate integration branch at `ba834946de63adba2d929dbf4ba7d1e4f60ea379`.
Later provenance and review-document commits do not change the tested Java.

## Completed checks

| Check | Result |
|---|---|
| Java unit suite | 579 tests, zero failures, errors or skips |
| Focused native suite with the full mod pack loaded | 22 tests, zero failures, errors or skips |
| Production and native test compilation | Passed |
| Client test compilation | Passed |
| Development JAR assembly | Passed |
| Asset provenance tests | 13 tests passed |
| Packaged assets and notices | 79 records verified against the actual JAR |
| Canonical source generation | Passed with no stale outputs |
| Whitespace validation | Passed |

The actual native report is [native-focused.xml](native-focused.xml); the
machine-readable scope and counts are in [results.json](results.json).

The 22 native checks exercise real fragment rejection and final checkpoint
transactions, world-data migration and quarantine, earned menu state, the four
newly reachable techniques, protection/target loss, damage budgets, payment,
cooldowns, upkeep, portal travel, sanctuary admission, live restraint progression
and the Command weapon requirement. The Command check proves a damaging bare-hand
attack cannot satisfy a weapon objective, while an actual registered weapon can.

Qualification setup deliberately discloses synthetic previous Master evidence
and previous trial-room witnesses. It then uses the actual native Soul Warden
selection, physical fragment delivery and consumption, world journal and final
checkpoint APIs. God ability fixtures use the actual quest start/observe/claim
path over ordinary server ticks with synthetic server observations, followed by
a separate Ascension checkpoint. No production grant Boolean is introduced.

## Limits

Local attempts at the complete unfiltered native suite did not produce a final
report. One terminated with exit 137; another lost its execution session before
completion. Neither is counted as a pass. The normal full-pack CI gate remains
required. The focused selector below is opt-in and does not change that gate.

Client test compilation is not rendered client execution. Full Authority and
Ascension playthroughs, naturally earning every God quest objective, final
cinematic presentation and crowded-combat balance are not established by these
fixtures. The separate Motion Lab timeline has not been ported by this change.

## Reproduce focused native checks

Prepare the repository's pinned runtime dependencies and reviewed Wukong source
as required by its ordinary build instructions. From the repository root:

```bash
cd addon
./gradlew --no-daemon --max-workers=2 \
  -PfullPackRuntime=true \
  -I ../docs/verification/sans-authority-god/focused.gradle \
  :test :compileClientTestJava :runGameTestServer :jar
```

The run uses a bounded native JVM heap and the existing test-only name selector.
An empty selection is an error; it cannot silently succeed with zero tests.
Require the XML report with all 22 selected cases, not just a Gradle exit status.
For unfiltered native acceptance, omit the focused init script.
