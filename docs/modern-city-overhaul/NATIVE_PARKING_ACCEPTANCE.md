# Native ParkingLot paid transport acceptance

The isolated `cityParkingTest` mod exercises actual generated CityWorld
`ParkingLot` endpoints, the original public property and transport owners, paid
Automobility taxi travel, original parcel escrow and a genuine process reopen.
Its resources and fixture classes belong to the acceptance source set and are
excluded from the production mod. It uses the original CityWorld generator in
the Overworld with seed 9, Society present, the pinned Roads and Automobility
binaries, and no terrain, currency or TaCZ candidate.

The proof is additional to the original `cityRoadTest` component. The existing
road profiles, 49-chunk/96-search limits, physical motion checks and restart
assertions remain unchanged. Passing the parking checker with manufactured
receipt dictionaries is a verifier test and supplies no native evidence.

## Run a complete committed candidate

Compile and run the combined reviewed source, including the production endpoint
integration, Living Time owners, Java acceptance fixture and this tooling. The
source manifest requires the exact full current `GITHUB_SHA`, its Git tree, a
clean checkout, actual classes and resources from `main`, `cityProvider` and
`cityParkingTest`, all exact runtime/provider JAR hashes and the source-built
native staff artifact. Every phase and the final verification must retain those
same bytes. Evidence from an earlier tree or a differently mapped commit cannot
qualify the candidate.

From the repository root, after fetching the existing pinned dependencies:

```sh
export GITHUB_SHA="$(git rev-parse HEAD)"
python tools/run_native_parking_transport.py --source "$GITHUB_SHA" --run-label paid-proof
python tools/verify_native_parking_transport.py --directory addon/build/city-parking-native-paid-proof --expected-source "$GITHUB_SHA"
```

The host uses four separate Gradle invocations and dedicated-server JVMs on the
same original world, with no file rollback or replacement generation:

| Task | Actual boundary | Required outcome |
| --- | --- | --- |
| `runCityParkingPreparedCut` | Original infrastructure PREPARED is durable; CityLife is unchanged | Native `Runtime.halt(86)` |
| `runCityParkingEconomicsCut` | Original CityLife economics are durable; infrastructure is still PREPARED | Native `Runtime.halt(87)` |
| `runCityParkingNative` | Original startup recovery commits the same authorized manifest, then the full paid proof runs | All fresh checks and actual `ServerStoppedEvent` |
| `runCityParkingNativeReopen` | The same normally stopped paid world reopens | All reopen checks and actual `ServerStoppedEvent` |

The two intended native cuts surface as Gradle exit 1. A generic failed process
never qualifies: the host requires the exact full source/run/session/PID/manifest
halt marker, the receipt SHA, Gradle's actual child exit 86 or 87, original
retained native owner files and the exact chained prior receipt. A normal
`ServerStoppedEvent` cannot substitute for either abrupt cut. Failed, timed-out,
reordered or missing processes stop the host without replacing their evidence.

Before each commissioning recovery launch, the host records the exact prior
level, player, Society and Infrastructure bytes; Gradle preparation checks those
same files again before starting the native child. Pinned Minecraft `Main`
saves `level.dat` before server spin, updating its LONG `Data.LastPlayed` field
and moving the original raw file to `level.dat_old`. The helper retains both
actual startup files. The independent reader requires the backup to match the
prior raw hash and permits only that one typed timestamp change. The timestamp
must advance and fall within the actual launch/observation interval. Every
other NBT tag, including floating-point bits and list element types, must stay
identical. Current level/player bytes and native gameplay clocks remain exact
through the subsequent cut; no world file is restored or suppressed.

Only the explicit `recovered` commissioning phase can use existing infrastructure
in paid-fresh. Its handoff verifies the original saved actor, reviewed endpoints,
49 generated chunks, durable original economic payload and committed native
owner before ordinary ticks or funding. It then retains every original paid
fresh assertion. Fresh must complete and stop normally before ordinary reopen;
preparation hashes the actual saved owners and `level.dat` and retains their
original bytes. A previous world, report or run marker cannot be overwritten;
choose a new run label.

Ordinary paid reopen has its own immutable `city-parking-reopen-launch.json`,
bound to the exact fresh-stopped receipt, source, run, actor and manifest. Both
the host and Gradle preparation require the original five owner/player files
plus `level.dat` to match their raw stopped hashes. The native startup observer
retains the actual primary and backup under `original-native-startup/`; its
`startup` report object binds their hashes to the launch. The same typed
`LastPlayed`-only comparison applies within the actual fourth-process interval.
The original loaded-owner inventory, cold Living Time state, escrow, body and
parcel checks remain exact, as do all final stopped-world file comparisons.

The exact profile is
`pack-cities-transport-society-city-provider-preview-no-tacz`. Legacy provider,
minimal pack, absent Society, omitted cities/transport and every candidate
profile are rejected before the world is prepared.

