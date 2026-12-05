# Unselected native target-damage diagnostic

## Observed failure boundary

The original checkpoint for source
`35e41652b872d5c9d663a65ec17efd9e8c245fd7` executed all five Epic native
fixtures successfully. The independent reader subsequently rejected three
journeys because target health changed outside their selected Epic-hit
observations. OFFHAND and UNDERFLOW passed that reader. This is a native-case
success with incomplete independent qualification; it is not a five-case
independent acceptance.

The unchanged original archive is
`build-support/checkpoint-35e4165.zip`, SHA-256
`c471eb3f1278d7d74e724096c49600c95acc63f7597285f3a499f6f5bf67211b`.
The exact gap inventory is retained in
`build-support/hosted-35e4165-independent-components/epic-unexplained-health-deltas.json`.
Examples include CALCULATORS SOURCE_SETTER_SWEEP initial health 200000 versus
199994.4375 at its first recorded Epic Pre, and a later missing-health step's
last recorded Post health 191766 versus final health 191760.4375. PAYMENT and
REFUSALS also contain pre-request or post-hit gaps.

The pinned original `ShadowExperienceManager.recordDamage` adds every positive
native Post amount to `sl_shadow_xp_ledger.total_damage`. That ledger is not a
source-class trace. Its positive total and saved player attribution do not
identify the missing damage's exact producer. No producer is asserted from
these files alone.

## Separate observation-only sidecar

`NativeEpicPhysicalDamageTrace` is fixture support. It never supplies gameplay
eligibility or an acceptance result. The existing fixture keeps the same
actors, health, equipment, AI, native skill requests, animation waits, damage,
costs and assertions. The schema-2 proof's fields and independent reader stay
unchanged. A new directory is uploaded alongside, separately from the strict
proof directory:

```
addon/build/gametest-world/native-epic-physical-diagnostics/<journey>-<actor>.nbt
```

The trace watches the exact fixture target objects, including the original
player defender, and records:

- Actual Incoming at HIGHEST and LOWEST, with observed cancellation, and actual
  Pre at HIGHEST and LOWEST plus Post at LOWEST. Non-Epic sources and events
  before the selected request remain visible.
- Original source class and registered type, direct entity and owner UUIDs,
  object identity hashes, positions and dimensions. Stable local source and
  container numbers are assigned by Java object reference identity; they are
  diagnostic join keys, not saved native ownership.
- Raw native health and absorption floats and their exact bits, full original
  `saveWithoutId` target NBT, target/player ticks and native game time.
- Up to 48 actual callback-stack frames, each limited to 512 characters, with
  an explicit bound indicator. A captured stack is observation at that exact
  callback, not proof of a guessed producer outside it.
- Target before/after original join, step creation, original request
  before/after, and completion before/after the unchanged assertions. A
  failed assertion retains its pre-assert observation.

The label `selected_epic_candidate` describes the fixture's selection
predicate at the callback. All other callback records have a specific
outside-selected or pre-request label. The label does not assert that a
container has qualified physical continuation.

Post exposes the original source object but not its DamageContainer. The trace
joins it to a still-unmatched Pre only when exactly one observed container has
the same original target and source object references. Zero or multiple
candidates remain explicitly unmatched or ambiguous; the trace does not
invent a match. The normal source/container identity hashes permit comparison
with the unchanged schema-2 hit rows.

Bounds are 16 target objects, 768 attempted records, 128 KiB per encoded record
and 4 MiB for the encoded whole sidecar. Identity maps cannot outgrow the
record-attempt bound. The total serialized size is checked before opening the
output, and compressed output has the same explicit size bound. A bound or
serialization error marks incomplete observation or is logged; it never
cancels damage, resets health, changes an event, or converts a native failure
into success. Previously saved observations remain available if a later
serialization fails before output.

The original proof save is enclosed in a `finally` that attempts the separate
sidecar save before fixture cleanup, including the existing failed-save path.
The checkpoint artifact upload adds only this sibling directory. The reader's
exact proof-directory contents and all source-binding checks remain intact.

## Local qualification and remaining combined diagnosis

The two-class isolated compilation passed. The first integrated native process
was terminated with exit 137 before tests or proofs were produced; its original
log and world are retained without attributing an unobserved cause. A fresh
retry with a 896 MiB native heap passed all five actual cases and the unchanged
strict original-file reader. Source, compiled classes, processed resources and
native JARs remained unchanged. No health equality was relaxed.

All five separate sidecars decode successfully: 259 retained/attempted records,
zero dropped records or observation errors, and zero unmatched or ambiguous
Post joins. The explicit reused-source control is the only source of
outside-selected callback records in that execution. The 35e gaps did not recur; this local pass does
not explain or replace the earlier failed independent acceptance. The next
combined checkpoint retains these traces to identify an actual producer if
that gap recurs.

The [source-specific record](expansions/infinite-evolution/RUNTIME_VERIFICATION_35E4165.md)
and [machine receipt](evidence/epic-physical/diagnostic-local-acceptance.json)
bind the source manifest, original world, five proof/sidecar pairs, strict
readback and independent sidecar decode.
