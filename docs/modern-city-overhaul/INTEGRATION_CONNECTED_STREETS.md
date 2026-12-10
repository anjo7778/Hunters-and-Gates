# Connected native street evidence — integration follow-up

Parent: frozen integration/city-provider-streets-20261204 head
0c6dbe34ca4132780a91ece52917d7fc930c771c.

The existing RoadConstructionServer exposes a bounded, transient
observeNativeCorridor query. A caller supplies ordered orthogonal street
corners. It reuses the original single-strip physical checks, a single
admitted provider binding, and a request-local native lot/column cache.
Each turn additionally checks the entire square apron for supported
asphalt, conservative clearance and elevation spread of at most half a
block. A blocked outer corner cannot pass just because both strips pass.
Invalid, repeated or intersecting centerlines are rejected before reading
any world blocks. No partial height profile is returned on failure.

The result contains ordered measured sixteenth-block centerline heights
and immutable footprint heights, intended for a future shared navigator
adapter. It is limited to 16 segments, 512 blocks of total centerline,
3–7 blocks of width, at most 4600 distinct sampled columns, and the
existing 128-block individual segment cap. These conservative bounds
are evidence-query limits, not world-size or route-length limits. No
automatic graph discovery, property admission, vehicle motion, service
registration, chunk loading, save changes, new ledger, or persistent
commissioning proof is introduced. Curved roads and diagonal routes
remain unsupported by this first corridor query.

Local Java 21 compilation and 31 standalone assertions passed on the
exact NativeStreetStrip and NativeStreetCorridor source. Matching JUnit
controls cover connected/reversed profiles, deduplicated samples, a blocked
outer turn, steep apron, broken segment, immutable results and bounds.
The existing native layered-Roads damage fixture adds continuous asphalt
profile, whole-corridor obstruction/missing-pavement rejection and exact
restoration assertions; its deadline and original controls are unchanged.
Full Gradle and native tests have not run for this candidate. The actual
CityWorld street discovery, shared vehicle route sampling, live road
conditions, physical endpoint commissioning and native paid journey
acceptance still need implementation and execution. This is not a
completed city network or evidence of live vehicle drivability.
