# Native population lifecycle qualification

`runCityPopulationNative` and `runCityPopulationNativeReopen` are independent,
opt-in dedicated-server profiles. They use the existing storefront test mod
and the same pinned original runtime; they do not change the existing
two-shop or workshop acceptance profiles.

The fixture performs a bounded original CityWorld metadata search for a real
`HouseLot`, an eligible `GovernmentBuildingLot` (`City hall` or `Courthouse`),
and a `StoreBuildingLot` within the normal local employment radius. The
unchanged original nearest-city query has a 4,096-block discovery radius and
120-second budget. The fixture then reads only the original accepted site
verdicts already cached by that query, retaining only centers inside the
discovery radius. Reading those verdicts does not judge another site or load
world chunks.

With this preset, the nearest accepted city can legitimately have no municipal
district. The fixture uses the actual accepted site's radius and the original
vanilla selector's macro odds to forecast municipal map origins. This forecast
only chooses an original metadata query: the original planned map must report
`MunicipalContext`, and the original lot API must independently return the
eligible buildings. All local queries share one 90-second budget, a
1,536-block local radius and a total cap of 512 retained unique matching lots.
Reports preserve cached verdicts, forecast draws, actual planned contexts and
query timing, including failures. No forecast admits a property or employee.

The fixture loads only its declared rectangle, capped at 196 chunks. Absence
of a suitable native neighborhood fails qualification; it does not reclassify
another lot, widen the 96-block commute radius or replace generated terrain.
Metadata rejects a pair only when the minimum distance between its original
inclusive 16-by-16 lot footprints exceeds 96 blocks. The former five-chunk
center filter rejected original pairs whose centers were about 82 or 91 blocks
apart. This conservative query correction admits no physical route: loaded
original provider identities, same-city premises, complete furniture and the
actual three-dimensional doorway distance must still pass independently.
Reports retain both the metadata lower bounds and any actual observed doors.

The nearest civic lot is a scene anchor, not a guarantee of road access.
The preserved `native-population-07` trial qualified its house but rejected
the courthouse at `(74, -50)`: none of the courthouse's four adjacent lots
had original road metadata. That failure remains a failed trial.

After the original rectangle is completely loaded, the fixture can inspect
at most 16 eligible civic lots already returned by that same metadata query.
Candidates must lie strictly inside the unchanged rectangle and pass the
same conservative 96-block home-distance bound. They are ordered by squared
distance from the original home, then chunk X and Z. Only `peekLot` reads of
the candidate and its four already loaded cardinal neighbors are used; no
new lot query, chunk load or scene expansion is permitted. A candidate with
no original adjacent road is rejected before furniture is attempted.

The unchanged native observer still has to qualify actual doors, complete
reachable furniture and its physical road connector. Rejected arrangements
are restored. A qualified candidate must also share the original home's city
and have an actual doorway within 96 blocks; otherwise its declared furniture
is restored before proceeding. Only a selected candidate's furniture is
retained. The original house lot and scene rectangle stay fixed.
The fresh report records each candidate, original neighboring road chunks,
rejection or selection, actual measured door when available, and unchanged
loaded/forced chunk ownership. The checker independently reconstructs the
initial metadata ranking and original rectangle, the bounded ordered civic
candidate prefix, and the selected physical endpoint. It cannot accept a
different civic endpoint without that trace. Earlier reports that used their
original civic anchor retain their original verification path.

Workshop selection now follows the same loaded-scene discipline. The
metadata's initial workshop anchors the original rectangle. At most 16
original eligible store lots strictly inside that rectangle are considered,
ordered by squared distance from the original home lot, then chunk X and Z.
Each must pass the complete original workshop observer with actual equipment.
The `workshop_selection` receipt retains the exact ordered prefix, rejected
and selected lots, measured doors and unchanged loaded/forced chunk ownership.
The independent reader reconstructs this prefix before accepting a different
workshop. Older evidence without the receipt retains its original fixed-lot
verification; no earlier failed scene becomes a pass.

