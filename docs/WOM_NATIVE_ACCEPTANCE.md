# Native WoM trail acceptance

This exact candidate adds a second opt-in pack for Satsujin, Moonless and
Antitheus. The generic four-greataxe pilot remains separate. Each pack
targets original native item skins but replaces only the default trail
art path. The signature generator uses exact audited hashes and the
existing native texture dimensions; it does not alter native animation
definitions, custom weapon renderers, afterimages or alternate hand
models. Native tint, light, blade geometry and special effect resources
are preserved.

The dedicated native job checks all seven actual item registry entries,
both packs' fourteen resources, exact native JSON equivalence except
the intended art path, the original renderer class and native parsed
TrailInfo. It selects an actual attack from each equipped weapon's
Epic Fight capability combo list for the netherite greataxe and three
signature weapons. Only animation entries consuming the reviewed
default trail texture qualify; no generic animation or particle is
substituted. The fixture captures actual native moving vertex
submissions, checks idle and natural expiry, restores both hands,
original camera/combat mode, all fourteen resource addresses and
the original renderer skins. The candidate fails if any weapon
lacks a compatible native auto-attack. No runtime success is claimed
until the exact-source job passes. This is still not a human
combat-feel test, a guarantee about animation-specific trail overrides,
or verification of all special moves or shader combinations.

## Gradle 9 preparation correction

Run 46705513068 passed the exact archive audit and signature artwork
checks but failed before launching the native client: the generator
used the removed Project.exec API in a DefaultTask. Separate typed
Exec tasks now own independent output directories and clean them before
regeneration. The native acceptance gates are unchanged. A rerun is
required; the failed build is not a native rendering result.
