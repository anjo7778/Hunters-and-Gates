# Global Automotive & Traffic — implementation candidate

The candidate implements an optional Immersive Vehicles/MTS road backend, explicit country road policy, original-item registration, and finite acquisition and fleet reuse through the existing transport and economy owners. It does not activate these packs in the managed installation. The active manifest, active lock, published addon, `main` release selection and Minecraft Test Studio activation remain separate from this candidate.

**Verified implementation source:** `4d491f8d10241e5ae74594ee1c206b5054b02a56`. This source includes the selected original models, capability profile v3 with a 1,250-basis-point grade limit, and the graded public-bus round trip. This source also isolates native construction behind runtime admission so the common phone/dealership path remains loadable without MTS.

**Verification status:** the candidate passed its automated acceptance gates at that exact source: compilation and addon packaging, **978/978 JVM regressions**, **22/22 dependency/tooling regressions**, **20/20 full-cohort native cases**, **20/20 isolated-core native cases**, **7/7 absent-MTS/legacy cases**, and **2/2 focused MTR cases**. Every required case executed with zero failures or skips. The [evidence manifest](evidence/global-automotive/native-4d491f8/manifest.json), [exact case sets](evidence/global-automotive/native-4d491f8/expected-cases.json), and [three-profile qualification](evidence/global-automotive/native-4d491f8/qualification.json) record the tested scope. Rendered/full deployment acceptance and activation remain separate, as described below.

## Runtime and model scope

The target is Minecraft **1.21.1**, NeoForge **21.1.259**, and the exact **Immersive Vehicles 24.0.0** engine. The candidate catalog contains eleven external artifacts, including the engine and required content/parts packs. All eleven have recorded size and SHA-256 pins. These development dependencies are neither committed as binaries nor bundled into the addon. The catalog remains marked as an unqualified, disabled activation candidate. See the [candidate catalog](../profiles/global-automotive/catalog.json), [all pins](../profiles/global-automotive/all-smoke-pins.json), [core pins](../profiles/global-automotive/core-smoke-pins.json), and [inspected exact native API](evidence/global-automotive/exact-mts-24.0.0/public-api.json).

| Binding | Exact bytes |
| --- | --- |
| MTS 24.0.0 engine | 6,131,756 bytes; SHA-256 `1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251` |
| Blue Seoul Vehicles 6.0 | 33,787,815 bytes; SHA-256 `192438243672c060bdbfa9db173766bf409f46ce7c28c4881c71a0dfc97923c0` |
| Trin Civil Pack 4.5.0 | 60,476,429 bytes; SHA-256 `3b846c25f691c41ebd47dbfbf961f0b5fbe0d0680b26e9ef44272f48ca1b2898` |
| Trin Parts Pack 2.29.0 | 9,989,131 bytes; SHA-256 `adfd5f9a822b1068bd8114aef8f9fc34cfd712fa4559e465f9d7f344fd8c0565` |

Native registry discovery enumerates the actual `PackParser` pack/model/variant tuples. A discovered vehicle, a static JSON definition, or a successful server startup does not establish driving, loadout, passenger, cargo, rendering or route qualification. The generic backend can resolve native road identities, while the candidate registration and regional-selection allowlist is limited to these three exact original-item identities:

| Native pack / system / variant | Display name | Declared road roles | Passenger seats, excluding controller | Width reservation | Grade admission |
| --- | --- | --- | ---: | ---: | --- |
| `blue_seoul_vehicles` / `kia_ray` / `_white` | Kia Ray | Private car, taxi | 3 | 3.0 blocks | Up to 1,250 basis points (1:8); steps at most 0.5 block |
| `blue_seoul_vehicles` / `hyundai_new_county` / empty variant | Hyundai New County | Bus | 19 | 3.5 blocks | Up to 1,250 basis points (1:8); steps at most 0.5 block |
| `iv_tcp_v3_civil` / `trin_econobox_van_paneled_root` / `_purewhite_g` | Trin Econobox Panel Van | Private car, delivery van | 1 | 3.0 blocks | Up to 1,250 basis points (1:8); steps at most 0.5 block |

Logical model IDs are stable `huntersgates_mts:<sha256>` bindings to the complete tuple. Each entry records its actual source packs: Ray and New County require Blue Seoul; the Econobox requires both `iv_tcp_v3_civil` and its declared parts dependency `iv_tpp`. Runtime eligibility checks the engine and that entry's actual native-parser-selected source files against their exact size and SHA-256 pins. Missing selected sources or bytes that differ from those pins fail eligibility. Factory parts resolve to real native tuples, preserving variants such as Trin's wheel `wheel_classic_4d14` / `_0_steel` and seat `trin_seat_1` / `_gray`; concatenated factory registry names are not treated as different system names. The capability profile records the selected tuples and source digests. See [RoadVehicleCatalog](../addon/src/main/java/com/huntersandgates/transport/vehicle/RoadVehicleCatalog.java) and [MtsVehicleItems](../addon/src/main/java/com/huntersandgates/transport/vehicle/MtsVehicleItems.java).

