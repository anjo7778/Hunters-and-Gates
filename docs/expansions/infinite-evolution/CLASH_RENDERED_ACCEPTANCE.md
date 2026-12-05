# Rendered acceptance for local clash feedback

This isolated client profile exercises the original paid combat and rendering
path. It is test-only source and is excluded from the production addon JAR.
Published `a014329833cd3543e6a42cc2b2db99f71edbb358` passed all seven actual
rendered cases and the independent original-source/framebuffer verifier.
The limits below remain explicit; this is not whole-client performance or
human visual approval.

## Actual producer and observation path

The profile creates a fresh integrated survival world, waits for the original
Society bootstrap, and uses one connected player and a separate original
managed Hunter for each case. A normal client attack reaches the server and
must cause uncancelled native damage and original hostility before preparation
continues. Both combatants then enter their original paid cast admissions:
`HunterAbilityRegistry.cast` for the player's Fire projectile and
`PowerEngine.castNpc` for the managed Hunter's Ice projectile. Observations
require one original committed receipt per actor, the exact mana/fatigue debit,
the native skill counter increment, and the original paid lease on each
projectile. Ordinary native ticks must produce the clash and conserve both
remaining impact budgets.

The test never constructs a feedback payload or invokes a Timeline. Test-only
mixins observe the existing production receive, camera and perimeter callbacks.
The received event must identify the exact original projectile pair. Camera
observations also retain the actual NeoForge render event object, measure only
the production method's angle changes, and assert that player look and position
remain unchanged during that method.

For four frames per case, the observer flushes preceding GUI work, captures the
actual framebuffer, lets the production perimeter method run, flushes that
draw, and captures the framebuffer again. Nothing in the test draws the
perimeter. The resulting paired PNGs distinguish this method's pixels from
other HUD, camera and combat presentation. At most four before/after images are
held at a time; file encoding occurs after the finite effect has settled.

The final death control requires the real stronger Ice residual to hit and
kill the vulnerable player. A separate read-only scope around the original
projectile-flight method links the uncancelled damage event to that exact
residual, so an unrelated NPC attack cannot satisfy the case.

## Cases and disclosed prerequisites

| Case | Camera / perimeter setting | Required observation |
| --- | --- | --- |
| Fresh defaults | 0 / 0 | Preference file remains absent; real event produces no camera or perimeter delta |
| Camera only | 100 / 0 | Actual bounded camera offsets; unchanged paired pixels |
| Perimeter only | 0 / 100 | Unchanged camera; one or two narrow perimeter frames |
| Both enabled | 100 / 100 | Both actual effects, bounded amplitudes and finite expiry |
| Native menu | 100 / 100 | A real ChatScreen cancels an effect already observed on the camera |
| Native pause | 100 / 100 | A real PauseScreen and paused client cancel pending camera motion |
| Native death | 100 / 100 | The real paid residual causes native death; the dead-player camera has no remaining offset |

Afterward, the original registered client commands select independent 25/40
preferences. The test saves and disconnects normally, reopens the same saved
world, checks the same player UUID and settings file, and requires the original
world clock to advance through native play. The original `feedback off` command
must then persist both zeroes before the final normal save and shutdown.

The controlled world has a disclosed flat seed, a supported platform, quiet
native gamerules, and disabled emergency quests. The native player has a
controlled Fighter awakening, E rank, Fire family, and sufficient real mana.
Each original managed Ice Mage has level one and explicit native profile
prerequisites. Its AI is held only during preparation and enabled before the
actual cast. Teleport acknowledgements finish before capture; neither actor is
repositioned during the original flight. The death case explicitly starts with
player health one, reduced player Intelligence, and a stronger original Ice
profile before either paid cast. Only that final actor also receives the
disclosed native Intelligence prerequisite `int = 24` before world entry,
aggression, or payment. The pinned original spell consumer reads that field;
Society awakening power does not supply it. This value is a controlled fixture
endowment, not an earned or randomly initialized stat. The other six actors
retain their existing prerequisites. The source receipts, original identities,
native Intelligence, actual projectile impacts, and player health at cast entry
and after both casts are retained before the death prerequisite is checked.
This does not claim survival acquisition of those prerequisites or a measured
balance outcome.

The exact `0ce470e` hosted artifact reached all six preceding rendered cases,
then failed the final Ice-residue prerequisite. The client caught its assertion
and shut down normally, so a successful Gradle launch step did not establish
acceptance: the independent verifier correctly rejected the original failed
result. No native death or complete seven-case rendered acceptance is claimed
from that run. The fixture correction retains health one, one paid source pair,
actual impact conservation, native residual flight, and native death; the
independent verifier is unchanged.

