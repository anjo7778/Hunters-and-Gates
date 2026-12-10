# Destruction and Phase 8 source reconciliation

This development reconciliation adds two reviewed source lanes to the system
stability/provider candidate. It preserves their original histories and does
not qualify the combined source for release or managed-pack activation.

| Role | Exact source |
| --- | --- |
| Shared system stability/provider base | `3f21dbbada4a03840bbec493eda03eeef606fbb9` |
| Destruction, PR #202 | `c0f6bb774800a52933dbfd9d45f1d100bf6057ae` |
| Phase 8 regional simulation baseline, PR #195 | `f49cb27f7e9034f4ee98e74bccb6a3a35bab2a1d` |

The published shared base has the same tree as the original local reconciliation
`100bd62f18ad650cd474b25cd9f9e380058ffe05`. Recreating its commit through the
authenticated Git API changed the commit identity, not its source tree. Earlier
local verification records retain the exact identities they actually tested.

## Reconciled behavior

Destruction retains its own existing journal, bounded worker, payment rules,
sanctuary exclusions, gate checks and policy. Its save loader now uses the
shared `SaveCheckpointGuard`, so a possible primary or backup checkpoint
prevents accidental creation of a fresh destruction ledger. The owner remains
independent; its presence does not activate another optional system.

Phase 8 adds bounded process-local observations around the existing country
worker, plus its administrative diagnostics command. It does not introduce a
second simulation owner or persisted clock. The no-Society country worker keeps
the shared `WorldClockDomains.Elapsed.legacyCountryCycle()` conversion. The
Society path keeps its existing native cycle authority and reconciliation
limits. The existing `CountryServer.publishedCountries` read-only publication
API, city-provider admission, and country checkpoint protection remain intact.

The four textual conflicts were resolved individually: the country worker
combines telemetry with its current clock and publication APIs; that source's
`0.6.0-alpha.3` development version was preserved; the roadmap records the initial
Phase 8 baseline; and the continuation file identifies earlier source-specific
records as historical. Active manifests, dependency locks, managed-pack pins
and release candidate pins were unchanged. The later system-integration version
is recorded in `SYSTEM_INTEGRATION_STABILITY.md`; this checkpoint retains its
original source and validation identity.

## Local checks on the reconciled source

| Check | Observed result |
| --- | --- |
| Genuine JDK 21 compilation and JUnit execution of the eight focused test classes below | 53 tests passed; no failures, errors or skips |
| `python tools/integration_preflight.py` | Clean; no source contract errors |
| `python -m unittest discover -s tests -p test_phase8_simulation_evidence.py -v` | 16 tests passed |
| `python -m unittest discover -s tests -p test_assets.py -v` | 14 tests passed |
| `git diff --check` | Clean |

The focused Java classes were `DestructionLedgerTest`, `DestructionPolicyTest`,
`DestructionPaymentRulesTest`, `DestructionGateRulesTest`,
`NewWorldDestructionHandoffTest`, `RegionalSimulationMetricsTest`,
`WorldClockDomainsTest`, and `SaveCheckpointGuardTest`. They compiled against
their actual production sources with `javac -sourcepath addon/src/main/java`;
no replacement production classes or runtime stubs were used.

These checks cover pure policy, journaling, clock conversion, checkpoint
protection, bounded telemetry, source contracts and evidence tooling. They do
not compile the Minecraft-dependent server wrappers, run a native server,
reopen a world in another process, or prove the remaining full-system gates.
Retained destruction and Phase 8 native evidence belongs to its original exact
source. The assembled system still requires its own full build and acceptance
from `SYSTEM_INTEGRATION_STABILITY.md`.
