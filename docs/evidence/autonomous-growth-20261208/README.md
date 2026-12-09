# Autonomous growth, construction supply and original repairs: local evidence

**The local component qualification passed on 2026-12-08.**

This continues PR #328 from `a2fa55eaa2f412c76f5ec1fed5efe42e203a6fdd`.
The implementation was an uncommitted worktree during local execution. That
parent commit is not represented as containing the new behavior. Each attempt
records its exact source hashes, tracked patch, newly added inputs and command.
Publication must match the final qualified source inputs byte for byte.

## Results

| Check | Observed local result |
| --- | --- |
| Full JVM suite | 1,098 passed in 259 XML reports; zero failures, errors or skips |
| Final combined native run | Exact 33 passed; zero failures, errors or skips |
| Society absent | Exact six infrastructure cases passed |
| Frozen source inputs | All 3,814 hashes unchanged, including 3,644 addon source files |
| Native shutdown | Both processes saved all dimensions and exited successfully |

The final invocation reused the JVM results (`:test UP-TO-DATE`). Native
attempt 3 actually executed the 1,098 tests; its production/JVM-test inputs are
identical to the final source. Only one new native fixture's visibility
prerequisite changed before attempt 4. The final native and optional-absence
processes each executed their complete selected set.

Actual runtime: Java 21.0.13.1+2, Gradle 9.2.1, Minecraft 1.21.1 and pinned
NeoForge 21.1.259. Both profiles enabled the full pack, cities and transport,
with the legacy city provider and no TACZ. The present profile linked 312
holders; the Society-absent profile linked 188. These are linkage counts.

The selected native set has 33 cases: eight earlier multi-city cases, nineteen
growth/supply/repair/transfer cases and six original regressions. Optional
absence selects six infrastructure cases. Holder linkage is not test execution.

## Evidence and reproduction

- [Verification receipt](verification.json): exact outcomes, profiles, source
  identity, limits and artifact digests.
- [Independent audit](independent-audit.json): separately parsed original XML,
  exact native sets, JVM reuse and input-hash comparison.
- [Final native XML](native-final.xml) and [Society-absent XML](optional-absence.xml).
- Original failed native XML: [attempt 1](native-attempt-1.xml),
  [attempt 2](native-attempt-2.xml), and [attempt 3](native-attempt-3.xml).
- [Raw evidence archive](raw-evidence.tar.gz): original JVM reports, original
  native/Gradle logs, exact commands, source manifests and candidate inputs,
  verifier receipts and the temporary Java launcher.
  [Archive member manifest](archive-members.json) records each included file's
  size and SHA256. Failed world snapshots remain separately retained, with
  their hashes in the verification receipt; they are not in the compact archive.

Extract the archive into `/tmp/hg-autonomous-growth-evidence`, then run the
current tracked reader from the repository root:

```bash
python tools/verify_autonomous_development.py verify jvm --results /tmp/hg-autonomous-growth-evidence/runs/native-attempt-4/junit
python tools/verify_autonomous_development.py verify combined_native --results docs/evidence/autonomous-growth-20261208/native-final.xml
python tools/verify_autonomous_development.py verify optional_absence --results docs/evidence/autonomous-growth-20261208/optional-absence.xml
```

The five-group focused workflow records and checks a clean exact-commit
manifest before qualification and preserves original results. This local
receipt does not assert any hosted workflow outcome.

## Original failures and corrections

All failed attempts remain failed in their original reports. A later passing
attempt does not rewrite their status.

| Attempt | Original result | Correction |
| --- | --- | --- |
| Initial compilation | Failed before tests | A duplicate Java pattern binding and use of a private road-cell helper were corrected without changing runtime contracts. |
| First JVM run | 1,098 cases; five failed | Four new funding fixtures used an invalid locked privately owned shop. They now use the permitted owned shop. The fifth failure detected an inappropriate expansion of the legacy repair-material catalog; the legacy policy was restored and additional prices were scoped to managed original-asset repairs. |
| Native attempt 1 | Exact 33 cases; 24 passed, nine failed | The road observer used the power-facility collection instead of the original repair-supplier collection. New fixture prerequisites also needed correction: an unintended native bridge blocked its shoulder; exterior corners had no valid native repair line of sight; and a partial-door control requested an engineer before declaring finite ingredients. |
| Native attempt 2 | Exact 33 cases; 30 passed, three failed | A trusted same-tick zero-progress walking observation incorrectly left `TRANSFER` unchanged. The first native observation must persist `TRAVELLING` without adding time or fare. New fixtures also selected a nonexistent legacy construction locker and attempted to publish an uncaptured stored automobile; they were corrected to the actual original barrel and a captured native parked-vehicle checkpoint. |
| Native attempt 3 | Exact 33 cases; 32 passed, one failed | The civilian transfer fixture left native civilian density at zero, so the existing visibility owner correctly retired its body. The fixture now declares its one visible original resident immediately before publication; production density behavior is unchanged. |

The original selected regression assertions, native work clocks and gameplay
budgets remain unchanged. New fixture corrections retain the real native
road generator, chunk proof, standing-position/line-of-sight checks, vehicle
join guards, original population identities, finite input amounts and payment
owners. They do not authorize free materials or elapsed-time arrival.

## What the components can establish

The native cases exercise the exact loaded-road reservation and paid floor,
original-resident walking, civilian and hunter vehicle dismount/transfer,
finite recipe admission, real furnace cooking, native concrete hydration and
collection, lost-tool recovery, actual player inventory intake, original
freight parcel custody, privately funded original repairs, worker death during
a native write, and original public road-surface restoration. The JVM suite
also covers strict save identities, escrow, bounded records, legacy encoding
and unchanged material-policy restrictions.

Their starting conditions are explicit component fixtures. Buildings or paid
prefixes, prior vehicle arrival checkpoints, initial finite stock, original
people and loaded endpoint geometry are declared. The growth walk observes
actual subsequent native movement; the vehicle controls begin at a declared
arrival checkpoint. The new freight case combines native inventories with the
existing offscreen ledger arrival owner and is not a driven freight journey.
Codec and native saved-tag readback are not a separate-process restart.

## Acceptance boundary

This evidence does not establish complete generated-world self-sufficiency,
every autonomous raw-material producer, an organically constructed full
district, preceding vehicle journeys, process restart/rejoin, measured
multi-city performance or rendered usability. The physical utility capacity
in this source remains six. PR #327's 24-unit utilities and PR #322's regional
district work remain separately owned and require semantic reconciliation and
combined qualification. No main merge, release, installed-pack activation or
player-save modification follows from these component results.

See the [implementation and compatibility record](../../modern-city-overhaul/AUTONOMOUS_GROWTH_CONSTRUCTION_REPAIR.md)
for behavior, migration and workload bounds. The [earlier multi-city evidence](../autonomous-development-multicity-20261208/README.md)
describes its own historical source and must not substitute for this increment.
