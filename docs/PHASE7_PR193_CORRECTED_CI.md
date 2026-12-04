# PR193 corrected required CI: 8 passed, 3 failed

**Phase7 acceptance remains incomplete.** All eleven required jobs in run [47190209551](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47190209551) have completed: eight passed and three failed. The separate `publish-prerelease` job was skipped. The later city and gate diagnostics are separate evidence and do not replace failed required jobs. [Final job metadata](evidence/phase7-pr193-corrected-hosted/required-jobs-original-response.json) · [Normalized matrix](evidence/phase7-pr193-corrected-hosted/required-matrix.json)

## Exact tested source

| Identity | Value |
| --- | --- |
| Pull request | 193 |
| PR head | `c38f376fa39318765712b2a0ace2df05facf9c56` |
| Actual CI merge | `56d2b098cba0545f1a461c052e045c56b00a6b3e` |
| Tested tree | `67d244946ea1d3a1e05b4b2d2017183cb3005668` |
| Required workflow run | `47190209551` |

The preserved merge metadata, checkout lines, frozen input inventories and individual receipts authenticate the tested source. This report describes that source, not the later diagnostic or acceptance-candidate tree. [Merge object](evidence/phase7-pr193-corrected-hosted/orders-ferry/source-merge-object.json) · [Native source inventory](evidence/phase7-pr193-corrected-hosted/native/source-manifest.json) · [Order/ferry source inventory](evidence/phase7-pr193-corrected-hosted/orders-ferry/frozen-source-files.json)

## Required outcomes

| Required job | Job ID | Outcome | Verified scope or failure limit |
| --- | --- | --- | --- |
| Build and test | `144553303181` | PASS | 715 JVM, 552 Python, 673 ordinary native and 402 Society-absence cases; packaging checks passed. |
| Rendered client | `144553304184` | PASS | Both unchanged strict validators passed; 3,495 checks, 404 recorded screenshots. |
| City order, seed 3 | `144553304183` | PASS | Two fresh worlds, 98 manifest chunks, unchanged exact-source comparison. |
| City order, seed 23 | `144553304067` | PASS | Two fresh worlds, 98 manifest chunks, unchanged exact-source comparison. |
| City-disabled control | `144553304103` | PASS, diagnostic control | Expected city-enabled/disabled difference established; no city acceptance inferred. |
| Modern order, seed 24 | `144553304219` | PASS | 226 full-height manifest chunks per world; no registry-ID differences. |
| Modern order, seed 29 | `144553303769` | PASS | 238 full-height manifest chunks per world; no registry-ID differences. |
| Coastal ferry | `144553304215` | PASS | Two paid native legs, actual 24-second pause, same-world save/reopen. |
| Rendered cities | `144553304320` | **FAIL** | Native prerequisite: 713/714 passed. Rendering and strict rendered-city CI steps skipped. |
| Native modern | `144553304008` | **FAIL** | 770/771 passed. Profile freshness, modern Society absence and restore steps skipped. |
| Full normal journeys | `144553303950` | **FAIL** | Native-schedule deadline at charter availability; independent unchanged full verifier also rejected the failed result. Six completed paid journeys remain partial coverage. |

The matrix and failed/skipped step names come from the final normalized job response. Detailed receipts and original archive identities are retained in the [selected evidence package](evidence/phase7-pr193-corrected-hosted/README.md). The package is a compact selection, not every original archive or a self-contained replay of every validator.

## Build, native baseline and package

The build evidence contains **715 passing JVM cases across 149 XML files**, **552 passing Python tests**, **673 passing ordinary native cases**, and **402 passing native cases with optional Hunter Society absent**. The executed XML collections have zero failures, errors, skips or duplicate case identities. Both timber cases passed the ordinary native profile. Actual loaded-mod identities were checked against the expected profiles; several versions in the scrubbed build logs are retained as `[IP]`, so those scrubbed values are not claimed as independently recovered exact versions. [Build verification](evidence/phase7-pr193-corrected-hosted/native/build/verification.json) · [Complete original build console, lossless gzip](evidence/phase7-pr193-corrected-hosted/native/build/job-original.log.gz) · [Timber counterfactual](evidence/phase7-pr193-corrected-hosted/native/build/timber-passed-counterfactual.json)

