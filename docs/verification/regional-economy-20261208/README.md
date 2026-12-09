# Regional replenishment verification — December 8, 2026

**Candidate production and test source:**
`37485d96e6e6441639d53f8016d3a32d80199ada` on
`feature/complete-regional-economy-20261208`, draft PR #322.

The authenticated GitHub upload represents that local commit as
`bb0f7727875ffe44c09c3b45ba4eee79eaaa0dbb`, with the identical content tree
`c2d61795156e99de54ee707e30675e0f6955cdb8`. Commit metadata differs because
the connected publisher supplies its own author and timestamp. Original test
reports retain the local source identity; this is an exact tree mapping, not
a new hosted execution. See [publication-source-map.json](publication-source-map.json).

The final run compiled fifteen original project source files directly from this
Git commit and executed their real JUnit domain tests. It passed **71 tests with
zero failures, errors, skips or aborts**. The committed files were not replaced
by stubs. Later documentation/evidence commits do not change those tested Java
files. See [the implementation and remaining scope](../../REGIONAL_ECONOMY_REPLENISHMENT.md).

## Original executions

| Execution | Production source | Selected cases | Passed | Failed |
| --- | --- | ---: | ---: | ---: |
| Original economy/supply baseline | `6e054fa9dfae102183d324e1cd6654c2df6be973` | 55 | 55 | 0 |
| New supplier controls on original production | Same baseline plus the new supplier test | 64 | 58 | 6 |
| Initial replenishment regressions on original production | Same baseline plus the initial replenishment test | 6 | 3 | 3 |
| Final candidate, including mixed distributor case | `37485d96e6e6441639d53f8016d3a32d80199ada` | 71 | 71 | 0 |

The initial six replenishment regressions were selected alone for their failing
baseline run. The final version adds the agricultural-center parameter, giving
seven replenishment cases. The final 71 therefore comprise the original 55,
nine supplier cases and seven replenishment cases.

The supplier baseline demonstrates registration-order selection, failure to
skip unavailable source premises/drivers and reservation despite having no
operational supplier. The replenishment baseline demonstrates production using
capacity already promised to freight, reciprocal understocked-warehouse orders,
and upstream buying of a retailer's ordinary menu stock. Those original failures
are retained, not counted as passes or relabeled as candidate executions.

[verification.json](verification.json) indexes all four executions. Original
compiler/test commands, logs and JUnit XML are kept in their respective
directories. The `provenance.json` files hash the retained frozen input sources
and verify their bytes against the named Git commit. New tests absent from the
baseline commit are explicitly identified and preserved alongside those reports.
The original runner manifests retain their original source labels.

## Runtime and dependencies

The host had OpenJDK 21.0.13.1 with the `jdk.compiler` module, but no `javac`
launcher or `ct.sym` release metadata. The original baseline attempt using
`--release 21` failed for that reason; its `compile-command.json` and
`compile.log` remain in `baseline/`. Compilation then succeeded with the actual
Java 21 compiler module and `-source 21 -target 21`; the successful baseline
command/log use the `compile21` prefix. Subsequent runs use that same working
compiler invocation.

Dependencies are the versions declared by the project: Gson 2.10.1 and JUnit
Jupiter 5.11.4, supplied by JUnit Platform Console Standalone 1.11.4. Downloads
from Maven Central matched its published SHA-1 checksums. Their source URLs,
sizes and retained SHA-256 hashes are in [dependencies.json](dependencies.json).
Candidate execution verified those SHA-256 hashes before compilation. Original
CityLifeState and CityLifeCodec were included as the supply-domain dependencies.

The repository's normal Gradle command, after its required dependency setup,
remains:

```bash
./gradlew --no-daemon --max-workers=2 :test --tests 'com.huntersandgates.food.economy.*'
```

Run it from `addon/`. The recorded execution used the real standalone compiler
and JUnit commands retained here, not Gradle; this command is a reproduction path
for an equipped checkout, not a claimed Gradle pass.

## What passed, and what still needs native evidence

The candidate demonstrates original-domain stock and money conservation,
capacity reservation, deterministic operational supplier choice, preservation of
issued cargo, peer/upstream surplus rules, returned-container supply and repeated
production-to-retail purchases across a codec reload. The existing multi-good
freight-capacity regression from the earlier PR increment also passed.

These are domain fixtures with explicitly granted work/arrival gates. They do
not establish native crop growth, courier docking/navigation, generated-city
delivery, an intercity transport route, a Minecraft process restart or
cross-save crash recovery. Full-addon Gradle compilation, native and rendered
execution, optional-mod compatibility and combined acceptance remain separate
requirements. This evidence does not merge the branch, publish a release or
activate the managed pack.