The cut observers are a required mixin only in the `cityParkingTest` mod. They
observe successful returns from the existing durability methods and the head of
the existing recovery method, without cancelling or replacing production work.
The frozen source manifest requires both actual compiled helper/mixin classes
and the test-only mixin resource. The production mod has no cut helper linkage.

The independent verifier reads the retained original Society NBT byte-array
payload, derives the authorized two-PARKING-property public bootstrap and
requires unrelated original CityLife fields to remain unchanged. It decodes the
native infrastructure NBT and recomputes the provider identity, measured
pedestrian/berth endpoint fingerprints and complete frozen manifest. Only the
original COMMITTED byte may change in that native owner between the actual
PREPARED and recovered snapshots. Property ownership, exact per-country public
funds and initial capital must match the original actor-authorized endpoints.

## Original endpoints and native paid journeys

The Java producer selects two original loaded `ParkingLot` endpoints in a
bounded 49-chunk generated district, with at most 64 candidate/route attempts.
The admitted manifest freezes the original lot IDs, physical service positions,
pedestrian connectors, road berths, country/city ownership and exact physical
evidence. Native routes must remain between 16 and 128 blocks. Missing generated
parking, unsuitable streets or absent loaded physical evidence fails the proof;
the fixture creates no replacement roads or parking buildings.

An actual logged-in survival player's ordinary commissioning attempt is denied.
The same actor's explicit permission-4 command commissions the reviewed exact
manifest through the existing owners. Repeat commissioning must retain the
original CityLife state, including its one-million initial capital per distinct
endpoint country. Damaged native pedestrian headroom denies readiness and paid
quotes; restoring the exact original block restores eligibility. Cold endpoint
queries must not load chunks or add tickets.

The original player's wallet starts with 1,000 gold. Two actual paid taxi legs
travel from one endpoint to the other and back, retaining each original ticket,
vehicle and native entity identity. The evidence records the original fare,
wallet before/after, actual mounted rider, path fingerprint, physical positions,
continuous movement and arrival. Each leg retains its 4,000-observed-tick bound,
positive travel of at least route distance minus 12 blocks and a strict
less-than-two-block maximum per-tick step.

The original CityFreightService then escrows one exact native stack of thirteen
diamonds with the unique run name. Fresh saves midway through that real freight
journey with its original paid ticket, refundable fare, parcel, actor account,
entity, registration generation, route references, position and progress. The
second process loads the exact provider, infrastructure, Society, Living Time
and actor playerdata files before recovery writes. No substitute body, wallet,
stack or trip can satisfy the saved custody identity.

Reopen observes 40 consecutive actual server ticks with no logged-in players.
The original freight progress, elapsed ticket clock, refundable escrow, wallet
and settled native position must remain unchanged. The same body then physically
finishes its route. Original recipient and service-position checks deny remote
and foreign claims. One successful local claim returns the exact named stack,
settles escrow and retires the original terminal ticket; a repeated claim must
fail with no duplicate item or payment.

## Original Living Time and elapsed time

The fresh process executes the actual permission-4 duration and enable commands
for the original 60/35/5/5-minute daylight/night/sunrise/sunset policy. An actual
permission-2 enable command must be rejected without changing the same owner.
The receipts retain the original epoch, settings revision, exact reduced phase
fraction, ecology day and actual native `gameTime`, `dayTime`, rate and fraction
float bits.

The independent verifier reconstructs the exact 126,000-tick calendar cycle with
rational arithmetic. Its coordinate must advance by precisely the unchanged
native elapsed ticks. During actual taxi movement, the independently counted
motion ticks equal `gameTime` advancement while the selected solar display
advances more slowly. The transport time remains `gameTime // 20`; changing the
sun's duration cannot rescale payments or physical movement.

The actual saved owner and native scalars at fresh stop must exactly match the
first cold level-load and original owner publication in the next process, before
ordinary ticks. Epochs, fractions, rate bits, revision, ecology and elapsed time
cannot be recreated or advanced offline. The final saved state must also match
the observed end of the actual reopened process.

## Evidence and CI gate

Retain `city-parking-*.json`, `city-parking-native.marker`, `host-*.log`, native
logs/crash reports, `commission-native-owners/`, `original-native-owners/`,
`original-native-startup/` and the disposable world's original
owner/player files. The independent verifier checks phase reports against their
actual stopped-report hashes, saved file hashes, exact runtime and compiled
manifest. The host report contains process exits and measured wall times.

The existing `native-city-smoke / native-street-navigation` CI leaf runs this
proof after its original road proof. Both paid execution and independent
verification are mandatory named steps in the unchanged 23-leaf integration
inventory. A green road-only job, a skipped parking step, a failed verifier or a
pending step cannot satisfy acceptance.

The job's existing 35-minute timeout remains unchanged. The retained original
road pair on source `60f1a4d` took 4m19s fresh plus 2m26s reopen, totaling 6m45s
including Gradle startup/generation. That leaves at most 28m15s for new parking
builds and all four processes. The full final-source parking wall time still must be
measured; narrower after-start timings or unit tests do not establish that the
job fits or that the paid native proof passed.
