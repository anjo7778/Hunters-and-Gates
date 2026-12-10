# Rendered food input ordering correction

## Original failure

Source `04327a8aaf5b24a0e7ecc5f479a30adf6e754e7d`, workflow
[48640790250](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/48640790250),
rendered run `d2aea2d4-0749-4ff5-ba7e-0beda38ad243` retained ten of twelve
required frames and twelve of sixteen native attestations. The actual purchased
bread was consumed: its retained native observation records quantity zero,
hunger rising from the declared fixture input of 8 to 13, and saturation 6.
The following `saved 11-food-recovery` step nevertheless exceeded its original
180-second deadline. Same-world reopen had not begun.

The original diagnostic identifies `WaystoneSelectionScreen` as the open
screen. Its PNG shows that native destination menu over the nearby stone.
The preceding `10-waystone-arrival.png` visibly shows the actual Waystone and
forecourt; its SHA-256 is
`3dc58829615013eac4b6fb86e0076d717edf24a5ff9bada89cd59c11165d536a`.
The arrival camera correction therefore exposed a later input-order defect.
Neither an extra menu nor a diagnostic frame can satisfy the required world
capture. The original rendered artifact is `16454234539`, 4,045,370 bytes,
SHA-256 `6144272fe8b24b2f43f625a637d50c6a5db1b57fe6a09bc2a58de0a8ee7a6d11`.
The failed result and its original images remain unchanged.

## Pinned native order

The mapped Minecraft 1.21.1 / NeoForge 21.1.259 `Minecraft.java` source places
these calls in this order inside `Minecraft.tick()`:

| Native operation | Original mapped source line |
| --- | ---: |
| `ClientHooks.fireClientTickPre()` | 1787 |
| `handleKeybinds()` | 1837 |
| `ClientHooks.fireClientTickPost()` | 1915 |

At line 2031, `handleKeybinds()` calls `startUseItem()` when the use key remains
down, its native retry delay has expired, and the player is no longer using an
item. The previous fixture released its held input after the bread disappeared
in `ClientTickEvent.Post`. That release follows the native input pass, allowing
the newly framed reachable stone to receive another interaction after eating.
The retained mapped-source excerpt includes both the tick ordering and that
held-use condition; no modified Minecraft implementation was used as evidence.
The complete original mapped source entry has SHA-256
`10bb994d90796f512da38ace6b1cc0255fbadbd0677c4af3f9d54f76dacf7fae`.

## Narrow correction

The same empty-hand check now runs in the fixture's existing
`ClientTickEvent.Pre` listener. It releases only the active automated fixture's
food input, after the purchased bread has disappeared and before Minecraft's
next held-use retry. This food-release guard requires the automated fixture to
remain active; it does not run after finish or timeout. The existing explicit
release step remains.

The fixture still holds the real native use control, consumes the purchased
item through its original owner, and requires the server's item/hunger result.
It preserves the actual arrival position, camera and compiled-mesh checks,
independent arrival-pixel checks, all twelve frames, all sixteen attestations,
and the original step/total deadlines. It never dismisses an unexpected menu
to obtain a screenshot or exempts a capture. Production gameplay is unchanged.

This corrects the fixture input-phase defect inherited by source `6b32f967`.
The changed fixture compiled under actual Java 21 against 176 retained mapped
classpath entries. A fresh exact-source rendered run is still required to
prove food recovery and both native save/reopen arrivals.
It does not establish natural survival, physical human input, Windows
performance or release acceptance.
