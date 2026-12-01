# Weapons of Miracles visual pilot

This branch starts from the independently verified Epic Fight trail
candidate, rather than changing the running combined equipment candidate.

The first stage audits the exact locked Weapons of Miracles 2.0.178
and Epic Fight 21.17.3.1 JARs. It records bounded technical inventories
of item skins, item models, armor, particle textures and animation
metadata. Neither mod's JAR, PNGs, animation files nor model geometry
is redistributed.

A generated optional candidate, when eligible records exist, targets at
most twelve conventional existing WoM item_skins files. Prefer the named
Satsujin, Moonless, Antitheus, Ruine, Agony and Torment stems **only if
actually present and eligible**; remaining candidates are sorted by
their discovered IDs. These names are search priorities, not a claimed
registry mapping. A simple skin must use the native Epic Fight swing
particle and generic trail texture, have bounded native joint anchors,
lifetime, interpolation and tint, and have an existing matching item
model address. Unknown fields, custom particle types, custom authored
trail textures and nonconventional models are not overridden.

For an eligible skin the only changed field is texture_path, using one
of three new original neutral ribbon patterns. Native tint, light,
geometry, animation timing, collision and particle lifecycle are
unchanged. If no record meets the contract, the audit emits a report
without an installable candidate. No guessing, default fallback override
or broad global particle replacement.

The archive-level tests are a preflight, not runtime proof. The next
native client gate must resolve actual item registry IDs, verify Epic
Fight's loaded renderer skin and original fields, observe the weapon's
native attack trail vertices and restore the exact resource selection.
WoM custom-model glows and weapon-specific special effects need their
own UV/model/render contracts. No managed lock, release, production
gameplay or other development branch is modified.
