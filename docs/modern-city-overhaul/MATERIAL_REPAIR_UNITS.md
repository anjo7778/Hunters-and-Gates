# Finite native materials for supplied civic reconstruction

This change addresses the approved reconstruction requirement in
`PLAYABLE_CITY_COMPLETION.md` item 3 and `USER_REQUIREMENTS.md` section 9.
It is not a completed native acceptance record or global reconstruction claim.

## Scope

The existing structural-repair/development civic cohort no longer restores a
recorded block through the legacy treasury-only branch. Its retained original
non-container, non-fluid block record must resolve to an explicitly quoted
ordinary native block item. Existing utility prices and the dry-cauldron rule
remain unchanged. No recipe, supply stock, land, template, currency or clock is
created. Other saved template policies retain their previous behavior.

The explicit material catalogue covers the original modern-template ordinary
block palette, including stairs, slabs, fences, lamps, doors and work benches.
It does not assign a default price to arbitrary registry items. Unknown items,
invalid original states, block entities and incompatible door counterparts
remain visible pending inspections; they cannot fall through to a free-material
write in this cohort. Existing original-template checks for the earlier five
structural block types are retained.

## Material, placement and payment

A single slab, stair, fence or ordinary full block consumes one actual matching
default-component item. A double slab reserves two actual slab items, including
when they occupy different native inventory slots. The existing one-item courier
can make two deliveries; no cargo schema extension is necessary. Intake accounts
for the exact missing worksite quantity, actual source stock and existing custody.

A door is one native two-cell unit costing one door item. The current original
repair record receives the existing one-gold work settlement only after the
whole native unit exists. A later counterpart record observes that completed
unit and advances without another material, fee or work credit. Original record
order, job IDs, cursor bounds and cargo validation are retained. Compatible
surviving door halves are preserved; foreign blocks are never replaced.

Native writes check loaded neighboring terrain, reserved bounds, training and
tournament protection, collision bodies, survival and final native state. Door
halves are installed before native shape propagation. Failure rolls back only
surviving cells that still match this operation's block identity and fixed
properties, allowing ordinary native open/connection changes. Changed foreign
blocks and inventories are preserved. A verified complete rollback returns the
exact reserved input. If a written cell retains an incompatible fragment, its
input remains consumed; the unsuccessful work receives no fee or cursor credit.
The original incomplete or incompatible door pair remains a visible inspection
hold on later attempts and after save decoding, and cannot request fresh courier
material. A failed sponsor payment is refunded in either case. This outcome is
transient; native world state and the unchanged original job suffice to retain
the hold. Native block inventories and Society saves remain separate crash
domains; arbitrary third-party callback transactions and abrupt crash-atomic
recovery are not qualified here.

The ordinary reconstruction pass retains its original work budget and cycle
guard. A two-cell door consumes two cell inspections from that pass. Native
worker attendance, original transport, delivery funding and once-daily wage
ownership are unchanged. Sponsored on-site reconstruction consumes the same
finite material and retains its existing native wallet contract.

## Component verification

New pure tests cover explicit quotes, unsupported-price rejection, the unchanged
single-item cargo codec for new materials, retained unpaid return custody and
legacy unordered door records without a work field.

Six new `NativeSocietyMaterialReconstructionGameTests` cases cover exact native
shape restoration, missing/custom-component stock, missing worker attendance,
two funded slab deliveries and multi-slot consumption, unordered paired doors,
foreign counterparts, missing support, an occupied upper cell, and conditional
rollback after a real native neighbor callback changes the lower door's open
state and removes its upper half. A separate callback rotates the lower half's
facing and removes the upper: the regression checks retained material,
preserved fragment, no work fee or cursor credit, no fresh supplier demand and
the same inspection hold after repeated attempts and codec reload. Original
tests and their budgets are unchanged.

All three new JVM cases and all six native cases passed on candidate
`50f45f3a5917ad9ecf18230307d409961ad280c1`, whose full build passed 1,028 JVM
cases. The enclosing native run passed 39 of 40 cases; its remaining failure is
the separate development stance regression. Native XML SHA-256:
`ed9b2e382a8169174ece2f752fba6e4cf65bce1decd4314071b417916cbec286`.
Candidate 8's earlier populated-house setup failure remains preserved and is
not counted as a pass.

These are component fixtures with explicitly authored inventory and body
positions. They do not claim a traveled reconstruction journey, naturally
generated cohort, whole-building reconstruction or new-JVM restart. Combined
acceptance remains open.

## Remaining implementation boundaries

Legacy facilities still need an explicit authorized binding to an existing public
workshop/barrel, or a direct carried-material worksite handoff when no original
worksite barrel exists. The change does not retrofit old geometry or lockers.

Native support dependencies in an existing immutable repair list also need
review: a door preceding its destroyed supporting floor can remain at that
cursor. This change visibly holds that condition; it does not manufacture a
support block, reorder saved jobs or falsely mark the door complete.

Unavailable carriers retain real cargo through the existing recovery limits.
Finite upstream supply, broader container/possession-safe reconstruction and
unrelated city growth remain separate unfinished work.
