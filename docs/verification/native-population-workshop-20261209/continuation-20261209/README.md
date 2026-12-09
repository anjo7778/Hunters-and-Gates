# Bounded population scene continuation — 2026-12-09

**No population source change or new native retry is justified by this scene.**
This read-only continuation binds the original failed `population-08` report at
`730680b2081f491c3bf41b07f6e06723f907e642` and source inspected at
`2167d0fbed5a3687189a2fd63a94b5bfc09d42c5`. It reuses the
[original native result](../../native-population-730680b/README.md) and
[saved-door diagnosis](../README.md); neither was rewritten. The original
home and City hall qualified, the selected workshop failed, and no household,
employment, commute, wage or cold-reopen qualification followed.

## Joint selection already exists

`NativePopulationProof.cluster` enumerates every eligible home/civic/store
combination before choosing the minimum distance score. It does not lock the
first home before comparing alternatives. Replaying its original inclusive
lot-footprint bounds over the retained 70 records gives 26 houses, nine
eligible civic lots and 31 stores. The original metadata query already
required `isShop` for stores; the report omits that redundant boolean.

There are **66** structurally plausible triples under the source's existing
196-chunk cap. **16** have independently padded rectangles of at most 143
chunks. That is an area count, not permission to shift the original scene:
only **three** padded rectangles fit wholly inside the fixed original
`[71, -54, 83, -44]` rectangle. All three retain home `(76, -51)` and the
doorless selected store `(80, -47)`. Every participating lot in all 66 triples
is already strictly inside that original rectangle.

| Role | Exact participating chunks across all 66 triples |
| --- | --- |
| Home | `(75,-52)`, `(76,-51)`, `(79,-52)` |
| Civic | `(73,-50)`, `(73,-47)`, `(74,-50)`, `(74,-47)`, `(75,-46)`, `(78,-47)`, `(78,-45)`, `(79,-45)` |
| Store | `(80,-47)`, `(80,-46)`, `(80,-45)`, `(81,-47)`, `(81,-46)` |

[joint-candidates.json](joint-candidates.json) retains every triple in the
original stable score order, its rectangle, and the separate participating
sets for all three counts. Enumeration does not allocate those rectangles.

## The later home door does not preserve the furniture qualification

Production `NativeStorefrontObservation.observe` chooses the first **fully
qualified** doorway in a deterministic bounded scan. Both saved exterior
doors, `(1230,65,-811)` and `(1230,65,-805)`, face the same east road from the
same original HouseLot. The later door is not a more road-facing entrance.

The saved-block check floods all four-neighbor, two-high air columns on the
same floor inside the lot. It deliberately ignores support, roof, road,
permissions, connector checks, scan order and the native column budget.
Consequently, it is an **over-approximation of potential native same-floor
reachability**, not an implementation of the native observer or navigator.
A positive result cannot establish admission. A missing bed even from this
larger reachable set is a necessary-condition failure under the unchanged
observer. Interior doors remain blocks, as in the observer; they are never
converted into walkable air for this diagnosis.

The admitted entrance reaches four clear columns adjacent to both admitted
red beds. The later entrance reaches 19 clear columns adjacent to **no saved
bed**, including the original yellow bed. Choosing that entrance would not
retain the same bed qualification. Production also freezes the exact doorway
in the endpoint receipt and rejects a different doorway for the same already
registered facility. No endpoint, furniture or production policy was changed.

Of the prior 12 distance-only hypotheses, 11 need that later door. The sole
other home needs courthouse `(74,-50)`, already rejected natively for missing
road metadata. Store `(80,-46)` remains wholly unqualified: its west neighbor
`(79,-46)` has no retained original `LotInfo` road classification, and saved
fountain-like appearance cannot supply or disprove that authority.

## Unused allowance does not imply an unvisited candidate

The original trace contains eight accepted cached cities inside the
4,096-block discovery radius and exactly one positive municipal forecast,
map `(70,-50)`. Original planning verified `MunicipalContext` there. Its sole
1,536-block query returned 70 of the maximum 512 records. The entire local
phase took 4,726 ms; that query received 89,032 ms from the shared 90,000 ms
budget.

The retained [original API and generator sources](../../regional-native-metadata-survey-20261209/source-manifest.json)
show that `searchLots` ends at radius exhaustion, quota plus one ring, or the
deadline. These observations support radius exhaustion here. Although the
fixture has an outer success break, there was no second positive forecast to
visit. Removing it or repeating this query has no evidence-backed benefit.
This conclusion covers the original inventory and radius, not all possible
cities or physical admission of every returned lot.

## Reproduce and verify

The program requires the unchanged stopped world and this retained evidence;
it does not require historical Git objects. Read-only ancestry checks found
that local commits `730680b` and `d2771e8` are not ancestors of published
`2167d0f`. The five source files used here are byte-identical at `730680b` and
`2167d0f`. One compressed copy of each is retained in
[original-source](original-source/manifest.json), with exact commit, original
path, SHA-256 and Git blob provenance. Their hashes also match the separately
retained original `population-source.json.gz` manifest. The script pins these
known hashes and verifies the copies directly, so a published clone needs no
unpublished local commits. It reads only existing metadata, retained sources
and saved region bytes; it does not launch Minecraft or mutate the world.

```bash
python3 docs/verification/native-population-workshop-20261209/continuation-20261209/inspect_joint_candidates.py \
  --world /workspace/scratch/9d34ff152c3f/native-runtime/population-730680b/addon/build/city-population-native-population-08/world \
  --check docs/verification/native-population-workshop-20261209/continuation-20261209/joint-candidates.json
```

Use `--output` instead of `--check` to write a separate reproduction. The
script verifies the prior four evidence-file hashes, exact failed report,
original region hash and retained upstream source hashes; it records the
two source revisions and every decompressed chunk read. `SHA256SUMS` covers
this continuation's script, JSON, note and deduplicated source evidence. The
96-block commute, fixed 143-chunk scene, shared metadata allowance, original ownership and complete
physical qualification remain unchanged. Further work needs new evidence
within those constraints, not a blind retry of this failed neighborhood.