Before registration, the declared home furnishing is qualified against that
workshop's actual same-city doorway and the unchanged 96-block limit. A
rejected furnishing is restored before another original room is tried. The
home's existing legitimate bed can be complemented by one new complete bed;
an empty room still requires two. The per-room 32-arrangement cap includes
up to 16 single-bed arrangements. Every retained newly placed block must
belong to the actual accepted physical qualifier. The original doors, walls,
floors, roof and terrain remain in place. Registered endpoints never move.
This addresses the retained doorless initial store and the earlier home
room's out-of-range doorway without loading a different scene or treating
metadata distances as physical qualification. Actual native execution is
still required for this new selection source.

Declared fixture furniture consists of two complete beds, a lectern, a bell,
and the three workshop stations. Added furniture uses only existing empty supported
ground-floor cells. The production observers must independently qualify the
actual premises. The fixture creates no wall, floor, roof, road, lot,
household, employee, worker body, stock or money. Public permission-four
registration commands invoke the original property and household owners.
The original household's two adults must both be employable for this bounded
two-worker scene; a generated student is never changed into an employee.

Normal original Society ticks must hire a police officer and an engineer,
publish their original CityLife views at home, and physically navigate toward
their actual employers. The fixture neither calls `employ` or `payWork` nor
changes a resident's position, job, routine, destination, paid cycle or body
pose. Real Survival observer players use the ordinary login path; only these
observers are positioned by the fixture. A declared morning solar scene and
disabled new mob spawning isolate ordinary commuting without changing game
time, movement, payment cycles or arrival authority.

The fresh process stops only after both original residents have physically
walked, with at least one still more than six blocks from its employer on an
original pending commute. The stop retains exact original people, jobs,
destination and last observed actual positions. The second process reads the
same original Society state before observing the scene. Once the declared
chunks are loaded and observers log in, original CityLife alone must publish
the same civilian UUID at its saved actual position, resume real navigation,
reach the employer and earn the original funded wage. A saved location or
an absent body cannot earn a new wage.

CityLife body views are intentionally transient and are not serialized as
another person owner. A diagnostic body tag verifies continuity within each
process; it is not required to survive restart and grants no runtime
authority. The cold proof checks the original biography, saved actual
position, first republication and renewed navigation. It never asks runtime
code to change its transient-view policy for the test.

The test-only `NativePopulationPublicationObservationMixin` observes the
original `CityLifeService.createView` return. It records the original person
UUID, published entity UUID, the person's saved cell at that call, requested
spawn cell, exact published position, native tick and visible-body count. It
changes no method result, original owner or body. Each observed resident must
have exactly one successful publication in that process. On reopen, the
publication must use the cell decoded from the fresh process's primary
Society checkpoint and the original `.5 / integer / .5` position. The later
first movement poll may follow an ordinary native movement tick; publication
or integer-cell quantization is never added to walking distance.

Every commute observation also retains its actual visible UUID/count. This
is a visible-body observation, not an independent enumeration of hidden
entity sections. The original `mayPublishView` guard excludes a UUID still
owned by those sections; its hidden/reveal controls are a separate native
qualification. The within-process diagnostic witness detects replacement
of an already observed visible body. Each walk report retains its existing
per-tick `maximum_step`, first and 20-tick position/navigation samples, and an
`arrival` snapshot at the already-qualified original wage event. Recording
these values adds no movement, wage or arrival authority.

One worker may already have earned its wage before the fresh stop. The cold
process must preserve that worker's paid cycle, employer, gold and original
employer wage total. Its reopened `paid_tick` remains zero and it records no
new arrival receipt. Only the previously unpaid commuter must complete a new
observed walk and funded arrival. Both workers still require their original
saved-cell publication and uninterrupted visible-body observations.

### Coherent original observation at the stop

An arbitrary last probe frame is not an original CityLife checkpoint. The
ordinary `tickPhysical` local-walker hook runs only when the original body's
tick count is divisible by ten. `materialize` also observes positions through
the budgeted original Society update. `CityLifeService.stopped` clears runtime
maps; it does not capture every last pose, and the saved-data writer encodes
the original owner as it stands. An entity-leave observation is not a promised
pre-save synchronization. A current physical pose and an older original
observed cell can therefore both be legitimate between those observations.

