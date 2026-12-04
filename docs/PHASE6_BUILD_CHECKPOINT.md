# Phase 6 build checkpoint

For staging commit 2fc0be7e02964a596e4e5ee49b6e88f177073a3a, PR workflow 46706293244 build-and-test job 142853447836 passed Java 21 compilation, unit tests, asset integrity checks and all 223 required GameTests. Workflow 46706293259 passed pack definition and regression checks. Packaging failed with "Production JAR contains an unexpected bundled file." The new Phase 6 license notices and two explicit Minecraft block-tag paths were not in the production archive allowlist. The subsequent patch lists only the required filenames and adds negative tests for other external namespace files. No broader external data or arbitrary licenses are permitted. Source-to-JAR asset/notice checks remain required.

This is historical evidence, not proof that the newer sword/dagger geometry and packaging patch pass. The newer source must independently pass the existing CI gates, including rendered-client verification. No release, pack pin or main-branch merge.
