# Combined regional economy verification — December 8, 2026

The integrated candidate passed **198 tests**, with zero failures, errors,
skips or aborts. The execution compiled 28 original project source/test files
frozen from local Git commit `7b2c436cc13fdf779abba0d093b6de9fa6482cce`.
Published code commit `94eb399e3137981241b8953dbead1799cff236b6` has the identical
content tree, `b6244132a184f0398b0af1c3a8cbdf0d8afb0806`.

The authenticated commit API supplies its own commit metadata, so the published
commit ID differs. The [publication source map](publication-source-map.json)
preserves both identities; original reports retain the actual execution source.
Subsequent publication changes contain documentation and evidence only.

## Executed coverage

| Coverage | Passed |
| --- | ---: |
| Food economy, local supply and replenishment regressions | 71 |
| Existing CityLife state and codec tests | 29 |
| Existing transport and payment tests | 57 |
| Business freight identity, booking, accounts, refunds and NBT persistence | 24 |
| Finite nonfood supply, replay, codec and legacy save compatibility | 17 |
| **Total** | **198** |

The run used real Java 21, Gson, JUnit and original Minecraft 1.21.1 NBT classes
from the successful original NeoForm mapping step. `TransportCodec` and
`NbtIo` were exercised through real compressed files. No production classes
were replaced with stubs. [manifest.json](manifest.json) records every compiled
file and dependency hash; [summary.json](summary.json), original commands,
compiler/test logs and JUnit XML are retained beside it.

This combined run verifies the merged code, including the business payer
methods and finite-goods receipts sharing `CityLifeState`. It checks repeated
finite replenishment, exact source and destination identity, original stock and
cash conservation, durable-evidence ordering in the domain policy, partial
offers, replay rejection, cancellation/refunds, aggregate invoice/fare funding,
and the prohibition on elapsed-time business freight arrival.

## Preserved failure evidence

The new legacy-save compatibility regression was run against the earlier
`CityLifeCodec` from local commit `703fc7a`: one test executed and failed because
an unused `finiteGoodsIntakes` field changed the legacy business field set.
The corrected writer omits that field until a real receipt exists; the same
focused case passed, and it is included in the 198-case integrated run.
Original before/after commands, file hashes, logs and XML are retained in
`legacy-save-before` and `legacy-save-after`.

The separate [freight verification](../regional-freight-foundation-20261208/verification.json)
preserves the failing aggregate-outflow regression. Separate invoice and fare
checks could each pass while their sum exhausted the original payment counter.
The corrected preflight checks their combined amount before debiting the fare.
Earlier supplier-selection and replenishment failures remain in the original
[replenishment verification](../regional-economy-20261208/README.md).

## Native and build boundary

This is selected original Java domain and NBT codec verification. It does not
establish a full Gradle/NeoForge build, physical regional delivery, game-process
restart, generated producers, native save durability or rendered acceptance.
The changed `CityLifeService` and `TransportService` adapters were inspected but
are outside this isolated compilation; their hashes are recorded explicitly.

The [local native setup record](../regional-native-setup-20261208/README.md)
preserves the exact earlier `6d4a2fa` checkout, verified dependencies and original
decompiler failures. Fifty original Python food evidence/tooling tests passed;
no addon compilation or native food case ran in that local attempt. The first
4 GiB decompiler exit was unexplained; the 1,536/2,048 MiB diagnostics reported
actual Java heap exhaustion. No dependency pins, source, build gates or
timeouts were changed.

Hosted push run `48178060461` on the earlier published head
`00ed7fe384f952b67d85d17e0c50f33e36057f64` subsequently completed its Windows
legacy-save-migration job, including original launcher compilation, actual
Minecraft processes and independent migration verification. The exact run/job
readback is retained in `hosted-base-windows-success.json`. This demonstrates
that the unchanged earlier runtime base can build and run in the hosted
environment; it does not validate the later regional contract additions or
replace the food acceptance jobs on the final published head.

## Implementation still required

The replenishment planner is connected to the existing Food runtime. The new
business freight booking and finite nonfood intake contracts are implemented
and tested, but their production source/terminal adapters are unregistered.
Physical origin and destination handoffs, original employee reservation,
recovery custody, qualified ticket retirement, generated producer commissioning
and recurring industrial/construction supply remain implementation work.
They must use the original owners and then pass combined native acceptance.

The existing 24-block local pilot and its disabled default remain intact.
This PR remains draft and does not claim complete regional-economy gameplay.
