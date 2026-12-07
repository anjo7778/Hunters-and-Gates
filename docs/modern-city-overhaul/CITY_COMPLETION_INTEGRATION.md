# Combined city gameplay integration

Prepared December 6, 2026 (America/Toronto). This is an implementation and qualification record, not whole-overhaul acceptance.

## Why this integration exists

PR241's finite water supply and PR259's rain, reserve and bucket return additions changed the same municipal owners independently. PR251 contains later cumulative city access, service discovery, workshop pickup and property exit corrections. Integrating only one of these branches would either leave the water conflict unresolved or omit newer city behavior.

This candidate preserves all three source histories: PR241 `896e2be60e2652314876a20ac25b20aaf6f97203`, PR259 `5581423c03882badf08ffd4b37b12eee29f0728c`, and PR251 `5733a07e1305e103f749c6fccaa48850b81603f5`. It retains their original acceptance cases and the union of their build and evidence gates. No dependency version, native clock, movement bound, payment owner, player save, or existing-world template is migrated.

## Current qualified checkpoint: source 49d

Published source `49d836d631696257d6fd8c69ce3210ea2df50f76`, tree
`054383e060f01aad90e115a1bd7f63473863ff1d`, passes all **66 exact required
city native cases** across 18 completed processes, each with exit 0, normal
saving/shutdown and its verified stopped-world archive. Its full build also
passes 1,049 JVM cases, native/client compilation, 278-holder isolation and
31 evidence-reader controls. The exact native summary SHA-256 is
`6d7b50474a7971feb1e2c0b17b7a92be2624a938bf9df55e06d65f4d9e22d68a`.

The eight additional mixed-recipe cases pass on this source. The unchanged
original full shop again completes 393 paid placements, 82 pickups, opening,
restock and first sale. Its recorded fresh-cycle wait is 23,993 ticks within
the original 24,000 limit; construction/use takes **23,123 of 23,999 ticks**.
The receipt SHA-256 is
`f49e6dc764ec248a958ee077fe46f8833ff7679c2db871841e428ebd21d89b1d`, and XML
SHA-256 is `0a1c1623a89a2b16d801f4d5162cdc268dd03e6939e9dd500eac98d17c7b59d0`.
The retained long pause shifts to cursor 54–55 and lasts 5,430 ticks. A pass
does not establish timing stability or explain that delay.

The optional observer was compiled and enabled but produced no file in the
closed native world. Its annotation named the production module while its
source belongs to the separate test module. This is preserved as a diagnostic
failure, independent of the original full-shop pass. The successor registers
with `HuntersGatesTestMod.MOD_ID` and writes listener counts plus an explicit
no-project/error record on enabled normal shutdown. Actual observations on
that corrected source still require execution; the original fixture is unchanged.

## Retained qualified checkpoint: source 494

Published source `494abe68d1902dc11799c98eca29375c6b83befc`, tree
`790998137074896db7d2e8cbdbee37db35e1022f`, passes the agreed **58 exact city
native cases**, including the original full shop, nine movement cases and
seven raw-development cases. Its full build passes 1,049 JVM cases across
251 suites, native/client compilation, 277-holder isolation and all 30
evidence-reader controls. All 16 native processes completed with final XML,
exit 0, normal saving/shutdown and separately verified stopped-world archives.
The exact-case summary SHA-256 is
`cee2c91487cc168fdb8f2bcecbdf5e06d5ff462307e045a6a663e8c13265e364`.

The unchanged original full-shop journey completed **393/393 paid placements
and 82/82 pickups**, commissioned the shop, funded its restock and made the
first real sale. Cargo, source materials and construction escrow were empty.
It retained the original 24,000-tick preparation and completed construction
and use in **23,483 of 23,999 ticks**. Receipt SHA-256:
`141b2cd13eef402a921cbdb1d04da4043c5ff20a9136a7e48ea2e0ce7a9e2e7c`;
XML SHA-256:
`ec44599d50e23f5cf1a1fa4a075425bb89824c876e6df0d21b3209590fce1f88`.
The 516-tick margin and retained 5,460-tick cursor-53 interval do not establish
timing stability. This fixture starts with explicit finished materials; it
does not prove their upstream manufacture or natural availability.

