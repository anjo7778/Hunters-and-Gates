# Original market frontage admission

Development work for Minecraft 1.21.1, NeoForge and Java 21. This policy has its own generation identity. Source review and reader controls do not establish native gameplay acceptance; exact-source compilation, native component execution and the ordinary rendered preview must qualify it separately.

## Observed defect and scope

PR238's original market preview at head `0c3ab21e01c5bb3adeaf287e42387dc70db1cb6f`, tested merge `cb224fa22ece9eeb1838edb49c68c65fe4541b36`, passed its existing camera/furniture/save-rejoin reader. Artifact `16002070088` nevertheless records all eight market neighbours as already planned and none as an actual `RoadLot`. A visible facade and three photographed shops therefore do not establish a direct street connection or physical entry.

The pinned CityWorld source is `96353dc12247ed15cefcc4385f59e9b03e29149c`. Its public `PlatMap.placeSpecificClip` first tries the native driveway matcher, then permits ordinary placement without frontage. Native driveway paving recognises an adjacent, same-map actual `RoadLot`; the wider `isExistingRoad` predicate also accepts roundabout centres. The earlier artifact does not identify which placement branch executed for that particular market.

This branch combines the frozen PR237 terminal/read-recovery head `5c5e23495da4df024a97083149a5211108e05c17` with the frozen PR238 preview head above, then adds the scoped market policy. Their original CI results remain attributed to their own source identities. Neither branch, PR218, the development base, main, releases, Dev006 nor user saves are rewritten by this work.

The development base subsequently added `ec3076d74637a12533c3c33691f787867ffc82f1` and `f513e81628f9a1e54fcd0eda7e7c41b83f4096c7` for public repair availability and a municipal power pilot. Those disjoint changes are integrated unchanged into this isolated review branch. They are not a merge of PR218. Their new physical feeder/meter and retail-capacity requirements remain authoritative: combined rendered purchase success must establish real supply, and cannot borrow the earlier source's passing ferry or counter receipts. The existing smoke route does not explicitly explore GOVERNMENT before its supermarket, so a newly enrolled pilot creates an additional native qualification boundary rather than permission to fabricate supply or bypass its gate.

## Native ownership and admission

`CityMarketFrontagePolicy.POLICY` is `hg_market_native_road_frontage_v1`. It applies only while the architecture module is loaded and only to a native `Clipboard` loaded from the installed original market in `Lowrise`, `Midrise` or `Neighborhood`. The loader validates the actual input streams against the original architecture-3 structure and sidecar pins, including their bounded sizes. The canonical path cannot be linked. A different path, extension, family or same-basename third-party clipboard retains native behaviour.

The policy retains CityWorld's bounded candidate enumeration, native rotations/mirrors, biome and buildability predicates, selection RNG, selected placement and lot objects. It adds no road generator, replacement planner or terrain writes. For this owned market:

1. Every candidate cell must pass native city range, structure reservation and shape refusal authorities before selection.
2. An authored transformed opening must face a same-map actual `RoadLot`. A roundabout centre alone cannot supply frontage.
3. No legal candidate returns `false` without entering the ordinary no-frontage fallback.
4. A successful placement must produce all four actual `ClipboardLot` objects, sharing the exact clipboard instance and correct world chunk coordinates.
5. At constructor return, the same four objects and an opening-to-road relationship must still exist after later native validation and backfill.

The final constructor check matters because native `ShapeProvider.populateLots` catches `Exception`. Per-map failure and placement records survive that catch; a damaged plan fails before `CityWorldGenerator` can publish it. The records are lazily allocated so a Mixin field initializer cannot erase observations produced inside the target constructor. There is no thread-local or shared mutable placement context.

This is **preflight plus rejection before publication**, not rollback of unexpected native partial writes. Detached native tests inspect rejected plans and verify the final constructor boundary. The known production caller places these schematics during construction. Any future caller that mutates a previously published map needs a separate admission review.

Removing a fallback can change random consumption and subsequent placements in the same map. Filtering native candidates can change market frequency and location. No promise of identical downstream non-market layouts is made.

## Saved generation identity

Architecture-enabled provider versions now end in `/adapter-6-architecture-3-roads-2.0.0`, and the configuration hash includes the explicit frontage policy as well as the existing asset/material/furniture identities. Architecture-disabled profiles retain `/adapter-2-roads-2.0.0` and their prior configuration calculation.