The corrected source passed the native handling, braking, loadout, passenger and production-corner cases for all three exact originals in both `all` and isolated `core`. The Econobox's explicitly supplied crate also passed native cargo preservation and resale refusal. All three passed both traffic-side corner cases and 1:8 ascent/descent. Other variants, incomplete chassis, different autonomous loadouts, grades above 1,250 basis points and steps above half a block are not admitted by these entries. Width checks use the actual native `BLOCK` collision geometry used by production road clearance; broader interaction/attack areas remain separate diagnostics. See the [qualification record](evidence/global-automotive/native-4d491f8/qualification.json), [all-cohort handling report](evidence/global-automotive/native-4d491f8/all/mts-native-fleet-handling.json), and [exact collision contract](evidence/global-automotive/exact-mts-24.0.0/collision-box-contract.json).

The all-pack catalog's `unqualified_candidate` status and disabled activation remain appropriate for the complete pack collection. Current qualification belongs in a separate exact-original evidence manifest, identified by the full tuple, reviewed loadout, profile, source pins, traffic-side/grade envelope and actual case reports. Historical review queues and discovery exports are preserved as observations from their recorded source; they must not be used to relabel these three originals as having no native evidence, or to grant approval to every variant sharing a definition path.

Autonomous eligibility checks actual installed parts, controller/passenger seats, compatible native fuel, strictly positive finite native fuel consumption and the reviewed loadout. Ray and Econobox have four original default wheels each, one original engine and their original seats. Their bare original items supply 2,000 and 3,000 native fuel units respectively; New County supplies 7,500. Packed originals retain their saved quantities. A valid original with another native part arrangement may remain in manual custody without becoming eligible for autonomous service. No selection routine fills missing wheels, seats, engines, crates or fuel.

The Econobox cargo case uses one explicitly supplied **Metal Trin Crate**, tuple `["iv_tpp","trin_crate1",""]`, installed through the native API in slot **19**. Its `inventoryUnits=3` provides **27 native inventory slots**. The mount accepts `interactable_crate`, minimum 0 and maximum 3, and has no default part. An empty mount supplies zero cargo capacity; an installed empty crate remains part of the original, and its real contents stay in native custody. The crate comes from the same pinned Trin Parts dependency. The Ray has no declared cargo mount.

### Why the original Grandeur and Starex candidates were replaced

The pinned Lambda and Theta II engines each declare `fuelConsumption=2` and `superchargerFuelConsumption=-3`. MTS 24.0.0 adds these values, and its tank drain subtracts the resulting signed amount. At a total of **-1**, running those stock engines increases fuel. Actual retained native corner snapshots corroborate the defect: Grandeur rose from 3,500 to 3,603.5886808005407 units and Starex from 3,500 to 3,603.7751805045687; the New County's positive-total F engine instead fell from 7,500 to 7,413.335802271702. The [exact stock-engine fuel evidence](evidence/global-automotive/exact-mts-24.0.0/stock-engine-fuel-contract.json) records the pinned bytecode, packaged definitions, original snapshot hashes and observed quantities.

The candidate therefore replaces those shortlist entries with genuine factory originals: Ray's Kappa total is **+1.0** and the Econobox I4 total is **+0.4**; New County's F total is approximately **+0.3**. Autonomous preflight rejects non-normal engines, non-finite or nonpositive totals, and unreviewed fuel-coefficient modifiers. Publisher definitions, native fuel arithmetic and supplied parts are not rewritten to manufacture a passing result. Existing registrations keep their original bindings and payloads; changing the shortlist does not convert a stored Grandeur into a Ray or a Starex into a Trin van.

## Existing authority and native custody

`TransportState` continues to own registrations, owners, keys, rentals, tickets, vehicle reservations and trip progress. The society/city economy continues to own funds. No separate stock, fare, ownership or fuel ledger was added. `RoadVehicleBackends` dispatches a registration to its original provider and validates its immutable model binding before restore. Existing Automobility model IDs and registrations retain their original meaning. Saved native payloads are not converted between providers; unavailable providers or changed identities preserve the original record and refuse the operation. See [model bindings](../addon/src/main/java/com/huntersandgates/transport/vehicle/RoadModelBinding.java), [provider routing](../addon/src/main/java/com/huntersandgates/transport/vehicle/RoadVehicleBackends.java), and [transport persistence](../addon/src/main/java/com/huntersandgates/transport/service/TransportCodec.java).

