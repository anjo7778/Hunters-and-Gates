# Citylife completion work — December 9, 2026

## Physical distribution development checkpoint

This checkout is `review/citylife-distribution-20261209`, based on e78 plus the tested Hunter accounting commit `c19618ef`. The original a8ee diagnostics were independently preserved as `95d59c1d` on `review/citylife-a8ee-diagnostics-20261209`. Main independently has the Hunter recovery and evidence checkpoint `06e0af3d`; its full successor `combined-native-hunter-income-successor-1` is running. Do not change the main checkout during that check. This checkout remains available for further distribution work.

`MunicipalDistributionRoutes` derives finite deterministic routes from exact original same-city LOCAL roads, captured native streets and exact saved facility access spurs. It explicitly holds missing or disconnected access and preserves legitimate annex driveway authority outside scenic-provider chunk bounds. Independent tests check every single route step against original typed same-city owners. `municipal-distribution-routes-unit-3`: 217 selected JVM cases passed, unchanged inputs. Earlier route-unit-1/-2 failed only the new planner because it incorrectly used the scenic chunk box as municipal land authority; original native road/access facts proved the source had valid saved access outside that box.

`MunicipalConduitGeometry` derives separate face-connected native copper/iron channel coordinates below original road grades, with an own-chunk canonical-span index and finite bounds. `municipal-conduit-chunk-index-unit-1`: all 218 selected JVM cases passed, unchanged inputs, including exact full-route/own-chunk union equality across grades and chunk seams, no channel overlap and no foreign/unadmitted route. `MunicipalConduitConstruction` requires exact original road proof and first-generation status, preflights all block entities before writing, changes only its exact own-chunk cells, and restores attempted writes if native mutation throws. `municipal-conduit-construction-compile-1` passed all main/provider/GameTest/client compilation. All three actual native ProtoChunk construction, chest-preservation and post-mutation rollback components passed in both `conduit-and-hunter-income-baseline-2` and `conduit-and-hunter-income-recovery-1` (five cases total with the two Hunter controls). These are authored native components, not a normally generated or operating network or actual disk restart.

Runtime feature activation is absent. Remaining required before physical-network availability: an explicit saved physical-network capability preserving v11/v10 plans, plant/meter interior branches, normal generation hook, bounded persisted physical continuity observations with outage invalidation, original public material/worker repair integration and actual generated/restart qualification. Current v11 source/meter allocation remains a logical network; do not certify these road coordinates alone as supplied power/water. Default fresh generation remains v10. Broader autonomous development, resource supply, reconstruction/freight restart, original visual/transport/performance gates and final exact-source packaging remain open. No push, merge, release, active-pack or user-world change is authorized by this checkpoint.

## Prior checkpoint notes

## Current checkpoint

The frozen `f6d347fa5102c9a99c2fdbbe1d12637ade4c7de7` generated local Food chain PASSED all three actual processes in new world `completion-food-chain-f6d347fa-1`: `generated-supply-setup-f6d347fa-1`, `generated-supply-deliver-f6d347fa-1`, and `generated-supply-verify-f6d347fa-1`. All stopped normally with unchanged source inputs. Both independent frozen-source readers passed for each stage. Delivery completed in 5,504 ordinary ticks: sequence 38 carried four baked potatoes for 16 gold, 81.001367 native blocks / 1,656 samples; sequence 56 carried eight bread for 32 gold, 39.207090 blocks / 916 samples. Both actually arrived, were paid and returned. The third original process preserved receipts and original saved owners. Reports and stopped original `.dat` exports remain under `work/citylife-completion/verification/`; compact receipt is `work/citylife-completion/generated-supply-f6d347fa-three-process-receipt.json`. Previous failed worlds remain failures and are preserved. This closes the bounded generated local supply checkpoint; it does not qualify regional freight or all Citylife development.

Main local branch is `review/citylife-completion-20261208`, committed through `e236431a1c46a838ae80a6855fc485277b65d2ec`. That test-only successor accounts for actual independently observed native market income and ordinary City restock expense, and gives the declared bed-departure fixture a real initial native wake. All 17 selected native economy/bed/ordinary-sleep controls passed. The full combined successor is still required. Prior unfiltered a8ee diagnostics are historical, with their actual failures retained below.

The next local production checkpoint extends explicit v11 medical power/water admission to ordinary civilian recovery and sponsored civilian treatment, before any patient/public/sponsor debit or health change. Native stationary health/account controls include real valve/source destruction, restoration, original eight-gold transfers, stale sponsorship target rechecks, unchanged public funds and recovery deadlines. Compilation passed with unchanged inputs (`municipal-civilian-care-compile-1`). Native controls `municipal-civilian-care-native-3` passed all five actual cases, normal stop and unchanged inputs. The first two failed only the new stationary-body assertion: exact diagnostic readings proved health 12 / removed body 8, personal gold 192, clinic cash 5008, unchanged whole City total and both services supplied. The unjoined fixture player could not retain ordinary civilian visibility; the corrected setup uses genuine native login plus Survival, and independently asserts the same original body remains loaded. All health, fee and recovery assertions remain strict. Failed worlds and receipts remain retained. Existing field/manual emergency medical contracts remain separate. The default fresh policy remains v10; v11 endpoint allocation is not a physical inter-building network.

Disk responsibility: no user cleanup is currently required. Physical C: was about 3.8 GB free after preserving generated render frames on E: through their original-path junction and transparently compressing old generated debug/library files; file contents and original paths remain intact. Recovery manifests are outside the repository in `work/citylife-completion/`. All eight local runners now place new evidence and child-process TEMP/TMP/Java temporary files under `E:/CodexWork/Citylife-Evidence-20261209/verification`, retaining workspace reader paths by junction. The actual third Java process confirmed its E: temporary directory. Heavy checks remain sequential due memory/pagefile pressure. Do not delete user source, history, failed worlds or other chats' work.

Remaining full scope: physical municipal distribution and replenishment/failure lifecycle; population-driven additional housing/business/infrastructure/district development beyond the existing one-house/shop paths; larger material-backed reconstruction with real restart; municipal freight restart/crash/tow qualification; natural upstream resource/forestry/quarry supply; all original transport/architecture/render/performance gates; exact-source combined native/JVM/Python qualification and final packaging. Existing Windows Python full-run symlink tests require a symlink-capable environment (10 WinError 1314 failures); do not weaken or skip them to claim a pass. Do not merge main, push this Citylife branch, publish a release or modify active packs/user worlds. The explicitly approved companion Studio branch was already pushed.

## Prior checkpoint notes (historical)

`native-economy-and-bed-controls-1` passed all 17 actual selected native cases, normal stop and unchanged inputs. This includes all six municipal freight/source-loss/storage/return/reserve/current-cycle-restock components, both original bed-edge grounding/airborne controls and the selected worksite/ordinary sleep controls. Municipal value checks now include only actual ordinary Goods stock acquired at original supplier prices, jointly checked against the public transfer, while exact source debit, cargo/escrow, vendor invoice sales, fare, reserve, native movement and whole-city money conservation remain. A repeated current-cycle restock must not alter any receipt; an already-recorded native restock is not forced or replayed.

The completed original `a8ee` diagnostic-3 ran all 1,507 cases with unchanged inputs and normal stop: 1,505 passed, two failed. Regional basic freight passed (zero market-income calls in this execution, so positive observed-payroll accounting still needs live coverage); full HOUSE passed 391 steps/82 pickups/17,459 build ticks/280 occupancy ticks. The remaining failures were native municipal reserve-check accounting (a real ordinary workshop restock moved 40 to public funds) and bed departure. The bed trace now PROVES native sleep: at game tick 497,607 the same body acquires HOME, becomes SLEEPING and moves to Y+0.6875. The bed component now uses a real initial native startSleeping/stopSleeping lifecycle before its sole declared placement, with the actual LAST_WOKEN receipt; AI, gravity, original geometry, movement bounds and world clocks remain unchanged. Both issues passed the focused controls above; a complete combined successor is still required. The integrated checkout is idle with its diagnostic-3 uncommitted test changes; preserve them and every original failed world.

Frozen Food source is now clean `f6d347fa5102c9a99c2fdbbe1d12637ade4c7de7`. Fresh `generated-supply-setup-f6d347fa-1` is running in NEW `completion-food-chain-f6d347fa-1` (session 84880), with output physically on E:. Do not change that checkout. Require both original stopped-byte setup readers, actual delivery process with two paid native journeys/returns, both delivery readers, then the third real process. No generated success for this successor has yet been observed.

Food funded downstream priority is now implemented in the original Food owners. A native-visit read-only snapshot uses real saved City bindings/deficits/cash, the commissioned local route and Food account/stock/incoming custody. Only the actual missing four staple goods get recipe/ordinary buying priority. Existing inputs, paid staff, native production, source reserves, real shipment escrow, pickup, original minimum travel time, actual arrival and settlement remain authoritative. Available upstream stock stops priority production; a driver alternates a successful priority procurement with ordinary dispatch using the existing transient schedule. No cargo is interrupted and no stock, money or clock is supplied by the priority snapshot.

`food-funded-demand-baseline-1`: 212 selected JVM cases, original 211 passed and only the new funded recipe-selection reproduction failed. Recovery-1 and -2 were compilation mistakes in added code/tests (missing collection import, then an incorrect delivery-counter accessor); they qualify no gameplay. `food-funded-demand-recovery-3`: all 214 selected JVM cases passed. `food-funded-demand-combined-jvm-1`: complete 1,628 JVM cases passed (builtin profile). `food-funded-demand-optional-1`: all 58 actual native Food cases with Society absent passed. All unchanged input snapshots and normal native stops were checked. The three original City/Food automatic/enrollment/disabled controls passed in `food-funded-city-cycle-and-restock-baseline-1`; that four-case process itself failed because its separate new restock-control setup required a positive current-cycle restock even though the native owner had already recorded one. Do not count the whole process as passing or that new expense control as qualified. A fresh generated setup/deliver/verify chain is still needed for this Food successor.

Further disk recovery preserved 576 completed PNG render-cache files (1,595,805,984 bytes) under `E:/CodexWork/Preserved-Generated-Cache-20261209/black_hole_frames`, SHA-256 verified per file before duplicate C: bytes were removed. The original `C:/Users/jonat/AppData/Local/Temp/hunters_district_spell/black_hole_frames` path is a directory junction to those same bytes. Full manifest is beside the E: directory. No source, worlds, history or image content was deleted. C: was about 3.5 GB free afterward; continue to place all new verification output on E:.

The new explicit v11 municipal-services capability is implemented and has scoped native coverage; normal fresh generation has NOT been switched from v10 yet. `withMunicipalServices()` retains original reservations/rooms, adds primary facility meters and bounded 31-feed/24-cistern source layouts, preserves exact old saved policies and uses explicit schema 3 / `all_primary_v1` observations. Schemas 1/2 keep their original domains. Actual clinic water/power loss holds treatment before health/payment, restoration admits the original 40-credit fee once; native source/account isolation and whole-owner round-trip passed. Powered training admission/safe stop and ordinary workshop commerce now consult the new policy. This remains physical endpoint/logical allocation coverage, NOT an inter-building cable/pipe network, fuel production, complete autonomous reconstruction or final generated acceptance.

`municipal-services-owner-unit-1`: all 210 selected JVM cases passed with unchanged inputs. `municipal-services-native-1`: 3/4 passed; the new fixture incorrectly expected an eight-unit fee although the existing original medical contract is 40. Corrected only that new fixture expectation to `CityMedicalResponse.FARE`; `municipal-services-native-2` passed all four actual cases (two new + both original district controls), normal shutdown and unchanged inputs. New holder is excluded from optional-Society source sets. `regional-native-income-controls-1` passed two actual cases: basic regional journey and original player groceries/medical control; its regex did not select the stress journey.

Original unfiltered diagnostic-2 completed normally with unchanged inputs: 1,506/1,507 passed, sole failure basic regional final wallet. Passive endpoint proves exact original item, country 1, retired freight, exact whole-owner round-trip, same canonical buyer, CLAIMED parcel, and 1,106.5191645 native blocks. Buyer was 1,027 rather than 980-3=977: pinned SLHS native `HunterMarketManager.runDaily` credits max(20,dailySalary), which is 50 for this buyer. A passive test-only original native before/after market-call observer now verifies that exact native rule and records only its actual delta; the initial fare debit assertion remains unchanged, later strict balances include only that observed income. Integrated diagnostic-3 is running all original 1,507 cases at production a8ee plus the prior three holder diagnostics and these income-observer test changes. No v11 or newer Food production was copied there. Do not edit the integrated checkout during that run. Bed and cleared-gate repair passed diagnostic-2, which does not prove the earlier intermittent conditions are fixed.

Generated `33445f45` setup passed with normal stop/unchanged inputs and both independent frozen-source readers. Its actual second process FAILED the original 6,000-tick guard (`generated-supply-deliver-33445f45-1`, helper 88, unchanged inputs, original failed world retained). One sequence-37 bread journey arrived, paid and returned (77.2029 observed blocks, 1,460 samples). No second City shipment; source lacked apple/cooked-beef/baked-potato. Warehouse driver had a real pending internal carrot pickup; cooked-beef shipment from Guild Cafeteria was genuinely in transit to Warehouse with due 6,928, beyond the unchanged guard. Food Factory had 15 baked potatoes and 4 cooked beef at the stopped snapshot. Do not run a third process or reuse this world as acceptance. Next Food investigation: actual funded downstream demand is not prioritized by ordinary standing-stock/recipe selection; no priority code has been written yet.

Disk follow-up: verified physical C: was recovered to about 2.5 GB free by removing only the npm download cache (about 1.97 GB) and hard-linking 22 SHA-256-identical binaries inside inactive previous runtime caches (493,941,024 bytes). Installed packages, source, worlds and chat history remain present. The earlier default Gradle cache was redirected to E:, so its deletion freed E: only. All seven external Citylife check runners now create NEW verification output under `E:/CodexWork/Citylife-Evidence-20261209/verification`, with directory junctions preserving the existing workspace reader paths. A real write/read/resolution check passed. Existing active logs were not moved. No user cleanup is currently required.

