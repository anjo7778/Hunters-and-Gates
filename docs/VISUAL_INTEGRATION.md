# Combined visual integration candidate

This branch assembles the independently reviewed optional visual delivery
code (9dbeb677), local HD eye placement (361affb5), and the isolated
Veil lighting implementation (80d27dce). It retains the ordinary native
shader-free renderer and resource-pack fixtures that passed the full
release-preparation run 46657294565.

Included production changes: normalized local eye anchor/size, separate
local preference storage, optional session-only Veil point lights and
quality budgets, schema-3 resource-pack delivery validation, and existing
nine-pack generator/release preparation. The optional Veil backend
refuses a missing Veil or Iris/Sodium/Oculus. No Veil dependency, test
lighting JAR, or shader is added to this integrated build. The managed pack
lock, main gameplay branch and Studio settings are not modified.

The combined native test first proves missing-backend safe refusal,
local anchor save/read/reset and default fallback placement; then runs the
existing strict real-cast, eye-render, resource reload/restoration, UI,
gate and equipment galleries. It uses the original validated palette
geometry, not the still-pending shader-specific gallery corrections or
the new moving beam/Shortcut lighting stress test. Those changes can be
promoted separately after their own passing receipts.

This is a source integration candidate. Compilation, unit tests and the
combined ordinary native client are required before any claim of a
combined passing build. Full HD custom-mesh alignment, actual in-game
provider hooks, physical GPU performance and combined Veil/Iris remain
outside the verified scope. The ordinary push does not publish assets
or enable/install resource packs.
