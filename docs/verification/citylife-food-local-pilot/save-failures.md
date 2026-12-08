# City food: actual native save failures and ordinary retry

**Four native cases passed, covering reservation, source readiness, receiver intake and supplier acknowledgement.** Each case caused two real temporary-file creation failures in the original native writer, preserved both previous primary files and then recovered through the existing mapped settlement visit. Every case completed one eight-loaf delivery with one 32-Credit payment and conserved **1,001,100 Credits**.

This continuation of draft PR #301 is based on `60c6eb788c10548dd23f230586fdbd39e3a3d96e`. It adds opt-in native tests, an independent artifact verifier, rejection controls and a Linux CI job. Production ledger, scheduler, movement and enrollment behavior is unchanged. The local pilot remains disabled by default.

## The failure that was actually injected

Each case creates its own isolated `DimensionDataStorage` with the original `FoodSavedData` and transformed native `HunterSocietySavedData`. It saves the funded, finite-stock baseline normally, then removes only directory write permissions. Both existing primary files remain distinct, regular, readable and writable: their native file-force and independent primary-read preconditions still succeed.

A real `Files.createTempFile` canary must receive `AccessDeniedException`. The subsequent original settlement call reaches the intended live transition and invokes its original writer. Food's NeoForge `IOUtilities.atomicWrite` and Society's existing `AtomicSocietySave.write` then encounter the same real directory denial while creating their sibling temporary files. A passive log observer requires the actual exception, exact target path and original writer stack. It does not replace a save method, owner, file provider or result.

The test waits for queued native IO while permission remains denied. It repeats the save attempt under the same denial, requires another actual writer exception, and verifies that neither primary changed. The changed owner remains dirty for retry; the other owner remains clean. A repeated failure cannot reserve more cargo, debit the receiver again or credit the supplier again.

| Failed save | Source live / primary | Receiver live / primary |
| --- | --- | --- |
| reservation | RESERVED / NOT_RESERVED | NOT_APPLIED / NOT_APPLIED |
| ready | READY / RESERVED | NOT_APPLIED / NOT_APPLIED |
| receiver | READY / READY | APPLIED / NOT_APPLIED |
| ack | RETIRED / READY | APPLIED / APPLIED |

`READY` means the existing shipment has reached the declared component arrival. `RETIRED` means the supplier has recorded the exact paid acknowledgement and removed the cargo. These paired observations establish the intended memory-versus-disk windows; a call that merely returns `BLOCKED` cannot pass.

## Recovery through the existing owner path

Nested `finally` cleanup drains native IO, restores the exact original directory permissions and detaches the passive observer. The executed directories returned to **0755**. The ordinary `NativeCitySupplySettlement.visitMapped` call then persists the same existing transition. Both decoded primaries must equal the complete live domains; the opposite primary and both live encodings must remain unchanged by this repair.

Reservation, already-applied receiver and supplier-acknowledgement repairs run with the route closed and a driver predicate that fails if queried. The source-READY repair retains the current operational-route requirement. These assertions prevent a repair visit from silently depending on a newly eligible driver or admitting another shipment.

Each case then completes the original transaction, observes the exact saved receipt and acknowledgement, and repeats both the completed observation and a closed-route visit. Neither owner file nor live domain changes, and no second shipment is admitted.

| Observation, per case | Saved baseline | Completed and saved |
| --- | ---: | ---: |
| Source bread | 16 | 8 |
| Shop bread | 16 | 24 |
| Source balance | 998 | 1,030 |
| Driver balance | 102 | 102 |
| Food accounts | 1,100 | 1,132 |
| City accounts | 1,000,000 | 999,968 |
| External food payment | 0 | 32 Credits |
| Completed delivery / source ACK | 0 / 0 | 1 / 1 |
| Pending shipment / supplier invoice | None | None |

While the receiver has paid but the source has not yet acknowledged, the exact 32-Credit invoice accounts for the temporary cross-owner balance gap. The matching eight-unit in-flight cargo is counted once when reconciling goods. Final actual account balances sum to **1,001,100**, and final source/shop bread sums to **32**.

## Actual artifacts and independent gate

