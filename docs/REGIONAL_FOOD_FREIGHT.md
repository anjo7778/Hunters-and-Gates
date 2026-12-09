# Regional food freight contract

**Native continuation:** [implemented handoffs, recovery, operations and qualification](REGIONAL_ECONOMY_NATIVE.md).
The foundation verification below describes the earlier isolated contract slice.

The original `FoodEconomy.Shipment` remains the sole cargo owner from source
reservation to the existing durable CityLife receipt. Transport carries an
immutable reference to that shipment; it does not create a CityLife item parcel.

## Accounts and booking

The receiving CityLife business pays the original transport fare from its
existing cash. Its `BUSINESS` actor is the deterministic identity of its original
facility, resolved against the original business and property. Fare debit,
original ticket and cancellation refund all belong to the same native Society
save. Refunds return to that same business even if its shop later closes. No
treasury subsidy, new wallet, civilian identity or player inventory is involved.

An immutable manifest binds every Food city-supply field, the origin and
destination parking facilities, and the receiving business identity. Its
canonical cargo string yields one deterministic original trip identity. A
retry can recover that exact original ticket without another debit. A conflicting
identity, exhausted ledger, unavailable route or insufficient invoice-plus-fare
funding rejects the booking before mutation. A cancelled ticket cannot be
replaced by retrying the same manifest. Generic terminal retirement and pruning
retain business tickets. Qualified retirement proves the durable
source acknowledgement and original receiver receipt before deleting this
replay guard.

## Native admission and custody

Booking requires the same reserved shipment, courier and source anchor in both
the live Food owner and an independently decoded healthy primary Food save. The
native bridge must also prove the immutable original mapping, commissioned source and receiver, original
available driver, and actual first-mile arrival at the origin parking. A boolean
or synthetic position is not native evidence. The first supported itinerary is
one original ready road-freight route between validated native parking stops.

The existing local 24-block walking limit is unchanged. Regional travel must use
the original road vehicle, route and physical arrival. The source must retain
the exact transport attachment and reconcile it after reload. Unloaded endpoints,
missing original owners, stale mappings, occupied drivers, road closures and
unproved arrivals leave the one cargo reservation pending. Final receipt requires
actual final-mile arrival at the mapped store before the existing two-save
settlement protocol runs.

The implemented physical connection uses terminal handoffs. The original Food
driver takes the shipment to origin parking and returns locally to the source.
The original road carrier transports the manifest without a second passenger
ticket or an item parcel. An identified employee of the receiving store walks
to destination parking, takes the delivery and physically returns to that
store. The employee's other original routines and trips must remain unavailable
while the same saved shipment reserves that handoff. A cross-region courier
round trip is not implicit in the freight fare.

Cancellation must preserve cargo at its authenticated origin or recovery terminal.
A stranded truck must complete the existing physical recovery before the cargo
owner can admit a return handoff. A terminal ticket alone does not move stock or
authorize source restitution. The original refunded fare remains claimable by
the same business; the goods invoice is paid only by the original receiver
settlement.

## Implementation and verification boundary

The first independently testable slice implements account identity, original
cash debit/refund, canonical manifest, constrained original booking, retry
identity and persisted structural guards. Domain tests check exact rejection,
conservation, cancellation, overflow and codec reopen. Native endpoint mapping,
first/last-mile movement, physical dispatch and process-restart evidence are
separate required parts of the vertical and must be verified before claiming a
complete regional delivery path.

The initial slice did not enable native dispatch. The continuation now connects
explicitly enrolled original attachments to the native road adapter; generic
business trip requests remain closed. See the native continuation for the
physical and primary-save order and its separate execution evidence.
The existing transport schema is unchanged and existing actor kinds retain their
format. Older readers reject a saved `BUSINESS` actor under their existing strict
enum validation; they cannot safely resume these new tickets.

The committed implementation `ba594514f0e706e79f6707d692be2a43d67f3cae`
passed 181 domain and codec tests, including 24 new freight/account tests. The
original Food, CityLife, TransportState and payment regressions are included.
The codec tests used actual mapped vanilla Minecraft 1.21.1 classes from the
original NeoForm pipeline, including `NbtIo` compressed disk reopen; they did
not substitute NBT stubs. Full addon compilation and NeoForge runtime behavior
are outside this result. The combined invoice/fare outflow test also failed
against the retained earlier booking implementation before passing with the
aggregate account preflight. Exact commands, source/dependency hashes, test
reports and this boundary are retained in
[the verification record](verification/regional-freight-foundation-20261208/verification.json).
