# Combined review-only repair candidate

Base: `e0755649b1cef59c35c5ab5963cbc15c585ad6fc`, tree `fb7351518fae5744e1ed76a8b3e821f22da21f71`, PR #275. Four isolated single-commit donor ranges were checked for unique, nonoverlapping path sets. For each transport donor path the current target blob exactly matches the donor's original parent blob before copying. The benchmark and gallery donors directly descend from the current target. All 17 changed blobs are copied by exact SHA, with no whole-branch merge or unrelated source replacement.

| Path | Donor commit | Exact new blob |
| --- | --- | --- |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeTransportOwnershipGameTests.java` | `970a73951024e39e3e491b7ad85f07a935bd60d5` | `b7bd67ba33beed23aeaa0d1a5ec78d2f3e2468b6` |
| `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernRoadJourneys.java` | `086cc504761fe3fd66934424a973cb1948b187d3` | `cc3ea03ccf08ed390c6580f18937330fee4e64da` |
| `addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyIntegrationDiagnosticsGameTests.java` | `086cc504761fe3fd66934424a973cb1948b187d3` | `6527599bc94f51409a0706fa52660c72ca56d0c9` |
| `addon/src/main/java/com/huntersandgates/society/SocietyServices.java` | `086cc504761fe3fd66934424a973cb1948b187d3` | `05d1d1437b4045bb87954cb233edd3e61f19a1f5` |
| `addon/src/main/java/com/huntersandgates/transport/service/TransportDiagnostics.java` | `086cc504761fe3fd66934424a973cb1948b187d3` | `a76cea18aa45447a4460f44a02636a604a4bb431` |
| `addon/src/main/java/com/huntersandgates/transport/service/VehicleRecoveryService.java` | `086cc504761fe3fd66934424a973cb1948b187d3` | `ae0099b2687736528f979ba6541ab10ff7da5334` |
| `addon/src/main/java/com/huntersandgates/transport/vehicle/RoadTrafficServer.java` | `086cc504761fe3fd66934424a973cb1948b187d3` | `b257d91a6bb322d09145093440c494aaecb69a36` |
| `addon/src/test/java/com/huntersandgates/transport/service/TransportDiagnosticsTest.java` | `086cc504761fe3fd66934424a973cb1948b187d3` | `1f6ea0d37466655d23db49b2cd4a0b3e714f4c4b` |
| `tests/test_native_benchmark_log.py` | `93ed462338c329afcb1ed2ed7f8c84cd1aea224f` | `ae2f0112312b50587e03deaac6f3140eccbdd5cb` |
| `tests/test_phase8_simulation_evidence.py` | `93ed462338c329afcb1ed2ed7f8c84cd1aea224f` | `b8505562eaa7c196d4433fbe8d49dfe5988f8731` |
| `tests/test_society_evidence.py` | `93ed462338c329afcb1ed2ed7f8c84cd1aea224f` | `adac11bf40d3448c190cf1afed8a67747ec1b169` |
| `tools/collect_addon_results.py` | `93ed462338c329afcb1ed2ed7f8c84cd1aea224f` | `43b18f53b74c5d5774a6c362fb0a496ca9bd4ac5` |
| `tools/native_benchmark_log.py` | `93ed462338c329afcb1ed2ed7f8c84cd1aea224f` | `37498fa417beb6d041ff9975347829d21ea40dd2` |
| `tools/phase8_simulation_evidence.py` | `93ed462338c329afcb1ed2ed7f8c84cd1aea224f` | `cc5226aa21ba5bcff85a6f81ac0bb1bd345aa8c1` |
| `tools/publish_power_release.py` | `93ed462338c329afcb1ed2ed7f8c84cd1aea224f` | `ac9a2e82cab5512a18fd0e87fa44bb47cf8d5837` |
| `addon/src/clientTest/java/com/huntersandgates/test/client/RenderedClientSmoke.java` | `e8f70b2e25f5760087e9234827c28b7840b2d8c5` | `ef085e6257b93a7b73ce9c736aaa57b799a4b79c` |
| `docs/verification/unified-20261207/candidate-fixes/gallery-status-particle-isolation.md` | `e8f70b2e25f5760087e9234827c28b7840b2d8c5` | `0df5db15101f177538562be1db723bdcf099964b` |

The new gallery fixture is uncompiled, and the full packaging correction has not run its repository-level regressions. The transport corrections retain their earlier focused evidence only. This object is not a published branch or acceptance candidate until the owner advances the appropriate draft using an expected-head check and completes all existing source-bound gates. Retain all 35 execution leaves, 12 groups and 141 critical steps. No historical result is reclassified. No CI dispatch, merge, release, active pack pin, save or Dev006 modification. Newer independent Monarch, routing, city and Phase 7 lanes are not silently included.
