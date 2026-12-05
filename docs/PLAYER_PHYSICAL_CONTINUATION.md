# Native player physical continuation

This is the next bounded IE-01 stat-compatibility slice. It extends the existing
shared relative-damage calculation to the original player's clipped physical
attributes. It does not merge the player's SLR XP curve with Hunter Society NPC
XP or ecology advancement, and it does not grant a System, God, rank, class,
skill, stat balance, healing, or mana.

## Explicit adoption and existing saves

The owner may use `/hunterevolution player_physical enable` or `disable`.
`/hunterevolution physicalstatus` privately reads the current player's actual
attribute observations and reports this feature's scope. The existing world
owner/server-administrator permission predicate is unchanged.

The independent option is off by default. `EvolutionPolicyData` emits schema 6
only after the first explicit enable. Existing schema 5 and earlier saves retain
their existing optional-field absence and policy choices; loading a prior save
does not adopt this option. Disabling an already adopted option preserves its
schema and increments the original policy revision. NPC Systems, talents and
Divine evolution remain independent optional keys. Unknown, malformed, future,
or downgraded adopted records retain the original raw NBT read-only.

There is no second player-stat or health record. The only saved addition is the
choice in the existing policy owner. Current native player state and ordinary
Minecraft attributes remain authoritative. An already high native stat can take
effect immediately when its owner explicitly enables this interpretation;
enabling does not itself change that stat or the current health balance.

## Original producers and observed range

The pinned SLR 1.3.3 native producers are:

| Existing native owner | Original physical attribute |
| --- | --- |
| `PlayerVitalSync.applyDerivedAttributes` | MAX_HEALTH base `20 + 0.5 × Vitality`; ARMOR stays original |
| `StrengthUpdateProcedure.execute` | ATTACK_DAMAGE base `1 + 0.075 × effectiveStrength`; temporary native Strength bonuses stay original |
| `AttributeInstance.calculateValue` | ADD_VALUE, ADD_MULTIPLIED_BASE and ADD_MULTIPLIED_TOTAL in the original native order, followed by the installed attribute's `sanitizeValue` |

The compatibility mixin observes the actual input and result of that final
sanitization call. It calls the original once and returns its result unchanged.
It observes only ATTACK_DAMAGE and MAX_HEALTH, storing a transient sample on that
same original attribute instance. No stat is reconstructed from a guessed level
or a second equipment calculation. In particular, installed range changes and
native tournament suppression remain reflected in the observation.

For a positive finite native input `u` and positive finite sanitized value `s`,
the excess is `max(0, log2(u) − log2(s))`. A lower-bound clamp does not create a
bonus. Both original consumers use a float carrier; a sanitized value that
becomes zero or infinity as a float is unsupported. Nonfinite or nonpositive
observations are unsupported and leave that projection at original behavior.
Read-only feedback is bounded to one private notice per 1,200 native game ticks
for the exact connected player session. Saved unsupported values are not reset.

## Exact original melee boundary

Output continuation applies to the original `Player.attack(Entity)` method's
two actual native hit calls: its primary `Entity.hurt` and its sweeping
`LivingEntity.hurt`, with the exact ordinary `DamageSource` class. The pinned
Epic Fight `PlayerPatch.attack` also calls `Player.attack`: it temporarily
installs an `EpicFightDamageSource`, which its source mixin substitutes even
though that subclass still uses the `PLAYER_ATTACK` damage type. This slice
explicitly excludes it and every custom source subclass. Epic Fight's separate
modifier/extra-damage calculation requires its own support and qualification.
This version does not claim output coverage of Epic Fight, projectiles, damage
pulses, or native spells. Those
paths retain their current output formulas, including techniques which already
read raw Strength and therefore must not receive a second multiplier.

The original attack code still decides admission, target, native attribute
value, cooldown, item callback, enchantment extras, critical hit, sweep,
knockback, native damage, weapon wear, food exhaustion, death, and rewards.
Required single-match wrappers observe the attribute read and the actual values
returned to this invocation. They never call a critical/event producer again.

The primary attribute component is the original cooled attack-attribute value
passed into `Item.getAttackDamageBonus`, multiplied by the actual critical
factor if the original critical branch runs. The item callback's own result and
the separate enchantment contribution remain in the original input remainder. The
sweep component uses this same attribute component, the actual native sweeping
ratio and the native sweep's later cooldown factor. Its flat one and other
native extras stay in the remainder. A negative or otherwise unrepresentable
decomposition is unsupported; no guessed strike replaces it.