The exact original 1,507-case diagnostic `original-unfiltered-native-a8ee-diagnostic-1` was explicitly interrupted after its fixture constructor remained blocked in `ServerChunkCache.getChunk` for over twenty minutes; two read-only JVM dumps and an interruption diagnosis are retained. Wrapper result is 87 (no actual XML), inputs unchanged, failed original world retained. It does NOT qualify any complete native pass. Retry `original-unfiltered-native-a8ee-diagnostic-2` is active with the same frozen integrated source and three passive holders, four available processors instead of two, and explicit Java options in its process receipt. No gameplay, test order, assertions or clock assignment was changed.

Food checkout is now clean at `33445f4562543bec58ecff46927d9248cbcd6888`; fresh `generated-supply-setup-33445f45-1` is running in NEW world `completion-food-chain-33445f45-1`. Its first process predates the output relocation, so its current log remains on C:. Do not edit that checkout or reuse earlier failed worlds. Both independent setup readers, actual second delivery process with two paid journeys/returns, both delivery readers, then the actual third process remain required.

The verified successor changes internal Food deliveries to request native walking during their existing minimum travel interval, rather than waiting out that interval before starting to walk. Both minimum time and actual arrival still guard every stock/escrow transfer. Baseline `food-internal-travel-baseline-1` ran 207 selected JVM cases: the original 206 passed and only the new movement-before-due case failed. Native baseline `food-internal-travel-native-baseline-1` ran 58 cases: the previous 57 passed and only the new actual loaded-driver travel case failed. With the change, all 58 native Food cases passed (`food-internal-travel-native-1`) and all 1,621 JVM cases passed (`food-internal-travel-combined-jvm-1`), normal stops and unchanged inputs. All three original City cycles also passed (`food-internal-travel-city-cycle-1`). This successor is ready to freeze for another fresh generated chain; it has no generated-world supply pass yet.

The `2e409d2a` generated delivery process FAILED the original 6,000-tick guard (`generated-supply-deliver-2e409d2a-1`): sequence 38 physically arrived, was paid, and actually returned (80.1113 observed native blocks); no second City order was admitted. Source still lacked apple/cooked-beef/baked-potato demand, and its driver had a genuine subsequent internal carrot consignment. Preserve this failed world and do not reopen it as acceptance. The return fix is a qualified improvement, not a complete generated supply pass. The internal-delivery change above requires a new setup/deliver/verify chain.

An exact original-source combined diagnostic run is active as `original-unfiltered-native-a8ee-diagnostic-1` (session 52438), using the integrated `a8ee0008` checkout with ONLY the three passive observation holder changes copied from main. No new gameplay, source-loss case, filter or clock change was added to that run: it still executes all original 1,507 cases. The integrated checkout is intentionally dirty in those three holders; do not edit or advance it until the run finishes. This is needed to see combined-only sleep/finance/profile conditions that the four-case isolated run did not reproduce. Main now also contains the internal Food successor and is independently editable when its own checks finish. Broader utilities/expansion remain design work; no expanded utility policy was implemented in this continuation.

Disk incident: C: reached zero free bytes and the process-security environment could not start. Twelve FINISHED logs were losslessly gzip-archived in place as `process.log.gz`, with `process.log.archive.json` SHA-256/original-path receipts and verified round trips. Original worlds and active logs were untouched; extra verified compressed staging copies are under `E:/CodexWork/Citylife-Evidence-20261209/log-staging`. `summarize-native.py` now reads plain or gzip logs. NTFS compact was attempted but compressed no files. About 280 MB was recovered; C: remains tight (about 235 MB at the last check), E: about 15 GB. Do not delete original failed worlds or other chats' files to make room. Preserve qualification failures if disk affects a process; do not turn Gradle success into native acceptance.

Latest frozen Food source is `2e409d2aadba30579ff0061c4709a85a2075780e`. Its new normally generated setup passed in 15m24, normal native stop and unchanged inputs (`generated-supply-setup-2e409d2a-1`, world `completion-food-chain-2e409d2a-1`). Both independent frozen-source readers accepted its exported stopped-owner bytes. The actual delivery process `generated-supply-deliver-2e409d2a-1` is now running. Keep this Food checkout/source and world unchanged; require two actual native paid journeys/returns, both delivery readers, then the third real process. No generated delivery pass yet.

The complete frozen `a8ee0008` run finished normally with actual XML: 1,504/1,507 passed, three failed (`original-unfiltered-native-a8ee0008-2`, 30m57, unchanged inputs). Full HOUSE passed 391 steps, 82 pickups, 20,742 build ticks and 280 occupancy ticks. Failures: grounded bed-edge descent (actual body returned near the bed head at Y+0.6875; sleeping is a hypothesis, not yet observed there), basic regional market final compound assertion after 1,106.519 native blocks and actual STORED/country-1 state, and original cleared-gate repair (one idle-looking native Hunter nearby; unknown provenance must retain its hold). Failed world is retained under the Legacy root. Do not call this a complete native pass or weaken any original guard.

All four selected failed cases/bed-airborne control passed separately at the current combined production source (`full-suite-successor-diagnostics-1`, four actual cases, unchanged inputs, normal stop). New passive observations are uncommitted in the three original native holders: bed frames now retain sleeping/pose/daytime/HOME/WalkTarget, regional endpoint records each original compound predicate including canonical buyer identity/gold and parcel status, and reconstruction blocker records the published native profile/idle exemption. The isolated bed trace ends awake at daytime 121; regional endpoint has exact item, 980-3=977 native gold and CLAIMED parcel. These isolated passes do not close combined-run failures. Keep predicates/bounds unchanged. New full combined execution with these observations is still needed; do not change global clocks, seed-hunt or erase foreign blockers to force acceptance.

The free-driver continuation is now implemented and locally qualified. Baseline `food-driver-return-baseline-3` completed all 54 native cases: the original 53 passed; the new 124-row return component failed its unchanged 1,000-tick travel limit after only 38.2466 native blocks. After separating the original twelve-view appearance cursor from a bounded twelve-loaded-courier continuation per ordinary 20-tick visit, all 57 Food absence cases passed with normal stop and unchanged inputs (`food-driver-return-native-1`). These include actual reserved-cargo, unpaid-employment and funded-dining intent exclusions. Only existing, exact native driver identities with paid available workers and no cargo/collection/dining/shopping ownership are continued toward their original dock. No body is created by this continuation, and native navigation/physics, Food clocks, cargo, money and arrival remain original. The new cursor is transient and cleared on stop. All 1,620 JVM cases across 342 suites passed (`food-driver-return-combined-jvm-1`), as did all three original automatic City/enrollment/disabled cycles (`food-driver-return-city-cycle-1`). A new normally generated setup/deliver/verify chain is still required.

Initial reproduction attempts are retained: baseline-1 did not compile due to a fixture collection type; baseline-2 failed whole-district preflight because it overlapped ordinary GameTest geometry, then was explicitly stopped after leaving later structures waiting. Neither qualifies the original controls. Baseline-3 uses a separate disposable site and finished with real XML. The Food-only profile ignores the optional diagnostic regex: baseline-3 executed 54 cases, the recovery 57, not just the named component. The original bounds/assertions stayed intact.

The full frozen `a8ee0008` suite is still running and has exposed two concrete failures so far: the original grounded bed-edge descent body assertion and the basic regional market journey's final checks. Preserve its final XML/world and investigate their original diagnostics; do not count this as a full pass. These runs predate the free-driver source change and do not require editing the integrated frozen checkout during execution.

December 9 resumed completion work: `generated-supply-deliver-a8ee0008-2` finished FAILED at the unchanged 6,000-tick guard, with unchanged source inputs and original world retained. Its one bread order (sequence 46) physically arrived and was paid, but had no observed return or second order. Do not reopen `completion-food-chain-a8ee-2` as acceptance and do not start its third process. Source had 3,016 actual gold and other current demand, so insolvency is not established. Observation-only arbitration first held new internal dispatch at tick 2,140; the returning day driver did not reach the dock until near 5,400. Existing free-driver movement shares the twelve-citizen appearance cursor across 124 citizens, so cached short route legs can wait 220 ticks between owner visits. A native reproduction and bounded loaded-driver continuation are the next investigation, not yet an accepted production fix.

The actual native source-storage-loss journey passed (`municipal-source-loss-native-1`, one case, normal native stop and unchanged inputs): original paid cargo traversed the same real road/body after native barrel destruction, exact remaining stock/tool survived as original drops, vendor payment and whole-owner encoding stayed exact, and no source inventory was recreated. Final native/provider/client compilation also passed (`municipal-source-loss-compile-2`). The complete unfiltered `a8ee0008` suite is now running separately as `original-unfiltered-native-a8ee0008-2` (session 54052); keep the integrated frozen checkout unchanged.

The single frozen `a8ee0008` Food setup retry passed in 15m05 with unchanged source inputs and normal native stop (`generated-supply-setup-a8ee0008-2`, world `completion-food-chain-a8ee-2`). Both independent readers accepted the original exported stopped-owner bytes: generated supply stage `setup` and the exact v10 shop reservation. Its real second process, `generated-supply-deliver-a8ee0008-2`, is running on that same source and world (session 32644). Automatic enrollment succeeded at ordinary tick 200; delivery/return acceptance remains pending. Do not start third-process verification unless the two native deliveries/returns and both independent delivery readers pass. Setup trace confirms the day warehouse driver received an internal order at Food tick 80 while the City shop was still unbound; this is an observation, not yet a proven dispatch defect.

A new source-loss native freight component is prepared in the main checkout: destroy the actual source barrel only after the original paid parcel has physically traversed half the road, account for its real remaining stock/tool drops, retain the existing whole-owner equality and movement/payment assertions, and require delivery without recreating the source. Final native/provider/client compilation passed with unchanged inputs (`municipal-source-loss-compile-2`); cleanup narrows owned drops by original UUID. Native execution remains pending. No source-loss journey pass is claimed.

December 9 startup checkpoint: the frozen combined source is `a8ee00086dc9849c5a6e79aff8ca908c1fcee6b5`, including the optional-Society profile, exact v10 reader and observation-only Food diagnostics. `original-unfiltered-native-a8ee0008-1` and `generated-supply-setup-a8ee0008-1` both failed before Minecraft launch when Windows rejected Java memory allocation (DOS 1455); neither produced native acceptance. Their process records retain unchanged source inputs and the startup failure. Do not count either as a gameplay result or waive any existing bound. A single fresh Food setup retry, `generated-supply-setup-a8ee0008-2` in world `completion-food-chain-a8ee-2`, has reached native startup. Leave both frozen checkouts unchanged; run the full unfiltered successor separately after the generated process finishes. The earlier targeted passes remain scoped evidence. No Citylife publication or release has occurred.

Latest December 9 checkpoint supersedes the earlier unconditional detached-read deferral: the first unfiltered `7be4e7bc` run exposed the original unpublished-Monarch authentication assertion. The corrected loader still projects the unverified human power boundary and invokes native recalculation when those core powers actually change; unchanged ordinary profiles retain their original valuation cache. All 44 native growth/power, Monarch combat, reconstruction and both regional freight controls passed (`native-profile-monarch-boundary-1`), including unchanged captured-profile equality and a new explicit unverified-power input control that grants no money or progression. All 1,620 JVM cases passed again on the combined successor (`profile-boundary-food-combined-jvm-1`). The native original assertions and retained profile fixture are unchanged.

That unfiltered run then stopped without final XML when the automatic Food fixture reached readiness after its original 3,200-tick setup guard and wrapped the failed assertion in a server-aborting Error. Its world/log/crash remain retained; this is not a complete native pass. Setup now observes at most one of its already-declared search chunks as FULL per ordinary setup tick before publishing a courier. All three original automatic/enrollment/disabled Food cases passed with native setup exactly 90 ticks (`food-automatic-full-chunk-1`); original setup and gameplay limits remain unchanged. Prerequisite errors now report through the native GameTest failure mechanism so one failed setup cannot abort all remaining checks.

The second actual Food process at frozen `897b8e2c` failed the unchanged 6,000-tick bound (`generated-supply-deliver-897b8e2c-1`). One bread consignment (sequence 48, eight units/32 gold) physically arrived but was not yet payable: its original due tick was 6,207 and the stopped Food clock 6,200. It was admitted only about 212 observed ticks before failure; no second journey or return was certified. Keep world `completion-food-chain-897b-1` unchanged and never reopen it as an acceptance retry. Late competition/admission remains under investigation; the own-entrance correction alone does not close this chain. Existing generated-proof mode now emits observation-only arbitration/enrollment reasons and immutable stock/demand/body facts; this adds no binding, dispatch, clock, item, path or payment mutation and default gameplay emits no trace.

The broader Society-absent source profile needed its six Society-owned finite component holders excluded alongside the existing Society fixture exclusion. It compiled and passed the genuine unmanaged-native-Hunter absence boundary (`reconstruction-optional-society-absent-2`, one actual native case); the selected Food names are not present in that profile and are not counted. All 53 Food absence cases have separate prior evidence. The updated explicit v10 reservation reader and all 17 supply/reservation Python controls passed; its separately hashed reader accepted the unchanged `897b8e2c` setup observation. These profile/reader changes are committed in `c675d4d1` and `e399b8cf`, with no release, Citylife push, main merge or active-pack change.