Native construction is resolved only after the original-item runtime gate admits it. With MTS absent, the native original path refuses acquisition and the existing phone/dealership paths continue to work; the [seven-case absence run](evidence/global-automotive/native-4d491f8/none/gametest-results.xml) exercises that boundary.

The native backend stages unpublished bodies, publishes through the actual MTS lifecycle, and removes partial construction after failure. Capture and restore preserve the original installed parts, native inventories and fuel. Occupants are resolved through real native seats; independent passenger entities are excluded from stored body custody. Driving uses native throttle, steering and braking inputs. It does not move a driving vehicle by overwriting its position. Medical and hunter boarding use the provider seat interface; the MTR bridge retains its existing direct seat contract. The automotive seat, custody and driving cases passed in both native cohorts; focused existing-MTR status is recorded separately below. See [MtsRoadBackend](../addon/src/main/java/com/huntersandgates/transport/vehicle/MtsRoadBackend.java), [VehicleSeats](../addon/src/main/java/com/huntersandgates/transport/vehicle/VehicleSeats.java), and [RoadTrafficServer](../addon/src/main/java/com/huntersandgates/transport/vehicle/RoadTrafficServer.java).

Public autonomous passengers, including NPCs, use actual passenger seats and leave the controller vacant. A separate `boardDriver` operation admits the actor who holds the authoritative reserved private `CAR` ticket; the server checks that actor, registration, body and reservation before using it. Ordinary passenger boarding cannot silently change into driver authority. Manual drivers can use real controller seats under the existing ownership/rental/key checks. This distinction matters for the Econobox: it has one passenger seat, and cannot satisfy a two-passenger request by borrowing its controller.

Native ground status comes from actual non-spare, non-fake ground-device contact through `isActuallyOnGround`. The misleading `isAnythingOnGround()` method in the pinned engine has inverted behavior and is not used as proof that a vehicle has landed. MTS garage storage additionally requires actual ground contact, native horizontal speed at most 0.02, horizontal wrapper motion squared at most 0.0004, no occupants, and the existing owner/renter, garage and proximity checks. A moving or airborne native original cannot be stored to bypass its physical approach. This additional stationary gate applies to MTS; existing legacy storage rules are preserved.

A native ticket retains its original registration UUID when its body is dematerialized. Offscreen simulation cannot substitute another original or credit abstract native driving progress. Shared native bus tickets reserve capacity even while their bodies are absent; restored tickets must agree on route, departure and elapsed progress. A resumed bus waits for its retained passenger group to rejoin. On arrival, the same public original is stored at the reached destination with its captured payload, instead of being deleted or replaced by a new chassis. Natural chunk unload keeps the saved native entity authoritative.

Empty MTS custody is never a factory entitlement. Collection and dispatch refuse an MTS registration with no original payload. The legacy condition-repair transaction is unavailable for MTS, including a destroyed native wreck, so paying a small repair fee cannot manufacture a replacement body, default parts or fuel. Native repair/customization needs its own reviewed custody operation before that route can be exposed. Existing legacy repair behavior is retained.

## Country traffic side and supply policy

Open **Countries → Names & laws** to edit **Traffic side**, **Vehicle supply region** and **Vehicle imports**, then select **Apply road policy**. The separate road edit uses the existing country-management authorization and an expected revision. General country name/law edits preserve the road policy. A road-policy change is rejected while an active road trip uses the country; unresolved active route data also prevents an unsafe change. The edit never changes a moving vehicle's lane. See [country model](../addon/src/main/java/com/huntersandgates/country/CountryModel.java), [authenticated server action](../addon/src/main/java/com/huntersandgates/country/CountryServer.java), and [country editor](../addon/src/main/java/com/huntersandgates/client/settings/CountryScreen.java).

| Setting | Values and migration |
| --- | --- |
| Traffic side | `UNSPECIFIED`, `LEFT`, `RIGHT`; old countries with no entire road-policy extension migrate to `UNSPECIFIED` |
| Supply region | `GLOBAL`, `NORTH_AMERICA`, `EUROPE`, `EAST_ASIA`; old countries default to `GLOBAL` |
| Vehicle imports | Explicit boolean; old countries default to allowed |

Missing whole extensions receive the backward-compatible defaults. Present malformed, partial or invalid road-policy fields are rejected. Neither country names nor catalog region-name suggestions determine traffic side. Country network format version 2 carries the full road policy symmetrically; old clients cannot silently decode the changed snapshot format. See [CountryCodec](../addon/src/main/java/com/huntersandgates/country/CountryCodec.java) and [CountryNetwork](../addon/src/main/java/com/huntersandgates/country/network/CountryNetwork.java).

