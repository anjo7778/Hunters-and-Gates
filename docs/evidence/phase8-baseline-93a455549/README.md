# Verified local Phase 8 baseline

Source: `93a455549c2c7ab4d65bd42c6720aefe61fbfe19`.
Tree: `672c391ba64dd828f13683dbfad4c2414955a23a`.
Base: released main `e0acb790c8fb7a35e0bcaa21a1b3b491ce120b28`.

## Results

The full addon build and main/GameTest/client compilation passed. The unit
report contains 433 passing cases. The two native runs used separate fresh,
disposable worlds: 454/454 cases passed with Society and 291/291 without it,
with zero failures, errors or skips. Both server processes exited 0 after
normal save/shutdown. The common production diagnostic command test ran in
both profiles. The new Hunter continuity test ran in the Society profile.

The native commands used the original Gradle `runGameTestServer` task,
`-PfullPackRuntime=true`, and `-PwithoutSociety=true` only for the absence run.
The local JVM used Java 21.0.13.1, a 2 GiB maximum heap and
`-XX:ActiveProcessorCount=2`. No test filter, deadline extension, altered
assertion, manual native tick or production simulation-budget change was used.

`population-baseline.json` was produced by the strict validator against the
original current-run XML/log before copying. The source declaration matched
the checked-out source. Its latest sample came from world tick 2475, immediately
before the measured tick 2476. This establishes current observation, not full
world acceptance.

`receipt.json` records source/tree identity, counts, original file hashes and
scrubbed-log hashes. The `.xml` files are the original native reports. The
compressed logs use the existing repository scrubber, and the deterministic
unit archive retains every original unit XML with hashes in the receipt.

The preceding source's complete Python suite passed 361 cases. On this final
source the 16 Phase 8 evidence and 13 existing society evidence cases passed,
covering the collector and freshness changes.

## Boundaries

The fixed added cohort is 48 physical Hunters, up to 24 controlled hostiles and
1,024 offscreen profiles over 120 warmup and 1,200 active ticks. The runtime also
contains the ordinary native bootstrap and earlier suite work. The regional
windows retain independent recent process executions and include idle calls;
the upstream daily pass is measured separately.

The continuity fixture is a real in-process compressed SavedData roundtrip and
native discard/rematerialization. It does not prove disk restart, chunk travel,
injured-health persistence or atomic writes across separate save files.
Rendered-client, larger-population, complete-world and release acceptance remain
outside this checkpoint. Later documentation/evidence-only commits preserve the
tested Java, Python and build inputs.