The existing exact `CityProviderBinding.requireSame` authority remains responsible for saved-world compatibility. An older architecture save must use its recorded runtime; it must not silently acquire this changed generator. The immutable Dev006 package's original adapter-5 allowance remains historical and unchanged.

## Separate native admission component

The ordinary dedicated-server `CityProviderNativeProbe` preserves its original fourteen architecture checks and nineteen street-access checks. A separate `market_frontage` result contains twelve admission cases:

- Exact installed original asset and native public API identification.
- No-road and roundabout-centre rejection with all 100 map cell references and nature counts unchanged.
- Reservation, city-range and shape refusal at one footprint cell without partial placement.
- A legal complete four-slice placement beside a real road.
- An invalid candidate competing with a valid candidate, using a seed first observed through the native public control.
- A byte-identical, same-basename clipboard at an unowned path retaining native fallback.
- A valid complete constructor result.
- Rejection after native validation replaces a market slice or its frontage road, including a deliberate exception swallowed by the actual upstream population method.

These cases use detached native planning objects with deliberately controlled candidate ground and a narrow `ShapeProvider_Normal` subclass. The subclass overrides population/refusal seams; it is not the exact ordinary terrain profile. In particular, upstream's exact-class river/ocean setup does not activate on this subclass. These cases qualify admission mechanics, not terrain appearance or natural-world shop access.

The original five building visits, street-to-door walks, upstairs paths, AI/physics and intact market beds remain independent requirements. Their limits are unchanged. Native compilation and Mixin application are required in both Society-present and Society-absent profiles.

## Actual normal-terrain three-shop walk

The existing seed-9 normal vanilla market preview enables `-PcityPreviewMarketFrontage=true`. Its requested market, 4,096-block/120-second discovery, existing six frames, original camera predicates, fifteen-minute global preview limit and four-minute ordinary phase limit remain unchanged. No other building or distant road can replace a failed target.

After the three original storefront captures, the preview admits one ordinary adult nitwit villager per observed shop. Each visitor starts once on actual `roads:asphalt` in an admitted native `RoadLot`, 8–24 horizontal blocks from its particular actual door. Settlement remains at most 200 real server ticks; walking remains at most 400 ticks per visitor. The existing native brain/navigation input pattern supplies the goal. The fixture does not teleport admitted visitors, disable AI/gravity, open doors by writes, build paths or change native clocks.

The evidence records actual actor UUIDs, native paths, every server-tick body position and actor tick, the transformed opening contact and crossing, the photographed front-door crossing, and the final whole body beyond that door's inner plane. Reaching an interior room through the side lobby cannot substitute for that shop's front entrance. A road on one side of the building may fail the existing distance or route bounds for another shop; that remains a failed preview rather than grounds to extend the bounds.

The original disk save, server shutdown and fresh-server reopen follow the walks. The same saved binding, complete market footprint and deterministic native frontage observation must survive. This rechecks frontage after reload; it does not claim a second physical walk unless one is actually executed.

## Evidence reader contracts

Historical readers retain their default adapter-5 architecture contract. New evidence uses explicit flags:

```text
verify_city_provider_native.py RESULT --source SHA --architecture --market-frontage
verify_city_provider_native.py RESULT --source SHA --architecture --street-access --market-frontage
verify_city_provider_preview.py DIRECTORY --source SHA --seed 9 --terrain vanilla --architecture --market-frontage --market-walk
```

Other architecture previews use `--market-frontage` for the new saved identity without claiming a three-shop walk. The verified Tellus development exporter accepts the same explicit identity flag. Synthetic reader tests reject incomplete footprints, false road contacts, wrong identity/source, missing or repeated visitors, altered limits, disconnected traces, wrong opening/door crossings, partial-body arrivals and changed frontage after reload. These tests are reader controls and are never presented as native-world receipts.

Full combined city, country, infrastructure, paid transport and visual acceptance remain separate. A successful component or market preview cannot activate or release the overhaul.

## First combined native result and diagnostic follow-up

