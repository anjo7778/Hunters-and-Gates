# Quoted freight and repeat rentals at city terminals

Development continuation of workshop checkpoint
`395215a3308b384c0898c3b441c76af35d84b5f5`.

## Freight dispatch and collection

The Services tab at a commissioned freight terminal now shows the existing
transport owner's available freight fare before dispatch. The button carries
that displayed maximum fare and the recipient identity; ordinary terminal
offers address the parcel to the current player. A request never substitutes
the player's whole current wallet for the displayed maximum. The original
service may select an available cheaper journey, but cannot charge above the
accepted cap. If no available journey fits that cap, dispatch leaves the held
stack and wallet untouched. Old requests without an explicit fare must be
refreshed.

The existing `TransportService.quote` and `CityFreightService.send` still own
route selection, infrastructure admission, payment and exact item escrow. The
quote owner may register existing road services; this is not a second routing
or quoting system. Only destinations visible on the current terminal page are
quoted, after clamping an outdated page offset. Empty hands and unavailable
routes do not offer a dispatch action.

Saved personal parcels show usable addresses and their existing transport
payment/status information. Active records remain visible, followed by the
three newest collected records. Other players' parcels and guild cargo are
excluded. The projection never advances a trip, changes parcel status or
releases an item.

- Collection is offered for saved arrived or returned cargo only to the
  appropriate collector, at its commissioned collection entrance. Returned
  cargo belongs to its sender. The original inventory-space and item checks
  still apply when the action reaches the service.
- Remote collectors can request the existing road directions to
  `collectionFacility()`, including a recovery destination that differs from
  the original arrival terminal. A navigation request still requires an open
  route in the existing road graph.
- Cancellation is offered only for the sender's exact linked freight trip
  while it is waiting, on its first leg, with no elapsed movement and no
  physical carrier attached. The original cancellation/refund owner rechecks
  the request. Dispatched or recovering cargo is not presented as cancellable.
- Collected records remain a short history with no repeated collection or
  cancellation actions.

This increment adds no recipient directory, cargo inventory, refund ledger,
delivery clock, route owner or shortcut around physical carrier admission.

## Repeat furnished rentals

The property terminal now treats a public rental as available when its previous
saved lease has expired, even though the previous renter identity is retained.
That is the same vacancy rule already used by `CityLifeService.rent` and the
phone estate interface. An active lease continues to hide the rental action.
The existing property version, price, treasury credit and keycard authority
remain the transaction boundary; a stale or forged action cannot replace an
active tenant through this adapter.

## Regression scope

Focused unit coverage exercises accepted fare bounds, unavailable/empty
offers, packet text limits, private history and parcel action eligibility.
Native handler cases exercise actual fare debits, rejection without item loss,
original cancellation/refund and item collection, and expired/active lease
transactions with the native saved-data codec.

Saved arrival, recovery and lease-expiry inputs are explicit fixtures where
used. These cases do not establish a physical freight journey, natural passage
of a rental day, rendered terminal clicks, packet transport or a new-process
world rejoin. Existing carrier, boarding, original receipt and combined-city
acceptance gates remain required. Keep their original failures and budgets.

Run from `addon` after fetching the original pinned dependencies:

```bash
./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel \
  test --tests com.huntersandgates.city.ui.CityFreightTerminalRowsTest

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel -PgameTestFilter=freightTerminal \
  runGameTestServer

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel -PgameTestFilter=rentalTerminal \
  runGameTestServer
```

Preserve each original native report before the next invocation. Full combined
acceptance must use the reconciled final source and dependency inventory before
main merge, release or managed-world activation. Dev006 remains a separate
immutable preview.
