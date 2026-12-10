# Phase 4.19 completion follow-up

This follows PR #200 at `8a076aa7c7ebc6d06a686b03317fb62c787080c6`.
The food and Credits implementation remains combined with the accepted Phase 6
source and the preserved Phase 4 payment policy. Existing worlds retain their
saved authority and balances. The source changes below address observed failures
in the combined acceptance; earlier passing jobs do not qualify these new bytes.

## Corrected failures

### Native NPC collection during combat

The [original baseline run](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47395661401/job/145260402567)
defeated its original boss and produced its sole authentic core, but exhausted the
unchanged 4,000-tick custody window. The authenticated original artifact
`15880384230` contains a collector observation at custody tick 234 with the core
already within distance squared `1.98562144`, below the existing limit `4`, and a
living combat target. The old collector returned at the live-target predicate
before evaluating line of sight. This establishes a refused nearby opportunity;
it does not establish that the unobserved line-of-sight predicate would have passed.

The same original receipts retain eleven native First Draft insertions after the
boss died. The terminal target was born during the custody window, produced a
further native summon, and remained alive near its end. Inspection of the pinned
native SummonAbility confirms that these are native summons with their normal
abilities. The correction preserves them.

The collector now permits **only local pickup during combat**. It retains the
original two-block range, line of sight, pickup delay, exact original drop,
witnessed native party, owner, discovery token, single custody and replay guards.
When the drop is farther away, the existing live-target refusal still prevents
loot navigation from interrupting combat. Collection does not clear the target,
change AI, teleport the finder, increase damage or alter enemy populations.
Read-only before/after observations validate the real production transfer and
unchanged actor state. Ordinary idle collection remains valid; a separate strict
option requires an actual successful combat pickup when qualifying this fix.

### Native arrival and physical obstruction

The [original Windows job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47395661165/job/145260401872)
reached the 10,000-tick boss-combat limit. Its retained support queries describe a
valid floor and a native First Draft overlapping the entrant. Downward recovery
cannot resolve a zero-descent body obstruction.

The fixture can now defend in place against an authenticated, physically
overlapping, same-instance nonboss using the original player's actual charged
attack, native selection, reach and line of sight. It preserves the finder's
position, motion, target and AI, the boss's health and the sole NPC boss-kill
requirement. This is controlled test-entrant behavior, not a claim that the player
automatically fights in ordinary gameplay. The native boss arrival cinematic is
allowed to release its own temporary AI hold before the fixture probes combat;
its wait consumes the original clock. Both original deadlines remain unchanged.

Bounded observations retain the first and last real defense and unready altar
queries. They distinguish actual returned predicates from later inference.

### Test-site and route-reader corrections

The [original rendered client](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47395661401/job/145260402996)
failed its live S-rank trial setup because the allocated site contained block
entities. The fixture now selects a clean site through a bounded held-lease
search, rejecting existing rooms and block entities before taking the restoration
snapshot. Rejected sites are never modified. All original trial assertions remain.

The ground-route reader now accepts the actual half-block-centered columns
produced by `NpcGroundColumns`, including a bounded initial fractional alignment.
The original physical distance, native step/drop, support, full-body sweep and
actor-state bounds remain. The old reader rejected a genuine original route from
artifact `15880384230`; the corrected reader accepts those same bytes and marker.

### Original boss encounter authority

A subsequent local cities-and-transport replay on
`bbd9fccb3424acf92b89026aee347e749b6dbfde` caught a separate production defect.
An actual stationary attack killed a normal native Unnamed Thing from
`r9:lair_adds:lair_adds_wave`, marker `lair_0_0`. The original boss still had
`4546.7505` health, but the unique discovery ledger already named that add's
encounter. The unchanged fixture correctly stopped before further combat.
The saved ledger's SHA-256 is
`9c4b8f66c7d72a4884a88140262f191c0e51710b01a36444f65597e20efc8a4e`.

The previous production authorization verified native tracking, active encounter,
original marker and boss-room location, but it did not require the encounter
itself to be a boss encounter. Earlier prototype documentation explicitly described
that broader boss-room boundary. The correction adds the native
`EncounterState.boss()` predicate already used by original boss selection and
native instance completion. It does not infer boss identity from a name, tier or
mutable entity tag. The shared authorization protects the unique core and both
exceptional reward ledgers; it does not rewrite existing discoveries or saves.

The real native fixture checks the original normal add's refusal and original
boss's admission without dispatching synthetic deaths or drops. Actual stationary
nonboss attacks must leave all three reward ledgers untouched. The original full
NPC boss kill remains the positive acquisition and custody proof.

## Qualification and delivery

The complete original local native acquisition passed at source
`70ca793609be242783468bfa75006196a5f5701b`, including the strict clean-source verifier
with `--require-combat`. The actual pickup retained a live target and unchanged
actor state. All original downstream ownership, native return, funded purchase,
artifact use, resale, and disk reload assertions passed. The original route,
approach, detour and charged-cadence readers also passed. The source-matched
archive and manifest are retained under
[`verification/phase419-completion-70ca793`](verification/phase419-completion-70ca793/manifest.json).
This is local Linux evidence using the original baseline profile; it does not
substitute for hosted Windows or the final combined matrix.

The first submitted assembly closed the path filters for both new receipt readers
and added defense controls to each preflight provider. All 1,031 local Python tests
passed on `bbd9fccb3424acf92b89026aee347e749b6dbfde`; its subsequent native replay
found the boss-encounter defect above. Those earlier passes do not qualify the
new production correction. The complete hosted run must qualify the final source.

The combined source must pass the existing complete 28-job matrix, including both
native workshop providers, original acquisition and custody, full paid transport,
food/Credits profiles, preserved legacy wallet, optional-mod absence and rendering.
Focused controls and local compilation do not replace these gates. Exact source
and run outcomes are recorded in the PR's qualification update.

Only accepted source may proceed to the normal alpha.4 publisher. The public JAR
must be authenticated before updating the prepared 26-artifact pack. Real server
boot/reopen and Windows installation/update/rollback/repair checks remain required
before activation. The server check must restart the same saved world and read
back a value written by the original running server, in addition to the original
startup, ticking, save and clean-shutdown requirements. Two fresh disposable
worlds do not establish reopen. Activation must also update the exact active-pack
inventory assertions from the old definition to the authenticated 26 artifacts.
No user world or installed instance is modified by this work.
