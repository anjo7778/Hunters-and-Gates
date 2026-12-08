# Phase 4.19 — autonomous food economy

This feature originated on `feature/phase419-food-economy-isolated` and is now
included in the combined Phase 4 / Credits candidate `0.6.0-alpha.4`. The
[integration record](PHASE419_PHASE4_INTEGRATION.md) distinguishes current source
verification from publication and active-pack delivery. Food districts still
require explicit commissioning; this update does not silently build over an
existing city.

The intended player journey is to buy breakfast from an operating convenience
store, use the existing Hunter Association and Gate systems, and return to a city
whose farms, workers, restaurants and deliveries have continued operating. This
branch supplies the food side of that journey and separates ordinary-world
Credits from private System Gold. Existing Association, Gate, combat, awakening
and guild systems retain their owners. The public payment boundary uses the
world's saved currency: Credits in a new Credits world, original Gold in a
preserved legacy world.

## Scope delivered in source

| Phase | Implementation |
| --- | --- |
| 4.19.1 | Separate, hash-pinned food mod fixture; actual registered items, food components, recipe inputs, yields, serving containers and appliances; exact-version and conflict checks. |
| 4.19.2 | Paid farming jobs, finite seed stores, native crop maturity checks, harvest ownership, replanting and bounded simulation. |
| 4.19.3 | Greenhouses, native two-block rice paddies, livestock and fisheries, species-aware collection, breeding inputs, real eggs and aquatic growth. |
| 4.19.4 | Processing jobs, warehouses, bounded inventories, escrow, restocking, paid couriers, pickup and destination arrival. |
| 4.19.5 | Supermarkets, convenience stores, bakeries, butchers and fish markets with server prices and finite live stock. |
| 4.19.6 | Menus, chefs, servers, tables, dining orders, refunds and physical restaurant customers. |
| 4.19.7 | Autonomous civilian and Hunter routines, shifts, wages, buying, dining, eating, native Hunter identity and wallet adoption. |
| 4.19.8 | Six original Hunter meals, timed benefits, inspected monster cuts, collection workers and ingredient sales. |
| 4.19.9 | World-creation food controls and Disabled / Relaxed / Normal / Realistic hunger; Relaxed is the recommended hunger selection. |
| 4.19.10 | Pure simulation tests, real native GameTests, optional-mod profiles and a rendered client fixture with purchase, save and rejoin evidence. Passing evidence is required separately from source completeness. |

The verification section below distinguishes implemented scenarios from observed
test passes. A test existing in source is not a claim that it has passed.

## Food district and businesses

An explicit operator/world-owner command commissions an original district of
nineteen premises. Each has stable business and worker identities. The layout uses
17 × 17-block sites on a 23-block grid, connected by service and pedestrian lanes.
It includes the requested fourteen business types and five production/logistics
premises.

| Premises | Economic and physical function |
| --- | --- |
| Farm | Grain, root vegetables, pumpkins, optional crops and rice paddies. |
| Greenhouse | Protected crops, cocoa, sugar cane, optional crops and rice. |
| Livestock holding | Cattle, chickens and pigs; breeding, eggs, milk and meat supply. |
| Fishery | Fish stocks, kelp and source-water collection into owned containers. |
| Food factory | Batch cooking and ingredient processing. |
| Warehouse | Purchased ingredient storage and redistribution by couriers. |
| Agricultural center | Additional cultivation, workstations and distribution. |
| Supermarket | Groceries, raw ingredients and prepared staple foods. |
| Convenience store | Ready-to-eat food, snacks and quick purchases. |
| Korean restaurant | A sustainable subset of verified native Korean recipes. |
| Japanese restaurant | Verified native rice dishes and sushi/roll recipes. |
| Fast-food restaurant | Burgers, oven fries and other quick meals from supported native recipes. |
| Steakhouse | Cooked meats, sides and inspected monster meals. |
| Café | Coffee brewed from finite greenhouse-grown beans, desserts and supported native drinks. |
| Bakery | Bread, pastries and native baking equipment. |
| Butcher | Meat distribution and inspected monster ingredients. |
| Fish market | Fish and other supported aquatic ingredients. |
| Hunter cafeteria | Affordable staples and the six Hunter meals. |
| Guild cafeteria | Meals for current guild members; membership is checked again on purchase. |