December 9 combined-failure continuation: all 40 selected original growth/power ownership, native reconstruction and both physical regional freight cases passed together (`native-profile-ownership-recovery-1`), as did all 1,620 JVM cases (`reconstruction-profile-combined-jvm-1`). The f9 full-suite reconstruction failure was reproduced with an actual idle native Hunter, whose type is in the MONSTER category. The corrected threat boundary exempts only its already-published exact healthy Society identity while operationally idle and outside the cell. Live combat targets, escape provenance, unknown identity and actual cell occupancy retain their original unpaid holds. The initial active-target fixture used an allied player that native targeting refused; its corrected real hostile target is published beyond the repair exclusion radius and explicitly observed as the Hunter's current target. The original clearance and all five new native controls passed; original repair budgets, prices, block predicates and assertions remain intact.

The two f9 regional whole-owner equality failures also have an exact bounded reproduction: original retained `world/regional-owner-roundtrip/before.nbt` SHA-256 `5dd8db8983c0e19c824d67da19c6ac093d3f8e1f062d26b37bed11c7a349ea18` versus after `dbc2294a59171ead020adaa8515b78399dc9ec78a9c99726d0cbe40ddf20550b`. The unchanged typed profile at index 1190 differs only in `marketValue` (6,700 -> 6,600). Its 1,832-byte derived fixture SHA-256 is `0ba89796d1dd7db50ce7cd4d3fef717c4cbb4ad4cf860d35dd2b6554fde2b19e`; every original typed field was verified equal after extraction, without editing the retained world. The original decoder reproduced that sole mutation (`reconstruction-and-profile-read-baseline-1`). Valid growth decoding no longer invokes native progression/economy recalculation on a detached character before its owner and other extension records exist. The unchanged bounded live-owner sweep still projects growth; the new native control observes 6,700 -> 6,700 and complete saved-tag equality, and all original native growth, power and freight controls passed. No assertion normalization or native economy-field overwrite is used.

The clean frozen Food checkout at `897b8e2c51840ea3a5b8576b8e3884a7ca699204` passed new setup (`generated-supply-setup-897b8e2c-1`, world `completion-food-chain-897b-1`) with normal native stop and unchanged inputs in 14m34. The original generated-supply reader passed its exported stopped bytes. The complementary reservation reader initially rejected the new exact v10 policy name; actual geometry and service flags were correct (1,282 initial cells, zero superstructure, no property/business registration). Its pending source update explicitly admits only that known policy, retaining every geometry, absence, funding and exact-reopen predicate; all 17 supply/reservation Python tests passed. The original setup was accepted by that independent updated reader, whose hash is retained separately in `independent-municipal-reservation-reader.json`. Second actual process `generated-supply-deliver-897b8e2c-1` is running against the unchanged original world/source. Do not run a third process until that stage and both independent readers pass. These Food checks predate the newer reconstruction/profile-read fixes.

December 9 public material continuation supersedes the earlier inactive-proposal note: original per-city public workshops can now buy actual surplus plain material from an adjacent permitted peer country, reserving its current recipe demand and original hundred-gold reserve including the actual native road fare. The original parcel owns the sole exact native item and purchase escrow; its immutable vendor receives the original price only after physical arrival and whole-stack insertion in the real public target barrel. Source demand is retained, full/changed native storage holds cargo, player claim/cancel cannot appropriate these orders, and both elapsed transport lanes remain denied. Original native crash/tow attachments are reused; a returned order keeps its non-null terminal ticket receipt while awaiting bounded rebooking from its actually reached stop. Retry work shares the original parcel cursor. No synthetic restock, replacement item, separate public account or copied vehicle inventory is added. Existing schema-1 City worlds retain exact older contracts; these optional closed receipts require the existing municipal schema 2 and exact original district suppliers.

All 1,620 JVM cases passed on the combined input (`municipal-food-combined-jvm-1`). Nine native cases passed together with normal stop and unchanged source inputs (`municipal-material-native-verified-1`): four real 1,489-block public material journeys (normal purchase, full native destination inventory/actual released capacity, five-block limited-treasury purchase with its actual three-gold fare, and returned-order native whole-extension reload/rebooking without another purchase), the original player parcel save/load/arrival control, all three original lectern movement controls, and original native-gate reconstruction resumption. The source barrel's original pickaxe, remaining material, vendor wages/sales, public reserve and joined City/transport gold remain accounted for. The reload case replaces only the complete native-decoded extension before any carrier publication; it does not claim a process restart or crash/tow qualification. Earlier fixture mistakes (invalid partial district reservation; overlooked commissioning pickaxe; wages; earned public fare still in or already transferred from the transport owner) are retained as failed checks rather than gameplay passes.

Generated Food still has no accepted two-delivery/third-process chain. The new exact native own-entrance reproduction fails against the earlier implementation (`food-own-entrance-baseline-1`, 52/53 pass): a chef standing just outside its own factory entrance takes a district circuit before entering. Its unchanged doorway/body/600-tick component passes after restricting the direct itinerary to the actual containing site or within two blocks of that same site's entrance; farther outside and cross-site itineraries retain their corridors. All 53 Society-absent native Food controls passed (`food-own-entrance-recovery-1`), including the original blocked corridor, waypoint recovery, saved policies and absence controls. This is a scoped component; a new frozen normally generated setup/deliver/verify chain remains required.

December 9 continuation: the unfiltered `f9d38265` run reproduced AIRBORNE because native Brain replaced the admitted precise work path with an earlier walk intent after genuine endpoint retirement. Production precise admission now supersedes only a conflicting earlier WALK_TARGET after successful native admission; home, schedules, activities, matching intent and refused/ordinary requests remain intact. All seven native original lectern and new intent controls passed with unchanged inputs and normal stop (`precise-transit-intent-native-4`). The failed synchronous test setup (before actual ground support) and its corrected native-gravity setup are retained separately. The complete suite still needs a successor run; its new regional stress failure reports only inherited background Hunter derived `marketValue` differences on whole-native save/load, with no extension/item difference in the first 32 diagnostics. Do not weaken its original equality assertion or claim a full pass.

The frozen generated Food retry at `3c0b198b` passed setup and independent primary readers, but delivery failed the unchanged 6,000-tick bound: one paid/arrived bread journey, no second journey, no pending City cargo, and no returned-dock observation. Original world `completion-food-chain-3c0b-1` and failure diagnostics are retained; never reopen it as an acceptance retry. Source stock lacks the remaining demanded staples. The original courier's native last-path tick is 5,500, last progress 5,640, actual stopped pose `(466947.6272,72,-154118.4003)`, Food clock 6,200, no WALK_TARGET/PATH memory. Cached prior district route still points from the distant supermarket to the original warehouse dock. Investigate the current hold/search/target scheduling before changing behavior. Third-process verification is not authorized by this failed chain.

Uncommitted municipal material-order model/intake changes are incomplete and inactive, with an external dispatcher proposal under this chat's `work/citylife-completion/proposals`; no public regional-material gameplay claim. All previously open complete development, reconstruction, restart, rendered/performance and combined checks remain required.

The active isolated branch is `review/citylife-completion-20261208`. The user's instruction is to finish **all remaining Citylife development**, including generated businesses and complete food-district placement, automatic and regional supply, utilities, autonomous growth, reconstruction, branch integration and combined acceptance. Completing a storefront or another bounded increment does not complete this task. Main, source feature branches, player worlds and active pack remain unchanged.

The branch reconciles the original Citylife (`bb89da106d4c2c8de44f3fcda0b7da16712dd38d`), shopping (`7d9d2bc61dc6aced0b65517a0aabdc6e5c1e2760`) and recovery (`f6de61bb42a16e4d277ab7b00d2c2a6faeff0c7b`) sources with storefront source `1c78c08e8ee2821278e6e0290360d181b3be8420`. Saved ownership, finite supplier authority, native clocks/budgets and original travel limits are retained.

New completion work adds a versioned nineteen-premise perimeter layout, saved automatic supplier selection through original primary checkpoints, and a distinct fresh workshop autonomy policy for finite native hardware recipes and restricted actual material intake. Selection can be disabled while existing finite deliveries continue. Historical food layouts and workshop policies retain their exact contracts. Planned native lot snapshots capture the original road owner's final grade before asynchronous planning. The stock provider package binds its six actual classes and all three Java inputs. An obstructed Windows save directory cannot authorize a replacement ledger.

Local checks are attributed to input manifests in this chat's `work/citylife-completion/verification`: all 1,607 JVM tests passed; 48 absent-Society food cases passed before the additional saved-policy case; three local supply cases passed, including automatic binding and two actual deliveries/returns with the development pilot off; twelve hardware and custody controls passed; all eighteen package-policy tests passed. These are scoped checks, not full gameplay acceptance. The frozen `19b41a31` construction profile passed actual fresh generation and actual process reopen; both original construction and development-reservation verifiers accepted it. The new food-generation source passed all 1,607 JVM tests, 51 Society-absent native Food cases, construction/provider/native/client compilation, and 53 focused Python reader controls. New normal-food native fresh/reopen, restart chains, original whole journeys (including the AIRBORNE assertion), rendered/performance evidence and combined CI remain required. The broader Python run finished with 1,752 cases, 10 failures, 31 errors and 8 skips; Windows fixture portability, symlink privileges and environment issues remain separately tracked. Focused fixes do not convert that result into a full pass.

Complete nineteen-premise food compounds now reserve dry perimeter land before native FEATURES, with a paired original retail doorway inside the unchanged local courier bound. The original infrastructure manifest freezes geometry; independent primary checkpoints admit the original Food queue before normal commissioning or actor/stock bootstrap. Missing or corrupt bound Food primaries pause without reseeding. A fair bounded queue avoids unloaded districts starving loaded districts. Old worlds retain their original manifests and explicit creation-off choices remain off. Fresh explicit full native civilization includes Food by default (dedicated server opt-out: `huntersgates.disableCityFood`); this is not a migration. The added normal-generation observer and independent saved-owner reader still require their actual fresh/reopen run.

The new saved planner lineage 2 searches the actual native-city perimeter before spending the existing 2,048-candidate budget. Original planner overloads and missing-lineage saves retain lineage 1 exactly; unknown or mistyped lineage values quarantine. Nine selected native planning/layout/housing/asset controls passed, including 512-, 1,024- and 2,048-block city cores. Full generated-world qualification of this lineage remains separate.

The first normally generated Food world at `a94d9972` failed before fixture startup because the original road-furniture owner required a second driveway for the Food compound. Its world and crash evidence are retained; Gradle zero was rejected for missing native completion. A shared original-facility road-access classification now preserves Food as an obstacle and binds access/signs only to the paired shop. All 51 Society-absent native Food cases passed with that actual road/access/furniture composition. The fresh/reopen run must be repeated.

The attempted unfiltered built-in Credits run at `54415a6a` cannot qualify original Gold-funded fixtures. Both original workshop/prize native controls passed in an independent preserved-wallet run. The mismatched isolated JVM was deliberately stopped, with all partial logs/world retained and no final XML/pass claim. The complete unfiltered preserved-wallet suite is running separately in its frozen `54415a6a` checkout.

Normal complete-food generation and real process reopen passed at frozen `8f6fb512cd530d822e303b3b1d39cd438f4cbe93`: 409 facilities, all nineteen observed original Food premises commissioned by the normal queue, and unchanged geometry/worker UUIDs on reopen without terrain resampling. The original construction and development-reservation readers and additional Food primary reader accepted both observations. The Food reader was corrected to the original Java name-UUID formula (rather than the explicitly custom local-pilot labels); its exact reader hash is retained separately. Original fresh saved bytes were exported as evidence before reopening the actual unchanged world path. This does not certify natural purchases, local generated deliveries, regional freight or rendered gameplay.

Fresh supplier policy v7 records its original destroyed stock barrel and can consume its actual surviving public native barrel drop into one empty replacement through the existing engineer/repair/payment owners. Native drop target UUID and typed original-plan marker prevent private or foreign salvage admission. It never snapshots/replays contents. Older supplier policies retain their original lost-locker hold. Bounded native attendance and pathfinding use only loaded original workshop cells. All 1,607 JVM checks and fifteen native hardware/salvage/legacy controls passed; full ordinary-world walking and upstream replenishment remain required.

The original unfiltered preserved-wallet native run completed all 1,474 cases at frozen `54415a6a`: 1,463 passed, eleven failed. Actual XML/world/logs are retained. Failures include MTR fleet disk-reopen equality, five cargo-death prerequisite cases, hidden-bus admission, housing movement, two native responder materializations, and the template-portfolio fixture assuming every new composite kind has a generic lectern. Preserve original bounds/assertions; diagnose and fix rather than waive. The complete Python retry executed 1,837 cases with one failure, 36 errors and nine skips, including unavailable Windows symlink privileges and stale shared-inspector/receipt fixtures. Focused source/receipt fixes are in progress.

The user explicitly approved the tested companion inspector publication. Studio commit `f5ba0d115e5a9aa41b4c22b9b17ca6a988ce9eac` is independently retrievable on `review/citylife-provider-inspector-20261208` in Minecraft-Test-Studio; its exact tree and Git blob identities now bind the shared mirror. All 24 companion cases and 83 focused package/delivery/reader cases passed (two existing conditional skips in the latter). The inspector keeps both independently selected, closed historical and current inventories; a candidate cannot select its own policy. This approval does not authorize a Hunters main merge or release.

The complete Python run at `50461e6209eb3c5bddecfac7e548e744184f0c45` executed 1,838 cases: 1,818 passed, ten skipped, ten errors, zero assertion failures. Every error is WinError1314 while creating a security-test symlink. The original controls remain unchanged and require a host with symlink support; the suite is not a full pass. Public Maven throttling was retained with its ordinary dependency retries.

Seven focused native regressions passed after original paid startup restocking was moved before authored shop damage and the composite Food fixture used its original nineteen-premise asset/paired retail reservation. All original cargo assertions and bounds remain. MTR disk reopen passed in isolation; its earlier unfiltered failure remains a combined-run concern with new bounded passive field observations. The hidden-bus fixture now retains its complete immutable plan and cleans up failed construction instead of leaking a partial utility cohort. Both native responder cases passed in isolation; a new unfiltered run must check their interaction with the corrected fixture.

