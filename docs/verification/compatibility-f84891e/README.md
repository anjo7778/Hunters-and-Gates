# Food chunk checkpoint release contract

The published compatibility job failed before native startup because the release
validator still allowed only `FoodExhaustionMixin`. The actual Food configuration
also declares the original `FoodChunkMapInvoker`, which checkpoints a harvested
chunk before finite Food output can be persisted. The three positive archive
fixtures likewise omitted its compiled class.

## Hosted failure

- Repository: `anjo7778/Hunters-and-Gates`.
- Published head: `f84891e1906c240c71be22a7db199930bbab278c`.
- Actual PR merge checkout: `b0acfc17b6dcbc897dbfd31419c9694be1f721e4`.
- [Compatibility job 147993088391](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48212822910/job/147993088391), run `48212822910`.
- Failed step: `Validate definition and transaction regression tests`.
- Original result: 1,557 Python tests, three errors, all from the outdated Food
  mixin contract. The native boot/save/reopen step and dependent integration
  acceptance job were skipped.

`diagnostic.json` retains the source, job, step and workflow observations.
`original-job.log.gz` is the complete decoded original job log;
`failure-excerpt.txt` contains the three errors and their summary. Workflow states
in the diagnostic are the retrieved snapshot, not a later status claim.

## Exact contract repair

The publisher now requires precisely `FoodExhaustionMixin` and
`FoodChunkMapInvoker`, both exact-case compiled class paths, and the single
original metadata declaration. It uses the existing duplicate-key-safe mixin
parser and preserves all other archive and release checks. Configuration
comparison also preserves JSON type distinctions, so an integer cannot replace
`required: true` and a boolean cannot replace `defaultRequire: 1`.

The original three fixture builders now include the invoker class. One additional
test exercises missing hunger/invoker classes, the old declaration, substituted
or additional invokers, wrong JSON types and an incorrectly cased class path.
The production mixin configuration, invoker, dependency pins, native profiles and
workflow gates are unchanged by this repair.

## Local verification

Verification used clean base `473cb5e2b5957367f36fdddd68d7fc6b8d369ec8` plus this
publisher/test patch. `validation.json` binds the checked source files by SHA-256.

| Command | Observed result |
| --- | --- |
| `python3 -m unittest discover -s tests -p test_power_release.py -v` | 40 tests passed in 0.244 seconds |
| `python3 -m unittest discover -s tests -v` | 1,561 tests passed in 140.856 seconds; zero failures, errors or skips |

The complete local discovery output is retained in
`local-python-discovery.log.gz`. The pinned JDK 21 was on `PATH` for the suite's
existing Java helper compilation. No Gradle or native server was launched for
this validation, and no hosted workflow was rerun. These local results establish
the exact release-contract repair; they do not claim the skipped hosted native
acceptance passed.

`sha256.json` covers every retained evidence file other than itself.