Structures are original procedural builds. The reference maps in the request were
visual direction, not permission to redistribute their assets. Optional cooking
equipment and food items use the installed mods' actual registrations and models.

Construction first checks the entire loaded footprint. It refuses an obstructed
area and does not clear existing builds, containers or trees. Placement proceeds
in bounded steps and records its cursor. A district receives its finite founding
stocks, seed allocation, animals and funds once. Reloading or revisiting it is not
a replenishment mechanism. Normal city generation does not place food districts
automatically in this candidate.

## Stock, production and transportation

`FoodEconomy` is the authoritative ledger. A commodity belongs to exactly one of a
business store, a citizen pantry, a production reservation, a courier shipment or
a dining order. Reserving inputs removes them from available stock immediately.
Completing a job credits the exact declared output and return containers once.
Unfinished work and cargo survive save/reload.

Businesses pay their workers out of their own cash. Purchases transfer money;
deliveries hold payment in escrow until settlement. A store can run out of money,
ingredients, space or employees. A sold-out item stays sold out until supply
actually arrives. Startup balances are finite commissioning grants, not recurring
subsidies. Player transactions use the world's authoritative public wallet.
Native Hunters retain their existing operating balance (the upstream field is
still named `marketGold`), without a second spendable copy. Credits worlds
denominate public accounts in Credits and keep private System Gold separate.
Legacy worlds retain their original Gold payment policy and unit.

While a district is loaded, employees must reach the relevant workstation, native
crops must actually mature, paid couriers must reach their pickup and destination,
and diners must reach the business/table. Courier movement follows connected lanes
through real navigation. A blocked courier retains its cargo; elapsed time does
not teleport the goods into the destination. The current transport implementation
uses walking delivery workers; it does not invent or automatically integrate a
vehicle fleet.

When a site is fully unloaded, processing of already owned ingredients, funded
trade and paid shipments can continue in the bounded ledger without force-loading
chunks. Agriculture, native optional crops and rice, animal breeding/slaughter,
milk/egg collection, fishing, kelp harvesting and water collection require the
actual loaded plants, animals or source water. Those jobs retain their reserved
inputs and wait for their physical sites to load and satisfy the native checks.
The system does not claim that native crops grow or animals reproduce in unloaded
chunks. This boundary preserves autonomous NPC operation without requiring player
farming, cooking or shop interaction, while respecting Minecraft's loaded-world
growth and animal custody.

The last observed physical permission is saved: a destroyed facility remains
suspended after unload and restart. Only an actual loaded repair check clears
that suspension. Partial chunk visibility pauses work instead of probing or
generating unloaded chunks.

Warehouse and ingredient quantities live in the saved ledger. Decorative barrels
and appliances are physical facility requirements; their vanilla inventories are
not a second copy of business-owned stock. Player purchases deliver actual native
item stacks, and selling removes an actual held stack. Component-qualified inputs
must match their canonical commodity exactly: for example, a healing potion cannot
be sold as a water bottle.

Native crop harvesting checks actual loot and plant states. It credits the ledger
without also spawning duplicate dropped items. Farmer's Delight rice has a
separate adapter for its waterlogged lower plant and mature upper panicles. The
founding seed allocation is finite, planting consumes a seed, and harvested plants
are reset using already reserved replacement seeds. Two dedicated greenhouse beds
grow the original coffee crop; beans, canonical water bottles and returned glass
bottles are accounted for through harvesting, brewing and drinking. Oven fries
use real potato smelting/smoking recipes. Known food workers cannot
also run vanilla farmer harvesting against the same plots.

## Optional food mod profile

The separate [`addon/food-test.lock.json`](../addon/food-test.lock.json) pins nine
external artifacts: the six requested food mods and the three Bakery dependencies.
It records exact Modrinth versions, byte sizes, SHA-256 and published SHA-512 values.
[`PHASE419_FOOD_MODS.md`](PHASE419_FOOD_MODS.md) describes the versions, upstream
sources, dependency differences and recipe support.

The native bridge reads the running recipe manager and item registry. It does not
guess item IDs, recipe yields or component-sensitive ingredients. Menus are bounded
and qualified against supported recipe/supply paths. Native cooking includes
crafting, furnaces, Farmer's Delight cooking and supported Farm & Charm machines.
The Korean presser adapter reads its actual native recipe table and requires its
real appliance. Recipes with unsupported mechanics or unreachable inputs are not
advertised as autonomous meals. Those mods retain their normal player-operated
content.

