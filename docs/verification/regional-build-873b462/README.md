# Final integrated regional build at the native-tested source

Clean source `873b462c92112775f69389ed7e5d1cd66af5e5b1` completed the full
ordinary build and actual addon archive inspection. All **1,712 tests across
341 classes passed**, with zero failures, errors or skips. The original test
task executed in a fresh ordinary-test output directory. The build completed
in 38.344 seconds, retaining Gradle's normal compilation cache behavior.

Production, baseline GameTest, CityWorld provider, storefront and regional
fixture source sets qualified their compilation tasks. The baseline GameTest
profile deliberately excludes Food holders; their separate focused compilation
and two actual native passes at this exact source are retained in
[the livestock evidence](../regional-livestock-native-873b462/README.md).

The actual addon archive passed the unchanged strict inspector, including its
pinned native Wukong runtime, source archive and provenance. Its SHA-256 is
`a8c53019413843cca5ece8fb3223cbf91339651799b7c14e8d3caa78c941a476`, identical
to the earlier fc4e9d9 artifact because subsequent changes affect diagnostics,
fixtures and documentation rather than production source.

This build does not qualify generated regional commissioning, full freight
journeys, recurring non-food intake, roadside recovery or process restart.
The source manifest, original JUnit XML archive, command, summary, complete
compressed build log and exact launcher inputs are retained with SHA-256 hashes.
