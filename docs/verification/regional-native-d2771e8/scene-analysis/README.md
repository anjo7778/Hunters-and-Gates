# Saved-world scene rejection analysis

**Do not rerun regional-10 with only the proposed top-row west placement.** Saved blocks from the failed run already reject that placement. The same holds for all 40 evaluated west row-end placements and all eight existing south placements. None of these findings qualifies a scene or a delivery.

The source is `d2771e8bb7e3565c53c030c968bd3891ae9be61a`, run `regional-10`, seed 9. Its [original report](../regional-food-fresh.json) failed at stage 1 before commissioning and recorded no deliveries. It retained 134 declared chunks and eight original `FoodDistrictBuilder.preflight` rejections. The scene limit remains 144, the distinct-origin limit remains 64, and the external pedestrian limit remains 24 blocks in three dimensions.

## Reproduce

From the repository root, using Python 3.11 or later and the retained, stopped world:

```bash
python3 docs/verification/regional-native-d2771e8/scene-analysis/analyze_saved_scene.py \
  --world /workspace/scratch/9d34ff152c3f/native-runtime/freight-d2771e8/addon/build/city-regional-food-native-regional-10/world \
  > /tmp/regional-10-scene-diagnostics.json
cmp docs/verification/regional-native-d2771e8/scene-analysis/diagnostics.json /tmp/regional-10-scene-diagnostics.json
```

`--report` can override the default retained report next to this folder. The script reads Anvil/NBT blocks directly and writes JSON only to standard output. It starts no JVM, generates no chunks, changes no world or source files, and makes no network requests. Full reproduction requires the retained world; the report alone does not contain its blocks. Input report and region-file SHA-256 values are included in [diagnostics.json](diagnostics.json), alongside the exact queried chunk list and obstruction witnesses.

The geometry is a coordinate translation of the original 19-site plan: 8,486 distinct horizontal columns and 36,163 distinct coordinates checked by the placement/interior preflight. These include the original below-floor crop supports and fishery basin. No sites, plan state, fingerprints, or route records are altered. The script also reproduces canonical transfer selection, both original district waypoint routes, 40-block body and 8-block target corridor declarations, and the observed road's original 3-block half-width plus 4-block look-ahead coverage.

Sixteen comparisons against native receipts—four source services, two heights, and the existing west/warehouse-row and south placements—match **every declared walk point, the guard chunk count, and the fresh retained union**. This checks the calculation used for the otherwise unexecuted row placements. It does not turn those calculations into native acceptance.

## Exact result for the proposed top-row shift

Use the already observed source `(2584,75,-511)`. A west placement aligned to the top row changes the origin from `(2476,77,-532)` to `(2476,77,-509)`. The canonical transfer is `(2564,78,-511)`, at squared distance `20² + 3² = 409`, within the unchanged 576 maximum.

The top-row shift avoids the earlier northern fence band but intersects other saved trees, terrain, and structures. For example, `(2486,77,-461)` is `minecraft:spruce_leaves`, inside the plan's third-row first site. This coordinate is in declared chunk `(155,-29)`. It is part of the original whole-site empty-space check at both allowed floor heights, 76 and 77.

For the height-77 top-row candidate, 30,349 of the 36,163 preflight coordinates lie in the report's declared, saved full chunks; 5,814 remain physically unknown. At least 3,046 known coordinates contain an explicitly recognized solid or fluid. A single such witness suffices to reject construction. The exact block-type counts and the first three definite witnesses per origin are retained in the JSON.

The metadata score is also not clear-land evidence: of 8,486 columns, 1,022 map to known occupied lot types, 1,146 to known nature types, and 6,318 have no returned lot observation. A nature label is not proof of empty terrain, and unknown columns remain unknown.

## All original outer-row alignments examined

The representative table uses source `(2584,75,-511)` and floor height 77. Rows are zero-based. Rows 0–3 have an east lane endpoint at local X=88; the partial final row has its actual endpoint at local X=65. Every transfer in the table is `(2564,78,-511)`.

| East lane row | Origin | Known occupied metadata columns | Unknown metadata columns | Physically unknown preflight points | Definite saved blockers, at least | Fresh charged union | Union with the failed run's 134 chunks |
| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 0, proposed top row | `(2476,77,-509)` | 1,022 | 6,318 | 5,814 | 3,046 | 139 | 145 |
| 1, existing warehouse row | `(2476,77,-532)` | 1,357 | 5,644 | 0 | 2,462 | 128 | 134 |
| 2 | `(2476,77,-555)` | 2,054 | 4,134 | 0 | 1,685 | 127 | 142 |
| 3 | `(2476,77,-578)` | 2,498 | 2,913 | 7,826 | 1,145 | 135 | 160 |
| 4, partial final row | `(2499,77,-601)` | 4,434 | 2,798 | 15,446 | 1,936 | 138 | 169 |

The full JSON evaluates the four observed west source X coordinates `2580,2583,2584,2587`, all five rows, and both floor heights 76 and 77: 40 distinct origins. **Every origin has a definite saved obstruction.** The table is representative, not a claim that all legal translations have been enumerated. For source X=2580, the proposed top-row fresh union is 146 and additionally fails the 144-chunk bound; the other three top-row fresh unions are 139.

