# Alpha 1 qualification record — source 90093053

**Result: not qualified for release.** This record preserves the actual outcomes
of [workflow run 48617724151](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48617724151).
It does not approve a main merge, publication or Test Studio activation. Later
source changes cannot turn this run's failures into passes.

The companion [machine-readable record](qualification-90093053.json) contains
the original artifact and file identities, all 328 JVM suite identities, all 57
selected native cases and their evidence classifications, original installed
process receipts, and the separate later legacy-class result. The original
downloaded artifacts were read without changing their contents. Every extracted
file was checked against its retained ZIP member, and the listed SHA-256 values
were recalculated.

## Exact source and candidate

| Identity | Value |
| --- | --- |
| Repository | `anjo7778/Hunters-and-Gates` |
| Source commit | `90093053751e85acca14901397538c73060998e0` |
| Source tree | `655c9fa95f2d9bd6a6c49d76697294cc6566ef60` |
| Workflow run | `48617724151` |
| Immutable build artifact | `16437804386` |
| Profile / addon version | `alpha1-awakening-v1` / `0.7.0-alpha.1` |
| Addon filename | `huntersgates-0.7.0-alpha.1.jar` |
| Addon size | 21,533,581 bytes |
| Addon SHA-256 | `d6cef110b14abf725391f5abaeef3ca1d78db96dba7c71ade7efedcdaa52c6e3` |
| Candidate descriptor SHA-256 | `7dc991dff66a55c06983dc8f701a0609da6e75b7fd0c9a55878d44dabde052d8` |

The original build console names the source, artifact ID, final archive size
and [artifact download](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48617724151/artifacts/16437804386).
The build identity, candidate descriptor, local-addon copy and main build JAR
agree. The candidate remains marked `prepared-not-accepted`, with 24 pinned
third-party artifacts and a new-world-only profile.

## Results by scope

| Scope | Original result | What remains unproved |
| --- | --- | --- |
| Build and supporting tests | Passed: 1,634 Python tests; 1,517 JVM cases in 328 suites, zero failures, errors or skips | Native gameplay, rendering and release acceptance |
| Installed packaged candidate | Two separate native dedicated JVMs passed startup, tick, save and same-world reopen | Ordinary 60-second watchdog behavior, player progression, client gameplay and Windows performance |
| Optional Society absence | Ten unchanged original legacy cases passed; runtime witness proved actual Society class absence | Alpha gameplay; Alpha itself requires Society |
| Original legacy class inventory | Failed before any case ran because the diagnostic filter was too large | All 170 cases at this source |
| Native Alpha component inventory | Failed and incomplete: five assertion failures followed by a native watchdog termination | A complete terminal 57-case result |
| Rendered development client | Failed at the actual evaluator interaction ray; strict reader rejected the failure receipt | Complete rendered journey, native travel/reopen and visual acceptance |
| Natural survival and Windows acceptance | Not demonstrated by these artifacts | Full required acceptance remains open |

### Build

The full original build console reports `Ran 1634 tests in 163.010s` followed by
`OK`. Independently parsing all 328 original JVM XML files gives 1,517 actual
testcase elements and zero failure, error or skipped elements. The suite header
totals agree. These are supporting build results; their count is not a count of
native gameplay tests.

### Actual installed two-process compatibility

The installed job verified the source-bound build artifact and installed the
actual packaged JAR plus the 24 pinned dependencies. The original tool used
NeoForge 21.1.259 and Minecraft 1.21.1 in a new normal seed-9 survival world.
The initial JVM, PID 2717, and reopen JVM, PID 2857, both exited with code 0.

The first process wrote a native command-storage witness, read it back, saved,
and shut down. The second process read the same witness without rewriting it,
then saved and shut down. Both original console logs contain the corresponding
native replies. The original receipt retains installer, JVM binary, launcher,
mod, tool, configuration and saved-owner identities. Its installed runtime was
disposable; the raw world was intentionally excluded from the uploaded artifact.
The receipt and original process logs remain available for review.

