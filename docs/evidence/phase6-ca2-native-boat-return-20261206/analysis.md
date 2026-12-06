# CA2 Native Modern — actual BOAT return failure

Status: ACTUAL_FAILURE_BOUND; no behavior correction or new launch selected.

## Exact outcome and custody

Root preserved the complete six-member Native Modern archive before semantic analysis: archive15972409264,31,822 bytes,SHA-2560e9544142bd81a4e38e72bd915da726e7fd57587e9b26441fa54a82366104dbe; inventory7fb6576630d04028c24e9e805c1d7c4f9c929770; all-original-text custodyd46644b0f754c0fd3f691ea0662d9f5ef2f3b380. This analysis reads saved members only. Native owns the separately gated original job log; no such endpoint or archive was requested here.

The complete full-native.xml1d9effe3f3fa64e34ee06f46ac2837a28dcd3b75 contains1,111 testcase entries and1,102 distinct names: exactly one failure, zero errors and zero skips. Exact source.json295fca0db22badc215732179236901419cd39d85 binds actual test merge4249c1af89252c315faf63b328c1b3ab01365184, corresponding to CA2 head e210/tree024cc in registration166fed/sourcebinding43a4. Complete XML was parsed with the standard-library XML parser; the saved focused24-check source/evidence checker reproduces the bounded identity/count/literal findings.

The failed case is nativeboatfleetusesactualboatmodeandcompletesitsroute, classname huntersgates:empty, XML elapsed13.251 seconds. Its exact message is:

    (-5016347, -60, -4453915) Native BOAT did not traverse path: stage=2, depot=SUCCESSFUL/6/sidings1, progress=1211014.0..1211288.5, destination=true, returned=false, airborne=false

The failure is not a weapon-funds case. The separately retained weapon-funds log has21 observations; its final after_native_claim row reports claim_ok=true and native wallet20.0. That unrelated component neither explains nor repairs the BOAT result.

## Exact current fixture and meaning of the summary

Current NativeTransportMtrGameTests.java is1e5ccdb2715f6789aa63f5625775cd6d85a1dfc8, freshly read at the actual test merge and independently named by root's actual-tree fullplan6f196786/proof1dc4ca29. The failing entry is line51; the full shared run body is lines54–109.

The BOAT annotation retains timeoutTicks=4000. The specific failure message is emitted at the fixture's own ticks[0]==3900 check, not at the outer harness deadline. Those are callback/game-tick counts; the XML13.251 is a distinct elapsed-time field. No wall-time or native-clock duration is inferred from equating them.

| Reported value | Exact source meaning |
|---|---|
| stage=2 | The fixture sent INSTANT_DEPLOY_BY_DEPOT_IDS after observing successful nonempty generated path; this does not capture the current vehicle state. |
| SUCCESSFUL/6/sidings1 | Last generated status, depot.getPath().size(), and depot.savedRails.size(). One saved siding is not a captured live-vehicle count. |
| progress=min..max | Minimum/maximum of head.position().x() sampled when a separate original getIsOnRoute() call returns true. It is neither native rail progress nor travelled distance. |
| destination=true | Ever-matched latch for NativePlatformArrival.matches(vehicle,lastPlatform). It is not a current destination state. |
| returned=false | No captured true origin-arrival result has set this latch after the destination latch became true. It does not establish the physical cause. |
| airborne=false | Ever-observed head-Y>380 latch; the success predicate requires this only for AIRPLANE. It is not a BOAT failure requirement. |

The reported head-X span is274.5, exceeding the success predicate's180 threshold. returned=false independently prevents success. The separate departed latch is not emitted in the XML and is not relabeled as a directly observed fact. Repeated getIsOnRoute reads remain distinct. The failure-prefix negative coordinates are not captured boat head coordinates in this method: its constructed remote track is based on x1,211,000,y160,z1,210,000.

The intended fixture uses a single configured nonmanual siding, one maximum vehicle, fixed A→B→A route, ten-second platform dwells, finite non-repeating depot service and48 hourly frequency entries. The source comment discusses a prior smaller observation window; it does not prove this run's actual deployment phase, remaining return time or generated path duration. No bound increase follows from it.

## Original arrival boundary

NativePlatformArrival.java exact e181532bbf909b08ba305702571b2380f7ebc0ed is unchanged production observation, not a boarding authorization.

It first requires nonnull vehicle/platform, nonzero platform ID, stopped motion and on-route state. It rejects an original nonpositive door multiplier. A matching current-platform ID succeeds directly. Otherwise its finite-final-stop fallback requires all current/next platform and route IDs zero, previous-platform equal to the requested platform, finite stopping point, nonempty native path, valid index, exact completed-platform ID/dwell/end distance, outgoing start distance and stop-index sequence, current stop index, and both exact completed-platform position-membership tests. These are lazy original predicates; later values can remain uninvoked.

The XML retains none of the individual return-query operands, its last return result position/state, native stop index, current native path/door metadata, current fleet identity/count or the callback at which destination first matched. X extrema and a historical destination latch cannot distinguish:
1. a boat that had not reached the return stop by the existing failure check; and
2. a physically returned boat for which one exact arrival predicate remained false.

The summary also does not establish a shared-simulator interference cause. The train's source includes a native save/reopen check, but a bound Simulator.stop() implementation and the necessary actual causal timeline are unavailable here. No such cause is inferred.

## Next discriminator, preserving behavior

Native will inspect only its already-allocated original Modern job log after full terminal preservation. Any retained existing BOAT/depot/path/return messages can supplement this package. The archive alone clears no arrival, dispatch, route, clock, actor or deadline correction.

Root has authorized preparation of a minimal passive source proposal. Its domain is the existing BOAT fixture's original callbacks and original NativePlatformArrival evaluations: capture the already-returned values and lazy evaluated masks, direct-versus-final-stop branch/return reason, existing callback count and first destination/last origin witness, with explicit current versus historical state. Preserve every original native call, repeated read, lazy operator, exception, route, vehicle mode, cadence and3900/4000 bounds. Record absent or unevaluated values explicitly. Never reinterpret X extrema as travel or destination latch as current posture.

A failure-only bounded packet should identify whether the original return query was still rejecting motion/on-route/doors, rejected the direct platform/fallback metadata or geometry, or was not observed within the retained scope. Original head X/Y observations and known fixed platform geometry can be retained where already evaluated; no extra vehicle/world query is needed. This is a source-preparation requirement, not approval to execute another diagnostic or to change the arrival predicate.