Fresh union means the candidate's complete geometry and road/walk guards plus all 48 initially charged physical probe coordinates: the original 45 loaded probe chunks and three adjacent storefront queries `(163,-35)`, `(165,-35)`, and `(168,-35)`. It does not mean the world was reset or the queries were actually repeated. A continued run must retain all 134 already charged coordinates; they cannot be discarded when a placement fails.

The saved blocks agree with the original eight native rejection positions: smooth stone at `(2518,76,-529)`, bricks at `(2530,77,-532)`, cherry fence at `(2512,76,-529)`, and spruce fence at `(2514,77,-526)`. Each original rejected origin and its saved block type is retained in the JSON.

## Existing south placements also fail

All four services were checked at both permitted heights. The following height-77 cases are enough to show why trying the south family first in a fresh run is not justified by this evidence:

| Source X | South origin | Known occupied / unknown metadata columns | Physically unknown preflight points | Definite saved blockers, at least | Fresh union | Example known blocker |
| ---: | --- | ---: | ---: | ---: | ---: | --- |
| 2580 | `(2545,77,-489)` | 1,180 / 4,810 | 19,747 | 1,474 | 124 | Cobblestone wall at `(2542,77,-487)` |
| 2583 | `(2548,77,-489)` | 1,180 / 4,623 | 20,140 | 1,291 | 123 | Stone at `(2545,77,-481)` |
| 2584 | `(2549,77,-489)` | 1,180 / 4,560 | 20,285 | 1,239 | 122 | Stone at `(2546,77,-481)` |
| 2587 | `(2552,77,-489)` | 1,180 / 4,485 | 20,768 | 1,044 | 124 | Stone at `(2549,77,-481)` |

These unions match the original measured-case receipts. More chunk headroom does not resolve the saved physical conflicts.

## Cached-city survey: no stronger already discovered pair

The original survey stopped at shared query 768 and reserved 256 of the unchanged 1,024 total query allowance for the selected city. Final discovery used 835 shared queries, with an 18,111 ms recorded metadata elapsed time inside the original 120-second deadline. Only observations made by the survey cut are used in the alternative-orientation survey comparison.

| Cached city rank | Observed lots in the survey inventory | Observed surface parking lots | Observed road-fronting surface parking lots |
| ---: | ---: | ---: | ---: |
| 0 | 169 | 7 | 2: `(166,-31)`, `(161,-32)` |
| 1 | 4 | 0 | 0 |
| 2 | 83 | 0 | 0 |
| 3 | 239 | 0 | 0 |
| 4 | 161 | 0 | 0 |
| 5 | 87 | 2 | 1: `(358,238)` |

Rank 5's second parking lot `(358,239)` is affirmatively not road-fronting: all four neighbors were observed. They are parking to the north `(358,238)`, office buildings to the west/east, and native nature to the south `(358,240)`. Its first parking lot has the observed road `(358,237)` to the north. Changing the Food orientation cannot create the missing second native road-fronting endpoint.

The nine eligible urban maps were only partially surveyed, with 79–83 of 100 cells observed per map. All remaining offsets are retained in the JSON. They predominantly occupy the planner's last-priority original road-grid rows/columns (local coordinate 2 or 7); this is **not** proof of their lot types. No unobserved parking, road, store, or clear Food footprint is inferred from that ordering.

The stale orientation assumption is real: `chooseSurveyCity` and final metadata source-side scoring still use the legacy east placement. The saved survey's only eligible hypothesis was rank 0, eastern source `(166,-31)`, western destination `(161,-32)`, and storefront `(163,-34)`, with 895 known occupied and 7,591 unknown columns. A metadata-only south orientation at that source scores just 128 known occupied columns, but has **7,961 unknown columns**. That low occupied count cannot justify promotion to a physically clear scene. The alternate orientations for all three observed road-fronting sources are retained in the JSON.

**Recommendation:** retain the failed result and do not schedule another native attempt for these row or south translations. Using the canonical outer-lane geometry consistently during bounded metadata ranking would remove a stale assumption, but it supplies no new eligible city pair and no positive physical siting evidence in this snapshot. A later discovery change should identify a concrete different candidate through the same bounded original observations before another full native attempt. It must preserve the shared query/deadline, 64-origin, 144-scene, source/destination, protected-volume, and 24-block gates. No production edits are included in this analysis.

## Limits

The script reads only coordinates in the failed report's 134-chunk declaration, even if other generated chunks happen to exist in the region files. It actually needs 77 of those declared chunks. Each read chunk is checked for its saved `minecraft:full` status and matching chunk coordinates. Unknown physical coordinates are counted separately.

The definite-blocker count uses a conservative list of vanilla solids and fluids, not a substitute implementation of arbitrary native `BlockState.canBeReplaced`. All other non-air names are preserved for inspection. It does not check living entities, all block-entity state, future native navigation, route enrollment, commissioning, save/reopen, or crash behavior. It provides sufficient negative witnesses for these 48 hypotheses; it cannot establish success for any hypothesis.