The successful execution used **Linux/ext4, Temurin 21.0.13.1+2-LTS, Minecraft 1.21.1 and NeoForge 21.1.259**, with the existing Society/builtin-currency baseline profile and a 1536 MiB server heap. It completed compilation and native execution with exit zero: exactly **four passing native XML cases**, no failures, errors or skips. All **3,410 recorded runtime source inputs** remained unchanged during the run.

There are six snapshots per phase: baseline, pre-failure, failed, repeated, repaired and completed. The retained originals contain **48 native NBT owner snapshots**, **48 live JSON encodings**, eight original exception logs, final primary files and the four raw native reports. The independent Python gate decodes every snapshot and checks receipts, source manifests, positions, cargo, balances, owner envelopes, dirty state, actual writer exceptions, permission restoration, exact repair and replay. It accepted the copied original artifact.

The **15 evidence-control tests** also passed. They reject missing/extra/duplicate/failed/skipped native cases; altered source or runtime identity; corrupt, oversized or linked evidence; modified receipts, ACKs, positions, stock, cargo and balances even with updated hashes; changed failed/repeated/repair files; substituted writer logs; false permission/read/force evidence; and changed completed replay. These synthetic tests qualify the evidence reader, not native gameplay.

Original reports are copied without alteration: [reservation](save-failures-native-reservation.json), [source READY](save-failures-native-ready.json), [receiver](save-failures-native-receiver.json) and [supplier ACK](save-failures-native-ack.json). They retain `source_sha: local`. The [validation record](save-failures-validation.json) binds the runtime source and compiled classes, final verifier/test source identities, exact commands, every retained file hash and earlier failed attempt. It does not substitute a future commit for the original source marker.

## Earlier setup correction

The first execution compiled and selected all four intended cases, but each stopped before failure injection. The fixture expected source/driver balances of 1,000/100 after tick zero. The actual original saved Food records already contained the normal **2-Credit wage**, giving **998/102** and employment paid through tick 1200. The assignment's `0, 0` arguments are schedule bounds, not a zero wage.

The corrected test preserves this ordinary wage behavior, records its exact before/after transfer, and requires the resulting balances. The first execution remains recorded as four setup failures; none is counted as a save-failure pass.

## Reproduction and remaining scope

Use a disposable Linux checkout with Java 21 and an unprivileged user on a filesystem that enforces POSIX directory permissions. Evidence directories must be new; retain prior output before repeating a run.

```bash
python tools/fetch_addon_dependencies.py --full-pack
cd addon
GITHUB_SHA="$(git rev-parse HEAD)" \
JAVA_TOOL_OPTIONS='-Dhuntersgates.cityFoodSaveFailures=true -Xmx1536m -XX:ActiveProcessorCount=2' \
./gradlew --no-daemon --max-workers=2 -Dorg.gradle.jvmargs=-Xmx768m \
  -PfullPackRuntime=true -PcurrencyBackend=builtin \
  '-PgameTestFilter=^huntersgates:city_food_save_failure_(reservation|ready|receiver|ack)$' \
  runGameTestServer
cd ..
python tools/verify_city_food_save_failures.py \
  --root addon/build/gametest-world/city-food-save-failures \
  --xml addon/build/gametest-world/gametest-results.xml \
  --source "$(git rev-parse HEAD)" --require-os Linux \
  --output test-results/city-food-save-failures/verified.json
```

Use the commit marker only for an unchanged committed checkout. Local diagnostic execution such as the recorded run leaves `GITHUB_SHA` unset and omits the verifier's `--source` argument. Privileged users, unsupported providers, zero selected tests and missing exception evidence fail qualification instead of producing a skipped pass.

This proves **temporary-file creation denial and same-process retry** through original native owners. Mapping and arrival are declared component inputs. Interrupted writes, disk exhaustion, power loss, process interruption during failed saves, other providers, generated retail and performance remain separate work. The preceding [published checkpoint-restart CI](checkpoint-restart-ci.md) supplies its own independent two-JVM full-checkpoint proof. [Generated-city supply scope](generated-supply-scope.md) identifies the additional retail contract and placement work; this increment does not activate either.
