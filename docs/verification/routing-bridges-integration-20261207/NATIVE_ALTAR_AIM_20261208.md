# Predict the real native altar pick

The original Linux and Windows NPC acquisition failures on `db3718b0` contain
thousands of `altar_reach_or_ray` refusals inside the unchanged 10,000-combat-tick
bound. Isolated fresh-world diagnostics retained the original actual and
predicted rays. Position-ranking experiments and native target-selection
experiments still failed; none of those input changes is retained here.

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
That is component proof; clean committed-source repetitions and complete hosted
acceptance remain mandatory.

The original actual pick, three-metre reach, entity/block obstruction, room,
body, sweep, support, admission, protection, health, mitigation, AI, damage,
physics, payments, drops, custody and 10,000/400 bounds remain authoritative.
No tolerance, enlarged ray, relocated altar, target forcing, time extension or
reader change is introduced. Bounded first-refusal/first-eight-melee and final
failure observations remain diagnostics only. This corrects a proven prediction
disagreement; it does not claim every historical remaining-altar position had
the same cause.
