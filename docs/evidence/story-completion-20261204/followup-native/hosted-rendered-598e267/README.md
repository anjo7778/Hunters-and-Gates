# Original hosted rendered evidence — 598e2670

This leaf preserves the four completed modern rendered originals for published head **598e267053b0b743b6a6d7077454129df0151fb0**, PR checkout **32ea06b71a8d8e086c388158f05df9ebe7dc087d**, and their identical tree **5c5c1c35802c927aeb622b86bb56422f37276550**. It does not certify the subsequent local follow-up source.

| Original job | Outcome | Artifact | Independent verifier |
| --- | --- | --- | --- |
| PR complete journeys, 145342745905 | Failed at taxi checkpoint 256 m | 15896655093 | Exit 1; original correctly rejected |
| Push complete journeys, 145342710275 | Passed | 15899886659 | Exit 0; 1,376 checks and 58 original frames |
| PR coastal ferry, 145342746355 | Passed | 15896955885 | Exit 0; both paid legs and required 24-second pause |
| Push coastal ferry, 145342710144 | Passed | 15894751441 | Exit 0; both paid legs and required 24-second pause |

The full journey verifies seven paid passenger journeys, six native MTR legs, six owned original road frames, three owned private aircraft, two piloted flights, real road navigation and the original save/reopen assertions.

## Native admission observations

[The six-leg observer summary](six-leg-passenger-observer-summary.json) retains the actual send-return, allowed guard-return and native-apply-return stages. All six legs have complete original-vehicle pipelines, with no rejected guard, unavailable sample or dropped observation. There are eleven packet pipelines: ten on-vehicle update applications (including local-position updates) and one off-vehicle application. Their original before/after rider flags show seven boarding transitions, including the real metro dismount/remount before that leg's stable journey start. Packet applications are not counted as distinct boardings.

The first send on every leg has native_update_due_millis=0. The charter's first send-return to native-apply-return takes 20 ms; the public flight takes 30 ms. The signed-negative charter aircraft is the actual paid vehicle, debits exactly 500 gold, flies and alights normally. Its final paid-booking observation is age 7 game seconds with the configured 2,700-second window. This successful ride does not itself exercise the extended-window boundary.

## The PR taxi failure remains separate

The failed PR original reaches 232.769 m, then exhausts the unchanged 240-second checkpoint deadline. Its original body tickCount stays at 404 while world time advances by 1,107 ticks across the x=-800 chunk boundary. The physical signal also records its own missing native ticking eligibility. The successful push taxi later recovers from another native tick pause. Neither a prior pass nor this successful counterpart establishes a causal production repair for the failed PR original.

[The causal review](taxi-readiness-causal-review.md) explains the existing production/native ownership conditions and what the new read-only diagnostic fields can distinguish. Those later diagnostic fields change no chunk requests, vehicle owner, clock, checkpoint, timeout or acceptance assertion; their source is not covered by these hosted originals.

## Retained bytes and independent verification

Each case directory contains the exact artifact metadata, a lossless gzip copy of original result.json, an original-member manifest, and the independent verifier command/result/log. Gzip timestamps are fixed to zero; decompression is checked against the original bytes. The failed PR watchdog is also retained losslessly.

The large original ZIPs, frame images and full decoded job logs remain at their existing scratch paths. [Provenance](provenance.json) and each original-member manifest record precise locations, lengths and SHA-256 hashes. Official archive digests were rechecked while assembling this leaf. No original JSON, PNG, XML or archive was edited.

The independent verifier implementation and its local import dependencies match the published source; their Git blobs and SHA-256 hashes are recorded in [verifier-source-hashes.json](verifier-source-hashes.json). [Rendered job status](rendered-job-status.json) records the final four-job conclusions.

The clearly labelled [earlier story/era context](earlier-story-era-context/source-scope-and-originals.json) carries the previous independent review of the same source tree: full native story 56 and without-Society 33 in both runs, both rendered-story reports, and all eight rendered-era reports. It is a source-scoped review snapshot and original-location index, not a new execution or an acceptance claim for later source.

### Entry points

- [Failed PR journey and original rejection](pr-journey-failed/independent-verifier.json)
- [Passed push journey: independent review](push-journey-passed/independent-review.json)
- [Passed PR ferry: independent review](pr-ferry-passed/independent-review.json)
- [Passed push ferry: independent review](push-ferry-passed/independent-review.json)
- [Retained-file hash inventory](manifest.json)
