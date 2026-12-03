# Osteoforge — durable equipment recovery candidate

The previous native snapshot build passed 242 JVM tests, 500 full-pack native
tests and 296 without Society. Its rendered run failed at the existing Eye
save/rejoin capture. The native rollback and dormant Moonless branches were
still queued when this work started. They are not claimed to pass.

This checkpoint implements a durable recovery-only attachment for a displaced
native ItemStack. It records the exact native stack serialization, owner,
source, original slot, phase and journaled return destination. Native return
prefers the original slot; a full inventory retains the owed item instead of
overwriting or dropping ordinary equipment. PREPARED and RETURNING journals
recognize their specific completed write; HELD never treats a separate
identical item as proof of return. Unknown versions, foreign owners and
unparseable originals are preserved rather than granted or deleted.

The recovery path is independent of current Sans ownership, so revocation
does not invalidate the original item. It is connected to login, logout,
dimension transition and death, with a manual owner-only
`/hunterosteoforge recover` retry. A narrowly scoped native menu mixin denies
slot/cursor/hotbar swap transactions touching the reserved temporary marker.
A world-join event rejects dropped marked ItemEntities. Recovery strips
marked inventory/cursor copies before restoring the original. These are
candidate vanilla custody boundaries, not proof against every direct
third-party inventory integration, all death ordering, or crash recovery.

The dependency-free recovery policy and its checks ran locally under Java
21: **13,008 assertions passed**. Exact tested blobs:
`ea64a9422e8e2ad50ed099eaaf93a3efab5e330f` and
`402433286d15caaf4871b2e45cc54bceafe86adf`.
Native GameTests were authored to exercise the registered attachment,
real native item components, marked pickup/swap/drop refusal, duplicate
cleanup, full inventory, repeated recovery, interrupted journals and
corrupt/foreign saves. Their fixtures deliberately seed recovery journals;
they do not claim actual paid equipment activation or real crash/rejoin.
Native compilation and execution of this candidate are pending.

No playable manifestation or form cycle is enabled. The eventual native
paid controller must own the synchronous preparation/substitution and HELD
commit, retire its live source before any recovery path, handle every
remaining item custody boundary, and prove actual combat/state restoration
and lifecycle behavior. The recovery command/hooks currently assume there
is no live manifestation, which is true in this branch. The controller
must explicitly coordinate those hooks before enabling a cast. No new
ability or release is registered by this checkpoint.
