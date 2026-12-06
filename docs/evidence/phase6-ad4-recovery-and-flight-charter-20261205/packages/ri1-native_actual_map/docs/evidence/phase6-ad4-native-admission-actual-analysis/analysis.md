# Actual ad4 native admission, authority and clearing

## Decision

The recovered ad4 episode does not reproduce the earlier c5526 native admission rejection. All eight scoped admission returns retained by the parent observer are normal and true: four boarding packets and four exit packets. Both retained metro contexts additionally record a normal original Simulator.ride call on the already-bound receiver for the armed player and selected vehicle.

No native admission, authority, timer or clearing correction is supported by this sequence. The actual report fails later at “wait for a real empty charter aircraft with open doors” with “Disposable city fixture watchdog: total deadline exceeded.” Progress through metro is not fixture acceptance or proof that observation repaired the earlier episode. The conditional static getter extraction remains unselected.

## Evidence and custody

The actual source is ad4e80d58376cf4ca5306a96729d7fa7132cdb66. Root/CI preserved the whole report b86c1ef913ba3dadec8a7a34f8bbab63b5d58487, 1,653,732 bytes, SHA-256 994cc962b54b6907a9731c2288a54ca4a081aca37863df35e0a24851a9b9e0e1.

This peer read the complete saved focused result 9e9bc28b17b37ac820c6d4f6eea78c1ae16138fa, 576,310 bytes, SHA-256 8304b7bcba3b81a1df0bf250b8b26110a3268e186cd7defbb5f840409783bf32. Root had already invoked its reviewed parser once; this peer did not invoke it. The result is decoded with zero issues and retains original encoded component values.

The two completed metro native-wait values were read as exact, unchanged original-value slices supplied by CI: 8ba5c864eba6666fed802bfffec3cea4441b5994 and ad7b7caa4ae0889b4edb3744b79ed323c82d14f1. Manifest 09f3e696e26bc59c9970c17cb959a031cd46cf3f binds their JSON paths, UTF-16/UTF-8 offsets and identities to the same whole report. This peer did not fetch that whole report, an original endpoint, log parts or any archive.

## Actual original guard returns

The parent retains all 96 recorded events, with zero event drops and zero recorded observer errors. Its four selected contexts are international_train, return_train, metro_transfer leg 1 and metro_transfer leg 2. Each has one normal true boarding admission and one normal true exit admission. Each boarding call captures door_multiplier=1, with available, untruncated original-return operands and zero operand omissions. No rejection event is present in this finite scoped event history.

The child retains only the two latest contexts, metro legs 1 and 2. Both use session1, ticket70ebc989-71ca-426b-b625-66175d0ac272, player2c6c04d7-358b-3034-a651-77d6014b06da, selected vehicle7438407591825996369 and car0. Those full keys agree with exactly one parent context each; the shared vehicle ID does not merge the two legs.

| Boundary | Metro leg 1 | Metro leg 2 |
|---|---:|---:|
| First local assignment | row9083 | row10006 |
| Original non-exit send | row9103 | row10029 |
| Original boarding admission | row9107 / call26, true | row10033 / call37, true |
| Captured door multiplier | 1 | 1 |
| Native ride assignment | row9108, normal | row10034, normal |
| Server disembark | row9874 | row10536 |
| Client Exit | row9875 | row10538 |
| Local stop(true), ID becomes zero | row9876 | row10539 |
| Original exit admission | row9879, true | row10542, true |
| Latest retained native stopRiding | row9882, normal | row10544, normal |

Exact current guard2d7f455a567f906eb7713935c4848356e1dd1ef5 is bound to ad4 by receipt08c2fcff81a4c003c3b293f414f70b2808a88d89. It returns early for a packet whose original isOnVehicle result is false. For boarding, it evaluates its existing availability, departure, origin readiness, distance, platform, door and route checks.

In metro leg 1, this_route equals the expected route. In leg 2, this_route differs, but the captured next_route equals the expected route; that satisfies the original route-alternative expression. These returns do not establish that the fixture chose the fastest available departure, but they do not show an admission mismatch.

The earlier c5526 row2678/call26 is independently retained in literal b379c81f17284431c08bf0db61b1ab8201087d5d and proof bae612cea223617b3e50cd32ea6e03f54b0751ae. That call returned false at the original door_multiplier<=0 condition, with captured value−1. The earlier analysis did not establish an additional closed-door animation state from that sentinel. Current multiplier1 passes the same original condition; it does not measure remaining dwell time.

## Packet state, native map operations and authority samples

