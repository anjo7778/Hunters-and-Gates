# Native timber commissioning

The timber path turns an explicitly commissioned, finite standing oak trunk into
the material collector's real local marketplace stock. The existing native
Hunter body walks to the tree, holds a genuinely owned iron axe, spends native
ticks chopping, removes the original world blocks, and offers their exact native
loot through the existing Commerce warehouse and funded marketplace.

This implementation requires Hunter Society and the registered infrastructure
plan. It does not discover forests, claim arbitrary terrain, plant trees, regrow
stock, replenish municipal inventories, create a worker, or load chunks.

## Commission a tree

The existing `CountryServer.canEdit` authority governs both commands. In the
current country implementation this is the singleplayer world's owner. It does
not implicitly grant dedicated-server operators or ordinary players terrain
rights.

```text
/huntertimber commission <collector entity or UUID> <root x> <root y> <root z>
/huntertimber cancel <job UUID>
```

The owner must stand within sixteen blocks of the original root. Select an
existing, available material collector within twelve blocks, in their home
country and actual loaded Overworld presence. Navigation must be idle. The tree
must have two to four upright, default oak logs on dirt, a nonpersistent oak
canopy, no joined side logs, and sufficient safe loaded space for a short native
path. The command returns the finite job UUID needed for cancellation.

Facility footprints and their margins remain protected regardless of ownership.
This includes public facilities and player or civilian estates. Planned roads,
reserved rail chunks, training areas, tournament blocks, and block entities are
also excluded. Unknown or mismatched infrastructure authority denies the work.
An owner's command grants only the exact inspected trunk cells. It does not
waive the native mob-griefing policy or other mods' living-block-destruction
protection callbacks.

## A real axe is required

Commissioning first checks the authority and site. It then reuses the collector's
selected original iron axe, selects a safe local stored original, or purchases
the cheapest eligible affordable local fixed-price iron axe using the normal
native wallet and seller payable. The general combat-equipment purchase API
remains unchanged.

The tool must be one ordinary, unmodified iron axe with at least two durability
remaining. When a purchase is needed, missing or unaffordable local stock and a
full warehouse prevent spending or granting work. Unresolved tool custody, an
existing selected original weapon, and occupied unmarked hands also block
preparation. Repeating preparation reuses the same owned original without another
debit. A collector already owning a usable tool can retain it at full capacity;
harvesting waits for an available output slot. Any original bought before a later
draw or site revalidation fails remains in that collector's existing warehouse.

Native equipment custody draws the actual stored original and captures its
wear. Only the native idle sheath yields while a current timber activity still
owns its exact axe and route. Explicit native hand clearing, concealment, combat
replacement, damage, death, travel, and identity loss retain their existing
authority to interrupt the work.

## Source and output accounting

Each permission stores its original cells and remaining cells in `CommerceState`,
inside the existing native Society save envelope. The output lot identifier is
deterministic for that job and original cell. The loaded-chunk mutation observer
permanently retires a changed original, including an oak log replaced later with
an identical oak log. A replacement requires a new explicit commission.

Each normal successful chop follows these boundaries:

1. Verify the exact native actor, country, current permission, original axe,
   loaded safe cell, native reach, warehouse capacity, and elapsed chop time.
2. Run the native grief and destruction hooks, then recheck those authorities.
3. Compute the actual block's native loot using the owned axe and recheck again.
   This bounded path accepts exactly one ordinary oak log per original cell.
4. Retire the original cell before native block removal. Destroy without loose
   block drops and credit the one exact original into the same warehouse.
5. Wear the same live original axe once and offer that log at the existing local
   fixed-price market. A buyer must fund the existing escrow transaction before
   ownership changes or the seller receives money.

Full custody, a changed permission, an unavailable actor, a replaced path, an
expired approach, or a changed axe stops work before extraction. No elapsed
wall-clock catch-up occurs. Cancellation revokes remaining source cells and
leaves completed wood with its real owner. Save and load preserve receipts and
original stock together; the transient walk and swing sequence restarts through
normal native entity ticks after a valid presence returns.

## Explicit limits

The world block save and Society saved-data file are separate native persistence
owners. This change does not provide a cross-file crash transaction. The native
regression checks a real Society save-envelope round trip, rather than claiming
a process-kill/restart recovery test.

Arbitrary mod callbacks can change authority or capacity after native block
destruction has already become irreversible. That path conservatively retains
the source retirement without creating an output in a detached or over-capacity
warehouse; the removed resource may be lost. If a callback installs an older
services snapshot, the observed changed cell is also retired in that current
existing authority. If a callback sheathes or replaces the hand after removal,
the code skips wear instead of damaging an unrelated original. These bounds
prevent duplicate paid output; they are not a universal atomicity or exact-wear
claim for hostile callbacks.

Permissions are finite: at most 4,096 retained jobs, one active job per collector,
and two to four original oak logs per job. Exhausted and canceled receipts remain
for replay protection. There is no autonomous site discovery, renewable forestry,
logistics to unloaded regions, or broad harvest support for other trees.

## Verification

`TimberStateTest` checks finite permissions, overlapping worker/cell denial,
strict serialization, native Commerce reload, deterministic output identity, and
permanent source retirement.

`NativeSocietyTimberGameTests.originalCollectorWalksChopsAndListsFiniteOriginalOak`
uses the actual native presence factory, normal elapsed entity ticks and native
navigation. Its fixture buys a real player-held axe through the commissioning
path, exercises native interruption and resumption, walks to and removes three
actual logs, verifies exact axe wear and no loose duplicate logs, reloads the
native save envelope, and sells an original harvested log to a funded blacksmith.
It also checks ordinary-player, protected-property, full-storage, foreign-stock,
unfunded-tool, mob-griefing and protection-listener denials; cancellation and
identical replacement; and actual pre/post-destruction authority and hand
replacement callbacks. Fixture world blocks, owner identity, game rules, native
state, and chunk tickets are restored after the test.
