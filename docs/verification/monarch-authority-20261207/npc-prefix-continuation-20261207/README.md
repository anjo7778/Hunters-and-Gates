# Retained local Monarch NPC diagnostics

## Current result

**The crowded-hostile native query passes. The Plague planner prefix and Void
pursuit handoff do not pass. No new organically earned Partial or Complete
Authority is established by this checkpoint.**

| Verification | Result | Evidence |
| --- | --- | --- |
| Full pinned-runtime source compilation | Passed | `current/compile-pulse-observer/` |
| Selected Monarch JVM tests | 94 passed; 19 suites; zero failures, errors or skips | `current/native-void-workflow-final/originals/jvm/` |
| Native crowded-hostile query | One executed case passed | `current/native-void-workflow-final/originals/crowded-query/` |
| Synthetic evidence verifiers | 7 Void and 37 Authority tests passed | `current/verifiers-final/` |
| Native Plague prefix | One executed case failed | `current/native-plague-pulse-final/` |
| Native Void handoff | One executed case failed | `current/native-void-workflow-final/` |
| Exact workflow readers | Both failed trial reports rejected; crowded query accepted separately | `current/native-void-workflow-final/originals/workflow-readers/` |

The combined JVM/crowded/Void command returned exit 1 because the Void case
failed. Each component's original XML remains independently inspectable.
These local results are not GitHub Actions acceptance or a release gate.

## Paid Plague hit and its blocking threshold

[plague-observations.json](plague-observations.json) extracts the bounded passive
observations from the original retained log. The original NPC paid 21 managed
fatigue for its domain at tick 153 and another 21 for manifestation at tick 205.
The domain remained active when an original `slrdungeons:first_draft` received
a hit at tick 200. Its native instance, active encounter, tracked UUID, marker,
room and original body checks were true, with no farm or summoner flag.

The actor's native INT was 24. Nominal damage was 4.6843367, but the post-damage
event reported only 0.3723959 health damage and zero absorption. The logged
health loss was about 0.3723. Authority uses that actual health-plus-absorption
loss, which is below `colony_takes_hold`'s single-observation minimum of 1.
This independently explains why that paid, authentic hit cannot qualify. It
does not prove that changing the threshold would complete the next objective.
Other incoming samples lacked a completed-damage observation; no outcome is
invented for them. Later readiness samples also show insufficient fatigue
capacity for the 21-cost retry at otherwise useful observed opportunities.

[trial-ledger-summaries.json](trial-ledger-summaries.json) is a derived reading
of the retained original native NBT checkpoints. The Plague Partial attempt
started at tick 118 and ended abandoned at 2538 with only its admission header.
The Void Complete attempt started at 86 and ended abandoned at 2505, also with
only its admission header. Void's earlier completed Partial history is supplied
diagnostic setup. Its first two current-stage goals and handoff were not reached.
The original binary checkpoints are retained beside the XML and logs.

## Changes and interpretation

The continuation corrects controlled fixture position acknowledgements, bounded
ticking combat chunks, supported room-contained positioning, bounded per-event
ledger revisions and continuous original-attempt checks. It removes fixture
resets of native movement timers and adds capped, passive receipt/damage
observations. The diagnostic workflows now include the isolated viability
branch and retain the native crowded-query result.

Production combat, native payment, cooldowns, provenance, objective thresholds
and deadlines are unchanged from `64d6819c`. Earlier mastery/discovery, controlled
survival/navigation and Void's prior Partial history remain explicit fixture
prerequisites. These are controlled native diagnostics, not autonomous acquisition.

The Plague follow-up requires a deliberate shared player/NPC definition of colony
establishment. A genuine carrier observation would need positive native damage,
a surviving target, source-owned poison and the exact original paid lease.
Changing a damage threshold, actor stats or mitigation solely to pass this
fixture would not establish the intended semantics. Brood, terminal defeat and
the larger all-nine earning/rendering/balance work remain unverified.

## Source identity and preservation

This bundle preserves completed original outputs. It is not an acceptance receipt. See `receipt.json` for separate XML observations and original source identities. A zero process exit does not by itself establish native progression or release acceptance.

| Final stage | Executed commit | Dirty source | Original exit code(s) |
| --- | --- | --- | --- |
| `compile-pulse-observer` | `cc2556fea2d6eef1f5feda134d6527cbcb67927b` | no | 0 |
| `verifiers-final` | `cc2556fea2d6eef1f5feda134d6527cbcb67927b` | no | 0, 0 |
| `native-plague-pulse-final` | `f3dc7c5a4a8d531a28b8457f020920c8d9e4e50d` | no | 1 |
| `native-void-workflow-final` | `f3dc7c5a4a8d531a28b8457f020920c8d9e4e50d` | no | 1 |

The four final stages record code tree `05adcb6403bb69ffe6f528b49f51ec017a783928`. The local Git object for published code commit `f3dc7c5a4a8d531a28b8457f020920c8d9e4e50d` has that same tree. Original local commit identities remain in their unchanged launch records; no remote-ref state is inferred.

`current/` contains the copied final outputs. Logs and full source/class inventories are stored as deterministic gzip files; decompression restores the exact original bytes. Other copied outputs, including launch records, XMLs, markers and captured native data, are unchanged.

`historical-originals.tar.xz` contains the selected original files for every earlier completed stage. `historical-index.json` records their original dirty flags, source/tree, exit codes, file hashes and XML observations. An incomplete earlier stage, if present, is listed as omitted.

`artifact-index.json` hashes the retained bundle files. No complete disposable world, live build directory, new test execution or replacement native receipt is created by this packaging step.
