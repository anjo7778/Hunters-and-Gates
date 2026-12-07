# Post-47ecd candidate readiness — December 7, 2026

**Alpha.5 is not accepted, published, or active.** The managed pack remains
alpha.4 on accepted main `2c716afdf7c887dd8d38ea3ef60827b4fd94d7eb`; the optional
city pilot is unactivated. This record documents the next candidate's corrections
and selected local evidence. It does not replace the earlier correction record or
turn a failed hosted attempt into acceptance.

The reviewed local source is `d895be04420f221dc218e043f4827d7bb164aa0a`, tree
`4bcfb55a781637dc73f9a72b9eedcedfb26a55d0`. The companion
[machine-readable record](post-47ecd-readiness.json) binds the source identities,
all seven authenticated artifact IDs and complete ZIP hashes, original report
counts, exact local commands, timestamps, receipt hashes, and qualifications.
Large archives and world files are excluded from Git.

## Original hosted attempt

[Powers run 47875040641, attempt 1](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47875040641)
tested head `47ecd36584d8050c6ed3abec515ae9bc24488fe0` as synthetic merge
`82635f3c27292d53c5e4cbd82adb06e94545fde1`, based on
`83018d47e24310c6add022f7ed8db5d2216584bb`. All **35 execution leaves** finished:
**28 succeeded and 7 failed**. At the authenticated inventory read, the acceptance
collector was queued and publication was skipped. These are execution-leaf
counts; the collector and publisher are separate jobs.

| Failed leaf | Artifact | Original evidence |
| --- | --- | --- |
| [Core build/native integration](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47875040641/job/146824349773) | `16087536789` | 1,469 unit tests passed. The full core native report has 1,160 cases and one beam pre-cast readiness failure. The separate original NPC acquisition report has one case and one stage-4 combat-bound failure. Downstream missing-evidence failures are not additional native gameplay cases. |
| [Rendered client](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47875040641/job/146824351287) | `16086258882` | Failed after 4,443 completed check labels and 491 frame records, waiting for `family_monarch_iron_rebuke`. Its strict evidence verifier failed even though the game-process step itself was marked successful. |
| [Modern native](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47875040641/job/146824351307) | `16089048468` | 1,278 cases, one funded road-repair failure. The nearby native Hunter correctly retained the repair veto; the wallet stayed at 10,000 and no paid restoration was recorded. |
| [Providers, Society absent](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47875040641/job/146824353200) | `16088152049` | 744 cases, one failure at the unpaid Iron negative case's original native melee-opportunity prerequisite. |
| [Providers, Society present](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47875040641/job/146824353215) | `16087376974` | 1,244 cases, one withdrawal failure: actual harmful observations existed, but `withdraw=false` and native intent changed from STRAFE to FLANK. |
| [Legacy wallet with bank and food stack](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47875040641/job/146824353586) | `16090446684` | 1,280 cases, two failures: Evolution's original actual-melee-hit assertion and funded road repair. The retained wallet log does not prove the modern profile's nearby-Hunter cause. |
| [Rendered journeys](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47875040641/job/146824351306) | `16093206570` | Failed the original total watchdog after 1,025 completed check labels and 49 frame records, during the private charter's 1,024 m checkpoint. Charter arrival and same-world reopen are absent. |

## Three fixture corrections

**Iron capture order — `ab040297ab114e9258078c017b42647c8841fc3f`.** The future
counter capture was armed before the ordinary family frame. The shared renderer
deferred that frame while the counter was armed, but the probe awaited the family
frame before performing the hit that could produce the counter. All 3,558
considered family frames were rejected as `FAMILY_CONDITION`, despite 257 source
draw frames. Moving the unchanged arm call after the base-frame wait and before
the original guarded hit removes that cycle. The original observer, renderer
deferral, predicates, payments, native actions, finite lifetimes and 120-second
step bound remain. Compilation passed; a complete corrected renderer run is
still required. [Authenticated diagnosis](iron-client-capture-failure.json).

**Withdrawal dossier initialization — `9a36182ddb542b32f0646f6df43cbd695603b9eb`**
(authored as `7ca9eb8215bcf3c1e69723d2a5c075e910065ef4`). The fixture now calls
the original native dossier initializer before assigning its controlled traits.
An added native control observes an actual periodic 200-tick scan. Production
thresholds and the original case's 260 ticks, eight attempts, 22-tick spacing,
two accepted harmful hits and resource/outcome checks remain. The original case
and scan control passed on clean `d895`. The archived failure omitted actual
trait values, so the specific old attempt's trait overwrite is not claimed as
retrospectively proved.

