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