Original_on_vehicle is the packet’s ridingCar>=0 predicate. It is not Simulator.isRiding and does not prove that the player was already registered as riding.

The child’s ride and stopRiding records are original method boundaries, with the actual receiver/UUID and arguments. Both current metro contexts learn the same receiver reference from an original guard return; each records two receiver returns, zero null returns and zero reference changes. The captured ride argument is the selected vehicle. stopRiding has only the UUID argument; no zero vehicle argument is invented.

Each context counts three completed native mutations but retains only two under the shared first/latest roles. The intermediate mutation’s operation and timing are unavailable. The retained mutation records have original_call=0. Their binding_original_admission_call identifies where the receiver was learned; it does not establish which packet caused a mutation or uninterrupted authority between samples.

Each completed metro native-wait slice separately retains boarded_native_vehicle7438407591825996369 and the same value in its last progress row. These are returned native observations at their own stored times, not fresh terminal queries. Empty earlier progress strings alone do not establish a false authority query; requested-zero/uninvoked paths and sampling limits must remain distinguished.

The later disembark, Client Exit, local stop and exit packet sequence is observed after successful admission in each completed leg. It cannot be labeled an unexpected loss solely because a controller diagnostic retains a “loss” name. Both movePlayer alternative clear-kind totals—gangway and empty clamp—are zero in the two retained contexts. That is scoped coverage, not a global assertion that no other clearing occurred.

## Native timer and observation timing

All arithmetic below uses already-recorded monotonic observation instants within this JVM. It does not subtract the native timetable clock from the native client deadline field, and it is not an instruction-level latency decomposition.

| Observation interval | Metro leg 1 | Metro leg 2 |
|---|---:|---:|
| First attached start return → timer-write observation | 143,686 ns | 119,720 ns |
| Timer-write observation → non-exit send entry | 1,019,048,842 ns | 1,029,056,935 ns |
| Admission return → recorded ride entry | 2,309,454 ns | 13,064,618 ns |
| Recorded ride return → server-disembark entry | 36,452,391,418 ns | 24,121,285,021 ns |

The retained native source arms its existing currentTimeMillis+1000 deadline after an original nonzero local movement operand and polls that deadline in the original tick path. Current sends return normally and reset their previously nonzero deadline fields to zero. The roughly1.02-second observation interval does not support shortening that timer or adding a send.

The c5526 attachment-to-timer observation interval was4.792887496 seconds. The difference from the current submillisecond observation intervals is descriptive across separate episodes. It neither establishes why the earlier controller/native work differed nor turns passive instrumentation into a behavior repair.

## Retention and freshness limits

The child snapshot is nonterminal (closed=false), with two of four contexts retained, 30 distinct rows, and no cap-refusal fallback. Context3 has6,135 created captures and15 retained rows; context4 has951 and15. The large omitted totals are mainly unretained start attempts; individual omitted operands remain unknown. All retained rows are normal and untruncated.

The child reports zero observer errors, capture refusals, pending captures, completion-unobserved rows, late completions and unavailable receiver bindings. unmatched_completion_rows=4 is consistent with four original exit=true send calls: source deliberately excludes them at begin and counts their unmatched returns. It is not evidence of four native exceptions.

The native component snapshot4912243394239ns and parent snapshot4912243520580ns are retained observation publications. The later outer report status/recorded_at does not make them atomic terminal world samples. The two child contexts are selected rail contexts; they do not supply a current charter Offer predicate or aircraft availability verdict.

The proof rechecks30 exact encoded rows against the existing decoded fields and all role aliases, all96 parent events, eight original admission returns, two exact native-wait slices, and26 source spans. Fifteen spans are matched against complete current source bodies; eleven native spans reuse the earlier preserved pinned native evidence. There is no new installed-JAR attestation or upstream substitution.

## Next decision

Preserve the original native guard, actor, ticket, timer, input and cleanup behavior. No behavior patch is proposed by this native analysis. The remaining investigation concerns the exact earlier fixture departure/path selection and later charter availability/budget evidence, owned jointly with CI and Client. Any correction must be demonstrated there; this completed rail sequence does not justify a broader diagnostic or static getter selection.

Reproducible static proof: b6a3e1fa0eb91c919fa67d7ca6c345ce2e67b4e2 (252 checks).
Literal/source selection:75ec16994673ab68b9bcb82f91f735b73990dc60.
Checker:ec53b9de78d22f223183f27fd959eb027ebd3f10.
Input manifest:e373ab5ff4bc9114ed3ac12ae46ca6943a15d988.