The occupied-cell correction requires the worker's body to clear every next
write cell before treating range and visibility as work attendance. The
existing supported path planner then selects a different original floor.
The original native placement guard, reach, arrival radius, movement, money
and clocks remain unchanged. Its new fixture first reproduced the failure
on unchanged production, then passed with this correction. An earlier
fixture-only coordinate error also remains preserved as a failure.

The raw-development journey mines six actual iron ore cells and one coal
cell, records pickaxe wear, runs six native 200-tick smelts and crafts and
collects the original three-door batch. It completed in 1,781 native ticks,
within its 4,800-tick bound, with 154.06 blocks of actual walking. Five
callback controls and the original authority/source controls also pass.
These are finite authored ore cells; interrupted foreign custody can leave
explicitly unavailable reserved input, without creating replacement material.

## Mixed-recipe scope and smelting successor

Source 49d adds five direct mixed-ingredient bench recipes: barrel,
smoker, lectern, light-blue stained glass and sea lantern. Actual supplied
ingredients, complete native recipe validation, existing funded intake and
the original guarded reservation writer remain mandatory. Eight new native
cases are required individually by the evidence collector and pass on 49d
alongside its affected existing gates. The separate 494 results above retain
their original source attribution.
See `MUNICIPAL_MIXED_BUILDING_PRODUCTION.md` for its explicit endpoint and
finite-input limits.

The next source adds three ordinary furnace conversions: quartz block to
smooth quartz, stone to smooth stone, and sand to glass. Selection is limited
to the current funded material or one ingredient of its exact bench recipe.
Actual paid raw stock, coal, native 200-tick recipes and the original furnace
own production. Live repair authority and task-compatible machine contents
are rechecked across recipe callbacks before reservation and publication.
Eight new native cases are individually required, bringing this successor's
city inventory to 74. All 32 reader controls pass locally; compilation and
native execution remain pending for this source. See
`MUNICIPAL_BUILDING_SMELTING.md`. No natural raw source, recursive recipe
search, concrete manufacture or fully manufactured shop is implied.

An optional GameTest-source observer, enabled only by
`huntersgates.development.observeMovement53=true`, records bounded existing
worker, navigation, MoveControl and Brain state around cursors 52–54. It
does not query a new path, initialize Society state, drive work, move the
body or change the original full-shop fixture or its assertions. All three
event listeners use LOWEST priority; relative order among equal-priority
city and observer listeners is unspecified. Recorded cursor and last-paid
tick fields identify the phase actually observed. Its observations are
diagnostic evidence, not an additional acceptance pass.

The exact original provider build remains unexecuted locally after its
original NeoForm decompiler cache key missed. Its recorded resource
assessment found 3.68 GiB available against an original 4 GiB heap ceiling;
that ceiling is not a measurement of resident demand. An externally monitored
original-command warm-up is being assessed, with an abort on actual memory
pressure. The different cached heap spelling is not an original-key hit. Both original
normal-clock process restarts, combined provider/optional-absence/transport,
visual/performance and the mandatory implementation scope below remain open.

## Retained earlier checkpoint: b12 has two native failures

The material-production candidate `b12d525138d3f264750bd834475087f44ae31a66`
(tree `605df0c138d4361b082f310aabd29c56d3e4ad5a`) is **not qualified**. Its
actual full build passed 1,049 JVM cases in 251 suites with no failures,
errors or skips, native/client compilation and 275-holder isolation. All 28
evidence-reader controls passed. The complete agreed native inventory then
executed all 50 exact cases: **48 passed and two failed**. The inventory is
bound by SHA-256 `13e057b93e4cd5f7f4feff05b50fc3fa0405d6e578689d365625116ecad1bdb9`.

The ten new furnace-custody and exact building-recipe cases passed, as did the
original production/raw cases, all 17 water cases, six development-custody
cases, six service/pickup cases, four original movement cases and three of the
four newer movement cases. The original full-shop case and raised-origin
movement case failed with final XML and normal save/shutdown; no result was
substituted or deadline extended.

