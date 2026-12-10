# Explicit shared progression adoption

This development branch adds policy version 1 to the existing
`huntersgates_world_powers` SavedData record. Existing worlds without the field
retain native stat calculations. The experimental server switch remains false
by default. Adoption does not confer System access, jobs, ranks, points, mastery,
Authority, items, mana or health.

The server snapshots the saved version at startup and sends that version to the
client after login. The world settings screen reports the active numerical
policy. Native capabilities still own all XP, stat investments and MP. The
native level-cap gamerule is independent: zero means uncapped, and an explicit
nonzero operator value continues to be respected. Existing world gamerules are
not silently rewritten by numerical adoption.

## Offline operator procedure

These commands are for an explicitly selected, closed world. No production save
is selected automatically. Keep Minecraft and external editors closed, select
Java 21 through `JAVA_HOME`, and retain the resulting backup separately.

```text
python tools/adopt_shared_progression.py --world <closed-world>
python tools/adopt_shared_progression.py --world <closed-world> --backup <new-backup-directory> --apply
```

The first command is read-only preflight. The second uses the existing full-world
backup tool, then independently rechecks the source and backup inventories under
Minecraft's native session lock. A pre-existing backup must pass its original
manifest check and still match the entire source. The native compressed-NBT
helper atomically changes only the adoption version and the existing policy
revision. Original raw player/NPC files are untouched. Unknown schemas, future
versions, exhausted revisions, missing backups, linked files and changed bytes
are refused. Repeating a successful migration makes no further change. The
policy takes effect on the next start, not during a live cast.

To revert after adoption, retain the complete backup and use the existing reviewed
offline restore process. Do not restore only an old policy into a world that has
since accumulated progress.

## Qualification scope

Actual baseline qualification at `87bae4ad1e31ea104e9c8434c650d855c4fcfa37`
completed 1,508 JVM tests, 1,192 full-pack native GameTests and 714 native tests
without Society. The original client completed 6,313 checks and 689 screenshots;
the client, history and integration-diagnostics validators passed. The appearance
validator correctly rejected a rear camera where a front camera was required.
The fixture now restores the required camera after native battle-mode sync; its
corrected rendered run remains required.

The subsequent adoption implementation passed 1,513 JVM tests, including five
actual compressed-NBT/filesystem migration tests, and both native/client source
compilation tasks. These controlled tests do not qualify a natural progression
journey. A separate disposable-world profile must still seed a legacy world,
adopt it offline with a complete backup, reopen it, and reopen it again to verify
the saved policy. The new malformed-stat native guard also requires execution.

The original full Python run exercised privileged symlink controls but failed
eight modules because of local test-package resolution and the missing Java 21
PATH. Subsequent focused runs exposed and corrected Windows fixture newline and
temporary-Git byte conversions. Keep all failed logs; do not count these as a
single successful full regression run.

This does not qualify the Sans ranged redesign, soundtrack, new wheels, trials,
71-root migration, extreme-level combat balance or large-battle performance.
No main merge, remote push, release, production-save change or managed-pack
activation is performed by the adoption tool.
