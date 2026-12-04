# Phase 4 food and Credits integration

## Source and release boundary

The user authorized integration after raising the risk of changing Phase 4's
existing payment system. This candidate reconciles:

| Component | Source |
| --- | --- |
| Current published Sans baseline | `d720e76bd64d4cbbfe2e4fda9c7fdd85fd1d8cee` |
| Latest Phase 4 candidate at reconciliation | `0eaeff5456563bf853feda9d4f492ae1a74ffce8` — PR #52, including current main, deferred-combat cleanup, native return safety coverage and read-only travel diagnostics |
| Completed isolated food/Credits source | `cd81a5cf1149fa64b028465dae60c226738b3818` — draft PR #192 |
| Combined development branch | `integration/phase4-food-credits-20261203` |
| Combined addon candidate | `0.6.0-alpha.3` |

Phase 4's independently running branch and acceptance results are preserved.
Its alpha.2 release candidate remains separate. Published Sans alpha.1 is
immutable. The combined alpha.3 candidate must pass its own native/rendered
acceptance before publication and installed-pack activation. No prior isolated
food result or Phase 4 result certifies the combined source.

## Why the earlier draft could not be installed unchanged

The isolated draft globally intercepted Hunter Society's `PlayerGuildFunds`
without preserving the original wallet mode. Existing worlds could therefore
read zero in a newly introduced Credits account even when they had native Gold.
Disabling food or omitting Lightman did not remove those payment hooks. Its old
baseline also did not contain the latest Phase 4 transport implementation.

The integration changes this boundary rather than converting existing balances:

- Production backend configuration defaults to `preserve`.
- An existing unmarked save retains the original native Gold wallet, fractions,
  pending payments and prices; a marked save retains its exact saved authority.
- The native creation screen defaults a genuinely new world to Credits, using
  the actual Lightman personal bank if installed or built-in Credits otherwise.
  Classic Gold remains selectable.
- An owner/path-bound one-shot creation handoff installs that selection before
  the new overworld is initialized. Loading an existing world cannot reuse it.
- Explicit configuration mismatches, corrupt state or unavailable banks pause
  payments without changing ownership or falling back to private System Gold.
- Public labels follow the saved authority, including when payments are paused.
  Client display synchronization never grants payment authority.

The complete behavior, configuration and payment contract are in
[PHASE419_CURRENCY.md](PHASE419_CURRENCY.md).

## Reconciled Phase 4 behavior

Current main's Sans combat and native staff provider remain included. The latest
Phase 4 training commit notification runs only after a funded native commit;
deferred combat cleanup remains scoped to the retired session. Both original
native and rendered assertion inventories are retained. Existing rendered
fixtures explicitly select legacy currency when they create their disposable
worlds so the new default cannot rewrite their original Gold expectations.

The latest Phase 4 follow-up keeps the native return destination inside its
authored arena, adds an actually obstructed-return negative and preserves every
original return/health/ownership assertion. Its added travel diagnostics observe
native ticking without changing vehicle movement, chunk loading or journey
limits. Its source and component evidence remain recorded in
[the Phase 4 follow-up](PHASE4_A24D_FAILURE_FOLLOWUP.md); the combined food source
must still pass its own complete matrix.

The combined payment audit adds bounded failure handling for real Phase 4
services. Vehicle seller capacity is checked before buyer debit, and an unexpected
recipient rejection leaves ownership unchanged with a recoverable refund claim.
Refund/revision capacity and private-air charter mutations are preflighted before
payment. Original successful fare, lease, deed, inventory and ownership behavior
remains unchanged.

## Required acceptance