The test probe registers its `ServerTickEvent.Post` listener during
`ServerStarted`, at `LOWEST` priority, after the already registered static
Society bridge. This order was checked against the actual pinned
`net.neoforged:bus:8.0.5` JAR, SHA-256
`705e24f37752809499a5cd0c7dd31eaabf3d933c5d3b2060168e94e9ef62593a`.
`ListenerList.register` appends to that priority's `ArrayList`; cache building
preserves the list order, wrapper unwrapping uses the same index, and dispatch
invokes array indices in increasing order. The exact class hashes, retained
method bytes and resolved invocation observations are in
[eventbus-order.json](verification/native-population-observation-cut/eventbus-order.json).
This was read-only Python inspection of pinned bytes, not native execution.

Both existing successful completion conditions additionally wait until each
original person's observed cell equals its actual body's block position.
The probe records a `checkpoint_cut` containing that tick, UUID, original
saved cell, actual position and visible-body count. It never writes the
position to make the check pass. Observation and completion remain once per
native tick, after that tick's original Society work; the 12,000 movement-tick
and 20-minute wall limits are unchanged. If the existing success conditions
and a coherent cut do not coincide within those bounds, the trial fails.

The independent checker now requires this explicit cut to agree with the
live report and the actual stopped primary, then binds cold publication to
that original saved cell. Older reports without a coherent-cut receipt cannot
establish this stronger end-of-process observation. Native execution of a
new source remains necessary; parser controls alone do not prove the wait
will succeed in a generated scene.

The reports retain exact source/class/runtime hashes, declared metadata and
furniture, movement samples, original employer wage evidence, money
conservation and original stopped-owner hashes. The reopen preparer rejects
changed source, compiled classes, dependencies or original stopped owners.
Use a new run label for each fresh trial and preserve failed scenes.

```text
GITHUB_SHA=<exact clean source commit>
-PfullPackRuntime=true -PcityRuntime=true -PtransportRuntime=true
-PcityProviderPreview=true -PcityPreviewRun=<new isolated label>
runCityPopulationNative
runCityPopulationNativeReopen
```

## Independent evidence verification

Run the read-only Python checker against the retained exact source worktree,
compiled outputs, original runtime JARs and both stopped processes:

```bash
python3 tools/verify_native_population.py \
  --directory /absolute/frozen-repo/addon/build/city-population-native-RUN \
  --expected-source EXACT_40_CHARACTER_SOURCE_COMMIT \
  --repo /absolute/frozen-repo
```

`--build`, `--built-runtime` and `--runtime-directory` can point to separately
retained original artifacts. They change file locations, not the expected
source or hashes. The verifier reads the requested immutable git object and
checks every original source input, compiled class/resource and pinned
runtime artifact against the native preparer's manifest. A newer checker
checkout need not pretend to be the older native source, and the newer
checker is not inserted into that older source inventory. Pinned original
configuration inputs are also checked. Normal NeoForge rewriting of its own
`fml.toml` after startup is not treated as a new acceptance gate.

The checker requires passing fresh and reopen reports and their completed
stop receipts, distinct process IDs and sessions, a later timestamp, exact
report hashes, all four original owner hashes and final-world equality. It
uses the existing bounded strict JSON and NBT readers. In particular, it
decodes the original primary Society CityLife payload and independently
recomputes the schema-3 physical registry fingerprint. HOME and POLICE use
their nonretail qualifiers; WORKSHOP retains the separate native retail lot
identity and actual three-station qualifier. A school cannot serve as the
eligible government building, and no invented retail classification is used
for a home or civic building.

Original deterministic household/resident IDs, names and ages, property
owners, employer rosters, jobs, pending destinations, paid cycles and saved
observed cells must agree. The verifier checks the original 96-block doorway
distances and fixed scene rectangle, exact publication receipts, per-tick
visible-body counts, sampled navigation and the actual paid-arrival position.
It recomputes original money conservation, including both 200-unit resident
grants, both 5,000-unit employer accounts and the original 40/45-unit salaries.
The existing workshop restock purchases are transfers to the original
treasury and are included in those balances; this population scene does not
qualify that legacy restock as physical construction-material production.

