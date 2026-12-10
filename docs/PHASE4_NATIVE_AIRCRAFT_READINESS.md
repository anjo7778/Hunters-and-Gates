# Native private-aircraft readiness pacing

The original provider-present run on the PR263 source reported a setup failure
in `nativePrivatePlaneTakesOffBurnsRealFuelAndLandsFromTheGeneratedAirport` at
15:58:52.395 UTC on December 7, 2026. Its retained native report records
`elapsed_ms=4539` and five remaining chunks in the last airport column
`cx=51019`, out of the original 72 chunks. Two of those chunks were already
entity-ticking but had not completed entity loading. The failure occurred before
the paid plane purchase, native body creation or flight action.

The fixture stops readiness polling after either 4,000 polls or 30 wall seconds.
The 4.539-second observation therefore identifies the poll ceiling as the
failure arm. It does not establish an aircraft physics, fuel, ownership or
landing failure. The retained log contains no native entity-chunk read error
for this failure.

Original evidence is in the provider-present artifact's
`gametest-world/gametest-results.xml` and `gametest-world/logs/latest.log`.

## Existing native preparation pattern

The [existing traffic-spacing fixture](https://github.com/anjo7778/Hunters-and-Gates/blob/14354a7a823006bd9108bd2e4fa949366d9016d7/addon/src/gameTest/java/com/huntersandgates/test/NativeTransportTrafficSpacingGameTests.java),
introduced in `14354a7a823006bd9108bd2e4fa949366d9016d7` and already an ancestor of
accepted main `83018d47e24310c6add022f7ed8db5d2216584bb`, handles this same unpaced
GameTest preparation boundary with `MinecraftServer.managedBlock`. Its bounded
slice services native queued work for at most 50 milliseconds, clamped to the
original 30-second setup deadline, then returns to ordinary server ticking.
The aircraft fixture now uses that same pattern only while the original
entity-readiness predicate remains false.

The mapped Minecraft 1.21.1 / NeoForge 21.1.259 sources explain the boundary:

- `GameTestServer.waitUntilNextTick` runs queued tasks without a normal
  50-millisecond pacing delay.
- `BlockableEventLoop.managedBlock` polls queued tasks and yields/parks when
  none is available until its supplied completion condition becomes true. It
  does not call the world/entity/game-test tick loop.
- `PersistentEntitySectionManager.requestChunkLoad` starts asynchronous entity
  loading. Its normal `tick` consumes the loading inbox and marks completed
  chunks loaded. `ServerLevel.isPositionEntityTicking` checks visibility and
  distance independently of `areEntitiesLoaded`, so ticking alone cannot admit
  the aircraft.

Those methods were inspected in the actual mapped dependency source used by the
candidate, rather than inferred from the diagnostic labels. The next ordinary
entity-manager tick remains responsible for consuming completed IO.

## Preserved acceptance

The original 4,000-poll ceiling, 30-second preparation cap, 5,500-tick plane and
helicopter flight deadlines, 1,350-tick flight action limit and all 72 airport
chunks remain unchanged. Lifecycle limits and both plane/helicopter outcomes
also remain unchanged. The fixture still requires both actual entity loading
and native ticking for every requested chunk.

The purchase/flight action and its clock are created only after that unchanged
predicate succeeds. No loaded/ticking flags, extra chunks, plane position,
velocity, manual entity ticks or world-clock advancement are supplied by this
correction. One bounded readiness message records the real setup polls and
elapsed time; failure diagnostics now also report the poll count.

This is a source correction pending fresh native execution on its exact
candidate. A focused pass must retain the original real takeoff, steering,
fuel consumption, luggage, identity, damage and landing assertions; full
provider-present and ordinary transport suites remain required.
