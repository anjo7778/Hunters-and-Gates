# Phase 6 native history integration

This reconciliation connects regional industrial quotations to the existing
Phase 3.17 chronology owner. It carries that owner's lifecycle, storage,
publishers, founding integration, archive interface, and tests into the Phase 6
candidate. It does not create a second chronology or infer history from elapsed
world time.

## Source and reconciliation boundary

| Source | Exact revision |
| --- | --- |
| Phase 6 candidate parent | `1d3e0b8df5abe4305e88136541d24fc6ee015be1` |
| Existing combined history lane, PR 111 | `42f50b8b96f1f61f24fb3c7561b90fbb06669379` |
| Common ancestor | `b0b7cced6e407ecad6a3328b5ddba0fcda18ccd5` |

The integration was reconciled in a disposable worktree. The source histories
have 22 textual conflicts and several independent additions that require
semantic reconciliation. Existing Phase 6 native ownership, fixed-price trade,
workshop, equipment, private objective, and phone payment behavior remains in
the candidate. No published dependency pin, release allowlist, asset payload,
or original license notice is changed by this integration.

The complete existing history package remains the authority. Its native
`ChronicleSavedDataMixin` stores the extension on `HunterSocietySavedData`;
`ChronicleStorage` preserves absent or unreadable metadata; the bounded native
publisher and drain retain their existing source contracts. Founding and
institution records retain their original proof requirements and optional
experimental settings. The imported Phase 3.16/3.17 documents are historical
checkpoints, not evidence that every current candidate acceptance run passed.

## Industrial context

`NativeIndustrialContext` now reads `ChronicleCarrier` directly. The previous
reflective lookup had no chronology implementation in the Phase 6 parent and
could therefore supply only `UNKNOWN` in that tree.

The adapter requires a configured, readable native history snapshot, its exact
country seed, and the canonical country-region UUID already present in that
history. It maps the owner's `recognizedEra(region)` value to the existing
industrial quotation policy. Missing history, quarantined data, a foreign seed,
and an unrecorded region all omit era context. Reading a quotation never creates
a baseline, event, institution, achievement, production receipt, recipe unlock,
item, or currency.

The owner's explicitly configured baseline remains distinct from subsequent
recognition. Later regional recognition still requires the retained causal and
institutional evidence defined in `WorldChronicle`; a remote cycle number,
unverified report, or unrelated region cannot supply that evidence. Completed
manufacturing continues to use the existing production receipts independently
of provisional historical context.

## Reconciled native hooks

- `SocietyServices` retains the current workshop scheduler and invokes the
  existing bounded chronology tick. Existing civic publication and committed
  fact callbacks remain bound to the current service owner.
- Native monster death handling unwraps the history lane's pending event record
  and retains the current native casualty-ledger and private-objective checks.
  A canceled death, chunk unload, transfer, or discard does not become a new
  historical death.
- Completed auctions, fixed-price purchases, and existing private native sales
  notify the history owner after the current payment and original-item transfer
  have committed. Listings, failed quotes, and funded auction bids awaiting
  settlement do not produce completed-trade history. The existing guild
  cooperation observer is called only for two actual Hunter owners.
- The stricter current professional-work guard remains authoritative, including
  active status, absence of death, enrollment date, and the original work
  checkpoint. The duplicate upstream declaration is removed.
- The unified native services envelope retains city and transport records and
  the imported optional policy/debrief records. Civic and life schema capacity
  assertions follow the reviewed added records; malformed and future records
  retain the existing quarantine behavior.
- The current phone payment scenario and the imported owner/reconnect/history
  scenario have separate screenshot identities. `PHONE_PAGES` continues to
  require the financial screens; `PHONE_LIFECYCLE_PAGES` separately requires the
  owner, scale, map, and reconnect captures. Neither mapping overwrites the
  other, and the owned bank/market captures cannot replace the payment run's
  original images.

## Native integration diagnostics

`NativeSocietyIndustrialHistoryGameTests` exercises the transformed native
owner and its real `save`/`load` path:

| Diagnostic | Required observation |
| --- | --- |
| Configured eras | All four explicit native baselines survive save/load and supply the expected provisional quotation context; native wallet, chronology bytes, and absent production receipts remain unchanged. |
| Omitted and unreadable history | Missing metadata remains absent; malformed and future-schema tags remain quarantined byte for byte and supply no industrial era. |
| Seed and region isolation | A matching region UUID with a foreign seed is rejected; one recorded region cannot provide another region's era. |
| Evidence and native persistence | A real late-cycle civic achievement/publication cannot invent an awakening or native raid-clear milestone. Existing causal awakening and committed institutional fixtures advance only their own region and persist with the original single civic achievement and wallet. |
| Real committed trade | Actual fixed-price and auction APIs move the original damaged item and native payment. Listings, rejected quotes, and an unsettled funded bid produce no completed sale; committed settlement produces one market observation, conserves money, and persists the exact item and original regional era. |

The existing nine `NativeSocietyChronicleGameTests` remain present, including
native roster/wallet round trips, inbox replay, absence, quarantine, publication
provenance, competition disclosure, capture before rolling-news eviction,
committed individual history, and private story persistence.

## Verification record

The following results apply to the isolated reconciliation, before the other
Phase 6 completion work is applied to the shared candidate:

- `assemble`, `compileTestJava`, `compileGameTestJava`, and
  `compileClientTestJava` passed with the pinned full-pack, city, and transport
  runtime profile.
- JUnit executed **731 tests** across 160 result suites: zero failures, errors,
  or skips.
- Python executed **469 tests**: all passed. This includes the retained Phase 6
  source, asset, ownership, and evidence-verifier assertions and the imported
  negative evidence cases.
- All **13** independent Java 21 history smoke programs passed, including
  regional causal recognition, replay, private disclosure, bounded capacity,
  historical schema migration, and city rescue/work sources.
- The annotated test-method union retains all **1,234** methods from the Phase
  6 parent and all **1,016** from the history parent. The reconciliation has
  **1,372** unique annotated methods including the five new integration cases.
  This is a source-retention audit, not a count of native tests executed.
- Current native commerce tests were byte-identical to the imported duplicate
  additions and were retained exactly once at their current locations. The
  native lesson persistence assertion is strengthened with the new credential
  condition. The other current assertion changes are the reviewed civic schema
  and bounded life/civic storage capacities required by the imported records.
- The isolated native server linked **148 GameTest holders** from its exact
  compiled source profile. Its focused run executed **14/14 required tests**
  successfully. The result XML contains exactly the nine existing history and
  five new integration methods, with zero failures, errors, skips, or unexpected
  tests. A first boot was deliberately interrupted to serialize memory-intensive
  runs; the reported result is the subsequent complete run with exit status 0.

The source/compiled-class manifest and exact native result identities are retained
in `evidence/phase6-history-integration.json`. Final shared-candidate acceptance
must include the other Phase 6 work; these isolated results do not substitute
for that combined verification.

The full compile/test profile uses Java 21 and Gradle with
`-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true`. The focused
native run selects all methods from `NativeSocietyChronicleGameTests` and
`NativeSocietyIndustrialHistoryGameTests`; result identities must match that
14-method set exactly. Client probes are compiled here; this record does not
claim a newly completed rendered client acceptance run.
