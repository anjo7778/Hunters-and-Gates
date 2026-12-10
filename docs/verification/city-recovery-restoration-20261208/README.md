# City Recovery: restored freight fix and verification record

Recorded 2026-12-08. This is a draft implementation checkpoint, not complete
City Recovery acceptance.

## What is restored

The finished-stock preference now applies the same original municipal service
admission as dispatch. A finished lectern or feasible native production path
suppresses regional leather procurement only when its delivery qualifies for
the existing affordable, direct, READY, bookable municipal route. An unreachable
finished-stock reserve therefore no longer blocks a viable leather supplier.

The shared quote retains endpoint ownership/readiness, country, fare and public
treasury reserve checks. General route quoting still performs its original
service reconciliation. The preference check does not book a trip, spend money
or debit material. Original dispatch, payment, parcel custody and cancellation
remain authoritative.

The regression tests both deliverable finished-stock priority and the leather
fallback when finished stock has only an inadmissible two-leg route. A separate
no-route control requires no parcel, material debit or charge. It declares
endpoint stock and registered routes; it does not certify physical travel.

## Exact source restoration

The prior temporary checkouts, unpublished commits, patches and raw validation
artifacts were no longer available when work resumed. The two reviewed source
changes were reconstructed from the retained implementation record against the
unchanged PR #315 head `afa7b9a7d60d7101d3e2b1ed01824bb0745f8d74`.

| Checkpoint | Restored commit | Exact root tree | Prior recorded commit |
|---|---|---|---|
| Regression and runner inventory | `c4a435d8fc150257117f137cbd0a2f2da2e4431e` | `ba12e3a926050a0e3a88e01e8e906bf0038da30d` | `931cdb6eb40f4caf72e0aa25dd13c835770e2b04` |
| Production fix | `400d8bcd50b6c2b4bb6945f8cc3df6a1c8403969` | `aec3e5441102cf6ce9eb10476941883294fabe50` | `fde2f54a50273247ac207cf28d391a70e1511a1e` |

Both root tree hashes match the previously recorded trees exactly. All tracked
source and test bytes at those checkpoints are therefore identical. Commit
identities differ. The later lost documentation/evidence commit
`c93ec3ebe8c661a5af437e06f7e433b9bc140d38` has not been recreated, and no missing
native log or XML has been fabricated.

## Fresh verification on the restored source

- Seven runner-contract tests passed; full output is in `runner-contracts.log`.
- Five workshop-preflight tests passed; output is in `preflight-contracts.log`.
- The original 50 recovery cases retain their exact order; the regression is
  appended as case 51. The inventory remains 13 shards, with four cases per
  shard except the final three. See `required-cases.json` and `verification.json`.
- The original CI-only execution guard, runtime profiles, exact filters,
  35-minute per-case bound, preservation rules and failure checks are unchanged.
- Independent source review and `git diff --check` found no blocking issue.

The Python runner tests deliberately use synthetic child-process/XML fixtures
to test its acceptance rules. Their output is not Minecraft gameplay evidence.
Java compilation, JUnit and native servers were not rerun during restoration.
Any subsequent GitHub Actions result must be read against its exact source SHA.

## Historical execution, with artifacts now unavailable

The retained prior work record reports the following completed execution on
`fde2f54a50273247ac207cf28d391a70e1511a1e`, whose complete tree is restored above:

- Production/test/GameTest compilation and 299 GameTest-holder isolation.
- 163 JUnit cases in 20 suites, with no failures, errors or skips.
- Four selected native cases, each in a separate fresh disposable world, with
  one matching passing XML case, process exit 0, normal chunk save and shutdown:
  `regionalleatherfreightprefersonlydeliverablefinishedstock`,
  `regionalleatherfreightmovesonlyexactrealpublicbookinputs`,
  `publicfreightfundsonefiniteworkshopreplacement`, and
  `cancelledpublicfreightretainsoriginalmaterialandrefund`.
- The test-only negative control on `931cdb6` failed at the intended assertion
  that an unavailable direct finished-stock route must not suppress leather
  freight. That process later exited 137 during saving; it was not a successful
  persistence run.

These are historical execution results, not newly recovered raw evidence or
fresh runs. Their original logs, XML and disposable worlds are unavailable in
the current workspace. This record preserves that limitation explicitly.

## Remaining qualification

Only four of the 51 required native cases were reported executed in the prior
focused validation. The remaining 47, complete matrix, actual physical
intercity travel, independent restart/crash behavior, sustained finite material
replenishment, generated-city/disaster recovery and combined food/native-locker
integration remain unqualified. Endpoint fixtures and declared arrival do not
prove those behaviors. The companion locker endpoint remains unregistered.

This checkpoint advances the existing draft branch only. It does not merge
main, create a release, activate Test Studio or alter a player save.
