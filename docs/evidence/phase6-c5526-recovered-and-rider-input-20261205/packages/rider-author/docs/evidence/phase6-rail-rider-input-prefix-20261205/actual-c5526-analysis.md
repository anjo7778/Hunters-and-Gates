# c5526 guide and rider-input chronology

## Result and evidence boundary

The complete recovered report is schema1, status `failed`, recorded at `2026-12-05T16:03:55.792160736Z`, with current step `walk through the actual native open doors for metro_transfer leg 1`. Its error is the original validated-waiting-platform-height assertion. This is not the earlier total private-charter deadline or the earlier taxi checkpoint timeout.

The report is blob `c10a599bf4ac7f2e117463e99beceb2f9af0cfbf`,881,236 bytes, SHA-256 `f8baf9a1fb77a4c4a90ccff888d5d242fce5e101c967eef00547065ee9dbc102`. I used the already executed parser output `3567746561743b69ac169ca64e49a0c2a5a4b9b4` (decoded, zero issues), without invoking the decoder again. Recovery is `3127005084b11d86481c762946eb0bea16b00ca1`.

The exact raw-field/source bundle is `6c1bff06ffc02ca84de39b2378dde4b6d241b0a2`; its34-check literal proof is `b7915d075cd0fe7bfe0946c2819eaad22a9eacb0`. It preserves raw JSON field slices and full relevant source spans. All values below are scoped to c5526/run47535042505/job145720480230.

## What the guide actually retained

The metro context selects vehicle `5763343161344690827`, car0, model `light_rail_3r_rht`, ticket `6e06d009-dca6-4ccd-b139-c6f1a932e07c`. The native context separately binds player UUID `2c6c04d7-358b-3034-a651-77d6014b06da`; this does not make the empty controller component an actor-identity observation.

At client tick41997 the existing phase records select door target `[286.125,85.05,-193]` from player `[290.5,85,-190.5]`, with firm support. Ordinary path input is recorded at42000. The airborne phase at42013 records y84.53584062504456 and downward velocity, with ordinary forward input.

The retained seven-node native-supported path descends from y85 through y84 and returns to y85:
`[290.5,85,-190.5]`, `[289.5,85,-190.5]`, `[288.5,84,-190.5]`, `[287.5,84,-190.5]`, `[286.5,84,-190.5]`, `[286.5,84,-191.5]`, `[285.5,85,-191.5]`.

Guide observation44 is `invalidate_path_exhausted_or_segment_drift` at3222934661996ns, index6/size7. Its recorded support predicates are false. The recorded body bottom center is arithmetically `[286.29516183923243,85.00133597911214,-191.71720667800054]`; its lateral distance squared from the retained last segment is0.04717874096802879, above the original0.2² bound, while its derived vertical coordinate is within the original interval. This is arithmetic from the recorded body, not a separately captured original position operand. It supports the recorded compound invalidation; it does not justify relaxing a path guard.

The original `invalidateRailPath` clears the path/index/from/planned time, released door/player and entering flag. It retains `railApproachDoor` and `railApproachPlayer`. Therefore that invalidation cannot by itself establish that the later rider's retained-door/player guard failed. Exact Transit source48c24 covers guide1157–1283 and invalidation1357–1360.

The guide has49 observations,16 transitions and8 omitted states. Its later no-current-door entries are bodyless; the last nonempty body remains observation44 and must not be presented as a terminal pose.

## Local attachment, ordinary input and authority

Native's independent exact-source analysis is `55e650d7c29a3d09bc5611e5686e327ab3b827af`, with map `5eda142776acf5c7259f7c25edeff05df45cfcee`. Its actual first attached row2599 ends at3223173223478ns. The retained native timer write is3227966110974ns,4.792887496s later; non-exit send begins3228984694049ns,1.018583075s after the timer observation. These are observed point-to-point intervals. They do not authorize a timer change or identify the missing controller return.

The first retained rider phase `client_riding_unacknowledged` occurs at client tick42134. The first ordinary rider input receipt is42136, request1. The relative-motion receipt is42139, after3 requests. These first-per-phase maps do not enumerate every intervening method invocation. The stored authoritative-riding string in them is a previous Reading, not a new authority query at the event.

The original method reaches its first rider receipt only after the actor/screen/door/player guard, retained rider-door guard, native returned-car/offset guard, and original finite-coordinate checks. The current report contains no operands for those earlier returns. Its source evaluates `riding.right()` three times and `right().left()` twice; a future observer must not replace those calls with one cached read.

The captured native admission is false after origin readiness, distance²15.684391282503167 and actual/required platform equality pass, then door multiplier−1 triggers the original<=0 rejection. Downstream route/destination operands are uninvoked. Captured `on_vehicle=true` is the packet's car>=0 predicate, not Simulator authority. Recorded server disembark, client Exit/local stop and Simulator.stopRiding follow in their observed scopes; the receiver-binding call number is not a packet-correlation identifier. This identifies the actual refusal and clearing sequence, not why the first positive update was delayed.

## Height-loss trigger and freshness

The last retained decision is sample122 at client tick42158: no eligible selected door, moving vehicle, multiplier−1, player y85 and air below. Its cached last fleet is from server tick42133.

First-wait-drift sample27 is triggered at42158; server sample42159 has y84.92159999847412, and later client consumption42160 has y84.76636799395752. The platform-height-lost trigger is42162 at y84.23152379758702, below original anchor85−0.65. Its later server/client sample42164 is at y84. Those later samples do not replace the original trigger's time or position.

The124 retained native-wait progress rows all serialize an empty returned riding string. Their final server tick is42133, preceding the height-loss samples. Per-row requested IDs are not serialized, so emptiness alone does not prove an invoked false Simulator query. The final posture native time1796486155728 remains below the original leg deadline1796488111728. The two-second native-read schedule does not itself create a two-second controller cadence: after scheduling a read, nativeWait can return its existing Reading, and the enclosing step is evaluated on accepted client ticks.

## Remaining ambiguity and selected proposal boundary

The controller component is empty, with wrong_thread51030, observer_errors0 and publication_refusals0. The independent source diagnosis shows thread ownership captured during mod construction before the actual client tick. CI's separately reversible helper correction binds only after an accepted original tick-step publication. It restores eligible observation; it does not alter gameplay.

Even with that correction, the original six controller rows are pre-continue snapshots. They cannot identify downstream original early returns. The smallest additional witness is the bounded prefix in source5ec8/f140, described by schema `0fc114caa625e134f50c44125c67d0bb19466936`. It distinguishes late first entry, normally returned guards, original abrupt completion, actual getter-argument zero/equality/difference, and the first original forward request without another query or history slot.

No controller, admission, timer, actor, input, clock, deadline or path-bound repair is supported by this evidence. The retained measurements justify the passive witness only.
