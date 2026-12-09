# Native Food livestock process restart

## Status and scope

The fresh process pair **passed at
`005fb13544fb863a969135554950bb41fa6add3c` on 9 December 2026**. The
[retained original evidence](verification/livestock-restart-005fb13/README.md)
contains both native receipts, the actual single-case resume XML, normal-stop
receipt, exact launch/source identities and the original cut and final files.
The independent checker passed on those retained files.

| Actual stage | Result |
| --- | --- |
| First process | PID 49, intentional exit 73 after 36.865 seconds; retirement primary complete, original old cow section unchanged, no output credit |
| Second process | PID 129, normal exit 0 after 41.487 seconds; retired original disk cow canceled, 23 surviving original animals loaded, one native harvest retry denied, zero beef/leather |
| Original owner and money | Healthy after normal stop; original job and rosters retained; total original money unchanged at 67,560 |
| Independent controls | Exact clean source prepared and compiled; 30 Python checker tests passed; complete original-file verification passed |

The earlier harness at `e0b17f329afabd901020aa83c3b2ecfedc954ad2` remains a
[failed attempt](verification/livestock-restart-e0b17f3-failed/README.md). Its
first native process reached the intended cut, but the host rejected a valid
partial final region sector before starting resume. Read-only examination also
identified the ordinary-routine expectation that required correction. That old
world was not resumed or promoted to acceptance. The successful pair used a new
disposable world from the revised exact source.

The pass covers only the precise process boundary and profile below. It does
not qualify the full regional economy, arbitrary interrupted file writes,
whole-filesystem power loss, animal attendance, legacy-herd migration or every
birth/death interruption. Compilation and synthetic checks remain distinct
from the actual native process evidence.

This profile covers the prospective roster authority in the original
`FoodSavedData` and one canonical paid livestock harvest. The baseline includes
Hunters and Gates' Food implementation and the pinned Society, city and
transport runtimes, while the optional Food mod suite is absent. Its exact
runtime profile is:

```text
pack-cities-transport-society-legacy-city-provider-no-food-mods-no-currency-mod-preserve-baseline-no-tacz
```

The receipt scope is `optional_food_absent_custody_component`. Reusing the
existing workshop preparation tasks supplies the normal dedicated launcher and
its source manifest; it does not run the workshop or city-food scenarios. The
host overrides their flags and enables only this livestock case. The existing
two focused Food component controls remain separate and unchanged.

The underlying ownership rules, including native outer schema 1 versus 3 and
inner `FoodEconomy` schema 1 versus 2, are documented in
[Native Food livestock custody](REGIONAL_NATIVE_LIVESTOCK_CUSTODY.md). This
fixture starts with an unused original owner and obtains its authoritative
rosters through ordinary fresh founding. It does not migrate a legacy herd.

## The precise process boundary

The single cut is `retired_food_before_entity_save`. Both stages use the normal
dedicated server. `GameTestServer` creates new level data and cannot establish
the required cold load of the original `level.dat`; the fixture rejects it.

The first stage, `fault`, uses the actual operator commission, normal complete
nineteen-site district plan and original bounded construction method. It
requests exactly **56 distinct chunk tickets** around the fixed district origin
`(4096, 192, 4096)`. Construction still advances through the original cursor in
at most 256 placements per call. Founding supplies the original eight land
animals and sixteen fish, including three cows, three chickens and two pigs.
The declared ticket set is a fixture boundary, not a claim that the server has
only 56 chunks loaded in total.

The fixture withdraws only the actual finite commissioning inputs to select
the existing `huntersgates:herd_harvest` recipe. Original scheduler visits
reserve the job and pay the original rancher before native production is
allowed. The work gate isolates this canonical recipe and prevents deliveries,
purchases and eating; it does not invent a job, stock, deadline or wage record.

The resulting interruption proceeds in this order:

1. With the exact cow still alive in its original section, complete a native
   world save, including the original Food primary, entity regions, physical
   district regions and `level.dat`. Wait for the native I/O barrier and retain
   hashes of the declared files.
2. Read the cow's actual original entity section through native storage. The
   detached read is asynchronous so native decoding can use the server thread.
   Its saved body is a read-only witness and never becomes a live replacement.
3. Move the same live cow across a loaded chunk boundary inside its unchanged
   livestock premises. This explicit fixture movement is not a navigation
   claim.
4. Invoke production through the original ready, paid job. Normal custody
   removes the cow's UUID from the active roster, saves and independently
   verifies the exact original Food primary, then discards the actual cow.
5. Inside the successful native production callback, before returning to the
   economy's output-credit code, verify the original pending job, seven active
   land identities, two surviving cows and zero beef/leather. Check that only
   the original Food primary changed since the completed native checkpoint.
   The old entity region must still have its original checksum.
