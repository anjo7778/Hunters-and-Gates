# Training terminal controls inside the active arena

Development continuation of paid-services checkpoint
`8300ece91e9183be5ad3861b84fd0ddb3056d879`.

## The broken interaction

The existing training owner moves a paying participant from the terminal into
the reserved combat room. In the original north-facing 48-by-48 training
center, that room's center is 659 squared blocks from the terminal, outside
the terminal's 24-block interaction radius. The previous network handler
therefore silently rejected the displayed Stop session action and subsequent
reads. The client remained in its pending state. Starting a scenario from a
later page also left the newly inserted Stop row above the retained offset.

The original automatic session completion and command-based stop still
existed. This defect concerned the advertised terminal control; it did not
remove every way to end training.

## Session access and visible controls

The network request handler now permits a participant's Training reads and
Stop session request from their active arena. `TrainingService.activeAt`
queries the original runtime session owner and requires the same living
player, facility and server level. A saved reservation without that actual
runtime session grants no access. The connection continues to supply player
identity.

The exception applies only to the Training section and its `read` and
`stop_training` verbs. Other purchases, installations, facilities and sections
retain the original proximity requirement. The original modern-world and
completed-facility guards apply to every request, including these session
controls. This is not unrestricted remote access when a facility becomes
unavailable.

While the participant has an active session at that facility, the Training
page contains its Stop row alone. Existing pagination therefore brings the
row into view even if practice began from a later page. Ending the session
returns the normal equipment choices. The original owner still charges the
session, contains targets, applies and removes gravity, records the outcome,
returns the participant to the safe exit and handles automatic completion.
No session registry, saved-data schema, rewards or gameplay clock is added.

## Replies and uncertain requests

Requests accepted by the existing packet budget but denied by location or
facility admission now receive an empty, bounded reply with the same request
ID and an explanation. They do not invoke a portal action. Original replay
and rate-limit rejection remain in place.

The client accepts only the latest unacknowledged request's exact reply for
the displayed facility, once. After ten seconds without an accepted reply,
reads and Refresh become available. The timeout ends the blocking wait; it
does not discard that request's eventual authoritative reply. Starting a
newer request permanently supersedes the previous reply, including when the
newer request also times out.

Paid actions and other mutations remain disabled after a timeout until a
matching read response reloads the authoritative state. An eventual reply to
the latest mutation can update the displayed result, but still requires that
read before another action. An eventual reply to the latest read satisfies
the requirement directly. The client does not resend a timed-out action:
its original payment or effect may already have completed. Unrelated,
superseded and duplicate replies cannot overwrite the current state or
remove the refresh requirement.

This timeout is a client interaction deadline using elapsed monotonic time.
It does not alter server ticks, native training duration, Living Time, travel
budgets, payment ownership or cooldowns. The packet layout is unchanged.

## Regression scope

The eleven request-state unit cases cover exact reply matching, one pending
request, deadline boundaries with and without a screen tick, manual recovery,
repeated read timeouts, eventual authoritative replies, rejected mutations,
permanent supersession, duplicate replies and signed monotonic timestamp
wraparound. The added late-reply assertions fail against the preceding
implementation, which cleared the only correlation ID at timeout.

Native cases call the same `CityTerminalNetwork.handle` method used by the
registered packet handler. They start original paid training from displayed
actions, observe its actual arena teleport beyond the normal interaction
range, and stop it through that boundary. They cover late-page visibility,
native wallet and target custody, gravity cleanup, replay rejection, unrelated
actors and requests, world/readiness admission, and a saved reservation
without a live session. Payload codec round trips check bounded replies.
A separate unavailable-terminal control exercises the same denial path with
the optional Hunter Society dependency absent; it cannot dereference an
unavailable wallet provider.

Fixture facilities, arena blocks and orphaned saved reservations are explicit
test setup. These cases do not establish rendered clicks, network packet
transport, naturally generated facility commissioning or a new-process world
rejoin. Original training lifecycle and broader combined-city acceptance
remain separate requirements.

Run from `addon` using the existing pinned dependencies:

```bash
./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel \
  test --tests com.huntersandgates.client.settings.CityTerminalRequestStateTest

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel -PgameTestFilter=trainingTerminal \
  runGameTestServer

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel -PgameTestFilter=physicalPracticeContains \
  runGameTestServer

./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  -PwithoutSociety=true --max-workers=2 --no-parallel \
  -PgameTestFilter=terminalNetworkUnavailable runGameTestServer
```

Preserve each original native report before another invocation. Draft review
and component evidence do not authorize a main merge, production release or
managed-world activation before the required combined acceptance. Existing
failed evidence and its original budgets remain unchanged.
