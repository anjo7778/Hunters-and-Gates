# Finite regional goods verification — December 8, 2026

**Tested production/test source:**
`e97e25a657320e6cae3f77d97254b41d833eaaac`, with implementation introduced in
`086ce31d48652eb3aed0d03a6cc5fa6e2c5fac5d`.

The recorded execution compiled 18 original project Java source/test files from
frozen Git objects and passed **116 tests**, with zero failures, errors, skips
or aborts:

| Suite | Cases |
| --- | ---: |
| New finite-goods admission, receipt, coordinator and schema cases | 16 |
| Existing CityLife state/codec cases | 29 |
| Existing Food economy, local supply and replenishment cases | 71 |

[provenance.json](provenance.json) records the source commit, SHA-256 hashes and
sizes for every compiled file, verified dependency hashes, UTC execution times
and report totals. The original compiler and test commands, logs and JUnit XML
are retained beside it. The source files were read directly from the named Git
commit into a separate frozen directory before compilation; no production
classes were replaced with stubs.

The execution used the host Java 21 compiler module with `-source 21 -target 21`,
Gson 2.10.1 and JUnit Jupiter 5.11.4 through JUnit Platform Console Standalone
1.11.4. Dependency SHA-256 hashes were checked before compilation. This is a
standalone Java domain execution, not a Gradle or full-addon build result.

## What the evidence establishes

The tests exercise actual `CityLifeState`, `CityLifeCodec`,
`FiniteGoodsSupplyCoordinator` and the existing cross-save decision policy. They
cover original business cash/stock changes, bounded partial stock and funding,
first-delivery enrollment, per-good restock suppression, original food binding
compatibility, unavailable/conflicting observations, receipt acknowledgement
ordering, exact retries, cross-good/destination sequence reuse, replaced receipt
replay, strict version/commodity decoding, old saves and city codec round trips.

A reserved first delivery can still finish if legacy restock reaches the order
target during travel, while the 64-unit stock capacity prevents partial or
overflowing release. The revision-ceiling case rejects a fresh write before any
cash, stock or receipt mutation and retains read-only exact retry behavior.
`CityLifeState.changes` is transient dirty tracking, so this boundary fixture
restores the original city through its codec and then sets that test-visible
counter to `Long.MAX_VALUE`; it does not invent a serialized revision field.

## What the evidence does not establish

The finite external source is a declared test adapter with exact finite stock,
reservations and detached snapshots. Those fixtures are not native source
primary readers, native inventory instances, real arrivals or game-process
restarts. They do not qualify Food or municipal recovery integration, generated
source facilities, regional routes, independent native saves, crash cuts or
sustained industrial production. No production source adapter is registered by
this change. See the [implemented contract and required original owners](../../REGIONAL_FINITE_GOODS_INTAKE.md).
