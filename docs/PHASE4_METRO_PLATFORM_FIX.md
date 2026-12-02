# Native metro doorway correction — acceptance in progress

The original `light_rail_3r_rht` has three doorways on one local side.
The first station writer built passenger platforms only on the positive world
side of a track. Native vehicle reversal can put those original doors on the
opposite side, where there was no platform.

The isolated original metro run [46939009144](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46939009144)
at `833515c3b4b0aecfc888343465dbec74e1af410b` records 863 boarding
observations. Two consecutive observations show the matching native train
stopped, its doors open, all three original doorway boxes present, and zero
boxes accepted by MTR's actual platform predicate. All three targets were at
X=286.125; the passenger stood on the existing positive-side platform at
X=289.332. Every below-target block was air. The fixture correctly refused to
board and ended at its native timetable deadline.

The raw artifact is `15641563803`, 142,361 bytes, SHA-256
`8847e85dc2dd2114c843d1eb4919c856fd4bfbc46bc47c7e1252865449af688b`.
A separate original-source run, [46945206940](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46945206940),
repeated the same three-door/platform mismatch. Neither is a successful journey.

The corrected construction supplies physical platforms and ground-access
stairs on both sides, within the existing station and railway reservations.
It retains the original vehicle, boarding point and running corridor. The
rail construction policy is now `elevated_native_rail_v6_two_sided_platforms`;
existing saved geometry must still match its fingerprint before operation.
This change does not retrofit existing player chunks.

`originalLightRailDoorsReachBothPlatformSidesInEveryFacing` reads the actual
pinned model, vehicle properties and right-hand door placement definitions.
It checks all 48 doorway positions: railway/metro stations, four facings,
two native stopping directions and three original doors. Each requires a
reachable native platform, supported unobstructed approach, preserved running
corridor and frozen reservation.

Local native evidence:

- Fixed writer: one case passes, report SHA-256
  `6bcea5345e1f5f723f01b775883fb15c1ff5d82ca1f7b649948b2e7123cb4bb7`.
- Identical case with the original writer: fails at the missing opposite
  platform (`RAIL_STATION north travel=-1`), report SHA-256
  `ecfb407d5fa9af1d8210656e6ac8e965d289550e80d76726fad7c4b5b641ff4c`.
- Fixed writer restored byte for byte: the same case passes again, report
  SHA-256 `5de4233d69c39c652c32b8b2e8dff754db7e611ce846fd44aff0d4139d39f86c`.

All four source sets compile and the 385 Java unit tests pass on the local
candidate. These component checks do not complete Phase 4. The original paid
metro transfer, later aircraft journeys, combined compatibility/generation
gates, public release and installed-pack activation remain unaccepted until
their exact-source evidence passes. Isolated diagnostic fixture changes stay
outside the canonical acceptance source.

A separate asynchronous endpoint-loader experiment remains preserved at
`97ee7a3017f754ad08c48d17a9713dcb7b7c7c68`. Four focused native lifecycle
cases passed in both profiles, but the cold-airport diagnostic and the combined
coastal fixture still timed out during endpoint discovery. That experiment is
removed from this candidate. The original bounded endpoint-loading path is
restored; no cold-world or aircraft acceptance is inferred from its focused
API tests. Failed and successful receipts remain source-specific.
