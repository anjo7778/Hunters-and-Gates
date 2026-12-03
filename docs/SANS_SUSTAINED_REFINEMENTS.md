# Sustained profiles on original Sans skills

These are separately earned, opt-in profiles of existing roots. The original learned
skill remains available at its original gate. An unselected profile leaves the
finite skill, admission price, cooldown, and original presentation unchanged.

Select a future cast with `/huntersans refinement <mode> on`; use `off` to restore
future finite casts. The original native skill button performs the actual cast.
Changing a preference does not rewrite an already allocated source.

| Mode | Existing root | Separate qualification | Native admission | Continued payment and behavior |
|---|---|---|---|---|
| `armor` | `sans_bone_armor` | Level 45, Advanced | Original root cost and cooldown | 1% maximum mana each second; charged owned armor reduces eligible actual post-mitigation incoming damage by 15%. |
| `guardian` | `sans_blaster_shield` | Level 61, Expert | Original root cost and cooldown | 0.5% each second; 2% for an actual supported hostile interception, at least 40 ticks apart; four visible skulls and no counterattack. |
| `orbit` | `sans_orbital_blasters` | Level 75, Expert | Original root cost and cooldown | Eight skulls, 0.5% each second; a manual four-node volley costs the native 5% Standard quote weighted by those four immutable profiles, at least 80 ticks apart. |
| `bone_barrage` | `sans_autonomous_bone_manipulation` | Level 93, Master | Original root cost and cooldown | Eight real moving bone projectiles per 2% volley, at least 40 ticks apart; no more than eight launched bones remain active. |
| `legion` | `sans_absolute_judgment` | Existing earned Transcendent plus six certificates and independent trial | Original root cost and cooldown | Eight skulls, 1% each second; four-node 5% Standard volleys weighted by their immutable profiles, at least 80 ticks apart. Occupies the common exclusive stance channel. |
| `authority` | `sans_authority` | Genuine native true Authority | 18% maximum mana and at least 1,800 ticks of root cooldown | Finite 400-tick exclusive state, no attacks. The native qualification is unavailable in the pinned runtime, so actual admission remains denied. |

Every row also requires ownership of Sans and the original learned root. Authority
and Legion are not granted by storing a preference or by changing a native job.
The Authority source exposes the live exclusive-state accessor for its approved
magic modifier; no state is active before real payment.

`/huntersans refinement <mode> release` retires that owned source. Orbit, Bone
Barrage, and Legion also accept `volley`. Automatic bone offense is independently
controlled by `/huntersans bones offense on|off`; Legion uses the common
`/huntersans blasters offense on|off` setting. Both start disabled. Orbit remains
manual. Automatic actions and upkeep respect the shared reserve setting; a manual
volley may spend below that reserve. Existing legacy autonomous reserve behavior
is unchanged.

`/huntersans refinement release` requests release of all owned refinement sources,
using those same source-specific rules. A currently committed exclusive stance
waits for its legal native exit. This does not clear unrelated powers or change a
future profile preference.

## Native ownership and accounting

The native cast frame captures both the selected refinement and the selected
per-node blaster composition before execution. It allocates dormant geometry,
checks the shared admission cap, and requires successful world admission before
the native registry may debit mana and commit the root cooldown. The source gains
effects and rendering only after those original native operations have completed.
A canceled allocation or cap refusal creates no debit or cooldown.

Follow-up spending requires the exact retained, funded original source, current
player session, current learned skill and qualification, actual loaded entity
ticking, the declared channel, and its real server-time cadence. The live token
continues to work beyond the finite recent-receipt cache without inventing a new
payment. Release, owner loss, reload/revocation, suppression, and failed upkeep
retire the source and its dependent projectiles. A permitted same-world native
teleport reattaches the source to its owner.

Orbit and Legion divide one original root damage exposure among the four fired
nodes. Profile multipliers weight each share; missed nodes do not transfer their
shares. Bone Barrage divides one original root exposure among eight actual
projectiles. The existing native combat target and hit-throttle rules still apply.
Eligible active owned Corridors can route the same paid Orbit or Legion shot
through the shared finite path trace. A victim intersecting several legs receives
that node's share only once. Charging continuation legs are warnings; only active
firing continuations enter the native beam renderer. A route cannot expand the
original path budget or grant unavailable Authority.
Selected blaster volleys use the native integer Standard percentage quote first,
then the selected mean profile price, and round the final price once.

New selected sources reserve capacity before native debit and before reentrant
world-add callbacks. Reservations group all allocations from the exact native cast
UUID, enforce the common 128 blaster nodes per owner, four new source groups per
owner, and 1,024 blaster nodes per server, and are released on removal. Read-only
counting includes existing finite blaster sources without changing their admission
rules. Bone and Authority sources consume a source group but no blaster nodes.

## Native validation

The full pinned 11-mod runtime passed all nine `SansRefinementGameTests` cases:

- Original gate preservation and canceled world allocation without payment.
- Actual 15% Armor mitigation, native teleport following, six upkeep debits beyond
  the original lifespan, and source cleanup without a refund or cooldown reset.
- Actual supported hostile arrow and melee Guardian interceptions, paid once,
  respecting the 40-tick clock and causing no damaging counter.
- A retained Titan Orbit composition, its exact native follow-up price and charge,
  no idle attack, and finite weighted actual damage.
- Eight actual owned moving bone entities with finite cumulative native damage
  and source-bound removal.
- Independent new-Transcendent Legion qualification and paid exclusive-stance
  replacement while the original recovery continues.
- A forged Authority preference remaining unable to produce state, payment,
  cooldown, or an attack.
- Four real sources occupying the shared cap, a fifth modified original skill
  rejected before debit/cooldown, and a successful paid retry after actual release.
- Actual native warning packets for only the four paid volley slots, stable shot
  birth ticks across refresh, no false idle ray warnings, and source-owned cleanup.

The client acceptance probe separately captures the production geometry. Native
tests establish the accounting and lifecycle behavior; qualification fixture data
does not constitute a progression playthrough.
