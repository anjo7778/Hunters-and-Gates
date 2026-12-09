# Regional outer-lane transfer: actual build and ordinary tests

Clean source `d2771e8bb7e3565c53c030c968bd3891ae9be61a` completed the
original integrated build in 137.706 seconds. All **1,696 tests across
340 classes passed**, with zero failures, errors or skips. Main production,
GameTest, CityWorld provider, native storefront and native regional freight
source sets compiled. The test task was executed, rather than reused from
a prior test-output directory.

The actual addon archive also passed the original strict inspector,
including its pinned native Wukong runtime, source archive and provenance.
Its SHA-256 is
`17fa104b561b453dd968df5ab7d3c517e50efa288c8399115d58790d0cdc7f7e`.

The new ordinary tests cover immutable legacy-route selection, original
northern/eastern/western lane coordinates, the partial last row,
three-dimensional 24-block boundaries, deterministic selection, foreign
docks, and outbound/return courier decisions. Compilation and ordinary
tests do not establish an actual generated-world delivery, population,
industrial chain or crash-recovery pass.

`summary.json`, the actual JUnit archive, complete compressed build log,
source/runtime manifest and exact launcher inputs are retained here.
`SHA256SUMS` binds their unchanged bytes.
