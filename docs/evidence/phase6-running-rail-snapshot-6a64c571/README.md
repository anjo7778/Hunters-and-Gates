# Running rail observations retained at the existing report cadence

This is an observation-only candidate based on exact source `6a64c571c609a5d9c7c17ddfe90481d7fe7f669d`, tree `0cedcdf4c9ab3ebf23e0984ba834586d1c69733f`. It has not been executed or accepted as a native journey.

The original 6a64 journey was externally terminated while its last report still said `running`. The original terminal-only rail snapshot therefore did not preserve the retained admission and guide buffers in that report. The source/runtime review in this bundle establishes finite report structures, but does not establish a report-retention cause for the measured slow active server ticks.

## Exact change

`RailPassengerProtocolObservation.currentSnapshot()` copies existing bounded scalar/value records under the original observer lock and encodes them only after releasing the lock. It does not close the observer, clear actor references, mutate counters or buffers, or query native/world/authority state. The existing 128 KiB cap still produces explicit unavailable/cap summaries when necessary.

The existing 15-second memory/report branch refreshes one cached snapshot. Other running and step reports reuse that value, labelled with its original monotonic capture time. Event and guide timestamps keep their original meaning. The cache can therefore be older than the report write, and is not a new observation of the world.

The passed/failed branch still calls the complete original byte-identical `finishAndSnapshot()` method. The only coordinated addition at terminal report is `ModernRuntimeCostProbe.finishSlowTickObservation()`, immediately before the existing runtime-cost snapshot. That public accessor is supplied by the separately reviewed probe `78ad3bb6f6a9e92e3b9c4bb223ec84417d988ac0` and helper `92ed8dc275135acd6e50191d166c07599bd49efe`. It disables the optional observer, clears its active slots and interrupts only its daemon without joining. This two-file patch alone is not represented as compilable against the old probe.

## Source identities

| File | Original Git blob | Candidate Git blob |
| --- | --- | --- |
| RailPassengerProtocolObservation.java | c7ab111c9991d0fba4b77ae8e4510ba9b00b44f9 | 64368730f1ec37761289e5f31a929b47c9d0b919 |
| RenderedModernWorldSmoke.java | 96df6c910ff834e25d2aa9fded7acb37e9d28793 | 5f88e379828f77953f1d3787cb11d54bd2a48624 |

The exact five-hunk patch is `6c6b940a2552ef6510ac96bd38524fb0db9afc57`. Source and patch sizes/SHA-256 values are in [source-manifest.json](source-manifest.json).

## Completed review

The retained V8 checker applied and reversed all five hunks exactly, reconstructed both original files, checked the unchanged terminal method and caps, and checked the single refresh site at the original cadence. These are source-preservation checks, not Java compilation or native execution. The prior synthetic 111,615-byte payload plus a conservative 2,048-byte metadata allowance remains below 128 KiB; this is not a new Gson execution or a universal payload-fit guarantee. The hard cap governs the actual run.

Independent native review `e2a8f367b1691d50085ab981f074d3edacee79d9` and root review `0f805ca1a42dc87370d78284bc85eba14b440cdd` are preserved in this bundle. The separately prepared full-journey wrapper is `2f2034e707a38991158fd48447658462c61ba834`; its three changed lines reverse exactly to the original diagnostic wrapper, retaining every original step, clock, timeout, strict verifier and collector. Its independent wrapper review is included; source composition and hosted compilation remain required.

## Interpretation limits

Finite contexts, first/last events and guide records can omit observations; output-cap, closure, unavailable and omission flags must be respected. One capped cached value adds bounded copying, retention and encoding overhead at the existing cadence. No zero-overhead or performance improvement claim is made.

Nothing here changes an actor, paid ticket, native movement, timetable, geometry, admission decision, fixture deadline or strict acceptance rule. No new original log/ZIP request, local JVM, native run, workflow launch, canonical-source/index write or ref mutation was performed for this handoff.
