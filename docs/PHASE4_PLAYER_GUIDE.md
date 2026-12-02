# Phase 4: cities, travel and civilian services

This guide describes the `0.6.0-alpha.1` implementation. Publication and active
pack status are recorded separately in [the acceptance ledger](PHASE4_ACCEPTANCE.md)
and the root manifest/lock. The guide alone does not activate a release.

## Start a modern world

The managed Phase 4 pack requires **Minecraft Test Studio 0.5.2 or newer**.
After its accepted definition is active, close Minecraft, select **Hunters &
Gates → Get latest build**, check the displayed pack/powers version, and launch
the `MTS-Hunters-and-Gates` instance. [Release and recovery instructions](RELEASING.md)
explain updates and rollback.

On Minecraft's new-world screen, open **Hunters & Gates Settings → Countries**.
Choose country count, country size and regional sites, set **Physical cities:
On**, and press **Use for this world** before creating it. Physical cities
default to Off. The selection belongs to that new world; installing the pack
does not rebuild an existing save or add cities to a world created with the
option off. Reopened worlds retain their recorded generation policy.

Cities, roads, furnished facilities, stations, depots and available services
are planned automatically and built as their areas are explored. A terminal may
show **construction pending exploration** until its real facility is ready.
Ports, ferry links and offshore estates depend on suitable surveyed geography;
an inland world is not guaranteed a ferry or island estate. Cold generation can
pause while the native terrain and construction work completes. Exact measured
settings and costs are in [the runtime record](PHASE4_RUNTIME_COST_EVIDENCE.md).

## Use a generated terminal

Right-click the facility's lectern counter. Each terminal belongs to that actual
building and uses your existing native gold account. The seven sections are:

| Section | Main use |
|---|---|
| Overview | Facility information and applicable native institution counters |
| Travel | Destinations, transport choice, tickets, boarding and cancellation |
| Property | Available purchase/rental, ownership and guest permissions |
| Training | Installed equipment, supported grades, practice and emergency stop |
| Garage | Personal/guild vehicles, purchase, collection, storage, keys, repairs and recovery |
| Services | Applicable shops, medical treatment, deliveries and owner settings |
| Directory | Nearby planned addresses, construction status and road directions |

Use **Previous**, **Next** and **Refresh** to inspect the real available offers.
The server checks the current price, permissions, building readiness and
account at purchase. An unavailable offer is not charged as a successful trip.

## Take public transport

At an appropriate stop, open **Travel**, choose **Bus**, **Taxi**, **Rail**,
**Metro**, **Ferry** or **Flight**, and select the desired destination. The
displayed offer uses that mode; **All services** can include transfers. Purchase
the quoted ticket with native gold and follow the terminal's boarding guidance.
Road services use actual native seats; trains, boats and scheduled aircraft use
their working native vehicles and open doors. A ticket does not teleport you to
another city.

Train and ferry services follow their native timetables. A shared single-track
component admits one active vehicle at a time, so a train may finish another
scheduled circuit before your service can depart. Wait at the matching public
platform; the ticket does not create an immediate departure. The measured
[native rotation control](PHASE4_NATIVE_TRAIN_ROTATION.md) documents this
capacity limit separately from the complete rendered journey acceptance.

Tickets retain their paid amount, itinerary, vehicle eligibility and arrival
state across saving and reopening. **Cancel ticket** follows the implemented
unused-fare rules. Route closures, national access policy and unavailable stops
can prevent a quote or interrupt a trip. Road directions use the same saved
network and active closures. Ordinary international travel is enabled unless
the world owner or national policy changes its availability.

**Private charter** reserves an available scheduled native aircraft exclusively
for that journey. It uses its existing airport gates and route. It is distinct
from purchasing and piloting a private aircraft.

## Own and operate vehicles

Road dealerships offer the original city car, taxi, bus, ambulance, delivery
van and freight truck. The **Garage** section also exposes applicable used
vehicles, rental and guild purchases. Choose the personal or authorized guild
account, review the price and collection address, and buy the actual offer.
**Collect vehicle** restores its registered native body. **Store vehicle**,
keys, repair and recovery retain its existing identity, parts and cargo.
Keep the collection space clear and use the matching authorized facility.

At a suitable airport or owned/authorized hangar or helipad, **Garage** offers
the private utility plane and helicopter. The aircraft purchase installs the
native engine, sixteen coal, seats and chest. Collection, flying, fuel and
inventory use Simple Planes' native behavior and key bindings. Land and stop
at an appropriate authorized facility before storage. A private island estate
can provide its own permitted helicopter apron when admitted by the site plan.

## Property, institutions and training

Use **Property** at a completed listing to buy or rent the actual furnished
space. The saved deed or lease controls entry, alterations and guest access;
a copied or revoked keycard does not replace that authority. Penthouse ownership
covers the furnished upper residence, while its lower public lobby and access
remain shared. An offshore estate's ferry counter and public pier remain usable
after purchase. The native record preserves belongings and permissions on reload.

Applicable institution counters open their existing Society services, including
academies, guild/Association offices, specialists, auctions, banking, insurance
and news. Shops have finite stock. Hospitals and clinics offer paid bounded
treatment with the shared recovery limits.

Training uses the building's actual containment grade and installed equipment.
Choose a supported practice or discovered-enemy replay in **Training**; owners
can purchase eligible installations and containment upgrades there. **Stop
session** ends the exercise and cleans its temporary targets/effects. Simulations
do not award real gate loot or unlimited healing. Native learned abilities,
mana and power restrictions remain authoritative.

## Civilian life, emergencies and deliveries

Residents have their own persistent households, jobs, wages, needs and travel.
Nearby travelers keep their actual bodies while walking and boarding. Distant
records use bounded shared simulation; the world does not run while closed.
Existing employees respond to eligible native gate breaks, observed public
fires and qualifying real vehicle crashes. Response and reconstruction preserve
protected possessions and use finite accounts. Roads can close and reopen
according to the incident that owns the closure.

For a supported delivery, hold the exact item stack and choose **Send held
item** in **Services**. It enters saved escrow for that paid freight trip and is
collected at the matching destination after arrival. Custom data and wear stay
with the item; a completed claim cannot be repeated after reopening.

The separate [civilian service contract](PHASE4_CIVILIAN_SERVICES.md),
[gate ecology audit](PHASE4_GATE_ECOLOGY_NATIVE_AUDIT.md) and
[transport audit](PHASE4_TRANSPORT_NATIVE_AUDIT.md) describe the tested boundaries.
Phase 5 tournaments retain their own arena-registration requirements; Phase 4's
automatic ordinary services do not imply automatic tournament arenas.
