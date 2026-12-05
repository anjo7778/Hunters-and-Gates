# Paid mana concealment

This is the first active-concealment part of SE-02. It implements the authored
Nen **Zetsu** technique through the existing native family ability registry,
resource payments, cooldowns and timed power owner. It does not complete the
whole Nen moveset or the wider technique-creation and coordination scope.

## Admission and lifetime

`nen_zetsu` is an Intermediate Nen technique. The saved, independent
`/hunterevolution combat enable` policy must be enabled; it defaults off.
Ordinary family eligibility, actual earned mastery and the original player's
learning service or managed NPC portfolio remain authoritative. Enabling the
feature grants no family, native level, God qualification, System or Authority.

The authored cost is the existing `MEDIUM` native cost band. A player pays
original mana; a managed Hunter pays the original combat fatigue cost. The
technique lasts at most **160 actual server ticks** and retains its original
**240-tick cooldown**. Both are native elapsed ticks, independent of the civil
calendar and offline dates. A free creative cast, unpaid helper call, failed
cast or copied outside lease cannot establish concealment.

The original timed owner starts the effect only after the same original native
cast commits its positive payment and cooldown. Admission requires no other
active timed power, movement/control operation or power construct belonging to
the actor. Existing defenses and summons must settle through their owners.
Zetsu adds no attribute modifier, invisible entity flag, saved mask or second
mana account. Its ongoing visual sigil is omitted so that the timed effect
does not itself advertise a quiet signal.

The actor must remain alive, in the same original session and level, eligible
under the current policy, unsuppressed, not sprinting, sleeping, using an item,
spectating or riding. Original owner ticks and actual veil observations retire
invalid effects permanently; reversing an observed sprint within the same action
cannot revive its spent lease. Real
positive incoming or outgoing native health damage immediately interrupts the
veil; canceled and zero-damage hits do not. A later successful paid family
expression also ends it. Interruption returns no mana and resets no cooldown.
Logout, original session cleanup and world shutdown retain the normal safe
closure behavior of the timed owner. It is deliberately not restored after
save/rejoin.

## Sensing and evaluation

The existing `sense` operation still obtains candidates through its ordinary
hostility, loaded line of sight, distance and target-count rules. Concealment
adds one information check for those actual candidates:

| Actual condition | Sensing result |
| --- | --- |
| No live paid veil | Existing sensing behavior |
| Target at most two blocks away | Original sensing can detect it |
| Observer's sensing-family mastery strictly exceeds target's Nen mastery | Original sensing can detect it |
| Lower or equal mastery at longer distance | New mana-sense marking is withheld |
| Invalid mastery or nonfinite distance | No information bypass |

These checks use the native effective mastery and actual entity distance. They
do not read the player's private System or compare the opponent's level to an
invisible difficulty target. The physical body, noise, attacks, ordinary vision,
targeting and already observed Glowing marks remain visible. Concealment cannot
erase a witness's previously acquired evidence.

The original Hunter scanner continues to require a readable public registration
and the player's explicit owner-bound **Share mana** preference. Only within
that existing consent branch does the instrument read current original mana.
A live veil reduces its signal to five percent of the lesser of current mana,
the effective native maximum and the public registered-rank calibration. The
calibration is applied before reduction, so a private enormous ceiling cannot
leak by saturating the instrument through the veil. The result is the existing
coarse faint band; public rank, license, name, native resources and maximum are
unchanged. Nonconsenting players remain unmeasured, concealed registrations
remain undisclosed, and the scanner gains no private NPC-mana branch.

## Managed Hunter decisions

The original managed combat AI can choose Zetsu when it can observe an existing
Glowing mark or its own current, target-bound native retreat intent, outside the
two-block counter distance. Native emergency healing and a charged defensive
release retain priority. Existing eligibility, useful-action, fatigue, cooldown,
native decision windows and family restrictions still control the attempt.

The AI does not inspect a hidden enemy family or rewrite its movement state.
Its next actual paid family expression or real damage reveals it under the
same lifetime rules as a player. Already witnessed marks remain until their
original lifetime expires.

## Verification boundary

The isolated production changes and six native fixture methods compile against
the pinned Java 21 / Minecraft 1.21.1 / NeoForge runtime. Four focused pure-rule
tests pass, including exact counter boundaries, invalid inputs and an enormous
private mana value. The canonical family generator reports **74 families and
327 abilities**, with no remaining generated drift.

All six native cases pass in the complete 63-case combined run. They require original payment,
mastery/policy/funds/creative/active-defense denial, real canceled and positive
health damage, later paid expressions, real owner-tick interruption, four
connected opponents, actual sensory counters and expiry, original owner-bound
phone consent and the real managed NPC decision/fatigue path. The sensory
fixture registers its exact connection with the original server network loop,
so actual native player callbacks initialize mana and expire Glowing. It makes
one disclosed initial mana endowment after real spawn grace, with no later
refill, manually invoked player tick or fabricated status expiration. The first
failed setup attempts are retained in the [runtime report](RUNTIME_VERIFICATION_B23009A.md).
The combined gate also passed 538 affected units; fresh hosted execution follows. Controlled
mastery and an NPC's initial visible mark are disclosed prerequisites, not
claimed earned journeys. Rendered family presentation, balance across the full
pack and wider concealment variants remain separate acceptance work.
