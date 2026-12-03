# Timber control diagnostic — one local non-reproduction

The one approved fresh, unfiltered full-modern native run passed **746/746**
tests with exit 0. The original timber case passed in **1.469 seconds**.
There were **zero `HG_TIMBER_POST_CONTROL_FAILURE` observations**. This is a
non-reproduction of the canonical failure, not a demonstrated cause or repair.
The new observer's failure branch was not exercised at runtime.

## Exact source and execution

| Item | Recorded value |
| --- | --- |
| Diagnostic commit | `ccaea2ab7bdb33264cefdb16c2471a7d3120c697` |
| Diagnostic tree | `312deffa3d1f41b7531845b27c20d925f16434ee` |
| Exact parent | `0af83d5b4d257212cba9ea43060d36f7b6908955` |
| Changed source | Only `NativeSocietyTimberGameTests.java`, 128 added lines, no deleted lines |
| Diagnostic target SHA256 | `d093982735736649e77e642cb2d433d100c393849f77ba3f69c685e7431d4f85` |
| Original XML SHA256 | `2a3eef3bf7379a1fbfdce6d22c6b1a77e70697dacfbab9b3e5a960d7678740b8` |
| Complete original log SHA256 | `be2d3464e93e931c15c23d61960af2df878fb9d6605c5b72d50fb8f70f5ce361` |
| Final execution receipt SHA256 | `ec4c334751b22b42b8132544ba90fdf30c92cb1937901eaf7a1c1d064fc53187` |
| Profile | Full pack + cities + transport, Society present |
| Local execution | 1,536 MiB game heap, two active processors, one Gradle worker; no test filter |
| Run count | Exactly one fresh game run; no retries |
| Reported build elapsed | 7 minutes 7 seconds |

The actual game world directory did not exist before launch. `GITHUB_SHA` was
the diagnostic commit, not the parent canonical commit. Source hashes were
checked before and after execution and remained identical, with no tracked
source modifications. This is a local reproduction attempt using the previously
approved local settings; it does not reproduce the original hosted JVM settings.

All 49 original assertion calls and every original source line remain verbatim
and in order. The original 1,000-tick GameTest limit, 950-tick internal limit,
100-observation replacement/no-replay interval, native movement/chopping checks,
economy, custody, and callback assertions are unchanged. No production source,
readiness/eligibility rule, timer, native tick, navigation, or state-repair change
was made.

## Failure-only observation boundary

Each of the two original post-control grant assertions is enclosed in a catch
of its original `GameTestAssertException`. Only after the assertion throws does
the bounded observer run, before the existing `finally` restores the body.
Observer errors are swallowed and the exact same original exception is rethrown.
The original failed grant prepares the first control; the actual native
hand-replacement callback is registered only after that grant succeeds.

The observer reads the existing SavedData carrier, native fields, current path,
running-goal identities, and bounded cached data. It avoids initializing Society
service accessors and reads the raw damage fields instead of calling the
lazy-expiring damage-source getter. It performs no goal admission, navigation,
lease evaluation, owner/entity lookup, terrain query, or chunk load.

Its limitations are explicit: full eligibility is not re-evaluated; raw power
candidates do not establish active suppression/phasing; active tournament arena
and summoner ownership are not resolved; cached scans are bounded and report
their limits. The source and transitive getter purity were independently reviewed.
That review and successful compilation do not claim that a failed runtime
snapshot was captured.

## What the result establishes

The three original timber output observations occurred at elapsed native ticks
211, 360, and 500, at world ticks 12,758, 12,907, and 13,047. The recorded body
position and output intervals match the prior failed canonical run, whose
recorded world ticks were 13 later. These are observations, not a time, AI,
navigation, or service-identity explanation. No failed guard was observed.

The [canonical original evidence](../phase7-canonical-0af83d5b/README.md)
retains its **745/746** modern result and unresolved commissioning failure.
This isolated diagnostic pass does not replace that result or establish
Phase 7 acceptance. The diagnostic implementation remains isolated from the
canonical source.

The directory retains the complete original native XML and losslessly compressed
log, exact diagnostic patch and executed source, original pre/post source proof,
independent review, and complete compressed native getter audits. The first
compile's diagnostic-only package qualification error and the corrected 17-second
successful compile are both retained. The pre-run source receipt's zero-game
counter describes preparation; `receipt.json` records the one completed run.
