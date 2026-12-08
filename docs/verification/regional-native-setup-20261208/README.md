# Local native setup result — 6d4a2fa

Status: **blocked before addon compilation**. This bundle records local executor setup and failures for source `6d4a2fa41678ac85feaf7cdd06dc1b40c75ba867`, tree `f7f5de1e06033abcad59fd8eadafcfe1aa8c8fa7`. The detached checkout remained clean. Later commits are not covered.

## Verified setup

- Official Temurin JDK 21.0.13.1+2 was downloaded and verified against the official release asset SHA-256. The complete compiler and Java 21 ct.sym are present.
- Gradle 9.2.1 bytes match the SHA-256 committed in the original wrapper properties. Original wrapper download attempts failed with a networking error. The same verified distribution was unpacked outside the repository and invoked directly, with the normal environment proxy and system trust store. TLS verification remained enabled.
- The unchanged managed-dependency fetcher verified all 25 locked artifacts, totaling 305,707,489 bytes. The unchanged isolated food-fixture preparer independently verified its nine artifacts.
- Original `python -m unittest discover -s tests -p 'test_food*.py' -v` passed 50 tests. Those are evidence/tooling tests, not Minecraft or Java-domain tests.

## Original compile attempt and bounded diagnostics

The original task set was `:compileJava :compileTestJava :compileGameTestJava :test --tests 'com.huntersandgates.food.*'`, with fullPackRuntime, foodRuntime, foodTestsOnly, and builtin currency enabled. Every attempt retained a 1,200-second deadline, two Gradle workers, and two reported processors. Exact commands, environment options, source, and results are in each attempt manifest.

1. With the original NeoForm Vineflower 4 GiB heap, `createMinecraftArtifacts` failed after 183.772 seconds. The child exited nonzero, produced an empty output JAR, and did not report a Java exception. The precise cause remains unknown; this bundle does not label it as confirmed OOM.
2. A diagnostic 1,536 MiB cap was applied through the local `_JAVA_OPTIONS` environment to all JVMs. Vineflower emitted actual `OutOfMemoryError: Java heap space` entries. The attempt was interrupted after observing that failure (session exit 130; last resource sample at 136.415 seconds).
3. A diagnostic 2,048 MiB cap used the same tasks and deadline. NeoForm explicitly rejected Vineflower's heap exhaustion after 135.684 seconds. Its original error is in the Gradle log.

The diagnostic heap caps also superseded the command-line Gradle heap limit; they are recorded openly in the manifests. No source, build definition, test expectation, dependency pin, or timeout was edited. Full original Vineflower logs are retained as lossless gzip files. `summary.json` includes sampled resource bounds and original uncompressed hashes.

## Result limits

None of these attempts reached addon Java compilation, Gradle food unit tests, or native GameTests. The current source gate discovers 47 food native cases; **zero native cases were executed locally**. These setup failures establish no production-code failure and no native acceptance pass. The original hosted workflow on the final exact source remains the appropriate next gate.
