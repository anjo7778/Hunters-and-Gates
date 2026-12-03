# Native Wukong staff candidate

This project builds the pinned upstream staff implementation for the managed Minecraft 1.21.1 target. It is a separate LGPL component. Compiling or assembling it does not activate Wukong in the Hunters and Gates provider resolver.

## Reproduce

Use Java 21, the repository's Gradle wrapper, Node.js, and the dependencies verified by `tools/fetch_addon_dependencies.py`. Prepare a separate checkout of `genkiproject/WukongCompact` at `8fabccd3e2753907cbb102a8c0d6e84aa150f65c`, then run from the repository root:

```sh
node tools/prepare_wukong_staff_neoforge.mjs /path/to/exact-upstream .wukong-port-work
python tools/fetch_addon_dependencies.py
addon/gradlew -p wukong-port-compile --no-daemon runGameTestServer assemble
```

The output directory passed to the generator must be new. The generator reads the exact Git objects for assets, verifies pinned Java inputs, records source exclusions and retains the original upstream license. Build dependencies are rejected if their sizes or SHA-256 values differ from the managed pack lock.

`build/libs` contains the native candidate JAR and its complete corresponding-source JAR. Both include license/attribution and resource provenance. The candidate has only the native Wukong namespace; it must not be relabeled as original Hunters and Gates code or assigned invented third-party distribution identifiers.

## Native acceptance

`NativeStaffGameTests` runs inside the actual NeoForge dedicated server with Epic Fight 21.17.3.1 and GeckoLib 4.9.5. It verifies the exact ten skill registrations, all 80 original data keys, staff-only item registration, every registered staff animation clip, real native stance/Focus/dodge behavior, and the actual mixin-protected Epic Fight skill-data packet handler. A regression executes five original Thrust updates between stance changes and verifies that remaining fourth-Focus time cannot be restored from an inert stale key.

Five native tests passed on the current candidate. This is not a full combat-equivalence or rendered-client receipt. The separate client test harness exercises real native controls and the held item renderer. The development addon selects this exact version once per paid Osteoforge source and connects native stance initialization, dormant projection, restoration, rollback and cross-form dodge custody; its complete native and rendered acceptance remains a release gate. Run the addon with `-PfullPackRuntime=true` for those tests so the original WoM Agony and Moonless dependencies are present.

## Scope and provenance

The source closure keeps the original three ordinary stances, Great Sage stance, native staff passive, dodge, innate implementations and animation definitions. Independent Wukong spells, clones, transformation entities and armor registrations are excluded. Legacy empty spell slots and inactive data IDs remain compatible save-schema identities. No native spell is granted or bound to a key.

All 284 selected original resources have exact-source provenance. Excluded spell animations and an orphan auxiliary item skin are omitted so their absent registrations do not produce client resource errors. One malformed backward-dodge Root track is repaired by deleting an identical last pose without a timestamp. Every timestamped pose, combat event time and animation duration remains original. The main and guard mixin configurations each own disjoint registrations.

Da Sheng armor is an original prerequisite for the separate Smash transformation derivation. Because that armor is outside this staff-only component, the derivation retains its gate. Original Great Sage stance selection is available independently. Kang Jin's item-specific bonus does not apply to JinGuBang.
