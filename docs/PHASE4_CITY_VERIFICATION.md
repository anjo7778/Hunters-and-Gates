# First physical country-city verification

This is the historical first-generation proof. The subsequent
[terrain policy and independent-world audit](CITY_TERRAIN_POLICY.md) adds bounded
placement decisions; the original wet-ground seed below is now a rejection case
for fresh worlds. Earlier saved schema-1 worlds retain their original placement.
The later [Phase 4.1 acceptance record](PHASE4_CITY_ACCEPTANCE.md) records the
complete historical pass on `f850c51b658d1b273120e8f1888d1b00a6d98e7c`, the
subsequent shutdown failures at `6f3c795f30bffc667a3f2e74a4423186fe95a596` and
its PR checkout, and their closure at corrected implementation
`a2b989f82ea0d0be497743e4dfc4dc4d6af3fe64`. That corrected source and PR checkout
`5f300a96330d21af8e595a697c87c11575ddd065` share tree
`e237a56f17df5f16c4f9133f63f5139333cc422e` and passed the full native, rendered
and compatibility gates. Its current acceptance supersedes earlier status
language; nothing in those later results changes what the historical source below
tested or activates the optional city integration in the managed pack.

The first optional Phase 4.1 integration has passed actual Minecraft generation
and same-world save/rejoin. This is a bounded development result for one normal
world, not completion of the wider country terrain and transport requirements.
The active pack at this historical run was `0.5.0-alpha.1`; the subsequent settings
release is tracked separately. Lost Cities was not added to its manifest or
release lock by this change. Hunter Society and the completed Phase 3 services
remain regression requirements.

## Reproducible source and first successful evidence