The full shop stopped at **104/393 placements and 35/82 pickups** at its original
23,999-tick deadline. It retained one matching glass block. Every one of the
256 preserved native tail observations records the worker's body intersecting
that next cell, while 255 record no navigation path. The native writer's
all-entity collision guard refuses this occupied cell, but the work controller
can stop navigation on range and visibility alone. This is an
evidence-supported attendance/navigation mismatch; the receipt does not
record each individual rejected writer call. The original receipt SHA-256 is
`010922530cf81e95be5946ff38021b44ec92ad84c19ac99726067ce9945c200b` and final XML
SHA-256 is `8975d094f1af998c97cccce59284c31ea91379272defb5f0738c5b099c478cf3`.

The raised-origin failure observes a correctly accounted single placement,
then a descending body. Its sparse trace does not establish the exact body
phase at the write. Diagnostic source
`05b377bc3892ed109a0d125493deeb4672af0408` changes only read-only observation,
retaining all 32 original assertions and the 600-tick limit. Its one native
run passed and captured the write on fully supported ground at tick 122,
through `SocietyBridgeEvents.tick`, followed by observation at tick 123. That
proves this run's ordering; it does not reconstruct or erase the b12 failure.
Diagnostic receipt SHA-256 is
`f66a9148560a39bd757d922db0d14a9172a0daecbb8654d36ec319155e793cff`, and XML
SHA-256 is `feb871aa68b68b155777cbedf67524200b6fc3cdc79f436d8a2d44e7142e14bd`.

## Earlier full-shop checkpoint: source 090

Published source `090fbc0813ffb1791ebacd7dce3d6643854a44f3`, tree
`98cd3d94e5b3666097cdf44ec81f0be2cd1c4f8e`, passes the original complete shop
journey. It is tree-identical to local `ed522a32505f9aae46220bc30f22b1a621d71795`.
The original test remains byte-identical at SHA-256
`1b56cbd91d45569aa2c567668503451e218d68a522850f524def41c438afa21d`.

| Actual source 090 result | Retained evidence |
| --- | --- |
| 393/393 paid placements and 82/82 actual pickups; no remaining cargo, source stock or escrow; commissioned shop, funded restock and first real sale | Original receipt SHA-256 `dc6545e7cea794d0ec5be4273fab397134990bc258a23fe902a8f021d06583d3` |
| Exact original full-shop case passes; exit 0 and normal all-dimension save/shutdown | Final XML SHA-256 `4a19a1b2436e2765f5e7ad12f06d46f70c8081dcf29aeff1c29ec695c8d81c47` |
| Actual 24,000 preparation ticks and 20,542 construction/use ticks within the unchanged 23,999 bound | Original fixture inputs, movement limit, money and clocks retained |
| All eight targeted native movement cases pass in two exact four-case groups | XML SHA-256 `954321cb56c87d4c59f75e345c520d4e0d878a2ff8ca31554f5230aa357634df` and `74ad8e367138e783651f10041f0ab231f5809475d47456481a95a3af8f99bcbb` |
| 1,049 JVM cases across 251 suites; no failures/errors/skips; native/client compilation and 273-holder isolation pass | Original Gradle reports; 26 evidence-reader controls also pass |

The supplier-return correction retains short supported native floor endpoints
toward the original entrance when the long supplier query returns a partial
path. Outside workers can approach that entrance before entering the bounded
floor graph. The final correction admits the actual occupied starting node
of an exact native path from an unchanged, already-paid bottom quartz stair;
its next node must descend to an adjacent supported original floor, and all
future nodes retain the original support checks. It does not admit the three
observed routes containing unsafe future lectern nodes. The baseline and
positive native components retain their own exact sources and original
failed reports.

Earlier full journeys remain failed: e68 stopped at 294/393 and 075 at 376/393.
The passing 090 journey still contains a 3,152-tick 105-to-106 interval; the pass
does not establish that every retained-history movement delay is eliminated.
Its initial finite finished materials are declared fixture inputs. This
proves complete construction, opening and use under that contract, not
upstream manufacture, natural generation or process restart.

