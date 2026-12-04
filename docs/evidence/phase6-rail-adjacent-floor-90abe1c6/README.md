# Original native-floor input correction

This is a reviewed client-test source correction, awaiting the complete final-source hosted gates. Exact source `90abe1c61bc6486aa0676e028c58e7e11b5a1581` extends `65cacb985a37d502887307c7e602285544ca6899` only at the ordinary native-rider floor-target selection. The incremental patch is retained unchanged.

## Original observation and source contract

Original diagnostic30de run47288331045/job144890370037 recorded Metro1 at native-relative position `(1.1596342431302924, 1, 0.6089318835359452)`, with no target and zero requested ordinary inputs, followed by the original no-door platform-height failure. Its original38-member archive, report, complete log and independent failed replay remain preserved separately by handoff `16123fb12dd66fd91fb5cec65996d6763a501e62`; root independently verified them in `9db861ef756da0258515307392d7bb09d21bd336`.

The pinned light-rail model constructs a separate main floor `x[-1.125,1.125], z[-1,1]` and entry strip `x[1.125,1.25], z[-.875,.875]`, both at nativeY1. The original selector demanded one floor both contain the current center and admit the whole-width goal inset. At the recorded point, the main floor is excluded and the narrow strip cannot contain that inset. This is a static source/model consequence; the executed early-return branch, runtime floor dump and native packet/timer state were not recorded. It does not prove the cause of the later fall.

## Bounded correction

A goal still has the original full-body-width plus0.0001 inset inside one actual native floor. Its center segment must cross only the exact union of the same car's finite, nonempty, same-top original floor rectangles. Exact seams are accepted; a positive gap or a bounding hull is never used. The recorded point has a permissible inward goal about0.335 metres away. Full-footprint support over the already-admitted narrow-strip start or the whole sweep is not claimed.

The same actor, native vehicle/car/model/door/cache, ordinary keys, half-metre displacement bound,32 requests and32 floor entries remain mandatory. The original server rider acknowledgement remains the only boarding success. Native clocks, schedule, geometry, no-door height refusal, paid custody, per-stage/global deadlines, AIR behavior and bounded endpoint polling are unchanged.

## Review and qualification limits

Eleven focused Python arithmetic controls, checked against an independent exact-rational partition oracle, cover the recorded point, ordinary same-floor movement, shared seam, positive gap, height mismatch, unsupported start, invalid goal, vertical step,32/33-entry boundary and a diagonal hole. They are not Java/native execution. Exact forward/reverse patch checks restore all baseline bytes, and the remainder of the source is unchanged.

The CI peer's source/control review and a19-source composition review are included. The native peer preserves the detailed pinned resource/class transform proof separately. No runtime success, performance cure, later-fall cause, final-source qualification or publication is claimed by this bundle.