The original Society-absent job for head `0cdd4679e773895650ffe4ef2341d0f18dada383`, tested merge `c009bde19cc2ac0b55c94fc89963a3478f15cd60`, compiled the optional Java sources and completed its combined Gradle command. Its physical-provider receipt nevertheless failed after 14,176 ms with `paved=0, clear=0, materials={}`. The independent reader rejected it before architecture and frontage-admission execution. Original artifact `16005937600` is retained with SHA-256 `801e7f9c6e04158deff9216ced8deedf376ab28a03f8a416906ae2acd4004df2`.

That original receipt contains only the two preceding planning checks. It does not retain the failing road's selected coordinates or class. Its material map counts only accepted paving IDs, so an empty map does not establish an empty chunk. The cold planning lot is a separate target; it supplies the observed world seed `-671223578558597105`, not the failing road's coordinates. The architecture-disabled fixture chooses its world seed normally, so a later run may select a different native lot.

Pinned upstream `LotInfo.isRoad()` includes both roads and roundabout centres, and the reported street level is nominal. Native roundabout landscaping and elevated bridge decks do not necessarily satisfy this probe's asphalt and eight-layer window. These are possible selection-contract mismatches, not a diagnosis of the original failed lot. Source review also found no active frontage-policy path while the architecture module is absent.

The diagnostic follow-up retains the actual selected lot, world seed/dimension, any admitted provider binding, native generator class/terrain flag and original search parameters before the single `FULL` request. The secondary test dimension normally has no admitted binding, so that optional field is omitted. It records the returned chunk's coordinates, class/status and wait duration, then counts every observed block ID by height during the existing scan. Both successful and failed reports retain these observations outside the passing-check list. No extra block reads, candidate searches, retries or world writes are introduced. The original predicate, seed selection, radius, search count, deadlines, scan window, paving/clearance and asphalt requirements remain unchanged.

The histogram describes only the original eight layers. It cannot locate a bridge deck outside that window or retroactively recover the missing original selection. A later diagnostic pass cannot explain away the original failure, and this follow-up does not qualify the frontage-admission or three-shop-walk requirements.

## Independent native component execution

The first Society-present job passed its legacy physical-road probe but failed an aircraft fixture's entity-chunk readiness check. Both original matrix jobs therefore stopped before the new admission cases, for different reasons. The CI follow-up makes provider/test compilation an explicit prerequisite after verified dependency bytes and reproducible assets, then allows each existing architecture, street-access and facility component to execute after unrelated earlier failures.

Every original component command, evidence reader, assertion and time limit remains in place. A failed component still fails the job; there is no `continue-on-error`. A failed prerequisite or cancellation prevents dependent execution. The facility's fresh-run verification still gates its own reopen commands. The 40-minute job timeout and original artifact preservation remain unchanged. This separates execution prerequisites from overall acceptance, so missing frontage coverage cannot be concealed by an unrelated early failure.

## Original market walk failure and retained partial observations

The same `0cdd4679` candidate's original seed-9 market run produced all six required captures, then failed during `native visitors walk from roads into all three actual shops` with `Actual native visitor crossed an unqualified market edge`. Original artifact `16006323857` is 3,296,169 bytes, SHA-256 `69de605571e61438a5f7f2f814f67a56893f90788a0f2e7a42f12bb0cf2bb08e`. Its unchanged full reader rejects the failed producer result.

The original plan records the complete market footprint at `[167,-45]`, `[168,-45]`, `[167,-44]`, `[168,-44]` and a real adjacent `RoadLot` at `[167,-43]`, beside the southern authored opening of `[167,-44]`. This establishes that observed frontage relationship. It does not establish three completed shop walks or reopened frontage. The failed future omitted its partial visitor/path/trace, so neither the exact failed visitor nor crossed column is recoverable from that receipt. The six facade/interior captures do not supply the missing movement observations.

The follow-up adds a typed failed-walk exception that preserves the original cause and immutable, bounded observations before existing actor/listener cleanup: current visitor and door, selected source/start, original native path, observed trace, exact previous/current crossing positions and chunks, tick counters, ordinary body flags, and cached frontage identity. The preview emits this only as `market_frontage_walk_failure` in a `FAILED` result. It never substitutes partial observations for the successful walk or reopen proof.

This covers the existing helper failure paths, including the observed crossing error. Construction failure before a walk object exists and external cancellation/global preview timeout do not acquire a new partial receipt. If diagnostic collection fails, its exception is suppressed onto the original cause. No additional block/chunk/planning reads, movement inputs, candidate changes or relaxed crossing conditions are introduced. The actual route, native physics and original time/tick limits remain to be qualified by subsequent original executions.

