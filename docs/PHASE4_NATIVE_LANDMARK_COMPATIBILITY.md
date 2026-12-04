# Phase 4 native landmark compatibility

The local paid-air component at source 4bf3976 reached actual ticket payment, then
its boarding timeout captured the server waiting in native Farwatch placement
(`Landmarks.buildFarwatch` -> `Level.setBlock` -> `ServerChunkCache.getChunk`).
This is separate from the earlier opposing-aircraft coordination defect.

Pinned SLR Dungeons 0.34.1-beta (SHA-256
`e11c44be97e7461913a83a6223432a6bf7377db1b33e27e466540ad3fe21b197`)
holds a radius-two native ticket, checks only the inner three-by-three chunks,
and releases that ticket before invoking its original builder. After 600 ticks
it can also build despite an unsuccessful readiness check.

For an enabled modern world only, the compatibility mixin checks the complete
already-held region without loading chunks, retains the original pending job
until ready, and releases the same native ticket in a finally block after the
original finish operation. It owns no geometry, queue, timer, ticket, saved
landmark record or player progression. Ordinary worlds retain native behavior.
The mixin group is conditional on the actual Dungeons mod.

The directed native regression observed original Farwatch construction exactly
once, 505 real placed blocks, full held chunks and the native ticket present
during construction, followed by native ticket release and native saved-state
completion. It passes with Society present and absent. Disabling only this new
compatibility mixin makes the identical case fail its construction/ticket
assertion. The first fixture attempt omitted the real modern-generation
quarantine initializer and failed; that receipt remains separate.

These are component receipts, not complete Phase 4, flight, dedicated-pack or
release acceptance. The paid client flight, full journey and final combined
source gates remain required.
