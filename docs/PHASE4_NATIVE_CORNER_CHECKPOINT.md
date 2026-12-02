# Native road corner checkpoint

Source `606122a` preserves separate native vehicle lanes through interior road corners. It is a saved work checkpoint with three focused native cases passing; full Phase 4 acceptance remains unfinished.

## Reproduced problem and correction

After the separately verified diagonal hitbox-sweep correction, two actual native city taxis still stopped for each other when traversing the same 90-degree road corner in opposite directions. Both retained their original bodies, reported zero native vehicle collisions, and remained stopped through the 580-driving-tick fixture bound. The existing route sampler brought both lanes to the same center point.

The corrected sampler joins adjacent lane normals on the existing road apron. It retains the existing eight-block transition. A short S connector may join only when the directions before and after it agree; overlapping contributions are normalized to one lane offset. Short U-turn and terminal clusters retain their original center approach. Two linear passes propagate that exclusion through connected short links, so adjacent segments agree at every shared vertex. The cache is constructed once with the immutable path. Frozen points, distances, route references, closure metadata, fingerprints and zero-offset samples are unchanged.

No priority scheduler was added. Native steering, collision sweeps, physical pavement checks, signals and vehicle ownership remain in place.

## Executed evidence

| Execution | Observed result |
| --- | --- |
| Original center-collapsing sampler with corrected native sweep | Opposing long-corner taxis deadlocked through 580 driving ticks. |
| Preliminary joins restricted to spans of at least 16 blocks | Long opposite taxis, native long-frame and bus corners, exact bus terminal clearance, and graded-road obstruction controls passed. The actual saved short S shape still deadlocked. |
| Final source: opposite 64 + 64 block corner | Both original taxis completed their normal parking approaches in 267 driving ticks. |
| Final source: saved 32 / 8 / 12 / 1 / 12 block S tail | Both original taxis completed in 155 driving ticks. |
| Final source: saved 1-block U link with its real 56-block prior approach and 49-block following departure | Both original taxis completed in 403 driving ticks; the short-U sampler behavior was unchanged. |

The final three native cases assert every tick that the same original bodies remain present, motion stays continuous, native vehicle-collision counters stay zero, and the vehicle reference points remain on queried pavement. All three use actual Automobility ticks and the production route sampler, projection and lookahead. They use disposable, translated handling scenes; the final U execution currently uses flat pavement.

An earlier U trial started inside a truncated four-block link. Its four-block initial-heading sample and ten-block first target represented a different approach history, and its vehicle left the queried pavement. That retained failure is explicitly a fixture-boundary diagnostic. Including the actual preceding approach made the unchanged U fallback pass. It is not evidence that a complete generated-world U journey fails.

Complete original native logs and XML, historical fixture snapshots, source hashes, exact case names and pending checks are retained in [the checkpoint manifest](evidence/phase4-native-corner-606122a.json). The saved graph analysis and exact graded U neighborhood are separately retained by the Phase 4 provenance checkpoint.

## Work still pending at this save point

- Run the U control with the exact saved neighborhood and half-block grades. The 18 original vertices and 17 spans are available in the saved provenance.
- Add the planned pure lane-continuity and short S/U/terminal boundary checks.
- Run Java tests, client compilation and all relevant native bus/corner/terminal/grade/spacing controls together on the final corner source.
- Replay the complete rendered normal journey. The PR signal stop and diagnostic rail boarding failure now have bounded authoritative diagnostics and the disposable noncombat observer guard; their actual corrected replay is still required.
- Complete the remaining final acceptance, release and activation gates through the coordinating workflow.

No local Gradle or Minecraft process owned by this task remains running. The committed source and focused results are preserved; this checkpoint does not claim Phase 4 is finished.