Native evidence identified actual automobile damage to the house engineer. Drivers now anticipate bounded observed pedestrian motion through relative native-body sweeps, using only normal braking inputs. All 1,607 JVM tests passed, and seven focused traffic cases passed twice, including a new actual walking crossing, stationary and unrelated-body controls, diagonal/opposing taxis and hidden-bus admission. The full original HOUSE then passed separately with all 391 paid steps, 82 pickups, deed settlement, actual paid travel and occupancy by both original resident bodies. All original construction, movement, money and 2,400-tick occupancy assertions remain. Four supported stationary observers now stand clear of the native taxi approach and cover the released engineer's legitimate shopping; ordinary culling and traffic safety remain enabled. Earlier failed worlds and partial completion reports remain evidence, never acceptance.

Larger native disaster observations now retain multiple original 128-cell repair jobs per facility, reserving the unchanged 256-job capacity across interleaved facilities. The original three-argument destruction adapter keeps its 512-position contract; Citylife explicitly requests a bounded 65,536-position observation copy while preserving the separate destruction journal and actual native explosion list. Four actual blast pulses destroyed 1,024 declared glass cells; all 1,025 original public records (including the original supporting block) survived in nine strict unpaid jobs. Native job-capacity, historical-adapter/journal-exclusion and original private-inventory/replacement controls passed. All 1,607 JVM tests passed with the production change. The first test's single-blast 256-cell result is retained; the successor uses ready fixture chunks and successive real ticks, without changing native destruction policy or budgets. This proves larger pre-damage capture and same-process strict owner round-trip, not an ordinary complete material-backed reconstruction journey or server restart.

The second original unfiltered preserved-wallet native run completed all 1,478 cases at frozen `4586047f`: 1,475 passed and three failed, with unchanged source inputs. MTR disk reopen and both previously failing native responders passed in this complete run. Remaining failures were the AIRBORNE lectern fixture's observation of a completed native path, full HOUSE engineer view retirement at a west stance just beyond its observer radius, and the owned-car fixture's entity-IO prerequisite. All original failed worlds, XML and observations are retained. The focused correction adds a fixed initial native random seed, a fifth stationary observer on the existing workshop roof, and a bounded ordinary tick slice for entity IO, retaining original gameplay bounds and assertions. Its first attempt recorded full HOUSE completion but then crashed when the ownership fixture briefly exposed modern activation to an uninitialized native generation failure owner; no final XML was produced, so the attempt does not qualify. The successor installs that ordinary prerequisite before the fixture's scoped activation. All five cases then passed together with actual final XML, unchanged source inputs and normal saving: all three lectern controls, original owned-car transactions, and full HOUSE with 391 paid steps, 82 pickups, 17,262 build ticks and 280 occupancy ticks. A new complete unfiltered run remains required.

Outstanding implementation includes regional freight/resource replenishment, wider municipal service coverage and storage-loss recovery, population-driven expansion beyond the existing reserved pilots, larger material-backed disaster reconstruction journeys, and full normal-generated retail/delivery/rendered acceptance. Preserve original failed evidence. Do not merge, release, activate the pack, or claim Citylife finished while any accepted scope remains open.

An explicit isolated `cityFoodSupplyProof` continuation now observes normally generated original Food workers after commissioning, waits for the ordinary automatic enrollment owner, and requires two observed native delivery/return journeys and matching independent Food/Society primary receipts. It supplies no stock, money, actors, bindings, extra simulation ticks or arrival claims. The original twenty-minute construction cap, local 24-block courier limit and native movement remain. Its native/provider/client sources compile; nine focused Python reader controls passed, including duplicate/foreign courier, missing motion, forged source/receiver and rolled-back reopen evidence. Actual fresh-world and process-reopen runs are still required; the earlier generation-only runs do not qualify automatic generated deliveries.

Fresh workshop policy v8 adds current-demand native stone-to-smooth-stone and quartz-block-to-smooth-quartz processing, including the existing native slab/stair prerequisite. The original engineer, stock barrel, finite coal/mining owner and actual native furnace own work and all material. No cook progress, output, money or future-job demand is fabricated. Voluntary raw intake accounts for matching material already cooking; saved v7 and earlier policies do not gain this capability. All 1,607 JVM cases and seven native cases passed with unchanged source inputs: both original mining/smelting journeys, actual stone/slab and quartz cooking with native walking and at least 199 elapsed cooking ticks, finite paid raw intake, duplicate-cooking denial and legacy authority. These are authored finite workshop journeys and endpoint controls, not natural raw sourcing, regional freight, a full material chain or restart acceptance.

The third unfiltered native run at frozen `0c898648` completed all 1,481 cases: 1,478 passed and three failed, with unchanged source inputs. Full HOUSE passed with 391 paid steps, 82 pickups, 18,451 build ticks and 1,800 occupancy ticks; the original vehicle-ownership case and MTR disk reopen passed. Its AIRBORNE lectern case failed again despite the initial seed: passive observations show the genuine native path retired, then ordinary Brain installed another path before the late test checkpoint. The five-case correction remains a focused pass, not a robust complete-suite qualification. Two additional previously passing controls failed in this attempt: unpaid Iron melee readiness and the original 90-second native charter-expiry wall guard. Preserve those observations and bounds; do not infer a new product defect or an accepted resource excuse from the failures alone.

The first generated-supply attempt at frozen `da06f9b6` failed the unchanged twenty-real-minute construction guard. Gradle zero was rejected. Its retained world had nineteen commissioned Food premises, the paired registered retail shop, completed native Society bootstrap and 24 internal Food deliveries at native Food clock 4,500, but no finite Citylife binding. Live read-only inspections found no native Society primary before shutdown; the original enrollment guard correctly requires that checkpoint. The proof now uses three real native processes: generated readiness and ordinary shutdown; actual automatic binding, two deliveries/returns and ordinary shutdown; then reopening those exact saved receipts. Each process keeps the original twenty-minute cap and the new observer's 6,000-tick bound. Stage separation and preserved original stopped-owner bytes are independently required. The original native Society file has a separate exact hash receipt because the unchanged construction-owner hash map admits only `huntersgates_` filenames. Native hospital hash observations retain every original block read and identical bytes, while caching immutable BlockState encodings to avoid repeated text allocation. The revised native/provider/client source compiles and ten independent reader controls pass; actual three-process qualification is pending.

The three-process generated-supply setup at frozen `171abf1d975541090f3f710340d4aa129d62ad1f` passed with normal shutdown after 913,582 ms. The independent construction/Food/generated-supply setup readers and original development-reservation reader passed against exported original stopped-owner bytes. Its subsequent actual-process delivery phase failed the unchanged 6,000 ordinary tick guard: automatic enrollment succeeded and the exact original warehouse was bound, but no City supply journey was admitted. Its retained stopped Food primary records 35 internal Food deliveries, 52 allocated shipments and 17 outstanding internal shipments; no successful delivery or third-process qualification is claimed.

Dispatch arbitration now gives a funded, operational, bound City order an opportunity to use the original returning driver before another internal Food reservation. A real City reservation gives the next internal order priority; existing cargo is never interrupted and the original docking, payment, save and native arrival barriers remain. This transient fairness state owns no cargo or money. The first change passed all 1,609 JVM cases and the original three native supply scenarios with unchanged inputs. Additional native controls verify that unbound shops, blocked doors and a disabled Food controller cannot hold internal dispatch. Optional cuisine rotation also displaced ordinary City staples from warehouse purchasing targets; the successor retains the four existing staple targets alongside rotating optional demand, requiring actual finite stock, drivers and funds. All 1,610 JVM cases and all three native supply scenarios passed with unchanged inputs; the automatic native case requires the new dispatch controls before reporting success. A fresh three-process generated-world attempt remains required; these authored local controls do not qualify the formerly stalled generated world.

The attempted initial native REST schedule for the AIRBORNE lectern fixture failed its original 600-tick assertion again. WORK, OBSTRUCTED, unpaid Iron and charter controls passed in that five-case attempt. The ineffective REST change was fully reverted. The successor uses the existing native post-navigation/pre-Brain observer for AIRBORNE as well as WORK and OBSTRUCTED, removing only the late duplicate observer. All original ground, exact path identity, later actual gravity/airborne state, movement, cargo, money and timing assertions remain; the ordinary native Brain still runs after the observation. All seven selected native lectern/floor, unpaid Iron and charter controls passed with unchanged source inputs and actual final XML (`native-endpoint-observer-controls-1`). This remains a focused pass requiring a new complete suite. Do not treat native REST as suppressing Brownian wandering, seed-hunt, suppress Brain/gravity, or waive the original airborne/path identity assertion.

The successor generated-supply setup at frozen `403bab9a8cffd7d0d7510020e2b450789fa320f0` passed with normal shutdown, unchanged inputs and 932,447 ms reported elapsed time. The independent generated-supply/setup, underlying construction/Food and original development-reservation readers passed against exported original stopped-owner bytes. Thread observation during quiet startup found native MTR rail-curve fitting; the run was not stopped or given an extended guard. Its actual second-process delivery observation is running in the same world (`completion-food-chain-403b-1`); no delivery or third-process pass is yet claimed.

Physical regional market freight is now wired under a fresh-only v9 supplier capability, retaining all v8 finite processing and salvage capabilities. A purchased exact Commerce lot stays the sole serialized item; its existing City parcel and native road ticket are references in the same original Society owner. Original paid road booking, loaded native vehicle movement and original incident/tow recovery own transit; both the service scheduler and transport domain deny elapsed-time Hunter freight completion. Source/next-stop mapping and bilateral lawful regional routing remain strict. A recovered shipment records its actual recovery terminal for the next attempt. Native fare and refund use the original buyer wallet and existing one-active-trip bound. Commerce schema 2 is admitted only with known physical records, so older code cannot silently reinterpret cargo; unknown/mistyped/mixed/duplicate records fail closed. Original legacy schema-1 freight remains unchanged on older saved supplier policies. All 1,614 JVM cases and six selected native policy/save/legacy-auction/player-parcel/crash-recovery controls passed with unchanged inputs; the first compile's two visibility errors were corrected before those checks. These controls do not qualify a new regional Hunter cargo vehicle journey, an actual restart, public construction material replenishment, multimodal freight or sustained fleet replacement. Those journeys and the existing bounded 512-vehicle fleet limit still require implementation/qualification work; do not claim the regional scope complete.

The actual second-process Food delivery run at frozen `403bab9a` failed its unchanged 6,000-tick guard. It admitted one genuine eight-bread shipment (sequence 43) but did not observe arrival/payment/return: the original day driver remained near `(466948.4342,72,-154112.9497)` with its exact pending cargo; the failed world/report remain retained. Read-only inspection of original stopped MCA bytes shows continuous floor and an iron-bar forecourt post at `(466948,72,-154114)`, beside a two-high stone-brick road retaining wall immediately southwest. Four source-region SHA receipts and the read-only inspection script are in the external completion work directory. Do not reopen this failed world as acceptance. A fresh-only retail v2 clearing only the four ornamental post-column cells is being tested against the unchanged v1 geometry; it is uncommitted and not yet qualified. Public entrance, kiosk, footprint, ledger and saved v1 policy are retained. The initial captured-corner test exhausted its unpaced fixture readiness bound; a bounded ordinary 50 ms native task slice is now being tested without extending that bound.

The new authored regional native journey uses real separate 1,024-block national bounds, an original 1,151-block constructed road, fixed supported observers and a real funded exact native auction item. Its first attempts failed fixture prerequisites (wrong imports, missing original foundation anchor); the successor observer used an unsupported lateral road sample and was corrected to derive a supported off-road position from the measured road heading. The next attempt drove 379 blocks over 1,004 observations before an unexpected carrier object change tripped its strict continuity assertion. Follow-up passive evidence identifies one route and leg zero, the same vehicle UUID, and a new body reset from `(1299587.6542,72,1300002.4734)` to its original departure `(1299503.5,72,1300256.5)`. This is not an intermediate route transfer. No regional journey pass is claimed; original saved observed physical pose must govern rematerialization, with missing/mismatched evidence held. The existing road owner already removes idle public fleet registrations at actual arrival, so the bounded 512-vehicle registry is not by itself proof of an ever-growing completed fleet.

The captured Food corner comparison rejected the proposed geometry explanation: unchanged v1 reached its actual public entrance through native walking. All three uncommitted retail-v2 production changes were restored to committed source, and the failed test/diff were preserved under external `proposals/rejected-retail-corner-20261208`. No versioned geometry change remains. Investigate the generated driver's runtime/crowd/panic/path state rather than treating the visible post as a proven obstruction. The uncommitted regional journey test is retained with stricter passive original-progress/retirement/observer observations; `regional-native-view-diagnostic-1` is running. Do not edit `addon/src` or build inputs until that run finishes.

Read-only stopped entity bytes show the generated Food courier's last path/progress request at tick 4,840 while the Food clock reached 6,200. Original region chunks in the westward moving search column `x=29181` are only `minecraft:initialize_light`; adjacent initial-search column `29182` is `minecraft:full`. Reservation-only fixture tickets did not cover the original navigation search after the body moved west. The generated-supply observer now exposes a bounded 81-chunk destination-centered area (unchanged 24-block local bound plus original 40-block search margin), one original FULL chunk per ordinary observer tick, only during the delivery stage. It never changes production chunk loading, readiness, movement, cargo or payment; all original 6,000-tick/20-minute guards remain. Its owned fixture tickets are released before normal native stop and original planned chunks must retain their native construction proof. Cargo is observed during preparation rather than hiding an early admission. All native/provider/client source compiles with this correction; the real three-process retry remains required.

The carrier diagnostic confirms a visible safety stall (`stuck=201`, observed native progress about 407) followed by retirement and a source-position recreation, rather than a route transfer. A fixture observer support was also at vehicle-clearance height on the next road segment; observer supports have been raised above road clearance without following or repositioning observers. Production now retains an authenticated visible cargo body during traffic holds and binds native market-freight restoration to its exact stored UUID/trip/leg/path/progress/pose; unknown evidence holds. Regional freight is held before generic disrupted-passenger rerouting, preserving its original parcel/ticket link.

