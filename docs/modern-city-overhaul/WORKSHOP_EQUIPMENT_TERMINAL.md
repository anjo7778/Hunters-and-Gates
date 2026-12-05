# Workshop equipment in the city terminal

Development continuation of passenger-terminal checkpoint
`019c7e3deb5f229ec0636a2a967c18456172e9b9`.

## Playable interaction

The Services tab at an existing commissioned WORKSHOP now opens the original
staffed equipment counter. It displays eligible local Hunter consignments,
their original item identity, quantity, condition and total stack price. The
purchase button buys the complete displayed stack through the existing
counter quote.

The counter must have an actual loaded, healthy employee on duty at that
workshop. Empty stock and unavailable staffing retain the counter owner's
explicit message and offer no equipment purchase. The terminal does not
generate merchandise, commission a building or create a replacement employee.

After buying, the player collects the original item through the existing
Market warehouse. A **Market warehouse** button opens that ordinary global
Market screen directly in its Warehouse section, with the terminal retained
as its parent. It does not grant a
new local Market page to workshop institutions or add another collection
path. Native Market permissions, item custody and inventory-space checks
remain authoritative.

Workshops no longer advertise the generic **Buy one** buttons for their
production iron and sticks. The generic retail purchase service already
rejects workshop purchases. Ordinary SHOP, SUPERMARKET and RESTAURANT stock
continues to use that retail service.

## Existing owners and quote lifetime

`CityEquipmentCounter` owns stock selection, staffing and location checks,
the connection's single-use quote, and purchase admission. `CommerceService`
and the original marketplace ledger own payment, the exact consigned stack,
the buyer's collection and the seller's funded payable. The existing native
gold account is used unchanged; this increment introduces no currency bridge.

The terminal calls `CityEquipmentCounter.open` once per workshop Services
render. Each original offer retains its index in that complete quote before
institution rows and the five-row terminal page are applied. Refreshing or
changing page obtains a new quote and invalidates the preceding one.

Purchases consume the displayed token and original index before the terminal
renders its replacement page. The original owner rechecks the 1,200-active-tick
lease, player, facility, property version, staff identity and duty, proximity,
seller, exact item components, listing dates and price. Stale or replayed
requests do not become a fresh purchase. No second quote cache is added.

Display text respects the existing terminal packet limits. Truncating a long
display name or item identifier never changes the original offer, its price,
or its stored item components.

## Verification scope

Focused unit coverage checks original quote indices across all sixteen owner
offers, display and packet bounds, quantity/condition/total-price presentation,
and unavailable or empty counters. Native terminal coverage exercises the
actual handler, original payment and collection owners, pagination and
rejected stale requests. The existing standalone staffed-counter regression
continues to cover its unchanged owner.

The native fixtures establish a saved employee arrival and supply an original
component-bearing consignment through the existing commerce operations. They
do not certify autonomous commuting, blacksmith production, or commissioning
new CityWorld shops. Development preview Dev006 remains a separate immutable
world; its decorative shop fronts are not activated by this terminal adapter.

Run from `addon` after fetching the original pinned dependencies:

```bash
./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel \
  test --tests com.huntersandgates.city.ui.CityEquipmentTerminalRowsTest

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel -PgameTestFilter=workshopTerminal \
  runGameTestServer

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel \
  -PgameTestFilter=staffedEquipmentCounterUsesOneRealLocalConsignmentAndNativeSettlement \
  runGameTestServer
```

Preserve original reports and logs between native invocations. Passing a
filtered case is scoped evidence; full combined city, transport, provider and
rendered acceptance remains required before merge to main or activation.
