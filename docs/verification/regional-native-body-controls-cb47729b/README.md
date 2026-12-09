# Actual native body lifecycle controls at cb47729b

**Both required native component tests passed, and the server exited normally**, on clean original source `cb47729bdef77cef3e9dde60d8e9e24e88f5f0cb`. The exact selected invocation took 62.039 seconds including build/startup/shutdown. The final native XML has two cases and no failures, errors or skips.

The existing diagnostic selector chose the two explicit original test method names from 1,267 available native tests. The original class/runtime isolation check, pinned dependencies, native game-test framework and test deadlines were unchanged. This was a selected component run, not the complete native acceptance suite.

| Required case | Actual native behavior exercised |
| --- | --- |
| `reservedReceiverRepublishesOnlyItsSavedObservedCellAndNeverDuplicatesHiddenBodies` | Original CityLife view publication, native HIDDEN/reveal and UUID release, actual Food/Society codec replay, missing/blocked saved-cell and visibility/health/density refusals, same-UUID republication only at the observed cell, preserved money and cargo. |
| `hiddenOriginalVehicleCannotErasePendingRegionalRecoveryOrQualifyAsAbsent` | Actual registered Automobile, native HIDDEN/reveal/unload, same-UUID lookalike refusal, exact pending recovery snapshot retention, chest contents and original codecs. Actual native destruction drops exactly seven named diamonds and leaves a WRECKED empty snapshot, preventing recovery of those same dropped contents. |

The fixtures explicitly supply original employment/reservation and pending recovery records using the existing controlled CityLife/Transport test owners. They establish body lifecycle, inventory and owner-preservation behavior. They do not establish native generated premises, actual funded pickup, independent primary filesystem ordering, a driven regional route, a tow or a cold process reopen. The separate checkpoint-reconciliation controls added later are not included in this source or result.

## Preserved earlier attempts

The first attempt at `d0b938bc` used holder class names in the diagnostic filter. Native test identities are method names, so the selector correctly refused an empty selection before any addon test ran. The launcher returned zero despite that startup failure; no native XML existed, and it is recorded as a failed selection. Unrelated Wukong subproject tests in that invocation do not qualify these controls.

The first correctly selected `cb47729b` process passed both assertions and wrote its two-case XML, then stopped progressing during `MinecraftServer` shutdown at `Saving worlds`. After approximately eleven minutes, the process was interrupted (session exit 130). Its source, command, complete captured log and pre-interruption XML/observation are retained. It is an incomplete process run, not a successful shutdown.

The successful invocation used a fresh disposable test world on the **same unchanged source**. The earlier world was retained separately. A read-only monitor was prepared to collect JDK thread dumps if shutdown remained unfinished for 60 seconds after all tests completed. Shutdown finished normally, so the diagnostic threshold never triggered and the process was not interrupted. No fixture, production behavior, test selection count or native acceptance deadline was changed to obtain the pass.

The initial hang remains unexplained. Static inspection locates the logged interval before normal chunk saving, but no thread dump exists from the hung process; the evidence does not prove an entity-section defect, a particular generation deadlock or a resolved general shutdown issue.

The source manifest records all original source/resource hashes and pinned runtime identities. Individual payload checksums are in `sha256.json`. The passing XML and full log, rather than Gradle's success line alone, establish this result.
