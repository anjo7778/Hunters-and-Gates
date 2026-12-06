# Deferred Phase 6 composition — unpublished

This is a complete, reproducible selection plan based on integration source `60b78010071ae6f75c6512a1f1bd585a65ec01c9`, tree `c9b2092aae05b4c22f5d0caa22320a3fa021fbbb`. It is not a release candidate or a statement that the remaining native issue is corrected. Every future correction, diagnostic outcome, qualification, publication and activation field remains null.

## Source selection

The plan carries the paired accepted S fixture files `6acf8c9fcae664b90078bcd3ff3923443964ae63` and `6ab5f854e035d941461ef1d13de0ca2071f497b2`, plus the 14 clientTest changes present in current diagnostic source `9e12006541ef97a888b330ed24735e2aef48b819`. This produces 16 selected source changes: seven replacements and nine additions. No paths overlap between the accepted S pair and the current diagnostic changes.

These include the rail protocol/guide hook dependencies and clientTest configuration, RoadJourneys held-operand diagnostics, the running-report retention change, and the separate active-tick sampler/probe pair. Their exact paths/modes/blobs and dependency groups are in the inventory. Existing source review and historical component acceptance remain attached as evidence; they do not qualify the eventual combined source.

All 2,653 production files, the build script, verifier sources, pins, and 19 canonical workflows stay at their exact 60b bytes. The four specialized diagnostic workflows found in 9e are excluded. Consequently this plan does not enable the dedicated railProtocolObservation or modernSlowTickObservation properties in canonical jobs. Their code remains explicitly opt-in.

## Evidence selection

Only `docs/evidence/**` is imported from checkpoint `8ae98e6465026fe1d833d483264914bc3ba11687`, tree `66c2dee23ea6bcd310774027c9ec1d9627735dd7`. It supplies 1,493 additional evidence files, with no conflicts or missing baseline evidence. All 50 new source-evidence elements from the exact 9e plan are additional and also conflict-free.

The historical checkpoint is never used as a source replacement. Its 18 stale source/workflow replacements and nine missing newer source files are listed explicitly and excluded. Existing Sans/history content and other canonical documentation are preserved because this plan only adds evidence and selects the stated clientTest files.

## Exact known composition

The known selection has 7,364 leaves:5,805 unchanged baseline files, seven source replacements, nine source additions, and1,543 evidence additions. Its computed tree hash is `8cd86cb11fd147c238a9df4369a43af02678a583`. This hash identifies the current selection only. No corresponding Git tree or commit was created, and a future correction will change the selection and require a new complete plan.

The complete plan contains all 7,364 expected path/mode/type/blob tuples and all 1,559 delta elements. All supplied input trees were independently re-encoded against their actual directory hashes. There are no outstanding path conflicts, but native correction and fresh qualification are outstanding.

## Finalization boundary

Root must bind the actual remaining diagnostic result, author and review any supported correction, compose its exact bytes, and qualify the resulting source through every original required gate. Release 12 plus publisher, activation and operational checks remain separate future stages. No historical pass, source-only review, empty future field or provisional hash is an acceptance result.

This work created only unreferenced immutable planning blobs. It requested no original logs or artifacts, ran no JVM/native process, and changed no canonical file, index, ref, branch, workflow or source commit.