Sparse position samples are cross-checked against actual reported distance
and the per-tick maximum from the exact compiled native probe. They are not
a reconstruction of every intermediate pose. Missing publication, body,
movement or paid-arrival evidence is a rejection, not an inferred pass.
The earlier frozen source `854adce44bc3e0972a466435549ed466aa014413`
predates the new publication receipts; its reports cannot establish this
stronger claim. Source `cf2b5357e1be9dfb4fdf5b03dd0d458024346433`
includes the read-only observers. The preserved native-04 and native-05 fresh
trials both failed furnishing before registration; the checker rejects their
actual failed status without claiming any household, commute, wage or reopen.

Synthetic rejection controls run with:

```bash
python3 -m unittest tests.test_native_population -v
```

Those controls include modified source/classes/runtime, missing stopped
owners, duplicate or substituted residents, balanced but unearned wages,
cold doorway fallback, repeated publication, duplicate visible bodies,
missing navigation, discontinuous movement and the already-paid-worker
reopen case. Their generated JSON/NBT and placeholder classes are parser
inputs only; they are never native execution evidence.

Successful compilation of these profiles is not an executed population
qualification. Actual result reports, source identity and limitations must be
retained separately. This scene also does not establish a native vehicle
accident, police dispatch to that accident or funded towing.


## Versioned workshop plaza access (qualification pending)

The Windows seed-9 failure retained in `verification/regional-windows-20261209` found real workshop doors facing a native `ConcreteLot` plaza, with no road adjacent to those shop chunks. The direct-road observer continues to use its original algorithm and receipts whenever a cardinal neighbor is an original road or remains unknown. Only four known nonroad neighbors select the separate plaza policy for a workshop.

The new receipt names one or two actually traversed native plaza lots and one actual terminal road lot. The provider capability defaults to denial. The pinned adapter admits only nonschematic, nonretail, nonroad `ConcreteLot` metadata with no interior label. Off-lot plaza columns must use the bound native sidewalk palette, retain actual dry support and head clearance, and intersect no registered facility. Arbitrary foundations, roads, private buildings and unknown metadata cannot substitute for a plaza. A bounded 7-by-7 read of already cached, loaded metadata orders road hypotheses without planning native lots or requesting terrain.

The actual connector still has at most 33 contiguous columns, one step of vertical change per column, a 256-column physical read budget and at most 16 doorway attempts. It must traverse every declared plaza, no undeclared land, and end at the exact declared original road. The original 196-chunk scene cap, 96-block actual home/workplace doorway limit, furniture bounds and fixture heaps remain unchanged. A new access policy cannot move or reclassify an existing registered business. Legacy direct-road canonical forms and save schemas 1–3 remain unchanged; schema 4 is used only when the registry contains a versioned plaza receipt.

Before original economic registration, a new native plaza qualification briefly places one stone head obstruction at the first actual saved plaza column. The exact same endpoint must match before placement, fail with the real obstruction, and match after the exact original air state is restored in `finally`. The native report records the actual position, block identities, before/blocked/restored outcomes, unchanged loaded/forced chunk ownership and still-empty original economic owners. The cold process must not repeat this control. This is a temporary rejection control, not terrain clearing or a constructed access route.

The independent population reader reconstructs the exact saved access identities and canonical form, rejects untraversed/duplicate/foreign lots, requires matching native plaza/road observations inside the original frozen scene, and checks the obstruction witness against the first saved plaza column. Synthetic reader and save tests are controls only. Actual fresh/reopen, original identity, physical navigation and conserved wage requirements remain mandatory; this implementation paragraph does not claim those runs have passed.


The [original hosted two-process proof at exact0d455b9](verification/regional-hosted-population-0d455b9-passed/README.md) now passes generated household registration, original identity/saved-cell reopening, actual local walks and conserved attendance wages. Its complete source/runtime manifest and original process owner snapshots are retained. This source-specific result does not qualify later source or the regional freight/production/recovery chain.
