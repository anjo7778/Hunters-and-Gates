# Pinned native Tanker roll audit

This is a read-only binary inspection of the exact Hunter Society dependency used by Phase 6 candidate `d9f63ea8931cc8e4d7614caf3db3be11f8bd1c36`. It identifies the two recorded Linux false returns as ordinary native pseudorandom threshold misses. It does not change the failed test result, qualify a retry, or establish release acceptance.

## Source and original execution

The sole diagnostic addition was `.github/workflows/phase6-native-roll-audit.yml`, blob `c96b92e24f3b7df76115d62e9be8515b2d2eeab2`, on diagnostic commit `f3185bd463b132e08b2cef97564291776ffb3287`, tree `67498abf410cc4778543c33e62b33186c74ea3ff`, with sole parent d9. All 5,535 inherited files were unchanged. The workflow checks this exact source relation itself.

[Audit run 47231629593](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47231629593), job `144699933203`, completed successfully. It verified `SLHS-1.0.11.jar` at exactly 2,664,252 bytes and SHA256 `f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd`, downloaded from the URL in the exact candidate lock. It used hosted JDK 21 javap to inspect classes; it did not invoke donor code, launch Minecraft, run Gradle, change RNG state, or run a local JVM.

The original audit artifact is `15788830384`, 153,604 bytes, with GitHub-reported SHA256 `a24c4b52d19722f813c324f680ae47b2f9fcf7548b4ae567dc3ceb34cf81a6ba`. Archive bytes were not independently extracted locally. Instead, every complete original class and disassembly log record was recovered from the single terminal job-log fetch and independently checked against its Git blob identity. All six class/disassembly pairs match; their total payload is 829,078 bytes. Their original hosted SHA256 values are retained in the report payload.

## What the pinned implementation establishes

The complete `rollHit` method has one return and no geometry, collision or admission early-return branch. It seeds a new `java.util.Random` using the native game time multiplied by 31, the hunter UUID's least significant bits, the target UUID's most significant bits, and the sign-extended skill-name hash. It returns whether one `nextDouble()` value is less than or equal to the supplied accuracy.

The original Linux preflight recorded two calls for `Tank Leap`, both at finite accuracy `0.8875`, both returning false, at native ticks 8346 and 8576 with distance 2.0. Each false result therefore means the native draw exceeded 0.8875. The original UUID seed inputs and exact draws were not recorded; these are deterministic pseudorandom draws, and this audit does not establish their independence or calculate a two-miss probability.

The native caller counts completed skill executions, including utility actions and attempted attacks that miss. `resolveHit` applies damage only when the roll is true, then returns executed=true for either result. `tickEntity` subsequently applies the normal skill counter, fatigue, per-skill cooldown and global delay. Thus the failed report's `skills=11` does not mean eleven hit rolls.

The authored Tanker pool contains two attack skills, Shield Bash and Tank Leap, and four utility skills: Taunt, Reinforcement, Willpower and Protection Mark. Native selection checks cooldown and fatigue, evaluates utility using the current combat context, and includes seeded decision noise. Tank Leap has an authored base cooldown of 340 ticks before native rank/level/state scaling, and decisions have a minimum ten-tick interval. The original final skill was Taunt. The full original decision history was not recorded, so this audit does not invent the nine other execution choices or a complete explanation of every skipped opportunity.

## Evidence and limits

The `*.class` files are exact original bytes from the verified pinned JAR. The `*.javap.txt` files are exact complete hosted disassembly bytes. `rollHit-original-method.javap.txt` is an exact method selection from the complete manager output. `original-decoded-job.log` preserves the entire decoded original job log, including its leading BOM. `original-audit-report-log-payload.json` preserves the exact JSON payload selected from the original report log line; it is not claimed to reproduce the separate artifact's indented `audit.json` bytes. `findings.json` is the derived method-attributed interpretation and records the original failure and source limits.

The unchanged Linux first attempt remains failed at its 700-native-tick damage gate. Its decoded original log is immutable blob `158d03f52c8b2a4d3745e98a856d45270dd8d6e8`; the bounded original line selection is `e85bede2d68d2d314dab56db4ab590165eed05ca`. Source comparison with the prior 0ca fixture and main is preserved in `60ee43108b77a1c3c096972c2cb1aae16ccadd79`.

No production or fixture repair is supported by these two native false results. This audit changes no accuracy, rank, weapon custody, resources, movement, native clock, cooldown, deadline or acceptance assertion. Any authorized unchanged complete-job retry is a separate run whose outcome must be assessed independently, with the original failed evidence retained.
