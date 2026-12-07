# Direct mixed-ingredient municipal production

## Supported work

The original workshop bench can now process five additional direct native
recipes for current repair or funded development work:

| Finished product | Exact plain ingredients for one native batch | Complete output |
| --- | --- | --- |
| Barrel | 6 oak planks and 2 oak slabs | 1 barrel |
| Smoker | 4 oak logs and 1 furnace | 1 smoker |
| Lectern | 4 oak slabs and 1 bookshelf | 1 lectern |
| Light-blue stained glass | 8 glass and 1 light-blue dye | 8 stained-glass blocks |
| Sea lantern | 4 prismarine shards and 5 prismarine crystals | 1 sea lantern |

The wood choices are deliberately the same plain oak family already supported
by existing production. Native wood-tag recipes accept those items, but this
increment does not authorize arbitrary wood variants or strip components from
an offered stack. The actual installed shaped recipe must match the precise
3-by-3 grid, assemble the exact component-free output quantity and leave no
remainders. An absent or incompatible recipe authorizes neither production nor
new ingredient demand.

All fourteen existing recipes, including the canonical empty bucket, retain
their identifiers, patterns, quantities and existing package API. The original
single-input planner API delegates to the same typed reservation algorithm used
for the new mixed inputs. Native recipe lookup remains authoritative; the
bounded specification is not a recipe executor or a second stock owner.

## Inventory and authorization

The existing native supplier barrel, bench, assigned worker, current demand,
public account and pickup remain the owners. A batch needs every distinct
ingredient in its actual quantity. Equal aggregate item counts cannot replace
a missing ingredient. Component-bearing and unrelated stacks remain untouched.
The complete output must fit after the actual ingredient removals.

The existing reconstruction guard covers preparation, demand revalidation,
reservation, output publication and conditional refund. Every ingredient is
reserved before the first output slot is published. The existing full-inventory
check before each native setter now compares the typed ingredient quantities.
A normal-return callback that moves a later ingredient during an earlier
reservation prevents output and preserves that foreign custody. The existing
conservative refund contract can leave already reserved inputs unavailable
when foreign inventory changes; it does not invent a refund or claim atomic
recovery.

No development navigation, water handling, mining, furnace or intake settlement
code changes in this increment. Existing raw dispatch continues to see only its
original single-input catalog and finite capabilities. The five mixed recipes
create no recursive ingredient demand or raw-source task.

## Actual ingredient intake

An offered ingredient is quoted only for the current usable recipe's standing
requirement, less its actual existing plain stock. Partial batches therefore
produce separate bounded quotes for the materials still missing. Actual player
items, the original public account, native player wallet, treasury reserve,
external-outflow limit and native barrel capacity still govern settlement.
Finished stock retains its original priority.

The only added provisional intake prices are:

| Actual offered item | Gold per item |
| --- | --- |
| Oak slab | 1 |
| Prismarine shard | 1 |
| Prismarine crystals | 1 |
| Glass | 2 |
| Light-blue dye | 2 |
| Furnace | 4 |

All existing item prices remain unchanged. Procurement status lists all the
required ingredients rather than reporting only one side of a mixed recipe.

## Native controls and their scope

`NativeSocietyMixedBuildingProductionGameTests` adds eight cases in separate
native batches so temporary Society fixtures cannot overlap their owners.
The five positive cases each start with the original six-facility plan and its
issued tool, an explicitly declared paid original shop prefix, and finite
plain ingredients in an actual player inventory. Ingredients enter the native
supplier barrel through the existing funded public intake. A separately
positioned original NoAI engineer exercises the original bench dispatch and
then the original attended locker pickup. Every positive case observes that
both ingredients have left stock before output and denies nested production.
These are endpoint components, with no travel or ingredient-sourcing claim.

The additional cases cover all five recipes' missing-one-ingredient,
component-bearing-input and real-capacity denials; partial actual glass intake
and incompatible installed recipe variants; and a normal-return native
callback after only the first ingredient reservation. That last case moves
actual dye into a native item entity, publishes no glass and explicitly records
eight unavailable reserved glass inputs. It does not claim exact recovery.

The seven endpoint cases retain newly declared 200-native-tick gameplay budgets
after the existing bounded readiness phase. The synchronous preflight case has
a 300-tick budget. No existing test, assertion, deadline, production timer or
furnace progress is changed. Diagnostic JSON files are written under
`development-journey-evidence/mixed-production-<product>-<mode>.json` and retain
actual payments, inventory, project cargo and any foreign item owner.

## Remaining supply limits and qualification

These recipes require actual slabs, planks, logs, a furnace, a bookshelf, glass,
dye and prismarine ingredients. They add no timber, quarry, dye, guardian-loot,
glass-smelting, quartz or regional-procurement source. Concrete mixing and
physical hardening remain separate. A full shop manufactured from raw sources
is not established by these components.

This isolated source increment descends from immutable raw-supply commit
`2b9408d285196726baaddee7c93648e9603b4530` and its additive fixture-bound correction
`e167cf3f413349c539fcea27886c4653e83a68c1`. Its source review, exact compilation and
native execution are separate gates. Prior native results for the original
fourteen recipes or raw dispatch do not qualify this changed source. The final
combined candidate needs the eight new cases and the retained original water,
repair, production, raw-supply and construction regressions before acceptance.
