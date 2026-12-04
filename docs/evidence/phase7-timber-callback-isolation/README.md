# Timber callback fixture isolation — focused native proof

The post-harvest callback fixture reused a collector after 100 ordinary replay ticks. Native idle movement is allowed during that interval. The callback fixture already moved the collector directly beside a rebuilt tree, but it did not establish the idle-navigation precondition required by production commissioning. `TimberService.stop` deliberately stops only its own active work path; it leaves unrelated native navigation untouched.

## What changed

Only `NativeSocietyTimberGameTests.java` changed. The ordinary case delegates to the same preserved body. A separate regression repeats the original harvesting, interruption, tool wear, native-save, 100-tick replay and funded-sale checks, then installs a real non-timber navigation path to a supported point on the disposable lane. It asserts that production commissioning rejects the busy collector without changing its path, tool, money, lots or grants.

At the subsequent existing synchronous callback-fixture boundary, the fixture asserts that timber-owned work has already ended and stops navigation immediately before its pre-existing relocation. This affects only the synthetic adversarial callback setup. No navigation is stopped during the measured harvesting or replay interval; original native AI and all production commissioning checks remain unchanged. Using a different collector would lose the same-owner/same-tool continuity those callback controls intentionally exercise. Waiting for idle behavior would add an unrelated asynchronous activity prerequisite to synchronous callback controls; neither is needed to establish the already-synthetic setup.

All 49 original assertions and every original line remain unchanged and in order. The original 1,000-tick GameTest deadline, 950-tick progress bound and 100-tick replay remain unchanged. There are no production, dependency, workflow or verifier changes.

## Failing-before / passing-after results

| Source and scope | Result |
| --- | --- |
| `367368412d96eb4ba90aa0bc5910b58e574f2a6a`, focused regression only, 1 of 747 registered native cases | **Expected failure.** The three genuine outputs completed at elapsed 211, 360 and 500 ticks. After the original replay and funded sale, the 7-node native path remained pending at body tick 599. Production correctly rejected it; the original callback grant then failed with `Use an available native material collector beside the loaded tree.` |
| `4519b8ddfd3e0f36b9138269b63af16b9fdabc6f`, original case and regression, 2 of 747 registered native cases | **2/2 passed**, zero failures, errors or skips. Original case outputs: 211, 360, 500 ticks. Regression outputs: 211, 420, 562 ticks. Its deliberately pending 7-node path was rejected at body tick 661 before fixture isolation allowed both original destructive callback controls to complete. |

Each process used a fresh world, the full modern runtime, JDK 21, the pinned dependencies and unchanged native timing limits. There was one baseline execution and one execution after the correction; no retry-until-green loop. The baseline compiled successfully; the fixed run compiled the correction and exited successfully in 1m 4s. Original complete logs and XML, exact source snapshots and digests are retained beside this document.

The local launch environment labelled `GITHUB_SHA` with predecessor commits; it is not used as proof of tested source. `receipt.json` records those labels explicitly and independently authenticates the exact source bytes and Git trees used in each run. The baseline commit was recorded after its source was launched without further edits; the fixed commit was recorded before fixed Java compilation completed, also without source changes. No selected test emitted a family or terrain source receipt.

## What this establishes and what it does not

The controlled reproduction establishes a real callback-fixture precondition defect: an eligible collector can retain a legitimate non-timber native path, production correctly denies commissioning, and the former callback setup fails without isolating that path. The corrected setup passes while the busy-navigation production denial is still tested.

The original canonical 745/746 failure has no branch-specific snapshot. This experiment does **not** establish that idle navigation caused that historical failure. Its initialized path is a native path but does not reproduce the original random idle goal's selection. The existing failure-only observations and original failed CI artifacts remain useful, and canonical PR182 still requires complete current-source acceptance. These two focused cases do not replace the full modern matrix or rendered journey gate.