The strict owner diagnostic retained complete original before/after NBT files. Its only difference was the test buyer's constructor-default ambition zero becoming one under the native loader's documented 1..100 clamp; the complete Society services envelope was exact. The authored buyer now starts with valid ambition 50. The original whole-root equality assertion remains unchanged. The first 1,151-block road journey then passed (`regional-native-road-journey-5`), observing 1,106.564 blocks of continuous native movement, the original exact item, one three-gold fare and actual country-1 arrival.

All eight native cases passed together in `regional-native-freight-combined-1`, with final original XML, unchanged inputs and normal shutdown. Both actual regional journeys and all six previous policy/save/legacy/player/crash controls passed. The stress journey retained one visible body through 1,101 consecutive stuck observations, then the ordinary density owner retired it. Two hundred real world ticks changed no cargo/position/payment; a generation-two native view with the same UUID resumed at the original stored pose and physically completed the journey. Twelve altered/missing snapshot credentials were denied without installing those test copies. Strict whole-native-owner round-trip passed midjourney. The complete 1,614 JVM cases passed in `regional-native-pose-jvm-1` (340 suites, zero failures/errors/skips), with unchanged input hashes. These remain authored finite native journeys, not a real process restart, naturally generated regional raw supply or full Citylife acceptance.

The isolated Food checkout advanced cleanly to observer source `a43f1fa394e4680bac46a39e6d3f13f4ded1eb0e`. A new disposable setup is running as `generated-supply-setup-a43f1fa3-1` / `completion-food-chain-a43f-1`; failed 403 bytes remain untouched. Its startup is making native Tellus hydrology/terrain progress and has published the original 12/32-site admission and road graph; no setup/delivery/third-process pass is claimed yet. All sixteen independent generated-supply and development-reservation reader tests passed in `supply-readers-a43f1fa3-1`. Wider municipal cohorts, repeated population-driven development, public raw-material freight/replenishment, material-backed reconstruction/restart, full combined native/Linux Python and rendered/performance acceptance remain open. No main-checkout native check is active after the eight-case run; the Food run remains independent in its frozen checkout.

---

The new municipal district capability is implemented but not yet selected by the fresh server default. It reuses existing reserved city groups and the original Society owner, public accounts, residents and native stock. Per-city project, household and finite ore receipts use closed Citylife schema 2; schema 1 is retained for older plans, and mixed/unknown/foreign/duplicate custody is rejected. Utilities allocate only within the same original site, supply/repair/intake select that site's actual workshop, and a bounded rotating development pass prevents the first global pilot from owning all future work. Existing geometry and saved template policies restore exactly. All 1,617 JVM cases passed (`municipal-district-owner-jvm-1`, 341 suites, no failures/errors/skips), and production/provider/native/client compilation passed. Four native planner, per-city actual water failure/intake, original bucket-courier and saved-policy controls passed together (`municipal-district-native-3`), with unchanged inputs, actual final XML and normal saving. The authored component's first setup left enough water capacity to serve both consumers; the next omitted the original government worksite stock container. Both failed worlds remain retained. The corrected fixture authors the actual containers and drains both source cisterns; exactly two local refill obligations remain, a real native bucket sale debits only that country's existing treasury, and the other city's supply/accounts remain intact. Actual multiple-city development journeys, repeat expansion, wider service types, activation and normal-generated qualification remain required.

Frozen Food setup `a43f1fa3` passed with normal stop after 1,026,774 ms, and both independent setup/reservation readers passed against original stopped-owner exports. Its actual delivery process failed the unchanged 6,000-tick bound after all 81 observer chunks were prepared. One City shipment was admitted and original paid receipt 42 transferred eight bread for 32 gold; two complete observed out-and-back journeys were not qualified. Original stopped primaries show 35 internal Food deliveries, six productions, City bread stock 32 and the other three staples at 24; warehouse bread remains 16 with the other three absent. At Food tick 6,200 the original day courier holds internal carrot shipment 48 awaiting pickup and stands at `(466962.4371,72,-154091.4431)`, with path request 6,200 and last block progress 6,000. The original geometry places that body inside the warehouse's back-right corner while its cached intermediate waypoint is outside at `(466965,72,-154086)`; its final original loading dock is `(466959,72,-154109)`. Investigate stale district-waypoint recovery using actual native navigation, without changing geometry, cargo, money, deadlines or credited arrival. The scratch route reader now explicitly supports the actual pinned Tellus `global_mercator_land_v2` dense coordinate encoding confirmed by startup and bytecode; vanilla BlockPos decoding is wrong for these saved packed longs. The failed a43 world must not be reused as acceptance. No native check is currently running after the four-case municipal pass.

The captured warehouse corner now has a native regression with unchanged original building geometry, a single declared body and its blocked cached waypoint. It fails to reach the dock with the original production code within the unchanged 1,000-tick fixture bound (`food-native-stale-route-baseline-1`). That diagnostic accidentally used preserved currency for the whole Society-absent Food profile and also failed its original Credits-opening assertion; this profile mismatch remains recorded, not a new wallet regression. Blocked district movement now discards only its transient waypoint cache after more than 200 real ticks without block progress, recomputing from the actual body through the existing district planner. Native navigation, original endpoint/radius, panic, progress clock, items, funds and final arrival authority are unchanged. All 52 Society-absent native Food cases then passed using the proper built-in currency profile (`food-native-stale-route-recovery-1`), including the new recovery, original blocked service lane, identity and actual-arrival controls, with unchanged inputs and normal stop. Generated-supply failure diagnostics now retain bounded per-journey progress and native driver path counters. A new fresh setup/delivery/third-process attempt at this source remains required; do not reopen failed a43 as acceptance.

Fresh authorized worlds now select the tested per-city municipal capability when native Society is present, before the original road-grade solve. The existing-world restoration branch remains unchanged and Society-absent generation does not reserve unsupported housing. All production/provider/native/client compilation passed (`municipal-district-default-compile-1`). The complete 1,617 JVM cases also passed with the Food waypoint recovery (`food-waypoint-recovery-jvm-1`), unchanged inputs. The independent Food checkout advanced cleanly to `3c0b198bd7be60287fcd3e20e7a7e8ec327d86d3`, and new setup `generated-supply-setup-3c0b198b-1` / `completion-food-chain-3c0b-1` is running in a new disposable world. This checkpoint predates fresh municipal default selection, so it cannot qualify that successor's normal-generated municipal gameplay. A new unfiltered native run is being prepared in the separate integrated checkout; broader accepted scope still remains open.

# Unified gameplay and system integration — December 7, 2026

