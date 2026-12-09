# Independent city construction: local verification

**Historical evidence for the candidate published at `a2fa55eaa2f412c76f5ec1fed5efe42e203a6fdd`.**
The later [growth, construction-supply and original-repair evidence](../autonomous-growth-20261208/README.md)
records a different, separately tested source. These original results and raw
artifacts remain unchanged; they do not qualify that continuation.

These are component results for the multi-site candidate based on
`b514b435871853de1fe4eb8676ce31f3127b3fbc`, recorded on 2026-12-08.
The candidate was an uncommitted isolated worktree during these runs.
The archive preserves exact source hashes; it does not label the base commit
as the source of the new passing behavior.

| Run | Original result |
| --- | --- |
| Full JVM suite | 1,077 passed in 255 XML reports; zero failure, error or skip |
| Final selected native set | Exact 14 passed: eight new cases and six regressions |
| Society absent | Exact three infrastructure cases passed |
| First selected native attempt | 13 passed, one failed; retained as failed |
| Corrected concurrent-mining fixture | One passed; both original workers extracted at 60 native ticks |

The final command reused the passing JVM results (`:test UP-TO-DATE`); it did
not execute 1,077 tests a second time. The final combined native run did execute
all 14 selected cases. All 3,620 `addon/src` hashes match the final frozen tree.
Present/absent runtime linkage counts of 304/187 holders are not execution
counts.

## Evidence

- [Verification receipt](verification.json): outcomes, runtime, limits and artifact hashes.
- [Independent audit](independent-audit.json): exact native names, JVM totals and final source comparison.
- [Final native XML](native-final.xml) and [Society-absent XML](optional-absence.xml).
- [Original failed native XML](prior-native-failed.xml) and [corrected mining XML](corrected-mining.xml).
- [Raw evidence archive](raw-evidence.tar.gz): original JVM XML, execution logs,
  native logs, initial/final source hash snapshots, publication input manifest,
  verifier receipts and the frozen local Java launcher. `archive-members.json`
  records every included file's byte count and SHA256. A large original failed
  world archive remains in the isolated workspace and is identified by hash in
  the receipt; it is not part of this compact Git publication.

The initial mining fixture retained source chunks but did not retain the full
destination facility or establish the existing worker-visibility prerequisites.
Only its fixture changed. The correction retains the original workers, actual
ore/tool consumption, ordinary native ticks and the original 90-tick bound.
The single corrected rerun and the final complete selected set both passed.

## Rechecking the compact evidence

From the repository root, extract the archive into `/tmp/multicity-evidence`,
then use the reader from this historical revision. The current reader includes
additional required cases and must not be used to relabel this smaller set:

```bash
git show a2fa55eaa2f412c76f5ec1fed5efe42e203a6fdd:tools/verify_autonomous_development.py > /tmp/multicity-evidence/verify_autonomous_development.py
python /tmp/multicity-evidence/verify_autonomous_development.py verify jvm --results /tmp/multicity-evidence/junit
python /tmp/multicity-evidence/verify_autonomous_development.py verify combined_native --results docs/evidence/autonomous-development-multicity-20261208/native-final.xml
python /tmp/multicity-evidence/verify_autonomous_development.py verify optional_absence --results docs/evidence/autonomous-development-multicity-20261208/optional-absence.xml
```

At that revision, the focused workflow performed clean exact-commit runs in
four independent jobs. This local receipt makes no assertion about their
hosted outcome.

## What the results establish

The fixtures exercise local admission, conserved funding, separate workforce
and carried stock, independent utility capacity, local repair custody, finite
ore depletion, separate household deeds, old-save encoding, and original
construction/reconstruction regressions.

They explicitly author endpoint blocks, finite stock and worker positions.
They do not establish organic generated-world growth, autonomous production
of every blueprint material, complete worker journeys, a separate-process
save/rejoin, measured large-city performance, or rendered usability.

See [the implementation record](../../modern-city-overhaul/AUTONOMOUS_DEVELOPMENT_MULTICITY.md)
for exact behavior, fresh-plan compatibility and remaining requirements.
