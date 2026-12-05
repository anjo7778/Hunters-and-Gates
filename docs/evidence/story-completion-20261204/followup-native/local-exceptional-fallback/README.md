# Exceptional Individual native admission fallback

This bundle retains an intentionally failing native control and the corrected
focused pass. Both execute the original
`exceptionalindividualpursuesobservedthreatthroughrealnativecombatandreload`
case with Hunter Society present. They are local evidence; full hosted acceptance
is a separate gate. The failed control is not counted as acceptance.

## Observed defect and correction

The native owner can admit its conserved champion at a fallback position. The
original fixture placed its target at a fixed `center.offset(-6, 0, 0)`, which can
coincide with that admitted body. With initial distance zero, the original demand
for more than four squared units of recorded approach is impossible.

The failed control places two stone blocks at the preferred `+6` admission
position inside the existing disposable pad, including the owner's permitted
one-block-higher retry. The native owner chooses its own fallback; the fixture
does not move or replace the admitted guard. The original fixed target then
starts at the same coordinates as the guard, and the original navigation
assertion fails.

The correction retains this obstruction as regression coverage. After observing
the original admitted body, it selects a controlled target from the four
`(+/-8, +/-8)` corners of the existing pad. A candidate must have supporting
terrain, loaded whole-body clearance, native line of sight, the original region,
and at least 14 blocks of separation. It does not change production admission,
navigation, combat, objective, or saved-data behavior.

| Evidence | Forced fallback, original target | Forced fallback, corrected target |
| --- | ---: | ---: |
| Native cases | 1 | 1 |
| Failures / errors / skips | 1 / 0 / 0 | 0 / 0 / 0 |
| Process exit | 1, expected control failure | 0 |
| Initial separation squared | 0.0 | 260.0 |
| Actual guard movement squared | 0.0 | 236.25837951543843 |
| Stored closest distance squared | 0.0 | 0.7649220625994708 |
| All dimensions saved | Yes | Yes |

The original hosted failure XML records the same navigation assertion but does
not contain admission coordinates. This control proves a fixture defect that
produces that assertion; it does not establish the exact geometry of the original
hosted execution.

## Original assertions and time bound

The original **12,000-tick timeout**, native terrain readiness requirements, and
test sequence remain. The correction changes target setup, adds the forced
fallback prerequisite, and records diagnostic positions. It preserves:

- More than four squared units of actual guard movement **and** more than four
  squared units of improvement in the saved objective's closest distance.
- A genuine native lethal attack whose first death is cancelled: the victim
  remains alive, the accepted hit is recorded, and neither objective completion
  nor a disaster casualty is granted.
- The independent colony's existing SUSTAIN campaign.
- A subsequent real native kill of that exact victim, one completed objective,
  and exactly one confirmed casualty.
- Conservation of the original champion, population, and supply accounting.
- Exact existing native SavedData roundtrips, including personal progress and
  the original casualty.
- The original 25 subsequent real ticks, exactly one unchanged original
  completion and casualty, the same conserved individual, and bounded history.

The positive run reached the original replay checkpoint with sequence 1 retained
once, one victim plan, and one casualty. No deadline was extended and no positive
assertion was replaced with a wait-until-pass condition.

## Retained files and provenance

`original-fixed-target/` and `corrected/` each contain the original raw XML,
unmodified receipt, exact executed fixture snapshot, and losslessly compressed
runtime and Minecraft logs. Decompressing a `.log.gz` yields the original bytes;
`provenance.json` records both raw and stored byte counts and SHA256 digests.

`fixture-baseline-598e267.java` is the exact fixture from commit
`598e267053b0b743b6a6d7077454129df0151fb0`.
`baseline-to-forced-fallback.diff` shows the diagnostic control changes, and
`forced-fallback-to-corrected.diff` isolates the placement correction between the
two executions. The latter changes only this fixture among the 3,273 captured
addon Java, JSON, and TOML sources.

`source-stability.json` records the run-time source checks. The corrected before
and after manifests are byte-identical. Their full canonical manifest is stored
once as `corrected/source-hashes-before.json.gz`. The original negative before
manifest is exactly reconstructible from it using the one fixture hash override
and serialization settings in the summary; this reconstruction was checked
against its original bytes. The negative run's unmodified receipt records the
successful post-run source comparison; a separate negative after-manifest was
not preserved.

`provenance.json` includes the exact shared command, runtime profile, source
identity, scope, and limitations. `manifest.json` hashes every retained file in
this bundle other than itself. The source runtime used a 1,280 MiB game heap and
a 512 MiB Gradle heap with the one-case filter. No full native matrix or hosted
acceptance count is inferred from these focused results.