The packaged addon audit verified **706 assets/notices**, **3,363 JAR members** and **1,856 Java 21 production classes**, with no test or third-party classes packaged. The original JAR SHA256 is `e0afa35381225b8b28daa3fe3900d7ea2e8a63e88c72f99ac3268618b0381997`. This is package verification; no release activation or complete Phase7 acceptance follows from it. [Package receipt](evidence/phase7-pr193-corrected-hosted/native/release/verification.json)

## Client and visual scope

The exact-source `verify_client_smoke` and `verify_phase2_appearance` validators both passed. The original result records **3,495 checks**, **404 screenshots**, **384 required screenshots**, and **10,700 world frames**. A later agent review inspected **40 original images**: eleven upstream phone views, twenty-three Phase7 phone views, one regional map, two native nameplate/dossier views and three forge poses. Its visual result applies only to those forty images. It is not an all-404-image or human acceptance claim. [Strict receipt](evidence/phase7-pr193-corrected-hosted/rendered/client/validation-receipt.json) · [Later visual review](evidence/phase7-pr193-corrected-hosted/rendered/client/visual-review.json) · [Combined client scope](evidence/phase7-pr193-corrected-hosted/rendered/client/acceptance-summary.json)

The exact four-actor rank, name, guild, skin, UUID and native-S bindings, and the relevant save/rejoin checks, remain authenticated by the strict metadata. Small overlapping labels limit full pixel transcription. Forge evidence remains `controlled_native_visual_only`. Curios has validator metadata but no dedicated reviewed image; `actual_reconnect=false` and `aegis_live_discovery=false` remain explicit limits. The early validation receipt's “visual pending” status is historical; the later visual receipt records the completed limited review.

## Generation order and ferry evidence

All six assigned order/control/ferry jobs passed their unchanged exact-source validators. City seeds 3 and 23 each compared **98 full-height chunks** across two fresh normal worlds, with **196 explicit FULL requests**, **467 checks**, and six original images. Both recorded opposite explicit discovery/request orders and equal block hashes/counts, native metadata and physical geometry. Modern seed 24 compared **226 chunks / 22,216,704 block positions per world** with 452 explicit requests; seed 29 compared **238 chunks / 23,396,352 positions per world** with 476 requests. Both modern comparisons found zero differences, retained zero tickets, and recorded 123 checks per world. [Six-job audit](evidence/phase7-pr193-corrected-hosted/orders-ferry/audit-index.json)

The equality scope is the **block registry-ID stream from Y=-64 through Y=319** in the declared manifest chunks. Mutable block-state properties are excluded. Two reversed explicit generation orders do not cover every internal scheduler order. The city-disabled negative control retained the same manifest, base-height and feature-pipeline comparison and detected differences in **97 chunks involving 62 block IDs**. It remains diagnostic-only with `city_audit_acceptance=false`. City images show identifiable buildings and corresponding arrangements; roofs and trees prevent a complete foundation, shoreline or outer-rim visual claim. Modern setup images establish the creation configuration, not facility-image acceptance. [Control receipt](evidence/phase7-pr193-corrected-hosted/orders-ferry/city-disabled-control/verification-receipt.json) · [Seed 24](evidence/phase7-pr193-corrected-hosted/orders-ferry/modern-order-24/verification-receipt.json) · [Seed 29](evidence/phase7-pr193-corrected-hosted/orders-ferry/modern-order-29/verification-receipt.json)

