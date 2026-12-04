# Destruction journal observations

The existing `DestructionSavedData` and `DestructionLedger` retain all authority
over block damage, conflicts, funding and restoration. The integration emits an
immutable current journal entry, its revision and the existing native service
cycle through `WorldIntegrationEvents`. The consumer re-reads that exact entry
and revision before observing transport or history. A stale, fabricated or
future-cycle payload cannot settle damage or create a successful repair.

## Independent transport restrictions

Each journal entry has a deterministic source derived from its saved entry ID,
incident, dimension and block position. Its existing 256-block route cell is
stored in `TransportState` under `destruction/<source>/cell/...`, independently
of `incident/<source>/...` and manual restrictions. The existing transport codec
persists these strings; no new save schema or restriction ledger is introduced.
Clearing a combat incident cannot clear a destruction source, including when a
caller supplies the same UUID in the other namespace. Repairing one entry cannot
clear another entry, another incident, or a manual restriction.

For legacy streets, the observer checks the published saved construction plan,
completed chunk receipt, exact planned surface position and original palette.
For native streets, it requires the exact admitted provider, its known road lot
and original material policy. A known pavement material with unavailable
provenance receives a conservative restriction; this is not a new route or
construction admission. Loaded-only physical checks remain separate. Unknown,
unloaded, conflicted, changed or unsupported surfaces never release an existing
restriction and never cause a chunk request or reconstruction write.

Release requires a restored journal row, the original deterministic one-block
native payment receipt and spending in its existing repair job, plus the exact
original loaded pavement and current clearance. A credit, exhausted cursor,
threat resolution or elapsed time does not suffice. An abandoned `STAGED` write
can release its own restriction only while the original road is physically
clear, before the same authoritative journal cancels that uncommitted entry.

When a particular restored Society transport ledger is first exposed, road
admission is held while the existing bounded journal (at most 8,192 entries) is
synchronously reconciled. This prevents an offscreen trip from advancing before
saved damage is projected. Routine observations use at most 32 ordered journal
rows per existing destruction tick. The cursor is transient within the existing
destruction session. An unreadable journal or exhausted closure capacity keeps
road admission unavailable. There is no new scheduler, clock or persistence
owner. Journal retirement never silently removes an unresolved transport
restriction.

## History and evidence boundaries

The existing chronicle receives `CITY_REPAIR_NEEDED` only for current, confirmed
journal damage observed as the recorded loaded air state. It receives the
existing one-block paid repair observations only after the original state is
physically observed and the journal's exact native payment is present. Each
entry has a distinct source, so the history describes that recorded block rather
than claiming completion of an entire incident. Country, region, world seed,
native world-age admission and the current service cycle must match. The
integration does not infer combat closure, create memorial blocks, replace a
calendar, or pay a repair.

The pure regressions cover event authentication, independent source removal,
unknown surfaces, exact transfer identity, bounded replay, capacity failure,
history deduplication and preserved fare escrow without offscreen catch-up. The
native GameTest source exercises an actual attack, original production-kernel
road blocks, physical clearance, a real native wallet, independently retained
closures and actual native owner NBT save/load. That bounded fixture is not a
generated-world journey or a separate-server-process restart acceptance receipt.
The component fixture temporarily uses an exact native NBT copy of the prior
journal. Its cleanup restores the original SavedData instance, native storage
cache entry, destruction session identity and primary/recovery checkpoint bytes,
including after an intentional failure. It never retires preexisting records or
leaves its temporary restored entries for later fixtures to project.
Full native and rendered acceptance remain independent requirements.
