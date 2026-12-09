# Native regional producer verification

The original focused Food GameTest profile passed **54/54 required tests** on clean committed source `017c3d150a90adb8067170104897b90b53d44853`. This includes four native bamboo/cane cases added for regional supply. The result is a native producer and checkpoint proof; it does not establish a completed regional vehicle route or a physical workshop delivery.

## Source and run history

| Run | Exact source | Result | Finding |
| --- | --- | --- | --- |
| `food-native-3890e6f7` | Child `50d0c3fd`, exactly the same Git tree as integrated `3890e6f7` | 51/54 | Actual vanilla recipe lookup failed; both new crop checkpoints refused output. |
| `food-native-checkpoint-diagnostic` | `2418f697` plus the retained, hashed `diagnostic-only.patch` | 52/54 | Recipe and guarded grass planting passed. Native chunk save succeeded; the reader rejected the original terrain mod's integer section coordinates. |
| `food-native-017c3d15` | Clean `017c3d15`, no diagnostic patch | **54/54** | All four new cases and all 50 existing Food cases passed. |

The first source tree is `6172624b6e75aff38b007c03c0b5ed5fe5619acb`. The successful source tree is `a238da0a2eedc4c4cd5fef0a9e3d60175995c562`. The two fixes after the integrated base are `2418f697` and `017c3d15`. The root integration may have different cherry-pick commit IDs; compare the recorded source files and trees rather than treating the evidence as a run of a later commit.

Each run retains its original invocation manifest, exact XML, `food-runtime.json`, and complete compressed log. The diagnostic run also retains its exact temporary patch. Logs use deterministic gzip compression; the bundle manifest records both compressed-file hashes and original uncompressed log hashes. Failed worlds remain in the local execution workspace and are intentionally not part of this small repository bundle.

## What the four native cases prove

| Native test | Observed boundary |
| --- | --- |
| `regionalSticksUseTheNativeBambooRecipeAndPreserveSavedCommodityIdentity` | The actual loaded `minecraft:stick_from_bamboo_item` recipe matches two bamboo, produces one stick, has no fabricated remainder, and rejects one bamboo. The original factory plan and production graph agree with that native recipe. Catalog discovery preserves existing saved item metadata and creates no inventory. |
| `foundingUsesOnlyUnusedOriginalSoilAndRetainsTheOneTimeGuardAfterReload` | The original greenhouse is physically built. Founding leaves an occupied cell unchanged, accepts native grass at the second original dirt location only when the real sapling can survive, pays for the actual planting from the finite grant, and persists only successful planting. Reload and later plant removal cannot repeat the grant or replant the site. |
| `nativeGrowthAndRegrowthAreRequiredForEachOriginalLedgerHarvest` | An original paid Food job cannot produce from elapsed time alone. Two finite native bone-meal uses produce observed growth and regrowth. Each harvest removes one actual top, retains the root, creates no duplicate item entity, and credits one net ledger unit only after the original chunk primary proves consumption. A disabled save owner rejects before physical consumption. Reload still requires new growth. |
| `originalCaneContractAlsoSavesConsumedTopsBeforeAuthorizingPaperInputs` | Original block random-tick behavior grows the actual cane tops. The unchanged one-input/three-output recipe removes two tops, keeps both roots, and verifies their removal in the original chunk primary before authorizing output. Immediate replay cannot supply the cane again. |

The checkpoint tests also reject a wrong chunk, absent palettes, duplicate target sections, unsupported numeric section tags, and a section integer shifted by 256 that would alias if truncated to a byte. They retain compatibility with vanilla byte section tags.

These tests use actual Minecraft/NeoForge blocks, recipes, loot, growth APIs, chunk saving, and persisted block palettes. They do not use native-class stubs, alternative storage, a fabricated finite-goods source, or altered test gates.

## Corrections established by the failed runs

`2418f697` uses the actual native recipe identifier `minecraft:stick_from_bamboo_item`. The earlier assumed identifier did not exist in the loaded recipe manager and therefore could not supply sticks. The same commit permits `DIRT` or `GRASS_BLOCK` at the two existing guarded bamboo locations; native survival, empty space, successful planting, and the original one-time founding guard remain required. No district plan or fingerprint changed.