The coastal run passed **180 checks** and retained nine original images. Its outbound and return fares were **2 gold each**, with native movement of **132.394761 m** and **133.986944 m**, distinct recorded native bodies, validated doors/riders and destination alighting. The wallet changed **1,000,000 → 999,998 → 999,996**. The real **24,000 ms** pause retained **688 rendered frames and 24 observations** with the sampled native/server motion and clocks fixed, followed by actual arrival. Normal shutdown and reopening the same world preserved the exact four saved fleet IDs, frozen geography, wallet and two arrived tickets, with zero duplicates or route preloads; the reopened world then advanced 60 game ticks / 3,000 native ms. All nine ferry originals were directly reviewed within the recorded visual scope. [Ferry facts](evidence/phase7-pr193-corrected-hosted/orders-ferry/coastal/ferry-facts.json) · [Strict receipt](evidence/phase7-pr193-corrected-hosted/orders-ferry/coastal/verification-receipt.json) · [Visual review](evidence/phase7-pr193-corrected-hosted/orders-ferry/coastal/visual-review.json)

## Failed required city prerequisite

`originalcollectorwalkschopsandlistsfiniteoriginaloak` was the only failure among 714 native city cases. The original result reported elapsed **866**, body tick **867**, and **one output still remaining**. Successful outputs occurred at elapsed 385 and 779. The final observation is only 87 elapsed ticks after the second output; the ordinary 100-tick post-chop backoff means idle/empty-hand state alone does not prove a permanent stall. The latched first-stop tick 21 includes an earlier deliberate `clearHands` control and is not established as the final stall onset. The historical cause is unresolved. The separate post-control/busy-navigation timber test passed. [Original failure receipt](evidence/phase7-pr193-corrected-hosted/rendered/city/failure-receipt.json) · [Original timeline](evidence/phase7-pr193-corrected-hosted/rendered/city/original-timber-timeline.json) · [Original XML](evidence/phase7-pr193-corrected-hosted/rendered/city/native-city-tests.xml.gz)

The job therefore never executed the physical rendered-city/save-rejoin step or its required strict CI verification. Its artifact contains no rendered `result.json` and no PNGs; the independent unchanged city verifier rejected the missing result. No rendered city or city save/rejoin acceptance is claimed. The later exact-identity 714/714 city diagnostic remains separate from this failure.

## Failed required modern-native prerequisite

`nativesurpriseredgatepersistslockoutandreturnsonlyafteractualbossdeath` was the only failure among 771 native modern cases. The original return restored the Overworld near the saved origin (`distanceSquared=9.25`) and passed the session, participant and native-instance cleanup predicates. The source gate was removed and the completion queue was empty when the old queued-token-presence assertion ran. The failure verification retains exact original log lines and the complete original log's hash; the large log is omitted from this selected package. [Failure verification](evidence/phase7-pr193-corrected-hosted/native/modern/verification-failed.json) · [Original XML](evidence/phase7-pr193-corrected-hosted/native/modern/original/full-native.xml.gz)

**No player-profile credit counter was captured in that original run.** Its `gateClearRecorded` field means presence of the exact gate token in the native completion queue, not proof of a missing permanent credit. One interpretation sentence in the preserved historical receipt uses broader “credit” wording; this report explicitly limits the observation to the queue. Later ordinary-cadence diagnostics established a stronger credit/lifecycle oracle on their own source and passed 2/2 after correction. They do not convert this required failure into a pass or prove its historical profile value. See [separate gate validation](PHASE7_NATIVE_GATE_CREDIT_VALIDATION.md).

Both timber tests passed the required modern profile. The subsequent stale transport-holder check, modern Society-absence run, and restore checks were skipped. **No 485-case modern Society-absence result is claimed.**

## Full normal journeys: native-schedule failure at charter availability

The original artifact and complete job log are secured. Artifact **15775862587** is **18,410,483 bytes**, SHA256 `2cecd26c3dc919daa7425b51b8ea6b4a94bf6ca49b7ea2d3409a8e1de5f2c55b`; its declared digest and all ZIP-member CRCs passed. The result records **998 completed checks and 47 captures**, but status remains **failed** at `wait for a real empty charter aircraft with open doors`. The required CI verification step was skipped after gameplay failed. An independent invocation of the unchanged exact-source full verifier then exited **1**, rejecting the original failed status. No status predicate or missing receipt was bypassed or manufactured. [Strict failure receipt](evidence/phase7-pr193-corrected-hosted/normal-journeys/verification-receipt.json) · [Archive verification](evidence/phase7-pr193-corrected-hosted/normal-journeys/download-receipt.json) · [Complete-log identity](evidence/phase7-pr193-corrected-hosted/normal-journeys/job-log-receipt.json)