New native road assignment requires an explicit traffic side and matching policy across the surveyed route and adjoining road footprint. Unknown or opposing sides do not establish a commissioned border transition. Legacy worlds retain their historical right-lane default while their side remains unspecified; an explicitly selected policy supplies the signed lane for road traffic. The stored lane is used for driving and pavement checks.

Road grade now has two separate checks: no adjacent native surface step may exceed **0.5 block**, and the maximum sum of absolute height changes in a rolling **four-block** window determines the grade in basis points. A properly spaced 1:8 slab ramp measures **1,250 basis points**; a half-block riser on every block measures **5,000**. Alternating up/down ledges cannot cancel into a false flat result. The bounded check samples the centreline and both lane centres at offsets -2 and +2, using the frozen road plan without loading chunks. The construction kernel already limits its canonical ramps to 1:8, and the selector independently checks the resulting surface. See [RoadGradeEnvelope](../addon/src/main/java/com/huntersandgates/transport/service/RoadGradeEnvelope.java) and its [production-plan and adverse-geometry regressions](../addon/src/test/java/com/huntersandgates/transport/service/RoadGradeEnvelopeTest.java).

**Grade admission is 1,250 basis points for these three exact original loadouts.** Corrected-source tests passed actual 1:8 ascent/descent with finite fuel and ground contact in both `all` and isolated `core`. Profile v3 includes this limit in its fingerprint. The paid public-bus case also passed a complete outbound and return journey over an actual four-block raised corner, with production route qualification and ordinary level ticks driving the original bus. See the [graded round-trip report](evidence/global-automotive/native-4d491f8/all/mts-native-road-roundtrip.json) and its [isolated-core counterpart](evidence/global-automotive/native-4d491f8/core/mts-native-road-roundtrip.json).

Regional selection is deterministic for the same world, country, request and available originals. It filters actual eligible stored registrations by service role, seating, installed cargo capacity, clearance, grade and profile identity. Preferred suppliers receive the selector's bounded preference over allowed imports. `GLOBAL` uses every catalog-qualified primary pack, and allowing imports admits that same complete qualified set for any region. Closing imports limits candidates to that region's configured preferred packs; it never qualifies an otherwise untested model. The current policy includes Trin Civil among the preferred packs for North America and Europe, as well as East Asia.

| Current policy, with imports closed | Ray | New County bus | Econobox panel van |
| --- | --- | --- | --- |
| `GLOBAL` or `EAST_ASIA` | Eligible for its declared roles | Eligible for bus service | Eligible for its declared roles |
| `NORTH_AMERICA` or `EUROPE` | Excluded by supply policy | Excluded by supply policy | Eligible for private-car/delivery-van roles |

Every eligibility statement still requires a real available original and the applicable loadout, fuel and route checks. The van's presence cannot satisfy a bus request, and unqualified names in a regional preference list do not become selectable. Existing registrations are not rewritten when policy changes. See [RegionalRoadVehicles](../addon/src/main/java/com/huntersandgates/transport/service/RegionalRoadVehicles.java) and [RegionalVehicleSelector](../addon/src/main/java/com/huntersandgates/transport/vehicle/RegionalVehicleSelector.java).

## Player acquisition, resale and public supply

### Register a real original

Acquire the vehicle through the original item's normal native crafting, trade or other existing item custody. At a completed, accessible dealership, hold **one supported original vehicle item in the off hand** and select **Register original** on the phone. The phone review binds the exact item and components, caller, dealership and authorized garage. Registration consumes that one item into personal stored custody without buying or publishing a replacement vehicle. A packed original retains its actual native parts, contents and fuel. The garage later collects that same registration. See [NativeVehicleAcquisition](../addon/src/main/java/com/huntersandgates/transport/service/NativeVehicleAcquisition.java) and [PhoneVehicleService](../addon/src/main/java/com/huntersandgates/phone/PhoneVehicleService.java).

The dealership terminal also exposes **Review original**. Its current action protocol has no full item-review lease, so it prepares a chat command for the player to send explicitly:

```text
/huntertransport registerOriginal "<dealership facility id>" "<garage facility id>"
```

The suggested command includes correctly quoted actual facility IDs. On execution it checks the authenticated player's fresh offhand snapshot and current physical dealership/garage permissions. Preparing the command does not consume anything. Registration is personal ownership even when another terminal account is selected. See [terminal integration](../addon/src/main/java/com/huntersandgates/city/ui/CityTerminalPortal.java) and [registration command](../addon/src/main/java/com/huntersandgates/city/ui/CityVehicleRegistrationCommands.java).

