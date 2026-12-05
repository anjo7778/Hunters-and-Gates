# Story completion correction evidence

This record preserves the original failed acceptance and the provenance of the
following corrections. It does not turn earlier or focused checks into acceptance
of the corrected source. Current combined acceptance is reported on
[PR 203](https://github.com/anjo7778/Hunters-and-Gates/pull/203).

The [subsequent hosted failures and native fixture corrections](followup-native/README.md)
retain the original results for published source `598e267053b0b743b6a6d7077454129df0151fb0`
and distinguish each focused local correction from complete hosted acceptance.
The [altar approach and original-object follow-up](followup-altar/README.md)
preserves the source-matched PR failure on `5a75eacf7f3f364475ed84f4fb21903f48664342`,
six separate local attempts, the reviewed four-file correction, and its final
independently verified native receipt. It keeps unobserved historical reload
causation and unexercised boundary physics explicit. Both genuine acquisitions
still require hosted validation on the newly committed fixture sources.
The sections below preserve the preceding correction cycle and its original scope.

## Original hosted result

[Run 47383813905](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47383813905)
tested `2cccc10528da3d0de0977bef744b0e64681431a2`. Eighteen nonpublication jobs
succeeded, including the separately labelled city-disabled diagnostic; two jobs
failed. Publication was skipped. Both dedicated story profiles passed (56/56 and
33/33), as did rendered story, rendered client, four starting eras and their
comparison, city generation, native staffing and the coastal ferry.

The modern native full-provider suite passed 1,157/1,157. Its optional-Society
absence suite passed 713/714 and failed
`remotecuescarryactualpaidgeometrytonativeaudienceandexpire` at the assertion that
the live source had a warning older than four ticks. The original XML and source
identity are retained in `originals/`.

The rendered journeys job reached the original 75-minute total deadline while
waiting for authoritative boarding of private charter leg 1. The client was
locally mounted, but the independent simulator observation never confirmed that
passenger. The full original failed result remains in the workflow artifact;
`originals/charter-first-latch.log` retains the first five local observations and
the actual paid purchase. The failed run is not a completed charter, owned-aircraft
or save/reopen result.

The earlier same-transport-source run on `12f65309` passed the complete journeys.
That intermittent success does not replace the newer failure. In particular,
the old `native_update_queued` diagnostic meant **ever observed queued**: it did
not prove that an update remained queued or that a server accepted it.

## Correction provenance and boundaries

The story branch had missed two existing transport fixes from the system
integration work. The relevant patches are brought across without importing the
unrelated integration branch:

- `adb308e04774e980c598a9fdfe99d47400d3f077`: preserve a paid charter for a
  finite 45 game minutes before boarding, using the existing saved game-clock
  booking. Direct-flight duration is not a bound on the native aircraft's
  circuit or queue. Missing-body, cancellation, arrival, native wallet and
  one-time refund behavior remain owned by the existing transport service.
- `65d923ce7fd6adbd67a650cd611aa0bcd96c400c`: after the native engine itself
  establishes an initial local ride, send its own ordinary initial update.
  Server ticket, source, route, platform and open-door admission remain
  authoritative. A rejected local ride is revoked for its exact source and
  corrected to the existing server position; a stale rejection cannot revoke a
  different active passenger or grant a free return journey.

The rendered fixture keeps its existing four-client-tick and quarter-block
physical input bounds. Merely queuing an update no longer ends walking while the
player can still overlap the original doorway. No fixture creates or replays a
boarding packet, assigns a native rider, moves an aircraft, changes a fare or
changes a native timetable.

A bounded, read-only client-test observer now records the original native send,
production guard verdict/reason and simulator application for the current
passenger. It keeps at most 64 events for the selected vehicle and exact local
world/connection. Queue history and current queue state are labelled separately.
The original boarding wait also retains the actual paid charter state and fails
promptly if that ticket is already missing or terminal.

All original movement, fare, identity, arrival, save/reopen, native-clock and
watchdog checks remain required. The fixture, process, workflow and individual
AIR wait limits are unchanged. Human pronunciation review and combat-balance
playtesting remain separate from automated acceptance.

## Sans remote-cue fixture correction

The failed fixture placed its remote observer on a fixed +Z line and checked
eligibility after a fixed GameTest delay. Production admission instead requires
the observer's current body to intersect an actual delivered warning ray that
has aged four authoritative world ticks. A charging native profile can turn;
neither the assumed ray nor time since the fixture cast establishes that condition.
The original failed XML does not identify which assumption caused the hosted
failure, and this correction does not change production Sans behavior.

The corrected fixture receives the original paid source's real decoded warning,
positions its controlled observer once 110 blocks along that delivered ray, and
checks that the observer occupies loaded, unobstructed space inside the warning
volume and beyond the ordinary 96-block renderer boundary. The observer then
stays there. Immediate eligibility and every observed pre-threshold tick must
remain denied; the positive assertion runs exactly four world ticks after the
original packet timestamp. It never waits until `canAffect` becomes true or
manufactures a warning or refresh. After the observer leaves the actual finite
audience, all subsequent packet-absence, eight-tick expiry and native source
cleanup assertions remain required. Cleanup is idempotent on success, failure
and rerun. The original two-tick first-warning bound and 90-tick test deadline
are unchanged.

## Local validation of the consolidated corrections

These checks ran against the consolidated working tree based on
`2cccc10528da3d0de0977bef744b0e64681431a2`; they do not claim a completed hosted
acceptance run. [Java validation](local/java-validation.json) records the changed
source hashes, all 248 JUnit suite counts and hashes, and the built artifact.
The [complete local build log](local/java-build.log.txt) records successful
`test`, `compileClientTestJava` and `jar` tasks.

| Check | Verified local result |
| --- | --- |
| Java unit tests | 1,056 passed in 248 suites; zero failures, errors or skips |
| Client fixture compilation | `compileClientTestJava` passed |
| Production artifact | `huntersgates-0.6.0-story-dev.2.jar` built successfully |
| Artifact integrity | 24,119,774 bytes, 4,667 entries, no ZIP CRC error |
| Full Python suite | 914/914 passed in 471.179 seconds; zero failures, errors or skips, process exit 0 |
| Focused Sans native fixture | 2/2 passed with Society absent; zero failures, errors or skips, process exit 0 |
| Focused native transport controls | 4/4 passed with full providers; zero failures/errors/skips, exit 0 and complete dimension saves |

Built JAR SHA-256:
`53eeb07c5dcb7bad3c47eebd4d7a3dd15af9a92118bbd66be57a941b2f8dd476`.

The full Python command was `python -m unittest discover -s tests -v`, run from
the repository root with Python 3.12.16. Its [complete log](local/python-unittest.log.txt)
and [machine-readable result](local/python-validation.json) retain all 914 cases.
This is the full local definition/verifier suite, matching the earlier 914-case
baseline; synthetic verifier inputs do not count as rendered gameplay proof.

The corrected Sans native check used the pack/cities/transport profile with
Society and TaCZ absent, selected only the two remote-cue cases, and completed
dimension saves before process exit. Its [raw XML](local/sans-native/corrected-passed/gametest-results.xml),
[complete native log](local/sans-native/corrected-passed/latest.log),
[Gradle log](local/sans-native/corrected-passed/gradle.log) and
[command/source receipt](local/sans-native/corrected-passed/receipt.json) are
retained separately from the original failed hosted XML. The fixture SHA-256 was
`b816ef80506225efc5567475d7d9015f8c7090495ab2cdf3278283eb58ed58cf`
and the recorded source hashes remained unchanged through execution.

The [first corrected launch](local/sans-native/corrected-isolated-runtime.log)
exited 137 during startup before tests and produced no XML. It remains incomplete
execution evidence. The successful retry used unchanged source with a 1,280 MiB
game heap and 512 MiB Gradle heap; only that retry contributes the two native
passes above.

The local Java regressions cover the charter's original saved creation time,
the exact 2,700/2,701-second boarding boundary, a native-circuit wait beyond the
old direct-flight estimate, materialized and terminal journeys, rollback, and a
single refund across save/load. The imported native ownership control for the
actual wallet, original-body loss and paid arrival is separate from these unit
results and still requires corrected-source native execution.

Full hosted validation of the corrected source is still pending, including both
modern native provider profiles, complete rendered transport journeys, the
dedicated story checks and the remaining acceptance matrix. Earlier hosted
passes and focused local checks cannot substitute for that corrected-source
result. No release or activation is asserted by this record.

The [four native transport receipts](local/transport-native/receipt.json) retain
the original XML and complete Gradle/native logs. A fresh full-provider world
passed native clock and snapshot-copy controls, actual train travel with the
original unpaid-packet rejection and native disk reload assertions, and the
new charter wallet/cancellation/body-loss/arrival controls. Every checked addon
source hash stayed unchanged during the run. These focused native controls do
not claim rendered physical boarding or a complete charter flight.