## Observed admission-control selection and fixture correction

The Society-absent original for head `195ba56b087acba56025dc1e171a0b88df1b4315`, tested merge `84d1d700fb6c4f89c669090db6c5183703a09bab`, executed both architecture and street components. Artifact `16009440991` retains both failed results and logs. Each records the first seven admission cases as passed, then fails inside `CityMarketFrontageNativeChecks` with `Bounded native control never selected the candidate used for the refusal regression`. Society-present artifact `16008924197` repeats the same failure and seven-case prefix in both components. The full unchanged readers reject all four incomplete components; the remaining five admission cases and original building visits are not qualified by those partial observations. Both jobs retain failure while their later facility fresh/reopen component completes successfully.

The failed fixture required one of the fresh seeds 0–31 to select the geometrically first of two eligible sites. Each native call had already returned success, passed the complete four-slice/96-unchanged-cell check, and identified one of the two prepared sites. Reaching the final exception therefore establishes that all 32 controls selected the other site. Pinned native `Odds` delegates to `java.util.Random`, and the driveway matcher selects from its ordered fits with a bounded draw; consecutive seeds do not guarantee coverage of an arbitrarily assigned candidate. This failure occurs before the reservation competition, so it does not establish that a refused candidate hid a valid one.

The fixture correction makes one actual two-site public native placement with seed 0, validates that observed complete placement, and assigns the selected site the stable refused-candidate role before running the original cases. The other site retains the valid-candidate role. Both arrangements reuse the same discovered two-site preparation order. The competition then reserves exactly the observed selected site's far corner and repeats the same public call and seed. It must place all four slices at the other site while preserving the other 96 cells and the native nature count. The existing evidence fields and reader requirements are unchanged.

This removes the arbitrary first-site selection assumption rather than searching more seeds. There is one native selection control instead of up to 32; the 64-plan ground-discovery limit, unowned-fallback search, all twelve admission outcomes, production placement/RNG, original fourteen/nineteen architecture contracts and time bounds remain unchanged. These are prepared fixture bytes; their native compilation, all twelve admission cases and complete architecture/street execution still require new exact-source results. The original failed artifacts remain failed.

## Observed grid-path failure and explicit opening-first route

The next original market capture at head `195ba56b087acba56025dc1e171a0b88df1b4315`, tested merge `84d1d700fb6c4f89c669090db6c5183703a09bab`, retained the new failed-walk diagnostics. Artifact `16008704923` is 3,408,787 bytes with SHA-256 `82e33f9c4039dc1ec32a6ad24ad8f42e07c3bee141e494519846a85023c1416a`. It remains FAILED after six original captures and 41 checks; no visitor completed and there is no walk or fresh-reopen proof. The receipt identifies its first blue-shop visitor, unlike the older failed artifact, which does not retain an attributable actor trace.

That visitor started on the real road at `[2682.5,76,-686.5]` and received the direct inside-door goal `[2688,76,-694]`. The straight-line selection estimate crossed the frontage at `x=2683.785714`, in allowed local column 11. The actual native node path crossed at `x=2684.0`; the observed body crossed at `x=2684.004895`, in excluded column 12. The previous/current positions match adjacent real trace samples. This is an actual route through an unqualified edge, not an established interpolation defect. The original crossing checks remain authoritative.

The revised fixture uses the explicit proof contract `native_opening_then_shop_v2`. It requests the intermediate opening that its physical assertion requires, then requests the original shop goal. This is a change from the archived single direct-goal proof. It establishes directed native access through the authored frontage; it does not assert that an unguided villager will independently choose the same intermediate point.

For each of the same three photographed doors, the fixture selects one start and one opening waypoint before admitting its single ordinary adult visitor. The source is still actual clear `roads:asphalt` in an already loaded native `RoadLot`, 8–24 horizontal blocks from that particular door, with the existing support, headroom, collision and entity checks. The waypoint is the second footprint block inward from a true transformed opening column, at the observed door's floor height, with real support and body clearance. A source must lie on the same tangential block column as its waypoint, with at least seven normal grid steps between their blocks. Selection prefers the centre of a wide contiguous opening. This geometry selects a perpendicular approach; it does not replace the actual native path or movement checks.

