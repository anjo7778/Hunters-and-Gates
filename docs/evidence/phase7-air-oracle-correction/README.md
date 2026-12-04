# Narrow AIR historical-fleet oracle correction

This proposed four-file patch applies only the previously reviewed upstream AIR validator/signature/test correction. Base commit: `5e8cc6f790ff75c374fdba2b1b329b8e72457bc5`, tree `800085228ac7e2e1703a5897ba0f195326a13463`. It preserves the approved 120-minute fixture / 123-minute process / 135-minute CI limits, all existing AIR/native wait bounds, and the supplemental airport capture. The preparer has not applied this patch to the active checkout.

## Direct original evidence

In original PR193 source `7601a7ccb14a9cfb22bfa9ae116a8c6868fb6660`, the paid public A320 body `267448094426407720` completed its trip and alighted at server tick 43734. The same body is present in charter-availability snapshots with zero-based indices 0 through 28. It is first absent at index 29 (the 30th observation), server tick 46852, native clock 1796321102082, and remains absent from all **243** later snapshots and the final full fleet. The two component schedules remain the original schedules. Its original siding retains another original A320 body.

These are complete managed server-side pool observations: the observer checks each original siding's recorded pool size against `nativeSiding.iterateVehicles`, revalidates schedules, and records all observed pool members. The evidence is not based on client visibility. `retirement-evidence.json` retains all 272 membership observations, exact transition fleets, source/input hashes, and the full final snapshot.

The run never reached final save or reopen. The evidence proves the historical body left the managed pool during later gameplay, before the planned save. It does not prove a final save/reopen outcome or a specific internal disposal cause.

## Exact correction and preserved checks

`verify_air_timetable.validate` no longer takes the later saved fleet as an argument or requires the historical boarded body to remain in it. `verify_modern_journeys.validate_journeys` keeps that historical membership requirement for every **non-FLIGHT** mode. AIR is instead authenticated by its actual recorded boarding fleet, native rider witness, original route/model/platforms, native alighting body and destination, immutable timetable, original maximum-two capacity, and sole active siding. All those predicates remain.

The foundation's exact final-save versus reopened-fleet comparison remains unchanged. Fare, movement, altitude, countries, tickets, charter binding, personal aircraft and reopen requirements remain unchanged. No production source, gate/shrine logic, waiting pose, terrain, or gameplay change is included. This does not turn the historical failed normal run into a pass.

## Meaningful offline proof

On this exact approved-budget base, the added synthetic retirement regression **fails before** at the original saved-fleet membership assertion. With only the proposed correction, **57** tests across AIR timetable, modern journeys and foundation evidence pass. Added controls allow a completed AIR identity to retire while still rejecting missing/substituted native boarding evidence, wrong alighting identity, and missing saved train identity. Existing controls retain route/model/capacity/stall/deadline protections and exact saved/reopened fleet equality. The approved full-normal constants and their newly added negative controls are retained.

The complete original public-flight AIR receipt also passes the candidate's standalone AIR validator, without inventing a final saved fleet. This is a scoped receipt replay, not a successful full fixture or native gameplay run.

The patch and four exact before/after files are retained with SHA256 values in `review.json` and `preparation.json`. Raw expected-failure and passing logs, runtime input hashes, and assertion inventory are retained. The earlier cf5-base proof is preserved separately under `pre-approved-budget-rebase/`. All active checkout files remain untouched by this preparation.
