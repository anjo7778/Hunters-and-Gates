# Original coastal fixture success; profiling export failed

The original coastal gameplay fixture and its existing strict ferry verifier both
passed in diagnostic PR 184, run `47072089194`, job `144133810943`. The overall job
failed later, during export of the diagnostic recordings. This evidence does not
represent acceptance of the latest combined Phase 7 source.

## Source identity and unchanged profile

The actual checkout and fixture source stamp were
`39470a45e54ddbc775f0dee30365ed2bf05c5043`, with diagnostic PR head
`cc83f7577e4ddf6a40373e077a59e9db427f0df2`. The runtime source reference was
`e7145eadc212f66037f95d459cfdb7bb1977ca48`, whose complete tree is identical to
`cbc7e88d04fb9da365f45b61521d43b827b648c3`:
`6d4d6778e8c62e9ff651b6644859b2283e372bbd`.

The preflight compared every original tracked path, mode and Git object ID. All
3,117 original files matched; only the external diagnostic workflow and two
diagnostic helpers were added. Production, fixtures, dependencies, configuration
and existing workflows were unchanged. The original-file manifest SHA-256 is
`a1e9a1f6fc130972a60c31b95131b33ea456083945253d7d5aa429cac48e60c1`.

The run retained seed 70, eight countries of size 4096, three regional sites per
country, the full city/transport runtime, a 4 GiB game heap, and the original
240-second step, 2,700-second fixture, 35-minute process and 45-minute job bounds.
The existing native-clock pause probe remained enabled. JFR was added only to
the existing client game; the game received no new CPU cap or time controls.

## Observed gameplay result

The original report records `status: passed`, 179 completed checks and nine
original screenshots. Both paid native ferry journeys, the native server pause
continuity check, ordinary world shutdown, reopening of the same saved world,
and preservation of the original wallet, plans, fleet and passenger state passed.
The unchanged `verify_modern_ferry.py` succeeded in CI and was independently rerun
locally against the complete downloaded artifact with the actual checkout SHA.

The external observer measured endpoint exploration at **201.624870495 seconds**:
from `09:09:39.263962 UTC` to `09:13:00.888538 UTC` on 2026-12-03. These are log
observation timestamps sampled every 0.5 seconds. The entire coastal command
exited zero after **1,436.929348814 seconds**. The earlier canonical endpoint
timeouts remain separate failed runs. This successful run establishes timing
variation; it does not establish a performance improvement or a production fix.

## Existing disposable observer guard

The original fixture included `noncombat_customer_mob_damage_guard_v1`, limited
to Mob-sourced incoming damage to the exact disposable customer during transport
observation. Fall, drowning, vehicle and world damage remained authoritative.
The receipt records zero cancelled Mob damage events and no modification to
entity or ability invulnerability by this guard.

The guard was removed before the real save checkpoint. After reopening, the
fixture verified its absence and the customer's original saved state: survival
mode, entity invulnerability false and ability invulnerability false. This is
evidence for the existing guarded transport fixture and its cleanup; combat
acceptance and the latest combined source have separate gates.

## Profiling limitation

All five explicit JFR dumps succeeded, including the 31,426,000-byte completed
endpoint snapshot. The subsequent export helper incorrectly expected structural
metadata named `jdk.CheckPoint`; the JDK actually reports `jdk.Checkpoint`.
It therefore rejected the recordings. Four post-run scrub invocations also
exhausted their separate 128 MiB tool heaps. The game had already passed.

**No JFR recording survived into the uploaded artifact. CPU sample attribution is
unavailable.** The original export receipt retains these errors. The preserved
GC log and observer records are observations, not substitutes for lost CPU samples.

## Retained originals and artifact

`source.json`, `profiler-receipt.json` and `artifact-receipt.json` are unmodified
originals. `result.json.gz`, `modern-gc.log.gz` and `console-tail.log.gz` decompress
to their exact original bytes. `receipt.json` binds their original and retained
hashes, the timing measurements, and all nine original PNG hashes.

The complete original artifact, including those PNGs, is
[artifact 15703857411](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47072089194/artifacts/15703857411):
3,117,510 bytes, SHA-256
`c55350d3ab45f41c8957141bdf1337dd589c974b4f06c5aa26b14d9d74e9519e`.
The PNGs and complete ZIP are not duplicated in this compact receipt directory.

The verifier command for the complete original artifact is:

```sh
python tools/verify_modern_ferry.py \
  --evidence <extracted-artifact>/addon/build/modern-test-world/modern-evidence \
  --expected-source 39470a45e54ddbc775f0dee30365ed2bf05c5043 \
  --expected-seed 70 --countries 8 --country-size 4096 --regionals 3 \
  --require-clock-pause
```
