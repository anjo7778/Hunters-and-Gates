# Gameplay priorities — implementation and acceptance

This continues the user-approved “Prioritize Gameplay Systems” work. The objective remains complete municipal utilities, autonomous development and post-disaster reconstruction through the existing owners. A bounded pilot or passing component suite does not close those original requirements.

## Source and ownership

- Starting source: `702e58e98e69a88c2592f78ad68f864941809876`, the structural intake successor of `e322a8132b81a5f645576ee28f04f7d04a634961`.
- Working branch: `feature/modern-city-gameplay-completion-20261206`.
- First frozen candidate: `a0c48b45c023ca9da8695f875598b38b394437aa`, tree `efac068155a45febc9e364d11784b3a4d2643744`.
- PR218, the market/frontage review branches, Dev006 and player saves remain separately owned. No main merge, production release or activation is authorized before combined acceptance.
- Existing dependency pins, native clocks, transport admission, payments, collision, worker identities and original mandatory tests remain authoritative.

## Implemented behavior in this continuation

### Water restoration

Actual empty or partially filled enrolled civic cisterns create explicitly typed work in the existing repair queue. The existing municipal intake can purchase a real water bucket against that demand. The same supplier inventory, unpaid courier custody, native worker attendance and public accounts own collection, delivery and refill. Successful work returns the empty bucket. Changed non-water contents, protected sites, unavailable inventory, workers or funds preserve a pending/denied state instead of granting water.

This restores a missing step after a destroyed cistern is rebuilt dry. It does not add pipes, water treatment, a new groundwater source, household consumption, sewage or automatic regional bucket supply. Empty buckets occupy finite worksite storage; automatic return is still absent.

### Reconstruction scheduling

Eligible pending jobs rotate through the original ordered repair map. That order is already serialized by the existing codec. Eight blocked early jobs can no longer indefinitely starve later work. Per-job block order, actual collision denial, material requirements, funding, original timestamps and update budgets are unchanged.

### Demand-backed physical shop construction

An explicitly new fresh-plan policy defers one original shop superstructure on its existing reserved land. Earlier saved policies and geometry remain intact. Its foundation, public terminal and empty worksite locker are construction access; they do not admit retail, property or transport services as a completed shop.

Fresh admission selects this deferred policy only when the optional Hunter Society owner is present. Without it, the original structural template builds the complete shop. A saved deferred policy remains frozen if that dependency later disappears; it is paused, never completed for free or changed into another template.

Completed local retail sales are the bounded demand signal. The public account must fund original blueprint labor plus the existing business capital. The existing utility allocator must admit the prospective shop as well as existing connected consumers. Real workshop stock and an existing engineer are required. The ordinary transport owner carries that worker to an already commissioned nearby endpoint; native walking and line of sight govern work at the lot.

The original infrastructure writer places exact original blocks without overwriting replacements or occupied cells. Two-half doors consume one door item each. The revised build order installs upper trim and the top band before the fourth wall layer closes access. The Society project retains custody, funds and progress; the infrastructure owner separately retains completion. Retail admission requires both the completed project and original infrastructure readiness. Actual blueprint inspection precedes commissioning and save-order reconciliation.

Entirely missing steps in an unfinished building create replacement demand without refunding their original labor or resetting the construction cursor. A replacement consumes another real material and one additional public labor payment. Foreign replacements and half-doors hold for inspection. If someone restores the damage while an engineer carries its replacement, the project retains a bounded return receipt through saving until the original engineer physically returns that item to the supplier.

This is a single-shop development loop. It does not implement new districts, housing growth, all settlement scales, autonomous concrete/glass manufacturing, regional construction freight or recovery of a permanently unavailable carrier. After commissioning, ordinary food stock still uses the existing wholesale/restock owner; no fully physical food economy is claimed. Phase4.19 remains separately owned.

## Verification boundaries

The clean starting structural source passed the local full build, client/native-test compilation and **1,019 JVM tests across 246 suites**, with zero failures/errors/skips. Its focused native suite passed **nine cases**, also with zero failures/errors/skips and a normal server save/shutdown. Those are baseline results, not acceptance of this continuation.