**Road repair precondition — `d895be04420f221dc218e043f4827d7bb164aa0a`**
(authored as `52189ef11a01cc4aa4c450b015ed009a30f660d2`). The fixture prefers
its original sample, then inspects at most 25 loaded-only samples in the same
lane within `0..min(24, path.distance()/2)`. Every candidate must satisfy the
original palette, completed-road and clearance checks plus the exact production
danger/occupancy predicates before damage. If no column qualifies, the test fails
explicitly. No actor is removed or moved, no chunk is requested, and no deadline
or production guard changes. All original damage, wallet, receipt, owner reload,
closure and escrow assertions remain. The native focus passed using the original
24-block sample immediately; **that run did not exercise the fallback selection**.
The nearby Hunter's owner and spawn origin remain unknown.

## Diagnostics remain diagnostics

The beam observer (`f020fd453`), NPC motion observer and its build placement
(`fc43348b2`, `26332c5c2`), unpaid Iron observer (`b4bead58d`), Evolution observer
(`5e2b57aef`), and earlier dossier-trait observer (`f54922f46`) retain bounded
facts around the original actions. They do not alter native movement, targets,
damage, resources, clocks or deadlines. The isolated beam, NPC, unpaid and
Evolution passes are **non-reproductions of their full-run failures**, not
behavioral repairs. The JSON records full commit identities and exact scopes.

| Selected local execution | Clean source | Native result | Whole process time |
| --- | --- | --- | --- |
| Original unpaid Iron case, providers loaded and Society absent | `26332c5c2` | 1/1 passed | 93.793 s |
| Original paid-beam case, full core runtime | `f020fd453` | 1/1 passed | 66.003 s |
| Original dedicated NPC acquisition with passive motion trace | `f020fd453` | 1/1 passed | 243.520 s |
| Original withdrawal plus actual periodic-scan control, providers present | `d895be044` | 2/2 passed | 76.450 s |
| Original road repair, Evolution, and native bank/wallet witness with all nine food dependencies | `d895be044` | 3/3 passed | 106.208 s |

Whole-process times include Gradle and startup. The completed NPC XML reports
175.528 seconds for its native case; its original **240-second native wall limit
and 10,000-combat-tick limit were not extended**. That execution used 1,024 MiB
native and 384 MiB Gradle heap ceilings. The earlier NPC execution lost its
session without native XML; its interruption witness supplies no pass or known
gameplay failure and it is not counted as another result.

The current legacy selection also proves the real preserved wallet backend:
Lightman `1.21-2.3.0.6` and all nine food dependencies were present, original Gold
changed `1000.25 → 963.25 → 974.25`, the bank stayed `50 → 50`, no mirror account
was created, and authority persisted. Evolution's original native hit returned
true at tick 12, taking health from 1,024 to 1,007.54895; this does not establish
why the earlier full profile failed. These selected results do not replace any
complete native leaf or qualify a different source.

## Journey evidence and retained main configuration

The final review of the original `47ecd` journey authenticated all 49 PNG hashes
and their 1280×720 dimensions. Three arrival/charter frames were visually
reviewed. Six completed journey receipts reconcile their fares; retained waiting
samples for five completed native legs and the boarded but incomplete charter
have zero error against the original 50 ms native clock. The existing
exact-source passenger AIR waiting verifier passed. The full final workflow
verifier was skipped after the failed native process.

The total deadline fired at **4,500,009 ms**, against the original 4,500,000 ms
limit, while the current charter checkpoint was only **3,057 ms** old. Passenger
flight had completed and charter movement had reached 768 m. This is not evidence
of a 240-second checkpoint timeout, charter arrival, remaining private-aircraft
completion, or successful save/reopen.

The failed source used two software raster workers. The continuation retains
accepted main `2c716` through merge `8247939eb`, including `LP_NUM_THREADS=1`,
bounded host/native-thread samplers, and the accepted alpha.4 activation files.
These are inherited configuration and observations; **no corrected journey
performance or acceptance is claimed**. Routes, clocks, native physics, and the
original 75-minute fixture, 78-minute process and 90-minute job limits remain.

## Publication boundary and remaining acceptance

Remote continuation `d524b0aeb4f622f86c71fa8b4aa9c2ca26bf5cbe` backs up ten
ordered commits with tree `4bcfb55a781637dc73f9a72b9eedcedfb26a55d0`, identical
to local `d895be04420f221dc218e043f4827d7bb164aa0a`. It advanced the earlier
eight-commit `7c42c5301` prefix with the dossier and road corrections after exact
tree/parent verification and an expected-tip, non-forced update. The JSON binds
the full mapping and verification receipt. GitHub reissued commit metadata;
source equivalence does not relabel local executions as hosted runs. This backup
changed no PR, main branch, release, or activation.

The final candidate still needs one complete Powers attempt satisfying **35
required leaves, 12 groups and 141 critical steps**, plus the independent matching
compatibility receipt and existing source/base/head/tree bindings. Passing leaves
from different attempts or filtered runs cannot be combined into that acceptance.
Public alpha.5 byte authentication, complete-pack delivery/save-reopen checks,
and activation remain separate work. The live alpha.4 pack remains active.
