# Native rail waiting drift: original failure and bounded input correction

This evidence records an **original failed rendered journey**, its diagnosis,
and subsequent compilation plus five focused unit tests for a test-only waiting
controller. It does not establish successful rendered rail boarding, metro
travel, same-world reopen, or Phase 7 completion. The canonical combined-source
journey and its original artifacts remain the acceptance authority; consult
[PR 182 checks](https://github.com/anjo7778/Hunters-and-Gates/pull/182/checks) for
later results.

## Provenance and preserved originals

The failed run was [47063435945, job 144104326618](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47063435945/job/144104326618),
PR head `cbc7e88d04fb9da365f45b61521d43b827b648c3`, actually executed merge source
`e7145eadc212f66037f95d459cfdb7bb1977ca48`.

Original artifact **15700219997** contains 10,076,694 bytes. Its SHA256 is
`f133347a8489d032b193b7cf16a7c47da191abeed3d93a8bfeaa7c0dfb7cc656`.
The archive remains outside git. Its authenticated download, decoded complete
job log, result member, and each preserved excerpt have hashes in
[receipt.json](receipt.json).

- [original-result.json.gz](original-result.json.gz) is a lossless compression
  of the archive's complete original `result.json`, verified byte-for-byte
  against that archive member before compression.
- [original-samples.log](original-samples.log) contains 22 exact original log
  lines in their original order. These retain the terminal position, ticket,
  boarding entry, selected movement/contact/door samples, quest penalty, and
  final watchdog failure. Receipt line numbers and hashes bind every excerpt
  to the complete decoded job log. No sample coordinates or images were edited.
- [compile-and-unit.log](compile-and-unit.log) and
  [platform-wait-unit.xml](platform-wait-unit.xml) are the unmodified subsequent
  narrow validation outputs. They concern a different, explicitly identified
  source; they do not change the failed CI result.

## What failed

The first incomplete step was **walk through the actual native open doors for
international_train leg 1**. No paid rail leg completed, and metro was never
reached. The complete log contains 772 boarding samples; all reported zero
movement input and no selected door.

| Time UTC, December 3, 2026 | Original observation |
| --- | --- |
| 08:32:12, sample 1 | Player at `(-772.5, 85, -430.5)` on native MTR platform. |
| 08:33:00, sample 25 | Horizontal drift reached 0.3004 blocks while still at platform height, with no movement input. |
| 08:33:13, sample 31 | Pushable blood ghoul 2271 touched the player; horizontal player velocity was nonzero. |
| 08:33:37, sample 43 | Player descended to Y83; pushable blood ghoul 2272 touched the player. |
| 08:33:39, sample 44 | Player settled at `(-768.714820107168, 83, -431.4326720412317)`, unchanged through sample 772. |
| 08:36:25–27, samples 126–127 | Correct stopped train, native doors open, three platform-valid door boxes; none selected. |
| 08:47:40–42 and 08:56:25–27 | Two further genuine usable stops met the same rejection. |
| 08:58:16 | The unchanged whole-fixture 45-minute watchdog ended the unboarded step. |

Each usable door target was at **Y85.05**, giving a vertical difference of
**2.05 blocks** from the displaced player. The existing selector requires an
absolute difference of at most two blocks. Horizontal distances were within
its existing 64-block bound. The door predicate correctly declined this
off-platform position; increasing its reach would conceal the displacement.

Native time advanced exactly 50 milliseconds per observed server tick in all
772 samples. The matching native trains and doors were present, so this trace
does not support a stalled timetable or missing international door geometry.
It does not prove that the separate metro journey works.

The touching bodies, player velocity and zero input strongly support physical
mob contact contributing to the drift. Two-second observations do not identify
every intervening force or prove a unique impulse source. The emergency-quest
penalty began at 08:38:00, after both the platform loss and first rejected usable
stop; it cannot explain those earlier events.

## Controller audit

Prepared source is `1f3b4ff31183e324af79240f93aacdbac4b71243`. The correction
uses the existing ordinary yaw and forward key movement when a rail or metro
leg has no selected native door. It checks each client tick; two seconds is
only the diagnostic cadence.

| Boundary | Reviewed behavior |
| --- | --- |
| Finite queries | A return distance of at most four blocks and 0.3-block half width expand each axis by at most 4.6 blocks: at most six integer cells per axis, 36 total. Valid-point margins prevent integer conversion or loop overflow. |
| Actual support | Every cell must already be loaded and contain the exact native `Blocks.PLATFORM` registry block. No door-box predicate substitutes for physical support. |
| Sample 25 geometry | Its entire conservative return rectangle contains only `(-773,84,-431)` and `(-773,84,-430)`. Original samples 25 and 27 respectively record native MTR platform beneath those exact cells. |
| Generated geometry | The original terminal is `(-773,72,-417)`, facing south. The source gives entrance `(-776,72,-417)`, inward north, rail Y84. Those two cells are along 14/13, side 3: inside both the platform strip and stair landing. The 0.25-block threshold needs no loosening for this stop. |
| Native shape | Read-only class-file inspection of the exact pinned MTR jar resolves `Blocks.PLATFORM` to `BlockPlatform(properties,false)`. Its non-indented shape delegates to native `Block.getShape`; this is the full platform registry entry, not a slab. The original grounded Y85 observations corroborate the support. |
| Arrival and release | At or within 0.25 block, forward and jump are released. Airborne, different-height, excessive-distance, invalid-position and unsafe-footing decisions also release them. Native inertia remains active. |
| Door priority | A selected native door skips waiting evaluation and retains the original door approach and jump behavior. Reach and server-side native admission remain unchanged. |

This is local position maintenance, not a pathfinder or fall recovery. It does
not guarantee resistance to every native force or passage through a physically
blocked route. Collisions and remaining movement are resolved by the native
game. There are no velocity edits, teleports, mob removals, collision immunity,
world writes, or new chunk requests.

## Exact narrow validation and unchanged acceptance limits

Root integrated the correction as
`e1de02fef927189b678a3ba7862227c522a59d92`, tree
`8d771362922f240e03afd8c183e9dd4cfe5ac9be`, and ran the full-pack, city and
transport classpath. The three controller/test source files are byte-identical
to prepared commit `1f3b4ff`; their hashes are retained in the receipt.

`compileClientTestJava` and the five `NativePlatformWaitTest` cases passed in
the recorded **15-second** build. The original XML timestamp is
`2026-12-03T09:19:30.239Z`, with five tests, zero failures, zero errors and zero
skips. The cases cover the observed early drift and later fall, arrival and
airborne input release, an intermediate missing/unloaded floor, full-width
diagonal/negative-coordinate checks, and finite world reads. These decision
tests do not simulate native physics or replace real rendered boarding.

The approved [native rail wait contract](../../PHASE4_NATIVE_RAIL_WAIT_PROPOSAL.md)
is unchanged: **45 minutes whole fixture, 48 minutes client process, 60 minutes
normal CI job**, and the existing 240-second native-clock stall guard. No
schedule, clock, fare, identity, door, movement, transfer, arrival, image or
common-world reopen requirement is relaxed. At this evidence checkpoint, the
canonical rendered rerun remained required.
