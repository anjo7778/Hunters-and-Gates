# Windows4857 and Eyefffa source carry-forward inventory

This is a read-only integration inventory relative to PR head `0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b` and its actual test merge `d285f20293a1d60d08a8604749ab5467f4c59d6c`. It proposes no new behavior, branch or acceptance result.

## Exact source increment

The intended increment contains **16 paths: 15 Windows and one Eye**, comprising two production paths, thirteen GameTest paths and one client-test path. There are **10 replacements and six additions**, with no deletions. Diagnostic launch workflows and evidence paths are excluded.

| Full repository path | Operation from 0dba/D285 | Final Git blob |
|---|---|---|
| `addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCoreEscrowObservationMixin.java` | replacement | `6a4ac376ddc2f78cd6c999688727f267dbdba56c` |
| `addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCoreObservationPlugin.java` | replacement | `6c01e10fb00c79e44a663bc809554217785e98b8` |
| `addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCorePickupVerdictObservationMixin.java` | addition | `cb83f109aece0cb52f18f4237261f51cba0bf07b` |
| `addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeSocietyCoreCombatObservationGameTests.java` | addition | `ad6544cb9e897e73835369a9e3b25016a76a444c` |
| `addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeSocietyCoreDamageObservationGameTests.java` | addition | `5a8edbf6afb883758439fd82180f24b4938ef502` |
| `addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeSocietyCoreTargetObservationGameTests.java` | addition | `11f89db4f9526aaaffe936e50b771527a3ee7b2c` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeCoreCollectionObservation.java` | replacement | `8d8ade910ad0403b3910a8525416ce17e0cb0078` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeCoreDamageObservation.java` | addition | `b0844d2888d8368dca805f6834d5566b3deb6648` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGodAcquisitionGameTests.java` | replacement | `5f9da3bad81599cdb22eedc02c4ca8f818082c45` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java` | replacement | `64d51c6247e8d9c8aa1d693a2ba38b1505bb3107` |
| `addon/src/gameTest/resources/huntersgates.game_test.npc_core_damage_observation.mixins.json` | addition | `4542abe7e51b282355c8a795f489791f5776d9e8` |
| `addon/src/gameTest/resources/huntersgates.game_test.npc_core_observation.mixins.json` | replacement | `1dba1797d289c26eb2f5c06ebfc8e45c7b19ce6a` |
| `addon/src/gameTest/resources/META-INF/neoforge.mods.toml` | replacement | `7e4609bbd2c69f2168d57a42613038d75c277a75` |
| `addon/src/main/java/com/huntersandgates/equipment/NativeAegisDiscovery.java` | replacement | `0229838cde9385553927c0c0aaf21b98d04b918c` |
| `addon/src/main/java/com/huntersandgates/society/commerce/NpcAegisEscrow.java` | replacement | `88ff676aa52f446477830241311d58f84be0fd82` |
| `addon/src/clientTest/java/com/huntersandgates/families/sans/clienttest/SansEyeClientProbe.java` | replacement | `0116a784d3a0c4c74d2ac1681a4e3412a3799b88` |

Every final blob was rehashed and bound to the successful isolated source: Windows `4857e45f1824ae548264d21e647fef83b61490f2` or Eye `fffa432e3c01ecfe94c1ce3fc42331c6193a864b`. The inventory includes the earlier one-time original-drop placement, outboard candidate filter, corrected native damage receiver, full pickup guard, final local collection policy and cumulative passive observer wiring. Taking only the last two local-collection files would omit earlier changes in this tested chain.

## Baseline and main preservation

Fresh commit metadata shows 0dba and D285 share tree `86a2c743b6e956c8dd612bd84610eecc2d14b7ae`. D285's actual ordered parents are `86bfb6838065cc5703cf5fb989d1bc70b76e7c15` and 0dba. Seven narrow D285 directory reads independently confirm every intended baseline: ten identical existing files and six files absent in both. **There is no D285/0dba divergence among these 16 paths.**

The same narrow reads against exact current-main parent 86bfb expose seven pre-existing PR differences:

| Path | Main 86bfb | Accepted 0dba/D285 baseline |
|---|---|---|
| `addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCoreEscrowObservationMixin.java` | absent | `65f2254b408f835bf65c287b3cc448c08d25ad91` |
| `addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeCoreObservationPlugin.java` | absent | `9cb61fa5596b4a5410efefd5b277a2dbce3882b4` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeCoreCollectionObservation.java` | absent | `3930e3b19ee6dedc187b17809a4490cfa7ad3671` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGodAcquisitionGameTests.java` | `3dca49491454d409bcc5b5dd5992ac4e38af3210` | `c548a97404511d5f1ecc28c6c00846fc81d63260` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java` | `d2127de80e4be3e1dc246f82dfd9b61e5b025d8b` | `72762d42e0120b09d013023c5249879dd668b4c2` |
| `addon/src/gameTest/resources/huntersgates.game_test.npc_core_observation.mixins.json` | absent | `673b690ee1bdb02d38841e0441d2018bff1a0c00` |
| `addon/src/gameTest/resources/META-INF/neoforge.mods.toml` | `7534084bb8522e4c62baae45ae4e4ddaac99ca25` | `d77935f0d686ff0f1598fc3884906e591ee06212` |

The two production baselines and Eye baseline match main. All six new additions are absent in main as well. This source map augments the accepted PR baseline; it is not sufficient by itself to reconstruct that baseline on main. Final integration must retain the reviewed main/PR relationship and accepted dependencies rather than overwrite a current-main tree with an unreviewed partial selection.

## Protected behavior and wiring

The production guard reuses the complete original `npcCoreOwner` witness for the live, unissued original drop. It retains the default pickup delay and 20-tick native escrow cadence. Local collection retains squared distance≤4, LOS, exact authority, ledger/stack/lot checks and the original transaction. The live-target refusal remains before existing distant navigation; later idle procurement stays separate.

The NPC fixture retains its 4,000-tick post-discovery bound, 16,000-tick GameTest maximum and 240-second wall bound. It uses the same original actors, room, authored positions, reach, collision and LOS. Its existing clear/placement pair runs once at original-drop initialization. The outboard test is only a scalar candidate filter, not a proven native pickup envelope.

The final God fixture restores byte-for-byte to the existing 0dba lair-retention source when only its two passive damage callback lines are removed. The exact original boss identity, captured generation/seed/room/structure/bounds and prior retention behavior therefore remain inherited. Four unchanged core-authority/lair-retention support files are explicitly listed in the machine-readable inventory.

All observer hooks remain test-only and bounded. The existing genuine-NPC property gates them; target-setter and damage/final-verdict hooks retain their separate opt-ins. This inventory carries source/resource wiring without adding flags to canonical workflows. Observer omissions remain explicit, and a Post damage scalar is not a measured health delta.

The Eye file changes only the existing COMBAT_ONLY-on decoded-settings wait by requiring the current real steady draw before the one-time window begins. Its original 120-second step bound, all started-window samples/minima, continuous overlap, save/restore and strict predicates remain unchanged.

## Source overlap requiring later composition

Windows and Eye have no overlapping paths. The existing Modern diagnostic source does overlap at `addon/src/gameTest/resources/META-INF/neoforge.mods.toml`:

- Windows `7e4609bbd2c69f2168d57a42613038d75c277a75` is the exact `d77935f0d686ff0f1598fc3884906e591ee06212` baseline plus the NPC damage-observation mixin entry with requiredMods hunter_society/slrdungeons.
- Modern `a3eb0f69db23be0e835abec913ba980749c06288` is the same exact baseline plus the async-readiness mixin entry.

Applying either complete descriptor last would discard the other added entry. The inventory preserves both exact suffixes for a later reviewed composition; it does not author a combined descriptor. Modern diagnostic interpretation and any resulting source correction remain separate. Journey client-test resources do not overlap these Windows paths or the Eye probe; CI owns the separate Ferry/Journey source inventory.

## Evidence and limits

Windows isolated outcome `b28777367926aaeca7b617b2734a926161755b9f` and Eye outcome `2603ed340db3361af8e9ae7f2451fc1bcdd1b33f` bind the tested sources. The successful Windows run did not exercise its production pickup-denial guard; its pass does not supply that missing runtime case. Neither isolated result establishes the future combined source's qualification.

Twenty-eight narrow directory reads and 26 full source-body rehashes support this inventory; no large full-tree query, original log/ZIP request, ref operation, source edit or runtime execution occurred. No combined source commit is proposed by this package.