For original total damage `d`, its observed attribute share `a`, and attribute
excess `e`, the output ratio is `(a × 2^e + (d − a)) / d`. The computation uses
logarithms so a large relative scale need not become an infinite intermediate
double. The existing shared normalizer applies this ratio with the defender's
durability once at its existing `LivingDamageEvent.Pre` HIGH-priority boundary.
It scales the then-current native amount, after the earlier native armor,
resistance, shielding, invulnerability and incoming-damage listeners have run.
Those original mechanics are not rerun or replaced. Later listeners remain able
to change the amount normally.

This boundary does not retain a decomposed ledger of every event listener's
changes. If a listener has already added `x` by the time the shared normalizer
runs, that addition is also multiplied by the relative ratio. An addition made
after this handler is not multiplied by it. Only the component split at the
original hurt input is known; it does not prove that every native or foreign
bonus remains numerically unchanged at final settlement. Nor does applying a
ratio after nonlinear native armor reproduce an unclamped raw hit replayed
through that armor formula. The fixture includes actual native armor and real
early/later additive listeners to expose this ordering. No additional flat
damage amount or all-spell multiplier is invented by this compatibility code.

## Invocation, damage and session ownership

An attack scope is synchronous and bound to the exact canonical connected
`ServerPlayer`, its original primary target, and the current policy revision.
Its hit scope is bound to the actual primary/sweep call and the exact native
player-attack source object. The original `LivingEntity.hurt` container is bound
before `CommonHooks.onEntityIncomingDamage` dispatches its listeners. Only the
matching real `LivingDamageEvent.Pre` container can consume that output once.

A listener's nested hit receives a distinct native container even when it uses
the same attacker, target and source. It cannot replace or consume the original
binding. Nested original attack scopes restore their caller in `finally`;
unqualified nested calls cannot inherit a witness. Canceled, rejected or thrown
invocations close the scope. Reusing a source after the original attack returns,
disconnecting/replacing the session, or changing and restoring the policy
cannot revive an older attack. No source UUID, persistent tag, XP receipt or
global encounter ledger is accepted as a substitute for this native call.
If the original attack entry or resolver actually observes an invalid canonical
session, awakening or policy, it retires every matching open invocation in the current synchronous
call chain before returning. Restoring eligibility later in the same attack
does not revive its sweeping branch or a suspended outer invocation. Entry must
perform this retirement even when the original nested attack is rejected before
creating a damage container or reaching a damage event.

MAX_HEALTH excess supplies the same shared combat-durability factor used by the
other owners. It changes neither the current native HP value nor any healing,
regeneration, armor, food, mana, injury, death or revival producer. As in the
existing NPC/monster normalizer, environmental damage without an actual living
attacker and administrative invulnerability-bypassing damage retain original
behavior. A finite float final-damage envelope, including underflow and overflow
projections, remains that of the existing `EvolutionCombatMath`; this is not a
new arbitrary-precision health pool.

## Qualification boundary

The source includes 15 numerical controls and seven policy controls. They cover
actual-range inputs, native modifier/suppression results, finite float limits,
primary/sweep component separation, huge equal relative scales, old schema and
optional-field round trips, explicit adoption, stale revisions and exact raw
quarantine. These are distinct from native runtime acceptance.

Seven native fixture journeys are included:

1. A real canonical survival player's original nonlethal basic strikes with the
   option absent and explicitly enabled, all three native attribute modifier
   operations, actual raw/sanitized observations, saved policy codec reopen,
   original HP loss and unchanged native progression/resource balances. A
   separate real armored hit records additions before and after the shared
   normalizer to establish the explicit relative-ordering boundary above.
2. Original falling critical and grounded sword sweep paths, a real enchanted
   sword's separate damage contribution, and the original final damage/health
   owner. The falling prerequisite comes from an actual original jump followed
   by native player ticks. The headless fixture records the original physics
   start/result, next velocity and collision-derived grounded state at the
   real player tick boundaries. On the next real tick it supplies that exact
   result to the original movement-packet handler as controlled client input.
   The handler must accept it unchanged and perform native fall accounting.
   This replaces the missing headless client packet producer; it does not run
   another physics tick or write velocity, grounded state or fall distance.
3. A real nested same-source/same-target hit during the original incoming
   callback, later source reuse, unscoped magic damage, incoming cancellation,
   and an observed disable/re-enable during the attack. The fixtures observe
   native events; they do not post replacement damage events.
4. Original native Vitality above its health representation, real attributed
   damage and final HP loss, unchanged environment damage, and an unsupported
   original Strength value retained with truthful status.