Native metadata is not inserted into the six legacy static new-purchase/rental offers. Forged native model IDs cannot use those old factory paths. The item must be a genuine available original, or the buyer must acquire an existing used registration.

### Transfer an existing registration

Used sales and purchases transfer the same registration, MC body identity, stored native payload, wear and odometer through the existing dealership service. They transfer finite funds between the existing accounts and revoke prior keys on ownership change. Nonempty native cargo blocks resale; an installed empty crate remains part of the vehicle. A registration reserved by an active native ticket cannot be sold. NPC civilian and hunter demand can select a regionally eligible original from the dealership's actual used stock. A player-operated guild new-purchase action remains bound to its displayed legacy model and price; exact used-guild purchases have their own registration and expected-price checks. See [VehicleOwnershipService](../addon/src/main/java/com/huntersandgates/transport/service/VehicleOwnershipService.java).

### Supply a public bus at its actual terminal

At a completed accessible public bus stop or bus terminal, hold one qualified native bus original in the off hand. The phone's **Supply public bus** offer transfers that original into the terminal's existing public vehicle registrations and pays from the country's available public balance. The current New County procurement price is **3,840 gold**; the terminal allocation is bounded to two local bus originals. The quote binds the item, model, price, access and regional policy, and revalidates them before payment and consumption.

Procurement is a physical handover at that terminal. It does not move an unrelated stored dealership vehicle across the map. Public dispatch selects an eligible public original at its actual route origin and preserves that original after travel. The current explicit public procurement UI supplies buses; it does not establish automatic finite-stock procurement for every taxi, emergency or freight vehicle. The existing legacy services continue under their existing rules.

## Native interaction and fuel policy

The exact-version optional packet boundary retains the authenticated connection sender and schedules checks and handling on the server thread. Managed vehicle interaction checks the existing registration, actual native seat, actor UUID, range and authorization. Only an authorized current controller may send the bounded reviewed driving controls. Raw client movement, native key replacement, arbitrary simulation variables, fuel synchronization and direct inventory replacement are denied. Authorized native inventory movement transfers the real stacks, while copy-to-player inventory packets are rejected. See [MtsPacketGuard](../addon/src/main/java/com/huntersandgates/transport/vehicle/MtsPacketGuard.java) and the [native packet regression fixture](../addon/src/gameTest/java/com/huntersandgates/test/NativeMtsPacketGameTests.java).

A native original may retain its native locked value. For an ordinary, already-authorized right-click interaction, the guard temporarily permits the native handler through that lock and restores the original value in `finally`, without broadcasting an unlock. An unauthorized click never enters this scope. Native key and owner data are not globally normalized. The engine's separate `keyRequiredToStartVehicles` configuration remains effective; this change does not override that client-side native start requirement.

Native packing/customization tools are denied for managed originals, including an owner's wrench, because those paths bypass the garage custody transaction. Non-interactable native parts may be installed by an authorized owner/renter through the real native slot path and original-stack consumption. A driving key alone does not grant part-management authority. Other native tool types remain unavailable until their exact mutation and custody path is reviewed.

The reviewed refueling exception is the exact native `ItemPartInteractable` jerrycan vehicle-fill path: one filled can, an idle vehicle, an authenticated noncreative owner/current renter, a valid right-click body collision, compatible real fluid and room for the full amount. The native handler transfers **1,000 units** and clears that original can's fluid tag. Part-slot clicks, tank/crafter branches, linked hoses, direct fuel-delta packets and replaying an empty can are outside this exception. This does not provide an automatic public-fleet fuel purchase/refill system.

Fuel and installed-part state come from the original native item/body. A non-null packed-item payload never falls back to factory parts or a default refill. A genuinely bare original item follows its native pack's own factory-default behavior when first published; the addon does not grant additional parts or fuel. An original lacking the required actual loadout or compatible fuel remains in custody and cannot be selected for autonomous work.

## Isolated staging and acceptance

Use a new disposable directory outside the checkout for candidate pack staging:

```sh
python tools/stage_global_automotive.py --output /tmp/hg-auto-core --cohort core
python tools/compatibility.py --source /tmp/hg-auto-core --output /tmp/hg-auto-core-results --accept-eula
python tools/stage_global_automotive.py --output /tmp/hg-auto-all --cohort all
python tools/compatibility.py --source /tmp/hg-auto-all --output /tmp/hg-auto-all-results --accept-eula
```

