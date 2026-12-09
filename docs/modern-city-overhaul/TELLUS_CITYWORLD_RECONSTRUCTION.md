# Tellus / CityWorld candidate recovery

The requested unpublished `869774c3e` was reported to exist only in
`/workspace/scratch/775b5696924c/hunters-and-gates`. That Linux execution environment
is unavailable to this Windows chat, no corresponding GitHub commit exists, and the
original ChatGPT history API is rate limited. The user authorized reconstruction
against `feature/modern-city-overhaul` when recovery is unavailable.

This replacement starts at `f513e81628f9a1e54fcd0eda7e7c41b83f4096c7`.
It is **not the recovered original commit**, and the missing original diff and CI
branch names have not been verified. Existing country-aligned construction,
Tellus native lifecycle forwarding, protected construction masks, furnished native
buildings, road/facility/rail owners and the pinned GPL source recipe are retained.
No claim is made that unknown changes from the Linux commit have been reproduced.

## Acceptance work

The candidate adds test-only observations of actual JVM uptime and level-load time
at the native `ServerStartedEvent`. It does not change generation or native timing.
`tools/run_city_construction_pair.py` starts the original native construction gate
with a new world and empty per-run Tellus dataset cache, verifies real construction
and final shutdown through the original independent reader, then starts a new
process on that exact saved world with the populated native cache. The same source,
rebuilt generator hash and native fixture bounds apply to both runs. It preserves
raw logs, saved owners, original results, dataset fingerprints and measurements;
a failed process, missing evidence or failed independent reader cannot pass.

These are **dataset-cold fresh-world** and **dataset-warm saved-world** startup
benchmarks. They do not flush the OS page cache, prove a cold network/CDN, compare
equivalent fresh-world workloads or establish a speedup. JVM-to-server-started and
whole-process durations are reported separately. Existing construction deadlines
remain unchanged. The thirty-minute outer runner bound includes Gradle/bootstrap;
it does not enlarge the twenty-minute native fixture contract.

Replacement CI branches (not alleged original names):

- `ci/tellus-cityworld-construction-20261209`: native country binding, full physical
  construction/save-reopen/straight-road bus with NPC, combined native and rendered
  terrain checks, and the startup pair.
- `ci/tellus-cityworld-infrastructure-20261209`: existing provider, Roads movement,
  furnished building access, facilities/save-reopen, furniture/native storage,
  optional-mod absence, JVM and Python regressions.

The new workflow retains the existing assertions/readers and pinned upstream source
and uses Ubuntu 24.04 runners. Both branches reference the candidate commit; they
are acceptance branches, not production releases. Failed artifacts remain retained.
All native results are pending until their actual runs and independent readers pass.

## Publication boundary

Open a draft PR targeting `feature/modern-city-overhaul`. Do not merge main, publish
a release or activate a managed player instance. Keep Dev003–Dev006 and all user
saves intact. Prior source-specific results remain historical component evidence,
not acceptance for this replacement. Full construction, same-world reopening,
infrastructure compatibility and cold/warm startup checks must all pass before this
reconstruction task can be described as complete. Unknown original changes remain
explicitly unverified until the original summary/diff is recovered or supplied.