5. The actual original Epic Fight `PlayerPatch.attack` producer delegating to
   `Player.attack` with its own native source, positive real damage without the
   new output continuation, original source cleanup, and a later ordinary
   source receiving its own fresh projection. This is a negative ownership
   control, not acceptance of continued Epic Fight output or a paid skill route.
6. Temporary removal of the exact canonical UUID mapping in a real primary
   damage event, observation by the actual HIGH-priority resolver, restoration
   of that same map entry at NORMAL, and a real later sweep retaining native
   damage without reviving the old projection. A fresh ordinary attack afterward
   must admit its own continuation. This is a controlled in-flight
   eligibility regression, not a claim of full network reconnect coverage.
7. A nested original attack entered while that same player's canonical mapping
   is absent, against a genuinely invulnerable native target. Its real native
   attack event occurs, but no incoming/Pre damage event or health loss occurs.
   The map is restored before the outer HIGH resolver runs; both the suspended
   primary and its later native sweep must remain unextended. A later fresh
   ordinary attack must receive its own continuation.

The fixtures disclose controlled existing stats and equipment as prerequisites;
they do not claim those values were earned in the fixture. Players join through
the original PlayerList and connection loop. Test actors invoke real attack and
hurt entry points with disclosed inputs; no player tick, cooldown counter,
clock value, health-loss write, or outcome receipt is synthesized. The saved policy
case reopens the original policy codec from an actual temporary file within the
test world; it is not a full process-restart qualification. Test observations and
raw before/after damage are retained as NBT under `native-player-physical-proof`.

The frozen 15-path handoff and both lifetime corrections compiled in isolation;
all 42 focused and existing policy/combat compatibility JUnit cases passed
without skips or source changes. The integrated full-profile source then
compiled all three source sets and passed all 815 JUnit cases in 106 suites.
The first combined 97-case native process exited 137 before reaching the
physical cases and produced no final XML; it supplies no physical verdict.

A subsequent focused native process saved normally and produced actual results
for all seven physical cases: basic/armor/listener ordering, nested/source/policy
ownership, both session-invalidation cases, and the original Epic Fight source
exclusion passed. The Vitality and critical/sweep cases failed their setup
prerequisites. Preserved original NBT shows that Vitality 4056 produced exactly
`20 + 0.5 × 4056 = 2048` native maximum health. This was an observed value, not
evidence of the installed upper limit. A first fixture correction used Vitality
8152 and observed both raw and native health 4096, still without excess.

The critical failure retained 120 real player ticks, zero fall distance and the
same position after a jump requested at tick 70. The pinned connection tick
calls the original `ServerPlayer.doTick` and then restores its first accepted
position while awaiting client movement. `ServerPlayer.checkFallDamage` is
empty; the original movement handler calls `doCheckFallDamage` after accepting
input. The fixture correction therefore forwards the native physics result
through that actual handler as described above. Every observed/requested and
accepted sample is retained in the proof. The native critical event, real sweep
and their original damage/health assertions are unchanged. A fresh native run
with this movement correction passed six of seven cases, including the actual
critical/sweep journey. Only the health-range prerequisite remained failing.

The actual health range owner was then traced: pinned SLRDungeons
`HealthCeiling.raise` changes `RangedAttribute.maxValue` from 1024 to 1,000,000
at startup, as the preserved native log confirms. Its `engineMax` reads that
same installed field. SLR Forge's separate sanitizer extension applies only to
armor and armor toughness. No production range is changed by this feature.

The subsequent durability-only fixture reads the actual installed
`RangedAttribute.getMaxValue`. It discloses a requested raw health of twice that
value and derives initial Vitality as `(requestedRaw − 20) / 0.5`. Positive
finite native double and float carriers are required before setup proceeds;
the actual resulting sanitizer observation must still show excess. Its real
attributed incoming hit is one percent of the native health carrier, with
finite, positive, nonlethal and float-resolution prerequisites. The exact
observed damage/factor comparison is retained. Native HP is checked against
the raw float bits of the original subtraction `max(0F, beforeHP − damage)`,
and actual positive nonlethal HP loss is required. This preserves the native
float representation rather than treating a large HP balance as exact real
arithmetic. Saved proof includes the actual range, disclosed inputs, original
sanitizer results, settled damage and native health before/after.

