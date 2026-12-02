# Optional environment resource packs

Independent generator and unit-test slice from visual development commit `be6e10df2c84f059b1be58d61ba8a9de7974bc84` (PR #6). Minecraft 1.21.1, resource pack format 34. Original procedural textures; no changes to addon, city placement, combat, dependencies, pack pins, or player options.

From the repository root:

```sh
python visuals/generate_city_packs.py --output dist/
python visuals/generate_dungeon_pack.py --output dist/
```

Outputs include HG-City-Architecture.zip, HG-City-Roads.zip, HG-Dungeon-Environments.zip, galleries and manifests. Optional manual installation only: put selected ZIPs in the instance resourcepacks directory and enable them in Minecraft. Vanilla texture/model overrides affect matching blocks everywhere, not just cities or dungeons. Disabling the ZIP restores the lower-priority appearance. Other resource packs can override the same paths.

The standalone workflow checks scope, generated PNGs, unit tests and repeatable ZIP bytes. Fresh in-game render, native resource reload, provider and shader acceptance are not established by these checks. The broader appearance/runtime integration, bundled resource assets, native test harness and documentation remain owned by PR #6. Consolidate the standalone workflow with the full visuals workflow after that integration is accepted.
