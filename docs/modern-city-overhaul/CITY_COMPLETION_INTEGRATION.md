# Combined city gameplay integration

Prepared December 6, 2026 (America/Toronto). This is an implementation and qualification record, not whole-overhaul acceptance.

## Why this integration exists

PR241's finite water supply and PR259's rain, reserve and bucket return additions changed the same municipal owners independently. PR251 contains later cumulative city access, service discovery, workshop pickup and property exit corrections. Integrating only one of these branches would either leave the water conflict unresolved or omit newer city behavior.

This candidate preserves all three source histories: PR241 `896e2be60e2652314876a20ac25b20aaf6f97203`, PR259 `5581423c03882badf08ffd4b37b12eee29f0728c`, and PR251 `5733a07e1305e103f749c6fccaa48850b81603f5`. It retains their original acceptance cases and the union of their build and evidence gates. No dependency version, native clock, movement bound, payment owner, player save, or existing-world template is migrated.

## Actual full-shop checkpoint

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

The original two-process development restart is running separately on 090
under normal 20 TPS and its original deadlines. It has no completed receipt at
this documentation checkpoint. The three-process repair restart and modern
provider/optional-absence/transport/visual/performance gates remain required.
The subsequent finite building-recipe and furnace-custody increments are
source-reviewed but uncompiled/unexecuted here; the 090 results are not
relabeled as results for those changes.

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