The first focused native XML SHA-256 is
`4d152b65ff1911ea8c434d24d03dce6da1b4bc2e27efd982dc9bfdb6b8e1da48`.
Its complete original world was archived and every file checked on readback;
archive SHA-256 is
`2403f85da5b5c3c3a090665649b5237886d9e89793f14409b971d3d518221d7f`.
The installed-range correction subsequently compiled and reached actual native
execution. Six of the seven cases passed. In the remaining case, raw/native
health was 2,000,000/1,000,000; the real attributed input was 10,000, the native
Pre damage was 195.3125, the continued settled damage was 97.65625, and original
float HP became 999902.375. The factor-two comparison and exact positive,
nonlethal HP subtraction both passed. The later independent environmental
control, still `player.hurt(player.damageSources().generic(), 8)`, had no observed
Pre event, so its unchanged requirement of one actual settled native hit failed.
The subsequent unsupported-Strength assertion was not reached. The complete
third world was retained and verified on archive readback, SHA-256
`e1adce9af428023d6f0cefcd224583ce5d779aa8f58710f180e003f4e4610ce8`;
its original XML SHA-256 is
`c19bd323efb22cedd83dcdfb041168840dc3a344dd29a2cc31f3b9808471a27a`.

That missing event is not evidence of a physical-continuation failure or of
successful environmental settlement. The pinned native player damage method
posts Pre even when its post-mitigation value is zero. A bounded read-only
fixture trace now surrounds the one unchanged generic-8 call: it retains the
actual original invulnerability-check and incoming-event objects until the call
returns, records their final dispatch values, the native return, actual source
tags, lifecycle flags, original cooldown/spawn counters and HP before/after.
It neither posts damage events nor changes admission, the input, the source or
the positive settlement assertion.

That actual diagnostic run established the cause. The third player's original
`tickCount` was zero and `spawnInvulnerableTime` remained 60, despite the fixture
having observed 70 connection-loop player updates. It was canonical, alive,
in normal difficulty, outside dimension transfer, and without either native
invulnerable flag. The actual original invulnerability event returned false;
`ServerPlayer.hurt` then returned false before Incoming or Pre. The pinned
`ServerPlayer.tick` decrements spawn protection in the world entity loop.
The connection's separate `ServerPlayer.doTick` produces the player events the
fixture had counted, but does not expire that protection. The fixture had not
established entity-ticking readiness for its farthest actor. The complete diagnostic
world archive is retained with SHA-256
`883fa2eee98972eadb78b6cb7fdf940d251dbb3f222caf90a3cf74cc9e545b20`;
the exact original durability proof is
`96e39f9a3042292b4ef48128a7bcaf73b82b1072529c65d2e8204e16637feb27`.

The fixture correction now holds each actual actor's chunk through the original
forced-chunk owner and normal chunk load. It preserves preexisting forced
states and removes only its own tickets after restoring actors and blocks.
Verification waits for the original position to be entity-ticking, a positive
original entity tick counter, naturally expired original spawn protection, and
the existing 70 connection-loop observations. It does not invoke player ticks
or reset any protection, cooldown, movement or time field. Readiness and ticket
ownership are retained with the unchanged generic-8 admission trace.

The subsequent focused native run passed all seven cases on unchanged captured
source. The third actor now had 70 original entity ticks and naturally expired
spawn protection. The unchanged generic-8 call returned true, produced one real
Incoming and one Pre event, retained damage 8 before and after normalization,
and changed original health from 1,000,000 to 999,992. The unsupported original
Strength value remained preserved and its ordinary strike retained native
damage without an unsupported continuation. The positive attributed durability
comparison also retained the original 195.3125/97.65625 damage pair and exact
999902.375 float health result.

That passing XML has SHA-256
`c9991061c4525a73fd20f62baea4260f6f05d75e9083fbd203bd1eaa0a2a9760`;
the original durability NBT has SHA-256
`0413a6b8018b7bab69238c815abe6fe1f1eaaa8de21b1a9b6efb06d25ffe2479`.
Every original world file was checked after archival; the archive SHA-256 is
`b4a320e1ad9d86f7350a1ebb02dc2a2353a513793f9ae8e06e10a7ad2a9ca5c2`.
The earlier failed observations remain separate.

Published `a014329833cd3543e6a42cc2b2db99f71edbb358` independently passed all
815 unit cases and 97 native checkpoint cases in its hosted full profile,
including its seven physical cases. That earlier fixture source and the later
focused prerequisite correction retain distinct source manifests. The current
logistics/essence integration passes 856 units in 110 suites with production,
native-test and client-test compilation. A no-provider physical run, rendered
physical comparison and continued Epic Fight output remain separate gates.
