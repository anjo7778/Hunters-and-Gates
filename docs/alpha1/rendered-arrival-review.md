# Rendered arrival evidence correction

The local source `35fe6da9ae51bfe92ca1c3fee2e1bd4c6ed9b007` run
`24c7b84e-7abf-445f-86fd-a17a7ca7a959` completed all 12 declared frames and
16 native attestations, stopped cleanly and passed its original strict reader.
Its production Waystones correction completed both actual native trips,
including the previously failing cold destination after same-world reopen.
These results remain evidence for that source and that component scope.

Review of the original PNGs then identified an inadequate visual witness:
`10-waystone-arrival.png` shows the HUD over an empty sky view. Its 74,662
original bytes have SHA-256
`ec4ca12dc1980f4e819dff89c150f668c9f23aee59dc4cbef5a90477211735a2`.
The original `12-reopened.png` shows the destination pavement and building edge,
but not an intentionally framed Waystone. Its SHA-256 is
`6c8425e5b074050aaf91b02235a29fd871acd5ffe449b202bf59553ed316ec42`.
No original image, result or reader receipt was edited.

The existing native position, safe floor, unchanged XP, retained block pair and
identity checks establish actual arrival. They do not establish what the
camera can see. Counting colors over the whole framebuffer also admits a
detailed HUD over a visually empty world. Consequently, the old mechanical
pass does not close visual destination acceptance.

## Narrow fixture correction

After each original native arrival and its existing synchronization checks,
the fixture now waits for both actual client Waystone blocks, the destination
and floor sections' native compiled-mesh predicates, and at least one rendered
world section. It points only the camera toward the real upper Waystone block.
It does not move the player, request chunks, alter the teleport target, change
inventory, grant resources, manipulate mesh completion or change any gameplay
authority. The existing 24 rendered-frame wait and step deadline remain.

The native framebuffer check and independent PNG reader both require more than
32 distinct sampled world colors in the same central/right region outside the
main HUD and hotbar: x=480..1119, y=187..559, sampled every 11 pixels. This
rejects the observed empty-sky arrival even though its HUD supplied enough
colors to pass the old whole-image check. It is a bounded detail check, not a
claim of human visual or performance acceptance.

The reader additionally requires the two camera-view checkpoints in their
original event order. A synthetic negative control for each arrival image
retains varied HUD colors over a uniform world and must fail independent
verification. Both original native trips, all 12 distinct original captures,
all 16 attestations and clean shutdown remain mandatory.

The 39 rendered-reader tests and direct mapped Java 21 compilation passed
during preparation. The original source-35 empty-sky frame is rejected by the
new world-detail check. A new exact-source rendered execution and inspection
are still required; this correction does not itself qualify a new candidate.

