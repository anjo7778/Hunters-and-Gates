This is the second attempt. The first eight-case failure, its exact changed source files and its native world are preserved under the sibling native-focused directory. Do not execute this attempt until root coordinates compilation and native launch.

# Focused current-main + Phase7 native integration

This runner is for the unpublished merge preview at `/tmp/phase7-main-preview-f9e565903538`. It does not identify the merged source as a clean commit. `source-inputs.json` freezes actual production/test/resource/configuration inputs before preparation; the native stage verifies those hashes again and records compiled classes, resources, dependency JARs and exact current launch inputs in `runtime-inputs.json`.

Run these two commands sequentially, after all other Java processes finish:

```bash
python3 /tmp/phase7-main-review-evidence-f9e565903538/native-focused-attempt2/run-focused.py prepare
python3 /tmp/phase7-main-review-evidence-f9e565903538/native-focused-attempt2/run-focused.py native
```

Preparation uses the pinned JDK 21, `/tmp/phase7-gradle-f9e565903538`, offline Gradle, one worker, a 384 MiB build heap and two active processors. It prepares the full-pack/city/transport GameTest runtime, verifies holder isolation and captures the current ModDev native launcher. The native stage uses the captured executable, classpath, VM/program arguments and configured environment. Its heap is 1536 MiB with two active processors. It requires at least 2.5 GiB available memory and 256 MiB free in `/tmp`; those are launch guards, not altered native deadlines. No other JVM may be active at either stage. `GITHUB_SHA` is explicitly unset for the unpublished preview.

The original eight exact methods are retained: the original laboratory native-cast test; the three new commit/containment tests; the two native tracking-loss/reentry tests; and the Crown/Soul Anchor and Nullstone integration tests. Three retirement cases are added: nativeRepeatedTrackingLossRetiresTheReplacementActorSession, chunkDemotionRetiresNpcEffectsAfterTraversalAndRejectsRapidReuse and nativeTournamentReturnMovesOnlyAfterSectionTraversal. The new positive laboratory case now waits on native entity IO/ticking with its own disposable tickets and isolated batch; its 160-tick deadline and all original assertions remain. Other native annotations, clocks and deadlines are unchanged. Completion requires native exit zero, an untouched XML report with exactly the eleven selected names and no failures/errors/skips, the exact filter/count in native logs, and unchanged source/runtime/launcher hashes. This remains a focused integration result, separate from full native and rendered acceptance.

The runner preserves existing preparation, native-run, world and report data. It does not delete a world, overwrite a previous run, copy dependency JARs, publish, or change repository source.
