# Dependent native actions — proposal only

No implementation is supplied here. The current candidate admits only one new
dormant controller. It cannot fund an exchange, relink, reorder, RNG draw/hit,
arrival consumption/teleport, repair, Counter-Sigil or Roar simply because one of
those operations uses an EXTENSION or retains a StepLease.

## What the current boundary can support

The pinned player spend hook and the managed full-fatigue hook are suitable
places to settle a separately reviewed, pre-staged action. Both run in the exact
canonical native invocation, after its actual resource debit and before its
source cooldown/cadence branch. They already support prepayment rejection and a
late safety veto that retains real payment. The current opaque Funding token is
controller-specific and must not be reused with a dummy entity for this purpose.
The observation afterCommit seam runs after cooldown/state commit, grants no
effect permission, and cannot decide whether that cooldown should be written.

## Small explicit contract to review

Add a separate opt-in action capability, mutually exclusive with controller
funding. As in the current draft, require exactly one canonical EXTENSION step
and reject mixed/multiple paths before the first engine operation. The root
execution remains read-only. A proposed `stageFundedAction` may accept only one
bounded immutable plan for a shared-owned operation; it is not a generic Runnable
or a public consumer of a receipt.

The native owner binds the staged plan to its private invocation, exact
actor/world/session, canonical ability/step, operation owner, expected source
generation/version and a bounded expiry. Planning can read current old sources,
positions and parameters. It cannot advance RNG, reserve/consume old allocation,
write links/timing/status, launch damage or movement, spawn child work, or acquire
an effect lease.

Before native debit, the operation owner performs a pure validation of all plan
inputs: current source/recipient identity and policy; exact live source lease
and generation; loaded range/LOS/collision; expected owner version; and the
operation's finite budget. A false result aborts the plan with old state intact
and skips the debit. The native owner remains the only resource authority.

After a real full debit, validate the same facts again. Only then may the native
owner issue one internal, non-retainable commit turn to that operation owner.
The owner rechecks its version/source immediately before its one state change.
On rejection, retire the plan, leave old state untouched, retain native payment
and skip only this opted-in source's cooldown/cadence. A successful, exactly-once
operation permits that native tail. No subsequent arbitrary activation or
receipt-to-plan mint exists.

The first operations should be shared owners with a single validated state
transition, such as changing a link or ordering within a still-live owned
generation. Their commit code must establish the new bounded state before any
callback, then recheck source closure before dispatching optional effects. A
hit/teleport/RNG-plus-consumption callback is not automatically an atomic state
transition: such operations need their own reviewed ordering and reentrancy
contract. A generic callback cannot promise that a failure preserves all old
state after its first irreversible mutation. This proposal makes no such claim.

## Old allocation custody remains a separate prerequisite

A StepLease proves current permission, not that a particular old generation was
created after real payment. A native receipt observes a use, not allocation
custody. Any operation that retires, sacrifices or transfers an old paid
allocation needs a private generation-custody record created by a verified
funding owner, plus a reviewed reservation/commit/release protocol. This draft
does not supply that record or infer payment from existing sources.

Until that layer exists, reject old-allocation consumption before payment; do
not claim the controller token or this proposal fixes Summons `494bd99`, Forms
`unpaidBreath` / `pastarraylost`, or an unpaid delayed hit. Required tests include
each real worker reproduction, native failed-spend after a reentrant resource
change, stale/replaced old generation, safety veto after real debit, nested
source cancellation, duplicate commit attempt, and no effect/cooldown on denied
funding. All must enter through genuine canonical native use. A late paid safety
denial keeps the debit; it does not trigger a refund or rollback promise.
