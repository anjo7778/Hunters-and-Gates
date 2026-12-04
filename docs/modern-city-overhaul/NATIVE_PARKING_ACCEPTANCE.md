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

The host invokes `runCityParkingNative` and `runCityParkingNativeReopen` in
separate Gradle invocations and dedicated-server JVMs. It retains every process
log and exit status and stops immediately when a process or native receipt
fails. A successful process exit alone is insufficient: fresh must report all
required checks and reach the actual `ServerStoppedEvent` before reopen can
start. Reopen preparation hashes the original saved owners and `level.dat` and
retains their original bytes before allowing the second launch. A previous
world, report or run marker cannot be overwritten; choose a new run label.

The exact profile is
`pack-cities-transport-society-city-provider-preview-no-tacz`. Legacy provider,
minimal pack, absent Society, omitted cities/transport and every candidate
profile are rejected before the world is prepared.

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
wallet before/after, actual mounted rider, route references, physical positions,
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
logs/crash reports, `original-native-owners/` and the disposable world's original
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
builds and processes. The full final-source parking wall time still must be
measured; narrower after-start timings or unit tests do not establish that the
job fits or that the paid native proof passed.
