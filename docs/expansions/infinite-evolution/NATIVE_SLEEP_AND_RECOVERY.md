# Native sleep and recovery rest

## Implemented scope

Living Time now gives actual bed sleep and food-based recovery rest the same
bounded native simulation controller as manual waiting. The controller runs
ordinary 20-tick simulation in owned bursts of at most 20 ticks. The original
player, world, food, combat and Society owners execute their normal ticks.
It does not set elapsed time, grant healing, deduct a synthetic food charge,
award XP, change injury-day counters or manufacture a hospital admission.

Acceleration requires the actual integrated-world owner alone, LAN sharing
closed, a healthy enabled Living Time clock, and every existing native wait
protection. Dedicated servers and unsupported active dependencies are refused.
Clock changes, movement where applicable, damage, combat, owner disappearance,
saved-player changes and replacement of the native sprint interrupt the
request. A terminal receipt retains the exact observed prefix; the unused
tail never becomes later credit.

## Original bed sleep

The player uses an actual eligible native bed. The original bed rules,
distance and obstruction checks, hostile check, sleep event, sleeping pose,
respawn update and sleep statistic execute before the adapter can admit an
accelerated request. The receipt freezes the original bed position and the
number of native ticks to the next selected daylight boundary, with the
existing 126,000-tick maximum.

While a healthy enabled Living Time clock owns the overworld sun, the adapter
suppresses only `ServerLevel.tick`'s instantaneous deep-sleep skip branch.
That branch would otherwise jump the solar dial, wake everyone immediately,
reset the weather, and cause the exact clock owner to detect a discontinuity.
Actual sleep ticks and the original player wake conditions continue. If
accelerated admission is unsafe, the bed remains an ordinary native sleep
and the player receives the refusal reason. A disabled or paused clock does
not take over that vanilla skip branch.

`NATIVE_MORNING_WAKE` is observed at the precise `Player.tick` call to
`EventHooks.canEntityContinueSleeping` with `NOT_POSSIBLE_NOW`, immediately
before that branch's original wake call. The hook calls the original event
once and returns its decision unchanged. A generic `stopSleepInBed` call,
manual leave-bed button, broken bed, damage, death or merely observing that
the world is daytime cannot produce that success reason. A wake before the
selected daylight boundary credits only ticks that actually ran. If the
finite daylight bound itself is reached first, the receipt says
`TARGET_REACHED`; it does not claim an observed native morning wake.

The native sky's `isDay()` threshold depends on its original sky-brightness
rules and weather. The adapter does not replace it with a guessed 06:00
threshold. Actual native bed loss and manual exit interrupt acceleration.
Cancellation or another terminal protection failure releases the owned burst
and, when it still owns that actual bed posture, invokes the ordinary wake
operation.

## Food-based recovery rest

The explicit owner command is:

```text
/hunterclock rest <1–105 simulation minutes>
```

The player must have an actual native injury, remain on safe ground, have at
least 18 food, keep the same maximum health, and have the original
`naturalRegeneration` rule enabled. Peaceful difficulty is refused because
its separate free healing/food path is not the selected FoodData recovery
owner. Existing `/hunterclock cancel` and `/hunterclock waitstatus` inspect
or stop the same activity controller.

The adapter observes both original `FoodData.tick` calls to `Player.heal`.
It invokes the native call exactly once and records only the resulting
positive health difference. The original food timer, saturation, exhaustion,
food consumption and heal cancellation behavior remain authoritative. Each
recorded increment is committed with the same actual observed native tick.
An unrelated health increase interrupts the request rather than being
credited as food recovery.

Actual damage has its own native provenance: a chained observation of
`Player.actuallyHurt`'s original `setHealth` call records a finite real HP
decrease for the canonical session owner. It immediately interrupts SLEEP
or REST and releases only the owned sprint, even if an ordinary healing call
later in the same tick restores the previous HP. No damage event assertion
or net-health comparison substitutes for that original health write.

The solar checkpoint remains at the original overworld LevelTickPost.
Activity finalization occurs after `ServerConnectionListener.tick` inside
`MinecraftServer.tickChildren`, because the original connection listener
executes `ServerPlayer.doTick` and the complete `Player.tick` after level
ticks. This captures native wake and food-heal outcomes before the original
server autosave. The client probe starts at LevelTickPre, observes the actual
PlayerTickPost callback, and checks the completed checkpoint at ServerTickPost.

