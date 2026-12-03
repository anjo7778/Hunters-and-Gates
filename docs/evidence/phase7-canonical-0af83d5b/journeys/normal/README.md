# Original normal journey failure at 0af83d5b

Job `144255096625` in canonical run `47106925587` failed at the original
**45-minute total fixture deadline**. The original report records
`2,700,035 ms` total elapsed time, `793` completed checks, and current step
`metro_transfer leg 1 native movement checkpoint 256m`. That step was only
`2,672 ms` old; its unchanged step limit was `240,000 ms`.

The exact tested merge is `0af83d5b4d257212cba9ea43060d36f7b6908955`, tree
`d2b95aa9ea7d647999abc0ed5baaa5ddb59e1782`, PR182 head
`c06c855fe504dd147797d0734e96931e8edc6443`.
[The original verification receipt](normal-original-receipt.json) binds these
identities to artifact `15725965085`, all original members, the complete job
stream, unchanged strict-verifier invocation, and its independently observed
exit status `1`. The hosted strict-verifier stage was skipped after the
original exercise failed; the independent unchanged verifier rejects the
failed report.

## Retained original scope

`normal-artifact-15725965085.zip` is the complete original 12,007,235-byte
archive, SHA256
`a9e573ac798e6f4acd71e33e948ec3a70d69c360feecd2e373e4e03fa3d7db75`.
It contains all 41 original members, including **all 38 original PNG payloads**.
The separate files under `original/` preserve the original result, runtime log,
and watchdog with lossless gzip. `job-original.log.gz` preserves the entire
2,499,612-byte original job stream; its uncompressed SHA256 is
`445208c07b5bbc85603bb0945379ea90e8740511c2b6ec01929ebc89f69d1a07`.

The owning forge agent directly inspected and independently decoded/hash-checked
all 38 original PNGs. Its [visual review](normal-original-visual-review.json)
records early sky-only or partial facility views rather than treating every
capture as complete visual acceptance. Three original moving frames are also
available directly under `frames/`: `bus_moving.png`,
`border_taxi_moving.png`, and `metro_transfer_leg1_moving.png`.

The bus, border taxi, outbound train, and return train produced completed
native journey evidence. Metro leg 1 boarded and has an original moving
capture, but no arrival or completed metro itinerary receipt. Metro leg 2,
aircraft work, and final reload were not reached. There are **zero flight
observer records**, so this report establishes no aircraft-availability cause.
At failure the original Mob damage guard remained active with zero canceled
events, while player/ability invulnerability was false. No successful final
guard removal, cleanup, or reopen is claimed.

## Measured timing and recurrent vehicle-counter plateaus

The full original step log and derived nanosecond intervals are retained in
`normal-original-step-native-timing.json.gz`. The corrected derivation includes
the completed metro boarding wait from the original top-level `native_waits`;
it distinguishes the visible native beta notice from armed fixture steps.
Hosted log intervals and monotonic watchdog totals use different clocks and
are not relabeled as CPU time.

The unchanged-boundary comparison with the earlier `fd144` run is retained in
`normal-fd144-comparison.json.gz`. The following are observed wall durations,
rounded to three decimals, not performance guarantees or causal attribution:

| Identical logged phase boundaries | Earlier fd144 (s) | Current 0af (s) | Difference (s) |
| --- | ---: | ---: | ---: |
| Title ready to retained customer | 89.701 | 149.202 | +59.501 |
| Initial facilities and services | 209.000 | 280.400 | +71.400 |
| Bus and road directions | 150.302 | 365.909 | +215.607 |
| Border taxi | 385.097 | 491.889 | +106.792 |
| Six-vehicle gallery | 75.600 | 101.705 | +26.105 |
| Outbound train | 439.706 | 398.896 | -40.810 |
| Return train | 601.595 | 602.107 | +0.512 |

The comparable pre-train phases took 479.405 seconds longer in the current
run. The [independent native timetable review](analysis/native-wait-semantics-review.json)
recomputes all recorded bounds and finds no concrete reservation or schedule
inconsistency. Its three comparable completed native waits total 1,087.350
seconds, versus 1,133.200 seconds earlier: 45.850 seconds shorter. This does not
identify the cause of the total-budget failure.

The [counter comparison](analysis/native-counter-plateau-comparison.json)
records the bus at exactly `(-808.7801602489901, 72, -447.73497230995764)`
with `nativeTicks=220` across world ticks 2710–4326 and 17 current observations,
spanning 80.800118 seconds. The earlier original `fd144` job log already shows
the same coordinate and counter across three observations, world ticks
2714–2914, spanning 9.9961792 seconds. The current taxi also has nine recorded
fixed-counter groups, the longest spanning 1,311 world ticks and 65.597896
seconds. These are sampled facts, not proof of a chunk, packet, AI, collision,
or CPU cause.

The fresh driver command and signal observations continued during these
plateaus. Native automobile `tickCount` is read directly from the currently
resolved entity. Some driver input and stop-reason fields are last-physical-tick
values, so fresh command expiry alone does not prove that physics/input was
evaluated. Existing original reports do not retain exact Java object identity,
entity tick-list membership, cached player section, or entity-ticking chunk
future state. The complete [passenger tracking review](analysis/passenger-tracking-review.json)
and source/bytecode bundle retain those distinctions.

The pre-existing rail head-position observer is not transitively pure: pinned
`PathData` access can update a cache or use RNG. Its source is unchanged between
these runs and no causal effect has been established. The new diagnostic
observer's independent purity review is separate; it does not retroactively
certify every old observer.

No source, deadline, timetable, physics, or runtime state was changed by these
analyses. The separate hosted diagnostic is intended to collect missing native
state while preserving the original journey and limits.

## Appended correction to the earlier static passenger audit

The frozen passenger audit's suggestion that an absent client chunk could
prevent the passenger Rot packet through `LocalPlayer.tick`'s `hasChunkAt`
condition is withdrawn. The exact pinned override returns constant `true`.
Read the [explicit source-dispatch correction](../../../phase7-road-tick-diagnostic-preflight/client-has-chunk-dispatch-correction.md)
and its bytecode/source receipt before interpreting that earlier static audit.
The actual packet cadence remains unobserved. This corrects source reasoning;
it changes no original observations and proves no cause of either journey's
plateau. All original audit and guide bytes are retained unchanged.
