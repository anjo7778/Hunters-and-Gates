# Actual native runtime ownership of CI regressions

Exact2eb229bef059027da2686f1f9aac63c9ced206ca run48526039351 passed
all four original modern failure controls in the real city/transport profile.
Its separate full-pack baseline executed11 native cases, all passing, then
failed the exact-count gate because two expected transport-only holders were
not compiled in that profile. addon/build.gradle intentionally excludes
NativeSocietyRegionalFreightJourneyGameTests and NativeRegionalRecoveryGameTests
when transportRuntime is false. This is a demonstrated workflow/profile error;
the original hosted job remains failed and is not relabeled as a13-case pass.

The required hidden-bus and public-leather cases now execute in the already
mandatory modern failure-control job with cityRuntime and transportRuntime,
alongside its seven original cases and two new endpoint rejection controls.
That job requires all11 exact names once, zero failure/error/skip. The original
baseline retains all11 available cases and its original runtime, assertions
and deadlines. No case is waived and no pass is inferred from the move.
Original XMLs and completed four-case receipt are byte/hash pinned here.

The quarry/source changes currently under development were not staged with
this isolated CI configuration correction. New CI execution is still required.