The first frozen candidate passed its full build and **1,023 JVM tests across 247 suites**, with zero failures/errors/skips. Its native run executed all **17 selected cases: 14 passed and three failed**, with zero skips. The original nine regressions all passed. The two new workshop timing cases timed out within their original 1,200 gameplay-tick limits; the all-step construction reach case failed at upper-wall step 249. These failed results and their original world are preserved.

A separate diagnostic proved that both timing fixtures let their remote damage endpoints unload. Workers retained their real assignment and approached the correct source target, but production correctly refused unobserved damage. After retaining those disposable demand chunks as fixture prerequisites, both exact timing cases passed on `e6224b61122915ec8a181386873efb93cf256e11`, exit 0, with unchanged production code and unchanged limits. That targeted pass is not final combined-candidate acceptance.

The second frozen candidate, `fcb468067d1eb9f4f4248b83de1a6952f2562773` (tree `0916b56a0b6cba6ad6b5aa46d62583b44e9f668f`), passed its full build, both test compilations and **1,025 JVM tests**. Its expanded native run executed all **30 cases: 28 passed, two failed, zero errors/skips**. Both original infrastructure classes and the original nine gameplay cases passed. The revised every-step reach check passed. The new upper-trim walk demonstrated that the general transit arrival radius can stop outside construction reach. The delayed damaged-prefix case found no repair; its saved body was no longer accessible to normal fixture cleanup after the unretained wait. Both original failed worlds/results remain preserved.

The third frozen candidate, `73cb350eef22331ceff489821132b6391d2dcc4a` (tree `b68e7c1a356571a8c0b3e1df12189c75fa76b713`), passed its full build, client/native-test compilation and **1,025 JVM tests across 247 suites**, with zero failures/errors/skips. Its combined native run executed **32 cases: 32 passed, zero failures/errors/skips, and no missing or unexpected cases**. Both native and Gradle processes exited 0 after normal all-dimension saving and shutdown. The frozen tracked source remained clean. The archived native XML SHA-256 is `e1f98f64e07fc538a071367b48b5f811c8c19fc7e3ef4902b6062ae4b68ce6e1`.

This candidate uses a scoped exact worksite arrival through the original navigator and native movement controller, retaining ordinary transit behavior and the six-block work limit. Its delayed component retains the necessary disposable chunks and checks the exact native body before the unchanged work assertion. Both previously failing development cases passed. The city Python suite, including six new reservation-reader denial controls, passed **342 tests**; this is software verification, not native gameplay acceptance.

The 32-case run covers the original tests plus:

- Actual native worker movement and elapsed mining observation within the authored workshop.
- Actual furnace ticks before crafting and custody collection.
- Real water intake, courier/refill inventory and money conservation, replacement protection and persistence decoding.
- Bounded repair fairness across a saved/reloaded queue.
- Deferred generation, preserved legacy policy, funded demand, construction custody and native placement.
- Every original construction step's native stance, reach, line of sight, survival and final authored geometry.
- Actual native walking through all 44 original upper-trim placements, with the paid lower prefix and already-carried materials explicitly declared as fixture inputs.

Endpoint-positioning component cases are identified in their source. The per-step construction fixture deliberately repositions its worker and therefore cannot certify a naturally traveled build. The local upper-trim walk is also not a complete construction or inter-facility journey. A codec round-trip or ordinary server shutdown is not a new-process world restart. Original tests have not been removed, weakened or given longer budgets.

The 32-case run uses the full pack/city/transport fixture runtime, without `cityProviderPreview`. A separate replacement-provider run on the same third candidate, with CityWorld 7.3.1, Tellus 0.8.4 and Roads 2.0.0 present and Hunter Society/Lost Cities absent, passed **15/15 native cases**, zero failures/errors/skips/missing/unexpected. Provider/native/client compilation and runtime isolation passed; both processes exited 0 after normal all-dimension saving and shutdown. Its archived XML SHA-256 is `88dd9a4dc6db57d41c22b91c02dede738d049ba3b894afd3fdd9abe551532b8d`. The frozen source stayed clean and the original 32-case results remained unchanged.

Both runs use flat fixture worlds. They do not qualify replacement-generator construction. The original infrastructure-plan/construction tests passed in both applicable fixture profiles; normally generated deferred-shop behavior and actual same-world new-server reopening remain necessary. Native write rollback is conditional on cells remaining unchanged by callbacks; no cross-owner crash-atomic transaction is claimed.

