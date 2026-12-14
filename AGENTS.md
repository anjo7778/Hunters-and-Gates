# Hunters & Gates — Codex working instructions

Read docs/MASTER_RELEASE_ROADMAP_20261212.md, docs/ROADMAP.md and docs/ALPHA3_NATIONAL_WORLDGEN_20261214.md before choosing scope. The master roadmap and its current linked owner-approved sequencing take precedence over older plans. Keep the post-1.0 expansion lock intact.

Codex owns implementation, integration and appropriate test selection; ChatGPT primarily owns design discussion and roadmap updates. Reuse verified existing code and tests. Maintain isolated worktrees, exact source identities and original failure evidence. Qualify releases sequentially. No merge, release publication, pack activation or incompatible save migration without separate approval.

Alpha 3.1 starts with one country and five planned city sites. Correct and optimize Tellus/CityWorld before expanding national content; profile both lengthy pre-spawn intervals first. Alpha 3.2 scales country count only after measured national acceptance. Do not weaken tests or count planned sites as constructed cities.

Use public Hunters-and-Gates hosted Linux CI and the separate private Hunters-and-Gates-Testing Windows runner concurrently for independent tests on reviewed immutable source. The private runner is the only gateway to the owner PC; no untrusted public PR execution, elevation, arbitrary machine changes or overlapping heavy Windows jobs. Preserve B: storage and bounded evidence uploads. Select relevant tests automatically, but recognize that the general dispatcher and rendered Windows qualification are not yet implemented. Use existing tasks, exact reports and native verification; never infer a pass from Gradle exit alone.
