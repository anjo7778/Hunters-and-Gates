# Canonical normal journey — original startup failure

This records the original failed job, not an acceptance result or a repaired cause.

- Repository: `anjo7778/Hunters-and-Gates`; PR 182.
- Workflow run: `47101146169`; original normal job: `144234939876`.
- PR head: `ebfe3a72c3ae1c6ea1d69ee0f4fc52e6b3f4e51d`.
- Actual CI merge: `159160a3edd2928cfd28da425a2a2082cf5001e0`.
- Source tree: `f610952e87e2af6e55ecf41988c20bccd7c112f1`.
- Artifact: `15716370310`, 5,206 bytes, SHA-256 `329b5b630369d260a9ab6d605295c3dab84272ceb5ae01b71d67da41ec068e25`.

The original job log first reports the fatal exception at 12:01:44 UTC on 2026-12-03 while Minecraft initializes its window. NeoForge 4.0.45 `DisplayWindow.setupMinecraftWindow` waits on early display initialization, which fails at `SimpleBufferBuilder$Format.<clinit>` while securejarhandler 3.0.8 tries to resolve a union filesystem. The innermost reported exception is `java.nio.file.FileSystemNotFoundException` at `UnionFileSystemProvider.getFileSystem:160`. The log had already reported a successfully created llvmpipe OpenGL 4.6 context. The report does not identify the unavailable filesystem URI or the operation that removed or failed to register it.

The original uploaded artifact contains only the original crash report and latest log. There is no `result.json`, no PNG and no flight-observer record. The unchanged strict original journey verifier independently exits 1 with `Missing regular evidence file: result.json`. The CI strict-verifier step was skipped after the native command failed; its bounded diagnostic collection and original upload both succeeded.

`normal-bootstrap-comparison.json` binds the exact original current and previous logs. The current job, the preceding canonical normal job and the separate full-normal flight-observation diagnostic report identical ModLauncher arguments, NeoForge/FML/ModLauncher versions, Java 21.0.13.1, host kernel and llvmpipe/Mesa version. The actual modern workflow and addon build script are byte-identical between the old and new canonical merge trees. The only changed non-evidence paths are the nine reviewed Java/mixin paths. No changed method targets a class in this failure stack. The sole production addition has no static initializer and intercepts native server-level landmark raising. Mixin metadata is discovered during startup; this static comparison does not exclude every indirect timing effect or establish a particular root cause.

The complete decoded original job log is `normal-job-144234939876-original.log`. The ZIP, both extracted originals, API artifact metadata, independent verifier output and source/hash receipt are retained beside this note. `normal-original-receipt.json` records their hashes and the exact verifier command. No journey, flight availability, ferry operation or landmark performance claim follows from this startup failure. No retry, artifact deletion, source mutation or dependency change was performed while collecting it.
