# Hunters & Gates development policy

## CI and release evidence

Owner decision, 2026-12-15. Apply this policy to Alpha 3, later Alphas, Beta, releases and any separately authorized expansions. This supersedes the pause on private Windows CI. It grants no permission to start an expansion.

- Run fast unit checks, static analysis, documentation checks and lightweight compilation on GitHub-hosted runners. Never register a personal runner in the public repository. Never send PR or fork code, arbitrary refs, artifacts or issue comments to a personal machine for execution.
- Route native gameplay, rendered client and screenshot checks, compatibility, integration, generation, performance, memory, long regressions and Windows tests through the private Hunters-and-Gates-Testing repository. Keep its workflow code owner-controlled. Require explicit owner review of the complete public source revision and exact SHA before a run. No agent may approve its own changes.
- Qualify hardware and the interactive desktop first. Use the B: development drive, a dedicated test environment and the shared one-job lock. Never run competing local Minecraft tests. Preserve personal profiles, worlds, credentials, third-party assets and prior evidence. Stop only processes belonging to the current job.
- Keep workers on isolated offline work. The lead coordinates one private integration run at a time. Use its structured report first. Keep failures, screenshots and diagnostics private. A skipped, missing, stale or partial result cannot count as a pass.
- Preserve every applicable acceptance test. Require full source-matched integration, performance, save recovery and gameplay evidence before release approval. No automatic merge, publication, pack activation or Test Studio activation.

See [the hybrid CI guide](docs/HYBRID_CI.md) for operating instructions and the approval boundary.
