# Combined qualification trigger — review only

Parent source: `024620f7a8382b1f9f900aabad55fee26f0b4a3a`. This follow-up does not move any existing branch, open a new PR, dispatch CI, or change active pins.

The original SLR workflow admits only the two pre-existing push/dispatch branch refs. A separate unified candidate PR would otherwise receive no SLR execution leaves (or all skipped on manual dispatch). The proposed coordinated successor branch name is `integration/system-stability-unified-slr-20261207`; it was not present at preparation.

The original push/dispatch routes remain unchanged. The new pull-request route admits only a same-repository PR with that exact head branch and base `main`. All other pull-request jobs skip without starting native runners. No new push route or path filter is added: the former would duplicate qualification and the latter could silently skip large diffs. All four job groups explicitly check out the event SHA (the synthetic merge for the combined PR), retain the existing 11 profiles, timeouts, source-bound evidence readers, and exact runtime inputs. Combined acceptance must compare the actual Powers, compatibility, packaged qualification and SLR event-source receipts; no historical pass counts. If the final owner selects another branch, revise the exact guard deliberately before starting qualification.

The workflow and its new structural regression have not run in GitHub Actions. Structural readback is not runtime acceptance. Do not advance the candidate until the remaining original runs are reviewed and ownership is coordinated. Alpha.4 stays active; main, other workstreams and saves are untouched.
