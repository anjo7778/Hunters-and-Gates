# Large rig runtime integration

The native Orc preview renderer now tries the original skinned source rig from an optional development resource pack. The core addon remains usable if that pack is absent or malformed: it keeps native preview geometry and logs a rejected asset once per resource reload. Only the reviewed geometry specifications are used by the production renderer. Canonical decompressed mesh/animation bytes and embedded atlas bytes must match the audited SHA-256 hashes; lengths, topology, weight sums, indices and clip lengths are checked. The loader is bounded and has no network access. Visual interpolation never controls attack damage.

The larger source bytes are not committed to the addon in this checkpoint. Generate the development pack locally from the original licensed ZIP:

```sh
python tools/package_phase6_monster_rig_pack.py "/path/to/Ultimate Monsters-20261201T170555Z-1-001.zip" /path/to/new-pack.zip
```

Place the generated ZIP in the test instance's resourcepacks directory and enable it only with the corresponding development build. The pack retains the complete original CC0 notice. Ordinary release/manifest checks stay unchanged; final bundling needs a reviewed asset import and rendered evidence. Young Dragon's loader spec is available but entity/flight registration is a separate step. No natural spawning, gate rewards, release or pack pin change.

Tests exercise a five-joint synthetic mesh with four influences per vertex, interpolated/clamped/looped sampling and tamper rejection. Real large monster visuals, orientation, animation alignment and rendering performance remain unverified in Minecraft.
