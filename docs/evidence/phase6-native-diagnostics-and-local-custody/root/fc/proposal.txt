# Proposed FERRY preparation correction for dbee10 — review only

Status: concrete source proposal, not implemented, not launched, no acceptance claim. Exact prospective baseline is controller 06401be5cef3dd683d76f5e42554ac73b7f3319e on dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c. The complete recovered episode is analyzed separately; no old failure cause is substituted.

## Intended behavior

Use the current origin visit's real closed-to-open transition. Ordinary approach may begin while the stopped, paid-itinerary native vehicle is actually closed, then continue through the first fully eligible opening. Once the actual body has reached the existing fully supported goal, completed actual crouched hold and standing release, it may request the existing ordinary forward input while that same opening remains currently eligible.

The change is to the sequencing of freshness evidence: “real same-door closure, first current opening, actual support and posture, original entry input” instead of requiring “first opening, approach/hold, later closure, another opening.” A closure observed before the passenger finishes approach is a genuine closed-state observation, not a fabricated one. It does not itself authorize boarding.

No new wall/native deadline, grace interval, distance, platform geometry, packet, target, native rider assignment, immunity or relocation is proposed.

## Source locations and state

Changes would be limited to FERRY code in walkIntoVehicle and FerryPreparation / guideFerryPreparation / closure/reset/report helpers. The rail/METRO and AIR selection, preparation, inner-floor input, native wait, original ticket/placement/leg sequence, native protocol hooks, NativeTimetableBound and NativeTimetableObservation stay exact. The full original nine-step ferry workflow, return pause, strict verifier, original collectors and action pins stay exact except separately reviewed diagnostic plumbing.

Retain the existing actor reference, ClientLevel reference, ticket, journey, leg, vehicle ID, car, model, native box and world target identity. Distinguish an exact preparation candidate from a currently eligible boarding door. A closed preparation candidate must never be inserted into the existing eligible-open doors list or treated as native admission.

A small visit state would record only:
- the existing exact preparation identity and goal/support/path;
- an actual negative/nonpositive multiplier observed for that same current origin visit;
- whether the original full client selector subsequently observed that exact door eligible;
- whether that current opening is still valid.

No timer or elapsed-age allowance is added. Existing monotonic observations may be logged as evidence only.

## Candidate and transition rules

1. Inspect the actual current native vehicle at the matching paid origin/destination/route while stopped. A separate FERRY-only preparation path may read the same real car poses, resource model/door box and existing RenderVehicleHelper.canOpenDoors platform result when the door target is closed. It uses the same distance/height bounds and the unchanged loaded BoardingApproachPath. There is no predicted future boat pose or invented door. The earlier sample19 closed-pose platform predicate was not recorded, so availability of this preparation candidate remains a future runtime condition.

2. Record closed evidence only from the actual same candidate's getDoorMultiplier()<=0, with the exact current stop/itinerary/door identity. Native_doors_open=false, motion, absence, or a different vehicle never count as closure. The closure witness may precede full body hold. Ordinary input moves only along the existing checked support path and never authorizes entering the native door in this branch.

3. Keep the original complete open-door selector byte-identical as the boarding eligibility gate: positive multiplier, stopped state, original native door checks, current origin/destination/route, actual model/car/box/platform, original distance/height constraints, and paid charter restriction where applicable. Record the real first eligibility transition only if the exact closed-prepared candidate matches a current member of that unchanged list. Transitional positive-multiplier/native-not-open readings may preserve a pending closed witness but cannot release or be labeled fully open.

4. Continue the existing ordinary support/path/recenter logic. Entry still requires actual current full body support, unchanged goal and pad, actual crouch/zero-input hold, followed by the existing actual standing release. At the moment of every entry-forward request, revalidate that the same native door remains in the original complete eligible list. A stored transition is not permission to walk through a now-closed door. The native floor match, delayed position packet, server guard, actual riding acknowledgement and strict journey validation continue to decide success.

5. The authorization belongs to one current stop visit, not a future schedule reservation. Revoke it on actual departure/motion, origin/destination/paid-route change, exact pose/door mismatch, actor/world/ticket/leg invalidation, lost support/pad, or lost current eligible release. An absent vehicle cannot stand in for a positive closure. If the first opening is missed, hold safely and expire that visit; do not pin the boat across its trip and demand another rotation. A later candidate must be supported by its own actual current closed/eligible observations and ordinary path, within the same original deadline.

6. Preserve exact-door retention while its current visit remains valid, preventing the prior per-callback candidate churn. When that visit actually ends, allow the ordinary candidate ordering to consider a different real current visit. This addresses the observed exclusion of B without assuming the actor can traverse the approximately 10.78m path during B's short opening. A missed or unobservable opportunity can still fail honestly; no special fallback accepts it.

## Evidence and review gates

Retain the existing bounded first-eight logs and last-eight report transitions, labeling actual observed closure, first eligible opening, supported readiness, standing release, revoked visit and ordinary entry distinctly. Do not convert an absent field or an expired visit into successful freshness. The passive original-call observer remains authoritative for actual native floor, packet, guard and Exit events; no added native reevaluation is needed for a diagnostic receipt.

Static peer review must verify the complete original selector, all non-FERRY source, original clocks/limits/ticket/actor state, support/segment/path predicates and original workflow are preserved. The hosted full original ferry task must still produce actual positive admission and full outbound/return/pause/reopen evidence; a successful static review or an available opening is not qualification.

## Why this is narrower than changing the timetable

The two inactive-at-entry sidings supply one fair rotation of 438,450 native milliseconds. dbee actually used A's first opening to prepare, then retained it while B's original eligible opening passed. A later same-A opening is not promised by the original bound. The proposal removes that controller-imposed extra-cycle dependency while retaining real freshness and every admission authority.

The exact closure-to-first-open and approach timings remain native outcomes. dbee's held-to-closure interval was about 1.713 seconds; it does not prove this proposal would have completed the original native position delay plus physical entry before closure. No unobserved pose, pickup, packet or safety margin is asserted. Runtime evidence is required.