Thus installing a mod with many recipes does not claim autonomous support for all
of them. The acceptance target is a sustainable representative menu for each
requested cuisine, with exact recipe and container accounting. Missing or changed
optional mods suspend affected work and preserve its existing stocks and
reservations. Removing a mod is not permission to fabricate replacement items.

## Restaurants, buying and NPC routines

Right-click a food employee or menu/counter to open the actual shop. `/hgfood menu`
opens the nearest counter when in range. The screen shows native item icons,
prices, current stock and the player's saved public-currency balance. Pages remain usable at
small window sizes; opening a menu does not pause the economy.

The client sends only a short-lived server-issued quote token and a row index.
The server rechecks identity, distance, life state, price, stock, guild membership,
inventory room and staff availability. It charges the selected public wallet
and transfers one real item. A rejected external debit or credit leaves stock,
merchant cash, ingredient custody and transaction sequence unchanged. Replaying
or modifying an old request cannot issue free food.
The current player UI purchases takeout. NPC dining uses table reservations,
preparation, service, eating and return-container accounting.

Workers follow shifts and receive wages. Civilian customers buy food when hungry
and eat from their owned pantry or a completed dining order. Hungry workers may
take a meal break rather than doing two incompatible jobs simultaneously. Hunters
already provided by Hunter Society retain their identity, affiliation, life
status, assignments, injury state and public funds; the food system enrolls eligible native
Hunters instead of spawning duplicate Hunter profiles. It does not commandeer a
Hunter already fighting, injured or assigned to another activity.

Native Society absence is supported: the food ledger, autonomous district, player
shopping, ingredient sales and smartphone public balance remain available.
Guild membership and Society service records still require their original mod.
The optional-mod tests exercise an actual paid food purchase without Society.

## Hunter food and monster ingredients

| Meal | Benefit | Duration |
| --- | --- | --- |
| Hunter's breakfast | Epic Fight player stamina recovery; native Hunter fatigue recovery. | 3 minutes |
| High-protein meal | Native physical-fatigue recovery. | 2 minutes |
| Mana-infused meal | Gradual recovery of an existing native mana capability, bounded by its native maximum. | 3 minutes |
| Dungeon ration | Half hunger consumption. | 5 minutes |
| Monster steak | Gradual health regeneration. | 2 minutes |
| Pre-raid feast | Stamina/mana recovery and hunger resistance. | 5 minutes |

Eating refreshes the existing category timer. It never stacks regeneration rates,
creates an awakening, replaces a native resource system or increases a maximum.
Benefits and NPC ration timers persist. Tooltips state the effect and duration.

Only entities in `huntersgates:edible_monsters` can yield an inspected monster cut;
the initial tag includes hoglins and ravagers and is datapack-extensible. A player
or Hunter kill and the world loot rule are required. A collector must physically
reach the real dropped ingredient, take custody once, carry it to an eligible
business, and sell it to a paid employee. The business must have both demand and
funds. `/hgfood sell` sells one eligible item from the player's hand at a staffed
counter. This supplies a food market for collection teams without declaring every
monster drop edible.

## Hunger configuration

The existing Hunters & Gates world-creation tab gains a food enable switch and
four hunger choices. The food feature starts disabled until explicitly enabled;
the selected hunger default is Relaxed. The draft is handed only to the exact
world path and owner that created it, so another world cannot accidentally consume
the setting.

| Setting | Player behavior |
| --- | --- |
| Disabled | Keeps the food meter full; eating remains available for optional meal benefits. |
| Relaxed | New exhaustion is multiplied by 0.25. |
| Normal | Native Minecraft exhaustion is unchanged. |
| Realistic | Exhaustion is multiplied by 1.5, with a small periodic meal demand in addition to physical activity. |

The hook scales each new exhaustion event once; it does not repeatedly rescale an
accumulated food meter. Dungeon-ration resistance applies after the selected mode.
Creative and spectator behavior is preserved. Existing worlds require an explicit
operator command to enable food or choose a mode.

## Commands and development profiles

