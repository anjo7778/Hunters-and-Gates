# Ordinary integrated build at e0b17f3

Clean source `e0b17f329afabd901020aa83c3b2ecfedc954ad2` completed the original
integrated Gradle build and strict addon archive inspection. The original
JUnit XML records **1,712 tests across 341 suites**, with **zero failures,
errors or skips**. The launcher exited zero after **83.226 seconds** and
reported the same clean source afterward.

The retained command includes production, GameTest, CityWorld provider,
storefront and regional-fixture compilation, the ordinary `:test` task with
`--rerun`, and `:jar`. This is ordinary build/test evidence and fixture
compilation, not native restart execution. The separate original e0
[livestock attempt failed overall](../livestock-restart-e0b17f3-failed/README.md)
after its first process and did not run recovery.

The actual addon archive is `huntersgates-0.6.0-alpha.5.jar`, **21,735,260 bytes**,
SHA-256:

```text
a8c53019413843cca5ece8fb3223cbf91339651799b7c14e8d3caa78c941a476
```

The original summary retains the strict archive inspector's checks of the
pinned native Wukong runtime, source archive, licences and provenance. An
independent read-only retention check verified the actual outer JAR hash and
size and recorded all **5,034 entries**, including **3,437 class entries**, in
`addon-archive-manifest.json.gz`. The full JAR is not duplicated in this
compact evidence folder.

## Source attribution and retained inputs

The original source manifest binds source tree
`05f9c9f24c41519bf72f8a8a01605908bb72ff37`, **4,271 source/input files**, and
**28 runtime artifacts**. All listed original file sizes and hashes were
independently checked in the frozen e0 execution checkout. The separate
native preparation manifest, retained with the failed attempt, also binds
its 5,825 compiled classes/resources and exact dedicated-server launch.

Production Java and ordinary JUnit sources are unchanged from e0 to
`005fb13544fb863a969135554950bb41fa6add3c`; the exact path-scoped comparison is
retained in `source-comparison.json`. The Python checker tests did change
from 25 to 30 and were separately rerun at 005. **The 1,712-test JUnit result
in this folder remains attributed to e0.** It is not relabelled as a build at
005. Later native and Python checks have their own evidence.

The folder retains the original command, summary, compressed full Gradle log,
original JUnit XML archive, compressed source and JAR-entry manifests, and
the actual three launcher inputs. Each launcher input matches the hash in
the original command receipt. `captured-inputs.json` binds original paths,
byte sizes and uncompressed hashes; no raw ignored `.log` file is relied on.

The [read-only checker](check_retained.py) verifies these captured bytes and
independently recounts all original JUnit test cases and failure/error/skip
elements. Its deterministic output is retained in
[retention-checks.json](retention-checks.json). It runs no JVM or build:

```sh
python docs/verification/regional-build-e0b17f3/check_retained.py > /tmp/regional-build-e0b17f3-checks.json
cmp docs/verification/regional-build-e0b17f3/retention-checks.json /tmp/regional-build-e0b17f3-checks.json
cd docs/verification/regional-build-e0b17f3
sha256sum -c SHA256SUMS
```

`SHA256SUMS` binds every retained file except itself. All checksum-listed
paths are compatible with normal Git tracking. This evidence establishes no
generated regional freight pass, native recovery pass, interrupted-write
atomicity or power-loss guarantee.
