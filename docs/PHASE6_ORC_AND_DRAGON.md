# Orc and dragon pilot checkpoint

Green Slime retains its stable entity ID and verified original renderer. TimedMeleeMonster extracts its existing server-side targeting, navigation and single-impact attack behavior for reuse. Orc Warrior is now a separate native, command-only C-class prototype (48 health, 7 damage, 4 armor, 2.8-block center-distance melee reach). Its 18-tick attack has an 8-tick windup and 16-tick subsequent cooldown. The temporarily registered renderer uses ordinary humanoid geometry and a synchronized preview gesture, not the source Orc rig. No loot, XP, biome or gate spawning is added. Native GameTests are included for both entity types. Test the prototype only after the new build passes: /summon huntersgates:orc_warrior.

The original licensed Orc and Young Dragon glTF files were independently converted from the exact user ZIP. The fixed-point CPU-skinning payloads preserve all 7,344 and 4,562 original triangles, four influences per vertex, 43 and 13 skeleton joints, exact embedded textures and five source animation clips each. The original Orc includes two skinned meshes, including its weapon. The converted canonical binary SHA-256 values, clip lengths, texture hashes and geometry counts are recorded in phase6-large-rig-checkpoint.json. The larger assets are not packaged and do not yet render in Minecraft. Young Dragon remains unregistered until its flight behavior, collision and animation integration are implemented.

Reproduce locally using Python 3.11+ with NumPy 2.3.5 and SciPy 1.17.0:
```sh
python tools/convert_phase6_large_rigs.py "/path/to/Ultimate Monsters-20261201T170555Z-1-001.zip" /path/to/new/staging-directory
```
The original Green Slime converter remains unchanged. Next integrate a reusable rig loader, verify both larger assets through the strict manifest and release pipeline, then exercise rendering and attack alignment. No pack pin or main-branch merge.
