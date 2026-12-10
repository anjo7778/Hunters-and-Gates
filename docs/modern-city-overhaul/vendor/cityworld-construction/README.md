# Native construction interoperability candidate

This complete native patch and modified CityWorld source are GPL-3.0-only, separate from HG first-party code. Original authors: DaddyChurchill and Sablednah. LICENSE and source.json identify the exact original revision, full patch and every changed source hash. It includes the separately accepted terrain/country geometry changes plus an explicit external_construction codec flag and one frozen immutable host geometry mask. The native code has no HG transport, economy, population, property, service or completion owner. Existing HG saved plans remain authoritative.

Reproduce with Java21 and the locked original Tellus dependency:

```text
python -B tools/build_cityworld_terrain.py --profile construction --checkout work/vendor-research/cityworld --output work/vendor-build/cityworld-construction-replay-N --tellus addon/.runtime-libs/Tellus-neoforge-1.21.1-0.8.4.jar --build
```

Choose a fresh output. Keep Windows caches/temp/builds on E:. Existing native terrain and civilization v1 recipes remain intact. Native compilation alone does not certify integration, physical construction, native transport, quality or performance. Full original-plus-patch corresponding source and notices must accompany any later binary distribution.

The construction source also exposes two read-only FinishedBuildingLot roof-overhang queries. They describe its original OUTSET_BOX inset/trim geometry without changing generation, palettes, dice or writes. HG uses those exact native inputs to validate the complete envelope before dispatch. This remains the unreleased construction-v2 recipe; the exact full patch/source hashes, rather than the profile name alone, identify this candidate.