Use unused Windows paths when appropriate. Pass `--accept-eula` only when acceptance is already authorized. Staging preserves the base mods and overrides in an independent manifest/lock and records the candidate receipt and static MTS inventory. It is an acquisition tool: compare every staged `automotive-receipt.json` entry's ID, file ID, size and SHA-256 with the committed smoke pins before accepting the new definition. A mismatch must remain a failed review, not silently become a new approved pin. The exact development fetcher below enforces the committed byte pins directly.

The staged lock also inherits the addon release selected by the source `pack.lock.json`; it does not substitute the newly built candidate addon. The compatibility runner therefore provides a pack/server smoke result, while the source GameTests below provide evidence for this implementation. Retain the final candidate addon artifact and its own size/SHA-256 separately. A failed download, missing dependency or startup failure must remain visible. See [staging tool](../tools/stage_global_automotive.py) and [compatibility runner](../tools/compatibility.py).

For source development, prepare the existing exact dependencies and then the selected automotive cohort:

```sh
python tools/fetch_addon_dependencies.py --full-pack
python tools/fetch_automotive_dependencies.py --cohort core
```

The automotive fetcher also accepts `all` and `engine`. Engine-only acquisition supports compilation with no MTS runtime. The Gradle property `-PautomotiveRuntime=none|core|all` controls runtime admission; full city/transport acceptance additionally uses `-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true`.

| Runtime cohort | Intended contents and evidence |
| --- | --- |
| `none` | Engine is compile-only; no automotive runtime. Required absence, seat and country-wire cases verify optional loading behavior. |
| `core` | Nine pinned candidate artifacts, excluding HYPER Motors and R.A.G.E. Native registry evidence must prove those experimental packs were not discovered. |
| `all` | All eleven pinned candidate artifacts, including the two experimental packs. Results must name this actual cohort and exact source. |

MTS scans JARs beside its engine independently of NeoForge's classpath. A dependency cache containing every pack is therefore not a valid isolated core runtime. Gradle synchronizes each selected cohort into its own `build/automotive-runtime-<cohort>` directory and uses that directory for runtime JARs. The native registry fixture verifies actual discovered pack identities and source paths. A core run that discovers experimental content is diagnostic even if its gameplay assertions pass. See [runtime preparation](../addon/build.gradle) and [native automotive workflow](../.github/workflows/automotive-native.yml).

The [recorded exact method sets](evidence/global-automotive/native-4d491f8/expected-cases.json) contain 20 cases for each native cohort, seven absent-MTS/legacy cases, and two focused MTR cases. The workflow supplies the 20-case native matrix and five-case absence matrix; the final candidate adds the existing used-vehicle ownership and roadside-recovery cases to the absence run. Acceptance checks actual XML names and counts, zero failed/skipped cases, matching source fingerprints, cohort isolation, and the required registry and motion artifacts. Process success or an empty/partial suite is insufficient. Compilation/JUnit and gameplay ran in separate invocations; each source receipt records its actual bounded heap settings.

## Verification ledger

Every current-source result below refers to **`4d491f8d10241e5ae74594ee1c206b5054b02a56`**. Completed native/JVM runs have zero failed/skipped cases and an unchanged Java/resource/profile/build fingerprint of `5991ef8665b1ed0ebb6445051eb9b6e73f1e664751e5af2b6d5d26b2fbe843b9`. The tooling receipt separately fingerprints its tracked tooling/profile inputs. The [manifest](evidence/global-automotive/native-4d491f8/manifest.json) records exact case sets and artifact hashes, including the full raw reports represented by the bounded committed evidence.

