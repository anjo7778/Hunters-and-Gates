# Focused native landmark readiness validation

Local source commit `c97b3e7647b8d54cae40c458d5bcc06931e89396` passed one fresh, filtered native GameTest. At 650 actual game ticks the same seeded native Farwatch claim and native region ticket remained pending, actual FULL readiness was false, and the original builder had not run. Releasing the held original FEATURES completion allowed real FULL readiness and exactly one original Farwatch build, physical geometry checks, native markRaised and ticket cleanup. Pending native reset and a deliberately injected build-call exception also verified cleanup.

The production change only guards the existing automatic raiseTick readiness branch and retains the original ticket until original finish returns or throws. Original planning, builder randomness, placements and native markRaised remain unchanged. The observed earlier Farwatch getChunk wait established the defect; the retained timeout evidence did not distinguish readiness-wait expiry from ticket release as its trigger.

This evidence covers a seeded native claim and its lifecycle. It does not prove automatic site selection, optional Society absence, a full native suite, rendered travel or canonical journey performance. Original rendered fixture and process deadlines were not changed.

`receipt.json` binds the local source, exact candidate file hashes, fresh-world setup, command/profile/bounded local heap and original logs/XML. Both logs are retained as lossless gzip streams; original hashes are recorded separately from compressed hashes. No workflow was launched and no remote or canonical ref was moved.

## Separate fixture persistence follow-up

After the completed c97 native run, static review identified a longer-run fixture risk: a normal autosave can persist the temporary dirty landmark Data, while restoring a clean cache object alone would not schedule original contents for the next save. Inspection of this original run found no saved landmark `.dat` file; no contamination is claimed for the completed pass.

Test-only commit `5bb1fa09963353b58c36bb7dc7639ca915295c56` captures original Data through its public native owner, checks cached identity, restores that exact object and marks it dirty. Native queued IO preserves write order. No custom file operation, flush, game clock or production behavior was added. The [source audit](persistence-source-audit.json) identifies the exact native methods/source hashes.

The amended fixture compiled successfully in the full pack/city/transport profile configured with `withoutSociety=true` (13 seconds). [Follow-up source receipt](cleanup-source-receipt.json) keeps those hashes and that compile separate from the original native PASS. This evidence does not claim a native game run after the cleanup-only change; subsequent combined validation belongs to the root candidate.