The exact `4a5a9e6` and `a1f0c2c` originals then confirmed the native Intelligence
prerequisite, one paid source pair, Fire impact 6.65, Ice impact 8.184337 and
player health one. Both failed before any clash or feedback packet, with the
original log reporting the controlled Hunter killed the player. The source
audit found a competing original Mage basic attack at the eight-block launch
distance. That attack has its own cadence and directly applies native mob
damage; it does not share the paid spell's cooldown. This attribution is a
source-supported inference because those failed artifacts did not capture the
actual damage event's type and caller.

The final case now discloses a five-block launch separation. After the original
teleport acknowledgement and preparation, it enables native AI and waits at
most twelve genuine game ticks for the original Hunter movement owner to
select `RETREAT`. The exact original intent, its target and unexpired commitment,
both current bodies, distance below seven, line of sight, acknowledgement and
actual body/game tick advancement must all be observed before either payment.
The observation and the single pair of paid casts share one server invocation.
The fixture never writes that intent or its movement timers, and never calls
the native movement handler itself. The prior six cases retain their original
setup and flow. No body is repositioned during paid flight.

The final case also retains up to twelve read-only incoming/applied/death
observations, including the actual native damage type, causing/direct bodies,
positions, original movement state, bounded native caller stack and current
projectile identities, flight scope, clash counts and remaining impacts. These
diagnostics run before the existing residual-death assertion. They do not
cancel damage, change health, suppress another native attack or supply a death
receipt. This revised geometry passed in the later exact-source run recorded below.

The actual `a014329` client passed all seven paid source pairs: fourteen native
casts, their original mana/fatigue costs, fifty-six paired framebuffer PNGs,
and ten positive perimeter frames. The actual menu, pause, paid residual death,
normal expiry and original preference save/rejoin assertions passed. The
unchanged independent verifier passed in
[the exact hosted job](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47494936860/job/145595796547)
and again against its downloaded originals. The original artifact ZIP has
SHA-256 `3a0c7d9eab864db495676450f96f34d4908d8be6fb802193176de621e5e7cc85`.
Five representative original frames were also visually inspected for the
combined and interruption cases; that inspection neither measures performance
nor substitutes for the exact paired-pixel checks on all fifty-six PNGs.

## Independent artifact checks

`tools/verify_native_clash_feedback_client.py` requires a successful original
result and the expected exact source commit. It independently checks:

- Exact actor, profile, cast, session and projectile identities, native resource
  debits, impact conservation, and the original finite flight window.
- The derived packet UUID using Java's signed UUID ordering, the original
  dimension, bounded range and intensity, and rejection of reused receipts,
  projectiles or frame files across cases.
- Actual camera bounds, player-state preservation, default-off behavior,
  normal expiry, and the observed menu, pause and residual-death contexts.
- Each local PNG's SHA-256 and bounded dimensions, every changed pixel, the
  narrow perimeter, the original dark tint and bounded alpha blend, at most two
  positive frames, and the finite presentation window.
- Original player identity and preference persistence across native world
  reopening, with genuine native clock advancement afterward.

The reader has twenty synthetic positive/rejection controls. Their handcrafted
receipts and images qualify only the reader. They are not gameplay evidence.
The real client result, original log and paired framebuffer images must be
retained together and pass the independent reader before qualification is
reported.

## Running the isolated profile

Use the existing hash-pinned full-pack runtime and Java 21. From `addon`, run
the new `runClashFeedbackClient` task in a fresh dedicated game directory with
the source commit supplied by the normal CI `GITHUB_SHA` environment variable.
For a source-bound local run, supply that same exact commit value explicitly.
The default task directory is `addon/build/clash-feedback-client-world`.

```sh
./gradlew --no-daemon --max-workers=2 -Dorg.gradle.parallel=false \
  -PfullPackRuntime=true :runClashFeedbackClient
```

The evidence directory is
`addon/build/clash-feedback-client-world/clash-feedback-client-evidence`.
From the repository root, verify it with:

```sh
python tools/verify_native_clash_feedback_client.py \
  addon/build/clash-feedback-client-world/clash-feedback-client-evidence \
  --expected-source "$GITHUB_SHA"
```

The existing independent watchdog bounds both total runtime and stalled steps.
A rerun needs a new isolated game directory because the default-file case
intentionally rejects an existing preference file. Never erase a user's
ordinary configuration to satisfy this prerequisite.

## Limits of the claim

This profile measures the actual native camera method and paired framebuffer
changes. It does not establish human visual approval, whole-client frame-time
cost, server crowd performance, process-restart persistence, every visibility
negative, or immediate queue cancellation during an active disconnect. The
rejoin occurs after each observed effect has expired. Those limits remain
explicit even after this profile passes; numeric timeline and native transport
tests provide separate evidence for their own assertions.