**This pass used `max-tick-time=180000`.** It therefore does not qualify the
ordinary `60000` ms watchdog. The later restoration of the ordinary limit needs
a fresh packaged-candidate qualification. Neither this startup/reopen exercise
nor its native storage witness represents a player survival journey, death and
recovery, ordinary singleplayer performance or Windows testing.

### Optional Society absence

Run `e58ad6fb-5cef-4b71-9ccc-5a884dfad4cd`, PID 3840, ran the original ten-case
inventory in the legacy profile with Society, cities and physical transportation
absent. The native XML contains exactly the ten expected names, no failures and
no skips. The original server log reports all ten required tests passed and a
normal GameTest-server shutdown. The strict reader reports a component pass.

The runtime witness records its stopped state, the loaded core mods, the actual
legacy profile and the three Society classes unavailable through each of the
test, production and context class loaders. It rechecked absence after testing.
This result does not remove Alpha's mandatory Society dependency or qualify the
reduced Alpha gameplay inventory.

### Native Alpha components: exact partial outcome

Run `4a4e871f-a883-4cff-91ff-2a682cfef4eb`, PID 3561, used the actual normal
seed-9 Alpha world and `NoiseBasedChunkGenerator`. The original preparation log
records 16 arena columns ready after 2,378 real ticks / 118,887 ms, followed by
the start of the selected 57-case component inventory.

The original source makes every selected test required, non-manual, non-flaky
and one-attempt, and runs ordered singleton native batches. The original log
enters the first **56** batches in exactly that selected order. Advancement into
each subsequent batch proves the preceding singleton terminated. There are
exactly five `HG_NATIVE_FAILURE` records. This yields the following diagnostic
reconstruction:

| Outcome | Count | Evidence |
| --- | ---: | --- |
| Selected | 57 | Original runner inventory and source |
| Started | 56 | Ordered single-case batch log; final active method in watchdog stack |
| Completed | 55 | Serial advancement into the next native batch |
| Completed successfully | 50 | 55 completed cases minus five original failures |
| Failed assertions | 5 | Named original failure records and partial XML |
| Started, no terminal outcome | 1 | First CityLife case interrupted by watchdog |
| Not started | 1 | Second CityLife case has no batch start |

Of the 50 successful component outcomes, **15 are directly retained in the
partial XML and 35 are inferred from serial batch advancement without a failure
record**. The distinction is preserved per case in the JSON. None is promoted
to a completed suite pass.

The partial XML is saved only when a failure occurs. Its last snapshot contains
20 cases: 15 passed and five failed. It does not contain later successful
outcomes. Conversely, the runner summary remains its initial `running`
snapshot, with zero finished batches and all outcome flags false. It was not
refreshed after every case. The record therefore uses the original logs and
source ordering to explain the partial progress rather than treating either
stale snapshot as a final count. There is no final `gametest-results.xml` or
`HG_ALPHA1_NATIVE_FINISHED` marker.

The five concrete assertion failures are:

| Original method | Observed assertion |
| --- | --- |
| `everyDeferredVesselRejectsSelectionAndBothLowerNativeAssignmentApis` | Complete capability, claim, inventory and legacy-progression preservation after the Soul Warden selector |
| `historicalDeferredNativeIdentitiesSurviveActualSaveLoadAndNativeReconciliation` | Historical Christopher Reed identity after actual player NBT restore |
| `historicalNpcSovereigntyRepairsOnlyItsOwnClaimAndRetainsCanonicalIdentity` | Resource, class, career and sovereign-record preservation during claim repair |
| `nativeEvaluatorCommitsOneInitialClassWithoutGrantingSystemOrProgression` | Actual awakening identity, inventory and reward marker after native player save/load |
| `nativeEvaluatorRejectsForgedOutOfRangeAndMissingStationActionsAtCommit` | The same native save/load preservation assertion |

