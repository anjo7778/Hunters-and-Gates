# Finite regional goods intake contract

**Native continuation:** [original Food paper/book/stick sources and physical regional delivery](REGIONAL_ECONOMY_NATIVE.md).
The historical contract verification below remains separate from native execution.

## Implemented boundary

The original CityLife business owner now supports explicitly admitted finite
deliveries of its existing non-food goods: workshop iron/sticks and printing
supplies. This section describes the receiver/source-adapter contract. The native
continuation adds `FoodFiniteGoodsSource` and explicit regional routes for real
paper/book/stick production and explicitly equipped native workshops. No separate source inventory, cash account, production
clock or shipment ledger is introduced.

`CityLifeState` keeps the existing business stock and cash. Its new optional
`finiteGoodsIntakes` map retains one latest exact receipt per supplied good. The
first accepted delivery simultaneously credits stock, debits business cash,
records external payment and establishes that good's one-way supplier binding.
There is no standalone switch that can disable abstract restock without a
successful first intake. Quoting, reserving, unavailable supply and zero stock
do not enroll the receiver.

Only goods with a retained successful receipt lose legacy replenishment. Other
goods, old saves and existing finite-food bindings retain their prior behavior.
After binding, an outage or reopen cannot restore abstract replenishment or
silently replace the original supplier.

An unused contract does not add an empty field to a business save. The writer
omits `finiteGoodsIntakes` until that business holds a real receipt, preserving
the legacy field set for older strict readers. A business with an actual finite
receipt requires this extended reader; its binding must not be silently discarded.

## Exact API and ownership

| API | Meaning |
| --- | --- |
| `FiniteGoodsSupplier(version, owner, source)` | Version-1 identity in the original `FOOD_ECONOMY` or `MUNICIPAL_RECOVERY` namespace |
| `FiniteGoodsAdmission(infrastructure, destination, good, supplier)` | Explicit trusted-server authority for one original infrastructure fingerprint, receiver, non-food good and supplier |
| `FiniteGoodsIntakeReceipt(version, sequence, supplier, destination, good, commodity, quantity, payment)` | Exact original source manifest; commodity must match the existing good; quantity is 1–8 |
| `finiteGoodsSupplyDemand(admission)` | Read-only deficit, bounded by the existing 32-unit target and eight-unit batch |
| `quoteFiniteGoodsIntake(receipt, admission)` | Rechecks the original receiver, binding, sequence, premises, available cash and stock capacity |
| `settleFiniteGoodsIntake(receipt, admission)` | Changes stock, cash, external payment, receipt and initial binding together in the original city save |
| `latestFiniteGoodsIntake(supplier)` | Derives the source-wide sequence watermark from original business receipts |

The receipt's version, owner namespace, original source identity, sequence,
destination, good, commodity, quantity and payment are all part of its exact
identity. Source sequences must increase across **all goods and destinations**
for that typed supplier. Same-sequence retargeting, changed quantities, old
replaced receipts and cross-good reuse are rejected. An exact retained receipt
retry is idempotent, including during a premises outage.

Supplier namespaces are distinct even when their local source strings match.
The source contract serializes one outstanding intake per typed supplier.
Receipts are bounded by the existing business and good counts; the sequence
watermark is derived rather than stored in another ledger.

An in-flight first batch may arrive after legacy restock reaches the 32-unit
order target. Intake therefore checks the existing 64-unit stock capacity,
while admission still orders only to the 32-unit target. This lets the already
reserved exact batch finish without prematurely disabling legacy supply.
Insufficient capacity holds the whole original manifest; it does not partially
release or rewrite its quantity/payment.

## Bounded coordinator and required source adapter

`FiniteGoodsSupplyCoordinator` uses `CitySupplyRecovery`, the existing ordered
cross-save policy. Its `OriginalSource` interface is an adapter to an existing
source owner. It does not implement a source ledger.

`reserveNext` requires healthy independently decoded source/city primaries,
matching source identity, a commissioned route, no outstanding receipt and the
same previous acknowledged receipt in both owners. It tries at most eight
read-only quantities and reserves at most one exact real-stock offer. Partial
finite availability and partial funding can therefore supply a smaller batch.

`step` performs at most one mutation. The sequence is:

1. The original source reserves its actual finite units and owns actual travel.
2. Original physical arrival produces the exact ready manifest.
3. Independently read source primary evidence confirms that ready reservation.
4. CityLife accepts the exact stock/payment/receipt and establishes binding.
5. Independently read city primary evidence confirms that receipt.
6. The original source credits payment and retires its original cargo once.
7. Independently read source acknowledgement completes the operation.

After any write, callers must save that owner and re-read the healthy primary
checkpoints. Missing readers, backups, dirty flags, in-memory serialization and
returned mutation flags cannot replace durable evidence. Conflicting or missing
evidence blocks progress. The previous acknowledgement must be durably aligned
before another source sequence can be reserved.

A production adapter still has to connect these calls to the **existing** Food
or municipal recovery manifest, stock, physical route, commissioned facility,
native inventory and save/readback owners. It must not manufacture a receipt
from an item name, use a new stock generator, or treat a Boolean test gate as
physical proof. The extended original Food manifest admits these existing commodity identities,
and the native adapter connects actual paper/book supply and renewable bamboo
through the original factory and warehouse into workshop stick intake.
Municipal recovery infrastructure, lockers and recurring iron sources remain
separate producer prerequisites; the common intake contract does not manufacture them.

## Verification boundary

The focused tests exercise actual `CityLifeState` and `CityLifeCodec` code with
declared finite source-adapter fixtures. They cover conserved completed payment
and stock, partial supply/funding, missing/conflicting evidence, actual city
codec reload, source acknowledgement ordering, replay and retarget rejection,
version/commodity/schema checks, old saves, bounded capacity, continued legacy
stock while a first batch travels, and compatibility with finite-food receipts.

The source fixtures model detached exact reservations; they are **not** native
source saves, physical arrivals or native inventory adapters. This contract
does not qualify generated production sites, regional routing, recovery locker
handoff, independent native primary files, crash cuts or sustained industrial
production. Those need the connected original owners and a combined native
acceptance execution.

The retained [exact-source verification](verification/regional-finite-goods-20261208/README.md)
passed 116 domain tests: 16 finite-goods contract cases, 29 existing CityLife
cases and 71 existing Food/supply/replenishment cases. It includes the city
revision-counter ceiling preflight and unchanged exact-retry behavior.
