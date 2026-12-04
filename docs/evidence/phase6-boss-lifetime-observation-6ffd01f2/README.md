# Follow-on native boss lifetime observation

This is a reviewed, unlaunched observation-only preparation against diagnostic source 6ffd01f2ed9ffe88ac48196a7e3549ba3557b647, tree eae2b265a65c7ca32528ec1d178a2c402fdc9a9a. It does not identify or repair the original 2be failure and makes no native acceptance claim. The original PR206 head remains separate.

## Measured boundary

The 6ffd original logged snapshot reports only observed_original_object=false. The seven other post-predicate facts are true, including native runtime/instance/encounter/marker provenance, original-room containment, alive status and full health. The exact selected body is 2bef34fa-6c0c-493e-8195-c04a599c79bf, health/max 5683.44, tick 43, at marker [3950,99,4058]. Cached home game time 139 and stage tick 138 place this at stage 3 elapsed 1. The existing original-spawn observer contains one member but did not retain that member's UUID/removal history in the log. The frozen original conjunction still failed.

The set is explicitly backed by IdentityHashMap, so this is a real object-membership mismatch, not mutable equals/hashCode behavior. The [extracted snapshot](diagnostic-snapshot.extracted.json) is a normalized data extraction; the complete untouched decoded log is immutable Git blob 96757cecbb1cfec7a6e34e40781e5158ae4c8f90, preserved separately by the CI owner. This later diagnostic does not retroactively establish which conjunct failed in the earlier uninstrumented 2be run.

## Native source mechanism and remaining uncertainty

The [independent pinned-source review](native-lifetime-source-review.json) binds the actual source/JAR/class bytes. Native entity unload can mark the held object UNLOADED_TO_CHUNK; native disk loading creates a fresh Java object from its saved NBT and posts loadedFromDisk=true outside spawnExact. The existing stack-only identity set therefore would not recognize such an object. However, the join event is posted before known-UUID admission, so observing a join is not independently proof that registration committed. The pinned spawnExact method writes metadata before addFreshEntity, discards a failed admission, and returns the same local Mob only after success.

These are source-supported mechanisms. Neither an actual unload/reload nor a failed initial admission was recorded in 6ffd. No identity exception or behavior correction is justified from that snapshot alone.

## Narrow follow-on

The [incremental patch](follow-on.patch) changes only the already reviewed God GameTest fixture. Source 5f9c3546d995dd169dda58a213ef009cd6caea7d preserves the original guard, finally assertion and message byte-for-byte. The [combined patch](combined-from-f49c.patch) is also supplied against canonical f49ce3525056753e2a7e252d0f39e367c33b96ee.

The existing filtered join listener adds one identity-keyed first-event cache with at most eight entries. Each entry records only the event's stored loadedFromDisk boolean and the existing spawnExact-stack result. It emits explicit capacity/unavailable flags and labels these as passive pre-UUID-admission observations. It does not create a new listener, lookup an entity, issue a ticket, read a clock, or grant admission.

Only the existing failed-guard snapshot reads the at-most-eight already-held original members. It records each UUID, same-reference/same-UUID relation to the selected body, removal state/reason, tick count, native provenance, health/max and position, plus any recorded first-join flags. No old or selected actor is replaced, revived, moved, retagged or re-authorized. The successful guard path adds no scalar snapshot reads or reporting.

The existing 8,192-character total and 512-character line limits remain unchanged. An oversized/unavailable diagnostic stays explicit; payload completeness must be established from the next original output. Formatting failure cannot replace the original assertion because it remains in finally. Every native test/gameplay/clock/custody/motion bound remains unchanged.

[The independent final source review](independent-client-review.json) reconstructs all three hunks from exact d87 and confirms the original guard block, pure public event getter and bounded passive cache. No Java compilation, native execution or local JVM was performed in preparation. Root owns the exact new branch trigger/parent/tree and launch; the reviewed complete Windows job must retain its original commands, verifiers, provider/native case sets and limits.
