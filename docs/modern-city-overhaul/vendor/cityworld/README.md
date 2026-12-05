# Isolated CityWorld terrain fork

This directory's patch and resulting modified CityWorld source are **GPL-3.0-only**, separately from the first-party addon. The complete original license is included. Original authors are DaddyChurchill and Sablednah; HG terrain interoperability changes are identified by the patch SHA-256 in `source.json` and the built JAR manifest.

Upstream: https://github.com/Sablednah/CityWorld-ReForged at `96353dc12247ed15cefcc4385f59e9b03e29149c` (Minecraft 1.21.1, CityWorld 7.3.1). The patch preserves original source notices and resources, adds the explicit `cityworld:hg_terrain` codec, delegates terrain to the actual optional Tellus 0.8.4 generator and handles its native new-world geographic spawn. It does not copy the first-party transport, population, economy or ownership systems into CityWorld. Tellus is a separate original LGPL dependency, never bundled into this JAR.

Reproduce using a local checkout containing the exact upstream revision and the original hash-verified Tellus JAR:

```text
python tools/build_cityworld_terrain.py --checkout work/vendor-research/cityworld --output work/vendor-build/cityworld-replayed-1 --tellus addon/.runtime-libs/Tellus-neoforge-1.21.1-0.8.4.jar --build
```

Run from the repository root with Java 21. Build output, temporary archives, logs and the source manifest remain under `work/vendor-build`; an existing destination is refused. The tool archives the exact original build inputs (all `src`, Gradle files/wrapper, license and README), excluding the unrelated upstream `tools` symlink, and validates paths before extraction, applies the full patch, verifies every changed file, builds with the existing Gradle wrapper and records the exact original/patch/JAR identities. Configure Gradle/home/temp caches on E: for the current Windows development environment.

This is an experimental source component, not a published pack update or in-game acceptance. The ordinary unmodified CityWorld dependency remains the default. Any eventual binary redistribution must include or accompany the exact corresponding source (this original revision plus complete patch, or its reconstructed source tree), these notices and build instructions. No alternate art has been imported separately.