| Current-source gate | Result | Evidence and scope |
| --- | --- | --- |
| Build and source compilation | **Passed** | Production and GameTest compilation, candidate addon packaging, [build receipt](evidence/global-automotive/native-4d491f8/build/source.json) and [JAR validation](evidence/global-automotive/native-4d491f8/build/jar-validation.json) |
| JVM regressions | **978/978 passed** | Country migration and edits, regional selection, grade/step envelopes, stable model binding, trip custody/capacity and existing behavior; [JUnit summary](evidence/global-automotive/native-4d491f8/build/junit-summary.json) |
| Dependency/tooling regressions | **22/22 passed** | Exact engine acquisition, source/size/hash agreement, native API inspection and cohort pin integrity; [tooling receipt](evidence/global-automotive/native-4d491f8/tooling/source.json) |
| Native `all` | **20/20 passed** | [XML](evidence/global-automotive/native-4d491f8/all/gametest-results.xml), [source receipt](evidence/global-automotive/native-4d491f8/all/source.json) and [isolated registry summary](evidence/global-automotive/native-4d491f8/all/registry-summary.json) |
| Native `core` | **20/20 passed** | [XML](evidence/global-automotive/native-4d491f8/core/gametest-results.xml), [source receipt](evidence/global-automotive/native-4d491f8/core/source.json) and [isolated registry summary](evidence/global-automotive/native-4d491f8/core/registry-summary.json); experimental packs absent |
| Absent MTS and legacy ownership/recovery | **7/7 passed** | Optional class loading, native-original refusal, actual legacy phone/dealership offers, finite used-car ownership transfer, cargo-bearing roadside recovery, seats and country wire; [XML](evidence/global-automotive/native-4d491f8/none/gametest-results.xml) and [source receipt](evidence/global-automotive/native-4d491f8/none/source.json) |
| Selected-model handling and grade | **Passed in `all` and `core`** | Ray, New County and Econobox preserve their native loadouts and seats, accelerate, turn both ways, brake, contact the ground, consume finite fuel and climb/descend 1:8; [qualification](evidence/global-automotive/native-4d491f8/qualification.json) |
| Production corners | **Passed for both traffic sides, all three models** | [Ray](evidence/global-automotive/native-4d491f8/all/mts-native-corners-kia_ray.json), [New County](evidence/global-automotive/native-4d491f8/all/mts-native-corners-hyundai_new_county.json), [Econobox](evidence/global-automotive/native-4d491f8/all/mts-native-corners-trin_econobox_van_paneled_root.json); repeated in isolated `core` |
| Acquisition, custody and packet security | **Passed in `all` and `core`** | Exact held originals, supplied Trin crate, finite resale/public funds, cargo refusal, stationary native storage, immutable provider, native lock restoration, wrench denial and consumed-can refueling; cases retained in both native XML reports |
| Paid graded public-bus lifecycle | **Passed in `all` and `core`** | Actual original procurement, authenticated fare booking, production boarding/ticks, raised corner, arrival custody and reverse journey; [round-trip report](evidence/global-automotive/native-4d491f8/all/mts-native-road-roundtrip.json) |
| Focused existing MTR behavior | **2/2 passed** | Both native ferry depots departed and returned without opposing traffic; the train completed its >240-second native timetable wait and reached the public platform; [XML](evidence/global-automotive/native-4d491f8/mtr/gametest-results.xml) and [source receipt](evidence/global-automotive/native-4d491f8/mtr/source.json) |
| Rendered/full deployment acceptance | **Separate promotion gate** | Full client models/animations and interaction, actual process save/reopen, remaining rail/ferry/air scenarios, and representative operational/performance cases are outside this candidate's completed evidence |

The paid bus covered a constructed **144-block route in both directions** at a measured maximum grade of **1,250 basis points**. It reached the outbound stop in 784 observed ticks and returned in 752. The native body rose 4.716 and 4.663 blocks above its departure height, then was stored near the terminal surface. The same original registration, native UUID, installed parts and passenger survived both legs. Native fuel fell from **7,500 to 7,364.519967897086 units**, and the two seven-gold fares were conserved across the public treasury and pending revenue buffer. These results came from ordinary production traffic ticks, not fixture writes to vehicle position or trip progress. The constructed road and completion receipts are fixture inputs; this is not evidence of natural world generation or a full process restart.

The train-rotation regression observed a **418.8-second wait on MTR's native timetable**. The long original had returned after 356.05 native seconds, and the other original then reached the public platform within the frozen deadline. The test checks actual Minecraft-owned 50 ms clock quanta and retains the original route, vehicles and timetable. See the [native dispatch fixtures](../addon/src/gameTest/java/com/huntersandgates/test/NativeTransportDispatchGameTests.java).

The qualified current catalog contains **three exact profiles**. The corrected-source `all` registry observed 2,158 variants and 2,007 road candidates. Both `all` and isolated `core` passed their actual pack-identity checks, with experimental content absent from `core`. The discovery totals do not grant driving approval to the remaining catalog.

### Candidate addon artifact

The verified candidate is `huntersgates-0.6.0-alpha.2.jar`, **20,910,761 bytes**, SHA-256 **`e8a433c05de0832c79251cfb39cf2196af52dda0d58497b4ca8da556fb66f61e`**. Its source is the frozen implementation revision above. Packaging validation found the required integration classes and mod metadata, no bundled GameTest classes, and no bundled vendor MTS runtime. The [JAR receipt](evidence/global-automotive/native-4d491f8/build/jar-validation.json) identifies the preserved candidate artifact. Building this candidate does not change the addon selected by the active pack lock.

### Publication and packaging follow-up

