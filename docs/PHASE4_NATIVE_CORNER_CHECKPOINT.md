# Native road corner checkpoint

Source `606122a` preserves separate native vehicle lanes through interior road corners. The resumed controls at `64e6a5c` retain those exact production bytes and pass all four native corner cases, including the exact saved grades, within the 14-case combined road run. Full generated-world and Phase 4 acceptance remain separate.

## Reproduced problem and correction

After the separately verified diagonal hitbox-sweep correction, two actual native city taxis still stopped for each other when traversing the same 90-degree road corner in opposite directions. Both retained their original bodies, reported zero native vehicle collisions, and remained stopped through the 580-driving-tick fixture bound. The existing route sampler brought both lanes to the same center point.

The corrected sampler joins adjacent lane normals on the existing road apron. It retains the existing eight-block transition. A short S connector may join only when the directions before and after it agree; overlapping contributions are normalized to one lane offset. Short U-turn and terminal clusters retain their original center approach. Two linear passes propagate that exclusion through connected short links, so adjacent segments agree at every shared vertex. The cache is constructed once with the immutable path. Frozen points, distances, route references, closure metadata, fingerprints and zero-offset samples are unchanged.

No priority scheduler was added. Native steering, collision sweeps, physical pavement checks, signals and vehicle ownership remain in place.

## Original checkpoint evidence

| Execution | Observed result |
| --- | --- |
| Original center-collapsing sampler with corrected native sweep | Opposing long-corner taxis deadlocked through 580 driving ticks. |
| Preliminary joins restricted to spans of at least 16 blocks | Long opposite taxis, native long-frame and bus corners, exact bus terminal clearance, and graded-road obstruction controls passed. The actual saved short S shape still deadlocked. |
| Final source: opposite 64 + 64 block corner | Both original taxis completed their normal parking approaches in 267 driving ticks. |
| Final source: saved 32 / 8 / 12 / 1 / 12 block S tail | Both original taxis completed in 155 driving ticks. |
| Final source: saved 1-block U link with its real 56-block prior approach and 49-block following departure | Both original taxis completed in 403 driving ticks; the short-U sampler behavior was unchanged. |

Those three original native cases assert every tick that the same original bodies remain present, motion stays continuous, native vehicle-collision counters stay zero, and the vehicle reference points remain on queried pavement. All three use actual Automobility ticks and the production route sampler, projection and lookahead. They use disposable, translated handling scenes; that original U execution uses flat pavement. The exact graded continuation is recorded below.

An earlier U trial started inside a truncated four-block link. Its four-block initial-heading sample and ten-block first target represented a different approach history, and its vehicle left the queried pavement. That retained failure is explicitly a fixture-boundary diagnostic. Including the actual preceding approach made the unchanged U fallback pass. It is not evidence that a complete generated-world U journey fails.

Complete original native logs and XML, historical fixture snapshots, source hashes, exact case names and pending checks are retained in [the checkpoint manifest](evidence/phase4-native-corner-606122a.json). The saved graph analysis and exact graded U neighborhood are separately retained by the Phase 4 provenance checkpoint.

## Completed continuation controls

The narrowly scoped follow-up at source `64e6a5c` keeps the reviewed production
sampler byte-for-byte unchanged and completes the three local road checks left
at the original save. [The continuation evidence record](evidence/phase4-native-corner-controls-64e6a5c.json)
retains all original logs, native XML, Java JUnit reports, input hashes and source
identities.

- **385 Java tests passed**, including the four new continuity, bounded short-S,
  preserved short-U taper and terminal-cluster contracts. Java/GameTest
  compilation passed; unchanged client-test compilation inputs reused their
  verified build cache.
- **All 14 combined native controls passed**: the four opposing-taxi corner
  scenarios, five native car/bus grade and turning cases, two graded-clearance
  and terminal-parking cases, and three straight/diagonal/occupied-lane spacing
  cases. The existing original-body, continuous-motion, collision, pavement and
  parking assertions and timeouts remain unchanged.
- The additional exact graded U control reads a byte-identical copy of the
  retained 18-vertex/17-span neighborhood. It preserves every neighboring span
  and half-block grade, with only the disclosed scene translation. Native road
  construction supplies actual slab collision surfaces. Both original taxis
  complete in **403 driving ticks**, travelling **159.654 / 162.758 metres**;
  both physically descend and climb through **Y=161..164** with zero native
  vehicle collisions. The original flat U still completes in 403 ticks; the
  long corner and short S still complete in 267 and 155 ticks.

This is translated native handling evidence, not a naturally generated full
journey. The focused native filter selected 14 of 570 registered full-modern
tests, so these results do not claim a new full-suite acceptance run.

## Work remaining after the local road controls

- Replay the complete rendered normal journey. The PR signal stop and diagnostic rail boarding failure now have bounded authoritative diagnostics and the disposable noncombat observer guard; their actual corrected replay is still required.
- Complete the remaining final acceptance, release and activation gates through the coordinating workflow.

No local Gradle or Minecraft process owned by this task remains running. The committed source and focused results are preserved; this checkpoint does not claim Phase 4 is finished.
