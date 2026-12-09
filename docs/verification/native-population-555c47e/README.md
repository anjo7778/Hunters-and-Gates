# Native population07: courthouse has no adjacent native road

The exact `555c47e7e48bc512893bb1675911ff41e68972d6` native fresh process
completed a normal server stop and returned launcher exit 0, but **population
qualification failed**. The original courthouse at `[74,-50]` has no adjacent
native road. Its east-side smooth slabs belong to a `gas_stop` schematic,
not the original road sidewalk.

The failed report and stopped owners are retained unchanged. No premises,
household, resident, employer or wage was admitted, and no cold reopen was
attempted. The existing independent checker rejects the actual failed fresh
status. Its separate input check verified all 3,039 source inputs, 5,048
compiled/resource inputs and 18 runtime artifacts against the frozen source.

## Actual unchanged scene

The original metadata query completed in 4,654 ms and selected the same home
`[76,-51]`, courthouse `[74,-50]` and workshop `[80,-47]`. The declared scene
remained the same 143 chunks in rectangle `[71,-54,83,-44]`, with seed 9,
unchanged native 3 GiB heap, original 96-block commute criterion and original
physical observers. The house again qualified at door `[1230,65,-811]` with
the two declared beds. The courthouse remained refused.

The new read-only failure snapshot reports:

| Neighbor of courthouse | Native lot | Native road | Schematic |
| --- | --- | --- | --- |
| North `[74,-51]` | `VanillaNatureLot` | false | None |
| East `[75,-50]` | `ClipboardLot` | false | `gas_stop` |
| South `[74,-49]` | `ConcreteLot` | false | None |
| West `[73,-50]` | `GovernmentBuildingLot`, City hall | false | None |

All five inspected chunks, including the courthouse, were already loaded.
The diagnostic performed five provider `peekLot` calls, with no native
`lotAt`, terrain-planning or chunk-request operation. Loaded-chunk count
remained 2,284 and forced-chunk ownership was unchanged. The actual loaded
modern road-surface palette was `roads:asphalt`; modern lines and both
sidewalk palettes were empty.

The complete block/collision/headroom/material samples and lot metadata are
in [`population-fresh.json`](population-fresh.json), under
`premise_failure_diagnostics`. This directly explains why replacing the
correct `stone_slab` sidewalk fallback would not qualify the courthouse:
the required neighboring road identity is absent independently of material.

## Retained execution

[`launch.json`](launch.json) records the exact command, frozen source,
launcher hashes, start/stop and exit. The complete launch lasted 272.894
seconds, including first restoration of the original 3,890 assets. The
launcher adaptation only replaces the reset executor's stale proxy option
with its current supplied proxy; pins, TLS verification, heaps and native
deadlines are unchanged. The exact launcher is retained with the evidence.

[`summary.json`](summary.json) records 273 one-second resource samples,
native observed peak/HWM 1,842,284 KiB, and minimum available system memory
4,797,816 KiB. No signal or nonzero native exit was reported. These are
resource observations, not an inferred explanation for failure.

The full runtime log, resource observations and prepared source manifest are
retained compressed. Original stopped Society/provider owners and hashes of
every saved world file are retained as well. The closed world remains at the
recorded worktree path. The independent checker result is a rejection;
successful compilation and normal process termination are not population
acceptance.
