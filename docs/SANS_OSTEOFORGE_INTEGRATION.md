# Osteoforge — integrated gameplay candidate

This branch joins the previous native capture, switch transaction, rollback,
dormant projection and equipment escrow work into one native contributed
ability. It is not a released or fully accepted build.

## Player path

- Level 5, Beginner mastery, a single paid native cast, 5% of native maximum
  mana (integer ceiling), 60-tick base cooldown.
- One funded owner controller, a 22-tick presentation, then actual native
  Agony equipped in the selected slot. Native equipment detection invokes
  its ordinary event boundary, not an extra full player tick.
- Dedicated configurable cycle and dismiss mappings, initially unbound
  to avoid WoM/SLR/Epic Fight conflicts. The client command carries owner
  source UUID and current generation, not a trusted client form choice.
- 12-tick morph presentation, exact original native Staff and Moonless
  handoff, revalidation of the native action window. The three independent
  native snapshots and immediate rollback are joined to the switch ledger.
  Unknown changed native key/timer semantics deny a switch/return rather than
  silently resetting charges or guessing a value. This is still a limitation
  for full moveset parity, not evidence of complete dormant-state support.
- Owner-marked unbreakable native weapons, no ongoing SLR mana charge.
  Escrow commits the complete displaced native item after catch and
  teardown restores it or retains it if no slot is free. Native menu,
  selected-slot, swap, and drop boundaries protect temporary equipment.
  Recovery while active requires normal safe dismissal; lifecycle recovery
  retires the controller before returning equipment.
- Original bone transition geometry uses saved bone palette, a supported
  floor or air fallback, rise/flight/catch and distinct morph shapes.
  The hand position is a presentation approximation; the equipped weapon
  uses its original native WoM model, not a final custom bone mesh or
  verified exact Epic Fight hand transform. Original JinGuBang remains
  unavailable until a permitted verified port exists.

## Evidence and gates

The preceding exact native snapshot build passed its 242 JVM / 500 native /
296 without-Society tests. The subsequent same-tick rollback native server
build (46977204124, job 143807928601) passed, including the Agony native
restore test. The native Moonless projection test failed in the pinned
runtime (46980505074, test-results artifact 15661118311): the original strict
Integer/Integer/Boolean data-key assumptions did not match the actual native
types. The follow-up preserves the registered numeric/boolean representation
and still compares actual native timer updates to the proposed rule. It
does not relax the timer acceptance.

Java 21 standalone price and presentation checks passed 102,101 assertions,
with exact Git blobs f020193d86869359e13cf963144290bfb04092bd and
a7a4ae201c475e224b207d35ff3396f40c057abf. The full native integrated
manifestation test and actual gallery probes are authored, not executed.
Native compilation, actual all-form state retention including nondefault
Moonless transitions, genuine combat inputs, saved/rejoined lifecycle,
third-party custody, exact held bone models, morph frame acceptance and
full release remain gates. The independent advanced-technique and Judgment
branches are not overwritten by this change.

The escrow parent's hosted compiler reported ambiguous overload resolution for `AttachmentType.builder(CompoundTag::new)` (job 143829588255). This integration fixes the exact initializer to an explicit zero-argument supplier, following the established PowerProfiles attachment pattern. A new integrated native compile is still required.
