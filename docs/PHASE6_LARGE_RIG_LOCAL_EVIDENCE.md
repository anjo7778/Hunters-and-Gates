# Local original rig verification

The exact production LargeMonsterRig.java Git blob f843558c3b1eca360dd532a3064734291f2dfb92 was copied into a disposable workspace, independently hashed with git hash-object and compiled using OpenJDK 21.0.12. The test loaded the actual two source-derived mesh/atlas pairs from a resource pack with SHA-256 80b2e1429518cfe4d6d9e48931bf494242e22a026bd565b8395bb4cfc0a0ca1a. Both canonical mesh and texture hashes matched their committed specifications. All five clips for each mob were sampled at half-tick intervals, each sample verified finite vertex positions and unit-length normals, and each clip demonstrated actual vertex motion. Altered atlas bytes were rejected for each rig.

| Model | Pose samples | Maximum attack-clip vertex displacement in source coordinates |
| --- | ---: | ---: |
| Orc Warrior | 177 | 3.096 |
| Young Dragon | 183 | 1.805 |
| Total | 360 | |

Reproduce the equivalent standalone check using JDK 21+ and the generated development resource pack, without a Minecraft installation:

```sh
javac -d /path/to/disposable/classes addon/src/main/java/com/huntersandgates/bestiary/LargeMonsterRig.java tools/Phase6RigCheck.java
java -cp /path/to/disposable/classes Phase6RigCheck /path/to/development-pack.zip
```

This establishes actual local decoder and skeletal-sampling behavior only. It does not establish Minecraft renderer output, visual quality, synchronization, flight/navigation or native combat. The new addon commits remain subject to Java/NeoForge compilation, native GameTests, rendered client tests and release packaging. The external development pack is not installed or promoted, and the earlier rune armor and advanced metal checkpoints have not yet reported their own CI runs.
