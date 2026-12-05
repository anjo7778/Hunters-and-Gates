# FERRY supported preparation and fresh-opening candidate

This is an unlaunched, one-file fixture correction against exact diagnostic source `d17238bbd54c6a75834b05249d135f6175f77d0e`. The original failed boarding remains a failure. Candidate `80ffc0f45a90187ec178e5febd05187f184dc074` has static source clearance from both the CI and native actor/support peers. Root's complete candidate-tree/launch review and the new runtime are separate, pending gates.

## Actual basis

The saved original report `c58fa852e3ba6a8fbd7f38257a61ff06aac4f57e` records passenger death during first-leg coastal-ferry boarding, with 47 completed checks. Its original selector saw a positive native door target. Context 2 later records a real native floor match at +2290.883 ms, first position send at +3754.092 ms, and actual server admission beginning at +3838.247 ms. That original guard returned false with door multiplier -1, followed by delivered server disembark, client Exit and native ID clearance. The multiplier at the floor-match instant was not captured. The last retained native wait still had 418300 ms remaining; this is not a native-wait timeout. The 24-second return pause was unreached.

The original FERRY path bypassed the rail supported-approach/fresh-opening preparation and directly requested ordinary final-door movement. Its local-native-riding branch stopped input while awaiting server acknowledgement. This candidate keeps that native branch and all native timing/authority behavior.

## Proposed behavior

A separate FERRY preparation is bound to the exact LocalPlayer and ClientLevel references, paid ticket, journey/leg and selected native vehicle/car/model/door box/world target. It uses the existing bounded planner and collision/support helpers to approach an actual full-supported MTR platform goal. At the actual goal it requests zero forward/jump input and ordinary crouch, verifies the held posture/support, and observes the same visible native vehicle's actual nonpositive multiplier. A missing or different vehicle cannot establish closure.

Only the unchanged full selector can release that preparation for a fresh positive opening of the same exact door. The actor must release crouch while still on the same full support before the original final-door input proceeds. Changed context/door, invalid support/release, loss of an eligible released door, native local attachment and existing cleanup reset the state. Transition reporting retains the last eight rows and logs the first eight; omitted transitions are counted.

The original rail boolean remains RAIL or METRO. All original rail/AIR helper bodies, paid journey/placement/leg sequence, nativeWait/timetable and total deadlines, 24-second return pause, native packet timer, production admission, room/reach/planner bounds, movement checks, capture gates, reopen/strict acceptance and cleanup behavior outside this new FERRY state remain unchanged.

## Verification and limits

The author checker and independent CI checker reconstruct the complete source forward and backward through all ten indexed edits and ten unified hunks. The protected original rail/AIR/native-wait suffix and ticket/placement/leg block are byte-identical. The unchanged planner is `c6efb9b63eae6a4a19d939bb70f09158f75ec603`; its radius, expansion/path limits and actual platform-goal conditions are unchanged.

These are exact source checks, not native behavior tests. Early physical native attachment still follows the original acknowledgement branch. The available path, time required to see a fresh opening, opening-to-packet margin, authoritative admission and complete round-trip efficacy remain pending the full original ferry job. No Java/native execution, original endpoint request, workflow launch or ref change was performed by this package.

`source-elements.json` is the sole active-source replacement map. The accompanying evidence map is additive documentation only; source copies under this evidence directory must never replace an integration tree. The root agent owns the complete wrapper/tree and launch. The isolated diagnostic's observation code is inherited; any later combined-source correction must separately select its accepted behavior delta.
