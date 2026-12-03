# Native gate preparation and the periodic biome observer

The exact pinned SLR 1.3.3 bytecode contains two owners that overlap during a
normal datapack entry. `prepareEntrant` sets the native `dungeoning` capability
and the native scheduler queues generation five ticks later. The unchanged
prepared-entrant predicate requires that capability to remain true. Meanwhile,
`IsInDungeonProcedure` recomputes it from the player's current biome every ten
world ticks. A player still waiting in an ordinary Overworld biome can therefore
lose preparation before the original callback runs. That callback then finds no
prepared entrants and clears its generating flag without invoking generation.
This is a concrete timing conflict in the pinned code; the earlier aggregate
entry diagnostics did not record the capability's boolean value.

The compatibility correction observes the actual native scheduler invocation.
It retains an in-memory witness of the exact server, source level, player
object, gate object, binding, native capability object and original generation
token. Only a currently alive, connected, registered original entrant with the
unchanged native preparation tags and pending generation flag qualifies. The
biome observer defers its false assignment while that specific request remains
pending. No code sets `dungeoning`, invents an entry token, skips the native
prepared-entrant predicate or changes native generation, admission or rewards.
Copied flags alone cannot create a witness.

The original five-tick task runs once at its original delay and always retires
its own witness in `finally`. Native token invalidation, removed/changed gate,
cleared pending state, actual instance binding, death, departure, logout, clone
and server stopping invalidate it. A twenty-world-tick bound also denies stale
requests; storage is bounded to 256 entrants globally and 64 per native call.
No chunks are loaded by these checks. Already generated gate reentry uses the
native zero-delay path and receives no witness.

Two mandatory focused native regressions use the existing real Society entry
action and an actual shipped native dungeon. They deliberately start at world
time modulo ten equal to seven, so the real five-tick callback must cross a real
biome poll. One requires unchanged native generation and entry, exact original
gate/instance/participant identity, and cleanup. The other calls the native
public token invalidation and requires that the original callback still refuses
generation. Both require a separate real registered player with copied-looking
flags to be cleared by its actual biome poll. Each fixture connects its real
`ServerPlayer` to the normal server connection loop through the public game
protocol and connection-list APIs. The server consequently invokes the original
`ServerGamePacketListenerImpl.tick` → `ServerPlayer.doTick` → player event path;
placing a mock-transport player in a level alone does not exercise that path.
No player tick or biome observer is called manually, and no clock mutation or
scheduler shortcut is used. These controlled entry fixtures do not replace automatic
SS/National/God acquisition, survival extraction, return and persistence gates.

The read-only entry diagnostic now records the actual native `dungeoning`
boolean and source tick. The pinned callback metadata audit includes both
preparation and the biome observer, without committing donor method bodies.

## Focused native execution and the control

The preserved `phase6-combined-focused-v3.xml` and matching log contain passing
results for both gate regressions. The accepted entry reports an actual
tenth-tick poll, retained original preparation, cleared copied-player state and
successful native generation. The invalidated-token case reports an actual
poll, cleared original and copied state, and no generation. The source phase is
seven in both cases. These are results from the compiled source used for that
run; unrelated cases in that combined diagnostic still had their own failures.

Both gate cases subsequently passed again in the independently completed
`phase6-native-workshop-gates-v4.xml` and matching log: six required native cases,
six passes, process exit zero, with the compiled-source manifest preserved.
This supplies a completed positive run in addition to the original mixed
diagnostic and the narrowly isolated failure-before control.

The preserved `phase6-gate-unfixed-control.xml` and matching log use the same
compiled test and production classes. Only `NativePendingDungeonBiomeMixin`
was omitted from the isolated runtime's mixin JSON; the original queue,
scheduler-observation hook, native timing, fixtures and assertions remained
identical. The accepted-entry test then fails at the assertion that the real
Overworld biome poll must not erase accepted preparation. Its invalidated-token
control still passes. The normal runtime JSON was restored afterwards.

This control isolates the false biome assignment as the observed cause and
shows that retaining it across the genuine pending window corrects the focused
failure. It does not certify automatic SS/National/God acquisition, extraction,
client presentation, saved-world rejoin or the full Phase 6 release gates.
