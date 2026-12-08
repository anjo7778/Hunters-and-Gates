# Provisional successor source reconciliation — not qualified

Ordered source parents:
- Routing bridge PR #273: `e36925d4d5418ea7af5c63c8a8f5211088ff5106`, frozen tree `9886232dd2e331091ad9f6ce81faf91d9369c36f`.
- Newer Alpha.5 PR #275: `e0755649b1cef59c35c5ab5963cbc15c585ad6fc`.
- Shared prior Alpha.5: `e9c0964878d72c8fad230b2065c1ad5cb33cdf19`.

Of 33 paths changed by the newer Alpha.5 parent, 32 have no routing-side edits and are copied by their exact Git blob identifiers. The only overlap is `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedClientSmoke.java`. Reconcile the actual weighted NPC renderer witness and bounded skill inventory with existing optional SLR routing, Aura, original short-beam and source-bound capture code. Keep all ordinary non-Authority and eligible Monarch roots required; compare exact observed server/client native learned state. Preserve the two explicit ordinary Sans Judgment-signature denial/unlearned assertions and ordinary native player identity/level checks from #275. No changes to the original casting deadlines, combat or rendering predicates.

This source-only checkpoint is deliberately separate from both active PRs. Neither parent passed its complete acceptance matrix. The isolated Credits I/O, Aegis ticket and Barrage metadata diagnostic branches are NOT included: their native/runtime verification has not started. The three combined-routing blockers and the newer Alpha.5 packaging/client/journey failures remain unresolved. Do not publish or activate this candidate, use prior evidence as qualification, or merge into main. No managed pins or user worlds change. Fresh complete original Alpha.5 and SLR qualification is required after review and correction of remaining blockers.

## Exact copied blob inventory

- `87a04770a5f31e52a8758f9cf08c77f6585d843d`  `.github/workflows/powers.yml`
- `8f3fbdc3dc9e430d74d8ea635761fa55d878eef3`  `addon/src/clientTest/java/com/huntersandgates/test/client/NativeFerryBoardingPoseObservation.java`
- `e8b3cd046259a86148f8f2034efcc0179c9c11c3`  `addon/src/clientTest/java/com/huntersandgates/test/client/NativeNpcCasterClientProbe.java`
- `b6544f05adaa70cf1555cf4ff6f1e070ee0dfe2d`  `addon/src/clientTest/java/com/huntersandgates/test/client/NativeRailObserverTrace.java`
- `7a560584aab05e2b3671f495aef84ec52c2a6908`  `addon/src/clientTest/java/com/huntersandgates/test/client/NativeSocietyClientProbe.java`
- `a89f71e70dbb2819bfb3e38af2d2718a50a6ec99`  `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java`
- `3238a327c0d3e74c34121dbc32918c5d19cacfb5`  `addon/src/gameTest/java/com/huntersandgates/test/IronBodyDevelopmentGameTests.java`
- `a890a0ac509f2e0f5c1554fe887ca4e48cc88ff8`  `addon/src/gameTest/java/com/huntersandgates/test/NativeBudgetIntelligenceGameTests.java`
- `71dd9065577c71858ef95c52fd8e32b9c0176aae`  `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyMonarchCombatGameTests.java`
- `76b38886a7a797669cd239d4cc706e595f5763b5`  `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyNpcAegisAcquisitionGameTests.java`
- `d236a334160161b7f18fef64128699b089294967`  `addon/src/gameTest/java/com/huntersandgates/test/NpcNativeMotionObservation.java`
- `2900e99fe01530e79aae7272909aa7351946da11`  `addon/src/main/java/com/huntersandgates/equipment/EquipmentMarketValue.java`
- `95dc6e4fc1ebda5d566ed1dead75a6139a0fa940`  `addon/src/nativeTestSupport/java/com/huntersandgates/test/BoardingApproachPath.java`
- `ca2f69ae0e6349aa6ec3d88340af071513abf9a6`  `addon/src/test/java/com/huntersandgates/test/RailObserverHistoryTest.java`
- `bc6b02f0b5f42f77b6107a062159ba5a5ed5af23`  `addon/src/testSupport/java/com/huntersandgates/test/RailObserverHistory.java`
- `35f0e289dfac059ad557638f9176bfbe03c2c010`  `docs/verification/unified-20261207/candidate-fixes/README.md`
- `b79b7f17607ce966eaabe4a535987e1663f7a782`  `docs/verification/unified-20261207/candidate-fixes/equipment-catalog-type-witness.json`
- `e81fa98859895c99dab9db18ccf810bb8b093b6c`  `docs/verification/unified-20261207/candidate-fixes/equipment-catalog-type-witness.md`
- `1e554097c79dd1a707dd7f577b30d1481a730fe6`  `docs/verification/unified-20261207/candidate-fixes/iron-counter-f1-unreproduced.json`
- `5374b06551ea2a78df6f4015a91107199a85f18f`  `docs/verification/unified-20261207/candidate-fixes/iron-counter-retention-controls.json`
- `30281c7f89e3b87bbb20e2c86b3ddfe2ed2bfd29`  `docs/verification/unified-20261207/candidate-fixes/native-budget-workload-observation.json`
- `671d54e675b6fdc1f387f894493028bfcde91e41`  `docs/verification/unified-20261207/candidate-fixes/native-budget-workload-observation.md`
- `cc9ad093d146c9baf4c26adf1f1cfc147be14042`  `docs/verification/unified-20261207/candidate-fixes/npc-caster-hosted-failure.json`
- `51709aa8bae95f5a0c27aa4cf1b3a42c19fabfb2`  `docs/verification/unified-20261207/candidate-fixes/npc-caster-renderer-correction.json`
- `7f9fa8d0280850ab246519dd9ed5029347750465`  `docs/verification/unified-20261207/candidate-fixes/npc-native-input.json`
- `448ef0c8243f5743170e7d96b79d2b5f11b4d7e8`  `docs/verification/unified-20261207/candidate-fixes/rail-observation-retention.json`
- `c13aae15e2c0978df9f1803ad71219361c65ac2a`  `docs/verification/unified-20261207/candidate-fixes/rail-support-recovery.json`
- `8ed0d0151251595451c24a037b64f62ffa3bd9a8`  `docs/verification/unified-20261207/candidate-fixes/reviewed-client-source-equivalence.json`
- `bb262ce12824c490ebdf1cae2af0b9a63569c38a`  `docs/verification/unified-20261207/candidate-fixes/sans-native-sync.json`
- `b1b719bd9f5fcd2f173e91fc58572b3fafe12a13`  `docs/verification/unified-20261207/candidate-fixes/unpaid-iron-readiness.json`
- `ea6ac49ad237faf33050fb855b412900a471c135`  `docs/verification/unified-20261207/candidate-fixes/winter-native-pulse-diagnostics.json`
- `79c733923d811f20caad6bd07fb72036021bdb7d`  `docs/verification/unified-20261207/candidate-fixes/winter-native-pulse-diagnostics.md`
