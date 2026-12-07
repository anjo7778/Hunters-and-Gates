# Finite workshop production for construction

This increment lets the existing public workshop process owned native ingredients for the current admitted construction step. The original assigned engineer must attend the original crafting bench. The complete result stays in the original supplier barrel until a separate attended pickup. The existing project, worker, transport, placement, payment and save owners remain authoritative.

It is based on published `090fbc0813ffb1791ebacd7dce3d6643854a44f3`. It semantically adapts `municipal-building-production-patch-2` instead of replacing its older water and navigation source files. The six existing recipes, including the canonical bucket recipe, remain. These eight additional outputs use the installed native recipe manager:

| Actual plain ingredient | Quantity | Native output | Quantity |
| --- | ---: | --- | ---: |
| Iron ingot | 6 | Iron door | 3 |
| Smooth quartz | 3 | Smooth quartz slab | 6 |
| Smooth stone | 3 | Smooth stone slab | 6 |
| Smooth quartz | 6 | Smooth quartz stairs | 4 |
| Oak log | 1 | Oak planks | 4 |
| Oak planks | 6 | Oak stairs | 4 |
| Oak planks | 2 | Oak pressure plate | 1 |
| Oak planks | 4 | Crafting table | 1 |

The recipe key, actual crafting input, native match, assembled item/count/components and empty remaining-item result must all agree. Missing, special or incompatible recipes grant no processing. Existing finished stock takes priority. Custom-component ingredients and unrelated slots are preserved, and the entire result must fit. No replacement recipe is registered by production.

## Current demand and custody

Development processing requires the original current project, exact supplier, unchanged whole construction site, valid remaining escrow, empty project cargo, an eligible assigned engineer, and actual bench attendance. Its only input demand is one direct recipe for the current work item. For example, a current iron door may accept six ingots; it does not recursively request raw iron and furnace fuel. A current crafting table may accept four oak planks; it does not create a logging or multi-step production assignment.

The ordinary builder dispatches to that bench through its existing supplier approach. Processing changes no project cursor, cargo, escrow, company cash, sale, wage or account. After a batch exists, the original locker pickup resumes. The original worksite owner still performs each paid placement with its unchanged timing and physical attendance requirements.

The existing municipal terminal may purchase the missing portion of one compatible direct recipe from a player's actual voluntarily offered plain stack. Native recipe validation gates development ingredient demand and the existing repair ingredient branch; actual finished items and directly offered empty water containers retain their original demand rules. The original sixteen-item sale limit, available barrel capacity, treasury reserve, native player wallet, expected quote and external-outflow bound govern settlement. Oak planks receive a provisional one-gold intake quote; no new account or payment path is introduced.

Canonical water authorization remains `MunicipalWaterSupply.requested`. The original `prepare` path maps a refill to the existing bucket recipe only while `needsBucket` sees actual accessible water and neither a filled nor an empty bucket. The rain, frozen reservoir and fresh reserve policies retain their original collection and return owners. There is no separate container-production writer.

## Native mutation boundary

After the original repair authorization, processing holds the existing reconstruction guard through recipe callbacks, its native inventory reads, current demand revalidation, ingredient reservation, output and conditional rollback. Development processing acquires the same guard at entry. Read-only availability can run inside the original reconstruction advance pass and preserves that caller's already-held guard.

All ingredient removals occur before any result slot is published. Exact inventory snapshots are checked between native writes. A failed unpublished attempt may restore only its actually attempted ingredient slots when every native slot still matches the original or reserved state. A retained output, replaced barrel or foreign slot mutation prevents ingredient recreation. Unrelated and custom-component stacks are never used as rollback space. The guard is released even when a native callback throws. These are bounded same-thread custody checks; they do not claim crash atomicity between native chunks and Society files.

## Controls and acceptance

`NativeSocietyBuildingProductionGameTests` declares finite native stock and reuses the existing paid-door development fixture. The original carried fixture door remains a separate real item. Bench and locker poses are explicitly selected on the original supported floor and must satisfy actual attendance at one endpoint while failing attendance at the other. These are positioned endpoint components, not a claim that a worker traveled the production route.

Five controls cover:

1. All eight new actual native recipes plus the existing bucket, exact quantities, complete output capacity, missing ingredients, custom-component preservation, and availability during an already guarded reconstruction pass.
2. Ordinary builder dispatch, an ineligible worker, separate bench work and locker pickup, finished-stock priority, and unchanged construction/payment owners.
3. Throwing native setters before and after ingredient/output writes, late ingredient slots preceding early output slots, getter callback reentry, conditional refunds, retained results and guard release.
4. Missing/replaced native recipes for development and original repair intake, recipe callback reentry and invalidated demand, invalid funding and a changed future construction cell.
5. Actual finite player ingredient intake, already-owned input subtraction, stale/custom offers, treasury reserve, external-outflow ceiling and exact existing-account settlement.

The existing randomized `RepairProductionPlanTest` iterates every recipe and therefore also exercises the eight additions against slot-capacity and material-conservation properties. The pinned Minecraft resource JSON was inspected and matches the eight declared patterns/quantities. This source review is not execution evidence: exact-source compilation, these native controls and the affected existing repair/water controls still need to pass before integration is accepted.

## Remaining manufacturing scope

This increment does not create autonomous raw supply, concrete, colored glass, dyes, timber harvesting, quarrying, new furnace recipes, recursive planning, regional freight or complete industrial replenishment. It cannot turn a treasury balance or recipe label into inventory. The original full-shop journey uses explicitly declared finite finished stock; its success is a separate construction/navigation result and does not prove a fully manufactured shop.

The original requirements still include functional industry/logistics, utilities, autonomous construction, persistent growth and reconstruction. `DEMAND_DRIVEN_SHOP_DEVELOPMENT.md` and `GAMEPLAY_PRIORITY_STATUS.md` explicitly retain regional construction supply, industry with autonomous raw-material replenishment, new districts/housing and wider resource-backed disaster recovery as unfinished scope. This recipe increment is one bounded supply capability within that work.
