# Bounded raw supply for the existing development worker

## Gameplay change

An assigned engineer whose current original development step lacks its finished
material can now perform the existing municipal raw-supply task. Finished stock
still takes priority, followed by an available complete native bench batch. The
raw path is used only when both are absent. It reuses the original supplier
navigation, attendance, finite ore cells, borrowed pickaxe, mining progress,
native furnace and native barrel. The normal bench owner and normal project
pickup remain responsible for the later stages.

The raw path requires the current funded project, its exact original next
blueprint material, its existing assigned and employed eligible engineer, empty
project cargo, the same original supplier, and real native endpoint attendance.
The current registered final crafting recipe must also be usable. Raw work
changes neither the construction cursor nor escrow, wages, fares or payments.
No new persisted mining clock, wallet, route, stock source or template is added.
The existing ephemeral mining observation is keyed to the actual live repair or
development demand; a newly loaded owner restarts that observation.

The original reconstruction commit guard encloses callback-capable preparation
and mutation. A native recipe callback is followed by fresh demand, attendance
and exact source/destination checks. Furnace transfers keep the existing b12
source-reservation and conditional-refund contract. A callback that changes
foreign inventory after reservation can make the reserved item unavailable;
that path does not authorize an overwrite or invent a refund. It is not an
atomic recovery guarantee.

Mining also rechecks the original native barrel and inventory after the native
ore-removal callback. A tool moved into another owner during that callback
cannot be recreated from the pre-removal snapshot. The actually consumed
original ore cell retains its finite receipt even when changed custody prevents
publication of loot; that conflict does not invent a replacement ore item.

## Supported and missing inputs

This increment dispatches only the raw capabilities that already existed:

| Native source | Original processing | Current possible final products |
| --- | --- | --- |
| Original redstone ore cells | Native loot using the actual issued tool | Redstone block |
| Original iron ore and coal cells | Native raw iron loot, original furnace ticks | Iron block, iron bars, cauldron, bucket, iron door |
| Original copper ore and coal cells | Native raw copper loot, original furnace ticks | Copper block |

The current blueprint and registered recipe still decide which product is
needed. The table does not create demand for unused products or add a recursive
recipe planner. Canonical water collection and repair dispatch are retained.

Each original yard has twelve cells of each of its four resources. Extraction
never restores a cell, clears its saved receipt, replaces a worn-out tool or
creates fuel. A full original shop needs at least twenty-one iron ingots for its
bars, doors and iron block, so one plain twelve-cell iron yard cannot supply all
of it. Native copper loot is variable; its actual drops remain authoritative.

There is no added quartz, sand, gravel, timber, dye, prismarine, paper or leather
source. Glass smelting, concrete-powder mixing and physical hardening, sea-lantern
inputs, heterogeneous furnishing recipes and public regional procurement remain
separate missing supply stages. The original full-shop journey starts from its
explicit finite finished-item stock; its passing result is not evidence of a
shop manufactured from this yard.

## New native controls

`NativeSocietyDevelopmentRawSupplyGameTests` uses the original six-facility
plan, the original generation writer and its issued pickaxe. It declares only
the already-paid shop prefix needed to select the current original material;
that prefix transfers existing project escrow to the existing company. It does
not seed raw iron, coal, ingots or doors. The actual engineer is spawned once at
the original source entrance, then joined to the ordinary scheduler. The tests
do not invoke `extract`, set furnace cooking progress, tick a machine manually,
move the worker after setup or add a second periodic work driver.

The native cases are:

1. `developmentEngineerMinesNativeOreSmeltsAndCollectsOriginalDoorBatch`: real
   observed mining waits and tool wear, six native 200-tick iron smelts, the
   registered six-ingot/three-door recipe and a separate original attended
   pickup. It checks finite source receipts, actual material custody, accounts,
   bounded movement and existing save-codec fields. Its new gameplay budget is
   4,800 native ticks after readiness.
2. `nativeRecipeCallbackCannotDuplicateTransferredFurnaceOutput`: after real
   mining and cooking, the final recipe callback moves the first cooked ingot
   into an actual native item owner between transfer snapshot and reservation.
   Normal callback return cannot recreate that ingot in the barrel.
3. `nativeRecipeCallbackCannotOverwriteChangedReservedDestination`: after real
   cooking and source reservation, the callback moves the original pickaxe
   into the destination slot. It must survive unchanged. The receipt explicitly
   records one unavailable reserved ingot; no exact-recovery claim is made.
4. `nativeRecipeCallbackRechecksCurrentDevelopmentBeforeFurnacePublication`:
   the callback invalidates the current cargo phase after reservation. Exact
   unchanged native inventory permits the existing conditional refund and no
   unauthorized publication.
5. `nativeRecipeCallbackCannotRecreateBorrowedMiningTool`: after actual mining
   progress, the final authorization callback moves the issued tool into a
   separate real item owner. The original ore and receipt stay untouched, and
   neither tool nor loot is recreated.
6. `nativeOreWriteCallbackCannotRecreateTransferredToolOrPublishStaleLoot`:
   after actual mining progress, a native neighbor notification moves the
   issued tool into another real item owner during ore removal. The completed
   removal retains its original finite receipt, while changed custody blocks
   stale tool/loot publication. One unavailable extracted input is explicit.
7. `developmentRawWorkRequiresExactFundedWorkerAndFiniteOriginalSource`:
   bounded denial checks cover invalid funding, employment, worker, cargo,
   recipe, nesting, absent body, exhausted saved cells and an unsupported
   original quartz demand. No denied path changes an account or native stock.

The five callback journeys each retain a new 2,400-native-tick gameplay budget.
They instrument actual native recipe or neighbor callbacks only at the
identified raw owner boundary and return normally; their stack observation
does not drive work. Each case has a separate native GameTest batch so its
temporary original Society fixture cannot overlap another case's owner.
All existing test source and deadlines remain unchanged. Each asynchronous
case preserves a bounded diagnostic JSON receipt in
`development-journey-evidence/raw-development-<mode>-<paid-prefix>.json`.

## Qualification status

This is an isolated source increment based on published
`b12d525138d3f264750bd834475087f44ae31a66`. Static review and native execution are
separate gates. No compilation or native pass is asserted by this document.
The runtime owner must compile the final exact source, run these cases and the
relevant original repair, water, production and construction regressions, and
bind their exact test names and receipts before integration is called accepted.