| Command | Purpose |
| --- | --- |
| `/hgfood` | Read status, settings, business count, deliveries and meals. |
| `/hgfood enable` / `/hgfood disable` | Operator/world-owner feature control. |
| `/hgfood district <name>` | Commission one district in the clear loaded area starting eight blocks east/south of the caller. |
| `/hgfood hunger disabled\|relaxed\|normal\|realistic` | Operator/world-owner hunger setting. |
| `/hgfood menu` | Open the nearest food counter while in range. |
| `/hgfood sell` | Sell one valid held ingredient to a staffed nearby business. |

Use a new disposable development world with sufficient clear space. Commissioning
is bounded to six districts, 128 businesses, 4,096 citizen records, 512 active
shipments and 512 dining orders. It never changes the managed pack definition.

```bash
python tools/fetch_addon_dependencies.py --full-pack
python tools/prepare_food_test.py
python tools/prepare_currency_test.py
cd addon
./gradlew --no-daemon -PfullPackRuntime=true -PfoodRuntime=true -PfoodTestsOnly=true build
./gradlew --no-daemon -PfullPackRuntime=true -PfoodRuntime=true -PfoodTestsOnly=true runGameTestServer
./gradlew --no-daemon -PfullPackRuntime=true -PfoodRuntime=true runFoodClientSmoke
```

`foodRuntime` is false unless explicitly supplied. The extra dependencies are
downloaded only into ignored `addon/.food-test-libs`; upstream JARs and assets are
not committed or bundled into the first-party addon. Run the client through a real
desktop display or software OpenGL/Xvfb on a headless runner.

## Persistence and failure handling

`huntersgates_food_economy` saves settings, identities, balances, inventories,
reservations, orders, cargo, shifts, meal timers, district progress, planted crop
ownership and suspended facilities. The ledger uses bounded, strictly decoded
UTF-8 bytes inside NBT, avoiding the 65,535-byte NBT string limit; valid short
legacy string saves migrate on their next normal save. UUIDs remain stable. A previously materialized
worker who dies is marked unavailable rather than silently respawned for free.

Malformed data, unsupported schemas, invalid lists or changed district geometry
quarantine the food feature. The original NBT is retained verbatim; the server does
not reset its economy or issue another founding grant. Development layout changes
therefore require a fresh test world or an explicit future migration.

## Verification and acceptance

The reusable food-economy workflow runs three native profiles: the
managed runtime plus all food mods, food with optional Hunter Society absent, and
the managed runtime without the food mods. It also renders a separate client
world. It has read-only repository permissions and is a required dependency
of the separate publication job.

Native coverage is discovered from the current `Food*GameTests.java` sources.
`tools/verify_food_results.py` requires each expected test exactly once with no
failure or skip. It binds evidence to the source commit and food lock. Client
verification requires the current seven screenshots, matching image hashes, all
required journey checks, a real Credits debit with unchanged System Gold, a native purchased item and an actual
disconnect/rejoin of the saved district. Fixtures disclose finite test grants.

Automated rendered interaction is evidence of the implemented client journey. It
does not claim physical keyboard/mouse input by a human or human visual approval.
The generated captures are available for that review.

Implementation verification results and remaining acceptance limits are recorded
in [`PHASE419_FOOD_VERIFICATION.md`](PHASE419_FOOD_VERIFICATION.md).

The optional Lightman's Currency profile has its own native and rendered workflow.
It checks the exact pinned bank implementation, its absence, and the actual saved
backend across rejoin. See [`PHASE419_CURRENCY.md`](PHASE419_CURRENCY.md).

## Integration and delivery

Integration is authorized and underway in the alpha.4 candidate. Its source and
pack templates include the current Phase 4 baseline, preserved legacy money and
reviewed food/currency dependencies. Publication and actual Test Studio activation
follow the combined-runtime and installed-pack gates described in
[the integration record](PHASE419_PHASE4_INTEGRATION.md). Automatic food-district
placement in normal city generation remains outside this candidate.

### Regional recovery leather: isolated source/receiver staging contract