The original 60-second server watchdog then stopped execution inside
`NativeSocietyCityLifeGameTests.playerGroceriesUseNativeInventoryStockAndOnceDailyPaidMedicalCare`.
Its stack reaches the original CityLife fixture constructor and a synchronous
`Level.getChunk` / `ServerChunkCache.getChunk` wait. The second CityLife method,
`staffedEquipmentCounterUsesOneRealLocalConsignmentAndNativeSettlement`, never
started. The first eleven Waystone component cases are among the directly
recorded XML successes, but that does not prove the full travel, generated-world
or release gate.

### Rendered client

Run `254c9bd1-1135-41ca-8b78-1d588ae7f6fc` was explicitly an **exact-source
development client**. Its build-binding receipt states that this client did not
execute the packaged candidate JAR; actual packaged-JAR installation was tested
by the separate installed job.

The native world reached the actual first Association and its native hub. The
receipt retains the correct generated owner, bound UUID and both physical
halves, including the upper native registry anchor. It saved `01-creation` and
`02-first-spawn` and recorded two of the thirteen required attestations. It then
failed at `interact with genuine evaluator` with the original error:

> An actual world block obstructs the native interaction ray

The extra failure framebuffer is diagnostic evidence, not a third successful
required frame. The run recorded no paid transactions and no native-menu travel.
The strict reader rejected the failure receipt; there is no rendered pass.
Natural progression was not claimed and human visual acceptance remained pending.

## Later changes and separate evidence

The later watchdog restoration (`60586010c`), expanded bounded CityLife terrain
preparation (`f2697da2a`), same-authenticated-profile evaluator restoration
(`8b1693c72`), native block-outline interaction correction (`3082eeb0a`) and
client-block synchronization (`e80874bde`) are **not qualified by this run**.
Their full source identities are retained in the JSON. The three original class
assertion failures likewise remain failures in this historical record, whatever
a later diagnosis or corrected fixture establishes.

There is separate, later evidence for the original 170-case legacy class
inventory at source `2b7446227099fd190bad1b2547addfcee43c87dd`: native completion
in 36.11 seconds, all 170 required cases passed, normal shutdown, and a passed
strict reader with zero extra, failed or skipped cases. Its original XML
SHA-256 is `e6945d0322c7c1285abe210d1d6922ee985251042f3ae8bb6ed0ee728652a40b`.
That XML, launch log and reader result were independently checked and are
identified separately in the JSON. This does not change source 90093053's
pre-execution filter failure or establish Alpha release acceptance.

## Retained archive identities

Paths below identify the retained downloaded files, not newly generated test
results. The companion JSON also hashes 39 individual supporting originals.

| Retained ZIP | Bytes | SHA-256 |
| --- | ---: | --- |
| `alpha1-hosted-build-90093053.zip` | 42,246,584 | `fa24e0a702b43b77e6ebcb95ee1572ae98b0979b88ae024b4cbde2fd74748753` |
| `alpha1-ci-90093053-installed.zip` | 194,654 | `946f88c1882bef46e17493ef653be7ae96d6bdd611bf29fe6402ccee0d1967a0` |
| `alpha1-ci-90093053-without-society.zip` | 40,678 | `b67c3a450048da481d72cc5b48e5a87052e59c212230b8caaf4d508d2e1bd7e6` |
| `alpha1-ci-90093053-legacy-classes.zip` | 11,542 | `ea93be2204aa61cf6bbbe94e37f8f2e81834aa0e4b144bdfc7f49ebf2c4d1710` |
| `alpha1-ci-90093053-native.zip` | 20,307,786 | `9c84a4924c13af10f60a41f7a94adbb08cb33bedf3d048ac61ff5062bfd32d84` |
| `alpha1-ci-90093053-rendered.zip` | 2,052,864 | `b66430c9bdae9ab07e908ead14633581e0e699c4fdfacdeed4787d0a7d638390` |

The remaining release requirements stay open in
[implementation and acceptance status](IMPLEMENTATION_STATUS.md): complete
exact-candidate native and rendered results; installed reopen under the ordinary
watchdog; earned natural survival and persistence controls; Windows delivery and
performance; applicable original regression gates; and final user acceptance.
