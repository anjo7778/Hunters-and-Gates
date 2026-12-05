# Isolated native fixture registration

The production optional Society mixin list is in the main source handoff. The
following test-mod registration is separate and must be composed with the root's
current shared build/metadata changes rather than replacing those files.

Append to `addon/src/gameTest/resources/META-INF/neoforge.mods.toml`:

```toml
[[mixins]]
config="huntersgates.game_test.sparring.mixins.json"
requiredMods=["hunter_society"]
```

Inside the existing `sourceSets.gameTest` / `if (withoutSociety)` exclusion block
in `addon/build.gradle`, add:

```groovy
java.exclude '**/NativeSparring*ObservationMixin.java'
```

The existing `**/NativeSociety*GameTests.java` exclusion already removes the
holder when the original Society provider is absent. The four observation
mixins belong only to the development test mod, never the shipped addon.

Focused model suites: `NativeSparringReceiptTest`, `NativeSparringLearningTest`.
Native holder: `NativeSocietySparringGameTests` (three distinct serialized
batches). No compile or gameplay success is implied by this registration note.
