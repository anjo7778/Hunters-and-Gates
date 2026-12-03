# Phase 7 testing continuation — 3 December 2026

## Acceptance remains open

The canonical Phase 7 source remains `c06c855fe504dd147797d0734e96931e8edc6443`
in [PR 182](https://github.com/anjo7778/Hunters-and-Gates/pull/182).
[Run 47106925587](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47106925587)
finished **9 of 11 jobs passing**. Modern native had 745/746 passing tests;
the ordinary journey exceeded its original 45-minute total deadline. No later
diagnostic result changes that historical acceptance record.

The local candidate reconciles tested Phase 7 corrections at
`e1e336467d655f65703df278f6f431f8bf88e074` with reviewed Phase 4 source
`101069c6897aff00c10f09414d36ace2cd2bc4b2`, from
[PR 52](https://github.com/anjo7778/Hunters-and-Gates/pull/52).
It lives on `integration/phase7-phase4-current-20261203` in a separate checkout.
The original tested checkout and frozen diagnostic sources remain unchanged.
This is development source, not a release or Test Studio activation.

## Timber callback isolation

The synchronous post-harvest fixture teleports its worker into a new control
scene. A genuine idle navigation path can remain at that boundary, correctly
causing the next commission to be denied as busy. The production service must
continue to refuse that busy worker.

The regression first runs the complete original harvest and replay. At the
synthetic callback boundary it starts a real native path and requires the
commission's busy denial to preserve the original path, gold, tool, lots and
grants. It reproduced the original callback assertion failure. The fixture
correction asserts that no timber activity remains and stops navigation only
immediately before the fixture's existing teleport. Both the original test
and the added regression then passed: **2/2**, with no failures or skips.

Production timber code, original assertions, work/replay behavior and tick
bounds remain unchanged. This is a proven fixture hazard, not a claim to have
recorded the exact cause of the historical canonical failure. See the full
[before/after evidence](evidence/phase7-timber-callback-isolation/README.md).

## Facility captures

The pinned client's `hasChunk` implementation cannot establish that a facility
has arrived or rendered. The new additive predicate requires original camera
pose, the actual server-observed terminal/entrance/headroom/foundation states
in cached client chunks, visible compiled sections, and completion of the exact
native rebuild future for the retained compiled mesh. It requests no chunks,
does not complete or replace native futures, and does not change camera framing.

Each image receives its own readiness evidence; the independent validator
rejects missing or contradictory proof. Final isolated client-test compilation
passed. The rendered runtime, actual mixin application, and visual review of
the eight new facility images still require execution on the combined source.
See [capture contract](PHASE7_FACILITY_CAPTURE_READINESS.md) and the retained
[verification receipt](evidence/phase7-testing-continuation/facility-readiness/review-receipt.json).

## Frozen hosted diagnostic

[Diagnostic PR 189](https://github.com/anjo7778/Hunters-and-Gates/pull/189),
[run 47119723152](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47119723152),
ran the authenticated merge `b0ada4506523ddc34c010594822a7609f20cd4ff` with
tree `95e8c6a601d7d0b87222218ee6458bdbffc2c82d`.

- Native validation passed **746/746**, plus **648 JVM unit tests**. This is a
  nonreproduction of the intermittent timber assertion, not a repaired result.
- The journey completed **900 checks and 43 original PNGs**, including both
  international train legs and both metro legs, then failed its original total
  watchdog at **2,700,010 / 2,700,000 ms**.
- The current public-flight boarding step had used only **3,306 / 240,000 ms**.
  It did not fail its own ordinary step deadline. Flight, charter, private
  aircraft and same-world reopen were not accepted.
- Original artifact **15732942429** is 14,627,406 bytes; SHA256
  `f3d2c2abe7edc8ac47585dc6bde3a7114036e4dd2cbca355804012cd84304837`.
  All 59 archive members, 3,189 authenticated files, 3,186 original tracked
  files, and the original PNG integrity were independently checked.

The [retention receipt](evidence/phase7-testing-continuation/retention-receipt.json)
indexes compact original/source evidence. The original ZIP and all 43 PNGs
remain intact; their integrity check is not a visual-quality approval.

### Road observations describe two different mechanisms

Across one sampled stationary interval of about 166 seconds, the taxi's native
body advanced 3,319 ticks while its signal remained physically red during ten
observations in five nominal-green windows. The signal's native block future
was ready while its entity-ticking future was pending. This does not establish
every predicate or the unobserved asynchronous producer responsible for delay.

A separate sampled body-freeze interval spans at least 305 world ticks and
about 15.3 seconds. Its entity was tracked but absent from the actual ticking
list while native chunk readiness was incomplete; it resumed after readiness
and ticking membership recovered. The longer stationary interval must not be
reported as a frozen vehicle body.

The added regression independently establishes the controller defect with
actual native ticket levels, holder futures and an observed entity. The original
production predicate fails when a genuine BLOCK_TICKING holder requires a green
signal but its entity-ticking future is unavailable. The minimal correction
retains `areEntitiesLoaded` and uses the native chunk source's
`isPositionTicking` predicate, matching block scheduling rather than requiring
the stronger entity-ticking state. No chunk is requested or forced.

The same regression and compiled test class then pass all three phases:

- FULL-only: 601 ticks retain the identical complete chunk block-state hash.
- BLOCK_TICKING: 601 ticks include vehicle green and pedestrian WALK windows;
  the actual marker entity remains at tick zero.
- ENTITY_TICKING: 601 ticks retain correct signal phases; the same marker
  advances exactly 600 native ticks.

The failing-before and passing-after launches use identical native commands and
argfiles, independent fresh disposable worlds, and the same test filter. The
successful after-run is **1/1**, not a full-suite or generation-order result.
Earlier exit-137 startup attempts reached no GameTest or XML and are preserved
as infrastructure failures. This regression proves the readiness contract; it
does not add missing observations to the historical hosted journey.

### Aircraft reconstruction and current upstream solution

Two original server observations, 41 native ticks apart, show four stationary
aircraft on the same physical segment in opposing directions. Pinned native
occupancy and pathfinding probes reconstruct the same segment and predict zero
restart clearance for all four aircraft. The opposing leaders are 3.551492 m
apart, inside the native 16 m stopping space; same-direction followers are
exactly 46 m behind their leaders.

This strongly supports an opposing-occupancy deadlock. The live occupancy maps,
manual overrides and evaluated blocked-distance branch were not captured, so
it remains a reconstruction rather than a live branch trace. The complete
[flight receipt](evidence/phase7-testing-continuation/hosted-road-diagnostic/flight-review/receipt.json)
preserves those limits.

The reviewed Phase 4 source already admits AIRPLANE departures through the
existing native component authority, includes airport links in that topology,
and suppresses instant deployment while retaining **two aircraft per siding**.
This reconciliation uses that implementation. Its admission rules prevent new
conflicting departures; admission alone does not recover an already deadlocked
saved fleet.

Read-only saved-world review also found that the current dispatch policy string
is still `native_single_track_train_ferry_departure_v1`. Operational checkpoints
can skip reconfiguration and already-on-route aircraft bypass departure
admission. No migration or recovery of a previously jammed compatible save is
claimed by this candidate.

The [explicit prior AIR approval](PHASE4_NATIVE_AIR_WAIT_APPROVAL.md) authorizes
the upstream 45-minute bounded AIR observation and 75-minute whole-journey,
78-minute process and 90-minute CI limits. The ordinary 240-second steps and
native clock-stall guards remain. No historical timeout is retroactively
converted to a pass.

## Integration decisions and remaining gates

The integration preserves Phase 6/7 equipment, Curios, forge, immersion,
smartphone and native test behavior together with newer transport and interface
work. Runtime dependency inventories contain the union of reviewed pins.
The candidate retains Phase 7's original first-party release selection;
the local source merge does not select or activate a new managed release.
Font provenance is added without broadening unrelated asset permissions.

The phone layout supports all twelve Phase 7 apps while retaining the upstream
eight-app layout contract. The 23 original Phase 7 phone images use
`phase7_phone_*`; the 11 upstream phone images keep `phone_*`. Both independent
validation paths remain mandatory. All 72 original client-evidence tests and
one added cross-journey negative control pass. The added control initially
hit the existing filename rejection before its intended item-metadata check;
only its synthetic filename was corrected, and the original failure is retained.

Review also found overlapping native landmark hooks that compilation alone
cannot detect. Phase 7's unchanged `NativeLandmarkReadinessMixin` now remains
the single release/finish lifecycle owner and no-timeout-fallback guard. The
newer `NativeLandmarkChunkMixin` keeps both modern radius-two readiness gates
verbatim and drops only the duplicate ticket lifecycle wrappers. Existing native
tests retain success, saved-state, reset and deliberate-exception controls. The
[reconciliation receipt](evidence/phase7-testing-continuation/integration-landmark-review.json)
records the exact pinned bytecode and remaining runtime check.

Production compilation passed during preflight. The initial full Python run
completed 546 cases with one failure in the new negative control's synthetic
filename; this was the same fixture issue described above. These intermediate
checks do not replace the frozen candidate's final validation receipt.

## Final local validation

The frozen tested commit is `4e9d4b3b40a5f67e2b2f7b45e29544d65e846b58`,
tree `6389cff839cb30979eb8087c48941223183ee7fc`. The full/city/transport
profile uses the pinned JDK 21 and verified runtime dependencies. All executable
source remained unchanged during the final checks. The subsequent retention
commit adds documentation and evidence only.

| Gate | Final result |
| --- | --- |
| Full Gradle build | Passed; main, unit, GameTest and clientTest sources compile |
| JVM unit suite | **715/715**, zero failures, errors or skips; 149 original XML reports |
| Complete Python suite | **546/546**, zero failures or errors; 125 input hashes unchanged |
| Native runtime linkage | **140 holders** linked in the isolated combined profile |
| Watchdog/support controls | Five separate-JVM watchdog checks; valid cellar plus six corrupt/bounds controls |
| Assets and built JAR | **706** source records and all corresponding packaged bytes/notices verified |
| Focused native integration | **5/5 selected from 771 registered cases**, zero failures/errors/skips; native exit 0 and normal save/shutdown |

The five native cases are the original timber journey, its added callback
isolation regression, the three-state signal regression, the original landmark
lifecycle with its 650-tick pending/reset/exception controls, and the upstream
radius-two original-ticket construction case. The latter built once with its
native ticket held and 505 native blocks observed. All five retain their
original distinct batches and deadlines. The game ran after Gradle exited,
with a 1536 MiB heap and two processors; these local resource settings are
recorded separately from hosted CI settings.

All 3,802 recorded native runtime input files were unchanged after the run.
The original native XML SHA256 is
`0631312ab9e5a131607289579f6101b0ff449da55fee4427323c2738b93382c8`.
See the complete [final validation summary](evidence/phase7-testing-continuation/final-validation/validation-summary.json),
[build receipt](evidence/phase7-testing-continuation/final-validation/gradle-receipt.json),
[Python receipt](evidence/phase7-testing-continuation/final-validation/receipt.json),
and [native receipt](evidence/phase7-testing-continuation/final-validation/native-focused/receipt.json).

## Remaining acceptance and publication

The full native profiles and Society-absence controls, strict rendered client
and normal journeys, coastal pause/reopen, independent generation-order
comparisons, facility image review and actual same-world reopen remain required
on the combined candidate. The five-case native selection is deliberately
focused; it does not replace the full 771-case inventory or the canonical matrix.
The original canonical source still has 9/11 jobs passed and remains draft.

New hosted execution requires publishing the concrete candidate branch.
Automatic approval review rejected the earlier attempted GitHub push because
the current instruction did not explicitly authorize external code publication.
No alternate publication route has been used. The prepared next action is to
push `integration/phase7-phase4-current-20261203` and open a draft PR against
`checkpoint/phase7-completion-20261203`, preserving the failed canonical source
while running the full matrix on the new combined revision.

Local build/dependency paths in this isolated checkout are untracked symlinks
to prepared runtime inputs and outputs; they are not candidate source files and
must not be included in a commit. The original tested `phase7-testing` checkout
is still preserved at `e1e336467d655f65703df278f6f431f8bf88e074`.
