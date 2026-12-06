# JV1 actual current-visit failure analysis

**Finding:** JV1 captured the precise fixture classification gap that led to its metro leg1 height failure. The current fleet row matched the itinerary and was stationary with door multiplier `1.0`, but its original `checkCanOpenDoors()` call returned false. The eligible-open scan rejected it; the preparation scan independently rejected its positive multiplier. With neither kind of current candidate, reconciliation reset the owned approach while the passenger was on its stored lower path segment. This establishes the executed branch, not the missing current vehicle identity or a guaranteed counterfactual boarding result.

## Bound original and outcome

- Actual source `91f54766fb9a1f56582fb7d42d179747603873be`, exact Transit body `2824b62d6e7771bae2fde96ce0e8d3b32f73e105`; run47607612953/job145949715242, push attempt1.
- Untouched original log `264b62a5b8a9fab83bd7bb32f6172ef0a8a972cb`,2,735,444bytes, SHA256 `4d6b8aa59cf883c6aecaf52144dd66acebdadb78c7c07f350c5f77d1feef3311`; root custody `cc198703dd5554143377b7e7e05499f194a4eb4e` records one original endpoint and complete unchanged readback.
- Terminal `72591af4b801858720b6806674109a50783302fb` and source binding `288805f9518094905d9118ad2f29b7118353a3c6` agree: run/job failure, native step7 success, strict8 failure, collection9/upload10 success. Step7 process completion is not workload acceptance.
- Log7076–7082 identifies `platform_height_lost` at `walk through the actual native open doors for metro_transfer leg 1`. It is the explicit disposable-observer height assertion, not a watchdog TOTAL/STEP termination. Strict verifier7272 says the modern-world run did not finish successfully; its compound source line does not establish a schema-only failure.

## Exact current callback

The original packet occupies log6999–7074. All66 ASCII fragments were concatenated in order and the joined payload parsed once. Raw literal `da13d1f06e04c2a76da8cb2dead6b64c70057ebd`, outer `9af32e3fff23b550615c310ce0b0998935e1ca40`, joined `5452d9d7cc03afb5dcabee80611544613bdf6520`, offset/hash binding `77dcb46c310f6beb8d6f3e5c41ccb3e63289d38e` preserve every raw encoded value.

| Boundary | Actual evidence | Source consequence |
|---|---|---|
| Entry | sequence2014; owner and7-node path present; context=true, screen=false; path index3/from `[288.5,84,-190.5]` toward `[287.5,84,-190.5]`, final goal `[285.5,85,-191.5]`; height-changing=true, entering=false, prepared=null | This callback began with an owned ordinary approach. Stored `released` is path-posture release, not native entry. |
| Main fleet | one row; origin/destination/route=true; multiplier `1.0`, moving=false, permission=false, open=false | Source881's original lazy conjunction reaches and receives the false permission result. |
| Preparation fleet | scope/context/thread and itinerary pass; separate moving=false and multiplier `1.0`; `itinerary_motion_multiplier_gate`; resources_seen0 | Source1508 rejects the nonpositive-multiplier test. No resource/door candidate was attempted within this trace. |
| Reconcile | owner_absent=false; context=true; scan_context=true; owner_changed=false; current_absent=true; no_open_same_door=true | Source1547–49 takes the final original conjunct and resets the owner in sequence2014. |
| Selection/handler | open count0, selectednull before/after restriction; no restriction entered; valid scan but owner absent; `no_candidate`, handled=false | Source1555–58 returns false. This is the actual height-branch discriminator. |
| Height | trigger tick38316 at `[288.3701568617578,84,-190.5]`; anchor `[290.5,85,-190.5]`; forward/jumpfalse, crouchkeytrue | Source991–1008 clears/stops the path and evaluates `84 < 85-.65`, then captures the original trigger. |

All current errors, row omissions, callback exclusions and saturation flags are zero/false. The single current fleet row contains **no `original_vehicle_id`**. This must remain unobserved even though nearby independent samples show one visible vehicle. Its next-route keys are absent because the this-route comparison succeeded; they are not false returns. No context, actor, screen or scan-owner mismatch caused the recorded reset. [Joined payload `/facts`, `/fleet`, and original source spans in `5171e4c690ceb228d9ca469d028bb3ede5acd239`.]

## Prior input and independent later observations

First guide sequence1995 was preparation-only and returned `release_posture=false`. Latest guide2013 was also preparation-only and returned `ordinary_path_input=false`; this label means ordinary movement was requested. Neither is a current2014 guide result. The retained latest reset is current2014. All three summary capture flags are `["0",false,false,false]`.

Original first-per-phase records show: tick38297 selected native door and firm platform support; tick38299 ordinary forward input; tick38312 airborne input atY84.53584062504456. The separate boarding sample at client38314/server38313 shows the client already atY84 while forward was still true; its server fleet multiplier remained−1. The height-trigger packet then captures its own later client operands. These source clocks and observations are not one atomic sample.

The failure-consumption row7075 is later again: client38318/server38317/nativeMillis1796532947403. Its copied `trigger_client` exactly matches tick38316. It shows native vehicle `2270530922272407259` in a separate visible/server sample with multiplier1. This supports nearby continuity as context, but cannot retroactively supply current packet fleet-row identity or geometry.

International and return itineraries reached their arrival/completion milestones before metro selection. Their walk-marker→arrival-marker spans were 416.801959600s and 741.497857000s, respectively; these include their intervening journey work and are not boarding-wait durations. Metro walk marker→failure was 100.803009800s. This run neither repeats the earlier71df international failure location nor demonstrates a75-minute total-budget failure. [Exact marker spans in the literal packet.]

## Narrow supported correction to prepare

Root authorized preparation on canonical Transit `119961b5e91bf9f214569ef95bcdb0183ae30da0`. The minimal domain is **continuation of an already-owned physical approach** through the observed permission-denied classification gap:

1. Capture the false result of the original lazy `checkCanOpenDoors()` evaluation at its existing point, without another permission query.
2. Keep the original nonpositive closed-candidate path intact. For the extension, require an explicitly positive result from the one existing preparation multiplier read, stationary matching itinerary and an existing context-valid owner.
3. Reuse the current native resource/model/cache and loaded-support checks. Only exact vehicle/car/model/AABB/target equivalence may populate `scan.current` for the positive denied state. It must never populate `scan.nearest`, create a new owner or choose a different doorway.
4. Preserve the original eligible-open list, local/server admission, `leg.vehicle`/entry flags, same-body closure and fresh-opening checks, all ordinary support/crouch/input protections, clocks, timetable, limits and actors. Positive multiplier with denied permission is not a positive closure observation or entry permission.

This addresses the demonstrated partition in fixture approach classification. It does **not** prove that the unobserved current body/geometry would have satisfied the prospective continuation guard, why native permission was false, how long it would remain false, or that the complete workload would pass. The earlier71df cause remains unproved. Native's saved installed material does not bind this permission method's implementation; upstream commentary must not replace installed evidence.

The full artifact report is not required to identify this executed branch or prepare that guarded correction. Root may separately recover it for broader whole-report evidence; no ZIP/original endpoint is requested by this analysis.

## Reproducibility and action boundary

The accompanying124-check proof binds complete original/source/custody identities, actual terminal steps, raw log offsets, all13 frozen source spans, ordered fragments, exact current/prior field values and the source predicate replay. It consumes already-decoded packet objects and performs no report-parser factory, native process or original request. No Java source edit, launch, ref or gameplay repair validation occurs in this analysis.
