# Population08 workshop and same-scene premise diagnosis

## Original result

The actual `population-08` fresh process ran frozen source
`730680b2081f491c3bf41b07f6e06723f907e642`. It stopped normally with a **failed**
population report. Its original runtime evidence is retained separately in
[native-population-730680b](../native-population-730680b/README.md).

The bounded civic selection physically qualified City hall `(73, -50)` after
rejecting the original courthouse `(74, -50)` for missing adjacent native road
metadata. The home door was `(1230, 65, -811)`; the admitted civic door was
`(1174, 68, -797)`, in the same original city and at squared distance `3341`.
The civic selection retained the original 143-chunk rectangle, reported 2,284
loaded chunks before and after, and left forced chunk ownership unchanged.
That loaded count includes the server's other loaded terrain; it is not the
fixture's explicitly allocated scene size.

The trial then rejected original `StoreBuildingLot (80, -47)`. The actual
failure diagnostic found **zero lower door blocks** in its original 2,048-cell
ground-floor scan, despite the original road immediately north at `(80, -48)`.
The full trial did not register the household or employers, hire employees,
observe commuting, pay wages, or qualify a cold reopen.

## Read-only saved-block result

`read_saved_workshop_doors.py` independently decodes the normally saved original
Anvil chunk palettes. It reads only original report metadata and existing
region files; it does not start Minecraft, plan native metadata, write world
blocks, install furniture, choose an endpoint or admit a building.

The exact source report was:

```text
/workspace/scratch/9d34ff152c3f/native-runtime/population-730680b/addon/build/city-population-native-population-08/population-fresh.json
SHA-256 a537417cbba6835395e1916d15e67ca349d89445b61dc0929912916408a7cfc9
```

Five original store candidates lie inside the unchanged rectangle and within
the conservative original 96-block lot-footprint bound of the admitted home.
Each was read over exactly the native observer's Y 65 through 72, covering
2,048 saved cells. A saved lower DoorBlock must expose its canonical `half`,
`hinge`, `facing`, `open` and `powered` state properties. This diagnostic checks
those properties; actual Java block class and physical admission remain the
native observer's responsibility.

| Original store chunk | Saved lower door | Squared distance from admitted home door | Consequence |
| --- | --- | ---: | --- |
| `(80, -47)` | None | — | Cannot supply the required native doorway |
| `(80, -46)` | `(1281, 66, -727)` | 9,658 | Exceeds the unchanged maximum of 9,216 |
| `(81, -47)` | None | — | Cannot supply the required native doorway |
| `(81, -46)` | None | — | Cannot supply the required native doorway |
| `(80, -45)` | `(1281, 66, -711)` | 12,602 | Exceeds the unchanged maximum of 9,216 |

The nearest alternative saved store door is about 98.28 blocks from the
admitted home. Adding an alternative-workshop selector with the same home
would therefore not resolve the rejected scene. No such selector was added.
The unchanged physical road, roof, furniture and connector checks would still
apply even if the distance prerequisite were satisfied.

## Broader diagnostic inside the same rectangle

The companion `saved-trio-doors.json` reads 27 original eligible lot records
already returned by the same metadata query: 10 houses, nine eligible civic
lots and eight stores. It includes rectangle-edge lots for diagnosis only;
that inclusion does not authorize loading neighboring chunks or registering
an endpoint at an edge. It found 12 combinations of saved door positions that
meet both 96-block distances. They reduce to two possibilities:

- The **same** home `(76, -51)` has a later saved door `(1230, 65, -805)`.
  Its distance to store `(80, -46)` is squared `8686`, and to the already
  admitted civic doorway is squared `3209`. The original home observer
  admitted the earlier doorway `(1230, 65, -811)`. This diagnostic does not
  qualify or select the later doorway, and the original doorway policy was
  not changed to use it.
- House `(79, -52)` has a saved door `(1269, 65, -819)` at squared distance
  `8609` from the same store door. Its only civic doorway within the bound
  belongs to courthouse `(74, -50)`, which the native process already rejected
  for absent adjacent native road metadata. The known admitted civic door is
  outside this alternative home's bound, at squared distance `9518`.

These are distance-only hypotheses. Some saved doors are interior or upper
doors, and neither complete furniture nor a valid road connector is inferred
from their existence. The `(80, -46)` shop's complete native physical
admission is also unqualified. Its west neighbor `(79, -46)` has fountain-like
saved blocks, but this diagnostic does not assign that lot a road role from
appearance. There is **no independently qualified replacement trio** in these
results, and no further population launch or production-policy change was made.

## Reproduction and next direction

Run from the repository with the original stopped directory still available:

```bash
python3 docs/verification/native-population-workshop-20261209/read_saved_workshop_doors.py \
  --directory /workspace/scratch/9d34ff152c3f/native-runtime/population-730680b/addon/build/city-population-native-population-08 \
  --output /tmp/population08-workshop-doors.json \
  --trios-output /tmp/population08-trio-doors.json
```

Both JSON records bind the original source and report hash. They retain hashes
of the original decompressed chunk NBT and region files read. `SHA256SUMS`
covers this note, the diagnostic program and both diagnostic records. These
hashes identify the input and output bytes; they do not turn a saved-palette
analysis into native admission or gameplay evidence.

The next population attempt needs a different original neighborhood for which
metadata and physical evidence support a realistic household, civic service
and workshop under the existing query, scene, doorway, staffing and movement
bounds. If the original generator intends every store lot to be independently
accessible, its connected-store entrance generation should be investigated
separately. This failed scene does not justify inventing a doorway, treating a
neighboring shop as a road, changing the home observer's chosen endpoint,
extending 96 blocks, or claiming the populated lifecycle is complete.
