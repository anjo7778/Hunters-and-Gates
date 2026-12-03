# Blastermination — implementation candidate

Stacks on the advanced-technique branch without restarting its current checks.
Adds a stable level-81, earned-Master, player-only skill. Twelve skulls charge
for 36 local ticks, fire for 56 local ticks, and start two ticks apart. Each
ray begins on its own fixed initial aim and alternates sweeping yaw through
a bounded 0.42-radian arc. The existing native shared controller, clipped
server rays, synchronized client geometry, shared victim damage budget and
ordinary native cost/cooldown path are reused. No homing, added immunity,
new NPC ability, or old skill changes. Damage 14, APEX native band, and
30-second cooldown are provisional tuning rather than exact percentage pricing.

Standalone Java 21 timing/yaw rules and checks ran locally: **259,430 assertions
passed**. Exact verified Git blobs: rules `41dbd7042cdf27488ca5c559afe912af9821447e`,
checks `4d6f324f98b6d9197b8ea3a9bf0e2f022196555a`.
JUnit geometry/schema tests and Minecraft native gate, payment, stagger,
moving ray, cover and cleanup cases were authored. Native compilation,
GameTests, rendered-client captures and combat balance are not yet verified.
