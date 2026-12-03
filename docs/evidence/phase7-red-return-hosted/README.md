# Hosted red-return diagnostic: non-reproduction

**The original canonical return failure remains unresolved. This single hosted diagnostic passed; no production fix is claimed.**

Diagnostic [PR 186](https://github.com/anjo7778/Hunters-and-Gates/pull/186) ran [workflow 47084577337, job 144177085638](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47084577337/job/144177085638). Its actual CI merge was `ccc948b49b7d65c74ae5f5b5c1bc96481feab862`, tree `37bae3125ee4da0dd481eacceaf409d5f67f729b`, from remote head `1c56ea2787ba079dca4fc0cde75577ee17aede74` and frozen base `325831dc42f04978855347aed131f55f88fccbf6`.

The workflow authenticated all 3,177 original tracked files against the frozen source before applying the exact reviewed 48-line read-only observation patch. The hosted manifest was independently compared to the reviewed Git tree. The executed test's SHA-256 was `85431a1caae5d70252401d110ce1516fb63e7e4e7a82f401caa4318d8b4df1f4`; the patch's was `092cbf42b0534799d0a4a3681c85a5fc173b7ced5bc96d11cd5728c734931476`.

The original hosted prelude, default JVM settings, original native command and 30-minute job bound were preserved. Every original assertion and readiness condition remained unchanged, including the fixture's 120-second wall and 30,000-native-tick limits. There was one complete ordinary invocation, with no retry or additional native profile.

## Observed result

The original XML contains **656/656 passing native cases**, with no failures, errors or skipped cases and exactly one red-return case. The native process and log-copy process each exited 0. All three diagnostic snapshots occurred exactly once.

At world tick 12,154, the native return interaction synchronously cleared the dungeoning flag, instance tag and participant membership; removed the completed empty native instance; and recorded the gate clear exactly once. The player returned to `(603.5, 80.0, 344.5)`, at distance squared `9.25` from the expected fixture center.

At tick 12,155, Society's active-gate marker and occupancy had also cleared. The existing readiness guard then admitted the original final assertion, and every original predicate was true. These snapshots do not reproduce or identify the constituent that failed in the earlier canonical run.

## Retained original evidence

`native.xml`, `result.json` and `source-authentication.json` are original artifact files. `authenticated-files.json.gz`, the executed test source and the observation patch retain source proof. `ordinary-gradle.log.gz`, `native-latest.log.gz`, `native-debug.log.gz` and `job-original.log.gz` retain complete logs without omitted lines. The patch and applied diff are stored as gzip to preserve their exact bytes, including normal patch context whitespace.

`hosted-diagnostic-original.zip` is the unchanged original artifact, ID **15708134651**, size **368,377 bytes**, SHA-256 `eb78a0ed7a02aa599a52b15b2974b70fb2c40ac80502faabb98da0c92c5692cc`, matching GitHub's digest. It also retains every uncompressed original member. All original artifact-member hashes and compressed representations were verified.

`return-snapshots-original.log.txt` is an exact diagnostic-line excerpt; `return-snapshots.json` is a parsed convenience view. `verification.json` records the independently checked result, source identity, limits and retained file hashes. The separate earlier diagnostic commit `6a6b3698d2277f1641f4dc16f42fbb35810eeb7f` preserves the original canonical failure and local non-reproductions. This directory does not replace that failure with a pass or claim that canonical PR 182 has been repaired.
