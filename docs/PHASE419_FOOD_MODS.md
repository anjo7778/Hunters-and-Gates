# Phase 4.19 food mod compatibility — isolated development

This feature is developed separately from the managed pack. The user explicitly requested **do not integrate yet**. `addon/food-test.lock.json` is an isolated development fixture, with `integrationAllowed: false`. It is not consumed by Test Studio or the release pack manifest.

## Exact external artifacts

The original artifacts below were downloaded on 2026-12-03. Their byte sizes and published SHA-512 digests were checked, then SHA-256 digests were computed and committed in the fixture lock. Native `META-INF/neoforge.mods.toml` identifiers, versions and required dependency ranges were inspected. Artifact metadata verification is separate from a successful combined Minecraft run.

| Candidate | Native ID / version | Exact upstream artifact | Declared license |
| --- | --- | --- | --- |
| Farmer's Delight | `farmersdelight` / `1.3.4` | [XTVZDOol](https://modrinth.com/mod/farmers-delight/version/XTVZDOol) | MIT |
| Korean Delight | `korean_food` / `2.0.0-b1` | [9L2bKSjm](https://modrinth.com/mod/korean-delight/version/9L2bKSjm) | Project says MIT; artifact says All Rights Reserved |
| Cultural Delights | `culturaldelights` / `0.19.8` | [LYCtSz7r](https://modrinth.com/mod/cultural-delights/version/LYCtSz7r) | All Rights Reserved |
| Gensokyo Delight / Youkais' Feasts | `youkaisfeasts` / `1.1.3` | [wO1Dq6PM](https://modrinth.com/mod/gensokyo-delight-youkais-feasts/version/wO1Dq6PM) | LGPL-2.1 |
| Roll Delight | `roll_delight` / `1.3.0` | [DvPAwojw](https://modrinth.com/mod/roll-delight/version/DvPAwojw) | All Rights Reserved |
| Let's Do Bakery — Farm&Charm Compat | `bakery` / `2.1.12` | [DCBD28KS](https://modrinth.com/project/oNB5jhlA/version/DCBD28KS) | Custom |
| Architectury API, required by Bakery | `architectury` / `13.0.12` | [xGfBrBzj](https://modrinth.com/mod/architectury-api/version/xGfBrBzj) | LGPL-3 |
| Let's Do Farm & Charm, required by Bakery | `farm_and_charm` / `1.1.30` | [MHwqmUI6](https://modrinth.com/mod/lets-do-farm-charm/version/MHwqmUI6) | Custom |
| Let's Do Foundation, required by Bakery | `foundation` / `1.1.0` | [eJNr3phb](https://modrinth.com/mod/lets-do-foundation/version/eJNr3phb) | Custom |

All nine exact version records declare Minecraft 1.21.1 NeoForge support. The artifact dependency ranges accept NeoForge 21.1.259. Cultural Delights requires at least 21.1.247; Roll Delight requires at least 21.1.232; Farmer's Delight requires at least 21.1.219. Korean Delight requires Farmer's Delight 1.3.2 or later in its JAR, even though its Modrinth version dependency list is empty. The fixture records the actual JAR requirement.

The fixture downloads external mods from their official distribution URLs. It does not copy their textures, models, recipe JSON or code into Hunters & Gates. Korean Delight's license disagreement is recorded, not resolved by assuming the more permissive label. The six linked building images are visual references; no map, schematic or third-party building asset has been redistributed by this work.

## Dependency and recipe findings

Bakery 2.1.12 requires three additional mods: Architectury, Farm & Charm, and Foundation. The [Bakery changelog](https://modrinth.com/project/oNB5jhlA/version/DCBD28KS) says Foundation is now a separate download. The locked artifact requires Farm & Charm 1.1.27 or later; the fixture uses 1.1.30.

[Gensokyo Delight's project page](https://modrinth.com/mod/gensokyo-delight-youkais-feasts) says it cannot share a pack with Youkais' Homecoming. Cultural Delights' inspected metadata declares `cookscollection` incompatible. The runtime food compatibility report blocks the affected cuisine when either conflict is present.

The nine-jar inventory reports seven recipe identifiers supplied by both Farmer's Delight and Cultural Delights: apple pie, chocolate pie, fried rice, mutton wrap, pie crust, stuffed potato, and sweet berry cheesecake. This is a potential override to verify, not automatically an error. The food bridge reads the **actual loaded recipe manager** after datapack conditions and load priority are applied; it never assumes the original Farmer's Delight recipe won.

The `metadata-report.json` generated in the ignored `.food-test-libs` directory contains each artifact's native dependency declarations, recipe type inventory and duplicate recipe identifiers. Its `nativeGameplayPassed` value is deliberately `false`: a metadata tool cannot attest to a Minecraft launch.

## Runtime adapter

`FoodCompatibility` validates the exact inspected versions and dependency closure without linking to optional mod classes. An absent mod disables its cuisine. A different version, missing dependency, or declared conflict is reported and that namespace is unavailable to the adapter. Vanilla and first-party food remain independently available.

`NativeFoodCatalog` discovers edible items from Minecraft's actual item registry and Food components. Harmful-effect foods, uninspected suspicious stew and identified pet feed are excluded from automatic NPC meals. The registry report includes real items such as `korean_food:bibimbap`, `roll_delight:rice_roll_slice` and `bakery:baguette`, but registry presence alone never puts them on a menu. Autonomous menus are limited to four qualified dishes per optional namespace, at most 28 in total. No missing identifier is substituted with a fictional item.

Production recipes come from the server recipe manager. The bridge supports ordinary crafting, furnace recipes, Farmer's Delight cooking and the inspected Farm & Charm stove, cooking-pot, crafting-bowl and mincer contracts. It resolves ingredient tags against registered items, invokes the recipe's native matcher, preserves output counts and returns crafting remainders. Farmer’s Delight charges a serving container for each served output. The inspected Farm & Charm pot instead consumes one container per batch; its 12-yeast batch consumes one bowl. These distinct native contracts are retained. Farm & Charm's inspected machine recipes intentionally return an empty result from `assemble`; their native machines use `getResultItem`, which this adapter follows for those explicit types only.

Recipes using missing/empty tags, unsupported workstations, locked learning requirements or item components that the commodity ledger cannot faithfully represent are reported as unavailable. The single supported component-qualified commodity is `minecraft:potion` reserved exclusively for an actual native WATER bottle. Physical ingress compares its complete component set, and egress recreates that same water stack; healing, poison and custom-named potions are rejected. Paid bottling consumes one water bucket and three glass bottles to produce three water bottles and an empty bucket. Refilling a bucket requires a real fishery water source. The adapter does not turn arbitrary component-bearing ingredients into generic items. Native special fermentation, ordered sushi assembly, drying, tea, jam timing and specialized cutting workflows require further dedicated adapters or their native machines; merely listing their food items does not mark these workflows tested.

The bounded recipe walk starts at edible outputs and follows their real ingredients upstream. `FoodSupplyGraph` then proves a forward path from actual district production sources, independently of opening inventory. Bowls, buckets and glass bottles are finite reusable capital. Their material debt follows intermediate batches and must be discharged by an actual crafting or consumption remainder. A cycle of recipes with no source cannot prove availability. A starter-only ingredient cannot prove renewable supply. This prevents unsupported dishes from occupying permanent menu demand or chef priorities. Registered menus do not create stock: qualified dishes still require owned ingredients, workers, transport and their actual appliance.

The pinned Bakery and Farm & Charm tags named `water_bottles` currently resolve to **water buckets**, despite the label. Native Bakery bread consumes one water bucket and returns one bucket. The adapter follows the loaded tag, not its English name. Canonical WATER potion support is needed by recipes that explicitly request it, such as Korean soy sauce. The yeast route consumes a bowl without returning it, so bread depending on that yeast is not advertised as indefinitely renewable from a fixed bowl supply. Bakery’s chocolate and baked sweet dough paths avoid that loss; its business also retains the sustainable vanilla bread menu.

Korean Delight’s presser uses a public built-in `PresserRecipe.RECIPES` table rather than Minecraft recipe-manager entries. `NativeKoreanPresser` reads the exact installed version’s table, ingredients, output, duration and native matcher. Its first-party `huntersgates:native_presser/...` contract IDs explicitly identify that bridge. It does not claim those are upstream datapack IDs. The empty table is initialized using the same public initialization used by the native block entity; an existing table is preserved. Native input consumption has no crafting remainder. Pinned Korean drink and bowl item classes implement container returns in `finishUsingItem`; the NPC adapter preserves those inspected returns as well.

### Representative ongoing supply paths

These are strict native GameTest targets. They passed in the all-food native profile at commit `900b50b515974fd3d2dcfa7dfddf842d1c026385`; the verification record and PR contain the current combined-runtime outcome. The source proof records every processing recipe and physical source that justifies each dish.

| Candidate | Representative menu output | Native path required by the test |
| --- | --- | --- |
| Farmer’s Delight | `farmersdelight:beef_stew` | Renewable cattle, carrots and potatoes; native cooking pot; one bowl returned when eaten |
| Korean Delight | `korean_food:rice_cake`, `korean_food:sikhye` | Native rice beds and panicle processing; native presser consumes two rice for two cakes in 100 ticks; sikhye uses rice, two sugar and a returned glass bottle |
| Cultural Delights | `culturaldelights:smoked_eggplant` | A real native eggplant crop and its actual harvest; native smoking recipe |
| Gensokyo Delight / Youkais’ Feasts | `youkaisfeasts:onigili` | Native rice, a loaded vegetable-tag ingredient and dried kelp; native Farmer’s Delight cooking recipe produces two |
| Roll Delight | `roll_delight:rice_roll` | Three actual cooked-rice items and three dried kelp; native shaped recipe; the whole roll is natively edible and the rice bowls are returned |
| Let’s Do Bakery | `bakery:chocolate_truffle` | Renewable sugar, cocoa and milk; native Farm & Charm cooking pot produces four and returns the milk bucket |

Native rice is a two-block water crop. `NativeRiceFarm` supplies its dedicated source contract and physical beds. The source graph starts with harvested panicles; the real `farmersdelight:rice` recipe processes them into rice. It does not treat the finite founding rice stack as an ongoing source. Optional ordinary crop sources are limited to the 24 actual optional plots across the district’s three agricultural sites. Actual assignment, crop survival, maturity and installed kitchen equipment remain separate settlement gates.

Cafés can offer the real Farmer’s Delight hot cocoa and Bakery desserts; fast-food shops can offer Cultural Delights eggplant burgers when their source proof resolves. The selected nine JARs do not supply coffee or fries, so those exact offerings are implemented as clearly named **original Hunters & Gates staples**, described below. They are not misattributed to a donor mod.

Salt-dependent Korean main dishes, unsupported cutting or assembly dishes, inaccessible ingredients and recipes with unresolved container losses are discoverable but excluded from autonomous menus. Players can still use the mods’ own native workflows. No salt, fish, monster material or cooked meal is silently substituted or periodically generated to hide a missing supply path.

Original district kitchens reserve six empty appliance positions above their own brick pedestals. `NativeKitchenEquipment` can commission the real Farmer's Delight cooking pot and Farm & Charm stove, cooking pot, crafting bowl and mincer there, plus the Korean presser in the sixth slot. Pots receive a native lit campfire underneath. It refuses occupied positions and changed supports. Native processing settlement requires the expected appliance still to exist, plus pot heat. Standard crafting and furnace work continue to require the district's actual workbench and smoker. Saved native production plans are compared with the current recipe manager, or the native presser table for its contracts, so a removed or changed recipe cannot continue producing its old output.

## Native crop sources

`NativeCropCatalog` discovers optional single-block `CropBlock` plants, their actual seed items and their mature native loot. Discovery does not place crops or grant stock. It exposes a bounded founding seed proposal that the district commissioner must apply once and save.

Optional plots start empty over hydrated farmland. Planting requires an already debited seed, an empty destination and the native crop's survival check. A mature crop can settle a production job only when its actual drop result contains all promised outputs. Replanting uses the recipe's escrowed seed. The helper places the young state without spawning duplicate item entities; the economic ledger becomes the sole owner of the credited harvest. Unrecognized double plants, fluid crops and incompatible seed types are left to their native systems.

## Original coffee and oven fries

`FoodStaples` registers `huntersgates:coffee_beans`, `huntersgates:coffee`, `huntersgates:fries` and a real `huntersgates:coffee_crop` CropBlock. The English menu calls the potato dish **Oven Fries**, matching its furnace/smoker preparation without pretending an unsupplied oil ingredient exists. Cafés sell coffee, fast-food businesses sell oven fries, and convenience stores can stock both.

Two dedicated greenhouse beds are separate from the 24 optional mod-crop plots. The greenhouse receives eight finite founding coffee beans; each commissioned plant debits one. Mature native loot yields exactly two beans. A paid harvest escrows one replacement bean, verifies that exact native drop result, resets the actual crop to age zero, and credits only the ledger. The helper emits no duplicate item entities and refuses occupied plots, immature plants, changed loot or replayed harvests. `CoffeeCropProduction` supplies the physical gate for `huntersgates:food_coffee_crop`.

The actual native coffee recipe consumes one bean and one exact WATER potion bottle. Its strict NeoForge component ingredient rejects Healing and Poison potions. The bottle is carried into the coffee and returned when it is drunk; it is not simultaneously returned during crafting. Oven fries use one potato for one serving in both native furnace and smoker recipes. No café receives free finished coffee or fries. Those businesses procure ingredients through the same finite stock and transport system.

The crop’s eight growth models and three staple item models are original JSON definitions that reference existing vanilla textures at runtime. No vanilla texture pixels or donor artwork are copied. All 12 new asset files are explicitly allowlisted, hashed and attributed in `asset-library/manifest.json`, with matching original-resource notices in the source library and packaged addon. The English localization digest is updated after the new names.

Three additional native `FoodStapleGameTests` require actual ingredient-component matching, the native potato yield, paid planting, real mature loot, no duplicate physical drops, rejected harvest replay, and source proofs for the café/fast-food menus. They run in both the optional-food presence and absence profiles because these staples belong to the first-party addon.

## Reproducible preparation and checks

From the repository root:

```bash
python tools/prepare_food_test.py
python tools/prepare_food_test.py --offline
python tools/prepare_currency_test.py # Compile API only; does not activate the optional backend.
python -m unittest tests.test_food_fixture -v
```

The tool validates its isolated purpose, Minecraft/NeoForge target, exact project and version URL, filename, byte size, SHA-256, published SHA-512, native identity, dependencies and conflicts. It refuses unexpected JARs, symlinked artifact destinations, malformed locks, untrusted download hosts and a lock changed to authorize integration. It only writes to `addon/.food-test-libs`.

The ten Python fixture tests passed during implementation. Twelve pure Java tests also passed using Java 21 and JUnit 5: six compatibility tests cover absence, exact versions, transitive dependencies, conflicts and immutable reports; six supply-graph tests cover source witnesses, empty-input rejection, closed recipe cycles, native container loops, and fractional container debt through intermediate batches. These tests do not require or attest to a Minecraft launch.

Native `FoodCompatibilityGameTests` cover registered edible components, native bread yields, paid serving containers, complete component identity for WATER/Healing/Poison, actual Bakery bucket input and return, finite optional crop identities, native presser contracts, and a bounded ongoing menu for every requested cuisine. The optional-absence profile requires all nine artifacts actually absent; the food profile requires all nine exact versions actually READY. The native test writes `food-runtime.json` beside the GameTest XML, recording the mode, source commit, actual loaded versions/status, original JAR filenames and SHA-256 digests of the loaded bytes. This lets the strict results verifier distinguish a real full fixture run from an empty or misconfigured test invocation.

**Combined gameplay acceptance uses commit-specific native and rendered evidence.** It requires a real Java 21 / NeoForge 21.1.259 launch with the existing Hunter dependencies, all nine external artifact hashes matching the isolated lock, required GameTests present and passing, the full cuisine source assertions above, and the isolated physical gameplay/client scenarios. Artifact metadata, a successful Java compilation, a running title screen, or an incomplete XML file cannot substitute for that evidence. Consult the feature’s verification record and PR for the latest observed outcomes.
