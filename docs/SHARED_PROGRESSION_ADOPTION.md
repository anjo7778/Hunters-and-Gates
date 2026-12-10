# Explicit shared progression adoption

This development branch adds policy version 1 to the existing
`huntersgates_world_powers` SavedData record. Existing worlds without the field
retain native stat calculations. The experimental server switch remains false
by default and is honored only by development launches. Installed/production
worlds ignore it and require persisted versioned adoption; editing the switch
cannot bypass the offline backup or change policy during a live cast.
Adoption does not confer System access, jobs, ranks, points, mastery,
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

## Resource bounds

Numerical refresh does not refill health or MP. Reduced derived maxima retain
the original native capacity checks: a current resource amount above its new
maximum may be clamped by Minecraft/SLR after startup. The offline operation
itself does not rewrite raw player files. There is no separate surplus resource
ledger or regeneration source.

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
compilation tasks. All 19 focused native progression tests passed at
`5ca731d65dcec31315406ba0e035981f39a469f9`. A separate actual disposable native
world was seeded with legacy policy, closed, backed up, adopted offline, and
successfully reopened twice in distinct server processes with version 1 active.
The migration preserved all raw player/NPC files. The verified backup manifest
SHA-256 was `c0f49f8788d7e32678692fb0b77b7a944e6ddc1e4f4c4a1ec1f579f076074503`.

Four additional installed-native compatibility cases then passed along with the
previous 19. These exercised all eight stat checkpoints with the native daggers,
Kamish fangs, sword, Orb, Grimoire, Physical Buff and Haste; native attribute
modifiers; actual enchantment/item serialization; and real Curios necklace-slot
activation with a paid finite Mana Heart charge and persistent cooldown. They
also verified equipped/cross-stat malformed-state quarantine before native
percentage-source construction. These are controlled component and save-policy
journeys, not naturally earned item or trial qualification. The complete original
integration profiles were then executed on exact checkpoint
`c0b93c9ac085352eca15984a578e455080bfb8f7`: 1,513 JVM tests, 1,200 full-pack native
tests and 722 without Society passed with zero failures/skips. The original
Society/family gates and all 23 progression fixtures in both profiles passed the
evidence collector. The first full rerun crashed in the original NPC objective
fixture because the reused test world's clock anchor was ahead of its reset
GameTest time; its directory was retained. The fresh original CI-style world
passed all cases, including that original native pursuit/reload assertion.

The next client-only checkpoint adds an actual SLS status-window render and
native UIElement-to-packet allocation probe at the eight required levels, GUI
scale 2, and a six-billion-point bank. It observes the real render strings and
restores its controlled raw state, equipment and attributes. Its independent
evidence validator has six passing synthetic negative controls; those controls
are not rendered acceptance. The actual corrected rendered run remains required.

The original full Python run exercised privileged symlink controls but failed
eight modules because of local test-package resolution and the missing Java 21
PATH. Subsequent focused runs exposed and corrected Windows fixture newline and
temporary-Git byte conversions. The corrected focused rerun passed 103 tests
with two original skips (a non-Windows-only control and a symlink-privilege
control). Keep all failed logs; do not count these as a single successful full
regression run.

This does not qualify the Sans ranged redesign, soundtrack, new wheels, trials,
71-root migration, extreme-level combat balance or large-battle performance.
No main merge, remote push, release, production-save change or managed-pack
activation is performed by the adoption tool.

## Transferable native qualification evidence

The native numerical journey now retains an immediate post-adoption policy file.
Its independent gate verifies the complete original backup inventory, including
empty directories, exact seed player bytes, the manifest SHA, and a typed NBT
comparison permitting only the adoption version and one revision increment.
It also checks actual final player files and the final saved native world clock.

CI preserves a complete ZIP alongside readable reports because directory artifact
uploads omit empty directories. Extract the retained complete ZIP before rerunning
the independent gate. A successful original CI process alone does not certify a
downloaded artifact with missing backup directories. The older92b Windows native
journey passed its then-current process/player gate, but its original downloaded
artifact correctly fails the stronger complete-backup gate. That original archive
and rejection evidence are retained; no missing evidence was manufactured.
