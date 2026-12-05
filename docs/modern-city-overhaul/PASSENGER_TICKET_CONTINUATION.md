# Passenger-ticket continuation

Development increment based on city checkpoint
`be0789d47bab228e48a6327dac03c080e4b6b726`. This is terminal presentation work;
the modern-city overhaul and final combined acceptance remain incomplete.

## Player behavior

An active personal ticket now shows its current leg, transport mode, next stop,
departure address and boarding coordinates from the existing infrastructure
plan. A transfer uses the saved current route's origin rather than sending the
passenger back to the original
start of the itinerary. The existing game clock supplies the eligibility
countdown.

At another terminal, an unattached passenger can request the existing road
directions to that departure when road guidance supports the endpoints.
Attached passengers are not directed back to departure and are not offered
cancellation. A vehicle assignment is presented as an in-progress journey;
only a terminal ARRIVED record produces a recorded-arrival entry.

New boarding is offered at the current departure only when its facility,
transport provider, route and existing border-admission rules allow it. The
existing passport/policy denial is shown when border admission blocks boarding.
The button remains present during a future eligibility countdown so an already
open terminal can be used when that time is reached. The service rechecks the
ticket and clock when the action is submitted. A missing or mismatched route
does not advertise a boarding point or directions.

The travel section also shows the player's three most recent completed or
cancelled personal tickets, ordered by completion time and ticket identity.
Another actor's tickets and freight or emergency tickets do not enter this
history. Active non-personal workflows retain their existing rows.

When a destination list shrinks, the quote window is clamped to the actual
filtered page before creating off-page placeholders. The five-row page and
16,384-row network limit remain unchanged.

## Authoritative owners

`CityPassengerTicketRows` reads the existing `TransportState.Trip` and
`TransportState.Route` records. `CityTerminalPortal` resolves existing
infrastructure and native boarding stops, then dispatches the same `board`,
`cancel_ticket` and `navigate` actions as before. No new save schema, ticket,
wallet, clock, transport registration or arrival path is introduced.

Physical boarding, collision checks, route readiness, native movement,
interruptions, transfers and actual arrival still belong to their original
services. Cancellation and unused-fare settlement still use the original
account. This increment does not repair the separately owned PR218 transport
or resource failures and does not activate a development preview.

## Focused validation

The regression class `CityPassengerTicketRowsTest` covers transfer continuation,
real `TransportCodec` round-trips, unchanged progress and money during repeated
reads, interrupted attachment, missing/mismatched routes, materialized-ticket
actions, future departures, history ownership/order and stale pagination.

Run from `addon`, after obtaining the original pinned dependencies:

```bash
./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel \
  test --tests com.huntersandgates.city.ui.CityPassengerTicketRowsTest
```

Then run the existing transport/codec unit tests and build gates. The original
rendered road and native transit journey fixtures must still verify purchase,
ordinary boarding, movement, arrival, wallet conservation and real world
save/reopen on the final accepted combined source. Unit codec round-trips are
not native world-rejoin evidence. Passing this scoped regression class does
not certify the entire city or replace any mandatory acceptance gate.

`NativeSocietyPassengerTicketGameTests` additionally exercises the real
terminal handler against the existing disposable native Society fixture:
current-transfer resolution, unchanged native wallet/player position,
actor-private personal history and stale-page quote evaluation. Its seeded
tickets and completed-leg records are projection inputs, not paid-purchase or
physical-journey evidence. All three cases share one literal method prefix for
the existing diagnostic filter:

```bash
./gradlew --no-daemon -PfullPackRuntime=true -PtransportRuntime=true \
  --max-workers=2 --no-parallel -PgameTestFilter=passengerTicketProjection \
  runGameTestServer
```

Preserve the original result XML and logs before another native invocation.
An explicitly filtered run is scoped diagnostic evidence; it does not replace
unfiltered combined acceptance.
