# Exact MTS 24.0.0 API evidence

The public signatures were inspected from the actual published NeoForge 1.21.1 engine JAR. Its SHA-256 is `1d2f7512604636265703b29fdf13d7f8ef2323694b6435f4392973da6e78d251`, size 6,131,756 bytes. These bytes match both saved core and all server-smoke pin receipts.

`public-api.json` contains 65 selected public class signatures from `javap -public -s`; it contains no class files, executable code, models, textures, or audio. This establishes the exact compile API and is not driving or gameplay evidence. The native tests in `NativeMts*GameTests` exercise runtime behavior separately.

Source: <https://www.curseforge.com/minecraft/mc-mods/minecraft-transport-simulator/files/7926606>

The native vehicle is separate from its Minecraft `BuilderEntityExisting` and linked seat entities. Construction can register native fuel tanks before publication. Those lifecycle details require the explicit staging, rollback, seat, and native-UUID handling in `MtsRoadBackend`; a cast to an Automobility entity cannot preserve them.