| Item | Recorded identity |
| --- | --- |
| Review | [PR #14](https://github.com/anjo7778/Hunters-and-Gates/pull/14), `feature/phase4-city-foundation` |
| First successful source head | `125c16f12a121d907f45d1ab2ead33b11a68947a` |
| Tested PR merge | `95502f0221ae30ec0e4903c1d76bd75a1380de0b` |
| Identical source tree for head and merge | `d70cb1071668f6fe99d0699cff408495245a30d6` |
| Source, native and rendered run | [46662024464](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46662024464) |
| Exact active-pack compatibility run | [46662024333](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46662024333) |
| City artifact | `huntersgates-rendered-cities-95502f0221ae30ec0e4903c1d76bd75a1380de0b`, artifact `15495926492` |
| City artifact ZIP SHA-256 | `208ba7540ccfa0014ecbeab38d361bbed079ac1940bdc8ea7107e7dc35fe91d8` |

The initial artifact was downloaded, its archive digest verified, its JSON and
four PNGs validated with the verifier from the matching source, and the images
inspected. GitHub retains these CI artifacts for seven days. The source, workflow,
fixed fixture and verifier remain in the repository so the run can be repeated.
The PR's required checks validate later revisions independently; this table keeps
the first successful observation tied to its actual source rather than assigning
old evidence to a newer commit.

The first successful run passed:

- **147 Java unit tests**, including immutable geometry and exact-world handoff.
- **350 native GameTests** in the regular full development runtime, **353** with
  the optional city runtime, and **226** with Hunter Society absent.
- **2,157 existing rendered-client checks and 275 screenshots**, with the optional
  city mod absent from that ordinary runtime.
- **50 city-client checks and four screenshots**, with Lost Cities present.
- The unchanged active pack's compatibility job. No prerelease was published.

## What the generated world actually demonstrated

The fixture uses Minecraft 1.21.1, NeoForge 21.1.259 and the exact Lost Cities
`1.21-8.4.8` pin documented in [LOST_CITIES_ADAPTER.md](LOST_CITIES_ADAPTER.md).
It opens the real world creation and Countries screens, selects a normal-noise
world with seed `4781901`, applies one country of side length 1,024 with one
regional site, and turns the default-off **Physical cities** choice on.

The server activates `huntersgates_modern_v1` and the expected geometry fingerprint:

`10a13f3cfae3ea5d199ec032d15c2381d474593af22e06c03f062cc5487271c6`

| Observed item | Capital | Regional city |
| --- | --- | --- |
| Country / city ID | `0 / 0` | `0 / 1` |
| Saved center X, Z | `16, -10` | `-353, -335` |
| Approved footprint radius | 96 blocks | 64 blocks |
| Generated building chunk X, Z | `1, -1` | `-23, -21` |
| Native building type | `building3` | `shopping_open01` |
| Manufactured blocks in building sample | 782 | 1,543 |
| Glass blocks in building sample | 108 | 53 |
| Manufactured vertical span | 10 blocks | 27 blocks |
| Generated street chunk X, Z | `1, -2` | `-25, -23` |
| Paved columns / columns with three clear blocks above | `256 / 180` | `224 / 224` |
| Complete clear paved 16-column lines | 6 | 14 |
| Candidate FULL chunk requests | 3 | 10 |

Both samples used native ground height 71 and reported no native ruin or
explosion. A separately generated outside chunk at `10, 8` had city factor zero,
native `isCity=false`, and no assigned native building. Its terrain may contain
independent non-city features; this check does not prohibit other mods' structures.

The fixture saved and disconnected fully, reopened the same folder, and verified
the native profile, complete site geometry, and **all five sampled block hashes**:
capital building/street, regional building/street, and outside terrain. The hashes
cover every block registry ID in each recorded chunk/Y slab, including street
clearance. They deliberately exclude mutable block-state properties.

The four real captures are `cities_creation`, `capital_skyline`,
`regional_skyline`, and `city_rejoined`. City captures identify their country/city,
observer position, geometry fingerprint, and measured building/street chunks.
The images show native buildings, paved local streets, sidewalks and open plots.
They are automated spectator observations, not human input or final visual approval.

## Bounds and evidence integrity

The first run used **19 explicit fixture FULL chunk requests out of a 104 limit**:
13 city candidates, one outside chunk and five save/rejoin rereads. Each city
search is limited to 49 candidates. Native non-city candidates are skipped and
counted within that same budget, preserving native structure avoidance while
still requiring a real building and street at both sites. The follow-up report
adds `native_noncity_candidates`; old artifacts are checked with their matching
verifier instead of inventing a counter for them.

Ordinary spawn preparation and client render-distance loading are additional
Minecraft work. The 19-request figure is not a total world-generation count,
frame-rate benchmark, or promise of real-world performance.

The verifier checks source identity, exact fixture settings, geometry, native
version, block-count consistency, required physical thresholds, sample bounds,
request accounting, all five persisted hashes and screenshot identity. It decodes
PNG pixels and checks dimensions, sampled colors, CRCs and file hashes. Its
negative tests use explicitly synthetic inputs to ensure missing or inconsistent
evidence is rejected; those inputs are not presented as Minecraft output.

Run the same gate in an isolated checkout with Java 21 and a display:

```bash
python tools/fetch_addon_dependencies.py --full-pack
cd addon
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true runGameTestServer
./gradlew --no-daemon -PfullPackRuntime=true -PcityRuntime=true runCityClientSmoke
cd ..
python tools/verify_city_smoke.py
```

CI supplies the exact source identity through `GITHUB_SHA` and uses Xvfb/software
OpenGL. To validate a downloaded artifact, use the verifier from that artifact's
source with `--evidence /absolute/path --expected-source FULL_COMMIT_SHA`.

## Remaining acceptance at this historical source

The result proves one fixed-seed world plus reopening that world. It explicitly
records `generation_order_comparison="not_run"`: the capital can generate during
spawn preparation, so reversing later visits would not establish independent
generation order. Multiple seeds, genuinely independent exploration orders,
terrain surveys, foundations, slopes, coast/river handling and representative
native structure conflicts still need dedicated acceptance.

The country footprint controls city eligibility. Native terrain smoothing may
touch adjacent newly generated terrain. Buildings and local paved streets do not
establish an intercity road graph, vehicle driveability, furniture integration,
civilian facilities, railways or public transport. Those remain the accepted
later subphases in [ROADMAP.md](ROADMAP.md).