Actual full health, accompanied by the observed original food-heal call,
produces `NATIVE_FOOD_RECOVERED`. A finite duration that ends before full
health produces `TIME_LIMIT_REACHED`, an interruption with the exact elapsed
prefix. Losing food, changing the regeneration rule or entering Peaceful
produces `RECOVERY_RESOURCES_CHANGED`. No refund or resource restoration is
invented for the part that already executed.

This is recovery rest. The existing player hospital/clinic owner has a
paid, once-per-cycle completed treatment receipt and immediate native healing;
it has no persisted ongoing player treatment course. The adapter does not
reinterpret that receipt, civilian recovery timers, or medical transport as
an active hospitalization. Hospital-course acceleration remains a separate
integration requirement.

## Save compatibility and native control ownership

The existing `huntersgates_manual_wait.dat` remains the sole activity receipt.
Ordinary WAIT retains its original constructor, exact schema-1 field set and
canonical encoded bytes. New SLEEP and REST activities use strict schema 2:

| Activity | Added durable fields |
| --- | --- |
| SLEEP | `activity=SLEEP`, original packed `bed` position |
| REST | `activity=REST`, original `health_target`, cumulative observed `native_food_healing` |

Unknown schemas, fields, types and impossible terminal combinations are
preserved verbatim and read-only. A running receipt reopened after a stop
becomes interrupted without replay; no persisted burst lease is resumed.
The original server player load also invokes its ordinary wake handling for
a saved sleeping player. Normal food regeneration during later ordinary
play does not amend the old recovery receipt.

Automatic bursts suppress only their native `commands.tick.sprint.report`
feedback. The marker is authorized by the actual live session's exact lease
object and scoped to its current native generation. A fabricated matching
counter is insufficient. Rate/freeze changes, another sprint request and
administrative replacement invalidate the marker. The original native
sprint counters, tick-rate behavior, stop logic and client synchronization
are unchanged; ordinary administrative sprint reports remain visible.

## Qualification and retained evidence

The bounded direct compile covers the changed production classes, mixins,
native fixtures and integrated-client harness. The focused state/codec suite
has 17 passing cases, including the original WAIT tests, byte-for-byte
schema-1 round trips, schema-2 preservation, native goal versus unrun tail,
finite recovery limits, cancellation and restart. Independent Python rejection
controls check the independent activity verifier. These checks are local
unit/source evidence, not native runtime acceptance.

Two native GameTests exercise the actual deep-sleep provider path and reject
a forged quiet lease while preserving ordinary sprint control. The initial
native startup passed the sprint case and exposed a bed-fixture omission:
its real in-memory player connection was not registered with the original
server connection loop, so base Player sleep ticks did not run. The fixture
now uses the original game-protocol binding and server connection list;
no player ticks or sleep timers are called or advanced by the test. Both
corrected native cases passed in the second local integrated run and again in
the combined 483-unit/52-native run, including
150 real elapsed sleep ticks and original missing-bed wake behavior. The rendered
client extends the existing four WAIT scenarios after their original save,
rejoin and three screenshots. The original evidence keys stay unchanged.
Its separate activity section exercises:

- Actual client bed use through original eligibility, native ticks and morning wake.
- The actual native leave-bed button and native destruction of the admitted bed.
- Real injury followed by original FoodData healing, with actual food costs.
- An actual original damage write followed by ordinary healing in the same
  server action, proving interruption despite a zero net HP change. The
  control freezes the receipt's pre-action observed prefix; verification
  requires exactly one final observed tick and binds the action timestamp
  to that prefix or its single in-flight tick.
- Food-resource loss and an ordinary administrative sprint replacing rest.
- Original save/reopen during recovery and unchanged terminal receipt during later play.
- Actual received sprint reports: no automatic burst reports, one replacement
  report and one later ordinary administrative report.

Each new request retains its full observed native tick sequence, exact
calendar positions, original receipt/calendar/level files and original
initial/terminal player files with hashes. The independent verifier binds
observed health, food, sleeping posture and bed identity to those native
player files; completed recovery must also show the original resource cost.
Three additional framebuffer captures retain the actual visible native
morning, recovery and rejoin receipt text. A manifest binds the source,
compiled classes, verifier helpers and the original provider locks.

Source-bound actual connected rendered qualification of all eight activity
cases remains pending. A rendered automation pass is not human visual acceptance.
