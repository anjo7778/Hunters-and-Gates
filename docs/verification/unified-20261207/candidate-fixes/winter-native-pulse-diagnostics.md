# Winter pulse fixture isolation and retained native observations

The original hosted modern profile failed one of 1,279 native cases. The failure was the Winter interruption test's requirement that successive confirmed pulses remain exactly 20 native ticks apart. Its preceding damage/reset assertion passed. The authenticated receipts were damage `[1.5, 1.5, 1.5, 1.5, 1.5, 9.5]` at native ticks `88680, 88700, 88740, 88760, 88780, 88800`; the missing middle opportunity was `88720`.

This is source `2875f70b81a2755bb80ac08e8d612023bd66555d`, tree `4fe37160f6bd2250f19917ee2787481deffd4369`, in [Powers run 47898123935, job 146906124651](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47898123935/job/146906124651). Artifact `16099133940` has SHA-256 `a8a6c0f0ccfff5a322ec8316988b038c3c1a57a888b33e71114cb4b1269df9bf`. The same exact case passed at that source in core, provider-present, legacy-wallet and rendered-city native profiles. The Society-absent profile excludes it. The archived failure did not retain the missed opportunity's range, line of sight, damage immunity or cancellation state.

## Diagnostic changes

Commit `259d1252c00eb7f917b8788b4fade74129c923c5` adds at most ten actual pulse-opportunity observations inside the existing Society-native holder. It brackets the normal-priority native owner, observes only the exact target's incoming and confirmed damage, and records actual timing, positions, loaded/ticking state, line of sight, damage immunity and last damage amount. It avoids the native detection query when the target is invisible, because that query can modify stealth memory. Every original action, damage/reset/cadence assertion and the original 200-tick test / 180-tick completion bounds remain intact.

The first focused run revealed that console output was absent from the native log. Commit `b8356ad3b517850a3643004f34e346be336dc2fa` changes only the three new sinks to the existing SLF4J INFO logger. The existing bounded logger and retention tool keep their original limits and prefix.

Commit `ff8f8f98401390dd26e82e11637e790c04d88d21` adds a Winter-only physical fixture cell at the caster’s existing position: eight full-solid lower perimeter blocks, a 3×3 roof at feet height plus two, and a verified full-solid floor. It checks reserved bounds, already-loaded chunks, absence of block entities at changed positions, actual body clearance, the original Fighter role, the six-block target range and a clear loaded eye ray. Original block states are restored during cleanup. Native AI, NoGravity, velocity, role and damage-immunity rules remain unchanged. This separates the independently observed ordinary-melee interference from the focused paid-Winter experiment without changing any original fire, exit, reentry, damage, cadence, payment or timing assertion.

## Exact focused results

| Purpose | Source | Original case | Confirmed Winter ticks | Diagnostic delivery |
| --- | --- | --- | --- | --- |
| Observe original gameplay | `0f879200866c4f7223b6efc03f06abf397aa67c5` | Passed | 100, 120, 140, 160, 180, 200 | 136 console rows; zero native-log rows |
| Verify logger correction | `52ded8825577875c7731b7ec9cb87d227f8db5b0` | Passed | 80, 100, 120, 140, 160, 180 | 118 native-log rows, all retained byte-for-byte; zero drops |
| Qualify physical fixture isolation | `0e458f89bb781139551c7a01fe2cafd49a770ae9` | Passed | 80, 100, 120, 140, 160, 180 | 118 native-log rows, all retained byte-for-byte; zero drops |

The first run observed a real local interference before the first confirmed pulse. The same caster dealt ordinary mob damage `12.984657` at tick 79. At tick 80, the target remained visible, valid, loaded and ticking, with distance squared `3.4923197806071653`, immunity time `18` and last damage `12.984657`. An uncanceled native mage hit of `1.5` arrived, but no health loss or confirmed damage followed. This matches the ordinary native damage-immunity condition. All six later confirmed Winter hits were consecutive. It demonstrates a fixture confound; it does not establish what happened at the archived middle gap.

The second run observed six mage hits, distance squared 36 at every pulse, and no extra target damage. Its native log matches the retained transcript exactly. The longest full retained line is 564 bytes, below the unchanged 1,024-byte retention limit; no rows were dropped or truncated. This run verifies diagnostic delivery after a concrete logging correction. It is not a retry intended to erase a failed gameplay result: the first focused case had already passed.

The physical-isolation run also passed the original single case. Its actual damage was `[1.5, 1.5, 1.5, 1.5, 1.5, 9.5]`, with six incoming and six confirmed mage-damage events, no other target damage, loaded/ticking actors, valid target and clear loaded eye ray. The sampled caster position remained `(-14106396.5, -58, -6909468.5)` and target distance squared remained 36. All 118 logged rows were retained unchanged, with no truncation or diagnostic errors. The setup assertions verify the concrete geometry; this local run does not reconstruct the archived missing opportunity.

The original hosted middle gap did not reproduce in any focused run. The fixture change addresses the separate local melee confound that was actually observed; the exact cause of the old hosted gap remains unproven. Production damage, immunity, movement and pulse timing are unchanged. A full fresh source qualification remains required. The adjacent JSON records exact source trees, commands, original limits, execution/log/XML hashes, damage observations and retention hashes; it makes no release or pack-activation claim.
