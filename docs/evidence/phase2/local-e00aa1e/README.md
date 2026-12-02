# Corrected Phase 2 local evidence — e00aa1e

Later corrected-source client, bounded visual review, hosted build and rendered-city
results are retained in the [accepted rendered checkpoint](../rendered-e00aa1e/README.md).
The observations below remain the original local-only checkpoint.

This checkpoint belongs to implementation commit
`e00aa1e2f8aa7c28ad411046caeaf0e93f2b2c8d`, tree
`5d9a2fbef1e1b1b8b8995d32e5e95bd7d8af5745`.
It records local build, verifier and headless native-server results after the
controls render-order and shared Sprint/Fast Run corrections.

| Gate | Result | Evidence |
|---|---|---|
| Java unit tests | 347 passed; zero failures or skipped tests | Original unit XMLs summarized by `collected-result.json`; build log hash in `checkpoint.json` |
| Build and client-test compilation | Passed | Original build log hash in `checkpoint.json` |
| Complete Python suite | 302 passed | Original Python log hash and completion summary in `checkpoint.json` |
| Full native GameTests | 440 passed; zero failures or skipped tests; process exit 0 | Original `full-gametest-results.xml` |
| Native tests without optional Hunter Society | 288 passed; zero failures or skipped tests; process exit 0 | Original `optional-gametest-results.xml` |
| Native society/family coverage | Passed | Original collector and both family reports |

Both native processes ran from the clean corrected checkout, received its exact
commit in `GITHUB_SHA`, saved all dimensions and shut down normally. Their actual
subprocess return codes were persisted in separate local process receipts.
The [compact checkpoint](checkpoint.json) retains those source identities,
timestamps, outcomes and original receipt/log hashes without machine paths.
The six XML/JSON reports beside it are byte-identical copies of the original
local outputs. Raw logs and machine-specific process receipts are not committed.

The population benchmark is retained as an existing native regression report;
it is not a Phase 2 visual or physical-input acceptance result. Unit/Python
tests were not rerun to prepare this documentation.

## Hosted and release boundary

At **19:52 UTC on December 2, 2026**, all six jobs in each corrected-source
[push powers run 46956167716](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46956167716)
and [PR powers run 46956181459](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46956181459)
were queued. The PR merge checkout
`933baf9aaf2585b31d09913721c8cc9aa3c8bf1c` has the identical source tree.
These are time-bound observations; query fresh status before continuing.
At the **19:54:28 UTC** follow-up, push city-disabled job `143731200969` was
running; the other five push jobs and all six PR jobs remained queued.

The successful [compatibility run 46956181451](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46956181451),
job `143731006991`, concerns the selected published **0.5.0-alpha.5** pack.
Its original downloaded report passed all five compatibility stages. The
server log identifies the loaded alpha.5 addon and normal tick/save/shutdown;
the addon hash matches the selected pack lock. Client gameplay was not tested.
It does not certify publication, installation or activation of the development
**0.5.0-phase2-dev.2** candidate.

Corrected-source combined client captures and visual review remain pending in
this checkpoint. In particular, the rejected blurred controls captures and
Fast Run relocation from `157e0c2` do not certify the correction. Native client
checks must preserve the running pair and show readable controls and Appearance
text in original framebuffers, alongside the existing render-budget, combat,
parkour and camera assertions. Remaining hosted city gates, the private model
render and physical keyboard/mouse acceptance are separate. Eye blinking remains
optional under the user's existing acceptance and is not a completion blocker.

No corrected rendered pass, Phase 2 completion, merge, release publication or
managed-pack activation is claimed by these local reports.