6. Write the observation receipts and call `Runtime.halt(73)`. There is no
   normal shutdown, fixture cleanup, further entity save or economic output
   credit between this verified Food barrier and process termination.

The intentional exit code 73 is necessary for this cut: an ordinary shutdown
would normally flush the discarded cow out of its saved entity section. The
fault report has `status="cut_ready"` and `passed=false`; reaching the cut
alone is not a qualification.

## What the second process must prove

Before launching `resume`, the host checks that the original world files still
match the cut hashes. It independently decodes the original Food primary and
the exact old native entity chunk: the cow's UUID must be absent from the
authoritative roster while remaining present in the old native section with
its original species, site tag and chunk position. The host reads the bounded
Anvil entry directly; it does not scan the world for a convenient animal.

The second process opens the same untouched world directory, with a different
PID and later process start time. Before requesting any fixture chunks, it
checks the original healthy published Food owner against the original cut,
the original commissioned district, finite rosters, pending harvest job and
saved world clock. It then temporarily disables the live Food controller to
prevent automatic work from racing this declared observation. No owner is
rebound or replaced, and no copy is published into native storage.

After requesting the same 56 chunks and waiting for their actual native entity
sections, recovery must show all of the following:

- Exactly one native `loadedFromDisk` join for the retired cow, canceled by
  production custody. Its UUID must remain absent from native registration.
  This is an automatic load from the original entity region, not a fixture
  call that admits a copied body.
- Ordinary, uncanceled disk joins for all 23 surviving original identities:
  seven land animals and sixteen fish. Each must remain the actual registered
  body owned by its original site and species.
- Exactly one actual attempt to commit the still-pending paid herd-harvest
  job. The remaining two cows enforce the native breeding floor, so the
  attempt fails and produces neither beef nor leather.
- Refusal to repeat founding for either original animal site. No new UUID,
  replacement animal, stock grant or restored reservation may appear.
- The original active identity set and economic custody survive unchanged,
  with only the explicitly checked scheduler advances described below.
- All fixture tickets are released and the actual GameTest runner performs
  its normal vanilla forced-chunk cleanup. The second process then exits
  normally and supplies a matching stopped-owner receipt.

This is conservative loss semantics. The consumed cow stays retired while
the job remains unresolved with zero output. The fixture requires preservation
of that safe state; it does not recover meat, refund the reservation or refill
the herd. The normal two-job scheduler may also reserve poultry harvest, so
the model's reserved population can be six while the actual active land
roster has seven members. Equality between those two different counts is not
an acceptance condition.

## Allowed native startup and scheduler changes

Normal dedicated startup rewrites `Data.LastPlayed` in `level.dat`. The fixture
retains the actual original and post-startup files and compares their complete
typed NBT trees after removing only that field. The original world `Time`,
seed, rules and every other field must remain exact; the new `LastPlayed` may
only advance. Every other declared checkpoint file must retain its original
hash before fixture loading.

Economic time is deliberately separate from native world time. The fixture
uses original domain scheduler visits to reach and retry the paid job; it does
not assign the world's game time. The completed full checkpoint records
`before_economy_now`. The retirement callback is reached at exactly that time
plus 100. The cold original owner must restore the latter value as
`pre_ticket_economy_now`, and the denied retry runs at exactly another 100
ticks, recorded as `retry_economy_now`.

The complete economic snapshots are compared. Root `now` and `cursor`, each
business's `nextWork`, and each citizen's `nextRoutine` follow the original
scheduler. A visit deadline must remain unchanged or advance monotonically to
the exact new domain time plus 100. Original due citizen routines can also
change `hunger`, `nextHunger`, `activity` and `targetBusiness`; those values are
derived from the actual original routine rules rather than ignored. For
example, crossing an original hunger deadline can reduce hunger from 20 to 18
and schedule the next hunger update at the new time plus `mealInterval`, even
when eating is disabled by the component gate.

The resume retry must complete exactly four original visits with budget 128,
with the resulting cursor checked against the unchanged work-item count. For
the Java expectation, a detached `FoodEconomy` is decoded from the actual
pre-retry snapshot and receives those same four visits through a gate that
matches the component's work restrictions and always denies production. Its
entire resulting JSON must equal the actual owner's result. The detached
model never becomes a `FoodSavedData`, is never bound, published or saved, and
never accesses native entities or blocks. The actual original owner must
separately make exactly one real denied native harvest attempt, preserve its
rosters, reject the stale disk join and produce zero output. The model
expectation cannot satisfy those native assertions.