Review source `74a44b6b9e34d2aeb55bd2029a33a6144c2caa9e` (food handoff #301, reconciled after the source-side quote and admission update), coordinated with the separate
recovery #315 head `afa7b9a7d60d7101d3e2b1ed01824bb0745f8d74`.
The existing FoodEconomy herd harvest already produces real finite leather
in the food ledger. A trusted explicit regional leather reservation may
use the original warehouse/agricultural-center stock, paid driver,
shipment ID, quote, default-deny pickup/arrival gates and durable source
acknowledgement. The existing read-only offer, original driver predicate,
prior-completion barrier, and independently observed live/saved treasury
and recipient admission are reused. Destination IDs and commodity/quantity are paired: only
one-to-three leather for a government /0 facility; ordinary food requests
remain retail-only. The CityLife recipient reuses the existing business
stock, finite supplier binding and exact latest receipt, with a capacity
of three leather, no commissioning stock, no legacy replenishment and
no new purse. The original country treasury pays the exact invoice, keeping
100 gold in reserve. The source is paid only after an independently observed
saved receiver receipt; previous or mismatched receipts cannot pay again.

This is an isolated domain staging increment, not a native delivery or
materialization. No new parallel shipment registry or livestock herd.
No native runtime scheduler calls the new reservation, and the existing
native settlement adapter explicitly blocks leather until the recovery
stack, exact regional template/coordinates, demand authority, route evidence
and native locker release protocol are reconciled and qualified. A durable
city stock receipt is not a native barrel receipt. Never copy the staged
quantity into a barrel or enable live exports without a verified transfer
and restart/recovery boundary. The three-item staging cap intentionally
holds further deliveries until a future qualified release exists.

Added a domain test for finite warehouse source custody, exact target and
funds, default-deny arrival, saved checkpoints in order, country-treasury
payment, source credit once, native-unrelated legacy restock denial, codec
roundtrips and replay. Test uses declared warehouse stock and declared
arrival gates, not actual elapsed livestock production or physical freight.
Native mapping, positive live delivery, cross-save restart and actual test
execution remain pending. No main merge, predecessor branch, recovery
branch, active pack, Test Studio, existing save or runtime activation.

### Native regional leather release: isolated ordered endpoint

Stacked on #316 `e27205f3df66dc0bf09b08e734f71b9435f9e01a`. The one existing staged CityLife receipt now
owns a native locker intent and retains the exact previous completed
receipt. A new order is held until the previous staging stock has been
cleared and both independent city checkpoints agree. A staged receipt is
exactly one shipment, not an accumulated series of partially released
receipts. No new money, source stock or shipment owner.

The unregistered native endpoint checks the exact frozen regional
manufacturing policy, facility identity and commissioned native public
barrel. Those policies do not exist on this food branch: it cannot activate
before recovery #315 and its infrastructure/CityLife codec are reconciled.
The original workshop chunk save/readback owner is reused for one locker.
An original empty receipt marker is enrolled only against an identical
existing saved barrel. An independently saved intent is required before
insertion. The native pending marker is saved before the single receiving
slot setter; only an exact native applied receipt and independent saved
readback can clear the staged city stock. A pending marker after interruption
is deliberately blocked rather than retried, even if manual recovery is
needed. A destroyed/replaced original locker, unreadable or conflicting
receipt, rollback, or unknown metadata cannot be treated as no delivery.
An exact marker persists even when the delivered leather is later consumed.
No raw region-file writer, background schedule, forced chunk, automatic
activation or assertion of power-loss atomicity. Native food delivery
settlement still blocks leather; exact shared source mapping, authenticated
route evidence and coordinated runtime integration are required before use.
The endpoint must be qualified for protected native locker access, reentrant
callbacks, actual chunk save/reopen and bounded save cost before registration.
The existing domain regression is extended with staged intent, saved barrier,
foreign/missing marker denial, actual-receipt save, one-time finalization and
no new order until final save. It declares native observations; it does not
prove actual Minecraft chunk persistence. Compilation and test execution
remain pending. Main, predecessor branches, active pack and existing saves
unchanged.

### Initial regional locker identity checkpoint retry

A failed first identity checkpoint can leave the original unapplied marker in
the live barrel while its saved snapshot is still unmarked. The isolated
endpoint now retries that same identity only when neither live nor saved city
state has a release intent. Removing only that exact marker must reproduce the
complete independently saved original barrel NBT, including inventory,
coordinates and unrelated metadata. A saved marker, changed original snapshot,
malformed marker, applied receipt or pending insertion marker still blocks this
initial enrollment path. The existing native checkpoint and independent readback
must succeed before enrollment is reported verified.

Five focused NBT controls cover unchanged retries, preserved persistent data,
modified inventory/coordinates/metadata, invalid live markers and conflicting
saved markers. These component controls do not simulate a chunk write or prove
crash recovery. The endpoint remains unregistered, and actual native save/reopen,
callback interruption and the combined recovery integration remain required.
