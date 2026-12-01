# V13 follow-up — local HD eye placement

The current player-eye implementation uses the same ordinary 8-pixel head
geometry for both vanilla and Epic Fight. The local placement control
allows precise normalized positioning for a skin of any resolution that
retains that geometry. No texture pixels, gameplay settings, server
palette or remote player placement are modified.

- /huntereye: show local placement.
- /huntereye set 0.75 0.5625 1: restore the original eye anchor and size.
- /huntereye set 0.25 0.56 0.8: move the effect to the other side and make it smaller.
- /huntereye reset: reset the local preference.

Coordinates are fractions across the front of the head in model-local
space; x=0 is the negative-X edge and y=0 is the top. The size is a
multiplier. Valid positions are 0.1 through 0.9 on each axis, size 0.35
through 1.6. Depth is unchanged, allowing helmets/hair to occlude the
effect. Preferences live in a separate local configuration file. The
shared player-eye code is reused by both native renderer adapters.
Existing default-render observer remains intact.

This is adjustable placement, not automatic detection of the eyes from an
arbitrary PNG, not a skin loader, and not verification of a custom HD head
mesh. The actual HD skin renderer and front-facing framebuffer alignment
still require separate client tests. The candidate branch has no
production activation.
