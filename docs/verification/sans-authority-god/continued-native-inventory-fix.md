# Native God-quest inventory correction — December 3, 2026

**The corrected fixture passed all 768 city-enabled native cases in a fresh,
unfiltered run, with zero failures, errors or skips.** The
[complete XML](neutral-hand-native-city.xml) and
[source-bound before/after record](continued-native-inventory-fix.json) retain
the actual execution and the failure that led to this correction.

The local tested commit is `c9dfe1af1f6bc203a719e4bb0f875172a5271771`.
Its published equivalent is `9d08c9a2774342c1be1f57bb6d973a36c50046e1`;
both have the exact tree `d6ff029eff451018038825379d9538640a322aa9`.
Only `SansGodQuestGameTests.java` changes from the preceding published head
`0ee42f6f937070a0a2e30a615c4abd38458454f5`.

## Reproduced cause

The preceding source passed its hosted native suites, but a separate local
city-enabled run failed one of 768 cases. The God-quest fixture's first paid
Osteoforge summon retired at age 20, before its 22-tick handoff. Its latest live
observation retained ready native action/switch state, stable position and an
unobstructed body, but its selected hand now held a native Double Dungeon Tablet.

Inspection of the lock-verified `slrdungeons-0.34.1-beta.jar` found the native
`StatueTrialHandler` level-unlock poll. It uses the ordinary 100-tick schedule
`(serverGameTime + entityId) % 100 == 0`, then gives its tablet through
`PendingRewards.give` and `Inventory.add`. In the retained observation,
`102290 + 910 = 103200`, exactly a due tick. An empty first inventory slot was
also the fixture's selected hand. This explains the native item appearing
during the summon and the unchanged production hand-check cancelling it.
The old log did not separately snapshot the hand at initial admission; the new
fixture records that immutable snapshot explicitly.

## Fixture change and observed result

Initial fixture equipment supplies one neutral stone only when the starting
main hand is empty; an item already delivered by the native runtime is preserved.
Native item delivery continues normally into free inventory slots. Immediately
before paying, the test captures the original selected slot and serialized stack.
Its bounded diagnostics retain that snapshot and at most eight occupied slots.

The passing full-suite run observed the original stone in slot 0 before payment,
the actual paid native `wom:agony` in that slot at handoff, and the genuine native
tablet retained in slot 1. That observation proves delivery by handoff; it does
not identify the new run's exact delivery tick.

The quest then completes all three actual combat encounters, all ten goals and
the normal claim. After its existing native payment, cooldown and journal
assertions, ordinary `PowerCombat.clear` must remove the source, clear the
equipment escrow, and restore the exact original hand and selected slot.
This assertion runs before the fixture's fallback recovery helper. It passed.
The God quest, Coordination room and corrected tournament return each appear
exactly once in the complete 768-case report.

No production ability, native gift flag, delivery schedule, quest observation,
cost, cooldown, preparation limit or handoff deadline was changed. The run used
the ordinary full-pack and city runtime properties, an isolated build/cache,
Java 21 and a bounded 2 GiB native JVM, with no test-name filter.

## Acceptance boundary

This is a controlled combat fixture after disclosed prior Authority
qualification. It does not establish a natural human playthrough of Authority
and Ascension, an actual server-process restart, or broader visual acceptance.
Hosted checks for any later publication retain their own source identities in
[draft PR #196](https://github.com/anjo7778/Hunters-and-Gates/pull/196).
