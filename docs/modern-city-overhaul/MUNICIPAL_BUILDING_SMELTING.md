# Finite building-material smelting through the original municipal furnace

## Scope and status

This increment extends `MunicipalRawSupply`, the existing finite municipal raw
and furnace owner. It adds three installed native smelting transformations:

| Actual plain input | Actual plain output | Native input/output quantity | Required installed cooking time |
| --- | --- | --- | --- |
| Quartz block | Smooth quartz | 1 → 1 | 200 native ticks |
| Stone | Smooth stone | 1 → 1 | 200 native ticks |
| Sand | Glass | 1 → 1 | 200 native ticks |

The pinned Minecraft recipe resources declare these quantities and times. The
glass recipe accepts the native `smelts_to_glass` tag; this municipal increment
deliberately offers only plain sand as its fixed input. It does not add red sand
or choose an arbitrary tag member.

Source review and source checks are separate from compilation and native
execution. This document describes the intended behavior and acceptance cases;
it is not a native pass receipt. Earlier core or mixed-recipe results must not
be attributed to this source snapshot.

## Current demand and existing owners

Selection is bounded to the current funded development step or the original
eligible repair demand. It may select the demanded smelted material directly,
or one immediate ingredient of that material's exact registered bench recipe.
For the current shop this makes the following chains usable:

| Current original material | One bounded furnace step | Subsequent original work |
| --- | --- | --- |
| Smooth quartz | 1 quartz block → 1 smooth quartz | Existing attended pickup |
| Smooth quartz slabs | 3 quartz blocks → 3 smooth quartz | Existing 3 → 6 bench recipe |
| Smooth quartz stairs | 6 quartz blocks → 6 smooth quartz | Existing 6 → 4 bench recipe |
| Smooth stone slabs | 3 stone → 3 smooth stone | Existing 3 → 6 bench recipe |
| Light-blue stained glass | 8 sand → 8 glass | Existing glass + actual dye → 8 stained glass |

There is no recursive search for intermediate ingredients. In particular,
this owner does not find quartz, mine stone or sand, make dye, or create fuel.
New building work waits for actual raw and fuel stock. Existing metal and
redstone extraction, tool wear, original finite-cell receipts and their coal
acquisition paths remain in place.

The existing source barrel, original furnace block entity, assigned worker,
public account, project escrow, bench dispatch, pickup and repair courier keep
their roles. No account, inventory, job queue, scheduler or saved clock is added.
The ordinary native furnace alone burns fuel and advances cooking. Neither the
production code nor the fixtures write furnace progress or advance world time.

Native lookup must match the exact plain input, assemble exactly one plain
expected output, use the declared 200-tick recipe, and return no remainder. A
missing or incompatible recipe grants no new raw-input purchase or processing.
For an immediate bench ingredient, the exact final bench recipe must also be
available. The fourteen original bench recipes, five mixed recipes and canonical
water/bucket mapping are not changed by this increment.

## Finite intake and price policy

The existing public terminal purchases actual held native items through its
original quote, payment and native inventory transfer. The standing raw target
is one current batch minus already held intermediate stock and compatible
native furnace input/output. The intake owner then subtracts actual barrel raw
stock, as before. This prevents a partially loaded or cooked batch from buying
the same inputs again.

Each new batch needs at most eight outputs. A new coal quote is capped at one
and is unavailable while the actual furnace is lit or already holds fuel. An
expired partial burn may later require another actual coal purchase. This
observes native machine state; it does not create a replacement burn timer.

Only two provisional intake prices are added:

| New input | Original native gold per item |
| --- | ---: |
| Quartz block | 4 |
| Sand | 1 |

Existing stone and coal intake prices remain 2 each. Existing treasury reserve,
external outflow bounds, held-stack validation, quote freshness and settlement
remain the payment authority. These prices are game balance choices, not claims
about resource generation or a complete production economy.

## Callback custody and live repair authority

The existing reconstruction guard encloses callback-capable recipe checks and
both directions of furnace transfers. Read-only selection and demand queries
preserve a guard already held by their caller.