There is one initial placement and normal settlement, followed by an exact native path to that waypoint. The actual path accepted by native navigation must contain at least eight nodes. The shop leg is issued only after the recorded body has crossed the selected opening and reached the waypoint wholly beyond the frontage plane. It uses a new exact, accepted native path to the unchanged block immediately inside the actual shop door. A different actor, a side-lobby arrival, a computed but unissued direct path, or another start after failure cannot substitute.

Both legs share the original 400 walking ticks, continuous server/actor trace and original 200-tick settlement limit. The handoff uses the existing ten-tick input interval; it does not reset any walking clock or add an input outside that interval. Native queries and issued inputs retain a cumulative maximum of 41, including the initial input for each leg. The original whole-body arrival, front-door crossing, source recheck, three distinct visitors, four-minute phase, fifteen-minute preview, six captures and actual save/fresh-server reopen requirements remain. Failure to find or walk a suitable pair within those bounds is a failed preview.

Schema 2 records the two actual `route_legs`, each with its target, accepted native path, input sequence, actor UUID, start/end trace indices, server and actor ticks, positions and ending body. The first handoff must follow the actual opening crossing; the second leg and actual front-door crossing must follow that handoff. Partial failures retain the current leg, completed legs and active goal before cleanup. No successful single-path receipt is synthesized.

The independent reader continues to verify archived schema-1 direct routes using their original path-to-shop requirement. Current market CI additionally requests the new contract explicitly:

```text
verify_city_provider_preview.py DIRECTORY --source SHA --seed 9 --terrain vanilla --architecture --market-frontage --market-walk --market-walk-route native_opening_then_shop_v2
```

An old single-path receipt cannot satisfy that explicit expectation. Focused controls reject missing or reordered legs, unused or unaccepted paths, altered waypoint geometry, diagonal initial placement, clock resets, trace gaps, early or late handoffs, a body straddling the frontage, changed goals, excess input counts and misattributed denials. Rotated controls exercise all four opening directions. These are evidence-reader controls, not new native walking results. This route change preserves the published admission-control correction and does not alter production frontage policy, assets, world generation, saved binding identity or Dev006. Native compilation and a complete original three-shop execution at the new source remain required.

## Native entity readiness before architecture visitor admission

The original Society-present architecture receipt for head `82f1705ddb49b5e65debf9f67a10338735318881`, tested merge `94141fd1cc21afedaa0bab0fcb82178b1a26db83`, passed all twelve admission cases and the first four building visits. The market visitor then exhausted the existing 200-tick settlement allowance with zero native actor ticks, `entitiesLoaded=false` and `entityTicking=false`. It had not requested a walking path. Original artifact `16012351569` and that failure remain retained. The separate street process passed its nineteen base checks and twelve admission cases; that does not identify why the other process's readiness stalled.

At that same executed source, all four twelve-case admission subsections passed across the Society-present/absent architecture and street processes. The separate normal-terrain market original `16011935353` also passed the required three-shop opening route and actual fresh-server reopen, with 52 checks and six captures. Three captures still report `native_render_complete=false`, so this component pass does not establish complete visual rendering. These are source-82 observations, not execution of this readiness follow-up.

The fixture now preserves its original selected entrance, prepared chunks, observer and single native actor, but awaits `NativeFixtureReadiness.ready` on those already-prepared chunks before actual actor admission. The nonblocking preparation remains inside the original 180-second whole-probe deadline, without resetting its start or adding the shared GameTest wrapper's separate timeout. The original 200-tick settlement and 400-tick movement counters start and run as before after admission. Chunk requests, search bounds, actor placement, AI, gravity, path inputs, cleanup, fourteen/nineteen base contracts and twelve admission cases remain unchanged.

Each building observation retains `native_readiness`: the exact prepared chunks and start, whether actual admission occurred, the first and latest native readiness observations, and an explicit count of omitted intermediate observations. The shared diagnostic's wall time is measured from the original whole-probe start. An observed ready state is distinct from successful actor admission or walking. A readiness stall still fails under the original whole-probe limit; the fixture does not tick or reposition the actor to obtain progress.

This follow-up has no new native execution receipt at preparation. It corrects the fixture's admission prerequisite and does not establish the cause of the original native loading stall or promise that a later run will pass. The separate aircraft GameTest and its readiness owner are unchanged.