The first original error is `Disposable city fixture watchdog: native-schedule deadline exceeded`. The complete log places charter availability entry at **21:07:46.8948935 UTC** and watchdog failure at **21:42:02.4945234 UTC**: **34 minutes 15.600 seconds** of actual waiting. Its derived native schedule budget was **2,050,250 ms**, with **405 retained native-progress polls**. The final retained poll was **1,300 native ms before the deadline**. The watchdog's `step_elapsed_millis=6` measures age since the last accepted native-clock advance; it is not the charter wait duration. The fixture had used **6,217,012 of 7,200,000 ms**, so this was not the approved 120-minute total deadline, the 45-minute AIR wall cap, or the four-minute native-stall guard. [Failure timeline](evidence/phase7-pr193-corrected-hosted/normal-journeys/failure-timeline.json)

A scoped offline review of existing receipts applied the original fare, native sample and AIR schedule/fleet subroutines to the completed material. It authenticated these **six paid journeys, totalling 28 gold**:

| Completed journey | Fare | Retained coverage |
| --- | ---: | --- |
| Bus | 1 | Native body, 16 samples, about 174.36 m movement. |
| Border taxi | 14 | Native body, 62 samples, about 1,662.35 m movement. |
| International train | 2 | Native door, rider/vehicle identity, movement and destination alighting. |
| Return train | 2 | Native door, rider/vehicle identity, movement and destination alighting. |
| Metro transfer | 4 | Both native legs, their motion and destination alighting. |
| Public passenger flight | 5 | Native A320 boarding and destination alighting, 43 samples, about 9,072 m sampled movement, maximum altitude 387. |

Those checks cover existing completed receipts only. They do not evaluate absent final saved-fleet/reopen evidence or turn the full verifier into a pass. No available charter offer, charter purchase or charter boarding was observed in the retained evidence; the owned-aircraft sequence and same-world reopen were not reached. The final menu reported that a charter requires a direct operating public flight, but individual availability-poll rejection reasons were not recorded. The production cause remains under investigation. [Completed-receipt review and limits](evidence/phase7-pr193-corrected-hosted/normal-journeys/completed-receipts-review.json)

All **eight original facility readiness records and the additional airport record** passed their unchanged mechanical checks. The separate image review directly inspected those nine original captures and three public-flight frames. Seven non-airport subjects were recognizable; the original airport view remained occluded. The supplemental view met its narrow purpose of showing an unobstructed recognizable terminal and striped paved segment. Haze, sparse framing and partial surroundings remain explicit limits; complete airport footprint, terrain, every mesh/pixel, human approval and full journey acceptance are not claimed. [Readiness records](evidence/phase7-pr193-corrected-hosted/normal-journeys/facility-readiness-observations.json) · [Independent visual review](evidence/phase7-pr193-corrected-hosted/normal-journeys/facility-visual-review/visual-review.json)

The approved **120/123/135-minute fixture/process/CI budgets**, and all original AIR, native-schedule, per-step and stall bounds, are unchanged by this report. The required normal job remains **FAIL**.

## Evidence retention

The compact package preserves selected original results/XML/logs losslessly, unchanged verification and visual receipts, source inventories, artifact metadata, and the final job response. It omits full large ZIPs and duplicate screenshots. [Archive catalog](evidence/phase7-pr193-corrected-hosted/original-archive-catalog.json) identifies original archive hashes; [manifest](evidence/phase7-pr193-corrected-hosted/manifest.json) identifies the exact retained selection and provenance. Source, runtime and validators were not changed, and no tests were rerun, while assembling this report.
