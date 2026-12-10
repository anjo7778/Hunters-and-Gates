# Predict the real native altar pick

The original Linux and Windows NPC acquisition failures on `db3718b0` contain
thousands of `altar_reach_or_ray` refusals inside the unchanged 10,000-combat-tick
bound. Isolated fresh-world diagnostics retained the original actual and
predicted rays. Position-ranking experiments and target selection alone still
failed. Position-ranking changes are excluded; the two observed fixture defects
are addressed together below.

The seventh target-retention repetition reproduced 4,002 refusals beginning at
combat tick 1,989. The remaining original altar was inside the authored room.
Its original eye was `(4125.5, 100.62000000476837, 4246.5)` and the altar centre
was `(4122.5, 100.10000002384186, 4245.5)`. The predicted normalized double ray
missed the block at `(4123, 100, 4246)`. The actual native player pick hit that
block at `(4124.0, 100.36015479046587, 4246.000156595507)` and correctly refused
the altar behind it. The fixture repeatedly selected the same falsely clear
position, never reaching its existing alternative-position search.

Minecraft's `Entity.lookAt` converts the aim to wrapped float rotations using
`Mth.atan2`; its final `calculateViewVector` uses native float trigonometry.
The fixture's hypothetical double normalization did not model that actual
direction at a block corner. `NativeAltarAim` now predicts those exact rotations
and delegates the direction to the real player's native `calculateViewVector`.
Immediately before the unchanged actual player pick, the fixture also requires
bit-exact equality with the player's actual view vector.

A standalone diagnostic using the original scalars, native `Mth`, native block
traversal and native full-block shape reproduces the original MISS versus
actual BLOCK distinction exactly. The permanent captured-corner regression
retains the observed rotations and hit. The first fresh acquisition with the
original target/position inputs restored passed in 3,613 total native ticks,
with 80 submitted NPC attacks, 75 native damage hits and 100 real altar strikes;
the unchanged evidence reader passed against the actual source and classes.
That is component proof. The subsequent clean ray-only acquisition failed with
no `altar_reach_or_ray` refusals: the boss reached the room edge and remaining
altars were outside the original guarded footprint. Ray correction alone is
insufficient.

## Retain the controlled helper's actual original opponent

The separate target-retention cohort passed seven acquisitions, then failed
on the exact double-versus-float corner above. In the combined trial, passive
first-eight target-change observations directly record the original helper
selecting another real `slrdungeons:first_draft` body while this fixture is
operating the boss's altars. A one-time target selection had also failed.

Keep the controlled helper engaged with the admitted original boss through its
ordinary `setTarget` API each fixture turn. Its real goals, movement, attacks,
attributes, costs and damage still execute normally. The boss's own AI/target
is untouched. Retain every original controlled-melee guard, and additionally
require fewer than 400 actual native NPC incoming damage attempts, including
ordinary AI. This input does not admit a new body, authorize discovery, grant
protection or move either actor. The first combined acquisition and unchanged
source/class/custody reader pass; clean repetitions and hosted acceptance
remain required. First-eight target-change facts are diagnostic only.

## Check the controller's actual bounded next body

The two-correction clean cohort passed five acquisitions before another
10,000-tick failure. It had no actual-ray refusals, but 2,477 altar-approach
returns and 2,791 stationary-defense turns. A separate attempt to retain the
entrant's standing point during NPC melee also failed and is excluded.

The altar planner checked the final candidate body and the full native block
sweep, but omitted the controller's explicit pickable-body clearance at its
actual next step of at most four metres. A clear final point could therefore
be selected repeatedly while the unchanged next-body guard refused movement.
`NativeAltarStep` shares the original step calculation between prediction and
input. Planning now requires both the original endpoint clearance and the
same next-body clearance. The final controller guards, original 49 positions
per altar, 392 maximum ray pairs, step bound, swept-block query and all ground
route caps remain unchanged. Native pickable-body box regressions cover a
clear endpoint with a blocked next step and the original arrival/step bounds.
The first component acquisition and original source/class/custody reader pass;
clean-source repetitions and complete hosted acceptance remain mandatory.

The original actual pick, three-metre reach, entity/block obstruction, room,
body, sweep, support, admission, protection, health, mitigation, AI, damage,
physics, payments, drops, custody and 10,000/400 bounds remain authoritative.
No tolerance, enlarged ray, relocated altar, time extension or reader change is
introduced. Bounded first-refusal/first-eight-melee and final
failure observations remain diagnostics only. This corrects a proven prediction
disagreement; it does not claim every historical remaining-altar position had
the same cause.
