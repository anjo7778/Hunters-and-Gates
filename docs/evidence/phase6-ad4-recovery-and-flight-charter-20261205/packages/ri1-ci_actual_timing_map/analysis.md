# Actual ad4 total-budget and charter timing

The run exhausted the unchanged 75-minute total deadline after reaching the private-charter availability wait. The charter wait had roughly 4 minutes 40 seconds of the shared budget. It did not consume the preceding 70 minutes. No behavior correction follows from this timing record alone.

## Evidence and clock boundaries

The untouched report is `b86c1ef913ba3dadec8a7a34f8bbab63b5d58487` (1,653,732 bytes; SHA-256 `994cc962b54b6907a9731c2288a54ca4a081aca37863df35e0a24851a9b9e0e1`). The separately preserved watchdog is `c451744e85ddbc65a26355dcf4c9a72fa95ac4bc`. Root's exact 994 milestone-line extraction `677247624df621774af8e366185ad867b422f964` and warning extraction `4e6e406d28f1dcc4ed67754453379fa4a77ff01d` retain offsets back to the original 5,067,979-byte native log. This analysis did not fetch that whole log or its parts, acquire an original, or invoke the reviewed focused parser.

The report is schema1/status failed; current step is “wait for a real empty charter aircraft with open doors.” Watchdog reason is total, total elapsed4,500,074ms, total limit4,500,000ms. Its step_elapsed_ms1878 is the age of the last advancing native Reading used by the stall watchdog, not the charter duration. Deadlines.nativeProgress refreshes stepStart using an already-produced observedAtNanos only after advancing native time. totalStart is separate and never reset; total expiry is checked first (watchdog source430–477).

The timeout copies the last completed report, then replaces only the frozen charter/controller publications and timeout fields. Consequently native_waits.private_charter has54 readings ending at267,815ms, while the separately frozen charter publication has56 submitted readings and a later consumed Reading. These are different observation points. closed=false in the frozen charter JSON does not mean its publication slot remained writable after timeout.

## Where the observed wall time went

Intervals below are between original log marker timestamps; they are not CPU durations or a sum of native tick costs.

| Segment | Start → end UTC | Observed marker interval |
| --- | --- | ---: |
| First beta-warning marker through initial train selection, including world setup, road trips and gallery |20:04:55.263 →20:20:02.066|15m06.803s|
| International train selection → restore |20:20:02.066 →20:24:24.264|4m22.197s|
| Return train selection → restore |20:24:24.363 →20:34:32.066|10m07.702s|
| Metro transfer selection → restore |20:34:32.068 →21:01:22.064|26m49.996s|
| Passenger flight selection → restore |21:01:22.065 →21:14:44.263|13m22.198s|
| Charter selection → availability-wait marker |21:14:44.363 →21:14:59.368|15.005s|

The charter wait marker precedes the timeout report timestamp21:19:39.274653054Z by279.906318354 seconds. Because those are log/publication timestamps, that difference is approximate wall coverage rather than an exact monotonic step duration. Independently, the first original Offer begin to the latest retained normal Offer return spans exactly279,722,649,526ns. The memory ring samples the earlier departure filter at elapsed4219s and the charter wait at4234–4490s. All three observations support about70m20s already spent and about4m40s remaining.

## Actual native boarding waits

Each interval is from the first returned native timetable Reading to the returned Reading that observes the actual rider. These completed legs do not overlap.

| Wait | Native time | Observed wall time | Readings |
| --- | ---: | ---: | ---: |
| International train |184,900ms|184,872ms|92|
| Return train |525,650ms|530,973ms|262|
| Metro leg1 |1,446,000ms|1,462,127ms|717|
| Metro leg2 |75,000ms|75,015ms|38|
| Passenger flight |95,750ms|95,736ms|20|

The observed wall sum is2,348,723ms (39m08.723s). All retained native tick/millisecond intervals agree with50ms per game tick and are monotonic. Metro leg1's large wait is primarily advancing native time, not a frozen server: only16.127s separates its native and observed wall intervals.

Metro's retained approach facts show selected door at client tick35049, supported goal35104, actual crouched hold35106, positive same-body closure35118, and fresh same-door revalidation59049. The source deliberately treats a height-changing cross-bed approach as preparation and requires held support, an observed closure, and a freshly eligible identical door before entry (Transit717–737 and1258–1273). This is an extra later vehicle opportunity, not evidence that the 29 early null-offset getter returns stalled the whole interval. Removing the closure requirement or assuming sufficient remaining dwell from door_multiplier1 is unsupported. Whether the initial generated waiting flank causes an avoidable cross-bed approach is a separate source/geometry review.

## Flight wall/native divergence and cost limits

Authenticated-boarding and client-disembarked markers span682.0003107s. The actual start/arrival game ticks64324→67021 span2697 ticks, or134.85s nominal native time. Eight contemporaneous “Can't keep up” values sum547,256ms, close to the547.150s wall/native difference. This locates a large clock-progress discrepancy during the flight. It does not identify a guilty method, and the warning values are not independently measured task durations. The retained supporting MinecraftServer source logs overdue scheduler time and adjusts its next-tick deadline; it is not a new installed-class equivalence claim.

The report has no slow_active_ticks series and no per-flight cost window. Across all72,768 observed active tick calls, server duration sums502.053309322s, maximum11.258422447s. The JOURNEYS aggregate sums452.496155546s. Transport pass duration sums3.518467562s; resource sampling sums0.323283030s. These counters cover active MinecraftServer.tickServer calls and explicitly exclude scheduler sleep and paused/outside loops; they are not a profile of all server-thread work.

Forty-seven memory samples bracketing the flight (elapsed3513→4204s) show cumulative GC time18,990→36,466ms, a17,476ms increase, and collections599→1038. Sampled heap use ranges2,711,115,920–8,071,799,280bytes under an8,589,934,592-byte maximum. This is substantial allocation activity, but recorded GC time does not account for547s. The cumulative MXBean sums do not identify individual pauses.

The terminal watchdog has a single RUNNABLE server-thread stack in DungeonResetProcedure.execute and a render-thread stack at GL30C.glBindVertexArray. These occur during the later charter wait and cannot attribute the preceding flight's long intervals.

## Charter boundary and disposition

The retained selected Quote is available, but the first and latest original Offer returns are unavailable. There are5,578 offer submissions and56 reading submissions; the finite first/latest witness is not a complete return history. Latest Offer server return is observed while its client join remains unobserved. The separately frozen Reading advances277,900 native milliseconds from entry; the AIR derived bound is2,050,250ms and the45-minute AIR wall guard is separate from the parent75-minute total deadline. Neither AIR bound expired.

The existing Offer message identifies fleet-exhaustion after earlier readiness guards, but does not expose each candidate's failed eligibility operand. Client owns that precise source interpretation. Reordering required journeys could move starvation to another trip; increasing a clock/bound, forcing entry, or skipping a requirement is not supported.

The smallest useful next diagnostic has two disjoint passive discriminators: the exact original lazy Offer eligibility return path, and bounded samples of the original server thread during long active or between-tick intervals in the public-flight phase. Existing active-only slow-tick sampling would miss outside-tick work. This analysis authorizes no behavior edit or runtime action. The conditional sampler proposal is separate.

Reproducible actual-data proof: `7ebfc6021d08c60d4c5ef9d61fb2ced87aa8d02a` (1,179 checks), checker `c1e67730b896beb72ec4a4fe0232b0f972779a72`, input manifest `4ad44fd9673c135f6b52acbc7cdd922f88631bce`. Exact source excerpts: `1d147bf83cec2a93eee7631eadba7d98722fb6e0`.