A separate before/after comparison keeps every other economic field equal,
including jobs, stocks, accounts, populations, receipts, wages and production
counts. The Python checker independently derives the bounded original
scheduler and citizen routine transitions from the retained snapshots; it
does not accept arbitrary changes to those routine fields. This component
requires no orders or shipments, no delivering citizens, and post-decrement
hunger above 16, so the checked routine remains the original paid-work or idle
branch. Shopping, payroll changes and other economic activity are not added
to an exception list. The host checks the first process's actual transition
before permitting resume. Native startup's
Food comparison uses exact typed outer fields and full semantic inner JSON so
JSON object-key ordering is not mistaken for an economic change. The
production save barrier still compares the exact raw primary data tag against
its expected and live snapshots.

## Native region payload bounds

The first attempt's original `entities/r.8.8.mca` was 17,320 bytes, with SHA-256
`735a44b0e75ce613b67d0ba8797c177508e9c2773854ef614e5ee9fd47d7eec7`.
Its three populated entries contained the complete 24 original stock UUIDs.
The retired cow was present at original chunk `(259, 256)`, with its original
site tag and species, even though its UUID was absent from the newer Food
roster. This is evidence of the retained first-process cut, not evidence of a
successful second-process recovery.

| Original entry | Sector offset/count | Actual end of entry | File size |
| --- | --- | --- | --- |
| Cow chunk `(259, 256)` | `3 / 1` | `12,288 + 4 + 1,078 = 13,370` | `17,320` |
| Last entry `(260, 256)` | `4 / 1` | `16,384 + 4 + 932 = 17,320` | `17,320` |

The last entry has 931 compressed payload bytes and one compression byte. Its
allocated sector ends at 20,480, but all declared entry bytes already end
exactly at the actual file size. A multiple-of-4,096 file-length requirement
would reject that complete native write.

Inspection of the exact pinned runtime bytecode established the distinction:

| Pinned artifact | SHA-256 |
| --- | --- |
| `addon/build/moddev/artifacts/neoforge-21.1.259.jar` from the first run | `f3626d88d80c707f3ae6de6da2eab6f3a99f5ccd99eda7ac9dc6ac85c26e5c61` |
| `net/minecraft/world/level/chunk/storage/RegionFile.class` within that jar | `e0f385c9a4ee82e242db89173e80b32784d3edb02f29704470b205a17d664e63` |

`RegionFile.write(ChunkPos, ByteBuffer)` writes the remaining buffer bytes at
the allocated sector offset and then writes the header. `flush()` calls
`FileChannel.force(true)` without padding. `close()` calls `padToFullSector()`
before its force/close sequence; padding writes one byte at the rounded
sector end minus one. The deliberate halt after a completed flush therefore
can preserve a complete payload without the later close-time padding.

The reader consequently checks the actual payload rather than requiring that
padding. It retains the 8,192-byte minimum header and 256 MiB maximum region
size; requires a sector offset of at least two and a positive sector count;
requires the allocation end to fit within the file size rounded up to a
4,096-byte sector; and requires both the five-byte entry prefix and
`offset * 4096 + 4 + length` to lie within the actual file. The stored length
must exceed one and fit within `sectorCount * 4096 - 4`. Bounded decompression
must complete without trailing data and produce no more than 8 MiB of typed
NBT. Only supported inline compression forms qualify, and the payload's
original chunk position must match the requested entry. Truncated payloads
remain failures even when a header claims a valid allocation.

## Prepare, run and independently check

Use a clean checkout of the exact execution source, the pinned Java 21
environment and locked native dependencies. Run one JVM at a time. Preparation
and both native processes must use the same checkout, classes, dependencies
and launch inputs; do not rebuild between the two stages. The host checks
these conditions again before each launch and after completion.

From the repository root, capture the source and prepare the existing normal
dedicated profile:

```bash
livestock_source="$(git rev-parse HEAD)"

(
  cd addon
  ./gradlew --no-daemon \
    -PfullPackRuntime=true \
    -PcityRuntime=true \
    -PtransportRuntime=true \
    -PcityProviderPreview=false \
    -PfoodRuntime=false \
    -PfoodTestsOnly=false \
    -PcurrencyRuntime=false \
    -PcurrencyTestsOnly=false \
    -PcurrencyBackend=preserve \
    prepareWorkshopRestartRun prepareWorkshopRestartEnvironment
)
```

With `JAVA_HOME` pointing to the pinned Java 21 installation, choose a new,
separate absolute evidence directory and run the host from the repository
root:

```bash
livestock_evidence="/absolute/path/to/new-food-livestock-restart-evidence"

python tools/run_food_livestock_restart.py \
  --source "$livestock_source" \
  --java "$JAVA_HOME/bin/java" \
  --timeout 600 \
  --heap-mib 2048 \
  --output "$livestock_evidence"
```

