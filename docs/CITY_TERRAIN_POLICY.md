# Bounded initial city terrain survey

Fresh worlds that explicitly enable physical cities now survey raw terrain before
publishing their country city plan. A site can retain its original position, move
to a nearby suitable position, or remain a logical country site without physical
city admission. This is an optional development addition to the Phase 4.1 adapter.
The active `0.5.0-alpha.1` pack and completed Hunter Society services remain unchanged.

## Placement policy

The policy is `sampled_native_grade_v1`, checkpoint policy version 1. It processes
countries and cities in stable ID order. For each site it tries the original
center, then eight neighboring centers one site radius away along the axes and
diagonals. Equal-distance candidates use Z then X order. The complete footprint
must remain within its country and avoid every other city footprint before any
terrain query is made. Previously accepted moves and not-yet-processed original
sites participate in those checks.

Each candidate samples its center, four corners and four edge midpoints. A shared
five-by-five lattice limits work to 25 coordinate pairs per site. Every accepted
candidate must satisfy all of these screening rules:

| Measurement | Bound |
| --- | --- |
| Raw water coverage | All nine sampled ocean-floor and surface heights agree |
| Sampled ground relief | At most 12 blocks |
| Estimated cut at a sampled point | At most 8 blocks |
| Estimated fill at a sampled point | At most 8 blocks |
| Estimated native city-level span | At most one level |

Native heights are first-free Y values; ground comparisons use the occupied block
one below. The grade estimate follows the pinned native thresholds 75, 83, 91,
99, 107, 115, 123 and 131, with ground 71 plus six blocks per level. The adapter
does not override native elevation or place terrain blocks itself.

If no candidate passes, the original logical coordinates remain in the country
ledger and the site's physical city factor is zero. No unsuitable fallback is
silently admitted. The Countries screen reports the admitted and moved counts
and explains when planned sites remain unbuilt. This small search can reject a
site even when suitable land exists farther away; it is not a global search for
all habitable land in the country.

## Sampling and performance bounds

Production uses the current overworld `RandomState` and the exact native
`NoiseBasedChunkGenerator` implementation. It calls `getBaseHeight` with
`OCEAN_FLOOR_WG` and `WORLD_SURFACE_WG` against a detached height accessor.
It does not reconstruct a production seed state, request chunks, inspect native
city planning caches, or retain the world in a sampler. Unknown generators,
including unreviewed subclasses, receive persisted `UNSUPPORTED` decisions with
no samples or physical admission.

The maximum configuration has 32 countries with nine sites each. The fixed work
bound is 7,200 coordinate pairs and 14,400 native height calls. A session cache can
reduce actual calls when sites share coordinates. Diagnostics record requests,
unique pairs, actual height calls and elapsed time. Elapsed time never changes a
decision, and these limits are not a frame-rate or world-loading-time guarantee.

## Saved worlds and failure handling

Initial placement requires all of the following: an uninitialized world, a
newly-created country ledger with fresh-file provenance, an exact world-path and
owner handoff with physical cities enabled, and no existing physical-city
checkpoint. The country-state batch is validated in full before any site moves.
Applying it consumes the initial-placement opportunity even if no sites moved.
Restored country state is never eligible for this operation.

New opt-in worlds save schema 2 of `huntersgates_physical_cities`. It binds the
world seed, policy version, complete decisions and selected sample points to a
canonical SHA-256 fingerprint. The country geometry has its own independent
fingerprint. Rejoin restores and validates these decisions without any terrain
sampler. Names and policies do not participate in placement fingerprints.

Schema 1 worlds retain their existing activation and geometry behavior; they
are not surveyed or relocated. Missing or disabled old-world checkpoints do not
authorize a retrofit. Unknown fields, future schema/policy versions, malformed
records and mixed legacy/terrain fields are quarantined and preserved by value.
Unreadable files are never overwritten. A mismatched country/city checkpoint
pauses new physical generation and leaves existing blocks intact.

Minecraft normally saves the country and physical-city ledgers as separate files.
They do not form an atomic two-file transaction. A partial save therefore fails
closed on the next load; it never triggers an automatic resurvey or repair.

## Verification boundaries

Pure tests exercise deterministic relocation, borders, overlap, exact sample
accounting, maximum workload, native-grade thresholds, fingerprints and immutable
restore. Native GameTests exercise the real noise implementation, unsupported
generators, cache accounting, unchanged native chunk holders/tickets, compressed
NBT roundtrips, malformed records, split ledgers and legacy compatibility.

The rendered save/rejoin fixture uses seed 9 with one 1,024-block country and one
regional site. Native calibration selected this case because its capital moves
from `(1, -7)` to `(-95, 89)` and its regional site stays at `(-357, -327)` under the
unchanged policy. The earlier showcase seed `4781901` remains a wet-ground rejection
case; its historical screenshots do not demonstrate the new terrain policy.

The local exploration recorded all 197 fixed cases rather than discarding
rejections: the original showcase case, the original six large-country seeds,
and seeds 0–63 in the three configurations below, with duplicates removed.

| Country side / regional sites | Cases | No admitted sites | One | Two | Three |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1,024 / 1 | 65 | 56 | 8 | 1 | 0 |
| 8,192 / 2 | 68 | 61 | 7 | 0 | 0 |
| 8,192 / 8 | 64 | 34 | 24 | 4 | 2 |

Counts include the capital. Six eight-regional-site seeds admitted at least two
regional sites: 3, 19, 23, 32, 41 and 50. The first two are the pinned rendered
fixtures: seed 3 selects city IDs 5 and 7; seed 19 selects IDs 1 and 3 while also
admitting ID 8. The policy is deliberately conservative: these results do not
support a claim that most planned sites become physical cities. A broader land
search and terrain construction remain future Phase 4.1 work.

Normal CI retains ten native calibration cases: the original seven plus the
three selected rendered fixtures. The complete fixed exploration is repeatable
with `-PcityTerrainExplore=true`; it is test-only and never rerolls a real world.

A separate rendered audit creates two genuinely fresh worlds for each explicitly
pinned seed, 3 and 19. It selects the lowest two admitted regional IDs from a country with
eight logical regional sites and compares fixed seven-by-seven chunk manifests.
The player remains at spawn until generation and comparison scans finish. The
second world reverses every explicit FULL request, while native generation events
independently establish the reversed regional discovery order. The audit requires
98 complete build-height block-ID hashes, counts and native metadata to agree,
with exactly 196 explicit FULL requests per pair. Native dependency, spawn and
client loading remain additional work.

Retaining a completed chunk happens only after its ordered FULL request returns;
the test never pre-tickets its entire manifest. It requires cold targets before
the first request, distinct save folders/native providers, removal of the old
world's plan, and release of every test ticket. Six native UI/city screenshots
per pair bind the actual selected city IDs and measured physical samples.

These checks cover two reversed regional discovery/request orders, not every
possible internal scheduler order. Hashes include block registry IDs and exclude
mutable block-state properties. Automated spectator captures are not human
physical-input playtests or final visual approval.

Nine sampled points can miss narrow rivers, ridges and caves. Raw-noise cut/fill
estimates do not measure actual earthwork volumes. Complete foundation support,
shorelines, slopes, native structure conflicts and adjacent terrain smoothing
still need broader generated-terrain acceptance. Intercity roads, transport,
furniture and civilian facilities remain later roadmap work.