The original two-process development restart on 090 was terminated by signal
9 after 980.578 seconds before its first checkpoint. The host records
`timed_out=false`; the cause remains unestablished. Its 145 original run files,
actual 1,280 MiB / four-CPU launch and resource observations are preserved. No
completed checkpoint/resume or normal-stop receipt exists. Both original
development and repair restarts remain required under normal 20 TPS and their
original deadlines. Modern provider/optional-absence/transport/visual/performance
gates remain required. The subsequent material-production results are recorded
above on their actual source; the 090 pass is not relabeled as their result.

## One municipal water collection owner

`MunicipalWaterSupply` owns source selection and bucket exchange. `MunicipalRawSupply` dispatches attended water work through that owner after revalidating the current repair destination, funding, original engineer, employer, native body, and outstanding demand. The same live demand checks govern mining and crafting inputs for a required bucket. The former rain supplier is only a stateless compatibility adapter for the original component tests.

| Saved supplier policy | Physical supply retained |
| --- | --- |
| Original repair / ore supplier | Original layout; no water fixtures added |
| `modern_furnished_v4_water_supplier` | Its original two finite full native cauldrons |
| `modern_furnished_v4_rain_supplier` | Its original empty open-air rain cauldron |
| `modern_furnished_v4_reserve_supplier` | Rain collector plus six separately enclosed source cells, glass covers and actual powered local intake |

Fresh supplier selection retains the reserve policy. Reopening any earlier policy keeps its exact layout; shared collection capability does not add another template's reservoirs. A full native rain collector takes precedence over the powered reserve. Missing power, breached enclosure, flowing water, unavailable chunks, protected cells, inappropriate bucket components or insufficient inventory capacity deny the operation.

The exchange reserves one actual plain bucket before the native block write. A denied preflight or verified unchanged source returns that input. A verified drained source yields exactly one water bucket, including when a synchronous notification throws after the write. A conflicting native result preserves the foreign block and does not invent either a successful output or a refunded input. The shared reconstruction guard prevents nested collection or repair work. This does not claim crash atomicity across independent Minecraft files.

The existing courier carries and settles the filled bucket; the attended civic refill retains its existing fee. Its actual empty remainder returns through the same saved worker and inventories without another sale. All water-capable saved supplier policies support that return. Invalid employment releases an uncollected return duty through the original guarded repair pass while leaving the bucket in its civic inventory.

Reconstruction restores a destroyed supply vessel empty. That applies to newly observed damage and historical saved full-cauldron repair records, for both rain collectors and the older two-cauldron reservoirs. Lost water is never recreated for the repair fee.

## City access and signal follow-up

The cumulative city source retains terminal recovery, indoor service directions, market frontage, warehouse pickup, cold signal authorization and remembered public exits. The loaded-only property exit guard now checks actual completed native FULL chunks across the same epsilon-aware collision bounds that Minecraft queries. A ticketed chunk holder is not sufficient.

The existing cold-to-live signal test prepares the exact 5-by-5 FULL terrain prerequisites required by native entity-ticking promotion, using 25 separate radius-zero FULL-only tickets. It retains the original cold and live cycles, the same ordinary center forced ticket, and the original 6,000/4,000 tick limits. Bounded readiness observations describe a failure without completing native futures or changing simulation time.

## Qualification contract

The Society evidence inventory requires every annotated case from the original water maintenance, rain, reserve, bucket return, service discovery, workshop pickup and property exit classes, plus the new upstream water exchange cases. Extra unrelated passes cannot substitute for a missing required case.

Native components explicitly author finite water/material inputs and some worker endpoints. Their success alone does not prove a natural commute, native weather accumulation, a process restart or citywide supply. The original full 393-step construction journey, real development and repair process restarts, optional-dependency absence, combined provider/transport and visual/performance gates remain necessary. Test execution results belong to their exact source and retained original reports.

The original mandatory scope in `USER_REQUIREMENTS.md` and `AIR_MARITIME_AND_URBAN_REQUIREMENTS.md` remains open where production lacks it: broader housing/district growth, autonomous construction material manufacture, regional construction freight and larger municipal infrastructure. A six-source commissioning reserve is a local finite supply, not a metropolitan water network. Final cross-system acceptance must use the accepted integration-owner source; this candidate does not supersede PR218/PR247 ownership or authorize release and activation.