The output directory must not already exist or overlap the prepared inputs or
live run tree. The host creates a fresh UUID-named run under
`addon/build/workshop-restart/food-livestock-runs/`, starts `fault`, validates
the actual original bytes, and then starts `resume` in the same case directory.
It uses the prepared `net.neoforged.devlaunch.Main` dedicated launch, not the
GameTest server launch. It retains the original classpath and complete JVM
arguments, pins two active processors and 256 MiB of direct memory, and
removes inherited Java-option environment variables from the launched JVMs.
It records the removed variable names without recording their values.

The default host deadline is 600 seconds per process and the default heap is
2,048 MiB. Accepted host limits are 60–600 seconds and 1,024–4,096 MiB. The
native readiness helper retains its separate 30-second preparation bound and
the scenario retains a 200-tick post-readiness allowance. The native server
tick rate is 100 ticks per second; every native tick still executes. These
parameters describe the harness, not evidence that a run met them.

Independently check the retained result:

```bash
python tools/verify_food_livestock_restart.py \
  "$livestock_evidence/host-result.json" \
  --source "$livestock_source"
```

The checker requires the exact source and prepared manifest, matching original
launch arguments, nonoverlapping process lifetimes, exit codes 73 and 0,
original saved-state evidence, normal shutdown, and exactly one non-skipped
native XML case:

```text
name: huntersgates:food_livestock_restart_resume
classname: huntersgates:empty
```

For ordinary checker regressions only, the focused command is:

```bash
python -m unittest discover -s tests -p 'test_food_livestock_restart.py'
```

Those synthetic rejection controls do not launch Minecraft and cannot produce
a native qualification. A failed or incomplete host report remains failed;
do not edit its fields to turn it into a passing receipt.

## Retained evidence

The host retains the prepared source/compiled/runtime manifest, canonical
launch argument files and a `host-result.json`. The case directory is named
`retired_food_before_entity_save` and contains these native witnesses:

| Artifact | Meaning |
| --- | --- |
| `food-livestock-restart-run.marker` | The exact disposable run identity. |
| `livestock-fixture.nbt` | Read-only identities, original owner snapshots, section witness, declared chunks and checkpoint hashes. |
| `livestock-before-food.dat` | Exact original Food primary from the completed full checkpoint. |
| `livestock-cut-food.dat` | Exact original Food primary after retirement and before output. |
| `livestock-before-level.dat` | Actual `level.dat` from the completed checkpoint. |
| `livestock-startup-level.nbt` | Actual second-process startup `level.dat`, including its permitted `LastPlayed` update. |
| `livestock-fault-result.json` | First-process observation of the completed retirement barrier; it is not a passing result by itself. |
| `livestock-resume-result.json` | Native cold-load, denied-retry, finite-grant and cleanup assertions. |
| `livestock-resume-stopped.json` | Matching normal-stop receipt bound to the resume report and original final saved files. |
| `fault-console.log`, `resume-console.log`, `gametest-results.xml` | Original process logs and actual native result. |
| `interrupted-native-files/`, `final-native-files/` | Exact copies of the declared original files, retained solely for independent inspection. |

Checkpoint hash maps include the original Food file, `level.dat`, the existing
block and entity region files intersecting the declared 56 chunks, and
`data/chunks.dat` when present. They do not authorize a global storage scan.
Only Food may change between the completed full checkpoint and the declared
cut. Native startup's one level timestamp exception is checked by full typed
comparison, and normal shutdown's final files are bound to its own receipt.

No evidence file is a recovery source. Neither Java nor the host restores a
copied Food owner, animal, section or region into `native-world`. The original
world remains available in its run directory; `--output` retains evidence
copies for inspection and does not promote them into another world. A
`qualification.json` is derived only after the complete host result passes the
independent checker.

## Claims that remain outside this profile

Even a successful run would qualify only this exact source, profile and
completed-Food-primary/pre-entity-save boundary. It would not establish:

- Recovery from interruption during an NBT write, rename, flush or storage
  failure; hardware power loss; all filesystem providers; or corrupt, foreign
  and recovery-only primaries.
- Crash-safe migration or reenrollment of existing uninitialized legacy
  herds. Their existing conservative hold remains separate.
- A distinct-process interrupted-birth or partial-founder cut. Existing
  in-process controls for those paths retain their own narrower scope.
- Native death-loot, egg, crop or other economic side-effect durability.
- Real-time livestock navigation, worker attendance, autonomous procurement,
  optional Food mod compatibility or a generated regional freight journey.
- Completion of the overall regional economy, or a deployment/release gate.

The implementation remains safety-oriented: an uncertain or interrupted
transition can lose an animal or output without granting a second authority
to consume the same UUID. This fixture tests that specific protection against
an actually saved older native entity section across a real process boundary.