The tested implementation is available on GitHub as `e4ea866302a57c49a271496a43c850c2b2a1c3ab`, whose tree is identical to local tested source `4d491f8d10241e5ae74594ee1c206b5054b02a56`. The initial candidate publication `6c21f4fe1d289a999011f5de42e70098d0223b90` likewise matches the complete prepared delivery tree of `ff4cf9f94728361c86be18f94881180602411f39`. The authenticated GitHub service assigned new commit IDs; every replayed commit retains its original raw commit object as base64 in the commit message. All fourteen published trees were fetched and compared with their originals.

The three automotive GitHub workflows passed on that initial publication: [native automotive integration](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47485623118), [candidate qualification](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47485623126), and [exact MTS API inspection](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47485623057).

The broader addon workflow exposed an archive-review omission: the strict publisher did not yet recognize the new MTS mixin file. A two-line correction admits only `huntersgates.mts.mixins.json` and its actual existing TOML declaration, `{config: "huntersgates.mts.mixins.json"}`. The runtime TOML, native mixin plugin, Java code, resources and profile inputs remain unchanged. Optional loading continues to use the tested plugin; no `requiredMods` condition was invented or added.

The corrected publisher passed **853/853 repository validation tests**, including **32/32 focused release tests**, with no failures or skips. Its strict `inspect_jar(..., require_provider=True)` also accepted the preserved candidate JAR identified above. The [release-gate receipt](evidence/global-automotive/publishing-20261205/release-gate-validation.json) identifies the exact corrected validator blob, commands and artifact hashes. The [full validation log](evidence/global-automotive/publishing-20261205/pack-tests.log), [focused release log](evidence/global-automotive/publishing-20261205/focused-tests.log) and [actual JAR inspection](evidence/global-automotive/publishing-20261205/candidate-jar.log) are retained separately from the earlier native-runtime evidence.

### Historical findings

Source **`0db2cd75fa37c8ef0de3e914d5ff44aaa6c3ea2f`** passed its native `all` and isolated `core` cases, but its absent-MTS run exposed a common-class verification dependency on a native-only subtype. The fix moved that native construction boundary behind runtime admission. The legacy ownership fixture also now initializes the existing generation quarantine before temporary world admission. The corrected-source seven-case absence run passes the original phone/dealership, ownership and recovery paths; the failed pre-fix attempt is not accepted evidence.

The earlier source **`6f21e10dc58b1e5731fdb7f33f67aede229855b8`** passed all 20 required `all` cases, including the selected originals' 1:8 handling and the then-flat public-bus round trip. The current-source results above independently validate the admitted grade policy and graded public journey. Earlier interrupted Java processes produced exit 137 without a Java OOM exception or crash report; those attempts are not passing evidence. Those interrupted attempts are retained separately from successful source-bound runs.

Historical evidence for source **`5dbac6a20d360d9d23f4645a54ad5e9bc1f07a21`** is retained in the [baseline evidence manifest](evidence/global-automotive/native-5dbac6a/manifest.json). It does not validate the newer country, acquisition, fleet, lock or refueling changes:

| Historical baseline run | Recorded result | Limit |
| --- | --- | --- |
| `all`, run 6 | 7 selected native cases passed; no failed/skipped cases | Earlier suite and source only |
| `none`, absence regressions | 4 selected native cases and 962 JVM cases passed | Earlier suite and source only |
| First `core` run | 7 native assertions passed | **Isolation failed:** experimental packs were discovered; diagnostic only |
| Native registry discovery | 2,158 vehicle variants; 2,007 road candidates observed | Discovery totals, not a driving-qualified fleet count |

The historical registry explicitly recorded zero variants as driving-qualified because its scope was discovery. The saved all-native review queue at source `4fe8d8899d526a5091ace0cfc6f092c97803624b` covers definition paths and predates the three-original qualification. Both remain historical records; the [current qualification](evidence/global-automotive/native-4d491f8/qualification.json) names the exact three tuples and their tested scope. No result here establishes universal model compatibility, arbitrary grades, every service role, completed rendered acceptance or production activation.

## Promotion boundary

Before promotion, retain exact downloaded-byte receipts, successful uncontaminated cohort results, current-source acquisition/custody/security results and rendered evidence for the intended deployment scope. Review any remaining native parser warnings and dependencies without dropping content silently. Preserve unresolved test outcomes and explain limitations directly in the release record.

Only a separately reviewed activation changes the managed manifest, lock, published addon selection and Studio definition together. Keep the source checkout, dependency caches and disposable worlds separate from the user's active installation. Preserve existing registrations and their original providers across any approved update; the candidate contains no bulk saved-vehicle conversion. Additional models, variants, loadouts, grades or native tools require their own exact capability and custody evidence before expanding the allowlist.