The isolated `integration/system-stability-unified-20261207` candidate combines
unified source `fc4884222b07427c374c5de17b09fc8fa5df14d5` (PR #254), system
integration `8e99696b0ba32a3b17a748e523228169df73d97a` (PR #247), monster
intelligence `83562e17fb9e3d9db0e40a70f3bdaa21220bad2d` (PR #191), and native NPC
locomotion `b3dcdaf111b0031fc2b457a9f3165af9f42c7974` (PR #194). It preserves
accepted main Food/Credits, the existing Monarch/NPC progression, Phase 8,
paid transport and shared system owners. Independent feature branches, player
worlds and active pack pins are unchanged.

The follow-up correction source `cb01bbae76308381c53373158dd158f87d23d295` passed
all 1,469 Java tests, production/native/client compilation, archive/provider
inspection, and seven selected native summon/support/aircraft cases. Separate
beam absence/wallet checks and actual Linux legacy-save migration also passed at
their recorded sources. The first hosted candidate failed six execution leaves;
the original journey total remains strict and its baseline comparison does not
establish a new clock or planner defect. A local unfiltered native attempt exited
137 without final XML and supplies no full acceptance. See the
[correction records and exact scopes](docs/verification/unified-20261207/candidate-fixes/README.md).
The next complete hosted attempt, publication and installed-pack activation are
still required. The prepared ordinary schema-3 alpha.5 definition is inactive.

Initial executable checkpoint `109bdeb025964a9bf7576a75f5e8412eb7157218` passed a clean local
build, all 1,469 Java tests, all 1,359 Python checks and 53 selected native
regressions (42 intelligence plus 11 Iron/Frost/transport cases). Production,
native-test and client-test sources compile; the actual JAR passed strict
archive/provider inspection. The native run is filtered diagnosis, not full
acceptance. See the committed [local validation record](docs/verification/unified-20261207/local-validation.json)
and [original native XML](docs/verification/unified-20261207/native-focused.xml).
The authenticated GitHub upload reissued commit metadata. Uploaded executable
source `225d04a8b25f188b439fe94267090ef26cb7b46a` has the identical content tree;
[the source map](docs/verification/unified-20261207/uploaded-source-map.json) retains
every local/uploaded identity and verified ordered parent. Local test evidence
keeps its original identity; hosted acceptance must qualify the actual PR merge.

Schema 12 preserves both historical schema-10 layouts and schema 11 while
separating native observation/delivery/departure ticks from ecology dates. The
combined capped checkpoint round-trips 6,342,452 bytes within the finite 8 MB
limit. The native diagnostic selector is unified; the modern CI gate now
requires actual fresh nonempty XML from both original profiles even if a server
startup failure returns zero. Original fixture assertions, physics, payments
and test time limits remain intact.

The source uses the system lane's already reserved development version
`0.6.0-alpha.5`; this does not publish or replace any release. The optional native
parking provider's exact core-version contract stays aligned. All 35 required
Powers leaves in 12 groups and 141 critical steps preserve the prior 33 leaves
and 131 steps, and add independent Linux/Windows native legacy-save migration.
The original leaves, rendered NPC locomotion,
independent same-source compatibility, packaged qualification,
Windows delivery and separate activation gates remain required. Earlier-source
passes and this local merge are not combined gameplay acceptance. Obtain the
complete same-attempt Powers receipt and independent matching compatibility
receipt for this PR's exact synthetic merge before promoting to main. Native
rendering, full journeys, Windows custody, actual process restart, release and
separate pack activation remain pending. Newer unqualified Monarch, Phase 7,
compatibility-recovery and full-city candidate heads remain excluded.

See [the exact acceptance contract](docs/SYSTEM_INTEGRATION_ACCEPTANCE.md) and
[the unified integration record](docs/UNIFIED_GAMEPLAY_ALPHA4_INTEGRATION.md).
The following handoffs retain their historical source-specific scope.

## Historical PR #247 handoff

# System integration with current main — December 6, 2026

Continue on `integration/system-stability-finish-20261206`. This isolated successor
combines the frozen integration/airport correction `3338b4772f4919f75bb7d8ab59504d45ce94e1a3`
with main `83018d47e24310c6add022f7ed8db5d2216584bb` (Food and Credits / PR200).
The original PR218 branch and its evidence remain intact. This source incorporates
Food and Credits rather than maintaining the previous candidate's exclusion.

The combined development version remains `0.6.0-alpha.5`. Its actual source must
pass all **32** required Powers execution leaves, independent compatibility,
packaged qualification and the remaining delivery gates. See
[the current acceptance contract](docs/SYSTEM_INTEGRATION_ACCEPTANCE.md).
The original `de4a3b1` run ultimately passed travel and 19 of 23 execution leaves;
its three NPC failures and airport failure remain historical failures. Those
passes do not qualify this merge or main's additional unpaid-entry checks.

The combined source reuses main's original-core combat pickup, native charge and
supported approach behavior with their matching evidence readers. It preserves
integration's explicit provider identity, shared native owners, clock domains,
revision headroom, payment failure semantics, parking pilot and save protections.
Food/Credits tests and original wallet preservation are mandatory alongside these
integration checks. No acceptance, release, published bytes or activation is
claimed by this handoff. Preserve all player worlds and independent feature work.

The following handoffs describe their own older source snapshots and status.

## Previous frozen integration handoff

# System integration — combined development candidate

The current integration release candidate is **0.6.0-alpha.5**. Phase 7 PR #204
and Food/Credits PR #200 retain their distinct alpha.3 and alpha.4 source lanes;
neither full feature lane is included by this version assignment. The optional
parking provider remains the unpublished `0.1.0-parking-pilot.1` candidate and
requires this exact core version. Historical candidate and evidence records
below keep their original identities. Final acceptance, publication and
managed-pack activation remain required; the active alpha.1 definition is unchanged.

Current work continues on `integration/system-stability-completion-20261204`.
The shared stability and CityWorld provider sources are reconciled, including
bounded native street discovery, exact path reconstruction, current physical
clearance and preservation of pending native vehicle bodies. The receipt-clock
fix preserves steady rendered eye cues when native world time is corrected.
The original Living Time owner, destruction journal and regional telemetry
owners are also integrated. Destruction restrictions release only after the
original funded repair and physical restoration agree.

The city/transport pilot now includes explicit owner commissioning of actual
CityWorld `ParkingLot` endpoints. An immutable native variant in the existing
infrastructure owner records separate pedestrian service points, measured
connectors and original road berths. It uses the original CityLife public
property/bootstrap and existing paid taxi, parcel, ticket, escrow and native
vehicle owners. Native freight cannot arrive through abstract elapsed time.
This pilot does not create or claim completed buildings, other city facilities,
NPC services, private storage, rail, air or water endpoint contracts.

`/hgintegration ui` opens the native read-only diagnostic view. It reports
published owner health, transport counts, checkpoint file observations, clock
domains, measured performance, provider versions and local binding conflicts.
Paging, filtering, refresh and the native key editor preserve existing state.
See `docs/SYSTEM_DIAGNOSTICS_UI.md` for the exact observation boundaries.

Read `docs/SYSTEM_INTEGRATION_STABILITY.md` for the current scope and
`docs/modern-city-overhaul/NATIVE_STREET_ACCEPTANCE.md` and
`docs/modern-city-overhaul/NATIVE_PARKING_ACCEPTANCE.md` for the dedicated-server
street and paid endpoint proofs. All required original native, rendered, optional-mod
absence, Windows and independent compatibility checks remain mandatory on the
final exact source. A missing or incompatible commissioned native facility plan
is explicitly blocked. Component passes on earlier source trees and incomplete
local rendered attempts do not qualify the final candidate. No completion,
release or activation is asserted by this checkpoint.

## Reconciled source owners

The isolated system candidate now includes the exact destruction source
`c0f6bb774800a52933dbfd9d45f1d100bf6057ae` and Phase 8 regional telemetry source
`f49cb27f7e9034f4ee98e74bccb6a3a35bab2a1d` on the shared stability/provider base
`3f21dbbada4a03840bbec493eda03eeef606fbb9`. This is the published commit for
the exact tree originally checked locally as `100bd62f18ad650cd474b25cd9f9e380058ffe05`.
Their original histories and evidence
remain source-specific. Existing pack pins and the candidate version remain
unchanged. This record is not native combined acceptance, release or activation.
Read `docs/SYSTEM_INTEGRATION_STABILITY.md` for the remaining gates.

The following records retain each earlier branch's own scope and results.

# Historical source: Phase 8 simulation baseline

The user authorized starting Phase 8. Work is isolated on
`feature/phase8-simulation-baseline`, based on released main
`e0acb790c8fb7a35e0bcaa21a1b3b491ce120b28`.
Read [`docs/PHASE8_SIMULATION_BASELINE.md`](docs/PHASE8_SIMULATION_BASELINE.md)
for the scope, measurement boundaries, verification and remaining work.
The candidate version is `0.5.0-alpha.8-phase8.1`; the managed release pin is
unchanged. Preserve the ongoing Phase 6/7 and other development branches.
No Phase 8 final integration or release acceptance is implied by this kickoff.

The first slice is implemented and locally verified. Tested source
`93a455549c2c7ab4d65bd42c6720aefe61fbfe19` passed the build/compilation,
433 unit cases, 454 native cases and 291 native cases with optional Society
absent. The source-bound population report is measured. Use
`/huntersimulation status` to inspect bounded regional metrics as world owner
or administrator in the development candidate. See the baseline document for
the separate Python receipts and measurement limits.

Next: profile larger population tiers and the synchronous native daily pass;
prove injured-health continuity and real save/reopen; then coordinate the
shared simulation interfaces with the other development lanes. Final hosted,
rendered, integration and deployment gates remain separate. Keep the original
results; do not turn this initial measured cohort into a world-scale claim.


# Historical Phase 4 target: 0.6.0-alpha.3

Alpha.2 is already reserved for the independent Phase 6 release qualification at
6dbf81451f1718f97d61b16cbbeba03a386e5f7d. Preserve that branch/tag and published
bytes. Phase 4 uses the next unused immutable version, alpha.3. The new inactive
release draft remains incomplete until actual public addon bytes are verified.
No current pack definition, user world or installed runtime was changed by this
version reservation. Final combined-source acceptance remains mandatory.

The earlier candidate records below describe their named sources and versions.

# Phase 4 final integration - candidate, not published

Phase 4 remains the active completion task. PR #52 is not merged or accepted.
The previous candidate at 0eaeff54 retained the current published Sans alpha.1.
Its native run failed three asynchronous fixture-readiness cases, and coastal
endpoint preparation exceeded its unchanged 240-second step. The original
reports remain preserved; passing components do not override these failures.

Main advanced to 86bfb683 by merging Phase 6 during this acceptance attempt.
The isolated integration preserves that work, the original native/payment and
travel safety assertions, and the approved 75/78/90-minute complete journey
bounds. The two readiness/endpoint component corrections require actual
combined-source native/rendered acceptance. No alpha.2 publication, pack pin
replacement or Test Studio activation is authorized by an incomplete test.

The Phase 6 and earlier records below describe their named source checkpoints.
They remain evidence and are not the acceptance receipt for this integration.


# Phase 6 continuation — candidate, not released

## Current Phase 6 acceptance checkpoint

The active task remains **finish Phase 6**, target **0.6.0-alpha.2**, through
source acceptance, immutable publication and separate managed-pack activation.
[PR #190](https://github.com/anjo7778/Hunters-and-Gates/pull/190) remains in draft.
The exact original `0ca29a8f` / `0ecd167e` combined trial is not accepted:
Windows compilation failed its staff path filter; core NPC acquisition failed
one altar approach observation; native-modern failed landmark completion and
NPC Babylon target damage. The full journey completed its runtime and reopen,
then failed strict verification because an earlier public aircraft had already
left the native fleet before the save checkpoint. The original trial finished
with seventeen passing and four failed execution leaves. Original reports and the detailed source-specific
[completion status](docs/PHASE6_NATIVE_COMPLETION_STATUS.md) preserve those facts.
Its runtime completion does not override the failed strict gate.

The next source combines the reviewed Windows correction `5104bac2`, the
bounded altar recheck and strict evidence validation, and failure-only landmark
and Babylon observations. A reviewed verifier correction distinguishes
actual aircraft identity through arrival from the later current fleet's exact
save/reopen identity. A bounded read-only observation retains exact native path
evidence for finite final stops whose display metadata is zero; ordinary
arrival and finite-stop controls passed 64 focused Python tests. Purchased vehicle ownership and all paid-ticket checks
remain required. Every native owner, target, geometry, clock and
original acceptance bound remains authoritative. The assembled Python tooling
passed 826 tests; this is separate from final-source native/rendered acceptance.
Require all 21 final execution leaves, including both workshop providers, before
merge. No alpha.2 publication or activation has occurred.

Main has advanced through alpha.1 activation `c5a29912` and documentation/evidence
`d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee`. The next source retains the exact
active alpha.1 manifest and lock, all ten CF pins and six overrides, and the
completed Sans release material below. Alpha.1 acceptance does not qualify
Phase 6. Offline alpha.2 preparation is reconciled at `800057b1`; its actual
published alpha.2 JAR hash/size remain mandatory before the separate activation.

The earlier recovery record and preserved histories below apply to their named
sources. Their previous active-pin and remaining-task statements are historical.

## Delivered baseline: Sans 0.6.0-alpha.1

The active managed release is **0.6.0-alpha.1**. Sans implementation is delivered
through [source PR #165](https://github.com/anjo7778/Hunters-and-Gates/pull/165)
and [native preparation PR #197](https://github.com/anjo7778/Hunters-and-Gates/pull/197),
the [immutable release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.6.0-alpha.1),
and the separately verified pack activation. The
[release and activation receipt](docs/verification/sans-0.6.0-alpha.1.json)
records the exact source commits, source tree, public JAR size and hash,
component identities, native/rendered acceptance, published-pack compatibility,
and Windows installation/update/rollback/resync/repair evidence.

Start with the [Sans playable guide](docs/SANS_PLAYABLE_GUIDE.md),
[final design](docs/SANS_FINAL_DESIGN.md), and
[native staff scope](docs/WUKONG_STAFF_PORT.md). Sans retains 69 catalogue roots,
including four unavailable Authority/God roots. The included original JinGuBang
provider preserves four stances, 21 combos, native Focus and dodge; it grants no
independent Wukong spells. Agony and Moonless retain their original providers.

For use, close Minecraft and Prism, open Test Studio **0.5.1 or newer**, choose
**Hunters & Gates → Get latest build**, and confirm **Pack 0.6.0-alpha.1** and
**Powers 0.6.0-alpha.1** before launching. Publication and activation do not by
themselves update a user's local installation.

For maintenance, inspect current remote `main` and the receipt before editing.
Runtime changes require a new immutable version and the
[release procedure](docs/RELEASING.md). Keep the four unsupported qualification
roots unavailable until their actual native hooks are verified. Broader family
movesets, future Authority/God stages and empirical balance remain separate
work in the [roadmap](docs/ROADMAP.md).

The previous Phase 5 delivery record below is retained as historical release
evidence. It is not the acceptance record for the current Sans release.

## Preserved recovery and Phase 4 records

## Earlier recovery checkpoint reconstructed on 2026-12-03

This section was reconstructed after the execution environment reset from the
restored source/evidence checkpoint `61f9a8aa850899b1bca3b346394b35ce9f839cc2`
(tree `8c5d4635eb9b7777bbb2ef7275b0a8a854e2f855`), original retained reports
and exact GitHub source/artifact records. It is a new status summary, not a
claim that the lost local summary bytes were recovered.

- Candidate addon: **0.6.0-alpha.2**. [PR #190](https://github.com/anjo7778/Hunters-and-Gates/pull/190)
  collects the combined candidate after original integration checkpoint
  `779595a5a79f75ae678156d90376e2dbcc5beed4`. Component diagnostic passes remain
  separate evidence; this combined source must pass its complete gates.
- Active pack and published addon: **0.5.0-alpha.7**, with main at
  `e0acb790c8fb7a35e0bcaa21a1b3b491ce120b28` at this checkpoint. Preserve its ten
  CurseForge pins and existing first-party pin until the separate release and
  activation gates pass.
- The restored working candidate includes the reviewed workshop default change
  and component repairs. Neither restoration nor a component pass establishes
  final combined-source, publication or installed-pack acceptance.

## Evidence to continue from

| Source | Observed result | Retained record |
| --- | --- | --- |
| `779595` | Both actual providers passed all six workshop process cuts; the separate combined powers trial failed. | [Restart](docs/evidence/phase6-workshop-restart-779595/receipt.json), [failed integration trial](docs/evidence/phase6-integration-trial-779595/receipt.json) |
| `149a7e4c` | Default-on workshop source passed 55 required native cases on Linux and Windows, nine Windows checkpoint units, and six restart cuts on each provider. Its rendered client failed vault capture metadata after the real deposit. | [Workshop default](docs/evidence/phase6-workshop-default-149a7e4c/receipt.json), [original vault failure](docs/evidence/phase6-vault-capture-149a7e4c/receipt.json) |
| `80a9b81f` | Corrected rendered client passed all three strict verifiers, 3,528 checks and 400 primary captures, including both genuine reconnect sequences. | [Original client evidence](docs/evidence/phase6-client-80a9b81f/receipt.json) |
| `101069` / checkout `0af715ad` | Road occupancy source's actual native suite passed 605/605 and absence 402/402. | [Native road evidence](docs/evidence/phase6-road-native-101069/receipt.json) |
| `407ecd30` / checkout `b9384e61` | Shrine reservation source's actual native suite passed 608/608 and absence 405/405. | [Native shrine evidence](docs/evidence/phase6-shrine-native-407ecd30/receipt.json) |
| `1691583` | Strict coastal ferry component passed 179 checks, nine captures and real save/rejoin. Cold endpoint exploration took 236.398 seconds within the unchanged 240-second bound. The parallel rail component failed. | [Ferry originals and limits](docs/evidence/phase6-ferry-1691583/receipt.json) |
| `8c88f00d` | Three actual embedded diagnostic collectors passed 18 tooling scenarios, including 2 MiB single-line stress and 1,024/1,025-character boundaries. This is Python tooling evidence, not native Windows qualification. | [Collector run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47153820244), original compact report blob `617729adc82608471f5e4ed5592c2762b6d06f27` |
| `4719a744` | Dedicated genuine player, ordinary refusal and complete NPC-first acquisition/use/resale/reload each pass their strict native checks. Healthy return used zero injury-recovery cycles. | [Original NPC evidence](docs/evidence/phase6-npc-4719a744/receipt.json) |

## Concrete remaining work

1. Require the integrated NPC case to pass again. Source `4719a744` now passes
   its complete original God kill/core/return, funded frame, two complete
   native Society reloads, NPC-first ledger reload, ward, seven-cycle resale,
   paid player claim and final cooldown/token/replay checks. Both full native
   files preserve all 2,819 profiles within finite 64 MiB accounting and 8 MiB
   compressed-file limits. Its healthy return used zero recovery cycles; the
   conditional injured-return branch is not claimed as exercised. Earlier
   `48c723c` failed the 16 MiB fixture reader and `ac0fd148` failed before melee
   after one hit; those results stay failed. The integrated source adds only
   bounded multiline formatting to the diagnostic's failed-guard snapshot.
2. Finish the strict rail journey. Source `1691583` retained working native
   door/clock observations but the observer drifted/fell during platform waiting.
   The precise cause remains unproven. A test-only ordinary-crouch candidate is
   pending; the full replay at `0b7851a`, [run 47158185570](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47158185570),
   remains active at this checkpoint. Keep the original vehicle, travel
   assertions and watchdogs.
3. Integrate the reviewed component changes and require the final source's
   complete native/absence, separate genuine player and NPC, two-provider
   workshop, rendered client, city/modern journey and independent-order gates.
   Preserve original failure artifacts and source-bound verifiers.
4. Merge the passing reviewed source while leaving the active pack unchanged,
   then create `release/huntersgates-v0.6.0-alpha.2` from exact reviewed main.
   Keep main's entire tree stable while the release branch qualifies: the
   publisher checks tree equality. The separate Phase 6 preflight/restart
   workflows are not direct publisher dependencies and remain explicit gates.
5. Use the actual published alpha.2 JAR's verified pin in a separate activation
   change. Preserve the ten active CF archives, add reviewed Lost Cities, MTR
   and Curios, and copy the exact Automobility/Simple Planes external records:
   **13 CF + 2 external + 1 first-party = 16 installed archives**. Require
   released-pack server compatibility and Windows update/rollback/repair before
   activation. Studio 0.5.2 already ships byte-identical `packlib.py` and
   `patch_automobility.py`; no new Studio build is required for this schema.

See [current completion status](docs/PHASE6_NATIVE_COMPLETION_STATUS.md),
[workshop qualification](docs/PHASE6_NATIVE_WORKSHOP_RESTART.md),
[modern repair limits](docs/PHASE6_MODERN_FIXTURE_REPAIRS.md) and
[release instructions](docs/RELEASING.md). Physical input, visual polish and
human visual acceptance remain separate from synthetic fixture evidence.

## Historical records preserved from the restored checkpoint

The sections below retain the earlier implementation and acceptance history.
Their present-tense status, older version numbers, default-off policy and
remaining-gate descriptions apply to those recorded sources; the current
status above supersedes them without changing their original evidence.

### Manhwa / Phase 2 / Phase 4 integration candidate — NOT RELEASED

This frozen reconciliation combines stacked immersion a500e88ab65fdec504027bae947c993c68ef78f0 with main b0b7cced6e407ecad6a3328b5ddba0fcda18ccd5. Preserve both acceptance histories. The retained 0.6.0-alpha.1 addon version is a development candidate only; no tag, publication, release or activation is authorized by this merge. See docs/MANHWA_CITY_INTEGRATION.md.

#### Phase 2 continuation record from main

### Current branch: Phase 2 continuation

This branch continues combat, movement and appearance in PR #54. Start with
[`docs/PHASE2_NEXT_CHAT_HANDOFF.md`](docs/PHASE2_NEXT_CHAT_HANDOFF.md) and the
[source-specific development record](docs/PHASE2_COMBAT_MOVEMENT_APPEARANCE.md).
Inspect the latest remote head and Actions results before editing. Phase 2 is
not yet published or activated; the managed pack still selects `0.5.0-alpha.5`.

The previous Phase 5 delivery record is retained below as historical release
evidence. It is not the acceptance record for this branch's new source.

### Phase 5 — historical release handoff and delivery guide

#### Completed implementation and publication

[Source PR #46](https://github.com/anjo7778/Hunters-and-Gates/pull/46) is merged.
The release branch `release/huntersgates-v0.5.0-alpha.5` points to
`e5af6e83639a168f9cc7299a0aeb35e7fe5e845d`, with tree
`ee564a7654bd63ab2bfe09fdf94d4898c2318265`. This is exactly the verified
candidate tree at `2281b764cdd2798c8d3dc84de77c1b27dc648867`.

The [alpha.5 release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.5)
is published. [Release workflow 46819386983](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46819386983)
passed all six prerequisite jobs and the publisher. The public JAR was
downloaded and independently verified; the manifest and lock now select it.

- Local verification passed **309 Java, 433 native, 281 optional-Society-absence,
  467 city-native and 249 Python tests**, plus **76 required methods and
  38 licensed assets**.
- [Exact-head workflow 46817863029](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817863029)
  and [PR workflow 46817869670](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817869670)
  are fully green, including ordinary rendered, city native/rendered, both
  generation-order seeds and the city-disabled control. Hosted core/client
  counts match the local results.
- Complete client8 and its strict verifier passed **2,462 checks, 309 originals
  and real save/rejoin**, retaining the integrated Monster Society gallery and
  persistence checks. Its actual local source is
  `eabcbbdf81de5f33e2d95524a1d6d78cbd6429b8`, with the same verified tree.
- Four unaltered tournament PNGs and their
  [capture checkpoint](docs/evidence/phase5/capture-checkpoint.json) are retained
  under `docs/evidence/phase5/`. The full local report/originals remain at
  `/workspace/scratch/e04837175e06/phase5-client-8-evidence`.

The [verification record](docs/PHASE5_VERIFICATION.md) contains exact source
identities, client measurements, durable captures and the full publication
receipt. The published JAR is `huntersgates-0.5.0-alpha.5.jar`, **2,676,633 bytes**,
SHA-256 `922dac72af6c16052c4a89a270d743e6b9c4168fb019317d1550f3ae3768d419`.
Release ID: `465874781`; JAR asset: `820840147`; checksum asset: `820840188`.

#### Activation and use

[Activation PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50) records
the selected published pin. Its [live checks](https://github.com/anjo7778/Hunters-and-Gates/pull/50/checks)
must pass actual-pack compatibility and Windows installation, update, rollback,
resynchronization and repair before merge. The merged review and successful
checks form the activation receipt; no self-referential commit field is needed.

Once that accepted definition reaches `main`, Studio's **Hunters & Gates →
Get latest build** synchronizes it. The synchronized details should show
**Pack 0.5.0-alpha.5** and **Powers 0.5.0-alpha.5** before **Launch test instance**.
Open **Hunter Tablet → Tournaments** or **Hunter Society → Tournaments** to use
the new system. The release and pin do not establish a user's local installation.

For later maintenance, use the recorded release bytes and
[release procedure](docs/RELEASING.md). A production change needs a new version;
never republish different bytes under alpha.5. The [roadmap](docs/ROADMAP.md)
continues to govern other phases, and historical Phase 3 evidence is preserved.

#### Scope and evidence boundaries

The owner explicitly builds and registers arenas on suitable loaded 27 × 27
fields; city generation does not place them automatically. Guild championships
use one representative per native guild in individual bouts. Phase 3's existing
seven-day raid challenges remain separate.

Client8 observes native/HUD mana maxima **11,000 → 1,000 → 11,000**, effective
intelligence **100 → 5 → 100**, movement **0.6 → 0.12 → 0.6**, and spent mana
**275 unchanged during lease apply/clear**. Native/civic S rank, the 10,000-gold
wallet and country 5 remain unchanged through real E-ceiling entry/withdrawal.
Regeneration was paused for that isolated comparison and restored; later
reconnect fixture preparation refilled resources after the proof. Physical
combat results have separate native evidence.


---

#### Phase 4 continuation record from immersion parent

### Combined Phase 3.17 / Phase 4 / Phase 2 acceptance candidate

This branch reconciles Phase 3.17 transport/history candidate
`4cd31a896955fdbbae654b4f020bd8889d482c93` with the accepted Phase 2
main commit `b0b7cced6e407ecad6a3328b5ddba0fcda18ccd5` without
changing active pack pins. Source candidate retains the existing Phase 4
version 0.6.0-alpha.1; no release or activation is implied.

Read [Phase 3.17 consolidated acceptance](docs/PHASE3_17_COMBINED_ACCEPTANCE.md),
[Phase 2 implementation and verification](docs/PHASE2_COMBAT_MOVEMENT_APPEARANCE.md)
and [Phase 2 handoff](docs/PHASE2_NEXT_CHAT_HANDOFF.md). Predecessor PR #89
passed 505 Java, 525 native, 310 absent-Society, and 2,550 rendered-client
checks (321 original screenshots), including the strict history verifier.
PR #97 retains the rail/endpoint corrections; its compatibility and rendered
city jobs passed, with remaining acceptance jobs incomplete at reconciliation.
Those results apply only to their exact tested trees. Require fresh full
combined build, native, rendered, asset, dependency and release acceptance,
including the Phase 2 appearance verifier and Phase 3.17 history verifier.
The original-world starting-era owner remains guarded and must be accepted
with Phase 3.16 before claiming all of Phase 3.17 is playable. Preserve
concurrent main changes and follow docs/RELEASING.md.

The following previous Phase 4 and Phase 5 handoff is historical context,
not a claim of acceptance or the latest repository/pack state.

---

### Phase 4 — finish acceptance, publication and activation

## Current handoff to Codex — December 2, 2026

The user asked Codex to handle the remaining work. Start with
[PHASE4_CODEX_HANDOFF.md](docs/PHASE4_CODEX_HANDOFF.md) on
`checkpoint/phase4-codex-handoff-20261202`; it supersedes the historical pending
state below. Canonical candidate `e5c9575` passed nine of eleven source jobs.
The full normal journey reached metro boarding and failed the unchanged
45-minute whole-fixture limit. The optional-Society test-fixture failure has a
locally validated correction included here, together with read-only rolling
boarding diagnostics and original failed-run evidence. No production metro fix
has been demonstrated. The focused local replay was stopped during client
loading for the user's handoff; it is interrupted, neither passed nor failed.
Main and the active alpha.5 pack remain unchanged. Complete actual acceptance,
publication and separate activation before calling Phase 4 finished.

The user explicitly requested complete Phase 4.1–4.18 delivery, most recently
on 2026-12-02. Continue through publication and separate Test Studio activation.
The prior Phase 5 release history below remains valid and must be preserved.

**Chat-change checkpoint, 2026-12-02:** the user asked to save progress and
continue in a new chat. Start with
[the complete next-chat handoff](docs/PHASE4_NEXT_CHAT_HANDOFF.md). The durable
`checkpoint/phase4-final-20261202` branch contains newer corrections than PR #52.
Phase 4 is **not finished, released, or activated**. Do not restart completed
work or mistake the historical passing checks below for final-source acceptance.

#### Resumed continuation — road controls and native terminal correction

The saved remote checkpoint `4a43b13adf19fdc373059fe4ef432bd16c6e57f9`
was authenticated against its complete tree
`43cffd5d4043d5e0877b32c1dd01cbcb8931cfee`, which exactly matches the retained
local checkout. Main and the active alpha.5 pack were preserved.

Source `64e6a5c` completes all three pending local road checks without changing
the reviewed production lane sampler: **385 Java tests** and **14 combined
native controls** pass, with no failures, errors or skips. The additional U
control uses the exact retained 18 vertices, 17 spans and half-block grades,
translated into a disposable native scene. Both original taxis complete in
403 driving ticks and physically follow Y=161..164 with zero collisions.
Bus turns, terminal parking, actual grades, opposite/diagonal traffic and a real
occupied-lane obstacle retain their original assertions. Original reports,
logs, source hashes and scope are in
[the continuation record](docs/evidence/phase4-native-corner-controls-64e6a5c.json).

The separate normal-journey diagnostic
[46921282208](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46921282208)
uses source `750ca6faee56216090312724d22fda3fa6667682`: the checkpoint plus only
a byte-identical copy of the canonical normal-journey job. Its original 60-minute
job, 48-minute client limit, seed 24, journey assertions and strict verifier
remain unchanged. It completed 647 checks and 28 original images, including
the actual bus, long border taxi and original vehicle gallery, then failed the
first international-train boarding step at the unchanged 240-second deadline.
The original server fleet was present and moving through its finite native
service circuit. The single-track owner correctly kept the other train in its
siding. A separate real native rotation control subsequently measured a
418,800 ms native wait before the matching original train reached its public
open-door stop. The reviewed test-only observer passed 385 Java tests, 320
Python tests, client compilation, five watchdog child-JVM checks and original
coastal-artifact compatibility. The user explicitly approved its narrow
rail/metro deadline exception on December 2: the canonical gate now uses the
frozen native timetable deadline with the unchanged 240-second native-clock
stall guard and 45/48/60-minute fixture/process/job limits. See
[the decision and original validation](docs/PHASE4_NATIVE_RAIL_WAIT_PROPOSAL.md).
The original diagnostic remains failed; final combined-source acceptance is
still required.

Coastal diagnostic
[46917851087](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46917851087)
passed 179 checks, nine original PNGs, both paid rides, a 24,001 ms pause and
actual save/reopen. Its originals also expose a real delayed-alighting defect:
at a finite final platform, MTR correctly opens doors while its current/next
platform and route display IDs are zero. The former predicate missed that stop
and retained the passenger through a depot wait. The shared read-only
`NativePlatformArrival` correction accepts only the exact completed native
destination path, stopping boundary, dwell and consistent native indexes.
Player and NPC ticket ownership, proximity, safe exits, boarding, timetables and
native physics remain unchanged. Old-predicate TRAIN and BOAT controls both
fail at their first final stop; corrected controls both pass with 15 detached
negative states each. The existing actual paid civilian train/rejoin/alighting
control also passes. Original logs, reports and source receipts are retained in
[the terminal investigation](docs/PHASE4_NATIVE_FINAL_PLATFORM.md).

Road diagnostics now inspect only existing loaded chunks, including collision
shape neighbor reads. The actual missing-neighbor regression fails on the old
loop and passes repeated reads on the correction without changing traffic or
loading/forcing chunks; see [the original diagnostic evidence](docs/PHASE4_ROAD_DIAGNOSTIC_NO_LOAD.md).

#### Current Phase 4 checkpoint

Canonical candidate: `feature/phase4-final-acceptance`,
[PR #52](https://github.com/anjo7778/Hunters-and-Gates/pull/52). Source version is
**0.6.0-alpha.1**. Main still preserves the merged UI, Monster Society and Phase 5
work at `0ee7d04ae382e763f98d4ac86c9cdd319c1bb141`; active manifest/lock still
select **0.5.0-alpha.5 / schema 2**. Complete the final hosted gates before merging
source, publishing, or promoting the separate active pack definition. Published
candidate `1f9b9114d3ffc38682be0a6b2aadcd5064e204d3` and PR merge
`8a3179da4dc5c51a333881abea503f87f615e079` have the identical tree
`ffd5e4742fa1e42e40e696a42cfc5b91045186ee`.

The old `eeb523` hosted results are retained in
[the historical CI checkpoint](docs/evidence/phase4-ci-eeb523/checkpoint.json).
They established ordinary/city rendering, both city/modern order seeds and
compatibility, but exposed the normal-ticket observer, intermittent native
retreat preparation and coastal client-clock failures. Those results do not
substitute for final-source acceptance.

##### Corrected and independently exercised

- The normal journey observer now binds purchases to the actual current player
  and retains the authenticated mode/target/reply/wallet evidence. The precise
  cause of the older failure remains unproven because its report omitted
  these facts. The later diagnostic retains one actual player rail ticket plus
  two simultaneous civilian tickets, confirming the global-count assertion's
  concrete false-positive case. Private hangar/helipad discovery explores the actual admitted
  footprint before awaiting normal native registration.
- Native client prediction follows the completed server clock and each native
  vehicle's actual snapshot timestamp. Exact `ca196f1` passed the full coastal
  return, 176 checks, nine original frames and actual save/reopen. Its deliberate
  24,001 ms server pause produced 456 rendered frames with maximum vessel
  separation 0.417 m and passenger separation 2.923 m, under the unchanged 48 m
  coastal allowance. All originals are committed. The coastal CI gate now
  requires this pause proof explicitly; its original timeouts remain unchanged.
- Native retreat preparation waits for its complete actual entity-ticking lane
  before the unchanged test clock/assertions. It passed the 12-case focused,
  559-case earlier full and 564-case later full runs, including a four-chunk
  footprint that initially had only two entity-loaded chunks.
- GPS keeps plan/path identities separate, retains guidance across real ticks,
  and honors source-owned closures without moving or charging the traveler or
  loading remote roads. It can backtrack on the actual current road, refuses
  blocked apron projections and handles arrival independently of distant
  closure changes. Native/pure tests pass; the normal rendered gate additionally
  exercises the actual Road directions and End directions controls.
- Native expiry and red-gate entry/lock/completion/return pass actual owner-path
  tests. The controlled fixtures preserve native lifetime/chance/instance owners
  and explicitly disclose saved near-deadline age and the 100% test gamerule.
  Native portal identity now excludes neighboring entrances/exits and old tagged
  portals from monster discovery, targeting and addon adoption while preserving
  their actual saved data and the eight genuine spawned monsters.
- The new native camp guard preserves deed/lease cells, occupied or unknown block
  entities, and changed recorded states before native cleanup can clear them.
  Its actual build/undo/reward regression passes all eighteen original pieces,
  campfire food, changed cauldron fluid, normal empty cleanup, real deed/lease
  transactions, native reward fallback and the ordinary public reward chest.
  Native camp planning, timing, rewards and restoration remain the owners.

The [fresh 564-case native suite](docs/evidence/phase4-native-full-1150c5e.json)
passed with zero failures and unchanged source inputs before the separate camp
follow-up. The final camp source passed **381 Java tests**, client/GameTest
compilation and its native regression. The current Python validation run passed
**314 tests**; all **45 licensed asset records** pass. Native fixtures, ordinary
rendering, modern travel, independent generation and actual installed-pack
compatibility remain distinct evidence lanes.

The original [hosted native evidence](docs/evidence/phase4-hosted-native-1f9b911.json)
now records successful push and equal-tree PR jobs: **381 Java tests, 486 ordinary
native tests, 310 ordinary tests without Society, 565 full modern native tests,
and 376 modern tests without Society**, with zero failures, errors or skips.
All runtime-isolation switches passed. Separate original-artifact revalidation
also passed 2,462 ordinary rendered checks with 309 captures; 58 city checks with
five captures; and 467 checks with six captures for each independent city seed.
The two city audits each match all 98 full-height chunk hashes. Modern order
seed 24 matches all 225 selected chunks and seed 29 all 238 selected chunks
across independently created worlds. Both jobs passed.

The [normal travel diagnostic](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46901588307)
on `e2b8c0e18cb720f7383c8beeb29f3435b1c49660` failed international-train boarding
after successful real GPS and paid player-owned rail-ticket checks. Its report
shows an empty client MTR vehicle collection before a native Corpse Crawler
killed the observer. The death and actual train availability are separate
investigations. This diagnostic's sole extra file is a copied workflow; it
cannot replace final-source gates.

The [combined-source push](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46905261225)
failed earlier at the border-taxi 256 m checkpoint. Actual server diagnostics
show a vehicle obstacle despite loaded, clear pavement and no stop signal; the
taxi remains below 90 m while native traffic is present. Preserve this evidence
and correct the actual traffic behavior without teleporting/despawning traffic
or relaxing the journey assertions. Complete all later train/metro/flight/
charter/private-aircraft steps and actual common reopen. The completed push run
passed 9 of 11 required jobs; normal travel and coastal return failed. The
equal-tree PR run passed 10 of 11; its coastal return passed all 176 checks,
nine original frames, the deliberate pause, and actual save/reopen, while its
normal travel failed the taxi checkpoint. The other coastal run stalled during
return movement. Its precise cause is not yet proven. Both original coastal
archives and their separate outcomes are retained. No incomplete or failed
journey grants Phase 4 acceptance.

##### Newer corrections saved for the next chat

The native traffic swept-box correction reproduced the diagonal false blockage
on original bodies, then passed the same scenario in 147 ticks with zero
collisions. Real same-lane obstacles still stop traffic. Existing pure/native
controls passed on that source. Detailed traffic and signal decisions are now
retained without changing their underlying stop policies.

The later corner correction keeps opposite lanes separate at bounded miter
joins. Its exact final source, original commit `606122a`, passed three actual
native taxi scenarios: long corner (267 ticks), saved short S-bend (155 ticks),
and a short U with its full approach/departure (403 ticks), all with original
vehicle identities and zero native collision counts. At the original save, the
short-U control used translated flat pavement. The resumed continuation above
now adds the exact saved graded neighborhood and completes the planned pure and
combined native controls; the complete generated journey and final acceptance
remain separate.

Read-only live train/ferry diagnostics and a scoped disposable-observer
mob-damage guard are saved. The guard is test-only, ends before persistence
checks, and does not change ordinary gameplay or native transport ownership.
The separate coastal diagnostic
[46917851087](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46917851087)
was still running at the original save checkpoint. Its source `526235f` includes
these diagnostics but precedes the corner correction. Its completed result and
the ensuing terminal correction are recorded in the resumption section above;
it cannot replace final-source acceptance. The next full canonical CI run has
**not** been started.

##### Complete publication and activation

After the combined source passes every required job, merge PR #52 and create
`release/huntersgates-v0.6.0-alpha.1` at reviewed main. The existing publisher
requires all native, rendered and independent-generation gates. Verify the
published JAR's emitted pin, hash, size, source, tag and sole mod ID; never
activate a CI JAR or pending template. Preserve the older PR #38 history and
close it as superseded once the continuing source is accepted.

Complete `docs/release-candidates/0.6.0-alpha.1/` from that actual release and
promote schema 3 in a separate activation PR. Require actual installed-pack
server compatibility and Windows alpha.5-to-new-pack upgrade/rollback/resync/
missing-addon repair before merging. There are twelve managed artifacts: nine
CurseForge, two reviewed external runtimes and the addon. Studio 0.5.2 is already
published and verified. Update acceptance, roadmap, README and player guidance
to the actual final results, including cold-generation latency, single-track
capacity and benchmark limits. A published active pin does not establish that
the user has synchronized a local installation.

## Accepted main integration and current full-travel budget

This candidate preserves main b0b7cced6e407ecad6a3328b5ddba0fcda18ccd5,
including the accepted Phase 2 combat, traversal, controls and appearance work.
Its original [Phase 2 handoff](docs/PHASE2_NEXT_CHAT_HANDOFF.md) and
[verification record](docs/PHASE2_COMBAT_MOVEMENT_APPEARANCE.md) remain intact.
The combined source keeps the intended Phase 4 version 0.6.0-alpha.1.

The user explicitly approved the [complete-travel test budget](docs/PHASE4_COMPLETE_TRAVEL_BUDGET.md):
75 minutes for the full fixture, 78 for its process and 90 for that CI job.
This supersedes older full-run limits in this historical handoff only.
Other fixture budgets, native per-wait bounds and 240-second step/stall guards
remain unchanged. Actual final combined acceptance, publication and activation
are still pending; component proofs do not grant completion.

#### Prior Phase 5 — release handoff and delivery guide

#### Completed implementation and publication

[Source PR #46](https://github.com/anjo7778/Hunters-and-Gates/pull/46) is merged.
The release branch `release/huntersgates-v0.5.0-alpha.5` points to
`e5af6e83639a168f9cc7299a0aeb35e7fe5e845d`, with tree
`ee564a7654bd63ab2bfe09fdf94d4898c2318265`. This is exactly the verified
candidate tree at `2281b764cdd2798c8d3dc84de77c1b27dc648867`.

The [alpha.5 release](https://github.com/anjo7778/Hunters-and-Gates/releases/tag/huntersgates-v0.5.0-alpha.5)
is published. [Release workflow 46819386983](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46819386983)
passed all six prerequisite jobs and the publisher. The public JAR was
downloaded and independently verified; the manifest and lock now select it.

- Local verification passed **309 Java, 433 native, 281 optional-Society-absence,
  467 city-native and 249 Python tests**, plus **76 required methods and
  38 licensed assets**.
- [Exact-head workflow 46817863029](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817863029)
  and [PR workflow 46817869670](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46817869670)
  are fully green, including ordinary rendered, city native/rendered, both
  generation-order seeds and the city-disabled control. Hosted core/client
  counts match the local results.
- Complete client8 and its strict verifier passed **2,462 checks, 309 originals
  and real save/rejoin**, retaining the integrated Monster Society gallery and
  persistence checks. Its actual local source is
  `eabcbbdf81de5f33e2d95524a1d6d78cbd6429b8`, with the same verified tree.
- Four unaltered tournament PNGs and their
  [capture checkpoint](docs/evidence/phase5/capture-checkpoint.json) are retained
  under `docs/evidence/phase5/`. The full local report/originals remain at
  `/workspace/scratch/e04837175e06/phase5-client-8-evidence`.

The [verification record](docs/PHASE5_VERIFICATION.md) contains exact source
identities, client measurements, durable captures and the full publication
receipt. The published JAR is `huntersgates-0.5.0-alpha.5.jar`, **2,676,633 bytes**,
SHA-256 `922dac72af6c16052c4a89a270d743e6b9c4168fb019317d1550f3ae3768d419`.
Release ID: `465874781`; JAR asset: `820840147`; checksum asset: `820840188`.

#### Activation and use

[Activation PR #50](https://github.com/anjo7778/Hunters-and-Gates/pull/50) records
the selected published pin. Its [live checks](https://github.com/anjo7778/Hunters-and-Gates/pull/50/checks)
must pass actual-pack compatibility and Windows installation, update, rollback,
resynchronization and repair before merge. The merged review and successful
checks form the activation receipt; no self-referential commit field is needed.

Once that accepted definition reaches `main`, Studio's **Hunters & Gates →
Get latest build** synchronizes it. The synchronized details should show
**Pack 0.5.0-alpha.5** and **Powers 0.5.0-alpha.5** before **Launch test instance**.
Open **Hunter Tablet → Tournaments** or **Hunter Society → Tournaments** to use
the new system. The release and pin do not establish a user's local installation.

For later maintenance, use the recorded release bytes and
[release procedure](docs/RELEASING.md). A production change needs a new version;
never republish different bytes under alpha.5. The [roadmap](docs/ROADMAP.md)
continues to govern other phases, and historical Phase 3 evidence is preserved.

#### Scope and evidence boundaries

The owner explicitly builds and registers arenas on suitable loaded 27 × 27
fields; city generation does not place them automatically. Guild championships
use one representative per native guild in individual bouts. Phase 3's existing
seven-day raid challenges remain separate.

Client8 observes native/HUD mana maxima **11,000 → 1,000 → 11,000**, effective
intelligence **100 → 5 → 100**, movement **0.6 → 0.12 → 0.6**, and spent mana
**275 unchanged during lease apply/clear**. Native/civic S rank, the 10,000-gold
wallet and country 5 remain unchanged through real E-ceiling entry/withdrawal.
Regeneration was paused for that isolated comparison and restored; later
reconnect fixture preparation refilled resources after the proof. Physical
combat results have separate native evidence.

## Incorporated Food and Credits handoff (historical)

# Food and Credits integration — alpha.4 candidate

The active task in this integration branch is to finish the authorized food and
Credits expansion while preserving existing worlds and the latest accepted source.
Continue from [the combined integration record](docs/PHASE419_PHASE4_INTEGRATION.md).
The latest follow-up addresses the observed NPC combat/pickup, rendered trial-site,
centered route-reader and original boss-encounter reward failures. It also requires
the installed-pack server check to reopen its actual saved world. See
[the completion follow-up](docs/PHASE419_COMPLETION_FOLLOWUP.md)
for the actual failure evidence, narrow behavior changes and unchanged final gates.
The candidate combines food head `7fd9ed6995c376dcc6cc98d55f9d09ceb6f154c4`,
Phase 4 `0eaeff5456563bf853feda9d4f492ae1a74ffce8`, isolated food source
`cd81a5cf1149fa64b028465dae60c226738b3818`, and accepted Phase 6 main
`86bfb6838065cc5703cf5fb989d1bc70b76e7c15` from merged PR #190.

Existing worlds retain their saved monetary authority, fractional Gold and pending
payments. New worlds offer Credits and Classic Gold. All accepted Phase 6 equipment,
workshop, phone and native regression gates remain required alongside food and
Credits. The inactive alpha.4 definition now includes the exact accepted Curios
pin: thirteen CurseForge archives, twelve external runtimes and one addon.

The earlier run on `7fd9ed69`/`841ede9a` has source-specific passing food,
old-world currency, city and ferry evidence. It predates the new main merge and
cannot qualify this successor. Require a fresh complete combined run.
The combined candidate uses `0.6.0-alpha.4` because the independent Phase 4
draft in PR #52 plans alpha.3. Historical alpha.3 source and diagnostic receipts
retain their original identities. The new version needs all 28 required source
checks; a focused diagnostic does not qualify the complete candidate.

The recorded alpha.2 attempts ended failed with their publishers skipped; a
successful alpha.2 release is not a prerequisite. Re-read main, release refs,
tags and live publisher state before advancing main or publishing, preserving
any live publisher's current-main equality guard. The active published pack
remains Sans alpha.1. The user's PC synchronization state is not observed.

At activation, freeze the authenticated public definition, accepted source,
publication evidence, runtime/tool hashes and actual activation PR/checks links.
Final deployment and merge facts belong in that PR's factual body and retained
checks; no extra receipt-only Git merge is required. User-PC synchronization
remains separate from repository delivery.

## Preserved upstream handoffs

The following Phase 4 and Phase 6 text records their upstream checkpoints.
Their task and status statements are historical; the active integration task and
source boundary are specified above. Independent source branches remain intact.

# Phase 4 - combined acceptance and delivery
