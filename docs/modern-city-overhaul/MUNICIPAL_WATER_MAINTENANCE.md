# Physical municipal cistern maintenance

This source closes a specific recovery gap: reconstructing a destroyed cistern
produces an empty cauldron, so repairing the block alone cannot restore water
service. It is not completion acceptance for municipal utilities or the city.

## Production behavior

The existing ordinary city cadence observes the two loaded, original civic
cisterns in an admitted structural-repair group. An empty cauldron or partial
water cauldron can create one bounded `WATER_REFILL` task in the existing
reconstruction queue. A missing block remains a block-repair concern. Lava,
powder snow and unrelated replacement blocks do not become refill targets.
No observation loads a chunk, creates water, refills stock or grants a worker.

The same public supplier, real material barrel, existing engineer and original
civilian transport owner handle a water bucket. Current outstanding refill
demand permits the supplier terminal to buy an actual ordinary water bucket
from the player's held inventory. The provisional intake quote is 13 native
gold; delivery to the civic worksite pays the original supplier 26, with one
additional gold reserved for the actual work. These remain the existing public
account and native wallet, with no new currency or budget owner.

Pickup removes one real bucket into the original unpaid courier custody.
Actual native worker attendance at the original destination locker is needed
to deliver and settle it. A saved location, worker reservation or delivery
receipt alone cannot fill the tank: the original engineer must also reach the
cistern. Native training/tournament protection, public ownership, readiness,
loaded terrain and the current cauldron contents are checked before work.

A successful native refill consumes exactly one ordinary water bucket and
retains one ordinary empty bucket in the worksite barrel. Its freed inventory
slot is included in remainder-capacity preflight. An unsuccessful native write
returns the original water bucket and earns no work payment. Native synchronous
container displacement uses the existing item-recovery behavior rather than
overwriting unrelated contents. The final full cistern state must be observed
before the job receives credit. One bucket fills an empty or partial tank to
level three, matching the ordinary bucket-sized refill behavior.

An externally filled or replaced tank cancels pending work without a refill
credit. Unpaid cargo already held by an engineer remains in its existing job
for physical return; it is not discarded. Full/unloaded storage, unavailable
workers, unavailable routes, insufficient public funds or absent real bucket
stock leave the operation waiting. Normal clocks, transport fares and wages
retain their existing owners.

Completed tasks and explicit work mode survive the existing Society save.
Older repair records without a work mode decode as `RESTORE_BLOCK`. Water jobs
have a strict one-cell desired state and water-bucket cargo validation; a water
bucket is not misread as a cauldron construction item. Current terminal rows
show the outstanding material, actual locker coordinates and custody status.

## Scope and remaining limits

Water capacity remains the pre-existing local cistern abstraction. This change
does not introduce water consumption over time, a pipe network, treatment,
sewage, pumps, external water discovery or an autonomous regional water
supplier. The water bucket is finite real external stock. Empty buckets remain
in the locked public worksite barrel; automatic return of those empty buckets
is not implemented. Finite inventory capacity can therefore stop later intake
and delivery instead of deleting items or manufacturing space.

Native chunk inventories, player wallets and Society persistence still save
separately. An ordinary native save/load case does not certify crash-atomic
cross-domain recovery, and no such claim is made here.

## Focused verification

`NativeSocietyMunicipalWaterMaintenanceGameTests` contains two native cases:

- Real funded intake, unpaid pickup, exact delivery, native save serialization,
  absence of cistern attendance, attended refill, empty-bucket conservation,
  original money conservation, duplicate processing and resumed retail.
- Partial water, full-inventory remainder handling, component-bearing bucket
  rejection, lava protection and cancellation of externally fulfilled work.

These component fixtures explicitly position an existing engineer at endpoints.
They do not prove a naturally traveled commute, natural city generation or a
new-process disk restart. Test results must be read from the exact executing
source before any pass is reported. Original city/native/combined acceptance
and the separate integration owner's gates remain mandatory.
