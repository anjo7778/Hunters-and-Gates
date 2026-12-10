# Native country-aligned CityWorld fork

This complete patch and modified upstream code are GPL-3.0-only. Original authors: DaddyChurchill and Sablednah. The adjacent LICENSE and source manifest identify the exact upstream revision and every modified file. It contains the previously reviewed Tellus terrain changes plus an explicitly separate `cityworld:hg_civilization` codec. Existing terrain and Dev 005 remain unchanged.

The civilization codec requires a frozen external city policy before native planning, refuses random native fallback, validates finite indexed sites and stops on native planning failure. HG retains its country, placement, transport, economy, property and population owners. External site geometry is installed before any chunks or native platmaps, including restoration from the existing HG saved owner on server reopen; it is never a cache reset or a replacement save owner. Native highways must be disabled for this policy. Tellus remains a separately supplied original LGPL dependency.

Reproduce with Java 21, all caches and temporary directories configured on E: on the Windows development host:

```text
python -B tools/build_cityworld_terrain.py --profile civilization --checkout work/vendor-research/cityworld --output work/vendor-build/cityworld-civilization-replay-1 --tellus addon/.runtime-libs/Tellus-neoforge-1.21.1-0.8.4.jar --build
```

The destination must not exist. The replay verifies the complete patch and changed-file hashes against exact original source, builds separately and records the resulting artifact. A successful build is not native gameplay or architecture acceptance. Any binary supplied later must accompany its complete corresponding source/patch, these notices and the original license.
