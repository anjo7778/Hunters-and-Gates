# City Recovery: restored first locker checkpoint retry

Recorded 2026-12-08. This is an isolated draft component checkpoint.

## Restored correction

If the first native locker identity save fails, its live barrel may already
contain the unapplied identity while the saved barrel remains unmarked. The
endpoint now retries that same identity when both live and saved city owners
have no release intent and removing only the exact live marker reproduces the
complete independently saved original NBT.

Changed inventory, coordinates or unrelated metadata, foreign/malformed/applied
markers, saved markers and pending insertion states still cannot authorize
first enrollment. The existing native chunk checkpoint and independent
readback must succeed. The pending insertion protocol is unchanged.

The reviewed implementation and five NBT test cases were restored at commit
`f0df9417289606075ba031e1eee43d6b2e962a8d`, tree
`bba22c28ee3f19030299467dc5366402a76504fa`, based on the unchanged PR #317 head
`3cbaefdbaf2f4fb727e5192062afa440ebdd90be`. The three Java files were checked
against the retained implementation record. The explanatory documentation was
written anew, so the root tree is not claimed to match the prior implementation
tree `5e214a3de058fc638d2c1be265b83adfde1b02a1`.

## Evidence status

The prior temporary checkout, unpublished commits, patch and raw validation
artifacts were unavailable when work resumed. Neither the previous final
commit `89a10f7d37f5f2dcd4f2b1c3abb1f4f4bcb1adc2` nor its missing raw logs/XML
has been recreated.

Fresh independent review covered the adapter, handoff coordinator, checkpoint
reader, strict retry comparison, five NBT cases and absence of runtime
registration. It found no blocking issue. `git diff --check` passed. Java
compilation, JUnit and native servers were not rerun during restoration.

The retained prior work record reports production/GameTest compilation,
290-holder runtime isolation and 12 passing JUnit cases on original implementation
`891974f0d4922016f72942f8b60a054e946a12d2`: five
`NativeRegionalLeatherLockerTest`, two `CitySupplyAdmissionTest`, three
`CitySupplyCoordinatorTest` and two `CitySupplyRecoveryTest` cases. These are
historical results whose raw artifacts are no longer available, not fresh
execution evidence for the restored commit.

The NBT tests exercise the admission decision; they do not simulate actual
chunk writes or demonstrate failed-save recovery, callback interruption or
restart/crash durability. No native world execution was reported for this
companion fix. Its endpoint remains unregistered, and the food/recovery branch
integration, native checkpoint/reopen behavior and full gameplay require
separate qualification before activation.

See `verification.json` for source/file identities and evidence availability.
This checkpoint advances the existing draft only; it does not merge main,
publish a release, activate Test Studio or change a player save.
