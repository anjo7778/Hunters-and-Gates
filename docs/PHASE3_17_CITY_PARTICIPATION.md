# Phase 3.17 — optional city participation

This isolated branch extends the physical-history integration candidate
(PR #81, `5d95d321cff5afc3ba57678acf9310b911543d98`).
The original branch remains unchanged while its native verification runs.

## Implemented actions

Two additional voluntary, private objectives are exposed through Society
News and `/hunterstory city accept|work|abandon <civilian_aid|reconstruction>
<source UUID>`. Existing private story journals also retain these records.

**Civilian emergency treatment.** The authenticated player accepts an
actual public city incident. At its assigned commissioned public hospital,
the server selects an existing injured, arrived civilian from that
incident's affected list. The actual original loaded living villager must
match the native saved civilian, be within eight blocks and line of sight,
and satisfy the existing recovery deadline. The player pays eight native
gold to the existing clinic; the same civilian treatment routine restores
health, with actual health readback. Neither the patient's own wallet nor
the public treasury pays. Failed treatment rolls back its changes and
refunds the native debit. Sheltered people remain sheltered, and their
ordinary incident/recovery owners continue unchanged. This is a verified
medical aid contribution, not a claim that the player personally extracted
a civilian from danger or completed the whole evacuation.

**Reconstruction contribution.** Accept a retained original-block repair
job whose current damaged position is genuinely loaded air. The observed
repair need becomes a historical context, not a completion. Visit the
current block within eight blocks after the existing native eligibility
cycle. The server chooses the exact saved block state and current job
cursor, rechecks the original ready public property, safe physical space
and workshop funding capacity. One native gold from the player funds one
successful native original-block restoration, advances the existing job,
credits its workshop and records external inflow. Failed work refunds the
debit. Private/rented/locked properties, replacement blocks, inventories,
fluids, unloaded areas and occupied cells are not eligible. The
ordinary public-funded repair path remains available.

The private completion event is preflighted before work and retained
only after the actual paid native contribution. No client supplies a
target civilian identity, block type/state, cost, proof or success flag.
All requests require healthy existing history/geography/city records, an
active awakened Hunter, civic authorization and noncreative play. The
previous monster survey endpoint cannot complete these objectives.
No additional XP, loot, native rescue achievement or bonus gold is
granted. Existing native payments and work remain authoritative if a
history capture fails; such failures report an archive gap.

## Verification

The preceding city-history head's hosted history rules run
[46969659942](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/46969659942)
passed. Its full addon job is separate from this candidate.

Added CityWorkSmoke to the independent Java 21 workflow: exact context
types, explicit acceptance, no early credit, actor isolation, abandonment,
private completion and reload. Added native city fixtures for actual
sponsored health improvement, preserved evacuation status, exact wallet
and provider conservation, real original-block restoration, occupied-space
refund and replay rejection. These new tests are authored, not executed.
Native fixture inputs are explicitly disposable, not evidence of a real
played crisis. Local Git checkout is blocked by DNS resolution of github.com.

Direct player extraction/transport rescue and complete incident-to-repair
causal attribution are not introduced by these two contributions.
The Phase 4 modern journeys/absent-Society upstream acceptance failures
remain. Full combined compilation, native live behavior, rendered UI and
release verification are mandatory. No main merge, release/version change
or managed pack activation.

## Direct emergency evacuation contribution

The optional city objectives now include CIVILIAN_RESCUE. A player accepts
an actual archived city emergency during its evacuation stage. At the
incident scene, the existing native dispatcher can book one real affected
living, nearby, visible civilian through its ordinary emergency travel
method. The player must be within eight blocks of the civilian and within
64 blocks of the scene. A civilian already traveling, sheltered, assigned
to another active incident, or lacking a safe commissioned public destination
is excluded. Injured evacuees go to the existing assigned hospital, others
to the existing assigned shelter. No second ticket, teleport, new transport
scheduler, forced route or player fee is introduced.

The private dispatch record binds the accepting player, civilian identity,
exact native ticket and a deterministic identity for its assigned
destination. Booking alone is not completion. Confirm arrival requires the
same native ticket's ARRIVED status, exact emergency purpose and civilian,
the original civilian's current recorded location, no pending trip,
a living original loaded body at that ready public facility and the player
physically nearby with line of sight. This is player-initiated evacuation
with in-person safe-arrival confirmation, not a claim of continuous physical
escort, player carrying, or rescuing every resident. Native offscreen
travel rules are not changed. If the civilian moves away or the retained
ticket expires/cancels, confirmation is no longer possible; the player can
abandon tracking. Abandonment never cancels an existing emergency journey.
Only the original accepting player can confirm their dispatch. No extra
XP, payment, loot, civic rescue achievement or native clearance is created.

Society News supplies the available rescue, Dispatch evacuee, Confirm
arrival and Abandon objective actions. The same authenticated command
endpoint accepts civilian_rescue. The shared journal includes DISPATCHED
status and allows abandoning a retained record even if its incident is no
longer accessible.

Added CityRescueSmoke to independent history rules: no pre-acceptance or
pre-dispatch completion, exact ticket/civilian/destination binding, wrong
actor rejection, private dispatch across codec reload, replay and
abandonment. Added a native city fixture that books through the real
emergency transport owner, refuses arrival at the source, checks the
native arrival predicate at the explicit disposable destination position,
and verifies the city owner's shelter state and in-person confirmation.
The fixture explicitly relocates its test body to exercise the arrival
predicate; it does not prove a traversed walking route. All new tests
are authored, not yet verified. Actual native routing, rendered
interaction, world save/reopen and combined branch acceptance remain
required. No published version, pack pin or main merge.
