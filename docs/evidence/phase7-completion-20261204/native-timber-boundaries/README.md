# Native timber transaction boundaries — 2026-12-04

**Both existing focused timber cases passed on the reviewed test-only correction.**
Production harvesting, income and commerce code were unchanged. This component
replay does not replace the complete final-source native/rendered acceptance.

## Failure being corrected

Published `bc1e157a9327c97eef1dd521f00c843641f3f33e` (tree
`8e9f47892725e94642ad793888520031993d95a1`) ran 1128 modern native tests. Its sole
failure was `originalCollectorWalksChopsAndListsFiniteOriginalOak`, whose elapsed
work loop required the collector's wallet to remain exactly 999 gold.
The original failure recorded cycle 12 to 13, wallet 999 to 1049, daily salary 50,
one purchase, zero sales and no pending payments. Those operands are consistent
with native daily income; they do not instrument the precise donating handler.
The unchanged original CI XML is included as `original-ci-native.xml.gz`, with
original artifact hashes and the exact failure text in `original-ci-failure.json`.

## Test correction and preserved behavior

The corrected test verifies conservation at actual operation boundaries:

- The original axe purchase still debits exactly one gold. Its sole seller
  receipt retains exact UUID, owner, amount and reason; another real native
  player cannot claim it, the seller receives exactly one gold, and immediate
  replay fails without changing wallets or the ledger.
- Read-only observers bracket the original actor's natural `EntityTickEvent.Post`
  at HIGHEST and LOW. The NORMAL timber handler lies between them, while ordinary
  LOWEST commerce remains outside. Each matched event must retain the actual live
  body/profile/commerce owner, current worker wallet and complete immutable
  payments snapshot. All three permission-derived original output UUIDs must
  appear inside these brackets. Overlap or identity changes record a failure for
  `onEachTick`; the observers do not throw into native event dispatch.
- The blacksmith purchase captures the supplier's current wallet, checks the exact
  buyer debit and sole funded supplier payable, and preserves the original wood.
  Duplicate purchase uses the same `placeFixedPurchase` material primitive used
  by `autonomousBlacksmith`, rather than a weapon API that rejects materials on
  admission. Wrong-owner and replay checks also run against commerce recovered
  from the actual native save envelope and installed as the current owner.

The observers unregister after the original harvest/replacement-replay window,
before intentional callback/authority-replacement controls, and again safely
through cleanup. Native income between work events remains enabled. No native
clock, daily handler or wallet reset was added; the existing pre-purchase unfunded
fixture control remains unchanged. The wood check establishes the funded payable
and denied duplicate transfer, not a later unobserved Hunter-payment delivery.

## Exact local replay

Base source: `05bca927f8a2273a72740ee516536f84b2ea9be3`, tree
`1fb31532b4cc112c26d4de6c6d57ee1b1e6896f4`, plus only the included
`timber-boundary.patch`. Reviewed and executed test-source SHA256:
`632f56c8ef8e157b3a5c64321bac551e232024d02147134734445495668c4746`.
The source remained unchanged through the run. `source.json` and `receipt.json`
retain patch/class hashes; `review.json` records the independent review.

| Existing case | XML result | Paired native work events | Original outputs observed |
|---|---|---:|---:|
| `originalCollectorWalksChopsAndListsFiniteOriginalOak` | Passed, 6.286 s | 599 | 3 |
| `postHarvestCallbackSetupKeepsBusyNavigationDenialAndIsolatesNativeControls` | Passed, 6.345 s | 619 | 3 |

The exact XML has two cases and no failures, errors or skips. Gradle exited 0 after
97.817 seconds, with all native dimensions saved and a clean shutdown. Full pack,
city and transport runtimes were enabled. The original 20-minute process cap,
1000-tick GameTest limits, 950-tick loop cap, 100-tick replacement replay, actual
walking/chopping, no duplicate ground loot, three exact tool-wear increments,
source/owner protections and native callback/save controls were retained.

This focused run observed the initial native cycle 0 to 1 at elapsed tick 22 /
world tick 99 with the wallet unchanged at 999. **It did not reproduce a paid
salary increase.** The original CI income-related operands remain separate evidence.

`launch.json` records the exact command. The complete original local Gradle/native
logs are compressed without editing; `native-results.xml` is byte-for-byte native
output. `manifest.json` and `SHA256SUMS` retain provenance and checksums. No world
regions or runtime caches are bundled.
