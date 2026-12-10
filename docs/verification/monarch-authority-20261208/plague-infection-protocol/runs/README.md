# Intermediate Monarch infection evidence staging

This folder preserves completed local compilation, selected JVM tests and runtime preparation. It is not a CI receipt or native gameplay acceptance.

- `compile-unit-current/` retains the original failed launch and log. The incomplete system Java runtime rejected release 21 during NeoForm recompilation, before addon compilation. Its earlier source identity is preserved.
- `compile-unit-complete-jdk/` retains the original successful launch/log and all 19 original JUnit XML files: 101 tests, no failures, errors or skips.
- `runtime-preparation/` retains the runtime inventory and complete JDK source, verification and environmental failure reproduction. The initial runtime inventory still describes its original system-Java bootstrap; the complete-JDK verification records the subsequent compiler replacement.
- `source-tree-equivalence.json` verifies that the successful local compile commit and current native candidate have exactly the same full Git tree.

Logs use deterministic gzip; decompression reproduces their original bytes. Launch JSON and JUnit XML are unchanged. `staging-index.json` records original and stored hashes. The running native stage has not been read or copied into this staging snapshot.