`017c3d15` accepts the two original section-coordinate encodings: vanilla `TAG_BYTE` and pinned Tellus `TAG_INT`. The diagnostic log records `noSave=false`, the real invoker present, execution on the server thread, loaded `FULL` chunks, native save returning `true`, and exact primary chunk coordinates. The pinned `ChunkSerializerHighYMixin` writes `CompoundTag.putInt` and reads `getInt`. The decoder now reads the full coordinate instead of rejecting it or truncating it. Palette comparison, source chunk saving, primary reread, and output withholding remain required.

`native-input-audit.json` records the exact runtime jar/member hashes and the parsed original recipe used to resolve these two failures. Runtime jars and class bytes are not bundled.

## Build scope and invocation

The run used JDK `21.0.13.1+2`, Gradle `9.2.1`, Minecraft `1.21.1`, NeoForge `21.1.259`, two active processors, a 4 GiB native heap, and ModDev's original `CI=true` binary pipeline. `verifyPinnedDependencies` and `verifyGameTestRuntimeIsolation` ran normally. No dependency pin, test timeout, source filter, acceptance gate, release artifact, or world-generation policy changed.

The selected original profile was:

```text
-PfullPackRuntime=true
-PcityRuntime=true
-PtransportRuntime=true
-PcityProviderPreview=true
-PfoodTestsOnly=true
:runGameTestServer
```

`foodRuntime=false` is deliberate: these are the original Food tests with optional cuisine mods absent, and the retained `food-runtime.json` records each absence. This is not a pass of the optional-food-mod-present profile or the entire repository's native test catalogue. The currency backend was the original focused profile's `builtin` selection.

The exact local launcher and the declared-original-artifact cache init script are retained as execution evidence. Their workspace paths describe the actual run; they are not new repository build entry points. Each run manifest records the full invocation. With the pinned original runtime artifacts prepared, the equivalent task selection from `addon/` is:

```bash
CI=true GITHUB_SHA=017c3d150a90adb8067170104897b90b53d44853 \
JDK_JAVA_OPTIONS='-Xms512m -Xmx4096m -XX:ActiveProcessorCount=2' \
gradle --no-daemon --console=plain --max-workers=2 \
  -PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true \
  -PcityProviderPreview=true -PfoodTestsOnly=true :runGameTestServer
```

## Pipeline review and limits

The reviewed original-owner path is connected in production code: explicit district founding records the two native bamboo plots; `FoodRuntime.NativeGate` requires loaded, observed harvest; the original Food recipe returns its reserved working input plus one harvested unit; paid original drivers move surplus to the factory; the qualified factory recipe consumes two bamboo per stick; original warehouse/agricultural-centre targets request sticks; and `FoodFiniteGoodsSource` exposes the resulting original stock and exact receipts to typed workshop intake. Regional enrollment admits sticks only for a compatible original receiving business, and native workshop registration and an eligible original employee remain separate requirements.

The separate `FoodConstructionSupplyTest` exercises recurring original greenhouse/factory/warehouse production and two original CityLife workshop receipts with independently serialized owner barriers. Its declared harvest/arrival fixture is domain evidence. It does not substitute for the native route fixture.

Remaining proof boundaries are explicit:

- These four tests build a real original greenhouse within disposable GameTest structures. They do not commission the complete nineteen-site district beside a generated parking terminal.
- Bamboo regrowth here uses actual finite bone meal. The production controller never forces growth; an unattended-world growth-rate or throughput result is not claimed.
- A complete physical greenhouse-to-factory-to-warehouse-to-vehicle-to-workshop route, original employee handoffs, and a second process reopening that route require their dedicated native acceptance evidence.
- Sticks are the implemented construction source vertical. An iron/mining or complete construction-material source range is not implemented by these changes.
- Existing prices and payment rules are unchanged. At default discovered prices, two bamboo priced at two each become one stick priced at two, before wages. Warehouse resale has no distribution margin and native fares cost additional money. Finite repeated production and intake do not prove perpetual working-capital solvency.

No additional missing implementation step in the bounded bamboo-to-stick source path was identified in this review after the two native failures were fixed. The outstanding native route proofs and economic limits must remain visible in the overall regional-economy report.
