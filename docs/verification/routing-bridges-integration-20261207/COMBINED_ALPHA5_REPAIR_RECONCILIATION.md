# Combined Alpha.5 repair and SLR routing review source

This is a detached, uncompiled two-parent review candidate, not a passing or active release. Ordered parents: `8fe7567fa13d4143ae6332b9ff07ec2d908efaf4` (repaired Alpha.5 review source) and `e36925d4d5418ea7af5c63c8a8f5211088ff5106` (PR #273 routing bridge candidate). Common ancestor `e9c0964878d72c8fad230b2065c1ad5cb33cdf19`. Original active PR #275 remains on e0755649; PR #273 remains untouched.

## Exact source reconciliation

Complete untruncated recursive Git trees: common 7,064 file objects; Alpha.5 7,085; routing 7,171. Since the common ancestor, Alpha.5 changed 50 paths and routing changed 128. Only two paths overlap. No deleted paths or mode changes. Start from the exact routing tree, retain all 126 routing-only changes, copy all 48 Alpha.5-only objects using their exact SHA and mode, reconcile the two overlapping sources, and add this provenance map.

- RenderedClientSmoke: retain routing's reversible physical shelter and detached observer instead of the earlier visible-status-effect removal experiment in e8f70b2e. Native weather, Aura and status-effect state continue normally; no original pixel thresholds, timeouts, or geometry counts are relaxed. Restore the Alpha.5 exact tracked NPC caster gesture probe and original readiness before native cast; retain routing's observed server/client native learned-state checks for all ordinary and eligible Monarch roots. Preserve the exact two Judgment signatures and ordinary restored Sans identity/level/denial checks, plus bounded server/client inventory diagnostics. These are source-level fixture corrections; no new runtime result.
- publish_power_release: retain routing's original owned mixin configuration/provider conditions/class inspection and Alpha.5's independent full-log benchmark recapture and equality checks. Both remain fail-closed.
- The old gallery status-particle document describes its original independent experimental commit only; the merged successor uses routing's non-mutating shelter/observer, not that experiment.
- All other Alpha.5 changes copied exactly; no unrelated source replacement, no main/PR branch updates or new CI invocation. Full Powers inventory (35 execution leaves, 12 groups, 141 critical steps), independent compatibility, separate packaged native qualification and original complete 11-job SLR qualification remain required on this exact combined source. No earlier pass carries forward. City, Phase 7 and newer Monarch owner lanes are not silently merged. No releases, active pack pins, Dev006 or player saves changed.

## Copied Alpha.5-only paths

| Path | Exact SHA | Mode |
| --- | --- | --- |
| `.github/workflows/powers.yml` | `87a04770a5f31e52a8758f9cf08c77f6585d843d` | `100644` |
| `addon/src/clientTest/java/com/huntersandgates/test/client/NativeFerryBoardingPoseObservation.java` | `8f3fbdc3dc9e430d74d8ea635761fa55d878eef3` | `100644` |
| `addon/src/clientTest/java/com/huntersandgates/test/client/NativeNpcCasterClientProbe.java` | `e8b3cd046259a86148f8f2034efcc0179c9c11c3` | `100644` |
| `addon/src/clientTest/java/com/huntersandgates/test/client/NativeRailObserverTrace.java` | `b6544f05adaa70cf1555cf4ff6f1e070ee0dfe2d` | `100644` |
| `addon/src/clientTest/java/com/huntersandgates/test/client/NativeSocietyClientProbe.java` | `7a560584aab05e2b3671f495aef84ec52c2a6908` | `100644` |
| `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernRoadJourneys.java` | `cc3ea03ccf08ed390c6580f18937330fee4e64da` | `100644` |
| `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java` | `a89f71e70dbb2819bfb3e38af2d2718a50a6ec99` | `100644` |
| `addon/src/gameTest/java/com/huntersandgates/test/IronBodyDevelopmentGameTests.java` | `3238a327c0d3e74c34121dbc32918c5d19cacfb5` | `100644` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeBudgetIntelligenceGameTests.java` | `a890a0ac509f2e0f5c1554fe887ca4e48cc88ff8` | `100644` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyIntegrationDiagnosticsGameTests.java` | `6527599bc94f51409a0706fa52660c72ca56d0c9` | `100644` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyMonarchCombatGameTests.java` | `71dd9065577c71858ef95c52fd8e32b9c0176aae` | `100644` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java` | `76b38886a7a797669cd239d4cc706e595f5763b5` | `100644` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeTransportOwnershipGameTests.java` | `b7bd67ba33beed23aeaa0d1a5ec78d2f3e2468b6` | `100644` |
| `addon/src/gameTest/java/com/huntersandgates/test/NpcNativeMotionObservation.java` | `d236a334160161b7f18fef64128699b089294967` | `100644` |
| `addon/src/main/java/com/huntersandgates/equipment/EquipmentMarketValue.java` | `2900e99fe01530e79aae7272909aa7351946da11` | `100644` |
| `addon/src/main/java/com/huntersandgates/society/SocietyServices.java` | `05d1d1437b4045bb87954cb233edd3e61f19a1f5` | `100644` |
| `addon/src/main/java/com/huntersandgates/transport/service/TransportDiagnostics.java` | `a76cea18aa45447a4460f44a02636a604a4bb431` | `100644` |
| `addon/src/main/java/com/huntersandgates/transport/service/VehicleRecoveryService.java` | `ae0099b2687736528f979ba6541ab10ff7da5334` | `100644` |
| `addon/src/main/java/com/huntersandgates/transport/vehicle/RoadTrafficServer.java` | `b257d91a6bb322d09145093440c494aaecb69a36` | `100644` |
| `addon/src/nativeTestSupport/java/com/huntersandgates/test/BoardingApproachPath.java` | `95dc6e4fc1ebda5d566ed1dead75a6139a0fa940` | `100644` |
| `addon/src/test/java/com/huntersandgates/test/RailObserverHistoryTest.java` | `ca2f69ae0e6349aa6ec3d88340af071513abf9a6` | `100644` |
| `addon/src/test/java/com/huntersandgates/transport/service/TransportDiagnosticsTest.java` | `1f6ea0d37466655d23db49b2cd4a0b3e714f4c4b` | `100644` |
| `addon/src/testSupport/java/com/huntersandgates/test/RailObserverHistory.java` | `bc6b02f0b5f42f77b6107a062159ba5a5ed5af23` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/README.md` | `35f0e289dfac059ad557638f9176bfbe03c2c010` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/combined-detached-repair-map.md` | `6392b3b74f47c86910622f555eb82d742e3a8702` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/equipment-catalog-type-witness.json` | `b79b7f17607ce966eaabe4a535987e1663f7a782` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/equipment-catalog-type-witness.md` | `e81fa98859895c99dab9db18ccf810bb8b093b6c` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/gallery-status-particle-isolation.md` | `0df5db15101f177538562be1db723bdcf099964b` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/iron-counter-f1-unreproduced.json` | `1e554097c79dd1a707dd7f577b30d1481a730fe6` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/iron-counter-retention-controls.json` | `5374b06551ea2a78df6f4015a91107199a85f18f` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/native-budget-workload-observation.json` | `30281c7f89e3b87bbb20e2c86b3ddfe2ed2bfd29` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/native-budget-workload-observation.md` | `671d54e675b6fdc1f387f894493028bfcde91e41` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/npc-caster-hosted-failure.json` | `cc9ad093d146c9baf4c26adf1f1cfc147be14042` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/npc-caster-renderer-correction.json` | `51709aa8bae95f5a0c27aa4cf1b3a42c19fabfb2` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/npc-native-input.json` | `7f9fa8d0280850ab246519dd9ed5029347750465` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/rail-observation-retention.json` | `448ef0c8243f5743170e7d96b79d2b5f11b4d7e8` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/rail-support-recovery.json` | `c13aae15e2c0978df9f1803ad71219361c65ac2a` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/reviewed-client-source-equivalence.json` | `8ed0d0151251595451c24a037b64f62ffa3bd9a8` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/sans-native-sync.json` | `bb262ce12824c490ebdf1cae2af0b9a63569c38a` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/unpaid-iron-readiness.json` | `b1b719bd9f5fcd2f173e91fc58572b3fafe12a13` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/winter-native-pulse-diagnostics.json` | `ea6ac49ad237faf33050fb855b412900a471c135` | `100644` |
| `docs/verification/unified-20261207/candidate-fixes/winter-native-pulse-diagnostics.md` | `79c733923d811f20caad6bd07fb72036021bdb7d` | `100644` |
| `tests/test_native_benchmark_log.py` | `ae2f0112312b50587e03deaac6f3140eccbdd5cb` | `100644` |
| `tests/test_phase8_simulation_evidence.py` | `b8505562eaa7c196d4433fbe8d49dfe5988f8731` | `100644` |
| `tests/test_society_evidence.py` | `adac11bf40d3448c190cf1afed8a67747ec1b169` | `100644` |
| `tools/collect_addon_results.py` | `43b18f53b74c5d5774a6c362fb0a496ca9bd4ac5` | `100644` |
| `tools/native_benchmark_log.py` | `37498fa417beb6d041ff9975347829d21ea40dd2` | `100644` |
| `tools/phase8_simulation_evidence.py` | `cc5226aa21ba5bcff85a6f81ac0bb1bd345aa8c1` | `100644` |

Compilation and all current-source regression and hosted qualification remain pending. Review any source interaction beyond the two syntactically overlapping files, including renderer/provider and native saved-data interactions, before advancing a single coordinated draft.
