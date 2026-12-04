# Rail admission and approach observations

This is an observation-only, three-file descendant of the actual `0f659e43d14039fa69ce98bfdcc2752faecd570e` diagnostic source, tree `e6fb5c083fe264e3ea1f6c6e157adfec3a6d5ce3`. It changes client-test instrumentation only. It is not a boarding, route, movement, authority, or timing correction, and it has not been compiled or executed in Minecraft at this checkpoint.

The original `0f659` Metro record establishes a real position update, a grouped `MtrTicketGuard` refusal, a delivered client Exit, and a native stop that clears the local rider. It does not identify the individual failed admission operand. The original controller also spent 134 client ticks between selecting the current door and reporting local native entry, but retained no complete returned path or invalidation history. Those are the two gaps addressed here.

## Actual admission values

Eighteen `WrapOperation` sites capture only values returned by original calls inside `allowPacket`. Each wrapper calls its original exactly once with the same receiver and arguments, then returns the same value. Original exceptions remain on their original path. The existing `WrapMethod` scopes capture to the original invocation and restores the previous `ThreadLocal` context in `finally`, including nested unarmed calls and terminal closure.

The values cover the original clock, Stop/Platform presence, route availability, departure cycle, readiness, distance, native current/next platform and route IDs, door multiplier, and the original expected platform/route IDs. Optional wrappers retain presence only; they do not call getters on the returned objects. Native signed 64-bit identifiers and clock values are strings. Each map retains at most 24 keys, while this source has 18 distinct keys.

The existing `allow_packet_return` event receives `evaluated_operands`, `operand_order`, availability and omission fields. There are no additional per-operand protocol events. A missing key remains **uncaptured**: short-circuiting, a prior exception, or an observer problem may prevent capture. It must not be interpreted as false. In particular, a missing Stop bypasses its Platform resolution, and a matching current route bypasses the next-route getter and second expected-route computation.

The selected constant-pool owners, descriptors, invocation counts and ordinals were checked against the original retained compiled addon class. The relevant production source is byte-identical in the actual `0f659` tree. The pinned MixinExtras annotation was also checked for its `require` and `allow` parameters. This is a static target proof, not a successful Mixin application claim.

## Actual guide branches and returned plans

Eleven added controller calls observe the actual branch taken, the held body and path, current waypoint index, and the existing computed support flags. They do not repeat collision, support, world, readiness, native clock, or authority queries. All eight existing invalidation sites are named; labels for compound conditions remain compound. The actual planner return, consumed waypoint and ordinary path input are also observed.

The guide uses a separate finite buffer so repeated input cannot displace packet/refusal/exit events from the existing protocol ring:

| Item | Bound and meaning |
| --- | --- |
| Protocol history | Original first 16 and last 80 events; unchanged |
| Guide contexts | Latest three armed actor/ticket/vehicle contexts |
| Guide transition states | First two and last six, plus one latest observation and one latest nonnull-body observation per retained context |
| Repeated input | Same phase, waypoint and path identity coalesce; observation count and latest nonnull-body row still update |
| Returned plans | First and most recently returned plan; each retains its **first** at most 32 nodes, original size and truncation flag |
| Invalidations | At most 16 fixed-label counters per guide context |
| Combined serialized observer | Original 128 KiB limit; unchanged |

The separately retained nonnull-body row keeps its own observed time, phase and waypoint index when a later no-eligible-door branch supplies no body. It must not be presented as a fresh body sample at that later branch. Intermediate states/plans and older guide contexts can be omitted. The output reports those limits explicitly. None of these records is a complete motion trace, a new native admission validation, or a replacement for the original server rider acknowledgment.

## Preserved execution

Removing only the new observer calls/helper and two formatting-only brace expansions restores the complete original journey file byte for byte. All three files pass exact patch forward/reverse checks. The existing packet, native-write, dispatch, actor-scope, refusal, exit, protocol-ring and original result-publication methods are otherwise retained unchanged. The inherited property, MTR profile/version and terminal-only serialization gates remain unchanged.

The separate guide storage remains inside the existing whole-output cap. Two independent Python sizing controls extend the actual 74-event original trace with all 18 operand values on its six admission returns and full bounded guide buffers. The refreshed author and independent client controls, including the separately retained nonnull-body row, produce 111,615 and 114,092 bytes. These are static size controls, not Gson execution or a guarantee for every possible future trace. If the unchanged cap is exceeded, the observer emits its explicit unavailable/cap summary; it does not turn the original journey failure into success or change the journey's result.

Passive `System.nanoTime` values order observations only and never govern movement or native work. Instrumented calls add bounded work and locking. The actual overhead has not been measured. The prior failure's individual guard operand and path behavior remain unknown until a genuine original run records them.

## Evidence

`source-manifest.json` binds all three complete candidate files and their exact original `0f659` baselines. `base-source-binding.json` retains the actual API tree leaves. `candidate.patch` is the complete three-file delta. `audit_candidate.py` and `author-controls.json` preserve reproducible Python source/target/finite-output checks. Independent target and source reviews accompany the final evidence mapping. Root owns any diagnostic workflow, tree/parent verification, branch creation and execution.
