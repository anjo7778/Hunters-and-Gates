# Gravity — implementation status

Owner: `spatial-field`. Stable family ID: `gravity`.

Full-family acceptance: **pending**. This is a bounded prototype port, with seven
new registered techniques. Gravity Screen, Orbit Capture, Weight Relief, paid
Axis Exchange, complete Sovereign Gravity, Authority/fusion execution, the full
mastery playthrough and final visual/balance/performance acceptance remain pending.

## Source and preservation

The worktree was created from verified READY
`09715a8d83e702d53210b8a11a768352b99ec642`, then received the lead's research-test
fix `516617f`. Original `gravity_1`, `gravity_2`, `gravity_authority`, exact native
skill names and saved challenges remain. Awakening defaults and Authority gates
are unchanged.

The lead approved bounded family-local force physics and the NoAI external-motion
path through the version-1 SPI. Preserved draft transfer receipt SHA256:
`affe94e991ff93a873e249800231d800bcefc61735012a9cad0c61f228c253fa`.
That old draft's 150 JVM passes and 344 native cases with three failures are
historical, not acceptance of this port. No old shared integration scripts,
runtime worlds, test output or native event listeners are incorporated.

## Implemented prototype

Mass Reading and Gravitic Step retain the draft's native operator compositions.
Lift Field, Falling Star, Three-Field Conjunction, Controlled Singularity and the
partial Sovereign stance use one scoped leased controller with at most three
anchors, 16 acquired targets, finite force and existing native resource/exposure
owners. Normal actors use native velocity integration. Native NoAI mobs retain
their flags and receive at most one checked external displacement per tick.
No motion mastery is fabricated; damage uses the canonical confirmed-hit seam.

The scoped renderer draws synchronized axis arrows, boundary/charge state and an
accretion core with the existing approved CC0 vortex mask. This describes source,
not an accepted client result. Research/source comparisons are in `research.json`.

## Evidence and commands

- The enabled source passes the full build and **200 JVM tests**, including six
  scoped force/configuration tests.
- **403 full-pack native GameTests passed**, including real player/NPC casts of
  all seven additions and six dedicated movement/resistance/collision/slam/cleanup
  cases. **205 native tests passed without optional Hunter Society**.
- The first native attempt failed three cases (normal lift ceiling and two
  end-position-only movement assertions). The rerun caps residual upward velocity
  and verifies maximum actually observed body displacement; it does not substitute
  a velocity change or fabricate a mastery receipt.
- Command: Java 21, `addon/gradlew.bat --no-daemon -PfullPackRuntime=true test
  --tests 'com.huntersandgates.families.gravity.*'` from the isolated addon directory.
- `python tools/family_content.py generate --family gravity --write` and drift
  checking passed. `python tools/verify_asset_library.py --jar
  addon/build/libs/huntersgates-0.6.0-alpha.1.jar` verified all 67 records/notices.
- The repository Python suite and actual rendered client run are in progress.
  New family-specific save/rejoin, full mastery journey, crowded workloads and
  final balance are not yet accepted. Do not infer them from starter coverage.

## Shared dependencies

SPAT-005: general confirmed interception/orbit. SPAT-006: custom Authority facts
and replay-safe shared trials. Scoped preference registration is pending: only
the existing DEFAULT 25% reserve is claimed. The native family matrix needs a
reviewed prerequisite-cast seam before paid Axis Exchange can join its moveset.
Complete Authority, fragment custody/economy and fusion stay lead-owned.
