# Native workshop admission

A loaded, equipped native CityWorld storefront can be explicitly registered as an original CityLife `WORKSHOP`. Registration requires the original `StoreBuildingLot` identity, a complete observed ground-floor doorway and pedestrian connector to an adjacent native road, and three real stations on that same ground floor: a crafting table, a furnace and an anvil. Chipped and damaged anvils are accepted and their exact block identity is retained.

The commands use the same world-owner or dedicated permission-four authority as existing native storefront registration:

```text
/nativestorefront inspect-workshop <chunk_x> <chunk_z>
/nativestorefront register-workshop <chunk_x> <chunk_z>
```

Inspection reads already loaded original blocks. It neither requests chunks nor installs stations. The station search starts at the observed interior standing column, remains within the original 16 by 16 lot and ground-floor height, and examines at most 256 floor columns. Every admitted station must be reachable through roofed, supported standing space with clear headroom. Upper floors, remote workstations, unroofed outdoor tables and inaccessible stations do not qualify.

The existing `inspect` and `register` commands continue to admit `SHOP` properties. Workshop admission is explicit. A lot keeps the same stable `native-storefront/...` identity under both classifications, and the append-only physical registry rejects any attempt to change the classification, doorway or frozen station receipt of an existing property.

## Original ownership and recurring supply

The physical registry records only the provider, lot, entrance, connector, commissioner and workstation evidence. `CityLifeState.registerFacility` creates the original workshop property and business using its existing country allocation, engineer role, cash and stock rules. Replay does not create another business, replenish stock, assign a worker or grant additional money.

For a regional delivery, receiver eligibility additionally permits an original paid `ENGINEER` employed by that exact `WORKSHOP`. Employment, working routine, location, health, original body, absence of competing travel or incident assignments, and bounded walking requirements remain mandatory. The original Food shipment owns the reservation; the receiver continues to use the same native body and the same terminal-to-premises handoff.

Workshop registration is a physical and property admission. Recurring finite goods supply still requires a qualified original producer, the regional route and the original typed intake protocol. An admitted workshop is not itself proof that an invoice, stock transfer or native journey has completed.

## Saved identities and readiness

Shop-only registries retain schema 1, the original entry keys, canonical endpoint content and manifest fingerprint format. Adding a qualified workshop uses schema 2 in the same `huntersgates_native_storefronts` owner. Existing shop rows remain exact. Each workshop row carries one versioned qualifier with the three station positions, block identities and physical hashes. The original infrastructure root and parking manifest retain their identity.

Operational readiness rechecks the frozen stations and current loaded interior access. Losing a station, changing its block identity or blocking access holds readiness while retaining the original property and accounts. Restoring the exact original physical state restores readiness. Furnace `LIT` activity is excluded from physical identity; its inventory, recipe, fuel, output and timer are never read or adopted by workshop admission.

Unknown schemas, unknown qualifier fields, incomplete station sets, changed hashes and attempts to downgrade a workshop checkpoint are preserved as unavailable data. They do not authorize a new property or a replacement classification.

## Verification boundary

`NativeWorkshopTest` exercises the original physical receipt, strict schema, immutable classification, infrastructure view and original CityLife registration with explicit value fixtures. `CityLifeBusinessAccountTest` covers the exact workshop-engineer eligibility and competing work restrictions. These ordinary tests are not evidence of generated native blocks or a completed regional freight journey. Physical observation and process-reopen checks belong to the dedicated native fixture.

The opt-in `runCityWorkshopNative` and `runCityWorkshopNativeReopen` profiles use the existing dedicated storefront source set and original pinned CityWorld provider. Select a unique `-PcityPreviewRun=<label>` and use the normal full pack, city, transport and provider flags. The first process declares a 49-chunk generated scene, installs exactly three real workstations into empty supported ground-floor cells, then calls the actual inspection and registration commands. It checks unchanged blocks and inventories during admission, retained schema-1 shop rows, denied reclassification of an equipped existing shop, furnace activity, missing stations and blocked station approaches. The second process loads the same saved scene and original owners, and verifies exact readiness and registration replay.

The independent reports are `workshop-fresh.json`, `workshop-fresh-stopped.json`, `workshop-reopen.json` and `workshop-reopen-stopped.json` beneath the selected `city-workshop-native` run directory. Source, compiled-class and runtime hashes are captured before the first process; changed inputs or stopped owners block reopening. The ordinary two-shop storefront profile and its existing reports remain separate.
