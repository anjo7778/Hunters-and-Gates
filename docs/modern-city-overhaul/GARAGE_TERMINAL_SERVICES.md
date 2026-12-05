# Garage terminal repairs and retained rentals

Development continuation of training-controls checkpoint
`5eef69cf5057cd2ab338707fdddf3fe043d63be6`.

## Quoted aircraft repair

The Garage section previously exposed an unpriced aircraft Repair action and
called the unquoted repair entry point. It now obtains the fee from
`PrivateAircraftService.repairQuote`, displays that exact amount, identifies
the registered personal or guild account that pays, and submits the amount to
the original `repairQuoted` transaction. The selected terminal must be the
aircraft's registered air facility. Missing, malformed, stale and out-of-range
quotes cannot charge an account. Healthy or unavailable aircraft have no
Repair action.

The original aircraft owner decides eligibility from native health and stored
registration state. The terminal does not substitute the registration's rounded condition
for that decision or recalculate the price. Its condition display also uses
the original aircraft status query. A damaged native aircraft whose separate
registration says 100 percent can therefore still display the actual fee.
Payment, treasury authorization, transport revenue, native health restoration
and preservation of fuel, components and cargo remain original transactions.

The road `vehicle_repair` dispatcher now accepts only the original road-vehicle
catalogue. Otherwise a forged road repair request could reach the road owner
for an aircraft and pay for a ledger-condition update without repairing its
native health. Road repairs themselves retain the existing owner and pricing;
this continuation does not add a second aircraft or road repair calculation.

Aircraft Store visibility uses `PrivateAircraftService.canStore`. That query
requires the actual managed native body, valid current registration and site,
empty seats, proximity and the original stopped-on-ground checks. A bodyless
saved registration no longer advertises Store. Authorized storage at another
compatible air facility remains possible because the terminal does not impose
an additional old-garage equality requirement on that owner query.

## Returning an expired vehicle rental

The original vehicle owner allows management through the rental's paid society
day, inclusive. After that day, `mayManage` is false, but `returnRental` still
allows the retained renter to return an empty, stored, idle registration at
its original garage. Filtering the whole terminal fleet through `mayManage`
hid that valid return path while the outstanding record also blocked another
rental.

An expired renter now sees a restricted rental row with the original deadline,
expiry status, storage address and empty-cargo reminder. It offers Return only
when the vehicle is stored, has no trip, belongs to that renter, and the player
is within the original entrance range of the ready registered garage. It does
not restore collection, storage, keys, repair or driving authority. Requests
also bind the selected terminal to the registered garage before delegating to
the original return owner. Cargo and unreadable native data retain that owner's
preservation guards.

The terminal hides new rental offers while any original registration still
names the player as renter. Successful return removes the original record and
the normal catalogue becomes available again. No return refund or additional
fee is introduced. New rentals also require the original Automobility runtime;
an existing empty stored rental can still be returned when that optional engine
is absent, as supported by the original saved-record owner.

Roadside recovery queries and requests also require Automobility before the
terminal calls that native service. Without this guard, simply reading Garage
could link the absent automobile entity class. Saved rental returns remain
available without loading the recovery service.

## Verification scope

Five pure row tests cover exact quote values and payer text, quote boundaries,
the inclusive expiry day, caller-supplied return eligibility and bounded Unicode
text. They do not establish native repair or rental transactions.

Four native aircraft cases exercise the actual terminal handler and request
and reply codecs. They cover a later-page quote, real personal and guild fee
settlement, native health repair, unchanged remaining parts and cargo, stale
and malformed quotes, replay rejection, the forged road-repair verb, wrong
facilities, other actors, healthy or unreadable records and bodyless storage.
The damaged stored aircraft is an explicit fixture built with the real native
entity/component serializers. This input does not claim a physical flight,
collection, storage event or process rejoin.

Three native rental cases exercise actual displayed purchase, return and
subsequent purchase actions; restricted expired controls; foreign, wrong-site
and remote rejection; a recorded active trip; and cargo or malformed-data
preservation. Expiry uses an explicit isolated native saved-data checkpoint at
society day one and a retained registration paid through day zero. The fixture
never advances game time, day time or the simulation clock. It restores the
original saved-data object and cycle during teardown. This verifies admission
from a valid saved state, not natural elapsed-day progression or a new-process
reload. Recorded-trip and cargo inputs likewise do not establish driving or
physical cargo loading.

Separate optional-engine runs execute unavailable-aircraft rejection and
retained-rental return with `transportRuntime=false`, including refusal of a
forged recovery request without loading the absent engine. The original private-plane
lifecycle case remains a separate regression for native bodies, fuel, cargo,
damage, keys, hangar storage and checkpoint serialization.

Run from `addon` with the existing pinned dependencies:

```bash
./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel \
  test --tests com.huntersandgates.city.ui.CityVehicleTerminalRowsTest

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel -PgameTestFilter=aircraftTerminal \
  runGameTestServer

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel -PgameTestFilter=vehicleRentalTerminal \
  runGameTestServer

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=false \
  --max-workers=2 --no-parallel \
  -PgameTestFilter=aircraftTerminalLaterPageRepairPaysExactNativeFeeAndPreservesStoredParts \
  runGameTestServer

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=false \
  --max-workers=2 --no-parallel \
  -PgameTestFilter=vehicleRentalTerminalExpiredStoredHireReturnsAndCanRentAgain \
  runGameTestServer

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel \
  -PgameTestFilter=privatePlaneKeepsNativeFuelCargoDamageKeysAndOneBodyAcrossHangarAndCheckpoint \
  runGameTestServer
```

Preserve each original native report before another invocation. These are
server component controls, not rendered terminal clicks, actual packet
delivery, naturally commissioned facilities or combined-city acceptance.
No owner service, gameplay clock, native physics, original test budget, saved
schema or production world is changed. Draft review does not authorize a main
merge, production release or managed-world activation before combined
acceptance; earlier failed evidence remains separate and unchanged.