| Gate | What it establishes |
| --- | --- |
| Existing powers/staff/city/modern matrix | Current main and Phase 4 behavior, original native assertions, complete paid travel, generation-order controls, save/rejoin and rendered captures. |
| Full legacy native profile with Lightman installed | The original Gold tests still run against the real native wallet. A separate witness preserves fractional Gold and an independent bank balance, with no numeric mirror. |
| Bank with and without Society | Actual pinned bank ownership, finite public transactions, private Gold separation, correct failure behavior and source-bound native evidence. |
| Bank with city and native transport | Five native cases cover stock/items/property/lease, paid tickets and exactly-once refunds after native save/load, vehicle purchase/rental/capacity rejection, refund exhaustion and charter exhaustion. |
| Food present/absent profiles | Actual supported ingredients/equipment, finite food stocks, agriculture, workers, courier and diner ownership, persistence and optional-mod absence. |
| Rendered Credits creation/purchase/rejoin | Native selector clicks, genuine fresh-world owner/path, production-created authority before fixture funding, actual item/price change, private Gold preservation and same saved authority after rejoin. |
| Installed release and Windows delivery | The published JAR and exact external food/currency dependencies actually install, boot, save, update, roll back and repair while preserving saves and personal settings. |

The food and currency workflows are reusable required dependencies of the powers
publication job. Strict verifiers discover annotated methods from the current
source and reject missing/duplicate/skipped cases, stale source hashes, altered
private Gold, changed bank pins and contradictory authority evidence. The
rendered food/currency contract has 46 ordered checks and seven original captures.
Original journey time budgets and assertion predicates have not been relaxed.

The combined run on `cab50a7d` recorded one native residence-preparation failure
among 877 cases: the unpaced GameTest server exhausted 240 readiness polls in
2.026 seconds, before the hidden-civilian UUID assertions ran. The shared fixture
now services queued native work for a bounded normal 50 ms tick slice while
readiness is pending, then returns for the ordinary entity-manager tick to
consume completed IO. It checks all required chunks and releases only its own
tickets. The 240-poll, 260-test-tick and 35-minute workflow limits and every
gameplay assertion remain unchanged; pending-chunk diagnostics identify any
remaining loading or ticking failure. This correction requires fresh combined
native/rendered acceptance; the earlier partial success is not a release pass.

### Local observations before the hosted integration run

The reconciled main/client/focused-native source sets compile. The focused build
passed 745 JUnit cases in 155 reports with zero failures, errors or skips. The
preceding complete repository run passed 753 Python cases; subsequent source
reconciliation and delivery changes require the final repository run again.
Canonical asset generation has no uncommitted generated drift, and 104 licensed
asset records/notices pass their verifier. These observations are source-build
and tooling evidence, not a claim of completed combined native gameplay or
rendered acceptance. Exact final-source CI results must be recorded separately.

## Food and delivery scope

The source supplies all ten food subphases described in
[the food implementation](PHASE419_FOOD_ECONOMY.md). Nineteen original premises
include production sites, distribution, all fourteen requested business types,
physical staff, finite stocks and autonomous eating/commerce. Food/hunger
settings remain explicit; Relaxed is the recommended hunger selection.

Food districts are commissioned by the world owner. Normal Phase 4 city generation
does not yet place a food district automatically. Loaded agriculture/animals and
courier travel retain physical requirements; offscreen processing remains bounded
by owned ingredients and saved permissions. This integration does not claim native
crop growth in unloaded chunks or vehicle-based food delivery.

The inactive alpha.3 pack candidate adds the six reviewed food mods, their three
required dependencies and Lightman to the exact Phase 4 runtime. Safe native
currency templates suppress automatic issuance without forcing a world backend.
Active manifest/lock/overrides remain on the last published accepted version until
an immutable combined release, public-byte authentication and installed-pack gates
complete. Updated delivery-library support must reach Test Studio before a profile
can activate newly reviewed external artifacts or normalized native config files.

Old Gold worlds are preserved, not migrated. There is no currency exchange or
historical-balance split. Separate SavedData/inventory/bank files do not provide
crash-atomic transactions; normal save/reload tests must not be represented as
power-loss recovery guarantees.
