# Windows staff source-closure correction

The original [Windows preflight job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47210930402/job/144627804884) checked out exact source `0ca29a8f901945f7ba469fc7372ccdae5398b4ac`, tree `2c8e1003b5e841fc1f5bc4dff749a7c0280d696a`. Its first build failed in `:wukongProvider:compileJava`: the generator retained 97 Java sources and compilation reported 129 errors. The later missing-evidence failures are downstream.

The native Windows `relative()` result used backslashes, while the unchanged approved exclusion expressions use repository slashes. The correction canonicalizes the path before closure matching and before recording changed-source receipt paths. The twelve exclusion expressions, all Java migration bodies, the 61-source runtime closure, upstream commit, resource and license pins remain unchanged. Only the exact corresponding-source digest for the edited first-party migration script is updated.

The five new controls execute the actual matcher with Node POSIX and Windows path semantics against the original accepted 61-retained/36-excluded inventory. They also preserve the original 30 changed paths, protect nearby names, reject unreviewed retained source files through the actual provider validator, and verify the rebuild-script digest. Together with existing preparation/provider/bundle tests, all 36 focused cases passed. Independently removing only normalization reproduces 97 retained/zero excluded on Windows while POSIX remains 61/36. This is a meaningful path-policy regression; corrected actual Windows and complete-source acceptance are still required.

## Retained evidence

- `original-job.log.txt.gz` is a lossless gzip of the original 311,286-byte hosted log. Its exact raw and compressed hashes are in `receipt.json`. The original masked authorization field remains masked.
- `focused-tests.log.txt` is the original focused 36-case output.
- `source-review.json` records the exact four-file correction and preserved trust anchors.
- `negative-control.json` records the actual matcher without normalization.
- `independent-review.json` binds the original Linux artifact, all excluded source hashes and changed paths, and independent 5/5 focused checks.

The original failure is not relabeled as a pass. No local Minecraft, Gradle, or JVM launch was used for this correction.