Ordinary non-water repair furnace dispatch now supplies a live predicate to the
same transfer owner. After recipe callbacks it rechecks the exact registered
job and destination, current employer membership, worker eligibility,
supplier/site, payability, outstanding material need and native attendance.
The existing private `furnaceWork` entry point used by original custody controls
remains available. Canonical water-refill dispatch retains its original owner
and behavior; this increment does not duplicate its request predicate.

A pure post-authorization check validates the actual machine snapshot before
it can become a transfer plan. Building work accepts only the selected plain
raw/result pair and plain coal. The original metal branch retains its supported
iron/copper states. This prevents a recipe callback from replacing machine
contents after the earlier recipe-aware inspection and having the replacement
adopted as municipal input or output.

Actual source reservation still precedes destination publication. Complete
native inventories are checked after callback-capable authorization and again
after reservation. The original conditional refund only restores an exact
reserved source with an entirely unchanged destination. A foreign destination
or retained output never earns a recreated source stack. A conflict can leave
already reserved material unavailable; the new repair control records that
quantity explicitly instead of calling the outcome atomic recovery.

## Native acceptance inventory

`NativeSocietyBuildingSmeltingGameTests` contains eight distinct batches:

1. `developmentEngineerSmeltsPaidQuartzAndCollectsOriginalSmoothQuartz`
2. `developmentEngineerSmeltsPaidStoneAndCraftsOriginalSmoothStoneSlabs`
3. `developmentEngineerSmeltsPaidSandAndCraftsOriginalStainedGlass`
4. `actualCookedBuildingOutputWaitsForNativeBarrelCapacity`
5. `nativeSmeltingRecipeCallbackCannotDuplicateTransferredCookedBuildingOutput`
6. `nativeSmeltingAuthorizationCannotCollectReplacedMachineContents`
7. `repairSmeltingCallbackRechecksEmploymentAndRetainsForeignDestination`
8. `buildingSmeltingRequiresCurrentNativeRecipesPlainInputsFuelAndFundedWorker`

The three positive journeys purchase explicit finite raw inputs and coal through
the original public intake. The glass case also purchases actual dye. After one
initial body spawn, only the ordinary joined-worker owners drive movement,
loading, native cooking, bench work and pickup. The cases observe one, three or
eight native smelts, respectively, and at least 200, 600 or 1,600 actual cooking
ticks. They verify exact accounts, unchanged construction escrow and cursor,
untouched original ore/tool receipts, and serialized original project cargo.

The capacity case transfers declared actual blocker stacks from the player to
the native barrel after loading. It requires a completed result to remain in
the furnace while the barrel is full for at least forty actual ticks, then returns one
blocker to its player owner and requires ordinary collection to resume.

The three callback cases wait for an actual cooked quartz result. They move that
real result to a separate native item owner, replace the machine output with the
actual issued tool, or remove real repair employment after output reservation
and move the actual tool into the intended destination. The last case requires
one explicitly unavailable reserved quartz, no foreign overwrite and no unsafe
refund. The repair fixture invokes the original procurement request once as a
declared component admission; it does not change the recorded cycle or claim
coverage of the reconstruction cycle-delay gate.

The denial case uses actual registered recipe replacements, plain-input and
fuel controls, exact project funding, worker eligibility, returning cargo and
the shared guard. It restores the recipe manager in `finally`. It cannot pass
merely by waiting for a future clock or manufacturing missing fuel.

All original tests and deadlines remain unchanged. These cases still require
compilation and actual execution on the integrated exact source, alongside
affected original raw, furnace, water, mixed-production and development gates.

## Remaining source obligations

These transformations do not establish natural or renewable quartz, sand,
stone, timber, prismarine, dye, paper or leather supplies. They do not implement
concrete powder manufacture or physical hardening, a public regional freight
procurement bridge, or a fully manufactured shop journey. The original finite
ore yard and explicit player inputs remain finite. Any later source extension
needs its own original-owner custody, physical execution and acceptance proof.