The construction fixture now additionally observes the normally generated enrolled shop and preserves its exact policy, block states, original chunk proofs and service exclusion across the existing real new-server reopen. A separate reader supplements the unchanged original construction reader. The dedicated workflow also runs fresh/reopen full construction without Society in a separate job. Those native executions remain pending. This observation covers the current-policy reservation and block-entity existence, not a completed building, legacy-world migration or inventory/project custody across restart.

The three exact provider dependencies have been downloaded and independently hash-verified. The unchanged construction-fork builder at pinned upstream `96353dc12247ed15cefcc4385f59e9b03e29149c` passed dependency resolution on its second attempt, then failed during Minecraft decompilation before CityWorld compilation or JAR production. That log does not establish a cause. A third attempt with isolated build-only 2 GiB/2 CPU limits failed after 287.587 seconds with an explicit Vineflower out-of-memory error. This establishes the third attempt's cause only; all original source hashes and both failure outputs remain preserved. No successful construction-fork artifact or native construction result is claimed.

A separate new native journey case uses six explicitly authored original facility templates and the original road writer/admission owners. After native bootstrap, world-age and chunk/entity readiness, it observes a real dry cistern and lets the original simulation cycle mature that demand. The same engineer must then collect the sole real supplier bucket, book the ordinary zero-fare WALK service, traverse the admitted road under continuous native observation, deliver for the original 26-gold price, refill for one labor gold, retain the empty bucket and reopen a real retail purchase. Its declared initial zero travel budget is a conserved transfer into the public account. It permits at most 24,000 native ticks for demand maturation and a separate 2,400 ticks for the journey, without changing original clocks or test limits.

The fourth frozen candidate, `066ea01fab20e0818dca414f71a9448c3fa97d07` (tree `753d5ba7deef1c07f05ddb707c6c52c7693cf6b9`), passed native/client compilation. Its first launch stopped before the server because twelve required original assets were unavailable to the downloader; those exact index/SHA1/size/SHA256-verified files were restored, preserving the failure. The next launch executed exactly one expected test and **failed during fixture planning**, with zero errors/skips/missing/extra. The original road route was **550 blocks**, beyond the unchanged **192-block WALK limit**. No geometry, demand, body, ticket or delivery was created. Native/Gradle exit 1 and normal saved shutdown were recorded; the failed world and trace remain preserved. Raw XML SHA-256: `f4b618bca5503426873f345914f19d14c2536c1774a407cbd688a29873cbd2c3`. The next correction must use genuinely shorter admitted geometry, never a relaxed service limit. A future pass would establish an authored-street delivery loop, not normally generated development, upstream water production or a new-server restart.

The successor moves only the authored civic/workshop positions onto the same original road arm. A bounded pure-planner diagnostic reproduced the failed 550-block route and computed a 108-block route for the corrected layout through unchanged graph/access/construction/route owners. No native level, ticket, body or pasted shortcut was used. This is fixture planning evidence only; the corrected native journey still requires execution. Original bounds and all inventory, money, custody and attendance assertions are unchanged.

## Original requirements still open

1. Broader functional utility coverage through the existing population, property, economy and transport owners, with physical sources/connections, capacity, failures/restoration and finite autonomous upstream supply. The original requirements do not prescribe a particular pipe, generator or sewage simulation.
2. Naturally traveled complete district repair and construction, including interruptions and new-server reopening of the same world.
3. Broader structural materials/sites, damaged worksite machines and foundations, and unavailable-carrier recovery. Material-backed restoration still covers the utility cells and five original full-block types; other recorded eligible blocks retain the legacy treasury-only branch. Complete resource-backed disaster recovery therefore remains implementation work.
4. New districts, housing/density growth and regional construction supply beyond the one reserved shop.
5. Exact-source replacement-generator, transport, integration, performance and visual acceptance. Existing God/NPC receipt and rendered-client failures remain assigned to their current owners and must not be relabeled as passing.

These limitations prevent calling the full city overhaul or all three gameplay priorities finished. The implementation work must continue under the original requirements in `USER_REQUIREMENTS.md`, `AIR_MARITIME_AND_URBAN_REQUIREMENTS.md` and `CHATGPT_CODING_HANDOFF.md`.
